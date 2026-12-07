# Xem mức cảnh cáo và hạn thử thách — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Dữ liệu chế tài trong phạm vi được phép; public profile không được lộ warning details.

Boundary cụ thể: `MyWarningPanel`; route và trạng thái theo handoff, kiểm quyền lại ở server.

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
| level / deadline / restrictions | out | MyWarningView{count, level, probationEndsAt, restrictions}; hiển thị UTC+7, không công khai trên profile/post/comment. |
| load / refresh | sub | Account SettingsPage nhúng panel; own identity từprincipal, không userid query. |
| empty / warned | out | Sạch/đang thử thách từ read model hiện thời; loading/error không dùng số 0 giả. |

### SC-M08-012 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở thông tin mức cảnh cáo và thử thách của mình. | target=U-LAN; số lần 3/MEDIUM; hạn 19/11/2026 10:00+07 | M2 | FR-M08-13.01 |
| M2 | SYSTEM | Hệ thống xác nhận chính chủ, trả mức hiện tại và thời điểm kết thúc thử thách theo giờ Việt Nam, các hạn chế tương ứng. Không công khai mức trên bài, bình luận hoặc hồ sơ cho người khác; MEDIUM không tạo bài mới, vẫn bình luận, feed không bị hạ vì mức cảnh cáo. | Lan MEDIUM; hạn 19/11 10:00+07; chỉ Lan và staff đủ quyền được xem | END:SUCCESS | FR-M08-13.01, FR-M08-13.02, FR-M08-13.03, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống xác nhận chính chủ, trả mức hiện tại và thời điểm kết thúc thử thách theo giờ Việt Nam, các hạn chế tương ứng. Không công khai mức trên bài, bình luận hoặc hồ sơ cho người khác; MEDIUM không tạo bài mới, vẫn bình luận, feed không bị hạ vì mức cảnh cáo. Dữ liệu kết quả theo bước: Lan MEDIUM; hạn 19/11 10:00+07; chỉ Lan và staff đủ quyền được xem |
| E1.1 | REJECTED | Hệ thống từ chối trả mức/hạn người khác cho User, kể cả xem hồ sơ/bài/bình luận. Dữ liệu kết quả theo bước: actor U-LAN; target U-BINH |
| E2.1 | SUCCESS | Hệ thống xác nhận chính chủ và trả HEAVY/hạn hiện tại. Không tạo bài/bình luận mới; vẫn sửa/xóa nội dung cũ theo owner, vote, báo cáo; search Liên quan nhân 0.5 và loại BXH công khai, không hạ feed chỉ vì HEAVY. Dữ liệu kết quả theo bước: Lan 5/HEAVY; hạn 24/11 10:00+07; riêng tư |
| E3.1 | SUCCESS | Hệ thống xác nhận chính chủ rồi trả mức Sạch theo số lần hiện hành 0, không tạo hạn thử thách mới từ thao tác xem. Dữ liệu kết quả theo bước: Lan 0/Sạch; không suy xóa record cảnh cáo lịch sử |
| E4.2 | REJECTED | Hệ thống từ chối chức năng yêu cầu người dùng đã đăng nhập; không lưu báo cáo hoặc trả mức cảnh cáo riêng tư. Dữ liệu kết quả theo bước: Không tạo báo cáo/quan hệ quyền từ ID |
| E5.2 | SUCCESS | Hệ thống kiểm staff/phạm vi được phép, trả MEDIUM và hạn hiện tại của Bình chỉ cho staff; không công khai lên bài, bình luận/hồ sơ hoặc thay mức. Dữ liệu kết quả theo bước: Bình MEDIUM; hạn 19/11 10:00+07; dữ liệu không thuộc actor đang xem |
| E6.2 | SUCCESS | Hệ thống kiểm staff/phạm vi được phép, trả MEDIUM và hạn hiện tại của Bình chỉ cho staff; không công khai lên bài, bình luận/hồ sơ hoặc thay mức. Dữ liệu kết quả theo bước: Bình MEDIUM; hạn 19/11 10:00+07; dữ liệu không thuộc actor đang xem |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class MyWarningPanel {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -fieldErrors Map~String_String~
        -view MyWarningView nullable
        +load(input) Promise~MyWarningView~
      }
    }
    namespace API {
      class AdministrationApi {
        +load(input) Promise~MyWarningView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class MyWarningView {
        +count int
        +level WarningLevel
        +probationEndsAt Instant nullable
        +restrictions List~Action~
      }
    }
    MyWarningPanel --> AdministrationApi
    AdministrationApi --> SharedApi
    MyWarningPanel --> MyWarningView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M08-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop--dark.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Mức hiện tại”.
- [SCR-M08-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Mức hiện tại”.
- [SCR-M08-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--empty--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Mức hiện tại”, “Bạn chưa bị cảnh cáo lần nào”.
- [SCR-M08-05--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--warned--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Mức hiện tại”.
- [SCR-M01-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop--dark.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”, “Mật khẩu mới”.
- [SCR-M01-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”, “Mật khẩu mới”.
- [SCR-M01-07--google--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--google--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Đăng nhập”, “Vô hiệu hóa tài khoản”, “Vô hiệu hóa tài khoản”.
- [SCR-M01-07--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--mod--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “M”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Vai trò”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”.
- [SCR-M01-07--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”, “Mật khẩu mới”.
- [SCR-M01-07--validation-new--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation-new--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”, “Mật khẩu mới”.
- [SCR-M01-07--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--warned--desktop.dc.html): đã đọc control/label: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Cài đặt tài khoản”, “Tài khoản”, “Mức cảnh cáo”, “Xem mức cảnh cáo”, “Đăng nhập”, “Đổi mật khẩu”, “Mật khẩu hiện tại”.

## 4. Server: declaring owner, implementation và entity

Boundary là `MeSanctionController`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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

      }
    }
    namespace Entry {
      class MeSanctionController {
        +execute(principal,input) MyWarningView
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) MyWarningView
      }
      class SanctionService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) MyWarningView
      }
      class SanctionServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan

      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserWarningQueryService {
        +current(actorId Long, now Instant) MyWarningView
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    SanctionServiceImpl ..|> SanctionService
    ModerationWorkflowService --> SanctionService
    ModerationWorkflowService --> UserAccessService
    ModerationWorkflowService --> UserWarningQueryService
    MeSanctionController --> ModerationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `load` — `GET /api/v1/me/warnings` | `empty` | `MyWarningView` | Xem mức cảnh cáo của tôi |

Controller `ModSanctionController` không phù hợp /me: bổ sung `MeSanctionController` nhỏ cho GET own, không gán endpoint staff. 200 DTO{count:number, level:CLEAN|LIGHT|MEDIUM|HEAVY, probationEndsAt:Instant|null, restrictions:Action[]};401 không phiên. Không profile của người khác. Query không audit/notification. Nếu source Common read lazy decay cần owner transaction thật, không Save giả trong query. Invalidate own warning khi nhận notification chế tài hoặc query refetch, không tự suy count từ notification.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → MyWarningView`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `SanctionService.plan(actor ActorContext, input FlowInput) → MyWarningView`: Điểm vào SanctionService nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserWarningQueryService.current(actorId Long, now Instant) → MyWarningView`: Đọc UserWarningStatus qua owner, xét deadline theo contract decay, không serialize historical warning cho others. Restriction mapping LIGHT/MEDIUM/HEAVY theo FR, feed không tự hạ vì warning.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as MyWarningPanel
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Xem mức cảnh cáo của tôi
    U->>P: load(input)
    P->>A: load(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/me/warnings
    alt valid result
    S-->>H: MyWarningView
    H-->>A: typed data
    A-->>P: MyWarningView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Xem mức cảnh cáo của tôi; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/me/warnings; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

<!-- sequence-steps:authored:end -->

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as MeSanctionController
    participant C1 as ModerationWorkflowService
    participant C2 as SanctionService
    participant C3 as UserAccessService
    participant C4 as UserWarningQueryService
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    C1->>C4: current(actorId Long, now Instant)
    C4-->>C1: MyWarningView
    C1-->>E: MyWarningView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu SanctionService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. SanctionService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Đọc UserWarningStatus qua owner, xét deadline theo contract decay, không serialize historical warning cho others. Restriction mapping LIGHT/MEDIUM/HEAVY theo FR, feed không tự hạ vì warning.

7. `UserWarningQueryService` trả MyWarningView cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M08-012

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Lan yêu cầu mức cảnh cáo người khác | E1.1 | FR-M08-13.02, FR-M08-13.03, BR-M08-32 |
| E2 | system | M2 | Mức hiện tại là HEAVY | E2.1 | FR-M08-13.01, FR-M08-13.02, FR-M08-13.03, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43 |
| E3 | system | M2 | Không còn cảnh cáo hiện hành | E3.1 | FR-M08-13.01, BR-M08-28, BR-M08-30, BR-M08-32 |
| E4 | system | M1 | ACT-001 — Guest yêu cầu chức năng cần tài khoản. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M08-13.01, FR-M08-13.02, BR-M08-01, BR-M08-32 |
| E5 | system | M1 | ACT-008 — Mod Mai xem mức của người dùng Bình theo quyền staff, không coi là dữ liệu công khai. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M08-04.05, FR-M08-13.02, FR-M08-13.03, BR-M08-32 |
| E6 | system | M1 | ACT-007 — Admin An xem mức của người dùng Bình theo quyền staff, không coi là dữ liệu công khai. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M08-04.05, FR-M08-13.02, FR-M08-13.03, BR-M08-32 |

#### SC-M08-012/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống từ chối trả mức/hạn người khác cho User, kể cả xem hồ sơ/bài/bình luận. — actor U-LAN; target U-BINH — END:REJECTED — FR-M08-13.02, FR-M08-13.03, BR-M08-32 |

#### SC-M08-012/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống xác nhận chính chủ và trả HEAVY/hạn hiện tại. Không tạo bài/bình luận mới; vẫn sửa/xóa nội dung cũ theo owner, vote, báo cáo; search Liên quan nhân 0.5 và loại BXH công khai, không hạ feed chỉ vì HEAVY. — Lan 5/HEAVY; hạn 24/11 10:00+07; riêng tư — END:SUCCESS — FR-M08-13.01, FR-M08-13.02, FR-M08-13.03, BR-M08-28, BR-M08-29, BR-M08-31, BR-M08-32, BR-M08-43 |

#### SC-M08-012/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống xác nhận chính chủ rồi trả mức Sạch theo số lần hiện hành 0, không tạo hạn thử thách mới từ thao tác xem. — Lan 0/Sạch; không suy xóa record cảnh cáo lịch sử — END:SUCCESS — FR-M08-13.01, BR-M08-28, BR-M08-30, BR-M08-32 |

#### SC-M08-012/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-001 | Guest chọn xem mức cảnh cáo và hạn thử thách được phép. — Không có phiên; chưa phát sinh dữ liệu nghiệp vụ — E4.2 — FR-M08-13.01 |
| E4.2 | SYSTEM | Hệ thống từ chối chức năng yêu cầu người dùng đã đăng nhập; không lưu báo cáo hoặc trả mức cảnh cáo riêng tư. — Không tạo báo cáo/quan hệ quyền từ ID — END:REJECTED — FR-M08-13.01, FR-M08-13.02, BR-M08-01, BR-M08-32 |

#### SC-M08-012/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-008 | Mod Mai yêu cầu xem mức cảnh cáo/hạn thử thách của Bình. — target U-BINH USER; MEDIUM, hạn 19/11 10:00+07 — E5.2 — FR-M08-04.05, FR-M08-13.02 |
| E5.2 | SYSTEM | Hệ thống kiểm staff/phạm vi được phép, trả MEDIUM và hạn hiện tại của Bình chỉ cho staff; không công khai lên bài, bình luận/hồ sơ hoặc thay mức. — Bình MEDIUM; hạn 19/11 10:00+07; dữ liệu không thuộc actor đang xem — END:SUCCESS — FR-M08-04.05, FR-M08-13.02, FR-M08-13.03, BR-M08-32 |

#### SC-M08-012/E6 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E6.1 | ACT-007 | Admin An yêu cầu xem mức cảnh cáo/hạn thử thách của Bình. — target U-BINH USER; MEDIUM, hạn 19/11 10:00+07 — E6.2 — FR-M08-04.05, FR-M08-13.02 |
| E6.2 | SYSTEM | Hệ thống kiểm staff/phạm vi được phép, trả MEDIUM và hạn hiện tại của Bình chỉ cho staff; không công khai lên bài, bình luận/hồ sơ hoặc thay mức. — Bình MEDIUM; hạn 19/11 10:00+07; dữ liệu không thuộc actor đang xem — END:SUCCESS — FR-M08-04.05, FR-M08-13.02, FR-M08-13.03, BR-M08-32 |

## 10. AUT và rule đầu vào

### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M08-04.05 | Khi Mod hoặc Admin mở một vụ, hệ thống phải hiển thị mức cảnh cáo hiện tại của người bị báo cáo. |
| FR-M08-13.01 | Hệ thống phải cho người dùng xem mức cảnh cáo hiện tại và thời điểm kết thúc thời gian thử thách của chính mình. |
| FR-M08-13.02 | Nếu người xem khác chính người đó và không có vai trò Mod hoặc Admin, hệ thống phải không hiển thị mức cảnh cáo của người đó (BR-M08-32). |
| FR-M08-13.03 | Hệ thống phải không hiển thị mức cảnh cáo trên bài viết, bình luận, hồ sơ (BR-M08-32). |
| BR-M08-01 | Ràng buộc |
| BR-M08-28 | Tính toán |
| BR-M08-29 | Ràng buộc |
| BR-M08-30 | Kích hoạt |
| BR-M08-31 | Ràng buộc |
| BR-M08-32 | Ràng buộc |
| BR-M08-43 | Ràng buộc |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Chính chủ thấy MEDIUM deadline UTC+7, không tạo post nhưng còn bình luận, feed ranking giữ nguyên.
- IMP-02: Đổi account/xuất phiên xóa cache; outsider không đọc mức qua query id.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop--dark.dc.html) | `411d75e2b9b3ea1b23c4e4e8cceeed8886f9e19e21083ceac0ca8358494611f3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop.dc.html) | `648e4b68c12bd7ea8a22f1b7c9797cb1e45054cd15bb781241936efc174395fa` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--empty--desktop.dc.html) | `ea0fe870c1ce1111d1bb4e29fe89bb077d2f4b1754f5a552a6d9c79e3ae578a3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-05--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--warned--desktop.dc.html) | `fbffd27b29436317b3b27b6e2296a4537343568f06b183c2c0c5e334e95fecb3` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop--dark.dc.html) | `1142bf16234f562847d0b30696591fe517b762a8b2df01d6a69b5b4090bab6ce` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--default--desktop.dc.html) | `8ee405c0bbb3eaec1ce71f1a301bbad455f2ba5baac16df539655cc226a2fcb2` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--google--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--google--desktop.dc.html) | `d257db4477ca9a3ec8c71f404b2a46b32ed9fd2221c226966cec9b53576890d1` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--mod--desktop.dc.html) | `6d5205cbe7417f216f7a378a4b19a6140ae5cc6a820efc36a4323b3267ba4091` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation--desktop.dc.html) | `51d16051fd4a98f4a2430726fff325dadd818f29fda43f380949065d5f991816` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation-new--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--validation-new--desktop.dc.html) | `929ff25afcd8c99511ce188fd3799a1b0904952f367dd8b96adc4d28ee5b70d6` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M01-07--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-07--warned--desktop.dc.html) | `2d87dc41ed142e9ad2b51fc66a0bf9a227c8d545099a335d2e59189b4a3d5d33` |

### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
