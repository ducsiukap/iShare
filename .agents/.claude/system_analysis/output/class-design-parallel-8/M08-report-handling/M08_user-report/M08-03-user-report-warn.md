<!-- [Vietnamese Doc] Report riêng cho lựa chọn Cảnh cáo trong vụ báo cáo tài khoản (M08-03), gồm leo thang tới yêu cầu ban và Ban. Rút từ M08-03-user-report-detail.md và M08-00-common-detail.md. -->

# 5. Thiết kế theo module

## 5.x. M08 — Xử lý vụ báo cáo tài khoản bằng Cảnh cáo

- **Tác nhân:** `ACT-008` (Mod — cảnh cáo tài khoản `USER`) và `ACT-007` (Admin — cảnh cáo được cả Mod, ghi thêm nhật ký Admin). Không ai cảnh cáo được Admin (BR-M08-46).
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`) lọc loại đích **Tài khoản**, mở **Chi tiết vụ** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý**, rồi chọn **Cảnh cáo** trong hộp thoại xác nhận (`SCR-M08-04`). Người bị cảnh cáo là tài khoản bị báo cáo, hoặc một người báo cáo bị đánh giá là báo cáo ác ý (FR-M08-10.04). Kết quả tùy số lần cảnh cáo hiện có sau khi áp các lần giảm bậc đã đến hạn:
  - **Chưa HEAVY (dưới 5 lần):** lưu cảnh cáo mới, tăng số lần, tính lại mức và đặt lại thời gian thử thách (FR-M08-10.01–10.03).
  - **Đang HEAVY (từ 5 lần):** không ghi cảnh cáo mới; vụ được đánh dấu **yêu cầu ban** và lưu ngay, máy chủ trả `409 BAN_REQUIRED`; Mod/Admin chọn **Ban** để hoàn tất (FR-M08-10.10, FR-M08-14.11, BR-M08-36; ngưỡng 5 chốt 2026-12-11).
- **Sau yêu cầu ban:** vụ chỉ kết luận **Có xử lý** được khi đã ban (gửi kết luận Có xử lý trước khi ban nhận `409 BAN_REQUEST_PENDING`, không ghi gì); **Bác bỏ** vẫn được nếu Mod thấy không vi phạm (chốt 2026-12-11). Nếu Mod rời đi mà không ban, cờ yêu cầu ban vẫn lưu trên vụ, vụ tự nhả sau 30 phút và hiện nhãn `Yêu cầu ban` trong hàng chờ cho người khác nhận.
- **Ngoài phạm vi report này:** cổng bảo mật dùng chung, Ban chủ động không qua cảnh cáo, Ban vĩnh viễn, kết luận Bác bỏ. Xem [report tổng thể](M08-03-user-report.md) và [đặc tả triển khai](M08-03-user-report-detail.md).
- **Tài liệu căn cứ:** [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md) (FR-M08-10, FR-M08-14; BR-M08-28–30, 34–36, 46, 48), DEC-188, DEC-189, ARCH-001 §5.15.2, [phần dùng chung](../M08_common/M08-00-common-detail.md).

### 5.x.1. Quy tắc leo thang

| Số lần cảnh cáo | Mức | Thời gian thử thách (BR-M08-29) | Khi hết thử thách (BR-M08-30, DEC-188) |
|---|---|---|---|
| 0 | Sạch | — | — |
| 1–2 | `LIGHT` | 7 ngày | Về Sạch, 0 lần |
| 3–4 | `MEDIUM` | 10 ngày | Về `LIGHT`, 2 lần, thử thách 7 ngày tính từ lúc giảm |
| 5–6 | `HEAVY` | 15 ngày | Về `MEDIUM`, 4 lần, thử thách 10 ngày tính từ lúc giảm |
| Vi phạm tiếp khi đang HEAVY (5 lần) | — | — | Không ghi cảnh cáo; vụ thành **yêu cầu ban** (FR-M08-10.10, BR-M08-36) |

- "N ngày" là đủ N × 24 giờ. Cảnh cáo mới không đổi mức thì chỉ đặt lại thời gian thử thách của mức hiện tại (BR-M08-29).
- Ví dụ: cảnh cáo thứ 5 (lên HEAVY) lúc 09:00 01/10 → 09:00 16/10 về MEDIUM, 4 lần → 09:00 26/10 về LIGHT, 2 lần → 09:00 02/11 về Sạch; một cảnh cáo ngày 20/10 đưa người đó từ 4 lên 5 lần, tức HEAVY lại.
- Vì chặn từ 5 lần (chốt 2026-12-11, theo FR-M08-10.10 và SC-M08), số lần thực tế tối đa là 5; khoảng "5–6" của BR-M08-28 và ví dụ "cảnh cáo thứ 6" trong DEC-188 không còn xảy ra.
- Thời hạn Ban theo số lần đã bị ban (BR-M08-34): chưa từng → 30 ngày; 1 lần → 90 ngày; từ 2 lần → vĩnh viễn. Không ban chồng khi đang có ban hiệu lực (BR-M08-52).

### 5.x.2. Biểu đồ lớp

#### Phía client

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`): giữ `filter` (loại đích) và `page`; hiện bảng vụ với nhãn người giữ và nhãn `Yêu cầu ban`; `openCase(caseId)` mở chi tiết.
  - `ModReportCasePage` (`/mod/reports/:id`): giữ `caseId`, `currentCase`, `dialogMode`, `actionError`, `submitting`; `handleClaim()` nhận vụ, `openDialog(mode)` mở hộp thoại, `submitDecision(draft)` gửi lệnh, `handleActionError(error)` xử lý `BAN_REQUIRED` bằng cách tải lại vụ và mở bước Ban.
  - `CaseTargetPreview`: hồ sơ tóm tắt tài khoản kèm số lần, mức cảnh cáo, hạn thử thách, tình trạng ban (`SubjectView`).
  - `CaseActionLog`: nhật ký các thao tác đã làm trong chính vụ này kèm tên người làm, lý do, thời điểm, để người nhận vụ sau biết việc đã làm (chốt 2026-12-11).
  - `CaseActionPanel`: nút **Nhận xử lý**, **Cảnh cáo**, **Ban** theo `allowed: AllowedActions`; hiện nhãn `Yêu cầu ban` khi `banRequested = true`.
  - `CaseDecisionDialog` (`SCR-M08-04`): ở chế độ Cảnh cáo cho chọn người bị cảnh cáo trong `warnSubjects`; ở chế độ Ban cho chọn hình thức; lý do bắt buộc; dữ liệu gom trong `DecisionDraft`.
- **Tầng gọi API (`API`):** `AdministrationApi` (`getReportCases`, `getReportCase`, `claimCase`, `warnInCase`, `banInCase`) qua `SharedApi.apiFetch`.
- **Tầng dữ liệu:** `CaseRow`, `CaseView`, `SubjectView`, `AllowedActions`, `ClaimResult`, `WarningResult`, `BanResult`, `ApiError`.

