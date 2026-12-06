<!-- [Vietnamese Doc] Đặc tả chi tiết triển khai, hợp đồng API và sơ đồ tuần tự cho M04 — Bình luận và trả lời bình luận. -->

# M04 — Bình luận và trả lời bình luận — Chi tiết triển khai

- **Hành trình đã chốt:** Hành trình đơn bao phủ toàn bộ vòng đời tương tác bình luận hai cấp dưới bài viết (`SCR-M04-01` trong `SCR-M03-02`, route `/p/:id`), xem lại chỉ đọc bình luận đã bị xử lý của tác giả (`SCR-M04-02`, route `/c/:id`) và tác vụ quét AI bất đồng bộ theo tốc độ trả lời (`CommentScanJob`, 30 giây `fixedDelay`).
- **Tác nhân:** `ACT-001` (Guest — chỉ đọc bài công khai), `ACT-002` (User có phiên — đọc, viết gốc, trả lời 2 cấp, sửa/xóa/xem lại bình luận của mình), `ACT-003` (Mod/Admin — kế thừa quyền User trên bình luận của mình, không có đặc quyền sửa/xóa/xem lại bình luận người khác trong M04), và bộ lập lịch hệ thống (`CommentScanJob`).
- **Điểm kích hoạt:** Người xem mở khu bình luận của `/p/:id`, đổi tiêu chí sắp xếp, nhập và gửi bình luận gốc / trả lời, chọn `Sửa bình luận` / `Xóa bình luận` trên mục của mình, mở `/c/:id` từ thông báo/khiếu nại, hoặc `CommentScanJob` chạy mỗi 30 giây sau lượt trước.
- **Tiền điều kiện:** Dữ liệu bài viết (`posts`) và tài khoản (`users`, `user_warning_statuses`) tồn tại trong PostgreSQL; mọi request có token đi qua `RequestGateFilter` (`AccountGate`). Guest chỉ đọc khi bài hiển thị công khai.
- **Kết quả nghiệp vụ:** Luồng bình luận hai cấp hiển thị nhất quán (sắp xếp `Top`/`Mới nhất`/`Cũ nhất`, trả lời cũ→mới, dòng trích dẫn hiện tại 1 dòng, dấu `[Bình luận đã bị xóa]`, dòng `"trả lời [bình luận đã bị xóa]"`, nhãn `(đã chỉnh sửa)`, số bình luận bình thường); tạo mới hiển thị ngay ở `NORMAL` không quét AI đồng bộ; xóa mềm luôn giữ `content` và trừ điểm một lần; `CommentScanJob` quét bất đồng bộ luồng vượt ngưỡng, không giữ giao dịch khi gọi OpenAI và chống ghi đè kết quả cũ.
- **Baseline nguồn:** `FR-M04` v1.4 (Đã chốt), `FR-M08` v1.7 (Đã chốt), `US-M04` (Chờ duyệt), `SC-M04` v1.5 (Đang soạn), `ARCH-001` v0.5 (Chờ duyệt triển khai), `CD-M04` v1.0 & `DB-M04` v1.0 (Đã chốt), bàn giao UI `screen-inventory.md` / `routes.md` v1.1 / `UI-KIT.md` v1.2 / `DESIGN.md` v1.3 và artboard cục bộ `SCR-M04-01`, `SCR-M04-02`.
- **Liên kết cùng bộ:** [Kết quả phân tích và thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế (Mục 5.4)](report.md).

---

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1 Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh / Chuyển trạng thái | Yêu cầu FR / BR | Kịch bản SC | Thao tác phân tích (`analysis-design.md`) | Điểm vào thực thi |
|---|---|---|---|---|
| Đọc luồng 2 cấp, mặc định `Top`, đổi `Mới nhất`/`Cũ nhất`, trả lời cũ→mới, Guest công khai, ẩn nội dung `HIDDEN`/`deleted`, dấu `[Bình luận đã bị xóa]`, dòng trích dẫn 1 dòng, `DEACTIVATED`/`DELETED` tác giả | `FR-M04-01.01–.17`, `BR-M04-03..08`, `BR-M04-13`, `BR-M04-16..18`, `FR-M01-13.03–.04` | `SC-M04-001` (M1–M2, E1–E18) | `A01` `listComments` | `GET /api/v1/posts/{id}/comments?sort=&cursor=` (`CommentController`) |
| Viết bình luận gốc, trình soạn tối giản 7 định dạng, đếm từ ≤ 1.000, hiển thị ngay `NORMAL`, không quét AI trước, đồng bộ `@mention` và thông báo | `FR-M04-02.01–.11`, `BR-M04-01..02`, `BR-M04-12`, `BR-M04-14..19`, `FR-M11-03.07, .13`, `FR-M11-16.04` | `SC-M04-002` (M1–M4, E1–E12) | `A02` `createRootComment` | `POST /api/v1/posts/{id}/comments` (`replyToCommentId = null`, `ContentWorkflowController`) |
| Trả lời bình luận gốc hoặc trả lời (giữ cấp 2, `parentComment` = gốc, `repliedTo` = đích cụ thể; dòng trích không tính vào 1.000 từ; từ chối trả lời đích đã xóa/ẩn, vẫn cho trả lời các trả lời còn sống khi gốc là dấu thay thế) | `FR-M04-03.01–.13`, `BR-M04-03..04`, `BR-M04-06`, `BR-M04-12..19` | `SC-M04-003` (M1–M4, E1–E18) | `A03` `createReply` | `POST /api/v1/posts/{id}/comments` (`replyToCommentId != null`, `ContentWorkflowController`) |
| Sửa nội dung bình luận của mình (không giới hạn thời gian/số lần, cho phép khi `HEAVY` và khi rời nhóm Public, chặn khi bài khóa/bị ẩn/đã xóa/rời nhóm Private; ghi `editedAt`, hiện `(đã chỉnh sửa)`, không lịch sử, không quét AI ngay) | `FR-M04-04.01–.13`, `BR-M04-07`, `BR-M04-19..20`, `FR-M08-08.03`, `FR-M11-10.08–.09` | `SC-M04-004` (M1–M4, E1–E16) | `A04` `editComment` | `PATCH /api/v1/comments/{id}` (`ContentWorkflowController`) |
| Xóa mềm bình luận của mình (không hộp thoại xác nhận, giữ `content`, cho phép khi bài khóa và/hoặc `HEAVY`, chặn khi đã xóa/bị ẩn/rời nhóm Private; giữ hoặc gỡ dấu `[Bình luận đã bị xóa]`, trừ điểm upvote 1 lần) | `FR-M04-05.01–.11`, `BR-M04-08`, `BR-M04-18`, `BR-M04-20..21`, `BR-M04-23`, `FR-M11-10.08–.09` | `SC-M04-005` (M1–M2, E1–E11) | `A05` `deleteComment` | `DELETE /api/v1/comments/{id}` (`ContentWorkflowController`) |
| Tác giả xem lại chỉ đọc bình luận bị ẩn/đã bị xử lý từ thông báo hoặc khiếu nại cảnh cáo/ban, che toàn bộ dữ liệu người báo cáo | `FR-M04-06.01–.05`, `BR-M04-21..23`, `FR-M09-08.15` | `SC-M04-006` (M1–M2, E1–E6) | `A06` `getCommentForAuthorReview` | `GET /api/v1/comments/{id}` (`ContentWorkflowController` — xem mục 4.2 về xung đột SC–ARCH) |
| Quét AI bất đồng bộ theo tốc độ luồng (không quét lúc đăng, chỉ quét nội dung chưa quét hiện tại, miễn `ADMIN`, băng điểm `<0,5` / `0,5–<0,9` / `≥0,9`) | `FR-M08-08.01–.12`, `BR-M08-20..22`, `BR-M08-26..27`, `BR-M08-51`, `BR-M08-55` | `RULE-M04-003`, `ARCH-001` §5.5, §5.11, §5.20 | `A07` `scanHotThreads` | `CommentScanJob.runOnce()` (`@Scheduled(fixedDelay = 30_000)`) |

### 1.2 Biểu đồ lớp phía Client

Mọi thuộc tính hiển thị (`[visible]`) và trạng thái ẩn (`[state]` / `[hidden]`) được đặt trực tiếp bên trong lớp sở hữu theo `analysis-design.md` §2.2 và khớp `source/frontend/src/shared/api.ts`, `auth.ts`, `features/post/routes.tsx`.

```mermaid
classDiagram
    class PostDetailPage {
        -postId : number
        -hashCommentId : number?
        +post : PostDetail?
        +isLoading : boolean
        +render() : ReactNode
        -scrollToHashComment() : void
    }

    class CommentSection {
        -sort : CommentSort
        -replyingTo : ReplyTarget?
        -editingCommentId : number?
        -deletingCommentId : number?
        -guestAuthPromptOpen : boolean
        +postId : number
        +postAuthorId : number
        +commentCount : number
        +lockLevel : LockLevel
        +lockedBy : LockedBy?
        +commentPermission : CommentPermission
        +onSortChange(sort : CommentSort) : void
        +onLoadMore() : void
        +onCreateRoot(content : string) : Promise~void~
        +onStartReply(target : CommentView) : void
        +onSubmitReply(content : string) : Promise~void~
        +onStartEdit(comment : CommentView) : void
        +onSaveEdit(commentId : number, content : string) : Promise~void~
        +onDeleteComment(commentId : number) : Promise~void~
    }

    class CommentItem {
        -menuOpen : boolean
        +comment : CommentView
        +level : CommentLevel
        +isPostAuthor : boolean
        +lockLevel : LockLevel
        +isEditing : boolean
        +isReplying : boolean
        +isDeleting : boolean
        +canReply : boolean
        +onReplyClick() : void
        +onEditClick() : void
        +onDeleteClick() : void
        +onEditSave(content : string) : Promise~void~
        +onEditCancel() : void
    }

    class CommentComposer {
        -contentJson : string
        -wordCount : number
        -clientError : string?
        +mode : ComposerMode
        +initialContent : string
        +replyTo : ReplyTarget?
        +maxWords : number
        +isPending : boolean
        +onEditorUpdate(json : string, text : string) : void
        +onSubmitClick() : void
        +onCancelClick() : void
        -countVisibleWords(plainText : string) : number
    }

    class EditorToolbar {
        +editor : TiptapEditor?
        +formats : CommentFormat[]
        +disabled : boolean
        +toggleFormat(format : CommentFormat) : void
    }

    class CommentReviewPage {
        -commentId : number
        +review : CommentAuthorReviewView?
        +isLoading : boolean
        +error : ApiError?
        +render() : ReactNode
    }

    class PostApi {
        <<module post-api>>
        +getComments(postId : number, sort : CommentSort, cursor : string?) : Promise~CommentCursorPage~
        +createComment(postId : number, input : CreateCommentRequest) : Promise~CommentCreatedResponse~
        +editComment(commentId : number, input : EditCommentRequest) : Promise~CommentView~
        +deleteComment(commentId : number) : Promise~CommentDeletedResponse~
        +getCommentForReview(commentId : number) : Promise~CommentAuthorReviewView~
    }

    class ApiClient {
        <<module shared-api>>
        +API_BASE : string
        +apiFetch~T~(path : string, options : RequestOptions) : Promise~T~
        +onGlobalError(listener : GlobalErrorListener) : void
    }

    class AuthStore {
        <<module shared-auth>>
        -accessToken : string?
        -state : SessionState
        +getToken() : string?
        +refreshOnce() : Promise~boolean~
        +useSession() : SessionSnapshot
    }

    class AppGate {
        +activeGlobalError : ApiError?
        +handleGlobalError(error : ApiError) : void
    }

    PostDetailPage *-- CommentSection : mounts in post detail page
    CommentSection *-- CommentItem : renders root and replies
    CommentSection *-- CommentComposer : root and inline reply
    CommentItem *-- CommentComposer : inline edit mode
    CommentComposer *-- EditorToolbar : 7 formats BR-M04-01
    CommentSection ..> PostApi : TanStack Query hooks
    CommentReviewPage ..> PostApi : useComment(commentId)
    PostApi ..> ApiClient : delegates HTTP
    ApiClient ..> AuthStore : bearer and refreshOnce
    ApiClient ..> AppGate : emitGlobal on unhandled code
    CommentSection ..> AuthStore : useSession
```

![Biểu đồ lớp phía Client — M04 Bình luận và trả lời bình luận](diagrams/client-classes.svg)

### 1.3 Biểu đồ lớp phía Server

Sơ đồ lớp phía Server hợp nhất toàn bộ các tầng tham gia M04 theo `ARCH-001` v0.5 §5.2 (`common` tầng 1, `user`/`ai` tầng 2, `post` tầng 4, `group` tầng 5 qua SPI `GroupPostPolicy`, `administration` tầng 6, `statistics`/`notification` tầng 7, và `workflow` điều phối ở trên cùng).

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        +doFilterInternal(req : HttpServletRequest, res : HttpServletResponse, chain : FilterChain) : void
    }

    class AccountGate {
        <<interface common.service>>
        +check(userId : long, sessionId : long, path : String) : GateResult
    }

    class FeatureSwitchService {
        <<interface common.service>>
        +isAiOn(moduleSwitch : ConfigSwitchName) : boolean
        +requireOn(name : ConfigSwitchName, user : CurrentUser) : void
    }

    class SseService {
        <<interface common.service>>
        +send(userId : long, msg : SseMessage) : void
    }

    class UserQueryService {
        <<interface user.service>>
        +findSummary(userId : long) : Optional~UserSummary~
        +findSummaries(userIds : Collection~Long~) : Map~Long, UserSummary~
        +publicAuthor(summary : UserSummary, viewer : Viewer) : PublicAuthor
        +getRestriction(userId : long) : UserRestriction
    }

    class AiService {
        <<interface ai.service>>
        +isAvailable(feature : AiFeature) : boolean
        +scan(input : ScanInput, subject : AiSubject) : ModerationResult
    }

    class CommentController {
        <<post.controller>>
        +list(postId : long, sort : CommentSort, cursor : String) : CursorPage~CommentView~
    }

    class ContentWorkflowController {
        <<workflow.controller>>
        +createComment(postId : long, req : CreateCommentRequest) : ResponseEntity~CommentCreatedResponse~
        +editComment(commentId : long, req : EditCommentRequest) : CommentView
        +deleteComment(commentId : long) : CommentDeletedResponse
        +getCommentForReview(commentId : long) : CommentAuthorReviewView
    }

    class ContentWorkflowServiceImpl {
        <<workflow.service.impl>>
        +createComment(authorId : long, postId : long, req : CreateCommentRequest) : CommentCreatedResponse
        +editComment(authorId : long, commentId : long, content : String) : CommentView
        +deleteComment(authorId : long, commentId : long) : CommentDeletedResponse
        +getCommentForAuthorReview(viewerId : long, commentId : long) : CommentAuthorReviewView
        +applyCommentScan(candidate : CommentScanCandidate, call : ScanCall) : CommentScanApplied
    }

    class CommentScanJob {
        <<workflow.service.impl>>
        +runOnce() : void
    }

    class CommentServiceImpl {
        <<post.service.impl>>
        +list(postId : long, sort : CommentSort, viewerId : Long, cursor : String) : CursorPage~CommentView~
        +create(authorId : long, postId : long, replyToCommentId : Long, content : String) : CommentCreated
        +edit(authorId : long, commentId : long, content : String) : CommentEdited
        +delete(authorId : long, commentId : long) : CommentDeleted
        +findComment(commentId : long) : Optional~CommentRef~
    }

    class CommentScanServiceImpl {
        <<post.service.impl>>
        +pickThreads(batchSize : int) : List~ThreadScanTask~
        +callAi(candidate : CommentScanCandidate) : ScanCall
        +apply(candidate : CommentScanCandidate, call : ScanCall) : CommentScanOutcome
    }

    class PostQueryService {
        <<interface post.service>>
        +canView(postId : long, viewerId : Long) : boolean
    }

    class PostModerationService {
        <<interface post.service>>
        +markPointsDeducted(kind : ContentKind, contentId : long, points : int) : boolean
    }

    class MentionService {
        <<interface post.service>>
        +sync(kind : ContentKind, contentId : long, actorId : long, contentJson : String) : Set~Long~
    }

    class GroupPostPolicy {
        <<interface post.service SPI>>
        +canView(viewerId : Long, groupId : long) : boolean
        +canComment(viewerId : Long, groupId : long) : boolean
        +canEditOwnContent(userId : long, groupId : long) : boolean
    }

    class GroupPostPolicyImpl {
        <<group.service.impl>>
        +canView(viewerId : Long, groupId : long) : boolean
        +canComment(viewerId : Long, groupId : long) : boolean
        +canEditOwnContent(userId : long, groupId : long) : boolean
    }

    class AiFindingsService {
        <<interface administration.service>>
        +apply(finding : ScanFinding) : FindingApplied
    }

    class CommentReviewContextService {
        <<interface administration.service proposed>>
        +findAuthorReviewContext(authorId : long, commentId : long) : Optional~ModerationReviewContext~
    }

    class PointsService {
        <<interface statistics.service>>
        +deductForContent(kind : ContentKind, contentId : long, authorId : long) : void
    }

    class NotificationService {
        <<interface notification.service>>
        +notify(recipientId : long, type : NotificationEventType, refs : NotificationRefs) : Optional~NotificationPush~
    }

    class MuteService {
        <<interface notification.service>>
        +isPostMuted(userId : long, postId : long) : boolean
    }

    class NotificationQueryService {
        <<interface notification.service>>
        +hasAuthorReviewNotification(userId : long, commentId : long) : boolean
    }

    class CommentRepository {
        <<interface post.repository>>
        +findByIdForUpdate(id : long) : Optional~Comment~
        +findRootPageByTop(postId : long, cursor : CursorPosition, limit : int) : List~CommentRootRow~
        +findRootPageByPublishedAt(postId : long, desc : boolean, cursor : CursorPosition, limit : int) : List~CommentRootRow~
        +findVisibleRepliesByParentIds(parentIds : Collection~Long~) : List~Comment~
        +countVisibleByPostId(postId : long) : int
        +countVisibleRepliesByParentId(parentId : long) : int
        +findHotThreadRootIds(since : Instant, threshold : int, limit : int) : List~Long~
        +findUnscannedInThreads(rootIds : Collection~Long~) : List~Comment~
    }

    class PostRepository {
        <<interface post.repository>>
        +findById(id : long) : Optional~Post~
    }

    class UpvoteRepository {
        <<interface post.repository>>
        +countByCommentIdIn(commentIds : Collection~Long~) : Map~Long, Integer~
        +findUpvotedCommentIds(voterId : long, commentIds : Collection~Long~) : Set~Long~
    }

    class Comment {
        <<post.entity>>
        -id : Long
        -post : Post
        -authorId : Long
        -parentComment : Comment
        -repliedTo : Comment
        -content : String
        -publishedAt : Instant
        -editedAt : Instant
        -modState : CommentModState
        -deletedAt : Instant
        -scannedAt : Instant
        -removedFromGroup : boolean
        -pointsDeducted : boolean
        +createRoot(post : Post, authorId : long, content : String, now : Instant) : Comment
        +createReply(post : Post, authorId : long, root : Comment, target : Comment, content : String, now : Instant) : Comment
        +edit(newContent : String, now : Instant) : void
        +markDeleted(now : Instant) : void
        +markScanned(now : Instant) : void
        +hideByAi(now : Instant) : void
        +isDeleted() : boolean
        +isEdited() : boolean
        +isVisible() : boolean
        +isScannedCurrent() : boolean
    }

    class Post {
        <<post.entity>>
        -id : Long
        -authorId : Long
        -groupId : Long
        -title : String
        -publishState : PublishState
        -modState : ModState
        -lockLevel : LockLevel
        -lockedBy : LockedBy
        -removedFromGroup : boolean
        +isPubliclyVisible() : boolean
    }

    RequestGateFilter --> AccountGate
    RequestGateFilter --> FeatureSwitchService
    CommentController --> CommentServiceImpl
    CommentController --> FeatureSwitchService
    ContentWorkflowController --> ContentWorkflowServiceImpl
    CommentScanJob --> CommentScanServiceImpl
    CommentScanJob --> ContentWorkflowServiceImpl
    CommentScanJob --> SseService
    ContentWorkflowServiceImpl --> CommentServiceImpl
    ContentWorkflowServiceImpl --> CommentScanServiceImpl
    ContentWorkflowServiceImpl --> MentionService
    ContentWorkflowServiceImpl --> AiFindingsService
    ContentWorkflowServiceImpl --> CommentReviewContextService
    ContentWorkflowServiceImpl --> PointsService
    ContentWorkflowServiceImpl --> NotificationService
    ContentWorkflowServiceImpl --> NotificationQueryService
    ContentWorkflowServiceImpl --> MuteService
    ContentWorkflowServiceImpl --> SseService
    ContentWorkflowServiceImpl --> FeatureSwitchService
    CommentServiceImpl --> PostQueryService
    CommentServiceImpl --> GroupPostPolicy
    CommentServiceImpl --> UserQueryService
    CommentServiceImpl --> CommentRepository
    CommentServiceImpl --> PostRepository
    CommentServiceImpl --> UpvoteRepository
    CommentScanServiceImpl --> CommentRepository
    CommentScanServiceImpl --> UserQueryService
    CommentScanServiceImpl --> AiService
    GroupPostPolicyImpl ..|> GroupPostPolicy
    PointsService --> PostModerationService
    CommentRepository --> Comment
    PostRepository --> Post
    Comment --> Post : R-M04-01
    Comment --> Comment : R-M04-03 parentComment / R-M04-04 repliedTo
