<!-- [Vietnamese Doc] Tài liệu chi tiết giai đoạn dùng chung cho tính năng M03 — Tạo và đăng bài viết. -->

# M03-00 — Chi tiết dùng chung: Tạo, soạn thảo, gợi ý chủ đề, tải tệp tạm và quét AI bất đồng bộ

## 1. Danh mục biến thể và nguồn cơ sở

Tính năng **M03 — Tạo và đăng bài viết** (`M03-create-and-publish-post`) bao phủ hành trình từ lúc người dùng mở trình soạn bài (`SCR-M03-01`), đính kèm tệp, cấu hình bình chọn (poll), yêu cầu gợi ý Chủ đề bằng AI, lưu nháp, gửi bài (hoặc gửi lại bài bị từ chối), sửa bài đã gửi, cho tới khi bài viết đạt trạng thái kết thúc trên trang chi tiết (`SCR-M03-02`) sau khi hoàn tất bước quét nội dung AI (`PostScanJob`) và đẩy SSE `post.scan-completed`.

Hai biến thể được tách riêng vì khác biệt rõ về cổng kiểm cờ tính năng (`GROUP_ENABLED`), chính sách quyền đảo chiều (`GroupPostPolicy`), tùy chọn đăng ẩn danh (`isAnonymous`), ma trận đích xuất bản sau quét (hàng chờ nhóm vs hàng chờ Mod hệ thống vs đăng thẳng) và tập người nhận thông báo (`FOLLOWED_USER_NEW_POST`):

| Luồng biến thể | Tác nhân, điểm vào và kết quả | Khác biệt thiết kế | Phạm vi SC / US | Chi tiết và báo cáo |
|---|---|---|---|---|
| **M03_non-group-post** — Tạo, gửi và sửa bài viết ngoài nhóm | `ACT-002` (User), `ACT-003` (Mod/Admin), hỗ trợ `ACT-006` (OpenAI). Vào từ `AppHeader` (`/write`) hoặc `SCR-M02-01` / `SCR-M03-02` (`/p/:id/edit`). Kết quả: lưu `DRAFT`, gửi `PENDING` → `PUBLISHED` / hàng chờ Mod hệ thống (`isInReviewQueue = true`) / `REJECTED` (AI), hoặc sửa bài đã gửi ghi `PostRevision` và đặt `rescan_requested_at`. | Không gọi `FeatureSwitchService.requireOn(GROUP_ENABLED)`; không gọi `GroupPostPolicy`; cấm `isAnonymous = true` (`FR-M11-12.09`); Admin miễn quét đăng ngay (`BR-M03-51`); điểm `[0.5, 0.9)` hoặc lỗi sau retry luôn vào hàng chờ Mod hệ thống; gửi `FOLLOWED_USER_NEW_POST` cho follower đủ điều kiện (`DEC-215`). | `SC-M03-001`, `SC-M03-004` (M1–M4, E1–E17, E26–E27, E30–E31), `SC-M03-011` (M1–M6, E1–E21); `UC-M03-001..005`, `UC-M03-011`. | [Phân tích & thiết kế tĩnh](../M03_non-group-post/analysis-design.md) · [Chi tiết](../M03_non-group-post/detail.md) · [Báo cáo](../M03_non-group-post/report.md) |
| **M03_group-post** — Tạo, gửi và sửa bài viết trong nhóm (Public/Private) | `ACT-002` / `ACT-003` (là thành viên / Group Mod / Owner nhóm), hỗ trợ `ACT-006` (OpenAI). Vào từ `SCR-M11-03` ("Đăng bài trong nhóm" → `/write?group={id}`) hoặc `/p/:id/edit` (bài có `groupId`). Kết quả: lưu `DRAFT` gắn nhóm (tùy chọn `isAnonymous`), gửi qua `GroupPostPolicy` và ma trận M11 (`PUBLISHED` / `isAwaitingGroupReview = true` / `isInReviewQueue = true` riêng cho Owner nghi ngờ hoặc lỗi AI / `REJECTED`). | Kiểm cờ `GROUP_ENABLED` tại controller (ngoại lệ ADMIN, `FR-M11-17`); gọi SPI `GroupPostPolicy.evaluate` / `canEditOwnContent` (`group` cài đặt cho `post`); hỗ trợ `isAnonymous` khi `group.isAnonymousOn = true`; bài của Admin không phải Owner vẫn đi qua công tắc `isPreApprovalOn` của nhóm (`FR-M11-12.06`); bài Private không ra feed chính và không gửi `FOLLOWED_USER_NEW_POST` cho người ngoài nhóm; bài ẩn danh không gửi `FOLLOWED_USER_NEW_POST`. | `SC-M03-004` (E18–E25, E28–E29, E32–E33), `SC-M03-001` & `SC-M03-011` trong ngữ cảnh nhóm; `FR-M11-12`, `FR-M11-10.08/09`, `FR-M11-16`, `FR-M11-17`; `UC-M03-001..005`, `UC-M03-011`. | [Phân tích & thiết kế tĩnh](../M03_group-post/analysis-design.md) · [Chi tiết](../M03_group-post/detail.md) · [Báo cáo](../M03_group-post/report.md) |

### Bảng nguồn cơ sở và trạng thái phê duyệt

| Tài liệu nguồn | Đường dẫn | Phiên bản / Ngày | Trạng thái | Ghi chú áp dụng |
|---|---|---|---|---|
| FR-M03 | `docs/specs/fr/FR-M03.md` | 1.10 · 2026-10-24 | **Đã chốt** | Nguồn chuẩn cho vòng đời bài, tệp, poll, gửi, quét, sửa, cảnh cáo (`FR-M03-01..05, 11`, `BR-M03-01..51`). |
| FR-M05 | `docs/specs/fr/FR-M05.md` | 1.7 · 2026-10-24 | **Đã chốt** | Quy tắc Topic (1–3 khi gửi/sửa, 0–3 khi nháp), AI gợi ý Topic (`FR-M05-02`), Tag (≤ 5, ≤ 30 ký tự, Tag bị vô hiệu hóa hiện chữ thường `FR-M05-03.09`). |
| FR-M11 | `docs/specs/fr/FR-M11.md` | 1.3 · 2026-10-24 | **Đã chốt** | Ma trận đăng bài nhóm (`FR-M11-12`), ẩn danh (`BR-M11-16/17`), nhóm khóa/ẩn (`FR-M11-16`), cờ Group (`FR-M11-17`). |
| US-M03 | `docs/specs/us/US-M03.md` | 2.3 · 2026-11-24 | **Chờ duyệt** | Hợp đồng UC-M03-001..005, UC-M03-011; giữ nguyên trạng thái chờ duyệt. |
| SC-M03 | `docs/specs/scenarios/M03/SC-M03.md` | v1.5 · 2026-11-29 | **Đang soạn** | Kịch bản `SC-M03-001`, `SC-M03-004`, `SC-M03-011` và các `NOTE-M03-01..05`. |
| ARCH-001 | `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 · 2026-12-05 | **Bản thiết kế v0.5 — chờ duyệt triển khai** | Phân tầng §5.1–5.7, `ai` §5.9, `topic` §5.10, `post` §5.11, `group` §5.12, `workflow` §5.19, Jobs §5.20, HTTP & upload tạm §6.8, SSE §6.9, Frontend §7.5, luồng đăng bài §8.2. |
| Downstream Changes v0.5 | `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | 2026-12-05 | **Danh mục chờ cập nhật** | Liệt kê cột mới `posts.rescan_requested_at`, `posts.inactive_tag_text`, `topic_suggestions.content_hash`, bảng mới `post_attachment_uploads`. |
| CD-M03 / DB-M03 | `.agents/.claude/system_analysis/output/data-model/{cd,db}/{CD,DB}-M03.md` | 1.0 · 2026-11-20/22 | **Đã chốt** (chưa gồm delta v0.5) | Lưu ý bảng đầu `CD-M03` ghi nhầm "Bản nháp 0.1" trong khi front matter là `1.0 / Đã chốt` (`downstream-changes.md` §2). |
| CD-M05 / DB-M05 | `.agents/.claude/system_analysis/output/data-model/{cd,db}/{CD,DB}-M05.md` | 1.0 · 2026-11-20/22 | **Đã chốt** (chưa gồm `content_hash`) | Quan hệ `R-M05-01..11`. |
| CD-M11 / DB-M11 | `.agents/.claude/system_analysis/output/data-model/{cd,db}/{CD,DB}-M11.md` | 1.0 · 2026-11-20/22 | **Đã chốt** | Quan hệ `R-M11-01..09`. |
| CD-M13 | `.agents/.claude/system_analysis/output/data-model/cd/CD-M13.md` | 1.0 · 2026-11-20 | **Đã chốt** | `AiDecisionLog`, `ScoreBand`, `AiCallType`, `R-M13-01`. |
| UI Handoff | `docs/specs/design/{screen-inventory.md,DESIGN.md,handoff/routes.md,handoff/UI-KIT.md}` | 1.1–1.3 · 2026-12-05 | **Đã chốt** | Đối chiếu trực tiếp artboard `SCR-M03-01--*.dc.html`, `SCR-M03-02--*.dc.html`, `SCR-M11-03--*.dc.html`. |
| Mã nguồn FE nền | `source/frontend/src/shared/{api.ts,auth.ts,sse.ts}`, `features/post/routes.tsx` | Hiện hành trong repo | **Skeleton mã nguồn** | Lưu ý `sse.ts` chưa có `'post.scan-completed'` trong union `SseEventName` (phụ thuộc chờ cập nhật). |

---

## 2. Các giai đoạn và hợp đồng dùng chung

Cả hai biến thể (ngoài nhóm và trong nhóm) dùng chung **4 giai đoạn kỹ thuật cốt lõi** sau đây. Mỗi biến thể chỉ bổ sung kiểm soát ngữ cảnh nhóm (`GROUP_ENABLED`, `GroupPostPolicy`, `isAnonymous`) và ma trận đích xuất bản tương ứng.

### Giai đoạn S1 — Khởi mở trình soạn, kiểm tra độ dài trực tiếp và tải tệp đính kèm tạm (`POST /api/v1/attachments`)

