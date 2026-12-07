# Tự ẩn và hiện lại bài — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:hide-unhide-post revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-013/017 và SC-M13-003 là một implementation tự ẩn/hiện lại, có nhánh rescan khi đã sửa trong lúc ẩn. Giữ ranh giới command unhide commit và job AI; bài vẫn PUBLISHED trong lúc quét lại theo FR05.06. Không biến rescan thành lần gửi bài mới.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [US-M13.md](../../../../../../../docs/specs/us/US-M13.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Hide/unhide menu | sub | setSelfHidden(actor,id,hidden):PostVisibilityView |
| Rescan trạng thái | out | Committed task/version, SSEreload cóguard |
| Nội dung/lựa chọn sửa trước đó | in ẩn | Payload phiênbảnhiện tại từpostowner, không lấy từclient unhide |

### SC-M03-013 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu Tự ẩn P301. | P301 Đã đăng/Bình thường/Khóa bình luận do Mod | M2 | FR-M03-13.01 |
| M2 | SYSTEM | Hệ thống kiểm tác giả và Đã đăng, chuyển trạng thái đăng sang Tự ẩn; giữ trạng thái kiểm duyệt và mức khóa/người khóa, trả kết quả đã ẩn. | P301 Tự ẩn/Bình thường/Khóa bình luận; người khác không đọc qua URL thường | END:SUCCESS | FR-M03-13.01, FR-M03-13.03, FR-M03-13.04, BR-M03-29 |

### SC-M03-017 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu Hiện lại P301. | P301 Tự ẩn/Bình thường; dirty_since_hide=false | M2 | FR-M03-13.02 |
| M2 | SYSTEM | Hệ thống kiểm tác giả/Tự ẩn và không Bị Mod ẩn, chuyển về Đã đăng; áp UC005: không có bản sửa trong lúc ẩn nên không quét chỉ vì hiện lại. Giữ khóa và trả kết quả theo quyền hiển thị còn lại. | P301 Đã đăng/Bình thường; giữ mức khóa; không bảo đảm công khai nếu tài khoản/nhóm đang bị ẩn | END:SUCCESS | FR-M03-13.02, FR-M03-13.03, FR-M03-13.05, FR-M03-13.06, BR-M03-26, BR-M03-29, BR-M03-33 |

### SC-M13-003 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An yêu cầu hiện lại P-RESTORE của mình. | Tự ẩn, đã sửa nội dung, nội dung hiện tại D-POST. | M2 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26 |
| M2 | SYSTEM | Hệ thống kiểm đúng tác giả và bài Tự ẩn đã sửa, hiện lại bài sang Đã đăng. AUT001 nhận mốc công bố để tạo embedding. UC001 mở UC008, kiểm AI tổng và Moderation đều Bật, gửi payload hiện tại tới dịch vụ AI thật, chờ tối đa 5 giây lần đầu. Bài hiển thị trong lúc quét lại. | P-RESTORE. D-POST gồm tiêu đề, nội dung chữ, câu hỏi và hai lựa chọn bình chọn, ba ảnh IMG1–IMG3. Tệp PDF, DOCX, XLSX, PPTX thuộc dữ liệu bài và nằm ngoài payload quét. Mỗi yêu cầu quét là một lời gọi nghiệp vụ. | M3 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.01, FR-M13-03.02, FR-M13-06.05 |
| M3 | ACT-006 | Dịch vụ AI trả bốn điểm cho nội dung P-RESTORE hiện tại. | raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. Kết quả ở giây 3. | M4 | FR-M13-02.04, BR-M13-08 |
| M4 | SYSTEM | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. | P-RESTORE. raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. logScan=1.  | END:SUCCESS | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |

## 3. Thiết kế client: composition, state, API và UML