```

![Biểu đồ lớp phía Server — M04 Bình luận và trả lời bình luận](diagrams/server-classes.svg)

### 1.4 Hợp đồng JSON và lỗi RFC 9457 (`application/problem+json`)

#### 1. Đọc luồng bình luận (`GET /api/v1/posts/{postId}/comments?sort=top|newest|oldest&cursor=`)

Phản hồi `200 OK` theo đúng khuôn `CursorPage<CommentView>` của `shared/api.ts`:

```json
{
  "items": [
    {
      "id": 401,
      "postId": 401,
      "parentCommentId": null,
      "placeholder": true,
      "author": null,
      "content": null,
      "publishedAt": null,
      "edited": false,
      "editedAt": null,
      "upvoteCount": 0,
      "upvotedByMe": false,
      "own": false,
      "canReply": false,
      "canEdit": false,
      "canDelete": false,
      "repliedTo": null,
      "replies": [
        {
          "id": 411,
          "postId": 401,
          "parentCommentId": 401,
          "placeholder": false,
          "author": {
            "id": 12,
            "username": "minh_11",
            "displayName": "Minh",
            "avatarUrl": null,
            "profileLinkable": true,
            "isPostAuthor": false
          },
          "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình đã tính được cạnh huyền bằng 5\"}]}]}",
          "publishedAt": "2026-11-09T03:00:00Z",
          "edited": false,
          "editedAt": null,
          "upvoteCount": 7,
          "upvotedByMe": false,
          "own": true,
          "canReply": true,
          "canEdit": true,
          "canDelete": true,
          "repliedTo": {
            "commentId": 401,
            "deleted": true,
            "authorName": null,
            "excerpt": null
          },
          "replies": []
        },
        {
          "id": 412,
          "postId": 401,
          "parentCommentId": 401,
          "placeholder": false,
          "author": {
            "id": 15,
            "username": "ha_11",
            "displayName": "Hà",
            "avatarUrl": null,
            "profileLinkable": true,
            "isPostAuthor": false
          },
          "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình cũng ra kết quả đó\"}]}]}",
          "publishedAt": "2026-11-09T03:05:00Z",
          "edited": false,
          "editedAt": null,
          "upvoteCount": 0,
          "upvotedByMe": false,
          "own": false,
          "canReply": true,
          "canEdit": false,
          "canDelete": false,
          "repliedTo": {
            "commentId": 411,
            "deleted": false,
            "authorName": "Minh",
            "excerpt": "Mình đã tính được cạnh huyền bằng 5"
          },
          "replies": []
        }
      ]
    }
  ],
  "nextCursor": "NSwyMDI2LTExLTA5VDAyOjIwOjAwWiwwMDA0MDM"
}
```

#### 2. Tạo bình luận gốc / trả lời 2 cấp (`POST /api/v1/posts/{postId}/comments`)

- Request tạo bình luận gốc (`replyToCommentId = null`) hoặc trả lời (`replyToCommentId = 411`):

```json
{
  "replyToCommentId": 411,
  "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình kiểm tra cũng ra 5\"}]}]}"
}
```

- Response `201 Created` (`CommentCreatedResponse` *(đề xuất thiết kế)*):

```json
{
  "comment": {
    "id": 413,
    "postId": 401,
    "parentCommentId": 401,
    "placeholder": false,
    "author": {
      "id": 15,
      "username": "ha_11",
      "displayName": "Hà",
      "avatarUrl": null,
      "profileLinkable": true,
      "isPostAuthor": false
    },
    "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình kiểm tra cũng ra 5\"}]}]}",
    "publishedAt": "2026-11-09T04:00:00Z",
    "edited": false,
    "editedAt": null,
    "upvoteCount": 0,
    "upvotedByMe": false,
    "own": true,
    "canReply": true,
    "canEdit": true,
    "canDelete": true,
    "repliedTo": {
      "commentId": 411,
      "deleted": false,
      "authorName": "Minh",
      "excerpt": "Mình đã tính được cạnh huyền bằng 5"
    },
    "replies": []
  },
  "commentCount": 6
}
```

#### 3. Sửa bình luận (`PATCH /api/v1/comments/{commentId}`)

- Request: `{ "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình đã kiểm tra lại kết quả\"}]}]}" }`
- Response `200 OK`: trả `CommentView` với `"edited": true`, `"editedAt": "2026-11-09T04:00:00Z"`, giữ nguyên `"publishedAt": "2026-11-09T03:00:00Z"`, `"parentCommentId": 401`, `"repliedTo"`.

#### 4. Xóa bình luận (`DELETE /api/v1/comments/{commentId}`)

- Response `200 OK` (`CommentDeletedResponse` *(đề xuất thiết kế; cho phép FE cập nhật chính xác dấu thay thế và số đếm ngay lập tức, vẫn đảm bảo xóa không khôi phục và nếu chọn `204 No Content` thuần theo §6.2 thì FE invalidate cả `["post","comments",postId]` và `["post","detail",postId]`)*):

```json
{
  "commentId": 401,
  "postId": 401,
  "parentCommentId": null,
  "retainedAsPlaceholder": true,
  "rootPlaceholderRemoved": false,
  "commentCount": 4
}
```

#### 5. Xem lại bình luận đã bị xử lý của mình (`GET /api/v1/comments/{commentId}`, `SCR-M04-02`)

- Response `200 OK` (`CommentAuthorReviewView` — không có bất kỳ trường nào về người báo cáo):

```json
{
  "commentId": 401,
  "postId": 301,
  "postTitle": "Đề luyện tập hình học không gian tuần này (có lời giải)",
  "author": {
    "id": 10,
    "username": "lan_12",
    "displayName": "Phạm Ngọc Lan",
    "avatarUrl": null,
    "profileLinkable": true
  },
  "content": "{\"type\":\"doc\",\"content\":[...]}",
  "publishedAt": "2026-11-08T14:05:00Z",
  "modState": "HIDDEN",
  "deletedAt": null,
  "reviewContextKind": "AI_HIDDEN",
  "actionSummary": "Bình luận của bạn đã bị ẩn",
  "moderationReason": null,
  "actionAt": "2026-11-08T14:06:00Z"
}
```

#### 6. Ví dụ lỗi RFC 9457 (`application/problem+json`)

- Vượt 1.000 từ hoặc nội dung rỗng (`400 Bad Request`):

```json
{
  "type": "about:blank",
  "title": "Dữ liệu gửi lên không hợp lệ",
  "status": 400,
  "detail": "Nội dung bình luận vượt quá 1.000 từ",
  "instance": "/api/v1/posts/401/comments",
  "code": "VALIDATION_FAILED",
  "errors": [
    { "field": "content", "message": "Bình luận dài hơn 1.000 từ (1.001/1.000)" }
  ]
}
```

- Bài bị khóa (`403 Forbidden`, `POST_LOCKED`) hoặc tác giả đang `HEAVY` (`403 Forbidden`, `COMMENTING_RESTRICTED`):

```json
{
  "type": "about:blank",
  "title": "Không thể bình luận",
  "status": 403,
  "detail": "Tài khoản đang ở mức cảnh cáo HEAVY nên chưa thể tạo bình luận mới",
  "instance": "/api/v1/posts/401/comments",
  "code": "COMMENTING_RESTRICTED"
}
```

- Đích trả lời vừa bị xóa/ẩn giữa lúc soạn hoặc bình luận đã xóa/bị ẩn khi gửi sửa/xóa (`409 Conflict`):

```json
{
  "type": "about:blank",
  "title": "Trạng thái dữ liệu đã thay đổi",
  "status": 409,
  "detail": "Bình luận được trả lời đã bị xóa hoặc đang bị ẩn",
  "instance": "/api/v1/posts/401/comments",
  "code": "CONFLICT"
}
```

### 1.5 Hợp đồng thực thi tác vụ nền `CommentScanJob` (`ARCH-001` §5.5, §5.11, §5.20)

| Hạng mục hợp đồng | Quy định chi tiết |
|---|---|
| **Thời điểm kích hoạt** | `@Scheduled(fixedDelay = 30_000)` (chạy lại 30 giây sau khi lượt trước kết thúc, một instance `DEC-135`). Phương thức `CommentScanJob.runOnce()` **không** đặt `@Transactional`. |
| **Điều kiện công tắc** | Đầu mỗi lượt gọi `AiService.isAvailable(AiFeature.MODERATION)` (`AI_ENABLED && AI_MODERATION`). Nếu tắt → thoát ngay lượt, không gọi OpenAI, không ghi `ai_decision_logs` (`FR-M08-08.10`, `FR-M13-08`). |
| **Trạng thái DB đã commit trước khi job nhặt** | Khi người dùng gửi/sửa bình luận qua `POST /posts/{id}/comments` hoặc `PATCH /comments/{id}`, DB đã commit `comments(mod_state='NORMAL', deleted_at=NULL, scanned_at=NULL hoặc scanned_at < edited_at)`. Request đăng **không** gọi AI và **không** tạo hàng đợi riêng. |
| **Truy vấn chọn việc có chỉ mục** | `CommentScanService.pickThreads(BATCH)` chạy 2 truy vấn đọc: (1) `findHotThreadRootIds(now - 5 phút, 10, BATCH)` tìm `parent_comment_id` có `COUNT(*) >= 10` trong cửa sổ trượt 5 phút (`BR-M08-20`, `TBD-M08-04`; chỉ đếm trả lời có `parent_comment_id IS NOT NULL`, không đếm gốc); (2) `findUnscannedInThreads(rootIds)` chọn gốc và mọi trả lời thuộc các luồng đó có `deleted_at IS NULL AND mod_state = 'NORMAL' AND is_removed_from_group = false AND (scanned_at IS NULL OR scanned_at < edited_at)`; lọc bỏ tác giả có vai trò hiện tại `ADMIN` (`UserQueryService.findSummaries`, `FR-M08-08.12`). Chụp snapshot `{ commentId, postId, authorId, plainText, editedAtSnapshot }` để gọi AI. |
| **Gọi AI ngoài giao dịch** | Với từng `CommentScanCandidate`, gọi `CommentScanService.callAi(candidate)` → `AiService.scan(ScanInput.ofText(plainText), new AiSubject(postId, commentId))` **hoài toàn ngoài `@Transactional`** (timeout 5s + thử lại 1 lần sau 2s; ghi 1 bản ghi `ai_decision_logs` cho mỗi bình luận trừ `AI_OFF`; không giữ connection DB trong lúc chờ OpenAI). |
| **Kiểm tra lại trạng thái khi áp (`recheck`)** | Mở giao dịch riêng qua `TransactionTemplate.execute(...)` gọi `ContentWorkflowService.applyCommentScan(candidate, call)`: (1) khóa hàng `CommentRepository.findByIdForUpdate(commentId)`; (2) kiểm lại `comment.isVisible()` (`deletedAt == null && modState == NORMAL && !isRemovedFromGroup`), `Objects.equals(comment.getEditedAt(), candidate.editedAtSnapshot())`, và vai trò DB hiện tại của tác giả `!= ADMIN`; nếu sai khác (tác giả vừa sửa tiếp, vừa xóa, Mod vừa ẩn hoặc vừa lên Admin trong lúc chờ AI) → **bỏ qua không ghi đè**, nhật ký `ai_decision_logs` vẫn giữ nguyên. |
| **Ma trận áp kết quả trong 1 giao dịch** | - `FAILED` / `AI_OFF`: giữ nguyên `mod_state = NORMAL`, **không** cập nhật `scanned_at` (giữ trạng thái chưa quét và đã ghi lỗi vào `ai_decision_logs` cho Admin — `FR-M08-08.09`).<br>- `SCORED` `< 0.5` (`CLEAN`): gọi `comment.markScanned(now)`, giữ `mod_state = NORMAL`.<br>- `SCORED` `0.5 – < 0.9` (`SUSPICIOUS`): gọi `comment.hideByAi(now)` (`mod_state = HIDDEN`, `scanned_at = now`); gọi `AiFindingsService.apply(finding)` (thêm mục `"Hệ thống (AI)"` vào vụ `OPEN` của bình luận hoặc mở vụ mới, không tự cảnh cáo, **không** trừ điểm cho tới khi Mod xác nhận vi phạm — `ARCH-001` §5.11 dòng 800); gọi `NotificationService.notify(authorId, COMMENT_HIDDEN, refs)`.<br>- `SCORED` `≥ 0.9` (`HIGH`): gọi `comment.hideByAi(now)` (không vào hàng chờ trừ trường hợp đặc biệt dưới); gọi `AiFindingsService.apply(finding)` (nếu tác giả là `USER` không `HEAVY` → `warnByAi`; nếu `USER` đang `HEAVY` → đặt `is_ban_requested = true` trong vụ; nếu tác giả là `MODERATOR` → tạo mục AI cho Admin xử lý, không tự cảnh cáo — `FR-M08-09`, `ARCH-001` §5.15.1); gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (cập nhật có điều kiện `is_points_deducted = true`, trạng thái cuối); gọi `NotificationService.notify(authorId, COMMENT_HIDDEN, refs)` (kèm `WARNING_ISSUED` nếu có tự cảnh cáo). |
| **Tính lũy đẳng & phục hồi khi lỗi/crash** | Mỗi bình luận chỉ bị ẩn 1 lần (`mod_state = NORMAL` recheck), chỉ trừ điểm 1 lần (`markPointsDeducted` điều kiện `is_points_deducted = false`), chỉ ghi `scanned_at` sau khi áp xong. Nếu tiến trình chết giữa chừng trước commit, giao dịch rollback và lượt 30s kế tiếp tự chọn lại ứng viên chưa có `scanned_at` hiện hành. |
| **Hiệu ứng sau commit** | Chỉ sau khi `TransactionTemplate.execute(...)` commit thành công mới gọi `SseService.send(authorId, ...)` đẩy `"notification.created"` và `"notification.unread-count"` (best-effort; client tải lại khi kết nối lại). |

---

## 2. Thực thi theo thứ tự lời gọi

### Lưu ý cơ chế Spring MVC / JPA và ranh giới giao dịch

- **Xử lý ngoại lệ Spring MVC:** Service ném `BusinessException` (hoặc Spring Security ném `AccessDeniedException`, MVC ném `MethodArgumentNotValidException`). Controller **không** gọi trực tiếp `ApiExceptionHandler`; ngoại lệ thoát khỏi controller và được `@RestControllerAdvice` (`ApiExceptionHandler`) chuyển thành phản hồi RFC 9457 `application/problem+json`.
- **Cơ chế JPA / Hibernate:** Entity `Comment` và `Post` trả về từ `CommentRepository` / `PostRepository` trong một giao dịch là entity **managed** — việc hydrate các cột từ DB sang field Java diễn ra ngầm bởi ORM. Khi gọi các phương thức miền (`comment.edit(...)`, `comment.markDeleted(...)`, `comment.hideByAi(...)`), Hibernate dùng dirty checking tự động phát câu `UPDATE` lúc flush/commit giao dịch (không cần gọi `save()` thừa trên entity đã managed; chỉ gọi `save()` tường minh khi tạo mới `Comment` ở trạng thái transient).
- **Mất kết nối sau commit:** Nếu backend đã commit giao dịch tạo/sửa/xóa bình luận nhưng kết nối HTTP bị đứt trước khi trình duyệt nhận phản hồi (`ApiError(0, 'NETWORK_ERROR')`), client **không tự suy ra là server đã rollback**; client giữ nguyên nội dung/trạng thái hiển thị lỗi mạng kèm nút tải lại luồng bình luận để người dùng xác minh trạng thái thật từ DB (`DEC-069`).

### Bảng thực thi theo thứ tự lời gọi

| Thứ tự và chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện nhánh, gán trường và chủ sở hữu ghi | Kết quả hoặc lỗi |
|---|---|---|---|
| **A. Đọc và sắp xếp luồng bình luận (`SC-M04-001`)** | | | |
| A1 · `PostDetailPage` → `CommentSection` | Mount `/p/:id` với `postId`, `commentCount`, `lockLevel`, `commentPermission`; khởi tạo `sort = 'TOP'`, gọi `useComments(postId, sort)`. | Nếu người xem đổi `SegmentedControl`, cập nhật `sort = 'NEWEST' \| 'OLDEST' \| 'TOP'` và kích hoạt query mới. | Gọi `PostApi.getComments(postId, sort, null)`. |
| A2 · `PostApi` → `ApiClient` | `apiFetch('/posts/' + postId + '/comments', { query: { sort, cursor } })`. Gắn `Authorization: Bearer <token>` nếu đã đăng nhập (bỏ qua nếu Guest). | Nếu nhận `401 TOKEN_EXPIRED` → gọi `AuthStore.refreshOnce()` (khóa `navigator.locks("ishare-refresh")`) một lần rồi gửi lại request; nếu refresh trượt → `emitGlobal(UNAUTHENTICATED)`. | Chuyển tiếp `GET /api/v1/posts/{postId}/comments`. |
| A3 · `RequestGateFilter` | Kiểm `MAINTENANCE_MODE` (chỉ `ADMIN` đi qua); nếu có JWT, gọi `AccountGate.check(userId, sid, path)` kiểm phiên `sid`, vai trò DB hiện tại và trạng thái tài khoản (`BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`). | Guest không có JWT vẫn được đi qua route đọc công khai; User bị bảo trì → `503 MAINTENANCE`; phiên đã thu hồi → `401 UNAUTHENTICATED`. | Chuyển vào `CommentController.list(...)`. |
| A4 · `CommentController` → `CommentServiceImpl` | `list(postId, sort, CurrentUser.viewerIdOrNull(), cursor)` (`@Transactional(readOnly = true)`). Tải `Post` từ `PostRepository.findById(postId)`. | Nếu bài thuộc nhóm (`post.groupId != null`), kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (bỏ qua `ADMIN`). Gọi `PostQueryService.canView(postId, viewerId)` (kể cả `GroupPostPolicy.canView`). Nếu không thấy/không có quyền → ném `BusinessException(NOT_FOUND)` (`404`, không lộ sự tồn tại bài Private). | `Post` hợp lệ để đọc luồng. |
| A5 · `CommentServiceImpl` → `CommentRepository`, `UpvoteRepository`, `UserQueryService` | Truy vấn 1 trang gốc (`size + 1`) chỉ gồm gốc `isVisible()` **hoặc** gốc đã xóa/ẩn còn `EXISTS` trả lời `isVisible()` (sắp theo `Top`: `upvoteCount DESC, publishedAt ASC, id ASC`; `Mới nhất`: `publishedAt DESC, id DESC`; `Cũ nhất`: `publishedAt ASC, id ASC`). Tải theo lô trả lời `findVisibleRepliesByParentIds(rootIds)` (`publishedAt ASC, id ASC`), tải đích `findAllById(repliedToIds)`, đếm upvote theo lô và tải `UserQueryService.findSummaries(authorIds)`. | Với từng gốc: nếu `!root.isVisible()` → dựng `CommentView(placeholder = true, author = null, content = null, canReply = false, ...)`. Với từng trả lời: kiểm `target = repliedToMap.get(r.repliedToId)` — nếu `!target.isVisible()` → `ReplyQuoteView(deleted = true)`, ngược lại `ReplyQuoteView(authorName = publicAuthor(targetAuthor).displayName, excerpt = firstLinePlainText(target.content))` (chỉ thân của đích, không lồng trích dẫn của đích). Với tác giả `DEACTIVATED`/`DELETED` → `UserQueryService.publicAuthor` trả tên thay thế và `profileLinkable = false`. | Trả `200 OK` `CursorPage<CommentView>`; `CommentSection` hiển thị luồng 2 cấp (hoặc `EmptyState` nếu rỗng). |
| **B. Viết bình luận gốc & Trả lời 2 cấp (`SC-M04-002`, `SC-M04-003`)** | | | |
| B1 · `CommentSection` / `CommentComposer` | Người dùng nhập nội dung vào ô gốc hoặc bấm `Trả lời` trên mục `target` (đặt `replyingTo = { commentId, rootId, authorName, excerpt }`). Mỗi `onUpdate` chạy `countVisibleWords(plainText)` (tính cả khối trích dẫn tự gõ, không tính `replyTo`). | Nếu `wordCount > 1000` → tô bộ đếm `danger` (`1.001/1.000 từ`) ngay lập tức. Khi bấm `Gửi`: nếu `trimmedText.isEmpty()` hoặc `wordCount > 1000` → đặt `clientError`, **giữ nguyên `contentJson`**, không gửi HTTP (`SC-M04-002/E9–E10`, `SC-M04-003/E13–E14, E17`). Guest bấm `Trả lời` → mở `guestAuthPromptOpen = true`, không gọi API (`E18`). | Gọi `PostApi.createComment(postId, { replyToCommentId, content })` (nút `Gửi` đặt `busy = true`). |
| B2 · `RequestGateFilter` → `ContentWorkflowController` | Kiểm bắt buộc đăng nhập (`401 UNAUTHENTICATED` nếu Guest gọi thẳng API), bảo trì, `sid`, vai trò DB, `AccountGate`. Validate DTO `@NotBlank content`. | Lỗi xác thực/cổng chặn trả ngay trước controller. | Gọi `ContentWorkflowServiceImpl.createComment(currentUser.id(), postId, req)` (method **không** `@Transactional`). |
| B3 · `ContentWorkflowServiceImpl` → `TransactionTemplate` → `CommentServiceImpl.create` | Mở giao dịch ghi. Tải `Post` (`findById(postId)`). Nếu `post.groupId != null` → `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)`. Kiểm `PostQueryService.canView(postId, authorId)` (`404`). Kiểm `post.getLockLevel() == LockLevel.NONE` (`403 POST_LOCKED`). Kiểm `UserQueryService.getRestriction(authorId).canComment()` (`403 COMMENTING_RESTRICTED` khi `HEAVY`). Nếu bài nhóm, kiểm `GroupPostPolicy.canComment(authorId, groupId)` (`403 FORBIDDEN`). | **Nhánh trả lời (`replyToCommentId != null`):** tải `target = CommentRepository.findById(replyToCommentId)`; kiểm `target.post.id == postId` (`404`) và `target.isVisible()` (`409 CONFLICT` — từ chối đích đã xóa/ẩn kể cả dấu gốc). Xác định `root = (target.parentComment == null) ? target : target.parentComment` (bảo đảm luôn cấp 2, không tạo cấp 3). **Kiểm nội dung server-side:** `plainText = ContentDocument.plainText(content)`; kiểm không trống và `wordCount <= 1000` (`400 VALIDATION_FAILED`). | Tạo thực thể qua `Comment.createRoot(post, authorId, content, now)` hoặc `Comment.createReply(post, authorId, root, target, content, now)` với `modState = NORMAL`, `scannedAt = null`. Gọi `CommentRepository.save(comment)`. **Không gọi `AiService`**. |
| B4 · `ContentWorkflowServiceImpl` → `MentionService`, `NotificationService` | Trong **cùng giao dịch**: (1) `newMentionIds = MentionService.sync(COMMENT, comment.id, authorId, content)` lưu bảng `mentions`; (2) `NotificationService.notify(...)`: gửi `NEW_COMMENT` tới `post.authorId` (nếu khác `authorId` và `!MuteService.isPostMuted(post.authorId, postId)`), gửi `REPLY` tới `target.authorId` (nếu là trả lời, khác `authorId`, khác trùng nhận, và `!isPostMuted`), gửi `MENTION` tới từng ID trong `newMentionIds` (trừ `authorId`, **luôn gửi** kể cả đã mute bài); (3) đếm `commentCount = CommentRepository.countVisibleByPostId(postId)`. | Giao dịch commit → Flush đồng thời `comments`, `mentions`, `notifications`. | Trả kết quả `CreateOutcome(response, pendingPushes)` ra ngoài `TransactionTemplate`. |
| B5 *(Ca lỗi ngay sau mutation)* · `NotificationService` lỗi DB | Giả sử `CommentRepository.save(comment)` và `MentionService.sync(...)` đã chạy xong, nhưng lệnh ghi `NotificationService.notify(...)` gặp lỗi ràng buộc/mất kết nối DB (`DataAccessException`). | Ngoại lệ chưa bắt thoát khỏi callback `TransactionTemplate` → Spring **rollback toàn bộ giao dịch**: dòng `Comment` mới và mọi dòng `Mention` đều bị hủy (0 bản ghi ghi vào DB), **không** gọi `SseService.send(...)`. `ApiExceptionHandler.handleUnexpected` ánh xạ thành `500 Internal Server Error` (`application/problem+json`). | FE nhận `ApiError(500)`, tắt `busy`, **giữ nguyên nội dung** trong `CommentComposer` và hiện `Toast` (`tone="danger"`), danh sách bình luận và `commentCount` không thay đổi. |
| B6 · `ContentWorkflowServiceImpl` → `SseService` → Client | Chỉ khi B4 commit thành công: lặp `pendingPushes` gọi `SseService.send(recipientId, notification.created / notification.unread-count)`. Trả HTTP `201 Created` `CommentCreatedResponse`. | Trên FE: `onSuccess` xóa rỗng `contentJson`, đặt `replyingTo = null`, invalidate `["post","comments",postId]` và `["post","detail",postId]` (cập nhật `commentCount` lên `5 → 6`). | Bình luận gốc hoặc trả lời cấp 2 hiển thị ngay lập tức ở trạng thái bình thường. |
| **C. Sửa bình luận của mình (`SC-M04-004`)** | | | |
| C1 · `CommentSection` → `CommentItem` → `CommentComposer` | Tác giả chọn `Sửa bình luận` trong `menu-own` → `editingCommentId = comment.id`, nạp `initialContent = comment.content`. Sửa văn bản, kiểm `wordCount ≤ 1000` (tương tự B1), bấm `Lưu`. | Nếu bấm `Hủy` → `editingCommentId = null`, không gọi API. | Gọi `PostApi.editComment(commentId, { content })` → `PATCH /api/v1/comments/{commentId}`. |
| C2 · `ContentWorkflowServiceImpl` → `CommentServiceImpl.edit` | Trong giao dịch: `comment = CommentRepository.findByIdForUpdate(commentId)` (entity managed, ORM hydrate ngầm). Kiểm tồn tại (`404`), `comment.authorId == authorId` (`403 FORBIDDEN` — kể cả Mod/Admin sửa của người khác), `!comment.isDeleted()` và `comment.modState == NORMAL` (`409 CONFLICT`). Tải `post = comment.getPost()`: nếu có `groupId` kiểm `GROUP_ENABLED` và `GroupPostPolicy.canEditOwnContent(authorId, groupId)` (`403 FORBIDDEN` khi rời nhóm Private; cho phép khi rời nhóm Public); kiểm `post.lockLevel == NONE` (`403 POST_LOCKED`). **Không kiểm `HEAVY`** (`FR-M04-04.11`). Kiểm rỗng và `≤ 1000` từ (`400 VALIDATION_FAILED`). | Gọi `comment.edit(content, now)`: chỉ gán `this.content = content`, `this.editedAt = now` (giữ nguyên `publishedAt`, `parentComment`, `repliedTo`, `modState`, không tạo bản ghi lịch sử, không quét AI ngay; `isScannedCurrent()` dẫn xuất tự động thành `false`). Gọi `MentionService.sync` → gửi `MENTION` cho người mới được nhắc. Hibernate dirty-checking flush `UPDATE comments SET content=?, edited_at=? WHERE id=?` lúc commit. | Sau commit đẩy SSE nếu có mention mới; trả `200 OK` `CommentView` (`edited = true`). FE đóng `editingCommentId`, cập nhật nội dung + nhãn `(đã chỉnh sửa)` và làm mới trích dẫn liên quan. |
| **D. Xóa bình luận của mình (`SC-M04-005`)** | | | |
| D1 · `CommentSection` → `CommentItem` | Tác giả mở `menu-own` và bấm `Xóa bình luận` (**không có hộp thoại xác nhận**). Đặt `deletingCommentId = commentId`. | Gọi `PostApi.deleteComment(commentId)` → `DELETE /api/v1/comments/{commentId}`. | Đợi phản hồi xóa mềm. |
| D2 · `ContentWorkflowServiceImpl` → `CommentServiceImpl.delete` → `PointsService` | Trong giao dịch: `comment = CommentRepository.findByIdForUpdate(commentId)` (managed). Kiểm tồn tại (`404`), `comment.authorId == authorId` (`403 FORBIDDEN`), `!comment.isDeleted()` (`409 CONFLICT`), `comment.modState == NORMAL` (`409 CONFLICT`). Tải `post = comment.getPost()`: nếu có `groupId` kiểm `GROUP_ENABLED` và `GroupPostPolicy.canEditOwnContent(authorId, groupId)` (`403 FORBIDDEN` nếu rời nhóm Private). **Cho phép dù `post.lockLevel != NONE` và dù tác giả `HEAVY`** (`FR-M04-05.08–.09`). | Gọi `comment.markDeleted(now)`: gán `this.deletedAt = now`, **giữ nguyên `this.content`** (`FR-M04-05.07`). Gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (cập nhật có điều kiện `is_points_deducted = true` qua `PostModerationService.markPointsDeducted`, trừ `upvoteCount * 1` điểm). Tính `retainedAsPlaceholder` (khi là gốc và `countVisibleRepliesByParentId(commentId) > 0`), `rootPlaceholderRemoved` (khi là trả lời cuối cùng bình thường của một gốc đã xóa/ẩn), và `commentCount`. Flush & commit. | Trả `200 OK` `CommentDeletedResponse`. FE invalidate `["post","comments",postId]` và `["post","detail",postId]`: hiện `[Bình luận đã bị xóa]` hoặc gỡ khỏi luồng, cập nhật trích dẫn `"trả lời [bình luận đã bị xóa]"` và giảm `commentCount`. |
| **E. Xem lại bình luận đã bị xử lý của mình (`SC-M04-006`)** | | | |
| E1 · `CommentReviewPage` → `PostApi` | Mở `/c/:id` (từ thông báo `COMMENT_HIDDEN`/`REPORT_RESULT` hoặc trang khiếu nại cảnh cáo/ban). Route guard `auth` chặn Guest về `/login?next=/c/:id`. | Gọi `GET /api/v1/comments/{commentId}`. | Chuyển tới `ContentWorkflowController.getCommentForReview`. |
| E2 · `ContentWorkflowServiceImpl.getCommentForAuthorReview` | Giao dịch chỉ đọc. Tải `comment` + `post`; kiểm `comment.authorId == viewerId` (`403 FORBIDDEN` cho người khác kể cả Mod/Admin — `E3`, `E6`). Kiểm `comment.modState == HIDDEN \|\| comment.isDeleted()` và kiểm tồn tại ngữ cảnh hợp lệ qua `NotificationQueryService.hasAuthorReviewNotification(viewerId, commentId)` hoặc `CommentReviewContextService.findAuthorReviewContext(viewerId, commentId)` (`403 FORBIDDEN` nếu không có ngữ cảnh — `E4`). | Dựng `CommentAuthorReviewView` chỉ đọc gồm nội dung gốc đã lưu, trạng thái `Bị ẩn`/`Đã xóa`, mô tả xử lý và lý do xử lý được phép; **tuyệt đối không truy vấn/trả** thông tin từ bảng `reports` (người báo cáo, lý do chọn, mô tả, bằng chứng). | Trả `200 OK` `CommentAuthorReviewView` (hoặc `403 FORBIDDEN` → `SCR-M04-02--forbidden`). |
| **F. Quét AI bất đồng bộ theo tốc độ luồng (`CommentScanJob`)** | | | |
| F1 · `CommentScanJob.runOnce()` | `@Scheduled(fixedDelay = 30_000)` (không `@Transactional`). Kiểm `AiService.isAvailable(MODERATION)`. Nếu `false` → kết thúc lượt ngay. | Gọi `CommentScanServiceImpl.pickThreads(BATCH)` chọn các luồng đạt ngưỡng tốc độ trượt (10 trả lời / 5 phút) còn bình luận bình thường chưa quét với nội dung hiện tại, loại tác giả `ADMIN`. | Danh sách `CommentScanCandidate` (chứa `editedAtSnapshot`, `plainText`). |
| F2 · `CommentScanJob` → `CommentScanServiceImpl.callAi` | Với mỗi `candidate`: gọi `AiService.scan(ScanInput.ofText(plainText), new AiSubject(postId, commentId))` **ngoài giao dịch**. | OpenAI timeout 5s + thử lại 1 lần sau 2s; ghi 1 dòng `ai_decision_logs` cho mỗi bình luận (trừ `AI_OFF`). | Trả `ScanCall(outcome, scoreBand, score, category)`. |
| F3 · `CommentScanJob` → `TransactionTemplate` → `ContentWorkflowServiceImpl.applyCommentScan` | Mở giao dịch cho từng `candidate`: khóa `CommentRepository.findByIdForUpdate(commentId)`, kiểm lại `isVisible()`, `Objects.equals(editedAt, editedAtSnapshot)`, và vai trò DB hiện tại của tác giả `!= ADMIN`. | Nếu sai khác (stale) → bỏ qua, commit không đổi DB. Nếu `FAILED`/`AI_OFF` → giữ `NORMAL`, không đặt `scannedAt`. Nếu `< 0.5` → `comment.markScanned(now)`. Nếu `0.5–< 0.9` → `comment.hideByAi(now)` + `AiFindingsService.apply` (mở/thêm mục AI vào vụ, chưa trừ điểm) + `NotificationService.notify(COMMENT_HIDDEN)`. Nếu `≥ 0.9` → `comment.hideByAi(now)` + `AiFindingsService.apply` (`warnByAi` hoặc `is_ban_requested` nếu `HEAVY` hoặc mục AI cho Admin nếu tác giả là `MODERATOR`) + `PointsService.deductForContent` + `NotificationService.notify(COMMENT_HIDDEN)`. | Sau commit, nếu có thông báo mới, `CommentScanJob` gọi `SseService.send(authorId, ...)` đẩy realtime. |

---

## 3. Sơ đồ tuần tự chi tiết

### 3.1 Sơ đồ tuần tự phía Client

Sơ đồ mô tả đầy đủ hành trình phía Client từ tác nhân (`ACT-001/002/003`) qua các thành phần UI, `PostApi`, `apiFetch` (`shared/api.ts`), `AppGate` đến một participant `Server` duy nhất tại biên HTTP, phân nhánh rõ theo mã HTTP và `code` lỗi.

```mermaid
sequenceDiagram
    autonumber
    actor U as Actor (Guest / User / Mod-Admin)
    participant Page as PostDetailPage / CommentReviewPage
    participant Section as CommentSection
    participant Composer as CommentComposer
    participant Api as PostApi (features/post/api.ts)
    participant Fetch as apiFetch (shared/api.ts)
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    Note over U,Server: 1. Mở khu bình luận và sắp xếp (SC-M04-001)
    U->>Page: Mở /p/:id (hoặc đổi sắp xếp Top / Mới nhất / Cũ nhất)
    Page->>Section: Truyền postId, commentCount, lockLevel, commentPermission
    Section->>Api: getComments(postId, sort, cursor)
    Api->>Fetch: apiFetch("/posts/{id}/comments", GET, query)
    Fetch->>Server: GET /api/v1/posts/{id}/comments?sort=TOP&cursor=
    alt 401 TOKEN_EXPIRED
        Server-->>Fetch: 401 ProblemDetail(code="TOKEN_EXPIRED")
        Fetch->>Server: POST /api/v1/auth/refresh (cookie ISHARE_RT, navigator.locks)
        alt Refresh thành công
            Server-->>Fetch: 200 AuthResponse(accessToken mới)
            Fetch->>Server: Gửi lại GET /api/v1/posts/{id}/comments
        else Refresh thất bại
            Fetch->>Gate: emitGlobal(ApiError(401, "UNAUTHENTICATED"))
            Gate-->>U: Xóa phiên, chuyển /login?next=/p/:id
        end
    end
    alt 200 OK
        Server-->>Fetch: 200 CursorPage~CommentView~
        Fetch-->>Api: CursorPage~CommentView~
        Api-->>Section: Cập nhật cache ["post","comments",postId,sort]
        Section-->>U: Hiển thị luồng 2 cấp, trích dẫn 1 dòng, [Bình luận đã bị xóa], hoặc EmptyState
    else 404 NOT_FOUND / 403 FEATURE_DISABLED / 503 MAINTENANCE
        Server-->>Fetch: 4xx/503 ProblemDetail(code)
        Fetch-->>Gate: emitGlobal nếu mã toàn cục (MAINTENANCE / ACCOUNT_BANNED)
        Section-->>U: SCR-SHARED-04 hoặc ErrorState / MaintenancePage
    end

    Note over U,Server: 2. Viết bình luận gốc hoặc Trả lời 2 cấp (SC-M04-002, SC-M04-003)
    U->>Section: Nhập vào ô gốc hoặc bấm "Trả lời" trên bình luận đích
    alt Guest bấm "Trả lời"
        Section-->>U: Mở hộp lời mời đăng nhập (không tự chuyển trang)
    else User đã đăng nhập đủ quyền
        Section->>Composer: Mở/kích hoạt composer (mode="comment" hoặc mode="reply", replyTo)
        U->>Composer: Gõ nội dung (7 định dạng BR-M04-01) và bấm "Gửi"
        Composer->>Composer: countVisibleWords(plainText) (không tính dòng trích tự động)
        alt Rỗng hoặc > 1.000 từ
            Composer-->>U: Hiện bộ đếm đỏ (1.001/1.000 từ) + lỗi tại chỗ, giữ nguyên chữ
        else Hợp lệ <= 1.000 từ
            Composer->>Section: onSubmit(contentJson)
            Section->>Api: createComment(postId, { replyToCommentId, content })
            Api->>Fetch: apiFetch("/posts/{id}/comments", POST, body)
            Fetch->>Server: POST /api/v1/posts/{id}/comments
            alt 201 Created
                Server-->>Fetch: 201 CommentCreatedResponse(comment, commentCount)
                Fetch-->>Api: CommentCreatedResponse
                Api-->>Section: Invalidate ["post","comments",postId] và ["post","detail",postId]
                Section->>Composer: Xóa rỗng contentJson, đóng replyingTo
                Section-->>U: Hiện bình luận mới ngay ở trạng thái Bình thường + cập nhật số đếm
            else 400 VALIDATION_FAILED / 403 POST_LOCKED / 403 COMMENTING_RESTRICTED / 409 CONFLICT
                Server-->>Fetch: 4xx ProblemDetail(code, errors[])
                Fetch-->>Section: Ném ApiError
                Section->>Composer: Giữ nguyên contentJson, hiển thị lỗi tại chỗ (và làm mới bài nếu khóa/xung đột)
            else 401 UNAUTHENTICATED (phiên bị thu hồi giữa lúc soạn)
                Server-->>Fetch: 401 ProblemDetail(code="UNAUTHENTICATED")
                Fetch->>Gate: emitGlobal(UNAUTHENTICATED cho mutation)
                Gate-->>U: Mở hộp đăng nhập, giữ nguyên bản nháp đang soạn
            else Lỗi mạng NETWORK_ERROR hoặc 500
                Server-->>Fetch: Lỗi mạng / 500 ProblemDetail
                Fetch-->>Section: Ném ApiError
                Section->>Composer: Giữ nguyên bản nháp, hiện Toast danger (không tự suy ra rollback)
            end
        end
    end

    Note over U,Server: 3. Sửa inline và Xóa trực tiếp bình luận của mình (SC-M04-004, SC-M04-005)
    U->>Section: Mở menu "..." trên bình luận của mình → chọn "Sửa bình luận"
    Section->>Composer: Chuyển mục sang mode="edit", nạp initialContent
    U->>Composer: Sửa chữ <= 1.000 từ và bấm "Lưu"
    Composer->>Api: editComment(commentId, { content })
    Api->>Fetch: apiFetch("/comments/{id}", PATCH, body)
    Fetch->>Server: PATCH /api/v1/comments/{id}
    alt 200 OK
        Server-->>Fetch: 200 CommentView(edited=true, editedAt)
        Fetch-->>Section: Đóng mode="edit", cập nhật nội dung + nhãn "(đã chỉnh sửa)"
    else 400 / 403 / 409
        Server-->>Fetch: 4xx ProblemDetail(code)
        Fetch-->>Composer: Giữ nguyên bản đang sửa, hiển thị lỗi tại chỗ
    end

    U->>Section: Mở menu "..." trên bình luận của mình → chọn "Xóa bình luận" (không hỏi lại)
    Section->>Api: deleteComment(commentId)
    Api->>Fetch: apiFetch("/comments/{id}", DELETE)
    Fetch->>Server: DELETE /api/v1/comments/{id}
    alt 200 OK
        Server-->>Fetch: 200 CommentDeletedResponse(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)
        Fetch-->>Section: Invalidate comments + post detail, hiện [Bình luận đã bị xóa] hoặc bỏ khỏi luồng
    else 403 / 409
        Server-->>Fetch: 4xx ProblemDetail(code)
        Fetch-->>Section: Hiện Toast lỗi và đồng bộ lại danh sách
    end

    Note over U,Server: 4. Tác giả xem lại chỉ đọc bình luận đã bị xử lý (SC-M04-006)
    U->>Page: Mở /c/:id từ thông báo xử lý hoặc khiếu nại
    Page->>Api: getCommentForReview(commentId)
    Api->>Fetch: apiFetch("/comments/{id}", GET)
    Fetch->>Server: GET /api/v1/comments/{id}
    alt 200 OK
        Server-->>Fetch: 200 CommentAuthorReviewView(chỉ đọc, không có dữ liệu người báo cáo)
        Fetch-->>Page: Hiển thị SCR-M04-02 (Bị ẩn / Đã xóa + lý do được phép + nội dung chỉ đọc)
    else 403 FORBIDDEN / 404 NOT_FOUND
        Server-->>Fetch: 403/404 ProblemDetail
        Fetch-->>Page: Hiển thị SCR-M04-02--forbidden ("Bạn không xem được nội dung này")
    end
