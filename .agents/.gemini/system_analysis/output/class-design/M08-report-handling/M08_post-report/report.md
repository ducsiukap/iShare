<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự biến thể M08_post-report — Xử lý báo cáo vi phạm đối với Bài viết; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.8. M08 — Xử lý báo cáo vi phạm (Biến thể Bài viết)

- **Tác nhân:** `ACT-008` (Mod — quyền điều phối kiểm duyệt) và `ACT-007` (Admin kế thừa quyền Mod, đồng thời ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị chặn ở cả guard giao diện và cổng bảo mật API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở màn hình **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`), lọc theo đối tượng **Bài viết** (`targetType = POST`) và nguồn (`Người dùng` / `AI gắn cờ`), mở trang **Chi tiết vụ báo cáo** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý** (`claim`), áp dụng biện pháp đặc thù cho bài viết qua hộp thoại xác nhận (`SCR-M08-04`) gồm **Ẩn bài viết** (`POST /content-hide`) hoặc **Xét bài bị AI gắn cờ** (`POST /flag-review` — giữ bài gỡ cờ hoặc xác nhận vi phạm ẩn bài), cùng chế tài tác giả/người báo cáo nếu cần, rồi gửi lệnh **Kết luận vụ** (`POST /conclude`).
- **Kết quả nghiệp vụ:** Mỗi biện pháp commit nguyên tử độc lập trong khi vụ còn `OPEN` và đang do staff giữ (hạn tự nhả 30 phút); ẩn bài chuyển `Post.modState` sang `HIDDEN` và khấu trừ `2` điểm/upvote một lần duy nhất (`pointsDeducted = true`), trong khi gỡ cờ AI đưa `Post.modState` về `NORMAL` mà không trừ điểm (`BR-M08-30`); khi kết luận `ACTION_TAKEN`, hệ thống gửi `REPORT_RESULT` chung cho người báo cáo (`BR-M08-12`) và gửi thông báo `POST_HIDDEN` **có đường dẫn khiếu nại (`appealLink`)** cho tác giả (`BR-M08-13`), ẩn hoàn toàn thông tin người báo cáo (`BR-M08-14`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), đặc tả use case [US-M08 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M08.md), kịch bản [SC-M08 (Đang soạn)](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Phần dùng chung M08 (`M08_common/detail.md`)](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể Bài viết theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#2-biểu-đồ-lớp-thiết-kế) và [`M08_common/detail.md`](../M08_common/detail.md#6-sơ-đồ-phân-tích-và-thiết-kế-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể Bài viết được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`, `SCR-M08-02`): hiển thị hàng chờ vụ báo cáo lọc theo `Đối tượng = Bài viết` và `Nguồn` (`Người dùng` / `AI gắn cờ`), sắp theo điểm ưu tiên giảm dần và điều hướng sang chi tiết vụ.
  - `ModReportCasePage` (`/mod/reports/:id`, `SCR-M08-03`): nạp chi tiết vụ bài viết (gồm nội dung gốc, bản lưu bài đã xóa và danh tính thật của tác giả ẩn danh), điều phối nhận xử lý (`handleClaim`), mở hộp thoại biện pháp/kết luận và làm mới cache vụ sau mỗi lệnh.
  - `CaseActionPanel`: hiển thị nhóm nút biện pháp đặc thù bài viết (`Ẩn bài`, `Giữ bài (gỡ cờ)` / `Ẩn bài` khi bài đang `FLAGGED`, cảnh cáo/ban tác giả) cùng hai nút kết luận vụ.
  - `CaseDecisionDialog` (`SCR-M08-04`): hộp thoại xác nhận dùng chung cho ẩn bài, xét cờ AI và kết luận vụ, thu thập lý do và chuyển dữ liệu xác nhận về trang chi tiết.
