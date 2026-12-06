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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Thành viên / Owner / Admin` → `GroupPage (SCR-M11-03)` — `mở /g/{groupId} và bấm "Đăng bài trong nhóm"`
2. `GroupPage (SCR-M11-03)` → `PostEditorPage (SCR-M03-01)` — `điều hướng /write?group={groupId}`
3. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `getGroup(groupId) + getTopics() + getConfigPublic()`
4. `Feature API & shared/api.ts` → `Server (/api/v1)` — `GET /api/v1/groups/{groupId}`
5. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `403 ProblemDetail ("Hệ thống đang bận, vui lòng thử lại sau") -> hiện ErrorState` · Nhánh `403 FEATURE_DISABLED (cờ GROUP_ENABLED tắt, khác ADMIN)`
6. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `hiện dòng "Đăng trong nhóm {name}" và Switch "Đăng ẩn danh" nếu anonymousOn=true` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}`
7. `Thành viên / Owner / Admin` → `PostEditorPage (SCR-M03-01)` — `nhập tiêu đề, nội dung, chọn Chủ đề, bật/tắt "Đăng ẩn danh" rồi bấm "Gửi bài"`
8. `PostEditorPage (SCR-M03-01)` → `PostEditorPage (SCR-M03-01)` — `đặt isSubmitting=true (SCR-M03-01 pending)`
9. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `createDraft / updatePost (kèm groupId, isAnonymous, attachments {keep, add})` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `Chưa lưu nháp (postId == null) hoặc isDirty == true`
10. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts hoặc PUT /api/v1/posts/{id}`
11. `Server (/api/v1)` → `Feature API & shared/api.ts` — `201 / 200 PostDraftResponse {id} hoặc 403 GROUP_LOCKED / 403 FEATURE_DISABLED`
12. `Feature API & shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `lưu postId, đặt isDirty=false`
13. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `submitPost(postId)` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}`
14. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/submit`
15. `Server (/api/v1)` → `Feature API & shared/api.ts` — `401 TOKEN_EXPIRED -> refreshOnce() -> gửi lại POST /posts/{id}/submit` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `401 TOKEN_EXPIRED`
16. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PENDING, outcome: PENDING_SCAN}` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `200 OK {outcome: PENDING_SCAN} (User/Mod, AI bật)`
17. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> GET /posts/{id} (hiện "Đang kiểm duyệt" — scanning)`
18. `Server (/api/v1)` → `shared/sse.ts` — `SSE "post.scan-completed" {postId, publishState, outcome}`
19. `shared/sse.ts` → `PostDetailPage (SCR-M03-02)` — `invalidateQueries(['post', postId]) -> GET /posts/{id}`
20. `PostDetailPage (SCR-M03-02)` → `Thành viên / Owner / Admin` — `cập nhật Đã đăng / Chờ nhóm duyệt / Chờ Mod (Owner) / Bị từ chối AI (+ Khiếu nại)`
21. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `200 OK {outcome: QUEUED_GROUP_REVIEW} (Admin khác Owner hoặc AI tắt, duyệt trước bật)`
22. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện trạng thái "Chờ duyệt" trong hàng chờ nhóm`
23. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PUBLISHED, publishedAt}` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `200 OK {outcome: PUBLISHED} (Owner hoặc duyệt trước tắt khi Admin/AI tắt)`
24. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiển thị bài Đã đăng ngay (ẩn tên nếu isAnonymous)`
25. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `ProblemDetail -> tắt isSubmitting, hiện lỗi ngữ cảnh, giữ nguyên bài soạn` · Nhánh `200 OK GroupView {name, privacy, modState, anonymousOn, preApprovalOn, myRole}` → `403 FEATURE_DISABLED / 403 GROUP_LOCKED / 403 FORBIDDEN / 404 NOT_FOUND / 400 VALIDATION_FAILED`

<!-- sequence-steps:end -->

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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `Post & ContentWorkflow Controller` — `createDraft(currentUser, req {groupId != null, isAnonymous})` · Nhánh `POST /api/v1/posts (Tạo nháp bài nhóm — G02)`
   - Ngữ cảnh: `Đã qua JWT + AccountGate (sid, vai trò DB hiện hành, bảo trì, BANNED)`
2. `Post & ContentWorkflow Controller` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser) (bỏ qua nếu ADMIN)`
3. `FeatureSwitchService` → `RequestGateFilter` — `ném FEATURE_DISABLED -> ApiExceptionHandler trả 403 "Hệ thống đang bận..."` · Nhánh `POST /api/v1/posts (Tạo nháp bài nhóm — G02)` → `Cờ GROUP_ENABLED tắt và khác ADMIN`
4. `Post & ContentWorkflow Controller` → `PostServiceImpl` — `createDraft(authorId, draft) [Transactional]` · Nhánh `POST /api/v1/posts (Tạo nháp bài nhóm — G02)` → `Được phép đi tiếp`
5. `PostServiceImpl` → `GroupPostPolicyImpl (group SPI)` — `evaluate(authorId, groupId)`
6. `GroupPostPolicyImpl (group SPI)` → `Group & GroupMember Repo` — `findById(groupId) + findByGroupIdAndUserId(groupId, authorId)`
7. `Group & GroupMember Repo` → `GroupPostPolicyImpl (group SPI)` — `Optional~Group~, Optional~GroupMember~`
8. `GroupPostPolicyImpl (group SPI)` → `PostServiceImpl` — `GroupPostContext {canPost, groupLocked, anonymousAllowed, preApprovalOn, isOwner, privacy}`
9. `PostServiceImpl` → `RequestGateFilter` — `ném 403/404/400 (không ghi DB)` · Nhánh `POST /api/v1/posts (Tạo nháp bài nhóm — G02)` → `Được phép đi tiếp` → `!canPost / groupLocked / (isAnonymous && !anonymousAllowed)`
10. `PostServiceImpl` → `Post (entity)` — `Post.createDraft(authorId, groupId, ..., isAnonymous, now)` · Nhánh `POST /api/v1/posts (Tạo nháp bài nhóm — G02)` → `Được phép đi tiếp` → `Hợp lệ`
11. `PostServiceImpl` → `Post & Revision Repo` — `save(post) + syncAttachments + Poll + Classification (inactiveTagText)`
12. `PostServiceImpl` → `RequestGateFilter` — `201 Created PostDraftResponse`
13. `RequestGateFilter` → `Post & ContentWorkflow Controller` — `submitPost(currentUser, postId)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)`
14. `Post & ContentWorkflow Controller` → `ContentWorkflowServiceImpl` — `submitPost(currentUser, postId) (ngoài @Transactional)`
15. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `readGroupId(postId)`
16. `ContentWorkflowServiceImpl` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser) (bỏ qua nếu ADMIN)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `groupId != null`
17. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `submit(currentUser, postId)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)`
   - Ngữ cảnh: `Mở giao dịch TransactionTemplate.execute`
