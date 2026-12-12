# iShare — source

Everything needed to run and develop the application locally.

| Folder / file | What it is |
|---|---|
| `backend/` | Spring Boot 4.2, Java 25, Gradle. One modular monolith. See [backend/README.md](backend/README.md). |
| `frontend/` | React 19, TypeScript, Vite. See [frontend/README.md](frontend/README.md). |
| `docker/local-db/` | Local PostgreSQL helper: two databases (`ishare_stable`, `ishare_dev`), module data dumps. See [docker/local-db/README.md](docker/local-db/README.md). |
| `docker/` | Seed bootstrap and the notes for the full-stack Docker run. See [docker/README.md](docker/README.md). |
| `compose.db.yaml` | PostgreSQL only. Backend and frontend run on your machine. **Daily development.** |
| `compose.yaml` | Whole stack in containers (database, backend, seed, frontend). For a demo or a clean check. |
| `.env.docker.example` | Template for `.env.docker` (Docker database password and ports). |

Commands below run from this `source/` folder unless a step says otherwise. On Windows use Git Bash for the `sh` commands.

## 1. Tools you need

| Tool | Version | Check | Notes |
|---|---|---|---|
| JDK | 25 | `"C:/Program Files/Java/jdk-25/bin/java" -version` | The Gradle toolchain finds JDK 25 itself, even if `JAVA_HOME` points to another JDK. In the IDE, select JDK 25 for the project. |
| Node.js | 20.19+ or 22.12+ | `node -v` | Vite 8 requirement. |
| npm | 10+ | `npm -v` | Comes with Node. |
| Docker Desktop | engine running | `docker info` | Needed for the database. Compose v2 (`docker compose`). |
| Git Bash | any | `sh --version` | Runs `docker/local-db/db.sh`. Not needed on Linux or macOS. |

Gradle itself needs no install: use `./gradlew` (`gradlew.bat` in PowerShell).

## 2. First-time setup

### 2.1 Configuration files

| File | Create from | Set |
|---|---|---|
| `backend/.env` | `backend/.env.example` | `DB_NAME=ishare_dev`, `DB_USERNAME`, `DB_PASSWORD` (must match step 2.2), `JWT_SECRET` (base64 of at least 32 random bytes), and the integrations you use (SMTP, Google, Cloudinary, OpenAI). |
| `.env.docker` | `.env.docker.example` | `DOCKER_DB_USERNAME` and `DOCKER_DB_PASSWORD`, equal to `DB_USERNAME` and `DB_PASSWORD` above. |
| `frontend/.env.local` | `frontend/.env.example` | `VITE_API_ORIGIN` (default `http://localhost:8080`), `VITE_GOOGLE_CLIENT_ID` if you use Google sign-in. |

All three are ignored by Git. Never commit real keys. Generate a JWT secret with: `openssl rand -base64 32`.

`backend/.env` uses SMTP settings: with a real provider (for example Gmail), registering or resetting a password sends real mail. Point `SMTP_HOST` at a test server when you do not want that.

### 2.2 Database

```sh
sh docker/local-db/db.sh up            # starts PostgreSQL, creates ishare_stable and ishare_dev
```

Then run the backend once (step 3) so Hibernate creates the tables in `ishare_dev`, and come back for:

```sh
sh docker/local-db/db.sh seed                      # 43 sample users, posts, groups ...
sh docker/local-db/db.sh snapshot-stable --yes     # copy the filled dev database to stable
```

### 2.3 Frontend dependencies

```sh
cd frontend
npm ci
```

## 3. Run every day

Three terminals.

**Database** (only if the container is not already running):

```sh
sh docker/local-db/db.sh up
```

**Backend** — http://localhost:8080

```sh
cd backend
JAVA_TOOL_OPTIONS=-Duser.timezone=Asia/Ho_Chi_Minh ./gradlew bootRun
```

PowerShell:

```powershell
cd backend
$env:JAVA_TOOL_OPTIONS='-Duser.timezone=Asia/Ho_Chi_Minh'; .\gradlew.bat bootRun
```

Ready when the log shows `Started IShareApplication` (about 15 seconds). Check: http://localhost:8080/api/v1/config/public returns JSON.

The time zone option is required on Windows set to Vietnam time. The JVM calls it `Asia/Saigon`, PostgreSQL 17 rejects that name, and the backend stops at start.

**Frontend** — http://localhost:5173

```sh
cd frontend
npm run dev
```

**Sign in** with a sample account: `<username>@example.com` / `UserDemo!2026`, for example `lan_12@example.com` (member) or `minh_admin@example.com` (admin). The full list is in `backend/src/main/resources/db/seed/user.sql`. Google sign-in works only with your own Google credentials and the `google-oauth` profile.

## 4. Tool guides

### 4.1 Database — `docker/local-db/db.sh`

One container (`ishare-db`), two databases:

- `ishare_dev`: the backend uses it. Break it freely.
- `ishare_stable`: known-good copy. No backend connects to it.

```sh
sh docker/local-db/db.sh help
```

