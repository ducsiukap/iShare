# Đọc bài viết và kết quả poll theo quyền — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:read-post revision:1 -->

## 1. Hành trình, phạm vi và nguồn

Một hành trình đọc `/p/{id}` theo SC-M03-007, từ URL tới bài/poll được phép xem. Vote và history là continuation sang flow riêng; không tạo thông báo hoặc phiếu khi GET.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [Poll.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Poll.java)
- [PollSelection.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java)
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
| Title/body/author/grade/files/topics/tags | out | getPost(id,viewer):PostDetailView; post query aggregate qua owner ports |
| Poll options/config/result | out | PollViewMapper; ẩn counts trên server khi chưa vote và showBefore=false |
| Vote/History links | sub | Handoff vote-poll/view-revisions, không cùng transaction GET |

### SC-M03-007 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Minh mở đường dẫn bài P301. | P301 của U-LAN, ngoài nhóm; tiêu đề="Giải phương trình bậc hai"; nội dung chữ="x^2 + 2x + 1 = 0" (7 từ); Lớp bài=10, Lớp hồ sơ=12; Topic Toán trong danh mục; Tag #daiso; không có Accepted Answer/ảnh bìa; Đã đăng/Bình thường/Khóa toàn bộ; có poll Q301 | M2 | FR-M03-07.01 |
| M2 | SYSTEM | Hệ thống kiểm quyền/trạng thái, hiển thị tiêu đề, nội dung, tác giả, Lớp nếu có, tệp dưới nội dung, Topic/Tag hiện hành và poll. Bài Khóa toàn bộ vẫn đọc được. Nếu poll mở/ẩn kết quả và người xem chưa vote thì không trả kết quả; bài đã sửa có nhãn và nút lịch sử. | P301 của U-LAN, ngoài nhóm; tiêu đề="Giải phương trình bậc hai"; nội dung chữ="x^2 + 2x + 1 = 0" (7 từ); Lớp bài=10, Lớp hồ sơ=12; Topic Toán trong danh mục; Tag #daiso; không có Accepted Answer/ảnh bìa; Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07; Minh chưa vote; không hiện phần trăm; ảnh ở phần tệp | END:SUCCESS | FR-M03-07.01, FR-M03-07.02, FR-M03-07.03, FR-M03-07.04, FR-M03-07.05, FR-M03-07.07, BR-M03-17, BR-M03-18, BR-M03-39, BR-M03-49, FR-M03-02.03, FR-M03-08.07, FR-M03-12.01, BR-M03-04, FR-M05-04.04, FR-M05-04.05 |

## 3. Thiết kế client: composition, state, API và UML

