<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_trending-posts — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. M14 — Xem bài viết thịnh hành (`M14_trending-posts`)

- **Tác nhân:** `ACT-001` (Guest), `ACT-002` (User), `ACT-008` (Mod) và `ACT-007` (Admin). Mọi vai trò nhận cùng bảng xếp hạng thịnh hành chung của toàn hệ thống (không cá nhân hóa, không lọc theo Chủ đề, không có banner `"Có bài mới"`).
- **Kích hoạt và phạm vi:** Người xem truy cập trang chủ `/` (mặc định mở tab **Thịnh hành › Bài viết**, `SCR-M14-01`), tải lại trang, quay lại tab `Thịnh hành` từ tab chính khác hoặc cuộn tới cuối danh sách để nạp tiếp tối đa 20 bài viết mỗi lần tải (`SC-M14-001`, `UC-M14-020`, `UC-M14-001`, `UC-M14-003`, `UC-M14-004`).
- **Kết quả nghiệp vụ:** Hiển thị tối đa 20 bài viết hợp lệ trên feed chính mỗi trang theo điểm giảm dần của lần tính đã ghim lúc mở tab (`K0`, `BR-M14-19`), không lặp và không bỏ sót khi cuộn dù kỳ tính mới (`K1`) đã hoàn tất; luôn lọc lại điều kiện hiển thị (`VisiblePostSql`) và giới hạn tuổi thực `≤ 28` ngày tại thời điểm đọc (`NOTE-M14-06`), gắn nhãn `"Tài khoản đã bị khóa"` cho tác giả `BANNED`, không lộ mức cảnh cáo `HEAVY` (`BR-M14-15`) và không phụ thuộc cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` (`BR-M14-22`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M14 v1.1](../../../../../../../docs/specs/fr/FR-M14.md), đặc tả use case [US-M14 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M14.md), kịch bản [SC-M14 v1.5 (Đang soạn)](../../../../../../../docs/specs/scenarios/M14/SC-M14.md), [Thiết kế chung M14-00](../M14_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.14.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, `Tabs`, `Skeleton`, `EmptyState`, `AppGate`, `SharedAuth`, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `Cursors`, `VisiblePostSql`, `CursorPage`, `ApiError`, DTO và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md) và [`detail.md`](detail.md).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng xem bài viết thịnh hành trên `SCR-M14-01` được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `HomeFeedPage` (`/`, `SCR-M14-01`): quản lý `activeTab`, `activeSubTab` và `trendingSessionNonce` gắn với vòng đời một lượt xem Thịnh hành (tăng `trendingSessionNonce` khi vào lại tab Thịnh hành từ tab chính khác để nhận kỳ tính mới, giữ nguyên khi đổi giữa các mục con).
  - `TrendingTabs`: hiển thị 3 mục con `Bài viết / Chủ đề / Tag` và giữ nguyên `sessionNonce` của phiên hiện tại.
  - `FeedList`: quản lý danh sách cuộn vô hạn bài viết thịnh hành (`items`, `hasNextPage`, `onLoadMore`), kích hoạt nạp trang tiếp theo khi người xem cuộn chạm cuối.
  - `PostCard` và `PostMeta`: hiển thị thẻ bài viết gồm tiêu đề, đoạn trích, tác giả (ẩn danh hoặc kèm nhãn `"Tài khoản đã bị khóa"` khi `banned = true`), lớp, nhóm công khai, Chủ đề, Tag `ACTIVE`, cùng số upvote và bình luận chỉ để xem (`DD-UI-13`).
- **Tầng gọi API (`API`):**
  - `DiscoveryApi`: cung cấp hàm nghiệp vụ `getTrendingPosts(cursor?, signal?)` gọi endpoint đọc trang bài viết thịnh hành.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) chịu trách nhiệm gọi backend, gắn xác thực tùy chọn và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `PostCardView`: mô hình thẻ bài viết hiển thị trên feed (`id`, `title`, `excerpt`, `author`, `publishedAt`, `gradeLevel`, `group`, `topics`, `tags`, `upvoteCount`, `commentCount`).
  - `PostAuthor`: mô hình tác giả hiển thị trên thẻ bài (`username`, `displayName`, `avatarUrl`, `banned`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class HomeFeedPage {
            -activeTab: FeedTab
            -activeSubTab: TrendingSubTab
            -trendingSessionNonce: number
            +handleMainTabChange(tab: FeedTab) void
            +handleSubTabChange(sub: TrendingSubTab) void
        }

        class TrendingTabs {
            +subTab: TrendingSubTab
            +sessionNonce: number
            +onSubTabChange(sub: TrendingSubTab) void
        }

        class FeedList {
            +items: PostCardView[]
            +hasNextPage: boolean
            +onLoadMore() void
        }

        class PostCard {
            +title: string
            +href: string
            +excerpt: string | null
            +author: PostAuthor | null
            +time: string
            +grade: 10 | 11 | 12 | null
            +upvotes: number
            +comments: number
        }

        class PostMeta {
            +author: PostAuthor | null
            +time: string
            +showUsername: boolean
        }
    }

    namespace API {
        class DiscoveryApi {
            +getTrendingPosts(cursor?: string, signal?: AbortSignal) Promise~CursorPage~PostCardView~~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class PostCardView {
            +id: number
            +title: string
            +excerpt: string | null
            +author: PostAuthor | null
            +publishedAt: string
            +gradeLevel: GradeLevel | null
            +upvoteCount: number
            +commentCount: number
        }

        class PostAuthor {
            +username: string
            +displayName: string
            +avatarUrl: string | null
            +banned: boolean
        }
    }

    HomeFeedPage *-- TrendingTabs : hiển thị thanh mục con
    TrendingTabs *-- FeedList : hiển thị danh sách bài viết
    FeedList *-- PostCard : render từng thẻ bài
    PostCard *-- PostMeta : hiển thị tác giả và nhãn khóa
    FeedList ..> DiscoveryApi : tải trang đầu và cuộn tải tiếp
    FeedList o-- PostCardView : hiển thị danh sách trang
    PostCard ..> PostAuthor : truyền thông tin tác giả
    PostCardView o-- PostAuthor : chứa tác giả nếu không ẩn danh
    DiscoveryApi ..> SharedApi : gửi request qua apiFetch
    DiscoveryApi ..> PostCardView : trả danh sách thẻ bài
```

