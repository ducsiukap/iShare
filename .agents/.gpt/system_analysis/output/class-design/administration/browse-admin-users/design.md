# Tra cứu người dùng và hành động quản trị — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Filters/paging, current role/account và danh sách action có quyền; không ban bằng endpoint không context.

Boundary cụ thể: `AdminUsersPage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

FR giữ trạng thái đã chốt; US/SC giữ trạng thái chờ duyệt/đang soạn theo header nguồn bên dưới. ARCH v 0.11, ADR-001/003 và PLAN-002 quyết định ownership. Signatures/DTO/mutators/index bổ sung là thiết kế cần implement, không khẳng định entity skeleton đã có service.

### Metadata M10

```text
---
module: M10
ten_module: Admin Panel
ma_tai_lieu: FR-M10
phien_ban: 1.4
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M10 Admin Panel

| Mã tài liệu | FR-M10 |
|---|---|
| Dự án | iShare |
| Module | M10 — Admin Panel |
| Trạng thái | Đã chốt |
| Phiên bản | 1.4 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì đ
# Phân tích use case — M10 Admin Panel

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; viết tiếng Việt, giữ thuật ngữ cần thiết.

Đầu ra gồm **4 UC chính, 18 UC con**, đặc tả, truy vết và 5 sơ đồ SVG: tổng quan module và một detail cho mỗi core. UC002 là hợp đồng gửi đề xuất abstract, được hai ca Mod/Admin chuyên biệt hóa; dấu ADMIN gốc là đ
# Kịch bản nghiệp vụ — M10 Admin Panel

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: chuyển FR + phân tích UC thành hành trình actor thực hiện chức năng với iShare đến kết quả, có dữ liệu và ngoại lệ. Dùng bảng kiểm kê để đọc theo nhóm core–sub, các SC sáu phần để đi từng đường và nguồn/truy vết để review.

**Phạm vi:
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| query / role / status | in | string/UserRole|null/AccountStatus|null; không debounce hay limit 3 của public suggestion mặc định. |
| rows / selected user | out | Admin User View{id, username, displayName, role, status, isRoot, allowed Actions}; click không đổi role. |
| role actions / moderation log | sub | Proposal/demote/revoke handoff đúng flow; Mod action link không bypass sc op eM08. |

