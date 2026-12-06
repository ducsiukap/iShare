<!-- [Vietnamese Doc] Chi tiết triển khai — biến thể vụ báo cáo tài khoản. Bản nháp. -->

# M08-03 — Xử lý vụ báo cáo tài khoản: chi tiết triển khai

| Mục | Nội dung |
|---|---|
| Biến thể | Vụ có `targetType = USER`. Đích là tài khoản U-BINH. |
| Actor | Mod (ACT-008), Admin (ACT-007). Vụ về tài khoản Mod chỉ Admin. |
| Kích hoạt | Chọn vụ về tài khoản từ hàng chờ |
| Phạm vi | Hàng chờ, chi tiết, nhận giữ, Cảnh cáo, Ban, Ban vĩnh viễn, Kết luận |
| Kết quả | Vụ RESOLVED. Tài khoản bị báo cáo nhận chi tiết khi Có xử lý, có đường khiếu nại khi vụ có cảnh cáo hoặc ban. |
| Baseline | FR-M08 v1.7, US-M08 (Chờ duyệt), SC-M08 v1.5 (Đang soạn), CD-M01 v1.0, ARCH-001 v0.5 |

[Chi tiết dùng chung](../M08_common/M08-00-common-detail.md) · [Phân tích và thiết kế tĩnh](M08-03-user-report-analysis-design.md) · [Report](M08-03-user-report.md)

## Yêu cầu và hợp đồng thiết kế

| SC nhánh | Yêu cầu | Thao tác | HTTP |
|---|---|---|---|
| SC-004 M1–M4 (vụ USER), E17, E18 | FR-02.06/09, FR-03.07/09, BR-46 | A01–A03 | `GET`, `GET /{id}`, `POST …/claim` |
| SC-008 E6 | FR-10.01/06, BR-17 | A06 | `POST …/warnings` |
| SC-008 E7, E8, E18, E20 | FR-10.08/09, BR-46 | A06 bị từ chối hoặc Admin xử lý Mod | `403` hoặc `201` |
| SC-010 M, E1–E3 | FR-14.01/02, BR-34/35 | A07 | `POST …/bans` |
| SC-010 E4, E5, E16, E18 | FR-14.05/09/10 | A07 | `403` hoặc `201` |
| SC-010 E6, E7 | FR-14.13, BR-52 | A07 bị từ chối | `409 CONFLICT` |
| SC-005 E6 | FR-05, FR-05.11 | A09 | `POST …/conclude` |
| BR-17 (kiểm thiết kế) | FR-10.06 | Biện pháp nội dung, nhóm | `409 CONFLICT` |

