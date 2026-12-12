<!-- [Vietnamese Doc] Báo cáo đầu-cuối (luồng chuẩn) thiết kế lớp và tuần tự biến thể M08_user-report — Xử lý báo cáo vi phạm đối với Người dùng; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.8. M08 — Xử lý báo cáo vi phạm (Biến thể Người dùng) — bản đầu-cuối

- **Tác nhân:** `ACT-008` (Mod — quyền điều phối kiểm duyệt, chỉ chế tài tài khoản `USER`) và `ACT-007` (Admin kế thừa quyền Mod, có thể cảnh cáo hoặc ban Mod và ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị chặn ở cả guard giao diện và cổng bảo mật API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`), lọc theo đối tượng **Người dùng** (`targetType = USER`), mở trang **Chi tiết vụ báo cáo** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý** (`claim`), áp dụng chế tài tài khoản qua hộp thoại xác nhận (`SCR-M08-04`) gồm **Cảnh cáo** (`POST /warnings` — áp cho đối tượng hoặc người báo cáo ác ý) hoặc **Ban** (`POST /bans` — ban leo thang 30/90/vĩnh viễn hoặc `Ban vĩnh viễn` thủ công), rồi gửi lệnh **Kết luận vụ** (`POST /conclude`). Hai lệnh `POST /warnings` và `POST /bans` cũng được dùng chung trong toàn bộ bốn biến thể M08.
- **Kết quả nghiệp vụ:** Theo `BR-M08-17`, biến thể này không gỡ avatar/bio mà chỉ áp chế tài tài khoản; **Cảnh cáo** (khi mức hiện tại `< HEAVY`) tăng bậc 1–6 kèm hạn thử thách 90 ngày, lưu `Warning(targetRole)` và thông báo `WARNING_ISSUED` có `appealLink`; **Ban** lưu `Ban(targetRole)`, đặt `User.status = BANNED` và `ban_ends_at`, thu hồi vai trò Mod kèm `AdminLog(REVOKE_MOD_ON_BAN)` nếu Admin ban Mod, thu hồi toàn bộ phiên (`SessionService.revokeAll`), chuyển Owner nhóm theo M11 (`OwnerSuccessionService.handleOwnerUnavailable`), lưu thông báo `BANNED` có `appealLink`, rồi sau commit đẩy SSE (`session.revoked`, `notification.created`) và gửi email thông báo bị ban.
- **Khác với [`report.md`](report.md):** bản này bổ sung sơ đồ server cho bước **tải hàng chờ** (`GET /mod/reports`), thay ghi chú "nạp hồ sơ tài khoản" trong bước mở chi tiết vụ bằng các lời gọi thật (`UserQueryService.getRestriction`, `BanRepository.countEffectiveBans`), và bổ sung thuộc tính cho các lớp trong biểu đồ lớp. Vẫn chỉ gồm thành phần cốt lõi của luồng chuẩn.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), đặc tả use case [US-M08 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M08.md), kịch bản [SC-M08 (Đang soạn)](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Phần dùng chung M08 (`M08_common/detail.md`)](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể Người dùng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#2-biểu-đồ-lớp-thiết-kế) và [`M08_common/detail.md`](../M08_common/detail.md#6-sơ-đồ-phân-tích-và-thiết-kế-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể Người dùng được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`, `SCR-M08-02`): lọc hàng chờ theo `Đối tượng = Người dùng`, hiển thị nhãn `Yêu cầu ban`, điểm ưu tiên và điều hướng vào chi tiết vụ.
  - `ModReportCasePage` (`/mod/reports/:id`, `SCR-M08-03`): nạp hồ sơ tài khoản bị báo cáo (không có thao tác sửa avatar/bio), tóm tắt cảnh cáo/ban, điều phối nhận xử lý (`handleClaim`), chế tài tài khoản và kết luận vụ.
  - `CaseActionPanel`: hiển thị nhóm nút `Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý` cùng hai nút kết luận vụ.
  - `CaseDecisionDialog` (`SCR-M08-04`): hộp thoại xác nhận cho Cảnh cáo (chọn đối tượng/người báo cáo + lý do), Ban (chọn `BanKind` `TEMPORARY` / `PERMANENT` + lý do) và Kết luận vụ.
- **Tầng gọi API (`API`):**
  - `AdministrationApi`: cung cấp `getReportCases`, `getReportCase`, `claimCase`, `warnInCase`, `banInCase` và `concludeCase`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gắn xác thực và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `CaseRowView`, `CaseDetailView`, `ClaimView`, `WarningView`, `BanView` và `CaseConcludedView`.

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
            +handleClaim() void
            +handleOpenDialog(kind: CaseCommandKind, preset: string) void
            +handleSubmitDialog(kind: CaseCommandKind, targetUserId: number, option: string, reason: string) void
        }

        class CaseActionPanel {
            +warningLevel: WarningLevel
            +isBanRequest: boolean
            +hasActiveBan: boolean
            +appliedMeasures: string[]
            +onSelectCommand(kind: CaseCommandKind, preset: string) void
        }

        class CaseDecisionDialog {
            +kind: CaseCommandKind
            +preset: string
            +pending: boolean
            -selectedBanKind: BanKind
            -selectedUserId: number
            -reason: string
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
            +concludeCase(caseId: number, conclusion: ReportConclusion, reason: string) Promise~CaseConcludedView~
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
            +topReason: string
            +reportCount: number
            +source: QueueSourceFilter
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
            +holderName: string | null
            +reports: ReportView[]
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
            +endsAt: string
            +modRoleRevoked: boolean
        }

        class CaseConcludedView {
            +caseId: number
            +status: ReportCaseStatus
            +conclusion: ReportConclusion
            +concludedAt: string
        }
    }

    ModReportsPage ..> ModReportCasePage : điều hướng tới chi tiết vụ
    ModReportsPage ..> AdministrationApi : đọc hàng chờ vụ Người dùng
    ModReportsPage o-- CaseRowView : hiển thị bảng hàng chờ
    ModReportCasePage *-- CaseActionPanel : hiển thị khung chế tài tài khoản
    ModReportCasePage *-- CaseDecisionDialog : mở khi xác nhận lệnh
    ModReportCasePage ..> AdministrationApi : đọc chi tiết, nhận vụ và gửi lệnh
    ModReportCasePage o-- CaseDetailView : hiển thị hồ sơ và trạng thái vụ
    AdministrationApi --> SharedApi : gửi HTTP qua apiFetch
    AdministrationApi ..> CaseRowView : trả danh sách hàng chờ
    AdministrationApi ..> CaseDetailView : trả chi tiết vụ
    AdministrationApi ..> ClaimView : trả kết quả nhận vụ
    AdministrationApi ..> WarningView : trả kết quả cảnh cáo
    AdministrationApi ..> BanView : trả kết quả ban
    AdministrationApi ..> CaseConcludedView : trả kết quả kết luận vụ
