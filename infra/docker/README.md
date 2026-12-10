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

## First user

The realm is imported without users. Open the host, choose **Register** on the sign-in page and read the verification email in Mailpit. If the sign-in page has no **Register** link, the realm was imported before registration was enabled: run `docker compose down -v` and start again to import the current realm.

Existing Keycloak instances do not reimport the realm: to let the mobile app (Capacitor, origin `https://localhost`) exchange its code for a token, add `https://localhost` to **Web origins** of the `hospital-mobile` client in the admin console.

### Mailpit (Development Only)
Mailpit is included as a local SMTP server for development. 
- Web interface to view emails: http://localhost:8025
- SMTP Port: 1025
*Note: This is used to verify user registration locally without sending real emails.*