Action trong menu bài SCR-M03-02 owner. hidden=true/false là trạng thái đích; FE không mở modal/password mới. State desiredHidden lấy từ nút đã chọn, pending/requestGeneration/epoch theo command. Sau unhide thành công, bài đã PUBLISHED và vẫn hiển thị trong lúc rescan; SSE chỉ thông báo phiên bản kết quả, FE reload read model bằng quyền hiện hành, không patch FLAGGED từ event của phiên bản cũ. Không gọi provider AI trực tiếp trên FE.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostVisibilityAction {
        +hideButton Button
        +unhideButton Button
        +scanStatus StatusLabel
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PostVisibilityView
        -desiredHidden boolean
        -scanRequestId string nullable
        +load() Promise~void~
        +setSelfHidden(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +setSelfHidden(postId,input) Promise~PostVisibilityView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PostVisibilityView {
        +id number
        +publishState PublishState
        +modState ModState
        +lockLevel LockLevel
        +rescanRequested boolean
        +scanVersion number proposed
      }
    }
    PostVisibilityAction --> PostApi
    PostApi --> SharedApi
    PostVisibilityAction --> PostVisibilityView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 49input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostVisibilityController gọi PostVisibilityService/Impl qua proxy transaction. Chỉ author, không staff override. Hide/unhide chỉ đổi publishState và metadata rescan phù hợp; modState/lockLevel/lockedBy giữ nguyên. Khi cần rescan, owner tạo PostRescanTask bền cùng write; ContentRescanJob nhận ticket, gọi AI ngoài transaction và áp kết quả qua ContentRescanApplyTx phối hợp post/ai/administration/notification cùng transaction.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PostVisibilityController {
        +setSelfHidden(actor,id,input) ApiResponse~PostVisibilityView~
      }
    }
    namespace Service {
      class PostVisibilityService {
        <<interface>>
        +setSelfHidden(actor,id,hidden) PostVisibilityView
      }
      class PostVisibilityServiceImpl {
        +setSelfHidden(actor,id,hidden) PostVisibilityView
      }
      class UserMutationAccess {
        +lockAndRequire(actor) ActorGrant
      }
      class FeatureSwitchService {
        +moderationSwitches() ModerationSwitches
      }
      class ContentRescanJob {
        +tick() void
      }
      class ContentRescanApplyTx {
        +apply(ticket,outcome) RescanCommitted
      }
      class AiModerationService {
        +scan(ticket,payload) ScanOutcome
      }
      class WarningService {
        +applyScanOutcomeOnce(context) WarningReceipt
      }
      class AiAuditService {
        +recordOnce(ticket,outcome) void
      }
      class NotificationPushService {
        +pushCommitted(receipts) void
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
      }
      class PostRescanTaskRepository {
        +save(task) PostRescanTask
        +claimAndReserveAttempt(now) Optional~ScanTicket~
        +finishOrRetry(ticket,outcome) void
      }
    }
    namespace Entity {
      class Post {
        +publishState PublishState
        +modState ModState
        +isEditedWhileHidden boolean
        +lockLevel LockLevel
        +lockedBy LockedBy
        +selfHide() void
        +unhide() void
        +flagAfterRescan(outcome) void
      }
      class PostRescanTask {
        +postId long proposed
        +scanVersion long proposed
        +attemptCount int proposed
        +claimToken string proposed
        +leaseUntil Instant proposed
        +PostRescanTask(postId,scanVersion,now)
      }
    }
    PostVisibilityController --> PostVisibilityService
    PostVisibilityServiceImpl ..|> PostVisibilityService
    PostVisibilityServiceImpl --> UserMutationAccess
    PostVisibilityServiceImpl --> FeatureSwitchService
    PostVisibilityServiceImpl --> PostRepository
    PostVisibilityServiceImpl --> PostRescanTaskRepository
    PostRepository --> Post
    PostRescanTaskRepository --> PostRescanTask
    ContentRescanJob --> PostRescanService
    ContentRescanJob --> AiModerationService
    ContentRescanJob --> ContentRescanApplyTx
    ContentRescanApplyTx --> PostRescanService
    PostRescanServiceImpl --> PostRescanTaskRepository
    ContentRescanApplyTx --> WarningService
    ContentRescanApplyTx --> AiAuditService
    ContentRescanJob --> NotificationPushService
    namespace PostOwnerService {
      class PostRescanService {
        <<interface>>
        +claimAndReserveAttempt(now) Optional~ScanTicket~
        +apply(ticket,outcome) RescanContext
        +finishOrRetry(ticket,outcome) void
      }
      class PostRescanServiceImpl {
        +claimAndReserveAttempt(now) Optional~ScanTicket~
        +apply(ticket,outcome) RescanContext
        +finishOrRetry(ticket,outcome) void
      }
    }
    PostRescanServiceImpl ..|> PostRescanService
    PostRescanServiceImpl --> PostRepository
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type SelfVisibilityRequest={hidden:boolean}
type PostVisibilityView={id:number;publishState:PublishState;modState:ModState;lockLevel:LockLevel;rescanRequested:boolean;scanVersion:number}
type ScanTicket={postId:number;scanVersion:number;requestId:string;claimToken:string;attempt:number;payload:ScanInput}
```
PUT `/api/v1/posts/{id}/self-visibility`:200 committed view,401guest,403non-author/ModHIDDEN,404missing,409wrongsource state. KhônggánPENDING khiunhide. SourcePost cóisEditedWhileHidden, khôngscanVersion/rescanRequestedAt/claimattemptmetadata; schema đềxuất phảiđượcthêm trước chạyjob.

PostRepository.findByIdForUpdate giữownPost; taskunique(postId,scanVersion,kind), claimtoken/attemptCount/nextAttemptAt/leaseUntil/status bền. TáchtextVersion(title/body) khỏiscanVersion(title/body/poll/ảnh) để không làmembedding lại chỉvìvote; editor/appendoption/ảnh thayinputscan phảiđổiđúngversion. Persisttask trongunhidetx rồijobpoll ngoàiHTTP. Payloadkhônggửi documentattachments. SourcePollkhôngcóquestionfieldriêng: cầnđốichiếumappingcâu hỏi trongFRvàcomposer trước genpayload, khôngbịa column cósẵn.

Readmapping publish/mod/lock từPost, rescanRequested từtask, scanVersionmetadata đềxuất. CácsourceGAP-M13 vềinvalidraw/flags/version giữmở; đềxuấttechnicalcontract tickets/versions khôngtựphêduyệtnghiệpvụ giao nhau.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Chỉ tác giả, khóa User→Post và kiểm state mới nhất. Tự ẩn đổi publishState=PUBLISHED→HIDDEN. Hiện lại chỉ từ HIDDEN, bị chặn nếu modState=HIDDEN. Giữ modState khác, lockLevel/lockedBy và dữ liệu retained.
2. Hiện lại hợp lệ trả PUBLISHED ngay; bài vẫn hiển thị theo read/group/lifecycle policy trong khi quét lại, không đổi PENDING để chờ AI.
3. Chỉ tạo rescan task khi đã sửa lúc ẩn, tác giả không ADMIN và cả AI tổng/Moderation bật. MODERATOR không được miễn quét. Task phải ghi bền cùng unhide; lỗi task insert rollback unhide, không dùng @Async sau commit dễ mất việc.
4. PostRescanService sở hữu claim/repository và reserve attempt trước outbound. Provider ngoài transaction ghi,5s mỗi attempt, đúng một retry sau2s; SDK không retry thêm. Restart không reset ngân sách cùng request. Ticket gắn scanVersion/token/lease để loại kết quả cũ.
5. Apply workflow tx gọi Post owner recheck version/state/flags/token. maxScore>=0.5 chỉ FLAGGED+isInReviewQueue, giữ PUBLISHED; kể cả>=0.9 không REJECTED ở rescan. Administration áp cảnh cáo nguồn, không tự ban/sửa điểm. Final actual call ghi một log AI cả thành công/thất bại, không log riêng từng attempt.
6. Hết hai attempts lỗi giữ bài/state hiển thị; không suy fallback manual queue từ initial scan sang rescan. Required apply/log/warning/notice cùng transaction, SSE sau commit. Cờ Tắt trước outbound không tạo failed-call log giả.
7. Schema task/version và tương tác cờ/phản hồi muộn còn điểm mở. Durable task tăng schema nhưng khôi phục được sau restart; callback in-memory đơn giản hơn nhưng không đảm bảo các invariant này.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PostVisibilityAction
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Tự ẩn bài
    U->>P: Tự ẩn bài
    P->>P: validate and capture SelfVisibilityRequest
    P->>API: setSelfHidden(postId,input)
    API->>H: apiFetch setSelfHidden
    H->>BE: PUT /api/v1/posts/id/self-visibility
    BE-->>H: PostVisibilityView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PostVisibilityView
    else Hiện lại bài
    U->>P: Hiện lại bài
    P->>P: validate and capture SelfVisibilityRequest
    P->>API: setSelfHidden(postId,input)
    API->>H: apiFetch setSelfHidden
    H->>BE: PUT /api/v1/posts/id/self-visibility
    BE-->>H: PostVisibilityView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PostVisibilityView
    end
    P->>P: finalize pending for live request
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Khởi mở dùng read-post contract để lấy model/allowedActions; không lấy quyền từ role trên FE.

2. Chụp route generation và auth epoch, hủy/loại response cũ khi chuyển trang hoặc tài khoản.

3. Normal read, contextual review nếu flow yêu cầu phải thay bằng endpoint context riêng đã mô tả.

4. Model được BE lọc; chỉ dựng controls khi có quyền, lỗi không đưa dữ liệu cũ lên màn hình.

5. Numeric envelope, đọc scalar view thay JPA entity.

6. Khởi tạo state từ phiên bản/quyền hiện hành; model chỉ giúp UX, command vẫn phải recheck.

7. Actor chủ động thực hiện nhánh Tự ẩn bài; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng SelfVisibilityRequest, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Actor chủ động thực hiện nhánh Hiện lại bài; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

16. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

17. Feature API nhận đúng SelfVisibilityRequest, actor/role từ credential chứ không body.

18. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

19. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

20. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

21. Giữ status/data.errors và domain details, không điều khiển bằng message.

22. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

23. Refresh DTO/cache theo committed state, bỏ stale result; khôi phục focus/aria-live. Không làm mất draft của command khác trên cùng trang.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostVisibilityController
    participant A as PostVisibilityServiceImpl
    participant U as UserMutationAccess
    participant R as PostRepository
    participant E as Post
    participant F as FeatureSwitchService
    participant TR as PostRescanTaskRepository
    participant TE as PostRescanTask
    C->>A: setSelfHidden(actor,id,hidden)
    A->>U: lockAndRequire(actor)
    U-->>A: ActorGrant
    A->>R: findByIdForUpdate(postId)
    R-->>A: Post or404
    alt hidden=true and currently PUBLISHED
    A->>E: selfHide()
    else hidden=false and currently HIDDEN
    A->>E: unhide()
    A->>F: moderationSwitches()
    F-->>A: switches
    opt Edited while hidden, author not ADMIN and both flags on
    A->>TE: new PostRescanTask(postId,scanVersion,now)
    A->>TR: save(task)
    end
    end
    A->>A: map PostVisibilityView
    A-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Bind trạng thái đích, không nhận authorId/modState/lockedBy từ client.

2. Transaction khóa actor/session/current role, không Mod/Admin sửa visibility bài người khác.

3. Role ADMIN miễn rescan chỉ khi chính actor là author, MODERATOR không được miễn.

4. Managed Post hoặc404 abort, serialize với sửa/delete/moderation.

5. Recheck author và nguồn trạng thái; invalid transition409/non-author403 trước mutate.

6. Gán publishState=HIDDEN, giữmodState/lockLevel/lockedBy; không delete content/embedding.

7. Nếu modState=HIDDEN reject403, không bypass bằng own hide flag; valid→PUBLISHED, vẫn giữ lock/modState khác.

8. Đọc tổngAI vàModeration từ common owner, current settings khôngcache vôhạn.

9. Chưa sửa lúcẩn hoặc ADMIN hoặcmộtcờOFF thìkhông tạorescan.

10. Taskbền đềxuất chụp phiên bản payload hiện tại, không generic@Async saucommit dễmấtviệc.

11. RequiredINSERT cùngunhide, failtask rollbackunhide; không gọiAI tronglock.

12. RescanRequested nêuđangchờ, khôngPENDINGpublishState; needsEmbedding theo textversion/điểm công bố theo flowembedding.

13. PUBLISHED ngaykhiunhidecommit, readgrants cóthểvẫnẩn vìuser/group; API khônghứacôngkhai chỉtừpublishState.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as ContentRescanJob
    participant O as PostRescanServiceImpl
    participant TR as PostRescanTaskRepository
    participant AI as AiModerationService
    participant T as ContentRescanApplyTx
    participant R as PostRepository
    participant P as Post
    participant W as WarningService
    participant LOG as AiAuditService
    participant S as NotificationPushService
    J->>O: claimAndReserveAttempt(now)
    O->>TR: claimAndReserveAttempt(now)
    TR-->>O: Optional ScanTicket
    O-->>J: ScanTicket and payload
    J->>AI: scan(ticket,payload)
    AI-->>J: ScanOutcome
    J->>T: apply(ticket,outcome)
    T->>O: apply(ticket,outcome)
    O->>R: findByIdForUpdate(postId)
    R-->>O: current Post or skip
    opt Current eligible scored version and maxScore at least0.5
    O->>P: flagAfterRescan(outcome)
    end
    O-->>T: RescanContext
    opt Current scored result has warning-relevant findings
    T->>W: applyScanOutcomeOnce(context)
    end
    opt Final logical outcome with actual outbound
    T->>LOG: recordOnce(ticket,outcome)
    end
    T->>O: finishOrRetry(ticket,outcome)
    O->>TR: finishOrRetry(ticket,outcome)
    T-->>J: committed receipts or stale skip
    J->>S: pushCommitted(receipts)
```

