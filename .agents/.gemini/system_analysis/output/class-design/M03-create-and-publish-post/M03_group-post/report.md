<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể Tạo, gửi và sửa bài viết trong nhóm (M03_group-post). -->

# 5. Thiết kế theo module

## 5.3. Tạo, lưu nháp, gửi đăng và sửa bài viết trong nhóm

Biến thể **Bài viết trong nhóm** (`M03_group-post`, `group_id != null`) mở rộng luồng soạn và xuất bản bài viết của `M03` vào ngữ cảnh nhóm Public hoặc Private (`FR-M11-12`, `FR-M11-10`, `FR-M11-15`, `FR-M11-16`, `FR-M11-17`). Biến thể kiểm soát công tắc toàn cục `GROUP_ENABLED` (chỉ `ADMIN` được đi qua khi tắt), xác thực tư cách thành viên và trạng thái nhóm (`NORMAL` / `LOCKED` / `HIDDEN` / đã xóa mềm) qua cơ chế đảo chiều phụ thuộc `GroupPostPolicy`, hỗ trợ đăng bài ẩn danh (`is_anonymous`), áp dụng ma trận duyệt trước của nhóm sau khi qua bước quét AI (hoặc khi AI tắt / `ADMIN` miễn quét), lọc phạm vi thông báo follower cho bài ẩn danh / nhóm Private, và xử lý quyền sửa bài sau khi rời nhóm Public so với nhóm Private.

- **Điểm vào & kết quả:** Bắt đầu từ trang nhóm `/g/:id` (`SCR-M11-03`) → `/write?group={id}` hoặc từ bài nhóm của tác giả `/p/:id/edit` (`SCR-M03-01`), và kết thúc tại `/p/:id` (`SCR-M03-02`) với kết quả `DRAFT`, `PENDING_SCAN` (chờ `PostScanJob` 5 giây), `QUEUED_GROUP_REVIEW` (`isAwaitingGroupReview = true`), `PUBLISHED` ngay (khi `ADMIN`/AI tắt và là `OWNER` hoặc `!isPreApprovalOn`), `REJECTED` (điểm AI ≥ 0.9 kèm nhóm vi phạm), hoặc `FLAGGED` (khi quét lại bài đã sửa có điểm ≥ 0.5).
- **Tài liệu nguồn & liên kết:** Yêu cầu đã chốt (`FR-M03` v1.10, `FR-M05` v1.7, `FR-M11` v1.3), kịch bản (`SC-M03` v1.5 — *Đang soạn*), kiến trúc (`ARCH-001` v0.5 — *Chờ duyệt triển khai*), [Chi tiết dùng chung](../M03_common/detail.md), [Phân tích & thiết kế tĩnh](analysis-design.md), [Chi tiết triển khai](detail.md).

---

### 5.3.2. Biểu đồ lớp

Toàn bộ ánh xạ màn hình `SCR-M11-03` / `SCR-M03-01` / `SCR-M03-02`, control, trạng thái ẩn và thao tác logic `G01..G06` nằm trong [Phân tích & thiết kế tĩnh](analysis-design.md). Thiết kế kỹ thuật tách rõ phía Client và phía Server theo kiến trúc modular monolith 4 tầng của `ARCH-001 §5.2–5.3`.

#### Phía Client

Phía Client dùng chung bộ thành phần trình soạn thảo và chi tiết bài viết của feature `post` (`PostEditorPage`, `PostEditor`, `AttachmentUploader`, `PollEditor`, `PostDetailPage`) kết hợp với `GroupApi.getGroup(groupId)` từ feature `group` và `shared/` (`api.ts`, `auth.ts`, `sse.ts`). Khi có tham số `groupId`, `PostEditorPage` hiển thị banner `"Đăng trong nhóm: <tên nhóm>"`, chỉ bật công tắc `"Đăng ẩn danh"` khi `groupContext.anonymousAllowed === true`, khóa tạo nháp/gửi bài nếu nhóm `LOCKED` hoặc người dùng không còn là thành viên, và dùng `PostDetailPage` kết hợp SSE `post.scan-completed` để phản ánh chuyển trạng thái sang `PUBLISHED`, chờ duyệt nhóm (`isAwaitingGroupReview`), chờ Mod hệ thống (`isInReviewQueue`) hoặc `REJECTED`.