[![Biểu đồ lớp phía client — M14 Xem bài viết thịnh hành](diagrams/M14-trending-posts-report-client-classes.svg)](diagrams/M14-trending-posts-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + `JdbcClient` theo `ARCH-001` v0.5, module `vn.ishare.discovery` tầng 7) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `TrendingController` (`/api/v1/trending`): tiếp nhận endpoint `GET /api/v1/trending/posts?cursor=` (mở `permitAll` cho Guest và mọi vai trò đã đăng nhập sau khi qua bộ lọc bảo mật chung).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `TrendingService` / `TrendingServiceImpl`: điều phối đọc trang bài viết thịnh hành trong giao dịch chỉ đọc `@Transactional(readOnly = true)`, tra bản chụp đã ghim theo `computedAt`, lọc bài hợp lệ theo lô, gọi lắp ráp thẻ bài và mã hóa con trỏ trang kế tiếp.
  - `TrendingSnapshotCache` *(đề xuất thiết kế cho `DB-M14 DD-M14-02`)*: lưu tối đa 3 bản chụp xếp hạng gần nhất trong bộ nhớ để lượt xem đang mở (`K0`) không bị đổi sang lần tính mới (`K1`) khi cuộn (`BR-M14-19`).
  - `PostCardAssembler`: lắp ráp danh sách `PostCardView` bằng cách gọi theo lô 3 cổng truy vấn xuyên module (`UserQueryService`, `ClassificationService`, `GroupQueryService`), ẩn tác giả bài ẩn danh, gắn cờ `banned` và rút gọn đoạn trích 150 ký tự.
  - `UserQueryService`, `ClassificationService`, `GroupQueryService`: các cổng truy vấn chỉ đọc thuộc các module sở hữu (`user`, `topic`, `group`) giúp nạp dữ liệu tác giả, Chủ đề + Tag `ACTIVE` và tên nhóm công khai theo lô mà không vi phạm ranh giới tầng.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `TrendingReadRepository` (`JdbcClient`, SQL đọc xuyên module đã duyệt tại `ARCH-001` §5.6): nạp snapshot khi khởi động lạnh (`loadLatestPostSnapshot`) và lọc sống danh sách ứng viên theo `VisiblePostSql` + điều kiện tuổi thực `≤ 28` ngày (`findEligiblePostRows`).