| Command | Use it when |
|---|---|
| `up` / `down` / `status` | Start, stop, list the databases. Data stays in a Docker volume. |
| `psql [dev\|stable]` | Open a SQL shell. |
| `reset-dev` | Dev data is broken. Recreates `ishare_dev` from stable in seconds. Restart the backend after it. |
| `seed [dev\|stable]` | Load the sample data (`backend/src/main/resources/db/seed`). Safe to repeat. |
| `snapshot-stable --yes` | Replace stable with a copy of dev (first fill, or a schema-wide change). |
| `counts <module> [db]` | Row count of each table of a module. |
| `dump <module> [db]` | Write `docker/local-db/dumps/<module>.sql` (data only, repeatable). |
| `load <module> [db]` | Apply a module dump. Default target: stable. |
| `promote <module>` | A feature passed testing: refresh the dump from dev and add the data to stable. |

Working rhythm: code and test on dev. When a feature works, clean the test rows from dev, run `promote <module>`, and commit `docker/local-db/dumps/<module>.sql`. A teammate then runs `load <module> dev` to get the same data. Details and caveats: [docker/local-db/README.md](docker/local-db/README.md).

### 4.2 Backend — Gradle (`cd backend`)

| Command | Does |
|---|---|
| `./gradlew bootRun` | Run the application. |
| `./gradlew compileJava` | Compile only. Fastest check. |
| `./gradlew build` | Compile, run unit tests, build the jar. |
| `./gradlew test` | Unit and MockMvc tests. |
| `./gradlew integrationTest` | Integration tests on a disposable PostgreSQL started by Testcontainers. Needs Docker running. It never touches your dev database. |
| `./gradlew bootJar` | Build `build/libs/*.jar`. |

`src/test` is excluded from Git, so a fresh clone builds but has no tests until someone adds them.

Configuration is read from `backend/.env` (Spring properties format: `KEY=value`, no quotes). An operating-system environment variable of the same name wins. Profiles: `APP_PROFILES_ACTIVE=local` by default; add `,google-oauth` after the Google keys are set.

Hibernate `ddl-auto=update` creates and extends tables when the backend starts. There are no migration scripts, so a column rename or type change needs a manual SQL step on both databases.

API documentation: Swagger UI at `/swagger-ui.html` and OpenAPI at `/v3/api-docs` while `OPENAPI_ENABLED` and `SWAGGER_UI_ENABLED` are `true`. Access follows Spring Security, see [backend/README.md](backend/README.md).

### 4.3 Frontend — npm (`cd frontend`)

| Command | Does |
|---|---|
| `npm run dev` | Dev server on port 5173. It calls the backend directly (`VITE_API_ORIGIN`); there is no proxy. |
| `npm run build` | Type-check (`tsc -b`) and build into `dist/`. |
| `npm run lint` | oxlint. |
| `npm test` | Vitest (jsdom). |
| `npm run preview` | Serve the built `dist/`. |
| `npm run sync:design` | Copy design tokens, CSS and fonts from `docs/specs/design/handoff/css/`. Do not edit those copies by hand. |

Conventions (UI Kit only, text through `t('...')`, `api.ts` is the only place that calls the API): [frontend/README.md](frontend/README.md).

### 4.4 Whole stack in Docker — `compose.yaml`

Use it for a demo or to check that a clean machine works. It builds both images, starts PostgreSQL, loads the seed and serves the frontend on port 5173. It uses its own Docker volume and does not use `ishare_dev` or `ishare_stable`.

```sh
cp .env.docker.example .env.docker      # once, then edit
docker compose --env-file .env.docker up -d --build
docker compose --env-file .env.docker logs bootstrap
docker compose --env-file .env.docker down
```

Stop the host backend and frontend first, since they use the same ports. More in [docker/README.md](docker/README.md).

## 5. Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `invalid value for parameter "TimeZone": "Asia/Saigon"` | Add `JAVA_TOOL_OPTIONS=-Duser.timezone=Asia/Ho_Chi_Minh` (step 3). |
| `docker: error during connect` / `The system cannot find the file specified` | Docker Desktop is not running. Start it and wait until `docker info` works. |
| `password authentication failed` | `DB_USERNAME` and `DB_PASSWORD` in `backend/.env` differ from `.env.docker`. A changed password does not change an existing volume: use `docker exec -it ishare-db psql -U postgres -c "ALTER USER postgres PASSWORD '...'"`. |
| `Port 5432 is already in use` | Another PostgreSQL runs on the machine. Stop it, or set `DOCKER_DB_PORT` in `.env.docker` and `DB_PORT` in `backend/.env`. |
| `relation "..." does not exist` while seeding or dumping | The backend has not created the tables yet. Run it once against the same database. |
| Backend: `Port 8080 was already in use` | An old backend process is still running. Stop it (`Get-NetTCPConnection -LocalPort 8080`) and start again. |
| Browser: CORS error | `CORS_ALLOWED_ORIGINS` in `backend/.env` must contain the exact frontend origin, `http://localhost:5173`. Restart the backend after a change. |
| Login by Google fails | Needs `google-oauth` in `APP_PROFILES_ACTIVE`, the Google keys in `backend/.env`, `VITE_GOOGLE_CLIENT_ID` in `frontend/.env.local`, and `GOOGLE_REDIRECT_URI` registered in your Google project. |
| `snapshot-stable` or `reset-dev` cuts the backend | They close all connections to the database. Restart the backend afterwards. |
| `sh: ... \r: command not found` | A script has Windows line endings. `git checkout -- docker` restores LF (see `.gitattributes`). |

## 6. More documents

- Architecture and module design: `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md`
- Requirements per module: `docs/specs/fr/`
- UI design and handoff: `docs/specs/design/handoff/`
- Rules for agents working in this repository: `AGENTS.md`
