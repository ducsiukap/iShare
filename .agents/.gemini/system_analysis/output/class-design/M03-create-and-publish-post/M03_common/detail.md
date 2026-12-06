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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Tác giả (User/Mod/Admin)` → `AttachmentUploader` — `chọn hoặc kéo tệp (FileDrop)` · Nhánh `Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)`
   - Ngữ cảnh: `Đã nạp /config/public, /topics, /me/warning-status / (và /posts/{id} nếu sửa, /groups/{groupId} nếu bài nhóm)`
2. `AttachmentUploader` → `shared/api.ts` — `checkUpload(file, ['image','document']) và kiểm số lượng (<10 ảnh / <3 tài liệu)`
3. `AttachmentUploader` → `Tác giả (User/Mod/Admin)` — `hiện lỗi tại FileDrop (validation-attach-tag), giữ nguyên bài` · Nhánh `Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)` → `Vi phạm loại, dung lượng hoặc vượt hạn mức cục bộ`
4. `AttachmentUploader` → `post/api.ts` — `uploadTemp(file)` · Nhánh `Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)` → `Hợp lệ tại client`
5. `post/api.ts` → `shared/api.ts` — `apiUpload('/attachments', file, ['image','document'])`
6. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/attachments (multipart/form-data)`
7. `Server (/api/v1)` → `shared/api.ts` — `201 UploadView {uploadId, url, fileName, fileSize, kind}` · Nhánh `Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)` → `Hợp lệ tại client` → `201 Created`
8. `shared/api.ts` → `post/api.ts` — `UploadView`
9. `post/api.ts` → `AttachmentUploader` — `thêm uploadId vào addedUploadIds, hiện Attachment`
10. `Server (/api/v1)` → `shared/api.ts` — `400 / 413 ProblemDetail` · Nhánh `Tác giả thêm tệp đính kèm (SC-M03-001 E7-E13 / SC-M03-011 E10-E16)` → `Hợp lệ tại client` → `400 VALIDATION_FAILED / 413 FILE_TOO_LARGE`
11. `shared/api.ts` → `AttachmentUploader` — `ApiError -> hiện lỗi ngay tại tệp, không đưa vào addedUploadIds`
12. `Tác giả (User/Mod/Admin)` → `TopicPicker` — `bấm nút "Gợi ý chủ đề"` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)`
13. `PostEditorPage` → `post/api.ts` — `createDraft(currentDraftPayload)` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)` → `Bài mới chưa có postId (postId == null)`
14. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts', {method: 'POST', body})`
15. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts`
16. `Server (/api/v1)` → `shared/api.ts` — `201 PostDraftResponse {id}`
17. `shared/api.ts` → `PostEditorPage` — `lưu postId vào state, cập nhật trạng thái đã lưu nháp`
18. `TopicPicker` → `topic/api.ts` — `suggestTopics(postId, {title, contentText})` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)`
19. `topic/api.ts` → `shared/api.ts` — `apiFetch('/posts/{id}/topic-suggestions', {method: 'POST', body})`
20. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/topic-suggestions`
21. `Server (/api/v1)` → `shared/api.ts` — `200 TopicSuggestionView {topics[1..3], contentHash}` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)` → `200 OK`
22. `shared/api.ts` → `TopicPicker` — `chọn sẵn tối đa 3 Topic, lưu lastSuggestedHash (topic-suggested)`
23. `Server (/api/v1)` → `shared/api.ts` — `400 ProblemDetail {code: CONTENT_TOO_SHORT}` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)` → `400 CONTENT_TOO_SHORT (<20 từ)`
24. `shared/api.ts` → `TopicPicker` — `hiện lỗi cần ít nhất 20 từ (topic-too-short)`
25. `Server (/api/v1)` → `shared/api.ts` — `429 ProblemDetail {code: RATE_LIMITED, retryAfterSeconds}` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)` → `429 RATE_LIMITED (>10 lần/60s)`
26. `shared/api.ts` → `TopicPicker` — `hiện cảnh báo tần suất và khóa nút tạm thời (topic-rate-limited)`
27. `Server (/api/v1)` → `shared/api.ts` — `503 ProblemDetail {code: AI_UNAVAILABLE}` · Nhánh `Tác giả bấm "Gợi ý chủ đề" khi AI bật (FR-M05-02)` → `503 AI_UNAVAILABLE hoặc rỗng danh mục`
28. `shared/api.ts` → `TopicPicker` — `hiện cảnh báo không chặn chọn thủ công (error), không chọn Topic nào`
29. `Tác giả (User/Mod/Admin)` → `PostEditorPage` — `bấm "Lưu nháp" (SC-M03-001 M5)`
30. `PostEditorPage` → `PostEditorPage` — `kiểm bộ đếm <=150 ký tự, <=6000 từ, bài không trống`
31. `PostEditorPage` → `post/api.ts` — `createDraft(payload + attachments{keep:[], add:addedUploadIds})` · Nhánh `Bài mới (postId == null)`
32. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts', {method: 'POST', body})`
33. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts`
34. `PostEditorPage` → `post/api.ts` — `updatePost(postId, payload + attachments{keep, add})` · Nhánh `Nháp đã có (postId != null)`
35. `post/api.ts` → `shared/api.ts` — `apiFetch('/posts/{id}', {method: 'PUT', body})`
36. `shared/api.ts` → `Server (/api/v1)` — `PUT /api/v1/posts/{id}`
37. `Server (/api/v1)` → `shared/api.ts` — `401 TOKEN_EXPIRED` · Nhánh `401 TOKEN_EXPIRED`
38. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/refresh (cookie ISHARE_RT, navigator.locks)`
39. `Server (/api/v1)` → `shared/api.ts` — `200 accessToken mới`
40. `shared/api.ts` → `Server (/api/v1)` — `gửi lại POST / PUT /api/v1/posts`
41. `Server (/api/v1)` → `shared/api.ts` — `PostDraftResponse {id, publishState: DRAFT, updatedAt, inactiveTagText}` · Nhánh `201 Created / 200 OK`
42. `shared/api.ts` → `PostEditorPage` — `lưu postId, đồng bộ keepAttachmentIds, reset isDirty=false, hiện mốc lưu nháp`
43. `Server (/api/v1)` → `shared/api.ts` — `ProblemDetail {code, errors[]}` · Nhánh `400 VALIDATION_FAILED / 403 POSTING_RESTRICTED`
44. `shared/api.ts` → `PostEditorPage` — `hiện lỗi dưới ô tương ứng hoặc InlineAlert, giữ nguyên nội dung đang soạn`

