<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho lựa chọn Cảnh cáo trong vụ báo cáo Người dùng (M08_user-report), gồm leo thang tới yêu cầu ban và Ban; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.8. M08 — Xử lý báo cáo vi phạm (Biến thể Người dùng) — lựa chọn Cảnh cáo

- **Tác nhân:** `ACT-008` (Mod, chỉ chế tài tài khoản `USER`) và `ACT-007` (Admin, chế tài được cả Mod, ghi thêm `AdminLog`).
- **Phạm vi:** Mod/Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`) lọc `Đối tượng = Người dùng`, mở **Chi tiết vụ** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý**, rồi chọn **Cảnh cáo** trên hộp thoại xác nhận (`SCR-M08-04`). Kết quả tùy số lần cảnh cáo hiện có của người bị báo cáo:
  - **Chưa chạm trần (dưới 6 lần):** lưu cảnh cáo mới, tăng số lần, đổi mức và đặt lại thời gian thử thách (`FR-M08-10.01–10.03`).
  - **Đã chạm trần (6 lần, mức `HEAVY`):** không ghi cảnh cáo thứ 7; vụ được đánh dấu **yêu cầu ban** và lưu ngay, máy chủ trả `409 BAN_REQUIRED`; Mod/Admin chọn **Ban** để hoàn tất (`FR-M08-10.10`, `BR-M08-36`, QA-354).
- **Không vẽ ở đây:** cổng bảo mật dùng chung, các nhánh lỗi khác (`403` sai phân cấp vai trò, `409 CASE_NOT_HELD`, `409 CONFLICT` khi đang có ban `ACTIVE`), Ban chủ động không qua cảnh cáo, và Kết luận vụ. Xem [`report-full.md`](report-full.md) và [`detail.md`](detail.md).
- **Tài liệu căn cứ:** [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md) (`FR-M08-10`, `BR-M08-28–30`, `BR-M08-34–36`), [`detail.md`](detail.md), [`M08_common/detail.md`](../M08_common/detail.md).

### 5.8.1. Quy tắc leo thang áp dụng

| Số lần cảnh cáo | Mức | Thời gian thử thách (`BR-M08-29`) | Hết thử thách (`BR-M08-30`) |
|---|---|---|---|
| 0 | Sạch | — | — |
| 1–2 | `LIGHT` | 7 ngày | Về Sạch, 0 lần |
| 3–4 | `MEDIUM` | 10 ngày | Về `LIGHT`, 2 lần, bắt đầu thử thách 7 ngày ngay lúc giảm |
| 5–6 | `HEAVY` | 15 ngày | Về `MEDIUM`, 4 lần, bắt đầu thử thách 10 ngày ngay lúc giảm |
| Vi phạm lần 7 (đang 6 lần) | — | — | Không ghi cảnh cáo; vụ thành **yêu cầu ban** (QA-354) |

- Cảnh cáo mới không đổi mức thì chỉ đặt lại thời gian thử thách của mức hiện tại (`BR-M08-29`).
- Trước khi tính, hệ thống áp các lần giảm bậc đã đến hạn để có **số lần hiệu lực** (`effectiveCount`).
- Thời hạn Ban theo số lần đã bị ban (`BR-M08-34`): chưa từng bị ban → 30 ngày; 1 lần → 90 ngày; từ 2 lần → vĩnh viễn. "Ban vĩnh viễn" thủ công bỏ qua cách tính này (`BR-M08-35`).

### 5.8.2. Biểu đồ lớp

#### Phía client

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`): hàng chờ lọc `Đối tượng = Người dùng`, nhãn `Yêu cầu ban`.
  - `ModReportCasePage` (`/mod/reports/:id`): nạp chi tiết vụ, nhận xử lý, mở hộp thoại, gửi lệnh Cảnh cáo / Ban và xử lý `409 BAN_REQUIRED` (tải lại vụ, hiện banner).
  - `CaseActionPanel`: hiển thị số lần, mức, hạn thử thách, banner `Vụ có yêu cầu ban`, các nút `Cảnh cáo` / `Ban`.
  - `CaseDecisionDialog` (`SCR-M08-04`): chọn người bị cảnh cáo (đối tượng hoặc người báo cáo ác ý) hoặc hình thức Ban, nhập lý do.
- **Tầng gọi API (`API`):** `AdministrationApi`, `SharedApi`.
- **Tầng thực thể (`Entities`):** `CaseRowView`, `CaseDetailView`, `ClaimView`, `WarningView`, `BanView`, `ApiError`.

```mermaid
classDiagram
    direction TB

    namespace View {
        class ModReportsPage {
            +targetTypeFilter: ReportTargetType
            +sourceFilter: QueueSourceFilter
            +rows: CaseRowView[]
            +page: number
            +totalOpenCount: number
            +handleFilterChange(targetType: ReportTargetType, source: QueueSourceFilter) void
            +handleOpenCase(caseId: number) void
        }

        class ModReportCasePage {
            +caseId: number
            +caseDetail: CaseDetailView
            -dialogKind: CaseCommandKind | null
            -isMutating: boolean
            -commandError: ApiError | null
            +handleClaim() void
            +handleOpenDialog(kind: CaseCommandKind, preset: string) void
            +handleSubmitDialog(kind: CaseCommandKind, targetUserId: number, option: string, reason: string) void
            +handleCommandError(error: ApiError) void
        }

        class CaseActionPanel {
            +warningCount: number
            +warningLevel: WarningLevel
            +probationEndsAt: string | null
            +isBanRequest: boolean
            +hasActiveBan: boolean
            +appliedMeasures: string[]
            +onSelectCommand(kind: CaseCommandKind, preset: string) void
        }

        class CaseDecisionDialog {
            +kind: CaseCommandKind
            +preset: string
            +pending: boolean
            -selectedUserId: number
            -selectedBanKind: BanKind
            -reason: string
            -fieldError: string | null
            +handleSubmit() void
            +handleCancel() void
        }
    }

    namespace API {
        class AdministrationApi {
            -http: SharedApi
            +getReportCases(targetType: ReportTargetType, source: QueueSourceFilter, page: number) Promise~CaseRowView[]~
            +getReportCase(caseId: number) Promise~CaseDetailView~
            +claimCase(caseId: number) Promise~ClaimView~
            +warnInCase(caseId: number, targetUserId: number, reason: string) Promise~WarningView~
            +banInCase(caseId: number, targetUserId: number, kind: BanKind, reason: string) Promise~BanView~
        }

        class SharedApi {
            +API_BASE: string
            -authStore: AuthStore
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class CaseRowView {
            +id: number
            +targetType: ReportTargetType
            +targetLabel: string
            +reportCount: number
            +priorityScore: number
            +isBanRequest: boolean
            +holdState: CaseHoldState
        }

        class CaseDetailView {
            +id: number
            +subjectUserId: number
            +subjectDisplayName: string
            +warningCount: number
            +warningLevel: WarningLevel
            +probationEndsAt: string | null
            +effectiveBanCount: number
            +hasActiveBan: boolean
            +isBanRequest: boolean
            +holdState: CaseHoldState
            +appliedMeasures: string[]
        }

        class ClaimView {
            +caseId: number
            +holderId: number
            +lastHolderActionAt: string
        }

        class WarningView {
            +warningId: number
            +caseId: number
            +targetUserId: number
            +warningCount: number
            +levelAfter: WarningLevel
            +probationEndsAt: string
        }

        class BanView {
            +banId: number
            +caseId: number
            +targetUserId: number
            +kind: BanKind
            +duration: BanDuration
            +endsAt: string | null
            +modRoleRevoked: boolean
        }

        class ApiError {
            +status: number
            +code: string
            +detail: string
            +caseId: number | null
            +isBanRequest: boolean | null
        }
    }

    ModReportsPage ..> ModReportCasePage : điều hướng tới chi tiết vụ
    ModReportsPage ..> AdministrationApi : đọc hàng chờ
    ModReportsPage o-- CaseRowView
    ModReportCasePage *-- CaseActionPanel : chế tài tài khoản
    ModReportCasePage *-- CaseDecisionDialog : xác nhận Cảnh cáo hoặc Ban
    ModReportCasePage ..> AdministrationApi : chi tiết, nhận vụ, cảnh cáo, ban
    ModReportCasePage --> CaseDetailView
    ModReportCasePage ..> ApiError : xử lý BAN_REQUIRED
    AdministrationApi --> SharedApi : gửi HTTP qua apiFetch
    AdministrationApi ..> ClaimView
    AdministrationApi ..> WarningView
    AdministrationApi ..> BanView
```