18. `PostServiceImpl` → `Post & Revision Repo` — `findById(postId) -> Post (managed)`
19. `PostServiceImpl` → `GroupPostPolicyImpl (group SPI)` — `evaluate(authorId, post.groupId)`
20. `GroupPostPolicyImpl (group SPI)` → `Group & GroupMember Repo` — `findById(groupId) + findByGroupIdAndUserId(groupId, authorId)`
21. `Group & GroupMember Repo` → `GroupPostPolicyImpl (group SPI)` — `Group, GroupMember`
22. `GroupPostPolicyImpl (group SPI)` → `PostServiceImpl` — `GroupPostContext`
23. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `ném 403/404 -> rollback TX` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `!ctx.canPost (E25 mất tư cách thành viên / nhóm khóa-ẩn-xóa)`
24. `PostServiceImpl` → `Post (entity)` — `publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback` → `currentUser.isAdmin() || !Switch.isAiOn(AI_MODERATION)` → `ctx.isOwner || !ctx.preApprovalOn (E24, E32 khi tắt duyệt trước, E33)`
25. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitOutcome(PUBLISHED, groupId, privacy, isAnonymous, firstPublish)`
26. `ContentWorkflowServiceImpl` → `Notification & GroupQuery` — `notify POST_PUBLISHED + MENTION (lọc thành viên nếu Private)`
27. `ContentWorkflowServiceImpl` → `Notification & GroupQuery` — `followerIds(authorId) -> lọc isMember nếu Private -> FOLLOWED_USER_NEW_POST` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback` → `currentUser.isAdmin() || !Switch.isAiOn(AI_MODERATION)` → `ctx.isOwner || !ctx.preApprovalOn (E24, E32 khi tắt duyệt trước, E33)` → `firstPublish && !post.isAnonymous`
28. `PostServiceImpl` → `Post (entity)` — `enterGroupReviewQueue(null) (PENDING, isAwaitingGroupReview=true)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback` → `currentUser.isAdmin() || !Switch.isAiOn(AI_MODERATION)` → `!ctx.isOwner && ctx.preApprovalOn (E24, E32 Admin không phải Owner)`
29. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitOutcome(QUEUED_GROUP_REVIEW)`
30. `PostServiceImpl` → `Post (entity)` — `markPendingScan(now) (PENDING, chưa vào hàng chờ)` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback` → `User/Mod và AI_MODERATION đang bật (E18-E23, E28-E29)`
31. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitOutcome(PENDING_SCAN)`
32. `ContentWorkflowServiceImpl` → `SseService` — `push thông báo cho người nhận` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback` → `outcome == PUBLISHED`
   - Ngữ cảnh: `Commit TransactionTemplate -> flush Post & Notification` · `Sau commit`
