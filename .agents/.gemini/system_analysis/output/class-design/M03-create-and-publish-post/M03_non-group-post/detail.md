<!-- [Vietnamese Doc] Chi tiết triển khai cho biến thể Tạo, gửi và sửa bài viết ngoài nhóm (M03_non-group-post). -->

# Tạo, lưu nháp, gửi đăng và sửa bài viết ngoài nhóm — Chi tiết triển khai

- **Biến thể đã chốt:** `M03_non-group-post` (bài viết ngoài nhóm, `group_id = null`, `is_anonymous = false`).
- **Tác nhân:** `ACT-002` (User có phiên), `ACT-003` (Mod/Admin là tác giả; chỉ `ADMIN` thực tế được miễn quét — `BR-M03-51`), hỗ trợ `ACT-006` (OpenAI Moderation & Topic Suggestion qua `ai`). `ACT-001` (Guest) bị từ chối ở mọi thao tác ghi (`FR-M03-07.06`).
- **Kích hoạt:** Tác giả bấm "Viết bài" (`/write`), mở lại nháp hoặc bấm "Sửa bài" (`/p/:id/edit`), chọn "Lưu nháp", "Gửi bài"/"Gửi lại", hoặc "Lưu thay đổi".
- **Tiền điều kiện:** Có phiên hợp lệ vượt qua `RequestGateFilter` (`AccountGate`: không bảo trì trừ ADMIN, `sid` còn hiệu lực, không `BANNED`, đã hoàn tất onboarding & chính sách hiện hành).
- **Kết quả nghiệp vụ:** Nháp được lưu ở `DRAFT/NORMAL/NONE`; bài gửi đi vào `PENDING_SCAN` rồi được `PostScanJob` chuyển sang `PUBLISHED` (`< 0.5`), hàng chờ Mod hệ thống `isInReviewQueue = true` (`[0.5, 0.9)` hoặc lỗi sau retry / AI tắt giữa chừng), hoặc `REJECTED` (`≥ 0.9` kèm nhóm vi phạm + cảnh cáo AI nếu áp dụng); bài của `ADMIN` hoặc khi AI tắt lúc gửi được `PUBLISHED` ngay; bài đã gửi khi sửa ghi `PostRevision` và đặt `rescan_requested_at` nếu `PUBLISHED` + khác Admin + AI bật.
- **Baseline:** `FR-M03` v1.10 (Đã chốt), `FR-M05` v1.7 (Đã chốt), `FR-M11` v1.3 (Đã chốt), `US-M03` v2.3 (Chờ duyệt), `SC-M03` v1.5 (Đang soạn), `ARCH-001` v0.5 (Chờ duyệt triển khai).
- **Liên kết:** [Chi tiết dùng chung](../M03_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

---

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1. Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh nghiệp vụ | Nguồn yêu cầu (FR/BR/SC) | Thao tác phân tích & giai đoạn dùng chung | Trạng thái chuyển đổi |
|---|---|---|---|
| Soạn, tải tệp tạm, cấu hình poll, gợi ý Topic AI, lưu nháp mới / sửa nháp | `FR-M03-01..03`, `FR-M05-01..03`, `SC-M03-001` (M1–M6, E1–E23) | `A01..A05` (Giai đoạn `S1`–`S3` tại `M03_common/detail.md`) | `(mới)` → `DRAFT / NORMAL / NONE` (`isInReviewQueue = false`) |
| Từ chối `isAnonymous = true` ngoài nhóm | `FR-M11-12.09`, `BR-M11-16` | `A04`, `A05` | Không ghi DB (`400 VALIDATION_FAILED`) |
| Gửi bài nháp hoặc gửi lại bài bị từ chối (User/Mod, AI bật) | `FR-M03-04.01/02/04`, `BR-M03-19/24`, `SC-M03-004` (M1–M4, E13, E26) | `A06` → `A07` (Giai đoạn `S4`) | `DRAFT`/`REJECTED` → `PENDING` (`isInReviewQueue = false`, trả `PENDING_SCAN`) → `PostScanJob` xử lý |
| Gửi bài khi `ADMIN` miễn quét hoặc AI tắt lúc gửi | `FR-M03-04.03/11`, `BR-M03-22/51`, `SC-M03-004` (E8–E10, E31) | `A06` | `DRAFT`/`REJECTED` → `PUBLISHED` ngay trong request (`publishedAt`, `needsEmbedding = true`, thông báo) |
| Chặn gửi bài do sai tác giả, sai trạng thái, `MEDIUM`/`HEAVY`, thiếu tiêu đề, thiếu nội dung & poll, thiếu/sai Topic, vượt độ dài | `FR-M03-04.06..10`, `FR-M05-01.03/09`, `SC-M03-004` (E1–E7) | `A06` | Không đổi trạng thái, không công bố (`400`/`403`/`409`) |
| Kết quả quét mới gửi: `< 0.5` Đăng; `[0.5, 0.9)` hoặc lỗi sau retry Chờ Mod; `≥ 0.9` AI tự từ chối + nhóm vi phạm + khiếu nại M09 | `FR-M03-05.01..04/12/13`, `BR-M03-20/21/46`, `SC-M03-004` (M3–M4, E11–E12, E14–E17, E27) | `A07` (Giai đoạn `S4`) → `A08` | `PENDING` → `PUBLISHED` / `PENDING (isInReviewQueue = true)` / `REJECTED (violationCategory, rejectedAt)` |
| Sửa bài đã gửi (`PUBLISHED` / `HIDDEN` / `REJECTED`), ghi `PostRevision`, đặt quét lại ngầm | `FR-M03-11.01..07`, `FR-M03-05.05..15`, `BR-M03-26/27/47/51`, `SC-M03-011` (M1–M6, E1–E21) | `A05` → `A07` (nếu `PUBLISHED` + khác Admin + AI bật) | Lưu `PostRevision`; giữ `PUBLISHED` + `rescan_requested_at = now` (hoặc `HIDDEN` + `is_edited_while_hidden = true`); quét lại `≥ 0.5` → `modState = FLAGGED` |

### 1.2. Biểu đồ lớp phía Client (tái sử dụng)

Dùng chung sơ đồ lớp phía Client chuẩn tại **[M03_common/detail.md §4](../M03_common/detail.md#4-biểu-đồ-lớp-phía-client-dùng-chung)** (với `groupId = null`, ẩn hoàn toàn khu vực banner nhóm và công tắc `isAnonymous`).

[![Biểu đồ lớp phía Client dùng chung](../M03_common/diagrams/client-classes.svg)](../M03_common/diagrams/client-classes.svg)

### 1.3. Biểu đồ lớp phía Server hợp nhất (biến thể ngoài nhóm)

Sơ đồ dưới đây hợp nhất toàn bộ controller, workflow, service, repository, entity và ranh giới tích hợp của biến thể **bài viết ngoài nhóm** (không import `group` — tuân thủ chặt phân tầng `ARCH-001 §5.2`).

```mermaid
classDiagram
    direction TB

    class RequestGateFilter {
        <<common.controller>>
        +doFilterInternal(req, res, chain)
    }

    class ApiExceptionHandler {
        <<common.controller RestControllerAdvice>>
        +handleBusiness(ex) ProblemDetail
        +handleMethodArgumentNotValid(ex) ProblemDetail
    }

    class PostController {
        <<post.controller /api/v1/posts>>
        +createDraft(user, req) PostDraftResponse
        +getPost(user, postId) PostDetailResponse
        +suggestTopics(user, postId, req) TopicSuggestionView
    }

    class AttachmentController {
        <<post.controller /api/v1/attachments>>
        +uploadTemp(user, file) UploadView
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

    class AttachmentServiceImpl {
        <<post.service.impl>>
        +uploadTemp(userId, file) UploadView
        +syncAttachments(postId, authorId, spec) List~PostAttachment~
    }

    class PollServiceImpl {
        <<post.service.impl>>
        +createFor(postId, pollDraft) Poll
        +syncDraftPoll(postId, pollDraft) Poll
    }

    class MentionServiceImpl {
        <<post.service.impl>>
        +sync(kind, contentId, actorId, contentJson) Set~Long~
    }

    class ClassificationServiceImpl {
        <<topic.service.impl>>
        +assignToPost(postId, topicIds, tagNames, submitting) List~String~
        +getClassification(postId) PostClassification
    }

    class TopicSuggestionServiceImpl {
        <<topic.service.impl>>
        +suggestForPost(postId, authorId, title, contentText) TopicSuggestionView
        +recordFeedback(postId, finalTopicIds, contentHash) void
    }

    class AiServiceImpl {
        <<ai.service.impl>>
        +scan(input, subject) ModerationResult
        +suggestTopics(title, content, catalog, subject) TopicSuggestionResult
        +isAvailable(feature) boolean
    }

    class SummaryServiceImpl {
        <<ai.service.impl>>
        +invalidate(postId) void
    }

    class UserQueryService {
        <<user.service.interfaces>>
        +getRestriction(userId) UserRestriction
        +findSummary(userId) Optional~UserSummary~
    }

    class FeatureSwitchService {
        <<common.service.interfaces>>
        +isAiOn(moduleSwitch) boolean
    }

    class SseService {
        <<common.service.interfaces>>
        +push(userId, event, data) void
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

    class PostRepository {
        <<post.repository JpaRepository>>
        +findById(id) Optional~Post~
        +save(post) Post
        +findPendingUnclaimedAndRescan(limit) List~Post~
    }

    class PostAttachmentUploadRepository {
        <<post.repository JpaRepository>>
        +findAllByIdInAndUploaderIdAndUsedAtIsNull(ids, uploaderId) List~PostAttachmentUpload~
        +save(upload) PostAttachmentUpload
    }

    class PostRevisionRepository {
        <<post.repository JpaRepository>>
        +save(rev) PostRevision
        +existsByPostId(postId) boolean
    }

    class Post {
        <<post.entity>>
        +id : Long
        +authorId : Long
        +groupId : Long
        +title : String
        +content : String
        +gradeLevel : GradeLevel
        +publishState : PublishState
        +modState : ModState
        +lockLevel : LockLevel
        +lockedBy : LockedBy
        +isInReviewQueue : boolean
        +isEditedWhileHidden : boolean
        +isAnonymous : boolean
        +scanScore : Double
        +violationCategory : ViolationCategory
        +rejectionReason : String
        +inactiveTagText : List~String~
        +rescanRequestedAt : Instant
        +publishedAt : Instant
        +rejectedAt : Instant
        +needsEmbedding : boolean
        +updatedAt : Instant
        +createDraft(...) Post
        +applyEdit(...) void
        +markPendingScan(now) void
        +publish(score, now) boolean
        +enterSystemReviewQueue(score) void
        +markAiRejected(score, cat, now) void
        +requestRescan(now) void
        +clearRescanRequest() void
        +markFlagged(score) void
    }

    class PostAttachmentUpload {
        <<post.entity delta v0.5>>
        +id : Long
        +uploaderId : Long
        +publicId : String
        +url : String
        +fileName : String
        +fileSize : int
        +kind : AttachmentKind
        +format : FileFormat
        +usedAt : Instant
    }

    class PostRevision {
        <<post.entity>>
        +id : Long
        +postId : Long
        +title : String
        +content : String
        +editedAt : Instant
    }

    RequestGateFilter ..> PostController
    RequestGateFilter ..> AttachmentController
    RequestGateFilter ..> ContentWorkflowController
    AttachmentController --> AttachmentServiceImpl
    PostController --> PostServiceImpl
    PostController --> PostQueryServiceImpl
    PostController --> TopicSuggestionServiceImpl
    ContentWorkflowController --> ContentWorkflowServiceImpl
    PostScanJob --> PostScanServiceImpl
    PostScanJob --> ContentWorkflowServiceImpl

    ContentWorkflowServiceImpl --> PostServiceImpl
    ContentWorkflowServiceImpl --> PostScanServiceImpl
    ContentWorkflowServiceImpl --> AiFindingsService
    ContentWorkflowServiceImpl --> InteractionQueryService
    ContentWorkflowServiceImpl --> NotificationService
    ContentWorkflowServiceImpl --> SseService

    PostServiceImpl --> PostRepository
    PostServiceImpl --> PostRevisionRepository
    PostServiceImpl --> AttachmentServiceImpl
    PostServiceImpl --> PollServiceImpl
    PostServiceImpl --> MentionServiceImpl
    PostServiceImpl --> ClassificationServiceImpl
    PostServiceImpl --> TopicSuggestionServiceImpl
    PostServiceImpl --> SummaryServiceImpl
    PostServiceImpl --> UserQueryService
    PostServiceImpl --> FeatureSwitchService

    PostScanServiceImpl --> PostRepository
    PostScanServiceImpl --> AiServiceImpl
    AttachmentServiceImpl --> PostAttachmentUploadRepository
    TopicSuggestionServiceImpl --> AiServiceImpl

    PostRepository ..> Post
    PostAttachmentUploadRepository ..> PostAttachmentUpload
    PostRevisionRepository ..> PostRevision
```

![Biểu đồ lớp phía Server hợp nhất cho biến thể Bài viết ngoài nhóm](diagrams/server-classes.svg)

### 1.4. Hợp đồng payload JSON và lỗi RFC 9457

**1. Tạo bài nháp ngoài nhóm — `POST /api/v1/posts` (`201 Created`):**

```json
// Request
{
  "groupId": null,
  "title": "Giải phương trình bậc hai",
  "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"x^2 + 2x + 1 = 0\"}]}]}",
  "gradeLevel": "GRADE_10",
  "topicIds": [1],
  "tags": ["daiso", "onthi"],
  "attachments": { "keep": [], "add": [901] },
  "poll": {
    "options": ["Phương pháp thế", "Phân tích nhân tử", "Dùng công thức"],
    "allowMultiple": true,
    "showResultBeforeVote": false,
    "expiresAt": "2026-11-09T03:00:00Z"
  },
  "isAnonymous": false
}

// Response 201 Created
{
  "id": 301,
  "groupId": null,
  "publishState": "DRAFT",
  "modState": "NORMAL",
  "lockLevel": "NONE",
  "inactiveTagText": ["#onthi"],
  "attachments": [
    { "id": 51, "kind": "IMAGE", "fileFormat": "PNG", "fileSize": 839680, "fileName": "hinh.png", "fileUrl": "https://res.cloudinary.com/..." }
  ],
  "createdAt": "2026-11-08T03:00:00Z",
  "updatedAt": "2026-11-08T03:00:00Z"
}
```

**2. Gửi bài viết — `POST /api/v1/posts/301/submit` (`200 OK`):**

```json
// Nhánh User/Mod khi AI bật (trả ngay PENDING_SCAN — PostScanJob xử lý sau)
{
  "postId": 301,
  "publishState": "PENDING",
  "outcome": "PENDING_SCAN",
  "publishedAt": null
}

// Nhánh Admin miễn quét (BR-M03-51) hoặc AI tắt lúc gửi (BR-M03-22)
{
  "postId": 301,
  "publishState": "PUBLISHED",
  "outcome": "PUBLISHED",
  "publishedAt": "2026-11-08T03:01:00Z"
}
```

**3. Lỗi RFC 9457 (`application/problem+json`):**

```json
// 403 POSTING_RESTRICTED (MEDIUM/HEAVY tạo nháp mới hoặc gửi bài — FR-M03-01.10, FR-M03-04.10)
{
  "type": "about:blank",
  "title": "Tài khoản đang bị hạn chế đăng bài",
  "status": 403,
  "detail": "Tài khoản ở mức cảnh cáo MEDIUM không thể tạo nháp mới hoặc gửi bài.",
  "instance": "/api/v1/posts/301/submit",
  "code": "POSTING_RESTRICTED"
}

// 400 VALIDATION_FAILED (vượt 150 ký tự và thiếu Topic khi gửi — SC-M03-004 E6/E7)
{
  "type": "about:blank",
  "title": "Dữ liệu gửi lên không hợp lệ",
  "status": 400,
  "detail": "Dữ liệu gửi lên không hợp lệ",
  "instance": "/api/v1/posts/301/submit",
  "code": "VALIDATION_FAILED",
  "errors": [
    { "field": "title", "message": "Tiêu đề tối đa 150 ký tự" },
    { "field": "topicIds", "message": "Cần chọn từ 1 đến 3 Chủ đề hợp lệ" }
  ]
}

// 409 POST_NOT_EDITABLE (sửa bài đang PENDING, DELETED hoặc Bị Mod ẩn — FR-M03-11.07)
{
  "type": "about:blank",
  "title": "Không thể sửa bài viết ở trạng thái hiện tại",
  "status": 409,
  "detail": "Bài viết đang chờ duyệt không thể chỉnh sửa.",
  "instance": "/api/v1/posts/301",
  "code": "POST_NOT_EDITABLE"
}
```

---

## 2. Thực thi theo thứ tự lời gọi

Bảng dưới đây ghi chi tiết các bước thực thi cho 3 chặng trọng yếu của biến thể ngoài nhóm: **(A)** Gửi bài (`POST /posts/{id}/submit`), **(B)** Sửa bài đã đăng (`PUT /posts/{id}`), và **(C)** Ca lỗi ngay sau thao tác ghi để chứng minh ranh giới rollback và trạng thái UI. Các giai đoạn dùng chung `S1` (tải tệp tạm), `S2` (gợi ý Topic), `S3` (tạo nháp) và `S4` (`PostScanJob` 5 giây) tham chiếu [M03_common/detail.md §2](../M03_common/detail.md#2-các-giai-đoạn-và-hợp-đồng-dùng-chung).

| Thứ tự và chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| **A1** · `PostEditorPage` (FE) | `handleSubmitOrResubmit()`: kiểm tra cục bộ `title.trim()`, `wordCount <= 6000`, `(plainText \|\| hasPoll)`, `selectedTopicIds.length ∈ [1..3]`, `uploadingCount === 0`. | Đặt `isSubmitting = true` (vào trạng thái `SCR-M03-01` `pending`, khóa nút "Gửi bài" & "Lưu nháp"). Nếu `postId == null` gọi `POST /posts`; nếu `isDirty == true` gọi `PUT /posts/{postId}` trước rồi gọi `postApi.submitPost(postId)`. | Nếu lỗi cục bộ: hiện `InlineAlert` + `fieldErrors`, không gọi HTTP, giữ nguyên nội dung. |
| **A2** · `RequestGateFilter` (BE) | Xác thực JWT → `AccountGate.check(userId, sid, "/api/v1/posts/301/submit")`. | Kiểm bảo trì (trừ ADMIN), `sid` còn hiệu lực, nạp vai trò DB hiện hành vào `SecurityContext`, kiểm không `BANNED` / onboarding / policy. | Vi phạm → trả sớm `401` / `403` / `503` (RFC 9457), chưa vào controller. |
| **A3** · `ContentWorkflowController` | `submitPost(CurrentUser.require(), postId=301)` → `ContentWorkflowServiceImpl.submitPost(currentUser, 301)` *(không `@Transactional` trên method ngoài cùng để tách bước đẩy SSE sau commit)*. | — | — |
| **A4** · `ContentWorkflowServiceImpl` | Mở giao dịch bằng `transactionTemplate.execute(...)` → gọi `PostServiceImpl.submit(currentUser, 301)`. | Đọc `PostRepository.findById(301)` (JPA trả entity `Post` ở trạng thái *managed*, hydration ngầm bởi Hibernate). | Không tồn tại → `404 NOT_FOUND`. |
| **A5** · `PostServiceImpl` | Kiểm quyền & điều kiện gửi: `post.authorId == user.id` (`403 FORBIDDEN`); `UserQueryService.getRestriction(user.id).canCreatePost()` (`403 POSTING_RESTRICTED`); `post.publishState ∈ {DRAFT, REJECTED}` (`409 CONFLICT`); `post.groupId == null` & `!post.isAnonymous`; có `title` (≤ 150), có `plainText` (≤ 6.000 từ) hoặc `PollRepository.existsByPostId(301)`; kiểm 1–3 `PostTopic` đều trỏ `Topic` chưa `deletedAt`. | Gọi `TopicSuggestionService.recordFeedback(301, activeTopicIds, sha256(title + "\n" + plainText))` (chỉ ghi `TopicSuggestionFeedback` + `ChosenTopic` khi khớp `content_hash` của gợi ý `VALID` gần nhất). | Thiếu tiêu đề / thiếu nội dung & poll / thiếu hoặc Topic bị xóa → ném `BusinessException(VALIDATION_FAILED)` → rollback TX, không tạo feedback. |
| **A6** · `PostServiceImpl` & `Post` | Kiểm `bypassScan = currentUser.isAdmin() \|\| !featureSwitchService.isAiOn(AI_MODERATION)`. | **Nhánh 1 (`!bypassScan`):** gọi `post.markPendingScan(now)` → gán `publishState = PENDING`, `isInReviewQueue = false`, `isAwaitingGroupReview = false`, `rejectionReason = null`, `violationCategory = null`, `updatedAt = now`. **Nhánh 2 (`bypassScan`):** gọi `post.publish(null, now)` → gán `publishState = PUBLISHED`, đặt `publishedAt = now` (nếu đang null), `needsEmbedding = true`, `isInReviewQueue = false`, `updatedAt = now`. | Trả `SubmitOutcome(postId, publishState, outcome = PENDING_SCAN \| PUBLISHED, publishedAt, firstPublish, mentionedUserIds)`. |
| **A7** · `ContentWorkflowServiceImpl` | Chỉ khi `outcome == PUBLISHED`: trong **cùng giao dịch** `TransactionTemplate`, gọi `NotificationService.notify(authorId, POST_PUBLISHED, refs)`, gửi `MENTION` cho `mentionedUserIds`, và nếu `firstPublish`: gọi `InteractionQueryService.followerIds(authorId)` → `NotificationService.notify(fid, FOLLOWED_USER_NEW_POST, refs)`. | Kết thúc `transactionTemplate.execute`: Hibernate dirty-checking tự động `UPDATE posts` (không cần gọi `save` lặp lại cho entity managed) + flush `TopicSuggestionFeedback`, `Notification` và **commit**. | Nếu bất kỳ thao tác ghi nào lỗi → rollback toàn bộ giao dịch (bài giữ nguyên `DRAFT`/`REJECTED`). |
| **A8** · `ContentWorkflowServiceImpl` & FE | **Sau commit:** nếu `outcome == PUBLISHED` đẩy SSE thông báo cho người nhận. Trả `200 OK SubmitPostResponse`. FE (`PostEditorPage`) nhận `200`, đặt `isDirty = false`, gọi `navigate('/p/301')`. | Nếu `PENDING_SCAN`: `PostDetailPage` hiện `SCR-M03-02` `scanning` ("Đang kiểm duyệt") và lắng nghe `useSseEvent('post.scan-completed')`; khi `PostScanJob` hoàn tất và đẩy SSE sau commit, FE gọi `invalidateQueries(['post', 301])` để nạp trạng thái cuối (`PUBLISHED` / `PENDING` hàng Mod / `REJECTED` + nhóm vi phạm). | **Lưu ý mất kết nối sau commit:** nếu mạng đứt đúng lúc server đã commit `PENDING`/`PUBLISHED` nhưng client nhận `NETWORK_ERROR`, client không tự suy ra rollback mà báo lỗi mạng và giữ nút thử lại / cho phép mở lại bài để đồng bộ trạng thái thật từ DB. |
| **B1** · `ContentWorkflowController` → `ContentWorkflowServiceImpl` | Sửa bài đã đăng: `PUT /api/v1/posts/301` → `updatePost(currentUser, 301, draft)` (trong `TransactionTemplate`). | `PostServiceImpl.update`: kiểm `authorId == user.id`, `publishState ∈ {DRAFT, REJECTED, PUBLISHED, HIDDEN}` và `modState != HIDDEN` (`409 POST_NOT_EDITABLE`), từ chối trường `poll != null` khi `publishState != DRAFT`. | — |
| **B2** · `PostServiceImpl` & `Post` | Tạo `PostRevision.snapshotOf(post, now)` (lưu `title` & `content` **cũ**) → `PostRevisionRepository.save(rev)`. Gọi `post.applyEdit(title, content, gradeLevel, now)` (giữ nguyên `lockLevel`, `lockedBy`, `createdAt`). Gọi `AttachmentService.syncAttachments`, `ClassificationService.assignToPost(301, topicIds, tags, true)` (cập nhật `posts.inactive_tag_text`), `MentionService.sync` (trả `newlyMentionedIds`), `TopicSuggestionService.recordFeedback`. | Nếu nội dung chữ đổi: `post.setNeedsEmbedding(true)`, `SummaryService.invalidate(301)`. Nếu `publishState == PUBLISHED && !isAdmin && isAiOn(AI_MODERATION)`: gọi `post.requestRescan(now)` (`posts.rescan_requested_at = now`). Nếu `publishState == HIDDEN`: `post.markEditedWhileHidden()` (`is_edited_while_hidden = true`). | Trong cùng TX gửi `NotificationService.notify(MENTION)` cho `newlyMentionedIds` (nếu `PUBLISHED`); commit → flush `Post`, `PostRevision`, tệp, phân loại; đẩy SSE thông báo sau commit. Trả `200 OK PostDraftResponse`. FE chuyển `/p/301` hiển thị nội dung mới + nhãn `(đã chỉnh sửa)`. |
| **C1 (Ca lỗi ngay sau mutation)** · `PostServiceImpl` → `ClassificationServiceImpl` | **Tình huống (`SC-M03-011/E17` / `SC-M03-004/E6`):** Trong `PUT /posts/301` (sửa bài `PUBLISHED`), `PostRevisionRepository.save(rev)` đã ghi snapshot `V1` vào persistence context và `post.applyEdit(...)` đã thay đổi các trường trên entity `Post` managed; sau đó gọi `ClassificationService.assignToPost(301, [999], tags, submitting=true)` nhưng Topic `999` vừa bị Admin xóa (`deletedAt != null`). | `ClassificationServiceImpl` phát hiện Topic không tồn tại trong danh mục hoạt động → ném `BusinessException(VALIDATION_FAILED).with("errors", [{field:"topicIds", ...}])`. Ngoại lệ thoát ra khỏi `TransactionTemplate` (đánh dấu `rollbackOnly`), đi ra ngoài `ContentWorkflowController` và được `@RestControllerAdvice` (`ApiExceptionHandler`) chặn lại. | **DB:** rollback toàn bộ giao dịch — bản ghi `PostRevision` vừa tạo **không** được lưu, `posts.title/content/updated_at/rescan_requested_at` giữ nguyên giá trị trước đó. **HTTP:** `400 Bad Request` (`VALIDATION_FAILED`, `errors[].field = "topicIds"`). **UI:** `PostEditorPage` nhận `ApiError`, giữ nguyên toàn bộ tiêu đề/nội dung tác giả đang sửa (`FR-M03-01.17`), hiện lỗi màu đỏ ngay dưới ô Chủ đề (`TopicPicker`), cho phép chọn lại Topic hợp lệ rồi lưu lại. |

### Hợp đồng tác vụ bất đồng bộ (`PostScanJob`)

- **Thời điểm kích hoạt & dữ liệu đã commit trước dispatch:** `POST /posts/{id}/submit` commit `posts.publish_state = 'PENDING'`, `is_in_review_queue = false`, `is_awaiting_group_review = false` (hoặc `PUT /posts/{id}` commit `posts.rescan_requested_at = now`). Không sử dụng `@Async` hay `ApplicationEventPublisher` (`ARCH-001 §5.5`).
- **Handler & chu kỳ:** `vn.ishare.workflow.service.impl.PostScanJob.runOnce()` chạy theo `@Scheduled(fixedDelay = 5_000)` trên 1 instance.
- **Kiểm trạng thái lại, retry và idempotency:** gọi AI ngoài TX (5s timeout + 1 retry sau 2s); trong TX áp kết quả kiểm khớp `publish_state` và `updated_at` / `rescan_requested_at`. Nếu job chết giữa chừng trước commit, lượt sau nhặt lại và chạy lại an toàn; nếu bài đã bị xóa hoặc sửa tiếp trong lúc quét, kết quả cũ bị bỏ (`SKIPPED`). Chi tiết đầy đủ tại [M03_common/detail.md §2 (S4)](../M03_common/detail.md#giai-đoạn-s4--quét-ai-bất-đồng-bộ-postscanjob-5-giây-và-đẩy-sse-postscan-completed).

---

## 3. Sơ đồ tuần tự

### 3.1. Tuần tự phía Client (Gửi bài, sửa bài và nhận kết quả quét SSE)

*(Các thao tác chung: tải tệp tạm `POST /attachments`, gợi ý Chủ đề `POST /posts/{id}/topic-suggestions` và lưu nháp `POST /posts` được vẽ riêng tại [M03_common/detail.md §5.1](../M03_common/detail.md#51-tuần-tự-client-dùng-chung--tải-tệp-tạm-gợi-ý-chủ-đề-ai-và-lưu-nháp)).*

```mermaid
sequenceDiagram
    autonumber
    actor Author as Tác giả (User/Mod/Admin)
    participant Editor as PostEditorPage (SCR-M03-01)
    participant PostApi as post/api.ts
    participant Api as shared/api.ts
    participant Server as Server (/api/v1)
    participant Detail as PostDetailPage (SCR-M03-02)
    participant Sse as shared/sse.ts

    alt Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)
        Author->>Editor: bấm "Gửi bài" / "Gửi lại"
        Editor->>Editor: kiểm cục bộ tiêu đề, nội dung hoặc poll, 1-3 Topic, <=150 ký tự, <=6000 từ
        alt Thiếu trường bắt buộc hoặc vượt giới hạn
            Editor-->>Author: hiện InlineAlert + lỗi dưới từng ô (validation), giữ nguyên nội dung
        else Hợp lệ tại client
            Editor->>Editor: đặt isSubmitting=true (SCR-M03-01 pending, khóa nút)
            opt Chưa lưu nháp (postId == null) hoặc có thay đổi chưa lưu (isDirty == true)
                Editor->>PostApi: createDraft(payload) hoặc updatePost(postId, payload)
                PostApi->>Api: apiFetch('/posts' hoặc '/posts/{id}', POST/PUT)
                Api->>Server: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
                Server-->>Api: 201 / 200 PostDraftResponse {id, updatedAt}
                Api-->>Editor: lưu postId, đặt isDirty=false
            end
            Editor->>PostApi: submitPost(postId)
            PostApi->>Api: apiFetch('/posts/{id}/submit', {method: 'POST'})
            Api->>Server: POST /api/v1/posts/{id}/submit
            opt 401 TOKEN_EXPIRED
                Server-->>Api: 401 TOKEN_EXPIRED
                Api->>Server: POST /api/v1/auth/refresh (navigator.locks)
                Server-->>Api: 200 accessToken mới
                Api->>Server: POST /api/v1/posts/{id}/submit (gửi lại)
            end
            alt 200 OK {outcome: PENDING_SCAN}
                Server-->>Api: 200 SubmitPostResponse {publishState: PENDING, outcome: PENDING_SCAN}
                Api-->>Editor: điều hướng sang /p/{postId}
                Editor->>Detail: mount PostDetailPage
                Detail->>PostApi: getPost(postId)
                PostApi->>Api: apiFetch('/posts/{id}')
                Api->>Server: GET /api/v1/posts/{id}
                Server-->>Detail: 200 PostDetailResponse (PENDING, chưa vào hàng) -> hiện "Đang kiểm duyệt" (scanning)
                Server-->>Sse: SSE event "post.scan-completed" {postId, publishState, outcome}
                Sse-->>Detail: onScanCompletedSse -> invalidateQueries(['post', postId])
                Detail->>Server: GET /api/v1/posts/{id}
                Server-->>Detail: 200 PostDetailResponse -> cập nhật Đã đăng / Chờ duyệt Mod / Bị từ chối + nhóm vi phạm
            else 200 OK {outcome: PUBLISHED} (Admin miễn quét hoặc AI tắt)
                Server-->>Api: 200 SubmitPostResponse {publishState: PUBLISHED, publishedAt}
                Api-->>Editor: điều hướng sang /p/{postId}
                Editor->>Detail: tải và hiển thị bài Đã đăng ngay (default)
            else 400 VALIDATION_FAILED / 403 POSTING_RESTRICTED / 409 CONFLICT
                Server-->>Api: 4xx ProblemDetail {code, errors[]}
                Api-->>Editor: tắt isSubmitting, hiện lỗi tại chỗ hoặc InlineAlert, giữ nguyên bài soạn
            else 401 UNAUTHENTICATED (phiên bị thu hồi giữa chừng)
                Server-->>Api: 401 UNAUTHENTICATED
                Api-->>Editor: mở hộp đăng nhập (Q5), giữ nguyên bản nháp trên màn hình
            end
        end
    else Nhánh 2 — Sửa bài đã gửi (PUBLISHED / HIDDEN / REJECTED) (SC-M03-011)
        Author->>Editor: sửa tiêu đề/nội dung/Lớp/tệp/Topic/Tag và bấm "Lưu thay đổi"
        Editor->>PostApi: updatePost(postId, payload)
        PostApi->>Api: apiFetch('/posts/{id}', {method: 'PUT', body})
        Api->>Server: PUT /api/v1/posts/{id}
        alt 200 OK
            Server-->>Api: 200 PostDraftResponse {updatedAt, publishState}
            Api-->>Editor: điều hướng sang /p/{postId}
            Editor->>Detail: hiển thị nội dung mới + nhãn "(đã chỉnh sửa)" + nút "Xem lịch sử"
            opt Quét lại ngầm trả >=0.5
                Server-->>Sse: SSE event "post.scan-completed" {postId, modState: FLAGGED}
                Sse-->>Detail: invalidateQueries(['post', postId]) -> hiện trạng thái "Bị gắn cờ" (flagged)
            end
        else 400 VALIDATION_FAILED / 403 FORBIDDEN / 409 POST_NOT_EDITABLE
            Server-->>Api: 4xx ProblemDetail
            Api-->>Editor: hiện lỗi dưới trường vi phạm hoặc InlineAlert, giữ nguyên nội dung đang sửa
        end
    end
```

![Sơ đồ tuần tự Client cho biến thể Bài viết ngoài nhóm](diagrams/non-group-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt lệnh gửi bài hoặc gửi lại (Nhánh 1 — `SC-M03-004`):** Tác giả (User, Mod hoặc Admin) hoàn tất biên tập bài nháp hoặc sửa bài bị từ chối trên `PostEditorPage` (`SCR-M03-01`) và bấm nút **"Gửi bài"** hoặc **"Gửi lại"**.
2. **Kiểm tra điều kiện gửi bài cục bộ:** `PostEditorPage` kiểm tra ngay tại trình duyệt: có tiêu đề (≤ 150 ký tự), có nội dung chữ (≤ 6.000 từ) hoặc bình chọn, đã chọn 1–3 Chủ đề hợp lệ và không còn tệp nào đang tải dở.
3. **Thông báo lỗi cục bộ mà không gọi máy chủ (nhánh thiếu trường hoặc vượt ngưỡng):** Nếu vi phạm điều kiện, `PostEditorPage` hiển thị `InlineAlert` tổng hợp và lỗi màu đỏ dưới từng trường tương ứng (`validation`), đồng thời giữ nguyên toàn bộ nội dung tác giả đã soạn.
4. **Khóa thao tác trong lúc gửi (nhánh hợp lệ tại client):** `PostEditorPage` đặt `isSubmitting = true` (chuyển sang trạng thái `pending`) để khóa nút **"Gửi bài"** và **"Lưu nháp"**, ngăn gửi trùng lặp.
5. **Tự động lưu nháp hoặc đồng bộ chỉnh sửa trước khi gửi (nhánh tùy chọn `postId == null` hoặc `isDirty == true`):** Vì API gửi bài nhận `postId` đã lưu trên DB, nếu bài chưa từng lưu hoặc có thay đổi chưa lưu, `PostEditorPage` gọi `post/api.ts` (`createDraft` hoặc `updatePost`) trước.
6. **Chuẩn bị lệnh lưu bài qua lớp HTTP dùng chung:** `post/api.ts` gọi `shared/api.ts` (`apiFetch`) với phương thức `POST /posts` (nếu mới) hoặc `PUT /posts/{id}` (nếu đã có `postId`).
7. **Gửi dữ liệu bài viết mới nhất sang máy chủ:** `shared/api.ts` gửi request `POST /api/v1/posts` hoặc `PUT /api/v1/posts/{id}` lên `Server`.
8. **Nhận phản hồi lưu bài thành công:** `Server` lưu bản ghi và trả `201 Created` hoặc `200 OK` kèm `PostDraftResponse { id, updatedAt }` về `shared/api.ts`.
9. **Cập nhật `postId` và đánh dấu hết thay đổi chưa lưu:** `shared/api.ts` trả kết quả về `PostEditorPage` để ghi nhận `postId` (nếu mới) và đặt `isDirty = false` trước khi phát lệnh gửi bài chính thức.
10. **Gọi hàm nghiệp vụ gửi bài viết:** `PostEditorPage` gọi `post/api.ts` (`submitPost(postId)`) để kích hoạt chuyển trạng thái bài viết.
11. **Đóng gói lệnh `POST /posts/{id}/submit`:** `post/api.ts` ủy thác xuống `shared/api.ts` (`apiFetch('/posts/{id}/submit', { method: 'POST' })`).
12. **Gửi yêu cầu đăng bài tới máy chủ:** `shared/api.ts` gửi `POST /api/v1/posts/{id}/submit` kèm access token lên `Server`.
13. **Phát hiện access token hết hạn (nhánh tùy chọn `401 TOKEN_EXPIRED`):** Nếu JWT vừa hết hạn, `Server` trả `401 TOKEN_EXPIRED` về `shared/api.ts`.
14. **Làm mới phiên có khóa chống trùng tab:** `shared/api.ts` dùng `navigator.locks` gọi `POST /api/v1/auth/refresh` (kèm cookie `ISHARE_RT`) để xin token mới.
15. **Nhận `accessToken` mới:** `Server` trả `200 OK` kèm `accessToken` mới về `shared/api.ts`.
16. **Tự động phát lại lệnh gửi bài:** `shared/api.ts` gắn token mới và gửi lại `POST /api/v1/posts/{id}/submit` tới `Server`.
17. **Nhận kết quả chờ quét AI bất đồng bộ (nhánh `200 OK { outcome: PENDING_SCAN }`):** Với User hoặc Mod khi AI đang bật, `Server` commit `publishState = PENDING` và trả `200 SubmitPostResponse { publishState: PENDING, outcome: PENDING_SCAN }` về `shared/api.ts`.
18. **Điều hướng sang trang chi tiết bài viết:** `shared/api.ts` trả kết quả cho `PostEditorPage` để điều hướng người dùng sang `/p/{postId}`.
19. **Khởi tạo trang chi tiết bài viết:** `PostEditorPage` chuyển điều khiển sang `PostDetailPage` (`SCR-M03-02`) vừa mount.
20. **Yêu cầu tải chi tiết bài viết vừa gửi:** `PostDetailPage` gọi `post/api.ts` (`getPost(postId)`) để nạp dữ liệu hiển thị.
21. **Đóng gói request đọc bài viết:** `post/api.ts` gọi `shared/api.ts` (`apiFetch('/posts/{id}')`).
22. **Gửi yêu cầu đọc chi tiết bài tới máy chủ:** `shared/api.ts` gửi `GET /api/v1/posts/{id}` lên `Server`.
23. **Hiển thị trạng thái đang kiểm duyệt (`scanning`):** `Server` trả `200 PostDetailResponse` ở trạng thái `PENDING` (chưa vào hàng chờ); `PostDetailPage` hiển thị banner **"Đang kiểm duyệt"** và đăng ký nghe SSE.
24. **Nhận sự kiện hoàn tất quét qua SSE:** Khi `PostScanJob` quét xong và commit, `Server` đẩy sự kiện SSE `"post.scan-completed" { postId, publishState, outcome }` về kênh `shared/sse.ts`.
25. **Kích hoạt làm mới cache chi tiết bài viết:** `shared/sse.ts` gọi handler `onScanCompletedSse` của `PostDetailPage` để chạy `invalidateQueries(['post', postId])`.
26. **Tải lại trạng thái cuối của bài viết từ máy chủ:** `PostDetailPage` tự động gọi lại `GET /api/v1/posts/{id}` lên `Server`.
27. **Hiển thị kết quả sau quét AI:** `Server` trả `200 PostDetailResponse` mới nhất để `PostDetailPage` cập nhật ngay giao diện sang **Đã đăng** (`PUBLISHED`), **Chờ duyệt Mod** (`isInReviewQueue = true`), hoặc **Bị từ chối** kèm nhóm vi phạm và nút sửa/khiếu nại.
28. **Nhận kết quả xuất bản tức thì (nhánh `200 OK { outcome: PUBLISHED }`):** Khi tác giả là `ADMIN` (miễn quét, `BR-M03-51`) hoặc công tắc AI tắt lúc gửi (`BR-M03-22`), `Server` xuất bản ngay và trả `200 SubmitPostResponse { publishState: PUBLISHED, publishedAt }`.
29. **Điều hướng ngay sang trang chi tiết bài viết:** `shared/api.ts` chuyển kết quả về `PostEditorPage` để điều hướng tới `/p/{postId}`.
30. **Hiển thị bài đã đăng công khai:** `PostEditorPage` chuyển sang `PostDetailPage` để tải và hiển thị bài ở trạng thái `PUBLISHED` (`default`) ngay lập tức.
31. **Nhận lỗi nghiệp vụ khi gửi bài (nhánh `400`/`403`/`409`):** Nếu thiếu trường, Topic bị xóa, tài khoản bị cảnh cáo `MEDIUM`/`HEAVY` hoặc bài không còn ở trạng thái gửi được, `Server` trả `4xx ProblemDetail { code, errors[] }` về `shared/api.ts`.
32. **Mở khóa nút và hiển thị lỗi tại trình soạn:** `shared/api.ts` trả lỗi về `PostEditorPage`; trang tắt `isSubmitting = false`, hiển thị lỗi tại chỗ hoặc `InlineAlert` và giữ nguyên toàn bộ nội dung đang soạn.
33. **Nhận lỗi mất phiên đăng nhập (nhánh `401 UNAUTHENTICATED`):** Nếu phiên bị thu hồi giữa chừng và không thể refresh, `Server` trả `401 UNAUTHENTICATED` về `shared/api.ts`.
34. **Mở hộp đăng nhập mà không mất bản nháp:** `shared/api.ts` thông báo về `PostEditorPage` để mở hộp đăng nhập ngay tại chỗ (quy ước Q5), giữ nguyên bài viết đang soạn trên màn hình.
35. **Kích hoạt lệnh lưu chỉnh sửa bài đã gửi (Nhánh 2 — `SC-M03-011`):** Tác giả chỉnh sửa tiêu đề, nội dung, Lớp/Khối, tệp đính kèm, Chủ đề hoặc Tag trên bài `PUBLISHED`/`HIDDEN`/`REJECTED` và bấm **"Lưu thay đổi"**.
36. **Gọi hàm cập nhật bài viết:** `PostEditorPage` gọi `post/api.ts` (`updatePost(postId, payload)`) mang dữ liệu bản sửa mới nhất.
37. **Đóng gói request `PUT /posts/{id}`:** `post/api.ts` chuyển lời gọi xuống `shared/api.ts` (`apiFetch('/posts/{id}', { method: 'PUT', body })`).
38. **Gửi bản sửa lên máy chủ:** `shared/api.ts` gửi `PUT /api/v1/posts/{id}` tới `Server`.
39. **Nhận kết quả lưu sửa thành công (nhánh `200 OK`):** `Server` lưu `PostRevision`, cập nhật bài và đặt `rescan_requested_at` (nếu cần), trả `200 PostDraftResponse { updatedAt, publishState }` về `shared/api.ts`.
40. **Điều hướng quay về trang chi tiết bài viết:** `shared/api.ts` trả kết quả về `PostEditorPage` để chuyển sang `/p/{postId}`.
41. **Hiển thị nội dung mới cùng dấu vết chỉnh sửa:** `PostDetailPage` tải và hiển thị nội dung vừa sửa kèm nhãn **"(đã chỉnh sửa)"** và nút **"Xem lịch sử"**.
42. **Nhận SSE gắn cờ khi quét lại phát hiện điểm nghi ngờ (nhánh tùy chọn quét lại `>= 0.5`):** Nếu `PostScanJob` quét lại bản sửa cho điểm `>= 0.5`, `Server` đẩy SSE `"post.scan-completed" { postId, modState: FLAGGED }` qua `shared/sse.ts`.
43. **Cập nhật trạng thái "Bị gắn cờ" trên giao diện:** `shared/sse.ts` kích hoạt `invalidateQueries(['post', postId])` trên `PostDetailPage` để nạp lại bài viết và hiển thị trạng thái `flagged` (bài vẫn giữ `PUBLISHED` chờ Mod xét).
44. **Nhận lỗi từ chối chỉnh sửa (nhánh `400`/`403`/`409`):** Nếu sai tác giả, bài đang `PENDING`/`DELETED`/`modState = HIDDEN`, cố thay đổi bình chọn hoặc Topic không hợp lệ, `Server` trả `4xx ProblemDetail` về `shared/api.ts`.
45. **Hiển thị lỗi và giữ nguyên nội dung đang sửa:** `shared/api.ts` chuyển lỗi về `PostEditorPage` để hiển thị lỗi dưới trường vi phạm hoặc `InlineAlert` mà không làm mất dữ liệu tác giả đã sửa.

<!-- sequence-steps:authored:end -->

### 3.2. Tuần tự phía Server (Gửi bài và Sửa bài đã gửi ngoài nhóm)

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant WfCtrl as ContentWorkflowController
    participant WfSvc as ContentWorkflowServiceImpl
    participant PostSvc as PostServiceImpl
    participant PostRepo as PostRepository
    participant PostEnt as Post (entity)
    participant UserQry as UserQueryService
    participant TopicSvc as Classification & TopicSuggestion
    participant RevRepo as PostRevisionRepository
    participant NotiSvc as NotificationService
    participant InterQry as InteractionQueryService
    participant Sse as SseService

    Note over Gate: Đã qua JWT + AccountGate (kiểm sid, vai trò DB hiện hành, bảo trì, BANNED)

    alt POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)
        Gate->>WfCtrl: submitPost(currentUser, postId)
        WfCtrl->>WfSvc: submitPost(currentUser, postId) (ngoài @Transactional)
        Note over WfSvc,NotiSvc: Bắt đầu giao dịch TransactionTemplate.execute
        WfSvc->>PostSvc: submit(currentUser, postId)
        PostSvc->>PostRepo: findById(postId)
        PostRepo-->>PostSvc: Optional~Post~ (managed, hydration ngầm)
        PostSvc->>UserQry: getRestriction(currentUser.id)
        UserQry-->>PostSvc: UserRestriction
        alt Sai tác giả / MEDIUM-HEAVY / sai trạng thái / thiếu tiêu đề, nội dung+poll hoặc Topic
            PostSvc-->>WfSvc: ném BusinessException (403/409/400) -> rollback TX, ApiExceptionHandler trả ProblemDetail
        else Hợp lệ gửi bài
            PostSvc->>TopicSvc: kiểm 1-3 Topic hoạt động & recordFeedback(postId, topicIds, contentHash)
            alt currentUser.isAdmin() || !FeatureSwitchService.isAiOn(AI_MODERATION)
                PostSvc->>PostEnt: publish(scanScore=null, now) (PUBLISHED, publishedAt, needsEmbedding=true)
                PostSvc-->>WfSvc: SubmitOutcome(PUBLISHED, firstPublish, mentionedIds)
                WfSvc->>NotiSvc: notify(authorId, POST_PUBLISHED) & notify MENTIONS
                opt firstPublish == true
                    WfSvc->>InterQry: followerIds(authorId)
                    InterQry-->>WfSvc: Set~Long~ followerIds
                    WfSvc->>NotiSvc: notify(followerIds, FOLLOWED_USER_NEW_POST)
                end
            else User/Mod và AI_MODERATION đang bật
                PostSvc->>PostEnt: markPendingScan(now) (PENDING, isInReviewQueue=false)
                PostSvc-->>WfSvc: SubmitOutcome(PENDING_SCAN)
            end
            Note over WfSvc: Commit TransactionTemplate -> Hibernate dirty-checking flush Post & Notification
            opt outcome == PUBLISHED
                Note over WfSvc,Sse: Gọi SAU COMMIT
                WfSvc->>Sse: push thông báo cho người nhận
            end
            WfSvc-->>WfCtrl: SubmitPostResponse
            WfCtrl-->>Gate: 200 OK SubmitPostResponse
        end
    else PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)
        Gate->>WfCtrl: updatePost(currentUser, postId, request)
        WfCtrl->>WfSvc: updatePost(currentUser, postId, draft) (ngoài @Transactional)
        Note over WfSvc,NotiSvc: Bắt đầu giao dịch TransactionTemplate.execute
        WfSvc->>PostSvc: update(currentUser, postId, draft)
        PostSvc->>PostRepo: findById(postId)
        PostRepo-->>PostSvc: Optional~Post~ (managed)
        alt Sai tác giả (403) / PENDING, DELETED, modState=HIDDEN (409) / cố đổi poll (400)
            PostSvc-->>WfSvc: ném BusinessException -> rollback TX, ApiExceptionHandler trả ProblemDetail
        else Được phép sửa
            opt post.publishState != DRAFT
                PostSvc->>RevRepo: save(PostRevision.snapshotOf(post, now))
            end
            PostSvc->>PostEnt: applyEdit(title, content, gradeLevel, now) (giữ lockLevel/lockedBy)
            PostSvc->>TopicSvc: assignToPost(postId, topicIds, tags, submitting) & recordFeedback(...)
            alt Topic bị xóa hoặc rỗng/quá 3 (Ca lỗi sau mutation)
                TopicSvc-->>PostSvc: ném BusinessException(VALIDATION_FAILED) -> rollback toàn bộ (không lưu PostRevision)
            else Phân loại hợp lệ
                TopicSvc-->>PostSvc: inactiveTagTexts
                PostSvc->>PostEnt: setInactiveTagText(inactiveTagTexts)
                alt post.publishState == PUBLISHED && !isAdmin && isAiOn(AI_MODERATION)
                    PostSvc->>PostEnt: requestRescan(now) (đặt rescan_requested_at, giữ PUBLISHED)
                else post.publishState == HIDDEN
                    PostSvc->>PostEnt: markEditedWhileHidden() (không quét lúc lưu)
                end
                PostSvc-->>WfSvc: UpdateOutcome(postView, newlyMentionedIds)
                opt publishState == PUBLISHED && !newlyMentionedIds.isEmpty()
                    WfSvc->>NotiSvc: notify(newlyMentionedIds, MENTION)
                end
                Note over WfSvc: Commit TransactionTemplate -> flush Post, PostRevision, PostAttachment, PostTopic, PostTag
                opt Có thông báo MENTION mới
                    WfSvc->>Sse: push thông báo sau commit
                end
                WfSvc-->>WfCtrl: PostDraftResponse
                WfCtrl-->>Gate: 200 OK PostDraftResponse
            end
        end
    end
```

![Sơ đồ tuần tự Server cho biến thể Bài viết ngoài nhóm](diagrams/non-group-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh gửi bài ngoài nhóm (`POST /api/v1/posts/{id}/submit` — `SC-M03-004`):** Sau khi `RequestGateFilter` hoàn tất kiểm tra JWT và `AccountGate` (`sid`, vai trò DB hiện hành, bảo trì, không bị `BANNED`), request được chuyển tới `ContentWorkflowController.submitPost(currentUser, postId)`.
2. **Gọi lớp điều phối workflow ngoài `@Transactional`:** `ContentWorkflowController` gọi `ContentWorkflowServiceImpl.submitPost(currentUser, postId)` (cố ý không đặt `@Transactional` ở method ngoài cùng để tách bước đẩy SSE ra sau khi DB commit).
3. **Mở giao dịch `TransactionTemplate` và gọi `PostServiceImpl.submit`:** `ContentWorkflowServiceImpl` mở một giao dịch PostgreSQL qua `TransactionTemplate.execute(...)` và ủy thác xử lý nghiệp vụ cốt lõi cho `PostServiceImpl.submit(currentUser, postId)`.
4. **Truy vấn thực thể bài viết:** `PostServiceImpl` gọi `PostRepository.findById(postId)` để nạp bản ghi `Post`.
5. **Nhận entity `Post` được Hibernate quản lý:** `PostRepository` trả về `Optional<Post>` đã được ORM hydrate ngầm các thuộc tính và gắn vào persistence context.
6. **Kiểm tra mức hạn chế cảnh cáo của tác giả:** `PostServiceImpl` gọi `UserQueryService.getRestriction(currentUser.id)` để xác minh tác giả không bị hạn chế quyền đăng bài.
7. **Nhận kết quả hạn chế người dùng:** `UserQueryService` trả về `UserRestriction` cho `PostServiceImpl`.
8. **Từ chối và rollback giao dịch khi vi phạm điều kiện gửi (nhánh lỗi 400/403/409):** Nếu sai tác giả (`403`), tài khoản bị cảnh cáo `MEDIUM`/`HEAVY` (`403 POSTING_RESTRICTED`), bài không ở `DRAFT`/`REJECTED` (`409`), hoặc thiếu tiêu đề/nội dung+poll/1–3 Topic hợp lệ (`400`), `PostServiceImpl` ném `BusinessException` làm rollback giao dịch và để `ApiExceptionHandler` ánh xạ sang `ProblemDetail`.
9. **Xác nhận 1–3 Chủ đề hoạt động và ghi nhận phản hồi gợi ý AI (nhánh hợp lệ gửi bài):** `PostServiceImpl` gọi `Classification & TopicSuggestion` để xác minh tất cả `PostTopic` đều trỏ vào Topic chưa bị xóa và chạy `recordFeedback(postId, topicIds, contentHash)` (chỉ ghi `TopicSuggestionFeedback` khi `contentHash` khớp gợi ý `VALID` gần nhất).
10. **Xuất bản ngay không qua AI (nhánh `ADMIN` miễn quét hoặc `AI_MODERATION` tắt):** `PostServiceImpl` gọi hàm miền `post.publish(scanScore=null, now)` đặt `publishState = PUBLISHED`, ghi `publishedAt` lần đầu và bật `needsEmbedding = true`.
11. **Trả `SubmitOutcome(PUBLISHED)` về workflow:** `PostServiceImpl` trả gói dữ liệu `SubmitOutcome(PUBLISHED, firstPublish, mentionedIds)` về cho `ContentWorkflowServiceImpl`.
12. **Lưu thông báo đăng bài và nhắc tên `@mention` trong cùng giao dịch:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` tạo `POST_PUBLISHED` cho tác giả và `MENTION` cho những người được nhắc trong nội dung.
13. **Đọc danh sách follower (nhánh tùy chọn `firstPublish == true`):** Chỉ ở lần công khai đầu tiên, `ContentWorkflowServiceImpl` gọi `InteractionQueryService.followerIds(authorId)` để tìm những người đang theo dõi tác giả (`DEC-215`).
14. **Nhận tập mã follower:** `InteractionQueryService` trả `Set<Long> followerIds` về cho `ContentWorkflowServiceImpl`.
15. **Lưu thông báo bài viết mới cho follower:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(followerIds, FOLLOWED_USER_NEW_POST)` trong cùng giao dịch.
16. **Đánh dấu bài chờ quét AI bất đồng bộ (nhánh User/Mod khi `AI_MODERATION` bật):** `PostServiceImpl` gọi `post.markPendingScan(now)` chuyển `publishState = PENDING`, đặt `isInReviewQueue = false`, xóa các trường từ chối cũ (nếu là bài gửi lại) để `PostScanJob` nhặt ở chu kỳ 5 giây tiếp theo.
17. **Trả `SubmitOutcome(PENDING_SCAN)` về workflow:** `PostServiceImpl` trả `SubmitOutcome(PENDING_SCAN)` về cho `ContentWorkflowServiceImpl`.
18. **Commit giao dịch và đẩy SSE thông báo sau commit (nhánh `outcome == PUBLISHED`):** `TransactionTemplate` kết thúc — Hibernate dirty-checking flush đồng thời `Post` và các bản ghi `Notification` vào DB rồi commit; sau đó `ContentWorkflowServiceImpl` gọi `SseService.push` đẩy thông báo thời gian thực cho các người nhận.
19. **Đóng gói DTO `SubmitPostResponse`:** `ContentWorkflowServiceImpl` trả `SubmitPostResponse` (`postId`, `publishState`, `outcome`, `publishedAt`) về cho `ContentWorkflowController`.
20. **Phản hồi HTTP thành công cho lệnh gửi bài:** `ContentWorkflowController` trả `200 OK SubmitPostResponse` về cho client.
21. **Tiếp nhận lệnh sửa bài đã gửi ngoài nhóm (`PUT /api/v1/posts/{id}` — `SC-M03-011`):** `RequestGateFilter` chuyển request `PUT` đã qua cổng bảo mật tới `ContentWorkflowController.updatePost(currentUser, postId, request)`.
22. **Gọi dịch vụ workflow cập nhật bài viết ngoài `@Transactional`:** `ContentWorkflowController` chuyển `draft` sang `ContentWorkflowServiceImpl.updatePost(currentUser, postId, draft)` nhằm giữ bước đẩy SSE sau commit.
23. **Mở giao dịch `TransactionTemplate` và gọi `PostServiceImpl.update`:** `ContentWorkflowServiceImpl` mở giao dịch DB và ủy thác xử lý chỉnh sửa cho `PostServiceImpl.update(currentUser, postId, draft)`.
24. **Tải thực thể `Post` cần chỉnh sửa:** `PostServiceImpl` gọi `PostRepository.findById(postId)`.
25. **Nhận entity `Post` managed:** `PostRepository` trả về `Optional<Post>` mang trạng thái hiện hành của bài viết.
26. **Từ chối khi không có quyền hoặc không đúng trạng thái sửa (nhánh lỗi 400/403/409):** Nếu sai tác giả (`403`), bài đang `PENDING`/`DELETED` hoặc bị Mod ẩn `modState = HIDDEN` (`409 POST_NOT_EDITABLE`), hay payload cố thay đổi bình chọn khi bài không còn là `DRAFT` (`400`), `PostServiceImpl` ném `BusinessException` rollback giao dịch để `ApiExceptionHandler` trả `ProblemDetail`.
27. **Chụp lịch sử phiên bản trước khi ghi đè (nhánh `post.publishState != DRAFT`):** Với bài đã từng gửi (`PUBLISHED`, `HIDDEN`, `REJECTED`), `PostServiceImpl` tạo bản ghi `PostRevision.snapshotOf(post, now)` lưu `title` và `content` cũ rồi gọi `PostRevisionRepository.save(...)` (`BR-M03-27`).
28. **Áp dụng chỉnh sửa lên thực thể `Post`:** `PostServiceImpl` gọi `post.applyEdit(title, content, gradeLevel, now)` cập nhật nội dung mới, cập nhật `updatedAt = now` và bảo toàn `createdAt`, `lockLevel`, `lockedBy` (đồng thời đồng bộ tệp đính kèm, `@mention` và vô hiệu hóa tóm tắt AI nếu nội dung đổi).
29. **Đồng bộ phân loại Chủ đề/Tag và ghi nhận phản hồi gợi ý:** `PostServiceImpl` gọi `Classification & TopicSuggestion` (`assignToPost` với `submitting = true` khi khác nháp và `recordFeedback`).
30. **Rollback toàn bộ khi phát hiện Topic không hợp lệ sau mutation (nhánh ca lỗi `C1` — `SC-M03-011/E17`):** Nếu danh sách Topic rỗng, vượt quá 3 hoặc chứa Topic vừa bị xóa, `ClassificationService` ném `BusinessException(VALIDATION_FAILED)` khiến `TransactionTemplate` rollback hoàn toàn cả `PostRevision` lẫn thay đổi trên `Post` và trả `400 Bad Request`.
31. **Nhận danh sách chữ thường của Tag đang vô hiệu hóa (nhánh phân loại hợp lệ):** `ClassificationService` trả về `inactiveTagTexts` cho `PostServiceImpl`.
32. **Cập nhật cột `inactive_tag_text` trên bài viết:** `PostServiceImpl` gọi `post.setInactiveTagText(inactiveTagTexts)` lưu danh sách Tag đang `DISABLED` dưới dạng văn bản thường.
33. **Đặt cờ yêu cầu quét lại ngầm (nhánh `PUBLISHED && !isAdmin && AI_MODERATION` bật):** `PostServiceImpl` gọi `post.requestRescan(now)` đặt `rescan_requested_at = now` trong khi vẫn giữ nguyên `publishState = PUBLISHED` hiển thị với nội dung mới (`BR-M03-26`).
34. **Đánh dấu đã sửa trong khi tự ẩn (nhánh `post.publishState == HIDDEN`):** `PostServiceImpl` gọi `post.markEditedWhileHidden()` (`is_edited_while_hidden = true`) mà không đặt `rescan_requested_at` lúc lưu (`FR-M03-05.14`).
35. **Trả kết quả cập nhật kèm danh sách `@mention` mới:** `PostServiceImpl` trả `UpdateOutcome(postView, newlyMentionedIds)` về `ContentWorkflowServiceImpl`.
36. **Lưu thông báo cho các người mới được nhắc (nhánh `PUBLISHED` và `newlyMentionedIds` không rỗng):** Trong cùng giao dịch, `ContentWorkflowServiceImpl` gọi `NotificationService.notify(newlyMentionedIds, MENTION)` để chỉ báo cho người mới được gắn thẻ (`DEC-153`).
37. **Commit giao dịch và đẩy SSE thông báo mới (nhánh có thông báo `MENTION` mới):** `TransactionTemplate` commit toàn bộ thay đổi (`Post`, `PostRevision`, `PostAttachment`, `PostTopic`, `PostTag`, `Notification`), rồi `ContentWorkflowServiceImpl` gọi `SseService.push` đẩy thông báo sau commit.
38. **Trả `PostDraftResponse` về controller:** `ContentWorkflowServiceImpl` trả DTO `PostDraftResponse` đã hoàn tất về cho `ContentWorkflowController`.
39. **Phản hồi cập nhật bài viết thành công:** `ContentWorkflowController` trả `200 OK PostDraftResponse` về cho client.

<!-- sequence-steps:authored:end -->

### 3.3. Tuần tự Server dùng chung — `PostScanJob` quét AI bất đồng bộ

Cả bài mới gửi (`PENDING_SCAN`) lẫn bài đã đăng vừa sửa (`rescan_requested_at IS NOT NULL`) được xử lý bởi cùng sơ đồ `PostScanJob` tại **[M03_common/detail.md §5.3](../M03_common/detail.md#53-tuần-tự-server-dùng-chung--postscanjob-quét-ai-bất-đồng-bộ-5-giây-và-đẩy-sse-sau-commit)**.

[![Sơ đồ tuần tự Server dùng chung: PostScanJob quét AI bất đồng bộ](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)](../M03_common/diagrams/common-post-scan-job-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhặt lô tác vụ cần quét AI:** Theo chu kỳ 5 giây (`@Scheduled(fixedDelay = 5_000)`), `PostScanJob` gọi `PostScanServiceImpl.pickTasks(BATCH)` để lấy danh sách bài viết đang chờ quét và cần quét lại.
2. **Truy vấn các bài chờ quét và cần quét lại:** `PostScanServiceImpl` gọi `PostRepository.findPendingUnclaimedAndRescanRequested(BATCH)` đọc các bài `PENDING` chưa vào hàng chờ và các bài `PUBLISHED` có `rescan_requested_at IS NOT NULL`.
3. **Đóng gói snapshot dữ liệu quét:** `PostRepository` trả về dữ liệu để tạo `List<ScanTask>` gồm mốc `updatedAt`/`rescanRequestedAt`, tiêu đề, chữ thuần, nội dung poll và URL các ảnh đính kèm (bỏ qua tệp tài liệu theo `FR-M13-02.01`).
4. **Trả lô `ScanTask` về job:** `PostScanServiceImpl` trả danh sách `List<ScanTask>` cho `PostScanJob` duyệt lần lượt từng tác vụ `t`.
5. **Bắt đầu bước gọi AI ngoài giao dịch DB (vòng lặp từng `ScanTask t`):** `PostScanJob` gọi `PostScanServiceImpl.callAi(t)` ngoài `@Transactional` để không giữ connection DB trong suốt thời gian chờ mạng từ OpenAI.
6. **Gọi cổng kiểm duyệt AI:** `PostScanServiceImpl` gọi `AiServiceImpl.scan(scanInput, AiSubject.post(t.postId))`.
7. **Phản hồi khi công tắc AI đang tắt (nhánh `AI_ENABLED` hoặc `AI_MODERATION` tắt):** `AiServiceImpl` trả ngay `ModerationResult(AI_OFF)` mà không gọi OpenAI và không ghi `AiDecisionLog` (`FR-M13-08`).
8. **Gọi OpenAI Moderation lần 1 (nhánh AI đang bật):** `AiServiceImpl` gửi `POST /v1/moderations` tới `OpenAI Moderation API` với timeout 5 giây.
9. **Chờ 2 giây trước khi thử lại (nhánh lần 1 gặp lỗi mạng/timeout/5xx):** `AiServiceImpl` ngủ đúng 2 giây theo `FR-M13-01.05`.
10. **Thử lại gọi OpenAI đúng 1 lần:** `AiServiceImpl` phát lại `POST /v1/moderations` với timeout 5 giây.
11. **Nhận 4 điểm nhóm vi phạm hoặc lỗi từ OpenAI:** `OpenAI Moderation API` trả kết quả chấm điểm (hoặc báo lỗi nếu lần thử lại vẫn thất bại) về `AiServiceImpl`.
12. **Tính mức điểm và lưu đúng 1 `AiDecisionLog`:** `AiServiceImpl` tính `maxScore`, `ViolationCategory`, `ScoreBand` và lưu duy nhất 1 bản ghi `AiDecisionLog` cho cả chu kỳ gọi/retry (`BR-M13-21`).
13. **Trả `ModerationResult` về dịch vụ quét:** `AiServiceImpl` trả `ModerationResult(SCORED | FAILED, score, category, band)` cho `PostScanServiceImpl`.
14. **Trả gói `ScanCall` về job:** `PostScanServiceImpl` đóng gói `ScanCall` trả về cho `PostScanJob`.
15. **Mở giao dịch DB riêng để áp kết quả:** `PostScanJob` gọi `ContentWorkflowServiceImpl.applyScan(t, call)` bên trong `TransactionTemplate.execute(...)` để đảm bảo tính nguyên tử.
16. **Ủy thác áp kết quả lên thực thể `Post`:** `ContentWorkflowServiceImpl` gọi `PostScanServiceImpl.apply(t, call)`.
17. **Đọc lại bài viết hiện hành từ DB:** `PostScanServiceImpl` gọi `PostRepository.findById(t.postId)` để đối chiếu snapshot lạc quan.
18. **Nhận entity `Post` managed:** `PostRepository` trả về `Optional<Post>` đã được Hibernate hydrate.
19. **Bỏ qua kết quả lỗi thời (nhánh trạng thái/mốc đã đổi):** Nếu bài đã bị xóa mềm, đã sửa tiếp hoặc đã đổi trạng thái trong lúc quét, `PostScanServiceImpl` trả `ScanApplied.SKIPPED` không ghi đè dữ liệu mới.
20. **Gọi `GroupPostPolicy.evaluate` (nhánh `NEW_SUBMISSION` khi `post.groupId != null`):** Chỉ chạy với bài thuộc nhóm; với biến thể ngoài nhóm (`groupId == null`), nhánh tùy chọn này được bỏ qua.
21. **Nhận `GroupPostContext` (chỉ áp dụng cho bài nhóm):** `GroupPostPolicy` trả ngữ cảnh quyền nhóm về `PostScanServiceImpl`.
22. **Đánh dấu bài bị AI từ chối (nhánh `NEW_SUBMISSION`, `band == HIGH`, `score >= 0.9`):** `PostScanServiceImpl` gọi `post.markAiRejected(score, category, now)` đặt `publishState = REJECTED`, lưu `scanScore`, `violationCategory` và `rejectedAt`.
23. **Trả `ScanApplied(REJECTED_BY_AI, finding)` về workflow:** `PostScanServiceImpl` trả kết quả từ chối kèm đối tượng `finding` về `ContentWorkflowServiceImpl`.
24. **Áp dụng hậu quả kiểm duyệt AI:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để phát cảnh cáo AI (hoặc đánh dấu `BAN_REQUIRED` nếu đang `HEAVY`, hay mở mục AI cho Admin khi tác giả là Mod).
25. **Nhận kết quả áp dụng cảnh cáo:** `AiFindingsService` trả về `FindingApplied { aiWarningIssued, banRequested }`.
26. **Lưu thông báo từ chối cho tác giả:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu thông báo `POST_REJECTED` hoặc một thông báo gộp duy nhất (`DEC-198`) nếu kèm cảnh cáo AI.
27. **Đưa vào hàng chờ Mod hệ thống (nhánh `SUSPICIOUS` `[0.5, 0.9)` hoặc `FAILED`/`AI_OFF`, bài ngoài nhóm hoặc `OWNER` nhóm):** `PostScanServiceImpl` gọi `post.enterSystemReviewQueue(scoreOrNull)` giữ `publishState = PENDING` và bật `isInReviewQueue = true` (`BR-M03-21`).
28. **Đưa vào hàng chờ quản trị nhóm (nhánh `SUSPICIOUS`/`FAILED`/`AI_OFF`, thành viên khác `OWNER` trong nhóm):** Nhánh dành riêng cho bài nhóm (`isAwaitingGroupReview = true`).
29. **Trả trạng thái đã đưa vào hàng chờ về workflow:** `PostScanServiceImpl` trả `ScanApplied(QUEUED_FOR_REVIEW)` cho `ContentWorkflowServiceImpl`.
30. **Đưa vào hàng duyệt trước của nhóm (nhánh `CLEAN`, thành viên khác `OWNER` khi nhóm bật duyệt trước):** Nhánh dành riêng cho bài nhóm (`enterGroupReviewQueue`).
31. **Trả `ScanApplied(QUEUED_FOR_GROUP_REVIEW)` về workflow:** `PostScanServiceImpl` báo bài đã vào hàng chờ duyệt nhóm.
32. **Xuất bản bài viết (nhánh `CLEAN` `< 0.5`, đủ điều kiện đăng — luôn đúng với bài ngoài nhóm):** `PostScanServiceImpl` gọi `post.publish(score, now)` chuyển `publishState = PUBLISHED`, ghi `publishedAt` lần đầu và bật `needsEmbedding = true`.
33. **Trả `ScanApplied(PUBLISHED, firstPublish)` về workflow:** `PostScanServiceImpl` báo kết quả xuất bản về `ContentWorkflowServiceImpl`.
34. **Lưu thông báo xuất bản và `@mention`:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` tạo `POST_PUBLISHED` cho tác giả và `MENTION` cho các tài khoản được nhắc (`DEC-153`).
35. **Đọc danh sách follower của tác giả (nhánh `firstPublish && !post.isAnonymous`):** `ContentWorkflowServiceImpl` gọi `InteractionQueryService.followerIds(authorId)` để phát thông báo bài mới cho người theo dõi (`DEC-215`).
36. **Nhận tập `followerIds`:** `InteractionQueryService` trả `Set<Long> followerIds` về `ContentWorkflowServiceImpl`.
37. **Lưu thông báo `FOLLOWED_USER_NEW_POST`:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` tạo thông báo bài mới cho các follower (với bài ngoài nhóm, mọi follower hợp lệ đều nhận được).
38. **Xóa cờ yêu cầu quét lại (nhánh `RESCAN` trên bài `PUBLISHED` vừa sửa):** `PostScanServiceImpl` gọi `post.clearRescanRequest()` xóa `rescan_requested_at` để không quét lại ở chu kỳ sau.
39. **Gắn cờ bài viết khi quét lại có điểm `>= 0.5` (kể cả `>= 0.9`, `BR-M03-26`):** `PostScanServiceImpl` gọi `post.markFlagged(score)` đặt `modState = FLAGGED`, vẫn giữ `publishState = PUBLISHED`.
40. **Trả `ScanApplied(FLAGGED, finding)` về workflow:** `PostScanServiceImpl` trả kết quả gắn cờ kèm `finding` cho `ContentWorkflowServiceImpl`.
41. **Đưa mục AI vào vụ việc `ReportCase` mở:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` để thêm mục AI vào `ReportCase` `OPEN` cho Mod xử lý.
42. **Giữ nguyên trạng thái đang đăng (nhánh `RESCAN`, điểm `< 0.5` hoặc `FAILED`/`AI_OFF`):** `PostScanServiceImpl` trả `ScanApplied(KEPT_PUBLISHED)` mà không đổi trạng thái hiển thị.
43. **Commit giao dịch và trả `ScanApplied` về job:** `TransactionTemplate` commit đồng thời `Post`, `ReportCase`, `Warning` và `Notification` vào DB rồi trả `ScanApplied` cho `PostScanJob`.
44. **Gọi đẩy SSE sau commit (nhánh `applied != SKIPPED`):** Ngoài giao dịch DB, `PostScanJob` gọi `ContentWorkflowServiceImpl.pushScanCompleted(applied)`.
45. **Đẩy sự kiện `post.scan-completed` tới tác giả:** `ContentWorkflowServiceImpl` gọi `SseService.push(authorId, "post.scan-completed", { postId, publishState, modState, outcome })` để `PostDetailPage` tự động làm mới ngay.
46. **Đẩy sự kiện thông báo theo thời gian thực:** `ContentWorkflowServiceImpl` gọi `SseService.push(...)` gửi `notification.created` và `notification.unread-count` cho các người nhận có thông báo vừa commit.

<!-- sequence-steps:authored:end -->

---

## 4. Kiểm chứng và quyết định còn mở

### 4.1. Ma trận kiểm chứng kịch bản nghiệp vụ (SC-M03)

| Mã SC & sự kiện / ngoại lệ | Đầu vào tiêu biểu | HTTP status & `code` | Trạng thái lưu trữ, hiệu ứng và giao diện kỳ vọng |
|---|---|---|---|
| `SC-M03-001` M6 | Tiêu đề + nội dung LaTeX 7 từ + Lớp 10 + Topic Toán + Tag `#daiso` | `201 Created` | Tạo `Post(DRAFT/NORMAL/NONE)`, `createdAt = updatedAt`, không quét; FE giữ ở `SCR-M03-01`, hiện mốc lưu nháp. |
| `SC-M03-001` E1 | Tác giả `MEDIUM`/`HEAVY` tạo nháp mới | `403 POSTING_RESTRICTED` | Không tạo `Post`; FE hiện `InlineAlert` cảnh cáo + nút "Khiếu nại cảnh cáo này". |
| `SC-M03-001` E2 | `title=""`, `content=""`, `poll=null`, `attachments=[]`, `gradeLevel=GRADE_10` | `400 VALIDATION_FAILED` | Không tạo `Post`; FE hiện `SCR-M03-01` `validation-draft`. |
| `SC-M03-001` E3 | `gradeLevel = "GRADE_9"` | `400 VALIDATION_FAILED` | Không lưu `Post`; lỗi trường `gradeLevel`. |
| `SC-M03-001` E4 | Chỉ 1 trong 4 phần hợp lệ (chỉ tiêu đề / chỉ nội dung / chỉ poll / chỉ PDF), 0 Topic | `201 Created` | Lưu nháp hợp lệ `DRAFT/NORMAL/NONE`, 0 `PostTopic`. |
| `SC-M03-001` E5 | Mở lại nháp cũ và lưu cập nhật | `200 OK` | Giữ `createdAt`, cập nhật `updatedAt`, **không** tạo `PostRevision`. |
| `SC-M03-001` E6 | Tiêu đề 151 ký tự hoặc nội dung 6.001 từ → sửa về 150 / 6.000 | `400 VALIDATION_FAILED` → `201 Created` | Cảnh báo ngay `151/150` hoặc `6001/6000`, từ chối lưu nhưng giữ nguyên chữ; rút gọn rồi lưu thành công. |
| `SC-M03-001` E7–E13 | Thêm/bỏ ảnh ≤ 5 MB (≤ 10) & tài liệu ≤ 20 MB (≤ 3); thử GIF / 6 MB / ảnh 11 / ZIP / 21 MB / tài liệu 4 | `201` (hợp lệ), `400`/`413` (tệp lỗi) | Tệp lỗi bị từ chối riêng ở `POST /attachments` hoặc `syncAttachments`, không ngăn tiếp tục lưu nháp với phần chữ hợp lệ. |
| `SC-M03-001` E14 | Minh gửi `PUT /posts/301` sửa tệp bài của Lan | `403 FORBIDDEN` | Không đổi `PostAttachment`, kể cả khi Minh là Mod/Admin. |
| `SC-M03-001` E15–E22 | Tạo poll mặc định chọn nhiều + ẩn kết quả; lỗi 1/11 lựa chọn, poll thứ 2, thiếu hạn, hạn quá khứ, sai tác giả; sửa/bỏ poll khi còn nháp | `201`/`200` (hợp lệ), `400`/`403` (vi phạm) | Lưu `Poll` + `PollOption(2..10)` khi hợp lệ; sửa/bỏ thành công ở `DRAFT`; mọi ca lỗi không ghi poll sai. |
| `SC-M03-001` E23 / `SC-M03-004` E30 / `SC-M03-011` E20 | Guest gọi `POST /posts`, `POST /submit`, `PUT /posts/301` | `401 UNAUTHENTICATED` | Bị từ chối, không đổi dữ liệu; FE guard chuyển `/login?next=…`. |
| `SC-M03-004` M4 | User gửi nháp ngoài nhóm, AI bật, `maxScore = 0.20 < 0.5` | `200 PENDING_SCAN` → SSE `PUBLISHED` | Commit `PENDING` → `PostScanJob` chuyển `PUBLISHED`, đặt `publishedAt`, `needsEmbedding=true`, ghi `AiDecisionLog`, gửi `POST_PUBLISHED` + `FOLLOWED_USER_NEW_POST` + `MENTION`; FE từ `scanning` sang `default`. |
| `SC-M03-004` E1–E7 | Sai tác giả / sai trạng thái / `MEDIUM`-`HEAVY` / thiếu tiêu đề / thiếu nội dung & poll / thiếu hoặc Topic bị xóa / vượt độ dài | `403`/`409`/`400` | Rollback / không ghi thay đổi; giữ nguyên dữ liệu soạn khi vượt độ dài (`E7`). |
| `SC-M03-004` E8–E10 | AI tổng hoặc `AI_MODERATION` tắt lúc gửi (nháp / bị từ chối gửi lại / chỉ có tiêu đề + poll) | `200 PUBLISHED` | Đăng ngay trong request, không gọi AI, không ghi `AiDecisionLog`, đặt `publishedAt` & `needsEmbedding = true`. |
| `SC-M03-004` E11, E16 | AI trả `0.50` hoặc `0.89` (lần 1 hoặc lần retry thứ 2) | `200 PENDING_SCAN` → SSE `QUEUED` | Giữ `PENDING`, `isInReviewQueue = true` (hàng chờ Mod hệ thống); FE `SCR-M03-02` `pending`. |
| `SC-M03-004` E12, E17, E26, E27 | AI trả `>= 0.90` (nhóm `HARASSMENT`) → tác giả sửa gửi lại hoặc bấm Khiếu nại | `200 PENDING_SCAN` → SSE `REJECTED` | `publishState = REJECTED`, `violationCategory = HARASSMENT`, `rejectedAt = now`, `AiFindingsService.apply` (cảnh cáo AI / thông báo gộp `DEC-198`); FE `rejected-ai` có nút "Sửa bài" (không giới hạn số lần) và "Khiếu nại" (`/appeals/new`). |
| `SC-M03-004` E14–E15 | Lần quét đầu lỗi → chờ 2s retry 1 lần: lần 2 sạch (`E14`) hoặc lỗi tiếp (`E15`) | `200 PENDING_SCAN` → SSE `PUBLISHED` (`E14`) / `QUEUED` (`E15`) | Ghi **đúng 1** `AiDecisionLog`; `E15` vào hàng chờ Mod (`isInReviewQueue = true`), không tự đăng (`BR-M03-21`). |
| `SC-M03-004` E31 | `ADMIN` thực tế gửi/gửi lại bài ngoài nhóm khi 2 cờ AI vẫn bật | `200 PUBLISHED` | Đăng ngay không quét (`BR-M03-51`); không áp dụng cho `MODERATOR`. |
| `SC-M03-011` M6 | User sửa bài `PUBLISHED` (đang bị Mod khóa bình luận), AI bật, quét lại `0.20` | `200 OK` → `PostScanJob` giữ `PUBLISHED` | Ghi `PostRevision` (`V1`), giữ `lockLevel = COMMENT_LOCKED`, đặt `rescan_requested_at` rồi xóa sau quét sạch; FE hiện `(đã chỉnh sửa)` + nút "Xem lịch sử". |
| `SC-M03-011` E1–E4 | Sai tác giả (`E1`/`E3`) hoặc bài `PENDING`/`DELETED`/`modState=HIDDEN` (`E2`/`E4`) | `403 FORBIDDEN` / `409 POST_NOT_EDITABLE` | Không lưu `PostRevision`, không đổi `Post`. |
| `SC-M03-011` E5, E10–E17 | Sửa vượt độ dài (`E5`), thay tệp hợp lệ/lỗi (`E10`–`E16`), bộ Topic rỗng/quá 3 (`E17`) | `400`/`413` hoặc `200` sau khi sửa | Rollback toàn bộ nếu `E17`; giữ nguyên chữ trên FE. |
| `SC-M03-011` E6–E8, E21 | Sửa bài `HIDDEN` (`E6`), `REJECTED` chưa gửi lại (`E7`), `PUBLISHED` khi AI tắt (`E8`), `ADMIN` sửa bài `PUBLISHED` (`E21`) | `200 OK` | Đều ghi `PostRevision`; không đặt `rescan_requested_at`; riêng `E6` đặt `is_edited_while_hidden = true`. |
| `SC-M03-011` E9, E18, E19 | Quét lại bài đã sửa cho `0.50` hoặc `0.95` (`E9`), retry sạch (`E18`), lỗi cả 2 lần (`E19`) | `200 OK` → `PostScanJob` | `E9`: `modState = FLAGGED`, giữ `publishState = PUBLISHED` (không tự từ chối!), tạo mục AI vào `ReportCase` OPEN, đẩy SSE → FE hiện `flagged`. `E18`/`E19`: xóa `rescan_requested_at`, giữ nguyên `PUBLISHED/NORMAL`. |

### 4.2. Kiểm chứng mức triển khai (Implementation-only checks)

| Mã kiểm chứng | Nguồn thiết kế | Kịch bản kỹ thuật & kết quả kỳ vọng |
|---|---|---|
| `IMP-01` | `ARCH-001 §5.5`, `§8.2` | **Bài bị xóa mềm hoặc sửa tiếp trong lúc `PostScanJob` đang gọi OpenAI:** `apply` đối chiếu `publishState` và `updatedAt` / `rescanRequestedAt` → lệch snapshot nên trả `SKIPPED`, không ghi đè trạng thái mới, vẫn giữ `AiDecisionLog`. |
| `IMP-02` | `ARCH-001 §5.11`, `§8.2` | **Admin tắt `AI_MODERATION` trong khoảng 5 giây sau khi User đã `submit` (`PENDING`):** `PostScanJob` nhận `AI_OFF` và áp quy tắc fail-safe đưa bài vào hàng chờ Mod (`isInReviewQueue = true`), không tự đăng (`BR-M03-21`). |
| `IMP-03` | `ARCH-001 §6.8`, `downstream-changes.md §1.2` | **Tệp tạm không thuộc tác giả hoặc đã dùng:** `POST /posts` mang `uploadId` của người khác hoặc `used_at != null` → `AttachmentService.syncAttachments` ném `400 VALIDATION_FAILED`, rollback toàn bộ giao dịch. |
| `IMP-04` | `ARCH-001 §5.10`, `downstream-changes.md §1.1` | **Tag bị vô hiệu hóa (`#onthi`):** `ClassificationService.assignToPost` không tạo bản ghi `post_tags` mới mà trả danh sách `["#onthi"]` lưu vào `posts.inactive_tag_text`; khi Mod kích hoạt lại `#onthi`, bài cũ không tự biến chữ thường thành chip Tag (`FR-M05-10.03`). |
| `IMP-05` | `ARCH-001 §5.10`, `downstream-changes.md §1.1` | **Gợi ý Topic bị lỗi thời (`content_hash`):** tác giả gợi ý Topic → sửa 1 từ ở nội dung (hash đổi) → gửi bài → `TopicSuggestionService.recordFeedback` thấy hash không khớp nên **không** tạo `TopicSuggestionFeedback` (`FR-M05-02.13`). |
| `IMP-06` | `ARCH-001 §5.7.3`, `§6.6` | **Thu hồi phiên / hết hạn JWT khi đang soạn:** `401 TOKEN_EXPIRED` → `apiFetch` gọi `refreshOnce()` (bọc `navigator.locks`) rồi tự gửi lại `POST/PUT`; `401 UNAUTHENTICATED` ở mutation → mở hộp đăng nhập, **không** chuyển trang mất bản nháp (Q5). |
| `IMP-07` | `ARCH-001 §5.5`, `§6.9` | **Đứt kết nối SSE trong lúc `scanning`:** `SseProvider` tự nối lại theo backoff 1s→30s và gọi `onReconnect` làm mới `['post', postId]`, lấy kết quả thật từ DB. |
| `IMP-08` | `FR-M11-12.09` | **Cố gửi `isAnonymous = true` cho bài ngoài nhóm (`groupId = null`):** `PostService` ném `400 VALIDATION_FAILED`, không lưu DB. |

### 4.3. Xung đột SC–ARCH, sai lệch UI và phụ thuộc chờ chốt

| Hạng mục | Mô tả chính xác | Hướng xử lý & đề xuất chỉnh sửa |
|---|---|---|
| **Xung đột SC–ARCH #1** | `ARCH-001 §5.11` & `DB-M05` buộc endpoint gợi ý Topic là `POST /api/v1/posts/{id}/topic-suggestions` và `topic_suggestions.post_id NOT NULL`, trong khi `FR-M05-02.01` & `SCR-M03-01` cho bấm "Gợi ý chủ đề" ngay lúc soạn bài mới chưa lưu nháp (`postId == null`). | Tạm thời cho FE tự động gọi `POST /api/v1/posts` (tạo nháp vì nội dung ≥ 20 từ nên luôn hợp lệ) trước khi gọi gợi ý Topic. **Đề xuất chỉnh ARCH/DB-M05:** cân nhắc cho phép `POST /api/v1/topic-suggestions` (hoặc xác nhận chính thức hành vi auto-save nháp khi bấm gợi ý). |
| **Đề xuất mở rộng ARCH §5.19** | `PUT /api/v1/posts/{id}` trên bài `PUBLISHED` có thể phát sinh `@mention` mới cần gửi `NotificationService.notify(MENTION)` (`DEC-153`), nhưng bảng `Content` ở `ARCH-001 §5.19` chưa liệt kê `PUT /posts/{id}` đi qua `ContentWorkflowController`. | Đưa `PUT /api/v1/posts/{id}` qua `ContentWorkflowController` → `ContentWorkflowService.updatePost` để giữ ranh giới tầng (`post` tầng 4 không gọi `notification` tầng 7). |
| **Sai lệch UI Artboard `SCR-M03-01--warned`** | Artboard `warned` và `screen-inventory.md` dòng 78 cho rằng `MEDIUM` vẫn lưu nháp mới được, trái `FR-M03-01.10`, `BR-M03-38`, `SC-M03-001/E1` và `ARCH-001 §5.11`. | BE bắt buộc kiểm `canCreatePost()` trong `createDraft`; FE khóa nút "Lưu nháp" khi tạo mới (`postId == null`) với tài khoản `MEDIUM`/`HEAVY` và đề xuất cập nhật copy artboard `warned`. |
| **Sai lệch UI Artboard `SCR-M03-01--rejected-ai`** | Artboard `rejected-ai` vẫn hiện nút "Thêm bình chọn" dù bài đã gửi (`REJECTED`), trái `FR-M03-03.11` và `BR-M03-44`. | FE ẩn nút "Thêm bình chọn" khi `publishState !== 'DRAFT'`; BE trả `400 VALIDATION_FAILED` nếu payload sửa có `poll`. |
| **Phụ thuộc DB/CD & FE chờ cập nhật** | Chờ cập nhật `DB-M03`/`CD-M03` (`posts.rescan_requested_at`, `posts.inactive_tag_text`, bảng `post_attachment_uploads`, chỉ mục job), `DB-M05`/`CD-M05` (`topic_suggestions.content_hash`), và `source/frontend/src/shared/sse.ts` (thêm `'post.scan-completed'` vào `SseEventName`). | Ghi nhận vào danh mục phụ thuộc để đồng bộ trước khi code lát cắt M03. |
