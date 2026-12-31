# GitHub Secrets (DP-310)

Every password, key and token of the project lives in GitHub Secrets (**Settings > Secrets and variables > Actions**), never in the code, in shared files or in chat. This page lists the secret names, what each one is for and who rotates it. It never contains values.

## Current state

- Only `docker-publish.yml` uses secrets today: `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN`, already created, to publish the images to DockerHub on a push to `test` or `main` (DP-254). On a pull request it uses none. The other PR checks (`ci.yml`, `backend-ci.yml`, `frontend-ci.yml`) only build and test. The Compose health check (`compose-health.yml`) is added in DP-308 and will start the local stack with the placeholder values of `infra/docker/.env.example`.
- The future deployment workflow, continuous deployment to the EC2 instance (DP-255), will read the secrets with `${{ secrets.NAME }}`.
- Until then, the EC2 instance keeps its values in `infra/aws/.env`, created by hand from `infra/aws/.env.example` (see [aws/README.md](aws/README.md)). The values in that file must match the secrets below.
- Workflows, Compose files and Spring properties read every credential from environment variables. In the `.env.example` files, the credential variables (passwords, keys, tokens) only hold `change_me` or empty values; the rest are non-secret configuration values (ports, usernames, database names, `PUBLIC_URL`). `.gitignore` ignores every real `.env`.

## Scopes

| Scope | Where to create it | Used for |
| --- | --- | --- |
| repository | Settings > Secrets and variables > Actions > Repository secrets | Values shared by every environment |
| qa | Settings > Environments > `qa` > Environment secrets | QA deployment only |
| production | Settings > Environments > `production` > Environment secrets | Production deployment only; protect it with required reviewers when the plan allows it |

QA and production never share a credential (Confluence: Docker & Environments). The `QA_` and `PROD_` prefixes keep the names unique even if a secret ends up at repository level by mistake.

Storing the `QA_*` and `PROD_*` secrets as repository secrets is a temporary workaround: the team does not have the Admin role needed to create environments. At repository level, any workflow in the repository can read the `PROD_*` secrets without approval, so this does not give the protection of the `production` scope. Until the environments exist:

- Only the deployment workflow (DP-255) may use the `PROD_*` secrets.
- Move them to the `production` environment, with required reviewers, as soon as an organization admin creates it (and the `QA_*` secrets to `qa`).

## Secrets in use

These credentials already exist in the deployed stack (`infra/aws/docker-compose.prod.yml`) or are needed by the next deployment tasks. `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN` are already created; create the others now.

