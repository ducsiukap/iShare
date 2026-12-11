<!-- [Vietnamese Doc] Chi tiết triển khai — biến thể vụ báo cáo bình luận. Bản nháp. -->

# M08-02 — Xử lý vụ báo cáo bình luận: chi tiết triển khai

| Mục | Nội dung |
|---|---|
| Biến thể | Vụ có `targetType = COMMENT`. Đích là C81 của Bình; K81 là vụ của C81 ngay từ đầu (SC-004 E7.1). |
| Actor | Mod (ACT-008), Admin (ACT-007) |
| Kích hoạt | Chọn vụ về bình luận từ hàng chờ |
| Phạm vi | Hàng chờ, chi tiết, nhận giữ, Ẩn bình luận, Xét bình luận AI ẩn, Cảnh cáo, Ban, Kết luận |
| Kết quả | Vụ RESOLVED. Tác giả nhận chi tiết khi Có xử lý; không có đường khiếu nại nếu biện pháp chỉ là ẩn bình luận, có nếu kèm cảnh cáo hoặc ban (FR-05.11). |
| Baseline | FR-M08 v1.7, US-M08 (Chờ duyệt), SC-M08 v1.5 (Đang soạn), CD-M04 v1.0, ARCH-001 v0.5 |

[Chi tiết dùng chung](../M08_common/M08-00-common-detail.md) · [Phân tích và thiết kế tĩnh](M08-02-comment-report-analysis-design.md) · [Report](M08-02-comment-report.md)

## Yêu cầu và hợp đồng thiết kế

| SC nhánh | Yêu cầu | Thao tác | HTTP |
|---|---|---|---|
| SC-004 E7.1–E7.4, E14.1–E14.4, E16.1–E16.4 | FR-02, FR-03, FR-04 | A01–A03 | `GET`, `GET /{id}`, `POST …/claim` |
| SC-004 E7.5–E7.6, SC-007 E1 | FR-06.02/05/06, FR-M12-02.10/11 | A04 | `POST …/content-hide` |
| SC-006 E2 | FR-07.03 | A05 (`violating = false`) | `POST …/flag-review` |
| SC-006 E3, SC-004 E16.5–E16.6 | FR-07.04, FR-M12-02.21 | A05 (`violating = true`) | `POST …/flag-review` |
| SC-006 E4, SC-004 E14.5–E14.8 | FR-07.04/05, FR-10.01 | A05 rồi A06 | `flag-review` rồi `warnings` |
| SC-006 E5 | FR-14.11, BR-36 | A05 với tác giả HEAVY | `POST …/flag-review` (`200`, `banRequestMarked = true`) |
| SC-006 E6 | FR-07.07 | A05 bị từ chối | `409 CONFLICT` |
| SC-004 E7.7–E7.8, E14.9–E14.10, E16.7–E16.8, SC-005 E4 | FR-05, FR-05.11 | A09 | `POST …/conclude` |

