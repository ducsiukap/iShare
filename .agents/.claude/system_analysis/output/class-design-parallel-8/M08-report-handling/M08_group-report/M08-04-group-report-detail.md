<!-- [Vietnamese Doc] Chi tiết triển khai — biến thể vụ báo cáo nhóm. Bản nháp. -->

# M08-04 — Xử lý vụ báo cáo nhóm: chi tiết triển khai

| Mục | Nội dung |
|---|---|
| Biến thể | Vụ có `targetType = GROUP`. Đích là G81, Owner là Bình (USER, khác người xử lý). |
| Actor | Mod (ACT-008), Admin (ACT-007) |
| Kích hoạt | Chọn vụ về nhóm từ hàng chờ (SC-004 E11.1) |
| Phạm vi | Hàng chờ, chi tiết, nhận giữ, Ẩn nhóm, Khóa nhóm, Cảnh cáo hoặc Ban Owner, Kết luận. Mở khóa nhóm (SC-015) ngoài phạm vi. |
| Kết quả | Vụ RESOLVED. Owner nhận chi tiết khi Có xử lý; không có đường khiếu nại cho Ẩn, Khóa nhóm; có đường khiếu nại khi Owner bị cảnh cáo hoặc ban. |
| Baseline | FR-M08 v1.7, US-M08 (Chờ duyệt), SC-M08 v1.5 (Đang soạn), CD-M11 v1.0, ARCH-001 v0.5 |

[Chi tiết dùng chung](../M08_common/M08-00-common-detail.md) · [Phân tích và thiết kế tĩnh](M08-04-group-report-analysis-design.md) · [Report](M08-04-group-report.md)

## Yêu cầu và hợp đồng thiết kế

| SC nhánh | Yêu cầu | Thao tác | HTTP |
|---|---|---|---|
| SC-004 E11.1–E11.4 | FR-02, FR-03, FR-04.10 | A01–A03 | `GET`, `GET /{id}`, `POST …/claim` |
| SC-004 E11.5–E11.6, SC-013 M | FR-18.01/02/03 | A08 HIDE | `POST …/group-moderation` |
| SC-004 E12.5–E12.6, E27.5–E27.6, SC-014 M | FR-18.04/05/06, BR-M11-28 | A08 LOCK | `POST …/group-moderation` |
| SC-013 E1 | FR-18.08 | A08 HIDE trên nhóm LOCKED | `200` |
| SC-013 E2, SC-014 E1 | FR-18.09 | A08 bị từ chối | `409 CONFLICT` |
| SC-004 E27.7–E27.8, SC-008 E6 | FR-10.01, BR-50 | A06 với Owner | `POST …/warnings` |
| SC-010 E12 | FR-14.01, FR-M11-11.01/05/07 | A07 với Owner, rồi chuyển Owner | `POST …/bans` |
| SC-004 E11.7–E11.8, E12.7–E12.8, E27.9–E27.10, SC-005 E5 | FR-05, FR-18.11 | A09 | `POST …/conclude` |

