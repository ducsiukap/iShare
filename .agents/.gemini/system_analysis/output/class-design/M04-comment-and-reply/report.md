<!-- [Vietnamese Doc] Báo cáo thiết kế Mục 5.4 cho M04 — Bình luận và trả lời bình luận. -->

# 5. Thiết kế theo module

## 5.4. M04 — Bình luận và trả lời bình luận

Tính năng **M04 — Bình luận và trả lời bình luận** cho phép người xem đọc thảo luận hai cấp dưới bài viết (Guest đọc công khai; User/Mod/Admin tham gia thảo luận), viết bình luận gốc và trả lời trong luồng hai cấp bằng trình soạn tối giản (7 định dạng `BR-M04-01`, tối đa 1.000 từ, không đính kèm tệp), sửa bình luận không giới hạn thời gian/số lần, xóa mềm giữ nội dung và xem lại chỉ đọc bình luận của mình đã bị ẩn hoặc đã bị xử lý. Việc đăng bình luận hiển thị ngay ở trạng thái `NORMAL` mà không chạy quét AI đồng bộ; quét AI theo tốc độ trả lời chạy bất đồng bộ bằng `CommentScanJob` (`30 giây` `fixedDelay`, `ARCH-001` v0.5 §5.5, §5.11, §5.20).

- **Tác nhân:** Guest (`ACT-001`, chỉ đọc bài công khai), User có phiên (`ACT-002`), Mod/Admin (`ACT-003`, chỉ sửa/xóa/xem lại bình luận của chính mình trong M04), và bộ lập lịch hệ thống (`CommentScanJob`).
- **Tài liệu yêu cầu và thiết kế gốc:**
  - Yêu cầu chức năng: `FR-M04` v1.4 (Đã chốt), `FR-M08-08` (`FR-M08` v1.7, Đã chốt), `US-M04` (Chờ duyệt), `SC-M04` v1.5 (Đang soạn).
  - Phân tích và thiết kế tĩnh đầy đủ: [analysis-design.md](analysis-design.md).
  - Chi tiết triển khai, hợp đồng JSON/RFC 9457 và ma trận kiểm chứng: [detail.md](detail.md).

### 5.4.2. Sơ đồ lớp

#### Trách nhiệm kỹ thuật phía Client

