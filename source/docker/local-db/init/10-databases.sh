#!/bin/sh
# Runs once, on the first start of an empty volume.
# ishare_stable: reference copy, never used by the backend (so it can serve as a template).
# ishare_dev: working database the backend connects to; recreate it from stable with db.sh reset-dev.
set -eu

for db in ishare_stable ishare_dev; do
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -c "CREATE DATABASE $db"
    # Extensions are created here so that both databases, and every copy made from them, have them.
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$db" <<'SQL'
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;
SQL
done
