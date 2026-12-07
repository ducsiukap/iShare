# Đưa kết quả AI và yêu cầu ban vào vụ, kết quả xử lý liên quan — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `administration`, Thành viên 2. Một đầu ra cuối `design.md` cùng SVG; không tạo chương báo cáo. Trạng thái: đã soạn và tự kiểm kỹ thuật, chờ người dùng review; chưa triển khai/chạy application.

## 1. Hành trình và nguồn

Content caller chuyển findings đúng version/context; hợp nhất notice AI reject+warning, không duplicate Warning OneToOne/queue/notification.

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

### Metadata M09

```text
---
module: M09
ten_module: Appeal
ma_tai_lieu: FR-M09
phien_ban: 1.2
trang_thai: Đã chốt
ngay: 2026-10-24
tac_gia: Phạm Văn Đức
moc_nguon: DEC-271, QA-477, ISS-415, OPEN-012
steps_completed: [1, 2, 3, 4, 5, 6, 7]
---
# Tài liệu yêu cầu chức năng — M09 Appeal

| Mã tài liệu | FR-M09 |
|---|---|
| Dự án | iShare |
| Module | M09 — Appeal |
| Trạng thái | Đã chốt |
| Phiên bản | 1.2 |
| Ngày | 2026-10-24 |
| Tác giả | Phạm Văn Đức |

<!-- Quy ước chung cho mọi bảng dưới đây:
     - Thân tài liệu không ghi nguồn. Nguồn của mọi ID nằm ở Phụ lục A.
     - Ô không có nội dung ghi "—". Không xóa cột.
     - Mục chưa tới bước làm thì để dòng "(Chưa l
# Phân tích use case — M09 Appeal

[Vietnamese Doc] — Theo skill use-case-analysis v2.3; viết tiếng Việt, giữ thuật ngữ cần thiết.

Đầu ra hai tầng gồm **3 UC chính, 12 UC con**, đặc tả, quan hệ, truy vết và 4 SVG (tổng quan module, một detail cho mỗi core). Core022 là UC abstract có hợp đồng chung, được bốn ca thi hành theo loại xử lý chuyên biệt 
# Kịch bản nghiệp vụ — M09 Appeal

[Vietnamese Doc] — Tái phân tích 29/11/2026 theo scenarios v1.5.

Mục đích: triển khai FR + phân tích UC thành các chức năng actor hoàn thành cùng iShare, có dữ liệu và đường đi ngoại lệ. Dùng danh mục/truy vết để review theo nhóm UC, sau đó đọc sáu phần của từng SC và các nhánh E tới kết quả.

**Phạm vi:** 3 UC c
```

Hợp đồng nền bắt buộc: [CONTRACTS.md](../CONTRACTS.md). Đọc cùng tài liệu này khi gen để thống nhất API, lock, audit và side effects.

## 2. Phân tích control → operation → kết quả

| Control / giá trị | Vai trò | State có kiểu / event / owner / đầu ra |
|---|---|---|
| finding | in | ScanFinding{subject, contentVersion, scan Id, score, category, role At Scan, rejectedAt?} |
| case / warning / combined event | out | AiFindingReceipt{case Id?, warning Id?, ban Requested, public at io n Outcome?} |
| apply | sub | Caller content workflow only after currentversion recheck; not public POST. |

## 3. Client: composition, state và class diagram

Client N/A. Trigger/job/lifecycle cụ thể ở mục 5–6; không vẽ UI hoặc Scheduler giả cho một service nội bộ.


## 4. Server: declaring owner, implementation và entity