- **Tầng gọi API (`API`):**
  - `AdministrationApi`: cung cấp các hàm nghiệp vụ `getReportCases`, `getReportCase`, `claimCase`, `hideContent`, `reviewFlagged` và `concludeCase`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gắn xác thực và giải mã JSON phản hồi.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `CaseRowView`, `CaseDetailView`, `ClaimView`, `ContentHideView`, `FlagReviewView` và `CaseConcludedView`: các mô hình dữ liệu cốt lõi phản ánh hàng chờ, chi tiết vụ bài viết và kết quả từng lệnh.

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
            +postModState: PostModState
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
            +postId: number
            +postModState: PostModState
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
            +modState: PostModState
            +deductedPoints: number
        }

        class FlagReviewView {
            +caseId: number
            +targetId: number
            +decision: FlagReviewDecision
            +modState: PostModState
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
    ModReportsPage ..> AdministrationApi : đọc hàng chờ vụ Bài viết
    ModReportsPage o-- CaseRowView : hiển thị bảng hàng chờ
    ModReportCasePage *-- CaseActionPanel : hiển thị khung biện pháp bài viết
    ModReportCasePage *-- CaseDecisionDialog : mở khi xác nhận lệnh
    ModReportCasePage ..> AdministrationApi : đọc chi tiết, nhận vụ và gửi lệnh
    ModReportCasePage o-- CaseDetailView : hiển thị ngữ cảnh vụ
    AdministrationApi ..> SharedApi : gửi HTTP qua apiFetch
    AdministrationApi ..> CaseRowView : trả danh sách hàng chờ
    AdministrationApi ..> CaseDetailView : trả chi tiết vụ
    AdministrationApi ..> ClaimView : trả kết quả nhận vụ
    AdministrationApi ..> ContentHideView : trả kết quả ẩn bài
    AdministrationApi ..> FlagReviewView : trả kết quả xét cờ AI
    AdministrationApi ..> CaseConcludedView : trả kết quả kết luận vụ
```

[![Biểu đồ lớp phía client — M08 biến thể Bài viết](diagrams/M08-post-report-client-classes.svg)](diagrams/M08-post-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController` (`/api/v1/mod/reports`): tiếp nhận đọc hàng chờ (`listQueue`), đọc chi tiết vụ (`getDetail`) và nhận xử lý (`claim`).
  - `ModerationWorkflowController` (`/api/v1/mod/reports/{caseId}/...`): tiếp nhận lệnh **Ẩn bài** (`hideContent`), **Xét bài AI gắn cờ** (`reviewFlag`) và **Kết luận vụ** (`conclude`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueService` / `ReportQueueServiceImpl`: nạp hàng chờ `OPEN`, tổng hợp chi tiết vụ bài viết (gia hạn mốc giữ khi chính người giữ xem) và nhận xử lý nguyên tử.
  - `ModerationWorkflowService` / `ModerationWorkflowServiceImpl`: điều phối xuyên module qua `TransactionTemplate` (phương thức công khai không gắn `@Transactional` để đẩy SSE sau commit).
  - `CaseResolutionService` / `CaseResolutionServiceImpl`: khóa bi quan `ReportCase`, xác minh quyền giữ 30 phút, đánh dấu `isBanRequest` khi tác giả `HEAVY` và đóng vụ `conclude`.
  - `PostModerationService`: sở hữu chuyển trạng thái `Post.modState` (`hidePost`, `clearPostFlag`) và tính điểm khấu trừ `2` điểm/upvote.
  - `AccountService` và `UserQueryService`: trừ điểm tác giả (`addPoints`) và cung cấp mức cảnh cáo hiện hành (`getRestriction`).
  - `AuditService` / `AuditServiceImpl`: ghi `ModerationLog` (Mod) hoặc đồng thời `ModerationLog` và `AdminLog` (Admin) trong cùng giao dịch.
  - `NotificationService` và `SseService`: lưu thông báo kết luận vụ (`REPORT_RESULT` cho người báo cáo và `POST_HIDDEN` kèm `appealLink` cho tác giả) rồi đẩy SSE sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `ReportCaseRepository`, `ReportRepository`, `PostRepository`, `ModerationLogRepository` và `AdminLogRepository`: khóa bi quan (`findByIdForUpdate`), nhận vụ nguyên tử (`claimIfAvailable`), truy vấn báo cáo người dùng và lưu nhật ký.
- **Tầng thực thể (`Entities`):**
  - `ReportCase`, `Report`, `Post`, `ModerationLog` và `AdminLog`.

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
            +markBanRequest(caseId: long) void
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class CaseResolutionServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -auditService: AuditService
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, expectedType: ReportTargetType, now: Instant) HeldCaseContext
            +markBanRequest(caseId: long) void
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class PostModerationService {
            -postRepository: PostRepository
            +hidePost(postId: long, actorId: long) PostHideOutcome
            +clearPostFlag(postId: long, actorId: long) PostFlagOutcome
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
            +findHumanReporterIdsByCaseId(caseId: Long) List~Long~
        }

        class PostRepository {
            <<interface>>
            +findByIdForUpdate(postId: Long) Optional~Post~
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
            -postId: Long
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

        class Post {
            -id: Long
            -authorId: Long
            -modState: PostModState
            -upvoteCount: int
            -pointsDeducted: boolean
            +hide() int
            +clearFlag() void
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
    ModerationWorkflowServiceImpl --> PostModerationService : ẩn bài hoặc gỡ cờ
    ModerationWorkflowServiceImpl --> AccountService : trừ điểm tác giả
    ModerationWorkflowServiceImpl --> UserQueryService : đọc mức cảnh cáo tác giả
    ModerationWorkflowServiceImpl --> AuditService : ghi nhật ký
    ModerationWorkflowServiceImpl --> NotificationService : lưu thông báo kết luận
    ModerationWorkflowServiceImpl --> SseService : đẩy SSE sau commit
    CaseResolutionServiceImpl --> ReportCaseRepository : khóa bi quan ReportCase
    CaseResolutionServiceImpl --> ReportRepository : tìm người báo cáo người dùng
    CaseResolutionServiceImpl --> AuditService : ghi nhật ký kết luận
    PostModerationService --> PostRepository : khóa bi quan Post
    AuditServiceImpl --> ModerationLogRepository : lưu log kiểm duyệt
    AuditServiceImpl --> AdminLogRepository : lưu log quản trị
    ReportCaseRepository ..> ReportCase : quản lý
    ReportRepository ..> Report : truy vấn
    PostRepository ..> Post : quản lý
    ModerationLogRepository ..> ModerationLog : lưu trữ
    AdminLogRepository ..> AdminLog : lưu trữ
    ReportCase "1" o-- "1..*" Report : R-M08-01
    ReportCase "0..*" o-- "0..1" Post : R-M08-04
    ReportCase "0..1" o-- "0..*" ModerationLog : R-M08-25
    ReportCase "0..1" o-- "0..*" AdminLog : R-M10-10
```

[![Biểu đồ lớp phía server — M08 biến thể Bài viết](diagrams/M08-post-report-server-classes.svg)](diagrams/M08-post-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Mỗi biện pháp commit nguyên tử độc lập trong khi `ReportCase.status = OPEN`; thứ tự khóa bi quan cố định `ReportCase` → `Post` để tránh deadlock; khấu trừ `2` điểm/upvote chỉ chạy một lần nhờ cờ `Post.pointsDeducted`; gỡ cờ AI (`KEEP`) không trừ điểm (`BR-M08-30`); thông báo kết luận `ACTION_TAKEN` cho bài bị ẩn có `appealLink` (`BR-M08-13`) và không lộ thông tin người báo cáo (`BR-M08-14`).
- **Đề xuất thiết kế đã ghi nhận:** Tách mã lỗi `409 CASE_NOT_HELD` khỏi `409 CASE_HELD_BY_OTHER` để FE phân biệt trạng thái tự nhả 30 phút (`released`) với người khác đang giữ (`held-by-other`); phương thức công khai ở `ModerationWorkflowServiceImpl` dùng `TransactionTemplate` để đẩy SSE sau khi commit thành công.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DEP-DB-M08-v0.5` (`downstream-changes.md` §1–2) cần đồng bộ chỉ mục duy nhất một phần cho `report_cases` theo `post_id WHERE status = 'OPEN'` và vị trí lưu vai trò tác giả lúc ẩn bài (`H41`).

### 5.8.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.8.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, làm mới token `401 TOKEN_EXPIRED`, nhánh ẩn vụ tự thân/Mod (`404`), tranh chấp giữ vụ/tự nhả 30 phút (`409`), xung đột bài đã ẩn/xóa hẳn (`409 CONFLICT`), rollback và ma trận kiểm chứng được đặc tả chi tiết trong [`detail.md`](detail.md#5-biểu-đồ-tuần-tự-chi-tiết) và [`M08_common/detail.md`](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung).

#### Phía client

Trình bày luồng chuẩn trọn hành trình phía client của biến thể Bài viết: lọc hàng chờ bài viết tại `/mod/reports`, mở chi tiết vụ `/mod/reports/:id`, bấm **Nhận xử lý**, mở `CaseDecisionDialog` gửi biện pháp **Ẩn bài** hoặc **Xét bài AI gắn cờ**, rồi mở hộp thoại **Kết luận vụ** và chuyển sang trạng thái chỉ đọc `concluded`.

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

    M->>Q: Mở /mod/reports và chọn lọc Đối tượng = Bài viết
    Q->>A: getReportCases(POST, source, page)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=POST&page=1
    S-->>H: 200 OK PageResponse(CaseRowView)
    H-->>A: CaseRowView[]
    A-->>Q: danh sách vụ Bài viết đang OPEN
    M->>Q: Bấm dòng vụ K81
    Q->>P: Điều hướng tới /mod/reports/81
    P->>A: getReportCase(81)
    A->>H: apiFetch('/mod/reports/81', GET)
    H->>S: GET /api/v1/mod/reports/81
    S-->>H: 200 OK CaseDetailView
    H-->>A: CaseDetailView
    A-->>P: dữ liệu bài viết, báo cáo và trạng thái UNHELD
    M->>P: Bấm nút Nhận xử lý
    P->>A: claimCase(81)
    A->>H: apiFetch('/mod/reports/81/claim', POST)
    H->>S: POST /api/v1/mod/reports/81/claim
    S-->>H: 200 OK ClaimResponse
    H-->>A: ClaimView
    A-->>P: xác nhận giữ vụ (mở khóa CaseActionPanel)
    M->>AP: Chọn Ẩn bài (hoặc Xét bài AI gắn cờ)
    AP->>P: onSelectCommand(kind, preset)
    P->>D: Mở CaseDecisionDialog(kind, preset)
    M->>D: Nhập lý do và bấm xác nhận
    D->>P: handleSubmitDialog(kind, decision, reason)
    P->>A: hideContent(81, reason) hoặc reviewFlagged(81, decision, reason)
    A->>H: apiFetch('/mod/reports/81/content-hide|flag-review', POST, body)
    H->>S: POST /api/v1/mod/reports/81/content-hide hoặc /flag-review
    S-->>H: 200 OK ContentHideResponse hoặc FlagReviewResponse
    H-->>A: ContentHideView hoặc FlagReviewView
    A-->>P: kết quả biện pháp (đóng hộp thoại, cập nhật Đã áp dụng)
    M->>AP: Chọn Kết luận: Có xử lý (hoặc Bác bỏ)
    AP->>P: onSelectCommand(CONCLUDE, preset)
    P->>D: Mở CaseDecisionDialog(CONCLUDE, preset)
    M->>D: Nhập lý do kết luận và bấm Kết luận
    D->>P: handleSubmitDialog(CONCLUDE, conclusion, reason)
    P->>A: concludeCase(81, conclusion, reason)
    A->>H: apiFetch('/mod/reports/81/conclude', POST, body)
    H->>S: POST /api/v1/mod/reports/81/conclude
    S-->>H: 200 OK CaseConcludedResponse
    H-->>A: CaseConcludedView
    A-->>P: kết quả đóng vụ (chuyển màn hình sang chỉ đọc concluded)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M08 biến thể Bài viết](diagrams/M08-post-report-client-sequence.svg)](diagrams/M08-post-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở hàng chờ và lọc Bài viết:** Mod hoặc Admin mở `/mod/reports` và chọn bộ lọc `Đối tượng = Bài viết` để xem danh sách các vụ báo cáo bài viết đang mở.
2. **Yêu cầu tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(POST, source, page)` để lấy các vụ `OPEN` xếp ưu tiên giảm dần.
3. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` cùng tham số lọc xuống `SharedApi.apiFetch`.
4. **Gửi request đọc hàng chờ sang máy chủ:** `SharedApi` gắn header xác thực hiện hành và gửi `GET /api/v1/mod/reports?targetType=POST&page=1` tới `Server`.
5. **Nhận phản hồi hàng chờ:** `Server` trả `200 OK` kèm `PageResponse(CaseRowView)` gồm mã vụ, tiêu đề bài, điểm ưu tiên và trạng thái giữ vụ.
6. **Giải mã danh sách dòng vụ:** `SharedApi` chuyển JSON phản hồi thành mảng `CaseRowView[]` trả về `AdministrationApi`.
7. **Hiển thị bảng hàng chờ Bài viết:** `AdministrationApi` trả danh sách vụ cho `ModReportsPage` render bảng và tổng số vụ đang mở.
8. **Chọn một vụ để điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ.
9. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` điều hướng sang `/mod/reports/81`, khởi tạo `ModReportCasePage`.
10. **Gọi API nạp chi tiết vụ:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để lấy toàn bộ ngữ cảnh bài viết và danh sách báo cáo.
11. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81', GET)`.
12. **Gửi request đọc chi tiết sang máy chủ:** `SharedApi` gửi `GET /api/v1/mod/reports/81` tới `Server`.
13. **Nhận dữ liệu chi tiết vụ:** `Server` trả `200 OK CaseDetailView` gồm nội dung bài viết (kể cả danh tính thật tác giả ẩn danh), bảng báo cáo, ảnh bằng chứng, lịch sử và `holdState = UNHELD`.
14. **Giải mã `CaseDetailView`:** `SharedApi` parse JSON trả về `AdministrationApi`.
15. **Hiển thị màn hình điều tra:** `AdministrationApi` đưa dữ liệu cho `ModReportCasePage` render nội dung bài viết và nút **Nhận xử lý** đang bật.
16. **Bấm Nhận xử lý vụ:** Mod/Admin bấm nút **Nhận xử lý** để giành quyền xử lý vụ `K81`.
17. **Gọi API nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)`.
18. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)`.
19. **Gửi request nhận vụ lên máy chủ:** `SharedApi` gửi `POST /api/v1/mod/reports/81/claim` tới `Server`.
20. **Nhận xác nhận giữ vụ:** `Server` cập nhật quyền giữ nguyên tử và trả `200 OK ClaimResponse`.
21. **Giải mã `ClaimView`:** `SharedApi` chuyển JSON thành `ClaimView` trả về `AdministrationApi`.
22. **Mở khóa khung biện pháp bài viết:** `AdministrationApi` trả kết quả về `ModReportCasePage` để làm mới cache và mở khóa `CaseActionPanel`.
23. **Chọn biện pháp xử lý bài viết:** Mod/Admin bấm **Ẩn bài** (vụ thường) hoặc **Giữ bài (gỡ cờ)** / **Ẩn bài** (vụ AI gắn cờ) trên `CaseActionPanel`.
24. **Chuyển lệnh về trang chi tiết:** `CaseActionPanel` gọi `onSelectCommand(kind, preset)` báo loại lệnh lên `ModReportCasePage`.
25. **Mở hộp thoại xác nhận biện pháp:** `ModReportCasePage` mở `CaseDecisionDialog` hiển thị đúng tiêu đề lệnh và ô nhập lý do.
26. **Nhập lý do và xác nhận biện pháp:** Mod/Admin nhập lý do kiểm duyệt và bấm nút xác nhận trên `CaseDecisionDialog`.
27. **Đưa dữ liệu xác nhận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(kind, decision, reason)` lên `ModReportCasePage`.
28. **Gọi hàm nghiệp vụ ẩn bài hoặc xét cờ AI:** `ModReportCasePage` gọi `AdministrationApi.hideContent` hoặc `AdministrationApi.reviewFlagged`.
29. **Đóng gói yêu cầu `POST` biện pháp:** `AdministrationApi` chuyển đường dẫn `/mod/reports/81/content-hide` hoặc `/flag-review` cùng JSON body xuống `SharedApi.apiFetch`.
30. **Gửi lệnh biện pháp sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/81/content-hide` hoặc `/flag-review` tới `Server`.
31. **Nhận kết quả biện pháp đã commit:** `Server` hoàn tất cập nhật `Post.modState`, trừ điểm (nếu ẩn bài) cùng ghi nhật ký và trả `200 OK ContentHideResponse` hoặc `FlagReviewResponse`.
32. **Giải mã kết quả biện pháp:** `SharedApi` chuyển JSON thành `ContentHideView` hoặc `FlagReviewView` trả về `AdministrationApi`.
33. **Cập nhật giao diện sau biện pháp:** `AdministrationApi` trả kết quả về `ModReportCasePage` để đóng hộp thoại, tải lại vụ (vụ vẫn `OPEN`) và hiển thị mục `Đã áp dụng`.
34. **Chọn lệnh kết luận vụ:** Sau khi hoàn tất các biện pháp, Mod/Admin bấm **Kết luận: Có xử lý** (hoặc **Bác bỏ**) trên `CaseActionPanel`.
35. **Chuyển lệnh kết luận về trang:** `CaseActionPanel` gọi `onSelectCommand(CONCLUDE, preset)` lên `ModReportCasePage`.
36. **Mở hộp thoại kết luận vụ:** `ModReportCasePage` mở `CaseDecisionDialog` với hướng kết luận chọn sẵn và dòng tóm tắt các biện pháp đã áp dụng.
37. **Nhập lý do kết luận và xác nhận:** Mod/Admin nhập lý do kết luận vụ và bấm **Kết luận**.
38. **Chuyển dữ liệu kết luận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(CONCLUDE, conclusion, reason)` lên `ModReportCasePage`.
39. **Gọi API kết luận vụ:** `ModReportCasePage` gọi `AdministrationApi.concludeCase(81, conclusion, reason)`.
40. **Đóng gói yêu cầu `POST` kết luận:** `AdministrationApi` chuyển `/mod/reports/81/conclude` cùng `{ conclusion, reason }` xuống `SharedApi.apiFetch`.
41. **Gửi lệnh kết luận sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/81/conclude` tới `Server`.
42. **Nhận kết quả đóng vụ:** `Server` đóng `ReportCase` sang `RESOLVED`, lưu nhật ký, tạo thông báo (kèm `appealLink` cho bài bị ẩn) và trả `200 OK CaseConcludedResponse`.
43. **Giải mã `CaseConcludedView`:** `SharedApi` chuyển JSON thành `CaseConcludedView` trả về `AdministrationApi`.
44. **Chuyển màn hình sang trạng thái đã kết luận:** `AdministrationApi` trả kết quả về `ModReportCasePage` để đóng hộp thoại, làm mới vụ và hiển thị khối kết luận chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Mở chi tiết và nhận xử lý vụ Bài viết (`GET /mod/reports/{caseId}` & `POST /mod/reports/{caseId}/claim`)

Trình bày luồng chuẩn nạp chi tiết vụ Bài viết (gia hạn mốc giữ nếu chính người giữ đang mở) và nhận xử lý nguyên tử (không ghi `ModerationLog` theo `FR-M08-16.07`).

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
    Note over Q: Nạp nội dung bài viết và tổng hợp lịch sử, chỉ số tập trung 90 ngày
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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — mở chi tiết và nhận xử lý vụ Bài viết](diagrams/M08-post-report-server-claim-sequence.svg)](diagrams/M08-post-report-server-claim-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc chi tiết vụ:** `Client` gửi `GET /api/v1/mod/reports/{caseId}` tới `ModReportController` (đã qua bộ lọc bảo mật chung xác nhận vai trò DB `MODERATOR`/`ADMIN`).
2. **Gọi tầng dịch vụ đọc chi tiết:** `ModReportController` gọi `ReportQueueServiceImpl.getDetail(currentUser, caseId)`.
3. **Truy vấn bản ghi `ReportCase`:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)` để nạp hồ sơ vụ báo cáo bài viết.
4. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả thực thể `ReportCase` đã được Hibernate ORM hydrate.
5. **Gia hạn mốc giữ vụ nếu chính người giữ mở xem:** Trong nhánh tùy chọn vụ còn `OPEN` và `currentUser` là người đang giữ hợp lệ trong 30 phút, `ReportQueueServiceImpl` gọi `ReportCase.touchHold(now)` để gia hạn `lastHolderActionAt` (`BR-M08-09`).
6. **Nạp danh sách báo cáo và ảnh bằng chứng:** `ReportQueueServiceImpl` gọi `ReportRepository.findByReportCaseIdWithEvidences(caseId)` để gom mọi báo cáo người dùng và báo cáo AI thuộc vụ.
7. **Nhận danh sách báo cáo:** `ReportRepository` trả `List<Report>` kèm các `ReportEvidence` liên kết.
8. **Tổng hợp và trả `CaseDetailView`:** Sau khi nạp nội dung bài viết theo ngữ cảnh vụ cùng lịch sử và chỉ số tập trung 90 ngày, `ReportQueueServiceImpl` trả `CaseDetailView` về `ModReportController`.
9. **Phản hồi chi tiết vụ `200 OK`:** `ModReportController` trả `200 OK CaseDetailView` cho `Client`.
10. **Tiếp nhận lệnh nhận xử lý vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim` tới `ModReportController`.
11. **Gọi tầng dịch vụ nhận xử lý:** `ModReportController` gọi `ReportQueueServiceImpl.claim(currentUser, caseId)` trong giao dịch `@Transactional`.
12. **Cập nhật quyền giữ nguyên tử có điều kiện:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.claimIfAvailable(caseId, actorId, now, cutoff)` gán `holder_id = actorId` và `last_holder_action_at = now` khi vụ `OPEN` và chưa có người giữ hiệu lực.
13. **Xác nhận cập nhật thành công:** `ReportCaseRepository` trả `updatedRows = 1` (không ghi `ModerationLog` theo `FR-M08-16.07`).
14. **Trả `ClaimResponse` về controller:** `ReportQueueServiceImpl` đóng gói `ClaimResponse(caseId, actorId, now)` trả cho `ModReportController`.
15. **Phản hồi nhận vụ thành công `200 OK`:** `ModReportController` trả `200 OK ClaimResponse` về cho `Client` mở khóa khung biện pháp bài viết.

<!-- sequence-steps:authored:end -->

##### 2. Biện pháp Ẩn bài và Xét bài bị AI gắn cờ (`POST /content-hide` & `POST /flag-review`)

Trình bày luồng chuẩn phía server cho hai biện pháp đặc thù của biến thể Bài viết: **Ẩn bài** (`modState → HIDDEN`, trừ `2` điểm/upvote một lần) và **Xét bài AI gắn cờ** (`KEEP` gỡ cờ về `NORMAL` không trừ điểm, hoặc `HIDE` ẩn bài, trừ điểm và đánh dấu `is_ban_request = true` nếu tác giả đang ở mức `HEAVY`).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant PM as PostModerationService
    participant PR as PostRepository
    participant P as Post
    participant AS as AccountService
    participant UQ as UserQueryService
    participant AU as AuditServiceImpl

    alt Biện pháp Ẩn bài (POST /content-hide)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/content-hide {reason}
        C->>W: hideContent(actor, caseId, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, POST, now)
        Note over CS: Khóa bi quan ReportCase, kiểm giữ 30 phút và touchHold(now)
        CS-->>W: HeldCaseContext(caseId, postId, authorId)
        W->>PM: hidePost(postId, actor.id)
        PM->>PR: findByIdForUpdate(postId)
        PR-->>PM: Post (entity managed)
        PM->>P: hide()
        P-->>PM: deductedPoints (upvoteCount * 2 nếu chưa trừ)
        PM-->>W: PostHideOutcome(postId, authorId, deductedPoints)
        opt deductedPoints > 0
            W->>AS: addPoints(authorId, -deductedPoints)
        end
        W->>AU: moderation(HIDE_CONTENT) hoặc both(ModerationEntry, AdminEntry)
        Note over W: Commit giao dịch nguyên tử (Post, ReportCase, User, logs)
        W-->>C: ContentHideResponse
        C-->>HTTP: 200 OK ContentHideResponse
    else Biện pháp Xét bài AI gắn cờ (POST /flag-review)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}
        C->>W: reviewFlag(actor, caseId, decision, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, POST, now)
        CS-->>W: HeldCaseContext(caseId, postId, authorId)
        alt decision == KEEP (Gỡ cờ AI, giữ bài)
            W->>PM: clearPostFlag(postId, actor.id)
            PM->>PR: findByIdForUpdate(postId)
            PR-->>PM: Post (entity managed)
            PM->>P: clearFlag()
            Note over P: Đặt modState = NORMAL, không trừ điểm (BR-M08-30)
            PM-->>W: PostFlagOutcome(postId, NORMAL)
        else decision == HIDE (Xác nhận vi phạm, ẩn bài)
            W->>PM: hidePost(postId, actor.id)
            PM-->>W: PostHideOutcome(postId, authorId, deductedPoints)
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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — biện pháp ẩn bài và xét bài AI gắn cờ](diagrams/M08-post-report-server-measure-sequence.svg)](diagrams/M08-post-report-server-measure-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhánh Ẩn bài — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/content-hide` kèm `{ reason }` tới `ModerationWorkflowController`.
2. **Gọi workflow ẩn bài:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.hideContent(actor, caseId, reason)` để thực thi trong `TransactionTemplate`.
3. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, POST, now)` khóa bi quan `ReportCase` trước `Post` và gọi `touchHold(now)`.
4. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, postId, authorId)` cho workflow.
5. **Ủy thác ẩn bài sang module `post`:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.hidePost(postId, actor.id)`.
6. **Khóa bi quan bản ghi `Post`:** `PostModerationService` gọi `PostRepository.findByIdForUpdate(postId)` tuần tự hóa thao tác trên bài viết.
7. **Nhận thực thể `Post` managed:** `PostRepository` trả `Post` dưới khóa `PESSIMISTIC_WRITE`.
8. **Thực thi hàm miền `Post.hide()`:** `PostModerationService` gọi `Post.hide()` chuyển `modState = HIDDEN`, đồng thời tính `upvoteCount * 2` và đặt `pointsDeducted = true` nếu chưa từng trừ điểm.
9. **Nhận số điểm cần khấu trừ:** `Post` trả `deductedPoints` về `PostModerationService`.
10. **Trả `PostHideOutcome` về workflow:** `PostModerationService` trả `PostHideOutcome(postId, authorId, deductedPoints)` cho `ModerationWorkflowServiceImpl`.
11. **Khấu trừ điểm tác giả khi `deductedPoints > 0`:** `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` cập nhật `users.total_points` trong cùng giao dịch.
12. **Ghi nhật ký kiểm duyệt và quản trị:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl.moderation(HIDE_CONTENT)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) rồi commit nguyên tử toàn bộ giao dịch.
13. **Trả DTO kết quả ẩn bài về controller:** `ModerationWorkflowServiceImpl` trả `ContentHideResponse` về `ModerationWorkflowController`.
14. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK ContentHideResponse` cho `Client`.
15. **Nhánh Xét bài AI gắn cờ — tiếp nhận yêu cầu:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/flag-review` kèm `{ decision, reason }` tới `ModerationWorkflowController`.
16. **Gọi workflow xét bài gắn cờ:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.reviewFlag(actor, caseId, decision, reason)` trong giao dịch viết.
17. **Khóa vụ và gia hạn mốc giữ:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, POST, now)`.
18. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, postId, authorId)`.
19. **Nhánh `decision == KEEP` — gọi gỡ cờ AI:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.clearPostFlag(postId, actor.id)` để xác nhận bài không vi phạm.
20. **Khóa bi quan bản ghi `Post`:** `PostModerationService` gọi `PostRepository.findByIdForUpdate(postId)`.
21. **Nhận thực thể `Post` managed:** `PostRepository` trả `Post` đang ở trạng thái `FLAGGED`.
22. **Chuyển bài về `NORMAL` không trừ điểm:** `PostModerationService` gọi `Post.clearFlag()` đặt `modState = NORMAL` và giữ nguyên điểm tác giả (`BR-M08-30`).
23. **Trả kết quả gỡ cờ về workflow:** `PostModerationService` trả `PostFlagOutcome(postId, NORMAL)` cho `ModerationWorkflowServiceImpl`.
24. **Nhánh `decision == HIDE` — ẩn bài xác nhận vi phạm:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.hidePost(postId, actor.id)` để khóa `Post`, đặt `HIDDEN` và tính `2` điểm/upvote.
25. **Nhận `PostHideOutcome`:** `PostModerationService` trả `PostHideOutcome(postId, authorId, deductedPoints)`.
26. **Trừ điểm tác giả nếu có:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)`.
27. **Đọc mức cảnh cáo hiện hành của tác giả:** `ModerationWorkflowServiceImpl` gọi `UserQueryService.getRestriction(authorId)` kiểm tra tác giả có đang ở mức `HEAVY` hay không.
28. **Nhận `UserRestrictionView`:** `UserQueryService` trả mức cảnh cáo hiện tại của tác giả.
29. **Đánh dấu yêu cầu ban khi tác giả `HEAVY`:** Nếu `warningLevel == HEAVY`, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.markBanRequest(caseId)` đặt `report_cases.is_ban_request = true`.
30. **Ghi nhật ký và commit giao dịch:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl` lưu `ModerationLog` (và `AdminLog` nếu Admin) rồi commit nguyên tử toàn bộ giao dịch (vụ vẫn `OPEN`).
31. **Trả DTO kết quả xét cờ về controller:** `ModerationWorkflowServiceImpl` trả `FlagReviewResponse` về `ModerationWorkflowController`.
32. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK FlagReviewResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Kết luận vụ Bài viết (`POST /api/v1/mod/reports/{caseId}/conclude`)

