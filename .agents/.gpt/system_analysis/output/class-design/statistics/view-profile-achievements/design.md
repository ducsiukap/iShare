# Xem điểm và thành tích trên hồ sơ — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Người xem mở Profile đã được User owner cho phép và đọc tổng điểm hiện hành, huy hiệu đã đạt và danh hiệu tuần hiện tại. Tích hợp ProfilePage TV1, không một trang thành tích mới hoặc một lần tính/trao thưởng khi đọc.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| username / profile context | in | Username route/current User identity qua owner; target BANNED vẫn có thể public theo M02. |
| points / badges | out | RewardView totalPoints tức thời, badges{name,achievedAt} đã đạt; không threshold/unearned/progress. |
| weeklyStar | out | Boolean matching EarnedTitle tuần vừa chốt của WEEK board; không số lần hoặc danh sách tuần. |
| refresh / privacy | sub | Profile load/refetch dùng RewardView. GamificationOFF vẫn hiển thị, target DEACTIVATED/DELETED bị User Profile chặn404. |

## 3. Class và sequence client

Component nhúng ProfilePage hiện có /u/:username, không route riêng. Chỉ hiển thị điểm/badge đã đạt/ngày/dấu tuần, không progress/threshold/history; label ban do Profile identity component.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ProfileRewardsPanel {
        -username string
        -view RewardView nullable
        -pending boolean
        -error ApiError nullable
        -generation number
        -viewerEpoch number
        +loadRewards(input QueryInput) Promise~void~
      }
    }
    namespace API {
      class StatisticsApi {
        +loadRewards(input QueryInput) Promise~RewardView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace Models {
      class RewardView {
        +totalPoints number
        +badges List~EarnedBadgeView~
        +weeklyStar boolean
      }
      class EarnedBadgeView {
        +name string
        +achievedAt string
      }
    }
    ProfileRewardsPanel --> StatisticsApi
    StatisticsApi --> SharedApi
    ProfileRewardsPanel --> RewardView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem
    participant ProfileRewardsPanel as ProfileRewardsPanel
    participant StatisticsApi as StatisticsApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>ProfileRewardsPanel: loadRewards(input)
    ProfileRewardsPanel->>StatisticsApi: loadRewards(input)
    StatisticsApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: GET /api/v1/users/{username}/rewards
    alt valid result
    Server-->>SharedApi: 200 RewardView
    SharedApi-->>StatisticsApi: RewardView
    StatisticsApi-->>ProfileRewardsPanel: RewardView
    else denied or unavailable
    Server-->>SharedApi: numeric ApiError
    SharedApi-->>StatisticsApi: ApiError
    StatisticsApi-->>ProfileRewardsPanel: failed outcome
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người xem mở boundary hoặc chủ động đổi lựa chọn. Component nhúng ProfilePage hiện có /u/:username, không route riêng. Chỉ hiển thị điểm/badge đã đạt/ngày/dấu tuần, không progress/threshold/history; label ban do Profile identity component.

2. Page chụp filter/cursor, generation và viewerEpoch, bật pending, không coi quyền frontend là authorization server.

3. Feature API dựng GET /api/v1/users/{username}/rewards; credential do shared auth cấp, không gửi actorRole để tự nhận quyền.

4. Một Server tại HTTP boundary. Backend kiểm current access, query và thời gian theo hợp đồng luồng.

5. Response là safe projection/DTO, không entity graph. Dashboard phải hoàn tất các owner reads hợp lệ; leaderboard phải cùng committed snapshot.

6. Shared apiFetch unwrap numeric envelope, không để feature unwrap lần hai.

7. Chỉ apply khi target/filter/generation/epoch còn khớp. Update rows/charts bằng DTO có kiểu, không ghép các snapshot khác nhau.

8. 400 invalid query/cursor;401 session;403/404 quyền/visibility;409 snapshot đổi;503 flag/lỗi kỹ thuật chỉ khi contract tương ứng cho phép. Không mọi endpoint đều có mọi status.

9. Giữ code số, data.errors/data.reason nếu có, không suy lỗi bằng message hoặc thay data thiếu bằng 0.

10. Clear private DTO khi mất quyền; lỗi query không giả success. Leaderboard flagOFF khi load-more giữ các dòng đã tải theo handoff, chặn request mới, không tự replay.

<!-- sequence-steps:authored:end -->

### UI handoff đã đọc

- [SCR-M02-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Phạm Ngọc Lan”, “Nhắn tin”, “Bài viết”, “Giải phương trình bậc hai”.
- [SCR-M02-01--banned-following--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned-following--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Phạm Ngọc Lan”, “Đang theo dõi”, “Nhắn tin”, “Bài viết”.
- [SCR-M02-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop--dark.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Phạm Ngọc Lan”, “Theo dõi”, “Nhắn tin”, “Bài viết”.
- [SCR-M02-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Phạm Ngọc Lan”, “Theo dõi”, “Nhắn tin”, “Bài viết”.
- [SCR-M02-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--empty--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Đỗ Dũng”, “Theo dõi”, “Nhắn tin”, “Bài viết”.
- [SCR-M02-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--guest--desktop.dc.html): “Tìm kiếm”, “Đăng nhập”, “Đăng ký”, “Phạm Ngọc Lan”, “Theo dõi”, “Bài viết”, “Giải phương trình bậc hai”, “Đề luyện tập hàm số bậc nhất, bậc hai (có đáp án chi tiết)”, “Cách mình nhớ bảng giá trị lượng giác các góc đặc biệt”.
- [SCR-M02-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--loading--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Hồ sơ người dùng”.
- [SCR-M02-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--long--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “TN”, “Nguyễn Thị Phương Thảo Nguyên”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”.
- [SCR-M02-01--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--mod--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “M”, “Phạm Ngọc Lan”, “Gỡ ban”, “Nhắn tin”, “Bài viết”, “Giải phương trình bậc hai”, “Đề luyện tập hàm số bậc nhất, bậc hai (có đáp án chi tiết)”.
- [SCR-M02-01--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--not-found--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Người dùng không tồn tại”, “Về trang chủ”.
- [SCR-M02-01--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Phạm Ngọc Lan”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”.
- [SCR-M02-01--owner-bookmark-empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-bookmark-empty--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Phạm Ngọc Lan”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”.
- [SCR-M02-01--owner-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “Phạm Ngọc Lan”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”.
- [SCR-M02-01--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--visitor--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Phạm Ngọc Lan”, “Đang theo dõi”, “Nhắn tin”, “Bài viết”.

## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class UserRewardController {
        +get(principal Principal, username String) RewardView
      }
    }
    namespace Service {
      class UserRewardService {
        +rewards(viewer ViewerContext, username String) RewardView
        +batch(contexts List~RewardReadContext~) RewardMap
      }
      class UserRewardServiceImpl {
        +rewards(viewer ViewerContext, username String) RewardView
        +batch(contexts List~RewardReadContext~) RewardMap
      }
    }
    namespace OwnerPorts {
      class UserPublicQueryService {
        +rewardContext(viewer ViewerContext, username String) RewardReadContext
      }
    }
    namespace Repository {
      class EarnedBadgeRepository {
        +findViewsByUser(userId Long) List~EarnedBadgeView~
      }
      class LeaderboardRepository {
        +findByPeriod(period LeaderboardPeriod) Optional~Leaderboard~
      }
      class EarnedTitleRepository {
        +existsByUserAndWeek(userId Long, week Instant) boolean
      }
    }
    namespace Entities {
      class Badge {
        -Long id
        -String name
        -int threshold
        -List~Notification~ notificationsByBadge
        -List~EarnedBadge~ earnedBadgesByBadge
        +Badge(String name, int threshold)
      }
      class EarnedBadge {
        -Long id
        -Instant achievedAt
        -User user
        -Badge badge
        +EarnedBadge(Instant achievedAt, User user, Badge badge)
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
      class RewardReadContext {
        +userId Long
        +totalPoints int
        +status AccountStatus
        +profileAllowed boolean
      }
      class RewardView {
        +totalPoints int
        +badges List~EarnedBadgeView~
        +weeklyStar boolean
      }
      class EarnedBadgeView {
        +name String
        +achievedAt Instant
      }
    }
    UserRewardController --> UserRewardService
    UserRewardServiceImpl ..|> UserRewardService
    UserRewardServiceImpl --> UserPublicQueryService
    UserRewardServiceImpl --> EarnedBadgeRepository
    UserRewardServiceImpl --> LeaderboardRepository
    UserRewardServiceImpl --> EarnedTitleRepository
    Badge "1" <-- "0..*" EarnedBadge
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

GET `/api/v1/users/{username}/rewards`200 RewardView; not-public/missing404 theo User owner. GamificationOFF không chặn endpoint. User Profile full endpoint có thể dùng workflow batch RewardView nội bộ sau visibility, không UserService tầng2 import Statistics tầng7 tạo vòng phụ thuộc.

totalPoints lấy current User owner scalar, không SUM lịch sử badge hoặc leaderboard periodPoints. EarnedBadge query join Badge trong cùng Statistics owner, chỉ projection name/achievedAt; threshold không serialize. EarnedTitle query chỉ exists(user, currentWEEK.periodStart), không weekly history/count. Missing WEEK board không tự trao title; technical no-current-title phải phân biệt metadata/gap thời điểm trước chốt.

BANNED target giữ badge/points và nhãn ban do User identity mapper; DEACTIVATED/DELETED profile route404, không expose badge qua direct rewards bypass. Internal historical presentation không hiển thị badge của DELETED. Badge đạt rồi giảm điểm vẫn giữ; ngày đạt lần đầu không bị query/refetch thay đổi.

## 6. Thực thi, mutation, transaction, failure và trade-off

Read-only request, User gate trước subsidiary queries để không leak target tồn tại. Không dùng total=0 nếu User/Reward port lỗi; missing earned rows thật mới là danh sách rỗng. Profile fetch sau point commit thấy total mới qua same DB owner read, không đợi hourly leaderboard.

Reward block component nhận username/authorized profile context, generation/epoch; đổi route/account clear DTO. Không thêm badge progress bar, earned-week history hoặc nút refresh awards. Shared BANNED label thuộc identity component, không phục hồi danh tính ẩn danh để hiện nhãn.

Owner batch API giảm N+1 cho Profile/list caller nhưng phải giới hạn IDs đã authorize. Join foreign User SQL nhanh hơn nhưng phá module; Stats chỉ query own reward tables và dùng User port.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant UserRewardController as UserRewardController
    participant UserRewardService as UserRewardService
    participant UserPublicQueryService as UserPublicQueryService
    participant EarnedBadgeRepository as EarnedBadgeRepository
    participant LeaderboardRepository as LeaderboardRepository
    participant EarnedTitleRepository as EarnedTitleRepository
    UserRewardController->>UserRewardService: rewards(viewer,username)
    UserRewardService->>UserPublicQueryService: rewardContext(viewer,username)
    UserPublicQueryService-->>UserRewardService: RewardReadContext
    UserRewardService->>EarnedBadgeRepository: findViewsByUser(userId)
    EarnedBadgeRepository-->>UserRewardService: earned badge views
    UserRewardService->>LeaderboardRepository: findByPeriod(WEEK)
    LeaderboardRepository-->>UserRewardService: current week board
    opt current week exists
    UserRewardService->>EarnedTitleRepository: existsByUserAndWeek(userId,week)
    EarnedTitleRepository-->>UserRewardService: current weeklyStar boolean
    end
    UserRewardService-->>UserRewardController: RewardView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller nhận route username/current viewer, không feature flag gate Gamification cho phần profile.

2. User owner xác minh profile visibility trước khi truy vấn earned rows và trả current total/status được phép.

3. BANNED target có thể hợp lệ; DEACTIVATED/DELETED/missing dừng404, không trả data phụ để leak.

4. Own query projection badge name/achievedAt, không trả threshold hoặc unearned catalog.

5. Date giữ ngày đạt đầu tiên, kể cả total hiện giảm dưới mốc.

6. Lấy tuần đang được công bố, không tính tuần mới hoặc đọc history public.

7. periodStart của WEEK đang hiển thị xác định danh hiệu hiện hành cho tới lần chốt sau.

8. Kiểm award đúng người và tuần hiện hành, không lấy bất kỳ title cũ nào.

9. Không expose số lần đạt hoặc các tuần khác.

10. Dựng total từ User context, badges thật và weeklyStar; không writes/notifications, error port không đổi thành0 giả.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M12-003

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở hồ sơ /u/an_11 để xem điểm và thành tích đóng góp của An. | An/@an_11 ACTIVE; total 310; Người mới nổi đạt 05/10/2026, Cây bút triển vọng đạt 01/11/2026, Cây bút tích cực đạt 09/11/2026; chưa có 600/1000. Đạt Ngôi sao tuần W, chốt 09/11 00:40→hiện tới chốt tuần sau 16/11; có bản ghi đạt tuần cũ nhưng không công bố. | M2 | FR-M02-01.01, FR-M02-01.09, FR-M02-01.16 |
| M2 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. | An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history | END:SUCCESS | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | An đã giảm điểm xuống20 nhưng giữ3 huy hiệu đã đạt trước đây | E1.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E2 | system | M2 | An không đạt danh hiệu ở tuần vừa chốt, có bản ghi cũ | E2.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E3 | system | M1 | Tài khoản ACTIVE chưa có điểm/thành tích | E3.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E4 | system | M2 | An BANNED, hồ sơ vẫn xem được theo M02 | E4.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E5 | system | M2 | An được gỡ/hết/lật ban và hiện không còn BANNED | E5.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E6 | system | M2 | Chủ hồ sơ chuyển DEACTIVATED tại lúc mở | E6.1 | FR-M02-01.11, FR-M12-03.11, FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E7 | system | M2 | Chủ hồ sơ chuyển DELETED tại lúc mở | E7.1 | FR-M02-01.11, FR-M12-03.11, FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E8 | system | M2 | Cờ Gamification Tắt nhưng M02 vẫn có quyền hiển thị hồ sơ | E8.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E9 | system | M1 | ACT-002 — Cường đọc phần thành tích công bố ở hồ sơ, kể cảcờ Tắt. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E10 | system | M1 | ACT-008 — Minh đọc phần thành tích công bố ở hồ sơ, kể cảcờ Tắt. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E11 | system | M1 | ACT-007 — Hòa đọc phần thành tích công bố ở hồ sơ, kể cảcờ Tắt. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 20 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=20; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Không hiện Ngôi sao tuần vì không đạt tuần vừa chốt, dù còn bản ghi các tuần cũ; không hiện lịch sử hoặc số lần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=không có; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-001 | Guest mở hồ sơ của An mới chưa có điểm hoặc thành tích. — An ACTIVE; tổng 0; huy hiệu=[]; không đạt Ngôi sao W; có quyền xem — E3.2 — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E3.2 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 0 ngay và tập huy hiệu đã đạt rỗng, không bịa tiến độ/mốc chưa có. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Không hiện Ngôi sao tuần vì không đạt tuần vừa chốt, dù còn bản ghi các tuần cũ; không hiện lịch sử hoặc số lần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=0; badges=[]; current Title=không có; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An BANNED. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 gắn “Tài khoản đã bị khóa” cạnh tên An, ban không tự ẩn hồ sơ. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=Tài khoản đã bị khóa; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | SYSTEM | Hệ thống theo M02 trả “người dùng không tồn tại”, không cung cấp nội dung hồ sơ/điểm/thành tích. DELETED không hiển thị huy hiệu; dữ liệu cũ không tự bị xóa chỉ vì không hiển thị. — An DEACTIVATED; không hồ sơ/huy hiệu công bố — END:REJECTED — FR-M02-01.11, FR-M12-03.11, FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | SYSTEM | Hệ thống theo M02 trả “người dùng không tồn tại”, không cung cấp nội dung hồ sơ/điểm/thành tích. DELETED không hiển thị huy hiệu; dữ liệu cũ không tự bị xóa chỉ vì không hiển thị. — An DELETED; không hồ sơ/huy hiệu công bố — END:REJECTED — FR-M02-01.11, FR-M12-03.11, FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Gamification Tắt không chặn việc cung cấp/hiển thị số liệu trên hồ sơ; không dùng UC004 mở bảng để chặn UC009. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-002 | Cường mở hồ sơ An để đọc điểm/thành tích. — An/@an_11 ACTIVE; total 310; Người mới nổi đạt 05/10/2026, Cây bút triển vọng đạt 01/11/2026, Cây bút tích cực đạt 09/11/2026; chưa có 600/1000. Đạt Ngôi sao tuần W, chốt 09/11 00:40→hiện tới chốt tuần sau 16/11; có bản ghi đạt tuần cũ nhưng không công bố.; Gamification=false; người xem theo M02 — E9.2 — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E9.2 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E10

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E10.1 | ACT-008 | Minh mở hồ sơ An để đọc điểm/thành tích. — An/@an_11 ACTIVE; total 310; Người mới nổi đạt 05/10/2026, Cây bút triển vọng đạt 01/11/2026, Cây bút tích cực đạt 09/11/2026; chưa có 600/1000. Đạt Ngôi sao tuần W, chốt 09/11 00:40→hiện tới chốt tuần sau 16/11; có bản ghi đạt tuần cũ nhưng không công bố.; Gamification=false; người xem theo M02 — E10.2 — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E10.2 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### SC-M12-003/E11

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E11.1 | ACT-007 | Hòa mở hồ sơ An để đọc điểm/thành tích. — An/@an_11 ACTIVE; total 310; Người mới nổi đạt 05/10/2026, Cây bút triển vọng đạt 01/11/2026, Cây bút tích cực đạt 09/11/2026; chưa có 600/1000. Đạt Ngôi sao tuần W, chốt 09/11 00:40→hiện tới chốt tuần sau 16/11; có bản ghi đạt tuần cũ nhưng không công bố.; Gamification=false; người xem theo M02 — E11.2 — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |
| E11.2 | SYSTEM | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. — An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history — END:SUCCESS — FR-M12-02.05, FR-M12-03.04, FR-M12-03.05, FR-M12-03.06, FR-M12-03.07, FR-M12-03.11, FR-M12-05.12, FR-M12-05.13, FR-M12-07.01, FR-M12-07.02, FR-M12-07.03, FR-M12-07.04, FR-M12-08.10, BR-M12-12, BR-M12-13, BR-M12-24, BR-M12-27, BR-M12-28, FR-M02-01.01, FR-M02-01.09, FR-M02-01.10, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.24, FR-M02-01.25 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E1.1 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 20 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=20; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E2.1 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Không hiện Ngôi sao tuần vì không đạt tuần vừa chốt, dù còn bản ghi các tuần cũ; không hiện lịch sử hoặc số lần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=không có; ban Label=không có; không threshold/progress/history |
| E3.2 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 0 ngay và tập huy hiệu đã đạt rỗng, không bịa tiến độ/mốc chưa có. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Không hiện Ngôi sao tuần vì không đạt tuần vừa chốt, dù còn bản ghi các tuần cũ; không hiện lịch sử hoặc số lần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=0; badges=[]; current Title=không có; ban Label=không có; không threshold/progress/history |
| E4.1 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An BANNED. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 gắn “Tài khoản đã bị khóa” cạnh tên An, ban không tự ẩn hồ sơ. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=Tài khoản đã bị khóa; không threshold/progress/history |
| E5.1 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E6.1 | REJECTED | Hệ thống theo M02 trả “người dùng không tồn tại”, không cung cấp nội dung hồ sơ/điểm/thành tích. DELETED không hiển thị huy hiệu; dữ liệu cũ không tự bị xóa chỉ vì không hiển thị. Dữ liệu kết quả theo bước: An DEACTIVATED; không hồ sơ/huy hiệu công bố |
| E7.1 | REJECTED | Hệ thống theo M02 trả “người dùng không tồn tại”, không cung cấp nội dung hồ sơ/điểm/thành tích. DELETED không hiển thị huy hiệu; dữ liệu cũ không tự bị xóa chỉ vì không hiển thị. Dữ liệu kết quả theo bước: An DELETED; không hồ sơ/huy hiệu công bố |
| E8.1 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Gamification Tắt không chặn việc cung cấp/hiển thị số liệu trên hồ sơ; không dùng UC004 mở bảng để chặn UC009. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E9.2 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E10.2 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |
| E11.2 | SUCCESS | Hệ thống kiểm quyền hồ sơ M02, mở dữ liệu hồ sơ của An ACTIVE. Trong cùng lượt, UC009 cung cấp tổng điểm hiện hành 310 ngay và các huy hiệu đã đạt kèm ngày đầu: Người mới nổi 05/10, Cây bút triển vọng 01/11, Cây bút tích cực 09/11. Không kèm ngưỡng điểm hoặc huy hiệu chưa đạt/tiến độ. Cung cấp Ngôi sao tuần vì đạt W vừa chốt, từ lúc chốt tới lần chốt sau; không số lần hoặc danh sách tuần. UC010 không gắn nhãn ban vì An không BANNED. Trả hồ sơ do M02 sở hữu với phần đóng góp này; không thêm trang M12 hoặc yêu cầu mở bảng xếp hạng, không kích hoạt trao lại/tính bảng khi đọc. Dữ liệu kết quả theo bước: An @an_11; total=310; badges=Người mới nổi(05/10), Cây bút triển vọng(01/11), Cây bút tích cực(09/11); current Title=Ngôi sao tuần W; ban Label=không có; không threshold/progress/history |

## 9. Automation và FR/BR

### AUT-M02-002


| Trigger | Điều kiện trước | Kết quả sau | Quy tắc dữ liệu/ranh giới | Nguồn |
|---|---|---|---|---|
| Tổng điểm của người dùng thay đổi ở M12. | Có giá trị tổng điểm hiện hành do M12 cung cấp. | Tổng điểm trên hồ sơ phản ánh ngay thay đổi, không chờ chu kỳ tính bảng xếp hạng. | M02 chỉ hiển thị, không tự tính/trao điểm hoặc thiết kế cơ chế đẩy/cập nhật nền. Danh hiệu Ngôi sao tuần theo tuần vừa chốt là thông tin khác với tổng điểm tức thời. | FR-M02-01.09, BR-M02-11, BR-M02-12 |

#### Điều kiện nghiệm thu bổ sung

Các điều kiện giữ nguyên yêu cầu chuẩn tắc từ FR, áp dụng cùng hợp đồng/luồng/nhánh của đặc tả này; không phải UC độc lập.

| Nguồn | Điều kiện bắt buộc |
|---|---|
| FR-M02-01.09 | Hệ thống phải hiển thị tổng điểm của người dùng phản ánh ngay mỗi thay đổi điểm, không chờ chu kỳ tính bảng xếp hạng. |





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
| FR-M12-03.01 | Hệ thống phải có đúng 5 huy hiệu với ngưỡng tổng điểm: Người mới nổi 25, Cây bút triển vọng 100, Cây bút tích cực 300, Chuyên gia cộng đồng 600, Huyền thoại iShare 1000 (BR-M12-11). |
| FR-M12-03.02 | Khi tổng điểm của người dùng lớn hơn hoặc bằng ngưỡng của một huy hiệu người đó chưa có, hệ thống phải trao huy hiệu đó và ghi ngày đạt (BR-M12-11, BR-M12-12). |
| FR-M12-03.03 | Khi tổng điểm vượt nhiều ngưỡng cùng lúc, hệ thống phải trao mọi huy hiệu có ngưỡng đã vượt mà người dùng chưa có (BR-M12-11). |
| FR-M12-03.04 | Hệ thống phải không thu hồi huy hiệu đã trao, kể cả khi điểm sau đó giảm dưới ngưỡng (BR-M12-12). |
| FR-M12-03.05 | Nếu người dùng đã có một huy hiệu, hệ thống phải không trao lại huy hiệu đó khi điểm chạm ngưỡng lần nữa và giữ ngày đạt đầu tiên (BR-M12-12). |
| FR-M12-03.06 | Hệ thống phải cung cấp cho nơi hiển thị (M02) các huy hiệu người dùng đã đạt kèm ngày đạt, không kèm ngưỡng điểm (BR-M12-12). |
| FR-M12-03.07 | Hệ thống phải không cung cấp huy hiệu chưa đạt hay tiến độ tới huy hiệu chưa đạt (BR-M12-13). |
| FR-M12-03.08 | Hệ thống phải không có huy hiệu theo số bài đăng hay theo chủ đề (BR-M12-11). |
| FR-M12-03.09 | Hệ thống phải không cho Mod hay Admin trao, thu hồi tay huy hiệu hoặc danh hiệu (BR-M12-06). |
| FR-M12-03.10 | Khi trao một huy hiệu, hệ thống phải gửi sự kiện đạt huy hiệu cho M07 để thông báo trong ứng dụng; đây cũng là sự kiện "mốc điểm" (BR-M12-26). |
| FR-M12-03.11 | Nếu tài khoản đã bị xóa (DELETED), hệ thống phải không hiển thị huy hiệu của tài khoản đó (BR-M12-21). |
| FR-M12-03.12 | Hệ thống phải không gửi thông báo mốc điểm riêng ngoài thông báo đạt huy hiệu (BR-M12-26). |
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
| BR-M12-24 | Ràng buộc |
| BR-M12-27 | Suy diễn |
| BR-M12-28 | Suy diễn |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: SC-M12-003 total310/badges3/current weeklyStar đúng; total giảm20 vẫn giữ3 badge/date.
- IMP-02: Không title tuần vừa chốt nhưng có title cũ→false, không lịch sử/số lần.
- IMP-03: FlagOFF vẫn rewards; target DELETED/DEACTIVATED404, BANNED public theo User không bị Stats tự ẩn profile.
- IMP-04: Query lỗi không total0/listempty giả; point commit phản ánh ngay ở request profile sau, không hourly batch.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M12-001 | NOTE-M12-01; FR-M12-04.01, FR-M12-05.01, FR-M12-05.08, BR-M12-22, BR-M12-25 | SC002/UC005: tab mặc định, trước lần tính/chốt đầu và khoảng cuối kỳ→batch chưa đủ hợp đồng hiển thị. Yêu cầu chọn rõ tab trong scenario, giữ bảng hiện hành tới chốt sau; không tự đặt bảng0/trang lỗi hoặc gán thành công cho dữ liệu chưa có. | SC-M12-002, UC-M12-005 | yes | open | - |

| GAP-SC-M12-005 | NOTE-M12-06; BR-M12-27, FR-M11-03.09, FR-M11-03.10, FR-M01-12.09 | SC001/003 và UC010: cách hiện nhãn ban cạnh Ẩn danh hoặc cập nhật thông báo người cho đã xóa chưa chốt. Chỉ gắn nhãn ở tên được phép hiện, không lộ tác giả/người cho cũ để hợp thức hóa nhãn. | SC-M12-001, SC-M12-003, UC-M12-010 | yes | open | - |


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
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned--desktop.dc.html) | `94ff1acd95383139bcd1f8576a517aa762e20ed5665e0ef9443473b20108efef` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned-following--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned-following--desktop.dc.html) | `ee9b21d5bf14930aa747f66c30c9931aafac3abfb321d830a2568aa80341ca7e` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop--dark.dc.html) | `603e286598b3692d04428b5ce5bace9efbece501dda8f9a612b280d3c92b2f66` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop.dc.html) | `da7e83d79e0fe33e409842900869a79d55b2b34c23415d7acd5a45cd2d69ff55` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--empty--desktop.dc.html) | `b0af99d45f6788134436b7e6e39cd47fcbd1d5d9355ae7f52bed6363b8546263` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--guest--desktop.dc.html) | `5edd16d822fd661db08223a82e5871c951ebc11f3b87b3ee6c2a3c0a3a2ac1bd` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--loading--desktop.dc.html) | `88d54670fac2a97902ab8c9e9c9deb3e6c05f9dcc99e36abd7f093a5bcad4350` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--long--desktop.dc.html) | `e4d7c7af5545a2c207690a0fe71a8fa264ce7a8e6e0c925c95a76738513fa18c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--mod--desktop.dc.html) | `7c04ac9c6ecbe6f772ee77716521c6972fe7616e9c218a2c8b5faa617998240c` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--not-found--desktop.dc.html) | `1206016ed7972c3d44e87e3254f0bf669a78e632b6e36a83f320b4949cc9cce8` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner--desktop.dc.html) | `9027b6a81db6dc29ffad2f8934af75e84181f6971e724b6946fda25253c3cd51` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-bookmark-empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-bookmark-empty--desktop.dc.html) | `8ab1fe3cf191fcfa52a7f58596ae0d8b3ed412e395f37f4e3fbc681aa6bf48bd` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html) | `d06c528af5d0e59514030b4dbdf6f6acb0dc36c92ad9b83654a1559932f0f9e8` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M02-01--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--visitor--desktop.dc.html) | `aa0a6e7f2b258ec16768677658d422c1e361194b85513d0181eb0c121a22e152` |
