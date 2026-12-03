# iShare Backend

<!-- Language: English, following the repository documentation convention. -->

Minimal Spring Boot bootstrap for the iShare backend, with one application entry
point and one Gradle project. Each business module will follow layered
architecture: Controller -> Service (interface and implementation) -> Repository.
Spring MVC serves the presentation layer. Business module boundaries are still
pending; the layers themselves have not been implemented yet.

## Requirements

- JDK 25. The Gradle Java toolchain also targets Java 25.
- Use the included Gradle Wrapper; a system Gradle installation is not required.

The project uses Spring Boot 4.2.0 and Gradle 9.9.3. Dependency versions managed
by Spring Boot are inherited from its BOM. Other dependencies have explicit
versions in `build.gradle`.

## Build and test

From `source/backend` on Windows:

```powershell
.\gradlew.bat clean build
```

On Linux or macOS:

```sh
sh ./gradlew clean build
```

The first build downloads Gradle and dependencies. The executable JAR is written
to `build/libs/ishare-backend-0.0.1-SNAPSHOT.jar`.

The tests check application context creation, authenticated access to the
OpenAPI definition and Swagger UI, default protection of the API documentation,
and Lombok/MapStruct annotation processing. JDBC datasource auto-configuration
is excluded **only in the tests**. Configuration tests load a committed fixture
file instead of the developer's private `.env`. They verify environment imports,
resolved placeholders and optional Google OAuth profile activation. They do not connect to
PostgreSQL, RabbitMQ, SMTP, Cloudinary, Google or OpenAI, and do not verify those
integrations. No database or schema changes are performed by these tests.
The current test suite needs neither a Docker runtime nor external services.

## Included dependencies

| Purpose | Dependency |
| --- | --- |
| REST and SSE support | Spring MVC |
| Request validation | Jakarta Bean Validation via Spring Boot |
| Persistence | Spring Data JPA / Hibernate, PostgreSQL JDBC driver |
| PostgreSQL vector mapping | Hibernate Vector, aligned with Hibernate by the Boot BOM |
| Authentication and JWT support | Spring Security, OAuth2 Client, OAuth2 Resource Server |
| Asynchronous messaging | Spring for RabbitMQ |
| SMTP email | Spring Mail |
| Application monitoring support | Spring Boot Actuator |
| Entity/DTO mapping | MapStruct 1.6.3 and its annotation processor |
| Boilerplate generation | Lombok (Boot-managed), compile-time only, in main and test sources |
| Lombok/MapStruct compatibility | `lombok-mapstruct-binding` 0.2.0 in both annotation processor paths |
| API specification and interactive docs | springdoc OpenAPI / Swagger UI 3.2.1, compatible with Boot 4.2 |
| Media storage client | Cloudinary HTTP5 SDK 2.6.0 |
| AI provider client | Official OpenAI Java SDK 4.114.0 |
| Tests | Spring Boot test starters, JUnit, Mockito, Spring Security test support |
| Architecture test support | ArchUnit for JUnit 6, version 1.5.1 |

OpenAPI is available at `/v3/api-docs` and the interactive UI at
`/swagger-ui/index.html` after the application has been configured to start.
Spring Security still protects these endpoints; no anonymous access or custom
security policy has been configured. OpenAPI documents are standard OpenAPI
documents, independent of the future business API response envelope.

