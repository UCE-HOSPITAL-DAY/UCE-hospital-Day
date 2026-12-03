# Local dependencies

| Service | Port | Notes |
|---------|------|-------|
| PostgreSQL | 5432 | Credentials come from `.env` |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |
| MongoDB | 27017 | Audit DB. Credentials come from `.env` |
| Redis | 6379 | Cache DB. Requires password from `.env` |
| Qdrant | 6333 (HTTP), 6334 (gRPC) | Vector DB. Requires API Key from `.env` |

## Start

```bash
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps
```

## First user

The realm is imported without users. Open the host, choose **Register** on the sign-in page and read the verification email in Mailpit. If the sign-in page has no **Register** link, the realm was imported before registration was enabled: run `docker compose down -v` and start again to import the current realm.

### Mailpit (Development Only)
Mailpit is included as a local SMTP server for development. 
- Web interface to view emails: http://localhost:8025
- SMTP Port: 1025
*Note: This is used to verify user registration locally without sending real emails.*