Phía trình duyệt tổ chức thành hai trang định tuyến (`PostDetailPage` tại `/p/:id` nhúng `SCR-M04-01` và `CommentReviewPage` tại `/c/:id` cho `SCR-M04-02`) cùng bộ thành phần tương tác `CommentSection`, `CommentItem`, `CommentComposer` và `EditorToolbar` (Tiptap rút gọn 7 định dạng + KaTeX + `@mention`). Toàn bộ trạng thái điều khiển (`sort`, `replyingTo`, `editingCommentId`, `deletingCommentId`, `contentJson`, `wordCount`, `clientError`) được quản lý cục bộ trong thành phần sở hữu; mọi yêu cầu HTTP đi qua `features/post/api.ts` → `shared/api.ts` (`apiFetch`), tự động làm mới access token một lần khi gặp `401 TOKEN_EXPIRED` qua `shared/auth.ts` (`refreshOnce`) và chuyển lỗi toàn cục (`MAINTENANCE`, `ACCOUNT_BANNED`, `UNAUTHENTICATED`) tới `AppGate`. Chi tiết ánh xạ toàn bộ control, trạng thái artboard và thuộc tính ẩn nằm tại [analysis-design.md §2.1–§2.2](analysis-design.md#21-thành-phần-màn-hình-và-các-trạng-thái-giao-diện).

[![Sơ đồ lớp phía Client — M04 Bình luận và trả lời bình luận](diagrams/client-classes.svg)](diagrams/client-classes.svg)

#### Trách nhiệm kỹ thuật phía Server

Phía máy chủ tuân thủ chặt chẽ kiến trúc phân tầng và 4 layer của `ARCH-001` v0.5 (`controller`, `service`, `repository`, `entity`):

- **Cổng bảo mật và nền (`common`, tầng 1):** `RequestGateFilter` kiểm bảo trì, phiên `sid`, vai trò hiện hành trong DB và trạng thái tài khoản qua SPI `AccountGate`; `FeatureSwitchService` kiểm `GROUP_ENABLED` tại các điểm vào người dùng chạm bài nhóm (miễn `ADMIN`); `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ mọi ngoại lệ nghiệp vụ và validation sang RFC 9457 `application/problem+json`; `SseService` đẩy sự kiện realtime sau commit.
- **Lõi bài viết & bình luận (`post`, tầng 4):** `CommentController` xử lý đường đọc `GET /api/v1/posts/{id}/comments` qua `CommentServiceImpl`, dựng luồng hai cấp từ `CommentRepository`, dựng dấu `[Bình luận đã bị xóa]` khi gốc đã xóa/ẩn còn trả lời bình thường, dựng dòng trích dẫn 1 dòng hoặc `"trả lời [bình luận đã bị xóa]"` lúc đọc, và ẩn danh hóa tác giả `DEACTIVATED`/`DELETED` qua `UserQueryService.publicAuthor`. Mọi kiểm tra quyền nhóm đi qua SPI đảo chiều `GroupPostPolicy` do `group` (tầng 5, `GroupPostPolicyImpl`) cài đặt. Thực thể `Comment` bảo toàn bất biến luồng hai cấp (`parentComment`, `repliedTo`), xóa mềm giữ `content` (`deletedAt`), sửa không lịch sử (`editedAt`) và trạng thái quét AI (`modState`, `scannedAt`).
- **Điều phối liên module (`workflow`):** `ContentWorkflowController` và `ContentWorkflowServiceImpl` điều phối các lệnh ghi xuyên module (`POST /posts/{id}/comments`, `PATCH /comments/{id}`, `DELETE /comments/{id}`) kết nối `CommentService`, `MentionService`, `PointsService` (`statistics`, tầng 7) và `NotificationService`/`MuteService` (`notification`, tầng 7) trong cùng một giao dịch, đồng thời đảm nhiệm `GET /api/v1/comments/{id}` (`SCR-M04-02`) để kiểm chéo ngữ cảnh thông báo/khiếu nại từ tầng 6–7 mà không vi phạm ranh giới tầng §5.2. Tác vụ nền `CommentScanJob` (`30 giây` `fixedDelay`) gọi `CommentScanServiceImpl` + `AiService` ngoài giao dịch rồi áp kết quả (`AiFindingsService`, `PointsService`, `NotificationService`) trong `TransactionTemplate` có kiểm tra lại trạng thái chống ghi đè kết quả cũ.
- **Phụ thuộc và quyết định mở:** Bảng `comments` (`DB-M04` v1.0) cần bổ sung chỉ mục cho phân trang và truy vấn cửa sổ trượt của `CommentScanJob`; ngưỡng tốc độ `TBD-M08-04` tạm dùng hằng `10 trả lời / 5 phút`; chuyển `GET /api/v1/comments/{id}` sang `workflow` được đề xuất cập nhật vào `ARCH-001` §5.11 và §5.19 (chi tiết xem [detail.md §4.3](detail.md#43-xung-đột-scarch-và-phụ-thuộc-mở)).

[![Sơ đồ lớp phía Server hợp nhất — M04 Bình luận và trả lời bình luận](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.4.3. Sơ đồ tuần tự

Các sơ đồ tuần tự phía Client và phía Server dưới đây được cô đọng từ [detail.md §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết) để giữ nổi bật các thành phần chính, quyết định nghiệp vụ, dựng đối tượng, giao dịch lưu trữ và kết quả trả về; riêng sơ đồ tác vụ nền `CommentScanJob` tái sử dụng trực tiếp SVG từ tài liệu chi tiết.

#### Phía Client

Sơ đồ tóm tắt hành trình phía trình duyệt cho đọc/sắp xếp (`SC-M04-001`), gửi bình luận gốc và trả lời 2 cấp (`SC-M04-002`, `SC-M04-003`), sửa inline (`SC-M04-004`), xóa trực tiếp không xác nhận (`SC-M04-005`) và xem lại chỉ đọc (`SC-M04-006`). Chi tiết thử lại `401 TOKEN_EXPIRED` và toàn bộ bảng ánh xạ lỗi xem [detail.md §3.1](detail.md#31-sơ-đồ-tuần-tự-phía-client).

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem / Tác giả
    participant Page as PostDetailPage / CommentReviewPage
    participant Section as CommentSection
    participant Composer as CommentComposer
    participant Api as PostApi / apiFetch
    participant Server as Server (/api/v1)

    Note over U,Server: 1. Đọc và sắp xếp luồng bình luận (SC-M04-001)
    U->>Page: Mở /p/:id hoặc đổi sắp xếp (Top / Mới nhất / Cũ nhất)
    Page->>Section: Nạp ngữ cảnh bài (commentCount, lockLevel, commentPermission)
    Section->>Api: getComments(postId, sort, cursor)
    Api->>Server: GET /api/v1/posts/{id}/comments?sort=&cursor=
    alt 200 OK
        Server-->>Api: 200 CursorPage~CommentView~
        Api-->>Section: Cập nhật danh sách luồng 2 cấp
        Section-->>U: Hiển thị luồng, trích dẫn 1 dòng, [Bình luận đã bị xóa] hoặc EmptyState
    else 404 NOT_FOUND / 403 / 503
        Server-->>Api: 4xx/503 ProblemDetail(code)
        Api-->>Page: SCR-SHARED-04 hoặc AppGate (MAINTENANCE / BANNED)
    end

    Note over U,Server: 2. Gửi bình luận gốc hoặc Trả lời 2 cấp (SC-M04-002, SC-M04-003)
    U->>Section: Nhập ở ô gốc hoặc bấm "Trả lời" trên bình luận bình thường
    Section->>Composer: Mở trình soạn tối giản (mode="comment" hoặc "reply" kèm replyTo)
    U->>Composer: Nhập nội dung (7 định dạng) và bấm "Gửi"
    alt Nội dung rỗng hoặc > 1.000 từ (không tính dòng trích tự động)
        Composer-->>U: Cảnh báo đỏ (1.001/1.000 từ), từ chối gửi, giữ nguyên chữ
    else Hợp lệ <= 1.000 từ
        Composer->>Api: createComment(postId, { replyToCommentId, content })
        Api->>Server: POST /api/v1/posts/{id}/comments
        alt 201 Created
            Server-->>Api: 201 CommentCreatedResponse(comment, commentCount)
            Api-->>Section: Xóa rỗng composer, làm mới luồng và số bình luận
            Section-->>U: Hiển thị ngay bình luận mới ở trạng thái Bình thường
        else 400 / 401 / 403 / 409 / Lỗi mạng
            Server-->>Api: ProblemDetail(VALIDATION_FAILED / POST_LOCKED / COMMENTING_RESTRICTED / CONFLICT)
            Api-->>Composer: Giữ nguyên bản soạn, hiện lỗi tại chỗ hoặc mở hộp đăng nhập (401)
        end
    end

    Note over U,Server: 3. Sửa inline, Xóa trực tiếp và Xem lại chỉ đọc (SC-M04-004, -005, -006)
    U->>Section: Chọn "Sửa bình luận" → sửa chữ → bấm "Lưu"
    Section->>Api: editComment(commentId, { content })
    Api->>Server: PATCH /api/v1/comments/{id}
    Server-->>Api: 200 CommentView(edited=true) hoặc 4xx ProblemDetail
    Api-->>U: Hiện nội dung mới + "(đã chỉnh sửa)" hoặc giữ bản đang sửa khi lỗi

    U->>Section: Chọn "Xóa bình luận" trong menu "..." (không hộp thoại xác nhận)
    Section->>Api: deleteComment(commentId)
    Api->>Server: DELETE /api/v1/comments/{id}
    Server-->>Api: 200 CommentDeletedResponse(retainedAsPlaceholder, commentCount)
    Api-->>U: Đổi gốc thành [Bình luận đã bị xóa] hoặc gỡ khỏi luồng, giảm số đếm

    U->>Page: Mở /c/:id từ thông báo xử lý hoặc khiếu nại
    Page->>Api: getCommentForReview(commentId)
    Api->>Server: GET /api/v1/comments/{id}
    Server-->>Api: 200 CommentAuthorReviewView (chỉ đọc) hoặc 403 FORBIDDEN
    Api-->>U: Hiển thị SCR-M04-02 (ẩn dữ liệu người báo cáo) hoặc trạng thái Không có quyền
```

[![Sơ đồ tuần tự phía Client tóm tắt — M04 Bình luận và trả lời bình luận](diagrams/report-client-sequence.svg)](diagrams/report-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem / Tác giả` → `PostDetailPage / CommentReviewPage` — `Mở /p/:id hoặc đổi sắp xếp (Top / Mới nhất / Cũ nhất)`
   - Ngữ cảnh: `1. Đọc và sắp xếp luồng bình luận (SC-M04-001)`
2. `PostDetailPage / CommentReviewPage` → `CommentSection` — `Nạp ngữ cảnh bài (commentCount, lockLevel, commentPermission)`
3. `CommentSection` → `PostApi / apiFetch` — `getComments(postId, sort, cursor)`
4. `PostApi / apiFetch` → `Server (/api/v1)` — `GET /api/v1/posts/{id}/comments?sort=&cursor=`
5. `Server (/api/v1)` → `PostApi / apiFetch` — `200 CursorPage~CommentView~` · Nhánh `200 OK`
6. `PostApi / apiFetch` → `CommentSection` — `Cập nhật danh sách luồng 2 cấp`
7. `CommentSection` → `Người xem / Tác giả` — `Hiển thị luồng, trích dẫn 1 dòng, [Bình luận đã bị xóa] hoặc EmptyState`
8. `Server (/api/v1)` → `PostApi / apiFetch` — `4xx/503 ProblemDetail(code)` · Nhánh `404 NOT_FOUND / 403 / 503`
9. `PostApi / apiFetch` → `PostDetailPage / CommentReviewPage` — `SCR-SHARED-04 hoặc AppGate (MAINTENANCE / BANNED)`
10. `Người xem / Tác giả` → `CommentSection` — `Nhập ở ô gốc hoặc bấm "Trả lời" trên bình luận bình thường`
   - Ngữ cảnh: `2. Gửi bình luận gốc hoặc Trả lời 2 cấp (SC-M04-002, SC-M04-003)`
11. `CommentSection` → `CommentComposer` — `Mở trình soạn tối giản (mode="comment" hoặc "reply" kèm replyTo)`
12. `Người xem / Tác giả` → `CommentComposer` — `Nhập nội dung (7 định dạng) và bấm "Gửi"`
13. `CommentComposer` → `Người xem / Tác giả` — `Cảnh báo đỏ (1.001/1.000 từ), từ chối gửi, giữ nguyên chữ` · Nhánh `Nội dung rỗng hoặc > 1.000 từ (không tính dòng trích tự động)`
14. `CommentComposer` → `PostApi / apiFetch` — `createComment(postId, { replyToCommentId, content })` · Nhánh `Hợp lệ <= 1.000 từ`
15. `PostApi / apiFetch` → `Server (/api/v1)` — `POST /api/v1/posts/{id}/comments`
16. `Server (/api/v1)` → `PostApi / apiFetch` — `201 CommentCreatedResponse(comment, commentCount)` · Nhánh `Hợp lệ <= 1.000 từ` → `201 Created`
17. `PostApi / apiFetch` → `CommentSection` — `Xóa rỗng composer, làm mới luồng và số bình luận`
18. `CommentSection` → `Người xem / Tác giả` — `Hiển thị ngay bình luận mới ở trạng thái Bình thường`
19. `Server (/api/v1)` → `PostApi / apiFetch` — `ProblemDetail(VALIDATION_FAILED / POST_LOCKED / COMMENTING_RESTRICTED / CONFLICT)` · Nhánh `Hợp lệ <= 1.000 từ` → `400 / 401 / 403 / 409 / Lỗi mạng`
20. `PostApi / apiFetch` → `CommentComposer` — `Giữ nguyên bản soạn, hiện lỗi tại chỗ hoặc mở hộp đăng nhập (401)`
21. `Người xem / Tác giả` → `CommentSection` — `Chọn "Sửa bình luận" → sửa chữ → bấm "Lưu"`
   - Ngữ cảnh: `3. Sửa inline, Xóa trực tiếp và Xem lại chỉ đọc (SC-M04-004, -005, -006)`
22. `CommentSection` → `PostApi / apiFetch` — `editComment(commentId, { content })`
23. `PostApi / apiFetch` → `Server (/api/v1)` — `PATCH /api/v1/comments/{id}`
24. `Server (/api/v1)` → `PostApi / apiFetch` — `200 CommentView(edited=true) hoặc 4xx ProblemDetail`
25. `PostApi / apiFetch` → `Người xem / Tác giả` — `Hiện nội dung mới + "(đã chỉnh sửa)" hoặc giữ bản đang sửa khi lỗi`
26. `Người xem / Tác giả` → `CommentSection` — `Chọn "Xóa bình luận" trong menu "..." (không hộp thoại xác nhận)`
27. `CommentSection` → `PostApi / apiFetch` — `deleteComment(commentId)`
28. `PostApi / apiFetch` → `Server (/api/v1)` — `DELETE /api/v1/comments/{id}`
29. `Server (/api/v1)` → `PostApi / apiFetch` — `200 CommentDeletedResponse(retainedAsPlaceholder, commentCount)`
30. `PostApi / apiFetch` → `Người xem / Tác giả` — `Đổi gốc thành [Bình luận đã bị xóa] hoặc gỡ khỏi luồng, giảm số đếm`
31. `Người xem / Tác giả` → `PostDetailPage / CommentReviewPage` — `Mở /c/:id từ thông báo xử lý hoặc khiếu nại`
32. `PostDetailPage / CommentReviewPage` → `PostApi / apiFetch` — `getCommentForReview(commentId)`
33. `PostApi / apiFetch` → `Server (/api/v1)` — `GET /api/v1/comments/{id}`
34. `Server (/api/v1)` → `PostApi / apiFetch` — `200 CommentAuthorReviewView (chỉ đọc) hoặc 403 FORBIDDEN`
35. `PostApi / apiFetch` → `Người xem / Tác giả` — `Hiển thị SCR-M04-02 (ẩn dữ liệu người báo cáo) hoặc trạng thái Không có quyền`

<!-- sequence-steps:end -->

#### Phía Server

Sơ đồ tóm tắt luồng xử lý phía máy chủ sau khi request vượt qua `RequestGateFilter` (`AccountGate`), nêu rõ ranh giới đọc (`CommentController`) so với ghi và xem lại liên module (`ContentWorkflowController` → `ContentWorkflowServiceImpl`), lời gọi phương thức miền trên thực thể `Comment`, giao dịch đồng bộ `MentionService` / `PointsService` / `NotificationService` và đẩy SSE sau commit. Chi tiết cổng chặn `RequestGateFilter` và ca lỗi rollback nằm tại [detail.md §2 và §3.2](detail.md#32-sơ-đồ-tuần-tự-phía-server).

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as CommentController / ContentWorkflowController
    participant Wf as ContentWorkflowServiceImpl
    participant Svc as CommentServiceImpl
    participant Policy as PostQueryService / GroupPostPolicy / UserQueryService
    participant Repo as CommentRepository
    participant Entity as Comment (managed)
    participant Side as MentionService / PointsService / NotificationService
    participant Sse as SseService

    Note over Ctrl,Sse: 1. Đọc luồng 2 cấp — GET /api/v1/posts/{id}/comments (SC-M04-001)
    Ctrl->>Svc: list(postId, sort, viewerIdOrNull, cursor)
    Svc->>Policy: Kiểm GROUP_ENABLED (nếu bài nhóm) và canView(postId, viewerId)
    alt Không được xem bài
        Svc-->>Ctrl: Ném BusinessException(NOT_FOUND) (ApiExceptionHandler → 404)
    else Được xem bài
        Svc->>Repo: Đọc trang gốc (Top/Mới nhất/Cũ nhất), trả lời cũ→mới, đích trích dẫn, upvote
        Repo-->>Svc: Danh sách Comment gốc, trả lời, đích trích dẫn
        Svc->>Policy: findSummaries + publicAuthor (DEACTIVATED / DELETED)
        Svc-->>Ctrl: 200 CursorPage~CommentView~ (placeholder gốc, dòng trích 1 dòng)
    end

    Note over Ctrl,Sse: 2. Tạo bình luận gốc / Trả lời 2 cấp — POST /api/v1/posts/{id}/comments (SC-M04-002, -003)
    Ctrl->>Wf: createComment(authorId, postId, req) (TransactionTemplate)
    Wf->>Svc: create(authorId, postId, req.replyToCommentId, req.content)
    Svc->>Policy: Kiểm bài hiển thị, lockLevel==NONE, canComment() (chặn HEAVY), GroupPostPolicy.canComment
    opt replyToCommentId != null
        Svc->>Repo: findById(replyToCommentId) — kiểm đích còn hiển thị, xác định root cấp 2
    end
    alt Vi phạm điều kiện hoặc nội dung rỗng / > 1.000 từ
        Svc-->>Ctrl: Ném BusinessException(POST_LOCKED / COMMENTING_RESTRICTED / CONFLICT / VALIDATION_FAILED)
    else Hợp lệ
        Svc->>Entity: Comment.createRoot(...) hoặc Comment.createReply(post, authorId, root, target, content, now)
        Svc->>Repo: save(comment) (modState=NORMAL, KHÔNG gọi AI đồng bộ)
        Svc-->>Wf: CommentCreated
        Wf->>Side: MentionService.sync + NotificationService.notify (NEW_COMMENT / REPLY / MENTION)
        Note over Wf,Side: Lỗi DB tại bước này làm rollback toàn bộ giao dịch (0 bản ghi)
        Wf->>Sse: Sau commit: đẩy notification.created và notification.unread-count
        Wf-->>Ctrl: 201 CommentCreatedResponse(commentView, commentCount)
    end

    Note over Ctrl,Sse: 3. Sửa, Xóa mềm và Xem lại chỉ đọc — PATCH / DELETE / GET /api/v1/comments/{id}
    Ctrl->>Wf: editComment(authorId, commentId, content)
    Wf->>Svc: edit(authorId, commentId, content)
    Svc->>Repo: findByIdForUpdate(commentId) (ORM hydrate ngầm)
    Repo-->>Svc: Comment (managed)
    Svc->>Policy: Kiểm đúng tác giả, isVisible(), lockLevel==NONE, canEditOwnContent (cho phép HEAVY)
    Svc->>Entity: edit(content, now) (cập nhật editedAt, giữ publishedAt và modState, không quét AI ngay)
    Wf->>Side: MentionService.sync + gửi MENTION mới (flush/commit)
    Wf-->>Ctrl: 200 CommentView(edited=true)

    Ctrl->>Wf: deleteComment(authorId, commentId)
    Wf->>Svc: delete(authorId, commentId)
    Svc->>Repo: findByIdForUpdate(commentId) (ORM hydrate ngầm)
    Repo-->>Svc: Comment (managed)
    Svc->>Policy: Kiểm đúng tác giả, chưa xóa, NORMAL, canEditOwnContent (cho phép bài khóa và HEAVY)
    Svc->>Entity: markDeleted(now) (giữ nguyên content)
    Wf->>Side: PointsService.deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)
    Wf-->>Ctrl: 200 CommentDeletedResponse (flush và commit)

    Ctrl->>Wf: getCommentForAuthorReview(viewerId, commentId)
    Wf->>Side: Kiểm viewerId==authorId và ngữ cảnh thông báo/khiếu nại hợp lệ (SC-M04-006)
    Wf-->>Ctrl: 200 CommentAuthorReviewView (chỉ đọc, che dữ liệu người báo cáo) hoặc 403 FORBIDDEN
```

[![Sơ đồ tuần tự phía Server tóm tắt — M04 Bình luận và trả lời bình luận](diagrams/report-server-sequence.svg)](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `CommentController / ContentWorkflowController` → `CommentServiceImpl` — `list(postId, sort, viewerIdOrNull, cursor)`
   - Ngữ cảnh: `1. Đọc luồng 2 cấp — GET /api/v1/posts/{id}/comments (SC-M04-001)`
2. `CommentServiceImpl` → `PostQueryService / GroupPostPolicy / UserQueryService` — `Kiểm GROUP_ENABLED (nếu bài nhóm) và canView(postId, viewerId)`
3. `CommentServiceImpl` → `CommentController / ContentWorkflowController` — `Ném BusinessException(NOT_FOUND) (ApiExceptionHandler → 404)` · Nhánh `Không được xem bài`
4. `CommentServiceImpl` → `CommentRepository` — `Đọc trang gốc (Top/Mới nhất/Cũ nhất), trả lời cũ→mới, đích trích dẫn, upvote` · Nhánh `Được xem bài`
5. `CommentRepository` → `CommentServiceImpl` — `Danh sách Comment gốc, trả lời, đích trích dẫn`
6. `CommentServiceImpl` → `PostQueryService / GroupPostPolicy / UserQueryService` — `findSummaries + publicAuthor (DEACTIVATED / DELETED)`
7. `CommentServiceImpl` → `CommentController / ContentWorkflowController` — `200 CursorPage~CommentView~ (placeholder gốc, dòng trích 1 dòng)`
8. `CommentController / ContentWorkflowController` → `ContentWorkflowServiceImpl` — `createComment(authorId, postId, req) (TransactionTemplate)`
   - Ngữ cảnh: `2. Tạo bình luận gốc / Trả lời 2 cấp — POST /api/v1/posts/{id}/comments (SC-M04-002, -003)`
9. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `create(authorId, postId, req.replyToCommentId, req.content)`
10. `CommentServiceImpl` → `PostQueryService / GroupPostPolicy / UserQueryService` — `Kiểm bài hiển thị, lockLevel==NONE, canComment() (chặn HEAVY), GroupPostPolicy.canComment`
11. `CommentServiceImpl` → `CommentRepository` — `findById(replyToCommentId) — kiểm đích còn hiển thị, xác định root cấp 2` · Nhánh `replyToCommentId != null`
12. `CommentServiceImpl` → `CommentController / ContentWorkflowController` — `Ném BusinessException(POST_LOCKED / COMMENTING_RESTRICTED / CONFLICT / VALIDATION_FAILED)` · Nhánh `Vi phạm điều kiện hoặc nội dung rỗng / > 1.000 từ`
13. `CommentServiceImpl` → `Comment (managed)` — `Comment.createRoot(...) hoặc Comment.createReply(post, authorId, root, target, content, now)` · Nhánh `Hợp lệ`
14. `CommentServiceImpl` → `CommentRepository` — `save(comment) (modState=NORMAL, KHÔNG gọi AI đồng bộ)`
15. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `CommentCreated`
16. `ContentWorkflowServiceImpl` → `MentionService / PointsService / NotificationService` — `MentionService.sync + NotificationService.notify (NEW_COMMENT / REPLY / MENTION)`
17. `ContentWorkflowServiceImpl` → `SseService` — `Sau commit: đẩy notification.created và notification.unread-count`
   - Ngữ cảnh: `Lỗi DB tại bước này làm rollback toàn bộ giao dịch (0 bản ghi)`
18. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `201 CommentCreatedResponse(commentView, commentCount)`
19. `CommentController / ContentWorkflowController` → `ContentWorkflowServiceImpl` — `editComment(authorId, commentId, content)`
   - Ngữ cảnh: `3. Sửa, Xóa mềm và Xem lại chỉ đọc — PATCH / DELETE / GET /api/v1/comments/{id}`
20. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `edit(authorId, commentId, content)`
21. `CommentServiceImpl` → `CommentRepository` — `findByIdForUpdate(commentId) (ORM hydrate ngầm)`
22. `CommentRepository` → `CommentServiceImpl` — `Comment (managed)`
23. `CommentServiceImpl` → `PostQueryService / GroupPostPolicy / UserQueryService` — `Kiểm đúng tác giả, isVisible(), lockLevel==NONE, canEditOwnContent (cho phép HEAVY)`
24. `CommentServiceImpl` → `Comment (managed)` — `edit(content, now) (cập nhật editedAt, giữ publishedAt và modState, không quét AI ngay)`
25. `ContentWorkflowServiceImpl` → `MentionService / PointsService / NotificationService` — `MentionService.sync + gửi MENTION mới (flush/commit)`
26. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `200 CommentView(edited=true)`
27. `CommentController / ContentWorkflowController` → `ContentWorkflowServiceImpl` — `deleteComment(authorId, commentId)`
28. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `delete(authorId, commentId)`
29. `CommentServiceImpl` → `CommentRepository` — `findByIdForUpdate(commentId) (ORM hydrate ngầm)`
30. `CommentRepository` → `CommentServiceImpl` — `Comment (managed)`
31. `CommentServiceImpl` → `PostQueryService / GroupPostPolicy / UserQueryService` — `Kiểm đúng tác giả, chưa xóa, NORMAL, canEditOwnContent (cho phép bài khóa và HEAVY)`
32. `CommentServiceImpl` → `Comment (managed)` — `markDeleted(now) (giữ nguyên content)`
33. `ContentWorkflowServiceImpl` → `MentionService / PointsService / NotificationService` — `PointsService.deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)`
34. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `200 CommentDeletedResponse (flush và commit)`
35. `CommentController / ContentWorkflowController` → `ContentWorkflowServiceImpl` — `getCommentForAuthorReview(viewerId, commentId)`
36. `ContentWorkflowServiceImpl` → `MentionService / PointsService / NotificationService` — `Kiểm viewerId==authorId và ngữ cảnh thông báo/khiếu nại hợp lệ (SC-M04-006)`
37. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `200 CommentAuthorReviewView (chỉ đọc, che dữ liệu người báo cáo) hoặc 403 FORBIDDEN`

<!-- sequence-steps:end -->

#### Tác vụ nền `CommentScanJob` (quét AI bất đồng bộ theo tốc độ luồng)

Tái sử dụng trực tiếp sơ đồ tác vụ nền từ [detail.md §3.3](detail.md#33-sơ-đồ-tuần-tự-tác-vụ-nền-commentscanjob-30-giây-fixeddelay) (`ARCH-001` v0.5 §5.5, §5.11, §5.20):

[![Sơ đồ tuần tự tác vụ nền CommentScanJob — Quét AI luồng bình luận theo tốc độ](diagrams/comment-scan-job-sequence.svg)](diagrams/comment-scan-job-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Spring Scheduler (fixedDelay 30s)` → `CommentScanJob (workflow)` — `runOnce() (không @Transactional)`
2. `CommentScanJob (workflow)` → `AiService (ai)` — `isAvailable(AiFeature.MODERATION) (AI_ENABLED && AI_MODERATION)`
3. `AiService (ai)` → `CommentScanJob (workflow)` — `false (thoát lượt ngay, không ghi ai_decision_logs)` · Nhánh `AI tắt`
4. `AiService (ai)` → `CommentScanJob (workflow)` — `true` · Nhánh `AI bật`
5. `CommentScanJob (workflow)` → `CommentScanServiceImpl (post)` — `pickThreads(BATCH)`
6. `CommentScanServiceImpl (post)` → `CommentRepository (post)` — `findHotThreadRootIds(now - 5m, threshold=10, BATCH)`
7. `CommentRepository (post)` → `CommentScanServiceImpl (post)` — `hotRootIds (chỉ đếm trả lời trong cửa sổ trượt)`
8. `CommentScanServiceImpl (post)` → `CommentRepository (post)` — `findUnscannedInThreads(hotRootIds) (chưa xóa, NORMAL, scannedAt null hoặc < editedAt)`
9. `CommentRepository (post)` → `CommentScanServiceImpl (post)` — `List~Comment~ (lọc bỏ tác giả có role ADMIN)`
10. `CommentScanServiceImpl (post)` → `CommentScanJob (workflow)` — `List~CommentScanCandidate~ (chụp plainText, editedAtSnapshot)`
11. `CommentScanJob (workflow)` → `CommentScanServiceImpl (post)` — `callAi(candidate)` · Nhánh `AI bật` → `Với từng CommentScanCandidate`
   - Ngữ cảnh: `Gọi OpenAI ngoài giao dịch DB (timeout 5s + thử lại 1 lần sau 2s)`
12. `CommentScanServiceImpl (post)` → `AiService (ai)` — `scan(ScanInput.ofText(plainText), AiSubject(postId, commentId))`
13. `AiService (ai)` → `CommentScanServiceImpl (post)` — `ModerationResult(outcome, scoreBand, score, category) (đã ghi 1 ai_decision_logs)`
14. `CommentScanServiceImpl (post)` → `CommentScanJob (workflow)` — `ScanCall`
15. `CommentScanJob (workflow)` → `ContentWorkflowServiceImpl (workflow)` — `applyCommentScan(candidate, call)`
   - Ngữ cảnh: `Mở TransactionTemplate.execute(...) để kiểm lại trạng thái và áp kết quả`
16. `ContentWorkflowServiceImpl (workflow)` → `CommentRepository (post)` — `findByIdForUpdate(candidate.commentId)`
17. `CommentRepository (post)` → `ContentWorkflowServiceImpl (workflow)` — `Optional~Comment~ (managed)`
18. `ContentWorkflowServiceImpl (workflow)` → `ContentWorkflowServiceImpl (workflow)` — `Kiểm lại isVisible(), editedAt == editedAtSnapshot, role DB hiện tại != ADMIN`
19. `ContentWorkflowServiceImpl (workflow)` → `CommentScanJob (workflow)` — `Bỏ qua kết quả cũ (không sửa DB, giữ ai_decision_logs)` · Nhánh `AI bật` → `Với từng CommentScanCandidate` → `Trạng thái đã đổi (stale) hoặc tác giả là ADMIN`
20. `ContentWorkflowServiceImpl (workflow)` → `CommentScanJob (workflow)` — `Giữ modState=NORMAL, không đặt scannedAt (FR-M08-08.09)` · Nhánh `AI bật` → `Với từng CommentScanCandidate` → `call.outcome là FAILED hoặc AI_OFF`
21. `ContentWorkflowServiceImpl (workflow)` → `Comment (managed entity)` — `markScanned(now)` · Nhánh `AI bật` → `Với từng CommentScanCandidate` → `score < 0.5 (CLEAN)`
22. `ContentWorkflowServiceImpl (workflow)` → `CommentScanJob (workflow)` — `Commit (giữ NORMAL, scannedAt=now)`
23. `ContentWorkflowServiceImpl (workflow)` → `Comment (managed entity)` — `hideByAi(now) (modState=HIDDEN, scannedAt=now)` · Nhánh `AI bật` → `Với từng CommentScanCandidate` → `0.5 <= score < 0.9 (SUSPICIOUS)`
24. `ContentWorkflowServiceImpl (workflow)` → `AiFindingsService / PointsService / NotificationService` — `AiFindingsService.apply(finding) (thêm mục AI vào vụ OPEN / mở vụ mới, chưa trừ điểm)`
25. `ContentWorkflowServiceImpl (workflow)` → `AiFindingsService / PointsService / NotificationService` — `NotificationService.notify(authorId, COMMENT_HIDDEN, refs)`
26. `AiFindingsService / PointsService / NotificationService` → `ContentWorkflowServiceImpl (workflow)` — `NotificationPush`
27. `ContentWorkflowServiceImpl (workflow)` → `CommentScanJob (workflow)` — `Commit thành công (trả NotificationPush)`
28. `CommentScanJob (workflow)` → `SseService (common)` — `Sau commit: send(authorId, notification.created & unread-count)`
29. `ContentWorkflowServiceImpl (workflow)` → `Comment (managed entity)` — `hideByAi(now) (modState=HIDDEN, scannedAt=now)` · Nhánh `AI bật` → `Với từng CommentScanCandidate` → `score >= 0.9 (HIGH)`
30. `ContentWorkflowServiceImpl (workflow)` → `AiFindingsService / PointsService / NotificationService` — `AiFindingsService.apply(finding) (warnByAi USER / ban_requested HEAVY / mục AI cho Admin nếu Mod)`
31. `ContentWorkflowServiceImpl (workflow)` → `AiFindingsService / PointsService / NotificationService` — `PointsService.deductForContent(COMMENT, commentId, authorId) (markPointsDeducted có điều kiện)`
32. `ContentWorkflowServiceImpl (workflow)` → `AiFindingsService / PointsService / NotificationService` — `NotificationService.notify(authorId, COMMENT_HIDDEN + WARNING_ISSUED nếu có)`
33. `AiFindingsService / PointsService / NotificationService` → `ContentWorkflowServiceImpl (workflow)` — `List~NotificationPush~`
34. `ContentWorkflowServiceImpl (workflow)` → `CommentScanJob (workflow)` — `Commit thành công (trả pushes)`
35. `CommentScanJob (workflow)` → `SseService (common)` — `Sau commit: send(authorId, notification.created & unread-count)`

<!-- sequence-steps:end -->
