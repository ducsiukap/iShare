# Local database: stable and dev

Backend and frontend run on the host (`gradlew bootRun`, `npm run dev`). Only PostgreSQL runs in Docker, in one container with two databases:

| Database | Used by | Purpose |
|---|---|---|
| `ishare_dev` | the backend (`DB_NAME=ishare_dev` in `source/backend/.env`) | Working database. Break it freely. |
| `ishare_stable` | nobody (no backend connects to it) | Known-good reference. Source of `reset-dev`. |

All commands go through one script (Docker is the only requirement; on Windows use Git Bash):

```sh
sh source/docker/local-db/db.sh help
```

## First time

1. In `source/`, copy `.env.docker.example` to `.env.docker`, set `DOCKER_DB_USERNAME` and `DOCKER_DB_PASSWORD`. Use the same user and password as `DB_USERNAME` and `DB_PASSWORD` in `source/backend/.env`, and set `DB_NAME=ishare_dev` there.
2. `sh source/docker/local-db/db.sh up`. This creates both databases, each with the `vector`, `pg_trgm` and `unaccent` extensions.
3. Start the backend once (`cd source/backend && ./gradlew bootRun`). Hibernate creates the tables in `ishare_dev`.
4. `sh source/docker/local-db/db.sh seed` loads the sample users and content (`db/seed`).
5. `sh source/docker/local-db/db.sh snapshot-stable --yes` copies the filled `ishare_dev` to `ishare_stable`.

**Windows in the Vietnam time zone:** the JVM reports `Asia/Saigon`, which PostgreSQL 17 rejects (`invalid value for parameter "TimeZone"`) and the backend fails at start. Start it with the standard name:

```sh
JAVA_TOOL_OPTIONS=-Duser.timezone=Asia/Ho_Chi_Minh ./gradlew bootRun       # Git Bash
$env:JAVA_TOOL_OPTIONS='-Duser.timezone=Asia/Ho_Chi_Minh'; .\gradlew.bat bootRun   # PowerShell
```

Someone who gets the repository with module dumps applies them after step 4: `db.sh load <module> dev`.

## Every day

| Situation | Command |
|---|---|
| Dev data is broken or you want a clean start | `db.sh reset-dev`, then restart the backend |
| A feature passed testing | `db.sh promote <module>` |
| Look at data | `db.sh psql` or `db.sh counts <module>` |

`reset-dev` closes every connection to `ishare_dev`. Restart the backend afterwards. The schema of `ishare_stable` can be older than the code; Hibernate `update` adds the new tables and columns when the backend starts.

## After a feature is tested OK

```sh
sh source/docker/local-db/db.sh promote chat
```

This does two things:

1. Writes `source/docker/local-db/dumps/chat.sql` from `ishare_dev`: only the tables of that module (`modules.txt`), data only, one `INSERT ... ON CONFLICT DO NOTHING` per row, and the id counters moved past the loaded ids.
2. Loads that file into `ishare_stable` in a single transaction, and prints the row counts.

Commit `dumps/<module>.sql`. Anyone can then run `db.sh load <module> dev` and get the same data. Loading is safe to repeat: existing rows stay.

Things to know:

- A dump refers to rows of other modules by id (a message points to its sender). The target database must already contain them. Promote or load `user` first when the data uses accounts that exist only in dev.
- Clean `ishare_dev` before you promote. Test accounts, sessions and junk rows would end up in the dump. Delete them, or keep only what should be shared.
- Do not put real data or real passwords in a dump. It is committed to Git.
- When an entity gets a new table, add it to `modules.txt`.

## Why not one database

`reset-dev` is `CREATE DATABASE ishare_dev TEMPLATE ishare_stable`: a file-level copy that takes seconds. It needs `ishare_stable` to have no open connections, so the backend must never connect to it.
