<!-- [Vietnamese Doc] -->

# M06 — Chi tiết triển khai tìm kiếm nội dung học tập

[Phân tích và thiết kế](analysis-design.md) · [Report](report.md)

## 1. Hợp đồng và quyết định

Giữ GET /api/v1/search/suggest?q= và GET /api/v1/search/posts?cursor=. Đề xuất GET /api/v1/search để gộp lượt gửi bài và tên phụ, nhận q, topic, tag, time, following, sort. Thay đổi cần ghi vào ARCH §5.16 và Discovery API handoff. SC-M06-002 M2/M4 và SC-M06-003 M2 yêu cầu một quota cho cả hai tập, và kết quả cùng hiển thị. Hai tài nguyên có thể giữ để tương thích nếu mã hiện hành đã có người gọi. Tên hàm, DTO và mã lỗi dưới đây là thiết kế đề xuất.

| Lệnh | Trả thành công | Nhánh |
|---|---|---|
| suggest | 200 EntityBuckets gồm users/tags/topics/groups, mỗi tối đa 3 | 400 q rỗng, 429 SUGGEST_RATE_LIMITED |
| submit | 200 SearchResponse(PostPage, EntityBuckets, SearchMode); mỗi lô tối đa 15 bài | 400 INVALID_CRITERIA; 429 SEARCH_RATE_LIMITED; AI lỗi → 200 FULL_TEXT |
| next | 200 PostPage(items, nextCursor, limitReached) | 400 INVALID_CURSOR hoặc 410 CURSOR_EXPIRED. Giữ trang cũ. |

Guest lấy key từ IP tại trusted proxy, thành viên lấy từ principal. Tách ngân sách gợi ý 30/45 và gửi 10/20 trên cửa sổ trượt 60 giây theo Guest/thành viên. Cửa sổ tính atomically; lưu timestamps theo key, trả 429 khi vượt và giữ hạn mức thông thường. Thay filter/sort tính một lượt; không cộng lần 2 khi lấy tên phụ. Q trắng với bộ lọc được chấp nhận, q trắng không lọc kết thúc tại client và từ chối nếu request trực tiếp.

## 2. Thứ tự cần lập trình