| GitHub secret | What it is for | Scope | Used by | Rotated by |
| --- | --- | --- | --- | --- |
| `DOCKERHUB_USERNAME` | DockerHub account that publishes the images. Created | repository | `docker-publish.yml` (DP-254) | DevOps |
| `DOCKERHUB_TOKEN` | DockerHub access token (not the account password) with read and write scope. Created | repository | `docker-publish.yml` (DP-254) | DevOps |
| `QA_EC2_SSH_KEY` | Private key (`.pem`) of the QA EC2 key pair (Kevin's AWS account), used to connect by SSH and run `docker compose` | repository | Deployment workflow (DP-255) | DevOps |
| `PROD_EC2_SSH_KEY` | Private key (`.pem`) of the production EC2 key pair (Marcos's AWS account), used to connect by SSH and run `docker compose` | repository | Deployment workflow (DP-255) | DevOps |
| `QA_POSTGRES_PASSWORD` | Password of the PostgreSQL user (`POSTGRES_PASSWORD`); the backend (`DB_PASSWORD`) and Keycloak (`KC_DB_PASSWORD`) use it too | repository | Deployment workflow (DP-255) > `.env` on the QA instance | DevOps |
| `PROD_POSTGRES_PASSWORD` | Same as above, production | repository | Deployment workflow (DP-255) > `infra/aws/.env` | DevOps |
| `QA_KEYCLOAK_ADMIN_PASSWORD` | Password of the Keycloak `master` realm administrator (`KEYCLOAK_ADMIN_PASSWORD`) | repository | Deployment workflow (DP-255) > Keycloak | DevOps |
| `PROD_KEYCLOAK_ADMIN_PASSWORD` | Same as above, production | repository | Deployment workflow (DP-255) > Keycloak | DevOps |
| `QA_STRIPE_SECRET_KEY` | Stripe Sandbox secret API key (`sk_test_...`, never a live key) for the backend to create payments (`STRIPE_SECRET_KEY`) | repository | Deployment workflow (DP-255) > `.env` on the QA instance | DevOps |
| `PROD_STRIPE_SECRET_KEY` | Same as above, production (also a Sandbox key) | repository | Deployment workflow (DP-255) > `infra/aws/.env` | DevOps |
| `QA_DEMO_USER_PASSWORD` | Shared password of the three demo users (`DEMO_USER_PASSWORD`); never stored in the repository | repository | `infra/keycloak/seed-demo-users.mjs`, run by DevOps against the QA Keycloak (not by a workflow) | DevOps |

## Planned secrets

These services run only in the local stack (`infra/docker`) or are not integrated yet. Create each secret in the same change that deploys or integrates the service, and add it to the deployment workflow.

| GitHub secret | What it is for | Scope | Used by | Rotated by |
| --- | --- | --- | --- | --- |
| `QA_MONGO_PASSWORD` / `PROD_MONGO_PASSWORD` | MongoDB root user of the audit database (`MONGO_PASSWORD`) | repository | Deployment workflow > MongoDB | DevOps |
| `QA_REDIS_PASSWORD` / `PROD_REDIS_PASSWORD` | Redis `requirepass` (`REDIS_PASSWORD`) | repository | Deployment workflow > Redis and backend | DevOps |
| `QA_QDRANT_API_KEY` / `PROD_QDRANT_API_KEY` | Qdrant API key (`QDRANT_API_KEY`) | repository | Deployment workflow > Qdrant and backend | DevOps |
| `QA_STRIPE_WEBHOOK_SECRET` / `PROD_STRIPE_WEBHOOK_SECRET` | Signing secret of the Stripe webhook endpoint (`whsec_...`), checked by the backend webhook verifier (`STRIPE_WEBHOOK_SECRET`). Create it when the webhook endpoint exists (DP-235) | repository | Deployment workflow > backend | DevOps |
| `QA_RESEND_API_KEY` / `PROD_RESEND_API_KEY` | Resend API key used by n8n to send emails | repository | Deployment workflow > n8n credentials | DevOps |
| `QA_N8N_ENCRYPTION_KEY` / `PROD_N8N_ENCRYPTION_KEY` | Key n8n uses to encrypt the credentials it stores; losing it makes them unreadable | repository | Deployment workflow > n8n | DevOps |

Stripe runs in Sandbox mode in every environment, but QA and production still use separate keys and webhook endpoints.

## Not secrets

- Usernames and names: `POSTGRES_USER`, `POSTGRES_DB`, `KEYCLOAK_ADMIN`, `KEYCLOAK_DB`, `MONGO_USER`, `MONGO_DB`. Keep them in `.env` or as GitHub variables (`${{ vars.NAME }}`).
- Hosts and URLs: `PUBLIC_URL`, the EC2 Elastic IP and SSH user, `CORS_ALLOWED_ORIGINS`, `VITE_API_BASE_URL`, `VITE_OIDC_AUTHORITY`. Use GitHub variables in the `qa` and `production` environments.
- Keycloak clients: `hospital-web`, `hospital-desktop` and `hospital-mobile` are public clients (PKCE) and `hospital-api` is bearer-only, so none has a client secret. If a confidential client is added later (for example an n8n service account), store its secret as `QA_KEYCLOAK_<CLIENT>_CLIENT_SECRET` / `PROD_KEYCLOAK_<CLIENT>_CLIENT_SECRET`.
- AWS Academy Learner Lab credentials expire with each lab session, so they are not stored. Confluence proposes GitHub Actions OIDC with IAM roles and AWS Parameter Store or Secrets Manager for the target architecture; if that is adopted, update this page.
- Test fixtures: the passwords in `backend/src/test/resources/keycloak/realm-uce-day-hospital-test.json` and the HMAC keys in the webhook tests are fake values for the test containers only. They never reach QA or production.

## How a workflow uses them

Illustrative sketch: the deployment workflow writes the `.env` on the instance from the secrets of its environment, so the values never appear in the repository or in the logs:

```yaml
jobs:
  deploy:
    environment: production
    runs-on: ubuntu-latest
    steps:
      - name: Write the SSH key
        run: |
          install -m 700 -d ~/.ssh
          printf '%s\n' "${{ secrets.PROD_EC2_SSH_KEY }}" > ~/.ssh/ec2.pem
          chmod 600 ~/.ssh/ec2.pem
      - name: Deploy
        env:
          POSTGRES_PASSWORD: ${{ secrets.PROD_POSTGRES_PASSWORD }}
          KEYCLOAK_ADMIN_PASSWORD: ${{ secrets.PROD_KEYCLOAK_ADMIN_PASSWORD }}
        run: ./deploy.sh   # placeholder script: writes .env over SSH; never echo the values
```

GitHub masks secret values in the logs, but a workflow must still never print them or pass them as command-line arguments.

## Rotation

Only the DevOps role (repository administrators) creates and rotates secrets; GitHub never shows a stored value again, not even to them. Rotate a secret when someone leaves the team, when it may have been exposed (chat, screenshot, log, commit) and before the final delivery.

1. Generate a new long random value (for example `openssl rand -base64 32`), or a new token in the provider console (DockerHub, Stripe, Resend).
2. Update the secret in GitHub and run the deployment, or update `infra/aws/.env` on the instance and restart the stack.
3. Revoke the old value in the provider.

Two values are only read on the first start, so changing the secret alone is not enough:

- `POSTGRES_PASSWORD`: also open `psql` inside the postgres container and run `\password <POSTGRES_USER>`, which prompts for the new password without showing it or saving it in the history; then restart the backend and Keycloak.
- `KEYCLOAK_ADMIN_PASSWORD`: also change the password of the admin user in the Keycloak admin console (`master` realm).

`DEMO_USER_PASSWORD` is not read only once: update the secret, then run the seed script again and it resets the password of the three demo users.

If a real value is ever committed, rotate it right away: deleting the line does not remove it from the git history.
