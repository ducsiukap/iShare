<!-- [Vietnamese Doc] Chi tiết triển khai — biến thể vụ báo cáo bài viết. Bản nháp. -->

# M08-01 — Xử lý vụ báo cáo bài viết: chi tiết triển khai

| Mục | Nội dung |
|---|---|
| Biến thể | Vụ có `targetType = POST`, đích là bài P81 của Bình (SC-M08 D-CASE) |
| Actor | Mod (ACT-008); Admin (ACT-007) đi cùng đường (SC-004 E29, E32) |
| Kích hoạt | Actor mở `/mod/reports` và chọn vụ (SC-004 M1) |
| Phạm vi | Hàng chờ, chi tiết, nhận giữ, Ẩn bài, Xét bài Bị gắn cờ, Cảnh cáo, Ban hoặc Ban vĩnh viễn, Kết luận |
| Tiền điều kiện | Vụ OPEN về một bài; actor được thấy vụ (không tự nhắm, không phải Mod khác khi actor là Mod) |
| Kết quả | Vụ và mọi báo cáo Mở chuyển Đã xử lý cùng kết luận; nhật ký bất biến; người báo cáo chỉ nhận lời cảm ơn lúc gửi, không nhận kết quả; tác giả được báo ngay khi bài bị ẩn (có đường khiếu nại), nhận chi tiết khi Có xử lý |
| Baseline | FR-M08 v1.7 (Đã chốt), US-M08 (Chờ duyệt), SC-M08 v1.5 (Đang soạn), ARCH-001 v0.5 (chờ duyệt) |

[Chi tiết dùng chung](../M08_common/M08-00-common-detail.md) · [Phân tích và thiết kế tĩnh](M08-01-post-report-analysis-design.md) · [Report](M08-01-post-report.md)

## Yêu cầu và hợp đồng thiết kế

| SC nhánh | Yêu cầu | Thao tác | HTTP |
|---|---|---|---|
| SC-004 M1–M2, SC-002 | FR-02.01/02/06/07/08/09, BR-06/07/46 | A01 | `GET /mod/reports` |
| SC-004 M3–M4, E1, SC-002 M3–M4 | FR-04.01–.10, FR-03.08, BR-11/15/19 | A02 | `GET /mod/reports/{caseId}` |
| SC-004 M3, E2, E3, SC-003 | FR-03.01/02/05/07/09 | A03 | `POST …/claim` |
| SC-004 E6, SC-007 M, E2–E7 | FR-06.01/03/05/06, FR-M12-02.10/11, BR-16 | A04 | `POST …/content-hide` |
| SC-004 E13, E22, SC-006 M, E1, E6 | FR-07.01/02/05/06/07 | A05 | `POST …/flag-review` |
| SC-004 E28 | FR-07.02, FR-07.05, FR-10.01 | A05 rồi A06 | `flag-review` rồi `warnings` |
| SC-004 E8, E23, E24, SC-008 | FR-10.01–.11, FR-14.11, BR-28/29/36 | A06 | `POST …/warnings` |
| SC-004 E9, E10, E25, SC-010 | FR-14.01–.14, BR-34/35/52 | A07 | `POST …/bans` |
| SC-004 M5–M6, E4, E5, E15, E26, SC-005 M, E1–E3 | FR-05.01–.11, FR-16.01, BR-10/12/13/14 | A09 | `POST …/conclude` |
| SC-004 E19, E20 | FR-03.03/04/08, BR-09/48 | Guard S4 | mọi lệnh |

