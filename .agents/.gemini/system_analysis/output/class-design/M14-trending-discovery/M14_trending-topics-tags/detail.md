<!-- [Vietnamese Doc] Chi tiết thực thi cho biến thể M14_trending-topics-tags — Xem Chủ đề & Tag thịnh hành. -->

# M14 — Xem Chủ đề & Tag thịnh hành (`M14_trending-topics-tags`): chi tiết thực thi

- **Biến thể đã chốt:** `M14_trending-topics-tags` (`UC-M14-002`, `SC-M14-002`).
- **Tác nhân:** Guest (`ACT-001`), User (`ACT-002`), Mod (`ACT-008`), Admin (`ACT-007`).
- **Kích hoạt:** Đang ở tab `Thịnh hành` của `SCR-M14-01`, chọn mục con `Chủ đề` (`/?sub=topic`) hoặc `Tag` (`/?sub=tag`), cuộn tải tiếp, hoặc bấm một dòng để chuyển sang duyệt bài theo Chủ đề/Tag (`SCR-M06-02`).
- **Tiền điều kiện:** Hệ thống không ở chế độ bảo trì (hoặc người xem là `ADMIN`); nếu đã đăng nhập thì phiên `sid` hợp lệ và tài khoản qua `AccountGate`. Nếu chưa có lần tính đầu tiên hoặc không có mục nào đạt `score > 0`, trả danh sách rỗng hợp lệ (`GAP-SC-M14-001`).
- **Kết quả nghiệp vụ:** Hiển thị mọi Chủ đề chưa bị xóa (`topics.deleted_at IS NULL`) hoặc Tag đang hoạt động (`tags.status = 'ACTIVE'`) có `score > 0`, xếp đúng thứ tự M05 (`score DESC`, `newPostCount DESC`, `name ASC`, `id ASC`), gắn thứ hạng `1, 2, 3…` dẫn xuất lúc đọc (`DD-M05-01`), tối đa 20 mục/lần tải và dừng khi hết.
- **Liên kết:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1 Truy vết nhánh kịch bản sang yêu cầu và thao tác

| Nhánh `SC-M14-002` | Yêu cầu nguồn | Thao tác & cơ chế thiết kế |
|---|---|---|
| `M1`–`M2` (chọn Trending Topic, 20 mục đầu `T01`–`T20`) | `FR-M14-02.01/.02/.06/.07/.10/.11/.12`, `BR-M14-19/24`, `FR-M05-05.07/.09/.14`, `BR-M05-29/30/31` | `A00c` + `A06`: `TrendingTabs` chuyển `sub='topic'`, gọi `GET /api/v1/trending/topics`; `TrendingServiceImpl.topics(null)` lấy snapshot mới nhất từ `TrendingSnapshotCache`, lọc `topics.deleted_at IS NULL` & `score > 0`, gán `rank = 1..20`, trả `T01`–`T20` và `nextCursor` (kèm `lastDisplayedRank = 20`). |
| `M3`–`M4` (cuộn tải tiếp sau `T20`, nhận `T21`–`T23` và dừng) | `FR-M14-02.10/.11`, `FR-M14-07.01/.02/.03`, `BR-M14-16/19/24` | `A07`: `TrendingTaxonomyList` gọi `fetchNextPage()` gửi `cursor`; `TrendingServiceImpl.topics(cursor)` tra đúng snapshot `computedAt` đã ghim, lọc sống phần sau `T20`, gán `rank = 21..23`, trả `T21`–`T23` với `nextCursor = null` → dừng tải thêm. |
| `E1` (chọn Trending Tag, 20 mục đầu `TG01`–`TG20`, cuộn nhận `TG21`–`TG23`) | `FR-M14-02.01/.06/.10`, `BR-M14-24`, `BR-M05-26/31` | `A00c` + `A08`: `GET /api/v1/trending/tags?cursor=`; `TrendingServiceImpl.tags(cursor)` lọc `tags.status = 'ACTIVE'` & `score > 0`, gán `rank` tuần tự; UI render `TrendingRow` với `kind="tag"` (tiền tố `#` theo `DD-UI-49`). |
| `E2`, `E4` (danh mục có mục điểm `0` `T00`/`TG00` hoặc Tag vô hiệu hóa `TG-DISABLED`) | `FR-M05-05.07/.10/.14`, `BR-M05-26`, `DB-M05` §5.1 | `TrendingJob` không ghi mục `score <= 0` hoặc `DISABLED`; khi đọc, `TrendingReadRepository.findActiveTopicIds` / `findActiveTagIds` vẫn lọc sống `deleted_at IS NULL` và `status = 'ACTIVE'` nên `TG-DISABLED` mất khỏi kết quả ngay cả khi bị vô hiệu hóa giữa chu kỳ, hạng các mục sau tự dồn liền mạch không bị nhảy số. |
| `E3` (bộ hòa điểm `D-TIE`: Ngữ văn 12/0, Tin học 10/2, Hướng nghiệp 10/1, Toán học 10/1) | `FR-M05-05.09`, `BR-M05-31` | So sánh khóa `(score DESC, newPostCount DESC, name ASC [Vietnamese/Unicode], id ASC)` trả đúng thứ tự: `1. Ngữ văn` → `2. Tin học` → `3. Hướng nghiệp` → `4. Toán học`, `nextCursor = null`. |
| `E5`, `E6`, `E7` (User An, Mod Minh, Admin Hòa) | `FR-M14-01.08`, `FR-M14-02.06`, `BR-M14-03/24` | Cùng đường đọc `GET /api/v1/trending/{topics\|tags}`, có xác thực JWT qua `RequestGateFilter` + `AccountGate`, trả bảng xếp hạng chung giống hệt Guest. |

### 1.2 Sơ đồ lớp thiết kế

#### Client (tái sử dụng từ `M14_common`)

