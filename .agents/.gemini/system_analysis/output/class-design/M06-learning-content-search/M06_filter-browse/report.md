<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-03 — Duyệt bài theo bộ lọc / Trang Chủ đề–Tag. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 3: Duyệt bài theo bộ lọc / Trang Chủ đề–Tag)

- **Tác nhân:** Mọi vai trò (`ACT-001` Guest, `ACT-002` User, `ACT-003` Mod / Admin). Guest duyệt được toàn bộ bài công khai khớp bộ lọc; bấm nút Theo dõi Chủ đề sẽ chuyển sang `/login?next=...`, bấm `Chỉ nội dung đang theo dõi` sẽ mở `GuestLoginPromptPopover`.
- **Kích hoạt và phạm vi:** Người dùng mở trang bài viết của một Chủ đề (`/search?topic={id}`), trang bài của một Tag (`/search?tag={name}`), hoặc chọn ít nhất 1 bộ lọc trên `SCR-M06-02` khi từ khóa rỗng (`q=""`, `SC-M06-003` E15–E20, E23–E26, artboard `SCR-M06-02--long`, `UC-M06-004`, `FR-M06-04`).
- **Kết quả nghiệp vụ:** Liệt kê liên tục toàn bộ bài viết khớp bộ lọc bằng phân trang keyset (15 bài/lượt, **không** giới hạn trần 120 bài, `capped = false`); **không** gọi AI, **không** trả khối `"Kết quả khác"`, **không** có tùy chọn sắp xếp `Liên quan` (mặc định `Mới nhất`, đổi được `Nhiều upvote nhất`), **không** ghi lịch sử cục bộ; khi lọc đúng 1 Chủ đề thì hiển thị thanh tiêu đề `TopicHeaderBar` kèm số người theo dõi và nút theo dõi/bỏ theo dõi đồng bộ module `interaction` (M07).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M06 v1.5](../../../../../../../docs/specs/fr/FR-M06.md), đặc tả use case [US-M06 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M06.md), kịch bản [SC-M06 (Đang soạn)](../../../../../../../docs/specs/scenarios/M06/SC-M06.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Thiết kế dùng chung M06 (`M06_common/detail.md`)](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể M06-03 theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung (`UserLayout`, `AuthSession`, `GuestLoginPromptPopover`, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `ClientIpResolver`, `CurrentUser`, `BusinessTime`, `Cursors`, `DiscoveryLimits`) được đặc tả đầy đủ trong [`detail.md`](detail.md#2-thiết-kế-chi-tiết-phía-client) và [`M06_common/detail.md`](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng duyệt bài theo bộ lọc và Trang Chủ đề–Tag được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `SearchPage` (`SCR-M06-02`): xác định chế độ duyệt `isFilterBrowseMode` (`q` rỗng và có ≥ 1 bộ lọc), ẩn `SecondaryResultsCard` cùng công tắc `"Tìm kiếm thông minh"`, thu gọn hộp Sắp xếp còn `Mới nhất`/`Nhiều upvote nhất` và điều phối phân trang keyset vô hạn.
  - `TopicHeaderBar` và `TopicFollowButton`: hiển thị tiêu đề Chủ đề, số người theo dõi và nút `Theo dõi`/`Đang theo dõi` khi lọc đúng 1 Chủ đề (`SCR-M06-02--long`).
  - `SearchFilterPanel`: cột bộ lọc bên phải (Chủ đề, Tag `ACTIVE`, Thời gian, `Chỉ nội dung đang theo dõi`, nút `"Xóa bộ lọc"`).
  - `FeedList` và `PostCard`: danh sách bài viết cuộn vô hạn (không bao giờ hiện dòng `end-cap`) cùng thẻ hiển thị từng bài viết.
- **Tầng gọi API (`API`):**
  - `DiscoveryApi`: cung cấp hàm chỉ đọc `searchPosts(params, cursor?, signal?)` để duyệt danh sách bài viết theo bộ lọc.
  - `InteractionApi` (ranh giới M07): cung cấp `followTopic(topicId)` và `unfollowTopic(topicId)` cho thao tác ghi/xóa theo dõi Chủ đề.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gọi backend, gắn token xác thực và giải mã phản hồi.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `SearchParams`: bộ lọc và tiêu chí sắp xếp đồng bộ URL (`topicId`, `tag`, `time`, `following`, `sort`).
  - `SearchResponse`: kết quả một trang duyệt bài (`posts`, `nextCursor`, `capped = false`, `activeTopic`).
  - `TopicHeaderView` và `PostCardView`: mô hình tiêu đề Chủ đề (`id`, `name`, `followerCount`, `following`) và mô hình thẻ bài viết.

```mermaid
classDiagram
    direction TB

    namespace View {
        class SearchPage {
            +topicId: number
            +tagName: string
            +timeRange: SearchTimeRange
            +followingOnly: boolean
            +sort: SearchSort
            +onFilterChange(patch: SearchParams) void
            +onSortChange(sort: SearchSort) void
            +onClearFilters() void
            +onLoadMore() void
        }

        class TopicHeaderBar {
            +topic: TopicHeaderView
        }

        class TopicFollowButton {
            +topicId: number
            +following: boolean
            +isPending: boolean
            +onToggle() void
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
            +onReachEnd() void
        }

        class PostCard {
            +post: PostCardView
            +showGroup: boolean
        }
    }

    namespace API {
        class DiscoveryApi {
            +searchPosts(params: SearchParams, cursor?: string, signal?: AbortSignal) Promise~SearchResponse~
        }

        class InteractionApi {
            +followTopic(topicId: number) Promise~void~
            +unfollowTopic(topicId: number) Promise~void~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class SearchParams {
            +topicId: number
            +tag: string
            +time: SearchTimeRange
            +following: boolean
            +sort: SearchSort
        }

        class SearchResponse {
            +posts: PostCardView[]
            +nextCursor: string
            +capped: boolean
            +activeTopic: TopicHeaderView
        }

        class TopicHeaderView {
            +id: number
            +name: string
            +followerCount: number
            +following: boolean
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
    }

    SearchPage *-- TopicHeaderBar : hiển thị khi lọc 1 Chủ đề
    TopicHeaderBar *-- TopicFollowButton : gắn nút theo dõi Chủ đề
    SearchPage *-- SearchFilterPanel : hiển thị cột bộ lọc
    SearchPage *-- FeedList : hiển thị danh sách bài keyset
    FeedList *-- PostCard : hiển thị từng thẻ bài
    SearchPage ..> DiscoveryApi : tải trang đầu và cuộn keyset
    SearchPage ..> SearchParams : đồng bộ URL query params
    TopicFollowButton ..> InteractionApi : gửi lệnh theo dõi Chủ đề
    DiscoveryApi ..> SharedApi : gửi GET qua apiFetch
    InteractionApi ..> SharedApi : gửi POST hoặc DELETE qua apiFetch
    DiscoveryApi ..> SearchResponse : trả kết quả duyệt bài
    SearchResponse *-- PostCardView : 0..15 thẻ bài mỗi trang
    SearchResponse o-- TopicHeaderView : 0..1 tiêu đề Chủ đề
```

[![Biểu đồ lớp phía client — M06-03 duyệt bài theo bộ lọc và Trang Chủ đề–Tag](diagrams/M06-filter-browse-report-client-classes.svg)](diagrams/M06-filter-browse-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + `JdbcClient` / JPA theo `ARCH-001` v0.5 §5.16) được tổ chức thành **4 tầng**, giữ module `discovery` thuần túy chỉ đọc và tách thao tác ghi theo dõi Chủ đề sang module `interaction` (M07):

- **Tầng giao tiếp API (`Controller`):**
  - `SearchController` (`/api/v1/search`): tiếp nhận `searchPosts(...)` khi `q` rỗng và có ≥ 1 bộ lọc.
  - `FollowController` (`/api/v1/topics`, ranh giới M07): tiếp nhận `followTopic(topicId)` và `unfollowTopic(topicId)` từ `TopicFollowButton`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `SearchService` / `SearchServiceImpl`: chạy nhánh `browseByFilters` trong `@Transactional(readOnly = true)` — chỉ kiểm hạn mức khi `cursor == null`, chuẩn hóa `sort` về `NEWEST`/`TOP`, không gọi AI/Ranking/Secondary, đặt `capped = false`.
  - `PostCardAssembler`: cắt đoạn trích ≤ 150 ký tự không tô sáng và lắp ráp thẻ bài viết theo lô.
  - `InMemoryRateLimiter`: kiểm soát hạn mức lượt mở trang / đổi bộ lọc (`10/60s` Guest, `20/60s` User) và bỏ qua khi cuộn trang kế (`cursor != null`).
  - `FollowService` / `FollowServiceImpl` (ranh giới M07): thực thi ghi/xóa bản ghi theo dõi Chủ đề có tính idempotent.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `SearchReadRepository`: chạy truy vấn keyset `browsePostsByKeyset(..., LIMIT 16)` ghép `VisiblePostSql` và `FollowingScopeSql.forSearch()`, cùng `findTopicHeader(topicId, viewerId)` đọc số người theo dõi và trạng thái theo dõi Chủ đề.
  - `FollowRepository` (ranh giới M07): lưu/xóa bản ghi bảng `follows`.
- **Tầng thực thể (`Entities`):**
  - `Post`, `Topic`, `Tag`, `Group`, `Follow` và `User`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class SearchController {
            -searchService: SearchService
            +searchPosts(q: String, topicId: Long, tag: String, time: SearchTimeRange, following: boolean, sort: SearchSort, cursor: String) SearchResponse
        }

        class FollowController {
            -followService: FollowService
            +followTopic(topicId: long) void
            +unfollowTopic(topicId: long) void
        }
    }

    namespace Service {
        class SearchService {
            <<interface>>
            +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String) SearchResponse
        }

        class SearchServiceImpl {
            -searchReadRepository: SearchReadRepository
            -postCardAssembler: PostCardAssembler
            -rateLimiter: InMemoryRateLimiter
            +searchPosts(criteria: SearchCriteria, viewerId: Long, clientIp: String) SearchResponse
        }

        class PostCardAssembler {
            +assemble(rows: List~PostRow~, viewerId: Long) List~PostCardView~
            +buildSnippet(contentJson: String) String
        }

        class InMemoryRateLimiter {
            +check(key: String, rule: RateLimitRule) void
        }

        class FollowService {
            <<interface>>
            +followTopic(userId: long, topicId: long) void
            +unfollowTopic(userId: long, topicId: long) void
        }

        class FollowServiceImpl {
            -followRepository: FollowRepository
            +followTopic(userId: long, topicId: long) void
            +unfollowTopic(userId: long, topicId: long) void
        }
    }

    namespace Repository {
        class SearchReadRepository {
            +browsePostsByKeyset(spec: SearchFilterSpec, sort: SearchSort, keyset: KeysetPosition, viewerId: Long, limitPlusOne: int) List~PostRow~
            +findTopicHeader(topicId: long, viewerId: Long) Optional~TopicHeaderView~
        }

        class VisiblePostSql {
            +predicate() String
        }

        class FollowingScopeSql {
            +forSearch() String
        }

        class FollowRepository {
            <<interface>>
            +saveFollowTopic(userId: long, topicId: long) Follow
            +deleteFollowTopic(userId: long, topicId: long) void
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
            -followedAt: Instant
        }

        class User {
            -id: Long
            -username: String
            -displayName: String
            -status: UserStatus
        }
    }

    SearchController --> SearchService : ủy thác duyệt bài
    SearchService <|.. SearchServiceImpl
    SearchServiceImpl --> SearchReadRepository : truy vấn keyset và tiêu đề Chủ đề
    SearchServiceImpl --> PostCardAssembler : dựng thẻ bài viết
    SearchServiceImpl --> InMemoryRateLimiter : kiểm hạn mức khi cursor null
    SearchReadRepository ..> VisiblePostSql : áp điều kiện hiển thị bài
    SearchReadRepository ..> FollowingScopeSql : áp phạm vi Following
    SearchReadRepository ..> Post : đọc bài xuất bản
    SearchReadRepository ..> Topic : lọc Chủ đề và tiêu đề
    SearchReadRepository ..> Tag : lọc Tag ACTIVE
    SearchReadRepository ..> Group : kiểm quyền xem nhóm
    SearchReadRepository ..> Follow : đếm theo dõi và lọc Following
    SearchReadRepository ..> User : đọc trạng thái tác giả
    FollowController --> FollowService : ranh giới M07 theo dõi Chủ đề
    FollowService <|.. FollowServiceImpl
    FollowServiceImpl --> FollowRepository : ghi hoặc xóa theo dõi
    FollowRepository ..> Follow : lưu trữ
    User "1" o-- "0..*" Post : tác giả bài viết
    User "1" o-- "0..*" Follow : người theo dõi
    Topic "0..1" o-- "0..*" Follow : Chủ đề được theo dõi
