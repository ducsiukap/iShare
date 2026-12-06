<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_trending-posts — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. Xem bài viết thịnh hành (`M14_trending-posts`)

Luồng phục vụ mọi vai trò người xem (`Guest`, `User`, `Mod`, `Admin`) khi mở trang chủ iShare (`/`) — mặc định vào tab **Thịnh hành › Bài viết** — hoặc quay lại tab Thịnh hành để đọc danh sách bài viết thịnh hành chung của toàn hệ thống (không cá nhân hóa, không lọc theo Chủ đề, không có banner "Có bài mới") và cuộn tải tiếp tối đa 20 bài mỗi lần trong cùng lượt xem. Một lượt xem giữ cố định kết quả của lần tính hiện hành lúc mở tab (`BR-M14-19`) nhưng luôn lọc lại điều kiện hiển thị (`VisiblePostSql`) và giới hạn tuổi thực `≤ 28` ngày tại thời điểm đọc (`NOTE-M14-06`).

- **Nguồn yêu cầu:** `FR-M14 v1.1` (Đã chốt — `FR-M14-01`, `FR-M14-02`, `FR-M14-07`), `US-M14` (Chờ duyệt — `UC-M14-020`, `UC-M14-001`, `UC-M14-003`, `UC-M14-004`), `SC-M14 v1.5` (Đang soạn — `SC-M14-001` M1–M6, E1–E16).
- **Tài liệu kỹ thuật liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích và thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.14.2. Sơ đồ lớp

