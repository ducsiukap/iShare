<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể Tạo, gửi và sửa bài viết ngoài nhóm (M03). -->

# 5. Thiết kế theo module

## 5.3. Tạo, lưu nháp, gửi đăng và sửa bài viết ngoài nhóm

Biến thể **Bài viết ngoài nhóm** (`M03_non-group-post`, `group_id = null`) phục vụ người dùng đã đăng nhập (`ACT-002` User, `ACT-003` Mod/Admin) soạn bài viết mới với nội dung giàu định dạng Tiptap + LaTeX, đính kèm tệp tạm (`POST /attachments`), cấu hình bình chọn (poll) khi còn nháp, sử dụng gợi ý Chủ đề bằng AI (`FR-M05-02`), lưu nháp, gửi đăng (hoặc gửi lại bài bị từ chối) và sửa bài đã gửi kèm lịch sử sửa (`PostRevision`) và quét lại ngầm (`PostScanJob`).

- **Điểm vào & kết quả:** Bắt đầu từ `/write` hoặc `/p/:id/edit` (`SCR-M03-01`) và kết thúc tại `/p/:id` (`SCR-M03-02`) với trạng thái bài `DRAFT`, `PENDING` (`PENDING_SCAN` → `PUBLISHED` / hàng chờ Mod hệ thống `isInReviewQueue = true` / `REJECTED` kèm nhóm vi phạm), `PUBLISHED` ngay (khi `ADMIN` miễn quét hoặc AI tắt lúc gửi), hoặc `FLAGGED` (khi quét lại bài đã sửa cho điểm ≥ 0.5).
- **Tài liệu nguồn & liên kết:** Yêu cầu đã chốt (`FR-M03` v1.10, `FR-M05` v1.7, `FR-M11` v1.3), kịch bản (`SC-M03` v1.5 — *Đang soạn*), kiến trúc (`ARCH-001` v0.5 — *Chờ duyệt triển khai*), [Chi tiết dùng chung](../M03_common/detail.md), [Phân tích & thiết kế tĩnh](analysis-design.md), [Chi tiết triển khai](detail.md).

---

### 5.3.2. Biểu đồ lớp

Toàn bộ ánh xạ chi tiết từng màn hình, control và thao tác logic `A01..A08` nằm trong [Phân tích & thiết kế tĩnh](analysis-design.md). Ở mức thiết kế kỹ thuật, biến thể tách rõ hai phía Client (React + TypeScript SPA) và Server (Spring Boot modular monolith 4 layer theo `ARCH-001 §5.2–5.3`).

#### Phía Client

Phía Client tái sử dụng bộ trang và thành phần dùng chung của feature `post` (`PostEditorPage`, `PostEditor`, `AttachmentUploader`, `PollEditor`, `PostDetailPage`) kết hợp với thành phần phân loại của feature `topic` (`TopicPicker`, `TagField`) và hạ tầng `shared/` (`api.ts`, `auth.ts`, `sse.ts`). Với bài viết ngoài nhóm (`groupId = null`), `PostEditorPage` ẩn hoàn toàn banner nhóm và công tắc đăng ẩn danh (`FR-M11-12.09`), đồng thời lắng nghe sự kiện SSE `post.scan-completed` trên `PostDetailPage` để tự động làm mới kết quả sau khi `PostScanJob` hoàn tất.

[![Biểu đồ lớp phía Client cho luồng bài viết ngoài nhóm](../M03_common/diagrams/client-classes.svg)](../M03_common/diagrams/client-classes.svg)

#### Phía Server

Phía Server gom toàn bộ điểm vào HTTP và điều phối liên module qua `PostController`, `AttachmentController`, `ContentWorkflowController` và `PostScanJob` (lớp `workflow` tầng trên cùng). Module `post` (tầng 4) chỉ gọi xuống `user`, `ai`, `topic`, `common` (không phụ thuộc `group` ở biến thể này); mọi lệnh cần phát thông báo hoặc tích hợp `AiFindingsService` (`POST /posts/{id}/submit`, `PUT /posts/{id}`, `PostScanJob`) được điều phối tập trung tại `ContentWorkflowServiceImpl`, bảo đảm giao dịch ghi nguyên tử trong `TransactionTemplate` và chỉ đẩy SSE sau khi commit (`ARCH-001 §5.5`).

