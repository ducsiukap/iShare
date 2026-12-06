<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.3. M03 — Tạo, lưu nháp, gửi đăng và sửa bài viết trong nhóm

- **Tác nhân:** `ACT-002` (Thành viên / Group Mod / `OWNER` nhóm), `ACT-003` (Mod/Admin là thành viên hoặc `OWNER` nhóm; `ADMIN` vượt công tắc `GROUP_ENABLED` theo `FR-M11-17.03` và miễn quét AI theo `BR-M03-51`, nhưng vẫn qua duyệt trước của nhóm nếu không là `OWNER` theo `FR-M11-12.06`), và tác nhân hỗ trợ `ACT-006` (OpenAI qua module `ai`).
- **Kích hoạt và phạm vi:** Thành viên mở trang chi tiết nhóm (`SCR-M11-03`, `/g/:id`) bấm **"Đăng bài trong nhóm"** (`/write?group={id}`), hoặc mở lại bài nhóm của mình (`/p/:id/edit`) trên trình soạn (`SCR-M03-01`) để lưu nháp gắn `group_id` (tùy chọn `is_anonymous`), gửi bài hoặc sửa bài trong nhóm Public hoặc Private (`FR-M11-12`, `FR-M11-10.08/09`, `FR-M11-16`, `FR-M11-17`).
- **Kết quả nghiệp vụ:** Kiểm soát công tắc toàn cục `GROUP_ENABLED`, xác thực tư cách thành viên, trạng thái nhóm và quyền đăng ẩn danh qua điểm đảo chiều phụ thuộc `GroupPostPolicy`; bài gửi đi vào `PENDING_SCAN` để `PostScanJob` quét AI và áp ma trận nhóm (`PUBLISHED`, hàng chờ nhóm `isAwaitingGroupReview = true`, hàng chờ Mod hệ thống `isInReviewQueue = true` riêng cho `OWNER` nghi ngờ/lỗi AI, hoặc `REJECTED`); thông báo `FOLLOWED_USER_NEW_POST` được bỏ qua khi bài ẩn danh và lọc thành viên khi nhóm Private (`DEC-215`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M03 v1.10](../../../../../../../docs/specs/fr/FR-M03.md), [FR-M05 v1.7](../../../../../../../docs/specs/fr/FR-M05.md), [FR-M11 v1.3](../../../../../../../docs/specs/fr/FR-M11.md), đặc tả use case [US-M03 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M03.md), kịch bản [SC-M03 (Đang soạn)](../../../../../../../docs/specs/scenarios/M03/SC-M03.md), [Chi tiết dùng chung (`M03_common/detail.md`)](../M03_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.3.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung (layout, guard định tuyến, xác thực token, bộ lọc bảo mật `RequestGateFilter` / `AccountGate`, `ApiExceptionHandler`, dịch vụ phụ trợ `UserQueryService` / `AttachmentService` / `PollService` / `TopicSuggestionService` / `InteractionQueryService` / `AiFindingsService`, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md), [`detail.md`](detail.md#1-yêu-cầu-và-hợp-đồng-thiết-kế) và [`M03_common/detail.md`](../M03_common/detail.md#4-biểu-đồ-lớp-phía-client-dùng-chung).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng bài viết trong nhóm được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `GroupDetailPage` (`/g/:id`, `SCR-M11-03`): hiển thị thông tin nhóm và nút **"Đăng bài trong nhóm"** điều hướng sang `/write?group={groupId}`.
  - `PostEditorPage` (`/write?group={id}`, `/p/:id/edit`, `SCR-M03-01`): nạp `GroupView`, hiển thị banner tên nhóm và công tắc **"Đăng ẩn danh"** (`isAnonymous`) khi nhóm cho phép, điều phối lưu nháp, gửi bài và sửa bài nhóm.
  - `AttachmentUploader`, `TopicPicker` và `TagField`: các thành phần đính kèm tệp và phân loại Chủ đề/Tag tái sử dụng từ feature `post` và `topic`.
  - `PostDetailPage` (`/p/:id`, `SCR-M03-02`): hiển thị chi tiết bài viết nhóm (ẩn tên tác giả nếu `isAnonymous = true`), trạng thái `scanning` / chờ duyệt nhóm / `PUBLISHED` và tự làm mới khi nhận SSE `post.scan-completed`.
- **Tầng gọi API (`API`):**
  - `GroupApi`: cung cấp `getGroup(groupId)` để nạp ngữ cảnh quyền và cài đặt nhóm.
  - `PostApi` và `TopicApi`: cung cấp `getPost`, `createDraft`, `updatePost`, `submitPost`, `uploadTemp`, `getTopics` và `suggestTopics`.
  - `SharedApi` và `SharedSse`: lớp gửi HTTP/upload dùng chung (`apiFetch`, `apiUpload`) và hook nhận SSE (`useSseEvent`).
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `GroupView`, `PostDraftView`, `PostDetailView` và `SubmitPostView`.

```mermaid
classDiagram
    direction TB

    namespace View {
        class GroupDetailPage {
            +group: GroupView | null
            +handleOpenGroupComposer() void
        }

        class PostEditorPage {
            +groupBannerName: string
            +isAnonymous: boolean
            +title: string
            +contentJson: string
            -postId: number | null
            -groupId: number
            -groupContext: GroupView | null
            +handleSaveDraft() void
            +handleSubmitPost() void
            +handleSaveEdit() void
        }

        class AttachmentUploader {
            +items: AttachmentItem[]
            -keepAttachmentIds: number[]
            -addedUploadIds: number[]
            +onFilesSelected(files: File[]) void
        }

        class TopicPicker {
            +catalog: TopicRef[]
            +selectedTopicIds: number[]
            +onToggleTopic(topicId: number) void
            +onRequestSuggest() void
        }

        class TagField {
            +activeTags: string[]
            +disabledTagTexts: string[]
            +onAddTag(rawTag: string) void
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
        class GroupApi {
            +getGroup(groupId: number) Promise~GroupView~
        }

        class PostApi {
            +getPost(id: number) Promise~PostDetailView~
            +createDraft(input: PostDraftInput) Promise~PostDraftView~
            +updatePost(id: number, input: PostDraftInput) Promise~PostDraftView~
            +submitPost(id: number) Promise~SubmitPostView~
            +uploadTemp(file: File) Promise~UploadView~
        }

        class TopicApi {
            +getTopics() Promise~TopicRef[]~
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
        class GroupView {
            +id: number
            +name: string
            +privacy: GroupPrivacy
            +isPreApprovalOn: boolean
            +isAnonymousOn: boolean
            +modState: GroupModState
            +myRole: GroupRole
        }

        class PostDraftView {
            +id: number
            +groupId: number
            +isAnonymous: boolean
            +publishState: PublishState
            +inactiveTagText: string[]
            +updatedAt: string
        }

        class PostDetailView {
            +id: number
            +groupId: number
            +isAnonymous: boolean
            +title: string
            +content: string
            +publishState: PublishState
            +isAwaitingGroupReview: boolean
            +publishedAt: string | null
            +updatedAt: string
        }

        class SubmitPostView {
            +postId: number
            +publishState: PublishState
            +outcome: SubmitOutcome
            +publishedAt: string | null
        }
    }

    GroupDetailPage ..> PostEditorPage : điều hướng kèm groupId
    GroupDetailPage ..> GroupApi : đọc thông tin nhóm
    PostEditorPage *-- AttachmentUploader : quản lý tệp đính kèm
    PostEditorPage *-- TopicPicker : chọn và gợi ý Chủ đề
    PostEditorPage *-- TagField : gắn Tag
    PostEditorPage ..> GroupApi : nạp ngữ cảnh nhóm
    PostEditorPage ..> PostApi : tạo nháp, gửi và sửa bài
    PostEditorPage ..> TopicApi : nạp danh mục và gợi ý AI
    AttachmentUploader ..> PostApi : tải tệp tạm
    PostDetailPage ..> PostApi : đọc chi tiết bài viết
    PostDetailPage ..> SharedSse : nghe post.scan-completed
    GroupApi ..> SharedApi : gửi HTTP
    PostApi ..> SharedApi : gửi HTTP và multipart
    TopicApi ..> SharedApi : gửi HTTP
    GroupApi ..> GroupView : trả cấu hình nhóm
    PostApi ..> PostDraftView : trả kết quả lưu
    PostApi ..> PostDetailView : trả chi tiết bài nhóm
    PostApi ..> SubmitPostView : trả kết quả gửi bài
```

[![Biểu đồ lớp phía client — M03 bài viết trong nhóm](diagrams/M03-group-report-client-classes.svg)](diagrams/M03-group-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**, áp dụng cơ chế **đảo chiều phụ thuộc SPI (`GroupPostPolicy`)** để module `post` (tầng 4) không import trực tiếp module `group` (tầng 5):

- **Tầng giao tiếp API (`Controller`):**
  - `GroupController` (`/api/v1/groups`): tiếp nhận `getGroup(groupId)` nạp ngữ cảnh nhóm cho trình soạn.
  - `PostController` (`/api/v1/posts`): tiếp nhận `createDraft(request)` và `getPost(postId)`.
  - `ContentWorkflowController` (`/api/v1/posts`): tiếp nhận `submitPost(postId)` và `updatePost(postId, request)`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ContentWorkflowService` / `ContentWorkflowServiceImpl`: kiểm tra công tắc `GROUP_ENABLED` cho bài nhóm, điều phối `submitPost`, `updatePost`, `applyScan` trong `TransactionTemplate`, lọc thông báo follower theo quyền xem nhóm Private và ẩn danh, và đẩy SSE `post.scan-completed` sau commit.
  - `PostScanJob` (`<<Scheduled 5s>>`, thuộc `workflow.service.impl`): tác vụ nền chạy mỗi 5 giây nhặt bài chờ quét (không kiểm cờ `GROUP_ENABLED`), gọi AI ngoài giao dịch và áp ma trận nhóm sau khi có kết quả.
  - `PostService` / `PostServiceImpl` và `PostScanService` / `PostScanServiceImpl`: xử lý lưu nháp, gửi bài, sửa bài (chụp `PostRevision`) và áp kết quả quét AI thông qua SPI `GroupPostPolicy`.
  - `GroupPostPolicy` / `GroupPostPolicyImpl`: cổng đảo chiều cốt lõi (`evaluate`, `canView`, `canEditOwnContent`, `canSeeAnonymousAuthor`) — interface đặt tại `post`, cài đặt đặt tại `group` truy vấn `GroupRepository` và `GroupMemberRepository`.
  - Các cổng dịch vụ liên module: `FeatureSwitchService`, `GroupQueryService`, `ClassificationService`, `AiService`, `NotificationService` và `SseService`.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `PostRepository`, `PostRevisionRepository`, `GroupRepository` và `GroupMemberRepository`.
- **Tầng thực thể (`Entities`):**
  - `Post` (mang `groupId`, `isAnonymous`, `isAwaitingGroupReview`, `isInReviewQueue` cùng các phương thức miền), `PostRevision`, `Group` và `GroupMember`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class GroupController {
            -featureSwitchService: FeatureSwitchService
            -groupQueryService: GroupQueryService
            +getGroup(groupId: long) GroupView
        }

        class PostController {
            -featureSwitchService: FeatureSwitchService
            -postService: PostService
            +createDraft(request: PostDraftRequest) PostDraftResponse
            +getPost(postId: long) PostDetailResponse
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
            -featureSwitchService: FeatureSwitchService
            -postService: PostService
            -postScanService: PostScanService
            -groupQueryService: GroupQueryService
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
            -groupPostPolicy: GroupPostPolicy
            -classificationService: ClassificationService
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
            -groupPostPolicy: GroupPostPolicy
            -aiService: AiService
            +pickTasks(batchSize: int) List~ScanTask~
            +callAi(task: ScanTask) ScanCall
            +apply(task: ScanTask, call: ScanCall) ScanApplied
        }

        class GroupPostPolicy {
            <<interface SPI>>
            +evaluate(userId: long, groupId: long) GroupPostContext
            +canView(viewerId: long, groupId: long) boolean
            +canEditOwnContent(userId: long, groupId: long) boolean
            +canSeeAnonymousAuthor(viewerId: long, groupId: long) boolean
        }

        class GroupPostPolicyImpl {
            -groupRepository: GroupRepository
            -groupMemberRepository: GroupMemberRepository
            +evaluate(userId: long, groupId: long) GroupPostContext
            +canView(viewerId: long, groupId: long) boolean
            +canEditOwnContent(userId: long, groupId: long) boolean
            +canSeeAnonymousAuthor(viewerId: long, groupId: long) boolean
        }

        class FeatureSwitchService {
            <<interface>>
            +requireOn(name: ConfigSwitchName, actor: CurrentUser) void
            +isAiOn(moduleSwitch: ConfigSwitchName) boolean
        }

        class GroupQueryService {
            <<interface>>
            +findGroup(groupId: long) Optional~GroupRef~
            +isMember(userId: long, groupId: long) boolean
        }

        class ClassificationService {
            <<interface>>
            +assignToPost(postId: long, topicIds: List~Long~, tagNames: List~String~, submitting: boolean) List~String~
        }

        class AiService {
            <<interface>>
            +scan(input: ScanInput, subject: AiSubject) ModerationResult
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

        class GroupRepository {
            <<interface>>
            +findById(groupId: Long) Optional~Group~
        }

        class GroupMemberRepository {
            <<interface>>
            +findByGroupIdAndUserId(groupId: Long, userId: Long) Optional~GroupMember~
            +existsByGroupIdAndUserId(groupId: Long, userId: Long) boolean
        }
    }

    namespace Entities {
        class Post {
            -id: Long
            -authorId: Long
            -groupId: Long
            -title: String
            -content: String
            -publishState: PublishState
            -modState: ModState
            -isAnonymous: boolean
            -isInReviewQueue: boolean
            -isAwaitingGroupReview: boolean
            -rescanRequestedAt: Instant
            -publishedAt: Instant
            +createDraft(authorId: long, groupId: long, draft: PostDraft, now: Instant) Post
            +applyEdit(title: String, content: String, grade: GradeLevel, now: Instant) void
            +markPendingScan(now: Instant) void
            +enterGroupReviewQueue(score: Double) void
            +publish(score: Double, now: Instant) boolean
            +requestRescan(now: Instant) void
        }

        class PostRevision {
            -id: Long
            -postId: Long
            -title: String
            -content: String
            -editedAt: Instant
        }

        class Group {
            -id: Long
            -name: String
            -privacy: GroupPrivacy
            -isPreApprovalOn: boolean
            -isAnonymousOn: boolean
            -modState: GroupModState
            -isDeleted: boolean
        }

        class GroupMember {
            -id: Long
            -groupId: Long
            -userId: Long
            -role: GroupRole
            -joinedAt: Instant
        }
    }

    GroupController --> FeatureSwitchService : kiểm cờ nhóm
    GroupController --> GroupQueryService : đọc thông tin nhóm
    PostController --> FeatureSwitchService : kiểm cờ nhóm
    PostController --> PostService : tạo nháp và đọc bài
    ContentWorkflowController --> ContentWorkflowService : gửi và sửa bài
    PostScanJob --> PostScanService : nhặt lô và gọi AI
    PostScanJob --> ContentWorkflowService : áp kết quả và đẩy SSE

    ContentWorkflowService <|.. ContentWorkflowServiceImpl
    PostService <|.. PostServiceImpl
    PostScanService <|.. PostScanServiceImpl
    GroupPostPolicy <|.. GroupPostPolicyImpl

    ContentWorkflowServiceImpl --> FeatureSwitchService : kiểm cờ GROUP_ENABLED
    ContentWorkflowServiceImpl --> PostService : thực thi gửi và sửa
    ContentWorkflowServiceImpl --> PostScanService : áp kết quả quét
    ContentWorkflowServiceImpl --> GroupQueryService : lọc thành viên Private
    ContentWorkflowServiceImpl --> NotificationService : lưu thông báo trong TX
    ContentWorkflowServiceImpl --> SseService : đẩy SSE sau commit

    PostServiceImpl --> PostRepository : đọc và lưu bài
    PostServiceImpl --> PostRevisionRepository : lưu lịch sử sửa
    PostServiceImpl --> GroupPostPolicy : đánh giá quyền nhóm SPI
    PostServiceImpl --> ClassificationService : gắn Chủ đề và Tag
    PostServiceImpl ..> Post : chuyển trạng thái miền

    PostScanServiceImpl --> PostRepository : truy vấn lô cần quét
    PostScanServiceImpl --> GroupPostPolicy : áp ma trận nhóm SPI
    PostScanServiceImpl --> AiService : quét kiểm duyệt
    PostScanServiceImpl ..> Post : duyệt nhóm hoặc xuất bản

    GroupPostPolicyImpl --> GroupRepository : đọc cấu hình nhóm
    GroupPostPolicyImpl --> GroupMemberRepository : đọc tư cách thành viên
    PostRepository ..> Post : quản lý
    PostRevisionRepository ..> PostRevision : lưu trữ
    GroupRepository ..> Group : quản lý
    GroupMemberRepository ..> GroupMember : quản lý
    Group "1" o-- "1..*" GroupMember : R-M11-03
    Group "0..1" o-- "0..*" Post : R-M03-06
    Post "1" o-- "0..*" PostRevision : R-M03-04
```

[![Biểu đồ lớp phía server — M03 bài viết trong nhóm](diagrams/M03-group-report-server-classes.svg)](diagrams/M03-group-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Cờ `GROUP_ENABLED = OFF` chặn mọi thao tác tạo/gửi/sửa bài nhóm với `403 FEATURE_DISABLED` trừ `ADMIN` (`FR-M11-17.03`), nhưng không chặn `PostScanJob` xử lý bài đã gửi (`IMP-G01`); `ADMIN` không phải `OWNER` vẫn qua hàng chờ duyệt nhóm khi `isPreApprovalOn = true` (`FR-M11-12.06`); `OWNER` nghi ngờ AI `[0.5, 0.9)` hoặc lỗi AI vào hàng chờ Mod hệ thống (`isInReviewQueue = true`, `FR-M11-12.18`); bài ẩn danh không gửi `FOLLOWED_USER_NEW_POST` (`BR-M11-16`) và bài nhóm Private chỉ gửi cho follower là thành viên nhóm (`BR-M11-14`, `DEC-215`).
- **Đề xuất thiết kế đã ghi nhận:** Kiểm tra cờ `GROUP_ENABLED` tập trung ở controller/workflow (`POST /posts`, `PUT /posts/{id}`, `POST /posts/{id}/submit`); khi xảy ra race condition nhóm bị khóa/xóa hoặc tác giả bị kick giữa lúc `PostScanJob` đang chạy (`IMP-G05`), thu hồi an toàn về `DRAFT` thay vì xuất bản; phân tách thông điệp trên `SCR-M03-02` giữa hàng chờ quản trị nhóm và hàng chờ Mod hệ thống.
- **Phụ thuộc DB/CD và FE chờ cập nhật:** Kế thừa delta `DB-M03`/`CD-M03` (`rescan_requested_at`, `inactive_tag_text`, `post_attachment_uploads`), `DB-M05`/`CD-M05` (`topic_suggestions.content_hash`), xác nhận cột `posts.group_holder_id` (`R-M11-09`) và bổ sung `'post.scan-completed'` vào `source/frontend/src/shared/sse.ts`.

### 5.3.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.3.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, các nhánh ngoại lệ (`403 FEATURE_DISABLED`, `403 GROUP_LOCKED`, `403`/`404` mất tư cách thành viên hoặc rời nhóm Private, `400` bật ẩn danh khi nhóm tắt, điểm AI `[0.5, 0.9)` hoặc `≥ 0.9`, thử lại OpenAI sau 2 giây, bỏ qua kết quả lệch snapshot `SKIPPED` và rollback khi lỗi lưu thông báo) cùng ma trận kiểm chứng `SC-M03-004 E18–E33` và `FR-M11` được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự) và [`M03_common/detail.md`](../M03_common/detail.md#5-sơ-đồ-tuần-tự-dùng-chung-client--server).

#### Phía client

Trình bày luồng chuẩn của thành viên/Owner từ trang nhóm `SCR-M11-03` vào `PostEditorPage` (`SCR-M03-01`), nạp ngữ cảnh nhóm và bật/tắt tùy chọn đăng ẩn danh, lưu nháp gắn `groupId`, gửi bài (`PENDING_SCAN`), nhận SSE `post.scan-completed` trên `PostDetailPage` (`SCR-M03-02`) và sửa bài đã đăng trong nhóm.

```mermaid
sequenceDiagram
    autonumber
    actor M as Thành viên / Owner
    participant GP as GroupDetailPage
    participant E as PostEditorPage
    participant GA as GroupApi
    participant PA as PostApi
    participant H as SharedApi
    participant S as Server
    participant D as PostDetailPage
    participant SSE as SharedSse

    M->>GP: Mở /g/{groupId} và bấm Đăng bài trong nhóm
    GP->>E: Điều hướng sang /write?group={groupId}
    E->>GA: getGroup(groupId)
    GA->>H: apiFetch('/groups/' + groupId, GET)
    H->>S: GET /api/v1/groups/{groupId}
    S-->>H: 200 OK GroupView(name, privacy, isPreApprovalOn, isAnonymousOn, myRole)
    H-->>E: Hiện banner Đăng trong nhóm và Switch Đăng ẩn danh (khi isAnonymousOn=true)

    M->>E: Soạn nội dung, chọn Chủ đề, bật/tắt isAnonymous và bấm Lưu nháp
    E->>PA: createDraft(payload + groupId + isAnonymous)
    PA->>H: apiFetch('/posts', POST, body)
    H->>S: POST /api/v1/posts
    S-->>H: 201 Created PostDraftView(id, groupId, isAnonymous, DRAFT)
    H-->>E: Lưu postId và hiển thị mốc đã lưu nháp

    M->>E: Bấm Gửi bài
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
    S-->>SSE: SSE post.scan-completed(postId, publishState, outcome)
    SSE-->>D: onScanCompletedSse -> làm mới chi tiết bài nhóm
    D->>S: GET /api/v1/posts/{id}
    S-->>D: 200 OK PostDetailView(PUBLISHED hoặc isAwaitingGroupReview=true) -> cập nhật giao diện

    M->>E: Mở /p/{postId}/edit, sửa nội dung và bấm Lưu thay đổi
    E->>PA: updatePost(postId, updatedPayload)
    PA->>H: apiFetch('/posts/' + postId, PUT, body)
    H->>S: PUT /api/v1/posts/{id}
    S-->>H: 200 OK PostDraftView(updatedAt, PUBLISHED)
    H-->>E: Điều hướng về /p/{postId}
    E->>D: Hiển thị nội dung mới của bài nhóm kèm nhãn (đã chỉnh sửa)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M03 bài viết trong nhóm](diagrams/M03-group-report-client-sequence.svg)](diagrams/M03-group-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt soạn bài từ trang nhóm:** Thành viên hoặc `OWNER` đang xem trang chi tiết nhóm `/g/{groupId}` (`GroupDetailPage`, `SCR-M11-03`) bấm nút **"Đăng bài trong nhóm"**.
2. **Điều hướng sang trình soạn kèm tham số `groupId`:** `GroupDetailPage` chuyển hướng sang `/write?group={groupId}` trên `PostEditorPage` (`SCR-M03-01`).
3. **Yêu cầu nạp thông tin cấu hình nhóm:** `PostEditorPage` gọi `GroupApi.getGroup(groupId)` để lấy tên nhóm, chế độ riêng tư, cờ duyệt trước, cờ đăng ẩn danh và vai trò của người dùng trong nhóm.
4. **Đóng gói request đọc nhóm qua lớp HTTP dùng chung:** `GroupApi` gọi `SharedApi.apiFetch('/groups/' + groupId, GET)`.
5. **Gửi yêu cầu lấy ngữ cảnh nhóm sang máy chủ:** `SharedApi` gửi `GET /api/v1/groups/{groupId}` tới `Server`.
6. **Nhận `GroupView` hợp lệ:** `Server` trả `200 OK GroupView(name, privacy, isPreApprovalOn, isAnonymousOn, myRole)` về `SharedApi`.
7. **Hiển thị banner ngữ cảnh nhóm và tùy chọn ẩn danh:** `SharedApi` trả `GroupView` cho `PostEditorPage`; trang hiển thị banner **"Đăng trong nhóm {name}"** và chỉ hiển thị công tắc **"Đăng ẩn danh"** khi `isAnonymousOn = true`.
8. **Soạn nội dung bài nhóm và lưu nháp:** Thành viên nhập tiêu đề, nội dung, chọn Chủ đề, bật/tắt `isAnonymous` (nếu nhóm cho phép) rồi bấm **"Lưu nháp"** trên `PostEditorPage`.
9. **Gọi hàm tạo nháp gắn `groupId`:** `PostEditorPage` gọi `PostApi.createDraft(payload + groupId + isAnonymous)`.
10. **Đóng gói lệnh `POST /posts`:** `PostApi` gọi `SharedApi.apiFetch('/posts', POST, body)`.
11. **Gửi yêu cầu tạo nháp bài nhóm sang máy chủ:** `SharedApi` gửi `POST /api/v1/posts` tới `Server`.
12. **Nhận kết quả lưu nháp bài nhóm:** `Server` lưu bài ở trạng thái `DRAFT` kèm `groupId` và `isAnonymous`, trả `201 Created PostDraftView(id, groupId, isAnonymous, DRAFT)`.
13. **Lưu `postId` và hiển thị mốc lưu nháp:** `SharedApi` trả kết quả về `PostEditorPage` để ghi nhận `postId` và cập nhật mốc thời gian đã lưu nháp.
14. **Kích hoạt gửi bài trong nhóm:** Tác giả bấm nút **"Gửi bài"** trên `PostEditorPage`.
15. **Gọi hàm gửi bài viết:** `PostEditorPage` gọi `PostApi.submitPost(postId)`.
16. **Đóng gói lệnh `POST /posts/{id}/submit`:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId + '/submit', POST)`.
17. **Gửi lệnh đăng bài lên máy chủ:** `SharedApi` gửi `POST /api/v1/posts/{id}/submit` tới `Server`.
18. **Nhận phản hồi chờ quét AI bất đồng bộ:** `Server` chuyển bài sang `PENDING` và trả `200 OK SubmitPostView(PENDING, PENDING_SCAN)`.
19. **Chuẩn bị chuyển sang trang chi tiết bài viết:** `SharedApi` trả kết quả cho `PostEditorPage` để điều hướng tới `/p/{postId}`.
20. **Mở trang chi tiết bài viết nhóm:** `PostEditorPage` chuyển sang `PostDetailPage` (`SCR-M03-02`) với `postId`.
21. **Yêu cầu nạp chi tiết bài viết:** `PostDetailPage` gọi `PostApi.getPost(postId)`.
22. **Đóng gói lệnh đọc chi tiết bài:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId, GET)`.
23. **Gửi request đọc bài viết sang máy chủ:** `SharedApi` gửi `GET /api/v1/posts/{id}` tới `Server`.
24. **Hiển thị trạng thái đang kiểm duyệt:** `Server` trả `200 OK PostDetailView(PENDING)`; `PostDetailPage` hiện banner **"Đang kiểm duyệt"** trong lúc chờ `PostScanJob`.
25. **Nhận sự kiện SSE hoàn tất quét AI:** Khi `PostScanJob` hoàn tất quét và áp ma trận nhóm, `Server` đẩy SSE `post.scan-completed(postId, publishState, outcome)` qua `SharedSse`.
26. **Kích hoạt làm mới dữ liệu bài nhóm:** `SharedSse` gọi handler `onScanCompletedSse` trên `PostDetailPage` để làm mới cache bài viết.
27. **Tải lại trạng thái mới nhất từ máy chủ:** `PostDetailPage` gọi lại `GET /api/v1/posts/{id}` tới `Server`.
28. **Cập nhật giao diện theo kết quả ma trận nhóm:** `Server` trả `200 OK PostDetailView` để `PostDetailPage` hiển thị bài **Đã đăng** (ẩn tên nếu `isAnonymous = true`) hoặc **Đang chờ quản trị nhóm duyệt** (`isAwaitingGroupReview = true`).
29. **Mở chỉnh sửa bài nhóm đã đăng:** Tác giả mở `/p/{postId}/edit` trên `PostEditorPage`, cập nhật nội dung và bấm **"Lưu thay đổi"**.
30. **Gọi hàm cập nhật bài nhóm:** `PostEditorPage` gọi `PostApi.updatePost(postId, updatedPayload)`.
31. **Đóng gói lệnh `PUT /posts/{id}`:** `PostApi` gọi `SharedApi.apiFetch('/posts/' + postId, PUT, body)`.
32. **Gửi bản sửa lên máy chủ:** `SharedApi` gửi `PUT /api/v1/posts/{id}` tới `Server`.
33. **Nhận kết quả lưu sửa thành công:** `Server` chụp `PostRevision`, áp chỉnh sửa, đặt lịch quét lại ngầm và trả `200 OK PostDraftView(updatedAt, PUBLISHED)`.
34. **Điều hướng quay về trang chi tiết bài nhóm:** `SharedApi` trả kết quả về `PostEditorPage` để chuyển sang `/p/{postId}`.
35. **Hiển thị nội dung mới đã chỉnh sửa:** `PostDetailPage` hiển thị nội dung mới của bài nhóm kèm nhãn **"(đã chỉnh sửa)"**.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Tạo nháp và gửi bài viết trong nhóm (`POST /posts`, `POST /posts/{id}/submit`)

Trình bày luồng chuẩn đồng bộ tạo bài nháp gắn nhóm (`groupId != null`, kèm `isAnonymous`) và gửi bài trong nhóm: kiểm công tắc `GROUP_ENABLED`, đánh giá quyền nhóm qua cổng đảo chiều SPI `GroupPostPolicyImpl` đọc `GroupRepository` và `GroupMemberRepository`, lưu nháp và chuyển trạng thái `PENDING_SCAN`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant PC as PostController
    participant WC as ContentWorkflowController
    participant FS as FeatureSwitchService
    participant WS as ContentWorkflowServiceImpl
    participant PS as PostServiceImpl
    participant GP as GroupPostPolicyImpl
    participant GR as GroupRepository
    participant GMR as GroupMemberRepository
    participant PR as PostRepository
    participant P as Post

    HTTP->>PC: POST /api/v1/posts (groupId, isAnonymous, draft)
    PC->>FS: requireOn(GROUP_ENABLED, actor)
    FS-->>PC: void
    PC->>PS: createDraft(authorId, draft)
    Note over PS: Mở @Transactional
    PS->>GP: evaluate(authorId, groupId)
    GP->>GR: findById(groupId)
    GR-->>GP: Group (modState=NORMAL, isDeleted=false)
    GP->>GMR: findByGroupIdAndUserId(groupId, authorId)
    GMR-->>GP: GroupMember (role)
    GP-->>PS: GroupPostContext(canPost=true, anonymousAllowed, preApprovalOn, isOwner, privacy)
    PS->>P: Post.createDraft(authorId, groupId, draft, now)
    PS->>PR: save(post)
    PR-->>PS: Post (id đã sinh, managed)
    Note over PS,P: Đồng bộ tệp, poll nháp, ClassificationService.assignToPost và commit TX
    PS-->>PC: PostDraftResponse(id, groupId, isAnonymous, DRAFT)
    PC-->>HTTP: 201 Created PostDraftResponse

    HTTP->>WC: POST /api/v1/posts/{postId}/submit
    WC->>WS: submitPost(actor, postId)
    WS->>FS: requireOn(GROUP_ENABLED, actor)
    FS-->>WS: void
    Note over WS: Mở giao dịch TransactionTemplate.execute
    WS->>PS: submit(actor, postId)
    PS->>PR: findById(postId)
    PR-->>PS: Post (managed, groupId != null)
    PS->>GP: evaluate(authorId, post.groupId)
    GP->>GR: findById(groupId)
    GR-->>GP: Group
    GP->>GMR: findByGroupIdAndUserId(groupId, authorId)
    GMR-->>GP: GroupMember
    GP-->>PS: GroupPostContext(canPost=true, isOwner, preApprovalOn, privacy)
    Note over PS: Kiểm 1-3 Topic hoạt động và ghi TopicSuggestionFeedback
    PS->>P: markPendingScan(now)
    Note over P: Đặt publishState=PENDING, chờ PostScanJob
    PS-->>WS: SubmitOutcome(PENDING_SCAN)
    Note over WS,P: Commit TransactionTemplate -> Hibernate dirty-checking flush Post
    WS-->>WC: SubmitPostResponse(postId, PENDING, PENDING_SCAN)
    WC-->>HTTP: 200 OK SubmitPostResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tạo nháp và gửi bài viết trong nhóm](diagrams/M03-group-report-server-submit-sequence.svg)](diagrams/M03-group-report-server-submit-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tạo bài nháp trong nhóm:** `Client` gửi `POST /api/v1/posts` mang `groupId != null` và `isAnonymous` tới `PostController` (đã qua bộ lọc bảo mật chung).
2. **Kiểm tra công tắc toàn cục `GROUP_ENABLED`:** `PostController` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, actor)` bảo đảm tính năng nhóm đang bật (ngoại lệ cho `ADMIN`).
3. **Xác nhận cờ nhóm cho phép đi tiếp:** `FeatureSwitchService` trả `void`.
4. **Mở giao dịch tạo bài nháp nhóm:** `PostController` gọi `PostServiceImpl.createDraft(authorId, draft)` bên trong `@Transactional`.
5. **Đánh giá quyền đăng bài trong nhóm qua cổng SPI `GroupPostPolicy`:** `PostServiceImpl` gọi `GroupPostPolicyImpl.evaluate(authorId, groupId)` để kiểm tra cấu hình nhóm và tư cách thành viên mà không import trực tiếp module `group`.
6. **Truy vấn bản ghi `Group`:** `GroupPostPolicyImpl` gọi `GroupRepository.findById(groupId)` đọc trạng thái và cài đặt nhóm.
7. **Nhận thực thể `Group` đang hoạt động:** `GroupRepository` trả `Group` (`modState = NORMAL`, `isDeleted = false`, `isPreApprovalOn`, `isAnonymousOn`, `privacy`).
8. **Truy vấn tư cách thành viên trong nhóm:** `GroupPostPolicyImpl` gọi `GroupMemberRepository.findByGroupIdAndUserId(groupId, authorId)`.
9. **Nhận thực thể `GroupMember`:** `GroupMemberRepository` trả `GroupMember` mang vai trò (`MEMBER`, `GROUP_MOD` hoặc `OWNER`).
10. **Trả gói ngữ cảnh `GroupPostContext` về tầng `post`:** `GroupPostPolicyImpl` tổng hợp kết quả hợp lệ `{ canPost = true, anonymousAllowed, preApprovalOn, isOwner, privacy }` trả cho `PostServiceImpl`.
11. **Khởi tạo thực thể `Post` gắn nhóm:** `PostServiceImpl` gọi `Post.createDraft(authorId, groupId, draft, now)` khởi tạo trạng thái `DRAFT`, lưu `groupId` và cờ `isAnonymous`.
12. **Lưu bản ghi `Post` vào CSDL:** `PostServiceImpl` gọi `PostRepository.save(post)`.
13. **Nhận entity `Post` managed kèm `id`:** `PostRepository` trả về `Post` đã sinh khóa chính; trong cùng giao dịch `PostServiceImpl` đồng bộ tệp tạm, poll nháp và `ClassificationService.assignToPost` rồi commit.
14. **Đóng gói DTO `PostDraftResponse`:** `PostServiceImpl` trả `PostDraftResponse(id, groupId, isAnonymous, DRAFT)` cho `PostController`.
15. **Phản hồi tạo nháp bài nhóm thành công:** `PostController` trả `201 Created PostDraftResponse` về cho `Client`.
16. **Tiếp nhận lệnh gửi bài trong nhóm:** `Client` gửi `POST /api/v1/posts/{postId}/submit` tới `ContentWorkflowController`.
17. **Gọi lớp điều phối workflow ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.submitPost(actor, postId)`.
18. **Kiểm tra công tắc `GROUP_ENABLED` trước khi mở giao dịch:** `ContentWorkflowServiceImpl` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, actor)`.
19. **Xác nhận cờ nhóm hợp lệ:** `FeatureSwitchService` trả `void`; `ContentWorkflowServiceImpl` mở giao dịch bằng `TransactionTemplate.execute(...)`.
20. **Ủy thác xử lý gửi bài cho `PostServiceImpl`:** `ContentWorkflowServiceImpl` gọi `PostServiceImpl.submit(actor, postId)`.
21. **Tải thực thể `Post` hiện hành:** `PostServiceImpl` gọi `PostRepository.findById(postId)`.
22. **Nhận entity `Post` managed gắn `groupId`:** `PostRepository` trả về `Post`.
23. **Đánh giá lại chính sách nhóm tại thời điểm gửi:** `PostServiceImpl` gọi lại `GroupPostPolicyImpl.evaluate(authorId, post.groupId)` để bảo đảm tác giả vẫn là thành viên và nhóm vẫn hoạt động.
24. **Đọc lại bản ghi `Group`:** `GroupPostPolicyImpl` gọi `GroupRepository.findById(groupId)`.
25. **Nhận thực thể `Group`:** `GroupRepository` trả `Group` mới nhất.
26. **Đọc lại bản ghi `GroupMember`:** `GroupPostPolicyImpl` gọi `GroupMemberRepository.findByGroupIdAndUserId(groupId, authorId)`.
27. **Nhận thực thể `GroupMember`:** `GroupMemberRepository` trả `GroupMember` hiện hành.
28. **Nhận `GroupPostContext` hợp lệ:** `GroupPostPolicyImpl` trả `GroupPostContext(canPost = true, isOwner, preApprovalOn, privacy)` về `PostServiceImpl`; service xác nhận 1–3 Chủ đề hoạt động và ghi `TopicSuggestionFeedback`.
29. **Chuyển bài sang trạng thái chờ quét AI:** `PostServiceImpl` gọi `Post.markPendingScan(now)` đặt `publishState = PENDING` chưa gán hàng chờ để `PostScanJob` xử lý ở chu kỳ 5 giây tiếp theo.
30. **Trả `SubmitOutcome(PENDING_SCAN)` và commit giao dịch:** `PostServiceImpl` trả kết quả về `ContentWorkflowServiceImpl`; `TransactionTemplate` flush `Post` và commit.
31. **Đóng gói DTO `SubmitPostResponse`:** `ContentWorkflowServiceImpl` trả `SubmitPostResponse(postId, PENDING, PENDING_SCAN)` cho `ContentWorkflowController`.
32. **Phản hồi gửi bài nhóm thành công:** `ContentWorkflowController` trả `200 OK SubmitPostResponse` về cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Quét AI bất đồng bộ và áp ma trận xuất bản trong nhóm (`PostScanJob`)

Trình bày luồng chuẩn của tác vụ nền `PostScanJob` khi nội dung bài nhóm đạt mức sạch (`score < 0.5`): nhặt lô bài chờ quét (không kiểm `GROUP_ENABLED`), gọi `AiService.scan` ngoài giao dịch DB, gọi lại SPI `GroupPostPolicyImpl.evaluate` trong `TransactionTemplate` để chuyển vào hàng duyệt trước của nhóm (thành viên thường khi `preApprovalOn = true`) hoặc xuất bản ngay (`OWNER` / nhóm tắt duyệt trước) kèm lọc thông báo follower cho nhóm Private và bài ẩn danh, rồi đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant J as PostScanJob
    participant SS as PostScanServiceImpl
    participant PR as PostRepository
    participant AI as AiService
    participant WS as ContentWorkflowServiceImpl
    participant GP as GroupPostPolicyImpl
    participant P as Post
    participant GQ as GroupQueryService
    participant NS as NotificationService
    participant SSE as SseService

    J->>SS: pickTasks(BATCH)
    SS->>PR: findPendingUnclaimedAndRescan(BATCH)
    PR-->>SS: List(Post) -> đóng gói List(ScanTask)
    SS-->>J: List(ScanTask)

    loop Với từng ScanTask t của bài nhóm
        Note over J,AI: Gọi AI ngoài giao dịch DB (không kiểm cờ GROUP_ENABLED)
        J->>SS: callAi(t)
        SS->>AI: scan(scanInput, AiSubject.post(t.postId))
        AI-->>SS: ModerationResult(CLEAN, score < 0.5) + lưu 1 AiDecisionLog
        SS-->>J: ScanCall(SCORED, CLEAN, score)

        Note over J,NS: Mở giao dịch DB riêng qua TransactionTemplate.execute
        J->>WS: applyScan(t, call)
        WS->>SS: apply(t, call)
        SS->>PR: findById(t.postId)
        PR-->>SS: Post (managed, groupId != null)
        SS->>GP: evaluate(post.authorId, post.groupId)
        GP-->>SS: GroupPostContext(canPost=true, isOwner, preApprovalOn, privacy)
        alt Thành viên khác Owner và nhóm bật duyệt trước (preApprovalOn=true)
            SS->>P: enterGroupReviewQueue(score)
            Note over P: Giữ PENDING và đặt isAwaitingGroupReview=true
            SS-->>WS: ScanApplied(QUEUED_FOR_GROUP_REVIEW)
        else Owner nhóm hoặc nhóm tắt duyệt trước
            SS->>P: publish(score, now)
            Note over P: Đặt publishState=PUBLISHED, publishedAt=now, needsEmbedding=true
            SS-->>WS: ScanApplied(PUBLISHED, firstPublish=true, privacy, isAnonymous)
            WS->>NS: notify(authorId, POST_PUBLISHED) và notify(MENTION)
            opt firstPublish && !isAnonymous
                WS->>GQ: isMember(followerId, groupId) (lọc thành viên nếu nhóm Private)
                GQ-->>WS: tập follower hợp lệ
                WS->>NS: notify(filteredFollowers, FOLLOWED_USER_NEW_POST)
            end
        end
        Note over WS,P: Commit TransactionTemplate -> flush Post và Notification
        WS-->>J: ScanApplied

        Note over J,SSE: Gọi SAU COMMIT ngoài giao dịch DB
        J->>WS: pushScanCompleted(applied)
        WS->>SSE: push(authorId, 'post.scan-completed', { postId, publishState, outcome })
        WS->>SSE: push('notification.created' và 'notification.unread-count')
    end
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — PostScanJob quét AI và áp ma trận nhóm](diagrams/M03-group-report-server-scan-sequence.svg)](diagrams/M03-group-report-server-scan-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt chu kỳ nhặt bài chờ quét:** Cứ mỗi 5 giây (`@Scheduled(fixedDelay = 5_000)`), `PostScanJob` gọi `PostScanServiceImpl.pickTasks(BATCH)` mà không kiểm cờ `GROUP_ENABLED` để các bài nhóm đã gửi luôn được xử lý hoàn tất.
2. **Truy vấn lô bài viết chờ quét:** `PostScanServiceImpl` gọi `PostRepository.findPendingUnclaimedAndRescan(BATCH)`.
3. **Đóng gói `List<ScanTask>`:** `PostRepository` trả danh sách `Post` để dựng `List<ScanTask>` gồm nội dung chữ, poll, URL ảnh và mốc snapshot `updatedAt`.
4. **Trả lô `ScanTask` về job:** `PostScanServiceImpl` trả danh sách tác vụ cho `PostScanJob`.
5. **Gọi kiểm duyệt AI ngoài giao dịch DB:** Với từng tác vụ bài nhóm `t`, `PostScanJob` gọi `PostScanServiceImpl.callAi(t)` ngoài giao dịch để không giữ kết nối CSDL khi chờ OpenAI.
6. **Gửi nội dung tới `AiService`:** `PostScanServiceImpl` gọi `AiService.scan(scanInput, AiSubject.post(t.postId))`.
7. **Nhận kết quả kiểm duyệt sạch và ghi nhật ký AI:** `AiService` trả `ModerationResult(CLEAN, score < 0.5)` và lưu đúng 1 bản ghi `AiDecisionLog`.
8. **Trả gói `ScanCall` về job:** `PostScanServiceImpl` trả `ScanCall(SCORED, CLEAN, score)` cho `PostScanJob`.
9. **Mở giao dịch DB riêng qua `TransactionTemplate`:** `PostScanJob` gọi `ContentWorkflowServiceImpl.applyScan(t, call)`.
10. **Ủy thác áp kết quả quét lên `Post`:** `ContentWorkflowServiceImpl` gọi `PostScanServiceImpl.apply(t, call)`.
11. **Đọc lại thực thể `Post` hiện hành:** `PostScanServiceImpl` gọi `PostRepository.findById(t.postId)` xác nhận bài khớp snapshot `updatedAt`.
12. **Nhận entity `Post` managed có `groupId != null`:** `PostRepository` trả `Post` về `PostScanServiceImpl`.
13. **Đánh giá chính sách nhóm mới nhất qua SPI:** `PostScanServiceImpl` gọi `GroupPostPolicyImpl.evaluate(post.authorId, post.groupId)` để đọc cấu hình duyệt trước, vai trò `OWNER` và chế độ riêng tư của nhóm.
14. **Nhận `GroupPostContext`:** `GroupPostPolicyImpl` trả `{ canPost = true, isOwner, preApprovalOn, privacy }` làm căn cứ phân nhánh xuất bản.
15. **Đưa vào hàng chờ quản trị nhóm (nhánh thành viên khác `OWNER` khi `preApprovalOn = true`):** Dù AI đánh giá sạch, `PostScanServiceImpl` gọi `Post.enterGroupReviewQueue(score)` giữ `publishState = PENDING` và bật `isAwaitingGroupReview = true`.
16. **Trả `ScanApplied(QUEUED_FOR_GROUP_REVIEW)` về lớp điều phối:** `PostScanServiceImpl` báo bài đã vào hàng duyệt trước của nhóm.
17. **Xuất bản bài viết trong nhóm (nhánh `OWNER` hoặc nhóm tắt duyệt trước):** `PostScanServiceImpl` gọi `Post.publish(score, now)` đặt `publishState = PUBLISHED`, ghi `publishedAt = now` và bật `needsEmbedding = true`.
18. **Trả `ScanApplied(PUBLISHED)` kèm ngữ cảnh nhóm và ẩn danh:** `PostScanServiceImpl` trả `ScanApplied(PUBLISHED, firstPublish = true, privacy, isAnonymous)` về `ContentWorkflowServiceImpl`.
19. **Lưu thông báo đăng bài và `@mention`:** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu `POST_PUBLISHED` cho tác giả và `MENTION` cho các người được nhắc có quyền xem nhóm.
20. **Lọc danh sách follower theo quyền thành viên nhóm Private (nhánh `firstPublish && !isAnonymous`):** Chỉ khi lần đầu xuất bản và không ẩn danh (`BR-M11-16`), `ContentWorkflowServiceImpl` gọi `GroupQueryService.isMember(followerId, groupId)` để loại bỏ các follower ngoài nhóm Private (`BR-M11-14`, `DEC-215`).
21. **Nhận tập follower hợp lệ:** `GroupQueryService` xác nhận các follower được phép nhận thông báo bài mới.
22. **Lưu thông báo `FOLLOWED_USER_NEW_POST`:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(filteredFollowers, FOLLOWED_USER_NEW_POST)` trong cùng giao dịch.
23. **Commit giao dịch và trả `ScanApplied` về job:** `TransactionTemplate` flush đồng thời `Post` và `Notification`, commit vào PostgreSQL rồi trả `ScanApplied` cho `PostScanJob`.
24. **Kích hoạt đẩy SSE sau khi commit:** Ngoài giao dịch DB, `PostScanJob` gọi `ContentWorkflowServiceImpl.pushScanCompleted(applied)`.
25. **Đẩy sự kiện `post.scan-completed` tới tác giả:** `ContentWorkflowServiceImpl` gọi `SseService.push(authorId, 'post.scan-completed', { postId, publishState, outcome })` giúp `PostDetailPage` tự động làm mới ngay.
26. **Đẩy sự kiện thông báo thời gian thực:** `ContentWorkflowServiceImpl` tiếp tục gọi `SseService.push` gửi `notification.created` và `notification.unread-count` tới các người nhận có thông báo vừa commit.

<!-- sequence-steps:authored:end -->

##### 3. Sửa bài viết đã đăng trong nhóm (`PUT /api/v1/posts/{id}`)

Trình bày luồng chuẩn khi tác giả chỉnh sửa bài viết đã đăng trong nhóm: kiểm công tắc `GROUP_ENABLED`, xác minh quyền sửa qua SPI `GroupPostPolicyImpl.canEditOwnContent` (nhóm Public cho phép sửa kể cả sau khi rời nhóm, nhóm Private yêu cầu còn là thành viên), chụp lịch sử `PostRevision`, áp chỉnh sửa, đặt `rescan_requested_at` giữ nguyên `PUBLISHED`, lưu thông báo `@mention` mới và đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant WC as ContentWorkflowController
    participant WS as ContentWorkflowServiceImpl
    participant FS as FeatureSwitchService
    participant PS as PostServiceImpl
    participant PR as PostRepository
    participant GP as GroupPostPolicyImpl
    participant RR as PostRevisionRepository
    participant P as Post
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>WC: PUT /api/v1/posts/{postId} (PostDraftRequest)
    WC->>WS: updatePost(actor, postId, draft)
    WS->>FS: requireOn(GROUP_ENABLED, actor)
    FS-->>WS: void
    Note over WS: Mở giao dịch TransactionTemplate.execute
    WS->>PS: update(actor, postId, draft)
    PS->>PR: findById(postId)
    PR-->>PS: Post (managed, groupId != null, publishState=PUBLISHED)
    PS->>GP: canEditOwnContent(authorId, post.groupId)
    GP-->>PS: true (nhóm Public hoặc còn là thành viên nhóm Private)
    PS->>RR: save(PostRevision.snapshotOf(post, now))
    RR-->>PS: PostRevision (lưu title và content cũ)
    PS->>P: applyEdit(title, content, gradeLevel, now)
    Note over P: Đồng bộ tệp, ClassificationService.assignToPost và vô hiệu hóa tóm tắt AI
    PS->>P: requestRescan(now)
    Note over P: Đặt rescan_requested_at=now, giữ nguyên PUBLISHED chờ PostScanJob
    PS-->>WS: UpdateOutcome(postView, newlyMentionedIds)
    WS->>NS: notify(newlyMentionedIds, MENTION)
    NS-->>WS: void
    Note over WS,P: Commit TransactionTemplate -> flush Post, PostRevision và Notification
    WS->>SSE: push('notification.created' sau commit cho người mới được nhắc)
    WS-->>WC: PostDraftResponse(id, groupId, PUBLISHED, updatedAt)
    WC-->>HTTP: 200 OK PostDraftResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — sửa bài đã đăng trong nhóm](diagrams/M03-group-report-server-edit-sequence.svg)](diagrams/M03-group-report-server-edit-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu sửa bài đã đăng trong nhóm:** `Client` gửi `PUT /api/v1/posts/{postId}` kèm dữ liệu chỉnh sửa tới `ContentWorkflowController`.
2. **Gọi lớp điều phối cập nhật ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.updatePost(actor, postId, draft)`.
3. **Kiểm tra công tắc tính năng nhóm `GROUP_ENABLED`:** `ContentWorkflowServiceImpl` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, actor)` (ngoại lệ cho `ADMIN`).
4. **Xác nhận cờ nhóm đang bật:** `FeatureSwitchService` trả `void`; `ContentWorkflowServiceImpl` mở giao dịch bằng `TransactionTemplate.execute(...)`.
5. **Ủy thác xử lý cập nhật bài viết cho `PostServiceImpl`:** `ContentWorkflowServiceImpl` gọi `PostServiceImpl.update(actor, postId, draft)`.
6. **Tải bản ghi `Post` hiện hành:** `PostServiceImpl` gọi `PostRepository.findById(postId)` kiểm tra quyền tác giả và trạng thái sửa hợp lệ.
7. **Nhận entity `Post` managed gắn `groupId`:** `PostRepository` trả `Post` đang ở trạng thái `PUBLISHED`.
8. **Kiểm tra quyền sửa bài trong ngữ cảnh nhóm qua SPI:** `PostServiceImpl` gọi `GroupPostPolicyImpl.canEditOwnContent(authorId, post.groupId)` để áp dụng quy tắc `FR-M11-10.08/09` (rời nhóm Public vẫn sửa được, nhóm Private phải còn là thành viên, nhóm không khóa/ẩn/xóa).
9. **Xác nhận được phép chỉnh sửa:** `GroupPostPolicyImpl` trả `true` về cho `PostServiceImpl`.
10. **Chụp lịch sử phiên bản `PostRevision` trước khi ghi đè:** Vì `publishState != DRAFT`, `PostServiceImpl` tạo `PostRevision.snapshotOf(post, now)` lưu nguyên `title` và `content` cũ rồi gọi `PostRevisionRepository.save(...)`.
11. **Nhận bản ghi `PostRevision` đã lưu:** `PostRevisionRepository` xác nhận lưu snapshot lịch sử trong cùng giao dịch.
12. **Áp dụng nội dung mới lên `Post`:** `PostServiceImpl` gọi `Post.applyEdit(title, content, gradeLevel, now)`, đồng bộ tệp đính kèm, cập nhật phân loại qua `ClassificationService.assignToPost` (kèm `inactiveTagText`) và vô hiệu hóa tóm tắt AI cũ.
13. **Đặt cờ yêu cầu quét lại ngầm:** `PostServiceImpl` gọi `Post.requestRescan(now)` đặt `rescan_requested_at = now` trong khi giữ nguyên `publishState = PUBLISHED` hiển thị nội dung mới (`BR-M03-26`).
14. **Trả gói `UpdateOutcome` về lớp điều phối:** `PostServiceImpl` trả `UpdateOutcome(postView, newlyMentionedIds)` cho `ContentWorkflowServiceImpl`.
15. **Lưu thông báo `@mention` mới trong cùng giao dịch:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(newlyMentionedIds, MENTION)` cho các tài khoản mới được nhắc có quyền xem nhóm.
16. **Hoàn tất lưu thông báo:** `NotificationService` trả `void`; `TransactionTemplate` kết thúc và commit đồng thời `Post`, `PostRevision`, phân loại và `Notification`.
17. **Đẩy SSE thông báo sau commit:** Ngoài giao dịch DB, `ContentWorkflowServiceImpl` gọi `SseService.push` gửi thông báo thời gian thực tới người mới được nhắc.
18. **Trả DTO `PostDraftResponse` về controller:** `ContentWorkflowServiceImpl` trả `PostDraftResponse(id, groupId, PUBLISHED, updatedAt)` cho `ContentWorkflowController`.
19. **Phản hồi cập nhật bài nhóm thành công:** `ContentWorkflowController` trả `200 OK PostDraftResponse` về cho `Client` để hiển thị nội dung mới kèm nhãn `(đã chỉnh sửa)`.

<!-- sequence-steps:authored:end -->
