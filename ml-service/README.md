# ML Failure Prediction Service (FastAPI + scikit-learn)

## Project structure

```text
ml-service/
├── app/
│   ├── main.py            # FastAPI API
│   ├── model.py           # Model loading/inference
│   └── schemas.py         # Request/response schemas
├── data/
│   └── telemetry_training.csv
├── models/
│   └── failure_model.joblib
├── tests/
│   └── test_api.py        # API tests (pytest)
├── train.py               # Training pipeline
├── requirements.txt
├── requirements-dev.txt
├── ruff.toml
├── .mypy.ini
└── Dockerfile
```

## Train model

```bash
python train.py
```

## Run API locally

```bash
uvicorn app.main:app --reload --port 8000
```

## Development

Install dev dependencies:

```bash
pip install -r requirements-dev.txt
```

Run all quality checks (lint + type-check + tests):

```bash
# Lint
ruff check app/ train.py tests/

# Type-check
mypy app/ train.py tests/

# Tests (requires model artefact)
pytest tests/ -v --cov=app --cov-report=term-missing
```

## Predict endpoint

`POST /v1/predict`

Example request:

```json
{
  "asset_id": "TR-101",
  "temperature_c": 92.0,
  "load_pct": 87.0,
  "vibration_mm_s": 6.1,
  "voltage_kv": 110.0,
  "humidity_pct": 63.0,
  "age_years": 21.0,
  "failure_count_12m": 2
}
```

## Java integration

Use Spring `WebClient`/`RestTemplate` to call `POST http://ml-service:8000/v1/predict`.
The response contains `failure_probability`, `risk_score`, and `risk_level`, which can be merged into your existing risk workflow.
