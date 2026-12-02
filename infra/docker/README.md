# Local dependencies
| Service | Port | Notes |
| ------- | ---- | ----- |
| PostgreSQL | 5432 | Credentials come from `.env` |
## Start
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps
The `postgres` service must show `healthy`.
## Stop
docker compose down # keeps the data
docker compose down -v # deletes the data