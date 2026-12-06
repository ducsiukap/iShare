# ADR-002 — Four layers inside backend modules

Date: 2026-12-01

Status: Four-layer layout directed by the stakeholder. Updated 2026-12-02 for ARCH-001 v0.4: repositories are Spring Data JPA interfaces with no implementation classes; cross-module work uses direct calls, with no events. Other implementation conventions below remain proposals. Addendum 2026-12-05 for ARCH-001 v0.5 at the end of this document.

Language: English, per the repository default.

## Context and decision

The team needs a runnable Spring Boot modular monolith for MS1 with a small amount of scaffolding per feature. [ADR-001](ADR-001-chia-module-he-thong.md) defines ownership and inter-module dependencies. This ADR defines the structure inside each backend module.

Use exactly four possible layer packages directly under each module. Create a package when its first class is needed. Use constructor injection by the interface of the service or repository. Inside the service layer, place interfaces in `interfaces/` and implementation classes in `impl/`. Java reserves `interface`, so use the plural package name. The repository layer has no such split: each repository is a Spring Data JPA interface and Spring generates the implementation. The four packages define where classes live and how they depend on each other. Add as many classes as the module needs for its use cases, transactions, data access and background work. A first vertical slice is an implementation sequence. The module skeleton covers its full scope.

| Package | Responsibility | Example |
|---|---|---|
| `controller` | HTTP routing, request validation, current principal, response mapping. Keep HTTP records next to their controller. | `PostController`, `CreatePostRequest` |
| `service` | Use cases, data-dependent authorization, transactions, orchestration, business errors, scheduled entry points and provider clients. | `PostService`, `PostScanService`, `OpenAiClient` |
| `repository` | Spring Data JPA interfaces for the module's own tables: derived queries and `@Query`. Read-only SQL classes only for the §5.6 exception. | `PostRepository`, `SearchReadRepository` |
| `entity` | JPA entities, internal persisted enums and small state invariants. | `Post`, `LockLevel` |

```text
vn.ishare.post/
├── package-info.java
├── controller/
├── service/
│   ├── interfaces/ PostService.java
│   └── impl/       PostServiceImpl.java
├── repository/     PostRepository.java   (interface extends JpaRepository<Post, Long>)
└── entity/
```

- Call services directly. Inject the interface of the specific service in a lower module for cross-module calls. Omit module-wide facade interfaces. Coordinate commands and jobs that touch several modules in the technical `workflow` package. Its controllers and services call downward and own neither data nor business rules. Do not use Spring application events, `@TransactionalEventListener` or `@Async` for this: the workflow calls each step in order. Use a shared transaction for required writes. For steps that must run after commit (SSE push), the workflow entry method is not `@Transactional`; it first calls a transactional service method, then calls the post-commit steps. Never rely on a self-call to start a transaction. Long-running AI work runs in database-state jobs (addendum).
- HTTP runs through controller → service → repository → entity. Services can also use their own entities inside the transaction. Controllers exchange service records and HTTP DTOs. Repositories and entities never depend on controllers or services.
- Put `XxxService` and `XxxServiceImpl` in `service.interfaces` and `service.impl`, respectively. Put `XxxRepository` directly in `repository` as an interface extending `JpaRepository`; do not write `XxxRepositoryImpl` or use `EntityManager` in services. Spring wires the implementation. Controllers, jobs and integration clients can be concrete. Exchange IDs, enums or small records when needed. Give shared persisted data an owning module and access it through that module’s service.
- Put a specialized class in its existing layer when justified. Keep integration clients and background work in service. Keep HTTP helpers and request/response types in controller, query projections in repository, and persisted state types in entity. Keep a type at the module root only when it is part of a contract used across modules. Add a subpackage inside a layer only when a cohesive group of classes needs its own namespace. Preserve the ADR-001 feature names as optional subdivisions **within** a layer of a large module, for example `administration.service.interfaces.appeal` and `statistics.repository.dashboard`. The four layer directories sit directly under the module. A projection such as `TopicSuggestionStat` lives with the query or its service read model.
- Apply the same layout to `common`. Other modules inject the relevant common service interface. Shared types can live at the module root when used across layers. Technical HTTP wiring and filters go in `controller`, technical capabilities go in `service`, and persisted config/audit go in `entity` and `repository`. Verify with an ArchUnit test that cross-module imports target only service interfaces and root contract types, and that dependencies point downward without cycles.
- `post` owns the group permission contract. Its implementation in `group.service.impl` uses group membership data and does not call back into `post`. Keep the group workflow that calls `post` in a different service. Use the same pattern for account/session checks at the shared HTTP boundary. When group functionality is unavailable, standalone posts work and group-scoped access defaults to denial.
- Use FK IDs between modules, Spring Data JPA repositories for persistence, and Flyway for schema. The only concrete repository classes are the read-only SQL classes (`JdbcClient`) of ARCH-001 §5.6, approved on 2026-12-05 (see addendum).

## Alternatives and trade-offs

| Option | Trade-off |
|---|---|
| ARCH-001 v0.1 with facade, web, application, domain, infrastructure, event and SPI packages | More package conventions and discovery cost for each feature. Useful when responsibilities independently grow. |
| Four layers with service interface/impl pairs and Spring Data repository interfaces (chosen layout) | Lowest scaffolding while retaining a testable module boundary. Keep shared contracts small and organization by use case explicit as services grow. |
| Spring application events between modules | Looser coupling, but adds listener ordering, transaction phases and async error handling. Not needed at thesis scale; direct calls through `workflow` are chosen. |
| One flat package per module | Less directory setup, with weaker separation of HTTP, transactions and persistence. |

Changes at this stage affect design and initial scaffold work. Usage starts with a single vertical slice. Start with an architecture verification test and a PostgreSQL integration test for the first endpoint. Run the group policy tests with the flag both on and off. [Architecture review and plan](../architecture/ARCH-001-review-and-update-plan.md)

## Addendum 2026-12-05 (ARCH-001 v0.5)

Decisions Q1, Q3 and Q7 of the [v0.5 revision plan](../architecture/ARCH-001-v0.5-revision-plan.md), confirmed by the user:

- **Build and package.** Gradle (Groovy DSL, wrapper), Spring Boot 4.2.0, root package `vn.ishare` (the tree above uses it).
- **Long-running work runs in jobs that read state from the database.** A request never waits for an AI call. It records "work needed" in its own transaction (a PENDING post not yet queued, `posts.rescan_requested_at`, unscanned comments in a fast thread, `needs_embedding`) and returns. A `@Scheduled(fixedDelay)` job in `workflow` (or in the owning module when only one module is involved) picks the work with an indexed query, calls the provider outside any transaction, then applies the result in a separate transaction that re-checks state, so stale results and re-runs change nothing. This replaces the "call after commit inside the request" pattern above for AI work. Short synchronous calls whose result the user is waiting for on screen (topic suggestion, summary, query embedding) stay in the request with a timeout.
- **Still no `@Async`, application events or `@TransactionalEventListener`.** Side effects are direct calls in written order; jobs are the only deferred mechanism.
- **Entity reads across modules.** A module may import another module's entity to read it (JPQL join, projection, read-only `@ManyToOne`). Writes still go only through the owning module's service; no foreign repositories, no setters on foreign entities. This relaxes the bullet "access it through that module's service" for reads only. ArchUnit enforces the write rule.

