#!/bin/sh
# Language: English. Runs only explicitly ordered business seeds, never maintenance SQL.
set -eu
: "${PGHOST:?PGHOST is required}"
: "${PGDATABASE:?PGDATABASE is required}"
: "${PGUSER:?PGUSER is required}"
: "${PGPASSWORD:?PGPASSWORD is required}"
seed_dir=${SEED_DIR:-/seed}
plan=$(mktemp)
trap 'rm -f "$plan"' EXIT HUP INT TERM

# One transaction and one lock across ALL modules; an error rolls back the whole load.
printf '%s\n' "SELECT pg_advisory_xact_lock(724195602);" > "$plan"
for module in common user group post interaction statistics administration; do
    file="$seed_dir/$module.sql"
    if [ ! -r "$file" ]; then
        printf 'Missing required seed: %s\n' "$file" >&2
        exit 1
    fi
    printf '\n-- Module: %s\n' "$module" >> "$plan"
    # Existing standalone scripts own their transaction. Remove only their wrappers
    # so psql --single-transaction controls atomicity of the combined bootstrap.
    sed 's/\r$//' "$file" | sed '/^[[:space:]]*BEGIN;[[:space:]]*$/d; /^[[:space:]]*COMMIT;[[:space:]]*$/d' >> "$plan"
    printf '\n' >> "$plan"
done
psql -X --no-password --set=ON_ERROR_STOP=1 --single-transaction --file="$plan"
printf 'Bootstrap completed: common, user, group, post, interaction, statistics, administration.\n'
