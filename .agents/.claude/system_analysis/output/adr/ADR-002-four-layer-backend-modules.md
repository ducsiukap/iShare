# ADR-002 — Four layers inside backend modules

Date: 2026-12-01

Status: Accepted implementation choices updated 2026-12-06 after the stakeholder corrected package responsibilities; see [ADR-003](ADR-003-backend-implementation-decisions.md). This is a design decision, not evidence of implemented code.

Language: English, per the repository default.

## Context and decision

The team needs a runnable Spring Boot modular monolith for MS1 with a small amount of scaffolding per feature. [ADR-001](ADR-001-chia-module-he-thong.md) defines ownership and inter-module dependencies. This ADR defines the structure inside each backend module.

Keep controller/service/repository/entity as four logical layers, not an exhaustive list of physical directories. Create packages when their first classes are needed. Technical support uses dedicated config, security, exception, dto, web, util and integration packages as appropriate; do not place these classes under controller or service merely to fit four directories. Use constructor injection by the interface of the service or repository. Inside the service layer, place interfaces in `interfaces/` and implementation classes in `impl/`. Java reserves `interface`, so use the plural package name. The repository layer has no such split: each repository is a Spring Data JPA interface and Spring generates the implementation. The four packages define where classes live and how they depend on each other. Add as many classes as the module needs for its use cases, transactions, data access and background work. A first vertical slice is an implementation sequence. The module skeleton covers its full scope.

| Package | Responsibility | Example |
|---|---|---|
| `controller` | HTTP routing, request validation, current principal, response mapping. Request/response DTOs live in dto.request/dto.response, outside controller. | `PostController`, `CreatePostRequest` |
| `service` | Use cases, data-dependent authorization, transactions and orchestration. Error contracts, jobs, provider clients and configuration have dedicated support packages. | `PostService`, `PostScanService` |
| `repository` | Spring Data JPA interfaces for the module's own tables: derived queries and `@Query`. SQL, when needed, remains restricted to owner tables; no cross-module SQL exception. | `PostRepository` |
| `entity` | JPA entities, internal persisted enums and small state invariants. | `Post`, `LockLevel` |

```text
com.ishare.post/  (example namespace; reconcile with existing vn.ishare scaffold)
├── package-info.java
├── controller/
├── service/
│   ├── interfaces/ PostService.java
│   └── impl/       PostServiceImpl.java
├── repository/     PostRepository.java   (interface extends JpaRepository<Post, Long>)
└── entity/
```

- Call services directly. Inject the interface of the specific service in a lower module for cross-module calls. Omit module-wide facade interfaces. Coordinate commands and jobs that touch several modules in the technical `workflow` package. Its controllers and services call downward and own neither data nor business rules. Do not use Spring application events, `@TransactionalEventListener` or `@Async` for this: the workflow calls each step in order. Use a shared transaction for required writes. Persist pending scan work for jobs; AI calls run outside write transactions. For steps that run after commit (SSE push), the workflow entry method is not `@Transactional`; it first calls a transactional service method, then calls the post-commit steps. Never rely on a self-call to start a transaction.
- HTTP runs through controller → service → repository → entity. Services can also use their own entities inside the transaction. Controllers exchange service records and HTTP DTOs. Repositories and entities never depend on controllers or services.
- Put `XxxService` and `XxxServiceImpl` in `service.interfaces` and `service.impl`, respectively. Put `XxxRepository` directly in `repository` as an interface extending `JpaRepository`; do not write `XxxRepositoryImpl` or use `EntityManager` in services. Spring wires the implementation. Controllers, jobs and integration clients can be concrete. Exchange IDs, enums or small records when needed. Give shared persisted data an owning module and access it through that module’s service.
- Controllers handle HTTP requests; service interfaces/implementations implement use cases. Configuration lives in config (typed properties in config.properties), security plumbing in security, shared request/response data in dto, error contracts/exceptions/advice in exception, servlet serialization helpers in web, and cohesive utilities such as BusinessTime in util.time. Provider adapters belong in integration and scheduled entry points in job when needed. Query projections remain with their owner repository/read model, entities with entity. Do not create placeholder runtime classes. The approved module scaffold uses package-info.java to document and track packages before their implementations exist.
- Apply the same responsibility rules to common. It has config/properties, dto.response/dto.sse, exception, security, utilities, provider integrations, the ConfigSwitch controller/service/repository/entity slice and technical SSE transport in web.sse. SseService/SseServiceImpl remain in service.interfaces/service.impl; connection/HTTP/encoding/queue/dispatcher/lifecycle helpers stay in web.sse rather than controller. Named common DTO/error/service contracts may be imported by other modules, without giving access to configuration, security wiring, repositories or entity traversal. ArchUnit separates controller responsibilities, service dependencies and permitted entity-to-entity associations. No service/controller cycles or owner bypass through entity associations.
- `post` owns the group permission contract. Its implementation in `group.service.impl` uses group membership data and does not call back into `post`. Keep the group workflow that calls `post` in a different service. Use the same pattern for account/session checks at the shared HTTP boundary. When group functionality is unavailable, standalone posts work and group-scoped access defaults to denial.
- Use association annotations across modules where required for Hibernate-managed database FKs. Bidirectional entity mapping, except one-way AdminLog/ModerationLog references; use one owning side and mappedBy on the inverse side. No cross-module cascade/orphanRemoval; selective same-module cascade only for shared lifecycle. Hibernate ddl-auto=update manages schema; no Flyway. Spring Data repositories query owner data only; other modules read/write through services, using batch contracts where needed. Keep MapStruct and selective Lombok, with no automatic @Data on JPA entities. Common owns ConfigSwitch, ModerationLog and AdminLog.
- Java 25, Spring Boot 4.2.0, one Gradle project and one backend instance. Envelope {code, message, data} uses numeric HTTP code matching the response status. See ADR-003 for SDK/job retry, token/localStorage, OAuth popup, CORS, upvote and retention decisions.

