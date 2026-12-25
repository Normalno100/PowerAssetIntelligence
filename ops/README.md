# Production-ready Infrastructure (Docker Compose)

## Stack
- PostgreSQL 16 (persistent volume + healthcheck)
- Kafka (KRaft mode, internal + external listeners)
- Spring Boot API (`app`)
- Python ML Service (`ml-service`)
- Prometheus (metrics scraping + alert rules)
- Loki + Fluent Bit (centralized log collection)
- Grafana (metrics/log visualization)
- Nginx frontend container (SPA + reverse proxy + TLS termination)

## Prerequisites
- Docker Engine with Docker Compose v2 (`docker compose`)
- `openssl` (used by `ops/scripts/gen-certs.sh`)

## First-time setup

1. Create the environment file and set real secrets:
   ```bash
   cp .env.example .env
   ```
   At minimum change `POSTGRES_PASSWORD`, `SECURITY_JWT_SECRET` (generate with
   `openssl rand -hex 32`), `ML_API_KEY` and `GRAFANA_PASSWORD`. Optional port
   overrides: `FRONTEND_PORT` (default `3001`), `FRONTEND_PORT_SSL` (default
   `3002`).

2. Generate the local TLS certificate and basic-auth credentials required by
   `docker-compose.yml`:
   ```bash
   bash ops/scripts/gen-certs.sh
   ```
   The script creates:
   - `ops/nginx/ssl/server.crt` and `ops/nginx/ssl/server.key` — self-signed
     certificate for `localhost` / `127.0.0.1`
   - `ops/nginx/.htpasswd` — basic-auth credentials for `/grafana/` and
     `/prometheus/`

   For non-interactive runs, pass the password via environment:
   ```bash
   HTPASSWD_USER=admin HTPASSWD_PASSWORD='change-me' bash ops/scripts/gen-certs.sh
   ```

   Optional overrides: `CERT_CN`, `CERT_EXTRA_SAN` (e.g.
   `DNS:dev.example.com,IP:10.0.0.5`), `CERT_DAYS`, `HTPASSWD_USER`.

   These generated files are ignored by git. Use `--force` to regenerate them:
   ```bash
   bash ops/scripts/gen-certs.sh --force
   ```

3. Start the stack:
   ```bash
   docker compose up -d --build
   docker compose ps
   ```
   Wait until `app`, `ml-service`, `postgres` and `grafana` report `healthy`.

## Endpoints

Only the frontend container publishes ports: `3001` (HTTP) and `3002` (HTTPS).
The nginx server redirects HTTP (`3001`) to HTTPS (`3002`) with a `301`.

| Service | URL | Notes |
|---|---|---|
| Frontend (SPA) | `https://localhost:3002/` | Self-signed certificate — accept the browser warning locally |
| HTTP redirect | `http://localhost:3001/` | Always `301` → `https://localhost:3002/...` |
| API | `https://localhost:3002/api/v1/` | Proxied to `app:8080`; e.g. login at `POST /api/v1/auth/login` |
| Grafana | `https://localhost:3002/grafana/` | HTTP Basic auth using `ops/nginx/.htpasswd` |
| Prometheus | `https://localhost:3002/prometheus/` | HTTP Basic auth using `ops/nginx/.htpasswd` |
| ML Service | `https://localhost:3002/ml/` | Proxied to `ml-service:8000`; API key required for protected routes |

PostgreSQL, Kafka, Loki, `app:8080` and `ml-service:8000` are not published on
the host; they are reachable only inside the Compose network.

Health checks run inside the containers. To inspect them manually:
```bash
docker compose exec app wget -qO- http://localhost:8080/actuator/health/readiness
docker compose exec ml-service curl -f http://localhost:8000/health
docker compose exec postgres pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"
```

## Notes
- Adjust credentials and ports via `.env`.
- The generated certificate and `.htpasswd` are for local development only.
  For production, use certificates from a trusted CA (for example Let's
  Encrypt) and a secrets manager instead of `.env` files committed to a host.
- `SPRING_PROFILES_ACTIVE` defaults to `secured`; the API expects JWT for all
  endpoints except `/api/v1/auth/login`, health probes and `/actuator/prometheus`.
- Log retention is configured in Loki (`336h`) and Docker json-file rotation
  (`10m x 5 files`).