### SC-M10-001 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Bảo mở quản lý người dùng, nhập mai và lọc MODERATOR. | query=mai; role=MODERATOR; tập mẫu có Mai Nguyen/mai_nguyen và Lan/lan USER | M2 | FR-M10-01.03, FR-M10-01.04, BR-M10-29 |
| M2 | SYSTEM | Hệ thống kiểm ADMIN; tìm theo username/tên hiển thị, chuỗi ở bất kỳ vị trí, không phân biệt hoa/thường và dấu, khớp sai nhẹ theo M06, kết quả giống hơn trước; áp lọc MODERATOR. Trả trường nguồn, không lấy giới hạn 3/debounce hay tập công khai M06 sang quản trị. | Mai Nguyen; username=mai_nguyen; MODERATOR; ACTIVE; không nhãn gốc | M3 | FR-M10-01.02, FR-M10-01.03, FR-M10-01.04, FR-M10-01.05, BR-M10-02, BR-M10-29, BR-M06-09 |
| M3 | ACT-007 | Bảo chọn Mai để xem thao tác vai trò áp dụng. | target=U-MAI MODERATOR; Bảo ADMIN không gốc | M4 | FR-M10-01.01 |
| M4 | SYSTEM | Hệ thống kiểm quyền/ngữ cảnh target hiện tại, trả thao tác giáng cấp Mod và lối Xem thao tác theo nhật ký M08; không phong vai trò hoặc giáng cấp chỉ vì chọn người. Quyền gốc mới có thêm khả năng đề xuất/thu hồi Admin theo đúng target. | Mai vẫn MODERATOR; Bảo không có quyền gửi/thu hồi Admin; không ghi log Admin cho việc xem | END:SUCCESS | FR-M10-01.01, FR-M10-01.05, FR-M10-01.06, FR-M10-14.08, BR-M10-02, BR-M10-11, BR-M10-29, BR-M10-30 |

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm quyền/ngữ cảnh target hiện tại, trả thao tác giáng cấp Mod và lối Xem thao tác theo nhật ký M08; không phong vai trò hoặc giáng cấp chỉ vì chọn người. Quyền gốc mới có thêm khả năng đề xuất/thu hồi Admin theo đúng target. Dữ liệu kết quả theo bước: Mai vẫn MODERATOR; Bảo không có quyền gửi/thu hồi Admin; không ghi log Admin cho việc xem |
| E1.1 | SUCCESS | Hệ thống kiểm ADMIN, áp cách khớp M06 và lọc vai trò rồi trả danh sách rỗng; không gán thêm trạng thái lọc hoặc tạo tài khoản. Dữ liệu kết quả theo bước: query=zzq_nomatch; role=MODERATOR; results=[] |
| E2.4 | SUCCESS | Hệ thống trả khả năng Thu hồi Admin cho An theo đúng loại đích; không dùng Giáng cấp Mod cho Admin hoặc đổi role chỉ vì chọn. Điều kiện phải kiểm lại lúc thực hiện thao tác. Dữ liệu kết quả theo bước: Bảo vẫn ADMIN; gốc có quyền riêng, không ghi log vì xem |
| E3.2 | SUCCESS | Hệ thống kiểm quyền Admin đối với nhật ký kiểm duyệt M08, mở và trả tập được lọc người làm=Mai, có người làm/thao tác/target/lý do/thời điểm. Không tạo màn/chỉ số hiệu suất mới hoặc dùng nhật ký Admin thay nhật ký kiểm duyệt. Dữ liệu kết quả theo bước: Filter Mai; dòng mẫu Mai/ẩn P88/Quấy rối/T−1 ngày; chỉ thao tác Mai trong snapshot, chưa giáng cấp |
| E4.4 | SUCCESS | Hệ thống trả khả năng Đề xuất làm Mod; gửi thật vẫn phải kiểm đủ điều kiện khi thực hiện. Không cấp quyền Đề xuất Admin cho Bảo hoặc phong Mod chỉ vì chọn. Dữ liệu kết quả theo bước: Lan vẫn USER; Bảo không gốc; không log vì xem |
| E5.4 | SUCCESS | Hệ thống không cung cấp khả năng thu hồi/giáng Mod áp lên An gốc; giữ thông tin chỉ đọc, không đổi role hoặc ghi log xem. Quy tắc bảo vệ gốc vẫn áp khi có yêu cầu trực tiếp. Dữ liệu kết quả theo bước: An giữ ADMIN gốc; Bảo không được thu hồi Admin; không phát sinh thay đổi role |
| E6.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |
| E7.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |
| E8.2 | REJECTED | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. Dữ liệu kết quả theo bước: Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class AdminUsersPage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -fieldErrors Map~String_String~
        -view AdminUserView nullable
        +search(input) Promise~AdminUserPage~
        +detail(input) Promise~AdminUserView~
      }
    }
    namespace API {
      class AdministrationApi {
        +search(input) Promise~AdminUserPage~
        +detail(input) Promise~AdminUserView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class AdminUserView {
        +id Long
        +username String
        +displayName String
        +role UserRole
        +status AccountStatus
        +isRoot boolean
        +allowedActions List~Action~
      }
    }
    AdminUsersPage --> AdministrationApi
    AdministrationApi --> SharedApi
    AdminUsersPage --> AdminUserView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M10-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop--dark.dc.html): đã đọc control/label: “H”, “Người dùng”, “Tìm người dùng”, “Vai trò”.