```

[![Biểu đồ lớp phía client — M08 biến thể Người dùng](diagrams/M08-user-full-client-classes.svg)](diagrams/M08-user-full-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController` (`/api/v1/mod/reports`): tiếp nhận đọc hàng chờ (`listQueue`), đọc chi tiết (`getDetail`) và nhận xử lý (`claim`).
  - `ModerationWorkflowController` (`/api/v1/mod/reports/{caseId}/...`): tiếp nhận lệnh **Cảnh cáo** (`warnUser`), **Ban** (`banUser`) và **Kết luận vụ** (`conclude`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueService` / `ReportQueueServiceImpl`: nạp hàng chờ `OPEN` (`queue`), chi tiết vụ người dùng (`getDetail`, đọc thêm hạn chế tài khoản qua `UserQueryService` và số lần ban qua `BanRepository`) và nhận xử lý nguyên tử (`claim`).
  - `ModerationWorkflowService` / `ModerationWorkflowServiceImpl`: điều phối xuyên module qua `TransactionTemplate` (`administration`, `user`, `group`, `notification`), đẩy SSE và gửi email sau commit.
  - `CaseResolutionService` / `CaseResolutionServiceImpl`: khóa bi quan `ReportCase`, xác minh quyền giữ 30 phút, xác minh đối tượng chế tài hợp lệ và đóng vụ `conclude`.
  - `SanctionService` / `SanctionServiceImpl`: tính leo thang cảnh cáo 1–6 (tự đặt lại nếu quá hạn thử thách 90 ngày), tính thời hạn ban (`30d` / `90d` / `PERMANENT`) và lưu `Warning` / `Ban` kèm `targetRole`.
  - `AccountService`, `SessionService` và `OwnerSuccessionService`: khóa/cập nhật `UserWarningStatus`, đổi `User.status = BANNED`, thu hồi vai trò Mod (nếu Admin ban Mod), thu hồi toàn bộ phiên và chuyển Owner nhóm M11.
  - `AuditService` / `AuditServiceImpl`: ghi `ModerationLog` và `AdminLog` (bao gồm `REVOKE_MOD_ON_BAN`).
  - `NotificationService`, `EmailService` và `SseService`: lưu thông báo có `appealLink`, đẩy SSE (`session.revoked`, `notification.created`) và gửi email `BANNED` sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository`, `ModerationLogRepository` và `AdminLogRepository`.
- **Tầng thực thể (`Entities`):**
  - `ReportCase`, `Report`, `UserWarningStatus`, `Warning`, `Ban`, `ModerationLog` và `AdminLog`.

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
            +conclude(caseId: long, request: ConcludeCaseRequest) CaseConcludedResponse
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
            -caseAccessGuard: CaseAccessGuard
            -clock: Clock
            +queue(viewer: CurrentUser, filter: ReportQueueFilter, pageable: Pageable) PageResponse~CaseRowView~
            +getDetail(viewer: CurrentUser, caseId: long) CaseDetailView
            +claim(actor: CurrentUser, caseId: long) ClaimResponse
        }

        class ModerationWorkflowService {
            <<interface>>
            +warnUser(actor: CurrentUser, caseId: long, targetUserId: long, reason: String) WarningResponse
            +banUser(actor: CurrentUser, caseId: long, targetUserId: long, kind: BanKind, reason: String) BanResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class ModerationWorkflowServiceImpl {
            -caseResolutionService: CaseResolutionService
            -sanctionService: SanctionService
            -accountService: AccountService
            -sessionService: SessionService
            -ownerSuccessionService: OwnerSuccessionService
            -auditService: AuditService
            -notificationService: NotificationService
            -emailService: EmailService
            -sseService: SseService
            -transactionTemplate: TransactionTemplate
            +warnUser(actor: CurrentUser, caseId: long, targetUserId: long, reason: String) WarningResponse
            +banUser(actor: CurrentUser, caseId: long, targetUserId: long, kind: BanKind, reason: String) BanResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class CaseResolutionService {
            <<interface>>
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, now: Instant) HeldCaseContext
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class CaseResolutionServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -auditService: AuditService
            -caseAccessGuard: CaseAccessGuard
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, now: Instant) HeldCaseContext
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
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
            -warningPolicy: WarningEscalationPolicy
            -banPolicy: BanEscalationPolicy
            +evaluateEscalation(status: UserWarningStatus, now: Instant) WarningEvaluation
            +createWarning(targetUserId: long, targetRole: Role, actorId: long, caseId: long, levelAfter: WarningLevel, reason: String, now: Instant) Warning
            +createBan(targetUserId: long, targetRole: Role, actorId: long, caseId: long, kind: BanKind, reason: String, now: Instant) Ban
        }

        class AccountService {
            -userRepository: UserRepository
            -warningStatusRepository: UserWarningStatusRepository
            +getWarningStatusForUpdate(userId: long) UserWarningStatus
            +applyWarningStatus(userId: long, count: int, level: WarningLevel, probationEndsAt: Instant) void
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

        class AuditServiceImpl {
            -moderationLogRepository: ModerationLogRepository
            -adminLogRepository: AdminLogRepository
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
            +admin(adminEntry: AdminEntry) void
        }

        class NotificationService {
            -notificationRepository: NotificationRepository
            +notify(recipientId: long, eventType: NotificationEventType, payload: NotificationPayload) void
        }

        class EmailService {
            -mailSender: JavaMailSender
            -appealBaseUrl: String
            +sendBanNotification(email: String, payload: BanEmailPayload) void
        }

        class SseService {
            -emitters: Map~Long, SseEmitter~
            +send(recipientId: long, eventName: String, data: Object) void
        }

        class UserQueryService {
            <<interface>>
            +getRestriction(userId: long) UserRestrictionView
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
            +findHumanReporterIdsByCaseId(caseId: Long) List~Long~
        }

        class WarningRepository {
            <<interface>>
            +save(warning: Warning) Warning
        }

        class BanRepository {
            <<interface>>
            +countEffectiveBans(userId: Long) int
            +existsActiveByBannedUserId(userId: Long) boolean
            +save(ban: Ban) Ban
        }

        class ModerationLogRepository {
            <<interface>>
            +save(log: ModerationLog) ModerationLog
        }

        class AdminLogRepository {
            <<interface>>
            +save(log: AdminLog) AdminLog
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
            +conclude(conclusion: ReportConclusion, reason: String, actorId: Long, now: Instant) void
        }

        class Report {
            -id: Long
            -reportCaseId: Long
            -reporterId: Long
            -reason: String
            -isAiCreated: boolean
        }

        class UserWarningStatus {
            -userId: Long
            -warningCount: int
            -level: WarningLevel
            -probationEndsAt: Instant
            -banEndsAt: Instant
        }

        class Warning {
            -id: Long
            -userId: Long
            -reportCaseId: Long
            -targetRole: Role
            -levelAfter: WarningLevel
            -reason: String
            -issuedAt: Instant
        }

        class Ban {
            -id: Long
            -bannedUserId: Long
            -reportCaseId: Long
            -targetRole: Role
            -kind: BanKind
            -duration: BanDuration
            -endsAt: Instant
            -reason: String
        }

        class ModerationLog {
            -id: Long
            -actorId: Long
            -reportCaseId: Long
            -actionType: ModerationActionType
            -reason: String
            -createdAt: Instant
        }

        class AdminLog {
            -id: Long
            -actorId: Long
            -reportCaseId: Long
            -actionType: AdminActionType
            -reason: String
            -createdAt: Instant
        }
    }

    ModReportController --> ReportQueueService : đọc vụ và nhận xử lý
    ModerationWorkflowController --> ModerationWorkflowService : gọi chế tài và kết luận
    ReportQueueService <|.. ReportQueueServiceImpl
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    SanctionService <|.. SanctionServiceImpl
    AuditService <|.. AuditServiceImpl
    ReportQueueServiceImpl --> ReportCaseRepository : truy vấn và claim vụ
    ReportQueueServiceImpl --> ReportRepository : đọc danh sách báo cáo
    ReportQueueServiceImpl --> BanRepository : đếm ban hiệu lực
    ReportQueueServiceImpl --> UserQueryService : đọc hạn chế tài khoản
    ModerationWorkflowServiceImpl --> CaseResolutionService : khóa vụ và đóng vụ
    ModerationWorkflowServiceImpl --> SanctionService : lưu Warning và Ban
    ModerationWorkflowServiceImpl --> AccountService : cập nhật trạng thái tài khoản
    ModerationWorkflowServiceImpl --> SessionService : thu hồi toàn bộ phiên
    ModerationWorkflowServiceImpl --> OwnerSuccessionService : chuyển Owner nhóm M11
    ModerationWorkflowServiceImpl --> AuditService : ghi nhật ký
    ModerationWorkflowServiceImpl --> NotificationService : lưu thông báo có appealLink
    ModerationWorkflowServiceImpl --> EmailService : gửi email sau commit
    ModerationWorkflowServiceImpl --> SseService : đẩy SSE sau commit
    CaseResolutionServiceImpl --> ReportCaseRepository : khóa bi quan ReportCase
    CaseResolutionServiceImpl --> ReportRepository : tìm người báo cáo người dùng
    CaseResolutionServiceImpl --> AuditService : ghi nhật ký kết luận
    SanctionServiceImpl --> WarningRepository : lưu cảnh cáo
    SanctionServiceImpl --> BanRepository : đếm và lưu ban
    AccountService ..> UserWarningStatus : khóa và cập nhật
    AuditServiceImpl --> ModerationLogRepository : lưu log kiểm duyệt
    AuditServiceImpl --> AdminLogRepository : lưu log quản trị
    ReportCaseRepository ..> ReportCase : quản lý
    ReportRepository ..> Report : truy vấn
    WarningRepository ..> Warning : quản lý
    BanRepository ..> Ban : quản lý
    ModerationLogRepository ..> ModerationLog : lưu trữ
    AdminLogRepository ..> AdminLog : lưu trữ
    ReportCase "1" o-- "1..*" Report : R-M08-01
    ReportCase "0..1" o-- "0..*" Warning : R-M08-10
    ReportCase "1" o-- "0..*" Ban : R-M08-11
    ReportCase "0..1" o-- "0..*" ModerationLog : R-M08-25
    ReportCase "0..1" o-- "0..*" AdminLog : R-M10-10
