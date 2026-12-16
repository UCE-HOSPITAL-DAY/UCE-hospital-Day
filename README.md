# UCE Day Hospital

UCE Day Hospital is an academic web engineering project at Universidad Central del Ecuador (UCE). The project proposes a healthcare appointment management system for the university's Day Hospital. Its goal is to give patients a single place to check availability and manage appointments while helping healthcare professionals and administrators coordinate schedules and services.

## Project Status

The project is in the analysis and design phase. The repository contains the initial monorepo structure. Application implementation, local setup instructions, and deployment workflows are planned for subsequent development work.

## Planned Features

| User | Capabilities |
| --- | --- |
| Visitor | Browse institutional information, healthcare services, announcements, and operating hours. |
| Patient | Register and sign in, browse available time slots, book appointments, view appointment history, and cancel or reschedule eligible appointments. |
| Healthcare Professional | View an assigned agenda and record patient attendance or absence. |
| Administrator | Manage healthcare units, professionals, working schedules, and closures. Review appointments, record administrative cancellations, and view audit records and aggregate reports. |

The system also plans email confirmations and reminders, simulated payments through Stripe Sandbox, and an AI-assisted search feature for approved institutional information. The AI feature is limited to institutional questions such as service availability and operating hours. Clinical records, diagnosis, prescriptions, telemedicine, and real payments are outside the MVP scope.

## Appointment Rules

- Appointments use 15-minute time slots. Patients select an available healthcare professional when booking.
- The proposed booking window opens 24 hours before the appointment and closes one hour before it starts.
- Patients can cancel eligible appointments or reschedule confirmed appointments up to 30 minutes before the scheduled start.
- The backend will prevent overlapping active appointments for both patients and professionals. If a rescheduling attempt fails, the original booking remains in place.
- Operating hours and patient booking limits are MVP assumptions pending hospital validation.

## Planned Architecture and Technology Stack

| Area | Technologies and purpose |
| --- | --- |
| Public portal | **Astro** and **Contentful** for publishing institutional information and service announcements. **Render** is the proposed hosting platform for the portal. |
| Web application | **React**, **TypeScript**, **Vite**, and **Material UI** for the authenticated application. **Module Federation** is planned for loading the administrative microfrontend, with **WebAssembly** for selected reporting calculations. |
| Backend | **Java 21** and **Spring Boot** in a modular monolith. **REST** supports application operations, **GraphQL** supports selected queries, and **webhooks** handle integration events. **OpenAPI** documents the REST contract. |
| Identity and access | **Keycloak** and **OpenID Connect** for authentication. The backend will enforce permissions by role and resource ownership. |
| Data | **PostgreSQL** for transactional data such as appointments, **MongoDB** for audit records, **Redis** for catalog caching, and **Qdrant** for institutional semantic search. |
| Automation and payments | **n8n** for notification workflows, **Resend** for transactional email, and **Stripe Sandbox** for simulated payments. |
| Institutional search | **Retrieval-Augmented Generation (RAG)** with embeddings and Qdrant. The search feature will retrieve relevant institutional sources before generating an answer. |
| Infrastructure and delivery | **Docker Compose** for local development, **GitHub Actions** for CI/CD, and **Docker Hub** for container images. The proposed deployment uses **AWS** for application hosting, API routing, and storage, with **Cloudflare** for DNS and perimeter protection. |
| Quality and monitoring | **JUnit**, **Vitest**, **Testcontainers**, **Playwright**, and **k6** for planned testing. **CloudWatch**, **Sentry**, and **Site24x7** support planned monitoring and alerting. |

The project plans separate local, QA, and production demonstration environments. Testing and demonstrations will use synthetic patient data. Credentials will be managed separately from the source code.

## Repository Structure

| Path | Purpose |
| --- | --- |
| `backend/` | Spring Boot application, business rules, and API endpoints |
| `apps/web/` | Astro public portal |
| `apps/host/` | React application for patients and professionals |
| `apps/admin/` | Administrative microfrontend |
| `apps/desktop/` | Tauri desktop client |
| `apps/mobile/` | Capacitor Android client |
| `packages/shared/` | Shared models, API clients and components |
| `infra/docker/` | Container definitions and local environment setup |
| `infra/aws/` | AWS infrastructure configuration |
| `infra/keycloak/` | Identity provider configuration |
| `infra/n8n/` | Automation workflow definitions |
| `tests/e2e/` | End-to-end tests |
| `tests/load/` | Performance and load tests |
| `.github/workflows/` | GitHub Actions workflows |

