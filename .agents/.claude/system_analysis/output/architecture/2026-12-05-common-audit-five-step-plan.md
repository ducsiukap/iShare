# Common Audit Core Implementation Plan - Five Review Steps

> For implementation: use superpowers:executing-plans sequentially. Each numbered step is one review unit. STOP after finishing it; continue only when the stakeholder explicitly approves the next step. No automatic commit/push.

**Goal:** Implement the shared append-only audit core with separate command/query contracts, preserving ownership and the designed database relationships.

**Architecture:** common owns AdminLog, ModerationLog, their repositories, DTOs and command/query services. Interfaces live in common.service.interfaces and implementations in common.service.impl. Administration and other business modules own calling flows, authorization and transaction/error policy. This plan does not wire business operations or HTTP audit endpoints.

**Tech stack:** Existing Java 25, Spring Boot 4.2.0, Gradle, Spring Data JPA/Hibernate update, PostgreSQL, MapStruct and selective Lombok. No new dependency is assumed.

**Spec:** [ARCH-001 §5.7.7](ARCH-001-kien-truc-va-skeleton.md#577-nhật-ký-thao-tác-append-only), [ADR-002](../adr/ADR-002-four-layer-backend-modules.md), [ADR-003](../adr/ADR-003-backend-implementation-decisions.md), [CD-CODE-common](../data-model/cd/diagrams/CD-CODE-common.puml), [DB-CODE-common](../data-model/db/diagrams/DB-CODE-common.puml), [CD-M08](../data-model/cd/CD-M08.md), [CD-M10](../data-model/cd/CD-M10.md) and the later stakeholder clarifications below.

## Global constraints and clarification precedence

- Accepted names: AuditCommandService / AuditCommandServiceImpl and AuditQueryService / AuditQueryServiceImpl.
- Both contracts and implementations are in common; administration owns permission checks and its HTTP/view flow. This settles the direction behind OPEN-AUDIT-READ; do not put a common implementation behind an administration-owned interface.
- AuditCommandService only adds records. No edit/delete command or automatic retention/cleanup job.
- Calling timing, business transaction coordination, before/after commit, synchronous/asynchronous invocation, retry and treatment of failures belong to calling modules. Do not establish a global business rollback-on-audit-error rule here.
- Do not force REQUIRES_NEW/MANDATORY, require every caller to have a business transaction, register after-commit listeners, introduce queues/events, or catch-and-ignore persistence failures. Any operation-level persistence requirements must be explained during its step, without deciding caller orchestration.
- A repository save inside a caller transaction is not a promise that the audit is committed when the method returns. Do not return artificial success after failures.
- Read/write public contracts exchange IDs/enums/DTOs, never entities. Query services are internal capabilities, not proof that a caller is authorized to read arbitrary logs.
- Keep tables/columns/nullability and FK associations from the approved DB design. No generic JSON metadata table, ID-only FK replacement, fake foreign entity or cross-module cascade/orphanRemoval.
- Common repositories query common log tables only. Foreign labels/details, when needed, are resolved by authorized upper-level callers through owner services.
- Backend error messages remain user-safe Vietnamese; JSON HTTP envelope stays unchanged.
- Preserve current common/scaffold changes. No production audit controller, business integration, auth/session implementation or provider call.
- Per the stakeholder instruction, do not create, modify or run tests unless explicitly requested. Compilation, source review and packaging/format checks are distinct from runtime verification and must be reported as such.
- No automatic commit/push.

## Dependency gate - staged exception approved under QU-13

Only ConfigSwitch currently exists as a production entity. The designed audit FKs also target User, Post, Comment, Group, Tag, Topic, ReportCase, Appeal and Banner.

The stakeholder subsequently authorized scalar-only audit entity/repository implementation first, with real FK associations added when their owner entities are implemented. This supersedes the original all-FKs-before-Step-2 gate for scalar fields only. QU-13 in data-model/conventions.md is the mandatory per-entity backlog. Do not substitute ID-only mappings/fake entities, discard command reference IDs, or claim full audit persistence/runtime acceptance. Creating business owner models remains outside this step.

## Planned files

All Java paths below are relative to source/backend/src/main/java/vn/ishare/common.

| Files/packages | Responsibility |
| --- | --- |
| enums/AdminActionType.java, enums/ModerationActionType.java | Approved 27/12 action inventories, no invented actions |
| dto/audit/AdminEntry.java, ModerationEntry.java | Validated command input, no foreign entities |
| dto/audit/AdminLogQuery.java, ModerationLogQuery.java | Internal query filters and pagination request contract |
| dto/audit/AdminLogView.java, ModerationLogView.java | Safe read results containing IDs/scalars |
| service/interfaces/AuditCommandService.java | Add admin/moderation entries |
| service/interfaces/AuditQueryService.java | Search/read admin/moderation logs |
| entity/AdminLog.java, ModerationLog.java | Designed JPA mappings and append-only service behavior |
| repository/AdminLogRepository.java, ModerationLogRepository.java | Owner-table persistence and query access |
| repository/support/AuditEntityReferences.java, if needed | Hibernate references for approved FK mappings, no foreign-table query |
| mapper/AdminLogMapper.java, ModerationLogMapper.java | MapStruct scalar/view mapping without creating foreign entities |
| service/impl/AuditCommandServiceImpl.java | Validate input, map scalar fields, attach references and request persistence |
| service/impl/AuditQueryServiceImpl.java | Validate filters/page bounds, query owner tables and return DTO pages |
| source/backend/README.md, ARCH-001, ADR-002/003 | Current behavior, caller ownership, dependency/verification status |

No empty implementation or placeholder bean is introduced during Step 1.
Helper classes are created only if the owning implementation needs them.

## Review focus

- Nullable actor/system/AI flags and reason fields must match the approved action/data rules; do not infer new business rules from guessed enum names.
- Avoid MapStruct constructing partial User/Post/etc entities from IDs or triggering cross-module lazy loads to obtain display labels.
- FK lookup/reference attachment must stay in the persistence boundary; no owner repository access or EntityManager in business services.
- Any target hard deletion may conflict with retained audit FKs. Surface the dependency on owner retention policy; do not silently add ON DELETE CASCADE/SET NULL or change schema.
- Query filters operate on recorded IDs/scalars; missing/deleted related business details must not turn DTO mapping into a cross-owner database query.
- Page size, ranges and deterministic ordering must be agreed from the existing FR/contracts in Step 1; broad unbounded reads are not an acceptable default.
- Missing tests are recorded as unverified, never reported as passing based on compilation.

## Step 1 - Contracts, action inventories and validation rules

**Output**

- [x] Reconcile the 12 ModerationActionType and 27 AdminActionType values against CD-M08/CD-M10 and their referenced FR rules.
- [x] Define AdminEntry/ModerationEntry with the approved actor/target IDs, reason, flags and action type; no entity-valued properties.
- [x] Document the action-to-required-target/reason matrix using existing requirements. Distinguish shape validation from caller authorization and database existence checks.
- [x] Define separate admin/moderation query/view DTOs and AuditCommandService/AuditQueryService contracts.
- [x] Reuse PageResponse; settle zero-based paging, a bounded size, time-bound semantics and stable createdAt/id ordering in the reviewable contract. Do not invent extra DB columns.
- [x] Command contract covers adding each log type. Do not promise an atomic combined two-table command or choose transaction propagation for callers.
- [x] Record that the later stakeholder scope supersedes an unconditional same-business-transaction audit requirement in the older architecture text. Preserve other Q&A/FR decisions.

**Review**

Check class names/packages, exact enums, DTO fields/nullability, input rules, query limits and caller responsibilities. Compilation may be used to verify these entity-free contracts; no tests are created or run.

> STOP / SKIP: deliver Step 1 and wait for review. Do not start Step 2 automatically.

## Step 2 - Entity, FK and repository persistence foundation

**Updated scope:** Scalar-only fields and two owner repositories may be implemented now, as explicitly authorized by the stakeholder. FK associations/reference adapter remain deferred under QU-13 and must be added as real owner entities become available. This is not the complete audit schema or writer/query runtime.

**Output**

- [x] Map the scalar subset of AdminLog/admin_logs and ModerationLog/moderation_logs: identity ID, enum-as-string action, text reason, Instant/timestamptz createdAt and system/AI flags.
- [ ] Complete all nullable FK associations from DB-CODE-common incrementally under QU-13.
- [x] Preserve optional admin reason and required moderation reason in scalar column annotations; Step 1 DTOs retain the input rules.
- [ ] Keep relationships lazy where appropriate and avoid cross-module cascade/orphanRemoval. Do not add BaseEntity/soft delete fields absent from the schema.
- [x] Create the two common owner repositories. Keep inherited CRUD internal; no runtime service/API is exposed.
- [ ] Implement any necessary FK-reference adapter in repository.support using reference attachment only, not foreign-table find/query or a caller entity stub. MapStruct must not manufacture partial foreign entities.
- [x] Record deferred FK/backfill and owner hard-deletion risks explicitly in QU-13; no deletion policy is selected.

**Review**

Compare entity annotations against DB/CD field by field and inspect dependencies. Compilation does not verify PostgreSQL FK/schema behavior. No datasource/container/user database is started without a later explicit verification request.

> STOP / SKIP: deliver the scalar-only Step 2 portion for review. Do not claim the FK inventory complete or automatically implement a writer that drops reference IDs.

## Step 3 - Command implementation for adding logs

**Output**

- [x] Implement AuditCommandServiceImpl by constructor injection for the accepted scalar-first stage.
- [x] Align command DTOs with scalar-only persistence, validate scalar inputs, map every accepted field and save through owner repositories.
- [ ] Restore actor/target/context inputs, their validation and reference attachment incrementally under QU-13. No such IDs are accepted/dropped by the scalar command contract.
- [x] Set createdAt from the existing injected UTC Clock and expose immutable command results/DTOs if agreed; do not use system time directly in logic.
- [x] Keep persistence failures observable to the caller; do not swallow exceptions, report fake success or retry automatically.
- [x] Supply only append operations. The caller decides whether and how to combine admin/moderation writes or a business mutation.
- [x] Do not wire any business service, workflow, queue, event listener or audit HTTP endpoint.

**Review**

Trace a representative admin entry, moderation entry and invalid input through the command path. Inspect field/flag/reference mapping and absence of hidden transaction orchestration. Compile only; database behavior remains unverified until tests are requested.

> STOP / SKIP: deliver Step 3 and wait for review.

## Step 4 - Query implementation and DTO pagination

**Output**

- [x] Implement AuditQueryServiceImpl separately from the command service for the scalar stage.
- [x] Build bounded scalar queries for action, system/AI flag and time using common log tables only; QU-13 Query/View DTOs now omit unsupported reference fields rather than receiving/ignoring them.
- [ ] Restore actor/target query fields, ID views and stored-FK predicates when actual reference mappings are added under QU-13.
- [x] Apply stable ordering, validated time bounds/page size and DTO conversion through MapStruct or owner projections.
- [x] Reuse existing PageResponse and common error contracts; do not return entities, unrestricted lazy graphs or raw SQL/provider errors.
- [x] Keep role checks, visibility policy and HTTP routes in administration/calling modules. Do not assume that every internal query caller may read every row.
- [x] Keep indexes unchanged in this step: no SQL/query-plan/runtime evidence was collected to justify additional physical indexes. Pagination is bounded, but deep-page/count/sort cost is unmeasured.

**Review**

Review sample empty/result pages and filter/order semantics from source. Check that DTO mapping does not load foreign table data for names/details. Compile only; do not claim query-plan, load or DB evidence.

> STOP / SKIP: deliver Step 4 and wait for review.

## Step 5 - Source review, documentation and handoff

**Output**

- [x] Review public contracts, four-layer dependency direction, append-only behavior, full FK inventory, DTO exposure and caller-owned transaction/error policy.
- [x] Update ARCH-001 §5.7.7, ADR-002/003 and README. Resolve OPEN-AUDIT-READ with both contracts/implementations in common and record the accepted Command/Query names.
- [x] Replace outdated unconditional audit/business transaction statements with the explicit caller-owned scope; do not implement or silently choose a module transaction policy.
- [x] Document fields, actions, query contract, integration prerequisites and hard-deletion/FK questions that remain open.
- [x] If compilation is possible, run ./gradlew.bat bootJar --offline, inspect the fresh JAR for private/test artifacts and run git diff --check. No full build/test/integrationTest command while the no-test instruction stands.
- [x] Hand off caller authorization, business invocation/transaction/retry/error handling and target retention to the owning modules.
- [x] Report dependency blockers and all runtime verification still missing.

**Review**

Review the final source/documentation diff and packaging evidence. No business integration or API opening is performed automatically.

> STOP / SKIP: wait for overall review. Do not commit/push, start a sixth step or enable deferred integrations.

## Delivery after every step

1. List created/changed files and actual behavior.
2. State checks actually performed and their limits. Do not use compilation as proof of DB/concurrency correctness.
3. Give concrete review targets (contracts, mappings or call path).
4. State ready-for-review / incomplete / blocked and the exact reason.
5. Stop until the stakeholder explicitly requests the next step. Silence or a question is not approval.

## Current status

Steps 1-4 were reviewed. Step 5 source review, packaging inspection and documentation/handoff are ready for overall review in the explicitly authorized scalar-only scope. Command/Query implementations and supported DTO shapes match that scope. All 18 FK associations, actor/target attribution, identity-scoped authorization/integration and full-reference/runtime acceptance remain pending under QU-13. No tests, application/database startup or schema execution were performed.

## Historical Step 1 full-reference contract checkpoint - superseded for scalar commands by QU-13 Step 3

Step 1 adds entity-free contracts only. Exact code files:

- common.enums.AdminActionType and ModerationActionType: the approved 27/12 persisted names.
- common.dto.audit.AdminEntry and ModerationEntry: immutable records with Lombok named builders and shape validation.
- common.dto.audit.AdminLogQuery / ModerationLogQuery and AdminLogView / ModerationLogView.
- common.dto.audit.AuditContracts: package-private common shape/paging checks.
- common.service.interfaces.AuditCommandService and AuditQueryService.

No entity/repository/implementation bean, mapper, controller, transaction propagation or business call is introduced. Both interfaces are in common, so no implementation will depend on an administration-owned contract. Earlier ARCH text requiring all business/audit writes to share a transaction is not this contract: caller modules own invocation timing, transaction composition, retry and error treatment.

### Entry shape and primary-target review matrix

These checks validate the internal request shape; they do not check account roles, allowed AI decisions, target existence/state or business authorization. They must not query owner data. Other nullable reference IDs may provide context. This matrix is the Step 1 implementation proposal for review, derived from action semantics and the existing DB columns.

| Action family | Required primary reference |
| --- | --- |
| PROPOSE_MOD, PROPOSE_ADMIN, DEMOTE_MOD, REVOKE_ADMIN, REVOKE_MOD_ON_BAN (admin only) | targetUserId |
| WARN, REMOVE_AI_WARNING, BAN, UNBAN | targetUserId |
| ACCEPT_PROPOSAL, RESIGN (admin only) | actor is the subject; targetUserId optional but must equal actorId if supplied |
| CHANGE_SWITCH (admin only) | configSwitchId |
| SET_BANNER, EDIT_BANNER, REMOVE_BANNER (admin only) | bannerId |
| ADD_TOPIC, MERGE_TOPIC, DELETE_TOPIC (admin only) | topicId; schema currently records one topic reference, not a source/destination pair |
| CONCLUDE_APPEAL (admin only) | appealId |
| HIDE_CONTENT | exactly one of postId/commentId identifies the hidden object |
| HIDE_GROUP, LOCK_GROUP, UNLOCK_GROUP | groupId |
| CONCLUDE_CASE | reportCaseId |
| DISABLE_TAG, ENABLE_TAG | tagId |
| CHANGE_POST_TOPIC_TAG | postId |

- Every supplied ID must be positive. Other than this and the primary reference, the core does not infer extra required context from a business workflow.
- New human entries require actorId. AI moderation uses byAi=true/actorId=null; system admin entries use bySystem=true/actorId=null.
- FR-M10-14.07 ties the system flag to REVOKE_MOD_ON_BAN; other admin actions use a human actor. The core does not independently decide whether that role change should occur.
- Moderation reason is required/nonblank (CD/DB-M08); admin reason is optional and preserved unchanged. Any module-required admin reason is validated by that module, per FR-M10-14.09.
- Shape failures use existing BusinessException/BAD_REQUEST and safe Vietnamese messages without echoing input values.
- createdAt belongs to future persistence/Clock implementation; entry contracts do not accept caller entities or pre-generate timestamps.
- View actor/target IDs remain nullable as in DB mappings; views do not enforce new-entry actor rules on retained historical rows. No username/name joins are implied.

### Query contract chosen for review

- Lombok builders default to page=0, size=20. Valid size is 1..100; explicit size zero is rejected, not silently normalized. These are initial core query limits, not FR-mandated numbers.
- Validate nonnegative page and a representable JPA integer offset. Deep-page performance remains unmeasured; a bounded page size is not a query-plan guarantee.
- Optional filters are ANDed: actor/action, AI/system flag, recorded target/context IDs and UTC Instant time bounds.
- The time interval is [fromInclusive, toExclusive); either bound may be absent, but two supplied bounds require from < to.
- Results are ordered createdAt DESC then id DESC. No caller-controlled arbitrary entity path or sort property.
- Both page methods return PageResponse<...View>. Positive-ID detail methods return Optional<...View>; missing is distinct from caller permission.
- Administration enforces FR-M10-15 (admin-only admin audit) and FR-M08-17 (moderator own scope and narrow authorized appeal-detail exceptions). Query DTOs themselves grant no permission. Actor username resolution/enrichment uses owner services in the caller.

### Verification and stop

compileJava --offline is used only for Java/Lombok compilation. No test was created or run; no database/provider is started. No runtime audit persistence/query claim follows from this step.

Step 1 implementation is ready for stakeholder review. Step 2 has NOT started and still requires real owner entities/FKs. Wait for explicit continuation after review.

## Historical Step 2 prerequisite check - superseded by QU-13

Step 1 was explicitly reviewed by the stakeholder. The follow-up request to proceed triggered a fresh inspection of production source and DB-CODE-common. Only ConfigSwitch is currently annotated as an entity; all nine other referenced entity types are absent.

| Owner | Required actual entity | Recorded FK columns |
| --- | --- | --- |
| user | User | actor_id, target_user_id (both log tables) |
| post | Post, Comment | post_id, comment_id (both) |
| group | Group | group_id (both) |
| topic | Tag | tag_id (both) |
| topic | Topic | topic_id (admin_logs) |
| administration | ReportCase | report_case_id (both) |
| administration | Appeal, Banner | appeal_id, banner_id (admin_logs) |
| common | ConfigSwitch - already present | config_switch_id (admin_logs) |

The dependency gate is not satisfied. No audit entity/repository/reference adapter was created; no schema, FK or source contract was changed to bypass the gate. Creating real owner entity models is separate work; an ID-only replacement, empty entity stub or partial audit schema is not this plan.

Step 2 is NOT complete. Steps 3-5 have not started. No compile/build/test/database operation was needed for this read-only prerequisite check.

## Step 2 scalar-only implementation checkpoint - ready for review

The stakeholder explicitly requested non-FK attributes first and a convention to add audit references during each owner entity's implementation. This later instruction supersedes the prior dependency stop for the scalar subset only.

- AdminLog/admin_logs: identity Long id, AdminActionType as varchar(30), optional text reason, required Instant/timestamptz createdAt and required is_by_system.
- ModerationLog/moderation_logs: identity Long id, ModerationActionType as varchar(30), required text reason, required Instant/timestamptz createdAt and required is_by_ai.
- Both use protected JPA constructors, selective Lombok getters, Hibernate @Immutable and non-updatable scalar columns. No public scalar-only creation API or edit/delete service exists.
- AdminLogRepository / ModerationLogRepository are internal JpaRepository owner boundaries. Their existence is not a working complete audit service.
- No FK column/association is mapped now. No owner entity stub, reference adapter, migration script, BaseEntity or soft-delete metadata was created.
- QU-13 in data-model/conventions.md records all 18 relations and the required per-owner completion checklist, including deferred config_switch_id even though ConfigSwitch exists. The coding-phase entry instructions link to this convention so future entity work must consult it.
- Existing rows will not automatically acquire historical reference values when Hibernate adds nullable FK columns later. Backfill needs known source data and an explicitly reviewed approach; never invent IDs.
- Calling modules still own transaction/invocation/failure policy. No command/query implementation may report success while silently dropping its actor/target inputs.
- Only compileJava --offline and source/format inspection are appropriate here; no tests/application start/DB/schema execution are performed.

Scope ready for review: scalar fields and repository foundations. Full FK mapping and runtime audit behavior remain incomplete. Stop before Step 3.

## Step 3 scalar Command checkpoint - ready for review

**Important staged contract adjustment:** The original Step 1 command DTOs required actor/target IDs for every valid entry, while Step 2 intentionally has no columns for those IDs. Receiving them and saving only scalars would discard accepted data; an implementation rejecting every valid entry would be a nonfunctional placeholder. The implementation therefore aligns AdminEntry/ModerationEntry with the scalar-first scope instead. This is a source-level change to the reviewed DTO shape and is explicitly included in the Step 3 review. There are no production business callers of the original contracts.

- AdminEntry now accepts AdminActionType, optional verbatim reason and bySystem. ModerationEntry accepts ModerationActionType, required nonblank verbatim reason and byAi.
- Actor/target/context fields and their full-action target validation are deferred, not ignored during mapping. The historical Step 1 matrix remains the restoration checklist; it is not currently enforced against absent fields.
- Query DTOs/views still describe the eventual full read contract. No query implementation exists; it must not silently apply nonexistent FK filters.
- AdminLog/ModerationLog gain scalar creation constructors with required action/time and reason/flag invariants. Hibernate protected constructors/getters/@Immutable remain; no update/delete service is introduced.
- AdminLogMapper / ModerationLogMapper use MapStruct constructor mapping with unmappedSourcePolicy=ERROR and unmappedTargetPolicy=ERROR. Generated source was inspected to confirm action, reason, createdAt and flag all reach the constructor.
- AuditCommandServiceImpl uses injected Clock and owner repositories. It adds no service-level @Transactional, REQUIRES_NEW, event listener, @Async, retry, catch-and-ignore or combined two-log atomic operation.
- Repository save uses standard Spring Data persistence behavior. It can join a caller's transaction; returning from save does not commit an outer transaction. Invocation timing/transaction/failure handling stays with the caller.
- These rows are intentionally partial scalar snapshots, not attributable production audit history. No actor or business target can be reconstructed for old rows merely by adding FK columns later.
- QU-13 now requires DTO fields/validation and constructor/reference/mapper/query work to accompany each deferred association. Never restore a field with an ignored mapping just to make compilation pass.
- compileJava --offline succeeded. No tests were created or run and no application/database/schema/provider was started.

Review: inspect the DTO shape change, entity creation constructors, strict generated mappings, Clock use and failure propagation. Stop before Step 4.

## Step 4 scalar Query checkpoint - ready for review

The Query/View DTO shapes are explicitly aligned with the scalar-only QU-13 schema, following the reviewed Command-stage approach. There are no actor/target inputs to silently omit or placeholder-null reference fields to misrepresent available data.

- AuditQueryServiceImpl is a separate injected Spring service. Page methods return PageResponse<AdminLogView/ModerationLogView>; detail methods validate positive IDs and return Optional.empty when absent.
- AdminLogQuery / ModerationLogQuery accept optional actionType, bySystem/byAi, fromInclusive/toExclusive and page/size only. Their named builders retain page=0/size=20; accepted sizes remain 1..100 and offset must fit the JPA supported integer range.
- The time interval is [fromInclusive,toExclusive). Present filters are ANDed. A Boolean false is applied just like true; only null removes that predicate.
- Owner repositories implement JpaSpecificationExecutor. AuditLogSpecifications builds predicates over actionType, createdAt and the internal boolean property only. No joins, dynamic user-supplied property names, owner-table bypass or EntityManager in the service.
- Ordering is fixed createdAt DESC, id DESC. Existing PageResponse maps metadata and creates an immutable items list. No unpaged list method was added.
- MapStruct read methods map exactly the five stored scalars; no actor/name enrichment is attempted. Generated read source was inspected.
- No new index/DDL is added here. Bounded size and deterministic ordering are not evidence of an efficient count/deep-page/sort plan.
- The caller owns authorization. The current scalar data cannot establish moderator-own or appeal-specific access under FR-M08-17; no such production route is opened or claimed working.
- QU-13 now explicitly requires restoring query inputs, ID view fields and associated predicates together with each added FK. Original full-reference Step 1 shapes are historical restoration targets, not current supported APIs.
- compileJava --offline succeeded. No tests, application start, SQL/schema execution, DB/provider or load/query-plan verification was performed.

Review: inspect the Query/View shape change, four optional predicates (including false flags and time endpoints), fixed sort/page metadata, Optional detail contract and absence of cross-owner data access. Stop before Step 5.

## Step 5 scalar handoff - ready for overall review

This checkpoint closes the reviewed scalar implementation sequence, not the deferred full-FK audit scope or runtime acceptance. Step 2/3/4 reference-mapping items remain unchecked.

- Independent read-only final source review found no actionable defect within the approved scalar-only scope. It checked source and generated MapStruct mapping, fields/nullability, predicates including false and [from,to), page/sort/metadata, immutable insertion model and caller-owned policy. No code was executed by the reviewer.
- ./gradlew.bat bootJar --offline succeeded. Executed tasks were compileJava/processResources/classes (up-to-date), resolveMainClassName and bootJar. No test tasks were invoked.
- Fresh ishare-backend-0.0.1-SNAPSHOT.jar inspection: 0 private-env entries, 0 test/fixture/probe classes, 0 test-scope libraries; both AuditCommandServiceImpl and AuditQueryServiceImpl are packaged.
- git check-ignore confirms .env, src/test and src/integrationTest remain local. Production common still exposes only the existing public-config controller; no audit endpoint/principal or business hook was added.
- ARCH-001 v0.10, ADR-002/003 and README now describe real scalar code and the unresolved full audit scope. OPEN-AUDIT-READ is resolved: both interfaces/implementations belong to common, administration owns authorization/routes.
- Removed outdated global audit-same-business-transaction/both-atomic implications. Calling modules own invocation/timing/transaction/retry/failure policy; other required business-write rules remain unchanged.
- QU-13's full 18-relation checklist remains authoritative when implementing the real owner entities. Restore associated command/query/view inputs, shape rules, reference attachment and strict mappings/predicates together. Do not invent backfill for prior scalar rows or expose Mod-own/appeal routes without identity data.
- Documentation/source/format inspection is not database or behavior testing. No tests were created/modified/run, full build/integrationTest, backend/DB/schema/provider startup, query-plan/load benchmark, commit or push occurred.
- Runtime insertion, enum/Instant SQL mapping, filtering/paging/detail edge cases, transaction interactions, actual Hibernate/FK schema and performance remain unverified pending explicit verification requests.

Review scope: source/packaging and updated architecture/handoff. Stop for overall stakeholder review; no automatic sixth step or deferred business integration.
