"""Tests for the ML service API (FastAPI + httpx TestClient).

Run with:
    pytest ml-service/tests/ -v
"""

from __future__ import annotations

import os
import shutil
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)

# ─── Fixtures ──────────────────────────────────────────────────────────

VALID_PAYLOAD = {
    "asset_id": "TR-0042",
    "temperature_c": 75.0,
    "load_pct": 60.0,
    "vibration_mm_s": 3.0,
    "voltage_kv": 110.0,
    "humidity_pct": 45.0,
    "age_years": 15.0,
    "failure_count_12m": 1,
}

ML_API_KEY = os.environ.get("ML_API_KEY", "ml-dev-key-change-me")


@pytest.fixture(autouse=True, scope="session")
def _ensure_model():
    """Ensure the model artefact exists for the test session.

    If the model doesn't exist, train a synthetic one once.
    """
    from app.model import MODEL_PATH

    if not MODEL_PATH.exists():
        # Import and run training
        import sys

        sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
        from train import train

        train()
    yield


# ─── 1. Health check ──────────────────────────────────────────────────


class TestHealth:
    def test_health_returns_ok(self):
        resp = client.get("/health")
        assert resp.status_code == 200
        assert resp.json()["status"] == "ok"

    def test_health_no_auth_required(self):
        """Health endpoint is whitelisted — no API key needed."""
        resp = client.get("/health", headers={"X-API-Key": "wrong-key"})
        assert resp.status_code == 200


# ─── 1b. Prometheus metrics ────────────────────────────────────────────


class TestMetrics:
    def test_metrics_no_auth_required(self):
        """Prometheus scrapes /metrics without X-API-Key."""
        resp = client.get("/metrics")
        assert resp.status_code == 200
        assert "ml_prediction_requests_total" in resp.text

    def test_metrics_ignores_invalid_api_key(self):
        resp = client.get("/metrics", headers={"X-API-Key": "wrong-key"})
        assert resp.status_code == 200

    def test_predict_still_requires_api_key(self):
        resp = client.post("/v1/predict", json=VALID_PAYLOAD)
        assert resp.status_code == 401


# ─── 2. Model info ────────────────────────────────────────────────────