- **Bất biến & phụ thuộc chờ cập nhật:** `Post` chỉ cho phép `poll` khi `DRAFT`; bài ngoài nhóm luôn có `isAnonymous = false`; sửa bài đã gửi luôn tạo `PostRevision` trước khi ghi đè; phụ thuộc chờ bổ sung vào `DB-M03`/`CD-M03` gồm `posts.rescan_requested_at`, `posts.inactive_tag_text`, bảng `post_attachment_uploads` và `topic_suggestions.content_hash` (`DB-M05`/`CD-M05`).

[![Biểu đồ lớp phía Server hợp nhất cho luồng bài viết ngoài nhóm](diagrams/server-classes.svg)](diagrams/server-classes.svg)

---

### 5.3.3. Biểu đồ tuần tự

Các sơ đồ dưới đây được cô đọng từ [Chi tiết triển khai](detail.md) để giữ rõ thành phần chính, rẽ nhánh nghiệp vụ, khởi tạo đối tượng, ranh giới giao dịch và kết quả trả về; chi tiết cấp lời gọi đầy đủ và toàn bộ ma trận kiểm chứng xem tại [detail.md](detail.md#2-thực-thi-theo-thứ-tự-lời-gọi).

#### Client

Sơ đồ tóm tắt hành trình tác giả từ tải tệp tạm / gợi ý Chủ đề (`SC-M03-001`, `FR-M05-02`), lưu nháp, gửi bài / gửi lại (`SC-M03-004`), sửa bài đã gửi (`SC-M03-011`) đến nhận kết quả quét qua SSE `post.scan-completed` trên `PostDetailPage`.

```mermaid
sequenceDiagram
    autonumber
    actor Author as Tác giả
    participant Editor as PostEditorPage (SCR-M03-01)
    participant Api as Feature API & shared/api.ts
    participant Server as Server (/api/v1)
    participant Detail as PostDetailPage (SCR-M03-02)
    participant Sse as shared/sse.ts

    opt Tải tệp tạm (SC-M03-001 E7-E13)
        Author->>Editor: chọn ảnh (<=5MB, <=10) hoặc tài liệu (<=20MB, <=3)
        Editor->>Api: apiUpload('/attachments', file)
        Api->>Server: POST /api/v1/attachments
        Server-->>Editor: 201 UploadView {uploadId, url} hoặc 400/413 báo lỗi tại FileDrop
    end

    opt Gợi ý Chủ đề AI (FR-M05-02)
        Author->>Editor: bấm "Gợi ý chủ đề" (nếu chưa có postId thì tự POST /posts trước)
        Editor->>Api: suggestTopics(postId, {title, contentText})
        Api->>Server: POST /api/v1/posts/{id}/topic-suggestions
        Server-->>Editor: 200 chọn sẵn 1-3 Topic (lưu contentHash) hoặc 400/429/503 không chặn
    end

    alt Lưu nháp (SC-M03-001 M5-M6, E1-E6)
        Author->>Editor: bấm "Lưu nháp"
        Editor->>Api: createDraft / updatePost (kèm attachments {keep, add})
        Api->>Server: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
        Server-->>Editor: 201/200 PostDraftResponse (lưu postId, mốc lưu) hoặc 400/403 giữ nguyên nội dung
    else Gửi bài / Gửi lại bài bị từ chối (SC-M03-004 M1-M4, E1-E17, E31)
        Author->>Editor: bấm "Gửi bài" / "Gửi lại" (tự POST/PUT trước nếu chưa lưu hoặc isDirty)
        Editor->>Api: submitPost(postId)
        Api->>Server: POST /api/v1/posts/{id}/submit
        alt 200 PENDING_SCAN (User/Mod, AI bật)
            Server-->>Editor: 200 {publishState: PENDING, outcome: PENDING_SCAN}
            Editor->>Detail: chuyển /p/{postId} -> GET /posts/{id} (hiện "Đang kiểm duyệt")
            Server-->>Sse: SSE "post.scan-completed" {postId, publishState, outcome}
            Sse-->>Detail: làm mới GET /posts/{id} -> Đã đăng / Chờ Mod / Bị từ chối + nhóm vi phạm
        else 200 PUBLISHED (Admin miễn quét hoặc AI tắt)
            Server-->>Editor: 200 {publishState: PUBLISHED, publishedAt}
            Editor->>Detail: chuyển /p/{postId} -> hiển thị bài Đã đăng ngay
        else 400 / 403 / 409
            Server-->>Editor: ProblemDetail -> mở khóa nút, hiện lỗi tại chỗ, giữ nguyên bài soạn
        end
    else Sửa bài đã gửi (SC-M03-011 M3-M6, E1-E21)
        Author->>Editor: bấm "Lưu thay đổi"
        Editor->>Api: updatePost(postId, payload)
        Api->>Server: PUT /api/v1/posts/{id}
        Server-->>Editor: 200 PostDraftResponse hoặc 400/403/409
        Editor->>Detail: chuyển /p/{postId} -> hiện nội dung mới + nhãn "(đã chỉnh sửa)"
    end
```

![Sơ đồ tuần tự Client tóm tắt cho biến thể Bài viết ngoài nhóm](diagrams/report-non-group-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Tác giả` → `PostEditorPage (SCR-M03-01)` — `chọn ảnh (<=5MB, <=10) hoặc tài liệu (<=20MB, <=3)` · Nhánh `Tải tệp tạm (SC-M03-001 E7-E13)`
2. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `apiUpload('/attachments', file)`
3. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/attachments`
4. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `201 UploadView {uploadId, url} hoặc 400/413 báo lỗi tại FileDrop`
5. `Tác giả` → `PostEditorPage (SCR-M03-01)` — `bấm "Gợi ý chủ đề" (nếu chưa có postId thì tự POST /posts trước)` · Nhánh `Gợi ý Chủ đề AI (FR-M05-02)`
6. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `suggestTopics(postId, {title, contentText})`
7. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/topic-suggestions`
8. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 chọn sẵn 1-3 Topic (lưu contentHash) hoặc 400/429/503 không chặn`
9. `Tác giả` → `PostEditorPage (SCR-M03-01)` — `bấm "Lưu nháp"` · Nhánh `Lưu nháp (SC-M03-001 M5-M6, E1-E6)`
10. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `createDraft / updatePost (kèm attachments {keep, add})`
11. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts hoặc PUT /api/v1/posts/{id}`
12. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `201/200 PostDraftResponse (lưu postId, mốc lưu) hoặc 400/403 giữ nguyên nội dung`
13. `Tác giả` → `PostEditorPage (SCR-M03-01)` — `bấm "Gửi bài" / "Gửi lại" (tự POST/PUT trước nếu chưa lưu hoặc isDirty)` · Nhánh `Gửi bài / Gửi lại bài bị từ chối (SC-M03-004 M1-M4, E1-E17, E31)`
14. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `submitPost(postId)`
15. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/submit`
16. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PENDING, outcome: PENDING_SCAN}` · Nhánh `Gửi bài / Gửi lại bài bị từ chối (SC-M03-004 M1-M4, E1-E17, E31)` → `200 PENDING_SCAN (User/Mod, AI bật)`
17. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> GET /posts/{id} (hiện "Đang kiểm duyệt")`
18. `Server (/api/v1)` → `shared/sse.ts` — `SSE "post.scan-completed" {postId, publishState, outcome}`
19. `shared/sse.ts` → `PostDetailPage (SCR-M03-02)` — `làm mới GET /posts/{id} -> Đã đăng / Chờ Mod / Bị từ chối + nhóm vi phạm`
20. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PUBLISHED, publishedAt}` · Nhánh `Gửi bài / Gửi lại bài bị từ chối (SC-M03-004 M1-M4, E1-E17, E31)` → `200 PUBLISHED (Admin miễn quét hoặc AI tắt)`
21. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiển thị bài Đã đăng ngay`
22. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `ProblemDetail -> mở khóa nút, hiện lỗi tại chỗ, giữ nguyên bài soạn` · Nhánh `Gửi bài / Gửi lại bài bị từ chối (SC-M03-004 M1-M4, E1-E17, E31)` → `400 / 403 / 409`
23. `Tác giả` → `PostEditorPage (SCR-M03-01)` — `bấm "Lưu thay đổi"` · Nhánh `Sửa bài đã gửi (SC-M03-011 M3-M6, E1-E21)`
24. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `updatePost(postId, payload)`
25. `Feature API & shared/api.ts` → `Server (/api/v1)` — `PUT /api/v1/posts/{id}`
26. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 PostDraftResponse hoặc 400/403/409`
27. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện nội dung mới + nhãn "(đã chỉnh sửa)"`

