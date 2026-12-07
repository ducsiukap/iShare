# Gửi báo cáo vi phạm một đối tượng — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Form/report sub miss io n của User khác staff xử lý vụ; đủ target variants và no-IDOR, dẫn bộ xử lý cũ.

Boundary cụ thể: `ReportDialog`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M08

```text
---
module: M08
ten_module: Moderation
ma_tai_lieu: FR-M08
phien_ban: 1.7
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M08 Moderation

| Mã tài liệu | FR-M08 |
|---|---|
| Dự án | iShare |
| Module | M08 — Moderation |
| Trạng thái | Đã chốt |
| Phiên bản | 1.7 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì để d
# Phân tích use case — M08 Moderation

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; giữ thuật ngữ cần thiết, mô tả nghiệp vụ bằng tiếng Việt.

Tài liệu phân tích hai tầng cho M08: **6 UC chính, 17 UC con**, 22 ánh xạ chính–con, hợp đồng/luồng, xử lý tự động, quan hệ UML, truy vết và một sơ đồ chi tiết cho từng UC chính. Chỉ phân tích M08; 
# Kịch bản nghiệp vụ — M08 Moderation

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

**Phạm vi:** 6 UC chính + 17 UC con, 22 mapping; 16 hành trình actor hoàn tất với iShare. Giữ 25 quan hệ US (19 include, 6 extend), hai extension point và 7 SVG nguồn; không suy số BF từ số oval. Có 15 UC sở hữu scenario (UC015 có hai mục tiêu Ẩ
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| reason | in | ReportReason|null; radio một lựa chọn từ options của đúng target; chọn → set Reason. |
| description | in | string; không giới hạn/không bộ đếm theo handoff; OTHER bắt buộc sau trim. |
| evidences | in/out | File[] tối đa 3; JPEG/PNG/WebP ≤5MB; FileDrop báo lỗi ngay từng tệp, preview/object URL phải revoke khi đóng. |
| target Preview | out | Report Form View{type, id, allowed Reasons, can Report}; backend kiểm visibility/self/Admin/duplicate. |
| submit / cancel | sub | submit multipart single-flight; cancel chỉ đóng dialog, không rút report đã lưu. |

### SC-M08-001 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Báo cáo trên bài P81. | type=post; target=P81; reporter=U-LAN | M2 | FR-M08-01.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên, target còn nhìn thấy, không tự báo cáo/không thuộc Admin và chưa trùng trong vụ Mở; trả đúng danh mục lý do của bài và giới hạn mô tả/ảnh. | P81 của Bình; chọn đúng một lý do; tối đa 3 ảnh, mỗi ảnh ≤5MB JPEG/PNG/WebP | M3 | FR-M08-01.01, FR-M08-01.06, FR-M08-01.11, FR-M08-01.12, FR-M08-01.15, FR-M08-01.16, FR-M08-01.19, FR-M08-01.20, BR-M08-01, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-55 |
| M3 | ACT-002 | Lan chọn Quấy rối/Bắt nạt, nhập mô tả và gửi báo cáo. | Mô tả: “Đoạn 2 nhắm vào cá nhân”; ảnh A81.png 2MB; một lý do | M4 | FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |
| M4 | SYSTEM | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. | R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái | END:SUCCESS | FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-01.19, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-07, BR-M08-47 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. Dữ liệu kết quả theo bước: R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái |
| E1.1 | SUCCESS | Hệ thống kiểm lại dữ liệu/quyền hợp lệ rồi lưu R81 vào K80 Mở hiện có; không tạo vụ thứ hai hoặc mở lại vụ đã đóng. Tính lại ưu tiên và trả đã tiếp nhận. Dữ liệu kết quả theo bước: K80 trước: 2 báo cáo, max trọng số 5, ưu tiên 9; thêm lý do trọng số 10→3 báo cáo, ưu tiên 16; nội dung không đổi |
| E2.1 | SUCCESS | Hệ thống giữ nguyên vụ cũ và kết luận, lưu báo cáo mới vào vụ Mở K82 mới, tính ưu tiên và trả tiếp nhận; không áp trùng báo cáo của vụ đã kết luận sang vụ mới. Dữ liệu kết quả theo bước: K79 Đã xử lý không đổi; K82/R82 Mở; một báo cáo lý do trọng số 10→ưu tiên 12 |
| E3.4 | SUCCESS | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. Dữ liệu kết quả theo bước: R82/C81; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 |
| E4.4 | SUCCESS | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. Dữ liệu kết quả theo bước: R82/U-BINH; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 |
| E5.4 | SUCCESS | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. Dữ liệu kết quả theo bước: R82/G81; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 |
| E12.1 | REJECTED | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. Dữ liệu kết quả theo bước: P81 thuộc G-PRIVATE; Lan ngoài nhóm |
| E13.1 | REJECTED | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. Dữ liệu kết quả theo bước: P81 bị xóa/ẩn trước kiểm lại |
| E14.1 | REJECTED | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. Dữ liệu kết quả theo bước: target thuộc U-LAN, type thuộc post/comment/account |
| E15.1 | REJECTED | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. Dữ liệu kết quả theo bước: K81 Mở đã có R80 reporter Lan |
| E16.1 | REJECTED | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. Dữ liệu kết quả theo bước: U-ADMIN là Admin; miễn báo cáo theo loại nêu trên |
| E17.1 | SUCCESS | Hệ thống vẫn cho báo cáo, kiểm dữ liệu hợp lệ, lưu báo cáo vào đúng vụ Mở hoặc tạo vụ mới, tính ưu tiên rồi trả tiếp nhận. Không lấy HEAVY/khóa toàn bộ thay quyền nhìn thấy. Dữ liệu kết quả theo bước: Lan HEAVY; P81 Khóa toàn bộ; chưa trùng; một báo cáo trọng số 10→ưu tiên 12 nếu vụ mới |
| E18.2 | REJECTED | Hệ thống từ chối chức năng yêu cầu người dùng đã đăng nhập; không lưu báo cáo hoặc trả mức cảnh cáo riêng tư. Dữ liệu kết quả theo bước: Không tạo báo cáo/quan hệ quyền từ ID |
| E19.4 | SUCCESS | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. Dữ liệu kết quả theo bước: R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái |
| E20.4 | SUCCESS | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. Dữ liệu kết quả theo bước: R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái |
| E21.2 | REJECTED | Hệ thống từ chối báo cáo đối tượng Admin được miễn, không tạo báo cáo hoặc vụ. Dữ liệu kết quả theo bước: Không có ngoại lệ cho reporter Admin |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ReportDialog {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -reason String
        -description String
        -evidences List~File~
        -selectedTargetId Long nullable
        -fieldErrors Map~String_String~
        -view ReportReceipt nullable
        +preview(input) Promise~ReportFormView~
        +submit(input) Promise~ReportReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +preview(input) Promise~ReportFormView~
        +submit(input) Promise~ReportReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class ReportReceipt {
        +reportId Long
        +caseId Long
        +receivedAt Instant
      }
    }
    ReportDialog --> AdministrationApi
    AdministrationApi --> SharedApi
    ReportDialog --> ReportReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M08-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop--dark.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--forbidden--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--group--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--submitted--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.
- [SCR-M08-01--validation-image--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation-image--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Upvote · 24”.

## 4. Server: declaring owner, implementation và entity

Boundary là `AdministrationController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

