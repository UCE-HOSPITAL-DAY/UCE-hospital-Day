# Deployment on EC2

The web app, backend, Keycloak and PostgreSQL run on one EC2 instance with Docker Compose, behind Caddy. This is the interim walking skeleton; the high-availability design in Confluence (CI/CD & High Availability) remains the target.

## Single domain (DP-335)

Each environment has one domain, assigned by the instructor on Cloudflare. `PUBLIC_URL` in `.env` holds it, with `https://` and without a trailing slash:

| Environment | `PUBLIC_URL` |
| --- | --- |
| QA | `https://grupo4qa.programacionwebuce.net` |
| PROD | `https://grupo4prod.programacionwebuce.net` |

Cloudflare proxies the domain (orange cloud) in SSL mode **Flexible**: it serves HTTPS to the user and reaches the server over plain HTTP on port 80. Caddy listens only on HTTP port 80, for any host, and routes by path (API gateway pattern):

| Path | Service | Notes |
| --- | --- | --- |
| `/api/*`, `/health` | Backend (`backend:8080`) | Paths are kept as they are (`/api/v1/...`). `/health` is public. Flyway migrates the database at startup |
| `/swagger-ui.html`, `/swagger-ui/*`, `/v3/api-docs`, `/v3/api-docs/*` | Backend (`backend:8080`) | Swagger UI and the OpenAPI spec (DP-180), off by default |
| `/keycloak/*` | Keycloak (`keycloak:8080`) | Served under `/keycloak` (`KC_HTTP_RELATIVE_PATH`). Realm `uce-day-hospital` imported on first start, **without users** |
| Everything else | Web app (`web:8080`, `apps/host`) | nginx returns `index.html` for the React Router routes, including `/auth/callback` |
| — | PostgreSQL | Not public, internal Docker network only |

```text
User -HTTPS-> Cloudflare -HTTP 80-> (uce-prod-alb on PROD) -> Caddy :80 -> backend | keycloak | web
```

Swagger UI is served at `<PUBLIC_URL>/swagger-ui.html` only if `SWAGGER_ENABLED=true` in `.env` (default `false`).

Keycloak is not served under `/auth`, because the web app uses `/auth/callback` to come back from the login.

Caddy does not redirect HTTP to HTTPS and does not request certificates: Cloudflare already does both, and a redirect in Caddy loops forever (`ERR_TOO_MANY_REDIRECTS`). Neither Caddy nor the load balancer sees the user's HTTPS (the load balancer rewrites `X-Forwarded-Proto` to `http`), so Caddy sends `X-Forwarded-Proto: https` to the services, and Keycloak takes its public URL from `KC_HOSTNAME_URL` (`PUBLIC_URL/keycloak`) instead of the request. Caddy trusts the `X-Forwarded-For` chain only from private addresses (the load balancer); Cloudflare also sends the real client address in `CF-Connecting-IP`.

Keep the Cloudflare SSL mode on **Flexible**. **Full** or **Full (strict)** would make Cloudflare connect to port 443, which Caddy no longer opens.

**Known limit:** in SSL mode Flexible, the traffic between Cloudflare and the instance travels over plain HTTP, without encryption. This is acceptable for this academic deployment; the next step would be the **Full** mode with a certificate on the origin or on the load balancer.

## Environments (QA and PROD)

The project runs two separate EC2 instances in AWS Academy Learner Lab, region `us-east-1` (DP-312).

| | QA | PROD |
| --- | --- | --- |
| Owner | Kevin (his AWS Academy account) | Marcos (his AWS Academy account) |
| Instance name | To be confirmed by QA owner | `uce-day-hospital-prod` |
| Branch deployed | `test` | `main` (after DP-307) |
| Instance type | To be confirmed by QA owner | `t3.medium` |
| OS and SSH user | Ubuntu, `ubuntu` (to be confirmed by QA owner) | Ubuntu, `ubuntu` |
| Public address | Elastic IP (to be confirmed by QA owner) | Fixed Elastic IP |
| Docker | To be confirmed by QA owner | 29.10.2 |
| Docker Compose | To be confirmed by QA owner | v5.8.1 |