Boundary là `ContentModerationWorkflow`, cần gộp các endpoint vào controller thực của ARCH như bảng API. Interfaces/impl thuộc owner, workflow ở package workflow điều phối chéo module. Owner service gọi repository/entity của mình; các owner port được workflow gọi, không inject Notification tầng cao vào domain service tầng thấp. Repository Common chỉ hiện qua Common owner port, không Administration SQL.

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
        +report Report nullable
        +reportCase ReportCase nullable
        +warning Warning nullable
      }
    }
    namespace Entry {
      class ContentModerationWorkflow {
        +execute(principal,input) AiFindingReceipt
      }
    }
    namespace Service {
      class ModerationWorkflowService {
        <<interface>>
        +execute(actor ActorContext, input FlowInput) AiFindingReceipt
      }
      class AiFindingsService {
        <<interface>>
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Report) Report
        +reportCaseRepositoryFindOrCreateOpenForAiStep(context FlowContext, target ContentRef, scanIdentity ScanIdentity) ReportCase
        +reportCreateAiItemStep(context FlowContext, category ReportReason, score Double, now Instant, caseRef ReportCase) void
        +reportCaseRepositorySaveStep(context FlowContext, entity ReportCase) ReportCase
        +reportRepositorySaveStep(context FlowContext, entity Report) Report
      }
      class ModerationWorkflowServiceImpl {
        +execute(actor ActorContext, input FlowInput) AiFindingReceipt
      }
      class AiFindingsServiceImpl {
        +plan(actor ActorContext, input FlowInput) FlowPlan
        +saveStep(context FlowContext, entity Report) Report
        +reportCaseRepositoryFindOrCreateOpenForAiStep(context FlowContext, target ContentRef, scanIdentity ScanIdentity) ReportCase
        +reportCreateAiItemStep(context FlowContext, category ReportReason, score Double, now Instant, caseRef ReportCase) void
        +reportCaseRepositorySaveStep(context FlowContext, entity ReportCase) ReportCase
        +reportRepositorySaveStep(context FlowContext, entity Report) Report
      }
    }
    namespace Repository {
      class ReportCaseRepository {
        +findOrCreateOpenForAi(target ContentRef, scanIdentity ScanIdentity) ReportCase
        +save(entity ReportCase) ReportCase
      }
      class ReportRepository {
        +save(entity Report) Report
      }
    }
    namespace Entities {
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
        +createAiItem(category ReportReason, score Double, now Instant, caseRef ReportCase) void
      }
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
      }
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
      }
    }
    namespace OwnerPorts {
      class UserAccountService {
        +lockUsersOrdered(ids List~Long~) LockedUsers
      }
      class ContentScanService {
        +requireCurrentFinding(finding ScanFinding) CurrentFindingContext
      }
      class SanctionService {
        +applyAiFinding(context CurrentFindingContext) SanctionOutcome
      }
      class NotificationService {
        +prepareAiContentOutcome(context CurrentFindingContext, sanction SanctionOutcome) DeliveryPlan
      }
      class AdministrationDelivery {
        +afterCommit(plan DeliveryPlan) void
      }
    }
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    AiFindingsServiceImpl ..|> AiFindingsService
    ModerationWorkflowService --> AiFindingsService
    ModerationWorkflowService --> UserAccountService
    ModerationWorkflowService --> ContentScanService
    AiFindingsService --> ReportCaseRepository
    AiFindingsService --> Report
    ModerationWorkflowService --> SanctionService
    AiFindingsService --> ReportRepository
    ModerationWorkflowService --> NotificationService
    ModerationWorkflowService --> AdministrationDelivery
    ContentModerationWorkflow --> ModerationWorkflowService

    ReportCase "1" <-- "0..*" Report
    ReportCase "0..1" <-- "0..*" Warning
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP / trigger, DTO và reverse mapping


Internal `AiFindingsService.apply(ScanFinding)` trong content workflow tx. Schemađềxuấtpersistfindingidentityđểunique; hiện Report chỉ isAiCreated/scanScore/reportedAt không scan Id, không claim dedup đã có. DistinguishinitialpostrejectvsrescanFLAGGEDvàcommentHIDDENtheoPostowner; Administration không tự đổi content state chưa được caller ra quyết định. ClaimseparatevàreportqueuevẫnchạykhiAIflagsOFF. Nhiều nội dung qua HEAVY GAP003, không sort scan Id thành business rule. AUTHOR role At Scan vs current recheck phải đối chiếu bản nguồn, mô hình Warning hiện thiếu roleAtAction cần snapshot để appeal staff scope.