- [SCR-M10-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop.dc.html): đã đọc control/label: “H”, “Người dùng”, “Tìm người dùng”, “Vai trò”.
- [SCR-M10-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--loading--desktop.dc.html): đã đọc control/label: “H”, “Người dùng”, “Tìm người dùng”, “Vai trò”.
- [SCR-M10-01--no-result--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--no-result--desktop.dc.html): đã đọc control/label: “H”, “Người dùng”, “Tìm người dùng”, “Vai trò”, “Không tìm thấy người dùng “ngocanh””.
- [SCR-M10-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”, “Đề xuất làm Admin”.
- [SCR-M10-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”, “Đề xuất làm Admin”.
- [SCR-M10-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html): đã đọc control/label: “H”, “Bảo”, “Thao tác vai trò”, “Thu hồi Admin”.
- [SCR-M10-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html): đã đọc control/label: “H”, “Phạm Ngọc Lan”, “Thao tác vai trò”, “Đề xuất làm Mod”.
- [SCR-M10-02--target-admin-by-root--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html): đã đọc control/label: “A”, “Bảo”, “Thao tác vai trò”, “Thu hồi Admin”.
- [SCR-M10-02--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html): đã đọc control/label: “H”, “Minh”, “Thao tác vai trò”, “Giáng cấp về USER”, “Xem thao tác”.

## 4. Server: declaring owner, implementation và entity

Boundary là `AdminUserController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
        +proposal Proposal nullable
      }
    }
    namespace Entry {
      class AdminUserController {
        +execute(principal,input) AdminUserView
      }
    }
    namespace Service {
      class AdministrationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) AdminUserView
      }
      class RoleService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
      class AdministrationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) AdminUserView
      }
      class RoleServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
    }
    namespace Entities {
      class Proposal {
        -Long id
        -ProposalType type
        -Instant sentAt
        -ProposalStatus status
        -User sender
        -User nominee
        -Notification notificationByProposal
        +Proposal(ProposalType type, Instant sentAt, ProposalStatus status, User sender, User nominee)
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAdminQueryService {
        +search(actor ActorContext, filter AdminUserFilter, page PageInput) AdminUserPage
      }
      class RootAdminGuard {
        +allowedActions(actor ActorContext, target AdminUserView) List~Action~
      }
    }
    AdministrationWorkflowServiceImpl ..|> AdministrationWorkflowService
    RoleServiceImpl ..|> RoleService
    AdministrationWorkflowService --> RoleService
    AdministrationWorkflowService --> UserAccessService
    AdministrationWorkflowService --> UserAdminQueryService
    AdministrationWorkflowService --> RootAdminGuard
    AdminUserController --> AdministrationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `search` — `GET /api/v1/admin/users?query=&role=&status=&page=` | `AdminUserFilter` | `AdminUserPage` | Tìm người dùng quản trị |
| `detail` — `GET /api/v1/admin/users/{id}` | `userId Long` | `AdminUserView` | Xem thao tác vai trò |

Controller `AdminUserController`; GET200, non ADMIN403. Pagination giới hạn kỹ thuật proposed 20, max 100 không đổi luật public suggestion. DTO trả trường nguồn không email/secret/session. Fuzzy threshold/tie đang GAP M01006/M06, không chốt số điểm. State filter theo owner không foreign User Repo; tên API bổ sung User Admin Query Service phải implement Userowner. Chọn row không log/đổi role.

## 6. Call order, transaction và failure

1. `AdministrationWorkflowService.execute(actor ActorContext, input FlowInput) → AdminUserView`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `RoleService.plan(actor ActorContext, input FlowInput) → AdminUserView`: Điểm vào Role Service nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAdminQueryService.search(actor ActorContext, filter AdminUserFilter, page PageInput) → AdminUserPage`: Userowner query username/displayName contains không hoa/dấu, fuzzy theo M06. KhôngcopypulicACTIVE/setup filter, không khẳng định DELETED khi GAP005 chưa chốt.

5. `RootAdminGuard.allowedActions(actor ActorContext, target AdminUserView) → List~Action~`: ADMIN ordinary propose Mod/demote; root mới proposal Admin/revoke Admin; root không thu hồi/từ chức. Allowed Actions chỉ UX, command recheck.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as AdminUsersPage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Tìm người dùng quản trị
    U->>P: search(input)
    P->>A: search(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/admin/users?query=&role=&status=&page=
    alt valid result
    S-->>H: AdminUserPage
    H-->>A: typed data
    A-->>P: AdminUserPage
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Xem thao tác vai trò
    U->>P: detail(input)
    P->>A: detail(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/admin/users/{id}
    alt valid result
    S-->>H: AdminUserView
    H-->>A: typed data
    A-->>P: AdminUserView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Tìm người dùng quản trị; page lấy Admin User Filter từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/admin/users?query=&role=&status=&page=; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Xem thao tác vai trò; page lấy userId Long từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng GET /api/v 1/admin/users/{id}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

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
    participant E as AdminUserController
    participant C1 as AdministrationWorkflowService
    participant C2 as RoleService
    participant C3 as UserAccessService
    participant C4 as UserAdminQueryService
    participant C5 as RootAdminGuard
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt query request only
    C1->>C4: search(actor ActorContext, filter AdminUserFilter, page PageInput)
    C4-->>C1: AdminUserPage
    end
    C1->>C5: allowedActions(actor ActorContext, target AdminUserView)
    C5-->>C1: List~Action~
    C1-->>E: AdminUserView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu RoleService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. RoleService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Userowner query username/displayName contains không hoa/dấu, fuzzy theo M06. KhôngcopypulicACTIVE/setup filter, không khẳng định DELETED khi GAP005 chưa chốt.

7. `UserAdminQueryService` trả Admin UserPage cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. ADMIN ordinary propose Mod/demote; root mới proposal Admin/revoke Admin; root không thu hồi/từ chức. Allowed Actions chỉ UX, command recheck.

9. `RootAdminGuard` trả List~Action~ cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

10. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M10-001

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Không có tài khoản khớp tên và vai trò trong tập được tra cứu | E1.1 | FR-M10-01.02, FR-M10-01.03, FR-M10-01.04, FR-M10-01.05, BR-M10-29, BR-M06-09 |
| E2 | user-choice | M1 | An ADMIN gốc tìm Admin và chọn một người để xem khả năng thu hồi | E2.1 | FR-M10-01.03, FR-M10-01.04, BR-M10-29, FR-M10-01.02, FR-M10-01.05, BR-M06-09, FR-M10-01.01, FR-M10-08.02, FR-M10-08.03, FR-M10-08.04, FR-M10-08.05, FR-M10-14.08, BR-M10-10, BR-M10-11 |
| E3 | user-choice | M3 | Bảo chọn Xem thao tác của Mai thay vì thao tác đổi role | E3.1 | FR-M10-01.06, BR-M10-30, FR-M08-17.01, FR-M08-17.06 |
| E4 | user-choice | M1 | Bảo lọc USER, chọn Lan và nhận thao tác đề xuất Mod phù hợp | E4.1 | FR-M10-01.03, FR-M10-01.04, BR-M10-29, FR-M10-01.02, FR-M10-01.05, BR-M06-09, FR-M10-01.01, FR-M10-02.09, FR-M10-07.07, FR-M10-14.08, BR-M10-11 |
| E5 | user-choice | M1 | Bảo chỉ lọc ADMIN và xem nhãn gốc trong tập năm Admin giả lập | E5.1 | FR-M10-01.03, FR-M10-01.04, BR-M10-29, FR-M10-01.02, FR-M10-01.05, FR-M10-01.01, FR-M10-08.04, FR-M10-08.05, FR-M10-14.08, BR-M10-10, BR-M10-11 |
| E6 | system | M1 | ACT-001 — Guest chưa có phiên. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M10-01.02, BR-M10-02 |
| E7 | system | M1 | ACT-002 — User thường. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M10-01.02, BR-M10-02 |
| E8 | system | M1 | ACT-008 — Mod hệ thống (kể cả Owner/Group Mod/Admin nhóm chat nhưng không ADMIN hệ thống). Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M10-01.02, BR-M10-02 |

#### SC-M10-001/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm ADMIN, áp cách khớp M06 và lọc vai trò rồi trả danh sách rỗng; không gán thêm trạng thái lọc hoặc tạo tài khoản. — query=zzq_nomatch; role=MODERATOR; results=[] — END:SUCCESS — FR-M10-01.02, FR-M10-01.03, FR-M10-01.04, FR-M10-01.05, BR-M10-29, BR-M06-09 |

#### SC-M10-001/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | ACT-007 | An tìm bao và lọc ADMIN trong quản lý người dùng. — An ADMIN gốc; Bảo ADMIN không gốc — E2.2 — FR-M10-01.03, FR-M10-01.04, BR-M10-29 |
| E2.2 | SYSTEM | Hệ thống kiểm ADMIN và tìm/lọc đúng tên, trả username/tên/role/trạng thái, gắn nhãn gốc cho An nếu kết quả có An; không giới hạn theo tìm công khai. — Bảo/bao.admin/ADMIN/ACTIVE, không gốc — E2.3 — FR-M10-01.02, FR-M10-01.03, FR-M10-01.04, FR-M10-01.05, BR-M10-29, BR-M06-09 |
| E2.3 | ACT-007 | An chọn Bảo để xem thao tác áp dụng. — An gốc, target Bảo ADMIN không gốc — E2.4 — FR-M10-01.01 |
| E2.4 | SYSTEM | Hệ thống trả khả năng Thu hồi Admin cho An theo đúng loại đích; không dùng Giáng cấp Mod cho Admin hoặc đổi role chỉ vì chọn. Điều kiện phải kiểm lại lúc thực hiện thao tác. — Bảo vẫn ADMIN; gốc có quyền riêng, không ghi log vì xem — END:SUCCESS — FR-M10-01.01, FR-M10-08.02, FR-M10-08.03, FR-M10-08.04, FR-M10-08.05, FR-M10-14.08, BR-M10-10, BR-M10-11 |

#### SC-M10-001/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-007 | Bảo chọn Xem thao tác của Mai. — U-MAI MODERATOR đã chọn; actor Bảo ADMIN — E3.2 — FR-M10-01.06 |
| E3.2 | SYSTEM | Hệ thống kiểm quyền Admin đối với nhật ký kiểm duyệt M08, mở và trả tập được lọc người làm=Mai, có người làm/thao tác/target/lý do/thời điểm. Không tạo màn/chỉ số hiệu suất mới hoặc dùng nhật ký Admin thay nhật ký kiểm duyệt. — Filter Mai; dòng mẫu Mai/ẩn P88/Quấy rối/T−1 ngày; chỉ thao tác Mai trong snapshot, chưa giáng cấp — END:SUCCESS — FR-M10-01.06, BR-M10-30, FR-M08-17.01, FR-M08-17.06 |

#### SC-M10-001/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-007 | Bảo tìm lan và lọc USER. — Bảo ADMIN không gốc; Lan USER ACTIVE SETUP_COMPLETED — E4.2 — FR-M10-01.03, FR-M10-01.04, BR-M10-29 |
| E4.2 | SYSTEM | Hệ thống kiểm ADMIN, tìm/lọc đúng tên và trả đủ trường của Lan; chưa gọi bộ kiểm gửi đề xuất hoặc đổi role. — username=lan; tên Lan; USER; ACTIVE; không nhãn gốc — E4.3 — FR-M10-01.02, FR-M10-01.03, FR-M10-01.04, FR-M10-01.05, BR-M10-29, BR-M06-09 |
| E4.3 | ACT-007 | Bảo chọn Lan để xem thao tác áp dụng. — Bảo không gốc, Lan USER — E4.4 — FR-M10-01.01 |
| E4.4 | SYSTEM | Hệ thống trả khả năng Đề xuất làm Mod; gửi thật vẫn phải kiểm đủ điều kiện khi thực hiện. Không cấp quyền Đề xuất Admin cho Bảo hoặc phong Mod chỉ vì chọn. — Lan vẫn USER; Bảo không gốc; không log vì xem — END:SUCCESS — FR-M10-01.01, FR-M10-02.09, FR-M10-07.07, FR-M10-14.08, BR-M10-11 |

#### SC-M10-001/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-007 | Bảo mở quản lý người dùng và lọc ADMIN, không đưa chuỗi tên. — Tập mẫu: An, Bảo, Chi, Dũng, Em đều ADMIN ACTIVE; chỉ An gốc — E5.2 — FR-M10-01.03, FR-M10-01.04, BR-M10-29 |
| E5.2 | SYSTEM | Hệ thống kiểm ADMIN, áp lọc và trả đủ năm tài khoản trong tập mẫu này, không tự chặn ở ba như tìm công khai M06. Mỗi dòng có username/tên/role/ACTIVE; An hiện nhãn gốc, các dòng khác không gốc. Không khẳng định giới hạn/phân trang hoặc tập trạng thái DELETED. — an.root/An/ADMIN/ACTIVE/gốc; bao.admin/Bảo/ADMIN/ACTIVE; chi.admin/Chi/ADMIN/ACTIVE; dung.admin/Dũng/ADMIN/ACTIVE; em.admin/Em/ADMIN/ACTIVE — E5.3 — FR-M10-01.02, FR-M10-01.04, FR-M10-01.05, BR-M10-29 |
| E5.3 | ACT-007 | Bảo chọn An gốc để xem quyền áp dụng. — Actor Bảo ADMIN không gốc; target An ADMIN gốc — E5.4 — FR-M10-01.01 |
| E5.4 | SYSTEM | Hệ thống không cung cấp khả năng thu hồi/giáng Mod áp lên An gốc; giữ thông tin chỉ đọc, không đổi role hoặc ghi log xem. Quy tắc bảo vệ gốc vẫn áp khi có yêu cầu trực tiếp. — An giữ ADMIN gốc; Bảo không được thu hồi Admin; không phát sinh thay đổi role — END:SUCCESS — FR-M10-01.01, FR-M10-08.04, FR-M10-08.05, FR-M10-14.08, BR-M10-10, BR-M10-11 |

#### SC-M10-001/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-001 | Người yêu cầu chọn tra cứu người dùng và thao tác quản trị áp dụng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E6.2 — FR-M10-01.02, BR-M10-02 |
| E6.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-01.02, BR-M10-02 |

#### SC-M10-001/E7 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E7.1 | ACT-002 | Người yêu cầu chọn tra cứu người dùng và thao tác quản trị áp dụng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E7.2 — FR-M10-01.02, BR-M10-02 |
| E7.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-01.02, BR-M10-02 |

#### SC-M10-001/E8 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E8.1 | ACT-008 | Người yêu cầu chọn tra cứu người dùng và thao tác quản trị áp dụng. — Không có quyền ADMIN hiện hành; biết ID/link không cấp quyền — E8.2 — FR-M10-01.02, BR-M10-02 |
| E8.2 | SYSTEM | Hệ thống kiểm quyền và từ chối vào chức năng quản trị này; không trả dữ liệu ngoài quyền hoặc thực hiện thay đổi/log thành công từ yêu cầu bị từ chối. — Role không ADMIN hoặc chưa xác thực; dữ liệu được bảo toàn — END:REJECTED — FR-M10-01.02, BR-M10-02 |

## 10. AUT và rule đầu vào

### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M08-17.01 | Khi Admin mở nhật ký kiểm duyệt, hệ thống phải hiển thị mọi dòng nhật ký của mọi người làm. |
| FR-M08-17.06 | Khi Admin lọc nhật ký kiểm duyệt theo người làm, hệ thống phải chỉ hiển thị các dòng của người làm đó (BR-M08-41). |
| FR-M10-01.01 | Khi Admin chọn một người dùng trong phần quản lý người dùng, hệ thống phải cho Admin thực hiện các thao tác vai trò áp được cho người đó: đề xuất làm Mod, giáng cấp; với tài khoản ADMIN gốc thêm đề xuất làm Admin, thu hồi vai trò Admin. |
| FR-M10-01.02 | Nếu người chưa đăng nhập hoặc tài khoản không có vai trò ADMIN mở Admin Panel, hệ thống phải từ chối (BR-M10-02). |
| FR-M10-01.03 | Khi Admin tìm người dùng, hệ thống phải tìm theo username hoặc tên hiển thị, khớp như tìm người dùng ở M06 (BR-M10-29). |
| FR-M10-01.04 | Khi Admin lọc theo vai trò USER, MODERATOR hoặc ADMIN, hệ thống phải chỉ hiện người dùng có vai trò đó (BR-M10-29). |
| FR-M10-01.05 | Hệ thống phải hiện ở mỗi người dùng: username, tên hiển thị, vai trò, trạng thái tài khoản; tài khoản ADMIN gốc có nhãn "gốc" (BR-M10-29). |
| FR-M10-01.06 | Khi Admin chọn "Xem thao tác" ở một Mod, hệ thống phải mở nhật ký kiểm duyệt (M08) lọc theo người làm là Mod đó (BR-M10-30). |
| FR-M10-02.09 | Nếu người nhận không ở trạng thái ACTIVE hoặc chưa hoàn tất bước 3 đăng ký, hệ thống phải từ chối đề xuất (BR-M10-05). |
| FR-M10-07.07 | Nếu người gửi có vai trò ADMIN nhưng khác tài khoản ADMIN gốc, hệ thống phải từ chối đề xuất làm Admin (BR-M10-11). |
| FR-M10-08.02 | Nếu tài khoản được chọn không có vai trò ADMIN, hệ thống phải từ chối thu hồi. |
| FR-M10-08.03 | Khi ADMIN gốc thu hồi vai trò Admin của một tài khoản, hệ thống phải đổi vai trò của tài khoản đó thành USER ngay, không cần tài khoản đó đồng ý (BR-M10-11). |
| FR-M10-08.04 | Nếu tài khoản bị chọn là tài khoản ADMIN gốc, hệ thống phải từ chối thu hồi (BR-M10-10). |
| FR-M10-08.05 | Nếu người thao tác có vai trò ADMIN nhưng khác tài khoản ADMIN gốc, hệ thống phải từ chối thu hồi (BR-M10-11). |
| FR-M10-14.08 | Hệ thống phải không ghi vào nhật ký thao tác Admin: việc xem trang; việc nhận, nhả vụ báo cáo hay khiếu nại; thao tác Admin làm như người dùng thường (đăng bài, bình luận, Star) (BR-M10-21). |
| BR-M10-02 | Ràng buộc |
| BR-M10-10 | Sự kiện |
| BR-M10-11 | Ràng buộc |
| BR-M10-29 | Sự kiện |
| BR-M10-30 | Sự kiện |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Admin ordinary vs root khác thao tác, khôngleakrootcredentials.
- IMP-02: Contains không dấu/hoa; search không filter public ACTIVE; DELETED phạm vi để open.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M10-005 | NOTE-M10-05; FR-M10-01.03/04/05; BR-M10-29; BR-M06-09 | Chưa liệt kê riêng tập trạng thái account được tìm quản trị, nhất là DELETED. Giữ cách khớp/role/trường đã chốt; không tự lọc chỉ ACTIVE/xong bước 3, giới hạn ba hoặc khẳng định tập đầy đủ tài khoản đã xóa. Mẫu minh họa các account ACTIVE, điều kiện đề xuất vẫn kiểm riêng. | SC-M10-001 / tập tài khoản được tìm | yes | open | - |

| GAP-SC-M01-006 | FR-M01-14.02, FR-M01-14.12, BR-M01-26, BR-M01-27 | Chưa có ngưỡng “gõ sai nhẹ” hoặc quy tắc phá hòa khi mức khớp bằng nhau. Đây là phần cần đặc tả trước khi dùng dữ liệu bằng điểm để nghiệm thu thứ tự chính xác. Không chặn tương tác tìm/chọn/chèn; giới hạn việc nghiệm thu fuzzy/tie chính xác. | Các scenario gợi ý dùng truy vấn rõ ràng và bộ dữ liệu giả lập được phân biệt độ khớp; không invent điểm số/thuật toán. Không khẳng định thứ tự giữa hai ứng viên hoàn toàn ngang nhau. | yes | open | - |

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop--dark.dc.html) | `4b6626a1a762cc697ecfed1475f5b94243bc3a3ada39bf3d138bb259bc0e906c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--default--desktop.dc.html) | `2599206d560d3805e67ca260f124834f9eb3afed538edaa2c4c8d09bc96cdef7` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--loading--desktop.dc.html) | `52eec89c2d8c4422bc78a74c5661c897cc2e61646f437b9f407e16192cf7009b` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-01--no-result--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-01--no-result--desktop.dc.html) | `bb5ba48136d9411a410b5c8e7831e74e0f99bf606cbbbaa0946f35267de0705c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop--dark.dc.html) | `db09765bcd46ae7016fed41f61d90206ad075be9dc61ff25413e97a5f6f83ed3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--default--desktop.dc.html) | `ecb184b4f0f58e74b48d601ac2ccd7577bbdaa8468cb77724ed15414e4840aa3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--forbidden--desktop.dc.html) | `4f533eaffa8a50ce16e48b34c44de2010c3365eef20acecb26ae19f01d652802` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--pending--desktop.dc.html) | `7fedcd3a3d91e2a1a00116cb6c6da8042f09a6599bf007ded02a49331da367bb` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-admin-by-root--desktop.dc.html) | `64f1f1cd768ae79f42ec8f47a4dbafb8db2c556ab1eceaab321bdffe3e0fe439` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M10-02--target-mod--desktop.dc.html) | `78a7ab220aa58b3183f6b1728ec47333503f5b0277a0c9207ba8da36ddec255c` |

### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
