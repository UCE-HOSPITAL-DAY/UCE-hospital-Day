# Sprint 2 deployment on EC2 (interim)

Backend, Keycloak and PostgreSQL run on one EC2 instance with Docker Compose, behind Caddy with automatic HTTPS. This is the interim walking skeleton; the high-availability design in Confluence (CI/CD & High Availability) remains the target.

| Service | Public URL | Notes |
| --- | --- | --- |
| Backend | `https://api.<BASE_DOMAIN>` | `/health` is public. Flyway migrates the database at startup |
| Keycloak | `https://auth.<BASE_DOMAIN>` | Realm `uce-day-hospital` imported on first start, **without users** |
| PostgreSQL | Not public | Internal Docker network only |
| Web host (`apps/host`) | Not deployed | Blocked by CloudFront in the AWS Academy Learner Lab; see "Not deployed yet" |

`BASE_DOMAIN` is a temporary [sslip.io](https://sslip.io) hostname for the Elastic IP, written with dashes: Elastic IP `3.85.12.34` becomes `3-85-12-34.sslip.io`. The Elastic IP does not change when the instance is stopped, so `BASE_DOMAIN` stays valid. When the instructor assigns the domain, change `BASE_DOMAIN` (DP-292).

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

DNS does not go through the load balancer yet. `BASE_DOMAIN` is still a sslip.io hostname that resolves straight to the instance Elastic IP, so `api.`, `auth.` and `app.<BASE_DOMAIN>` reach the EC2 instance without passing through `uce-prod-alb`. For now, the load balancer is only reached by its own DNS name (EC2 console > **Load Balancers**). The application hostnames will go through it once the domain is assigned (DP-292).

### Pending

- HTTPS on the load balancer (ACM certificate or Cloudflare) once the instructor assigns the domain (DP-292).
- Adjust Caddy to work behind the load balancer when the application is deployed (DP-307): serve HTTP on port 80 and trust the `X-Forwarded-*` headers.
- Add a health check route in Caddy before removing `alb-placeholder` (DP-307). The Caddyfile only has the `api.`, `auth.` and `app.<BASE_DOMAIN>` blocks, and Caddy redirects HTTP to HTTPS. The load balancer health check sends the private IP as `Host` and the path `/`, so it would match no route and the target would become **Unhealthy**. DP-307 must add a `:80` block with a route that answers `200` (for example `/health` proxied to `backend:8080/health`) and change the `uce-prod-tg` health check path to that route.
- Restrict port 80 on the instance to the load balancer security group (`uce-prod-alb-sg`) only.

### Cost

The load balancer costs about 16 USD per month while it exists, paid from the Learner Lab credits. Stopping the instance does not stop this charge: delete the load balancer (and its target group) when it is no longer used.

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
git switch test              # QA: deploys the test branch
# git switch main            # PROD: deploys the main branch (use this instead on PROD)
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
