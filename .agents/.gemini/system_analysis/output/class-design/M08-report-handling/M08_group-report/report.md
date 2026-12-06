<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự biến thể M08_group-report — Xử lý báo cáo vi phạm đối với Nhóm; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.8. M08 — Xử lý báo cáo vi phạm (Biến thể Nhóm)

- **Tác nhân:** `ACT-008` (Mod — quyền điều phối kiểm duyệt) và `ACT-007` (Admin kế thừa quyền Mod, ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị từ chối ở cả guard giao diện và cổng bảo mật API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`), lọc theo đối tượng **Nhóm** (`targetType = GROUP`), mở trang **Chi tiết vụ báo cáo** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý** (`claim`), áp dụng biện pháp đặc thù cho nhóm qua hộp thoại xác nhận (`SCR-M08-04`) gồm **Khóa nhóm** (`POST /group-moderation` với `action = LOCK`) hoặc **Ẩn nhóm** (`action = HIDE`), cùng cảnh cáo/ban Owner hoặc người báo cáo ác ý nếu cần, rồi gửi lệnh **Kết luận vụ** (`POST /conclude`). Endpoint kiểm duyệt nhóm luôn hoạt động kể cả khi cờ tính năng `GROUP_ENABLED` đang tắt (`ARCH-001` §5.5).
- **Kết quả nghiệp vụ:** Mỗi biện pháp commit nguyên tử độc lập khi vụ còn `OPEN` và đang do staff giữ; **Khóa nhóm** chuyển `Group.modState` từ `NORMAL` sang `LOCKED` (áp `D-LOCK`, vẫn đọc được, có thể mở khóa tại quản lý nhóm M11), còn **Ẩn nhóm** chuyển `Group.modState` từ `NORMAL` hoặc `LOCKED` sang `HIDDEN` (**bất khả nghịch**, không có thao tác bỏ ẩn); khi kết luận `ACTION_TAKEN`, người báo cáo nhận `REPORT_RESULT` chung (`BR-M08-12`) và Owner nhận `REPORT_RESULT` chi tiết với **`appealLink = null`** (`BR-M08-13`), ẩn thông tin người báo cáo (`BR-M08-14`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), đặc tả use case [US-M08 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M08.md), kịch bản [SC-M08 (Đang soạn)](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Phần dùng chung M08 (`M08_common/detail.md`)](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể Nhóm theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#2-biểu-đồ-lớp-thiết-kế) và [`M08_common/detail.md`](../M08_common/detail.md#6-sơ-đồ-phân-tích-và-thiết-kế-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể Nhóm được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`, `SCR-M08-02`): lọc hàng chờ theo `Đối tượng = Nhóm`, hiển thị điểm ưu tiên, trạng thái giữ vụ và điều hướng sang chi tiết vụ.
  - `ModReportCasePage` (`/mod/reports/:id`, `SCR-M08-03`): nạp hồ sơ nhóm (`NORMAL` / `LOCKED` / `HIDDEN` / `DELETED`), thông tin Owner hiện tại, điều phối nhận xử lý (`handleClaim`), biện pháp nhóm và kết luận vụ.
  - `CaseActionPanel`: hiển thị nhóm nút `Khóa nhóm`, `Ẩn nhóm`, `Cảnh cáo Owner`, `Ban Owner`, `Cảnh cáo người báo cáo ác ý` cùng hai nút kết luận vụ.
  - `CaseDecisionDialog` (`SCR-M08-04`): hộp thoại xác nhận cho Khóa nhóm (ghi chú hiệu lực `D-LOCK`), Ẩn nhóm (cảnh báo bất khả nghịch) và Kết luận vụ.
