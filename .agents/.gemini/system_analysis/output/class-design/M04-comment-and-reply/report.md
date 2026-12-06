<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.4. M04 — Bình luận và trả lời bình luận

- **Tác nhân:** `ACT-001` (Guest — chỉ đọc bình luận dưới bài công khai), `ACT-002` (User có phiên — đọc, viết bình luận gốc, trả lời hai cấp, sửa, xóa mềm và xem lại chỉ đọc bình luận của mình), `ACT-003` (Mod / Admin — chỉ sửa, xóa và xem lại bình luận của chính mình trong M04), và bộ lập lịch hệ thống (`CommentScanJob`).
- **Kích hoạt và phạm vi:** Người xem mở khu bình luận dưới chi tiết bài viết (`SCR-M04-01`, `/p/:id`) để đọc và đổi sắp xếp (`Top` / `Mới nhất` / `Cũ nhất`, `SC-M04-001`), viết bình luận gốc (`SC-M04-002`) hoặc trả lời trong luồng hai cấp (`SC-M04-003`) bằng trình soạn tối giản (7 định dạng `BR-M04-01`, tối đa 1.000 từ, không đính kèm tệp), sửa inline không giới hạn thời gian/số lần (`SC-M04-004`), xóa trực tiếp không hộp thoại xác nhận (`SC-M04-005`), xem lại chỉ đọc bình luận đã bị ẩn hoặc đã bị xử lý của mình (`SCR-M04-02`, `/c/:id`, `SC-M04-006`), cùng tác vụ nền `CommentScanJob` (`30 giây` `fixedDelay`) quét AI bất đồng bộ theo tốc độ trả lời (`FR-M08-08`, `ARCH-001` v0.5 §5.5, §5.11, §5.20).
- **Kết quả nghiệp vụ:** Bình luận mới hiển thị ngay ở trạng thái `NORMAL` mà không chạy quét AI đồng bộ; luồng thảo luận giữ chặt tối đa 2 cấp với dòng trích dẫn 1 dòng (hoặc `"trả lời [bình luận đã bị xóa]"`), dấu `[Bình luận đã bị xóa]` khi gốc đã xóa/ẩn vẫn còn trả lời bình thường, nhãn `(đã chỉnh sửa)` không lưu lịch sử sửa; xóa mềm luôn giữ `content` và trừ điểm upvote một lần; tác vụ nền quét AI ngoài giao dịch, áp kết quả nguyên tử theo băng điểm và đẩy thông báo realtime sau commit.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M04 v1.4](../../../../../../docs/specs/fr/FR-M04.md) và [FR-M08 v1.7](../../../../../../docs/specs/fr/FR-M08.md), đặc tả use case [US-M04 (Chờ duyệt)](../../../../../../docs/specs/us/US-M04.md), kịch bản [SC-M04 v1.5 (Đang soạn)](../../../../../../docs/specs/scenarios/M04/SC-M04.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.4.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (bộ lọc bảo mật `RequestGateFilter` / `AccountGate`, công tắc `FeatureSwitchService`, trình xử lý lỗi tập trung `@RestControllerAdvice`, `AuthStore`, `AppGate`, `EditorToolbar`, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#1-yêu-cầu-và-hợp-đồng-thiết-kế).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng M04 được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `PostDetailPage` (`/p/:id`): trang chi tiết bài viết, nạp ngữ cảnh bài (`postId`, `commentCount`, `lockLevel`, `commentPermission`) và nhúng khu bình luận `CommentSection`.
  - `CommentSection` (`SCR-M04-01`): điều phối đọc và sắp xếp luồng hai cấp (`sort`, `onSortChange`, `onLoadMore`), trạng thái trả lời (`replyingTo`), sửa inline (`editingCommentId`) và xóa trực tiếp (`onDeleteComment`).
  - `CommentItem`: hiển thị từng mục bình luận gốc hoặc trả lời cấp 2 (dấu `[Bình luận đã bị xóa]`, dòng trích dẫn 1 dòng, nhãn `(đã chỉnh sửa)`, nút `Trả lời` và menu `Sửa bình luận` / `Xóa bình luận`).
  - `CommentComposer`: trình soạn tối giản (7 định dạng `BR-M04-01`, bộ đếm từ `≤ 1.000` không tính dòng trích tự động) dùng chung cho tạo bình luận gốc, trả lời inline và sửa inline.
  - `CommentReviewPage` (`/c/:id`, `SCR-M04-02`): trang xem lại chỉ đọc bình luận đã bị ẩn hoặc đã bị xử lý của chính tác giả (ẩn mọi dữ liệu người báo cáo).
- **Tầng gọi API (`API`):**
  - `PostApi`: cung cấp 5 hàm nghiệp vụ `getComments`, `createComment`, `editComment`, `deleteComment` và `getCommentForReview`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) chịu trách nhiệm gọi backend, gắn xác thực và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `CommentView`: mô hình hiển thị một bình luận gốc hoặc trả lời cấp 2 kèm cờ `placeholder`, nhãn `edited`, số upvote và mảng `replies`.
  - `ReplyQuoteView`: mô hình dòng trích dẫn đích của trả lời (`commentId`, `deleted`, `authorName`, `excerpt`).
  - `CommentAuthorReviewView`: mô hình dữ liệu chỉ đọc cho màn hình `SCR-M04-02`.

```mermaid
classDiagram
    direction TB

    namespace View {
        class PostDetailPage {
            -postId: number
            +post: PostDetail
            +render() ReactNode
        }

        class CommentSection {
            -sort: CommentSort
            -replyingTo: ReplyQuoteView
            -editingCommentId: number
            +postId: number
            +commentCount: number
            +lockLevel: LockLevel
            +onSortChange(sort: CommentSort) void
            +onLoadMore() void
            +onCreateRoot(content: string) Promise~void~
            +onSubmitReply(content: string) Promise~void~
            +onSaveEdit(commentId: number, content: string) Promise~void~
            +onDeleteComment(commentId: number) Promise~void~
        }

        class CommentItem {
            +comment: CommentView
            +isEditing: boolean
            +canReply: boolean
            +onReplyClick() void
            +onEditClick() void
            +onDeleteClick() void
        }

        class CommentComposer {
            -contentJson: string
            -wordCount: number
            +mode: ComposerMode
            +replyTo: ReplyQuoteView
            +maxWords: number
            +onEditorUpdate(json: string, text: string) void
            +onSubmitClick() void
            +onCancelClick() void
        }

        class CommentReviewPage {
            -commentId: number
            +review: CommentAuthorReviewView
            +render() ReactNode
        }
    }

    namespace API {
        class PostApi {
            +getComments(postId: number, sort: CommentSort, cursor?: string) Promise~CursorPage~CommentView~~
            +createComment(postId: number, replyToCommentId?: number, content: string) Promise~CommentCreatedResponse~
            +editComment(commentId: number, content: string) Promise~CommentView~
            +deleteComment(commentId: number) Promise~CommentDeletedResponse~
            +getCommentForReview(commentId: number) Promise~CommentAuthorReviewView~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class CommentView {
            +id: number
            +postId: number
            +parentCommentId: number
            +placeholder: boolean
            +content: string
            +publishedAt: string
            +edited: boolean
            +editedAt: string
            +upvoteCount: number
            +upvotedByMe: boolean
            +repliedTo: ReplyQuoteView
            +replies: CommentView[]
        }

        class ReplyQuoteView {
            +commentId: number
            +deleted: boolean
            +authorName: string
            +excerpt: string
        }

        class CommentAuthorReviewView {
            +commentId: number
            +postId: number
            +postTitle: string
            +content: string
            +publishedAt: string
            +modState: CommentModState
            +deletedAt: string
            +actionSummary: string
            +moderationReason: string
        }
    }

    PostDetailPage *-- CommentSection : nhúng khu bình luận
    CommentSection *-- CommentItem : hiển thị gốc và trả lời
    CommentSection *-- CommentComposer : soạn gốc và trả lời inline
    CommentItem *-- CommentComposer : sửa inline bình luận
    CommentSection ..> PostApi : đọc và gửi thao tác bình luận
    CommentReviewPage ..> PostApi : tải dữ liệu xem lại chỉ đọc
    CommentItem o-- CommentView : hiển thị nội dung bình luận
    CommentView *-- ReplyQuoteView : trích dẫn đích trả lời
    CommentReviewPage o-- CommentAuthorReviewView : hiển thị màn hình chỉ đọc
    PostApi ..> SharedApi : gửi HTTP qua apiFetch
    PostApi ..> CommentView : trả danh sách và kết quả sửa
    PostApi ..> CommentAuthorReviewView : trả dữ liệu xem lại
```

[![Biểu đồ lớp phía client — M04 bình luận và trả lời bình luận](diagrams/M04-comment-report-client-classes.svg)](diagrams/M04-comment-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng** (tầng điểm vào gồm `Controller` cho HTTP và `Job` cho tác vụ định kỳ):

- **Tầng điểm vào (`Controller` & `Job`):**
  - `CommentController` (`/api/v1/posts/{id}/comments`): tiếp nhận yêu cầu đọc luồng bình luận hai cấp `list(postId, sort, cursor)`.
  - `ContentWorkflowController` (`/api/v1/posts/{id}/comments`, `/api/v1/comments/{id}`): tiếp nhận các lệnh ghi liên module (`createComment`, `editComment`, `deleteComment`) và đường đọc xem lại của tác giả (`getCommentForReview`).
  - `CommentScanJob` (`@Scheduled(fixedDelay = 30_000)`): tác vụ nền không gắn `@Transactional`, gọi `CommentScanService` quét AI ngoài giao dịch rồi áp kết quả qua `ContentWorkflowService` và đẩy SSE sau commit.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ContentWorkflowService` / `ContentWorkflowServiceImpl`: điều phối giao dịch liên module (`createComment`, `editComment`, `deleteComment`, `getCommentForAuthorReview`, `applyCommentScan`), kết nối `CommentService`, `MentionService`, `NotificationService`, `PointsService`, `AiFindingsService`, `CommentReviewContextService` và `SseService`.
  - `CommentService` / `CommentServiceImpl`: nghiệp vụ lõi của module `post` cho đọc luồng 2 cấp (`list`), tạo gốc/trả lời (`create`), sửa (`edit`) và xóa mềm (`delete`).
  - `CommentScanService` / `CommentScanServiceImpl`: chọn các luồng vượt ngưỡng tốc độ trả lời (`pickThreads`) và gọi `AiService` ngoài giao dịch (`callAi`).
  - `GroupPostPolicy` / `GroupPostPolicyImpl`: cổng đảo chiều (`post` → `group`) kiểm quyền xem, bình luận và sửa/xóa bình luận của mình trong bài nhóm mà không vi phạm ranh giới tầng `ARCH-001` §5.2.
  - Các dịch vụ cộng tác xuyên module: `UserQueryService` (ẩn danh tác giả `DEACTIVATED`/`DELETED`, kiểm mức cảnh cáo `HEAVY`), `MentionService`, `NotificationService`, `PointsService`, `AiService`, `AiFindingsService`, `CommentReviewContextService` và `SseService`.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `CommentRepository`: phân trang gốc (`findRootPageByTop`, `findRootPageByPublishedAt`), tải trả lời cấp 2, khóa bi quan (`findByIdForUpdate`), đếm bình luận hiển thị và truy vấn luồng nóng chưa quét AI.
  - `PostRepository` và `UpvoteRepository`: đọc thông tin bài viết cha và thống kê upvote theo lô cho danh sách bình luận.
- **Tầng thực thể (`Entities`):**
  - `Comment` (sở hữu bất biến hai cấp `createRoot`/`createReply`, sửa không lịch sử `edit`, xóa mềm giữ `content` `markDeleted`, đánh dấu quét AI `markScanned`/`hideByAi`) và `Post`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class CommentController {
            -commentService: CommentService
            +list(postId: long, sort: CommentSort, cursor: String) CursorPage~CommentView~
        }

        class ContentWorkflowController {
            -workflowService: ContentWorkflowService
            +createComment(postId: long, req: CreateCommentRequest) CommentCreatedResponse
            +editComment(commentId: long, req: EditCommentRequest) CommentView
            +deleteComment(commentId: long) CommentDeletedResponse
            +getCommentForReview(commentId: long) CommentAuthorReviewView
        }
    }

    namespace Job {
        class CommentScanJob {
            -aiService: AiService
            -commentScanService: CommentScanService
            -workflowService: ContentWorkflowService
            -sseService: SseService
            +runOnce() void
        }
    }

    namespace Service {
        class ContentWorkflowService {
            <<interface>>
            +createComment(authorId: long, postId: long, req: CreateCommentRequest) CommentCreatedResponse
            +editComment(authorId: long, commentId: long, content: String) CommentView
            +deleteComment(authorId: long, commentId: long) CommentDeletedResponse
            +getCommentForAuthorReview(viewerId: long, commentId: long) CommentAuthorReviewView
            +applyCommentScan(candidate: CommentScanCandidate, call: ScanCall) CommentScanApplied
        }

        class ContentWorkflowServiceImpl {
            -commentService: CommentService
            -mentionService: MentionService
            -notificationService: NotificationService
            -pointsService: PointsService
            -aiFindingsService: AiFindingsService
            -reviewContextService: CommentReviewContextService
            -sseService: SseService
            +createComment(authorId: long, postId: long, req: CreateCommentRequest) CommentCreatedResponse
            +editComment(authorId: long, commentId: long, content: String) CommentView
            +deleteComment(authorId: long, commentId: long) CommentDeletedResponse
            +getCommentForAuthorReview(viewerId: long, commentId: long) CommentAuthorReviewView
            +applyCommentScan(candidate: CommentScanCandidate, call: ScanCall) CommentScanApplied
        }

        class CommentService {
            <<interface>>
            +list(postId: long, sort: CommentSort, viewerId: Long, cursor: String) CursorPage~CommentView~
            +create(authorId: long, postId: long, replyToCommentId: Long, content: String) CommentCreated
            +edit(authorId: long, commentId: long, content: String) CommentEdited
            +delete(authorId: long, commentId: long) CommentDeleted
        }

        class CommentServiceImpl {
            -commentRepository: CommentRepository
            -postRepository: PostRepository
            -upvoteRepository: UpvoteRepository
            -groupPostPolicy: GroupPostPolicy
            -userQueryService: UserQueryService
            +list(postId: long, sort: CommentSort, viewerId: Long, cursor: String) CursorPage~CommentView~
            +create(authorId: long, postId: long, replyToCommentId: Long, content: String) CommentCreated
            +edit(authorId: long, commentId: long, content: String) CommentEdited
            +delete(authorId: long, commentId: long) CommentDeleted
        }

        class CommentScanService {
            <<interface>>
            +pickThreads(batchSize: int) List~CommentScanCandidate~
            +callAi(candidate: CommentScanCandidate) ScanCall
        }

        class CommentScanServiceImpl {
            -commentRepository: CommentRepository
            -userQueryService: UserQueryService
            -aiService: AiService
            +pickThreads(batchSize: int) List~CommentScanCandidate~
            +callAi(candidate: CommentScanCandidate) ScanCall
        }

        class GroupPostPolicy {
            <<interface>>
            +canView(viewerId: Long, groupId: long) boolean
            +canComment(viewerId: Long, groupId: long) boolean
            +canEditOwnContent(userId: long, groupId: long) boolean
        }

        class GroupPostPolicyImpl {
            +canView(viewerId: Long, groupId: long) boolean
            +canComment(viewerId: Long, groupId: long) boolean
            +canEditOwnContent(userId: long, groupId: long) boolean
        }

        class UserQueryService {
            <<interface>>
            +findSummaries(userIds: Collection~Long~) Map~Long, UserSummary~
            +publicAuthor(summary: UserSummary, viewer: Viewer) PublicAuthor
            +getRestriction(userId: long) UserRestriction
        }

        class MentionService {
            <<interface>>
            +sync(kind: ContentKind, contentId: long, actorId: long, contentJson: String) Set~Long~
        }

        class NotificationService {
            <<interface>>
            +notify(recipientId: long, type: NotificationEventType, refs: NotificationRefs) Optional~NotificationPush~
        }

        class PointsService {
            <<interface>>
            +deductForContent(kind: ContentKind, contentId: long, authorId: long) void
        }

        class AiService {
            <<interface>>
            +isAvailable(feature: AiFeature) boolean
            +scan(input: ScanInput, subject: AiSubject) ModerationResult
        }

        class AiFindingsService {
            <<interface>>
            +apply(finding: ScanFinding) FindingApplied
        }

        class CommentReviewContextService {
            <<interface>>
            +findAuthorReviewContext(authorId: long, commentId: long) Optional~ModerationReviewContext~
        }

        class SseService {
            <<interface>>
            +send(userId: long, msg: SseMessage) void
        }
    }

    namespace Repository {
        class CommentRepository {
            <<interface>>
            +findById(id: long) Optional~Comment~
            +findByIdForUpdate(id: long) Optional~Comment~
            +findRootPageByTop(postId: long, cursor: CursorPosition, limit: int) List~CommentRootRow~
            +findRootPageByPublishedAt(postId: long, desc: boolean, cursor: CursorPosition, limit: int) List~CommentRootRow~
            +findVisibleRepliesByParentIds(parentIds: Collection~Long~) List~Comment~
            +countVisibleByPostId(postId: long) int
            +countVisibleRepliesByParentId(parentId: long) int
            +findHotThreadRootIds(since: Instant, threshold: int, limit: int) List~Long~
            +findUnscannedInThreads(rootIds: Collection~Long~) List~Comment~
        }

        class PostRepository {
            <<interface>>
            +findById(id: long) Optional~Post~
        }

        class UpvoteRepository {
            <<interface>>
            +countByCommentIdIn(commentIds: Collection~Long~) Map~Long, Integer~
            +findUpvotedCommentIds(voterId: long, commentIds: Collection~Long~) Set~Long~
        }
    }

    namespace Entities {
        class Post {
            -id: Long
            -authorId: Long
            -groupId: Long
            -title: String
            -publishState: PublishState
            -modState: ModState
            -lockLevel: LockLevel
            +isPubliclyVisible() boolean
        }

        class Comment {
            -id: Long
            -post: Post
            -authorId: Long
            -parentComment: Comment
            -repliedTo: Comment
            -content: String
            -publishedAt: Instant
            -editedAt: Instant
            -modState: CommentModState
            -deletedAt: Instant
            -scannedAt: Instant
            -pointsDeducted: boolean
            +createRoot(post: Post, authorId: long, content: String, now: Instant) Comment
            +createReply(post: Post, authorId: long, root: Comment, target: Comment, content: String, now: Instant) Comment
            +edit(newContent: String, now: Instant) void
            +markDeleted(now: Instant) void
            +markScanned(now: Instant) void
            +hideByAi(now: Instant) void
            +isVisible() boolean
        }
    }

    CommentController --> CommentService : đọc luồng bình luận
    ContentWorkflowController --> ContentWorkflowService : điều phối ghi và xem lại
    CommentScanJob --> AiService : kiểm công tắc AI
    CommentScanJob --> CommentScanService : chọn luồng và gọi AI
    CommentScanJob --> ContentWorkflowService : áp kết quả quét
    CommentScanJob --> SseService : đẩy thông báo sau commit
    ContentWorkflowService <|.. ContentWorkflowServiceImpl
    CommentService <|.. CommentServiceImpl
    CommentScanService <|.. CommentScanServiceImpl
    GroupPostPolicy <|.. GroupPostPolicyImpl
    ContentWorkflowServiceImpl --> CommentService : nghiệp vụ bình luận
    ContentWorkflowServiceImpl --> CommentRepository : khóa và tải bình luận
    ContentWorkflowServiceImpl --> MentionService : đồng bộ mention
    ContentWorkflowServiceImpl --> NotificationService : lưu thông báo
    ContentWorkflowServiceImpl --> PointsService : trừ điểm khi xóa hoặc ẩn
    ContentWorkflowServiceImpl --> AiFindingsService : áp phát hiện AI
    ContentWorkflowServiceImpl --> CommentReviewContextService : kiểm ngữ cảnh xem lại
    ContentWorkflowServiceImpl --> SseService : đẩy realtime sau commit
    CommentServiceImpl --> CommentRepository : truy vấn và khóa bình luận
    CommentServiceImpl --> PostRepository : đọc bài viết cha
    CommentServiceImpl --> UpvoteRepository : đếm upvote theo lô
    CommentServiceImpl --> GroupPostPolicy : kiểm quyền bài nhóm
    CommentServiceImpl --> UserQueryService : lấy tác giả và hạn chế
    CommentServiceImpl ..> Comment : gọi phương thức miền
    CommentScanServiceImpl --> CommentRepository : tìm luồng nóng chưa quét
    CommentScanServiceImpl --> UserQueryService : loại tác giả ADMIN
    CommentScanServiceImpl --> AiService : gọi chấm điểm OpenAI
    CommentRepository ..> Comment : quản lý
    PostRepository ..> Post : quản lý
    Comment "0..*" --> "1" Post : R-M04-01
    Comment "0..*" --> "0..1" Comment : R-M04-03 parentComment / R-M04-04 repliedTo
```

[![Biểu đồ lớp phía server — M04 bình luận và trả lời bình luận](diagrams/M04-comment-report-server-classes.svg)](diagrams/M04-comment-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Thực thể `Comment` bảo toàn luồng hai cấp (`parentComment` luôn trỏ tới bình luận gốc cấp 1, `repliedTo` trỏ đích cụ thể để dựng trích dẫn 1 dòng lúc đọc), xóa mềm giữ nguyên `content` (`FR-M04-05.07`), sửa không lưu lịch sử và không quét AI đồng bộ (`FR-M04-02`, `FR-M04-04`), còn `isScannedCurrent` là thuộc tính dẫn xuất từ `scannedAt` và `editedAt` (`DB-M04` §5.1).
- **Đề xuất thiết kế đã ghi nhận:** Chuyển đường `GET /api/v1/comments/{id}` (`SCR-M04-02`) sang `ContentWorkflowController` → `ContentWorkflowService.getCommentForAuthorReview` kèm `CommentReviewContextService` để kiểm chéo ngữ cảnh thông báo/khiếu nại mà không phá vỡ ranh giới tầng `ARCH-001` §5.2; bổ sung cấu trúc phản hồi `CommentCreatedResponse` và `CommentDeletedResponse` để FE cập nhật số đếm và dấu thay thế tức thì.
- **Phụ thuộc DB/CD còn chờ áp dụng:** Bảng `comments` (`DB-M04` v1.0) cần bổ sung chỉ mục cho phân trang và truy vấn cửa sổ trượt 30 giây của `CommentScanJob`; ngưỡng tốc độ `TBD-M08-04` tạm dùng hằng có tên `10 trả lời / 5 phút`; sửa bảng tiêu đề `CD-M04.md` và bỏ cụm *"đếm tốc độ"* còn sót ở `ARCH-001` §5.11 dòng 837 (chi tiết xem [`detail.md` §4.3](detail.md#43-xung-đột-scarch-và-phụ-thuộc-mở)).

### 5.4.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.4.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ/rollback). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, cơ chế thử lại `401 TOKEN_EXPIRED`, các nhánh ngoại lệ (`400`/`401`/`403`/`404`/`409`/`500`, rollback sau mutation, kiểm tra stale và lỗi OpenAI của `CommentScanJob`) cùng ma trận kiểm chứng `SC-M04-001`..`006` và `IMP-01`..`08` được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Trình bày luồng chuẩn phía trình duyệt qua các màn hình `SCR-M04-01` (`/p/:id`) và `SCR-M04-02` (`/c/:id`): đọc và đổi sắp xếp luồng hai cấp, viết bình luận gốc hoặc trả lời, sửa inline, xóa trực tiếp và mở trang xem lại chỉ đọc của tác giả.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant Page as PostDetailPage
    participant Sec as CommentSection
    participant Comp as CommentComposer
    participant Rev as CommentReviewPage
    participant Api as PostApi
    participant H as SharedApi
    participant S as Server

    Note over U,S: 1. Đọc và sắp xếp luồng bình luận hai cấp (SC-M04-001)
    U->>Page: Mở /p/:id hoặc đổi sắp xếp (Top / Mới nhất / Cũ nhất)
    Page->>Sec: Truyền postId, commentCount, lockLevel, commentPermission
    Sec->>Api: getComments(postId, sort, cursor)
    Api->>H: apiFetch('/posts/' + postId + '/comments', GET, sort, cursor)
    H->>S: GET /api/v1/posts/{id}/comments?sort=&cursor=
    S-->>H: 200 OK CursorPage(CommentView)
    H-->>Api: CursorPage(CommentView)
    Api-->>Sec: data(items, nextCursor)
    Note over Sec: Render luồng 2 cấp, trích dẫn 1 dòng và dấu [Bình luận đã bị xóa]

    Note over U,S: 2. Viết bình luận gốc hoặc Trả lời hai cấp (SC-M04-002, SC-M04-003)
    U->>Sec: Nhập ở ô gốc hoặc bấm Trả lời trên bình luận bình thường
    Sec->>Comp: Mở CommentComposer(mode="comment" hoặc "reply", replyTo)
    U->>Comp: Soạn nội dung (7 định dạng, <= 1.000 từ) và bấm Gửi
    Comp->>Sec: onSubmit(contentJson)
    Sec->>Api: createComment(postId, replyToCommentId, contentJson)
    Api->>H: apiFetch('/posts/' + postId + '/comments', POST, body)
    H->>S: POST /api/v1/posts/{id}/comments
    S-->>H: 201 Created CommentCreatedResponse(comment, commentCount)
    H-->>Api: CommentCreatedResponse
    Api-->>Sec: onSuccess(comment, commentCount)
    Sec->>Comp: Xóa rỗng contentJson, đóng replyingTo và làm mới luồng

    Note over U,S: 3. Sửa inline và Xóa trực tiếp bình luận của mình (SC-M04-004, SC-M04-005)
    U->>Sec: Mở menu "..." chọn Sửa bình luận, sửa chữ và bấm Lưu
    Sec->>Comp: Chuyển mục sang mode="edit" và nhận onSubmit(newContent)
    Comp->>Api: editComment(commentId, newContent)
    Api->>H: apiFetch('/comments/' + commentId, PATCH, body)
    H->>S: PATCH /api/v1/comments/{id}
    S-->>H: 200 OK CommentView(edited=true, editedAt)
    H-->>Api: CommentView
    Api-->>Sec: onSuccess(CommentView) — đóng mode="edit", hiện nhãn (đã chỉnh sửa)

    U->>Sec: Mở menu "..." chọn Xóa bình luận (không hộp thoại xác nhận)
    Sec->>Api: deleteComment(commentId)
    Api->>H: apiFetch('/comments/' + commentId, DELETE)
    H->>S: DELETE /api/v1/comments/{id}
    S-->>H: 200 OK CommentDeletedResponse(retainedAsPlaceholder, commentCount)
    H-->>Api: CommentDeletedResponse
    Api-->>Sec: onSuccess(...) — cập nhật dấu [Bình luận đã bị xóa] hoặc gỡ mục, giảm số đếm

    Note over U,S: 4. Tác giả xem lại chỉ đọc bình luận đã bị xử lý (SC-M04-006)
    U->>Rev: Mở /c/:id từ thông báo xử lý hoặc trang khiếu nại
    Rev->>Api: getCommentForReview(commentId)
    Api->>H: apiFetch('/comments/' + commentId, GET)
    H->>S: GET /api/v1/comments/{id}
    S-->>H: 200 OK CommentAuthorReviewView
    H-->>Api: CommentAuthorReviewView
    Api-->>Rev: data — hiển thị màn hình chỉ đọc SCR-M04-02 (ẩn người báo cáo)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M04 bình luận và trả lời bình luận](diagrams/M04-comment-report-client-sequence.svg)](diagrams/M04-comment-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang chi tiết bài viết hoặc đổi sắp xếp:** Người dùng truy cập `/p/:id` trên `PostDetailPage` (mặc định `sort = TOP`) hoặc chuyển tiêu chí sắp xếp sang `Mới nhất` / `Cũ nhất`.
2. **Truyền ngữ cảnh bài viết xuống khu bình luận:** `PostDetailPage` cung cấp `postId`, `commentCount`, `lockLevel` và `commentPermission` cho `CommentSection` để dựng đúng thanh tiêu đề, ô soạn và danh sách thảo luận.
3. **Yêu cầu tải luồng bình luận hai cấp:** `CommentSection` gọi `PostApi.getComments(postId, sort, cursor)` để nạp trang bình luận gốc kèm các trả lời cấp 2.
4. **Ủy thác lớp gọi HTTP dùng chung:** `PostApi` chuyển lời gọi `GET /posts/{id}/comments` kèm `sort` và `cursor` xuống `SharedApi.apiFetch`.
5. **Gửi request đọc danh sách lên máy chủ:** `SharedApi` gắn header xác thực (nếu đã đăng nhập) và gửi `GET /api/v1/posts/{id}/comments?sort=&cursor=` tới `Server`.
6. **Nhận phản hồi luồng bình luận:** `Server` trả `200 OK` kèm JSON `CursorPage(CommentView)` chứa danh sách gốc (kèm mảng `replies`, cờ `placeholder`, thông tin `repliedTo`) và `nextCursor`.
7. **Giải mã dữ liệu `CursorPage(CommentView)`:** `SharedApi` chuyển JSON thành cấu trúc `CursorPage(CommentView)` trả về cho `PostApi`.
8. **Hiển thị luồng bình luận hai cấp:** `PostApi` lưu cache và trả `data(items, nextCursor)` cho `CommentSection` để render danh sách gốc/trả lời, dòng trích dẫn 1 dòng và dấu `[Bình luận đã bị xóa]` khi gốc đã xóa/ẩn còn trả lời bình thường.
9. **Khởi tạo viết bình luận gốc hoặc trả lời:** Người dùng chọn ô soạn bình luận gốc đầu khu vực, hoặc bấm nút **Trả lời** trên một bình luận gốc hay trả lời đang hiển thị bình thường.
10. **Mở trình soạn tối giản:** `CommentSection` kích hoạt `CommentComposer` ở `mode="comment"` (bình luận gốc) hoặc `mode="reply"` kèm ngữ cảnh `replyTo` chứa thông tin đích trả lời.
11. **Soạn văn bản hợp lệ và bấm Gửi:** Người dùng nhập nội dung trong 7 định dạng `BR-M04-01` (bộ đếm xác nhận `≤ 1.000` từ, không tính dòng trích dẫn tự động) rồi bấm **Gửi**.
12. **Chuyển dữ liệu soạn lên khu bình luận:** `CommentComposer` gọi `onSubmit(contentJson)` đưa tài liệu Tiptap JSON lên `CommentSection`.
13. **Gọi hàm nghiệp vụ tạo bình luận:** `CommentSection` gọi `PostApi.createComment(postId, replyToCommentId, contentJson)` (với `replyToCommentId = null` khi là bình luận gốc).
14. **Chuẩn bị lệnh `POST`:** `PostApi` chuyển xuống `SharedApi.apiFetch` với phương thức `POST` và body `{ replyToCommentId, content }`.
15. **Gửi lệnh tạo bình luận sang máy chủ:** `SharedApi` gửi `POST /api/v1/posts/{id}/comments` tới `Server`.
16. **Nhận bình luận vừa tạo:** `Server` lưu bình luận mới ở trạng thái `NORMAL` (không quét AI đồng bộ) và trả `201 Created` kèm `CommentCreatedResponse(comment, commentCount)`.
17. **Giải mã `CommentCreatedResponse`:** `SharedApi` giải mã JSON trả về cho `PostApi`.
18. **Báo hoàn tất tạo bình luận:** `PostApi` chuyển `comment` và `commentCount` mới cho `CommentSection` để cập nhật cache danh sách và số bình luận.
19. **Dọn trình soạn và hiển thị ngay bình luận mới:** `CommentSection` yêu cầu `CommentComposer` xóa rỗng `contentJson`, đóng `replyingTo` và hiển thị ngay bình luận vừa đăng ở trạng thái bình thường.
20. **Chọn sửa bình luận của mình:** Tác giả mở menu `...` trên chính bình luận của mình, chọn **Sửa bình luận**, chỉnh sửa nội dung hợp lệ (`≤ 1.000` từ) rồi bấm **Lưu**.
21. **Chuyển chế độ sửa inline và lấy nội dung mới:** `CommentSection` mở `CommentComposer` ở `mode="edit"` nạp sẵn nội dung cũ và nhận `newContent` khi người dùng xác nhận lưu.
22. **Gọi API cập nhật bình luận:** `CommentComposer` gọi `PostApi.editComment(commentId, newContent)`.
23. **Chuẩn bị lệnh `PATCH`:** `PostApi` chuyển yêu cầu `PATCH /comments/{id}` kèm body `{ content }` xuống `SharedApi.apiFetch`.
24. **Gửi lệnh sửa lên máy chủ:** `SharedApi` phát `PATCH /api/v1/comments/{id}` tới `Server`.
25. **Nhận kết quả cập nhật:** `Server` ghi `content` mới và `editedAt` (giữ nguyên `publishedAt` và `modState`) rồi trả `200 OK` kèm `CommentView(edited=true, editedAt)`.
26. **Giải mã `CommentView` đã cập nhật:** `SharedApi` trả đối tượng `CommentView` mới về `PostApi`.
27. **Cập nhật giao diện sau sửa:** `PostApi` báo thành công về `CommentSection` để đóng `mode="edit"`, hiển thị ngay nội dung mới kèm nhãn `(đã chỉnh sửa)` và cập nhật trích dẫn liên quan.
28. **Chọn xóa trực tiếp bình luận của mình:** Tác giả mở menu `...` trên chính bình luận của mình và bấm **Xóa bình luận** — thực thi ngay mà không mở hộp thoại xác nhận.
29. **Gọi API xóa mềm bình luận:** `CommentSection` gọi `PostApi.deleteComment(commentId)`.
30. **Chuẩn bị lệnh `DELETE`:** `PostApi` gọi `SharedApi.apiFetch('/comments/' + commentId, DELETE)`.
31. **Gửi lệnh xóa mềm sang máy chủ:** `SharedApi` phát `DELETE /api/v1/comments/{id}` tới `Server`.
32. **Nhận kết quả xóa mềm:** `Server` đặt `deletedAt`, giữ nguyên `content`, trừ điểm upvote một lần và trả `200 OK` kèm `CommentDeletedResponse(retainedAsPlaceholder, commentCount)`.
33. **Giải mã `CommentDeletedResponse`:** `SharedApi` chuyển JSON phản hồi về `PostApi`.
34. **Cập nhật luồng sau xóa:** `PostApi` báo về `CommentSection` để đổi bình luận gốc còn trả lời sang dấu `[Bình luận đã bị xóa]` (hoặc gỡ khỏi luồng nếu không còn trả lời sống), cập nhật trích dẫn thành `"trả lời [bình luận đã bị xóa]"` và giảm `commentCount`.
35. **Mở đường dẫn xem lại chỉ đọc:** Tác giả mở `/c/:id` trên `CommentReviewPage` từ thông báo xử lý hoặc từ trang khiếu nại cảnh cáo/ban.
36. **Yêu cầu dữ liệu xem lại chỉ đọc:** `CommentReviewPage` gọi `PostApi.getCommentForReview(commentId)`.
37. **Chuẩn bị lệnh `GET /comments/{id}`:** `PostApi` chuyển yêu cầu xuống `SharedApi.apiFetch`.
38. **Gửi yêu cầu xem lại lên máy chủ:** `SharedApi` gửi `GET /api/v1/comments/{id}` tới `Server`.
39. **Nhận dữ liệu xem lại chỉ đọc:** `Server` xác nhận đúng tác giả cùng ngữ cảnh hợp lệ và trả `200 OK` kèm `CommentAuthorReviewView` (không chứa dữ liệu người báo cáo).
40. **Giải mã `CommentAuthorReviewView`:** `SharedApi` chuyển JSON phản hồi về `PostApi`.
41. **Hiển thị màn hình `SCR-M04-02`:** `PostApi` trả dữ liệu cho `CommentReviewPage` để hiển thị nội dung gốc đã lưu, nhãn `Bị ẩn`/`Đã xóa` và lý do xử lý được phép ở chế độ chỉ đọc.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Đọc luồng bình luận hai cấp (`GET /api/v1/posts/{id}/comments`)

Trình bày luồng chuẩn đọc danh sách bình luận hai cấp (sau khi request đã qua cổng bảo mật chung): tải `Post`, kiểm quyền xem (gồm `GroupPostPolicyImpl` nếu bài thuộc nhóm), truy vấn phân trang bình luận gốc, tải theo lô trả lời cấp 2, đích trích dẫn, số liệu upvote và thông tin tác giả công khai để lắp `CursorPage<CommentView>`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as CommentController
    participant S as CommentServiceImpl
    participant PR as PostRepository
    participant GP as GroupPostPolicyImpl
    participant CR as CommentRepository
    participant UR as UpvoteRepository
    participant UQ as UserQueryService

    HTTP->>C: GET /api/v1/posts/{postId}/comments?sort=&cursor=
    C->>S: list(postId, sort, viewerIdOrNull, cursor)
    Note over S: Mở @Transactional(readOnly = true)
    S->>PR: findById(postId)
    PR-->>S: Post (entity managed)
    S->>GP: canView(viewerId, post.groupId) (nếu bài thuộc nhóm)
    GP-->>S: true
    S->>CR: findRootPageByTop hoặc findRootPageByPublishedAt(postId, cursor, size + 1)
    CR-->>S: Danh sách gốc (bình thường hoặc gốc xóa/ẩn còn trả lời sống)
    S->>CR: findVisibleRepliesByParentIds(rootIds) và findAllById(repliedToIds)
    CR-->>S: Danh sách trả lời cấp 2 (cũ→mới) và bình luận đích trích dẫn
    S->>UR: countByCommentIdIn(allIds) và findUpvotedCommentIds(viewerId, allIds)
    UR-->>S: Bản đồ upvoteCount và tập upvotedByMe
    S->>UQ: findSummaries(authorIds) và publicAuthor(summary, viewer)
    UQ-->>S: Map(authorId -> PublicAuthor)
    S->>S: Lắp CommentView (dấu gốc placeholder, trích 1 dòng hoặc "trả lời [bình luận đã bị xóa]")
    S-->>C: CursorPage(CommentView)
    C-->>HTTP: 200 OK CursorPage(CommentView)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — đọc luồng bình luận hai cấp](diagrams/M04-comment-report-server-list-sequence.svg)](diagrams/M04-comment-report-server-list-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc bình luận:** `Client` gửi `GET /api/v1/posts/{postId}/comments?sort=&cursor=` tới `CommentController` (đã vượt qua bộ lọc bảo mật chung; Guest không có JWT vẫn đọc được bài công khai).
2. **Gọi dịch vụ đọc luồng hai cấp:** `CommentController` truyền `postId`, `sort` (`TOP` / `NEWEST` / `OLDEST`), `viewerIdOrNull` và `cursor` xuống `CommentServiceImpl.list(...)`; proxy Spring mở giao dịch chỉ đọc `@Transactional(readOnly = true)`.
3. **Tải thông tin bài viết cha:** `CommentServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra bài viết tồn tại và lấy ngữ cảnh hiển thị cùng `groupId`.
4. **Nhận thực thể `Post` managed:** `PostRepository` trả về `Post` đã được Hibernate ORM hydrate sẵn trạng thái công khai và nhóm.
5. **Kiểm tra quyền xem bài trong nhóm:** Nếu bài thuộc nhóm (`post.groupId != null`), `CommentServiceImpl` gọi cổng đảo chiều `GroupPostPolicyImpl.canView(viewerId, post.groupId)` để xác nhận quyền xem.
6. **Xác nhận được phép xem bài:** `GroupPostPolicyImpl` trả `true`.
7. **Truy vấn một trang bình luận gốc:** `CommentServiceImpl` gọi `CommentRepository.findRootPageByTop` (theo `upvoteCount DESC, publishedAt ASC, id ASC`) hoặc `findRootPageByPublishedAt` (`Mới nhất` / `Cũ nhất`) lấy `size + 1` dòng để xác định `nextCursor`.
8. **Nhận danh sách bình luận gốc hợp lệ:** `CommentRepository` trả các bình luận gốc còn hiển thị bình thường cùng các gốc đã xóa/ẩn nhưng vẫn tồn tại ít nhất một trả lời bình thường (sẽ dựng thành dấu `[Bình luận đã bị xóa]`).
9. **Tải theo lô trả lời cấp 2 và đích trích dẫn:** `CommentServiceImpl` gọi một truy vấn `findVisibleRepliesByParentIds(rootIds)` (sắp cũ→mới theo `publishedAt ASC, id ASC`) và `findAllById(repliedToIds)` nhằm tránh truy vấn N+1.
10. **Nhận danh sách trả lời và mục đích:** `CommentRepository` trả toàn bộ trả lời bình thường thuộc trang gốc hiện tại cùng các bình luận đích cần thiết để dựng dòng trích dẫn 1 dòng lúc đọc.
11. **Truy vấn thống kê upvote theo lô:** `CommentServiceImpl` gọi `UpvoteRepository.countByCommentIdIn(allIds)` và `findUpvotedCommentIds(viewerId, allIds)` (khi đã đăng nhập).
12. **Nhận số lượt upvote và trạng thái đã upvote:** `UpvoteRepository` trả bản đồ `commentId → upvoteCount` và tập ID bình luận mà người xem hiện tại đã upvote.
13. **Tải và chuẩn hóa thông tin tác giả công khai:** `CommentServiceImpl` gom `authorIds` gọi `UserQueryService.findSummaries(authorIds)` và `publicAuthor(summary, viewer)` để ẩn danh hóa đồng nhất các tài khoản `DEACTIVATED` hoặc `DELETED`.
14. **Nhận bản đồ tác giả công khai:** `UserQueryService` trả `Map(authorId → PublicAuthor)` gồm `displayName`, `avatarUrl` và cờ `profileLinkable`.
15. **Lắp ghép cấu trúc `CommentView` hai cấp:** `CommentServiceImpl` ghép từng bình luận gốc (đặt `placeholder = true`, `content = null` nếu gốc đã xóa/ẩn) với mảng `replies`, dựng `ReplyQuoteView` 1 dòng từ nội dung hiện tại của đích (hoặc `deleted = true` cho `"trả lời [bình luận đã bị xóa]"`), và cắt trang theo `size` kèm `nextCursor`.
16. **Trả trang dữ liệu về controller:** Giao dịch chỉ đọc đóng lại; `CommentServiceImpl` trả `CursorPage(CommentView)` cho `CommentController`.
17. **Phản hồi thành công:** `CommentController` trả `200 OK` kèm JSON `CursorPage(CommentView)` về cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Tạo bình luận gốc và trả lời hai cấp (`POST /api/v1/posts/{id}/comments`)

Trình bày luồng chuẩn tạo bình luận gốc hoặc trả lời cấp 2: `ContentWorkflowServiceImpl` mở một giao dịch `TransactionTemplate` duy nhất bao trùm `CommentServiceImpl.create`, `MentionService.sync` và `NotificationService.notify` (không gọi AI đồng bộ), rồi chỉ đẩy `SseService.send` sau khi giao dịch đã commit.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ContentWorkflowController
    participant W as ContentWorkflowServiceImpl
    participant S as CommentServiceImpl
    participant PR as PostRepository
    participant UQ as UserQueryService
    participant GP as GroupPostPolicyImpl
    participant CR as CommentRepository
    participant E as Comment
    participant MS as MentionService
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/posts/{postId}/comments ({ replyToCommentId, content })
    C->>W: createComment(authorId, postId, req)
    Note over W: Mở TransactionTemplate.execute(...) để ghi DB nguyên tử
    W->>S: create(authorId, postId, req.replyToCommentId, req.content)
    S->>PR: findById(postId)
    PR-->>S: Post (entity managed, lockLevel = NONE)
    S->>UQ: getRestriction(authorId)
    UQ-->>S: UserRestriction(canComment = true)
    S->>GP: canComment(authorId, post.groupId) (nếu bài thuộc nhóm)
    GP-->>S: true
    S->>CR: findById(replyToCommentId) (khi là trả lời để lấy đích và gốc cấp 1)
    CR-->>S: target Comment (nếu trả lời)
    S->>S: Trích plainText xác nhận không rỗng và <= 1.000 từ
    S->>E: Comment.createRoot(...) hoặc Comment.createReply(post, authorId, root, target, content, now)
    E-->>S: Comment mới (modState = NORMAL, scannedAt = null)
    S->>CR: save(comment) (không gọi AI đồng bộ)
    CR-->>S: Comment đã lưu với id mới
    S-->>W: CommentCreated(comment, post, targetAuthorId)
    W->>MS: sync(COMMENT, comment.id, authorId, content)
    MS-->>W: newMentionIds
    W->>NS: notify(...) (NEW_COMMENT, REPLY theo mute và MENTION cho newMentionIds)
    NS-->>W: List(NotificationPush)
    W->>CR: countVisibleByPostId(postId)
    CR-->>W: commentCount mới (commit giao dịch nguyên tử)
    W->>SSE: send(recipientId, notification.created & notification.unread-count) (sau commit)
    W-->>C: CommentCreatedResponse(commentView, commentCount)
    C-->>HTTP: 201 Created CommentCreatedResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tạo bình luận gốc và trả lời hai cấp](diagrams/M04-comment-report-server-create-sequence.svg)](diagrams/M04-comment-report-server-create-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh tạo bình luận:** `Client` gửi `POST /api/v1/posts/{postId}/comments` kèm JSON `{ replyToCommentId, content }` tới `ContentWorkflowController` (đã qua bộ lọc bảo mật chung xác thực phiên đăng nhập).
2. **Ủy thác điều phối ghi liên module:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.createComment(authorId, postId, req)`; phương thức bao ngoài không đặt `@Transactional` để đẩy SSE tách biệt sau khi commit.
3. **Bắt đầu giao dịch nguyên tử và gọi `CommentServiceImpl.create`:** Trong callback `TransactionTemplate.execute(...)`, `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.create(authorId, postId, req.replyToCommentId, req.content)`.
4. **Tải bài viết đích:** `CommentServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra trạng thái hiển thị và khóa bình luận của bài.
5. **Nhận thực thể `Post` hợp lệ:** `PostRepository` trả về `Post` đang hiển thị công khai và ở trạng thái mở (`lockLevel = NONE`).
6. **Kiểm tra trạng thái hạn chế của tác giả:** `CommentServiceImpl` gọi `UserQueryService.getRestriction(authorId)` để xác nhận tài khoản không đang ở mức cảnh cáo `HEAVY`.
7. **Xác nhận tài khoản được bình luận:** `UserQueryService` trả `UserRestriction(canComment = true)`.
8. **Kiểm tra quyền bình luận trong nhóm:** Nếu bài thuộc nhóm (`post.groupId != null`), `CommentServiceImpl` gọi `GroupPostPolicyImpl.canComment(authorId, post.groupId)`.
9. **Xác nhận đủ quyền nhóm:** `GroupPostPolicyImpl` trả `true`.
10. **Nạp bình luận đích khi là trả lời cấp 2:** Nếu `replyToCommentId != null`, `CommentServiceImpl` gọi `CommentRepository.findById(replyToCommentId)` để xác nhận đích thuộc cùng bài viết, đang hiển thị và xác định bình luận gốc cấp 1 (`root = target.parentComment == null ? target : target.parentComment`).
11. **Nhận bình luận đích `target`:** `CommentRepository` trả về `target Comment` (với bình luận gốc, hai bước 10–11 được bỏ qua).
12. **Kiểm tra độ dài nội dung phía máy chủ:** `CommentServiceImpl` trích văn bản thuần từ Tiptap JSON, xác nhận không rỗng và không vượt quá 1.000 từ (chỉ đếm phần người dùng tự gõ).
13. **Khởi tạo thực thể `Comment` bằng factory miền:** `CommentServiceImpl` gọi `Comment.createRoot(post, authorId, content, now)` (cho bình luận gốc) hoặc `Comment.createReply(post, authorId, root, target, content, now)` (bảo đảm luồng dừng ở đúng 2 cấp).
14. **Nhận thực thể `Comment` mới:** `Comment` được tạo với `modState = NORMAL`, `scannedAt = null`, `publishedAt = now` sẵn sàng hiển thị ngay.
15. **Lưu bản ghi `Comment` xuống PostgreSQL:** `CommentServiceImpl` gọi `CommentRepository.save(comment)`; quá trình hoàn toàn **không gọi `AiService` đồng bộ** theo `ARCH-001` §5.5.
16. **Nhận `Comment` đã có khóa chính `id`:** `CommentRepository` trả về thực thể đã lưu kèm `id` sinh mới.
17. **Trả ngữ cảnh bình luận vừa tạo về workflow:** `CommentServiceImpl` trả `CommentCreated(comment, post, targetAuthorId)` cho `ContentWorkflowServiceImpl`.
18. **Đồng bộ danh sách `@mention`:** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `MentionService.sync(COMMENT, comment.id, authorId, content)` để lưu các bản ghi nhắc tên mới.
19. **Nhận danh sách người được nhắc tên mới:** `MentionService` trả tập `newMentionIds`.
20. **Tạo các bản ghi thông báo liên quan:** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` để tạo thông báo `NEW_COMMENT` tới tác giả bài viết và `REPLY` tới tác giả đích (tôn trọng trạng thái tắt tiếng bài viết), đồng thời luôn tạo `MENTION` tới từng ID trong `newMentionIds`.
21. **Nhận danh sách gói đẩy realtime:** `NotificationService` lưu các dòng thông báo và trả `List(NotificationPush)`.
22. **Đếm lại tổng số bình luận hiển thị của bài:** `ContentWorkflowServiceImpl` gọi `CommentRepository.countVisibleByPostId(postId)` để trả về `commentCount` đồng bộ ngay cho client.
23. **Commit giao dịch nguyên tử:** `CommentRepository` trả `commentCount` mới; `TransactionTemplate` flush và commit đồng thời bảng `comments`, `mentions` và `notifications` vào PostgreSQL.
24. **Đẩy sự kiện realtime sau commit:** Ra khỏi giao dịch, `ContentWorkflowServiceImpl` gọi `SseService.send(recipientId, ...)` gửi `notification.created` và `notification.unread-count` tới người nhận đang kết nối.
25. **Trả DTO phản hồi về controller:** `ContentWorkflowServiceImpl` đóng gói `CommentCreatedResponse(commentView, commentCount)` trả về `ContentWorkflowController`.
26. **Phản hồi thành công `201 Created`:** `ContentWorkflowController` trả `201 Created` kèm `CommentCreatedResponse` về `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Sửa, Xóa mềm và Xem lại chỉ đọc (`PATCH` / `DELETE` / `GET /api/v1/comments/{id}`)

Trình bày luồng chuẩn cho ba thao tác vòng đời trên bình luận của chính tác giả: sửa inline (khóa bi quan, cập nhật `editedAt`, đồng bộ `@mention` mới), xóa mềm (khóa bi quan, đặt `deletedAt` giữ nguyên `content`, trừ điểm upvote 1 lần) và xem lại chỉ đọc (`SCR-M04-02`, kiểm ngữ cảnh xử lý và ẩn dữ liệu người báo cáo).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ContentWorkflowController
    participant W as ContentWorkflowServiceImpl
    participant S as CommentServiceImpl
    participant CR as CommentRepository
    participant E as Comment
    participant MS as MentionService
    participant PS as PointsService
    participant NS as NotificationService
    participant RC as CommentReviewContextService
    participant SSE as SseService

    Note over HTTP,SSE: 1. Sửa bình luận của mình — PATCH /api/v1/comments/{id} (SC-M04-004)
    HTTP->>C: PATCH /api/v1/comments/{commentId} ({ content })
    C->>W: editComment(authorId, commentId, req.content)
    W->>S: edit(authorId, commentId, content) (trong TransactionTemplate)
    S->>CR: findByIdForUpdate(commentId)
    CR-->>S: Comment (entity managed, ORM hydrate ngầm)
    S->>E: edit(content, now) (cập nhật editedAt, giữ publishedAt và modState)
    E-->>S: void
    S-->>W: CommentEdited
    W->>MS: sync(COMMENT, commentId, authorId, content)
    MS-->>W: newMentionIds
    W->>NS: notify(recipientId, MENTION, refs) cho các mention mới
    NS-->>W: List(NotificationPush) (flush dirty-checking và commit)
    W->>SSE: send(recipientId, notification.created & notification.unread-count) (sau commit)
    W-->>C: CommentView(edited = true, editedAt)
    C-->>HTTP: 200 OK CommentView

    Note over HTTP,SSE: 2. Xóa mềm bình luận của mình — DELETE /api/v1/comments/{id} (SC-M04-005)
    HTTP->>C: DELETE /api/v1/comments/{commentId}
    C->>W: deleteComment(authorId, commentId)
    W->>S: delete(authorId, commentId) (trong TransactionTemplate)
    S->>CR: findByIdForUpdate(commentId)
    CR-->>S: Comment (entity managed)
    S->>E: markDeleted(now) (đặt deletedAt = now, giữ nguyên content)
    E-->>S: void
    S->>CR: countVisibleRepliesByParentId và countVisibleByPostId
    CR-->>S: Số trả lời còn sống và commentCount mới
    S-->>W: CommentDeleted(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)
    W->>PS: deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)
    PS-->>W: void (flush dirty-checking và commit)
    W-->>C: CommentDeletedResponse
    C-->>HTTP: 200 OK CommentDeletedResponse

    Note over HTTP,SSE: 3. Tác giả xem lại chỉ đọc bình luận đã bị xử lý — GET /api/v1/comments/{id} (SC-M04-006)
    HTTP->>C: GET /api/v1/comments/{commentId}
    C->>W: getCommentForAuthorReview(viewerId, commentId)
    W->>CR: findById(commentId)
    CR-->>W: Comment (chứa nội dung gốc đã lưu)
    W->>RC: findAuthorReviewContext(viewerId, commentId)
    RC-->>W: ModerationReviewContext (mô tả và lý do xử lý được phép)
    W-->>C: CommentAuthorReviewView (chỉ đọc, ẩn dữ liệu người báo cáo)
    C-->>HTTP: 200 OK CommentAuthorReviewView
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — sửa, xóa mềm và xem lại bình luận](diagrams/M04-comment-report-server-manage-sequence.svg)](diagrams/M04-comment-report-server-manage-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu sửa bình luận:** `Client` gửi `PATCH /api/v1/comments/{commentId}` kèm `{ content }` tới `ContentWorkflowController`.
2. **Điều phối lệnh sửa liên module:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.editComment(authorId, commentId, req.content)`.
3. **Ủy thác cập nhật nội dung trong giao dịch:** Trong `TransactionTemplate`, `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.edit(authorId, commentId, content)`.
4. **Khóa bi quan bản ghi bình luận cần sửa:** `CommentServiceImpl` gọi `CommentRepository.findByIdForUpdate(commentId)` (`SELECT ... FOR UPDATE`) để tuần tự hóa với lệnh xóa hoặc tác vụ `CommentScanJob` chạy đồng thời.
5. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Comment` đã được Hibernate ORM hydrate ngầm đầy đủ thuộc tính và xác nhận đúng tác giả, còn hiển thị, bài mở và nội dung `≤ 1.000` từ.
6. **Gọi hàm miền cập nhật nội dung:** `CommentServiceImpl` gọi `comment.edit(content, now)` để gán `content` mới và `editedAt = now`, giữ nguyên `publishedAt` và `modState`, không lưu lịch sử sửa và không quét AI ngay (thuộc tính dẫn xuất `isScannedCurrent` tự động chuyển về `false`).
7. **Hoàn tất thay đổi trên entity managed:** `Comment` hoàn tất gán trường trên bộ nhớ managed (Hibernate dirty-checking sẽ phát câu `UPDATE comments` khi commit).
8. **Trả kết quả sửa về workflow:** `CommentServiceImpl` trả `CommentEdited` về `ContentWorkflowServiceImpl`.
9. **Đồng bộ lại danh sách `@mention`:** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `MentionService.sync(COMMENT, commentId, authorId, content)` để xác định các người dùng mới được nhắc thêm.
10. **Nhận tập `newMentionIds`:** `MentionService` trả danh sách ID người mới được nhắc (không gửi lại thông báo cho người đã được nhắc từ trước).
11. **Gửi thông báo `MENTION` cho người mới:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(recipientId, MENTION, refs)`.
12. **Commit giao dịch sửa bình luận:** `NotificationService` trả `List(NotificationPush)`; `TransactionTemplate` flush cập nhật `Comment`, `Mention` và `Notification` rồi commit nguyên tử.
13. **Đẩy SSE sau commit:** Ra khỏi giao dịch, `ContentWorkflowServiceImpl` gọi `SseService.send(...)` đẩy sự kiện realtime nếu phát sinh thông báo `@mention` mới.
14. **Trả `CommentView` đã cập nhật về controller:** `ContentWorkflowServiceImpl` trả `CommentView(edited = true, editedAt)` cho `ContentWorkflowController`.
15. **Phản hồi thành công `200 OK`:** `ContentWorkflowController` trả `200 OK` kèm `CommentView` về `Client`.
16. **Tiếp nhận yêu cầu xóa mềm bình luận:** `Client` gửi `DELETE /api/v1/comments/{commentId}` tới `ContentWorkflowController`.
17. **Điều phối lệnh xóa mềm liên module:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.deleteComment(authorId, commentId)`.
18. **Ủy thác xóa mềm trong giao dịch:** Trong `TransactionTemplate`, `ContentWorkflowServiceImpl` gọi `CommentServiceImpl.delete(authorId, commentId)`.
19. **Khóa bi quan bản ghi bình luận cần xóa:** `CommentServiceImpl` gọi `CommentRepository.findByIdForUpdate(commentId)` để tránh trừ điểm trùng hoặc xung đột với quét AI.
20. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Comment` đã xác nhận đúng tác giả, chưa xóa và đang `NORMAL` (vẫn cho phép xóa khi bài đang khóa hoặc tác giả ở mức `HEAVY`).
21. **Gọi hàm miền đánh dấu xóa mềm:** `CommentServiceImpl` gọi `comment.markDeleted(now)` để đặt `deletedAt = now` mà **vẫn giữ nguyên `content`** trong DB (`FR-M04-05.07`).
22. **Hoàn tất đánh dấu xóa trên entity managed:** `Comment` ghi nhận `deletedAt` trên bộ nhớ managed.
23. **Tính toán cờ dấu thay thế và tổng số bình luận:** `CommentServiceImpl` gọi `CommentRepository.countVisibleRepliesByParentId` và `countVisibleByPostId`.
24. **Nhận số liệu cập nhật luồng:** `CommentRepository` trả số trả lời bình thường còn lại của gốc (để biết giữ dấu `[Bình luận đã bị xóa]` hay gỡ hẳn) cùng `commentCount` mới của bài.
25. **Trả kết quả xóa về workflow:** `CommentServiceImpl` trả `CommentDeleted(retainedAsPlaceholder, rootPlaceholderRemoved, commentCount)` cho `ContentWorkflowServiceImpl`.
26. **Trừ điểm upvote một lần trong cùng giao dịch:** `ContentWorkflowServiceImpl` gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (sử dụng cập nhật có điều kiện `is_points_deducted = true` để bảo đảm tính lũy đẳng).
27. **Flush và commit giao dịch xóa mềm:** `PointsService` hoàn tất trừ điểm; Hibernate dirty-checking flush `deleted_at` và commit đồng thời với giao dịch điểm.
28. **Trả DTO xóa mềm về controller:** `ContentWorkflowServiceImpl` trả `CommentDeletedResponse` cho `ContentWorkflowController`.
29. **Phản hồi thành công `200 OK`:** `ContentWorkflowController` trả `200 OK` kèm `CommentDeletedResponse` về `Client`.
30. **Tiếp nhận yêu cầu xem lại chỉ đọc (`SCR-M04-02`):** `Client` gửi `GET /api/v1/comments/{commentId}` tới `ContentWorkflowController`.
31. **Gọi dịch vụ xem lại của tác giả:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.getCommentForAuthorReview(viewerId, commentId)` trong giao dịch chỉ đọc.
32. **Tải bình luận cần xem lại:** `ContentWorkflowServiceImpl` gọi `CommentRepository.findById(commentId)` (kèm thông tin bài viết cha).
33. **Nhận thực thể `Comment` chứa nội dung gốc đã lưu:** `CommentRepository` trả `Comment` xác nhận `viewerId == comment.authorId` và bình luận ở trạng thái `HIDDEN` hoặc đã xóa.
34. **Truy vấn ngữ cảnh xử lý hợp lệ của tác giả:** `ContentWorkflowServiceImpl` gọi `CommentReviewContextService.findAuthorReviewContext(viewerId, commentId)` (và kiểm ngữ cảnh thông báo tương ứng) để xác nhận tác giả có đường dẫn xem lại hợp lệ.
35. **Nhận mô tả và lý do xử lý được phép:** `CommentReviewContextService` trả `ModerationReviewContext` đã lược bỏ hoàn toàn dữ liệu về người báo cáo.
36. **Đóng gói `CommentAuthorReviewView` chỉ đọc:** `ContentWorkflowServiceImpl` dựng `CommentAuthorReviewView` gồm nội dung gốc, trạng thái `Bị ẩn`/`Đã xóa`, mô tả và lý do xử lý được phép rồi trả về `ContentWorkflowController`.
37. **Phản hồi thành công `200 OK`:** `ContentWorkflowController` trả `200 OK` kèm `CommentAuthorReviewView` về `Client`.

<!-- sequence-steps:authored:end -->

#### Tác vụ nền `CommentScanJob` (quét AI bất đồng bộ theo tốc độ luồng)

Trình bày luồng chuẩn chạy định kỳ 30 giây (`fixedDelay`) khi công tắc AI đang bật: chọn các luồng bình luận vượt ngưỡng tốc độ trả lời, chụp ảnh ứng viên chưa quét (loại `ADMIN`), gọi `AiService.scan` **ngoài giao dịch DB**, mở giao dịch `TransactionTemplate` ngắn cho từng bình luận để áp kết quả chấm điểm theo băng điểm (`CLEAN` / `SUSPICIOUS` / `HIGH`) và đẩy SSE sau commit. Các nhánh ngoại lệ (`AI tắt`, trạng thái đã đổi `stale`, `FAILED` / `AI_OFF`) được đặc tả đầy đủ tại [`detail.md` §3.3](detail.md#33-sơ-đồ-tuần-tự-tác-vụ-nền-commentscanjob-30-giây-fixeddelay).

```mermaid
sequenceDiagram
    autonumber
    participant Sched as Spring Scheduler
    participant Job as CommentScanJob
    participant Scan as CommentScanServiceImpl
    participant AI as AiService
    participant W as ContentWorkflowServiceImpl
    participant CR as CommentRepository
    participant E as Comment
    participant AF as AiFindingsService
    participant PS as PointsService
    participant NS as NotificationService
    participant SSE as SseService

    Sched->>Job: runOnce() (fixedDelay 30s, không @Transactional)
    Job->>AI: isAvailable(AiFeature.MODERATION)
    AI-->>Job: true
    Job->>Scan: pickThreads(BATCH)
    Scan->>CR: findHotThreadRootIds(now - 5m, threshold = 10, BATCH)
    CR-->>Scan: hotRootIds
    Scan->>CR: findUnscannedInThreads(hotRootIds)
    CR-->>Scan: List(Comment) (đã lọc bỏ tác giả ADMIN)
    Scan-->>Job: List(CommentScanCandidate) (chụp plainText, editedAtSnapshot)

    loop Với từng CommentScanCandidate
        Note over Job,AI: Gọi OpenAI ngoài giao dịch DB (không giữ connection PostgreSQL)
        Job->>Scan: callAi(candidate)
        Scan->>AI: scan(ScanInput.ofText(plainText), AiSubject(postId, commentId))
        AI-->>Scan: ModerationResult(SCORED, scoreBand, score, category)
        Scan-->>Job: ScanCall

        Note over Job,NS: Mở TransactionTemplate.execute(...) để kiểm lại trạng thái và áp kết quả
        Job->>W: applyCommentScan(candidate, call)
        W->>CR: findByIdForUpdate(candidate.commentId)
        CR-->>W: Comment (entity managed, khớp editedAtSnapshot)
        W->>E: markScanned(now) (CLEAN) hoặc hideByAi(now) (SUSPICIOUS / HIGH)
        E-->>W: void
        W->>AF: apply(finding) (mở/thêm vụ AI khi SUSPICIOUS, hoặc cảnh cáo/ban khi HIGH)
        AF-->>W: FindingApplied
        W->>PS: deductForContent(COMMENT, commentId, authorId) (khi HIGH >= 0.9)
        PS-->>W: void
        W->>NS: notify(authorId, COMMENT_HIDDEN, refs) (kèm WARNING_ISSUED nếu có)
        NS-->>W: List(NotificationPush) (flush và commit giao dịch)
        W-->>Job: CommentScanApplied(pushes)
        Job->>SSE: send(authorId, notification.created & notification.unread-count) (sau commit)
    end
```

[![Biểu đồ tuần tự tác vụ nền CommentScanJob (luồng chuẩn) — quét AI theo tốc độ luồng](diagrams/M04-comment-report-scan-job-sequence.svg)](diagrams/M04-comment-report-scan-job-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ quét AI định kỳ:** `Spring Scheduler` gọi `CommentScanJob.runOnce()` sau mỗi 30 giây (`fixedDelay`) kể từ khi lượt trước hoàn tất; phương thức không đặt `@Transactional` để không khóa tài nguyên DB trong lúc chờ gọi mạng.
2. **Kiểm tra công tắc AI kiểm duyệt:** `CommentScanJob` gọi `AiService.isAvailable(AiFeature.MODERATION)` để xác nhận cả `AI_ENABLED` và `AI_MODERATION` đều đang bật.
3. **Xác nhận AI sẵn sàng:** `AiService` trả `true`.
4. **Chọn lô ứng viên từ các luồng nóng:** `CommentScanJob` gọi `CommentScanServiceImpl.pickThreads(BATCH)`.
5. **Truy vấn các luồng vượt ngưỡng tốc độ trả lời:** `CommentScanServiceImpl` gọi `CommentRepository.findHotThreadRootIds(now - 5m, threshold = 10, BATCH)` tìm các `parent_comment_id` có ít nhất 10 trả lời mới trong cửa sổ trượt 5 phút gần nhất.
6. **Nhận danh sách ID gốc của các luồng nóng:** `CommentRepository` trả `hotRootIds`.
7. **Truy vấn các bình luận chưa quét hiện hành trong luồng nóng:** `CommentScanServiceImpl` gọi `CommentRepository.findUnscannedInThreads(hotRootIds)` lấy các bình luận gốc và trả lời bình thường có `scanned_at IS NULL` hoặc `scanned_at < edited_at`.
8. **Nhận danh sách thực thể và loại tác giả `ADMIN`:** `CommentRepository` trả `List(Comment)`; `CommentScanServiceImpl` lọc bỏ các bình luận thuộc tác giả có vai trò `ADMIN` (`FR-M08-08.12`).
9. **Chụp ảnh ứng viên bất biến (`CommentScanCandidate`):** `CommentScanServiceImpl` trích `plainText` và chụp `editedAtSnapshot` cho từng bình luận rồi trả danh sách `CommentScanCandidate` về `CommentScanJob`.
10. **Gọi dịch vụ quét AI ngoài giao dịch:** Trong vòng lặp từng ứng viên, `CommentScanJob` gọi `CommentScanServiceImpl.callAi(candidate)` hoàn toàn ngoài giao dịch PostgreSQL.
11. **Gửi văn bản chấm điểm tới `AiService`:** `CommentScanServiceImpl` gọi `AiService.scan(ScanInput.ofText(plainText), AiSubject(postId, commentId))`.
12. **Nhận điểm kiểm duyệt kèm nhật ký AI:** `AiService` gọi OpenAI Moderation API, tự ghi 1 bản ghi `ai_decision_logs` và trả `ModerationResult(SCORED, scoreBand, score, category)`.
13. **Trả gói kết quả `ScanCall`:** `CommentScanServiceImpl` trả `ScanCall` về `CommentScanJob`.
14. **Bắt đầu giao dịch áp kết quả cho từng bình luận:** `CommentScanJob` gọi `ContentWorkflowServiceImpl.applyCommentScan(candidate, call)`, phương thức này mở giao dịch cục bộ bằng `TransactionTemplate.execute(...)`.
15. **Khóa bi quan bản ghi bình luận trước khi áp:** `ContentWorkflowServiceImpl` gọi `CommentRepository.findByIdForUpdate(candidate.commentId)` để tuần tự hóa với thao tác sửa/xóa của tác giả.
16. **Nhận thực thể `Comment` managed và xác nhận trạng thái chưa đổi:** `CommentRepository` trả `Comment` còn `isVisible()`, khớp `editedAtSnapshot` và tác giả vẫn khác `ADMIN`.
17. **Cập nhật trạng thái quét trên thực thể `Comment`:** `ContentWorkflowServiceImpl` gọi `comment.markScanned(now)` nếu điểm `CLEAN (< 0.5)`, hoặc gọi `comment.hideByAi(now)` (`modState = HIDDEN`, `scannedAt = now`) nếu điểm thuộc băng `SUSPICIOUS (0.5–< 0.9)` hoặc `HIGH (>= 0.9)`.
18. **Hoàn tất cập nhật trên entity managed:** `Comment` ghi nhận trạng thái mới để Hibernate dirty-checking flush khi commit.
19. **Áp phát hiện AI vào luồng kiểm duyệt (`SUSPICIOUS` / `HIGH`):** Với bình luận bị ẩn, `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để thêm mục AI vào vụ `OPEN` / mở vụ mới (nếu `SUSPICIOUS`), hoặc tự cảnh cáo `warnByAi` / đặt `is_ban_requested` / chuyển Admin nếu tác giả là Mod (nếu `HIGH`).
20. **Nhận kết quả áp phát hiện:** `AiFindingsService` trả `FindingApplied`.
21. **Trừ điểm upvote một lần cho băng `HIGH (>= 0.9)`:** Khi kết quả là `HIGH`, `ContentWorkflowServiceImpl` gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (cập nhật có điều kiện `is_points_deducted = true`; băng `SUSPICIOUS` chưa trừ điểm cho tới khi Mod xác nhận).
22. **Hoàn tất xử lý điểm:** `PointsService` trả `void`.
23. **Tạo thông báo cho tác giả bình luận:** Với bình luận bị ẩn, `ContentWorkflowServiceImpl` gọi `NotificationService.notify(authorId, COMMENT_HIDDEN, refs)` (kèm `WARNING_ISSUED` nếu có tự cảnh cáo) để tác giả mở xem lại chỉ đọc tại `/c/:id`.
24. **Commit giao dịch nguyên tử:** `NotificationService` trả `List(NotificationPush)`; `TransactionTemplate` flush và commit đồng thời thay đổi của `Comment`, vụ kiểm duyệt/cảnh cáo, điểm và thông báo vào PostgreSQL.
25. **Trả gói đẩy realtime về job:** `ContentWorkflowServiceImpl` trả `CommentScanApplied(pushes)` về `CommentScanJob`.
26. **Đẩy thông báo realtime sau commit:** Chỉ sau khi giao dịch đã commit thành công, `CommentScanJob` gọi `SseService.send(authorId, ...)` gửi `notification.created` và `notification.unread-count` sang trình duyệt của tác giả.

<!-- sequence-steps:authored:end -->
