# iShare Backend

> Current User readiness and integrated verification: [T20 handoff](../../.agents/.gpt/coding/output/plans/2026-12-07-user/T20-HANDOFF.md). Earlier task checkpoints below are historical; T13/T17 dependent reader integration and manual acceptance remain open.

<!-- Language: English, following the repository documentation convention. -->

> **Module entity checkpoint — step 5:** all 65 table mappings now include
> the 119 bidirectional business associations and 18 unidirectional audit references.
> Three trending entities use MapsId. Source/diagram reconciliation and compilation
> passed; Hibernate metadata startup, PostgreSQL schema/SQL and runtime behavior
> remain unverified. No test, database or provider was started.
>
> Helpers can initialize lazy collections and belong inside the owning use case's
> transaction/managed graph. Required links cannot be cleared; occupied one-to-one
> links are rejected. No cascade, orphan removal, eager graph or enhancement was added.
>
> Review the [module/entity plan](../../.agents/.claude/system_analysis/output/architecture/2026-12-06-module-packages-entities-plan.md)
> and [mapping register](../../.agents/.claude/system_analysis/output/architecture/2026-12-06-module-entity-mapping-register.md).
>
> **Current audit contract:** command/query DTOs expose nullable actor/target/context
> IDs, validated as positive when present. The two entities hold write-once LAZY
> references, without inverse audit collections or cascade. Strict MapStruct uses
> typed getReference conversion and identifier-only reads, without foreign display
> lookups. FK paths are fixed in filters; actual SQL still needs verification.
>
> Callers authorize references and decide transaction/failure policy. No service
> transaction, retry, event, HTTP audit route or historical-ID backfill was added.
> Old scalar constructor calls must migrate to the extended contract, preferably
> builders. Existing historical rows may still have null references.

One Spring Boot 4.2.0 application, Java 25, one Gradle project. The target is a
modular monolith with 11 business modules, `common` and technical `workflow`.
Modules follow controller/service/repository/entity layers. Common step 1 now
provides typed configuration and business time. Step 2 adds business JSON/error
contracts; step 3 adds the CORS/security boundary. Step 4 adds database-backed
feature switches and the public config API. Step 5 adds an immutable in-memory
switch cache with invalidation after transaction commit. Step 6 adds pagination
DTOs, a time/ID cursor codec and pure claim rules. Step 7 adds an opt-in,
single-instance sliding-window rate limiter. Step 8 adds SMTP and Cloudinary
transport adapters. Step 9 adds boundary checks and the independent-common handoff.
Completion items 1-5 add API prefixes, exception helpers, MIME/MB constants,
statistics periods and the local inherited-DTO guard. Item 6 reconciles ARCH/ADR.
Common SSE core now includes registry, bounded delivery, heartbeat/lifecycle and
metrics; its implementation/handoff was reviewed. JWT/account gates, the
authenticated stream endpoint, FE integration and business module use cases remain
unimplemented. Audit references and ID contracts are now implemented in source. Runtime verification of the new SSE pipeline is deferred under the
stakeholder's no-test-until-requested instruction. ARCH-001 v0.11 and ADR-002/003
reflect that distinction. Earlier checkpoint notes describe their historical
scope. Backend messages remain Vietnamese; frontend i18n keys remain required.

## Build and test

Backend test sources and fixtures are intentionally excluded from Git by the stakeholder's decision. Commands and recorded results below refer to the local workspace where they remain. A fresh clone can build production code but does not receive these suites; NO-SOURCE/zero tests does not reproduce verification.

Run from `source/backend` with JDK 25 using the included wrapper:

```powershell
.\gradlew.bat clean build
```

On Linux/macOS use `sh ./gradlew clean build`. Boot's BOM manages Spring,
Hibernate, PostgreSQL and Lombok versions. Existing explicit versions for
MapStruct, Cloudinary, OpenAI, springdoc and ArchUnit are retained.

Step 4 also requires PostgreSQL integration verification with Docker running:

```powershell
.\gradlew.bat clean build integrationTest
```

`build` runs the unit/MockMvc suite; `integrationTest` is a separate task and is
not silently substituted by it. The latter uses Testcontainers 2.0.5 (Boot BOM)
and a disposable `pgvector/pgvector:pg17` database, fails when Docker is unavailable,
and never uses the developer's `.env` database. Container images may be downloaded
on first use. Test resources include only fake credentials; the dynamic datasource
points to the container. No H2 or disabled-without-Docker fallback is used.

Tests cover context/config imports, optional Google registration, protected
OpenAPI/Swagger UI and Lombok/MapStruct processing. They load dummy credentials,
exclude datasource auto-configuration and do not call external services. They
do not verify cross-module FKs, OAuth popup, job recovery or browser behavior.
Step 2 tests isolate MVC/writer behavior; step 3 tests exercise the actual
Security filter chain, server CORS policy, JSON errors and role rules.
Step 4 unit/config/security tests mock only the database-dependent switch service
and startup initializer when datasource auto-configuration is excluded. The real
PostgreSQL integration suite uses the actual controller/service/repository/entity
and startup seed, without those mocks.

## Dependency audit

Baseline: [ARCH-001 v0.11](../../.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md),
[ADR-002](../../.agents/.claude/system_analysis/output/adr/ADR-002-four-layer-backend-modules.md),
[ADR-003](../../.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md).
Libraries provide capabilities; they do not implement the business requirements.

| Capability | Library / decision |
| --- | --- |
| REST, multipart, SSE, JSON | WebMVC starter; no WebFlux/WebSocket starter required |
| Validation | Validation starter |
| Persistence, JDBC, transaction, pool | Data JPA starter + PostgreSQL JDBC; Hibernate/JDBC/HikariCP are already transitive |
| Vector mapping | Hibernate Vector, aligned with Hibernate by the BOM |
| JWT, passwords | Security + OAuth2 Resource Server; includes JOSE/Nimbus and Security Crypto, no separate JWT/BCrypt library |
| Google backend redirect/callback | OAuth2 Client starter, retained |
| SMTP | Mail starter; notification queue remains domain data |
| OpenAPI/UI | springdoc 3.2.1, retained |
| DTO mapping | MapStruct 1.6.3 and processor |
| Accessors/builders | Lombok compile-time only; selective annotations on JPA entities |
| Processor interoperability | lombok-mapstruct-binding 0.2.0 on main and test processor paths |
| Media | Cloudinary HTTP5 SDK 2.6.0 |
| AI | OpenAI Java SDK 4.114.0 |
| Monitoring | Actuator with existing metrics; no unselected monitoring backend |
| Tests | MVC/Security test starters already include Boot test/JUnit/Mockito/AssertJ |
| Architecture checks | ArchUnit JUnit 6, 1.5.1; service cycles and persistence associations need separate rules |
| RabbitMQ | Removed; direct service calls and jobs replace broker/outbox |

No missing mandatory runtime framework dependency was found for the agreed
design. Scheduling comes from Spring Context, SSE from MVC, CORS from Security,
and FK mapping from JPA/Hibernate. No Quartz, Spring Batch, Retry/Resilience4j,
Redis, Modulith, Flyway or Liquibase is needed by the current decisions.
Configuration metadata processing is now included for common property groups.
Testcontainers PostgreSQL/JUnit support is now included only in the dedicated
integrationTest source set. JPA test slices and provider mocks remain deferred.
H2 is not a replacement for PostgreSQL vector/SQL integration tests.