```mermaid
classDiagram
    direction TB
    class ModReportsPage {
        <<page>>
        -QueueFilter filter
        -number page
        -PageResponse~CaseRow~? queueData
        +onFilterChange(filter: QueueFilter) void
        +onPageChange(page: number) void
        +openCase(caseId: number) void
    }
    class ModReportCasePage {
        <<page>>
        -number caseId
        -CaseView? currentCase
        -DialogMode? dialogMode
        -ApiError? actionError
        -boolean submitting
        +handleClaim() void
        +openDialog(mode: DialogMode) void
        +submitDecision(draft: DecisionDraft) void
        +handleActionError(error: ApiError) void
    }
    class CaseTargetPreview {
        <<component>>
        -DescriptionList outUser
        -SubjectView subject
    }
    class CaseActionLog {
        <<component>>
        -DataTable~CaseActionRow~ outActions
        -CaseActionRow[] actions
    }
    class CaseActionPanel {
        <<component>>
        -Button subClaim
        -Button subWarn
        -Button subBan
        -StatusLabel outBanRequest
        -AllowedActions allowed
        -boolean heldByMe
        -boolean banRequested
        +onClaim() void
        +onOpen(mode: DialogMode) void
    }
    class CaseDecisionDialog {
        <<component>>
        -Radio~number~ inSubject
        -Radio~string~ inChoice
        -TextArea inReason
        -InlineAlert outError
        -DialogMode mode
        -SubjectOption[] subjects
        -DecisionDraft draft
        -FieldError[] errors
        +onConfirm(draft: DecisionDraft) void
        +onCancel() void
        +setError(error: ApiError) void
    }
    class DecisionDraft {
        +DialogMode mode
        +string? choice
        +number? userId
        +string reason
    }
    class AdministrationApi {
        <<module>>
        -http: SharedApi
        +getReportCases(filter: QueueFilter, page: number) PageResponse~CaseRow~
        +getReportCase(caseId: number) CaseView
        +claimCase(caseId: number) ClaimResult
        +warnInCase(caseId: number, userId: number, reason: string) WarningResult
        +banInCase(caseId: number, kind: BanCommandKind, reason: string) BanResult
        +concludeCase(caseId: number, conclusion: ReportConclusion, reason: string) ConclusionResult
    }
    class SharedApi {
        <<module>>
        +API_BASE: string
        -authStore: AuthStore
        +apiFetch(path: string, options?: RequestOptions) T
    }
    class CaseRow {
        +number id
        +string targetLabel
        +number priority
        +number reportCount
        +boolean banRequested
        +boolean hasMeasures
        +HoldState holdState
    }
    class CaseView {
        +number id
        +ReportStatus status
        +boolean banRequested
        +HoldView hold
        +SubjectView subject
        +AllowedActions allowedActions
        +CaseActionRow[] actionLog
    }
    class SubjectView {
        +number userId
        +string displayName
        +UserRole role
        +WarningLevel warningLevel
        +number warningCount
        +string? probationEndsAt
        +boolean hasActiveBan
    }
    class AllowedActions {
        +boolean canClaim
        +WarnSubject[] warnSubjects
        +boolean canBan
        +boolean canConclude
        +boolean canConcludeActionTaken
    }
    class WarningResult {
        +number warningId
        +number userId
        +WarningLevel level
        +number warningCount
        +string probationEndsAt
        +string expiresAt
    }
    class BanResult {
        +number banId
        +number userId
        +BanKind kind
        +string? endsAt
        +string expiresAt
    }
    class ConclusionResult {
        +number caseId
        +ReportConclusion conclusion
        +string concludedAt
    }
    class ApiError {
        +number status
        +string code
        +string detail
        +boolean? banRequestMarked
    }
    ModReportsPage ..> ModReportCasePage : openCase
    ModReportsPage ..> AdministrationApi
    ModReportsPage o-- CaseRow
    ModReportCasePage *-- CaseTargetPreview
    ModReportCasePage *-- CaseActionPanel
    ModReportCasePage *-- CaseActionLog
    ModReportCasePage *-- CaseDecisionDialog
    CaseDecisionDialog *-- DecisionDraft
    ModReportCasePage ..> AdministrationApi
    ModReportCasePage --> CaseView
    ModReportCasePage ..> ApiError : BAN_REQUIRED
    CaseView *-- SubjectView
    CaseView *-- AllowedActions
    AdministrationApi --> SharedApi
    AdministrationApi ..> WarningResult
    AdministrationApi ..> BanResult
    AdministrationApi ..> ConclusionResult
```

[![Biểu đồ lớp client — Cảnh cáo tài khoản](diagrams/M08-03-warn-client-classes.svg)](diagrams/M08-03-warn-client-classes.svg)

#### Phía server

