import json
import logging
from pathlib import Path

import joblib
import pandas as pd

MODEL_PATH = Path(__file__).resolve().parents[1] / "models" / "failure_model.joblib"
METADATA_PATH = Path(__file__).resolve().parents[1] / "models" / "metadata.json"

logger = logging.getLogger("ml-service")

FEATURE_COLUMNS = [
    "temperature_c",
    "load_pct",
    "vibration_mm_s",
    "voltage_kv",
    "humidity_pct",
    "age_years",
    "failure_count_12m",
]


class FailureModel:
    """Wrapper around the scikit-learn pipeline with availability tracking."""

    def __init__(self) -> None:
        self._available = False
        self.pipeline = None  # type: ignore[assignment]
        self.metadata: dict = {}
        self._load()

    def _load(self) -> None:
        """Load model artefact. Set _available=False on any failure."""
        if not MODEL_PATH.exists():
            logger.error(
                "Model file not found at %s — service will return 503.",
                MODEL_PATH,
            )
            return

        try:
            self.pipeline = joblib.load(MODEL_PATH)
            self.metadata = self._load_metadata()
            self._available = True
            logger.info(
                "Model loaded successfully from %s (version=%s)",
                MODEL_PATH,
                self.metadata.get("model_version", "unknown"),
            )
        except Exception:
            logger.error(
                "Failed to load model from %s",
                MODEL_PATH,
                exc_info=True,
            )
            self._available = False

    @staticmethod
    def _load_metadata() -> dict[str, object]:
        """Load model metadata from JSON file."""
        if METADATA_PATH.exists():
            return json.loads(METADATA_PATH.read_text())  # type: ignore[no-any-return]
        return {}

    def is_available(self) -> bool:
        """Return True if the model was loaded and is ready for inference."""
        return self._available

    def predict_failure_probability(self, features: list[float]) -> float:
        """Run inference and return a probability in [0, 1]."""
        if not self._available or self.pipeline is None:
            raise RuntimeError("Model is not loaded. Check logs for details.")

        features_df = pd.DataFrame([features], columns=FEATURE_COLUMNS)
        probability = self.pipeline.predict_proba(features_df)[0][1]
        return float(probability)