**Truy vết phân tích (SC → màn hình → control → thao tác):**

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control đầu vào, đầu ra hoặc gửi (`in` / `out` / `sub`) | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M03-001` M1–M2, `E5.1–E5.2`, `SC-M03-011` M1–M2: Mở trình soạn bài mới hoặc nạp lại bài Nháp / Bị từ chối / Đã đăng / Tự ẩn để sửa | `SCR-M03-01` (`PostEditorPage`) | `out`: tiêu đề trang ("Viết bài"/"Sửa bài"), `StatusLabel` trạng thái bài, mốc lưu nháp, danh mục Topic (`TopicPicker`), gợi ý Tag (`TagField`), danh sách Lớp/Khối (`Select`), nội dung bài cũ (nếu sửa), banner cảnh cáo `InlineAlert` (nếu `MEDIUM`/`HEAVY`), nút "Gợi ý chủ đề" (ẩn khi AI tắt). | `C01 loadEditorBootstrap(postId?, groupId?)`: đọc `GET /config/public`, `GET /topics`, `GET /me/warning-status`, và `GET /posts/{id}` (nếu sửa) + `GET /groups/{groupId}` (nếu bài nhóm). Chủ sở hữu: `PostQueryService` / `TopicCatalogService` / `FeatureSwitchService`. |
| `SC-M03-001` M3–M4, `E6.1–E6.2`, `SC-M03-011` M3, `E5.1–E5.2`: Nhập tiêu đề (≤ 150 ký tự), nội dung Tiptap + LaTeX mã thô (≤ 6.000 từ), cảnh báo ngay kèm `N/150` hoặc `M/6.000` | `SCR-M03-01` (`PostEditor`) | `in/out`: `TextField` tiêu đề + bộ đếm ký tự, vùng soạn Tiptap + `EditorToolbar` (BR-M03-03) + xem trước KaTeX + bộ đếm từ; `out`: lỗi tại chỗ `is-field__err` khi vượt ngưỡng, giữ nguyên chữ đang soạn (`FR-M03-01.16/17`). | Xử lý cục bộ ở FE (không gọi API khi gõ), BE kiểm lại cùng quy tắc trong `PostService` qua `ContentDocument.plainText(content)` (`BR-M03-42`). |
| `SC-M03-001` E7–E13, `SC-M03-011` E10–E16: Thêm ảnh (JPEG/PNG/WebP ≤ 5 MB, tối đa 10) hoặc tài liệu (PDF/DOCX/XLSX/PPTX ≤ 20 MB, tối đa 3) và bỏ tệp | `SCR-M03-01` (`AttachmentUploader` — `FileDrop`, `Attachment`) | `in`: chọn/kéo tệp (`FileDrop`); `sub`: tự tải ngay từng tệp qua `POST /api/v1/attachments`; `out`: danh sách `Attachment` dưới nội dung kèm thanh tiến độ, nút Gỡ, lỗi từng tệp nếu vi phạm loại/dung lượng/hạn mức. | `C02 uploadTempAttachment(userId, file)`: kiểm loại MIME/extension, dung lượng (≤ 5 MB ảnh, ≤ 20 MB tài liệu), tải lên Cloudinary và lưu bản ghi tạm `post_attachment_uploads` (`used_at = null`). Trả `UploadView { uploadId, url, fileName, fileSize, kind, format }`. Chủ sở hữu: `AttachmentService` (`post`). |

**Truy vết thiết kế tĩnh FE cho Giai đoạn S1:**

| Control & trạng thái UI handoff | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn (kiểu, chủ sở hữu, nguồn, reset) | Request hoặc hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Khởi nạp trình soạn (`default`, `rejected`, `rejected-ai`, `warned`, `anonymous`) | `PostEditorPage` `useEffect` / React Query `useQuery` | Hiển thị: `title`, `contentJson`, `gradeLevel`, `selectedTopicIds`, `tags`, `attachments`, `poll`, `warningBanner`. Ẩn: `postId: number \| null` (từ route `:id` hoặc phản hồi `POST /posts`), `groupId: number \| null` (từ `?group=` hoặc `post.groupId`), `publishState: PublishState` (mặc định `'DRAFT'`), `isDirty: boolean` (reset `false` sau lưu), `aiTopicEnabled: boolean` (từ `GET /config/public`). | `GET /config/public`, `GET /topics`, `GET /me/warning-status`, tùy chọn `GET /posts/{id}` và `GET /groups/{groupId}`. | Render form đúng trạng thái; nếu `GET /posts/{id}` trả `404` / `403` → `ErrorState` (`SCR-SHARED-04`). |
| Chọn/kéo tệp (`default`, `validation-attach-tag`) | `AttachmentUploader` (`FileDrop.onFilesSelected`, `Attachment.onRemove`) | Hiển thị: `items: AttachmentItem[]` (gồm tệp đã gắn `attachmentId` và tệp tạm `uploadId` kèm trạng thái `uploading \| ready \| error`). Ẩn: `keepAttachmentIds: number[]` (từ `post.attachments`, giảm khi bấm Gỡ), `addedUploadIds: number[]` (tăng sau `POST /attachments`, giảm khi Gỡ), `imageCount: number`, `docCount: number` (dẫn xuất từ `items` hợp lệ). | Kiểm trước tại FE: số lượng ảnh (< 10) / tài liệu (< 3) độc lập và `checkUpload(file, ['image','document'])` (`shared/api.ts`). Đạt thì gọi `apiUpload<UploadView>('/attachments', file, ['image','document'])` — mỗi request một tệp (`ARCH-001 §6.8`). | `201`: thêm phần tử `ready` với `uploadId`, hiện xem trước ảnh hoặc dòng tài liệu. Lỗi FE hoặc `400 VALIDATION_FAILED` / `413 FILE_TOO_LARGE`: hiện lỗi ngay tại `FileDrop`, không thêm vào `addedUploadIds`, bài soạn giữ nguyên. |

**Truy vết thiết kế tĩnh BE cho Giai đoạn S1:**

| Thao tác | Package, lớp và phương thức | Đầu vào & đầu ra có kiểu | Truy vấn repository, thao tác entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `C02` Tải tệp tạm | `vn.ishare.post.controller.AttachmentController.uploadTemp(MultipartFile)` → `vn.ishare.post.service.impl.AttachmentServiceImpl.uploadTemp(long userId, MultipartFile file)` | In: `userId: long`, `file: MultipartFile`. Out: `UploadView(long uploadId, String url, String fileName, int fileSize, AttachmentKind kind, FileFormat format)` (`201 Created`). | Kiểm MIME + magic header + kích thước (ảnh ≤ 5 MB, tài liệu ≤ 20 MB); gọi `CloudinaryFileStorage.upload(file, policy)` **ngoài giao dịch DB** (tránh giữ kết nối DB khi upload mạng), rồi lưu `PostAttachmentUpload.create(userId, stored.publicId(), stored.url(), ...)` qua `PostAttachmentUploadRepository.save(entity)`. | Upload Cloudinary lỗi → trả `502`/`500`, không ghi DB. Nếu lưu DB lỗi sau khi upload Cloudinary → best-effort gọi `CloudinaryFileStorage.delete(publicId)` để tránh rác; tệp tạm chưa gắn bài quá 24 giờ được `AttachmentUploadCleanupJob` dọn định kỳ mỗi giờ (`ARCH-001 §5.20`). |

---

### Giai đoạn S2 — Gợi ý Chủ đề bằng AI (`POST /api/v1/posts/{id}/topic-suggestions`) và quản lý trạng thái lỗi thời

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control (`in` / `out` / `sub`) | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `FR-M05-02.01..20`, `SCR-M03-01` (`topic-suggested`, `topic-too-short`, `topic-stale`, `topic-rate-limited`, `error`): Bấm "Gợi ý chủ đề" / "Gợi ý lại" | `SCR-M03-01` (`TopicPicker`) | `sub`: nút "Gợi ý chủ đề" / "Gợi ý lại" (ẩn khi `AI_ENABLED` hoặc `AI_TOPIC_SUGGESTION` tắt); `out`: tối đa 3 `TopicChip` biến thể gợi ý đã chọn sẵn, cảnh báo nhẹ khi chữ đổi (`topic-stale`), thông báo lỗi không chặn khi `< 20` từ / quá 10 lần/60s / AI lỗi. | `C03 suggestTopicsForPost(postId, authorId, title, contentText)`: kiểm AI bật, kiểm tác giả, kiểm rate limit 10 lần/60s (`InMemoryRateLimiter`), kiểm tổng từ `title + contentText >= 20`, lấy danh mục Topic đang hoạt động, gọi `AiService.suggestTopics`, lọc tên thuộc danh mục, lưu `TopicSuggestion(contentHash, VALID)` + `SuggestedTopic(1..3)`. Chủ sở hữu: `TopicSuggestionService` (`topic`). |

**Truy vết FE & BE cho Giai đoạn S2:**

| Control & trạng thái | Component & sự kiện | Trạng thái hiển thị & ẩn | Request / hành động BE | Kết quả & hành vi lỗi |
|---|---|---|---|---|
| Nút "Gợi ý chủ đề" / "Gợi ý lại" (`topic-suggested`, `topic-too-short`, `topic-stale`, `topic-rate-limited`, `error`) | `TopicPicker.onRequestSuggest` | Hiển thị: `suggestedTopicIds: number[]`, `suggestStatus: 'idle' \| 'loading' \| 'suggested' \| 'stale' \| 'error'`, `suggestMessage: string \| null`. Ẩn: `lastSuggestedContentHash: string \| null` (SHA-256 của `title + "\n" + plainText` tại lần gợi ý thành công; khi `title` hoặc `plainText` đổi và khác hash này → FE tự chuyển `suggestStatus = 'stale'`, hiện cảnh báo nhẹ + nút "Gợi ý lại", không chặn gửi bài — `BR-M05-15`). | Nếu `postId == null` (bài mới chưa từng lưu nháp): FE gọi `POST /api/v1/posts` (tạo nháp trước — xem mục Xung đột SC–ARCH #4) để lấy `postId`, rồi gọi `POST /api/v1/posts/{postId}/topic-suggestions { title, contentText }`. BE: `PostController.suggestTopics` → kiểm quyền sở hữu bài (và `GROUP_ENABLED` nếu bài nhóm) → `TopicSuggestionService.suggestForPost(postId, authorId, title, contentText)` → `AiService.suggestTopics(...)` (ngoài TX, timeout 10s + 1 retry sau 2s) → trong TX lưu `TopicSuggestion(contentHash, VALID)` + `SuggestedTopic` và đánh dấu các gợi ý cũ của bài là `OUTDATED`. | `200`: chọn sẵn các Topic hợp lệ trả về (tác giả bỏ/thêm tự do). `400 CONTENT_TOO_SHORT`: báo cần ≥ 20 từ (`topic-too-short`). `429 RATE_LIMITED`: báo quá 10 lần/phút (`topic-rate-limited`). `503 AI_UNAVAILABLE` / rỗng sau lọc danh mục: báo không chặn "Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công", không tự chọn Topic nào (`FR-M05-02.07/08`). |

---

### Giai đoạn S3 — Cấu hình Bình chọn (`PollEditor`), Lưu nháp (`POST /api/v1/posts`) và Lưu chỉnh sửa (`PUT /api/v1/posts/{id}`)

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control (`in` / `out` / `sub`) | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M03-001` E15–E22: Thêm, sửa hoặc bỏ poll trong bài Nháp | `SCR-M03-01` (`PollEditor`, `mode='draft'`) | `sub`: nút "Thêm bình chọn" / "Bỏ bình chọn" / "Thêm lựa chọn"; `in`: danh sách 2–10 nhãn lựa chọn (`TextField`), chọn một/nhiều (`Checkbox`/`Radio`, mặc định chọn nhiều), hiện kết quả trước khi vote (`Checkbox`, mặc định tắt), hạn kết thúc bắt buộc (`DateTimeField` ≥ hiện tại). | Xử lý trạng thái nháp tại FE và kiểm chứng + lưu đồng bộ cùng bài qua `PollService.syncDraftPoll(postId, pollDraft)` khi lưu nháp (`POST /posts` hoặc `PUT /posts/{id}` lúc `DRAFT`). Sau khi bài đã gửi (`publishState != DRAFT`): từ chối mọi thay đổi `poll` qua `PUT /posts/{id}` (`FR-M03-03.11`). |
| `SC-M03-001` M5–M6, E1–E6, E14: Lưu bài nháp mới hoặc cập nhật nháp đang có | `SCR-M03-01` (`PostEditorPage`) | `sub`: nút "Lưu nháp" / "Lưu thay đổi"; `out`: thông báo "Đã lưu nháp lúc …" + giữ người dùng ở trình soạn (hoặc chuyển `SCR-M03-02` sau khi lưu bản sửa bài đã gửi). | `C04 createDraft(authorId, PostDraft)` (`POST /posts`) và `C05 updatePost(authorId, postId, PostDraft)` (`PUT /posts/{id}`). Chủ sở hữu: `PostService` điều phối `UserQueryService`, `GroupPostPolicy` (nếu nhóm), `AttachmentService`, `PollService`, `ClassificationService`, `MentionService`, `SummaryService` và `TopicSuggestionService`. |

**Chi tiết hành vi giao dịch & dữ liệu của `C04 createDraft` và `C05 updatePost`:**
- **`createDraft` (`POST /api/v1/posts`, `@Transactional`):**
  1. Kiểm `UserQueryService.getRestriction(authorId).canCreatePost()` — nếu `MEDIUM` / `HEAVY` / `BANNED` → ném `403 POSTING_RESTRICTED` (`FR-M03-01.10`, `SC-M03-001/E1`).
  2. Nếu `groupId != null`: kiểm `GroupPostPolicy.evaluate(authorId, groupId)` (biến thể nhóm); nếu `groupId == null` mà `isAnonymous == true` → ném `400 VALIDATION_FAILED` (`FR-M11-12.09`).
  3. Kiểm bài không trống (ít nhất một trong `title`, `contentText`, `poll`, `attachments` — chỉ chọn `gradeLevel` vẫn là bài trống → `400 VALIDATION_FAILED`, `SC-M03-001/E2`), `title.length <= 150`, `wordCount(contentText) <= 6000`, `gradeLevel` ∈ `{null, GRADE_10, GRADE_11, GRADE_12}` (`SC-M03-001/E3, E6`).
  4. Tạo `Post.createDraft(...)` với `publishState = DRAFT`, `modState = NORMAL`, `lockLevel = NONE`, `isInReviewQueue = false`, `isAwaitingGroupReview = false`, `createdAt = updatedAt = now` → `PostRepository.save(post)`.
  5. Gắn tệp tạm (`AttachmentService.syncAttachments(post.id, authorId, keep=[], add=uploadIds)`): xác minh từng `uploadId` thuộc `authorId` và `usedAt == null`, kiểm tổng ảnh ≤ 10 và tài liệu ≤ 3 độc lập, tạo `PostAttachment` và đánh dấu `upload.usedAt = now`.
  6. Nếu `poll != null`: gọi `PollService.createFor(post.id, poll)` (2–10 lựa chọn, `expiresAt >= now`).
  7. Gọi `ClassificationService.assignToPost(post.id, topicIds, tagNames, submitting = false)` (nháp cho phép 0–3 Topic; Tag ≤ 5, chuẩn hóa chữ thường, tự tạo nếu mới; tên Tag đang `DISABLED` không chèn vào `post_tags` mà trả về danh sách chữ thường để `Post.setInactiveTagText(...)` lưu vào cột `posts.inactive_tag_text` theo `ARCH-001 §5.10` & `downstream-changes.md §1.1`).
  8. Gọi `MentionService.sync(POST, post.id, authorId, contentJson)` (chưa gửi thông báo mention vì bài chưa công khai — `DEC-153`).
- **`updatePost` (`PUT /api/v1/posts/{id}`, `@Transactional` — đi qua `ContentWorkflowService.updatePost` để gửi thông báo `@mention` mới sau commit khi sửa bài `PUBLISHED`):**
  1. Tải `Post` (`PostRepository.findById(postId)` → không có trả `404 NOT_FOUND`).
  2. Kiểm `post.authorId == actorId` (`FR-M03-11.04`, `SC-M03-001/E14`, `SC-M03-011/E1/E3` → `403 FORBIDDEN`). Mod/Admin không có quyền sửa nội dung bài người khác.
  3. Kiểm trạng thái cho phép sửa: chỉ `DRAFT`, `REJECTED`, `PUBLISHED`, `HIDDEN` VÀ `modState != HIDDEN` (`FR-M03-11.07`, `BR-M03-47`; `PENDING` / `DELETED` / `modState = HIDDEN` → `409 POST_NOT_EDITABLE`). Bài đang khóa (`COMMENT_LOCKED` / `FULLY_LOCKED`) vẫn sửa được (`SC-M03-011/M1`).
  4. Nếu `post.groupId != null`: kiểm `GroupPostPolicy.canEditOwnContent(actorId, post.groupId)` (`FR-M11-10.08/09`, nhóm `LOCKED`/`HIDDEN`/rời nhóm Private → từ chối).
  5. Kiểm hợp lệ trường nhập: nếu `DRAFT` → áp luật nháp (không trống, 0–3 Topic, cho phép sửa/bỏ `poll`); nếu khác `DRAFT` → bắt buộc có `title`, có `content` hoặc `poll` hiện có, 1–3 Topic đang hoạt động (`FR-M05-01.07`, `SC-M03-011/E17`), từ chối nếu payload đòi thêm/bỏ/sửa cấu hình `poll` (`FR-M03-03.11`).
  6. Nếu `publishState != DRAFT` (`REJECTED`, `PUBLISHED`, `HIDDEN`): tạo `PostRevision.snapshotOf(post, now)` chứa `title` và `content` **trước lần sửa** → `PostRevisionRepository.save(revision)` (`FR-M03-11.02`, `BR-M03-27`). Nếu `DRAFT`: **không** tạo `PostRevision` (`SC-M03-001/E5.2`).
  7. Cập nhật `post.applyEdit(title, content, gradeLevel, now)` (giữ nguyên `createdAt`, cập nhật `updatedAt = now`, giữ nguyên `lockLevel`/`lockedBy`), đồng bộ tệp đính kèm (`AttachmentService.syncAttachments` — kiểm tổng ảnh ≤ 10, tài liệu ≤ 3, xóa bản ghi `PostAttachment` bị bỏ), đồng bộ phân loại (`ClassificationService.assignToPost` + cập nhật `posts.inactive_tag_text`), đồng bộ `MentionService.sync` (trả `newlyMentionedUserIds`).
  8. Nếu `publishState != DRAFT`: gọi `TopicSuggestionService.recordFeedback(postId, finalTopicIds, currentContentHash)` (`FR-M05-02.12/13` — chỉ ghi khi `content_hash` khớp gợi ý gần nhất còn `VALID`).
  9. Nếu tiêu đề hoặc chữ thuần thay đổi và bài đang `PUBLISHED`: đặt `post.setNeedsEmbedding(true)` và gọi `SummaryService.invalidate(postId)` (`ARCH-001 §5.11`).
  10. Xử lý quét lại theo chính sách `UC-M03-005`:
      - Nếu `publishState == PUBLISHED` VÀ `!currentUser.isAdmin()` VÀ `FeatureSwitchService.isAiOn(AI_MODERATION)`: đặt `post.requestRescan(now)` (`posts.rescan_requested_at = now`). Bài **vẫn giữ** `PUBLISHED / NORMAL` hiển thị với nội dung mới trong lúc chờ `PostScanJob` (`FR-M03-05.05/06`, `BR-M03-26`).
      - Nếu `publishState == HIDDEN`: đặt `post.markEditedWhileHidden()` (`is_edited_while_hidden = true`), **không** đặt `rescan_requested_at` lúc lưu (`FR-M03-05.14`, `SC-M03-011/E6`).
      - Nếu `publishState == REJECTED` hoặc `DRAFT` hoặc Admin hoặc AI tắt: không đặt `rescan_requested_at` (`SC-M03-011/E7, E8, E21`).
  11. Nếu `publishState == PUBLISHED` và `newlyMentionedUserIds` không rỗng: trong cùng giao dịch `ContentWorkflowService` gọi `NotificationService.notify(recipientId, MENTION, ...)` cho các người mới được nhắc (`DEC-153`), sau commit đẩy SSE thông báo.