| ID | Caller → lời gọi | Dữ liệu và hiệu ứng |
|---|---|---|
| C1 | SearchBox.onChange → debounce(q, 300) → DiscoveryApi.suggest(q) | Chỉ yêu cầu khi còn đúng draft, chống response stale. q một ký tự được phép. Chọn gợi ý mở đích; không biến thành lượt tìm bài. |
| C2 | SearchBox.commit → SearchHistory.remember(q) → SearchPage.updateCriteria | Chuẩn hóa trim, đưa q có chữ lên đầu dù bị 429, loại trùng, tối đa 10. Đổi lọc/sort với q có chữ cũng làm mới thứ tự. Xóa khi logout hoặc chọn xóa tất cả. |
| C3 | SearchPage → DiscoveryApi.submit/next → SharedApi.apiFetch | Guest chọn Following/Tìm kiếm thông minh hiện nhắc đăng nhập và giữ điều kiện. Query key theo criteria và ngữ cảnh auth. Tải thêm chỉ nối trang đúng key, dedup ID. |
| S1 | SearchController.submit → SearchCriteria.parse → SearchServiceImpl.submit | Nullable q chuẩn hóa trim; 0 hoặc 1 giá trị/mỗi loại lọc; reject Following với Guest. Sort mặc định REL_SCORE khi q có chữ. Filter-only mặc định NEWEST và chỉ chấp nhận NEWEST hoặc UPVOTES. |
| S2 | SearchServiceImpl → DiscoveryLimits.consumeSubmit → SearchMode.select | Nếu q trắng FILTER_ONLY. Guest hoặc cờ AI tổng/Search tắt FULL_TEXT. Còn lại AiService.embed(q); M13 chờ tối đa 5 giây/lần, đợi 2 giây trước retry duy nhất; lỗi hai lần chọn FULL_TEXT cho lượt. Không giữ transaction đọc chờ AI. |
| S3 | SearchServiceImpl → SearchReadRepository.selectCandidates(scope,mode,vector) | Chọn dữ liệu được xem, PUBLISHED/NORMAL, tác giả khác DELETED/DEACTIVATED. BANNED hiện nếu hợp lệ và gắn nhãn ở nơi hiển thị tên. Private kiểm membership ngay trong SQL. Filter Tag đang ACTIVE, Topic/time/Following giao AND; Following OR tác giả hoặc Topic, với bài ẩn danh bỏ nhánh tác giả. Time tính Asia/Ho_Chi_Minh đến now. |
| S4 | SearchRanking.rank → new RankedPost | Có q: semantic (cos+1)/2 hoặc số token khớp (unaccent, tối thiểu một) chia tổng số token. Lấy top 120 theo relevance, tie publishedAt/id trước mọi sort. Engagement raw = 2×ln(1+up) + ln(1+comments). Min–max trên tập 120, mẫu bằng nhau = 0. REL_SCORE = .8×relevance + .2×engagement, ×.5 với HEAVY khi tác giả không BANNED. Sort REL_SCORE giảm theo finalScore, relevance, publishedAt, rồi id để phá hòa. Sort khác áp trên cùng ứng viên giới hạn, dùng tie-break publishedAt/id. FILTER_ONLY không tính relevance, sắp theo Mới nhất hoặc Nhiều upvote nhất và không áp cap 120 của truy vấn có chữ (BR-M06-19). |
| S5 | SearchServiceImpl → EntitySuggestServiceImpl.searchNames(q,viewer,3) và SearchCursorStore.create | Người dùng ACTIVE xong Bước 3, Tag ACTIVE, Group Private cần membership, Topic hợp lệ. Khớp gần đúng tên/username và xếp theo điểm từng loại. q rỗng trả bucket rỗng. Persist danh sách ID xếp theo rank cùng owner, mật mã digest query, expiry 5 phút đề xuất và offset. Không lưu query thô hoặc lịch sử. Với FILTER_ONLY, ghi ID ra các lô TTL theo thứ tự từ truy vấn SQL đã sắp xếp để tránh giữ toàn bộ danh sách trong bộ nhớ ứng dụng. |
| S6 | SearchServiceImpl.readSlice → repo.findVisibleCards → PostCardAssembler.toView → new PostPage/new SearchResponse | Repo map cột sang projection và kiểm quyền hiện hành. Assembler cắt contentText tối đa 150 ký tự, cắt trước từ dở, thêm … theo BR-M06-18; không tô sáng. Bỏ bài không còn được xem, duyệt tới khi đủ 15 hoặc hết ID. Khi người tìm đã đọc 120 bài của truy vấn có chữ rồi cuộn tiếp, hiển thị “Thu hẹp tìm kiếm để có kết quả chính xác hơn”. Lượt gửi mới có chủ ý tạo phiên mới. |
| S7 | SearchController.next → SearchServiceImpl.next → SearchCursorStore.load | Token opaque kèm owner/offset, hết hạn hoặc sai viewer từ chối; không tiêu quota, đọc S6 trên slice còn lại. Tiếp tục từ offset đã duyệt, tránh trùng khi ứng viên bị ẩn. |

Đường tìm kiếm không tạo hay sửa entity Post. Repository trả projection thông qua mapper JDBC, truyền trường ID, tiêu đề, nội dung chữ, mốc đăng, counters, mức cảnh cáo, trạng thái và nhãn tác giả. M06 dùng PostSearchStat làm mô hình thống kê dẫn xuất theo CD-M06, lưu danh sách ID phiên tạm, không lưu điểm cá nhân trên Post.

## 3. Biểu đồ lớp

### Phía client