## Local Setup

These commands start the parts of the project that exist today: the local dependencies (PostgreSQL and Keycloak) and the React host application. No real secrets are needed; the example values are for local use only.

### Prerequisites

| Tool | Version |
| --- | --- |
| Git | Any recent version |
| Node.js | 20.19 or later, or 22.12 or later (required by Vite) |
| npm | Included with Node.js |
| Docker | Docker Desktop or Docker Engine with Compose v2 (`docker compose`) |

### 1. Clone the repository and switch to `test`

```bash
git clone https://github.com/UCE-HOSPITAL-DAY/UCE-hospital-Day.git
cd UCE-hospital-Day
git switch test
```

### 2. Install the JavaScript dependencies

Run this once from the repository root. npm workspaces install every app in `apps/*` and the shared package `@uce/shared` with a single lockfile.

```bash
npm install
```

### 3. Start PostgreSQL and Keycloak

```bash
cd infra/docker
cp .env.example .env
docker compose up -d
docker compose ps
```

Wait until both services show `healthy`. Keycloak can take about a minute on the first start while it imports the `uce-day-hospital` realm.

| Service | URL or port | Notes |
| --- | --- | --- |
| PostgreSQL | `localhost:5432` | Database and user come from `.env` |
| Keycloak | http://localhost:8081 | Admin console; user and password come from `.env` |

### 4. Run the React host application

From the repository root:

```bash
npm run dev -w host
```

Open http://localhost:5173. The Keycloak `hospital-web` client expects this port, so keep the default.

To check the frontend before opening a pull request, run these from the repository root:

```bash
npm run lint
npm run typecheck
npm run build
npm run test
```

They run through [Turborepo](https://turborepo.com) (`turbo.json`), which runs each task only for the packages that changed and replays the cached result of the rest: a second run with no changes finishes in milliseconds. `packages/shared` is built before the apps that use it (it has no build step of its own, since it exports TypeScript source). `npm run build` covers `apps/host` and `apps/web`; `apps/desktop` and `apps/mobile` need Tauri and Android tooling, so they are built with their own scripts. `npm run test` builds `apps/web` first because its smoke test reads `dist/`. To run one package, use `npx turbo run test --filter=host`. The cache lives in `.turbo/` and is not committed.

The backend keeps its own Maven build (`cd backend && ./mvnw clean test`). Turborepo does not wrap it: Maven already orders and caches its own modules, and wrapping it would add a Node dependency to the Java build with no gain.

### Stop the local environment

```bash
cd infra/docker
docker compose down     # keeps the data
docker compose down -v  # also deletes the database volume
```

The backend (`backend/`) runs with Java 21 and Maven (`cd backend && ./mvnw spring-boot:run`, then open http://localhost:8080/health). It needs the PostgreSQL container above, applies the Flyway migrations at startup and allows CORS for the host on port 5173. Set `SERVER_PORT` if port 8080 is already in use.

The host needs `apps/host/.env` (copy `apps/host/.env.example`) with `VITE_OIDC_AUTHORITY=http://localhost:8081/realms/uce-day-hospital` and `VITE_API_BASE_URL=http://localhost:8080`. The realm has no users: use the **Register** link on the sign-in page and read the verification email in Mailpit (http://localhost:8025). The other clients (`apps/web`, `apps/admin`, `apps/desktop`, `apps/mobile`) do not have runnable code yet. Their setup steps will be added here as each one is delivered.

## Project Roadmap

| Phase | Objective |
| --- | --- |
| Sprint 0 | Define the MVP scope, team responsibilities, and documentation baseline. |
| Sprint 1 | Review requirements, business rules, architecture, and user flows, and prepare evidence for the initial presentation. |
| Sprint 2 | Begin implementation with the monorepo, local environment, application structure, CI, and authentication. |
| Later increments | Implement the catalog and appointment flows, administrative features, notifications, sandbox payments, institutional search, and reporting. |

## Documentation and Project Tracking

System requirements, business rules, architecture diagrams, and acceptance criteria are maintained in Confluence. Epics, stories, tasks, and subtasks are tracked in Jira under project key `DP`.

- [Confluence project documentation](https://uce-day-hospital2026-t86ks6d9.atlassian.net/wiki/spaces/UDH1/overview)
- [Jira project backlog](https://uce-day-hospital2026-t86ks6d9.atlassian.net/jira/software/projects/DP/boards/1/backlog)