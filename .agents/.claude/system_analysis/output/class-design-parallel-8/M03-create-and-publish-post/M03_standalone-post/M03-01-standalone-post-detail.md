<!-- [Vietnamese Doc] Chi tiết triển khai của biến thể "bài ngoài nhóm". Bản nháp thiết kế, chưa phê duyệt. -->

# M03-01 — Tạo và đăng bài ngoài nhóm: chi tiết triển khai

## Phạm vi

| Mục | Nội dung |
|---|---|
| Biến thể | A — bài ngoài nhóm |
| Actor | ACT-002 User. ACT-003 Admin là nhánh E31 (miễn quét). Mod gửi bài như User. |
| Kích hoạt | Mở `/write`; bấm Lưu nháp hoặc Gửi |
| Tiền điều kiện | Có phiên; bài của chính tác giả, ở DRAFT hoặc REJECTED khi gửi |
| Kết quả | Đã đăng; hoặc Chờ duyệt trong hàng chờ Mod hệ thống; hoặc Bị từ chối kèm nhóm vi phạm, tác giả sửa và gửi lại hoặc khiếu nại M09 |
| Baseline | SC-M03-001 và SC-M03-004 (v1.5, Đang soạn). FR-M03 1.10 Đã chốt. ARCH-001 v0.4. |

