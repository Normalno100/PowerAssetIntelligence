from __future__ import annotations

import logging
import os
import sys
from typing import Any

import numpy as np
from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from prometheus_client import Counter, Histogram

# ─── Prometheus metrics ───────────────────────────────────────────────
from prometheus_fastapi_instrumentator import Instrumentator
from slowapi import Limiter
from slowapi.util import get_remote_address

from app.model import FailureModel
from app.schemas import RiskScoreResponse, TelemetryPayload

_ml_prediction_errors = Counter(
    "ml_prediction_errors_total",
    "Total number of ML prediction errors",
    ["error_type"],
)
_ml_prediction_duration = Histogram(
    "ml_prediction_duration_seconds",
    "Time spent running ML prediction",
)
_ml_prediction_requests = Counter(
    "ml_prediction_requests_total",
    "Total number of ML prediction requests",
)


# ─── Structured JSON logging ───────────────────────────────────────────
class JsonFormatter(logging.Formatter):
    """Format log records as single-line JSON (no secrets in output)."""

    def format(self, record: logging.LogRecord) -> str:
        log_data: dict[str, Any] = {
            "timestamp": self.formatTime(record, self.datefmt),
            "level": record.levelname,
            "logger": record.name,
            "message": record.getMessage(),
        }
        if record.exc_info and record.exc_info[0] is not None:
            log_data["exception"] = self.formatException(record.exc_info)
        # Merge extra fields that were passed via extra=...
        for key in ("request_id", "asset_id", "endpoint"):
            if hasattr(record, key):
                log_data[key] = getattr(record, key)
        import json

        return json.dumps(log_data, ensure_ascii=False)


_handler = logging.StreamHandler(sys.stdout)
_handler.setFormatter(JsonFormatter())
_logger = logging.getLogger("ml-service")
_logger.setLevel(logging.INFO)
_logger.handlers = [_handler]

# ─── CORS configuration (env-driven whitelist) ──────────────────────────
# Comma-separated list of allowed origins; empty string → no CORS middleware.
# Example: http://localhost:5173,https://example.com
_CORS_ORIGINS = os.getenv("CORS_URL", "").strip()
origins: list[str] = (
    [o.strip() for o in _CORS_ORIGINS.split(",") if o.strip()] if _CORS_ORIGINS else []
)

# ─── Rate limiter (in-process, for dev / small deployments) ─────────────
limiter = Limiter(key_func=get_remote_address, default_limits=[])

# ─── FastAPI application ──────────────────────────────────────────────
app = FastAPI(
    title="Power Asset Failure Prediction Service",
    description="ML service for predicting electrical grid equipment failure probability",
    version="1.0.0",
)

model = FailureModel()
_model_available = True  # flipped to False on load failure

# ─── Prometheus metrics registration ──────────────────────────────────
Instrumentator().instrument(app).expose(app, endpoint="/metrics")

# ─── CORS middleware ───────────────────────────────────────────────────
if origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=origins,
        allow_credentials=True,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["X-API-Key", "Content-Type"],
    )

# ─── Rate limiting middleware ──────────────────────────────────────────
app.state.limiter = limiter

# ─── API Key authentication ───────────────────────────────────────────
ML_API_KEY = os.getenv("ML_API_KEY", "ml-dev-key-change-me")
# /metrics is scraped by Prometheus inside the Docker network without an API key.
# It must never be exposed publicly (nginx must not proxy /metrics).
WHITELIST_PATHS = {"/health", "/metrics", "/docs", "/openapi.json", "/redoc"}


@app.middleware("http")
async def api_key_middleware(request: Request, call_next: Any) -> Any:
    """Require X-API-Key header for all endpoints except whitelist."""
    if request.url.path in WHITELIST_PATHS:
        return await call_next(request)

    key = request.headers.get("X-API-Key")
    if not key or key != ML_API_KEY:
        return JSONResponse(
            status_code=401,
            content={"detail": "Invalid or missing API key"},
        )

    return await call_next(request)


# ─── Exception handlers ───────────────────────────────────────────────
@app.exception_handler(RequestValidationError)
async def validation_exception_handler(
    request: Request, exc: RequestValidationError
) -> JSONResponse:
    """Return 422 with human-readable field-level errors."""
    _logger.warning(
        "Validation error",
        extra={"endpoint": request.url.path},
        exc_info=True,
    )
    errors: list[dict[str, Any]] = []
    for err in exc.errors():
        loc = err.get("loc", ())
        field = loc[-1] if loc else "unknown"
        msg = err.get("msg", str(err.get("type", "")))
        # Never log the full input if it could contain secrets
        errors.append({"field": field, "message": msg})

    return JSONResponse(
        status_code=422,
        content={
            "detail": "Request validation failed. Check 'errors' for field-level details.",
            "errors": errors,
        },
    )