[![Biểu đồ lớp phía Client cho luồng bài viết trong nhóm](../M03_common/diagrams/client-classes.svg)](../M03_common/diagrams/client-classes.svg)

#### Phía Server

Phía Server tuân thủ chặt chiều phụ thuộc 4 tầng của `ARCH-001 §5.2`: module `post` (tầng 4) không gọi trực tiếp xuống `group` (tầng 5) mà định nghĩa cổng SPI `GroupPostPolicy` (`evaluate`, `canView`, `canEditOwnContent`, `canSeeAnonymousAuthor`) để `group` cài đặt bằng `GroupPostPolicyImpl`. Lớp `workflow` (tầng 7 — `ContentWorkflowController`, `ContentWorkflowServiceImpl`, `PostScanJob`) điều phối công tắc `GROUP_ENABLED` qua `FeatureSwitchService.requireOn`, gọi `PostServiceImpl` / `PostScanServiceImpl`, dùng `GroupQueryService.isMember` để lọc thông báo `FOLLOWED_USER_NEW_POST` cho nhóm Private và bỏ qua hoàn toàn khi `isAnonymous = true`, cuối cùng chỉ phát SSE `post.scan-completed` sau khi giao dịch DB commit (`ARCH-001 §5.5`).

- **Bất biến & phụ thuộc chờ cập nhật:** `GROUP_ENABLED = OFF` chặn mọi thao tác bài nhóm với mã `403 FEATURE_DISABLED` trừ `ADMIN` (`FR-M11-17.03`); `ADMIN` vẫn đi qua hàng chờ duyệt trước của nhóm nếu không là `OWNER` (`FR-M11-12.06`); `OWNER` nghi ngờ AI `[0.5, 0.9)` hoặc lỗi AI vào hàng chờ Mod hệ thống (`isInReviewQueue = true`) thay vì tự duyệt (`FR-M11-12.17/19`); rời nhóm Public vẫn sửa được bài đã gửi còn rời nhóm Private thì bị từ chối (`404 NOT_FOUND`). Phụ thuộc chờ đồng bộ vào `DB-M03`/`CD-M03` gồm `posts.rescan_requested_at`, `posts.inactive_tag_text`, bảng `post_attachment_uploads`, xác nhận `posts.group_holder_id` (`R-M11-09`), và `topic_suggestions.content_hash` (`DB-M05`/`CD-M05`).

[![Biểu đồ lớp phía Server hợp nhất cho luồng bài viết trong nhóm](diagrams/server-classes.svg)](diagrams/server-classes.svg)

---

### 5.3.3. Biểu đồ tuần tự