```

![Sơ đồ tuần tự phía Client — M04 Bình luận và trả lời bình luận](diagrams/comment-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở chi tiết bài viết hoặc đổi tiêu chí sắp xếp (`SC-M04-001`):** Người xem (Guest, User hoặc Mod/Admin) mở trang `/p/:id` trên `PostDetailPage` (mặc định `sort = TOP`) hoặc đổi tiêu chí trên `SegmentedControl` sang `Mới nhất` (`NEWEST`) hay `Cũ nhất` (`OLDEST`).
2. **Truyền ngữ cảnh bài viết xuống khu bình luận:** `PostDetailPage` truyền `postId`, `commentCount`, `lockLevel` và `commentPermission` xuống `CommentSection` để khu bình luận biết hiển thị ô soạn bình thường, thông báo khóa bài, lời mời đăng nhập cho Guest hay cảnh báo hạn chế `HEAVY`.
3. **Kích hoạt phép đọc luồng bình luận:** `CommentSection` gọi `PostApi.getComments(postId, sort, cursor)` thông qua hook React Query theo khóa `["post", "comments", postId, sort]` để tải trang bình luận gốc và các trả lời cấp 2 tương ứng.
4. **Ủy thác lớp gọi HTTP dùng chung:** `PostApi` chuyển yêu cầu `GET /posts/{id}/comments` kèm tham số `sort` và `cursor` xuống `apiFetch` (`shared/api.ts`) để gắn header `Authorization: Bearer` (nếu đã đăng nhập) và áp dụng cơ chế xử lý lỗi thống nhất.
5. **Gửi request đọc danh sách bình luận lên máy chủ:** `apiFetch` phát yêu cầu `GET /api/v1/posts/{id}/comments?sort=TOP&cursor=` tới `Server`.
6. *(Nhánh `401 TOKEN_EXPIRED`)* Nếu access token hiện tại đã hết hạn 1 giờ, `Server` trả `401` kèm `ProblemDetail(code="TOKEN_EXPIRED")`.
7. *(Nhánh `401 TOKEN_EXPIRED`)* `apiFetch` tự động gọi `POST /api/v1/auth/refresh` (kèm cookie `ISHARE_RT`, đồng bộ đa tab bằng khóa `navigator.locks("ishare-refresh")`) để xin access token mới mà không làm gián đoạn trải nghiệm người xem.
8. *(Nhánh `Refresh thành công`)* `Server` trả `200 AuthResponse` chứa `accessToken` mới để `AuthStore` lưu vào bộ nhớ RAM của tab.
9. *(Nhánh `Refresh thành công`)* `apiFetch` tự động gửi lại đúng request `GET /api/v1/posts/{id}/comments` với token mới vừa làm mới.
10. *(Nhánh `Refresh thất bại`)* Nếu refresh token đã hết hạn hoặc bị thu hồi, `apiFetch` phát sự kiện lỗi toàn cục `emitGlobal(ApiError(401, "UNAUTHENTICATED"))` sang `AppGate`.
11. *(Nhánh `Refresh thất bại`)* `AppGate` xóa trạng thái phiên hiện tại và chuyển hướng người dùng sang `/login?next=/p/:id` để đăng nhập lại.
12. *(Nhánh `200 OK`)* Khi yêu cầu đọc thành công, `Server` trả `200 OK` kèm JSON `CursorPage<CommentView>` gồm các mục bình luận gốc (kèm mảng `replies` cấp 2, cờ `placeholder`, thông tin `repliedTo`) và `nextCursor` cho nút tải thêm.
13. *(Nhánh `200 OK`)* `apiFetch` giải mã JSON phản hồi thành đối tượng `CursorPage<CommentView>` trả về cho `PostApi`.
14. *(Nhánh `200 OK`)* `PostApi` cập nhật cache React Query `["post", "comments", postId, sort]` và đẩy dữ liệu xuống `CommentSection`.
15. *(Nhánh `200 OK`)* `CommentSection` render luồng thảo luận 2 cấp gồm thân bình luận, dòng trích dẫn 1 dòng (hoặc `"trả lời [bình luận đã bị xóa]"`), dấu `[Bình luận đã bị xóa]` đối với gốc đã xóa/ẩn còn trả lời sống, nhãn `(đã chỉnh sửa)` hoặc trạng thái rỗng `EmptyState` nếu bài chưa có bình luận nào.
16. *(Nhánh lỗi `404` / `403` / `503`)* Nếu bài viết không tồn tại/không được xem (`404 NOT_FOUND`), chức năng nhóm đang tắt (`403 FEATURE_DISABLED`) hoặc hệ thống đang bảo trì (`503 MAINTENANCE`), `Server` trả phản hồi `ProblemDetail` kèm `code` tương ứng.
17. *(Nhánh lỗi `404` / `403` / `503`)* Với các mã toàn cục như `MAINTENANCE` hoặc `ACCOUNT_BANNED`, `apiFetch` gọi `AppGate.emitGlobal(...)` để lớp bao toàn ứng dụng tiếp quản màn hình.
18. *(Nhánh lỗi `404` / `403` / `503`)* Giao diện hiển thị trang lỗi tương ứng (`SCR-SHARED-04`, `ErrorState` hoặc `MaintenancePage`), không để lộ nội dung bài viết hay danh sách bình luận.
19. **Khởi tạo thao tác viết bình luận gốc hoặc trả lời (`SC-M04-002`, `SC-M04-003`):** Người dùng bấm vào ô soạn bình luận gốc đầu khu vực thảo luận, hoặc bấm nút **Trả lời** trên một bình luận gốc hay trả lời đang hiển thị bình thường.
20. *(Nhánh `Guest bấm "Trả lời"`)* Nếu người dùng là Guest chưa đăng nhập, `CommentSection` bật `guestAuthPromptOpen = true` để mở hộp lời mời đăng nhập ngay tại chỗ (không tự chuyển trang hay gọi API).
21. *(Nhánh `User đã đăng nhập đủ quyền`)* `CommentSection` kích hoạt `CommentComposer` ở `mode="comment"` (bình luận gốc) hoặc mở composer inline ở `mode="reply"` kèm đối tượng `replyTo` chụp thông tin đích (`commentId`, `rootId`, tên tác giả và đoạn trích 1 dòng).
22. **Soạn nội dung và bấm Gửi:** Người dùng nhập văn bản trên trình soạn tối giản hỗ trợ đúng 7 định dạng `BR-M04-01` (không đính kèm tệp) rồi bấm nút **Gửi**.
23. **Đếm số từ phía trình duyệt trước khi gửi:** `CommentComposer` tự gọi `countVisibleWords(plainText)` trên văn bản tác giả tự gõ (tính cả khối blockquote tự gõ, **không** cộng dòng trích dẫn tự động của `replyTo`).
24. *(Nhánh `Rỗng hoặc > 1.000 từ`)* Nếu văn bản rỗng/chỉ khoảng trắng hoặc vượt 1.000 từ, `CommentComposer` đổi bộ đếm sang trạng thái `danger` (ví dụ `1.001/1.000 từ`), hiển thị lỗi tại chỗ, từ chối gọi API và **giữ nguyên toàn bộ chữ đã gõ** để người dùng rút gọn.
25. *(Nhánh `Hợp lệ <= 1.000 từ`)* Khi nội dung hợp lệ, `CommentComposer` gọi `onSubmit(contentJson)` truyền tài liệu Tiptap JSON lên `CommentSection` (đồng thời đặt trạng thái `busy` trên nút Gửi để chống bấm lặp).
26. **Gọi API tạo bình luận:** `CommentSection` gọi `PostApi.createComment(postId, { replyToCommentId, content })` (trong đó `replyToCommentId = null` với bình luận gốc và bằng ID đích cụ thể với trả lời cấp 2).
27. **Đóng gói request `POST`:** `PostApi` ủy thác cho `apiFetch("/posts/{id}/comments", POST, body)` để gửi JSON payload kèm Bearer token.
28. **Gửi lệnh tạo bình luận sang máy chủ:** `apiFetch` phát `POST /api/v1/posts/{id}/comments` tới `Server`.
29. *(Nhánh `201 Created`)* `Server` lưu bình luận mới ở trạng thái `NORMAL` (không quét AI đồng bộ), đồng bộ mention/thông báo và trả `201 Created` kèm `CommentCreatedResponse(comment, commentCount)`.
30. *(Nhánh `201 Created`)* `apiFetch` giải mã JSON thành `CommentCreatedResponse` trả về cho `PostApi`.
31. *(Nhánh `201 Created`)* `PostApi` trả kết quả về `CommentSection` để invalidate đồng thời cache `["post", "comments", postId]` và `["post", "detail", postId]` nhằm cập nhật danh sách bình luận cùng số đếm `commentCount`.
32. *(Nhánh `201 Created`)* `CommentSection` yêu cầu `CommentComposer` xóa rỗng `contentJson` và đóng ngữ cảnh `replyingTo` sau khi gửi thành công.
33. *(Nhánh `201 Created`)* `CommentSection` hiển thị ngay bình luận gốc hoặc trả lời cấp 2 mới ở trạng thái bình thường và cập nhật số lượng bình luận trên tiêu đề khu vực.
34. *(Nhánh lỗi nghiệp vụ `400` / `403` / `409`)* Nếu nội dung không qua kiểm tra server-side (`400 VALIDATION_FAILED`), bài vừa bị khóa (`403 POST_LOCKED`), tài khoản ở mức `HEAVY` (`403 COMMENTING_RESTRICTED`) hoặc đích trả lời vừa bị xóa/ẩn giữa lúc soạn (`409 CONFLICT`), `Server` trả `4xx ProblemDetail(code, errors[])`.
35. *(Nhánh lỗi nghiệp vụ `400` / `403` / `409`)* `apiFetch` ném `ApiError` mang mã lỗi và chi tiết lỗi trường về `CommentSection`.
36. *(Nhánh lỗi nghiệp vụ `400` / `403` / `409`)* `CommentSection` chuyển lỗi xuống `CommentComposer` để hiển thị cảnh báo tại chỗ mà **vẫn giữ nguyên `contentJson`**, đồng thời làm mới trạng thái bài/luồng nếu bài vừa bị khóa hoặc đích vừa biến mất.
37. *(Nhánh `401 UNAUTHENTICATED`)* Nếu phiên đăng nhập bị thu hồi ngay giữa lúc người dùng đang soạn bình luận, `Server` trả `401 ProblemDetail(code="UNAUTHENTICATED")`.
38. *(Nhánh `401 UNAUTHENTICATED`)* `apiFetch` phát `emitGlobal(UNAUTHENTICATED)` chế độ bảo vệ mutation sang `AppGate` thay vì chuyển hướng cứng làm mất nội dung.
39. *(Nhánh `401 UNAUTHENTICATED`)* `AppGate` mở hộp thoại đăng nhập ngay trên trang hiện tại và giữ nguyên bản nháp người dùng đang soạn.
40. *(Nhánh `Lỗi mạng` / `500`)* Nếu mất kết nối mạng (`NETWORK_ERROR`) hoặc máy chủ gặp lỗi không mong muốn (`500 ProblemDetail`), `Server` không trả kết quả thành công về `apiFetch`.
41. *(Nhánh `Lỗi mạng` / `500`)* `apiFetch` ném `ApiError` về `CommentSection` và không tự retry ngầm lệnh `POST` để tránh tạo trùng bình luận.
42. *(Nhánh `Lỗi mạng` / `500`)* `CommentSection` giữ nguyên bản nháp trong `CommentComposer` và hiển thị `Toast` cảnh báo đỏ (không tự suy ra là server đã rollback, gợi ý người dùng tải lại luồng để đối chiếu).
43. **Kích hoạt sửa bình luận inline (`SC-M04-004`):** Tác giả mở menu `...` trên chính bình luận bình thường của mình và chọn **Sửa bình luận**.
44. **Chuyển mục bình luận sang chế độ sửa:** `CommentSection` đặt `editingCommentId` và chuyển `CommentComposer` sang `mode="edit"` nạp sẵn `initialContent` là nội dung hiện hành của bình luận.
45. **Chỉnh sửa và bấm Lưu:** Tác giả sửa văn bản (vẫn áp dụng kiểm đếm `≤ 1.000` từ như bước 23) rồi bấm nút **Lưu**.
46. **Gọi API cập nhật bình luận:** `CommentComposer` gọi `PostApi.editComment(commentId, { content })` gửi nội dung Tiptap JSON mới.
47. **Đóng gói request `PATCH`:** `PostApi` chuyển xuống `apiFetch("/comments/{id}", PATCH, body)` gắn token xác thực.
48. **Gửi lệnh sửa lên máy chủ:** `apiFetch` gửi `PATCH /api/v1/comments/{id}` tới `Server`.
49. *(Nhánh `200 OK`)* `Server` lưu nội dung mới, ghi `editedAt` (giữ nguyên `publishedAt` và `modState`, không quét AI ngay) và trả `200 CommentView(edited=true, editedAt)`.
50. *(Nhánh `200 OK`)* `apiFetch` trả `CommentView` mới về `CommentSection` để đóng `mode="edit"`, cập nhật ngay nội dung mới kèm nhãn `(đã chỉnh sửa)` và làm mới các trích dẫn liên quan.
51. *(Nhánh lỗi `400` / `403` / `409`)* Nếu nội dung không hợp lệ, bài vừa bị khóa, bình luận vừa bị ẩn/xóa hoặc tác giả đã rời nhóm Private, `Server` trả `4xx ProblemDetail(code)`.
52. *(Nhánh lỗi `400` / `403` / `409`)* `apiFetch` báo lỗi về `CommentComposer` để giữ nguyên văn bản đang sửa và hiển thị thông báo lỗi tại chỗ.
53. **Kích hoạt xóa trực tiếp bình luận (`SC-M04-005`):** Tác giả mở menu `...` trên chính bình luận của mình và chọn **Xóa bình luận** — thao tác chạy ngay mà **không mở hộp thoại xác nhận**.
54. **Gọi API xóa mềm:** `CommentSection` đặt `deletingCommentId` và gọi `PostApi.deleteComment(commentId)`.
55. **Đóng gói request `DELETE`:** `PostApi` ủy thác `apiFetch("/comments/{id}", DELETE)` gửi lệnh kèm token xác thực.
56. **Gửi lệnh xóa mềm lên máy chủ:** `apiFetch` gửi `DELETE /api/v1/comments/{id}` tới `Server`.
57. *(Nhánh `200 OK`)* `Server` đánh dấu xóa mềm (`deletedAt = now`, giữ nguyên `content`), trừ điểm upvote 1 lần và trả `200 CommentDeletedResponse(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)`.
58. *(Nhánh `200 OK`)* `apiFetch` trả kết quả cho `CommentSection` để invalidate cache bình luận và chi tiết bài viết: đổi gốc còn trả lời sang dấu `[Bình luận đã bị xóa]`, gỡ hẳn khỏi luồng nếu không còn trả lời bình thường, cập nhật dòng trích dẫn trỏ tới thành `"trả lời [bình luận đã bị xóa]"` và giảm `commentCount`.
59. *(Nhánh lỗi `403` / `409`)* Nếu bình luận đã bị ẩn/xóa trước đó hoặc tác giả không còn quyền trên nhóm Private, `Server` trả `4xx ProblemDetail(code)`.
60. *(Nhánh lỗi `403` / `409`)* `apiFetch` báo lỗi về `CommentSection` để hiển thị `Toast` lỗi và đồng bộ lại danh sách bình luận mới nhất từ máy chủ.
61. **Mở đường dẫn xem lại chỉ đọc (`SC-M04-006`):** Tác giả bấm liên kết từ thông báo xử lý (ví dụ `"Bình luận của bạn đã bị ẩn"`, kết quả báo cáo) hoặc từ trang khiếu nại cảnh cáo/ban để mở `/c/:id` trên `CommentReviewPage`.
62. **Gọi API nạp nội dung xem lại:** `CommentReviewPage` gọi `PostApi.getCommentForReview(commentId)` để tải dữ liệu chỉ đọc của bình luận đã bị xử lý.
63. **Đóng gói request `GET /comments/{id}`:** `PostApi` ủy thác cho `apiFetch("/comments/{id}", GET)` kèm Bearer token của tác giả.
64. **Gửi yêu cầu xem lại lên máy chủ:** `apiFetch` phát `GET /api/v1/comments/{id}` tới `Server`.
65. *(Nhánh `200 OK`)* Khi xác nhận đúng tác giả và có ngữ cảnh thông báo/khiếu nại hợp lệ, `Server` trả `200 CommentAuthorReviewView` chỉ đọc chứa nội dung gốc đã lưu, trạng thái `Bị ẩn`/`Đã xóa` cùng lý do xử lý được phép (tuyệt đối không có dữ liệu người báo cáo).
66. *(Nhánh `200 OK`)* `apiFetch` trả dữ liệu về `CommentReviewPage` để hiển thị màn hình `SCR-M04-02` ở chế độ chỉ đọc (không có nút sửa/xóa hay khiếu nại bình luận).
67. *(Nhánh `403 FORBIDDEN` / `404 NOT_FOUND`)* Nếu người xem không phải chính tác giả (kể cả Mod/Admin), không có ngữ cảnh thông báo/khiếu nại hợp lệ hoặc bình luận không tồn tại, `Server` trả `403`/`404 ProblemDetail`.
68. *(Nhánh `403 FORBIDDEN` / `404 NOT_FOUND`)* `apiFetch` chuyển lỗi về `CommentReviewPage` để hiển thị trạng thái `SCR-M04-02--forbidden` (`"Bạn không xem được nội dung này"`), không để lộ nội dung hay thông tin kiểm duyệt.

<!-- sequence-steps:authored:end -->

### 3.2 Sơ đồ tuần tự phía Server

Sơ đồ bắt đầu tại bộ lọc `RequestGateFilter` và các controller (`CommentController`, `ContentWorkflowController`), thể hiện rõ truy vấn repository trả về entity `Comment` managed, lời gọi phương thức miền trực tiếp trên lifeline `Comment`, kiểm tra từ chối trước khi ghi, ca rollback khi lỗi ghi sau mutation, và đẩy SSE sau commit. Ngoại lệ thoát khỏi service/controller được `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ ngầm sang `ProblemDetail` (không vẽ lời gọi trực tiếp `Controller -> ApiExceptionHandler`).