Chi tiết định nghĩa Client xem tại [M14-00 §5](../M14_common/detail.md#5-sơ-đồ-lớp-client-dùng-chung) và [Phân tích & thiết kế tĩnh §2.2](analysis-design.md#22-các-lớp-client-cụ-thể-và-thuộc-tính).

![Biểu đồ lớp Client dùng chung — SCR-M14-01 Tab Thịnh hành](../M14_common/diagrams/common-client-classes.svg)

#### Backend hợp nhất (`M14_trending-topics-tags`)

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -featureSwitchService: FeatureSwitchService
        -accountGate: AccountGate
        +doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) void
    }
    class AccountGate {
        <<interface common.service>>
        +check(userId: long, sessionId: long, path: String) GateResult
    }
    class TrendingController {
        <<discovery.controller>>
        -trendingService: TrendingService
        +topics(cursor: String) ResponseEntity~CursorPage~TrendingTopicView~~
        +tags(cursor: String) ResponseEntity~CursorPage~TrendingTagView~~
    }
    class TrendingService {
        <<interface discovery.service>>
        +topics(cursor: String) CursorPage~TrendingTopicView~
        +tags(cursor: String) CursorPage~TrendingTagView~
    }
    class TrendingServiceImpl {
        <<discovery.service.impl>>
        -snapshotCache: TrendingSnapshotCache
        -readRepository: TrendingReadRepository
        +topics(cursor: String) CursorPage~TrendingTopicView~
        +tags(cursor: String) CursorPage~TrendingTagView~
        -paginateTaxonomy(snapshot: TaxonomySnapshot, decoded: TaxonomyTrendingCursor, activeFilter: Function) CursorPage~TaxonomyRankRow~
    }
    class TrendingSnapshotCache {
        <<discovery.service proposed>>
        -topicRuns: ConcurrentHashMap~Instant, TopicTrendingSnapshot~
        -tagRuns: ConcurrentHashMap~Instant, TagTrendingSnapshot~
        +MAX_RETAINED_RUNS: int
        +latestTopicSnapshot() Optional~TopicTrendingSnapshot~
        +findTopicSnapshot(computedAt: Instant) Optional~TopicTrendingSnapshot~
        +seedTopicSnapshotIfAbsent(snapshot: TopicTrendingSnapshot) TopicTrendingSnapshot
        +latestTagSnapshot() Optional~TagTrendingSnapshot~
        +findTagSnapshot(computedAt: Instant) Optional~TagTrendingSnapshot~
        +seedTagSnapshotIfAbsent(snapshot: TagTrendingSnapshot) TagTrendingSnapshot
    }
    class TopicTrendingSnapshot {
        <<record>>
        +computedAt: Instant
        +entries: List~TaxonomyRankEntry~
    }
    class TagTrendingSnapshot {
        <<record>>
        +computedAt: Instant
        +entries: List~TaxonomyRankEntry~
    }
    class TaxonomyRankEntry {
        <<record>>
        +entityId: long
        +name: String
        +score: int
        +newPostCount: int
    }
    class TrendingReadRepository {
        <<discovery.repository JdbcClient>>
        -jdbc: JdbcClient
        +loadLatestTopicSnapshot() Optional~TopicTrendingSnapshot~
        +loadLatestTagSnapshot() Optional~TagTrendingSnapshot~
        +findActiveTopicIds(candidateIds: List~Long~) Set~Long~
        +findActiveTagIds(candidateIds: List~Long~) Set~Long~
    }
    class Cursors {
        <<common>>
        +encodeTaxonomyTrending(computedAt: Instant, score: int, newPostCount: int, name: String, entityId: long, lastRank: int) String
        +decodeTaxonomyTrending(cursor: String) TaxonomyTrendingCursor
    }
    class TopicTrendingStat {
        <<discovery.entity>>
        +topicId: Long
        +score: int
        +newPostCount: int
        +computedAt: Instant
    }
    class TagTrendingStat {
        <<discovery.entity>>
        +tagId: Long
        +score: int
        +newPostCount: int
        +computedAt: Instant
    }
    class Topic {
        <<topic.entity read-only>>
        +id: Long
        +name: String
        +deletedAt: Instant
    }
    class Tag {
        <<topic.entity read-only>>
        +id: Long
        +name: String
        +status: TagStatus
    }
    class TrendingTopicView {
        <<record dto>>
        +id: long
        +name: String
        +rank: int
        +score: int
        +newPostCount: int
    }
    class TrendingTagView {
        <<record dto>>
        +id: long
        +name: String
        +rank: int
        +score: int
        +newPostCount: int
    }

    RequestGateFilter --> AccountGate : checks authenticated principal
    RequestGateFilter ..> TrendingController : passes request
    TrendingController --> TrendingService : invokes
    TrendingService <|.. TrendingServiceImpl : implements
    TrendingServiceImpl --> TrendingSnapshotCache : reads pinned snapshot
    TrendingServiceImpl --> TrendingReadRepository : filters active catalog items
    TrendingServiceImpl ..> Cursors : encodes and decodes cursor
    TrendingServiceImpl ..> TrendingTopicView : builds topic items
    TrendingServiceImpl ..> TrendingTagView : builds tag items
    TrendingSnapshotCache "1" o-- "0..3" TopicTrendingSnapshot : retains last 3 runs
    TrendingSnapshotCache "1" o-- "0..3" TagTrendingSnapshot : retains last 3 runs
    TopicTrendingSnapshot "1" *-- "0..*" TaxonomyRankEntry : ordered entries
    TagTrendingSnapshot "1" *-- "0..*" TaxonomyRankEntry : ordered entries
    TrendingReadRepository ..> TopicTrendingStat : reads on cold start
    TrendingReadRepository ..> TagTrendingStat : reads on cold start
    TrendingReadRepository ..> Topic : checks deletedAt is null
    TrendingReadRepository ..> Tag : checks status is ACTIVE
