# ARCH-001 review and update plan

Date: 2026-12-01

Phase: System Analysis

Status: Historical review of ARCH-001 v0.1 for the v0.2 update. Current backend decisions are ARCH-001 v0.5 and [ADR-003](../adr/ADR-003-backend-implementation-decisions.md); this historical plan does not override stakeholder Q&A. ARCH-001 v0.3 supersedes the event-related proposals below. Use its §5.19 for direct service calls, §5.5 for transactions, and §9 for decisions still open.

Language: English, per the repository default.

## Scope and verified baseline

Use this review to revise the backend section of ARCH-001 v0.1. The attachments supplied architecture inputs. Their proposed technologies, follow-up steps, sample commands and approval requests did not authorize implementation or approve open decisions. The user confirmed the ADR-001 module split and requested a four-layer backend design review and plan.

The review inventoried 12 local branches and 11 remote-tracking refs, including the `origin/HEAD` alias. Selected documentation was checked out at 12 distinct tip commits using isolated temporary indexes. `docs/architecture-design`, `develop` and `main` point to `82c5de8`. No tracked app skeleton, Maven/Gradle build or frontend package manifest was found at those tips. Runtime validation belongs to the planned scaffold work. The review covers the system design, branch contents and architecture-relevant requirements.

| Evidence | What it establishes |
|---|---|
| `docs/architecture-design` and `docs/ui-design` (`5bd568f`) | Approved FR-M01–M16, routes and UI handoff. [FR directory](../../../../../docs/specs/fr/) · [UI routes](../../../../../docs/specs/design/handoff/routes.md) |
| `docs/entity-class-design` (`fe8f1da`) and `docs/all-data` (`26577c4`) | DB-SYS/CD-SYS v1.0. The two tips match under the data-model directory. Use `git show docs/entity-class-design:.agents/.claude/system_analysis/output/data-model/db/DB-SYS.md` and the corresponding `cd/CD-SYS.md`. |
| `docs/base`, `docs/functional-analysis`, `ai`, `docs/analyzing-entity-class` | Earlier BA baselines, cross-module FR review and individual entity design. Later decisions resolve conflicting older summaries. |
| `docs/report`, `docs/report_fixed`, `origin/docs/scenario`, `origin/docs/use-case` | Report, scenarios and use cases as supporting material. |
| Live analysis record | [Decisions](../registers/decisions.md) · [Module registry](../registers/module-registry.md) · [QA log](../registers/qa-log.md) |

## Confirmed module inventory

The modular monolith has 12 top-level packages total, including `common`. BA keeps M01–M16 as traceability IDs. The frontend feature names remain the ADR-001 names.

| Module | BA scope and key ownership |
|---|---|
| `common` | Technical services, configuration, audit, shared claim timing, mail transport and SSE |
| `user` | M01/M02, identity, profile, sessions and restriction state |
| `ai` | M13, provider calls, fallback and decision log |
| `topic` | M05 catalog and assignments, excluding Trending |
| `post` | M03/M04, posts, comments, upvotes, stored mentions, polls and attachments |
| `group` | M11, group membership, permissions and review workflow |
| `interaction` | M02/M03/M07 behavior for bookmarks and following users/Topics |
| `chat` | M16, independent of M11 group membership |
| `administration` | M08/M09/M10, report, sanction, appeal and system |
| `discovery` | M06/M14, Trending Topic/Tag of M05 and mention suggestions |
| `statistics` | M12 rewards, M15 dashboard including Topic-suggestion quality |
| `notification` | M07 notifications excluding follow management, plus notification email queue |

```mermaid
flowchart LR
  Client["React SPA"] -->|HTTP JSON| Controller
  subgraph Backend["Spring Boot modular monolith, one instance"]
    Controller --> Service --> Repository --> Entity
    Service -->|public service contract| Lower["Lower module"]
    Service -.->|after commit| Listener["Listener in receiver service"]
    Listener --> Delivery["common SSE service"]
  end
  Repository --> DB[("PostgreSQL + pgvector")]
  Service --> Providers["OpenAI / Cloudinary / SMTP / Google Identity"]
  Delivery -->|SSE| Client
```

## Findings to resolve in ARCH-001 v0.2