**Sơ đồ lớp client.** Dùng [sơ đồ chung](../M08_common/M08-00-common-detail.md#lớp-client-dùng-chung). `CaseTargetPreview.outUser` hiện hồ sơ tóm tắt.

![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)

**Sơ đồ lớp server hợp nhất.** Biến thể không có lệnh nội dung hay nhóm, nên không có `PostQueryService`, `PostModerationService`, `PointsService` hay `GroupService`.

```mermaid
classDiagram
    direction TB
    class ModReportController {
        <<controller>>
        +queue(targetType, page, size) PageResponse~CaseRow~
        +getCase(caseId) CaseView
        +claim(caseId) ClaimResult
    }
    class ModerationWorkflowController {
        <<controller>>
        +warn(caseId, WarnRequest) WarningResult
        +ban(caseId, BanRequest) BanResult
        +conclude(caseId, ConcludeRequest) ConclusionResult
    }
    class ModerationWorkflowService {
        <<interface>>
        +warn(CurrentUser, long, long, String) WarningResult
        +ban(CurrentUser, long, BanCommandKind, String) BanResult
        +conclude(CurrentUser, long, ReportConclusion, String) ConclusionResult
    }
    class ReportQueueService {
        <<interface>>
        +queue(CurrentUser, QueueFilter, int, int) PageResponse~CaseRow~
        +getCase(CurrentUser, long) CaseView
        +claim(CurrentUser, long) ClaimResult
    }
    class CaseResolutionService {
        <<interface>>
        +warnInCase(CurrentUser, long, long, String) WarnCaseOutcome
        +banInCase(CurrentUser, long, BanCommandKind, String) BanOutcome
        +conclude(CurrentUser, long, ReportConclusion, String) ConclusionOutcome
    }
    class SanctionService {
        <<interface>>
        +warn(CurrentUser, long, String, ReportCase, ContentKind, Long) WarnOutcome
        +ban(CurrentUser, long, ReportCase, BanCommandKind, String) BanOutcome
    }
    class ReportTargetResolver {
        <<service>>
        +resolve(ReportCase) ReportSubject
        +resolveAll(List~CaseQueueRow~) Map
    }
    class CaseAccessPolicy {
        <<service>>
        +canSee(CurrentUser, ReportSubject) boolean
    }
    class FalseReportMetric {
        <<service>>
        +concentration(long, ReportTargetType, long, Instant) Double
    }
    class SanctionPolicy {
        <<service>>
        +levelFor(int) WarningLevel
        +probationFor(WarningLevel) Duration
        +nextBanTerm(int) BanTerm
    }
    class ReportCaseRepository {
        <<repository>>
        +findOpenQueueRows(ReportTargetType) List~CaseQueueRow~
        +findDetailById(long) Optional~ReportCase~
        +findByIdForUpdate(long) Optional~ReportCase~
        +findResolvedByTarget(ReportTargetType, long) List~ReportCase~
    }
    class ReportRepository {
        <<repository>>
        +findUserReporterIds(long) List~Long~
        +countDismissedByReporterAndTarget(long, ReportTargetType, long, Instant) long
        +countResolvedByReporter(long, Instant) long
    }
    class WarningRepository {
        <<repository>>
        +save(Warning) Warning
        +findByReportCaseId(long) List~Warning~
    }
    class BanRepository {
        <<repository>>
        +existsByBannedUserIdAndStatus(long, BanStatus) boolean
        +countByBannedUserIdAndStatusIn(long, List~BanStatus~) long
        +save(Ban) Ban
        +findByReportCaseId(long) List~Ban~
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
        -Long? reportedUserId
        -Long? holderId
        -Long? concludedById
        +claim(long, Instant) void
        +requireHeldBy(long, Instant) void
        +touch(Instant) void
        +markBanRequest() void
        +resolve(long, ReportConclusion, String, Instant) void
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
        +issuedByStaff(long, long, String, ReportCase, ContentKind, Long, WarningLevel, Role, Instant)$ Warning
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
        +issue(BanKind, Integer, String, ReportCase, long, long, Role, Instant)$ Ban
        +endsAt() Instant
    }
    class UserQueryService {
        <<interface M01>>
        +findSummary(long) Optional~UserSummary~
        +findSummaries(Collection~Long~) Map
        +getRestriction(long) UserRestriction
    }
    class AccountService {
        <<interface M01>>
        +getWarningStatusForUpdate(long) WarningStatusView
        +applyWarningStatus(long, int, Instant) void
        +changeStatus(long, AccountStatus, String, Instant) void
        +changeRole(long, UserRole) void
    }
    class AuditService {
        <<interface common>>
        +moderation(ModerationEntry) void
        +both(ModerationEntry, AdminEntry) void
        +findByCase(long) List~ModerationEntry~
    }
    class NotificationService {
        <<interface M07>>
        +notify(long, NotificationEventType, NotificationRefs) void
    }
    class EmailQueueService {
        <<interface M07>>
        +enqueue(long, EmailEventType, String) void
    }
    class OwnerSuccessionService {
        <<interface M11>>
        +handleOwnerUnavailable(long) void
    }
    note for ReportTargetResolver "USER: chính tài khoản"
    ModReportController ..> ReportQueueService
    ModerationWorkflowController ..> ModerationWorkflowService
    ModerationWorkflowService ..> CaseResolutionService : TransactionTemplate
    ModerationWorkflowService ..> NotificationService
    ModerationWorkflowService ..> EmailQueueService
    ModerationWorkflowService ..> OwnerSuccessionService
    ReportQueueService ..> ReportCaseRepository
    ReportQueueService ..> ReportRepository
    ReportQueueService ..> ReportTargetResolver
    ReportQueueService ..> CaseAccessPolicy
    ReportQueueService ..> FalseReportMetric
    ReportQueueService ..> UserQueryService
    ReportQueueService ..> BanRepository
    CaseResolutionService ..> ReportCaseRepository
    CaseResolutionService ..> ReportRepository
    CaseResolutionService ..> WarningRepository
    CaseResolutionService ..> BanRepository
    CaseResolutionService ..> ReportTargetResolver
    CaseResolutionService ..> CaseAccessPolicy
    CaseResolutionService ..> SanctionService
    CaseResolutionService ..> AuditService
    SanctionService ..> UserQueryService
    SanctionService ..> AccountService
    SanctionService ..> WarningRepository
    SanctionService ..> BanRepository
    SanctionService ..> SanctionPolicy
    SanctionService ..> AuditService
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
```

![Sơ đồ lớp server biến thể tài khoản](diagrams/M08-03-server-classes.svg)

Phần `target` của `CaseView`:

```json
{ "kind": "USER", "userId": 81, "username": "binh", "displayName": "Bình", "status": "ACTIVE", "role": "USER" }
```

## Thực thi theo thứ tự gọi

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| S1 `ReportQueueServiceImpl.queue` | `findOpenQueueRows(USER)`; `resolveAll` dùng `userQueryService.findSummaries(reportedUserIds)` | Loại vụ có `reportedUserId = actor.id`; loại vụ về MODERATOR khi actor là Mod (FR-02.06/09) | `PageResponse<CaseRow>` |
| S2 `getCase` | `userQueryService.findSummary(k.reportedUserId)`, `getRestriction`, `banRepository.existsByBannedUserIdAndStatus(userId, ACTIVE)` | `canSee` sai → `404` | `CaseView` với `target.kind = USER`, `canHideContent = false`, `canReviewFlag = false`, `groupActions = []`, `canBan = heldByMe && !hasActiveBan && role ≠ ADMIN && (role ≠ MODERATOR \|\| actor.isAdmin())` |
| S3 | Như chung | — | — |
| Lệnh nội dung, nhóm | `CaseResolutionServiceImpl` kiểm `k.targetType` sau guard S4 | `USER` → `CONFLICT` | `409`, không ghi |
| S5 cảnh cáo | `SanctionService.warn(actor, userId, reason, k, null, null)` | `userId` là `reportedUserId` hoặc một người báo cáo | Như S5 chung |
| S6 ban | `SanctionService.ban(actor, k.reportedUserId, k, kind, reason)`; `accountService.changeStatus(userId, BANNED, reason, ban.endsAt())`; MODERATOR → `changeRole(USER)` | Admin ban Mod Hoa (SC-010 E16) thành công; Mod ban Mod → `403` | Như S6 chung; workflow gọi `handleOwnerUnavailable(userId)` vì người bị ban có thể là Owner nhóm khác |
| S7 kết luận | `MeasureSummary` gồm cảnh cáo và ban của `reportedUserId` | `appealable = true` khi có cảnh cáo hoặc ban | Như S7 chung |

## Biểu đồ

### Tuần tự client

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
19. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_ALREADY_CONCLUDED`
20. `SharedApi` → `AdministrationApi` — `ApiError`
21. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ ở chế độ chỉ xem`

<!-- sequence-steps:end -->

### Tuần tự server

Biến thể không có lệnh riêng. Toàn bộ hành trình dùng các tuần tự chung. Bước `ReportTargetResolver.resolve` đi nhánh USER và trả `reportedUserId`.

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
16. `ReportQueueServiceImpl` → `UserQueryService` — `getRestriction(s.subjectUserId)`
17. `ReportQueueServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Được thấy` → `k.isHeldBy(actor.id, now)`
   - Ngữ cảnh: `Flush khi commit giao dịch getCase`
18. `ReportQueueServiceImpl` → `ModReportController` — `CaseView` · Nhánh `Được thấy`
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
18. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.heavy()` · Nhánh `Hợp lệ` → `Được phép` → `count lớn hơn hoặc bằng 5 (HEAVY)`
19. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Hợp lệ` → `Được phép` → `count lớn hơn hoặc bằng 5 (HEAVY)` → `userId = s.subjectUserId`
20. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
21. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `escalatedToBanRequest hoặc rejectedHeavyReporter` · Nhánh `Hợp lệ` → `Được phép` → `count lớn hơn hoặc bằng 5 (HEAVY)`
22. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BusinessException BAN_REQUIRED sau commit`
   - Ngữ cảnh: `Commit`
   - Ngữ cảnh: `409, banRequestMarked theo nhánh`
23. `SanctionServiceImpl` → `Warning` — `issuedByStaff(actor.id, userId, reason, k, kind, contentId, levelAfter, target.role, now)` · Nhánh `Hợp lệ` → `Được phép` → `Chưa HEAVY`
24. `Warning` → `SanctionServiceImpl` — `Warning warning`
25. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
26. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, count + 1, probationEndsAt)`
27. `SanctionServiceImpl` → `AuditService` — `moderation(WARN entry) hoặc both khi actor là Admin`
28. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.issued(warningId, levelAfter, count + 1, probationEndsAt)`
29. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
30. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `issued`
31. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))`
32. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `WarningResult`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `201`

<!-- sequence-steps:end -->

![Tuần tự server ban trong vụ](../M08_common/diagrams/M08-00-be-ban-sequence.svg)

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
7. `ReportTargetResolver` → `CaseResolutionServiceImpl` — `ReportSubject s`
8. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `ban(actor, s.subjectUserId, k, kind, reason)`
9. `SanctionServiceImpl` → `UserQueryService` — `findSummary(userId)`
10. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `FORBIDDEN` · Nhánh `Admin, tự ban hoặc Mod ban Mod`
11. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
12. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `403`
13. `SanctionServiceImpl` → `BanRepository` — `existsByBannedUserIdAndStatus(userId, ACTIVE)` · Nhánh `Đã có ban ACTIVE`
14. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `CONFLICT`
15. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
16. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
17. `SanctionServiceImpl` → `BanRepository` — `countByBannedUserIdAndStatusIn(userId, ACTIVE, EXPIRED, LIFTED)` · Nhánh `Được ban`
18. `SanctionServiceImpl` → `Ban` — `issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)`
   - Ngữ cảnh: `ESCALATING dùng nextBanTerm(previous), PERMANENT bỏ leo thang`
19. `Ban` → `SanctionServiceImpl` — `Ban ban`
20. `SanctionServiceImpl` → `BanRepository` — `save(ban)`
21. `SanctionServiceImpl` → `AccountService` — `changeStatus(userId, BANNED, reason, ban.endsAt())`
22. `SanctionServiceImpl` → `AccountService` — `changeRole(userId, USER)` · Nhánh `Được ban` → `Người bị ban là MODERATOR`
23. `SanctionServiceImpl` → `AuditService` — `moderation(BAN entry) hoặc both` · Nhánh `Được ban`
24. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `BanOutcome`
25. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
26. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BanOutcome`
27. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, BANNED, NotificationRefs.ban(banId))`
28. `ModerationWorkflowServiceImpl` → `EmailQueueService` — `enqueue(userId, BANNED, appealLink)`
29. `ModerationWorkflowServiceImpl` → `OwnerSuccessionService` — `handleOwnerUnavailable(userId)`
30. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResult`
   - Ngữ cảnh: `Commit, sau commit SSE session.revoked và thông báo`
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
13. `CaseResolutionServiceImpl` → `AuditService` — `findByCase(caseId)`
14. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
   - Ngữ cảnh: `MeasureSummary của người bị báo cáo, appealable`
15. `CaseResolutionServiceImpl` → `AuditService` — `moderation(CONCLUDE_CASE entry) hoặc both`
16. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome`
17. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(reporterId, REPORT_RESULT, reportResult(caseId, conclusion))` · Nhánh `Hợp lệ` → `Đang giữ` → `Mỗi reporterId là người dùng`
18. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(subjectUserId, REPORT_RESULT_SUBJECT, caseOutcome(caseId, reason, summary))` · Nhánh `Hợp lệ` → `Đang giữ` → `ACTION_TAKEN và có subjectUserId`
19. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `ConclusionResult` · Nhánh `Hợp lệ` → `Đang giữ`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

## Kiểm tra và quyết định còn mở

| SC và sự kiện | Input | HTTP và code | Lưu trữ, hiệu ứng, UI |
|---|---|---|---|
| SC-008 E6 | Vụ USER về Bình 2/LIGHT, cảnh cáo | `201` | `warnings` mới, không `post_id`, `comment_id`; 3/MEDIUM; `WARNING_ISSUED` |
| SC-008 E7 | Mod Mai cảnh cáo Mod Hoa | Mai không thấy vụ (`404`); nếu gửi trực tiếp thì `403 FORBIDDEN` | Không ghi |
| SC-008 E18 | Admin An cảnh cáo Mod Hoa | `201` | Log ghi cả `moderation_logs` và `admin_logs` |
| SC-008 E8, E20, SC-010 E5, E18 | Đích là Admin | `403 FORBIDDEN` | Không ghi. Thực tế không có vụ vì FR-01.20 chặn báo cáo Admin. |
| SC-010 M2 | Ban Bình, 0 ban trước | `201` | 30 ngày, BANNED, phiên thu hồi, thông báo và email |
| SC-010 E1, E2, E3 | 1 ban trước; 2 ban trước; Ban vĩnh viễn | `201` | 90 ngày; PERMANENT; PERMANENT |
| SC-010 E16 | Admin ban Mod Hoa | `201` | `role = USER`, BANNED |
| SC-010 E6, E7 | Bình có B80 ACTIVE | `409 CONFLICT` | Không ghi. Muốn đổi sang vĩnh viễn thì gỡ ban (SC-011, ngoài phạm vi) rồi ban lại. |
| SC-005 E6 | Có xử lý sau cảnh cáo | `200` | Bình nhận `REPORT_RESULT_SUBJECT` có lý do, “cảnh cáo mức MEDIUM”, đường khiếu nại |
| BR-17 (kiểm thiết kế) | `POST …/content-hide` trên vụ USER | `409 CONFLICT` | Không ghi |
| SC-004 E17 | Mod Mai mở vụ về tài khoản của chính Mai | `404` | Không trả dữ liệu |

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
    participant O as SanctionServiceImpl
    participant WE as Warning
    participant WR as WarningRepository
    participant AC as AccountService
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
    MC->>W: warn(actor, caseId, userId, reason)
    W->>R: warnInCase(actor, caseId, userId, reason)
    Note over R,CR: Giao dịch riêng cho biện pháp
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase
    R->>K: requireHeldBy(actor.id, now)
    break Đã kết luận hoặc không còn quyền giữ
        K-->>R: CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT
        Note over R: rollback
    end
    R->>O: warn(actor, userId, reason, case, kind, contentId)
    O->>AC: getWarningStatusForUpdate(userId)
    AC-->>O: WarningStatusView
    break HEAVY khi cảnh cáo đối tượng của vụ
        O-->>R: WarnOutcome.heavy()
        R->>K: markBanRequest()
        R->>K: touch(now)
        R-->>W: escalatedToBanRequest
        W-->>MC: 409 BAN_REQUIRED sau commit
    end
    O->>WE: issuedByStaff(actor.id, userId, reason, case, kind, contentId, levelAfter, target.role, now)
    WE-->>O: Warning
    O->>WR: save(warning)
    O->>AC: applyWarningStatus(userId, count + 1, probationEndsAt)
    O-->>R: WarnOutcome.issued(...)
    R->>K: touch(now)
    R-->>W: issued
    W->>N: notify(userId, WARNING_ISSUED, refs)
    W-->>MC: 201 WarningResult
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

![Hành trình server dùng trong báo cáo](diagrams/M08-03-be-report-journey.svg)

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
15. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warn(actor, caseId, userId, reason)`
16. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `warnInCase(actor, caseId, userId, reason)`
17. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
18. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
19. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
20. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
21. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `warn(actor, userId, reason, case, kind, contentId)`
22. `SanctionServiceImpl` → `AccountService` — `getWarningStatusForUpdate(userId)`
23. `AccountService` → `SanctionServiceImpl` — `WarningStatusView`
24. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.heavy()` · Nhánh `HEAVY khi cảnh cáo đối tượng của vụ`
25. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()`
26. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
27. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `escalatedToBanRequest`
28. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `409 BAN_REQUIRED sau commit`
29. `SanctionServiceImpl` → `Warning` — `issuedByStaff(actor.id, userId, reason, case, kind, contentId, levelAfter, target.role, now)`
30. `Warning` → `SanctionServiceImpl` — `Warning`
31. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
32. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, count + 1, probationEndsAt)`
33. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.issued(...)`
34. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
35. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `issued`
36. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, refs)`
37. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `201 WarningResult`
38. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
39. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
40. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
41. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
42. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
43. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
44. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
45. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
46. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->
