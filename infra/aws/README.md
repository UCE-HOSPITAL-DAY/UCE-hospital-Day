# Sprint 2 deployment on EC2 (interim)

Backend, Keycloak and PostgreSQL run on one EC2 instance with Docker Compose, behind Caddy with automatic HTTPS. This is the interim walking skeleton; the high-availability design in Confluence (CI/CD & High Availability) remains the target.

| Service | Public URL | Notes |
| --- | --- | --- |
| Backend | `https://api.<BASE_DOMAIN>` | `/health` is public. Flyway migrates the database at startup |
| Keycloak | `https://auth.<BASE_DOMAIN>` | Realm `uce-day-hospital` imported on first start, **without users** |
| PostgreSQL | Not public | Internal Docker network only |
| Web host (`apps/host`) | Not deployed | Blocked by CloudFront in the AWS Academy Learner Lab; see "Not deployed yet" |

`BASE_DOMAIN` is a temporary [sslip.io](https://sslip.io) hostname for the Elastic IP, written with dashes: Elastic IP `3.85.12.34` becomes `3-85-12-34.sslip.io`. The Elastic IP does not change when the instance is stopped, so `BASE_DOMAIN` stays valid. When the instructor assigns the domain, change `BASE_DOMAIN` (DP-292).

## Security group

| Port | Source | Why |
| --- | --- | --- |
| 22 | Your own IP only (**My IP**) | SSH |
| 80 | 0.0.0.0/0 | HTTPS certificate challenge and redirect |
| 443 | 0.0.0.0/0 | HTTPS |

Do not open 5432 or 8080.

Your public IP changes when you change network. If SSH ends in `Connection timed out`, edit the port 22 rule and set the source to **My IP** again.

## Deploy

The instance is only started for tests and presentations, to stay within the budget.

```bash
# 1. Start the Learner Lab, start the instance in the AWS console and connect by SSH.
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

The passwords in `.env` must match the GitHub Secrets of the environment; see [SECRETS.md](../SECRETS.md) for the names, who rotates them and the extra step some of them need. Never paste the values in chat, issues or commits.

Keep `POSTGRES_DB=uce_day_hospital` in `.env`: the backend connects to that database and runs the Flyway migrations on startup. The backend receives `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` from the compose file and waits for PostgreSQL to be healthy.

Token validation (DP-300): the backend receives `KEYCLOAK_ISSUER_URI` (`https://auth.<BASE_DOMAIN>/realms/uce-day-hospital`, it must match the token `iss` claim), `KEYCLOAK_JWK_SET_URI` (internal Keycloak URL) and `KEYCLOAK_AUDIENCE` (`hospital-api`). They are derived from `BASE_DOMAIN`, so no extra value is needed in `.env`.

To allow a new web origin, set `CORS_ALLOWED_ORIGINS` (comma separated) in `.env`. The default list covers `http://localhost:5173`, Tauri and Capacitor.

## Verify

```bash
docker compose -f docker-compose.prod.yml logs backend | grep -E "Flyway|migration|Started|ERROR"
curl -s https://api.<BASE_DOMAIN>/health
curl -s -o /dev/null -w "%{http_code}\n" https://auth.<BASE_DOMAIN>/realms/uce-day-hospital
```

Expected: `Successfully applied` (or `Schema ... is up to date`) and `Started BackendApplication` in the logs, `{"status":"UP"}` for `/health` and `200` for the realm. Do not use `curl -I` against Keycloak: it answers `405` to HEAD requests.

## First user

The imported realm has no users, and email verification is on while the server has no mail service. Create the first user from the admin console:

1. Open `https://auth.<BASE_DOMAIN>/admin/master/console/` and sign in with `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD` from `.env`.
2. Switch the realm from `master` to `uce-day-hospital`.
3. **Users** > **Add user**: set the username and email, turn **Email verified** on and create it.
4. **Credentials** > **Set password**, with **Temporary** off.

Do not use the admin account to sign in to the application: it belongs to the `master` realm.

## Not deployed yet

- **Web host (`apps/host`)**: AWS Academy Learner Lab does not allow creating CloudFront distributions (`CreateOriginAccessControl` is denied), so the S3 + CloudFront plan of DP-21 cannot be applied there. The proposed alternative is to serve it from this instance behind Caddy at `app.<BASE_DOMAIN>`; it needs the instructor's approval. When it is published, add its URL to `CORS_ALLOWED_ORIGINS` and to the redirect URIs of the `hospital-web` client.

## Stop

```bash
docker compose -f docker-compose.prod.yml down    # keeps the data
```

Then stop the instance in the AWS console (stop it, do not terminate it). See the Backup and Rollback Runbook in Confluence before any deployment.
