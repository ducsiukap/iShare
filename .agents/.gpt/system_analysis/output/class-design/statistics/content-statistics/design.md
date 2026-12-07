# Xem thống kê nội dung — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Admin mở/đổi range trang nội dung, đọc state/moderation/current Topic distributions, post/comment timelines và feedback quality. Phân biệt thời điểm tạo Post với thời điểm published, không lọc bằng public feed visibility.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| range | in/sub | StatPeriod TODAY/LAST_7_DAYS/LAST_30_DAYS/ALL_TIME; mở mới ALL_TIME, đổi range tính lại mọi metric. |
| distributions / charts | out | ContentStatsView với đủ groups kể cả 0 và grid giờ/ngày/tháng UTC+7; không server batch cache. |
| loading / error | out | Skeleton giữ layout; response theo generation/epoch, lỗi không thay số liệu bằng 0. |
| export / extra metrics | sub | Không có export/date picker tùy ý/DAU hoặc metric ngoài FR. |

## 3. Class và sequence client

Route /admin/stats/content. SegmentedControl bốn lựa chọn, DataTable/StatTile/TrendChart theo handoff. Mở mới ALL_TIME, bỏ response cũ khi đổi filter nhanh; không localStorage giữ filter trái SC.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ContentStatsPage {
        -range StatPeriod
        -view ContentStatsView nullable
        -pending boolean
        -error ApiError nullable
        -generation number
        -viewerEpoch number
        +contentStats(input QueryInput) Promise~void~
      }
    }
    namespace API {
      class StatisticsApi {
        +contentStats(input QueryInput) Promise~ContentStatsView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace Models {
      class ContentStatsView {
        +range StatPeriod
        +asOf string
        +from string nullable
        +postStates List~StateCount~
        +moderationStates List~StateCount~
        +topics List~TopicCount~
        +newPosts List~TimeBucket~
        +newComments List~TimeBucket~
        +topicQuality TopicQualityView
      }
      class TimeBucket {
        +key string
        +start string
        +count number
      }
    }
    ContentStatsPage --> StatisticsApi
    StatisticsApi --> SharedApi
    ContentStatsPage --> ContentStatsView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem
    participant ContentStatsPage as ContentStatsPage
    participant StatisticsApi as StatisticsApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>ContentStatsPage: contentStats(input)
    ContentStatsPage->>StatisticsApi: contentStats(input)
    StatisticsApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: GET /api/v1/admin/stats/content?range=
    alt valid result
    Server-->>SharedApi: 200 ContentStatsView
    SharedApi-->>StatisticsApi: ContentStatsView
    StatisticsApi-->>ContentStatsPage: ContentStatsView
    else denied or unavailable
    Server-->>SharedApi: numeric ApiError
    SharedApi-->>StatisticsApi: ApiError
    StatisticsApi-->>ContentStatsPage: failed outcome
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người xem mở boundary hoặc chủ động đổi lựa chọn. Route /admin/stats/content. SegmentedControl bốn lựa chọn, DataTable/StatTile/TrendChart theo handoff. Mở mới ALL_TIME, bỏ response cũ khi đổi filter nhanh; không localStorage giữ filter trái SC.

2. Page chụp filter/cursor, generation và viewerEpoch, bật pending, không coi quyền frontend là authorization server.

3. Feature API dựng GET /api/v1/admin/stats/content?range=; credential do shared auth cấp, không gửi actorRole để tự nhận quyền.

4. Một Server tại HTTP boundary. Backend kiểm current access, query và thời gian theo hợp đồng luồng.

5. Response là safe projection/DTO, không entity graph. Dashboard phải hoàn tất các owner reads hợp lệ; leaderboard phải cùng committed snapshot.

6. Shared apiFetch unwrap numeric envelope, không để feature unwrap lần hai.

7. Chỉ apply khi target/filter/generation/epoch còn khớp. Update rows/charts bằng DTO có kiểu, không ghép các snapshot khác nhau.

8. 400 invalid query/cursor;401 session;403/404 quyền/visibility;409 snapshot đổi;503 flag/lỗi kỹ thuật chỉ khi contract tương ứng cho phép. Không mọi endpoint đều có mọi status.

9. Giữ code số, data.errors/data.reason nếu có, không suy lỗi bằng message hoặc thay data thiếu bằng 0.

10. Clear private DTO khi mất quyền; lỗi query không giả success. Leaderboard flagOFF khi load-more giữ các dòng đã tải theo handoff, chặn request mới, không tự replay.

<!-- sequence-steps:authored:end -->

### UI handoff đã đọc

- [SCR-M15-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop--dark.dc.html): “H”, “Thống kê nội dung”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Bài đăng mới và bình luận mới theo tháng”, “Theo trạng thái kiểm duyệt”, “Theo Chủ đề”.
- [SCR-M15-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop.dc.html): “H”, “Thống kê nội dung”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Bài đăng mới và bình luận mới theo tháng”, “Theo trạng thái kiểm duyệt”, “Theo Chủ đề”.
- [SCR-M15-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--empty--desktop.dc.html): “H”, “Thống kê nội dung”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Bài đăng mới và bình luận mới theo giờ”, “Theo trạng thái kiểm duyệt”, “Theo Chủ đề”.
- [SCR-M15-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--loading--desktop.dc.html): “H”, “Thống kê nội dung”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”.
- [SCR-M15-02--no-feedback--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--no-feedback--desktop.dc.html): “H”, “Thống kê nội dung”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Bài đăng mới và bình luận mới theo tháng”, “Theo trạng thái kiểm duyệt”, “Theo Chủ đề”.

## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace ClassificationAdapter {
      class ContentClassificationQueryServiceImpl {
        +currentTopicCounts(window StatisticsWindow) TopicCountMap
      }
      class TopicClassificationQueryService {
        +currentCatalog() TopicCatalogView
        +countForPosts(postIds List~Long~, catalog TopicCatalogView) TopicCountMap
      }
      class TopicCountAccumulator {
        +add(batch TopicCountMap) void
        +complete(catalog TopicCatalogView) TopicCountMap
      }
    }
    namespace Controller {
      class AdminStatsController {
        +contentStats(principal Principal, range StatPeriod) ContentStatsView
      }
    }
    namespace Service {
      class DashboardService {
        +contentStats(actor ActorContext, period StatPeriod) ContentStatsView
      }
      class DashboardServiceImpl {
        +contentStats(actor ActorContext, period StatPeriod) ContentStatsView
      }
      class StatisticsRangeResolver {
        +resolve(period StatPeriod, asOf Instant) StatisticsWindow
        +buckets(window StatisticsWindow, origin YearMonth) List~BucketKey~
      }
      class StatisticsAccessService {
        +requireAdmin(principal Principal) ActorContext
        +requireLeaderboard(viewer ViewerContext) void
      }
      class StatisticsViewMapper {
        +map(window StatisticsWindow, aggregates StatsAggregate) ContentStatsView
      }
    }
    namespace OwnerPorts {
      class PostAnalyticsQueryService {
        +aggregateContent(window StatisticsWindow) ContentAggregate
        +postCohortKeys(window StatisticsWindow, cursor PostCursor, limit int) PostIdBatch
      }
      class ContentClassificationQueryService {
        +currentTopicCounts(window StatisticsWindow) TopicCountMap
      }
      class TopicQualityService {
        +quality(window StatisticsWindow) TopicQualityView
      }
    }
    namespace DTO {
      class StatisticsWindow {
        +period StatPeriod
        +from Instant nullable
        +asOf Instant
        +zone ZoneId
        +granularity BucketUnit
      }
      class ContentStatsView {
        +range StatPeriod
        +asOf Instant
        +from Instant nullable
        +postStates List~StateCount~
        +moderationStates List~StateCount~
        +topics List~TopicCount~
        +newPosts List~TimeBucket~
        +newComments List~TimeBucket~
        +topicQuality TopicQualityView
      }
      class TimeBucket {
        +key String
        +start Instant
        +count long
      }
    }
    AdminStatsController --> StatisticsAccessService
    AdminStatsController --> DashboardService
    DashboardServiceImpl ..|> DashboardService
    DashboardServiceImpl --> StatisticsRangeResolver
    DashboardServiceImpl --> StatisticsViewMapper
    DashboardServiceImpl --> PostAnalyticsQueryService
    DashboardServiceImpl --> ContentClassificationQueryService
    DashboardServiceImpl --> TopicQualityService
    ContentClassificationQueryServiceImpl ..|> ContentClassificationQueryService
    ContentClassificationQueryServiceImpl --> PostAnalyticsQueryService
    ContentClassificationQueryServiceImpl --> TopicClassificationQueryService
    ContentClassificationQueryServiceImpl --> TopicCountAccumulator
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

GET /api/v1/admin/stats/content với range=today/7d/30d/all trả 200 ContentStatsView. Query sai trả 400, Guest trả 401, người không phải ADMIN trả 403. Không có feature flag gate hoặc export.

Post cohort cho postState, moderationState và Topic dùng createdAt trong window, loại current DRAFT. Trend bài đăng mới dùng publishedAt trong window, vẫn loại current DRAFT. Trend bình luận mới dùng thời điểm tạo/gửi do Post owner xác nhận, gồm replies và bình luận hidden/deleted. Không áp dụng public-feed visibility: nội dung nhóm, anonymous hoặc tác giả DEACTIVATED/DELETED vẫn được đếm theo cohort nguồn.

Tỷ lệ Topic dùng TopicSuggestionFeedback.recordedAt và tập SuggestedTopic/ChosenTopic lịch sử. Tổng tử số là tổng kích thước giao tập của từng feedback; mẫu số là tổng số suggested của cùng cohort. Không tính trung bình phần trăm từng row. Không feedback trả NO_DATA; tử số 0 với mẫu số dương trả 0 thật. Mẫu số bằng 0 khi có feedback vẫn là GAP nguồn.

Topic distribution dùng catalog hiện tại và distinct post/topic. Sau merge A sang B, một bài từng có cả A và B chỉ đếm một lần cho B. Statistics điều phối Post.postCohortKeys theo keyset batch và Topic.countForPosts; Topic không import Post. Mỗi batch ID chỉ đi qua một lần, accumulator chỉ giữ count theo catalog và zero-fill Topic chưa có bài. Đọc cùng read snapshot với các aggregate khác; xem sequence adapter riêng ở cuối tài liệu.

## 6. Thực thi, mutation, transaction, failure và trade-off

Mở mới range ALL_TIME và reset theo SC; đổi range tạo request mới, không đợi realtime push hoặc dùng cache leaderboard. Một request chụp asOf/Clock, mở read snapshot trước mọi owner query và đóng sau mapping. Owner ports tham gia REQUIRED cùng database; không async hoặc REQUIRES_NEW làm lệch snapshot. Authority ingress/final recheck proposal độc lập với snapshot dữ liệu, race role/partial error còn GAP-M15-001.

Zero-fill sau aggregate: TODAY tới giờ asOf,7/30 ngày gồm hôm nay,ALL_TIME từ origin month đã xác định. Source chưa chốt origin hệ thống rỗng; không hardcode 03/2026 fixture làm runtime default. Predicate lower nullable không so>=NULL. DB/group aggregates và owner projection giữ bộ nhớ theo số nhóm/buckets, không load mọi entity để đếm.

Owner query joins bảng của mình, Statistics chỉ assemble scalar views. SQL cross-owner có thể ngắn hơn nhưng phá module và dễ count sai vì joins; truyền mọi raw row làm tốn RAM và lộ dữ liệu. Request error không success một phần bằng số0; nội dung thông báo/redirect và cách trình bày partial failure giữ GAP nguồn.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant AdminStatsController as AdminStatsController
    participant StatisticsAccessService as StatisticsAccessService
    participant DashboardService as DashboardService
    participant StatisticsRangeResolver as StatisticsRangeResolver
    participant PostAnalyticsQueryService as PostAnalyticsQueryService
    participant ContentClassificationQueryService as ContentClassificationQueryService
    participant TopicQualityService as TopicQualityService
    participant StatisticsViewMapper as StatisticsViewMapper
    AdminStatsController->>StatisticsAccessService: requireAdmin(principal)
    StatisticsAccessService-->>AdminStatsController: ActorContext
    AdminStatsController->>DashboardService: contentStats(actor,period)
    DashboardService->>StatisticsRangeResolver: resolve(period,asOf)
    StatisticsRangeResolver-->>DashboardService: StatisticsWindow
    DashboardService->>PostAnalyticsQueryService: aggregateContent(window)
    PostAnalyticsQueryService-->>DashboardService: ContentAggregate
    DashboardService->>ContentClassificationQueryService: currentTopicCounts(window)
    ContentClassificationQueryService-->>DashboardService: TopicCountMap
    DashboardService->>TopicQualityService: quality(window)
    TopicQualityService-->>DashboardService: TopicQualityView
    DashboardService->>StatisticsViewMapper: map(window,aggregates)
    StatisticsViewMapper-->>DashboardService: ContentStatsView
    DashboardService-->>AdminStatsController: ContentStatsView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Kiểm current ADMIN trước mọi owner count, không cho Mod dashboard riêng mình và không lấy quyền từ frontend.

2. Actor hợp lệ không chịu feature flags dashboard; session/account gate vẫn áp.

3. Outer boundary mở read-only REPEATABLE_READ trước các queries theo proposal, lấy asOf một lần.

4. Resolver dùng fixed Clock qua BusinessTime thực, cận dưới calendar VN và nullable ALL_TIME.

5. Cùng window/asOf và transaction được dùng ở mọi owner port; không mỗi phép đếm gọi now riêng.

6. Post owner đếm current nonDRAFT theo createdAt cho state/moderation và trend theo publishedAt; mọi comment gốc/trả lời giữ kể cả hidden/deleted.

7. Owner trả scalar aggregates/time buckets trong cùng snapshot, không foreign entity graph; lỗi không biến thành0 giả.

8. Adapter tại Statistics stream Post cohort IDs tới Topic owner để đếm current classification; không Topic tầng3 gọi Post tầng4.

9. Owner trả scalar aggregates/time buckets trong cùng snapshot, không foreign entity graph; lỗi không biến thành0 giả.

10. Cùng snapshot/window, gọi Topic feedback aggregate và tính ratio theo view-topic-suggestion-quality flow; không AI provider.

11. Owner trả scalar aggregates/time buckets trong cùng snapshot, không foreign entity graph; lỗi không biến thành0 giả.

12. Mapper điền đủ enum groups/buckets thiếu thành0, giữ khác nhau giữa cohort và event trend, không tự tạo no-data ratio cho missing port.

13. DTO chứa range/asOf/from/granularity và các phân bố/series đã kiểm; không secret/PII hoặc report evidence.

14. Chỉ trả200 sau tất cả required reads; permission/partial failure theo source GAP và đề xuất lỗi request, không giữ sensitive cache khi mất quyền.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M15-002

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Hòa mở trang thống kê nội dung. | D-C, mở trang mới, các cờ nguồn có thể Bật hoặc Tắt. | M2 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| M2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. | D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. | END:SUCCESS | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Hòa chọn Hôm nay trên trang đang mở | E1.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E2 | user-choice | M1 | Hòa chọn 7 ngày trên trang đang mở | E2.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E3 | user-choice | M1 | Hòa chọn 30 ngày trên trang đang mở | E3.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E4 | user-choice | M1 | Hòa chọn Toàn thời gian trên trang đang mở | E4.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E5 | user-choice | M1 | Hòa mở lại trang sau khi trước đó đã chọn 7 ngày | E5.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E6 | system | M2 | Group/Chat/Gamification đều Tắt | E6.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E7 | system | M1 | Hôm nay không có dữ liệu nội dung trong snapshot D-C-EMPTY | E7.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E8 | system | M2 | Có dữ liệu bài/bình luận nhưng chưa có phản hồi Topic | E8.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E9 | system | M1 | Hòa xem khoảng có phản hồi hợp lệ nhưng không giữ Topic gợi ý nào | E9.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E10 | system | M2 | AI tổng và Topic suggestion đều Tắt | E10.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E11 | system | M1 | P04 đã chuyển Bị gắn cờ thành Bị Mod ẩn trước lần mở lại | E11.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E12 | system | M1 | M05 đã gộp Topic TA vào T01 trước lượt xem, bài có cả nguồn/đích giữ đích một lần | E12.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |
| E13 | system | M1 | ACT-001 — Guest yêu cầu xem trang. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E13.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E14 | system | M1 | ACT-002 — User An yêu cầu xem trang. Actor khởi tạo ACT-002, kết thúc END:REJECTED. | E14.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E15 | system | M1 | ACT-008 — Mod Minh yêu cầu xem trang. Actor khởi tạo ACT-008, kết thúc END:REJECTED. | E15.1 | FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |

#### SC-M15-002/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | ACT-007 | Hòa chọn khoảng Hôm nay trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=Hôm nay, T=11/11/2026 10:00+07. — E1.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E1.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=6, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=8, Bị gắn cờ=0, Bị Mod ẩn=1. Topic T01=5, T02=2, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 2, 1, 1, 1, 1, 1, 0, 1, 1, 0]. Bình luận mới=[1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=5/6, tử số=5, mẫu số=6. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | ACT-007 | Hòa chọn khoảng 7 ngày trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=7 ngày, T=11/11/2026 10:00+07. — E2.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E2.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. 7 ngày, 05/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 7 cột theo ngày, lưới 2026-11-05…2026-11-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=7, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=9, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=6, T02=3, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[2, 0, 0, 0, 0, 0, 10]. Bình luận mới=[1, 0, 0, 0, 0, 1, 4]. Tỷ lệ Topic=3/4, tử số=6, mẫu số=8. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-007 | Hòa chọn khoảng 30 ngày trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=30 ngày, T=11/11/2026 10:00+07. — E3.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E3.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. 30 ngày, 13/10/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 30 cột theo ngày, lưới 2026-10-13…2026-11-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=7, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=11, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=7, T02=3, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 10]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 1, 4]. Tỷ lệ Topic=7/12, tử số=7, mẫu số=12. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | ACT-007 | Hòa chọn khoảng Toàn thời gian trên trang thống kê. — Khoảng trước=7 ngày, khoảng mới=Toàn thời gian, T=11/11/2026 10:00+07. — E4.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E4.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | ACT-007 | Hòa mở lại trang thống kê. — Lượt trước chọn 7 ngày, yêu cầu hiện tại là mở trang mới. — E5.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E5.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. Group/Chat/Gamification đều Tắt trong snapshot này. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | ACT-007 | Hòa chọn Hôm nay trên thống kê nội dung. — D-C-EMPTY có P15/C10 tháng 3 và F7 tháng 10. — E7.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E7.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-EMPTY. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=0, Tự ẩn=0, Bị từ chối=0, Đã xóa=0, Đã xóa hẳn=0. Kiểm duyệt Bình thường=0, Bị gắn cờ=0, Bị Mod ẩn=0. Topic T01=0, T02=0, T03=0, T04=0, T05=0, T06=0, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Bình luận mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-NO-FEEDBACK. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-007 | Hòa chọn Hôm nay trên thống kê nội dung. — D-C-ZERO có F-ZERO gợi ý T05, chọn T01, mẫu số 1. — E9.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E9.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-ZERO. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=6, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=8, Bị gắn cờ=0, Bị Mod ẩn=1. Topic T01=5, T02=2, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 2, 1, 1, 1, 1, 1, 0, 1, 1, 0]. Bình luận mới=[1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=0, tử số=0, mẫu số=1. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E10

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-AI-OFF. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. AI tổng=Tắt, Topic suggestion=Tắt. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E11

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E11.1 | ACT-007 | Hòa mở lại thống kê nội dung lúc 10:01. — M08 xử lý P04 tại 10:00:30, trạng thái đăng Đã đăng còn, kiểm duyệt hiện tại Bị Mod ẩn. — E11.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E11.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-FRESH. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=0, Bị Mod ẩn=2. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E12

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E12.1 | ACT-007 | Hòa chọn Hôm nay sau khi M05 hoàn thành gộp Topic. — D-C-MERGE trước gộp M01={T01}, M02={TA}, M03={TA,T01}, M04={T06}. Sau gộp TA ra khỏi danh mục, ba bài đầu chỉ có T01. — E12.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E12.2 | SYSTEM | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. — D-C-MERGE. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=4, Tự ẩn=0, Bị từ chối=0, Đã xóa=0, Đã xóa hẳn=0. Kiểm duyệt Bình thường=4, Bị gắn cờ=0, Bị Mod ẩn=0. Topic T01=3, T02=0, T03=0, T04=0, T05=0, T06=1, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0]. Bình luận mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. — END:SUCCESS — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27, FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M05-02.12, FR-M05-02.22 |

