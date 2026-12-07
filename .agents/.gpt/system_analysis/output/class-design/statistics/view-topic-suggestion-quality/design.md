# Xem tỷ lệ Topic gợi ý được giữ lại — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Admin mở ContentStats hoặc đổi range để xem tỷ lệ giữ lại từ feedback Topic đã lưu. Đây là một ô của ContentStats response, không endpoint/AI provider mới. Source M13 formula nay do Statistics phối hợp Topic owner theo module code mới.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| range | in/sub | TODAY/7D/30D/ALL; cùng request window/asOf với ContentStats. |
| feedback counts | out | TopicQualityView feedbackCount,retainedCount,suggestedCount,ratio/state; đủ counts để kiểm công thức. |
| no-feedback | out | Không feedback→NO_DATA, ratio=null; denominator>0 numerator0→AVAILABLE ratio0, không đồng nhất. |
| flag / export | out | AI/Topic flags OFF vẫn xem lịch sử; không export hoặc đánh dấu dự đoán đúng/sai. |

## 3. Class và sequence client

Dùng cùng ContentStatsPage và SegmentedControl, chỉ ô tỷ lệ là trọng tâm flow này. Mở mới ALL_TIME; no-feedback ghi Chưa có dữ liệu, ratio0 hiển thị0% thật. Các metric khác theo content-statistics.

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
        +topicQuality TopicQualityView
      }
      class TopicQualityView {
        +state QualityState
        +feedbackCount number
        +retainedCount number
        +suggestedCount number
        +ratio number nullable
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

1. Người xem mở boundary hoặc chủ động đổi lựa chọn. Dùng cùng ContentStatsPage và SegmentedControl, chỉ ô tỷ lệ là trọng tâm flow này. Mở mới ALL_TIME; no-feedback ghi Chưa có dữ liệu, ratio0 hiển thị0% thật. Các metric khác theo content-statistics.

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
    namespace Controller {
      class AdminStatsController {
        +content(principal Principal, range StatPeriod) ContentStatsView
      }
    }
    namespace Service {
      class DashboardService {
        +contentStats(actor ActorContext, period StatPeriod) ContentStatsView
      }
      class DashboardServiceImpl {
        +contentStats(actor ActorContext, period StatPeriod) ContentStatsView
      }
      class TopicQualityService {
        +quality(window StatisticsWindow) TopicQualityView
      }
      class TopicQualityServiceImpl {
        +quality(window StatisticsWindow) TopicQualityView
      }
      class StatisticsRangeResolver {
        +resolve(period StatPeriod, asOf Instant) StatisticsWindow
        +buckets(window StatisticsWindow, origin YearMonth) List~BucketKey~
      }
      class StatisticsAccessService {
        +requireAdmin(principal Principal) ActorContext
        +requireLeaderboard(viewer ViewerContext) void
      }
    }
    namespace OwnerPorts {
      class TopicAnalyticsQueryService {
        +feedbackCounts(window StatisticsWindow) TopicFeedbackCounts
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
      class TopicFeedbackCounts {
        +feedbackCount long
        +retainedCount long
        +suggestedCount long
      }
      class TopicQualityView {
        +state QualityState
        +feedbackCount long
        +retainedCount long
        +suggestedCount long
        +ratio BigDecimal nullable
      }
      class ContentStatsView {
        +range StatPeriod
        +asOf Instant
        +topicQuality TopicQualityView
      }
    }
    AdminStatsController --> StatisticsAccessService
    AdminStatsController --> DashboardService
    DashboardServiceImpl ..|> DashboardService
    DashboardServiceImpl --> TopicQualityService
    TopicQualityServiceImpl ..|> TopicQualityService
    TopicQualityServiceImpl --> TopicAnalyticsQueryService
    DashboardServiceImpl --> StatisticsRangeResolver
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

HTTP vẫn GET `/api/v1/admin/stats/content?range=today\|7d\|30d\|all`. Full ContentStatsView contract tại content-statistics flow; sơ đồ ở đây tập trung field topicQuality. Không tạo `/ai/quality` hoặc `/statistics/feedback/export`.

Topic owner query feedback.recordedAt trong window, không suggestion.createdAt hoặc post.createdAt. Aggregate từng feedback trước: distinct SuggestedTopic IDs, distinct ChosenTopic IDs và intersection của hai sets; sau đó SUM toàn cohort. Không AVG(perFeedbackRatio), không Cartesian join làm nhân numerator/denominator. Topic merge/delete không rewrite historical Suggested/Chosen IDs theo contract Topic; không filter current Post visibility/author FK bị detach khi DELETED.

Nếu feedbackCount0 → state NO_DATA, ratio=null. Nếu denominator>0 → AVAILABLE, ratio=retained/suggested, numerator0 vẫn0 thật. Proposed wire ratio0..1 và raw counts; FE format percent, không chia thêm100. Precision/display rounding là kỹ thuật, nghiệm thu công thức bằng counts8/13, không dựa text làm tròn chưa đặc tả. feedbackCount>0/denominator0 giữ typed undecided branch, không tự gán0%/100%/NO_DATA; HTTP/UI outcome nhánh đó còn GAP004 cần review.

Không đọc AiDecisionLog, không gửi kết quả cho provider/train. Port TopicAnalyticsQueryService là thêm vào Topic owner, source entity Feedback(recordedAt,suggestion) đã có nhưng query aggregate chưa có. Các child joins là owner-local của Topic.

## 6. Thực thi, mutation, transaction, failure và trade-off

Dashboard service kiểm ADMIN qua User/current gate rồi mở read snapshot chung cho content và quality. StatisticsRangeResolver cấp một window/asOf; Topic query cùng REQUIRED transaction để counts không trượt khỏi các metric khác. Quality service chỉ tính tỷ lệ trên scalar aggregates, không nạp feedback history toàn bộ vào RAM.

Missing owner result/error không được giả0/no-data để trả partial success. Chính sách lỗi whole dashboard và quyền đổi giữa các phép đếm còn GAP-M15-001; technical proposal fail request và clear private DTO khi mất quyền, không coi đã chốt copy/redirect.

Aggregate ở Topic giữ SQL local và giảm payload; chuyển raw sets sang Statistics dễ debug nhưng tốn RAM/network và dễ leak lịch sử. Không thêm historical report table/cache vì số liệu phải tính khi mở/đổi range.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant AdminStatsController as AdminStatsController
    participant StatisticsAccessService as StatisticsAccessService
    participant DashboardService as DashboardService
    participant StatisticsRangeResolver as StatisticsRangeResolver
    participant TopicQualityService as TopicQualityService
    participant TopicAnalyticsQueryService as TopicAnalyticsQueryService
    AdminStatsController->>StatisticsAccessService: requireAdmin(principal)
    StatisticsAccessService-->>AdminStatsController: ActorContext
    AdminStatsController->>DashboardService: contentStats(actor,period)
    DashboardService->>StatisticsRangeResolver: resolve(period,asOf)
    StatisticsRangeResolver-->>DashboardService: StatisticsWindow
    DashboardService->>TopicQualityService: quality(window)
    TopicQualityService->>TopicAnalyticsQueryService: feedbackCounts(window)
    TopicAnalyticsQueryService-->>TopicQualityService: TopicFeedbackCounts
    TopicQualityService-->>DashboardService: TopicQualityView
    DashboardService-->>AdminStatsController: ContentStatsView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Gate kiểm current ADMIN; Guest/User/Mod kể cả Mod tự xem số liệu của mình bị từ chối trước aggregate.

2. Không lấy role từ body hoặc UI menu; feature flags không chặn dashboard.

3. Cùng endpoint ContentStats, không một request quality tạo range/asOf khác metric còn lại.

4. Fixed Clock một lượt xác định Vietnam calendar boundaries; ALL_TIME không lower predicate.

5. Window được truyền nguyên vẹn vào Topic port trong read snapshot hiện tại.

6. Statistics phụ trách công thức/DTO, không gọi AI provider hoặc log để tính chất lượng.

7. Topic owner aggregate từng feedback theo recordedAt, count sets/intersection độc lập trước SUM, giữ dữ liệu sau anonymize/delete author.

8. Counts giữ feedbackCount, numerator và denominator; không trả whole raw feedback graph.

9. No feedback→NO_DATA; denominator positive tính đúng tổng/tổng. Zero denominator có records không bị silently no-data và còn GAP004.

10. Compose topicQuality với các metric của content-statistics flow trong cùng snapshot; chỉ return full valid DTO sau các reads cần thiết.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M13-008

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Hòa mở thống kê Nội dung để xem tỷ lệ Topic gợi ý được giữ lại. | Bộ lọc mặc định Toàn thời gian, D-FEEDBACK, T. | M2 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| M2 | SYSTEM | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ phản hồi đầu tiên đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. | Toàn thời gian, records=F1–F7, numerator=8, denominator=13, ratio=8/13≈61.538%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. | END:SUCCESS | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Hòa chọn bộ lọc Hôm nay | E1.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E2 | user-choice | M1 | Hòa chọn bộ lọc 7 ngày | E2.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E3 | user-choice | M1 | Hòa chọn bộ lọc 30 ngày | E3.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E4 | system | M2 | Khoảng được chọn chưa có phản hồi M05 | E4.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E5 | system | M2 | Có phản hồi hợp lệ với Topic gợi ý nhưng tác giả giữ lại 0 Topic gợi ý | E5.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E6 | system | M2 | AI tổng hoặc Topic suggestion Tắt | E6.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E7 | system | M1 | ACT-001 — Guest yêu cầu tỷ lệ từ thống kê Nội dung. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E7.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E8 | system | M1 | ACT-002 — User An yêu cầu tỷ lệ từ thống kê Nội dung. Actor khởi tạo ACT-002, kết thúc END:REJECTED. | E8.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E9 | system | M1 | ACT-008 — Minh MODERATOR yêu cầu tỷ lệ từ thống kê Nội dung. Actor khởi tạo ACT-008, kết thúc END:REJECTED. | E9.1 | FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | ACT-007 | Hòa chọn Hôm nay trên thống kê Nội dung. — T=11/11/2026 10:00+07, D-FEEDBACK. — E1.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E1.2 | SYSTEM | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-11-11 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. — Hôm nay, records=F1,F2,F3, numerator=5, denominator=6, ratio=5/6≈83.333%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | ACT-007 | Hòa chọn 7 ngày trên thống kê Nội dung. — T=11/11/2026 10:00+07, D-FEEDBACK. — E2.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E2.2 | SYSTEM | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-11-05 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. — 7 ngày, records=F1,F2,F3,F4, numerator=6, denominator=8, ratio=6/8≈75.000%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-007 | Hòa chọn 30 ngày trên thống kê Nội dung. — T=11/11/2026 10:00+07, D-FEEDBACK. — E3.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E3.2 | SYSTEM | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-10-13 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. — 30 ngày, records=F1,F2,F3,F4,F5,F6, numerator=7, denominator=12, ratio=7/12≈58.333%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống kiểm ADMIN, lọc tập phản hồi rỗng và hiển thị “không có dữ liệu” ở tỷ lệ Topic trên M15. — snapshot D-EMPTY, countFeedback=0, tỷ lệ chưa có giá trị. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống kiểm ADMIN và tính tỷ lệ đúng công thức từ phản hồi hợp lệ. — snapshot D-ZERO có gợi ý {Hóa học}, chọn cuối {Toán học}, numerator=0, denominator=1, ratio=0%. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ phản hồi đầu tiên đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. — Toàn thời gian, records=F1–F7, numerator=8, denominator=13, ratio=8/13≈61.538%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. — END:SUCCESS — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | ACT-001 | Guest yêu cầu xem tỷ lệ Topic. — Chưa có vai trò ADMIN. — E7.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E7.2 | SYSTEM | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. — Tỷ lệ được giới hạn cho ADMIN. — END:REJECTED — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | ACT-002 | User An yêu cầu xem tỷ lệ Topic. — Chưa có vai trò ADMIN. — E8.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E8.2 | SYSTEM | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. — Tỷ lệ được giới hạn cho ADMIN. — END:REJECTED — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### SC-M13-008/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-008 | Minh MODERATOR yêu cầu xem tỷ lệ Topic. — Chưa có vai trò ADMIN. — E9.2 — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |
| E9.2 | SYSTEM | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. — Tỷ lệ được giới hạn cho ADMIN. — END:REJECTED — FR-M13-10.01, FR-M13-10.02, FR-M13-10.03, FR-M13-10.04, FR-M13-10.05, FR-M13-10.06, FR-M13-10.07, BR-M13-23, BR-M13-24, BR-M13-29, FR-M15-02.07, FR-M15-02.08, FR-M15-02.09, FR-M15-02.11, FR-M15-02.12, FR-M15-02.13, FR-M15-02.14, FR-M15-02.16, FR-M15-02.17, FR-M15-02.23, FR-M15-02.25, BR-M15-01, BR-M15-04, BR-M15-05 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ phản hồi đầu tiên đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. Dữ liệu kết quả theo bước: Toàn thời gian, records=F1–F7, numerator=8, denominator=13, ratio=8/13≈61.538%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. |
| E1.2 | SUCCESS | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-11-11 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. Dữ liệu kết quả theo bước: Hôm nay, records=F1,F2,F3, numerator=5, denominator=6, ratio=5/6≈83.333%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. |
| E2.2 | SUCCESS | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-11-05 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. Dữ liệu kết quả theo bước: 7 ngày, records=F1,F2,F3,F4, numerator=6, denominator=8, ratio=6/8≈75.000%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. |
| E3.2 | SUCCESS | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ 2026-10-13 00:00:00 đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. Dữ liệu kết quả theo bước: 30 ngày, records=F1,F2,F3,F4,F5,F6, numerator=7, denominator=12, ratio=7/12≈58.333%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. |
| E4.1 | SUCCESS | Hệ thống kiểm ADMIN, lọc tập phản hồi rỗng và hiển thị “không có dữ liệu” ở tỷ lệ Topic trên M15. Dữ liệu kết quả theo bước: snapshot D-EMPTY, countFeedback=0, tỷ lệ chưa có giá trị. |
| E5.1 | SUCCESS | Hệ thống kiểm ADMIN và tính tỷ lệ đúng công thức từ phản hồi hợp lệ. Dữ liệu kết quả theo bước: snapshot D-ZERO có gợi ý {Hóa học}, chọn cuối {Toán học}, numerator=0, denominator=1, ratio=0%. |
| E6.1 | SUCCESS | Hệ thống kiểm ADMIN tại M15, lấy phản hồi M05 theo thời điểm ghi trong khoảng từ phản hồi đầu tiên đến 11/11/2026 10:00:00, UTC+7. UC010 tính tổng số Topic gợi ý được giữ chia tổng Topic đã gợi ý trên tập phản hồi, gồm bản ghi tác giả đã xóa và ẩn danh. Hiển thị kết quả ở thống kê Nội dung M15. Dữ liệu kết quả theo bước: Toàn thời gian, records=F1–F7, numerator=8, denominator=13, ratio=8/13≈61.538%. Dữ liệu đánh giá được tính từ phản hồi đã ghi. |
| E7.2 | REJECTED | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. Dữ liệu kết quả theo bước: Tỷ lệ được giới hạn cho ADMIN. |
| E8.2 | REJECTED | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. Dữ liệu kết quả theo bước: Tỷ lệ được giới hạn cho ADMIN. |
| E9.2 | REJECTED | Hệ thống kiểm quyền M15 và từ chối truy cập tỷ lệ thống kê. Dữ liệu kết quả theo bước: Tỷ lệ được giới hạn cho ADMIN. |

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
| BR-M15-04 | Ràng buộc |
| BR-M15-05 | Sự kiện |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: Fixture SC-M13-008 totals8/13≈61.538%; không trung bình tỷ lệ các records.
- IMP-02: Không feedback→NO_DATA/null; feedback có suggested nhưng giữ0→AVAILABLE/0; denominator0 có rows là open decision, không divide-by-zero giả0.
- IMP-03: AI/TopicOFF vẫn lịch sử, DELETED author/anonymous feedback không bị loại.
- IMP-04: Query theo recordedAt/VN range, future feedback sau asOf không lẫn; không provider/log access.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M13-004 | NOTE-M13-04 / FR-M13-10.01, FR-M13-10.03, BR-M13-29, FR-M05-02.12 | Tập phản hồi có bản ghi nhưng tổng số Topic gợi ý bằng 0. US-M13 revision 2.3 ghi nhận Phụ lục A của FR-M13-10.03 nêu tổng bằng 0 không có giá trị, còn thân FR chỉ xác định tập phản hồi rỗng. Cần quyết định áp dụng khi có phản hồi nhưng mẫu số bằng 0. | SC008/UC010. Công thức có mẫu số 0, nguồn mới xác định no-data cho tập phản hồi rỗng. | yes | open | - |

| GAP-SC-M15-001 | NOTE-M15-01 / FR-M15-01.09, FR-M15-01.12, FR-M15-02.13, FR-M15-02.16, FR-M15-03.13, FR-M15-03.16, BR-M15-01, BR-M15-05 | Nội dung thông báo/đích chuyển khi từ chối, lỗi hoặc kết quả một phần, quyền/dữ liệu đổi giữa các phép đếm trong cùng lượt. | Ba SC. Từ chối quyền đã có kết thúc REJECTED, câu báo/đích chuyển còn mở. Các đường tính dùng nguồn ổn định trong lượt, thay đổi trước lượt có E tính lại đầy đủ. | yes | open | - |

| GAP-SC-M15-002 | NOTE-M15-02 / BR-M15-03, BR-M15-19 | Mốc đầu lưới tháng Toàn thời gian khi triển khai hoặc toàn hệ thống chưa có dữ liệu. | UC001/002 và ba SC. D-CALENDAR dùng ví dụ đã biết tháng bắt đầu 03/2026 để minh họa, mốc thực tế cần xác nhận. Các đường rỗng dùng Hôm nay có lưới xác định. | yes | open | - |

| GAP-SC-M15-004 | NOTE-M15-04 / NOTE-M13-04 / BR-M15-09, BR-M13-29 | Có phản hồi trong khoảng nhưng tổng số Topic gợi ý bằng 0. US-M13 revision 2.3 ghi nhận Phụ lục A của FR-M13-10.03 nêu tổng bằng 0 không có giá trị, còn thân FR chỉ xác định tập phản hồi rỗng. Cần quyết định áp dụng khi có phản hồi nhưng mẫu số bằng 0. | UC-M13-010 và SC002. Chưa có quy tắc phép chia cho trường hợp này. Các đường tỷ lệ dùng mẫu số dương, no-data dành cho tập phản hồi rỗng. | yes | open | - |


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
