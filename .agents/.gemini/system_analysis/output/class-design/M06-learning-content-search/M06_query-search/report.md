<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-02 — Tìm kiếm theo từ khóa. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 2: Tìm kiếm theo từ khóa)

- **Tác nhân:** Mọi vai trò (`ACT-001` Guest, `ACT-002` User, `ACT-003` Mod / Admin). Guest luôn tìm bằng full-text bỏ dấu và thấy nút `"Tìm kiếm thông minh"` (kèm popover mời đăng nhập); người đã đăng nhập được dùng tìm kiếm ngữ nghĩa khi cặp công tắc `AI_ENABLED`/`AI_SEARCH` đều bật.
- **Kích hoạt và phạm vi:** Người dùng gửi truy vấn có chữ (`q.trim().length > 0`) từ `SearchBox` (`SCR-M06-01`), chọn mục lịch sử hoặc đổi bộ lọc/sắp xếp khi có từ khóa trên trang kết quả `SCR-M06-02` (`/search?q=...`, `SC-M06-002`, `SC-M06-003` nhánh có chữ, `FR-M06-02`, `FR-M06-03`, `FR-M06-04`).
- **Kết quả nghiệp vụ:** Ghi từ khóa vào lịch sử cục bộ; kiểm tra hạn mức gửi tìm mới (`10/60s` Guest, `20/60s` User/Mod/Admin; bỏ qua khi tải trang tiếp `cursor != null`); lấy tối đa Top 120 ứng viên hợp lệ theo `VisiblePostSql` và bộ lọc, chấm điểm tổng hợp `0,8×relevance + 0,2×engagement` (giảm âm thầm `×0,5` cho tác giả `HEAVY` khi sắp `RELEVANCE`); trả 15 thẻ bài viết/lượt (đoạn trích ≤ 150 ký tự không tô sáng) cùng khối `"Kết quả khác"` (tối đa 3 mục/loại) ở trang 1.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M06 v1.5](../../../../../../../docs/specs/fr/FR-M06.md), đặc tả use case [US-M06 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M06.md), kịch bản [SC-M06 (Đang soạn)](../../../../../../../docs/specs/scenarios/M06/SC-M06.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Thiết kế dùng chung M06 (`M06_common/detail.md`)](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể M06-02 theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (`UserLayout`, `AuthSession`, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `ClientIpResolver`, `CurrentUser`, `BusinessTime`, `Cursors`, `OpenAiClient`, `DiscoveryLimits`) và các kiểu DTO/enum phụ được đặc tả chi tiết trong [`detail.md`](detail.md#2-thiết-kế-chi-tiết-phía-client) và [`M06_common/detail.md`](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng tìm kiếm theo từ khóa được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `SearchBox` (`SCR-M06-01`): chuẩn hóa chuỗi nhập, gọi ghi lịch sử cục bộ khi gửi truy vấn có chữ và điều hướng sang `/search?q=...`.
  - `SearchPage` (`SCR-M06-02`): đồng bộ URL query params (`q`, `topicId`, `tag`, `time`, `following`, `sort`), điều phối tải trang 1, cuộn tải trang kế, đổi bộ lọc/sắp xếp và hiển thị các trạng thái `SCR-M06-02`.
  - `SecondaryResultsCard`: hiển thị khối `"Kết quả khác"` (tối đa 3 mục cho từng nhóm Người dùng, Tag, Chủ đề, Nhóm không rỗng).
  - `SearchFilterPanel`: cột bộ lọc bên phải (Chủ đề, Tag, Thời gian, `Chỉ nội dung đang theo dõi`, nút `"Xóa bộ lọc"`).
  - `FeedList` và `PostCard`: danh sách bài viết cuộn vô hạn (15 bài/lượt) cùng thẻ bài hiển thị tiêu đề, đoạn trích ≤ 150 ký tự, thông tin tác giả/nhãn khóa và số tương tác.
  - `GuestLoginPromptPopover`: popover mời đăng nhập mở tại chỗ khi Guest bấm `"Tìm kiếm thông minh"` hoặc `"Chỉ nội dung đang theo dõi"`.
- **Tầng gọi API & lưu trữ cục bộ (`API`):**
  - `DiscoveryApi`: cung cấp hàm `searchPosts(params, cursor?, signal?)` (bọc bởi hook `useSearchPosts`).
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gọi backend, đính kèm token và giải mã JSON.
  - `SearchHistoryStore`: lưu chuỗi truy vấn có chữ vào `localStorage` (tối đa 10 chuỗi, mới nhất trên cùng) trước khi điều hướng.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `SearchParams`: bộ tham số tìm kiếm đồng bộ với URL.
  - `SearchResponse`: kết quả một trang tìm kiếm (`posts`, `secondaryResults`, `nextCursor`, `capped`).
  - `PostCardView` và `SuggestResult`: mô hình hiển thị từng thẻ bài viết và khối kết quả phụ.

```mermaid
classDiagram
    direction TB

    namespace View {
        class SearchBox {
            +query: string
            +onSubmit(value: string) void
        }

        class SearchPage {
            +q: string
            +topicId: number
            +tagName: string
            +timeRange: SearchTimeRange
            +followingOnly: boolean
            +sort: SearchSort
            +onFilterChange(patch: SearchParams) void
            +onSortChange(sort: SearchSort) void
            +onLoadMore() void
            +onGuestFeatureClick(source: string) void
        }

        class SecondaryResultsCard {
            +results: SuggestResult
            +hasAny() boolean
        }

        class SearchFilterPanel {
            +selectedTopicId: number
            +selectedTagName: string
            +selectedTimeRange: SearchTimeRange
            +followingOnly: boolean
            +onChange(patch: SearchParams) void
            +onClearAll() void
        }

        class FeedList {
            +posts: PostCardView[]
            +hasNextPage: boolean
            +isCapped: boolean
            +onReachEnd() void
        }

        class PostCard {
            +post: PostCardView
            +showGroup: boolean
        }

        class GuestLoginPromptPopover {
            +open: boolean
            +title: string
            +nextUrl: string
            +onClose() void
        }
    }

    namespace API {
        class DiscoveryApi {
            +searchPosts(params: SearchParams, cursor?: string, signal?: AbortSignal) Promise~SearchResponse~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }

        class SearchHistoryStore {
            +record(rawQuery: string) string[]
        }
    }

    namespace Entities {
        class SearchParams {
            +q: string
            +topicId: number
            +tag: string
            +time: SearchTimeRange
            +following: boolean
            +sort: SearchSort
        }

        class SearchResponse {
            +posts: PostCardView[]
            +secondaryResults: SuggestResult
            +nextCursor: string
            +capped: boolean
        }

        class PostCardView {
            +id: number
            +title: string
            +snippet: string
            +publishedAt: string
            +anonymous: boolean
            +authorBanned: boolean
            +upvoteCount: number
            +commentCount: number
        }

        class SuggestResult {
            +users: UserSuggestItem[]
            +tags: TagSuggestItem[]
            +topics: TopicSuggestItem[]
            +groups: GroupSuggestItem[]
        }
    }

    SearchBox ..> SearchHistoryStore : ghi lịch sử trước khi tìm
    SearchBox ..> SearchPage : điều hướng /search?q=...
    SearchPage *-- SecondaryResultsCard : hiển thị kết quả phụ
    SearchPage *-- SearchFilterPanel : hiển thị cột bộ lọc
    SearchPage *-- FeedList : hiển thị danh sách bài viết
    SearchPage *-- GuestLoginPromptPopover : mở mời đăng nhập cho Guest
    FeedList *-- PostCard : hiển thị từng thẻ bài
    SearchPage ..> DiscoveryApi : tải trang đầu và trang kế
    SearchPage ..> SearchParams : đồng bộ URL query params
    DiscoveryApi ..> SharedApi : gửi request qua apiFetch
    DiscoveryApi ..> SearchResponse : trả trang kết quả
    SearchResponse *-- PostCardView : 0..15 thẻ bài mỗi trang
    SearchResponse o-- SuggestResult : khối kết quả phụ ở trang 1
```

[![Biểu đồ lớp phía client — M06-02 tìm kiếm theo từ khóa](diagrams/M06-query-search-report-client-classes.svg)](diagrams/M06-query-search-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + `JdbcClient` theo `ARCH-001` v0.5 §5.16) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `SearchController` (`/api/v1/search`): tiếp nhận `searchPosts(q, topicId, tag, time, following, sort, cursor)` và chuyển `SearchCriteria` cùng danh tính người xem xuống tầng dịch vụ.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `SearchService` / `SearchServiceImpl`: điều phối hai nhánh (tìm trang đầu `cursor == null` và tải trang tiếp `cursor != null`), kiểm hạn mức, kiểm tra công tắc AI, gọi nhúng vector đồng bộ trước khi mở kết nối DB, cắt Top 120, xếp hạng và tổng hợp `SearchResponse`.
  - `SearchRanking`: hàm tính điểm thuần `0,8×relevance + 0,2×engagement` (min-max trong tập ≤ 120 ứng viên), giảm âm thầm `×0,5` cho tác giả `HEAVY` khi sắp xếp `RELEVANCE`.
  - `PostCardAssembler`: tách văn bản thuần, cắt đoạn trích ≤ 150 ký tự không tô sáng (`BR-M06-18`), ghép tác giả/Chủ đề/Tag theo lô, ẩn tác giả bài ẩn danh và gắn cờ `authorBanned`.
  - `EntitySuggestService`: cung cấp `findSecondaryResults(rawQuery, viewerId)` lấy tối đa 3 mục/loại cho trang 1 mà không trừ hạn mức gợi ý.
  - `FeatureSwitchService`, `AiService`, `InMemoryRateLimiter`: các dịch vụ hạ tầng nghiệp vụ trực tiếp kiểm công tắc `AI_SEARCH`, gọi nhúng vector câu truy vấn đồng bộ và kiểm soát hạn mức tìm kiếm (`10/60s` Guest, `20/60s` User).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `SearchReadRepository`: truy vấn chỉ đọc xuyên module (`searchSemanticCandidates`, `searchFullTextCandidates`, `findVisiblePostsByIds`), ghép `VisiblePostSql` (quyền hiển thị bài/tác giả/nhóm) và `FollowingScopeSql` (`forSearch()`).
- **Tầng thực thể (`Entities`):**
  - Các thực thể đọc từ các module gốc: `Post`, `User`, `UserWarningStatus` (kiểm tra hạn chế `HEAVY` còn hiệu lực), `Topic`, `Tag`, `Group`, `Follow`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class SearchController {
            -searchService: SearchService
            +searchPosts(q: String, topicId: Long, tag: String, time: SearchTimeRange, following: boolean, sort: SearchSort, cursor: String) SearchResponse
        }
    }

    namespace Service {
        class SearchService {
            <<interface>>
            +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String) SearchResponse
        }

        class SearchServiceImpl {
            -searchReadRepository: SearchReadRepository
            -searchRanking: SearchRanking
            -postCardAssembler: PostCardAssembler
            -entitySuggestService: EntitySuggestService
            -aiService: AiService
            -featureSwitchService: FeatureSwitchService
            -rateLimiter: InMemoryRateLimiter
            +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String) SearchResponse
        }

        class SearchRanking {
            +rank(candidates: List~CandidateRow~, sort: SearchSort) List~CandidateRow~
            +computeEngagementRaw(upvotes: int, comments: int) double
        }

        class PostCardAssembler {
            +assemble(rows: List~PostRow~, viewerId: Long) List~PostCardView~
            +buildSnippet(contentJson: String) String
        }

        class EntitySuggestService {
            <<interface>>
            +findSecondaryResults(rawQuery: String, viewerId: Long) SuggestResponse
        }

        class AiService {
            <<interface>>
            +embedQuery(queryText: String) Optional~float[]~
        }

        class FeatureSwitchService {
            <<interface>>
            +isAiOn(feature: SwitchName) boolean
        }

        class InMemoryRateLimiter {
            +check(key: String, rule: RateLimitRule) void
        }
    }

    namespace Repository {
        class SearchReadRepository {
            +searchSemanticCandidates(queryVec: float[], spec: SearchFilterSpec, viewerId: Long, limitPlusOne: int) List~CandidateRow~
            +searchFullTextCandidates(words: List~String~, spec: SearchFilterSpec, viewerId: Long, limitPlusOne: int) List~CandidateRow~
            +findVisiblePostsByIds(orderedIds: List~Long~, viewerId: Long) List~PostRow~
        }

        class VisiblePostSql {
            +predicate() String
        }

        class FollowingScopeSql {
            +forSearch() String
        }
    }

    namespace Entities {
        class Post {
            -id: Long
            -title: String
            -content: String
            -publishState: PublishState
            -modState: ModState
            -publishedAt: Instant
            -isAnonymous: boolean
            -embedding: float[]
        }

        class User {
            -id: Long
            -username: String
            -displayName: String
            -status: UserStatus
        }

        class UserWarningStatus {
            -userId: Long
            -warningCount: int
            -probationEndsAt: Instant
        }

        class Topic {
            -id: Long
            -name: String
            -deletedAt: Instant
        }

        class Tag {
            -id: Long
            -name: String
            -status: TagStatus
        }

        class Group {
            -id: Long
            -name: String
            -privacy: GroupPrivacy
            -modState: ModState
            -isDeleted: boolean
        }

        class Follow {
            -followerId: Long
            -followedUserId: Long
            -topicId: Long
        }
    }

    SearchController --> SearchService : ủy thác tìm bài
    SearchService <|.. SearchServiceImpl
    SearchServiceImpl --> SearchReadRepository : truy vấn ứng viên và trang bài
    SearchServiceImpl --> SearchRanking : chấm điểm và xếp Top 120
    SearchServiceImpl --> PostCardAssembler : dựng đoạn trích và thẻ bài
    SearchServiceImpl --> EntitySuggestService : lấy kết quả phụ
    SearchServiceImpl --> AiService : nhúng vector câu truy vấn
    SearchServiceImpl --> FeatureSwitchService : kiểm công tắc AI_SEARCH
    SearchServiceImpl --> InMemoryRateLimiter : kiểm hạn mức search
    SearchReadRepository ..> VisiblePostSql : áp điều kiện hiển thị bài
    SearchReadRepository ..> FollowingScopeSql : áp phạm vi Following
    SearchReadRepository ..> Post : truy vấn bài xuất bản
    SearchReadRepository ..> User : đọc trạng thái tác giả
    SearchReadRepository ..> UserWarningStatus : đọc trạng thái HEAVY
    SearchReadRepository ..> Topic : lọc Chủ đề
    SearchReadRepository ..> Tag : lọc Tag ACTIVE
    SearchReadRepository ..> Group : kiểm quyền xem nhóm
    SearchReadRepository ..> Follow : lọc nội dung đang theo dõi
    User "1" o-- "0..*" Post : tác giả bài viết
    User "1" o-- "0..1" UserWarningStatus : trạng thái hạn chế
    Group "0..1" o-- "0..*" Post : bài đăng trong nhóm
