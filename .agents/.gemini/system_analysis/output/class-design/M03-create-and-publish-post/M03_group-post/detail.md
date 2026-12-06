<!-- [Vietnamese Doc] Chi tiết triển khai cho biến thể Tạo, gửi và sửa bài viết trong nhóm (M03_group-post). -->

# Tạo, lưu nháp, gửi đăng và sửa bài viết trong nhóm — Chi tiết triển khai

- **Biến thể đã chốt:** `M03_group-post` (bài viết thuộc nhóm Public hoặc Private, `group_id != null`, hỗ trợ `is_anonymous` khi nhóm bật).
- **Tác nhân:** `ACT-002` (Thành viên / Group Mod / Owner nhóm), `ACT-003` (Mod/Admin là thành viên hoặc Owner nhóm; `ADMIN` vượt cờ `GROUP_ENABLED` theo `FR-M11-17.03` và miễn quét AI theo `BR-M03-51`, nhưng vẫn qua công tắc duyệt trước của nhóm nếu không là `OWNER` — `FR-M11-12.06`), hỗ trợ `ACT-006` (OpenAI qua `ai`).
- **Kích hoạt:** Thành viên bấm "Đăng bài trong nhóm" trên `SCR-M11-03` (`/g/:id` → `/write?group={id}`), hoặc bấm "Sửa bài" trên bài nhóm của mình (`/p/:id/edit`).
- **Tiền điều kiện:** Có phiên hợp lệ vượt qua `RequestGateFilter`; cờ `GROUP_ENABLED` đang bật (trừ `ADMIN`); nhóm tồn tại, chưa bị xóa mềm (`!isDeleted`) và chưa bị Mod ẩn (`modState != HIDDEN`); khi tạo/gửi bài thì người dùng phải đang là thành viên và nhóm chưa bị khóa (`modState != LOCKED`).
- **Kết quả nghiệp vụ:** Nháp gắn `group_id` (và `is_anonymous` nếu hợp lệ) được lưu; bài gửi đi vào `PENDING_SCAN` (User/Mod khi AI bật), `QUEUED_GROUP_REVIEW` (Admin/AI tắt, khác Owner, `isPreApprovalOn = true`), hoặc `PUBLISHED` ngay (Admin/AI tắt, Owner hoặc `!isPreApprovalOn`); `PostScanJob` áp ma trận M11 (`< 0.5`, `[0.5, 0.9)`, `≥ 0.9`, lỗi sau retry) phân tách chính xác hàng chờ nhóm (`is_awaiting_group_review = true`) và hàng chờ Mod hệ thống (`is_in_review_queue = true` cho Owner nghi ngờ / lỗi AI).
- **Baseline:** `FR-M03` v1.10 (Đã chốt), `FR-M05` v1.7 (Đã chốt), `FR-M11` v1.3 (Đã chốt), `US-M03` v2.3 (Chờ duyệt), `SC-M03` v1.5 (Đang soạn), `ARCH-001` v0.5 (Chờ duyệt triển khai).
- **Liên kết:** [Chi tiết dùng chung](../M03_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

---

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1. Truy vết nhánh nghiệp vụ nhóm sang yêu cầu và thao tác

| Nhánh nghiệp vụ | Nguồn yêu cầu (FR/BR/SC) | Thao tác phân tích & giai đoạn dùng chung | Trạng thái chuyển đổi |
|---|---|---|---|
| Chặn thao tác bài nhóm khi cờ `GROUP_ENABLED` tắt (trừ `ADMIN`) | `FR-M11-17.01/03/08`, `BR-M11-29`, `ARCH-001 §5.5` | `G01`–`G04`, `G06` | Không ghi DB (`403 FEATURE_DISABLED`, câu "Hệ thống đang bận, vui lòng thử lại sau"); `ADMIN` đi qua bình thường. |
| Kiểm tư cách thành viên, nhóm khóa/ẩn/xóa và tùy chọn ẩn danh khi soạn/lưu/gửi | `FR-M11-12.07..11`, `FR-M11-15.05`, `FR-M11-16.01/04`, `SC-M03-004/E25` | `G01`–`G04` (SPI `GroupPostPolicy.evaluate`) | Không phải thành viên → `403`/`404`; nhóm `LOCKED` → `403 GROUP_LOCKED`; `isAnonymous = true` khi nhóm tắt ẩn danh → `400 VALIDATION_FAILED`. |
| Gửi bài nhóm khi AI bật (User/Mod, thành viên hoặc Owner) | `FR-M03-04.05`, `FR-M11-12.01..05, 15..19`, `SC-M03-004` (E18–E23, E28–E29) | `G04` → `G05` (Giai đoạn `S4`) | Commit `PENDING` (`PENDING_SCAN`) → `PostScanJob`: `≥ 0.9` → `REJECTED`; `[0.5, 0.9)` hoặc lỗi/`AI_OFF` → Owner vào `isInReviewQueue=true`, thành viên khác vào `isAwaitingGroupReview=true`; `< 0.5` → Owner hoặc `!preApprovalOn` thì `PUBLISHED`, ngược lại `isAwaitingGroupReview=true`. |
| Gửi bài nhóm khi AI tắt hoặc tác giả là `ADMIN` | `FR-M11-12.06/14/19/20`, `BR-M03-51`, `SC-M03-004` (E24, E32, E33) | `G04` | Không gọi AI: `OWNER` (kể cả Admin Owner `E33`) hoặc `!preApprovalOn` → `PUBLISHED` ngay; thành viên/Admin không phải Owner khi `preApprovalOn = true` (`E24`, `E32`) → `PENDING` + `isAwaitingGroupReview = true`. |
| Thông báo bài mới cho follower (`FOLLOWED_USER_NEW_POST`) | `FR-M11-12.12/13`, `BR-M11-14`, `DEC-215` | `G04`, `G05` | Bỏ qua hoàn toàn nếu `isAnonymous = true`; với nhóm Private chỉ gửi cho follower đang là thành viên nhóm (`GroupQueryService.isMember`). |
| Sửa bài đã gửi trong nhóm (kể cả sau khi rời nhóm Public vs Private) | `FR-M11-10.08/09`, `FR-M03-11`, `BR-M11-24` | `G03` (SPI `GroupPostPolicy.canEditOwnContent`) | Rời nhóm Public: vẫn sửa được, ghi `PostRevision`, đặt `rescan_requested_at` nếu `PUBLISHED` + khác Admin + AI bật. Rời nhóm Private: từ chối (`404 NOT_FOUND`). |

### 1.2. Biểu đồ lớp phía Client (tái sử dụng)

Dùng chung sơ đồ lớp phía Client tại **[M03_common/detail.md §4](../M03_common/detail.md#4-biểu-đồ-lớp-phía-client-dùng-chung)** (với `groupId != null`, kích hoạt `GroupApi.getGroup(groupId)`, `groupBannerName`, và công tắc `isAnonymous` khi `groupContext.anonymousAllowed === true`).

[![Biểu đồ lớp phía Client dùng chung](../M03_common/diagrams/client-classes.svg)](../M03_common/diagrams/client-classes.svg)

### 1.3. Biểu đồ lớp phía Server hợp nhất (biến thể trong nhóm)

Sơ đồ dưới đây thể hiện kiến trúc đảo chiều phụ thuộc chuẩn `ARCH-001 §5.1, §5.2, §5.11, §5.12`: `post` (tầng 4) chỉ phụ thuộc vào interface SPI `GroupPostPolicy` do chính `post` định nghĩa, còn `group` (tầng 5) cung cấp lớp cài đặt `GroupPostPolicyImpl` đọc `GroupRepository` và `GroupMemberRepository`. Không có bất kỳ import ngược nào từ `post` sang `group`.

```mermaid
classDiagram
    direction TB

    class RequestGateFilter {
        <<common.controller>>
        +doFilterInternal(req, res, chain)
    }

    class FeatureSwitchService {
        <<common.service.interfaces>>
        +requireOn(name, currentUser) void
        +isAiOn(moduleSwitch) boolean
    }

    class GroupController {
        <<group.controller /api/v1/groups>>
        +getGroup(user, groupId) GroupView
    }

    class PostController {
        <<post.controller /api/v1/posts>>
        +createDraft(user, req) PostDraftResponse
        +getPost(user, postId) PostDetailResponse
        +suggestTopics(user, postId, req) TopicSuggestionView
    }

    class ContentWorkflowController {
        <<workflow.controller /api/v1/posts>>
        +updatePost(user, postId, req) PostDraftResponse
        +submitPost(user, postId) SubmitPostResponse
    }

    class ContentWorkflowServiceImpl {
        <<workflow.service.impl>>
        +updatePost(user, postId, draft) PostDraftResponse
        +submitPost(user, postId) SubmitPostResponse
        +applyScan(task, call) ScanApplied
        +pushScanCompleted(applied) void
    }

    class PostScanJob {
        <<workflow.service.impl Scheduled 5s>>
        +runOnce() void
    }

    class PostServiceImpl {
        <<post.service.impl>>
        +createDraft(authorId, draft) PostDraftResponse
        +update(user, postId, draft) UpdateOutcome
        +submit(user, postId) SubmitOutcome
    }

    class PostScanServiceImpl {
        <<post.service.impl>>
        +pickTasks(batchSize) List~ScanTask~
        +callAi(task) ScanCall
        +apply(task, call) ScanApplied
    }

    class PostQueryServiceImpl {
        <<post.service.impl>>
        +getDetail(postId, viewerId) PostDetailResponse
    }

    class GroupPostPolicy {
        <<post.service.interfaces SPI>>
        +evaluate(userId, groupId) GroupPostContext
        +canView(viewerId, groupId) boolean
        +canEditOwnContent(userId, groupId) boolean
        +canSeeAnonymousAuthor(viewerId, groupId) boolean
    }

    class GroupPostPolicyImpl {
        <<group.service.impl>>
        +evaluate(userId, groupId) GroupPostContext
        +canView(viewerId, groupId) boolean
        +canEditOwnContent(userId, groupId) boolean
        +canSeeAnonymousAuthor(viewerId, groupId) boolean
    }

    class GroupQueryService {
        <<group.service.interfaces>>
        +findGroup(groupId) Optional~GroupRef~
        +isMember(userId, groupId) boolean
    }

    class GroupRepository {
        <<group.repository JpaRepository>>
        +findById(groupId) Optional~Group~
    }

    class GroupMemberRepository {
        <<group.repository JpaRepository>>
        +findByGroupIdAndUserId(groupId, userId) Optional~GroupMember~
        +existsByGroupIdAndUserId(groupId, userId) boolean
    }

    class Group {
        <<group.entity>>
        +id : Long
        +name : String
        +privacy : GroupPrivacy
        +isPreApprovalOn : boolean
        +isAnonymousOn : boolean
        +modState : GroupModState
        +isDeleted : boolean
    }

    class GroupMember {
        <<group.entity>>
        +id : Long
        +groupId : Long
        +userId : Long
        +role : GroupRole
        +joinedAt : Instant
    }

    class PostRepository {
        <<post.repository JpaRepository>>
        +findById(id) Optional~Post~
        +save(post) Post
    }

    class PostRevisionRepository {
        <<post.repository JpaRepository>>
        +save(rev) PostRevision
    }

    class Post {
        <<post.entity>>
        +id : Long
        +authorId : Long
        +groupId : Long
        +title : String
        +content : String
        +publishState : PublishState
        +modState : ModState
        +isAnonymous : boolean
        +isInReviewQueue : boolean
        +isAwaitingGroupReview : boolean
        +scanScore : Double
        +violationCategory : ViolationCategory
        +inactiveTagText : List~String~
        +rescanRequestedAt : Instant
        +publishedAt : Instant
        +enterGroupReviewQueue(score) void
        +enterSystemReviewQueue(score) void
        +publish(score, now) boolean
        +markPendingScan(now) void
        +markAiRejected(score, cat, now) void
    }

    class ClassificationService {
        <<topic.service.interfaces>>
        +assignToPost(postId, topicIds, tags, submitting) List~String~
    }

    class TopicSuggestionService {
        <<topic.service.interfaces>>
        +recordFeedback(postId, topicIds, hash) void
    }

    class UserQueryService {
        <<user.service.interfaces>>
        +getRestriction(userId) UserRestriction
    }

    class AiService {
        <<ai.service.interfaces>>
        +scan(input, subject) ModerationResult
    }

    class AiFindingsService {
        <<administration.service.interfaces>>
        +apply(finding) FindingApplied
    }

    class InteractionQueryService {
        <<interaction.service.interfaces>>
        +followerIds(userId) Set~Long~
    }

    class NotificationService {
        <<notification.service.interfaces>>
        +notify(recipientId, type, refs) void
    }

    class SseService {
        <<common.service.interfaces>>
        +push(userId, event, data) void
    }

    RequestGateFilter ..> GroupController
    RequestGateFilter ..> PostController
    RequestGateFilter ..> ContentWorkflowController

    GroupController --> FeatureSwitchService
    GroupController --> GroupQueryService
    PostController --> FeatureSwitchService
    PostController --> PostServiceImpl
    PostController --> PostQueryServiceImpl
    ContentWorkflowController --> FeatureSwitchService
    ContentWorkflowController --> ContentWorkflowServiceImpl

    PostScanJob --> PostScanServiceImpl
    PostScanJob --> ContentWorkflowServiceImpl

    ContentWorkflowServiceImpl --> PostServiceImpl
    ContentWorkflowServiceImpl --> PostScanServiceImpl
    ContentWorkflowServiceImpl --> GroupQueryService
    ContentWorkflowServiceImpl --> AiFindingsService
    ContentWorkflowServiceImpl --> InteractionQueryService
    ContentWorkflowServiceImpl --> NotificationService
    ContentWorkflowServiceImpl --> SseService

    PostServiceImpl --> PostRepository
    PostServiceImpl --> PostRevisionRepository
    PostServiceImpl --> GroupPostPolicy
    PostServiceImpl --> UserQueryService
    PostServiceImpl --> ClassificationService
    PostServiceImpl --> TopicSuggestionService
    PostServiceImpl --> FeatureSwitchService

    PostScanServiceImpl --> PostRepository
    PostScanServiceImpl --> GroupPostPolicy
    PostScanServiceImpl --> AiService
    PostQueryServiceImpl --> PostRepository
    PostQueryServiceImpl --> GroupPostPolicy

    GroupPostPolicy <|.. GroupPostPolicyImpl : SPI inversion
    GroupPostPolicyImpl --> GroupRepository
    GroupPostPolicyImpl --> GroupMemberRepository
    GroupRepository ..> Group
    GroupMemberRepository ..> GroupMember
    PostRepository ..> Post
```

![Biểu đồ lớp phía Server hợp nhất cho biến thể Bài viết trong nhóm](diagrams/server-classes.svg)

### 1.4. Hợp đồng payload JSON và lỗi RFC 9457 (đặc thù nhóm)

**1. Tạo bài nháp ẩn danh trong nhóm — `POST /api/v1/posts` (`201 Created`):**

```json
// Request
{
  "groupId": 31,
  "title": "Áp lực ôn thi cuối kỳ, mọi người sắp xếp thời gian thế nào?",
  "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Mình đang lên lịch ôn thi học kỳ...\"}]}]}",
  "gradeLevel": "GRADE_12",
  "topicIds": [7],
  "tags": ["onthi"],
  "attachments": { "keep": [], "add": [] },
  "poll": null,
  "isAnonymous": true
}

// Response 201 Created
{
  "id": 310,
  "groupId": 31,
  "publishState": "DRAFT",
  "modState": "NORMAL",
  "lockLevel": "NONE",
  "isAnonymous": true,
  "inactiveTagText": [],
  "attachments": [],
  "createdAt": "2026-11-11T12:40:00Z",
  "updatedAt": "2026-11-11T12:40:00Z"
}
```

**2. Gửi bài nhóm — `POST /api/v1/posts/310/submit` (`200 OK`):**

```json
// Nhánh Admin khác Owner hoặc AI tắt, nhóm bật duyệt trước (SC-M03-004 E24, E32)
{
  "postId": 310,
  "publishState": "PENDING",
  "outcome": "QUEUED_GROUP_REVIEW",
  "publishedAt": null
}
```

**3. Các lỗi RFC 9457 đặc thù nhóm (`application/problem+json`):**

```json
// 403 FEATURE_DISABLED (GROUP_ENABLED = OFF cho người dùng khác ADMIN — FR-M11-17.01/08)
{
  "type": "about:blank",
  "title": "Tính năng tạm thời không khả dụng",
  "status": 403,
  "detail": "Hệ thống đang bận, vui lòng thử lại sau",
  "instance": "/api/v1/posts/310/submit",
  "code": "FEATURE_DISABLED"
}

// 403 GROUP_LOCKED (nhóm đang bị Mod/Admin khóa — FR-M11-16.04)
{
  "type": "about:blank",
  "title": "Nhóm đang bị khóa",
  "status": 403,
  "detail": "Nhóm đang bị khóa nên không thể tạo hoặc gửi bài viết mới.",
  "instance": "/api/v1/posts",
  "code": "GROUP_LOCKED"
}

// 403 FORBIDDEN (không còn là thành viên nhóm Public — SC-M03-004 E25; với nhóm Private trả 404 NOT_FOUND)
{
  "type": "about:blank",
  "title": "Không có quyền thực hiện thao tác",
  "status": 403,
  "detail": "Chỉ thành viên của nhóm mới được đăng bài trong nhóm này.",
  "instance": "/api/v1/posts/310/submit",
  "code": "FORBIDDEN"
}
```

---

## 2. Thực thi theo thứ tự lời gọi

Bảng dưới đây ghi chi tiết các bước thực thi cho **(A)** Gửi bài trong nhóm (`POST /posts/{id}/submit`), **(B)** Sửa bài trong nhóm (`PUT /posts/{id}`), và **(C)** Ca lỗi cụ thể ngay sau thao tác ghi để chứng minh ranh giới rollback và trạng thái UI. Các bước tải tệp tạm (`S1`), gợi ý Chủ đề (`S2`), tạo nháp (`S3`) và `PostScanJob` (`S4`) tham chiếu [M03_common/detail.md §2](../M03_common/detail.md#2-các-giai-đoạn-và-hợp-đồng-dùng-chung).

| Thứ tự và chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| **A1** · `GroupPage` → `PostEditorPage` (FE) | Thành viên bấm "Đăng bài trong nhóm" trên `/g/31` → mở `/write?group=31`. `PostEditorPage` gọi `GET /groups/31` để nạp `groupContext` (hiển thị `"Đăng trong nhóm Ôn thi Toán"` và bật `Switch` `"Đăng ẩn danh"` nếu `anonymousOn = true`). Tác giả soạn bài rồi bấm "Gửi bài". | Nếu `postId == null` gọi `POST /posts` (mang `groupId: 31`, `isAnonymous`) rồi gọi `POST /posts/{postId}/submit`. Nếu `isDirty == true` gọi `PUT /posts/{postId}` trước rồi gọi `POST /posts/{postId}/submit`. | Nếu `GET /groups/31` trả `403 FEATURE_DISABLED` → hiện `ErrorState` "Hệ thống đang bận, vui lòng thử lại sau". |
| **A2** · `RequestGateFilter` → `ContentWorkflowController` | Sau cổng JWT + `AccountGate`, `ContentWorkflowController.submitPost(currentUser, 310)` gọi `ContentWorkflowServiceImpl.submitPost(currentUser, 310)`. | Trước khi thực thi lệnh bài nhóm, nếu bài có `groupId != null` kiểm `FeatureSwitchService.requireOn(ConfigSwitchName.GROUP_ENABLED, currentUser)` (bỏ qua nếu `currentUser.isAdmin()`). | Cờ tắt và khác `ADMIN` → ném `BusinessException(FEATURE_DISABLED, "Hệ thống đang bận, vui lòng thử lại sau")` → `403`, không mở TX ghi. |
| **A3** · `ContentWorkflowServiceImpl` → `PostServiceImpl` | Mở giao dịch `TransactionTemplate.execute(...)` → `PostServiceImpl.submit(currentUser, 310)`. Đọc `PostRepository.findById(310)` (entity `Post` managed). Kiểm tác giả (`403`), `canCreatePost()` (`403 POSTING_RESTRICTED`), trạng thái `DRAFT`/`REJECTED` (`409`), điều kiện tiêu đề + nội dung/poll + 1–3 Topic hoạt động. | Gọi SPI `GroupPostPolicy.evaluate(authorId, groupId=31)` → `GroupPostPolicyImpl` đọc `GroupRepository.findById(31)` và `GroupMemberRepository.findByGroupIdAndUserId(31, authorId)`. | Nhóm `isDeleted` hoặc `modState == HIDDEN` → `404 NOT_FOUND`; không là thành viên (`SC-M03-004/E25`) → `403 FORBIDDEN` (Public) / `404 NOT_FOUND` (Private); nhóm `LOCKED` → `403 GROUP_LOCKED`; `isAnonymous && !anonymousAllowed` → `400 VALIDATION_FAILED`. |
| **A4** · `PostServiceImpl` & `Post` | Gọi `TopicSuggestionService.recordFeedback(310, topicIds, contentHash)`. Xét `bypassScan = currentUser.isAdmin() \|\| !featureSwitchService.isAiOn(AI_MODERATION)`. | **Nhánh 1 (`!bypassScan`):** `post.markPendingScan(now)` (`publishState = PENDING`, `isInReviewQueue = false`, `isAwaitingGroupReview = false`) → trả `PENDING_SCAN`. **Nhánh 2 (`bypassScan`):** nếu `ctx.isOwner() \|\| !ctx.isPreApprovalOn()` (`E24`, `E32` khi tắt duyệt trước, `E33`) → `post.publish(null, now)` (`PUBLISHED`, `publishedAt`, `needsEmbedding = true`) → trả `PUBLISHED`; ngược lại (`!ctx.isOwner() && ctx.isPreApprovalOn()`, gồm Admin không phải Owner `E32`) → `post.enterGroupReviewQueue(null)` (`PENDING`, `isAwaitingGroupReview = true`, `isInReviewQueue = false`) → trả `QUEUED_GROUP_REVIEW`. | Trả `SubmitOutcome(postId, groupId, privacy, isAnonymous, publishState, outcome, firstPublish, mentionedIds)`. |
| **A5** · `ContentWorkflowServiceImpl` (trong TX & sau commit) | Chỉ khi `outcome == PUBLISHED`: trong **cùng giao dịch**, gọi `NotificationService.notify(authorId, POST_PUBLISHED)` và gửi `MENTION` (chỉ tới người được phép xem nhóm nếu Private). Nếu `firstPublish && !post.isAnonymous`: gọi `InteractionQueryService.followerIds(authorId)`; với nhóm `PRIVATE` lọc giữ các `fid` thỏa `GroupQueryService.isMember(fid, groupId)` rồi mới gọi `NotificationService.notify(fid, FOLLOWED_USER_NEW_POST)` (`DEC-215`, `BR-M11-14`). | Commit `TransactionTemplate` → flush `Post`, `TopicSuggestionFeedback`, `Notification`. **Sau commit:** đẩy SSE thông báo (nếu `PUBLISHED`). Trả `200 OK SubmitPostResponse`. | FE điều hướng `/p/310`: hiện `scanning` (`PENDING_SCAN`), `pending` chờ nhóm (`QUEUED_GROUP_REVIEW`), hoặc `default` (`PUBLISHED`). Khi `PostScanJob` hoàn tất (không kiểm cờ `GROUP_ENABLED`), SSE `post.scan-completed` làm mới `PostDetailPage`. |
| **B1** · `ContentWorkflowController` → `PostServiceImpl` (Sửa bài nhóm) | `PUT /api/v1/posts/310` → đọc `Post` (`groupId = 31`) → kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (ngoại lệ ADMIN). Kiểm `authorId == currentUser.id`, trạng thái sửa được (`DRAFT`/`REJECTED`/`PUBLISHED`/`HIDDEN`, `modState != HIDDEN`). | Gọi SPI `GroupPostPolicy.canEditOwnContent(authorId, 31)`: nhóm `PUBLIC` cho phép tác giả đã rời/bị kick sửa bài cũ (`FR-M11-10.08`); nhóm `PRIVATE` từ chối người đã rời (`FR-M11-10.09` → `404 NOT_FOUND`); nhóm `LOCKED`/`HIDDEN`/`isDeleted` → từ chối. | Nếu `publishState != DRAFT`: lưu `PostRevision`, áp sửa, cập nhật phân loại + `posts.inactive_tag_text`; nếu `PUBLISHED && !isAdmin && isAiOn(AI_MODERATION)` đặt `posts.rescan_requested_at = now`. |
| **C1 (Ca lỗi ngay sau mutation)** · `ContentWorkflowServiceImpl` → `NotificationService` | **Tình huống:** Admin là `OWNER` nhóm Public (`G31`) bấm gửi bài (`SC-M03-004/E33`): `PostServiceImpl.submit` đã chạy `TopicSuggestionService.recordFeedback(...)` (chèn `topic_suggestion_feedbacks`) và `post.publish(null, now)` (đổi `publishState = PUBLISHED`, `publishedAt = now`, `needsEmbedding = true` trên entity `Post` managed). Kế tiếp trong cùng `TransactionTemplate`, lời gọi `NotificationService.notify(authorId, POST_PUBLISHED, refs)` gặp lỗi ràng buộc DB (`DataAccessException`). | Ngoại lệ không bắt thoát khỏi `TransactionTemplate.execute(...)` → Spring đánh dấu rollback toàn bộ giao dịch và không bao giờ gọi bước đẩy SSE sau commit. `ApiExceptionHandler.handleUnexpected` ghi log và trả `500 Internal Server Error` (`ProblemDetail`). | **DB:** rollback toàn bộ — `posts.publish_state` giữ nguyên `DRAFT`, `published_at = null`, `needs_embedding = false`, không còn dòng `topic_suggestion_feedbacks` hay `notifications`. **HTTP:** `500` (`application/problem+json`). **UI:** `PostEditorPage` mở khóa nút (`isSubmitting = false`), hiện `Toast` lỗi chung, giữ nguyên bài nháp trên màn hình để tác giả thử gửi lại. *(Lưu ý: nếu đứt mạng sau khi DB đã commit thành công, client không tự suy ra rollback mà tải lại trạng thái từ DB khi kết nối lại).* |

---

## 3. Sơ đồ tuần tự

### 3.1. Tuần tự phía Client (Mở từ trang nhóm, chọn ẩn danh, gửi bài nhóm và nhận SSE)

*(Các bước chung tải tệp tạm `POST /attachments`, gợi ý Chủ đề AI và lưu nháp dùng sơ đồ tại [M03_common/detail.md §5.1](../M03_common/detail.md#51-tuần-tự-client-dùng-chung--tải-tệp-tạm-gợi-ý-chủ-đề-ai-và-lưu-nháp)).*

```mermaid
sequenceDiagram
    autonumber
    actor Member as Thành viên / Owner / Admin
    participant GroupPg as GroupPage (SCR-M11-03)
    participant Editor as PostEditorPage (SCR-M03-01)
    participant Api as Feature API & shared/api.ts
    participant Server as Server (/api/v1)
    participant Detail as PostDetailPage (SCR-M03-02)
    participant Sse as shared/sse.ts

    Member->>GroupPg: mở /g/{groupId} và bấm "Đăng bài trong nhóm"
    GroupPg->>Editor: điều hướng /write?group={groupId}
    Editor->>Api: getGroup(groupId) + getTopics() + getConfigPublic()
    Api->>Server: GET /api/v1/groups/{groupId}
    alt 403 FEATURE_DISABLED (cờ GROUP_ENABLED tắt, khác ADMIN)
        Server-->>Editor: 403 ProblemDetail ("Hệ thống đang bận, vui lòng thử lại sau") -> hiện ErrorState
    else 200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}
        Server-->>Editor: hiện dòng "Đăng trong nhóm {name}" và Switch "Đăng ẩn danh" nếu anonymousOn=true
        Member->>Editor: nhập tiêu đề, nội dung, chọn Chủ đề, bật/tắt "Đăng ẩn danh" rồi bấm "Gửi bài"
        Editor->>Editor: đặt isSubmitting=true (SCR-M03-01 pending)
        opt Chưa lưu nháp (postId == null) hoặc isDirty == true
            Editor->>Api: createDraft / updatePost (kèm groupId, isAnonymous, attachments {keep, add})
            Api->>Server: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
            Server-->>Api: 201 / 200 PostDraftResponse {id} hoặc 403 GROUP_LOCKED / 403 FEATURE_DISABLED
            Api-->>Editor: lưu postId, đặt isDirty=false
        end
        Editor->>Api: submitPost(postId)
        Api->>Server: POST /api/v1/posts/{id}/submit
        opt 401 TOKEN_EXPIRED
            Server-->>Api: 401 TOKEN_EXPIRED -> refreshOnce() -> gửi lại POST /posts/{id}/submit
        end
        alt 200 OK {outcome: PENDING_SCAN} (User/Mod, AI bật)
            Server-->>Editor: 200 {publishState: PENDING, outcome: PENDING_SCAN}
            Editor->>Detail: chuyển /p/{postId} -> GET /posts/{id} (hiện "Đang kiểm duyệt" — scanning)
            Server-->>Sse: SSE "post.scan-completed" {postId, publishState, outcome}
            Sse-->>Detail: invalidateQueries(['post', postId]) -> GET /posts/{id}
            Detail-->>Member: cập nhật Đã đăng / Chờ nhóm duyệt / Chờ Mod (Owner) / Bị từ chối AI (+ Khiếu nại)
        else 200 OK {outcome: QUEUED_GROUP_REVIEW} (Admin khác Owner hoặc AI tắt, duyệt trước bật)
            Server-->>Editor: 200 {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}
            Editor->>Detail: chuyển /p/{postId} -> hiện trạng thái "Chờ duyệt" trong hàng chờ nhóm
        else 200 OK {outcome: PUBLISHED} (Owner hoặc duyệt trước tắt khi Admin/AI tắt)
            Server-->>Editor: 200 {publishState: PUBLISHED, publishedAt}
            Editor->>Detail: chuyển /p/{postId} -> hiển thị bài Đã đăng ngay (ẩn tên nếu isAnonymous)
        else 403 FEATURE_DISABLED / 403 GROUP_LOCKED / 403 FORBIDDEN / 404 NOT_FOUND / 400 VALIDATION_FAILED
            Server-->>Editor: ProblemDetail -> tắt isSubmitting, hiện lỗi ngữ cảnh, giữ nguyên bài soạn
        end
    end
```

![Sơ đồ tuần tự Client cho biến thể Bài viết trong nhóm](diagrams/group-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang nhóm và kích hoạt soạn bài trong nhóm:** Thành viên, `OWNER` hoặc `ADMIN` mở trang chi tiết nhóm `/g/{groupId}` (`GroupPage`, `SCR-M11-03`) và bấm nút **"Đăng bài trong nhóm"**.
2. **Điều hướng sang trình soạn thảo mang ngữ cảnh nhóm:** `GroupPage` chuyển người dùng tới `/write?group={groupId}` trên `PostEditorPage` (`SCR-M03-01`) để khởi tạo phiên soạn thảo gắn `groupId`.
3. **Nạp song song dữ liệu ngữ cảnh nhóm và cấu hình trình soạn:** `PostEditorPage` gọi `Feature API & shared/api.ts` (`getGroup(groupId)`, `getTopics()`, `getConfigPublic()`) để đọc cấu hình nhóm, danh mục Chủ đề và trạng thái các công tắc AI.
4. **Gửi yêu cầu đọc thông tin nhóm sang máy chủ:** `Feature API & shared/api.ts` gửi `GET /api/v1/groups/{groupId}` lên `Server`.
5. **Xử lý khi tính năng nhóm bị tắt (nhánh `403 FEATURE_DISABLED`):** Nếu công tắc `GROUP_ENABLED` đang tắt và người dùng không phải `ADMIN`, `Server` trả `403 ProblemDetail` ("Hệ thống đang bận, vui lòng thử lại sau"); `PostEditorPage` hiển thị `ErrorState` chặn thao tác.
6. **Hiển thị banner nhóm và tùy chọn ẩn danh (nhánh `200 OK GroupView`):** `Server` trả `GroupView { name, privacy, modState, anonymousOn, preApprovalOn, myRole }`; `PostEditorPage` hiện dòng ngữ cảnh **"Đăng trong nhóm {name}"** và chỉ hiển thị công tắc `Switch` **"Đăng ẩn danh"** khi `anonymousOn = true`.
7. **Soạn nội dung bài nhóm và bấm gửi:** Tác giả nhập tiêu đề, nội dung, chọn 1–3 Chủ đề, bật/tắt tùy chọn **"Đăng ẩn danh"** (nếu có) rồi bấm **"Gửi bài"**.
8. **Khóa nút gửi trong lúc xử lý:** `PostEditorPage` đặt `isSubmitting = true` (trạng thái `pending` của `SCR-M03-01`) để chống gửi trùng lặp.
9. **Tự động lưu nháp hoặc đồng bộ chỉnh sửa bài nhóm (nhánh tùy chọn `postId == null` hoặc `isDirty == true`):** `PostEditorPage` gọi `createDraft` hoặc `updatePost` kèm `groupId`, `isAnonymous` và danh sách `attachments { keep, add }`.
10. **Gửi dữ liệu bài nhóm lên máy chủ:** `Feature API & shared/api.ts` gửi `POST /api/v1/posts` (nếu tạo mới) hoặc `PUT /api/v1/posts/{id}` (nếu cập nhật) tới `Server`.
11. **Nhận kết quả lưu nháp bài nhóm:** `Server` trả `201 Created` / `200 OK` kèm `PostDraftResponse { id }` (hoặc trả lỗi `403 GROUP_LOCKED` / `403 FEATURE_DISABLED` nếu nhóm vừa bị khóa/tắt cờ).
12. **Lưu `postId` và đặt `isDirty = false`:** `Feature API & shared/api.ts` trả kết quả cho `PostEditorPage` để ghi nhận `postId` và sẵn sàng gửi bài.
13. **Gọi hàm gửi bài trong nhóm:** `PostEditorPage` gọi `submitPost(postId)` qua `Feature API & shared/api.ts`.
14. **Gửi lệnh đăng bài lên máy chủ:** `Feature API & shared/api.ts` gửi `POST /api/v1/posts/{id}/submit` lên `Server`.
15. **Tự động làm mới token nếu hết hạn (nhánh tùy chọn `401 TOKEN_EXPIRED`):** Nếu nhận `401 TOKEN_EXPIRED`, `shared/api.ts` chạy `refreshOnce()` (bọc `navigator.locks`) rồi tự phát lại `POST /posts/{id}/submit`.
16. **Nhận kết quả chờ quét AI bất đồng bộ (nhánh `200 OK { outcome: PENDING_SCAN }`):** Khi User hoặc Mod gửi bài nhóm lúc AI bật, `Server` trả `200 { publishState: PENDING, outcome: PENDING_SCAN }` về `PostEditorPage`.
17. **Mở trang chi tiết bài viết ở trạng thái đang kiểm duyệt:** `PostEditorPage` điều hướng sang `/p/{postId}` trên `PostDetailPage` (`SCR-M03-02`), gọi `GET /posts/{id}` và hiển thị banner **"Đang kiểm duyệt"** (`scanning`).
18. **Nhận sự kiện hoàn tất quét AI qua SSE:** Sau khi `PostScanJob` áp ma trận M11 và commit DB, `Server` đẩy SSE `"post.scan-completed" { postId, publishState, outcome }` qua `shared/sse.ts`.
19. **Làm mới dữ liệu chi tiết bài viết:** `shared/sse.ts` gọi `invalidateQueries(['post', postId])` khiến `PostDetailPage` gọi lại `GET /posts/{id}` lấy trạng thái thực tế từ máy chủ.
20. **Hiển thị trạng thái cuối sau quét AI cho tác giả:** `PostDetailPage` cập nhật giao diện theo kết quả: **Đã đăng** (`PUBLISHED`), **Chờ quản trị nhóm duyệt** (`isAwaitingGroupReview`), **Chờ Mod hệ thống duyệt** (`isInReviewQueue`, riêng cho `OWNER` nghi ngờ/lỗi AI), hoặc **Bị từ chối AI** (kèm nhóm vi phạm và nút **"Khiếu nại"**).
21. **Nhận kết quả vào thẳng hàng chờ nhóm (nhánh `200 OK { outcome: QUEUED_GROUP_REVIEW }`):** Khi tác giả là `ADMIN` (khác `OWNER`) hoặc AI tắt trong nhóm bật duyệt trước (`preApprovalOn = true`), `Server` không gọi AI mà trả ngay `200 { publishState: PENDING, outcome: QUEUED_GROUP_REVIEW }`.
22. **Hiển thị trạng thái chờ quản trị nhóm duyệt:** `PostEditorPage` điều hướng sang `PostDetailPage` (`/p/{postId}`) để hiển thị banner **"Chờ duyệt"** trong hàng chờ của nhóm.
23. **Nhận kết quả xuất bản tức thì (nhánh `200 OK { outcome: PUBLISHED }`):** Khi `OWNER` (kể cả `ADMIN` là `OWNER`) hoặc thành viên trong nhóm tắt duyệt trước gửi bài lúc AI tắt/`ADMIN` miễn quét, `Server` trả `200 { publishState: PUBLISHED, publishedAt }`.
24. **Hiển thị bài đã đăng trong nhóm (có ẩn danh nếu chọn):** `PostEditorPage` chuyển sang `PostDetailPage` hiển thị bài ở trạng thái `PUBLISHED` ngay lập tức (hiển thị nhãn ẩn danh nếu `isAnonymous = true`).
25. **Xử lý lỗi nghiệp vụ hoặc quyền nhóm (nhánh `400`/`403`/`404`):** Nếu cờ nhóm tắt (`FEATURE_DISABLED`), nhóm bị khóa (`GROUP_LOCKED`), mất tư cách thành viên (`FORBIDDEN`/`NOT_FOUND`) hoặc dữ liệu sai (`VALIDATION_FAILED`), `Server` trả `ProblemDetail`; `PostEditorPage` tắt `isSubmitting`, hiện lỗi theo đúng ngữ cảnh và giữ nguyên bài đang soạn.

<!-- sequence-steps:authored:end -->

### 3.2. Tuần tự phía Server (Kiểm cờ `GROUP_ENABLED`, SPI `GroupPostPolicy`, gửi và sửa bài nhóm)

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant Ctrl as Post & ContentWorkflow Controller
    participant Switch as FeatureSwitchService
    participant WfSvc as ContentWorkflowServiceImpl
    participant PostSvc as PostServiceImpl
    participant Policy as GroupPostPolicyImpl (group SPI)
    participant GroupRepo as Group & GroupMember Repo
    participant PostRepo as Post & Revision Repo
    participant PostEnt as Post (entity)
    participant NotiSvc as Notification & GroupQuery
    participant Sse as SseService

    Note over Gate: Đã qua JWT + AccountGate (sid, vai trò DB hiện hành, bảo trì, BANNED)

    alt POST /api/v1/posts (Tạo nháp bài nhóm — G02)
        Gate->>Ctrl: createDraft(currentUser, req {groupId != null, isAnonymous})
        Ctrl->>Switch: requireOn(GROUP_ENABLED, currentUser) (bỏ qua nếu ADMIN)
        alt Cờ GROUP_ENABLED tắt và khác ADMIN
            Switch-->>Gate: ném FEATURE_DISABLED -> ApiExceptionHandler trả 403 "Hệ thống đang bận..."
        else Được phép đi tiếp
            Ctrl->>PostSvc: createDraft(authorId, draft) [Transactional]
            PostSvc->>Policy: evaluate(authorId, groupId)
            Policy->>GroupRepo: findById(groupId) + findByGroupIdAndUserId(groupId, authorId)
            GroupRepo-->>Policy: Optional~Group~, Optional~GroupMember~
            Policy-->>PostSvc: GroupPostContext {canPost, groupLocked, anonymousAllowed, preApprovalOn, isOwner, privacy}
            alt !canPost / groupLocked / (isAnonymous && !anonymousAllowed)
                PostSvc-->>Gate: ném 403/404/400 (không ghi DB)
            else Hợp lệ
                PostSvc->>PostEnt: Post.createDraft(authorId, groupId, ..., isAnonymous, now)
                PostSvc->>PostRepo: save(post) + syncAttachments + Poll + Classification (inactiveTagText)
                PostSvc-->>Gate: 201 Created PostDraftResponse
            end
        end
    else POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)
        Gate->>Ctrl: submitPost(currentUser, postId)
        Ctrl->>WfSvc: submitPost(currentUser, postId) (ngoài @Transactional)
        WfSvc->>PostSvc: readGroupId(postId)
        opt groupId != null
            WfSvc->>Switch: requireOn(GROUP_ENABLED, currentUser) (bỏ qua nếu ADMIN)
        end
        Note over WfSvc,NotiSvc: Mở giao dịch TransactionTemplate.execute
        WfSvc->>PostSvc: submit(currentUser, postId)
        PostSvc->>PostRepo: findById(postId) -> Post (managed)
        PostSvc->>Policy: evaluate(authorId, post.groupId)
        Policy->>GroupRepo: findById(groupId) + findByGroupIdAndUserId(groupId, authorId)
        GroupRepo-->>Policy: Group, GroupMember
        Policy-->>PostSvc: GroupPostContext
        alt !ctx.canPost (E25 mất tư cách thành viên / nhóm khóa-ẩn-xóa)
            PostSvc-->>WfSvc: ném 403/404 -> rollback TX
        else Hợp lệ gửi bài & 1-3 Topic & recordFeedback
            alt currentUser.isAdmin() || !Switch.isAiOn(AI_MODERATION)
                alt ctx.isOwner || !ctx.preApprovalOn (E24, E32 khi tắt duyệt trước, E33)
                    PostSvc->>PostEnt: publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)
                    PostSvc-->>WfSvc: SubmitOutcome(PUBLISHED, groupId, privacy, isAnonymous, firstPublish)
                    WfSvc->>NotiSvc: notify POST_PUBLISHED + MENTION (lọc thành viên nếu Private)
                    opt firstPublish && !post.isAnonymous
                        WfSvc->>NotiSvc: followerIds(authorId) -> lọc isMember nếu Private -> FOLLOWED_USER_NEW_POST
                    end
                else !ctx.isOwner && ctx.preApprovalOn (E24, E32 Admin không phải Owner)
                    PostSvc->>PostEnt: enterGroupReviewQueue(null) (PENDING, isAwaitingGroupReview=true)
                    PostSvc-->>WfSvc: SubmitOutcome(QUEUED_GROUP_REVIEW)
                end
            else User/Mod và AI_MODERATION đang bật (E18-E23, E28-E29)
                PostSvc->>PostEnt: markPendingScan(now) (PENDING, chưa vào hàng chờ)
                PostSvc-->>WfSvc: SubmitOutcome(PENDING_SCAN)
            end
            Note over WfSvc: Commit TransactionTemplate -> flush Post & Notification
            opt outcome == PUBLISHED
                Note over WfSvc,Sse: Sau commit
                WfSvc->>Sse: push thông báo cho người nhận
            end
            WfSvc-->>Gate: 200 OK SubmitPostResponse
        end
    else PUT /api/v1/posts/{id} (Sửa bài đã gửi trong nhóm — FR-M11-10.08/09)
        Gate->>Ctrl: updatePost(currentUser, postId, request)
        Ctrl->>WfSvc: updatePost(currentUser, postId, draft)
        WfSvc->>Switch: requireOn(GROUP_ENABLED, currentUser) (nếu groupId != null)
        WfSvc->>PostSvc: update(currentUser, postId, draft) [TransactionTemplate]
        PostSvc->>Policy: canEditOwnContent(authorId, post.groupId)
        alt Rời nhóm Private hoặc nhóm bị khóa/ẩn
            Policy-->>PostSvc: false -> ném 404 / 403 GROUP_LOCKED (rollback)
        else Public hoặc còn là thành viên Private
            PostSvc->>PostRepo: save(PostRevision) (nếu != DRAFT) + applyEdit + Classification + rescanRequestedAt
            PostSvc-->>Gate: 200 OK PostDraftResponse
        end
    end
```

![Sơ đồ tuần tự Server cho biến thể Bài viết trong nhóm](diagrams/group-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tạo nháp bài trong nhóm (`POST /api/v1/posts` — `G02`):** Sau khi `RequestGateFilter` hoàn tất JWT và `AccountGate` (`sid`, vai trò DB hiện hành, bảo trì, `BANNED`), request tạo nháp có `groupId != null` được chuyển tới `PostController.createDraft(currentUser, req)`.
2. **Kiểm tra công tắc tính năng nhóm `GROUP_ENABLED`:** Controller gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (ngoại lệ cho `ADMIN` theo `FR-M11-17.03`).
3. **Từ chối khi tính năng nhóm đang tắt (nhánh cờ tắt và khác `ADMIN`):** `FeatureSwitchService` ném `BusinessException(FEATURE_DISABLED)` để `ApiExceptionHandler` trả `403 Forbidden` kèm thông báo `"Hệ thống đang bận, vui lòng thử lại sau"` mà không mở giao dịch DB.
4. **Mở giao dịch tạo nháp bài nhóm (nhánh được phép đi tiếp):** Controller gọi `PostServiceImpl.createDraft(authorId, draft)` bên trong `@Transactional`.
5. **Đánh giá quyền đăng bài trong nhóm qua SPI đảo chiều:** `PostServiceImpl` gọi cổng `GroupPostPolicy.evaluate(authorId, groupId)` (interface ở tầng `post`, triển khai `GroupPostPolicyImpl` ở tầng `group` nhằm không vi phạm chiều phụ thuộc `ARCH-001 §5.2`).
6. **Truy vấn thực thể nhóm và tư cách thành viên:** `GroupPostPolicyImpl` gọi `GroupRepository.findById(groupId)` và `GroupMemberRepository.findByGroupIdAndUserId(groupId, authorId)`.
7. **Nhận dữ liệu `Group` và `GroupMember`:** Các repository trả về `Optional<Group>` và `Optional<GroupMember>` cho `GroupPostPolicyImpl`.
8. **Trả gói ngữ cảnh `GroupPostContext`:** `GroupPostPolicyImpl` tổng hợp kết quả thành `GroupPostContext { canPost, groupLocked, anonymousAllowed, preApprovalOn, isOwner, privacy }` trả về cho `PostServiceImpl`.
9. **Từ chối khi vi phạm điều kiện nhóm hoặc ẩn danh (nhánh không hợp lệ):** Nếu không phải thành viên (`403`/`404`), nhóm đang `LOCKED` (`403 GROUP_LOCKED`), nhóm bị ẩn/xóa (`404`), hoặc payload bật `isAnonymous = true` khi nhóm tắt ẩn danh (`400`), `PostServiceImpl` ném ngoại lệ mà không ghi DB.
10. **Khởi tạo thực thể `Post` gắn nhóm (nhánh hợp lệ):** `PostServiceImpl` gọi `Post.createDraft(authorId, groupId, ..., isAnonymous, now)` gán trạng thái `DRAFT`, lưu `groupId` và cờ `isAnonymous`.
11. **Lưu bài nháp cùng tệp tạm, bình chọn và phân loại:** `PostServiceImpl` lưu `Post` qua `PostRepository.save(post)`, đồng bộ tệp tạm (`syncAttachments`), bình chọn nháp (`Poll`), Chủ đề/Tag (`Classification`, cập nhật `inactiveTagText`) và `@mention` trong cùng giao dịch.
12. **Phản hồi tạo nháp bài nhóm thành công:** Giao dịch commit; `PostServiceImpl` trả `201 Created PostDraftResponse` về cho client.
13. **Tiếp nhận lệnh gửi bài trong nhóm (`POST /api/v1/posts/{id}/submit` — `SC-M03-004 E18–E33`):** `RequestGateFilter` chuyển request tới `ContentWorkflowController.submitPost(currentUser, postId)`.
14. **Gọi điều phối workflow ngoài `@Transactional`:** Controller gọi `ContentWorkflowServiceImpl.submitPost(currentUser, postId)` để tách bước kiểm cờ trước giao dịch và đẩy SSE sau commit.
15. **Đọc `groupId` của bài viết:** `ContentWorkflowServiceImpl` gọi `PostServiceImpl.readGroupId(postId)` để xác định bài có thuộc nhóm hay không.
16. **Kiểm tra công tắc `GROUP_ENABLED` (nhánh `groupId != null`):** `ContentWorkflowServiceImpl` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (bỏ qua nếu `ADMIN`).
17. **Mở giao dịch `TransactionTemplate` và gọi `PostServiceImpl.submit`:** `ContentWorkflowServiceImpl` mở giao dịch DB và ủy thác xử lý nghiệp vụ gửi bài cho `PostServiceImpl.submit(currentUser, postId)`.
18. **Tải bản ghi `Post` ở trạng thái managed:** `PostServiceImpl` gọi `PostRepository.findById(postId)` để kiểm tra quyền tác giả, trạng thái `DRAFT`/`REJECTED` và điều kiện tiêu đề/nội dung/Topic.
19. **Đánh giá lại chính sách nhóm tại thời điểm gửi:** `PostServiceImpl` gọi `GroupPostPolicyImpl.evaluate(authorId, post.groupId)` để bảo đảm tác giả vẫn là thành viên và nhóm chưa bị khóa/ẩn/xóa kể từ lúc lưu nháp (`SC-M03-004/E25`).
20. **Đọc lại `Group` và `GroupMember` từ DB:** `GroupPostPolicyImpl` gọi `GroupRepository.findById(groupId)` và `GroupMemberRepository.findByGroupIdAndUserId(groupId, authorId)`.
21. **Nhận thực thể `Group` và `GroupMember`:** Repository trả dữ liệu nhóm và tư cách thành viên hiện hành về `GroupPostPolicyImpl`.
22. **Trả `GroupPostContext` mới nhất:** `GroupPostPolicyImpl` trả ngữ cảnh quyền nhóm hiện tại về cho `PostServiceImpl`.
23. **Từ chối và rollback khi mất quyền đăng trong nhóm (nhánh `!ctx.canPost`):** Nếu tác giả vừa rời nhóm/bị kick (`E25`) hoặc nhóm vừa bị khóa/ẩn/xóa, `PostServiceImpl` ném `403`/`404` làm rollback giao dịch.
24. **Xuất bản ngay trong nhóm (nhánh `ADMIN` miễn quét hoặc AI tắt, và `ctx.isOwner || !ctx.preApprovalOn`):** Sau khi kiểm hợp lệ 1–3 Topic và gọi `recordFeedback`, `PostServiceImpl` gọi `post.publish(null, now)` đặt `publishState = PUBLISHED`, ghi `publishedAt` và bật `needsEmbedding = true` (bao gồm `OWNER` và `ADMIN` là `OWNER` `E33`).
25. **Trả `SubmitOutcome(PUBLISHED)` kèm ngữ cảnh nhóm và ẩn danh:** `PostServiceImpl` trả `SubmitOutcome(PUBLISHED, groupId, privacy, isAnonymous, firstPublish)` cho `ContentWorkflowServiceImpl`.
26. **Lưu thông báo đăng bài và `@mention` (có lọc thành viên Private):** `ContentWorkflowServiceImpl` gọi `NotificationService` lưu `POST_PUBLISHED` cho tác giả và `MENTION` (chỉ gửi tới người được phép xem nhóm nếu nhóm Private).
27. **Lọc và lưu thông báo `FOLLOWED_USER_NEW_POST` (nhánh `firstPublish && !post.isAnonymous`):** Với lần đăng đầu không ẩn danh (`BR-M11-16`), `ContentWorkflowServiceImpl` đọc `followerIds(authorId)`; nếu nhóm Private thì lọc qua `GroupQueryService.isMember` (`BR-M11-14`, `DEC-215`) rồi mới lưu thông báo.
28. **Đưa thẳng vào hàng chờ duyệt nhóm (nhánh `ADMIN` hoặc AI tắt, `!ctx.isOwner && ctx.preApprovalOn` — `E24`, `E32`):** Dù `ADMIN` miễn quét AI, nếu không là `OWNER` trong nhóm bật duyệt trước (`FR-M11-12.06`), `PostServiceImpl` gọi `post.enterGroupReviewQueue(null)` đặt `publishState = PENDING` và `isAwaitingGroupReview = true`.
29. **Trả `SubmitOutcome(QUEUED_GROUP_REVIEW)` về workflow:** `PostServiceImpl` báo kết quả bài đã vào hàng duyệt trước của nhóm.
30. **Đánh dấu bài chờ quét AI bất đồng bộ (nhánh User/Mod khi `AI_MODERATION` bật — `E18–E23`, `E28–E29`):** `PostServiceImpl` gọi `post.markPendingScan(now)` giữ `publishState = PENDING` chưa gán hàng chờ để `PostScanJob` xử lý sau 5 giây.
31. **Trả `SubmitOutcome(PENDING_SCAN)` về workflow:** `PostServiceImpl` báo bài đã sẵn sàng chờ quét AI.
32. **Commit giao dịch và đẩy SSE thông báo sau commit (nhánh `outcome == PUBLISHED`):** `TransactionTemplate` commit `Post` và `Notification` vào DB; sau đó `ContentWorkflowServiceImpl` gọi `SseService.push` đẩy thông báo theo thời gian thực.
33. **Phản hồi gửi bài nhóm thành công:** `ContentWorkflowServiceImpl` trả `200 OK SubmitPostResponse` về cho client.
34. **Tiếp nhận lệnh sửa bài đã gửi trong nhóm (`PUT /api/v1/posts/{id}` — `FR-M11-10.08/09`):** `RequestGateFilter` chuyển request `PUT` tới `ContentWorkflowController.updatePost(currentUser, postId, request)`.
35. **Gọi workflow cập nhật bài nhóm:** Controller ủy thác sang `ContentWorkflowServiceImpl.updatePost(currentUser, postId, draft)`.
36. **Kiểm tra công tắc `GROUP_ENABLED` cho bài nhóm:** Nếu `groupId != null`, `ContentWorkflowServiceImpl` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)` (ngoại lệ `ADMIN`).
37. **Mở giao dịch `TransactionTemplate` và gọi `PostServiceImpl.update`:** `ContentWorkflowServiceImpl` ủy thác cho `PostServiceImpl.update(currentUser, postId, draft)`.
38. **Kiểm tra quyền sửa bài cũ theo loại nhóm qua SPI:** `PostServiceImpl` gọi `GroupPostPolicyImpl.canEditOwnContent(authorId, post.groupId)` để phân biệt quy tắc rời nhóm Public (vẫn sửa được) với rời nhóm Private (cấm sửa) và nhóm bị khóa/ẩn.
39. **Từ chối sửa bài (nhánh rời nhóm Private hoặc nhóm bị khóa/ẩn):** `GroupPostPolicyImpl` trả `false`; `PostServiceImpl` ném `404 NOT_FOUND` (rời nhóm Private hoặc nhóm ẩn) hay `403 GROUP_LOCKED` (nhóm khóa) làm rollback giao dịch.
40. **Lưu lịch sử `PostRevision`, áp sửa và đặt quét lại (nhánh Public hoặc còn là thành viên Private):** `PostServiceImpl` lưu `PostRevision` (nếu `publishState != DRAFT`), gọi `applyEdit`, đồng bộ tệp/phân loại (`inactiveTagText`) và đặt `rescanRequestedAt` nếu `PUBLISHED && !isAdmin && AI_MODERATION` bật.
41. **Phản hồi cập nhật bài nhóm thành công:** Giao dịch commit; `PostServiceImpl` trả `200 OK PostDraftResponse` về cho client.

<!-- sequence-steps:authored:end -->

### 3.3. Tuần tự Server dùng chung — `PostScanJob` quét AI bất đồng bộ cho bài nhóm

`PostScanJob` xử lý bài nhóm theo cùng sơ đồ chuẩn tại **[M03_common/detail.md §5.3](../M03_common/detail.md#53-tuần-tự-server-dùng-chung--postscanjob-quét-ai-bất-đồng-bộ-5-giây-và-đẩy-sse-sau-commit)** (không kiểm cờ `GROUP_ENABLED`, gọi `GroupPostPolicy.evaluate` trong TX áp kết quả để định tuyến chính xác hàng chờ nhóm vs hàng chờ Mod hệ thống vs đăng thẳng).

[![Sơ đồ tuần tự Server dùng chung: PostScanJob quét AI bất đồng bộ](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhặt lô bài viết chờ quét và cần quét lại:** Theo chu kỳ 5 giây (`@Scheduled(fixedDelay = 5_000)`), `PostScanJob` gọi `PostScanServiceImpl.pickTasks(BATCH)` mà không kiểm cờ `GROUP_ENABLED` để các bài nhóm đã gửi không bị treo mãi ở `PENDING` (`IMP-G01`).
2. **Truy vấn bài chờ quét và bài cần quét lại:** `PostScanServiceImpl` gọi `PostRepository.findPendingUnclaimedAndRescanRequested(BATCH)` đọc các bài `PENDING` chưa vào hàng chờ và các bài `PUBLISHED` có `rescan_requested_at IS NOT NULL`.
3. **Đóng gói snapshot dữ liệu quét:** `PostRepository` trả dữ liệu tạo `List<ScanTask>` mang mốc `updatedAt`/`rescanRequestedAt`, tiêu đề, văn bản thuần, poll và URL ảnh (bỏ qua tài liệu).
4. **Trả lô `ScanTask` về job:** `PostScanServiceImpl` trả danh sách tác vụ cho `PostScanJob` duyệt tuần tự từng bài `t`.
5. **Bắt đầu bước gọi AI ngoài giao dịch DB (vòng lặp từng `ScanTask t`):** `PostScanJob` gọi `PostScanServiceImpl.callAi(t)` ngoài giao dịch để không giữ connection DB khi gọi OpenAI.
6. **Gửi nội dung tới cổng kiểm duyệt AI:** `PostScanServiceImpl` gọi `AiServiceImpl.scan(scanInput, AiSubject.post(t.postId))`.
7. **Phản hồi khi công tắc AI tắt (nhánh `AI_ENABLED` hoặc `AI_MODERATION` tắt):** `AiServiceImpl` trả `ModerationResult(AI_OFF)` mà không gọi OpenAI và không ghi `AiDecisionLog`.
8. **Gọi OpenAI Moderation lần 1 (nhánh AI đang bật):** `AiServiceImpl` gửi `POST /v1/moderations` với timeout 5 giây.
9. **Chờ 2 giây trước khi thử lại (nhánh lần 1 gặp lỗi mạng/timeout/5xx):** `AiServiceImpl` ngủ đúng 2 giây theo `FR-M13-01.05`.
10. **Thử lại gọi OpenAI đúng 1 lần:** `AiServiceImpl` gửi lại `POST /v1/moderations` với timeout 5 giây.
11. **Nhận 4 điểm nhóm vi phạm hoặc lỗi từ OpenAI:** `OpenAI Moderation API` trả kết quả chấm điểm (hoặc báo lỗi nếu cả hai lần thất bại) về `AiServiceImpl`.
12. **Tính điểm tối đa và lưu đúng 1 `AiDecisionLog`:** `AiServiceImpl` tính `maxScore`, `ViolationCategory`, `ScoreBand` và ghi duy nhất 1 bản ghi `AiDecisionLog` cho cả lần thử lại (`BR-M13-21`).
13. **Trả `ModerationResult` về dịch vụ quét:** `AiServiceImpl` trả `ModerationResult(SCORED | FAILED, score, category, band)` về `PostScanServiceImpl`.
14. **Trả gói `ScanCall` về job:** `PostScanServiceImpl` trả `ScanCall` về cho `PostScanJob`.
15. **Mở giao dịch DB riêng qua `TransactionTemplate`:** `PostScanJob` gọi `ContentWorkflowServiceImpl.applyScan(t, call)` để áp kết quả nguyên tử trong một giao dịch duy nhất.
16. **Ủy thác áp kết quả quét lên thực thể `Post`:** `ContentWorkflowServiceImpl` gọi `PostScanServiceImpl.apply(t, call)`.
17. **Đọc lại bản ghi `Post` mới nhất từ DB:** `PostScanServiceImpl` gọi `PostRepository.findById(t.postId)` để kiểm tra trạng thái lạc quan.
18. **Nhận entity `Post` managed:** `PostRepository` trả `Optional<Post>` đã được Hibernate hydrate.
19. **Bỏ qua kết quả cũ nếu bài đã thay đổi (nhánh trạng thái/mốc đã đổi):** Nếu bài bị xóa mềm hoặc đã sửa tiếp, `PostScanServiceImpl` trả `ScanApplied.SKIPPED` không ghi đè dữ liệu mới.
20. **Đánh giá lại chính sách nhóm qua SPI (nhánh `NEW_SUBMISSION`, `post.groupId != null`):** Trọng tâm của biến thể nhóm — `PostScanServiceImpl` gọi `GroupPostPolicy.evaluate(post.authorId, post.groupId)` để biết `canPost`, `isOwner`, `preApprovalOn` và `privacy` (nếu `!canPost` do nhóm vừa khóa/xóa thì thu hồi an toàn về `DRAFT`, `IMP-G05`).
21. **Nhận ngữ cảnh `GroupPostContext`:** `GroupPostPolicy` trả về `{ canPost, isOwner, preApprovalOn, privacy }` làm căn cứ định tuyến ma trận M11.
22. **Từ chối bài vi phạm nặng (nhánh `NEW_SUBMISSION`, `band == HIGH`, `score >= 0.9` — `E23`):** Áp dụng cho cả thành viên lẫn `OWNER`; `PostScanServiceImpl` gọi `post.markAiRejected(score, category, now)` đặt `publishState = REJECTED`, lưu `violationCategory` và `rejectedAt`.
23. **Trả `ScanApplied(REJECTED_BY_AI, finding)` về workflow:** `PostScanServiceImpl` chuyển `finding` về `ContentWorkflowServiceImpl`.
24. **Áp dụng hậu quả kiểm duyệt AI:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để phát cảnh cáo AI (hoặc đánh dấu `BAN_REQUIRED` / mục AI cho Admin).
25. **Nhận kết quả áp dụng cảnh cáo:** `AiFindingsService` trả về `FindingApplied { aiWarningIssued, banRequested }`.
26. **Lưu thông báo từ chối cho tác giả:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu `POST_REJECTED` hoặc thông báo gộp `DEC-198` (trên UI bài bị AI từ chối có cả nút "Sửa bài" và "Khiếu nại", khác bài bị quản trị nhóm từ chối — `IMP-G06`).
27. **Đưa bài `OWNER` nghi ngờ/lỗi vào hàng chờ Mod hệ thống (nhánh `SUSPICIOUS` `[0.5, 0.9)` hoặc `FAILED`/`AI_OFF`, `OWNER` nhóm — `E21`, `E29`):** Để tránh `OWNER` tự duyệt bài nghi ngờ của mình (`FR-M11-12.18`), `PostScanServiceImpl` gọi `post.enterSystemReviewQueue(scoreOrNull)` bật `isInReviewQueue = true`.
28. **Đưa bài thành viên nghi ngờ/lỗi vào hàng chờ nhóm (nhánh `SUSPICIOUS`/`FAILED`/`AI_OFF`, thành viên khác `OWNER` — `E20`, `E28`):** `PostScanServiceImpl` gọi `post.enterGroupReviewQueue(scoreOrNull)` bật `isAwaitingGroupReview = true` ngay cả khi nhóm tắt duyệt trước (`FR-M11-12.15`).
29. **Trả `ScanApplied(QUEUED_FOR_REVIEW)` về workflow:** `PostScanServiceImpl` báo bài đã được đưa vào đúng hàng chờ.
30. **Chuyển vào hàng duyệt trước của nhóm (nhánh `CLEAN` `< 0.5`, thành viên khác `OWNER` khi `preApprovalOn == true` — `E18`):** Dù nội dung sạch, bài vẫn cần quản trị nhóm phê duyệt nên `PostScanServiceImpl` gọi `post.enterGroupReviewQueue(score)`.
31. **Trả `ScanApplied(QUEUED_FOR_GROUP_REVIEW)` về workflow:** `PostScanServiceImpl` báo bài đang chờ quản trị nhóm duyệt.
32. **Xuất bản bài trong nhóm (nhánh `CLEAN` `< 0.5`, `OWNER` `E22` hoặc nhóm tắt duyệt trước `E19`):** `PostScanServiceImpl` gọi `post.publish(score, now)` đặt `publishState = PUBLISHED`, ghi `publishedAt` lần đầu và bật `needsEmbedding = true`.
33. **Trả `ScanApplied(PUBLISHED, firstPublish)` về workflow:** `PostScanServiceImpl` báo kết quả xuất bản về `ContentWorkflowServiceImpl`.
34. **Lưu thông báo xuất bản và `@mention`:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu `POST_PUBLISHED` và `MENTION` (lọc người có quyền xem nhóm nếu Private).
35. **Lấy danh sách follower (nhánh `firstPublish && !post.isAnonymous`):** Bỏ qua hoàn toàn nếu bài đăng ẩn danh (`IMP-G04`); ngược lại gọi `InteractionQueryService.followerIds(authorId)`.
36. **Nhận tập `followerIds`:** `InteractionQueryService` trả `Set<Long> followerIds` về `ContentWorkflowServiceImpl`.
37. **Lọc thành viên Private và lưu thông báo `FOLLOWED_USER_NEW_POST`:** Với nhóm Private, `ContentWorkflowServiceImpl` lọc giữ các follower đang là thành viên nhóm (`IMP-G03`, `DEC-215`) rồi mới lưu thông báo `FOLLOWED_USER_NEW_POST`.
38. **Xóa cờ yêu cầu quét lại (nhánh `RESCAN` bài nhóm đã sửa):** `PostScanServiceImpl` gọi `post.clearRescanRequest()` xóa `rescan_requested_at`.
39. **Gắn cờ bài viết khi quét lại có điểm `>= 0.5` (kể cả `>= 0.9`, `BR-M03-26`):** `PostScanServiceImpl` gọi `post.markFlagged(score)` đặt `modState = FLAGGED`, giữ nguyên `publishState = PUBLISHED`.
40. **Trả `ScanApplied(FLAGGED, finding)` về workflow:** `PostScanServiceImpl` trả kết quả gắn cờ cho `ContentWorkflowServiceImpl`.
41. **Đưa mục AI vào vụ việc `ReportCase` mở:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để thêm mục AI vào `ReportCase` `OPEN`.
42. **Giữ nguyên trạng thái đang đăng (nhánh `RESCAN`, điểm `< 0.5` hoặc `FAILED`/`AI_OFF`):** `PostScanServiceImpl` trả `ScanApplied(KEPT_PUBLISHED)` mà không đổi trạng thái.
43. **Commit giao dịch và trả `ScanApplied` về job:** `TransactionTemplate` commit toàn bộ `Post`, `ReportCase`, `Warning` và `Notification` vào DB rồi trả `ScanApplied` cho `PostScanJob`.
44. **Gọi đẩy SSE sau commit (nhánh `applied != SKIPPED`):** Ngoài giao dịch DB, `PostScanJob` gọi `ContentWorkflowServiceImpl.pushScanCompleted(applied)`.
45. **Đẩy sự kiện `post.scan-completed` tới trình duyệt tác giả:** `ContentWorkflowServiceImpl` gọi `SseService.push(authorId, "post.scan-completed", { postId, publishState, modState, outcome })` để `PostDetailPage` tự động làm mới ngay.
46. **Đẩy sự kiện thông báo theo thời gian thực:** `ContentWorkflowServiceImpl` gọi `SseService.push(...)` gửi `notification.created` và `notification.unread-count` cho các người nhận có thông báo vừa lưu.

<!-- sequence-steps:authored:end -->

---

## 4. Kiểm chứng và quyết định còn mở

### 4.1. Ma trận kiểm chứng kịch bản nghiệp vụ nhóm (SC-M03 & FR-M11)

| Mã SC / FR & nhánh | Đầu vào tiêu biểu | HTTP status & `code` | Trạng thái lưu trữ, hiệu ứng và giao diện kỳ vọng |
|---|---|---|---|
| `SC-M03-004` E18 | Member gửi bài vào `G31` (`preApprovalOn = true`), AI bật, `maxScore = 0.20` | `200 PENDING_SCAN` → SSE `QUEUED_GROUP_REVIEW` | `publishState = PENDING`, `isAwaitingGroupReview = true`, `isInReviewQueue = false` (chỉ vào hàng chờ nhóm, không vào hàng Mod hệ thống). |
| `SC-M03-004` E19 | Member gửi bài vào `G31` (`preApprovalOn = false`), AI bật, `maxScore = 0.20` | `200 PENDING_SCAN` → SSE `PUBLISHED` | `publishState = PUBLISHED`, `publishedAt = now`, `needsEmbedding = true`; gửi `POST_PUBLISHED` + `FOLLOWED_USER_NEW_POST` (đã lọc ẩn danh & nhóm Private). |
| `SC-M03-004` E20 | Member gửi bài vào `G31` (`preApprovalOn = false`), AI bật, `maxScore = 0.60` | `200 PENDING_SCAN` → SSE `QUEUED_GROUP_REVIEW` | `publishState = PENDING`, `isAwaitingGroupReview = true`, `scanScore = 0.60` (vào hàng chờ nhóm dù duyệt trước tắt). |
| `SC-M03-004` E21 | `OWNER` gửi bài trong `G31`, AI bật, `maxScore = 0.60` | `200 PENDING_SCAN` → SSE `QUEUED_SYSTEM_REVIEW` | `publishState = PENDING`, `isInReviewQueue = true`, `isAwaitingGroupReview = false` (vào hàng chờ **Mod hệ thống**, không vào hàng nhóm — `BR-M03-25`, `FR-M11-12.18`). |
| `SC-M03-004` E22 | `OWNER` gửi bài trong `G31` (`preApprovalOn = true`), AI bật, `maxScore = 0.20` | `200 PENDING_SCAN` → SSE `PUBLISHED` | `publishState = PUBLISHED` bỏ qua hàng duyệt nhóm bất kể `preApprovalOn` (`FR-M11-12.19`). |
| `SC-M03-004` E23 | Member hoặc `OWNER` gửi bài trong `G31`, AI bật, `maxScore = 0.90` | `200 PENDING_SCAN` → SSE `REJECTED` | `publishState = REJECTED`, `violationCategory` được lưu, `AiFindingsService.apply`; tác giả thấy nút "Sửa bài" và nút "Khiếu nại" (`M09` — `FR-M11-13.12`). |
| `SC-M03-004` E24 | Member (`preApprovalOn` bật/tắt) hoặc `OWNER` gửi bài nhóm khi AI tổng / `AI_MODERATION` tắt | `200 QUEUED_GROUP_REVIEW` hoặc `200 PUBLISHED` | Không gọi AI; Member + bật duyệt trước → `isAwaitingGroupReview = true`; Member + tắt duyệt trước hoặc `OWNER` → `PUBLISHED` ngay. |
| `SC-M03-004` E25 | Người không còn là thành viên gửi bài vào `G31` | `403 FORBIDDEN` (Public) / `404 NOT_FOUND` (Private) | Từ chối ngay, không công bố hay đổi trạng thái bài. |
| `SC-M03-004` E28 | Member gửi bài nhóm (`preApprovalOn = false`), AI lỗi cả 2 lần (retry sau 2s) | `200 PENDING_SCAN` → SSE `QUEUED_GROUP_REVIEW` | Ghi 1 `AiDecisionLog(isSuccess = false)`, đặt `isAwaitingGroupReview = true` dù duyệt trước tắt (`FR-M11-12.15`). |
| `SC-M03-004` E29 | `OWNER` gửi bài nhóm, AI lỗi cả 2 lần | `200 PENDING_SCAN` → SSE `QUEUED_SYSTEM_REVIEW` | Ghi 1 `AiDecisionLog(isSuccess = false)`, đặt `isInReviewQueue = true` (hàng Mod hệ thống — `FR-M11-12.18`). |
| `SC-M03-004` E32 | `ADMIN` gửi bài vào `G31` (không phải `OWNER`, `preApprovalOn = true`) | `200 QUEUED_GROUP_REVIEW` | Miễn quét AI nhưng **không** miễn duyệt nhóm: `isAwaitingGroupReview = true` (`FR-M11-12.06`); nếu `preApprovalOn = false` thì `PUBLISHED`. |
| `SC-M03-004` E33 | `ADMIN` là `OWNER` gửi bài vào `G31` (`preApprovalOn = true`) | `200 PUBLISHED` | Miễn quét AI và bỏ hàng duyệt nhóm: `PUBLISHED` ngay (`FR-M11-12.20`). |
| `FR-M11-12.07..10` | Tạo bài nhóm với `isAnonymous = true` khi `isAnonymousOn = true` vs `false` | `201 Created` vs `400 VALIDATION_FAILED` | Lưu `is_anonymous = true` kèm `author_id` thật khi bật; từ chối khi tắt; bài ẩn danh không gửi `FOLLOWED_USER_NEW_POST`. |
| `FR-M11-16.04` | Thành viên hoặc `OWNER` tạo/gửi/sửa bài khi nhóm `modState = LOCKED` | `403 GROUP_LOCKED` | Từ chối toàn bộ kể cả `OWNER` và `GROUP_MOD`. |
| `FR-M11-15.05`, `FR-M11-16.01` | Gửi/sửa bài khi nhóm `isDeleted = true` hoặc `modState = HIDDEN` | `404 NOT_FOUND` | Từ chối, không lộ sự tồn tại. |
| `FR-M11-17.01/03/08` | Cờ `GROUP_ENABLED = OFF`: User/Mod mở/tạo/gửi bài nhóm vs `ADMIN` | `403 FEATURE_DISABLED` (User/Mod) / `200`/`201` (`ADMIN`) | User/Mod thấy `"Hệ thống đang bận, vui lòng thử lại sau"`; `ADMIN` thao tác bình thường. |
| `FR-M11-10.08/09` | Tác giả đã rời nhóm sửa bài của mình: nhóm Public vs nhóm Private | `200 OK` (Public) / `404 NOT_FOUND` (Private) | Public cho phép sửa và ghi `PostRevision`; Private từ chối qua `GroupPostPolicy.canEditOwnContent`. |

### 4.2. Kiểm chứng mức triển khai (Implementation-only checks)

| Mã kiểm chứng | Nguồn thiết kế | Kịch bản kỹ thuật & kết quả kỳ vọng |
|---|---|---|
| `IMP-G01` | `ARCH-001 §5.5`, `§5.12` | **Cờ `GROUP_ENABLED` bị tắt SAU khi User đã gửi bài nhóm (`PENDING_SCAN`):** `PostScanJob` không gọi `requireOn(GROUP_ENABLED)` nên vẫn quét xong và cập nhật DB (`PUBLISHED` / `isAwaitingGroupReview = true` / `REJECTED`) bình thường; bài không bị treo mãi ở `PENDING`. |
| `IMP-G02` | `ARCH-001 §5.1`, `§5.23` | **Kiểm ranh giới ArchUnit:** `vn.ishare.post..` chỉ import `GroupPostPolicy` (trong chính `post`), tuyệt đối không import lớp nào thuộc `vn.ishare.group..`. |
| `IMP-G03` | `BR-M11-14`, `DEC-215` | **Xuất bản bài nhóm Private có follower ngoài nhóm:** `ContentWorkflowService` lọc danh sách `followerIds` qua `GroupQueryService.isMember(fid, groupId)` → người theo dõi không phải thành viên Private **không** nhận thông báo `FOLLOWED_USER_NEW_POST`. |
| `IMP-G04` | `BR-M11-16`, `DEC-215` | **Xuất bản bài ẩn danh (`isAnonymous = true`) trong nhóm Public:** không gửi `FOLLOWED_USER_NEW_POST` cho bất kỳ follower nào (tránh lộ danh tính tác giả thật qua thông báo). |
| `IMP-G05` | Đề xuất thiết kế (race condition bất đồng bộ) | **Nhóm bị khóa/ẩn/xóa hoặc tác giả bị kick trong 5 giây đang chờ `PostScanJob`:** `PostScanService.apply` gọi lại `GroupPostPolicy.evaluate` thấy `!canPost` → không xuất bản và không đưa vào hàng chờ nhóm, thu hồi an toàn về `DRAFT` + đẩy SSE `post.scan-completed`. |
| `IMP-G06` | `BR-M11-21`, `FR-M11-13.07/12` | **Bài nhóm bị nhóm từ chối vs bị AI tự từ chối:** trên `SCR-M03-02`, bài có `rejectionReason != null && violationCategory == null` (nhóm từ chối) ẩn nút "Khiếu nại" (chỉ có "Sửa bài" để gửi lại qua cổng nhóm); bài có `violationCategory != null` (AI từ chối) hiện cả "Sửa bài" và "Khiếu nại". |

### 4.3. Xung đột SC–ARCH và quyết định còn mở

- Kế thừa toàn bộ 5 mục xung đột/sai lệch/phụ thuộc đã ghi nhận ở [M03_non-group-post/detail.md §4.3](../M03_non-group-post/detail.md#43-xung-đột-scarch-sai-lệch-ui-và-phụ-thuộc-chờ-chốt) (`POST /posts/{id}/topic-suggestions` trên bài chưa lưu, `PUT /posts/{id}` qua `ContentWorkflowController`, lệch artboard `warned` & `rejected-ai`, delta `DB-M03`/`DB-M05` & `sse.ts`).
- **Bổ sung riêng cho biến thể nhóm:**
  1. **Đề xuất thiết kế cho race condition khi nhóm bị khóa/xóa hoặc thành viên rời nhóm trong lúc `PostScanJob` chạy (`IMP-G05`):** FR/SC chưa nêu trạng thái đích khi sự kiện nhóm xảy ra giữa lúc bài đang quét; thiết kế chọn phương án an toàn không công khai — chuyển về `DRAFT` để tránh treo vĩnh viễn ở `PENDING`.
  2. **Đề xuất kiểm cờ `GROUP_ENABLED` cho `POST /posts`, `PUT /posts/{id}`, `POST /posts/{id}/submit`:** theo `ARCH-001 §5.5`, kiểm cờ tại điểm vào controller/workflow cho mọi bài có `groupId != null` (ngoại lệ `ADMIN`), không đặt cờ trong `GroupPostPolicyImpl` hay `PostScanJob`.
  3. **Bổ sung `SCR-M03-02` copy phân biệt hàng chờ nhóm vs hàng chờ Mod hệ thống:** artboard `SCR-M03-02--pending` hiện dùng một câu chung; đề xuất hiển thị rõ `"Bài đang chờ quản trị viên nhóm duyệt"` khi `isAwaitingGroupReview = true` và `"Bài đang chờ Mod hệ thống duyệt"` khi `isInReviewQueue = true`.