<!-- sequence-steps:end -->

#### Server

**1. Luồng đồng bộ — Tạo nháp, Gửi bài và Sửa bài đã gửi (`POST /posts`, `POST /posts/{id}/submit`, `PUT /posts/{id}`):**

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGate & Controller
    participant WfSvc as ContentWorkflowService
    participant PostSvc as PostService
    participant PostRepo as Post & Revision Repo
    participant PostEnt as Post (entity)
    participant TopicUser as UserQuery & Topic Services
    participant NotiSse as Notification & SseService

    Note over Gate: JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)

    alt Tạo bài nháp (POST /api/v1/posts — SC-M03-001)
        Gate->>PostSvc: createDraft(authorId, draft) [Transactional]
        PostSvc->>TopicUser: getRestriction(authorId) -> kiểm canCreatePost() (403 nếu MEDIUM/HEAVY)
        PostSvc->>PostEnt: Post.createDraft(...) (DRAFT/NORMAL/NONE, cấm isAnonymous=true)
        PostSvc->>PostRepo: save(post) + gắn tệp tạm, poll nháp, Mention
        PostSvc->>TopicUser: ClassificationService.assignToPost(..., submitting=false) -> inactiveTagText
        PostSvc->>PostEnt: setInactiveTagText(inactiveTagText)
        PostSvc-->>Gate: 201 Created PostDraftResponse
    else Gửi bài ngoài nhóm (POST /api/v1/posts/{id}/submit — SC-M03-004)
        Gate->>WfSvc: submitPost(currentUser, postId)
        WfSvc->>PostSvc: submit(currentUser, postId) [TransactionTemplate]
        PostSvc->>PostRepo: findById(postId) -> Post (managed)
        PostSvc->>TopicUser: kiểm canCreatePost(), 1-3 Topic hoạt động, recordFeedback(contentHash)
        alt ADMIN miễn quét (BR-M03-51) hoặc AI_MODERATION tắt (BR-M03-22)
            PostSvc->>PostEnt: publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)
            WfSvc->>NotiSse: lưu POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (cùng TX)
            Note over WfSvc,NotiSse: Commit TX -> đẩy SSE thông báo sau commit
            WfSvc-->>Gate: 200 OK {publishState: PUBLISHED, outcome: PUBLISHED}
        else User/Mod và AI bật
            PostSvc->>PostEnt: markPendingScan(now) (PENDING, isInReviewQueue=false)
            Note over WfSvc: Commit TX -> flush Post, chờ PostScanJob
            WfSvc-->>Gate: 200 OK {publishState: PENDING, outcome: PENDING_SCAN}
        end
    else Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)
        Gate->>WfSvc: updatePost(currentUser, postId, draft)
        WfSvc->>PostSvc: update(currentUser, postId, draft) [TransactionTemplate]
        PostSvc->>PostRepo: findById(postId) -> kiểm tác giả & trạng thái sửa (DRAFT/REJECTED/PUBLISHED/HIDDEN)
        opt publishState != DRAFT
            PostSvc->>PostRepo: save(PostRevision.snapshotOf(post, now))
        end
        PostSvc->>PostEnt: applyEdit(...) + đồng bộ tệp, Mention, SummaryService.invalidate
        PostSvc->>TopicUser: assignToPost(submitting=true) & recordFeedback(...)
        alt Topic không hợp lệ (ca lỗi sau mutation — SC-M03-011 E17)
            TopicUser-->>Gate: ném VALIDATION_FAILED -> rollback cả PostRevision & Post, trả 400
        else Hợp lệ
            opt PUBLISHED && !isAdmin && AI_MODERATION bật
                PostSvc->>PostEnt: requestRescan(now) (đặt rescan_requested_at, giữ PUBLISHED)
            end
            opt PUBLISHED và có @mention mới
                WfSvc->>NotiSse: lưu MENTION trong TX -> đẩy SSE sau commit
            end
            WfSvc-->>Gate: 200 OK PostDraftResponse
        end
    end