The [OpenAI SDK documentation](https://github.com/openai/openai-java#retries)
describes automatic retries. The future client factory must explicitly apply
`maxRetries(0)` when the job owns retries. Reserved YAML sets SDK retries to zero
and moderation to two total attempts (initial plus one retry, per content version).
These properties do not change SDK behavior until a client consumes them.
The factory must also apply the reserved moderation/embedding 5s and generation
10s timeouts. Job schedule/batch/concurrency remain open. Persisted claim/version/
attempt state and scheduling activation still need implementation.

## Local environment

[`application.yml`](src/main/resources/application.yml) imports
`optional:file:${APP_ENV_FILE:./.env}[.properties]`; no dotenv library is needed.
Run commands and the IDE from `source/backend`. OS environment variables override
the imported values. The tracked [`.env.example`](.env.example) documents the supported
variables. `.env` contains ignored machine-local credentials; never commit it.

```powershell
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item -LiteralPath .env.example -Destination .env
}
```

Use Java-properties syntax: `KEY=value`, no `export` or surrounding quotes,
escaped literal backslashes. Select `APP_ENV_FILE` in the launch environment;
the file cannot use its contents to locate itself. Tests use a fake fixture.

RabbitMQ/outbox/consumer-retry keys were removed; other local values are preserved.
Provision PostgreSQL and local SMTP separately. Google registration remains
opt-in: set credentials, register the backend callback URI, then enable
`APP_PROFILES_ACTIVE=local,google-oauth`. T09 now implements the iShare code-flow popup; see the T09 notes below.

FE `http://localhost:5173` calls BE `http://localhost:8080` directly.
`app.cors.allowed-origins` is now enforced by Security. Backend
OAuth popup/postMessage handling is implemented in T09. Per-attempt HttpOnly cookies provide temporary OAuth correlation only; API access/refresh remain the explicit stateless transport.

Native YAML enables virtual threads, keeps Hibernate update/open-in-view=false,
sets Hibernate JDBC time zone to UTC, and disables built-in ProblemDetail. The
business `{code, message, data}` envelope is used by MVC handlers, authentication/
access-denied handlers and CORS rejection.
JWT TTLs are reserved at 1h/30d; tokens will be stored in localStorage by FE with
refresh rotation enforced by BE. Admin feature switches remain DB-backed.
Production deployment configuration is deferred.

Hibernate does not provision vector/pg_trgm/unaccent or every specialized index;
prepare extensions before mapping vector columns. Entity association annotations
will supply FK metadata, including permitted cross-module mappings. No standalone
FK script or migration framework is added.

Swagger UI: `/swagger-ui/index.html`; schema: `/v3/api-docs`. Both remain protected
by default Spring Security. OpenAPI itself is not wrapped in the business envelope.

## Common package organization

The stakeholder's folder correction supersedes the previous four-directories-only
rule. Controller/service/repository/entity remain logical application layers;
technical configuration, security, DTOs, exceptions and utilities have dedicated
packages. Controller contains actual HTTP controllers; service contains use cases
and service interfaces/implementations, not properties or generic helpers.

```text
common/
├── config/             CommonConfiguration, SecurityConfig
│   └── properties/     Frontend/Cors/MailSender/CloudinaryProperties
├── dto/response/       ApiResponse
├── exception/          ErrorCode, CommonErrorCode, BusinessException, ApiExceptionHandler
├── security/           JsonAuthenticationEntryPoint, JsonAccessDeniedHandler
├── util/time/          BusinessTime
├── web/                ApiResponseWriter
├── bootstrap/          ConfigSwitchInitializer
├── enums/              ConfigSwitchName, SwitchStatus
├── controller/         PublicConfigController
├── service/
│   ├── interfaces/     FeatureSwitchService
│   └── impl/           FeatureSwitchServiceImpl
├── repository/         ConfigSwitchRepository
└── entity/             ConfigSwitch
```

Controller/service/repository/entity now contain real switch API/use-case/
persistence classes; technical helpers stay in their own packages. Tests mirror production
packages. Cross-module callers may use explicit common DTO/error/service contracts;
this does not grant access to repositories/entities or internal config/security
wiring. No placeholder controller/service class is created to fill directories.

Research inputs (patterns, not proof of one universal production standard):
[Spring Boot code layout](https://docs.spring.io/spring-boot/reference/using/structuring-your-code.html),
[JHipster sample](https://github.com/jhipster/jhipster-sample-app/tree/main/src/main/java/io/github/jhipster/sample)
(separate config/security/service/web), and
[start.spring.io](https://github.com/spring-io/start.spring.io/tree/main/start-site/src/main/java/io/spring/start/site)
(separate web/support). We retain iShare's module boundaries rather than adopting
JHipster's whole-application layering. Dedicated technical packages improve
navigation at the cost of more package names; forcing all helpers into four
folders is shorter but obscures responsibilities.

## Common step 1 review checkpoint

`common.config.CommonConfiguration` registers separate property groups for
`app.frontend`, `app.cors`, `app.mail` and `app.integrations.cloudinary`, a UTC
`Clock` (overridable by tests) and `BusinessTime`. The latter calculates Vietnam
calendar dates/day boundaries, Monday week starts and month starts, returning
`Instant` values for persistence. There is no database/provider call here.

Cloudinary credentials may all be absent/blank; partial credentials fail startup
with missing property names, never credential values in the diagnostic message.
The credentials record redacts its `toString()`. No SDK client is created yet.
The other groups validate required values; SMTP transport remains under
`spring.mail`, separate from sender metadata. Step 3 installs the bound CORS policy.

Tests cover binding including the application YAML, a replaceable UTC Clock,
partial credentials and redaction, and Vietnam day/week/month/year/leap-year
boundaries. This step was reviewed before proceeding to step 2.

## Common step 2 review checkpoint

`ApiResponse.of(status, message, data)` returns a `ResponseEntity` with matching
numeric HTTP status/code; null data remains an explicit JSON null. Statuses
without a business JSON body (1xx/204/304) are rejected by this factory.
Controllers opt into this contract: no global success-body wrapper is installed
for Swagger/OpenAPI, SSE, files or OAuth pages.

Modules implement `ErrorCode` with an HTTP status and user-safe default message.
`BusinessException` supports a custom user-safe message and immutable details
built with `.with(key, value)`. Enum names stay internal; wire code is numeric.
`ApiExceptionHandler` formats validation errors at `data.errors`, preserves MVC
error statuses/headers, and hides parser diagnostics and unexpected exceptions
from clients. Unexpected stack traces are logged server-side. No rejected field
values are included in validation details.

```json
{"code":400,"message":"Dữ liệu gửi lên không hợp lệ","data":{"errors":[{"field":"name","message":"Tên không được trống"}]}}
```

`ApiResponseWriter` uses the application Jackson mapper and UTF-8, preserves
headers such as CORS, and never appends JSON to a committed response. It is ready
for Security; step 3 installs it in authentication/access-denied handlers and
CORS rejection. Step 2 HTTP tests disable filters to isolate MVC, while step 3
tests keep them enabled. Fixture endpoints exist only in test sources.

This step was reviewed before proceeding to step 3. No database/provider call
was added by step 2.

## Common step 3 review checkpoint

`controller.config.SecurityConfig` permits only GET `/api/v1/config/public`
without authentication. Step 4 now supplies its real controller/data. Other requests require
authentication; `/api/v1/admin/**` requires ADMIN and `/api/v1/mod/**` accepts
MODERATOR or ADMIN. Swagger/OpenAPI stay protected.

`controller.security.JsonAuthenticationEntryPoint` returns a 401 envelope without
HTML redirects or Basic challenges. `JsonAccessDeniedHandler` returns 403 for an
authenticated principal and 401 for an anonymous denial, including CSRF denials.
CSRF remains enabled. Basic/form login, default logout and saved-request redirects
are disabled. HTTP sessions do not restore authentication. No JWT, OAuth login,
user account or session gate implementation is introduced. Test principals use
Spring Security test support only. Opting into Google registration still does
not activate OAuth redirects.

CORS allows only explicit configured HTTP(S) origins without paths or wildcards;
the local default is `http://localhost:5173`. Methods are GET/HEAD/POST/PUT/PATCH/
DELETE/OPTIONS; request headers are Authorization, Content-Type and X-OAuth-Proof; Retry-After
is exposed. Cookie credentials are not enabled. Preflights are handled before
authentication, and disallowed origins/headers receive a 403 JSON envelope.
The custom CORS filter lives only inside the Security chain to avoid duplicate
servlet registration. CORS is browser policy, not authentication or permission.

Until the real authentication flows exist, protected APIs are intentionally
unavailable to normal clients. MockMvc tests verify the policy, not a completed
login/JWT flow. CSRF may use temporary server-side state; STATELESS here means
authentication is not loaded/saved through a session, not that no component can
ever create a temporary session. Review CSRF/flow-correlation policy again when
implementing JWT-only APIs and backend OAuth callbacks, without disabling CSRF
globally as an accidental side effect.

Step 3 was reviewed before proceeding to step 4. It does not issue tokens or
implement OAuth; its authorization policy remains unchanged.

## Common step 4 review checkpoint

The completed path is `PublicConfigController -> FeatureSwitchService ->
ConfigSwitchRepository -> ConfigSwitch`. The only new table is `config_switches`,
with bigint identity `id`, unique/non-null varchar(30) `name`, and non-null
varchar(30) `status`, mapped using enum strings. There is no soft-delete base
entity, migration, extra metadata column or audit entity in this step.

The startup runner calls transactional initialization and then validates the full
inventory. Missing rows are inserted; existing IDs/statuses are never reset.
Initial ON: AI_ENABLED, AI_SEARCH, AI_MODERATION, AI_TOPIC_SUGGESTION,
GROUP_ENABLED, CHAT_ENABLED, GAMIFICATION_ENABLED. Initial OFF: MAINTENANCE_MODE,
REGISTRATION_PAUSED. Invalid/duplicate data fails clearly instead of inventing a
default, and incomplete data after startup is not silently defaulted on reads.

`snapshot()` is the stored nine-flag view. `publicConfig()` returns effective
booleans: turning AI_ENABLED off masks the three AI child flags without changing
their persisted values. `isAiOn()` accepts those three AI feature flags, not
arbitrary switches. `set()` joins the caller's transaction; rollback undoes the
change. `requireOn()` returns a numeric-403 business error when a switch is off.
There is no write/delete/admin HTTP endpoint yet; administration must supply
permission checks before invoking writes in its future use cases.

GET `http://localhost:8080/api/v1/config/public` needs no authentication and
returns only the nine booleans in `{code: 200, message: "Thành công", data: ...}`,
not row IDs, provider settings or secrets. CORS remains restricted to configured
origins. Startup now requires a reachable configured PostgreSQL database, and
Hibernate update will create the approved table on the next normal run.

The integration suite checks actual PostgreSQL schema/identity/nullability/unique
constraint, seed repeatability/partial repair, committed updates, outer rollback,
AI effective-vs-stored state, and public HTTP with real Security and persistence.
It resets only the disposable container data between tests. Provider calls are
not involved. Step 4 was reviewed before proceeding to step 5.

## Common step 5 review checkpoint

Non-transactional switch reads share an immutable snapshot in this backend
instance. A cache hit performs no database query. A cache miss loads and validates
the complete inventory; invalid or incomplete data is never cached. Concurrent
misses may issue duplicate queries; there is no single-flight loader, TTL, Redis
or Caffeine dependency.

`set()` and `initializeDefaults()` retain REQUIRED transactions. They invalidate
the snapshot only after a successful commit; rollback preserves the previously
committed cache. The next non-transactional read reloads the database. Atomic cache
state replacement prevents a slow load from publishing data invalidated during
its query. Commit callbacks only invalidate; they never publish captured writer
values, so callbacks arriving out of order cannot restore an obsolete snapshot.

Every read inside an actual transaction, including a read-only transaction,
bypasses the shared cache and does not populate it. This costs database queries
but preserves the transaction's own writes and isolation snapshot without exposing
them to other callers. Read methods therefore do not open service transactions
implicitly; outside a caller transaction, repository reads use their own read
transaction when loading the cache.

All switch changes must pass through the owning service. Direct SQL or repository
writes do not invalidate this cache automatically. This implementation targets
the approved single backend instance; multiple instances would need a separate
cache-coherence design. There are no new API, schema, dependency or environment
settings in this step.

Tests verify immutable cache reuse, commit/rollback behavior, invalid inventory,
slow-load races and reversed commit callbacks. Real PostgreSQL tests additionally
check SQL counts through the Spring proxy, uncommitted write visibility and an
older REPEATABLE_READ transaction. Step 5 was reviewed before proceeding to step 6.

## Common step 6 review checkpoint

Response DTOs live in `common.dto.response`; pure helpers live in
`common.util.pagination` and `common.util.claim`, following the reviewed package
layout rather than placing technical helpers inside controller/service packages.

- `CursorPage<T>(items, nextCursor)` defensively copies items. `last(items)`
  returns an explicit null `nextCursor`, including for empty results.
- `PageResponse.from(Page<T>)` copies content and Spring Data metadata:
  `items, page, size, totalItems, totalPages`. Page indexes start at zero; unpaged
  empty input is supported. Map entities to response DTOs before conversion.
- `Cursors.encode(Instant, long)` / `decode(String)` round-trip `Position(time,id)`.
  The wire format is unpadded Base64URL of UTF-8 `v1|<Instant.toString()>|<positive id>`.
  Decoding accepts only canonical encodings up to 128 characters and rejects
  unknown versions, invalid timestamps, extra fields, invalid/nonpositive IDs
  and numeric overflow with a safe business 400. Missing cursor means the first
  page at the module boundary; do not pass null or blank to `decode`.
- `ClaimRules.isExpired(lastActionAt, now)` expires at exactly 30 minutes.
  `isHeldByOther(holderId, lastActionAt, me, now)` returns false for no holder,
  the caller's own claim or an expired claim. A future last-action timestamp
  does not expire early. Callers supply `now` from their injected `Clock`.

Example usage (the owning module supplies DTOs and determines continuation):

```java
String cursor = Cursors.encode(lastItem.createdAt(), lastItem.id());
CursorPage<ItemView> response = new CursorPage<>(items, hasMore ? cursor : null);
PageResponse<ItemView> numbered = PageResponse.from(entityPage.map(mapper::toView));
boolean blocked = ClaimRules.isHeldByOther(holderId, lastActionAt, actorId, clock.instant());
```

The module must query with a stable time/ID order, a matching keyset predicate,
and a consistent timestamp precision. It decides whether another page exists
(for example by fetching size + 1), then returns a cursor for the final included
item. Base64URL is not encryption or a signature: every query must still enforce
authorization and filters. Sorts based on scores need their own cursor contract.
Numbered pages retain offset pagination's deep-page cost; this step introduces
no query, default page size or sort policy.

Claim predicates neither acquire nor persist work. The owner must use a
conditional update/locking strategy to resolve competing requests and refresh
`last_holder_action_at` on the actions its policy defines. IDs must be positive;
an existing holder without an action timestamp is invalid data and fails rather
than silently granting another actor access. No repository, scheduler or system
clock call exists in these pure rules.

Review tests: `CursorsTests`, `PaginationResponseTests`, `ClaimRulesTests`, and
`ApiExceptionHandlerTests.malformedCursorReturnsSafeBusiness400Envelope` (test-only
endpoint). No production endpoint, schema, dependency or environment setting
was added. Step 6 was reviewed before proceeding to step 7.

Step 6 verification: 84 unit/HTTP tests and 11 PostgreSQL integration tests passed.
`clean build integrationTest --offline` completed the build/unit suite but initially
failed Docker discovery. The integration retry succeeded with a fresh Gradle
process and the active Docker Desktop endpoint set only for that command:

```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
.\gradlew.bat integrationTest --offline --no-daemon
```

This endpoint is machine-specific, not an application setting or a required
repository default. No test was skipped or replaced by a mock to resolve discovery.

## Common step 7 review checkpoint

`RateLimitRule(limit, window)` lives in `common.ratelimit` and requires a positive
limit and duration. `common.service.interfaces.RateLimiter` is implemented by
the Spring singleton `common.service.impl.InMemoryRateLimiter`, using the injected
`Clock`. No external cache or dependency is required.

```java
// Illustrative only: the calling module owns its real key and limit policy.
RateLimitRule rule = new RateLimitRule(10, Duration.ofMinutes(1));
rateLimiter.check("module:action:user:" + actorId, rule);
// Alternatively, tryAcquire(key, rule) returns false instead of throwing.
```

Each `(key, rule)` pair has an independent budget. Equal rule values share that
budget; changing a rule creates a separate one. Modules must use stable rules
and key namespaces; they must not let a client choose the budget/key arbitrarily.
Calling `check` after a successful `tryAcquire` consumes another slot: choose one
method for a single attempt.

Accepted timestamps form an exact sliding log. At time `now`, only entries newer
than `now - window` count; entries at the boundary expire. Rejected requests are
not appended. Map computations serialize pruning/check/append per bucket, and
cleanup removes buckets through the same mechanism, preventing writers from
using detached state. Unrelated buckets can proceed concurrently (subject to
the concurrent map's internal contention).

`check` throws a business 429 with a positive long `data.retryAfterSeconds`, rounded
up to full seconds until the earliest accepted entry expires. The MVC error
handler copies that value into `Retry-After`; CORS already exposes this header.
The value is a wait estimate, not a reservation: another request can consume the
next slot. No endpoint/filter is automatically limited in this step, and no
business quota is selected by common.

Acquisitions trigger a global expired-bucket sweep at most once per minute,
without a scheduled job. Accessed buckets always prune their own expired entries.
Inactive expired keys can remain until activity resumes; live entries are never
evicted just to free memory. Memory grows with active key/rule pairs and their
accepted requests in the window. The sweeping request pays the scan cost; this
is not a constant-memory limiter or a load-test performance guarantee.

The clock is read inside the atomic decision, with per-bucket backward-time
clamping to avoid reordered timestamps or extra slots after clock regression.
Large wall-clock changes can affect waiting time. All state is local RAM and is
lost on restart; multiple instances would enforce separate budgets.

Review `InMemoryRateLimiterTests` for exact/sliding boundaries, independent keys,
denials, rounded waits, concurrent final-slot acquisition, sweeping and clock
regression. `ApiExceptionHandlerTests.rateLimitedResponseIncludesRetryAfterAndNumeric429`
uses a test-only controller with the actual limiter to verify the HTTP envelope
and header. No production test endpoint, schema or environment setting was added.
Step 7 was reviewed before proceeding to step 8.

Step 7 verification: `clean build integrationTest --offline --no-daemon` passed
with the command-scoped Docker endpoint described above: 96 unit/HTTP tests and
11 PostgreSQL integration tests, zero failures/errors/skips. The production JAR
contains no `.env`, test fixture or test library; `git diff --check` also passed.

## Common step 8 review checkpoint

`MailGateway` and `FileStorage` live in `common.service.interfaces`. Their
implementations are `SmtpMailGateway` in `common.integration.mail` and
`CloudinaryFileStorage` in `common.integration.storage` (aligned with ADR-002 at
step 9). `UploadPolicy` and `StoredFile` live in `common.storage`;
SDK construction belongs to `common.config.CloudinaryConfiguration`.

`MailGateway.send(to, subject, text)` sends a single UTF-8 plain-text MIME message
through Spring's `JavaMailSender`, using `app.mail.from-address/from-name` for
sender metadata and the existing `spring.mail.*` SMTP transport settings. Invalid
recipient/header input returns a business 400; SMTP failures return a safe 503.
There is no startup send, HTML templating, queue or application retry. A transport
failure can be ambiguous about delivery, so caller retry policies must account
for duplicate emails.

`FileStorage.store(MultipartFile, UploadPolicy, folder)` checks declared size,
nonempty content and declared MIME type before invoking Cloudinary. Actual byte
length is checked again before upload. MIME parameters are ignored when comparing
normalized types; policies require explicit types rather than wildcards. These
checks are not file-content verification or antivirus scanning. The adapter
buffers bytes in memory; callers must choose sensible limits within the existing
Spring multipart limits, especially under concurrent load.

```java
mailGateway.send(recipient, subject, plainText);
UploadPolicy policy = new UploadPolicy(2 * 1024 * 1024, Set.of("image/png", "image/jpeg"));
StoredFile stored = fileStorage.store(file, policy, "avatars");
// Save the relevant metadata in the owning module when that schema is implemented.
fileStorage.delete(stored);
```

The target folder is the configured `app.integrations.cloudinary.folder` prefix
plus the caller's relative folder. Folder segments accept letters, digits, `_`
and `-`, separated by `/`; absolute paths, dot segments and backslashes are
rejected. Folders come from module policy, not an unvalidated client path. Client
filenames are stripped to a control-character-free basename for display metadata
only; they do not select Cloudinary public IDs or local filesystem paths.

Uploads request `resource_type=auto`. Returned metadata contains the HTTPS URL,
public ID, actual resource type, provider byte count, declared content type and
sanitized original name. Invalid provider responses fail instead of returning a
fabricated success. Empty files return 400, oversized files 413, unsupported
declared MIME types 415, and provider/read failures 503, without exposing raw
provider diagnostics. `delete(StoredFile)` uses public ID AND exact resource type
(`image`, `video` or `raw`); both `ok` and `not found` are successful idempotent
outcomes, while other results fail with 503.

Cloudinary credentials may all be blank. The real storage adapter still exists,
but upload/delete return 503 and no SDK client is created. Partial credentials
still fail configuration binding with missing property names only. Complete
credentials construct a client from explicitly bound Spring properties, without
using the SDK's environment-based constructor. Construction performs no upload or
delete. Existing `.env.example`/YAML variables are sufficient; no dependency or
environment variable was added in this step.

There are no new HTTP endpoints, DB columns or transaction annotations on the
adapters. Authorization, attachment ownership, templates, verification tokens,
queues, retry and orphan cleanup remain the caller's responsibility. SMTP and
Cloudinary operations cannot be rolled back by a local DB transaction; a failed
upload acknowledgement can also leave a remote file requiring later cleanup.
Never accept client-supplied `StoredFile` as proof of deletion permission.

Review `SmtpMailGatewayTests`, `CloudinaryFileStorageTests` and
`CloudinaryConfigurationTests`. Transport tests use mocked `JavaMailSender` and
Cloudinary/uploader; context tests use fake/blank credentials and never exercise
provider operations. Live SMTP delivery, real Cloudinary credentials and remote
asset policies are not verified. Step 8 was reviewed before proceeding to step 9.

Step 8 verification: `clean build integrationTest --offline --no-daemon` passed
with the command-scoped Docker endpoint described above: 112 unit/HTTP tests and
11 PostgreSQL integration tests, zero failures/errors/skips. The production JAR
artifact check and `git diff --check` passed. SMTP and Cloudinary operations were
mocked throughout verification; no email or file was sent to a live provider.

## Common step 9 review checkpoint

The four layers are logical responsibilities, not a restriction to four physical
directories. Provider implementations were moved from service.impl into
`integration.mail` / `integration.storage`, with mirrored test packages and an
updated Cloudinary configuration import. Service interfaces stay unchanged.
This corrects the placement against ADR-002 without changing transport behavior.

`CommonPackageStructureTests` now verifies:

- The controller package contains request controllers only, and controllers do
  not depend on any repository/entity package, including those of other modules.
- Common repository/entity classes do not depend on controller/service packages.
- Common service classes do not depend on services in higher application modules.
- Configuration properties, exceptions and provider SDKs stay outside service.
- Public controller/service-interface/DTO/storage return contracts expose no
  entity, including nested generics, arrays, wildcard bounds and declared/inherited DTO fields.

`CommonArchitectureRuleRegressionTests` imports deliberately invalid test-only
contracts/dependencies to prove the rules detect nested entity leakage and
upward service dependencies while accepting DTO-only contracts. These fixtures
are not Spring beans, production modules or an implemented user service. The
entity check covers declared static types; it cannot prove what a future raw
`Object`/raw collection or custom serializer will emit at runtime. Completion
checklist item 5 expanded the guard to walk project DTO superclasses, generic
interfaces and generic owners, including multi-level inheritance. Owners must
still review DTO mapping and HTTP tests.

There is intentionally no blanket acyclic-import rule on entities: ADR-003 allows
cross-module JPA associations for FK metadata. This does not authorize callers to
navigate another module's associations instead of using its service. Only the
ConfigSwitch entity exists in common now; audit FKs, cascade choices and future
LAZY/N+1 behavior cannot be verified before their actual entities/use cases exist.

Architecture reconciliation:

| Approved direction | Current evidence / limit |
| --- | --- |
| One Java 25 / Boot 4.2 application, one Gradle build | Existing scaffold retained; no second main or build introduced |
| Direct service calls, owner repositories, no application events/outbox | Config slice uses controller -> service -> repository -> entity; transaction synchronization invalidates cache |
| Hibernate update / PostgreSQL, no extra schema | Container tests verify the real config_switches slice; no H2, migration or audit placeholder |
| Numeric HTTP envelope and restricted CORS | Actual MVC/Security-chain tests; public GET /api/v1/config/public is the only business endpoint opened |
| One-instance cache and rate limiter | Concurrent/transactional tests; no distributed-coherence or load-performance claim |
| Dedicated support/provider packages | Config/security/exception/dto/web/util/storage/ratelimit/integration stay outside request-controller packages |
| External provider transport only | SDK/sender mocked; live delivery, remote upload settings and credentials remain unverified |

The executable PowerShell acceptance command remains `.\gradlew.bat clean build integrationTest`,
with Docker available. The offline
and command-scoped Docker endpoint options above are local verification details.
Inspect `build/reports/tests/test/index.html` and
`build/reports/tests/integrationTest/index.html` for review. `build` alone does not
run the separate PostgreSQL suite.

Integration work intentionally remains pending:

- `user`: JWT issuance/refresh/rotation, Google OAuth, account/session validation
  and a real AccountGate implementation. Protected business APIs remain closed.
- SSE: authenticated stream, session checks, connection lifecycle and post-commit
  delivery after the real principal/session model is available.
- Audit: complete entity associations/FKs and append-only writes in the business
  transaction; no cross-module cascade or placeholder entity/repository.
- `administration`: authorization for changing switches and reading audit logs.
- Business modules: mail templates/tokens/queues, chosen rate-limit keys/quotas,
  upload policy, attachment metadata/ownership, orphan cleanup and atomic claims.

Steps 1-8 have been reviewed by the stakeholder. Step 9 is the final handoff for
review; the nine-step plan is not treated as stakeholder-approved in full until
that review. No commit, push or deployment is part of this checkpoint.

Step 9 verification: `clean build integrationTest --offline --no-daemon` passed
with the command-scoped Docker endpoint described above: 119 unit/HTTP/architecture
tests and 11 PostgreSQL integration tests, zero failures/errors/skips. The JAR
contains the new integration adapters and no obsolete service adapter classes,
`.env`, test fixture or test dependency. `git diff --check` passed.

Independent read-only final review found no Critical/Important issue in the
implemented scope. Its deferred minor about inherited DTO fields/generic
superclasses was subsequently addressed in completion checklist item 5. This
review did not run live provider calls or a load benchmark.

## Common completion checklist - item 1 review checkpoint

`common.web.ApiPaths` defines compile-time constants `V1 = /api/v1`,
`MOD = /api/v1/mod`, and `ADMIN = /api/v1/admin`. PublicConfigController and
SecurityConfig reuse these prefixes without changing mappings, authorization
or HTTP behavior. Endpoint suffixes remain with their owning controller/config;
this is not a central registry of every business route.

The existing MockMvc tests keep literal request URLs as independent contract
checks for public config, protected requests and moderator/admin paths. They
remain local under the existing test ignore rules. No new test simply mirrors
the constant values. Item 1 stops here for review; exception helper methods and
the remaining completion-checklist items have not started.

Verification: `./gradlew.bat build --offline` passed with 119 unit/HTTP/architecture
tests, zero failures/errors/skips; `git diff --check` passed. PostgreSQL integration
tests were not rerun for this prefix-only refactor; persistence was unchanged.

## Common completion checklist - item 2 review checkpoint

`BusinessException.notFound(String what)` creates a 404 with NOT_FOUND;
`BusinessException.notImplemented(String what)` creates a 501 with NOT_IMPLEMENTED.
`what` is an optional, user-facing resource/capability label, appended to the
existing default message after trimming. Null/blank labels use the default.
Only pass labels safe for clients, never parser/SQL/provider diagnostics or
credentials. These helpers do not sanitize or redact arbitrary input.

```java
throw BusinessException.notFound("Bài viết");
// 404, message: Không tìm thấy tài nguyên: Bài viết
throw BusinessException.notImplemented("Xuất báo cáo");
// 501, message: Chức năng chưa được triển khai: Xuất báo cáo
```

Both preserve immutable `.with(...)` details and the existing numeric HTTP
envelope; data remains null without details. A disabled feature still uses
FEATURE_DISABLED, authorization uses ACCESS_DENIED, and an unavailable provider
uses SERVICE_UNAVAILABLE. No placeholder production endpoint was added to use
these helpers. Unit/HTTP regression tests live only in the ignored test tree.
Item 2 stops here for review; MIME constants and the remaining checklist items
have not started.

Verification: `./gradlew.bat build --offline` passed with 123 unit/HTTP/architecture
tests, zero failures/errors/skips. HTTP fixtures verify 404/501 status/body and
explicit null data; unit tests cover blank labels and immutable added details.
`git diff --check` passed. PostgreSQL integration tests were not rerun because
this change does not touch persistence.

## Common completion checklist - item 3 review checkpoint

`UploadPolicy` now supplies immutable MIME groups:

- `IMAGE_TYPES`: JPEG (`image/jpeg`), PNG (`image/png`) and WebP (`image/webp`).
- `DOCUMENT_TYPES`: PDF plus the explicit OpenXML MIME types for DOCX, XLSX and
  PPTX. This does not include legacy DOC/XLS/PPT, archives or arbitrary ZIP files.
- `MB`: decimal megabyte, exactly `1_000_000L` bytes, following the megabyte term
  in the FR glossary. A binary MiB is a different unit; Spring's multipart `MB`
  notation uses binary sizing, so transport caps and policy caps are distinct.

```java
// Illustrative composition; each owning module selects its actual limit/type subset.
UploadPolicy images = new UploadPolicy(5 * UploadPolicy.MB, UploadPolicy.IMAGE_TYPES);
UploadPolicy documents = new UploadPolicy(20 * UploadPolicy.MB, UploadPolicy.DOCUMENT_TYPES);
```

No default policy is applied automatically. Existing callers' explicit byte
limits and type sets retain their behavior. A module can still provide a narrower
set for its own use case. These groups validate declared MIME only; they do not
inspect content or prove that an OpenXML file is safe. The existing Spring
multipart limits continue to apply before the adapter and were not changed.

Local mocked-adapter tests verify accepted image/document formats, rejected GIF,
legacy Office and ZIP types, immutable shared sets, and exactly 1,000,000 bytes
accepted versus 1,000,001 bytes rejected for a one-MB policy. Item 3 stops here
for review; StatPeriod/BusinessTime.from and later checklist items have not started.

Verification: `./gradlew.bat build --offline` passed with 127 unit/HTTP/architecture
tests, zero failures/errors/skips; `git diff --check` passed. Tests remain ignored
by Git and invoke only mocked providers. PostgreSQL integration tests were not
rerun because no persistence behavior was changed.

## Common completion checklist - item 4 review checkpoint

`common.enums.StatPeriod` defines `TODAY`, `LAST_7_DAYS`, `LAST_30_DAYS` and
`ALL_TIME`. The enum belongs to common so statistics/AI consumers need no upward
dependency between business modules. It introduces no persisted field or schema.

`BusinessTime.from(StatPeriod)` returns an inclusive lower-bound Instant using
the injected Clock and Asia/Ho_Chi_Minh. FR-M15's terminology and
FR-M15-01.18/BR-M15-04 explicitly define calendar days including today:

| Period | Lower bound |
| --- | --- |
| TODAY | Today at 00:00 Vietnam time |
| LAST_7_DAYS | Today minus 6 calendar days, at 00:00 Vietnam time |
| LAST_30_DAYS | Today minus 29 calendar days, at 00:00 Vietnam time |
| ALL_TIME | null: no lower-bound filter |

For example, at 2026-12-04 12:34 Vietnam time, LAST_7_DAYS begins at
2026-11-28 00:00 Vietnam time (`2026-11-27T17:00:00Z`). This is not a rolling
168-hour window. The range ends at the viewing time according to FR; this helper
only computes its start, so the owning query must handle the upper bound and the
appropriate event timestamp for each metric. No repository query was added.

```java
Instant from = businessTime.from(period);
if (from != null) {
    // Add the owner's timestamp >= from predicate.
}
// ALL_TIME: omit that predicate entirely.
```

The nullable return is explicit with JSpecify. Do not substitute Unix epoch or
Instant.MIN for ALL_TIME, pass null to a timestamp comparison, or assume a null
period means ALL_TIME. A null period is a caller programming error; HTTP parsing
and the default UI selection belong to their eventual endpoint/module.

Local Clock.fixed tests cover midday, both sides of Vietnamese midnight/year
rollover, leap February, an injected clock with a non-Vietnamese zone, ALL_TIME
and null input. Item 4 stops here for review; the inherited-DTO ArchUnit guard
and later checklist items have not started.

Item 4 verification: `./gradlew.bat build --offline` passed with 134
unit/HTTP/architecture tests, zero failures/errors/skips; `git diff --check`
passed. Tests remain local/ignored. PostgreSQL integration tests were not rerun:
this item adds only a shared enum and calendar utility, with no persistence change.

## Common completion checklist - item 5 review checkpoint

The local `CommonArchitectureRules` return-contract guard now traverses generic
superclasses and interfaces of project DTOs, plus the owner type of parameterized
inner DTOs. Actual type arguments are inspected along that hierarchy, so a leaf
DTO inheriting `Base<List<? extends ConfigSwitch[]>>` cannot hide the entity in
an inherited field. Static/synthetic fields remain excluded, and a visited-type
set terminates self-referential generic graphs.

Six new regression cases cover inherited entity fields, multiple superclass
levels, generic interfaces, generic inner owners, safe inherited DTOs and a safe
recursive hierarchy. Before the fix, the four new leaking-contract cases failed
to be detected; after the fix all architecture cases pass. No global entity-import
cycle prohibition was introduced, preserving ADR-003's JPA-association exception.

This is still a conservative static check, not a serializer simulation: entity
type arguments are prohibited even when a wrapper would not serialize them.
Raw Object/collections and custom serialization still require owner review and
HTTP tests. The change affects only local tests/fixtures and this README; no
production class, endpoint, schema or dependency was changed. Under the approved
gitignore policy, the rule and regression changes remain local and are not
included in repository updates. Item 5 stops for review; document reconciliation
and clarification of i18n scope remain the next checklist items.

Verification: `./gradlew.bat build --offline` passed with 140 unit/HTTP/architecture
tests, zero failures/errors/skips. The focused suite passed 18 architecture tests;
the new regression cases reproduced four missed violations before the fix.
`git diff --check` passed. PostgreSQL integration tests were not rerun because
only the test guard/fixtures and documentation changed.

## Common completion checklist - item 6 review checkpoint

Documentation only: ARCH-001 v0.7, ADR-002, ADR-003 and this README distinguish implemented common from pending JWT/SSE/audit. Reconciled details:

- Actual packages, ApiPaths, exception helpers and StatPeriod.
- FileStorage.delete(StoredFile), resourceType, file error statuses and optional provider credentials.
- Switch-cache transaction behavior and rate-limiter key/rule budgets/cleanup limits.
- Decimal upload MB, calendar periods and nullable ALL_TIME lower bound.
- Claim expiry at exactly 30 minutes (`<= now - 30 minutes`), with atomic acquisition owned by modules.
- Local-only test evidence; fresh clones do not contain ignored suites/fixtures.

OPEN-AUDIT-READ records the old administration interface/common implementation conflict without selecting a new design; resolve it before audit implementation. No production code, schema, environment setting, test or accepted Q&A changes in this item. i18n remains for item 7.

Review ARCH/ADR diffs against source signatures. Item 6 stops for review. This documentation-only item does not rerun build/DB/provider tests; prior results keep their original checkpoint scope.

Verification: UTF-8 decoding, Markdown fence balance, all five newly introduced
local links, reconciled common signatures and unchanged Q-01–Q-19 table passed.
`git diff --check` passed. These are documentation checks, not a new runtime test run.

## Common completion checklist - item 7 review checkpoint

The stakeholder selected keeping backend messages in Vietnamese as currently implemented. No MessageSource, resource bundle, locale negotiation or extra language is introduced in MS1. Existing CommonErrorCode messages, exception helpers and HTTP/Security envelopes retain their behavior. New module-owned validation/business messages must remain user-safe Vietnamese.

DEC-128 still requires frontend UI text/enum labels to use i18n keys with the single locale vi. Backend response remains `{code, message, data}` with numeric HTTP code; it gains no businessCode or translation key. Frontend logic must not compare message strings to identify errors. User-generated content is not translated, and email templates remain with their owning module.

ADR-003 Q-20 records the selected option. ARCH-001 v0.8 and ADR-002 reflect the same scope. Earlier checkpoint notes saying i18n was pending describe the state at those checkpoints and are superseded here. This is documentation only: no production code/configuration, dependency or test changed, so no build/DB/provider rerun is claimed.

Completion items 1-6 were reviewed by the stakeholder. Item 7 is ready for review; JWT/account gates, authenticated SSE, audit and OPEN-AUDIT-READ remain separate pending work. No commit/push is performed.

## Common SSE core - current implementation

Steps 1-4 have been implemented and reviewed. Step 5 provides source review,
packaging checks and integration handoff. The stakeholder explicitly deferred
creating/running tests; this is not full runtime acceptance of the SSE core.
There is no production stream controller, authentication/session implementation
or frontend integration in this change.

### Configuration

SseConfiguration wires validated SseProperties, the registry, encoder, delivery
workers, HTTP lifecycle bridge, maintenance lifecycle and Micrometer meters.
All ten values are startup settings under app.sse; change the process environment
or private .env properties file and restart. There is no hot reload or DB-backed
SSE configuration switch. Keep credentials in the ignored private .env;
.env.example documents names/defaults without providing provider secrets.

| Environment variable | Property suffix | Default | Meaning |
| --- | --- | --- | --- |
| SSE_MAX_CONNECTIONS | max-connections | 500 | Registered streams on one instance, including preparing/closing transports |
| SSE_MAX_CONNECTIONS_PER_USER | max-connections-per-user | 5 | Streams per trusted user ID across tabs/devices |
| SSE_CONNECTION_TIMEOUT | connection-timeout | 30m | HTTP async lifetime; also tracked for active-connection expiry |
| SSE_INITIALIZATION_TIMEOUT | initialization-timeout | 10s | Deadline for a new connection to become ready |
| SSE_HEARTBEAT_INTERVAL | heartbeat-interval | 25s | Idle time since the last successful write before a comment heartbeat |
| SSE_MAX_PENDING_EVENTS_PER_CONNECTION | max-pending-events-per-connection | 64 | Retained frames, including comments and the in-flight frame |
| SSE_MAX_PENDING_BYTES_PER_CONNECTION | max-pending-bytes-per-connection | 262144 | Complete retained UTF-8 frames, including in-flight: 256 KiB |
| SSE_MAX_EVENT_BYTES | max-event-bytes | 16384 | Maximum complete UTF-8 frame: 16 KiB |
| SSE_SEND_CONCURRENCY | send-concurrency | 16 | Worker cap; actual pool size is min(send-concurrency, max-connections) |
| SSE_SHUTDOWN_GRACE | shutdown-grace | 10s | Shared wait budget for transport completion and resource termination |

Counts must be positive. A complete frame must allow at least the three-byte
comment heartbeat and fit the pending-byte budget. Durations must be positive
whole milliseconds within the supported millisecond range; heartbeat and
initialization must be shorter than the connection timeout. Total configured
logical pending bytes must fit a long. Both admission caps apply.

A count of 64 does not guarantee room for 64 maximum-size frames. The default
logical pending-frame budget across 500 registered streams is 125 MiB. This
excludes Java objects, caller DTOs, concurrent encoders/copies, registry/indexes,
servlet/network buffers and other application memory; it is not a heap limit.

### Components and delivery contract

| Component | Responsibility |
| --- | --- |
| common.dto.sse.SseMessage | Safe case-sensitive ASCII event name and nullable caller-owned DTO payload |
| common.service.interfaces.SseService | Cross-module open/send/sendToAll/broadcast/isOnline contract |
| common.service.impl.SseServiceImpl | Snapshot serialization and recipient fan-out |
| common.web.sse.SseConnectionRegistry | Connection identity, atomic admission, lifecycle and cleanup |
| common.web.sse.SseHttpLifecycleBridge | Correlate the emitter with its server-side HTTP request and MVC callbacks |
| common.web.sse.SseFrameEncoder / EncodedSseFrame | Bounded whole-frame UTF-8 encoding and immutable encoded data |
| common.web.sse.SseOutgoingQueue / SseDeliveryDispatcher | Per-connection ordering, budgets and bounded worker scheduling |
| common.web.sse.SseLifecycle | Maintenance timer, idle heartbeat and coordinated shutdown |
| common.web.sse.SseMetrics | Aggregate failure/overflow counters; no payload/user metric tags |

The service contract is:

```java
SseEmitter open(long userId);
void send(long userId, SseMessage<?> message);
void sendToAll(Iterable<Long> userIds, SseMessage<?> message);
void broadcast(SseMessage<?> message);
boolean isOnline(long userId);
```

Owners pass positive IDs from trusted server-side context, authorize recipients,
supply DTOs rather than entities and call only after the required business
transaction commits. This service does not commit that transaction, register an
after-commit hook, retry, or guarantee delivery. Invalid arguments/serialization
remain caller errors; excessive frame size raises business 413 before fan-out.
Do not mutate DTOs during serialization. Mutation after the call returns cannot
change the already encoded frame.

Only data is serialized as JSON; the whole SseMessage is not nested inside data.
Names start with an ASCII letter and then contain letters, digits, dot,
underscore or hyphen. Null data is JSON literal null. Unicode payloads are UTF-8.
Multiline JSON is represented by repeated SSE data lines. Example:

```text
event:notification.created
data:{"id":123,"message":"Bạn có thông báo mới"}

```

Frames have no ApiResponse wrapper, event ID or durable replay cursor. A successful
enqueue/write is not frontend processing acknowledgement. Offline recipients
are a no-op; sendToAll validates finite recipient IDs and deduplicates them
without retaining an unbounded set of offline IDs. Each connection preserves
enqueue order; concurrent producers have no global order across all recipients.

### Readiness, queue limits and closure

| State | Behavior |
| --- | --- |
| PREPARING | Reserves capacity; retains bounded frames without writing to Spring's early-send buffer |
| ACTIVE | Reached after the request-correlated MVC initialization hook; permits worker writes |
| CLOSING | Rejects new work; clears queued frames while charging any in-flight frame |
| CLOSED | Idempotent terminal cleanup; late callbacks cannot reactivate or remove another connection |

Activation queues an initial three-byte comment through the bounded pipeline
when no business frames are pending, so an otherwise idle stream need not wait
25 seconds to flush its headers. Existing business frames flush headers themselves.
All public direct emitter write overloads are guarded; workers write already
framed bytes only after readiness.

Per-user admission refusal is 429 with Retry-After: 1; global exhaustion,
shutdown or closure before HTTP binding uses 503. These are pre-stream HTTP
errors, not SSE business events. Existing JSON exception handling writes the
numeric status/message/data envelope before commit and avoids appending JSON
after response commit.

On queue overflow only that connection is marked closing and its queued frames
are discarded. Completion runs on a delivery worker. Bound transports retain
their slot until the HTTP/emitter terminal callback. Other tabs are distinct
connections. No oldest-event drop policy is used to keep an overloaded stream
apparently healthy. IOException follows Spring/container error completion;
the worker does not call completeWithError again after that I/O failure.

The dispatcher uses a bounded ready queue and one scheduled token per connection.
It handles one frame per turn before rejoining the queue tail. A busy connection
therefore does not monopolize an available worker. If every permitted worker is
blocked in network I/O, other writes and heartbeats can still be delayed.
No latency/progress guarantee, measured capacity or guaranteed blocked-write
abort deadline has been established.

### Heartbeat, maintenance and shutdown

Heartbeat is the SSE comment ":\n\n"; it dispatches no business event. It shares
frame/count/byte budgets, is only queued for an idle ACTIVE connection and does
not accumulate behind pending business work or a blocked write. Successful
business writes also reset the idle interval.

One lifecycle-managed timer polls at min(1000ms, initialization-timeout,
heartbeat-interval). This is derived from existing settings; execution may lag
under load. It only enqueues work and checks deadlines, never writes to a socket.
HTTP/emitter callbacks release completed connections; expiry requests closure.
There is no fake account/session check or unrelated scheduled business job.

Shutdown runs before Boot's HTTP graceful-shutdown phase. It stops admission and
maintenance, requests closure, and shares one monotonic grace wait budget across
transport and executor completion. Stop/destroy are idempotent. After grace,
workers receive best-effort interruption and the registry is logically detached
with admission still closed. That disposal does not prove pending socket writes
were physically aborted; unresolved completion is reported without payloads or
credentials. The grace setting bounds this component's waits, not all backend
shutdown phases.

Aggregate Micrometer meters, subject to existing Actuator exposure and Security:

| Meter | Meaning |
| --- | --- |
| ishare.sse.connections | Registered connections; fixed state tags preparing/active/closing |
| ishare.sse.workers.active | Approximate number of active delivery workers |
| ishare.sse.dispatch.queued | Queued connection tokens, not pending event count |
| ishare.sse.send.failures | Frame-write failures, including heartbeat failures |
| ishare.sse.queue.overflows | Business enqueue attempts refused by a full per-connection queue |

Meter registration does not open a public metrics endpoint or change Security.
Counts reset with the process; connection/user/event names are not metric tags.

### Integration handoff

- User/authentication: implement the real protected GET /api/v1/stream controller.
  Validate JWT, account/session state and authorization; correlate connections
  with sessions and handle token expiry, logout, revocation and account blocking.
  A positive user ID or isOnline is not proof of authentication. After opening
  an emitter, the controller must call SseHttpLifecycleBridge.bind(request, emitter)
  before returning that exact emitter to MVC. No production controller is supplied.
- Frontend: tokens remain in localStorage as previously selected. Native EventSource
  cannot attach an Authorization header; use authenticated fetch streaming or an
  appropriate SSE client, with incremental UTF-8 decoding and a standards-compliant
  SSE parser. Handle comments, multiline data, JSON pre-stream errors, cancellation
  and bounded reconnect backoff/jitter; respect Retry-After where supplied.
  This handoff does not implement that client or place tokens in query strings.
- Chat/notification/banner owners: define payload DTOs/event names, authorized
  recipients and queryable authoritative data. Send after commit and handle
  event ordering/versioning and post-commit SSE errors without pretending the
  persisted transaction was rolled back.
- Recovery: no durable SSE table/log, Last-Event-ID replay or exactly-once promise
  exists. Establish the stream and stage incoming updates in a bounded buffer
  while reading authoritative APIs, then reconcile IDs/versions; alternatively
  add API catch-up after reconnect readiness. A blind API-read-then-connect flow
  has a gap. Ephemeral data not retained by owner APIs is not recoverable by SSE.

### Step 5 evidence and deferred acceptance

Current non-test commands: ./gradlew.bat bootJar --offline and git diff --check.
The new JAR compiles/packages current production code. Archive inspection found
no private .env, local test/fixture/probe classes or test-scope libraries.
Production common source contains only the existing public-config controller;
no /stream/probe endpoint, test principal, application event bus, @Async or
provider/DB call was introduced for the handoff.

The prior Step 1 run (195 unit/HTTP/architecture tests) characterized Spring
readiness/error handling before Steps 2-4. It is historical evidence, not a new
regression result for the implemented registry/queue/lifecycle.

At the stakeholder's explicit code-only/no-test instruction, no new tests are
created or run for Step 5. Full build/test/integrationTest, real HTTP framing and
disconnect/slow-reader checks, concurrency/queue-budget/shutdown regressions,
PostgreSQL regression and load measurements remain UNVERIFIED. Test directories
remain local/ignored. When explicitly requested, use isolated fixtures and DB
containers; do not substitute a mock for a required transport/DB check.

Status: source review, packaging and handoff are ready for stakeholder review.
Full runtime acceptance remains pending the explicitly deferred checks.

## Audit core - staged scalar mapping (QU-13)

**Historical checkpoint:** the scalar-only description below records the earlier
implementation. It is superseded by the current step-5 contract at the top of this
README. All 18 references and ID contracts are now implemented in source; runtime
acceptance and caller authorization/business integration remain pending.

Example internal invocation, after the caller has authorized the operation:

~~~java
var entry = AdminEntry.builder()
    .actionType(AdminActionType.CHANGE_SWITCH)
    .actorId(actorId)
    .configSwitchId(configSwitchId)
    .reason(reason)
    .build();
auditCommandService.admin(entry);
~~~

Use the matching query builder's actorId/configSwitchId/etc. only from trusted
scope. Null means no ID filter, not authorization to read all rows. Reference
creation does not check existence; database FK enforcement is expected at flush
once the real schema is installed and verified.


Audit contracts/enums/DTOs are implemented. AdminLog and ModerationLog now map
only their non-FK fields: identity id, string action_type, text reason, Instant
created_at and is_by_system/is_by_ai. Admin reason is nullable; moderation reason
is required. Protected JPA constructors, validated scalar creation constructors,
getters, Hibernate @Immutable and non-updatable columns expose no edit API. These guards do not
prevent direct database changes or inherited internal repository CRUD.

AdminLogRepository and ModerationLogRepository are internal owner repositories.
AuditCommandServiceImpl now appends scalar snapshots through the two owner
repositories. AuditQueryServiceImpl now reads scalar pages and details; no HTTP
audit endpoint is opened.
AdminEntry/ModerationEntry now accept only actionType, reason and bySystem/byAi;
the original FK-bearing input shape is deferred under QU-13, rather than
accepting IDs that cannot be stored. This is not complete attributable audit
history: rows have no actor/target, and future columns cannot reconstruct them.

Query/View DTOs likewise contain only supported scalars. Query predicates AND
optional action, system/AI flag (including false) and UTC time range [from,to).
Named builders default to page=0/size=20; size is bounded at 100, time bounds and
offset range are validated, and ordering is fixed createdAt DESC then id DESC.
Owner-table JPA Specifications and strict MapStruct read mappings return the
existing PageResponse DTO; positive-ID detail reads return Optional.empty when
absent. No unpaged query, owner join or display enrichment is introduced.

Current scalar data cannot enforce moderator-own or appeal-specific visibility.
The calling module must authorize access and must not open those identity-scoped
routes before the reference mappings/data are available. Identity filters are
deferred, not accepted and ignored. No additional indexes are assumed necessary
without SQL/query-plan review; bounded pages alone do not prove performance.

MapStruct maps every accepted scalar through entity creation constructors;
unmapped source/target properties are compilation errors. The service supplies
createdAt from injected Clock and propagates mapping/persistence errors without
retry or catch-and-ignore. No service-level transaction annotation/event hook
is added: Spring Data repository save uses normal transaction semantics and
does not commit an outer caller transaction. Business callers own orchestration.

All FK mappings are deliberately deferred, including config_switch_id. When
implementing any owner entity, follow the mandatory
[QU-13 convention and FK checklist](../../.agents/.claude/system_analysis/output/data-model/conventions.md#qu-13---checklist-fk-audit-khi-triển-khai-entity-khác)
and add its pending audit associations, command DTO inputs/validation and complete
constructor/reference/mapper/query handling in the same work. Keep the full logical
DB design; do not add entity stubs or replace approved associations with Long IDs.
New nullable columns will not reconstruct historical IDs automatically.

Compilation/source review does not establish a complete schema or working audit
persistence/query behavior. No tests or database/schema startup are performed
for this staged implementation. Transaction and failure handling remain owned
by calling business modules.

### Audit Step 5 handoff and evidence

The stakeholder reviewed Steps 1-4. Command/Query contracts and implementations
both reside in common, resolving OPEN-AUDIT-READ's dependency-direction question.
The older AuditService/both/same-business-transaction examples are superseded by
this scoped contract and ARCH-001 v0.10; the caller still decides whether/how
its operation combines required writes and one or both audit types.

The current read contract can be reviewed through a scalar filter such as:

```java
var filter = AdminLogQuery.builder()
    .actionType(AdminActionType.CHANGE_SWITCH)
    .bySystem(false)
    .page(0)
    .size(20)
    .build();
// Internal call after caller authorization; this does not open an HTTP route.
PageResponse<AdminLogView> result = auditQueryService.findAdminLogs(filter);
```

Ownership for remaining integration:

- Entity owners: complete all QU-13 associations, reference-aware DTOs/mappings/
  filters and confirm the real PostgreSQL FKs; address retention without losing
  append-only history. No guessed backfill of old scalar rows.
- Administration/calling modules: authorization and allowed row visibility,
  invocation timing, transaction/retry/failure policy, and real HTTP/UI flows.
  The current data cannot identify the actor/target or enforce Mod-own scope.
- Verification: only when explicitly requested, check isolated DB insertion,
  Hibernate schema/FK behavior, actual enum/Instant persistence, AND/time/false
  predicates, empty/last/detail results, transaction behavior and query plans.
  No existing user DB/provider is used and no tests are generated by this handoff.

Current evidence: `./gradlew.bat bootJar --offline` succeeded without test tasks;
the new JAR contains both service implementations and no private .env,
test/fixture/probe classes or test-scope libraries. Existing ignore rules keep
private env and both test source trees local. Independent read-only source review
found no actionable defect within the scalar scope; that review did not run code.
`git diff --check` is the format check, not runtime proof.

Status: scalar source/packaging/handoff ready for overall review. All 18 deferred
FKs, attributable audit/permission integration and runtime verification remain
pending. No full build/test/integrationTest, backend start, DB/schema change,
provider call, load measurement, commit or push is performed in Step 5.

## OpenAPI and Swagger configuration

OpenApiConfiguration binds validated OpenApiProperties under app.openapi and
provides public title/version/description plus the common API conventions.
Metadata is documentation, never credentials or private environment contents.

| Environment setting | Default | Purpose |
| --- | --- | --- |
| OPENAPI_ENABLED | true | Enable the API document; false also disables the custom metadata bean |
| SWAGGER_UI_ENABLED | true | Enable Swagger UI independently of API document generation |
| OPENAPI_TITLE | iShare API | Public document title |
| OPENAPI_VERSION | v1 | API contract label, independent of the Gradle artifact version |
| OPENAPI_DESCRIPTION | iShare backend REST API. JSON responses use code, message, data. | Public description before the common contract notes |

All values are startup configuration; restart to apply changes. YAML supplies
defaults and .env.example documents the keys. Only missing metadata keys were
appended to the existing ignored private .env; no existing values were replaced
or printed. Keep both enable flags false to disable both document and UI, or
leave documents enabled with UI disabled for non-UI consumers.

Paths on the backend origin (port follows SERVER_PORT):

- /swagger-ui/index.html - Swagger UI.
- /v3/api-docs - generated JSON document; YAML remains at /v3/api-docs.yaml.

Existing Security still protects these paths. No permitAll, test principal,
login provider, global bearer requirement or JWT/OAuth scheme was added.
Since production authentication is not implemented yet, enabling springdoc
alone does not make the protected UI/document usable anonymously. The public
GET /api/v1/config/public still requires no token; its documentation does not
change that policy. No backend/database or browser was started for this change.

Generation scans vn.ishare and only actual /api/v1/** controller routes. There
are no placeholder module groups, fabricated endpoints or hard-coded server
URLs. OpenAPI 3.0 mode is explicit, preserving nullable semantics for data and
nextCursor. Swagger UI sorts tags/operations, shows request duration, disables
the external default example and does not persist authorization in browser
storage. That UI option does not change the frontend token-storage contract.

ApiResponse, PageResponse and CursorPage carry documentation annotations only;
their constructors and JSON serialization are unchanged. Generic payload/item
types remain inferred from the endpoint return type. Shared page metadata does
not impose audit's size=100 limit on other APIs; owner controllers document
their own request bounds. Unreferenced generic DTOs need not appear in the
generated document until a real endpoint returns them.

OpenApiResponseComponents provides ApiErrorResponse, ValidationErrorDetail and
ValidationErrorResponse schemas, plus response components named after internal
CommonErrorCode constants. On the wire, code stays numeric HTTP, never the enum
name. Error examples include null data, validation data.errors[field,message]
and 429 retryAfterSeconds/optional Retry-After. These are reusable templates,
not a declaration that every endpoint returns every status.

Future controllers select a response only when it applies, for example:

```java
@io.swagger.v3.oas.annotations.responses.ApiResponse(
    responseCode = "400", ref = "#/components/responses/BAD_REQUEST")
```

PublicConfigController has operation metadata, an initial nine-switch example,
the inferred 200 generic schema, and 403/500 references. Advice-derived blanket
responses are disabled. File, SSE, OAuth callbacks, Swagger resources and API
documents gain no runtime ApiResponse wrapper. Business controllers remain
responsible for their operation summaries, request constraints and responses.

Verification: ./gradlew.bat compileJava --offline and bootJar --offline passed;
source/configuration and the resulting archive were inspected. No tests were
created/run, live HTTP specification fetched, Swagger UI opened, authentication
flow exercised or database/provider started. Compilation and packaging are not
evidence of an end-to-end Swagger rendering/generation result.

## Connection and provider timeouts

Configure these startup values through `.env`; `.env.example` lists the public
template. Restart the backend after changing them.

| Variable | Default | Meaning |
|---|---:|---|
| `SMTP_CONNECTION_TIMEOUT_MS` | 5000 | SMTP socket connection timeout, milliseconds |
| `SMTP_READ_TIMEOUT_MS` | 5000 | SMTP socket read timeout, milliseconds |
| `SMTP_WRITE_TIMEOUT_MS` | 5000 | SMTP socket write timeout, milliseconds |
| `CLOUDINARY_TIMEOUT_SECONDS` | 30 | Shared HTTP connect, pool-lease and response timeout, seconds |
| `DB_POOL_CONNECTION_TIMEOUT_MS` | 30000 | Wait to obtain a connection from Hikari, milliseconds |
| `DB_POOL_VALIDATION_TIMEOUT_MS` | 5000 | Check whether a pooled connection is alive, milliseconds |

SMTP values must be positive integers within the Java int range, not duration
strings such as `5s`. `app.mail.timeouts.*` binds and validates these values;
the native JavaMail properties reference them. `SmtpTimeoutValidator` also checks
the actual JavaMailSenderImpl properties before initialization, including direct
native property overrides. It performs no network I/O. SMTP startup connection
testing remains disabled; existing authentication/TLS settings are preserved.

Cloudinary requires a positive integer number of seconds. With the installed
cloudinary-http5 SDK, the configured client timeout applies the same value to
the three HTTP phases used by the existing upload/delete adapter. It is not a
hard deadline for an entire upload, or a separate socket-write budget. Empty
credentials still allow startup and make storage operations unavailable; partial
credentials remain invalid. No retry or fallback upload was added.

Both Hikari values must be at least 250 ms, and validation must be shorter than
the connection checkout wait. The validated properties bind the same native
`spring.datasource.hikari` keys used by Boot. These settings do not limit SQL
execution, transaction duration, or JDBC physical connection establishment.
Existing pool sizes are unchanged. No blanket API deadline is introduced,
preserving the separately configured SSE lifecycle.

Only missing keys are appended to the ignored private `.env`; existing values
are preserved. Compilation and packaging are checked without starting the
application, connecting to providers/database, or creating/running tests.
Actual timeout behavior against unavailable services has not been exercised.

## Related files

- [Build](build.gradle)
- [YAML](src/main/resources/application.yml)
- [Environment template](.env.example)
- [Main](src/main/java/vn/ishare/IShareApplication.java)
- [Repository instructions](../../.agent-instructions/README.md)

## Module/entity final source handoff — step 6

The package and persistence scope is complete in source and packaged for review:
143 package-info files, 62 new entities and 43 new enums, plus common's three
entities/five enums. All 65 tables, 405 columns, 65 PK and 137 FK were reconciled
against the final DB tables; nine removed tables remain absent.

119 FK associations are bidirectional; the 18 audit references are one-way.
Independent IDs use IDENTITY; three trending MapsId entities do not inherit from
their targets. Constructor/helper guards, unmodifiable List views and explicit ID
comparison preserve the selected Java identity-equality policy. Lazy collections
can still load during synchronization; SQL behavior is not guaranteed by this
source inspection.

The module directories contain only documented package scaffolds, entities and
enums. No business controllers/services/repositories, module configuration,
scheduling or dependencies were introduced. Common audit gained a typed technical
reference mapper, not new transaction or access-control policies.

ARCH-001 v0.11, ADR-002/003, QU-13 and CD-CODE-MODULES v0.3 record the decisions.
CD sections 1–9/older diagrams retain the analysis snapshot; section 10 is the
current persistence override, with a table-generated, locally rendered trending
diagram. Do not read old inheritance arrows as JOINED runtime mappings.

Verification: compileJava bootJar --offline succeeded; archive inspection found all
65 entity and 48 enum classes and no private .env, fixture paths or test libraries.
Independent source review found no critical/important defect in the reviewed
scope. No tests, Hibernate metadata startup, DB schema/SQL checks, provider calls
or load/concurrency measurements were performed. Runtime acceptance remains open.

See the [final handoff](../../.agents/.claude/system_analysis/output/architecture/2026-12-06-module-entities-handoff.md).
Work stops for overall stakeholder review; there is no automatic business-module
implementation, commit or push.


## Local PostgreSQL acceptance update — 2026-12-06

The local PostgreSQL 18.1 installation now has pgvector 0.8.7 enabled in ishare.
The server extension was compiled from the official v0.8.7 source using Microsoft
C++ Build Tools, with an installed-artifact hash check and a real vector smoke test.
Hibernate does not install this extension; other environments still need it.

After permission to run tests, 206 unit/HTTP tests passed. The local-only command
below passed 10 integration tests (2 metadata and 8 real persistence checks):

~~~powershell
.\gradlew.bat integrationTest --tests 'vn.ishare.persistence.LocalPostgres*Tests' --offline
~~~

The ignored local suite reads credentials from .env without printing them, creates
a fresh ishare_verify_<uuid> schema, uses Hibernate update with halt-on-error,
rolls back test writes and removes only its owned schema. Public has no application
tables created by these tests; the vector extension remains enabled. Do not point
the existing Testcontainers reset/delete suite at public local data.

Real checks covered 65 tables/405 columns/65 PK/137 FK, representative reparent and
OneToOne guards, MapsId, vector/enum/Instant round-trips, audit references/filters,
FK rejection and rollback. Identifier mapping issued no SQL in the measured case.
This does not establish whole-application E2E, all fetch plans or load/concurrency
acceptance. Earlier source-only notes above are historical; see the handoff for
the current evidence.


## Email onboarding (T06)

Implemented endpoints: POST `/api/v1/auth/register` (201 RegistrationView), POST `/api/v1/auth/register/resend` (200 VerificationView, JWT/body-free), POST `/api/v1/auth/verify-email` (200 AuthView), GET `/api/v1/me` (SessionSnapshot), GET `/api/v1/me/verification` (restricted actor status), PUT `/api/v1/me/setup` (JSON text-only SessionSnapshot). Numeric envelopes and Cache-Control:no-store apply. Only the exact register/verify public POSTs ignore optional stale Bearer; resend/status/setup retain their operation-specific session gate.

Registration issues a restricted NONE sid; successful proof verification always issues a new sid and advances NONE to EMAIL_VERIFIED without downgrading setup-complete users. Text setup preserves sessions. Email is stripped and Locale.ROOT-lowercased; passwords retain the T02 full-Unicode encoder policy. The SHA256 proof digest alone is persisted; latest user/purpose/sentAt/id, unused state and strict now<sentAt+1h are checked under User lock. Resend requires60 seconds. Link timestamps are canonicalized to PostgreSQL microsecond precision before both persistence and response mapping; expiry eligibility uses fresh Clock.

Writes commit before the one SMTP attempt. Provider failure/unknown acknowledgement returns delivery UNCONFIRMED with the committed command/auth state; no automatic retry, rollback claim, NotificationEmail queue or external I/O under the write transaction. SENT means transport acknowledgement, not guaranteed inbox delivery. Configure app.frontend.base-url for the intended frontend; mail uses that origin's `/verify-email` fragment link. No real provider is used by local tests.

**Before startup against existing data:** inventory email normalization using the same Java strip/Locale.ROOT policy, resolve duplicate/noncanonical emails and case-insensitive username collisions explicitly, and verify schema privileges/index plans. UserIdentityConstraints performs a scalar duplicate/noncanonical preflight, provisions owner-specific unique lower(email)/lower(username) indexes without Flyway, then verifies their actual valid/unique/nonpartial expression definitions. Wrong existing index names/definitions or unresolved data stop startup. It never silently renames, deletes or merges accounts. MagicLink gains digest uniqueness and a latest-proof lookup index. No actual application DB was migrated by this coding task.

The SQL canonical-email preflight is a minimum check; it does not replace a Unicode-aware legacy inventory. No automatic legacy normalization or diagnostic dump of identities is provided. Production rollout must coordinate schema writes and readiness. Full profile editing/avatar work remains T14/T15; ProfileService is the shared owner to extend, not duplicate. Approved policy content G16 is still required.

Detailed decisions, local ignored-test evidence and limitations are in [T06 handoff](../../.agents/.gpt/coding/output/plans/2026-12-07-user/T06-HANDOFF.md). Prior module/entity checkpoint text above is historical; it is not a claim that the later User runtime checks are unexecuted.

### T07 email login

`POST /api/v1/auth/login` returns a new-sid AuthView (200/no-store). Email uses T06 canonicalization; password is unchanged. Matching runs outside a write transaction, followed by locked credential/state recheck and the existing DB-backed access resolver. Wrong/unknown/deleted credentials return401, Google-only includes `authenticationMethod: GOOGLE`, verified deactivated credentials403 with `accountStatus: DEACTIVATED`, maintenance503 with `maintenance: true`. No failure issues a session. `GET /me` remains the T06 SessionSnapshot endpoint.

Administration now owns the read-only `GET /me/ban` current-self projection, including reason, exact expiry/appeal deadline and pending/rejected state. No User repository reads Administration tables. Appeal submission/entry and ban-deadline synchronization by future Administration writers remain integration gates; no broad appeal API allowance. Confirmed remote logout remains T08. See the T07 handoff for test evidence and scope.

### T08 current-device logout and streams

`POST /api/v1/auth/logout`: exactly one valid Bearer with no body or JSON `{refreshToken}` with no Authorization. No selectors/cookies/implicit refresh. Current DB role controls maintenance; proof expiry/current hash is rechecked after User→Session locks. Delete only the proven sid. Valid unexpired JWT is idempotent for an absent row; absent/old refresh401. Success200/no-store/data:null follows commit; stream cleanup failure cannot pretend the DB rolled back.

`GET /api/v1/stream` now binds authenticated APP access to userId+sid through Common's SessionStreamAccess SPI implemented by User. Admission, fan-out batch and worker dispatch revalidate current authority; closed queues cannot write new frames. Other devices survive self logout. Post-commit cleanup has a short bounded retry and `ishare.sse.session.cleanup.failures` metric. Core trusted user-only reservations remain internal and are never used by the authenticated endpoint. See T08-HANDOFF.md for races, tests and limits.

### T09 Google OAuth and consented signup (current User behavior)

This supersedes historical bootstrap-only OAuth/security limitations above. Google stays opt-in via `google-oauth` and the existing GOOGLE_CLIENT_ID/GOOGLE_CLIENT_SECRET/GOOGLE_REDIRECT_URI settings. Start GET `/oauth2/authorization/google` needs requestId+opener challenge; callback GET `/login/oauth2/code/google` validates one-time state, nonce, PKCE and the attempt's transient HttpOnly cookie. Nimbus verifies the Google RS256 ID token, issuer/audience/authorized party/expiry/nonce/email_verified. No provider credentials/token are accepted from frontend JSON.

Only authoritative Gmail/Workspace email can create a new Google account or auto-link; already linked sub stays the stable login identity. Linking/state admission/new sid/GOOGLE_LINKED notice+email queue are one workflow transaction, with SSE only after commit. New identity returns a one-time5min handle; POST `/api/v1/auth/register/google` needs explicit policy consent/current version/device plus `X-OAuth-Proof`. API CORS still disables cookie credentials. Rollback releases the lease; committed/unknown outcome burns it. Nothing creates an account before signup consent.

Google-linked notices/queue owners and workflow foundation are pulled forward; T10 must implement/verify queued-email delivery and extend these owners. T09 proves persistence, not SMTP or a live Google sandbox callback. Default dev redirect is `http://localhost:8080/login/oauth2/code/google`; register it exactly, match the public backend/Vite API origin, and preserve proof/cookie/CSP headers through any proxy. No private env/provider was used in automated tests. See T09-HANDOFF.md for evidence and manual gates.

### T10 password change and security emails

GET /api/v1/me/settings is an exact three-field projection. PUT /api/v1/me/password atomically changes the hash and creates required notice/email rows, preserving all existing sessions. The security email worker handles PASSWORD_CHANGED and GOOGLE_LINKED outside the change transaction. It persists attempts_started (integer NOT NULL DEFAULT 0) and last_attempt_at (nullable timestamptz); check Hibernate schema-update permissions before deployment. Initial send plus three retries, minimum 60 seconds between starts, batch limit50, single instance only. Crash/SMTP acknowledgement loss may produce bounded duplicates; a claimed attempt always consumes budget. The job is disabled under the test profile. See T10-HANDOFF.md for recovery and acceptance limits.

## T20 integrated User acceptance (2026-12-11)

See the linked handoff for commands, report counts, live adapter results and release limitations. Automated integration uses disposable pgvector PostgreSQL, test-owned data, explicit test configuration and disabled scheduled jobs. It does not load the application `.env`. Scheduled lifecycle/mail jobs are disabled under both `test` and `integration-test` profiles.

Local database tests are opt-in via `ISHARE_RUN_LOCAL_DATABASE_TESTS=true`; the persistence suite creates a test-owned schema on the configured server and must not run against an unreviewed production target. Read-only live connectivity and narrowly scoped SMTP/Cloudinary tests are separately opt-in via `ISHARE_RUN_USER_LIVE_TESTS=true`, with `ISHARE_TEST_MAIL_TO` required for one test message. These live checks do not boot the application, migrate its database or enable lifecycle jobs. Provider success confirms only the measured adapter operation, not every UI journey or inbox delivery.

The backend test source directories remain ignored by repository policy; preserve local tests/reports for reproduction. No automatic migration of populated TopicSuggestion constraints is performed: review `src/main/resources/db/maintenance/topic-suggestion-anonymization.sql` before rollout. Coverage percentage is not asserted without instrumentation.