---

### Giai đoạn S4 — Quét AI bất đồng bộ (`PostScanJob`, 5 giây) và đẩy SSE `post.scan-completed`

Theo `ARCH-001 v0.5 §5.5, §5.11, §5.19, §5.20, §8.2`, mọi lời gọi OpenAI Moderation cho bài viết (cả quét bài mới gửi lẫn quét lại bài đã sửa) chạy qua **`PostScanJob`** (thuộc `vn.ishare.workflow.service.impl`, `@Scheduled(fixedDelay = 5_000)`, **không** đặt `@Transactional` trên phương thức vòng lặp):

1. **Nhặt việc (`PostScanService.pickTasks(BATCH)`):** truy vấn có chỉ mục trên `posts` lấy:
   - Bài mới gửi: `publish_state = 'PENDING' AND is_in_review_queue = false AND is_awaiting_group_review = false` (tức `PENDING` chưa vào hàng chờ nào, chưa bị xóa mềm).
   - Bài cần quét lại: `publish_state = 'PUBLISHED' AND rescan_requested_at IS NOT NULL`.
   - Đọc kèm snapshot `updatedAt` / `rescanRequestedAt`, `title`, `content` (tách `plainText`), câu hỏi/lựa chọn `Poll` (nếu có), và URL ảnh đính kèm (`kind = IMAGE` — **không** gửi tài liệu PDF/DOCX/XLSX/PPTX theo `FR-M13-02.01`).
2. **Gọi AI ngoài giao dịch (`PostScanService.callAi(task)`):**
   - Kiểm tra `AiService.isAvailable(MODERATION)` (hai tầng `AI_ENABLED && AI_MODERATION`). Nếu đang tắt → trả `ScanCall(AI_OFF)` mà **không** ghi `ai_decision_logs` (`FR-M13-08`).
   - Gọi `AiService.scan(scanInput, AiSubject.post(postId))` → `OpenAiClient.moderate(...)` với timeout **5 giây**; nếu lỗi mạng/timeout/5xx thì ngủ **2 giây** rồi thử lại **đúng 1 lần** (`FR-M13-01.04/05`, `DEC-099`).
   - Ghi **đúng 1** bản ghi `AiDecisionLog(MODERATION_SCAN, postId, isSuccess, rawOutput)` (gộp cả lần thử lại, `BR-M13-21`). Trả `ScanCall(outcome = SCORED | FAILED | AI_OFF, score, violationCategory, scoreBand)`.
3. **Áp kết quả trong một giao dịch riêng (`TransactionTemplate.execute` → `ContentWorkflowService.applyScan(task, call)`):**
   - **Kiểm tra trạng thái lạc quan (State Recheck & Idempotency):** khóa/đọc lại `Post` từ DB.
     - Với `NEW_SUBMISSION`: bài phải còn `publishState == PENDING`, `!isInReviewQueue`, `!isAwaitingGroupReview` VÀ `post.updatedAt.equals(task.snapshotUpdatedAt())`. Nếu tác giả đã xóa mềm hoặc bài đã đổi trạng thái trong lúc quét → **bỏ qua kết quả** (`ScanApplied.SKIPPED`, không ghi đè; nhật ký `AiDecisionLog` vẫn được giữ).
     - Với `RESCAN`: bài phải còn `publishState == PUBLISHED` VÀ `Objects.equals(post.rescanRequestedAt, task.snapshotRescanRequestedAt())`. Nếu tác giả đã sửa tiếp lần nữa (`rescanRequestedAt` mới hơn) hoặc ẩn/xóa bài → **bỏ qua kết quả cũ** (`ScanApplied.SKIPPED`).
   - **Nhánh `NEW_SUBMISSION`:**
     - Nếu `post.groupId != null`: gọi `GroupPostPolicy.evaluate(post.authorId, post.groupId)` để biết `canPost`, `isOwner`, `isPreApprovalOn`, `privacy`. (Nếu `!canPost` do nhóm vừa bị khóa/ẩn/xóa hoặc tác giả vừa rời nhóm trong lúc quét → chuyển an toàn về `DRAFT` + ghi chú lý do, không công khai — *đề xuất xử lý race condition bất đồng bộ*).
     - Áp ma trận `ARCH-001 §8.2` (cả ngoài nhóm và trong nhóm):
       - `HIGH` (`score >= 0.9`): chuyển `REJECTED`, ghi `scanScore`, `violationCategory`, `rejectedAt = now`; gọi `AiFindingsService.apply(finding)` (với USER: cảnh cáo AI hoặc đánh dấu `BAN_REQUIRED` nếu đang `HEAVY`; với Mod: tạo mục AI cho Admin, không cảnh cáo; không cảnh cáo Admin — `FR-M08-07.09, 14.11`); gửi **một thông báo gộp** (`DEC-198`) nếu vừa bị AI từ chối vừa kèm cảnh cáo AI, ngược lại gửi `POST_REJECTED`.
       - `SUSPICIOUS` (`0.5 <= score < 0.9`) hoặc `FAILED` hoặc `AI_OFF` lúc job chạy (fail-safe theo `BR-M03-21`): giữ `PENDING`, ghi `scanScore` (nếu có); đặt `isInReviewQueue = true` (bài ngoài nhóm **hoặc** bài của Owner nhóm — `FR-M11-12.18`) hoặc `isAwaitingGroupReview = true` (thành viên khác Owner trong nhóm — `FR-M11-12.03/15`).
       - `CLEAN` (`score < 0.5`):
         - Bài ngoài nhóm, hoặc Owner nhóm, hoặc thành viên nhóm khi `!isPreApprovalOn`: chuyển `PUBLISHED`, đặt `publishedAt = now` (chỉ lần đầu), `needsEmbedding = true`, ghi `scanScore`; gửi `POST_PUBLISHED` cho tác giả; gửi `MENTION` cho các tài khoản được nhắc (`DEC-153`); nếu là lần đầu công khai và không ẩn danh → đọc `InteractionQueryService.followerIds(authorId)` và gửi `FOLLOWED_USER_NEW_POST` cho follower được phép xem (`DEC-215`, bỏ qua người ngoài nhóm Private).
         - Thành viên khác Owner trong nhóm khi `isPreApprovalOn == true`: giữ `PENDING`, đặt `isAwaitingGroupReview = true`, ghi `scanScore`.
   - **Nhánh `RESCAN` (`BR-M03-26`, `SC-M03-011`):**
     - Luôn xóa `post.clearRescanRequest()` (`rescan_requested_at = null`) trong cả 3 nhánh để job không lặp vô hạn.
     - `score < 0.5` (`CLEAN`) hoặc `FAILED` hoặc `AI_OFF`: giữ nguyên `PUBLISHED / NORMAL`, tiếp tục hiển thị (`FR-M03-05.10/11`, `SC-M03-011/M6, E18, E19`).
     - `score >= 0.5` (kể cả `>= 0.9` — **không** tự từ chối khi quét lại, `FR-M03-05.07`, `SC-M03-011/E9`): đặt `post.modState = FLAGGED`, `post.scanScore = score`; gọi `AiFindingsService.apply(finding)` để thêm mục AI vào vụ `ReportCase` OPEN (hoặc mở vụ mới) cho Mod xét.
4. **Sau commit (`ContentWorkflowService.pushScanCompleted(applied)`):**
   - Chỉ gọi sau khi `TransactionTemplate.execute(...)` đã commit thành công (không nằm trong `@Transactional`).
   - Gọi `SseService.push(authorId, "post.scan-completed", { postId, publishState, modState, outcome })` và đẩy các sự kiện `notification.created` / `notification.unread-count` cho thông báo vừa lưu.
   - FE (`PostDetailPage` đang ở trạng thái `scanning`) nghe `useSseEvent('post.scan-completed', ...)` → `queryClient.invalidateQueries(['post', postId])` → tải lại `GET /api/v1/posts/{postId}` để hiển thị trạng thái thực tế (`PUBLISHED`, `PENDING`, `REJECTED` kèm nhóm vi phạm, hoặc `FLAGGED`). Nếu mất kết nối SSE, `SseProvider` tự nối lại và gọi `onReconnect` làm mới query (`ARCH-001 §6.9`).

### Ghi nhận GAP / NOTE dùng chung

| Mã nguồn | Nội dung | Cách xử lý trong thiết kế |
|---|---|---|
| `NOTE-M03-01` | Ngưỡng `0.5` và `0.9` là hằng số tạm thời theo baseline | Khai báo hằng có tên `SUSPICIOUS_THRESHOLD = 0.5` và `HIGH_THRESHOLD = 0.9` trong `AiServiceImpl`; quét lại `>= 0.9` vẫn chỉ chuyển `FLAGGED`. |
| `NOTE-M03-05` | Nguồn FR/SC chưa định nghĩa mọi lỗi kho tệp / transaction | Tách tải tệp tạm `POST /attachments` ngoài giao dịch lưu bài; lỗi DB rollback hoàn toàn giao dịch hiện hành, kèm best-effort dọn file Cloudinary mồ côi và `AttachmentUploadCleanupJob` 24h. |
| `TBD-M03-01`, `TBD-M03-02` | Chưa đếm lượt xem bài và chưa làm SSR/SEO ở MS1 | Không tạo thuộc tính `viewCount` hay luồng SSR/link preview. |

---

## 3. Biểu đồ lớp phân tích chung

Một sơ đồ lớp phân tích chuẩn (`analysis-classes.svg`) bao quát cấu trúc lớp biên, thao tác logic và thực thể tham gia của cả hai biến thể (phần riêng của biến thể nhóm — `Group`, `GroupMember`, `GroupPageBoundary`, thuộc tính `isAnonymous` — được gắn chú thích rõ; không pha tên framework hay kiểu kỹ thuật triển khai).

```mermaid
classDiagram
    direction TB

    class PostEditorBoundary {
        <<boundary>>
        +title : String
        +content : RichText
        +gradeLevel : GradeLevel
        +selectedTopics : List~Topic~
        +tags : List~Tag~
        +attachments : List~PostAttachment~
        +poll : Poll
        +isAnonymous : Boolean
        +warningNotice : String
        +saveDraft()
        +uploadAttachment()
        +removeAttachment()
        +requestTopicSuggestion()
        +submitPost()
        +saveEdit()
    }

    class PostDetailBoundary {
        <<boundary>>
        +post : Post
        +statusBanner : String
        +violationCategory : ViolationCategory
        +rejectionReason : String
        +openEdit()
        +openAppeal()
        +refreshScanResult()
    }

    class GroupPageBoundary {
        <<boundary — biến thể nhóm>>
        +group : Group
        +membership : GroupMember
        +openGroupComposer()
    }

    class User {
        <<entity>>
        +id
        +username
        +displayName
        +role
        +status
        +warningLevel
    }

    class Post {
        <<entity>>
        +id
        +title
        +content
        +gradeLevel
        +publishState
        +modState
        +lockLevel
        +lockedBy
        +isInReviewQueue
        +isAwaitingGroupReview
        +isEditedWhileHidden
        +isAnonymous
        +scanScore
        +violationCategory
        +rejectionReason
        +inactiveTagText
        +rescanRequestedAt
        +publishedAt
        +rejectedAt
        +createdAt
        +updatedAt
        +createDraft()
        +applyEdit()
        +markPendingScan()
        +publish()
        +markRejected()
        +markFlagged()
    }

    class PostAttachment {
        <<entity>>
        +id
        +kind
        +fileFormat
        +fileSize
        +fileUrl
        +fileName
    }

    class Poll {
        <<entity>>
        +id
        +allowMultiple
        +showResultBeforeVote
        +expiresAt
        +isClosed
    }

    class PollOption {
        <<entity>>
        +id
        +label
    }

    class PostRevision {
        <<entity>>
        +id
        +title
        +content
        +editedAt
    }

    class Topic {
        <<entity>>
        +id
        +name
        +deletedAt
    }

    class PostTopic {
        <<entity>>
        +id
    }

    class Tag {
        <<entity>>
        +id
        +name
        +status
    }

    class PostTag {
        <<entity>>
        +id
    }

    class TopicSuggestion {
        <<entity>>
        +id
        +status
        +contentHash
        +createdAt
    }

    class SuggestedTopic {
        <<entity>>
        +id
    }

    class TopicSuggestionFeedback {
        <<entity>>
        +id
        +recordedAt
    }

    class ChosenTopic {
        <<entity>>
        +id
    }

    class Group {
        <<entity — biến thể nhóm>>
        +id
        +name
        +privacy
        +isPreApprovalOn
        +isAnonymousOn
        +modState
        +isDeleted
    }

    class GroupMember {
        <<entity — biến thể nhóm>>
        +id
        +role
        +joinedAt
    }

    class AiDecisionLog {
        <<entity>>
        +id
        +callType
        +isSuccess
        +rawOutput
        +createdAt
    }

    GroupPageBoundary ..> PostEditorBoundary : mở trình soạn kèm group
    PostEditorBoundary ..> PostDetailBoundary : chuyển sau gửi / lưu sửa
    PostEditorBoundary ..> Post
    PostDetailBoundary ..> Post

    User "1" --o "0..*" Post : R-M03-05 tác giả
    Post "1" o-- "0..13" PostAttachment : R-M03-01
    Post "1" o-- "0..1" Poll : R-M03-02
    Poll "1" *-- "2..10" PollOption : R-M03-03
    Post "1" o-- "0..*" PostRevision : R-M03-04
    Group "0..1" o-- "0..*" Post : R-M03-06 / R-M11-08
    Group "1" o-- "1..*" GroupMember : R-M11-03
    User "1" --o "0..*" GroupMember : R-M11-02

    Post "1" o-- "0..3" PostTopic : R-M05-02
    Topic "1" --o "0..*" PostTopic : R-M05-01
    Post "1" o-- "0..5" PostTag : R-M05-04
    Tag "1" --o "0..*" PostTag : R-M05-03
    Post "1" --o "0..*" TopicSuggestion : R-M05-10
    User "0..1" --o "0..*" TopicSuggestion : R-M05-11
    TopicSuggestion "1" o-- "1..3" SuggestedTopic : R-M05-05
    Topic "1" --o "0..*" SuggestedTopic : R-M05-06
    TopicSuggestion "1" --o "0..1" TopicSuggestionFeedback : R-M05-09
    TopicSuggestionFeedback "1" o-- "1..3" ChosenTopic : R-M05-07
    Topic "1" --o "0..*" ChosenTopic : R-M05-08
    Post "0..1" --o "0..*" AiDecisionLog : R-M13-01
```