@app.exception_handler(FileNotFoundError)
async def model_not_found_handler(
    request: Request, exc: FileNotFoundError
) -> JSONResponse:
    """Return 503 when the model artefact is missing."""
    _logger.error(
        "Model file not found",
        extra={"endpoint": request.url.path},
        exc_info=True,
    )
    return JSONResponse(
        status_code=503,
        content={
            "detail": "Model service is unavailable. The model artefact could not be loaded.",
        },
    )


@app.exception_handler(Exception)
async def unhandled_exception_handler(request: Request, exc: Exception) -> JSONResponse:
    """Catch-all: log the full traceback, return 500 with safe message."""
    _logger.error(
        "Unhandled exception",
        extra={"endpoint": request.url.path},
        exc_info=True,
    )
    return JSONResponse(
        status_code=500,
        content={
            "detail": "Internal server error. Please retry or contact support.",
        },
    )


# ─── Endpoints ────────────────────────────────────────────────────────
@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.get("/model-info")
def model_info() -> dict[str, Any]:
    """Return model metadata (version, hash, build date, etc.)."""
    info: dict[str, Any] = {"status": "loaded"}
    if model.metadata:
        info["metadata"] = model.metadata
    else:
        info["warning"] = "No metadata file found"
    return info


def _validate_features(features: list[float]) -> None:
    """Raise ValueError if any feature is NaN or Inf."""
    for i, val in enumerate(features):
        if np.isnan(val) or np.isinf(val):
            raise ValueError(f"Feature at index {i} is NaN or Inf: {val}")


@app.post("/v1/predict", response_model=RiskScoreResponse)
@limiter.limit("30/minute")
async def predict(request: Request, payload: TelemetryPayload) -> Any:
    features = [
        payload.temperature_c,
        payload.load_pct,
        payload.vibration_mm_s,
        payload.voltage_kv,
        payload.humidity_pct,
        payload.age_years,
        payload.failure_count_12m,
    ]

    # Check for NaN / Inf (shouldn't happen with Pydantic validation, but
    # guard defensively for robustness).
    try:
        _validate_features(features)
    except ValueError as exc:
        return JSONResponse(  # type: ignore[no-any-return]
            status_code=422,
            content={
                "detail": "Invalid feature values: NaN or Inf detected.",
                "errors": [{"field": "feature", "message": str(exc)}],
            },
        )

    # Check model availability
    if not model.is_available():
        _logger.error(
            "Prediction requested but model unavailable",
            extra={"asset_id": payload.asset_id},
        )
        return JSONResponse(  # type: ignore[no-any-return]
            status_code=503,
            content={
                "detail": "Model service is currently unavailable. Please retry later.",
            },
        )

    _ml_prediction_requests.inc()
    try:
        with _ml_prediction_duration.time():
            failure_probability = model.predict_failure_probability(features)
    except Exception as exc:
        _ml_prediction_errors.labels(error_type=type(exc).__name__).inc()
        _logger.error(
            "Model prediction failed",
            extra={"asset_id": payload.asset_id},
            exc_info=True,
        )
        return JSONResponse(  # type: ignore[no-any-return]
            status_code=500,
            content={
                "detail": "Model prediction failed. Please retry or contact support.",
            },
        )

    risk_score = round(failure_probability * 100)

    if risk_score >= 80:
        risk_level = "CRITICAL"
    elif risk_score >= 60:
        risk_level = "HIGH"
    elif risk_score >= 30:
        risk_level = "MEDIUM"
    else:
        risk_level = "LOW"

    # model_version is mandatory — fail if metadata is missing
    model_version = model.metadata.get("model_version") if model.metadata else None
    if not model_version:
        _logger.error(
            "model_version is missing from model metadata — cannot return prediction",
            extra={"asset_id": payload.asset_id},
        )
        return JSONResponse(
            status_code=500,
            content={
                "detail": "Model metadata is incomplete: model_version is missing. "
                "Re-train the model or provide MODEL_VERSION env var.",
            },
        )

    return RiskScoreResponse(
        asset_id=payload.asset_id,
        failure_probability=failure_probability,
        risk_score=risk_score,
        risk_level=risk_level,
        model_version=model_version,
    )
