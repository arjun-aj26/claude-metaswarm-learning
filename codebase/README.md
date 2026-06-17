# Enterprise CRM — Local Development Guide

A multi-tenant Enterprise CRM built with Spring Boot 3 (Java 21) and Angular 17. Covers the full sales pipeline: Leads → Accounts → Contacts → Opportunities → Activities.

---

## Prerequisites

| Tool | Version | Purpose |
|------|---------|---------|
| Docker Desktop | 4.x+ | Database, Redis, full-stack compose |
| Java (JDK) | 21+ | Backend (if running outside Docker) |
| Maven | 3.9+ | Backend build (or use included `./mvnw`) |
| Node.js | 18+ | Frontend |
| npm | 9+ | Frontend dependencies |
| OpenSSL | any | JWT key generation (one-time) |

---

## Option A — Full Stack via Docker Compose (Recommended)

Runs everything: PostgreSQL, Redis, Spring Boot API, Nginx, Prometheus, Grafana.

### 1. Generate JWT keys (one-time)

```bash
cd codebase/crm-backend
bash scripts/generate-jwt-keys.sh
# Writes keys to src/main/resources/keys/
# jwt-private.pem  ← never commit this
# jwt-public.pem   ← safe to commit
```

### 2. Create the backend `.env` file

```bash
# codebase/crm-backend/.env
cat > crm-backend/.env <<'EOF'
JWT_ISSUER=http://localhost:8080
JWT_AUDIENCE=crm-api
JWT_PUBLIC_KEY_PATH=classpath:keys/jwt-public.pem
LOG_LEVEL_CRM=DEBUG
LOG_LEVEL_SQL=WARN
EOF
```

### 3. Start the stack

```bash
cd codebase
docker compose up -d
```

Docker Compose brings up:

| Service | URL | Credentials |
|---------|-----|-------------|
| **Angular frontend** | http://localhost:80 | — |
| **Spring Boot API** | http://localhost:8080 | — |
| **Swagger UI** | http://localhost:8080/swagger-ui | — |
| **PostgreSQL** | localhost:5432 | crm_app / dev_password |
| **Redis** | localhost:6379 | — |
| **Prometheus** | http://localhost:9090 | — |
| **Grafana** | http://localhost:3000 | admin / admin |

> The frontend is NOT served by Angular dev server in this mode — it needs to be built separately (see Option B for live-reload dev). In full Docker mode, the Nginx container serves the static Angular build. If you haven't built the frontend yet, access the API directly at port 8080.

### 4. Watch logs

```bash
docker compose logs -f crm-api        # Spring Boot logs
docker compose logs -f postgres        # DB logs
```

### 5. Stop

```bash
docker compose down            # stop containers, keep volumes
docker compose down -v         # stop + delete all data volumes
```

---

## Option B — Local Development (Hot Reload)

Best for active development: database runs in Docker, backend and frontend run natively for fast hot-reload.

### Step 1 — Start only the infrastructure

```bash
cd codebase
docker compose up -d postgres redis
```

### Step 2 — Generate JWT keys (one-time)

```bash
cd codebase/crm-backend
bash scripts/generate-jwt-keys.sh
```

### Step 3 — Start the Spring Boot backend

```bash
cd codebase/crm-backend

# Using Maven wrapper (no local Maven needed)
./mvnw spring-boot:run \
  -Dspring-boot.run.jvmArguments="-DSPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/crmdb \
  -DSPRING_DATASOURCE_USERNAME=crm_app \
  -DSPRING_DATASOURCE_PASSWORD=dev_password \
  -DREDIS_HOST=localhost \
  -DREDIS_PORT=6379"
```

Or set environment variables and run:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/crmdb
export SPRING_DATASOURCE_USERNAME=crm_app
export SPRING_DATASOURCE_PASSWORD=dev_password
export REDIS_HOST=localhost
export REDIS_PORT=6379

./mvnw spring-boot:run
```

Backend starts at: **http://localhost:8080**
Swagger UI: **http://localhost:8080/swagger-ui**
Health check: **http://localhost:8080/actuator/health**

### Step 4 — Start the Angular frontend

```bash
cd codebase/crm-frontend

# Install dependencies (first time only)
npm install