```mermaid
classDiagram
    class SearchBox {
        -string draft
        -number debounceHandle
        -number requestVersion
        +onChange(q)
        +commit(q)
        +setSuggestions(buckets)
    }
    class SearchHistory {
        -string storageKey
        +recent() string[]
        +remember(q)
        +clear()
    }
    class SearchPage {
        -SearchCriteria criteria
        -string queryKey
        -string nextCursor
        -ApiError error
        +updateCriteria(criteria)
        +replaceResult(result)
        +appendPage(page)
        +showSignInPrompt()
    }
    class SearchFilters {
        +SearchCriteria value
        +boolean isGuest
        +onChange(criteria)
    }
    class PostCard {
        +PostSummary item
        +open(postId)
    }
    class DiscoveryApi {
        +suggest(q) EntityBuckets
        +submit(criteria) SearchResponse
        +next(cursor) PostPage
    }
    class SharedApi {
        +apiFetch(path,query)
    }
    SearchBox --> SearchHistory
    SearchBox --> SearchPage
    SearchBox --> DiscoveryApi
    SearchPage *-- SearchFilters
    SearchPage *-- PostCard
    SearchPage --> DiscoveryApi
    DiscoveryApi --> SharedApi
```

![Lớp client tìm kiếm](diagrams/client-classes.svg)

### Phía server

```mermaid
classDiagram
    class SearchController {
        +suggest(principal,q) EntityBuckets
        +submit(principal,query) SearchResponse
        +next(principal,cursor) PostPage
    }
    class SearchCriteria {
        +String q
        +Long topicId
        +String tag
        +TimeFilter time
        +boolean following
        +Sort sort
        +parse(query) SearchCriteria
    }
    class SearchServiceImpl {
        +submit(viewer,criteria,now) SearchResponse
        +next(viewer,cursor,now) PostPage
        -readSlice(viewer,state,offset) PostPage
    }
    class EntitySuggestServiceImpl {
        +suggest(viewer,q,now) EntityBuckets
        +searchNames(viewer,q,limit) EntityBuckets
    }
    class DiscoveryLimits {
        +consumeSuggest(viewer,now)
        +consumeSubmit(viewer,now)
    }
    class AiService {
        +embed(q) Embedding
    }
    class SearchReadRepository {
        +selectCandidates(scope,mode,vector) SearchCandidate[]
        +findVisibleCards(viewer,orderedIds) PostCardData[]
    }
    class EntityNameRepository {
        +findNames(viewer,q,limitPerKind) EntityHit[]
    }
    class SearchCandidate {
        +long postId
        +Instant publishedAt
        +double relevance
        +int upvotes
        +int comments
        +WarningLevel warningLevel
        +AccountStatus accountStatus
        +SearchCandidate(postId,publishedAt,relevance,upvotes,comments,warningLevel,accountStatus)
    }
    class SearchRanking {
        +rank(candidates,sort) RankedPost[]
    }
    class RankedPost {
        +long postId
        +double finalScore
        +RankedPost(postId,finalScore)
    }
    class SearchCursorStore {
        +create(viewer,orderedIds,expiresAt) SearchCursorState
        +load(viewer,cursor,now) SearchCursorState
        +token(state,offset) String
    }
    class PostCardAssembler {
        +toView(row) PostSummary
    }
    class PostSummary {
        +long id
        +String title
        +String snippet
        +boolean authorBanned
        +PostSummary(id,title,snippet,authorBanned)
    }
    class PostPage {
        +PostSummary[] items
        +String nextCursor
        +boolean limitReached
        +PostPage(items,nextCursor,limitReached)
    }
    class SearchResponse {
        +PostPage posts
        +EntityBuckets entities
        +SearchMode mode
        +SearchResponse(posts,entities,mode)
    }
    class EntityBuckets {
        +EntityHit[] users
        +EntityHit[] tags
        +EntityHit[] topics
        +EntityHit[] groups
        +EntityBuckets(users,tags,topics,groups)
    }
    SearchController ..> SearchCriteria
    SearchController --> SearchServiceImpl
    SearchController --> EntitySuggestServiceImpl
    SearchServiceImpl --> DiscoveryLimits
    SearchServiceImpl --> SearchReadRepository
    SearchServiceImpl --> AiService
    SearchServiceImpl --> SearchRanking
    SearchServiceImpl --> EntitySuggestServiceImpl
    SearchServiceImpl --> SearchCursorStore
    SearchServiceImpl --> PostCardAssembler
    SearchServiceImpl ..> SearchResponse
    SearchReadRepository ..> SearchCandidate
    SearchRanking ..> RankedPost
    PostCardAssembler ..> PostSummary
    EntitySuggestServiceImpl --> DiscoveryLimits
    EntitySuggestServiceImpl --> EntityNameRepository
    EntitySuggestServiceImpl ..> EntityBuckets
    SearchResponse *-- PostPage
    SearchResponse *-- EntityBuckets
    PostPage *-- PostSummary
```