#### SC-M15-002/E13

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E13.1 | ACT-001 | Guest yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-001. — E13.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E13.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của Guest bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-02.16 |

#### SC-M15-002/E14

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E14.1 | ACT-002 | User An yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-002. — E14.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E14.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của User An bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-02.16 |

#### SC-M15-002/E15

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E15.1 | ACT-008 | Mod Minh yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-008. — E15.2 — FR-M15-02.01, FR-M15-02.02, FR-M15-02.03, FR-M15-02.04, FR-M15-02.05, FR-M15-02.06, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.10, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.15, FR-M15-02.16, FR-M15-02.17, FR-M15-02.18, FR-M15-02.19, FR-M15-02.20, FR-M15-02.21, FR-M15-02.22, FR-M15-02.23, FR-M15-02.24, FR-M15-02.25, FR-M15-02.26, FR-M15-02.27, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-08, BR-M15-09, BR-M15-17, BR-M15-18, BR-M15-19, BR-M15-21, FR-M03-01.08, FR-M03-17.02, BR-M04-03, BR-M04-08, FR-M05-07.01, FR-M05-07.02, BR-M05-09, FR-M11-14.01, BR-M11-27 |
| E15.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của Mod Minh bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-02.16 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. |
| E1.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=6, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=8, Bị gắn cờ=0, Bị Mod ẩn=1. Topic T01=5, T02=2, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 2, 1, 1, 1, 1, 1, 0, 1, 1, 0]. Bình luận mới=[1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=5/6, tử số=5, mẫu số=6. |
| E2.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. 7 ngày, 05/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 7 cột theo ngày, lưới 2026-11-05…2026-11-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=7, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=9, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=6, T02=3, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[2, 0, 0, 0, 0, 0, 10]. Bình luận mới=[1, 0, 0, 0, 0, 1, 4]. Tỷ lệ Topic=3/4, tử số=6, mẫu số=8. |
| E3.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. 30 ngày, 13/10/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 30 cột theo ngày, lưới 2026-10-13…2026-11-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=7, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=11, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=7, T02=3, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 10]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 1, 4]. Tỷ lệ Topic=7/12, tử số=7, mẫu số=12. |
| E4.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. |
| E5.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. |
| E6.1 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. Group/Chat/Gamification đều Tắt trong snapshot này. |
| E7.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-EMPTY. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=0, Tự ẩn=0, Bị từ chối=0, Đã xóa=0, Đã xóa hẳn=0. Kiểm duyệt Bình thường=0, Bị gắn cờ=0, Bị Mod ẩn=0. Topic T01=0, T02=0, T03=0, T04=0, T05=0, T06=0, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Bình luận mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. |
| E8.1 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-NO-FEEDBACK. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. |
| E9.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-ZERO. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=6, Tự ẩn=1, Bị từ chối=1, Đã xóa=0, Đã xóa hẳn=1. Kiểm duyệt Bình thường=8, Bị gắn cờ=0, Bị Mod ẩn=1. Topic T01=5, T02=2, T03=0, T04=0, T05=0, T06=4, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 2, 1, 1, 1, 1, 1, 0, 1, 1, 0]. Bình luận mới=[1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=0, tử số=0, mẫu số=1. |
| E10.1 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-AI-OFF. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=1, Bị Mod ẩn=1. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. AI tổng=Tắt, Topic suggestion=Tắt. |
| E11.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-FRESH. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái đăng Chờ duyệt=1, Đã đăng=9, Tự ẩn=2, Bị từ chối=1, Đã xóa=1, Đã xóa hẳn=1. Kiểm duyệt Bình thường=13, Bị gắn cờ=0, Bị Mod ẩn=2. Topic T01=8, T02=4, T03=0, T04=0, T05=0, T06=6, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[1, 0, 0, 0, 0, 0, 0, 0, 12]. Bình luận mới=[1, 0, 0, 0, 0, 0, 0, 2, 7]. Tỷ lệ Topic=8/13, tử số=8, mẫu số=13. |
| E12.2 | SUCCESS | Hệ thống kiểm ADMIN, chèn UC001 xác định khoảng/độ hạt. UC004 lấy bài hiện khác Nháp theo thời điểm tạo để đếm trạng thái đăng/kiểm duyệt và từng Topic hiện tại, gồm bài nhóm/ẩn danh/bài ẩn hoặc đã xóa theo trạng thái chính bài. Bài nhiều Topic góp một lần mỗi Topic, quan hệ sau gộp được dùng. UC002 lập riêng chuỗi bài theo thời điểm đăng và mọi bình luận gốc/trả lời theo thời điểm đăng, gồm bản ghi về sau ẩn/xóa. UC-M13-010 tính tổng giao gợi ý/chọn cuối chia tổng gợi ý của phản hồi đã ghi trong khoảng, gồm dữ liệu đã ẩn danh. Trả đầy đủ phân bố, hai biểu đồ và tỷ lệ hoặc không có dữ liệu. Dữ liệu kết quả theo bước: D-C-MERGE. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái đăng Chờ duyệt=0, Đã đăng=4, Tự ẩn=0, Bị từ chối=0, Đã xóa=0, Đã xóa hẳn=0. Kiểm duyệt Bình thường=4, Bị gắn cờ=0, Bị Mod ẩn=0. Topic T01=3, T02=0, T03=0, T04=0, T05=0, T06=1, T07=0, T08=0, T09=0, T10=0, T11=0. Bài mới=[0, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0]. Bình luận mới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. Tỷ lệ Topic=không có dữ liệu, tử số=0, mẫu số=0. |
| E13.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của Guest bị từ chối trước bước tổng hợp. |
| E14.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của User An bị từ chối trước bước tổng hợp. |
| E15.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của Mod Minh bị từ chối trước bước tổng hợp. |

## 9. Automation và FR/BR

| ID | Yêu cầu nguồn |
|---|---|
| FR-M13-10.01 | Hệ thống phải tính tỷ lệ Topic gợi ý được giữ lại bằng số Topic AI gợi ý mà tác giả giữ lại chia cho tổng số Topic AI gợi ý, trên các phản hồi gợi ý Topic của M05, kể cả phản hồi của tài khoản đã xóa (BR-M13-29, BR-M13-23). |
| FR-M13-10.02 | Hệ thống phải tính tỷ lệ cho khoảng thời gian Admin chọn trong bộ lọc của M15 (Hôm nay, 7 ngày, 30 ngày, Toàn thời gian), xếp mỗi phản hồi theo lúc nó được ghi, theo giờ Việt Nam (BR-M13-29). |
| FR-M13-10.03 | Nếu khoảng thời gian chọn không có phản hồi gợi ý Topic nào, hệ thống phải báo không có dữ liệu thay vì một tỷ lệ (BR-M13-29). |
| FR-M13-10.04 | Hệ thống phải cung cấp tỷ lệ cho bảng thống kê Nội dung của M15, nơi chỉ Admin xem được. |
| FR-M13-10.05 | Hệ thống phải không có thao tác đánh dấu dự đoán của AI là đúng hay sai (BR-M13-24). |
| FR-M13-10.06 | Hệ thống phải không tính chỉ số chất lượng cho AI kiểm duyệt (BR-M13-24). |
| FR-M13-10.07 | Hệ thống phải không gửi kết quả đánh giá cho dịch vụ AI và không dùng kết quả để train lại mô hình (BR-M13-24). |
| BR-M13-23 | Sự kiện |
| BR-M13-24 | Ràng buộc |
| BR-M13-29 | Tính toán |
| FR-M15-02.01 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện số bài viết theo sáu trạng thái đăng Chờ duyệt, Đã đăng, Tự ẩn, Bị từ chối, Đã xóa, Đã xóa hẳn (BR-M15-08, BR-M15-21). |
| FR-M15-02.02 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện số bài viết theo từng trạng thái kiểm duyệt Bình thường, Bị gắn cờ, Bị Mod ẩn (BR-M15-08). |
| FR-M15-02.03 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện xu hướng bài viết mới dạng biểu đồ, xếp mỗi bài theo thời điểm đăng (BR-M15-08, BR-M15-21). |
| FR-M15-02.04 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện số bài viết theo từng Topic trong danh mục Topic hiện tại (BR-M15-08). |
| FR-M15-02.05 | Hệ thống phải đếm bài của một Topic đã được gộp vào Topic khác ở Topic đích (BR-M15-17). |
| FR-M15-02.06 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện xu hướng bình luận mới dạng biểu đồ, đếm mọi bình luận đăng trong khoảng theo thời điểm đăng, kể cả bình luận về sau bị ẩn hoặc bị xóa (BR-M15-08, BR-M15-21). |
| FR-M15-02.07 | Khi Admin mở trang thống kê nội dung, hệ thống phải hiện tỷ lệ Topic gợi ý được giữ lại của khoảng thời gian chọn, do M13 tính (BR-M15-09). |
| FR-M15-02.08 | Nếu khoảng thời gian chọn không có phản hồi gợi ý Topic nào, hệ thống phải báo không có dữ liệu ở chỉ số tỷ lệ Topic gợi ý được giữ lại thay vì một tỷ lệ (BR-M15-09). |
| FR-M15-02.09 | Trong khi công tắc AI tổng hoặc công tắc Topic suggestion tắt, hệ thống phải vẫn hiện tỷ lệ Topic gợi ý được giữ lại tính từ các phản hồi đã ghi trong khoảng thời gian chọn (BR-M15-09). |
| FR-M15-02.10 | Hệ thống phải không có chỉ số số upvote theo ngày, Tag phổ biến, tỷ lệ bài trong nhóm so với bài độc lập, tỷ lệ bài ẩn danh, chỉ số chất lượng của AI kiểm duyệt (BR-M15-16). |
| FR-M15-02.11 | Khi Admin chọn một khoảng thời gian khác, hệ thống phải tính lại mọi chỉ số của trang theo khoảng đó (BR-M15-03). |
| FR-M15-02.12 | Hệ thống phải chỉ cho chọn khoảng thời gian trong bốn lựa chọn Hôm nay, 7 ngày, 30 ngày, Toàn thời gian; không có chọn khoảng tùy ý (BR-M15-03). |
| FR-M15-02.13 | Hệ thống phải tính số liệu từ dữ liệu hiện có tại lúc Admin mở trang hoặc đổi khoảng thời gian, không dùng số liệu tính sẵn từ trước (BR-M15-05). |
| FR-M15-02.14 | Hệ thống phải xếp mỗi dữ liệu vào khoảng thời gian theo ngày giờ Việt Nam của thời điểm gắn với nó (BR-M15-04). |
| FR-M15-02.15 | Nếu trong khoảng đã chọn không có dữ liệu nào thuộc một nhóm, hệ thống phải hiện số 0 cho nhóm đó. |
| FR-M15-02.16 | Nếu người chưa đăng nhập hoặc tài khoản không có vai trò ADMIN mở trang, hệ thống phải từ chối (BR-M15-01). |
| FR-M15-02.17 | Hệ thống phải cho Admin mở trang mà không phụ thuộc cờ tính năng nào (BR-M15-02). |
| FR-M15-02.18 | Hệ thống phải không có thao tác xuất số liệu của trang ra tệp (BR-M15-15). |
| FR-M15-02.19 | Hệ thống phải không đếm bài đang ở trạng thái Nháp ở bất kỳ chỉ số nào của trang thống kê nội dung (BR-M15-21). |
| FR-M15-02.20 | Hệ thống phải đếm bài trong nhóm và bài ẩn danh như mọi bài viết khác (BR-M15-21). |
| FR-M15-02.21 | Hệ thống phải xếp bài vào khoảng thời gian theo thời điểm tạo bài ở các chỉ số theo trạng thái đăng, trạng thái kiểm duyệt và Topic (BR-M15-21). |
| FR-M15-02.22 | Hệ thống phải đếm một bài có nhiều Topic một lần ở mỗi Topic của bài (BR-M15-21). |
| FR-M15-02.23 | Khi Admin mở trang, hệ thống phải chọn sẵn khoảng Toàn thời gian (BR-M15-03). |
| FR-M15-02.24 | Hệ thống phải đếm ở mọi chỉ số của trang các đối tượng được tạo, hoặc các sự kiện xảy ra, trong khoảng đã chọn, và xếp nhóm theo trạng thái của đối tượng tại lúc xem (BR-M15-18). |
| FR-M15-02.25 | Khi Admin chọn 7 ngày hoặc 30 ngày, hệ thống phải lấy khoảng từ 00:00 của ngày thứ 7 hoặc thứ 30 tính lùi cả hôm nay, giờ Việt Nam, tới lúc xem (BR-M15-04). |
| FR-M15-02.26 | Hệ thống phải chia biểu đồ xu hướng theo giờ khi chọn Hôm nay, theo ngày khi chọn 7 ngày hoặc 30 ngày, theo tháng khi chọn Toàn thời gian (BR-M15-19). |
| FR-M15-02.27 | Hệ thống phải đếm bài theo trạng thái đăng, trạng thái kiểm duyệt và Topic của chính bài, kể cả bài bị ẩn vì tác giả ở trạng thái DEACTIVATED, DELETED, vì nhóm của bài bị ẩn, hoặc bài bị gỡ khỏi nhóm (M11) (BR-M15-21). |
| BR-M15-01 | Ràng buộc |
| BR-M15-02 | Sự kiện |
| BR-M15-03 | Ràng buộc |
| BR-M15-04 | Ràng buộc |
| BR-M15-05 | Sự kiện |
| BR-M15-08 | Sự kiện |
| BR-M15-09 | Tính toán |
| BR-M15-17 | Suy diễn |
| BR-M15-18 | Ràng buộc |
| BR-M15-19 | Ràng buộc |
| BR-M15-21 | Ràng buộc |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: D-C fixture: states1/9/2/1/1/1,moderation13/1/1;newPosttrend theo publishedAt khác cohort createdAt.
- IMP-02: Bài tạo trước 7d nhưng published trong 7d chỉ vào trend,không state cohort;current DRAFT không metric nào.
- IMP-03: Merge Topic A→B: Post có A+B chỉ count B một lần; catalog không có bài vẫn 0, giữ hidden/group/anonymous/author DELETED.
- IMP-04: Có content nhưng không có feedback chỉ làm quality NO_DATA; ratio tử số 0 với mẫu số dương phải trả 0 thật.
- IMP-05: Range TODAY/7/30 VN đúng mốc, future records sau asOf không đếm; thiếu group/bucket điền 0, không dữ liệu hôm nay vẫn đủ lưới.
- IMP-06: Mở mới sau lần trước chọn 7d reset ALL_TIME; flags OFF không chặn ADMIN, Guest/User/Mod bị chặn trước query.
- IMP-07: Failure owner port không trả 0/partial success giả; integration kiểm isolation để các phép đếm cùng snapshot.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M15-001 | NOTE-M15-01 / FR-M15-01.09, FR-M15-01.12, FR-M15-02.13, FR-M15-02.16, FR-M15-03.13, FR-M15-03.16, BR-M15-01, BR-M15-05 | Nội dung thông báo/đích chuyển khi từ chối, lỗi hoặc kết quả một phần, quyền/dữ liệu đổi giữa các phép đếm trong cùng lượt. | Ba SC. Từ chối quyền đã có kết thúc REJECTED, câu báo/đích chuyển còn mở. Các đường tính dùng nguồn ổn định trong lượt, thay đổi trước lượt có E tính lại đầy đủ. | yes | open | - |

| GAP-SC-M15-002 | NOTE-M15-02 / BR-M15-03, BR-M15-19 | Mốc đầu lưới tháng Toàn thời gian khi triển khai hoặc toàn hệ thống chưa có dữ liệu. | UC001/002 và ba SC. D-CALENDAR dùng ví dụ đã biết tháng bắt đầu 03/2026 để minh họa, mốc thực tế cần xác nhận. Các đường rỗng dùng Hôm nay có lưới xác định. | yes | open | - |

| GAP-SC-M15-004 | NOTE-M15-04 / NOTE-M13-04 / BR-M15-09, BR-M13-29 | Có phản hồi trong khoảng nhưng tổng số Topic gợi ý bằng 0. US-M13 revision 2.3 ghi nhận Phụ lục A của FR-M13-10.03 nêu tổng bằng 0 không có giá trị, còn thân FR chỉ xác định tập phản hồi rỗng. Cần quyết định áp dụng khi có phản hồi nhưng mẫu số bằng 0. | UC-M13-010 và SC002. Chưa có quy tắc phép chia cho trường hợp này. Các đường tỷ lệ dùng mẫu số dương, no-data dành cho tập phản hồi rỗng. | yes | open | - |

| GAP-SC-M13-004 | NOTE-M13-04 / FR-M13-10.01, FR-M13-10.03, BR-M13-29, FR-M05-02.12 | Tập phản hồi có bản ghi nhưng tổng số Topic gợi ý bằng 0. US-M13 revision 2.3 ghi nhận Phụ lục A của FR-M13-10.03 nêu tổng bằng 0 không có giá trị, còn thân FR chỉ xác định tập phản hồi rỗng. Cần quyết định áp dụng khi có phản hồi nhưng mẫu số bằng 0. | SC008/UC010. Công thức có mẫu số 0, nguồn mới xác định no-data cho tập phản hồi rỗng. | yes | open | - |


Các giải pháp kỹ thuật đã nêu để review không tự đóng source GAP hoặc biến thành BA approval. Chỉ gen nhánh đã rõ hoặc proposal được chấp nhận, giữ kết quả nhánh chưa chốt trong decision register.

## 12. Nguồn và SHA-256

| Nguồn | SHA-256 |
|---|---|
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md) | `c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1` |
| [.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md) | `56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6` |
| [source/backend/src/main/java/vn/ishare/common/util/time/BusinessTime.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/util/time/BusinessTime.java) | `7ff2ee4fcde4054bb0fa7ee50c9de95b3824da1e4dc5d29e4ba39dc6eeeea493` |
| [source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/StatPeriod.java) | `3ac523fd2e9d67cec73c88633df603addbfe66428378696159932abe7619ac87` |
| [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java) | `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/enums/VerificationLevel.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/enums/VerificationLevel.java) | `745c1564ddd16fd022b809f52649a699a0e409edb76d39498b5846cba55e28d8` |
| [source/backend/src/main/java/vn/ishare/post/entity/Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java) | `7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4` |
| [source/backend/src/main/java/vn/ishare/post/entity/Comment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Comment.java) | `0ad9c5cd96a9ab8d02d3bf62b9f902d1c98484cb11805af2630e4d0984767704` |
| [source/backend/src/main/java/vn/ishare/post/entity/Upvote.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Upvote.java) | `d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java) | `b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java) | `72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java) | `79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe` |
| [source/frontend/src/features/statistics/routes.tsx](../../../../../../../source/frontend/src/features/statistics/routes.tsx) | `b4cb907f04c879163d3683372386588173044d78497a5c406ddb0452e0346d19` |
| [docs/specs/design/screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md) | `61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539` |
| [docs/specs/design/handoff/routes.md](../../../../../../../docs/specs/design/handoff/routes.md) | `aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5` |
| [docs/specs/design/handoff/UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md) | `3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071` |
| [docs/specs/design/DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md) | `44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2` |
| [.agents/.gpt/system_analysis/output/class-design/post/upvote-content/design.md](../../post/upvote-content/design.md) | `f2123ac05c99d938f5d4eecb04b8ca29e1c8d079a96bf581d78db09223331448` |
| [.agents/.gpt/system_analysis/output/class-design/user/view-profile/design.md](../../user/view-profile/design.md) | `c0c9b60d0dc4623a4b1459c243e9da73a5b081a276b0a7db7272a31a8537f9d5` |
| [.agents/.gpt/system_analysis/output/class-design/topic/suggest-and-confirm-topic/design.md](../../topic/suggest-and-confirm-topic/design.md) | `e24d4a4c9c2d6d7cd09fc39fefe53c8d002e2b406213cdc307e7fc8f1b028346` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-post-appeal/design.md](../../administration/resolve-post-appeal/design.md) | `f0c062f787edf7180586cc16dfa0e4a864f6a1364e7c5dd188e592a0552bd809` |
| [.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md) | `d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/CONTRACTS.md](../CONTRACTS.md) | `f6b8605baca7b8d5eab8e5fd0f9eca75e84a634ddf92fe1271258d1060e64c77` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/fr/FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md) | `7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430` |
| [docs/specs/us/US-M12.md](../../../../../../../docs/specs/us/US-M12.md) | `9528b1ec4c5c7e61336126d1d6c53c79ea2b7d2db6434b2dd61056d4057f74d9` |
| [docs/specs/scenarios/M12/SC-M12.md](../../../../../../../docs/specs/scenarios/M12/SC-M12.md) | `2a6d2360bc2b254b45cdb3d1d015f0c7b5eff4eb430569414a499849b1af3099` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [docs/specs/fr/FR-M15.md](../../../../../../../docs/specs/fr/FR-M15.md) | `a35e509a64d314b76ddb49a2c077b360e6a70dd6366123b7900917f19780d3a1` |
| [docs/specs/us/US-M15.md](../../../../../../../docs/specs/us/US-M15.md) | `f14d00fd3a680e2914a13115d9d6a1f1f8ce7418e1cdafffcf57189b0f25f94a` |
| [docs/specs/scenarios/M15/SC-M15.md](../../../../../../../docs/specs/scenarios/M15/SC-M15.md) | `db152d9ecab770e7441ca4584bb8fb3e5e83c1de100401e84c9955a50e6eb1ea` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java) | `6e79411355b43adf31821e36dac142abe03c1941b2bf22147a1e5faf8ba9b7b4` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java) | `d35e737ba456b11fa7c446cfc3f3067364e88a33982ab5641041c58d6ee787fc` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java) | `6991fa0ee88a532d8a5f1785ec1f392b2fe5d1c67045a355a1e768f9c660fd49` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java) | `ef375928b10f3f0669ce516c174e70d4f23147c2cd5dbd07e1c05112b3f92188` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java) | `39c10d911540d3a80e10aae3fa6a3ea8c97a2c5a1e24955dfa85843e287fd557` |
| [source/backend/src/main/java/vn/ishare/statistics/enums/LeaderboardPeriod.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/enums/LeaderboardPeriod.java) | `a335cea3c947fc3868563bfe443913df5c6dc6269af2230f3faf9c5d70bc1819` |
| [source/frontend/src/features/statistics/pages/ContentStatsPage.tsx](../../../../../../../source/frontend/src/features/statistics/pages/ContentStatsPage.tsx) | `9327201c679e778352bb79353f5f1b87f5f4f121dbc128da9565c6f5090ac6c9` |
| [source/frontend/src/features/statistics/pages/LeaderboardPage.tsx](../../../../../../../source/frontend/src/features/statistics/pages/LeaderboardPage.tsx) | `0a8f6f8a2e1c0345ed470d35829c2e4d25f2a43d77940d18c359e1a0d79f1c52` |
| [source/frontend/src/features/statistics/pages/ModerationStatsPage.tsx](../../../../../../../source/frontend/src/features/statistics/pages/ModerationStatsPage.tsx) | `603c15df208cf07cf87c71e8071fa6c94af4a76cecd95b6dd292acdd7396b5a1` |
| [source/frontend/src/features/statistics/pages/UserStatsPage.tsx](../../../../../../../source/frontend/src/features/statistics/pages/UserStatsPage.tsx) | `9e5a5d682398f85641a3f51765e0dc5b4a45404d464d2ac7257626248548e4c0` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop--dark.dc.html) | `f8170194b5b6484966725f7f45632df564b7faabb83cd287d8a4b07ed3cca619` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--default--desktop.dc.html) | `0a3e64a481a1d98c6925c41c43bc9efa4e0f988f97d1f130761ad7183d0418dc` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--empty--desktop.dc.html) | `4802c21d86e00fb3a58f9b6f083d51834494f895eca639ec4fcda3affe0b5b65` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--loading--desktop.dc.html) | `c121107ba6b3ab269b53f1adc287acd94d8656a7d0bd48c2f392900c660f8f63` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-02--no-feedback--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-02--no-feedback--desktop.dc.html) | `69ef6730562b75ee2dfb83c193c0983f7b47fd30a9323d434c169729f6e5e2b5` |

## Adapter cohort Post–Topic: call order bổ sung

ContentClassificationQueryServiceImpl thuộc Statistics, không Topic owner import Post. Các owner reads tham gia cùng snapshot; Topic currentCatalog được chụp một lần để fill0 và tránh gộp lại lịch sử feedback.

```mermaid
sequenceDiagram
    autonumber
    participant ContentClassificationQueryServiceImpl as ContentClassificationQueryServiceImpl
    participant PostAnalyticsQueryService as PostAnalyticsQueryService
    participant TopicClassificationQueryService as TopicClassificationQueryService
    participant TopicCountAccumulator as TopicCountAccumulator
    ContentClassificationQueryServiceImpl->>TopicClassificationQueryService: currentCatalog()
    TopicClassificationQueryService-->>ContentClassificationQueryServiceImpl: TopicCatalogView
    loop bounded Post cohort pages
    ContentClassificationQueryServiceImpl->>PostAnalyticsQueryService: postCohortKeys(window,cursor,limit)
    PostAnalyticsQueryService-->>ContentClassificationQueryServiceImpl: PostIdBatch
    ContentClassificationQueryServiceImpl->>TopicClassificationQueryService: countForPosts(postIds,catalog)
    TopicClassificationQueryService-->>ContentClassificationQueryServiceImpl: TopicCountMap
    ContentClassificationQueryServiceImpl->>TopicCountAccumulator: add(batch)
    end
    ContentClassificationQueryServiceImpl->>TopicCountAccumulator: complete(catalog)
    TopicCountAccumulator-->>ContentClassificationQueryServiceImpl: TopicCountMap
```

[![Sequence — classification-cohort-sequence](diagrams/classification-cohort-sequence.svg)](diagrams/classification-cohort-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Topic owner cấp danh mục hiện tại, gồm Topic chưa có bài; không query Topic table trực tiếp tại Statistics.

2. Catalog scalar/IDs dùng chung cho mọi batch trong request snapshot.

3. Post owner query nonDRAFT createdAt trong window, trả IDs theo keyset, giữ hidden/group/anonymous/authordeleted theo stats semantics.

4. Batch hữu hạn; không truyền whole Post cohort vào RAM hoặc Topic service gọi Post ngược tầng.

5. Topic owner chỉ query own PostTopic/Topic, distinct(postId,topicId) trước count và local post_id IN batch.

6. Scalar counts theo current Topic, source merge đã dedup relation không double count A+B.

7. Statistics cộng counts giữa các Post ID batches không trùng, memory theo số Topic, không theo số Post.

8. Điền0 cho catalog Topics không có Post trong cohort.

9. Map hoàn chỉnh đưa vào ContentStatsView; không thay historical suggested/chosen IDs để tính quality.

<!-- sequence-steps:authored:end -->