Trình bày luồng chuẩn đóng vụ Bài viết, ghi nhật ký `CONCLUDE_CASE`, gửi thông báo chung `REPORT_RESULT` cho người báo cáo người dùng và gửi thông báo chi tiết `POST_HIDDEN` **kèm `appealLink`** cho tác giả khi `ACTION_TAKEN`, rồi đẩy SSE sau commit.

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
        W->>NS: notify(authorId, POST_HIDDEN, detailRefs + appealLink)
    end
    Note over W: Commit giao dịch (ReportCase, logs và notifications)
    loop Từng người nhận vừa tạo thông báo
        W->>SSE: send(recipientId, notification.created, payload)
    end
    W-->>C: CaseConcludedResponse
    C-->>HTTP: 200 OK CaseConcludedResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — kết luận vụ Bài viết](diagrams/M08-post-report-server-conclude-sequence.svg)](diagrams/M08-post-report-server-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận vụ Bài viết:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/conclude` kèm `{ conclusion, reason }` tới `ModerationWorkflowController`.
2. **Gọi tầng điều phối kết luận vụ:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.concludeCase(actor, caseId, conclusion, reason)`; workflow mở giao dịch viết bằng `TransactionTemplate` để tách phần đẩy SSE ra sau khi commit.
3. **Ủy thác nghiệp vụ đóng vụ:** Trong giao dịch, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.conclude(actor, caseId, conclusion, reason)`.
4. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)` để tuần tự hóa lệnh đóng vụ.
5. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đang chịu khóa `PESSIMISTIC_WRITE`.
6. **Chuyển trạng thái vụ sang `RESOLVED`:** `CaseResolutionServiceImpl` gọi `ReportCase.conclude(conclusion, reason, actorId, now)` lưu kết luận, lý do, người/thời điểm kết luận và giải phóng `holderId`.
7. **Ghi nhật ký kết luận vụ:** `CaseResolutionServiceImpl` gọi `AuditServiceImpl.moderation(CONCLUDE_CASE)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
8. **Truy vấn danh sách người báo cáo người dùng:** `CaseResolutionServiceImpl` gọi `ReportRepository.findHumanReporterIdsByCaseId(caseId)` để loại trừ báo cáo AI (`is_ai_created = true`).
9. **Nhận danh sách `humanReporterIds`:** `ReportRepository` trả danh sách mã tài khoản người báo cáo hợp lệ.
10. **Trả gói kết quả đóng vụ về workflow:** `CaseResolutionServiceImpl` trả `CaseConcludedOutcome(caseView, humanReporterIds, authorId)` cho `ModerationWorkflowServiceImpl`.
11. **Tạo thông báo chung cho từng người báo cáo:** Với mỗi người báo cáo là người dùng, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(reporterId, REPORT_RESULT, genericRefs)` chỉ nêu kết quả chung, không lộ mức xử lý (`BR-M08-12`).
12. **Tạo thông báo chi tiết cho tác giả khi `ACTION_TAKEN`:** Khi kết luận là `ACTION_TAKEN`, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(authorId, POST_HIDDEN, detailRefs + appealLink)` có đính kèm đường dẫn khiếu nại M09 (`BR-M08-13`) và ẩn hoàn toàn thông tin người báo cáo (`BR-M08-14`). Sau đó giao dịch commit nguyên tử toàn bộ `ReportCase`, logs và notifications.
13. **Đẩy SSE thời gian thực sau commit:** Ngoài giao dịch DB, với từng người nhận vừa có thông báo mới, `ModerationWorkflowServiceImpl` gọi `SseService.send(recipientId, notification.created, payload)` để cập nhật chuông thông báo tức thời.
14. **Trả `CaseConcludedResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả đóng vụ cho `ModerationWorkflowController`.
15. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK CaseConcludedResponse` về cho `Client` chuyển giao diện sang trạng thái chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->