![Lớp server tìm kiếm](diagrams/server-classes.svg)

## 4. Biểu đồ tuần tự

### Phía client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người tìm
    participant B as SearchBox
    participant H as SearchHistory
    participant P as SearchPage
    participant A as DiscoveryApi
    participant F as SharedApi.apiFetch
    participant S as Server
    U->>B: focus(), onChange(q)
    B->>H: recent()
    H-->>B: 10 truy vấn gần nhất
    opt Draft có chữ sau debounce 300 ms
        B->>A: suggest(q)
        A->>F: apiFetch GET /search/suggest với q
        F->>S: GET /api/v1/search/suggest?q
        S-->>F: 200 EntityBuckets hoặc 429 SUGGEST_RATE_LIMITED
        F-->>A: buckets hoặc ApiError
        A-->>B: kết quả đúng request version
    end
    alt Enter, Nút tìm hoặc chọn lịch sử
        U->>B: commit(q)
        B->>P: updateCriteria(q)
    else Đổi filter/sort hoặc mở Topic/Tag
        U->>P: updateCriteria(filter, sort)
    end
    break Guest chọn Following hoặc Tìm kiếm thông minh
        P->>P: showSignInPrompt(), giữ tiêu chí
    end
    break Q rỗng và không có bộ lọc
        P->>P: giữ trang và không gọi HTTP
    end
    opt Có q
        P->>H: remember(q)
        H->>H: Đưa lên đầu, dedup, cắt còn 10, setItem
    end
    P->>A: submit(criteria)
    A->>F: apiFetch GET /search với criteria
    F->>S: GET /api/v1/search
    alt 200
        S-->>F: SearchResponse
        F-->>A: decoded SearchResponse
        A-->>P: SearchResponse
        P->>P: replaceResult(result) nếu queryKey hiện hành
        loop Tới cuối và còn cursor
            P->>A: next(cursor)
            A->>F: apiFetch GET /search/posts với cursor
            F->>S: GET /api/v1/search/posts?cursor
            alt 200
                S-->>F: PostPage
                F-->>A: decoded PostPage
                A-->>P: PostPage
                P->>P: appendPage(page), giữ điểm cuộn
            else 400 hoặc 410
                S-->>F: INVALID_CURSOR hoặc CURSOR_EXPIRED
                F-->>A: ApiError
                A-->>P: ApiError
                P->>P: setPagingError(code), giữ trang cũ
            end
        end
        opt Đã có 120 bài và người tìm tiếp tục cuộn
            P->>P: showNarrowSearchHint(), không gọi HTTP
        end
    else 429 hoặc 400
        S-->>F: problem+json
        F-->>A: ApiError
        A-->>P: ApiError
        P->>P: Hiện lỗi theo code
    end
