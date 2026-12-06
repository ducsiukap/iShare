<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự biến thể M08_comment-report — Xử lý báo cáo vi phạm đối với Bình luận; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.8. M08 — Xử lý báo cáo vi phạm (Biến thể Bình luận)

- **Tác nhân:** `ACT-008` (Mod — quyền điều phối kiểm duyệt) và `ACT-007` (Admin kế thừa quyền Mod, ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị từ chối ở cả guard giao diện và cổng bảo mật API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`), lọc theo đối tượng **Bình luận** (`targetType = COMMENT`) và nguồn (`Người dùng` / `AI gắn cờ`), mở trang **Chi tiết vụ báo cáo** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý** (`claim`), áp dụng biện pháp đặc thù qua hộp thoại xác nhận (`SCR-M08-04`) gồm **Ẩn bình luận** (`POST /content-hide`) hoặc **Xét bình luận bị AI ẩn tạm vùng 0,5–<0,9** (`POST /flag-review` — khôi phục hiển thị `RESTORE` hoặc xác nhận vi phạm giữ ẩn `CONFIRM_VIOLATION`), cùng chế tài tác giả/người báo cáo nếu cần, rồi gửi lệnh **Kết luận vụ** (`POST /conclude`).
- **Kết quả nghiệp vụ:** Mỗi biện pháp commit nguyên tử độc lập khi vụ còn `OPEN` và đang do staff giữ; mức khấu trừ là `1` điểm/upvote một lần duy nhất (`pointsDeducted = true`); khôi phục bình luận bị AI ẩn tạm đưa `Comment.modState` về `NORMAL` không trừ điểm (`BR-M08-30`), còn xác nhận vi phạm giữ `HIDDEN`, trừ `1` điểm/upvote và đặt `report_cases.is_ban_request = true` nếu tác giả đang `HEAVY` (không tạo cảnh cáo thứ 7 theo `SC-M08-006 E5.4`); khi kết luận `ACTION_TAKEN`, thông báo `COMMENT_HIDDEN` gửi cho tác giả **không có đường dẫn khiếu nại (`appealLink = null`)** theo `BR-M08-13`.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), đặc tả use case [US-M08 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M08.md), kịch bản [SC-M08 (Đang soạn)](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Phần dùng chung M08 (`M08_common/detail.md`)](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể Bình luận theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#2-biểu-đồ-lớp-thiết-kế) và [`M08_common/detail.md`](../M08_common/detail.md#6-sơ-đồ-phân-tích-và-thiết-kế-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể Bình luận được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`, `SCR-M08-02`): lọc hàng chờ theo `Đối tượng = Bình luận` và `Nguồn` (`Người dùng` / `AI gắn cờ`), hiển thị nhãn `Yêu cầu ban` và điều hướng vào chi tiết vụ.
  - `ModReportCasePage` (`/mod/reports/:id`, `SCR-M08-03`): nạp chi tiết bình luận kèm ngữ cảnh bài viết cha, trạng thái `NORMAL` / `AI đã ẩn chờ xét` / `Đã ẩn`, điều phối nhận xử lý (`handleClaim`) và các lệnh kiểm duyệt.
  - `CaseActionPanel`: hiển thị nhóm nút `Ẩn bình luận` (vụ thường) hoặc `Khôi phục bình luận` + `Giữ ẩn (xác nhận vi phạm)` (vụ AI ẩn tạm), cùng nút chế tài và kết luận vụ.
  - `CaseDecisionDialog` (`SCR-M08-04`): hộp thoại xác nhận cho ẩn bình luận, xét bình luận AI ẩn tạm và kết luận vụ.
- **Tầng gọi API (`API`):**
  - `AdministrationApi`: cung cấp `getReportCases`, `getReportCase`, `claimCase`, `hideContent`, `reviewFlagged` và `concludeCase`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gắn xác thực và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `CaseRowView`, `CaseDetailView`, `ClaimView`, `ContentHideView`, `FlagReviewView` và `CaseConcludedView`.

