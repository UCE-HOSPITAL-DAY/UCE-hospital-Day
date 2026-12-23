# apps/desktop

Tauri desktop client that packages the apps/host build.

The window loads the React Host: the Vite dev server of apps/host in development
and `apps/host/dist` in production builds. This package defines no screens of
its own; every screen lives in apps/host.

See the [src folder convention](https://uce-day-hospital2026-t86ks6d9.atlassian.net/wiki/spaces/UDH1/pages/12156973/Frontend+Stack+Architecture).

## Layout

| Path | Purpose |
| --- | --- |
| `src-tauri/` | Rust entry point, Tauri configuration, capabilities and icons |
| `src-tauri/tauri.conf.json` | Window, `devUrl` (apps/host dev server) and `frontendDist` (`../../host/dist`) |
| `src/` | Folders of the src convention, reserved for desktop-only code |
| `.env.example` | Environment values passed to the apps/host build |

## Requirements (Windows)

1. Node 24 and npm, as for the rest of the monorepo.
2. Rust stable with the MSVC toolchain: install [rustup](https://rustup.rs) and run
   `rustup default stable-msvc`.
3. Visual Studio Build Tools with the "Desktop development with C++" workload.
4. Microsoft Edge WebView2 Runtime. It ships with Windows 10 (1803 and later) and
   Windows 11; otherwise install the Evergreen runtime from Microsoft.

See the [Tauri prerequisites](https://v2.tauri.app/start/prerequisites/) for macOS and Linux.

## Environment

The React Host reads `VITE_API_BASE_URL` (backend origin on AWS),
`VITE_OIDC_AUTHORITY` (Keycloak realm URL) and `VITE_DESKTOP_PERSIST_SESSION`
(see [Session storage](#session-storage)) at build time.

1. Copy `.env.example` to `.env` in this folder and fill in the values.
2. `npm run dev` and `npm run build` load `.env` into the Tauri CLI process. Tauri
   runs the apps/host dev server or build with that environment, and Vite gives it
   priority over `apps/host/.env`.

Without `apps/desktop/.env`, the values from `apps/host/.env` are used. Never commit `.env`.

Each server environment has one domain: the backend is under `/api` and
`/health`, and Keycloak under `/keycloak` (DP-335).

| Environment | `VITE_API_BASE_URL` | `VITE_OIDC_AUTHORITY` |
| --- | --- | --- |
| QA | `https://grupo4qa.programacionwebuce.net` | `https://grupo4qa.programacionwebuce.net/keycloak/realms/uce-day-hospital` |
| PROD | `https://grupo4prod.programacionwebuce.net` | `https://grupo4prod.programacionwebuce.net/keycloak/realms/uce-day-hospital` |

Write `VITE_API_BASE_URL` without `/api`: the client adds `/api/v1` to each request.

Vite reads these values at build time, so the app keeps the values it was built
with. After changing `.env`, build the app again (`npm run build`, or restart
`npm run dev`).

The CSP in `src-tauri/tauri.conf.json` allows both domains
(`https://grupo4qa.programacionwebuce.net` and
`https://grupo4prod.programacionwebuce.net`). If a domain changes, update
`connect-src` in both `csp` and `devCsp`, and the values in `.env`.

## Sign-in

The desktop client signs in through the system browser; it never shows a
credentials form in its own window (Authorization Code with PKCE, public client
`hospital-desktop`).

1. The React Host picks its platform in `apps/host/src/platform/index.ts`: Tauri
   first, then Capacitor, then the web. On desktop it uses the Tauri adapter and
   `desktop-sign-in.ts` from the same folder.
2. The shell binds a one-shot listener on `127.0.0.1` with a dynamic port
   (`src-tauri/src/loopback.rs`). Keycloak accepts any port for the registered
   `http://127.0.0.1/*` redirect URI (RFC 8252).
3. Keycloak opens in the system browser. After sign-in it redirects to
   `http://127.0.0.1:<port>/callback`; the shell returns that URL to the React Host.
4. oidc-client-ts checks the state and exchanges the code with PKCE from the
   webview. This needs the Tauri origins in the `webOrigins` of `hospital-desktop`
   (`infra/keycloak/realm-uce-day-hospital.json`).

Sign-out revokes the refresh token, removes the local session and opens the
Keycloak sign-out page in the system browser, so the next sign-in asks for
credentials again.

## Session storage

`VITE_DESKTOP_PERSIST_SESSION` (default `true`) decides where the signed-in user
is kept. The React Host chooses the storage in
`apps/host/src/platform/tauri-platform-adapter.ts`, and `apps/host/src/config/oidc.ts`
stores the user through `SecureStateStore`, the same store the mobile client uses.

With `true`, the session survives restarting the app and tokens never touch the
webview's local or session storage (`src-tauri/src/secure_storage.rs`):

- The signed-in user (access, refresh and ID tokens) is encrypted with AES-256-GCM
  in `session.bin` inside the app's local data directory
  (`%LOCALAPPDATA%\com.uce.dayhospital.desktop` on Windows).
- The random encryption key is the only secret in the operating-system
  credential store: Windows Credential Manager (generic credential
  `session-encryption-key.com.uce.dayhospital.desktop`), the macOS Keychain or the
  Secret Service on Linux. A whole OIDC user is larger than the ~2560 bytes a
  Credential Manager secret allows, so only the key goes there.
- The webview can only read and write the desktop OIDC user
  (`oidc.user:<authority>:hospital-desktop`); other keys are rejected.
- Signing out deletes the file and the key. If the key is missing or the file
  was modified, the session is discarded and the user signs in again.

With `false`, the user stays in the window's session storage and the session
ends when the app closes. Nothing goes to local storage in either mode.

Only the short-lived sign-in state (the PKCE verifier) stays in session storage
until the code is exchanged.

## Development

From the repository root:

```bash
npm install
npm run dev --workspace apps/desktop
```

Tauri starts the apps/host Vite dev server on port 5173 and opens the desktop
window. The first run compiles the Rust crate and takes several minutes.

## Production build

```bash
npm run build --workspace apps/desktop
```

This builds apps/host for production (`npm run build:web`) and then the desktop
executable. To compile without creating installers:

```bash
cd apps/desktop
npx tauri build --debug --no-bundle
```

Output goes to `src-tauri/target/`, which is not versioned.

## Scripts

| Script | Description |
| --- | --- |
| `dev` | Run the desktop window against the apps/host dev server |
| `build` | Build apps/host for production and the desktop app |
| `dev:web` | Start only the apps/host dev server (used by Tauri) |
| `build:web` | Build only apps/host for production (used by Tauri) |
| `tauri` | Run any Tauri CLI command |