**Sơ đồ lớp client.** Dùng [sơ đồ chung](../M08_common/M08-00-common-detail.md#lớp-client-dùng-chung). `CaseTargetPreview.outGroup: GroupCard`, `CaseActionPanel.subGroupAction`.

![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)

**Sơ đồ lớp server hợp nhất.** `ModReportController.moderateGroup` gọi thẳng `CaseResolutionService.moderateGroupInCase`, vì lệnh chỉ chạm `group` và không có hiệu ứng điểm hay thông báo.

```mermaid
classDiagram
    direction TB
    class ModReportController {
        <<controller>>
        -reportQueueService: ReportQueueService
        -caseResolutionService: CaseResolutionService
        +queue(targetType: ReportTargetType, page: int, size: int) PageResponse~CaseRow~
        +getCase(caseId: long) CaseView
        +claim(caseId: long) ClaimResult
        +moderateGroup(caseId: long, request: GroupModerationRequest) MeasureResult
    }
    class ModerationWorkflowController {
        <<controller>>
        -moderationWorkflowService: ModerationWorkflowService
        +warn(caseId: long, request: WarnRequest) WarningResult
        +ban(caseId: long, request: BanRequest) BanResult
        +conclude(caseId: long, request: ConcludeRequest) ConclusionResult
    }
    class ModerationWorkflowService {
        <<interface>>
        +warn(actor: CurrentUser, caseId: long, userId: long, reason: String) WarningResult
        +ban(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanResult
        +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) ConclusionResult
    }
    class ReportQueueService {
        <<interface>>
        +queue(actor: CurrentUser, filter: QueueFilter, page: int, size: int) PageResponse~CaseRow~
        +getCase(actor: CurrentUser, caseId: long) CaseView
        +claim(actor: CurrentUser, caseId: long) ClaimResult
    }
    class CaseResolutionService {
        <<interface>>
        +moderateGroupInCase(actor: CurrentUser, caseId: long, action: GroupAction, reason: String) MeasureResult
        +warnInCase(actor: CurrentUser, caseId: long, userId: long, reason: String) WarnCaseOutcome
        +banInCase(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanOutcome
        +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) ConclusionOutcome
    }
    class SanctionService {
        <<interface>>
        +warn(actor: CurrentUser, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long) WarnOutcome
        +ban(actor: CurrentUser, userId: long, reportCase: ReportCase, kind: BanCommandKind, reason: String) BanOutcome
    }
    class ModerationWorkflowServiceImpl {
        <<service>>
        -transactionTemplate: TransactionTemplate
        -caseResolutionService: CaseResolutionService
        -notificationService: NotificationService
        -emailQueueService: EmailQueueService
        -ownerSuccessionService: OwnerSuccessionService
        +warn(actor: CurrentUser, caseId: long, userId: long, reason: String) WarningResult
        +ban(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanResult
        +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) ConclusionResult
    }
    class ReportQueueServiceImpl {
        <<service>>
        -warningRepository: WarningRepository
        -auditService: AuditService
        -clock: Clock
        -reportCaseRepository: ReportCaseRepository
        -reportRepository: ReportRepository
        -reportTargetResolver: ReportTargetResolver
        -caseAccessPolicy: CaseAccessPolicy
        -falseReportMetric: FalseReportMetric
        -userQueryService: UserQueryService
        -banRepository: BanRepository
        -groupQueryService: GroupQueryService
        +queue(actor: CurrentUser, filter: QueueFilter, page: int, size: int) PageResponse~CaseRow~
        +getCase(actor: CurrentUser, caseId: long) CaseView
        +claim(actor: CurrentUser, caseId: long) ClaimResult
    }
    class CaseResolutionServiceImpl {
        <<service>>
        -clock: Clock
        -reportCaseRepository: ReportCaseRepository
        -reportRepository: ReportRepository
        -warningRepository: WarningRepository
        -banRepository: BanRepository
        -reportTargetResolver: ReportTargetResolver
        -caseAccessPolicy: CaseAccessPolicy
        -sanctionService: SanctionService
        -auditService: AuditService
        -groupQueryService: GroupQueryService
        -groupService: GroupService
        +moderateGroupInCase(actor: CurrentUser, caseId: long, action: GroupAction, reason: String) MeasureResult
        +warnInCase(actor: CurrentUser, caseId: long, userId: long, reason: String) WarnCaseOutcome
        +banInCase(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanOutcome
        +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) ConclusionOutcome
    }
    class SanctionServiceImpl {
        <<service>>
        -clock: Clock
        -userQueryService: UserQueryService
        -accountService: AccountService
        -warningRepository: WarningRepository
        -banRepository: BanRepository
        -sanctionPolicy: SanctionPolicy
        -auditService: AuditService
        +warn(actor: CurrentUser, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long) WarnOutcome
        +ban(actor: CurrentUser, userId: long, reportCase: ReportCase, kind: BanCommandKind, reason: String) BanOutcome
    }
    class ReportTargetResolver {
        <<service>>
        -userQueryService: UserQueryService
        -groupQueryService: GroupQueryService
        +resolve(reportCase: ReportCase) ReportSubject
        +resolveAll(rows: List~CaseQueueRow~) Map
    }
    class CaseAccessPolicy {
        <<service>>
        +canSee(actor: CurrentUser, subject: ReportSubject) boolean
    }
    class FalseReportMetric {
        <<service>>
        -reportRepository: ReportRepository
        +concentration(reporterId: long, targetType: ReportTargetType, targetId: long, now: Instant) Double
    }
    class SanctionPolicy {
        <<service>>
        -HEAVY_THRESHOLD: int = 5
        -LIGHT_PROBATION: Duration = 7d
        -MEDIUM_PROBATION: Duration = 10d
        -HEAVY_PROBATION: Duration = 15d
        -FIRST_BAN_TERM: Duration = 30d
        -SECOND_BAN_TERM: Duration = 90d
        +levelFor(warningCount: int) WarningLevel
        +probationFor(level: WarningLevel) Duration
        +nextBanTerm(previousBans: int) BanTerm
        +decay(warningCount: int, probationEndsAt: Instant, now: Instant) WarningSnapshot
        +isAtCeiling(warningCount: int) boolean
    }
    class WarningStatusView {
        <<record M01>>
        +int count
        +WarningLevel level
        +Instant? probationEndsAt
    }
    class ReportCaseRepository {
        <<repository>>
        +findOpenQueueRows(targetType: ReportTargetType) List~CaseQueueRow~
        +findDetailById(caseId: long) Optional~ReportCase~
        +findByIdForUpdate(caseId: long) Optional~ReportCase~
        +findResolvedByTarget(targetType: ReportTargetType, targetId: long) List~ReportCase~
    }
    class ReportRepository {
        <<repository>>
        +findUserReporterIds(caseId: long) List~Long~
        +countDismissedByReporterAndTarget(reporterId: long, targetType: ReportTargetType, targetId: long, since: Instant) long
        +countResolvedByReporter(reporterId: long, since: Instant) long
    }
    class WarningRepository {
        <<repository>>
        +save(warning: Warning) Warning
        +findByReportCaseId(caseId: long) List~Warning~
        +findCaseIdsHavingWarning(caseIds: Collection~Long~) Set~Long~
    }
    class BanRepository {
        <<repository>>
        +existsByBannedUserIdAndStatus(userId: long, status: BanStatus) boolean
        +countByBannedUserIdAndStatusIn(userId: long, statuses: List~BanStatus~) long
        +save(ban: Ban) Ban
        +findByReportCaseId(caseId: long) List~Ban~
        +findCaseIdsHavingBan(caseIds: Collection~Long~) Set~Long~
    }
    class ReportCase {
        <<entity>>
        -Long id
        -ReportTargetType targetType
        -ReportStatus status
        -Instant openedAt
        -boolean isBanRequest
        -Instant? lastHolderActionAt
        -ReportConclusion? conclusion
        -String? conclusionReason
        -Instant? concludedAt
        -Long? groupId
        -Long? holderId
        -Long? concludedById
        +claim(actorId: long, now: Instant) void
        +requireHeldBy(actorId: long, now: Instant) void
        +touch(now: Instant) void
        +markBanRequest() void
        +resolve(actorId: long, conclusion: ReportConclusion, reason: String, now: Instant) void
        +targetId() long
    }
    class Report {
        <<entity>>
        -Long id
        -ReportReason reason
        -String? description
        -boolean isAiCreated
        -Double? scanScore
        -Instant reportedAt
        -Long? reporterId
    }
    class ReportEvidence {
        <<entity>>
        -Long id
        -String image
    }
    class Warning {
        -Role targetRole
        <<entity>>
        -Long id
        -String reason
        -Instant issuedAt
        -boolean isIssuedByAi
        -WarningStatus status
        -WarningLevel levelAfter
        -Long warnedUserId
        -Long? issuedById
        +issuedByStaff(issuerId: long, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long, levelAfter: WarningLevel, targetRole: Role, now: Instant)$ Warning
    }
    class Ban {
        -Role targetRole
        <<entity>>
        -Long id
        -BanKind kind
        -Integer? duration
        -Instant startedAt
        -String reason
        -BanStatus status
        -Long bannedUserId
        -Long bannedById
        +issue(kind: BanKind, durationDays: Integer, reason: String, reportCase: ReportCase, bannedUserId: long, bannedById: long, targetRole: Role, now: Instant)$ Ban
        +endsAt() Instant
    }
    class GroupQueryService {
        <<interface M11>>
        +findGroup(groupId: long) Optional~GroupRef~
        +findGroups(groupIds: Collection~Long~) Map
    }
    class GroupService {
        <<interface M11>>
        +applyModeration(groupId: long, state: GroupModState, actorId: long, reason: String) void
    }
    class UserQueryService {
        <<interface M01>>
        +findSummary(userId: long) Optional~UserSummary~
        +findSummaries(userIds: Collection~Long~) Map
        +getRestriction(userId: long) UserRestriction
    }
    class AccountService {
        <<interface M01>>
        +getWarningStatusForUpdate(userId: long) WarningStatusView
        +applyWarningStatus(userId: long, warningCount: int, probationEndsAt: Instant) void
        +changeStatus(userId: long, status: AccountStatus, reason: String, banEndsAt: Instant) void
        +changeRole(userId: long, role: UserRole) void
    }
    class AuditService {
        <<interface common>>
        +moderation(entry: ModerationEntry) void
        +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        +admin(entry: AdminEntry) void
        +findByCase(caseId: long) List~ModerationEntry~
        +findCaseIdsHavingContentOrGroupMeasure(caseIds: Collection~Long~) Set~Long~
    }
    class NotificationService {
        <<interface M07>>
        +notify(recipientId: long, type: NotificationEventType, refs: NotificationRefs) void
    }
    class EmailQueueService {
        <<interface M07>>
        +enqueue(userId: long, type: EmailEventType, appealLink: String) void
    }
    class OwnerSuccessionService {
        <<interface M11>>
        +handleOwnerUnavailable(userId: long) void
    }
    note for ReportTargetResolver "GROUP: Owner hiện tại"
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    ReportQueueService <|.. ReportQueueServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    SanctionService <|.. SanctionServiceImpl
    ModReportController ..> ReportQueueService
    ModerationWorkflowController ..> ModerationWorkflowService
    ModerationWorkflowServiceImpl ..> CaseResolutionService : TransactionTemplate
    ModerationWorkflowServiceImpl ..> NotificationService
    ModerationWorkflowServiceImpl ..> EmailQueueService
    ModerationWorkflowServiceImpl ..> OwnerSuccessionService
    ReportQueueServiceImpl ..> ReportCaseRepository
    ReportQueueServiceImpl ..> WarningRepository : hasMeasures
    ReportQueueServiceImpl ..> AuditService : hasMeasures, actionLog
    ReportQueueServiceImpl ..> ReportRepository
    ReportQueueServiceImpl ..> ReportTargetResolver
    ReportQueueServiceImpl ..> CaseAccessPolicy
    ReportQueueServiceImpl ..> FalseReportMetric
    ReportQueueServiceImpl ..> UserQueryService
    ReportQueueServiceImpl ..> BanRepository
    CaseResolutionServiceImpl ..> ReportCaseRepository
    CaseResolutionServiceImpl ..> ReportRepository
    CaseResolutionServiceImpl ..> WarningRepository
    CaseResolutionServiceImpl ..> BanRepository
    CaseResolutionServiceImpl ..> ReportTargetResolver
    CaseResolutionServiceImpl ..> CaseAccessPolicy
    CaseResolutionServiceImpl ..> SanctionService
    CaseResolutionServiceImpl ..> AuditService
    SanctionServiceImpl ..> UserQueryService
    SanctionServiceImpl ..> AccountService
    SanctionServiceImpl ..> WarningRepository
    SanctionServiceImpl ..> BanRepository
    SanctionServiceImpl ..> SanctionPolicy : levelFor, probationFor, decay, nextBanTerm
    AccountService ..> WarningStatusView
    SanctionServiceImpl ..> AuditService
    FalseReportMetric ..> ReportRepository
    ReportTargetResolver ..> UserQueryService
    ReportCaseRepository ..> ReportCase
    ReportRepository ..> Report
    WarningRepository ..> Warning
    BanRepository ..> Ban
    ReportCase "1" o-- "1..*" Report : reports
    Report "1" o-- "0..3" ReportEvidence : evidences
    Warning "0..*" --> "0..1" ReportCase : reportCase
    Ban "0..*" --> "1" ReportCase : reportCase
    ModReportController ..> CaseResolutionService : moderateGroup
    ReportTargetResolver ..> GroupQueryService
    ReportQueueServiceImpl ..> GroupQueryService
    CaseResolutionServiceImpl ..> GroupQueryService
    CaseResolutionServiceImpl ..> GroupService
```

![Sơ đồ lớp server biến thể nhóm](diagrams/M08-04-server-classes.svg)

**Payload.**

```http
POST /api/v1/mod/reports/81/group-moderation
Content-Type: application/json

{ "action": "LOCK", "reason": "Vi phạm đã xác định" }
```

```json
{ "caseId": 81, "measure": "LOCK_GROUP", "targetState": "LOCKED", "banRequestMarked": false, "expiresAt": "2026-11-09T03:30:00Z" }
```

Phần `target` của `CaseView`:

```json
{ "kind": "GROUP", "groupId": 81, "name": "G81", "privacy": "PUBLIC", "modState": "NORMAL", "ownerId": 501 }
```

## Thực thi theo thứ tự gọi

### A02 — Đích nhóm

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ReportTargetResolver.resolve(k)` | `groupQueryService.findGroup(k.groupId)` rồi `userQueryService.findSummary(group.ownerId)` | Owner hiện tại theo M11 | `ReportSubject(GROUP, groupId, ownerId, role, null, null)` |
| 2 `CaseAccessPolicy.canSee` | — | Đích GROUP áp cùng quy tắc tự nhắm qua Owner theo H43 (§5.15.1). Owner là Mod vẫn chỉ Admin xử lý chế tài Owner (BR-46, áp ở `SanctionService`). | — |
| 3 `allowedActions` | — | `groupActions`: NORMAL → `[HIDE, LOCK]`, LOCKED → `[HIDE]`, HIDDEN → `[]`. `warnSubjects` gồm Owner và người báo cáo. | `CaseView` |

### A08 — Ẩn nhóm hoặc Khóa nhóm (SC-013, SC-014, SC-004 E11, E12)

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModReportController.moderateGroup` | `@Valid GroupModerationRequest(action, reason)` → `caseResolutionService.moderateGroupInCase(actor, caseId, action, reason)` | `reason` trống → `400` | — |
| 2 `CaseResolutionServiceImpl.moderateGroupInCase` (`@Transactional`) | S4: `findByIdForUpdate`, `canSee`, `requireHeldBy` | `CASE_ALREADY_CONCLUDED`, `CONFLICT` → `409` | — |
| 3 | `k.targetType` | Khác GROUP → `CONFLICT` | — |
| 4 | `groupQueryService.findGroup(k.groupId)` | HIDDEN → `CONFLICT`. `LOCK` khi LOCKED → `CONFLICT`. | — |
| 5 | `groupService.applyModeration(groupId, HIDE ? HIDDEN : LOCKED, actor.id, reason)` | M11 ghi `groups.mod_state`. Ẩn: không ai thấy nhóm và nội dung, không có bỏ ẩn. Khóa: chặn theo BR-M11-28, vẫn đọc theo quyền cũ. | Update `groups` |
| 6 | `auditService.moderation(HIDE_GROUP \| LOCK_GROUP, group, targetUser = ownerId, case)` hoặc `both` | — | Insert `moderation_logs` |
| 7 | `k.touch(now)` | Không tự cảnh cáo hay ban Owner, không đóng vụ | Commit → `200 MeasureResult` |

### A07 — Ban Owner và chuyển Owner (SC-010 E12)

Theo S6 chung với `userId = ownerId`. Sau `SanctionService.ban`, workflow gọi `ownerSuccessionService.handleOwnerUnavailable(ownerId)` trong cùng giao dịch. M11 chuyển Owner cho Group Mod lâu năm nhất (tính từ lần bổ nhiệm gần nhất), không có thì Member vào sớm nhất, nếu chỉ có Owner thì xóa mềm nhóm. Owner cũ thành Member. Owner mới nhận thông báo do M11/M07 xử lý. Các bước này vẫn chạy khi nhóm đang khóa (RULE-M08-006).

**GAP-SC-M08-006.** Lệnh ban Owner và bước kế nhiệm thuộc M11 vẫn commit. Khi người đứng tên nhóm đã đổi hoặc nhóm bị xóa mềm, SC chưa xác định ai được nhận thông báo kết luận. Đường chính dưới đây giả định cùng Owner từ khi nhận tới kết luận; ca đổi Owner cần chốt riêng.

### A09 — Kết luận vụ nhóm

Theo S7. `MeasureSummary.groupHidden`, `groupLocked` lấy từ nhật ký vụ, không tạo `appealable`. Cảnh cáo hoặc ban của Owner trong vụ tạo `appealable = true` (FR-05.11, FR-18.11).

## Biểu đồ

### Tuần tự client

Ở bước áp biện pháp, `mode = GROUP` dùng `moderateCaseGroup`.

![Tuần tự client mở vụ và nhận xử lý](../M08_common/diagrams/M08-00-fe-open-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModReportsPage` — `Mở /mod/reports`
2. `ModReportsPage` → `AdministrationApi` — `getReportCases(filter, page)`
3. `AdministrationApi` → `SharedApi` — `apiFetch('/mod/reports', query)`
4. `SharedApi` → `Server` — `GET /api/v1/mod/reports`
5. `Server` → `SharedApi` — `200 PageResponse(CaseRow)`
6. `SharedApi` → `AdministrationApi` — `PageResponse of CaseRow`
7. `AdministrationApi` → `ModReportsPage` — `setQueueData(rows, page, total)`
8. `Mod/Admin` → `ModReportsPage` — `Chọn một vụ`
9. `ModReportsPage` → `ModReportCasePage` — `Điều hướng /mod/reports/:id`
10. `ModReportCasePage` → `AdministrationApi` — `getReportCase(caseId)`
11. `AdministrationApi` → `SharedApi` — `apiFetch('/mod/reports/' + caseId)`
12. `SharedApi` → `Server` — `GET /api/v1/mod/reports/{caseId}`
13. `Server` → `SharedApi` — `CaseView` · Nhánh `200`
14. `SharedApi` → `AdministrationApi` — `CaseView`
15. `AdministrationApi` → `ModReportCasePage` — `CaseView`
   - Ngữ cảnh: `Dựng đích, báo cáo, lịch sử, mức cảnh cáo, nút theo allowedActions`
16. `Server` → `SharedApi` — `ApiError` · Nhánh `404 NOT_FOUND`
17. `SharedApi` → `AdministrationApi` — `ApiError`
18. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `SCR-SHARED-04 (not-found)`
19. `ModReportCasePage` → `ModReportCasePage` — `renderNotFoundOrReadOnly(view), khóa thao tác ghi` · Nhánh `Detail ngoài phạm vi, đã kết luận hoặc người khác đang giữ`
20. `Mod/Admin` → `CaseActionPanel` — `Nhấn Nhận xử lý`
21. `CaseActionPanel` → `ModReportCasePage` — `onClaim()`
22. `ModReportCasePage` → `AdministrationApi` — `claimCase(caseId)`
23. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST)`
24. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/claim`
25. `Server` → `SharedApi` — `ClaimResult` · Nhánh `200`
26. `SharedApi` → `AdministrationApi` — `ClaimResult`
27. `AdministrationApi` → `ModReportCasePage` — `ClaimResult`
   - Ngữ cảnh: `Invalidate vụ và hàng chờ, hiện người giữ và expiresAt`
28. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_HELD_BY_OTHER`
29. `SharedApi` → `AdministrationApi` — `ApiError`
30. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `InlineAlert người khác đang giữ, tải lại vụ`
31. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_ALREADY_CONCLUDED`
32. `SharedApi` → `AdministrationApi` — `ApiError`
33. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ ở chế độ chỉ xem`

<!-- sequence-steps:end -->

![Tuần tự client áp một biện pháp](../M08_common/diagrams/M08-00-fe-measure-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Chọn biện pháp`
2. `CaseActionPanel` → `ModReportCasePage` — `onOpen(mode)`
3. `ModReportCasePage` → `CaseDecisionDialog` — `Mở với mode, subjects`
4. `Mod/Admin` → `CaseDecisionDialog` — `Chọn lựa chọn, người nhận, nhập lý do`
5. `Mod/Admin` → `CaseDecisionDialog` — `Nhấn Xác nhận`
6. `CaseDecisionDialog` → `ModReportCasePage` — `onConfirm(draft)`
7. `ModReportCasePage` → `AdministrationApi` — `hàm theo mode (caseId, draft)`
   - Ngữ cảnh: `submitting = true, khóa CaseActionPanel`
8. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST, body)`
9. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/(measure)`
10. `Server` → `SharedApi` — `Kết quả biện pháp và expiresAt` · Nhánh `200 hoặc 201`
11. `SharedApi` → `AdministrationApi` — `Kết quả biện pháp và expiresAt`
12. `AdministrationApi` → `ModReportCasePage` — `Kết quả biện pháp và expiresAt`
   - Ngữ cảnh: `Đóng hộp thoại, InlineAlert thành công, invalidate vụ`
13. `Server` → `SharedApi` — `errors[]` · Nhánh `400 VALIDATION_FAILED`
14. `SharedApi` → `AdministrationApi` — `ApiError`
15. `AdministrationApi` → `ModReportCasePage` — `ApiError`
16. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ draft, hiện lỗi dưới ô`
17. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CONFLICT`
18. `SharedApi` → `AdministrationApi` — `ApiError`
19. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Đóng hộp thoại, tải lại vụ, hiện nút Nhận xử lý`
20. `Server` → `SharedApi` — `ApiError banRequestMarked` · Nhánh `409 BAN_REQUIRED`
21. `SharedApi` → `AdministrationApi` — `ApiError banRequestMarked`
22. `AdministrationApi` → `ModReportCasePage` — `ApiError banRequestMarked`
   - Ngữ cảnh: `Đóng hộp cảnh cáo, tải lại vụ, mở bước Ban cho subject khi banRequestMarked=true`
23. `Server` → `SharedApi` — `ApiError` · Nhánh `409 hoặc 403 lỗi khác của biện pháp`
24. `SharedApi` → `AdministrationApi` — `ApiError`
25. `AdministrationApi` → `ModReportCasePage` — `ApiError`
26. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ hộp thoại, hiện lỗi theo code, tải lại vụ`
   - Ngữ cảnh kết thúc: `submitting = false`

<!-- sequence-steps:end -->

![Tuần tự client kết luận vụ](../M08_common/diagrams/M08-00-fe-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Nhấn Kết luận`
2. `CaseActionPanel` → `ModReportCasePage` — `onOpen(CONCLUDE)`
3. `ModReportCasePage` → `CaseDecisionDialog` — `Mở hộp thoại kết luận`
4. `Mod/Admin` → `CaseDecisionDialog` — `Chọn Có xử lý hoặc Bác bỏ, nhập lý do`
   - Ngữ cảnh: `Có xử lý bị tắt khi allowedActions.canConcludeActionTaken = false`
5. `CaseDecisionDialog` → `ModReportCasePage` — `onConfirm(draft)`
6. `ModReportCasePage` → `AdministrationApi` — `concludeCase(caseId, choice, reason)`
7. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST, body)`
8. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/conclude`
9. `Server` → `SharedApi` — `ConclusionResult` · Nhánh `200`
10. `SharedApi` → `AdministrationApi` — `ConclusionResult`
11. `AdministrationApi` → `ModReportCasePage` — `ConclusionResult`
   - Ngữ cảnh: `Invalidate vụ và hàng chờ, toast đã kết luận, về /mod/reports`
12. `Server` → `SharedApi` — `errors[]` · Nhánh `400 VALIDATION_FAILED`
13. `SharedApi` → `AdministrationApi` — `ApiError`
14. `AdministrationApi` → `ModReportCasePage` — `ApiError`
15. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Hiện lỗi thiếu lý do, vụ vẫn Mở`
16. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CONFLICT`
17. `SharedApi` → `AdministrationApi` — `ApiError`
18. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ, hiện nút Nhận xử lý`
19. `Server` → `SharedApi` — `ApiError` · Nhánh `409 BAN_REQUEST_PENDING`
20. `SharedApi` → `AdministrationApi` — `ApiError`
21. `AdministrationApi` → `ModReportCasePage` — `ApiError`
22. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ hộp thoại và lý do, gợi ý Ban trước hoặc chọn Bác bỏ`
23. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_ALREADY_CONCLUDED`
24. `SharedApi` → `AdministrationApi` — `ApiError`
25. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ ở chế độ chỉ xem`

<!-- sequence-steps:end -->

### Tuần tự server

![Tuần tự server hàng chờ và chi tiết vụ](../M08_common/diagrams/M08-00-be-queue-detail-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `queue(actor, filter, page, size)`
   - Ngữ cảnh: `GET /mod/reports`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findOpenQueueRows(filter.targetType)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `List CaseQueueRow`
4. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolveAll(rows)`
5. `ReportTargetResolver` → `ReportQueueServiceImpl` — `Map caseId to ReportSubject`
6. `ReportQueueServiceImpl` → `ModReportController` — `PageResponse CaseRow`
   - Ngữ cảnh: `Lọc canSee, priority = maxWeight + 2 x reportCount / sắp priority giảm rồi openedAt tăng, cắt trang`
7. `ModReportController` → `ReportQueueServiceImpl` — `getCase(actor, caseId)`
   - Ngữ cảnh: `200` · `GET /mod/reports/{caseId}`
8. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findDetailById(caseId)`
9. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase k`
10. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolve(k)`
11. `ReportTargetResolver` → `ReportQueueServiceImpl` — `ReportSubject s`
12. `ReportQueueServiceImpl` → `ModReportController` — `BusinessException NOT_FOUND` · Nhánh `Không có vụ hoặc canSee sai`
   - Ngữ cảnh: `404, không ghi`
13. `ReportQueueServiceImpl` → `UserQueryService` — `findSummaries(reporterIds)` · Nhánh `Được thấy`
14. `ReportQueueServiceImpl` → `ReportRepository` — `countDismissedByReporterAndTarget, countResolvedByReporter`
15. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findResolvedByTarget(k.targetType, k.targetId())`
16. `ReportQueueServiceImpl` → `AuditService` — `findByCase(caseId)`
17. `AuditService` → `ReportQueueServiceImpl` — `List~ModerationEntry~ (thao tác đã làm trong vụ)`
18. `ReportQueueServiceImpl` → `UserQueryService` — `getRestriction(s.subjectUserId)`
19. `ReportQueueServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Được thấy` → `k.isHeldBy(actor.id, now)`
   - Ngữ cảnh: `Flush khi commit giao dịch getCase`
20. `ReportQueueServiceImpl` → `ModReportController` — `CaseView` · Nhánh `Được thấy`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

![Tuần tự server nhận xử lý vụ](../M08_common/diagrams/M08-00-be-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `claim(actor, caseId)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/claim`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase k, khóa PESSIMISTIC_WRITE`
4. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolve(k)`
5. `ReportTargetResolver` → `ReportQueueServiceImpl` — `ReportSubject s`
6. `ReportQueueServiceImpl` → `ModReportController` — `NOT_FOUND` · Nhánh `Không có vụ hoặc canSee sai`
   - Ngữ cảnh: `404, rollback`
7. `ReportQueueServiceImpl` → `ReportCase` — `claim(actor.id, now)` · Nhánh `Còn lại`
8. `ReportCase` → `ReportQueueServiceImpl` — `BusinessException CASE_ALREADY_CONCLUDED` · Nhánh `Còn lại` → `status = RESOLVED`
9. `ReportQueueServiceImpl` → `ModReportController` — `lỗi`
   - Ngữ cảnh: `409, rollback`
10. `ReportCase` → `ReportQueueServiceImpl` — `BusinessException CASE_HELD_BY_OTHER` · Nhánh `Còn lại` → `isHeldByOther(actor.id, now)`
11. `ReportQueueServiceImpl` → `ModReportController` — `lỗi`
   - Ngữ cảnh: `409, rollback`
12. `ReportQueueServiceImpl` → `ModReportController` — `ClaimResult(caseId, holderId, now + 30 phút)` · Nhánh `Còn lại` → `Chưa ai giữ, hết hạn hoặc chính actor`
   - Ngữ cảnh: `holderId = actor.id, lastHolderActionAt = now` · `Flush entity managed khi commit`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

#### Ẩn hoặc khóa nhóm trong vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModReportController
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant GQ as GroupQueryService
    participant GS as GroupService
    participant AU as AuditService
    Note over C: POST /mod/reports/{caseId}/group-moderation
    C->>R: moderateGroupInCase(actor, caseId, action, reason)
    Note over R: @Transactional bắt đầu
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    alt RESOLVED, không còn giữ hoặc không phải vụ GROUP
        R-->>C: CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT
        Note over C: 409, rollback
    else Đang giữ vụ nhóm
        R->>GQ: findGroup(k.groupId)
        GQ-->>R: GroupRef group
        alt group.modState = HIDDEN
            R-->>C: CONFLICT
            Note over C: 409, rollback
        else action = LOCK và group.modState = LOCKED
            R-->>C: CONFLICT
            Note over C: 409, rollback
        else Được phép
            R->>GS: applyModeration(groupId, HIDDEN hoặc LOCKED, actor.id, reason)
            Note over GS: groups.mod_state đổi, M11 áp hiển thị và chặn thao tác
            R->>AU: moderation(HIDE_GROUP hoặc LOCK_GROUP, group, ownerId, case) hoặc both
            R->>K: touch(now)
            Note over R: Commit, không thông báo, không phạt Owner
            R-->>C: MeasureResult
            Note over C: 200
        end
    end
```

![Tuần tự server ẩn hoặc khóa nhóm](diagrams/M08-04-be-group-moderation-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `CaseResolutionServiceImpl` — `moderateGroupInCase(actor, caseId, action, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/group-moderation`
2. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `@Transactional bắt đầu`
3. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
4. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
5. `CaseResolutionServiceImpl` → `ModReportController` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `RESOLVED, không còn giữ hoặc không phải vụ GROUP`
   - Ngữ cảnh: `409, rollback`
6. `CaseResolutionServiceImpl` → `GroupQueryService` — `findGroup(k.groupId)` · Nhánh `Đang giữ vụ nhóm`
7. `GroupQueryService` → `CaseResolutionServiceImpl` — `GroupRef group`
8. `CaseResolutionServiceImpl` → `ModReportController` — `CONFLICT` · Nhánh `Đang giữ vụ nhóm` → `group.modState = HIDDEN`
   - Ngữ cảnh: `409, rollback`
9. `CaseResolutionServiceImpl` → `ModReportController` — `CONFLICT` · Nhánh `Đang giữ vụ nhóm` → `action = LOCK và group.modState = LOCKED`
   - Ngữ cảnh: `409, rollback`
10. `CaseResolutionServiceImpl` → `GroupService` — `applyModeration(groupId, HIDDEN hoặc LOCKED, actor.id, reason)` · Nhánh `Đang giữ vụ nhóm` → `Được phép`
11. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_GROUP hoặc LOCK_GROUP, group, ownerId, case) hoặc both`
   - Ngữ cảnh: `groups.mod_state đổi, M11 áp hiển thị và chặn thao tác`
12. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
13. `CaseResolutionServiceImpl` → `ModReportController` — `MeasureResult`
   - Ngữ cảnh: `Commit, không thông báo, không phạt Owner`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

#### Ban Owner và chuyển Owner

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant T as ReportTargetResolver
    participant GQ as GroupQueryService
    participant S as SanctionServiceImpl
    participant N as NotificationService
    participant E as EmailQueueService
    participant O as OwnerSuccessionService
    Note over C: POST /mod/reports/{caseId}/bans
    C->>W: ban(actor, caseId, kind, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: banInCase(actor, caseId, kind, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>T: resolve(k)
    T->>GQ: findGroup(k.groupId)
    GQ-->>T: GroupRef(ownerId)
    T-->>R: ReportSubject(subjectUserId = ownerId)
    R->>S: ban(actor, ownerId, k, kind, reason)
    alt Từ chối (Admin, Mod do Mod, đã có ban ACTIVE)
        S-->>R: FORBIDDEN hoặc CONFLICT
        R-->>W: lỗi, rollback
        W-->>C: lỗi
        Note over C: 403 hoặc 409
    else Ban được tạo như stage S6
        S-->>R: BanOutcome(banId, ownerId)
        R->>K: touch(now)
        R-->>W: BanOutcome
        W->>N: notify(ownerId, BANNED, NotificationRefs.ban(banId))
        W->>E: enqueue(ownerId, BANNED, appealLink)
        W->>O: handleOwnerUnavailable(ownerId)
        Note over O: Chuyển Owner cho Group Mod lâu năm nhất<br/>hoặc Member sớm nhất, hoặc xóa mềm nhóm
        Note over W: Commit, sau commit SSE session.revoked và thông báo
        W-->>C: BanResult
        Note over C: 201, vụ vẫn Mở, người nhận kết luận theo GAP-SC-M08-006
    end
```

![Tuần tự server ban Owner và chuyển Owner](diagrams/M08-04-be-ban-owner-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `ban(actor, caseId, kind, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/bans`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `banInCase(actor, caseId, kind, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)`
7. `ReportTargetResolver` → `GroupQueryService` — `findGroup(k.groupId)`
8. `GroupQueryService` → `ReportTargetResolver` — `GroupRef(ownerId)`
9. `ReportTargetResolver` → `CaseResolutionServiceImpl` — `ReportSubject(subjectUserId = ownerId)`
10. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `ban(actor, ownerId, k, kind, reason)`
11. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `FORBIDDEN hoặc CONFLICT` · Nhánh `Từ chối (Admin, Mod do Mod, đã có ban ACTIVE)`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
13. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `403 hoặc 409`
14. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `BanOutcome(banId, ownerId)` · Nhánh `Ban được tạo như stage S6`
15. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
16. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BanOutcome`
17. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(ownerId, BANNED, NotificationRefs.ban(banId))`
18. `ModerationWorkflowServiceImpl` → `EmailQueueService` — `enqueue(ownerId, BANNED, appealLink)`
19. `ModerationWorkflowServiceImpl` → `OwnerSuccessionService` — `handleOwnerUnavailable(ownerId)`
20. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResult`
   - Ngữ cảnh: `Chuyển Owner cho Group Mod lâu năm nhất / hoặc Member sớm nhất, hoặc xóa mềm nhóm` · `Commit, sau commit SSE session.revoked và thông báo`
   - Ngữ cảnh: `201, vụ vẫn Mở, người nhận kết luận theo GAP-SC-M08-006`

<!-- sequence-steps:end -->

![Tuần tự server cảnh cáo trong vụ](../M08_common/diagrams/M08-00-be-warn-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warn(actor, caseId, userId, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/warnings`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `warnInCase(actor, caseId, userId, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)`
7. `ReportTargetResolver` → `CaseResolutionServiceImpl` — `ReportSubject s`
8. `CaseResolutionServiceImpl` → `ReportRepository` — `findUserReporterIds(caseId)`
9. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT` · Nhánh `userId không phải người bị báo cáo hay người báo cáo`
10. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi, rollback`
   - Ngữ cảnh: `409`
11. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `warn(actor, userId, reason, k, kind, contentId)` · Nhánh `Hợp lệ`
12. `SanctionServiceImpl` → `UserQueryService` — `findSummary(userId)`
13. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `FORBIDDEN` · Nhánh `Hợp lệ` → `Admin, tự cảnh cáo hoặc Mod cảnh cáo Mod`
14. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `403`
16. `SanctionServiceImpl` → `AccountService` — `getWarningStatusForUpdate(userId)` · Nhánh `Hợp lệ` → `Được phép`
17. `AccountService` → `SanctionServiceImpl` — `WarningStatusView(count, probationEndsAt)`
18. `SanctionServiceImpl` → `SanctionPolicy` — `decay(count, probationEndsAt, now)`
19. `SanctionPolicy` → `SanctionServiceImpl` — `snap(count, level, probationEndsAt)`
20. `SanctionServiceImpl` → `SanctionPolicy` — `isAtCeiling(snap.count)`
21. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.heavy()` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)`
22. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)` → `userId = s.subjectUserId`
23. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
24. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `escalatedToBanRequest hoặc rejectedHeavyReporter` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)`
25. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BusinessException BAN_REQUIRED sau commit`
   - Ngữ cảnh: `Commit`
   - Ngữ cảnh: `409, banRequestMarked theo nhánh`
26. `SanctionServiceImpl` → `SanctionPolicy` — `levelFor(snap.count + 1)` · Nhánh `Hợp lệ` → `Được phép` → `Chưa HEAVY (dưới 5 cảnh cáo)`
27. `SanctionServiceImpl` → `SanctionPolicy` — `probationFor(levelAfter)`
28. `SanctionServiceImpl` → `Warning` — `issuedByStaff(actor.id, userId, reason, k, kind, contentId, levelAfter, target.role, now)`
29. `Warning` → `SanctionServiceImpl` — `Warning warning`
30. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
31. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, snap.count + 1, probationEndsAt)`
32. `SanctionServiceImpl` → `AuditService` — `moderation(WARN entry) hoặc both khi actor là Admin`
33. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.issued(warningId, levelAfter, snap.count + 1, probationEndsAt)`
34. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
35. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `issued`
36. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))`
37. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `WarningResult`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `201`

<!-- sequence-steps:end -->

![Tuần tự server kết luận vụ](../M08_common/diagrams/M08-00-be-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)` · Nhánh `Hợp lệ`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/conclude` · `400 VALIDATION_FAILED, không gọi service`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED hoặc CONFLICT` · Nhánh `Hợp lệ` → `RESOLVED hoặc không còn giữ`
7. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
8. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
9. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)` · Nhánh `Hợp lệ` → `Đang giữ`
10. `CaseResolutionServiceImpl` → `ReportRepository` — `findUserReporterIds(caseId)`
11. `CaseResolutionServiceImpl` → `WarningRepository` — `findByReportCaseId(caseId)`
12. `CaseResolutionServiceImpl` → `BanRepository` — `findByReportCaseId(caseId)`
13. `CaseResolutionServiceImpl` → `BanRepository` — `existsByBannedUserIdAndStatus(subjectUserId, ACTIVE)`
14. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BAN_REQUEST_PENDING, rollback` · Nhánh `Hợp lệ` → `Đang giữ` → `ACTION_TAKEN, vụ có yêu cầu ban, chưa có ban`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409, vụ vẫn Mở`
16. `CaseResolutionServiceImpl` → `AuditService` — `findByCase(caseId)` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận`
17. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
   - Ngữ cảnh: `MeasureSummary của người bị báo cáo, appealable`
18. `CaseResolutionServiceImpl` → `AuditService` — `moderation(CONCLUDE_CASE entry) hoặc both`
19. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome`
20. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(subjectUserId, REPORT_RESULT_SUBJECT, caseOutcome(caseId, reason, summary))` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận` → `ACTION_TAKEN và có subjectUserId`
21. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `ConclusionResult` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

## Kiểm tra và quyết định còn mở

| SC và sự kiện | Input | HTTP và code | Lưu trữ, hiệu ứng, UI |
|---|---|---|---|
| SC-004 E11, SC-013 M | G81 NORMAL, Ẩn nhóm, rồi Có xử lý | `200`, `200` | `groups.mod_state = HIDDEN`; log `HIDE_GROUP`; Owner Bình không bị cảnh cáo tự động; kết luận ACTION_TAKEN, Bình nhận chi tiết không có đường khiếu nại |
| SC-004 E12, SC-014 M | G81 NORMAL, Khóa nhóm | `200` | `LOCKED`; log `LOCK_GROUP`; M11 chặn đăng, bình luận, vote, poll, tham gia, mời và các thao tác quản lý (BR-M11-28) |
| SC-013 E1 | G81 LOCKED, vụ sau Ẩn nhóm | `200` | `HIDDEN` |
| SC-013 E2, SC-014 E1 | G81 HIDDEN | `409 CONFLICT` | Không ghi |
| Kiểm thiết kế | G81 LOCKED, Khóa lại | `409 CONFLICT` | Không ghi |
| SC-004 E27 | Khóa G81, cảnh cáo Bình 2/LIGHT, Có xử lý | `200`, `201`, `200` | LOCKED; cảnh cáo 3/MEDIUM; Bình nhận chi tiết có đường khiếu nại (vì có cảnh cáo) |
| SC-013 E3, SC-014 E2 | Mai không còn giữ | `409 CONFLICT` | Không ghi |
| SC-010 E12 | Ban Owner Bình 0 ban trước | `201` | Ban 30 ngày; BANNED; M11 chuyển Owner cho Group Mod lâu năm nhất; vụ vẫn Mở |
| GAP-SC-M08-006 | Sau SC-010 E12, kết luận Có xử lý | Chờ chốt hợp đồng người nhận | Chỉ xác nhận lệnh ban và kế nhiệm đã commit. |
| GAP-SC-M08-004 / ARCH H43 | Mai là Owner | 404 NOT_FOUND nếu đi thẳng tới vụ | Hàng chờ không có vụ, không ghi dữ liệu. |
| SC-013 E6, E7 | User thường, Guest | `403`, `401` | Không ghi |

Theo ARCH v0.5, các contract module dùng chung đã xác định. Nhánh kết luận sau đổi Owner còn phụ thuộc GAP-SC-M08-006; các lựa chọn riêng theo loại đích ở phần thực thi trên.

### Hành trình server dùng trong báo cáo

```mermaid
sequenceDiagram
    autonumber
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant MC as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant GQ as GroupQueryService
    participant O as GroupService
    participant AU as AuditService
    participant N as NotificationService
    C->>Q: queue(actor, filter, page, size)
    Q->>CR: findOpenQueueRows(filter.targetType)
    CR-->>Q: projections
    Q-->>C: PageResponse of CaseRow
    C->>Q: getCase(actor, caseId)
    Q->>CR: findDetailById(caseId)
    CR-->>Q: ReportCase
    break Ngoài phạm vi
        Q-->>C: 404 NOT_FOUND
    end
    Q-->>C: 200 CaseView
    break Vụ do người khác giữ
        Note over C: 200 hiển thị hồ sơ chỉ đọc
    end
    C->>Q: claim(actor, caseId)
    Q->>CR: findByIdForUpdate(caseId)
    CR-->>Q: ReportCase managed
    Q->>K: claim(actor.id, now)
    Q-->>C: ClaimResult sau commit
    C->>R: moderateGroupInCase(actor, caseId, action, reason)
    Note over R,CR: Giao dịch riêng cho biện pháp
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase
    R->>K: requireHeldBy(actor.id, now)
    break Đã kết luận hoặc không còn quyền giữ
        K-->>R: CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT
        Note over R: rollback
    end
    R->>GQ: findGroup(groupId)
    GQ-->>R: GroupRef (modState NORMAL hoặc LOCKED)
    R->>O: applyModeration(groupId, HIDDEN hoặc LOCKED, actor.id, reason)
    O-->>R: trạng thái nhóm đã đổi
    R->>AU: moderation(HIDE_GROUP hoặc LOCK_GROUP) hoặc both
    R->>K: touch(now)
    R-->>C: 200 MeasureResult sau commit
    MC->>W: conclude(actor, caseId, conclusion, reason)
    W->>R: conclude(actor, caseId, conclusion, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase
    R->>K: requireHeldBy(actor.id, now)
    R->>K: resolve(actor.id, conclusion, reason, now)
    R-->>W: ConclusionOutcome với danh sách người nhận
    W->>N: notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi
    W-->>MC: 200 ConclusionResult
```

![Hành trình server dùng trong báo cáo](diagrams/M08-04-be-report-journey.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `queue(actor, filter, page, size)`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findOpenQueueRows(filter.targetType)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `projections`
4. `ReportQueueServiceImpl` → `ModReportController` — `PageResponse of CaseRow`
5. `ModReportController` → `ReportQueueServiceImpl` — `getCase(actor, caseId)`
6. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findDetailById(caseId)`
7. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase`
8. `ReportQueueServiceImpl` → `ModReportController` — `404 NOT_FOUND` · Nhánh `Ngoài phạm vi`
9. `ReportQueueServiceImpl` → `ModReportController` — `200 CaseView`
   - Ngữ cảnh: Nhánh `Vụ do người khác giữ` · `200 hiển thị hồ sơ chỉ đọc`
10. `ModReportController` → `ReportQueueServiceImpl` — `claim(actor, caseId)`
11. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
12. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase managed`
13. `ReportQueueServiceImpl` → `ReportCase` — `claim(actor.id, now)`
14. `ReportQueueServiceImpl` → `ModReportController` — `ClaimResult sau commit`
15. `ModReportController` → `CaseResolutionServiceImpl` — `moderateGroupInCase(actor, caseId, action, reason)`
16. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
17. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
18. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
19. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
20. `CaseResolutionServiceImpl` → `GroupQueryService` — `findGroup(groupId)`
21. `GroupQueryService` → `CaseResolutionServiceImpl` — `GroupRef (modState NORMAL hoặc LOCKED)`
22. `CaseResolutionServiceImpl` → `GroupService` — `applyModeration(groupId, HIDDEN hoặc LOCKED, actor.id, reason)`
23. `GroupService` → `CaseResolutionServiceImpl` — `trạng thái nhóm đã đổi`
24. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_GROUP hoặc LOCK_GROUP) hoặc both`
25. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
26. `CaseResolutionServiceImpl` → `ModReportController` — `200 MeasureResult sau commit`
27. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
28. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
29. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
30. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
31. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
32. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
33. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
34. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
35. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->
