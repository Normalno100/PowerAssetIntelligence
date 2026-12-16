# 🏭 AI-платформа интеллектуального управления активами электрических сетей

[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=java)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=spring)](https://spring.io/)
[![License](https://img.shields.io/badge/License-Proprietary-E91E63)]()

**Power Asset Intelligence** — это интеллектуальная цифровая платформа для мониторинга состояния оборудования электрических сетей, прогнозирования рисков отказов и оптимизации обслуживания активов с использованием технологий искусственного интеллекта.

## ✨ Основные возможности

- 📊 **Мониторинг оборудования** — телеметрия по температуре, нагрузке, напряжению, вибрации
- 🤖 **AI-анализ** — rule-based система оценки рисков и предиктивная модель (ML)
- 📈 **Прогноз отказов** — вероятность выхода из строя в ближайшие 30 дней
- 🎯 **Приоритизация** — ранжирование активов по уровню критичности
- 🔧 **История обслуживания** — полный аудит ремонтов и замененных компонентов
- 📋 **Отчёты и аналитика** — dashboard с метриками и инсайтами

---

## 🏗 Архитектура

Проект следует принципам **Clean Architecture** с разделением на слои:

```
┌─────────────────────────────────────────────────────────────┐
│                    Infrastructure                           │
│  ┌──────────┐  ┌──────────────┐  ┌───────────────────────┐ │
│  │ REST API │  │  Persistence │  │    Messaging (Kafka)  │ │
│  └──────────┘  └──────────────┘  └───────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
                         ↑
┌─────────────────────────────────────────────────────────────┐
│                     Application                             │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────────────┐ │
│  │ Use Cases    │  │ DTOs         │  │ Application Ports │ │
│  └──────────────┘  └──────────────┘  └───────────────────┘ │
└─────────────────────────────────────────────────────────────┘
                         ↑
┌─────────────────────────────────────────────────────────────┐
│                        Domain                               │
│  ┌─────────┐  ┌───────────┐  ┌─────────────┐  ┌──────────┐ │
│  │  Asset  │  │ Telemetry │  │ Maintenance │  │  Risk    │ │
│  └─────────┘  └───────────┘  └─────────────┘  └──────────┘ │
└─────────────────────────────────────────────────────────────┘
                         ↑
┌─────────────────────────────────────────────────────────────┐
│                         Core                                │
│  ┌──────────────────────────────────────────────────────┐  │
│  │        AI/ML Risk Engine (Rule-based + ML)           │  │
│  └──────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### Технологический стек

| Слой | Технологии |
|------|-----------|
| **Backend** | Java 21, Spring Boot 3.3.5, Spring Data JPA, Spring Kafka |
| **База данных** | PostgreSQL 16, Flyway migrations |
| **AI/ML** | Python 3.12, FastAPI, scikit-learn, Pandas |
| **Frontend** | React 18, TypeScript, Vite, Tailwind CSS, Chart.js |
| **Infrastructure** | Docker, Docker Compose, Kafka, Prometheus, Loki, Grafana |
| **Тестирование** | JUnit 5, Mockito, Testcontainers, MockMvc |

---

## 🚀 Быстрый старт

### Требования

- Docker и Docker Compose
- Java 21+ (для локальной разработки backend)
- Node.js 18+ (для frontend)
- Python 3.12+ (для ML-сервиса)

### Локальный запуск (Docker Compose)

```bash
# Клонирование репозитория
git clone <repository-url>
cd PowerAssetIntelligence

# 1. Создайте .env из шаблона
cp .env.example .env

# 2. Заполните все плейсхолдеры в `.env` реальными значениями:
#    - POSTGRES_PASSWORD  — пароль PostgreSQL (мин. 12 символов)
#    - SECURITY_JWT_SECRET — секрет JWT (мин. 32 символа, см. "Безопасность")
#    - ML_API_KEY          — ключ для межсервисной аутентификации
#    - GRAFANA_PASSWORD    — пароль Grafana (мин. 12 символов)
#
# Генерация надёжного пароля:
#   Windows PowerShell:
#     [Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Minimum 33 -Maximum 127 }) )
#   Linux / WSL:
#     openssl rand -base64 32
#   Python:
#     python -c "import secrets; print(secrets.token_urlsafe(32))"

# 3. Запуск всех сервисов
docker compose up -d --build
```

> **Внимание:** Запуск `docker compose up` без заполненного `.env` приведёт к ошибке инициализации контейнеров. Все чувствительные переменные должны быть явно указаны в `.env`. По умолчанию используется профиль `secured` с JWT-аутентификацией.

### Доступные сервисы

> **Внимание:** В профиле `secured` все сервисы, кроме frontend, доступны только через nginx-proxy или из внутренней сети Docker. Прямой доступ по портам 8080/8000/9090/3000 закрыт.

| Сервис | Порт | Описание |
|--------|------|----------|
| Frontend | `http://localhost:3001` | Web UI + nginx proxy |
| API (через proxy) | `/api/v1/...` | REST API (через frontend) |
| Grafana (через proxy) | `/grafana/...` | Визуализация (basic auth) |
| Prometheus (через proxy) | `/prometheus/...` | Метрики (basic auth) |
| ML (через proxy) | `/ml/...` | ML инференс (X-API-Key) |
| API Health | `/actuator/health` | Статус приложения (public) |
| Swagger UI | `/swagger-ui.html` | Документация API (public) |

### Остановка

```bash
docker compose down
```

### Просмотр логов

```bash
# Все сервисы
docker compose logs -f

# Конкретный сервис
docker compose logs -f app
docker compose logs -f ml-service
```

---

## 🔒 Безопасность

### Профили

| Профиль | Аутентификация API | ML API Key | Basic auth Grafana/Prometheus | Назначение |
|---------|-------------------|------------|-------------------------------|-----------|
| `dev` (по умолчанию) | ❌ Отключена | ❌ Отключён | ❌ Отключён | Локальная разработка |
| `secured` | ✅ JWT | ✅ Обязательный | ✅ Включён | Docker-окружение |

### Переключение профиля

```bash
# Dev — без аутентификации (локальная разработка)
SPRING_PROFILES_ACTIVE=dev docker compose up

# Secured — с аутентификацией (docker-окружение)
SPRING_PROFILES_ACTIVE=secured docker compose up
```

### Аутентификация Backend API (JWT)

При профиле `secured` все запросы к `/api/v1/**` требуют заголовок `Authorization: Bearer <token>`.

**Получение токена:**
```bash
curl -X POST http://localhost:3001/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

**Использование токена:**
```bash
curl http://localhost:3001/api/v1/assets \
  -H "Authorization: Bearer <token>"
```

**Дев-учётные данные:**
| Параметр | Значение |
|----------|----------|
| Username | `admin` |
| Password | `admin123` |

> В production: учётные данные хранятся в БД с BCrypt-хешированием.

### ML-сервис (X-API-Key)

ML-сервис проверяет заголовок `X-API-Key` для всех запросов, кроме `/health`.

```bash
# Без ключа → 401
curl http://localhost:3001/ml/health

# С ключом → 200
curl http://localhost:3001/ml/v1/predict \
  -H "X-API-Key: ml-dev-key-change-me" \
  -H "Content-Type: application/json" \
  -d '{"asset_id":"..."}'
```

### Grafana / Prometheus (Basic Auth)

Доступ через nginx-proxy по путям `/grafana/` и `/prometheus/`.

| Сервис | Логин | Пароль |
|--------|-------|--------|
| Grafana | `grafana` | `grafana123` |
| Prometheus | `prometheus` | `prom123` |

### Генерация секретов

```bash
# JWT Secret (мин. 32 символа)
openssl rand -hex 32

# ML API Key
openssl rand -hex 16
```

### Путь в production

- JWT → OAuth2 / OIDC (Keycloak, Auth0)
- Токены → httpOnly cookies вместо localStorage
- TLS → certbot / Let's Encrypt на nginx
- Секреты → HashiCorp Vault / AWS Secrets Manager
- Пользователи → User entity + BCrypt в PostgreSQL


---

## 📖 Использование API

### Управление активами

#### Создание актива

```http
POST /api/v1/assets
Content-Type: application/json

{
  "type": "TRANSFORMER",
  "name": "Трансформатор ТМ-1000/110",
  "installationDate": "2015-03-15",
  "location": "Подстанция 110кВ Северная",
  "manufacturer": "Завод Электросила",
  "criticality": "HIGH",
  "expectedServiceLifeYears": 30,
  "technicalParameters": {
    "power_kva": "1000",
    "voltage_kv": "110"
  }
}
```

#### Список активов

```http
GET /api/v1/assets?type=TRANSFORMER&status=ACTIVE&criticality=HIGH&location=Северная&page=0&size=20
```

#### Создание оценки риска

```http
POST /api/v1/assets/{assetId}/risk-assessments
```

Создаёт новую оценку риска для актива на основе текущей телеметрии, истории обслуживания и ML-модели.

**Ответ:** `RiskAssessmentDetailsResponse`
- `assessment` — объект `RiskAssessmentResponse` (см. ниже)
- `features` — `RiskFeaturesResponse` (снимок входных признаков, использованных для расчёта)

---

#### Последняя оценка риска

```http
GET /api/v1/assets/{assetId}/risk-assessments/latest
```

Возвращает последнюю (самую свежую) оценку риска для актива.

**Ответ:** `RiskAssessmentResponse`

| Поле | Тип | Описание |
|------|-----|----------|
| `id` | UUID | UUID оценки |
| `assetId` | UUID | UUID актива |
| `assessedAt` | Instant | Дата и время оценки |
| `riskScore` | BigDecimal (0–100) | Числовая оценка риска |
| `riskLevel` | RiskLevel | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `riskFactors` | List\<RiskFactorResponse\> | Массив структурированных факторов риска |
| `recommendations` | List\<String\> | Рекомендации по действию |
| `modelVersion` | String | Версия модели |
| `explanation` | String | Текстовое объяснение оценки |
| `createdAt` | Instant | Время создания записи |
| `snapshot` | RiskAssessmentSnapshotResponse | Снимок входных данных для аудита |

**Пример `riskFactors` (каждый элемент):**

| Поле | Тип | Описание |
|------|-----|----------|
| `code` | String | Код фактора (напр. `AGE_ABOVE_15_YEARS`) |
| `severity` | RiskFactorSeverity | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `description` | String | Человекочитаемое описание |
| `contribution` | BigDecimal | Вклад фактора в общий score |

---

#### Сравнение с предыдущей оценкой

```http
GET /api/v1/assets/{assetId}/risk-assessments/latest/comparison
```

Сравнивает последнюю оценку с предыдущей.

**Ответ:** `RiskAssessmentComparisonResponse`

| Поле | Тип | Описание |
|------|-----|----------|
| `currentScore` | BigDecimal | Текущий score |
| `previousScore` | BigDecimal | Предыдущий score |
| `scoreDelta` | BigDecimal | Разница (current − previous) |
| `currentLevel` | RiskLevel | Текущий уровень риска |
| `previousLevel` | RiskLevel | Предыдущий уровень риска |
| `direction` | RiskChangeDirection | `INCREASED`, `DECREASED`, `STABLE` |
| `factorChanges` | List\<RiskFactorChangeResponse\> | Изменения по каждому фактору |

---

#### История оценок (paginated)

```http
GET /api/v1/assets/{assetId}/risk-assessments?page=0&size=20&sort=assessedAt,desc
```

Возвращает страницу оценок риска для актива.

**Ответ:** `PageResult<RiskAssessmentResponse>`

| Поле | Тип | Описание |
|------|-----|----------|
| `content` | List\<RiskAssessmentResponse\> | Массив оценок |
| `page` | int | Номер страницы |
| `size` | int | Размер страницы |
| `totalElements` | long | Общее число оценок |
| `totalPages` | int | Общее число страниц |

---

#### Тренд риска

```http
GET /api/v1/assets/{assetId}/risk-assessments/trend?limit=20
```

`limit` — от 1 до 100 (по умолчанию 20).

**Ответ:** `RiskTrendResponse`

| Поле | Тип | Описание |
|------|-----|----------|
| `assetId` | UUID | UUID актива |
| `points` | List\<RiskTrendPoint\> | Точки истории |
| `currentScore` | BigDecimal | Текущий score |
| `previousScore` | BigDecimal | Предыдущий score |
| `totalChange` | BigDecimal | Общее изменение |
| `averageChange` | BigDecimal | Среднее изменение между оценками |
| `direction` | TrendDirection | `RISING`, `FALLING`, `STABLE` |

**Каждая точка (`RiskTrendPoint`):**

| Поле | Тип | Описание |
|------|-----|----------|
| `assessmentId` | UUID | UUID оценки |
| `assetId` | UUID | UUID актива |
| `assessedAt` | Instant | Время оценки |
| `riskScore` | BigDecimal | Score на момент оценки |
| `riskLevel` | RiskLevel | Уровень риска |
| `scoreChange` | BigDecimal | Изменение к предыдущей (null для первой) |
| `trend` | TrendDirection | Направление: `RISING`, `FALLING`, `STABLE` |

---

#### Топ самых рискованных активов

```http
GET /api/v1/risk-assessments/top-risky?page=0&size=20&sort=riskScore,desc
```

Возвращает самые рискованные активы, отсортированные по убыванию `riskScore`.

**Ответ:** `PageResult<RiskAssessmentResponse>` (такая же структура, как в «История оценок»).

### Загрузка телеметрии

```http
POST /api/v1/telemetry
Content-Type: application/json

{
  "assetId": "uuid-here",
  "timestamp": "2026-07-22T10:30:00Z",
  "temperatureCelsius": 85.5,
  "loadPercent": 92.0,
  "voltageKv": 112.3,
  "currentAmpere": 520.5,
  "vibrationMmSec": 4.2,
  "overheatingCount": 1,
  "sourceSensorId": "TEMP_SENSOR_001",
  "externalTelemetryId": "TELEM-20260722-001"
}
```

---

## 🧠 AI/ML модуль

### Rule-based система

На первом этапе используется система правил для оценки рисков:

```
Если возраст > 15 лет И температура > 80°C И ремонтов > 3/год → РИСК = CRITICAL
Если нагрузка > 90% И частые перегревы → Проверка системы охлаждения
Если температура > 95°C → Немедленная проверка
```

### ML-модель

В перспективе — обученная модель на основе scikit-learn для прогнозирования вероятности отказа.

#### Обучение модели

```bash
cd ml-service
python train.py
```

#### ML API эндпоинты

```http
GET /health              # Статус сервиса
GET /metrics             # Prometheus-метрики
POST /v1/predict         # Предсказание вероятности отказа
```

##### Prometheus-метрики ML-сервиса

| Метрика | Тип | Описание |
|---------|-----|----------|
| `ml_prediction_requests_total` | Counter | Общее число запросов предсказания |
| `ml_prediction_errors_total{error_type}` | Counter | Число ошибок предсказания по типу |
| `ml_prediction_duration_seconds` | Histogram | Время выполнения предсказания |


---

## 🧪 Тестирование

### Unit-тесты

```bash
mvn test
```

### Integration-тесты

```bash
mvn verify -Pintegration-tests
```

### Покрытие кода

```bash
mvn clean test jacoco:report
# Отчет: target/site/jacoco/index.html
```

### Тестовая стратегия

- **Unit tests** — бизнес-логика, маппинг, валидация
- **Integration tests** — API контракты, провязка сервисов
- **Kafka tests** — producer/consumer paths
- **Database tests** — constraints, миграции, запросы

---

## 📚 Документация

- [Техническое задание](#Техническое%20задание%20(ТЗ).txt)
- [План развития](#План%20развития%20проекта)
- [Clean Architecture compliance](docs/clean-architecture-compliance.md)
- [Test Strategy](docs/testing/TEST_STRATEGY.md)

---

## 🛠 Локальная разработка

### Backend (Java)

```bash
# Сборка без тестов
mvn clean package -DskipTests

# Запуск в IDE
# PowerAssetIntelligenceApplication.java

# Запуск через Maven
mvn spring-boot:run
```

### Frontend (React)

```bash
cd frontend

# Установка зависимостей
npm install

# Запуск dev-сервера
npm run dev

# Сборка
npm run build

# Превью сборки
npm run preview
```

### ML Service (Python)

```bash
cd ml-service

# Установка зависимостей
pip install -r requirements.txt

# Обучение модели
python train.py

# Запуск API
uvicorn app.main:app --reload --port 8000
```

---

## 📊 Основные сущности

### Asset (Актив)

```java
- id: UUID
- type: AssetType (TRANSFORMER, SUBSTATION, CIRCUIT_BREAKER, etc.)
- name: String
- installationDate: LocalDate
- status: AssetStatus (ACTIVE, WARNING, CRITICAL, etc.)
- location: String
- manufacturer: String
- criticality: AssetCriticality (LOW, MEDIUM, HIGH, CRITICAL)
- expectedServiceLifeYears: Integer
- technicalParameters: Map<String, String>
```

### TelemetryRecord

```java
- id: UUID
- assetId: UUID
- timestamp: Instant
- temperatureCelsius: BigDecimal
- loadPercent: BigDecimal
- voltageKv: BigDecimal
- currentAmpere: BigDecimal
- vibrationMmSec: BigDecimal
- overheatingCount: Integer
```

### RiskAssessment (API DTO)

```java
// RiskAssessmentResponse
- id: UUID
- assetId: UUID
- assessedAt: Instant
- riskScore: BigDecimal (0-100)
- riskLevel: RiskLevel (LOW, MEDIUM, HIGH, CRITICAL)
- riskFactors: List<RiskFactorResponse>  // code, severity, description, contribution
- recommendations: List<String>
- modelVersion: String
- explanation: String
- createdAt: Instant
- snapshot: RiskAssessmentSnapshotResponse  // входные данные для аудита

// RiskFactorResponse
- code: String  // напр. AGE_ABOVE_15_YEARS
- severity: RiskFactorSeverity (LOW, MEDIUM, HIGH, CRITICAL)
- description: String
- contribution: BigDecimal

// RiskAssessmentSnapshotResponse
- assetType: AssetType
- assetStatus: AssetStatus
- criticality: AssetCriticality
- assetAgeYears: int
- latestTemperatureCelsius: BigDecimal
- latestLoadPercent: BigDecimal
- latestOverheatingCount: Integer
- repairsLastYear: long
- averageTemperatureCelsius: BigDecimal
- maxTemperatureCelsius: BigDecimal
- averageLoadPercent: BigDecimal
- maxLoadPercent: BigDecimal
- overheatingEventsLast24Hours: long
- temperatureTrendCelsiusPerHour: BigDecimal
- loadTrendPercentPerHour: BigDecimal
```

---

## 📡 Мониторинг и алертинг

### Prometheus

Prometheus собирает метрики из Spring Boot Actuator (`/actuator/prometheus`) и
ML-сервиса (`/health`). Правила алертинга находятся в
[`ops/prometheus/prometheus-rules.yml`](ops/prometheus/prometheus-rules.yml).

#### Загруженные правила

| Алерт | Severity | Для | Порог |
|-------|----------|-----|-------|
| `ServiceDown` | critical | Любой сервис (`up == 0`) | 2 мин |
| `HighErrorRate` | critical | Spring Boot 5xx | > 5% за 5 мин |
| `HighLatencyP95` | warning | Spring Boot p95 latency | > 2.0s за 10 мин |
| `JvmMemoryHigh` | warning | JVM heap | > 85% за 5 мин |
| `JvmGcOverhead` | warning | GC pause time | > 10% за 10 мин |
| `DatabaseConnectionPoolExhaustion` | warning | HikariCP connections | > 80% за 5 мин |
| `MlServiceDown` | critical | ML-сервис (`up == 0`) | 2 мин |

> **TODO:** `DiskSpaceLow`, `HighKafkaConsumerLag`, `MlPredictionErrorRate` —
> требуют добавления соответствующих exporter'ов (node_exporter, Kafka exporter,
> prometheus-fastapi-instrumentator).

#### Проверка правил

```bash
# Локально (если установлен promtool)
promtool check rules ops/prometheus/prometheus-rules.yml

# В UI Prometheus → Rules → проверка статуса правил
# Правила должны быть видны с статусом "active".
```

### Уведомления

Alertmanager в текущем Docker Compose стеке **отсутствует**. Алерты видны
в интерфейсе Prometheus (`/prometheus/-/rules`) и в Grafana (если подключён
Prometheus datasource).

#### Варианты настройки уведомлений

| Окружение | Решение | Описание |
|-----------|---------|----------|
| **Dev / локальная разработка** | Grafana Unified Alerting | Включается через `GF_ALERTING_ENABLED=true` в переменных Grafana. Уведомления идут в Grafana-notifications (email, webhook). Простая настройка, подходит для dev. |
| **Production** | Alertmanager | Выделенный сервис для маршрутизации алертов. Интеграция с Slack, PagerDuty, email, OpsGenie. Конфигурация в `alertmanager.yml`, подключение через `alerting:` секцию в `prometheus.yml`. |

##### Dev: Grafana Unified Alerting

```yaml
# docker-compose.yml — добавить в сервис grafana:
environment:
  GF_ALERTING_ENABLED: "true"
  GF_ALERTING_NOTIFICATIONS_RECEIVERS: "grafana-default-email"
```

##### Prod: Alertmanager (шаблон)

```yaml
# ops/alertmanager/alertmanager.yml (не добавлен в репозиторий)
global:
  resolve_timeout: 5m

route:
  group_by: ['alertname', 'severity']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  receiver: 'slack-critical'
  routes:
    - match:
        severity: critical
      receiver: 'slack-critical'
      repeat_interval: 1h
    - match:
        severity: warning
      receiver: 'slack-warning'
      repeat_interval: 4h

receivers:
  - name: 'slack-critical'
    slack_configs:
      - channel: '#alerts-critical'
        send_resolved: true
  - name: 'slack-warning'
    slack_configs:
      - channel: '#alerts-warning'
        send_resolved: true
```

> **Runbook-плейсхолдеры:** В annotations алертов указаны ссылки вида
> `https://wiki.internal/runbooks/<alert-name>`. Замените их на реальные
> runbook'и по мере разработки.

---

## 🔄 CI/CD

Текущий статус: 🚧 В разработке

Планируемые этапы:
1. Локальная разработка и тестирование
2. GitHub Actions для CI (build, test, lint)
3. Docker push в registry
4. Деплой в K8s через Helm

---

## 📝 План развития

### Этап 1 (MVP) — ✅ Завершено
- [x] Управление активами
- [x] Телеметрия и Kafka
- [x] Rule-based AI
- [x] REST API и Swagger
- [x] Docker infrastructure

### Этап 2 — В разработке
- [ ] Frontend dashboard
- [ ] Аналитика и отчёты
- [ ] Интеграция с внешними системами
- [ ] Экспорт данных (CSV, Excel)

### Этап 3 — Планируется
- [ ] Обученные ML-модели
- [ ] Anomaly detection
- [ ] Predictive analytics
- [ ] Explainable AI (SHAP/LIME)
- [ ] Microservices с event-driven архитектурой

---

## ⚠️ Отличия dev-стенда от прод-требований

Текущий `docker-compose.yml` рассчитан на **локальную разработку и тестирование**.
Ниже — ключевые ограничения и инструкции по адаптации под production.

### Kafka

| Параметр | Dev (текущий) | Production |
|----------|---------------|------------|
| Брокеры | 1 (single-broker, image `bitnamilegacy/kafka:3.7.0`) | 3+ брокеров в K8s / VM-кластере |
| `offsets.topic.replication.factor` | `1` | `3` |
| `transaction.state.log.replication.factor` | `1` | `3` |
| `transaction.state.log.min.isr` | `1` | `2` |
| `min.insync.replicas` (топики) | не задан (default 1) | `2` |
| `num.partitions` | default (1) | `3–12` в зависимости от throughput |

**Что менять для production:**
1. Заменить single-broker на 3-нодовый кластер (Helm-чарт Confluent/Kafka, Strimzi в K8s, или мануальный Docker Compose с 3 брокерами).
2. Установить `RF=3` для системных топиков (offsets, transactions).
3. Настроить `min.insync.replicas=2` глобально или на уровне топов.
4. Увеличить `KAFKA_CFG_LOG_RETENTION_HOURS` до 720–2160 (30–90 дней) в зависимости от compliance.

> Код в `docker-compose.yml` помечен комментарием `DEV-ONLY` — см. сервис `kafka`.

### Prometheus

| Параметр | Dev (текущий) | Production |
|----------|---------------|------------|
| `retention.time` | `14d` (переменная `PROMETHEUS_RETENTION`) | `30–90d` |
| Хранилище | local volume (`prometheus-data`) | local SSD / S3 (via Thanos/Cortex) |
| Alertmanager | отсутствует | обязательный |

**Оценка дискового пространства:**

| Метрик | Запись / день | 30 дней | 90 дней |
|--------|--------------|---------|---------|
| 1 000 | ~500 МБ | ~15 ГБ (сжатие ~5 ГБ) | ~45 ГБ (~15 ГБ) |
| 10 000 | ~5 ГБ | ~150 ГБ (~50 ГБ) | ~450 ГБ (~150 ГБ) |

> Для production с 10k+ метрик — рассмотреть Thanos или Cortex для объектного хранилища.

> Значение по умолчанию задаётся через `PROMETHEUS_RETENTION` в `.env` (default `14d`).

### Loki

| Параметр | Dev (текущий) | Production |
|----------|---------------|------------|
| Replication factor | `1` | `2–3` |
| Compactor | **отключён** (`disabled: true`) | включён (`disabled: false`) |
| Object storage | filesystem (local volume) | S3 / GCS / Azure Blob |
| Retention | `336h` (14 дней) | настраивается через `limits_config.retention_period` |

**Почему compactor отключён:**
В single-replica конфигурации нет дубликатов индексов — compaction бесполезна и только потребляет ресурсы.
Для production с multi-replica и object storage compactor необходим для:
- удаления старых чанков (compaction)
- принудительного удаления логов по `retention_enabled: true`

---

## 🤝 Вклад в проект

Мы приветствуем вклад! Пожалуйста:

1. Форкните репозиторий
2. Создайте ветку (`git checkout -b feature/AmazingFeature`)
3. Закоммитьте изменения (`git commit -m 'Add some AmazingFeature'`)
4. Отправьте в ветку (`git push origin feature/AmazingFeature`)
5. Откройте Pull Request

---

## 📄 Лицензия

Этот проект является проприетарным. Все права защищены © Power Asset Intelligence 2026.

---

## 📞 Поддержка

Для вопросов и предложений создавайте issues в репозитории проекта или свяжитесь с командой разработки.

---

**Спасибо за использование Power Asset Intelligence!** 🚀
