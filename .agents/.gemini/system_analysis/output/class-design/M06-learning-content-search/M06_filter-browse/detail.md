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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang Chủ đề/Tag hoặc chọn bộ lọc khi từ khóa rỗng:** Người dùng (Guest hoặc người đã đăng nhập) truy cập `/search?topic=1` (hoặc `/search?tag=...`, hay bật ít nhất một bộ lọc khi `q` đang rỗng) trên `SearchPage` (`SCR-M06-02`).
2. **Xác định chế độ duyệt theo bộ lọc (`isFilterBrowseMode`):** `SearchPage` nhận thấy `q` rỗng và có bộ lọc đang bật, lập tức chuyển sang chế độ duyệt (`isFilterBrowseMode = true`), loại tùy chọn `Liên quan` khỏi hộp Sắp xếp và ép `sort` về `NEWEST` (mặc định) hoặc `TOP`, đồng thời không ghi lịch sử tìm kiếm.
3. **Kích hoạt truy vấn đọc bài trang đầu:** `SearchPage` gọi hook `DiscoveryApi.useSearchPosts(topicId = 1, sort = NEWEST, cursor = null)` để tải 15 bài mới nhất thuộc Chủ đề đang chọn.
4. **Gửi yêu cầu HTTP duyệt bài sang máy chủ:** `DiscoveryApi` gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST` tới `Server` (gắn Bearer token nếu người dùng đã đăng nhập).
5. **Nhánh `200 OK` có bài viết — Nhận danh sách bài và tiêu đề Chủ đề:** `Server` trả `200 OK SearchResponse` gồm 15 `PostCardView`, `secondaryResults = null`, `nextCursor` (keyset cursor), `capped = false` (không giới hạn 120 bài) và `activeTopic` (`id`, `name`, `followerCount`, `following`).
6. **Hiển thị thanh Chủ đề và danh sách bài viết:** `DiscoveryApi` trả dữ liệu về `SearchPage` để render `TopicHeaderBar` (kèm `TopicFollowButton`), `FeedList` và cột bộ lọc, đồng thời ẩn hoàn toàn `SecondaryResultsCard` và công tắc `"Tìm kiếm thông minh"`.
7. **Nhánh tùy chọn — Bấm nút Theo dõi / Đang theo dõi trên `TopicHeaderBar`:** Người dùng bấm `TopicFollowButton` để bật hoặc tắt theo dõi Chủ đề hiện tại.
8. **Nhánh là Guest — Điều hướng tới trang đăng nhập:** Vì Guest chưa có tài khoản, `TopicFollowButton` yêu cầu `SearchPage` điều hướng sang `/login?next=/search?topic=1` để đăng nhập rồi quay lại đúng trang Chủ đề.
9. **Nhánh đã đăng nhập — Gọi API theo dõi Chủ đề (ranh giới M07):** `TopicFollowButton` gọi `InteractionApi` phát lệnh `POST /api/v1/topics/1/follow` (khi chưa theo dõi) hoặc `DELETE /api/v1/topics/1/follow` (khi đang theo dõi).
10. **Gửi yêu cầu cập nhật bảng `follows` tới máy chủ:** `InteractionApi` gửi request ghi/xóa liên kết theo dõi Chủ đề sang `Server` (tách khỏi `DiscoveryApi` chỉ đọc).
11. **Nhận xác nhận thành công `204 No Content`:** `Server` cập nhật xong bảng `follows` và trả `204 No Content` về `InteractionApi`.
12. **Cập nhật trạng thái nút và số người theo dõi:** `InteractionApi` báo hoàn tất để `TopicHeaderBar` / `TopicFollowButton` cập nhật ngay trạng thái `following` và bộ đếm `followerCount`.
13. **Nhánh tùy chọn — Cuộn chạm đáy tải thêm không giới hạn 120 bài:** Người dùng cuộn xuống phần tử sentinel cuối `FeedList` (kể cả khi đã qua trang thứ 8, vượt mốc 120 bài).
14. **Yêu cầu tải trang tiếp bằng keyset cursor:** `SearchPage` gọi `DiscoveryApi.fetchNextPage(keysetCursor)` truyền con trỏ keyset của phần tử cuối trang hiện tại.
15. **Gửi yêu cầu HTTP tải trang kế tiếp:** `DiscoveryApi` gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...` sang `Server` (không bị trừ vào hạn mức tìm kiếm).
16. **Nhận 15 bài kế tiếp (`capped = false`):** `Server` trả `200 OK SearchResponse` chứa tối đa 15 bài kế tiếp và keyset `nextCursor` mới (hoặc `null` khi đã hết toàn bộ bài khớp).
17. **Nối thêm bài liên tục không hiện `end-cap`:** `DiscoveryApi` ghép dữ liệu mới vào `SearchPage` để nối tiếp các `PostCard` vào `FeedList`, tuyệt đối không hiển thị dòng giới hạn 120 bài `end-cap`.
18. **Nhánh tùy chọn — Bấm `"Xóa bộ lọc"` khi `q` đang rỗng:** Người dùng bấm nút `"Xóa bộ lọc"` trên cột lọc của `SearchPage`.
19. **Đưa trang về trạng thái `idle` không gọi API:** `SearchPage` xóa sạch toàn bộ query params về `/search`, tắt truy vấn và hiển thị ngay trạng thái `SCR-M06-02--idle`.
20. **Nhánh `200 OK` danh sách bài rỗng — Nhận phản hồi 0 bài:** Khi không có bài nào khớp tổ hợp bộ lọc hiện hành (ví dụ Tag `DISABLED` hoặc bộ lọc hẹp), `Server` trả `200 OK SearchResponse` với `posts = []`, `capped = false` và `activeTopic` (nếu lọc đúng 1 Chủ đề).
21. **Hiển thị trạng thái không có bài phù hợp bộ lọc:** `DiscoveryApi` trả dữ liệu rỗng để `SearchPage` render `EmptyState` thông báo không có bài phù hợp bộ lọc (vẫn giữ `TopicHeaderBar` và cột lọc để người dùng điều chỉnh).
22. **Nhánh `429 RATE_LIMITED` — Vượt hạn mức tìm kiếm ở lượt mở trang hoặc đổi lọc:** Khi người dùng vượt quá 10 lượt/60 giây (Guest) hoặc 20 lượt/60 giây (User), `Server` trả `429 application/problem+json` kèm header `Retry-After`.
23. **Hiển thị trạng thái lỗi kèm nút `"Thử lại"`:** `DiscoveryApi` chuyển `ApiError(429, RATE_LIMITED)` về `SearchPage` để hiển thị `SCR-M06-02--error` với nút `"Thử lại"`.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu duyệt bài với từ khóa rỗng:** `Client` gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...` (không có `q` hoặc `q` rỗng) tới `SearchController`.
2. **Trích xuất danh tính người xem và kiểm tra quyền bộ lọc:** `SearchController` lấy `viewerIdOrNull()` từ phiên, lấy `clientIp` qua `ClientIpResolver` và chặn bằng `401 UNAUTHENTICATED` nếu Guest gửi trực tiếp `following=true` qua API.
3. **Ủy thác nhánh duyệt bộ lọc xuống `SearchServiceImpl`:** `SearchController` chuyển `SearchCriteria` (có `q` rỗng và ≥ 1 bộ lọc) xuống `SearchServiceImpl.searchPosts`, kích hoạt luồng `browseByFilters` trong `@Transactional(readOnly = true)`.
4. **Nhánh lượt tải đầu hoặc đổi lọc/sort (`cursor == null`) — Kiểm tra hạn mức tần suất:** `SearchServiceImpl` gọi `InMemoryRateLimiter.check(key, rule)` áp dụng ngưỡng `10 lượt/60s` theo IP cho Guest hoặc `20 lượt/60s` theo `userId` cho User/Mod/Admin.
5. **Nhánh vượt ngưỡng tần suất — Ném `BusinessException(RATE_LIMITED)`:** `InMemoryRateLimiter` ném ngoại lệ mang thời gian chờ `retryAfterSeconds` thoát khỏi service.
6. **Trả lỗi `429 Too Many Requests`:** `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ ngoại lệ thành `429 application/problem+json` kèm header `Retry-After` trả về `Client`.
7. **Nhánh hợp lệ — Cho phép đi tiếp:** `InMemoryRateLimiter` ghi nhận lượt trong cửa sổ trượt 60 giây và trả quyền thực thi cho `SearchServiceImpl`.
8. **Nhánh tải trang tiếp bằng keyset (`cursor != null`) — Giải mã vị trí keyset:** `SearchServiceImpl` **bỏ qua `InMemoryRateLimiter`** (theo `FR-M06-02.30`) và giải mã `KeysetPosition` (`publishedAt`, `id` hoặc `upvotes`, `publishedAt`, `id`) từ chuỗi `cursor` để duyệt trang kế tiếp ổn định.
9. **Chuẩn hóa tiêu chí sắp xếp và bỏ qua AI/Ranking/Secondary:** `SearchServiceImpl` giữ `TOP` nếu được chọn, ngược lại ép về `NEWEST` (vì không có điểm liên quan `RELEVANCE`), đồng thời hoàn toàn không gọi `AiService`, `SearchRanking` hay `EntitySuggestService` (nhờ đó tác giả `HEAVY` không bị giảm hạng).
10. **Truy vấn keyset trên `SearchReadRepository`:** `SearchServiceImpl` gọi `SearchReadRepository.browsePostsByKeyset(spec, sort, keyset, viewerId, 16)` (lấy `PAGE_SIZE + 1 = 16` dòng để nhận biết còn trang kế tiếp hay không).
11. **Thực thi SQL keyset trên PostgreSQL:** `SearchReadRepository` chạy `SELECT` trên `posts` ghép `VisiblePostSql`, điều kiện lọc (`post_topics`, `tags.status = 'ACTIVE'`, `publishedAfter` theo giờ VN từ `BusinessTime`, `FollowingScopeSql.forSearch()`) và điều kiện keyset với khóa hòa cuối `id DESC`, `LIMIT 16`.
12. **Nhận tối đa 16 bản ghi `PostRow`:** `PostgreSQL` trả về 0..16 dòng `PostRow` theo đúng thứ tự `NEWEST` hoặc `TOP`.
13. **Nhánh tùy chọn (`cursor == null` và lọc đúng 1 Topic) — Đọc thông tin tiêu đề Chủ đề:** `SearchServiceImpl` gọi `SearchReadRepository.findTopicHeader(topicId, viewerId)` để nạp dữ liệu cho `TopicHeaderBar` trên trang Chủ đề (`SCR-M06-02--long`).
14. **Thực thi SQL đọc Chủ đề và trạng thái theo dõi:** `SearchReadRepository` truy vấn `PostgreSQL` lấy tên Chủ đề chưa xóa (`topics.deleted_at IS NULL`), đếm `COUNT(*) FROM follows WHERE topic_id = :topicId` và kiểm tra `EXISTS` xem `viewerId` hiện có đang theo dõi Chủ đề này không.
15. **Nhận `Optional<TopicHeaderView>`:** `PostgreSQL` trả về thông tin tiêu đề Chủ đề (`id`, `name`, `followerCount`, `following`).
16. **Lắp ráp tối đa 15 thẻ bài viết:** `SearchServiceImpl` cắt tối đa 15 dòng đầu và gọi `PostCardAssembler.assemble(first15Rows, viewerId)` để dựng đoạn trích ≤ 150 ký tự, ghép tác giả, Chủ đề, Tag và nhãn tác giả `BANNED`.
17. **Nhận danh sách `PostCardView`:** `PostCardAssembler` trả `List<PostCardView>` hoàn chỉnh về `SearchServiceImpl`.
18. **Đóng gói keyset `nextCursor` và cố định `capped = false`:** Nếu truy vấn trả đủ 16 dòng, `SearchServiceImpl` mã hóa keyset cursor từ phần tử thứ 15 qua `Cursors`; ngược lại đặt `nextCursor = null`. Luôn đặt `capped = false` và `secondaryResults = null`.
19. **Trả `SearchResponse` về controller:** Giao dịch chỉ đọc kết thúc; `SearchServiceImpl` trả `SearchResponse` cho `SearchController`.
20. **Phản hồi `200 OK` về trình duyệt:** `SearchController` trả `200 OK SearchResponse` cho `Client`.
21. **Nhánh tùy chọn — Luồng riêng theo dõi/bỏ theo dõi Chủ đề (M07):** Khi người dùng đã đăng nhập bấm `TopicFollowButton`, `Client` gửi trực tiếp `POST /api/v1/topics/1/follow` hoặc `DELETE /api/v1/topics/1/follow` tới `FollowController` / `FollowService` thuộc module `interaction` (tách hoàn toàn khỏi module `discovery` chỉ đọc).
22. **Ghi hoặc xóa bản ghi bảng `follows`:** `FollowService` thực thi `INSERT` (idempotent) hoặc `DELETE` trên bảng `follows` trong `PostgreSQL`.
23. **Xác nhận hoàn tất cập nhật DB:** `PostgreSQL` commit thay đổi trên bảng `follows` và trả kết quả về `FollowService`.
24. **Phản hồi `204 No Content`:** `FollowController` trả `204 No Content` về `Client` để `TopicFollowButton` cập nhật trạng thái nút và số người theo dõi.

<!-- sequence-steps:authored:end -->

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