# Start dev server with hot reload
npm start
```

Frontend starts at: **http://localhost:4200**

> The Angular proxy config sends `/api/**` requests to `http://localhost:8080`. If you don't have a `proxy.conf.json`, add one (see below).

**Add proxy config** (`codebase/crm-frontend/proxy.conf.json`):

```json
{
  "/api": {
    "target": "http://localhost:8080",
    "secure": false,
    "changeOrigin": true
  }
}
```

Then update `package.json` start script:

```json
"start": "ng serve --port 4200 --proxy-config proxy.conf.json"
```

---

## First Login

The application uses multi-tenant auth. You need a tenant slug to log in.

1. Open **http://localhost:4200** (dev) or **http://localhost** (Docker)
2. Enter:
   - **Email**: your registered email
   - **Password**: your password
   - **Tenant**: your tenant slug (e.g. `acme`, `demo`)
3. Click **Sign In**

> For local development, use the Swagger UI at http://localhost:8080/swagger-ui to create a tenant and first user via the `/api/v1/auth/register` endpoint.

---

## Running Tests

### Frontend (Angular / Karma + Jasmine)

```bash
cd codebase/crm-frontend

# Run tests once (headless)
npm test

# Run with coverage report
npm run test -- --code-coverage
# Coverage report → coverage/crm-frontend/index.html
```

### Backend (Maven / JUnit 5)

```bash
cd codebase/crm-backend

# Run all tests
./mvnw test

# Run tests for a single module
./mvnw test -pl crm-lead

# Run with coverage (JaCoCo)
./mvnw verify
```

---

## Build for Production

### Frontend

```bash
cd codebase/crm-frontend
npm run build
# Output → dist/crm-frontend/
```

### Backend (fat JAR)

```bash
cd codebase/crm-backend
./mvnw package -DskipTests
# Output → crm-bootstrap/target/crm-bootstrap-*.jar
```

### Full Docker image

```bash
cd codebase
docker compose build crm-api
```

---

## Project Structure

```text
codebase/
├── crm-backend/                  # Spring Boot 3 multi-module Maven
│   ├── crm-common/               # Shared: exceptions, models, multitenancy, security
│   ├── crm-account/              # Accounts + Contacts domain
│   ├── crm-lead/                 # Leads domain
│   ├── crm-opportunity/          # Opportunities + Pipelines domain
│   ├── crm-activity/             # Activities + Tasks domain
│   ├── crm-bootstrap/            # Main application entrypoint + config
│   │   └── src/main/resources/
│   │       ├── application.yml   # All config (datasource, JWT, Redis, CORS)
│   │       ├── keys/             # JWT RSA key pair (generated, gitignored)
│   │       └── db/migration/     # Flyway SQL migrations
│   ├── scripts/
│   │   └── generate-jwt-keys.sh  # One-time RSA key generation
│   └── Dockerfile
│
├── crm-frontend/                 # Angular 17 standalone components
│   ├── src/app/
│   │   ├── core/                 # Auth service, interceptors, models, guards
│   │   ├── features/             # Feature modules (leads, accounts, etc.)
│   │   ├── shared/               # Pipes, components (StatusBadge, ConfirmDialog)
│   │   └── layout/               # Shell, topbar, sidebar
│   └── package.json
│
├── docker-compose.yml            # Full local stack
└── observability/
    └── prometheus.yml            # Metrics scrape config
```

---

## Key API Endpoints

| Resource | Endpoint |
|----------|----------|
| Auth | `POST /api/v1/auth/login` |
| Leads | `GET/POST /api/v1/leads` |
| Accounts | `GET/POST /api/v1/accounts` |
| Contacts | `GET/POST /api/v1/accounts/{id}/contacts` |
| Opportunities | `GET/POST /api/v1/opportunities` |
| Activities | `GET/POST /api/v1/activities` |
| Pipelines | `GET/POST /api/v1/pipelines` |
| Health | `GET /actuator/health` |
| Metrics | `GET /actuator/prometheus` |
| API Docs | `GET /swagger-ui` |

---

## Troubleshooting

**Backend fails to start — "could not connect to server"**
PostgreSQL isn't ready. Run `docker compose up -d postgres` and wait for `pg_isready`.

**Frontend shows blank screen after login**
Check browser console for CORS errors. Ensure `CORS_ALLOWED_ORIGINS=http://localhost:4200` is set in the backend environment.

**JWT errors on API calls**
The public key at `crm-backend/src/main/resources/keys/jwt-public.pem` is missing or mismatched. Re-run `generate-jwt-keys.sh`.

**Flyway migration fails**
Schema drift. Run `docker compose down -v` to wipe the database, then restart — Flyway will replay all migrations clean.

**`ng serve` port 4200 already in use**
`npm start -- --port 4201` and update the proxy target accordingly.