![Biểu đồ lớp phân tích chung cho tính năng Tạo và đăng bài viết (M03)](diagrams/analysis-classes.svg)

---

## 4. Biểu đồ lớp phía Client dùng chung

Cả hai biến thể dùng chung một bộ trang và thành phần React của feature `post` (`PostEditorPage`, `PostEditor`, `AttachmentUploader`, `PollEditor`, `PostDetailPage`, `PostView`), tích hợp component từ feature `topic` (`TopicPicker`, `TagField`), API từ `group` (khi bài nhóm) và tầng nền `shared/` (`api.ts`, `auth.ts`, `sse.ts`). Các thuộc tính hiển thị (`visible`) và trạng thái ẩn (`hidden`) được khai báo đầy đủ trong từng lớp UML.

```mermaid
classDiagram
    direction TB

    class PostEditorPage {
        <<page SCR-M03-01>>
        +pageTitle : String
        +statusLabel : PublishState
        +savedAtText : String
        +groupBannerName : String
        +warningAlert : WarningBannerState
        +rejectionAlert : RejectionBannerState
        +validationBanner : String
        +isAnonymous : boolean
        +canSaveDraft : boolean
        +canSubmit : boolean
        -postId : Long
        -groupId : Long
        -publishState : PublishState
        -isDirty : boolean
        -isSubmitting : boolean
        -fieldErrors : Map~String, String~
        -aiTopicEnabled : boolean
        -groupContext : GroupEditorContext
        +handleSaveDraft()
        +handleSubmitOrResubmit()
        +handleSaveEdit()
        +handleNavigateAppeal()
    }

    class PostEditor {
        <<component>>
        +title : String
        +titleCounterText : String
        +contentJson : String
        +wordCounterText : String
        +gradeLevel : GradeLevel
        +titleError : String
        +contentError : String
        -plainText : String
        -wordCount : int
        -mentionQuery : String
        +onTitleChange(value)
        +onContentChange(json, plainText)
        +onGradeChange(grade)
    }

    class AttachmentUploader {
        <<component>>
        +items : List~AttachmentItem~
        +fileErrors : List~String~
        +imageLimitHint : String
        +docLimitHint : String
        -keepAttachmentIds : List~Long~
        -addedUploadIds : List~Long~
        -uploadingCount : int
        +onFilesSelected(files)
        +onRemoveItem(itemKey)
        +onRetryUpload(itemKey)
    }

    class PollEditor {
        <<component>>
        +mode : PollEditorMode
        +options : List~String~
        +allowMultiple : boolean
        +showResultBeforeVote : boolean
        +expiresAt : String
        +pollErrors : Map~String, String~
        -hasPoll : boolean
        +onToggleAddPoll()
        +onRemovePoll()
        +onChangeOption(index, label)
        +onAddOption()
        +onChangeConfig(patch)
    }

    class TopicPicker {
        <<component feature topic>>
        +catalog : List~TopicRef~
        +selectedTopicIds : List~Long~
        +suggestedTopicIds : List~Long~
        +suggestButtonVisible : boolean
        +suggestStatus : SuggestStatus
        +suggestMessage : String
        -lastSuggestedHash : String
        +onToggleTopic(topicId)
        +onRequestSuggest()
    }

    class TagField {
        <<component feature topic>>
        +activeTags : List~String~
        +disabledTagTexts : List~String~
        +tagSuggestions : List~TagRef~
        +tagError : String
        -tagQuery : String
        +onAddTag(rawTag)
        +onRemoveTag(tagName)
        +onQueryChange(q)
    }

    class PostDetailPage {
        <<page SCR-M03-02>>
        +post : PostDetailView
        +statusBannerTone : AlertTone
        +statusBannerText : String
        +canEdit : boolean
        +canAppeal : boolean
        -postId : Long
        -isScanning : boolean
        +onScanCompletedSse(event)
        +onOpenEdit()
        +onOpenAppeal()
    }

    class PostApi {
        <<module post/api.ts>>
        +getPost(id) Promise~PostDetailView~
        +createDraft(input) Promise~PostDraftResponse~
        +updatePost(id, input) Promise~PostDraftResponse~
        +submitPost(id) Promise~SubmitPostResponse~
        +uploadTemp(file) Promise~UploadView~
    }

    class TopicApi {
        <<module topic/api.ts>>
        +getTopics() Promise~List~TopicRef~~
        +getTags(query, cursor) Promise~CursorPage~TagRef~~
        +suggestTopics(postId, body) Promise~TopicSuggestionView~
    }

    class GroupApi {
        <<module group/api.ts>>
        +getGroup(groupId) Promise~GroupView~
    }

    class SharedApi {
        <<module shared/api.ts>>
        +apiFetch~T~(path, options) Promise~T~
        +apiUpload~T~(path, file, kinds) Promise~T~
        +checkUpload(file, kinds) String
        +onGlobalError(listener)
    }

    class SharedAuth {
        <<module shared/auth.ts>>
        +getToken() String
        +refreshOnce() Promise~boolean~
        +useSession() SessionState
    }

    class SharedSse {
        <<module shared/sse.ts>>
        +useSseEvent~T~(name, handler)
    }

    PostEditorPage *-- PostEditor
    PostEditorPage *-- AttachmentUploader
    PostEditorPage *-- PollEditor
    PostEditorPage *-- TopicPicker
    PostEditorPage *-- TagField
    PostEditorPage ..> PostApi
    PostEditorPage ..> TopicApi
    PostEditorPage ..> GroupApi
    PostEditorPage ..> SharedAuth
    PostDetailPage ..> PostApi
    PostDetailPage ..> SharedSse
    PostApi ..> SharedApi
    TopicApi ..> SharedApi
    GroupApi ..> SharedApi
    SharedApi ..> SharedAuth
```

![Biểu đồ lớp phía Client dùng chung cho trình soạn và chi tiết bài viết (M03)](diagrams/client-classes.svg)

---

## 5. Sơ đồ tuần tự dùng chung (Client & Server)

### 5.1. Tuần tự Client dùng chung — Tải tệp tạm, gợi ý Chủ đề AI và lưu nháp

```mermaid
sequenceDiagram
    autonumber
    actor Author as Tác giả (User/Mod/Admin)
    participant Page as PostEditorPage
    participant Uploader as AttachmentUploader
    participant Picker as TopicPicker
    participant PostApi as post/api.ts
    participant TopicApi as topic/api.ts
    participant Api as shared/api.ts
    participant Server as Server (/api/v1)

    Note over Page: Đã nạp /config/public, /topics, /me/warning-status<br/>(và /posts/{id} nếu sửa, /groups/{groupId} nếu bài nhóm)

    opt Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)
        Author->>Uploader: chọn hoặc kéo tệp (FileDrop)
        Uploader->>Api: checkUpload(file, ['image','document']) và kiểm số lượng (<10 ảnh / <3 tài liệu)
        alt Vi phạm loại, dung lượng hoặc vượt hạn mức cục bộ
            Uploader-->>Author: hiện lỗi tại FileDrop (validation-attach-tag), giữ nguyên bài
        else Hợp lệ tại client
            Uploader->>PostApi: uploadTemp(file)
            PostApi->>Api: apiUpload('/attachments', file, ['image','document'])
            Api->>Server: POST /api/v1/attachments (multipart/form-data)
            alt 201 Created
                Server-->>Api: 201 UploadView {uploadId, url, fileName, fileSize, kind}
                Api-->>PostApi: UploadView
                PostApi-->>Uploader: thêm uploadId vào addedUploadIds, hiện Attachment
            else 400 VALIDATION_FAILED / 413 FILE_TOO_LARGE
                Server-->>Api: 400 / 413 ProblemDetail
                Api-->>Uploader: ApiError -> hiện lỗi ngay tại tệp, không đưa vào addedUploadIds
            end
        end
    end

    opt Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)
        Author->>Picker: bấm nút "Gợi ý chủ đề"
        opt Bài mới chưa có postId (postId == null)
            Page->>PostApi: createDraft(currentDraftPayload)
            PostApi->>Api: apiFetch('/posts', {method: 'POST', body})
            Api->>Server: POST /api/v1/posts
            Server-->>Api: 201 PostDraftResponse {id}
            Api-->>Page: lưu postId vào state, cập nhật trạng thái đã lưu nháp
        end
        Picker->>TopicApi: suggestTopics(postId, {title, contentText})
        TopicApi->>Api: apiFetch('/posts/{id}/topic-suggestions', {method: 'POST', body})
        Api->>Server: POST /api/v1/posts/{id}/topic-suggestions
        alt 200 OK
            Server-->>Api: 200 TopicSuggestionView {topics[1..3], contentHash}
            Api-->>Picker: chọn sẵn tối đa 3 Topic, lưu lastSuggestedHash (topic-suggested)
        else 400 CONTENT_TOO_SHORT (<20 từ)
            Server-->>Api: 400 ProblemDetail {code: CONTENT_TOO_SHORT}
            Api-->>Picker: hiện lỗi cần ít nhất 20 từ (topic-too-short)
        else 429 RATE_LIMITED (>10 lần/60s)
            Server-->>Api: 429 ProblemDetail {code: RATE_LIMITED, retryAfterSeconds}
            Api-->>Picker: hiện cảnh báo tần suất và khóa nút tạm thời (topic-rate-limited)
        else 503 AI_UNAVAILABLE hoặc rỗng danh mục
            Server-->>Api: 503 ProblemDetail {code: AI_UNAVAILABLE}
            Api-->>Picker: hiện cảnh báo không chặn chọn thủ công (error), không chọn Topic nào
        end
    end

    Author->>Page: bấm "Lưu nháp" (SC-M03-001 M5)
    Page->>Page: kiểm bộ đếm <=150 ký tự, <=6000 từ, bài không trống
    alt Bài mới (postId == null)
        Page->>PostApi: createDraft(payload + attachments{keep:[], add:addedUploadIds})
        PostApi->>Api: apiFetch('/posts', {method: 'POST', body})
        Api->>Server: POST /api/v1/posts
    else Nháp đã có (postId != null)
        Page->>PostApi: updatePost(postId, payload + attachments{keep, add})
        PostApi->>Api: apiFetch('/posts/{id}', {method: 'PUT', body})
        Api->>Server: PUT /api/v1/posts/{id}
    end
    opt 401 TOKEN_EXPIRED
        Server-->>Api: 401 TOKEN_EXPIRED
        Api->>Server: POST /api/v1/auth/refresh (cookie ISHARE_RT, navigator.locks)
        Server-->>Api: 200 accessToken mới
        Api->>Server: gửi lại POST / PUT /api/v1/posts
    end
    alt 201 Created / 200 OK
        Server-->>Api: PostDraftResponse {id, publishState: DRAFT, updatedAt, inactiveTagText}
        Api-->>Page: lưu postId, đồng bộ keepAttachmentIds, reset isDirty=false, hiện mốc lưu nháp
    else 400 VALIDATION_FAILED / 403 POSTING_RESTRICTED
        Server-->>Api: ProblemDetail {code, errors[]}
        Api-->>Page: hiện lỗi dưới ô tương ứng hoặc InlineAlert, giữ nguyên nội dung đang soạn
    end
```