## Alternatives and trade-offs

| Option | Trade-off |
|---|---|
| ARCH-001 v0.1 with facade, web, application, domain, infrastructure, event and SPI packages | More package conventions and discovery cost for each feature. Useful when responsibilities independently grow. |
| Four logical layers plus dedicated technical support packages (chosen 2026-12-04) | More package names, clearer responsibilities; controller/service no longer become catch-all directories. Service interface/impl and owner repositories remain unchanged. |
| Spring application events between modules | Looser coupling, but adds listener ordering, transaction phases and async error handling. Not needed at thesis scale; direct calls through `workflow` are chosen. |
| One flat package per module | Less directory setup, with weaker separation of HTTP, transactions and persistence. |

Changes at this stage affect design and initial scaffold work. Usage starts with a single vertical slice. Start with an architecture verification test and a PostgreSQL integration test for the first endpoint. Run the group policy tests with the flag both on and off. [Architecture review and plan](../architecture/ARCH-001-review-and-update-plan.md)

## Package-layout correction, 2026-12-04

The stakeholder explicitly rejected config/security/exception/response under controller and properties/errors/time utilities under service. This correction supersedes the former four-directories-only rule without changing the modular monolith, ownership, HTTP contract or security policy. Common uses vn.ishare as the existing source namespace. Existing classes are relocated, not reimplemented.