**Sơ đồ lớp client.** Dùng [sơ đồ chung](../M08_common/M08-00-common-detail.md#lớp-client-dùng-chung). `CaseTargetPreview.outComment` hiện bình luận.

![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)

**Sơ đồ lớp server hợp nhất.**

```mermaid
classDiagram
    direction TB
    class ModReportController {
        <<controller>>
        -reportQueueService: ReportQueueService
        +queue(targetType: ReportTargetType, page: int, size: int) PageResponse~CaseRow~
        +getCase(caseId: long) CaseView
        +claim(caseId: long) ClaimResult
    }
    class ModerationWorkflowController {
        <<controller>>
        -moderationWorkflowService: ModerationWorkflowService
        +hideContent(caseId: long, request: HideContentRequest) MeasureResult
        +reviewFlag(caseId: long, request: ReviewFlagRequest) MeasureResult
        +warn(caseId: long, request: WarnRequest) WarningResult
        +ban(caseId: long, request: BanRequest) BanResult
        +conclude(caseId: long, request: ConcludeRequest) ConclusionResult
    }
    class ModerationWorkflowService {
        <<interface>>
        +hideContent(actor: CurrentUser, caseId: long, reason: String) MeasureResult
        +reviewFlag(actor: CurrentUser, caseId: long, violating: boolean, reason: String) MeasureResult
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
        +hideContentInCase(actor: CurrentUser, caseId: long, reason: String) ContentMeasureOutcome
        +reviewFlagInCase(actor: CurrentUser, caseId: long, violating: boolean, reason: String) ReviewOutcome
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
        -pointsService: PointsService
        +hideContent(actor: CurrentUser, caseId: long, reason: String) MeasureResult
        +reviewFlag(actor: CurrentUser, caseId: long, violating: boolean, reason: String) MeasureResult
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
        -postQueryService: PostQueryService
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
        -postModerationService: PostModerationService
        -userQueryService: UserQueryService
        -commentService: CommentService
        +hideContentInCase(actor: CurrentUser, caseId: long, reason: String) ContentMeasureOutcome
        +reviewFlagInCase(actor: CurrentUser, caseId: long, violating: boolean, reason: String) ReviewOutcome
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
        -commentService: CommentService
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
        +findAiItems(caseId: long) List~Report~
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
        -Long? commentId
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
        -Long? commentId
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
    class CommentService {
        <<interface M04>>
        +findComment(commentId: long) Optional~CommentRef~
    }
    class PostQueryService {
        <<interface M03>>
        +getForModeration(kind: ContentKind, contentId: long) ReviewView
    }
    class PostModerationService {
        <<interface M04>>
        +hideCommentByModeration(commentId: long, actorId: long, reason: String) void
        +restoreAiHiddenComment(commentId: long, actorId: long) void
    }
    class PointsService {
        <<interface M12>>
        +deductForContent(kind: ContentKind, contentId: long) void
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
    note for ReportTargetResolver "COMMENT: tác giả bình luận"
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
    ModerationWorkflowServiceImpl ..> PointsService
    CaseResolutionServiceImpl ..> PostModerationService
    CaseResolutionServiceImpl ..> UserQueryService : HEAVY
    ReportTargetResolver ..> CommentService
    ReportQueueServiceImpl ..> PostQueryService
    CaseResolutionServiceImpl ..> CommentService
```

![Sơ đồ lớp server biến thể bình luận](diagrams/M08-02-server-classes.svg)

**Payload.** `POST …/flag-review` với `{ "violating": true, "reason": "Quấy rối" }` trả về:

```json
{ "caseId": 81, "measure": "CONFIRM_VIOLATION", "targetState": "HIDDEN", "banRequestMarked": false, "expiresAt": "2026-11-09T03:30:00Z" }
```

Phần `target` của `CaseView`:

```json
{ "kind": "COMMENT", "commentId": 81, "postId": 70, "content": "…", "modState": "HIDDEN", "pendingReview": true, "scanScore": 0.7 }
```

## Thực thi theo thứ tự gọi

Các stage S1, S3, S4, S5, S6, S7 theo [giai đoạn dùng chung](../M08_common/M08-00-common-detail.md#4-giai-đoạn-theo-thứ-tự-hành-trình).

### A02 — Đích bình luận và trạng thái chờ xét

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ReportTargetResolver.resolve(k)` | `commentService.findComment(k.commentId)`, `userQueryService.findSummary(authorId)` | — | `ReportSubject(COMMENT, commentId, authorId, role, COMMENT, commentId)` |
| 2 `ReportQueueServiceImpl.getCase` | `postQueryService.getForModeration(COMMENT, k.commentId)` | Bình luận đã xóa vẫn có bản lưu (BR-15) | `ReviewView` |
| 3 | `isPendingReview(k, comment)`: `comment.modState = HIDDEN`; `reportRepository.findAiItems(caseId)` có mục `0,5 ≤ scanScore < 0,9`; `auditService.findByCase(caseId)` không có `HIDE_CONTENT` với `commentId` | Giả định A1. Ngưỡng lấy từ hằng của module `ai` (`SUSPICIOUS_THRESHOLD`, `HIGH_THRESHOLD`). | `pendingReview`, `scanScore` |
| 4 | `allowedActions`: `canHideContent = heldByMe && modState = NORMAL`; `canReviewFlag = heldByMe && pendingReview` | — | `CaseView` |

### A04 — Ẩn bình luận (SC-004 E7.5–E7.6)

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.hideContent` → `ModerationWorkflowServiceImpl.hideContent` | `transactionTemplate.execute(...)` | `reason` trống → `400` | — |
| 2 `CaseResolutionServiceImpl.hideContentInCase` | S4; `commentService.findComment(k.commentId)` | `modState = HIDDEN` → `CONFLICT` | — |
| 3 | `postModerationService.hideCommentByModeration(commentId, actor.id, reason)` | M04: `comments.mod_state = HIDDEN` | Update `comments` |
| 4 | `auditService.moderation(HIDE_CONTENT, comment, case)` hoặc `both` | — | Insert `moderation_logs` |
| 5 | `userQueryService.getRestriction(authorId)`; HEAVY → `k.markBanRequest()`; `k.touch(now)` | Giả định A5 | — |
| 6 `ModerationWorkflowServiceImpl` | `pointsService.deductForContent(COMMENT, commentId)` | Trừ 3 điểm upvote đang hiệu lực | Commit → `200 MeasureResult(HIDE_CONTENT, HIDDEN)` |

### A05 — Xét bình luận AI ẩn (SC-006 E2–E5, SC-004 E14, E16)

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.reviewFlag` → `ModerationWorkflowServiceImpl.reviewFlag` | `transactionTemplate.execute(...)` | `violating = true` và `reason` trống → `400` | — |
| 2 `CaseResolutionServiceImpl.reviewFlagInCase` | S4; `commentService.findComment(k.commentId)`; `isPendingReview(k, comment)` | Sai → `CONFLICT` (SC-006 E6) | — |
| 3a Không vi phạm | `postModerationService.restoreAiHiddenComment(commentId, actor.id)` | HIDDEN → NORMAL (FR-07.03). Không trừ điểm, không nhật ký (A4). | Update `comments` |
| 3b Vi phạm | `auditService.moderation(HIDE_CONTENT, comment, case, reason)` | Giữ HIDDEN, không ẩn lặp (FR-07.04). Dòng nhật ký là dấu đã xét (A1). | Insert `moderation_logs` |
| 4 | 3b: `userQueryService.getRestriction(authorId)`; HEAVY → `k.markBanRequest()` (SC-006 E5.4). Rồi `k.touch(now)`. | Không tự tăng cảnh cáo (FR-07.05) | — |
| 5 `ModerationWorkflowServiceImpl` | 3b: `pointsService.deductForContent(COMMENT, commentId)` | DEC-241: chỉ trừ khi xác định vi phạm | Commit → `200 MeasureResult` |

SC-004 E14 gửi `flag-review` (`violating = true`) rồi `warnings` (`userId = authorId`). Cảnh cáo ghi `comment_id`.

### Kết luận của vụ bình luận

Theo S7. `MeasureSummary.commentHidden = true` khi nhật ký vụ có `HIDE_CONTENT` cho bình luận. Bình luận bị ẩn không tạo `appealable`. `appealable` chỉ đúng khi vụ có cảnh cáo hoặc ban của tác giả. Thông báo AI ẩn bình luận (FR-08.07) thuộc AUT-002, không gửi lại ở đây.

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

#### Ẩn bình luận trong vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant CS as CommentService
    participant PM as PostModerationService
    participant AU as AuditService
    participant UQ as UserQueryService
    participant PT as PointsService
    Note over C: POST /mod/reports/{caseId}/content-hide
    C->>W: hideContent(actor, caseId, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: hideContentInCase(actor, caseId, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>CS: findComment(k.commentId)
    CS-->>R: CommentRef comment
    alt comment.modState = HIDDEN
        R-->>W: CONFLICT, rollback
        W-->>C: lỗi
        Note over C: 409
    else NORMAL
        R->>PM: hideCommentByModeration(commentId, actor.id, reason)
        Note over PM: comments.mod_state = HIDDEN
        R->>AU: moderation(HIDE_CONTENT comment, case, reason) hoặc both
        R->>UQ: getRestriction(authorId)
        opt Tác giả đang HEAVY
            R->>K: markBanRequest()
        end
        R->>K: touch(now)
        R-->>W: ContentMeasureOutcome(COMMENT, commentId, authorId)
        W->>PT: deductForContent(COMMENT, commentId)
        Note over W: Commit, không thông báo lúc ẩn
        W-->>C: MeasureResult(HIDE_CONTENT, HIDDEN)
        Note over C: 200
    end
```

![Tuần tự server ẩn bình luận trong vụ](diagrams/M08-02-be-hide-comment-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/content-hide`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `hideContentInCase(actor, caseId, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `CommentService` — `findComment(k.commentId)`
7. `CommentService` → `CaseResolutionServiceImpl` — `CommentRef comment`
8. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT, rollback` · Nhánh `comment.modState = HIDDEN`
9. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
10. `CaseResolutionServiceImpl` → `PostModerationService` — `hideCommentByModeration(commentId, actor.id, reason)` · Nhánh `NORMAL`
11. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT comment, case, reason) hoặc both`
   - Ngữ cảnh: `comments.mod_state = HIDDEN`
12. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
13. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `NORMAL` → `Tác giả đang HEAVY`
14. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `NORMAL`
15. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(COMMENT, commentId, authorId)`
16. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(COMMENT, commentId)`
17. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `MeasureResult(HIDE_CONTENT, HIDDEN)`
   - Ngữ cảnh: `Commit, không thông báo lúc ẩn`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

#### Xét bình luận AI ẩn

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant CS as CommentService
    participant RR as ReportRepository
    participant AU as AuditService
    participant PM as PostModerationService
    participant UQ as UserQueryService
    participant PT as PointsService
    Note over C: POST /mod/reports/{caseId}/flag-review
    C->>W: reviewFlag(actor, caseId, violating, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: reviewFlagInCase(actor, caseId, violating, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>CS: findComment(k.commentId)
    CS-->>R: CommentRef comment
    R->>RR: findAiItems(caseId)
    RR-->>R: List Report
    R->>AU: findByCase(caseId)
    AU-->>R: List ModerationEntry
    alt Không chờ xét (không HIDDEN, không có mục AI 0.5 đến dưới 0.9, hoặc đã có HIDE_CONTENT)
        R-->>W: CONFLICT, rollback
        W-->>C: lỗi
        Note over C: 409
    else Đang chờ xét
        alt violating = false
            R->>PM: restoreAiHiddenComment(commentId, actor.id)
            Note over PM: HIDDEN sang NORMAL
            R->>K: touch(now)
            R-->>W: ReviewOutcome(violating = false)
        else violating = true
            R->>AU: moderation(HIDE_CONTENT comment, case, reason) hoặc both
            Note over R,AU: Giữ HIDDEN, dòng nhật ký là dấu đã xét
            R->>UQ: getRestriction(authorId)
            opt Tác giả đang HEAVY
                R->>K: markBanRequest()
            end
            R->>K: touch(now)
            R-->>W: ReviewOutcome(violating = true, deductPoints, banRequestMarked)
            W->>PT: deductForContent(COMMENT, commentId)
        end
        Note over W: Commit, không tự tăng cảnh cáo
        W-->>C: MeasureResult
        Note over C: 200
    end
```

![Tuần tự server xét bình luận AI ẩn](diagrams/M08-02-be-review-comment-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `reviewFlag(actor, caseId, violating, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/flag-review`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `reviewFlagInCase(actor, caseId, violating, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `CommentService` — `findComment(k.commentId)`
7. `CommentService` → `CaseResolutionServiceImpl` — `CommentRef comment`
8. `CaseResolutionServiceImpl` → `ReportRepository` — `findAiItems(caseId)`
9. `ReportRepository` → `CaseResolutionServiceImpl` — `List Report`
10. `CaseResolutionServiceImpl` → `AuditService` — `findByCase(caseId)`
11. `AuditService` → `CaseResolutionServiceImpl` — `List ModerationEntry`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT, rollback` · Nhánh `Không chờ xét (không HIDDEN, không có mục AI 0.5 đến dưới 0.9, hoặc đã có HIDE_CONTENT)`
13. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
14. `CaseResolutionServiceImpl` → `PostModerationService` — `restoreAiHiddenComment(commentId, actor.id)` · Nhánh `Đang chờ xét` → `violating = false`
15. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
   - Ngữ cảnh: `HIDDEN sang NORMAL`
16. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ReviewOutcome(violating = false)`
17. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT comment, case, reason) hoặc both` · Nhánh `Đang chờ xét` → `violating = true`
18. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
   - Ngữ cảnh: `Giữ HIDDEN, dòng nhật ký là dấu đã xét`
19. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Đang chờ xét` → `violating = true` → `Tác giả đang HEAVY`
20. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Đang chờ xét` → `violating = true`
21. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ReviewOutcome(violating = true, deductPoints, banRequestMarked)`
22. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(COMMENT, commentId)`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `MeasureResult` · Nhánh `Đang chờ xét`
   - Ngữ cảnh: `Commit, không tự tăng cảnh cáo`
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
18. `SanctionServiceImpl` → `SanctionPolicy` — `nextBanTerm(previous)` · Nhánh `Được ban` → `kind = ESCALATING`
19. `SanctionPolicy` → `SanctionServiceImpl` — `BanTerm (30 ngày, 90 ngày hoặc vĩnh viễn)`
20. `SanctionServiceImpl` → `Ban` — `issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)` · Nhánh `Được ban`
   - Ngữ cảnh: `PERMANENT bỏ leo thang (BR-35)`
21. `Ban` → `SanctionServiceImpl` — `Ban ban`
22. `SanctionServiceImpl` → `BanRepository` — `save(ban)`
23. `SanctionServiceImpl` → `AccountService` — `changeStatus(userId, BANNED, reason, ban.endsAt())`
24. `SanctionServiceImpl` → `AccountService` — `changeRole(userId, USER)` · Nhánh `Được ban` → `Người bị ban là MODERATOR`
25. `SanctionServiceImpl` → `AuditService` — `admin(REVOKE_MOD_ON_BAN entry)`
26. `SanctionServiceImpl` → `AuditService` — `moderation(BAN entry) hoặc both` · Nhánh `Được ban`
27. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `BanOutcome`
28. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
29. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BanOutcome`
30. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, BANNED, NotificationRefs.ban(banId))`
31. `ModerationWorkflowServiceImpl` → `EmailQueueService` — `enqueue(userId, BANNED, appealLink)`
32. `ModerationWorkflowServiceImpl` → `OwnerSuccessionService` — `handleOwnerUnavailable(userId)`
33. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResult`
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
| SC-004 E7, SC-007 E1 | C81 NORMAL, 3 điểm upvote; Ẩn rồi Có xử lý | `200`, `200` | `comments.mod_state = HIDDEN`; log `HIDE_CONTENT`; trừ 3 điểm; kết luận ACTION_TAKEN; Bình nhận chi tiết **không** có đường khiếu nại; người báo cáo không nhận thông báo |
| SC-006 E2 | C81 AI 0,7 chờ xét; Không vi phạm | `200 (KEEP_CONTENT, NORMAL)` | NORMAL; không trừ điểm; không log; vụ Mở |
| SC-006 E3, SC-004 E16 | Vi phạm, không cảnh cáo | `200 (CONFIRM_VIOLATION, HIDDEN)` | Giữ HIDDEN; log `HIDE_CONTENT` (dấu A1); trừ điểm; số cảnh cáo không đổi |
| SC-006 E4, SC-004 E14 | Vi phạm rồi cảnh cáo Bình 2/LIGHT | `200`, `201` | Như trên; cảnh cáo `comment_id = 81`, 3/MEDIUM; kết luận Có xử lý có đường khiếu nại vì có cảnh cáo |
| SC-006 E5 | Vi phạm, Bình 5/HEAVY | `200`, `banRequestMarked = true` | HIDDEN; trừ điểm; `is_ban_request = true`; không cảnh cáo; vụ Mở |
| SC-006 E6, SC-004 E22 | Xét lần hai sau khi đã xác định vi phạm | `409 CONFLICT` | Không ghi (đã có dấu `HIDE_CONTENT`) |
| SC-007 E2 (bình luận) | Ẩn C81 đang HIDDEN do AI | `409 CONFLICT` | Không ghi; UI hướng dùng Xét |
| Giả định A1 (kiểm triển khai) | C81 AI ẩn với điểm 0,95 (không vào hàng chờ) rồi bị người dùng báo cáo | `GET` trả `pendingReview = false`; `content-hide` `409` | Không ghi |
| SC-005 E4 | Kết luận Có xử lý sau khi ẩn bình luận | `200` | `appealable = false` |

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
    participant CS as CommentService
    participant O as PostModerationService
    participant AU as AuditService
    participant UQ as UserQueryService
    participant PT as PointsService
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
    MC->>W: hideContent(actor, caseId, reason)
    W->>R: hideContentInCase(actor, caseId, reason)
    Note over R,CR: Giao dịch riêng cho biện pháp
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase
    R->>K: requireHeldBy(actor.id, now)
    break Đã kết luận hoặc không còn quyền giữ
        K-->>R: CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT
        Note over R: rollback
    end
    R->>CS: findComment(commentId)
    CS-->>R: CommentRef (modState NORMAL)
    R->>O: hideCommentByModeration(commentId, actor.id, reason)
    O-->>R: nội dung đã ẩn
    R->>AU: moderation(HIDE_CONTENT) hoặc both khi actor là Admin
    R->>UQ: getRestriction(authorId)
    UQ-->>R: UserRestriction
    opt Tác giả đang HEAVY (từ 5 cảnh cáo)
        R->>K: markBanRequest()
    end
    R->>K: touch(now)
    R-->>W: ContentMeasureOutcome(COMMENT, contentId, authorId, expiresAt)
    W->>PT: deductForContent(COMMENT, contentId)
    W-->>MC: 200 MeasureResult sau commit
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

![Hành trình server dùng trong báo cáo](diagrams/M08-02-be-report-journey.svg)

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
15. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
16. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `hideContentInCase(actor, caseId, reason)`
17. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
18. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
19. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
20. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
21. `CaseResolutionServiceImpl` → `CommentService` — `findComment(commentId)`
22. `CommentService` → `CaseResolutionServiceImpl` — `CommentRef (modState NORMAL)`
23. `CaseResolutionServiceImpl` → `PostModerationService` — `hideCommentByModeration(commentId, actor.id, reason)`
24. `PostModerationService` → `CaseResolutionServiceImpl` — `nội dung đã ẩn`
25. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT) hoặc both khi actor là Admin`
26. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
27. `UserQueryService` → `CaseResolutionServiceImpl` — `UserRestriction`
28. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Tác giả đang HEAVY (từ 5 cảnh cáo)`
29. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
30. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(COMMENT, contentId, authorId, expiresAt)`
31. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(COMMENT, contentId)`
32. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 MeasureResult sau commit`
33. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
34. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
35. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
36. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
37. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
38. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
39. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
40. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
41. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->
