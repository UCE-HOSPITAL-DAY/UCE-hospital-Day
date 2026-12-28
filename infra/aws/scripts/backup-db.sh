#!/usr/bin/env bash
set -euo pipefail

backup_dir="${BACKUP_DIR:-$HOME/backups}"
keep="${BACKUP_KEEP:-7}"
postgres="${POSTGRES_CONTAINER:-uce_prod_postgres}"
stamp="$(date +%Y%m%d-%H%M)"

mkdir -p "$backup_dir"

for database in "$(docker exec "$postgres" printenv POSTGRES_DB)" "${KEYCLOAK_DB:-keycloak}"; do
  target="$backup_dir/$database-$stamp.dump"
  docker exec "$postgres" sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$1"' _ "$database" > "$target"
  echo "Backup written: $target ($(du -h "$target" | cut -f1))"
  ls -1t "$backup_dir/$database"-[0-9]*.dump | tail -n +"$((keep + 1))" | xargs -r rm --
done