[![Sequence — rescan-job-sequence](diagrams/rescan-job-sequence.svg)](diagrams/rescan-job-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Post owner claim transaction ngắn; snapshot payload đúng scanVersion, reserve attempt bền trước outbound.

2. Compare token/lease/budget, restart không cấp lại ngân sách cùng yêu cầu.

3. Không ticket thì dừng, không gọi provider; task/lease là schema đề xuất.

4. Title/text/poll/ảnh, không tài liệu; attempt1 hoặc2 cùng logicalrequest.

5. Ngoài transaction ghi,5s mỗi attempt; retry duy nhất sau2s do scheduler, SDK không retry chồng.

6. Tách actualOutbound/finalOutcome/attempt/version; late response phải có fencing token.

7. Workflow tx phối hợp owner Post, administration và ai; không truy foreign repository.

8. Owner kiểm state/version/claim/currentflags trước mutation.

9. Post lock trước task; không phục hồi HIDDEN/DELETED hoặc ghi đè quyết định staff mới.

10. Stale token/version không áp kết quả lên nội dung hiện tại.

11. modState=FLAGGED,isInReviewQueue=true, publishState vẫn PUBLISHED; cả điểm>=0.9 không REJECTED ở rescan.

12. Nêu applied/stale/final/retry và findings, không expose managed entity ra SSE.

13. Administration áp nhánh cảnh cáo nguồn idempotent; không AI tự ban hoặc sửa điểm.

14. Một log thành công/thất bại cho toàn lời gọi gồm tối đa2attempts. Stale vẫn audit actual result, không sửa log cũ.

15. Attempt1 lỗi → retry sau2s; hết2attempts giữ bài hiện, không tự đưa manual queue vì failure.

16. Metadata task join cùng tx với apply/log/warning bắt buộc, không reset budget vì rollback.

17. Chỉ ACK sau commit. Không outbound thì không tạo failed-call log giả vì cờ Tắt.

18. Sau commit; FE reload bằng quyền và version hiện tại, transport failure không rollback DB.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-013 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Không phải tác giả | E1.1 | FR-M03-13.03 |
| E2 | system | M2 | Bài không Đã đăng | E2.1 | FR-M03-13.04 |
| E3 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E3.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Non-author no-write. |
| E2 | 409 | KhôngPUBLISHED no-write. |
| E3 | 401 | Guest no-write. |

### SC-M03-013 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm tác giả và Đã đăng, chuyển trạng thái đăng sang Tự ẩn; giữ trạng thái kiểm duyệt và mức khóa/người khóa, trả kết quả đã ẩn. Dữ liệu kết quả theo bước: P301 Tự ẩn/Bình thường/Khóa bình luận; người khác không đọc qua URL thường |
| E1.1 | REJECTED | Hệ thống từ chối tự ẩn bài với yêu cầu này. Dữ liệu kết quả theo bước: Minh yêu cầu ẩn P301 của Lan |
| E2.1 | REJECTED | Hệ thống từ chối tự ẩn bài với yêu cầu này. Dữ liệu kết quả theo bước: Nháp/Chờ duyệt/Bị từ chối/Tự ẩn/Đã xóa |
| E3.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### SC-M03-017 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Không phải tác giả | E1.1 | FR-M03-13.03, BR-M03-33 |
| E2 | system | M2 | Bài không Tự ẩn | E2.1 | FR-M03-13.02, BR-M03-33 |
| E3 | system | M2 | Kiểm duyệt Bị Mod ẩn | E3.1 | FR-M03-13.05, BR-M03-33 |
| E4 | system | M2 | Tác giả khác Admin đã sửa lúc ẩn, hai cờ bật | E4.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M13-01.01, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, BR-M03-26, FR-M03-05.10 |
| E5 | system | M2 | Bài tự ẩn đã sửa, quét lại cho điểm≥0.5 | E5.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M13-01.01, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, BR-M03-26, FR-M03-05.07 |
| E6 | system | M2 | Bài tự ẩn đã sửa nhưng một trong hai cờ AI tắt | E6.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.08, FR-M03-05.09, BR-M03-22, BR-M03-26 |
| E7 | system | M2 | Quét lại lỗi lần đầu, lần thử lại sạch | E7.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M13-01.01, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, BR-M03-26, FR-M13-01.04, FR-M13-01.05, FR-M03-05.10 |
| E8 | system | M2 | Quét lại lỗi lần đầu, lần thử lại cũng lỗi | E8.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M13-01.01, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, BR-M03-26, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M03-05.11 |
| E9 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E9.1 | FR-M03-07.06 |
| E10 | system | M1 | ACT-003 — ADMIN hiện lại bài tự ẩn đã sửa của mình. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E10.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.15, BR-M03-51 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Non-author no-write. |
| E2 | 409 | KhôngHIDDEN no-write. |
| E3 | 403 | ModHIDDEN khôngtựcôngkhai. |
| E4 | 200 then rescan | UnhidePUBLISHED tronglúcquét, taskbền/5stimeout. |
| E5 | 200 command; async FLAGGED | >=0.5FLAGGED+queue, khôngREJECTEDrescan. |
| E6 | 200 no provider | CờOFFkhôngscan,bật lạikhôngbackscan. |
| E7 | 200, retry then unchanged | Lỗi1đợi2s rồiscoredclean giữstate. |
| E8 | 200, failed rescan keeps visible | Haiattemptfailgiữstate/hiểnthị,khôngpendingqueue. |
| E9 | 401 | Guest no-write. |
| E10 | 200 no rescan | ADMINowneditedhidden miễnscan, nofakeprovider/logscan. |

### SC-M03-017 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm tác giả/Tự ẩn và không Bị Mod ẩn, chuyển về Đã đăng; áp UC005: không có bản sửa trong lúc ẩn nên không quét chỉ vì hiện lại. Giữ khóa và trả kết quả theo quyền hiển thị còn lại. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường; giữ mức khóa; không bảo đảm công khai nếu tài khoản/nhóm đang bị ẩn |
| E1.1 | REJECTED | Hệ thống từ chối hiện lại; Bị Mod ẩn chỉ có đường xử lý/khiếu nại do M08/M09, không tự chuyển công khai. Dữ liệu kết quả theo bước: Minh hiện lại P301 của Lan |
| E2.1 | REJECTED | Hệ thống từ chối hiện lại; Bị Mod ẩn chỉ có đường xử lý/khiếu nại do M08/M09, không tự chuyển công khai. Dữ liệu kết quả theo bước: P301 Nháp/Đã đăng/Đã xóa |
| E3.1 | REJECTED | Hệ thống từ chối hiện lại; Bị Mod ẩn chỉ có đường xử lý/khiếu nại do M08/M09, không tự chuyển công khai. Dữ liệu kết quả theo bước: P301 Tự ẩn/Bị Mod ẩn |
| E4.3 | SUCCESS | Hệ thống giữ trạng thái đăng/kiểm duyệt hiện có sau kết quả sạch, trả kết quả hiện lại; không tạo một phiên bản sửa mới chỉ vì hiện lại. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường; lịch sử bản sửa trước còn |
| E5.3 | SUCCESS | Hệ thống chuyển kiểm duyệt Bị gắn cờ, ẩn bài với người khác và chuyển Mod xét; trạng thái đăng vẫn Đã đăng, không đổi sang Bị từ chối vì điểm≥0.9. Dữ liệu kết quả theo bước: P301 Đã đăng/Bị gắn cờ; trả kết quả xử lý cho tác giả |
| E6.1 | SUCCESS | Hệ thống kiểm điều kiện rồi hiện lại về Đã đăng, không quét; giữ kiểm duyệt/khóa, không quét bù chỉ vì công tắc bật sau đó. Dữ liệu kết quả theo bước: P301 dirty=true; Đã đăng/Bình thường ở snapshot; cờ AI hoặc Moderation=false |
| E7.5 | SUCCESS | Hệ thống giữ nguyên trạng thái và tiếp tục hiển thị theo quyền; trả kết quả quét lại sạch. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường theo snapshot |
| E8.5 | SUCCESS | Hệ thống giữ nguyên trạng thái và tiếp tục hiển thị theo quyền; trả kết quả quét lại thất bại, không tự gắn cờ/chờ duyệt. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường theo snapshot |
| E9.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |
| E10.2 | SUCCESS | Hệ thống kiểm chủ/Tự ẩn và kiểm duyệt hợp lệ, chuyển Đã đăng, giữ khóa, trả kết quả; không quét lại vì tác giả ADMIN. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường; không vượt ràng buộc nhóm/tài khoản |

### SC-M13-003 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M3 | AI trả điểm hợp lệ thuộc khoảng nghi ngờ | E1.1 | FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E2 | system | M3 | AI trả điểm hợp lệ thuộc khoảng cao | E2.1 | FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E3 | system | M3 | Lần đầu báo lỗi tại giây 0,5, lần thử lại trả điểm sạch | E3.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E4 | system | M3 | Hai lần thử đều trả lỗi dịch vụ | E4.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E5 | system | M1 | Hai lần thử đều hết 5 giây và chưa có phản hồi | E5.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E6 | system | M1 | Lần đầu hết 5 giây, lần thử lại trả điểm sạch trong 5 giây | E6.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E7 | system | M2 | AI tổng đang Tắt trước lời gọi | E7.1 | FR-M13-01.02, FR-M13-01.03, FR-M13-02.13, BR-M13-06, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26 |
| E8 | system | M2 | Moderation đang Tắt trước lời gọi | E8.1 | FR-M13-01.02, FR-M13-01.03, FR-M13-02.13, BR-M13-06, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26 |
| E9 | system | M3 | Lần đầu báo lỗi, lần thứ hai hết thời gian chờ | E9.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26 |
| E10 | system | M1 | Lần đầu hết thời gian chờ, lần thứ hai báo lỗi | E10.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M13-03.01, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-46, BR-M08-49 |
| E11 | system | M2 | Người thao tác sai tác giả hoặc trạng thái caller chặn thao tác | E11.1 | FR-M03-13.03, FR-M03-13.05 |
| E12 | user-choice | M2 | An hiện lại bài Tự ẩn chưa sửa kể từ lúc tự ẩn | E12.1 | FR-M03-13.02, BR-M03-26, FR-M13-03.01 |
| E13 | system | M1 | ACT-007 — Hòa là tác giả ADMIN, bài ngoài nhóm. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E13.1 | FR-M03-04.11, FR-M03-05.15, BR-M03-51, FR-M13-02.11, FR-M13-03.01, FR-M13-03.02, BR-M13-16, BR-M13-18 |
| E14 | system | M1 | ACT-008 — Minh MODERATOR thao tác bài của chính mình, quét sạch. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E14.1 | FR-M03-13.02, FR-M03-13.06, FR-M03-05.05, FR-M03-05.06, FR-M03-05.07, FR-M03-05.08, FR-M03-05.10, FR-M03-05.11, BR-M03-26, BR-M08-46, FR-M13-02.01, FR-M13-02.02, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, FR-M13-02.08, FR-M13-02.09, FR-M13-02.13, FR-M13-02.15, BR-M13-01, BR-M13-11, BR-M13-12, BR-M13-13, BR-M13-15, BR-M13-25, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.01, FR-M13-03.02, FR-M13-06.05, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, FR-M08-07.09, FR-M08-09.01, FR-M08-09.02, BR-M08-23, BR-M08-49 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | Scored async FLAGGED | >=0.5cùngsnapshot→FLAGGED+queue vàwarningowner/log; noREJECTED. |
| E2 | Scored async FLAGGED | >=0.5cùngsnapshot→FLAGGED+queue vàwarningowner/log; noREJECTED. |
| E3 | Success; state unchanged | Clean sauattemptphùhợp, đúng1logicalscanresult, MODERATORkhôngmiễnscan. |
| E4 | FAILED after2; state unchanged | Keepvisible, timeout5s/attempt, retrydelay2s, budgetbềnnoSDKretry. |
| E5 | FAILED after2; state unchanged | Keepvisible, timeout5s/attempt, retrydelay2s, budgetbềnnoSDKretry. |
| E6 | Success; state unchanged | Clean sauattemptphùhợp, đúng1logicalscanresult, MODERATORkhôngmiễnscan. |
| E7 | 200 no provider | CờOFF/unchangedhidden/ADMINskiptheonguồn; khôngbật lại backscan. |
| E8 | 200 no provider | CờOFF/unchangedhidden/ADMINskiptheonguồn; khôngbật lại backscan. |
| E9 | FAILED after2; state unchanged | Keepvisible, timeout5s/attempt, retrydelay2s, budgetbềnnoSDKretry. |
| E10 | FAILED after2; state unchanged | Keepvisible, timeout5s/attempt, retrydelay2s, budgetbềnnoSDKretry. |
| E11 | 401/403/409 | Invalidactor/statechặntrướcunhide/provider. |
| E12 | 200 no provider | CờOFF/unchangedhidden/ADMINskiptheonguồn; khôngbật lại backscan. |
| E13 | 200 no provider | CờOFF/unchangedhidden/ADMINskiptheonguồn; khôngbật lại backscan. |
| E14 | Success; state unchanged | Clean sauattemptphùhợp, đúng1logicalscanresult, MODERATORkhôngmiễnscan. |

### SC-M13-003 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. logScan=1. |
| E1.2 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, đặt trạng thái kiểm duyệt Bị gắn cờ, ẩn bài với người khác và tạo/thêm mục AI vào vụ Mở để người có quyền xét. M08 dùng cùng kết quả để xử lý nhánh cảnh cáo theo khoảng điểm và vai trò tác giả. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,10 / 0,20 / 0,70 / 0,70), max=0,70, nhóm Nội dung người lớn theo thứ tự ưu tiên, khoảng nghi ngờ. logScan=1. |
| E2.2 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, đặt trạng thái kiểm duyệt Bị gắn cờ, ẩn bài với người khác và tạo/thêm mục AI vào vụ Mở để người có quyền xét. M08 dùng cùng kết quả để xử lý nhánh cảnh cáo theo khoảng điểm và vai trò tác giả. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,92 / 0,10 / 0,10 / 0,92), max=0,92, nhóm Quấy rối theo thứ tự ưu tiên, khoảng cao. logScan=1. |
| E3.4 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. logScan=1. |
| E4.4 | SUCCESS | Hệ thống kết luận lời gọi quét thất bại sau hai lần thử. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị theo trạng thái có trước quét. AUT003 ghi một log quét thất bại gắn với bài, raw chỉ ghi khi có. Các công tắc tiếp tục theo cấu hình hiện hành và các yêu cầu AI tiếp theo dùng chính sách chung. Dữ liệu kết quả theo bước: P-RESTORE. scan=thất bại, attempts=2, logScan=1. Nội dung hiện tại đã lưu, trạng thái Đã đăng, tiếp tục hiển thị. |
| E5.2 | SUCCESS | Hệ thống kiểm đúng tác giả và bài Tự ẩn đã sửa, hiện lại bài sang Đã đăng. AUT001 nhận mốc công bố để tạo embedding. UC001 mở UC008, kiểm AI tổng và Moderation đều Bật, gửi payload hiện tại tới dịch vụ AI thật, chờ tối đa 5 giây lần đầu. Bài hiển thị trong lúc quét lại. Lần đầu hết 5 giây, đợi 2 giây rồi gửi lại cùng payload. Lần hai hết 5 giây, kết luận lời gọi thất bại. Hệ thống kết luận lời gọi quét thất bại sau hai lần thử. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị theo trạng thái có trước quét. AUT003 ghi một log quét thất bại gắn với bài, raw chỉ ghi khi có. Các công tắc tiếp tục theo cấu hình hiện hành và các yêu cầu AI tiếp theo dùng chính sách chung. Dữ liệu kết quả theo bước: P-RESTORE, timeline outbound 0→5→7→12 giây, logScan thất bại=1. Bản sửa/hiện lại đã lưu, bài tiếp tục hiển thị. |
| E6.4 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. logScan=1. |
| E7.1 | SUCCESS | Hệ thống kiểm quyền và dữ liệu caller hợp lệ, áp dụng cấu hình Tắt. Chuyển bài Tự ẩn sang Đã đăng, phát sinh AUT001 và trả bài vừa hiện lại cho tác giả. M13 trả trạng thái AI tắt cho caller. Embedding dùng trạng thái AI tổng/Search tại AUT002. Dữ liệu kết quả theo bước: P-RESTORE, quét=0 lời gọi, AI tổng=Tắt. |
| E8.1 | SUCCESS | Hệ thống kiểm quyền và dữ liệu caller hợp lệ, áp dụng cấu hình Tắt. Chuyển bài Tự ẩn sang Đã đăng, phát sinh AUT001 và trả bài vừa hiện lại cho tác giả. M13 trả trạng thái AI tắt cho caller. Embedding dùng trạng thái AI tổng/Search tại AUT002. Dữ liệu kết quả theo bước: P-RESTORE, quét=0 lời gọi, Moderation=Tắt. |
| E9.2 | SUCCESS | Hệ thống đợi 2 giây, gửi lại cùng payload lúc giây 2,5. Hết 5 giây lần hai vẫn chưa có phản hồi. Hệ thống kết luận lời gọi quét thất bại sau hai lần thử. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị theo trạng thái có trước quét. AUT003 ghi một log quét thất bại gắn với bài, raw chỉ ghi khi có. Các công tắc tiếp tục theo cấu hình hiện hành và các yêu cầu AI tiếp theo dùng chính sách chung. Dữ liệu kết quả theo bước: P-RESTORE, kết thúc lúc giây 7,5, một log thất bại. |
| E10.4 | SUCCESS | Hệ thống kết luận lời gọi quét thất bại sau hai lần thử. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị theo trạng thái có trước quét. AUT003 ghi một log quét thất bại gắn với bài, raw chỉ ghi khi có. Các công tắc tiếp tục theo cấu hình hiện hành và các yêu cầu AI tiếp theo dùng chính sách chung. Dữ liệu kết quả theo bước: P-RESTORE. scan=thất bại, attempts=2, logScan=1. Nội dung hiện tại đã lưu, trạng thái Đã đăng, tiếp tục hiển thị. |
| E11.1 | REJECTED | Hệ thống từ chối thao tác theo quyền/trạng thái M03. Dữ liệu kết quả theo bước: Sửa bị chặn trên bài Chờ duyệt/Đã xóa/Bị ẩn. Hiện lại bị chặn trên bài Bị ẩn do kiểm duyệt. |
| E12.1 | SUCCESS | Hệ thống kiểm đúng tác giả, hiện lại bài sang Đã đăng và trả bài hiển thị cho An. AUT001 nhận mốc công bố. Dữ liệu kết quả theo bước: P-RESTORE Tự ẩn, editedSinceHidden=false, quét=0 lời gọi. |
| E13.2 | SUCCESS | Hệ thống kiểm quyền và dữ liệu M03, thực hiện hiện lại bài Tự ẩn của mình, trả bài Đã đăng đang hiển thị. AUT001 nhận mốc công bố/thay đổi chữ để tạo embedding theo Search, dù tác giả là ADMIN. Dữ liệu kết quả theo bước: P-RESTORE, quét=0 lời gọi, embedding theo AUT001/002. |
| E14.4 | SUCCESS | Hệ thống mở UC002, lấy max và nhóm theo thứ tự ưu tiên, xếp khoảng điểm dùng chung. Xác nhận việc hiện lại hoàn thành, bài Đã đăng tiếp tục hiển thị. AUT003 ghi đúng một log quét thành công với raw và liên kết bài. Một kết quả được chuyển cho cả cổng nội dung và nhánh cảnh cáo M08. Với tác giả MODERATOR, mọi quyền cảnh cáo và vụ cần xét tuân theo Admin có quyền ở BR-M08-46. Dữ liệu kết quả theo bước: P-RESTORE. raw=(0,10 / 0,20 / 0,30 / 0,05), theo thứ tự Quấy rối / Ngôn từ thù ghét / Nội dung người lớn / Bạo lực. max=0,30, nhóm Nội dung người lớn, khoảng sạch. logScan=1. |