```

[![Biểu đồ lớp phía server — M06-03 duyệt bài theo bộ lọc và Trang Chủ đề–Tag](diagrams/M06-filter-browse-report-server-classes.svg)](diagrams/M06-filter-browse-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Khi `q` rỗng và có bộ lọc, hệ thống tuyệt đối không gọi `AiService`, không trả kết quả phụ, không giới hạn 120 bài (`capped = false`), không áp giảm hạng `HEAVY` (vì không có chế độ `RELEVANCE`) và không ghi lịch sử tìm kiếm cục bộ; Tag `DISABLED` không bao giờ trả bài.
- **Đề xuất thiết kế đã ghi nhận:** Bổ sung trường `activeTopic: TopicHeaderView?` trong `SearchResponse` khi lọc đúng 1 Chủ đề để khớp artboard `SCR-M06-02--long` (`"46 người theo dõi"` + `TopicFollowButton`, giải quyết sai lệch UI–ARCH #1); dùng phân trang keyset với khóa hòa cuối `id DESC` (`NOTE-M06-03`).
- **Tách ranh giới module:** Module `discovery` giữ thuần túy chỉ đọc (`ARCH-001` §5.16); lệnh theo dõi/bỏ theo dõi Chủ đề trên `TopicHeaderBar` gọi thẳng `FollowController` của module `interaction` (M07).

### 5.6.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.6.2` (không vẽ bộ lọc bảo mật chung hay các nhánh lỗi/ngoại lệ). Toàn bộ nhánh Guest bấm `TopicFollowButton` chuyển `/login?next=...`, Guest bấm `Chỉ nội dung đang theo dõi` mở `GuestLoginPromptPopover`, bấm `"Xóa bộ lọc"` quay về `idle`, danh sách bài rỗng, `429 RATE_LIMITED`, `401 TOKEN_EXPIRED` và ma trận kiểm chứng `SC-M06-003` được đặc tả chi tiết trong [`detail.md`](detail.md#4-kịch-bản-tương-tác-chi-tiết) và [`M06_common/detail.md`](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

#### Phía client

Trình bày luồng chuẩn trên `SCR-M06-02--long`: người dùng đã đăng nhập mở trang Chủ đề `/search?topic=1`, tải 15 bài mới nhất cùng `TopicHeaderBar`, bấm nút `Theo dõi` trên `TopicFollowButton` (gọi M07), rồi cuộn xuống đáy `FeedList` tải tiếp 15 bài kế bằng keyset cursor không giới hạn 120 bài.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as SearchPage
    participant TH as TopicHeaderBar
    participant FB as TopicFollowButton
    participant FL as FeedList
    participant A as DiscoveryApi
    participant IA as InteractionApi
    participant H as SharedApi
    participant S as Server

    U->>P: Mở trang Chủ đề /search?topic=1 (q rỗng)
    P->>P: Xác định isFilterBrowseMode = true, giữ sort NEWEST/TOP
    P->>A: searchPosts({ topicId: 1, sort: NEWEST }, cursor = null)
    A->>H: apiFetch('/search/posts', GET, { topicId: 1, sort: NEWEST })
    H->>S: GET /api/v1/search/posts?topicId=1&sort=NEWEST
    S-->>H: 200 OK SearchResponse(posts[15], nextCursor, capped=false, activeTopic)
    H-->>A: SearchResponse
    A-->>P: data(trang 1)
    P->>TH: Render TopicHeaderBar (tên Chủ đề, followerCount, TopicFollowButton)
    P->>FL: Render 15 PostCard đầu tiên (ẩn SecondaryResultsCard và Switch AI)
    U->>FB: Bấm nút Theo dõi Chủ đề trên TopicHeaderBar
    FB->>IA: followTopic(1)
    IA->>H: apiFetch('/topics/1/follow', POST)
    H->>S: POST /api/v1/topics/1/follow
    S-->>H: 204 No Content
    H-->>IA: void
    IA-->>FB: Cập nhật following = true và tăng followerCount
    U->>FL: Cuộn xuống đáy FeedList để tải thêm (không giới hạn 120 bài)
    FL->>P: onReachEnd()
    P->>A: searchPosts({ topicId: 1, sort: NEWEST }, keysetCursor)
    A->>H: apiFetch('/search/posts', GET, { topicId: 1, sort: NEWEST, cursor })
    H->>S: GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...
    S-->>H: 200 OK SearchResponse(posts[15 kế], nextCursor mới, capped=false)
    H-->>A: SearchResponse
    A-->>P: data(trang kế tiếp)
    P->>FL: Nối thêm 15 PostCard vào cuối FeedList
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M06-03 duyệt bài theo bộ lọc và Trang Chủ đề](diagrams/M06-filter-browse-report-client-sequence.svg)](diagrams/M06-filter-browse-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang Chủ đề với từ khóa rỗng:** Người dùng mở `/search?topic=1` (từ gợi ý Chủ đề, thanh điều hướng hoặc thẻ Chủ đề trên bài viết) trên `SearchPage` (`SCR-M06-02`).
2. **Kích hoạt chế độ duyệt theo bộ lọc (`isFilterBrowseMode`):** `SearchPage` nhận biết `q` rỗng và `topicId = 1`, lập tức đặt `isFilterBrowseMode = true`, loại tùy chọn `Liên quan` khỏi hộp Sắp xếp (giữ mặc định `NEWEST`, cho phép đổi `TOP`) và không ghi lịch sử tìm kiếm.
3. **Yêu cầu tải trang 1 của Chủ đề:** `SearchPage` gọi `DiscoveryApi.searchPosts({ topicId: 1, sort: NEWEST }, cursor = null)`.
4. **Ủy thác lớp gửi HTTP dùng chung:** `DiscoveryApi` chuyển yêu cầu `GET /search/posts` kèm tham số lọc xuống `SharedApi.apiFetch`.
5. **Gửi request duyệt bài sang máy chủ:** `SharedApi` gắn token xác thực và gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST` tới `Server`.
6. **Nhận kết quả trang 1 kèm thông tin tiêu đề Chủ đề:** `Server` trả `200 OK` chứa 15 `PostCardView`, keyset `nextCursor`, `capped = false`, `secondaryResults = null` và đối tượng `activeTopic` (`id`, `name`, `followerCount`, `following`).
7. **Giải mã `SearchResponse`:** `SharedApi` parse JSON trả `SearchResponse` cho `DiscoveryApi`.
8. **Đẩy dữ liệu trang 1 về `SearchPage`:** `DiscoveryApi` cập nhật cache React Query và trả dữ liệu trang 1 cho `SearchPage`.
9. **Hiển thị thanh tiêu đề Chủ đề (`TopicHeaderBar`):** `SearchPage` truyền `activeTopic` vào `TopicHeaderBar` để hiển thị tên Chủ đề, số người theo dõi và gắn `TopicFollowButton` đúng với `SCR-M06-02--long`.
10. **Hiển thị danh sách 15 bài viết đầu:** `SearchPage` truyền 15 thẻ bài vào `FeedList` (`PostCard`), đồng thời ẩn hoàn toàn `SecondaryResultsCard` và công tắc `"Tìm kiếm thông minh"`.
11. **Bấm nút theo dõi Chủ đề:** Người dùng đã đăng nhập bấm `TopicFollowButton` để theo dõi Chủ đề đang duyệt.
12. **Gọi hàm nghiệp vụ theo dõi ở tầng API M07:** `TopicFollowButton` gọi `InteractionApi.followTopic(1)` (tách riêng khỏi `DiscoveryApi` chỉ đọc).
13. **Chuẩn bị lệnh `POST` theo dõi Chủ đề:** `InteractionApi` gọi `SharedApi.apiFetch('/topics/1/follow', POST)`.
14. **Gửi lệnh theo dõi sang máy chủ:** `SharedApi` gửi `POST /api/v1/topics/1/follow` kèm Bearer token tới `Server`.
15. **Nhận xác nhận thành công `204 No Content`:** `Server` lưu liên kết theo dõi Chủ đề và trả `204 No Content`.
16. **Trả kết quả hoàn tất về `InteractionApi`:** `SharedApi` giải quyết Promise `void` cho `InteractionApi`.
17. **Cập nhật trạng thái nút và số người theo dõi:** `InteractionApi` báo thành công để `TopicFollowButton` đổi nhãn sang `"Đang theo dõi"` (`following = true`) và cập nhật tăng `followerCount` trên `TopicHeaderBar`.
18. **Cuộn xuống cuối danh sách để tải thêm:** Người dùng cuộn `FeedList` chạm sentinel cuối trang (có thể tiếp tục vượt qua mốc 120 bài vì không có trần kết quả).
19. **Báo chạm đáy về `SearchPage`:** `FeedList` gọi `onReachEnd()` yêu cầu tải lát 15 bài kế tiếp.
20. **Gọi API tải trang tiếp bằng `keysetCursor`:** `SearchPage` gọi `DiscoveryApi.searchPosts({ topicId: 1, sort: NEWEST }, keysetCursor)` (không bị trừ hạn mức tìm kiếm).
21. **Chuẩn bị request HTTP kèm keyset cursor:** `DiscoveryApi` gọi `SharedApi.apiFetch('/search/posts', GET, { topicId: 1, sort: NEWEST, cursor })`.
22. **Gửi request tải trang kế sang máy chủ:** `SharedApi` gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST&cursor=...` tới `Server`.
23. **Nhận 15 bài kế tiếp (`capped = false`):** `Server` trả `200 OK SearchResponse` gồm 15 bài tiếp theo và keyset `nextCursor` mới.
24. **Giải mã `SearchResponse` trang kế:** `SharedApi` parse JSON trả `SearchResponse` về `DiscoveryApi`.
25. **Đẩy trang mới về `SearchPage`:** `DiscoveryApi` nối trang mới vào cache phân trang của `SearchPage`.
26. **Nối thêm 15 `PostCard` liên tục vào `FeedList`:** `SearchPage` truyền danh sách mở rộng cho `FeedList` hiển thị liền mạch mà không bao giờ hiện dòng `end-cap`.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Duyệt bài theo bộ lọc & lấy tiêu đề Chủ đề (`GET /api/v1/search/posts?topicId=1&sort=NEWEST`)

Trình bày luồng chuẩn duyệt trang đầu theo Chủ đề với từ khóa rỗng (giả định request đã vượt bộ lọc bảo mật chung): kiểm tra hạn mức tìm kiếm, ép `sort` về `NEWEST`/`TOP` (bỏ qua AI, Ranking và Kết quả phụ), truy vấn keyset `LIMIT 16`, đọc `TopicHeaderView`, lắp ráp 15 thẻ bài đầu và trả `SearchResponse` với `capped = false`. Khi tải trang tiếp theo (`cursor != null`), dịch vụ bỏ qua bước kiểm hạn mức, giải mã `KeysetPosition` và chạy trực tiếp `browsePostsByKeyset`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as SearchController
    participant S as SearchServiceImpl
    participant L as InMemoryRateLimiter
    participant R as SearchReadRepository
    participant AS as PostCardAssembler

    HTTP->>C: GET /api/v1/search/posts?topicId=1&sort=NEWEST
    C->>C: Lấy viewerId, clientIp và đóng gói SearchCriteria (q rỗng)
    C->>S: searchPosts(criteria, viewerId, clientIp)
    S->>L: check(key, rule) (Guest 10/60s hoặc User 20/60s)
    L-->>S: void (trong ngưỡng cho phép)
    Note over S: Mở @Transactional(readOnly = true), bỏ qua AI, SearchRanking và SecondaryResults
    S->>S: Chuẩn hóa sort (TOP giữ TOP, còn lại ép NEWEST)
    S->>R: browsePostsByKeyset(filterSpec, NEWEST, null, viewerId, 16)
    R-->>S: List~PostRow~ (0..16 dòng khớp VisiblePostSql và bộ lọc)
    S->>R: findTopicHeader(1, viewerId)
    R-->>S: Optional~TopicHeaderView~ (id, name, followerCount, following)
    S->>AS: assemble(first15Rows, viewerId)
    AS-->>S: List~PostCardView~ (snippet <= 150 ký tự, tác giả, Chủ đề, Tag)
    S->>S: Tạo keyset nextCursor nếu đủ 16 dòng, đặt capped=false và secondaryResults=null
    S-->>C: SearchResponse
    C-->>HTTP: 200 OK SearchResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — duyệt bài theo bộ lọc bằng keyset](diagrams/M06-filter-browse-report-server-browse-sequence.svg)](diagrams/M06-filter-browse-report-server-browse-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu duyệt bài theo Chủ đề/bộ lọc:** `Client` gửi `GET /api/v1/search/posts?topicId=1&sort=NEWEST` (không có `q` hoặc `q` rỗng) tới `SearchController`.
2. **Trích xuất ngữ cảnh và dựng `SearchCriteria`:** `SearchController` lấy `viewerId` (`null` nếu Guest), `clientIp` và tạo `SearchCriteria` với `q` rỗng và `topicId = 1`.
3. **Ủy thác nhánh duyệt bộ lọc xuống `SearchServiceImpl`:** `SearchController` gọi `SearchServiceImpl.searchPosts(criteria, viewerId, clientIp)` đi vào nhánh `browseByFilters`.
4. **Kiểm tra hạn mức tần suất cho lượt mở trang (`cursor == null`):** `SearchServiceImpl` gọi `InMemoryRateLimiter.check(key, rule)` với ngưỡng `10 lượt/60s` cho Guest hoặc `20 lượt/60s` cho người đã đăng nhập (các lượt cuộn `cursor != null` bỏ qua bước này).
5. **Xác nhận trong hạn mức cho phép:** `InMemoryRateLimiter` ghi nhận lượt vào cửa sổ trượt 60 giây và trả quyền tiếp tục; `SearchServiceImpl` mở giao dịch chỉ đọc `@Transactional(readOnly = true)` và bỏ qua hoàn toàn `AiService`, `SearchRanking` cùng `EntitySuggestService`.
6. **Chuẩn hóa tiêu chí sắp xếp:** `SearchServiceImpl` chỉ giữ `TOP` nếu được chọn, ngược lại ép về `NEWEST` (vì truy vấn rỗng không có điểm liên quan `RELEVANCE`).
7. **Truy vấn keyset lấy `LIMIT 16` bài viết:** `SearchServiceImpl` gọi `SearchReadRepository.browsePostsByKeyset(filterSpec, NEWEST, null, viewerId, 16)` để lấy `PAGE_SIZE + 1` dòng (nhận biết còn trang kế mà không cần truy vấn `COUNT(*)`).
8. **Nhận tối đa 16 bản ghi `PostRow`:** `SearchReadRepository` áp `VisiblePostSql`, `FollowingScopeSql.forSearch()` và điều kiện bộ lọc (`post_topics`, `tags.status = 'ACTIVE'`, `publishedAfter` theo giờ VN), sắp xếp với khóa hòa cuối `id DESC` và trả về 0..16 `PostRow`.
9. **Đọc thông tin tiêu đề Chủ đề (khi lọc đúng 1 Topic ở trang 1):** `SearchServiceImpl` gọi `SearchReadRepository.findTopicHeader(1, viewerId)` để lấy tên Chủ đề, tổng số người theo dõi và trạng thái theo dõi hiện tại của người xem.
10. **Nhận `Optional<TopicHeaderView>`:** `SearchReadRepository` trả về `TopicHeaderView(id, name, followerCount, following)` khớp với `SCR-M06-02--long`.
11. **Lắp ráp tối đa 15 thẻ bài viết:** `SearchServiceImpl` cắt tối đa 15 dòng đầu và gọi `PostCardAssembler.assemble(first15Rows, viewerId)` dựng đoạn trích ≤ 150 ký tự, ghép tác giả, Chủ đề, Tag và nhãn tác giả `BANNED`.
12. **Nhận danh sách `PostCardView` hoàn chỉnh:** `PostCardAssembler` trả `List<PostCardView>` cho `SearchServiceImpl`.
13. **Đóng gói keyset `nextCursor` và `SearchResponse`:** Nếu nhận đủ 16 dòng, `SearchServiceImpl` mã hóa keyset cursor từ phần tử thứ 15 (khóa `(publishedAt, id)` hoặc `(upvotes, publishedAt, id)`); luôn đặt `capped = false` và `secondaryResults = null`.
14. **Trả `SearchResponse` về controller:** Giao dịch chỉ đọc kết thúc; `SearchServiceImpl` trả `SearchResponse` cho `SearchController`.
15. **Phản hồi `200 OK` về trình duyệt:** `SearchController` trả JSON `SearchResponse` mã `200 OK` cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Theo dõi Chủ đề trên thanh tiêu đề (`POST /api/v1/topics/{id}/follow` — ranh giới M07)

Trình bày luồng chuẩn khi người dùng đã đăng nhập bấm nút `Theo dõi` trên `TopicHeaderBar`, đi thẳng vào module `interaction` (M07) để giữ `discovery` thuần túy chỉ đọc.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant FC as FollowController
    participant FS as FollowServiceImpl
    participant FR as FollowRepository

    HTTP->>FC: POST /api/v1/topics/1/follow
    FC->>FC: Lấy userId từ phiên đăng nhập hiện hành
    FC->>FS: followTopic(userId, 1)
    Note over FS: Mở @Transactional trên module interaction (M07)
    FS->>FR: saveFollowTopic(userId, 1)
    FR-->>FS: Follow (bản ghi liên kết theo dõi Chủ đề)
    FS-->>FC: void
    FC-->>HTTP: 204 No Content
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — theo dõi Chủ đề trên thanh tiêu đề (ranh giới M07)](diagrams/M06-filter-browse-report-server-follow-sequence.svg)](diagrams/M06-filter-browse-report-server-follow-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh theo dõi Chủ đề:** `Client` gửi `POST /api/v1/topics/1/follow` tới `FollowController` thuộc module `interaction` (đã qua bộ lọc bảo mật xác thực tài khoản đăng nhập).
2. **Trích xuất mã người dùng từ phiên:** `FollowController` lấy `userId` hiện hành từ ngữ cảnh bảo mật.
3. **Bắt đầu giao dịch ghi theo dõi Chủ đề:** `FollowController` gọi `FollowServiceImpl.followTopic(userId, 1)` trong một giao dịch `@Transactional` độc lập của module `interaction`.
4. **Lưu liên kết theo dõi vào bảng `follows`:** `FollowServiceImpl` gọi `FollowRepository.saveFollowTopic(userId, 1)` ghi bản ghi `(follower_id, topic_id)` theo cơ chế idempotent (không báo lỗi trùng nếu đã theo dõi).
5. **Nhận bản ghi `Follow` đã lưu:** `FollowRepository` xác nhận lưu thành công thực thể `Follow` vào PostgreSQL.
6. **Commit giao dịch và trả về controller:** Giao dịch ghi commit xong; `FollowServiceImpl` trả `void` về `FollowController`.
7. **Phản hồi `204 No Content` về trình duyệt:** `FollowController` trả `204 No Content` về `Client` để `TopicFollowButton` chuyển trạng thái sang `"Đang theo dõi"` và cập nhật số người theo dõi.

<!-- sequence-steps:authored:end -->
