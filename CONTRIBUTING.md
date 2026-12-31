# Contributing

## Branches
- `main`: stable, released to PROD
- `test`: integration and validation, deployed to QA

One branch per Jira ticket, created from `test`: `type/DP-N-description`.
Types: `feature`, `fix`, `docs`, `refactor`, `chore`.

Example: `docs/DP-169-pr-adr-templates`

Never push directly to `main` or `test`.

## Commits
Format: `type(scope): description DP-N`
Types: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `ci`.
Add `Parent: DP-N` in the commit body for subtasks.

Example: `docs(repo): add contributing guide DP-169`

## Pull requests
1. Open a pull request from your branch into `test`.
2. Get one approval and merge.
3. Validate the change in QA, the instance that runs the `test` branch:
   https://grupo4qa.programacionwebuce.net

## Release to production
1. Create `deploy/DP-N-release-sprint-X` from the validated tip of `test`.
2. Back up `main` in a `backup/main-before-DP-N` branch before the merge:

   ```bash
   git fetch origin
   git push origin origin/main:refs/heads/backup/main-before-DP-N
   ```

3. Open a pull request from the deploy branch into `main`. The instructor
   approves it.
4. After the merge, create the tag `vX.Y.Z` and a GitHub Release with the
   release notes.
5. Deploy `main` to PROD with the steps in
   [infra/aws/README.md](infra/aws/README.md).

Previous release pull requests: #75 (Sprint 2), #96 (Sprint 3) and #95 (Sprint 4).

## Architecture decisions
Copy `docs/adr/0000-template.md` to `docs/adr/NNNN-title.md`.

## Automated checks (CI)
Every pull request into `main` or `test` runs these checks:

| Check | Workflow | What it does |
| --- | --- | --- |
| `repo-checks` | `.github/workflows/ci.yml` | Verifies that `README.md`, `CONTRIBUTING.md` and `.gitignore` exist, and that no `.env` files are tracked (`.env.example` is allowed) |
| `backend-tests` | `.github/workflows/backend-ci.yml` | Runs `./mvnw -B test` in `backend/` with Java 21 and uploads the OpenAPI specification as the `openapi-spec` artifact |
| `frontend-checks` | `.github/workflows/frontend-ci.yml` | Runs `npm run lint`, `npm run typecheck`, `npm run build` and `npm run test` through Turborepo, with its cache in `.turbo/` |
| `compose-health` | `.github/workflows/compose-health.yml` | Starts the Docker Compose stack in `infra/docker/` and checks that the backend `/health` is `UP` |
| `docker-images (uce-backend)` and `docker-images (uce-host)` | `.github/workflows/docker-publish.yml` | Builds the image and scans it with Trivy: it lists the HIGH and CRITICAL vulnerabilities and fails only on a CRITICAL one that has a fix. A pull request never publishes; a push to `test` or `main` also pushes the images to DockerHub (see [Container images](infra/aws/README.md#container-images-dp-254)) |

`test` requires `repo-checks` to pass before merging.

The frontend and backend commands also run locally (see the [README](README.md)).