[![Biểu đồ lớp phía client — Cảnh cáo trong vụ Người dùng](diagrams/M08-user-warn-client-classes.svg)](diagrams/M08-user-warn-client-classes.svg)

#### Phía server

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController`: hàng chờ (`listQueue`), chi tiết (`getDetail`), nhận xử lý (`claim`).
  - `ModerationWorkflowController`: `POST /warnings` (`warnUser`) và `POST /bans` (`banUser`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueServiceImpl`: đọc hàng chờ, chi tiết vụ và nhận xử lý nguyên tử.
  - `ModerationWorkflowServiceImpl`: không gắn `@Transactional`; mở giao dịch bằng `TransactionTemplate` để (1) lưu yêu cầu ban rồi mới trả `409 BAN_REQUIRED`, (2) đẩy SSE và gửi email sau commit.
  - `CaseResolutionServiceImpl`: khóa `ReportCase`, kiểm quyền giữ 30 phút, kiểm đối tượng chế tài hợp lệ, đánh dấu yêu cầu ban.
  - `SanctionServiceImpl`: đánh giá leo thang cảnh cáo và tính thời hạn ban bằng các hàm của `SanctionPolicy`, lưu `Warning` / `Ban`.
  - `SanctionPolicy` (ARCH-001 §5.15.2, hằng số viết cứng theo DEC-090): `levelFor`, `probationFor`, `nextBanTerm`, và `decay` (đề xuất) để tính giảm bậc.
  - `SanctionExpiryJob` (`workflow`): định kỳ gọi `expireProbations()` giảm bậc người hết thử thách và `expireTemporaryBans()` kết thúc ban tạm.
  - `AccountService`, `UserQueryService`, `SessionService`, `OwnerSuccessionService`: ghi và đọc trạng thái cảnh cáo (`UserRestriction`), trạng thái tài khoản, thu hồi phiên, chuyển Owner nhóm M11.
  - `AuditService`, `NotificationService`, `SseService`, `EmailService`: nhật ký, thông báo có `appealLink`, SSE và email sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):** `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository`, `UserWarningStatusRepository`.