Các sơ đồ dưới đây được cô đọng từ [Chi tiết triển khai](detail.md) để làm nổi bật điểm kiểm tra `GROUP_ENABLED`, cổng SPI `GroupPostPolicy`, nhánh ẩn danh, ma trận duyệt trước của nhóm và ranh giới giao dịch; chi tiết từng bước gọi đầy đủ và ma trận kiểm chứng xem tại [detail.md](detail.md#2-thực-thi-theo-thứ-tự-lời-gọi).

#### Client

Sơ đồ tóm tắt luồng từ `SCR-M11-03` vào `PostEditorPage` với ngữ cảnh nhóm (`GET /groups/{id}`), lưu nháp (kèm `groupId`, `isAnonymous`), gửi bài / gửi lại, sửa bài đã gửi (bao gồm ca đã rời nhóm Public/Private) và nhận cập nhật SSE `post.scan-completed` trên `PostDetailPage`.

```mermaid
sequenceDiagram
    autonumber
    actor Member as Thành viên / Owner
    participant GroupPage as GroupDetailPage (SCR-M11-03)
    participant Editor as PostEditorPage (SCR-M03-01)
    participant Api as Feature API & shared/api.ts
    participant Server as Server (/api/v1)
    participant Detail as PostDetailPage (SCR-M03-02)
    participant Sse as shared/sse.ts

    Member->>GroupPage: bấm "Đăng bài trong nhóm"
    GroupPage->>Editor: điều hướng /write?group={groupId}
    Editor->>Api: getGroup(groupId)
    Api->>Server: GET /api/v1/groups/{groupId}
    alt 200 OK (nhóm hoạt động, đang là thành viên)
        Server-->>Editor: GroupView {name, privacy, isPreApprovalOn, isAnonymousOn, modState, myRole}
        Editor-->>Member: hiện banner nhóm và công tắc "Đăng ẩn danh" (nếu isAnonymousOn=true)
    else 403 FEATURE_DISABLED / 403 GROUP_LOCKED / 404
        Server-->>Editor: ProblemDetail -> hiện banner lỗi và khóa nút Lưu nháp / Gửi bài
    end

    alt Lưu nháp bài nhóm (POST / PUT)
        Member->>Editor: nhập nội dung, bật/tắt isAnonymous, bấm "Lưu nháp"
        Editor->>Api: createDraft / updatePost (kèm groupId, isAnonymous, attachments)
        Api->>Server: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
        Server-->>Editor: 201/200 PostDraftResponse hoặc 400/403 (giữ nguyên nội dung)
    else Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)
        Member->>Editor: bấm "Gửi bài" (tự POST/PUT trước nếu chưa lưu hoặc isDirty)
        Editor->>Api: submitPost(postId)
        Api->>Server: POST /api/v1/posts/{id}/submit
        alt 200 PENDING_SCAN (User/Mod khi AI bật)
            Server-->>Editor: 200 {publishState: PENDING, outcome: PENDING_SCAN}
            Editor->>Detail: chuyển /p/{postId} -> hiện "Đang kiểm duyệt"
            Server-->>Sse: SSE "post.scan-completed" {postId, publishState, outcome}
            Sse-->>Detail: làm mới GET /posts/{id} -> Đã đăng / Chờ duyệt nhóm / Chờ Mod / Bị từ chối
        else 200 QUEUED_GROUP_REVIEW (Admin hoặc AI tắt, khác Owner, duyệt trước bật)
            Server-->>Editor: 200 {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}
            Editor->>Detail: chuyển /p/{postId} -> hiện "Đang chờ quản trị nhóm duyệt"
        else 200 PUBLISHED (Admin/AI tắt, Owner hoặc duyệt trước tắt)
            Server-->>Editor: 200 {publishState: PUBLISHED, publishedAt}
            Editor->>Detail: chuyển /p/{postId} -> hiện bài Đã đăng ngay
        else 400 / 403 / 404 / 409
            Server-->>Editor: ProblemDetail -> mở khóa nút, hiện lỗi, giữ nguyên bài soạn
        end
    else Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id} — FR-M11-10.08/09)
        Member->>Editor: bấm "Lưu thay đổi"
        Editor->>Api: updatePost(postId, payload)
        Api->>Server: PUT /api/v1/posts/{id}
        Server-->>Editor: 200 PostDraftResponse (rời nhóm Public vẫn sửa được) hoặc 403/404 (rời nhóm Private)
        Editor->>Detail: chuyển /p/{postId} -> hiện nội dung mới + nhãn "(đã chỉnh sửa)"
    end
```

![Sơ đồ tuần tự Client tóm tắt cho biến thể Bài viết trong nhóm](diagrams/report-group-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Thành viên / Owner` → `GroupDetailPage (SCR-M11-03)` — `bấm "Đăng bài trong nhóm"`
2. `GroupDetailPage (SCR-M11-03)` → `PostEditorPage (SCR-M03-01)` — `điều hướng /write?group={groupId}`
3. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `getGroup(groupId)`
4. `Feature API & shared/api.ts` → `Server (/api/v1)` — `GET /api/v1/groups/{groupId}`
5. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `GroupView {name, privacy, isPreApprovalOn, isAnonymousOn, modState, myRole}` · Nhánh `200 OK (nhóm hoạt động, đang là thành viên)`
6. `PostEditorPage (SCR-M03-01)` → `Thành viên / Owner` — `hiện banner nhóm và công tắc "Đăng ẩn danh" (nếu isAnonymousOn=true)`
7. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `ProblemDetail -> hiện banner lỗi và khóa nút Lưu nháp / Gửi bài` · Nhánh `403 FEATURE_DISABLED / 403 GROUP_LOCKED / 404`
8. `Thành viên / Owner` → `PostEditorPage (SCR-M03-01)` — `nhập nội dung, bật/tắt isAnonymous, bấm "Lưu nháp"` · Nhánh `Lưu nháp bài nhóm (POST / PUT)`
9. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `createDraft / updatePost (kèm groupId, isAnonymous, attachments)`
10. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts hoặc PUT /api/v1/posts/{id}`
11. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `201/200 PostDraftResponse hoặc 400/403 (giữ nguyên nội dung)`
12. `Thành viên / Owner` → `PostEditorPage (SCR-M03-01)` — `bấm "Gửi bài" (tự POST/PUT trước nếu chưa lưu hoặc isDirty)` · Nhánh `Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)`
13. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `submitPost(postId)`
14. `Feature API & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/submit`
15. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PENDING, outcome: PENDING_SCAN}` · Nhánh `Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)` → `200 PENDING_SCAN (User/Mod khi AI bật)`
16. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện "Đang kiểm duyệt"`
17. `Server (/api/v1)` → `shared/sse.ts` — `SSE "post.scan-completed" {postId, publishState, outcome}`
18. `shared/sse.ts` → `PostDetailPage (SCR-M03-02)` — `làm mới GET /posts/{id} -> Đã đăng / Chờ duyệt nhóm / Chờ Mod / Bị từ chối`
19. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}` · Nhánh `Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)` → `200 QUEUED_GROUP_REVIEW (Admin hoặc AI tắt, khác Owner, duyệt trước bật)`
20. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện "Đang chờ quản trị nhóm duyệt"`
21. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 {publishState: PUBLISHED, publishedAt}` · Nhánh `Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)` → `200 PUBLISHED (Admin/AI tắt, Owner hoặc duyệt trước tắt)`
22. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện bài Đã đăng ngay`
23. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `ProblemDetail -> mở khóa nút, hiện lỗi, giữ nguyên bài soạn` · Nhánh `Gửi bài / Gửi lại trong nhóm (SC-M03-004 E18-E25, E28-E29, E32-E33)` → `400 / 403 / 404 / 409`
24. `Thành viên / Owner` → `PostEditorPage (SCR-M03-01)` — `bấm "Lưu thay đổi"` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id} — FR-M11-10.08/09)`
25. `PostEditorPage (SCR-M03-01)` → `Feature API & shared/api.ts` — `updatePost(postId, payload)`
26. `Feature API & shared/api.ts` → `Server (/api/v1)` — `PUT /api/v1/posts/{id}`
27. `Server (/api/v1)` → `PostEditorPage (SCR-M03-01)` — `200 PostDraftResponse (rời nhóm Public vẫn sửa được) hoặc 403/404 (rời nhóm Private)`
28. `PostEditorPage (SCR-M03-01)` → `PostDetailPage (SCR-M03-02)` — `chuyển /p/{postId} -> hiện nội dung mới + nhãn "(đã chỉnh sửa)"`

<!-- sequence-steps:end -->

#### Server

**1. Luồng đồng bộ — Tạo nháp, Gửi bài và Sửa bài trong nhóm (`POST /posts`, `POST /posts/{id}/submit`, `PUT /posts/{id}`):**

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGate & Controller
    participant Switch as FeatureSwitchService
    participant WfSvc as ContentWorkflowService
    participant PostSvc as PostService
    participant Policy as GroupPostPolicy (group SPI)
    participant PostRepo as Post & Revision Repo
    participant PostEnt as Post (entity)
    participant NotiSse as Notification, GroupQuery & Sse

    Note over Gate: JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)

    alt Tạo bài nháp trong nhóm (POST /api/v1/posts)
        Gate->>PostSvc: createDraft(authorId, draft) [Transactional]
        PostSvc->>Switch: requireOn(GROUP_ENABLED, currentUser) (ADMIN vượt cờ)
        PostSvc->>Policy: evaluate(authorId, groupId) -> kiểm thành viên, nhóm NORMAL, anonymousAllowed
        PostSvc->>PostEnt: Post.createDraft(..., groupId, isAnonymous)
        PostSvc->>PostRepo: save(post) + gắn tệp tạm, poll nháp, Topic/Tag, Mention
        PostSvc-->>Gate: 201 Created PostDraftResponse
    else Gửi bài trong nhóm (POST /api/v1/posts/{id}/submit)
        Gate->>WfSvc: submitPost(currentUser, postId)
        WfSvc->>PostSvc: submit(currentUser, postId) [TransactionTemplate]
        PostSvc->>PostRepo: findById(postId) -> kiểm tác giả & trạng thái DRAFT/REJECTED
        PostSvc->>Switch: requireOn(GROUP_ENABLED, currentUser)
        PostSvc->>Policy: evaluate(authorId, groupId) -> GroupPostContext {isOwner, preApprovalOn, anonymousAllowed}
        alt ADMIN miễn quét (BR-M03-51) hoặc AI_MODERATION tắt (FR-M11-12.14/20)
            alt !isOwner && preApprovalOn (E24, E32)
                PostSvc->>PostEnt: queueForGroupReview(now) (PENDING, isAwaitingGroupReview=true)
                Note over WfSvc: Commit TX -> trả QUEUED_GROUP_REVIEW
                WfSvc-->>Gate: 200 OK {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}
            else isOwner (kể cả Admin Owner E33) hoặc !preApprovalOn
                PostSvc->>PostEnt: publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)
                WfSvc->>NotiSse: lưu POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (bỏ qua nếu isAnonymous và lọc isMember nếu Private)
                Note over WfSvc,NotiSse: Commit TX -> đẩy SSE thông báo sau commit
                WfSvc-->>Gate: 200 OK {publishState: PUBLISHED, outcome: PUBLISHED}
            end
        else User/Mod và AI bật (E18-E23, E28-E29)
            PostSvc->>PostEnt: markPendingScan(now) (PENDING, chưa gán hàng chờ)
            Note over WfSvc: Commit TX -> chờ PostScanJob 5 giây
            WfSvc-->>Gate: 200 OK {publishState: PENDING, outcome: PENDING_SCAN}
        end
    else Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})
        Gate->>WfSvc: updatePost(currentUser, postId, draft)
        WfSvc->>PostSvc: update(currentUser, postId, draft) [TransactionTemplate]
        PostSvc->>Switch: requireOn(GROUP_ENABLED, currentUser)
        PostSvc->>Policy: canEditOwnContent(authorId, groupId) (Public cho sửa sau khi rời, Private từ chối 404)
        opt publishState != DRAFT
            PostSvc->>PostRepo: save(PostRevision.snapshotOf(post, now))
        end
        PostSvc->>PostEnt: applyEdit(...) + kiểm Topic/Tag, đồng bộ tệp, vô hiệu hóa tóm tắt
        alt Lỗi sau khi tạo PostRevision (ví dụ bật isAnonymous khi nhóm đã tắt — ca rollback C1)
            PostSvc-->>Gate: ném VALIDATION_FAILED -> rollback cả PostRevision & Post, trả 400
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

![Sơ đồ tuần tự Server tóm tắt cho biến thể Bài viết trong nhóm](diagrams/report-group-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGate & Controller` → `PostService` — `createDraft(authorId, draft) [Transactional]` · Nhánh `Tạo bài nháp trong nhóm (POST /api/v1/posts)`
   - Ngữ cảnh: `JWT + AccountGate (sid, role DB, bảo trì, BANNED, onboarding, policy)`