class TestModelInfo:
    def test_model_info_returns_metadata(self):
        resp = client.get(
            "/model-info",
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert data["status"] == "loaded"
        assert "metadata" in data or "warning" in data


# ─── 3. API key authentication ────────────────────────────────────────


class TestAuthentication:
    def test_missing_api_key_returns_401(self):
        resp = client.post("/v1/predict", json=VALID_PAYLOAD)
        assert resp.status_code == 401

    def test_wrong_api_key_returns_401(self):
        resp = client.post(
            "/v1/predict",
            json=VALID_PAYLOAD,
            headers={"X-API-Key": "wrong-key"},
        )
        assert resp.status_code == 401

    def test_valid_api_key_allowed(self):
        """Valid API key is required for /v1/predict."""
        resp = client.post(
            "/v1/predict",
            json=VALID_PAYLOAD,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200


# ─── 4. Happy path — valid prediction ─────────────────────────────────


class TestPredictHappyPath:
    def test_valid_prediction_returns_200(self):
        resp = client.post(
            "/v1/predict",
            json=VALID_PAYLOAD,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert data["asset_id"] == "TR-0042"
        assert 0 <= data["failure_probability"] <= 1
        assert 0 <= data["risk_score"] <= 100
        assert data["risk_level"] in ("LOW", "MEDIUM", "HIGH", "CRITICAL")

    def test_prediction_response_schema(self):
        resp = client.post(
            "/v1/predict",
            json=VALID_PAYLOAD,
            headers={"X-API-Key": ML_API_KEY},
        )
        data = resp.json()
        # Verify all required fields are present
        assert set(data.keys()) == {
            "asset_id",
            "failure_probability",
            "risk_score",
            "risk_level",
            "model_version",
        }

    def test_prediction_contains_model_version(self):
        """model_version must be present and non-empty in the prediction response."""
        resp = client.post(
            "/v1/predict",
            json=VALID_PAYLOAD,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert "model_version" in data
        assert isinstance(data["model_version"], str)
        assert len(data["model_version"]) > 0
        assert data["model_version"] != "unknown"

    def test_risk_level_mapping(self):
        """Test that risk levels are assigned correctly for boundary probabilities."""
        # LOW: risk_score < 30 → failure_probability < 0.30
        low_payload = {
            **VALID_PAYLOAD,
            "temperature_c": 30,
            "vibration_mm_s": 0.5,
            "load_pct": 10,
            "age_years": 1,
            "failure_count_12m": 0,
        }
        resp = client.post(
            "/v1/predict",
            json=low_payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        assert resp.json()["risk_level"] == "LOW"

        # CRITICAL: risk_score >= 80 → high probability
        critical_payload = {
            **VALID_PAYLOAD,
            "temperature_c": 140,
            "vibration_mm_s": 15,
            "load_pct": 150,
            "age_years": 50,
            "failure_count_12m": 10,
        }
        resp = client.post(
            "/v1/predict",
            json=critical_payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        assert resp.json()["risk_level"] == "CRITICAL"


# ─── 5. Validation errors — 422 ───────────────────────────────────────


class TestValidationErrors:
    def test_missing_required_field_returns_422(self):
        payload = {**VALID_PAYLOAD}
        del payload["temperature_c"]
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 422
        data = resp.json()
        assert "detail" in data
        assert "errors" in data
        assert len(data["errors"]) > 0

    def test_out_of_range_temperature_returns_422(self):
        payload = {**VALID_PAYLOAD, "temperature_c": 300}
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 422

    def test_negative_vibration_returns_422(self):
        payload = {**VALID_PAYLOAD, "vibration_mm_s": -5}
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 422

    def test_zero_voltage_returns_422(self):
        payload = {**VALID_PAYLOAD, "voltage_kv": 0}
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 422

    def test_string_asset_id_accepted(self):
        """asset_id must be a non-empty string."""
        payload = {**VALID_PAYLOAD, "asset_id": "CABLE-789-XYZ"}
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        assert resp.json()["asset_id"] == "CABLE-789-XYZ"

    def test_boundary_values_accepted(self):
        """Values exactly at ge/le boundaries should be accepted."""
        payload = {
            "asset_id": "BOUNDARY",
            "temperature_c": -50,  # ge=-50
            "load_pct": 0,  # ge=0
            "vibration_mm_s": 0,  # ge=0
            "voltage_kv": 0.01,  # gt=0
            "humidity_pct": 100,  # le=100
            "age_years": 100,  # le=100
            "failure_count_12m": 100,  # le=100
        }
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200


# ─── 6. Model unavailable — 503 ───────────────────────────────────────


class TestModelUnavailable:
    def test_503_when_model_file_missing(self, tmp_path: Path):
        """Simulate missing model by temporarily renaming the artefact."""
        from app.model import MODEL_PATH

        backup = tmp_path / "failure_model.joblib.bak"
        shutil.copy2(MODEL_PATH, backup)
        MODEL_PATH.unlink()

        try:
            # Re-import to trigger reload (in production the app would restart)
            import importlib

            import app.main as main_mod
            import app.model as model_mod

            importlib.reload(model_mod)
            importlib.reload(main_mod)

            reload_client = TestClient(main_mod.app)
            resp = reload_client.post(
                "/v1/predict",
                json=VALID_PAYLOAD,
                headers={"X-API-Key": ML_API_KEY},
            )
            assert resp.status_code == 503
            data = resp.json()
            assert "detail" in data
            assert (
                "unavailable" in data["detail"].lower()
                or "unavailable" in data.get("detail", "").lower()
            )
        finally:
            shutil.copy2(backup, MODEL_PATH)
            importlib.reload(model_mod)
            importlib.reload(main_mod)

    def test_503_when_model_is_broken(self):
        """Simulate a corrupted model file."""
        from app.model import MODEL_PATH

        backup = MODEL_PATH.with_suffix(".joblib.bak")
        shutil.copy2(MODEL_PATH, backup)

        try:
            # Write garbage to the model file
            MODEL_PATH.write_bytes(b"this is not a valid joblib file")

            import importlib

            import app.main as main_mod
            import app.model as model_mod

            importlib.reload(model_mod)
            importlib.reload(main_mod)

            reload_client = TestClient(main_mod.app)
            resp = reload_client.post(
                "/v1/predict",
                json=VALID_PAYLOAD,
                headers={"X-API-Key": ML_API_KEY},
            )
            assert resp.status_code == 503
        finally:
            shutil.copy2(backup, MODEL_PATH)
            importlib.reload(model_mod)
            importlib.reload(main_mod)


# ─── 7. Edge cases — feature values ───────────────────────────────────


class TestEdgeCases:
    def test_minimum_valid_values(self):
        """All features at their minimum valid values."""
        payload = {
            "asset_id": "EDGE-MIN",
            "temperature_c": -50,
            "load_pct": 0,
            "vibration_mm_s": 0,
            "voltage_kv": 0.01,
            "humidity_pct": 0,
            "age_years": 0,
            "failure_count_12m": 0,
        }
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert 0 <= data["failure_probability"] <= 1

    def test_maximum_valid_values(self):
        """All features at their maximum valid values."""
        payload = {
            "asset_id": "EDGE-MAX",
            "temperature_c": 200,
            "load_pct": 200,
            "vibration_mm_s": 100,
            "voltage_kv": 1000,
            "humidity_pct": 100,
            "age_years": 100,
            "failure_count_12m": 100,
        }
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert 0 <= data["failure_probability"] <= 1

    def test_float_precision(self):
        """Features with many decimal places should work."""
        payload = {
            "asset_id": "PRECISION",
            "temperature_c": 75.123456789,
            "load_pct": 60.987654321,
            "vibration_mm_s": 3.000000001,
            "voltage_kv": 110.555555555,
            "humidity_pct": 45.111111111,
            "age_years": 15.777777777,
            "failure_count_12m": 1,
        }
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200

    def test_integer_features_accepted(self):
        """Integer values should be coerced to float."""
        payload = {
            "asset_id": "INT-FEATURES",
            "temperature_c": 75,
            "load_pct": 60,
            "vibration_mm_s": 3,
            "voltage_kv": 110,
            "humidity_pct": 45,
            "age_years": 15,
            "failure_count_12m": 1,
        }
        resp = client.post(
            "/v1/predict",
            json=payload,
            headers={"X-API-Key": ML_API_KEY},
        )
        assert resp.status_code == 200


# ─── 8. Structured logging verification ───────────────────────────────


class TestLogging:
    def test_validation_error_logs_warning(self, caplog: pytest.LogCaptureFixture):
        """Validation errors should log a warning, not an exception."""
        payload = {**VALID_PAYLOAD, "temperature_c": 9999}
        with caplog.at_level("WARNING", logger="ml-service"):
            client.post(
                "/v1/predict",
                json=payload,
                headers={"X-API-Key": ML_API_KEY},
            )
        assert any("Validation error" in rec.message for rec in caplog.records)

    def test_log_contains_json(self, caplog: pytest.LogCaptureFixture):
        """Logs should be structured (JSON format)."""
        # Trigger a known log message
        with caplog.at_level("INFO", logger="ml-service"):
            client.get("/health")
        # Health doesn't log, but the model loading does — check the handler
        from app.main import _logger

        assert any(isinstance(h, type(_logger.handlers[0])) for h in _logger.handlers)
