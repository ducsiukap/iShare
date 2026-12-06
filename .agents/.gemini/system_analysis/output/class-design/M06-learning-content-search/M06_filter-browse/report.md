<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-03 — Duyệt bài theo bộ lọc / Trang Chủ đề–Tag. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 3: Duyệt bài theo bộ lọc / Trang Chủ đề–Tag)

Biến thể **M06-03** phụ trách chế độ duyệt toàn bộ bài viết khớp bộ lọc trên `SCR-M06-02` khi truy vấn từ khóa rỗng (`q=""`, `SC-M06-003` E15–E20, E23–E26, artboard `SCR-M06-02--long`). So với tìm kiếm có từ khóa, nhánh này **không** gọi AI, **không** hiển thị kết quả phụ, **không** có tùy chọn sắp xếp `Liên quan` (mặc định `Mới nhất`, đổi được `Nhiều upvote nhất`), **không** bị giới hạn trần 120 bài (phân trang keyset liên tục) và hiển thị thanh tiêu đề `TopicHeaderBar` kèm nút theo dõi Chủ đề khi lọc đúng 1 Chủ đề. Chi tiết đầy đủ nằm tại [detail.md](detail.md) và [M06_common/detail.md](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

#### a) Phía Client (`SCR-M06-02` chế độ duyệt bộ lọc & Trang Chủ đề)

Phía Client dùng khung lớp chuẩn của M06 với chế độ `isFilterBrowseMode` kích hoạt `TopicHeaderBar` (`TopicFollowButton`), thu gọn hộp Sắp xếp còn 2 tùy chọn, ẩn `SecondaryResultsCard` cùng công tắc `"Tìm kiếm thông minh"`, và nối luồng cuộn vô hạn không có trạng thái `end-cap`.

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

#### b) Phía Server (`vn.ishare.discovery` — nhánh Keyset Browse & ranh giới M07)

Phía Server chạy nhánh `browseByFilters` của `SearchServiceImpl` trực tiếp qua `SearchReadRepository.browsePostsByKeyset(...)` và `findTopicHeader(...)` trên PostgreSQL (không phụ thuộc `AiService`, `SearchRanking` hay `EntitySuggestService`). Thao tác theo dõi/bỏ theo dõi Chủ đề đi qua ranh giới `FollowController`/`FollowService` của module `interaction` (M07).

![Sơ đồ lớp Server cho biến thể M06-03 Duyệt bài theo bộ lọc và Trang Chủ đề-Tag](diagrams/m06-03-server-classes.svg)

| Lớp / Thành phần | Vai trò tóm tắt |
|---|---|
| `TopicHeaderBar`, `TopicFollowButton` | Hiển thị tên Chủ đề, số người theo dõi và nút theo dõi/bỏ theo dõi (`POST/DELETE /api/v1/topics/{id}/follow`) khi lọc đúng 1 Chủ đề |
| `SearchServiceImpl` (nhánh `browseByFilters`) | Kiểm tra hạn mức chỉ khi `cursor == null`, chuẩn hóa sort về `NEWEST`/`TOP`, trả `capped = false` và `secondaryResults = null` |
| `SearchReadRepository` (`browsePostsByKeyset`, `findTopicHeader`) | Truy vấn keyset `(published_at DESC, id DESC)` hoặc `(upvote_count DESC, published_at DESC, id DESC)` ghép `VisiblePostSql` và `FollowingScopeSql.forSearch()` |
| `FollowController`, `FollowService` (M07) | Xử lý ghi/xóa liên kết theo dõi Chủ đề trong bảng `follows` tách khỏi module `discovery` chỉ đọc |

### 5.6.3. Biểu đồ tuần tự

#### a) Tuần tự phía Client

Luồng Client thể hiện đầy đủ thao tác mở trang Chủ đề/Tag, bật/tắt theo dõi Chủ đề (có chặn Guest chuyển đăng nhập), cuộn tải thêm liên tục vượt mốc 120 bài và nút `"Xóa bộ lọc"` đưa trang về trạng thái `idle` mà không gọi API.

![Biểu đồ tuần tự phía Client cho biến thể M06-03 Duyệt bài theo bộ lọc](diagrams/m06-03-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người dùng (Guest/User)` → `SearchPage (SCR-M06-02)` — `Mở /search?topic=1 (hoặc chọn bộ lọc khi q rỗng)`
2. `SearchPage (SCR-M06-02)` → `SearchPage (SCR-M06-02)` — `Xác định isFilterBrowseMode=true, ép sort còn NEWEST/TOP`
3. `SearchPage (SCR-M06-02)` → `DiscoveryApi` — `useSearchPosts(topicId=1, sort=NEWEST, cursor=null)`
4. `DiscoveryApi` → `Server` — `GET /api/v1/search/posts?topicId=1&sort=NEWEST`
5. `Server` → `DiscoveryApi` — `200 SearchResponse (posts[15], secondary=null, nextCursor, capped=false, activeTopic)` · Nhánh `200 OK có bài viết`
6. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Render TopicHeaderBar, FeedList (ẩn SecondaryResultsCard và Switch AI)`
7. `Người dùng (Guest/User)` → `TopicHeaderBar / TopicFollowButton` — `Bấm TopicFollowButton` · Nhánh `200 OK có bài viết` → `User bấm nút Theo dõi hoặc Đang theo dõi trên TopicHeaderBar`
8. `TopicHeaderBar / TopicFollowButton` → `SearchPage (SCR-M06-02)` — `Điều hướng /login?next=/search?topic=1` · Nhánh `200 OK có bài viết` → `User bấm nút Theo dõi hoặc Đang theo dõi trên TopicHeaderBar` → `Là Guest`
9. `TopicHeaderBar / TopicFollowButton` → `InteractionApi (M07)` — `POST hoặc DELETE /api/v1/topics/1/follow` · Nhánh `200 OK có bài viết` → `User bấm nút Theo dõi hoặc Đang theo dõi trên TopicHeaderBar` → `Đã đăng nhập`
10. `InteractionApi (M07)` → `Server` — `Gửi yêu cầu cập nhật bảng follows`
11. `Server` → `InteractionApi (M07)` — `204 No Content`
12. `InteractionApi (M07)` → `TopicHeaderBar / TopicFollowButton` — `Cập nhật trạng thái following và followerCount`
13. `Người dùng (Guest/User)` → `SearchPage (SCR-M06-02)` — `Cuộn chạm đáy FeedList (kể cả sau mốc 120 bài)` · Nhánh `200 OK có bài viết` → `Cuộn tải thêm không giới hạn 120 bài`
14. `SearchPage (SCR-M06-02)` → `DiscoveryApi` — `fetchNextPage(keysetCursor)`
15. `DiscoveryApi` → `Server` — `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...`
16. `Server` → `DiscoveryApi` — `200 SearchResponse (15 bài kế, capped=false)`
17. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Nối thêm bài (không bao giờ hiện dòng end-cap)`
18. `Người dùng (Guest/User)` → `SearchPage (SCR-M06-02)` — `Bấm nút "Xóa bộ lọc"` · Nhánh `200 OK có bài viết` → `Bấm "Xóa bộ lọc" khi q đang rỗng`
19. `SearchPage (SCR-M06-02)` → `SearchPage (SCR-M06-02)` — `Xóa query params về /search và hiện SCR-M06-02--idle`
20. `Server` → `DiscoveryApi` — `200 SearchResponse (posts=[], capped=false, activeTopic)` · Nhánh `200 OK danh sách bài rỗng`
21. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Render EmptyState không có bài phù hợp bộ lọc`
22. `Server` → `DiscoveryApi` — `429 application/problem+json (Retry-After)` · Nhánh `429 RATE_LIMITED`
23. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Hiện SCR-M06-02--error kèm nút "Thử lại"`

<!-- sequence-steps:end -->

#### b) Tuần tự phía Server

Luồng Server chỉ tính hạn mức tìm kiếm ở lượt mở trang hoặc đổi lọc/sắp xếp (`cursor == null`), bỏ qua hạn mức ở các lượt cuộn keyset tiếp theo, đồng thời tách riêng thao tác ghi theo dõi Chủ đề sang ranh giới `interaction`.

![Biểu đồ tuần tự phía Server cho biến thể M06-03 Duyệt bài theo bộ lọc](diagrams/m06-03-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `SearchController` — `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...`
2. `SearchController` → `SearchController` — `Lấy viewerIdOrNull(), clientIp, kiểm Guest + following=true (401)`
3. `SearchController` → `SearchServiceImpl` — `searchPosts(criteria với q rỗng, viewerId, clientIp)`
4. `SearchServiceImpl` → `InMemoryRateLimiter` — `check(key, Guest 10/60s hoặc User 20/60s)` · Nhánh `Lượt tải đầu hoặc đổi lọc/sort (cursor == null)`
5. `InMemoryRateLimiter` → `SearchServiceImpl` — `ném BusinessException(RATE_LIMITED)` · Nhánh `Lượt tải đầu hoặc đổi lọc/sort (cursor == null)` → `Vượt ngưỡng tần suất`
6. `SearchController` → `Client` — `429 application/problem+json`
   - Ngữ cảnh: `ApiExceptionHandler ánh xạ sang 429 + Retry-After`
7. `InMemoryRateLimiter` → `SearchServiceImpl` — `tiếp tục` · Nhánh `Lượt tải đầu hoặc đổi lọc/sort (cursor == null)` → `Hợp lệ`
8. `SearchServiceImpl` → `SearchServiceImpl` — `Giải mã KeysetPosition từ cursor` · Nhánh `Tải trang tiếp bằng keyset (cursor != null)`
   - Ngữ cảnh: `Bỏ qua InMemoryRateLimiter (FR-M06-02.30)`
9. `SearchServiceImpl` → `SearchServiceImpl` — `Chuẩn hóa sort (TOP giữ TOP, còn lại ép NEWEST)`
   - Ngữ cảnh: `Không gọi AiService, không gọi SearchRanking, không gọi EntitySuggestService`
10. `SearchServiceImpl` → `SearchReadRepository` — `browsePostsByKeyset(spec, sort, keyset, viewerId, 16)`
11. `SearchReadRepository` → `PostgreSQL` — `SELECT posts với VisiblePostSql + bộ lọc + keyset LIMIT 16`
12. `PostgreSQL` → `SearchReadRepository` — `0..16 PostRow`
13. `SearchServiceImpl` → `SearchReadRepository` — `findTopicHeader(topicId, viewerId)` · Nhánh `cursor == null và lọc đúng 1 Topic`
14. `SearchReadRepository` → `PostgreSQL` — `SELECT topics + COUNT(follows) + EXISTS(viewer follow)`
15. `PostgreSQL` → `SearchReadRepository` — `Optional~TopicHeaderView~`
16. `SearchServiceImpl` → `PostCardAssembler` — `assemble(tối đa 15 dòng đầu, viewerId)`
17. `PostCardAssembler` → `SearchServiceImpl` — `List~PostCardView~`
18. `SearchServiceImpl` → `SearchServiceImpl` — `Tạo nextCursor nếu đủ 16 dòng, đặt capped=false và secondaryResults=null`
19. `SearchServiceImpl` → `SearchController` — `SearchResponse`
20. `SearchController` → `Client` — `200 OK SearchResponse`
21. `Client` → `FollowController / FollowService (M07)` — `POST hoặc DELETE /api/v1/topics/1/follow` · Nhánh `User bấm Theo dõi hoặc Bỏ theo dõi Chủ đề (luồng riêng M07)`
22. `FollowController / FollowService (M07)` → `PostgreSQL` — `INSERT hoặc DELETE bảng follows`
23. `PostgreSQL` → `FollowController / FollowService (M07)` — `hoàn tất`
24. `FollowController / FollowService (M07)` → `Client` — `204 No Content`

<!-- sequence-steps:end -->