```mermaid
sequenceDiagram
    autonumber
    participant Filter as RequestGateFilter
    participant Gate as AccountGate
    participant Ctrl as CommentController / ContentWorkflowController
    participant Wf as ContentWorkflowServiceImpl
    participant Svc as CommentServiceImpl
    participant Policy as GroupPostPolicy / UserQueryService
    participant Repo as CommentRepository / PostRepository
    participant Entity as Comment (managed entity)
    participant Side as MentionService / PointsService / NotificationService
    participant Sse as SseService

    Note over Filter,Sse: 0. Cổng bảo mật chung cho mọi request (ARCH §5.7.3)
    Filter->>Gate: check(userId, sessionId, path) (khi có JWT)
    Gate-->>Filter: GateResult(decision, currentDbRole)
    alt Bảo trì (khác ADMIN) / SESSION_REVOKED / BANNED / ONBOARDING / POLICY
        Filter-->>Filter: ProblemWriter ghi 503/401/403 ProblemDetail, dừng chuỗi filter
    end

    Note over Filter,Sse: 1. GET /api/v1/posts/{id}/comments (SC-M04-001)
    Filter->>Ctrl: GET /api/v1/posts/{postId}/comments?sort=&cursor=
    Ctrl->>Svc: list(postId, sort, viewerIdOrNull, cursor)
    Svc->>Repo: PostRepository.findById(postId)
    Repo-->>Svc: Optional~Post~
    Svc->>Policy: canView(postId, viewerId) (kiểm GROUP_ENABLED nếu có groupId)
    alt Không tồn tại hoặc không có quyền xem bài
        Svc-->>Ctrl: Ném BusinessException(NOT_FOUND) (ApiExceptionHandler → 404)
    else Được phép xem bài
        Svc->>Repo: findRootPageByTop/PublishedAt + findVisibleRepliesByParentIds + findAllById(repliedToIds)
        Repo-->>Svc: Danh sách Comment gốc, trả lời, đích trích dẫn + upvote counts
        Svc->>Policy: UserQueryService.findSummaries(authorIds) + publicAuthor(s, viewer)
        Policy-->>Svc: Map~Long, PublicAuthor~
        Svc-->>Ctrl: CursorPage~CommentView~ (gốc placeholder, trích 1 dòng hoặc "trả lời [bình luận đã bị xóa]")
    end

    Note over Filter,Sse: 2. POST /api/v1/posts/{id}/comments — Gốc & Trả lời 2 cấp (SC-M04-002, SC-M04-003)
    Filter->>Ctrl: POST /api/v1/posts/{postId}/comments (req)
    Ctrl->>Wf: createComment(authorId, postId, req) (ngoài @Transactional)
    Note over Wf,Side: Mở TransactionTemplate.execute(...) — tất cả ghi DB cùng 1 giao dịch
    Wf->>Svc: create(authorId, postId, req.replyToCommentId, req.content)
    Svc->>Repo: PostRepository.findById(postId)
    Repo-->>Svc: Post
    Svc->>Policy: Kiểm GROUP_ENABLED, canView, lockLevel==NONE, getRestriction.canComment(), GroupPostPolicy.canComment
    alt Bài khóa / HEAVY / nhóm cấm / không thấy bài
        Svc-->>Ctrl: Ném BusinessException(POST_LOCKED / COMMENTING_RESTRICTED / FORBIDDEN / NOT_FOUND)
    else Đủ quyền tạo bình luận
        opt replyToCommentId != null (nhánh Trả lời 2 cấp)
            Svc->>Repo: CommentRepository.findById(replyToCommentId)
            Repo-->>Svc: target Comment
            alt target khác bài hoặc !target.isVisible() (đã xóa / Bị ẩn)
                Svc-->>Ctrl: Ném BusinessException(CONFLICT / NOT_FOUND)
            end
        end
        Svc->>Svc: ContentDocument.plainText(content) — kiểm không rỗng và <= 1.000 từ
        alt Nội dung rỗng hoặc > 1.000 từ
            Svc-->>Ctrl: Ném BusinessException(VALIDATION_FAILED)
        else Nội dung hợp lệ
            Svc->>Entity: Comment.createRoot(...) hoặc Comment.createReply(post, authorId, root, target, content, now)
            Entity-->>Svc: Comment mới (modState=NORMAL, scannedAt=null)
            Svc->>Repo: CommentRepository.save(comment)
            Repo-->>Svc: Comment đã lưu (id mới), KHÔNG gọi AI đồng bộ
            Svc-->>Wf: CommentCreated(comment, post, targetAuthorId)
            Wf->>Side: MentionService.sync(COMMENT, comment.id, authorId, content)
            Side-->>Wf: newMentionIds
            Wf->>Side: NotificationService.notify(NEW_COMMENT / REPLY theo MuteService, MENTION luôn gửi)
            alt Lỗi ghi DB tại NotificationService (ca lỗi sau mutation)
                Side-->>Wf: Ném DataAccessException → TransactionTemplate rollback toàn bộ (0 Comment/Mention/Notification)
            else Commit giao dịch thành công
                Side-->>Wf: List~NotificationPush~
                Wf->>Sse: Sau commit: send(recipientId, notification.created & unread-count)
                Wf-->>Ctrl: 201 CommentCreatedResponse(commentView, commentCount)
            end
        end
    end

    Note over Filter,Sse: 3. PATCH /api/v1/comments/{id} và DELETE /api/v1/comments/{id} (SC-M04-004, SC-M04-005)
    Filter->>Ctrl: PATCH /api/v1/comments/{commentId} (req)
    Ctrl->>Wf: editComment(authorId, commentId, req.content)
    Wf->>Svc: edit(authorId, commentId, content)
    Svc->>Repo: findByIdForUpdate(commentId) (ORM hydrate ngầm)
    Repo-->>Svc: Comment (managed)
    Svc->>Policy: Kiểm authorId, isVisible(), post.lockLevel==NONE, GroupPostPolicy.canEditOwnContent (không chặn HEAVY)
    alt Sai quyền / đã xóa / Bị ẩn / bài khóa / rời nhóm Private / nội dung > 1.000 từ
        Svc-->>Ctrl: Ném BusinessException(FORBIDDEN / CONFLICT / POST_LOCKED / VALIDATION_FAILED)
    else Hợp lệ
        Svc->>Entity: edit(content, now) (cập nhật editedAt=now, giữ publishedAt và modState, không quét AI ngay)
        Svc-->>Wf: CommentEdited (dirty-checking flush khi commit)
        Wf->>Side: MentionService.sync + NotificationService.notify(MENTION cho người mới)
        Wf->>Sse: Sau commit: đẩy SSE nếu có mention mới
        Wf-->>Ctrl: 200 CommentView(edited=true)
    end

    Filter->>Ctrl: DELETE /api/v1/comments/{commentId}
    Ctrl->>Wf: deleteComment(authorId, commentId)
    Wf->>Svc: delete(authorId, commentId)
    Svc->>Repo: findByIdForUpdate(commentId) (ORM hydrate ngầm)
    Repo-->>Svc: Comment (managed)
    Svc->>Policy: Kiểm authorId, !isDeleted(), modState==NORMAL, canEditOwnContent (cho phép khi bài khóa và HEAVY)
    alt Không đủ điều kiện xóa
        Svc-->>Ctrl: Ném BusinessException(FORBIDDEN / CONFLICT / NOT_FOUND)
    else Hợp lệ
        Svc->>Entity: markDeleted(now) (đặt deletedAt=now, giữ nguyên content)
        Svc->>Repo: countVisibleRepliesByParentId + countVisibleByPostId
        Svc-->>Wf: CommentDeleted(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)
        Wf->>Side: PointsService.deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)
        Wf-->>Ctrl: 200 CommentDeletedResponse (flush và commit)
    end

    Note over Filter,Sse: 4. GET /api/v1/comments/{id} — Xem lại chỉ đọc của tác giả (SC-M04-006)
    Filter->>Ctrl: GET /api/v1/comments/{commentId}
    Ctrl->>Wf: getCommentForAuthorReview(viewerId, commentId)
    Wf->>Repo: CommentRepository.findById(commentId)
    Repo-->>Wf: Optional~Comment~
    Wf->>Side: Kiểm viewerId==authorId và ngữ cảnh NotificationQueryService / CommentReviewContextService
    alt Khác tác giả hoặc không có ngữ cảnh thông báo/khiếu nại hợp lệ
        Wf-->>Ctrl: Ném BusinessException(FORBIDDEN) (ApiExceptionHandler → 403)
    else Ngữ cảnh hợp lệ
        Wf-->>Ctrl: 200 CommentAuthorReviewView (chỉ đọc, ẩn mọi dữ liệu người báo cáo)
    end
```

