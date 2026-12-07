# Reward workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV2-job; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Đầu mối TV2 cho scheduler ranking/weekly title, liên kết bookkeeping points/badges vốn được gọi trong Content/Moderation transaction. Không tạo Reward module/bảng mới hoặc chuyển User.totalPoints sang workflow.

- [statistics/CONTRACTS.md](../../statistics/CONTRACTS.md)
- [statistics/close-period-award-weekly-star/design.md](../../statistics/close-period-award-weekly-star/design.md)
- [statistics/refresh-all-time-ranking/design.md](../../statistics/refresh-all-time-ranking/design.md)
- [statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md)
- [statistics/award-threshold-badges/design.md](../../statistics/award-threshold-badges/design.md)
- [notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Client N/A. LeaderboardJob dùng Clock và BusinessTime zone Asia/Ho_Chi_Minh. Không có POST award/compute dành cho frontend. Giao diện leaderboard/profile do Statistics/User cung cấp read routes hiện có.

Client N/A: job nội bộ, không có button refresh/award hoặc endpoint quản trị mới. UI leaderboard/profile được thiết kế tại Statistics.

## 3. Command, giao dịch và outcome

| Command / trigger | Điều kiện và input | Required writes / service owner | Kết quả và sau commit |
|---|---|---|---|
| WEEK/MONTH close | Ended period + asOf, stable period lock | Statistics snapshot/entries/title WEEK + Notification required | Proxy commit rồi SSE; no-op giữ version/computedAt |
| ALL_TIME refresh | asOf theo tick60phút | Statistics atomic replacement từ User current positive totals | Không title/notice; tx riêng |
| Điểm/badge từ Content/Moderation | Actual vote/direct removal/accepted eligible Post appeal | Owner PointsService/BadgeService trong caller tx | Không gọi lại RewardWorkflowService tạo nested orchestration |

Một proxy transaction mỗi period; prepare/publish và Notification required atomic. Stable owner period lock cả khi chưa có row. Cùng read snapshot cho Post/User candidate projections, bounded batch queries; không workflow join bảng owner hoặc khóa toàn User base. Writer snapshotVersion/cursor semantics giữ Statistics design, không cần workflow cache thứ hai.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Entry {
      class LeaderboardJob {
        +tick(now Instant) void
      }
    }
    namespace Workflow {
      class RewardWorkflowService {
        +close(period LeaderboardPeriod, asOf Instant) CloseReceipt
        +refreshAllTime(asOf Instant) CloseReceipt
      }
      class RewardWorkflowServiceImpl {
        +close(period LeaderboardPeriod, asOf Instant) CloseReceipt
        +refreshAllTime(asOf Instant) CloseReceipt
      }
      class ClosePeriodTransaction {
        +apply(period LeaderboardPeriod, asOf Instant) CloseCommittedResult
      }
      class RankingTransaction {
        +refresh(asOf Instant) CloseReceipt
      }
    }
    namespace OwnerInterfaces {
      class LeaderboardService {
        +prepareEndedPeriod(period LeaderboardPeriod, asOf Instant) PreparedClose
        +publish(prepared PreparedClose) CloseReceipt
        +recomputeAllTime(asOf Instant) CloseReceipt
      }
      class RewardNotificationService {
        +prepareWeekly(prepared PreparedClose) DeliveryPlan
        +dispatchAfterCommit(plan DeliveryPlan) void
      }
    }
    namespace DTO {
      class PreparedClose {
        +changed boolean
        +closeKey CloseKey
        +awards AwardCursor
        +receipt CloseReceipt
        +deliveryPlan DeliveryPlan
      }
      class CloseCommittedResult {
        +receipt CloseReceipt
        +plan DeliveryPlan
      }
      class DeliveryPlan {
        +closeKey CloseKey
        +persistedCursor AwardCursor
      }
      class CloseReceipt {
        +period LeaderboardPeriod
        +periodStart Instant nullable
        +snapshotId long
        +snapshotVersion long
        +computedAt Instant
        +awardCount long
      }
    }
    LeaderboardJob --> RewardWorkflowService
    RewardWorkflowServiceImpl ..|> RewardWorkflowService
    RewardWorkflowServiceImpl --> ClosePeriodTransaction
    RewardWorkflowServiceImpl --> RankingTransaction
    RewardWorkflowServiceImpl --> RewardNotificationService
    ClosePeriodTransaction --> LeaderboardService
    ClosePeriodTransaction --> RewardNotificationService
    RankingTransaction --> LeaderboardService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### reward-publication-sequence

```mermaid
sequenceDiagram
    autonumber
    participant LeaderboardJob as LeaderboardJob
    participant RewardWorkflowService as RewardWorkflowService
    participant ClosePeriodTransaction as ClosePeriodTransaction
    participant RankingTransaction as RankingTransaction
    participant LeaderboardService as LeaderboardService
    participant RewardNotificationService as RewardNotificationService
    LeaderboardJob->>RewardWorkflowService: close(period,asOf)
    RewardWorkflowService->>ClosePeriodTransaction: apply(period,asOf)
    ClosePeriodTransaction->>LeaderboardService: prepareEndedPeriod(period,asOf)
    LeaderboardService-->>ClosePeriodTransaction: PreparedClose
    opt changed WEEK close
    ClosePeriodTransaction->>RewardNotificationService: prepareWeekly(prepared)
    RewardNotificationService-->>ClosePeriodTransaction: DeliveryPlan
    end
    ClosePeriodTransaction->>LeaderboardService: publish(prepared)
    LeaderboardService-->>ClosePeriodTransaction: CloseReceipt
    ClosePeriodTransaction-->>RewardWorkflowService: CloseCommittedResult after proxy commit
    opt committed delivery plan
    RewardWorkflowService->>RewardNotificationService: dispatchAfterCommit(plan)
    end
    RewardWorkflowService-->>LeaderboardJob: CloseReceipt
    LeaderboardJob->>RewardWorkflowService: refreshAllTime(asOf)
    RewardWorkflowService->>RankingTransaction: refresh(asOf)
    RankingTransaction->>LeaderboardService: recomputeAllTime(asOf)
    LeaderboardService-->>RankingTransaction: CloseReceipt
    RankingTransaction-->>RewardWorkflowService: CloseReceipt after proxy commit
    RewardWorkflowService-->>LeaderboardJob: refresh outcome
```

[![Sequence — reward-publication-sequence](diagrams/reward-publication-sequence.svg)](diagrams/reward-publication-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Job chọn tuần/tháng liền trước theo lịch VN. Không close nhiều kỳ lịch sử tùy ý hoặc vì user mở tab.

2. Gọi bean proxy mở transaction snapshot/period stable lock; không User write-lock toàn bộ leaderboard candidates từ workflow.

3. Statistics khóa stable period key trước tìm board, đọc Post/User qua batch owner projections cùng snapshot và dựng/rank own entries. Board mới phải save lấy ID trước insert FK rows.

4. Changed false khi kỳ đã chốt, giữ receipt/version/computedAt cũ. Changed true chứa award cursor bounded, không load mọi winners payload vào RAM.

5. Stream mọi global positive rank<=3 winners gồm ties, persist required notices cho các danh hiệu unique(user,week) vừa được LeaderboardService tạo, không insert danh hiệu lần hai. MONTH không có award/email/notice.

6. Persisted notice/award refs để dispatch sau commit, không in-memory plan làm nguồn sự thật thay DB.

7. Own snapshot replace/entries/metadata atomic; no-op không bump version/computedAt. Badges/points không được tính lại bằng close này.

8. Receipt candidate chưa commit; all owner writes phải flush thành công.

9. Publish entries+titles+Notification rows commit cùng nhau. Failure rollback toàn kỳ, không trả published hoặc dispatch.

10. Notification SSE best effort, recheck current recipient scope và stream bounded. Delivery lỗi không chạy lại award/close để bù.

11. Job ghi outcome kỳ; DB là truth. Reader thấy old hoặc new committed snapshot, cursor version cũ nhận409 theo Statistics contract.

12. ALL_TIME là đơn vị transaction độc lập theo lịch mỗi60phút, không bị MONTH close failure buộc bỏ tick khác.

13. Proxy riêng cho read-consistent candidate aggregation và atomic replacement all-time.

14. Statistics đọc User total/current eligibility, rank positive only, update own entries; không trao thêm weekly title.

15. Own receipt candidate, không Notification cho refresh all-time.

16. All-time commit thành công độc lập tuần/tháng. Provider không nằm trong transaction.

17. Job tiếp tục/error isolation từng period theo canonical, không tự backfill mọi missed historical period.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

PreparedClose và CloseReceipt giữ schema Statistics CONTRACTS, DeliveryPlan persisted cursor reference, close no-op không delivery. Period WEEK/MONTH/ALL_TIME enum actual; cutoff theo BusinessTime. RANK có gaps cho ties; Weekly Star dùng global rank, grade filter không tạo winners mới. Period candidate points từ effective upvotes đúng interval chứ không tổng User hiện tại. ALL_TIME dùng current total.

## 7. Failure, concurrency và đánh đổi

Failure title/Notification/entry metadata rollback whole close; old snapshot còn readable. Dispatch failure sau commit không tái chốt tăng version/trao lặp. Source late withdrawal/status giữa cutoff và batch còn GAP-M12-002; workflow không tự quyết policy. Deadline60phút không thành SLA chống downtime; no-op đúng kỳ không đổi receipt metadata. Cờ Gamification không chặn jobs/bookkeeping required.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Hai concurrent close cùng period chỉ một publication/title set.
- IMP-02: Hơn batch-size winners do tie vẫn award mọi người, không chỉ3 rows.
- IMP-03: MONTH và ALL_TIME không weekly award/notice.
- IMP-04: Fail Notification/title FK rollback board replacement và metadata.
- IMP-05: No-op close giữ version/computedAt, không dispatch lại.
- IMP-06: Cursor old version409 không mix pages của hai snapshots.
- IMP-07: ALL_TIME positive/filter/RANK đúng owner source; cờOFF không skip job.
- IMP-08: Provider/SSE outage sau commit không làm mất DB notices và không re-award.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- GAP-SC-M12-001/002/004/006 và DR-STATS-SNAPSHOT-USERNAME giữ theo Statistics REVIEW.
- WF-03: canonical receipt history ảnh hưởng period aggregate, không tạo ledger thứhai.
- WF-05: winners fanout bounded reads nhưng một commit cần benchmark.

User review pending; runtime false. Không đóng GAP nguồn bằng lựa chọn kỹ thuật của workflow.

## 10. Snapshot nguồn

| Nguồn | SHA-256 |
|---|---|
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.gpt/system_analysis/output/class-design/workflow/CONTRACTS.md](../CONTRACTS.md) | `76cdf7cf5611b964d123fb2ffa52689e43b81760b292d249027df68b5854e3d2` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java) | `68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9` |
| [source/frontend/src/shared/api.ts](../../../../../../../source/frontend/src/shared/api.ts) | `1cb3b8ef0b32c76d0b9d4e21ea3b20b7b43fe56c4d3a3a742f7953bd85f03686` |
| [source/frontend/src/shared/sse.ts](../../../../../../../source/frontend/src/shared/sse.ts) | `61776e5bd0c0196f33031e094f00e056825faa4e7a8be8854bbba68718083c14` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/CONTRACTS.md](../../statistics/CONTRACTS.md) | `f6b8605baca7b8d5eab8e5fd0f9eca75e84a634ddf92fe1271258d1060e64c77` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/close-period-award-weekly-star/design.md](../../statistics/close-period-award-weekly-star/design.md) | `3bb3172b332b2ac3dbccac82b43927e96a8de2664e12c9a65e650c372165d269` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/refresh-all-time-ranking/design.md](../../statistics/refresh-all-time-ranking/design.md) | `a72f6376a2d6e9eae9c13097d5e13813354ae709aa498ac3da84c7e697f281c7` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md) | `f40b17a6abeb43444c5575f24c4ecc1df17a94553addfeaef0ccb3cd13d53589` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/award-threshold-badges/design.md](../../statistics/award-threshold-badges/design.md) | `cc845bdebdc9355cccfae6ff0e5da89cfdef2b036229006b8f6326439f25c3b2` |
| [.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md) | `d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3` |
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
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java) | `6e79411355b43adf31821e36dac142abe03c1941b2bf22147a1e5faf8ba9b7b4` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java) | `d35e737ba456b11fa7c446cfc3f3067364e88a33982ab5641041c58d6ee787fc` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java) | `6991fa0ee88a532d8a5f1785ec1f392b2fe5d1c67045a355a1e768f9c660fd49` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java) | `ef375928b10f3f0669ce516c174e70d4f23147c2cd5dbd07e1c05112b3f92188` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java) | `39c10d911540d3a80e10aae3fa6a3ea8c97a2c5a1e24955dfa85843e287fd557` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/package-info.java) | `6f5282663eedf962014b0348af6d5934ced54a0e2fef3fb7633c821318c64bb6` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/package-info.java) | `e37895ea41948ded904c46f9eb2c129c4ddd212113df1de5095a2aacd9cfc6f2` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
| [source/backend/src/main/java/vn/ishare/post/entity/Comment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Comment.java) | `0ad9c5cd96a9ab8d02d3bf62b9f902d1c98484cb11805af2630e4d0984767704` |
| [source/backend/src/main/java/vn/ishare/post/entity/Mention.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Mention.java) | `62c01414f2049ba95113f2df2a85525a23e323f2473d927fa9ffaba579afdf30` |
| [source/backend/src/main/java/vn/ishare/post/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/package-info.java) | `322181a13755d590602b5e15d499adf6bbe741247a7073a328dfda029b5ec500` |
| [source/backend/src/main/java/vn/ishare/post/entity/Poll.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Poll.java) | `f5ddba3715b94af8bdbae6cff303b18b117a1bcb5a5d9cf2bf1dc017835098fb` |
| [source/backend/src/main/java/vn/ishare/post/entity/PollOption.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollOption.java) | `e2b3a602f5829d330dfe050c537e8b84b92a27df9e60693bb1db5b0ccb681df2` |
| [source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java) | `391cddb621c38fa5055ecadbcff6c98807a3e9c854607afc21b6f1f712563142` |
| [source/backend/src/main/java/vn/ishare/post/entity/Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java) | `7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4` |
| [source/backend/src/main/java/vn/ishare/post/entity/PostAttachment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostAttachment.java) | `e9808652dd1be77ed5cdbf6ef2361cf64ed6eb2cf52a19f481ddc96aea9f919d` |
| [source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java) | `1e5894d9a68fb75af9b27eccb4150187653db722839e7ad1876be79941fb71aa` |
| [source/backend/src/main/java/vn/ishare/post/entity/Upvote.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Upvote.java) | `d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944` |
| [source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java) | `bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java) | `9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java) | `09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java) | `8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java) | `168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java) | `d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96` |
| [source/backend/src/main/java/vn/ishare/notification/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/package-info.java) | `d784400c0ee8b2d9134ba584e5d9258b64b90263e10e9778723db1fe6deb9f0c` |
