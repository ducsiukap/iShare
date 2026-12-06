<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết cho M06-02 — Tìm kiếm theo từ khóa (Query Search). -->

# M06-02 — Thiết kế chi tiết: Tìm kiếm theo từ khóa

> **Tài liệu liên quan:** [analysis-design.md](analysis-design.md) · [M06_common/detail.md](../M06_common/detail.md) · [report.md](report.md)

## 1. Phạm vi nhánh luồng và liên kết phần dùng chung

Biến thể **M06-02** triển khai toàn bộ luồng tìm kiếm bài viết theo từ khóa có chữ kèm kết quả phụ trên `SCR-M06-02` (`SC-M06-002` M1–M4, E1–E31; `SC-M06-003` nhánh có chữ M1–M2, E1–E14, E20–E26):

- **Nhánh chính:** Gửi truy vấn có chữ (`q.trim().length > 0`) → ghi lịch sử cục bộ → kiểm hạn mức tìm kiếm (Guest 10/60s, User/Mod/Admin 20/60s) → chọn AI ngữ nghĩa (đã đăng nhập & `AI_ENABLED`/`AI_SEARCH` bật) hoặc full-text bỏ dấu (Guest / AI tắt / AI lỗi sau 1 lần thử lại) → chọn Top 120 theo `relevanceScore` → chấm điểm tổng hợp `0,8×relevance + 0,2×engagement` + giảm `×0,5` cho tác giả `HEAVY` khi `sort=RELEVANCE` → tải 15 bài/lượt + khối `"Kết quả khác"` (tối đa 3/loại).
- **Các nhánh thay thế & lỗi:**
  - `q` rỗng / chỉ khoảng trắng và không có bộ lọc → giữ `SCR-M06-02--idle`, không gọi API (`E9`).
  - AI lỗi / timeout > 5s → `OpenAiClient` thử lại 1 lần sau 2s; vẫn lỗi → rơi về full-text cho duy nhất lượt này (`E10`–`E12`).
  - Guest bấm `"Tìm kiếm thông minh"` hoặc `"Chỉ nội dung đang theo dõi"` → mở `GuestLoginPromptPopover`, giữ cả hai điều khiển OFF và giữ kết quả full-text (`E28`, `SC-M06-003` E24).
  - Cuộn tải thêm (`cursor != null`) → không trừ hạn mức; chạm 120 kết quả và cuộn tiếp (`capped = true`) → dừng tải và hiện dòng `end-cap` (`E21`–`E24`).
  - Vượt hạn mức (`429 RATE_LIMITED`) → hiện `SCR-M06-02--error` với nút `"Thử lại"` (`E25`–`E26`).
  - Các quy tắc bảo mật nền và `apiFetch` retry `401 TOKEN_EXPIRED` tuân theo [M06_common/detail.md §3.4 & §6.2](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

---

## 2. Thiết kế chi tiết phía Client

Biến thể M06-02 dùng sơ đồ lớp Client chuẩn tại [M06_common/detail.md §5](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02) (tập trung vào `SearchPage`, `GuestLoginPromptPopover`, `SecondaryResultsCard`, `SearchFilterPanel`, `FeedList`, `PostCard`, `DiscoveryApi`, `AuthSession`).

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

### Hợp đồng phương thức & điều kiện trạng thái của `SearchPage` (biến thể có từ khóa)

| Tình huống dữ liệu | Điều kiện xác định ở `SearchPage` | Giao diện render (khớp artboard `SCR-M06-02`) |
|---|---|---|
| `idle` | `normalizedQ === ""` và không có `topicId`/`tag`/`time`/`following` | `<h1>Tìm kiếm</h1>` + dòng chữ nhạt `"Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"` (`SCR-M06-02--idle`) |
| `loading` | `isPending` ở lượt tải đầu (`cursor == null`) | Subtitle `"Đang tìm…"` + 3 khối `Skeleton` mô phỏng `PostCard` (`SCR-M06-02--loading`) |
| `error` | `error instanceof ApiError && error.code === 'RATE_LIMITED'` | `EmptyState` `"Quá nhiều yêu cầu tìm kiếm"` / `"Bạn đợi ít giây rồi thử lại."` + nút `"Thử lại"` (`SCR-M06-02--error`) |
| `no-result` | `posts.length === 0` sau khi tải xong | Vẫn render `SecondaryResultsCard` nếu `hasAny()`; phần bài viết hiện `EmptyState` `"Không tìm thấy bài nào cho “{q}”"` (`SCR-M06-02--no-result`) |
| `default` / `guest` | `posts.length > 0` | `<h1>Kết quả cho “{q}”</h1>`, Select Sắp xếp (`Liên quan`/`Mới nhất`/`Nhiều upvote nhất`), công tắc `"Tìm kiếm thông minh"` (chỉ khi `isGuest`), `SecondaryResultsCard` (ẩn nếu rỗng), `FeedList`, `SearchFilterPanel` |
| `guest-prompt` | `isGuest && guestPromptAnchor !== null` | `GuestLoginPromptPopover` gắn gần control vừa bấm; giữ Switch & Checkbox OFF và giữ nguyên danh sách full-text |
| `end-cap` | `isCapped && !hasNextPage && reachedCapMessageVisible` | Hiện dòng căn giữa cuối danh sách `"Thu hẹp tìm kiếm để có kết quả chính xác hơn"` (`SCR-M06-02--end-cap`) |

---

## 3. Thiết kế chi tiết phía Server

### 3.1 Biểu đồ lớp phía Server (biến thể M06-02)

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
        -searchRanking: SearchRanking
        -postCardAssembler: PostCardAssembler
        -entitySuggestService: EntitySuggestService
        -aiService: AiService
        -featureSwitchService: FeatureSwitchService
        -rateLimiter: InMemoryRateLimiter
        -businessTime: BusinessTime
        -cursors: Cursors
        +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String): SearchResponse
        -searchByKeywordFirstPage(criteria: SearchCriteria, viewerId: Long): SearchResponse
        -loadNextCandidatePage(cursor: String, viewerId: Long): SearchResponse
        -resolveQueryEmbedding(normalizedQ: String, viewerId: Long): Optional~float[]~
    }

    class SearchRanking {
        <<discovery.service>>
        +rank(candidates: List~CandidateRow~, sort: SearchSort): List~CandidateRow~
        +computeEngagementRaw(upvotes: int, comments: int): double
    }

    class PostCardAssembler {
        <<discovery.service>>
        -userQueryService: UserQueryService
        -classificationService: ClassificationService
        +assemble(rows: List~PostRow~, viewerId: Long): List~PostCardView~
        +buildSnippet(contentJson: String): String
    }

    class EntitySuggestService {
        <<interface>>
        +findSecondaryResults(rawQuery: String, viewerId: Long): SuggestResponse
    }

    class AiService {
        <<interface ai>>
        +embedQuery(queryText: String): Optional~float[]~
    }

    class OpenAiClient {
        <<ai.client>>
        +embedding(text: String): float[]
    }

    class FeatureSwitchService {
        <<interface common>>
        +isAiOn(feature: SwitchName): boolean
    }

    class SearchReadRepository {
        <<Repository JdbcClient>>
        -jdbc: JdbcClient
        +searchSemanticCandidates(queryVec: float[], spec: SearchFilterSpec, viewerId: Long, limitPlusOne: int): List~CandidateRow~
        +searchFullTextCandidates(words: List~String~, spec: SearchFilterSpec, viewerId: Long, limitPlusOne: int): List~CandidateRow~
        +findVisiblePostsByIds(orderedIds: List~Long~, viewerId: Long): List~PostRow~
    }

    class VisiblePostSql {
        <<discovery.repository>>
        +predicate(): String
    }

    class FollowingScopeSql {
        <<discovery.repository>>
        +forSearch(): String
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
        +encodeCandidateSlice(ids: List~Long~, offset: int, capped: boolean): String
        +decodeCandidateSlice(cursor: String): CandidateSliceCursor
    }

    class SearchResponse {
        <<record DTO>>
        +posts: List~PostCardView~
        +secondaryResults: SuggestResponse
        +nextCursor: String
        +capped: boolean
        +activeTopic: TopicHeaderView
    }

    class PostCardView {
        <<record DTO>>
        +id: long
        +title: String
        +snippet: String
        +publishedAt: Instant
        +anonymous: boolean
        +author: AuthorSummary
        +authorBanned: boolean
        +topics: List~TopicRef~
        +tags: List~TagRef~
        +group: GroupRef
        +upvoteCount: int
        +commentCount: int
    }

    class CandidateRow {
        <<record internal>>
        +postId: long
        +relevanceScore: double
        +upvoteCount: int
        +commentCount: int
        +publishedAt: Instant
        +authorHeavyRestricted: boolean
    }

    SearchController --> SearchService : delegates
    SearchService <|.. SearchServiceImpl : implements
    SearchServiceImpl --> SearchReadRepository : queries candidates and pages
    SearchServiceImpl --> SearchRanking : scores and sorts Top 120
    SearchServiceImpl --> PostCardAssembler : builds snippet and cards
    SearchServiceImpl --> EntitySuggestService : fetches secondary results
    SearchServiceImpl --> AiService : embeds query synchronously
    SearchServiceImpl --> FeatureSwitchService : checks AI_SEARCH
    SearchServiceImpl --> InMemoryRateLimiter : enforces 10 or 20 per 60s
    SearchServiceImpl --> BusinessTime : resolves VN calendar start
    SearchServiceImpl --> Cursors : encodes candidate slice
    AiService ..> OpenAiClient : calls embedding 5s timeout 1 retry
    SearchReadRepository ..> VisiblePostSql : applies post visibility
    SearchReadRepository ..> FollowingScopeSql : applies forSearch scope
    SearchRanking ..> CandidateRow : ranks
    SearchServiceImpl ..> SearchResponse : returns
    SearchResponse *-- PostCardView : 0..15 per page
