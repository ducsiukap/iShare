# Xem bảng xếp hạng theo chu kỳ và Lớp/Khối — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Guest hoặc người dùng mở tab/bộ lọc, tải20 dòng và tiếp tục tới hết cùng snapshot. Chỉ đọc tuần vừa chốt, tháng vừa chốt hoặc all-time batch gần nhất; không tính lại bảng hoặc trao thưởng khi xem.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| period / grade | in/sub | WEEK/MONTH/ALL_TIME và ALL/10/11/12; đổi filter reset rows/cursor/generation. |
| rows / timestamp | out | LeaderboardPageView/RowView: rank, avatar, displayName+username, points, weeklyStar, deleted; grade không hiển thị trên row. |
| load more | sub | Cursor bind snapshot/version/filter; không cap Top20/100, scan fill20 visible entries. |
| name / avatar | sub | Đi Profile route của User; deleted profile404 không làm mất row lịch sử trên WEEK/MONTH. |
| blocked / first close | out | Cờ tắt load-more giữ rows đã tải; before-first-close dùng empty handoff, snapshotState không giả computed bảng0. |

## 3. Class và sequence client

Route /leaderboard. Tab/bộ lọc là SegmentedControl/Select, cuộn tiếp20 dòng. Đổi period/grade hủy cursor; error/loading/empty theo handoff, không tô dòng người xem hoặc thêm grade vào row.

