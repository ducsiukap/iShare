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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Tác giả (User/Mod/Admin)` → `PostEditorPage (SCR-M03-01)` — `bấm "Gửi bài" / "Gửi lại"` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)`
2. `PostEditorPage (SCR-M03-01)` → `PostEditorPage (SCR-M03-01)` — `kiểm cục bộ tiêu đề, nội dung hoặc poll, 1-3 Topic, <=150 ký tự, <=6000 từ`
3. `PostEditorPage (SCR-M03-01)` → `Tác giả (User/Mod/Admin)` — `hiện InlineAlert + lỗi dưới từng ô (validation), giữ nguyên nội dung` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Thiếu trường bắt buộc hoặc vượt giới hạn`
4. `PostEditorPage (SCR-M03-01)` → `PostEditorPage (SCR-M03-01)` — `đặt isSubmitting=true (SCR-M03-01 pending, khóa nút)` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client`
5. `PostEditorPage (SCR-M03-01)` → `post/api.ts` — `createDraft(payload) hoặc updatePost(postId, payload)` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `Chưa lưu nháp (postId == null) hoặc có thay đổi chưa lưu (isDirty == true)`
6. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts' hoặc '/posts/{id}', POST/PUT)`
7. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts hoặc PUT /api/v1/posts/{id}`
8. `Server (/api/v1)` → `shared/api.ts` — `201 / 200 PostDraftResponse {id, updatedAt}`
9. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `lưu postId, đặt isDirty=false`
10. `PostEditorPage (SCR-M03-01)` → `post/api.ts` — `submitPost(postId)` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client`
11. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts/{id}/submit', {method: 'POST'})`
12. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/submit`
13. `Server (/api/v1)` → `shared/api.ts` — `401 TOKEN_EXPIRED` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `401 TOKEN_EXPIRED`
14. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/refresh (navigator.locks)`
15. `Server (/api/v1)` → `shared/api.ts` — `200 accessToken mới`
16. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/submit (gửi lại)`
17. `Server (/api/v1)` → `shared/api.ts` — `200 SubmitPostResponse {publishState: PENDING, outcome: PENDING_SCAN}` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `200 OK {outcome: PENDING_SCAN}`
18. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `điều hướng sang /p/{postId}`
19. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `mount PostDetailPage`
20. `PostDetailPage (SCR-M03-02)` → `post/api.ts` — `getPost(postId)`
21. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts/{id}')`
22. `shared/api.ts` → `Server (/api/v1)` — `GET /api/v1/posts/{id}`
23. `Server (/api/v1)` → `PostDetailPage (SCR-M03-02)` — `200 PostDetailResponse (PENDING, chưa vào hàng) -> hiện "Đang kiểm duyệt" (scanning)`
24. `Server (/api/v1)` → `shared/sse.ts` — `SSE event "post.scan-completed" {postId, publishState, outcome}`
25. `shared/sse.ts` → `PostDetailPage (SCR-M03-02)` — `onScanCompletedSse -> invalidateQueries(['post', postId])`
26. `PostDetailPage (SCR-M03-02)` → `Server (/api/v1)` — `GET /api/v1/posts/{id}`
27. `Server (/api/v1)` → `PostDetailPage (SCR-M03-02)` — `200 PostDetailResponse -> cập nhật Đã đăng / Chờ duyệt Mod / Bị từ chối + nhóm vi phạm`
28. `Server (/api/v1)` → `shared/api.ts` — `200 SubmitPostResponse {publishState: PUBLISHED, publishedAt}` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `200 OK {outcome: PUBLISHED} (Admin miễn quét hoặc AI tắt)`
29. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `điều hướng sang /p/{postId}`
30. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `tải và hiển thị bài Đã đăng ngay (default)`
31. `Server (/api/v1)` → `shared/api.ts` — `4xx ProblemDetail {code, errors[]}` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `400 VALIDATION_FAILED / 403 POSTING_RESTRICTED / 409 CONFLICT`
32. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `tắt isSubmitting, hiện lỗi tại chỗ hoặc InlineAlert, giữ nguyên bài soạn`
33. `Server (/api/v1)` → `shared/api.ts` — `401 UNAUTHENTICATED` · Nhánh `Nhánh 1 — Gửi bài mới hoặc Gửi lại bài Bị từ chối (SC-M03-004)` → `Hợp lệ tại client` → `401 UNAUTHENTICATED (phiên bị thu hồi giữa chừng)`
34. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `mở hộp đăng nhập (Q5), giữ nguyên bản nháp trên màn hình`
35. `Tác giả (User/Mod/Admin)` → `PostEditorPage (SCR-M03-01)` — `sửa tiêu đề/nội dung/Lớp/tệp/Topic/Tag và bấm "Lưu thay đổi"` · Nhánh `Nhánh 2 — Sửa bài đã gửi (PUBLISHED / HIDDEN / REJECTED) (SC-M03-011)`
36. `PostEditorPage (SCR-M03-01)` → `post/api.ts` — `updatePost(postId, payload)`
37. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts/{id}', {method: 'PUT', body})`
38. `shared/api.ts` → `Server (/api/v1)` — `PUT /api/v1/posts/{id}`
39. `Server (/api/v1)` → `shared/api.ts` — `200 PostDraftResponse {updatedAt, publishState}` · Nhánh `Nhánh 2 — Sửa bài đã gửi (PUBLISHED / HIDDEN / REJECTED) (SC-M03-011)` → `200 OK`
40. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `điều hướng sang /p/{postId}`
41. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `hiển thị nội dung mới + nhãn "(đã chỉnh sửa)" + nút "Xem lịch sử"`
42. `Server (/api/v1)` → `shared/sse.ts` — `SSE event "post.scan-completed" {postId, modState: FLAGGED}` · Nhánh `Nhánh 2 — Sửa bài đã gửi (PUBLISHED / HIDDEN / REJECTED) (SC-M03-011)` → `200 OK` → `Quét lại ngầm trả >=0.5`
43. `shared/sse.ts` → `PostDetailPage (SCR-M03-02)` — `invalidateQueries(['post', postId]) -> hiện trạng thái "Bị gắn cờ" (flagged)`
44. `Server (/api/v1)` → `shared/api.ts` — `4xx ProblemDetail` · Nhánh `Nhánh 2 — Sửa bài đã gửi (PUBLISHED / HIDDEN / REJECTED) (SC-M03-011)` → `400 VALIDATION_FAILED / 403 FORBIDDEN / 409 POST_NOT_EDITABLE`
45. `shared/api.ts` → `PostEditorPage (SCR-M03-01)` — `hiện lỗi dưới trường vi phạm hoặc InlineAlert, giữ nguyên nội dung đang sửa`