IP addresses and keys are not stored in this repository. SSH keys and passwords are GitHub Secrets (see [SECRETS.md](../SECRETS.md)); ask the DevOps team for the IP of each instance.

### Install Docker

Both instances follow the same steps. Connect to the instance and run:

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER"
```

Disconnect and connect again so the `docker` group applies, then check the versions:

```bash
docker --version
docker compose version
```

### Connect from the browser (EC2 Instance Connect)

In the EC2 console, select the instance > **Connect** > **EC2 Instance Connect** > **Connect**. No key file is needed on your computer.

EC2 Instance Connect reaches the instance from an AWS address range, so the security group needs one more SSH rule besides the ones in [Security group](#security-group):

| Port | Source | Why |
| --- | --- | --- |
| 22 | AWS managed prefix list `com.amazonaws.us-east-1.ec2-instance-connect` (in the security group rule: **Source** > **Prefix lists**) | EC2 Instance Connect from the browser |

Today that prefix list contains the IPv4 range `18.206.107.24/29`. Use the prefix list instead of the fixed range: AWS updates it when the ranges change.

Apply the same rule on QA (to be confirmed by QA owner).

## Load balancer (PROD)

An Application Load Balancer sits in front of the PROD instance (DP-314):

```text
Internet -> uce-prod-alb (Application Load Balancer) -> uce-prod-tg (target group) -> uce-day-hospital-prod (EC2)
```

| Resource | Name | Settings |
| --- | --- | --- |
| Load balancer | `uce-prod-alb` | Application Load Balancer, internet-facing, IPv4, zones `us-east-1a` and `us-east-1b` |
| Security group | `uce-prod-alb-sg` | Inbound HTTP 80 from `0.0.0.0/0` |
| Listener | HTTP 80 | Forwards to `uce-prod-tg` |
| Target group | `uce-prod-tg` | Target type instance, HTTP port 80, target `uce-day-hospital-prod` |
| Health check | HTTP, path `/` | The target must be **Healthy** |

The instance security group already allows port 80 (see [Security group](#security-group)). The load balancer DNS name is not stored in this repository; find it in the EC2 console under **Load Balancers**.

### Current state

The application is not deployed on PROD yet (it arrives with DP-307). Until then, a temporary container answers on port 80 so the health check passes:

```bash
docker run -d --name alb-placeholder --restart unless-stopped -p 80:80 nginx:alpine
```

When the application is deployed, remove it before starting the stack, or Caddy cannot bind port 80:

```bash
docker rm -f alb-placeholder
```

The health check needs no change: Caddy answers any `Host` on port 80, and `/` goes to the web app, which answers `200`.

### Pending

- Restrict port 80 on the instance to the load balancer security group (`uce-prod-alb-sg`) only, once the domain on Cloudflare points to the load balancer and not to the Elastic IP.

### Cost

The load balancer costs about 16 USD per month while it exists, paid from the Learner Lab credits. Stopping the instance does not stop this charge: delete the load balancer (and its target group) when it is no longer used.

## Security group

| Port | Source | Why |
| --- | --- | --- |
| 22 | Your own IP only (**My IP**) | SSH |
| 80 | 0.0.0.0/0 | HTTP from Cloudflare and from the load balancer |

Port 443 is no longer used: Cloudflare serves HTTPS and Caddy only listens on port 80. Remove the 443 rule if it exists. Do not open 5432 or 8080.

Your public IP changes when you change network. If SSH ends in `Connection timed out`, edit the port 22 rule and set the source to **My IP** again.

## Deploy

The instance is only started for tests and presentations, to stay within the budget.

```bash
# 1. Start the Learner Lab, start the instance in the AWS console and connect by SSH.
# 2. First time only:
git clone https://github.com/UCE-HOSPITAL-DAY/UCE-hospital-Day.git
cd UCE-hospital-Day
git switch test              # QA: deploys the test branch
# git switch main            # PROD: deploys the main branch (use this instead on PROD)
cd infra/aws
cp .env.example .env
nano .env            # set PUBLIC_URL, long random passwords and the Stripe Sandbox key