<!-- sequence-steps:end -->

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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `AttachmentController` — `uploadTemp(currentUser, file)` · Nhánh `Giai đoạn S1 — POST /api/v1/attachments`
   - Ngữ cảnh: `Mọi request đã qua JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)`
2. `AttachmentController` → `AttachmentServiceImpl` — `uploadTemp(userId, file)`
3. `AttachmentServiceImpl` → `AttachmentServiceImpl` — `kiểm MIME, magic bytes, <=5MB ảnh / <=20MB tài liệu`
4. `AttachmentServiceImpl` → `CloudinaryFileStorage` — `upload(file, policy) (ngoài giao dịch DB)`
5. `CloudinaryFileStorage` → `AttachmentServiceImpl` — `StoredFile {publicId, url}`
6. `AttachmentServiceImpl` → `PostAttachmentUploadRepository` — `save(PostAttachmentUpload.create(userId, stored, now))`
7. `PostAttachmentUploadRepository` → `AttachmentServiceImpl` — `PostAttachmentUpload (managed)`
8. `AttachmentServiceImpl` → `AttachmentController` — `UploadView`
9. `AttachmentController` → `RequestGateFilter` — `201 Created UploadView`
10. `RequestGateFilter` → `PostController` — `suggestTopics(currentUser, postId, request)` · Nhánh `Giai đoạn S2 — POST /api/v1/posts/{id}/topic-suggestions`
11. `PostController` → `PostServiceImpl` — `requireAuthorEditable(authorId, postId)`
12. `PostServiceImpl` → `PostRepository` — `findById(postId)`
13. `PostRepository` → `PostServiceImpl` — `Optional~Post~`
14. `PostController` → `TopicSuggestionServiceImpl` — `suggestForPost(postId, authorId, title, contentText)`
15. `TopicSuggestionServiceImpl` → `TopicSuggestionServiceImpl` — `kiểm AI_TOPIC_SUGGESTION bật, rate limit 10/60s, từ >=20, tính SHA-256 contentHash`
16. `TopicSuggestionServiceImpl` → `AiServiceImpl` — `suggestTopics(title, contentText, activeCatalogNames, AiSubject.post(postId))`
17. `AiServiceImpl` → `TopicSuggestionServiceImpl` — `TopicSuggestionResult {validTopicNames}`
   - Ngữ cảnh: `Gọi OpenAI ngoài giao dịch DB (timeout 10s + 1 retry sau 2s), ghi AiDecisionLog`
