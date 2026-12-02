# Local dependencies
| Service | Port | Notes |
|---|---|---|
| PostgreSQL | 5432 | Credentials come from `.env` |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |
| MongoDB | 27017 | Audit DB. Credentials come from `.env` |
| Redis | 6379 | Cache DB. Requires password from `.env` |
| Qdrant | 6333 (HTTP), 6334 (gRPC) | Vector DB. Requires API Key from `.env` |

## Start
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps

The 5 services (PostgreSQL, Keycloak, MongoDB, Redis, Qdrant) must show `healthy`.