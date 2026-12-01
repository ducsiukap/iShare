# ADR-002 — Four layers inside backend modules

Date: 2026-12-01

Status: Four-layer layout directed by the stakeholder. Implementation conventions below are proposed for ARCH-001 v0.3.

Language: English, per the repository default.

## Context and decision

The team needs a runnable Spring Boot modular monolith for MS1 with a small amount of scaffolding per feature. [ADR-001](ADR-001-chia-module-he-thong.md) defines ownership and inter-module dependencies. This ADR defines the structure inside each backend module.

Use exactly four possible layer packages directly under each module. Create a package when its first class is needed. Use constructor injection by the interface of the service or repository. Inside each service and repository layer, place interfaces in `interfaces/` and implementation classes in `impl/`. Java reserves `interface`, so use the plural package name. The four packages define where classes live and how they depend on each other. Add as many classes as the module needs for its use cases, transactions, data access and background work. A first vertical slice is an implementation sequence. The module skeleton covers its full scope.

| Package | Responsibility | Example |
|---|---|---|
| `controller` | HTTP routing, request validation, current principal, response mapping. Keep HTTP records next to their controller. | `PostController`, `CreatePostRequest` |
| `service` | Use cases, data-dependent authorization, transactions, orchestration, business errors, scheduled entry points and provider clients. | `PostService`, `PostScanService`, `OpenAiClient` |
| `repository` | Persistence operations and SQL projections. Own-schema writes. | `PostRepository`, `SearchReadRepository` |
| `entity` | JPA entities, internal persisted enums and small state invariants. | `Post`, `LockLevel` |

```text
com.ishare.post/
├── package-info.java
├── controller/
├── service/
│   ├── interfaces/ PostService.java
│   └── impl/       PostServiceImpl.java
├── repository/
│   ├── interfaces/ PostRepository.java
│   └── impl/       PostRepositoryImpl.java
└── entity/
```

- Call services directly. Inject the interface of the specific service in a lower module for cross-module calls. Omit module-wide facade interfaces. Coordinate commands and jobs that touch several modules in the technical `workflow` package. Its controllers and services call downward and own neither data nor business rules. Use a shared transaction for required writes and invoke SSE after commit.
- HTTP runs through controller → service → repository → entity. Services can also use their own entities inside the transaction. Controllers exchange service records and HTTP DTOs. Repositories and entities never depend on controllers or services.
- Put `XxxService` and `XxxServiceImpl` in `service.interfaces` and `service.impl`, respectively. Put `XxxRepository` and `XxxRepositoryImpl` in `repository.interfaces` and `repository.impl`. Spring wires the implementation. Controllers, jobs and integration clients can be concrete. Exchange IDs, enums or small records when needed. Give shared persisted data an owning module and access it through that module’s service.
- Put a specialized class in its existing layer when justified. Keep integration clients and background work in service. Keep HTTP helpers and request/response types in controller, query projections in repository, and persisted state types in entity. Keep a type at the module root only when it is part of a contract used across modules. Add a subpackage inside a layer only when a cohesive group of classes needs its own namespace. Preserve the ADR-001 feature names as optional subdivisions **within** a layer of a large module, for example `administration.service.interfaces.appeal` and `statistics.repository.impl.dashboard`. The four layer directories sit directly under the module. A projection such as `TopicSuggestionStat` lives with the query or its service read model.
- Apply the same layout to `common`. Other modules inject the relevant common service interface. Shared types can live at the module root when used across layers. Technical HTTP wiring and filters go in `controller`, technical capabilities go in `service`, and persisted config/audit go in `entity` and `repository`. Verify that imports target the selected service interfaces and preserve downward dependencies. [Spring Modulith fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html)
- `post` owns the group permission contract. Its implementation in `group.service.impl` uses group membership data and does not call back into `post`. Keep the group workflow that calls `post` in a different service. Use the same pattern for account/session checks at the shared HTTP boundary. When group functionality is unavailable, standalone posts work and group-scoped access defaults to denial.
- Use FK IDs between modules, JPA inside concrete repository implementations, and Flyway for schema. Locate JDBC projections in `repository`. The SQL read exceptions in ARCH-001 §5.6 still need a decision. Until then, ADR-001 table ownership applies.

## Alternatives and trade-offs

| Option | Trade-off |
|---|---|
| ARCH-001 v0.1 with facade, web, application, domain, infrastructure, event and SPI packages | More package conventions and discovery cost for each feature. Useful when responsibilities independently grow. |
| Four layers with service and repository pairs (chosen layout) | Lowest scaffolding while retaining a testable module boundary. Keep shared contracts small and organization by use case explicit as services grow. |
| One flat package per module | Less directory setup, with weaker separation of HTTP, transactions and persistence. |

Changes at this stage affect design and initial scaffold work. Usage starts with a single vertical slice. Start with an architecture verification test and a PostgreSQL integration test for the first endpoint. Run the group policy tests with the flag both on and off. [Architecture review and plan](../architecture/ARCH-001-review-and-update-plan.md)