![Sơ đồ tuần tự phía Server — M04 Bình luận và trả lời bình luận](diagrams/comment-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kiểm tra phiên và trạng thái tài khoản tại cổng bảo mật (`ARCH-001` §5.7.3):** Trước khi request chạm tới bất kỳ controller nào, `RequestGateFilter` kiểm tra cờ bảo trì `MAINTENANCE_MODE` và (khi request có JWT hợp lệ) gọi SPI `AccountGate.check(userId, sessionId, path)` để đối chiếu phiên `sid`, vai trò hiện hành trong DB và trạng thái tài khoản (`BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`).
2. **Nhận phán quyết từ `AccountGate`:** `AccountGate` trả về `GateResult(decision, currentDbRole)` chứa quyết định cho qua/chặn cùng vai trò DB mới nhất để nạp vào `CurrentUser` (không tin vai trò cũ trong claim JWT).
3. *(Nhánh bị cổng chặn)* Nếu hệ thống đang bảo trì (ngoại trừ `ADMIN`), phiên `sid` đã bị thu hồi hoặc tài khoản đang bị `BANNED` / chưa hoàn tất onboarding / chưa đồng ý chính sách, `RequestGateFilter` dùng `ProblemWriter` ghi thẳng `503`/`401`/`403 ProblemDetail` và dừng chuỗi filter ngay lập tức.
4. **Chuyển tiếp yêu cầu đọc luồng bình luận (`SC-M04-001`):** Sau khi qua cổng bảo mật (kể cả Guest không có JWT trên bài công khai), `RequestGateFilter` chuyển `GET /api/v1/posts/{postId}/comments?sort=&cursor=` vào `CommentController`.
5. **Gọi tầng dịch vụ đọc luồng 2 cấp:** `CommentController` trích `viewerIdOrNull` từ `CurrentUser` và gọi `CommentServiceImpl.list(postId, sort, viewerIdOrNull, cursor)` trong giao dịch chỉ đọc `@Transactional(readOnly = true)`.
6. **Tải thông tin bài viết cha:** `CommentServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra sự tồn tại và lấy ngữ cảnh nhóm (`groupId`), trạng thái hiển thị của bài viết.
7. **Nhận thực thể `Post` từ repository:** `PostRepository` trả `Optional<Post>` (entity managed được ORM hydrate sẵn các cột từ bảng `posts`).
8. **Kiểm tra quyền xem bài viết và công tắc nhóm:** `CommentServiceImpl` kiểm tra `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` nếu bài thuộc nhóm (miễn `ADMIN`), rồi kiểm quyền xem `canView(postId, viewerId)` (bao gồm `GroupPostPolicy.canView` cho nhóm Private).
9. *(Nhánh không được xem bài)* Nếu bài không tồn tại, đang ẩn/xóa hoặc người xem ở ngoài nhóm Private, `CommentServiceImpl` ném `BusinessException(NOT_FOUND)` (thoát khỏi controller để `@RestControllerAdvice` `ApiExceptionHandler` ánh xạ sang `404`, không lộ sự tồn tại bài Private).
10. *(Nhánh được phép xem bài)* `CommentServiceImpl` truy vấn theo lô qua `CommentRepository`: lấy 1 trang bình luận gốc (`findRootPageByTop` hoặc `findRootPageByPublishedAt`, chỉ giữ gốc bình thường hoặc gốc đã xóa/ẩn còn ít nhất một trả lời bình thường), tải toàn bộ trả lời bình thường thuộc các gốc đó (`findVisibleRepliesByParentIds`, cũ→mới), tải đích trích dẫn (`findAllById(repliedToIds)`) và đếm upvote qua `UpvoteRepository`.
11. *(Nhánh được phép xem bài)* Repository trả danh sách `Comment` gốc, trả lời, đích trích dẫn cùng bản đồ số lượng upvote và trạng thái `upvotedByMe` của người xem hiện tại.
12. *(Nhánh được phép xem bài)* `CommentServiceImpl` gom toàn bộ `authorId` gọi `UserQueryService.findSummaries(authorIds)` và `publicAuthor(summary, viewer)` để ẩn danh hóa thống nhất tác giả ở trạng thái `DEACTIVATED` (`"Tài khoản tạm thời vô hiệu hoá"`) hoặc `DELETED` (`"[Người dùng đã xóa]"`).
13. *(Nhánh được phép xem bài)* `UserQueryService` trả về `Map<Long, PublicAuthor>` gồm tên hiển thị công khai, avatar và cờ `profileLinkable`.
14. *(Nhánh được phép xem bài)* `CommentServiceImpl` lắp ghép từng gốc (đặt `placeholder = true`, `content = null` nếu gốc đã xóa/ẩn) cùng mảng trả lời cấp 2 và dòng trích dẫn 1 dòng (hoặc `repliedTo.deleted = true` cho `"trả lời [bình luận đã bị xóa]"`), rồi trả `CursorPage<CommentView>` về `CommentController` để phản hồi `200 OK`.
15. **Chuyển tiếp yêu cầu tạo bình luận gốc hoặc trả lời (`SC-M04-002`, `SC-M04-003`):** `RequestGateFilter` xác thực phiên đăng nhập (từ chối Guest ngay bằng `401`) rồi chuyển `POST /api/v1/posts/{postId}/comments` vào `ContentWorkflowController`.
16. **Ủy thác điều phối ghi liên module ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.createComment(authorId, postId, req)` — phương thức bao ngoài **không** gắn `@Transactional` để đẩy SSE tách biệt sau khi giao dịch DB đã commit.
17. **Mở giao dịch ghi nguyên tử và gọi `CommentServiceImpl.create`:** Bên trong `TransactionTemplate.execute(...)`, `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.create(authorId, postId, req.replyToCommentId, req.content)` để mọi lệnh lưu `Comment`, `Mention` và `Notification` diễn ra trong cùng một giao dịch.
18. **Tải bài viết đích:** `CommentServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra trạng thái hiện tại của bài viết.
19. **Nhận thực thể `Post` managed:** `PostRepository` trả về `Post` chứa `publishState`, `modState`, `lockLevel` và `groupId`.
20. **Kiểm tra đầy đủ điều kiện được phép bình luận:** `CommentServiceImpl` kiểm lần lượt: công tắc `GROUP_ENABLED` (nếu là bài nhóm), `canView`, bài chưa bị khóa (`lockLevel == NONE`), tài khoản không ở mức cảnh cáo `HEAVY` (`UserQueryService.getRestriction.canComment()`), và quyền bình luận trong nhóm (`GroupPostPolicy.canComment`).
21. *(Nhánh vi phạm điều kiện quyền/khóa)* Nếu bài đã khóa (`POST_LOCKED`), người dùng đang `HEAVY` (`COMMENTING_RESTRICTED`), nhóm cấm bình luận (`FORBIDDEN`) hoặc bài không xem được (`NOT_FOUND`), `CommentServiceImpl` ném `BusinessException` tương ứng để `ApiExceptionHandler` trả `403`/`404` mà không ghi DB.
22. *(Tùy chọn nhánh trả lời `replyToCommentId != null`)* `CommentServiceImpl` gọi `CommentRepository.findById(replyToCommentId)` để nạp bình luận đích người dùng đang trả lời.
23. *(Tùy chọn nhánh trả lời)* `CommentRepository` trả về `target Comment` để xác định bài viết cha, trạng thái hiển thị và bình luận gốc cấp 1 (`root = target.parentComment == null ? target : target.parentComment`, bảo đảm luồng luôn dừng ở 2 cấp).
24. *(Nhánh đích trả lời không hợp lệ)* Nếu `target` thuộc bài khác (`NOT_FOUND`) hoặc `!target.isVisible()` (đích vừa bị xóa/ẩn, kể cả dấu thay thế gốc — `CONFLICT`), `CommentServiceImpl` ném `BusinessException` chấm dứt giao dịch.
25. **Kiểm tra nội dung phía máy chủ:** `CommentServiceImpl` trích văn bản thuần qua `ContentDocument.plainText(content)` và kiểm tra nội dung không rỗng và không vượt quá 1.000 từ (chỉ tính thân người dùng tự gõ).
26. *(Nhánh nội dung không hợp lệ)* Nếu văn bản rỗng hoặc vượt 1.000 từ, `CommentServiceImpl` ném `BusinessException(VALIDATION_FAILED)` để `ApiExceptionHandler` trả `400 Bad Request`.
27. *(Nhánh nội dung hợp lệ)* `CommentServiceImpl` gọi factory miền `Comment.createRoot(...)` (bình luận gốc) hoặc `Comment.createReply(post, authorId, root, target, content, now)` (trả lời cấp 2) để khởi tạo thực thể tuân thủ bất biến hai cấp.
28. *(Nhánh nội dung hợp lệ)* Thực thể `Comment` mới được khởi tạo với `modState = NORMAL`, `scannedAt = null` và `publishedAt = now`.
29. *(Nhánh nội dung hợp lệ)* `CommentServiceImpl` gọi `CommentRepository.save(comment)` để lưu bản ghi transient vào bảng `comments`.
30. *(Nhánh nội dung hợp lệ)* `CommentRepository` trả về thực thể `Comment` đã có `id` mới; toàn bộ quá trình **không gọi `AiService` đồng bộ** để bình luận hiển thị ngay.
31. *(Nhánh nội dung hợp lệ)* `CommentServiceImpl` trả kết quả nội bộ `CommentCreated(comment, post, targetAuthorId)` về `ContentWorkflowServiceImpl`.
32. *(Nhánh nội dung hợp lệ)* Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `MentionService.sync(COMMENT, comment.id, authorId, content)` để phân tích và lưu các bản ghi `@mention`.
33. *(Nhánh nội dung hợp lệ)* `MentionService` trả tập `newMentionIds` chứa danh sách ID người dùng mới được nhắc tên.
34. *(Nhánh nội dung hợp lệ)* `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` để tạo thông báo `NEW_COMMENT` cho tác giả bài viết và `REPLY` cho tác giả bình luận đích (có xét `MuteService.isPostMuted`), đồng thời luôn tạo `MENTION` cho các ID trong `newMentionIds`.
35. *(Nhánh lỗi ghi DB sau mutation)* Nếu `NotificationService` gặp lỗi DB (`DataAccessException`) ngay sau khi `Comment` và `Mention` đã ghi, ngoại lệ thoát khỏi `TransactionTemplate` khiến Spring **rollback toàn bộ giao dịch** (0 dòng `Comment`/`Mention`/`Notification` được giữ lại, không bắn SSE, `ApiExceptionHandler` trả `500`).
36. *(Nhánh commit giao dịch thành công)* Khi toàn bộ lệnh ghi hoàn tất, `NotificationService` trả `List<NotificationPush>` và `TransactionTemplate` commit đồng thời `comments`, `mentions`, `notifications` vào PostgreSQL.
37. *(Nhánh commit thành công)* Chỉ **sau khi commit xong**, `ContentWorkflowServiceImpl` gọi `SseService.send(recipientId, ...)` đẩy các sự kiện `notification.created` và `notification.unread-count` tới người nhận đang kết nối (best-effort).
38. *(Nhánh commit thành công)* `ContentWorkflowServiceImpl` trả `CommentCreatedResponse(commentView, commentCount)` về `ContentWorkflowController` để phản hồi `201 Created`.
39. **Chuyển tiếp yêu cầu sửa bình luận (`SC-M04-004`):** `RequestGateFilter` chuyển `PATCH /api/v1/comments/{commentId}` vào `ContentWorkflowController`.
40. **Điều phối lệnh sửa bình luận:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.editComment(authorId, commentId, req.content)` (mở giao dịch qua `TransactionTemplate`).
41. **Ủy thác sửa nội dung cho `CommentServiceImpl`:** `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.edit(authorId, commentId, content)`.
42. **Khóa bi quan bản ghi bình luận cần sửa:** `CommentServiceImpl` gọi `CommentRepository.findByIdForUpdate(commentId)` để tuần tự hóa với các lệnh xóa hoặc tác vụ `CommentScanJob` chạy song song; Hibernate ORM hydrate ngầm đầy đủ các trường của `Comment`.
43. **Nhận thực thể `Comment` managed:** `CommentRepository` trả về `Comment` đang được persistence context quản lý.
44. **Kiểm tra điều kiện được phép sửa:** `CommentServiceImpl` kiểm tra đúng tác giả (`comment.authorId == authorId`, kể cả Mod/Admin cũng không được sửa của người khác), bình luận còn hiển thị (`isVisible()`), bài không bị khóa (`post.lockLevel == NONE`), `GroupPostPolicy.canEditOwnContent` (chặn khi rời nhóm Private, cho phép khi rời nhóm Public), kiểm nội dung `≤ 1.000` từ, và **không chặn mức cảnh cáo `HEAVY`** (`FR-M04-04.11`).
45. *(Nhánh từ chối sửa)* Nếu sai tác giả (`FORBIDDEN`), bình luận đã xóa/bị ẩn (`CONFLICT`), bài bị khóa (`POST_LOCKED`), rời nhóm Private (`FORBIDDEN`) hoặc nội dung rỗng/`> 1.000` từ (`VALIDATION_FAILED`), `CommentServiceImpl` ném `BusinessException` tương ứng.
46. *(Nhánh hợp lệ)* `CommentServiceImpl` gọi hàm miền `comment.edit(content, now)` để gán `content` mới và `editedAt = now` (giữ nguyên `publishedAt`, `parentComment`, `repliedTo`, `modState`, không lưu lịch sử sửa, không quét AI ngay; `isScannedCurrent()` dẫn xuất tự động thành `false`).
47. *(Nhánh hợp lệ)* `CommentServiceImpl` trả `CommentEdited` về `ContentWorkflowServiceImpl`; thay đổi trên entity managed sẽ được Hibernate dirty-checking tự động flush `UPDATE comments` khi commit.
48. *(Nhánh hợp lệ)* `ContentWorkflowServiceImpl` gọi `MentionService.sync` và `NotificationService.notify(MENTION)` chỉ cho những người dùng **mới** được nhắc thêm sau lần sửa, rồi commit giao dịch.
49. *(Nhánh hợp lệ)* Sau khi commit thành công, `ContentWorkflowServiceImpl` gọi `SseService.send(...)` nếu phát sinh thông báo `@mention` mới.
50. *(Nhánh hợp lệ)* `ContentWorkflowServiceImpl` trả `CommentView(edited=true)` về `ContentWorkflowController` để phản hồi `200 OK`.
51. **Chuyển tiếp yêu cầu xóa mềm bình luận (`SC-M04-005`):** `RequestGateFilter` chuyển `DELETE /api/v1/comments/{commentId}` vào `ContentWorkflowController`.
52. **Điều phối lệnh xóa mềm:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.deleteComment(authorId, commentId)`.
53. **Ủy thác xóa mềm cho `CommentServiceImpl`:** Bên trong giao dịch, `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.delete(authorId, commentId)`.
54. **Khóa bi quan bản ghi bình luận cần xóa:** `CommentServiceImpl` gọi `CommentRepository.findByIdForUpdate(commentId)` (ORM hydrate ngầm entity `Comment`).
55. **Nhận thực thể `Comment` managed:** `CommentRepository` trả về thực thể `Comment` đang được quản lý.
56. **Kiểm tra điều kiện xóa mềm:** `CommentServiceImpl` kiểm tra đúng tác giả, chưa xóa (`!isDeleted()`), đang ở trạng thái `NORMAL` và `GroupPostPolicy.canEditOwnContent` (chặn rời nhóm Private); **vẫn cho phép xóa khi bài đang khóa và/hoặc tài khoản ở mức `HEAVY`** (`FR-M04-05.08–.09`).
57. *(Nhánh không đủ điều kiện xóa)* Nếu sai tác giả/rời nhóm Private (`FORBIDDEN`), bình luận đã xóa hoặc đang `HIDDEN` (`CONFLICT`) hay không tồn tại (`NOT_FOUND`), `CommentServiceImpl` ném `BusinessException`.
58. *(Nhánh hợp lệ)* `CommentServiceImpl` gọi hàm miền `comment.markDeleted(now)` để đặt `deletedAt = now` nhưng **giữ nguyên `content`** trong DB phục vụ kiểm duyệt và xem lại (`FR-M04-05.07`).
59. *(Nhánh hợp lệ)* `CommentServiceImpl` truy vấn `countVisibleRepliesByParentId` và `countVisibleByPostId` để tính chính xác `retainedAsPlaceholder` (gốc còn trả lời bình thường), `rootPlaceholderRemoved` (vừa xóa trả lời cuối cùng của gốc đã xóa/ẩn) và `commentCount` mới.
60. *(Nhánh hợp lệ)* `CommentServiceImpl` trả `CommentDeleted(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)` về `ContentWorkflowServiceImpl`.
61. *(Nhánh hợp lệ)* Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (cập nhật có điều kiện `is_points_deducted = true` qua `PostModerationService.markPointsDeducted` để bảo đảm chỉ trừ điểm upvote đúng một lần).
62. *(Nhánh hợp lệ)* Hibernate dirty-checking flush cập nhật `deleted_at` cùng lệnh trừ điểm và commit giao dịch; `ContentWorkflowServiceImpl` trả `200 CommentDeletedResponse` về `ContentWorkflowController`.
63. **Chuyển tiếp yêu cầu xem lại chỉ đọc (`SC-M04-006`):** `RequestGateFilter` chuyển `GET /api/v1/comments/{commentId}` vào `ContentWorkflowController` (được đặt tại `workflow` để kiểm chéo tầng 6–7 mà không vi phạm ranh giới tầng §5.2).
64. **Gọi nghiệp vụ xem lại của tác giả:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.getCommentForAuthorReview(viewerId, commentId)` trong giao dịch chỉ đọc.
65. **Tải bản ghi bình luận cần xem lại:** `ContentWorkflowServiceImpl` gọi `CommentRepository.findById(commentId)` (kèm bài viết cha để lấy tiêu đề bài).
66. **Nhận thực thể `Comment`:** `CommentRepository` trả `Optional<Comment>` chứa nội dung gốc đã lưu dù đã xóa mềm hay bị ẩn.
67. **Kiểm tra quyền tác giả và ngữ cảnh xử lý hợp lệ:** `ContentWorkflowServiceImpl` kiểm tra `viewerId == comment.authorId` (chặn kể cả Mod/Admin xem bình luận người khác tại đường này), kiểm trạng thái `HIDDEN` hoặc đã xóa, và đối chiếu tồn tại ngữ cảnh thông báo/khiếu nại qua `NotificationQueryService.hasAuthorReviewNotification` hoặc `CommentReviewContextService.findAuthorReviewContext`.
68. *(Nhánh không đủ quyền hoặc thiếu ngữ cảnh)* Nếu không phải chính tác giả hoặc không có ngữ cảnh thông báo/khiếu nại hợp lệ (ví dụ mở trực tiếp URL bình luận tự xóa không liên quan vụ xử lý), `ContentWorkflowServiceImpl` ném `BusinessException(FORBIDDEN)` để `ApiExceptionHandler` trả `403`.
69. *(Nhánh hợp lệ)* `ContentWorkflowServiceImpl` dựng `CommentAuthorReviewView` chỉ đọc gồm nội dung gốc đã lưu, trạng thái `Bị ẩn`/`Đã xóa`, mô tả xử lý và lý do xử lý được phép (tuyệt đối không truy vấn hay trả dữ liệu người báo cáo), rồi trả `200 OK` về `ContentWorkflowController`.

<!-- sequence-steps:authored:end -->

### 3.3 Sơ đồ tuần tự tác vụ nền `CommentScanJob` (30 giây `fixedDelay`)

Sơ đồ mô tả cơ chế quét AI bất đồng bộ theo tốc độ trả lời trong `ARCH-001` v0.5 §5.5, §5.11, §5.19–§5.20: hoàn toàn tách khỏi request đăng bình luận, gọi OpenAI ngoài giao dịch, kiểm tra lại trạng thái khi áp để chống ghi đè kết quả cũ, và đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant Sched as Spring Scheduler (fixedDelay 30s)
    participant Job as CommentScanJob (workflow)
    participant Scan as CommentScanServiceImpl (post)
    participant Ai as AiService (ai)
    participant Wf as ContentWorkflowServiceImpl (workflow)
    participant Repo as CommentRepository (post)
    participant Entity as Comment (managed entity)
    participant Mod as AiFindingsService / PointsService / NotificationService
    participant Sse as SseService (common)

    Sched->>Job: runOnce() (không @Transactional)
    Job->>Ai: isAvailable(AiFeature.MODERATION) (AI_ENABLED && AI_MODERATION)
    alt AI tắt
        Ai-->>Job: false (thoát lượt ngay, không ghi ai_decision_logs)
    else AI bật
        Ai-->>Job: true
        Job->>Scan: pickThreads(BATCH)
        Scan->>Repo: findHotThreadRootIds(now - 5m, threshold=10, BATCH)
        Repo-->>Scan: hotRootIds (chỉ đếm trả lời trong cửa sổ trượt)
        Scan->>Repo: findUnscannedInThreads(hotRootIds) (chưa xóa, NORMAL, scannedAt null hoặc < editedAt)
        Repo-->>Scan: List~Comment~ (lọc bỏ tác giả có role ADMIN)
        Scan-->>Job: List~CommentScanCandidate~ (chụp plainText, editedAtSnapshot)

        loop Với từng CommentScanCandidate
            Note over Job,Ai: Gọi OpenAI ngoài giao dịch DB (timeout 5s + thử lại 1 lần sau 2s)
            Job->>Scan: callAi(candidate)
            Scan->>Ai: scan(ScanInput.ofText(plainText), AiSubject(postId, commentId))
            Ai-->>Scan: ModerationResult(outcome, scoreBand, score, category) (đã ghi 1 ai_decision_logs)
            Scan-->>Job: ScanCall

            Note over Job,Mod: Mở TransactionTemplate.execute(...) để kiểm lại trạng thái và áp kết quả
            Job->>Wf: applyCommentScan(candidate, call)
            Wf->>Repo: findByIdForUpdate(candidate.commentId)
            Repo-->>Wf: Optional~Comment~ (managed)
            Wf->>Wf: Kiểm lại isVisible(), editedAt == editedAtSnapshot, role DB hiện tại != ADMIN
            alt Trạng thái đã đổi (stale) hoặc tác giả là ADMIN
                Wf-->>Job: Bỏ qua kết quả cũ (không sửa DB, giữ ai_decision_logs)
            else call.outcome là FAILED hoặc AI_OFF
                Wf-->>Job: Giữ modState=NORMAL, không đặt scannedAt (FR-M08-08.09)
            else score < 0.5 (CLEAN)
                Wf->>Entity: markScanned(now)
                Wf-->>Job: Commit (giữ NORMAL, scannedAt=now)
            else 0.5 <= score < 0.9 (SUSPICIOUS)
                Wf->>Entity: hideByAi(now) (modState=HIDDEN, scannedAt=now)
                Wf->>Mod: AiFindingsService.apply(finding) (thêm mục AI vào vụ OPEN / mở vụ mới, chưa trừ điểm)
                Wf->>Mod: NotificationService.notify(authorId, COMMENT_HIDDEN, refs)
                Mod-->>Wf: NotificationPush
                Wf-->>Job: Commit thành công (trả NotificationPush)
                Job->>Sse: Sau commit: send(authorId, notification.created & unread-count)
            else score >= 0.9 (HIGH)
                Wf->>Entity: hideByAi(now) (modState=HIDDEN, scannedAt=now)
                Wf->>Mod: AiFindingsService.apply(finding) (warnByAi USER / ban_requested HEAVY / mục AI cho Admin nếu Mod)
                Wf->>Mod: PointsService.deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)
                Wf->>Mod: NotificationService.notify(authorId, COMMENT_HIDDEN + WARNING_ISSUED nếu có)
                Mod-->>Wf: List~NotificationPush~
                Wf-->>Job: Commit thành công (trả pushes)
                Job->>Sse: Sau commit: send(authorId, notification.created & unread-count)
            end
        end
    end
