<!-- [Vietnamese Doc] Báo cáo thiết kế cho biến thể M14_trending-topics-tags — mục 5.14.2 và 5.14.3. -->

# 5. Thiết kế theo module

## 5.14. M14 — Xem Chủ đề & Tag thịnh hành (`M14_trending-topics-tags`)

- **Tác nhân:** `ACT-001` (Guest), `ACT-002` (User), `ACT-008` (Mod) và `ACT-007` (Admin). Mọi vai trò nhận cùng bảng xếp hạng Chủ đề và Tag thịnh hành chung của toàn hệ thống.
- **Kích hoạt và phạm vi:** Người xem đang ở tab **Thịnh hành** (`SCR-M14-01`) chọn mục con **Chủ đề** (`/?sub=topic`) hoặc **Tag** (`/?sub=tag`), cuộn tải tiếp tối đa 20 mục mỗi lần và bấm vào một dòng để chuyển sang màn hình duyệt lọc bài viết (`SCR-M06-02`, `/search?topic=` hoặc `/search?tag=`) (`SC-M14-002`, `UC-M14-020`, `UC-M14-002`, `UC-M14-004`).
- **Kết quả nghiệp vụ:** Hiển thị toàn bộ Chủ đề chưa bị xóa (`topics.deleted_at IS NULL`) hoặc Tag đang hoạt động (`tags.status = 'ACTIVE'`) có điểm thịnh hành dương (`score > 0`), xếp đúng thứ tự M05 (`score DESC`, `newPostCount DESC`, tên tiếng Việt `ASC`, `id ASC`), gắn thứ hạng `rank = 1, 2, 3…` dẫn xuất lúc đọc (`DB-M05 DD-M05-01`, không đồng hạng) và giữ nguyên phiên cuộn của mục con `Bài viết` khi chuyển qua lại (`SC-M14-001 E3`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M14 v1.1](../../../../../../../docs/specs/fr/FR-M14.md) và [FR-M05 v1.7](../../../../../../../docs/specs/fr/FR-M05.md), đặc tả use case [US-M14 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M14.md), kịch bản [SC-M14 v1.5 (Đang soạn)](../../../../../../../docs/specs/scenarios/M14/SC-M14.md), [Thiết kế chung M14-00](../M14_common/detail.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.14.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung (`Tabs`, `List`, `Skeleton`, `EmptyState`, `AppGate`, `SharedAuth`, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `Cursors`, `CursorPage`, `ApiError`, DTO và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md) và [`detail.md`](detail.md).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng xem Chủ đề & Tag thịnh hành được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `HomeFeedPage` (`/`, `SCR-M14-01`): quản lý `activeSubTab` (`topic` hoặc `tag`) qua URL query `?sub=` mà **không** tăng `trendingSessionNonce`, bảo toàn phiên cuộn của mục con `Bài viết`.
  - `TrendingTabs`: thanh mục con `Bài viết / Chủ đề / Tag`, chuyển đổi giữa vùng danh sách bài viết và `TrendingTaxonomyList`.
  - `TrendingTaxonomyList`: quản lý cuộn vô hạn cho cả Chủ đề và Tag (`kind`, `items`, `hasNextPage`, `onLoadMore`).
  - `TrendingRow`: dòng hiển thị dùng chung cho cả Chủ đề (`href = "/search?topic={id}"`) và Tag (tự thêm tiền tố `#`, `href = "/search?tag={name}"`, theo `DD-UI-49`).
- **Tầng gọi API (`API`):**
  - `DiscoveryApi`: cung cấp `getTrendingTopics(cursor?, signal?)` và `getTrendingTags(cursor?, signal?)`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) chịu trách nhiệm gọi backend, gắn xác thực tùy chọn và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `TrendingTopicView`: mô hình một dòng Chủ đề thịnh hành (`id`, `name`, `rank`, `score`, `newPostCount`).
  - `TrendingTagView`: mô hình một dòng Tag thịnh hành (`id`, `name`, `rank`, `score`, `newPostCount`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class HomeFeedPage {
            -activeTab: FeedTab
            -activeSubTab: TrendingSubTab
            -trendingSessionNonce: number
            +handleSubTabChange(sub: TrendingSubTab) void
        }

        class TrendingTabs {
            +subTab: TrendingSubTab
            +sessionNonce: number
            +onSubTabChange(sub: TrendingSubTab) void
        }

        class TrendingTaxonomyList {
            +kind: 'topic' | 'tag'
            +items: TrendingTaxonomyItem[]
            +hasNextPage: boolean
            +onLoadMore() void
        }

        class TrendingRow {
            +rank: number
            +kind: 'topic' | 'tag'
            +name: string
            +href: string
            +points: number
        }
    }

    namespace API {
        class DiscoveryApi {
            +getTrendingTopics(cursor?: string, signal?: AbortSignal) Promise~CursorPage~TrendingTopicView~~
            +getTrendingTags(cursor?: string, signal?: AbortSignal) Promise~CursorPage~TrendingTagView~~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class TrendingTopicView {
            +id: number
            +name: string
            +rank: number
            +score: number
            +newPostCount: number
        }

        class TrendingTagView {
            +id: number
            +name: string
            +rank: number
            +score: number
            +newPostCount: number
        }
    }

    HomeFeedPage *-- TrendingTabs : hiển thị thanh mục con
    TrendingTabs *-- TrendingTaxonomyList : hiển thị bảng Chủ đề hoặc Tag
    TrendingTaxonomyList *-- TrendingRow : render từng dòng xếp hạng
    TrendingTaxonomyList ..> DiscoveryApi : tải trang đầu và cuộn tải tiếp
    TrendingTaxonomyList o-- TrendingTopicView : hiển thị khi kind là topic
    TrendingTaxonomyList o-- TrendingTagView : hiển thị khi kind là tag
    DiscoveryApi ..> SharedApi : gửi request qua apiFetch
    DiscoveryApi ..> TrendingTopicView : trả danh sách Chủ đề
    DiscoveryApi ..> TrendingTagView : trả danh sách Tag
```

[![Biểu đồ lớp phía client — M14 Xem Chủ đề và Tag thịnh hành](diagrams/M14-trending-topics-tags-report-client-classes.svg)](diagrams/M14-trending-topics-tags-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + `JdbcClient` theo `ARCH-001` v0.5, module `vn.ishare.discovery` tầng 7) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `TrendingController` (`/api/v1/trending`): tiếp nhận hai endpoint đối xứng `GET /api/v1/trending/topics?cursor=` và `GET /api/v1/trending/tags?cursor=`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `TrendingService` / `TrendingServiceImpl`: mở giao dịch chỉ đọc `@Transactional(readOnly = true)`, tra bản chụp đã ghim cho Chủ đề hoặc Tag, kiểm tra trạng thái danh mục sống theo lô, tính thứ hạng dẫn xuất `rank` tuần tự (`DD-M05-01`) và mã hóa con trỏ trang kế tiếp.
  - `TrendingSnapshotCache` *(đề xuất thiết kế)*: giữ tối đa 3 lượt tính gần nhất trong bộ nhớ cho cả Chủ đề và Tag để phân trang ổn định giữa các lần cuộn (`GAP-SC-M14-002`).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `TrendingReadRepository` (`JdbcClient`, `ARCH-001` §5.6): nạp khởi động lạnh từ `topic_trending_stats`/`tag_trending_stats` (`loadLatestTopicSnapshot`, `loadLatestTagSnapshot`) và lọc sống danh mục còn hoạt động (`findActiveTopicIds` với `deleted_at IS NULL`, `findActiveTagIds` với `status = 'ACTIVE'`).
- **Tầng thực thể (`Entities`):**
  - `TopicTrendingStat` và `TagTrendingStat` (thuộc quyền sở hữu mã nguồn `vn.ishare.discovery` theo `ARCH-001` §9 #2 & Phụ lục A, không chứa cột `rank`), liên kết tham chiếu tới `Topic` và `Tag`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class TrendingController {
            -trendingService: TrendingService
            +topics(cursor: String) CursorPage~TrendingTopicView~
            +tags(cursor: String) CursorPage~TrendingTagView~
        }
    }

    namespace Service {
        class TrendingService {
            <<interface>>
            +topics(cursor: String) CursorPage~TrendingTopicView~
            +tags(cursor: String) CursorPage~TrendingTagView~
        }

        class TrendingServiceImpl {
            -snapshotCache: TrendingSnapshotCache
            -readRepository: TrendingReadRepository
            +topics(cursor: String) CursorPage~TrendingTopicView~
            +tags(cursor: String) CursorPage~TrendingTagView~
        }

        class TrendingSnapshotCache {
            +latestTopicSnapshot() Optional~TopicTrendingSnapshot~
            +findTopicSnapshot(computedAt: Instant) Optional~TopicTrendingSnapshot~
            +latestTagSnapshot() Optional~TagTrendingSnapshot~
            +findTagSnapshot(computedAt: Instant) Optional~TagTrendingSnapshot~
        }
    }

    namespace Repository {
        class TrendingReadRepository {
            +loadLatestTopicSnapshot() Optional~TopicTrendingSnapshot~
            +loadLatestTagSnapshot() Optional~TagTrendingSnapshot~
            +findActiveTopicIds(candidateIds: List~Long~) Set~Long~
            +findActiveTagIds(candidateIds: List~Long~) Set~Long~
        }
    }

    namespace Entities {
        class TopicTrendingStat {
            -topicId: Long
            -score: int
            -newPostCount: int
            -computedAt: Instant
        }

        class TagTrendingStat {
            -tagId: Long
            -score: int
            -newPostCount: int
            -computedAt: Instant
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
    }

    TrendingController --> TrendingService : gọi nghiệp vụ đọc Chủ đề hoặc Tag
    TrendingService <|.. TrendingServiceImpl
    TrendingServiceImpl --> TrendingSnapshotCache : tra bản chụp đã ghim
    TrendingServiceImpl --> TrendingReadRepository : lọc danh mục còn hoạt động
    TrendingReadRepository ..> TopicTrendingStat : đọc khởi động lạnh
    TrendingReadRepository ..> TagTrendingStat : đọc khởi động lạnh
    TrendingReadRepository ..> Topic : kiểm deletedAt IS NULL
    TrendingReadRepository ..> Tag : kiểm status là ACTIVE
    Topic "1" -- "0..1" TopicTrendingStat : R-M05-15
    Tag "1" -- "0..1" TagTrendingStat : R-M05-16
```

[![Biểu đồ lớp phía server — M14 Xem Chủ đề và Tag thịnh hành](diagrams/M14-trending-topics-tags-report-server-classes.svg)](diagrams/M14-trending-topics-tags-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Chỉ hiển thị Chủ đề chưa xóa mềm (`deleted_at IS NULL`) và Tag `ACTIVE` có `score > 0`; không có mục đồng hạng; thứ hạng `rank` được tính dẫn xuất lúc đọc từ `baseRank + 1` (`DB-M05 DD-M05-01`), giúp khi một Tag vừa bị vô hiệu hóa giữa kỳ thì hạng các mục còn lại tự dồn liền mạch.
- **Đề xuất thiết kế đã ghi nhận:** Giữ tối đa 3 bản chụp trong `TrendingSnapshotCache` cho cả Chủ đề và Tag, dùng khóa hòa cuối `entityId ASC` trong con trỏ (`GAP-SC-M14-002`) và thống nhất sắp xếp tên tiếng Việt `VI_COLLATOR` / `vi-VN-x-icu` (`BR-M05-31`).
- **Phụ thuộc chờ đồng bộ:** Tài liệu `DB-CODE-MODULES` và tiêu đề `CD-M05` cần đồng bộ quyền sở hữu mã nguồn `topic_trending_stats`/`tag_trending_stats` về module `vn.ishare.discovery` theo `ARCH-001` §9 #2 & Phụ lục A.

### 5.14.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.14.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, các nhánh ngoại lệ (`400`/`401`/`403`/`409`/`500`/`503`, danh sách rỗng `GAP-SC-M14-001`, khởi động lạnh cache rỗng) cùng ma trận kiểm chứng `SC-M14-002` được đặc tả chi tiết trong [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Trình bày luồng chuẩn trên màn hình `SCR-M14-01`: người xem chọn mục con `Chủ đề` (`/?sub=topic`) hoặc `Tag` (`/?sub=tag`), tải 20 mục đầu (`rank 1..20`), cuộn tải tiếp các mục còn lại (`rank 21..23`, `nextCursor = null`) rồi bấm một dòng `TrendingRow` để điều hướng sang màn hình duyệt bài theo bộ lọc (`SCR-M06-02`).

```mermaid
sequenceDiagram
    autonumber
    actor V as Người xem
    participant P as HomeFeedPage
    participant T as TrendingTabs
    participant TL as TrendingTaxonomyList
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server

    V->>T: Chọn mục con "Chủ đề" hoặc "Tag"
    T->>P: onSubTabChange("topic" hoặc "tag")
    P->>P: Cập nhật URL ?sub=topic|tag (giữ nguyên trendingSessionNonce)
    P->>TL: Mount TrendingTaxonomyList(kind, sessionNonce)
    TL->>A: getTrendingTopics(undefined) hoặc getTrendingTags(undefined)
    A->>H: apiFetch("/trending/topics" hoặc "/trending/tags", GET)
    H->>S: GET /api/v1/trending/{topics|tags}
    S-->>H: 200 OK CursorPage(20 mục đầu, rank 1..20, nextCursor)
    H-->>A: CursorPage(TrendingTopicView hoặc TrendingTagView)
    A-->>TL: Trang 1 (rank 1..20) và nextCursor
    Note over TL: Render danh sách có thứ tự gồm 20 TrendingRow (DD-UI-49)

    V->>TL: Cuộn tới cuối 20 mục đầu
    TL->>A: getTrendingTopics(nextCursor) hoặc getTrendingTags(nextCursor)
    A->>H: apiFetch("/trending/{topics|tags}", GET, query={ cursor })
    H->>S: GET /api/v1/trending/{topics|tags}?cursor=...
    S-->>H: 200 OK CursorPage(3 mục cuối, rank 21..23, nextCursor=null)
    H-->>A: CursorPage(TrendingTopicView hoặc TrendingTagView)
    A-->>TL: Nối trang 2 (đủ 23 mục), đặt hasNextPage=false và dừng tải thêm

    V->>TL: Bấm một dòng TrendingRow
    TL-->>V: Điều hướng sang /search?topic={id} hoặc /search?tag={name} (SCR-M06-02)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M14 Xem Chủ đề và Tag thịnh hành](diagrams/M14-trending-topics-tags-report-client-sequence.svg)](diagrams/M14-trending-topics-tags-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn mục con Chủ đề hoặc Tag:** Người xem đang ở tab Thịnh hành trên `SCR-M14-01` bấm chọn mục con `"Chủ đề"` hoặc `"Tag"` trên thanh `TrendingTabs`.
2. **Thông báo đổi mục con về trang chủ:** `TrendingTabs` gọi callback `onSubTabChange("topic" | "tag")` lên `HomeFeedPage`.
3. **Cập nhật URL và giữ nguyên phiên Thịnh hành:** `HomeFeedPage` đổi query string sang `?sub=topic` hoặc `?sub=tag`, đồng thời giữ nguyên `trendingSessionNonce` để không làm mất cache phiên `Bài viết` (`SC-M14-001 E3`).
4. **Khởi tạo danh sách Chủ đề hoặc Tag:** `HomeFeedPage` mount `TrendingTaxonomyList(kind, sessionNonce)` tương ứng với mục con đang chọn.
5. **Yêu cầu tải trang đầu từ tầng API:** `TrendingTaxonomyList` gọi `DiscoveryApi.getTrendingTopics(undefined)` hoặc `getTrendingTags(undefined)` (chưa có `cursor`) để lấy 20 mục đầu tiên.
6. **Ủy thác lớp gửi HTTP dùng chung:** `DiscoveryApi` chuyển yêu cầu `GET /trending/topics` hoặc `/trending/tags` xuống `SharedApi.apiFetch`.
7. **Gửi request đọc danh mục lên máy chủ:** `SharedApi` gắn header xác thực tùy chọn và gửi `GET /api/v1/trending/{topics|tags}` tới `Server`.
8. **Nhận phản hồi 20 mục thịnh hành đầu tiên:** `Server` trả `200 OK` chứa `CursorPage` gồm 20 mục điểm dương (`rank = 1..20`) và chuỗi `nextCursor` (kèm `lastDisplayedRank = 20`).
9. **Giải mã payload `CursorPage`:** `SharedApi` chuyển đổi JSON sang `CursorPage(TrendingTopicView | TrendingTagView)` trả về cho `DiscoveryApi`.
10. **Hiển thị 20 dòng `TrendingRow` đầu tiên:** `DiscoveryApi` trả trang 1 về `TrendingTaxonomyList` để render danh sách có thứ tự gồm 20 `TrendingRow` (Chủ đề gắn biểu tượng danh mục, Tag tự gắn tiền tố `#` theo `DD-UI-49`).
11. **Cuộn tới cuối trang 1 để tải tiếp:** Người xem cuộn chạm chân danh sách sau 20 mục đầu, kích hoạt tải trang kế tiếp trên `TrendingTaxonomyList`.
12. **Gửi `nextCursor` sang tầng API tính năng:** `TrendingTaxonomyList` gọi `DiscoveryApi.getTrendingTopics(nextCursor)` hoặc `getTrendingTags(nextCursor)` để đọc tiếp trên cùng bản chụp đã ghim.
13. **Tạo yêu cầu `GET` có tham số `cursor`:** `DiscoveryApi` ủy thác xuống `SharedApi.apiFetch("/trending/{topics|tags}", GET, query = { cursor })`.
14. **Gửi request tải trang cuối tới máy chủ:** `SharedApi` gửi `GET /api/v1/trending/{topics|tags}?cursor=...` tới `Server`.
15. **Nhận 3 mục cuối cùng và tín hiệu hết danh sách:** `Server` trả `200 OK` gồm 3 mục cuối (`rank = 21..23`) và `nextCursor = null`.
16. **Giải mã dữ liệu trang cuối:** `SharedApi` chuyển JSON sang `CursorPage` trả về cho `DiscoveryApi`.
17. **Nối trang 2 và dừng cuộn vô hạn:** `DiscoveryApi` trả trang 2 về `TrendingTaxonomyList` để nối đủ 23 dòng trên giao diện, đặt `hasNextPage = false` và ngừng kích hoạt tải thêm.
18. **Bấm một dòng Chủ đề hoặc Tag:** Người xem bấm vào một `TrendingRow` bất kỳ để duyệt các bài viết thuộc Chủ đề hoặc Tag đó.
19. **Điều hướng sang màn hình tìm kiếm / duyệt bài:** `TrendingTaxonomyList` chuyển người xem sang `/search?topic={id}` hoặc `/search?tag={name}` (không chứa `#`, `SCR-M06-02`).

<!-- sequence-steps:authored:end -->

#### Phía server

Trình bày luồng chuẩn đọc một trang Chủ đề hoặc Tag thịnh hành (`GET /api/v1/trending/{topics|tags}?cursor=...`, giả định đã qua bộ lọc bảo mật chung): tra bản chụp trong `TrendingSnapshotCache`, kiểm tra danh mục còn hoạt động qua `TrendingReadRepository`, tính thứ hạng dẫn xuất `rank` lúc đọc (`DD-M05-01`), mã hóa `nextCursor` (nếu còn trang tiếp) và trả `200 OK CursorPage`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as TrendingController
    participant S as TrendingServiceImpl
    participant SC as TrendingSnapshotCache
    participant R as TrendingReadRepository

    HTTP->>C: GET /api/v1/trending/{topics|tags}?cursor=...
    C->>S: topics(cursor) hoặc tags(cursor)
    Note over S: Mở @Transactional(readOnly = true), giải mã cursor nếu có để lấy computedAt và baseRank
    S->>SC: latestTopicSnapshot()/latestTagSnapshot() hoặc findTopicSnapshot()/findTagSnapshot(computedAt)
    SC-->>S: Snapshot đã xếp (score DESC, newPostCount DESC, VI name ASC, id ASC)
    S->>S: Xác định lô candidateIds sau vị trí cursor
    S->>R: findActiveTopicIds(candidateIds) hoặc findActiveTagIds(candidateIds)
    Note over R: SQL JdbcClient lọc topics.deleted_at IS NULL hoặc tags.status = 'ACTIVE'
    R-->>S: Set(Long) tập ID đang hoạt động
    S->>S: Giữ mục score > 0 thuộc activeIds, cắt tối đa 20 mục, tính rank = baseRank + 1..N (DD-M05-01)
    S->>S: Mã hóa nextCursor (gồm lastDisplayedRank) nếu còn mục thứ 21
    Note over S: Đóng giao dịch chỉ đọc
    S-->>C: CursorPage(TrendingTopicView hoặc TrendingTagView, nextCursor)
    C-->>HTTP: 200 OK JSON CursorPage
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M14 Xem Chủ đề và Tag thịnh hành](diagrams/M14-trending-topics-tags-report-server-sequence.svg)](diagrams/M14-trending-topics-tags-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc Chủ đề hoặc Tag thịnh hành:** `Client` gửi `GET /api/v1/trending/topics?cursor=...` hoặc `/tags?cursor=...` tới `TrendingController` (đã qua bộ lọc bảo mật chung).
2. **Ủy thác xử lý nghiệp vụ xuống tầng service:** `TrendingController` gọi `TrendingServiceImpl.topics(cursor)` hoặc `tags(cursor)`; proxy Spring mở giao dịch chỉ đọc `@Transactional(readOnly = true)` và giải mã `cursor` nếu là yêu cầu cuộn trang tiếp để lấy `computedAt` cùng `baseRank`.
3. **Tra bản chụp xếp hạng trong bộ nhớ đệm:** `TrendingServiceImpl` gọi `latestTopicSnapshot()` / `latestTagSnapshot()` (trang đầu) hoặc `findTopicSnapshot(computedAt)` / `findTagSnapshot(computedAt)` (trang sau) trên `TrendingSnapshotCache`.
4. **Nhận bản chụp đã xếp sẵn theo quy tắc M05:** `TrendingSnapshotCache` trả về danh sách `TaxonomyRankEntry` đã sắp thứ tự xác định `(score DESC, newPostCount DESC, tên tiếng Việt ASC, entityId ASC)`.
5. **Trích xuất lô ứng viên sau vị trí con trỏ:** `TrendingServiceImpl` cắt lô `candidateIds` kế tiếp từ bản chụp (giữ đúng thứ tự xếp hạng đã ghim).
6. **Lọc danh mục còn hoạt động tại thời điểm đọc:** `TrendingServiceImpl` gọi `TrendingReadRepository.findActiveTopicIds(candidateIds)` (kiểm `topics.deleted_at IS NULL`) hoặc `findActiveTagIds(candidateIds)` (kiểm `tags.status = 'ACTIVE'`) để loại bỏ ngay Chủ đề vừa bị xóa mềm hoặc Tag vừa chuyển `DISABLED` giữa hai kỳ tính.
7. **Nhận tập ID đang hoạt động:** `TrendingReadRepository` trả về `Set<Long>` gồm các mã Chủ đề/Tag còn hợp lệ.
8. **Lọc điểm dương, cắt tối đa 20 mục và tính thứ hạng dẫn xuất `rank`:** `TrendingServiceImpl` giữ các mục `score > 0` thuộc `activeIds`, cắt tối đa 20 mục cho trang hiện tại và gán `rank = baseRank + 1..N` ngay lúc đọc (`DB-M05 DD-M05-01`), bảo đảm hạng luôn liên tục không đồng hạng.
9. **Mã hóa con trỏ trang kế tiếp:** Nếu còn mục hợp lệ thứ 21, `TrendingServiceImpl` mã hóa `nextCursor` chứa khóa mục cuối cùng (với `entityId ASC` là khóa hòa cuối) và `lastDisplayedRank`; nếu đã hết trang thì đặt `nextCursor = null`.
10. **Đóng giao dịch chỉ đọc và trả trang kết quả về controller:** Giao dịch kết thúc; `TrendingServiceImpl` trả `CursorPage(TrendingTopicView | TrendingTagView, nextCursor)` về cho `TrendingController`.
11. **Phản hồi thành công về trình duyệt:** `TrendingController` trả `200 OK` kèm JSON `CursorPage` về cho `Client` hiển thị danh sách Chủ đề hoặc Tag thịnh hành.

<!-- sequence-steps:authored:end -->