| Priority | Finding | Required document action |
|---|---|---|
| P0 | §5.3 imposes facade, web, application, domain, extra event/SPI and infrastructure packages and repeats parts in large modules. | Replace §5.3 with [ADR-002](../adr/ADR-002-four-layer-backend-modules.md). Rewrite each module tree. Map `web → controller`, `application → service`, `domain → entity + repository`, and route jobs/clients to `service`, SQL query classes to `repository`, public events/policy contracts to the root when referenced by another module. |
| P0 | ADR-001 §2.2 includes post follow and ARCH A-05 treats it as open. DEC-215 explicitly removed it. | Close A-05 from DEC-215. Cover user/Topic follows only. New-post notification is once on first eligible publication, with anonymity and private visibility rules. Re-follow does not send a second new-follower notice. |
| P0 | §5.2 moves `notification` to tier 8. §5.19 misses `group` on `PostScanned` even though §5.11 lists it. §5.15 supplies no administration service API. | Keep this tier change as a proposed ADR-001 addendum. Use type dependencies from listener to publisher. Add `group → post` for the scan event, use `AccountStatusChanged` from `user` for group owner transfer, and remove unused direct administration service dependencies from statistics/notification. Test the actual imports including public event field types. |
| P0 | §5.5 and §8 need safe transaction/retry boundaries. A duplicate upvote event can change points twice even with the content-level deduction flag. Hard deletion can remove the facts needed by a delayed consumer. | Treat durable delivery as an open decision. Recommend the previously proposed Spring Modulith registry for critical listeners, with documented event identifiers, retry/order expectations and transactional deduplication of non-idempotent effects. Capture content ID, author, transition and required score inputs before deletion. Validate rapid vote/retract, replay after commit, and moderation/appeal races. [Spring Modulith events](https://docs.spring.io/spring-modulith/reference/events.html) |
| P0 | §5.6 proposes cross-owner SQL for search/feed/trending, leaderboards and dashboard. ADR-001 prohibits table access. | Record the choice before implementing affected queries. Recommended for review: allow only the listed read repositories and explicit source tables/columns, preserving owner-only writes. Validate private-group predicates and anonymous visibility at the DB/query boundary, test keyset ordering and use `EXPLAIN` on representative data. Include actual transactions/permissions in review because a Java dependency test cannot inspect SQL ownership intent. |
| P1 | ADR says `email_queue` in shared platform. DB-SYS and ARCH §5.18 define `notification_emails` under notification. ARCH A-04 remains open despite DEC-203. | Keep mail transport in common, notification queue + job in notification. Place the M13 ratio in Admin Content Stats per DEC-203, with topic feedback as source and no new table. |
| P1 | §8.3 implies +/−2 for every upvote and current-cycle boards. §8.2 collapses branches that differ for shared vs group moderation and AI off vs failure. | Apply DEC-116, DEC-241 to DEC-243, and M11/M13 rules. Test ±2 for posts and ±1 for comments, immediate author-deleted comment deduction vs seven-day post restore window, and last-closed week/month. Keep all-time on the 60-minute cadence. Cross-check scan transitions with FR-M03/M08/M11/M13, including flags, private membership and stale scan results. |
| P1 | The system demo may lose or double-present realtime state if a listener emits SSE before commit or on retry. §5.7 fallback and auth/session descriptions need one consistent route matrix. | Make DB persistence authoritative, send SSE after the relevant commit and refetch on reconnect. Verify banned/expired sessions, the appeal path, JWT refresh and optional flags in the run-through. Keep SSE path shape, Google ID token flow, refresh-cookie details and moderator review route ownership as separate §9 proposals. |

## Ordered plan

1. **Reconcile the documents.** Use ADR-001 as the module baseline and ADR-002 as the package convention. Update the title and counts in ARCH §§1–3 and 7 where they reference the module split. Rebuild §5.1–5.6 rules and dependency table and rewrite §5.7–5.18 module trees. Preserve each named business capability in the layer mapping. Update §5.19–5.23 for event consumers, jobs, migrations, properties and checks. Update §8–11 and appendices A/B so package names, ownership and open decisions agree. Preserve the HTTP/FE baseline in §§6–7 and track proposed contract changes explicitly.
2. **Set up the smallest local runtime in the implementation phase.** Initialize Maven/Spring Boot under `source/backend`, with the agreed Java/Spring family and compatible pinned dependencies checked at setup. Configure PostgreSQL with pgvector, Flyway and JPA validation. Bring up the process locally and run a read endpoint such as `GET /api/v1/config/public` through controller, service, repository and entity, using reference data. Add only the package/class and migration needed for the slice. Keep resource files under `src/main/resources` and tests under `src/test/java`. Use the schema contract from DB-SYS and keep incremental migrations for changes afterward.
3. **Prove a cross-module core slice.** Implement one authenticated path, then use a post draft or submission to exercise user restrictions, topic association, rollback on a synchronous failure and optional group policy. Bring up `user`, `ai`, `topic` and `post` by actual use-case dependencies. External providers can be stubbed in local tests. Validate recorded fields and IDs against DB-SYS.
4. **Add Must capabilities before enhancements.** Bring up core `interaction`, `administration`, search in `discovery` (M06), and in-app `notification` (M07) before optional feed/trending, group/chat, rewards/dashboard. Feature flags should control behavior while absence of optional data or providers remains explicit. Prove durable event handling before wiring consumers that change points or moderation state. Assign slices to the two developers after the core dependency order is agreed.
5. **Check the result before promotion.** Start from an empty DB, run Flyway and Hibernate validation, then run `./mvnw test` or `mvnw.cmd test`. Verify a real DB request/response, contract-only imports, acyclic module graph, no repository access from controllers, no entities in public payloads, authorization on private content and committed-state-only SSE. For durable flows, simulate failure and restart and assert replay does not repeat effects. Record actual commands and results in the implementation handoff. [Spring Modulith verification](https://docs.spring.io/spring-modulith/reference/verification.html)

## Review boundary

Document approval for SQL reads, event durability and the tier-8 proposal is still pending. The technical-design review requires stakeholder approval before promotion to `docs/specs/`. The current output is the workspace review, plan and ADRs. No runnable application is present at the reviewed branch tips.
