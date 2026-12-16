# Contributing

## Branches
- `main`: stable and deployable
- `test`: integration and validation

One branch per Jira ticket, created from `main`: `type/DP-N-description`.
Types: `feature`, `fix`, `docs`, `refactor`, `chore`.

Example: `docs/DP-169-pr-adr-templates`

## Commits
Format: `type(scope): description DP-N`
Types: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `ci`.
Add `Parent: DP-N` in the commit body for subtasks.

Example: `docs(repo): add contributing guide DP-169`

## Pull requests
1. Open a pull request from your branch into `test`.
2. Get one approval, merge and test your changes.
3. Create `deploy/DP-N-description` from `main`.
4. Merge only your branch into it. Never merge `test`.
5. Back up `main`.
6. Open a pull request from the deploy branch into `main`.

Never push directly to `main` or `test`.

## Architecture decisions
Copy `docs/adr/0000-template.md` to `docs/adr/NNNN-title.md`.
## Verificación automática (CI)

Todo pull request hacia `main` o `test` ejecuta el check `repo-checks`
(`.github/workflows/ci.yml`). Verifica que existan `README.md`,
`CONTRIBUTING.md` y `.gitignore`, y que no haya archivos `.env` versionados.
`main` exige que este check pase antes de fusionar.

Los cambios del frontend ejecutan además `frontend-checks`
(`.github/workflows/frontend-ci.yml`), que corre `npm run lint`,
`npm run typecheck`, `npm run build` y `npm run test` a través de Turborepo, con
su caché en `.turbo/`. Los mismos comandos se ejecutan en local desde la raíz
(ver el README).