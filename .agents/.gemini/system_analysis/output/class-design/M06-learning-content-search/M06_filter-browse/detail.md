<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết cho M06-03 — Duyệt bài theo bộ lọc / Trang Chủ đề–Tag. -->

# M06-03 — Thiết kế chi tiết: Duyệt bài theo bộ lọc / Trang Chủ đề–Tag

> **Tài liệu liên quan:** [analysis-design.md](analysis-design.md) · [M06_common/detail.md](../M06_common/detail.md) · [report.md](report.md)

## 1. Phạm vi nhánh luồng và liên kết phần dùng chung

Biến thể **M06-03** xử lý chế độ duyệt bài viết trên `SCR-M06-02` khi **truy vấn từ khóa rỗng (`q=""`) và có ít nhất 1 bộ lọc đang bật** (`SC-M06-003` E15–E20, E23–E26, artboard `SCR-M06-02--long`):

- **Nhánh chính (E15–E17):** Mở `/search?topic={id}` (Trang Chủ đề), `/search?tag={name}` (Trang Tag) hoặc bật bộ lọc khi `q` rỗng → kiểm hạn mức tìm kiếm (Guest 10/60s, User 20/60s) → truy vấn keyset pagination trên PostgreSQL (không AI, không kết quả phụ, không giới hạn 120 bài, mặc định `Mới nhất`, đổi được `Nhiều upvote nhất`) → hiển thị 15 bài/lượt + `TopicHeaderBar` khi lọc đúng 1 Chủ đề.
- **Các nhánh thay thế & biên:**
  - Cuộn tải thêm (`cursor != null`) → không trừ hạn mức, tải liên tục cho đến hết toàn bộ bài khớp (ví dụ 130 bài tải hết không hiện `end-cap`).
  - Bấm `TopicFollowButton` trên `TopicHeaderBar` → User gọi `POST/DELETE /api/v1/topics/{id}/follow` (ranh giới M07); Guest chuyển `/login?next=...`.
  - Bấm `"Xóa bộ lọc"` khi `q` rỗng → xóa toàn bộ lọc và chuyển về `SCR-M06-02--idle` (không gọi API, `E18`).
  - Guest bấm `"Chỉ nội dung đang theo dõi"` → mở `GuestLoginPromptPopover` (`E24`).
  - Vượt hạn mức (`429 RATE_LIMITED`) → hiện `SCR-M06-02--error` kèm nút `"Thử lại"` (`E20`).
  - Lỗi nền (`401 TOKEN_EXPIRED`, `403`, `503`) tuân theo [M06_common/detail.md §6.2](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

---

## 2. Thiết kế chi tiết phía Client

Biến thể M06-03 tái sử dụng sơ đồ lớp Client chuẩn tại [M06_common/detail.md §5](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02) (tập trung vào `SearchPage`, `TopicHeaderBar`, `TopicFollowButton`, `SearchFilterPanel`, `FeedList`, `PostCard`, `GuestLoginPromptPopover`, `DiscoveryApi`).

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

### Quy tắc hiển thị khác biệt của `SearchPage` khi `isFilterBrowseMode === true`

| Thành phần Client | Hành vi trong `M06_filter-browse` | So sánh với `M06_query-search` |
|---|---|---|
| `TopicHeaderBar` & `TopicFollowButton` | Hiển thị khi `topicId != null` và `activeTopic != null` (`SCR-M06-02--long`: `"Chủ đề"`, `<h1>`, `"{n} người theo dõi"`, nút `Theo dõi` / `Đang theo dõi`) | Ẩn khi có từ khóa `q` |
| `SecondaryResultsCard` | **Ẩn hoàn toàn** (`secondaryResults === null`) | Hiển thị tối đa 3/loại |
| Công tắc `"Tìm kiếm thông minh"` (Guest) | **Ẩn hoàn toàn** | Hiển thị cho Guest |
| Hộp chọn Sắp xếp (`Select`) | Chỉ có 2 tùy chọn: `Mới nhất` (mặc định) và `Nhiều upvote nhất` | Có thêm `Liên quan` (mặc định) |
| `FeedList` (`end-cap`) | `isCapped` luôn `false` — không bao giờ hiện dòng `end-cap`; hiện `"Đang tải thêm…"` khi kéo trang tiếp | Có trần 120 bài và dòng `end-cap` |
| `SearchHistoryStore` | **Không** gọi `record()` | Gọi `record(trimmed)` khi gửi từ khóa |

---

## 3. Thiết kế chi tiết phía Server

### 3.1 Biểu đồ lớp phía Server (biến thể M06-03)

```mermaid
classDiagram
    class SearchController {
        <<RestController /api/v1/search>>
        -searchService: SearchService
        -clientIpResolver: ClientIpResolver
        +searchPosts(q: String, topicId: Long, tag: String, time: SearchTimeRange, following: boolean, sort: SearchSort, cursor: String, req: HttpServletRequest): SearchResponse
    }

    class SearchService {
        <<interface>>
        +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String): SearchResponse
    }

    class SearchServiceImpl {
        <<Service>>
        -searchReadRepository: SearchReadRepository
        -postCardAssembler: PostCardAssembler
        -rateLimiter: InMemoryRateLimiter
        -businessTime: BusinessTime
        -cursors: Cursors
        +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String): SearchResponse
        -browseByFilters(criteria: SearchCriteria, viewerId: Long, clientIp: String): SearchResponse
    }

    class SearchReadRepository {
        <<Repository JdbcClient>>
        -jdbc: JdbcClient
        +browsePostsByKeyset(spec: SearchFilterSpec, sort: SearchSort, keyset: KeysetPosition, viewerId: Long, limitPlusOne: int): List~PostRow~
        +findTopicHeader(topicId: long, viewerId: Long): Optional~TopicHeaderView~
    }

    class VisiblePostSql {
        <<discovery.repository>>
        +predicate(): String
    }

    class FollowingScopeSql {
        <<discovery.repository>>
        +forSearch(): String
    }

    class PostCardAssembler {
        <<discovery.service>>
        +assemble(rows: List~PostRow~, viewerId: Long): List~PostCardView~
    }

    class InMemoryRateLimiter {
        <<common.service>>
        +check(key: String, rule: RateLimitRule): void
    }

    class BusinessTime {
        <<common.service>>
        +startOfDay(t: Instant): Instant
        +startOfWeek(t: Instant): Instant
        +startOfMonth(t: Instant): Instant
    }

    class Cursors {
        <<common>>
        +encodeNewest(publishedAt: Instant, id: long): String
        +encodeTop(upvotes: int, publishedAt: Instant, id: long): String
        +decodeKeyset(cursor: String): KeysetPosition
    }

    class FollowController {
        <<RestController interaction M07>>
        -followService: FollowService
        +followTopic(topicId: long): ResponseEntity~Void~
        +unfollowTopic(topicId: long): ResponseEntity~Void~
    }

    class FollowService {
        <<interface interaction M07>>
        +followTopic(userId: long, topicId: long): void
        +unfollowTopic(userId: long, topicId: long): void
    }

    class TopicHeaderView {
        <<record DTO>>
        +id: long
        +name: String
        +followerCount: long
        +following: boolean
    }

    class SearchResponse {
        <<record DTO>>
        +posts: List~PostCardView~
        +secondaryResults: SuggestResponse
        +nextCursor: String
        +capped: boolean
        +activeTopic: TopicHeaderView
    }

    SearchController --> SearchService : delegates browse
    SearchService <|.. SearchServiceImpl : implements
    SearchServiceImpl --> SearchReadRepository : queries keyset and topic header
    SearchServiceImpl --> PostCardAssembler : builds cards
    SearchServiceImpl --> InMemoryRateLimiter : checks on cursor null only
    SearchServiceImpl --> BusinessTime : resolves VN calendar start
    SearchServiceImpl --> Cursors : encodes keyset cursor
    SearchReadRepository ..> VisiblePostSql : applies visibility rules
    SearchReadRepository ..> FollowingScopeSql : applies forSearch scope
    SearchServiceImpl ..> SearchResponse : returns capped false
    SearchResponse o-- TopicHeaderView : 0..1 when single topic
    FollowController --> FollowService : boundary M07 follow topic
```
![Sơ đồ lớp Server cho biến thể M06-03 Duyệt bài theo bộ lọc và Trang Chủ đề-Tag](diagrams/m06-03-server-classes.svg)

> **Lưu ý kiến trúc:** Sơ đồ trên thể hiện rõ `SearchServiceImpl` trong nhánh duyệt bộ lọc hoàn toàn **không** gọi `AiService`, `FeatureSwitchService`, `SearchRanking` hay `EntitySuggestService`. Việc theo dõi/bỏ theo dõi Chủ đề trên `TopicHeaderBar` đi trực tiếp qua ranh giới module `interaction` (`FollowController` → `FollowService`), giữ `discovery` thuần túy chỉ đọc (`ARCH-001` §5.16).

### 3.2 Hợp đồng API, JSON Payload và Lỗi RFC 9457

**Endpoint duyệt bài:** `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=` (không có `q` hoặc `q=""`).

- **Response `200 OK` (Trang Chủ đề "Toán học" — khớp `SCR-M06-02--long`):**
```json
{
  "posts": [
    {
      "id": 9105,
      "title": "Cách chứng minh bất đẳng thức Cauchy-Schwarz nhanh trong 3 bước",
      "snippet": "Tổng hợp các kỹ thuật chọn điểm rơi và tách hằng số thường gặp trong đề thi học sinh giỏi cấp tỉnh lớp 11 và 12.",
      "publishedAt": "2026-12-05T07:30:00Z",
      "anonymous": false,
      "author": { "id": 312, "username": "lan.math", "displayName": "Lan Phương", "avatarUrl": "/media/avatars/312.webp" },
      "authorBanned": false,
      "topics": [{ "id": 1, "name": "Toán học" }],
      "tags": [{ "id": 12, "name": "toan-12" }],
      "group": null,
      "upvoteCount": 19,
      "commentCount": 4
    }
  ],
  "secondaryResults": null,
  "nextCursor": "eyJ0eXBlIjoiTkVXRVNUIiwicHVibGlzaGVkQXQiOiIyMDI2LTEyLTA0VDE4OjEyOjAwWiIsImlkIjo4OTgxfQ",
  "capped": false,
  "activeTopic": {
    "id": 1,
    "name": "Toán học",
    "followerCount": 46,
    "following": true
  }
}
```
- **Endpoint theo dõi / bỏ theo dõi Chủ đề (ranh giới M07):**
  - `POST /api/v1/topics/{id}/follow` → `204 No Content` (idempotent nếu đã theo dõi).
  - `DELETE /api/v1/topics/{id}/follow` → `204 No Content` (idempotent nếu chưa theo dõi).
- **Lỗi `429 RATE_LIMITED`:** Giống cấu trúc RFC 9457 của `M06_query-search` (`10/60s` Guest, `20/60s` User khi `cursor == null`); cuộn tải thêm (`cursor != null`) không bao giờ bị từ chối bởi rate limiter.

### 3.3 Quy tắc truy vấn SQL và giao dịch

- Toàn bộ nhánh `browseByFilters` chạy trong `@Transactional(readOnly = true)`:
  - Ép `effectiveSort = (criteria.sort() == TOP) ? TOP : NEWEST`.
  - Lọc `VisiblePostSql.predicate()` + các bộ lọc hiện hành (`topicId` qua `post_topics`, `tag` qua `post_tags JOIN tags t ON t.id = pt.tag_id AND t.status = 'ACTIVE'`, `publishedAfter` qua `BusinessTime`, `FollowingScopeSql.forSearch()` khi `following = true`).
  - Truy vấn lấy `LIMIT 16` (`PAGE_SIZE + 1`): nếu có 16 dòng thì trả 15 dòng đầu và mã hóa keyset cursor từ phần tử thứ 15; nếu ≤ 15 dòng thì `nextCursor = null`. `capped` luôn `false`.
  - Khi `cursor == null && criteria.topicId() != null`: truy vấn `findTopicHeader(topicId, viewerId)` đọc `topics (deleted_at IS NULL)`, `COUNT(*) FROM follows WHERE topic_id = :topicId` và `EXISTS (SELECT 1 FROM follows WHERE follower_id = :viewerId AND topic_id = :topicId)`.

---

## 4. Kịch bản tương tác chi tiết

### 4.1 Bảng thứ tự thực thi (luồng chính, cuộn vô hạn, theo dõi Chủ đề và nhánh lỗi)

| Bước | Phía | Luồng / Nhánh | Thành phần gọi → bị gọi | Đầu vào / Điều kiện | Kết quả & Xử lý lỗi |
|---|---|---|---|---|---|
| 1 | Client | Chính (E15–E16) | `SearchPage` → `DiscoveryApi.useSearchPosts` | Mở `/search?topic=1` (`q` rỗng, `effectiveSort = NEWEST`) | Hiện `SCR-M06-02--loading`, gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST` |
| 2 | Server | Chính & Lỗi 429 (E20) | `SearchController` → `SearchServiceImpl` → `InMemoryRateLimiter.check` | `cursor == null`: Guest `10/60s`, User `20/60s` | Vượt ngưỡng → ném `BusinessException(RATE_LIMITED)`, `ApiExceptionHandler` trả `429` → Client hiện `SCR-M06-02--error` |
| 3 | Server | Chính | `SearchServiceImpl` → `SearchReadRepository.browsePostsByKeyset` + `findTopicHeader` | `@Transactional(readOnly = true)`, `LIMIT 16`, không gọi AI / `SearchRanking` / `EntitySuggestService` | Trả 15 bài đầu, keyset `nextCursor`, `capped = false`, `secondaryResults = null`, `activeTopic` |
| 4 | Client | Chính (E17 — không trần 120) | `FeedList` (`IntersectionObserver`) → `fetchNextPage(nextCursor)` | Người dùng cuộn xuống đáy (kể cả trang thứ 9 trở đi, > 120 bài) | Gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...`; Server bỏ qua rate limit, trả 15 bài kế bằng keyset cho đến khi hết bài (`nextCursor = null`) |
| 5 | Client → Server | Ranh giới M07 (Theo dõi Chủ đề) | `TopicFollowButton` → `POST/DELETE /api/v1/topics/{id}/follow` (`FollowController` → `FollowService`) | User bấm `Theo dõi` / `Đang theo dõi` trên `TopicHeaderBar` | Nếu Guest → chuyển `/login?next=...`. Nếu User → ghi/xóa dòng `follows`, trả `204`, cập nhật `following` và `followerCount` |
| 6 | Client | Thay thế (E18 — Xóa bộ lọc) | `SearchFilterPanel` → `SearchPage.onClearFilters()` | `q` đang rỗng, bấm `"Xóa bộ lọc"` | Đặt URL về `/search`, dừng gọi API, render ngay `SCR-M06-02--idle` |
| 7 | Client | Thay thế (E24 — Guest Following) | `SearchFilterPanel` → `GuestLoginPromptPopover` | Guest bấm `"Chỉ nội dung đang theo dõi"` | Giữ checkbox OFF, mở `GuestLoginPromptPopover`, không gọi API |

### 4.2 Biểu đồ tuần tự phía Client (`SCR-M06-02` chế độ duyệt bộ lọc)

```mermaid
sequenceDiagram
    autonumber
    participant U as Người dùng (Guest/User)
    participant Page as SearchPage (SCR-M06-02)
    participant Top as TopicHeaderBar / TopicFollowButton
    participant API as DiscoveryApi
    participant IntAPI as InteractionApi (M07)
    participant S as Server

    U->>Page: Mở /search?topic=1 (hoặc chọn bộ lọc khi q rỗng)
    Page->>Page: Xác định isFilterBrowseMode=true, ép sort còn NEWEST/TOP
    Page->>API: useSearchPosts(topicId=1, sort=NEWEST, cursor=null)
    API->>S: GET /api/v1/search/posts?topicId=1&sort=NEWEST
    alt 200 OK có bài viết
        S-->>API: 200 SearchResponse (posts[15], secondary=null, nextCursor, capped=false, activeTopic)
        API-->>Page: Render TopicHeaderBar, FeedList (ẩn SecondaryResultsCard và Switch AI)
        opt User bấm nút Theo dõi hoặc Đang theo dõi trên TopicHeaderBar
            U->>Top: Bấm TopicFollowButton
            alt Là Guest
                Top->>Page: Điều hướng /login?next=/search?topic=1
            else Đã đăng nhập
                Top->>IntAPI: POST hoặc DELETE /api/v1/topics/1/follow
                IntAPI->>S: Gửi yêu cầu cập nhật bảng follows
                S-->>IntAPI: 204 No Content
                IntAPI-->>Top: Cập nhật trạng thái following và followerCount
            end
        end
        opt Cuộn tải thêm không giới hạn 120 bài
            U->>Page: Cuộn chạm đáy FeedList (kể cả sau mốc 120 bài)
            Page->>API: fetchNextPage(keysetCursor)
            API->>S: GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...
            S-->>API: 200 SearchResponse (15 bài kế, capped=false)
            API-->>Page: Nối thêm bài (không bao giờ hiện dòng end-cap)
        end
        opt Bấm "Xóa bộ lọc" khi q đang rỗng
            U->>Page: Bấm nút "Xóa bộ lọc"
            Page->>Page: Xóa query params về /search và hiện SCR-M06-02--idle
        end
    else 200 OK danh sách bài rỗng
        S-->>API: 200 SearchResponse (posts=[], capped=false, activeTopic)
        API-->>Page: Render EmptyState không có bài phù hợp bộ lọc
    else 429 RATE_LIMITED
        S-->>API: 429 application/problem+json (Retry-After)
        API-->>Page: Hiện SCR-M06-02--error kèm nút "Thử lại"
    end
```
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

### 4.3 Biểu đồ tuần tự phía Server (`GET /api/v1/search/posts` với `q` rỗng + lọc & Follow Topic)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant Ctrl as SearchController
    participant Svc as SearchServiceImpl
    participant Lim as InMemoryRateLimiter
    participant Repo as SearchReadRepository
    participant Asm as PostCardAssembler
    participant Follow as FollowController / FollowService (M07)
    participant DB as PostgreSQL

    C->>Ctrl: GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...
    Ctrl->>Ctrl: Lấy viewerIdOrNull(), clientIp, kiểm Guest + following=true (401)
    Ctrl->>Svc: searchPosts(criteria với q rỗng, viewerId, clientIp)
    alt Lượt tải đầu hoặc đổi lọc/sort (cursor == null)
        Svc->>Lim: check(key, Guest 10/60s hoặc User 20/60s)
        alt Vượt ngưỡng tần suất
            Lim-->>Svc: ném BusinessException(RATE_LIMITED)
            Note over Ctrl: ApiExceptionHandler ánh xạ sang 429 + Retry-After
            Ctrl-->>C: 429 application/problem+json
        else Hợp lệ
            Lim-->>Svc: tiếp tục
        end
    else Tải trang tiếp bằng keyset (cursor != null)
        Note over Svc: Bỏ qua InMemoryRateLimiter (FR-M06-02.30)
        Svc->>Svc: Giải mã KeysetPosition từ cursor
    end
    Note over Svc: Không gọi AiService, không gọi SearchRanking, không gọi EntitySuggestService
    Svc->>Svc: Chuẩn hóa sort (TOP giữ TOP, còn lại ép NEWEST)
    Svc->>Repo: browsePostsByKeyset(spec, sort, keyset, viewerId, 16)
    Repo->>DB: SELECT posts với VisiblePostSql + bộ lọc + keyset LIMIT 16
    DB-->>Repo: 0..16 PostRow
    opt cursor == null và lọc đúng 1 Topic
        Svc->>Repo: findTopicHeader(topicId, viewerId)
        Repo->>DB: SELECT topics + COUNT(follows) + EXISTS(viewer follow)
        DB-->>Repo: Optional~TopicHeaderView~
    end
    Svc->>Asm: assemble(tối đa 15 dòng đầu, viewerId)
    Asm-->>Svc: List~PostCardView~
    Svc->>Svc: Tạo nextCursor nếu đủ 16 dòng, đặt capped=false và secondaryResults=null
    Svc-->>Ctrl: SearchResponse
    Ctrl-->>C: 200 OK SearchResponse
    opt User bấm Theo dõi hoặc Bỏ theo dõi Chủ đề (luồng riêng M07)
        C->>Follow: POST hoặc DELETE /api/v1/topics/1/follow
        Follow->>DB: INSERT hoặc DELETE bảng follows
        DB-->>Follow: hoàn tất
        Follow-->>C: 204 No Content
    end
```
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

---

## 5. Ma trận kiểm chứng kịch bản (`SC-M06-003` nhánh truy vấn rỗng)

| Mã SC / Quy tắc | Mô tả tình huống | Thành phần xử lý trong thiết kế | Trạng thái phủ |
|---|---|---|---|
| `SC-M06-003` E15–E16 | Mở trang Chủ đề / Tag (`q` rỗng): không gọi AI, không hiện kết quả phụ, mặc định `Mới nhất`, ẩn tùy chọn `Liên quan`, đổi được `Nhiều upvote nhất` | `SearchPage` (`isFilterBrowseMode`), `SearchServiceImpl.browseByFilters` | Đầy đủ |
| `SC-M06-003` E17 | Duyệt Chủ đề có > 120 bài (vd. 130 bài) tải hết mọi trang không bị chặn ở 120 và không hiện `end-cap` | `SearchReadRepository.browsePostsByKeyset`, `Cursors` keyset, `capped = false` | Đầy đủ |
| `SC-M06-003` E18 | Bấm `"Xóa bộ lọc"` khi `q` rỗng → quay về `SCR-M06-02--idle`, không gọi API | `SearchPage.onClearFilters()` đặt URL `/search`, `enabled = false` | Đầy đủ |
| `SC-M06-003` E19 | Tag `DISABLED` bị loại khỏi danh sách chọn lọc và không trả bài khi mở trực tiếp URL | `GET /api/v1/tags` (`ACTIVE`) và điều kiện `t.status = 'ACTIVE'` trong `SearchReadRepository` | Đầy đủ |
| `SC-M06-003` E20 | Mở trang Chủ đề/Tag, đổi lọc, đổi sort tính 1 lượt vào hạn mức tìm kiếm; cuộn tải thêm không tính | `InMemoryRateLimiter.check` chỉ gọi khi `cursor == null` | Đầy đủ |
| `SC-M06-003` E23–E26 | Guest duyệt bài công khai bình thường; bấm Following mở `GuestLoginPromptPopover`; không ghi lịch sử trình duyệt; không giảm hạng HEAVY vì không có `Liên quan` | `SearchPage`, `GuestLoginPromptPopover`, bỏ qua `SearchHistoryStore.record()` và `SearchRanking` | Đầy đủ |
| `SCR-M06-02--long` | Đầu trang Chủ đề hiện tên Chủ đề, số người theo dõi và nút `Theo dõi`/`Đang theo dõi` đồng bộ M07 | `TopicHeaderBar`, `TopicFollowButton`, `SearchResponse.activeTopic`, `FollowController` | Đầy đủ |