PostDetailPage hiện có là placeholder tại feature `post`; compose PostBody, AttachmentList, AuthorHeader, TopicChip/Tag, PollPanel và action bar theo SCR-M03-02. `postId:number` từ route; `view:PostDetailView|null`, `loading:boolean`, `error:ApiError|null`, `requestGeneration:number`, `viewerEpoch:number` chụp lúc load; khi đổi route/epoch bỏ response cũ và xóa dữ liệu quyền cao khỏi UI. PollPanel nhận DTO đã lọc; không tự suy quyền từ việc có nút. Guest chỉ có đọc/lịch sử; các action vote/upvote/summary/bookmark chuyển sang flow tương ứng. Nội dung hiển thị qua PostBody an toàn, tệp ở dưới nội dung, không tự thêm ảnh bìa/Accepted Answer.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostDetailPage {
        +postBody PostBody
        +attachments AttachmentList
        +authorHeader AuthorHeader
        +pollPanel PollPanel
        +historyLink Link
        -postId number
        -view PostDetailView
        -requestGeneration number
        -viewerEpoch number
        -loading boolean
        -error ApiError
        +load() Promise~void~
      }
      class PollPanel {
        +poll PollView
        +render(poll) void
      }
      class PostBody {
        +renderSafe(content) SafeDocument
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PostDetailView {
        +id number
        +title string
        +content string
        +author AuthorView
        +gradeLevel GradeLevel
        +attachments AttachmentView[]
        +topics TopicView[]
        +tags TagView[]
        +poll PollView
        +hasRevisions boolean
        +allowedActions string[]
      }
      class PollView {
        +id number
        +isClosed boolean
        +allowMultiple boolean
        +expiresAt string
        +selectedOptionIds number[]
        +canViewResults boolean
        +results PollResult[] nullable
        +totalSelections number nullable
      }
    }
    PostDetailPage --> PostApi
    PostApi --> SharedApi
    PostDetailPage --> PostBody
    PostDetailPage --> PollPanel
    PostDetailPage --> PostDetailView
    PollPanel --> PollView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--anonymous--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--banned--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop--dark.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--forbidden--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--group-mod--desktop.dc.html): 45input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--guest--desktop.dc.html): 33input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--long--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu-muted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu-muted--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 48input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--not-found--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 49input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--pending--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 38input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected-ai--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review-deleted--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--tag-disabled--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostController.getPost(id,viewer) chỉ HTTP; PostQueryService interface và PostQueryServiceImpl sở hữu aggregate đọc. PostReadPolicy quyết định normal-route grant, không nhận context staff tùy ý từ query. UserPresentationService, GroupReadPolicy và TopicReadService là port owner; repository Post/Poll/Revision/Attachment thuộc post. Mapper dựng DTO explicit sau grant, không serialize entity. Constructor Post/Poll không xuất hiện khi GET vì ORM hydrate implicit.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PostController {
        +getPost(id,viewer) ApiResponse~PostDetailView~
      }
    }
    namespace Service {
      class PostQueryService {
        <<interface>>
        +getPost(id,viewer) PostDetailView
      }
      class PostQueryServiceImpl {
        +getPost(id,viewer) PostDetailView
      }
      class PostReadPolicy {
        +authorizeNormal(post,viewer,author,group) ReadGrant
      }
      class PostDetailMapper {
        +map(post,grant,author,attachments,taxonomy,poll,hasRevisions) PostDetailView
      }
      class PollViewMapper {
        +map(poll,ownSelection,counts,now) PollView
      }
    }
    namespace Repository {
      class PostRepository {
        +findById(id) Optional~Post~
        +attachmentsFor(id) List~AttachmentRow~
      }
      class PollRepository {
        +findByPostId(id) Optional~Poll~
        +ownSelectionIds(pollId,userId) List~Long~
        +optionCounts(pollId) List~OptionCount~
      }
      class PostRevisionRepository {
        +existsByPostId(id) boolean
      }
    }
    namespace OwnerPorts {
      class UserPresentationService {
        +forPost(authorId,viewer) AuthorPresentation
      }
      class GroupReadPolicy {
        +forPost(groupId,viewer) GroupAccess
      }
      class TopicReadService {
        +catalogForPost(id) TaxonomyView
      }
    }
    namespace Entity {
      class Post {
        +id Long
        +title String
        +content String
        +gradeLevel GradeLevel
        +publishState PublishState
        +modState ModState
        +lockLevel LockLevel
        +isAnonymous boolean
        +isPermanentlyDeleted boolean
      }
      class Poll {
        +id Long
        +allowMultiple boolean
        +showResultBeforeVote boolean
        +expiresAt Instant
        +isClosed boolean
      }
    }
    PostController --> PostQueryService
    PostQueryServiceImpl ..|> PostQueryService
    PostQueryServiceImpl --> PostRepository
    PostQueryServiceImpl --> PollRepository
    PostQueryServiceImpl --> PostRevisionRepository
    PostQueryServiceImpl --> PostReadPolicy
    PostQueryServiceImpl --> PostDetailMapper
    PostQueryServiceImpl --> PollViewMapper
    PostQueryServiceImpl --> UserPresentationService
    PostQueryServiceImpl --> GroupReadPolicy
    PostQueryServiceImpl --> TopicReadService
    PostRepository --> Post
    PollRepository --> Poll
    Post "1" -- "0..1" Poll
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type PostDetailView={id:number;title:string;content:string;gradeLevel:GradeLevel|null;author:AuthorView;
 attachments:AttachmentView[];topics:TopicView[];tags:TagView[];poll:PollView|null;
 hasRevisions:boolean;allowedActions:PostAction[]}
type PollView={id:number;allowMultiple:boolean;expiresAt:string;isClosed:boolean;options:{id:number;label:string}[];
 selectedOptionIds:number[];canViewResults:boolean;results:{optionId:number;count:number;percent:number}[]|null;
 totalSelections:number|null}
