# Bỏ phiếu, đổi và rút phiếu poll — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:vote-poll revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-008: một hành trình đặt phiếu của chính người dùng vào poll đang mở, gồm đổi/rút phiếu. Chọn trạng thái đích cho API để retry cùng payload không đảo phiếu. Không thay poll config hoặc tạo point/upvote.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [PollSelection.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java)
- [PollOption.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollOption.java)
- [Poll.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Poll.java)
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
| Radio/Checkbox option ids | in | PollPanel.selectedOptionIds; typed PollVoteRequest |
| Vote / đổi phiếu | sub | PollVoteService.setVote(actor,postId,optionIds):PollView |
| Bỏ chọn | sub | Cùng method với tập rỗng, chỉ xóa own rows |
| Kết quả | out | PollViewMapper theo state mới, không giữ hidden counts |

### SC-M03-008 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Minh chọn A,C của Q301 và gửi phiếu. | Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07; trước đó Minh chưa vote | M2 | FR-M03-08.01, FR-M03-08.03, BR-M03-10, BR-M03-11 |
| M2 | SYSTEM | Hệ thống kiểm quyền và poll mở, bài không Khóa toàn bộ; ghi phiếu [A,C] của Minh và trả kết quả poll cho người đã vote theo tổng lượt chọn. | A3 B2 C1 /6 →50%,33%,17%; không thay phiếu người khác | END:SUCCESS | FR-M03-08.01, FR-M03-08.03, FR-M03-08.09, FR-M03-08.11, FR-M03-08.12, FR-M03-08.13, BR-M03-15, BR-M03-45 |

## 3. Thiết kế client: composition, state, API và UML