```mermaid
classDiagram
    direction TB

    namespace View {
        class ModReportsPage {
            +targetTypeFilter: ReportTargetType
            +sourceFilter: QueueSourceFilter
            +rows: CaseRowView[]
            +page: number
            +handleFilterChange(targetType: ReportTargetType, source: QueueSourceFilter) void
            +handleOpenCase(caseId: number) void
        }

        class ModReportCasePage {
            +caseId: number
            +caseDetail: CaseDetailView
            -dialogKind: CaseCommandKind | null
            +handleClaim() void
            +handleOpenDialog(kind: CaseCommandKind, preset: string) void
            +handleSubmitDialog(kind: CaseCommandKind, decision: string, reason: string) void
        }

        class CaseActionPanel {
            +commentModState: CommentModState
            +isAiPendingReview: boolean
            +isBanRequest: boolean
            +appliedMeasures: string[]
            +onSelectCommand(kind: CaseCommandKind, preset: string) void
        }

        class CaseDecisionDialog {
            +kind: CaseCommandKind
            +preset: string
            +pending: boolean
            -reason: string
            +handleSubmit() void
            +handleCancel() void
        }
    }

    namespace API {
        class AdministrationApi {
            +getReportCases(targetType: ReportTargetType, source: QueueSourceFilter, page: number) Promise~CaseRowView[]~
            +getReportCase(caseId: number) Promise~CaseDetailView~
            +claimCase(caseId: number) Promise~ClaimView~
            +hideContent(caseId: number, reason: string) Promise~ContentHideView~
            +reviewFlagged(caseId: number, decision: FlagReviewDecision, reason: string) Promise~FlagReviewView~
            +concludeCase(caseId: number, conclusion: ReportConclusion, reason: string) Promise~CaseConcludedView~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class CaseRowView {
            +id: number
            +targetType: ReportTargetType
            +priorityScore: number
            +isBanRequest: boolean
            +holdState: CaseHoldState
        }

        class CaseDetailView {
            +id: number
            +commentId: number
            +parentPostId: number
            +commentModState: CommentModState
            +holdState: CaseHoldState
            +appliedMeasures: string[]
        }

        class ClaimView {
            +caseId: number
            +holderId: number
            +lastHolderActionAt: string
        }

        class ContentHideView {
            +caseId: number
            +targetId: number
            +modState: CommentModState
            +deductedPoints: number
        }

        class FlagReviewView {
            +caseId: number
            +targetId: number
            +decision: FlagReviewDecision
            +modState: CommentModState
            +deductedPoints: number
            +isBanRequest: boolean
        }

        class CaseConcludedView {
            +caseId: number
            +status: ReportCaseStatus
            +conclusion: ReportConclusion
            +concludedAt: string
        }
    }

    ModReportsPage ..> ModReportCasePage : điều hướng tới chi tiết vụ
    ModReportsPage ..> AdministrationApi : đọc hàng chờ vụ Bình luận
    ModReportsPage o-- CaseRowView : hiển thị bảng hàng chờ
    ModReportCasePage *-- CaseActionPanel : hiển thị khung biện pháp bình luận
    ModReportCasePage *-- CaseDecisionDialog : mở khi xác nhận lệnh
    ModReportCasePage ..> AdministrationApi : đọc chi tiết, nhận vụ và gửi lệnh
    ModReportCasePage o-- CaseDetailView : hiển thị ngữ cảnh vụ
    AdministrationApi ..> SharedApi : gửi HTTP qua apiFetch
    AdministrationApi ..> CaseRowView : trả danh sách hàng chờ
    AdministrationApi ..> CaseDetailView : trả chi tiết vụ
    AdministrationApi ..> ClaimView : trả kết quả nhận vụ
    AdministrationApi ..> ContentHideView : trả kết quả ẩn bình luận
    AdministrationApi ..> FlagReviewView : trả kết quả xét bình luận AI ẩn
    AdministrationApi ..> CaseConcludedView : trả kết quả kết luận vụ
```