```
![Sơ đồ lớp Server cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/m06-02-server-classes.svg)

> **Ranh giới bất đồng bộ cần phân biệt:** `post.service.EmbeddingJob` (thuộc module `post`, chạy `fixedDelay = 60_000 ms`, `ARCH-001` §5.11) chịu trách nhiệm ghi vector vào cột `posts.embedding` cho các bài có `needs_embedding = true`. `SearchServiceImpl` **không** gọi `EmbeddingJob` và chỉ gọi đồng bộ `AiService.embedQuery(q)` cho chuỗi truy vấn.

### 3.2 Hợp đồng API, JSON Payload và Lỗi RFC 9457

**Endpoint:** `GET /api/v1/search/posts?q=tich+phan&topicId=1&time=THIS_MONTH&following=false&sort=RELEVANCE&cursor=`

- **Response `200 OK` (trang đầu `cursor == null` — có bài viết và kết quả phụ):**
```json
{
  "posts": [
    {
      "id": 9012,
      "title": "Phương pháp tính tích phân từng phần cho bài thi THPT",
      "snippet": "Bài viết tổng hợp quy tắc chọn u và dv cùng 10 dạng bài tập cơ bản đến nâng cao giúp giải nhanh các câu tích phân chứa logarit và lượng giác…",
      "publishedAt": "2026-12-03T09:15:00Z",
      "anonymous": false,
      "author": { "id": 104, "username": "minh.toan", "displayName": "Minh Toán", "avatarUrl": "/media/avatars/104.webp" },
      "authorBanned": false,
      "topics": [{ "id": 1, "name": "Toán học" }],
      "tags": [{ "id": 12, "name": "toan-12" }, { "id": 31, "name": "tich-phan" }],
      "group": { "id": 55, "name": "Ôn thi Toán THPT", "privacy": "PUBLIC" },
      "upvoteCount": 42,
      "commentCount": 11
    }
  ],
  "secondaryResults": {
    "users": [],
    "tags": [{ "id": 31, "name": "tich-phan" }],
    "topics": [{ "id": 1, "name": "Toán học" }],
    "groups": []
  },
  "nextCursor": "eyJ0eXBlIjoiQ0FORElEQVRFIiwiaWRzIjpbOTAxMiw4OTA0XSwib2Zmc2V0IjoxNSwiY2FwcGVkIjp0cnVlfQ",
  "capped": true,
  "activeTopic": null
}
```
- **Response `200 OK` (trang cuối chạm trần 120 bài — `cursor != null`):**
  - `secondaryResults: null` (client giữ nguyên kết quả phụ từ trang 1), `nextCursor: null`, `capped: true` → UI kích hoạt dòng `end-cap` khi người dùng cuộn chạm đáy.
- **Response `429 Too Many Requests` (`SCR-M06-02--error`):**
  - Header: `Content-Type: application/problem+json`, `Retry-After: 24`
```json
{
  "type": "about:blank",
  "title": "Quá nhiều yêu cầu tìm kiếm",
  "status": 429,
  "code": "RATE_LIMITED",
  "detail": "Bạn đợi ít giây rồi thử lại.",
  "retryAfterSeconds": 24
}
```
- **Response `401 Unauthorized` (Guest gửi trực tiếp `following=true` qua API, bỏ qua UI):**
```json
{
  "type": "about:blank",
  "title": "Yêu cầu đăng nhập",
  "status": 401,
  "code": "UNAUTHENTICATED",
  "detail": "Cần đăng nhập để lọc nội dung đang theo dõi."
}
```

### 3.3 Công thức tính điểm & quy tắc truy vấn

1. **Ngữ nghĩa (Semantic — chỉ khi `viewerId != null` và `AiService.embedQuery(q)` có kết quả):**
   - Lọc trước bằng `VisiblePostSql`, bộ lọc hiện hành (`topicId`, `tag`, `publishedAfter`, `FollowingScopeSql.forSearch()`) và `p.embedding IS NOT NULL`.
   - Tính `cosine = 1 - (p.embedding <=> :queryVec)` → `relevanceScore = (cosine + 1.0) / 2.0`.
   - Sắp theo `relevanceScore DESC, p.published_at DESC, p.id DESC` và lấy `LIMIT 121` (`capped = rows.size() > 120`, cắt còn 120 ứng viên).
2. **Full-text dự phòng (Guest, AI tắt, hoặc AI lỗi sau 1 retry):**
   - Tách `normalizedQ` thành danh sách từ tiếng Việt bỏ dấu (`words`, tách theo khoảng trắng).
   - Khớp không phân biệt hoa/thường và dấu trên `title` + văn bản thuần trích từ `content`, yêu cầu khớp ≥ 1 từ (`matchedWords >= 1`).
   - `relevanceScore = (double) matchedWords / totalWords` (**không** dùng `ts_rank`, tuân `BR-M06-13`). Lấy `LIMIT 121` theo `relevanceScore DESC, p.published_at DESC, p.id DESC`.
3. **Chấm điểm & giảm hạng (`SearchRanking.rank`):**
   - `engagementRaw = 2 * ln(1 + upvoteCount) + ln(1 + commentCount)`.
   - Min-max normalization trong tập ứng viên (≤ 120 bài): `engagementScore = (max == min) ? 0.0 : (raw - min) / (max - min)`.
   - `finalScore = 0.8 * relevanceScore + 0.2 * engagementScore`.
   - Nếu `sort == RELEVANCE` và tác giả đang bị hạn chế `HEAVY` (`warning_count >= 5 AND (probation_ends_at IS NULL OR probation_ends_at > now)`): `finalScore = finalScore * 0.5` (âm thầm, không trả cờ ra DTO). Tác giả `LIGHT`, `MEDIUM`, `BANNED` **không** bị giảm hạng.
   - Sắp xếp:
     - `RELEVANCE`: `finalScore DESC, relevanceScore DESC, publishedAt DESC, id DESC`
     - `NEWEST`: `publishedAt DESC, id DESC`
     - `TOP`: `upvoteCount DESC, publishedAt DESC, id DESC`
4. **Giao dịch:** Toàn bộ `SearchServiceImpl.searchPosts` chạy `@Transactional(readOnly = true)` — **lưu ý kỹ thuật:** cuộc gọi mạng đồng bộ `AiService.embedQuery(q)` thực hiện **trước** khi mở kết nối DB chỉ đọc (trong lớp điều phối ngoài transaction hoặc dùng `TransactionTemplate` đọc sau khi có vector) để không giữ connection DB trong tối đa 12 giây (5s + 2s + 5s) khi OpenAI chậm!

---

## 4. Kịch bản tương tác chi tiết

### 4.1 Bảng thứ tự thực thi (luồng chính, dự phòng AI và các nhánh lỗi cụ thể)

| Bước | Phía | Luồng / Nhánh | Thành phần gọi → bị gọi | Đầu vào / Điều kiện | Kết quả & Xử lý lỗi |
|---|---|---|---|---|---|
| 1 | Client | Chính | `SearchBox` → `SearchHistoryStore.record` → `Router.navigate` | Nhấn Enter với `trimmed = "tích phân"` | Ghi cục bộ tối đa 10 mục, chuyển `/search?q=t%C3%ADch%20ph%C3%A2n` |
| 2 | Client | Biên (E9 — ô trống) | `SearchPage` (derived `normalizedQ`) | `normalizedQ === ""` và không có bộ lọc | Render `SCR-M06-02--idle`, dừng — không gọi API, không ghi lịch sử |
| 3 | Client | Biên (E28 / `SC-M06-003` E24) | `SearchPage` / `SearchFilterPanel` → `GuestLoginPromptPopover` | Guest bấm `"Tìm kiếm thông minh"` hoặc `"Chỉ nội dung đang theo dõi"` | Giữ OFF, mở popover mời đăng nhập; không đổi URL, không gọi API |
| 4 | Client | Chính | `SearchPage` → `DiscoveryApi.useSearchPosts` → `apiFetch` | `params = { q, topicId, tag, time, following, sort }`, `cursor = null` | Hiện `SCR-M06-02--loading` (3 skeleton), gửi `GET /api/v1/search/posts?...` |
| 5 | Server | Chính & Lỗi 429 (E25–E26) | `SearchController` → `SearchServiceImpl` → `InMemoryRateLimiter.check` | `cursor == null`: Guest `10/60s` theo IP, User/Mod/Admin `20/60s` theo `userId` | Vượt ngưỡng → ném `BusinessException(RATE_LIMITED)`, `ApiExceptionHandler` trả `429` + `Retry-After` → Client hiện `SCR-M06-02--error` với nút `"Thử lại"` |
| 6 | Server | Chính (User + AI bật) & Dự phòng (E10–E12) | `SearchServiceImpl` → `FeatureSwitchService.isAiOn(AI_SEARCH)` → `AiService.embedQuery` → `OpenAiClient.embedding` | Thực hiện **trước** khi mở DB connection; timeout 5s + 1 retry sau 2s | Có vector `float[1536]` → nhánh semantic; Guest / AI tắt / OpenAI lỗi cả 2 lần → rơi về full-text riêng lượt này (không ghi `ai_decision_logs`, không tắt cờ AI) |
| 7 | Server | Chính | `SearchServiceImpl` → `SearchReadRepository` (`searchSemanticCandidates` / `searchFullTextCandidates`) | Mở read-only transaction; lọc `VisiblePostSql`, bộ lọc, `FollowingScopeSql.forSearch()`; `LIMIT 121` | Trả tối đa 120 ứng viên + cờ `capped = (size > 120)` |
| 8 | Server | Chính | `SearchServiceImpl` → `SearchRanking.rank` → `PostCardAssembler.assemble` + `EntitySuggestService.findSecondaryResults` | Sắp Top 120 theo `sort`, giảm `HEAVY ×0,5` khi `RELEVANCE`, lấy 15 bài đầu, đóng gói `CandidateSliceCursor`, lấy kết quả phụ (không tốn hạn mức gợi ý) | Trả `200 OK SearchResponse(posts[0..15], secondaryResults, nextCursor, capped)` |
| 9 | Client | Chính & Cuộn vô hạn (M4, E20–E24) | `FeedList` (`IntersectionObserver`) → `useSearchPosts.fetchNextPage` | Người dùng cuộn xuống đáy khi `nextCursor != null` | Gửi `GET /api/v1/search/posts?...&cursor=...`; Server **bỏ qua** `InMemoryRateLimiter`, lọc lại 15 ID kế qua `VisiblePostSql`. Khi `nextCursor == null && capped == true` và người dùng cuộn tiếp → hiện dòng `end-cap` |

### 4.2 Biểu đồ tuần tự phía Client (`SCR-M06-02`)

```mermaid
sequenceDiagram
    autonumber
    participant U as Người dùng (Guest/User)
    participant SB as SearchBox (SCR-M06-01)
    participant Hist as SearchHistoryStore
    participant Page as SearchPage (SCR-M06-02)
    participant Pop as GuestLoginPromptPopover
    participant API as DiscoveryApi (useSearchPosts)
    participant S as Server (/api/v1/search/posts)

    U->>SB: Nhập từ khóa và nhấn Enter
    SB->>SB: Chuẩn hóa q.trim()
    alt q rỗng và không có bộ lọc
        SB->>Page: Điều hướng /search (trạng thái idle)
        Page->>Page: Hiện "Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"
    else q có chữ
        SB->>Hist: record(trimmed) (lưu cục bộ tối đa 10 chuỗi)
        SB->>Page: Điều hướng /search?q=...
        Page->>Page: Hiện SCR-M06-02--loading (3 skeleton)
        Page->>API: useSearchPosts(params, cursor=null)
        API->>S: GET /api/v1/search/posts?q=...&sort=RELEVANCE
        alt 200 OK có bài viết
            S-->>API: 200 SearchResponse (posts[15], secondaryResults, nextCursor, capped)
            API-->>Page: Cập nhật dữ liệu trang 1
            Page->>Page: Render SecondaryResultsCard, FeedList, FilterPanel (và Switch AI nếu Guest)
            opt Guest bấm Tìm kiếm thông minh hoặc Chỉ nội dung đang theo dõi
                U->>Page: Bấm công tắc AI hoặc checkbox Following
                Page->>Pop: Mở GuestLoginPromptPopover (giữ cả hai điều khiển OFF)
                Note over Page: Giữ nguyên kết quả full-text, không gọi API
            end
            opt Người dùng đổi bộ lọc hoặc sắp xếp
                U->>Page: Đổi Topic / Tag / Thời gian / Following / Sắp xếp
                Page->>API: Cập nhật URL và gửi truy vấn mới (cursor=null, tính 1 lượt gửi)
            end
            opt Cuộn xuống đáy để tải thêm
                U->>Page: Cuộn chạm sentinel cuối FeedList
                alt Còn nextCursor
                    Page->>API: fetchNextPage(nextCursor)
                    API->>S: GET /api/v1/search/posts?...&cursor=...
                    S-->>API: 200 SearchResponse (15 bài kế, nextCursor mới, capped)
                    API-->>Page: Nối thêm bài vào FeedList
                else Hết nextCursor và capped == true (đã đủ 120 bài)
                    Page->>Page: Hiện SCR-M06-02--end-cap ("Thu hẹp tìm kiếm...")
                end
            end
        else 200 OK không có bài viết (posts rỗng)
            S-->>API: 200 SearchResponse (posts=[], secondaryResults)
            API-->>Page: Render SecondaryResultsCard (nếu có) và SCR-M06-02--no-result
        else 429 RATE_LIMITED
            S-->>API: 429 application/problem+json (Retry-After)
            API-->>Page: ApiError(429, RATE_LIMITED) (xử lý cục bộ)
            Page->>Page: Hiện SCR-M06-02--error kèm nút "Thử lại"
        end
    end
