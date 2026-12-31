# syntax=docker/dockerfile:1

# Production image for the React host application (apps/host).
# Build from the repository root so npm workspaces can resolve @uce/shared:
#   docker build -f apps/host/Dockerfile -t uce-host .

# ---- Build stage ----
FROM node:22-alpine AS build
WORKDIR /app

# Install dependencies first to reuse the layer cache when only source code changes.
COPY package.json package-lock.json ./
COPY apps/host/package.json apps/host/
COPY packages/shared/package.json packages/shared/
RUN npm ci --no-audit --no-fund

COPY packages/shared packages/shared
COPY apps/host apps/host

# Vite reads these at build time, so they are build arguments, not runtime variables.
ARG VITE_OIDC_AUTHORITY
ARG VITE_API_BASE_URL
# Optional: Sentry error tracking (DP-259). Without a DSN it stays off.
ARG VITE_SENTRY_DSN
ARG VITE_SENTRY_ENVIRONMENT
ENV VITE_OIDC_AUTHORITY=$VITE_OIDC_AUTHORITY \
    VITE_API_BASE_URL=$VITE_API_BASE_URL \
    VITE_SENTRY_DSN=$VITE_SENTRY_DSN \
    VITE_SENTRY_ENVIRONMENT=$VITE_SENTRY_ENVIRONMENT

RUN npm run build -w host

# ---- Runtime stage ----
# Official nginx, set up to run as its non-root user (101) and to listen on port 8080.
# nginx-unprivileged is not used because it gets the nginx security fixes later (DP-254).
FROM nginx:1.30-alpine AS runtime

# Without root, nginx cannot switch users or write its PID file and temporary files in the
# default folders, so they go to /tmp.
RUN sed -i \
      -e '/^user /d' \
      -e 's,^pid .*,pid /tmp/nginx.pid;,' \
      -e '/^http {/a \    client_body_temp_path /tmp/client_temp;\n    proxy_temp_path /tmp/proxy_temp;\n    fastcgi_temp_path /tmp/fastcgi_temp;\n    uwsgi_temp_path /tmp/uwsgi_temp;\n    scgi_temp_path /tmp/scgi_temp;' \
      /etc/nginx/nginx.conf

COPY apps/host/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/apps/host/dist /usr/share/nginx/html

USER 101

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -q --spider http://127.0.0.1:8080/ || exit 1