Research: [Spring Boot](https://docs.spring.io/spring-boot/reference/using/structuring-your-code.html) does not mandate one layout; [JHipster sample](https://github.com/jhipster/jhipster-sample-app/tree/main/src/main/java/io/github/jhipster/sample) separates config/security/service/web; [start.spring.io](https://github.com/spring-io/start.spring.io/tree/main/start-site/src/main/java/io/spring/start/site) separates web/support. These are reference implementations, not evidence that every deployment uses the same layout.

## Historical common implementation checkpoint, 2026-12-04

This reconciles implementation without introducing a new architecture decision. Common now has the independent ConfigSwitch/seed/cache/API slice, HTTP/CORS, pagination/cursor/claim/time utilities, rate limiter and SMTP/Cloudinary adapters. ApiPaths and StatPeriod keep vn.ishare. Providers live in integration.mail/integration.storage; interfaces stay in service.interfaces. Owner repositories and four logical layers are unchanged.

JWT/account gates, authenticated SSE and audit/FKs remain pending. OPEN-AUDIT-READ in ARCH-001 records the old administration-owned read interface/common implementation conflict; no replacement owner or interface is selected here.

Backend tests/fixtures are local-only under the stakeholder's gitignore decision. A fresh clone cannot reproduce their reported results from the repository alone. See [ARCH-001 v0.8](../architecture/ARCH-001-kien-truc-va-skeleton.md) and the [backend README](../../../../../source/backend/README.md) for scope/evidence. Backend messages remain Vietnamese as explicitly selected by the stakeholder (ADR-003 Q-20); no MessageSource/resource bundles or locale negotiation are added. DEC-128's frontend i18n-key requirement remains unchanged.

## Historical common/SSE implementation checkpoint, 2026-12-05

This supersedes the earlier implementation-status snapshot, not the accepted
layering/ownership/transaction decisions. The common SSE core has been implemented
and its five review steps reviewed by the stakeholder. SseConfiguration binds
SseProperties and wires SseServiceImpl, the registry/HTTP bridge, bounded UTF-8
encoding and per-connection queues, delivery workers, SmartLifecycle maintenance,
idle comment heartbeat, bounded shutdown waits and aggregate Micrometer meters.
Technical helpers live in common.web.sse; DTOs in common.dto.sse. This is not an
authenticated stream endpoint.

Owner modules still call after the required business transaction commits. No
application event bus, @TransactionalEventListener, @Async, Redis, RabbitMQ,
durable SSE table/replay or cross-owner repository access was added.
Queued/pre-ready/in-flight frames and comments share count/byte budgets.
Overflow closes only the overloaded connection; network completion remains on
workers and terminal cleanup retains bound transport capacity until completion.
If all permitted writers block, other streams can be delayed. Neither emitter
lifetime nor worker interruption proves a hard network write-abort deadline.

The remaining integration is JWT/principal/account/session gating and revocation,
the protected stream controller, frontend authenticated parsing/reconnect/API
resync, module-owned post-commit payloads, and audit entities/FKs. OPEN-AUDIT-READ
is unchanged; the read contract ownership still needs a decision. Do not create
placeholder entities, permissive gates or mock production principals.

See [ARCH-001 v0.9 §5.7](../architecture/ARCH-001-kien-truc-va-skeleton.md)
and [backend SSE handoff](../../../../../source/backend/README.md#common-sse-core---current-implementation).
The implementation handoff recorded bootJar --offline and archive checks, not
current end-to-end acceptance. The stakeholder deferred creating/running tests
until explicitly requested; real HTTP, concurrency, slow-reader, shutdown and
regression/load checks remain unverified. Prior Step 1 tests are historical.
This documentation synchronization does not run build/test, change code/schema
or promote drafts into approved docs/specs.

## Historical audit scalar checkpoint, 2026-12-05

Superseded by the 2026-12-06 module/entity checkpoint below; this section records its earlier scope.

This supersedes earlier implementation-status claims about missing audit entities
or unresolved read-contract ownership. AuditCommandService/AuditQueryService and
both implementations live in common.service.interfaces/impl. OPEN-AUDIT-READ
is resolved for dependency direction; administration owns permissions, screens
and later HTTP routes, not an interface implemented upward by common.

The stakeholder explicitly limited this work to audit core and left invocation,
business transaction composition, timing, retries and failure treatment with
calling modules. Do not interpret the general shared-transaction rule for required
business writes as an unconditional audit rule. The core has no service-level
transaction/event/async/retry orchestration; Spring Data repository saves retain
normal participation semantics and do not commit an outer transaction.

Under [QU-13](../data-model/conventions.md#qu-13---checklist-fk-audit-khi-triển-khai-entity-khác),
AdminLog/ModerationLog and repositories currently map scalar fields only.
Command/Query/View DTOs likewise contain only supported scalar data, not accepted
and discarded actor/target inputs. The two strict MapStruct mappers, owner-table
Specifications, injected Clock, bounded pages and Optional detail reads exist.
No edit/delete service, business integration or audit controller was added.

All 18 associations and actor/target data remain deferred. Add the affected
association, DTO inputs/validation, constructor/reference mapping, query predicate
and result IDs together when creating a real owner entity. No fake entity,
ID-only substitute or guessed historical backfill is allowed. Scalar records do
not satisfy full identity-scoped audit; moderator-own/appeal visibility is pending.
Immutable Hibernate mapping is not a direct-DB tamper-proof or delete guarantee.

See [ARCH-001 v0.10 §5.7.7](../architecture/ARCH-001-kien-truc-va-skeleton.md#577-nhật-ký-thao-tác-append-only)
and [audit handoff](../../../../../source/backend/README.md#audit-core---staged-scalar-mapping-qu-13).
Steps 1-4 were reviewed. Step 5 source review found no actionable defect in this
staged scope; bootJar --offline and archive checks succeeded without tests.
SQL/schema/FK, real insertion/filtering, concurrency and query performance remain
unverified. No test, backend/database startup or live provider call was performed.


## Current module/entity checkpoint, 2026-12-06

Eleven modules now have 13 documented packages each (143 package-info.java files).
There are 62 new entities and 43 enum types; common retains its three entities.
The 65 tables, 405 columns, 65 primary keys and 137 foreign keys are mapped in source.

119 non-audit FK relationships are bidirectional. The 18 AdminLog/ModerationLog
references are unidirectional, nullable and immutable through the ORM append API.
No audit back-reference exists on targets. AiDecisionLog is not exempt.

Independent keys use Long/IDENTITY. Three trending entities use shared PK MapsId
OneToOne associations; they do not extend Post/Tag/Topic or use JOINED inheritance.
List collections are exposed read-only, changed through guarded owning-side helpers.
No equals/hashCode override, cascade/orphan removal, OrderColumn, global soft-delete,
eager graph or bytecode enhancement was introduced. Helpers may initialize inverse
collections; entity navigation is not a cross-module business access contract.

Audit DTOs/mappers/filters now carry all reference IDs. The technical mapper adapter
uses EntityManager reference/identifier conversion, not foreign repositories or a
service-owned persistence escape hatch. Caller authorization, transactions and
failure handling remain separate module work.

Source review, compile/package and archive checks are the handoff evidence.
No tests, Hibernate/DB startup, SQL/N+1, concurrency or load acceptance was performed.
See the [module/entity plan](../architecture/2026-12-06-module-packages-entities-plan.md)
and [register](../architecture/2026-12-06-module-entity-mapping-register.md).
