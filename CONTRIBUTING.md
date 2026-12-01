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