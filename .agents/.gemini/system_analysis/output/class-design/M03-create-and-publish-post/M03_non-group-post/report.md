<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.3. M03 — Tạo, lưu nháp, gửi đăng và sửa bài viết ngoài nhóm

- **Tác nhân:** `ACT-002` (User đã đăng nhập), `ACT-003` (Mod/Admin là tác giả; chỉ `ADMIN` thực tế được miễn quét AI theo `BR-M03-51`), và tác nhân hỗ trợ `ACT-006` (OpenAI Moderation & Topic Suggestion thông qua module `ai`). `ACT-001` (Guest) bị từ chối ở cả guard giao diện và cổng chặn API.
- **Kích hoạt và phạm vi:** Tác giả mở trình soạn bài (`SCR-M03-01`, `/write` hoặc `/p/:id/edit`), tải tệp đính kèm tạm (`POST /api/v1/attachments`), cấu hình bình chọn (poll) khi còn nháp, yêu cầu AI gợi ý Chủ đề (`FR-M05-02`), lưu nháp (`SC-M03-001`), gửi bài hoặc gửi lại bài bị từ chối (`SC-M03-004`), và sửa bài đã gửi (`SC-M03-011`) trong ngữ cảnh bài viết ngoài nhóm (`group_id = null`, `is_anonymous = false`).
- **Kết quả nghiệp vụ:** Bài nháp được lưu ở `DRAFT/NORMAL/NONE` (cho phép 0–3 Chủ đề và lưu tên Tag bị vô hiệu hóa vào `posts.inactive_tag_text`); bài gửi đi chuyển `PENDING` (`PENDING_SCAN`) để tác vụ nền `PostScanJob` quét AI và chuyển sang `PUBLISHED`, hàng chờ Mod hệ thống (`isInReviewQueue = true`) hoặc `REJECTED` (kèm nhóm vi phạm), đồng thời đẩy SSE `post.scan-completed` sau commit; bài đã gửi khi chỉnh sửa luôn lưu bản chụp `PostRevision` trước khi ghi đè và đặt `rescan_requested_at` nếu đang `PUBLISHED` (khác Admin, AI bật).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M03 v1.10](../../../../../../../docs/specs/fr/FR-M03.md), [FR-M05 v1.7](../../../../../../../docs/specs/fr/FR-M05.md), [FR-M11 v1.3](../../../../../../../docs/specs/fr/FR-M11.md), đặc tả use case [US-M03 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M03.md), kịch bản [SC-M03 (Đang soạn)](../../../../../../../docs/specs/scenarios/M03/SC-M03.md), [Chi tiết dùng chung (`M03_common/detail.md`)](../M03_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.3.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật `RequestGateFilter` / `AccountGate`, trình xử lý lỗi tập trung `ApiExceptionHandler`, dịch vụ phụ trợ `UserQueryService` / `PollService` / `MentionService` / `SummaryService` / `InteractionQueryService`, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#1-yêu-cầu-và-hợp-đồng-thiết-kế) và [`M03_common/detail.md`](../M03_common/detail.md#4-biểu-đồ-lớp-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng bài viết ngoài nhóm được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `PostEditorPage` (`/write`, `/p/:id/edit`, `SCR-M03-01`): quản lý biểu mẫu soạn bài (tiêu đề, nội dung Tiptap + LaTeX, Lớp/Khối), ẩn hoàn toàn banner nhóm và công tắc ẩn danh (`FR-M11-12.09`), điều phối lưu nháp, gửi bài và lưu chỉnh sửa.
  - `AttachmentUploader`: cho phép chọn/kéo tệp ảnh (≤ 5 MB, ≤ 10) hoặc tài liệu (≤ 20 MB, ≤ 3), tải từng tệp tạm và quản lý danh sách `keepAttachmentIds` / `addedUploadIds`.
  - `PollEditor`: cấu hình bình chọn (2–10 lựa chọn, chọn nhiều, hiện kết quả trước khi vote, hạn kết thúc) chỉ bật khi bài đang `DRAFT`.
  - `TopicPicker` và `TagField`: chọn 1–3 Chủ đề, gọi gợi ý Chủ đề bằng AI (theo dõi `lastSuggestedHash`), và gắn tối đa 5 Tag kèm gợi ý Tag.
  - `PostDetailPage` (`/p/:id`, `SCR-M03-02`): hiển thị chi tiết bài viết, trạng thái đang kiểm duyệt hoặc đã đăng, và tự làm mới khi nhận sự kiện SSE `post.scan-completed`.
- **Tầng gọi API (`API`):**
  - `PostApi`: cung cấp `getPost(id)`, `createDraft(input)`, `updatePost(id, input)`, `submitPost(id)` và `uploadTemp(file)`.
  - `TopicApi`: cung cấp `getTopics()`, `getTags(query, cursor)` và `suggestTopics(postId, body)`.
  - `SharedApi` và `SharedSse`: lớp gửi HTTP/upload dùng chung (`apiFetch`, `apiUpload`) và hook nhận luồng sự kiện thời gian thực (`useSseEvent`).
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `PostDraftView`, `PostDetailView`, `UploadView`, `TopicSuggestionView` và `SubmitPostView`.

```mermaid
classDiagram
    direction TB

    namespace View {
        class PostEditorPage {
            +title: string
            +contentJson: string
            +gradeLevel: GradeLevel
            +publishState: PublishState
            -postId: number | null
            -isDirty: boolean
            +handleSaveDraft() void
            +handleSubmitPost() void
            +handleSaveEdit() void
        }

        class AttachmentUploader {
            +items: AttachmentItem[]
            -keepAttachmentIds: number[]
            -addedUploadIds: number[]
            +onFilesSelected(files: File[]) void
            +onRemoveItem(itemKey: string) void
        }

        class PollEditor {
            +options: string[]
            +allowMultiple: boolean
            +showResultBeforeVote: boolean
            +expiresAt: string
            +onAddOption() void
            +onRemovePoll() void
        }

        class TopicPicker {
            +catalog: TopicRef[]
            +selectedTopicIds: number[]
            +suggestedTopicIds: number[]
            -lastSuggestedHash: string | null
            +onToggleTopic(topicId: number) void
            +onRequestSuggest() void
        }

        class TagField {
            +activeTags: string[]
            +disabledTagTexts: string[]
            +onAddTag(rawTag: string) void
            +onRemoveTag(tagName: string) void
        }

        class PostDetailPage {
            +post: PostDetailView | null
            +canEdit: boolean
            -isScanning: boolean
            +onScanCompletedSse(event: ScanCompletedEvent) void
            +onOpenEdit() void
        }
    }

    namespace API {
        class PostApi {
            +getPost(id: number) Promise~PostDetailView~
            +createDraft(input: PostDraftInput) Promise~PostDraftView~
            +updatePost(id: number, input: PostDraftInput) Promise~PostDraftView~
            +submitPost(id: number) Promise~SubmitPostView~
            +uploadTemp(file: File) Promise~UploadView~
        }

        class TopicApi {
            +getTopics() Promise~TopicRef[]~
            +getTags(query: string, cursor?: string) Promise~TagRef[]~
            +suggestTopics(postId: number, body: SuggestInput) Promise~TopicSuggestionView~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
            +apiUpload~T~(path: string, file: File, kinds: string[]) Promise~T~
        }

        class SharedSse {
            +useSseEvent~T~(name: string, handler: SseHandler~T~) void
        }
    }

    namespace Entities {
        class PostDraftView {
            +id: number
            +publishState: PublishState
            +modState: ModState
            +inactiveTagText: string[]
            +updatedAt: string
        }

        class PostDetailView {
            +id: number
            +title: string
            +content: string
            +publishState: PublishState
            +modState: ModState
            +publishedAt: string | null
            +updatedAt: string
        }

        class UploadView {
            +uploadId: number
            +url: string
            +fileName: string
            +fileSize: number
            +kind: AttachmentKind
        }

        class TopicSuggestionView {
            +topics: TopicRef[]
            +contentHash: string
        }

        class SubmitPostView {
            +postId: number
            +publishState: PublishState
            +outcome: SubmitOutcome
            +publishedAt: string | null
        }
    }

    PostEditorPage *-- AttachmentUploader : quản lý tệp đính kèm
    PostEditorPage *-- PollEditor : cấu hình poll khi DRAFT
    PostEditorPage *-- TopicPicker : chọn và gợi ý Chủ đề
    PostEditorPage *-- TagField : gắn Tag
    PostEditorPage ..> PostApi : lưu nháp, gửi và sửa bài
    AttachmentUploader ..> PostApi : tải tệp tạm
    TopicPicker ..> TopicApi : nạp danh mục và gợi ý AI
    TagField ..> TopicApi : tìm gợi ý Tag
    PostDetailPage ..> PostApi : đọc chi tiết bài viết
    PostDetailPage ..> SharedSse : nghe post.scan-completed
    PostApi ..> SharedApi : gửi HTTP và multipart
    TopicApi ..> SharedApi : gửi HTTP
    PostApi ..> PostDraftView : trả kết quả lưu
    PostApi ..> PostDetailView : trả chi tiết bài
    PostApi ..> UploadView : trả tệp tạm
    PostApi ..> SubmitPostView : trả kết quả gửi bài
    TopicApi ..> TopicSuggestionView : trả gợi ý Chủ đề
```

[![Biểu đồ lớp phía client — M03 bài viết ngoài nhóm](diagrams/M03-nongroup-report-client-classes.svg)](diagrams/M03-nongroup-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng** (module `post` không phụ thuộc `group` trong biến thể ngoài nhóm):

- **Tầng giao tiếp API (`Controller`):**
  - `AttachmentController` (`/api/v1/attachments`): tiếp nhận `uploadTemp(file)` để tải tệp tạm lên Cloudinary và ghi `post_attachment_uploads`.
  - `PostController` (`/api/v1/posts`): tiếp nhận `createDraft(request)`, `getPost(postId)` và `suggestTopics(postId, request)`.
  - `ContentWorkflowController` (`/api/v1/posts`): tiếp nhận các lệnh cần điều phối liên module `submitPost(postId)` và `updatePost(postId, request)`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ContentWorkflowService` / `ContentWorkflowServiceImpl`: điều phối `submitPost`, `updatePost`, `applyScan` trong `TransactionTemplate` và chỉ đẩy SSE qua `pushScanCompleted` sau khi giao dịch DB đã commit (`ARCH-001 §5.5`).
  - `PostScanJob` (`<<Scheduled 5s>>`, thuộc `workflow.service.impl`): tác vụ nền chạy mỗi 5 giây nhặt bài `PENDING` và bài có `rescan_requested_at`, gọi AI ngoài giao dịch, áp kết quả và đẩy SSE sau commit.
  - `PostService` / `PostServiceImpl`: sở hữu nghiệp vụ tạo nháp (`createDraft`), cập nhật bài (`update` kèm chụp `PostRevision`) và gửi bài (`submit`).
  - `PostScanService` / `PostScanServiceImpl`: nhặt lô `ScanTask` (`pickTasks`), gọi kiểm duyệt AI (`callAi`) và áp kết quả theo snapshot lạc quan (`apply`).
  - `AttachmentService` / `AttachmentServiceImpl`: tải tệp tạm (`uploadTemp`) và xác minh gắn tệp vào bài (`syncAttachments`).
  - Các cổng dịch vụ liên module trực tiếp tham gia: `ClassificationService` (gắn Topic/Tag và thu gom `inactiveTagText`), `TopicSuggestionService` (gợi ý Topic AI và ghi phản hồi `contentHash`), `AiService` (kiểm duyệt và gợi ý OpenAI), `NotificationService` (lưu thông báo trong cùng giao dịch) và `SseService` (đẩy sự kiện sau commit).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `PostRepository`, `PostRevisionRepository` và `PostAttachmentUploadRepository`.
- **Tầng thực thể (`Entities`):**
  - `Post` (sở hữu các phương thức miền `createDraft`, `applyEdit`, `markPendingScan`, `publish`, `requestRescan`, `clearRescanRequest`), `PostAttachmentUpload`, `PostAttachment`, `Poll` và `PostRevision`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class AttachmentController {
            -attachmentService: AttachmentService
            +uploadTemp(file: MultipartFile) UploadView
        }

        class PostController {
            -postService: PostService
            -topicSuggestionService: TopicSuggestionService
            +createDraft(request: PostDraftRequest) PostDraftResponse
            +getPost(postId: long) PostDetailResponse
            +suggestTopics(postId: long, request: SuggestTopicRequest) TopicSuggestionView
        }

        class ContentWorkflowController {
            -workflowService: ContentWorkflowService
            +submitPost(postId: long) SubmitPostResponse
            +updatePost(postId: long, request: PostDraftRequest) PostDraftResponse
        }
    }

    namespace Service {
        class ContentWorkflowService {
            <<interface>>
            +submitPost(actor: CurrentUser, postId: long) SubmitPostResponse
            +updatePost(actor: CurrentUser, postId: long, draft: PostDraft) PostDraftResponse
            +applyScan(task: ScanTask, call: ScanCall) ScanApplied
            +pushScanCompleted(applied: ScanApplied) void
        }

        class ContentWorkflowServiceImpl {
            -postService: PostService
            -postScanService: PostScanService
            -notificationService: NotificationService
            -sseService: SseService
            +submitPost(actor: CurrentUser, postId: long) SubmitPostResponse
            +updatePost(actor: CurrentUser, postId: long, draft: PostDraft) PostDraftResponse
            +applyScan(task: ScanTask, call: ScanCall) ScanApplied
            +pushScanCompleted(applied: ScanApplied) void
        }

        class PostScanJob {
            <<Scheduled 5s>>
            -postScanService: PostScanService
            -workflowService: ContentWorkflowService
            +runOnce() void
        }

        class PostService {
            <<interface>>
            +createDraft(authorId: long, draft: PostDraft) PostDraftResponse
            +update(actor: CurrentUser, postId: long, draft: PostDraft) UpdateOutcome
            +submit(actor: CurrentUser, postId: long) SubmitOutcome
        }

        class PostServiceImpl {
            -postRepository: PostRepository
            -postRevisionRepository: PostRevisionRepository
            -attachmentService: AttachmentService
            -classificationService: ClassificationService
            -topicSuggestionService: TopicSuggestionService
            +createDraft(authorId: long, draft: PostDraft) PostDraftResponse
            +update(actor: CurrentUser, postId: long, draft: PostDraft) UpdateOutcome
            +submit(actor: CurrentUser, postId: long) SubmitOutcome
        }

        class PostScanService {
            <<interface>>
            +pickTasks(batchSize: int) List~ScanTask~
            +callAi(task: ScanTask) ScanCall
            +apply(task: ScanTask, call: ScanCall) ScanApplied
        }

        class PostScanServiceImpl {
            -postRepository: PostRepository
            -aiService: AiService
            +pickTasks(batchSize: int) List~ScanTask~
            +callAi(task: ScanTask) ScanCall
            +apply(task: ScanTask, call: ScanCall) ScanApplied
        }

        class AttachmentService {
            <<interface>>
            +uploadTemp(userId: long, file: MultipartFile) UploadView
            +syncAttachments(postId: long, authorId: long, spec: AttachmentSync) List~PostAttachment~
        }

        class AttachmentServiceImpl {
            -uploadRepository: PostAttachmentUploadRepository
            +uploadTemp(userId: long, file: MultipartFile) UploadView
            +syncAttachments(postId: long, authorId: long, spec: AttachmentSync) List~PostAttachment~
        }

        class ClassificationService {
            <<interface>>
            +assignToPost(postId: long, topicIds: List~Long~, tagNames: List~String~, submitting: boolean) List~String~
        }

        class TopicSuggestionService {
            <<interface>>
            +suggestForPost(postId: long, authorId: long, title: String, contentText: String) TopicSuggestionView
            +recordFeedback(postId: long, finalTopicIds: List~Long~, contentHash: String) void
        }

        class AiService {
            <<interface>>
            +scan(input: ScanInput, subject: AiSubject) ModerationResult
            +suggestTopics(title: String, content: String, catalog: List~String~, subject: AiSubject) TopicSuggestionResult
        }

        class NotificationService {
            <<interface>>
            +notify(recipientId: long, type: NotificationType, refs: NotificationRefs) void
        }

        class SseService {
            <<interface>>
            +push(userId: long, event: String, data: Object) void
        }
    }

    namespace Repository {
        class PostRepository {
            <<interface>>
            +findById(id: Long) Optional~Post~
            +save(post: Post) Post
            +findPendingUnclaimedAndRescan(limit: int) List~Post~
        }

        class PostRevisionRepository {
            <<interface>>
            +save(revision: PostRevision) PostRevision
        }

        class PostAttachmentUploadRepository {
            <<interface>>
            +save(upload: PostAttachmentUpload) PostAttachmentUpload
            +findUnusedByIdsAndUploader(ids: Collection~Long~, uploaderId: Long) List~PostAttachmentUpload~
        }
    }

    namespace Entities {
        class Post {
            -id: Long
            -authorId: Long
            -title: String
            -content: String
            -gradeLevel: GradeLevel
            -publishState: PublishState
            -modState: ModState
            -isInReviewQueue: boolean
            -inactiveTagText: List~String~
            -rescanRequestedAt: Instant
            -publishedAt: Instant
            -needsEmbedding: boolean
            +createDraft(authorId: long, draft: PostDraft, now: Instant) Post
            +applyEdit(title: String, content: String, grade: GradeLevel, now: Instant) void
            +markPendingScan(now: Instant) void
            +publish(score: Double, now: Instant) boolean
            +requestRescan(now: Instant) void
            +clearRescanRequest() void
        }

        class PostAttachmentUpload {
            -id: Long
            -uploaderId: Long
            -publicId: String
            -url: String
            -kind: AttachmentKind
            -usedAt: Instant
        }

        class PostAttachment {
            -id: Long
            -postId: Long
            -kind: AttachmentKind
            -fileUrl: String
            -fileName: String
        }

        class Poll {
            -id: Long
            -postId: Long
            -allowMultiple: boolean
            -showResultBeforeVote: boolean
            -expiresAt: Instant
        }

        class PostRevision {
            -id: Long
            -postId: Long
            -title: String
            -content: String
            -editedAt: Instant
        }
    }

    AttachmentController --> AttachmentService : tải tệp tạm
    PostController --> PostService : tạo nháp và đọc bài
    PostController --> TopicSuggestionService : gợi ý Chủ đề AI
    ContentWorkflowController --> ContentWorkflowService : gửi và sửa bài
    PostScanJob --> PostScanService : nhặt lô và gọi AI
    PostScanJob --> ContentWorkflowService : áp kết quả và đẩy SSE

    ContentWorkflowService <|.. ContentWorkflowServiceImpl
    PostService <|.. PostServiceImpl
    PostScanService <|.. PostScanServiceImpl
    AttachmentService <|.. AttachmentServiceImpl

    ContentWorkflowServiceImpl --> PostService : thực thi gửi và sửa bài
    ContentWorkflowServiceImpl --> PostScanService : áp kết quả quét
    ContentWorkflowServiceImpl --> NotificationService : lưu thông báo trong TX
    ContentWorkflowServiceImpl --> SseService : đẩy SSE sau commit

    PostServiceImpl --> PostRepository : đọc và lưu bài viết
    PostServiceImpl --> PostRevisionRepository : lưu lịch sử sửa
    PostServiceImpl --> AttachmentService : gắn tệp tạm
    PostServiceImpl --> ClassificationService : gắn Chủ đề và Tag
    PostServiceImpl --> TopicSuggestionService : ghi phản hồi gợi ý
    PostServiceImpl ..> Post : chuyển trạng thái miền

    PostScanServiceImpl --> PostRepository : truy vấn lô cần quét
    PostScanServiceImpl --> AiService : quét kiểm duyệt
    PostScanServiceImpl ..> Post : xuất bản sau quét
    AttachmentServiceImpl --> PostAttachmentUploadRepository : quản lý tệp tạm

    PostRepository ..> Post : quản lý
    PostRevisionRepository ..> PostRevision : lưu trữ
    PostAttachmentUploadRepository ..> PostAttachmentUpload : lưu trữ
    Post "1" o-- "0..13" PostAttachment : R-M03-01
    Post "1" o-- "0..1" Poll : R-M03-02
    Post "1" o-- "0..*" PostRevision : R-M03-04
```

[![Biểu đồ lớp phía server — M03 bài viết ngoài nhóm](diagrams/M03-nongroup-report-server-classes.svg)](diagrams/M03-nongroup-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Bài viết ngoài nhóm luôn có `groupId = null` và `isAnonymous = false` (`FR-M11-12.09`); bình chọn (`Poll`) chỉ được thêm/sửa/bỏ khi bài đang `DRAFT` (`FR-M03-03.11`); mọi thao tác sửa trên bài đã gửi (`PUBLISHED`, `HIDDEN`, `REJECTED`) đều tạo `PostRevision` trước khi ghi đè (`BR-M03-27`); Tag đang vô hiệu hóa được lưu dạng chữ thường vào `posts.inactive_tag_text` để không tự biến thành chip Tag khi kích hoạt lại (`FR-M05-10.03`).
- **Đề xuất thiết kế đã ghi nhận:** Tự động lưu nháp (`POST /posts`) trước khi gọi gợi ý Chủ đề nếu bài mới chưa có `postId`; đưa `PUT /api/v1/posts/{id}` qua `ContentWorkflowController` để giữ đúng ranh giới tầng khi phát thông báo `@mention` mới trên bài đã đăng.
- **Phụ thuộc DB/CD và FE chờ cập nhật:** `DB-M03` / `CD-M03` cần bổ sung `posts.rescan_requested_at`, `posts.inactive_tag_text` và bảng `post_attachment_uploads`; `DB-M05` / `CD-M05` cần bổ sung `topic_suggestions.content_hash`; `source/frontend/src/shared/sse.ts` cần thêm `'post.scan-completed'` vào kiểu `SseEventName`.

### 5.3.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.3.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, các nhánh ngoại lệ (`400`/`401`/`403`/`404`/`409`/`500`, làm mới token hết hạn, điểm AI `[0.5, 0.9)` vào hàng chờ Mod, `≥ 0.9` AI từ chối kèm cảnh cáo, thử lại OpenAI sau 2 giây, bỏ qua kết quả lệch snapshot `SKIPPED`, rollback khi Topic bị xóa sau khi tạo `PostRevision`) cùng ma trận kiểm chứng `SC-M03-001`, `SC-M03-004`, `SC-M03-011` được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự) và [`M03_common/detail.md`](../M03_common/detail.md#5-sơ-đồ-tuần-tự-dùng-chung-client--server).

#### Phía client

Trình bày luồng chuẩn đầy đủ của tác giả trên `SCR-M03-01` và `SCR-M03-02`: mở trang `/write`, tải tệp tạm, lưu bài nháp, gọi gợi ý Chủ đề bằng AI, gửi bài (`PENDING_SCAN`), theo dõi trạng thái qua SSE `post.scan-completed` cho đến khi bài `PUBLISHED`, và sửa bài đã đăng.

```mermaid
sequenceDiagram
    autonumber
    actor A as Tác giả
    participant E as PostEditorPage
    participant U as AttachmentUploader
    participant TP as TopicPicker
    participant PA as PostApi
    participant TA as TopicApi
    participant H as SharedApi
    participant S as Server
    participant D as PostDetailPage
    participant SSE as SharedSse

    A->>E: Mở /write và nạp danh mục Chủ đề
    E->>TA: getTopics()
    TA->>H: apiFetch('/topics', GET)
    H->>S: GET /api/v1/topics
    S-->>H: 200 OK List(TopicRef)
    H-->>E: Hiển thị danh mục Chủ đề trên trình soạn

    A->>U: Chọn ảnh hoặc tài liệu hợp lệ
    U->>PA: uploadTemp(file)
    PA->>H: apiUpload('/attachments', file, ['image','document'])
    H->>S: POST /api/v1/attachments
    S-->>H: 201 Created UploadView(uploadId, url)
    H-->>U: Lưu uploadId vào addedUploadIds và hiện tệp đính kèm

    A->>E: Nhập tiêu đề, nội dung, poll (tùy chọn) và bấm Lưu nháp
    E->>PA: createDraft(payload + attachments.add)
    PA->>H: apiFetch('/posts', POST, body)
    H->>S: POST /api/v1/posts
    S-->>H: 201 Created PostDraftView(id, DRAFT, updatedAt)
    H-->>E: Lưu postId, đồng bộ keepAttachmentIds và hiện mốc lưu nháp

    A->>TP: Bấm Gợi ý chủ đề
    TP->>TA: suggestTopics(postId, { title, contentText })
    TA->>H: apiFetch('/posts/' + postId + '/topic-suggestions', POST, body)
    H->>S: POST /api/v1/posts/{id}/topic-suggestions
    S-->>H: 200 OK TopicSuggestionView(topics[1..3], contentHash)
    H-->>TP: Chọn sẵn 1-3 Chủ đề và lưu lastSuggestedHash

    A->>E: Xác nhận Chủ đề/Tag và bấm Gửi bài
    E->>PA: submitPost(postId)
    PA->>H: apiFetch('/posts/' + postId + '/submit', POST)
    H->>S: POST /api/v1/posts/{id}/submit
    S-->>H: 200 OK SubmitPostView(PENDING, PENDING_SCAN)
    H-->>E: Điều hướng sang /p/{postId}
    E->>D: Mở PostDetailPage(postId)
    D->>PA: getPost(postId)
    PA->>H: apiFetch('/posts/' + postId, GET)
    H->>S: GET /api/v1/posts/{id}
    S-->>D: 200 OK PostDetailView(PENDING) -> hiện Đang kiểm duyệt
    S-->>SSE: SSE post.scan-completed(postId, PUBLISHED)
    SSE-->>D: onScanCompletedSse -> làm mới bài viết
    D->>S: GET /api/v1/posts/{id}
    S-->>D: 200 OK PostDetailView(PUBLISHED, publishedAt) -> hiển thị bài đã đăng

    A->>E: Mở /p/{postId}/edit, sửa nội dung và bấm Lưu thay đổi
    E->>PA: updatePost(postId, updatedPayload)
    PA->>H: apiFetch('/posts/' + postId, PUT, body)
    H->>S: PUT /api/v1/posts/{id}
    S-->>H: 200 OK PostDraftView(updatedAt, PUBLISHED)
    H-->>E: Điều hướng về /p/{postId}
    E->>D: Hiển thị nội dung mới kèm nhãn (đã chỉnh sửa)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M03 bài viết ngoài nhóm](diagrams/M03-nongroup-report-client-sequence.svg)](diagrams/M03-nongroup-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trình soạn bài ngoài nhóm:** Tác giả truy cập `/write` trên `PostEditorPage` (`SCR-M03-01`) để bắt đầu soạn bài viết mới.
2. **Yêu cầu nạp danh mục Chủ đề:** `PostEditorPage` gọi `TopicApi.getTopics()` để lấy danh sách Chủ đề đang hoạt động phục vụ việc gắn phân loại.
3. **Chuyển yêu cầu tải Chủ đề qua lớp HTTP dùng chung:** `TopicApi` gọi `SharedApi.apiFetch('/topics', GET)`.
4. **Gửi request lấy danh mục Chủ đề sang máy chủ:** `SharedApi` gửi `GET /api/v1/topics` tới `Server`.
5. **Nhận danh sách Chủ đề hợp lệ:** `Server` trả `200 OK` kèm danh sách `TopicRef` về cho `SharedApi`.
6. **Hiển thị danh mục Chủ đề trên trình soạn:** `SharedApi` giải mã dữ liệu và trả về `PostEditorPage` để render các chip Chủ đề trong `TopicPicker`.
7. **Chọn tệp đính kèm hợp lệ:** Tác giả chọn ảnh (≤ 5 MB) hoặc tài liệu (≤ 20 MB) trên `AttachmentUploader`.
8. **Gọi hàm tải tệp tạm:** `AttachmentUploader` gọi `PostApi.uploadTemp(file)` để tải độc lập từng tệp lên kho tạm trước khi lưu bài.
9. **Đóng gói request multipart:** `PostApi` ủy thác cho `SharedApi.apiUpload('/attachments', file, ['image','document'])`.
10. **Gửi tệp lên máy chủ:** `SharedApi` gửi `POST /api/v1/attachments` tới `Server`.
11. **Nhận thông tin tệp tạm đã lưu:** `Server` tải tệp lên Cloudinary, tạo bản ghi tạm và trả `201 Created UploadView(uploadId, url)`.
12. **Lưu `uploadId` và hiển thị tệp trên giao diện:** `SharedApi` trả `UploadView` về `AttachmentUploader` để thêm `uploadId` vào `addedUploadIds` và hiển thị bản xem trước/dòng tệp.
13. **Soạn nội dung và kích hoạt lưu nháp:** Tác giả nhập tiêu đề, nội dung Tiptap + LaTeX, tùy chọn bình chọn (`PollEditor`) rồi bấm **"Lưu nháp"** trên `PostEditorPage`.
14. **Gọi hàm tạo bài nháp mới:** `PostEditorPage` gọi `PostApi.createDraft(payload + attachments.add)` mang toàn bộ nội dung đang soạn cùng danh sách `uploadId` vừa tải.
15. **Đóng gói lệnh `POST /posts`:** `PostApi` gọi `SharedApi.apiFetch('/posts', POST, body)`.
16. **Gửi yêu cầu tạo nháp sang máy chủ:** `SharedApi` gửi `POST /api/v1/posts` tới `Server`.
17. **Nhận kết quả lưu nháp thành công:** `Server` tạo bài viết ở trạng thái `DRAFT` và trả `201 Created PostDraftView(id, DRAFT, updatedAt)`.
18. **Đồng bộ trạng thái nháp tại trình duyệt:** `SharedApi` trả `PostDraftView` cho `PostEditorPage` để lưu `postId`, chuyển tệp vừa gắn sang `keepAttachmentIds` và hiện mốc thời gian đã lưu nháp.
19. **Yêu cầu gợi ý Chủ đề bằng AI:** Tác giả bấm nút **"Gợi ý chủ đề"** trên `TopicPicker`.
20. **Gọi hàm gợi ý Chủ đề theo `postId`:** `TopicPicker` gọi `TopicApi.suggestTopics(postId, { title, contentText })`.
21. **Đóng gói lệnh gợi ý Chủ đề:** `TopicApi` gọi `SharedApi.apiFetch('/posts/' + postId + '/topic-suggestions', POST, body)`.
22. **Gửi nội dung phân tích lên máy chủ:** `SharedApi` gửi `POST /api/v1/posts/{id}/topic-suggestions` tới `Server`.
23. **Nhận 1–3 Chủ đề gợi ý kèm `contentHash`:** `Server` gọi AI, lọc theo danh mục và trả `200 OK TopicSuggestionView(topics[1..3], contentHash)`.
24. **Chọn sẵn Chủ đề và lưu mã băm nội dung:** `SharedApi` trả kết quả cho `TopicPicker` để tự đánh dấu sẵn 1–3 Chủ đề và lưu `lastSuggestedHash` phục vụ đối chiếu khi nội dung thay đổi.
25. **Xác nhận phân loại và bấm gửi bài:** Tác giả chốt Chủ đề/Tag rồi bấm **"Gửi bài"** trên `PostEditorPage`.
26. **Gọi hàm gửi bài viết:** `PostEditorPage` gọi `PostApi.submitPost(postId)`.
27. **Đóng gói lệnh `POST /posts/{id}/submit`:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId + '/submit', POST)`.
28. **Gửi yêu cầu đăng bài sang máy chủ:** `SharedApi` gửi `POST /api/v1/posts/{id}/submit` tới `Server`.
29. **Nhận phản hồi bài đã vào hàng chờ quét AI:** `Server` chuyển bài sang `PENDING` và trả `200 OK SubmitPostView(PENDING, PENDING_SCAN)`.
30. **Chuẩn bị chuyển sang trang chi tiết:** `SharedApi` trả kết quả về `PostEditorPage` để điều hướng tới `/p/{postId}`.
31. **Mở trang chi tiết bài viết:** `PostEditorPage` chuyển sang `PostDetailPage` (`SCR-M03-02`) với `postId`.
32. **Yêu cầu nạp chi tiết bài viết:** `PostDetailPage` gọi `PostApi.getPost(postId)` để hiển thị nội dung và trạng thái bài.
33. **Đóng gói lệnh đọc bài viết:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId, GET)`.
34. **Gửi request đọc chi tiết bài:** `SharedApi` gửi `GET /api/v1/posts/{id}` tới `Server`.
35. **Hiển thị trạng thái đang kiểm duyệt:** `Server` trả `200 OK PostDetailView(PENDING)`; `PostDetailPage` hiển thị banner **"Đang kiểm duyệt"** trong lúc chờ tác vụ nền `PostScanJob`.
36. **Nhận sự kiện SSE hoàn tất quét AI:** Khi `PostScanJob` quét sạch và commit xuất bản, `Server` đẩy sự kiện `post.scan-completed(postId, PUBLISHED)` về kênh `SharedSse`.
37. **Kích hoạt làm mới trang chi tiết:** `SharedSse` gọi handler `onScanCompletedSse` trên `PostDetailPage` để làm mới cache bài viết.
38. **Tải lại dữ liệu bài đã xuất bản:** `PostDetailPage` gọi lại `GET /api/v1/posts/{id}` tới `Server`.
39. **Hiển thị bài viết đã đăng công khai:** `Server` trả `200 OK PostDetailView(PUBLISHED, publishedAt)` để `PostDetailPage` hiển thị bài viết ở trạng thái đã đăng.
40. **Mở chỉnh sửa bài viết đã đăng:** Khi cần cập nhật bài, tác giả mở `/p/{postId}/edit` trên `PostEditorPage`, chỉnh sửa nội dung rồi bấm **"Lưu thay đổi"**.
41. **Gọi hàm cập nhật bài viết:** `PostEditorPage` gọi `PostApi.updatePost(postId, updatedPayload)`.
42. **Đóng gói lệnh `PUT /posts/{id}`:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId, PUT, body)`.
43. **Gửi bản sửa lên máy chủ:** `SharedApi` gửi `PUT /api/v1/posts/{id}` tới `Server`.
44. **Nhận kết quả lưu sửa thành công:** `Server` lưu `PostRevision`, cập nhật nội dung, đặt lịch quét lại ngầm và trả `200 OK PostDraftView(updatedAt, PUBLISHED)`.
45. **Điều hướng quay về trang chi tiết:** `SharedApi` trả kết quả về `PostEditorPage` để chuyển sang `/p/{postId}`.
46. **Hiển thị nội dung mới đã chỉnh sửa:** `PostDetailPage` hiển thị phiên bản mới nhất của bài viết kèm nhãn **"(đã chỉnh sửa)"**.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Tải tệp tạm, tạo bài nháp và gửi bài ngoài nhóm (`POST /attachments`, `POST /posts`, `POST /posts/{id}/submit`)

Trình bày luồng chuẩn đồng bộ từ lúc tải tệp tạm lên kho lưu trữ, tạo bài nháp kèm phân loại Chủ đề/Tag, đến lúc gửi bài chuyển sang trạng thái chờ quét AI (`PENDING_SCAN`). *(Luồng gợi ý Chủ đề `POST /posts/{id}/topic-suggestions` qua `PostController` → `TopicSuggestionService` → `AiService` được đặc tả chi tiết ở [`M03_common/detail.md §5.2`](../M03_common/detail.md#52-tuần-tự-server-dùng-chung--tải-tệp-tạm-gợi-ý-chủ-đề-và-tạo-nháp)).*

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant AC as AttachmentController
    participant AS as AttachmentServiceImpl
    participant UR as PostAttachmentUploadRepository
    participant PC as PostController
    participant WC as ContentWorkflowController
    participant WS as ContentWorkflowServiceImpl
    participant PS as PostServiceImpl
    participant PR as PostRepository
    participant P as Post
    participant CS as ClassificationService

    HTTP->>AC: POST /api/v1/attachments (multipart file)
    AC->>AS: uploadTemp(userId, file)
    Note over AS: Kiểm MIME/dung lượng và tải Cloudinary ngoài giao dịch DB
    AS->>UR: save(PostAttachmentUpload.create(userId, stored, now))
    UR-->>AS: PostAttachmentUpload (managed)
    AS-->>AC: UploadView(uploadId, url, fileName, fileSize, kind)
    AC-->>HTTP: 201 Created UploadView

    HTTP->>PC: POST /api/v1/posts (PostDraftRequest, groupId=null)
    PC->>PS: createDraft(authorId, draft)
    Note over PS: Mở @Transactional, kiểm mức cảnh cáo và dữ liệu nháp hợp lệ
    PS->>P: Post.createDraft(authorId, draft, now)
    PS->>PR: save(post)
    PR-->>PS: Post (id đã sinh, managed)
    PS->>AS: syncAttachments(postId, authorId, keep=[], add=uploadIds)
    AS-->>PS: List(PostAttachment)
    PS->>CS: assignToPost(postId, topicIds, tagNames, submitting=false)
    CS-->>PS: inactiveTagTexts
    PS->>P: setInactiveTagText(inactiveTagTexts)
    Note over PS,P: Commit TX -> flush Post, PostAttachment, Poll, PostTopic, PostTag
    PS-->>PC: PostDraftResponse(id, DRAFT, updatedAt)
    PC-->>HTTP: 201 Created PostDraftResponse

    HTTP->>WC: POST /api/v1/posts/{postId}/submit
    WC->>WS: submitPost(actor, postId)
    Note over WS: Mở giao dịch TransactionTemplate.execute
    WS->>PS: submit(actor, postId)
    PS->>PR: findById(postId)
    PR-->>PS: Post (managed)
    Note over PS: Kiểm quyền tác giả, 1-3 Topic hoạt động và ghi TopicSuggestionFeedback
    PS->>P: markPendingScan(now)
    Note over P: Đặt publishState=PENDING, isInReviewQueue=false
    PS-->>WS: SubmitOutcome(PENDING_SCAN)
    Note over WS,P: Commit TransactionTemplate -> Hibernate dirty-checking flush Post
    WS-->>WC: SubmitPostResponse(postId, PENDING, PENDING_SCAN)
    WC-->>HTTP: 200 OK SubmitPostResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tải tệp tạm, tạo nháp và gửi bài ngoài nhóm](diagrams/M03-nongroup-report-server-submit-sequence.svg)](diagrams/M03-nongroup-report-server-submit-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tải tệp tạm:** `Client` gửi `POST /api/v1/attachments` kèm tệp multipart tới `AttachmentController` (đã qua cổng bảo mật chung xác thực phiên).
2. **Gọi dịch vụ tải tệp tạm:** `AttachmentController` trích `userId` từ phiên hiện tại và gọi `AttachmentServiceImpl.uploadTemp(userId, file)`; dịch vụ kiểm tra MIME/magic bytes/dung lượng và đẩy tệp lên Cloudinary ngoài giao dịch DB.
3. **Lưu bản ghi tệp tạm vào CSDL:** `AttachmentServiceImpl` khởi tạo `PostAttachmentUpload.create(userId, stored, now)` (với `usedAt = null`) và lưu qua `PostAttachmentUploadRepository.save(...)` để xác minh quyền sở hữu khi gắn bài.
4. **Nhận entity tệp tạm đã lưu:** `PostAttachmentUploadRepository` trả về `PostAttachmentUpload` đã có `uploadId`.
5. **Đóng gói DTO `UploadView`:** `AttachmentServiceImpl` trả `UploadView(uploadId, url, fileName, fileSize, kind)` về `AttachmentController`.
6. **Phản hồi tạo tệp tạm thành công:** `AttachmentController` trả `201 Created UploadView` về cho `Client`.
7. **Tiếp nhận yêu cầu tạo bài nháp ngoài nhóm:** `Client` gửi `POST /api/v1/posts` với `groupId = null` và `isAnonymous = false` tới `PostController`.
8. **Bắt đầu giao dịch tạo bài nháp:** `PostController` gọi `PostServiceImpl.createDraft(authorId, draft)` bên trong `@Transactional`; service xác nhận tác giả không bị hạn chế đăng bài và dữ liệu nháp hợp lệ.
9. **Khởi tạo thực thể `Post` ở trạng thái nháp:** `PostServiceImpl` gọi factory miền `Post.createDraft(authorId, draft, now)` khởi tạo `publishState = DRAFT`, `modState = NORMAL`, `lockLevel = NONE`.
10. **Lưu bản ghi `Post` để sinh khóa chính:** `PostServiceImpl` gọi `PostRepository.save(post)`.
11. **Nhận thực thể `Post` managed kèm `id`:** `PostRepository` trả về `Post` đã có `id` làm khóa ngoại cho các thực thể con.
12. **Gắn tệp tạm vào bài viết:** `PostServiceImpl` gọi `AttachmentServiceImpl.syncAttachments(postId, authorId, keep=[], add=uploadIds)` để kiểm tra quyền sở hữu tệp tạm, tạo `PostAttachment` và đánh dấu `usedAt = now`.
13. **Nhận danh sách tệp đã gắn:** `AttachmentServiceImpl` trả `List<PostAttachment>` về cho `PostServiceImpl`.
14. **Gắn Chủ đề và Tag cho bài nháp:** `PostServiceImpl` gọi `ClassificationService.assignToPost(postId, topicIds, tagNames, submitting=false)` để liên kết 0–3 Chủ đề và tối đa 5 Tag, đồng thời tách riêng các tên Tag đang bị vô hiệu hóa.
15. **Nhận danh sách Tag đang vô hiệu hóa dạng chữ thường:** `ClassificationService` trả `inactiveTagTexts` về cho `PostServiceImpl`.
16. **Lưu văn bản Tag vô hiệu hóa lên `Post`:** `PostServiceImpl` gọi `Post.setInactiveTagText(inactiveTagTexts)` để lưu vào cột `posts.inactive_tag_text`.
17. **Commit giao dịch và trả `PostDraftResponse`:** Giao dịch `@Transactional` commit, flush đồng thời `Post`, `PostAttachment`, `Poll`, `PostTopic` và `PostTag`; `PostServiceImpl` trả `PostDraftResponse` về `PostController`.
18. **Phản hồi tạo nháp thành công:** `PostController` trả `201 Created PostDraftResponse` về cho `Client`.
19. **Tiếp nhận lệnh gửi bài ngoài nhóm:** `Client` gửi `POST /api/v1/posts/{postId}/submit` tới `ContentWorkflowController`.
20. **Gọi lớp điều phối workflow ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.submitPost(actor, postId)`; lớp điều phối mở một giao dịch riêng bằng `TransactionTemplate.execute(...)`.
21. **Ủy thác xử lý gửi bài cho `PostServiceImpl`:** `ContentWorkflowServiceImpl` gọi `PostServiceImpl.submit(actor, postId)` trong giao dịch.
22. **Tải bản ghi `Post` hiện hành:** `PostServiceImpl` gọi `PostRepository.findById(postId)`.
23. **Nhận entity `Post` managed:** `PostRepository` trả `Post` đã được Hibernate hydrate; `PostServiceImpl` kiểm tra tác giả, điều kiện 1–3 Chủ đề hoạt động và ghi nhận phản hồi gợi ý Chủ đề (`TopicSuggestionFeedback`).
24. **Chuyển trạng thái bài sang chờ quét AI:** `PostServiceImpl` gọi `Post.markPendingScan(now)` đặt `publishState = PENDING` và `isInReviewQueue = false` để `PostScanJob` nhặt ở chu kỳ 5 giây tiếp theo.
25. **Trả gói `SubmitOutcome(PENDING_SCAN)`:** `PostServiceImpl` trả kết quả về `ContentWorkflowServiceImpl`; `TransactionTemplate` kết thúc và Hibernate dirty-checking flush cập nhật `Post` rồi commit.
26. **Đóng gói DTO `SubmitPostResponse`:** `ContentWorkflowServiceImpl` trả `SubmitPostResponse(postId, PENDING, PENDING_SCAN)` về cho `ContentWorkflowController`.
27. **Phản hồi gửi bài thành công:** `ContentWorkflowController` trả `200 OK SubmitPostResponse` về cho `Client` để điều hướng sang trang chi tiết hiển thị trạng thái đang kiểm duyệt.

<!-- sequence-steps:authored:end -->

##### 2. Quét AI bất đồng bộ và xuất bản bài viết (`PostScanJob`)

Trình bày luồng chuẩn của tác vụ nền `PostScanJob` khi nội dung bài viết đạt mức sạch (`score < 0.5`): nhặt lô bài chờ quét, gọi `AiService.scan` ngoài giao dịch DB, mở `TransactionTemplate` để xuất bản bài viết và lưu thông báo nguyên tử, rồi đẩy SSE `post.scan-completed` sau khi commit.

```mermaid
sequenceDiagram
    autonumber
    participant J as PostScanJob
    participant SS as PostScanServiceImpl
    participant PR as PostRepository
    participant AI as AiService
    participant WS as ContentWorkflowServiceImpl
    participant P as Post
    participant NS as NotificationService
    participant SSE as SseService

    J->>SS: pickTasks(BATCH)
    SS->>PR: findPendingUnclaimedAndRescan(BATCH)
    PR-->>SS: List(Post) -> đóng gói List(ScanTask)
    SS-->>J: List(ScanTask)

    loop Với từng ScanTask t
        Note over J,AI: Gọi AI ngoài giao dịch DB để không giữ connection pool
        J->>SS: callAi(t)
        SS->>AI: scan(scanInput, AiSubject.post(t.postId))
        AI-->>SS: ModerationResult(CLEAN, score < 0.5) + lưu 1 AiDecisionLog
        SS-->>J: ScanCall(SCORED, CLEAN, score)

        Note over J,NS: Mở giao dịch DB riêng qua TransactionTemplate.execute
        J->>WS: applyScan(t, call)
        WS->>SS: apply(t, call)
        SS->>PR: findById(t.postId)
        PR-->>SS: Post (managed, khớp snapshot updatedAt)
        SS->>P: publish(score, now)
        Note over P: Đặt publishState=PUBLISHED, publishedAt=now, needsEmbedding=true
        SS-->>WS: ScanApplied(PUBLISHED, firstPublish=true)
        WS->>NS: notify(POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST)
        NS-->>WS: void
        Note over WS,P: Commit TransactionTemplate -> flush Post và Notification
        WS-->>J: ScanApplied(PUBLISHED)

        Note over J,SSE: Gọi SAU COMMIT ngoài giao dịch DB
        J->>WS: pushScanCompleted(applied)
        WS->>SSE: push(authorId, 'post.scan-completed', { postId, PUBLISHED })
        WS->>SSE: push('notification.created' và 'notification.unread-count')
    end
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — PostScanJob quét AI và xuất bản bài ngoài nhóm](diagrams/M03-nongroup-report-server-scan-sequence.svg)](diagrams/M03-nongroup-report-server-scan-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ nhặt bài chờ quét:** Cứ mỗi 5 giây (`@Scheduled(fixedDelay = 5_000)`), `PostScanJob` gọi `PostScanServiceImpl.pickTasks(BATCH)` để lấy lô bài viết đang chờ kiểm duyệt AI.
2. **Truy vấn các bài chờ quét theo chỉ mục:** `PostScanServiceImpl` gọi `PostRepository.findPendingUnclaimedAndRescan(BATCH)` lấy các bài `PENDING` chưa vào hàng chờ.
3. **Đóng gói danh sách `ScanTask`:** `PostRepository` trả về danh sách `Post` để dựng `List<ScanTask>` gồm tiêu đề, văn bản thuần, nội dung poll, URL ảnh (không gửi tài liệu) và mốc snapshot `updatedAt`.
4. **Trả lô `ScanTask` về job:** `PostScanServiceImpl` trả `List<ScanTask>` cho `PostScanJob` xử lý lần lượt từng bài `t`.
5. **Gọi kiểm duyệt AI ngoài giao dịch DB:** Trong vòng lặp từng tác vụ `t`, `PostScanJob` gọi `PostScanServiceImpl.callAi(t)` bên ngoài giao dịch DB để không giữ connection pool khi chờ phản hồi OpenAI.
6. **Gửi nội dung tới `AiService`:** `PostScanServiceImpl` gọi `AiService.scan(scanInput, AiSubject.post(t.postId))`.
7. **Nhận kết quả kiểm duyệt sạch và lưu nhật ký AI:** `AiService` gọi OpenAI Moderation, tính điểm `score < 0.5` (`CLEAN`), lưu đúng 1 bản ghi `AiDecisionLog` và trả `ModerationResult(CLEAN, score)` về `PostScanServiceImpl`.
8. **Trả gói `ScanCall` về job:** `PostScanServiceImpl` trả `ScanCall(SCORED, CLEAN, score)` cho `PostScanJob`.
9. **Mở giao dịch DB riêng để áp kết quả:** `PostScanJob` gọi `ContentWorkflowServiceImpl.applyScan(t, call)` bọc trong `TransactionTemplate.execute(...)`.
10. **Ủy thác áp kết quả quét lên thực thể `Post`:** `ContentWorkflowServiceImpl` gọi `PostScanServiceImpl.apply(t, call)`.
11. **Đọc lại bản ghi `Post` hiện hành:** `PostScanServiceImpl` gọi `PostRepository.findById(t.postId)` để đối chiếu snapshot `updatedAt` bảo đảm bài chưa bị sửa tiếp trong lúc quét.
12. **Nhận entity `Post` khớp snapshot:** `PostRepository` trả `Post` ở trạng thái managed.
13. **Thực thi hàm miền xuất bản bài viết:** `PostScanServiceImpl` gọi `Post.publish(score, now)` chuyển `publishState = PUBLISHED`, ghi `publishedAt = now` cho lần công khai đầu tiên và bật `needsEmbedding = true`.
14. **Trả `ScanApplied(PUBLISHED)` về lớp điều phối:** `PostScanServiceImpl` trả `ScanApplied(PUBLISHED, firstPublish = true)` cho `ContentWorkflowServiceImpl`.
15. **Lưu các thông báo xuất bản trong cùng giao dịch:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu `POST_PUBLISHED` cho tác giả, `MENTION` cho các tài khoản được nhắc và `FOLLOWED_USER_NEW_POST` cho các follower hợp lệ.
16. **Hoàn tất lưu thông báo:** `NotificationService` xác nhận đã lưu các bản ghi thông báo vào persistence context.
17. **Commit giao dịch và trả kết quả về job:** `TransactionTemplate` commit đồng thời `Post` và `Notification` vào PostgreSQL rồi trả `ScanApplied(PUBLISHED)` về `PostScanJob`.
18. **Kích hoạt đẩy SSE sau khi commit:** Chỉ sau khi DB đã commit thành công, `PostScanJob` gọi `ContentWorkflowServiceImpl.pushScanCompleted(applied)` ngoài giao dịch DB.
19. **Đẩy sự kiện `post.scan-completed` tới trình duyệt tác giả:** `ContentWorkflowServiceImpl` gọi `SseService.push(authorId, 'post.scan-completed', { postId, PUBLISHED })` giúp `PostDetailPage` tự làm mới trạng thái ngay lập tức.
20. **Đẩy sự kiện thông báo thời gian thực:** `ContentWorkflowServiceImpl` tiếp tục gọi `SseService.push` gửi `notification.created` và `notification.unread-count` cho các người nhận có thông báo mới.

<!-- sequence-steps:authored:end -->

##### 3. Sửa bài đã đăng và đặt quét lại ngầm (`PUT /api/v1/posts/{id}`)

Trình bày luồng chuẩn khi tác giả chỉnh sửa bài viết ngoài nhóm đang ở trạng thái `PUBLISHED`: chụp lịch sử `PostRevision` trước khi ghi đè, cập nhật nội dung và phân loại, đặt `rescan_requested_at` (vẫn giữ nguyên `PUBLISHED`), lưu thông báo `@mention` mới (nếu có) và đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant WC as ContentWorkflowController
    participant WS as ContentWorkflowServiceImpl
    participant PS as PostServiceImpl
    participant PR as PostRepository
    participant RR as PostRevisionRepository
    participant P as Post
    participant CS as ClassificationService
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>WC: PUT /api/v1/posts/{postId} (PostDraftRequest)
    WC->>WS: updatePost(actor, postId, draft)
    Note over WS: Mở giao dịch TransactionTemplate.execute
    WS->>PS: update(actor, postId, draft)
    PS->>PR: findById(postId)
    PR-->>PS: Post (managed, publishState=PUBLISHED)
    PS->>RR: save(PostRevision.snapshotOf(post, now))
    RR-->>PS: PostRevision (lưu title và content cũ)
    PS->>P: applyEdit(title, content, gradeLevel, now)
    Note over P: Cập nhật nội dung và updatedAt, giữ nguyên createdAt và lockLevel
    PS->>CS: assignToPost(postId, topicIds, tagNames, submitting=true)
    CS-->>PS: inactiveTagTexts
    PS->>P: setInactiveTagText(inactiveTagTexts)
    PS->>P: requestRescan(now)
    Note over P: Đặt rescan_requested_at=now, giữ nguyên PUBLISHED chờ PostScanJob
    PS-->>WS: UpdateOutcome(postView, newlyMentionedIds)
    WS->>NS: notify(newlyMentionedIds, MENTION)
    NS-->>WS: void
    Note over WS,P: Commit TransactionTemplate -> flush Post, PostRevision và Notification
    WS->>SSE: push('notification.created' sau commit cho người mới được nhắc)
    WS-->>WC: PostDraftResponse(id, PUBLISHED, updatedAt)
    WC-->>HTTP: 200 OK PostDraftResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — sửa bài đã đăng ngoài nhóm](diagrams/M03-nongroup-report-server-edit-sequence.svg)](diagrams/M03-nongroup-report-server-edit-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu sửa bài đã đăng:** `Client` gửi `PUT /api/v1/posts/{postId}` kèm dữ liệu chỉnh sửa tới `ContentWorkflowController`.
2. **Gọi dịch vụ điều phối cập nhật ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.updatePost(actor, postId, draft)`; lớp điều phối mở giao dịch DB qua `TransactionTemplate.execute(...)`.
3. **Ủy thác xử lý chỉnh sửa cho `PostServiceImpl`:** `ContentWorkflowServiceImpl` gọi `PostServiceImpl.update(actor, postId, draft)`.
4. **Đọc bản ghi `Post` hiện hành:** `PostServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra quyền tác giả và trạng thái sửa hợp lệ.
5. **Nhận entity `Post` managed đang `PUBLISHED`:** `PostRepository` trả về thực thể `Post` đang mang `title` và `content` trước khi sửa.
6. **Chụp lịch sử phiên bản `PostRevision` trước khi ghi đè:** Vì bài đã từng gửi (`publishState != DRAFT`), `PostServiceImpl` tạo `PostRevision.snapshotOf(post, now)` lưu nguyên `title` và `content` cũ rồi gọi `PostRevisionRepository.save(...)` (`BR-M03-27`).
7. **Nhận bản ghi `PostRevision` đã lưu:** `PostRevisionRepository` xác nhận lưu snapshot lịch sử trong cùng giao dịch.
8. **Áp dụng nội dung mới lên `Post`:** `PostServiceImpl` gọi `Post.applyEdit(title, content, gradeLevel, now)` cập nhật nội dung, `updatedAt = now`, đồng bộ tệp/mention và vô hiệu hóa tóm tắt AI cũ trong khi giữ nguyên `createdAt` và `lockLevel`.
9. **Đồng bộ phân loại Chủ đề và Tag khi sửa bài đã gửi:** `PostServiceImpl` gọi `ClassificationService.assignToPost(postId, topicIds, tagNames, submitting=true)` xác thực 1–3 Chủ đề hoạt động và cập nhật Tag (kèm ghi phản hồi gợi ý nếu khớp hash).
10. **Nhận danh sách văn bản Tag đang vô hiệu hóa:** `ClassificationService` trả `inactiveTagTexts` về `PostServiceImpl`.
11. **Cập nhật cột `inactive_tag_text` trên bài viết:** `PostServiceImpl` gọi `Post.setInactiveTagText(inactiveTagTexts)`.
12. **Đặt mốc yêu cầu quét lại ngầm:** Với bài `PUBLISHED` (tác giả không phải `ADMIN`, AI bật), `PostServiceImpl` gọi `Post.requestRescan(now)` gán `rescan_requested_at = now` mà vẫn giữ nguyên `publishState = PUBLISHED` hiển thị nội dung mới (`BR-M03-26`).
13. **Trả gói `UpdateOutcome` về lớp điều phối:** `PostServiceImpl` trả `UpdateOutcome(postView, newlyMentionedIds)` về `ContentWorkflowServiceImpl`.
14. **Lưu thông báo cho các tài khoản mới được `@mention`:** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `NotificationService.notify(newlyMentionedIds, MENTION)` chỉ gửi cho người mới được thêm vào bài (`DEC-153`).
15. **Hoàn tất lưu thông báo:** `NotificationService` trả `void`; `TransactionTemplate` kết thúc và commit đồng thời `Post`, `PostRevision`, phân loại và `Notification`.
16. **Đẩy SSE thông báo sau commit:** Ngoài giao dịch DB, `ContentWorkflowServiceImpl` gọi `SseService.push` gửi thông báo thời gian thực tới các người mới được nhắc.
17. **Trả DTO `PostDraftResponse` về controller:** `ContentWorkflowServiceImpl` trả `PostDraftResponse(id, PUBLISHED, updatedAt)` cho `ContentWorkflowController`.
18. **Phản hồi cập nhật thành công:** `ContentWorkflowController` trả `200 OK PostDraftResponse` về cho `Client` để chuyển về trang chi tiết hiển thị nội dung mới kèm nhãn `(đã chỉnh sửa)`.

<!-- sequence-steps:authored:end -->