```

![Tuần tự client tìm kiếm](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người tìm` → `SearchBox` — `focus(), onChange(q)`
2. `SearchBox` → `SearchHistory` — `recent()`
3. `SearchHistory` → `SearchBox` — `10 truy vấn gần nhất`
4. `SearchBox` → `DiscoveryApi` — `suggest(q)` · Nhánh `Draft có chữ sau debounce 300 ms`
5. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search/suggest với q`
6. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search/suggest?q`
7. `Server` → `SharedApi.apiFetch` — `200 EntityBuckets hoặc 429 SUGGEST_RATE_LIMITED`
8. `SharedApi.apiFetch` → `DiscoveryApi` — `buckets hoặc ApiError`
9. `DiscoveryApi` → `SearchBox` — `kết quả đúng request version`
10. `Người tìm` → `SearchBox` — `commit(q)` · Nhánh `Enter, Nút tìm hoặc chọn lịch sử`
11. `SearchBox` → `SearchPage` — `updateCriteria(q)`
12. `Người tìm` → `SearchPage` — `updateCriteria(filter, sort)` · Nhánh `Đổi filter/sort hoặc mở Topic/Tag`
13. `SearchPage` → `SearchPage` — `showSignInPrompt(), giữ tiêu chí` · Nhánh `Guest chọn Following hoặc Tìm kiếm thông minh`
14. `SearchPage` → `SearchPage` — `giữ trang và không gọi HTTP` · Nhánh `Q rỗng và không có bộ lọc`
15. `SearchPage` → `SearchHistory` — `remember(q)` · Nhánh `Có q`
16. `SearchHistory` → `SearchHistory` — `Đưa lên đầu, dedup, cắt còn 10, setItem`
17. `SearchPage` → `DiscoveryApi` — `submit(criteria)`
18. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search với criteria`
19. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search`
20. `Server` → `SharedApi.apiFetch` — `SearchResponse` · Nhánh `200`
21. `SharedApi.apiFetch` → `DiscoveryApi` — `decoded SearchResponse`
22. `DiscoveryApi` → `SearchPage` — `SearchResponse`
23. `SearchPage` → `SearchPage` — `replaceResult(result) nếu queryKey hiện hành`
24. `SearchPage` → `DiscoveryApi` — `next(cursor)` · Nhánh `200` → `Tới cuối và còn cursor`
25. `DiscoveryApi` → `SharedApi.apiFetch` — `apiFetch GET /search/posts với cursor`
26. `SharedApi.apiFetch` → `Server` — `GET /api/v1/search/posts?cursor`
27. `Server` → `SharedApi.apiFetch` — `PostPage` · Nhánh `200` → `Tới cuối và còn cursor` → `200`
28. `SharedApi.apiFetch` → `DiscoveryApi` — `decoded PostPage`
29. `DiscoveryApi` → `SearchPage` — `PostPage`
30. `SearchPage` → `SearchPage` — `appendPage(page), giữ điểm cuộn`
31. `Server` → `SharedApi.apiFetch` — `INVALID_CURSOR hoặc CURSOR_EXPIRED` · Nhánh `200` → `Tới cuối và còn cursor` → `400 hoặc 410`
32. `SharedApi.apiFetch` → `DiscoveryApi` — `ApiError`
33. `DiscoveryApi` → `SearchPage` — `ApiError`
34. `SearchPage` → `SearchPage` — `setPagingError(code), giữ trang cũ`
35. `SearchPage` → `SearchPage` — `showNarrowSearchHint(), không gọi HTTP` · Nhánh `200` → `Đã có 120 bài và người tìm tiếp tục cuộn`
36. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `429 hoặc 400`
37. `SharedApi.apiFetch` → `DiscoveryApi` — `ApiError`
38. `DiscoveryApi` → `SearchPage` — `ApiError`
39. `SearchPage` → `SearchPage` — `Hiện lỗi theo code`

<!-- sequence-steps:end -->

### Phía server — gợi ý

```mermaid
sequenceDiagram
    autonumber
    participant H as HTTP client
    participant C as SearchController
    participant S as EntitySuggestServiceImpl
    participant L as DiscoveryLimits
    participant R as EntityNameRepository
    participant V as EntityBuckets
    H->>C: GET /api/v1/search/suggest?q
    C->>S: suggest(viewer, q, now)
    S->>L: consumeSuggest(viewer, now)
    break Vượt hạn mức gợi ý
        L-->>S: SUGGEST_RATE_LIMITED
        S-->>C: SUGGEST_RATE_LIMITED
        C-->>H: HTTP 429 problem+json
    end
    L-->>S: permitted
    S->>R: findNames(viewer, normalize(q), 3)
    Note over R: SQL lọc ACTIVE và membership, map EntityHit(id, kind, label, href)
    R-->>S: EntityHit list theo loại
    S->>V: new EntityBuckets(users, tags, topics, groups)
    V-->>S: EntityBuckets
    S-->>C: EntityBuckets
    C-->>H: HTTP 200 EntityBuckets
```