```mermaid
classDiagram
    direction TB
    namespace View {
      class LeaderboardPage {
        -period LeaderboardPeriod
        -grade GradeFilter
        -cursor string nullable
        -rows List~LeaderboardRowView~
        -view LeaderboardPageView nullable
        -pending boolean
        -error ApiError nullable
        -generation number
        -viewerEpoch number
        +load(input QueryInput) Promise~void~
      }
    }
    namespace API {
      class StatisticsApi {
        +load(input QueryInput) Promise~LeaderboardPageView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace Models {
      class LeaderboardPageView {
        +snapshotState SnapshotState
        +period LeaderboardPeriod
        +periodStart string nullable
        +computedAt string nullable
        +snapshotVersion number nullable
        +items List~LeaderboardRowView~
        +nextCursor string nullable
      }
      class LeaderboardRowView {
        +rank number
        +avatar string
        +displayName string
        +username string
        +periodPoints number
        +weeklyStar boolean
        +deleted boolean
        +banned boolean
      }
    }
    LeaderboardPage --> StatisticsApi
    StatisticsApi --> SharedApi
    LeaderboardPage --> LeaderboardPageView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem
    participant LeaderboardPage as LeaderboardPage
    participant StatisticsApi as StatisticsApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>LeaderboardPage: load(input)
    LeaderboardPage->>StatisticsApi: load(input)
    StatisticsApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: GET /api/v1/leaderboards?period=&grade=&cursor=
    alt valid result
    Server-->>SharedApi: 200 LeaderboardPageView
    SharedApi-->>StatisticsApi: LeaderboardPageView
    StatisticsApi-->>LeaderboardPage: LeaderboardPageView
    else denied or unavailable
    Server-->>SharedApi: numeric ApiError
    SharedApi-->>StatisticsApi: ApiError
    StatisticsApi-->>LeaderboardPage: failed outcome
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người xem mở boundary hoặc chủ động đổi lựa chọn. Route /leaderboard. Tab/bộ lọc là SegmentedControl/Select, cuộn tiếp20 dòng. Đổi period/grade hủy cursor; error/loading/empty theo handoff, không tô dòng người xem hoặc thêm grade vào row.

2. Page chụp filter/cursor, generation và viewerEpoch, bật pending, không coi quyền frontend là authorization server.

3. Feature API dựng GET /api/v1/leaderboards?period=&grade=&cursor=; credential do shared auth cấp, không gửi actorRole để tự nhận quyền.

4. Một Server tại HTTP boundary. Backend kiểm current access, query và thời gian theo hợp đồng luồng.

5. Response là safe projection/DTO, không entity graph. Dashboard phải hoàn tất các owner reads hợp lệ; leaderboard phải cùng committed snapshot.

6. Shared apiFetch unwrap numeric envelope, không để feature unwrap lần hai.

7. Chỉ apply khi target/filter/generation/epoch còn khớp. Update rows/charts bằng DTO có kiểu, không ghép các snapshot khác nhau.

8. 400 invalid query/cursor;401 session;403/404 quyền/visibility;409 snapshot đổi;503 flag/lỗi kỹ thuật chỉ khi contract tương ứng cho phép. Không mọi endpoint đều có mọi status.

9. Giữ code số, data.errors/data.reason nếu có, không suy lỗi bằng message hoặc thay data thiếu bằng 0.

10. Clear private DTO khi mất quyền; lỗi query không giả success. Leaderboard flagOFF khi load-more giữ các dòng đã tải theo handoff, chặn request mới, không tự replay.

<!-- sequence-steps:authored:end -->

### UI handoff đã đọc

- [SCR-M12-01--before-first-close--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--before-first-close--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop--dark.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--empty-all--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty-all--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--error--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--guest--desktop.dc.html): “Tìm kiếm”, “Đăng nhập”, “Đăng ký”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”, “Tất cả”, “Lớp 10”.
- [SCR-M12-01--load-more-blocked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--load-more-blocked--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--loading--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.
- [SCR-M12-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--long--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “LC”, “Bảng xếp hạng”, “Tuần”, “Tháng”, “Toàn thời gian”.

## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class LeaderboardController {
        +get(principal Principal, query LeaderboardQuery) LeaderboardPageView
      }
    }
    namespace Service {
      class LeaderboardService {
        +get(viewer ViewerContext, query LeaderboardQuery) LeaderboardPageView
      }
      class LeaderboardServiceImpl {
        +get(viewer ViewerContext, query LeaderboardQuery) LeaderboardPageView
      }
      class StatisticsAccessService {
        +requireAdmin(principal Principal) ActorContext
        +requireLeaderboard(viewer ViewerContext) void
      }
      class LeaderboardMapper {
        +mapPage(board Leaderboard, rows RankedEntries, identities IdentityMap) LeaderboardPageView
      }
    }
    namespace Repository {
      class LeaderboardRepository {
        +findByPeriod(period LeaderboardPeriod) Optional~Leaderboard~
      }
      class LeaderboardEntryRepository {
        +findRankedPage(boardId Long, grade GradeLevel, cursor EntryPosition, limit int) EntryBatch
      }
      class EarnedTitleRepository {
        +matchingWeekBatch(userIds List~Long~, week Instant) Set~Long~
      }
    }
    namespace OwnerPorts {
      class UserLeaderboardQueryService {
        +presentBatch(userIds List~Long~, asOf Instant) IdentityMap
      }
    }
    namespace Entities {
      class Leaderboard {
        -Long id
        -LeaderboardPeriod period
        -Instant periodStart
        -Instant computedAt
        -List~LeaderboardEntry~ entries
        +Leaderboard(LeaderboardPeriod period, Instant periodStart, Instant computedAt)
        -snapshotVersion long proposed
      }
      class LeaderboardEntry {
        -Long id
        -int periodPoints
        -int rank
        -GradeLevel gradeLevel
        -Leaderboard leaderboard
        -User user
        +LeaderboardEntry(int periodPoints, int rank, GradeLevel gradeLevel, Leaderboard leaderboard, User user)
        -sortUsernameSnapshot String proposed
      }
      class EarnedTitle {
        -Long id
        -Instant week
        -User user
        -List~Notification~ notificationsByEarnedTitle
        +EarnedTitle(Instant week, User user)
      }
    }
    namespace DTO {
      class LeaderboardQuery {
        +period LeaderboardPeriod
        +grade GradeLevel nullable
        +cursor String nullable
      }
      class LeaderboardPageView {
        +snapshotState SnapshotState
        +computedAt Instant nullable
        +items List~LeaderboardRowView~
        +nextCursor String nullable
      }
      class LeaderboardRowView {
        +rank int
        +username String
        +displayName String
        +avatar String
        +periodPoints int
        +weeklyStar boolean
        +deleted boolean
      }
    }
    LeaderboardController --> LeaderboardService
    LeaderboardServiceImpl ..|> LeaderboardService
    LeaderboardServiceImpl --> StatisticsAccessService
    LeaderboardServiceImpl --> LeaderboardRepository
    LeaderboardServiceImpl --> LeaderboardEntryRepository
    LeaderboardServiceImpl --> EarnedTitleRepository
    LeaderboardServiceImpl --> UserLeaderboardQueryService
    LeaderboardServiceImpl --> LeaderboardMapper
    Leaderboard "1" <-- "0..*" LeaderboardEntry
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

GET `/api/v1/leaderboards?period=week\|month\|all&grade=10\|11\|12&cursor=` trả200 LeaderboardPageView. Invalid period/grade/cursor400, flagOFF nonADMIN503, snapshot replaced409 yêu cầu refetch. Username/avatar links thuộc User/Profile; không `/leaderboards/{year}` hoặc bảng nhóm/giáo viên.

Repository chỉ đọc Statistics tables. Tất cả dùng stored rank; grade filter dùng snapshot gradeLevel rồi SQL RANK() theo periodPoints DESC trong tập lọc, sau đó áp current hide predicate từ User batch. Không đánh lại hạng vì live hidden rows. `weeklyStar` lấy EarnedTitle đúng global WEEK.periodStart, không lấy displayRank≤3 sau lọc khối để tự trao dấu cho người chưa đạt.

Query keyset trong own entries theo rank/sortUsernameSnapshot/userId. sortUsernameSnapshot và snapshotVersion là schema proposals để phân trang không foreign join/User graph; current display username/avatar vẫn qua owner. Cursor HMAC bind snapshotId/version/period/grade/lastScanned; khi gặp hidden rows tiếp tục scan theo batch hữu hạn đến20 visible hoặc EOF, không dựa last visible làm lặp raw rows. Chưa chốt hành vi rename khi pagination trong source: DR-STATS-SNAPSHOT-USERNAME cần review.

Missing board trả proposed snapshotState NOT_BUILT, computedAt=null, items=[], không bịa kỳ/điểm đã chốt; board có thật mà empty là BUILT_EMPTY. UI handoff05/12 cho empty trước chốt đầu, nhưng GAP001 về default tab/chuyển kỳ vẫn giữ. Cấm query live points thay snapshot. DELETED WEEK/MONTH hiện mờ placeholder, state giao HEAVY còn GAP004.

## 6. Thực thi, mutation, transaction, failure và trade-off

Mỗi page request kiểm authority/cờ lại, chụp asOf và đọc trong read snapshot; current presentation qua User owner trong cùng database snapshot cho lượt đó. Trước response nếu permission thay đổi dùng ingress/final recheck proposal theo gate, không hứa atomic với network.

Load-more pin snapshotVersion, không trộn batch mới với rows cũ. Board replacement409 buộc clear/refetch, flagOFF503 giữ rows đã tải như handoff. User đổi grade sau chốt không đổi filter membership. BANNED/HEAVY/DEACTIVATED hiện tại bị hide; hết hạn chế hiện lại row cũ mà không tính points mới. ALL_TIME next batch mới cập nhật cohort/points.

Own snapshot sort giúp bounded SQL/keyset, đổi lại thêm field và cần chốt semantics rename. Live sort bằng User join vi phạm owner SQL; đọc toàn leaderboard vào RAM để sort không đạt yêu cầu. Cờ không chặn jobs hoặc profile rewards.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant LeaderboardController as LeaderboardController
    participant StatisticsAccessService as StatisticsAccessService
    participant LeaderboardService as LeaderboardService
    participant LeaderboardRepository as LeaderboardRepository
    participant LeaderboardEntryRepository as LeaderboardEntryRepository
    participant UserLeaderboardQueryService as UserLeaderboardQueryService
    participant EarnedTitleRepository as EarnedTitleRepository
    participant LeaderboardMapper as LeaderboardMapper
    LeaderboardController->>StatisticsAccessService: requireLeaderboard(viewer)
    LeaderboardController->>LeaderboardService: get(viewer,query)
    LeaderboardService->>LeaderboardRepository: findByPeriod(period)
    LeaderboardRepository-->>LeaderboardService: Optional Leaderboard
    opt committed board exists
    LeaderboardService->>LeaderboardEntryRepository: findRankedPage(boardId,grade,cursor,limit)
    LeaderboardEntryRepository-->>LeaderboardService: EntryBatch
    LeaderboardService->>UserLeaderboardQueryService: presentBatch(userIds,asOf)
    UserLeaderboardQueryService-->>LeaderboardService: IdentityMap
    LeaderboardService->>EarnedTitleRepository: matchingWeekBatch(userIds,week)
    EarnedTitleRepository-->>LeaderboardService: awarded user IDs
    LeaderboardService->>LeaderboardMapper: mapPage(board,rows,identities)
    LeaderboardMapper-->>LeaderboardService: LeaderboardPageView
    end
    LeaderboardService-->>LeaderboardController: LeaderboardPageView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller/gate kiểm viewer hiện tại và Gamification; Guest được đọc khi ON, ADMIN chỉ bypass flag chứ không bỏ account gate.

2. Query có period/grade/cursor đã validate; owner service mở read snapshot cho một page, không tính bảng mới.

3. Lấy board hiện hành theo unique period và metadata version/computedAt, không current User.totalPoints.

4. ORM hydrate board implicit. Nếu missing, trả NOT_BUILT theo proposal UI, không đọc entries hoặc tự tạo snapshot.

5. Repository rank lại theo snapshot grade khi lọc, sort/keyset owner-local; verify cursor snapshotVersion trước scan.

6. Trả raw entry projections và last scanned position; chưa bỏ live hidden rows hoặc nén ranks.

7. Batch lookup current identity/status qua User owner, không join User SQL trong Statistics.

8. Mapper có default/placeholder cho DELETED và hide flags theo source; các giao nhau chưa chốt vẫn ở GAP004.

9. Chỉ tab WEEK cần tập người đã nhận title ở global snapshot week; không suy từ filtered displayRank.

10. Dấu Ngôi sao tuần dựa persisted award cùng kỳ; MONTH/ALL_TIME không tự hiện title tháng.

11. Bỏ current hidden rows, giữ ranks đã tính trước hide, map safe identity/points/title. Scan tiếp nếu chưa đủ20 và còn raw entries.

12. DTO có cursor theo last scanned, computedAt/version và snapshotState, không threshold/progress hoặc foreign graph.

13. Read hoàn tất mới trả200; không writes, không award/notification, không tự thay bảng khi cuộn.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M12-002

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở bảng xếp hạng, chọn Tuần và Tất cả. | W vừa chốt; filter=Tất cả; D45; Gamification=true | M2 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| M2 | SYSTEM | Hệ thống kiểm UC004 cho Guest đọc khi cờ Bật, UC005 lấy W đã chốt; UC006 Tất cả giữ hạng snapshot/gồm chưa đặt Lớp. UC007 không ẩn dòng nào vì trạng thái đủ điều kiện, UC010 không nhãn ban. Trả 20 dòng đầu, đầy đủ hạng/avatar/tên kèm username/điểm/dấu Ngôi sao tuần cho người nhận, theo điểm và username trong đồng hạng. Không tính lại bảng hoặc trao danh hiệu khi xem. | D45 dòng 1–20; điểm 990→800, hạng 1–20; danh hiệu chỉ hạng 1–3; mỗi dòng xem bảng dữ liệu D45 | M3 | FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| M3 | ACT-001 | Guest cuộn tiếp để xem thêm các dòng cùng bảng/bộ lọc. | W/Tất cả; đã xem 1–20; còn 25 dòng | M4 | FR-M12-06.13 |
| M4 | SYSTEM | Hệ thống kiểm quyền tiếp tục cho phép, giữ W/Tất cả và thứ tự, trả 20 dòng tiếp theo 21–40, đủ trường như lượt đầu; chưa hết 45 dòng. | D45 dòng 21–40; điểm 790→600; hạng 21–40; không danh hiệu | M5 | FR-M12-06.11, FR-M12-06.13, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| M5 | ACT-001 | Guest tiếp tục cuộn đến các dòng cuối. | W/Tất cả; đã xem 1–40; còn 5 dòng | M6 | FR-M12-06.13 |
| M6 | SYSTEM | Hệ thống kiểm quyền tiếp tục cho phép, trả 5 dòng 41–45 cùng tập/thứ tự/đủ trường; hoàn tất tập 45 dòng. Không tạo giới hạn Top 20 hoặc Top 100. | D45 dòng 41–45; điểm 590→550; hạng 41–45; không danh hiệu; đã tải hết | END:SUCCESS | FR-M12-06.11, FR-M12-06.13, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M1 | Bảng W có đồng hạng và người chưa đặt Lớp/Khối | E1.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E2 | user-choice | M1 | Guest chọn bộ lọc Khối 10 | E2.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E3 | user-choice | M1 | Guest chọn bộ lọc Khối 11 | E3.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E4 | user-choice | M1 | Guest chọn bộ lọc Khối 12 | E4.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E5 | user-choice | M1 | Guest chọn Tháng vừa chốt, không danh hiệu tháng | E5.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E6 | user-choice | M1 | Guest chọn Toàn thời gian đã tính09:40, không dùng điểm tức thời mới thay bảng | E6.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E7 | user-choice | M3 | Sau20 dòng đầu Guest đổi bộ lọc sang Khối 11 | E7.1 | FR-M12-06.03, FR-M12-06.08, FR-M12-06.09, FR-M12-06.11, FR-M12-06.13, BR-M12-16, BR-M12-18, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E8 | system | M1 | An hạng 1 trở thành HEAVY sau chốt; người khác giữ hạng | E8.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E9 | system | M1 | An hạng 1 trở thành BANNED sau chốt; người khác giữ hạng | E9.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E10 | system | M1 | An hạng 1 trở thành DEACTIVATED sau chốt; người khác giữ hạng | E10.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E11 | system | M1 | An hết ban/hết HEAVY/kích hoạt lại, vốn đã có dòng trong W | E11.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E12 | system | M1 | Bảo bị xóa sau khi W đã chốt, vẫn hiện mờ ở W | E12.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E13 | system | M1 | Đổi Lớp/Khối hồ sơ sau chốt không thay bộ lọc snapshot | E13.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E14 | system | M1 | Tổ hợp lọc Khối 11 rồi ẩn An theo diễn giải US, giữ GAP004 | E14.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E15 | system | M1 | Bảng đã có nhưng tập đủ điểm rỗng, không phải chưa có lần chốt | E15.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-04.02, FR-M12-05.09, FR-M12-06.13, BR-M12-18, BR-M12-23, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E16 | user-choice | M1 | Yêu cầu tuần đang diễn ra09/11–15/11 ngoài các bảng hiện hành | E16.1 | FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, BR-M12-14, BR-M12-17, BR-M12-22 |
| E17 | user-choice | M1 | Yêu cầu tháng đang diễn ra11/2026 ngoài các bảng hiện hành | E17.1 | FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, BR-M12-14, BR-M12-17, BR-M12-22 |
| E18 | user-choice | M1 | Yêu cầu tuần cũ26/10–01/11 đã bị thay ngoài các bảng hiện hành | E18.1 | FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, BR-M12-14, BR-M12-17, BR-M12-22 |
| E19 | user-choice | M1 | Yêu cầu chu kỳ Năm ngoài các bảng hiện hành | E19.1 | FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, BR-M12-14, BR-M12-17, BR-M12-22 |
| E20 | user-choice | M1 | Yêu cầu bảng riêng nhóm/giáo viên ngoài các bảng hiện hành | E20.1 | FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, BR-M12-14, BR-M12-17, BR-M12-22 |
| E21 | system | M1 | Toàn thời gian còn dòng An ởbatch09:40, An bị ban09:50; lần tính kế10:40 | E21.1 | FR-M12-06.07, FR-M12-04.01, FR-M12-04.08, FR-M12-06.11, FR-M12-07.01, FR-M12-07.02, BR-M12-19, BR-M12-20, BR-M12-27 |
| E22 | user-choice | M1 | Guest chọn tên hoặc avatar An từ một dòng đã thấy để xem hồ sơ | E22.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03, FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.02, FR-M12-07.04, BR-M12-12, BR-M12-13, BR-M12-27, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E23 | user-choice | M1 | Guest chọn avatar dòng Bảo đã DELETED sau chốt | E23.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03, FR-M02-01.11, FR-M12-03.11 |
| E24 | system | M2 | Gamification Tắt và người yêu cầu không ADMIN | E24.1 | FR-M12-08.01, FR-M12-08.02, FR-M12-08.03, FR-M12-08.04, FR-M12-08.05, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.09, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E25 | system | M4 | Cờ Gamification Tắt trước lúc tải lô tiếp | E25.1 | FR-M12-08.01, FR-M12-08.05, FR-M12-08.08, BR-M12-28 |
| E26 | system | M6 | Cờ Gamification Tắt trước lúc tải lô tiếp | E26.1 | FR-M12-08.01, FR-M12-08.05, FR-M12-08.08, BR-M12-28 |
| E27 | system | M1 | ACT-002 — Cường đọc bảng theo cùng quyền; không yêu cầu quyền quản trị. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E27.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E28 | system | M1 | ACT-008 — Minh đọc bảng theo cùng quyền; không yêu cầu quyền quản trị. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E28.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E29 | system | M1 | ACT-007 — Hòa đọc bảng theo cùng quyền; ADMIN miễn cờ Tắt. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E29.1 | FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E1.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E1.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | ACT-001 | Guest mở bảng, chọn Tuần và 10. — D-RANK; tab=Tuần; Lớp/Khối=10; bảng đã tồn tại/chốt; cờ Bật — E2.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E2.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 10 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 1 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-001 | Guest mở bảng, chọn Tuần và 11. — D-RANK; tab=Tuần; Lớp/Khối=11; bảng đã tồn tại/chốt; cờ Bật — E3.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E3.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 3 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | ACT-001 | Guest mở bảng, chọn Tuần và 12. — D-RANK; tab=Tuần; Lớp/Khối=12; bảng đã tồn tại/chốt; cờ Bật — E4.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E4.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 12 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 0 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — Không có dòng đủ điều kiện trong bảng đã có/bộ lọc này — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | ACT-001 | Guest mở bảng, chọn Tháng và Tất cả. — D-RANK; tab=Tháng; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E5.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E5.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tháng vừa chốt M. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | ACT-001 | Guest mở bảng, chọn Toàn thời gian và Tất cả. — D-RANK; tab=Toàn thời gian; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E6.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E6.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: toàn thời gian A lúc 09:40. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | ACT-001 | Guest đổi bộ lọc sang Khối 11 trên bảng W. — D45 W; đã tải20 dòng Tất cả; muốn tập Khối 11; snapshot Lớp tại chốt — E7.2 — FR-M12-06.03, FR-M12-06.08, FR-M12-06.09 |
| E7.2 | SYSTEM | Hệ thống kiểm cờ, lấy lại W và lọc các dòng có Khối 11 tại lúc chốt: U-02,06,10,14,18,22,26,30,34,38,42. Đánh lại hạng 1–11 theo điểm; trả hết 11 dòng đủ trường, không chắp tiếp lô Tất cả hoặc trao danh hiệu theo hạng lọc. Dấu danh hiệu giữ người nhận toàn tuần U-02, các người khác không được thêm dấu. — D45 Khối 11: user02(980,hạng 1,có danh hiệu), user06(940,hạng 2), user10(900,hạng 3), user14(860,hạng 4), user18(820,hạng 5), user22(780,hạng 6), user26(740,hạng 7), user30(700,hạng 8), user34(660,hạng 9), user38(620,hạng 10), user42(580,hạng 11); avatar/tên theo D45 — END:SUCCESS — FR-M12-06.03, FR-M12-06.08, FR-M12-06.09, FR-M12-06.11, FR-M12-06.13, BR-M12-16, BR-M12-18, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-002/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; An có trong W lúc chốt nhưng sau chốt chuyển HEAVY — E8.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E8.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; An có trong W lúc chốt nhưng sau chốt chuyển BANNED — E9.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E9.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E10

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E10.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; An có trong W lúc chốt nhưng sau chốt chuyển DEACTIVATED — E10.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E10.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E11

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E11.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E11.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E11.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E12

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E12.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; Bảo DELETED sau chốt; không đồng thời HEAVY; hạng 2 hiện mờ — E12.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E12.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; [Người dùng đã xóa], hiện mờ; điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E13

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E13.1 | ACT-001 | Guest mở bảng, chọn Tuần và 11. — D-RANK; tab=Tuần; Lớp/Khối=11; bảng đã tồn tại/chốt; cờ Bật; Cường tại chốt Khối 11, hiện hồ sơ Khối 12; dùng Khối 11 cho W — E13.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E13.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 3 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E14

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E14.1 | ACT-001 | Guest mở bảng, chọn Tuần và 11. — D-RANK; tab=Tuần; Lớp/Khối=11; bảng đã tồn tại/chốt; cờ Bật; An sau chốt BANNED; lọc11 có An 1/Bảo 2/Cường 2 trước khi ẩn — E14.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E14.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 2 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Tổ hợp lọc rồi ẩn là diễn giải US cần review tại GAP004. — hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E15

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E15.1 | ACT-001 | Guest chọn Tuần W/Tất cả ở bộ không có người điểm>0. — W đã được chốt; tập đủ điều kiện=[]; không lấy tình huống này thay GAP001 — E15.2 — FR-M12-06.01, FR-M12-06.02 |
| E15.2 | SYSTEM | Hệ thống kiểm cờ, đọc W đã có và trả không có dòng được xếp hạng; không đưa người 0 điểm vào hoặc tạo danh hiệu. — W tồn tại/đã chốt; rows=[]; không bịa bảng trước lần chốt đầu — END:SUCCESS — FR-M12-04.02, FR-M12-05.09, FR-M12-06.13, BR-M12-18, BR-M12-23, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-002/E16

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E16.1 | ACT-001 | Guest yêu cầu xem tuần đang diễn ra09/11–15/11. — Không chọn một trong 3 kết quả hiện hành được nguồn cho phép — E16.2 — FR-M12-06.02, FR-M12-06.04, FR-M12-06.06 |
| E16.2 | SYSTEM | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. — Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu — END:REJECTED — FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, BR-M12-14, BR-M12-17, BR-M12-22 |

#### SC-M12-002/E17

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E17.1 | ACT-001 | Guest yêu cầu xem tháng đang diễn ra11/2026. — Không chọn một trong 3 kết quả hiện hành được nguồn cho phép — E17.2 — FR-M12-06.02, FR-M12-06.04, FR-M12-06.06 |
| E17.2 | SYSTEM | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. — Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu — END:REJECTED — FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, BR-M12-14, BR-M12-17, BR-M12-22 |

#### SC-M12-002/E18

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E18.1 | ACT-001 | Guest yêu cầu xem tuần cũ26/10–01/11 đã bị thay. — Không chọn một trong 3 kết quả hiện hành được nguồn cho phép — E18.2 — FR-M12-06.02, FR-M12-06.04, FR-M12-06.06 |
| E18.2 | SYSTEM | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. — Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu — END:REJECTED — FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, BR-M12-14, BR-M12-17, BR-M12-22 |

#### SC-M12-002/E19

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E19.1 | ACT-001 | Guest yêu cầu xem chu kỳ Năm. — Không chọn một trong 3 kết quả hiện hành được nguồn cho phép — E19.2 — FR-M12-06.02, FR-M12-06.04, FR-M12-06.06 |
| E19.2 | SYSTEM | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. — Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu — END:REJECTED — FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, BR-M12-14, BR-M12-17, BR-M12-22 |

#### SC-M12-002/E20

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E20.1 | ACT-001 | Guest yêu cầu xem bảng riêng nhóm/giáo viên. — Không chọn một trong 3 kết quả hiện hành được nguồn cho phép — E20.2 — FR-M12-06.02, FR-M12-06.04, FR-M12-06.06 |
| E20.2 | SYSTEM | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. — Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu — END:REJECTED — FR-M12-04.05, FR-M12-04.13, FR-M12-04.14, FR-M12-06.02, FR-M12-06.04, FR-M12-06.06, BR-M12-14, BR-M12-17, BR-M12-22 |

#### SC-M12-002/E21

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E21.1 | ACT-001 | Guest mở Toàn thời gian sau khi An bị ban. — An ACTIVE lúc 09:40, total 50; 09:50→BANNED; T10:00; nextbatch10:40; các lớp kháccho phép — E21.2 — FR-M12-06.07 |
| E21.2 | SYSTEM | Hệ thống lấy kết quả09:40, không tự tính lại toàn thời gian vì đọc. Tên An còn trong kết quả được hiển thị kèm “Tài khoản đã bị khóa” theo trạng thái hiện tại; số liệu/hạng giữ snapshot, không công khai mức cảnh cáo. AUT004 sẽ loại An ởlần10:40 nếu còn BANNED. — An @an_11; avatar AV-A; điểm 50/hạng 1 theo 09:40; ban Label=Tài khoản đã bị khóa; tab Toàn thời gian không danh hiệu — END:SUCCESS — FR-M12-04.01, FR-M12-04.08, FR-M12-06.07, FR-M12-06.11, FR-M12-07.01, FR-M12-07.02, BR-M12-19, BR-M12-20, BR-M12-27 |

#### SC-M12-002/E22

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E22.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E22.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E22.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — E22.3 — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E22.3 | ACT-001 | Guest chọn tên/avatar của An trên dòng hạng 1. — W An điểm 50; target U-A/@an_11; An ACTIVE; muốn hồ sơ với dữ liệu hiện hành M02 — E22.4 — FR-M12-06.12 |
| E22.4 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-002/E23

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E23.1 | ACT-001 | Guest mở bảng, chọn Tuần và Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật — E23.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E23.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; [Người dùng đã xóa], hiện mờ; điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — E23.3 — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |
| E23.3 | ACT-001 | Guest chọn avatar của dòng hiện mờ [Người dùng đã xóa] ở hạng 2. — W hạng 2; target Bảo/U-B DELETED; không cần biết username cũ để khôi phục hồ sơ — E23.4 — FR-M12-06.12 |
| E23.4 | SYSTEM | Hệ thống mở theo M02 và trả “người dùng không tồn tại” vì tài khoản DELETED; không cung cấp hồ sơ/huy hiệu. Dòng W hiện mờ vẫn theo quy tắc bảngđã chốt, không xóa bảng vì lần mở hồ sơ không đạt. — Profile không tồn tại; bảng W đã xem giữ; badges DELETED không hiện — END:REJECTED — FR-M02-01.11, FR-M12-03.11, FR-M12-04.11, FR-M12-06.12 |

#### SC-M12-002/E24

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E24.1 | SYSTEM | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; nút upvote/lối vào bảng vẫn hiện, số upvote/điểm/thành tích/nhãn vẫn hiện theo quyền. Không ghi nhận lần bấm hoặc mở bảng thành công. Dữliệu và tác vụ nền vẫn chạy; bật lại không bù yêu cầu bịtừ chối. — Gamification=false; không ADMIN; yêu cầu hiện tại bị chặn — END:REJECTED — FR-M12-08.01, FR-M12-08.02, FR-M12-08.03, FR-M12-08.04, FR-M12-08.05, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.09, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |

#### SC-M12-002/E25

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E25.1 | SYSTEM | Hệ thống kiểm quyền yêu cầu mới và từ chối thông báo “Hệ thống đang bận, vui lòng thử lại sau”; không tải lô mới. Những dòng trước đã đọc hợp lệ khôngbị coi là lô mới hoặc bị tính lại. — Lô trước giữ; yêu cầu tiếp bị chặn; không làm bù khi bật — END:REJECTED — FR-M12-08.01, FR-M12-08.05, FR-M12-08.08, BR-M12-28 |

#### SC-M12-002/E26

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E26.1 | SYSTEM | Hệ thống kiểm quyền yêu cầu mới và từ chối thông báo “Hệ thống đang bận, vui lòng thử lại sau”; không tải lô mới. Những dòng trước đã đọc hợp lệ khôngbị coi là lô mới hoặc bị tính lại. — Lô trước giữ; yêu cầu tiếp bị chặn; không làm bù khi bật — END:REJECTED — FR-M12-08.01, FR-M12-08.05, FR-M12-08.08, BR-M12-28 |

#### SC-M12-002/E27

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E27.1 | ACT-002 | Cường mở bảng Tuần/Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; Gamification=true — E27.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E27.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E28

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E28.1 | ACT-008 | Minh mở bảng Tuần/Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; Gamification=true — E28.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E28.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### SC-M12-002/E29

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E29.1 | ACT-007 | Hòa mở bảng Tuần/Tất cả. — D-RANK; tab=Tuần; Lớp/Khối=Tất cả; bảng đã tồn tại/chốt; cờ Bật; Gamification=false, ADMIN qua cờ — E29.2 — FR-M12-06.01, FR-M12-06.02, FR-M12-06.03 |
| E29.2 | SYSTEM | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. — hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 — END:SUCCESS — FR-M12-04.02, FR-M12-04.06, FR-M12-04.07, FR-M12-04.08, FR-M12-04.09, FR-M12-04.10, FR-M12-04.11, FR-M12-04.12, FR-M12-04.17, FR-M12-04.18, FR-M12-06.01, FR-M12-06.02, FR-M12-06.03, FR-M12-06.04, FR-M12-06.05, FR-M12-06.06, FR-M12-06.07, FR-M12-06.08, FR-M12-06.09, FR-M12-06.10, FR-M12-06.11, FR-M12-06.12, FR-M12-06.13, BR-M12-14, BR-M12-16, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-24, BR-M12-29, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M12-07.01, FR-M12-07.03 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M6 | SUCCESS | Hệ thống kiểm quyền tiếp tục cho phép, trả 5 dòng 41–45 cùng tập/thứ tự/đủ trường; hoàn tất tập 45 dòng. Không tạo giới hạn Top 20 hoặc Top 100. Dữ liệu kết quả theo bước: D45 dòng 41–45; điểm 590→550; hạng 41–45; không danh hiệu; đã tải hết |
| E1.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E2.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 10 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 1 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30 |
| E3.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 3 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần |
| E4.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 12 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 0 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: Không có dòng đủ điều kiện trong bảng đã có/bộ lọc này |
| E5.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tháng vừa chốt M. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E6.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: toàn thời gian A lúc 09:40. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E7.2 | SUCCESS | Hệ thống kiểm cờ, lấy lại W và lọc các dòng có Khối 11 tại lúc chốt: U-02,06,10,14,18,22,26,30,34,38,42. Đánh lại hạng 1–11 theo điểm; trả hết 11 dòng đủ trường, không chắp tiếp lô Tất cả hoặc trao danh hiệu theo hạng lọc. Dấu danh hiệu giữ người nhận toàn tuần U-02, các người khác không được thêm dấu. Dữ liệu kết quả theo bước: D45 Khối 11: user02(980,hạng 1,có danh hiệu), user06(940,hạng 2), user10(900,hạng 3), user14(860,hạng 4), user18(820,hạng 5), user22(780,hạng 6), user26(740,hạng 7), user30(700,hạng 8), user34(660,hạng 9), user38(620,hạng 10), user42(580,hạng 11); avatar/tên theo D45 |
| E8.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E9.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E10.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 4 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E11.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E12.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; [Người dùng đã xóa], hiện mờ; điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E13.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 3 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần |
| E14.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, lọc Khối 11 và UC008 đánh hạng=1+số người điểm cao hơn; đồng điểm cùng hạng, username A–Z. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 2 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Tổ hợp lọc rồi ẩn là diễn giải US cần review tại GAP004. Dữ liệu kết quả theo bước: hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần |
| E15.2 | SUCCESS | Hệ thống kiểm cờ, đọc W đã có và trả không có dòng được xếp hạng; không đưa người 0 điểm vào hoặc tạo danh hiệu. Dữ liệu kết quả theo bước: W tồn tại/đã chốt; rows=[]; không bịa bảng trước lần chốt đầu |
| E16.2 | REJECTED | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. Dữ liệu kết quả theo bước: Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu |
| E17.2 | REJECTED | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. Dữ liệu kết quả theo bước: Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu |
| E18.2 | REJECTED | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. Dữ liệu kết quả theo bước: Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu |
| E19.2 | REJECTED | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. Dữ liệu kết quả theo bước: Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu |
| E20.2 | REJECTED | Hệ thống không cung cấp bảng ngoài phạm vi; không tự trả bảng khác như thể đã đáp ứng yêu cầu hoặc tạo dữ liệu mới. Dữ liệu kết quả theo bước: Chỉ Tuần/Tháng vừa chốt và Toàn thời gian gần nhất; không bảng yêu cầu |
| E21.2 | SUCCESS | Hệ thống lấy kết quả09:40, không tự tính lại toàn thời gian vì đọc. Tên An còn trong kết quả được hiển thị kèm “Tài khoản đã bị khóa” theo trạng thái hiện tại; số liệu/hạng giữ snapshot, không công khai mức cảnh cáo. AUT004 sẽ loại An ởlần10:40 nếu còn BANNED. Dữ liệu kết quả theo bước: An @an_11; avatar AV-A; điểm 50/hạng 1 theo 09:40; ban Label=Tài khoản đã bị khóa; tab Toàn thời gian không danh hiệu |
| E22.4 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E23.4 | REJECTED | Hệ thống mở theo M02 và trả “người dùng không tồn tại” vì tài khoản DELETED; không cung cấp hồ sơ/huy hiệu. Dòng W hiện mờ vẫn theo quy tắc bảngđã chốt, không xóa bảng vì lần mở hồ sơ không đạt. Dữ liệu kết quả theo bước: Profile không tồn tại; bảng W đã xem giữ; badges DELETED không hiện |
| E24.1 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; nút upvote/lối vào bảng vẫn hiện, số upvote/điểm/thành tích/nhãn vẫn hiện theo quyền. Không ghi nhận lần bấm hoặc mở bảng thành công. Dữliệu và tác vụ nền vẫn chạy; bật lại không bù yêu cầu bịtừ chối. Dữ liệu kết quả theo bước: Gamification=false; không ADMIN; yêu cầu hiện tại bị chặn |
| E25.1 | REJECTED | Hệ thống kiểm quyền yêu cầu mới và từ chối thông báo “Hệ thống đang bận, vui lòng thử lại sau”; không tải lô mới. Những dòng trước đã đọc hợp lệ khôngbị coi là lô mới hoặc bị tính lại. Dữ liệu kết quả theo bước: Lô trước giữ; yêu cầu tiếp bị chặn; không làm bù khi bật |
| E26.1 | REJECTED | Hệ thống kiểm quyền yêu cầu mới và từ chối thông báo “Hệ thống đang bận, vui lòng thử lại sau”; không tải lô mới. Những dòng trước đã đọc hợp lệ khôngbị coi là lô mới hoặc bị tính lại. Dữ liệu kết quả theo bước: Lô trước giữ; yêu cầu tiếp bị chặn; không làm bù khi bật |
| E27.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E28.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |
| E29.2 | SUCCESS | Hệ thống kiểm UC004, lấy đúng kết quả hiện hành UC005: tuần vừa chốt W. UC006 dùng Lớp/Khối của snapshot, giữ hạng đã ghi cho Tất cả, gồm người chưa đặt. UC007 áp trạng thái trên bảng đã chốt: ẩn dòng mới HEAVY/BANNED/DEACTIVATED, DELETED sau chốt hiện mờ; người khác không bị nén hạng. Toàn thời gian dùng lần tính gần nhất. UC010 gắn nhãn ban chỉ tại tên còn được phép hiện; không lộ mức cảnh cáo. Trả đủ trường và tất cả 5 dòng của bộ này (≤20), không tính lại điểm/chốt hoặc trao lại danh hiệu vì đọc/lọc. Dữ liệu kết quả theo bước: hạng 1; avatar=AV-A; Nguyễn An (@an_11); điểm=50; Ngôi sao tuần; hạng 2; avatar=AV-B; Trần Bảo (@bao_11); điểm=40; Ngôi sao tuần; hạng 2; avatar=AV-C; Lê Cường (@cuong_11); điểm=40; Ngôi sao tuần; hạng 4; avatar=AV-D; Đỗ Dũng (@dung_10); điểm=30; hạng 5; avatar=AV-E; Hà (@ha_none); điểm=5 |

## 9. Automation và FR/BR

| ID | Yêu cầu nguồn |
|---|---|
| FR-M02-01.01 | Khi người dùng mở địa chỉ /u/{username} của một tài khoản ACTIVE hoặc BANNED, hệ thống phải hiển thị trang hồ sơ của người dùng đó. |
| FR-M02-01.09 | Hệ thống phải hiển thị tổng điểm của người dùng phản ánh ngay mỗi thay đổi điểm, không chờ chu kỳ tính bảng xếp hạng. |
| FR-M02-01.10 | Hệ thống phải chỉ hiển thị badge người dùng đã đạt, không hiển thị tiến độ tới badge chưa đạt. |
| FR-M02-01.11 | Nếu tài khoản của hồ sơ ở trạng thái DEACTIVATED hoặc DELETED, hệ thống phải hiển thị "người dùng không tồn tại" thay cho nội dung hồ sơ. |
| FR-M02-01.12 | Nếu tài khoản của hồ sơ ở trạng thái BANNED, hệ thống phải hiển thị nhãn "Tài khoản đã bị khóa" trên trang hồ sơ. |
| FR-M02-01.16 | Hệ thống phải cho phép Guest xem trang hồ sơ ở ngữ cảnh người xem, chỉ đọc. |
| FR-M02-01.24 | Nếu chủ hồ sơ đạt danh hiệu "Ngôi sao tuần" ở tuần vừa chốt, hệ thống phải hiển thị danh hiệu đó trên trang hồ sơ cạnh badge, từ lúc chốt tuần tới lần chốt tuần sau, không kèm số lần đạt hay danh sách tuần đạt (BR-M02-37). |
| FR-M02-01.25 | Hệ thống phải không hiển thị trên hồ sơ các lần đạt "Ngôi sao tuần" của những tuần trước tuần vừa chốt (BR-M02-37). |
| FR-M12-02.05 | Hệ thống phải không giảm điểm theo thời gian (BR-M12-06). |
| FR-M12-03.04 | Hệ thống phải không thu hồi huy hiệu đã trao, kể cả khi điểm sau đó giảm dưới ngưỡng (BR-M12-12). |
| FR-M12-03.05 | Nếu người dùng đã có một huy hiệu, hệ thống phải không trao lại huy hiệu đó khi điểm chạm ngưỡng lần nữa và giữ ngày đạt đầu tiên (BR-M12-12). |
| FR-M12-03.06 | Hệ thống phải cung cấp cho nơi hiển thị (M02) các huy hiệu người dùng đã đạt kèm ngày đạt, không kèm ngưỡng điểm (BR-M12-12). |
| FR-M12-03.07 | Hệ thống phải không cung cấp huy hiệu chưa đạt hay tiến độ tới huy hiệu chưa đạt (BR-M12-13). |
| FR-M12-03.11 | Nếu tài khoản đã bị xóa (DELETED), hệ thống phải không hiển thị huy hiệu của tài khoản đó (BR-M12-21). |
| FR-M12-04.01 | Hệ thống phải tính lại bảng toàn thời gian mỗi 60 phút (BR-M12-19). |
| FR-M12-04.02 | Hệ thống phải xếp người dùng theo điểm trong chu kỳ, từ cao xuống thấp, chỉ xét người có điểm trong chu kỳ lớn hơn 0 (BR-M12-15, BR-M12-18). |
| FR-M12-04.03 | Hệ thống phải xác định chu kỳ tuần từ 00:00 thứ Hai đến trước 00:00 thứ Hai tuần sau và chu kỳ tháng từ 00:00 ngày mùng 1 đến trước 00:00 ngày mùng 1 tháng sau, theo giờ Việt Nam (UTC+7) (BR-M12-14). |
| FR-M12-04.04 | Hệ thống phải dùng tổng điểm làm điểm của chu kỳ toàn thời gian (BR-M12-15). |
| FR-M12-04.05 | Hệ thống phải không có chu kỳ năm (BR-M12-14). |
| FR-M12-04.06 | Hệ thống phải cho những người cùng điểm trong chu kỳ cùng một thứ hạng, và cho người kế tiếp thứ hạng bằng số người đứng trên cộng một (BR-M12-18). |
| FR-M12-04.07 | Trong khi người dùng ở mức cảnh cáo HEAVY, hệ thống phải loại người đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.08 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải loại tài khoản đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.09 | Hệ thống phải không loại người dùng ở mức cảnh cáo LIGHT hoặc MEDIUM khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.10 | Khi người dùng không còn ở mức HEAVY, tài khoản không còn BANNED hoặc DEACTIVATED, hệ thống phải đưa người đó trở lại bảng toàn thời gian từ lần tính kế tiếp và hiện lại dòng của người đó trên bảng tuần, tháng đã chốt (BR-M12-20). |
| FR-M12-04.11 | Khi một tài khoản chuyển sang DELETED, hệ thống phải tiếp tục hiện tài khoản đó trên bảng tuần, tháng đã chốt đang hiển thị ở dạng hiện mờ kèm nhãn "[Người dùng đã xóa]" (BR-M12-21). |
| FR-M12-04.12 | Hệ thống phải không đưa tài khoản DELETED vào bảng của các lần chốt sau và loại tài khoản đó khỏi bảng toàn thời gian từ lần tính kế tiếp (BR-M12-21). |
| FR-M12-04.13 | Hệ thống phải chỉ có một bảng xếp hạng toàn hệ thống cho mỗi chu kỳ, không có bảng theo nhóm hay bảng riêng cho giáo viên (BR-M12-17). |
| FR-M12-04.14 | Hệ thống phải chỉ giữ bảng đã chốt của tuần vừa kết thúc, bảng đã chốt của tháng vừa kết thúc và kết quả lần tính gần nhất của bảng toàn thời gian; không lưu bảng của các chu kỳ cũ hơn (BR-M12-22). |
| FR-M12-04.15 | Hệ thống phải tính điểm trong chu kỳ chỉ từ các upvote có thời điểm upvote trong chu kỳ, còn hiệu lực lúc tính và nằm trên nội dung chưa bị trừ điểm lúc tính (BR-M12-15). |
| FR-M12-04.16 | Khi một upvote bị rút hoặc một nội dung bị trừ điểm, hệ thống phải không trừ vào điểm trong chu kỳ của chu kỳ khác với chu kỳ của upvote đó và không đổi bảng đã chốt (BR-M12-15). |
| FR-M12-04.17 | Trong khi tài khoản ở trạng thái DEACTIVATED, hệ thống phải loại tài khoản đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.18 | Nếu một người trên bảng tuần, tháng đã chốt trở thành HEAVY, BANNED hoặc DEACTIVATED sau lúc chốt, hệ thống phải ẩn dòng của người đó khi hiển thị và giữ nguyên thứ hạng đã chốt của những người khác (BR-M12-20). |
| FR-M12-04.19 | Hệ thống phải tiếp tục tính điểm cho người đang bị loại khỏi bảng xếp hạng, để khi trở lại người đó có đủ điểm trong chu kỳ (BR-M12-20). |
| FR-M12-05.09 | Nếu số người có điểm tuần lớn hơn 0 ít hơn 3, hệ thống phải chỉ trao danh hiệu cho những người đó, và không trao cho ai khi tuần không có người nào có điểm (BR-M12-23). |
| FR-M12-05.12 | Hệ thống phải cung cấp cho hồ sơ (M02) danh hiệu "Ngôi sao tuần" chỉ khi người dùng đạt danh hiệu ở tuần vừa chốt, từ lúc chốt tới lần chốt tuần sau, không kèm số lần đạt hay danh sách tuần đạt (BR-M12-24). |
| FR-M12-05.13 | Hệ thống phải không hiển thị lịch sử các lần đạt "Ngôi sao tuần" ở bất kỳ đâu, dù vẫn lưu bản ghi của mỗi lần đạt (BR-M12-24). |
| FR-M12-06.01 | Hệ thống phải cho Guest và người dùng đã đăng nhập xem bảng xếp hạng. |
| FR-M12-06.02 | Hệ thống phải cho người xem chọn một trong ba tab: Tuần (tuần vừa kết thúc), Tháng (tháng vừa kết thúc), Toàn thời gian (BR-M12-14, BR-M12-22). |
| FR-M12-06.03 | Hệ thống phải cho người xem lọc bảng xếp hạng theo Lớp/Khối 10, 11, 12 hoặc Tất cả, trong đó Tất cả gồm cả người chưa đặt Lớp/Khối (BR-M12-16). |
| FR-M12-06.04 | Hệ thống phải hiển thị ở tab Tuần, Tháng bảng đã chốt của chu kỳ vừa kết thúc, không hiển thị bảng của tuần, tháng đang diễn ra (BR-M12-22). |
| FR-M12-06.05 | Hệ thống phải hiển thị cùng một thứ hạng cho những người đồng hạng (BR-M12-18). |
| FR-M12-06.06 | Hệ thống phải không cho xem bảng xếp hạng của các chu kỳ cũ hơn chu kỳ vừa chốt (BR-M12-22). |
| FR-M12-06.07 | Hệ thống phải hiển thị ở tab Toàn thời gian kết quả của lần tính định kỳ gần nhất (BR-M12-19). |
| FR-M12-06.08 | Khi lọc theo Lớp/Khối, hệ thống phải đánh lại thứ hạng trong nhóm lọc theo cùng quy tắc đồng hạng (BR-M12-16). |
| FR-M12-06.09 | Hệ thống phải xét Lớp/Khối của mỗi người tại lúc chốt bảng, với tab Toàn thời gian tại lần tính gần nhất (BR-M12-16). |
| FR-M12-06.10 | Hệ thống phải hiển thị những người đồng hạng theo username từ A đến Z (BR-M12-18). |
| FR-M12-06.11 | Hệ thống phải hiển thị ở mỗi dòng: thứ hạng, avatar, tên hiển thị kèm username, điểm trong chu kỳ, dấu "Ngôi sao tuần" ở tab Tuần với người nhận danh hiệu, và nhãn "[Người dùng đã xóa]" với tài khoản đã xóa (BR-M12-29). |
| FR-M12-06.12 | Khi người xem bấm vào tên hoặc avatar trên một dòng, hệ thống phải mở hồ sơ của người đó (BR-M12-29). |
| FR-M12-06.13 | Hệ thống phải hiển thị mọi người có điểm trong chu kỳ lớn hơn 0, tải 20 dòng mỗi lần cuộn (BR-M12-29). |
| FR-M12-07.01 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải hiển thị nhãn "Tài khoản đã bị khóa" cạnh tên tài khoản ở mọi nơi tên đó xuất hiện, gồm trang hồ sơ, tên tác giả trên bài viết, bình luận, kể cả trong Trending (BR-M12-27). |
| FR-M12-07.02 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải tiếp tục hiển thị hồ sơ, bài viết, bình luận của tài khoản như bình thường (BR-M12-27). |
| FR-M12-07.03 | Khi tài khoản không còn BANNED, hệ thống phải bỏ nhãn "Tài khoản đã bị khóa" (BR-M12-27). |
| FR-M12-07.04 | Hệ thống phải dùng nhãn "Tài khoản đã bị khóa" riêng, khác nhãn "Tài khoản tạm thời vô hiệu hoá" của tài khoản DEACTIVATED (BR-M12-27). |
| FR-M12-08.01 | Trong khi cờ Gamification tắt, nếu người dùng không phải Admin gửi yêu cầu tới module, hệ thống phải từ chối và hiển thị "Hệ thống đang bận, vui lòng thử lại sau" (BR-M12-28). |
| FR-M12-08.02 | Trong khi cờ Gamification tắt, hệ thống phải vẫn hiển thị lối vào của module (BR-M12-28). |
| FR-M12-08.03 | Trong khi cờ Gamification tắt, hệ thống phải tiếp tục tính điểm và bảng xếp hạng (BR-M12-28). |
| FR-M12-08.04 | Trong khi cờ Gamification tắt, hệ thống phải giữ nguyên dữ liệu của module (BR-M12-28). |
| FR-M12-08.05 | Khi cờ Gamification được bật lại, hệ thống phải không bù lại những yêu cầu đã bị từ chối trong lúc tắt (BR-M12-28). |
| FR-M12-08.06 | Trong khi cờ Gamification tắt, hệ thống phải cho Admin dùng module như khi cờ bật (BR-M12-28). |
| FR-M12-08.07 | Hệ thống phải khởi tạo cờ Gamification ở trạng thái Bật (BR-M12-28). |
| FR-M12-08.08 | Trong khi cờ Gamification tắt, nếu người dùng không phải Admin upvote, rút upvote hoặc mở bảng xếp hạng, hệ thống phải từ chối, và vẫn hiển thị nút upvote và lối vào bảng xếp hạng (BR-M12-28). |
| FR-M12-08.09 | Trong khi cờ Gamification tắt, hệ thống phải tiếp tục trừ, hoàn điểm theo nội dung, trao huy hiệu, tính bảng toàn thời gian, chốt tuần, tháng, trao danh hiệu tuần và gửi thông báo huy hiệu, danh hiệu (BR-M12-28). |
| FR-M12-08.10 | Trong khi cờ Gamification tắt, hệ thống phải tiếp tục hiển thị số upvote trên bài viết, bình luận, điểm, huy hiệu, danh hiệu trên hồ sơ và nhãn "Tài khoản đã bị khóa" (BR-M12-28). |
| BR-M12-12 | Sự kiện |
| BR-M12-13 | Ràng buộc |
| BR-M12-14 | Ràng buộc |
| BR-M12-16 | Ràng buộc |
| BR-M12-17 | Sự kiện |
| BR-M12-18 | Tính toán |
| BR-M12-19 | Kích hoạt |
| BR-M12-20 | Suy diễn |
| BR-M12-21 | Suy diễn |
| BR-M12-22 | Sự kiện |
| BR-M12-23 | Tính toán |
| BR-M12-24 | Ràng buộc |
| BR-M12-27 | Suy diễn |
| BR-M12-28 | Suy diễn |
| BR-M12-29 | Ràng buộc |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: SC-M12-002 main:45 rows tải20/20/5, không cap20/100; cùng snapshot/filter suốt lần cuộn.
- IMP-02: Tie1,2,2,4; grade-filter rank lại nhưng title vẫn global winners, current hide không nén ranks còn lại.
- IMP-03: Grade đổi sau compute không đổi entry cohort; DELETED WEEK/MONTH placeholder và profile404.
- IMP-04: FlagOFF giữa load-more503 giữ rows cũ; snapshot replaced409 reset, invalid cursor/filter400.
- IMP-05: NOT_BUILT và BUILT_EMPTY có metadata khác nhau; không trả live totals để che missing snapshot.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M12-001 | NOTE-M12-01; FR-M12-04.01, FR-M12-05.01, FR-M12-05.08, BR-M12-22, BR-M12-25 | SC002/UC005: tab mặc định, trước lần tính/chốt đầu và khoảng cuối kỳ→batch chưa đủ hợp đồng hiển thị. Yêu cầu chọn rõ tab trong scenario, giữ bảng hiện hành tới chốt sau; không tự đặt bảng0/trang lỗi hoặc gán thành công cho dữ liệu chưa có. | SC-M12-002, UC-M12-005 | yes | open | - |

| GAP-SC-M12-004 | NOTE-M12-04; BR-M12-16, BR-M12-20, BR-M12-21, FR-M12-06.08, FR-M12-04.18 | SC002/UC006/007: lọc theo snapshot rồi áp ẩn dòng là diễn giải US cần review để giữ đồng thời đánh lại hạng bộ lọc và không nén do ẩn. DELETED đồng thời HEAVY chưa chốt ưu tiên; không tự đặt cho/ẩn trường hợp giao nhau. | SC-M12-002, UC-M12-006, UC-M12-007 | yes | open | - |

| GAP-SC-M12-006 | NOTE-M12-07; FR-M12-01.03, FR-M12-01.13, BR-M12-07, BR-M12-25 | SC001/AUT: trùng/đồng thời/lỗi lưu hoặc giao thông báo, gián đoạn batch chưa có hợp đồng xử lý. Giữ một lượt/tức thời/deadline60 phút; không tự viết rollback/retry/atomicity/outbox/cron/backfill hoặc thông báo lỗi mới. | SC-M12-001 và AUT / đồng thời | yes | open | - |

- DR-STATS-SNAPSHOT-USERNAME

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--before-first-close--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--before-first-close--desktop.dc.html) | `808d2bfccf01eadd16ec0082505f5019cbfa4d5e15d1fa4ce3947292143dedbe` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop--dark.dc.html) | `2daba7e29899d5c093e9d0f52f82c2318ef2410622653701a783eb72ea6df221` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--default--desktop.dc.html) | `89fd534a3aa17a265592bae53fb050a09ad55768a15da280b3ce21a3e1079e7f` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty--desktop.dc.html) | `d3b6ef6299754736e65b56813829bfa64ccdc8c8037df3a2f627db11d6dd92db` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty-all--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--empty-all--desktop.dc.html) | `331f76de8429f1461fd3300ba7302e7de0acb201a0f12250a16b31ed82237943` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--error--desktop.dc.html) | `89d9ef690d1e3be8c5b37696811d2b23f242f74742dad5d7606b8b020d51d6a7` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--guest--desktop.dc.html) | `a40e50071f6e032fde1967abd6d193d50d224e89d93494e1bfd56b8436739925` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--load-more-blocked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--load-more-blocked--desktop.dc.html) | `b13abc948e666fa8272c3901bb950601c67b8c6b95af0b14e92d5c1580263273` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--loading--desktop.dc.html) | `bef2113bcfbb331729145c7f71568505ac5fb6d70b734494553657cd1cd9f1fc` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M12-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M12-01--long--desktop.dc.html) | `fdc03726ca46a21945287d36b708622e0aba40e00ee445e6db84d4148358dc8f` |