Soạn, tải tệp và lưu nháp dùng chung, xem [M03-00 §7.1–7.3](../M03_common/M03-00-common-detail.md#7-thực-thi-theo-thứ-tự-gọi-giai-đoạn-dùng-chung).

**Liên kết:** [Phân tích và thiết kế tĩnh](M03-01-standalone-post-analysis-design.md) · [Report](M03-01-standalone-post.md)

## 1. Yêu cầu và hợp đồng thiết kế

| Nhánh và đổi trạng thái | Yêu cầu | Thao tác và owner thiết kế |
|---|---|---|
| Kiểm người gửi, trạng thái, cảnh cáo, nội dung, độ dài, Topic | FR-M03-04.06–.10, FR-M03-01.14/.15, FR-M05-01.03/.09; SC-004 E1–E7 | A06 · `PostServiceImpl.submit` + `ClassificationService` |
| ADMIN gửi hoặc gửi lại → Đã đăng ngay, không quét, không vào hàng chờ | FR-M03-04.11, FR-M03-05.15, BR-M03-51; E31 | A06a · `PostServiceImpl.submit` → `Post.publish(null, now)` |
| AI tổng hoặc Moderation tắt → Đã đăng ngay | FR-M03-04.03, FR-M03-05.08, BR-M03-22, BR-M03-40; E8, E9, E10 | A06a · tương tự |
| Cả hai công tắc bật → Chờ duyệt và quét | FR-M03-04.01/.02, BR-M03-19; M2 | A06a · `Post.startScan(now)`; A07 · `PostScanService.scan` |
| Điểm dưới 0.5 → Đã đăng | FR-M03-05.01; M4, E14 | A08a · `Post.publish(score, now)` |
| Điểm từ 0.5 đến dưới 0.9 → Chờ duyệt, hàng chờ Mod | FR-M03-05.02; E11, E16 | A08a · `Post.queueForSystemReview(score)` |
| Điểm từ 0.9 → Bị từ chối, hiện nhóm vi phạm. M08 tự cảnh cáo. | FR-M03-05.03/.12, FR-M08-09.01, BR-M03-46; E12, E17 | A08a · `Post.rejectByAi`; A09a · `AiFindingsService.applyPostScan` |
| Lỗi sau một lần thử lại → hàng chờ Mod | FR-M03-05.04, FR-M13-01.04–.06, BR-M03-21; E15 | A07 trong `AiService`; A08a · `queueForSystemReview(null)` |
| Gửi lại bài Bị từ chối, không giới hạn số lần | FR-M03-04.04, FR-M03-05.13, BR-M03-24; E13, E26 | Sửa: SC-M03-011 E7. Gửi: A06 (REJECTED cũng là `isSubmittable`). |
| Khiếu nại bài bị AI từ chối | BR-M03-46; E27 | A11 · client, M09 |
| Sự kiện xuất bản, thông báo người theo dõi, mention khi công khai, embedding | FR-M03 §5.21, FR-M07-02.21–.23, RULE-M03-005, FR-M13-03 | A09a · workflow |

### Điểm đặt mã

| Điểm đặt | Lớp / hàm và trách nhiệm |
|---|---|
| `source/frontend/src/features/post/pages/PostEditorPage.tsx` | `submit()`, `handleSubmitResult(res)`, `handleError(err)`. Thay placeholder hiện có. |
| `source/frontend/src/features/post/components/ModerationOutcomeAlert.tsx` *(đề xuất)* | Hiện kết quả REJECTED, nút sửa và liên kết khiếu nại |
| `source/frontend/src/features/post/api.ts` *(đề xuất)* | `submitPost(id: number): Promise<SubmitPostResponse>` = `apiFetch<SubmitPostResponse>('/posts/' + id + '/submit', { method: 'POST' })` |
| `vn.ishare.workflow.controller.ContentWorkflowController` | `ResponseEntity<SubmitPostResponse> submit(Jwt principal, long id)` |
| `vn.ishare.workflow.service.impl.ContentWorkflowServiceImpl` | `SubmitOutcome submitPost(long actorId, long postId)`, `void resumePendingScan(long postId)`. Hàm riêng: `scanAndApply(long postId, Boolean preApprovalAtSubmit)` (luôn `null` ở biến thể này), `recordPublished`, `recordAutoRejected`, `afterCommit`. |
| `vn.ishare.post.service.impl.PostServiceImpl` | `SubmitDecision submit(long actorId, long postId)` |
| `vn.ishare.post.service.impl.PostScanServiceImpl` | `prepare`, `scan`, `applyNewSubmissionResult`, `findStalledScans` |
| `vn.ishare.post.entity.Post` | Phương thức chuyển trạng thái ở [phân tích §2.4](M03-01-standalone-post-analysis-design.md#24-thực-thể-và-biểu-đồ-kết-quả) |

Record trao đổi *(đề xuất)*. Thay cho `void submit(...)` của ARCH §5.11 để workflow biết tuyến và mốc gửi mà không phải đọc lại entity.

| Record | Package | Trường |
|---|---|---|
| `SubmitDecision` | `vn.ishare.post` | `long postId, long authorId, Long groupId, boolean anonymous, SubmitRoute route, Instant submittedAt, boolean firstPublication, Instant publishedAt, Boolean preApprovalAtSubmit` (luôn `null` ở biến thể này) |
| `SubmitRoute` | `vn.ishare.post` | `PUBLISH_NOW, SCAN, GROUP_QUEUE` (`GROUP_QUEUE` chỉ dùng ở biến thể B) |
| `ScanTicket` | `vn.ishare.post` | `long postId, long authorId, Long groupId, boolean anonymous, Instant submittedAt, ModerationInput input, Boolean preApprovalAtSubmit` (`withPreApproval(Boolean)` trả bản sao; luôn `null` ở biến thể này) |
| `ScanApplication` | `vn.ishare.post` | `long postId, ScanEffect effect, PublishState publishState, Double score, ViolationCategory category, boolean firstPublication, Instant publishedAt, long authorId, Long groupId, boolean anonymous` |
| `ScanEffect` | `vn.ishare.post` | `PUBLISHED, SYSTEM_QUEUE, GROUP_QUEUE, AUTO_REJECTED, SUPERSEDED` |
| `ModerationResult` | `vn.ishare.ai` | `ScanOutcome outcome (SCORED, AI_OFF, FAILED), Double maxScore, ViolationCategory category, ScoreBand band (CLEAN, SUSPICIOUS, HIGH)` (ARCH §5.9) |
| `SubmitOutcome` | `vn.ishare.workflow` | `long postId, PublishState publishState, ReviewQueue reviewQueue, ScanStatus scan, Double scanScore, ViolationCategory violationCategory, Instant publishedAt` |

### Hợp đồng HTTP

Hợp đồng chung: [M03-00 §6.3](../M03_common/M03-00-common-detail.md#63-gửi--post-postsidsubmit). Ví dụ kết quả của biến thể:

| Ca | Body 200 |
|---|---|
| M4, quét sạch | `{ "postId": 301, "publishState": "PUBLISHED", "reviewQueue": "NONE", "scan": "CLEAN", "scanScore": 0.2, "violationCategory": null, "publishedAt": "2026-11-08T03:01:00Z" }` |
| E8 AI tắt, hoặc E31 Admin | `{ "postId": 301, "publishState": "PUBLISHED", "reviewQueue": "NONE", "scan": "NOT_REQUIRED", "scanScore": null, "violationCategory": null, "publishedAt": "2026-11-08T03:00:00Z" }` |
| E11 / E16 nghi ngờ, E15 lỗi quét | `{ "postId": 301, "publishState": "PENDING", "reviewQueue": "SYSTEM", "scan": "SUSPICIOUS", "scanScore": 0.6, "violationCategory": "HARASSMENT", "publishedAt": null }` (lỗi quét: `"scan": "FAILED"`, `"scanScore": null`) |
| E12 / E17 tự từ chối | `{ "postId": 301, "publishState": "REJECTED", "reviewQueue": "NONE", "scan": "HIGH", "scanScore": 0.9, "violationCategory": "HARASSMENT", "publishedAt": null }` |

Ở ca nghi ngờ, server trả nhóm vi phạm để hiển thị nội bộ. Client không hiện nhóm này cho bài Chờ duyệt. FR chỉ yêu cầu hiện nhóm vi phạm khi bị tự từ chối (FR-M03-05.12).

## 2. Thực thi theo thứ tự gọi

### 2.1 Client

Theo [M03-00 §7.1](../M03_common/M03-00-common-detail.md#71-client-soạn-tải-tệp-lưu-nháp) và biểu đồ [gửi bài](../M03_common/M03-00-common-detail.md#82-client--gửi-bài-và-xử-lý-kết-quả). `handleSubmitResult(res)` của biến thể:

| `res.publishState` | Gán state | Điều hướng / UI |
|---|---|---|
| `PUBLISHED` | `baseline = draft`, `outcome = null` | Toast «Đã đăng», `navigate('/p/' + id)`, invalidate `['post','detail',id]` |
| `PENDING` (`reviewQueue = SYSTEM`) | `outcome = res` | `navigate('/p/' + id)` (SCR-M03-02 trạng thái pending) |
| `REJECTED` | `outcome = res` | Ở lại `/p/{id}/edit`, hiện `ModerationOutcomeAlert` (FR-M03-05.12) |

### 2.2 Server — giao dịch 1: gửi và chọn tuyến

| Thứ tự và owner | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán trường, owner ghi | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `ContentWorkflowController.submit` | `principal.userId` → `actorId`; path `id` → `postId`; gọi `contentWorkflowService.submitPost(actorId, postId)` | — | — |
| 2 `ContentWorkflowServiceImpl.submitPost` | `decision = transactionTemplate.execute(s -> { d = postService.submit(actorId, postId); if (d.route() == PUBLISH_NOW) recordPublished(d); return d; })` | Phương thức không `@Transactional`. `PostServiceImpl.submit` dùng `@Transactional(REQUIRED)` nên tham gia giao dịch của template. | Ngoại lệ thì rollback và controller ánh xạ thành problem+json |
| 3 `PostServiceImpl.submit` | `postRepository.findByIdForUpdate(postId)` | Không có hoặc `!post.isAuthoredBy(actorId)` | `POST_NOT_FOUND` 404 (E1) |
| 4 | `post.isSubmittable()` | PUBLISHED, PENDING, HIDDEN hoặc DELETED | `POST_NOT_SUBMITTABLE` 409 (E2) |
| 5 | `userQueryService.getRestriction(actorId).canCreatePost()` | MEDIUM, HEAVY hoặc BANNED | `POSTING_RESTRICTED` 403 (E3) |
| 6 | `validateSubmittable(post)`: `ContentDocument.plainText(post.content)`, `wordCount` | Tiêu đề rỗng (E4). Chữ thuần rỗng và `post.poll == null` (E5). Tiêu đề > 150 hoặc > 6.000 từ (E7). | `VALIDATION_FAILED` 400 với `errors[]` |
| 7 | `c = classificationService.getClassification(postId)`; `classificationService.assignToPost(postId, c.topicIds(), c.tagNames(), true)` | Không có Topic, hoặc Topic Toán đã bị xóa khỏi danh mục | Lỗi M05 ánh xạ thành `VALIDATION_FAILED` trường `topicIds` (E6) |
| 8 | `admin = userQueryService.findSummary(actorId).map(UserSummary::role).orElseThrow() == ADMIN`; `aiOn = featureSwitchService.isAiOn(AI_MODERATION)`; `now = clock.instant()` | — | — |
| 9a | `admin \|\| !aiOn` → `first = post.publish(null, now)` | `publishState = PUBLISHED`, `publishedAt = publishedAt ?? now`, `isInReviewQueue = false`, `needsEmbedding = true`, `scanScore = null` | `route = PUBLISH_NOW` (E8–E10, E31) |
| 9b | Ngược lại → `post.startScan(now)` | `publishState = PENDING`, `isInReviewQueue = false`, `isAwaitingGroupReview = false`, `scanScore = null`, `updatedAt = now` (mã lần gửi, GA-01) | `route = SCAN` (M2) |
| 10 | `postRepository.save(post)` | Entity đang được quản lý, flush khi commit | Trả `SubmitDecision(…, submittedAt = now, firstPublication = first)` |
| 11 `recordPublished(d)` (chỉ PUBLISH_NOW) | `notificationService.notify(d.authorId, POST_PUBLISHED, refs)`. Nếu `d.firstPublication`: `notifyFollowersOfNewPost(NewPostFacts(postId, authorId, null, false))` và thông báo `MENTION` cho người được nhắc mà `postQueryService.canView`. | Cùng giao dịch 1 | Lỗi thì rollback cả lệnh gửi |
| 12 | Commit giao dịch 1 | Với tuyến SCAN, bài ở PENDING. Trong lúc quét chỉ tác giả thấy bài (FR-M03-04.02, `isPubliclyVisible = false`). | — |

### 2.3 Server — quét và giao dịch 2

| Thứ tự và owner | Lời gọi | Điều kiện, gán trường | Kết quả |
|---|---|---|---|
| 13 `ContentWorkflowServiceImpl.scanAndApply(postId, null)` (chỉ khi `route = SCAN`) | `ticket = postScanService.prepare(postId)` (`@Transactional(readOnly)`, `postRepository.findById`) | Rỗng nếu `!post.isAwaitingScan()` | Rỗng: dựng `SubmitOutcome` từ bài hiện tại với `scan = SUPERSEDED` |
| 14 | Dựng `ModerationInput(text = title + "\n" + plainText(content) + "\n" + labels của poll, imageUrls = attachments.kind == IMAGE)` | Tài liệu không đưa vào (FR-M13-02.02) | `ScanTicket` có `submittedAt = post.updatedAt` |
| 15 | `result = postScanService.scan(ticket)` → `aiService.scan(ticket.input(), new AiSubject(postId, null))` | Ngoài giao dịch. `AiService`: timeout 5 giây, lỗi thì chờ 2 giây và thử lại đúng một lần, không thử song song. Lấy điểm cao nhất của 4 nhóm, khi bằng điểm theo thứ tự Quấy rối → Ngôn từ thù ghét → Nội dung người lớn → Bạo lực. Ghi `ai_decision_logs`. | `ModerationResult` |
| 16 | `transactionTemplate.execute(...)` → `app = postScanService.applyNewSubmissionResult(ticket, result)` | `postRepository.findByIdForUpdate(postId)`. GA-01: `!post.isAwaitingScan() \|\| !post.getUpdatedAt().equals(ticket.submittedAt())` | Đúng: `ScanApplication.superseded(post)`, không ghi |
| 17a | `outcome = SCORED`, `band = CLEAN` | `first = post.publish(score, now)` | `effect = PUBLISHED` (M4, E14) |
| 17b | `SCORED`, `SUSPICIOUS` | `post.queueForSystemReview(score)`: `isInReviewQueue = true`, `scanScore = score` | `effect = SYSTEM_QUEUE` (E11, E16) |
| 17c | `SCORED`, `HIGH` | `post.rejectByAi(score, category, now)`: `publishState = REJECTED`, `violationCategory = category`, `scanScore = score`, `rejectedAt = now` | `effect = AUTO_REJECTED` (E12, E17) |
| 17d | `FAILED` hoặc `AI_OFF` | `post.queueForSystemReview(null)` | `effect = SYSTEM_QUEUE` (E15, GA-02) |
| 18 | `postRepository.save(post)` | — | `ScanApplication` |
| 19 Workflow, cùng giao dịch 2 | `AUTO_REJECTED`: `f = aiFindingsService.applyPostScan(PostScanFinding(postId, authorId, score, category))`, rồi `notificationService.notify(authorId, POST_REJECTED, refs.withViolation(category).withWarning(f.warningId()))` | M08 tự cảnh cáo (FR-M08-09.01), hoặc mục vụ khi tác giả là Mod (09.08), hoặc yêu cầu ban khi HEAVY (09.11). Một thông báo gộp (DEC-198). | — |
| 20 | `PUBLISHED`: `recordPublished(app)` như bước 11 | — | — |
| 21 | `SYSTEM_QUEUE`: không có hiệu ứng thêm | M08 đọc hàng chờ qua `PostQueryService.findAwaitingSystemReview` | — |
| 22 | Commit giao dịch 2. Lỗi M07/M08 thì rollback, bài vẫn PENDING chờ quét. | Job khôi phục sẽ quét lại (§2.4) | — |
| 23 `afterCommit` | Nếu `PUBLISHED` (từ bước 9a hoặc 17a): `postEmbeddingService.generateFor(postId)` trong try/catch | `NotificationService` tự đẩy SSE sau commit | Trả `SubmitOutcome`, controller trả 200 |

**Ranh giới giao dịch.**
- **Từ chối không ghi:** bước 3–7 ném lỗi trước khi entity bị đổi.
- **Giao dịch 1:** commit trạng thái PENDING (hoặc PUBLISHED cùng thông báo).
- **Giao dịch 2:** commit kết quả quét cùng cảnh cáo AI và thông báo.
- **Lỗi giữa giao dịch 1 và 2** (mất tiến trình, AI timeout không được bắt): bài ở PENDING chưa vào hàng chờ. Client nhận lỗi 5xx hoặc mất kết nối, rồi đọc lại bài. Job sẽ xử lý tiếp.

### 2.4 Job khôi phục

`PendingScanJob` gọi `resumePendingScan(postId)` = bước 13–23 với `postId` lấy từ `findStalledScans` ([M03-00 §7.5](../M03_common/M03-00-common-detail.md#75-job-khôi-phục-quét)). Không có client chờ. Tác giả nhận kết quả qua thông báo M07 (`POST_PUBLISHED`/`POST_REJECTED`) và khi mở lại bài.

## 3. Biểu đồ lớp server

Biểu đồ client dùng chung: [M03-00 §5.3](../M03_common/M03-00-common-detail.md#53-biểu-đồ-lớp-client-chuẩn-dùng-cho-hai-biến-thể).

[![Biểu đồ lớp client dùng chung M03](../M03_common/diagrams/M03-00-client-classes.svg)](../M03_common/diagrams/M03-00-client-classes.svg)

Biểu đồ server hợp nhất cho cả hành trình của biến thể: lưu nháp, tải tệp, gửi, quét, job. Dấu `?` là giá trị có thể rỗng. Biến thể ngoài nhóm không dùng `GroupPostPolicy`.

```mermaid
classDiagram
    class PostController {
        -PostService postService
        +createDraft(principal, request) DraftResponse
        +update(principal, id, request) DraftResponse
    }
    class AttachmentUploadController {
        -AttachmentService attachmentService
        +stage(principal, file) StagedUploadResponse
    }
    class ContentWorkflowController {
        -ContentWorkflowService contentWorkflowService
        +submit(principal, id) SubmitPostResponse
    }
    class ContentWorkflowService {
        <<interface>>
        +submitPost(actorId, postId) SubmitOutcome
        +resumePendingScan(postId)
    }
    class ContentWorkflowServiceImpl {
        -TransactionTemplate transactionTemplate
        -PostService postService
        -PostScanService postScanService
        -AiFindingsService aiFindingsService
        -NotificationService notificationService
        -MentionService mentionService
        -PostQueryService postQueryService
        -PostEmbeddingService postEmbeddingService
        -scanAndApply(postId, preApprovalAtSubmit) ScanApplication
        -recordPublished(facts)
        -recordAutoRejected(application)
    }
    class PendingScanJob {
        -PostScanService postScanService
        -ContentWorkflowService contentWorkflowService
        -Clock clock
        +run()
    }
    class PostService {
        <<interface>>
        +createDraft(authorId, cmd) DraftView
        +update(authorId, postId, cmd) DraftView
        +submit(actorId, postId) SubmitDecision
    }
    class PostServiceImpl {
        -PostRepository postRepository
        -PollService pollService
        -AttachmentService attachmentService
        -ClassificationService classificationService
        -MentionService mentionService
        -UserQueryService userQueryService
        -FeatureSwitchService featureSwitchService
        -Clock clock
        -validateDraft(cmd, post)
        -validateSubmittable(post)
    }
    class PostScanService {
        <<interface>>
        +prepare(postId) Optional~ScanTicket~
        +scan(ticket) ModerationResult
        +applyNewSubmissionResult(ticket, result) ScanApplication
        +findStalledScans(cutoff, limit) List~Long~
    }
    class PostScanServiceImpl {
        -PostRepository postRepository
        -AiService aiService
        -Clock clock
    }
    class AttachmentService {
        <<interface>>
        +stage(uploaderId, file) StagedUploadView
        +applyChanges(post, authorId, changes) List~StagedUpload~
    }
    class AttachmentServiceImpl {
        -FileStorage fileStorage
        -StagedUploadRepository stagedUploadRepository
        -Clock clock
    }
    class PollService {
        <<interface>>
        +applyDraftPoll(post, poll, now)
    }
    class PostRepository {
        <<interface>>
        +findByIdForUpdate(id) Optional~Post~
        +findIdsAwaitingScan(cutoff, page) List~Long~
        +save(post) Post
    }
    class StagedUploadRepository {
        <<interface>>
        +findByIdInAndUploaderId(ids, uploaderId) List~StagedUpload~
        +save(upload) StagedUpload
        +deleteAll(uploads)
    }
    class Post {
        -long id
        -long authorId
        -Long? groupId
        -String? title
        -String? content
        -GradeLevel? gradeLevel
        -PublishState publishState
        -ModState modState
        -LockLevel lockLevel
        -Instant createdAt
        -Instant updatedAt
        -Instant? publishedAt
        -Double? scanScore
        -ViolationCategory? violationCategory
        -Instant? rejectedAt
        -boolean isInReviewQueue
        -boolean isAwaitingGroupReview
        -boolean isAnonymous
        -boolean needsEmbedding
        -Poll? poll
        -List~PostAttachment~ attachments
        +newDraft(authorId, groupId, anonymous, now) Post
        +writeDraft(title, content, gradeLevel, now)
        +isAuthoredBy(userId) boolean
        +isSubmittable() boolean
        +startScan(now)
        +publish(score, now) boolean
        +queueForSystemReview(score)
        +rejectByAi(score, category, now)
        +isAwaitingScan() boolean
    }
    class Poll {
        -long id
        -boolean allowMultiple
        -boolean showResultBeforeVote
        -Instant expiresAt
        -boolean isClosed
        -List~PollOption~ options
        +draft(post, labels, allowMultiple, showResultBeforeVote, expiresAt) Poll
        +redraft(labels, allowMultiple, showResultBeforeVote, expiresAt)
    }
    class PollOption {
        -long id
        -String label
    }
    class PostAttachment {
        -long id
        -AttachmentKind kind
        -FileFormat fileFormat
        -int fileSize
        -String fileUrl
        -String fileName
        +fromUpload(post, upload) PostAttachment
    }
    class StagedUpload {
        -long id
        -long uploaderId
        -AttachmentKind kind
        -FileFormat fileFormat
        -int fileSize
        -String fileUrl
        -String fileName
        -String storagePublicId
        -Instant createdAt
        +of(uploaderId, stored, kind, format, now) StagedUpload
    }
    class UserQueryService {
        <<interface M01>>
        +getRestriction(userId) UserRestriction
        +findSummary(userId) Optional~UserSummary~
    }
    class FeatureSwitchService {
        <<interface common>>
        +isAiOn(moduleSwitch) boolean
    }
    class ClassificationService {
        <<interface M05>>
        +getClassification(postId) PostClassification
        +assignToPost(postId, topicIds, tagNames, submitting)
    }
    class MentionService {
        <<interface>>
        +sync(kind, contentId, actorId, contentJson) Set~Long~
        +mentionedUserIds(kind, contentId) Set~Long~
    }
    class AiService {
        <<interface M13>>
        +scan(input, subject) ModerationResult
    }
    class AiFindingsService {
        <<interface M08>>
        +applyPostScan(finding) AiFindingResult
    }
    class NotificationService {
        <<interface M07>>
        +notify(recipientId, type, refs)
        +notifyFollowersOfNewPost(facts)
    }
    class PostEmbeddingService {
        <<interface>>
        +generateFor(postId)
    }
    class FileStorage {
        <<interface common>>
        +store(file, policy, folder) StoredFile
        +delete(publicId)
    }
    PostController ..> PostService
    AttachmentUploadController ..> AttachmentService
    ContentWorkflowController ..> ContentWorkflowService
    ContentWorkflowService <|.. ContentWorkflowServiceImpl
    PendingScanJob ..> PostScanService
    PendingScanJob ..> ContentWorkflowService
    ContentWorkflowServiceImpl ..> PostService
    ContentWorkflowServiceImpl ..> PostScanService
    ContentWorkflowServiceImpl ..> AiFindingsService
    ContentWorkflowServiceImpl ..> NotificationService
    ContentWorkflowServiceImpl ..> MentionService
    ContentWorkflowServiceImpl ..> PostEmbeddingService
    PostService <|.. PostServiceImpl
    PostServiceImpl ..> PostRepository
    PostServiceImpl ..> PollService
    PostServiceImpl ..> AttachmentService
    PostServiceImpl ..> ClassificationService
    PostServiceImpl ..> MentionService
    PostServiceImpl ..> UserQueryService
    PostServiceImpl ..> FeatureSwitchService
    PostScanService <|.. PostScanServiceImpl
    PostScanServiceImpl ..> PostRepository
    PostScanServiceImpl ..> AiService
    AttachmentService <|.. AttachmentServiceImpl
    AttachmentServiceImpl ..> FileStorage
    AttachmentServiceImpl ..> StagedUploadRepository
    PostRepository ..> Post
    StagedUploadRepository ..> StagedUpload
    Post "1" o-- "0..1" Poll
    Poll "1" *-- "2..10" PollOption
    Post "1" o-- "0..13" PostAttachment
    StagedUpload ..> PostAttachment : chép khi lưu
```

[![Biểu đồ lớp server biến thể ngoài nhóm](diagrams/M03-01-server-classes.svg)](diagrams/M03-01-server-classes.svg)

## 4. Biểu đồ tuần tự

Phần client dùng chung, xem [soạn và lưu nháp](../M03_common/M03-00-common-detail.md#81-client--soạn-tải-tệp-và-lưu-nháp) và [gửi bài](../M03_common/M03-00-common-detail.md#82-client--gửi-bài-và-xử-lý-kết-quả).

[![Tuần tự client gửi bài](../M03_common/diagrams/M03-00-client-submit-sequence.svg)](../M03_common/diagrams/M03-00-client-submit-sequence.svg)

### 4.1 Server — gửi bài

```mermaid
sequenceDiagram
    participant C as ContentWorkflowController
    participant W as ContentWorkflowService
    participant S as PostService
    participant R as PostRepository
    participant P as Post
    participant Q as UserQueryService
    participant T as ClassificationService
    participant F as FeatureSwitchService
    participant N as NotificationService
    participant E as PostEmbeddingService
    C->>W: submitPost(actorId, postId)
    Note over W,N: Giao dịch 1 qua TransactionTemplate
    W->>S: submit(actorId, postId)
    S->>R: findByIdForUpdate(postId)
    R-->>S: Post có khóa ghi
    break Không có hoặc không phải tác giả
        S-->>C: POST_NOT_FOUND, 404, không ghi
    end
    break Không phải DRAFT hoặc REJECTED
        S-->>C: POST_NOT_SUBMITTABLE, 409, không ghi
    end
    S->>Q: getRestriction(actorId)
    break MEDIUM, HEAVY hoặc BANNED
        S-->>C: POSTING_RESTRICTED, 403, không ghi
    end
    S->>S: validateSubmittable(post)
    break Thiếu tiêu đề, thiếu nội dung và poll, quá dài
        S-->>C: VALIDATION_FAILED, 400, không ghi
    end
    S->>T: getClassification(postId)
    S->>T: assignToPost(postId, topicIds, tagNames, true)
    break Thiếu Topic hoặc Topic đã xóa
        T-->>C: VALIDATION_FAILED topicIds, 400, rollback
    end
    S->>Q: findSummary(actorId)
    S->>F: isAiOn(AI_MODERATION)
    alt ADMIN hoặc AI tổng hay Moderation tắt
        S->>P: publish(null, now)
        P-->>S: firstPublication
        S->>R: save(post)
        S-->>W: SubmitDecision route PUBLISH_NOW
        W->>N: notify(authorId, POST_PUBLISHED, refs)
        opt Lần đầu công khai
            W->>N: notifyFollowersOfNewPost(facts)
            Note over W,N: MENTION cho người được nhắc có quyền xem
        end
        Note over W: Commit giao dịch 1
        W->>E: generateFor(postId) sau commit
        W-->>C: SubmitOutcome PUBLISHED, NOT_REQUIRED
    else Cả hai công tắc bật
        S->>P: startScan(now)
        Note over P: PENDING, updatedAt = now là mã lần gửi
        S->>R: save(post)
        S-->>W: SubmitDecision route SCAN
        Note over W: Commit giao dịch 1
        W->>W: scanAndApply(postId, null), xem biểu đồ quét
        W-->>C: SubmitOutcome theo kết quả quét
    end
    Note over C: 200 SubmitPostResponse
```

[![Tuần tự server gửi bài ngoài nhóm](diagrams/M03-01-submit-sequence.svg)](diagrams/M03-01-submit-sequence.svg)

### 4.2 Server — quét và áp kết quả

Điểm vào là `submitPost` (sau commit giao dịch 1) hoặc `PendingScanJob` thông qua `resumePendingScan`.

```mermaid
sequenceDiagram
    participant W as ContentWorkflowService
    participant PS as PostScanService
    participant R as PostRepository
    participant AI as AiService
    participant P as Post
    participant AF as AiFindingsService
    participant N as NotificationService
    participant E as PostEmbeddingService
    W->>PS: prepare(postId)
    PS->>R: findById(postId)
    alt Bài không còn chờ quét
        PS-->>W: Optional rỗng
        Note over W: Trả SUPERSEDED theo trạng thái hiện tại
    else Còn chờ quét
        PS-->>W: ScanTicket với submittedAt
        W->>PS: scan(ticket)
        PS->>AI: scan(input, subject)
        Note over AI: Timeout 5 giây, lỗi thì chờ 2 giây, thử lại một lần
        AI-->>PS: ModerationResult
        PS-->>W: ModerationResult
        Note over W,N: Giao dịch 2 qua TransactionTemplate
        W->>PS: applyNewSubmissionResult(ticket, result)
        PS->>R: findByIdForUpdate(postId)
        alt Đã đổi trạng thái hoặc updatedAt khác submittedAt
            PS-->>W: ScanApplication SUPERSEDED, không ghi
        else Băng CLEAN
            PS->>P: publish(score, now)
            PS->>R: save(post)
            PS-->>W: ScanApplication PUBLISHED
            W->>N: notify(authorId, POST_PUBLISHED, refs)
            opt Lần đầu công khai
                W->>N: notifyFollowersOfNewPost(facts)
            end
        else Băng SUSPICIOUS, hoặc FAILED, AI_OFF
            PS->>P: queueForSystemReview(score hoặc null)
            PS->>R: save(post)
            PS-->>W: ScanApplication SYSTEM_QUEUE
        else Băng HIGH
            PS->>P: rejectByAi(score, category, now)
            PS->>R: save(post)
            PS-->>W: ScanApplication AUTO_REJECTED
            W->>AF: applyPostScan(finding)
            AF-->>W: AiFindingResult warningId
            W->>N: notify(authorId, POST_REJECTED, refs kèm category và warningId)
        end
        Note over W: Commit giao dịch 2, lỗi thì rollback và bài vẫn PENDING cho job
        opt ScanApplication PUBLISHED
            W->>E: generateFor(postId) sau commit
        end
    end
```

[![Tuần tự server quét và áp kết quả ngoài nhóm](diagrams/M03-01-scan-apply-sequence.svg)](diagrams/M03-01-scan-apply-sequence.svg)

Các biểu đồ dùng chung khác: [tải tệp tạm](../M03_common/M03-00-common-detail.md#83-server--tải-tệp-tạm), [tạo nháp](../M03_common/M03-00-common-detail.md#84-server--tạo-nháp-mới), [job khôi phục](../M03_common/M03-00-common-detail.md#85-server--job-khôi-phục-quét).

## 5. Kiểm tra và quyết định còn mở

Ca của giai đoạn soạn và lưu nháp (SC-M03-001) nằm ở [M03-00 §9](../M03_common/M03-00-common-detail.md#9-ca-kiểm-tra-cho-giai-đoạn-dùng-chung). Ca của lệnh gửi ngoài nhóm:

| SC ID và sự kiện | Input | HTTP và mã | Kho dữ liệu, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| SC-M03-004 M1–M4 | P301 DRAFT, Lan USER, hai công tắc bật, AI trả max 0.20 (Quấy rối) | 200 `PUBLISHED`, `scan = CLEAN` | Giao dịch 1: PENDING, `updated_at = 10:01`. Giao dịch 2: `publish_state = PUBLISHED`, `published_at = 08/11 10:01`, `scan_score = 0.2`, `is_in_review_queue = false`, `needs_embedding = true`. Thông báo `POST_PUBLISHED` cho Lan và `FOLLOWED_USER_NEW_POST` cho người theo dõi. Sau commit có embedding. UI chuyển `/p/301`. |
| E1 | Minh gửi P301 | 404 `POST_NOT_FOUND` | Không ghi |
| E2 | P301 PUBLISHED, PENDING, HIDDEN hoặc DELETED | 409 `POST_NOT_SUBMITTABLE` | Không ghi |
| E3 | Lan MEDIUM | 403 `POSTING_RESTRICTED` | Không ghi, UI `warned` |
| E4 / E5 | `title = ""` / không nội dung, không poll, chỉ `de.pdf` | 400 `VALIDATION_FAILED` `title` / `content` | Không ghi |
| E6 | Topic rỗng hoặc Toán đã xóa | 400 `VALIDATION_FAILED` `topicIds` | Rollback, không ghi |
| E7 | A×151 hoặc 6001 từ, rồi rút gọn và gửi lại | 400, rồi 200 | Bản soạn giữ nguyên khi bị từ chối. Lần gửi lại đi bước 3–23. |
| E8 / E9 / E10 | Một trong hai công tắc tắt; bài REJECTED đã sửa; tiêu đề + poll, nội dung rỗng | 200 `PUBLISHED`, `NOT_REQUIRED` | Không gọi `AiService`, không vào hàng chờ, `scan_score = null`. E10 chứng minh poll thay được nội dung. |
| E11 | max 0.5 hoặc 0.89 | 200 `PENDING`, `reviewQueue = SYSTEM` | `is_in_review_queue = true`, `scan_score = 0.5`. Không công khai, không có thông báo. |
| E12 | max 0.90, Quấy rối | 200 `REJECTED`, `violationCategory = HARASSMENT` | `rejected_at` được ghi. `AiFindingsService` ra cảnh cáo AI. Một `POST_REJECTED` gộp có đường dẫn khiếu nại. UI hiện `ModerationOutcomeAlert`. |
| E13 / E26 | Sửa P301 REJECTED (SC-011 E7) rồi gửi lại | 200 theo kết quả quét mới | Cùng `posts.id`, không có bản sao. Mỗi lần gửi lại đều quét. |
| E14 | Lần 1 lỗi, lần 2 trả 0.20 | 200 `PUBLISHED` | Đúng hai lời gọi, cách nhau 2 giây (thuộc `AiService`) |
| E15 | Hai lần đều lỗi | 200 `PENDING`, `SYSTEM`, `scan = FAILED` | `is_in_review_queue = true`, `scan_score = null`. Không tự đăng. |
| E16 / E17 | Lỗi rồi 0.6 / lỗi rồi 0.9 | Như E11 / E12 | — |
| E27 | Bấm Khiếu nại trên kết quả E12 | Không gọi M03 | Điều hướng SCR-M09-01, P301 giữ REJECTED |
| E30 | Guest | Client chuyển `/login`. Gọi thẳng: 401. | Không ghi |
| E31 | Admin gửi bài của mình, hai công tắc bật | 200 `PUBLISHED`, `NOT_REQUIRED` | Không quét, không vào hàng chờ |
| Chỉ kiểm triển khai (ARCH §5.5, GA-01) | Giao dịch 2 lỗi do lưu thông báo M07 thất bại | 500 | Bài vẫn PENDING chưa vào hàng chờ. Job sau 2 phút quét lại, áp một lần. |
| Chỉ kiểm triển khai (GA-01) | Tác giả xóa bài PENDING trong lúc đang quét | 200 `SUPERSEDED`, trạng thái hiện tại | Không ghi đè DELETED, không có thông báo |
| Chỉ kiểm triển khai | Hai lần bấm Gửi đồng thời | Lần đầu 200, lần sau 409 `POST_NOT_SUBMITTABLE` | Một lần quét |

**Quyết định còn mở** (xem [M03-00 §3](../M03_common/M03-00-common-detail.md#3-quyết-định-chung-và-đề-xuất-sửa-nguồn)):
- Duyệt C1, C4 và các record trả về thay `void`.
- `notifyFollowersOfNewPost` và `mentionedUserIds` là hợp đồng đề xuất với M07 và M01.
- Có gửi `POST_PUBLISHED` cho tác giả ở tuyến đăng ngay không: ARCH §5.18 ghi có, giữ theo ARCH.
- Nhóm vi phạm của bài Chờ duyệt không hiện cho tác giả.