- **Tầng thực thể (`Entities`):**
  - `PostTrendingStat` (bảng thống kê điểm thịnh hành thuộc `discovery`), cùng các thực thể tham chiếu chỉ đọc `Post`, `User` và `Group`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class TrendingController {
            -trendingService: TrendingService
            +posts(cursor: String) CursorPage~PostCardView~
        }
    }

    namespace Service {
        class TrendingService {
            <<interface>>
            +posts(viewerId: Long, cursor: String) CursorPage~PostCardView~
        }

        class TrendingServiceImpl {
            -snapshotCache: TrendingSnapshotCache
            -readRepository: TrendingReadRepository
            -postCardAssembler: PostCardAssembler
            +posts(viewerId: Long, cursor: String) CursorPage~PostCardView~
        }

        class TrendingSnapshotCache {
            +latestPostSnapshot() Optional~PostTrendingSnapshot~
            +findPostSnapshot(computedAt: Instant) Optional~PostTrendingSnapshot~
            +seedPostSnapshotIfAbsent(snapshot: PostTrendingSnapshot) PostTrendingSnapshot
        }

        class PostCardAssembler {
            -userQueryService: UserQueryService
            -classificationService: ClassificationService
            -groupQueryService: GroupQueryService
            +assemble(rows: List~PostCardRow~) List~PostCardView~
        }

        class UserQueryService {
            <<interface>>
            +publicAuthors(userIds: Collection~Long~) Map~Long, PublicAuthor~
        }

        class ClassificationService {
            <<interface>>
            +getClassifications(postIds: Collection~Long~) Map~Long, PostClassification~
        }

        class GroupQueryService {
            <<interface>>
            +findGroups(groupIds: Collection~Long~) Map~Long, GroupRef~
        }
    }

    namespace Repository {
        class TrendingReadRepository {
            +loadLatestPostSnapshot() Optional~PostTrendingSnapshot~
            +findEligiblePostRows(candidateIds: List~Long~, cutoff28d: Instant, limit: int) List~PostCardRow~
        }
    }

    namespace Entities {
        class PostTrendingStat {
            -postId: Long
            -score: double
            -computedAt: Instant
        }

        class Post {
            -id: Long
            -title: String
            -gradeLevel: GradeLevel
            -publishedAt: Instant
            -publishState: PublishState
            -modState: ModState
            -anonymous: boolean
            -removedFromGroup: boolean
        }

        class User {
            -id: Long
            -username: String
            -displayName: String
            -status: AccountStatus
        }

        class Group {
            -id: Long
            -name: String
            -privacy: GroupPrivacy
            -modState: GroupModState
            -deleted: boolean
        }
    }

    TrendingController --> TrendingService : gọi nghiệp vụ đọc trang
    TrendingService <|.. TrendingServiceImpl
    TrendingServiceImpl --> TrendingSnapshotCache : tra bản chụp K0
    TrendingServiceImpl --> TrendingReadRepository : lọc bài sống và tuổi 28 ngày
    TrendingServiceImpl --> PostCardAssembler : lắp ráp danh sách PostCardView
    PostCardAssembler --> UserQueryService : đọc tác giả theo lô
    PostCardAssembler --> ClassificationService : đọc Chủ đề và Tag ACTIVE
    PostCardAssembler --> GroupQueryService : đọc tên nhóm công khai
    TrendingReadRepository ..> PostTrendingStat : đọc khởi động lạnh
    TrendingReadRepository ..> Post : lọc VisiblePostSql và 28 ngày
    TrendingReadRepository ..> User : kiểm trạng thái tác giả
    TrendingReadRepository ..> Group : kiểm nhóm công khai
    Post "1" -- "0..1" PostTrendingStat : R-M14-01
    User "1" -- "0..*" Post : R-M03-05
    Group "0..1" -- "0..*" Post : R-M03-06