```

![Sơ đồ tuần tự tác vụ nền CommentScanJob — Quét AI luồng bình luận theo tốc độ](diagrams/comment-scan-job-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ quét AI định kỳ:** `Spring Scheduler` (`@Scheduled(fixedDelay = 30_000)`) gọi `CommentScanJob.runOnce()` sau mỗi 30 giây kể từ khi lượt trước kết thúc; phương thức **không** đặt `@Transactional` để tránh giữ kết nối DB trong lúc gọi OpenAI.
2. **Kiểm tra công tắc AI kiểm duyệt:** `CommentScanJob` gọi `AiService.isAvailable(AiFeature.MODERATION)` để xác nhận đồng thời hai công tắc `AI_ENABLED` và `AI_MODERATION` đều đang bật.
3. *(Nhánh `AI tắt`)* `AiService` trả `false`; `CommentScanJob` thoát lượt ngay lập tức, không truy vấn luồng nóng, không gọi OpenAI và không ghi bản ghi nào vào `ai_decision_logs` (`FR-M08-08.10`).
4. *(Nhánh `AI bật`)* `AiService` trả `true` cho phép `CommentScanJob` bắt đầu nhặt việc theo mô hình đọc trạng thái DB.
5. **Chọn các luồng bình luận nóng cần quét:** `CommentScanJob` gọi `CommentScanServiceImpl.pickThreads(BATCH)` để gom lô ứng viên cần quét trong lượt này.
6. **Tìm các luồng đạt ngưỡng tốc độ trả lời:** `CommentScanServiceImpl` gọi `CommentRepository.findHotThreadRootIds(now - 5m, threshold = 10, BATCH)` nhằm tìm các `parent_comment_id` có ít nhất 10 trả lời mới trong cửa sổ trượt 5 phút gần nhất (`TBD-M08-04`, chỉ đếm trả lời cấp 2, không đếm bình luận gốc).
7. **Nhận danh sách ID bình luận gốc của các luồng nóng:** `CommentRepository` trả `hotRootIds` đã giới hạn theo kích thước lô `BATCH`.
8. **Truy vấn các bình luận chưa quét hiện hành trong các luồng nóng:** `CommentScanServiceImpl` gọi `CommentRepository.findUnscannedInThreads(hotRootIds)` để lấy cả bình luận gốc và trả lời thuộc các luồng nóng thỏa `deleted_at IS NULL`, `mod_state = NORMAL`, `is_removed_from_group = false` và chưa quét nội dung hiện tại (`scanned_at IS NULL` hoặc `scanned_at < edited_at`).
9. **Nhận danh sách thực thể và lọc miễn trừ `ADMIN`:** `CommentRepository` trả `List<Comment>`; `CommentScanServiceImpl` đối chiếu vai trò qua `UserQueryService` và loại bỏ toàn bộ bình luận có tác giả hiện là `ADMIN` (`FR-M08-08.12`).
10. **Chụp ảnh ứng viên bất biến (`CommentScanCandidate`):** `CommentScanServiceImpl` trích văn bản thuần `plainText` và chụp `editedAtSnapshot` cho từng bình luận rồi trả `List<CommentScanCandidate>` về `CommentScanJob` để dùng cho bước gọi AI ngoài giao dịch và kiểm tra stale sau đó.
11. *(Vòng lặp từng ứng viên)* `CommentScanJob` gọi `CommentScanServiceImpl.callAi(candidate)` hoàn toàn **ngoài giao dịch DB** để thời gian chờ mạng (timeout 5 giây + thử lại 1 lần sau 2 giây) không khóa tài nguyên PostgreSQL.
12. **Gửi văn bản sang tầng `ai` để chấm điểm:** `CommentScanServiceImpl` gọi `AiService.scan(ScanInput.ofText(plainText), new AiSubject(postId, commentId))`.
13. **Nhận kết quả chấm điểm kèm nhật ký AI:** `AiService` gọi OpenAI Moderation API, tự ghi 1 bản ghi bất biến vào `ai_decision_logs` (kể cả khi timeout/lỗi, trừ `AI_OFF`) rồi trả `ModerationResult(outcome, scoreBand, score, category)` về `CommentScanServiceImpl`.
14. **Đóng gói kết quả quét `ScanCall`:** `CommentScanServiceImpl` trả đối tượng `ScanCall` chứa kết quả chấm điểm về cho `CommentScanJob`.
15. **Mở giao dịch ngắn để áp kết quả quét:** `CommentScanJob` gọi `ContentWorkflowServiceImpl.applyCommentScan(candidate, call)`, phương thức này mở giao dịch cục bộ qua `TransactionTemplate.execute(...)` cho riêng từng bình luận.
16. **Khóa bi quan bản ghi bình luận trước khi áp:** `ContentWorkflowServiceImpl` gọi `CommentRepository.findByIdForUpdate(candidate.commentId)` nhằm ngăn xung đột đồng thời với thao tác sửa/xóa của tác giả hoặc ẩn thủ công của Mod.
17. **Nhận thực thể `Comment` managed mới nhất từ DB:** `CommentRepository` trả `Optional<Comment>` ở trạng thái managed.
18. **Kiểm tra lại trạng thái hiện hành (`stale recheck`):** `ContentWorkflowServiceImpl` đối chiếu lại 3 điều kiện: bình luận vẫn hiển thị (`isVisible()`), `editedAt` vẫn khớp đúng `candidate.editedAtSnapshot` (chưa bị tác giả sửa tiếp trong lúc chờ AI) và vai trò DB hiện tại của tác giả vẫn khác `ADMIN`.
19. *(Nhánh `stale` hoặc tác giả đã lên `ADMIN`)* Nếu trạng thái đã thay đổi trong lúc gọi AI, `ContentWorkflowServiceImpl` bỏ qua kết quả cũ (không sửa DB, không ghi đè bản mới, vẫn giữ nguyên bản ghi `ai_decision_logs` lịch sử) và trả về `CommentScanJob`.
20. *(Nhánh `FAILED` hoặc `AI_OFF`)* Nếu lệnh gọi AI thất bại hoặc công tắc bị tắt giữa chừng, `ContentWorkflowServiceImpl` giữ nguyên `modState = NORMAL` và **không** đặt `scannedAt` (`FR-M08-08.09`, không ẩn mù nội dung, để lượt sau quét lại khi AI phục hồi).
21. *(Nhánh `CLEAN`, `score < 0.5`)* `ContentWorkflowServiceImpl` gọi `comment.markScanned(now)` để ghi nhận `scannedAt = now` trên entity managed mà vẫn giữ `modState = NORMAL`.
22. *(Nhánh `CLEAN`)* Giao dịch flush `UPDATE comments SET scanned_at = ?` và commit thành công, báo hoàn tất cho `CommentScanJob`.
23. *(Nhánh `SUSPICIOUS`, `0.5 <= score < 0.9`)* `ContentWorkflowServiceImpl` gọi `comment.hideByAi(now)` chuyển `modState = HIDDEN` và đặt `scannedAt = now` trên entity managed.
24. *(Nhánh `SUSPICIOUS`)* Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để thêm mục `"Hệ thống (AI)"` vào vụ báo cáo `OPEN` của bình luận (hoặc mở vụ mới cho Mod duyệt), **không** tự cảnh cáo và **chưa** trừ điểm cho tới khi Mod xác nhận vi phạm.
25. *(Nhánh `SUSPICIOUS`)* `ContentWorkflowServiceImpl` gọi `NotificationService.notify(authorId, COMMENT_HIDDEN, refs)` tạo thông báo để tác giả biết bình luận đã bị ẩn và có đường dẫn `/c/:id` xem lại chỉ đọc.
26. *(Nhánh `SUSPICIOUS`)* `NotificationService` trả về `NotificationPush` chuẩn bị cho bước đẩy realtime.
27. *(Nhánh `SUSPICIOUS`)* `TransactionTemplate` flush thay đổi `Comment`, vụ báo cáo AI và thông báo, commit giao dịch nguyên tử rồi trả `NotificationPush` về `CommentScanJob`.
28. *(Nhánh `SUSPICIOUS`)* Chỉ sau khi commit thành công, `CommentScanJob` gọi `SseService.send(authorId, ...)` đẩy `notification.created` và `notification.unread-count` sang trình duyệt của tác giả.
29. *(Nhánh `HIGH`, `score >= 0.9`)* `ContentWorkflowServiceImpl` gọi `comment.hideByAi(now)` đặt `modState = HIDDEN` và `scannedAt = now`.
30. *(Nhánh `HIGH`)* Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để áp xử lý tự động theo vai trò: tự cảnh cáo `warnByAi` cho `USER` chưa `HEAVY`, bật `is_ban_requested = true` trong vụ nếu `USER` đang `HEAVY`, hoặc tạo mục AI chuyển Admin xử lý nếu tác giả là `MODERATOR` (`FR-M08-09`).
31. *(Nhánh `HIGH`)* `ContentWorkflowServiceImpl` gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` thực hiện cập nhật có điều kiện `markPointsDeducted` nhằm trừ điểm upvote đúng một lần (trạng thái cuối).
32. *(Nhánh `HIGH`)* `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` tạo thông báo `COMMENT_HIDDEN` (và kèm `WARNING_ISSUED` nếu có tự cảnh cáo).
33. *(Nhánh `HIGH`)* `NotificationService` trả `List<NotificationPush>` chứa các gói thông báo vừa lưu.
34. *(Nhánh `HIGH`)* `TransactionTemplate` commit đồng thời trạng thái `HIDDEN`, xử lý cảnh cáo/vụ việc, trừ điểm và thông báo vào PostgreSQL rồi trả danh sách `pushes` về `CommentScanJob`.
35. *(Nhánh `HIGH`)* Sau khi commit hoàn tất, `CommentScanJob` gọi `SseService.send(authorId, ...)` đẩy realtime `notification.created` và `notification.unread-count` tới tác giả.

