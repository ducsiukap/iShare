# Bỏ cảnh cáo do AI đã áp dụng — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Kiểm đúng warning gốc/authority, đảo hệ quả đúng lần, không xóa lịch sử.

Boundary cụ thể: `ModUserSanctionsPage`; route và trạng thái theo handoff, kiểm quyền lại ở server.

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
| warnings | out | Warning View[]{id, isIssuedByAi, status, reason, issuedAt, can Remove}; chỉ AI còn hợp lệ có nút. |
| confirm / cancel | sub | Confirm Dialog theo handoff; confirm gửi warning Id từ row, cancel không write; no case/holder requirement. |
| summary | out | Sanctions View warningCount, level, probationEndsAt; sau receipt refetch đúng user, không suy giảm FE. |

### SC-M08-009 — main event và hậu điều kiện

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-008 | Mai chọn bỏ cảnh cáo AI W81 của Bình. | W81 do AI ra, chưa bỏ; Bình 3/MEDIUM; hạn hiện tại 19/11/2026 10:00+07 | M2 | FR-M08-11.01 |
| M2 | SYSTEM | Hệ thống kiểm vai trò staff và cảnh cáo do AI ra, giảm số lần một và tính mức; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log bỏ AI rồi trả kết quả. Không tự hiện lại nội dung đã ẩn, giảm lần lần hai theo kết quả M09 hoặc đặt hạn mới. | Số lần 3→2, MEDIUM→LIGHT; hạn vẫn 19/11 10:00+07; W81 đã bỏ, không xóa; C81 vẫn Bị ẩn; không cần holder | END:SUCCESS | FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54 |

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm vai trò staff và cảnh cáo do AI ra, giảm số lần một và tính mức; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log bỏ AI rồi trả kết quả. Không tự hiện lại nội dung đã ẩn, giảm lần lần hai theo kết quả M09 hoặc đặt hạn mới. Dữ liệu kết quả theo bước: Số lần 3→2, MEDIUM→LIGHT; hạn vẫn 19/11 10:00+07; W81 đã bỏ, không xóa; C81 vẫn Bị ẩn; không cần holder |
| E1.1 | REJECTED | Hệ thống không dùng thao tác bỏ cảnh cáo AI cho record do staff ra; không sửa số lần/record. Dữ liệu kết quả theo bước: W82 issuer=MOD-HOA |
| E2.1 | SUCCESS | Hệ thống kiểm staff/record AI, giảm số lần từ 1 xuống 0, tính mức Sạch; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log rồi trả kết quả. Không tự hiện lại nội dung ẩn. Dữ liệu kết quả theo bước: W81 chưa bỏ→đã bỏ; 1/LIGHT→0/Sạch; hạn hiện tại 16/11 10:00+07 giữ nguyên; khác GAP002 nơi số lần đã 0 trước bỏ |
| E3.2 | SUCCESS | Hệ thống kiểm vai trò staff và cảnh cáo do AI ra, giảm số lần một và tính mức; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log bỏ AI rồi trả kết quả. Không tự hiện lại nội dung đã ẩn, giảm lần lần hai theo kết quả M09 hoặc đặt hạn mới. Dữ liệu kết quả theo bước: Số lần 3→2, MEDIUM→LIGHT; hạn vẫn 19/11 10:00+07; W81 đã bỏ, không xóa; C81 vẫn Bị ẩn; không cần holder |
| E4.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |
| E5.2 | REJECTED | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. Dữ liệu kết quả theo bước: Vai trò không phải ACT-008/ACT-007; không ghi thành công |

## 3. Client: composition, state và class diagram