2. `PostService` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser) (ADMIN vượt cờ)`
3. `PostService` → `GroupPostPolicy (group SPI)` — `evaluate(authorId, groupId) -> kiểm thành viên, nhóm NORMAL, anonymousAllowed`
4. `PostService` → `Post (entity)` — `Post.createDraft(..., groupId, isAnonymous)`
5. `PostService` → `Post & Revision Repo` — `save(post) + gắn tệp tạm, poll nháp, Topic/Tag, Mention`
6. `PostService` → `RequestGate & Controller` — `201 Created PostDraftResponse`
7. `RequestGate & Controller` → `ContentWorkflowService` — `submitPost(currentUser, postId)` · Nhánh `Gửi bài trong nhóm (POST /api/v1/posts/{id}/submit)`
8. `ContentWorkflowService` → `PostService` — `submit(currentUser, postId) [TransactionTemplate]`
9. `PostService` → `Post & Revision Repo` — `findById(postId) -> kiểm tác giả & trạng thái DRAFT/REJECTED`
10. `PostService` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser)`
11. `PostService` → `GroupPostPolicy (group SPI)` — `evaluate(authorId, groupId) -> GroupPostContext {isOwner, preApprovalOn, anonymousAllowed}`
12. `PostService` → `Post (entity)` — `queueForGroupReview(now) (PENDING, isAwaitingGroupReview=true)` · Nhánh `Gửi bài trong nhóm (POST /api/v1/posts/{id}/submit)` → `ADMIN miễn quét (BR-M03-51) hoặc AI_MODERATION tắt (FR-M11-12.14/20)` → `!isOwner && preApprovalOn (E24, E32)`
13. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK {publishState: PENDING, outcome: QUEUED_GROUP_REVIEW}`
   - Ngữ cảnh: `Commit TX -> trả QUEUED_GROUP_REVIEW`
14. `PostService` → `Post (entity)` — `publish(null, now) (PUBLISHED, publishedAt, needsEmbedding=true)` · Nhánh `Gửi bài trong nhóm (POST /api/v1/posts/{id}/submit)` → `ADMIN miễn quét (BR-M03-51) hoặc AI_MODERATION tắt (FR-M11-12.14/20)` → `isOwner (kể cả Admin Owner E33) hoặc !preApprovalOn`
15. `ContentWorkflowService` → `Notification, GroupQuery & Sse` — `lưu POST_PUBLISHED, MENTION, FOLLOWED_USER_NEW_POST (bỏ qua nếu isAnonymous và lọc isMember nếu Private)`
16. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK {publishState: PUBLISHED, outcome: PUBLISHED}`
   - Ngữ cảnh: `Commit TX -> đẩy SSE thông báo sau commit`