```

![Sơ đồ tuần tự Server tóm tắt cho biến thể Bài viết ngoài nhóm](diagrams/report-non-group-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGate & Controller` → `PostService` — `createDraft(authorId, draft) [Transactional]` · Nhánh `Tạo bài nháp (POST /api/v1/posts — SC-M03-001)`
   - Ngữ cảnh: `JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)`
2. `PostService` → `UserQuery & Topic Services` — `getRestriction(authorId) -> kiểm canCreatePost() (403 nếu MEDIUM/HEAVY)`
3. `PostService` → `Post (entity)` — `Post.createDraft(...) (DRAFT/NORMAL/NONE, cấm isAnonymous=true)`
4. `PostService` → `Post & Revision Repo` — `save(post) + gắn tệp tạm, poll nháp, Mention`
5. `PostService` → `UserQuery & Topic Services` — `ClassificationService.assignToPost(..., submitting=false) -> inactiveTagText`
6. `PostService` → `Post (entity)` — `setInactiveTagText(inactiveTagText)`
7. `PostService` → `RequestGate & Controller` — `201 Created PostDraftResponse`
8. `RequestGate & Controller` → `ContentWorkflowService` — `submitPost(currentUser, postId)` · Nhánh `Gửi bài ngoài nhóm (POST /api/v1/posts/{id}/submit — SC-M03-004)`
9. `ContentWorkflowService` → `PostService` — `submit(currentUser, postId) [TransactionTemplate]`
10. `PostService` → `Post & Revision Repo` — `findById(postId) -> Post (managed)`
11. `PostService` → `UserQuery & Topic Services` — `kiểm canCreatePost(), 1-3 Topic hoạt động, recordFeedback(contentHash)`
12. `PostService` → `Post (entity)` — `publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)` · Nhánh `Gửi bài ngoài nhóm (POST /api/v1/posts/{id}/submit — SC-M03-004)` → `ADMIN miễn quét (BR-M03-51) hoặc AI_MODERATION tắt (BR-M03-22)`
13. `ContentWorkflowService` → `Notification & SseService` — `lưu POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (cùng TX)`
14. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK {publishState: PUBLISHED, outcome: PUBLISHED}`
   - Ngữ cảnh: `Commit TX -> đẩy SSE thông báo sau commit`
15. `PostService` → `Post (entity)` — `markPendingScan(now) (PENDING, isInReviewQueue=false)` · Nhánh `Gửi bài ngoài nhóm (POST /api/v1/posts/{id}/submit — SC-M03-004)` → `User/Mod và AI bật`
16. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK {publishState: PENDING, outcome: PENDING_SCAN}`
   - Ngữ cảnh: `Commit TX -> flush Post, chờ PostScanJob`
