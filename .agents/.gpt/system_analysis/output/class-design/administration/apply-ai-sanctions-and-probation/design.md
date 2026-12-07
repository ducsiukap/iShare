# Áp cảnh cáo AI và giảm mức khi hết thử thách — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Internal/lifecycle entry theo actual findings và current probation; không tự suy mọi AUT là cron. User state writes qua owner.

Điểm vào nội bộ, không có client/public HTTP.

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
| AI finding / probation deadline | in | ScanFindingvàUserWarningStatuscurrent; role at scan, content identity, scoreband |
| sanction outcome | out | Warning Added|Ban Requested|No Change, warningcount/level/deadline |
| deadline reconciliation | sub | OneSanctionExpiryJobentry/minute theo ARCH; ownerreadcomparesdeadlinetimely. |

## 3. Client: composition, state và class diagram

Client N/A. Trigger/job/lifecycle cụ thể ở mục 5–6; không vẽ UI hoặc Scheduler giả cho một service nội bộ.


## 4. Server: declaring owner, implementation và entity

Boundary là `SanctionFindingAndExpiryEntry`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
      class SanctionFindingAndExpiryEntry {
        +execute(principal,input) SanctionOutcome
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) SanctionOutcome
      }
      class SanctionService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Warning) Warning
        +warningRepositoryFindAiWarningForScanStep(context FlowContext, content ContentRef, scanIdentity ScanIdentity) Optional~Warning~
        +warningCreateByAiStep(context FlowContext, finding ScanFinding, levelAfter WarningLevel, now Instant) void
        +warningRepositorySaveStep(context FlowContext, entity Warning) Warning
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) SanctionOutcome
      }
      class SanctionServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Warning) Warning
        +warningRepositoryFindAiWarningForScanStep(context FlowContext, content ContentRef, scanIdentity ScanIdentity) Optional~Warning~
        +warningCreateByAiStep(context FlowContext, finding ScanFinding, levelAfter WarningLevel, now Instant) void
        +warningRepositorySaveStep(context FlowContext, entity Warning) Warning
      }
    }
    namespace Repository {
      class WarningRepository {
        +findAiWarningForScan(content ContentRef, scanIdentity ScanIdentity) Optional~Warning~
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
        +createByAi(finding ScanFinding, levelAfter WarningLevel, now Instant) void
      }
    }
    namespace OwnerPorts {
      class UserWarningLifecycleService {
        +dueProbations(now Instant, limit int) List~UserId~
        +decayIfDue(userId Long, now Instant) WarningState
      }
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
        +applyWarningStatus(userId Long, count int, level WarningLevel, endsAt Instant) WarningState
      }
      class AdministrationConfigAdapter {
        +isAiOn(feature AiFeature) boolean
      }
      class AdministrationAuditAdapter {
        +append(entry AuditEntry) AuditRef
      }
      class NotificationService {
        +prepare(event NotificationInput) DeliveryPlan
      }
      class AdministrationDelivery {
        +afterCommit(plan DeliveryPlan) void
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    SanctionServiceImpl ..|> SanctionService
    ModerationWorkflowService --> SanctionService
    ModerationWorkflowService --> UserAccountService
    ModerationWorkflowService --> AdministrationConfigAdapter
    SanctionService --> WarningRepository
    SanctionService --> Warning
    ModerationWorkflowService --> AdministrationAuditAdapter
    ModerationWorkflowService --> NotificationService
    ModerationWorkflowService --> AdministrationDelivery
    SanctionFindingAndExpiryEntry --> ModerationWorkflowService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping


Internal `SanctionService.warnByAi` + `SanctionExpiryJob.expireProbations`; không HTTP. Source AUT003 không đồng nhất post/comment role; AI case/notificationcoalesceởingestdesign. User own WarningStatus không Administration Repo. Counts LIGHT1–2, MEDIUM3–4, HEAVY5–6; không 0 level LIGHT. Hết probation không sửa mọi Warning historical status, không tự hiện comment. Ban đang hiệu lực không reset/đóng băng probation. AI warning app kèm appeal; AI post reject gộp 1 thông báo theo M09 không warning bell riêng lần 2. Decay không bịa email/audit action không list. Ban Requested và warning là thay đổi bắt buộc cùng content workflow tx; KHÔNG gọi outboundAI trong tx.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → SanctionOutcome`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `SanctionService.plan(actor ActorContext, input FlowInput) → SanctionOutcome`: Điểm vào SanctionService nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

4. `AdministrationConfigAdapter.isAiOn(feature AiFeature) → boolean`: AI warning chỉ master AND moderation ON; AI_OFF không FAILED, role Admin skip, role Mod chuyển AI case cho Admin không warn.

5. `WarningRepository.findAiWarningForScan(content ContentRef, scanIdentity ScanIdentity) → Optional~Warning~`: Dedup chính content/lần quét/rejection cần persist identity; source post/comment FK không đủ chứng minh new generation dedup. Nhiều nội dung cùng author qua biên HEAVY GAP003 không tự chọn thứ tự business.

6. `Warning.createByAi(finding ScanFinding, levelAfter WarningLevel, now Instant) → void`: Chỉ score>=0.9USER và chưa HEAVY; Warning(reason, now, true, ACTIVE, levelAfter, case Or Null, user, null, post, comment). Không AI ban. Current HEAVY→ban request case không warning thứ 7.

7. `UserAccountService.applyWarningStatus(userId Long, count int, level WarningLevel, endsAt Instant) → WarningState`: Tăng count và reset probation theo new level 7/10/15 d. Deadline expiry giảm một bậc:HEAVY→MEDIUM count 4/10 d, MEDIUM→LIGHT count 2/7 d, LIGHT→CLEAN count 0. New deadline bắt đầu từ mốc giảm; job delay/bulk catch up cần ADR implementation proposal rõ không giả nguồn chốt.

8. `WarningRepository.save(entity Warning) → Warning`: Lưu new row hoặc managed mutation của Warning; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

9. `AdministrationAuditAdapter.append(entry AuditEntry) → AuditRef`: Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

10. `NotificationService.prepare(event NotificationInput) → DeliveryPlan`: Workflow gọi owner Notification để tạo dữ liệu thông báo/email thuộc danh sách nguồn trong transaction; payload riêng theo recipient, không lộ reporter/evidence. Không chứng minh đã giao tới thiết bị.

11. `AdministrationDelivery.afterCommit(plan DeliveryPlan) → void`: Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

N/A — không có actor/UI HTTP cho trigger này.

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as SanctionFindingAndExpiryEntry
    participant C1 as ModerationWorkflowService
    participant C2 as SanctionService
    participant C3 as UserAccountService
    participant C4 as AdministrationConfigAdapter
    participant C5 as WarningRepository
    participant C6 as Warning
    participant C7 as AdministrationAuditAdapter
    participant C8 as NotificationService
    participant C9 as AdministrationDelivery
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: lockUsersOrdered(ids List~Long~)
    C3-->>C1: LockedUsers
    opt AI finding path only, probation decay independent of AI flags
    C1->>C4: isAiOn(feature AiFeature)
    C4-->>C1: boolean
    end
    C1->>C2: warningRepositoryFindAiWarningForScanStep(context FlowContext, content ContentRef, scanIdentity ScanIdentity)
    C2->>C5: findAiWarningForScan(content ContentRef, scanIdentity ScanIdentity)
    C5-->>C2: Optional~Warning~
    C2-->>C1: Optional~Warning~
    opt AI USER high score and not HEAVY, no prior identical finding
    C1->>C2: warningCreateByAiStep(context FlowContext, finding ScanFinding, levelAfter WarningLevel, now Instant)
    C2->>C6: createByAi(finding ScanFinding, levelAfter WarningLevel, now Instant)
    C2-->>C1: step applied
    end
    C1->>C3: applyWarningStatus(userId Long, count int, level WarningLevel, endsAt Instant)
    C3-->>C1: WarningState
    C1->>C2: warningRepositorySaveStep(context FlowContext, entity Warning)
    C2->>C5: save(entity Warning)
    C5-->>C2: Warning
    C2-->>C1: Warning
    C1->>C7: append(entry AuditEntry)
    C7-->>C1: AuditRef
    C1->>C8: prepare(event NotificationInput)
    C8-->>C1: DeliveryPlan
    C1->>C9: afterCommit(plan DeliveryPlan)
    C1-->>E: SanctionOutcome
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu SanctionService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. SanctionService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. AI warning chỉ master AND moderation ON; AI_OFF không FAILED, role Admin skip, role Mod chuyển AI case cho Admin không warn.

7. `AdministrationConfigAdapter` trả boolean cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow gọi SanctionService.warningRepositoryFindAiWarningForScanStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

9. Dedup chính content/lần quét/rejection cần persist identity; source post/comment FK không đủ chứng minh new generation dedup. Nhiều nội dung cùng author qua biên HEAVY GAP003 không tự chọn thứ tự business.

10. `WarningRepository` trả Optional~Warning~ cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

11. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

12. Workflow gọi SanctionService.warningCreateByAiStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

13. Chỉ score>=0.9USER và chưa HEAVY; Warning(reason, now, true, ACTIVE, levelAfter, case Or Null, user, null, post, comment). Không AI ban. Current HEAVY→ban request case không warning thứ 7.

14. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

15. Tăng count và reset probation theo new level 7/10/15 d. Deadline expiry giảm một bậc:HEAVY→MEDIUM count 4/10 d, MEDIUM→LIGHT count 2/7 d, LIGHT→CLEAN count 0. New deadline bắt đầu từ mốc giảm; job delay/bulk catch up cần ADR implementation proposal rõ không giả nguồn chốt.

16. `UserAccountService` trả Warning State cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

17. Workflow gọi SanctionService.warningRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. Lưu new row hoặc managed mutation của Warning; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

19. `WarningRepository` trả Warning cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

20. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

21. Common sở hữu audit persistence: append đúng loại, actor/target/reason/time; Admin có thêm AdminLog theo danh sách nguồn. Không log nhận/nhả/xem hoặc thêm log lật khiếu nại không có trong danh sách M08. Required write trong cùng transaction, không sửa/xóa lịch sử.

22. `AdministrationAuditAdapter` trả Audit Ref cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

23. Workflow gọi owner Notification để tạo dữ liệu thông báo/email thuộc danh sách nguồn trong transaction; payload riêng theo recipient, không lộ reporter/evidence. Không chứng minh đã giao tới thiết bị.

24. `NotificationService` trả Delivery Plan cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

25. Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

26. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

## 10. AUT và rule đầu vào

### AUT-M08-003


**UC chính liên quan:** UC-M08-023.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Kết quả quét post từ M03 hoặc comment từ AUT002 được trả, cả hai cờ AI bật. |
| Điều kiện/trạng thái trước | Điểm/nhóm từ M13; ngưỡng tạm 0,9 và 0,5 dùng chung mọi tác giả, không điều chỉnh theo mức cảnh cáo. |
| Hành vi | Điểm <0,5 không cảnh cáo; 0,5–<0,9 không tự cảnh cáo, để staff quyết khi xét. ≥0,9 với tác giả User chưa HEAVY: mỗi nội dung một cảnh cáo AI, cập nhật số lần/mức/thử thách theo UC-M08-014. Target Mod: không tự cảnh cáo, AUT-M08-004 đưa vào vụ để Admin quyết. Target Admin: không tự cảnh cáo và nội dung Admin vốn không được gửi quét. Target HEAVY: không thêm cảnh cáo, AUT-M08-004 tạo yêu cầu ban cho người quyết. |
| Kết quả/trạng thái sau | Cảnh cáo AI ghi log AUT-M08-006 và thông báo app có khiếu nại qua AUT-M08-007; post AI từ chối+cảnh cáo dùng thông báo gộp do M09 sở hữu. AI không bao giờ tự ban. |
| Quy tắc dữ liệu/ngoại lệ | Hai nhánh nội dung/cảnh cáo độc lập: comment ≥0,9 không vào hàng chờ để xét nội dung, nhưng có thể có vụ do target Mod hoặc HEAVY. Nhiều nội dung cùng tác giả ≥0,9 vẫn mỗi nội dung một cảnh cáo khi đủ điều kiện; không tự chốt thứ tự đồng thời qua biên HEAVY (NOTE-M08-03). |
| Nguồn | FR-M08-09, BR-M08-23, BR-M08-24, BR-M08-26, BR-M08-33, BR-M08-36, BR-M08-46, FR-M09-01.19 |



### AUT-M08-005


**UC chính liên quan:** UC-M08-023.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Đến thời điểm kết thúc thử thách hiện tại, kể cả trong thời gian tài khoản bị ban. |
| Điều kiện/trạng thái trước | Mức LIGHT/MEDIUM/HEAVY và mốc thời gian hiện hành; không áp công tắc AI để ngừng giảm mức. |
| Hành vi | Dùng chính sách UC-M08-014: HEAVY→MEDIUM, số lần=4, bắt đầu thử thách 10×24 h; MEDIUM→LIGHT, số lần=2, bắt đầu 7×24 h; LIGHT→Sạch, số lần=0. Tính hạn đủ N×24 h từ mốc giảm, không làm tròn sang ngày lịch. |
| Kết quả/trạng thái sau | Hạn chế mức mới được áp ngay bởi M03/M04/M06/M12; trạng thái riêng tư. Ban không tự reset cảnh cáo/thử thách; hết ban do AUT-M08-008/M01 riêng. |
| Quy tắc dữ liệu/ngoại lệ | Không chọn chu kỳ chạy tác vụ hay reset từng bản ghi cảnh cáo lịch sử thay số lần hiện hành; nội dung đã ẩn không tự hiện lại. |
| Nguồn | FR-M08-12, BR-M08-29, BR-M08-30, BR-M08-31, BR-M08-43 |



### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Score 0.49/0.5/0.89/0.9 đúng biên;0.9USER warn, Mod case Admin, Admin no warn.
- IMP-02: Decay HEAVY→4/MEDIUM10 d→2/LIGHT7 d→0/CLEAN và không đổi content; ban probation vẫn runs.
- IMP-03: NhiềufindingcùngauthorquabiênHEAVYđểGAP003, không AI ban/cảnh cáo 7.
- IMP-SEC: gọi trực tiếp endpoint bằng tài khoản sai scope; xác minh không có private fields trong JSON/DOM/cache/SSE, không chỉ disable nút.
- IMP-TX: inject lỗi DB/audit/Notification persistence trước commit → không có partial write; inject lỗi delivery sau commit → dữ liệu vẫn đúng, UI không tự gửi lại. Đối với read-only chỉ kiểm lỗi query, không bịa writes.
- IMP-RACE: đồng thời hai request trên cùng target; kiểm current authority, Clock sau lock, conditional mutation và receipt; không khẳng định đã test PostgreSQL.

## 12. Quyết định mở và trade-off

| GAP-SC-M08-003 | NOTE-M08-03; FR-M08-09.11/12; BR-M08-28/36; AUT003/004 | Nhiều nội dung cùng tác giả trong một lô quét qua biên HEAVY chưa chốt thứ tự đồng thời. Giữ mỗi nội dung một cảnh cáo khi đủ điều kiện và guard đã HEAVY không tăng; không tự định serialization, cảnh cáo thứ 7 hoặc AI ban. | UC-M08-014, AUT003/004 / lô quét qua HEAVY | yes | open | - |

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

## Probation expiry — điểm vào độc lập với AI finding

`SanctionExpiryJob` một lần/phút lấy due IDs từ User owner, mỗi user một transaction riêng, khóa User/WarningStatus qua owner. Chạy dù AI tổng/Moderation OFF. Không cập nhật Warning lịch sử hoặc tạo notice AI giả khi chỉ decay. Mốc thử thách mới dùng thời điểm giảm, không tự catch-up nhiều bậc từ các deadline đã lỡ. Đây là lựa chọn kỹ thuật cần review về job delay, không thay chính sách nguồn.

```mermaid
sequenceDiagram
    autonumber
    participant J as SanctionExpiryJob
    participant U as UserWarningLifecycleService
    J->>U: dueProbations(now Instant, limit int)
    U-->>J: List~UserId~
    loop each due user
    J->>U: decayIfDue(userId Long, now Instant)
    U-->>J: WarningState
    end
```

[![Sequence — probation-expiry-sequence](diagrams/probation-expiry-sequence.svg)](diagrams/probation-expiry-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Job lấy các UserWarningStatus có deadline tới hạn qua User owner; cursor/batch không phải truy vấn Warning lịch sử của Administration.

2. User owner trả IDs theo deadline và ID ổn định để job chia transaction từng user, không giữ một transaction cho toàn bảng.

3. Owner khóa User/WarningStatus và đọc Clock sau lock, kiểm deadline một lần nữa; nếu đã được request khác reconcile thì trả trạng thái không đổi. Nếu vẫn due thì HEAVY→4/MEDIUM10d, MEDIUM→2/LIGHT7d hoặc LIGHT→0/CLEAN, bắt đầu hạn mới từ lúc giảm.

4. Commit state mới hoặc no-op trước khi job chuyển user tiếp theo. DB failure rollback user đó; lần chạy sau đọc lại due, không retry AI, không thêm warning/audit/notification cho decay.

<!-- sequence-steps:authored:end -->

Constructor/mapping UserWarningStatus thuộc User owner hiện có; Administration job không import UserWarningStatusRepository. Batch size100 là kỹ thuật đề xuất, không giới hạn số tài khoản được giảm mức.

### Adapter audit và source Common thực

`AdministrationAuditAdapter.append(AuditEntry)` là adapter đề xuất của workflow, không tạo Common AuditService trùng. Adapter gọi `AuditCommandService.moderation(ModerationEntry)` và/hoặc `admin(AdminEntry)` theo đúng danh sách/actor nguồn. Hai method Common thực trả void; `AuditRef` chỉ là descriptor `{kind,targetId,createdAt}` do adapter dựng, không giả định có ID log được Common trả. Caller mở transaction REQUIRED, adapter không REQUIRES_NEW, không async, không nuốt lỗi persistence.

### Adapter cấu hình và source Common thực

`AdministrationConfigAdapter` là adapter đề xuất của Administration/workflow. `readAll` dùng `FeatureSwitchService.snapshot()` rồi map `SystemSettingsView`; `set(name,enabled)` đổi boolean sang `SwitchStatus.ON/OFF`, gọi `FeatureSwitchService.set(name,status)` trả void và dựng receipt từ snapshot đã lưu; không thêm method Common set trả receipt. `isAiOn(AiFeature)` ánh xạ sang `ConfigSwitchName.AI_MODERATION/AI_SEARCH/AI_TOPIC_SUGGESTION` rồi gọi Common `isAiOn(ConfigSwitchName)`. `ensureDefaults` dùng `initializeDefaults()` chỉ insert missing, không ghi đè cờ Admin. Bootstrap marker/root/config transaction thuộc workflow; adapter không thay semantics đã khởi tạo.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java), SHA-256 `3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15`.

Nguồn adapter: [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java), SHA-256 `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528`.


### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