```

[![Biểu đồ lớp phía server — M08 biến thể Người dùng](diagrams/M08-user-full-server-classes.svg)](diagrams/M08-user-full-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Không gỡ avatar/bio trong vụ báo cáo người dùng (`BR-M08-17`); khóa bi quan `ReportCase` → `UserWarningStatus` để ngăn leo thang sai bậc hoặc tạo hai lệnh ban `ACTIVE` song song; ban Admin bị cấm hoàn toàn và Mod không được chế tài Mod/Admin; thông báo `WARNING_ISSUED` và `BANNED` luôn kèm `appealLink` (`BR-M08-13`); đẩy SSE `session.revoked` và gửi email `BANNED` luôn thực hiện sau khi DB commit (không dùng Spring events hay `@Async`).
- **Đề xuất thiết kế đã ghi nhận:** Tách giao dịch `TransactionTemplate` trong `ModerationWorkflowServiceImpl` để hỗ trợ cả đẩy SSE/email sau commit lẫn nhánh ngoại lệ đặc biệt **committed non-2xx** `409 BAN_REQUIRED` khi cảnh cáo người ở mức `HEAVY` (chi tiết tại `detail.md`).
- **Thuộc tính đề xuất trong bản đầu-cuối:** Các thuộc tính phụ thuộc sau chưa được khai báo ở tài liệu thiết kế nào và được đề xuất ở đây: `EmailService` (`mailSender`, `appealBaseUrl`), `SseService` (`emitters`), `OwnerSuccessionService` (`groupRepository`, `groupMemberRepository`). Các thuộc tính còn lại lấy theo [`detail.md`](detail.md#2-biểu-đồ-lớp-thiết-kế), [`M08_common/detail.md`](../M08_common/detail.md) và thiết kế `SessionService` / `NotificationService` ở các module khác.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DEP-DB-M08-v0.5` (`downstream-changes.md` §1–2) cần bổ sung `user_warning_statuses.ban_ends_at`, chuyển sở hữu `user_warning_statuses` sang `user`, thêm `warnings.target_role`, `bans.target_role` và chỉ mục duy nhất một phần `bans(banned_user_id) WHERE status = 'ACTIVE'`.