- **Tầng gọi API (`API`):**
  - `AdministrationApi`: cung cấp `getReportCases`, `getReportCase`, `claimCase`, `moderateGroup` và `concludeCase`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gắn xác thực và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `CaseRowView`, `CaseDetailView`, `ClaimView`, `GroupModerationView` và `CaseConcludedView`.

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
            +handleSubmitDialog(kind: CaseCommandKind, action: string, reason: string) void
        }

        class CaseActionPanel {
            +groupModState: GroupModState
            +ownerId: number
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
            +moderateGroup(caseId: number, action: GroupModAction, reason: string) Promise~GroupModerationView~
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
            +holdState: CaseHoldState
        }

        class CaseDetailView {
            +id: number
            +groupId: number
            +ownerId: number
            +groupModState: GroupModState
            +holdState: CaseHoldState
            +appliedMeasures: string[]
        }

        class ClaimView {
            +caseId: number
            +holderId: number
            +lastHolderActionAt: string
        }

        class GroupModerationView {
            +caseId: number
            +groupId: number
            +action: GroupModAction
            +modState: GroupModState
            +appliedAt: string
        }

        class CaseConcludedView {
            +caseId: number
            +status: ReportCaseStatus
            +conclusion: ReportConclusion
            +concludedAt: string
        }
    }

    ModReportsPage ..> ModReportCasePage : điều hướng tới chi tiết vụ
    ModReportsPage ..> AdministrationApi : đọc hàng chờ vụ Nhóm
    ModReportsPage o-- CaseRowView : hiển thị bảng hàng chờ
    ModReportCasePage *-- CaseActionPanel : hiển thị khung biện pháp nhóm
    ModReportCasePage *-- CaseDecisionDialog : mở khi xác nhận lệnh
    ModReportCasePage ..> AdministrationApi : đọc chi tiết, nhận vụ và gửi lệnh
    ModReportCasePage o-- CaseDetailView : hiển thị hồ sơ nhóm và Owner
    AdministrationApi ..> SharedApi : gửi HTTP qua apiFetch
    AdministrationApi ..> CaseRowView : trả danh sách hàng chờ
    AdministrationApi ..> CaseDetailView : trả chi tiết vụ
    AdministrationApi ..> ClaimView : trả kết quả nhận vụ
    AdministrationApi ..> GroupModerationView : trả kết quả khóa hoặc ẩn nhóm
    AdministrationApi ..> CaseConcludedView : trả kết quả kết luận vụ