```
![Biểu đồ tuần tự phía Client cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/m06-02-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhập từ khóa và gửi tìm kiếm từ thanh đầu trang:** Người dùng (Guest hoặc người đã đăng nhập) nhập từ khóa vào `SearchBox` (`SCR-M06-01`) và nhấn phím `Enter` (hoặc bấm nút tìm).
2. **Chuẩn hóa chuỗi tìm kiếm đầu vào:** `SearchBox` thực hiện `q.trim()` để bỏ khoảng trắng thừa ở hai đầu và kiểm tra xem truy vấn có ký tự hợp lệ hay không.
3. **Nhánh `q` rỗng và không có bộ lọc — Điều hướng về trạng thái chờ:** Khi chuỗi sau `trim()` rỗng và không bật bộ lọc nào, `SearchBox` điều hướng tới `/search` ở chế độ `idle` mà không ghi lịch sử và không gọi API.
4. **Hiển thị hướng dẫn tìm kiếm (`SCR-M06-02--idle`):** `SearchPage` hiển thị tiêu đề `"Tìm kiếm"` kèm dòng gợi ý `"Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"`.
5. **Nhánh `q` có chữ — Ghi nhận lịch sử tìm kiếm cục bộ:** `SearchBox` gọi `SearchHistoryStore.record(trimmed)` lưu chuỗi vào `localStorage` (khử trùng đưa lên đầu, giữ tối đa 10 chuỗi; hoàn tất trước khi gọi API tìm bài).
6. **Điều hướng sang trang kết quả tìm kiếm:** `SearchBox` chuyển trang tới `/search?q=...` để `SearchPage` (`SCR-M06-02`) tiếp nhận tham số từ URL.
7. **Hiển thị khung chờ tải trang đầu (`SCR-M06-02--loading`):** `SearchPage` dựng trạng thái đang tải với 3 khối `Skeleton` mô phỏng `PostCard` trong khi chờ phản hồi trang 1.
8. **Kích hoạt truy vấn tìm bài viết trang 1:** `SearchPage` gọi hook `DiscoveryApi.useSearchPosts(params, cursor = null)` với bộ tham số từ URL (`q`, `topicId`, `tag`, `time`, `following`, `sort = RELEVANCE`).
9. **Gửi yêu cầu HTTP tìm kiếm sang máy chủ:** `DiscoveryApi` gửi `GET /api/v1/search/posts?q=...&sort=RELEVANCE` tới `Server` (gắn Bearer token nếu đã đăng nhập và `AbortSignal` để hủy truy vấn cũ nếu người dùng đổi bộ lọc nhanh).
10. **Nhánh `200 OK` có bài viết — Nhận kết quả trang đầu:** `Server` trả `200 OK` kèm `SearchResponse` chứa tối đa 15 `PostCardView`, khối `secondaryResults` (tối đa 3 mục mỗi loại thực thể), `nextCursor` (nếu còn bài) và cờ `capped` (cho biết tập khớp vượt trần 120 bài hay không).
11. **Cập nhật dữ liệu trang 1 về `SearchPage`:** `DiscoveryApi` lưu trang 1 vào cache React Query và trả dữ liệu cho `SearchPage`.
12. **Hiển thị kết quả hỗn hợp và cột bộ lọc:** `SearchPage` render `SecondaryResultsCard` (chỉ hiện các nhóm không rỗng), danh sách bài `FeedList` (`PostCard`), cột lọc `SearchFilterPanel` và công tắc `"Tìm kiếm thông minh"` (chỉ hiển thị cho Guest, luôn ở trạng thái OFF).
13. **Nhánh tùy chọn Guest — Bấm điều khiển yêu cầu đăng nhập:** Khi là Guest, người dùng bấm vào công tắc `"Tìm kiếm thông minh"` hoặc checkbox `"Chỉ nội dung đang theo dõi"` trên `SearchPage`.
14. **Mở popover mời đăng nhập và giữ nguyên kết quả full-text:** `SearchPage` mở `GuestLoginPromptPopover` gắn gần điều khiển vừa bấm, giữ cả hai điều khiển ở trạng thái OFF, không đổi URL, không gọi API và giữ nguyên danh sách kết quả full-text đang xem.
15. **Nhánh tùy chọn — Đổi bộ lọc hoặc tiêu chí sắp xếp:** Người dùng thay đổi Chủ đề, Tag, Thời gian, phạm vi `Following` hoặc đổi Sắp xếp (`Liên quan` / `Mới nhất` / `Nhiều upvote nhất`) trên `SearchPage`.
16. **Cập nhật URL và gửi lượt tìm mới (`cursor = null`):** `SearchPage` đồng bộ query params mới lên URL và gọi `DiscoveryApi.useSearchPosts` với `cursor = null` (được tính là 1 lượt gửi vào hạn mức tìm kiếm).
17. **Nhánh tùy chọn — Cuộn xuống đáy để tải thêm:** Người dùng cuộn `FeedList` chạm phần tử sentinel ở cuối danh sách bài hiện tại.
18. **Nhánh còn `nextCursor` — Yêu cầu tải trang kế tiếp:** `SearchPage` gọi `DiscoveryApi.fetchNextPage(nextCursor)` để lấy 15 bài tiếp theo từ danh sách ứng viên đã chốt.
19. **Gửi yêu cầu HTTP tải trang tiếp theo:** `DiscoveryApi` gửi `GET /api/v1/search/posts?...&cursor=...` sang `Server` (không bị trừ vào hạn mức tần suất theo `FR-M06-02.30`).
20. **Nhận 15 bài kế tiếp từ máy chủ:** `Server` trả `200 OK SearchResponse` với tối đa 15 bài kế tiếp, `nextCursor` mới (hoặc `null` nếu hết danh sách) và cờ `capped`.
21. **Nối thêm bài vào `FeedList`:** `DiscoveryApi` ghép trang mới vào danh sách kết quả và `SearchPage` nối thêm các `PostCard` vào cuối `FeedList` mà không làm mất vị trí cuộn.
22. **Nhánh hết `nextCursor` và `capped == true` — Hiện thông báo trần 120 bài:** Khi người dùng đã tải đủ 120 bài ứng viên và tiếp tục cuộn chạm đáy, `SearchPage` dừng gọi API và hiển thị dòng `SCR-M06-02--end-cap` (`"Thu hẹp tìm kiếm để có kết quả chính xác hơn"`).
23. **Nhánh `200 OK` không có bài viết (`posts` rỗng) — Nhận phản hồi 0 bài:** `Server` trả `200 OK SearchResponse` với `posts = []`, kèm `secondaryResults` (vẫn có thể chứa User/Tag/Topic/Group khớp từ khóa).
24. **Hiển thị kết quả phụ (nếu có) và trạng thái không có bài (`SCR-M06-02--no-result`):** `DiscoveryApi` trả dữ liệu về `SearchPage` để vẫn render `SecondaryResultsCard` nếu có mục khớp, đồng thời hiển thị `EmptyState` `"Không tìm thấy bài nào cho “{q}”"`.
25. **Nhánh `429 RATE_LIMITED` — Vượt hạn mức tìm kiếm:** Khi vượt quá 10 lượt/60 giây (Guest) hoặc 20 lượt/60 giây (User/Mod/Admin), `Server` trả `429 application/problem+json` kèm header `Retry-After`.
26. **Chuyển lỗi `RATE_LIMITED` về trang xử lý cục bộ:** `DiscoveryApi` trả `ApiError(429, RATE_LIMITED)` trực tiếp về `SearchPage` mà không nhảy `AppGate`.
27. **Hiển thị trạng thái lỗi kèm nút `"Thử lại"`:** `SearchPage` render `SCR-M06-02--error` thông báo quá nhiều yêu cầu cùng nút `"Thử lại"` để người dùng thử gửi lại sau vài giây.

<!-- sequence-steps:authored:end -->

### 4.3 Biểu đồ tuần tự phía Server (`GET /api/v1/search/posts` có từ khóa)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client (DiscoveryApi)
    participant Ctrl as SearchController
    participant Svc as SearchServiceImpl
    participant Lim as InMemoryRateLimiter
    participant AI as AiService / OpenAiClient
    participant Repo as SearchReadRepository
    participant Rank as SearchRanking
    participant Asm as PostCardAssembler
    participant Sug as EntitySuggestService
    participant DB as PostgreSQL

    C->>Ctrl: GET /api/v1/search/posts?q=...&filters&sort&cursor
    Ctrl->>Ctrl: Lấy viewerIdOrNull(), clientIp, kiểm Guest + following=true (401)
    Ctrl->>Svc: searchPosts(criteria, viewerId, clientIp)
    alt Tải trang tiếp theo (cursor != null)
        Note over Svc: Bỏ qua InMemoryRateLimiter (FR-M06-02.30)
        Svc->>Svc: Giải mã CandidateSliceCursor (orderedIds, offset, capped)
        Svc->>Repo: findVisiblePostsByIds(slice15Ids, viewerId)
        Repo->>DB: SELECT posts JOIN users/groups với VisiblePostSql
        DB-->>Repo: List~PostRow~
        Svc->>Asm: assemble(rows, viewerId)
        Asm-->>Svc: List~PostCardView~ (snippet 150 ký tự, nhãn BANNED, ẩn danh)
        Svc-->>Ctrl: SearchResponse(posts, secondary=null, nextCursor, capped)
        Ctrl-->>C: 200 OK SearchResponse
    else Lượt gửi tìm mới (cursor == null)
        Svc->>Lim: check(key, Guest 10/60s hoặc User 20/60s)
        alt Vượt ngưỡng tần suất tìm kiếm
            Lim-->>Svc: ném BusinessException(RATE_LIMITED, retryAfterSeconds)
            Note over Ctrl: ApiExceptionHandler (@RestControllerAdvice) ánh xạ sang 429 + Retry-After
            Ctrl-->>C: 429 application/problem+json
        else Trong ngưỡng cho phép
            alt Đã đăng nhập và FeatureSwitch(AI_SEARCH) đang bật
                Note over Svc: Gọi đồng bộ trước khi mở DB connection, không ghi ai_decision_logs
                Svc->>AI: embedQuery(normalizedQ) (timeout 5s + 1 retry sau 2s)
                alt Embedding thành công
                    AI-->>Svc: Optional.of(float[1536])
                    Svc->>Repo: searchSemanticCandidates(vec, filters, viewerId, 121)
                    Repo->>DB: SELECT theo cosine embedding + VisiblePostSql + bộ lọc LIMIT 121
                    DB-->>Repo: List~CandidateRow~
                else OpenAI timeout hoặc lỗi sau khi thử lại
                    AI-->>Svc: Optional.empty()
                    Note over Svc: Rơi về full-text cho riêng lượt này, không tắt cờ AI
                    Svc->>Repo: searchFullTextCandidates(words, filters, viewerId, 121)
                    Repo->>DB: SELECT full-text unaccent + VisiblePostSql + bộ lọc LIMIT 121
                    DB-->>Repo: List~CandidateRow~
                end
            else Guest hoặc AI_ENABLED / AI_SEARCH đang tắt
                Svc->>Repo: searchFullTextCandidates(words, filters, viewerId, 121)
                Repo->>DB: SELECT full-text unaccent + VisiblePostSql + bộ lọc LIMIT 121
                DB-->>Repo: List~CandidateRow~
            end
            Svc->>Svc: Xác định capped = (rows.size > 120), cắt còn Top 120
            Svc->>Rank: rank(top120, sort) (0.8*rel + 0.2*eng, HEAVY x0.5 khi RELEVANCE)
            Rank-->>Svc: Danh sách ứng viên đã xếp hạng
            Svc->>Repo: findVisiblePostsByIds(first15Ids, viewerId)
            Repo->>DB: SELECT chi tiết 15 bài đầu
            DB-->>Repo: List~PostRow~
            Svc->>Asm: assemble(first15Rows, viewerId)
            Asm-->>Svc: List~PostCardView~
            Svc->>Sug: findSecondaryResults(normalizedQ, viewerId)
            Sug-->>Svc: SuggestResponse (0..3 mục mỗi loại, không trừ rate-limit gợi ý)
            Svc-->>Ctrl: SearchResponse(posts, secondaryResults, nextCursor, capped)
            Ctrl-->>C: 200 OK SearchResponse
        end
    end
```
![Biểu đồ tuần tự phía Server cho biến thể M06-02 Tìm kiếm theo từ khóa](diagrams/m06-02-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tìm bài viết có từ khóa:** `Client (DiscoveryApi)` gửi `GET /api/v1/search/posts?q=...&filters&sort&cursor` tới `SearchController` (sau khi request đã vượt `RequestGateFilter`).
2. **Trích xuất ngữ cảnh người xem và kiểm tra hợp lệ cơ bản:** `SearchController` lấy `viewerIdOrNull()` từ `CurrentUser`, lấy `clientIp` qua `ClientIpResolver`, đồng thời chặn ngay bằng `401 UNAUTHENTICATED` nếu Guest gửi trực tiếp `following=true` qua API bỏ qua giao diện.
3. **Ủy thác xử lý xuống `SearchServiceImpl`:** `SearchController` đóng gói tham số vào `SearchCriteria` và gọi `SearchServiceImpl.searchPosts(criteria, viewerId, clientIp)`.
4. **Nhánh tải trang tiếp theo (`cursor != null`) — Giải mã con trỏ tập ứng viên:** `SearchServiceImpl` **bỏ qua `InMemoryRateLimiter`** (theo `FR-M06-02.30`) và giải mã `CandidateSliceCursor` chứa danh sách `orderedIds` (đã xếp hạng ở trang 1), vị trí `offset` hiện tại và cờ `capped` nhằm chống trôi trang khi dữ liệu thay đổi đồng thời.
5. **Đọc lại chi tiết 15 bài tiếp theo theo danh sách ID đã chốt:** `SearchServiceImpl` cắt lát tối đa 15 ID từ `offset` và gọi `SearchReadRepository.findVisiblePostsByIds(slice15Ids, viewerId)`.
6. **Truy vấn PostgreSQL kèm kiểm tra lại quyền hiển thị:** `SearchReadRepository` chạy `SELECT` trên `posts` ghép `users` và `groups` kết hợp `VisiblePostSql` để tự động loại những bài vừa bị ẩn, xóa hoặc rút khỏi nhóm kể từ lúc tải trang 1.
7. **Nhận danh sách `PostRow` hợp lệ:** `PostgreSQL` trả về các dòng `PostRow` theo đúng thứ tự xếp hạng đã chốt.
8. **Lắp ráp thẻ bài viết (`PostCardView`):** `SearchServiceImpl` gọi `PostCardAssembler.assemble(rows, viewerId)` để cắt đoạn trích ≤ 150 ký tự không tô sáng, ghép thông tin tác giả/Chủ đề/Tag theo lô, ẩn tác giả bài ẩn danh và gắn cờ `authorBanned` nếu tác giả bị khóa.
9. **Nhận danh sách `PostCardView` đã lắp ráp:** `PostCardAssembler` trả về danh sách `PostCardView` hoàn chỉnh cho trang hiện tại.
10. **Đóng gói `SearchResponse` cho trang kế tiếp:** `SearchServiceImpl` tạo `nextCursor` mới (nếu vẫn còn ID sau lát hiện tại), đặt `secondaryResults = null` (client giữ nguyên khối từ trang 1), giữ nguyên cờ `capped` và trả về `SearchController`.
11. **Phản hồi `200 OK` trang kế tiếp:** `SearchController` trả `200 OK SearchResponse` về cho `Client (DiscoveryApi)`.
12. **Nhánh lượt gửi tìm mới (`cursor == null`) — Kiểm tra hạn mức tần suất tìm kiếm:** `SearchServiceImpl` gọi `InMemoryRateLimiter.check(key, rule)` với ngưỡng `10 lượt/60s` theo IP cho Guest hoặc `20 lượt/60s` theo `userId` cho User/Mod/Admin (không miễn trừ Mod/Admin).
13. **Nhánh vượt ngưỡng tần suất — Ném `BusinessException(RATE_LIMITED)`:** `InMemoryRateLimiter` ném ngoại lệ mang `retryAfterSeconds` thoát khỏi service.
14. **Trả lỗi `429 Too Many Requests`:** `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ ngoại lệ thành `429 application/problem+json` kèm header `Retry-After` trả về `Client`.
15. **Nhánh trong ngưỡng — Đã đăng nhập và `AI_SEARCH` bật — Nhúng vector câu truy vấn đồng bộ:** Trước khi mở kết nối DB chỉ đọc (tránh giữ connection DB khi gọi mạng ngoài), `SearchServiceImpl` kiểm tra `FeatureSwitchService.isAiOn(AI_SEARCH)` và gọi đồng bộ `AiService.embedQuery(normalizedQ)` qua `OpenAiClient` (timeout 5 giây + thử lại tối đa 1 lần sau 2 giây; không lưu từ khóa vào `ai_decision_logs`).
16. **Nhánh Embedding thành công — Nhận vector 1536 chiều:** `AiService` trả về `Optional.of(float[1536])` đại diện ngữ nghĩa của chuỗi truy vấn.
17. **Truy vấn ứng viên theo độ tương đồng vector (Semantic):** `SearchServiceImpl` mở giao dịch chỉ đọc và gọi `SearchReadRepository.searchSemanticCandidates(vec, filters, viewerId, 121)` (lấy 121 dòng để biết có vượt trần 120 hay không).
18. **Thực thi truy vấn cosine trên PostgreSQL:** `SearchReadRepository` chạy `SELECT` tính `relevanceScore = (1 - (p.embedding <=> :queryVec) + 1) / 2` kết hợp `VisiblePostSql`, `FollowingScopeSql.forSearch()` và các bộ lọc (`topicId`, `tag`, `publishedAfter` từ `BusinessTime`), sắp giảm dần và lấy `LIMIT 121`.
19. **Nhận tập `CandidateRow` ngữ nghĩa:** `PostgreSQL` trả về tối đa 121 bản ghi `CandidateRow` kèm điểm `relevanceScore`, số upvote/bình luận và trạng thái hạn chế `HEAVY` của tác giả.
20. **Nhánh OpenAI timeout hoặc lỗi sau khi thử lại — Trả `Optional.empty()`:** `AiService` nuốt lỗi hạ tầng và trả `Optional.empty()` mà không tắt công tắc `AI_SEARCH` hệ thống.
21. **Rơi về truy vấn full-text cho duy nhất lượt này:** `SearchServiceImpl` tách từ bỏ dấu và gọi `SearchReadRepository.searchFullTextCandidates(words, filters, viewerId, 121)`.
22. **Thực thi truy vấn full-text bỏ dấu trên PostgreSQL:** `SearchReadRepository` lọc `VisiblePostSql` và bộ lọc hiện hành, tính `relevanceScore = matchedWords / totalWords` (không dùng `ts_rank` theo `BR-M06-13`), lấy `LIMIT 121`.
23. **Nhận tập `CandidateRow` full-text dự phòng:** `PostgreSQL` trả về tối đa 121 `CandidateRow`.
24. **Nhánh Guest hoặc `AI_ENABLED` / `AI_SEARCH` đang tắt — Truy vấn full-text trực tiếp:** `SearchServiceImpl` bỏ qua hoàn toàn `AiService` và gọi ngay `SearchReadRepository.searchFullTextCandidates(words, filters, viewerId, 121)`.
25. **Thực thi truy vấn full-text bỏ dấu cho Guest / AI tắt:** `SearchReadRepository` chạy truy vấn `SELECT` full-text bỏ dấu trên `PostgreSQL` với `VisiblePostSql` và các bộ lọc, `LIMIT 121`.
26. **Nhận tập `CandidateRow` full-text:** `PostgreSQL` trả về tối đa 121 `CandidateRow`.
27. **Chốt cờ trần 120 ứng viên (`capped`):** `SearchServiceImpl` tính `capped = (rows.size() > 120)` và cắt danh sách ứng viên xuống tối đa 120 bài đầu theo `relevanceScore`.
28. **Chấm điểm tổng hợp và xếp hạng Top 120:** `SearchServiceImpl` gọi `SearchRanking.rank(top120, sort)` áp dụng min-max chuẩn hóa `engagementRaw = 2*ln(1+upvotes) + ln(1+comments)`, tính `finalScore = 0.8*relevance + 0.2*engagement`, giảm âm thầm `×0.5` cho tác giả `HEAVY` khi `sort == RELEVANCE`, rồi sắp xếp theo `RELEVANCE` / `NEWEST` / `TOP`.
29. **Nhận danh sách ứng viên đã xếp hạng:** `SearchRanking` trả về danh sách `CandidateRow` theo thứ tự cuối cùng để phân trang.
30. **Đọc chi tiết 15 bài đầu tiên:** `SearchServiceImpl` lấy tối đa 15 ID đầu và gọi `SearchReadRepository.findVisiblePostsByIds(first15Ids, viewerId)` để nạp đầy đủ nội dung dựng thẻ bài.
31. **Truy vấn PostgreSQL lấy chi tiết 15 bài đầu:** `SearchReadRepository` chạy `SELECT` lấy thông tin chi tiết các bài thuộc trang 1.
32. **Nhận danh sách `PostRow` trang 1:** `PostgreSQL` trả về `List<PostRow>` tối đa 15 bài.
33. **Lắp ráp thẻ bài viết cho trang 1:** `SearchServiceImpl` gọi `PostCardAssembler.assemble(first15Rows, viewerId)` tạo đoạn trích ≤ 150 ký tự không tô sáng, ghép tác giả, Chủ đề, Tag và nhãn tác giả `BANNED`.
34. **Nhận 15 `PostCardView` hoàn chỉnh:** `PostCardAssembler` trả `List<PostCardView>` về `SearchServiceImpl`.
35. **Lấy khối `"Kết quả khác"` (Secondary Results):** `SearchServiceImpl` gọi `EntitySuggestService.findSecondaryResults(normalizedQ, viewerId)` để tìm tối đa 3 User, Tag, Topic, Group khớp từ khóa mà **không** trừ hạn mức gợi ý `suggest:*`.
36. **Nhận `SuggestResponse` kết quả phụ:** `EntitySuggestService` trả về `SuggestResponse` (mỗi loại 0..3 mục, áp dụng đúng điều kiện quyền xem nhóm Private và Tag `ACTIVE`).
37. **Đóng gói `SearchResponse` kèm `CandidateSliceCursor`:** `SearchServiceImpl` mã hóa danh sách ID còn lại vào `nextCursor` (nếu có > 15 ứng viên) và trả `SearchResponse(posts, secondaryResults, nextCursor, capped)` về `SearchController`.
38. **Phản hồi `200 OK` trang 1 về trình duyệt:** `SearchController` trả `200 OK SearchResponse` về cho `Client (DiscoveryApi)` để render toàn bộ trang kết quả tìm kiếm.

<!-- sequence-steps:authored:end -->

---

## 5. Ma trận kiểm chứng kịch bản (`SC-M06-002` & `SC-M06-003` nhánh có từ khóa)

| Mã SC / Quy tắc | Mô tả tình huống | Thành phần xử lý trong thiết kế | Trạng thái phủ |
|---|---|---|---|
| `SC-M06-002` M1, E1–E8 | Tìm ngữ nghĩa đồng bộ khi đã đăng nhập & AI bật; tìm full-text bỏ dấu khi Guest / AI tắt | `SearchServiceImpl.resolveQueryEmbedding`, `FeatureSwitchService.isAiOn(AI_SEARCH)`, `AiService.embedQuery` | Đầy đủ |
| `SC-M06-002` E9 | Gửi ô trống hoặc toàn khoảng trắng khi không bộ lọc | `SearchPage` giữ `SCR-M06-02--idle`, không ghi lịch sử, không gọi API | Đầy đủ |
| `SC-M06-002` E10–E12 | AI chậm/lỗi → thử lại 1 lần sau 2s → rơi về full-text riêng lượt này; không lưu query/log AI | `OpenAiClient.embedding` (5s + 1 retry 2s), `AiService.embedQuery` trả `Optional.empty()` không ghi `ai_decision_logs` | Đầy đủ |
| `SC-M06-002` M2–M3, E13–E16 | Công thức `0,8×rel + 0,2×eng`, giảm `HEAVY ×0,5` âm thầm chỉ khi `RELEVANCE`; không giảm LIGHT/MEDIUM/BANNED; hòa theo tiêu chí | `SearchRanking.rank` + kiểm `probation_ends_at > now` khi đọc `user_warning_statuses` | Đầy đủ |
| `SC-M06-002` E17–E19 | Kết quả phụ tối đa 3/loại, ẩn nhóm rỗng; không có bài vẫn hiện kết quả phụ nếu có; đoạn trích ≤ 150 ký tự không tô sáng | `EntitySuggestService.findSecondaryResults`, `SecondaryResultsCard`, `PostCardAssembler.buildSnippet` | Đầy đủ |
| `SC-M06-002` M4, E20–E24 | Cuộn tải thêm 15 bài/lượt không tốn hạn mức; tối đa 120 bài rồi hiện `end-cap`; bài bị ẩn/xóa giữa phiên cuộn tự loại | `Cursors.encodeCandidateSlice`, bỏ qua `InMemoryRateLimiter` khi `cursor != null`, đọc lại qua `VisiblePostSql`, `FeedList` | Đầy đủ |
| `SC-M06-002` E25–E26 | Quá 10/60s Guest hoặc 20/60s User/Mod/Admin → `429` + `SCR-M06-02--error` có nút `"Thử lại"` | `InMemoryRateLimiter` (`SEARCH_GUEST`, `SEARCH_USER`), `ApiExceptionHandler` | Đầy đủ |
| `SC-M06-002` E27–E28, `SC-M06-003` E24 | Guest thấy `"Tìm kiếm thông minh"` (kể cả khi AI tắt) và `"Chỉ nội dung đang theo dõi"`; bấm mở `GuestLoginPromptPopover`, giữ OFF & giữ kết quả | `SearchPage`, `SearchFilterPanel`, `GuestLoginPromptPopover` | Đầy đủ |
| `SC-M06-002` E29–E31 | Loại bài nháp/ẩn/xóa/nhóm ẩn/nhóm xóa/tác giả `DEACTIVATED`–`DELETED`; giữ tác giả `BANNED` kèm nhãn; Mod/Admin không có ngoại lệ xem nhóm Private | `VisiblePostSql.predicate()`, `PostCardAssembler` (`authorBanned`) | Đầy đủ |
| `SC-M06-003` M1–M2, E1–E14, E20–E23 | Lọc Topic, Tag, Thời gian (lịch giờ VN), Following (giữ nhóm Private của thành viên, bài ẩn danh chỉ giữ nếu thuộc Topic theo dõi), đổi sort `Liên quan`/`Mới nhất`/`Nhiều upvote nhất` trên Top 120, nút `"Xóa bộ lọc"` giữ nguyên `q` | `BusinessTime`, `FollowingScopeSql.forSearch()`, `SearchFilterPanel`, `SearchRanking` | Đầy đủ |