### 5.8.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.8.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, nhánh **committed non-2xx `409 BAN_REQUIRED`** khi cảnh cáo người ở mức `HEAVY`, xung đột ban `ACTIVE` (`409 CONFLICT`), vi phạm phân cấp vai trò (`403 FORBIDDEN`), tự nhả 30 phút (`409 CASE_NOT_HELD`), rollback và ma trận kiểm chứng được đặc tả chi tiết trong [`detail.md`](detail.md#5-biểu-đồ-tuần-tự-chi-tiết) và [`M08_common/detail.md`](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung).

#### Phía client

Trình bày luồng chuẩn trọn hành trình phía client của biến thể Người dùng: lọc hàng chờ người dùng tại `/mod/reports`, mở chi tiết vụ `/mod/reports/:id`, bấm **Nhận xử lý**, mở `CaseDecisionDialog` gửi lệnh **Cảnh cáo** hoặc **Ban**, rồi mở hộp thoại **Kết luận vụ** và chuyển sang trạng thái chỉ đọc `concluded`.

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

    M->>Q: Mở /mod/reports và chọn lọc Đối tượng = Người dùng
    Q->>A: getReportCases(USER, source, page)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=USER&page=1
    S-->>H: 200 OK PageResponse(CaseRowView)
    H-->>A: CaseRowView[]
    A-->>Q: danh sách vụ Người dùng đang OPEN
    M->>Q: Bấm dòng vụ K88
    Q->>P: Điều hướng tới /mod/reports/88
    P->>A: getReportCase(88)
    A->>H: apiFetch('/mod/reports/88', GET)
    H->>S: GET /api/v1/mod/reports/88
    S-->>H: 200 OK CaseDetailView
    H-->>A: CaseDetailView
    A-->>P: hồ sơ tài khoản, lịch sử cảnh cáo/ban và trạng thái UNHELD
    M->>P: Bấm nút Nhận xử lý
    P->>A: claimCase(88)
    A->>H: apiFetch('/mod/reports/88/claim', POST)
    H->>S: POST /api/v1/mod/reports/88/claim
    S-->>H: 200 OK ClaimResponse
    H-->>A: ClaimView
    A-->>P: xác nhận giữ vụ (mở khóa CaseActionPanel)
    M->>AP: Chọn Cảnh cáo hoặc Ban
    AP->>P: onSelectCommand(kind, preset)
    P->>D: Mở CaseDecisionDialog(kind, preset)
    M->>D: Chọn hình thức (nếu Ban), nhập lý do và bấm xác nhận
    D->>P: handleSubmitDialog(kind, targetUserId, option, reason)
    P->>A: warnInCase(88, targetUserId, reason) hoặc banInCase(88, targetUserId, kind, reason)
    A->>H: apiFetch('/mod/reports/88/warnings|bans', POST, body)
    H->>S: POST /api/v1/mod/reports/88/warnings hoặc /bans
    S-->>H: 200 OK WarningResponse hoặc BanResponse
    H-->>A: WarningView hoặc BanView
    A-->>P: kết quả chế tài (đóng hộp thoại, cập nhật Đã áp dụng)
    M->>AP: Chọn Kết luận: Có xử lý (hoặc Bác bỏ)
    AP->>P: onSelectCommand(CONCLUDE, preset)
    P->>D: Mở CaseDecisionDialog(CONCLUDE, preset)
    M->>D: Nhập lý do kết luận và bấm Kết luận
    D->>P: handleSubmitDialog(CONCLUDE, subjectId, conclusion, reason)
    P->>A: concludeCase(88, conclusion, reason)
    A->>H: apiFetch('/mod/reports/88/conclude', POST, body)
    H->>S: POST /api/v1/mod/reports/88/conclude
    S-->>H: 200 OK CaseConcludedResponse
    H-->>A: CaseConcludedView
    A-->>P: kết quả đóng vụ (chuyển màn hình sang chỉ đọc concluded)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M08 biến thể Người dùng](diagrams/M08-user-full-client-sequence.svg)](diagrams/M08-user-full-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở hàng chờ và lọc Người dùng:** Mod hoặc Admin truy cập `/mod/reports` và chọn bộ lọc `Đối tượng = Người dùng` để xem các vụ báo cáo tài khoản đang mở.
2. **Yêu cầu tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(USER, source, page)` lấy danh sách vụ xếp theo điểm ưu tiên giảm dần.
3. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm tham số lọc xuống `SharedApi.apiFetch`.
4. **Gửi request đọc hàng chờ sang máy chủ:** `SharedApi` gắn header xác thực và gửi `GET /api/v1/mod/reports?targetType=USER&page=1` tới `Server`.
5. **Nhận phản hồi hàng chờ:** `Server` trả `200 OK PageResponse(CaseRowView)` gồm mã vụ, tên tài khoản, nhãn `Yêu cầu ban` (nếu có) và trạng thái giữ vụ.
6. **Giải mã danh sách dòng vụ:** `SharedApi` chuyển JSON thành `CaseRowView[]` trả về `AdministrationApi`.
7. **Hiển thị bảng hàng chờ Người dùng:** `AdministrationApi` trả danh sách vụ cho `ModReportsPage` render bảng.
8. **Chọn một vụ để điều tra:** Mod/Admin bấm vào dòng vụ `K88`.
9. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` điều hướng tới `/mod/reports/88`, mở `ModReportCasePage`.
10. **Gọi API nạp chi tiết vụ:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(88)`.
11. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/88', GET)`.
12. **Gửi request đọc chi tiết sang máy chủ:** `SharedApi` phát `GET /api/v1/mod/reports/88` tới `Server`.
13. **Nhận dữ liệu chi tiết vụ:** `Server` trả `200 OK CaseDetailView` gồm hồ sơ tài khoản, số lần cảnh cáo/ban, hạn thử thách 90 ngày, danh sách báo cáo và `holdState = UNHELD`.
14. **Giải mã `CaseDetailView`:** `SharedApi` parse JSON trả về `AdministrationApi`.
15. **Hiển thị màn hình điều tra:** `AdministrationApi` trả dữ liệu cho `ModReportCasePage` hiển thị hồ sơ và nút **Nhận xử lý** đang bật.
16. **Bấm Nhận xử lý vụ:** Mod/Admin bấm nút **Nhận xử lý** để giành quyền xử lý vụ `K88`.
17. **Gọi API nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(88)`.
18. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/88/claim', POST)`.
19. **Gửi request nhận vụ lên máy chủ:** `SharedApi` gửi `POST /api/v1/mod/reports/88/claim` tới `Server`.
20. **Nhận xác nhận giữ vụ:** `Server` cập nhật quyền giữ nguyên tử và trả `200 OK ClaimResponse`.
21. **Giải mã `ClaimView`:** `SharedApi` chuyển JSON thành `ClaimView` trả về `AdministrationApi`.
22. **Mở khóa khung chế tài tài khoản:** `AdministrationApi` trả kết quả về `ModReportCasePage` làm mới cache và mở `CaseActionPanel`.
23. **Chọn chế tài tài khoản:** Mod/Admin bấm **Cảnh cáo** (hoặc **Cảnh cáo người báo cáo ác ý**) hay **Ban** trên `CaseActionPanel`.
24. **Chuyển lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onSelectCommand(kind, preset)` báo về `ModReportCasePage`.
25. **Mở hộp thoại xác nhận chế tài:** `ModReportCasePage` mở `CaseDecisionDialog` hiển thị đúng tùy chọn (`BanKind` hoặc đối tượng) và ô nhập lý do.
26. **Chọn hình thức, nhập lý do và xác nhận:** Mod/Admin chọn hình thức ban (nếu ban), nhập lý do và bấm nút xác nhận.
27. **Đưa dữ liệu xác nhận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(kind, targetUserId, option, reason)` lên `ModReportCasePage`.
28. **Gọi hàm nghiệp vụ cảnh cáo hoặc ban:** `ModReportCasePage` gọi `AdministrationApi.warnInCase` hoặc `AdministrationApi.banInCase`.
29. **Đóng gói yêu cầu `POST` chế tài:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/88/warnings|bans', POST, body)`.
30. **Gửi lệnh chế tài sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/88/warnings` hoặc `/bans` tới `Server`.
31. **Nhận kết quả chế tài đã commit:** `Server` hoàn tất lưu `Warning`/`Ban`, cập nhật tài khoản, ghi nhật ký, gửi thông báo/SSE/email và trả `200 OK WarningResponse` hoặc `BanResponse`.
32. **Giải mã kết quả chế tài:** `SharedApi` chuyển JSON thành `WarningView` hoặc `BanView` trả về `AdministrationApi`.
33. **Cập nhật giao diện sau chế tài:** `AdministrationApi` trả kết quả về `ModReportCasePage` đóng hộp thoại, làm mới vụ (vụ vẫn `OPEN`) và hiển thị mục `Đã áp dụng`.
34. **Chọn lệnh kết luận vụ:** Mod/Admin bấm **Kết luận: Có xử lý** (hoặc **Bác bỏ**) trên `CaseActionPanel`.
35. **Chuyển lệnh kết luận về trang:** `CaseActionPanel` gọi `onSelectCommand(CONCLUDE, preset)` lên `ModReportCasePage`.
36. **Mở hộp thoại kết luận vụ:** `ModReportCasePage` mở `CaseDecisionDialog` với hướng kết luận chọn sẵn và tóm tắt chế tài đã áp dụng.
37. **Nhập lý do kết luận và xác nhận:** Mod/Admin nhập lý do kết luận vụ và bấm **Kết luận**.
38. **Chuyển dữ liệu kết luận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(CONCLUDE, subjectId, conclusion, reason)` lên `ModReportCasePage`.
39. **Gọi API kết luận vụ:** `ModReportCasePage` gọi `AdministrationApi.concludeCase(88, conclusion, reason)`.
40. **Đóng gói yêu cầu `POST` kết luận:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/88/conclude', POST, body)`.
41. **Gửi lệnh kết luận sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/88/conclude` tới `Server`.
42. **Nhận kết quả đóng vụ:** `Server` đóng `ReportCase` sang `RESOLVED`, ghi nhật ký, gửi thông báo kết luận và trả `200 OK CaseConcludedResponse`.
43. **Giải mã `CaseConcludedView`:** `SharedApi` chuyển JSON thành `CaseConcludedView` trả về `AdministrationApi`.
44. **Chuyển màn hình sang trạng thái đã kết luận:** `AdministrationApi` trả kết quả về `ModReportCasePage` đóng hộp thoại và hiển thị khối kết luận chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Tải hàng chờ vụ Người dùng (`GET /api/v1/mod/reports?targetType=USER`)

Trình bày luồng chuẩn đọc trang hàng chờ các vụ Người dùng đang `OPEN`, xếp theo điểm ưu tiên (chỉ đọc, không ghi DB).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant RCR as ReportCaseRepository

    HTTP->>C: GET /api/v1/mod/reports?targetType=USER&page=1
    C->>Q: queue(currentUser, ReportQueueFilter(USER, source), Pageable(page, size))
    Note over Q: @Transactional(readOnly = true)
    Q->>RCR: findOpenQueuePage(viewerId, isAdmin, filter, pageable)
    RCR-->>Q: Page~CaseQueueRow~ (status OPEN, priorityScore DESC, openedAt ASC)
    Q-->>C: PageResponse~CaseRowView~ (holdState, isBanRequest)
    C-->>HTTP: 200 OK PageResponse~CaseRowView~
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tải hàng chờ vụ Người dùng](diagrams/M08-user-full-server-queue-sequence.svg)](diagrams/M08-user-full-server-queue-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc hàng chờ:** `Client` gửi `GET /api/v1/mod/reports?targetType=USER&page=1` tới `ModReportController`.
2. **Gọi tầng dịch vụ hàng chờ:** `ModReportController` dựng `ReportQueueFilter(USER, source)` và `Pageable(page, size)` rồi gọi `ReportQueueServiceImpl.queue(currentUser, filter, pageable)` trong giao dịch chỉ đọc.
3. **Truy vấn trang vụ đang mở:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findOpenQueuePage(viewerId, isAdmin, filter, pageable)`: lọc `status = OPEN` và `targetType = USER`, loại vụ nhắm chính người xem và (khi người xem là Mod) vụ nhắm tài khoản Mod khác (`BR-M08-46`), tính `priorityScore = max(reasonWeight) + count(reports) × 2`.
4. **Nhận trang dữ liệu:** `ReportCaseRepository` trả `Page<CaseQueueRow>` xếp `priorityScore DESC, openedAt ASC, id ASC`.
5. **Đóng gói `CaseRowView`:** `ReportQueueServiceImpl` tính trạng thái giữ vụ theo quy tắc 30 phút (`holdState`), gắn nhãn `isBanRequest` và trả `PageResponse<CaseRowView>` về controller.
6. **Phản hồi `200 OK`:** `ModReportController` trả trang hàng chờ cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Mở chi tiết và nhận xử lý vụ Người dùng (`GET /mod/reports/{caseId}` & `POST /mod/reports/{caseId}/claim`)

Trình bày luồng chuẩn nạp chi tiết vụ Người dùng (kèm tóm tắt cảnh cáo/ban và báo cáo/bằng chứng) và nhận xử lý nguyên tử (không ghi `ModerationLog`).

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
    participant RC as ReportCase

    HTTP->>C: GET /api/v1/mod/reports/{caseId}
    C->>Q: getDetail(currentUser, caseId)
    Q->>RCR: findById(caseId)
    RCR-->>Q: ReportCase (entity managed)
    opt Vụ OPEN và chính người giữ đang mở trong hạn 30 phút
        Q->>RC: touchHold(now)
    end
    Q->>RR: findByReportCaseIdWithEvidences(caseId)
    RR-->>Q: List(Report) kèm ReportEvidence
    Q->>UQ: getRestriction(subjectUserId)
    UQ-->>Q: UserRestrictionView (warningCount, level, probationEndsAt)
    Q->>BR: countEffectiveBans(subjectUserId)
    BR-->>Q: effectiveBanCount
    Q-->>C: CaseDetailView
    C-->>HTTP: 200 OK CaseDetailView

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/claim
    C->>Q: claim(currentUser, caseId)
    Q->>RCR: claimIfAvailable(caseId, actorId, now, cutoff)
    Note over RCR: UPDATE nguyên tử gán holder_id và last_holder_action_at
    RCR-->>Q: updatedRows = 1
    Q-->>C: ClaimResponse(caseId, actorId, now)
    C-->>HTTP: 200 OK ClaimResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — mở chi tiết và nhận xử lý vụ Người dùng](diagrams/M08-user-full-server-claim-sequence.svg)](diagrams/M08-user-full-server-claim-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc chi tiết vụ Người dùng:** `Client` gửi `GET /api/v1/mod/reports/{caseId}` tới `ModReportController`.
2. **Gọi tầng dịch vụ đọc chi tiết:** `ModReportController` gọi `ReportQueueServiceImpl.getDetail(currentUser, caseId)`.
3. **Truy vấn bản ghi `ReportCase`:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)`.
4. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đã hydrate thông tin giữ vụ và `reportedUserId`.
5. **Gia hạn mốc giữ vụ có điều kiện:** Khi vụ còn `OPEN` và chính người giữ mở xem trong hạn 30 phút, `ReportQueueServiceImpl` gọi `ReportCase.touchHold(now)` (`BR-M08-09`).
6. **Nạp danh sách báo cáo và ảnh bằng chứng:** `ReportQueueServiceImpl` gọi `ReportRepository.findByReportCaseIdWithEvidences(caseId)`.
7. **Nhận danh sách báo cáo:** `ReportRepository` trả `List<Report>` kèm các ảnh bằng chứng liên kết.
8. **Đọc hạn chế tài khoản của đối tượng:** `ReportQueueServiceImpl` gọi `UserQueryService.getRestriction(subjectUserId)` để lấy số lần cảnh cáo, mức cảnh cáo và hạn thử thách 90 ngày.
9. **Nhận thông tin hạn chế:** `UserQueryService` trả `UserRestrictionView`.
10. **Đếm số lần ban hiệu lực:** `ReportQueueServiceImpl` gọi `BanRepository.countEffectiveBans(subjectUserId)` để hiển thị lịch sử ban và bậc ban kế tiếp.
11. **Nhận số lần ban:** `BanRepository` trả `effectiveBanCount`.
12. **Tổng hợp và trả `CaseDetailView`:** `ReportQueueServiceImpl` ghép hồ sơ tài khoản, báo cáo, lịch sử cảnh cáo/ban và trạng thái giữ vụ thành `CaseDetailView` trả về `ModReportController`.
13. **Phản hồi chi tiết vụ `200 OK`:** `ModReportController` trả `200 OK CaseDetailView` cho `Client`.
14. **Tiếp nhận lệnh nhận xử lý vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim` tới `ModReportController`.
15. **Gọi tầng dịch vụ nhận xử lý:** `ModReportController` gọi `ReportQueueServiceImpl.claim(currentUser, caseId)` trong `@Transactional`.
16. **Cập nhật quyền giữ nguyên tử có điều kiện:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.claimIfAvailable(caseId, actorId, now, cutoff)` gán `holder_id` và `last_holder_action_at`.
17. **Xác nhận cập nhật thành công:** `ReportCaseRepository` trả `updatedRows = 1` (không ghi `ModerationLog`).
18. **Trả `ClaimResponse` về controller:** `ReportQueueServiceImpl` đóng gói `ClaimResponse(caseId, actorId, now)` trả cho `ModReportController`.
19. **Phản hồi nhận vụ thành công `200 OK`:** `ModReportController` trả `200 OK ClaimResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Biện pháp Cảnh cáo và Ban người dùng (`POST /warnings` & `POST /bans`)

