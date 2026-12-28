#!/usr/bin/env bash
set -euo pipefail

dump="${1:?Usage: restore-test.sh <backup.dump>}"
scratch="uce_restore_test"

cleanup() { docker rm -f "$scratch" >/dev/null 2>&1 || true; }
trap cleanup EXIT
cleanup

docker run -d --name "$scratch" -e POSTGRES_HOST_AUTH_METHOD=trust postgres:15-alpine >/dev/null
until docker exec "$scratch" pg_isready -U postgres >/dev/null 2>&1; do sleep 1; done

docker exec "$scratch" createdb -U postgres restored
docker exec -i "$scratch" pg_restore -U postgres -d restored --no-owner < "$dump"

docker exec "$scratch" psql -U postgres -d restored -c \
  "SELECT schemaname AS schema, count(*) AS tables FROM pg_tables WHERE schemaname NOT IN ('pg_catalog', 'information_schema') GROUP BY 1 ORDER BY 1"
echo "Restore verified in a throwaway container: $dump"