- **Tầng thực thể (`Entities`):** `ReportCase`, `UserWarningStatus`, `Warning`, `Ban`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class ModReportController {
            -reportQueueService: ReportQueueService
            +listQueue(targetType: ReportTargetType, source: String, page: int, size: int) PageResponse~CaseRowView~
            +getDetail(caseId: long) CaseDetailView
            +claim(caseId: long) ClaimResponse
        }

        class ModerationWorkflowController {
            -workflowService: ModerationWorkflowService
            +warnUser(caseId: long, request: WarnUserRequest) WarningResponse
            +banUser(caseId: long, request: BanUserRequest) BanResponse
        }
    }

    namespace Service {
        class ReportQueueService {
            <<interface>>
            +queue(viewer: CurrentUser, filter: ReportQueueFilter, pageable: Pageable) PageResponse~CaseRowView~
            +getDetail(viewer: CurrentUser, caseId: long) CaseDetailView
            +claim(actor: CurrentUser, caseId: long) ClaimResponse
        }

        class ReportQueueServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -banRepository: BanRepository
            -userQueryService: UserQueryService
            -clock: Clock
            +queue(viewer: CurrentUser, filter: ReportQueueFilter, pageable: Pageable) PageResponse~CaseRowView~
            +getDetail(viewer: CurrentUser, caseId: long) CaseDetailView
            +claim(actor: CurrentUser, caseId: long) ClaimResponse
        }

        class ModerationWorkflowService {
            <<interface>>
            +warnUser(actor: CurrentUser, caseId: long, targetUserId: long, reason: String) WarningResponse
            +banUser(actor: CurrentUser, caseId: long, targetUserId: long, kind: BanKind, reason: String) BanResponse
        }

        class ModerationWorkflowServiceImpl {
            -transactionTemplate: TransactionTemplate
            -caseResolutionService: CaseResolutionService
            -sanctionService: SanctionService
            -accountService: AccountService
            -sessionService: SessionService
            -ownerSuccessionService: OwnerSuccessionService
            -auditService: AuditService
            -notificationService: NotificationService
            -sseService: SseService
            -emailService: EmailService
            -clock: Clock
            +warnUser(actor: CurrentUser, caseId: long, targetUserId: long, reason: String) WarningResponse
            +banUser(actor: CurrentUser, caseId: long, targetUserId: long, kind: BanKind, reason: String) BanResponse
        }

        class CaseResolutionService {
            <<interface>>
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, now: Instant) HeldCaseContext
            +requireValidSanctionTarget(ctx: HeldCaseContext, actor: CurrentUser, targetUserId: long, isBan: boolean) Role
            +markBanRequest(caseId: long) void
        }

        class CaseResolutionServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -caseAccessGuard: CaseAccessGuard
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, now: Instant) HeldCaseContext
            +requireValidSanctionTarget(ctx: HeldCaseContext, actor: CurrentUser, targetUserId: long, isBan: boolean) Role
            +markBanRequest(caseId: long) void
        }

        class SanctionService {
            <<interface>>
            +evaluateEscalation(status: UserWarningStatus, now: Instant) WarningEvaluation
            +createWarning(targetUserId: long, targetRole: Role, actorId: long, caseId: long, levelAfter: WarningLevel, reason: String, now: Instant) Warning
            +createBan(targetUserId: long, targetRole: Role, actorId: long, caseId: long, kind: BanKind, reason: String, now: Instant) Ban
        }

        class SanctionServiceImpl {
            -warningRepository: WarningRepository
            -banRepository: BanRepository
            -sanctionPolicy: SanctionPolicy
            +evaluateEscalation(status: UserWarningStatus, now: Instant) WarningEvaluation
            +createWarning(targetUserId: long, targetRole: Role, actorId: long, caseId: long, levelAfter: WarningLevel, reason: String, now: Instant) Warning
            +createBan(targetUserId: long, targetRole: Role, actorId: long, caseId: long, kind: BanKind, reason: String, now: Instant) Ban
        }

        class SanctionPolicy {
            -MAX_WARNINGS: int = 6
            -LIGHT_PROBATION: Duration = 7d
            -MEDIUM_PROBATION: Duration = 10d
            -HEAVY_PROBATION: Duration = 15d
            -SECOND_BAN_TERM: Duration = 90d
            -FIRST_BAN_TERM: Duration = 30d
            +levelFor(activeWarnings: int) WarningLevel
            +probationFor(level: WarningLevel) Duration
            +nextBanTerm(previousBans: int) BanTerm
            +decay(warningCount: int, probationEndsAt: Instant, now: Instant) WarningStatusSnapshot
            +isAtCeiling(activeWarnings: int) boolean
        }

        class SanctionExpiryJob {
            -accountService: AccountService
            -sanctionService: SanctionService
            -sanctionPolicy: SanctionPolicy
            -clock: Clock
            +expireProbations() void
            +expireTemporaryBans() void
        }

        class UserQueryService {
            <<interface>>
            +getRestriction(userId: long) UserRestriction
        }

        class AccountService {
            -userRepository: UserRepository
            -warningStatusRepository: UserWarningStatusRepository
            +getWarningStatusForUpdate(userId: long) UserWarningStatus
            +applyWarningStatus(userId: long, warningCount: int, probationEndsAt: Instant) void
            +findExpiredProbationUserIds(now: Instant, limit: int) List~Long~
            +changeStatus(userId: long, status: AccountStatus, banEndsAt: Instant) void
            +revokeModeratorRole(userId: long) void
        }

        class SessionService {
            -sessionRepository: LoginSessionRepository
            -clock: Clock
            +revokeAll(userId: long) void
        }

        class OwnerSuccessionService {
            -groupRepository: GroupRepository
            -groupMemberRepository: GroupMemberRepository
            +handleOwnerUnavailable(userId: long) int
        }

        class AuditService {
            <<interface>>
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
            +admin(adminEntry: AdminEntry) void
        }

        class NotificationService {
            -notificationRepository: NotificationRepository
            +notify(recipientId: long, eventType: NotificationEventType, payload: NotificationPayload) void
        }

        class SseService {
            -emitters: Map~Long, SseEmitter~
            +send(recipientId: long, eventName: String, data: Object) void
        }

        class EmailService {
            -mailSender: JavaMailSender
            -appealBaseUrl: String
            +sendBanNotification(email: String, payload: BanEmailPayload) void
        }
    }

    namespace Repository {
        class ReportCaseRepository {
            <<interface>>
            +findOpenQueuePage(viewerId: Long, isAdmin: boolean, filter: ReportQueueFilter, pageable: Pageable) Page~CaseQueueRow~
            +findById(caseId: Long) Optional~ReportCase~
            +findByIdForUpdate(caseId: Long) Optional~ReportCase~
            +claimIfAvailable(caseId: Long, actorId: Long, now: Instant, cutoff: Instant) int
        }

        class ReportRepository {
            <<interface>>
            +findByReportCaseIdWithEvidences(caseId: Long) List~Report~
        }

        class WarningRepository {
            <<interface>>
            +save(warning: Warning) Warning
        }

        class BanRepository {
            <<interface>>
            +existsActiveByBannedUserId(userId: Long) boolean
            +countEffectiveBans(userId: Long) int
            +save(ban: Ban) Ban
        }

        class UserWarningStatusRepository {
            <<interface>>
            +findByUserIdForUpdate(userId: Long) Optional~UserWarningStatus~
        }
    }

    namespace Entities {
        class ReportCase {
            -id: Long
            -targetType: ReportTargetType
            -reportedUserId: Long
            -status: ReportCaseStatus
            -holderId: Long
            -lastHolderActionAt: Instant
            -isBanRequest: boolean
            +touchHold(now: Instant) void
            +markBanRequest() void
        }

        class UserWarningStatus {
            -userId: Long
            -warningCount: int
            -level: WarningLevel
            -probationEndsAt: Instant
            -banEndsAt: Instant
        }

        class UserRestriction {
            +warningCount: int
            +level: WarningLevel
            +probationEndsAt: Instant
            +banned: boolean
            +canCreatePost() boolean
            +canComment() boolean
        }

        class Warning {
            -id: Long
            -userId: Long
            -reportCaseId: Long
            -issuerId: Long
            -targetRole: Role
            -levelAfter: WarningLevel
            -reason: String
            -issuedAt: Instant
        }

        class Ban {
            -id: Long
            -bannedUserId: Long
            -reportCaseId: Long
            -issuerId: Long
            -targetRole: Role
            -kind: BanKind
            -duration: BanDuration
            -startsAt: Instant
            -endsAt: Instant
            -status: BanStatus
            -reason: String
        }
    }

    ModReportController --> ReportQueueService
    ModerationWorkflowController --> ModerationWorkflowService
    ReportQueueService <|.. ReportQueueServiceImpl
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    SanctionService <|.. SanctionServiceImpl
    ReportQueueServiceImpl --> ReportCaseRepository
    ReportQueueServiceImpl --> ReportRepository
    ReportQueueServiceImpl --> BanRepository
    ModerationWorkflowServiceImpl --> CaseResolutionService : khóa vụ, yêu cầu ban
    ModerationWorkflowServiceImpl --> SanctionService : leo thang, Warning, Ban
    ModerationWorkflowServiceImpl --> AccountService
    ModerationWorkflowServiceImpl --> SessionService
    ModerationWorkflowServiceImpl --> OwnerSuccessionService
    ModerationWorkflowServiceImpl --> AuditService
    ModerationWorkflowServiceImpl --> NotificationService
    ModerationWorkflowServiceImpl --> SseService : sau commit
    ModerationWorkflowServiceImpl --> EmailService : sau commit
    CaseResolutionServiceImpl --> ReportCaseRepository
    SanctionServiceImpl --> SanctionPolicy : levelFor, probationFor, decay, nextBanTerm
    SanctionExpiryJob --> AccountService : applyWarningStatus
    SanctionExpiryJob --> SanctionPolicy : decay
    SanctionExpiryJob --> SanctionService : kết thúc ban tạm
    ReportQueueServiceImpl --> UserQueryService : getRestriction
    UserQueryService ..> UserRestriction
    SanctionServiceImpl --> WarningRepository
    SanctionServiceImpl --> BanRepository
    AccountService --> UserWarningStatusRepository
    ReportCaseRepository ..> ReportCase
    UserWarningStatusRepository ..> UserWarningStatus
    WarningRepository ..> Warning
    BanRepository ..> Ban
    ReportCase "0..1" o-- "0..*" Warning : R-M08-10
    ReportCase "1" o-- "0..*" Ban : R-M08-11