**Sơ đồ lớp client.** Dùng [sơ đồ client dùng chung](../M08_common/M08-00-common-detail.md#lớp-client-dùng-chung). Biến thể bài dùng `CaseTargetPreview.outPost: PostCard` và hai nút `subHideContent`, `subReviewFlag`.

![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)

**Sơ đồ lớp server hợp nhất.** Mỗi interface service có lớp `…Impl` trong `service.impl` cùng nhánh package (ARCH §5.3). Các interface đánh dấu module là ranh giới gọi xuống module sở hữu.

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
        -postQueryService: PostQueryService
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
        -postQueryService: PostQueryService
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
        -Long? postId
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
        -Long? postId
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
    class PostQueryService {
        <<interface M03>>
        +findPost(postId: long) Optional~PostRef~
        +findPosts(postIds: Collection~Long~) Map
        +getForModeration(kind: ContentKind, contentId: long) ReviewView
    }
    class PostModerationService {
        <<interface M03>>
        +hideByModeration(postId: long, actorId: long, reason: String) void
        +resolveFlag(postId: long, actorId: long, violating: boolean) void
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
    note for ReportTargetResolver "POST: tác giả bài"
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
    ReportTargetResolver ..> PostQueryService
    ReportQueueServiceImpl ..> PostQueryService
    CaseResolutionServiceImpl ..> PostQueryService
```

![Sơ đồ lớp server biến thể bài viết](diagrams/M08-01-server-classes.svg)

**Payload riêng của biến thể.**

```http
POST /api/v1/mod/reports/81/content-hide
Content-Type: application/json

{ "reason": "Quấy rối" }
```

```json
{ "caseId": 81, "measure": "HIDE_CONTENT", "targetState": "HIDDEN", "expiresAt": "2026-11-09T03:30:00Z" }
```

```http
POST /api/v1/mod/reports/81/flag-review
Content-Type: application/json

{ "violating": false, "reason": null }
```

```json
{ "caseId": 81, "measure": "KEEP_CONTENT", "targetState": "NORMAL", "expiresAt": "2026-11-09T03:30:00Z" }
```

`reason` bắt buộc khi `violating = true` (dòng nhật ký cần lý do, BR-39), tùy chọn khi giữ bài. Phần `target` của `CaseView`:

```json
{ "kind": "POST", "postId": 81, "title": "…", "body": "…", "modState": "FLAGGED", "publishState": "PUBLISHED", "isAnonymous": false, "authorId": 501, "archived": false }
```

## Thực thi theo thứ tự gọi

Hàng chờ (S1), nhận giữ (S3), guard (S4), cảnh cáo (S5), ban (S6) và kết luận (S7) theo [giai đoạn dùng chung](../M08_common/M08-00-common-detail.md#4-giai-đoạn-theo-thứ-tự-hành-trình). Phần dưới là bước riêng của bài.

### A02 — Đích bài trong chi tiết vụ

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ReportTargetResolver.resolve(k)` | `postQueryService.findPost(k.postId)` rồi `userQueryService.findSummary(post.authorId)` | Bài không còn (đã xóa hẳn) vẫn có `PostRef` lưu trữ theo BR-15. Nếu M03 không trả → `NOT_FOUND`. | `ReportSubject(POST, postId, authorId, role, POST, postId)` |
| 2 `ReportQueueServiceImpl.getCase` | `postQueryService.getForModeration(POST, k.postId)` | Nội dung hoặc bản lưu, kể cả Tự ẩn và đã xóa; đọc trong ngữ cảnh vụ sau khi đã kiểm phạm vi; endpoint công khai kiểm quyền riêng | `ReviewView` |
| 3 | Tính `allowedActions` | `canHideContent = heldByMe && modState ∈ {NORMAL, FLAGGED}`; `canReviewFlag = heldByMe && modState = FLAGGED`; `warnSubjects` = tác giả và người báo cáo (bỏ Admin, bỏ chính actor, bỏ Mod khi actor là Mod); `canBan = heldByMe` và tác giả không phải Admin | `CaseView` |

### A04 — Ẩn bài (SC-004 E6, SC-007)

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.hideContent` | `@Valid HideContentRequest(reason)` | `reason` trống → `400` | — |
| 2 `ModerationWorkflowServiceImpl.hideContent` | `transactionTemplate.execute(...)` | Mở giao dịch | — |
| 3 `CaseResolutionServiceImpl.hideContentInCase` | S4: `findByIdForUpdate(caseId)`, `canSee`, `k.requireHeldBy(actor.id, now)` | Lỗi → `CASE_ALREADY_CONCLUDED` hoặc `CONFLICT`, rollback | — |
| 4 | `k.targetType` | Không phải POST hoặc COMMENT → `CONFLICT` | — |
| 5 | `postQueryService.findPost(k.postId)` | `modState = HIDDEN` → `CONFLICT` (FR-06.05, SC-007 E2) | — |
| 6 | `postModerationService.hideByModeration(postId, actor.id, reason)` | M03: `mod_state = HIDDEN`. Không xóa bài (BR-16). | Update `posts` |
| 7 | `auditService.moderation(ModerationEntry.of(actor.id, HIDE_CONTENT, reason).post(postId).targetUser(authorId).reportCase(caseId))`, hoặc `both(...)` khi actor là Admin | — | Insert `moderation_logs` |
| 8 | `userQueryService.getRestriction(authorId)`; nếu mức là HEAVY thì `k.markBanRequest()` | Giả định A5 (FR-14.11) | `is_ban_request = true` |
| 8b | `k.touch(now)` | `lastHolderActionAt = now` | Flush khi commit |
| 9 `ModerationWorkflowServiceImpl` | `pointsService.deductForContent(POST, postId)` | M12 trừ điểm từ upvote đang hiệu lực (5 Post Star × 2 = 10), đặt `is_points_deducted`, `deducted_points = 10`; không trừ lần hai | Update `users`, `posts` |
| 10 | `notificationService.notify(authorId, POST_HIDDEN, NotificationRefs.postHidden(postId, reason))` | Báo tác giả ngay, kèm lý do và đường khiếu nại; không lộ người báo cáo (BR-14). Bài ẩn danh vẫn gửi cho tác giả thật (chốt 2026-12-11) | Insert `notifications` |
| 11 | Commit; sau commit M07 đẩy SSE | — | `200 MeasureResult(HIDE_CONTENT, HIDDEN)` |

### A05 — Xét bài Bị gắn cờ (SC-004 E13, E28, SC-006)

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.reviewFlag` | `@Valid ReviewFlagRequest(violating, reason)` | `violating = true` và `reason` trống → `400` | — |
| 2 `ModerationWorkflowServiceImpl.reviewFlag` | `transactionTemplate.execute(...)` | — | — |
| 3 `CaseResolutionServiceImpl.reviewFlagInCase` | S4; `postQueryService.findPost(k.postId)` | `modState ≠ FLAGGED` → `CONFLICT` (FR-07.07, SC-004 E22) | — |
| 4 | `postModerationService.resolveFlag(postId, actor.id, violating)` | `violating = false`: FLAGGED → NORMAL (FR-07.01). `violating = true`: FLAGGED → HIDDEN (FR-07.02). | Update `posts` |
| 5 | Nếu `violating`: `auditService.moderation(HIDE_CONTENT …)` | Giữ bài không ghi nhật ký (giả định A4) | Insert `moderation_logs` khi ẩn |
| 6 | Nếu `violating` và `userQueryService.getRestriction(authorId)` là HEAVY: `k.markBanRequest()`; rồi `k.touch(now)` | Không tự tăng cảnh cáo (FR-07.05); giả định A5 | — |
| 7 `ModerationWorkflowServiceImpl` | Nếu `violating`: `pointsService.deductForContent(POST, postId)`; `notificationService.notify(authorId, POST_HIDDEN, NotificationRefs.postHidden(postId, reason))` | Báo tác giả ngay kèm đường khiếu nại (chốt 2026-12-11) | Commit → `200 MeasureResult(CONFIRM_VIOLATION, HIDDEN)` hoặc `(KEEP_CONTENT, NORMAL)` |

Với SC-004 E28 (ẩn bài và cảnh cáo tác giả), client gửi hai lệnh nối tiếp: `flag-review` (`violating = true`) rồi `warnings` (`userId = authorId`). Mỗi lệnh có giao dịch riêng. Cảnh cáo dùng `ContentKind.POST` và `contentId = postId`.

### Kết luận của vụ bài

Theo S7. `MeasureSummary` lấy `postHidden = true` khi `auditService.findByCase(caseId)` có `HIDE_CONTENT` với `postId`. Khi đó `appealable = true` và thông báo cho tác giả có đường khiếu nại bài bị gỡ (FR-05.11). Với bài ẩn danh, thông báo vẫn gửi cho `authorId` thật và không lộ người báo cáo (BR-14).

## Biểu đồ

### Tuần tự client

Biến thể dùng ba tuần tự client chung. Ở bước áp biện pháp, `mode` là `HIDE_CONTENT`, `REVIEW_FLAG`, `WARN` hoặc `BAN`, với hàm `hideCaseContent`, `reviewCaseFlag`, `warnInCase`, `banInCase`.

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

Giai đoạn chung: [hàng chờ và chi tiết](../M08_common/M08-00-common-detail.md#server-hàng-chờ-và-chi-tiết-vụ), [nhận xử lý](../M08_common/M08-00-common-detail.md#server-nhận-xử-lý), [cảnh cáo](../M08_common/M08-00-common-detail.md#server-cảnh-cáo-trong-vụ), [ban](../M08_common/M08-00-common-detail.md#server-ban-trong-vụ), [kết luận](../M08_common/M08-00-common-detail.md#server-kết-luận-vụ).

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

#### Ẩn bài trong vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant PQ as PostQueryService
    participant PM as PostModerationService
    participant AU as AuditService
    participant UQ as UserQueryService
    participant PT as PointsService
    participant N as NotificationService
    Note over C: POST /mod/reports/{caseId}/content-hide
    C->>W: hideContent(actor, caseId, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: hideContentInCase(actor, caseId, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    alt RESOLVED hoặc không còn giữ
        K-->>R: CASE_ALREADY_CONCLUDED hoặc CONFLICT
        R-->>W: lỗi, rollback
        W-->>C: lỗi
        Note over C: 409
    else Đang giữ
        R->>PQ: findPost(k.postId)
        PQ-->>R: PostRef post
        alt post.modState = HIDDEN
            R-->>W: CONFLICT, rollback
            W-->>C: lỗi
            Note over C: 409
        else NORMAL hoặc FLAGGED
            R->>PM: hideByModeration(postId, actor.id, reason)
            Note over PM: posts.mod_state = HIDDEN
            R->>AU: moderation(HIDE_CONTENT post, case, reason) hoặc both
            R->>UQ: getRestriction(authorId)
            opt Tác giả đang HEAVY
                R->>K: markBanRequest()
            end
            R->>K: touch(now)
            R-->>W: ContentMeasureOutcome(POST, postId, authorId, banRequestMarked)
            W->>PT: deductForContent(POST, postId)
            W->>N: notify(authorId, POST_HIDDEN, postHidden(postId, reason))
            Note over W: Commit, sau commit M07 đẩy SSE
            W-->>C: MeasureResult(HIDE_CONTENT, HIDDEN)
            Note over C: 200
        end
    end
```

![Tuần tự server ẩn bài trong vụ](diagrams/M08-01-be-hide-post-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/content-hide`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `hideContentInCase(actor, caseId, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED hoặc CONFLICT` · Nhánh `RESOLVED hoặc không còn giữ`
7. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
8. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
9. `CaseResolutionServiceImpl` → `PostQueryService` — `findPost(k.postId)` · Nhánh `Đang giữ`
10. `PostQueryService` → `CaseResolutionServiceImpl` — `PostRef post`
11. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT, rollback` · Nhánh `Đang giữ` → `post.modState = HIDDEN`
12. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
13. `CaseResolutionServiceImpl` → `PostModerationService` — `hideByModeration(postId, actor.id, reason)` · Nhánh `Đang giữ` → `NORMAL hoặc FLAGGED`
14. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT post, case, reason) hoặc both`
   - Ngữ cảnh: `posts.mod_state = HIDDEN`
15. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
16. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Đang giữ` → `NORMAL hoặc FLAGGED` → `Tác giả đang HEAVY`
17. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Đang giữ` → `NORMAL hoặc FLAGGED`
18. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(POST, postId, authorId, banRequestMarked)`
19. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(POST, postId)`
20. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_HIDDEN, postHidden(postId, reason))`
21. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `MeasureResult(HIDE_CONTENT, HIDDEN)`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

#### Xét bài Bị gắn cờ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant PQ as PostQueryService
    participant PM as PostModerationService
    participant AU as AuditService
    participant UQ as UserQueryService
    participant PT as PointsService
    participant N as NotificationService
    Note over C: POST /mod/reports/{caseId}/flag-review
    C->>W: reviewFlag(actor, caseId, violating, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: reviewFlagInCase(actor, caseId, violating, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>PQ: findPost(k.postId)
    PQ-->>R: PostRef post
    alt post.modState khác FLAGGED
        R-->>W: CONFLICT, rollback
        W-->>C: lỗi
        Note over C: 409
    else Đang FLAGGED
        R->>PM: resolveFlag(postId, actor.id, violating)
        alt violating = false
            Note over PM: FLAGGED sang NORMAL, không ghi nhật ký
            R->>K: touch(now)
            R-->>W: ReviewOutcome(violating = false)
        else violating = true
            Note over PM: FLAGGED sang HIDDEN
            R->>AU: moderation(HIDE_CONTENT post, case, reason) hoặc both
            R->>UQ: getRestriction(authorId)
            opt Tác giả đang HEAVY
                R->>K: markBanRequest()
            end
            R->>K: touch(now)
            R-->>W: ReviewOutcome(violating = true, deductPoints, banRequestMarked)
            W->>PT: deductForContent(POST, postId)
            W->>N: notify(authorId, POST_HIDDEN, postHidden(postId, reason))
        end
        Note over W: Commit, không tự tăng cảnh cáo
        W-->>C: MeasureResult
        Note over C: 200
    end
```

![Tuần tự server xét bài bị gắn cờ](diagrams/M08-01-be-review-post-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `reviewFlag(actor, caseId, violating, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/flag-review`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `reviewFlagInCase(actor, caseId, violating, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `PostQueryService` — `findPost(k.postId)`
7. `PostQueryService` → `CaseResolutionServiceImpl` — `PostRef post`
8. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT, rollback` · Nhánh `post.modState khác FLAGGED`
9. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
10. `CaseResolutionServiceImpl` → `PostModerationService` — `resolveFlag(postId, actor.id, violating)` · Nhánh `Đang FLAGGED`
11. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Đang FLAGGED` → `violating = false`
   - Ngữ cảnh: `FLAGGED sang NORMAL, không ghi nhật ký`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ReviewOutcome(violating = false)`
13. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT post, case, reason) hoặc both` · Nhánh `Đang FLAGGED` → `violating = true`
   - Ngữ cảnh: `FLAGGED sang HIDDEN`
14. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
15. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Đang FLAGGED` → `violating = true` → `Tác giả đang HEAVY`
16. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Đang FLAGGED` → `violating = true`
17. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ReviewOutcome(violating = true, deductPoints, banRequestMarked)`
18. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(POST, postId)`
19. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_HIDDEN, postHidden(postId, reason))`
20. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `MeasureResult` · Nhánh `Đang FLAGGED`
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
| SC-004 M1–M6 | K81 về P81, 3 báo cáo (Lan, Chi, AI), chưa giữ; Mai nhận, Bác bỏ “Không đủ căn cứ vi phạm” | `200` ở mỗi bước | Vụ RESOLVED, `DISMISSED`; log `CONCLUDE_CASE`; Lan, Chi không nhận thông báo (đã nhận lời cảm ơn lúc gửi); Bình không nhận; UI về hàng chờ |
| SC-004 E1 | Mai đã giữ | `GET 200`; claim không cần | `last_holder_action_at = T` |
| SC-004 E6, SC-007 M2 | P81 NORMAL, lý do “Quấy rối” | `200 MeasureResult(HIDE_CONTENT)` | `posts.mod_state = HIDDEN`; log `HIDE_CONTENT`; điểm Bình 100 → 90, `deducted_points = 10`; vụ vẫn Mở; không thông báo |
| SC-007 E2, SC-004 E21 | P81 đã HIDDEN | `409 CONFLICT` | Không ghi; hộp thoại hiện lỗi |
| SC-007 E3 | Yêu cầu xóa bài | — | Không có endpoint xóa (BR-16); UI không có nút xóa |
| SC-004 E13, SC-006 M | P81 FLAGGED, Giữ bài | `200 MeasureResult(KEEP_CONTENT, NORMAL)` | `mod_state = NORMAL`; số cảnh cáo không đổi; không log; vụ Mở |
| SC-006 E1 | P81 FLAGGED, Ẩn bài | `200 (CONFIRM_VIOLATION, HIDDEN)` | HIDDEN; log; trừ điểm |
| SC-004 E28, SC-006 E11 | FLAGGED 0,7, ẩn rồi cảnh cáo Bình 2/LIGHT | `200`, rồi `201` | HIDDEN, trừ 10 điểm; cảnh cáo `post_id = P81`, 3/MEDIUM, `probation_ends_at = T + 10 × 24 giờ`; `WARNING_ISSUED` |
| SC-004 E22, SC-006 E6 | P81 không còn FLAGGED | `409 CONFLICT` | Không ghi |
| Giả định A5 (FR-14.11) | Ẩn P81 khi Bình 5/HEAVY | `200`, `banRequestMarked = true` | HIDDEN; `is_ban_request = true`; không có cảnh cáo mới |
| SC-004 E8 | Cảnh cáo Bình | `201` | Như S5; `warnings.post_id = 81` |
| SC-004 E23 | Bình HEAVY | `409 BAN_REQUIRED` | `is_ban_request = true` đã commit |
| SC-004 E24 | Mai cảnh cáo reporter Hoa (Mod) | `403 FORBIDDEN` | Không ghi |
| SC-004 E9, E10 | Ban, Ban vĩnh viễn Bình | `201` | Như S6 |
| SC-004 E15 | Có xử lý sau khi ẩn P81 | `200` | Bình nhận `REPORT_RESULT_SUBJECT` có lý do, “bài bị ẩn”, đường khiếu nại; reporter nhận “đã có biện pháp xử lý” |
| SC-004 E19 | Hoa giữ K81, Mai gửi ẩn bài | `409 CONFLICT` | Không ghi |
| SC-004 E29 | Admin An giải quyết | `200` | Log ghi cả `moderation_logs` và `admin_logs` (`both`) |
| SC-004 E32 | Admin An xử lý vụ về bài của Mod Hoa | `200` | Mod khác không thấy vụ trong hàng chờ |
| SC-004 E33 | Admin An mở vụ về bài của chính An | `404` | Không trả dữ liệu |
| FR-04.06 (kiểm triển khai) | P81 ẩn danh | `200` | `CaseView.target.isAnonymous = true`, `subject` là tác giả thật |
| BR-15 (kiểm triển khai) | P81 đã bị tác giả xóa | `200` | `archived = true`, hiện bản lưu, nhãn “Bản lưu” |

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
    participant PQ as PostQueryService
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
    R->>PQ: findPost(postId)
    PQ-->>R: PostRef (modState NORMAL hoặc FLAGGED)
    R->>O: hideByModeration(postId, actor.id, reason)
    O-->>R: nội dung đã ẩn
    R->>AU: moderation(HIDE_CONTENT) hoặc both khi actor là Admin
    R->>UQ: getRestriction(authorId)
    UQ-->>R: UserRestriction
    opt Tác giả đang HEAVY (từ 5 cảnh cáo)
        R->>K: markBanRequest()
    end
    R->>K: touch(now)
    R-->>W: ContentMeasureOutcome(POST, contentId, authorId, expiresAt)
    W->>PT: deductForContent(POST, contentId)
    W->>N: notify(authorId, POST_HIDDEN, postHidden(postId, reason))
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

![Hành trình server dùng trong báo cáo](diagrams/M08-01-be-report-journey.svg)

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
21. `CaseResolutionServiceImpl` → `PostQueryService` — `findPost(postId)`
22. `PostQueryService` → `CaseResolutionServiceImpl` — `PostRef (modState NORMAL hoặc FLAGGED)`
23. `CaseResolutionServiceImpl` → `PostModerationService` — `hideByModeration(postId, actor.id, reason)`
24. `PostModerationService` → `CaseResolutionServiceImpl` — `nội dung đã ẩn`
25. `CaseResolutionServiceImpl` → `AuditService` — `moderation(HIDE_CONTENT) hoặc both khi actor là Admin`
26. `CaseResolutionServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
27. `UserQueryService` → `CaseResolutionServiceImpl` — `UserRestriction`
28. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Tác giả đang HEAVY (từ 5 cảnh cáo)`
29. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
30. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(POST, contentId, authorId, expiresAt)`
31. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(POST, contentId)`
32. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_HIDDEN, postHidden(postId, reason))`
33. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 MeasureResult sau commit`
34. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
35. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
36. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
37. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
38. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
39. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
40. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
41. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
42. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->
