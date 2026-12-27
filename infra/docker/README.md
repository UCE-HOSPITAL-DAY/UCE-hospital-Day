# Local dependencies

| Service | Port | Notes |
|---------|------|-------|
| PostgreSQL | 5432 | Credentials come from `.env` |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |
| MongoDB | 27017 | Audit DB. Credentials come from `.env` |
| Redis | 6379 | Cache DB. Requires password from `.env` |
| Qdrant | 6333 (HTTP), 6334 (gRPC) | Vector DB. Requires API Key from `.env` |
| Backend | 8080 | Spring Boot API built from `backend/Dockerfile`; waits for PostgreSQL and Keycloak. Health at http://localhost:8080/health |

## Start

```bash
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps
```

The first `docker compose up -d` builds the backend image (a few minutes). After a backend code change, rebuild it with `docker compose up -d --build backend`. Check it with:

```bash
curl http://localhost:8080/health    # {"status":"UP",...}
```

Stop a backend started from the IDE before running this stack: both use port 8080 (or set `BACKEND_PORT` in `.env`). The backend validates Keycloak tokens whose issuer is `http://localhost:8081/realms/uce-day-hospital`; if you change `KEYCLOAK_PORT`, the issuer follows it.

## CI

Every pull request into `test` or `main` runs the `compose-health` job (`.github/workflows/compose-health.yml`). It:

1. Copies `.env.example` to `.env` inside the runner. The `change_me` values are only for CI; no real secrets are used.
2. Starts this stack with `docker compose -f infra/docker/docker-compose.yml up -d --build --wait --wait-timeout 600`. `--wait` fails the job if a service exits or does not become healthy within 10 minutes.
3. Checks that `curl -fsS http://localhost:8080/health` returns `"status":"UP"`.
4. On failure, prints `docker compose ps -a` and `docker compose logs --no-color` so the error is visible in the job log.
5. Always stops the stack with `docker compose ... down -v`.

The job has a 20-minute timeout. To reproduce it locally from the repository root (`cp -n` keeps an existing `.env`):

```bash
cp -n infra/docker/.env.example infra/docker/.env
docker compose -f infra/docker/docker-compose.yml up -d --build --wait --wait-timeout 600
curl -fsS http://localhost:8080/health | grep -q '"status":"UP"' && echo UP
docker compose -f infra/docker/docker-compose.yml down -v
```

> **Note:** `down -v` deletes the local volumes (`postgres_data`, `mongo_data`, `redis_data`, `qdrant_data`), so you lose your local databases and Keycloak users. Use `down` without `-v` to keep them.

## First user

The realm is imported without users. Open the host, choose **Register** on the sign-in page and read the verification email in Mailpit. If the sign-in page has no **Register** link, the realm was imported before registration was enabled: run `docker compose down -v` and start again to import the current realm.

Existing Keycloak instances do not reimport the realm: to let the mobile app (Capacitor, origin `https://localhost`) exchange its code for a token, add `https://localhost` to **Web origins** of the `hospital-mobile` client in the admin console.

## Demo users

`infra/keycloak/seed-demo-users.mjs` creates one synthetic user per role in the running Keycloak (it needs Node 20.6 or later):

| Role | User |
|------|------|
| PATIENT | `sofia.student@uce-demo.test` |
| PROFESSIONAL | `andrea.salazar@uce-demo.test` |
| ADMIN | `admin.demo@uce-demo.test` |

Set `DEMO_USER_PASSWORD` in `infra/docker/.env` (the password is never stored in the repository), then run from the repository root:

```bash
node --env-file=infra/docker/.env infra/keycloak/seed-demo-users.mjs
```

The script can be run again: it updates the users, resets their password and removes any other demo role from them. The professional and the administrator do not keep the default PATIENT role, so each user sees only its own access. For another Keycloak, set `KEYCLOAK_URL` (for example `<PUBLIC_URL>/keycloak`) together with `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD`.

### Mailpit (Development Only)
Mailpit is included as a local SMTP server for development. 
- Web interface to view emails: http://localhost:8025
- SMTP Port: 1025
*Note: This is used to verify user registration locally without sending real emails.*