```

[![Biểu đồ lớp phía server — Cảnh cáo trong vụ Người dùng](diagrams/M08-user-warn-server-classes.svg)](diagrams/M08-user-warn-server-classes.svg)

#### Đặc tả các hàm tính leo thang

| Hàm | Vào → Ra | Quy tắc | Nguồn |
|---|---|---|---|
| `SanctionPolicy.levelFor(activeWarnings)` | `int` → `WarningLevel` | `0` → `NONE`; `1–2` → `LIGHT`; `3–4` → `MEDIUM`; `5–6` → `HEAVY`. | `BR-M08-28`, ARCH §5.15.2 |
| `SanctionPolicy.probationFor(level)` | `WarningLevel` → `Duration` | `LIGHT` 7 ngày, `MEDIUM` 10 ngày, `HEAVY` 15 ngày, tính đủ N × 24 giờ; `NONE` → không có. | `BR-M08-29`, DEC-079 |
| `SanctionPolicy.isAtCeiling(activeWarnings)` | `int` → `boolean` | `activeWarnings >= MAX_WARNINGS` (6): vi phạm tiếp theo là lần 7, không ghi cảnh cáo mà thành yêu cầu ban. | `FR-M08-10.10`, `BR-M08-36`, QA-354 |
| `SanctionPolicy.decay(warningCount, probationEndsAt, now)` *(đề xuất)* | `int, Instant, Instant` → `WarningStatusSnapshot(count, level, probationEndsAt)` | Lặp khi `probationEndsAt ≤ now` và còn cảnh cáo: hạ một bậc, đặt `count` = số lần cao nhất của mức mới (`HEAVY` → 4, `MEDIUM` → 2, `LIGHT` → 0), đặt `probationEndsAt = probationEndsAt cũ + probationFor(mức mới)` (mức mới bắt đầu thử thách ngay lúc giảm). Dừng khi chưa hết hạn hoặc về 0. | `BR-M08-30` |
| `SanctionPolicy.nextBanTerm(previousBans)` | `int` → `BanTerm(duration, permanent)` | `0` → 30 ngày; `1` → 90 ngày; `≥ 2` → vĩnh viễn. `previousBans` đếm mọi ban từng hiệu lực, kể cả gỡ sớm và vĩnh viễn thủ công, không tính ban bị lật do khiếu nại. | `BR-M08-34`, DEC-080 |
| `SanctionServiceImpl.evaluateEscalation(status, now)` | `UserWarningStatus, Instant` → `WarningEvaluation` | `snap = decay(...)`; nếu `isAtCeiling(snap.count)` → `atCeiling = true`; ngược lại `nextCount = snap.count + 1`, `levelAfter = levelFor(nextCount)`, `probationEndsAt = now + probationFor(levelAfter)` (kể cả khi mức không đổi). | `BR-M08-28–30`, `FR-M08-10.02` |
| `AccountService.applyWarningStatus(userId, warningCount, probationEndsAt)` | → `void` | Ghi `user_warning_statuses`; `level` suy từ `levelFor(warningCount)`, không truyền vào. | ARCH §4 (user) |
| `UserQueryService.getRestriction(userId)` | `long` → `UserRestriction` | Đọc `user_warning_statuses` rồi áp `decay(..., now)` trước khi trả, để màn hình và các module khác thấy mức đúng dù job chưa chạy. `canCreatePost()` sai khi `MEDIUM`/`HEAVY`/bị ban; `canComment()` sai khi `HEAVY`/bị ban. | ARCH §4, `BR-M08-31` |
| `SanctionExpiryJob.expireProbations()` | → `void` | Lấy người có `probation_ends_at ≤ now`; mỗi người: khóa trạng thái, `decay`, `applyWarningStatus`. Mỗi người một giao dịch. | ARCH §5.15.2 |
| `SanctionExpiryJob.expireTemporaryBans()` | → `void` | Ban tạm hết hạn → `EXPIRED`, `AccountService.changeStatus(ACTIVE)`. | ARCH §5.15.2, `FR-M08-12` |

#### Đề xuất thiết kế và điểm lệch với tài liệu cũ

- **Thời gian thử thách và giảm bậc theo FR:** `SanctionPolicy` (`probationFor`, `decay`) áp `BR-M08-29–30` (7/10/15 ngày; hết hạn giảm một bậc, không đặt về 0). [`report.md`](report.md), [`report-full.md`](report-full.md) và [`detail.md`](detail.md) đang ghi "thử thách 90 ngày, hết hạn đặt lại về 0" — **lệch FR-M08 v1.7**, cần sửa theo bản này.
- **Giảm bậc theo ARCH-001 §5.15.2:** `SanctionExpiryJob.expireProbations()` giảm bậc người hết thử thách và ghi qua `AccountService.applyWarningStatus`. Vì job có độ trễ, lúc đọc (`UserQueryService.getRestriction`) và lúc ra cảnh cáo (`SanctionServiceImpl.evaluateEscalation`) vẫn gọi `SanctionPolicy.decay` để áp các lần giảm bậc đã đến hạn (ARCH: "`probation_ends_at ≤ now` coi như đã giảm mức, không chờ job").
- **ARCH tự mâu thuẫn về chu kỳ job:** §5.15.2 ghi `SanctionExpiryJob` chạy "mỗi phút", bảng job §7 ghi "1 giờ". Bản này không phụ thuộc chu kỳ vì lúc đọc vẫn tính lại; cần chốt một giá trị trong ARCH.
- **Lưu yêu cầu ban trước khi báo lỗi:** khi chạm trần, giao dịch commit `is_ban_request = true` rồi mới trả `409 BAN_REQUIRED`, để yêu cầu ban không mất dù trả mã lỗi (giữ theo [`detail.md`](detail.md)).
- **Hàm và thuộc tính đề xuất:** `SanctionPolicy.decay`, `SanctionPolicy.isAtCeiling`, `AccountService.findExpiredProbationUserIds` và thuộc tính của `EmailService`, `SseService`, `OwnerSuccessionService` chưa có tài liệu nào khai báo. `levelFor`, `probationFor`, `nextBanTerm`, `expireProbations`, `expireTemporaryBans`, `getRestriction`, `applyWarningStatus` lấy đúng chữ ký ARCH-001.
- **Lệch tên so với [`detail.md`](detail.md):** detail.md dùng `WarningEscalationPolicy` / `BanEscalationPolicy`; bản này theo ARCH dùng một lớp `SanctionPolicy`.

### 5.8.3. Biểu đồ tuần tự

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

    M->>Q: Mở /mod/reports, lọc Đối tượng = Người dùng
    Q->>A: getReportCases(USER, ALL, 1)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=USER&page=1
    S-->>H: 200 OK PageResponse(CaseRowView)
    H-->>A: CaseRowView[]
    A-->>Q: Danh sách vụ Người dùng đang OPEN
    M->>Q: Bấm dòng vụ K88
    Q->>P: Điều hướng tới /mod/reports/88
    P->>A: getReportCase(88)
    A->>H: apiFetch('/mod/reports/88', GET)
    H->>S: GET /api/v1/mod/reports/88
    S-->>H: 200 OK CaseDetailView
    H-->>A: CaseDetailView
    A-->>P: Hồ sơ, số lần và mức cảnh cáo, số lần ban, UNHELD
    M->>P: Bấm Nhận xử lý
    P->>A: claimCase(88)
    A->>H: apiFetch('/mod/reports/88/claim', POST)
    H->>S: POST /api/v1/mod/reports/88/claim
    S-->>H: 200 OK ClaimResponse
    H-->>A: ClaimView
    A-->>P: Đang giữ vụ, mở CaseActionPanel
    M->>AP: Bấm Cảnh cáo
    AP->>P: onSelectCommand(WARN, SUBJECT)
    P->>D: Mở CaseDecisionDialog(WARN)
    M->>D: Nhập lý do và bấm Cảnh cáo
    D->>P: handleSubmitDialog(WARN, targetUserId, -, reason)
    P->>A: warnInCase(88, targetUserId, reason)
    A->>H: apiFetch('/mod/reports/88/warnings', POST, body)
    H->>S: POST /api/v1/mod/reports/88/warnings
    alt Chưa chạm trần (dưới 6 lần)
        S-->>H: 200 OK WarningResponse(warningCount, levelAfter, probationEndsAt)
        H-->>A: WarningView
        A-->>P: Kết quả cảnh cáo
        P->>D: Đóng hộp thoại
        P->>AP: Cập nhật số lần, mức, hạn thử thách và mục Đã áp dụng
    else Đã chạm trần (6 lần, HEAVY)
        S-->>H: 409 BAN_REQUIRED (yêu cầu ban đã được lưu)
        H-->>A: ApiError(BAN_REQUIRED)
        A-->>P: ApiError(BAN_REQUIRED)
        P->>D: Đóng hộp thoại
        P->>A: getReportCase(88)
        A->>H: apiFetch('/mod/reports/88', GET)
        H->>S: GET /api/v1/mod/reports/88
        S-->>H: 200 OK CaseDetailView(isBanRequest = true)
        H-->>A: CaseDetailView
        A-->>P: Vụ có yêu cầu ban
        P->>AP: Hiện banner Vụ có yêu cầu ban, làm nổi nút Ban
        M->>AP: Bấm Ban
        AP->>P: onSelectCommand(BAN, TEMPORARY)
        P->>D: Mở CaseDecisionDialog(BAN)
        M->>D: Giữ hình thức Ban (leo thang), nhập lý do, bấm Ban
        D->>P: handleSubmitDialog(BAN, targetUserId, TEMPORARY, reason)
        P->>A: banInCase(88, targetUserId, TEMPORARY, reason)
        A->>H: apiFetch('/mod/reports/88/bans', POST, body)
        H->>S: POST /api/v1/mod/reports/88/bans
        S-->>H: 200 OK BanResponse(duration, endsAt)
        H-->>A: BanView
        A-->>P: Kết quả ban
        P->>D: Đóng hộp thoại
        P->>AP: Cập nhật Đã áp dụng Ban, mở nút Kết luận
    end
```