FE `features/administration` dùng React Query; các page hiện là skeleton. `api.ts/types.ts` hiện chỉ có banner (`BannerView{id, content}`); những API khác dưới đây là bổ sung. Props từ route/ref, current authority từ shared auth; draft input bắt đầu rỗng và chỉ nạp khi mở đúng target. Hidden pending/generation/epoch không gửi làm quyền. Reset khi đổi target/account, bỏ response cũ; clear private DTO khi mất quyền. Mỗi control ở bảng trên có state riêng, disable submit đang chạy, giữ draft khi lỗi validation. View models không dùng JPA graph.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ModUserSanctionsPage {
        -routeRef string
        -viewerEpoch number
        -generation number
        -pending boolean
        -error ApiError nullable
        -reason String
        -fieldErrors Map~String_String~
        -view WarningRemovalReceipt nullable
        +lookup(input) Promise~SanctionsView~
        +remove(input) Promise~WarningRemovalReceipt~
      }
    }
    namespace API {
      class AdministrationApi {
        +lookup(input) Promise~SanctionsView~
        +remove(input) Promise~WarningRemovalReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~Data~
      }
    }
    namespace Models {
      class WarningRemovalReceipt {
        +warningId Long
        +status WarningStatus
        +warningCount int
        +level WarningLevel
        +probationEndsAt Instant nullable
      }
    }
    ModUserSanctionsPage --> AdministrationApi
    AdministrationApi --> SharedApi
    ModUserSanctionsPage --> WarningRemovalReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