![Sơ đồ tuần tự Client dùng chung: tải tệp tạm, gợi ý Chủ đề và lưu nháp](diagrams/common-draft-attach-topic-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn hoặc kéo tệp đính kèm (nhánh tùy chọn thêm tệp):** Khi tác giả muốn gắn ảnh hoặc tài liệu vào bài đang soạn trên `PostEditorPage` (sau khi trang đã nạp sẵn `/config/public`, `/topics`, `/me/warning-status`, cùng `/posts/{id}` nếu đang sửa hoặc `/groups/{groupId}` nếu là bài nhóm), tác giả chọn hoặc kéo thả tệp vào vùng `FileDrop` của `AttachmentUploader`.
2. **Kiểm tra hợp lệ tệp cục bộ trước khi tải lên:** `AttachmentUploader` gọi `shared/api.ts` (`checkUpload(file, ['image','document'])`) để kiểm tra sớm định dạng MIME/đuôi tệp và dung lượng (ảnh ≤ 5 MB, tài liệu ≤ 20 MB), đồng thời tự đối chiếu hạn mức độc lập hiện tại (`< 10` ảnh và `< 3` tài liệu) nhằm tránh gửi request thừa lên máy chủ.
3. **Báo lỗi tệp ngay tại vùng tải (nhánh vi phạm cục bộ):** Nếu tệp sai loại, quá dung lượng hoặc vượt hạn mức số lượng, `AttachmentUploader` hiển thị lỗi tại chỗ ngay ở `FileDrop` (trạng thái `validation-attach-tag`) mà vẫn giữ nguyên toàn bộ nội dung bài đang soạn.
4. **Ủy thác hàm tải tệp tạm (nhánh hợp lệ tại client):** Khi tệp vượt qua kiểm tra cục bộ, `AttachmentUploader` gọi `post/api.ts` (`uploadTemp(file)`) để tải tệp độc lập từng chiếc theo chuẩn `ARCH-001 §6.8`.
5. **Đóng gói yêu cầu tải lên `multipart`:** `post/api.ts` gọi hàm dùng chung `shared/api.ts` (`apiUpload('/attachments', file, ['image','document'])`) để gắn token xác thực và đóng gói `FormData`.
6. **Gửi tệp lên endpoint tải tệp tạm:** `shared/api.ts` gửi request `POST /api/v1/attachments` (`multipart/form-data`) tới máy chủ để lưu trữ tạm thời trước khi gắn vào bài viết.
7. **Nhận phản hồi tạo tệp tạm thành công (nhánh `201 Created`):** Máy chủ lưu tệp lên Cloudinary và bảng tạm `post_attachment_uploads`, trả `201 Created` kèm DTO `UploadView { uploadId, url, fileName, fileSize, kind }` về `shared/api.ts`.
8. **Chuyển `UploadView` về lớp feature API:** `shared/api.ts` giải mã JSON `UploadView` và trả về cho `post/api.ts`.
9. **Ghi nhận `uploadId` và hiển thị tệp đính kèm:** `post/api.ts` trả `UploadView` về `AttachmentUploader`; thành phần này thêm `uploadId` vào danh sách ẩn `addedUploadIds` (để gửi kèm khi lưu nháp) và hiển thị xem trước ảnh hoặc dòng tệp `Attachment` dưới trình soạn.
10. **Nhận lỗi từ chối tệp từ máy chủ (nhánh `400`/`413`):** Nếu máy chủ phát hiện sai magic bytes hoặc tệp quá kích thước cho phép, `Server` trả `400 VALIDATION_FAILED` hoặc `413 FILE_TOO_LARGE` theo chuẩn RFC 9457 `ProblemDetail` về `shared/api.ts`.
11. **Hiển thị lỗi tệp mà không ảnh hưởng bài soạn:** `shared/api.ts` chuyển đổi lỗi thành `ApiError` trả về `AttachmentUploader` để báo lỗi ngay tại dòng tệp đó, không đưa tệp vào `addedUploadIds` để tác giả vẫn có thể tiếp tục lưu nháp.
12. **Yêu cầu gợi ý Chủ đề bằng AI (nhánh tùy chọn khi AI bật):** Khi công tắc AI đang bật và tác giả muốn được gợi ý Chủ đề (`FR-M05-02`), tác giả bấm nút **"Gợi ý chủ đề"** trên `TopicPicker`.
13. **Tự động tạo bản nháp trước (nhánh bài mới chưa có `postId`):** Vì endpoint gợi ý Chủ đề yêu cầu `postId` đã tồn tại trong CSDL (`topic_suggestions.post_id NOT NULL`), khi `postId == null`, `PostEditorPage` gọi `post/api.ts` (`createDraft(currentDraftPayload)`) để tạo nháp trước.
14. **Chuẩn bị gọi `POST /posts`:** `post/api.ts` chuyển lệnh tạo nháp xuống `shared/api.ts` (`apiFetch('/posts', { method: 'POST', body })`).
15. **Gửi yêu cầu tạo nháp nền tới máy chủ:** `shared/api.ts` gửi `POST /api/v1/posts` lên `Server` nhằm sinh bản ghi `Post` ở trạng thái `DRAFT`.
16. **Nhận `postId` vừa tạo từ máy chủ:** `Server` lưu bản nháp thành công và trả `201 Created` kèm `PostDraftResponse { id }` về `shared/api.ts`.
17. **Cập nhật `postId` vào trạng thái trang:** `shared/api.ts` trả kết quả cho `PostEditorPage` để lưu `postId` vào state ẩn và hiển thị mốc đã lưu nháp trước khi gọi gợi ý AI.
18. **Gọi hàm gợi ý Chủ đề theo `postId`:** `TopicPicker` gọi `topic/api.ts` (`suggestTopics(postId, { title, contentText })`) gửi tiêu đề và văn bản thuần hiện tại để AI phân tích.
19. **Đóng gói request gợi ý Chủ đề:** `topic/api.ts` chuyển lời gọi xuống `shared/api.ts` (`apiFetch('/posts/{id}/topic-suggestions', { method: 'POST', body })`).
20. **Gửi yêu cầu gợi ý sang máy chủ:** `shared/api.ts` gửi `POST /api/v1/posts/{id}/topic-suggestions` kèm tiêu đề và nội dung văn bản thuần tới `Server`.
21. **Nhận danh sách Chủ đề gợi ý hợp lệ (nhánh `200 OK`):** `Server` gọi OpenAI, lọc đúng các Chủ đề đang hoạt động trong danh mục và trả `200 OK` kèm `TopicSuggestionView { topics[1..3], contentHash }`.
22. **Chọn sẵn Chủ đề và lưu mã băm nội dung:** `shared/api.ts` trả `TopicSuggestionView` cho `TopicPicker`; thành phần này tự đánh dấu sẵn tối đa 3 Chủ đề (tác giả vẫn bỏ/thêm tự do), chuyển trạng thái `topic-suggested` và lưu `lastSuggestedHash = contentHash` để phát hiện khi nội dung thay đổi (`topic-stale`).
23. **Nhận lỗi nội dung quá ngắn (nhánh `400 CONTENT_TOO_SHORT`):** Nếu tổng số từ của tiêu đề và nội dung nhỏ hơn 20 từ, `Server` trả `400 ProblemDetail { code: CONTENT_TOO_SHORT }` về `shared/api.ts`.
24. **Thông báo yêu cầu độ dài tối thiểu:** `shared/api.ts` chuyển lỗi về `TopicPicker` để hiển thị cảnh báo không chặn `topic-too-short` nhắc tác giả nhập đủ ít nhất 20 từ.
25. **Nhận lỗi vượt giới hạn tần suất (nhánh `429 RATE_LIMITED`):** Nếu tác giả bấm gợi ý vượt quá 10 lần trong 60 giây, `Server` trả `429 ProblemDetail { code: RATE_LIMITED, retryAfterSeconds }` về `shared/api.ts`.
26. **Hiển thị cảnh báo tần suất và khóa nút tạm thời:** `shared/api.ts` trả lỗi cho `TopicPicker` để hiện thông báo `topic-rate-limited` và tạm khóa nút gợi ý theo thời gian chờ mà không cản trở việc chọn Chủ đề thủ công.
27. **Nhận lỗi AI không sẵn sàng (nhánh `503 AI_UNAVAILABLE`):** Khi OpenAI lỗi sau retry hoặc kết quả lọc theo danh mục bị rỗng, `Server` trả `503 ProblemDetail { code: AI_UNAVAILABLE }` về `shared/api.ts`.
28. **Báo lỗi không chặn để tác giả tự chọn thủ công:** `shared/api.ts` chuyển lỗi cho `TopicPicker` để hiện cảnh báo nhẹ (trạng thái `error`), không tự chọn Chủ đề nào và vẫn cho phép tác giả chọn Chủ đề thủ công bình thường.
29. **Kích hoạt lệnh lưu bài nháp:** Tác giả bấm nút **"Lưu nháp"** trên `PostEditorPage` (`SC-M03-001 M5`) để lưu lại nội dung đang soạn.
30. **Kiểm tra điều kiện nháp cục bộ:** `PostEditorPage` kiểm tra tại chỗ tiêu đề ≤ 150 ký tự, nội dung ≤ 6.000 từ và bài không trống (có ít nhất một trong tiêu đề, chữ thuần, bình chọn hoặc tệp đính kèm) trước khi gửi HTTP.
31. **Gọi hàm tạo nháp mới (nhánh `postId == null`):** Nếu bài chưa từng được lưu, `PostEditorPage` gọi `post/api.ts` (`createDraft`) kèm dữ liệu form và cấu trúc `attachments: { keep: [], add: addedUploadIds }`.
32. **Đóng gói request `POST /posts`:** `post/api.ts` ủy thác cho `shared/api.ts` (`apiFetch('/posts', { method: 'POST', body })`).
33. **Gửi yêu cầu tạo nháp sang máy chủ:** `shared/api.ts` gửi `POST /api/v1/posts` tới `Server`.
34. **Gọi hàm cập nhật nháp đang có (nhánh `postId != null`):** Nếu bài nháp đã có `postId`, `PostEditorPage` gọi `post/api.ts` (`updatePost(postId, payload)`) kèm danh sách tệp giữ lại `keep` và tệp mới `add`.
35. **Đóng gói request `PUT /posts/{id}`:** `post/api.ts` ủy thác cho `shared/api.ts` (`apiFetch('/posts/{id}', { method: 'PUT', body })`).
36. **Gửi yêu cầu cập nhật nháp sang máy chủ:** `shared/api.ts` gửi `PUT /api/v1/posts/{id}` tới `Server`.
37. **Phát hiện access token hết hạn (nhánh tùy chọn `401 TOKEN_EXPIRED`):** Nếu JWT hiện tại vừa hết hạn trong lúc soạn bài, `Server` trả `401 TOKEN_EXPIRED` về `shared/api.ts`.
38. **Làm mới phiên an toàn giữa các tab:** `shared/api.ts` dùng khóa trình duyệt `navigator.locks` (tránh nhiều tab refresh trùng) gọi `POST /api/v1/auth/refresh` với cookie HttpOnly `ISHARE_RT`.
39. **Nhận access token mới:** `Server` xác thực refresh token và trả `200 OK` kèm `accessToken` mới về `shared/api.ts`.
40. **Tự động gửi lại lệnh lưu nháp:** `shared/api.ts` gắn `accessToken` mới và tự động phát lại request `POST` hoặc `PUT /api/v1/posts` trước đó mà tác giả không bị mất thao tác.
41. **Nhận kết quả lưu nháp thành công (nhánh `201`/`200`):** `Server` lưu thành công và trả `PostDraftResponse { id, publishState: DRAFT, updatedAt, inactiveTagText }` về `shared/api.ts`.
42. **Đồng bộ trạng thái trang sau lưu nháp:** `shared/api.ts` trả `PostDraftResponse` cho `PostEditorPage`; trang lưu `postId`, cập nhật `keepAttachmentIds` (chuyển các tệp vừa gắn sang danh sách đã lưu và làm rỗng `addedUploadIds`), đặt `isDirty = false` và hiển thị mốc thời gian **"Đã lưu nháp lúc …"** trong khi vẫn giữ tác giả ở trình soạn.
43. **Nhận lỗi nghiệp vụ hoặc quyền hạn (nhánh `400`/`403`):** Nếu dữ liệu vi phạm quy tắc (`VALIDATION_FAILED`) hoặc tài khoản đang bị hạn chế cảnh cáo mức `MEDIUM`/`HEAVY` (`POSTING_RESTRICTED`), `Server` trả `ProblemDetail { code, errors[] }` về `shared/api.ts`.
44. **Hiển thị lỗi và bảo toàn nội dung đang soạn:** `shared/api.ts` trả `ApiError` cho `PostEditorPage` để hiển thị lỗi dưới từng trường tương ứng hoặc qua `InlineAlert`, tuyệt đối không xóa nội dung tác giả vừa nhập.

<!-- sequence-steps:authored:end -->

### 5.2. Tuần tự Server dùng chung — Tải tệp tạm, gợi ý Chủ đề và tạo nháp

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant AttachCtrl as AttachmentController
    participant AttachSvc as AttachmentServiceImpl
    participant Cloud as CloudinaryFileStorage
    participant UploadRepo as PostAttachmentUploadRepository
    participant PostCtrl as PostController
    participant PostSvc as PostServiceImpl
    participant UserQry as UserQueryService
    participant TopicSugSvc as TopicSuggestionServiceImpl
    participant AiSvc as AiServiceImpl
    participant ClassSvc as ClassificationServiceImpl
    participant PollSvc as PollServiceImpl
    participant PostRepo as PostRepository
    participant PostEnt as Post (entity)

    Note over Gate: Mọi request đã qua JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)

    opt Giai đoạn S1 — POST /api/v1/attachments
        Gate->>AttachCtrl: uploadTemp(currentUser, file)
        AttachCtrl->>AttachSvc: uploadTemp(userId, file)
        AttachSvc->>AttachSvc: kiểm MIME, magic bytes, <=5MB ảnh / <=20MB tài liệu
        AttachSvc->>Cloud: upload(file, policy) (ngoài giao dịch DB)
        Cloud-->>AttachSvc: StoredFile {publicId, url}
        AttachSvc->>UploadRepo: save(PostAttachmentUpload.create(userId, stored, now))
        UploadRepo-->>AttachSvc: PostAttachmentUpload (managed)
        AttachSvc-->>AttachCtrl: UploadView
        AttachCtrl-->>Gate: 201 Created UploadView
    end

    opt Giai đoạn S2 — POST /api/v1/posts/{id}/topic-suggestions
        Gate->>PostCtrl: suggestTopics(currentUser, postId, request)
        PostCtrl->>PostSvc: requireAuthorEditable(authorId, postId)
        PostSvc->>PostRepo: findById(postId)
        PostRepo-->>PostSvc: Optional~Post~
        PostCtrl->>TopicSugSvc: suggestForPost(postId, authorId, title, contentText)
        TopicSugSvc->>TopicSugSvc: kiểm AI_TOPIC_SUGGESTION bật, rate limit 10/60s, từ >=20, tính SHA-256 contentHash
        TopicSugSvc->>AiSvc: suggestTopics(title, contentText, activeCatalogNames, AiSubject.post(postId))
        Note over AiSvc: Gọi OpenAI ngoài giao dịch DB (timeout 10s + 1 retry sau 2s), ghi AiDecisionLog
        AiSvc-->>TopicSugSvc: TopicSuggestionResult {validTopicNames}
        alt Có ít nhất 1 Topic thuộc danh mục
            TopicSugSvc->>TopicSugSvc: đánh dấu gợi ý cũ OUTDATED, lưu TopicSuggestion(VALID, contentHash) + SuggestedTopic (TX)
            TopicSugSvc-->>PostCtrl: TopicSuggestionView
            PostCtrl-->>Gate: 200 OK TopicSuggestionView
        else AI lỗi hoặc không còn Topic hợp lệ
            TopicSugSvc-->>PostCtrl: ném BusinessException(AI_UNAVAILABLE) -> ApiExceptionHandler trả 503
        end
    end

    opt Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)
        Gate->>PostCtrl: createDraft(currentUser, request)
        PostCtrl->>PostSvc: createDraft(authorId, draft) [Transactional]
        PostSvc->>UserQry: getRestriction(authorId)
        UserQry-->>PostSvc: UserRestriction
        alt !restriction.canCreatePost() (MEDIUM / HEAVY)
            PostSvc-->>PostCtrl: ném BusinessException(POSTING_RESTRICTED) -> 403 (không ghi DB)
        else Hợp lệ cảnh cáo
            PostSvc->>PostSvc: kiểm bài không trống, title<=150, từ<=6000, gradeLevel hợp lệ
            PostSvc->>PostEnt: Post.createDraft(authorId, groupId, title, content, gradeLevel, isAnonymous, now)
            PostSvc->>PostRepo: save(post)
            PostRepo-->>PostSvc: Post (id đã sinh, managed)
            PostSvc->>AttachSvc: syncAttachments(postId, authorId, keep=[], add=uploadIds)
            opt draft.poll != null
                PostSvc->>PollSvc: createFor(postId, draft.poll)
            end
            PostSvc->>ClassSvc: assignToPost(postId, topicIds, tagNames, submitting=false)
            ClassSvc-->>PostSvc: inactiveTagTexts
            PostSvc->>PostEnt: setInactiveTagText(inactiveTagTexts)
            Note over PostSvc: Kết thúc TX -> JPA dirty-checking flush Post & các bản ghi liên kết
            PostSvc-->>PostCtrl: PostDraftResponse
            PostCtrl-->>Gate: 201 Created PostDraftResponse
        end
    end
