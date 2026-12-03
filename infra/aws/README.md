# Sprint 2 deployment on EC2 (interim)

Backend, Keycloak and PostgreSQL run on one EC2 instance with Docker Compose, behind Caddy with automatic HTTPS. This is the interim walking skeleton; the high-availability design in Confluence (CI/CD & High Availability) remains the target.

| Service | Public URL | Notes |
| --- | --- | --- |
| Backend | `https://api.<BASE_DOMAIN>` | `/health` once DP-172 is merged |
| Keycloak | `https://auth.<BASE_DOMAIN>` | Realm `uce-day-hospital` imported on first start |
| PostgreSQL | Not public | Internal Docker network only |

`BASE_DOMAIN` is a temporary [sslip.io](https://sslip.io) hostname for the Elastic IP, written with dashes: Elastic IP `3.85.12.34` becomes `3-85-12-34.sslip.io`. When the instructor assigns the domain, change `BASE_DOMAIN` (DP-292).

## Security group

| Port | Source | Why |
| --- | --- | --- |
| 22 | Your own IP only | SSH |
| 80 | 0.0.0.0/0 | HTTPS certificate challenge and redirect |
| 443 | 0.0.0.0/0 | HTTPS |

Do not open 5432 or 8080.

## Deploy

The instance is only started for tests and presentations, to stay within the budget.

```bash
# 1. Start the instance in the AWS console and connect by SSH.
# 2. First time only:
git clone https://github.com/UCE-HOSPITAL-DAY/UCE-hospital-Day.git
cd UCE-hospital-Day
git switch test              # the deployment files live on test
cd infra/aws
cp .env.example .env
nano .env            # set BASE_DOMAIN and long random passwords            

# 3. Every deployment (take the backups in the runbook first):
git pull
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
```

## Verify

```bash
curl -s -o /dev/null -w "%{http_code}\n" https://auth.<BASE_DOMAIN>/realms/uce-day-hospital
curl https://api.<BASE_DOMAIN>/health     # after DP-172 is merged
```

## Stop

```bash
docker compose -f docker-compose.prod.yml down    # keeps the data
```

Then stop the instance in the AWS console. See the Backup and Rollback Runbook in Confluence before any deployment.