```mermaid
classDiagram
    direction TB
    namespace ExecutionState {
      class FlowPlan {
        +action FlowAction
        +context FlowContext
      }
      class FlowContext {
        +actor ActorContext
        +input FlowInput
        +reportCase ReportCase nullable
        +report Report nullable
        +reportEvidence ReportEvidence nullable
      }
    }
    namespace Entry {
      class AdministrationController {
        +execute(principal,input) ReportReceipt
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) ReportReceipt
      }
      class ReportService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Report) Report
        +reportCaseRepositoryFindOpenForTargetUpdateStep(context FlowContext, target ReportTarget) Optional~ReportCase~
        +reportCaseCreateOrReuseStep(context FlowContext, target TargetContext, now Instant) void
        +reportCreateStep(context FlowContext, reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef) void
        +reportEvidenceCreateStep(context FlowContext, url String, report Report) void
        +reportCaseRepositorySaveStep(context FlowContext, entity ReportCase) ReportCase
        +reportRepositorySaveStep(context FlowContext, entity Report) Report
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) ReportReceipt
      }
      class ReportServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Report) Report
        +reportCaseRepositoryFindOpenForTargetUpdateStep(context FlowContext, target ReportTarget) Optional~ReportCase~
        +reportCaseCreateOrReuseStep(context FlowContext, target TargetContext, now Instant) void
        +reportCreateStep(context FlowContext, reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef) void
        +reportEvidenceCreateStep(context FlowContext, url String, report Report) void
        +reportCaseRepositorySaveStep(context FlowContext, entity ReportCase) ReportCase
        +reportRepositorySaveStep(context FlowContext, entity Report) Report
      }
    }
    namespace Repository {
      class ReportCaseRepository {
        +findOpenForTargetUpdate(target ReportTarget) Optional~ReportCase~
        +save(entity ReportCase) ReportCase
      }
      class ReportRepository {
        +save(entity Report) Report
      }
    }
    namespace Entities {
      class ReportCase {
        -Long id
        -ReportTargetType targetType
        -ReportStatus status
        -Instant openedAt
        -boolean isBanRequest
        -Instant lastHolderActionAt
        -ReportConclusion conclusion
        -String conclusionReason
        -Instant concludedAt
        -Post post
        -Comment comment
        -User reportedUser
        -Group group
        -User holder
        -User concludedBy
        -List~Report~ reports
        -List~Warning~ warningsByReportCase
        -List~Ban~ bansByReportCase
        -Appeal appealByReportCase
        +ReportCase(ReportTargetType targetType, ReportStatus status, Instant openedAt, boolean isBanRequest, Instant lastHolderActionAt, ReportConclusion conclusion, String conclusionReason, Instant concludedAt, Post post, Comment comment, User reportedUser, Group group, User holder, User concludedBy)
        +createOrReuse(target TargetContext, now Instant) void
      }
      class Report {
        -Long id
        -ReportReason reason
        -String description
        -boolean isAiCreated
        -Double scanScore
        -Instant reportedAt
        -ReportCase reportCase
        -User reporter
        -List~Notification~ notificationsByReport
        -List~ReportEvidence~ evidences
        +Report(ReportReason reason, String description, boolean isAiCreated, Double scanScore, Instant reportedAt, ReportCase reportCase, User reporter)
        +create(reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef) void
      }
      class ReportEvidence {
        -Long id
        -String image
        -Report report
        +ReportEvidence(String image, Report report)
        +create(url String, report Report) void
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
      }
      class ReportTargetService {
        +requireReportable(actor ActorContext, target ReportTarget) TargetContext
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    ReportServiceImpl ..|> ReportService
    ModerationWorkflowService --> ReportService
    ModerationWorkflowService --> UserAccessService
    ModerationWorkflowService --> UserAccountService
    ModerationWorkflowService --> ReportTargetService
    ReportService --> ReportCaseRepository
    ReportService --> ReportCase
    ReportService --> Report
    ReportService --> ReportEvidence
    ReportService --> ReportRepository
    AdministrationController --> ModerationWorkflowService

    ReportCase "1" <-- "0..*" Report
    Report "1" <-- "0..*" ReportEvidence
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `preview` — `GET /api/v1/reports/eligibility?type=&targetId=` | `ReportTarget{type, targetId}` | `ReportFormView` | Mở Báo cáo và danh mục lý do |
| `submit` — `POST /api/v1/reports` | `multipart{type, targetId, reason, description?, evidences[]}` | `ReportReceipt` | Gửi báo cáo |

Controller `ReportController`; eligibility GET là bổ sung kỹ thuật để dựng dialog. POST201 `ReportReceipt{reportId, caseId, receivedAt}`; 400 reason/OTHER/ảnh;401 Guest;404 target ngoài visibility;409 duplicate trong OPEN case. Reason catalog lấy BR-M08-02 (post 8, comment 7 không Đạo văn, user 2, group 4), không dùng enum chung hiển thị mọi reason. Ưu tiên query `MAX(reasonWeight)+2*COUNT(report)` kể cả AI, không cần field priority chưa có. Upload ngoài transaction, lưu URL chỉ sau recheck; lỗi DB cleanup best effort qua media owner, ghi orphan để vận hành, không tự đảm bảo atomic cloud/DB. GET không upload. Report không cho sửa/rút. Không Notification khi chỉ submit. Invalidate eligibility sau 201, không vô hiệu public content cache vì trạng thái không đổi.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → ReportReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `ReportService.plan(actor ActorContext, input FlowInput) → ReportReceipt`: Điểm vào Report Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `ReportTargetService.requireReportable(actor ActorContext, target ReportTarget) → TargetContext`: Adapter gọi Post/Comment/User/Group owner để xác nhận target tồn tại và còn thấy, Private membership, self và Admin immunity; HEAVY và post khóa toàn bộ vẫn báo cáo được khi còn quyền xem. Nhóm tự nhắm staff chưa chốt GAP004.

6. `ReportCaseRepository.findOpenForTargetUpdate(target ReportTarget) → Optional~ReportCase~`: Serialize cùng target: owner target lock hoặc lock key ổn định cả khi chưa có case; một vụ OPEN/target, không dùng SELECT rỗng làm khóa. Unique partial cho từng target là schema đề xuất; recheck duplicate reporter trong case.

7. `ReportCase.createOrReuse(target TargetContext, now Instant) → void`: Nếu chưa có vụ, gọi đúng constructor ReportCase(targetType, OPEN, now, false, null, null, null, null, post, comment, reportedUser, group, null, null); chỉ đúng một target FK non null. Có vụ thì reuse managed row.

8. `Report.create(reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef) → void`: Constructor thực Report(reason, description, false, null, now, case Ref, reporter), không có field status/conclusion trên Report: projection lấy từ ReportCase. Không tự ẩn/gắn cờ nội dung.

9. `ReportEvidence.create(url String, report Report) → void`: Constructor ReportEvidence(url, report) cho từng ảnh đã upload hợp lệ; validate bytes/MIME thật, không chỉ extension; lưu relation không serialize link public vô hạn.

10. `ReportCaseRepository.save(entity ReportCase) → ReportCase`: Lưu new row hoặc managed mutation của ReportCase; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

11. `ReportRepository.save(entity Report) → Report`: Lưu new row hoặc managed mutation của Report; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as ReportDialog
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Mở Báo cáo và danh mục lý do
    U->>P: preview(input)
    P->>A: preview(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/reports/eligibility?type=&targetId=
    alt valid result
    S-->>H: ReportFormView
    H-->>A: typed data
    A-->>P: ReportFormView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Gửi báo cáo
    U->>P: submit(input)
    P->>A: submit(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/reports
    alt valid result
    S-->>H: ReportReceipt
    H-->>A: typed data
    A-->>P: ReportReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Mở Báo cáo và danh mục lý do; page lấy Report Target{type, target Id} từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/reports/eligibility?type=&target Id=; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Gửi báo cáo; page lấy multipart{type, target Id, reason, description?, evidences[]} từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng POST /api/v 1/reports; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

14. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

15. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

16. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

17. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

18. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

19. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

20. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

<!-- sequence-steps:authored:end -->

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as AdministrationController
    participant C1 as ModerationWorkflowService
    participant C2 as ReportService
    participant C3 as UserAccessService
    participant C4 as UserAccountService
    participant C5 as ReportTargetService
    participant C6 as ReportCaseRepository
    participant C7 as ReportCase
    participant C8 as Report
    participant C9 as ReportEvidence
    participant C10 as ReportRepository
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt matching mutation request only, recheck current guards
    C1->>C4: lockUsersOrdered(ids List~Long~)
    C4-->>C1: LockedUsers
    end
    C1->>C5: requireReportable(actor ActorContext, target ReportTarget)
    C5-->>C1: TargetContext
    C1->>C2: reportCaseRepositoryFindOpenForTargetUpdateStep(context FlowContext, target ReportTarget)
    C2->>C6: findOpenForTargetUpdate(target ReportTarget)
    C6-->>C2: Optional~ReportCase~
    C2-->>C1: Optional~ReportCase~
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCaseCreateOrReuseStep(context FlowContext, target TargetContext, now Instant)
    C2->>C7: createOrReuse(target TargetContext, now Instant)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCreateStep(context FlowContext, reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef)
    C2->>C8: create(reason ReportReason, description String, now Instant, caseRef ReportCase, reporter UserRef)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: reportEvidenceCreateStep(context FlowContext, url String, report Report)
    C2->>C9: create(url String, report Report)
    C2-->>C1: step applied
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: reportCaseRepositorySaveStep(context FlowContext, entity ReportCase)
    C2->>C6: save(entity ReportCase)
    C6-->>C2: ReportCase
    C2-->>C1: ReportCase
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: reportRepositorySaveStep(context FlowContext, entity Report)
    C2->>C10: save(entity Report)
    C10-->>C2: Report
    C2-->>C1: Report
    end
    C1-->>E: ReportReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu ReportService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. ReportService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

7. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Adapter gọi Post/Comment/User/Group owner để xác nhận target tồn tại và còn thấy, Private membership, self và Admin immunity; HEAVY và post khóa toàn bộ vẫn báo cáo được khi còn quyền xem. Nhóm tự nhắm staff chưa chốt GAP004.

9. `ReportTargetService` trả Target Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

10. Workflow gọi ReportService.reportCaseRepositoryFindOpenForTargetUpdateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

11. Serialize cùng target: owner target lock hoặc lock key ổn định cả khi chưa có case; một vụ OPEN/target, không dùng SELECT rỗng làm khóa. Unique partial cho từng target là schema đề xuất; recheck duplicate reporter trong case.

12. `ReportCaseRepository` trả Optional~ReportCase~ cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

13. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

14. Workflow gọi ReportService.reportCaseCreateOrReuseStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

15. Nếu chưa có vụ, gọi đúng constructor ReportCase(targetType, OPEN, now, false, null, null, null, null, post, comment, reportedUser, group, null, null); chỉ đúng một target FK non null. Có vụ thì reuse managed row.

16. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

17. Workflow gọi ReportService.reportCreateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. Constructor thực Report(reason, description, false, null, now, case Ref, reporter), không có field status/conclusion trên Report: projection lấy từ ReportCase. Không tự ẩn/gắn cờ nội dung.

19. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

20. Workflow gọi ReportService.reportEvidenceCreateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

21. Constructor ReportEvidence(url, report) cho từng ảnh đã upload hợp lệ; validate bytes/MIME thật, không chỉ extension; lưu relation không serialize link public vô hạn.

22. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

23. Workflow gọi ReportService.reportCaseRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

24. Lưu new row hoặc managed mutation của ReportCase; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

25. `ReportCaseRepository` trả ReportCase cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

26. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

27. Workflow gọi ReportService.reportRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

28. Lưu new row hoặc managed mutation của Report; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

29. `ReportRepository` trả Report cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

30. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

31. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M08-001

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M4 | Đã có vụ Mở cho P81, Lan chưa có báo cáo trong vụ đó | E1.1 | FR-M08-01.02, FR-M08-01.03, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06 |
| E2 | system | M4 | Chỉ có vụ cũ Đã xử lý, không còn vụ Mở của P81 | E2.1 | FR-M08-01.02, FR-M08-01.04, FR-M08-01.05, FR-M08-01.16, BR-M08-05, BR-M08-06, BR-M08-47 |
| E3 | user-choice | M1 | Lan báo cáo comment thay bài viết | E3.1 | FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50, FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17 |
| E4 | user-choice | M1 | Lan báo cáo account thay bài viết | E4.1 | FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50, FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17 |
| E5 | user-choice | M1 | Lan báo cáo group thay bài viết | E5.1 | FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50, FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17 |
| E6 | system | M4 | Chưa chọn lý do | E6.1 | FR-M08-01.07, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02, FR-M08-01.19 |
| E7 | system | M4 | Chọn Khác nhưng không có mô tả | E7.1 | FR-M08-01.08, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02, FR-M08-01.19 |
| E8 | system | M4 | Chọn hơn một lý do | E8.1 | FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02 |
| E9 | system | M4 | Đính kèm ảnh thứ tư | E9.1 | FR-M08-01.09, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02, FR-M08-01.19 |
| E10 | system | M4 | Một ảnh quá 5MB | E10.1 | FR-M08-01.10, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02, FR-M08-01.19 |
| E11 | system | M4 | Ảnh không đúng định dạng | E11.1 | FR-M08-01.10, BR-M08-02, BR-M08-03, BR-M08-04, FR-M08-01.02, FR-M08-01.19 |
| E12 | system | M4 | Target trong nhóm Private mà Lan không là thành viên | E12.1 | FR-M08-01.11, BR-M08-46, BR-M08-47, BR-M08-55 |
| E13 | system | M4 | Target đã không còn nhìn thấy khi gửi | E13.1 | FR-M08-01.12, BR-M08-46, BR-M08-47, BR-M08-55 |
| E14 | system | M4 | Tự báo cáo bài, bình luận hoặc tài khoản mình | E14.1 | FR-M08-01.15, BR-M08-46, BR-M08-47, BR-M08-55 |
| E15 | system | M4 | Lan đã báo cáo cùng target trong vụ Mở | E15.1 | FR-M08-01.16, BR-M08-46, BR-M08-47, BR-M08-55 |
| E16 | system | M4 | Target là bài, bình luận, tài khoản Admin hoặc nhóm Owner Admin | E16.1 | FR-M08-01.20, BR-M08-46, BR-M08-47, BR-M08-55 |
| E17 | system | M4 | Lan đang HEAVY và P81 Khóa toàn bộ nhưng vẫn được nhìn thấy | E17.1 | FR-M08-01.13, FR-M08-01.17, BR-M08-31, BR-M08-45, BR-M08-47 |
| E18 | system | M1 | ACT-001 — Guest yêu cầu chức năng cần tài khoản. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E18.1 | FR-M08-01.01, FR-M08-01.06, BR-M08-01, BR-M08-32 |
| E19 | system | M1 | ACT-008 — Mod Mai gửi báo cáo đối tượng USER khác mình, không phải nội dung/nhóm Owner Admin và chưa trùng. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E19.1 | FR-M08-01.01, FR-M08-01.06, FR-M08-01.11, FR-M08-01.12, FR-M08-01.15, FR-M08-01.16, FR-M08-01.19, FR-M08-01.20, BR-M08-01, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-55, FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-07 |
| E20 | system | M1 | ACT-007 — Admin An gửi báo cáo đối tượng USER khác mình, không phải nội dung/nhóm Owner Admin và chưa trùng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E20.1 | FR-M08-01.01, FR-M08-01.06, FR-M08-01.11, FR-M08-01.12, FR-M08-01.15, FR-M08-01.16, FR-M08-01.19, FR-M08-01.20, BR-M08-01, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-55, FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-07 |
| E21 | system | M1 | ACT-007 — An Admin gửi báo cáo đối tượng được miễn là post/comment/account Admin khác hoặc nhóm Owner Admin. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E21.1 | FR-M08-01.01, FR-M08-01.20, BR-M08-55 |

#### SC-M08-001/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm lại dữ liệu/quyền hợp lệ rồi lưu R81 vào K80 Mở hiện có; không tạo vụ thứ hai hoặc mở lại vụ đã đóng. Tính lại ưu tiên và trả đã tiếp nhận. — K80 trước: 2 báo cáo, max trọng số 5, ưu tiên 9; thêm lý do trọng số 10→3 báo cáo, ưu tiên 16; nội dung không đổi — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06 |

#### SC-M08-001/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống giữ nguyên vụ cũ và kết luận, lưu báo cáo mới vào vụ Mở K82 mới, tính ưu tiên và trả tiếp nhận; không áp trùng báo cáo của vụ đã kết luận sang vụ mới. — K79 Đã xử lý không đổi; K82/R82 Mở; một báo cáo lý do trọng số 10→ưu tiên 12 — END:SUCCESS — FR-M08-01.02, FR-M08-01.04, FR-M08-01.05, FR-M08-01.16, BR-M08-05, BR-M08-06, BR-M08-47 |

#### SC-M08-001/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-002 | Lan chọn Báo cáo trên C81. — type=comment; target=C81; còn nhìn thấy, không thuộc Admin — E3.2 — FR-M08-01.01 |
| E3.2 | SYSTEM | Hệ thống kiểm phiên, target, quyền nhìn thấy và chưa trùng; trả đúng danh mục lý do theo loại, một lựa chọn và giới hạn ảnh/mô tả. — Bình luận chưa quét AI cũng báo cáo được — E3.3 — FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50 |
| E3.3 | ACT-002 | Lan chọn lý do và gửi báo cáo. — Bạo lực/Đe dọa; mô tả minh họa hợp lệ; ảnh trống (không bắt buộc) — E3.4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-04 |
| E3.4 | SYSTEM | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. — R82/C81; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17, BR-M08-50 |

#### SC-M08-001/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-002 | Lan chọn Báo cáo trên U-BINH. — type=account; target=U-BINH; còn nhìn thấy, không thuộc Admin — E4.2 — FR-M08-01.01 |
| E4.2 | SYSTEM | Hệ thống kiểm phiên, target, quyền nhìn thấy và chưa trùng; trả đúng danh mục lý do theo loại, một lựa chọn và giới hạn ảnh/mô tả. — Không yêu cầu sửa avatar/bio — E4.3 — FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50 |
| E4.3 | ACT-002 | Lan chọn lý do và gửi báo cáo. — Quấy rối/Bắt nạt có hệ thống; mô tả minh họa hợp lệ; ảnh trống (không bắt buộc) — E4.4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-04 |
| E4.4 | SYSTEM | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. — R82/U-BINH; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17, BR-M08-50 |

#### SC-M08-001/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-002 | Lan chọn Báo cáo trên G81. — type=group; target=G81; còn nhìn thấy, không thuộc Admin — E5.2 — FR-M08-01.01 |
| E5.2 | SYSTEM | Hệ thống kiểm phiên, target, quyền nhìn thấy và chưa trùng; trả đúng danh mục lý do theo loại, một lựa chọn và giới hạn ảnh/mô tả. — Owner là Bình USER, khác Lan; không dùng nhóm của chính staff — E5.3 — FR-M08-01.01, FR-M08-01.14, FR-M08-01.19, FR-M08-01.20, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-50 |
| E5.3 | ACT-002 | Lan chọn lý do và gửi báo cáo. — Group giả mạo; mô tả minh họa hợp lệ; ảnh trống (không bắt buộc) — E5.4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-04 |
| E5.4 | SYSTEM | Hệ thống kiểm dữ liệu/quyền hiện tại, lưu báo cáo Mở vào vụ Mở của đúng target hoặc tạo vụ nếu chưa có; tính ưu tiên và trả tiếp nhận, không áp chế tài. — R82/G81; chưa có vụ Mở→K82; trọng số 10, số báo cáo 1, ưu tiên 12 — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-17, BR-M08-50 |

#### SC-M08-001/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — reason=trống — E6.2 — FR-M08-01.07, BR-M08-02, BR-M08-03, BR-M08-04 |
| E6.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — reason=Khác; description=trống — E7.2 — FR-M08-01.08, BR-M08-02, BR-M08-03, BR-M08-04 |
| E7.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — reason=[Spam, Quấy rối] — E8.2 — FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |
| E8.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E9 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — 4 ảnh đều PNG, từng ảnh 2MB — E9.2 — FR-M08-01.09, BR-M08-02, BR-M08-03, BR-M08-04 |
| E9.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E10 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — 3 ảnh PNG, có ảnh 5.1MB — E10.2 — FR-M08-01.10, BR-M08-02, BR-M08-03, BR-M08-04 |
| E10.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E11 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống từ chối dữ liệu không hợp lệ, nêu phần cần sửa; chưa lưu báo cáo hoặc tạo vụ. — evidence=A81.gif — E11.2 — FR-M08-01.10, BR-M08-02, BR-M08-03, BR-M08-04 |
| E11.2 | ACT-002 | Lan sửa dữ liệu theo yêu cầu và gửi lại. — Một lý do Quấy rối; mô tả hợp lệ; 3 ảnh JPEG/PNG/WebP lần lượt 5MB, 2MB, 1MB — M4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |

#### SC-M08-001/E12 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. — P81 thuộc G-PRIVATE; Lan ngoài nhóm — END:REJECTED — FR-M08-01.11, BR-M08-46, BR-M08-47, BR-M08-55 |

#### SC-M08-001/E13 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E13.1 | SYSTEM | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. — P81 bị xóa/ẩn trước kiểm lại — END:REJECTED — FR-M08-01.12, BR-M08-46, BR-M08-47, BR-M08-55 |

#### SC-M08-001/E14 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E14.1 | SYSTEM | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. — target thuộc U-LAN, type thuộc post/comment/account — END:REJECTED — FR-M08-01.15, BR-M08-46, BR-M08-47, BR-M08-55 |

#### SC-M08-001/E15 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E15.1 | SYSTEM | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. — K81 Mở đã có R80 reporter Lan — END:REJECTED — FR-M08-01.16, BR-M08-46, BR-M08-47, BR-M08-55 |

#### SC-M08-001/E16 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E16.1 | SYSTEM | Hệ thống từ chối tiếp nhận báo cáo theo điều kiện nguồn; không tạo báo cáo/vụ hoặc đổi trạng thái target. — U-ADMIN là Admin; miễn báo cáo theo loại nêu trên — END:REJECTED — FR-M08-01.20, BR-M08-46, BR-M08-47, BR-M08-55 |

#### SC-M08-001/E17 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E17.1 | SYSTEM | Hệ thống vẫn cho báo cáo, kiểm dữ liệu hợp lệ, lưu báo cáo vào đúng vụ Mở hoặc tạo vụ mới, tính ưu tiên rồi trả tiếp nhận. Không lấy HEAVY/khóa toàn bộ thay quyền nhìn thấy. — Lan HEAVY; P81 Khóa toàn bộ; chưa trùng; một báo cáo trọng số 10→ưu tiên 12 nếu vụ mới — END:SUCCESS — FR-M08-01.13, FR-M08-01.17, BR-M08-31, BR-M08-45, BR-M08-47 |

#### SC-M08-001/E18 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E18.1 | ACT-001 | Guest chọn gửi báo cáo vi phạm một đối tượng. — Không có phiên; chưa phát sinh dữ liệu nghiệp vụ — E18.2 — FR-M08-01.01 |
| E18.2 | SYSTEM | Hệ thống từ chối chức năng yêu cầu người dùng đã đăng nhập; không lưu báo cáo hoặc trả mức cảnh cáo riêng tư. — Không tạo báo cáo/quan hệ quyền từ ID — END:REJECTED — FR-M08-01.06, BR-M08-01, BR-M08-32 |

#### SC-M08-001/E19 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E19.1 | ACT-008 | Mod Mai chọn Báo cáo trên bài P81. — type=post; target=P81; reporter=STAFF-REPORTER — E19.2 — FR-M08-01.01 |
| E19.2 | SYSTEM | Hệ thống kiểm phiên, target còn nhìn thấy, không tự báo cáo/không thuộc Admin và chưa trùng trong vụ Mở; trả đúng danh mục lý do của bài và giới hạn mô tả/ảnh. — P81 của Bình; chọn đúng một lý do; tối đa 3 ảnh, mỗi ảnh ≤5MB JPEG/PNG/WebP — E19.3 — FR-M08-01.01, FR-M08-01.06, FR-M08-01.11, FR-M08-01.12, FR-M08-01.15, FR-M08-01.16, FR-M08-01.19, FR-M08-01.20, BR-M08-01, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-55 |
| E19.3 | ACT-008 | Mod Mai chọn Quấy rối/Bắt nạt, nhập mô tả và gửi báo cáo. — Mô tả: “Đoạn 2 nhắm vào cá nhân”; ảnh A81.png 2MB; một lý do — E19.4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |
| E19.4 | SYSTEM | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. — R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-01.19, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-07, BR-M08-47 |

#### SC-M08-001/E20 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E20.1 | ACT-007 | Admin An chọn Báo cáo trên bài P81. — type=post; target=P81; reporter=STAFF-REPORTER — E20.2 — FR-M08-01.01 |
| E20.2 | SYSTEM | Hệ thống kiểm phiên, target còn nhìn thấy, không tự báo cáo/không thuộc Admin và chưa trùng trong vụ Mở; trả đúng danh mục lý do của bài và giới hạn mô tả/ảnh. — P81 của Bình; chọn đúng một lý do; tối đa 3 ảnh, mỗi ảnh ≤5MB JPEG/PNG/WebP — E20.3 — FR-M08-01.01, FR-M08-01.06, FR-M08-01.11, FR-M08-01.12, FR-M08-01.15, FR-M08-01.16, FR-M08-01.19, FR-M08-01.20, BR-M08-01, BR-M08-02, BR-M08-03, BR-M08-04, BR-M08-47, BR-M08-55 |
| E20.3 | ACT-007 | Admin An chọn Quấy rối/Bắt nạt, nhập mô tả và gửi báo cáo. — Mô tả: “Đoạn 2 nhắm vào cá nhân”; ảnh A81.png 2MB; một lý do — E20.4 — FR-M08-01.02, FR-M08-01.19, BR-M08-02, BR-M08-03, BR-M08-04 |
| E20.4 | SYSTEM | Hệ thống kiểm lại quyền/đối tượng, một lý do, mô tả và ảnh; lưu báo cáo Mở cùng reporter, loại/ID target, lý do, mô tả, bằng chứng. Chưa có vụ Mở nên tạo K81 Mở, gắn báo cáo, tính ưu tiên và đưa vào hàng chờ; trả báo cáo đã tiếp nhận. Chỉ gửi báo cáo không ẩn/gắn cờ bài. — R81 thuộc K81; max trọng số=10; số báo cáo=1; ưu tiên=12; P81 giữ nguyên trạng thái — END:SUCCESS — FR-M08-01.02, FR-M08-01.03, FR-M08-01.04, FR-M08-01.05, FR-M08-01.19, FR-M08-07.10, BR-M08-05, BR-M08-06, BR-M08-07, BR-M08-47 |

#### SC-M08-001/E21 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E21.1 | ACT-007 | An chọn báo cáo một đối tượng của Admin khác. — type=post/comment/account của ADM-BAO hoặc group có Owner ADM-BAO; còn thấy — E21.2 — FR-M08-01.01 |
| E21.2 | SYSTEM | Hệ thống từ chối báo cáo đối tượng Admin được miễn, không tạo báo cáo hoặc vụ. — Không có ngoại lệ cho reporter Admin — END:REJECTED — FR-M08-01.20, BR-M08-55 |

## 10. AUT và rule đầu vào

### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M08-01.01 | Khi người dùng đã đăng nhập chọn "Báo cáo" trên một bài viết, bình luận, hồ sơ người dùng hoặc nhóm, hệ thống phải hiển thị danh sách lý do của đúng loại đối tượng đó (BR-M08-02). |
| FR-M08-01.02 | Khi người dùng gửi một báo cáo hợp lệ, hệ thống phải lưu báo cáo với người báo cáo, loại đối tượng, đối tượng, lý do, mô tả, bằng chứng và trạng thái Mở. |
| FR-M08-01.03 | Khi lưu một báo cáo về đối tượng đang có vụ Mở, hệ thống phải thêm báo cáo vào vụ đó (BR-M08-05). |
| FR-M08-01.04 | Khi lưu một báo cáo về đối tượng không có vụ Mở, hệ thống phải mở một vụ mới cho đối tượng và đưa vụ vào hàng chờ báo cáo (BR-M08-05). |
| FR-M08-01.05 | Khi thêm báo cáo vào một vụ, hệ thống phải tính lại điểm ưu tiên của vụ theo BR-M08-06. |
| FR-M08-01.06 | Nếu người chưa đăng nhập chọn báo cáo, hệ thống phải từ chối báo cáo. |
| FR-M08-01.07 | Nếu báo cáo không có lý do, hệ thống phải từ chối gửi. |
| FR-M08-01.08 | Nếu lý do là "Khác" mà mô tả trống, hệ thống phải từ chối gửi (BR-M08-04). |
| FR-M08-01.09 | Nếu người báo cáo đính kèm ảnh bằng chứng thứ tư, hệ thống phải từ chối ảnh đó (BR-M08-03). |
| FR-M08-01.10 | Nếu một ảnh bằng chứng lớn hơn 5MB hoặc có định dạng khác JPEG, PNG, WebP, hệ thống phải từ chối ảnh đó (BR-M08-03). |
| FR-M08-01.11 | Nếu đối tượng là bài viết thuộc nhóm Private mà người báo cáo không là thành viên, hệ thống phải từ chối báo cáo (BR-M08-45). |
| FR-M08-01.12 | Nếu đối tượng không còn hiển thị với người báo cáo, hệ thống phải từ chối báo cáo (BR-M08-47). |
| FR-M08-01.13 | Hệ thống phải cho báo cáo bài viết đang ở mức Khóa toàn bộ (BR-M08-45). |
| FR-M08-01.14 | Hệ thống phải cho báo cáo bình luận bất kể bình luận đã được quét AI hay chưa. |
| FR-M08-01.15 | Nếu người dùng báo cáo bài viết, bình luận hoặc tài khoản của chính mình, hệ thống phải từ chối báo cáo (BR-M08-47). |
| FR-M08-01.16 | Nếu người báo cáo đã có một báo cáo trong vụ đang Mở của cùng đối tượng, hệ thống phải từ chối báo cáo mới (BR-M08-47). |
| FR-M08-01.17 | Hệ thống phải cho người đang ở mức cảnh cáo HEAVY gửi báo cáo (BR-M08-47). |
| FR-M08-01.19 | Hệ thống phải chỉ nhận một lý do cho mỗi báo cáo (BR-M08-02). |
| FR-M08-01.20 | Nếu đối tượng là bài viết, bình luận hoặc tài khoản của Admin, hoặc nhóm có Owner là Admin, hệ thống phải từ chối báo cáo (BR-M08-55). |
| FR-M08-07.10 | Hệ thống phải không đổi trạng thái kiểm duyệt của bài viết, bình luận khi nhận báo cáo của người dùng (BR-M08-48). |
| BR-M08-01 | Ràng buộc |
| BR-M08-02 | Ràng buộc |
| BR-M08-03 | Ràng buộc |
| BR-M08-04 | Ràng buộc |
| BR-M08-05 | Kích hoạt |
| BR-M08-06 | Tính toán |
| BR-M08-07 | Ràng buộc |
| BR-M08-17 | Ràng buộc |
| BR-M08-31 | Ràng buộc |
| BR-M08-32 | Ràng buộc |
| BR-M08-45 | Ràng buộc |
| BR-M08-46 | Ràng buộc |
| BR-M08-47 | Ràng buộc |
| BR-M08-50 | Ràng buộc |
| BR-M08-55 | Ràng buộc |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Một reason đúng loại +3 ảnh đúng 5MB nhận 201; ảnh thứ 4/giả MIME/OTHER trống 400 và không tạo row.
- IMP-02: Hai submit cùng reporter/target đồng thời chỉ một report OPEN; hai reporter cùng target dùng cùng OPEN case.
- IMP-03: Báo cáo Private outsider/Admin/self bị chặn; HEAVY xem được post khóa toàn bộ vẫn submit; báo cáo không đổi post/comment.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M08-004 | NOTE-M08-04; BR-M08-46/47/50; UC020/006/015 | Self-report/self-handle vụ nhóm của chính staff chưa được nêu như post/comment/account. Dùng Owner khác actor trong đường hợp lệ; không tự cho phép hoặc cấm rộng mọi nhóm Owner Mod. Nhóm Owner Admin không được report đã chốt riêng. Cần chốt phần tự nhắm nhóm, không mở lại quyền đã rõ. | UC-M08-020, UC-M08-006, UC-M08-015 / nhóm của staff | yes | open | - |

Phương án hiện hành: owner services trực tiếp + transaction database, ít hạ tầng và không có eventual inconsistency cho required writes; cần thống nhất lock order, tăng thời gian giữ lock và kiểm de ad lock bằng integration test. Phương án saga/outbox cho module tách process giảm coupling transaction nhưng thêm schema, retry/compensation và thay ADR hiện tại; chưa áp dụng. Query projection/owner batch tránh N+1 và lộ FK graph, đổi lại phải duy trì DTO rõ ràng; serialize JPA tiện hơn nhưng không đáp ứng bảo mật/phân tầng.

## 13. Snapshot nguồn để đối chiếu thay đổi

| Nguồn | SHA-256 |
|---|---|
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md) | `c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1` |
| [.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md) | `56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6` |
| [docs/specs/design/DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md) | `44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2` |
| [docs/specs/design/screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md) | `61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539` |
| [docs/specs/design/handoff/routes.md](../../../../../../../docs/specs/design/handoff/routes.md) | `aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5` |
| [docs/specs/design/handoff/UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md) | `3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071` |
| [source/frontend/src/features/administration/api.ts](../../../../../../../source/frontend/src/features/administration/api.ts) | `5d41c32f55ed72d77275a11c07fc03aac116c439f8734498610889bfb7dca2c4` |
| [source/frontend/src/features/administration/types.ts](../../../../../../../source/frontend/src/features/administration/types.ts) | `d58ef6cbd08db2728756731dca6527be40058344106728508125e0fe870da891` |
| [source/frontend/src/features/administration/routes.tsx](../../../../../../../source/frontend/src/features/administration/routes.tsx) | `49e6c88e6deb70c878789e017688189a239170a6a242f09933011ffb1732a1eb` |
| [source/backend/src/main/java/vn/ishare/common/util/claim/ClaimRules.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/util/claim/ClaimRules.java) | `5ef7b52f53c73fe3b32851c8d9a6efe1d3ffb9d19417fc8acf61b324ff21d5f9` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java) | `f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/us/US-M03.md](../../../../../../../docs/specs/us/US-M03.md) | `f31b294060b86ffbc41009b08e9580f4b7dfee31302be91ace9c9a89a78edbb6` |
| [docs/specs/scenarios/M03/SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) | `cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/us/US-M08.md](../../../../../../../docs/specs/us/US-M08.md) | `67c78f14949a9aa0f9d70638f33af0f291c13083ab54e2f08e68c4820f652eb7` |
| [docs/specs/scenarios/M08/SC-M08.md](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) | `dc3e833fd54c02f841f8d6ddd72e38349b421afa9bd24f9ce34acbb00d7df77f` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/us/US-M09.md](../../../../../../../docs/specs/us/US-M09.md) | `9cf2b9584fd2e88c1321ab5c3c999a4d7f9b2eb47d01e90aed87efff27670bab` |
| [docs/specs/scenarios/M09/SC-M09.md](../../../../../../../docs/specs/scenarios/M09/SC-M09.md) | `09c8d00b3da526b038aa7a02425d8c7e13c1193044d882e4dc9485deba7099d0` |
| [docs/specs/fr/FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md) | `3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c` |
| [docs/specs/us/US-M10.md](../../../../../../../docs/specs/us/US-M10.md) | `0eb44f5511d1b5e94924ca6c4e3c818328d9ee36764fc11c205b87dda59f3246` |
| [docs/specs/scenarios/M10/SC-M10.md](../../../../../../../docs/specs/scenarios/M10/SC-M10.md) | `5fc8ef368ed132ee4bda9d6ec192bb8eb6a15afdc8b790069df69fd6a8251107` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java) | `1a30741b8e3d2810c73e81b541b884bc78b9c0d2ed43228d6b54e3a72ef3c51d` |
| [source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java) | `66a7fe8f43d0e7c880ece51d9b5d0916b154a308ea8480353d8eb70b59a95473` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Ban.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Ban.java) | `825a01d0cca4c2793f94c762a831bce85ba88abb5023055074a05dce5c79cd04` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Banner.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Banner.java) | `184e6ac6bbd90d4b909b882c7e492c818cf53ee18d6087579164e2567f734912` |
| [source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java) | `0bb59227cd0a81ec7387bb29db7642905ad46562d8cb62a0148dcc3d6b571a8e` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java) | `f1e016f8f23b53ca809d98690dc108723f83661c8f1909db2e6db5121e288b31` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Report.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Report.java) | `fe7d2faa255213f0fb03cb73c54038bd280ab1b4116bc16e59028691b5834ee2` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java) | `15beca1edf994a6c98ae86b8bb84df47dc1035497e84cddb4e80d7d354c15ff1` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java) | `6230b02dc072cc060a80b28c10a6344d7c5dc21e3cb6c45075a8a510b43f5cad` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Warning.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Warning.java) | `398d54c6596a881f43268188e1def1052e0ea6ef23df2e05f5f424d9e33260b4` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealConclusion.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealConclusion.java) | `67e72f4235d02aca01146a6b01c8f6bcbaf39cef07a85337b4a1eb871ce79c83` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealStatus.java) | `20d7218467e0a7a2a807a66d412295de35dd371d8d216e9eb1f29e8ef3da8cab` |
| [source/backend/src/main/java/vn/ishare/administration/enums/AppealType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/AppealType.java) | `5195dea26ce03f3c09efd15fd6648237ab7efde98077cd12b55cdbfda36c8de6` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BanKind.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BanKind.java) | `63117e772cd31f939acf26179a54b15866e348fe3da7093c33646e146b91fa43` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BannerStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BannerStatus.java) | `de7338c10bb27b18df7ddd2490687190b7aa77fe16db051497a4b1fab443cc25` |
| [source/backend/src/main/java/vn/ishare/administration/enums/BanStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/BanStatus.java) | `3d63413eaef1c7b3c83d22eac3416918278eb02b2e366b17e360498a4b55bbcc` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ProposalStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ProposalStatus.java) | `a8d29f350cd06b752ac848eee51fd752ad395b6f7d559c06a34ebc22afc3ad0c` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ProposalType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ProposalType.java) | `3bc1ca347f618e70e20a3b940bc5828eb0a46cec80c6bce53a9b720f3fa2677b` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportConclusion.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportConclusion.java) | `b0bfa2ee8d52ebe5221530537a70d23ac15a09170aea1a9993e434d452266bd5` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportReason.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportReason.java) | `90b5785eb682c1ba6abe0017accb4c059c30c0ae2fa9520f7bb3b76637744193` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportStatus.java) | `da40732fab8d3bb3048b1e48faaa159bf2fafc85f9c5990de09fbd3327c5a17f` |
| [source/backend/src/main/java/vn/ishare/administration/enums/ReportTargetType.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/ReportTargetType.java) | `2830bf5afc31e58b3e6d04546ef8a4d2353b0e7267e64a07d642c6c8a58b31d1` |
| [source/backend/src/main/java/vn/ishare/administration/enums/WarningLevel.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/WarningLevel.java) | `42b435988a11c835a599c7bd9a965802d0f5b73e989e8382f456192b8ff539fc` |
| [source/backend/src/main/java/vn/ishare/administration/enums/WarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/enums/WarningStatus.java) | `95ff307386295b3f8a1207f4e8c907934b6527068cdcf489584207e86192218c` |
| [source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java) | `0f68cb8db90108a88b3449e2f5cdd02143e27f2e9bdcc107fd7c90946076356f` |
| [source/backend/src/main/java/vn/ishare/common/entity/ConfigSwitch.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ConfigSwitch.java) | `da6f0d68f8247c6fc653dc2bb7fa3b118fdc21b3b24bbd4dbb732742387d87cb` |
| [source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java) | `1d3b38af509b1e34f433708be77abefd7a4e74531347404f68e3ec6b02a17c43` |
| [source/backend/src/main/java/vn/ishare/common/enums/AdminActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/AdminActionType.java) | `edd9bcc9134dbbbacbaab8b165af353dafb53a8abea17f829cee2fa540d3d52b` |
| [source/backend/src/main/java/vn/ishare/common/enums/ConfigSwitchName.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ConfigSwitchName.java) | `e036e3c1134577c7b9653c289fc991be55cb2a72a2cf45ead6f187d6bdafd167` |
| [source/backend/src/main/java/vn/ishare/common/enums/ModerationActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ModerationActionType.java) | `8d1bec4dfd9a9501fc37c3dc3dd831337368a0756382af3ae6157fa93345143e` |
| [source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java) | `3ac523fd2e9d67cec73c88633df603addbfe66428378696159932abe7619ac87` |
| [source/backend/src/main/java/vn/ishare/common/enums/SwitchStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/SwitchStatus.java) | `b3bb0df60beacd390200c05bc8f15a36b164d1128386f490977a107f971eb151` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
| [source/frontend/src/features/administration/pages/AdminBannerPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminBannerPage.tsx) | `9aafc5ee10116f77a0bcbdb78da5ae082d1f6c7a4cba99630f5703affbec605b` |
| [source/frontend/src/features/administration/pages/AdminLogPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminLogPage.tsx) | `f02ec57d75fd60fa256ecddcf81bcd8a7b193e16287710c0e63ca94a76850053` |
| [source/frontend/src/features/administration/pages/AdminSettingsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminSettingsPage.tsx) | `293a1ffa29034b5573dcdf849f59ed8c7c7082a947acede1f9b2401f66e307cd` |
| [source/frontend/src/features/administration/pages/AdminUsersPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/AdminUsersPage.tsx) | `0b7e620f987ea5519f4d32c61db0dbcf87dd75cc071b6d5aa1dfb47d9e486116` |
| [source/frontend/src/features/administration/pages/ModAppealDetailPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModAppealDetailPage.tsx) | `6242f371c5e30788330cee4c29f700b82c56e60bf8df3e412aa45a12243de4f2` |
| [source/frontend/src/features/administration/pages/ModAppealsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModAppealsPage.tsx) | `ca922adbd22bd00e5d9021809e7f9a00d756d05d51f41991fe63e2d796800733` |
| [source/frontend/src/features/administration/pages/ModerationLogPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModerationLogPage.tsx) | `b42f2cff48b4e5342e961d2946fae8e11826a083af632f27a4026b2081d1b808` |
| [source/frontend/src/features/administration/pages/ModReportCasePage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReportCasePage.tsx) | `feaa2f5591682fa1cb6c1713b6f5ebe131245b46c9070131f43ca347c1fcc9bd` |
| [source/frontend/src/features/administration/pages/ModReportsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReportsPage.tsx) | `b2266046f5ba834ac52e9ef3a483b129a663b6c82cf3339dc6ccedbc989bc617` |
| [source/frontend/src/features/administration/pages/ModReviewQueuePage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModReviewQueuePage.tsx) | `db9de3c652f6d8c61adb2ffca1ace481e6ee043bd190dc2c269d23c9737a3237` |
| [source/frontend/src/features/administration/pages/ModUserSanctionsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/ModUserSanctionsPage.tsx) | `31417750c27aefbad27e085852d4f87a6d7970be7bc57daedd069e7c802a097c` |
| [source/frontend/src/features/administration/pages/MyAppealsPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/MyAppealsPage.tsx) | `0b942fd158ecba5a34ae94e429ecefe7085e6189b3ba7f48936bca594530b0b1` |
| [source/frontend/src/features/administration/pages/NewAppealPage.tsx](../../../../../../../source/frontend/src/features/administration/pages/NewAppealPage.tsx) | `454ace07e133e8b3e6f985ee6104f1be083229714c11e8efa70753a7520e3068` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop--dark.dc.html) | `9d403f02af856f70f53b5f90a7ea42a5e803dafa8b99f5324aa16bf3af572ce5` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop.dc.html) | `a7a0007d7210ac09e94ba2e3ede29396b5574e9d0369c1fbf392d2464efc064d` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--forbidden--desktop.dc.html) | `0d1c03517fc61015688262e016d4d0c95cf7f414ba3020cbe0f12383fca88f04` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--group--desktop.dc.html) | `dcdda3fb64e09ab14498e25a21afbe58d7455dc98d6b21ad9bf5dc659df31c5e` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--submitted--desktop.dc.html) | `d9d8b091136a7bec7c8410c0603850cf3a6fc4dc46d19940c30f949fd5856c1a` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation--desktop.dc.html) | `6b9457433452732b0d3a8fe2284811f16d6c7708b622ad7e2c0c4bc8556e67ec` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation-image--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation-image--desktop.dc.html) | `741236935d0af34e0fc1695ada111d82bde8d4df8c0b2445a8b74b5162dd192f` |

### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