<!-- sequence-steps:end -->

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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `ContentWorkflowController` — `submitPost(currentUser, postId)` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)`
   - Ngữ cảnh: `Đã qua JWT + AccountGate (kiểm sid, vai trò DB hiện hành, bảo trì, BANNED)`
2. `ContentWorkflowController` → `ContentWorkflowServiceImpl` — `submitPost(currentUser, postId) (ngoài @Transactional)`
3. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `submit(currentUser, postId)`
   - Ngữ cảnh: `Bắt đầu giao dịch TransactionTemplate.execute`
4. `PostServiceImpl` → `PostRepository` — `findById(postId)`
5. `PostRepository` → `PostServiceImpl` — `Optional~Post~ (managed, hydration ngầm)`
6. `PostServiceImpl` → `UserQueryService` — `getRestriction(currentUser.id)`
7. `UserQueryService` → `PostServiceImpl` — `UserRestriction`
8. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `ném BusinessException (403/409/400) -> rollback TX, ApiExceptionHandler trả ProblemDetail` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Sai tác giả / MEDIUM-HEAVY / sai trạng thái / thiếu tiêu đề, nội dung+poll hoặc Topic`
9. `PostServiceImpl` → `Classification & TopicSuggestion` — `kiểm 1-3 Topic hoạt động & recordFeedback(postId, topicIds, contentHash)` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài`
10. `PostServiceImpl` → `Post (entity)` — `publish(scanScore=null, now) (PUBLISHED, publishedAt, needsEmbedding=true)` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài` → `currentUser.isAdmin() || !FeatureSwitchService.isAiOn(AI_MODERATION)`
11. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitOutcome(PUBLISHED, firstPublish, mentionedIds)`
12. `ContentWorkflowServiceImpl` → `NotificationService` — `notify(authorId, POST_PUBLISHED) & notify MENTIONS`
13. `ContentWorkflowServiceImpl` → `InteractionQueryService` — `followerIds(authorId)` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài` → `currentUser.isAdmin() || !FeatureSwitchService.isAiOn(AI_MODERATION)` → `firstPublish == true`
14. `InteractionQueryService` → `ContentWorkflowServiceImpl` — `Set~Long~ followerIds`
15. `ContentWorkflowServiceImpl` → `NotificationService` — `notify(followerIds, FOLLOWED_USER_NEW_POST)`
16. `PostServiceImpl` → `Post (entity)` — `markPendingScan(now) (PENDING, isInReviewQueue=false)` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài` → `User/Mod và AI_MODERATION đang bật`
17. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitOutcome(PENDING_SCAN)`
18. `ContentWorkflowServiceImpl` → `SseService` — `push thông báo cho người nhận` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài` → `outcome == PUBLISHED`
   - Ngữ cảnh: `Commit TransactionTemplate -> Hibernate dirty-checking flush Post & Notification` · `Gọi SAU COMMIT`
19. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `SubmitPostResponse` · Nhánh `POST /api/v1/posts/{id}/submit — Gửi bài ngoài nhóm (SC-M03-004)` → `Hợp lệ gửi bài`
20. `ContentWorkflowController` → `RequestGateFilter` — `200 OK SubmitPostResponse`
21. `RequestGateFilter` → `ContentWorkflowController` — `updatePost(currentUser, postId, request)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)`
22. `ContentWorkflowController` → `ContentWorkflowServiceImpl` — `updatePost(currentUser, postId, draft) (ngoài @Transactional)`
23. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `update(currentUser, postId, draft)`
   - Ngữ cảnh: `Bắt đầu giao dịch TransactionTemplate.execute`
24. `PostServiceImpl` → `PostRepository` — `findById(postId)`
25. `PostRepository` → `PostServiceImpl` — `Optional~Post~ (managed)`
26. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `ném BusinessException -> rollback TX, ApiExceptionHandler trả ProblemDetail` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Sai tác giả (403) / PENDING, DELETED, modState=HIDDEN (409) / cố đổi poll (400)`
27. `PostServiceImpl` → `PostRevisionRepository` — `save(PostRevision.snapshotOf(post, now))` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `post.publishState != DRAFT`
28. `PostServiceImpl` → `Post (entity)` — `applyEdit(title, content, gradeLevel, now) (giữ lockLevel/lockedBy)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa`
29. `PostServiceImpl` → `Classification & TopicSuggestion` — `assignToPost(postId, topicIds, tags, submitting) & recordFeedback(...)`
30. `Classification & TopicSuggestion` → `PostServiceImpl` — `ném BusinessException(VALIDATION_FAILED) -> rollback toàn bộ (không lưu PostRevision)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Topic bị xóa hoặc rỗng/quá 3 (Ca lỗi sau mutation)`
31. `Classification & TopicSuggestion` → `PostServiceImpl` — `inactiveTagTexts` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ`
32. `PostServiceImpl` → `Post (entity)` — `setInactiveTagText(inactiveTagTexts)`
33. `PostServiceImpl` → `Post (entity)` — `requestRescan(now) (đặt rescan_requested_at, giữ PUBLISHED)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ` → `post.publishState == PUBLISHED && !isAdmin && isAiOn(AI_MODERATION)`
34. `PostServiceImpl` → `Post (entity)` — `markEditedWhileHidden() (không quét lúc lưu)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ` → `post.publishState == HIDDEN`
35. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `UpdateOutcome(postView, newlyMentionedIds)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ`
36. `ContentWorkflowServiceImpl` → `NotificationService` — `notify(newlyMentionedIds, MENTION)` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ` → `publishState == PUBLISHED && !newlyMentionedIds.isEmpty()`
37. `ContentWorkflowServiceImpl` → `SseService` — `push thông báo sau commit` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ` → `Có thông báo MENTION mới`
   - Ngữ cảnh: `Commit TransactionTemplate -> flush Post, PostRevision, PostAttachment, PostTopic, PostTag`
38. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `PostDraftResponse` · Nhánh `PUT /api/v1/posts/{id} — Sửa bài đã gửi ngoài nhóm (SC-M03-011)` → `Được phép sửa` → `Phân loại hợp lệ`
39. `ContentWorkflowController` → `RequestGateFilter` — `200 OK PostDraftResponse`

<!-- sequence-steps:end -->

### 3.3. Tuần tự Server dùng chung — `PostScanJob` quét AI bất đồng bộ

Cả bài mới gửi (`PENDING_SCAN`) lẫn bài đã đăng vừa sửa (`rescan_requested_at IS NOT NULL`) được xử lý bởi cùng sơ đồ `PostScanJob` tại **[M03_common/detail.md §5.3](../M03_common/detail.md#53-tuần-tự-server-dùng-chung--postscanjob-quét-ai-bất-đồng-bộ-5-giây-và-đẩy-sse-sau-commit)**.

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