## 6. Call order, transaction và failure

1. `ModerationWorkflowService.execute(actor ActorContext, input FlowInput) → AiFindingReceipt`: Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. `AiFindingsService.plan(actor ActorContext, input FlowInput) → AiFindingReceipt`: Điểm vào AiFindingsService nhận typed input ở bảng API, kiểm current authority/action; không dùng actorId từ body. Các command trong hành trình là request độc lập, dispatch theo đúng method trong input, không tự chạy mọi action nối tiếp.

3. `UserAccountService.lockUsersOrdered(ids List~Long~) → LockedUsers`: Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

4. `ContentScanService.requireCurrentFinding(finding ScanFinding) → CurrentFindingContext`: Content owner recheck content revision/scan identity và role policy, gạtstalefinding; AI call đã kế thúc ngoài tx. Administration không tự query Post Repository/Comment Repository.

5. `ReportCaseRepository.findOrCreateOpenForAi(target ContentRef, scanIdentity ScanIdentity) → ReportCase`: Target serialize và unique OPEN case; AI report không reporter, reason category, score, max 4 categories. Medium comment 0.5–<0.9→AI case; re scan FLAGGED post theo M03→AI case kể cả high; USER high warning không mặc định mọi high comment đều case.

6. `Report.createAiItem(category ReportReason, score Double, now Instant, caseRef ReportCase) → void`: Gọi Report(category, description, true, score, now, case Ref, null). Dedup samefinding nếu call replay ed, khôngdropnewcontentfindingvìcùngpostId. Case priority MAX weight+2COUNT, tương tác AI case và human report chung OPEN case.

7. `SanctionService.applyAiFinding(context CurrentFindingContext) → SanctionOutcome`: Score>=.9USER chưa HEAVY→warn once/content; HEAVY vi phạm→case isBanRequest true, no auto ban. Mod→Admin AI case, no AI warning; Admin do not scan/no warn. Medium human optional warning only.

8. `ReportCaseRepository.save(entity ReportCase) → ReportCase`: Lưu new row hoặc managed mutation của ReportCase; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

9. `ReportRepository.save(entity Report) → Report`: Lưu new row hoặc managed mutation của Report; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

10. `NotificationService.prepareAiContentOutcome(context CurrentFindingContext, sanction SanctionOutcome) → DeliveryPlan`: AI post rejection+same warning một co mb in ed notice/M09 target; không warning notice độc lập cùng lần. AI hidden comment app no appeal cho hide, còn warning nếu eligible có appeal riêng. Khác human conclusion not if không phát ngay AI item.

11. `AdministrationDelivery.afterCommit(plan DeliveryPlan) → void`: Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

Writes bắt buộc dùng transaction REQUIRED cùng database; exception DB/audit/Notification persistence rollback toàn command. HTTP chỉ trả committed receipt sau khi transaction proxy hoàn tất. Delivery SSE/email dispatcher sau commit, không giữ lock khi gọi provider. Lỗi mạng sau commit là unknown với client, refetch trước khi quyết định gửi lại. Không tự retry mutation hoặc dựng outbox/event bus. Read query không save giả; hydration entity là ORM implicit, constructor chỉ có ở bước tạo mới.

## 7. Sequence client

N/A — không có actor/UI HTTP cho trigger này.

## 8. Sequence server — execution contract

