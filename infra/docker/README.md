# Local dependencies

| Service | Port | Notes |
| --- | --- | --- |
| PostgreSQL | 5432 | Credentials come from `.env` |
| Keycloak | 8081 | Admin console at http://localhost:8081; realm `uce-day-hospital` is imported on first start |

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
