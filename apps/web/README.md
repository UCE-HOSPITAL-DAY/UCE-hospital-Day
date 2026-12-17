# apps/web

Astro institutional portal.

See the [src folder convention](https://uce-day-hospital2026-t86ks6d9.atlassian.net/wiki/spaces/UDH1/pages/12156973/Frontend+Stack+Architecture).

## Requirements

- Node 22.23.4 or newer (see `engines` in `package.json`).
- Dependencies installed once from the repository root: `npm install`.

## Commands

Run them from the repository root:

| Command | What it does |
| --- | --- |
| `npm run dev --workspace web` | Starts the development server (default `http://localhost:4321`). |
| `npm run build --workspace web` | Builds the static site into `apps/web/dist`. |
| `npm run preview --workspace web` | Serves the production build locally. |