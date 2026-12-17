# Local Docker runtime

This stack builds the Java 25 backend and Vite frontend, starts PostgreSQL 17 with pgvector, then loads business sample SQL. It uses its own named volume and never connects to the PostgreSQL database installed on the host.

## Start from the `source/` directory

1. Keep the private `source/backend/.env` file configured. If absent, copy `source/backend/.env.example`, set a base64 JWT secret containing at least 32 random bytes, and fill the integrations you use. The file is mounted read-only into the backend; it is excluded from image build contexts. It retains Spring Java-properties parsing, including its escaping rules.
2. Copy `.env.docker.example` to `.env.docker` and replace `DOCKER_DB_PASSWORD`. This is a separate database password; Compose overrides the host DB settings in the backend file. `.env.docker` is ignored by Git.
3. Run:

```sh
docker compose --env-file .env.docker up -d --build
docker compose --env-file .env.docker ps -a
docker compose --env-file .env.docker logs bootstrap
```

Frontend: http://localhost:5173. Backend: http://localhost:8080. Local database clients connect to `127.0.0.1:15432` using the database name, user, and password from `.env.docker`. Set `DOCKER_DB_HOST_PORT` to change the host port. Containers still connect to `database:5432`. All published ports bind to host loopback. If the frontend or backend port is already in use, change the port and its matching origin in `.env.docker` before building.

Builds require access to Docker Hub, Maven Central, Gradle distributions and npm. The Dockerfiles use multi-stage builds; tests are run separately, not during image builds. Image tags follow their selected Java/Node/PostgreSQL release lines rather than immutable digests; pin approved digests for production deployment.

## Startup and seed order

`database (healthy) -> backend (healthy, Hibernate tables created) -> bootstrap (exit 0) -> frontend`.

PostgreSQL first-volume initialization enables `vector`; it cannot load business seed before Hibernate creates the tables. Backend health uses the public config endpoint because Actuator endpoints currently require authentication. Backend HTTP is available while bootstrap runs; wait for bootstrap exit 0 before using it. Hibernate `update` follows the existing development schema strategy, not a production migration system.

`source/docker/bootstrap.sh` loads only `common.sql`, `user.sql`, `group.sql`, `post.sql`, `interaction.sql`, `statistics.sql`, and `administration.sql` from `source/backend/src/main/resources/db/seed`. The manifest is explicit because alphabetical order violates foreign-key dependencies. Add future modules to this manifest in dependency order. `db/maintenance` SQL is excluded: schema maintenance must be reviewed separately.

The script removes standalone BEGIN/COMMIT wrappers and executes all modules in one fail-fast transaction, protected by a transaction advisory lock. It does not delete, truncate or reset data. The seeds skip existing natural keys; they do not restore passwords or changed accounts. Sample accounts: `minh_admin@example.com`, `lan_12@example.com`, or the additional regular members documented in `user.sql`; password `UserDemo!2026`. Google-only sample identities cannot authenticate with real Google.

To apply newly added seed rows to the same volume:

```sh
docker compose --env-file .env.docker run --rm bootstrap
```

Seed is for development demonstration, not production or a data migration mechanism. Do not mix it with previous acceptance datasets. Reapplying seed can reinsert a sample row that was deliberately deleted.

## Integrations and background work

SMTP, Google, Cloudinary and OpenAI settings come from the existing backend `.env`. There is no local SMTP service. `localhost` inside a container refers to that container; use `host.docker.internal` for a service running on the Docker Desktop host. Gmail SMTP remains its external hostname.

The default profiles `local,integration-test,docker-jobs` run Trending, the hourly all-time leaderboard, content moderation and embedding, hold and sanction expiry, poll closing, and cache cleanup. Trending runs on startup and then every 15 minutes. The leaderboard refreshes at startup if this hour has no snapshot and at the top of each hour in Vietnam time. Email delivery, account lifecycle cleanup, and permanent post deletion are disabled for the demo. Use `local` for the full set of workers. Add `google-oauth` to enable Google OAuth with your configured credentials. Existing environment files that explicitly set `DOCKER_APP_PROFILES_ACTIVE` need `docker-jobs` in that list.

The browser uses `DOCKER_BACKEND_ORIGIN` baked into the frontend image; never set it to `http://backend:8080`. Changing it requires rebuilding the frontend. Backend CORS/link generation uses `DOCKER_FRONTEND_ORIGIN`. Google Cloud must allow the exact `DOCKER_GOOGLE_REDIRECT_URI`, including the public backend port. External credentials are not validated by a successful container health check.

## Persistence and troubleshooting

```sh
docker compose --env-file .env.docker logs --tail=100 backend bootstrap
docker compose --env-file .env.docker down
```

`down` preserves the named database volume. Do not remove it unless you intend to lose that Docker database. Changing database credentials does not change an already initialized PostgreSQL volume's password; use SQL administration for existing volumes. Fix a bootstrap SQL error and rerun the bootstrap command; its failed attempt has rolled back. On startup failure, check for unavailable ports, registry/network failures, missing JWT configuration, or invalid integration credentials/profile selection.

Related: `../compose.yaml`, `../.env.docker.example`, `../backend/src/main/resources/db/README.md`.

## Verification performed

A fresh Compose volume booted successfully with 43 users, 39 profiles, 23 posts and one group. Admin and regular-user password login succeeded. Frontend root and SPA login route returned HTTP 200. A second bootstrap kept counts unchanged. Missing seed input failed immediately; invalid enum seed input rolled back all inserted users/posts before correction. These checks do not certify real provider delivery or browser OAuth completion.
