# Local dependencies

| Service | Port | Notes |
| --- | --- | --- |
| PostgreSQL | 5432 | Credentials come from `.env` |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |
| MongoDB | 27017 | Audit DB. Credentials come from `.env` |
| Redis   | 6379  | Cache DB. Requires password from `.env` |
| Qdrant  | 6333 (HTTP), 6334 (gRPC) | Vector DB. Requires API Key from `.env` |

## Start

```bash
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps
```

Both services must show `healthy`. Keycloak can take about a minute on the first start.

## Stop



```bash
docker compose down     # keeps the data
docker compose down -v  # deletes the data
```

See [Local Setup](../../README.md#local-setup) for the full startup steps.

### Keycloak Test Users (Synthetic Data)
The realm import creates the following test users (password: `Test1234!`):
- `patient.test` (Role: PATIENT)
- `professional.test` (Role: PROFESSIONAL)
- `admin.test` (Role: ADMIN)

*Note: Public self-registration is enabled and automatically assigns the `PATIENT` role.*