```

[![Biểu đồ lớp phía server — M14 Xem bài viết thịnh hành](diagrams/M14-trending-posts-report-server-classes.svg)](diagrams/M14-trending-posts-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Một lượt xem Thịnh hành giữ nguyên kết quả lần tính `computedAt` đã ghim khi cuộn (`BR-M14-19`) nhưng luôn lọc sống `VisiblePostSql` và tuổi thực `≤ 28` ngày lúc đọc (`NOTE-M14-06`); bài ẩn danh không lộ tác giả và không kèm nhãn `BANNED` (`GAP-SC-M14-004`); không kiểm cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` trên feed (`BR-M14-22`).
- **Đề xuất thiết kế đã ghi nhận:** Bổ sung `TrendingSnapshotCache` (lưu tối đa 3 lần tính gần nhất trong bộ nhớ theo `DB-M14 DD-M14-02`), chọn khóa hòa cuối `postId DESC` cho con trỏ keyset (`GAP-SC-M14-002`), và thêm `banned?: boolean` vào `PostAuthor` trong `PostMeta.tsx` (`BR-M14-15`).
- **Xung đột & phụ thuộc chờ đồng bộ:** `ARCH-001` §5.16 & §7.5.4 cần bỏ `BookmarkToggle` trên `PostCard` cho khớp `DESIGN.md DD-UI-13` và bổ sung điều kiện `published_at >= now - 28 days` theo `NOTE-M14-06`.

### 5.14.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.14.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, các nhánh ngoại lệ (`400`/`401`/`403`/`409`/`500`/`503`, làm mới token hết hạn, khởi động lạnh cache rỗng, danh sách rỗng trước lần tính đầu và đổi mục con/tab chính) cùng ma trận kiểm chứng `SC-M14-001` được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Trình bày luồng chuẩn trên màn hình `SCR-M14-01`: người xem mở trang chủ `/` (tải 20 bài viết thịnh hành đầu tiên của lượt tính `K0`), hiển thị `PostCard` + `PostMeta`, rồi cuộn xuống cuối danh sách (sau thời điểm máy chủ đã tính `K1`) để tải tiếp 20 bài kế tiếp vẫn theo đúng lượt tính `K0` đã ghim.