- **Tầng giao tiếp API (`Controller`):** `ModReportController` (`queue`, `getCase`, `claim`), `ModerationWorkflowController` (`warn`, `ban`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueServiceImpl`: hàng chờ, chi tiết vụ (hồ sơ và trạng thái cảnh cáo đã áp giảm bậc qua `UserQueryService.getRestriction`), nhận vụ.
  - `ModerationWorkflowServiceImpl`: không gắn `@Transactional`; mở giao dịch bằng `transactionTemplate`, commit cờ yêu cầu ban rồi mới trả `409 BAN_REQUIRED`; gửi thông báo cảnh cáo (`NotificationService`), và khi ban thì gửi thêm email (`EmailQueueService`) và chuyển Owner nhóm (`OwnerSuccessionService`).
  - `CaseResolutionServiceImpl`: khóa vụ, kiểm đang giữ vụ, kiểm người bị cảnh cáo thuộc vụ (đối tượng hoặc người báo cáo là người dùng), đánh dấu yêu cầu ban khi người bị cảnh cáo là đối tượng.
  - `SanctionServiceImpl`: kiểm phân cấp vai trò, khóa trạng thái cảnh cáo, tính leo thang bằng `SanctionPolicy`, lưu `Warning` / `Ban`, ghi nhật ký.
  - `SanctionPolicy` (ARCH §5.15.2, hằng số viết cứng theo DEC-090): `levelFor`, `probationFor`, `nextBanTerm`; đề xuất thêm `decay` và `isAtCeiling`.
  - `SanctionExpiryJob` (`workflow`, ARCH §5.15.2): `expireProbations()` giảm bậc người hết thử thách; `expireTemporaryBans()` kết thúc ban tạm.
- **Tầng truy xuất dữ liệu (`Repository`):** `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository`.
- **Tầng thực thể (`Entities`):** `ReportCase` (`requireHeldBy`, `touch`, `markBanRequest`), `Warning` (`issuedByStaff`), `Ban` (`issue`), cùng `WarningStatusView`, `UserRestriction` của M01.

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
        +warn(caseId: long, request: WarnRequest) WarningResult
        +ban(caseId: long, request: BanRequest) BanResult
    }
    class ReportQueueService {
        <<interface>>
        +queue(actor: CurrentUser, filter: QueueFilter, page: int, size: int) PageResponse~CaseRow~
        +getCase(actor: CurrentUser, caseId: long) CaseView
        +claim(actor: CurrentUser, caseId: long) ClaimResult
    }
    class ReportQueueServiceImpl {
        <<service>>
        -warningRepository: WarningRepository
        -auditService: AuditService
        -reportCaseRepository: ReportCaseRepository
        -reportRepository: ReportRepository
        -banRepository: BanRepository
        -reportTargetResolver: ReportTargetResolver
        -caseAccessPolicy: CaseAccessPolicy
        -userQueryService: UserQueryService
        -clock: Clock
        +queue(actor: CurrentUser, filter: QueueFilter, page: int, size: int) PageResponse~CaseRow~
        +getCase(actor: CurrentUser, caseId: long) CaseView
        +claim(actor: CurrentUser, caseId: long) ClaimResult
    }
    class ModerationWorkflowService {
        <<interface>>
        +warn(actor: CurrentUser, caseId: long, userId: long, reason: String) WarningResult
        +ban(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanResult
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
    }
    class CaseResolutionService {
        <<interface>>
        +warnInCase(actor: CurrentUser, caseId: long, userId: long, reason: String) WarnCaseOutcome
        +banInCase(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanOutcome
    }
    class CaseResolutionServiceImpl {
        <<service>>
        -reportCaseRepository: ReportCaseRepository
        -reportRepository: ReportRepository
        -reportTargetResolver: ReportTargetResolver
        -sanctionService: SanctionService
        -clock: Clock
        +warnInCase(actor: CurrentUser, caseId: long, userId: long, reason: String) WarnCaseOutcome
        +banInCase(actor: CurrentUser, caseId: long, kind: BanCommandKind, reason: String) BanOutcome
    }
    class SanctionService {
        <<interface>>
        +warn(actor: CurrentUser, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long) WarnOutcome
        +ban(actor: CurrentUser, userId: long, reportCase: ReportCase, kind: BanCommandKind, reason: String) BanOutcome
    }
    class SanctionServiceImpl {
        <<service>>
        -userQueryService: UserQueryService
        -accountService: AccountService
        -warningRepository: WarningRepository
        -banRepository: BanRepository
        -sanctionPolicy: SanctionPolicy
        -auditService: AuditService
        -clock: Clock
        +warn(actor: CurrentUser, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long) WarnOutcome
        +ban(actor: CurrentUser, userId: long, reportCase: ReportCase, kind: BanCommandKind, reason: String) BanOutcome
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
    class SanctionExpiryJob {
        <<workflow job>>
        -accountService: AccountService
        -sanctionPolicy: SanctionPolicy
        -clock: Clock
        +expireProbations() void
        +expireTemporaryBans() void
    }
    class ReportTargetResolver {
        <<service>>
        -userQueryService: UserQueryService
        +resolve(reportCase: ReportCase) ReportSubject
        +resolveAll(rows: List~CaseQueueRow~) Map
    }
    class CaseAccessPolicy {
        <<service>>
        +canSee(actor: CurrentUser, subject: ReportSubject) boolean
    }
    class ReportCaseRepository {
        <<repository>>
        +findOpenQueueRows(targetType: ReportTargetType) List~CaseQueueRow~
        +findDetailById(caseId: long) Optional~ReportCase~
        +findByIdForUpdate(caseId: long) Optional~ReportCase~
    }
    class ReportRepository {
        <<repository>>
        +findUserReporterIds(caseId: long) List~Long~
    }
    class WarningRepository {
        <<repository>>
        +save(warning: Warning) Warning
        +findCaseIdsHavingWarning(caseIds: Collection~Long~) Set~Long~
    }
    class BanRepository {
        <<repository>>
        +existsByBannedUserIdAndStatus(userId: long, status: BanStatus) boolean
        +countByBannedUserIdAndStatusIn(userId: long, statuses: List~BanStatus~) long
        +save(ban: Ban) Ban
        +findCaseIdsHavingBan(caseIds: Collection~Long~) Set~Long~
    }
    class UserQueryService {
        <<interface M01>>
        +findSummary(userId: long) Optional~UserSummary~
        +getRestriction(userId: long) UserRestriction
    }
    class AccountService {
        <<interface M01>>
        +getWarningStatusForUpdate(userId: long) WarningStatusView
        +applyWarningStatus(userId: long, warningCount: int, probationEndsAt: Instant) void
        +findExpiredProbationUserIds(now: Instant, limit: int) List~Long~
        +changeStatus(userId: long, status: AccountStatus, reason: String, banEndsAt: Instant) void
        +changeRole(userId: long, role: UserRole) void
    }
    class AuditService {
        <<interface common>>
        +moderation(entry: ModerationEntry) void
        +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        +admin(entry: AdminEntry) void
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
    class ReportCase {
        <<entity>>
        -Long id
        -ReportTargetType targetType
        -ReportStatus status
        -boolean isBanRequest
        -Long? reportedUserId
        -Long? holderId
        -Instant? lastHolderActionAt
        +claim(actorId: long, now: Instant) void
        +requireHeldBy(actorId: long, now: Instant) void
        +touch(now: Instant) void
        +markBanRequest() void
    }
    class Warning {
        <<entity>>
        -Long id
        -Long warnedUserId
        -Long? issuedById
        -String reason
        -WarningLevel levelAfter
        -Role targetRole
        -WarningStatus status
        -boolean isIssuedByAi
        -Instant issuedAt
        +issuedByStaff(issuerId: long, userId: long, reason: String, reportCase: ReportCase, kind: ContentKind, contentId: Long, levelAfter: WarningLevel, targetRole: Role, now: Instant)$ Warning
    }
    class Ban {
        <<entity>>
        -Long id
        -Long bannedUserId
        -Long bannedById
        -BanKind kind
        -Integer? duration
        -Role targetRole
        -BanStatus status
        -String reason
        -Instant startedAt
        +issue(kind: BanKind, durationDays: Integer, reason: String, reportCase: ReportCase, bannedUserId: long, bannedById: long, targetRole: Role, now: Instant)$ Ban
        +endsAt() Instant
    }
    class WarningStatusView {
        <<record M01>>
        +int count
        +WarningLevel level
        +Instant? probationEndsAt
    }
    class UserRestriction {
        <<record M01>>
        +int warningCount
        +WarningLevel level
        +Instant? probationEndsAt
        +boolean banned
    }
    ModReportController ..> ReportQueueService
    ModerationWorkflowController ..> ModerationWorkflowService
    ReportQueueService <|.. ReportQueueServiceImpl
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    SanctionService <|.. SanctionServiceImpl
    ReportQueueServiceImpl ..> ReportCaseRepository
    ReportQueueServiceImpl ..> WarningRepository : hasMeasures
    ReportQueueServiceImpl ..> AuditService : hasMeasures, actionLog
    ReportQueueServiceImpl ..> ReportTargetResolver
    ReportQueueServiceImpl ..> CaseAccessPolicy
    ReportQueueServiceImpl ..> UserQueryService : getRestriction
    ReportQueueServiceImpl ..> BanRepository
    ModerationWorkflowServiceImpl ..> CaseResolutionService : trong transactionTemplate
    ModerationWorkflowServiceImpl ..> NotificationService
    ModerationWorkflowServiceImpl ..> EmailQueueService
    ModerationWorkflowServiceImpl ..> OwnerSuccessionService
    CaseResolutionServiceImpl ..> ReportCaseRepository
    CaseResolutionServiceImpl ..> ReportRepository
    CaseResolutionServiceImpl ..> ReportTargetResolver
    CaseResolutionServiceImpl ..> SanctionService
    SanctionServiceImpl ..> SanctionPolicy : decay, isAtCeiling, levelFor, probationFor, nextBanTerm
    SanctionServiceImpl ..> UserQueryService
    SanctionServiceImpl ..> AccountService
    SanctionServiceImpl ..> WarningRepository
    SanctionServiceImpl ..> BanRepository
    SanctionServiceImpl ..> AuditService
    SanctionExpiryJob ..> AccountService : applyWarningStatus
    SanctionExpiryJob ..> SanctionPolicy : decay
    AccountService ..> WarningStatusView
    UserQueryService ..> UserRestriction
    ReportCaseRepository ..> ReportCase
    WarningRepository ..> Warning
    BanRepository ..> Ban
    Warning "0..*" --> "0..1" ReportCase : reportCase
    Ban "0..*" --> "1" ReportCase : reportCase
```

[![Biểu đồ lớp server — Cảnh cáo tài khoản](diagrams/M08-03-warn-server-classes.svg)](diagrams/M08-03-warn-server-classes.svg)

#### Đặc tả các hàm tính leo thang

| Hàm | Vào → Ra | Quy tắc | Nguồn |
|---|---|---|---|
| `SanctionPolicy.levelFor(count)` | `int` → `WarningLevel` | 0 → `NONE`; 1–2 → `LIGHT`; 3–4 → `MEDIUM`; 5–6 → `HEAVY` | BR-M08-28, ARCH §5.15.2 |
| `SanctionPolicy.probationFor(level)` | `WarningLevel` → `Duration` | `LIGHT` 7 ngày, `MEDIUM` 10 ngày, `HEAVY` 15 ngày, tính đủ N × 24 giờ | BR-M08-29, DEC-079 |
| `SanctionPolicy.isAtCeiling(count)` *(đề xuất)* | `int` → `boolean` | `count ≥ HEAVY_THRESHOLD` (5), tức `levelFor(count) == HEAVY`: không ghi cảnh cáo mới mà thành yêu cầu ban | FR-M08-10.10, BR-M08-36, SC-004 E23 |
| `SanctionPolicy.decay(count, probationEndsAt, now)` *(đề xuất)* | `int, Instant, Instant` → `WarningSnapshot(count, level, probationEndsAt)` | Lặp khi `probationEndsAt ≤ now` và `count > 0`: hạ một bậc, đặt `count` về số lần cao nhất của mức mới (HEAVY → 4, MEDIUM → 2, LIGHT → 0), `probationEndsAt = mốc cũ + probationFor(mức mới)` | BR-M08-30, DEC-188 |
| `SanctionPolicy.nextBanTerm(previousBans)` | `int` → `BanTerm` | 0 → 30 ngày; 1 → 90 ngày; ≥ 2 → vĩnh viễn | BR-M08-34, DEC-080 |
| `AccountService.getWarningStatusForUpdate(userId)` *(đề xuất)* | `long` → `WarningStatusView` | Đọc `user_warning_statuses` với `SELECT … FOR UPDATE` | ARCH §4 |
| `AccountService.applyWarningStatus(userId, count, probationEndsAt)` | → `void` | Ghi số lần và hạn thử thách; mức suy từ `levelFor(count)` | ARCH §4 |
| `UserQueryService.getRestriction(userId)` | `long` → `UserRestriction` | Coi `probation_ends_at ≤ now` là đã giảm mức, không chờ job | ARCH §4 |
| `SanctionExpiryJob.expireProbations()` | → `void` | Lấy người hết thử thách theo lô; mỗi người một giao dịch: khóa, `decay`, `applyWarningStatus` | ARCH §5.15.2 |

### 5.x.3. Biểu đồ tuần tự

#### Phía client

```mermaid
sequenceDiagram
    autonumber
    actor M as Mod/Admin
    participant Q as ModReportsPage
    participant P as ModReportCasePage
    participant AP as CaseActionPanel
    participant D as CaseDecisionDialog
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    M->>Q: Mở /mod/reports, chọn loại đích Tài khoản
    Q->>A: getReportCases(filter USER, 0)
    A->>H: apiFetch('/mod/reports', query)
    H->>S: GET /api/v1/mod/reports?targetType=USER&page=0&size=20
    S-->>H: 200 PageResponse(CaseRow)
    H-->>A: PageResponse(CaseRow)
    A-->>Q: rows, total
    M->>Q: Bấm vụ K81
    Q->>P: openCase(81)
    P->>A: getReportCase(81)
    A->>H: apiFetch('/mod/reports/81')
    H->>S: GET /api/v1/mod/reports/81
    S-->>H: 200 CaseView
    H-->>A: CaseView
    A-->>P: currentCase (subject, allowedActions.canClaim)
    M->>AP: Bấm Nhận xử lý
    AP->>P: onClaim()
    P->>A: claimCase(81)
    A->>H: apiFetch('/mod/reports/81/claim', POST)
    H->>S: POST /api/v1/mod/reports/81/claim
    S-->>H: 200 ClaimResult
    H-->>A: ClaimResult
    A-->>P: holderId, expiresAt (tải lại vụ: warnSubjects, canBan)
    M->>AP: Bấm Cảnh cáo
    AP->>P: onOpen(WARN)
    P->>D: Mở CaseDecisionDialog(WARN, warnSubjects)
    M->>D: Chọn người bị cảnh cáo, nhập lý do, xác nhận
    D->>P: onConfirm(draft)
    P->>A: warnInCase(81, userId, reason)
    A->>H: apiFetch('/mod/reports/81/warnings', POST, body)
    H->>S: POST /api/v1/mod/reports/81/warnings
    alt Chưa HEAVY (dưới 5 cảnh cáo)
        S-->>H: 201 WarningResult
        H-->>A: WarningResult
        A-->>P: WarningResult
        P->>D: Đóng hộp thoại
        P->>P: InlineAlert thành công, tải lại vụ (số lần, mức, hạn thử thách mới)
    else Đang HEAVY (từ 5 cảnh cáo)
        S-->>H: 409 BAN_REQUIRED (banRequestMarked = true)
        H-->>A: ApiError(BAN_REQUIRED)
        A-->>P: ApiError(BAN_REQUIRED)
        P->>D: Đóng hộp thoại Cảnh cáo
        P->>A: getReportCase(81)
        A->>H: apiFetch('/mod/reports/81')
        H->>S: GET /api/v1/mod/reports/81
        S-->>H: 200 CaseView (banRequested = true)
        H-->>A: CaseView
        A-->>P: currentCase mới
        P->>AP: Hiện nhãn Yêu cầu ban, làm nổi nút Ban
        M->>AP: Bấm Ban
        AP->>P: onOpen(BAN)
        P->>D: Mở CaseDecisionDialog(BAN)
        M->>D: Giữ hình thức Ban leo thang, nhập lý do, xác nhận
        D->>P: onConfirm(draft)
        P->>A: banInCase(81, ESCALATING, reason)
        A->>H: apiFetch('/mod/reports/81/bans', POST, body)
        H->>S: POST /api/v1/mod/reports/81/bans
        S-->>H: 201 BanResult
        H-->>A: BanResult
        A-->>P: BanResult
        P->>D: Đóng hộp thoại
        P->>P: InlineAlert đã ban, tải lại vụ, mở nút Kết luận
    end
    M->>AP: Bấm Kết luận: Có xử lý
    AP->>P: onOpen(CONCLUDE)
    P->>D: Mở CaseDecisionDialog(CONCLUDE)
    M->>D: Chọn Có xử lý, nhập lý do kết luận, xác nhận
    D->>P: onConfirm(draft)
    P->>A: concludeCase(81, ACTION_TAKEN, reason)
    A->>H: apiFetch('/mod/reports/81/conclude', POST, body)
    H->>S: POST /api/v1/mod/reports/81/conclude
    S-->>H: 200 ConclusionResult
    H-->>A: ConclusionResult
    A-->>P: ConclusionResult
    P->>P: Tải lại vụ ở chế độ chỉ đọc, về hàng chờ
```

[![Biểu đồ tuần tự client — Cảnh cáo và leo thang sang Ban](diagrams/M08-03-warn-client-sequence.svg)](diagrams/M08-03-warn-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

*Hàng chờ và chi tiết vụ*

1. **Mở hàng chờ:** Mod/Admin vào `/mod/reports` và chọn loại đích **Tài khoản**.
2. **Tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter, 0)`.
3. **Ủy thác HTTP:** `AdministrationApi` gọi `SharedApi.apiFetch` kèm tham số lọc.
4. **Gửi request:** `SharedApi` gắn token và gửi `GET /api/v1/mod/reports?targetType=USER&page=0&size=20`.
5. **Nhận hàng chờ:** máy chủ trả `200` các vụ Mở xếp theo điểm ưu tiên; vụ về chính người xem và vụ về Mod khác (khi người xem là Mod) đã bị loại.
6. **Giải mã:** `SharedApi` trả `PageResponse<CaseRow>`.
7. **Hiển thị:** `ModReportsPage` vẽ bảng, có nhãn người giữ, nhãn `Yêu cầu ban` và nhãn `Đã áp biện pháp, chờ kết luận`.
8. **Chọn vụ:** Mod/Admin bấm vụ `K81`.
9. **Điều hướng:** `ModReportsPage` gọi `openCase(81)` mở `ModReportCasePage`.
10. **Tải chi tiết:** `ModReportCasePage` gọi `getReportCase(81)`.
11. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81')`.
12. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/81`.
13. **Nhận chi tiết:** máy chủ trả `CaseView`; `subject` cho biết số lần và mức cảnh cáo **hiệu lực** (đã áp giảm bậc), hạn thử thách, có ban hiệu lực hay không.
14. **Giải mã:** `SharedApi` trả `CaseView`.
15. **Hiển thị:** trang lưu `currentCase`, vẽ hồ sơ tài khoản và nút **Nhận xử lý** (`canClaim`).

*Nhận vụ*

16. **Nhận xử lý:** Mod/Admin bấm **Nhận xử lý**.
17. **Báo lên trang:** `CaseActionPanel` gọi `onClaim()`.
18. **Gọi API:** `ModReportCasePage.handleClaim()` gọi `claimCase(81)`.
19. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81/claim', POST)`.
20. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/81/claim`.
21. **Nhận kết quả:** máy chủ gán người giữ và trả `200 ClaimResult`.
22. **Giải mã:** `SharedApi` trả `ClaimResult`.
23. **Mở khung biện pháp:** trang ghi người giữ và hạn giữ, tải lại vụ để có `warnSubjects` (đối tượng và các người báo cáo là người dùng) và `canBan`.

*Cảnh cáo*

24. **Chọn Cảnh cáo:** Mod/Admin bấm **Cảnh cáo**.
25. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(WARN)`.
26. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` ở chế độ Cảnh cáo với danh sách `warnSubjects`.
27. **Xác nhận:** Mod/Admin chọn người bị cảnh cáo (mặc định là tài khoản bị báo cáo), nhập lý do bắt buộc và bấm xác nhận.
28. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
29. **Gọi API:** trang bật `submitting` và gọi `warnInCase(81, userId, reason)`.
30. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81/warnings', POST, { userId, reason })`.
31. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/81/warnings`.

*Nhánh chưa HEAVY*

32. **Nhận kết quả:** máy chủ trả `201 WarningResult` gồm mức, số lần, hạn thử thách mới và hạn giữ vụ (ví dụ 2 → 3 lần, `MEDIUM`, thử thách 10 ngày).
33. **Giải mã:** `SharedApi` trả `WarningResult`.
34. **Trả về trang:** `AdministrationApi` trả kết quả cho `ModReportCasePage`.
35. **Đóng hộp thoại:** trang đóng `CaseDecisionDialog`.
36. **Cập nhật giao diện:** trang hiện `InlineAlert` thành công và tải lại vụ: hồ sơ hiện số lần, mức, hạn thử thách mới, mục biện pháp đã áp; vụ vẫn Mở để kết luận.

*Nhánh đang HEAVY — leo thang sang Ban*

37. **Nhận `409 BAN_REQUIRED`:** máy chủ không ghi cảnh cáo thứ 7, đã lưu cờ yêu cầu ban cho vụ, và trả `409` kèm `banRequestMarked = true`.
38. **Chuyển thành lỗi:** `SharedApi` trả `ApiError(BAN_REQUIRED)`.
39. **Báo lên trang:** `AdministrationApi` đưa lỗi lên `ModReportCasePage`; trang xử lý mã này bằng `handleActionError` như một bước nghiệp vụ.
40. **Đóng hộp thoại Cảnh cáo:** trang đóng `CaseDecisionDialog`.
41. **Tải lại vụ:** trang gọi `getReportCase(81)`.
42. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81')`.
43. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/81`.
44. **Nhận vụ mới:** máy chủ trả `CaseView` với `banRequested = true`.
45. **Giải mã:** `SharedApi` trả `CaseView`.
46. **Lưu vụ mới:** `AdministrationApi` trả dữ liệu cho trang.
47. **Hiện yêu cầu ban:** `CaseActionPanel` hiện nhãn `Yêu cầu ban` và làm nổi nút **Ban**.
48. **Chọn Ban:** Mod/Admin bấm **Ban**.
49. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(BAN)`.
50. **Mở hộp thoại Ban:** trang mở `CaseDecisionDialog` ở chế độ Ban, hiển thị thời hạn sẽ áp theo số lần đã bị ban.
51. **Xác nhận:** Mod/Admin giữ hình thức **Ban** (leo thang), nhập lý do và bấm xác nhận.
52. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
53. **Gọi API:** trang gọi `banInCase(81, ESCALATING, reason)`.
54. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81/bans', POST, { kind, reason })`.
55. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/81/bans`.
56. **Nhận kết quả:** máy chủ lưu `Ban`, khóa tài khoản, thu hồi phiên và trả `201 BanResult` (ví dụ lần đầu bị ban → 30 ngày).
57. **Giải mã:** `SharedApi` trả `BanResult`.
58. **Trả về trang:** `AdministrationApi` trả kết quả cho trang.
59. **Đóng hộp thoại:** trang đóng `CaseDecisionDialog`.
60. **Cập nhật giao diện:** trang hiện `InlineAlert` đã ban và tải lại vụ; vì vụ đã có ban nên `allowedActions.canConcludeActionTaken = true`, nút **Kết luận: Có xử lý** được mở.

*Kết luận vụ*

61. **Chọn kết luận:** sau khi cảnh cáo (nhánh A) hoặc ban (nhánh B) xong, Mod/Admin bấm **Kết luận: Có xử lý**.
62. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(CONCLUDE)`.
63. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` ở chế độ Kết luận. Lựa chọn Có xử lý chỉ bật khi `allowedActions.canConcludeActionTaken = true` (vụ có yêu cầu ban thì phải đã ban).
64. **Nhập lý do và xác nhận:** Mod/Admin chọn **Có xử lý**, nhập lý do kết luận (bắt buộc, FR-M08-05.09) và bấm xác nhận.
65. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
66. **Gọi API:** trang gọi `concludeCase(81, ACTION_TAKEN, reason)`.
67. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/81/conclude', POST, { conclusion, reason })`.
68. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/81/conclude`.
69. **Nhận kết quả:** máy chủ đóng vụ, ghi nhật ký, gửi tài khoản bị báo cáo thông báo kết luận (lý do, mức xử lý, đường khiếu nại) và trả `200 ConclusionResult`. Người báo cáo không nhận thông báo.
70. **Giải mã:** `SharedApi` trả `ConclusionResult`.
71. **Trả về trang:** `AdministrationApi` trả kết quả cho trang.
72. **Hoàn tất:** trang tải lại vụ ở chế độ chỉ đọc (đã kết luận) và đưa Mod/Admin về hàng chờ.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Hàng chờ, chi tiết vụ và nhận vụ

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant CR as ReportCaseRepository
    participant T as ReportTargetResolver
    participant AP as CaseAccessPolicy
    participant U as UserQueryService
    participant BR as BanRepository
    participant AU as AuditService
    participant K as ReportCase
    HTTP->>C: GET /api/v1/mod/reports?targetType=USER&page=0&size=20
    C->>Q: queue(actor, filter, page, size)
    Q->>CR: findOpenQueueRows(USER)
    CR-->>Q: List(CaseQueueRow)
    Q->>T: resolveAll(rows)
    T-->>Q: Map(caseId, ReportSubject)
    Q->>AP: canSee(actor, subject) cho từng vụ
    AP-->>Q: boolean
    Q-->>C: PageResponse(CaseRow)
    C-->>HTTP: 200 PageResponse(CaseRow)
    HTTP->>C: GET /api/v1/mod/reports/{caseId}
    C->>Q: getCase(actor, caseId)
    Q->>CR: findDetailById(caseId)
    CR-->>Q: ReportCase
    Q->>T: resolve(k)
    T-->>Q: ReportSubject
    Q->>U: getRestriction(userId)
    U-->>Q: UserRestriction (đã áp giảm bậc)
    Q->>BR: existsByBannedUserIdAndStatus(userId, ACTIVE)
    BR-->>Q: hasActiveBan
    Q->>AU: findByCase(caseId)
    AU-->>Q: List(ModerationEntry)
    Q-->>C: CaseView
    C-->>HTTP: 200 CaseView
    HTTP->>C: POST /api/v1/mod/reports/{caseId}/claim
    C->>Q: claim(actor, caseId)
    Q->>CR: findByIdForUpdate(caseId)
    CR-->>Q: ReportCase managed
    Q->>K: claim(actor.id, now)
    Q-->>C: ClaimResult
    C-->>HTTP: 200 ClaimResult
```

[![Biểu đồ tuần tự server — hàng chờ, chi tiết và nhận vụ](diagrams/M08-03-warn-server-prepare-sequence.svg)](diagrams/M08-03-warn-server-prepare-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu hàng chờ:** `Client` gửi `GET /api/v1/mod/reports?targetType=USER&page=0&size=20` tới `ModReportController`.
2. **Gọi dịch vụ:** controller gọi `ReportQueueServiceImpl.queue(actor, filter, page, size)`.
3. **Đọc vụ Mở:** dịch vụ gọi `findOpenQueueRows(USER)`: một truy vấn đếm báo cáo và lấy trọng số lý do nặng nhất của từng vụ.
4. **Nhận dữ liệu:** repository trả `List<CaseQueueRow>`.
5. **Xác định người bị báo cáo:** dịch vụ gọi `ReportTargetResolver.resolveAll(rows)` (đọc theo lô qua `UserQueryService.findSummaries`).
6. **Nhận kết quả:** trả `Map<caseId, ReportSubject>`.
7. **Lọc phạm vi thấy:** với từng vụ gọi `CaseAccessPolicy.canSee(actor, subject)`.
8. **Nhận kết quả lọc:** sai khi vụ về chính người xem, hoặc vụ về Mod mà người xem là Mod (BR-M08-46).
9. **Đóng gói:** dịch vụ tính điểm ưu tiên `max(trọng số) + 2 × số báo cáo`, sắp giảm dần (bằng điểm thì vụ mở trước đứng trước), cắt trang và trả `PageResponse<CaseRow>`.
10. **Phản hồi:** controller trả `200`.
11. **Tiếp nhận yêu cầu chi tiết:** `Client` gửi `GET /api/v1/mod/reports/{caseId}`.
12. **Gọi dịch vụ:** controller gọi `getCase(actor, caseId)`.
13. **Đọc vụ:** dịch vụ gọi `findDetailById(caseId)` (nạp sẵn báo cáo và ảnh bằng chứng).
14. **Nhận vụ:** repository trả `ReportCase`.
15. **Xác định tài khoản bị báo cáo:** gọi `ReportTargetResolver.resolve(k)`.
16. **Nhận người bị báo cáo:** trả `ReportSubject`; dịch vụ kiểm `canSee`, sai thì trả `404` không lộ vụ.
17. **Đọc trạng thái cảnh cáo:** gọi `UserQueryService.getRestriction(userId)`.
18. **Nhận trạng thái hiệu lực:** M01 trả `UserRestriction` đã coi `probation_ends_at ≤ now` là đã giảm mức, nên Mod thấy đúng số lần và mức hiện tại dù `SanctionExpiryJob` chưa chạy.
19. **Kiểm ban hiệu lực:** gọi `existsByBannedUserIdAndStatus(userId, ACTIVE)`.
20. **Nhận kết quả:** trả `hasActiveBan`, dùng để tắt nút Ban (BR-M08-52).
21. **Đọc nhật ký vụ:** gọi `AuditService.findByCase(caseId)` để lấy các thao tác đã làm trong chính vụ này (ngoại lệ của BR-M08-41, chốt 2026-12-11).
22. **Nhận nhật ký:** trả danh sách `ModerationEntry`; dịch vụ ghép tên người làm và người bị tác động thành `CaseView.actionLog`, để người nhận vụ sau thấy ai đã ẩn, cảnh cáo, ban hay đánh dấu yêu cầu ban.
23. **Đóng gói:** dịch vụ dựng `CaseView` gồm `subject` và `allowedActions` (`warnSubjects`, `canBan`) rồi trả về controller.
24. **Phản hồi:** controller trả `200`.
25. **Tiếp nhận lệnh nhận vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim`.
26. **Gọi dịch vụ:** controller gọi `claim(actor, caseId)` trong giao dịch.
27. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)`.
28. **Nhận vụ đã khóa:** repository trả `ReportCase` managed.
29. **Gán người giữ:** gọi `ReportCase.claim(actor.id, now)`; người khác đang giữ trong hạn 30 phút thì ném `CASE_HELD_BY_OTHER`.
30. **Trả kết quả:** sau commit, dịch vụ trả `ClaimResult(caseId, holderId, expiresAt)`.
31. **Phản hồi:** controller trả `200`.

<!-- sequence-steps:authored:end -->

##### 2. Cảnh cáo và leo thang (`POST /api/v1/mod/reports/{caseId}/warnings`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant T as ReportTargetResolver
    participant RR as ReportRepository
    participant S as SanctionServiceImpl
    participant P as SanctionPolicy
    participant U as UserQueryService
    participant AC as AccountService
    participant WE as Warning
    participant WR as WarningRepository
    participant AU as AuditService
    participant N as NotificationService
    HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings {userId, reason}
    C->>W: warn(actor, caseId, userId, reason)
    Note over W: transactionTemplate.execute mở giao dịch
    W->>R: warnInCase(actor, caseId, userId, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>T: resolve(k)
    T-->>R: ReportSubject s
    R->>RR: findUserReporterIds(caseId)
    RR-->>R: reporterIds
    R->>S: warn(actor, userId, reason, k, null, null)
    S->>U: findSummary(userId)
    U-->>S: UserSummary (role)
    S->>AC: getWarningStatusForUpdate(userId)
    AC-->>S: WarningStatusView(count, probationEndsAt)
    S->>P: decay(count, probationEndsAt, now)
    P-->>S: snap(count, level, probationEndsAt)
    S->>P: isAtCeiling(snap.count)
    P-->>S: atCeiling
    alt Chưa HEAVY (dưới 5 cảnh cáo)
        S->>P: levelFor(snap.count + 1)
        P-->>S: levelAfter
        S->>P: probationFor(levelAfter)
        P-->>S: Duration (7, 10 hoặc 15 ngày)
        S->>WE: issuedByStaff(actor.id, userId, reason, k, null, null, levelAfter, target.role, now)
        WE-->>S: Warning
        S->>WR: save(warning)
        S->>AC: applyWarningStatus(userId, snap.count + 1, probationEndsAt)
        S->>AU: moderation(WARN) hoặc both(WARN) khi actor là Admin
        S-->>R: WarnOutcome.issued(warningId, levelAfter, count, probationEndsAt)
        R->>K: touch(now)
        R-->>W: issued
        W->>N: notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))
        Note over W: COMMIT, sau commit M07 đẩy SSE
        W-->>C: WarningResult
        C-->>HTTP: 201 WarningResult
    else Đang HEAVY (từ 5 cảnh cáo)
        S-->>R: WarnOutcome.heavy()
        opt userId là tài khoản bị báo cáo
            R->>K: markBanRequest()
            R->>K: touch(now)
        end
        R-->>W: escalatedToBanRequest hoặc rejectedHeavyReporter
        Note over W: COMMIT cờ yêu cầu ban và mốc giữ, không tạo Warning
        W-->>C: BusinessException(BAN_REQUIRED, banRequestMarked)
        C-->>HTTP: 409 BAN_REQUIRED
    end
```

[![Biểu đồ tuần tự server — Cảnh cáo và leo thang](diagrams/M08-03-warn-server-warn-sequence.svg)](diagrams/M08-03-warn-server-warn-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/warnings` kèm `{ userId, reason }`; controller kiểm `@Valid WarnRequest` (lý do trống → `400`).
2. **Gọi workflow:** controller gọi `ModerationWorkflowServiceImpl.warn(...)`. Phương thức không gắn `@Transactional`; nó mở giao dịch bằng `transactionTemplate.execute` để tự quyết lúc commit.
3. **Ủy thác nghiệp vụ vụ:** workflow gọi `CaseResolutionServiceImpl.warnInCase(...)`.
4. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)`.
5. **Nhận vụ đã khóa:** repository trả `ReportCase k`.
6. **Kiểm giữ vụ:** gọi `k.requireHeldBy(actor.id, now)`: vụ phải còn Mở và người gọi đang giữ trong hạn 30 phút (FR-M08-10.11, BR-M08-48); sai thì rollback và trả `409`.
7. **Xác định đối tượng:** gọi `ReportTargetResolver.resolve(k)`.
8. **Nhận đối tượng:** trả `ReportSubject s` (với vụ tài khoản, `s.subjectUserId` là chính tài khoản đó).
9. **Đọc người báo cáo:** gọi `ReportRepository.findUserReporterIds(caseId)` (bỏ mục do AI tạo).
10. **Kiểm người bị cảnh cáo:** `userId` phải là `s.subjectUserId` hoặc thuộc `reporterIds` (FR-M08-10.04); sai thì `409 CONFLICT`.
11. **Ủy thác cảnh cáo:** gọi `SanctionServiceImpl.warn(actor, userId, reason, k, null, null)` (vụ tài khoản không có nội dung liên quan).
12. **Đọc vai trò:** gọi `UserQueryService.findSummary(userId)`.
13. **Kiểm phân cấp:** người bị cảnh cáo là Admin, chính người làm, hoặc là Mod trong khi người làm là Mod → `403 FORBIDDEN` (FR-M08-10.08, 10.09).
14. **Khóa trạng thái cảnh cáo:** gọi `AccountService.getWarningStatusForUpdate(userId)` (`SELECT … FOR UPDATE`) để hai lệnh cảnh cáo đồng thời không tính sai bậc; khóa theo thứ tự vụ trước, trạng thái cảnh cáo sau.
15. **Nhận trạng thái đang lưu:** M01 trả `WarningStatusView(count, probationEndsAt)`.
16. **Áp giảm bậc đến hạn:** gọi `SanctionPolicy.decay(count, probationEndsAt, now)`. Ví dụ lưu 5/HEAVY, hết thử thách 3 ngày trước mà job chưa chạy → 4/MEDIUM, thử thách 10 ngày tính từ lúc giảm (BR-M08-30, DEC-188).
17. **Nhận số lần hiệu lực:** trả `snap(count, level, probationEndsAt)`.
18. **Kiểm trần:** gọi `isAtCeiling(snap.count)`.
19. **Nhận kết quả:** `true` khi `snap.count ≥ 5` (đang HEAVY).

*Nhánh chưa HEAVY*

20. **Tính mức mới:** gọi `levelFor(snap.count + 1)`.
21. **Nhận mức:** ví dụ 2 + 1 = 3 → `MEDIUM`; 4 + 1 = 5 → `HEAVY`.
22. **Tính thời gian thử thách:** gọi `probationFor(levelAfter)`.
23. **Nhận thời hạn:** 7, 10 hoặc 15 ngày; `probationEndsAt = now + thời hạn`, áp cả khi mức không đổi (BR-M08-29).
24. **Tạo cảnh cáo:** gọi `Warning.issuedByStaff(...)` lưu người ra, người bị cảnh cáo, lý do, vụ, `levelAfter`, vai trò người bị cảnh cáo, `isIssuedByAi = false`.
25. **Nhận thực thể:** trả `Warning` mới.
26. **Lưu:** gọi `WarningRepository.save(warning)`.
27. **Cập nhật trạng thái cảnh cáo:** gọi `AccountService.applyWarningStatus(userId, snap.count + 1, probationEndsAt)`; mức suy từ số lần.
28. **Ghi nhật ký:** gọi `AuditService.moderation(WARN)`; nếu người làm là Admin thì `both(...)` ghi cả nhật ký kiểm duyệt và nhật ký Admin.
29. **Trả kết quả:** trả `WarnOutcome.issued(...)`.
30. **Gia hạn giữ vụ:** `CaseResolutionServiceImpl` gọi `k.touch(now)` (BR-M08-09).
31. **Báo kết quả:** trả `issued` cho workflow.
32. **Thông báo:** workflow gọi `NotificationService.notify(userId, WARNING_ISSUED, ...)`: thông báo trong ứng dụng kèm đường khiếu nại (FR-M08-10.03). Giao dịch commit nguyên tử cảnh cáo, trạng thái cảnh cáo, mốc giữ vụ, nhật ký và thông báo; sau commit M07 đẩy SSE.
33. **Trả kết quả:** workflow trả `WarningResult`.
34. **Phản hồi:** controller trả `201`.

*Nhánh đang HEAVY*

35. **Không cảnh cáo thêm:** `SanctionServiceImpl` trả `WarnOutcome.heavy()`, không ghi `Warning` (FR-M08-10.10, BR-M08-36).
36. *(Người bị cảnh cáo là tài khoản bị báo cáo)* **Đánh dấu yêu cầu ban:** gọi `k.markBanRequest()` (FR-M08-14.11).
37. *(Người bị cảnh cáo là tài khoản bị báo cáo)* **Gia hạn giữ vụ:** gọi `k.touch(now)`.
38. **Báo kết quả:** trả `escalatedToBanRequest`; nếu người bị cảnh cáo là người báo cáo thì trả `rejectedHeavyReporter` và không ghi gì (giả định A3).
39. **Commit rồi báo lỗi:** workflow commit cờ yêu cầu ban và mốc giữ, rồi ném `BusinessException(BAN_REQUIRED)` kèm `banRequestMarked`.
40. **Phản hồi:** `ApiExceptionHandler` trả `409 BAN_REQUIRED`; client tải lại vụ và mở bước Ban.

<!-- sequence-steps:authored:end -->

##### 3. Ban sau yêu cầu ban (`POST /api/v1/mod/reports/{caseId}/bans`)

Mod/Admin bấm **Ban** với `kind = ESCALATING`. Luồng dùng chung sơ đồ ban của M08.

[![Tuần tự server ban trong vụ](../M08_common/diagrams/M08-00-be-ban-sequence.svg)](../M08_common/diagrams/M08-00-be-ban-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ban:** `ModerationWorkflowController` nhận `POST /mod/reports/{caseId}/bans` với `kind = ESCALATING` và lý do, gọi `ModerationWorkflowServiceImpl.ban(...)`.
2. **Mở giao dịch và ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.banInCase(...)`.
3. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
4. **Nhận vụ:** repository trả `ReportCase` (đang có `isBanRequest = true`).
5. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)` (FR-M08-14.14).
6. **Xác định người bị ban:** gọi `ReportTargetResolver.resolve(k)`.
7. **Nhận người bị ban:** chính tài khoản bị báo cáo.
8. **Ủy thác ban:** gọi `SanctionServiceImpl.ban(actor, userId, k, kind, reason)`.
9. **Đọc hồ sơ:** gọi `UserQueryService.findSummary(userId)`.
10. *(Admin, tự ban hoặc Mod ban Mod)* **Từ chối:** ném `FORBIDDEN` (FR-M08-14.09, 14.10).
11. *(Bị từ chối)* **Rollback:** lỗi đi lên workflow, giao dịch rollback.
12. *(Bị từ chối)* **Phản hồi:** controller trả `403`.
13. *(Đang có ban hiệu lực)* **Kiểm ban chồng:** `existsByBannedUserIdAndStatus(userId, ACTIVE)` trả `true`.
14. *(Đang có ban hiệu lực)* **Từ chối:** ném `CONFLICT` (BR-M08-52).
15. *(Đang có ban hiệu lực)* **Rollback:** giao dịch rollback.
16. *(Đang có ban hiệu lực)* **Phản hồi:** controller trả `409`.
17. **Đếm số lần đã bị ban:** gọi `countByBannedUserIdAndStatusIn(userId, ACTIVE, EXPIRED, LIFTED)`; không tính ban bị lật do khiếu nại (FR-M08-14.12).
18. *(Ban leo thang)* **Tính thời hạn:** gọi `SanctionPolicy.nextBanTerm(previous)`.
19. *(Ban leo thang)* **Nhận thời hạn:** 0 → 30 ngày; 1 → 90 ngày; ≥ 2 → vĩnh viễn (BR-M08-34).
20. **Tạo ban:** gọi `Ban.issue(...)` với trạng thái `ACTIVE`.
21. **Nhận thực thể:** trả `Ban` mới.
22. **Lưu:** gọi `BanRepository.save(ban)`; chỉ mục duy nhất một phần chặn hai lệnh ban đồng thời.
23. **Khóa tài khoản:** gọi `AccountService.changeStatus(userId, BANNED, reason, ban.endsAt())`; M01 thu hồi mọi phiên.
24. *(Người bị ban là Mod)* **Thu hồi vai trò:** gọi `changeRole(userId, USER)` (FR-M08-14.05).
25. *(Người bị ban là Mod)* **Ghi nhật ký quản trị:** gọi `AuditService.admin(REVOKE_MOD_ON_BAN)`.
26. **Ghi nhật ký ban:** gọi `AuditService.moderation(BAN)` hoặc `both(...)`.
27. **Trả kết quả:** trả `BanOutcome`.
28. **Gia hạn giữ vụ:** gọi `ReportCase.touch(now)`.
29. **Báo kết quả:** trả `BanOutcome` cho workflow.
30. **Thông báo:** gọi `NotificationService.notify(userId, BANNED, ...)` kèm đường khiếu nại.
31. **Xếp email:** gọi `EmailQueueService.enqueue(userId, BANNED, appealLink)` (FR-M08-14.04).
32. **Chuyển Owner nhóm:** gọi `OwnerSuccessionService.handleOwnerUnavailable(userId)`.
33. **Phản hồi:** giao dịch commit; controller trả `201 BanResult`. Sau commit M01 đẩy SSE `session.revoked`, M07 đẩy thông báo, `EmailQueueJob` gửi email.

<!-- sequence-steps:authored:end -->

##### 4. Kết luận vụ (`POST /api/v1/mod/reports/{caseId}/conclude`)

[![Tuần tự server kết luận vụ](../M08_common/diagrams/M08-00-be-conclude-sequence.svg)](../M08_common/diagrams/M08-00-be-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận:** `ModerationWorkflowController` nhận `POST …/conclude` với `conclusion` và lý do; lý do trống đã bị chặn `400 VALIDATION_FAILED` mà không gọi dịch vụ (FR-M08-05.09). Hợp lệ thì gọi `ModerationWorkflowServiceImpl.conclude(...)`.
2. **Mở giao dịch và ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.conclude(...)`.
3. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
4. **Nhận vụ:** repository trả `ReportCase k`.
5. **Kiểm giữ vụ:** gọi `k.requireHeldBy(actor.id, now)` (FR-M08-05.07, 05.08).
6. *(Đã kết luận hoặc mất quyền giữ)* **Từ chối:** `ReportCase` ném `CASE_ALREADY_CONCLUDED` hoặc `CONFLICT`.
7. *(Đã kết luận hoặc mất quyền giữ)* **Rollback:** lỗi đi lên workflow, giao dịch rollback.
8. *(Đã kết luận hoặc mất quyền giữ)* **Phản hồi:** controller trả `409`.
9. **Xác định người bị báo cáo:** gọi `ReportTargetResolver.resolve(k)`.
10. **Đọc người báo cáo:** gọi `ReportRepository.findUserReporterIds(caseId)`; chỉ dùng để ghi nhận, không gửi thông báo cho họ (chốt 2026-12-11).
11. **Đọc cảnh cáo của vụ:** gọi `WarningRepository.findByReportCaseId(caseId)`.
12. **Đọc ban của vụ:** gọi `BanRepository.findByReportCaseId(caseId)`.
13. **Kiểm ban đang hiệu lực:** gọi `existsByBannedUserIdAndStatus(subjectUserId, ACTIVE)`.
14. *(Có xử lý, vụ có yêu cầu ban, chưa có ban)* **Từ chối:** trả `BAN_REQUEST_PENDING`, rollback, không ghi gì (chốt 2026-12-11).
15. *(Có xử lý, vụ có yêu cầu ban, chưa có ban)* **Phản hồi:** controller trả `409`; vụ vẫn Mở, client gợi ý Ban trước hoặc chọn Bác bỏ.
16. **Đọc nhật ký vụ:** gọi `AuditService.findByCase(caseId)` để dựng `MeasureSummary` (cảnh cáo, ban, nội dung bị ẩn của người bị báo cáo) và xác định `appealable`.
17. **Đóng vụ:** gọi `k.resolve(actor.id, conclusion, reason, now)`: đặt `RESOLVED`, kết luận, lý do, người và thời điểm kết luận, xóa người giữ (FR-M08-05.01, 05.02).
18. **Ghi nhật ký:** gọi `AuditService.moderation(CONCLUDE_CASE)`, hoặc `both(...)` khi người làm là Admin.
19. **Trả kết quả:** dịch vụ trả `ConclusionOutcome`.
20. *(Có xử lý)* **Thông báo người bị báo cáo:** workflow gọi `NotificationService.notify(subjectUserId, REPORT_RESULT_SUBJECT, ...)` với lý do kết luận, mức xử lý và đường khiếu nại khi có cảnh cáo hoặc ban, không lộ người báo cáo (BR-M08-13, 14). Bác bỏ thì không gửi (FR-M08-05.10).
21. **Phản hồi:** giao dịch commit; controller trả `200 ConclusionResult`. M07 đẩy SSE sau commit.