33. `ContentWorkflowServiceImpl` → `RequestGateFilter` — `200 OK SubmitPostResponse` · Nhánh `POST /api/v1/posts/{id}/submit (Gửi bài nhóm — SC-M03-004 E18-E25, E28-E29, E32-E33)` → `Hợp lệ gửi bài & 1-3 Topic & recordFeedback`
34. `RequestGateFilter` → `Post & ContentWorkflow Controller` — `updatePost(currentUser, postId, request)` · Nhánh `PUT /api/v1/posts/{id} (Sửa bài đã gửi trong nhóm — FR-M11-10.08/09)`
35. `Post & ContentWorkflow Controller` → `ContentWorkflowServiceImpl` — `updatePost(currentUser, postId, draft)`
36. `ContentWorkflowServiceImpl` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser) (nếu groupId != null)`
37. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `update(currentUser, postId, draft) [TransactionTemplate]`
38. `PostServiceImpl` → `GroupPostPolicyImpl (group SPI)` — `canEditOwnContent(authorId, post.groupId)`
39. `GroupPostPolicyImpl (group SPI)` → `PostServiceImpl` — `false -> ném 404 / 403 GROUP_LOCKED (rollback)` · Nhánh `PUT /api/v1/posts/{id} (Sửa bài đã gửi trong nhóm — FR-M11-10.08/09)` → `Rời nhóm Private hoặc nhóm bị khóa/ẩn`
40. `PostServiceImpl` → `Post & Revision Repo` — `save(PostRevision) (nếu != DRAFT) + applyEdit + Classification + rescanRequestedAt` · Nhánh `PUT /api/v1/posts/{id} (Sửa bài đã gửi trong nhóm — FR-M11-10.08/09)` → `Public hoặc còn là thành viên Private`
41. `PostServiceImpl` → `RequestGateFilter` — `200 OK PostDraftResponse`

<!-- sequence-steps:end -->

### 3.3. Tuần tự Server dùng chung — `PostScanJob` quét AI bất đồng bộ cho bài nhóm

`PostScanJob` xử lý bài nhóm theo cùng sơ đồ chuẩn tại **[M03_common/detail.md §5.3](../M03_common/detail.md#53-tuần-tự-server-dùng-chung--postscanjob-quét-ai-bất-đồng-bộ-5-giây-và-đẩy-sse-sau-commit)** (không kiểm cờ `GROUP_ENABLED`, gọi `GroupPostPolicy.evaluate` trong TX áp kết quả để định tuyến chính xác hàng chờ nhóm vs hàng chờ Mod hệ thống vs đăng thẳng).

[![Sơ đồ tuần tự Server dùng chung: PostScanJob quét AI bất đồng bộ](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `PostScanJob (workflow, 5s)` → `PostScanServiceImpl (post)` — `pickTasks(BATCH)`
2. `PostScanServiceImpl (post)` → `PostRepository` — `findPendingUnclaimedAndRescanRequested(BATCH)`
3. `PostRepository` → `PostScanServiceImpl (post)` — `List~ScanTask~ (snapshot updatedAt / rescanRequestedAt, ảnh, poll, chữ)`
4. `PostScanServiceImpl (post)` → `PostScanJob (workflow, 5s)` — `List~ScanTask~`
5. `PostScanJob (workflow, 5s)` → `PostScanServiceImpl (post)` — `callAi(t)` · Nhánh `Với từng ScanTask t trong lô`
   - Ngữ cảnh: `Bước gọi AI chạy NGOÀI giao dịch DB (không giữ connection pool)`
6. `PostScanServiceImpl (post)` → `AiServiceImpl (ai)` — `scan(scanInput, AiSubject.post(t.postId))`
7. `AiServiceImpl (ai)` → `PostScanServiceImpl (post)` — `ModerationResult(AI_OFF) (không ghi AiDecisionLog)` · Nhánh `Với từng ScanTask t trong lô` → `AI_ENABLED hoặc AI_MODERATION đang tắt`
8. `AiServiceImpl (ai)` → `OpenAI Moderation API` — `POST /v1/moderations (timeout 5s)` · Nhánh `Với từng ScanTask t trong lô` → `AI đang bật`
9. `AiServiceImpl (ai)` → `AiServiceImpl (ai)` — `chờ 2 giây (FR-M13-01.05)` · Nhánh `Với từng ScanTask t trong lô` → `AI đang bật` → `Lần 1 lỗi mạng / timeout / 5xx`
10. `AiServiceImpl (ai)` → `OpenAI Moderation API` — `POST /v1/moderations (thử lại đúng 1 lần, timeout 5s)`
11. `OpenAI Moderation API` → `AiServiceImpl (ai)` — `4 điểm nhóm vi phạm hoặc lỗi` · Nhánh `Với từng ScanTask t trong lô` → `AI đang bật`
12. `AiServiceImpl (ai)` → `AiServiceImpl (ai)` — `tính maxScore, ViolationCategory, ScoreBand, lưu 1 AiDecisionLog`
13. `AiServiceImpl (ai)` → `PostScanServiceImpl (post)` — `ModerationResult(SCORED | FAILED, score, category, band)`
14. `PostScanServiceImpl (post)` → `PostScanJob (workflow, 5s)` — `ScanCall` · Nhánh `Với từng ScanTask t trong lô`
15. `PostScanJob (workflow, 5s)` → `ContentWorkflowServiceImpl` — `applyScan(t, call) [TransactionTemplate]`
   - Ngữ cảnh: `Mở giao dịch DB riêng qua TransactionTemplate.execute`
16. `ContentWorkflowServiceImpl` → `PostScanServiceImpl (post)` — `apply(t, call)`
17. `PostScanServiceImpl (post)` → `PostRepository` — `findById(t.postId)`
18. `PostRepository` → `PostScanServiceImpl (post)` — `Optional~Post~ (managed)`
19. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied.SKIPPED (bỏ kết quả cũ, không ghi đè)` · Nhánh `Với từng ScanTask t trong lô` → `Trạng thái / mốc đã đổi (xóa mềm, sửa tiếp, đã xử lý)`
20. `PostScanServiceImpl (post)` → `GroupPostPolicy (SPI)` — `evaluate(post.authorId, post.groupId)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `post.groupId != null`
21. `GroupPostPolicy (SPI)` → `PostScanServiceImpl (post)` — `GroupPostContext {canPost, isOwner, preApprovalOn, privacy}`
22. `PostScanServiceImpl (post)` → `Post (entity)` — `markAiRejected(score, category, now)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == HIGH (score >= 0.9)`
23. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(REJECTED_BY_AI, finding)`
24. `ContentWorkflowServiceImpl` → `AiFindingsService (administration)` — `apply(finding)`
25. `AiFindingsService (administration)` → `ContentWorkflowServiceImpl` — `FindingApplied {aiWarningIssued, banRequested}`
26. `ContentWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_REJECTED hoặc thông báo gộp DEC-198)`
27. `PostScanServiceImpl (post)` → `Post (entity)` — `enterSystemReviewQueue(scoreOrNull)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == SUSPICIOUS (0.5..0.9) hoặc FAILED hoặc AI_OFF` → `Ngoài nhóm hoặc Owner nhóm`
28. `PostScanServiceImpl (post)` → `Post (entity)` — `enterGroupReviewQueue(scoreOrNull)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == SUSPICIOUS (0.5..0.9) hoặc FAILED hoặc AI_OFF` → `Thành viên khác Owner trong nhóm`
29. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(QUEUED_FOR_REVIEW)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == SUSPICIOUS (0.5..0.9) hoặc FAILED hoặc AI_OFF`
30. `PostScanServiceImpl (post)` → `Post (entity)` — `enterGroupReviewQueue(score)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == CLEAN (score < 0.5)` → `Thành viên khác Owner trong nhóm và preApprovalOn == true`
31. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(QUEUED_FOR_GROUP_REVIEW)`
32. `PostScanServiceImpl (post)` → `Post (entity)` — `publish(score, now) (đặt publishedAt lần đầu, needsEmbedding=true)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == CLEAN (score < 0.5)` → `Đủ điều kiện xuất bản (ngoài nhóm / Owner / nhóm không duyệt trước)`
33. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(PUBLISHED, firstPublish)`
34. `ContentWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_PUBLISHED) và notify MENTIONS (DEC-153)`
35. `ContentWorkflowServiceImpl` → `InteractionQueryService` — `followerIds(authorId)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)` → `band == CLEAN (score < 0.5)` → `Đủ điều kiện xuất bản (ngoài nhóm / Owner / nhóm không duyệt trước)` → `firstPublish && !post.isAnonymous`
36. `InteractionQueryService` → `ContentWorkflowServiceImpl` — `Set~Long~ followerIds`
37. `ContentWorkflowServiceImpl` → `NotificationService` — `notify FOLLOWED_USER_NEW_POST (lọc quyền xem Private)`
38. `PostScanServiceImpl (post)` → `Post (entity)` — `clearRescanRequest()` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh RESCAN (PUBLISHED có rescan_requested_at)`
39. `PostScanServiceImpl (post)` → `Post (entity)` — `markFlagged(score)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh RESCAN (PUBLISHED có rescan_requested_at)` → `score >= 0.5 (kể cả >= 0.9, BR-M03-26)`
40. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(FLAGGED, finding)`
41. `ContentWorkflowServiceImpl` → `AiFindingsService (administration)` — `apply(finding) (thêm mục AI vào ReportCase OPEN)`
42. `PostScanServiceImpl (post)` → `ContentWorkflowServiceImpl` — `ScanApplied(KEPT_PUBLISHED)` · Nhánh `Với từng ScanTask t trong lô` → `Khớp snapshot — Nhánh RESCAN (PUBLISHED có rescan_requested_at)` → `score < 0.5 hoặc FAILED hoặc AI_OFF`
43. `ContentWorkflowServiceImpl` → `PostScanJob (workflow, 5s)` — `ScanApplied` · Nhánh `Với từng ScanTask t trong lô`
   - Ngữ cảnh: `TransactionTemplate commit -> flush Post, ReportCase, Warning, Notification`
44. `PostScanJob (workflow, 5s)` → `ContentWorkflowServiceImpl` — `pushScanCompleted(applied)` · Nhánh `Với từng ScanTask t trong lô` → `applied != SKIPPED`
   - Ngữ cảnh: `Gọi SAU COMMIT — ngoài giao dịch DB`
45. `ContentWorkflowServiceImpl` → `SseService (common)` — `push(authorId, "post.scan-completed", {postId, publishState, modState, outcome})`
46. `ContentWorkflowServiceImpl` → `SseService (common)` — `push("notification.created" / "notification.unread-count" cho thông báo vừa lưu)`

<!-- sequence-steps:end -->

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
