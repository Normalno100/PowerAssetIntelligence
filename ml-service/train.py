import json
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    confusion_matrix,
    f1_score,
    precision_recall_curve,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

BASE_DIR = Path(__file__).resolve().parent
DATA_PATH = BASE_DIR / "data" / "telemetry_training.csv"
MODEL_PATH = BASE_DIR / "models" / "failure_model.joblib"
METADATA_PATH = BASE_DIR / "models" / "metadata.json"

FEATURE_COLUMNS = [
    "temperature_c",
    "load_pct",
    "vibration_mm_s",
    "voltage_kv",
    "humidity_pct",
    "age_years",
    "failure_count_12m",
]
TARGET_COLUMN = "failure_within_30d"


def generate_synthetic_dataset(path: Path, n_samples: int = 3000) -> None:
    rng = np.random.default_rng(seed=42)

    temperature = rng.normal(70, 15, size=n_samples).clip(20, 140)
    load = rng.normal(65, 20, size=n_samples).clip(10, 150)
    vibration = rng.normal(3.5, 1.8, size=n_samples).clip(0.1, 15)
    voltage = rng.normal(115, 10, size=n_samples).clip(80, 150)
    humidity = rng.normal(50, 20, size=n_samples).clip(5, 100)
    age = rng.normal(18, 8, size=n_samples).clip(0, 60)
    failures = rng.poisson(0.8, size=n_samples).clip(0, 10)

    logits = (
        -9.0
        + 0.06 * temperature
        + 0.03 * load
        + 0.35 * vibration
        - 0.01 * voltage
        + 0.012 * humidity
        + 0.05 * age
        + 0.45 * failures
    )
    probs = 1 / (1 + np.exp(-logits))
    y = rng.binomial(1, probs)

    df = pd.DataFrame(
        {
            "temperature_c": temperature,
            "load_pct": load,
            "vibration_mm_s": vibration,
            "voltage_kv": voltage,
            "humidity_pct": humidity,
            "age_years": age,
            "failure_count_12m": failures,
            "failure_within_30d": y,
        }
    )
    path.parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(path, index=False)