Trình bày luồng chuẩn phía server cho hai lệnh chế tài tài khoản: **Cảnh cáo** (khi đối tượng đang ở mức `< HEAVY`, tăng bậc 1–6 kèm thử thách 90 ngày, lưu thông báo `WARNING_ISSUED` có `appealLink`, commit rồi đẩy SSE) và **Ban** (tính thời hạn 30/90/vĩnh viễn, đặt `BANNED`, thu hồi vai trò Mod nếu Admin ban Mod, thu hồi phiên, chuyển Owner nhóm M11, lưu thông báo `BANNED` có `appealLink`, commit rồi đẩy SSE `session.revoked` + thông báo và gửi email). Nhánh đặc biệt cảnh cáo người đang mức `HEAVY` (**committed non-2xx** `409 BAN_REQUIRED`) được đặc tả chi tiết tại [`detail.md`](detail.md#521-cảnh-cáo-người-dùng--người-báo-cáo-ác-ý-post-apiv1modreportscaseidwarnings).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant AS as AccountService
    participant SS as SanctionServiceImpl
    participant SE as SessionService
    participant OS as OwnerSuccessionService
    participant AU as AuditServiceImpl
    participant NS as NotificationService
    participant EM as EmailService
    participant SSE as SseService

    alt Biện pháp Cảnh cáo (POST /warnings, mức hiện tại < HEAVY)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}
        C->>W: warnUser(actor, caseId, targetUserId, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, now)
        CS-->>W: HeldCaseContext(caseId, targetUserId)
        W->>AS: getWarningStatusForUpdate(targetUserId)
        AS-->>W: UserWarningStatus (đã khóa)
        W->>SS: evaluateEscalation(warningStatus, now)
        SS-->>W: WarningEvaluation(nextCount, levelAfter)
        W->>SS: createWarning(targetUserId, targetRole, actorId, caseId, levelAfter, reason, now)
        SS-->>W: Warning
        W->>AS: applyWarningStatus(targetUserId, nextCount, levelAfter, now + 90d)
        W->>AU: moderation(WARN) hoặc both(ModerationEntry, AdminEntry)
        W->>NS: notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)
        Note over W: Commit giao dịch nguyên tử (Warning, UserWarningStatus, logs, notification)
        W->>SSE: send(targetUserId, notification.created, payload)
        W-->>C: WarningResponse
        C-->>HTTP: 200 OK WarningResponse
    else Biện pháp Ban (POST /bans)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind, reason}
        C->>W: banUser(actor, caseId, targetUserId, kind, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, now)
        CS-->>W: HeldCaseContext(caseId, targetUserId)
        W->>AS: getWarningStatusForUpdate(targetUserId)
        AS-->>W: UserWarningStatus (đã khóa)
        W->>SS: createBan(targetUserId, targetRole, actorId, caseId, kind, reason, now)
        SS-->>W: Ban(banId, kind, duration, endsAt)
        W->>AS: changeStatus(targetUserId, BANNED, endsAt)
        opt targetRole == MODERATOR (Admin ban Mod)
            W->>AS: revokeModeratorRole(targetUserId)
            W->>AU: admin(REVOKE_MOD_ON_BAN)
        end
        W->>SE: revokeAll(targetUserId)
        W->>OS: handleOwnerUnavailable(targetUserId)
        W->>AU: moderation(BAN) hoặc both(ModerationEntry, AdminEntry)
        W->>NS: notify(targetUserId, BANNED, banRefs + appealLink)
        Note over W: Commit giao dịch nguyên tử (Ban, User, Sessions, Groups, logs, notification)
        W->>SSE: send(targetUserId, session.revoked, payload)
        W->>SSE: send(targetUserId, notification.created, payload)
        W->>EM: sendBanNotification(targetEmail, banPayload + appealLink)
        W-->>C: BanResponse
        C-->>HTTP: 200 OK BanResponse
    end
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — biện pháp cảnh cáo và ban người dùng](diagrams/M08-user-full-server-measure-sequence.svg)](diagrams/M08-user-full-server-measure-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhánh Cảnh cáo — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/warnings` kèm `{ targetUserId, reason }` tới `ModerationWorkflowController`.
2. **Gọi workflow cảnh cáo:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.warnUser(actor, caseId, targetUserId, reason)` thực thi qua `TransactionTemplate`.
3. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, now)` khóa bi quan `ReportCase`, kiểm phân cấp vai trò và gia hạn `touchHold(now)`.
4. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, targetUserId)`.
5. **Khóa bi quan trạng thái cảnh cáo của đối tượng:** `ModerationWorkflowServiceImpl` gọi `AccountService.getWarningStatusForUpdate(targetUserId)` để tuần tự hóa các lệnh cảnh cáo đồng thời.
6. **Nhận `UserWarningStatus` đã khóa:** `AccountService` trả thực thể `UserWarningStatus` hiện hành.
7. **Tính toán bậc cảnh cáo leo thang:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.evaluateEscalation(warningStatus, now)` (tự đặt lại đếm về `0` nếu đã qua hạn thử thách 90 ngày).
8. **Nhận kết quả bậc mới:** `SanctionServiceImpl` trả `WarningEvaluation(nextCount, levelAfter)` với bậc `LIGHT`, `MEDIUM` hoặc `HEAVY`.
9. **Lưu bản ghi `Warning`:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.createWarning(...)` lưu bản ghi cảnh cáo kèm snapshot `targetRole` và `levelAfter`.
10. **Nhận thực thể `Warning` đã lưu:** `SanctionServiceImpl` trả `Warning` về workflow.
11. **Cập nhật bộ đếm và hạn thử thách 90 ngày:** `ModerationWorkflowServiceImpl` gọi `AccountService.applyWarningStatus(targetUserId, nextCount, levelAfter, now + 90d)`.
12. **Ghi nhật ký cảnh cáo:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl.moderation(WARN)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
13. **Lưu thông báo cảnh cáo có đường dẫn khiếu nại:** `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)` rồi commit nguyên tử toàn bộ giao dịch.
14. **Đẩy SSE thông báo sau commit:** Ngoài giao dịch DB, `ModerationWorkflowServiceImpl` gọi `SseService.send(targetUserId, notification.created, payload)` cập nhật chuông thông báo tức thời.
15. **Trả `WarningResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả cảnh cáo về `ModerationWorkflowController`.
16. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK WarningResponse` cho `Client`.
17. **Nhánh Ban — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/bans` kèm `{ targetUserId, kind, reason }` tới `ModerationWorkflowController`.
18. **Gọi workflow ban tài khoản:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.banUser(actor, caseId, targetUserId, kind, reason)` thực thi qua `TransactionTemplate`.
19. **Khóa vụ và xác minh quyền giữ + phân cấp:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, now)`.
20. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, targetUserId)`.
21. **Khóa bi quan trạng thái tài khoản:** `ModerationWorkflowServiceImpl` gọi `AccountService.getWarningStatusForUpdate(targetUserId)` ngăn ban trùng đồng thời.
22. **Nhận `UserWarningStatus` đã khóa:** `AccountService` trả thực thể `UserWarningStatus`.
23. **Tạo bản ghi `Ban` kèm thời hạn leo thang:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.createBan(...)` đếm số ban hiệu lực tính thời hạn `30d` / `90d` / `PERMANENT` và lưu `Ban` cùng snapshot `targetRole`.
24. **Nhận thực thể `Ban` đã lưu:** `SanctionServiceImpl` trả `Ban(banId, kind, duration, endsAt)`.
25. **Đổi trạng thái tài khoản sang `BANNED`:** `ModerationWorkflowServiceImpl` gọi `AccountService.changeStatus(targetUserId, BANNED, endsAt)` cập nhật `users.status` và `ban_ends_at`.
26. **Thu hồi vai trò Mod khi Admin ban Mod:** Trong nhánh tùy chọn `targetRole == MODERATOR`, gọi `AccountService.revokeModeratorRole(targetUserId)` đưa `role` về `USER`.
27. **Ghi nhật ký quản trị thu hồi vai trò Mod:** Gọi `AuditServiceImpl.admin(REVOKE_MOD_ON_BAN)` ghi riêng `AdminLog`.
28. **Thu hồi toàn bộ phiên đăng nhập:** `ModerationWorkflowServiceImpl` gọi `SessionService.revokeAll(targetUserId)` vô hiệu hóa mọi phiên `sid` hiện hành.
29. **Chuyển Owner nhóm theo M11:** `ModerationWorkflowServiceImpl` gọi `OwnerSuccessionService.handleOwnerUnavailable(targetUserId)` chuyển quyền sở hữu nhóm (hoặc xóa mềm nhóm 1 thành viên).
30. **Ghi nhật ký lệnh `BAN`:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl.moderation(BAN)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
31. **Lưu thông báo bị ban có đường dẫn khiếu nại:** `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(targetUserId, BANNED, banRefs + appealLink)` rồi commit nguyên tử toàn bộ giao dịch.
32. **Đẩy SSE `session.revoked` sau commit:** Ngoài giao dịch DB, `ModerationWorkflowServiceImpl` gọi `SseService.send(targetUserId, session.revoked, payload)` đá người bị ban khỏi mọi tab đang mở.
33. **Đẩy SSE thông báo mới sau commit:** Tiếp tục gọi `SseService.send(targetUserId, notification.created, payload)`.
34. **Gửi email thông báo bị ban sau commit:** Gọi `EmailService.sendBanNotification(targetEmail, banPayload + appealLink)` ngoài giao dịch DB.
35. **Trả `BanResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả ban về `ModerationWorkflowController`.
36. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK BanResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 4. Kết luận vụ Người dùng (`POST /api/v1/mod/reports/{caseId}/conclude`)