```

GET `/api/v1/posts/{postId}`:200 PostDetailView,404 normal-route unavailable,401 invalid supplied credential. Read-only, Cache-Control:no-store theo viewer. Không staff-context flag trong request này. AuthorView che cả id/username/avatar gốc khi anonymous grant không cho hiện; user/group owner trả presentation, không suy permission chỉ từ role.

| Query / owner | Input → result / predicate |
|---|---|
| PostRepository.findById | id→Optional<Post>, không hydrate foreign associations để kiểm group/lifecycle |
| PostRepository.attachmentsFor | postId→AttachmentRow[] gồm6field hiện có; no DB write |
| PollRepository.findByPostId/ownSelectionIds | postId→Optional<Poll>; pollId+viewerId→chỉ ids của viewer |
| PollRepository.optionCounts | pollId→counts theo option, chỉ thực thi khi canViewResults |
| PostRevisionRepository.existsByPostId | postId→boolean, true tạo nhãn/link history |
| User/Group/Topic owner ports | author lifecycle/anonymous identity, membership, catalog links hiện hành |

Reverse mapping: title/content/grade=Post; author masked=UserPresentation+GroupReadPolicy; attachments=PostAttachment projection; taxonomy=TopicReadService; poll=Poll/PollOption/PollSelection; hasRevisions=exists(PostRevision). Điểm/upvote/bookmark/comment action view theo owner flow khác, không tự đưa raw target authorId vào payload vì cần UI avatar.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Nhận postId và viewer đã xác minh. Post không tồn tại phải trả404 ngay, trước khi dùng authorId hoặc gọi service khác. GET không tạo Post/Poll và không ghi trạng thái đóng poll.
2. Lấy lifecycle/identity từ User owner và quyền nhóm từ Group owner. PostReadPolicy kiểm normal-route grant: tác giả có quyền riêng tới trước permanent-delete; staff không được đọc mọi bài riêng tư chỉ vì có role. FULLY_LOCKED vẫn cho đọc theo quyền.
3. Chỉ sau grant mới đọc tệp, taxonomy, lịch sử và poll. Anonymous phải che cả ID/username/avatar gốc, không chỉ tên. DTO không được chứa field bị cấm rồi nhờ FE ẩn.
4. Poll coi đã đóng khi isClosed hoặc now>=expiresAt. Kết quả chỉ được query khi đóng, showResultBeforeVote hoặc viewer có phiếu. Nếu không đủ quyền, results và totalSelections phải null; sau rút phiếu không giữ counts cũ.
5. Tỷ lệ = số selections của option / tổng selections, làm tròn từng option; không dùng số người tham gia. Ví dụ3/2/1→50/33/17. Tổng0 hiển thị0% là lựa chọn kỹ thuật đã ghi rõ.
6. Mapper dựng view allowlist, query theo batch để tránh N+1. Client render nội dung an toàn, bỏ response sai route/auth epoch. Không fallback sang contextual review vì normal read bị từ chối.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người đọc
    participant P as PostDetailPage
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    participant B as PostBody
    participant PV as PollPanel
    U->>P: Open /p/id
    P->>P: capture generation and viewer epoch
    P->>API: getPost(postId)
    API->>H: apiFetch post read
    H->>BE: GET /api/v1/posts/id
    alt Read allowed
    BE-->>H:200 PostDetailView
    H-->>API: verified data
    API-->>P: PostDetailView
    P->>B: renderSafe(content)
    B-->>P: SafeDocument
    P->>PV: render(poll)
    PV-->>P: poll state and allowed actions
    else Unavailable or denied
    BE-->>H:404 or auth rejection
    H-->>API: typed error
    API-->>P: NotFound or auth state
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route thường, Guest hoặc viewer có phiên được xác minh; không truyền isAuthor/isMod làm quyền.

2. Clear view/cached counts của post hoặc viewer trước, bật loading và cancel request cũ.

3. Feature API typed id, chỉ GET normal route.

4. Optional auth policy, invalid token không được tự tạo owner grant.

5. Một Server tại HTTP boundary, no-store theo viewer/context.

6. Kết quả đã lọc author/poll/permissions trên BE; raw denied fields không có trong JSON.

7. Kiểm numeric status/code/schema, không branch bằng message.

8. Chỉ apply nếu generation+epoch hiện hành, không hydrate foreign stores từ entity.

9. Sanitize/escape nội dung và LaTeX theo UI handoff, không arbitrary script/HTML.

10. Render tiêu đề/nội dung, tệp dưới nội dung; grade dùng post.gradeLevel, không profile.gradeLevel.

11. Panel chỉ render results khi canViewResults=true; null không trở thành cached counts cũ.

12. Full lock vẫn đọc nhưng không vote; đóng poll hiện kết quả; vote/history là flow tiếp theo, không mutation vì GET.

13. Không có header/content/tệp/poll leak trong error, kể cả vĩnh viễn xóa.

14. Không đổi404 thành empty post hay retry protected action vô hạn.

15. Xóa view cũ, phục hồi loading/focus, không redirect sang staff review vì role.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostController
    participant A as PostQueryServiceImpl
    participant R as PostRepository
    participant U as UserPresentationService
    participant G as GroupReadPolicy
    participant P as PostReadPolicy
    participant T as TopicReadService
    participant PR as PollRepository
    participant RV as PostRevisionRepository
    participant PM as PollViewMapper
    participant M as PostDetailMapper
    C->>A: getPost(postId,verifiedViewer)
    A->>R: findById(postId)
    R-->>A: Optional Post
    break Post not found
    A-->>C:404 numeric envelope
    end
    A->>U: forPost(authorId,viewer)
    U-->>A: AuthorPresentation
    A->>G: forPost(groupId,viewer)
    G-->>A: GroupAccess
    A->>P: authorizeNormal(post,viewer,author,group)
    break Missing or denied normal read
    P-->>A: unavailable grant
    A-->>C:404 envelope
    end
    P-->>A: ReadGrant
    A->>R: attachmentsFor(postId)
    R-->>A: List AttachmentRow
    A->>T: catalogForPost(postId)
    T-->>A: TaxonomyView
    A->>PR: findByPostId(postId)
    PR-->>A: Optional Poll
    opt Poll exists
    A->>PR: ownSelectionIds(pollId,viewerId)
    PR-->>A: own option ids
    opt Closed or showBeforeVote or own selection exists
    A->>PR: optionCounts(pollId)
    PR-->>A: List OptionCount
    end
    A->>PM: map(poll,ownSelection,countsOrNull,now)
    PM-->>A: PollView
    end
    A->>RV: existsByPostId(postId)
    RV-->>A: hasRevisions
    A->>M: map(post,grant,author,attachments,taxonomy,poll,hasRevisions)
    M-->>A: PostDetailView
    A-->>C: PostDetailView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller bind normal route, optional verified viewer, không nâng quyền bằng query context.

2. Query chính post owner, ORM hydrate implicit, không constructor Post.

3. Missing target phải reject trước chạm field hoặc truy attachments.

4. Không có Post thì kết thúc ngay, trước truy cập authorId/groupId hoặc gọi owner khác.

5. User owner xác định lifecycle/current identity, role BANNED không được lẫn với public nhãn tác giả.

6. Grant/masked identity chỉ theo policy, không raw email/password/anonymous authorId.

7. Group owner cấp membership/private/hidden/removal scope, null group cho ngoài nhóm.

8. Không SQL GroupMember qua post repository hoặc JPA graph.

9. Áp FR07: PUBLISHED/NORMAL công khai, lifecycle/group restrictions; author có thể đọc tới trước permanent-delete; staff không blanket bypass.

10. 404 safe, chưa tải tệp hoặc counts; staff contextual path là flow review riêng.

11. No-write rejection, không có body snapshot bị cấm trong details.

12. Grant nêu identity/actions, full lock không chặn read.

13. Own projection id/kind/fileFormat/fileSize/fileUrl/fileName; không gọi storage provider để đọc metadata.

14. Attachment URL chỉ cấp sau read grant; không thêm ảnh bìa.

15. Topic owner trả catalog/link hiện hành, disabled Tag thể hiện theo FR-M05, không đọc foreign tables tại post.

16. Đã lọc quyền/catalog, không stale embedded names từ revision.

17. Poll optional, read closure effective từ isClosed OR now>=expiresAt, không cần GET ghi đóng.

18. Không poll thì map null và bỏ các query sau của poll.

19. Chỉ authenticated viewer của chính mình; Guest ownSelection=[] không query userId giả.

20. Không trả ai khác đã chọn gì.

21. GROUP BY optionId COUNT(selection), denominator SUM selections, không DISTINCT voters.

22. Không count query/export raw results khi hidden result gate không đạt.

23. ROUND_HALF_UP(count*100/totalSelections), zero denominator→0% đề xuất kỹ thuật; không ép tổng thành100.

24. Ẩn kết quả: results=null,totalSelections=null; option labels/config vẫn có.

25. Own query để nhãn đã sửa và link lịch sử, không User displayName history.

26. Read boolean không INSERT revision mới.

27. Map title/content/postgrade, masked author, safe attachments/poll and allowedActions.

28. Explicit DTO constructor allowlist, không JPA collections hoặc denied author identifiers.

29. Read transaction/query kết thúc, không notification/session/commit workflow giả.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-007 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người khác tác giả không có quyền đọc | E1.1 | FR-M03-07.02, BR-M03-18, BR-M03-49 |
| E2 | system | M2 | Bài thuộc nhóm Private, người xem không là thành viên | E2.1 | FR-M11-03.06 |
| E3 | system | M2 | Bài bị module khác ẩn | E3.1 | FR-M03-07.01, FR-M01-13.01 |
| E4 | system | M2 | Bài đã xóa hẳn mở bằng URL thường, kể cả tác giả | E4.1 | FR-M03-07.05 |
| E5 | system | M2 | Tác giả xem bài của mình chưa bị xóa hẳn | E5.1 | FR-M03-07.03, FR-M03-07.04, FR-M03-06.05, BR-M03-49 |
| E6 | system | M2 | Poll mở, người xem đã vote hoặc bật hiện kết quả trước vote | E6.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-07.03, FR-M03-07.04, FR-M03-07.05, FR-M03-07.07, BR-M03-17, BR-M03-18, BR-M03-39, BR-M03-49, FR-M03-08.07, FR-M03-08.08, FR-M03-08.09, FR-M03-08.10, FR-M03-08.12, BR-M03-15 |
| E7 | system | M2 | Poll đã đóng, bất kể tùy chọn hiện kết quả trước vote | E7.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-07.03, FR-M03-07.04, FR-M03-07.05, FR-M03-07.07, BR-M03-17, BR-M03-18, BR-M03-39, BR-M03-49, FR-M03-08.07, FR-M03-08.08, FR-M03-08.09, FR-M03-08.10, FR-M03-08.12, BR-M03-15 |
| E8 | user-choice | M2 | EP-READ-VOTE: người đang đọc quyết định vote | E8.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-07.03, FR-M03-07.04, FR-M03-07.05, FR-M03-07.07, BR-M03-17, BR-M03-18, BR-M03-39, BR-M03-49, FR-M03-08.07, FR-M03-08.01, FR-M03-08.03, FR-M03-08.09, FR-M03-08.12, FR-M03-08.13, BR-M03-11, BR-M03-15 |
| E9 | user-choice | M2 | EP-READ-HISTORY: người xem chọn lịch sử sau khi bài đã được trả | E9.1 | FR-M03-12.01, FR-M03-12.02, FR-M03-12.03, FR-M03-12.04, BR-M03-27 |
| E10 | system | M1 | ACT-001 — Guest có quyền đọc bài công khai; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E10.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-07.03, FR-M03-07.04, FR-M03-07.05, FR-M03-07.07, BR-M03-17, BR-M03-18, BR-M03-39, BR-M03-49, FR-M03-08.07, FR-M03-08.08, FR-M03-08.09, FR-M03-08.10, FR-M03-08.12, BR-M03-15 |
| E11 | system | M1 | ACT-001 — Guest không có quyền đọc bài do Private/trạng thái; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E11.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-12.04, FR-M03-07.05 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 404; auth failure401 theo credential | Không ghi, không trả nội dung/tệp/poll. Normal route không được tự chuyển sang contextual staff read. |
| E2 | 404; auth failure401 theo credential | Không ghi, không trả nội dung/tệp/poll. Normal route không được tự chuyển sang contextual staff read. |
| E3 | 404; auth failure401 theo credential | Không ghi, không trả nội dung/tệp/poll. Normal route không được tự chuyển sang contextual staff read. |
| E4 | 404; auth failure401 theo credential | Không ghi, không trả nội dung/tệp/poll. Normal route không được tự chuyển sang contextual staff read. |
| E5 | 200 author read | Chưa permanent-delete; áp author grant theo nguồn, không ghi hoặc tự publish bài. |
| E6 | 200 PollView được lọc | Closed/showBefore/own-vote thì có results; Guest chỉ khi read grant hợp lệ; không lộ voter identities. |
| E7 | 200 PollView được lọc | Closed/showBefore/own-vote thì có results; Guest chỉ khi read grant hợp lệ; không lộ voter identities. |
| E8 | Handoff vote-poll | GET không ghi phiếu; POST/PUT vote tiếp tục recheck quyền/poll deadline theo flow riêng. |
| E9 | Handoff view-revisions | Lịch sử endpoint tự kiểm read grant hiện hành, không dùng quyền FE cached. |
| E10 | 200 PollView được lọc | Closed/showBefore/own-vote thì có results; Guest chỉ khi read grant hợp lệ; không lộ voter identities. |
| E11 | 404; auth failure401 theo credential | Không ghi, không trả nội dung/tệp/poll. Normal route không được tự chuyển sang contextual staff read. |

### SC-M03-007 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, hiển thị tiêu đề, nội dung, tác giả, Lớp nếu có, tệp dưới nội dung, Topic/Tag hiện hành và poll. Bài Khóa toàn bộ vẫn đọc được. Nếu poll mở/ẩn kết quả và người xem chưa vote thì không trả kết quả; bài đã sửa có nhãn và nút lịch sử. Dữ liệu kết quả theo bước: P301 của U-LAN, ngoài nhóm; tiêu đề="Giải phương trình bậc hai"; nội dung chữ="x^2 + 2x + 1 = 0" (7 từ); Lớp bài=10, Lớp hồ sơ=12; Topic Toán trong danh mục; Tag #daiso; không có Accepted Answer/ảnh bìa; Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07; Minh chưa vote; không hiện phần trăm; ảnh ở phần tệp |
| E1.1 | REJECTED | Hệ thống không cung cấp nội dung qua đường đọc thông thường; với bài Đã xóa hẳn báo bài không tồn tại. Không tự chuyển sang quyền xem lại kiểm duyệt. Dữ liệu kết quả theo bước: P301 Nháp/Bị từ chối/Chờ duyệt/Tự ẩn, hoặc Bị gắn cờ/Bị Mod ẩn; mở URL thường |
| E2.1 | REJECTED | Hệ thống không cung cấp nội dung qua đường đọc thông thường; với bài Đã xóa hẳn báo bài không tồn tại. Không tự chuyển sang quyền xem lại kiểm duyệt. Dữ liệu kết quả theo bước: P301 thuộc G31 Private; Minh ngoài G31 |
| E3.1 | REJECTED | Hệ thống không cung cấp nội dung qua đường đọc thông thường; với bài Đã xóa hẳn báo bài không tồn tại. Không tự chuyển sang quyền xem lại kiểm duyệt. Dữ liệu kết quả theo bước: Tác giả DEACTIVATED/DELETED; hoặc nhóm Bị ẩn; hoặc bài bị gỡ khỏi nhóm |
| E4.1 | REJECTED | Hệ thống không cung cấp nội dung qua đường đọc thông thường; với bài Đã xóa hẳn báo bài không tồn tại. Không tự chuyển sang quyền xem lại kiểm duyệt. Dữ liệu kết quả theo bước: P301 Đã xóa, permanent=true |
| E5.1 | SUCCESS | Hệ thống cho chính tác giả xem bài ở trạng thái đăng hiện có; hiển thị nội dung, lý do từ chối khi có và quyền thao tác riêng, không tự làm bài công khai. Dữ liệu kết quả theo bước: U-LAN; P301 Nháp/Bị từ chối/Chờ duyệt/Tự ẩn/Đã xóa còn hạn theo từng snapshot độc lập; permanent=false |
| E6.1 | SUCCESS | Hệ thống trả bài được phép và kết quả poll theo số lượt chọn/tổng lượt chọn, làm tròn số nguyên; không chia theo số người vote. Dữ liệu kết quả theo bước: A=3, B=2, C=1; tổng=6 → 50%,33%,17%; nếu cùng 1/3 thì 33%×3=99%, không ép về 100% |
| E7.1 | SUCCESS | Hệ thống trả bài được phép cùng kết quả phần trăm cho mọi người xem bài, không yêu cầu vote trước. Dữ liệu kết quả theo bước: Q301 Đã đóng; 1,1,4 trên tổng6 → 17%,17%,67% (101%); tổng>0 |
| E8.3 | SUCCESS | Hệ thống kiểm lại phiên/poll/mức khóa và lựa chọn, ghi phiếu, trả bài với kết quả mà người đã vote được xem. Dữ liệu kết quả theo bước: Phiếu Minh=[A,C]; kết quả mẫu A3 B2 C1 →50/33/17%; không rời ngữ cảnh đọc |
| E9.3 | SUCCESS | Hệ thống kiểm lại quyền đọc, trả nội dung các phiên bản trước cùng người sửa/thời điểm trong ngữ cảnh bài. Dữ liệu kết quả theo bước: Phiên bản trước V1: nội dung "Cách giải thứ nhất", U-LAN sửa 08/11 09:00; V2: "Cách giải thứ hai", U-LAN sửa 08/11 10:00; nội dung hiện hành "Cách giải thứ ba" |
| E10.2 | SUCCESS | Hệ thống kiểm quyền rồi trả tiêu đề/nội dung/tác giả/Lớp/tệp/poll; poll mở ẩn kết quả và Guest chưa vote thì không trả kết quả, poll đóng tổng>0 thì trả phần trăm. Dữ liệu kết quả theo bước: P301 của U-LAN, ngoài nhóm; tiêu đề="Giải phương trình bậc hai"; nội dung chữ="x^2 + 2x + 1 = 0" (7 từ); Lớp bài=10, Lớp hồ sơ=12; Topic Toán trong danh mục; Tag #daiso; không có Accepted Answer/ảnh bìa; Q301: A="Phương pháp thế", B="Phân tích nhân tử", C="Dùng công thức"; chọn nhiều; ẩn kết quả trước vote; hạn 09/11/2026 10:00 +07; hiện 08/11/2026 10:00 +07 |
| E11.2 | REJECTED | Hệ thống không cung cấp nội dung bài/lịch sử; không để quyền đọc công khai vượt quyền nhóm/trạng thái. Dữ liệu kết quả theo bước: Không có dữ liệu riêng tư trả cho Guest |

Kiểm kê luồng này: **11nhánh E, 12terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Guest/visitor/private/permanent states | 404 trước aggregate khi không có grant; lock full vẫn read |
| IMP-02 | Anonymous payload inspection | Không raw authorId/username/private profile trong JSON |
| IMP-03 | Hidden poll result | Không counts/total/percent trong body, không query count trước guard |
| IMP-04 | Multi-choice percentages | 3/2/1 trên6→50/33/17; denominator không participants |
| IMP-05 | Role-context mismatch | Staff normal route không đọc draft/rejected/self-hidden tùy tiện |
| IMP-06 | Route/auth race | Response cũ không hiện header/count quyền owner cho viewer mới |
| IMP-07 | Current taxonomy/file mapping | Postgrade khác profilegrade, files dưới content, disabledtag theo owner |
| IMP-08 | Side-effect absence | GET không new revision/poll vote/notice/session; owner ports errors fail safe |

## 11. Quyết định, source gap, dependency và trade-off

Không GAP nghiệp vụ riêng trong SC-M03-007. Snapshot nhất quán nhiều owner và query plans là nghĩa vụ triển khai, không phải đã chạy. Denominator0 hiển thị0% là lựa chọn kỹ thuật cần thống nhất UI. Mẫu cũ author/read policy không override FR07 contextual restrictions. Dùng owner ports bảo vệ ranh giới nhưng cần batch/projection để tránh N+1; native cross-owner SQL ít call hơn nhưng trái ADR Q05 nên không chọn.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/post/entity/Poll.java` | f5ddba3715b94af8bdbae6cff303b18b117a1bcb5a5d9cf2bf1dc017835098fb |
| `source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java` | 391cddb621c38fa5055ecadbcff6c98807a3e9c854607afc21b6f1f712563142 |

### Kết quả tự review07/12/2026

- Render/--check: 4Mermaid/4SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 59tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 11E/12terminal và0AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
