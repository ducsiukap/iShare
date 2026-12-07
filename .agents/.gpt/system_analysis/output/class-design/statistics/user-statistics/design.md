# Xem thống kê người dùng — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Admin mở/đổi range trang người dùng để đọc trạng thái hiện tại của cohort được tạo trong khoảng, đủ distributions và registration timeline. Không đo active-user/ghi activity tracking mới.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| range | in/sub | StatPeriod TODAY/LAST_7_DAYS/LAST_30_DAYS/ALL_TIME; mở mới ALL_TIME, đổi range tính lại mọi metric. |
| distributions / charts | out | UserStatsView với đủ groups kể cả 0 và grid giờ/ngày/tháng UTC+7; không server batch cache. |
| loading / error | out | Skeleton giữ layout; response theo generation/epoch, lỗi không thay số liệu bằng 0. |
| export / extra metrics | sub | Không có export/date picker tùy ý/DAU hoặc metric ngoài FR. |

## 3. Class và sequence client

Route /admin/stats/users. SegmentedControl bốn lựa chọn, DataTable/StatTile/TrendChart theo handoff. Mở mới ALL_TIME, bỏ response cũ khi đổi filter nhanh; không localStorage giữ filter trái SC.

```mermaid
classDiagram
    direction TB
    namespace View {
      class UserStatsPage {
        -range StatPeriod
        -view UserStatsView nullable
        -pending boolean
        -error ApiError nullable
        -generation number
        -viewerEpoch number
        +userStats(input QueryInput) Promise~void~
      }
    }
    namespace API {
      class StatisticsApi {
        +userStats(input QueryInput) Promise~UserStatsView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace Models {
      class UserStatsView {
        +range StatPeriod
        +asOf string
        +from string nullable
        +statuses List~StateCount~
        +roles List~RoleCount~
        +grades List~GradeCount~
        +warningLevels List~WarningCount~
        +newRegistrations List~TimeBucket~
      }
      class TimeBucket {
        +key string
        +start string
        +count number
      }
    }
    UserStatsPage --> StatisticsApi
    StatisticsApi --> SharedApi
    UserStatsPage --> UserStatsView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem
    participant UserStatsPage as UserStatsPage
    participant StatisticsApi as StatisticsApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>UserStatsPage: userStats(input)
    UserStatsPage->>StatisticsApi: userStats(input)
    StatisticsApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: GET /api/v1/admin/stats/users?range=
    alt valid result
    Server-->>SharedApi: 200 UserStatsView
    SharedApi-->>StatisticsApi: UserStatsView
    StatisticsApi-->>UserStatsPage: UserStatsView
    else denied or unavailable
    Server-->>SharedApi: numeric ApiError
    SharedApi-->>StatisticsApi: ApiError
    StatisticsApi-->>UserStatsPage: failed outcome
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người xem mở boundary hoặc chủ động đổi lựa chọn. Route /admin/stats/users. SegmentedControl bốn lựa chọn, DataTable/StatTile/TrendChart theo handoff. Mở mới ALL_TIME, bỏ response cũ khi đổi filter nhanh; không localStorage giữ filter trái SC.

2. Page chụp filter/cursor, generation và viewerEpoch, bật pending, không coi quyền frontend là authorization server.

3. Feature API dựng GET /api/v1/admin/stats/users?range=; credential do shared auth cấp, không gửi actorRole để tự nhận quyền.

4. Một Server tại HTTP boundary. Backend kiểm current access, query và thời gian theo hợp đồng luồng.

5. Response là safe projection/DTO, không entity graph. Dashboard phải hoàn tất các owner reads hợp lệ; leaderboard phải cùng committed snapshot.

6. Shared apiFetch unwrap numeric envelope, không để feature unwrap lần hai.

7. Chỉ apply khi target/filter/generation/epoch còn khớp. Update rows/charts bằng DTO có kiểu, không ghép các snapshot khác nhau.

8. 400 invalid query/cursor;401 session;403/404 quyền/visibility;409 snapshot đổi;503 flag/lỗi kỹ thuật chỉ khi contract tương ứng cho phép. Không mọi endpoint đều có mọi status.

9. Giữ code số, data.errors/data.reason nếu có, không suy lỗi bằng message hoặc thay data thiếu bằng 0.

10. Clear private DTO khi mất quyền; lỗi query không giả success. Leaderboard flagOFF khi load-more giữ các dòng đã tải theo handoff, chặn request mới, không tự replay.

<!-- sequence-steps:authored:end -->

### UI handoff đã đọc

- [SCR-M15-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop--dark.dc.html): “H”, “Thống kê người dùng”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Đăng ký mới theo tháng”, “Theo vai trò”, “Theo Lớp/Khối”.
- [SCR-M15-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop.dc.html): “H”, “Thống kê người dùng”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Đăng ký mới theo tháng”, “Theo vai trò”, “Theo Lớp/Khối”.
- [SCR-M15-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--empty--desktop.dc.html): “H”, “Thống kê người dùng”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”, “Đăng ký mới theo giờ”, “Theo vai trò”, “Theo Lớp/Khối”.
- [SCR-M15-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--loading--desktop.dc.html): “H”, “Thống kê người dùng”, “Hôm nay”, “7 ngày”, “30 ngày”, “Toàn thời gian”.

## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class AdminStatsController {
        +userStats(principal Principal, range StatPeriod) UserStatsView
      }
    }
    namespace Service {
      class DashboardService {
        +userStats(actor ActorContext, period StatPeriod) UserStatsView
      }
      class DashboardServiceImpl {
        +userStats(actor ActorContext, period StatPeriod) UserStatsView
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
        +map(window StatisticsWindow, aggregates StatsAggregate) UserStatsView
      }
    }
    namespace OwnerPorts {
      class UserAnalyticsQueryService {
        +aggregateUsers(window StatisticsWindow) UserAggregate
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
      class UserStatsView {
        +range StatPeriod
        +asOf Instant
        +from Instant nullable
        +statuses List~StateCount~
        +roles List~RoleCount~
        +grades List~GradeCount~
        +warningLevels List~WarningCount~
        +newRegistrations List~TimeBucket~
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
    DashboardServiceImpl --> UserAnalyticsQueryService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

GET `/api/v1/admin/stats/users?range=today\|7d\|30d\|all`200 UserStatsView; query sai400,Guest401,nonADMIN403. Prefix cụ thể hóa ARCH. No feature flag gate, không export. User owner query GROUP BY/conditional SUM trên User/Profile/WarningStatus local. Sáu statuses disjoint: DEACTIVATED/BANNED/DELETED lấy status trước, ACTIVE/NONE→chờ email, ACTIVE/EMAIL_VERIFIED→chờ profile, ACTIVE/SETUP_COMPLETED→ACTIVE. Google chưa completed thuộc chờ profile theo verification mapping User owner; Statistics không suy bằng provider string.

Role/grade/warning cohort thêm verification=SETUP_COMPLETED và status!=DELETED, không lọc chỉ ACTIVE. Grade null là UNDECLARED; BANNED chỉ warning group BANNED, ADMIN là CLEAN. Current warning level do User owner cung cấp theo policy của họ, không Statistics dùng Warning historical levelAfter. Registration trend theo createdAt giữ incomplete/deleted. Không email/name/account activity trong DTO.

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
    participant UserAnalyticsQueryService as UserAnalyticsQueryService
    participant StatisticsViewMapper as StatisticsViewMapper
    AdminStatsController->>StatisticsAccessService: requireAdmin(principal)
    StatisticsAccessService-->>AdminStatsController: ActorContext
    AdminStatsController->>DashboardService: userStats(actor,period)
    DashboardService->>StatisticsRangeResolver: resolve(period,asOf)
    StatisticsRangeResolver-->>DashboardService: StatisticsWindow
    DashboardService->>UserAnalyticsQueryService: aggregateUsers(window)
    UserAnalyticsQueryService-->>DashboardService: UserAggregate
    DashboardService->>StatisticsViewMapper: map(window,aggregates)
    StatisticsViewMapper-->>DashboardService: UserStatsView
    DashboardService-->>AdminStatsController: UserStatsView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Kiểm current ADMIN trước mọi owner count, không cho Mod dashboard riêng mình và không lấy quyền từ frontend.

2. Actor hợp lệ không chịu feature flags dashboard; session/account gate vẫn áp.

3. Outer boundary mở read-only REPEATABLE_READ trước các queries theo proposal, lấy asOf một lần.

4. Resolver dùng fixed Clock qua BusinessTime thực, cận dưới calendar VN và nullable ALL_TIME.

5. Cùng window/asOf và transaction được dùng ở mọi owner port; không mỗi phép đếm gọi now riêng.

6. User owner cohort theo users.createdAt, state hiện tại6 nhóm, role/grade/warning chỉ completed và chưa DELETED; registration trend mọi created user.

7. Owner trả scalar aggregates/time buckets trong cùng snapshot, không foreign entity graph; lỗi không biến thành0 giả.

8. Mapper điền đủ enum groups/buckets thiếu thành0, giữ khác nhau giữa cohort và event trend, không tự tạo no-data ratio cho missing port.

9. DTO chứa range/asOf/from/granularity và các phân bố/series đã kiểm; không secret/PII hoặc report evidence.

10. Chỉ trả200 sau tất cả required reads; permission/partial failure theo source GAP và đề xuất lỗi request, không giữ sensitive cache khi mất quyền.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M15-001

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Hòa mở trang thống kê người dùng. | D-U, mở trang mới, các cờ nguồn có thể Bật hoặc Tắt. | M2 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| M2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. | D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. | END:SUCCESS | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Hòa chọn Hôm nay trên trang đang mở | E1.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E2 | user-choice | M1 | Hòa chọn 7 ngày trên trang đang mở | E2.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E3 | user-choice | M1 | Hòa chọn 30 ngày trên trang đang mở | E3.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E4 | user-choice | M1 | Hòa chọn Toàn thời gian trên trang đang mở | E4.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E5 | user-choice | M1 | Hòa mở lại trang sau khi trước đó đã chọn 7 ngày | E5.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E6 | system | M2 | Group/Chat/Gamification đều Tắt | E6.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E7 | system | M1 | Hôm nay chưa có tài khoản mới trong snapshot D-U-EMPTY | E7.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E8 | system | M1 | Nguồn có A17 tạo sau lượt xem trước, Hòa đổi khoảng lúc 10:01 | E8.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E9 | system | M1 | ACT-001 — Guest yêu cầu xem trang. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E9.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E10 | system | M1 | ACT-002 — User An yêu cầu xem trang. Actor khởi tạo ACT-002, kết thúc END:REJECTED. | E10.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E11 | system | M1 | ACT-008 — Mod Minh yêu cầu xem trang. Actor khởi tạo ACT-008, kết thúc END:REJECTED. | E11.1 | FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | ACT-007 | Hòa chọn khoảng Hôm nay trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=Hôm nay, T=11/11/2026 10:00+07. — E1.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E1.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=4, DEACTIVATED=0, BANNED=1, DELETED=1. Vai trò USER=4, MODERATOR=0, ADMIN=0. Lớp/Khối 10=1, 11=1, 12=1, Chưa khai=1. Mức Sạch=1, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=0. Tài khoản trong khoảng=9, đủ điều kiện ba phân bố=4. Đăng ký mới theo lưới=[1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | ACT-007 | Hòa chọn khoảng 7 ngày trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=7 ngày, T=11/11/2026 10:00+07. — E2.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E2.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. 7 ngày, 05/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 7 cột theo ngày, lưới 2026-11-05…2026-11-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=5, DEACTIVATED=0, BANNED=2, DELETED=2. Vai trò USER=5, MODERATOR=1, ADMIN=0. Lớp/Khối 10=2, 11=2, 12=1, Chưa khai=1. Mức Sạch=2, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=1. Tài khoản trong khoảng=12, đủ điều kiện ba phân bố=6. Đăng ký mới theo lưới=[2, 0, 0, 0, 0, 1, 9]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-007 | Hòa chọn khoảng 30 ngày trên trang thống kê. — Khoảng trước=Toàn thời gian, khoảng mới=30 ngày, T=11/11/2026 10:00+07. — E3.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E3.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. 30 ngày, 13/10/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 30 cột theo ngày, lưới 2026-10-13…2026-11-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=6, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=7, MODERATOR=1, ADMIN=0. Lớp/Khối 10=2, 11=3, 12=2, Chưa khai=1. Mức Sạch=2, LIGHT=1, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=14, đủ điều kiện ba phân bố=8. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 0, 0, 0, 0, 1, 9]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | ACT-007 | Hòa chọn khoảng Toàn thời gian trên trang thống kê. — Khoảng trước=7 ngày, khoảng mới=Toàn thời gian, T=11/11/2026 10:00+07. — E4.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E4.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | ACT-007 | Hòa mở lại trang thống kê. — Lượt trước chọn 7 ngày, yêu cầu hiện tại là mở trang mới. — E5.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E5.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. Group/Chat/Gamification đều Tắt trong snapshot này. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | ACT-007 | Hòa chọn Hôm nay trên thống kê người dùng. — D-U-EMPTY chỉ có A01 tạo tháng 3. — E7.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E7.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U-EMPTY. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=0, Chờ hoàn tất hồ sơ=0, ACTIVE=0, DEACTIVATED=0, BANNED=0, DELETED=0. Vai trò USER=0, MODERATOR=0, ADMIN=0. Lớp/Khối 10=0, 11=0, 12=0, Chưa khai=0. Mức Sạch=0, LIGHT=0, MEDIUM=0, HEAVY=0, BANNED=0. Tài khoản trong khoảng=0, đủ điều kiện ba phân bố=0. Đăng ký mới theo lưới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | ACT-007 | Hòa chọn Hôm nay lúc 10:01 sau khi A17 được tạo. — A17 được M01 tạo 10:00:30, ACTIVE/NONE, các dữ liệu còn lại như D-U. — E8.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E8.2 | SYSTEM | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. — D-U-FRESH. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:01:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=2, Chờ hoàn tất hồ sơ=2, ACTIVE=4, DEACTIVATED=0, BANNED=1, DELETED=1. Vai trò USER=4, MODERATOR=0, ADMIN=0. Lớp/Khối 10=1, 11=1, 12=1, Chưa khai=1. Mức Sạch=1, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=0. Tài khoản trong khoảng=10, đủ điều kiện ba phân bố=4. Đăng ký mới theo lưới=[1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 1]. — END:SUCCESS — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |

#### SC-M15-001/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-001 | Guest yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-001. — E9.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E9.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của Guest bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-01.12 |

#### SC-M15-001/E10

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E10.1 | ACT-002 | User An yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-002. — E10.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E10.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của User An bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-01.12 |

#### SC-M15-001/E11

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E11.1 | ACT-008 | Mod Minh yêu cầu mở trang thống kê. — Vai trò hiện tại thuộc ACT-008. — E11.2 — FR-M15-01.01, FR-M15-01.02, FR-M15-01.03, FR-M15-01.04, FR-M15-01.05, FR-M15-01.06, FR-M15-01.07, FR-M15-01.08, FR-M15-01.09, FR-M15-01.10, FR-M15-01.11, FR-M15-01.12, FR-M15-01.13, FR-M15-01.14, FR-M15-01.15, FR-M15-01.16, FR-M15-01.17, FR-M15-01.18, FR-M15-01.19, BR-M15-01, BR-M15-02, BR-M15-03, BR-M15-04, BR-M15-05, BR-M15-06, BR-M15-07, BR-M15-18, BR-M15-19, BR-M15-20, FR-M01-01.01, FR-M01-04.01, FR-M01-12.03, FR-M01-12.08, BR-M02-09, BR-M08-28, BR-M08-46, BR-M10-01, BR-M10-09 |
| E11.2 | SYSTEM | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. — Yêu cầu của Mod Minh bị từ chối trước bước tổng hợp. — END:REJECTED — BR-M15-01, FR-M15-01.12 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. |
| E1.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=4, DEACTIVATED=0, BANNED=1, DELETED=1. Vai trò USER=4, MODERATOR=0, ADMIN=0. Lớp/Khối 10=1, 11=1, 12=1, Chưa khai=1. Mức Sạch=1, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=0. Tài khoản trong khoảng=9, đủ điều kiện ba phân bố=4. Đăng ký mới theo lưới=[1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0]. |
| E2.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. 7 ngày, 05/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 7 cột theo ngày, lưới 2026-11-05…2026-11-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=5, DEACTIVATED=0, BANNED=2, DELETED=2. Vai trò USER=5, MODERATOR=1, ADMIN=0. Lớp/Khối 10=2, 11=2, 12=1, Chưa khai=1. Mức Sạch=2, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=1. Tài khoản trong khoảng=12, đủ điều kiện ba phân bố=6. Đăng ký mới theo lưới=[2, 0, 0, 0, 0, 1, 9]. |
| E3.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. 30 ngày, 13/10/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 30 cột theo ngày, lưới 2026-10-13…2026-11-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=6, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=7, MODERATOR=1, ADMIN=0. Lớp/Khối 10=2, 11=3, 12=2, Chưa khai=1. Mức Sạch=2, LIGHT=1, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=14, đủ điều kiện ba phân bố=8. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 0, 0, 0, 0, 1, 9]. |
| E4.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. |
| E5.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. |
| E6.1 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U. Toàn thời gian, mọi dữ liệu tới lúc xem, UTC+7, 9 cột theo tháng, lưới 2026-03…2026-11. Trạng thái Chờ xác minh email=1, Chờ hoàn tất hồ sơ=2, ACTIVE=8, DEACTIVATED=1, BANNED=2, DELETED=2. Vai trò USER=8, MODERATOR=1, ADMIN=1. Lớp/Khối 10=3, 11=3, 12=2, Chưa khai=2. Mức Sạch=3, LIGHT=2, MEDIUM=2, HEAVY=2, BANNED=1. Tài khoản trong khoảng=16, đủ điều kiện ba phân bố=10. Đăng ký mới theo lưới=[1, 0, 0, 0, 0, 0, 0, 2, 13]. Group/Chat/Gamification đều Tắt trong snapshot này. |
| E7.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U-EMPTY. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:00:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=0, Chờ hoàn tất hồ sơ=0, ACTIVE=0, DEACTIVATED=0, BANNED=0, DELETED=0. Vai trò USER=0, MODERATOR=0, ADMIN=0. Lớp/Khối 10=0, 11=0, 12=0, Chưa khai=0. Mức Sạch=0, LIGHT=0, MEDIUM=0, HEAVY=0, BANNED=0. Tài khoản trong khoảng=0, đủ điều kiện ba phân bố=0. Đăng ký mới theo lưới=[0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]. |
| E8.2 | SUCCESS | Hệ thống kiểm phiên và vai trò ADMIN, chèn UC001 xác định khoảng và độ hạt. UC003 chọn tài khoản theo thời điểm tạo rồi xếp sáu nhóm trạng thái hiện tại, mỗi tài khoản một nhóm. Vai trò/Lớp-Khối/mức chỉ dùng đã xong bước 3 và hiện chưa DELETED, BANNED ở nhóm riêng và ADMIN ở Sạch. UC002 lập chuỗi đăng ký mới từ mọi tài khoản tạo, gồm chờ hoàn tất/DELETED. Tính trực tiếp toàn bộ và trả đủ phân bố cùng biểu đồ, các nhóm/cột trống có số 0. Dữ liệu kết quả theo bước: D-U-FRESH. Hôm nay, 11/11/2026 00:00:00 đến 11/11/2026 10:01:00, UTC+7, 11 cột theo giờ, lưới 2026-11-11 00h…2026-11-11 10h. Trạng thái Chờ xác minh email=2, Chờ hoàn tất hồ sơ=2, ACTIVE=4, DEACTIVATED=0, BANNED=1, DELETED=1. Vai trò USER=4, MODERATOR=0, ADMIN=0. Lớp/Khối 10=1, 11=1, 12=1, Chưa khai=1. Mức Sạch=1, LIGHT=1, MEDIUM=1, HEAVY=1, BANNED=0. Tài khoản trong khoảng=10, đủ điều kiện ba phân bố=4. Đăng ký mới theo lưới=[1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 1]. |
| E9.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của Guest bị từ chối trước bước tổng hợp. |
| E10.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của User An bị từ chối trước bước tổng hợp. |
| E11.2 | REJECTED | Hệ thống kiểm quyền và từ chối truy cập số liệu thống kê. Dữ liệu kết quả theo bước: Yêu cầu của Mod Minh bị từ chối trước bước tổng hợp. |

## 9. Automation và FR/BR

| ID | Yêu cầu nguồn |
|---|---|
| BR-M02-09 | Ràng buộc |
| FR-M15-01.01 | Khi Admin mở trang thống kê người dùng, hệ thống phải hiện số tài khoản theo sáu nhóm trạng thái Chờ xác minh email, Chờ hoàn tất hồ sơ, ACTIVE, DEACTIVATED, BANNED, DELETED, mỗi tài khoản thuộc đúng một nhóm (BR-M15-07, BR-M15-20). |
| FR-M15-01.02 | Khi Admin mở trang thống kê người dùng, hệ thống phải hiện xu hướng đăng ký mới dạng biểu đồ, đếm mọi tài khoản được tạo trong khoảng, kể cả tài khoản về sau chưa hoàn tất đăng ký hoặc đã xóa (BR-M15-07, BR-M15-20). |
| FR-M15-01.03 | Khi Admin mở trang thống kê người dùng, hệ thống phải hiện số tài khoản theo từng vai trò USER, MODERATOR, ADMIN (BR-M15-07). |
| FR-M15-01.04 | Khi Admin mở trang thống kê người dùng, hệ thống phải hiện số tài khoản theo bốn nhóm Lớp/Khối trên hồ sơ 10, 11, 12, Chưa khai (BR-M15-07, BR-M15-20). |
| FR-M15-01.05 | Khi Admin mở trang thống kê người dùng, hệ thống phải hiện số tài khoản theo năm nhóm Sạch, LIGHT, MEDIUM, HEAVY, BANNED, mỗi tài khoản thuộc đúng một nhóm: tài khoản BANNED chỉ ở nhóm BANNED, tài khoản ADMIN ở nhóm Sạch (BR-M15-07, BR-M15-20). |
| FR-M15-01.06 | Hệ thống phải không có chỉ số người dùng hoạt động (DAU, WAU, MAU) và không ghi thêm dữ liệu hoạt động của người dùng để thống kê (BR-M15-06). |
| FR-M15-01.07 | Khi Admin chọn một khoảng thời gian khác, hệ thống phải tính lại mọi chỉ số của trang theo khoảng đó (BR-M15-03). |
| FR-M15-01.08 | Hệ thống phải chỉ cho chọn khoảng thời gian trong bốn lựa chọn Hôm nay, 7 ngày, 30 ngày, Toàn thời gian; không có chọn khoảng tùy ý (BR-M15-03). |
| FR-M15-01.09 | Hệ thống phải tính số liệu từ dữ liệu hiện có tại lúc Admin mở trang hoặc đổi khoảng thời gian, không dùng số liệu tính sẵn từ trước (BR-M15-05). |
| FR-M15-01.10 | Hệ thống phải xếp mỗi dữ liệu vào khoảng thời gian theo ngày giờ Việt Nam của thời điểm gắn với nó (BR-M15-04). |
| FR-M15-01.11 | Nếu trong khoảng đã chọn không có dữ liệu nào thuộc một nhóm, hệ thống phải hiện số 0 cho nhóm đó. |
| FR-M15-01.12 | Nếu người chưa đăng nhập hoặc tài khoản không có vai trò ADMIN mở trang, hệ thống phải từ chối (BR-M15-01). |
| FR-M15-01.13 | Hệ thống phải cho Admin mở trang mà không phụ thuộc cờ tính năng nào (BR-M15-02). |
| FR-M15-01.14 | Hệ thống phải không có thao tác xuất số liệu của trang ra tệp (BR-M15-15). |
| FR-M15-01.15 | Hệ thống phải chỉ đếm tài khoản đã xong bước 3 đăng ký và không ở trạng thái DELETED ở các phân bố theo vai trò, Lớp/Khối, mức cảnh cáo (BR-M15-20). |
| FR-M15-01.16 | Khi Admin mở trang, hệ thống phải chọn sẵn khoảng Toàn thời gian (BR-M15-03). |
| FR-M15-01.17 | Hệ thống phải đếm ở mọi chỉ số của trang các đối tượng được tạo, hoặc các sự kiện xảy ra, trong khoảng đã chọn, và xếp nhóm theo trạng thái của đối tượng tại lúc xem (BR-M15-18). |
| FR-M15-01.18 | Khi Admin chọn 7 ngày hoặc 30 ngày, hệ thống phải lấy khoảng từ 00:00 của ngày thứ 7 hoặc thứ 30 tính lùi cả hôm nay, giờ Việt Nam, tới lúc xem (BR-M15-04). |
| FR-M15-01.19 | Hệ thống phải chia biểu đồ xu hướng theo giờ khi chọn Hôm nay, theo ngày khi chọn 7 ngày hoặc 30 ngày, theo tháng khi chọn Toàn thời gian (BR-M15-19). |
| BR-M15-01 | Ràng buộc |
| BR-M15-02 | Sự kiện |
| BR-M15-03 | Ràng buộc |
| BR-M15-04 | Ràng buộc |
| BR-M15-05 | Sự kiện |
| BR-M15-06 | Sự kiện |
| BR-M15-07 | Sự kiện |
| BR-M15-18 | Ràng buộc |
| BR-M15-19 | Ràng buộc |
| BR-M15-20 | Ràng buộc |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: D-U fixture:status tổng16,completed-nondeleted10; roles8/1/1,grades3/3/2/2,warning3/2/2/2/1 theoSC.
- IMP-02: Tạo user trong 7d rồi BANNED trước xem→cohort7d group BANNED,không dùng status lúc tạo.
- IMP-03: ADMIN khôngwarning ởHEAVY do dữ liệu cũ; User owner projection mapCLEAN theoFR, không sửa sourceUserwarningrows.
- IMP-04: Range TODAY/7/30 VN đúng mốc, future records sau asOf không đếm; thiếu group/bucket điền 0, không dữ liệu hôm nay vẫn đủ lưới.
- IMP-05: Mở mới sau lần trước chọn 7d reset ALL_TIME; flags OFF không chặn ADMIN, Guest/User/Mod bị chặn trước query.
- IMP-06: Failure owner port không trả 0/partial success giả; integration kiểm isolation để các phép đếm cùng snapshot.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M15-001 | NOTE-M15-01 / FR-M15-01.09, FR-M15-01.12, FR-M15-02.13, FR-M15-02.16, FR-M15-03.13, FR-M15-03.16, BR-M15-01, BR-M15-05 | Nội dung thông báo/đích chuyển khi từ chối, lỗi hoặc kết quả một phần, quyền/dữ liệu đổi giữa các phép đếm trong cùng lượt. | Ba SC. Từ chối quyền đã có kết thúc REJECTED, câu báo/đích chuyển còn mở. Các đường tính dùng nguồn ổn định trong lượt, thay đổi trước lượt có E tính lại đầy đủ. | yes | open | - |

| GAP-SC-M15-002 | NOTE-M15-02 / BR-M15-03, BR-M15-19 | Mốc đầu lưới tháng Toàn thời gian khi triển khai hoặc toàn hệ thống chưa có dữ liệu. | UC001/002 và ba SC. D-CALENDAR dùng ví dụ đã biết tháng bắt đầu 03/2026 để minh họa, mốc thực tế cần xác nhận. Các đường rỗng dùng Hôm nay có lưới xác định. | yes | open | - |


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
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop--dark.dc.html) | `053411053ccd0638b99f5a8d305b2841d464fa4f181209a2b7bff7145bd9209f` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--default--desktop.dc.html) | `1230795fad4233ae9dd5c9b965273e32550d4b6585675f7d0d6829b0253f9353` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--empty--desktop.dc.html) | `7f7e879d2537ee3db01b82240262a540532154f303bf85189093244d35c50baf` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M15-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M15-01--loading--desktop.dc.html) | `acb22da913c726b8a3e7555ffc608027e9d83cf232ca09bf368d645ffc8d1b3b` |
