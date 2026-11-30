# AI Asset Platform Test Strategy

## Test layers
- **Unit tests (JUnit 5 + Mockito):** business logic, mapping, validation.
- **Integration tests (Spring + MockMvc):** API contract and service wiring.
- **Kafka tests (Spring Kafka):** producer/consumer paths and idempotency checks; prefer `@EmbeddedKafka` for fast developer feedback and reserve Testcontainers Kafka for Docker-enabled CI jobs.
- **Database tests (JPA/Flyway):** constraints, migrations, repository queries.

## Isolation strategy
- Use dedicated `test` profile and in-memory database for fast deterministic feedback.
- Reset state in each test case; avoid shared mutable static fixtures.
- Use idempotent external IDs in messaging tests.

## Test data strategy
- Keep canonical fixtures in `src/test/resources/fixtures`.
- Build complex payloads with test builders to avoid duplicated setup.
- Prefer deterministic timestamps and UUID seeds where possible.

## CI gates
- `mvn test` => unit tests
- `mvn verify -Pintegration-tests` => integration/kafka/db tests; Docker-dependent Testcontainers suites should be isolated behind an explicit CI profile or tag.
- Coverage threshold policy should be enforced in CI (Jacoco).

## ML-сервис (FastAPI, scikit-learn, pandas)

### Цель
Обеспечить надёжность inference-пути: корректная обработка некорректных
входов, graceful degradation при недоступности модели, детерминированные
результаты предсказаний.

### Инструменты
| Инструмент       | Назначение                                    |
|------------------|-----------------------------------------------|
| `pytest`         | Discovery и execution тестов                  |
| `httpx` / `TestClient` | Интеграционные тесты API без запуска сервера |
| `pytest-cov`     | Измерение покрытия (целевой порог — 80%)      |
| `pytest-mock`    | Моки зависимостей (опционально)               |

### Сценарии тестирования

#### 4.1 Happy path
- Валидный `TelemetryPayload` → `200 OK`, `RiskScoreResponse` с корректными
  полями (`failure_probability` ∈ [0, 1], `risk_score` ∈ [0, 100]).
- Проверка маппинга `risk_level`: LOW (< 30), MEDIUM (30–59), HIGH (60–79),
  CRITICAL (≥ 80).

#### 4.2 Валидационные ошибки (4xx)
- Отсутствующее обязательное поле → `422` с понятным сообщением в `errors[]`.
- Выход за границы (`ge`/`le`/`gt`) → `422`.
- Неверный тип поля → `422`.
- Отсутствие `X-API-Key` или неверный ключ → `401`.
- **Не должно быть 500 на некорректном входе.**

#### 4.3 Граничные значения
- Минимальные допустимые значения всех признаков.
- Максимальные допустимые значения всех признаков.
- Float с высокой точностью, целочисленные значения (coercion).

#### 4.4 Недоступность модели (503)
- Файл модели отсутствует → `503 Service Unavailable`.
- Файл модели повреждён (corrupted) → `503`.
- `model.is_available() == False` → `503` даже при валидном запросе.
- В логах — `ERROR` с traceback, в теле ответа — человеко-читаемое сообщение.

#### 4.5 Обработка NaN / Inf
- Если на уровне признаков обнаружены NaN или Inf → `422` с полем-описанием.
- Это защитный check (defensive), т.к. Pydantic уже валидирует диапазон.

#### 4.6 Структурированное логирование
- Логи в JSON-формате (один объект на строку).
- Проверка, что валидационные ошибки логируются как `WARNING`, а не `ERROR`.
- В логах отсутствуют секреты (API-ключи, полные payload'ы).

### Целевое покрытие
- **Функциональное покрытие:** ≥ 80% строк в `app/main.py` и `app/model.py`.
- **Branch coverage:** критические ветки (if/else для risk_level, доступности
  модели, обработки ошибок) — 100%.

### Запуск
```bash
cd ml-service
pip install -r requirements.txt -r requirements-dev.txt
pytest tests/ -v --cov=app --cov-report=term-missing
```

### CI-интеграция
- Тесты ML-сервиса запускаются на каждом PR alongside Java-тестов.
- Команда: `cd ml-service && pytest tests/ -v --cov=app --cov-fail-under=80`
- Артефакты покрытия (XML) собираются для графика тренда покрытия.
