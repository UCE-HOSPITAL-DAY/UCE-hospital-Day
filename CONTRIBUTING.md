# Contributing

## Branches
- `main`: stable and deployable
- `test`: integration and validation

Create work branches from `test`, named `type/DP-N-description`.
Types: `feature`, `fix`, `docs`, `refactor`, `chore`.

Example: `chore/DP-169-templates`

## Commits
Format: `type(scope): description DP-N`
Types: `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `ci`.

Example: `docs(repo): add contributing guide DP-169`

## Pull requests
1. Open the pull request into `test`.
2. Get one approval and passing checks.
3. Promote `test` to `main` with another pull request.

Never push directly to `main` or `test`.

## Architecture decisions
Copy `docs/adr/0000-template.md` to `docs/adr/NNNN-title.md`.