```

[![Biểu đồ lớp phía client — M08 biến thể Nhóm](diagrams/M08-group-report-client-classes.svg)](diagrams/M08-group-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController` (`/api/v1/mod/reports`): tiếp nhận đọc hàng chờ (`listQueue`), đọc chi tiết vụ (`getDetail`) và nhận xử lý (`claim`).
  - `ModerationWorkflowController` (`/api/v1/mod/reports/{caseId}/...`): tiếp nhận lệnh **Khóa nhóm / Ẩn nhóm** (`moderateGroup`, bỏ qua cờ `GROUP_ENABLED`) và **Kết luận vụ** (`conclude`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueService` / `ReportQueueServiceImpl`: nạp hàng chờ `OPEN`, chi tiết vụ nhóm (kèm thông tin Owner) và nhận xử lý nguyên tử.
  - `ModerationWorkflowService` / `ModerationWorkflowServiceImpl`: điều phối xuyên module qua `TransactionTemplate` và đẩy SSE sau commit.
  - `CaseResolutionService` / `CaseResolutionServiceImpl`: khóa bi quan `ReportCase`, kiểm quyền giữ 30 phút và đóng vụ `conclude`.
  - `GroupService`: sở hữu máy trạng thái `Group.modState` (`NORMAL → LOCKED` qua `lock()`, `NORMAL/LOCKED → HIDDEN` bất khả nghịch qua `hide()`), vận hành không phụ thuộc cờ `GROUP_ENABLED`.
  - `AuditService` / `AuditServiceImpl`: ghi `ModerationLog` (`LOCK_GROUP` / `HIDE_GROUP` / `CONCLUDE_CASE`) và đồng thời `AdminLog` khi Admin thực hiện.
  - `NotificationService` và `SseService`: lưu thông báo kết luận vụ (`REPORT_RESULT` cho người báo cáo và cho Owner với `appealLink = null`) rồi đẩy SSE sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `ReportCaseRepository`, `ReportRepository`, `GroupRepository`, `ModerationLogRepository` và `AdminLogRepository`.
- **Tầng thực thể (`Entities`):**
  - `ReportCase`, `Report`, `Group`, `ModerationLog` và `AdminLog`.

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
            +moderateGroup(caseId: long, request: GroupModerationRequest) GroupModerationResponse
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
            +moderateGroup(actor: CurrentUser, caseId: long, action: GroupModAction, reason: String) GroupModerationResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class ModerationWorkflowServiceImpl {
            -caseResolutionService: CaseResolutionService
            -groupService: GroupService
            -auditService: AuditService
            -notificationService: NotificationService
            -sseService: SseService
            +moderateGroup(actor: CurrentUser, caseId: long, action: GroupModAction, reason: String) GroupModerationResponse
            +concludeCase(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedResponse
        }

        class CaseResolutionService {
            <<interface>>
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, expectedType: ReportTargetType, now: Instant) HeldCaseContext
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class CaseResolutionServiceImpl {
            -reportCaseRepository: ReportCaseRepository
            -reportRepository: ReportRepository
            -auditService: AuditService
            +lockAndVerifyHeld(actor: CurrentUser, caseId: long, expectedType: ReportTargetType, now: Instant) HeldCaseContext
            +conclude(actor: CurrentUser, caseId: long, conclusion: ReportConclusion, reason: String) CaseConcludedOutcome
        }

        class GroupService {
            -groupRepository: GroupRepository
            +applyModeration(groupId: long, action: GroupModAction, actorId: long) GroupModerationOutcome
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

        class GroupRepository {
            <<interface>>
            +findByIdForUpdate(groupId: Long) Optional~Group~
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
            -groupId: Long
            -status: ReportCaseStatus
            -holderId: Long
            -lastHolderActionAt: Instant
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

        class Group {
            -id: Long
            -name: String
            -ownerId: Long
            -modState: GroupModState
            +lock() void
            +hide() void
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
    ModerationWorkflowController --> ModerationWorkflowService : gọi kiểm duyệt nhóm và kết luận
    ReportQueueService <|.. ReportQueueServiceImpl
    ModerationWorkflowService <|.. ModerationWorkflowServiceImpl
    CaseResolutionService <|.. CaseResolutionServiceImpl
    AuditService <|.. AuditServiceImpl
    ReportQueueServiceImpl --> ReportCaseRepository : truy vấn và claim vụ
    ReportQueueServiceImpl --> ReportRepository : đọc danh sách báo cáo
    ModerationWorkflowServiceImpl --> CaseResolutionService : khóa vụ và đóng vụ
    ModerationWorkflowServiceImpl --> GroupService : khóa hoặc ẩn nhóm
    ModerationWorkflowServiceImpl --> AuditService : ghi nhật ký
    ModerationWorkflowServiceImpl --> NotificationService : lưu thông báo kết luận
    ModerationWorkflowServiceImpl --> SseService : đẩy SSE sau commit
    CaseResolutionServiceImpl --> ReportCaseRepository : khóa bi quan ReportCase
    CaseResolutionServiceImpl --> ReportRepository : tìm người báo cáo người dùng
    CaseResolutionServiceImpl --> AuditService : ghi nhật ký kết luận
    GroupService --> GroupRepository : khóa bi quan Group
    AuditServiceImpl --> ModerationLogRepository : lưu log kiểm duyệt
    AuditServiceImpl --> AdminLogRepository : lưu log quản trị
    ReportCaseRepository ..> ReportCase : quản lý
    ReportRepository ..> Report : truy vấn
    GroupRepository ..> Group : quản lý
    ModerationLogRepository ..> ModerationLog : lưu trữ
    AdminLogRepository ..> AdminLog : lưu trữ
    ReportCase "1" o-- "1..*" Report : R-M08-01
    ReportCase "0..*" o-- "0..1" Group : R-M08-07
    ReportCase "0..1" o-- "0..*" ModerationLog : R-M08-25
    ReportCase "0..1" o-- "0..*" AdminLog : R-M10-10
```

[![Biểu đồ lớp phía server — M08 biến thể Nhóm](diagrams/M08-group-report-server-classes.svg)](diagrams/M08-group-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Thứ tự khóa bi quan cố định `ReportCase` → `Group` để tránh deadlock; `Group.hide()` là bất khả nghịch (`NORMAL`/`LOCKED` → `HIDDEN`, không có thao tác bỏ ẩn); `Group.lock()` chỉ hợp lệ từ `NORMAL → LOCKED` và áp `D-LOCK`; kiểm duyệt nhóm bỏ qua cờ `GROUP_ENABLED` (`ARCH-001` §5.5); thông báo kết luận cho Owner khi `ACTION_TAKEN` luôn có `appealLink = null` (`BR-M08-13`).
- **Đề xuất thiết kế đã ghi nhận:** Cô lập cấu hình kiểm tra phạm vi vụ nhóm thuộc chính staff / Mod khác (`GAP-SC-M08-004`) trong tầng kiểm tra quyền để dễ chốt đồng bộ giữa SC và ARCH; sử dụng `TransactionTemplate` trong `ModerationWorkflowServiceImpl` để đẩy SSE sau commit.
- **Phụ thuộc DB/CD và điểm mở còn chờ chốt:** `DEP-DB-M08-v0.5` cần bổ sung chỉ mục duy nhất một phần cho `report_cases` theo `group_id WHERE status = 'OPEN'`; `GAP-SC-M08-006` cần chốt mốc ràng buộc Owner nhận thông báo kết luận khi Owner bị ban trong cùng vụ và M11 chuyển Owner ngay.

### 5.8.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.8.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, làm mới token `401 TOKEN_EXPIRED`, tự nhả 30 phút (`409 CASE_NOT_HELD`), xung đột chuyển trạng thái nhóm (`409 CONFLICT` khi đã `HIDDEN` / `LOCKED` / `DELETED`), rollback và ma trận kiểm chứng được đặc tả chi tiết trong [`detail.md`](detail.md#5-biểu-đồ-tuần-tự-chi-tiết) và [`M08_common/detail.md`](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung).

#### Phía client

Trình bày luồng chuẩn trọn hành trình phía client của biến thể Nhóm: lọc hàng chờ nhóm tại `/mod/reports`, mở chi tiết vụ `/mod/reports/:id`, bấm **Nhận xử lý**, mở `CaseDecisionDialog` gửi lệnh **Khóa nhóm** hoặc **Ẩn nhóm**, rồi mở hộp thoại **Kết luận vụ** và chuyển sang trạng thái chỉ đọc `concluded`.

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

    M->>Q: Mở /mod/reports và chọn lọc Đối tượng = Nhóm
    Q->>A: getReportCases(GROUP, source, page)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=GROUP&page=1
    S-->>H: 200 OK PageResponse(CaseRowView)
    H-->>A: CaseRowView[]
    A-->>Q: danh sách vụ Nhóm đang OPEN
    M->>Q: Bấm dòng vụ K97
    Q->>P: Điều hướng tới /mod/reports/97
    P->>A: getReportCase(97)
    A->>H: apiFetch('/mod/reports/97', GET)
    H->>S: GET /api/v1/mod/reports/97
    S-->>H: 200 OK CaseDetailView
    H-->>A: CaseDetailView
    A-->>P: hồ sơ nhóm, thông tin Owner và trạng thái UNHELD
    M->>P: Bấm nút Nhận xử lý
    P->>A: claimCase(97)
    A->>H: apiFetch('/mod/reports/97/claim', POST)
    H->>S: POST /api/v1/mod/reports/97/claim
    S-->>H: 200 OK ClaimResponse
    H-->>A: ClaimView
    A-->>P: xác nhận giữ vụ (mở khóa CaseActionPanel)
    M->>AP: Chọn Khóa nhóm hoặc Ẩn nhóm
    AP->>P: onSelectCommand(GROUP_MOD, action)
    P->>D: Mở CaseDecisionDialog(GROUP_MOD, action)
    M->>D: Nhập lý do và bấm xác nhận
    D->>P: handleSubmitDialog(GROUP_MOD, action, reason)
    P->>A: moderateGroup(97, action, reason)
    A->>H: apiFetch('/mod/reports/97/group-moderation', POST, body)
    H->>S: POST /api/v1/mod/reports/97/group-moderation
    S-->>H: 200 OK GroupModerationResponse
    H-->>A: GroupModerationView
    A-->>P: kết quả kiểm duyệt nhóm (đóng hộp thoại, cập nhật Đã áp dụng)
    M->>AP: Chọn Kết luận: Có xử lý (hoặc Bác bỏ)
    AP->>P: onSelectCommand(CONCLUDE, preset)
    P->>D: Mở CaseDecisionDialog(CONCLUDE, preset)
    M->>D: Nhập lý do kết luận và bấm Kết luận
    D->>P: handleSubmitDialog(CONCLUDE, conclusion, reason)
    P->>A: concludeCase(97, conclusion, reason)
    A->>H: apiFetch('/mod/reports/97/conclude', POST, body)
    H->>S: POST /api/v1/mod/reports/97/conclude
    S-->>H: 200 OK CaseConcludedResponse
    H-->>A: CaseConcludedView
    A-->>P: kết quả đóng vụ (chuyển màn hình sang chỉ đọc concluded)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M08 biến thể Nhóm](diagrams/M08-group-report-client-sequence.svg)](diagrams/M08-group-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở hàng chờ và lọc Nhóm:** Mod hoặc Admin truy cập `/mod/reports` và chọn bộ lọc `Đối tượng = Nhóm` để xem các vụ báo cáo nhóm đang mở.
2. **Yêu cầu tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(GROUP, source, page)` lấy danh sách vụ xếp ưu tiên giảm dần.
3. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ lọc xuống `SharedApi.apiFetch`.
4. **Gửi request đọc hàng chờ sang máy chủ:** `SharedApi` gắn header xác thực và gửi `GET /api/v1/mod/reports?targetType=GROUP&page=1` tới `Server`.
5. **Nhận phản hồi hàng chờ:** `Server` trả `200 OK PageResponse(CaseRowView)` gồm mã vụ, tên nhóm, ưu tiên và trạng thái giữ vụ.
6. **Giải mã danh sách dòng vụ:** `SharedApi` chuyển JSON thành `CaseRowView[]` trả về `AdministrationApi`.
7. **Hiển thị bảng hàng chờ Nhóm:** `AdministrationApi` trả dữ liệu cho `ModReportsPage` render bảng.
8. **Chọn một vụ để điều tra:** Mod/Admin bấm vào dòng vụ `K97`.
9. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` chuyển sang `/mod/reports/97`, mở `ModReportCasePage`.
10. **Gọi API nạp chi tiết vụ:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(97)`.
11. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/97', GET)`.
12. **Gửi request đọc chi tiết sang máy chủ:** `SharedApi` phát `GET /api/v1/mod/reports/97` tới `Server`.
13. **Nhận dữ liệu chi tiết vụ:** `Server` trả `200 OK CaseDetailView` gồm hồ sơ nhóm, số thành viên, trạng thái hiện tại, thông tin Owner, bảng báo cáo và `holdState = UNHELD`.
14. **Giải mã `CaseDetailView`:** `SharedApi` parse JSON trả về `AdministrationApi`.
15. **Hiển thị màn hình điều tra:** `AdministrationApi` trả dữ liệu cho `ModReportCasePage` hiển thị hồ sơ nhóm và nút **Nhận xử lý** đang bật.
16. **Bấm Nhận xử lý vụ:** Mod/Admin bấm nút **Nhận xử lý** để giành quyền xử lý vụ `K97`.
17. **Gọi API nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(97)`.
18. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/97/claim', POST)`.
19. **Gửi request nhận vụ lên máy chủ:** `SharedApi` gửi `POST /api/v1/mod/reports/97/claim` tới `Server`.
20. **Nhận xác nhận giữ vụ:** `Server` cập nhật quyền giữ nguyên tử và trả `200 OK ClaimResponse`.
21. **Giải mã `ClaimView`:** `SharedApi` chuyển JSON thành `ClaimView` trả về `AdministrationApi`.
22. **Mở khóa khung biện pháp nhóm:** `AdministrationApi` trả kết quả về `ModReportCasePage` làm mới cache và mở `CaseActionPanel`.
23. **Chọn biện pháp xử lý nhóm:** Mod/Admin bấm **Khóa nhóm** hoặc **Ẩn nhóm** trên `CaseActionPanel`.
24. **Chuyển lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onSelectCommand(GROUP_MOD, action)` báo về `ModReportCasePage`.
25. **Mở hộp thoại xác nhận biện pháp nhóm:** `ModReportCasePage` mở `CaseDecisionDialog` hiển thị ghi chú `D-LOCK` (với Khóa nhóm) hoặc cảnh báo bất khả nghịch (với Ẩn nhóm) và ô nhập lý do.
26. **Nhập lý do và xác nhận:** Mod/Admin nhập lý do và bấm nút xác nhận trên `CaseDecisionDialog`.
27. **Đưa dữ liệu xác nhận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(GROUP_MOD, action, reason)` lên `ModReportCasePage`.
28. **Gọi hàm nghiệp vụ khóa/ẩn nhóm:** `ModReportCasePage` gọi `AdministrationApi.moderateGroup(97, action, reason)`.
29. **Đóng gói yêu cầu `POST` kiểm duyệt nhóm:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/97/group-moderation', POST, body)`.
30. **Gửi lệnh kiểm duyệt nhóm sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/97/group-moderation` tới `Server`.
31. **Nhận kết quả kiểm duyệt nhóm đã commit:** `Server` hoàn tất chuyển `Group.modState` (`LOCKED` hoặc `HIDDEN`) cùng ghi nhật ký và trả `200 OK GroupModerationResponse`.
32. **Giải mã `GroupModerationView`:** `SharedApi` chuyển JSON thành `GroupModerationView` trả về `AdministrationApi`.
33. **Cập nhật giao diện sau biện pháp nhóm:** `AdministrationApi` trả kết quả về `ModReportCasePage` đóng hộp thoại, làm mới vụ (vụ vẫn `OPEN`) và hiển thị mục `Đã áp dụng`.
34. **Chọn lệnh kết luận vụ:** Mod/Admin bấm **Kết luận: Có xử lý** (hoặc **Bác bỏ**) trên `CaseActionPanel`.
35. **Chuyển lệnh kết luận về trang:** `CaseActionPanel` gọi `onSelectCommand(CONCLUDE, preset)` lên `ModReportCasePage`.
36. **Mở hộp thoại kết luận vụ:** `ModReportCasePage` mở `CaseDecisionDialog` với hướng kết luận chọn sẵn và tóm tắt biện pháp đã áp dụng.
37. **Nhập lý do kết luận và xác nhận:** Mod/Admin nhập lý do kết luận vụ và bấm **Kết luận**.
38. **Chuyển dữ liệu kết luận về trang:** `CaseDecisionDialog` gọi `handleSubmitDialog(CONCLUDE, conclusion, reason)` lên `ModReportCasePage`.
39. **Gọi API kết luận vụ:** `ModReportCasePage` gọi `AdministrationApi.concludeCase(97, conclusion, reason)`.
40. **Đóng gói yêu cầu `POST` kết luận:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/97/conclude', POST, body)`.
41. **Gửi lệnh kết luận sang máy chủ:** `SharedApi` phát `POST /api/v1/mod/reports/97/conclude` tới `Server`.
42. **Nhận kết quả đóng vụ:** `Server` đóng `ReportCase` sang `RESOLVED`, ghi nhật ký, tạo thông báo (`REPORT_RESULT` cho người báo cáo và cho Owner với `appealLink = null`) và trả `200 OK CaseConcludedResponse`.
43. **Giải mã `CaseConcludedView`:** `SharedApi` chuyển JSON thành `CaseConcludedView` trả về `AdministrationApi`.
44. **Chuyển màn hình sang trạng thái đã kết luận:** `AdministrationApi` trả kết quả về `ModReportCasePage` đóng hộp thoại và hiển thị khối kết luận chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Mở chi tiết và nhận xử lý vụ Nhóm (`GET /mod/reports/{caseId}` & `POST /mod/reports/{caseId}/claim`)

Trình bày luồng chuẩn nạp chi tiết vụ Nhóm (kèm thông tin nhóm, Owner và báo cáo/bằng chứng) và nhận xử lý nguyên tử (không ghi `ModerationLog`).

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
    Note over Q: Nạp hồ sơ nhóm, thông tin Owner và chỉ số tập trung 90 ngày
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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — mở chi tiết và nhận xử lý vụ Nhóm](diagrams/M08-group-report-server-claim-sequence.svg)](diagrams/M08-group-report-server-claim-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc chi tiết vụ Nhóm:** `Client` gửi `GET /api/v1/mod/reports/{caseId}` tới `ModReportController`.
2. **Gọi tầng dịch vụ đọc chi tiết:** `ModReportController` gọi `ReportQueueServiceImpl.getDetail(currentUser, caseId)`.
3. **Truy vấn bản ghi `ReportCase`:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)`.
4. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đã hydrate thông tin giữ vụ và `groupId`.
5. **Gia hạn mốc giữ vụ có điều kiện:** Khi vụ còn `OPEN` và chính người giữ mở xem trong hạn 30 phút, `ReportQueueServiceImpl` gọi `ReportCase.touchHold(now)` (`BR-M08-09`).
6. **Nạp danh sách báo cáo và ảnh bằng chứng:** `ReportQueueServiceImpl` gọi `ReportRepository.findByReportCaseIdWithEvidences(caseId)`.
7. **Nhận danh sách báo cáo:** `ReportRepository` trả `List<Report>` kèm ảnh bằng chứng liên kết.
8. **Tổng hợp và trả `CaseDetailView`:** Sau khi nạp hồ sơ nhóm, thông tin Owner và chỉ số tập trung 90 ngày, `ReportQueueServiceImpl` trả `CaseDetailView` về `ModReportController`.
9. **Phản hồi chi tiết vụ `200 OK`:** `ModReportController` trả `200 OK CaseDetailView` cho `Client`.
10. **Tiếp nhận lệnh nhận xử lý vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/claim` tới `ModReportController`.
11. **Gọi tầng dịch vụ nhận xử lý:** `ModReportController` gọi `ReportQueueServiceImpl.claim(currentUser, caseId)` trong `@Transactional`.
12. **Cập nhật quyền giữ nguyên tử có điều kiện:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.claimIfAvailable(caseId, actorId, now, cutoff)` gán `holder_id` và `last_holder_action_at`.
13. **Xác nhận cập nhật thành công:** `ReportCaseRepository` trả `updatedRows = 1` (không ghi `ModerationLog`).
14. **Trả `ClaimResponse` về controller:** `ReportQueueServiceImpl` đóng gói `ClaimResponse(caseId, actorId, now)` trả cho `ModReportController`.
15. **Phản hồi nhận vụ thành công `200 OK`:** `ModReportController` trả `200 OK ClaimResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Biện pháp Khóa nhóm và Ẩn nhóm (`POST /api/v1/mod/reports/{caseId}/group-moderation`)