```

[![Biểu đồ lớp phía server — M06-02 tìm kiếm theo từ khóa](diagrams/M06-query-search-report-server-classes.svg)](diagrams/M06-query-search-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Truy vấn có từ khóa giữ tối đa Top 120 ứng viên theo `relevanceScore` trước khi sắp xếp theo `RELEVANCE`/`NEWEST`/`TOP`; giảm hạng `HEAVY ×0,5` áp dụng âm thầm chỉ khi `sort == RELEVANCE`; đoạn trích ≤ 150 ký tự không tô sáng (`BR-M06-18`); bài của tác giả `BANNED` vẫn hiện kèm nhãn, còn `DEACTIVATED`/`DELETED` bị loại; tải trang tiếp (`cursor != null`) không trừ hạn mức (`FR-M06-02.30`).
- **Ranh giới bất đồng bộ và hiệu năng:** Việc nhúng vector cho bài viết mới/sửa do `EmbeddingJob` (module `post`) thực hiện ở nền; `SearchServiceImpl` chỉ gọi đồng bộ `AiService.embedQuery(q)` **trước** khi mở kết nối DB chỉ đọc để tránh giữ connection DB trong lúc chờ OpenAI.
- **Xung đột & đề xuất thiết kế:** Tách `FollowingScopeSql.forSearch()` (giữ bài nhóm `PRIVATE` của thành viên theo `FR-M06-04.04` và `SC-M06-003` E10) khỏi `forFeed()` của M14; áp bộ lọc trước khi cắt Top 120 (`NOTE-M06-01`); chốt danh sách ID vào `CandidateSliceCursor` và lọc lại `VisiblePostSql` ở từng trang (`NOTE-M06-03`).

### 5.6.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.6.2` (không vẽ bộ lọc bảo mật chung hay các nhánh lỗi/ngoại lệ). Toàn bộ nhánh ô tìm trống (`idle`), rơi về full-text khi Guest / AI tắt / OpenAI lỗi sau 1 lần thử lại, popover mời đăng nhập của Guest (`guest-prompt`), chạm trần 120 bài (`end-cap`), không có bài (`no-result`), `429 RATE_LIMITED` (`error`), `401 TOKEN_EXPIRED` và ma trận kiểm chứng `SC-M06-002`/`SC-M06-003` được đặc tả đầy đủ trong [`detail.md`](detail.md#4-kịch-bản-tương-tác-chi-tiết) và [`M06_common/detail.md`](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

#### Phía client

Trình bày luồng chuẩn trên `SCR-M06-01` → `SCR-M06-02`: nhập từ khóa có chữ, ghi lịch sử cục bộ, điều hướng sang `/search?q=...`, tải 15 bài trang đầu kèm khối `"Kết quả khác"`, rồi cuộn xuống đáy `FeedList` tải thêm 15 bài kế tiếp qua `nextCursor`.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant SB as SearchBox
    participant HS as SearchHistoryStore
    participant P as SearchPage
    participant FL as FeedList
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server

    U->>SB: Nhập từ khóa "tích phân" và nhấn Enter
    SB->>SB: Chuẩn hóa q.trim()
    SB->>HS: record("tích phân")
    HS-->>SB: string[] (đã chèn lên đầu, tối đa 10 chuỗi)
    SB->>P: Điều hướng /search?q=t%C3%ADch%20ph%C3%A2n
    P->>A: searchPosts(params, cursor = null)
    A->>H: apiFetch('/search/posts', GET, params)
    H->>S: GET /api/v1/search/posts?q=t%C3%ADch%20ph%C3%A2n&sort=RELEVANCE
    S-->>H: 200 OK SearchResponse(posts[15], secondaryResults, nextCursor, capped)
    H-->>A: SearchResponse
    A-->>P: data(trang 1)
    P->>FL: Render SecondaryResultsCard, SearchFilterPanel và 15 PostCard đầu
    U->>FL: Cuộn xuống đáy FeedList để tải thêm
    FL->>P: onReachEnd()
    P->>A: searchPosts(params, nextCursor)
    A->>H: apiFetch('/search/posts', GET, { ...params, cursor })
    H->>S: GET /api/v1/search/posts?q=t%C3%ADch%20ph%C3%A2n&sort=RELEVANCE&cursor=...
    S-->>H: 200 OK SearchResponse(posts[15 kế], nextCursor mới, capped)
    H-->>A: SearchResponse
    A-->>P: data(trang kế tiếp)
    P->>FL: Nối thêm 15 PostCard vào cuối FeedList
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M06-02 tìm kiếm theo từ khóa](diagrams/M06-query-search-report-client-sequence.svg)](diagrams/M06-query-search-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhập từ khóa và gửi tìm kiếm:** Người dùng nhập chuỗi có chữ (ví dụ `"tích phân"`) vào `SearchBox` (`SCR-M06-01`) và nhấn phím `Enter`.
2. **Chuẩn hóa chuỗi nhập:** `SearchBox` thực hiện `q.trim()` để bỏ khoảng trắng thừa hai đầu trước khi lưu và gửi tìm.
3. **Ghi lịch sử tìm kiếm cục bộ:** `SearchBox` gọi `SearchHistoryStore.record("tích phân")` để lưu chuỗi vào `localStorage` ngay trước khi chuyển trang.
4. **Nhận danh sách lịch sử đã cập nhật:** `SearchHistoryStore` khử trùng, đẩy từ khóa lên vị trí đầu, giữ tối đa 10 chuỗi và trả mảng mới về `SearchBox`.
5. **Điều hướng sang trang kết quả tìm kiếm:** `SearchBox` chuyển trình duyệt sang `/search?q=t%C3%ADch%20ph%C3%A2n`, kích hoạt `SearchPage` (`SCR-M06-02`) đọc tham số từ URL.
6. **Gọi API tải trang kết quả đầu tiên:** `SearchPage` gọi `DiscoveryApi.searchPosts(params, cursor = null)` với `sort = RELEVANCE` mặc định và các bộ lọc hiện hành (nếu có).
7. **Ủy thác lớp gửi HTTP dùng chung:** `DiscoveryApi` chuyển yêu cầu `GET /search/posts` cùng tham số lọc và `AbortSignal` xuống `SharedApi.apiFetch`.
8. **Gửi request tìm kiếm trang 1 tới máy chủ:** `SharedApi` đính kèm token phiên hiện hành và gửi `GET /api/v1/search/posts?q=t%C3%ADch%20ph%C3%A2n&sort=RELEVANCE` sang `Server`.
9. **Nhận phản hồi trang 1 từ máy chủ:** `Server` trả `200 OK` kèm JSON `SearchResponse` chứa 15 `PostCardView` đầu tiên, khối `secondaryResults` (tối đa 3 mục/loại), chuỗi `nextCursor` và cờ `capped`.
10. **Giải mã `SearchResponse` trang 1:** `SharedApi` chuyển JSON thành `SearchResponse` trả về cho `DiscoveryApi`.
11. **Đẩy dữ liệu trang 1 về `SearchPage`:** `DiscoveryApi` cập nhật cache React Query và trả dữ liệu trang 1 lên `SearchPage`.
12. **Hiển thị kết quả hỗn hợp trên giao diện:** `SearchPage` render `SecondaryResultsCard` (các nhóm không rỗng), cột bộ lọc `SearchFilterPanel` và chuyển 15 thẻ bài đầu sang `FeedList` hiển thị bằng `PostCard`.
13. **Cuộn xuống cuối danh sách để tải thêm:** Người dùng cuộn `FeedList` chạm sentinel ở cuối trang 1.
14. **Thông báo chạm đáy về `SearchPage`:** `FeedList` gọi callback `onReachEnd()` yêu cầu tải lát bài kế tiếp.
15. **Gọi API tải trang tiếp theo bằng `nextCursor`:** `SearchPage` gọi `DiscoveryApi.searchPosts(params, nextCursor)` (lượt tải trang tiếp này không bị trừ hạn mức tần suất).
16. **Chuẩn bị request HTTP kèm con trỏ `cursor`:** `DiscoveryApi` ủy thác `SharedApi.apiFetch('/search/posts', GET, { ...params, cursor })`.
17. **Gửi request tải trang tiếp sang máy chủ:** `SharedApi` gửi `GET /api/v1/search/posts?q=t%C3%ADch%20ph%C3%A2n&sort=RELEVANCE&cursor=...` tới `Server`.
18. **Nhận 15 bài kế tiếp từ máy chủ:** `Server` trả `200 OK SearchResponse` gồm 15 bài kế tiếp từ danh sách ứng viên đã chốt, `nextCursor` mới và cờ `capped`.
19. **Giải mã `SearchResponse` trang kế tiếp:** `SharedApi` parse JSON trả `SearchResponse` cho `DiscoveryApi`.
20. **Trả trang dữ liệu mới về `SearchPage`:** `DiscoveryApi` ghép trang mới vào danh sách phân trang của `SearchPage`.
21. **Nối thêm 15 thẻ bài vào cuối `FeedList`:** `SearchPage` truyền danh sách đã ghép để `FeedList` nối thêm 15 `PostCard` mới mà không mất vị trí cuộn đang xem.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Tìm kiếm trang đầu bằng AI ngữ nghĩa (`GET /api/v1/search/posts`, `cursor == null`)

Trình bày luồng chuẩn cho người dùng đã đăng nhập khi `AI_ENABLED` và `AI_SEARCH` đều bật (giả định request đã vượt bộ lọc bảo mật chung): kiểm tra hạn mức tìm kiếm, gọi nhúng vector đồng bộ trước khi mở kết nối DB chỉ đọc, truy vấn ứng viên ngữ nghĩa `LIMIT 121`, chấm điểm xếp hạng Top 120, lắp ráp 15 thẻ bài đầu và lấy khối `"Kết quả khác"`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as SearchController
    participant S as SearchServiceImpl
    participant L as InMemoryRateLimiter
    participant FS as FeatureSwitchService
    participant AI as AiService
    participant R as SearchReadRepository
    participant RK as SearchRanking
    participant AS as PostCardAssembler
    participant SG as EntitySuggestService

    HTTP->>C: GET /api/v1/search/posts?q=tich+phan&sort=RELEVANCE
    C->>C: Lấy viewerId, clientIp và đóng gói SearchCriteria
    C->>S: searchPosts(criteria, viewerId, clientIp)
    S->>L: check(key, rule) (User 20/60s)
    L-->>S: void (trong ngưỡng cho phép)
    S->>FS: isAiOn(AI_SEARCH)
    FS-->>S: true (AI_ENABLED và AI_SEARCH đều bật)
    Note over S,AI: Gọi đồng bộ trước khi mở DB connection, không ghi ai_decision_logs
    S->>AI: embedQuery(normalizedQ)
    AI-->>S: Optional.of(float[1536])
    Note over S: Mở @Transactional(readOnly = true)
    S->>R: searchSemanticCandidates(queryVec, filterSpec, viewerId, 121)
    R-->>S: List~CandidateRow~ (tối đa 121 ứng viên khớp VisiblePostSql và bộ lọc)
    S->>S: Tính capped = (size > 120) và cắt tập ứng viên còn Top 120
    S->>RK: rank(top120, RELEVANCE)
    RK-->>S: List~CandidateRow~ (0.8*relevance + 0.2*engagement, HEAVY x0.5)
    S->>R: findVisiblePostsByIds(first15Ids, viewerId)
    R-->>S: List~PostRow~ (chi tiết 15 bài trang đầu)
    S->>AS: assemble(first15Rows, viewerId)
    AS-->>S: List~PostCardView~ (snippet <= 150 ký tự, tác giả, Chủ đề, Tag)
    S->>SG: findSecondaryResults(normalizedQ, viewerId)
    SG-->>S: SuggestResponse (0..3 mục mỗi loại, không trừ hạn mức gợi ý)
    S->>S: Mã hóa CandidateSliceCursor (nextCursor) và tạo SearchResponse
    S-->>C: SearchResponse
    C-->>HTTP: 200 OK SearchResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tìm kiếm trang đầu bằng AI ngữ nghĩa](diagrams/M06-query-search-report-server-firstpage-sequence.svg)](diagrams/M06-query-search-report-server-firstpage-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tìm bài trang 1:** `Client` gửi `GET /api/v1/search/posts?q=tich+phan&sort=RELEVANCE` tới `SearchController` (đã qua bộ lọc bảo mật chung).
2. **Trích xuất ngữ cảnh và dựng `SearchCriteria`:** `SearchController` lấy `viewerId` từ phiên, lấy `clientIp` và đóng gói các tham số lọc/sắp xếp vào `SearchCriteria` (`cursor = null`).
3. **Ủy thác tìm kiếm xuống `SearchServiceImpl`:** `SearchController` gọi `SearchServiceImpl.searchPosts(criteria, viewerId, clientIp)`.
4. **Kiểm tra hạn mức tìm kiếm:** `SearchServiceImpl` gọi `InMemoryRateLimiter.check(key, rule)` với ngưỡng `20 lượt/60s` cho tài khoản đã đăng nhập (hoặc `10 lượt/60s` theo IP với Guest).
5. **Xác nhận trong hạn mức cho phép:** `InMemoryRateLimiter` ghi nhận lượt tìm mới vào cửa sổ trượt 60 giây và trả quyền tiếp tục cho `SearchServiceImpl`.
6. **Kiểm tra cặp công tắc AI tìm kiếm:** `SearchServiceImpl` hỏi `FeatureSwitchService.isAiOn(AI_SEARCH)` để xác định cả `AI_ENABLED` và `AI_SEARCH` đều đang bật.
7. **Nhận xác nhận AI tìm kiếm đang hoạt động:** `FeatureSwitchService` trả `true`.
8. **Nhúng vector câu truy vấn đồng bộ trước khi mở kết nối DB:** `SearchServiceImpl` gọi `AiService.embedQuery(normalizedQ)` (chạy ngoài giao dịch DB để không giữ connection DB trong lúc chờ mạng ngoài, và không lưu từ khóa vào `ai_decision_logs`).
9. **Nhận vector ngữ nghĩa 1536 chiều:** `AiService` trả `Optional.of(float[1536])` đại diện cho ngữ nghĩa câu truy vấn.
10. **Truy vấn tập ứng viên ngữ nghĩa trên PostgreSQL:** `SearchServiceImpl` mở giao dịch chỉ đọc `@Transactional(readOnly = true)` và gọi `SearchReadRepository.searchSemanticCandidates(queryVec, filterSpec, viewerId, 121)` (áp dụng `VisiblePostSql`, `FollowingScopeSql.forSearch()` và các bộ lọc hiện hành, lấy `LIMIT 121` để phát hiện vượt trần 120).
11. **Nhận tập `CandidateRow` ứng viên:** `SearchReadRepository` trả tối đa 121 bản ghi `CandidateRow` kèm điểm `relevanceScore`, số upvote/bình luận và cờ `authorHeavyRestricted`.
12. **Xác định cờ trần 120 bài (`capped`) và cắt Top 120:** `SearchServiceImpl` đặt `capped = (rows.size() > 120)` và giữ lại tối đa 120 ứng viên có `relevanceScore` cao nhất.
13. **Chấm điểm tổng hợp và xếp hạng Top 120:** `SearchServiceImpl` gọi `SearchRanking.rank(top120, RELEVANCE)` chuẩn hóa min-max `engagementRaw = 2*ln(1+upvotes) + ln(1+comments)`, tính `finalScore = 0.8*relevance + 0.2*engagement` và nhân âm thầm `0.5` cho tác giả đang bị hạn chế `HEAVY`.
14. **Nhận danh sách ứng viên đã sắp thứ tự cuối cùng:** `SearchRanking` trả về `List<CandidateRow>` đã xếp hạng theo `finalScore DESC, relevanceScore DESC, publishedAt DESC, id DESC`.
15. **Đọc chi tiết 15 bài đầu tiên:** `SearchServiceImpl` cắt tối đa 15 ID đầu và gọi `SearchReadRepository.findVisiblePostsByIds(first15Ids, viewerId)` để nạp đầy đủ tiêu đề, nội dung, nhóm và bộ đếm.
16. **Nhận 15 bản ghi `PostRow` trang đầu:** `SearchReadRepository` trả `List<PostRow>` giữ nguyên thứ tự xếp hạng đã chốt.
17. **Lắp ráp thẻ bài viết (`PostCardView`):** `SearchServiceImpl` gọi `PostCardAssembler.assemble(first15Rows, viewerId)` cắt đoạn trích ≤ 150 ký tự không tô sáng, ghép thông tin tác giả/Chủ đề/Tag theo lô, ẩn tác giả bài ẩn danh và gắn `authorBanned` nếu tác giả bị khóa.
18. **Nhận danh sách 15 `PostCardView` hoàn chỉnh:** `PostCardAssembler` trả `List<PostCardView>` cho `SearchServiceImpl`.
19. **Lấy khối `"Kết quả khác"` (Secondary Results):** `SearchServiceImpl` gọi `EntitySuggestService.findSecondaryResults(normalizedQ, viewerId)` tái sử dụng truy vấn gợi ý 4 nhóm thực thể nhưng **không** trừ hạn mức `suggest:*`.
20. **Nhận `SuggestResponse` kết quả phụ:** `EntitySuggestService` trả tối đa 3 mục mỗi loại `User`, `Tag`, `Topic`, `Group`.
21. **Đóng gói `SearchResponse` và con trỏ `nextCursor`:** `SearchServiceImpl` mã hóa danh sách ID còn lại cùng `offset = 15` và cờ `capped` vào `CandidateSliceCursor` (`nextCursor`), dựng `SearchResponse(posts, secondaryResults, nextCursor, capped)` và kết thúc giao dịch chỉ đọc.
22. **Trả kết quả về controller:** `SearchServiceImpl` trả `SearchResponse` cho `SearchController`.
23. **Phản hồi `200 OK` về trình duyệt:** `SearchController` trả JSON `SearchResponse` mã `200 OK` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Tải trang tiếp theo bằng con trỏ ứng viên (`GET /api/v1/search/posts`, `cursor != null`)

Trình bày luồng chuẩn khi người dùng cuộn xuống đáy `FeedList` để tải 15 bài kế tiếp: bỏ qua `InMemoryRateLimiter` (`FR-M06-02.30`), giải mã lát ID đã chốt trong `CandidateSliceCursor`, lọc lại quyền hiển thị qua `VisiblePostSql` và lắp ráp `PostCardView`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as SearchController
    participant S as SearchServiceImpl
    participant R as SearchReadRepository
    participant AS as PostCardAssembler

    HTTP->>C: GET /api/v1/search/posts?q=tich+phan&sort=RELEVANCE&cursor=...
    C->>C: Lấy viewerId và đóng gói SearchCriteria (cursor != null)
    C->>S: searchPosts(criteria, viewerId, clientIp)
    Note over S: Bỏ qua InMemoryRateLimiter (FR-M06-02.30) và mở @Transactional(readOnly = true)
    S->>S: Giải mã CandidateSliceCursor (orderedIds, offset, capped) và cắt 15 ID kế
    S->>R: findVisiblePostsByIds(slice15Ids, viewerId)
    R-->>S: List~PostRow~ (lọc lại qua VisiblePostSql)
    S->>AS: assemble(rows, viewerId)
    AS-->>S: List~PostCardView~
    S->>S: Tạo nextCursor mới và đóng gói SearchResponse (secondaryResults = null)
    S-->>C: SearchResponse
    C-->>HTTP: 200 OK SearchResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — tải trang tiếp theo bằng candidate cursor](diagrams/M06-query-search-report-server-nextpage-sequence.svg)](diagrams/M06-query-search-report-server-nextpage-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tải trang kế tiếp:** `Client` gửi `GET /api/v1/search/posts?q=tich+phan&sort=RELEVANCE&cursor=...` kèm chuỗi `cursor` nhận từ trang trước tới `SearchController`.
2. **Đóng gói tiêu chí phân trang:** `SearchController` trích xuất `viewerId` từ phiên hiện tại và dựng `SearchCriteria` mang `cursor != null`.
3. **Ủy thác tải trang kế xuống `SearchServiceImpl`:** `SearchController` gọi `SearchServiceImpl.searchPosts(criteria, viewerId, clientIp)`. Dịch vụ **bỏ qua kiểm tra `InMemoryRateLimiter`** theo `FR-M06-02.30` và mở giao dịch chỉ đọc `@Transactional(readOnly = true)`.
4. **Giải mã con trỏ `CandidateSliceCursor` và cắt 15 ID tiếp theo:** `SearchServiceImpl` đọc `orderedIds`, `offset` và cờ `capped` đã chốt từ trang 1 (tránh trôi thứ tự khi dữ liệu thay đổi đồng thời) rồi cắt lát tối đa 15 ID bắt đầu từ `offset`.
5. **Đọc chi tiết lát 15 bài tiếp theo kèm kiểm tra lại quyền xem:** `SearchServiceImpl` gọi `SearchReadRepository.findVisiblePostsByIds(slice15Ids, viewerId)` để nạp dữ liệu mới nhất của các bài đó.
6. **Nhận danh sách `PostRow` còn hợp lệ:** `SearchReadRepository` áp lại `VisiblePostSql` (tự động loại bài vừa bị ẩn/xóa giữa phiên cuộn) và trả về các `PostRow` theo đúng thứ tự xếp hạng đã chốt.
7. **Lắp ráp 15 thẻ bài viết:** `SearchServiceImpl` gọi `PostCardAssembler.assemble(rows, viewerId)` dựng đoạn trích ≤ 150 ký tự, ghép tác giả/Chủ đề/Tag theo lô và gắn nhãn tác giả `BANNED` nếu có.
8. **Nhận danh sách `PostCardView` trang kế tiếp:** `PostCardAssembler` trả `List<PostCardView>` về `SearchServiceImpl`.
9. **Đóng gói `SearchResponse` cho trang kế:** `SearchServiceImpl` tạo `nextCursor` mới nếu vẫn còn ID phía sau (hoặc `null` nếu đã hết lát cuối), đặt `secondaryResults = null` (client giữ nguyên khối từ trang 1) và giữ nguyên cờ `capped`.
10. **Trả kết quả về controller:** Giao dịch chỉ đọc kết thúc; `SearchServiceImpl` trả `SearchResponse` cho `SearchController`.
11. **Phản hồi `200 OK` về trình duyệt:** `SearchController` trả JSON `SearchResponse` mã `200 OK` cho `Client` để nối thêm 15 bài mới vào cuối `FeedList`.

<!-- sequence-steps:authored:end -->
