#!/bin/sh
# Local database helper: one PostgreSQL container, two databases (stable and dev).
# Needs only Docker; pg_dump and psql run inside the container. Run from any directory:
#   sh source/docker/local-db/db.sh help
set -eu
export MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*' # Git Bash on Windows must not rewrite /tmp/... arguments

here=$(cd "$(dirname "$0")" && { pwd -W 2>/dev/null || pwd; })
src=$(cd "$here/../.." && { pwd -W 2>/dev/null || pwd; })
container=ishare-db
stable=ishare_stable
dev=ishare_dev
envfile="$src/.env.docker"
modules="$here/modules.txt"
dumps="$here/dumps"

dbuser=$(grep -E '^DOCKER_DB_USERNAME=' "$envfile" 2>/dev/null | cut -d= -f2- || true)
dbuser=${dbuser:-postgres}

die() { printf 'error: %s\n' "$*" >&2; exit 1; }
dx() { docker exec -i "$container" "$@"; }
psqlc() { _db=$1; shift; dx psql -X -q -v ON_ERROR_STOP=1 -U "$dbuser" -d "$_db" "$@"; }

need_container() {
    [ "$(docker inspect -f '{{.State.Running}}' "$container" 2>/dev/null || echo false)" = true ] \
        || die "container $container is not running. Start it: sh source/docker/local-db/db.sh up"
}

resolve_db() {
    case "${1:-}" in
        stable) echo "$stable" ;;
        dev | '') echo "$dev" ;;
        "$stable" | "$dev") echo "$1" ;;
        *) die "unknown database '$1' (use stable or dev)" ;;
    esac
}

tables_of() {
    _t=$(grep -E "^$1:" "$modules" | cut -d: -f2- || true)
    [ -n "$_t" ] || die "unknown module '$1'. Known: $(grep -vE '^#' "$modules" | cut -d: -f1 | tr '\n' ' ')"
    echo $_t
}

kill_sessions() {
    psqlc postgres -t -A -c "SELECT count(pg_terminate_backend(pid)) FROM pg_stat_activity WHERE datname = '$1' AND pid <> pg_backend_pid()" > /dev/null
}

cmd_up() {
    [ -f "$envfile" ] || die "$envfile is missing. Copy .env.docker.example and set DOCKER_DB_PASSWORD."
    docker compose -f "$src/compose.db.yaml" --env-file "$envfile" up -d --wait
    cmd_status
}

cmd_down() { docker compose -f "$src/compose.db.yaml" --env-file "$envfile" down; }

cmd_status() {
    need_container
    psqlc postgres -c "SELECT datname AS database, pg_size_pretty(pg_database_size(datname)) AS size FROM pg_database WHERE datname IN ('$stable','$dev') ORDER BY 1"
}

# dev := copy of stable. Stop (or restart afterwards) the backend: its connections are closed.
cmd_reset_dev() {
    need_container
    kill_sessions "$dev"; kill_sessions "$stable"
    psqlc postgres -c "DROP DATABASE IF EXISTS $dev"
    psqlc postgres -c "CREATE DATABASE $dev TEMPLATE $stable"
    echo "$dev recreated from $stable. Restart the backend."
}

# stable := copy of dev (whole database). Use it for the first fill or after a schema-wide change.
cmd_snapshot_stable() {
    need_container
    [ "${1:-}" = "--yes" ] || die "this REPLACES $stable with the current $dev. Repeat with --yes."
    kill_sessions "$dev"; kill_sessions "$stable"
    psqlc postgres -c "DROP DATABASE IF EXISTS $stable"
    psqlc postgres -c "CREATE DATABASE $stable TEMPLATE $dev"
    echo "$stable replaced by a copy of $dev."
}

# Business sample data from source/backend/src/main/resources/db/seed, in the manifest order of source/docker/bootstrap.sh.
cmd_seed() {
    need_container
    db=$(resolve_db "${1:-dev}")
    dx rm -rf /tmp/seed /tmp/bootstrap.sh
    docker cp "$src/docker/bootstrap.sh" "$container:/tmp/bootstrap.sh"
    docker cp "$src/backend/src/main/resources/db/seed" "$container:/tmp/seed"
    dx env PGHOST=/var/run/postgresql PGDATABASE="$db" PGUSER="$dbuser" PGPASSWORD=unused SEED_DIR=/tmp/seed sh /tmp/bootstrap.sh
}