```

![Sơ đồ tuần tự Server dùng chung: tải tệp tạm, gợi ý Chủ đề và tạo nháp](diagrams/common-draft-attach-topic-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tải tệp tạm (Giai đoạn S1 — `POST /api/v1/attachments`):** Sau khi `RequestGateFilter` xác thực JWT và kiểm tra `AccountGate` (`sid`, vai trò DB hiện hành, chế độ bảo trì, trạng thái `BANNED`, onboarding và chấp thuận chính sách), request multipart được chuyển tới `AttachmentController.uploadTemp(currentUser, file)`.
2. **Gọi dịch vụ tải tệp tạm:** `AttachmentController` trích `userId` từ phiên và ủy thác cho `AttachmentServiceImpl.uploadTemp(userId, file)`.
3. **Kiểm tra định dạng thực và dung lượng tệp:** `AttachmentServiceImpl` kiểm tra MIME, chữ ký nhị phân (magic bytes) để tránh giả mạo đuôi tệp và giới hạn kích thước (ảnh JPEG/PNG/WebP ≤ 5 MB, tài liệu PDF/DOCX/XLSX/PPTX ≤ 20 MB).
4. **Đẩy tệp lên kho lưu trữ ngoài giao dịch DB:** `AttachmentServiceImpl` gọi `CloudinaryFileStorage.upload(file, policy)` **ngoài `@Transactional`** nhằm không giữ kết nối connection pool DB trong lúc truyền tệp qua mạng.
5. **Nhận thông tin tệp đã lưu trên Cloudinary:** `CloudinaryFileStorage` trả về `StoredFile { publicId, url }` chứa định danh công khai (phục vụ dọn rác nếu cần) và đường dẫn truy cập.
6. **Ghi bản ghi tệp tạm vào bảng `post_attachment_uploads`:** `AttachmentServiceImpl` khởi tạo `PostAttachmentUpload.create(userId, stored, now)` với `usedAt = null` và gọi `PostAttachmentUploadRepository.save(...)` để xác nhận quyền sở hữu của người tải lên khi gắn bài về sau.
7. **Nhận entity `PostAttachmentUpload` đã lưu:** `PostAttachmentUploadRepository` trả về thực thể managed đã sinh `uploadId`.
8. **Đóng gói DTO `UploadView`:** `AttachmentServiceImpl` ánh xạ entity sang `UploadView(uploadId, url, fileName, fileSize, kind, format)` trả về cho `AttachmentController`.
9. **Phản hồi tạo tệp tạm thành công:** `AttachmentController` trả `201 Created` kèm `UploadView` qua tầng lọc về cho client.
10. **Tiếp nhận yêu cầu gợi ý Chủ đề AI (Giai đoạn S2 — `POST /api/v1/posts/{id}/topic-suggestions`):** `RequestGateFilter` chuyển request đã xác thực tới `PostController.suggestTopics(currentUser, postId, request)`.
11. **Xác minh quyền sửa bài của tác giả:** `PostController` gọi `PostServiceImpl.requireAuthorEditable(authorId, postId)` để bảo đảm bài viết tồn tại, thuộc đúng tác giả và đang ở trạng thái được phép biên tập.
12. **Truy vấn bản ghi bài viết:** `PostServiceImpl` gọi `PostRepository.findById(postId)` đọc thực thể `Post` từ CSDL.
13. **Nhận kết quả tra cứu `Post`:** `PostRepository` trả `Optional<Post>` về cho `PostServiceImpl` kiểm tra tác giả và trạng thái sửa.
14. **Gọi dịch vụ gợi ý Chủ đề ở module `topic`:** Sau khi kiểm tra quyền sở hữu đạt, `PostController` gọi `TopicSuggestionServiceImpl.suggestForPost(postId, authorId, title, contentText)`.
15. **Kiểm điều kiện đầu vào và tính `contentHash`:** `TopicSuggestionServiceImpl` kiểm tra hai cờ `AI_ENABLED && AI_TOPIC_SUGGESTION` đang bật, kiểm giới hạn 10 lần/60 giây trên `InMemoryRateLimiter`, xác nhận tổng số từ của `title + contentText >= 20`, lấy danh mục Topic còn hoạt động và tính mã băm SHA-256 `contentHash` (dùng đối chiếu khi ghi nhận phản hồi chọn Chủ đề lúc gửi bài).
16. **Gọi lớp AI gợi ý Chủ đề:** `TopicSuggestionServiceImpl` gọi `AiServiceImpl.suggestTopics(title, contentText, activeCatalogNames, AiSubject.post(postId))`.
17. **Nhận kết quả gợi ý đã lọc danh mục:** `AiServiceImpl` gọi OpenAI **ngoài giao dịch DB** (timeout 10 giây, nếu lỗi chờ 2 giây thử lại 1 lần), ghi bản ghi kiểm toán `AiDecisionLog` rồi trả `TopicSuggestionResult { validTopicNames }` về cho `TopicSuggestionServiceImpl`.
18. **Lưu lịch sử gợi ý trong giao dịch DB (nhánh có ≥ 1 Topic hợp lệ):** `TopicSuggestionServiceImpl` mở giao dịch, đánh dấu các bản ghi `TopicSuggestion` cũ của bài sang `OUTDATED`, rồi lưu `TopicSuggestion(VALID, contentHash)` kèm 1–3 bản ghi `SuggestedTopic`.
19. **Đóng gói `TopicSuggestionView`:** `TopicSuggestionServiceImpl` trả `TopicSuggestionView { topics, contentHash }` về cho `PostController`.
20. **Phản hồi gợi ý thành công:** `PostController` trả `200 OK` kèm `TopicSuggestionView` về cho client.
21. **Ném ngoại lệ AI không khả dụng (nhánh lỗi hoặc không còn Topic hợp lệ):** Nếu OpenAI thất bại hoặc không có Chủ đề nào khớp danh mục hiện hành, `TopicSuggestionServiceImpl` ném `BusinessException(AI_UNAVAILABLE)` thoát ra ngoài để `ApiExceptionHandler` ánh xạ thành `503 Service Unavailable`.
22. **Tiếp nhận yêu cầu tạo bài nháp mới (Giai đoạn S3 — `POST /api/v1/posts`):** `RequestGateFilter` chuyển request đã qua cổng bảo mật tới `PostController.createDraft(currentUser, request)`.
23. **Bắt đầu giao dịch tạo bài nháp:** `PostController` gọi `PostServiceImpl.createDraft(authorId, draft)` chạy trong một giao dịch `@Transactional` duy nhất để bảo đảm bài viết, tệp, poll và phân loại được lưu nguyên tử.
24. **Kiểm tra trạng thái hạn chế cảnh cáo của tác giả:** `PostServiceImpl` gọi `UserQueryService.getRestriction(authorId)` đọc mức cảnh cáo hiện hành từ module `user`.
25. **Nhận kết quả hạn chế tài khoản:** `UserQueryService` trả `UserRestriction` cho `PostServiceImpl`.
26. **Từ chối tài khoản bị hạn chế đăng bài (nhánh `MEDIUM`/`HEAVY`):** Nếu `!restriction.canCreatePost()`, `PostServiceImpl` ném `BusinessException(POSTING_RESTRICTED)` để trả `403 Forbidden` và không ghi bất kỳ dòng nào vào CSDL (`SC-M03-001/E1`).
27. **Kiểm tra quy tắc dữ liệu nháp (nhánh hợp lệ cảnh cáo):** `PostServiceImpl` xác thực bài không trống (có ít nhất một trong tiêu đề, chữ thuần, poll hoặc tệp), `title.length <= 150`, số từ văn bản thuần `<= 6.000`, `gradeLevel` hợp lệ (và `isAnonymous = false` nếu bài ngoài nhóm).
28. **Khởi tạo thực thể `Post` ở trạng thái nháp:** `PostServiceImpl` gọi factory miền `Post.createDraft(authorId, groupId, title, content, gradeLevel, isAnonymous, now)` khởi tạo `publishState = DRAFT`, `modState = NORMAL`, `lockLevel = NONE`, `createdAt = updatedAt = now`.
29. **Lưu bản ghi `Post` để sinh khóa chính:** `PostServiceImpl` gọi `PostRepository.save(post)`.
30. **Nhận entity `Post` managed kèm `id`:** `PostRepository` trả về `Post` đã có `id` để làm khóa ngoại cho các bảng con trong cùng giao dịch.
31. **Gắn tệp tạm vào bài viết:** `PostServiceImpl` gọi `AttachmentServiceImpl.syncAttachments(postId, authorId, keep=[], add=uploadIds)` xác minh quyền sở hữu và trạng thái chưa dùng (`usedAt == null`) của từng `uploadId`, kiểm tổng ≤ 10 ảnh và ≤ 3 tài liệu độc lập, tạo `PostAttachment` và đóng dấu `usedAt = now`.
32. **Tạo bình chọn nháp (nhánh tùy chọn `draft.poll != null`):** Nếu bản nháp có cấu hình bình chọn, `PostServiceImpl` gọi `PollServiceImpl.createFor(postId, draft.poll)` kiểm tra 2–10 lựa chọn và hạn kết thúc ≥ hiện tại rồi lưu `Poll` cùng các `PollOption`.
33. **Gắn phân loại Chủ đề và Tag cho bài nháp:** `PostServiceImpl` gọi `ClassificationServiceImpl.assignToPost(postId, topicIds, tagNames, submitting=false)` cho phép 0–3 Topic, chuẩn hóa tối đa 5 Tag, tự tạo Tag mới nếu chưa có, và không tạo `PostTag` đối với tên Tag đang bị vô hiệu hóa (`DISABLED`).
34. **Nhận danh sách chữ thường của Tag đang vô hiệu hóa:** `ClassificationServiceImpl` trả về `inactiveTagTexts` chứa các chuỗi Tag đang `DISABLED` (ví dụ `["#onthi"]`).
35. **Lưu văn bản Tag vô hiệu hóa lên thực thể `Post`:** `PostServiceImpl` gọi `post.setInactiveTagText(inactiveTagTexts)` lưu vào cột `posts.inactive_tag_text` để khi Mod kích hoạt lại Tag sau này, văn bản cũ vẫn giữ nguyên là chữ thường (`FR-M05-10.03`).
36. **Flush, commit giao dịch và trả `PostDraftResponse`:** Khi thoát phương thức `@Transactional`, Hibernate dirty-checking tự động flush `Post` cùng các bản ghi liên kết (`PostAttachment`, `Poll`, `PostTopic`, `PostTag`, `Mention`) và commit giao dịch, rồi `PostServiceImpl` trả `PostDraftResponse` cho `PostController`.
37. **Phản hồi tạo nháp thành công:** `PostController` trả `201 Created` kèm `PostDraftResponse` về cho client.

<!-- sequence-steps:authored:end -->

### 5.3. Tuần tự Server dùng chung — `PostScanJob` quét AI bất đồng bộ (5 giây) và đẩy SSE sau commit

```mermaid
sequenceDiagram
    autonumber
    participant Job as PostScanJob (workflow, 5s)
    participant ScanSvc as PostScanServiceImpl (post)
    participant PostRepo as PostRepository
    participant AiSvc as AiServiceImpl (ai)
    participant OpenAI as OpenAI Moderation API
    participant WfSvc as ContentWorkflowServiceImpl
    participant GroupPol as GroupPostPolicy (SPI)
    participant PostEnt as Post (entity)
    participant AiFind as AiFindingsService (administration)
    participant InterQry as InteractionQueryService
    participant NotiSvc as NotificationService
    participant Sse as SseService (common)

    Job->>ScanSvc: pickTasks(BATCH)
    ScanSvc->>PostRepo: findPendingUnclaimedAndRescanRequested(BATCH)
    PostRepo-->>ScanSvc: List~ScanTask~ (snapshot updatedAt / rescanRequestedAt, ảnh, poll, chữ)
    ScanSvc-->>Job: List~ScanTask~

    loop Với từng ScanTask t trong lô
        Note over Job,OpenAI: Bước gọi AI chạy NGOÀI giao dịch DB (không giữ connection pool)
        Job->>ScanSvc: callAi(t)
        ScanSvc->>AiSvc: scan(scanInput, AiSubject.post(t.postId))
        alt AI_ENABLED hoặc AI_MODERATION đang tắt
            AiSvc-->>ScanSvc: ModerationResult(AI_OFF) (không ghi AiDecisionLog)
        else AI đang bật
            AiSvc->>OpenAI: POST /v1/moderations (timeout 5s)
            alt Lần 1 lỗi mạng / timeout / 5xx
                AiSvc->>AiSvc: chờ 2 giây (FR-M13-01.05)
                AiSvc->>OpenAI: POST /v1/moderations (thử lại đúng 1 lần, timeout 5s)
            end
            OpenAI-->>AiSvc: 4 điểm nhóm vi phạm hoặc lỗi
            AiSvc->>AiSvc: tính maxScore, ViolationCategory, ScoreBand, lưu 1 AiDecisionLog
            AiSvc-->>ScanSvc: ModerationResult(SCORED | FAILED, score, category, band)
        end
        ScanSvc-->>Job: ScanCall

        Note over Job,NotiSvc: Mở giao dịch DB riêng qua TransactionTemplate.execute
        Job->>WfSvc: applyScan(t, call) [TransactionTemplate]
        WfSvc->>ScanSvc: apply(t, call)
        ScanSvc->>PostRepo: findById(t.postId)
        PostRepo-->>ScanSvc: Optional~Post~ (managed)
        alt Trạng thái / mốc đã đổi (xóa mềm, sửa tiếp, đã xử lý)
            ScanSvc-->>WfSvc: ScanApplied.SKIPPED (bỏ kết quả cũ, không ghi đè)
        else Khớp snapshot — Nhánh NEW_SUBMISSION (PENDING chưa vào hàng chờ)
            opt post.groupId != null
                ScanSvc->>GroupPol: evaluate(post.authorId, post.groupId)
                GroupPol-->>ScanSvc: GroupPostContext {canPost, isOwner, preApprovalOn, privacy}
            end
            alt band == HIGH (score >= 0.9)
                ScanSvc->>PostEnt: markAiRejected(score, category, now)
                ScanSvc-->>WfSvc: ScanApplied(REJECTED_BY_AI, finding)
                WfSvc->>AiFind: apply(finding)
                AiFind-->>WfSvc: FindingApplied {aiWarningIssued, banRequested}
                WfSvc->>NotiSvc: notify(authorId, POST_REJECTED hoặc thông báo gộp DEC-198)
            else band == SUSPICIOUS (0.5..0.9) hoặc FAILED hoặc AI_OFF
                alt Ngoài nhóm hoặc Owner nhóm
                    ScanSvc->>PostEnt: enterSystemReviewQueue(scoreOrNull)
                else Thành viên khác Owner trong nhóm
                    ScanSvc->>PostEnt: enterGroupReviewQueue(scoreOrNull)
                end
                ScanSvc-->>WfSvc: ScanApplied(QUEUED_FOR_REVIEW)
            else band == CLEAN (score < 0.5)
                alt Thành viên khác Owner trong nhóm và preApprovalOn == true
                    ScanSvc->>PostEnt: enterGroupReviewQueue(score)
                    ScanSvc-->>WfSvc: ScanApplied(QUEUED_FOR_GROUP_REVIEW)
                else Đủ điều kiện xuất bản (ngoài nhóm / Owner / nhóm không duyệt trước)
                    ScanSvc->>PostEnt: publish(score, now) (đặt publishedAt lần đầu, needsEmbedding=true)
                    ScanSvc-->>WfSvc: ScanApplied(PUBLISHED, firstPublish)
                    WfSvc->>NotiSvc: notify(authorId, POST_PUBLISHED) và notify MENTIONS (DEC-153)
                    opt firstPublish && !post.isAnonymous
                        WfSvc->>InterQry: followerIds(authorId)
                        InterQry-->>WfSvc: Set~Long~ followerIds
                        WfSvc->>NotiSvc: notify FOLLOWED_USER_NEW_POST (lọc quyền xem Private)
                    end
                end
            end
        else Khớp snapshot — Nhánh RESCAN (PUBLISHED có rescan_requested_at)
            ScanSvc->>PostEnt: clearRescanRequest()
            alt score >= 0.5 (kể cả >= 0.9, BR-M03-26)
                ScanSvc->>PostEnt: markFlagged(score)
                ScanSvc-->>WfSvc: ScanApplied(FLAGGED, finding)
                WfSvc->>AiFind: apply(finding) (thêm mục AI vào ReportCase OPEN)
            else score < 0.5 hoặc FAILED hoặc AI_OFF
                ScanSvc-->>WfSvc: ScanApplied(KEPT_PUBLISHED)
            end
        end
        Note over WfSvc: TransactionTemplate commit -> flush Post, ReportCase, Warning, Notification
        WfSvc-->>Job: ScanApplied

        opt applied != SKIPPED
            Note over Job,Sse: Gọi SAU COMMIT — ngoài giao dịch DB
            Job->>WfSvc: pushScanCompleted(applied)
            WfSvc->>Sse: push(authorId, "post.scan-completed", {postId, publishState, modState, outcome})
            WfSvc->>Sse: push("notification.created" / "notification.unread-count" cho thông báo vừa lưu)
        end
    end