18. `TopicSuggestionServiceImpl` → `TopicSuggestionServiceImpl` — `đánh dấu gợi ý cũ OUTDATED, lưu TopicSuggestion(VALID, contentHash) + SuggestedTopic (TX)` · Nhánh `Giai đoạn S2 — POST /api/v1/posts/{id}/topic-suggestions` → `Có ít nhất 1 Topic thuộc danh mục`
19. `TopicSuggestionServiceImpl` → `PostController` — `TopicSuggestionView`
20. `PostController` → `RequestGateFilter` — `200 OK TopicSuggestionView`
21. `TopicSuggestionServiceImpl` → `PostController` — `ném BusinessException(AI_UNAVAILABLE) -> ApiExceptionHandler trả 503` · Nhánh `Giai đoạn S2 — POST /api/v1/posts/{id}/topic-suggestions` → `AI lỗi hoặc không còn Topic hợp lệ`
22. `RequestGateFilter` → `PostController` — `createDraft(currentUser, request)` · Nhánh `Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)`
23. `PostController` → `PostServiceImpl` — `createDraft(authorId, draft) [Transactional]`
24. `PostServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
25. `UserQueryService` → `PostServiceImpl` — `UserRestriction`
26. `PostServiceImpl` → `PostController` — `ném BusinessException(POSTING_RESTRICTED) -> 403 (không ghi DB)` · Nhánh `Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)` → `!restriction.canCreatePost() (MEDIUM / HEAVY)`
27. `PostServiceImpl` → `PostServiceImpl` — `kiểm bài không trống, title<=150, từ<=6000, gradeLevel hợp lệ` · Nhánh `Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)` → `Hợp lệ cảnh cáo`
28. `PostServiceImpl` → `Post (entity)` — `Post.createDraft(authorId, groupId, title, content, gradeLevel, isAnonymous, now)`
29. `PostServiceImpl` → `PostRepository` — `save(post)`
30. `PostRepository` → `PostServiceImpl` — `Post (id đã sinh, managed)`
31. `PostServiceImpl` → `AttachmentServiceImpl` — `syncAttachments(postId, authorId, keep=[], add=uploadIds)`
32. `PostServiceImpl` → `PollServiceImpl` — `createFor(postId, draft.poll)` · Nhánh `Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)` → `Hợp lệ cảnh cáo` → `draft.poll != null`
33. `PostServiceImpl` → `ClassificationServiceImpl` — `assignToPost(postId, topicIds, tagNames, submitting=false)` · Nhánh `Giai đoạn S3 — POST /api/v1/posts (tạo nháp mới)` → `Hợp lệ cảnh cáo`
34. `ClassificationServiceImpl` → `PostServiceImpl` — `inactiveTagTexts`
35. `PostServiceImpl` → `Post (entity)` — `setInactiveTagText(inactiveTagTexts)`
36. `PostServiceImpl` → `PostController` — `PostDraftResponse`
   - Ngữ cảnh: `Kết thúc TX -> JPA dirty-checking flush Post & các bản ghi liên kết`
37. `PostController` → `RequestGateFilter` — `201 Created PostDraftResponse`

<!-- sequence-steps:end -->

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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `PostScanJob (5s)` → `PostScanService` — `pickTasks(BATCH) (PENDING chưa vào hàng + rescan_requested_at)`
2. `PostScanService` → `PostScanJob (5s)` — `List~ScanTask~`
3. `PostScanJob (5s)` → `PostScanService` — `callAi(t)` · Nhánh `Từng ScanTask t`
   - Ngữ cảnh: `Ngoài giao dịch DB (timeout 5s + 1 retry sau 2s)`
4. `PostScanService` → `AiService / OpenAI` — `scan(ScanInput, AiSubject.post(postId))`
5. `AiService / OpenAI` → `PostScanService` — `ModerationResult (SCORED / FAILED / AI_OFF) + lưu 1 AiDecisionLog`
6. `PostScanService` → `PostScanJob (5s)` — `ScanCall`
7. `PostScanJob (5s)` → `ContentWorkflowService` — `applyScan(t, call)`
   - Ngữ cảnh: `Giao dịch DB riêng (TransactionTemplate)`
8. `ContentWorkflowService` → `PostScanService` — `apply(t, call) — kiểm lại trạng thái & updatedAt / rescanRequestedAt`
9. `PostScanService` → `ContentWorkflowService` — `SKIPPED (bỏ kết quả cũ)` · Nhánh `Từng ScanTask t` → `Đã đổi trạng thái trong lúc quét`
10. `PostScanService` → `Post (entity)` — `markAiRejected(score, category, now)` · Nhánh `Từng ScanTask t` → `Bài mới gửi (NEW_SUBMISSION)` → `Điểm >= 0.9 (HIGH)`
11. `ContentWorkflowService` → `AiFindings & Notification` — `AiFindingsService.apply + thông báo từ chối / gộp DEC-198`
12. `PostScanService` → `Post (entity)` — `enterSystemReviewQueue / enterGroupReviewQueue (theo GroupPostPolicy)` · Nhánh `Từng ScanTask t` → `Bài mới gửi (NEW_SUBMISSION)` → `Điểm 0.5..0.9 hoặc FAILED / AI_OFF`
13. `PostScanService` → `Post (entity)` — `enterGroupReviewQueue(score)` · Nhánh `Từng ScanTask t` → `Bài mới gửi (NEW_SUBMISSION)` → `Điểm < 0.5 (CLEAN)` → `Nhóm bật duyệt trước và khác Owner`
14. `PostScanService` → `Post (entity)` — `publish(score, now) (publishedAt, needsEmbedding=true)` · Nhánh `Từng ScanTask t` → `Bài mới gửi (NEW_SUBMISSION)` → `Điểm < 0.5 (CLEAN)` → `Đủ điều kiện xuất bản`
15. `ContentWorkflowService` → `AiFindings & Notification` — `POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (nếu đủ điều kiện)`
16. `PostScanService` → `Post (entity)` — `clearRescanRequest()` · Nhánh `Từng ScanTask t` → `Quét lại bài đã sửa (RESCAN)`
17. `PostScanService` → `Post (entity)` — `markFlagged(score)` · Nhánh `Từng ScanTask t` → `Quét lại bài đã sửa (RESCAN)` → `Điểm >= 0.5 (kể cả >= 0.9)`
18. `ContentWorkflowService` → `AiFindings & Notification` — `AiFindingsService.apply (gắn cờ vào ReportCase OPEN)`
19. `ContentWorkflowService` → `PostScanJob (5s)` — `ScanApplied (đã commit)` · Nhánh `Từng ScanTask t`
20. `PostScanJob (5s)` → `SseService` — `push(authorId, "post.scan-completed", {postId, publishState, outcome})` · Nhánh `Từng ScanTask t` → `applied != SKIPPED`
   - Ngữ cảnh: `Sau commit`

<!-- sequence-steps:end -->
