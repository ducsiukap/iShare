<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh của biến thể "bài ngoài nhóm". Bản nháp thiết kế, chưa phê duyệt. -->

# M03-01 — Tạo và đăng bài ngoài nhóm: phân tích và thiết kế tĩnh

**Biến thể đã xác nhận:** A, bài không thuộc nhóm.

**Lý do tách biến thể.** Ma trận chính sách chỉ gồm vai trò Admin, công tắc AI tổng và Moderation, và băng điểm quét. Kết quả chỉ ghi `is_in_review_queue` (hàng chờ Mod hệ thống). Không đi qua cổng M11. Sau commit gọi M07, M08 (điểm ≥ 0.9) và M13.

**Hành trình đầy đủ.**
1. Tác giả mở `/write`, hoặc mở lại nháp hay bài Bị từ chối của mình.
2. Soạn bài, có thể kèm tệp đính kèm và bình chọn.
3. Lưu nháp.
4. Gửi.
5. Hệ thống kiểm tra, rồi đăng ngay hoặc quét qua M13.
6. Kết quả là Đã đăng, Chờ duyệt (hàng chờ Mod hệ thống) hoặc Bị từ chối kèm nhóm vi phạm. Với bài Bị từ chối, tác giả sửa và gửi lại, hoặc khiếu nại qua M09.

**Truy vết.**
- **SC:** SC-M03-001 toàn bộ; SC-M03-004 M1–M4, E1–E17, E26, E27, E30, E31.
- **US:** UC-M03-020 (gồm UC-M03-001/002/003/004/005), AUT-M03-001.
- **FR:** FR-M03-01…05; FR-M13-01/02; FR-M08-09; FR-M07-02.21–.23.