```

![Sơ đồ tuần tự Server dùng chung: PostScanJob quét AI bất đồng bộ và đẩy SSE sau commit](diagrams/common-post-scan-job-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhặt lô tác vụ cần quét AI:** Theo chu kỳ 5 giây (`@Scheduled(fixedDelay = 5_000)`), `PostScanJob` (chạy ngoài `@Transactional`) gọi `PostScanServiceImpl.pickTasks(BATCH)` để lấy danh sách bài viết đang chờ quét.
2. **Truy vấn các bài chờ quét và cần quét lại:** `PostScanServiceImpl` gọi `PostRepository.findPendingUnclaimedAndRescanRequested(BATCH)` đọc đồng thời hai nhóm theo chỉ mục: bài mới gửi (`publish_state = PENDING` chưa vào hàng chờ nào) và bài đã đăng vừa sửa (`publish_state = PUBLISHED` có `rescan_requested_at IS NOT NULL`).
3. **Đóng gói snapshot dữ liệu quét:** `PostRepository` trả về dữ liệu để dựng `List<ScanTask>` gồm mốc snapshot (`updatedAt` hoặc `rescanRequestedAt`), tiêu đề, chữ thuần, nội dung poll và URL các ảnh đính kèm (`kind = IMAGE`, bỏ qua tài liệu theo `FR-M13-02.01`).
4. **Trả lô `ScanTask` về job:** `PostScanServiceImpl` trả danh sách `List<ScanTask>` cho `PostScanJob` duyệt tuần tự từng tác vụ `t`.
5. **Bắt đầu bước gọi AI ngoài giao dịch DB (vòng lặp `ScanTask t`):** `PostScanJob` gọi `PostScanServiceImpl.callAi(t)` mà không mở giao dịch DB nhằm tránh khóa connection pool trong lúc chờ phản hồi mạng từ OpenAI.
6. **Gọi cổng kiểm duyệt nội dung AI:** `PostScanServiceImpl` chuyển `scanInput` và định danh `AiSubject.post(t.postId)` sang `AiServiceImpl.scan(...)`.
7. **Phản hồi khi công tắc AI đang tắt (nhánh `AI_ENABLED` hoặc `AI_MODERATION` tắt):** `AiServiceImpl` không gọi OpenAI và không ghi `AiDecisionLog` (`FR-M13-08`), trả ngay `ModerationResult(AI_OFF)` về `PostScanServiceImpl`.
8. **Gọi OpenAI Moderation lần đầu (nhánh AI đang bật):** `AiServiceImpl` gửi `POST /v1/moderations` tới `OpenAI Moderation API` với timeout 5 giây.
9. **Chờ 2 giây trước khi thử lại (nhánh lần 1 gặp lỗi mạng/timeout/5xx):** Khi lần gọi đầu thất bại, `AiServiceImpl` ngủ đúng 2 giây theo quy tắc `FR-M13-01.05` (`DEC-099`).
10. **Thử lại gọi OpenAI đúng 1 lần:** `AiServiceImpl` phát lại `POST /v1/moderations` với timeout 5 giây (không thử lại quá 1 lần).
11. **Nhận kết quả điểm vi phạm hoặc lỗi từ OpenAI:** `OpenAI Moderation API` trả về 4 điểm nhóm vi phạm (hoặc báo lỗi nếu cả lần thử lại đều thất bại) về `AiServiceImpl`.
12. **Tính mức điểm và ghi đúng 1 bản ghi `AiDecisionLog`:** `AiServiceImpl` xác định `maxScore`, nhóm vi phạm cao nhất (`ViolationCategory`), phân vùng `ScoreBand` (`CLEAN` / `SUSPICIOUS` / `HIGH`) và lưu **duy nhất 1** bản ghi `AiDecisionLog` gộp cả lần retry (`BR-M13-21`).
13. **Trả `ModerationResult` về dịch vụ quét:** `AiServiceImpl` trả `ModerationResult(SCORED | FAILED, score, category, band)` về cho `PostScanServiceImpl`.
14. **Trả gói kết quả gọi AI (`ScanCall`) về job:** `PostScanServiceImpl` đóng gói kết quả thành `ScanCall` trả về cho `PostScanJob`.
15. **Mở giao dịch DB riêng để áp kết quả quét:** `PostScanJob` gọi `ContentWorkflowServiceImpl.applyScan(t, call)` bên trong `TransactionTemplate.execute(...)` để cập nhật bài viết, xử lý vi phạm và lưu thông báo nguyên tử.
16. **Ủy thác áp kết quả lên thực thể bài viết:** `ContentWorkflowServiceImpl` gọi `PostScanServiceImpl.apply(t, call)` trong cùng giao dịch.
17. **Đọc lại bản ghi `Post` hiện hành từ DB:** `PostScanServiceImpl` gọi `PostRepository.findById(t.postId)` để kiểm tra trạng thái mới nhất (tránh ghi đè do thay đổi đồng thời).
18. **Nhận thực thể `Post` managed:** `PostRepository` trả `Optional<Post>` đã được Hibernate hydrate.
19. **Bỏ qua kết quả lỗi thời (nhánh trạng thái/mốc đã đổi):** Nếu bài đã bị xóa mềm, đã sửa tiếp (`updatedAt`/`rescanRequestedAt` khác snapshot) hoặc đã được xử lý, `PostScanServiceImpl` không ghi đè mà trả `ScanApplied.SKIPPED` về `ContentWorkflowServiceImpl` (vẫn giữ `AiDecisionLog`).
20. **Đánh giá chính sách nhóm khi bài mới gửi thuộc nhóm (nhánh `NEW_SUBMISSION`, `post.groupId != null`):** `PostScanServiceImpl` gọi cổng đảo chiều SPI `GroupPostPolicy.evaluate(post.authorId, post.groupId)` để kiểm tra tư cách thành viên, vai trò `OWNER`, cờ duyệt trước và quyền riêng tư của nhóm.
21. **Nhận ngữ cảnh chính sách nhóm:** `GroupPostPolicy` trả về `GroupPostContext { canPost, isOwner, preApprovalOn, privacy }` giúp định tuyến đúng hàng chờ.
22. **Đánh dấu bài bị AI từ chối (nhánh `NEW_SUBMISSION`, `band == HIGH`, `score >= 0.9`):** `PostScanServiceImpl` gọi `post.markAiRejected(score, category, now)` đặt `publishState = REJECTED`, lưu `scanScore`, `violationCategory` và `rejectedAt = now`.
23. **Trả kết quả từ chối kèm `finding` về workflow:** `PostScanServiceImpl` trả `ScanApplied(REJECTED_BY_AI, finding)` về cho `ContentWorkflowServiceImpl`.
24. **Áp dụng hậu quả kiểm duyệt AI:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` (module `administration`) để phát cảnh cáo AI cho User (hoặc đánh dấu `BAN_REQUIRED` nếu đang `HEAVY`), hay tạo mục AI cho Admin khi tác giả là Mod (không cảnh cáo Admin).
25. **Nhận kết quả áp dụng cảnh cáo AI:** `AiFindingsService` trả về `FindingApplied { aiWarningIssued, banRequested }`.
26. **Lưu thông báo từ chối cho tác giả:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` lưu **một thông báo gộp** (`DEC-198`) nếu vừa từ chối vừa kèm cảnh cáo AI, ngược lại lưu thông báo `POST_REJECTED`.
27. **Đưa vào hàng chờ Mod hệ thống (nhánh `SUSPICIOUS` `[0.5, 0.9)` hoặc `FAILED`/`AI_OFF`, ngoài nhóm hoặc `OWNER` nhóm):** `PostScanServiceImpl` gọi `post.enterSystemReviewQueue(scoreOrNull)` giữ `publishState = PENDING` và bật `isInReviewQueue = true` theo nguyên tắc fail-safe (`BR-M03-21`, `FR-M11-12.18`).
28. **Đưa vào hàng chờ quản trị nhóm (nhánh `SUSPICIOUS`/`FAILED`/`AI_OFF`, thành viên khác `OWNER` trong nhóm):** `PostScanServiceImpl` gọi `post.enterGroupReviewQueue(scoreOrNull)` giữ `publishState = PENDING` và bật `isAwaitingGroupReview = true` (`FR-M11-12.03/15`).
29. **Trả trạng thái đã đưa vào hàng chờ về workflow:** `PostScanServiceImpl` trả `ScanApplied(QUEUED_FOR_REVIEW)` cho `ContentWorkflowServiceImpl`.
30. **Chuyển vào hàng duyệt trước của nhóm (nhánh `CLEAN` `< 0.5`, thành viên khác `OWNER` khi `preApprovalOn == true`):** Dù nội dung sạch, bài của thành viên thường trong nhóm bật duyệt trước vẫn phải qua quản trị nhóm, nên `PostScanServiceImpl` gọi `post.enterGroupReviewQueue(score)`.
31. **Trả trạng thái chờ duyệt nhóm về workflow:** `PostScanServiceImpl` trả `ScanApplied(QUEUED_FOR_GROUP_REVIEW)` cho `ContentWorkflowServiceImpl`.
32. **Xuất bản bài viết (nhánh `CLEAN` `< 0.5`, đủ điều kiện đăng thẳng):** Với bài ngoài nhóm, bài của `OWNER`, hoặc nhóm tắt duyệt trước, `PostScanServiceImpl` gọi `post.publish(score, now)` chuyển `publishState = PUBLISHED`, ghi `publishedAt` ở lần đăng đầu và bật `needsEmbedding = true`.
33. **Trả kết quả xuất bản kèm cờ `firstPublish`:** `PostScanServiceImpl` trả `ScanApplied(PUBLISHED, firstPublish)` cho `ContentWorkflowServiceImpl`.
34. **Lưu thông báo đăng bài và nhắc tên `@mention`:** `ContentWorkflowServiceImpl` gọi `NotificationService.notify(...)` tạo thông báo `POST_PUBLISHED` cho tác giả và thông báo `MENTION` cho các tài khoản được nhắc (`DEC-153`).
35. **Lấy danh sách người theo dõi tác giả (nhánh lần đầu xuất bản và không ẩn danh):** Khi `firstPublish && !post.isAnonymous`, `ContentWorkflowServiceImpl` gọi `InteractionQueryService.followerIds(authorId)` để chuẩn bị phát thông báo bài mới (`DEC-215`).
36. **Nhận tập `followerIds`:** `InteractionQueryService` trả về `Set<Long> followerIds` cho `ContentWorkflowServiceImpl`.
37. **Lưu thông báo bài mới cho follower đủ quyền xem:** `ContentWorkflowServiceImpl` lọc quyền xem nhóm Private (nếu có) rồi gọi `NotificationService.notify(...)` lưu thông báo `FOLLOWED_USER_NEW_POST`.
38. **Xóa cờ yêu cầu quét lại (nhánh `RESCAN` trên bài `PUBLISHED` vừa sửa):** `PostScanServiceImpl` luôn gọi `post.clearRescanRequest()` (`rescan_requested_at = null`) để đảm bảo job không quét lặp vô hạn ở các chu kỳ sau.
39. **Gắn cờ bài viết khi quét lại phát hiện điểm nghi ngờ/cao (nhánh `RESCAN`, `score >= 0.5` kể cả `>= 0.9`):** Theo `BR-M03-26`, quét lại không tự từ chối hay ẩn bài mà gọi `post.markFlagged(score)` đặt `modState = FLAGGED`, vẫn giữ `publishState = PUBLISHED`.
40. **Trả kết quả gắn cờ kèm `finding` về workflow:** `PostScanServiceImpl` trả `ScanApplied(FLAGGED, finding)` cho `ContentWorkflowServiceImpl`.
41. **Gắn mục phát hiện AI vào vụ việc kiểm duyệt mở:** `ContentWorkflowServiceImpl` gọi `AiFindingsService.apply(finding)` thêm mục AI vào `ReportCase` đang `OPEN` (hoặc mở vụ mới) để Mod xem xét.
42. **Giữ nguyên trạng thái đang đăng (nhánh `RESCAN`, `score < 0.5` hoặc `FAILED`/`AI_OFF`):** `PostScanServiceImpl` giữ nguyên `PUBLISHED / NORMAL` và trả `ScanApplied(KEPT_PUBLISHED)` về cho `ContentWorkflowServiceImpl`.
43. **Commit giao dịch và trả `ScanApplied` về job:** `TransactionTemplate` hoàn tất — Hibernate dirty-checking flush đồng thời `Post`, `ReportCase`, `Warning` và `Notification` vào PostgreSQL rồi trả `ScanApplied` về `PostScanJob`.
44. **Kích hoạt đẩy SSE sau khi commit (nhánh `applied != SKIPPED`):** Chỉ sau khi giao dịch DB đã commit chắc chắn, `PostScanJob` gọi `ContentWorkflowServiceImpl.pushScanCompleted(applied)` ngoài giao dịch DB (`ARCH-001 §5.5`).
45. **Đẩy sự kiện hoàn tất quét tới trình duyệt tác giả:** `ContentWorkflowServiceImpl` gọi `SseService.push(authorId, "post.scan-completed", { postId, publishState, modState, outcome })` để trang `PostDetailPage` đang mở làm mới trạng thái ngay lập tức.
46. **Đẩy sự kiện thông báo theo thời gian thực:** `ContentWorkflowServiceImpl` tiếp tục gọi `SseService.push(...)` gửi `notification.created` và `notification.unread-count` cho các người nhận có thông báo vừa lưu trong giao dịch.

<!-- sequence-steps:authored:end -->

### 5.4. Sơ đồ tuần tự tóm tắt cho báo cáo — `PostScanJob` (nhúng vào `report.md` của cả hai biến thể)

Để giữ báo cáo gọn và dễ đọc (~7 đối tượng tham gia chính, ~20 bước), sơ đồ dưới đây cô đọng luồng `PostScanJob` mà vẫn giữ nguyên các ranh giới quan trọng: gọi AI ngoài giao dịch, kiểm trạng thái lạc quan, áp ma trận xuất bản / quét lại, ghi `AiFindingsService` + thông báo trong cùng giao dịch, và đẩy SSE `post.scan-completed` sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant Job as PostScanJob (5s)
    participant ScanSvc as PostScanService
    participant AiSvc as AiService / OpenAI
    participant WfSvc as ContentWorkflowService
    participant PostEnt as Post (entity)
    participant ModNoti as AiFindings & Notification
    participant Sse as SseService

    Job->>ScanSvc: pickTasks(BATCH) (PENDING chưa vào hàng + rescan_requested_at)
    ScanSvc-->>Job: List~ScanTask~

    loop Từng ScanTask t
        Note over Job,AiSvc: Ngoài giao dịch DB (timeout 5s + 1 retry sau 2s)
        Job->>ScanSvc: callAi(t)
        ScanSvc->>AiSvc: scan(ScanInput, AiSubject.post(postId))
        AiSvc-->>ScanSvc: ModerationResult (SCORED / FAILED / AI_OFF) + lưu 1 AiDecisionLog
        ScanSvc-->>Job: ScanCall

        Note over Job,ModNoti: Giao dịch DB riêng (TransactionTemplate)
        Job->>WfSvc: applyScan(t, call)
        WfSvc->>ScanSvc: apply(t, call) — kiểm lại trạng thái & updatedAt / rescanRequestedAt
        alt Đã đổi trạng thái trong lúc quét
            ScanSvc-->>WfSvc: SKIPPED (bỏ kết quả cũ)
        else Bài mới gửi (NEW_SUBMISSION)
            alt Điểm >= 0.9 (HIGH)
                ScanSvc->>PostEnt: markAiRejected(score, category, now)
                WfSvc->>ModNoti: AiFindingsService.apply + thông báo từ chối / gộp DEC-198
            else Điểm 0.5..0.9 hoặc FAILED / AI_OFF
                ScanSvc->>PostEnt: enterSystemReviewQueue / enterGroupReviewQueue (theo GroupPostPolicy)
            else Điểm < 0.5 (CLEAN)
                alt Nhóm bật duyệt trước và khác Owner
                    ScanSvc->>PostEnt: enterGroupReviewQueue(score)
                else Đủ điều kiện xuất bản
                    ScanSvc->>PostEnt: publish(score, now) (publishedAt, needsEmbedding=true)
                    WfSvc->>ModNoti: POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (nếu đủ điều kiện)
                end
            end
        else Quét lại bài đã sửa (RESCAN)
            ScanSvc->>PostEnt: clearRescanRequest()
            opt Điểm >= 0.5 (kể cả >= 0.9)
                ScanSvc->>PostEnt: markFlagged(score)
                WfSvc->>ModNoti: AiFindingsService.apply (gắn cờ vào ReportCase OPEN)
            end
        end
        WfSvc-->>Job: ScanApplied (đã commit)

        opt applied != SKIPPED
            Note over Job,Sse: Sau commit
            Job->>Sse: push(authorId, "post.scan-completed", {postId, publishState, outcome})
        end
    end
```