Ở phía **Client**, màn hình `SCR-M14-01` được tổ chức quanh `HomeFeedPage` (quản lý `activeTab`, `activeSubTab` và `trendingSessionNonce` gắn với vòng đời một lượt xem Thịnh hành), `TrendingTabs` (hiển thị 3 mục con `Bài viết / Chủ đề / Tag` bằng component `Tabs`), `FeedList` (cuộn vô hạn qua `useTrendingPosts`, hiển thị `Skeleton` khi tải đầu, nút bận khi tải thêm và `EmptyState`/`InlineAlert` khi lỗi hoặc hết hạn snapshot) và `PostCard` / `PostMeta` (hiển thị thông tin bài, tác giả ẩn danh hoặc nhãn `"Tài khoản đã bị khóa"` cho tài khoản `BANNED`, số upvote và bình luận chỉ để xem theo `DD-UI-13`). Mọi lời gọi HTTP đi qua `discoveryApi` → `apiFetch` (`shared/api`) kèm cơ chế tự làm mới token một lần (`refreshOnce`) khi nhận `401 TOKEN_EXPIRED`. Danh mục đầy đủ control và trạng thái ẩn nằm ở [Phân tích và thiết kế tĩnh §2.1–2.2](analysis-design.md#21-bố-cục-và-trạng-thái-màn-hình-scr-m14-01).

[![Biểu đồ lớp Client — SCR-M14-01 Tab Thịnh hành](../M14_common/diagrams/common-client-classes.svg)](../M14_common/diagrams/common-client-classes.svg)

Ở phía **Server**, yêu cầu đi qua `RequestGateFilter` (kiểm `MAINTENANCE_MODE`, xác thực JWT tùy chọn và gọi `AccountGate` khi đã đăng nhập; không kiểm cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` theo `BR-M14-22`) vào `TrendingController` (`GET /api/v1/trending/posts?cursor=`). `TrendingServiceImpl` tra bản chụp xếp hạng đã ghim theo `computedAt` trong `TrendingSnapshotCache` (đề xuất lưu 3 lần tính gần nhất trong bộ nhớ theo `DB-M14 DD-M14-02`), gọi `TrendingReadRepository` (`JdbcClient`, SQL đọc xuyên module đã duyệt tại `ARCH-001` §5.6) để lọc bài hợp lệ bằng `VisiblePostSql` và `published_at >= now - 28 days`, rồi nhờ `PostCardAssembler` ghép theo lô tác giả (`UserQueryService`), Chủ đề và Tag `ACTIVE` (`ClassificationService`) và tên nhóm Public (`GroupQueryService`) để dựng `CursorPage<PostCardView>`. Khóa hòa cuối cùng của con trỏ keyset là `postId DESC` (`GAP-SC-M14-002`).

[![Biểu đồ lớp Backend hợp nhất — M14 Xem bài viết thịnh hành](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.14.3. Sơ đồ tuần tự

Hai sơ đồ dưới đây cô đọng các thành phần chính, quyết định rẽ nhánh, đối tượng kết quả và xử lý lỗi từ [Chi tiết thực thi §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết); bảng ánh xạ trường và kịch bản lỗi đầy đủ xem tại [Chi tiết thực thi §2](detail.md#2-thực-thi-theo-thứ-tự-lời-gọi).

#### Client

```mermaid
sequenceDiagram
    autonumber
    actor Viewer as Người xem
    participant Page as HomeFeedPage
    participant List as FeedList
    participant Api as discoveryApi & apiFetch
    participant Server as Server (/api/v1/trending/posts)

    Viewer->>Page: Mở "/" (hoặc tải lại trang)
    Page->>Page: Đặt activeTab="trending", activeSubTab="post", sessionNonce=1
    Page->>Api: getTrendingPosts(cursor=undefined)
    Api->>Server: GET /api/v1/trending/posts (optional Bearer, auto refresh khi 401 TOKEN_EXPIRED)

    alt 200 OK
        Server-->>Api: 200 CursorPage<PostCardView> (P01..P20, nextCursor=K0:P20)
        Api-->>List: Nạp trang 1 vào cache sessionNonce=1
        List-->>Viewer: Hiển thị 20 PostCard (không banner "Có bài mới")
    else 503 MAINTENANCE / 403 Gate / lỗi mạng
        Server-->>Api: ProblemDetail hoặc NETWORK_ERROR
        Api-->>List: AppGate chặn toàn cục hoặc hiện "Chưa tải được bảng tin" + "Thử lại"
    end

    opt Chuyển mục con Chủ đề rồi về Bài viết (SC-M14-001 E3)
        Viewer->>Page: Đổi ?sub=topic → ?sub=post (giữ nguyên sessionNonce=1 và cache K0)
    end

    Viewer->>List: Cuộn cuối danh sách (sau khi có lần tính K1)
    List->>Api: getTrendingPosts(cursor=K0:P20)
    Api->>Server: GET /api/v1/trending/posts?cursor=K0:P20

    alt 200 OK (vẫn dùng K0, lọc lại điều kiện sống)
        Server-->>Api: 200 CursorPage<PostCardView> (P21..P40 hoặc P22..P41 nếu P21 mất quyền, nextCursor)
        Api-->>List: Nối trang tiếp theo (dừng tải nếu nextCursor=null)
        List-->>Viewer: Hiện thêm PostCard (nhãn BANNED cho P22, ẩn mức HEAVY P23)
    else 409 CONFLICT (snapshot cũ quá 3 lần tính)
        Server-->>Api: 409 ProblemDetail (code=CONFLICT)
        Api-->>List: Giữ danh sách cũ, hiện InlineAlert + nút "Tải danh sách mới"
    end

    opt Rời tab chính rồi quay lại "Thịnh hành" (SC-M14-001 E1)
        Viewer->>Page: Chọn tab khác rồi chọn lại "Thịnh hành"
        Page->>Api: Tăng sessionNonce, gọi getTrendingPosts(cursor=undefined) → nhận K1
    end
```

![Sơ đồ tuần tự tóm tắt Client — M14 Xem bài viết thịnh hành](diagrams/report-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem` → `HomeFeedPage` — `Mở "/" (hoặc tải lại trang)`
2. `HomeFeedPage` → `HomeFeedPage` — `Đặt activeTab="trending", activeSubTab="post", sessionNonce=1`
3. `HomeFeedPage` → `discoveryApi & apiFetch` — `getTrendingPosts(cursor=undefined)`
4. `discoveryApi & apiFetch` → `Server (/api/v1/trending/posts)` — `GET /api/v1/trending/posts (optional Bearer, auto refresh khi 401 TOKEN_EXPIRED)`
5. `Server (/api/v1/trending/posts)` → `discoveryApi & apiFetch` — `200 CursorPage<PostCardView> (P01..P20, nextCursor=K0:P20)` · Nhánh `200 OK`
6. `discoveryApi & apiFetch` → `FeedList` — `Nạp trang 1 vào cache sessionNonce=1`
7. `FeedList` → `Người xem` — `Hiển thị 20 PostCard (không banner "Có bài mới")`
8. `Server (/api/v1/trending/posts)` → `discoveryApi & apiFetch` — `ProblemDetail hoặc NETWORK_ERROR` · Nhánh `503 MAINTENANCE / 403 Gate / lỗi mạng`
9. `discoveryApi & apiFetch` → `FeedList` — `AppGate chặn toàn cục hoặc hiện "Chưa tải được bảng tin" + "Thử lại"`
10. `Người xem` → `HomeFeedPage` — `Đổi ?sub=topic → ?sub=post (giữ nguyên sessionNonce=1 và cache K0)` · Nhánh `Chuyển mục con Chủ đề rồi về Bài viết (SC-M14-001 E3)`
11. `Người xem` → `FeedList` — `Cuộn cuối danh sách (sau khi có lần tính K1)`
12. `FeedList` → `discoveryApi & apiFetch` — `getTrendingPosts(cursor=K0:P20)`
13. `discoveryApi & apiFetch` → `Server (/api/v1/trending/posts)` — `GET /api/v1/trending/posts?cursor=K0:P20`
14. `Server (/api/v1/trending/posts)` → `discoveryApi & apiFetch` — `200 CursorPage<PostCardView> (P21..P40 hoặc P22..P41 nếu P21 mất quyền, nextCursor)` · Nhánh `200 OK (vẫn dùng K0, lọc lại điều kiện sống)`
15. `discoveryApi & apiFetch` → `FeedList` — `Nối trang tiếp theo (dừng tải nếu nextCursor=null)`
16. `FeedList` → `Người xem` — `Hiện thêm PostCard (nhãn BANNED cho P22, ẩn mức HEAVY P23)`
17. `Server (/api/v1/trending/posts)` → `discoveryApi & apiFetch` — `409 ProblemDetail (code=CONFLICT)` · Nhánh `409 CONFLICT (snapshot cũ quá 3 lần tính)`
18. `discoveryApi & apiFetch` → `FeedList` — `Giữ danh sách cũ, hiện InlineAlert + nút "Tải danh sách mới"`
19. `Người xem` → `HomeFeedPage` — `Chọn tab khác rồi chọn lại "Thịnh hành"` · Nhánh `Rời tab chính rồi quay lại "Thịnh hành" (SC-M14-001 E1)`
20. `HomeFeedPage` → `discoveryApi & apiFetch` — `Tăng sessionNonce, gọi getTrendingPosts(cursor=undefined) → nhận K1`

<!-- sequence-steps:end -->

#### Server

```mermaid
sequenceDiagram
    autonumber
    participant Ctrl as TrendingController
    participant Svc as TrendingServiceImpl
    participant Cache as TrendingSnapshotCache
    participant Repo as TrendingReadRepository
    participant Asm as PostCardAssembler
    participant Handler as ApiExceptionHandler

    Note over Ctrl: Đã qua RequestGateFilter (cổng bảo trì & tài khoản, không kiểm cờ Group/Gamification)
    Ctrl->>Svc: posts(viewerIdOrNull, cursor)

    alt cursor == null (trang đầu)
        Svc->>Cache: latestPostSnapshot() (nạp từ post_trending_stats nếu cache rỗng)
        Cache-->>Svc: PostTrendingSnapshot(K0) hoặc rỗng
        opt Chưa có lần tính nào khả dụng
            Svc-->>Ctrl: CursorPage.last([])
        end
    else cursor != null (cuộn tải tiếp)
        Svc->>Svc: Cursors.decodePostTrending(cursor) → PostTrendingCursor(computedAt, score, publishedAt, postId)
        alt Cursor hỏng định dạng
            Svc--xHandler: BusinessException(VALIDATION_FAILED)
            Handler-->>Ctrl: 400 ProblemDetail (VALIDATION_FAILED)
        else Cursor hợp lệ
            Svc->>Cache: findPostSnapshot(computedAt)
            alt Không còn trong 3 lượt tính gần nhất
                Svc--xHandler: BusinessException(CONFLICT)
                Handler-->>Ctrl: 409 ProblemDetail (CONFLICT)
            else Tìm thấy snapshot K0
                Cache-->>Svc: PostTrendingSnapshot(K0)
            end
        end
    end

    Svc->>Repo: findEligiblePostRows(candidateIdsSauCursor, nowMinus28d, limit=21)
    Note over Repo: SQL JdbcClient áp VisiblePostSql (feed chính) + published_at >= cutoff28d<br/>+ đếm live upvote/comment, giữ thứ tự K0
    Repo-->>Svc: List<PostCardRow> (0..21 dòng hợp lệ)

    Svc->>Asm: assemble(tối đa 20 PostCardRow đầu)
    Note over Asm: Gọi theo lô UserQueryService, ClassificationService (Tag ACTIVE), GroupQueryService,<br/>ẩn tác giả bài ẩn danh, gắn cờ banned, cắt excerpt 150 ký tự
    Asm-->>Svc: List<PostCardView>

    Svc->>Svc: Nếu có dòng thứ 21 → Cursors.encodePostTrending(K0, score, publishedAt, postId)
    Svc-->>Ctrl: CursorPage<PostCardView>(cards, nextCursor)
```

![Sơ đồ tuần tự tóm tắt Server — M14 Xem bài viết thịnh hành](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `TrendingController` → `TrendingServiceImpl` — `posts(viewerIdOrNull, cursor)`
   - Ngữ cảnh: `Đã qua RequestGateFilter (cổng bảo trì & tài khoản, không kiểm cờ Group/Gamification)`
2. `TrendingServiceImpl` → `TrendingSnapshotCache` — `latestPostSnapshot() (nạp từ post_trending_stats nếu cache rỗng)` · Nhánh `cursor == null (trang đầu)`
3. `TrendingSnapshotCache` → `TrendingServiceImpl` — `PostTrendingSnapshot(K0) hoặc rỗng`
4. `TrendingServiceImpl` → `TrendingController` — `CursorPage.last([])` · Nhánh `cursor == null (trang đầu)` → `Chưa có lần tính nào khả dụng`
5. `TrendingServiceImpl` → `TrendingServiceImpl` — `Cursors.decodePostTrending(cursor) → PostTrendingCursor(computedAt, score, publishedAt, postId)` · Nhánh `cursor != null (cuộn tải tiếp)`
6. `TrendingServiceImpl` → `ApiExceptionHandler` — `BusinessException(VALIDATION_FAILED)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hỏng định dạng`
7. `ApiExceptionHandler` → `TrendingController` — `400 ProblemDetail (VALIDATION_FAILED)`
8. `TrendingServiceImpl` → `TrendingSnapshotCache` — `findPostSnapshot(computedAt)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ`
9. `TrendingServiceImpl` → `ApiExceptionHandler` — `BusinessException(CONFLICT)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ` → `Không còn trong 3 lượt tính gần nhất`
10. `ApiExceptionHandler` → `TrendingController` — `409 ProblemDetail (CONFLICT)`
11. `TrendingSnapshotCache` → `TrendingServiceImpl` — `PostTrendingSnapshot(K0)` · Nhánh `cursor != null (cuộn tải tiếp)` → `Cursor hợp lệ` → `Tìm thấy snapshot K0`
12. `TrendingServiceImpl` → `TrendingReadRepository` — `findEligiblePostRows(candidateIdsSauCursor, nowMinus28d, limit=21)`
13. `TrendingReadRepository` → `TrendingServiceImpl` — `List<PostCardRow> (0..21 dòng hợp lệ)`
   - Ngữ cảnh: `SQL JdbcClient áp VisiblePostSql (feed chính) + published_at >= cutoff28d / + đếm live upvote/comment, giữ thứ tự K0`
14. `TrendingServiceImpl` → `PostCardAssembler` — `assemble(tối đa 20 PostCardRow đầu)`
15. `PostCardAssembler` → `TrendingServiceImpl` — `List<PostCardView>`
   - Ngữ cảnh: `Gọi theo lô UserQueryService, ClassificationService (Tag ACTIVE), GroupQueryService, / ẩn tác giả bài ẩn danh, gắn cờ banned, cắt excerpt 150 ký tự`
16. `TrendingServiceImpl` → `TrendingServiceImpl` — `Nếu có dòng thứ 21 → Cursors.encodePostTrending(K0, score, publishedAt, postId)`
17. `TrendingServiceImpl` → `TrendingController` — `CursorPage<PostCardView>(cards, nextCursor)`

<!-- sequence-steps:end -->