PollPanel nằm trong PostDetailPage SCR-M03-02. Radio khi single-choice/Checkbox khi multiple; state ids lấy từ PollView đã lọc, giữ draft selection riêng với persisted own ids. Rút phiếu gửi optionIds=[], không giữ results cũ nếu sau rút không còn quyền thấy kết quả. Guest chỉ đọc, nút yêu cầu login; full lock/closed vô hiệu thao tác theo model nhưng BE vẫn recheck. Command không gửi userId hoặc counts/percent. Hai nhánh cùng method đặt trạng thái đích, không toggle.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PollPanel {
        +optionInputs Checkbox[]
        +voteButton Button
        +withdrawButton Button
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PollView
        -selectedOptionIds number[]
        -originalSelection number[]
        +load() Promise~void~
        +setPollVote(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +setPollVote(postId,input) Promise~PollView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PollView {
        +id number
        +selectedOptionIds number[]
        +canViewResults boolean
        +results PollResult[] nullable
        +totalSelections number nullable
      }
    }
    PollPanel --> PostApi
    PostApi --> SharedApi
    PollPanel --> PollView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 38input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PollVoteController → PollVoteService interface/Impl transaction. UserMutationAccess khóa actor/sid trước Post→Poll; GroupPostPolicy xác nhận đọc/tương tác. SelectionRepository chỉ post owner gọi. VoterRef từ user owner chỉ attach FK. PollViewMapper dùng lại query/result policy read-post sau trạng thái phiếu mới.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PollVoteController {
        +setVote(actor,postId,input) ApiResponse~PollView~
      }
    }
    namespace Service {
      class PollVoteService {
        <<interface>>
        +setVote(actor,postId,input) PollView
      }
      class PollVoteServiceImpl {
        +setVote(actor,postId,input) PollView
      }
      class UserMutationAccess {
        +lockAndRequire(actor) ActorGrant
      }
      class GroupPostPolicy {
        +requireVote(post,actor) void
      }
      class PollViewMapper {
        +map(poll,ownIds,countsOrNull,now) PollView
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
      }
      class PollRepository {
        +findByPostIdForUpdate(postId) Optional~Poll~
        +optionIds(pollId) List~Long~
        +optionCounts(pollId) List~OptionCount~
      }
      class PollSelectionRepository {
        +findOwn(pollId,userId) List~PollSelection~
        +deleteAll(rows) void
        +saveAll(rows) List~PollSelection~
        +flush() void
      }
    }
    namespace Entities {
      class Post {
        +lockLevel LockLevel
      }
      class Poll {
        +id Long
        +expiresAt Instant
        +isClosed boolean
        +allowMultiple boolean
      }
      class PollSelection {
        +PollSelection(option,voter)
        +pollOption PollOption
        +voter User
      }
      class PollOption {
        +id Long
        +label String
      }
    }
    PollVoteController --> PollVoteService
    PollVoteServiceImpl ..|> PollVoteService
    PollVoteServiceImpl --> UserMutationAccess
    PollVoteServiceImpl --> PostRepository
    PollVoteServiceImpl --> PollRepository
    PollVoteServiceImpl --> PollSelectionRepository
    PollVoteServiceImpl --> GroupPostPolicy
    PollVoteServiceImpl --> PollViewMapper
    Post "1" -- "0..1" Poll
    Poll "1" -- "2..10" PollOption
    PollOption "1" -- "0..*" PollSelection
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type PollVoteRequest={optionIds:number[]}
// PollView chính xác theo read-post/design.md: own ids, config/options, result gate và nullable counts.
```
PUT `/api/v1/posts/{id}/poll/vote`:200 PollView;401 guest/invalid proof;404 no poll/unreadable post;403 action denied/full lock;409 closed/due;400 shape/singlemultiple/option mismatch. Mutation transaction, Clock sau User→Post→Poll locks. Empty desired là withdraw, no-op nếu current cũng rỗng. Client không cần DELETE riêng hoặc userId parameter.

Query findOwn join PollOption→Poll (cùng owner post), predicate voterId=actorId; option refs từ validated poll. Unique(voter_id,poll_option_id) đề xuất cần kiểm schema vì mapping source chưa có unique pair. DELETE/save rows theo managed helpers hoặc SQL với explicit context refresh; không bulk delete rồi reuse inverse collections stale.

Reverse fields: selectedOptionIds=own persisted selection; closed/config=Poll; labels=PollOption; count/percent=selectionaggregate có quyền. Post/Group/User chỉ cung cấp grant, không để serialized User entity làm voter info.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. PUT nhận tập optionIds mong muốn, không toggle. Tập rỗng là rút phiếu; single-choice chỉ1 ID, multiple-choice tối đa toàn bộ option của chính poll. ID trùng hoặc cross-poll bị400 trước mutation.
2. Trong transaction khóa User actor→Post→Poll, kiểm current session/account/group/read grant. Tác giả được bỏ phiếu bài mình. COMMENT_LOCKED không cấm poll; FULLY_LOCKED chặn cả thêm, đổi và rút.
3. Lấy Clock sau khi chờ khóa. isClosed hoặc now>=expiresAt đều từ chối409; job chưa ghi đóng không kéo dài quyền vote. Missing Post/Poll404 phải kết thúc ngay.
4. So sánh tập hiện tại và tập đích. Nếu bằng nhau thì không ghi. Nếu khác, xóa các phiếu cũ của chính actor và chèn tập mới trong cùng transaction; unique(voter,option) và Poll lock chống trùng. Rollback phải phục hồi nguyên tập cũ khi lỗi.
5. Chỉ query counts nếu sau mutation viewer còn quyền xem kết quả; mở+ẩn kết quả+sau rút phiếu phải trả null. Dùng cùng mapper/công thức của read-post. Không cộng điểm, phát thông báo hoặc sửa cấu hình poll.
6. UI giữ draft selection riêng, single-flight command và chỉ apply response đúng epoch. Cách thay nguyên tập dễ kiểm invariant nhưng tốn DELETE/INSERT; diff từng row giảm write, đổi lại triển khai phức tạp hơn và vẫn phải cùng transaction/lock.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PollPanel
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Đặt hoặc đổi tập lựa chọn
    U->>P: Đặt hoặc đổi tập lựa chọn
    P->>P: validate and capture PollVoteRequest
    P->>API: setPollVote(postId,input)
    API->>H: apiFetch setPollVote
    H->>BE: PUT /api/v1/posts/id/poll/vote
    BE-->>H: PollView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PollView
    else Rút phiếu bằng tập rỗng
    U->>P: Rút phiếu bằng tập rỗng
    P->>P: validate and capture PollVoteRequest
    P->>API: setPollVote(postId,input)
    API->>H: apiFetch setPollVote
    H->>BE: PUT /api/v1/posts/id/poll/vote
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

7. Actor chủ động thực hiện nhánh Đặt hoặc đổi tập lựa chọn; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng PollVoteRequest, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Actor chủ động thực hiện nhánh Rút phiếu bằng tập rỗng; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

16. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

17. Feature API nhận đúng PollVoteRequest, actor/role từ credential chứ không body.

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
    participant C as PollVoteController
    participant A as PollVoteServiceImpl
    participant U as UserMutationAccess
    participant R as PostRepository
    participant PR as PollRepository
    participant G as GroupPostPolicy
    participant S as PollSelectionRepository
    participant E as PollSelection
    participant M as PollViewMapper
    C->>A: setVote(actor,postId,optionIds)
    A->>U: lockAndRequire(actor)
    U-->>A: ActorGrant
    A->>R: findByIdForUpdate(postId)
    R-->>A: Post or404
    A->>G: requireVote(post,actor)
    A->>PR: findByPostIdForUpdate(postId)
    PR-->>A: Poll or404
    break Closed, fully locked, forbidden or invalid shape
    A-->>C:409,403,400 or404 before writes
    end
    A->>PR: optionIds(pollId)
    PR-->>A: allowed ids
    A->>S: findOwn(pollId,actor.userId)
    S-->>A: managed own rows
    opt Desired set differs
    A->>S: deleteAll(oldOwnRows)
    loop Each desired option id
    A->>E: new PollSelection(optionRef,voterRef)
    A->>S: saveAll(newSelectionRows)
    end
    A->>S: flush()
    end
    opt Results permitted after desired selection
    A->>PR: optionCounts(pollId)
    PR-->>A: counts
    end
    A->>M: map(poll,desiredIds,countsOrNull,now)
    M-->>A: PollView
    A-->>C: PollView after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Typed request là tập lựa chọn đích, không clientvoter/count.

2. Trong transaction, khóa User/sid, current account/maintenance/consent/warning theo action, nhận voterRef cho FK.

3. Guest/invalid sid reject401 trước mutation; actor chính tác giả vẫn được vote theo FR08.11.

4. Serialize với lock/hide/delete và poll management, missing404 short-circuit.

5. Không đi tiếp với Optional rỗng hoặc post đã mất quyền.

6. Read/group restrictions và FULLY_LOCKED; COMMENT_LOCKED không tự cấm poll.

7. Post trước Poll; current now lấy sau chờ khóa, isClosed OR now>=expiresAt đều closed.

8. Không poll reject, không tự tạo Poll trong vote.

9. No new/change/withdraw khi due/full lock; không consume quyền dựa model FE cũ.

10. Query lựa chọn hiện hữu của đúng poll, không chấp nhận optionId thuộc poll khác.

11. Nonempty request phải1id nếu single hoặc1..all nếu multiple; duplicate ids reject400 đề xuất shape.

12. Chỉ phiếu của actor, User/Post/Poll lock serialize cùng poll.

13. So tập current vs desired; equal giữ nguyên/no write, không toggle hoặc phát effect trùng.

14. Chỉ xóa actor rows, giữ association nhất quán; empty desired là withdraw.

15. Constructor đúng source, references chỉ từ validated option/user owner, không SELECT hydrate bằng constructor.

16. INSERT new set trong cùng tx với old DELETE, không partialchanged vote.

17. Constraint unique(voter,option) và poll lock là safeguards; lỗi rollback cả tập cũ/mới.

18. GROUPBY option vàSUMselection denominator, không participants; sauwithdraw có thể không còn quyềnqueryresults.

19. Không trả voters list hoặc raw hidden stats.

20. Tập own ids persisted; results null nếu mở+hideBefore+đãrút, không echo cached counts cũ.

21. Round percent theo read-post contract, không tự sửa option configuration.

22. 200 sau transaction commit; không notice/email/points event vì vote poll không phải upvote.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-008 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Poll đã đóng, gồm thời điểm đúng hạn | E1.1 | FR-M03-08.06, BR-M03-13 |
| E2 | system | M2 | Bài Khóa toàn bộ | E2.1 | FR-M03-08.13 |
| E3 | user-choice | M1 | Người đã vote chọn đổi phiếu khi poll còn mở | E3.1 | FR-M03-08.04, FR-M03-08.09, FR-M03-08.12, BR-M03-16 |
| E4 | user-choice | M1 | Người đã vote muốn bỏ chọn trong khi poll còn mở | E4.1 | FR-M03-08.05, FR-M03-08.07, BR-M03-16 |
| E5 | system | M2 | Phiếu không đúng chế độ hoặc chứa lựa chọn không có sẵn | E5.1 | FR-M03-08.02, FR-M03-08.03, BR-M03-10, BR-M03-11 |
| E6 | system | M2 | Tác giả bình chọn poll của chính bài mình | E6.1 | FR-M03-08.01, FR-M03-08.11, BR-M03-45 |
| E7 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E7.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 409 closed | Không ghi, đúngdeadline đã đóng dù cron chưa chạy; giữ lựa chọn cũ. |
| E2 | 403 fully locked | Không ghi mọi loại new/change/withdraw. |
| E3 | 200 changed set | Atomic replace own rows, trả visible results theo source. |
| E4 | 200 own=[] | Xóa own rows, mở+hide results thì results=null ngay trong response. |
| E5 | 400 data.errors | No writes cho chế độ sai/cross-poll/unknown option, không partial apply. |
| E6 | 200 own-author vote | Tác giả được vote, cùng validation/lock như viewer. |
| E7 | 401 | Guest no writes, yêu cầu login theo UI. |

### SC-M03-008 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền và poll mở, bài không Khóa toàn bộ; ghi phiếu [A,C] của Minh và trả kết quả poll cho người đã vote theo tổng lượt chọn. Dữ liệu kết quả theo bước: A3 B2 C1 /6 →50%,33%,17%; không thay phiếu người khác |
| E1.1 | REJECTED | Hệ thống từ chối thao tác, không đổi phiếu đang có hoặc ghi phiếu mới. Dữ liệu kết quả theo bước: hiện=09/11 10:00=deadline; thao tác vote/đổi/bỏ đều bị từ chối |
| E2.1 | REJECTED | Hệ thống từ chối thao tác, không đổi phiếu đang có hoặc ghi phiếu mới. Dữ liệu kết quả theo bước: Q301 mở nhưng bài Khóa toàn bộ; kể cả tác giả vote |
| E3.2 | SUCCESS | Hệ thống kiểm điều kiện và thay phiếu cũ bằng phiếu mới của Minh, trả kết quả đã cập nhật; không ghi thành phiếu thứ hai. Dữ liệu kết quả theo bước: Chỉ phiếu Minh=[B]; số lượt chọn của A/C giảm, B tăng theo thay thế |
| E4.2 | SUCCESS | Hệ thống kiểm điều kiện rồi xóa phiếu Minh. Nếu cấu hình ẩn kết quả trước vote đang tắt hiển thị và poll vẫn mở, Minh thành người chưa vote nên không được thấy kết quả. Dữ liệu kết quả theo bước: Phiếu Minh không còn; không làm poll đóng; nếu tổng=0 thì không tự khẳng định phần trăm (NOTE-02) |
| E6.1 | SUCCESS | Hệ thống áp cùng điều kiện poll/mức khóa, ghi phiếu hợp lệ cho tác giả; không từ chối chỉ vì là chủ bài. Dữ liệu kết quả theo bước: U-LAN chọn [A]; phiếu thuộc Lan; Không khóa, Q301 mở |
| E7.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

Kiểm kê luồng này: **7nhánh E, 7terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | New/change/withdraw roundtrip | Own rows đúng desired, other users untouched, withdraw hides counts |
| IMP-02 | Wrong/cross-poll/duplicate option ids | 400 before DELETE, old rows intact |
| IMP-03 | Single-choice concurrent requests | Post/Poll serialization, không2selection khác nhau đồng thời |
| IMP-04 | Vote vs deadline close/extend | Clock afterlock, due cannot accept even if job lag |
| IMP-05 | Full vs comment lock | FULL403; commentlock không tựcấmvote |
| IMP-06 | Author/Guest | Author200sameconstraints, Guest401 |
| IMP-07 | Flush/constraint fail | Rollbackdeleteold+insertnew, no partialsets |
| IMP-08 | Multi-choice percent | Denominatorselection, replayno-op khôngtăngrows |

## 11. Quyết định, source gap, dependency và trade-off

Không source GAP riêng cho poll vote. API desired set và empty no-op là quyết định kỹ thuật để tránh toggle. Poll lock chung là phương án đơn giản bảo toàn single/multiple semantics, đổi lại contention poll lớn; unique constraint đơn lẻ không đủ cho single-choice. Counts/public results reuse read-post. Không nhầm sourceupvote/statistics với poll selections.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java` | 391cddb621c38fa5055ecadbcff6c98807a3e9c854607afc21b6f1f712563142 |
| `source/backend/src/main/java/vn/ishare/post/entity/PollOption.java` | e2b3a602f5829d330dfe050c537e8b84b92a27df9e60693bb1db5b0ccb681df2 |
| `source/backend/src/main/java/vn/ishare/post/entity/Poll.java` | f5ddba3715b94af8bdbae6cff303b18b117a1bcb5a5d9cf2bf1dc017835098fb |

### Kết quả tự review07/12/2026

- Render/--check: 4Mermaid/4SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 31tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 7E/7terminal và0AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