# 3. Every deployment (take the backups in the runbook first):
git pull
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
```

The passwords in `.env` must match the GitHub Secrets of the environment; see [SECRETS.md](../SECRETS.md) for the names, who rotates them and the extra step some of them need. Never paste the values in chat, issues or commits.

Set `STRIPE_SECRET_KEY` to the Stripe Sandbox key of the environment; leave `STRIPE_WEBHOOK_SECRET` empty until DP-235.

Keep `POSTGRES_DB=uce_day_hospital` in `.env`: the backend connects to that database and runs the Flyway migrations on startup. The backend receives `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` from the compose file and waits for PostgreSQL to be healthy.

Token validation (DP-300): the backend receives `KEYCLOAK_ISSUER_URI` (`<PUBLIC_URL>/keycloak/realms/uce-day-hospital`, it must match the token `iss` claim), `KEYCLOAK_JWK_SET_URI` (internal Keycloak URL, also under `/keycloak`) and `KEYCLOAK_AUDIENCE` (`hospital-api`). The web app is built with `VITE_API_BASE_URL=<PUBLIC_URL>` and `VITE_OIDC_AUTHORITY=<PUBLIC_URL>/keycloak/realms/uce-day-hospital`. All of them are derived from `PUBLIC_URL`, so no extra value is needed in `.env`. Vite reads its values at build time: after changing `PUBLIC_URL`, start the stack with `--build`.

To allow a new web origin, set `CORS_ALLOWED_ORIGINS` (comma separated) in `.env`. The default list covers `PUBLIC_URL`, `http://localhost:5173`, Tauri and Capacitor; if you set the variable, include `PUBLIC_URL` too.

## Verify

```bash
docker compose -f docker-compose.prod.yml logs backend | grep -E "Flyway|migration|Started|ERROR"
curl -s <PUBLIC_URL>/health
curl -s -o /dev/null -w "%{http_code}\n" <PUBLIC_URL>/keycloak/realms/uce-day-hospital
curl -s -o /dev/null -w "%{http_code}\n" <PUBLIC_URL>/
curl -s -o /dev/null -w "%{http_code}\n" http://localhost/    # on the instance: what the load balancer health check sees
```

Expected: `Successfully applied` (or `Schema ... is up to date`) and `Started BackendApplication` in the logs, `{"status":"UP"}` for `/health` and `200` for the realm, the web app and `localhost`. Do not use `curl -I` against Keycloak: it answers `405` to HEAD requests.

Then open `<PUBLIC_URL>` in the browser and sign in: the login page must be under `<PUBLIC_URL>/keycloak/...` and must come back to `<PUBLIC_URL>/auth/callback`.

## Migrate an instance that is already deployed

An instance deployed before DP-335 uses `BASE_DOMAIN` and the `api.`, `auth.` and `app.` hostnames. To move it to the single domain:

1. Take the backups in the Backup and Rollback Runbook (Confluence).
2. Update the code: `git pull` (QA: branch `test`; PROD: branch `main`).
3. Edit `.env` (`nano .env`): delete the `BASE_DOMAIN` line and add `PUBLIC_URL` with the domain of the environment (table in [Single domain](#single-domain-dp-335)). If `CORS_ALLOWED_ORIGINS` has a value, replace the old `https://app.` origin with `PUBLIC_URL`.
4. Rebuild and restart, so the web app is built with the new URLs:

   ```bash
   docker compose -f docker-compose.prod.yml up -d --build --remove-orphans
   ```

5. Add the domain to the `hospital-web` client, as explained below. The realm already exists in the database, so the change in `realm-uce-day-hospital.json` is not imported again.
6. Run the checks in [Verify](#verify). Remove the 443 rule from the security group.

### Add the domain to the `hospital-web` client

`--import-realm` only imports the realm on the first start; if the realm already exists in the database, Keycloak skips the file. On a new database the domains of QA and PROD are already in the file. On an existing one, add them by hand:

1. Open `<PUBLIC_URL>/keycloak/admin/master/console/` and sign in with `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD` from `.env`.
2. Switch the realm from `master` to `uce-day-hospital`.
3. **Clients** > `hospital-web` > **Settings** > **Access settings**:
   - **Valid redirect URIs**: add `<PUBLIC_URL>/*` (for example `https://grupo4prod.programacionwebuce.net/*`).
   - **Web origins**: add `<PUBLIC_URL>` (without `/*` or trailing slash).
4. **Save**.

## First user

The imported realm has no users, and email verification is on while the server has no mail service. Create the first user from the admin console:

1. Open `<PUBLIC_URL>/keycloak/admin/master/console/` and sign in with `KEYCLOAK_ADMIN` and `KEYCLOAK_ADMIN_PASSWORD` from `.env`.
2. Switch the realm from `master` to `uce-day-hospital`.
3. **Users** > **Add user**: set the username and email, turn **Email verified** on and create it.
4. **Credentials** > **Set password**, with **Temporary** off.

Do not use the admin account to sign in to the application: it belongs to the `master` realm.

## Web host on S3 (DP-346)

AWS Academy Learner Lab does not allow creating CloudFront distributions (`CreateOriginAccessControl` is denied), but S3 static website hosting works. The web app (`apps/host`) is served from an S3 bucket behind Cloudflare; the API and Keycloak stay on the instance, behind Caddy at `PUBLIC_URL`.

```text
User -HTTPS-> Cloudflare -HTTP 80-> S3 website endpoint            (web app)
User -HTTPS-> Cloudflare -HTTP 80-> Caddy on the instance           (/api, /keycloak)
```

| Item | QA |
| --- | --- |
| Web origin | `https://grupo4qa-web.programacionwebuce.net` |
| Bucket | `grupo4qa-web.programacionwebuce.net`, region `us-east-1`. It must have the same name as the origin: Cloudflare sends it as the `Host` header and S3 uses it to find the bucket |
| Block Public Access | Off for this bucket |
| Bucket policy | Allows `s3:GetObject` on `arn:aws:s3:::<bucket>/*` to everyone, and nothing else |
| Static website hosting | On. Index document and error document: `index.html` |
| Website endpoint | `http://<bucket>.s3-website-us-east-1.amazonaws.com` |
| Cloudflare | Proxied CNAME `grupo4qa-web` to the website endpoint, SSL mode Flexible. The zone belongs to the instructor: ask for the record |

The origin has one label before the zone name on purpose: the free Cloudflare certificate covers `*.programacionwebuce.net`, not a second level such as `web.grupo4qa.programacionwebuce.net`.

### Build and upload

Vite fixes the URLs at build time. Build with the URLs of the environment; the API and Keycloak stay on `PUBLIC_URL`:

```powershell
$env:VITE_API_BASE_URL = "https://grupo4qa.programacionwebuce.net"
$env:VITE_OIDC_AUTHORITY = "https://grupo4qa.programacionwebuce.net/keycloak/realms/uce-day-hospital"
npm run build -w host
```

In the S3 console, open the bucket > **Objects** > **Upload**, add the files of `apps/host/dist` (`index.html`, `favicon.svg`, `icons.svg`) and the folder `assets`, and upload. Upload the contents of `dist`, not the folder itself, so `index.html` is at the root of the bucket. With the AWS CLI: `aws s3 sync apps/host/dist s3://<bucket> --delete`.

### Allow the new origin

1. Backend: in `.env` of the instance set `CORS_ALLOWED_ORIGINS` with the new origin and the default list (`PUBLIC_URL`, localhost, Tauri and Capacitor; see [Deploy](#deploy)), then run `docker compose -f docker-compose.prod.yml up -d backend`.
2. Keycloak: add the redirect URI `<origin>/*` and the web origin `<origin>` to the `hospital-web` client, as in [Add the domain to the `hospital-web` client](#add-the-domain-to-the-hospital-web-client). `realm-uce-day-hospital.json` already has the QA origin, but an existing database ignores the file.

### Limits

- S3 answers a route such as `/patient` with status **404** and the body of `index.html`. The browser shows the app, but a monitor sees a 404.
- The website endpoint is HTTP only and its domain is not allowed in Keycloak. Always use the Cloudflare domain; sign-in does not work on the S3 endpoint.

### Rollback

The web container on the instance keeps serving the app at `PUBLIC_URL`, so going back needs no change: stop using the S3 origin. To return to an earlier build, build it again and upload it over the current one.

### PROD

PROD uses the account of its owner (see [Environments](#environments-qa-and-prod)): repeat these steps with its own bucket, domain and `PUBLIC_URL`.

## Backups (DP-261)

Two scripts in `scripts/` protect the data of the instance. Run them from `infra/aws`:

```bash
./scripts/backup-db.sh                              # before every deployment
./scripts/restore-test.sh ~/backups/<file>.dump     # proves that a backup can be restored
```

`backup-db.sh` writes one custom-format dump per database (the application database and Keycloak) to `~/backups`, named `<database>-<yyyymmdd>-<hhmm>.dump` with the time in UTC, and keeps the 7 newest of each. Files without a numeric date, such as `keycloak-antes-DP-300.dump`, are never deleted. `BACKUP_DIR` and `BACKUP_KEEP` change the folder and the number of copies.

`restore-test.sh` restores a dump into a throwaway `postgres:15-alpine` container, prints the number of tables per schema and removes the container. It never touches the running database.

To schedule a daily backup, add this line with `crontab -e` (the instance clock is UTC, so 22:00 is 17:00 in Ecuador):

```
0 22 * * * cd $HOME/UCE-hospital-Day/infra/aws && ./scripts/backup-db.sh >> $HOME/backups/backup.log 2>&1
```

The Learner Lab instance only runs while the lab is started, so a scheduled run can be missed: take a backup by hand before every deployment. The copies live on the same instance; copy them elsewhere to survive the loss of the instance.

## Failover (DP-260)

The backend runs as two replicas (`deploy.replicas: 2`, 768 MiB each) behind Caddy. Caddy finds them through Docker DNS every 5 seconds (`dynamic a`), balances them round robin and retries on the other one for up to 5 seconds when one does not answer. Both replicas share the same PostgreSQL and keep no state of their own, so either one can serve alone.

To check it on the instance:

```bash
docker compose -f docker-compose.prod.yml ps
docker stop uce-prod-backend-1
for i in $(seq 1 20); do curl -s -m 8 -o /dev/null -w "%{http_code} " localhost/api/v1/units; sleep 0.5; done; echo
docker start uce-prod-backend-1
```

Every request must answer `200` while one replica is stopped; repeat with `uce-prod-backend-2`. After changing the `Caddyfile`, recreate Caddy with `docker compose -f docker-compose.prod.yml up -d --force-recreate caddy`: the bind mount can keep the old file when Git replaces it.

Both replicas run on the same instance, so this covers the failure of a process, not the loss of the instance.


## Stop

```bash
docker compose -f docker-compose.prod.yml down    # keeps the data
```

Then stop the instance in the AWS console (stop it, do not terminate it). See the Backup and Rollback Runbook in Confluence before any deployment.