![Tuần tự server gợi ý](diagrams/server-suggest.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `HTTP client` → `SearchController` — `GET /api/v1/search/suggest?q`
2. `SearchController` → `EntitySuggestServiceImpl` — `suggest(viewer, q, now)`
3. `EntitySuggestServiceImpl` → `DiscoveryLimits` — `consumeSuggest(viewer, now)`
4. `DiscoveryLimits` → `EntitySuggestServiceImpl` — `SUGGEST_RATE_LIMITED` · Nhánh `Vượt hạn mức gợi ý`
5. `EntitySuggestServiceImpl` → `SearchController` — `SUGGEST_RATE_LIMITED`
6. `SearchController` → `HTTP client` — `HTTP 429 problem+json`
7. `DiscoveryLimits` → `EntitySuggestServiceImpl` — `permitted`
8. `EntitySuggestServiceImpl` → `EntityNameRepository` — `findNames(viewer, normalize(q), 3)`
9. `EntityNameRepository` → `EntitySuggestServiceImpl` — `EntityHit list theo loại`
   - Ngữ cảnh: `SQL lọc ACTIVE và membership, map EntityHit(id, kind, label, href)`
10. `EntitySuggestServiceImpl` → `EntityBuckets` — `new EntityBuckets(users, tags, topics, groups)`
11. `EntityBuckets` → `EntitySuggestServiceImpl` — `EntityBuckets`
12. `EntitySuggestServiceImpl` → `SearchController` — `EntityBuckets`
13. `SearchController` → `HTTP client` — `HTTP 200 EntityBuckets`

<!-- sequence-steps:end -->

### Phía server — gửi và đọc tiếp

```mermaid
sequenceDiagram
    autonumber
    participant H as HTTP client
    participant C as SearchController
    participant K as SearchCriteria
    participant S as SearchServiceImpl
    participant L as DiscoveryLimits
    participant A as AiService
    participant R as SearchReadRepository
    participant G as SearchRanking
    participant X as EntitySuggestServiceImpl
    participant T as SearchCursorStore
    participant M as PostCardAssembler
    participant V as PostSummary / PostPage / SearchResponse
    alt Gửi tiêu chí mới
        H->>C: GET /api/v1/search
        C->>K: parse(query)
        K-->>C: SearchCriteria hoặc lỗi
        break Tiêu chí không hợp lệ
            C-->>H: HTTP 400 INVALID_CRITERIA
        end
        C->>S: submit(viewer, criteria, now)
        S->>L: consumeSubmit(viewer, now)
        break Vượt ngân sách
            L-->>S: SEARCH_RATE_LIMITED
            S-->>C: SEARCH_RATE_LIMITED
            C-->>H: HTTP 429 problem+json
        end
        L-->>S: permitted
        opt Thành viên có q và hai cờ AI bật
            S->>A: embed(q)
            A-->>S: Embedding hoặc thất bại sau retry M13
        end
        S->>S: chọn SEMANTIC, FULL_TEXT hoặc FILTER_ONLY
        S->>R: selectCandidates(scope, mode, vector)
        Note over R: SQL quyền và bộ lọc trước giới hạn, mapper tạo SearchCandidate từ từng dòng
        R-->>S: SearchCandidate[]
        S->>G: rank(candidates, criteria.sort)
        G->>G: tính điểm và new RankedPost(id, finalScore) theo ứng viên
        G-->>S: thứ tự RankedPost[]
        S->>X: searchNames(viewer, q, 3) khi có chữ
        X-->>S: EntityBuckets từ projection tên và constructor
        S->>T: create(viewer, orderedIds, expiresAt)
        T-->>S: SearchCursorState, offset 0
    else Tải thêm
        H->>C: GET /api/v1/search/posts?cursor
        C->>S: next(viewer, cursor, now)
        S->>T: load(viewer, cursor, now)
        break Sai chủ cursor hoặc đã hết hạn
            T-->>S: INVALID_CURSOR hoặc CURSOR_EXPIRED
            S-->>C: lỗi cursor
            C-->>H: HTTP 400 hoặc 410 problem+json
        end
        T-->>S: SearchCursorState, offset hợp lệ
    end
    S->>S: readSlice(viewer, state, offset)
    S->>R: findVisibleCards(viewer, orderedIds)
    R-->>S: PostCardData[] quyền hiện hành
    loop từng dòng được phép, tối đa 15
        S->>M: toView(row)
        M->>V: new PostSummary(id, title, snippet, authorBanned)
        V-->>M: PostSummary
        M-->>S: PostSummary
    end
    opt Còn kết quả trong phiên
        S->>T: token(state, scannedOffset)
        T-->>S: nextCursor
    end
    S->>V: new PostPage(items, nextCursor, limitReached)
    V-->>S: PostPage
    alt Gửi tiêu chí mới
        S->>V: new SearchResponse(page, buckets, mode)
        V-->>S: SearchResponse
        S-->>C: SearchResponse
        C-->>H: HTTP 200 SearchResponse
    else Tải thêm
        S-->>C: PostPage
        C-->>H: HTTP 200 PostPage
    end
```

![Tuần tự server gửi và đọc tiếp](diagrams/server-search.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `HTTP client` → `SearchController` — `GET /api/v1/search` · Nhánh `Gửi tiêu chí mới`
2. `SearchController` → `SearchCriteria` — `parse(query)`
3. `SearchCriteria` → `SearchController` — `SearchCriteria hoặc lỗi`
4. `SearchController` → `HTTP client` — `HTTP 400 INVALID_CRITERIA` · Nhánh `Gửi tiêu chí mới` → `Tiêu chí không hợp lệ`
5. `SearchController` → `SearchServiceImpl` — `submit(viewer, criteria, now)` · Nhánh `Gửi tiêu chí mới`
6. `SearchServiceImpl` → `DiscoveryLimits` — `consumeSubmit(viewer, now)`
7. `DiscoveryLimits` → `SearchServiceImpl` — `SEARCH_RATE_LIMITED` · Nhánh `Gửi tiêu chí mới` → `Vượt ngân sách`
8. `SearchServiceImpl` → `SearchController` — `SEARCH_RATE_LIMITED`
9. `SearchController` → `HTTP client` — `HTTP 429 problem+json`
10. `DiscoveryLimits` → `SearchServiceImpl` — `permitted` · Nhánh `Gửi tiêu chí mới`
11. `SearchServiceImpl` → `AiService` — `embed(q)` · Nhánh `Gửi tiêu chí mới` → `Thành viên có q và hai cờ AI bật`
12. `AiService` → `SearchServiceImpl` — `Embedding hoặc thất bại sau retry M13`
13. `SearchServiceImpl` → `SearchServiceImpl` — `chọn SEMANTIC, FULL_TEXT hoặc FILTER_ONLY` · Nhánh `Gửi tiêu chí mới`
14. `SearchServiceImpl` → `SearchReadRepository` — `selectCandidates(scope, mode, vector)`
15. `SearchReadRepository` → `SearchServiceImpl` — `SearchCandidate[]`
   - Ngữ cảnh: `SQL quyền và bộ lọc trước giới hạn, mapper tạo SearchCandidate từ từng dòng`
16. `SearchServiceImpl` → `SearchRanking` — `rank(candidates, criteria.sort)`
17. `SearchRanking` → `SearchRanking` — `tính điểm và new RankedPost(id, finalScore) theo ứng viên`
18. `SearchRanking` → `SearchServiceImpl` — `thứ tự RankedPost[]`
19. `SearchServiceImpl` → `EntitySuggestServiceImpl` — `searchNames(viewer, q, 3) khi có chữ`
20. `EntitySuggestServiceImpl` → `SearchServiceImpl` — `EntityBuckets từ projection tên và constructor`
21. `SearchServiceImpl` → `SearchCursorStore` — `create(viewer, orderedIds, expiresAt)`
22. `SearchCursorStore` → `SearchServiceImpl` — `SearchCursorState, offset 0`
23. `HTTP client` → `SearchController` — `GET /api/v1/search/posts?cursor` · Nhánh `Tải thêm`
24. `SearchController` → `SearchServiceImpl` — `next(viewer, cursor, now)`
25. `SearchServiceImpl` → `SearchCursorStore` — `load(viewer, cursor, now)`
26. `SearchCursorStore` → `SearchServiceImpl` — `INVALID_CURSOR hoặc CURSOR_EXPIRED` · Nhánh `Tải thêm` → `Sai chủ cursor hoặc đã hết hạn`
27. `SearchServiceImpl` → `SearchController` — `lỗi cursor`
28. `SearchController` → `HTTP client` — `HTTP 400 hoặc 410 problem+json`
29. `SearchCursorStore` → `SearchServiceImpl` — `SearchCursorState, offset hợp lệ` · Nhánh `Tải thêm`
30. `SearchServiceImpl` → `SearchServiceImpl` — `readSlice(viewer, state, offset)`
31. `SearchServiceImpl` → `SearchReadRepository` — `findVisibleCards(viewer, orderedIds)`
32. `SearchReadRepository` → `SearchServiceImpl` — `PostCardData[] quyền hiện hành`
33. `SearchServiceImpl` → `PostCardAssembler` — `toView(row)` · Nhánh `từng dòng được phép, tối đa 15`
34. `PostCardAssembler` → `PostSummary / PostPage / SearchResponse` — `new PostSummary(id, title, snippet, authorBanned)`
35. `PostSummary / PostPage / SearchResponse` → `PostCardAssembler` — `PostSummary`
36. `PostCardAssembler` → `SearchServiceImpl` — `PostSummary`
37. `SearchServiceImpl` → `SearchCursorStore` — `token(state, scannedOffset)` · Nhánh `Còn kết quả trong phiên`
38. `SearchCursorStore` → `SearchServiceImpl` — `nextCursor`
39. `SearchServiceImpl` → `PostSummary / PostPage / SearchResponse` — `new PostPage(items, nextCursor, limitReached)`
40. `PostSummary / PostPage / SearchResponse` → `SearchServiceImpl` — `PostPage`
41. `SearchServiceImpl` → `PostSummary / PostPage / SearchResponse` — `new SearchResponse(page, buckets, mode)` · Nhánh `Gửi tiêu chí mới`
42. `PostSummary / PostPage / SearchResponse` → `SearchServiceImpl` — `SearchResponse`
43. `SearchServiceImpl` → `SearchController` — `SearchResponse`
44. `SearchController` → `HTTP client` — `HTTP 200 SearchResponse`
45. `SearchServiceImpl` → `SearchController` — `PostPage` · Nhánh `Tải thêm`
46. `SearchController` → `HTTP client` — `HTTP 200 PostPage`

<!-- sequence-steps:end -->

## 5. QA thiết kế

| Nguồn | Kết quả cần xác nhận |
|---|---|
| SC-M06-001 M1–M4 | Debounce 300 ms, mỗi nhóm tối đa 3, không trả tiêu đề bài. Tag tắt và Group Private không được quyền bị loại. |
| SC-M06-002 M2–M4 | Một quota cho tên phụ và bài; top 120 trước sort; 15 bài/lô, đoạn trích 150 ký tự; không ghi dữ liệu Post. |
| SC-M06-002 E31.2 | Full-text bỏ dấu và giới hạn quyền; giữ nhãn BANNED; kết quả phụ không dùng filter bài. |
| SC-M06-003 M1–M2 | Đổi Topic chạy lượt mới, thay kết quả, gom các filter bằng AND, giữ bucket tên theo q. |
| SC-M06-003 E15–E17 | Mở Topic hoặc Tag khi q rỗng, chạy FILTER_ONLY, tên phụ rỗng, không gọi AI. |
| SC-M06-004 M1–M2, SC-M06-005 và SC-M06-006 | Chọn lại, xóa lịch sử và logout chỉ tác động thiết bị hiện tại. |
| Thiết kế S2/S7 | AI lỗi hai lần quay FULL_TEXT. Cursor khác viewer trả 400; hết hạn trả 410; root Post đổi Private giữa hai lần đọc bị loại. |