# Data-only, idempotent (ON CONFLICT DO NOTHING) dump of one module's tables.
cmd_dump() {
    need_container
    [ -n "${1:-}" ] || die "usage: db.sh dump <module> [dev|stable]"
    module=$1; db=$(resolve_db "${2:-dev}"); tables=$(tables_of "$module")
    targs=""; for t in $tables; do targs="$targs -t public.$t"; done
    mkdir -p "$dumps"
    out="$dumps/$module.sql"
    {
        printf -- '-- Module data dump: %s (from %s). Tables: %s\n' "$module" "$db" "$tables"
        printf -- '-- Load with: sh source/docker/local-db/db.sh load %s [dev|stable]. Safe to repeat: existing rows are kept.\n' "$module"
        printf -- '-- Needs the referenced rows of other modules (for example users) to exist already.\n'
        # shellcheck disable=SC2086
        # \restrict/\unrestrict carry a random token per run; drop them so a repeated dump gives no Git diff.
        dx pg_dump -U "$dbuser" -d "$db" --data-only --column-inserts --on-conflict-do-nothing \
            --no-owner --no-privileges --strict-names $targs | grep -vE '^\\(un)?restrict '
        printf -- '\n-- Move identity/serial counters past the loaded ids.\n'
        psqlc "$db" -t -A -c "SELECT format('SELECT setval(%L, (SELECT COALESCE(MAX(id), 1) FROM public.%I), (SELECT count(*) > 0 FROM public.%I));', pg_get_serial_sequence(t, 'id'), t, t) FROM unnest(string_to_array('$tables', ' ')) AS t WHERE pg_get_serial_sequence(t, 'id') IS NOT NULL"
    } > "$out.tmp" || { rm -f "$out.tmp"; die "dump failed (has the backend created the tables in $db?)"; }
    grep -q "PostgreSQL database dump complete" "$out.tmp" || { rm -f "$out.tmp"; die "pg_dump produced no complete dump (missing table or error above)"; }
    mv "$out.tmp" "$out"
    echo "wrote ${out#$src/} ($(grep -c '^INSERT INTO' "$out") rows)"
}

cmd_load() {
    need_container
    [ -n "${1:-}" ] || die "usage: db.sh load <module> [stable|dev]"
    module=$1; db=$(resolve_db "${2:-stable}")
    file="$dumps/$module.sql"
    [ -f "$file" ] || die "${file#$src/} not found. Create it with: db.sh dump $module"
    docker cp "$file" "$container:/tmp/load-$module.sql"
    psqlc "$db" -1 -f "/tmp/load-$module.sql"
    echo "loaded $module into $db"
}

# After a feature passed testing in dev: refresh the module dump and add its data to stable.
cmd_promote() {
    [ -n "${1:-}" ] || die "usage: db.sh promote <module>"
    cmd_dump "$1" dev
    cmd_load "$1" stable
    cmd_counts "$1" stable
}

cmd_counts() {
    need_container
    [ -n "${1:-}" ] || die "usage: db.sh counts <module> [dev|stable]"
    module=$1; db=$(resolve_db "${2:-dev}"); tables=$(tables_of "$module")
    sql=""
    for t in $tables; do sql="${sql}${sql:+ UNION ALL }SELECT '$t' AS table_name, count(*) AS rows FROM $t"; done
    psqlc "$db" -c "$sql ORDER BY 1"
}

cmd_psql() {
    need_container
    db=$(resolve_db "${1:-dev}")
    docker exec -it "$container" psql -U "$dbuser" -d "$db"
}

cmd_help() {
    cat <<'TEXT'
sh source/docker/local-db/db.sh <command>

  up                         start PostgreSQL (needs .env.docker)
  down                       stop it (data is kept in the named volume)
  status                     list the two databases
  psql [dev|stable]          open psql

  reset-dev                  dev := copy of stable (use after a failed experiment)
  snapshot-stable --yes      stable := copy of dev (first fill, or schema-wide change)
  seed [dev|stable]          load db/seed sample data (after the backend created the tables)

  dump <module> [dev|stable]   write source/docker/local-db/dumps/<module>.sql (default from dev)
  load <module> [stable|dev]   apply a module dump (default into stable)
  promote <module>             dump from dev, then load into stable
  counts <module> [dev|stable] row count of each table of the module
TEXT
}

cmd=${1:-help}; [ $# -gt 0 ] && shift
case "$cmd" in
    up) cmd_up ;;
    down) cmd_down ;;
    status) cmd_status ;;
    psql) cmd_psql "$@" ;;
    reset-dev) cmd_reset_dev ;;
    snapshot-stable) cmd_snapshot_stable "$@" ;;
    seed) cmd_seed "$@" ;;
    dump) cmd_dump "$@" ;;
    load) cmd_load "$@" ;;
    promote) cmd_promote "$@" ;;
    counts) cmd_counts "$@" ;;
    help | -h | --help) cmd_help ;;
    *) cmd_help; exit 1 ;;
esac
