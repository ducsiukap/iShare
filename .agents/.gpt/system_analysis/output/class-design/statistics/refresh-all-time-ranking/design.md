# Tính bảng xếp hạng toàn thời gian định kỳ — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Hourly job lấy current all-time cohort/total qua User owner, ghi entries/rank rồi publish một snapshot nguyên tử. GET không trigger calculation; job chạy khi GamificationOFF và không trao title tuần ở ALL_TIME.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| hourly trigger | in/sub | ARCH cron0 0 * * * * zoneVN; stable period lock serialize workers. |
| cohort | in | User owner keyset current eligible states và totalPoints>0, grade/username snapshot. |
| stage / rank | sub | Own entries delete/insert/rank cùng transaction, bounded batch không toàn User graph. |
| snapshot | out | Current ALL_TIME entries/computedAt/version; không badge/title/notice mới. |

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
    }
    namespace Service {
      class LeaderboardService {
        +refreshAllTime(asOf Instant) SnapshotReceipt
      }
      class LeaderboardServiceImpl {
        +refreshAllTime(asOf Instant) SnapshotReceipt
      }
      class LeaderboardPeriodLock {
        +acquire(period LeaderboardPeriod) void
      }
    }
    namespace OwnerPorts {
      class UserLeaderboardQueryService {
        +allTimeCandidates(asOf Instant, cursor UserCursor, limit int) UserCandidateBatch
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
      class SnapshotReceipt {
        +period LeaderboardPeriod
        +computedAt Instant
        +snapshotVersion long
        +entryCount long
      }
    }
    LeaderboardJob --> LeaderboardService
    LeaderboardServiceImpl ..|> LeaderboardService
    LeaderboardServiceImpl --> LeaderboardPeriodLock
    LeaderboardServiceImpl --> UserLeaderboardQueryService
    LeaderboardServiceImpl --> LeaderboardRepository
    LeaderboardServiceImpl --> LeaderboardEntryRepository
    Leaderboard "1" <-- "0..*" LeaderboardEntry
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

Không HTTP refresh/admin button. refreshAllTime(asOf) mở transaction nhất quán trước các owner candidate pages và khóa period ổn định. Period unique đã có source; row chưa tồn tại cần namespaced advisory/period-key lock trước SELECT/constructor, không SELECT FOR UPDATE rỗng rồi nhận đã serialize.

User owner query totalPoints>0, loại current HEAVY/BANNED/DEACTIVATED/DELETED trước rank, giữ LIGHT/MEDIUM và người chưagrade. Candidate theo userId keyset có userRef/id,total,grade,sortUsernameSnapshot, không email/session. Người bị loại bảng vẫn giữ và tiếp tục nhận points.

Own entries delete/insert/rank trong cùng tx: DTO LeaderboardEntryRow6args cho native insert rank tạm0, SQL RANK() OVER(ORDER BY period_points DESC), rồi publish metadata/version. Readers chỉ thấy old hoặc new committed board, không rank0/staging. LeaderboardEntry constructor source5args có trong class nhưng native path không gọi constructor/hydrate User.inverse collection giả.

Existing Leaderboard ORM hydrate; missing board mới constructor Leaderboard(ALL_TIME,null,asOf)3args. snapshotVersion/sortUsernameSnapshot là schema delta, không giữ lịch sử nhiều ALL_TIME boards. Cursor version cũ409 khi board thay; chỉ earned-title history được giữ nội bộ theo yêu cầu riêng.

## 6. Thực thi, mutation, transaction, failure và trade-off

Job chụp asOf một lần, dùng read consistency cho owner pages nhưng không FOR UPDATE toàn User cohort. Period lock ngăn workers overwrite; candidate batch500 là kỹ thuật đề xuất, không cap tổng người tham gia. Không giữ tất cả entities trong RAM.

Publish chỉ sau các batches/rank hoàn tất. DB failure rollback deletion/rows/metadata về last board, không advance computedAt giả. Final receipt sau transaction proxy commit. ALL_TIME, WEEK và MONTH transactions riêng để không giả atomicity toàn bộ hourly run hoặc để lỗi một nhánh tạo half-commit nhánh khác.

Single publish transaction dễ đúng modular monolith nhưng board lock có thể dài ở dữ liệu lớn. Staged generation/swap giảm lock nhưng thêm schema/pointer/cleanup và retention semantics cần ADR. Chưa benchmark/PostgreSQL acceptance thì không tuyên bố đã scale hay loại hết FK deadlocks. Không Notification hoặc title ở ALL_TIME.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant LeaderboardJob as LeaderboardJob
    participant LeaderboardService as LeaderboardService
    participant LeaderboardPeriodLock as LeaderboardPeriodLock
    participant LeaderboardRepository as LeaderboardRepository
    participant UserLeaderboardQueryService as UserLeaderboardQueryService
    participant LeaderboardEntryRepository as LeaderboardEntryRepository
    participant LeaderboardEntryRow as LeaderboardEntryRow
    participant Leaderboard as Leaderboard
    LeaderboardJob->>LeaderboardService: refreshAllTime(asOf)
    LeaderboardService->>LeaderboardPeriodLock: acquire(ALL_TIME)
    LeaderboardService->>LeaderboardRepository: findForUpdate(ALL_TIME)
    LeaderboardRepository-->>LeaderboardService: Optional Leaderboard
    opt board missing under stable period lock
    LeaderboardService->>Leaderboard: Leaderboard(period,null,asOf)
    LeaderboardService->>LeaderboardRepository: save(board)
    LeaderboardRepository-->>LeaderboardService: Leaderboard with generated ID
    end
    LeaderboardService->>LeaderboardEntryRepository: deleteForBoard(boardId)
    loop keyset candidate batches
    LeaderboardService->>UserLeaderboardQueryService: allTimeCandidates(asOf,cursor,limit)
    UserLeaderboardQueryService-->>LeaderboardService: UserCandidateBatch
    LeaderboardService->>LeaderboardEntryRow: LeaderboardEntryRow(points,rank,grade,boardId,userId,sortUsername)
    LeaderboardService->>LeaderboardEntryRepository: insertBatch(rows)
    end
    LeaderboardService->>LeaderboardEntryRepository: rankEntries(boardId)
    LeaderboardService->>Leaderboard: publish(periodStart,computedAt,version)
    LeaderboardService->>LeaderboardRepository: save(board)
    LeaderboardRepository-->>LeaderboardService: Leaderboard
    LeaderboardService-->>LeaderboardJob: SnapshotReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Hourly job chạy dù cờOFF; GET leaderboard không gọi đây. asOf cố định cho lượt compute.

2. Transaction-scoped stable key bảo vệ cùng period kể cả chưa row và nhiều replicas.

3. Own repository lấy/khóa board hiện hành, không User write lock.

4. Existing entity hydrate implicit; missing mới dựng constructor3args theo mục5.

5. Chỉ new board mới dùng constructor3args source, periodStart null là trạng thái chưa published trong transaction; existing board hydrate không constructor lại.

6. Persist new board sớm để nhận generated ID cho child FK; metadata/entries vẫn chưa commit, failure cả batch rollback new row.

7. ID dùng cho native child inserts. Không publish success hoặc xem metadata này như đã chốt trước các required writes.

8. Delete trong transaction chưa commit, các reader MVCC vẫn thấy last committed snapshot.

9. User owner aggregate/query local current totals/eligibility trong cùng snapshot; không foreign SQL từ Statistics.

10. Batch scalar/ref hữu hạn, grade và username chụp tại calculation; không cả User graph.

11. Dựng6args DTO cho own bulk insert, rank0 chỉ staging trong tx.

12. Own SQL batch lưu entries, không entity helper tải ngược toàn lịch sử User.

13. SQL RANK theo điểmDESC, equal points cùng rank và người sau nhảy số, không DENSE_RANK.

14. Gán periodStart=null,computedAt/version sau khi all batches/rank hợp lệ.

15. Metadata/entries trong cùng transaction; DB failure rollback về board trước.

16. Save không là commit acknowledgement.

17. Commit thành công mới final receipt, không awards/Notification hoặc board nửa chừng.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

## 9. Automation và FR/BR

### AUT-M12-004


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-004 | Mỗi60 phút, cùng lượt định kỳ kiểm chu kỳ tuần/tháng đã kết thúc. | Có tổng điểm hiện hành, mức cảnh cáo, trạng thái tài khoản và Lớp/Khối để xét tại lúc tính. | Lấy điểm toàn thời gian=tổng điểm; chỉ xét >0, không HEAVY/BANNED/DEACTIVATED/DELETED tại lúc tính, LIGHT/MEDIUM không loại. Dùng UC008 xếp hạng/đồng hạng/username A→Z; ghi Lớp/Khối tại lần tính và thay kết quả toàn thời gian hiện hành. | Tab Toàn thời gian dùng lần tính gần nhất. Người hết điều kiện bị loại trở lại từ lần tính kế; DELETED bị loại từ lần tính kế. Vẫn tiếp tục tích điểm cho người đang bị loại. | Không dùng độ mới bảng làm độ trễ điểm cá nhân; tổng đổi tức thời. Không bảng năm/nhóm/giáo viên, không sửa bảng đã chốt khi upvote rút/trừ điểm, cờ tắt vẫn tính. AUT005 chạy khi phát hiện tuần/tháng đã kết thúc, không tạo actor scheduler. | FR-M12-04, BR-M12-14, BR-M12-15, BR-M12-17, BR-M12-18, BR-M12-19, BR-M12-20, BR-M12-21, BR-M12-22, BR-M12-28 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-04.01 | Hệ thống phải tính lại bảng toàn thời gian mỗi 60 phút (BR-M12-19). |
| FR-M12-04.07 | Trong khi người dùng ở mức cảnh cáo HEAVY, hệ thống phải loại người đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.08 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải loại tài khoản đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.09 | Hệ thống phải không loại người dùng ở mức cảnh cáo LIGHT hoặc MEDIUM khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.17 | Trong khi tài khoản ở trạng thái DEACTIVATED, hệ thống phải loại tài khoản đó khỏi bảng xếp hạng (BR-M12-20). |
| FR-M12-04.19 | Hệ thống phải tiếp tục tính điểm cho người đang bị loại khỏi bảng xếp hạng, để khi trở lại người đó có đủ điểm trong chu kỳ (BR-M12-20). |
| BR-M12-19 | Bảng toàn thời gian được tính lại mỗi 60 phút và tab Toàn thời gian hiện kết quả của lần tính gần nhất. Bảng tuần, tháng được tính một lần khi chốt (BR-M12-23, BR-M12-25). Điểm của từng người cập nhật tức thời. |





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

- IMP-01: Current total>0 và eligible trướcRANK, LIGHT/MEDIUM vẫn vào; excluded user vẫn nhận points.
- IMP-02: 100/90/90/80→ranks1/2/2/4, không dùng upvote tuần làm all-time.
- IMP-03: Hai workers/first-board race không haiALL_TIME rows, fail insert/rank giữ computedAt/entries cũ.
- IMP-04: CờOFF job vẫn chạy, bounded pages; read cursor version cũ409 sau publish.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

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