Kiểm kê luồng này: **27nhánh E, 30terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Hide preserveslocks/mod | KhôngresetlockedBy/modState hoặcdeletefile |
| IMP-02 | Unhide unchanged/Admin/OFF | NoAI/provider/backscan, PUBLISHEDtheoquyềncòn lại |
| IMP-03 | Rescan stillvisible | KhôngPENDING, >=0.5FLAGGED notREJECTED |
| IMP-04 | Retrybudget/restart | Max2reservedcalls,5s/2s, noSDKretry |
| IMP-05 | Edit/delete duringAI | Version/claim/state mismatch discard, khôngresurrect |
| IMP-06 | Warning/log fail | Rollbackapply+flag+required effects, deduponlogicalrequest |
| IMP-07 | Malformedraw/flagsbetweenattempts | GiữsourceGAP, khôngcoiraw200làSCORED |
| IMP-08 | Schema gap fixtures | Task/versionpayloadcolumns chưa có, khôngqueryghostcolumn |

## 11. Quyết định, source gap, dependency và trade-off

Giữ GAP-SC-M13-001 (raw AI không đúng hợp đồng),002 (tranh chấp phiên bản),003 (cờ/quyền đổi giữa gọi vàtrả). Ticket/version/claim làphương ántriển khai đềxuất, cầnreview cùngownerAI/administration, khôngđóngsourceGAP. DR-POST-SCAN-SCHEMA: Post hiện khôngcó rescanRequestedAt/attempt/claim metadata; bổsung durabletask vàversion riêng. Directjob ítinfra nhưngcầnschema/idempotency; @Async mấtviệc/crash vàoutboxbroker tráiADR nênkhôngchọn.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `docs/specs/scenarios/M13/SC-M13.md` | aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009 |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 37tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 27E/30terminal và0AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