[![Biểu đồ tuần tự phía client — Cảnh cáo và leo thang sang Ban](diagrams/M08-user-warn-client-sequence.svg)](diagrams/M08-user-warn-client-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

*Mở hàng chờ và chi tiết vụ*

1. **Mở hàng chờ:** Mod/Admin vào `/mod/reports` và chọn `Đối tượng = Người dùng`.
2. **Tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(USER, ALL, 1)`.
3. **Ủy thác HTTP:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports', GET, query)`.
4. **Gửi request:** `SharedApi` gắn header xác thực, gửi `GET /api/v1/mod/reports?targetType=USER&page=1`.
5. **Nhận hàng chờ:** `Server` trả `200 OK` các vụ `OPEN` xếp theo điểm ưu tiên, kèm nhãn `Yêu cầu ban` nếu có.
6. **Giải mã:** `SharedApi` trả `CaseRowView[]`.
7. **Hiển thị:** `AdministrationApi` trả danh sách cho `ModReportsPage` vẽ bảng.
8. **Chọn vụ:** Mod/Admin bấm dòng vụ `K88`.
9. **Điều hướng:** `ModReportsPage` mở `ModReportCasePage` tại `/mod/reports/88`.
10. **Tải chi tiết:** `ModReportCasePage` gọi `getReportCase(88)`.
11. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/88', GET)`.
12. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/88`.
13. **Nhận chi tiết:** `Server` trả `CaseDetailView` gồm hồ sơ tài khoản, **số lần và mức cảnh cáo hiệu lực** (đã áp giảm bậc), hạn thử thách, số lần đã bị ban, danh sách báo cáo, `holdState = UNHELD`.
14. **Giải mã:** `SharedApi` trả `CaseDetailView`.
15. **Hiển thị:** `ModReportCasePage` hiển thị hồ sơ và nút **Nhận xử lý**.

*Nhận xử lý*

16. **Nhận vụ:** Mod/Admin bấm **Nhận xử lý**.
17. **Gọi API:** `ModReportCasePage` gọi `claimCase(88)`.
18. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/88/claim', POST)`.
19. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/88/claim`.
20. **Nhận kết quả:** `Server` gán người giữ vụ và trả `200 OK ClaimResponse`.
21. **Giải mã:** `SharedApi` trả `ClaimView`.
22. **Mở khung chế tài:** `ModReportCasePage` mở `CaseActionPanel` với các nút `Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý`.

*Cảnh cáo*

23. **Chọn Cảnh cáo:** Mod/Admin bấm **Cảnh cáo** trên `CaseActionPanel`.
24. **Báo lệnh lên trang:** `CaseActionPanel` gọi `onSelectCommand(WARN, SUBJECT)` (người bị cảnh cáo mặc định là đối tượng của vụ).
25. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` ở chế độ Cảnh cáo.
26. **Nhập lý do:** Mod/Admin nhập lý do và bấm **Cảnh cáo**.
27. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(WARN, targetUserId, -, reason)`.
28. **Gọi API:** `ModReportCasePage` bật `isMutating` và gọi `warnInCase(88, targetUserId, reason)`.
29. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/88/warnings', POST, { targetUserId, reason })`.
30. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/88/warnings`.

*Nhánh A — chưa chạm trần (dưới 6 lần)*

31. **Nhận kết quả:** `Server` lưu cảnh cáo và trả `200 OK WarningResponse` gồm số lần mới, mức sau cảnh cáo và hạn thử thách mới (ví dụ 3 lần → `MEDIUM`, hết thử thách sau 10 ngày).
32. **Giải mã:** `SharedApi` trả `WarningView`.
33. **Trả về trang:** `AdministrationApi` trả kết quả cho `ModReportCasePage`.
34. **Đóng hộp thoại:** `ModReportCasePage` đóng `CaseDecisionDialog`.
35. **Cập nhật giao diện:** `CaseActionPanel` hiển thị số lần, mức, hạn thử thách mới và mục `Đã áp dụng: Cảnh cáo`; vụ vẫn `OPEN` để kết luận.

*Nhánh B — đã chạm trần (6 lần, `HEAVY`), leo thang sang Ban*

36. **Nhận `409 BAN_REQUIRED`:** `Server` không ghi cảnh cáo thứ 7, đã lưu `is_ban_request = true` cho vụ, và trả `409 BAN_REQUIRED`.
37. **Chuyển thành lỗi:** `SharedApi` trả `ApiError(BAN_REQUIRED)` (có `caseId`, `isBanRequest = true`).
38. **Báo lên trang:** `AdministrationApi` đưa `ApiError` lên `ModReportCasePage`; trang xử lý mã này như một bước nghiệp vụ, không như lỗi chung.
39. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` đóng `CaseDecisionDialog`.
40. **Tải lại vụ:** `ModReportCasePage` gọi lại `getReportCase(88)`.
41. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/88', GET)`.
42. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/88`.
43. **Nhận vụ mới:** `Server` trả `CaseDetailView` với `isBanRequest = true`.
44. **Giải mã:** `SharedApi` trả `CaseDetailView`.
45. **Trả về trang:** `AdministrationApi` trả dữ liệu mới cho `ModReportCasePage`.
46. **Hiện banner:** `CaseActionPanel` hiện `Vụ có yêu cầu ban` và làm nổi nút **Ban**; nút Cảnh cáo đối tượng không còn tác dụng.
47. **Chọn Ban:** Mod/Admin bấm **Ban**.
48. **Báo lệnh lên trang:** `CaseActionPanel` gọi `onSelectCommand(BAN, TEMPORARY)` (mặc định Ban leo thang).
49. **Mở hộp thoại Ban:** `ModReportCasePage` mở `CaseDecisionDialog` ở chế độ Ban, hiển thị thời hạn sẽ áp dụng theo số lần đã bị ban.
50. **Xác nhận Ban:** Mod/Admin giữ hình thức Ban (leo thang), nhập lý do và bấm **Ban**.
51. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(BAN, targetUserId, TEMPORARY, reason)`.
52. **Gọi API:** `ModReportCasePage` gọi `banInCase(88, targetUserId, TEMPORARY, reason)`.
53. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch('/mod/reports/88/bans', POST, { targetUserId, kind, reason })`.
54. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/88/bans`.
55. **Nhận kết quả:** `Server` lưu `Ban`, khóa tài khoản, thu hồi phiên và trả `200 OK BanResponse` (ví dụ lần đầu bị ban → 30 ngày).
56. **Giải mã:** `SharedApi` trả `BanView`.
57. **Trả về trang:** `AdministrationApi` trả kết quả cho `ModReportCasePage`.
58. **Đóng hộp thoại:** `ModReportCasePage` đóng `CaseDecisionDialog`.
59. **Cập nhật giao diện:** `CaseActionPanel` hiển thị `Đã áp dụng: Ban 30 ngày` và mở nút **Kết luận: Có xử lý**.

#### Phía server

##### 1. Hàng chờ, chi tiết vụ và nhận xử lý

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant RCR as ReportCaseRepository
    participant RR as ReportRepository
    participant UQ as UserQueryService
    participant BR as BanRepository

    HTTP->>C: GET /api/v1/mod/reports?targetType=USER&page=1
    C->>Q: queue(currentUser, ReportQueueFilter(USER, ALL), Pageable(1, 20))
    Q->>RCR: findOpenQueuePage(viewerId, isAdmin, filter, pageable)
    RCR-->>Q: Page~CaseQueueRow~
    Q-->>C: PageResponse~CaseRowView~
    C-->>HTTP: 200 OK PageResponse~CaseRowView~
    HTTP->>C: GET /api/v1/mod/reports/{caseId}
    C->>Q: getDetail(currentUser, caseId)
    Q->>RCR: findById(caseId)
    RCR-->>Q: ReportCase
    Q->>RR: findByReportCaseIdWithEvidences(caseId)
    RR-->>Q: List~Report~
    Q->>UQ: getRestriction(subjectUserId)
    UQ-->>Q: UserRestriction (đã áp SanctionPolicy.decay)
    Q->>BR: countEffectiveBans(subjectUserId)
    BR-->>Q: effectiveBanCount
    Q-->>C: CaseDetailView
    C-->>HTTP: 200 OK CaseDetailView
    HTTP->>C: POST /api/v1/mod/reports/{caseId}/claim
    C->>Q: claim(currentUser, caseId)
    Q->>RCR: claimIfAvailable(caseId, actorId, now, now - 30m)
    RCR-->>Q: updatedRows = 1
    Q-->>C: ClaimResponse
    C-->>HTTP: 200 OK ClaimResponse
```

[![Biểu đồ tuần tự phía server — hàng chờ, chi tiết và nhận xử lý](diagrams/M08-user-warn-server-prepare-sequence.svg)](diagrams/M08-user-warn-server-prepare-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu hàng chờ:** `Client` gửi `GET /api/v1/mod/reports?targetType=USER&page=1` tới `ModReportController`.
2. **Gọi dịch vụ:** `ModReportController` gọi `ReportQueueServiceImpl.queue(...)` trong giao dịch chỉ đọc.
3. **Truy vấn vụ mở:** `ReportQueueServiceImpl` gọi `findOpenQueuePage(...)`: lọc `OPEN`, `targetType = USER`, loại vụ nhắm chính người xem và (với Mod) vụ nhắm tài khoản Mod khác, tính điểm ưu tiên.
4. **Nhận trang dữ liệu:** Repository trả `Page<CaseQueueRow>`.
5. **Đóng gói:** `ReportQueueServiceImpl` tính trạng thái giữ vụ, gắn `isBanRequest`, trả `PageResponse<CaseRowView>`.
6. **Phản hồi:** `ModReportController` trả `200 OK`.
7. **Tiếp nhận yêu cầu chi tiết:** `Client` gửi `GET /api/v1/mod/reports/{caseId}`.
8. **Gọi dịch vụ:** `ModReportController` gọi `getDetail(currentUser, caseId)`.
9. **Đọc vụ:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)`.
10. **Nhận vụ:** Repository trả `ReportCase`.
11. **Đọc báo cáo:** gọi `findByReportCaseIdWithEvidences(caseId)`.
12. **Nhận báo cáo:** Repository trả danh sách `Report` kèm ảnh bằng chứng.
13. **Đọc trạng thái cảnh cáo:** gọi `UserQueryService.getRestriction(subjectUserId)`.
14. **Nhận trạng thái:** trả số lần, mức và hạn thử thách **đã áp các lần giảm bậc đến hạn** (`BR-M08-30`), để Mod thấy đúng mức hiện tại.
15. **Đếm số lần bị ban:** gọi `BanRepository.countEffectiveBans(subjectUserId)` (tính cả ban gỡ sớm, không tính ban bị lật do khiếu nại — `BR-M08-34`).
16. **Nhận số lần:** Repository trả `effectiveBanCount`.
17. **Đóng gói:** `ReportQueueServiceImpl` ghép thành `CaseDetailView`.
18. **Phản hồi:** `ModReportController` trả `200 OK`.
19. **Tiếp nhận lệnh nhận vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim`.
20. **Gọi dịch vụ:** `ModReportController` gọi `claim(currentUser, caseId)` trong `@Transactional`.
21. **Nhận vụ nguyên tử:** `ReportQueueServiceImpl` gọi `claimIfAvailable(caseId, actorId, now, now - 30m)`: chỉ cập nhật khi vụ chưa có người giữ hoặc người giữ cũ đã quá 30 phút không thao tác.
22. **Xác nhận:** Repository trả `updatedRows = 1`.
23. **Đóng gói:** trả `ClaimResponse`.
24. **Phản hồi:** `ModReportController` trả `200 OK`.

##### 2. Cảnh cáo và leo thang (`POST /api/v1/mod/reports/{caseId}/warnings`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant RCR as ReportCaseRepository
    participant RC as ReportCase
    participant AS as AccountService
    participant SS as SanctionServiceImpl
    participant SP as SanctionPolicy
    participant WR as WarningRepository
    participant AU as AuditService
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}
    C->>W: warnUser(actor, caseId, targetUserId, reason)
    Note over W: transactionTemplate.execute mở giao dịch ghi
    W->>CS: lockAndVerifyHeld(actor, caseId, now)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: ReportCase (khóa PESSIMISTIC_WRITE)
    CS->>RC: touchHold(now)
    CS-->>W: HeldCaseContext(caseId, subjectUserId)
    W->>CS: requireValidSanctionTarget(ctx, actor, targetUserId, false)
    W->>AS: getWarningStatusForUpdate(targetUserId)
    AS-->>W: UserWarningStatus (đã khóa)
    W->>SS: evaluateEscalation(status, now)
    SS->>SP: decay(status.warningCount, status.probationEndsAt, now)
    SP-->>SS: WarningStatusSnapshot(effectiveCount, level, probationEndsAt)
    SS->>SP: isAtCeiling(effectiveCount)
    SP-->>SS: atCeiling
    opt Chưa chạm trần
        SS->>SP: levelFor(effectiveCount + 1)
        SP-->>SS: levelAfter
        SS->>SP: probationFor(levelAfter)
        SP-->>SS: Duration (7d / 10d / 15d)
    end
    SS-->>W: WarningEvaluation(effectiveCount, atCeiling, nextCount, levelAfter, probationEndsAt)
    alt Chưa chạm trần (effectiveCount < 6)
        W->>SS: createWarning(targetUserId, targetRole, actorId, caseId, levelAfter, reason, now)
        SS->>WR: save(warning)
        WR-->>SS: Warning
        SS-->>W: Warning
        W->>AS: applyWarningStatus(targetUserId, nextCount, probationEndsAt)
        W->>AU: moderation(WARN) hoặc both(WARN) nếu actor là Admin
        W->>NS: notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)
        Note over W: COMMIT (Warning, UserWarningStatus, ReportCase, log, notification)
        W->>SSE: send(targetUserId, notification.created, payload)
        W-->>C: WarningResponse
        C-->>HTTP: 200 OK WarningResponse
    else Đã chạm trần (effectiveCount == 6, HEAVY)
        opt targetUserId là đối tượng của vụ
            W->>CS: markBanRequest(caseId)
            CS->>RC: markBanRequest()
        end
        Note over W: COMMIT is_ban_request và last_holder_action_at, không tạo Warning
        W-->>C: ném BusinessException(BAN_REQUIRED)
        C-->>HTTP: 409 BAN_REQUIRED (ApiExceptionHandler)
    end
```

[![Biểu đồ tuần tự phía server — Cảnh cáo và leo thang](diagrams/M08-user-warn-server-warn-sequence.svg)](diagrams/M08-user-warn-server-warn-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/warnings` kèm `{ targetUserId, reason }`.
2. **Gọi workflow:** `ModerationWorkflowController` kiểm `@Valid WarnUserRequest` rồi gọi `warnUser(...)`. Phương thức không gắn `@Transactional`; nó mở giao dịch bằng `transactionTemplate.execute` để tự quyết lúc commit.
3. **Khóa vụ:** gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, now)`.
4. **Khóa bản ghi vụ:** `CaseResolutionServiceImpl` gọi `findByIdForUpdate(caseId)`.
5. **Nhận vụ đã khóa:** Repository trả `ReportCase`; dịch vụ kiểm vụ còn `OPEN` và người gọi đang giữ vụ trong hạn 30 phút.
6. **Gia hạn giữ vụ:** gọi `ReportCase.touchHold(now)`.
7. **Trả ngữ cảnh:** trả `HeldCaseContext(caseId, subjectUserId)`.
8. **Kiểm người bị cảnh cáo:** `requireValidSanctionTarget(ctx, actor, targetUserId, false)`: người đó là đối tượng của vụ hoặc người báo cáo là người dùng; Mod không cảnh cáo Mod/Admin; Admin không cảnh cáo Admin hay chính mình.
9. **Khóa trạng thái cảnh cáo:** gọi `AccountService.getWarningStatusForUpdate(targetUserId)` (`SELECT ... FOR UPDATE`).
10. **Nhận trạng thái:** trả `UserWarningStatus` đã khóa (số lần, hạn thử thách như đang lưu).
11. **Đánh giá leo thang:** gọi `SanctionServiceImpl.evaluateEscalation(status, now)`.
12. **Áp giảm bậc đến hạn:** gọi `SanctionPolicy.decay(warningCount, probationEndsAt, now)`. Ví dụ đang lưu 6 lần, hết thử thách `HEAVY` từ 3 ngày trước → về `MEDIUM` 4 lần, thử thách 10 ngày tính từ lúc giảm.
13. **Nhận số lần hiệu lực:** trả `WarningStatusSnapshot(effectiveCount, level, probationEndsAt)`.
14. **Kiểm trần:** gọi `isAtCeiling(effectiveCount)` (`effectiveCount >= 6`).
15. **Nhận kết quả:** trả `atCeiling`.
16. *(Chưa chạm trần)* **Tính mức mới:** gọi `levelFor(effectiveCount + 1)`.
17. *(Chưa chạm trần)* Trả `levelAfter` (ví dụ 4 + 1 = 5 → `HEAVY`).
18. *(Chưa chạm trần)* **Tính thời gian thử thách:** gọi `probationFor(levelAfter)`.
19. *(Chưa chạm trần)* Trả 7 / 10 / 15 ngày; `probationEndsAt = now + Duration`, áp cả khi mức không đổi (`BR-M08-29`).
20. **Trả kết quả đánh giá:** trả `WarningEvaluation(effectiveCount, atCeiling, nextCount, levelAfter, probationEndsAt)`.

*Nhánh chưa chạm trần*

21. **Tạo cảnh cáo:** gọi `SanctionServiceImpl.createWarning(...)` với snapshot `targetRole` và `levelAfter`.
22. **Lưu:** `SanctionServiceImpl` gọi `WarningRepository.save(warning)`.
23. **Nhận bản ghi:** Repository trả `Warning` đã có `id`.
24. **Trả về workflow:** trả `Warning`.
25. **Cập nhật trạng thái cảnh cáo:** gọi `AccountService.applyWarningStatus(targetUserId, nextCount, probationEndsAt)`; mức được suy lại từ `nextCount`.
26. **Ghi nhật ký:** gọi `AuditService.moderation(WARN)`; nếu là Admin thì `both(...)` ghi cả `ModerationLog` và `AdminLog`.
27. **Lưu thông báo:** gọi `NotificationService.notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)` (`FR-M08-10.03`).
28. **Đẩy SSE sau commit:** giao dịch commit nguyên tử; sau đó `SseService.send(targetUserId, notification.created, ...)`.
29. **Trả kết quả:** trả `WarningResponse`.
30. **Phản hồi:** `ModerationWorkflowController` trả `200 OK`.

*Nhánh đã chạm trần*

31. **Đánh dấu yêu cầu ban:** nếu người bị cảnh cáo là đối tượng của vụ, gọi `CaseResolutionServiceImpl.markBanRequest(caseId)`.
32. **Đặt cờ trên vụ:** gọi `ReportCase.markBanRequest()` đặt `is_ban_request = true`. Không tạo cảnh cáo thứ 7 (`FR-M08-10.10`, QA-354).
33. **Commit rồi báo:** giao dịch commit cờ yêu cầu ban và mốc giữ vụ; sau commit, workflow ném `BusinessException(BAN_REQUIRED)`.
34. **Phản hồi:** `ApiExceptionHandler` trả `409 BAN_REQUIRED` kèm `caseId`, `userId`, `isBanRequest = true`.

##### 3. Ban sau yêu cầu ban (`POST /api/v1/mod/reports/{caseId}/bans`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant AS as AccountService
    participant SS as SanctionServiceImpl
    participant BR as BanRepository
    participant SP as SanctionPolicy
    participant SE as SessionService
    participant OS as OwnerSuccessionService
    participant AU as AuditService
    participant NS as NotificationService
    participant SSE as SseService
    participant EM as EmailService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind = TEMPORARY, reason}
    C->>W: banUser(actor, caseId, targetUserId, TEMPORARY, reason)
    Note over W: transactionTemplate.execute mở giao dịch ghi
    W->>CS: lockAndVerifyHeld(actor, caseId, now)
    CS-->>W: HeldCaseContext
    W->>CS: requireValidSanctionTarget(ctx, actor, targetUserId, true)
    W->>AS: getWarningStatusForUpdate(targetUserId)
    AS-->>W: UserWarningStatus (đã khóa)
    W->>SS: createBan(targetUserId, targetRole, actorId, caseId, TEMPORARY, reason, now)
    SS->>BR: existsActiveByBannedUserId(targetUserId)
    BR-->>SS: false
    SS->>BR: countEffectiveBans(targetUserId)
    BR-->>SS: effectiveBanCount
    SS->>SP: nextBanTerm(effectiveBanCount)
    SP-->>SS: BanTerm(30d / 90d / PERMANENT)
    SS->>BR: save(ban)
    BR-->>SS: Ban
    SS-->>W: Ban
    W->>AS: changeStatus(targetUserId, BANNED, endsAt)
    opt Người bị ban là Mod (chỉ Admin được ban Mod)
        W->>AS: revokeModeratorRole(targetUserId)
        W->>AU: admin(REVOKE_MOD_ON_BAN)
    end
    W->>SE: revokeAll(targetUserId)
    W->>OS: handleOwnerUnavailable(targetUserId)
    W->>AU: moderation(BAN) hoặc both(BAN) nếu actor là Admin
    W->>NS: notify(targetUserId, BANNED, banRefs + appealLink)
    Note over W: COMMIT (Ban, User, phiên, nhóm, log, notification)
    W->>SSE: send(targetUserId, session.revoked, payload)
    W->>SSE: send(targetUserId, notification.created, payload)
    W->>EM: sendBanNotification(email, banPayload + appealLink)
    W-->>C: BanResponse
    C-->>HTTP: 200 OK BanResponse
```

[![Biểu đồ tuần tự phía server — Ban sau yêu cầu ban](diagrams/M08-user-warn-server-ban-sequence.svg)](diagrams/M08-user-warn-server-ban-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/bans` kèm `{ targetUserId, kind = TEMPORARY, reason }`.
2. **Gọi workflow:** `ModerationWorkflowController` gọi `banUser(...)`; workflow mở giao dịch bằng `transactionTemplate`.
3. **Khóa vụ:** gọi `lockAndVerifyHeld(actor, caseId, now)` (khóa `ReportCase`, kiểm giữ vụ, `touchHold`).
4. **Nhận ngữ cảnh:** trả `HeldCaseContext`.
5. **Kiểm người bị ban:** `requireValidSanctionTarget(..., true)`: Mod chỉ ban `USER`; Admin ban được Mod; không ai ban được Admin.
6. **Khóa trạng thái tài khoản:** gọi `getWarningStatusForUpdate(targetUserId)` để hai lệnh ban cùng lúc không chạy song song.
7. **Nhận trạng thái:** trả `UserWarningStatus` đã khóa.
8. **Tạo ban:** gọi `SanctionServiceImpl.createBan(...)`.
9. **Kiểm ban đang hiệu lực:** `SanctionServiceImpl` gọi `existsActiveByBannedUserId(targetUserId)`.
10. **Chưa có ban hiệu lực:** Repository trả `false`.
11. **Đếm số lần đã bị ban:** gọi `countEffectiveBans(targetUserId)`.
12. **Nhận số lần:** trả `effectiveBanCount`.
13. **Tính thời hạn:** vì `kind = TEMPORARY` (Ban leo thang), gọi `SanctionPolicy.nextBanTerm(effectiveBanCount)`. Ban vĩnh viễn thủ công bỏ qua bước này (`BR-M08-35`).
14. **Nhận thời hạn:** chưa từng bị ban → 30 ngày; 1 lần → 90 ngày; từ 2 lần → vĩnh viễn (`BR-M08-34`); `endsAt = now + duration` hoặc `null` nếu vĩnh viễn.
15. **Lưu ban:** gọi `BanRepository.save(ban)` với snapshot `targetRole`.
16. **Nhận bản ghi:** trả `Ban`.
17. **Trả về workflow:** trả `Ban`.
18. **Khóa tài khoản:** gọi `AccountService.changeStatus(targetUserId, BANNED, endsAt)` cập nhật `users.status` và `ban_ends_at`.
19. *(Người bị ban là Mod)* **Thu hồi vai trò Mod:** gọi `revokeModeratorRole(targetUserId)`.
20. *(Người bị ban là Mod)* **Ghi nhật ký quản trị:** gọi `AuditService.admin(REVOKE_MOD_ON_BAN)`.
21. **Thu hồi phiên:** gọi `SessionService.revokeAll(targetUserId)`.
22. **Chuyển Owner nhóm:** gọi `OwnerSuccessionService.handleOwnerUnavailable(targetUserId)` (M11).
23. **Ghi nhật ký ban:** gọi `AuditService.moderation(BAN)` hoặc `both(...)` nếu là Admin.
24. **Lưu thông báo:** gọi `NotificationService.notify(targetUserId, BANNED, banRefs + appealLink)`.
25. **Đẩy `session.revoked` sau commit:** giao dịch commit nguyên tử; sau đó `SseService.send(targetUserId, session.revoked, ...)` đăng xuất người bị ban khỏi mọi tab.
26. **Đẩy thông báo:** gọi `SseService.send(targetUserId, notification.created, ...)`.
27. **Gửi email:** gọi `EmailService.sendBanNotification(email, banPayload + appealLink)`; lỗi gửi email chỉ ghi log, không hoàn tác lệnh ban.
28. **Trả kết quả:** trả `BanResponse`.
29. **Phản hồi:** `ModerationWorkflowController` trả `200 OK`.

##### 4. Hết thử thách — giảm bậc tự động (`SanctionExpiryJob.expireProbations`)

```mermaid
sequenceDiagram
    autonumber
    participant J as SanctionExpiryJob
    participant AS as AccountService
    participant SP as SanctionPolicy

    J->>AS: findExpiredProbationUserIds(now, 500)
    AS-->>J: List~Long~ userIds (probation_ends_at <= now)
    loop Từng userId, mỗi người một giao dịch
        J->>AS: getWarningStatusForUpdate(userId)
        AS-->>J: UserWarningStatus (đã khóa)
        J->>SP: decay(warningCount, probationEndsAt, now)
        SP-->>J: WarningStatusSnapshot(count, level, probationEndsAt)
        J->>AS: applyWarningStatus(userId, count, probationEndsAt)
    end
```

[![Biểu đồ tuần tự phía server — giảm bậc cảnh cáo khi hết thử thách](diagrams/M08-user-warn-server-expiry-sequence.svg)](diagrams/M08-user-warn-server-expiry-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tìm người hết thử thách:** theo lịch, `SanctionExpiryJob.expireProbations()` gọi `AccountService.findExpiredProbationUserIds(now, 500)` (lấy theo lô).
2. **Nhận danh sách:** trả các `userId` có `probation_ends_at ≤ now` và số lần cảnh cáo > 0.
3. **Khóa trạng thái:** với từng người, trong giao dịch riêng, gọi `getWarningStatusForUpdate(userId)` để không chạy chồng với một lệnh Cảnh cáo đang diễn ra.
4. **Nhận trạng thái:** trả `UserWarningStatus` đã khóa; nếu trong lúc chờ khóa người đó vừa bị cảnh cáo mới (hạn đã dời), `decay` sẽ không đổi gì.
5. **Tính giảm bậc:** gọi `SanctionPolicy.decay(warningCount, probationEndsAt, now)`.
6. **Nhận kết quả:** ví dụ `HEAVY` 6 lần hết hạn lúc 09:00 16/10 → `MEDIUM` 4 lần, hết thử thách 09:00 26/10; nếu job chạy trễ qua nhiều mốc thì giảm nhiều bậc một lần.
7. **Ghi lại:** gọi `AccountService.applyWarningStatus(userId, count, probationEndsAt)`.

> **Cảnh cáo người báo cáo ác ý:** dùng đúng các sơ đồ trên với `targetUserId` là người báo cáo (`FR-M08-10.04`). Khi người đó đã chạm trần, máy chủ vẫn trả `409 BAN_REQUIRED` nhưng **không** đặt cờ yêu cầu ban cho vụ (bước 31–32 sơ đồ 2 bị bỏ qua, vì vụ là về đối tượng chứ không về người báo cáo); Mod/Admin chọn Ban với `targetUserId` là người báo cáo.