```mermaid
sequenceDiagram
    autonumber
    actor V as Người xem
    participant P as HomeFeedPage
    participant T as TrendingTabs
    participant L as FeedList
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server

    V->>P: Mở trang chủ "/"
    P->>P: Khởi tạo activeTab="trending", activeSubTab="post", trendingSessionNonce=1
    P->>T: Render TrendingTabs(subTab="post", sessionNonce=1)
    T->>L: Mount FeedList cho mục con Bài viết
    L->>A: getTrendingPosts(cursor=undefined)
    A->>H: apiFetch("/trending/posts", GET)
    H->>S: GET /api/v1/trending/posts
    S-->>H: 200 OK CursorPage(P01..P20, nextCursor=K0:P20)
    H-->>A: CursorPage(PostCardView)
    A-->>L: Trang 1 (P01..P20) và nextCursor=K0:P20
    Note over L: Render 20 PostCard + PostMeta (không có banner Có bài mới)

    V->>L: Cuộn xuống cuối danh sách (sau khi máy chủ đã tính K1)
    L->>A: getTrendingPosts(cursor=K0:P20)
    A->>H: apiFetch("/trending/posts", GET, query={ cursor: K0:P20 })
    H->>S: GET /api/v1/trending/posts?cursor=K0:P20
    S-->>H: 200 OK CursorPage(P21..P40 thuộc K0, nextCursor=K0:P40)
    H-->>A: CursorPage(PostCardView)
    A-->>L: Nối trang 2 (P21..P40) vào danh sách hiện tại
    Note over L: Hiển thị thêm PostCard (nhãn BANNED cho P22, giữ nguyên thứ tự K0)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M14 Xem bài viết thịnh hành](diagrams/M14-trending-posts-report-client-sequence.svg)](diagrams/M14-trending-posts-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang chủ ứng dụng:** Người xem (`Guest`, `User`, `Mod` hoặc `Admin`) truy cập đường dẫn `/` trên trình duyệt để vào màn hình `SCR-M14-01`.
2. **Khởi tạo ngữ cảnh lượt xem Thịnh hành:** `HomeFeedPage` đặt mặc định `activeTab = "trending"`, `activeSubTab = "post"` và `trendingSessionNonce = 1` để cố định bộ nhớ đệm cho lượt xem hiện tại (`BR-M14-19`).
3. **Hiển thị thanh mục con Thịnh hành:** `HomeFeedPage` render `TrendingTabs` với `subTab = "post"` và `sessionNonce = 1`.
4. **Khởi tạo danh sách bài viết thịnh hành:** `TrendingTabs` mount `FeedList` để bắt đầu nạp trang đầu tiên của mục con `Bài viết`.
5. **Yêu cầu tải trang 1 từ tầng API tính năng:** `FeedList` gọi `DiscoveryApi.getTrendingPosts(cursor = undefined)` không kèm con trỏ để máy chủ chọn lần tính mới nhất `K0`.
6. **Ủy thác lớp gửi HTTP dùng chung:** `DiscoveryApi` chuyển yêu cầu `GET /trending/posts` sang `SharedApi.apiFetch`.
7. **Gửi request đọc trang đầu sang máy chủ:** `SharedApi` gắn header xác thực hiện hành (nếu đã đăng nhập) và gửi `GET /api/v1/trending/posts` tới `Server`.
8. **Nhận phản hồi 20 bài đầu của lượt tính `K0`:** `Server` trả `200 OK` kèm JSON `CursorPage` chứa 20 `PostCardView` (`P01..P20`) và chuỗi `nextCursor = K0:P20` ghim mốc `K0`.
9. **Giải mã dữ liệu `CursorPage<PostCardView>`:** `SharedApi` chuyển JSON phản hồi thành đối tượng `CursorPage(PostCardView)` trả về cho `DiscoveryApi`.
10. **Hiển thị 20 thẻ bài đầu tiên:** `DiscoveryApi` trả trang 1 cùng `nextCursor = K0:P20` về `FeedList` để render 20 `PostCard` và `PostMeta` (không có banner `"Có bài mới"`).
11. **Cuộn xuống cuối danh sách để tải tiếp:** Người xem cuộn chạm chân danh sách (kể cả khi máy chủ đã hoàn tất lần tính mới `K1`), kích hoạt nạp trang kế tiếp trên `FeedList`.
12. **Gửi con trỏ ghim `K0` sang tầng API tính năng:** `FeedList` gọi `DiscoveryApi.getTrendingPosts(cursor = K0:P20)` mang theo mốc `K0` và vị trí bài `P20`.
13. **Tạo yêu cầu `GET` kèm tham số `cursor`:** `DiscoveryApi` chuyển tiếp sang `SharedApi.apiFetch("/trending/posts", GET, query = { cursor: K0:P20 })`.
14. **Gửi request cuộn tải tiếp lên máy chủ:** `SharedApi` gửi `GET /api/v1/trending/posts?cursor=K0:P20` tới `Server`.
15. **Nhận 20 bài tiếp theo vẫn thuộc lượt tính `K0`:** `Server` tra đúng bản chụp `K0`, lọc lại bài hợp lệ tại thời điểm đọc và trả `200 OK` chứa `P21..P40` cùng `nextCursor = K0:P40`.
16. **Giải mã trang 2:** `SharedApi` giải mã JSON thành `CursorPage(PostCardView)` trả về cho `DiscoveryApi`.
17. **Nối trang 2 và cập nhật giao diện:** `DiscoveryApi` trả dữ liệu về `FeedList` để nối tiếp `P21..P40` vào danh sách đang hiển thị (giữ đúng thứ tự `K0`, gắn nhãn `"Tài khoản đã bị khóa"` cho tác giả `BANNED` ở `P22` và hiển thị bình thường với bài tác giả mức `HEAVY`).

<!-- sequence-steps:authored:end -->

#### Phía server

Trình bày luồng chuẩn đọc một trang bài viết thịnh hành (`GET /api/v1/trending/posts?cursor=...`, giả định request đã vượt qua bộ lọc bảo mật chung): tra bản chụp `K0` trong `TrendingSnapshotCache`, lọc bài sống và tuổi `≤ 28` ngày qua `TrendingReadRepository`, ghép theo lô dữ liệu tác giả/phân loại/nhóm qua `PostCardAssembler`, mã hóa `nextCursor` và trả `200 OK CursorPage<PostCardView>`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as TrendingController
    participant S as TrendingServiceImpl
    participant SC as TrendingSnapshotCache
    participant R as TrendingReadRepository
    participant PA as PostCardAssembler
    participant UQ as UserQueryService
    participant CS as ClassificationService
    participant GQ as GroupQueryService

    HTTP->>C: GET /api/v1/trending/posts?cursor=...
    C->>S: posts(viewerId, cursor)
    Note over S: Mở @Transactional(readOnly = true), giải mã cursor nếu có
    S->>SC: latestPostSnapshot() hoặc findPostSnapshot(computedAt)
    SC-->>S: PostTrendingSnapshot(K0, orderedEntries)
    S->>S: Xác định lô candidateIds sau vị trí cursor theo (score DESC, publishedAt DESC, postId DESC)
    S->>R: findEligiblePostRows(candidateIds, nowMinus28d, limit=21)
    Note over R: SQL JdbcClient áp VisiblePostSql + published_at >= cutoff28d + đếm live upvote/comment
    R-->>S: List(PostCardRow) (giữ đúng thứ tự K0)
    S->>S: Xác định hasMore = rows.size() > 20, cắt tối đa 20 dòng pageRows
    S->>PA: assemble(pageRows)
    PA->>UQ: publicAuthors(nonAnonAuthorIds)
    UQ-->>PA: Map(authorId -> PublicAuthor gồm cờ banned)
    PA->>CS: getClassifications(postIds)
    CS-->>PA: Map(postId -> PostClassification gồm Chủ đề và Tag ACTIVE)
    PA->>GQ: findGroups(groupIds)
    GQ-->>PA: Map(groupId -> GroupRef)
    Note over PA: Ẩn tác giả bài ẩn danh (author=null), cắt excerpt 150 ký tự
    PA-->>S: List(PostCardView)
    S->>S: Mã hóa nextCursor ghim K0 từ phần tử cuối nếu hasMore=true
    Note over S: Kết thúc giao dịch chỉ đọc
    S-->>C: CursorPage(PostCardView, nextCursor)
    C-->>HTTP: 200 OK JSON CursorPage(PostCardView)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M14 Xem bài viết thịnh hành](diagrams/M14-trending-posts-report-server-sequence.svg)](diagrams/M14-trending-posts-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc bài viết thịnh hành:** `Client` gửi `GET /api/v1/trending/posts?cursor=...` tới `TrendingController` (đã qua bộ lọc bảo mật chung xác nhận chế độ bảo trì và tài khoản nếu đăng nhập, không kiểm cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED`).