```mermaid
sequenceDiagram
    autonumber
    participant E as ContentModerationWorkflow
    participant C1 as ModerationWorkflowService
    participant C2 as AiFindingsService
    participant C3 as UserAccountService
    participant C4 as ContentScanService
    participant C5 as ReportCaseRepository
    participant C6 as Report
    participant C7 as SanctionService
    participant C8 as ReportRepository
    participant C9 as NotificationService
    participant C10 as AdministrationDelivery
    E->>C1: execute(actor ActorContext, input FlowInput)
    C1->>C2: plan(actor ActorContext, input FlowInput)
    C2-->>C1: FlowPlan
    C1->>C3: lockUsersOrdered(ids List~Long~)
    C3-->>C1: LockedUsers
    C1->>C4: requireCurrentFinding(finding ScanFinding)
    C4-->>C1: CurrentFindingContext
    C1->>C2: reportCaseRepositoryFindOrCreateOpenForAiStep(context FlowContext, target ContentRef, scanIdentity ScanIdentity)
    C2->>C5: findOrCreateOpenForAi(target ContentRef, scanIdentity ScanIdentity)
    C5-->>C2: ReportCase
    C2-->>C1: ReportCase
    C1->>C2: reportCreateAiItemStep(context FlowContext, category ReportReason, score Double, now Instant, caseRef ReportCase)
    C2->>C6: createAiItem(category ReportReason, score Double, now Instant, caseRef ReportCase)
    C2-->>C1: step applied
    C1->>C7: applyAiFinding(context CurrentFindingContext)
    C7-->>C1: SanctionOutcome
    C1->>C2: reportCaseRepositorySaveStep(context FlowContext, entity ReportCase)
    C2->>C5: save(entity ReportCase)
    C5-->>C2: ReportCase
    C2-->>C1: ReportCase
    C1->>C2: reportRepositorySaveStep(context FlowContext, entity Report)
    C2->>C8: save(entity Report)
    C8-->>C2: Report
    C2-->>C1: Report
    C1->>C9: prepareAiContentOutcome(context CurrentFindingContext, sanction SanctionOutcome)
    C9-->>C1: DeliveryPlan
    C1->>C10: afterCommit(plan DeliveryPlan)
    C1-->>E: AiFindingReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow dispatch đúng query/command, mở transaction cho required writes và lấy committed outcome; không chạy mọi nhánh trong một request. Owner services chỉ gọi own repositories, workflow gọi các owner ports cần thiết.

2. Workflow yêu cầu AiFindingsService lập FlowPlan từ typed input/action. Chỉ dựng kế hoạch nội bộ và preflight IDs, không trả business receipt, không đọc private payload trước authority gate và không ghi dữ liệu.

3. AiFindingsService trả FlowPlan chứa action/IDs và FlowContext ban đầu; đây chưa là kết quả nghiệp vụ và chưa có commit. Workflow tiếp tục kiểm authority và thực thi đúng các bước owner.

4. Pre flight ID, khóa User actor/target theo ID tăng dần qua owner trước row nội dung/case/appeal; không query foreign repository. Recheck account/role dưới lock; workflow không lấy thêm User lock muộn.

5. `UserAccountService` trả Locked Users cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

6. Content owner recheck content revision/scan identity và role policy, gạtstalefinding; AI call đã kế thúc ngoài tx. Administration không tự query Post Repository/Comment Repository.

7. `ContentScanService` trả CurrentFindingContext cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

8. Workflow gọi AiFindingsService.reportCaseRepositoryFindOrCreateOpenForAiStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

9. Target serialize và unique OPEN case; AI report không reporter, reason category, score, max 4 categories. Medium comment 0.5–<0.9→AI case; re scan FLAGGED post theo M03→AI case kể cả high; USER high warning không mặc định mọi high comment đều case.

10. `ReportCaseRepository` trả ReportCase cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

11. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

12. Workflow gọi AiFindingsService.reportCreateAiItemStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

13. Gọi Report(category, description, true, score, now, case Ref, null). Dedup samefinding nếu call replay ed, khôngdropnewcontentfindingvìcùngpostId. Case priority MAX weight+2COUNT, tương tác AI case và human report chung OPEN case.

14. Owner service trả hoàn tất bước trong transaction hiện tại, cập nhật managed reference của FlowContext; đây chưa phải commit hay final HTTP receipt.

15. Score>=.9USER chưa HEAVY→warn once/content; HEAVY vi phạm→case isBanRequest true, no auto ban. Mod→Admin AI case, no AI warning; Admin do not scan/no warn. Medium human optional warning only.

16. `SanctionService` trả SanctionOutcome cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

17. Workflow gọi AiFindingsService.reportCaseRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

18. Lưu new row hoặc managed mutation của ReportCase; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

19. `ReportCaseRepository` trả ReportCase cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

20. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

21. Workflow gọi AiFindingsService.reportRepositorySaveStep với transaction-scoped FlowContext và các tham số đã kiểm ở bước trước. Owner service giữ quyền gọi repository/entity của mình; workflow không tự truy cập DAO.

22. Lưu new row hoặc managed mutation của Report; flush khi commit, lỗi constraint rollback toàn command. Không catch unique rồi tiếp tục transaction rollback-only.

23. `ReportRepository` trả Report cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

24. Owner service bàn giao kết quả đọc/lưu của bước vừa gọi cho workflow qua FlowContext/typed return. Managed entities chỉ dùng nội bộ transaction, HTTP vẫn dùng safe projection và chưa trả final receipt ở đây.

25. AI post rejection+same warning một co mb in ed notice/M09 target; không warning notice độc lập cùng lần. AI hidden comment app no appeal cho hide, còn warning nếu eligible có appeal riêng. Khác human conclusion not if không phát ngay AI item.

26. `NotificationService` trả Delivery Plan cho caller; chỉ dùng dữ liệu đã được scope/guard ở bước này, không serialize managed graph.

27. Chỉ gọi sau transaction commit: push SSE qua Common và kích hoạt dispatcher email M07. Không gọi provider trong lock, không retry business mutation khi delivery lỗi.

28. Workflow chỉ trả final DTO/receipt cho entry sau khi các owner reads đã map xong hoặc required transaction đã commit. Delivery sau commit không đổi kết quả dữ liệu đã lưu; đây không phải early return trước authorization/mutation.

<!-- sequence-steps:authored:end -->

## 9. Trace toàn bộ alternate, exception và terminal nguồn

Các bảng sau giữ nguyên guard/kết quả nguồn (bỏ hyperlink nội bộ để tránh trỏ nhầm file). Main/E success đi qua cùng owner/query/tran si ti on ở mục 5–8; nhánh rejected dừng trước mutation, không phát result/audit thành công. Riêng BAN_REQUIRED là committed outcome theo CONTRACTS. Thiếu nguồn được giữ thành GAP, không tự suy diễn tiếp.

## 10. AUT và rule đầu vào

### AUT-M08-004


**UC chính liên quan:** UC-M08-021.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | Post Bị gắn cờ sau quét lại M03; comment 0,5–<0,9; nội dung Mod ≥0,9; HEAVY vi phạm tiếp do AI ≥0,9 hoặc staff xác định trong vụ. |
| Điều kiện/trạng thái trước | Xác định nội dung/loại và role tác giả; mục AI có nhóm vi phạm cao nhất, còn vi phạm staff xác định dùng vụ/lý do hiện có. Không tạo cảnh cáo mới cho HEAVY hoặc tự quyết ban. |
| Hành vi | Tạo mục báo cáo người báo cáo Hệ thống (AI) cho sự việc do AI phát hiện, lý do nhóm vi phạm, tính một báo cáo. Dùng hợp đồng UC-M08-001, UC-M08-002: thêm vào vụ Mở hoặc tạo vụ mới và tính ưu tiên, không mở lại vụ đã xử lý. Với HEAVY vi phạm tiếp, đánh dấu vụ của nội dung là yêu cầu ban, mở vụ nếu chưa có. Staff quyết chọn UC-M08-011, không tự ban. |
| Kết quả/trạng thái sau | Mục cần staff xét xuất hiện cùng hàng chờ báo cáo, yêu cầu ban có dấu nhận diện; vụ về Mod chỉ Admin thấy/nhận. Không có thông báo kết quả cho reporter Hệ thống (AI). |
| Quy tắc dữ liệu/ngoại lệ | Không tạo hàng chờ AI/ban mới tách riêng; không áp quota một báo cáo người dùng để tự phát minh dedup mục AI. Nguồn chưa chốt thứ tự đồng thời/biên HEAVY, giữ NOTE-M08-03. Khi staff xác định HEAVY vi phạm trong vụ có sẵn, đánh dấu yêu cầu ban trên vụ đó; không tự thêm mục Hệ thống (AI) chỉ vì kết luận thủ công. |
| Nguồn | FR-M08-07.09, FR-M08-08.05, FR-M08-09.08, FR-M08-09.11, FR-M08-14.11, BR-M08-36, BR-M08-49, BR-M08-51 |



### AUT-M09-001


**Core liên quan:** UC-M09-020.

| Thuộc tính | Đặc tả |
|---|---|
| Trigger | M03/M08 báo cùng một lần AI từ chối bài kèm cảnh cáo AI. |
| Điều kiện/trạng thái trước | Xác định đúng bài/lần từ chối/warning đi kèm và tác giả; không gộp tùy ý các cảnh cáo khác thời điểm. |
| Hành vi | Cung cấp M07 một thông báo nêu bài chưa được đăng/bị AI từ chối và cảnh cáo, kèm một nút Khiếu nại cho cả hai. Lối gửi nhắm đúng lần xử lý, không tạo nút khiếu nại riêng warning này. |
| Kết quả/trạng thái sau | Người dùng qua UC-M09-001 gửi một hồ sơ thuộc loại Bài viết, tính là khiếu nại của cả bài và warning. Không có warning cùng lần thì không tự tạo warning để đủ gộp; hạn AI từ chối không warning vẫn 3 ngày theo UC-M09-003. |
| Quy tắc dữ liệu/ngoại lệ | M09 quy định nội dung/gộp/lối vào, M07 sở hữu lưu/đẩy/kênh; không gọi AI mới hoặc quyết điểm quét từ M09. |
| Nguồn | FR-M09-01.19, FR-M09-01.20, FR-M09-01.21, BR-M09-24, BR-M09-28, FR-M07-02.01 |



### FR/BR có liên quan trực tiếp

| Mã | Nội dung nguồn |
|---|---|

## 11. Acceptance để triển khai và review

Chưa chạy runtime/tests ứng dụng. Các mục IMP là ca kiểm thử phải triển khai sau khi gen code, không phải kết quả test đã pass.

- IMP-01: Medium comment→HIDDEN by owner+AI case, no auto warn; high USER warning once, không mặc nhiên case.
- IMP-02: Replay ed scan Id không duplicate Report/Warning/Notification; new revision đúng scope không đè old appeal.
- IMP-03: AI reject+warning một notice gộp, ban Request ed không auto ban; Admin/Mod guard đúng.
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

### Call/return semantics khi gen

Service `plan` chỉ trả FlowPlan, không business receipt. Các method `*Step` là method nội bộ có kiểu của owner service, bao lời gọi repository/entity tương ứng và dùng FlowContext trong cùng request/transaction. FlowContext chứa managed references của own entity để tái kiểm/mutate, không lưu trong singleton service, không nhận từ client và không dùng qua request khác. Repository hydration implicit; factory tạo mới phải gán reference vào context trước bước save. Workflow final return nằm cuối sequence sau kết quả query/commit, không return success trước authorization hoặc writes. Các chữ ký `execute` generic ở mô tả phân tích cũ đọc theo mapping plan/Step ở UML cuối này; không tạo endpoint execute chung.

Owner Step signatures trong UML phân biệt entity/repository bằng tên đầy đủ để không nhầm overload create/save của ReportCase, Report và Evidence. Walkthrough “bước owner” theo message number vẫn giữ cùng ý nghĩa; không đổi thứ tự commit hoặc target.