```

![Biểu đồ lớp thiết kế Backend hợp nhất — M14 Xem Chủ đề và Tag thịnh hành](diagrams/server-classes.svg)

### 1.3 Hợp đồng HTTP, JSON và lỗi (RFC 9457)

**Request Chủ đề thịnh hành:**

```http
GET /api/v1/trending/topics?cursor=eyJjIjoxNzkyNDg2ODAwMDAwLCJzIjo0LCJuIjoxLCJubSI6IkNo4bunIMSR4buB(#)IiwiZWkiOjIwLCJyIjoyMH0
Accept: application/json
Authorization: Bearer <accessToken>   # tùy chọn; Guest không gửi
```

**Response `200 OK` (Chủ đề — minh họa bộ hòa điểm `D-TIE`):**

```json
{
  "items": [
    { "id": 4, "name": "Ngữ văn", "rank": 1, "score": 12, "newPostCount": 0 },
    { "id": 6, "name": "Tin học", "rank": 2, "score": 10, "newPostCount": 2 },
    { "id": 9, "name": "Hướng nghiệp", "rank": 3, "score": 10, "newPostCount": 1 },
    { "id": 1, "name": "Toán học", "rank": 4, "score": 10, "newPostCount": 1 }
  ],
  "nextCursor": null
}
```

**Request Tag thịnh hành:**

```http
GET /api/v1/trending/tags
Accept: application/json
```

**Response `200 OK` (Tag — `name` không chứa tiền tố `#`, FE tự thêm `#` trong `TrendingRow` theo `DD-UI-49`):**

```json
{
  "items": [
    { "id": 101, "name": "toán12", "rank": 1, "score": 84, "newPostCount": 12 },
    { "id": 102, "name": "hình_học", "rank": 2, "score": 61, "newPostCount": 9 }
  ],
  "nextCursor": "eyJjIjoxNzkyNDg2ODAwMDAwLCJzIjo2MSwibiI6OSwibm0iOiJo4buaW5oX2jhu41jIiwiZWkiOjEwMiwiciI6Mn0"
}
```

> **Ví dụ lỗi RFC 9457 (`409 CONFLICT` khi snapshot quá 3 lượt tính và `400 VALIDATION_FAILED` khi con trỏ hỏng):** dùng cùng cấu trúc chuẩn đã mô tả tại [M14_trending-posts/detail.md §1.3](../M14_trending-posts/detail.md#13-hợp-đồng-http-json-và-lỗi-rfc-9457) với `instance = "/api/v1/trending/topics"` hoặc `"/api/v1/trending/tags"`.

## 2. Thực thi theo thứ tự lời gọi

Toàn bộ biến thể `M14_trending-topics-tags` là luồng **chỉ đọc** (không ghi DB, không phát sinh rollback ghi). Giao dịch trên `TrendingServiceImpl.topics` và `TrendingServiceImpl.tags` dùng `@Transactional(readOnly = true)`. Ca lỗi cụ thể được minh họa ở bước 12–13 (`409 CONFLICT` do snapshot quá 3 lần tính và `400 VALIDATION_FAILED` do con trỏ hỏng).

| Thứ tự & chủ thể | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường & phạm vi giao dịch | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 · `HomeFeedPage` & `TrendingTabs` | Người xem chọn mục con `Chủ đề` (`/?sub=topic`) hoặc `Tag` (`/?sub=tag`). | **Không** tăng `trendingSessionNonce` và không xóa cache mục con `Bài viết` (`SC-M14-001 E3`). | Mount `TrendingTaxonomyList(kind = 'topic' \| 'tag')`. |
| 2 · `useTrendingTopics` / `useTrendingTags` | `discoveryApi.getTrendingTopics(cursor, signal)` hoặc `getTrendingTags(cursor, signal)`. | `staleTime: Infinity`, `refetchOnWindowFocus: false`, query key `['discovery', 'trending', kind, sessionNonce]`. | Gọi `apiFetch('/trending/topics' \| '/trending/tags', { query: { cursor }, signal })`. |
| 3 · `apiFetch` (`shared/api.ts`) | Gửi `GET /api/v1/trending/{topics\|tags}?cursor=...` (gắn `Authorization: Bearer` nếu có). | Gặp `401 TOKEN_EXPIRED` → gọi `refreshOnce()` một lần rồi thử lại request. | Chuyển request tới `RequestGateFilter`. |
| 4 · `RequestGateFilter` | Kiểm `MAINTENANCE_MODE`; nếu có JWT gọi `AccountGate.check(uid, sid, path)`. | Bảo trì (`≠ ADMIN`) → `503 MAINTENANCE`; tài khoản/phiên lỗi → `401`/`403`; không kiểm cờ Group/Gamification (`BR-M14-22`). | Chuyển tiếp vào `TrendingController.topics(cursor)` hoặc `tags(cursor)`. |
| 5 · `TrendingController` | Gọi `trendingService.topics(cursor)` hoặc `trendingService.tags(cursor)`. | Proxy mở `@Transactional(readOnly = true)`. | Ủy quyền xử lý cho `TrendingServiceImpl`. |
| 6 · `TrendingServiceImpl` (khi `cursor == null`) | Lấy `snapshotCache.latestTopicSnapshot()` / `latestTagSnapshot()`. | Nếu cache rỗng (cold start): gọi `readRepository.loadLatestTopicSnapshot()` / `loadLatestTagSnapshot()` (SQL `JOIN topics/tags`, chỉ lấy `score > 0` và `deleted_at IS NULL` / `status = 'ACTIVE'`, `ORDER BY score DESC, new_post_count DESC, name COLLATE "vi-VN-x-icu" ASC, id ASC`), rồi `seed*SnapshotIfAbsent`. Nếu rỗng (`GAP-SC-M14-001`) → trả `CursorPage.last([])`. | Có snapshot hiện hành `(computedAt, entries)` và `baseRank = 0`. |
| 7 · `TrendingServiceImpl` (khi `cursor != null`) | `Cursors.decodeTaxonomyTrending(cursor)` → `TaxonomyTrendingCursor(computedAt, score, newPostCount, name, entityId, lastDisplayedRank)`. | Nếu giải mã thất bại → ném `BusinessException(VALIDATION_FAILED)` (**Ca lỗi 1**: `400`). Tra `snapshotCache.findTopicSnapshot(computedAt)` / `findTagSnapshot(computedAt)`. Nếu không còn trong 3 lượt gần nhất → ném `BusinessException(CONFLICT)` (**Ca lỗi 2**: `409`). | Có đúng snapshot đã ghim, vị trí bắt đầu sau khóa con trỏ, và `baseRank = decoded.lastDisplayedRank`. |
| 8 · `TrendingServiceImpl` & `TrendingReadRepository` | Lấy lô ứng viên sau vị trí con trỏ trong `snapshot.entries()` (lô 40 ID, mở rộng nếu bị lọc bớt) và gọi `readRepository.findActiveTopicIds(candidateIds)` (`WHERE deleted_at IS NULL`) hoặc `findActiveTagIds(candidateIds)` (`WHERE status = 'ACTIVE'`). | Chỉ giữ các `TaxonomyRankEntry` có `score > 0` và `entityId` thuộc tập ID đang hoạt động. Lặp mở rộng lô nếu chưa gom đủ `21` mục hợp lệ mà snapshot vẫn còn phần sau. | Danh sách `eligible` (0..21 mục hợp lệ, bảo toàn đúng thứ tự M05). |
| 9 · `TrendingServiceImpl` | Xác định `hasMore = eligible.size() > 20`; lấy tối đa 20 mục đầu `pageEntries`. Gán `rank = baseRank + i + 1` cho từng mục (`i = 0..pageEntries.size()-1`). | Ánh xạ sang `TrendingTopicView(id, name, rank, score, newPostCount)` hoặc `TrendingTagView(...)`. Nếu `hasMore`, mã hóa `nextCursor = Cursors.encodeTaxonomyTrending(computedAt, last.score, last.newPostCount, last.name, last.entityId, baseRank + pageEntries.size())`; ngược lại `nextCursor = null`. | Kết thúc `@Transactional(readOnly = true)`; trả `CursorPage` (`200 OK`). |
| 10 · `TrendingTaxonomyList` | Render `<List ordered>` và các `<TrendingRow rank kind name href points />`. | Khi `nextCursor === null` (`M4`, `E1.4`, `E3.1`), đặt `hasNextPage = false` và ngừng quan sát cuộn. | Người xem thấy danh sách Chủ đề hoặc Tag có hạng liền mạch và điểm hoạt động 7 ngày. |
| 11 · `TrendingRow` (bấm dòng — `A09`) | Người xem bấm một dòng Chủ đề hoặc Tag. | Liên kết `<a href="/search?topic={id}">` hoặc `<a href="/search?tag={name}">` (không có `#`). | React Router điều hướng sang `SCR-M06-02` (`SearchPage`) với bộ lọc đã chọn. |
| 12 · **Ca lỗi cụ thể (`409 CONFLICT` khi cuộn)** | Người xem cuộn tải tiếp sau hơn 3 lượt tính → `TrendingServiceImpl` ném `BusinessException(CONFLICT)` ở bước 7. | Không ghi DB; `ApiExceptionHandler` trả `409 application/problem+json`. | `TrendingTaxonomyList` giữ nguyên 20 mục đã tải, hiện `InlineAlert` + nút `"Tải danh sách mới"` ở chân danh sách; bấm nút tăng `trendingSessionNonce` và tải lại trang 1 mới nhất. |
| 13 · **Ca lỗi cụ thể (`400 VALIDATION_FAILED` / lỗi mạng)** | Cursor bị sửa hỏng (`400`) hoặc lỗi mạng/5xx khi tải trang đầu. | Không ghi DB; `ApiExceptionHandler` trả `400` với `errors: [{ field: "cursor", ... }]`. | Trang đầu hiện `EmptyState` `"Chưa tải được danh sách thịnh hành"` + nút `"Thử lại"`; trang sau giữ các mục đã có và hiện nút thử lại ở chân danh sách. |

## 3. Sơ đồ tuần tự chi tiết

### 3.1 Phía Client (`SCR-M14-01` — Chủ đề & Tag thịnh hành)

```mermaid
sequenceDiagram
    autonumber
    actor Viewer as Người xem (Guest/User/Mod/Admin)
    participant Page as HomeFeedPage
    participant SubTabs as TrendingTabs
    participant TaxList as TrendingTaxonomyList
    participant Hook as useTrendingTopics/Tags
    participant Api as discoveryApi
    participant Fetch as apiFetch (shared/api)
    participant Auth as shared/auth
    participant Server as Backend API

    Viewer->>SubTabs: Chọn mục con "Chủ đề" (hoặc "Tag")
    SubTabs->>Page: onSubTabChange("topic" | "tag")
    Page->>Page: Cập nhật URL ?sub=topic|tag (giữ nguyên trendingSessionNonce)
    Page->>TaxList: Mount TrendingTaxonomyList(kind, sessionNonce)
    TaxList->>Hook: useTrendingTopics(sessionNonce) / useTrendingTags(sessionNonce)
    Hook->>Api: getTrendingTopics(undefined, signal) / getTrendingTags(undefined, signal)
    Api->>Fetch: apiFetch("/trending/topics" | "/trending/tags", { signal })
    Fetch->>Auth: getToken()
    Auth-->>Fetch: accessToken hoặc null
    Fetch->>Server: GET /api/v1/trending/{topics|tags} (optional Bearer)

    alt 401 TOKEN_EXPIRED
        Server-->>Fetch: 401 ProblemDetail (code=TOKEN_EXPIRED)
        Fetch->>Auth: refreshOnce()
        Auth-->>Fetch: true (token mới)
        Fetch->>Server: Gửi lại GET /api/v1/trending/{topics|tags}
    end

    alt 200 OK (T01..T20 hoặc TG01..TG20)
        Server-->>Fetch: 200 CursorPage<TrendingTopicView | TrendingTagView> (items, nextCursor)
        Fetch-->>Api: CursorPage
        Api-->>Hook: Lưu vào cache ['discovery','trending',kind,sessionNonce]
        Hook-->>TaxList: items (20 mục), hasNextPage = (nextCursor != null)
        TaxList-->>Viewer: Hiển thị <List ordered> + 20 <TrendingRow rank kind name href points />
    else 200 OK danh sách rỗng (GAP-SC-M14-001)
        Server-->>Fetch: 200 { items: [], nextCursor: null }
        Fetch-->>Hook: Trang rỗng
        Hook-->>TaxList: items = [], hasNextPage = false
        TaxList-->>Viewer: Hiển thị EmptyState trung tính (không CTA)
    else 503 MAINTENANCE hoặc 403 Gate
        Server-->>Fetch: 503 / 403 ProblemDetail
        Fetch-->>TaxList: onGlobalError → AppGate chuyển SCR-SHARED-03 / /banned / SCR-M01-10
    else Lỗi mạng hoặc 5xx
        Server-->>Fetch: NETWORK_ERROR / 500
        Fetch-->>Hook: throws ApiError
        Hook-->>TaxList: isError = true
        TaxList-->>Viewer: Hiển thị EmptyState lỗi + nút "Thử lại"
    end

    Viewer->>TaxList: Cuộn tới cuối 20 mục đầu (M3 / E1.3)
    TaxList->>Hook: fetchNextPage()
    Hook->>Api: getTrendingTopics(nextCursor, signal) / getTrendingTags(nextCursor, signal)
    Api->>Fetch: apiFetch("/trending/{topics|tags}", { query: { cursor }, signal })
    Fetch->>Server: GET /api/v1/trending/{topics|tags}?cursor=...

    alt 200 OK (T21..T23 hoặc TG21..TG23, nextCursor = null)
        Server-->>Fetch: 200 CursorPage (3 mục cuối, rank 21..23, nextCursor = null)
        Fetch-->>Hook: Nối trang 2, đặt hasNextPage = false
        Hook-->>TaxList: items (23 mục), hasNextPage = false
        TaxList-->>Viewer: Hiển thị tiếp 3 TrendingRow cuối và dừng tải thêm
    else 409 CONFLICT (snapshot cũ quá 3 lần tính)
        Server-->>Fetch: 409 ProblemDetail (code=CONFLICT)
        Fetch-->>Hook: throws ApiError(409, "CONFLICT")
        Hook-->>TaxList: isFetchNextPageError = true
        TaxList-->>Viewer: Giữ 20 mục cũ, hiện InlineAlert + nút "Tải danh sách mới"
    end

    opt Người xem bấm một dòng Chủ đề hoặc Tag (A09)
        Viewer->>TaxList: Click TrendingRow (href="/search?topic={id}" hoặc "/search?tag={name}")
        TaxList-->>Viewer: Điều hướng sang SCR-M06-02 (SearchPage)
    end
```

![Sơ đồ tuần tự chi tiết phía Client — M14 Xem Chủ đề và Tag thịnh hành](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem (Guest/User/Mod/Admin)` → `TrendingTabs` — `Chọn mục con "Chủ đề" (hoặc "Tag")`
2. `TrendingTabs` → `HomeFeedPage` — `onSubTabChange("topic" | "tag")`
3. `HomeFeedPage` → `HomeFeedPage` — `Cập nhật URL ?sub=topic|tag (giữ nguyên trendingSessionNonce)`
4. `HomeFeedPage` → `TrendingTaxonomyList` — `Mount TrendingTaxonomyList(kind, sessionNonce)`
5. `TrendingTaxonomyList` → `useTrendingTopics/Tags` — `useTrendingTopics(sessionNonce) / useTrendingTags(sessionNonce)`
6. `useTrendingTopics/Tags` → `discoveryApi` — `getTrendingTopics(undefined, signal) / getTrendingTags(undefined, signal)`
7. `discoveryApi` → `apiFetch (shared/api)` — `apiFetch("/trending/topics" | "/trending/tags", { signal })`
8. `apiFetch (shared/api)` → `shared/auth` — `getToken()`
9. `shared/auth` → `apiFetch (shared/api)` — `accessToken hoặc null`
10. `apiFetch (shared/api)` → `Backend API` — `GET /api/v1/trending/{topics|tags} (optional Bearer)`
11. `Backend API` → `apiFetch (shared/api)` — `401 ProblemDetail (code=TOKEN_EXPIRED)` · Nhánh `401 TOKEN_EXPIRED`
12. `apiFetch (shared/api)` → `shared/auth` — `refreshOnce()`
13. `shared/auth` → `apiFetch (shared/api)` — `true (token mới)`
14. `apiFetch (shared/api)` → `Backend API` — `Gửi lại GET /api/v1/trending/{topics|tags}`
15. `Backend API` → `apiFetch (shared/api)` — `200 CursorPage<TrendingTopicView | TrendingTagView> (items, nextCursor)` · Nhánh `200 OK (T01..T20 hoặc TG01..TG20)`
16. `apiFetch (shared/api)` → `discoveryApi` — `CursorPage`
17. `discoveryApi` → `useTrendingTopics/Tags` — `Lưu vào cache ['discovery','trending',kind,sessionNonce]`
18. `useTrendingTopics/Tags` → `TrendingTaxonomyList` — `items (20 mục), hasNextPage = (nextCursor != null)`
19. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị <List ordered> + 20 <TrendingRow rank kind name href points />`
20. `Backend API` → `apiFetch (shared/api)` — `200 { items: [], nextCursor: null }` · Nhánh `200 OK danh sách rỗng (GAP-SC-M14-001)`
21. `apiFetch (shared/api)` → `useTrendingTopics/Tags` — `Trang rỗng`
22. `useTrendingTopics/Tags` → `TrendingTaxonomyList` — `items = [], hasNextPage = false`
23. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị EmptyState trung tính (không CTA)`
24. `Backend API` → `apiFetch (shared/api)` — `503 / 403 ProblemDetail` · Nhánh `503 MAINTENANCE hoặc 403 Gate`
25. `apiFetch (shared/api)` → `TrendingTaxonomyList` — `onGlobalError → AppGate chuyển SCR-SHARED-03 / /banned / SCR-M01-10`
26. `Backend API` → `apiFetch (shared/api)` — `NETWORK_ERROR / 500` · Nhánh `Lỗi mạng hoặc 5xx`
27. `apiFetch (shared/api)` → `useTrendingTopics/Tags` — `throws ApiError`
28. `useTrendingTopics/Tags` → `TrendingTaxonomyList` — `isError = true`
29. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị EmptyState lỗi + nút "Thử lại"`
30. `Người xem (Guest/User/Mod/Admin)` → `TrendingTaxonomyList` — `Cuộn tới cuối 20 mục đầu (M3 / E1.3)`
31. `TrendingTaxonomyList` → `useTrendingTopics/Tags` — `fetchNextPage()`
32. `useTrendingTopics/Tags` → `discoveryApi` — `getTrendingTopics(nextCursor, signal) / getTrendingTags(nextCursor, signal)`
33. `discoveryApi` → `apiFetch (shared/api)` — `apiFetch("/trending/{topics|tags}", { query: { cursor }, signal })`
34. `apiFetch (shared/api)` → `Backend API` — `GET /api/v1/trending/{topics|tags}?cursor=...`
35. `Backend API` → `apiFetch (shared/api)` — `200 CursorPage (3 mục cuối, rank 21..23, nextCursor = null)` · Nhánh `200 OK (T21..T23 hoặc TG21..TG23, nextCursor = null)`
36. `apiFetch (shared/api)` → `useTrendingTopics/Tags` — `Nối trang 2, đặt hasNextPage = false`
37. `useTrendingTopics/Tags` → `TrendingTaxonomyList` — `items (23 mục), hasNextPage = false`
38. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị tiếp 3 TrendingRow cuối và dừng tải thêm`
39. `Backend API` → `apiFetch (shared/api)` — `409 ProblemDetail (code=CONFLICT)` · Nhánh `409 CONFLICT (snapshot cũ quá 3 lần tính)`
40. `apiFetch (shared/api)` → `useTrendingTopics/Tags` — `throws ApiError(409, "CONFLICT")`
41. `useTrendingTopics/Tags` → `TrendingTaxonomyList` — `isFetchNextPageError = true`
42. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Giữ 20 mục cũ, hiện InlineAlert + nút "Tải danh sách mới"`
43. `Người xem (Guest/User/Mod/Admin)` → `TrendingTaxonomyList` — `Click TrendingRow (href="/search?topic={id}" hoặc "/search?tag={name}")` · Nhánh `Người xem bấm một dòng Chủ đề hoặc Tag (A09)`
44. `TrendingTaxonomyList` → `Người xem (Guest/User/Mod/Admin)` — `Điều hướng sang SCR-M06-02 (SearchPage)`

<!-- sequence-steps:end -->

### 3.2 Phía Server (`TrendingController` → `TrendingServiceImpl` → `TrendingReadRepository`)

```mermaid
sequenceDiagram
    autonumber
    participant Client as SPA Client (apiFetch)
    participant Filter as RequestGateFilter
    participant Ctrl as TrendingController
    participant Svc as TrendingServiceImpl
    participant Cursors as Cursors
    participant Cache as TrendingSnapshotCache
    participant Repo as TrendingReadRepository
    participant DB as PostgreSQL
    participant Handler as ApiExceptionHandler

    Client->>Filter: GET /api/v1/trending/{topics|tags}?cursor=...
    Note over Filter: Thực thi cổng chung M14-00 §6 (MAINTENANCE_MODE + AccountGate khi có JWT,<br/>không kiểm GROUP_ENABLED hay GAMIFICATION_ENABLED)
    Filter->>Ctrl: topics(cursor) hoặc tags(cursor)
    Ctrl->>Svc: trendingService.topics(cursor) / tags(cursor)
    Note over Svc: Mở giao dịch @Transactional(readOnly = true)

    alt cursor == null (trang đầu — M2 / E1.2 / E3.1)
        Svc->>Cache: latestTopicSnapshot() / latestTagSnapshot()
        alt Cache đã có snapshot mới nhất
            Cache-->>Svc: Optional.of(snapshot)
        else Cache rỗng (server vừa khởi động)
            Cache-->>Svc: Optional.empty()
            Svc->>Repo: loadLatestTopicSnapshot() / loadLatestTagSnapshot()
            Repo->>DB: SELECT stats JOIN topics/tags WHERE score > 0 AND active ORDER BY score DESC, new_post_count DESC, name ASC, id ASC
            DB-->>Repo: Rows đã xếp sẵn
            Repo-->>Svc: Optional<Snapshot>
            opt Có dữ liệu trong DB
                Svc->>Cache: seedTopicSnapshotIfAbsent(snapshot) / seedTagSnapshotIfAbsent(snapshot)
                Cache-->>Svc: snapshot
            end
        end
        opt Không có snapshot nào (bảng rỗng)
            Svc-->>Ctrl: CursorPage.last(List.of())
            Ctrl-->>Client: 200 OK { items: [], nextCursor: null }
        end
        Note over Svc: startIndex = 0, baseRank = 0
    else cursor != null (cuộn tải tiếp — M4 / E1.4)
        Svc->>Cursors: decodeTaxonomyTrending(cursor)
        alt Cursor sai định dạng
            Cursors--xSvc: BusinessException(VALIDATION_FAILED)
            Svc--xHandler: Ném BusinessException(VALIDATION_FAILED)
            Handler-->>Client: 400 application/problem+json (code=VALIDATION_FAILED)
        else Cursor hợp lệ
            Cursors-->>Svc: TaxonomyTrendingCursor(computedAt, score, newPostCount, name, entityId, lastRank)
            Svc->>Cache: findTopicSnapshot(computedAt) / findTagSnapshot(computedAt)
            alt Snapshot không còn trong 3 lượt gần nhất
                Cache-->>Svc: Optional.empty()
                Svc--xHandler: Ném BusinessException(CONFLICT)
                Handler-->>Client: 409 application/problem+json (code=CONFLICT)
            else Tìm thấy snapshot đã ghim
                Cache-->>Svc: Optional.of(snapshot)
                Note over Svc: Tìm vị trí sau (score, newPostCount, name, entityId), baseRank = lastRank
            end
        end
    end

    loop Mở rộng lô ứng viên đến khi gom đủ 21 mục hợp lệ hoặc hết snapshot
        Svc->>Repo: findActiveTopicIds(candidateIds) / findActiveTagIds(candidateIds)
        Repo->>DB: SELECT id FROM topics WHERE id = ANY(:ids) AND deleted_at IS NULL (hoặc tags WHERE status = 'ACTIVE')
        DB-->>Repo: Set<Long> đang hoạt động
        Repo-->>Svc: activeIds
        Svc->>Svc: Lọc giữ entry có score > 0 && activeIds.contains(entityId)
    end

    Svc->>Svc: hasMore = eligible.size() > 20, cắt tối đa 20 mục, tính rank = baseRank + 1..N (DD-M05-01)
    opt hasMore == true
        Svc->>Cursors: encodeTaxonomyTrending(computedAt, last.score, last.newPostCount, last.name, last.entityId, lastRank)
        Cursors-->>Svc: nextCursor
    end
    Note over Svc: Đóng @Transactional(readOnly = true)
    Svc-->>Ctrl: CursorPage<TrendingTopicView | TrendingTagView>(items, nextCursor)
    Ctrl-->>Client: 200 OK application/json
```

![Sơ đồ tuần tự chi tiết phía Server — M14 Xem Chủ đề và Tag thịnh hành](diagrams/server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `SPA Client (apiFetch)` → `RequestGateFilter` — `GET /api/v1/trending/{topics|tags}?cursor=...`
2. `RequestGateFilter` → `TrendingController` — `topics(cursor) hoặc tags(cursor)`
   - Ngữ cảnh: `Thực thi cổng chung M14-00 §6 (MAINTENANCE_MODE + AccountGate khi có JWT, / không kiểm GROUP_ENABLED hay GAMIFICATION_ENABLED)`
3. `TrendingController` → `TrendingServiceImpl` — `trendingService.topics(cursor) / tags(cursor)`
4. `TrendingServiceImpl` → `TrendingSnapshotCache` — `latestTopicSnapshot() / latestTagSnapshot()` · Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)`
   - Ngữ cảnh: `Mở giao dịch @Transactional(readOnly = true)`
5. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional.of(snapshot)` · Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)` → `Cache đã có snapshot mới nhất`
6. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional.empty()` · Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)` → `Cache rỗng (server vừa khởi động)`
7. `TrendingServiceImpl` → `TrendingReadRepository` — `loadLatestTopicSnapshot() / loadLatestTagSnapshot()`
8. `TrendingReadRepository` → `PostgreSQL` — `SELECT stats JOIN topics/tags WHERE score > 0 AND active ORDER BY score DESC, new_post_count DESC, name ASC, id ASC`
9. `PostgreSQL` → `TrendingReadRepository` — `Rows đã xếp sẵn`
10. `TrendingReadRepository` → `TrendingServiceImpl` — `Optional<Snapshot>`
11. `TrendingServiceImpl` → `TrendingSnapshotCache` — `seedTopicSnapshotIfAbsent(snapshot) / seedTagSnapshotIfAbsent(snapshot)` · Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)` → `Cache rỗng (server vừa khởi động)` → `Có dữ liệu trong DB`
12. `TrendingSnapshotCache` → `TrendingServiceImpl` — `snapshot`
13. `TrendingServiceImpl` → `TrendingController` — `CursorPage.last(List.of())` · Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)` → `Không có snapshot nào (bảng rỗng)`
14. `TrendingController` → `SPA Client (apiFetch)` — `200 OK { items: [], nextCursor: null }`
   - Ngữ cảnh: Nhánh `cursor == null (trang đầu — M2 / E1.2 / E3.1)` · `startIndex = 0, baseRank = 0`
15. `TrendingServiceImpl` → `Cursors` — `decodeTaxonomyTrending(cursor)` · Nhánh `cursor != null (cuộn tải tiếp — M4 / E1.4)`
16. `Cursors` → `TrendingServiceImpl` — `BusinessException(VALIDATION_FAILED)` · Nhánh `cursor != null (cuộn tải tiếp — M4 / E1.4)` → `Cursor sai định dạng`
17. `TrendingServiceImpl` → `ApiExceptionHandler` — `Ném BusinessException(VALIDATION_FAILED)`
18. `ApiExceptionHandler` → `SPA Client (apiFetch)` — `400 application/problem+json (code=VALIDATION_FAILED)`
19. `Cursors` → `TrendingServiceImpl` — `TaxonomyTrendingCursor(computedAt, score, newPostCount, name, entityId, lastRank)` · Nhánh `cursor != null (cuộn tải tiếp — M4 / E1.4)` → `Cursor hợp lệ`
20. `TrendingServiceImpl` → `TrendingSnapshotCache` — `findTopicSnapshot(computedAt) / findTagSnapshot(computedAt)`
21. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional.empty()` · Nhánh `cursor != null (cuộn tải tiếp — M4 / E1.4)` → `Cursor hợp lệ` → `Snapshot không còn trong 3 lượt gần nhất`
22. `TrendingServiceImpl` → `ApiExceptionHandler` — `Ném BusinessException(CONFLICT)`
23. `ApiExceptionHandler` → `SPA Client (apiFetch)` — `409 application/problem+json (code=CONFLICT)`
24. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional.of(snapshot)` · Nhánh `cursor != null (cuộn tải tiếp — M4 / E1.4)` → `Cursor hợp lệ` → `Tìm thấy snapshot đã ghim`
   - Ngữ cảnh: `Tìm vị trí sau (score, newPostCount, name, entityId), baseRank = lastRank`
25. `TrendingServiceImpl` → `TrendingReadRepository` — `findActiveTopicIds(candidateIds) / findActiveTagIds(candidateIds)` · Nhánh `Mở rộng lô ứng viên đến khi gom đủ 21 mục hợp lệ hoặc hết snapshot`
26. `TrendingReadRepository` → `PostgreSQL` — `SELECT id FROM topics WHERE id = ANY(:ids) AND deleted_at IS NULL (hoặc tags WHERE status = 'ACTIVE')`
27. `PostgreSQL` → `TrendingReadRepository` — `Set<Long> đang hoạt động`
28. `TrendingReadRepository` → `TrendingServiceImpl` — `activeIds`
29. `TrendingServiceImpl` → `TrendingServiceImpl` — `Lọc giữ entry có score > 0 && activeIds.contains(entityId)`
30. `TrendingServiceImpl` → `TrendingServiceImpl` — `hasMore = eligible.size() > 20, cắt tối đa 20 mục, tính rank = baseRank + 1..N (DD-M05-01)`
31. `TrendingServiceImpl` → `Cursors` — `encodeTaxonomyTrending(computedAt, last.score, last.newPostCount, last.name, last.entityId, lastRank)` · Nhánh `hasMore == true`
32. `Cursors` → `TrendingServiceImpl` — `nextCursor`
33. `TrendingServiceImpl` → `TrendingController` — `CursorPage<TrendingTopicView | TrendingTagView>(items, nextCursor)`
   - Ngữ cảnh: `Đóng @Transactional(readOnly = true)`
34. `TrendingController` → `SPA Client (apiFetch)` — `200 OK application/json`

<!-- sequence-steps:end -->

## 4. Kiểm chứng thiết kế theo kịch bản và yêu cầu

### 4.1 Ma trận kiểm chứng `SC-M14-002`

| Nhánh / điều kiện | Kết quả mong đợi theo SC/FR | Lớp & bước đảm bảo | Đánh giá |
|---|---|---|---|
| `SC-M14-002/M1–M4` (`D-TOPIC`, 23 mục `T01`–`T23`) | Trang 1 trả `T01`–`T20` (`rank 1..20`); cuộn trả `T21`–`T23` (`rank 21..23`), `nextCursor = null` và dừng tải. | `TrendingServiceImpl.topics` + `Cursors.encodeTaxonomyTrending` + `TrendingTaxonomyList`. | Đạt |
| `SC-M14-002/E1` (`D-TAG`, 23 Tag hoạt động) | Trang 1 trả `TG01`–`TG20`, trang 2 trả `TG21`–`TG23`; hiển thị tiền tố `#` dùng chung `TrendingRow` (`DD-UI-49`). | `TrendingServiceImpl.tags` + `TrendingRow(kind="tag")`. | Đạt |
| `SC-M14-002/E2`, `E4` (`T00`/`TG00` điểm 0, `TG-DISABLED`) | Loại hoàn toàn mục điểm 0 và Tag `DISABLED`; lọc sống tại lúc đọc nên Tag vừa vô hiệu hóa giữa kỳ biến mất ngay và không làm trống số hạng. | `TrendingReadRepository.findActiveTopicIds` / `findActiveTagIds` + `rank` dẫn xuất lúc đọc (`DD-M05-01`). | Đạt |
| `SC-M14-002/E3` (`D-TIE`: Ngữ văn 12/0, Tin học 10/2, Hướng nghiệp 10/1, Toán học 10/1) | Thứ tự chính xác `Ngữ văn` → `Tin học` → `Hướng nghiệp` → `Toán học`, mỗi mục một hạng duy nhất (`1..4`), không đồng hạng. | Bộ so sánh `(score DESC, newPostCount DESC, name ASC, id ASC)` và `rank = baseRank + i + 1`. | Đạt |
| `SC-M14-002/E5–E7` (An User, Minh Mod, Hòa Admin) | Cùng danh sách và quyền đọc như Guest; xác thực JWT qua `AccountGate`. | `RequestGateFilter` + `TrendingController` không lọc khác biệt theo vai trò. | Đạt |
| `GAP-SC-M14-001` / `GAP-SC-M14-002` (rỗng, lỗi tải, snapshot quá 3 lượt) | Rỗng trả `200` + `EmptyState` trung tính; lỗi mạng có `"Thử lại"`; cursor quá 3 lượt trả `409 CONFLICT` kèm `"Tải danh sách mới"`. | `TrendingSnapshotCache` (3 runs) + `ApiExceptionHandler` + `TrendingTaxonomyList`. | Đạt (theo đề xuất thiết kế) |