Trình bày luồng chuẩn đóng vụ Người dùng, ghi nhật ký `CONCLUDE_CASE`, gửi `REPORT_RESULT` chung cho người báo cáo người dùng và gửi thông báo kết luận cho đối tượng khi `ACTION_TAKEN`, rồi đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant RCR as ReportCaseRepository
    participant RC as ReportCase
    participant RR as ReportRepository
    participant AU as AuditServiceImpl
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/conclude {conclusion, reason}
    C->>W: concludeCase(actor, caseId, conclusion, reason)
    Note over W: Mở TransactionTemplate (commit DB trước khi đẩy SSE)
    W->>CS: conclude(actor, caseId, conclusion, reason)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: ReportCase (entity managed)
    CS->>RC: conclude(conclusion, reason, actorId, now)
    Note over RC: Đặt status = RESOLVED, lưu kết luận và xóa holderId
    CS->>AU: moderation(CONCLUDE_CASE) hoặc both(ModerationEntry, AdminEntry)
    CS->>RR: findHumanReporterIdsByCaseId(caseId)
    RR-->>CS: List(Long) humanReporterIds
    CS-->>W: CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId)
    loop Từng người báo cáo là người dùng
        W->>NS: notify(reporterId, REPORT_RESULT, genericRefs)
    end
    opt conclusion == ACTION_TAKEN
        W->>NS: notify(subjectUserId, REPORT_RESULT, detailRefs + appealLink)
    end
    Note over W: Commit giao dịch (ReportCase, logs và notifications)
    loop Từng người nhận vừa tạo thông báo
        W->>SSE: send(recipientId, notification.created, payload)
    end
    W-->>C: CaseConcludedResponse
    C-->>HTTP: 200 OK CaseConcludedResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — kết luận vụ Người dùng](diagrams/M08-user-full-server-conclude-sequence.svg)](diagrams/M08-user-full-server-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận vụ Người dùng:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/conclude` kèm `{ conclusion, reason }` tới `ModerationWorkflowController`.
2. **Gọi tầng điều phối kết luận vụ:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.concludeCase(actor, caseId, conclusion, reason)`; workflow mở giao dịch viết bằng `TransactionTemplate`.
3. **Ủy thác nghiệp vụ đóng vụ:** Trong giao dịch, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.conclude(actor, caseId, conclusion, reason)`.
4. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)`.
5. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đang chịu khóa `PESSIMISTIC_WRITE`.
6. **Chuyển trạng thái vụ sang `RESOLVED`:** `CaseResolutionServiceImpl` gọi `ReportCase.conclude(conclusion, reason, actorId, now)` lưu kết luận, lý do, người/thời điểm kết luận và giải phóng `holderId`.
7. **Ghi nhật ký kết luận vụ:** `CaseResolutionServiceImpl` gọi `AuditServiceImpl.moderation(CONCLUDE_CASE)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
8. **Truy vấn danh sách người báo cáo người dùng:** `CaseResolutionServiceImpl` gọi `ReportRepository.findHumanReporterIdsByCaseId(caseId)` để loại trừ báo cáo AI.
9. **Nhận danh sách `humanReporterIds`:** `ReportRepository` trả danh sách mã người báo cáo hợp lệ.
10. **Trả gói kết quả đóng vụ về workflow:** `CaseResolutionServiceImpl` trả `CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId)` cho `ModerationWorkflowServiceImpl`.
11. **Tạo thông báo chung cho từng người báo cáo:** Với mỗi người báo cáo là người dùng, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(reporterId, REPORT_RESULT, genericRefs)` chỉ nêu kết quả chung (`BR-M08-12`).
12. **Tạo thông báo kết quả cho đối tượng khi `ACTION_TAKEN`:** Khi kết luận là `ACTION_TAKEN`, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(subjectUserId, REPORT_RESULT, detailRefs + appealLink)` kèm đường dẫn khiếu nại cho chế tài tài khoản (`BR-M08-13`) và ẩn thông tin người báo cáo (`BR-M08-14`). Sau đó giao dịch commit nguyên tử toàn bộ dữ liệu.
13. **Đẩy SSE thời gian thực sau commit:** Ngoài giao dịch DB, với từng người nhận vừa tạo thông báo, `ModerationWorkflowServiceImpl` gọi `SseService.send(recipientId, notification.created, payload)`.
14. **Trả `CaseConcludedResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả đóng vụ về `ModerationWorkflowController`.
15. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK CaseConcludedResponse` cho `Client` chuyển giao diện sang trạng thái chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->