2. **Ủy thác xử lý nghiệp vụ xuống tầng service:** `TrendingController` gọi `TrendingServiceImpl.posts(viewerId, cursor)`; proxy Spring mở giao dịch chỉ đọc `@Transactional(readOnly = true)` và giải mã `cursor` nếu đây là yêu cầu cuộn trang tiếp.
3. **Tra bản chụp bài viết trong bộ nhớ đệm:** `TrendingServiceImpl` gọi `TrendingSnapshotCache.latestPostSnapshot()` (trang đầu) hoặc `findPostSnapshot(computedAt)` (trang sau) để lấy đúng bản chụp xếp hạng `K0` đã ghim.
4. **Nhận bản chụp bất biến `K0`:** `TrendingSnapshotCache` trả về `PostTrendingSnapshot(K0, orderedEntries)` đã xếp sẵn theo `(score DESC, publishedAt DESC, postId DESC)`.
5. **Trích xuất lô ứng viên sau vị trí con trỏ:** `TrendingServiceImpl` định vị điểm kế tiếp sau khóa con trỏ trong `orderedEntries` và cắt danh sách `candidateIds` giữ nguyên thứ tự `K0`.
6. **Lọc bài viết đủ điều kiện hiển thị tại thời điểm đọc:** `TrendingServiceImpl` gọi `TrendingReadRepository.findEligiblePostRows(candidateIds, nowMinus28d, limit = 21)` qua `JdbcClient` áp `VisiblePostSql` (loại bài xóa mềm, bị ẩn, tác giả `DEACTIVATED`/`DELETED`, nhóm `Private`/ẩn/xóa), điều kiện tuổi thực `published_at >= cutoff28d` (`NOTE-M14-06`) và đếm live upvote/comment.
7. **Nhận tối đa 21 dòng bài hợp lệ:** `TrendingReadRepository` trả `List<PostCardRow>` bảo toàn chính xác thứ tự `K0` (dòng thứ 21 dùng để xác định còn trang sau).
8. **Xác định cờ phân trang và cắt trang 20 bài:** `TrendingServiceImpl` tính `hasMore = rows.size() > 20` và cắt tối đa 20 dòng đầu thành `pageRows`.
9. **Gọi bộ lắp ráp thẻ bài viết:** `TrendingServiceImpl` chuyển `pageRows` sang `PostCardAssembler.assemble(pageRows)` để dựng dữ liệu thẻ đầy đủ.
10. **Đọc thông tin tác giả theo lô:** `PostCardAssembler` thu thập `nonAnonAuthorIds` (bỏ qua bài ẩn danh) và gọi một lần `UserQueryService.publicAuthors(nonAnonAuthorIds)`.
11. **Nhận bản đồ tác giả công khai:** `UserQueryService` trả `Map<Long, PublicAuthor>` kèm cờ `banned` (không lộ `warningLevel` hay mức cảnh cáo `HEAVY`).
12. **Đọc Chủ đề và Tag `ACTIVE` theo lô:** `PostCardAssembler` gọi một lần `ClassificationService.getClassifications(postIds)` để lấy phân loại hiện hành cho toàn trang.
13. **Nhận bản đồ phân loại bài viết:** `ClassificationService` trả `Map<Long, PostClassification>` gồm Chủ đề chưa xóa và chỉ các Tag đang `ACTIVE`.
14. **Đọc tên nhóm công khai theo lô:** `PostCardAssembler` gọi `GroupQueryService.findGroups(groupIds)` cho các bài thuộc nhóm công khai.
15. **Nhận bản đồ nhóm:** `GroupQueryService` trả `Map<Long, GroupRef>` chứa `id` và tên nhóm.
16. **Nhận danh sách `PostCardView` đã lắp ráp:** `PostCardAssembler` đặt `author = null` cho bài ẩn danh, rút gọn `excerpt` 150 ký tự từ nội dung bài và trả `List<PostCardView>` giữ đúng thứ tự về cho `TrendingServiceImpl`.
17. **Mã hóa con trỏ trang kế tiếp:** Khi `hasMore = true`, `TrendingServiceImpl` mã hóa `nextCursor` chứa `(K0, lastScore, lastPublishedAt, lastPostId)` với `postId DESC` làm khóa hòa cuối (`GAP-SC-M14-002`).
18. **Đóng giao dịch chỉ đọc và trả trang kết quả về controller:** Giao dịch `@Transactional(readOnly = true)` kết thúc; `TrendingServiceImpl` trả `CursorPage(PostCardView, nextCursor)` về cho `TrendingController`.
19. **Phản hồi thành công về trình duyệt:** `TrendingController` trả `200 OK` kèm JSON `CursorPage<PostCardView>` về cho `Client` để hiển thị trên màn hình `SCR-M14-01`.

<!-- sequence-steps:authored:end -->