### 4.2 Khuyết thiếu còn lại & ghi chú triển khai

| Mã | Loại | Nội dung | Hướng xử lý |
|---|---|---|---|
| `IMP-M14-TT-01` | Collation sắp xếp tiếng Việt | `BR-M05-31` yêu cầu sắp xếp tên A–Z tiếng Việt khi hòa điểm và số bài mới (`Hướng nghiệp` trước `Toán học`). PostgreSQL cần ICU collation `vi-VN-x-icu` và Java cần `Collator.getInstance(Locale.forLanguageTag("vi-VN"))` thống nhất giữa SQL cold-start và bộ so sánh trong bộ nhớ `TrendingSnapshotCache`. | Khai báo hằng `VI_COLLATOR` dùng chung trong `TrendingCalculator` / `TrendingSnapshotCache` và xác nhận PostgreSQL bật ICU collation `vi-VN-x-icu`. |
| `IMP-M14-TT-02` | Xóa Topic / vô hiệu hóa Tag giữa hai trang cuộn | Nếu một mục nằm ở trang 1 bị xóa/vô hiệu hóa *trước* khi người xem cuộn sang trang 2, `baseRank` tiếp nối từ `lastDisplayedRank` giữ dãy số hạng hiển thị trên màn hình liên tục (`20 → 21`) không nhảy lùi, dù trên thực tế mục đó không còn hợp lệ ở lần mở mới. | Phù hợp với mô hình cuộn vô hạn; khi người xem tải lại hoặc mở lại tab Thịnh hành, toàn bộ hạng `1..N` được đánh lại chuẩn xác. |
| `IMP-M14-TT-03` | `DB-CODE-MODULES` chưa đồng bộ chủ sở hữu bảng | `ARCH-001` §9 #2 & Phụ lục A chuyển sở hữu mã nguồn `topic_trending_stats` và `tag_trending_stats` về `vn.ishare.discovery`, nhưng `DB-M05` / `CD-M05` vẫn ghi chủ sở hữu BA là M05 và bảng đầu `CD-M05` còn ghi nháp 0.1 (`downstream-changes.md` §2). | Giữ entity & repository trong `vn.ishare.discovery` theo `ARCH-001 v0.5`; cập nhật tài liệu `DB-CODE-MODULES` và tiêu đề `CD-M05` ở lượt đồng bộ kế tiếp. |