17. `RequestGate & Controller` → `ContentWorkflowService` — `updatePost(currentUser, postId, draft)` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)`
18. `ContentWorkflowService` → `PostService` — `update(currentUser, postId, draft) [TransactionTemplate]`
19. `PostService` → `Post & Revision Repo` — `findById(postId) -> kiểm tác giả & trạng thái sửa (DRAFT/REJECTED/PUBLISHED/HIDDEN)`
20. `PostService` → `Post & Revision Repo` — `save(PostRevision.snapshotOf(post, now))` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)` → `publishState != DRAFT`
21. `PostService` → `Post (entity)` — `applyEdit(...) + đồng bộ tệp, Mention, SummaryService.invalidate` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)`
22. `PostService` → `UserQuery & Topic Services` — `assignToPost(submitting=true) & recordFeedback(...)`
23. `UserQuery & Topic Services` → `RequestGate & Controller` — `ném VALIDATION_FAILED -> rollback cả PostRevision & Post, trả 400` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)` → `Topic không hợp lệ (ca lỗi sau mutation — SC-M03-011 E17)`
24. `PostService` → `Post (entity)` — `requestRescan(now) (đặt rescan_requested_at, giữ PUBLISHED)` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)` → `Hợp lệ` → `PUBLISHED && !isAdmin && AI_MODERATION bật`
25. `ContentWorkflowService` → `Notification & SseService` — `lưu MENTION trong TX -> đẩy SSE sau commit` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)` → `Hợp lệ` → `PUBLISHED và có @mention mới`
26. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK PostDraftResponse` · Nhánh `Sửa bài đã gửi (PUT /api/v1/posts/{id} — SC-M03-011)` → `Hợp lệ`

<!-- sequence-steps:end -->

**2. Luồng nền dùng chung — `PostScanJob` quét AI 5 giây và đẩy SSE `post.scan-completed`:**

Nhúng sơ đồ tuần tự tóm tắt `PostScanJob` tại **[M03_common/detail.md §5.4](../M03_common/detail.md#54-sơ-đồ-tuần-tự-tóm-tắt-cho-báo-cáo--postscanjob-nhúng-vào-reportmd-của-cả-hai-biến-thể)** (với bài ngoài nhóm: `score < 0.5` → `PUBLISHED`; `0.5 ≤ score < 0.9` hoặc lỗi sau retry / `AI_OFF` → `isInReviewQueue = true`; `score ≥ 0.9` → `REJECTED` + `AiFindingsService`; quét lại `≥ 0.5` → `FLAGGED`).

[![Sơ đồ tuần tự tóm tắt cho báo cáo: PostScanJob quét AI bất đồng bộ](../M03_common/diagrams/report-common-scan-job-sequence.svg)](../M03_common/diagrams/report-common-scan-job-sequence.svg)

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