17. `PostService` → `Post (entity)` — `markPendingScan(now) (PENDING, chưa gán hàng chờ)` · Nhánh `Gửi bài trong nhóm (POST /api/v1/posts/{id}/submit)` → `User/Mod và AI bật (E18-E23, E28-E29)`
18. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK {publishState: PENDING, outcome: PENDING_SCAN}`
   - Ngữ cảnh: `Commit TX -> chờ PostScanJob 5 giây`
19. `RequestGate & Controller` → `ContentWorkflowService` — `updatePost(currentUser, postId, draft)` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})`
20. `ContentWorkflowService` → `PostService` — `update(currentUser, postId, draft) [TransactionTemplate]`
21. `PostService` → `FeatureSwitchService` — `requireOn(GROUP_ENABLED, currentUser)`
22. `PostService` → `GroupPostPolicy (group SPI)` — `canEditOwnContent(authorId, groupId) (Public cho sửa sau khi rời, Private từ chối 404)`
23. `PostService` → `Post & Revision Repo` — `save(PostRevision.snapshotOf(post, now))` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})` → `publishState != DRAFT`
24. `PostService` → `Post (entity)` — `applyEdit(...) + kiểm Topic/Tag, đồng bộ tệp, vô hiệu hóa tóm tắt` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})`
25. `PostService` → `RequestGate & Controller` — `ném VALIDATION_FAILED -> rollback cả PostRevision & Post, trả 400` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})` → `Lỗi sau khi tạo PostRevision (ví dụ bật isAnonymous khi nhóm đã tắt — ca rollback C1)`
26. `PostService` → `Post (entity)` — `requestRescan(now) (đặt rescan_requested_at, giữ PUBLISHED)` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})` → `Hợp lệ` → `PUBLISHED && !isAdmin && AI_MODERATION bật`
27. `ContentWorkflowService` → `Notification, GroupQuery & Sse` — `lưu MENTION trong TX -> đẩy SSE sau commit` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})` → `Hợp lệ` → `PUBLISHED và có @mention mới`
28. `ContentWorkflowService` → `RequestGate & Controller` — `200 OK PostDraftResponse` · Nhánh `Sửa bài nhóm đã gửi (PUT /api/v1/posts/{id})` → `Hợp lệ`

<!-- sequence-steps:end -->

**2. Luồng nền dùng chung — `PostScanJob` quét AI 5 giây và áp ma trận nhóm + đẩy SSE `post.scan-completed`:**

Nhúng sơ đồ tuần tự tóm tắt `PostScanJob` tại **[M03_common/detail.md §5.4](../M03_common/detail.md#54-sơ-đồ-tuần-tự-tóm-tắt-cho-báo-cáo--postscanjob-nhúng-vào-reportmd-của-cả-hai-biến-thể)** (với bài trong nhóm: gọi lại `GroupPostPolicy.evaluate` trong TX áp kết quả; `score < 0.5` → `OWNER` hoặc `!preApprovalOn` thì `PUBLISHED` + thông báo có lọc ẩn danh/Private, thành viên thường khi `preApprovalOn` thì `isAwaitingGroupReview = true`; `0.5 ≤ score < 0.9` hoặc lỗi sau retry / `AI_OFF` → `OWNER` vào `isInReviewQueue = true`, thành viên khác vào `isAwaitingGroupReview = true`; `score ≥ 0.9` → `REJECTED` + `AiFindingsService`; quét lại bài đã sửa `≥ 0.5` → `FLAGGED`).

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