<!-- sequence-steps:authored:end -->

##### 5. Hết thử thách — giảm bậc tự động (`SanctionExpiryJob.expireProbations`)

```mermaid
sequenceDiagram
    autonumber
    participant J as SanctionExpiryJob
    participant AC as AccountService
    participant P as SanctionPolicy
    J->>AC: findExpiredProbationUserIds(now, 500)
    AC-->>J: List(userId)
    loop Từng userId, mỗi người một giao dịch
        J->>AC: getWarningStatusForUpdate(userId)
        AC-->>J: WarningStatusView (đã khóa)
        J->>P: decay(count, probationEndsAt, now)
        P-->>J: snap(count, level, probationEndsAt)
        J->>AC: applyWarningStatus(userId, snap.count, snap.probationEndsAt)
    end
```

[![Biểu đồ tuần tự server — giảm bậc cảnh cáo khi hết thử thách](diagrams/M08-03-warn-server-expiry-sequence.svg)](diagrams/M08-03-warn-server-expiry-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tìm người hết thử thách:** theo lịch, `SanctionExpiryJob.expireProbations()` gọi `AccountService.findExpiredProbationUserIds(now, 500)` (đề xuất, lấy theo lô).
2. **Nhận danh sách:** trả các `userId` có `probation_ends_at ≤ now` và số lần cảnh cáo > 0.
3. **Khóa trạng thái:** với từng người, trong giao dịch riêng, gọi `getWarningStatusForUpdate(userId)` để không chạy chồng với một lệnh Cảnh cáo đang diễn ra.
4. **Nhận trạng thái:** trả `WarningStatusView` đã khóa; nếu người đó vừa bị cảnh cáo mới (hạn đã dời), `decay` sẽ không đổi gì.
5. **Tính giảm bậc:** gọi `SanctionPolicy.decay(count, probationEndsAt, now)`.
6. **Nhận kết quả:** ví dụ 5/HEAVY hết hạn 09:00 16/10 → 4/MEDIUM, hết thử thách 09:00 26/10; job chạy trễ qua nhiều mốc thì giảm nhiều bậc một lần.
7. **Ghi lại:** gọi `AccountService.applyWarningStatus(userId, snap.count, snap.probationEndsAt)`.

<!-- sequence-steps:authored:end -->

> ARCH-001 ghi chu kỳ `SanctionExpiryJob` lệch nhau (§5.15.2 "mỗi phút", bảng job "1 giờ"). Thiết kế không phụ thuộc chu kỳ vì lúc đọc (`getRestriction`) và lúc cảnh cáo (`decay`) luôn tính lại theo mốc thời gian.

#### Ca kiểm tra

| Căn cứ | Đầu vào | HTTP | Kết quả |
|---|---|---|---|
| SC-008 E6, FR-10.02 | Bình 2/LIGHT, cảnh cáo | `201` | 3/MEDIUM, thử thách 10 ngày, `WARNING_ISSUED` có đường khiếu nại |
| FR-10.02, DEC-188 | Bình 4/MEDIUM, cảnh cáo | `201` | 5/HEAVY, thử thách 15 ngày |
| FR-10.10, FR-14.11, SC-004 E23 | Bình 5/HEAVY, cảnh cáo | `409 BAN_REQUIRED`, `banRequestMarked = true` | Không ghi `warnings`; commit `is_ban_request = true` và mốc giữ |
| BR-30, DEC-188 | Bình lưu 5/HEAVY, hết thử thách 3 ngày trước, job chưa chạy; cảnh cáo | `201` | `decay` → 4/MEDIUM, cảnh cáo thành 5/HEAVY |
| SC-010 M2, BR-34 | Sau `BAN_REQUIRED`, ban leo thang, chưa từng bị ban | `201` | Ban 30 ngày, `BANNED`, phiên bị thu hồi, thông báo và email |
| FR-10.04, giả định A3 | Cảnh cáo người báo cáo ác ý đang 5/HEAVY | `409 BAN_REQUIRED`, `banRequestMarked = false` | Không ghi gì, vụ không bị đánh dấu |
| SC-008 E7 | Mod Mai cảnh cáo Mod Hoa | `403 FORBIDDEN` | Không ghi |
| SC-008 E18 | Admin An cảnh cáo Mod Hoa | `201` | Ghi nhật ký kiểm duyệt và nhật ký Admin |
