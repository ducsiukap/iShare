# ADR-002 — Four layers inside backend modules

Date: 2026-12-01

Status: Accepted implementation choices updated 2026-12-04 after the stakeholder corrected package responsibilities; see [ADR-003](ADR-003-backend-implementation-decisions.md). This is a design decision, not evidence of implemented code.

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
- Controllers handle HTTP requests; service interfaces/implementations implement use cases. Configuration lives in config (typed properties in config.properties), security plumbing in security, shared request/response data in dto, error contracts/exceptions/advice in exception, servlet serialization helpers in web, and cohesive utilities such as BusinessTime in util.time. Provider adapters belong in integration and scheduled entry points in job when needed. Query projections remain with their owner repository/read model, entities with entity. Do not create empty placeholder packages/classes.
- Apply the same responsibility rules to common. It currently has config/properties, dto.response, exception, security, util.time and web; controller/service/repository/entity are added as real controllers/use cases/persistence arrive. Named common DTO/error/service contracts may be imported by other modules, without giving access to configuration, security wiring, repositories or entity traversal. ArchUnit separates controller responsibilities, service dependencies and permitted entity-to-entity associations. No service/controller cycles or owner bypass through entity associations.
- `post` owns the group permission contract. Its implementation in `group.service.impl` uses group membership data and does not call back into `post`. Keep the group workflow that calls `post` in a different service. Use the same pattern for account/session checks at the shared HTTP boundary. When group functionality is unavailable, standalone posts work and group-scoped access defaults to denial.
- Use association annotations across modules where required for Hibernate-managed database FKs. Bidirectional mapping only when needed, with one owning side and mappedBy on the inverse side. No cross-module cascade/orphanRemoval; selective same-module cascade only for shared lifecycle. Hibernate ddl-auto=update manages schema; no Flyway. Spring Data repositories query owner data only; other modules read/write through services, using batch contracts where needed. Keep MapStruct and selective Lombok, with no automatic @Data on JPA entities. Common owns ConfigSwitch, ModerationLog and AdminLog.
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

## Common implementation checkpoint, 2026-12-04

This reconciles implementation without introducing a new architecture decision. Common now has the independent ConfigSwitch/seed/cache/API slice, HTTP/CORS, pagination/cursor/claim/time utilities, rate limiter and SMTP/Cloudinary adapters. ApiPaths and StatPeriod keep vn.ishare. Providers live in integration.mail/integration.storage; interfaces stay in service.interfaces. Owner repositories and four logical layers are unchanged.

JWT/account gates, authenticated SSE and audit/FKs remain pending. OPEN-AUDIT-READ in ARCH-001 records the old administration-owned read interface/common implementation conflict; no replacement owner or interface is selected here.

Backend tests/fixtures are local-only under the stakeholder's gitignore decision. A fresh clone cannot reproduce their reported results from the repository alone. See [ARCH-001 v0.8](../architecture/ARCH-001-kien-truc-va-skeleton.md) and the [backend README](../../../../../source/backend/README.md) for scope/evidence. Backend messages remain Vietnamese as explicitly selected by the stakeholder (ADR-003 Q-20); no MessageSource/resource bundles or locale negotiation are added. DEC-128's frontend i18n-key requirement remains unchanged.