<!-- sequence-steps:authored:end -->

---

## 4. Kiểm chứng và quyết định mở

### 4.1 Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M04-001` .. `SC-M04-006`)

| Mã SC và sự kiện / ngoại lệ | Đầu vào tiêu biểu | Trạng thái HTTP và `code` | Lưu trữ, hiệu ứng phụ và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M04-001` `M2` | User mở `/p/401` (mặc định `sort=TOP`) | `200 OK` | Không ghi DB; trả gốc `C401, C403, C402` (5→5→2 upvote, cùng 5 thì đăng trước đứng trước), trả lời `R411, R412` cũ→mới, trích 1 dòng không lồng, `count = 5`. |
| `SC-M04-001` `E1`, `E17` | User/Guest mở bài không được xem hoặc Private ngoài nhóm | `404 NOT_FOUND` | Không lộ luồng/body; UI hiển thị `SCR-SHARED-04`. |
| `SC-M04-001` `E2`, `E3`, `E4` (và Guest `E14`, `E15`, `E16`) | Đổi `SegmentedControl` sang `Mới nhất` / `Cũ nhất` / `Top` | `200 OK` | Gốc sắp lại đúng `C403,C402,C401` / `C401,C402,C403` / `C401,C403,C402`; trả lời luôn `R411, R412`; `count = 5`. |
| `SC-M04-001` `E5`, `E18` | Gốc `C401` đã xóa hoặc `HIDDEN` (kể cả người xem là tác giả hoặc Mod/Admin), còn `R411/R412` bình thường | `200 OK` | `C401` trả `placeholder = true`, `content = null` → UI hiện `[Bình luận đã bị xóa]`, không thao tác; `R411` hiện `"trả lời [bình luận đã bị xóa]"`, `R412` vẫn trích `R411`; `count = 4`. |
| `SC-M04-001` `E6` | Trả lời `R411` đã xóa hoặc `HIDDEN`, `R412` bình thường | `200 OK` | Bỏ `R411` khỏi danh sách trả lời; `R412` giữ nguyên `parentCommentId = 401`, dòng trích thành `"trả lời [bình luận đã bị xóa]"`; `count = 4`. |
| `SC-M04-001` `E7`, `E12` | Gốc hiện dấu không còn trả lời bình thường nào, hoặc bài không có bình luận nào | `200 OK` | Bỏ hẳn dấu `[Bình luận đã bị xóa]` khỏi phản hồi (không xóa vật lý DB); khi rỗng hoàn toàn `items = []`, `count = 0` → UI hiện `EmptyState`. |
| `SC-M04-001` `E8` | Đích `R411` vừa được sửa, tải lại luồng | `200 OK` | `R411` có `edited = true` → hiện `(đã chỉnh sửa)`; trích dẫn trên `R412` dựng từ nội dung mới nhất của `R411`, cắt 1 dòng. |
| `SC-M04-001` `E9`, `E10` | Bài tự ẩn được hiện lại (còn `C403 HIDDEN`) hoặc bài đang `COMMENT_LOCKED` / `FULLY_LOCKED` | `200 OK` | Hiển thị lại bình luận chưa xóa và `NORMAL` (không tự gỡ `C403 HIDDEN`); bài khóa vẫn hiện luồng cũ + thông báo khóa thay ô soạn. |
| `SC-M04-001` `E11` | Tác giả bình luận `DEACTIVATED` hoặc `DELETED` | `200 OK` | Giữ nguyên nội dung và `count = 5`; `publicAuthor` trả `"Tài khoản tạm thời vô hiệu hoá"` hoặc `"[Người dùng đã xóa]"`, avatar trung tính, `profileLinkable = false`. |
| `SC-M04-001` `E13` | Guest mở `/p/401` công khai | `200 OK` | Hiện đủ luồng 2 cấp + `count = 5`; ô soạn thay bằng `SCR-M04-01--guest` (`Đăng nhập` / `Đăng ký`). |
| `SC-M04-002` `M4`, `E11` | User (`LIGHT`/`MEDIUM`, hoặc ngoài nhóm Public) gửi bình luận gốc hợp lệ `≤ 1.000` từ | `201 Created` | Lưu 1 `Comment` (`parentComment = null`, `repliedTo = null`, `modState = NORMAL`, `scannedAt = null`), không gọi AI; lưu `mentions` & `notifications`; đẩy SSE sau commit; `count: 5 → 6`; hiện ngay ở UI. |
| `SC-M04-002` `E1`, `E5` | Bài `COMMENT_LOCKED` hoặc `FULLY_LOCKED` (kể cả Mod/Admin hay tác giả bài) | `403 POST_LOCKED` | 0 bản ghi; ở `M2` ẩn ô soạn (`locked`/`locked-full`), ở `M4` giữ nguyên chữ và hiện lỗi + đồng bộ trạng thái khóa. |
| `SC-M04-002` `E2`, `E6` | Người gửi đang mức cảnh cáo `HEAVY` | `403 COMMENTING_RESTRICTED` | 0 bản ghi; ở `M2` hiện `InlineAlert` `warned` + nút `Khiếu nại cảnh cáo này`, ở `M4` giữ chữ và báo lỗi. |
| `SC-M04-002` `E3`, `E7`, `E4`, `E8` | Bài ẩn/xóa/không quyền xem, nhóm Private ngoài nhóm hoặc nhóm `LOCKED` | `404 NOT_FOUND` hoặc `403 FORBIDDEN` | 0 bản ghi; không tạo bình luận, không lộ nội dung bài Private. |
| `SC-M04-002` `E9`, `E10` | Nội dung trống/chỉ khoảng trắng hoặc `1.001` từ → rút về `1.000` từ rồi gửi lại | `400 VALIDATION_FAILED` → `201 Created` | Cảnh báo tức thì `1.001/1.000 từ`; từ chối gửi, giữ nguyên văn bản; rút về `1.000` từ gửi lại lưu thành công. |
| `SC-M04-002` `E12` | Guest gửi yêu cầu viết bình luận gốc | `401 UNAUTHENTICATED` | 0 bản ghi; UI hiện lời mời đăng nhập, không tự đăng nhập thay người dùng. |
| `SC-M04-003` `M4`, `E1`, `E2`, `E15` | User trả lời gốc `C401` hoặc trả lời `R411` (kể cả khi gốc `C401` đang là dấu `[Bình luận đã bị xóa]`, hoặc `MEDIUM`/ngoài nhóm Public) | `201 Created` | Lưu `R413` với `parentComment = C401` (cấp 2, không cấp 3), `repliedTo = C401` hoặc `R411`, `modState = NORMAL`; không gọi AI; hiện cuối danh sách trả lời luồng `C401` với trích dẫn 1 dòng; `count + 1`. |
| `SC-M04-003` `E3`, `E4` | Đích trả lời đã xóa hoặc `HIDDEN` (kể cả bấm/gửi tới dấu gốc) | `409 CONFLICT` | 0 bản ghi; dấu gốc không có nút `Trả lời` ở `M2`; nếu đích bị xóa/ẩn giữa lúc soạn thì `M4` từ chối, giữ nguyên chữ và làm mới luồng. |
| `SC-M04-003` `E5`–`E12`, `E18` | Bài khóa, `HEAVY`, bài không tồn tại/ẩn, nhóm Private/Bị khóa, Guest | `403 POST_LOCKED` / `COMMENTING_RESTRICTED` / `FORBIDDEN` / `404` / `401` | 0 bản ghi; xử lý đồng nhất như `SC-M04-002`. |
| `SC-M04-003` `E13`, `E14`, `E16`, `E17` | Rỗng, `1.001` từ, thân `1.000` từ trả lời đích `900` từ (dòng trích tự động không tính), hoặc `900` từ + `101` từ blockquote tự gõ (`1.001` từ) | `201 Created` (`E16`) / `400 VALIDATION_FAILED` → `201` (`E13`, `E14`, `E17`) | Chỉ đếm văn bản tác giả tự gõ (gồm blockquote tự gõ), không cộng dòng trích tự động vào thân và độ dài. |
| `SC-M04-004` `M4`, `E11`, `E14` | Tác giả sửa bình luận (kể cả `HEAVY`, sửa nhiều lần/sau thời gian dài, hoặc đã rời nhóm Public) | `200 OK` | Cập nhật `content` và `editedAt = now`; giữ nguyên `publishedAt`, `parentComment`, `repliedTo`, `modState`; không lịch sử sửa; không gọi AI ngay; đồng bộ `Mention` mới; hiện `(đã chỉnh sửa)` và cập nhật trích dẫn các trả lời trỏ nó. |
| `SC-M04-004` `E1`, `E6`, `E16`, `E5`, `E10`, `E15` | Người khác (kể cả Mod/Admin), rời nhóm Private, hoặc Guest sửa | `403 FORBIDDEN` / `401 UNAUTHENTICATED` | Không đổi `content`/`editedAt`. |
| `SC-M04-004` `E2`, `E7`, `E3`, `E8`, `E4`, `E9` | Bình luận đã xóa, đang `HIDDEN`, hoặc bài `COMMENT_LOCKED`/`FULLY_LOCKED` | `409 CONFLICT` / `403 POST_LOCKED` | Không đổi `content`/`editedAt`; nút `Sửa bình luận` trong menu bị `disabled` khi bài khóa. |
| `SC-M04-004` `E12`, `E13` | Nội dung sửa rỗng hoặc `1.001` từ → rút gọn `1.000` từ | `400 VALIDATION_FAILED` → `200 OK` | Giữ nguyên bản đang sửa trong `CommentComposer(mode="edit")`, báo lỗi tại chỗ cho tới khi lưu hợp lệ. |
| `SC-M04-005` `M2`, `E5`, `E6`, `E7`, `E8`, `E9` | Tác giả xóa gốc còn trả lời (`M2`), gốc không có trả lời (`E5`), trả lời có trả lời khác trỏ tới (`E6`), trả lời cuối cùng của gốc đã xóa (`E7`), khi bài khóa và/hoặc `HEAVY` (`E8`), hoặc rời nhóm Public (`E9`) | `200 OK` | Gắn `deletedAt = now`, **giữ nguyên `content`**; trừ điểm upvote 1 lần (`is_points_deducted = true`); UI không hỏi xác nhận, cập nhật dấu `[Bình luận đã bị xóa]` / gỡ dấu / `"trả lời [bình luận đã bị xóa]"` và giảm `count` đúng trường hợp. |
| `SC-M04-005` `E1`, `E4`, `E10`, `E11`, `E2`, `E3` | Khác tác giả (kể cả Mod/Admin), rời nhóm Private, Guest, bình luận đã xóa hoặc đang `HIDDEN` | `403 FORBIDDEN` / `401 UNAUTHENTICATED` / `409 CONFLICT` | Không đổi `deletedAt`, không trừ điểm. |
| `SC-M04-006` `M2`, `E1`, `E2` | Chính tác giả mở `/c/:id` từ thông báo `"Bình luận của bạn đã bị ẩn"`, thông báo kết quả xử lý báo cáo (kể cả đã xóa), hoặc khiếu nại cảnh cáo/ban của mình | `200 OK` | Chỉ đọc, hiện nội dung đã lưu + trạng thái `Bị ẩn`/`Đã xóa` + lý do xử lý được phép; không trả dữ liệu người báo cáo; không gỡ ẩn khi khiếu nại cảnh cáo/ban được chấp nhận (`TBD-M04-01`). |
| `SC-M04-006` `E3`, `E4`, `E5`, `E6` | Người khác (kể cả Mod/Admin), không có ngữ cảnh thông báo/khiếu nại hợp lệ, hoặc Guest | `403 FORBIDDEN` / `401 UNAUTHENTICATED` | Không lộ nội dung; UI hiển thị `SCR-M04-02--forbidden` hoặc chuyển `/login?next=/c/:id`. |

### 4.2 Ca kiểm chứng mức triển khai (`IMP-xx`)

| Mã kiểm chứng | Nguồn thiết kế | Tình huống kỹ thuật | Kết quả kỳ vọng |
|---|---|---|---|
| `IMP-01` | `ARCH-001` §6.6, `shared/api.ts` | Access token hết hạn (`401 TOKEN_EXPIRED`) khi đang bấm `Gửi` bình luận | `apiFetch` tự động gọi `refreshOnce()` (khóa `navigator.locks("ishare-refresh")`) 1 lần rồi gửi lại `POST /posts/{id}/comments`; người dùng không mất bản nháp và không thấy lỗi. |
| `IMP-02` | `ARCH-001` §5.7.3, `RequestGateFilter` | Phiên bị thu hồi (`sid` hết hiệu lực) hoặc tài khoản vừa bị `BANNED` / hệ thống bật `MAINTENANCE` giữa lúc đang soạn bình luận | `RequestGateFilter` chặn ngay trước controller (`401 UNAUTHENTICATED`, `403 ACCOUNT_BANNED`, `503 MAINTENANCE`). Với `401` của mutation, `AppGate` mở hộp đăng nhập giữ bản nháp; với `BANNED`/`MAINTENANCE`, chuyển `/banned` hoặc `MaintenancePage`. |
| `IMP-03` | `ARCH-001` §5.5 (`GROUP_ENABLED`) | Admin tắt công tắc `GROUP_ENABLED` khi User thường và Admin lần lượt đọc/tạo/sửa/xóa bình luận trên bài thuộc nhóm | User thường nhận `403 FEATURE_DISABLED` (tại điểm vào user); Admin được bỏ qua cờ và thao tác bình thường; bài ngoài nhóm không bị ảnh hưởng. |
| `IMP-04` | `ARCH-001` §5.5 (Transaction atomicity) | Lỗi DB tại `NotificationService.notify` ngay sau khi `CommentRepository.save` và `MentionService.sync` đã chạy trong `POST /posts/{id}/comments` | Giao dịch rollback trọn vẹn: 0 dòng mới trong `comments`, `mentions`, `notifications`; không bắn SSE; HTTP `500`; FE giữ nguyên nội dung trong `CommentComposer` và hiện `Toast` danger. |
| `IMP-05` | `ARCH-001` §5.5, §6.9 (Post-commit drop) | Server commit thành công `POST /posts/{id}/comments` nhưng mạng đứt trước khi FE nhận `201` | FE nhận `ApiError(0, 'NETWORK_ERROR')`, giữ văn bản và hiện thông báo lỗi kèm gợi ý tải lại; không tự retry ngầm để tránh tạo trùng bình luận và không tự suy ra rollback. |
| `IMP-06` | `ARCH-001` §5.5, §5.20 (`CommentScanJob` stale recheck) | Trong lúc `CommentScanJob` đang gọi OpenAI ngoài giao dịch cho bình luận `C404`, tác giả sửa `C404` (`editedAt` đổi) hoặc xóa `C404` (`deletedAt != null`) | Khi vào `TransactionTemplate`, `findByIdForUpdate` phát hiện `editedAt != editedAtSnapshot` hoặc `!isVisible()` → bỏ qua kết quả AI cũ (không ẩn nhầm, không đặt `scannedAt` cho bản mới), vẫn giữ bản ghi `ai_decision_logs`. |
| `IMP-07` | `ARCH-001` §5.11, `FR-M08-08.04–.05` (`CommentScanJob` bands & idempotency) | `CommentScanJob` nhận điểm `0.72` (`0.5–< 0.9`) vs `0.95` (`≥ 0.9`) cho 2 bình luận trong luồng nóng; chạy lặp lại job | Điểm `0.72`: ẩn + mở/thêm mục AI vào vụ `OPEN` + `COMMENT_HIDDEN`, **chưa trừ điểm**; điểm `0.95`: ẩn + `warnByAi` (hoặc `is_ban_requested` nếu `HEAVY`, hoặc mục AI cho Admin nếu Mod) + trừ điểm qua `markPointsDeducted` + `COMMENT_HIDDEN`. Chạy lại lượt sau bỏ qua vì đã `mod_state = HIDDEN` và `scanned_at` hiện hành. |
| `IMP-08` | `ARCH-001` §5.11, `FR-M08-08.09–.10` (`CommentScanJob` AI OFF / FAILED) | Công tắc `AI_MODERATION` tắt hoặc OpenAI timeout sau 1 lần thử lại | AI tắt: thoát lượt không ghi `ai_decision_logs`. AI lỗi: ghi 1 dòng lỗi vào `ai_decision_logs`, giữ `mod_state = NORMAL`, không ẩn mù bình luận. |

### 4.3 Xung đột SC–ARCH và phụ thuộc mở

1. **Xung đột SC–ARCH #1 (`SC-M04-006/E4` + `SCR-M04-02` vs `ARCH-001` §5.11 & §5.2):**
   - **Lệch:** `ARCH-001` §5.11 đặt `GET /api/v1/comments/{id}` (`SCR-M04-02`) tại `post` (tầng 4), nhưng `SC-M04-006/M2, E1, E2, E4` và artboard `SCR-M04-02` yêu cầu kiểm tra tác giả có ngữ cảnh thông báo xử lý (`notification`, tầng 7) hoặc vụ báo cáo/khiếu nại (`administration`, tầng 6) trỏ đúng `commentId`, đồng thời trả mô tả xử lý và lý do của Mod. Module `post` tầng 4 không được import tầng 6–7 (`ARCH-001` §5.2).
   - **Đề xuất sửa ARCH:** Chuyển route `GET /api/v1/comments/{id}` sang `ContentWorkflowController` → `ContentWorkflowService.getCommentForAuthorReview` (§5.19), bổ sung `NotificationQueryService.hasAuthorReviewNotification(userId, commentId)` (§5.17) và `CommentReviewContextService.findAuthorReviewContext(authorId, commentId)` (§5.15).
2. **Lệch nội bộ ARCH #2 (`ARCH-001` §5.11 dòng 837 vs dòng 838 & §5.20):**
   - **Lệch:** Dòng 837 (`CommentService.create`) còn sót cụm *"trả kết quả cho workflow (thông báo, mention, đếm tốc độ)"* trong khi dòng 838 và §5.5/§5.20 chốt request đăng bình luận **không** đếm tốc độ hay gọi AI — `CommentScanJob` 30s tự quét DB.
   - **Đề xuất sửa ARCH:** Bỏ cụm *"đếm tốc độ"* ở dòng 837 để thống nhất hoàn toàn với mô hình DB-state polling của v0.5.
3. **Phụ thuộc DB/CD chờ cập nhật:**
   - **Chỉ mục bảng `comments`** chưa có trong `DB-M04` v1.0 (cần thêm trong migration chỉ mục `ARCH-001` §5.21 cho phân trang `Top/Newest/Oldest` và truy vấn cửa sổ trượt 30s của `CommentScanJob`).
   - **Sửa bảng đầu `CD-M04.md`** (đang ghi nhầm `Bản nháp 0.1` lệch front matter `Đã chốt 1.0`, đã liệt kê ở `downstream-changes.md` §2).
   - **Chốt giá trị ngưỡng `TBD-M08-04`** (đang dùng tạm `10 trả lời / 5 phút` dưới dạng hằng có tên trong `CommentScanServiceImpl`).
   - **Xác nhận response body của `DELETE /api/v1/comments/{id}`** (`200 OK` kèm `CommentDeletedResponse` để FE cập nhật dấu/số đếm tức thì hay `204 No Content` thuần theo `ARCH-001` §6.2 rồi FE invalidate query).