Lombok is declared as `compileOnly` and `annotationProcessor`, following its
[Gradle setup](https://projectlombok.org/setup/gradle). The separate binding
processor follows the [MapStruct/Lombok integration guidance](https://mapstruct.org/documentation/stable/reference/html/#_lombok).
springdoc 3.2.1 follows the [Boot compatibility matrix](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot).

## Requirement-to-dependency review

The review uses the current `docs/specs/fr/FR-M01.md` through `FR-M16.md`, the
confirmed stack in DEC-134 through DEC-137, and the architecture choices made
in the backend bootstrap discussion. A library being present does not implement
the associated requirement.

| Requirement scope | Existing support or addition |
| --- | --- |
| M01 account, Google sign-in, JWT, password handling; M02 profile | Security/OAuth2/JOSE, Security Crypto, validation, JPA and Cloudinary already cover the library needs. Refresh rotation and account-state rules still need implementation. |
| M03 posts/polls/uploads, M04 comments, M05 topics/tags | MVC multipart, Jackson, validation, JPA and Cloudinary already provide the infrastructure. DTO mapping now has Lombok/MapStruct processing support. |
| M06 semantic/keyword search | PostgreSQL JDBC and Hibernate Vector already provide persistence support; `vector`, `pg_trgm` and `unaccent` are database extensions, not extra Gradle libraries. |
| M07 notification, M16 chat | MVC already supports SSE; Spring RabbitMQ/Mail support the selected asynchronous and email transports. |
| M08 moderation, M09 appeal, M10 administration, M11 groups | Security, validation and JPA already cover the frameworks. Permissions, claims, audit and atomic updates remain domain code. |
| M12 gamification, M14 feed, M15 analytics | JPA/JDBC and Spring scheduling already support queries and periodic work. No separate scheduling or charting backend is required by the present scope. |
| M13 AI | The OpenAI SDK is already present. Calls need the timeouts and single retry in FR-M13-01.05 / BR-M13-09; SDK defaults must not silently add extra attempts. |
| Developer tooling | OpenAPI/Swagger UI, Lombok and Lombok/MapStruct binding support the selected stack without adding a new architectural layer. |
| Test support | MVC and Security test starters provide the shared Spring/JUnit/Mockito/AssertJ test support used by the current suite. ArchUnit remains available for the agreed layer and module boundary checks. |

### Dependency scope for layered modules

Layered architecture does not require replacing the web, persistence, mapping,
messaging or provider libraries. They remain because they support confirmed
functional requirements. ArchUnit also remains because automated boundary
checks are an explicit architecture decision; it can check layers as well as
modules.

The unused configuration metadata processor, Testcontainers, WireMock and test
starters specific to Actuator, JPA, Mail, RabbitMQ, OAuth2 and validation were
removed from this bootstrap. There are currently no typed configuration classes
or infrastructure integration tests using those additions. Integration test
libraries can be selected when their corresponding tests are implemented. The
MVC and Security test starters already bring in `spring-boot-starter-test`, so
JUnit, Mockito and AssertJ remain available without another direct declaration.

DTO mapping stays with MapStruct and Lombok under the existing decision, so the
Lombok/MapStruct binding processor remains in both compilation paths. Production
dependencies are retained for the selected features, rather than removed merely
because business modules have not been written yet.

No additional JWT library is required alongside Spring Security's JOSE support.
No WebSocket starter is required by the confirmed SSE design. No Flyway or
Liquibase dependency is introduced because schema generation remains Hibernate's
responsibility under the current decision.

FR-M05 BR-M05-17, FR-M06 BR-M06-21 and FR-M16 BR-M16-09 require exact counts in
the preceding 60 seconds. A token bucket or fixed-window limiter is not a direct
substitute, so no generic rate-limiter dependency is selected here. The policy
will need its own implementation and boundary/concurrency tests.

The 24-hour AI summary cache already has a database representation in DB-SYS.
Neither a Redis deployment nor a Caffeine cache is required to implement that
contract. Rich text is Tiptap JSON, not a requirement to parse arbitrary Office
documents: the attachment whitelist (PDF/DOCX/XLSX/PPTX in FR-M03-02.07) still
needs validation code, but does not require full document parsing libraries.

These libraries are dependencies only. RabbitMQ topology, outbox tables, relay,
consumers, retry limits and architecture rules are not implemented yet.

## Environment configuration

[`application.yml`](src/main/resources/application.yml) maps deployment variables
to Spring Boot settings and reserved `app.*` settings. It imports
`optional:file:${APP_ENV_FILE:./.env}[.properties]` using Spring's native
[Config Data import](https://docs.spring.io/spring-boot/reference/features/external-config.html).
No dotenv dependency is required. Real OS environment variables override values
from this file.

| File | Purpose | Git handling |
| --- | --- | --- |
| [`.env.example`](.env.example) | Complete variable inventory, descriptions, non-secret defaults and empty/placeholder credentials | Intended for version control |
| `.env` | Actual machine-local values | Ignored by `source/backend/.gitignore` |
| `application.yml` | Placeholder mappings and optional Google profile | Intended for version control |

Run commands from `source/backend`; set this directory as the IDE run working
directory too. The import path is relative to the process working directory,
not relative to the JAR. For a new checkout, create `.env` only if it is absent:

```powershell
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item -LiteralPath .env.example -Destination .env
}
```

To choose a different file, set `APP_ENV_FILE` in the OS/IDE launch environment
before starting the application. The setting inside `.env.example` documents
the default; a file cannot use its own contents to tell Spring where to find it.
Tests set this selector to a fixture file and verify that the private `.env` is
absent from the loaded property sources.

Then edit `.env` and supply matching service credentials before running
`.\gradlew.bat bootRun` or `java -jar .\build\libs\ishare-backend-0.0.1-SNAPSHOT.jar`.
The local `.env` created with this task contains localhost defaults, independently
generated database/RabbitMQ passwords and a random Base64 JWT key. It does not
create a database, broker user or external service account: provision your local
services with those values, or replace them with your existing credentials.
Google, Cloudinary, OpenAI and optional SMTP login fields are empty until you
provide credentials from your own services.

### File format

The file is parsed as **Java properties**, not as a shell script: use `KEY=value`
without `export` or surrounding quotes. Spaces in values such as `MAIL_FROM_NAME`
are allowed. Backslashes must use Java properties escaping (`\\`). Do not rely
on a shell or SDK automatically reading this file. In particular, future OpenAI
and Cloudinary client factories should bind the Spring `app.integrations.*`
properties rather than call `System.getenv()` or an SDK `fromEnv()` method for
values that exist only in `.env`.

### Variable groups

| Group | Configuration covered |
| --- | --- |
| Application/frontend | Name, environment file selector, active profiles, port, frontend URL, allowed origins, logging, secure session cookies |
| PostgreSQL/JPA | Host, port, database, credentials, connection pool sizes, schema update and SQL logging |
| RabbitMQ | Connection credentials/vhost, listener concurrency and prefetch; publisher confirms/returns are enabled in YAML |
| SMTP | Host, port, login, authentication, STARTTLS/SSL and sender metadata |
| JWT | Issuer and private Base64 key material; issuer/decoder code is still pending |
| Google OAuth | Client ID, client secret and registered redirect URI; opt-in profile |
| Cloudinary | Cloud name, API key/secret and upload folder |
| OpenAI | API key, base URL and models; embedding must remain compatible with `vector(1536)` |
| Outbox/consumer retry | Poll interval, batch size and bounded retry parameters reserved for future processing code |
| HTTP/docs/monitoring | Upload transport ceilings, OpenAPI/UI switches and exposed Actuator endpoint IDs |

See `.env.example` for every variable and its default. A retry count means retries
after the initial attempt: `3` permits at most `4` total attempts. Polling cadence,
batch sizes, pool sizes and retry counts are initial technical defaults, not
approved business policy. AI timeout/retry limits from FR-M13, JWT lifetimes,
upload business limits and unresolved hard-delete retention rules are not turned
into adjustable environment variables here. AI and feature switches that belong
to Admin's persistent system configuration remain database-backed decisions.

### Optional integrations and remaining implementation

The default profile is `local`. Google registration is enabled only when
`APP_PROFILES_ACTIVE=local,google-oauth`; set both Google credentials first and
register `GOOGLE_REDIRECT_URI` in the Google project. Merely configuring these
properties does not implement iShare's onboarding or JWT issuance flow.

Native Spring settings already configure the datasource, JPA, RabbitMQ connection,
SMTP transport, multipart handling, OpenAPI and Actuator. The reserved `app.*`
properties still need application code for JWT signing/validation, CORS, mail
sender metadata, provider clients, outbox polling and consumer retry/DLQ handling.
No RabbitMQ exchanges, queues or DLQs are created by this file, and the declared
consumer retry policy is not installed on a listener yet.

Hibernate Vector does not install PostgreSQL's `vector`, `pg_trgm` or `unaccent`
extensions. Hibernate DDL generation cannot provision every PostgreSQL-specific
extension or index. Module-specific file validation must still enforce the FR
rules within the configured HTTP transport ceilings.

Production code does not yet contain business modules, shared code, controllers,
service interfaces, repositories, entities, DTOs, mapper definitions, security
rules, API response wrappers or infrastructure configuration classes.

## Related files

- [Build and dependencies](build.gradle)
- [Environment template](.env.example)
- [YAML configuration](src/main/resources/application.yml)
- [Application entry point](src/main/java/vn/ishare/IShareApplication.java)
- [Bootstrap test](src/test/java/vn/ishare/IShareApplicationTests.java)
- [Lombok/MapStruct compatibility test](src/test/java/vn/ishare/MappingToolchainTests.java)
- [Google OAuth configuration test](src/test/java/vn/ishare/GoogleOAuthConfigurationTests.java)
- [Repository agent instructions](../../.agent-instructions/README.md)
- [Functional requirements](../../docs/specs/fr/)