def train() -> dict | None:
    """Train the model and save it with metadata.

    Returns metadata dict that was saved alongside the model, or None if
    the model file already exists.
    """
    if MODEL_PATH.exists():
        print(f"Model already exists at {MODEL_PATH}, skipping training.")
        return None

    if not DATA_PATH.exists():
        generate_synthetic_dataset(DATA_PATH)

    df = pd.read_csv(DATA_PATH)
    x = df[FEATURE_COLUMNS]
    y = df[TARGET_COLUMN]

    x_train, x_test, y_train, y_test = train_test_split(
        x, y, test_size=0.2, random_state=42, stratify=y
    )

    preprocessor = ColumnTransformer(
        transformers=[("num", StandardScaler(), FEATURE_COLUMNS)]
    )
    clf = LogisticRegression(max_iter=1000)

    pipeline = Pipeline(
        [
            ("preprocessor", preprocessor),
            ("classifier", clf),
        ]
    )
    pipeline.fit(x_train, y_train)

    y_pred = pipeline.predict(x_test)
    y_proba = pipeline.predict_proba(x_test)[:, 1]

    acc = pipeline.score(x_test, y_test)
    prec_macro = precision_score(y_test, y_pred, average="macro", zero_division=0)
    rec_macro = recall_score(y_test, y_pred, average="macro", zero_division=0)
    f1_macro = f1_score(y_test, y_pred, average="macro", zero_division=0)
    prec_weighted = precision_score(y_test, y_pred, average="weighted", zero_division=0)
    rec_weighted = recall_score(y_test, y_pred, average="weighted", zero_division=0)
    f1_weighted = f1_score(y_test, y_pred, average="weighted", zero_division=0)
    roc_auc = roc_auc_score(y_test, y_proba)
    precision_vals, recall_vals, _pr = precision_recall_curve(y_test, y_proba)
    # PR-AUC via trapezoidal rule (np.trapz removed in NumPy 2.x)
    # precision_recall_curve returns recall in decreasing order, so reverse for
    # correct positive area computation
    pr_auc = float(np.trapezoid(precision_vals[::-1], recall_vals[::-1]))
    # clamp pr_auc to [0, 1]
    pr_auc = max(0.0, min(1.0, pr_auc))

    cm = confusion_matrix(y_test, y_pred).tolist()

    # Threshold used for hard predictions (logistic regression default is 0.5)
    threshold = 0.5

    print("=" * 60)
    print("Validation Metrics")
    print("=" * 60)
    print(f"  Accuracy:                {acc:.4f}")
    print(f"  Precision (macro):       {prec_macro:.4f}")
    print(f"  Recall  (macro):         {rec_macro:.4f}")
    print(f"  F1      (macro):         {f1_macro:.4f}")
    print(f"  Precision (weighted):    {prec_weighted:.4f}")
    print(f"  Recall  (weighted):      {rec_weighted:.4f}")
    print(f"  F1      (weighted):      {f1_weighted:.4f}")
    print(f"  ROC-AUC:                 {roc_auc:.4f}")
    print(f"  PR-AUC:                  {pr_auc:.4f}")
    print(f"  Classification threshold: {threshold}")
    print(f"  Confusion matrix:\n{cm}")
    print("=" * 60)

    MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(pipeline, MODEL_PATH)
    print(f"Model saved to {MODEL_PATH}")

    # ── Save model metadata ──────────────────────────────────────
    import datetime
    import hashlib
    import os

    model_version = os.environ.get("MODEL_VERSION", "dev-unknown")
    git_sha = os.environ.get("GIT_SHA", "unknown")
    build_date = os.environ.get(
        "BUILD_DATE", datetime.datetime.now(datetime.UTC).strftime("%Y-%m-%dT%H:%M:%SZ")
    )

    with open(MODEL_PATH, "rb") as f:
        model_hash = hashlib.sha256(f.read()).hexdigest()

    import importlib.metadata

    metadata = {
        "model_version": model_version,
        "git_sha": git_sha,
        "build_date": build_date,
        "framework": "scikit-learn",
        "framework_version": importlib.metadata.version("scikit-learn"),
        "model_hash_sha256": model_hash,
        "threshold": threshold,
        "accuracy": round(acc, 4),
        "precision_macro": round(prec_macro, 4),
        "recall_macro": round(rec_macro, 4),
        "f1_macro": round(f1_macro, 4),
        "precision_weighted": round(prec_weighted, 4),
        "recall_weighted": round(rec_weighted, 4),
        "f1_weighted": round(f1_weighted, 4),
        "roc_auc": round(roc_auc, 4),
        "pr_auc": round(pr_auc, 4),
        "confusion_matrix": cm,
        "feature_columns": FEATURE_COLUMNS,
        "n_training_samples": len(x_train),
        "n_test_samples": len(x_test),
    }

    METADATA_PATH.write_text(json.dumps(metadata, indent=2, ensure_ascii=False))
    print(f"Metadata saved to {METADATA_PATH}")

    # ── Save standalone metrics.json ─────────────────────────────
    metrics_path = MODEL_PATH.parent / "metrics.json"
    metrics = {
        "accuracy": round(acc, 4),
        "precision_macro": round(prec_macro, 4),
        "recall_macro": round(rec_macro, 4),
        "f1_macro": round(f1_macro, 4),
        "precision_weighted": round(prec_weighted, 4),
        "recall_weighted": round(rec_weighted, 4),
        "f1_weighted": round(f1_weighted, 4),
        "roc_auc": round(roc_auc, 4),
        "pr_auc": round(pr_auc, 4),
        "threshold": threshold,
        "confusion_matrix": cm,
    }
    metrics_path.write_text(json.dumps(metrics, indent=2, ensure_ascii=False))
    print(f"Metrics saved to {metrics_path}")

    return metadata


if __name__ == "__main__":
    train()