Trình bày luồng chuẩn phía server cho hai biện pháp nhóm (**Khóa nhóm** `NORMAL → LOCKED` áp `D-LOCK` và **Ẩn nhóm** `NORMAL/LOCKED → HIDDEN` bất khả nghịch), bỏ qua cờ tính năng `GROUP_ENABLED` (`ARCH-001` §5.5).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant GS as GroupService
    participant GR as GroupRepository
    participant G as Group
    participant AU as AuditServiceImpl

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/group-moderation {action, reason}
    Note over C: Bỏ qua cờ tính năng GROUP_ENABLED để kiểm duyệt luôn hoạt động
    C->>W: moderateGroup(actor, caseId, action, reason)
    W->>CS: lockAndVerifyHeld(actor, caseId, GROUP, now)
    Note over CS: Khóa bi quan ReportCase, kiểm giữ 30 phút và touchHold(now)
    CS-->>W: HeldCaseContext(caseId, groupId, ownerId)
    W->>GS: applyModeration(groupId, action, actor.id)
    GS->>GR: findByIdForUpdate(groupId)
    GR-->>GS: Group (entity managed)
    alt action == LOCK (NORMAL -> LOCKED, áp D-LOCK)
        GS->>G: lock()
    else action == HIDE (NORMAL/LOCKED -> HIDDEN, bất khả nghịch)
        GS->>G: hide()
    end
    GS-->>W: GroupModerationOutcome(groupId, action, modStateAfter)
    W->>AU: moderation(HIDE_GROUP/LOCK_GROUP) hoặc both(ModerationEntry, AdminEntry)
    Note over W: Commit giao dịch nguyên tử (Group, ReportCase, logs — vụ vẫn OPEN)
    W-->>C: GroupModerationResponse
    C-->>HTTP: 200 OK GroupModerationResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — biện pháp khóa nhóm và ẩn nhóm](diagrams/M08-group-report-server-measure-sequence.svg)](diagrams/M08-group-report-server-measure-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kiểm duyệt nhóm:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/group-moderation` kèm `{ action, reason }` (`LOCK` hoặc `HIDE`) tới `ModerationWorkflowController`; endpoint này bỏ qua cờ tính năng `GROUP_ENABLED` để kiểm duyệt luôn vận hành (`ARCH-001` §5.5).
2. **Gọi workflow kiểm duyệt nhóm:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.moderateGroup(actor, caseId, action, reason)` để thực thi qua `TransactionTemplate`.
3. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, GROUP, now)` khóa bi quan `ReportCase` trước `Group` và gia hạn `touchHold(now)`.
4. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, groupId, ownerId)`.
5. **Ủy thác đổi trạng thái nhóm sang module `group`:** `ModerationWorkflowServiceImpl` gọi `GroupService.applyModeration(groupId, action, actor.id)` tuân thủ ranh giới tầng `ARCH-001` §5.2.
6. **Khóa bi quan bản ghi `Group`:** `GroupService` gọi `GroupRepository.findByIdForUpdate(groupId)` tuần tự hóa mọi lệnh kiểm duyệt trên cùng nhóm.
7. **Nhận thực thể `Group` managed:** `GroupRepository` trả `Group` đang chịu khóa `PESSIMISTIC_WRITE`.
8. **Nhánh `action == LOCK` — khóa nhóm áp `D-LOCK`:** `GroupService` gọi `Group.lock()` chuyển `modState` từ `NORMAL` sang `LOCKED` (vẫn đọc được, khóa đăng bài/tham gia mới, mở khóa tại M11).
9. **Nhánh `action == HIDE` — ẩn nhóm bất khả nghịch:** `GroupService` gọi `Group.hide()` chuyển `modState` từ `NORMAL` hoặc `LOCKED` sang `HIDDEN` (không có thao tác bỏ ẩn).
10. **Trả kết quả kiểm duyệt nhóm về workflow:** `GroupService` trả `GroupModerationOutcome(groupId, action, modStateAfter)` cho `ModerationWorkflowServiceImpl`.
11. **Ghi nhật ký và commit giao dịch:** `ModerationWorkflowServiceImpl` gọi `AuditServiceImpl.moderation(HIDE_GROUP/LOCK_GROUP)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) rồi commit nguyên tử `Group.modState`, `ReportCase.lastHolderActionAt` và log (vụ vẫn `OPEN`).
12. **Trả `GroupModerationResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả kiểm duyệt nhóm cho `ModerationWorkflowController`.
13. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK GroupModerationResponse` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Kết luận vụ Nhóm (`POST /api/v1/mod/reports/{caseId}/conclude`)

Trình bày luồng chuẩn đóng vụ Nhóm, ghi nhật ký `CONCLUDE_CASE`, gửi `REPORT_RESULT` chung cho người báo cáo và gửi `REPORT_RESULT` chi tiết tới Owner với **`appealLink = null`** (`BR-M08-13`) khi `ACTION_TAKEN`, rồi đẩy SSE sau commit.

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
    CS-->>W: CaseConcludedOutcome(caseView, humanReporterIds, ownerId)
    loop Từng người báo cáo là người dùng
        W->>NS: notify(reporterId, REPORT_RESULT, genericRefs)
    end
    opt conclusion == ACTION_TAKEN
        W->>NS: notify(ownerId, REPORT_RESULT, detailRefs, appealLink=null)
    end
    Note over W: Commit giao dịch (ReportCase, logs và notifications)
    loop Từng người nhận vừa tạo thông báo
        W->>SSE: send(recipientId, notification.created, payload)
    end
    W-->>C: CaseConcludedResponse
    C-->>HTTP: 200 OK CaseConcludedResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — kết luận vụ Nhóm](diagrams/M08-group-report-server-conclude-sequence.svg)](diagrams/M08-group-report-server-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận vụ Nhóm:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/conclude` kèm `{ conclusion, reason }` tới `ModerationWorkflowController`.