![Sơ đồ tuần tự tóm tắt cho báo cáo: PostScanJob quét AI bất đồng bộ](diagrams/report-common-scan-job-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhặt lô bài viết chờ quét và cần quét lại:** `PostScanJob` (chạy định kỳ mỗi 5 giây) gọi `PostScanService.pickTasks(BATCH)` để truy vấn các bài `PENDING` chưa vào hàng chờ và các bài `PUBLISHED` có `rescan_requested_at`.
2. **Nhận danh sách `ScanTask`:** `PostScanService` trả `List<ScanTask>` gồm nội dung chữ, poll, URL ảnh và mốc snapshot (`updatedAt`/`rescanRequestedAt`) về cho `PostScanJob`.
3. **Bắt đầu gọi AI ngoài giao dịch DB (vòng lặp từng `ScanTask t`):** `PostScanJob` gọi `PostScanService.callAi(t)` ngoài giao dịch để không giữ connection DB trong lúc chờ OpenAI (timeout 5 giây + tối đa 1 lần retry sau 2 giây).
4. **Gửi nội dung sang dịch vụ kiểm duyệt AI:** `PostScanService` gọi `AiService.scan(ScanInput, AiSubject.post(postId))` để đánh giá 4 nhóm vi phạm.
5. **Nhận kết quả quét và ghi nhật ký AI:** `AiService` trả về `ModerationResult` (`SCORED`, `FAILED` hoặc `AI_OFF`) đồng thời ghi đúng 1 bản ghi `AiDecisionLog` (nếu AI đang bật).
6. **Trả gói `ScanCall` về job:** `PostScanService` trả đối tượng `ScanCall` về cho `PostScanJob`.
7. **Mở giao dịch DB riêng để áp kết quả:** `PostScanJob` gọi `ContentWorkflowService.applyScan(t, call)` bọc trong `TransactionTemplate` nhằm bảo đảm tính nguyên tử giữa cập nhật `Post`, cảnh cáo và thông báo.
8. **Đọc lại bài viết và kiểm tra snapshot lạc quan:** `ContentWorkflowService` gọi `PostScanService.apply(t, call)` để tải lại thực thể `Post` và đối chiếu trạng thái cùng `updatedAt`/`rescanRequestedAt`.
9. **Bỏ qua kết quả lỗi thời (nhánh bài đã đổi trạng thái trong lúc quét):** Nếu bài vừa bị xóa mềm hoặc tác giả sửa tiếp, `PostScanService` trả `SKIPPED` về `ContentWorkflowService` mà không ghi đè dữ liệu mới hơn.
10. **Từ chối bài vi phạm nặng (nhánh `NEW_SUBMISSION`, điểm `>= 0.9`):** `PostScanService` gọi `Post.markAiRejected(score, category, now)` chuyển bài sang `REJECTED`, lưu nhóm vi phạm và thời điểm từ chối.
11. **Áp cảnh cáo AI và lưu thông báo từ chối:** `ContentWorkflowService` gọi `AiFindingsService.apply(...)` và `NotificationService` lưu thông báo từ chối (hoặc thông báo gộp `DEC-198` nếu kèm cảnh cáo AI) trong cùng giao dịch.
12. **Đưa vào hàng chờ kiểm duyệt (nhánh `NEW_SUBMISSION`, điểm `0.5..0.9` hoặc `FAILED`/`AI_OFF`):** `PostScanService` gọi `enterSystemReviewQueue` (bài ngoài nhóm hoặc `OWNER` nhóm) hoặc `enterGroupReviewQueue` (thành viên khác `OWNER` trong nhóm theo `GroupPostPolicy`) để bảo đảm an toàn fail-safe.
13. **Chuyển vào hàng duyệt trước của nhóm (nhánh `NEW_SUBMISSION`, điểm `< 0.5`, nhóm bật duyệt trước và khác `OWNER`):** `PostScanService` gọi `Post.enterGroupReviewQueue(score)` giữ bài ở `PENDING` chờ quản trị nhóm phê duyệt.
14. **Xuất bản bài viết (nhánh `NEW_SUBMISSION`, điểm `< 0.5`, đủ điều kiện đăng):** `PostScanService` gọi `Post.publish(score, now)` đặt `publishState = PUBLISHED`, ghi `publishedAt` và bật `needsEmbedding = true`.
15. **Lưu các thông báo xuất bản trong cùng giao dịch:** `ContentWorkflowService` lưu `POST_PUBLISHED`, `MENTION` và `FOLLOWED_USER_NEW_POST` (có lọc ẩn danh và thành viên nhóm Private) qua `NotificationService`.
16. **Xóa cờ yêu cầu quét lại (nhánh `RESCAN`):** `PostScanService` gọi `Post.clearRescanRequest()` xóa `rescan_requested_at` để kết thúc chu kỳ quét lại bài đã sửa.
17. **Gắn cờ bài viết bị nghi ngờ sau khi sửa (nhánh `RESCAN`, điểm `>= 0.5` kể cả `>= 0.9`):** `PostScanService` gọi `Post.markFlagged(score)` đặt `modState = FLAGGED` nhưng giữ nguyên `PUBLISHED` (`BR-M03-26`).
18. **Đưa phát hiện AI vào vụ việc `ReportCase` mở:** `ContentWorkflowService` gọi `AiFindingsService.apply(...)` để tạo/gắn mục AI vào `ReportCase` đang `OPEN` cho Mod xử lý.
19. **Commit giao dịch và trả `ScanApplied`:** `ContentWorkflowService` commit toàn bộ thay đổi vào PostgreSQL và trả `ScanApplied` về cho `PostScanJob`.
20. **Đẩy sự kiện SSE `post.scan-completed` sau commit (nhánh `applied != SKIPPED`):** Sau khi giao dịch đã commit thành công, `PostScanJob` đẩy sự kiện `post.scan-completed` qua `SseService` để trình duyệt tác giả tự động làm mới trạng thái bài viết.

<!-- sequence-steps:authored:end -->