[![Biểu đồ lớp phía client — M08 biến thể Bình luận](diagrams/M08-comment-report-client-classes.svg)](diagrams/M08-comment-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController` (`/api/v1/mod/reports`): tiếp nhận đọc hàng chờ (`listQueue`), đọc chi tiết vụ (`getDetail`) và nhận xử lý (`claim`).
  - `ModerationWorkflowController` (`/api/v1/mod/reports/{caseId}/...`): tiếp nhận lệnh **Ẩn bình luận** (`hideContent`), **Xét bình luận AI ẩn tạm** (`reviewFlag`) và **Kết luận vụ** (`conclude`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueService` / `ReportQueueServiceImpl`: nạp hàng chờ `OPEN`, tổng hợp chi tiết vụ bình luận (kèm bài cha) và nhận xử lý nguyên tử.
  - `ModerationWorkflowService` / `ModerationWorkflowServiceImpl`: điều phối xuyên module qua `TransactionTemplate` và đẩy SSE sau commit.
  - `CaseResolutionService` / `CaseResolutionServiceImpl`: khóa bi quan `ReportCase`, xác minh quyền giữ 30 phút, xác minh báo cáo AI chờ xét (`requirePendingAiReview`), đánh dấu `isBanRequest` khi tác giả `HEAVY` và đóng vụ `conclude`.
  - `PostModerationService`: sở hữu `hideComment`, `restoreAiHiddenComment` và `confirmAiHiddenCommentViolation` (tính `1` điểm/upvote).
  - `AccountService` và `UserQueryService`: trừ điểm tác giả (`addPoints`) và cung cấp mức cảnh cáo hiện hành (`getRestriction`).
  - `AuditService` / `AuditServiceImpl`: ghi `ModerationLog` (Mod) hoặc đồng thời `ModerationLog` + `AdminLog` (Admin) trong cùng giao dịch.
  - `NotificationService` và `SseService`: lưu thông báo kết luận vụ (`REPORT_RESULT` cho người báo cáo và `COMMENT_HIDDEN` với `appealLink = null` cho tác giả) rồi đẩy SSE sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `ReportCaseRepository`, `ReportRepository`, `CommentRepository`, `ModerationLogRepository` và `AdminLogRepository`.
- **Tầng thực thể (`Entities`):**
  - `ReportCase`, `Report`, `Comment`, `ModerationLog` và `AdminLog`.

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
            +hideContent(caseId: long, request: HideContentRequest) ContentHideResponse
            +reviewFlag(caseId: long, request: ReviewFlagRequest) FlagReviewResponse
            +conclude(caseId: long, request: ConcludeCaseRequest) CaseConcludedResponse
        }
    }

    namespace Service {
        class ReportQueueService {
            <<interface>>
            +getDetail(viewer: CurrentUser, caseId: long) CaseDetailView
            +claim(actor: CurrentUser, caseId: long) ClaimResponse
        }

        class ReportQueueServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            +getDetail(viewer: CurrentUser, caseId: long) CaseDetailView
            +claim(actor: CurrentUser, caseId: long) ClaimResponse
        }

        class ModerationWorkflowService {
            <<interface>>
            +hideContent(actor: CurrentUser, caseId: long, reason: String) ContentHideResponse
            +reviewFlag(actor: CurrentUser, caseId: long, decision: FlagReviewDecision, reason: String) FlagReviewResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class ModerationWorkflowServiceImpl {
            -caseResolutionService: CaseResolutionService
            -postModerationService: PostModerationService
            -accountService: AccountService
            -userQueryService: UserQueryService
            -auditService: AuditService
            -notificationService: NotificationService
            -sseService: SseService
            +hideContent(actor: CurrentUser, caseId: long, reason: String) ContentHideResponse
            +reviewFlag(actor: CurrentUser, caseId: long, decision: FlagReviewDecision, reason: String) FlagReviewResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class CaseResolutionService {
            <<interface>>
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, expectedType: ReportTargetType, now: Instant) HeldCaseContext
            +requirePendingAiReview(caseId: long) void
            +markBanRequest(caseId: long) void
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class CaseResolutionServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -auditService: AuditService
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, expectedType: ReportTargetType, now: Instant) HeldCaseContext
            +requirePendingAiReview(caseId: long) void
            +markBanRequest(caseId: long) void
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class PostModerationService {
            -commentRepository: CommentRepository
            +hideComment(commentId: long, actorId: long) CommentHideOutcome
            +restoreAiHiddenComment(commentId: long, actorId: long) CommentFlagOutcome
            +confirmAiHiddenCommentViolation(commentId: long, actorId: long) CommentHideOutcome
        }

        class AccountService {
            +addPoints(userId: long, delta: int) void
        }

        class UserQueryService {
            +getRestriction(userId: long) UserRestrictionView
        }

        class AuditService {
            <<interface>>
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        }

        class AuditServiceImpl {
            -moderationLogRepository: ModerationLogRepository
            -adminLogRepository: AdminLogRepository
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        }

        class NotificationService {
            +notify(recipientId: long, eventType: NotificationEventType, payload: NotificationPayload) void
        }

        class SseService {
            +send(recipientId: long, eventName: String, data: Object) void
        }
    }

    namespace Repository {
        class ReportCaseRepository {
            <<interface>>
            +findById(caseId: Long) Optional~ReportCase~
            +findByIdForUpdate(caseId: Long) Optional~ReportCase~
            +claimIfAvailable(caseId: Long, actorId: Long, now: Instant, cutoff: Instant) int
        }

        class ReportRepository {
            <<interface>>
            +findByReportCaseIdWithEvidences(caseId: Long) List~Report~
            +existsAiMidConfidenceReport(caseId: Long) boolean
            +findHumanReporterIdsByCaseId(caseId: Long) List~Long~
        }

        class CommentRepository {
            <<interface>>
            +findByIdForUpdate(commentId: Long) Optional~Comment~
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
            -commentId: Long
            -status: ReportCaseStatus
            -holderId: Long
            -lastHolderActionAt: Instant
            -isBanRequest: boolean
            +touchHold(now: Instant) void
            +markBanRequest() void
            +conclude(conclusion: ReportConclusion, reason: String, actorId: Long, now: Instant) void
        }

        class Report {
            -id: Long
            -reportCaseId: Long
            -reporterId: Long
            -reason: String
            -isAiCreated: boolean
        }

        class Comment {
            -id: Long
            -postId: Long
            -authorId: Long
            -modState: CommentModState
            -upvoteCount: int
            -pointsDeducted: boolean
            +hide() int
            +restoreFromAiHide() void
            +confirmViolationDeductPoints() int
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
    ModerationWorkflowController --> ModerationWorkflowService : gọi biện pháp và kết luận
    ReportQueueService <|.. ReportQueueServiceImpl
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    AuditService <|.. AuditServiceImpl
    ReportQueueServiceImpl --> ReportCaseRepository : truy vấn và claim vụ
    ReportQueueServiceImpl --> ReportRepository : đọc danh sách báo cáo
    ModerationWorkflowServiceImpl --> CaseResolutionService : khóa vụ và đóng vụ
    ModerationWorkflowServiceImpl --> PostModerationService : ẩn hoặc xét bình luận
    ModerationWorkflowServiceImpl --> AccountService : trừ điểm tác giả
    ModerationWorkflowServiceImpl --> UserQueryService : đọc mức cảnh cáo tác giả
    ModerationWorkflowServiceImpl --> AuditService : ghi nhật ký
    ModerationWorkflowServiceImpl --> NotificationService : lưu thông báo kết luận
    ModerationWorkflowServiceImpl --> SseService : đẩy SSE sau commit
    CaseResolutionServiceImpl --> ReportCaseRepository : khóa bi quan ReportCase
    CaseResolutionServiceImpl --> ReportRepository : kiểm AI và tìm người báo cáo
    CaseResolutionServiceImpl --> AuditService : ghi nhật ký kết luận
    PostModerationService --> CommentRepository : khóa bi quan Comment
    AuditServiceImpl --> ModerationLogRepository : lưu log kiểm duyệt
    AuditServiceImpl --> AdminLogRepository : lưu log quản trị
    ReportCaseRepository ..> ReportCase : quản lý
    ReportRepository ..> Report : truy vấn
    CommentRepository ..> Comment : quản lý
    ModerationLogRepository ..> ModerationLog : lưu trữ
    AdminLogRepository ..> AdminLog : lưu trữ
    ReportCase "1" o-- "1..*" Report : R-M08-01
    ReportCase "0..*" o-- "0..1" Comment : R-M08-05
    ReportCase "0..1" o-- "0..*" ModerationLog : R-M08-25
    ReportCase "0..1" o-- "0..*" AdminLog : R-M10-10
```

[![Biểu đồ lớp phía server — M08 biến thể Bình luận](diagrams/M08-comment-report-server-classes.svg)](diagrams/M08-comment-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Thứ tự khóa bi quan cố định `ReportCase` → `Comment` để tránh deadlock; khấu trừ `1` điểm/upvote chỉ chạy một lần nhờ cờ `Comment.pointsDeducted`; khôi phục bình luận AI ẩn tạm (`RESTORE`) không trừ điểm (`BR-M08-30`); xác nhận vi phạm (`CONFIRM_VIOLATION`) khi tác giả đang `HEAVY` đặt `is_ban_request = true` và không sinh cảnh cáo thứ 7 (`SC-M08-006 E5.4`); thông báo `COMMENT_HIDDEN` luôn có `appealLink = null` (`BR-M08-13`).
- **Đề xuất thiết kế đã ghi nhận:** Kiểm tra `existsAiMidConfidenceReport(caseId)` kết hợp `!comment.pointsDeducted` để bảo đảm mỗi bình luận AI ẩn tạm chỉ được xét một lần duy nhất; dùng `TransactionTemplate` ở `ModerationWorkflowServiceImpl` để đẩy SSE sau commit.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DEP-DB-M08-v0.5` cần bổ sung chỉ mục duy nhất một phần cho `report_cases` theo `comment_id WHERE status = 'OPEN'`.

### 5.8.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.8.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, nhánh làm mới token `401 TOKEN_EXPIRED`, ẩn vụ tự thân/Mod (`404`), tự nhả 30 phút (`409 CASE_NOT_HELD`), bình luận đã ẩn/xét trước đó (`409 CONFLICT`), rollback và ma trận kiểm chứng nằm trong [`detail.md`](detail.md#5-biểu-đồ-tuần-tự-chi-tiết) và [`M08_common/detail.md`](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung).

#### Phía client

Trình bày luồng chuẩn trọn hành trình phía client của biến thể Bình luận: lọc hàng chờ bình luận tại `/mod/reports`, mở chi tiết vụ `/mod/reports/:id`, bấm **Nhận xử lý**, mở `CaseDecisionDialog` gửi biện pháp **Ẩn bình luận** hoặc **Xét bình luận AI ẩn tạm**, rồi mở hộp thoại **Kết luận vụ** và chuyển sang trạng thái chỉ đọc `concluded`.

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

    M->>Q: Mở /mod/reports và chọn lọc Đối tượng = Bình luận
    Q->>A: getReportCases(COMMENT, source, page)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=COMMENT&page=1
    S-->>H: 200 OK PageResponse(CaseRowView)
    H-->>A: CaseRowView[]
    A-->>Q: danh sách vụ Bình luận đang OPEN
    M->>Q: Bấm dòng vụ K84
    Q->>P: Điều hướng tới /mod/reports/84
    P->>A: getReportCase(84)
    A->>H: apiFetch('/mod/reports/84', GET)
    H->>S: GET /api/v1/mod/reports/84
    S-->>H: 200 OK CaseDetailView
    H-->>A: CaseDetailView
    A-->>P: dữ liệu bình luận, bài viết cha và trạng thái UNHELD
    M->>P: Bấm nút Nhận xử lý
    P->>A: claimCase(84)
    A->>H: apiFetch('/mod/reports/84/claim', POST)
    H->>S: POST /api/v1/mod/reports/84/claim
    S-->>H: 200 OK ClaimResponse
    H-->>A: ClaimView
    A-->>P: xác nhận giữ vụ (mở khóa CaseActionPanel)
    M->>AP: Chọn Ẩn bình luận (hoặc Khôi phục / Giữ ẩn AI)
    AP->>P: onSelectCommand(kind, preset)
    P->>D: Mở CaseDecisionDialog(kind, preset)
    M->>D: Nhập lý do và bấm xác nhận
    D->>P: handleSubmitDialog(kind, decision, reason)
    P->>A: hideContent(84, reason) hoặc reviewFlagged(84, decision, reason)
    A->>H: apiFetch('/mod/reports/84/content-hide|flag-review', POST, body)
    H->>S: POST /api/v1/mod/reports/84/content-hide hoặc /flag-review
    S-->>H: 200 OK ContentHideResponse hoặc FlagReviewResponse
    H-->>A: ContentHideView hoặc FlagReviewView
    A-->>P: kết quả biện pháp (đóng hộp thoại, cập nhật Đã áp dụng)
    M->>AP: Chọn Kết luận: Có xử lý (hoặc Bác bỏ)
    AP->>P: onSelectCommand(CONCLUDE, preset)
    P->>D: Mở CaseDecisionDialog(CONCLUDE, preset)
    M->>D: Nhập lý do kết luận và bấm Kết luận
    D->>P: handleSubmitDialog(CONCLUDE, conclusion, reason)
    P->>A: concludeCase(84, conclusion, reason)
    A->>H: apiFetch('/mod/reports/84/conclude', POST, body)
    H->>S: POST /api/v1/mod/reports/84/conclude
    S-->>H: 200 OK CaseConcludedResponse
    H-->>A: CaseConcludedView
    A-->>P: kết quả đóng vụ (chuyển màn hình sang chỉ đọc concluded)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M08 biến thể Bình luận](diagrams/M08-comment-report-client-sequence.svg)](diagrams/M08-comment-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở hàng chờ và lọc Bình luận:** Mod hoặc Admin truy cập `/mod/reports` và chọn bộ lọc `Đối tượng = Bình luận` để xem các vụ báo cáo bình luận đang mở.
2. **Yêu cầu tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(COMMENT, source, page)` lấy danh sách vụ xếp theo điểm ưu tiên giảm dần.
3. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ lọc xuống `SharedApi.apiFetch`.
4. **Gửi request đọc hàng chờ sang máy chủ:** `SharedApi` gắn header xác thực và gửi `GET /api/v1/mod/reports?targetType=COMMENT&page=1` tới `Server`.
5. **Nhận phản hồi hàng chờ:** `Server` trả `200 OK PageResponse(CaseRowView)` gồm mã vụ, trích đoạn bình luận, ưu tiên và trạng thái giữ vụ.
6. **Giải mã danh sách dòng vụ:** `SharedApi` chuyển JSON thành `CaseRowView[]` trả về `AdministrationApi`.
7. **Hiển thị bảng hàng chờ Bình luận:** `AdministrationApi` trả dữ liệu cho `ModReportsPage` render bảng hàng chờ.
8. **Chọn một vụ để điều tra:** Mod/Admin bấm vào dòng vụ `K84`.
9. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` chuyển sang `/mod/reports/84`, mở `ModReportCasePage`.
10. **Gọi API nạp chi tiết vụ:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(84)`.
11. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/84', GET)`.
12. **Gửi request đọc chi tiết sang máy chủ:** `SharedApi` phát `GET /api/v1/mod/reports/84` tới `Server`.
13. **Nhận dữ liệu chi tiết vụ:** `Server` trả `200 OK CaseDetailView` gồm nội dung bình luận, ngữ cảnh bài viết cha, bảng báo cáo và `holdState = UNHELD`.
14. **Giải mã `CaseDetailView`:** `SharedApi` parse JSON trả về `AdministrationApi`.
15. **Hiển thị màn hình điều tra:** `AdministrationApi` trả dữ liệu cho `ModReportCasePage` hiển thị nội dung bình luận và nút **Nhận xử lý** đang bật.
16. **Bấm Nhận xử lý vụ:** Mod/Admin bấm nút **Nhận xử lý** để giành quyền xử lý vụ `K84`.
17. **Gọi API nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(84)`.
18. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/84/claim', POST)`.
19. **Gửi request nhận vụ lên máy chủ:** `SharedApi` gửi `POST /api/v1/mod/reports/84/claim` tới `Server`.
20. **Nhận xác nhận giữ vụ:** `Server` cập nhật quyền giữ nguyên tử và trả `200 OK ClaimResponse`.
21. **Giải mã `ClaimView`:** `SharedApi` chuyển JSON thành `ClaimView` trả về `AdministrationApi`.
22. **Mở khóa khung biện pháp bình luận:** `AdministrationApi` trả kết quả về `ModReportCasePage` làm mới cache và mở `CaseActionPanel`.
23. **Chọn biện pháp xử lý bình luận:** Mod/Admin bấm **Ẩn bình luận** (vụ thường) hoặc **Khôi phục bình luận** / **Giữ ẩn (xác nhận vi phạm)** (vụ AI ẩn tạm) trên `CaseActionPanel`.
24. **Chuyển lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onSelectCommand(kind, preset)` báo về `ModReportCasePage`.
25. **Mở hộp thoại xác nhận biện pháp:** `ModReportCasePage` mở `CaseDecisionDialog` hiển thị đúng ngữ cảnh lệnh và ô nhập lý do.
26. **Nhập lý do và xác nhận:** Mod/Admin nhập lý do kiểm duyệt và bấm nút xác nhận trên `CaseDecisionDialog`.
27. **Đưa dữ liệu xác nhận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(kind, decision, reason)` lên `ModReportCasePage`.
28. **Gọi hàm nghiệp vụ ẩn hoặc xét bình luận:** `ModReportCasePage` gọi `AdministrationApi.hideContent` hoặc `AdministrationApi.reviewFlagged`.
29. **Đóng gói yêu cầu `POST` biện pháp:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/84/content-hide|flag-review', POST, body)`.
30. **Gửi lệnh biện pháp sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/84/content-hide` hoặc `/flag-review` tới `Server`.
31. **Nhận kết quả biện pháp đã commit:** `Server` hoàn tất cập nhật `Comment.modState`, trừ điểm `1` điểm/upvote (nếu ẩn hoặc xác nhận vi phạm) cùng ghi nhật ký và trả `200 OK`.
32. **Giải mã kết quả biện pháp:** `SharedApi` parse JSON thành `ContentHideView` hoặc `FlagReviewView` trả về `AdministrationApi`.
33. **Cập nhật giao diện sau biện pháp:** `AdministrationApi` trả kết quả về `ModReportCasePage` để đóng hộp thoại, làm mới vụ (vụ vẫn `OPEN`) và hiển thị mục `Đã áp dụng`.
34. **Chọn lệnh kết luận vụ:** Mod/Admin bấm **Kết luận: Có xử lý** (hoặc **Bác bỏ**) trên `CaseActionPanel`.
35. **Chuyển lệnh kết luận về trang:** `CaseActionPanel` gọi `onSelectCommand(CONCLUDE, preset)` lên `ModReportCasePage`.
36. **Mở hộp thoại kết luận vụ:** `ModReportCasePage` mở `CaseDecisionDialog` với hướng kết luận chọn sẵn và tóm tắt biện pháp đã áp dụng.
37. **Nhập lý do kết luận và xác nhận:** Mod/Admin nhập lý do kết luận vụ và bấm **Kết luận**.
38. **Chuyển dữ liệu kết luận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(CONCLUDE, conclusion, reason)` lên `ModReportCasePage`.
39. **Gọi API kết luận vụ:** `ModReportCasePage` gọi `AdministrationApi.concludeCase(84, conclusion, reason)`.
40. **Đóng gói yêu cầu `POST` kết luận:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/84/conclude', POST, body)`.
41. **Gửi lệnh kết luận sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/84/conclude` tới `Server`.
42. **Nhận kết quả đóng vụ:** `Server` đóng `ReportCase` sang `RESOLVED`, ghi nhật ký, tạo thông báo (`COMMENT_HIDDEN` với `appealLink = null`) và trả `200 OK CaseConcludedResponse`.
43. **Giải mã `CaseConcludedView`:** `SharedApi` chuyển JSON thành `CaseConcludedView` trả về `AdministrationApi`.
44. **Chuyển màn hình sang trạng thái đã kết luận:** `AdministrationApi` trả kết quả về `ModReportCasePage` để đóng hộp thoại và hiển thị khối kết luận chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Mở chi tiết và nhận xử lý vụ Bình luận (`GET /mod/reports/{caseId}` & `POST /mod/reports/{caseId}/claim`)

Trình bày luồng chuẩn nạp chi tiết vụ Bình luận (kèm bài viết cha và báo cáo/bằng chứng) và nhận xử lý nguyên tử (không ghi `ModerationLog`).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant RCR as ReportCaseRepository
    participant RR as ReportRepository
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
    Note over Q: Nạp nội dung bình luận, ngữ cảnh bài cha và chỉ số tập trung 90 ngày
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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — mở chi tiết và nhận xử lý vụ Bình luận](diagrams/M08-comment-report-server-claim-sequence.svg)](diagrams/M08-comment-report-server-claim-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc chi tiết vụ Bình luận:** `Client` gửi `GET /api/v1/mod/reports/{caseId}` tới `ModReportController`.
2. **Gọi tầng dịch vụ đọc chi tiết:** `ModReportController` gọi `ReportQueueServiceImpl.getDetail(currentUser, caseId)`.
3. **Truy vấn bản ghi `ReportCase`:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)`.
4. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đã hydrate đầy đủ thông tin giữ vụ và tham chiếu `commentId`.
5. **Gia hạn mốc giữ vụ có điều kiện:** Khi vụ đang `OPEN` và chính người giữ mở xem trong hạn 30 phút, `ReportQueueServiceImpl` gọi `ReportCase.touchHold(now)` (`BR-M08-09`).
6. **Nạp danh sách báo cáo và ảnh bằng chứng:** `ReportQueueServiceImpl` gọi `ReportRepository.findByReportCaseIdWithEvidences(caseId)`.
7. **Nhận danh sách báo cáo:** `ReportRepository` trả `List<Report>` gồm báo cáo người dùng và báo cáo AI (nếu bình luận bị AI ẩn tạm).
8. **Tổng hợp và trả `CaseDetailView`:** Sau khi nạp nội dung bình luận, ngữ cảnh bài viết cha cùng lịch sử và chỉ số tập trung 90 ngày, `ReportQueueServiceImpl` trả `CaseDetailView` về `ModReportController`.
9. **Phản hồi chi tiết vụ `200 OK`:** `ModReportController` trả `200 OK CaseDetailView` cho `Client`.
10. **Tiếp nhận lệnh nhận xử lý vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim` tới `ModReportController`.
11. **Gọi tầng dịch vụ nhận xử lý:** `ModReportController` gọi `ReportQueueServiceImpl.claim(currentUser, caseId)` trong `@Transactional`.
12. **Cập nhật quyền giữ nguyên tử có điều kiện:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.claimIfAvailable(caseId, actorId, now, cutoff)` gán `holder_id` và `last_holder_action_at`.
13. **Xác nhận cập nhật thành công:** `ReportCaseRepository` trả `updatedRows = 1` (không ghi `ModerationLog`).
14. **Trả `ClaimResponse` về controller:** `ReportQueueServiceImpl` đóng gói `ClaimResponse(caseId, actorId, now)` trả cho `ModReportController`.
15. **Phản hồi nhận vụ thành công `200 OK`:** `ModReportController` trả `200 OK ClaimResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Biện pháp Ẩn bình luận và Xét bình luận bị AI ẩn tạm (`POST /content-hide` & `POST /flag-review`)

Trình bày luồng chuẩn phía server cho hai biện pháp đặc thù của biến thể Bình luận: **Ẩn bình luận** (`modState → HIDDEN`, trừ `1` điểm/upvote) và **Xét bình luận AI ẩn tạm 0,5–<0,9** (`RESTORE` khôi phục `NORMAL` không trừ điểm, hoặc `CONFIRM_VIOLATION` giữ `HIDDEN`, trừ `1` điểm/upvote và đặt `is_ban_request = true` nếu tác giả đang `HEAVY`).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant PM as PostModerationService
    participant CR as CommentRepository
    participant CM as Comment
    participant AS as AccountService
    participant UQ as UserQueryService
    participant AU as AuditServiceImpl

    alt Biện pháp Ẩn bình luận thường (POST /content-hide)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/content-hide {reason}
        C->>W: hideContent(actor, caseId, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, COMMENT, now)
        Note over CS: Khóa bi quan ReportCase, kiểm giữ 30 phút và touchHold(now)
        CS-->>W: HeldCaseContext(caseId, commentId, authorId)
        W->>PM: hideComment(commentId, actor.id)
        PM->>CR: findByIdForUpdate(commentId)
        CR-->>PM: Comment (entity managed)
        PM->>CM: hide()
        CM-->>PM: deductedPoints (upvoteCount * 1 nếu chưa trừ)
        PM-->>W: CommentHideOutcome(commentId, authorId, deductedPoints)
        opt deductedPoints > 0
            W->>AS: addPoints(authorId, -deductedPoints)
        end
        W->>AU: moderation(HIDE_CONTENT) hoặc both(ModerationEntry, AdminEntry)
        Note over W: Commit giao dịch nguyên tử (Comment, ReportCase, User, logs)
        W-->>C: ContentHideResponse
        C-->>HTTP: 200 OK ContentHideResponse
    else Biện pháp Xét bình luận AI ẩn tạm (POST /flag-review)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}
        C->>W: reviewFlag(actor, caseId, decision, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, COMMENT, now)
        CS->>CS: requirePendingAiReview(caseId)
        CS-->>W: HeldCaseContext(caseId, commentId, authorId)
        alt decision == RESTORE (Không vi phạm, khôi phục hiển thị)
            W->>PM: restoreAiHiddenComment(commentId, actor.id)
            PM->>CR: findByIdForUpdate(commentId)
            CR-->>PM: Comment (entity managed)
            PM->>CM: restoreFromAiHide()
            Note over CM: Đặt modState = NORMAL, không trừ điểm (BR-M08-30)
            PM-->>W: CommentFlagOutcome(commentId, NORMAL)
        else decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)
            W->>PM: confirmAiHiddenCommentViolation(commentId, actor.id)
            PM->>CR: findByIdForUpdate(commentId)
            CR-->>PM: Comment (entity managed)
            PM->>CM: confirmViolationDeductPoints()
            CM-->>PM: deductedPoints (upvoteCount * 1)
            PM-->>W: CommentHideOutcome(commentId, authorId, deductedPoints)
            opt deductedPoints > 0
                W->>AS: addPoints(authorId, -deductedPoints)
            end
            W->>UQ: getRestriction(authorId)
            UQ-->>W: UserRestrictionView(warningLevel)
            opt warningLevel == HEAVY
                W->>CS: markBanRequest(caseId)
            end
        end
        W->>AU: moderation(...) hoặc both(...)
        Note over W: Commit giao dịch nguyên tử (vụ vẫn OPEN)
        W-->>C: FlagReviewResponse
        C-->>HTTP: 200 OK FlagReviewResponse
    end
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — biện pháp ẩn bình luận và xét bình luận AI ẩn tạm](diagrams/M08-comment-report-server-measure-sequence.svg)](diagrams/M08-comment-report-server-measure-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhánh Ẩn bình luận thường — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/content-hide` kèm `{ reason }` tới `ModerationWorkflowController`.
2. **Gọi workflow ẩn bình luận:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.hideContent(actor, caseId, reason)` để thực thi trong `TransactionTemplate`.
3. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, COMMENT, now)` khóa bi quan `ReportCase` trước `Comment` và gọi `touchHold(now)`.
4. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, commentId, authorId)`.
5. **Ủy thác ẩn bình luận sang module `post`:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.hideComment(commentId, actor.id)`.
6. **Khóa bi quan bản ghi `Comment`:** `PostModerationService` gọi `CommentRepository.findByIdForUpdate(commentId)`.
7. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Comment` dưới khóa `PESSIMISTIC_WRITE`.
8. **Thực thi hàm miền `Comment.hide()`:** `PostModerationService` gọi `Comment.hide()` đặt `modState = HIDDEN`, tính `upvoteCount * 1` và bật `pointsDeducted = true` nếu chưa trừ điểm.
9. **Nhận số điểm cần khấu trừ:** `Comment` trả `deductedPoints` về `PostModerationService`.
10. **Trả `CommentHideOutcome` về workflow:** `PostModerationService` trả `CommentHideOutcome(commentId, authorId, deductedPoints)` cho `ModerationWorkflowServiceImpl`.
11. **Khấu trừ điểm tác giả khi `deductedPoints > 0`:** `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` cập nhật `users.total_points`.
12. **Ghi nhật ký và commit giao dịch:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl.moderation(HIDE_CONTENT)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) rồi commit nguyên tử.
13. **Trả `ContentHideResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả cho `ModerationWorkflowController`.
14. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK ContentHideResponse` cho `Client`.
15. **Nhánh Xét bình luận AI ẩn tạm — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/flag-review` kèm `{ decision, reason }` tới `ModerationWorkflowController`.
16. **Gọi workflow xét bình luận AI ẩn:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.reviewFlag(actor, caseId, decision, reason)` trong giao dịch viết.
17. **Khóa vụ và gia hạn mốc giữ:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, COMMENT, now)`.
18. **Xác nhận vụ có báo cáo AI vùng 0,5–<0,9 chờ xét:** `CaseResolutionServiceImpl` gọi `requirePendingAiReview(caseId)` kiểm tra tồn tại báo cáo AI trung bình.
19. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, commentId, authorId)`.
20. **Nhánh `decision == RESTORE` — gọi khôi phục hiển thị:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.restoreAiHiddenComment(commentId, actor.id)`.
21. **Khóa bi quan bản ghi `Comment`:** `PostModerationService` gọi `CommentRepository.findByIdForUpdate(commentId)`.
22. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Comment` đang `HIDDEN` chờ xét.
23. **Khôi phục về `NORMAL` không trừ điểm:** `PostModerationService` gọi `Comment.restoreFromAiHide()` đặt `modState = NORMAL` và không khấu trừ điểm tác giả (`BR-M08-30`).
24. **Trả kết quả khôi phục về workflow:** `PostModerationService` trả `CommentFlagOutcome(commentId, NORMAL)`.
25. **Nhánh `decision == CONFIRM_VIOLATION` — gọi xác nhận vi phạm:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.confirmAiHiddenCommentViolation(commentId, actor.id)`.
26. **Khóa bi quan bản ghi `Comment`:** `PostModerationService` gọi `CommentRepository.findByIdForUpdate(commentId)`.
27. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Comment` đang `HIDDEN`.
28. **Giữ ẩn và tính điểm khấu trừ:** `PostModerationService` gọi `Comment.confirmViolationDeductPoints()` giữ `modState = HIDDEN`, bật `pointsDeducted = true` và tính `upvoteCount * 1`.
29. **Nhận số điểm cần khấu trừ:** `Comment` trả `deductedPoints` về `PostModerationService`.
30. **Trả `CommentHideOutcome` về workflow:** `PostModerationService` trả `CommentHideOutcome(commentId, authorId, deductedPoints)`.
31. **Trừ điểm tác giả nếu có:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)`.
32. **Kiểm tra mức cảnh cáo hiện hành của tác giả:** `ModerationWorkflowServiceImpl` gọi `UserQueryService.getRestriction(authorId)`.
33. **Nhận `UserRestrictionView`:** `UserQueryService` trả mức cảnh cáo hiện hành.
34. **Đánh dấu yêu cầu ban khi tác giả `HEAVY`:** Nếu `warningLevel == HEAVY`, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.markBanRequest(caseId)` đặt `is_ban_request = true` (không tạo cảnh cáo thứ 7 theo `SC-M08-006 E5.4`).
35. **Ghi nhật ký và commit giao dịch:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl` lưu `ModerationLog` (và `AdminLog` nếu Admin) rồi commit nguyên tử (vụ vẫn `OPEN`).
36. **Trả `FlagReviewResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả xét cờ cho `ModerationWorkflowController`.
37. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK FlagReviewResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Kết luận vụ Bình luận (`POST /api/v1/mod/reports/{caseId}/conclude`)

Trình bày luồng chuẩn đóng vụ Bình luận, ghi nhật ký `CONCLUDE_CASE`, gửi `REPORT_RESULT` chung cho người báo cáo và gửi `COMMENT_HIDDEN` với **`appealLink = null`** (`BR-M08-13`) cho tác giả khi `ACTION_TAKEN`, rồi đẩy SSE sau commit.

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
    CS-->>W: CaseConcludedOutcome(caseView, humanReporterIds, authorId)
    loop Từng người báo cáo là người dùng
        W->>NS: notify(reporterId, REPORT_RESULT, genericRefs)
    end
    opt conclusion == ACTION_TAKEN
        W->>NS: notify(authorId, COMMENT_HIDDEN, detailRefs, appealLink=null)
    end
    Note over W: Commit giao dịch (ReportCase, logs và notifications)
    loop Từng người nhận vừa tạo thông báo
        W->>SSE: send(recipientId, notification.created, payload)
    end
    W-->>C: CaseConcludedResponse
    C-->>HTTP: 200 OK CaseConcludedResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — kết luận vụ Bình luận](diagrams/M08-comment-report-server-conclude-sequence.svg)](diagrams/M08-comment-report-server-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận vụ Bình luận:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/conclude` kèm `{ conclusion, reason }` tới `ModerationWorkflowController`.
