# Đổi hạn, kết thúc và thêm lựa chọn poll — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:manage-poll revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-009/019/020 cùng hành trình tác giả quản lý poll đã gửi: đổi hạn, kết thúc ngay hoặc thêm lựa chọn. AUT-M03-002/004 đóng theo hạn và sinh thông báo. Không tạo/bỏ poll hay sửa lựa chọn cũ qua lệnh này.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [Poll.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Poll.java)
- [PollOption.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollOption.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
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
| Deadline field/save | in/sub | changeDeadline(actor,id,Instant):PollView |
| Kết thúc ngay | sub | endPoll(actor,id):PollView, close transition |
| Lựa chọn mới/add | in/sub | appendOption(actor,id,label):PollView |
| Closed state/results | out | Read PollView, chỉ justClosed mới emit notice |

### SC-M03-009 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan gửi hạn kết thúc mới cho Q301. | Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07; hạn mới=10/11 10:00 | M2 | FR-M03-09.01 |
| M2 | SYSTEM | Hệ thống kiểm chính tác giả, poll chưa đóng và hạn không trước hiện tại; lưu hạn mới rồi trả cấu hình hiện hành, giữ lựa chọn/phiếu. | Q301 vẫn mở; deadline=10/11 10:00; A/B/C và phiếu không đổi | END:SUCCESS | FR-M03-09.01, FR-M03-09.03, FR-M03-09.04, FR-M03-09.05, BR-M03-12, BR-M03-14 |

### SC-M03-019 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu Kết thúc ngay Q301. | Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07 | M2 | FR-M03-09.02 |
| M2 | SYSTEM | Hệ thống kiểm tác giả và poll mở, đặt hạn bằng thời điểm hiện tại, chuyển Đã đóng; trả kết quả cuối cho người xem được bài và gửi sự kiện poll kết thúc tới M07. | Q301 deadline=08/11 10:00, Đã đóng; A3 B2 C1 /6 →50/33/17%; không nhận phiếu tiếp | END:SUCCESS | FR-M03-09.02, FR-M03-09.04, FR-M03-10.02, FR-M03-08.06, FR-M03-08.10, FR-M03-08.12, BR-M03-13, BR-M03-14, BR-M03-15 |

### SC-M03-020 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan gửi lựa chọn D mới cho Q301. | A/B/C đã có; D="Cách khác"; tổng dự kiến=4 | M2 | FR-M03-09.06 |
| M2 | SYSTEM | Hệ thống kiểm tác giả, poll còn mở và tổng ≤10, thêm D và trả poll đã cập nhật; giữ các lựa chọn/phiếu cũ, không đổi chế độ. | Q301 có A,B,C,D; D chưa có lượt chọn; các phiếu cũ không đổi | END:SUCCESS | FR-M03-09.04, FR-M03-09.06, FR-M03-09.07, FR-M03-09.08, BR-M03-44 |

## 3. Thiết kế client: composition, state, API và UML

Compose trong khối poll SCR-M03-04 ở /p/{id}, chỉ tác giả, không page mới. DateTimeField nhận/hiện múi giờ locale nhưng gửi ISO instant có offset; pending chung ngăn người dùng đồng thời đổi hạn/kết thúc/thêm. newLabel rỗng ban đầu; giữ khi400; commit thì ghép PollView và clear label của đúng request. Không cho sửa/xóa lựa chọn cũ hoặc đổi mode/showResultBeforeVote sau gửi. Poll closed hiện readonly, không hiện hành động mở lại. Client timer chỉ UX, server Clock quyết định closed.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PollManagementPanel {
        +deadlineInput DateTimeField
        +endNowButton Button
        +newOptionInput TextField
        +addOptionButton Button
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PollView
        -expiresAt string
        -newLabel string
        +load() Promise~void~
        +changeDeadline(input) Promise~void~
        +endPoll(input) Promise~void~
        +appendPollOption(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +changeDeadline(postId,input) Promise~PollView~
        +endPoll(postId,input) Promise~PollView~
        +appendPollOption(postId,input) Promise~PollView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PollView {
        +id number
        +isClosed boolean
        +expiresAt string
        +options PollOptionView[]
      }
    }
    PollManagementPanel --> PostApi
    PostApi --> SharedApi
    PollManagementPanel --> PollView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--default--desktop--dark.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--default--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--validation--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PollWorkflow điều phối ngoài write transaction; PollWriteTx bean @Transactional gọi UserMutationAccess và PollServiceImpl, bắt buộc notice khi có close transition. PollService giữ repository/entity poll. Controller phân biệt3endpoint nhưng cùng owner transaction protocol. PollCloseJob mỗi phút theo ARCH dùng cùng closeDue transition, không giả actor người dùng; NotificationService sở hữu recipient/mute/notice, dispatcher chỉ sau commit.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class PollController {
        +changeDeadline(actor,id,input) ApiResponse~PollView~
        +endPoll(actor,id) ApiResponse~PollView~
        +appendOption(actor,id,input) ApiResponse~PollView~
      }
      class PollWorkflow {
        +execute(actor,id,command) PollView
      }
      class PollWriteTx {
        +apply(actor,id,command) PollCommitted
        +closeDue(id) PollCommitted
      }
      class PollCloseJob {
        +tick() BatchResult
      }
    }
    namespace Service {
      class PollService {
        <<interface>>
        +apply(actor,id,command) PollTransition
        +closeDue(id) PollTransition
        +view(transition,viewer) PollView
        +duePostIds(now,cursor,limit) IdPage
        +flushWrites() void
      }
      class PollServiceImpl {
        +apply(actor,id,command) PollTransition
        +closeDue(id) PollTransition
        +view(transition,viewer) PollView
        +duePostIds(now,cursor,limit) IdPage
        +flushWrites() void
      }
      class UserMutationAccess {
        +lockAndRequire(actor) ActorGrant
      }
      class NotificationService {
        +pollEnded(context) List~NotificationReceipt~
      }
      class NotificationPushService {
        +pushCommitted(receipts) void
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
      }
      class PollRepository {
        +findByPostIdForUpdate(id) Optional~Poll~
        +duePostIds(now,cursor,limit) IdPage
        +optionCount(id) int
        +flush() void
      }
      class PollOptionRepository {
        +save(option) PollOption
      }
    }
    namespace Entity {
      class Poll {
        +expiresAt Instant
        +isClosed boolean
        +changeDeadline(newDeadline,now) boolean
        +endNow(now) boolean
        +closeIfDue(now) boolean
      }
      class PollOption {
        +id Long
        +label String
        +PollOption(label,poll)
      }
    }
    PollController --> PollWorkflow
    PollWorkflow --> PollWriteTx
    PollWriteTx --> PollService
    PollServiceImpl ..|> PollService
    PollWriteTx --> UserMutationAccess
    PollWriteTx --> NotificationService
    PollWorkflow --> NotificationPushService
    PollServiceImpl --> PostRepository
    PollServiceImpl --> PollRepository
    PollServiceImpl --> PollOptionRepository
    PollRepository --> Poll
    PollOptionRepository --> PollOption
    Poll "1" -- "2..10" PollOption
    PollCloseJob --> PollService
    PollCloseJob --> PollWriteTx
    PollCloseJob --> NotificationPushService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type PollDeadlineRequest={expiresAt:string} // ISO instant cóoffset
type PollOptionRequest={label:string}
type PollCommand={kind:'DEADLINE';expiresAt:string}|{kind:'CLOSE_NOW'}|{kind:'APPEND';label:string}
type PollCommitted={view:PollView;receipts:NotificationReceipt[]}
```
PATCH `/api/v1/posts/{id}/poll/deadline`, POST `/poll/close` no body, POST `/poll/options`:200 PollView;400 invalid deadline/label/immutablefield/quota;401invalidproof;403notauthor;404notreadable/missing;409alreadyclosed. Equaldeadline=now làclose, pastdeadline reject. isClosed OR now>=expiresAt cấm reopen dù job chưa ghiisClosed.

PollRepository.optionCount→int; PollOptionRepository.save(new PollOption(label,poll)) giữids/labels/votes cũ. Source khôngcópositionfield, dùngidASC cho thứ tự append là lựa chọn kỹ thuật. Khôngimposeunique labels/maxlabel mới ngoài poll-editor nguồn. PollView fields map theo read-post. Event context chỉ post/poll ids+managedref attach FK; NotificationService.pollEnded lưu `Notification(POLL_ENDED,false,now,now,null,recipient,null,post,null,null,null,null,null,null,null,null,null)` cho mỗi recipient đã được M07 quyết định; không tự thêm email.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Ba command riêng: đổi expiresAt, kết thúc ngay, thêm option. Chỉ tác giả, không staff override. User→Post→Poll lock; kiểm quyền/state hiện tại, lấy now sau khóa.
2. Poll đã đóng hoặc đến hạn không được kéo dài để mở lại. Hạn mới<now bị400; ==now phải đóng ngay; >now chỉ đổi hạn. Kết thúc ngay đặt expiresAt=now và isClosed=true.
3. Thêm option chỉ khi poll mở và count<10. Constructor PollOption(label,poll) tạo một option mới; không sửa/xóa option cũ, mode hay showResultBeforeVote sau đăng. Validate label theo editor, không tự thêm question field vào entity không có cột đó.
4. Mọi lần false→true của isClosed phải gọi Notification owner ghi POLL_ENDED trong cùng transaction. Close/manual/job chạy đua chỉ có một transition. Lỗi notice persist phải rollback đóng poll; SSE sau commit, không SMTP hoặc provider dưới lock.
5. PollCloseJob mỗi phút gọi PollService tìm due IDs và áp closeDue bằng transaction riêng từng poll. Job không truy repository trực tiếp. View trả ngay kết quả hiện tại, không chờ cron cho command kết thúc tay.
6. Chọn một transaction cho poll và notice đảm bảo không đóng thiếu thông báo nhưng giữ lock lâu hơn. Ghi notice eventual nhẹ hơn nhưng trái hợp đồng required writes hiện hành, không dùng trong thiết kế này.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PollManagementPanel
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Đổi hạn poll
    U->>P: Đổi hạn poll
    P->>P: validate and capture PollDeadlineRequest
    P->>API: changeDeadline(postId,input)
    API->>H: apiFetch changeDeadline
    H->>BE: PATCH /api/v1/posts/id/poll/deadline
    BE-->>H: PollView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PollView
    else Kết thúc ngay
    U->>P: Kết thúc ngay
    P->>P: validate and capture EmptyCommand
    P->>API: endPoll(postId,input)
    API->>H: apiFetch endPoll
    H->>BE: POST /api/v1/posts/id/poll/close
    BE-->>H: PollView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PollView
    else Thêm lựa chọn
    U->>P: Thêm lựa chọn
    P->>P: validate and capture PollOptionRequest
    P->>API: appendPollOption(postId,input)
    API->>H: apiFetch appendPollOption
    H->>BE: POST /api/v1/posts/id/poll/options
    BE-->>H: PollView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PollView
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

7. Actor chủ động thực hiện nhánh Đổi hạn poll; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng PollDeadlineRequest, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Actor chủ động thực hiện nhánh Kết thúc ngay; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

16. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

17. Feature API nhận đúng EmptyCommand, actor/role từ credential chứ không body.

18. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

19. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

20. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

21. Giữ status/data.errors và domain details, không điều khiển bằng message.

22. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

23. Actor chủ động thực hiện nhánh Thêm lựa chọn; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

24. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

25. Feature API nhận đúng PollOptionRequest, actor/role từ credential chứ không body.

26. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

27. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

28. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

29. Giữ status/data.errors và domain details, không điều khiển bằng message.

30. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

31. Refresh DTO/cache theo committed state, bỏ stale result; khôi phục focus/aria-live. Không làm mất draft của command khác trên cùng trang.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PollController
    participant W as PollWorkflow
    participant T as PollWriteTx
    participant U as UserMutationAccess
    participant A as PollServiceImpl
    participant R as PostRepository
    participant P as PollRepository
    participant E as Poll
    participant OR as PollOptionRepository
    participant OE as PollOption
    participant N as NotificationService
    participant S as NotificationPushService
    C->>W: execute(actor,postId,command)
    W->>T: apply(actor,postId,command)
    T->>U: lockAndRequire(actor)
    T->>A: apply(actor,postId,command)
    A->>R: findByIdForUpdate(postId)
    A->>P: findByPostIdForUpdate(postId)
    P-->>A: current Poll or rejection
    alt Change deadline
    A->>E: changeDeadline(newExpiresAt,now)
    else Close immediately
    A->>E: endNow(now)
    else Append option
    A->>P: optionCount(pollId)
    P-->>A: optionCount
    A->>OE: new PollOption(label,poll)
    A->>OR: save(option)
    end
    A-->>T: PollTransition(changed,justClosed,context)
    opt justClosed
    T->>N: pollEnded(context)
    N-->>T: NotificationReceipt list
    end
    T->>A: view(transition,actor)
    A-->>T: PollView
    T->>A: flushWrites()
    T-->>W: PollCommitted after commit
    W->>S: pushCommitted(receipts)
    W-->>C:200 PollView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Endpoint bind Deadline(newExpiresAt),CloseNow hoặcAppendOption(label); không mass-assignment mode/options cũ.

2. Gọi bean proxy transaction, không để notification commit riêng rồi poll rollback.

3. Current sid/state/maintenance, User lock trước post, không cấp quyền vì FE hiện menu.

4. Post owner MANDATORY join cùng tx, không workflow đọc repo owner khác.

5. Query managed Post hoặc404 và abort trước null access.

6. Recheck authorId=actor, không staff override; Clock sau khóa và poll notclosed/notdue.

7. Đúng hạn coi đã đóng, không kéo dài để mở lại; no-write403/409/404 trước mutation.

8. new<now400; new==now đóng; new>now chỉ dời hạn, giữ toàn bộ votes/options.

9. Set expiresAt=now,isClosed=true nếu trước đó còn mở; không reopen.

10. Count dưới Poll lock, tối đa10; không đọccount từ FE.

11. Count>=10 reject400/409 quota trước insert, label theo validator poll editor.

12. Constructor source, append mới, không đổi label/ids hoặc phiếu cũ.

13. INSERT same tx, quota serialized với append khác; existing10th hợp lệ,11th bị từ chối.

14. Chỉ transition thực sự closed mới cần event, chưa serialize managed entity.

15. Owner M07 chọn recipient/mute theo nguồn và INSERT notice cùng tx; lỗi rollback close.

16. Scalar receipt cho aftercommit, không SMTP hoặc broadcast JPA entity trong tx.

17. PollView dựa current config/options/counts với read/result rule; closed kết quả được thấy.

18. Mapper không dùng textlabel của request để thay toàn bộoptions.

19. Flush required poll/option/notification, failure rollback tất cả.

20. Proxy trả view và receipts sau commit, không gọiSSE trước.

21. Best effort, fail push không làm close đã commit thành500/rollback giả.

22. Client ghép đúng epoch/post; không waiting cron để kết thúc ngay.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as PollCloseJob
    participant R as PollRepository
    participant T as PollWriteTx
    participant A as PollServiceImpl
    participant P as Poll
    participant N as NotificationService
    participant S as NotificationPushService
    J->>A: duePostIds(now,cursor,limit)
    A->>R: duePostIds(now,cursor,limit)
    R-->>A: candidate IdPage
    A-->>J: IdPage
    loop Each candidate transaction
    J->>T: closeDue(postId)
    T->>A: closeDue(postId)
    A->>P: closeIfDue(now)
    A-->>T: PollTransition
    opt justClosed
    T->>N: pollEnded(context)
    N-->>T: receipts
    end
    T-->>J: PollCommitted after commit
    J->>S: pushCommitted(receipts)
    end
```

[![Sequence — close-job-sequence](diagrams/close-job-sequence.svg)](diagrams/close-job-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Job chỉ gọi service owner Post để tìm poll đến hạn; không repository trực tiếp từ workflow.

2. Owner query keyset scalar postIds, isClosed=false và expiresAt<=now.

3. Danh sách ứng viên chưa quyết định transition, phải kiểm lại dưới khóa khi apply.

4. Mỗi phút theo ARCH, scan không gia hạn quyền bỏ phiếu.

5. System entry không giả tác giả; bean tx riêng, Post→Poll locks theo protocol.

6. Re-read managed Poll, Clock sau lock; manualclose trước đó thì no-op.

7. Conditional domain mutation giữ deadline gốc, true chỉ lần false→true.

8. Notdue/missing/alreadyclosed không notification mới.

9. AUT004 notice bắt buộc cùng transaction, rowclosed vànotices rollback chung.

10. Recipient/mute decision thuộc notification, không poll job tựquyết bằng SQL khácowner.

11. Không tạo dueclaim event riêng; isClosed transition dưới lock chống doubleworker.

12. Effect saucommit, fail reload từ DB; job khôngcấp lại quyền vote sauhạn.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-009 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Tác giả dời hạn sớm hơn nhưng vẫn sau hiện tại | E1.1 | FR-M03-09.01, BR-M03-14 |
| E2 | system | M2 | Người thao tác không phải tác giả | E2.1 | FR-M03-09.04 |
| E3 | system | M2 | Poll đã đóng | E3.1 | FR-M03-09.03, FR-M03-09.08, BR-M03-13, BR-M03-14, BR-M03-44 |
| E4 | system | M2 | Hạn mới trước hiện tại | E4.1 | FR-M03-09.05 |
| E5 | system | M2 | Hạn mới đúng thời điểm hiện tại | E5.1 | FR-M03-09.01, FR-M03-09.02, FR-M03-10.02, BR-M03-13, BR-M03-14 |
| E6 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E6.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 200 | Hạn sớm hơn nhưng>now được lưu. |
| E2 | 403 | Không phải author, không ghi dù staff. |
| E3 | 409 | Closed/due không mở lại, không đổi hạn. |
| E4 | 400 | Newdeadline<now, no-write. |
| E5 | 200 closed | Equalnow đóng và notice cùngtx, result công khai cho viewer cóquyền. |
| E6 | 401 | Guest no-write. |

### SC-M03-009 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm chính tác giả, poll chưa đóng và hạn không trước hiện tại; lưu hạn mới rồi trả cấu hình hiện hành, giữ lựa chọn/phiếu. Dữ liệu kết quả theo bước: Q301 vẫn mở; deadline=10/11 10:00; A/B/C và phiếu không đổi |
| E1.1 | SUCCESS | Hệ thống kiểm điều kiện rồi lưu hạn sớm hơn hợp lệ. Dữ liệu kết quả theo bước: hiện 08/11 10:00; từ 09/11 10:00 về 08/11 18:00; vẫn mở |
| E2.1 | REJECTED | Hệ thống từ chối thay đổi poll của người khác. Dữ liệu kết quả theo bước: Minh thao tác Q301 của Lan |
| E3.1 | REJECTED | Hệ thống từ chối đổi hạn/mở lại/đóng lại/thêm lựa chọn; không làm poll mở lại. Dữ liệu kết quả theo bước: Q301 Đã đóng |
| E4.1 | REJECTED | Hệ thống từ chối lưu hạn mới, giữ hạn hiện hành. Dữ liệu kết quả theo bước: hiện 08/11 10:00; hạn mới 08/11 09:00 |
| E5.1 | SUCCESS | Hệ thống nhận hạn bằng hiện tại là kết thúc ngay, chuyển poll Đã đóng, gửi sự kiện kết thúc và trả kết quả. Dữ liệu kết quả theo bước: hiện=deadline=08/11 10:00; từ lúc này không nhận/đổi/bỏ phiếu |
| E6.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### SC-M03-019 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người thao tác không phải tác giả | E1.1 | FR-M03-09.04 |
| E2 | system | M2 | Poll đã đóng | E2.1 | FR-M03-09.03, FR-M03-09.08, BR-M03-13, BR-M03-14, BR-M03-44 |
| E3 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E3.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Non-author no-write. |
| E2 | 409 | Alreadyclosed không phát lạievent. |
| E3 | 401 | Guest no-write. |

### SC-M03-019 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm tác giả và poll mở, đặt hạn bằng thời điểm hiện tại, chuyển Đã đóng; trả kết quả cuối cho người xem được bài và gửi sự kiện poll kết thúc tới M07. Dữ liệu kết quả theo bước: Q301 deadline=08/11 10:00, Đã đóng; A3 B2 C1 /6 →50/33/17%; không nhận phiếu tiếp |
| E1.1 | REJECTED | Hệ thống từ chối thay đổi poll của người khác. Dữ liệu kết quả theo bước: Minh thao tác Q301 của Lan |
| E2.1 | REJECTED | Hệ thống từ chối đổi hạn/mở lại/đóng lại/thêm lựa chọn; không làm poll mở lại. Dữ liệu kết quả theo bước: Q301 Đã đóng |
| E3.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### SC-M03-020 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người thao tác không phải tác giả | E1.1 | FR-M03-09.04 |
| E2 | system | M2 | Poll đã đóng | E2.1 | FR-M03-09.03, FR-M03-09.08, BR-M03-13, BR-M03-14, BR-M03-44 |
| E3 | system | M2 | Thêm lựa chọn khiến tổng vượt 10 | E3.1 | FR-M03-09.07 |
| E4 | system | M2 | Tác giả yêu cầu thêm/bỏ cả poll, sửa/xóa lựa chọn cũ hoặc đổi cấu hình sau gửi | E4.1 | FR-M03-03.11, BR-M03-11, BR-M03-44 |
| E5 | system | M2 | Thêm lựa chọn thứ10 khi poll còn mở | E5.1 | FR-M03-09.06, FR-M03-09.07, BR-M03-44 |
| E6 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E6.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Non-author no-write. |
| E2 | 409 | Closed noappend. |
| E3 | 400 | Vượt10 noINSERT. |
| E4 | 400 | Reject immutableconfig/options edit, no mass assignment. |
| E5 | 200 | Option thứ10 đượcappend, phiếucũgiữ. |
| E6 | 401 | Guest no-write. |

### SC-M03-020 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm tác giả, poll còn mở và tổng ≤10, thêm D và trả poll đã cập nhật; giữ các lựa chọn/phiếu cũ, không đổi chế độ. Dữ liệu kết quả theo bước: Q301 có A,B,C,D; D chưa có lượt chọn; các phiếu cũ không đổi |
| E1.1 | REJECTED | Hệ thống từ chối thay đổi poll của người khác. Dữ liệu kết quả theo bước: Minh thao tác Q301 của Lan |
| E2.1 | REJECTED | Hệ thống từ chối đổi hạn/mở lại/đóng lại/thêm lựa chọn; không làm poll mở lại. Dữ liệu kết quả theo bước: Q301 Đã đóng |
| E3.1 | REJECTED | Hệ thống từ chối lựa chọn thêm, giữ các lựa chọn trước đó. Dữ liệu kết quả theo bước: Đã có 10, thêm lựa chọn thứ11 |
| E4.1 | REJECTED | Hệ thống từ chối thay đổi bị khóa sau gửi; không dùng quyền thêm lựa chọn để vượt ràng buộc. Dữ liệu kết quả theo bước: P301 đã gửi; muốn xóa A hoặc đổi chọn nhiều sang chọn một |
| E5.1 | SUCCESS | Hệ thống nhận lựa chọn mới của tác giả vì tổng vẫn trong giới hạn, trả poll 10 lựa chọn. Dữ liệu kết quả theo bước: 9 lựa chọn cũ + lựa chọn thứ10 hợp lệ; giữ phiếu |
| E6.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### AUT-M03-002

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M03-002 | Đến đúng hạn của poll đang mở | Chuyển Đã đóng, từ đúng thời điểm hạn không nhận mới/đổi/bỏ phiếu và không thể mở lại. Mọi người có quyền xem bài thấy kết quả. Không cần actor giả đóng poll tự động. | FR-M03-10.01, FR-M03-08.06, FR-M03-08.10, BR-M03-13, BR-M03-14, BR-M03-15 |

### AUT-M03-004

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M03-004 | Poll chuyển Đã đóng do hết hạn hoặc kết thúc ngay | Gửi sự kiện poll kết thúc tới M07; phân phối thông báo thuộc M07, không bịa người bấm xác nhận hay lịch quét mới. | FR-M03-10.02 |

Kiểm kê luồng này: **15nhánh E, 18terminal rows**, 2AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Deadline now/past/future | Nowclose+notice;past400;futureaccepted khi poll cònmở |
| IMP-02 | Twoappend at9 | Mộtthành10, requestcòn lại rejectquota;no11 |
| IMP-03 | Manualclose/job race | Exactlyonefalse→true+one event, workerrepeatno-op |
| IMP-04 | Notice/flush failure | Rollbackclosed/deadline vànotices, noSSE |
| IMP-05 | Guest/non-author includingstaff | 401/403 không mutate |
| IMP-06 | Immutableconfig attack | No remove/addpoll, editoldoptions/mode/showBefore |
| IMP-07 | Cron lag | Duevote vẫnreject vàreadclosedresults |
| IMP-08 | Recipient owner/mute | M07 quyết định, PollEnded khôngtựemail |

## 11. Quyết định, source gap, dependency và trade-off

Không source GAP riêng cácSCpoll này. Required notification recipient/mute giữ contractownerM07; chưa có businessservice implementation trongskeleton. isClosed transition chốt idempotencyclose thay broker/outbox, queue/SSEkhôngphảiđiềukiệnđểvoteclosed. Cadence mỗi phút theoARCH, batchsize/timeout làtuning cầntest, khônghứaDBtickđúnggiây.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `source/backend/src/main/java/vn/ishare/post/entity/Poll.java` | f5ddba3715b94af8bdbae6cff303b18b117a1bcb5a5d9cf2bf1dc017835098fb |
| `source/backend/src/main/java/vn/ishare/post/entity/PollOption.java` | e2b3a602f5829d330dfe050c537e8b84b92a27df9e60693bb1db5b0ccb681df2 |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 33tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 15E/18terminal và2AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