- [SCR-M08-07--active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--active--desktop.dc.html): đã đọc control/label: “M”, “Tìm theo username”, “Tìm”, “Xử phạt · Lê Văn Bình”, “Ban”, “Cảnh cáo”, “Bỏ cảnh cáo AI”.
- [SCR-M08-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop--dark.dc.html): đã đọc control/label: “M”, “Tìm theo username”, “Tìm”, “Xử phạt · Lê Văn Bình”, “Ban”, “Gỡ ban”, “Cảnh cáo”, “Bỏ cảnh cáo AI”.
- [SCR-M08-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop.dc.html): đã đọc control/label: “M”, “Tìm theo username”, “Tìm”, “Xử phạt · Lê Văn Bình”, “Ban”, “Gỡ ban”, “Cảnh cáo”, “Bỏ cảnh cáo AI”.
- [SCR-M08-07--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--not-found--desktop.dc.html): đã đọc control/label: “M”, “Xử phạt người dùng”, “Tìm theo username”, “Tìm”, “Không tìm thấy người dùng @binh_le”.
- [SCR-M08-07--remove-warning-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--remove-warning-confirm--desktop.dc.html): đã đọc control/label: “M”, “Tìm theo username”, “Tìm”, “Xử phạt · Lê Văn Bình”, “Ban”, “Gỡ ban”, “Cảnh cáo”, “Bỏ cảnh cáo AI”, “Bỏ cảnh cáo do AI ra?”, “Hủy”, “Bỏ cảnh cáo”.
- [SCR-M08-07--unban-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--unban-confirm--desktop.dc.html): đã đọc control/label: “M”, “Tìm theo username”, “Tìm”, “Xử phạt · Lê Văn Bình”, “Ban”, “Gỡ ban”, “Cảnh cáo”, “Bỏ cảnh cáo AI”, “Gỡ ban Lê Văn Bình?”, “Hủy”, “Gỡ ban”.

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
        +warning Warning nullable
      }
    }
    namespace Entry {
      class AdministrationController {
        +execute(principal,input) WarningRemovalReceipt
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) WarningRemovalReceipt
      }
      class SanctionService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Warning) Warning
        +warningRepositoryFindForUpdateStep(context FlowContext, id Long) Warning
        +warningRemoveByStaffStep(context FlowContext, now Instant) void
        +warningRepositorySaveStep(context FlowContext, entity Warning) Warning
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) WarningRemovalReceipt
      }
      class SanctionServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Warning) Warning
        +warningRepositoryFindForUpdateStep(context FlowContext, id Long) Warning
        +warningRemoveByStaffStep(context FlowContext, now Instant) void
        +warningRepositorySaveStep(context FlowContext, entity Warning) Warning
      }
    }
    namespace Repository {
      class WarningRepository {
        +findForUpdate(id Long) Warning
        +save(entity Warning) Warning
      }
    }
    namespace Entities {
      class Warning {
        -Long id
        -String reason
        -Instant issuedAt
        -boolean isIssuedByAi
        -WarningStatus status
        -WarningLevel levelAfter
        -ReportCase reportCase
        -User warnedUser
        -User issuedBy
        -Post post
        -Comment comment
        -Notification notificationByWarning
        -Appeal appealByWarning
        +Warning(String reason, Instant issuedAt, boolean isIssuedByAi, WarningStatus status, WarningLevel levelAfter, ReportCase reportCase, User warnedUser, User issuedBy, Post post, Comment comment)
        +removeByStaff(now Instant) void
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +requireCurrent(principal Principal, action Action) ActorContext
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
        +decreaseWarningPreservingDeadline(userId Long) WarningState
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    SanctionServiceImpl ..|> SanctionService
    ModerationWorkflowService --> SanctionService
    ModerationWorkflowService --> UserAccessService
    ModerationWorkflowService --> UserAccountService
    SanctionService --> WarningRepository
    SanctionService --> Warning
    ModerationWorkflowService --> AdministrationAuditAdapter
    AdministrationController --> ModerationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping

| Event/API | Request | Response data | Ý nghĩa / owner |
|---|---|---|---|
| `lookup` — `GET /api/v1/mod/users/{id}` | `userId Long` | `SanctionsView` | Xem chế tài |
| `remove` — `POST /api/v1/mod/warnings/{id}/remove` | `empty` | `WarningRemovalReceipt` | Bỏ cảnh cáo AI |

Controller `ModSanctionController`; POST200 `WarningRemovalReceipt{warningId, status, warningCount, level, probationEndsAt}`; non AI400/409 theo typed reason; already removed 409 no dec re me n t. Source không bắt thêm reason cho bỏAI, không lấy ReportCase làm điều kiện. Không phát notification/email mới khi nguồn không yêu cầu. BỏAI rồi appeal chấp nhận thuộc GAP-SC-M09-002, không tự trừ lần 2. Mutator và numeric reason bổ sung phải review; không copy problem+json.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → WarningRemovalReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `SanctionService.plan(actor ActorContext, input FlowInput) → WarningRemovalReceipt`: Điểm vào SanctionService nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccessService.requireCurrent(principal Principal, action Action) → ActorContext`: User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

4. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `WarningRepository.findForUpdate(id Long) → Warning`: Repository Warning Repository chỉ truy vấn bảng owner, khóa row FOR UPDATE trong transaction; entity trả về do ORM hydrate implicit. Recheck scope, status và Clock sau khi chờ lock. Không gọi constructor để dựng lại row đã có.

6. `Warning.removeByStaff(now Instant) → void`: Guard isIssuedByAi và status hợp lệ; đánh dấu REMOVED giữ row, không xóa, không xử lý lại row đã bỏ/lật. Khi count hiện 0, GAP002 chưa cho sàn theo M09 hoặc âm; không tự chốt kết quả.

7. `UserAccountService.decreaseWarningPreservingDeadline(userId Long) → WarningState`: User owner giảm đúng 1/tính level theo current count ở đường dương; giữ probationEndsAt hiện tại. Không tự hiện comment/post, không reset thử thách.

8. `WarningRepository.save(entity Warning) → Warning`: Lưu new row hoặc managed mutation của Warning; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

9. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as ModUserSanctionsPage
    participant A as AdministrationApi
    participant H as SharedApi
    participant S as Server
    alt Xem chế tài
    U->>P: lookup(input)
    P->>A: lookup(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/users/{id}
    alt valid result
    S-->>H: SanctionsView
    H-->>A: typed data
    A-->>P: SanctionsView
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    else Bỏ cảnh cáo AI
    U->>P: remove(input)
    P->>A: remove(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/warnings/{id}/remove
    alt valid result
    S-->>H: WarningRemovalReceipt
    H-->>A: typed data
    A-->>P: WarningRemovalReceipt
    else rejected or unknown
    S-->>H: ApiError or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện chọn control Xem chế tài; page lấy userId Long từ state trong mục 2, không lấy actor/role từ input.

2. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

3. Feature API dùng GET /api/v 1/mod/users/{id}; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

4. Server kiểm phiên/quyền/trạng thái hiện tại ở từng request. UI allowed Actions chỉ là hướng dẫn hiển thị.

5. Query trả safe projection; mutation trả sau commit. Không coi receipt là bằng chứng thiết bị đã nhận thông báo.

6. Shared Api xử lý numeric ApiResponse trước khi trả typed data.

7. Apply vào đúng target và epoch, invalidate query keys liên quan theo mục 5; hiển thị kết quả và trả focus.

8. 400 giữ field draft;401 theo login;403/404 clear private model;409 refetch trạng thái/claim;503 cờ theo owner. Mã cụ thể ở trace nguồn và acceptance, không mọi endpoint dùng mọi mã.

9. Giữ status số và data.errors/data.reason nếu hợp đồng có; không phân nhánh dựa message.

10. Giữ input hợp lệ, tắt pending đúng generation, không success giả và không tự replay command.

11. Người thực hiện chọn control Bỏ cảnh cáo AI; page lấy empty từ state trong mục 2, không lấy actor/role từ input.

12. Page chụp target, generation và viewerEpoch, bật pending cho request hiện tại; không chạy các nhánh command khác tự động.

13. Feature API dùng POST /api/v 1/mod/warnings/{id}/remove; shared apiFetch hiện unwrap data nên feature không unwrap lần hai.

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
    participant C2 as SanctionService
    participant C3 as UserAccessService
    participant C4 as UserAccountService
    participant C5 as WarningRepository
    participant C6 as Warning
    participant C7 as AdministrationAuditAdapter
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: requireCurrent(principal Principal, action Action)
    C3-->>C1: ActorContext
    opt matching mutation request only, recheck current guards
    C1->>C4: lockUsersOrdered(ids List~Long~)
    C4-->>C1: LockedUsers
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: warningRepositoryFindForUpdateStep(context FlowContext, id Long)
    C2->>C5: findForUpdate(id Long)
    C5-->>C2: Warning
    C2-->>C1: Warning
    end
    opt matching mutation request only, recheck current guards
    C1->>C2: warningRemoveByStaffStep(context FlowContext, now Instant)
    C2->>C6: removeByStaff(now Instant)
    C2-->>C1: step applied
    end
    C1->>C4: decreaseWarningPreservingDeadline(userId Long)
    C4-->>C1: WarningState
    opt matching mutation request only, recheck current guards
    C1->>C2: warningRepositorySaveStep(context FlowContext, entity Warning)
    C2->>C5: save(entity Warning)
    C5-->>C2: Warning
    C2-->>C1: Warning
    end
    C1->>C7: append(entry AuditEntry)
    C7-->>C1: AuditRef
    C1-->>E: WarningRemovalReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu SanctionService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. SanctionService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. User owner kiểm phiên, account, setup/policy và role hiện tại; BANNED chỉ whitelist chính ban hiện hành theo flow appeal, maintenance theo Common gate. Staff role không thay membership/target permission.

5. `UserAccessService` trả Actor Context cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

7. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow gọi SanctionService.warningRepositoryFindForUpdateStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

9. Repository Warning Repository chỉ truy vấn bảng owner, khóa row FOR UPDATE trong transaction; entity trả về do ORM hydrate implicit. Recheck scope, status và Clock sau khi chờ lock. Không gọi constructor để dựng lại row đã có.

10. `WarningRepository` trả Warning cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

11. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

12. Workflow gọi SanctionService.warningRemoveByStaffStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

13. Guard isIssuedByAi và status hợp lệ; đánh dấu REMOVED giữ row, không xóa, không xử lý lại row đã bỏ/lật. Khi count hiện 0, GAP002 chưa cho sàn theo M09 hoặc âm; không tự chốt kết quả.

14. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

15. User owner giảm đúng 1/tính level theo current count ở đường dương; giữ probationEndsAt hiện tại. Không tự hiện comment/post, không reset thử thách.

16. `UserAccountService` trả Warning State cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

17. Workflow gọi SanctionService.warningRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. Lưu new row hoặc managed mutation của Warning; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

19. `WarningRepository` trả Warning cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

20. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

21. Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

22. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

23. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

### SC-M08-009

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Cảnh cáo do staff ra, không phải AI | E1.1 | FR-M08-11.01 |
| E2 | system | M2 | Cảnh cáo AI chưa bỏ và số lần hiện hành là 1, đủ điều kiện bỏ | E2.1 | FR-M08-11.01, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-54 |
| E3 | system | M1 | ACT-007 — An là Admin hệ thống, khác target USER/Owner, thay toàn bộ hành trình và người giữ/người làm Mai bằng An; mọi guard của chức năng còn áp dụng. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E3.1 | FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54 |
| E4 | system | M1 | ACT-002 — User chỉ có quyền cá nhân, kể cả Owner/Group Mod nhưng không là staff hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54, BR-M08-44 |
| E5 | system | M1 | ACT-001 — Guest chưa đăng nhập. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54, BR-M08-44 |

#### SC-M08-009/E1 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống không dùng thao tác bỏ cảnh cáo AI cho record do staff ra; không sửa số lần/record. — W82 issuer=MOD-HOA — END:REJECTED — FR-M08-11.01 |

#### SC-M08-009/E2 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm staff/record AI, giảm số lần từ 1 xuống 0, tính mức Sạch; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log rồi trả kết quả. Không tự hiện lại nội dung ẩn. — W81 chưa bỏ→đã bỏ; 1/LIGHT→0/Sạch; hạn hiện tại 16/11 10:00+07 giữ nguyên; khác GAP002 nơi số lần đã 0 trước bỏ — END:SUCCESS — FR-M08-11.01, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-54 |

#### SC-M08-009/E3 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E3.1 | ACT-007 | An chọn bỏ cảnh cáo AI W81 của Bình. — W81 do AI ra, chưa bỏ; Bình 3/MEDIUM; hạn hiện tại 19/11/2026 10:00+07 — E3.2 — FR-M08-11.01 |
| E3.2 | SYSTEM | Hệ thống kiểm vai trò staff và cảnh cáo do AI ra, giảm số lần một và tính mức; giữ record đánh dấu đã bỏ, giữ nguyên hạn thử thách hiện tại, áp hạn chế mức mới và ghi log bỏ AI rồi trả kết quả. Không tự hiện lại nội dung đã ẩn, giảm lần lần hai theo kết quả M09 hoặc đặt hạn mới. — Số lần 3→2, MEDIUM→LIGHT; hạn vẫn 19/11 10:00+07; W81 đã bỏ, không xóa; C81 vẫn Bị ẩn; không cần holder — END:SUCCESS — FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54 |

#### SC-M08-009/E4 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E4.1 | ACT-002 | Người yêu cầu chọn bỏ một cảnh cáo do ai ra. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E4.2 — FR-M08-11.01 |
| E4.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54, BR-M08-44 |

#### SC-M08-009/E5 — chi tiết thực thi

| Step | Actor | Hành động / state / kết quả từ nguồn |
|---|---|---|
| E5.1 | ACT-001 | Người yêu cầu chọn bỏ một cảnh cáo do ai ra. — Không có vai trò staff hệ thống; không có quyền từ việc biết ID/link — E5.2 — FR-M08-11.01 |
| E5.2 | SYSTEM | Hệ thống kiểm vai trò và từ chối chức năng staff; không trả dữ liệu điều tra/nhật ký hoặc thay dữ liệu quản trị. — Vai trò không phải ACT-008/ACT-007; không ghi thành công — END:REJECTED — FR-M08-11.01, FR-M08-11.02, FR-M08-11.03, FR-M08-11.04, FR-M08-11.05, FR-M08-16.05, BR-M08-28, BR-M08-31, BR-M08-54, BR-M08-44 |

## 10. AUT và rule đầu vào

### AUT-M08-006


**UC chính liên quan:** UC-M08-025.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Thao tác cảnh cáo/bỏ AI, ban/gỡ ban, ẩn nội dung, kết luận vụ, ẩn/khóa/mở khóa nhóm hoặc sự kiện Tag/Topic được liệt kê từ M05. |
| Điều kiện/trạng thái trước | Một thao tác thuộc BR-M08-39 có người làm, loại, đối tượng, lý do, thời điểm; không phải nhận/tự nhả vụ. |
| Hành vi | Ghi một dòng gồm người làm Mod/Admin/AI, loại thao tác, đối tượng, lý do, thời điểm. Ghi thao tác M05 vô hiệu/kích hoạt Tag, đổi Topic/Tag trên bài người khác. Thao tác Admin còn thuộc nhật ký Admin M10 song song theo owner. |
| Kết quả/trạng thái sau | Mọi dòng giữ vĩnh viễn, không sửa/xóa. Người làm DELETED hiển thị [Người dùng đã xóa], vẫn tra qua username; UC-M08-017 giới hạn phạm vi đọc. |
| Quy tắc dữ liệu/ngoại lệ | Không tự ghi nhận/tự nhả vụ, không thêm loại log không được nguồn liệt kê; nhật ký quyết định AI thô thuộc M13, không thay nhau. Không chốt cơ chế giao dịch/rollback hay định dạng lưu trữ. |
| Nguồn | FR-M08-16, BR-M08-39, BR-M08-40, FR-M01-12.10, FR-M10-14.03 |



### AUT-M08-007


**UC chính liên quan:** UC-M08-021.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Vụ được kết luận, AI ẩn comment, cảnh cáo, ban hoặc gỡ ban được thực hiện. |
| Điều kiện/trạng thái trước | Có sự kiện/người nhận/kết quả từ M08; M07 sở hữu kênh giao, M09 sở hữu đường khiếu nại và thông báo gộp AI từ chối+cảnh cáo. |
| Hành vi | Kết luận vụ: mọi reporter là User nhận cùng kết quả chung Có xử lý→đã có biện pháp xử lý, Bác bỏ→không phát hiện vi phạm; không biết mức xử lý, mục AI không có người nhận reporter. Chỉ Có xử lý báo người bị báo cáo lý do/mức xử lý, nhóm gửi Owner; Bác bỏ không báo họ. Danh tính reporter/lý do họ chọn/mô tả/chứng cứ không lộ cho người bị báo cáo. |
| Kết quả/trạng thái sau | Cảnh cáo/ban/bài bị ẩn kèm đường khiếu nại; comment ẩn/nhóm ẩn-khóa không có đường này. Cảnh cáo chỉ app; ban/gỡ ban app+email; AI ẩn comment chỉ app theo nguồn. Không dùng luồng thông báo để cấp quyền xem đối tượng ngoài M03/M04/M11. |
| Quy tắc dữ liệu/ngoại lệ | Giữ tách sự kiện tại thao tác cảnh cáo/ban và kết luận vụ theo FR; không tự thêm quy tắc gộp khử trùng ngoài trường hợp M09 đã chốt. Câu chữ kết quả chung chốt ở thiết kế; M07 lọc người nhận/kênh theo quy định của nó. |
| Nguồn | FR-M08-05.04, FR-M08-05.05, FR-M08-05.06, FR-M08-05.10, FR-M08-05.11, FR-M08-08.07, FR-M08-09.05, FR-M08-10.03, FR-M08-14.04, FR-M08-15.02, FR-M08-18.11, BR-M08-12, BR-M08-13, BR-M08-14 |



### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|
| FR-M08-11.01 | Hệ thống phải cho Mod, Admin bỏ một cảnh cáo có người ra là AI. |
| FR-M08-11.02 | Nếu người bỏ cảnh cáo không có vai trò Mod hoặc Admin, hệ thống phải từ chối. |
| FR-M08-11.03 | Khi một cảnh cáo bị bỏ, hệ thống phải giảm số lần cảnh cáo của người đó 1 lần và tính lại mức cảnh cáo theo số lần còn lại (BR-M08-54). |
| FR-M08-11.04 | Khi một cảnh cáo bị bỏ, hệ thống phải giữ bản ghi cảnh cáo và đánh dấu "đã bỏ" (BR-M08-54). |
| FR-M08-11.05 | Khi một cảnh cáo bị bỏ, hệ thống phải giữ nguyên thời điểm kết thúc thời gian thử thách hiện tại (BR-M08-54). |
| FR-M08-16.05 | Khi Mod hoặc Admin gỡ ban, bỏ cảnh cáo do AI ra, ẩn, khóa hoặc mở khóa nhóm, hệ thống phải ghi một dòng nhật ký (BR-M08-39). |
| BR-M08-28 | Tính toán |
| BR-M08-31 | Ràng buộc |
| BR-M08-44 | Sự kiện |
| BR-M08-54 | Sự kiện |

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: AI ACTIVE count 3→2 MEDIUM→LIGHT giữ deadline; giữ row REMOVED và comment HIDDEN.
- IMP-02: Staff warning không bỏ; request lặp không giảm 2 lần; không cần caseholder.
- IMP-03: Count 0/đã REMOVED gặp appeal phải hiển thị decision open, không dùng max(0) lénđóngGAP.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M08-002 | NOTE-M08-02; FR-M08-11.03/05; BR-M08-54; UC010/014 | Số lần hiện tại 0 nhưng còn cảnh cáo AI lịch sử: chưa chốt record nào còn được trừ/sàn hay điều kiện bỏ. Chỉ viết đường số lần dương, không mượn sàn 0 M09, không tạo âm hoặc từ chối mới. Cần owner chốt trước hoàn thiện nhánh này. | SC-M08-009 / số lần cảnh cáo bằng 0 | yes | open | - |

| GAP-SC-M09-002 | NOTE-M09-02; FR-M08-11.03/04, BR-M08-54; FR-M09-08.04/05 | Warning đã Đã bỏ do staff override AI trước khi hồ sơ Chờ xét được Chấp nhận: M08 đã giảm, M09 chưa chốt có giảm nữa/no-op/đổi record thế nào. Không tự chọn; ca known dùng Đang tính hoặc đã Bị lật theo BR29. Số lần hiện 0 vì decay có sàn 0 rõ, đã viết, khác warning Đã bỏ. | UC-M09-008 / cảnh cáo đã Đã bỏ | yes | open | - |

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--active--desktop.dc.html) | `e982c4446d80e3951cac3af838f24f23dafce1c16834969fceb9d990037869d7` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop--dark.dc.html) | `d00f1777c87d865f4ac2cf778531b92bd48cd121dfe3a3fe0e7e3db5c019413c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop.dc.html) | `5d3ee2fb8fd211ae50ee6c32e17a997fc68a0dac49865d4fefe27f50ada28a4f` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--not-found--desktop.dc.html) | `ddb9d02d4ef62b68966ec7ea8b9a85a9ae19c09ae75d40da7d2ba91910cf6d5c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--remove-warning-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--remove-warning-confirm--desktop.dc.html) | `23da5af144cce5d54ea0509abbd290127df0fdf7f979da3cbd4e6508d98a5eea` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M08-07--unban-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--unban-confirm--desktop.dc.html) | `d6e73efd33aaddc485618319e77ab439e1d4830934d66d7bf18f59781e279472` |

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