2. **Gọi tầng điều phối kết luận vụ:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.concludeCase(actor, caseId, conclusion, reason)`; workflow mở giao dịch viết qua `TransactionTemplate`.
3. **Ủy thác nghiệp vụ đóng vụ:** Trong giao dịch, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.conclude(actor, caseId, conclusion, reason)`.
4. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)`.
5. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đang chịu khóa `PESSIMISTIC_WRITE`.
6. **Chuyển trạng thái vụ sang `RESOLVED`:** `CaseResolutionServiceImpl` gọi `ReportCase.conclude(conclusion, reason, actorId, now)` lưu kết luận, lý do, người/thời điểm kết luận và giải phóng `holderId`.
7. **Ghi nhật ký kết luận vụ:** `CaseResolutionServiceImpl` gọi `AuditServiceImpl.moderation(CONCLUDE_CASE)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
8. **Truy vấn danh sách người báo cáo người dùng:** `CaseResolutionServiceImpl` gọi `ReportRepository.findHumanReporterIdsByCaseId(caseId)` để loại trừ báo cáo AI.
9. **Nhận danh sách `humanReporterIds`:** `ReportRepository` trả danh sách mã người báo cáo hợp lệ.
10. **Trả gói kết quả đóng vụ về workflow:** `CaseResolutionServiceImpl` trả `CaseConcludedOutcome(caseView, humanReporterIds, authorId)` cho `ModerationWorkflowServiceImpl`.
11. **Tạo thông báo chung cho từng người báo cáo:** Với mỗi người báo cáo là người dùng, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(reporterId, REPORT_RESULT, genericRefs)` chỉ nêu kết quả chung (`BR-M08-12`).
12. **Tạo thông báo chi tiết cho tác giả khi `ACTION_TAKEN`:** Khi kết luận là `ACTION_TAKEN`, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(authorId, COMMENT_HIDDEN, detailRefs, appealLink=null)` — không đính kèm đường dẫn khiếu nại cho bình luận bị ẩn (`BR-M08-13`) và ẩn thông tin người báo cáo (`BR-M08-14`). Sau đó giao dịch commit nguyên tử toàn bộ dữ liệu.
13. **Đẩy SSE thời gian thực sau commit:** Ngoài giao dịch DB, với từng người nhận vừa tạo thông báo, `ModerationWorkflowServiceImpl` gọi `SseService.send(recipientId, notification.created, payload)`.
14. **Trả `CaseConcludedResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả đóng vụ về `ModerationWorkflowController`.
15. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK CaseConcludedResponse` về `Client` chuyển giao diện sang chế độ chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->
