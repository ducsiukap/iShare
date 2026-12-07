# Chốt tuần, tháng và trao Ngôi sao tuần — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Lượt hourly đầu sau khi tuần/tháng kết thúc xác định kỳ vừa kết thúc, tính final board và công bố. WEEK trao mọi global rank1–3 gồm tie và persist notice, MONTH chỉ board. Không running-week board, monthly title hoặc public lịch sử nhiều tuần.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| calendar | in | BusinessTime VN, start/end kỳ liền trước, [start,end); expectedStart so với board.periodStart. |
| cohort | in | Weighted effective upvotes đúng period và content accounting; User eligibility/grade qua owner. |
| close / award | sub | WEEK global rank<=3 positive, unique(user,week), mọi tie nhận; grade-filter không tạo winner. |
| publish / notify | out | WEEK/MONTH current entries, current weeklyStar đến lần chốt sau; history earned giữ nhưng không public. |

## 3. Class và sequence client

Client N/A. Entry nội bộ/job cụ thể ở mục4–7; không tạo HTTP, page hoặc actor Scheduler giả. UI upvote/Profile thuộc caller nếu được dẫn trong supplementary SC.


## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace Entry {
      class LeaderboardJob {
        +run() void
      }
      class LeaderboardCloseWorkflow {
        +close(period LeaderboardPeriod, asOf Instant) CloseReceipt
      }
    }
    namespace Workflow {
      class ClosePeriodTransaction {
        +apply(period LeaderboardPeriod, asOf Instant) PreparedClose
      }
    }
    namespace Service {
      class LeaderboardService {
        +prepareEndedPeriod(period LeaderboardPeriod, asOf Instant) PreparedClose
        +publish(prepared PreparedClose) CloseReceipt
      }
      class LeaderboardServiceImpl {
        +prepareEndedPeriod(period LeaderboardPeriod, asOf Instant) PreparedClose
        +publish(prepared PreparedClose) CloseReceipt
      }
      class LeaderboardPeriodLock {
        +acquire(period LeaderboardPeriod) void
      }
      class RewardPeriodPolicy {
        +previousPeriod(period LeaderboardPeriod, asOf Instant) PeriodWindow
      }
      class RewardCohortQueryService {
        +periodCandidates(window PeriodWindow, cursor UserCursor, limit int) PeriodCandidateBatch
      }
    }
    namespace OwnerPorts {
      class PostRankingQueryService {
        +periodPointPage(window PeriodWindow, cursor UserCursor, limit int) AuthorPointBatch
      }
      class UserLeaderboardQueryService {
        +presentCandidates(userIds List~Long~, asOf Instant) CandidateIdentityMap
      }
      class RewardNotificationService {
        +prepareWeekly(closeKey CloseKey, awards AwardBatch) DeliveryPlan
        +dispatchAfterCommit(plan DeliveryPlan) void
      }
    }
    namespace Repository {
      class LeaderboardRepository {
        +findForUpdate(period LeaderboardPeriod) Optional~Leaderboard~
        +save(board Leaderboard) Leaderboard
      }
      class LeaderboardEntryRepository {
        +deleteForBoard(boardId Long) int
        +insertBatch(rows List~LeaderboardEntryRow~) int
        +rankEntries(boardId Long) int
        +winnerPage(boardId Long, cursor WinnerCursor, limit int) WinnerBatch
      }
      class EarnedTitleRepository {
        +insertIfAbsent(week Instant, userId Long) Optional~AwardRef~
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
        +publish(periodStart Instant, computedAt Instant, version long) void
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
      class LeaderboardEntryRow {
        +periodPoints int
        +rank int
        +gradeLevel GradeLevel nullable
        +boardId Long
        +userId Long
        +sortUsernameSnapshot String proposed
        +LeaderboardEntryRow(points int, rank int, grade GradeLevel, boardId Long, userId Long, sortUsername String)
      }
      class PeriodWindow {
        +start Instant
        +end Instant
        +period LeaderboardPeriod
      }
      class PreparedClose {
        +changed boolean
        +closeKey CloseKey
        +snapshotVersion long
        +awards AwardCursor
        +deliveryPlan DeliveryPlan
        +receipt CloseReceipt
      }
      class CloseReceipt {
        +period LeaderboardPeriod
        +periodStart Instant
        +snapshotVersion long
        +awardCount long
      }
    }
    LeaderboardJob --> LeaderboardCloseWorkflow
    LeaderboardCloseWorkflow --> ClosePeriodTransaction
    LeaderboardCloseWorkflow --> RewardNotificationService
    ClosePeriodTransaction --> LeaderboardService
    ClosePeriodTransaction --> RewardNotificationService
    LeaderboardServiceImpl ..|> LeaderboardService
    LeaderboardServiceImpl --> RewardPeriodPolicy
    LeaderboardServiceImpl --> LeaderboardPeriodLock
    LeaderboardServiceImpl --> RewardCohortQueryService
    RewardCohortQueryService --> PostRankingQueryService
    RewardCohortQueryService --> UserLeaderboardQueryService
    LeaderboardServiceImpl --> LeaderboardRepository
    LeaderboardServiceImpl --> LeaderboardEntryRepository
    LeaderboardServiceImpl --> EarnedTitleRepository
    Leaderboard "1" <-- "0..*" LeaderboardEntry
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

Không HTTP chốt tay. Hourly workflow gọi public proxied ClosePeriodTransaction.apply để mở tx; không self-invocation @Transactional giả. apply gọi Statistics chuẩn bị entries/awards, Notification persistence và Statistics.publish trong cùng transaction. Method trả ra workflow sau proxy commit; workflow dispatch sau commit.

previousPeriod tính end=startOfCurrentPeriod(asOf),start=previous calendar boundary. Board đã expectedStart thì no-op; thiếu nhiều kỳ do downtime chỉ chốt kỳ liền trước theo ARCH, không auto backfill tất cả. Normal path không muộn hơn60 phút; gián đoạn/downtime giữ GAP006, không hứa cron bảo đảm deadline khi process chết.

RewardCohortQueryService là adapter tại Statistics, không Post/User SQL chung. Post owner periodPointPage trả positive points theo effective upvotes upvotedAt trong[start,end) và content accounting. User owner batch filter current eligible states và snapshot grade/username. Late withdraw/debit/restore/status giữa cutoff và batch còn GAP002; history storage không tự chốt semantics.

Own entries bulk path như all-time, global SQL RANK trước award. WEEK rank<=3 vàpositive trao mọi tie; có thể>3/<3/0 người. EarnedTitle constructor source(week,user)2args; chọn native insertIfAbsent RETURNINGid để tránh hydrate unbounded inverse User history. Unique(user_id,week) proposed, return chỉ new AwardRef. Entity path alternative dùng constructor2args, không chạy cả native và entity insert.

Entries+metadata+EarnedTitle+Notification DB atomic choWEEK. MONTH không award/notify. Current WEEK.periodStart xác định title hiện hành trên profile; earned history được giữ nhưng không expose số lần/danh sách tuần. Old leaderboard entries thay, không lưu nhiều kỳ.

## 6. Thực thi, mutation, transaction, failure và trade-off

RewardPeriodPolicy dùng Common BusinessTime với fixed asOf/zoneVN. Stable period lock trước cả missing-row lookup. Candidate/winner streams theo batch, không ôm toàn bộ dataset/tie group vào RAM; repeatable snapshot cho các reads trong cùng tx.

Notification chỉ workflow gọi, domain LeaderboardService không import Notification tầng ngang. prepareWeekly nhận new AwardRefs và closeKey, persist Bell rows trong tx. DeliveryPlan tham chiếu persisted awards/notifications để stream sau commit, không giữ mọi recipient payload trong memory.

Publish metadata sau all required persistence. Failure trước commit rollback snapshot/awards/notices; retry đã commit sameperiod no-op, không duplicate awards/notice. Crash sau commit trước SSE vẫn có Bell DB, delivery best-effort/refetch, không exactly-once SSE claim.

Một transaction dễ giữ atomicity nhưng lockduration tăng khi entries/tie lớn. Staged snapshot/pointer giảm lock nhưng thêm schema và retention policy cần ADR review. Không lựa chọn cutoff business đang mở bằng thuật toán ledger tùy ý.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant LeaderboardJob as LeaderboardJob
    participant LeaderboardCloseWorkflow as LeaderboardCloseWorkflow
    participant ClosePeriodTransaction as ClosePeriodTransaction
    participant LeaderboardService as LeaderboardService
    participant RewardNotificationService as RewardNotificationService
    LeaderboardJob->>LeaderboardCloseWorkflow: close(period,asOf)
    LeaderboardCloseWorkflow->>ClosePeriodTransaction: apply(period,asOf)
    ClosePeriodTransaction->>LeaderboardService: prepareEndedPeriod(period,asOf)
    LeaderboardService-->>ClosePeriodTransaction: PreparedClose
    opt WEEK and changed with new awards
    ClosePeriodTransaction->>RewardNotificationService: prepareWeekly(closeKey,awards)
    RewardNotificationService-->>ClosePeriodTransaction: DeliveryPlan
    end
    ClosePeriodTransaction->>LeaderboardService: publish(prepared)
    LeaderboardService-->>ClosePeriodTransaction: CloseReceipt
    ClosePeriodTransaction-->>LeaderboardCloseWorkflow: committed PreparedClose
    LeaderboardCloseWorkflow->>RewardNotificationService: dispatchAfterCommit(plan)
    LeaderboardCloseWorkflow-->>LeaderboardJob: CloseReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Job gọi WEEK/MONTH sau boundary, không do user đọc tab và không phụ thuộc cờ Gamification.

2. Gọi bean transaction qua proxy thật; mở tx trước Statistics/Notification required writes, không tự gọi method cùng instance để giả @Transactional.

3. Statistics khóa period, kiểm expectedStart, tính entries/rank và insert new weekly titles như sequence dữ liệu phía dưới.

4. Internal prepared result chưa commit. Sameperiod đã closed là changed=false, không notification mới.

5. Workflow transaction, không domain Statistics, yêu cầu owner Notification persist in-app records từ new award refs theo batch.

6. Plan tham chiếu dữ liệu bền/closeKey, không gửi SSE/SMTP trong lock.

7. Chỉ advance board metadata sau entries/rank/awards và required notices đủ; MONTH không có notices.

8. Service result vẫn trong tx; proxy commit còn có thể fail và phải rollback whole close.

9. Chỉ sau commit proxy mới trả về workflow. Failure không trả receipt success hoặc tiến periodStart.

10. Sau commit stream persisted new awards/Notification IDs để SSE best-effort; no new awards/no monthly notices thì không dispatch.

11. Final job result sau commit, không half-award hoặc bảng partial.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant ClosePeriodTransaction as ClosePeriodTransaction
    participant LeaderboardService as LeaderboardService
    participant RewardPeriodPolicy as RewardPeriodPolicy
    participant LeaderboardPeriodLock as LeaderboardPeriodLock
    participant LeaderboardRepository as LeaderboardRepository
    participant RewardCohortQueryService as RewardCohortQueryService
    participant LeaderboardEntryRepository as LeaderboardEntryRepository
    participant EarnedTitleRepository as EarnedTitleRepository
    participant Leaderboard as Leaderboard
    participant LeaderboardEntryRow as LeaderboardEntryRow
    ClosePeriodTransaction->>LeaderboardService: prepareEndedPeriod(period,asOf)
    LeaderboardService->>RewardPeriodPolicy: previousPeriod(period,asOf)
    RewardPeriodPolicy-->>LeaderboardService: PeriodWindow
    LeaderboardService->>LeaderboardPeriodLock: acquire(period)
    LeaderboardService->>LeaderboardRepository: findForUpdate(period)
    LeaderboardRepository-->>LeaderboardService: Optional Leaderboard
    opt board missing under stable period lock
    LeaderboardService->>Leaderboard: Leaderboard(period,null,asOf)
    LeaderboardService->>LeaderboardRepository: save(board)
    LeaderboardRepository-->>LeaderboardService: Leaderboard with generated ID
    end
    opt not yet closed expected period
    LeaderboardService->>LeaderboardEntryRepository: deleteForBoard(boardId)
    loop candidate batches
    LeaderboardService->>RewardCohortQueryService: periodCandidates(window,cursor,limit)
    RewardCohortQueryService-->>LeaderboardService: PeriodCandidateBatch
    LeaderboardService->>LeaderboardEntryRow: LeaderboardEntryRow(points,rank,grade,boardId,userId,sortUsername)
    LeaderboardService->>LeaderboardEntryRepository: insertBatch(rows)
    end
    LeaderboardService->>LeaderboardEntryRepository: rankEntries(boardId)
    opt WEEK only
    loop all winner pages until cursor exhausted
    LeaderboardService->>LeaderboardEntryRepository: winnerPage(boardId,cursor,limit)
    LeaderboardEntryRepository-->>LeaderboardService: WinnerBatch
    loop each winner
    LeaderboardService->>EarnedTitleRepository: insertIfAbsent(week,userId)
    EarnedTitleRepository-->>LeaderboardService: Optional AwardRef
    end
    end
    end
    end
    LeaderboardService-->>ClosePeriodTransaction: PreparedClose
    ClosePeriodTransaction->>LeaderboardService: publish(prepared)
    opt prepared changed
    LeaderboardService->>Leaderboard: publish(periodStart,computedAt,version)
    LeaderboardService->>LeaderboardRepository: save(board)
    LeaderboardRepository-->>LeaderboardService: Leaderboard
    end
```

[![Sequence — close-data-sequence](diagrams/close-data-sequence.svg)](diagrams/close-data-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Entry trong tx snapshot nhất quán; không tự mở tx tách khỏi Notification bắt buộc.

2. Lấy đầu/cuối kỳ liền trước bằng lịch VN.

3. Range[start,end) và period đúng, không dùng current all-time tổng làm điểm tuần.

4. Stable lock bảo vệ cả first-close absent row.

5. Own board metadata kiểm periodStart==expectedStart để no-op; existing hydrate implicit.

6. Nếu missing mới constructor3args theo source; không constructor lại row cũ.

7. Chỉ new board mới dùng constructor3args source, periodStart null là trạng thái chưa published trong transaction; existing board hydrate không constructor lại.

8. Persist new board sớm để nhận generated ID cho child FK; metadata/entries vẫn chưa commit, failure cả batch rollback new row.

9. ID dùng cho native child inserts. Không publish success hoặc xem metadata này như đã chốt trước các required writes.

10. Old rows chỉ bị thay trong transaction chưa commit, reader vẫn thấy last committed board.

11. Statistics adapter gọi owner ports, trả scalar positive eligible cohort theo policy đã chốt cho nhánh hiện hành.

12. Grade/username snapshot và points có range nguồn; không all User/Post graphs.

13. Dựng DTO6args cho native own inserts, grade/username đã qua owner snapshot và board ID đã được cấp. Không bịa JPA entity constructor được gọi trong bulk path.

14. Dựng LeaderboardEntryRow DTO/native inserts như all-time flow, không public staging rank0.

15. Global RANK pointDESC; ties cùnghạng vànhảysố. Grade filter không được dùng để tạo thêm winners.

16. Stream mọi positive global rank<=3, không LIMIT3rows cắt mất ties.

17. Batch hữu hạn, lặp đến hết winners, có thể nhiều hơn3 người.

18. Own native INSERT ON CONFLICT(user,week) DO NOTHING RETURNINGid proposed; cùng user có thể award ở tuần khác.

19. Chỉ new rows vào prepared award cursor, existing không phát notice lại.

20. Transaction workflow còn chuẩn bị Notification rồi gọi publish trước commit; chưa trả public success.

21. Gọi sau required Notification persistence của sequence chính.

22. Advance expectedStart/version khi toàn bộ dữ liệu close đã hợp lệ.

23. Own metadata và entries/awards/notices cùng outer tx, failure rollback tất cả.

24. Save không là commit, final receipt chỉ khi proxy outer tx hoàn tất.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant RewardCohortQueryService as RewardCohortQueryService
    participant PostRankingQueryService as PostRankingQueryService
    participant UserLeaderboardQueryService as UserLeaderboardQueryService
    RewardCohortQueryService->>PostRankingQueryService: periodPointPage(window,cursor,limit)
    PostRankingQueryService-->>RewardCohortQueryService: AuthorPointBatch
    RewardCohortQueryService->>UserLeaderboardQueryService: presentCandidates(userIds,asOf)
    UserLeaderboardQueryService-->>RewardCohortQueryService: CandidateIdentityMap
```

[![Sequence — period-cohort-sequence](diagrams/period-cohort-sequence.svg)](diagrams/period-cohort-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Adapter Statistics yêu cầu Post owner local aggregate upvotes theo period, effective state và content accounting; không join User table.

2. Positive author points theo stable authorId keyset, giữ upvotes của giver đã xóa; late-cutoff combinations còn GAP002.

3. User owner trả current eligibility/grade/username theo cùng tx snapshot và mốc nguồn, không Post gọi User SQL.

4. Adapter bỏ cohort không đủ điều kiện trước global rank ở Statistics; không trừ/đổi tổng points của những người bị loại.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

## 9. Automation và FR/BR

### AUT-M12-005


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-005 | Lần tính định kỳ đầu tiên sau khi tuần hoặc tháng kết thúc kể từ lần tính trước. | Xác định khoảng lịch UTC+7: tuần[00:00 thứ Hai,00:00 thứ Hai sau), tháng[00:00 ngày 1,00:00 ngày 1 sau). Có số liệu đúng mốc đầu/cuối, không lấy bảng đang hiển thị làm kết quả cuối. | Tính điểm chu kỳ từ upvote có timestamp trong khoảng và trạng thái đúng mốc chốt; xét điều kiện xếp hạng tại lúc tính/chốt theo BR-M12-20/23, dùng UC008. Lưu bảng cuối tuần/tháng thay bảng cùng loại trước. Chốt tuần: trao mọi người điểm>0 và hạng 1–3, gồm mọi người hòa hạng 3; <3 người đủ điều kiện chỉ trao họ, không ai thì không trao. Ghi mỗi người/tuần một lần đạt riêng; người đạt tuần trước vẫn nhận tuần mới nếu đủ. | Tuần/tháng vừa chốt hiện đến chốt sau của cùng loại. Tuần chốt và trao không muộn hơn60 phút sau kết thúc; AUT006 báo danh hiệu. Tháng chỉ chốt, không danh hiệu hoặc thông báo. Hồ sơ/dấu bảng tuần chỉ danh hiệu tuần vừa chốt, kết thúc khi lần chốt tuần sau thay. | Không xem/lưu bảng cũ hơn, nhưng bản ghi từng lần đạt danh hiệu vẫn giữ và không công bố lịch sử/số lần. Người HEAVY/BANNED tại lúc chốt không chiếm suất; DEACTIVATED/DELETED cũng không thuộc tập xếp hạng theo quy tắc chung. Không trao theo hạng lọc Lớp/Khối. Điểm do upvote sau mốc kết thúc không vào chu kỳ vừa kết thúc, kể cả batch chạy muộn. Phân biệt số liệu đúng mốc với thời điểm thực chạy/status/Lớp-Khối ở NOTE-M12-02; không tự thiết kế lưu lịch sử hoặc backfill kỹ thuật. Cờ tắt vẫn chốt/trao/báo. | FR-M12-05, FR-M12-04.03, FR-M12-04.15, FR-M12-04.16, FR-M12-04.17, BR-M12-14, BR-M12-15, BR-M12-16, BR-M12-18, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-23, BR-M12-24, BR-M12-25, BR-M12-28 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-05.01 | Khi lần tính định kỳ thấy một tuần hoặc một tháng đã kết thúc từ lần tính trước, hệ thống phải tính bảng cuối cùng của chu kỳ đó bằng số liệu đúng mốc đầu, cuối chu kỳ, không dùng kết quả đang hiển thị (BR-M12-23, BR-M12-25). |
| FR-M12-05.02 | Khi chốt một tuần, hệ thống phải trao danh hiệu "Ngôi sao tuần" cho mọi người có điểm tuần lớn hơn 0 và thứ hạng từ 1 đến 3 trong bảng cuối cùng của tuần, kể cả mọi người đồng hạng ở hạng 3 (BR-M12-23). |
| FR-M12-05.03 | Hệ thống phải ghi mỗi lần trao danh hiệu thành một bản ghi riêng gồm người nhận và tuần đạt (BR-M12-24). |
| FR-M12-05.04 | Nếu người dùng đã đạt danh hiệu ở tuần trước, hệ thống phải vẫn trao danh hiệu ở tuần mới mà người đó đạt (BR-M12-24). |
| FR-M12-05.05 | Hệ thống phải không trao danh hiệu cho chu kỳ tháng và chu kỳ toàn thời gian (BR-M12-24). |
| FR-M12-05.06 | Hệ thống phải chốt tuần và trao danh hiệu không muộn hơn 60 phút sau khi tuần kết thúc (BR-M12-25). |
| FR-M12-05.08 | Khi chốt một tuần hoặc một tháng, hệ thống phải hiển thị bảng cuối cùng đó ở tab Tuần hoặc Tháng cho tới lần chốt sau của cùng loại chu kỳ (BR-M12-22). |
| FR-M12-05.09 | Nếu số người có điểm tuần lớn hơn 0 ít hơn 3, hệ thống phải chỉ trao danh hiệu cho những người đó, và không trao cho ai khi tuần không có người nào có điểm (BR-M12-23). |
| FR-M12-05.10 | Nếu người dùng đang ở mức HEAVY hoặc tài khoản đang BANNED tại lúc chốt tuần, hệ thống phải không xếp hạng và không trao danh hiệu cho người đó, và không để người đó chiếm suất trong 3 hạng đầu (BR-M12-23). |
| FR-M12-05.11 | Khi chốt một tháng, hệ thống phải chỉ chốt bảng tháng, không trao gì và không gửi thông báo (BR-M12-24). |
| BR-M12-23 | Khi một tuần kết thúc, bảng của tuần đó được chốt bằng số liệu đúng mốc đầu, cuối tuần. Người có thứ hạng từ 1 đến 3 nhận danh hiệu "Ngôi sao tuần"; người đồng hạng ở hạng cắt đều nhận, nên số người nhận có thể nhiều hơn 3. Chỉ người có điểm tuần lớn hơn 0 được xét, nên tuần ít người có điểm có thể có ít hơn 3 người nhận, kể cả không ai. Người đang ở HEAVY hoặc BANNED lúc chốt không được xếp hạng, không nhận danh hiệu, không chiếm suất. |
| BR-M12-24 | Chỉ chu kỳ tuần có danh hiệu. Chốt tháng chỉ chốt bảng tháng: không trao gì, không gửi thông báo. Một người có thể đạt "Ngôi sao tuần" ở nhiều tuần; mỗi lần đạt là một bản ghi riêng, nhưng lịch sử các lần đạt không hiển thị ở đâu. Hồ sơ chỉ hiện "Ngôi sao tuần" khi người dùng đạt ở tuần vừa chốt, từ lúc chốt tới lần chốt tuần sau, không kèm số lần đạt hay danh sách tuần; tab Tuần hiện dấu cạnh tên người nhận. Chỉ huy hiệu theo mốc điểm hiện vĩnh viễn. |
| BR-M12-25 | Việc chốt tuần và trao danh hiệu chạy ở lần tính định kỳ đầu tiên sau khi tuần kết thúc, nên trễ tối đa 60 phút so với lúc tuần kết thúc; người nhận luôn đúng vì số liệu chốt theo mốc. |





| ID | Yêu cầu nguồn |
|---|---|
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
| FR-M12-05.01 | Khi lần tính định kỳ thấy một tuần hoặc một tháng đã kết thúc từ lần tính trước, hệ thống phải tính bảng cuối cùng của chu kỳ đó bằng số liệu đúng mốc đầu, cuối chu kỳ, không dùng kết quả đang hiển thị (BR-M12-23, BR-M12-25). |
| FR-M12-05.02 | Khi chốt một tuần, hệ thống phải trao danh hiệu "Ngôi sao tuần" cho mọi người có điểm tuần lớn hơn 0 và thứ hạng từ 1 đến 3 trong bảng cuối cùng của tuần, kể cả mọi người đồng hạng ở hạng 3 (BR-M12-23). |
| FR-M12-05.03 | Hệ thống phải ghi mỗi lần trao danh hiệu thành một bản ghi riêng gồm người nhận và tuần đạt (BR-M12-24). |
| FR-M12-05.04 | Nếu người dùng đã đạt danh hiệu ở tuần trước, hệ thống phải vẫn trao danh hiệu ở tuần mới mà người đó đạt (BR-M12-24). |
| FR-M12-05.05 | Hệ thống phải không trao danh hiệu cho chu kỳ tháng và chu kỳ toàn thời gian (BR-M12-24). |
| FR-M12-05.06 | Hệ thống phải chốt tuần và trao danh hiệu không muộn hơn 60 phút sau khi tuần kết thúc (BR-M12-25). |
| FR-M12-05.07 | Khi trao danh hiệu, hệ thống phải gửi sự kiện đạt danh hiệu tuần cho M07 để thông báo trong ứng dụng (BR-M12-26). |
| FR-M12-05.08 | Khi chốt một tuần hoặc một tháng, hệ thống phải hiển thị bảng cuối cùng đó ở tab Tuần hoặc Tháng cho tới lần chốt sau của cùng loại chu kỳ (BR-M12-22). |
| FR-M12-05.09 | Nếu số người có điểm tuần lớn hơn 0 ít hơn 3, hệ thống phải chỉ trao danh hiệu cho những người đó, và không trao cho ai khi tuần không có người nào có điểm (BR-M12-23). |
| FR-M12-05.10 | Nếu người dùng đang ở mức HEAVY hoặc tài khoản đang BANNED tại lúc chốt tuần, hệ thống phải không xếp hạng và không trao danh hiệu cho người đó, và không để người đó chiếm suất trong 3 hạng đầu (BR-M12-23). |
| FR-M12-05.11 | Khi chốt một tháng, hệ thống phải chỉ chốt bảng tháng, không trao gì và không gửi thông báo (BR-M12-24). |
| FR-M12-05.12 | Hệ thống phải cung cấp cho hồ sơ (M02) danh hiệu "Ngôi sao tuần" chỉ khi người dùng đạt danh hiệu ở tuần vừa chốt, từ lúc chốt tới lần chốt tuần sau, không kèm số lần đạt hay danh sách tuần đạt (BR-M12-24). |
| FR-M12-05.13 | Hệ thống phải không hiển thị lịch sử các lần đạt "Ngôi sao tuần" ở bất kỳ đâu, dù vẫn lưu bản ghi của mỗi lần đạt (BR-M12-24). |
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

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: VN Mon00:00/monthday1, event đúngend không thuộc kỳ cũ; không UTC off-by-one.
- IMP-02: 90/80/70/70/60→ranks1/2/3/3/5 và4 weekly winners; grade filtered rank1 không tự award.
- IMP-03: Ít hơn3 positive chỉ trao người đó, empty0awards; MONTH/ALL_TIME không title/notice.
- IMP-04: Failure trước commit giữ board/metadata cũ và không half-award; retry committed period không duplicate user/week notices.
- IMP-05: Chỉ latestWEEK/MONTHboards public, earned history internal/current title khớp WEEK.periodStart.
- IMP-06: Late withdrawals/debits/status giữ GAP002, không suy cutoff policy chỉ từ ledger có events.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M12-001 | NOTE-M12-01; FR-M12-04.01, FR-M12-05.01, FR-M12-05.08, BR-M12-22, BR-M12-25 | SC002/UC005: tab mặc định, trước lần tính/chốt đầu và khoảng cuối kỳ→batch chưa đủ hợp đồng hiển thị. Yêu cầu chọn rõ tab trong scenario, giữ bảng hiện hành tới chốt sau; không tự đặt bảng0/trang lỗi hoặc gán thành công cho dữ liệu chưa có. | SC-M12-002, UC-M12-005 | yes | open | - |

| GAP-SC-M12-002 | NOTE-M12-02; FR-M12-05.01, BR-M12-15, BR-M12-16, BR-M12-20, BR-M12-23, BR-M12-25 | AUT004/005: sự kiện rút/trừ/hoàn/đổi status giữa cuối kỳ và lần batch đầu chưa có đầy đủ cách xác định số liệu. Giữ upvote theo mốc khoảng, status/Lớp theo thời điểm nguồn nêu; không tự đồng nhất timestamp/chọn cơ chế lưu lịch sử. | AUT004/005 / điểm chu kỳ | yes | open | - |

| GAP-SC-M12-006 | NOTE-M12-07; FR-M12-01.03, FR-M12-01.13, BR-M12-07, BR-M12-25 | SC001/AUT: trùng/đồng thời/lỗi lưu hoặc giao thông báo, gián đoạn batch chưa có hợp đồng xử lý. Giữ một lượt/tức thời/deadline60 phút; không tự viết rollback/retry/atomicity/outbox/cron/backfill hoặc thông báo lỗi mới. | SC-M12-001 và AUT / đồng thời | yes | open | - |

- DR-POST-UPVOTE-HISTORY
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

No-op contract: khi PreparedClose.changed=false, publish trả receipt snapshot hiện hành mà không bump version/computedAt hoặc save metadata. Chỉ changed close mới ghi metadata và award notices. ClosePeriodTransaction tự commit qua proxy, LeaderboardCloseWorkflow dispatch sau khi apply đã trả thành công.