**Nguồn và trạng thái:** [M03-00 §2](../M03_common/M03-00-common-detail.md#2-nguồn-phiên-bản-và-trạng-thái). FR đã chốt; US Chờ duyệt; SC Đang soạn; ARCH v0.4 chờ duyệt triển khai.

**Liên kết:** [Chi tiết dùng chung](../M03_common/M03-00-common-detail.md) · [Detail triển khai](M03-01-standalone-post-detail.md) · [Report](M03-01-standalone-post.md)

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

Đi theo SC-M03-001 rồi SC-M03-004. Bước 1–6 dùng chung, xem [M03-00 §4.1](../M03_common/M03-00-common-detail.md#41-thứ-tự-màn-hình-và-lớp-biên-logic).

1. **SC-M03-001 M1–M6:** `EditorBoundary` dùng lại cho cả soạn, lưu và gửi. Tệp đính kèm đi qua `AttachmentBoundary`, bình chọn qua `PollBoundary`. Không có `GroupOptionBoundary`.
2. **SC-M03-004 M1:** tác giả bấm Gửi trên cùng `EditorBoundary`. Bài mới hoặc còn thay đổi chưa lưu thì lưu trước.
3. **SC-M03-004 M2–M4, E8–E11, E14–E16, E31:** server trả Đã đăng hoặc Chờ duyệt. Client chuyển sang SCR-M03-02 (`/p/{id}`, trạng thái pending nếu đang chờ). SCR-M03-02 thuộc luồng đọc bài nên không phân tích lại ở đây.
4. **E12, E17:** AI tự từ chối. `ModerationResultBoundary` hiện ngay trên SCR-M03-01.
5. **E13, E26:** sửa rồi gửi lại. Lưu bản sửa của bài Bị từ chối là SC-M03-011 E7. Sau đó quay lại bước 2.
6. **E27:** khiếu nại. Chuyển sang SCR-M09-01, ra khỏi biến thể này.
7. **E30 (Guest):** bị chặn ở route `/write`, không tới được màn hình nào.

### 1.2 Thành phần nhập, xuất và gửi

Phần soạn, tệp, poll và lưu nháp dùng chung, xem [M03-00 §4.2](../M03_common/M03-00-common-detail.md#42-thành-phần-nhập-xuất-và-gửi). Bảng dưới chỉ liệt kê phần gửi và kết quả của biến thể này.

| SC ID và bước, nguồn US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-004 M1, FR-M03-04.01 | EditorBoundary | Nút Gửi | `sub` | Gọi A05 nếu còn thay đổi chưa lưu, rồi A06. |
| SC-004 M2–M3, E14–E17 | EditorBoundary | Trạng thái «Đang kiểm duyệt» | `out` | Hiện trong lúc chờ A06–A09, có thể tới khoảng 12 giây (C3). |
| SC-004 E1–E7 | EditorBoundary | Lỗi theo ô (`title`, `content`, `topicIds`) và lỗi chung | `out` | Từ A06 khi bị từ chối trước khi ghi. |
| SC-004 E3 | EditorBoundary | Trạng thái `warned` | `out` | `POSTING_RESTRICTED`: khóa Lưu nháp mới và Gửi. |
| SC-004 E12, E17, FR-M03-05.12 | ModerationResultBoundary | Trạng thái Bị từ chối, nhóm vi phạm (ví dụ Quấy rối) | `out` | Lấy từ kết quả A08. |
| SC-004 E13, E26 | ModerationResultBoundary | Sửa và gửi lại | `sub` | Giữ trình soạn để sửa, rồi gửi lại (A05 rồi A06). |
| SC-004 E27, BR-M03-46 | ModerationResultBoundary | Khiếu nại | `sub` | A11, điều hướng sang M09. |

### 1.3 Thao tác và owner

A01–A05, A07, A10, A11 giữ nguyên như [M03-00 §4.3](../M03_common/M03-00-common-detail.md#43-thao-tác-và-owner). Phần riêng của biến thể:

| Mã và tên logic | Kích hoạt | Input và nguồn | Output hoặc thay đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A06a `decideStandaloneRoute` | Trong A06, khi `groupId` rỗng | Vai trò người gửi (M01), công tắc AI tổng và Moderation (M10) | Có ba tuyến. ADMIN hoặc AI tắt: đăng ngay `PUBLISH_NOW` (E8–E10, E31). Còn lại: Chờ duyệt và quét `SCAN` (M2). | `Post` chuyển trạng thái. Use case gửi đọc vai trò và công tắc vì `Post` không có dữ liệu này. |
| A08a `applyStandaloneScan` | Có kết quả quét | Vé quét, `ModerationResult` | CLEAN: Đã đăng (M4, E14). SUSPICIOUS: Chờ duyệt trong hàng chờ hệ thống (E11, E16). HIGH: Bị từ chối kèm nhóm vi phạm (E12, E17). FAILED hoặc AI_OFF: hàng chờ hệ thống (E15, GA-02). | `Post` giữ trạng thái và cờ hàng chờ. Use case quét chọn tuyến. |
| A09a `recordStandaloneEffects` | Kết quả A06a hoặc A08a | Dữ kiện xuất bản hoặc tự từ chối | Đã đăng: `POST_PUBLISHED`; lần đầu công khai thì thêm thông báo cho người theo dõi và người được nhắc. Bị từ chối: M08 tự cảnh cáo, rồi M07 gửi một `POST_REJECTED` gộp (DEC-198). Hàng chờ hệ thống: không có thông báo (nguồn không nêu). | Workflow điều phối. M07 và M08 ghi bản ghi của mình. |

### 1.4 Biểu đồ lớp logic

Biến thể dùng biểu đồ phân tích chuẩn ở [M03-00 §4.4](../M03_common/M03-00-common-detail.md#44-biểu-đồ-lớp-phân-tích-chuẩn-cho-hai-biến-thể), bỏ `GroupOptionBoundary`. Quan hệ thực thể của bài ngoài nhóm:
- `Post "1" o-- "0..1" Poll`, và `Poll "1" *-- "2..10" PollOption`;
- `Post "1" o-- "0..13" PostAttachment`;
- `User "1" -- "0..*" Post` (vai trò tác giả);
- `Group` luôn rỗng.

[![Biểu đồ lớp phân tích dùng chung M03](../M03_common/diagrams/M03-00-analysis-classes.svg)](../M03_common/diagrams/M03-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

SCR-M03-01 theo [M03-00 §5.1](../M03_common/M03-00-common-detail.md#51-bố-cục-màn-hình-scr-m03-01), không hiện khối nhóm. Kết quả Bị từ chối hiện `ModerationOutcomeAlert` phía trên trình soạn, gồm:
- tông `danger`;
- nhãn «Bị từ chối»;
- nhóm vi phạm dịch theo `enums.ViolationCategory.*`;
- nút «Sửa và gửi lại» và liên kết «Khiếu nại».

Kết quả Đã đăng và Chờ duyệt rời trình soạn.

### 2.2 Lớp client và thuộc tính

Lớp, thuộc tính tường minh và ẩn dùng chung ở [M03-00 §5.2](../M03_common/M03-00-common-detail.md#52-lớp-client-và-thuộc-tính-tường-minh). Biến thể này:
- không dùng `GroupPostOptions`, `group`, `GroupApi`;
- luôn có `groupId = null` và `anonymous = false`.

| Lớp biên và trang | Thành phần, kiểu | Bind và điều kiện | Sự kiện, callback và đích |
|---|---|---|---|
| `PostEditorPage` | `Button subSubmit` | Khóa khi `pending != null`, `restricted`, hoặc `outcome?.publishState === 'PENDING'` | `submit()`: `saveDraft()` nếu `postId == null \|\| dirty`, rồi `submitPost(postId)` |
| `ModerationOutcomeAlert` | `outViolationCategory: string`, `Link subAppeal`, `Button subEditResubmit` | `outcome.publishState === 'REJECTED' && outcome.violationCategory != null` | `onEdit()` đóng cảnh báo. Liên kết khiếu nại tới `/appeals/new?ref=…` (M09 chốt định dạng). |

| Owner | Thuộc tính ẩn, kiểu | Khởi tạo, nguồn | Cập nhật / reset | Nơi dùng |
|---|---|---|---|---|
| `PostEditorPage` | `outcome: SubmitPostResponse \| null` | `null` | Gán từ 200 của lệnh gửi. Xóa khi `onEdit()` hoặc khi sửa nội dung. | Dựng `ModerationOutcomeAlert`, quyết định điều hướng |

### 2.3 Lớp server, phương thức và truy cập dữ liệu

| Module, package, tầng | Lớp hoặc hợp đồng → triển khai | Trách nhiệm |
|---|---|---|
| workflow · `vn.ishare.workflow.controller` | `ContentWorkflowController` | `POST /api/v1/posts/{id}/submit` → `SubmitPostResponse` |
| workflow · `vn.ishare.workflow.service.interfaces` / `impl` | `ContentWorkflowService` → `ContentWorkflowServiceImpl` | Giao dịch 1 bằng `TransactionTemplate` (gửi và hiệu ứng nếu đăng ngay). Sau commit quét. Giao dịch 2 (áp kết quả, M08, M07). Sau commit gọi M13 embedding. |
| post · `vn.ishare.post.service.interfaces` / `impl` | `PostService` → `PostServiceImpl` | `submit`: kiểm chung và chọn tuyến ngoài nhóm |
| post | `PostScanService` → `PostScanServiceImpl` | `prepare`, `scan`, `applyNewSubmissionResult` (tuyến ngoài nhóm), `findStalledScans` |
| post · repository / entity | `PostRepository`; `Post`, `Poll`, `PollOption`, `PostAttachment`, `StagedUpload` | Như [M03-00 §5.5](../M03_common/M03-00-common-detail.md#55-hợp-đồng-hàm-dùng-chung) |
| ai | `AiService` | `scan(ModerationInput, AiSubject)` (C4) |
| administration | `AiFindingsService` | `applyPostScan(PostScanFinding)` (C2) |
| notification | `NotificationService` | `notify`, `notifyFollowersOfNewPost` *(đề xuất)* |
| user, common, topic | `UserQueryService`, `FeatureSwitchService`, `ClassificationService` | Hạn chế cảnh cáo và vai trò, công tắc, kiểm 1–3 Topic |

| Thao tác | Lớp khai báo và hàm | Input có kiểu, nguồn | Output có kiểu, ý nghĩa | Mục đích, caller, lỗi và ghi |
|---|---|---|---|---|
| A06 | `ContentWorkflowService.submitPost(long actorId, long postId)` | Từ `ContentWorkflowController.submit(Jwt, long id)` | `SubmitOutcome(postId, publishState, reviewQueue, scan, scanScore, violationCategory, publishedAt)` | Không `@Transactional`. Lỗi kiểm tra ném lên controller, không ghi gì. |
| A06, A06a | `PostService.submit(long actorId, long postId)` | Workflow, trong giao dịch 1 | `SubmitDecision(postId, authorId, groupId = null, anonymous = false, route, submittedAt, firstPublication)` | Kiểm chung ([M03-00 §7.4](../M03_common/M03-00-common-detail.md#74-server-phần-chung-của-lệnh-gửi-và-quét)), rồi chọn tuyến: ADMIN gọi `post.publish(null, now)`; AI tắt gọi `post.publish(null, now)`; còn lại gọi `post.startScan(now)`. Sau đó `postRepository.save(post)`. |
| A06 | `PostRepository.findByIdForUpdate(long id)` | `postId` | `Optional<Post>` có khóa ghi | Chặn hai lệnh gửi đồng thời: lệnh thứ hai thấy PENDING nên nhận `POST_NOT_SUBMITTABLE`. |
| A06a | `UserQueryService.getRestriction(long)`, `findSummary(long)`; `FeatureSwitchService.isAiOn(ConfigSwitchName.AI_MODERATION)` | `actorId` | `UserRestriction`, `Optional<UserSummary>`, `boolean` | Lấy `canCreatePost()`, `role()` và hai công tắc AI. |
| A06 | `ClassificationService.getClassification(long)`, `assignToPost(long, Set<Long>, List<String>, true)` | `postId` | `PostClassification`, `void` | Kiểm 1–3 Topic còn hiệu lực (E6). Lỗi rollback. |
| A07 | `PostScanService.prepare(long)` → `scan(ScanTicket)` → `AiService.scan(ModerationInput, AiSubject)` | `postId` | `Optional<ScanTicket>`, `ModerationResult` | Gửi tiêu đề, chữ thuần, lựa chọn poll và URL ảnh. Không gửi tài liệu. |
| A08a | `PostScanService.applyNewSubmissionResult(ScanTicket, ModerationResult)` | Vé quét, kết quả | `ScanApplication(postId, effect, publishState, score, category, firstPublication, authorId, groupId, anonymous)` | Áp GA-01. CLEAN gọi `post.publish(score, now)`. SUSPICIOUS, FAILED hoặc AI_OFF gọi `post.queueForSystemReview(score)`. HIGH gọi `post.rejectByAi(score, category, now)`. Sau đó `save`. |
| A09a | `AiFindingsService.applyPostScan(PostScanFinding(postId, authorId, score, category))` | Từ `ScanApplication` khi bài bị tự từ chối | `AiFindingResult(Long warningId, boolean caseItemCreated)` | M08 sở hữu: tự cảnh cáo, hoặc tạo mục vụ khi tác giả là Mod, hoặc tạo yêu cầu ban khi HEAVY. |
| A09a | `NotificationService.notify(authorId, POST_REJECTED, NotificationRefs.ofPost(postId).withViolation(category).withWarning(warningId))` | — | `void` | Một thông báo gộp (DEC-198), kèm đường dẫn khiếu nại (FR-M07-02.13) |
| A09a | `NotificationService.notify(authorId, POST_PUBLISHED, refs)`; `notifyFollowersOfNewPost(NewPostFacts)`; với mỗi người được nhắc mà `PostQueryService.canView(postId, uid)` thì `notify(uid, MENTION, refs)` | Khi đã đăng. Hai lời gọi sau chỉ khi lần đầu công khai. | `void` | FR-M07-02.21, RULE-M03-005 |
| A09a | `PostEmbeddingService.generateFor(long postId)` | Sau commit, khi đã đăng | `void` | Lỗi thì giữ `needs_embedding` cho `EmbeddingRetryJob`. |

Mã lỗi của biến thể: `POST_NOT_FOUND` 404, `POST_NOT_SUBMITTABLE` 409, `POSTING_RESTRICTED` 403, `VALIDATION_FAILED` 400 ([M03-00 §6.3](../M03_common/M03-00-common-detail.md#63-gửi--post-postsidsubmit)). Bài bị AI từ chối là chuyển trạng thái đã commit, trả 200.

### 2.4 Thực thể và biểu đồ kết quả

| Entity | Trường tham gia | Phương thức và gán |
|---|---|---|
| `Post` (DB `posts`) | `id`, `authorId`, `groupId = null`, `title`, `content`, `gradeLevel`, `publishState`, `modState`, `lockLevel`, `createdAt`, `updatedAt`, `publishedAt`, `scanScore`, `violationCategory`, `rejectedAt`, `isInReviewQueue`, `isAwaitingGroupReview = false`, `needsEmbedding`, `poll`, `attachments` | `startScan(now)`: `publishState = PENDING`, `isInReviewQueue = false`, `scanScore = null`, `updatedAt = now`. `publish(score, now)`: `PUBLISHED`; `scanScore = score`; `publishedAt = publishedAt ?? now`; `isInReviewQueue = false`; `needsEmbedding = true`; trả về `publishedAt` trước đó có rỗng không. `queueForSystemReview(score)`: giữ PENDING, `isInReviewQueue = true`, `scanScore = score`. `rejectByAi(score, category, now)`: `REJECTED`, `scanScore`, `violationCategory`, `rejectedAt = now`. `isAwaitingScan()` = PENDING và cả hai cờ hàng chờ `false`. |
| `Poll`, `PollOption`, `PostAttachment`, `StagedUpload` | Như [M03-00 §5.5](../M03_common/M03-00-common-detail.md#55-hợp-đồng-hàm-dùng-chung) | Không đổi khi gửi |

Giả định đã ghi: GA-01 (chặn kết quả cũ bằng `updated_at`), GA-02 (AI_OFF xử lý như lỗi), GA-06 (đếm từ). Không có SC GAP ID cho phạm vi này (bảng GAP của SC-M03 rỗng).

**Biểu đồ:**
- [Lớp client chuẩn](../M03_common/M03-00-common-detail.md#53-biểu-đồ-lớp-client-chuẩn-dùng-cho-hai-biến-thể)
- [Lớp server hợp nhất của biến thể](M03-01-standalone-post-detail.md#3-biểu-đồ-lớp-server)
- [Tuần tự gửi](M03-01-standalone-post-detail.md#41-server--gửi-bài)
- [Tuần tự quét và áp kết quả](M03-01-standalone-post-detail.md#42-server--quét-và-áp-kết-quả)