2. **Gọi tầng điều phối kết luận vụ:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.concludeCase(actor, caseId, conclusion, reason)`; workflow mở giao dịch viết qua `TransactionTemplate`.
3. **Ủy thác nghiệp vụ đóng vụ:** Trong giao dịch, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.conclude(actor, caseId, conclusion, reason)`.
4. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)`.
5. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `ReportCase` đang chịu khóa `PESSIMISTIC_WRITE`.
6. **Chuyển trạng thái vụ sang `RESOLVED`:** `CaseResolutionServiceImpl` gọi `ReportCase.conclude(conclusion, reason, actorId, now)` lưu kết luận, lý do, người/thời điểm kết luận và giải phóng `holderId`.
7. **Ghi nhật ký kết luận vụ:** `CaseResolutionServiceImpl` gọi `AuditServiceImpl.moderation(CONCLUDE_CASE)` (Mod) hoặc `both(ModerationEntry, AdminEntry)` (Admin) trong cùng giao dịch.
8. **Truy vấn danh sách người báo cáo người dùng:** `CaseResolutionServiceImpl` gọi `ReportRepository.findHumanReporterIdsByCaseId(caseId)` để loại trừ báo cáo AI.
9. **Nhận danh sách `humanReporterIds`:** `ReportRepository` trả danh sách mã người báo cáo hợp lệ.
10. **Trả gói kết quả đóng vụ về workflow:** `CaseResolutionServiceImpl` trả `CaseConcludedOutcome(caseView, humanReporterIds, ownerId)` cho `ModerationWorkflowServiceImpl`.
11. **Tạo thông báo chung cho từng người báo cáo:** Với mỗi người báo cáo là người dùng, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(reporterId, REPORT_RESULT, genericRefs)` chỉ nêu kết quả chung (`BR-M08-12`).
12. **Tạo thông báo chi tiết cho Owner khi `ACTION_TAKEN`:** Khi kết luận là `ACTION_TAKEN`, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(ownerId, REPORT_RESULT, detailRefs, appealLink=null)` — không đính kèm đường dẫn khiếu nại cho biện pháp nhóm (`BR-M08-13`) và ẩn thông tin người báo cáo (`BR-M08-14`). Sau đó giao dịch commit nguyên tử toàn bộ dữ liệu.
13. **Đẩy SSE thời gian thực sau commit:** Ngoài giao dịch DB, với từng người nhận vừa tạo thông báo, `ModerationWorkflowServiceImpl` gọi `SseService.send(recipientId, notification.created, payload)`.
14. **Trả `CaseConcludedResponse` về controller:** `ModerationWorkflowServiceImpl` trả DTO kết quả đóng vụ về `ModerationWorkflowController`.
15. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK CaseConcludedResponse` cho `Client` chuyển giao diện sang trạng thái chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->
