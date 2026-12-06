<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-02 — Tìm kiếm theo từ khóa. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 2: Tìm kiếm theo từ khóa)

Biến thể **M06-02** phụ trách luồng tìm kiếm bài viết theo từ khóa có chữ kèm kết quả phụ trên `SCR-M06-02` (`SC-M06-002`, `SC-M06-003` nhánh có chữ). Hệ thống áp dụng tìm kiếm ngữ nghĩa đồng bộ qua OpenAI Embeddings khi người dùng đã đăng nhập và cặp công tắc `AI_ENABLED`/`AI_SEARCH` đều bật, tự động rơi về tìm full-text bỏ dấu cho Guest hoặc khi AI tắt/lỗi, xếp hạng trên tập Top 120 ứng viên theo công thức `0,8×relevance + 0,2×engagement` (kèm giảm hạng âm thầm `×0,5` cho tác giả `HEAVY` khi sắp xếp Liên quan) và phân trang 15 bài/lượt. Chi tiết đầy đủ nằm tại [detail.md](detail.md) và [M06_common/detail.md](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

#### a) Phía Client (`SCR-M06-02` trên kiến trúc dùng chung M06)

Phía Client vận hành toàn bộ khung `SearchPage` cùng `SecondaryResultsCard`, `SearchFilterPanel`, `FeedList` (`PostCard`), `GuestLoginPromptPopover` (dành riêng cho Guest khi bấm `"Tìm kiếm thông minh"` hoặc `"Chỉ nội dung đang theo dõi"`), `SearchHistoryStore` và `DiscoveryApi` (`useSearchPosts`).

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

#### b) Phía Server (`vn.ishare.discovery` — nhánh Query Search)

Phía Server tách rõ trách nhiệm giữa điều phối (`SearchServiceImpl`), gọi AI đồng bộ trước giao dịch DB (`AiService`/`OpenAiClient`), truy vấn chỉ đọc xuyên module (`SearchReadRepository` ghép `VisiblePostSql` và `FollowingScopeSql.forSearch()`), tính điểm thuần (`SearchRanking`) và lắp ráp thẻ bài (`PostCardAssembler`). Việc nhúng vector cho bài viết mới/sửa vẫn nằm ở tác vụ nền bất đồng bộ `EmbeddingJob` của module `post`.

![Sơ đồ lớp Server cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/m06-02-server-classes.svg)

| Lớp / Thành phần | Vai trò tóm tắt |
|---|---|
| `SearchPage`, `SearchFilterPanel`, `FeedList`, `GuestLoginPromptPopover` | Quản lý URL query params, 8 trạng thái `SCR-M06-02`, popover mời đăng nhập của Guest, cuộn vô hạn và thông báo `end-cap` ở mốc 120 bài |
| `SearchController`, `SearchServiceImpl` | Điểm vào `GET /api/v1/search/posts`, kiểm hạn mức `10/60s` Guest / `20/60s` User (bỏ qua khi `cursor != null`), phân nhánh AI đồng bộ vs full-text dự phòng |
| `SearchReadRepository`, `VisiblePostSql`, `FollowingScopeSql` | Truy vấn chỉ đọc trên PostgreSQL (HNSW vector hoặc full-text bỏ dấu), lọc quyền xem bài và phạm vi Following (giữ nhóm Private của thành viên theo `FR-M06-04.04`) |
| `SearchRanking`, `PostCardAssembler` | Chấm điểm `0,8×relevance + 0,2×engagement`, giảm `HEAVY ×0,5` khi `RELEVANCE`, cắt đoạn trích ≤ 150 ký tự không tô sáng và gắn nhãn tác giả `BANNED` |

### 5.6.3. Biểu đồ tuần tự (tinh gọn cho báo cáo)

Vì tuần tự chi tiết ở [detail.md §4](detail.md#4-kịch-bản-tương-tác-chi-tiết) bao phủ nhiều nhánh biên dài, hai biểu đồ dưới đây trình bày luồng chính cùng các nhánh rẽ trọng yếu (AI dự phòng, Guest prompt, 429, cuộn `end-cap`) ở mức tinh gọn dễ theo dõi.

#### a) Tuần tự phía Client (tinh gọn)

```mermaid
sequenceDiagram
    autonumber
    participant U as Người dùng
    participant SB as SearchBox
    participant Page as SearchPage (SCR-M06-02)
    participant API as DiscoveryApi
    participant S as Server

    U->>SB: Nhập từ khóa có chữ và nhấn Enter
    SB->>SB: Ghi lịch sử cục bộ (tối đa 10 chuỗi)
    SB->>Page: Điều hướng /search?q=...
    Page->>API: useSearchPosts(params, cursor=null)
    API->>S: GET /api/v1/search/posts?q=...&sort=RELEVANCE
    alt 200 OK
        S-->>API: SearchResponse (posts[0..15], secondaryResults, nextCursor, capped)
        API-->>Page: Render kết quả phụ, FeedList và cột bộ lọc
        opt Guest bấm Tìm kiếm thông minh hoặc Following
            U->>Page: Bấm điều khiển cần đăng nhập
            Page->>Page: Mở GuestLoginPromptPopover (giữ OFF và giữ kết quả full-text)
        end
        opt Cuộn tải thêm trang tiếp
            U->>Page: Cuộn xuống đáy FeedList
            alt Còn nextCursor
                Page->>API: fetchNextPage(nextCursor) (không trừ hạn mức)
                API->>S: GET /api/v1/search/posts?...&cursor=...
                S-->>API: 15 bài tiếp theo và nextCursor mới
                API-->>Page: Nối thêm bài vào danh sách
            else Đã chạm trần 120 bài (capped = true)
                Page->>Page: Hiện thông báo end-cap ("Thu hẹp tìm kiếm...")
            end
        end
    else 429 RATE_LIMITED
        S-->>API: 429 application/problem+json (Retry-After)
        API-->>Page: Hiện trạng thái lỗi kèm nút "Thử lại"
    end
```
![Biểu đồ tuần tự Client tinh gọn cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/report-query-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người dùng` → `SearchBox` — `Nhập từ khóa có chữ và nhấn Enter`
2. `SearchBox` → `SearchBox` — `Ghi lịch sử cục bộ (tối đa 10 chuỗi)`
3. `SearchBox` → `SearchPage (SCR-M06-02)` — `Điều hướng /search?q=...`
4. `SearchPage (SCR-M06-02)` → `DiscoveryApi` — `useSearchPosts(params, cursor=null)`
5. `DiscoveryApi` → `Server` — `GET /api/v1/search/posts?q=...&sort=RELEVANCE`
6. `Server` → `DiscoveryApi` — `SearchResponse (posts[0..15], secondaryResults, nextCursor, capped)` · Nhánh `200 OK`
7. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Render kết quả phụ, FeedList và cột bộ lọc`
8. `Người dùng` → `SearchPage (SCR-M06-02)` — `Bấm điều khiển cần đăng nhập` · Nhánh `200 OK` → `Guest bấm Tìm kiếm thông minh hoặc Following`
9. `SearchPage (SCR-M06-02)` → `SearchPage (SCR-M06-02)` — `Mở GuestLoginPromptPopover (giữ OFF và giữ kết quả full-text)`
10. `Người dùng` → `SearchPage (SCR-M06-02)` — `Cuộn xuống đáy FeedList` · Nhánh `200 OK` → `Cuộn tải thêm trang tiếp`
11. `SearchPage (SCR-M06-02)` → `DiscoveryApi` — `fetchNextPage(nextCursor) (không trừ hạn mức)` · Nhánh `200 OK` → `Cuộn tải thêm trang tiếp` → `Còn nextCursor`
12. `DiscoveryApi` → `Server` — `GET /api/v1/search/posts?...&cursor=...`
13. `Server` → `DiscoveryApi` — `15 bài tiếp theo và nextCursor mới`
14. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Nối thêm bài vào danh sách`
15. `SearchPage (SCR-M06-02)` → `SearchPage (SCR-M06-02)` — `Hiện thông báo end-cap ("Thu hẹp tìm kiếm...")` · Nhánh `200 OK` → `Cuộn tải thêm trang tiếp` → `Đã chạm trần 120 bài (capped = true)`
16. `Server` → `DiscoveryApi` — `429 application/problem+json (Retry-After)` · Nhánh `429 RATE_LIMITED`
17. `DiscoveryApi` → `SearchPage (SCR-M06-02)` — `Hiện trạng thái lỗi kèm nút "Thử lại"`

<!-- sequence-steps:end -->

#### b) Tuần tự phía Server (tinh gọn)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant Ctrl as SearchController
    participant Svc as SearchServiceImpl
    participant Lim as InMemoryRateLimiter
    participant AI as AiService
    participant Repo as SearchReadRepository
    participant Rank as SearchRanking
    participant Asm as PostCardAssembler

    C->>Ctrl: GET /api/v1/search/posts?q=...&filters&sort&cursor
    Ctrl->>Svc: searchPosts(criteria, viewerId, clientIp)
    alt Tải trang tiếp (cursor != null)
        Note over Svc: Bỏ qua kiểm tra hạn mức tần suất
        Svc->>Repo: findVisiblePostsByIds(next15Ids, viewerId)
        Repo-->>Svc: List~PostRow~ (lọc lại VisiblePostSql)
        Svc->>Asm: assemble(rows, viewerId)
        Asm-->>Svc: List~PostCardView~
        Svc-->>Ctrl: SearchResponse(posts, nextCursor, capped)
        Ctrl-->>C: 200 OK
    else Lượt gửi tìm mới (cursor == null)
        Svc->>Lim: check(Guest 10/60s hoặc User 20/60s)
        alt Vượt ngưỡng
            Lim-->>Svc: ném BusinessException(RATE_LIMITED)
            Ctrl-->>C: 429 application/problem+json + Retry-After
        else Hợp lệ
            alt Đã đăng nhập và AI_SEARCH bật
                Svc->>AI: embedQuery(q) (đồng bộ 5s + 1 retry 2s)
                Note over AI: Lỗi sau thử lại sẽ rơi về full-text riêng lượt này
            end
            Svc->>Repo: Truy vấn ứng viên (Semantic hoặc Full-text) + VisiblePostSql (LIMIT 121)
            Repo-->>Svc: Top 120 ứng viên + cờ capped
            Svc->>Rank: rank(top120, sort) (0.8*rel + 0.2*eng, HEAVY x0.5 khi RELEVANCE)
            Rank-->>Svc: Danh sách đã xếp hạng
            Svc->>Asm: assemble(15 bài đầu, viewerId) + lấy Kết quả phụ (tối đa 3/loại)
            Asm-->>Svc: List~PostCardView~ và SuggestResponse
            Svc-->>Ctrl: SearchResponse(posts, secondaryResults, nextCursor, capped)
            Ctrl-->>C: 200 OK
        end
    end
```
![Biểu đồ tuần tự Server tinh gọn cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/report-query-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `SearchController` — `GET /api/v1/search/posts?q=...&filters&sort&cursor`
2. `SearchController` → `SearchServiceImpl` — `searchPosts(criteria, viewerId, clientIp)`
3. `SearchServiceImpl` → `SearchReadRepository` — `findVisiblePostsByIds(next15Ids, viewerId)` · Nhánh `Tải trang tiếp (cursor != null)`
   - Ngữ cảnh: `Bỏ qua kiểm tra hạn mức tần suất`
4. `SearchReadRepository` → `SearchServiceImpl` — `List~PostRow~ (lọc lại VisiblePostSql)`
5. `SearchServiceImpl` → `PostCardAssembler` — `assemble(rows, viewerId)`
6. `PostCardAssembler` → `SearchServiceImpl` — `List~PostCardView~`
7. `SearchServiceImpl` → `SearchController` — `SearchResponse(posts, nextCursor, capped)`
8. `SearchController` → `Client` — `200 OK`
9. `SearchServiceImpl` → `InMemoryRateLimiter` — `check(Guest 10/60s hoặc User 20/60s)` · Nhánh `Lượt gửi tìm mới (cursor == null)`
10. `InMemoryRateLimiter` → `SearchServiceImpl` — `ném BusinessException(RATE_LIMITED)` · Nhánh `Lượt gửi tìm mới (cursor == null)` → `Vượt ngưỡng`
11. `SearchController` → `Client` — `429 application/problem+json + Retry-After`
12. `SearchServiceImpl` → `AiService` — `embedQuery(q) (đồng bộ 5s + 1 retry 2s)` · Nhánh `Lượt gửi tìm mới (cursor == null)` → `Hợp lệ` → `Đã đăng nhập và AI_SEARCH bật`
   - Ngữ cảnh: `Lỗi sau thử lại sẽ rơi về full-text riêng lượt này`
13. `SearchServiceImpl` → `SearchReadRepository` — `Truy vấn ứng viên (Semantic hoặc Full-text) + VisiblePostSql (LIMIT 121)` · Nhánh `Lượt gửi tìm mới (cursor == null)` → `Hợp lệ`
14. `SearchReadRepository` → `SearchServiceImpl` — `Top 120 ứng viên + cờ capped`
15. `SearchServiceImpl` → `SearchRanking` — `rank(top120, sort) (0.8*rel + 0.2*eng, HEAVY x0.5 khi RELEVANCE)`
16. `SearchRanking` → `SearchServiceImpl` — `Danh sách đã xếp hạng`
17. `SearchServiceImpl` → `PostCardAssembler` — `assemble(15 bài đầu, viewerId) + lấy Kết quả phụ (tối đa 3/loại)`
18. `PostCardAssembler` → `SearchServiceImpl` — `List~PostCardView~ và SuggestResponse`
19. `SearchServiceImpl` → `SearchController` — `SearchResponse(posts, secondaryResults, nextCursor, capped)`
20. `SearchController` → `Client` — `200 OK`

<!-- sequence-steps:end -->
