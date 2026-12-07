# Trao huy hiệu theo mốc tổng điểm — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Sau actual tăng User.totalPoints, workflow kiểm mọi badge chưa có, persist earned rows và in-app notices cùng transaction. Không manual grant/revoke hoặc thu hồi badge khi tổng giảm.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| new total | in | Trusted total từ AccountService.addPoints; không tổng FE hoặc board snapshot. |
| catalog | in | 5 badge cố định25/100/300/600/1000, bootstrap idempotent theo source, không Admin CRUD. |
| check / insert | sub | Threshold<=total và unique(user,badge), giữ achievedAt đầu. |
| new awards | out | Chỉ earned rows mới để tạo notices, không milestone notice riêng. |

## 3. Class và sequence client

Client N/A. Entry nội bộ/job cụ thể ở mục4–7; không tạo HTTP, page hoặc actor Scheduler giả. UI upvote/Profile thuộc caller nếu được dẫn trong supplementary SC.


## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class RewardWorkflow {
        +afterPositivePoints(userId Long, totalPoints int) RewardReceipt
      }
    }
    namespace Service {
      class BadgeService {
        +checkThresholds(userId Long, totalPoints int) List~BadgeAward~
      }
      class BadgeServiceImpl {
        +checkThresholds(userId Long, totalPoints int) List~BadgeAward~
      }
    }
    namespace Repository {
      class BadgeRepository {
        +eligible(totalPoints int) List~Badge~
      }
      class EarnedBadgeRepository {
        +findEarnedBadgeIds(userId Long) Set~Long~
        +save(earned EarnedBadge) EarnedBadge
      }
    }
    namespace OwnerPorts {
      class RewardNotificationService {
        +prepareBadges(userId Long, badges List~BadgeAward~) DeliveryPlan
        +prepareWeekly(closeKey CloseKey, awards AwardBatch) DeliveryPlan
        +dispatchAfterCommit(plan DeliveryPlan) void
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
    }
    namespace DTO {
      class BadgeAward {
        +id Long
        +badgeId Long
        +name String
        +achievedAt Instant
      }
    }
    RewardWorkflow --> BadgeService
    RewardWorkflow --> RewardNotificationService
    BadgeServiceImpl ..|> BadgeService
    BadgeServiceImpl --> BadgeRepository
    BadgeServiceImpl --> EarnedBadgeRepository
    Badge "1" <-- "0..*" EarnedBadge
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

checkThresholds internal sau mọi actual tăng tổng, kể cả hoàn điểm. Eligible catalog tối đa 5 và bỏ đã earned. Tên/mốc: Người mới nổi25, Cây bút triển vọng100, Cây bút tích cực300, Chuyên gia cộng đồng600, Huyền thoại iShare1000. Bootstrap insert missing stable threshold key, validate fixed names/thresholds, không UI tạo badge theo Topic/số bài.

Constructor source Badge(name,threshold), EarnedBadge(achievedAt,user,badge). Unique(user,badge) chưa có trong entity mapping, phải bổ sung. User lock từ point workflow serialize cùng beneficiary; DB unique vẫn là last guard. Entity helpers có thể hydrate inverse list, phải gọi trong transaction. Alternative native ON CONFLICT RETURNING chỉ trả rows mới, không đổi date cũ; chọn một persistence path.

Không public threshold/progress/unearned badges. DELETED presentation không làm xóa earned history; Notification owner lọc recipient theo policy của họ.

## 6. Thực thi, mutation, transaction, failure và trade-off

Badge/point/Notification persistence REQUIRED cùng DB. Vượt nhiều thresholds thì trao tất cả còn thiếu, không chỉ badge gần nhất. Replay actual point receipt không chạy lại award; check an toàn lần nữa cũng không return earned cũ như award mới.

Giảm total không xóa EarnedBadge hoặc update achievedAt. GamificationOFF không chặn maintenance/notice. SSE sau commit, không email/milestone riêng hoặc side-effect after-commit mới lưu earned row.

Entity path rõ constructor nhưng inverse helpers có thể N+1; native conflict insert gọn hơn nhưng cần kiểm mapper/FK. Atomic failure handling là technical proposal, không đóng GAP006.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant RewardWorkflow as RewardWorkflow
    participant BadgeService as BadgeService
    participant BadgeRepository as BadgeRepository
    participant EarnedBadgeRepository as EarnedBadgeRepository
    participant EarnedBadge as EarnedBadge
    participant RewardNotificationService as RewardNotificationService
    RewardWorkflow->>BadgeService: checkThresholds(userId,totalPoints)
    BadgeService->>BadgeRepository: eligible(totalPoints)
    BadgeRepository-->>BadgeService: eligible Badge list
    BadgeService->>EarnedBadgeRepository: findEarnedBadgeIds(userId)
    EarnedBadgeRepository-->>BadgeService: existing badge IDs
    loop each missing eligible badge
    BadgeService->>EarnedBadge: EarnedBadge(achievedAt,user,badge)
    BadgeService->>EarnedBadgeRepository: save(earned)
    EarnedBadgeRepository-->>BadgeService: EarnedBadge
    end
    BadgeService-->>RewardWorkflow: new BadgeAwards
    RewardWorkflow->>RewardNotificationService: prepareBadges(userId,badges)
    RewardNotificationService-->>RewardWorkflow: DeliveryPlan
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow giữ User lock và transaction actual positive points, total do User owner trả.

2. Lấy mọi badge đủ threshold, không chỉ mốc cuối.

3. Fixed catalog tối đa 5; missing catalog là dependency failure, không giả không ai đủ mốc.

4. Own earned query giữ badges đã đạt dù điểm giảm.

5. Loại earned IDs trước insert, không đổi date đầu.

6. Constructor 3 args source tạo đúng earned row với references trong tx.

7. Persist dưới lock/unique(user,badge), failure rollback cả point/award transaction.

8. New identity chưa là outer commit.

9. Chỉ new rows được dùng để prepare Notification.

10. Notification owner lưu mỗi badge một in-app event, không email hoặc milestone riêng.

11. Caller commit point/award/notices rồi dispatch after-commit như flow points.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

## 9. Automation và FR/BR

### AUT-M12-003


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-003 | Tổng điểm thay đổi và đạt/vượt ngưỡng huy hiệu chưa có (gồm tăng do upvote hoặc hoàn điểm). | Có tổng điểm hiện hành và tập huy hiệu/ngày đạt đã có. | Với mỗi ngưỡng đã đạt mà chưa có, trao và ghi ngày đạt đầu tiên: Người mới nổi 25, Cây bút triển vọng 100, Cây bút tích cực 300, Chuyên gia cộng đồng 600, Huyền thoại iShare 1000. Vượt nhiều ngưỡng trao tất cả tương ứng, không chỉ một mốc. | Huy hiệu Đã đạt vĩnh viễn, không thu hồi khi điểm giảm, không trao lại hoặc đổi ngày đầu khi tái chạm; AUT006 phát một thông báo huy hiệu tương ứng, không mốc điểm riêng. | Không badge theo số bài/chủ đề/giáo viên, không tiến độ/huy hiệu chưa đạt. DELETED không hiển thị badge, không tự xóa bản ghi trao hoặc tạo UI quản lý badge. Mod/Admin/AI không trao/thu hồi tay. Cờ tắt vẫn chạy; ngưỡng là hằng số qua triển khai. | FR-M12-03, BR-M12-06, BR-M12-11, BR-M12-12, BR-M12-13, BR-M12-26, BR-M12-28 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-03.01 | Hệ thống phải có đúng 5 huy hiệu với ngưỡng tổng điểm: Người mới nổi 25, Cây bút triển vọng 100, Cây bút tích cực 300, Chuyên gia cộng đồng 600, Huyền thoại iShare 1000 (BR-M12-11). |
| FR-M12-03.02 | Khi tổng điểm của người dùng lớn hơn hoặc bằng ngưỡng của một huy hiệu người đó chưa có, hệ thống phải trao huy hiệu đó và ghi ngày đạt (BR-M12-11, BR-M12-12). |
| FR-M12-03.03 | Khi tổng điểm vượt nhiều ngưỡng cùng lúc, hệ thống phải trao mọi huy hiệu có ngưỡng đã vượt mà người dùng chưa có (BR-M12-11). |
| FR-M12-03.04 | Hệ thống phải không thu hồi huy hiệu đã trao, kể cả khi điểm sau đó giảm dưới ngưỡng (BR-M12-12). |
| FR-M12-03.05 | Nếu người dùng đã có một huy hiệu, hệ thống phải không trao lại huy hiệu đó khi điểm chạm ngưỡng lần nữa và giữ ngày đạt đầu tiên (BR-M12-12). |
| FR-M12-03.08 | Hệ thống phải không có huy hiệu theo số bài đăng hay theo chủ đề (BR-M12-11). |
| BR-M12-11 | Có 5 huy hiệu, chỉ dựa trên tổng điểm: Người mới nổi (25), Cây bút triển vọng (100), Cây bút tích cực (300), Chuyên gia cộng đồng (600), Huyền thoại iShare (1000). Khi tổng điểm lớn hơn hoặc bằng ngưỡng của một huy hiệu người đó chưa có, người đó đạt huy hiệu ấy; vượt nhiều ngưỡng cùng lúc thì đạt tất cả. Không có huy hiệu theo số bài hay theo chủ đề. |
| BR-M12-12 | Huy hiệu đã đạt là vĩnh viễn, không bị thu hồi kể cả khi điểm giảm dưới ngưỡng; mỗi huy hiệu chỉ đạt một lần, lưu ngày đạt đầu tiên. Nơi hiển thị huy hiệu ghi ngày đạt, không ghi lại ngưỡng điểm. |





| ID | Yêu cầu nguồn |
|---|---|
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

- IMP-01: 24→25/99→101/299→301/599→601/999→1001 trao đúng mốc;90→310 trao100 và300 thiếu.
- IMP-02: Đã đạt rồi giảm20 và lên25 giữ date đầu, không row/notice lặp.
- IMP-03: Restore points đủ mốc cũng check, flagOFF vẫn award; không manual API.
- IMP-04: Failure earned/notice rollback point, kiểm unique/concurrent sameUser trênPostgreSQL.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M12-006 | NOTE-M12-07; FR-M12-01.03, FR-M12-01.13, BR-M12-07, BR-M12-25 | SC001/AUT: trùng/đồng thời/lỗi lưu hoặc giao thông báo, gián đoạn batch chưa có hợp đồng xử lý. Giữ một lượt/tức thời/deadline60 phút; không tự viết rollback/retry/atomicity/outbox/cron/backfill hoặc thông báo lỗi mới. | SC-M12-001 và AUT / đồng thời | yes | open | - |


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
