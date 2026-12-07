# Cộng, trừ và hoàn điểm đóng góp đúng lần — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module statistics / Thành viên 2. Một design.md cùng SVG, không tạo ba tầng báo cáo. Chờ người dùng review, chưa gen/chạy application.

## 1. Hành trình, phạm vi và nguồn

Sau actual upvote transition, direct removal hoặc Post appeal accepted, workflow áp/đảo đúng khoản điểm. User giữ tổng, Post giữ accounting flags, Statistics giữ canonical receipt đề xuất. Không HTTP cộng/trừ tay hoặc tác vụ AI quyết điểm.

FR-M12/M15 v1.1, FR-M13 v1.3 đã chốt; US chờ duyệt, SC giữ draft/GAP. ARCH v0.11/ADR-001/003/PLAN-002 quyết định module code. Các method/schema bổ sung là proposed implementation contract, không khẳng định skeleton đã có use cases. Đọc [CONTRACTS](../CONTRACTS.md) cùng flow này để thống nhất owner, transaction, time/cohort và DTO.

## 2. Boundary, control và logical owner

| Trigger/control | in/out/sub | Kiểu/state/event, operation và owner |
|---|---|---|
| vote delta | in | UpvoteDelta từ Post: eventId, target, authorId, changed, added/withdrawn, original effectiveAt, points eligibility; không nhận amount từ FE. |
| direct removal | in/sub | RemovalAction có originalRemovalId, cause và effective vote count dưới content lock; không suy chỉ từ visibility. |
| restore | in/sub | Post appeal accepted gắn đúng debit cũ; không dùng current stars hoặc hoàn comment. |
| result | out | PointsResult applied/amount/total/receipt; workflow kiểm badge sau mọi actual tăng tổng và persist notices cùng transaction. |

## 3. Class và sequence client

Client N/A. Entry nội bộ/job cụ thể ở mục4–7; không tạo HTTP, page hoặc actor Scheduler giả. UI upvote/Profile thuộc caller nếu được dẫn trong supplementary SC.


## 4. Class server: interfaces/impl, queries, entities

Owner ports được implement tại module có dữ liệu; Statistics không inject foreign repositories. Lớp CallerBoundary là workflow/controller thực hiện điều phối, không domain service tầng thấp import Statistics. Các entity source và constructor được giữ đúng; proposed fields/receipts phải bổ sung khi implement. ORM hydration managed entity là implicit.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class RewardWorkflow {
        +applyVote(context PointContext, delta UpvoteDelta) RewardReceipt
        +deduct(context PointContext, action RemovalAction) RewardReceipt
        +restore(context PointContext, removalId UUID) RewardReceipt
      }
    }
    namespace Service {
      class PointsService {
        +applyVote(context PointContext, delta UpvoteDelta) PointsResult
        +deduct(context PointContext, action RemovalAction) PointsResult
        +restore(context PointContext, removalId UUID) PointsResult
      }
      class PointsServiceImpl {
        +applyVote(context PointContext, delta UpvoteDelta) PointsResult
        +deduct(context PointContext, action RemovalAction) PointsResult
        +restore(context PointContext, removalId UUID) PointsResult
      }
      class PointRules {
        +pointsFor(kind ContentKind, votes long) int
      }
      class BadgeService {
        +checkThresholds(userId Long, totalPoints int) List~BadgeAward~
      }
    }
    namespace Repository {
      class RewardOperationRepository {
        +findByEventId(eventId UUID) Optional~RewardOperation~
        +findOriginalDebitForUpdate(removalId UUID) Optional~RewardOperation~
        +save(operation RewardOperation) RewardOperation
      }
    }
    namespace OwnerPorts {
      class AccountService {
        +addPoints(userId Long, amount int) int
      }
      class PostPointCommandService {
        +markPointsDeducted(target ContentRef, amount int, removalId UUID) void
        +reopenAccounting(target ContentRef, removalId UUID) void
      }
      class RewardNotificationService {
        +prepareBadges(userId Long, badges List~BadgeAward~) DeliveryPlan
        +prepareWeekly(closeKey CloseKey, awards AwardBatch) DeliveryPlan
        +dispatchAfterCommit(plan DeliveryPlan) void
      }
    }
    namespace Entities {
      class RewardOperation {
        -id Long nullable
        -eventId UUID
        -target ContentRef
        -beneficiaryId Long
        -kind RewardOperationKind
        -amount int
        -eventAt Instant
        -originalRemovalId UUID nullable
        -resultingTotal int
        -reversedBy UUID nullable
        +RewardOperation(eventId UUID, target ContentRef, beneficiaryId Long, kind RewardOperationKind, amount int, eventAt Instant, originalRemovalId UUID, resultingTotal int)
        +markReversed(eventId UUID) void
      }
    }
    namespace DTO {
      class PointContext {
        +beneficiaryId Long
        +target ContentRef
        +eventId UUID
        +eventAt Instant
        +userLockHeld boolean
        +contentLockHeld boolean
      }
      class PointsResult {
        +applied boolean
        +amount int
        +totalPoints int
        +receiptId Long
      }
    }
    RewardWorkflow --> PointsService
    RewardWorkflow --> BadgeService
    RewardWorkflow --> RewardNotificationService
    PointsServiceImpl ..|> PointsService
    PointsServiceImpl --> RewardOperationRepository
    PointsServiceImpl --> PointRules
    PointsServiceImpl --> AccountService
    PointsServiceImpl --> PostPointCommandService
    RewardOperationRepository --> RewardOperation
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed DTO, HTTP/trigger và query mapping

Không HTTP điểm thủ công. StatisticsService.applyUpvoteDelta trong Post design là facade tương thích tới PointsService, không nguồn ledger khác. PointContext do workflow cấp sau User→Content locks; actual add Post+2, Comment+1, withdrawal trừ đúng phần đã cộng. Post owner giữ các guard self/visibility/Private/lock/feature flag. Upvote source chưa có active flag, không bịa cột hiện có.

Debit trực tiếp: Post self-delete chỉ khi Đã xóa hẳn, Comment self-delete ngay, staff hide vi phạm ngay, AI high comment ngay, medium comment chỉ khi kết luận vi phạm. Parent/group hide/delete, leave/kick, Group Mod removal giữ điểm. Count effective upvotes tại lúc trừ×weight, owner Post gán isPointsDeducted/deductedPoints cùng transaction. Comment chỉ có isPointsDeducted trong source; amount được giữ ở receipt.

Restore chỉ POST removal được appeal accepted: hoàn stored debit của originalRemovalId, không đếm stars hiện tại, không hoàn comment hoặc Post self-final-delete. Replay cùng event trả receipt cũ; original debit đã reversed không cộng lại. Multi-cycle removals và withdrawal trong retained staff context còn GAP003, không tự cho phép rút0, tạo âm hoặc clamp để che lỗi.

RewardOperation là schema đề xuất, source Statistics hiện chỉ5 entity. Unique sourceEventId, inverse original debit và indexes cần review. Constructor8 args trong UML thuộc proposed class. Giữ effectiveAt của upvote và changedAt withdrawal riêng. DR-POST-UPVOTE-HISTORY phải thống nhất canonical Statistics receipt, không gen thêm Post.UpvoteChange làm ledger độc lập.

## 6. Thực thi, mutation, transaction, failure và trade-off

Outer workflow prelock đủ User IDs tăng dần rồi Content/Upvote qua owner, mở REQUIRED transaction cho account/content/receipt/badge/Notification DB. PointsService không lấy User write lock muộn sau content. AccountService.addPoints trả tổng mới tức thời; intermediate dùng long và kiểm overflow trước commit, không silent wrap.

Receipt lookup kiểm type/target/beneficiary khi replay. New actual result mới update User; giảm tổng không revoke badge hoặc sửa board đã chốt. Mọi positive increase kể cả hoàn điểm phải check tất cả badge thiếu. Notification upvote chỉ workflow caller phát một sự kiện vào M07; PointsService không tạo bản thứ hai. New badge notices không có email hoặc milestone notice riêng.

DB failure rollback toàn command; final receipt sau commit. SSE sau commit best effort, retry unknown dùng same eventId không toggle/addPoints lần nữa. Không eventbus/outbox/@Async khác ADR. Transaction/dedup là technical proposal cho GAP006, không tự đóng source.

Ledger tăng schema nhưng giữ replay/original-action evidence qua restart. In-memory dedup và tính restore từ current stars đơn giản hơn nhưng sai dữ liệu. History storage không tự quyết late-cutoff policy GAP002.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant RewardWorkflow as RewardWorkflow
    participant PointsService as PointsService
    participant RewardOperationRepository as RewardOperationRepository
    participant PointRules as PointRules
    participant AccountService as AccountService
    participant RewardOperation as RewardOperation
    participant BadgeService as BadgeService
    participant RewardNotificationService as RewardNotificationService
    RewardWorkflow->>PointsService: applyVote(context,delta)
    PointsService->>RewardOperationRepository: findByEventId(eventId)
    RewardOperationRepository-->>PointsService: Optional RewardOperation
    opt new actual eligible transition
    PointsService->>PointRules: pointsFor(kind,oneVote)
    PointRules-->>PointsService: absolute weight
    PointsService->>AccountService: addPoints(userId,signedAmount)
    AccountService-->>PointsService: totalPoints
    PointsService->>RewardOperation: RewardOperation(eventId,target,userId,kind,amount,eventAt,originalRemovalId,total)
    PointsService->>RewardOperationRepository: save(operation)
    RewardOperationRepository-->>PointsService: RewardOperation
    end
    PointsService-->>RewardWorkflow: PointsResult
    opt applied and amount positive
    RewardWorkflow->>BadgeService: checkThresholds(userId,totalPoints)
    BadgeService-->>RewardWorkflow: new BadgeAwards
    RewardWorkflow->>RewardNotificationService: prepareBadges(userId,badges)
    RewardNotificationService-->>RewardWorkflow: DeliveryPlan
    end
    RewardWorkflow->>RewardWorkflow: commit required writes
    RewardWorkflow->>RewardNotificationService: dispatchAfterCommit(plan)
```

[![Sequence — vote-points-sequence](diagrams/vote-points-sequence.svg)](diagrams/vote-points-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Workflow đã có actual transition hợp lệ và owner locks; no-change hoặc caller rejection không được đến bước cộng điểm.

2. Own receipt lookup theo stable source event, không query foreign upvote SQL.

3. Existing matching receipt là replay, trả lại không đi nhánh update/badge/notify; mismatch là integrity error.

4. Tính Post2/Comment1, lấy dấu theo actual add/withdraw; không amount do FE tự khai.

5. Policy code trả trọng số, không đổi theo warning hoặc vị trí leaderboard.

6. User owner cập nhật tổng dưới lock đã được preplan; failure rollback command.

7. Tổng mới dùng ngay để kiểm badge, không đợi hourly calculation.

8. Dựng proposed receipt8 args; không gọi constructor này như source đã có và không tạo ledger thứ hai ở Post.

9. Lưu receipt cùng account/content transaction; unique violation không được catch rồi tiếp tục rollback-only transaction.

10. Save có identity nhưng chưa là outer commit.

11. Internal result cho workflow, chưa final success; replay/applied/amount quyết bước thưởng tiếp.

12. Mọi actual tăng tổng, kể cả restore, phải kiểm mọi threshold chưa có.

13. Chỉ new rows làm notification input, không phát lại earned cũ.

14. Notification owner persist từng new badge notice cùng transaction, không email/milestone riêng.

15. Plan cho after-commit dispatch, chưa giao tới thiết bị.

16. Account/content/receipt/badge/notices phải commit đủ trước final response.

17. SSE sau commit; delivery error không tạo thêm point transition khi retry.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant RewardWorkflow as RewardWorkflow
    participant PointsService as PointsService
    participant RewardOperationRepository as RewardOperationRepository
    participant PointRules as PointRules
    participant PostPointCommandService as PostPointCommandService
    participant AccountService as AccountService
    participant RewardOperation as RewardOperation
    RewardWorkflow->>PointsService: deduct(context,action)
    PointsService->>RewardOperationRepository: findByEventId(eventId)
    RewardOperationRepository-->>PointsService: Optional RewardOperation
    opt new direct debit and not already deducted
    PointsService->>PointRules: pointsFor(kind,effectiveVoteCount)
    PointRules-->>PointsService: deductedAmount
    PointsService->>PostPointCommandService: markPointsDeducted(target,amount,removalId)
    PointsService->>AccountService: addPoints(userId,negativeAmount)
    AccountService-->>PointsService: totalPoints
    PointsService->>RewardOperation: RewardOperation(eventId,target,userId,kind,amount,eventAt,originalRemovalId,total)
    PointsService->>RewardOperationRepository: save(operation)
    RewardOperationRepository-->>PointsService: RewardOperation
    end
    PointsService-->>RewardWorkflow: PointsResult
```

[![Sequence — deduct-points-sequence](diagrams/deduct-points-sequence.svg)](diagrams/deduct-points-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Caller xác định direct cause, exact removal identity và effective vote count dưới content lock.

2. Chống replay cùng event và kiểm accounting state, không suy từ việc content đang ẩn.

3. Existing matching receipt không trừ nữa; indirect cause không đi nhánh debit.

4. Tính đúng vote hiệu lực tại thời điểm trừ, không dùng total hoặc board snapshot.

5. 0 vote có thể amount0 nhưng accounting transition vẫn cần giữ đúng source.

6. Post owner gán flag và Post.deductedPoints; Comment không bị bịa deductedPoints column.

7. User trừ một lần, không revoke badge hoặc sửa board đã chốt.

8. Tổng sau debit được đưa vào receipt, không award khi amount âm.

9. Service dựng debit receipt proposed8 args sau amount/account result, ghi đúng direct removal identity và tổng mới trước persistence.

10. Dựng debit receipt như factory của lớp RewardOperation rồi save cùng transaction; lỗi rollback flags/account.

11. Save chưa commit, caller còn quản lý các writes bắt buộc khác.

12. Caller chỉ trả final sau commit; nhánh multi-removal/withdraw retained còn GAP003.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant RewardWorkflow as RewardWorkflow
    participant PointsService as PointsService
    participant RewardOperationRepository as RewardOperationRepository
    participant RewardOperation as RewardOperation
    participant PostPointCommandService as PostPointCommandService
    participant AccountService as AccountService
    participant BadgeService as BadgeService
    RewardWorkflow->>PointsService: restore(context,removalId)
    PointsService->>RewardOperationRepository: findOriginalDebitForUpdate(removalId)
    RewardOperationRepository-->>PointsService: Optional debit
    opt eligible original debit not reversed
    PointsService->>AccountService: addPoints(userId,storedAmount)
    AccountService-->>PointsService: totalPoints
    PointsService->>PostPointCommandService: reopenAccounting(target,removalId)
    PointsService->>RewardOperation: markReversed(eventId)
    PointsService->>RewardOperation: RewardOperation(eventId,target,userId,RESTORE,amount,eventAt,originalRemovalId,total)
    PointsService->>RewardOperationRepository: save(debit)
    RewardOperationRepository-->>PointsService: debit
    PointsService->>RewardOperationRepository: save(restoreReceipt)
    RewardOperationRepository-->>PointsService: RewardOperation
    end
    PointsService-->>RewardWorkflow: PointsResult
    opt actual positive restore
    RewardWorkflow->>BadgeService: checkThresholds(userId,totalPoints)
    BadgeService-->>RewardWorkflow: new BadgeAwards
    end
```

[![Sequence — restore-points-sequence](diagrams/restore-points-sequence.svg)](diagrams/restore-points-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Chỉ Post appeal accepted gọi, đúng original removal/beneficiary; không endpoint hoàn tay.

2. Own query khóa đúng debit, không tính lại bằng current upvote hoặc mọi sanction cùng case.

3. Missing/mismatch là dependency failure; đã reversed không tăng tổng lần nữa.

4. Hoàn đúng amount đã ghi, không chuyển thành upvote mới của tuần hiện tại.

5. Tổng mới có thể vượt nhiều mốc badge cùng lúc.

6. Post owner mở lại accounting theo restoration hợp lệ; không restore comment hoặc vượt lớp xử lý chồng.

7. Ghi inverse identity để cùng debit không hoàn hai lần; multi-cycle semantics vẫn chưa tự chốt.

8. Tạo inverse receipt mới bằng proposed constructor 8 args, amount lấy stored debit, giữ originalRemovalId; đây khác existing debit vừa markReversed.

9. Lưu managed original debit đã markReversed; không gọi constructor hydrate cho row cũ.

10. Existing debit lưu trong cùng transaction, chưa commit.

11. Lưu inverse receipt mới, unique original-debit inverse bảo vệ cùng khoản hoàn; failure rollback cả account và debit marker.

12. Identity không là commit acknowledgement.

13. Actual positive result mới check/notify badge rồi commit như vote sequence.

14. Hoàn điểm cũng check tất cả badge thiếu.

15. Workflow persist notices và commit required writes trước final receipt; không phát milestone notice khác.

<!-- sequence-steps:authored:end -->

## 8. Main, alternate và terminal nguồn

Các SC mô tả đầy đủ hành trình iShare. Nhánh thuộc User/Post/Topic/Administration/Notification được giữ để kiểm tích hợp, không giao Statistics tự làm lại nghiệp vụ owner. Không tách các command nội bộ thành journey mới.

### SC-M12-001

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Cường bấm upvote trên P1 của An. | P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT | M2 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| M2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. | P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại | END:SUCCESS | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Bài P1 có upvote hiệu lực của Cường nên lần bấm là rút | E1.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E2 | user-choice | M1 | Bình luận C1 chưa có upvote hiệu lực của Cường | E2.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E3 | user-choice | M1 | Bình luận C1 có upvote hiệu lực của Cường nên lần bấm là rút | E3.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E4 | user-choice | M1 | Cường bấm tiếp sau khi đã rút ở thời điểm cũ | E4.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E5 | user-choice | M1 | Một chu kỳ bật→rút→bật, mỗi lượt được actor chủ động bấm | E5.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-26 |
| E6 | system | M1 | Cường HEAVY vẫn đánh giá bài viết | E6.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E7 | system | M1 | Bài cha chỉ Khóa bình luận, yêu cầu upvote P1 không thuộc Khóa toàn bộ | E7.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E8 | system | M1 | Cường HEAVY vẫn đánh giá bình luận | E8.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E9 | system | M1 | Bài cha chỉ Khóa bình luận, yêu cầu upvote C1 không thuộc Khóa toàn bộ | E9.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E10 | system | M1 | An cố tự upvote P1 | E10.1 | FR-M12-01.07, FR-M12-01.06, BR-M12-03 |
| E11 | system | M1 | Upvote mới trên P1 khi bài cha Khóa toàn bộ | E11.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E12 | system | M1 | Rút trên P1 khi bài cha Khóa toàn bộ | E12.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E13 | system | M1 | P1 Đã xóa trước khi xử lý yêu cầu | E13.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E14 | system | M1 | P1 Bị ẩn trước khi xử lý yêu cầu | E14.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E15 | system | M1 | An cố tự upvote C1 | E15.1 | FR-M12-01.07, FR-M12-01.06, BR-M12-03 |
| E16 | system | M1 | Upvote mới trên C1 khi bài cha Khóa toàn bộ | E16.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E17 | system | M1 | Rút trên C1 khi bài cha Khóa toàn bộ | E17.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M03-14.06 |
| E18 | system | M1 | C1 Đã xóa trước khi xử lý yêu cầu | E18.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E19 | system | M1 | C1 Bị ẩn trước khi xử lý yêu cầu | E19.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, BR-M12-08 |
| E20 | user-choice | M1 | Đánh giá bài nhóm Public, Cường người ngoài nhóm | E20.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |
| E21 | user-choice | M1 | Đánh giá bài nhóm Private, Cường thành viên nhóm | E21.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |
| E22 | system | M2 | P1 thuộc Private, Cường không thành viên kể cả vừa Public→Private sau lần tải | E22.1 | FR-M12-01.11, BR-M12-04, FR-M11-02.03, FR-M11-03.07 |
| E23 | system | M2 | P1 thuộc nhóm Bị khóa | E23.1 | FR-M11-16.04 |
| E24 | system | M2 | P1 thuộc nhóm có cờ Group Tắt và Cường không ADMIN | E24.1 | FR-M11-17.08 |
| E25 | system | M2 | Tài khoản người thao tác chuyển BANNED | E25.1 | FR-M01-05.06 |
| E26 | system | M2 | Một trong các lượt đã cho An trước đây thuộc tài khoản nay DELETED | E26.1 | FR-M12-01.01, FR-M12-01.03, FR-M12-01.13, FR-M12-02.01, FR-M12-02.04, BR-M12-05, BR-M12-07, FR-M01-12.09, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E27 | system | M1 | Post Star mới làm tổng 23→25 vượt mốc 25 | E27.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E28 | system | M1 | Post Star mới làm tổng 99→101 vượt mốc 100 | E28.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E29 | system | M1 | Post Star mới làm tổng 299→301 vượt mốc 300 | E29.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E30 | system | M1 | Post Star mới làm tổng 599→601 vượt mốc 600 | E30.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E31 | system | M1 | Post Star mới làm tổng 999→1001 vượt mốc 1000 | E31.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-11, BR-M12-12, BR-M12-26 |
| E32 | system | M2 | Gamification Tắt và người yêu cầu không ADMIN | E32.1 | FR-M12-08.01, FR-M12-08.02, FR-M12-08.03, FR-M12-08.04, FR-M12-08.05, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.09, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E33 | system | M1 | Tác giả An bị loại khỏi bảng vì HEAVY vẫn nhận điểm khi người khác đánh giá hợp lệ | E33.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |
| E34 | system | M1 | Tác giả An bị loại khỏi bảng vì BANNED vẫn nhận điểm khi người khác đánh giá hợp lệ | E34.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |
| E35 | system | M1 | ACT-001 — Guest yêu cầu upvote. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E35.1 | FR-M12-01.08, BR-M12-04 |
| E36 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; thêm Post Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E36.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E37 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; rút Post Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E37.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E38 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; thêm Comment Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E38.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E39 | system | M1 | ACT-008 — Minh MODERATOR với Gamification Bật; rút Comment Star. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E39.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E40 | system | M1 | ACT-008 — Mod không qua cờ Gamification Tắt. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E40.1 | FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E41 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; thêm Post Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E41.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E42 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; rút Post Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E42.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E43 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; thêm Comment Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E43.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E44 | system | M1 | ACT-007 — Hòa ADMIN với Gamification Tắt; rút Comment Star. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E44.1 | FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E45 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìtự upvote. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E45.1 | FR-M12-01.07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E46 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìbài cha Khóa toàn bộ. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E46.1 | FR-M12-01.10, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E47 | system | M1 | ACT-007 — ADMIN qua cờ nhưng bị chặn vìnhóm Private mình không thành viên. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E47.1 | FR-M12-01.11, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E1

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E1.1 | ACT-002 | Cường bấm lại upvote hiệu lực của mình trên P1 của An. — P1/An; Post Star; đã có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E1.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E1.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E2

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E2.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E2.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E2.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E3

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E3.1 | ACT-002 | Cường bấm lại upvote hiệu lực của mình trên C1 của An. — C1/An; Comment Star; đã có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E3.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E3.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E4

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E4.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; lượt cũ đã rút từ 01/11, không còn hiệu lực; thời điểm lượt mới=T, không dùng mốc 01/11 — E4.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E4.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E5

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E5.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E5.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E5.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — E5.3 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E5.3 | ACT-002 | Cường bấm lại để rút chính upvote P1 vừa có hiệu lực. — T1=10:01; P1 count4; An 12; cùng Cường/P1; chưa đổi quyền — E5.4 — FR-M12-01.02 |
| E5.4 | SYSTEM | Hệ thống kiểm lại quyền nội dung/cờ, rút lượt Cường: count4→3, tổng An 12→10 ngay. Gửi sự kiện rút cho M07, không đổi thông báo đã tạo lúc 10:00. — P1 state Đã rút; count3; An 10; thông báo10:00 giữ — E5.5 — FR-M12-01.02, FR-M12-01.13, FR-M12-02.03, BR-M12-02, BR-M12-07, BR-M12-26, FR-M07-02.19, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |
| E5.5 | ACT-002 | Cường bấm tiếp để upvote lại P1. — T2=10:02; P1 count3; An 10; không hiệu lực của Cường — E5.6 — FR-M12-01.01 |
| E5.6 | SYSTEM | Hệ thống kiểm quyền, ghi một lượt Có hiệu lực tại10:02, count3→4 và tổng An 10→12 ngay; không dùng timestamp10:00 cho lượt mới. Gửi sự kiện M07; upvote lại cùng người/cùng cửa sổ10:00–trước 10:05 không đếm thêm một người hoặc mở lại cửa sổ. Trả kết quả bật. — P1 state Có hiệu lực; effective At10:02; count4; An 12; cùng cửa sổ M07 không thêm người — END:SUCCESS — FR-M12-01.01, FR-M12-01.03, FR-M12-01.13, FR-M12-02.01, BR-M12-02, BR-M12-07, BR-M12-26, BR-M07-05, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E6

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E6.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=HEAVY — E6.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E6.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E7

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E7.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa bình luận; mức cảnh cáo người thao tác=LIGHT — E7.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E7.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E8

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E8.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=HEAVY — E8.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E8.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E9

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E9.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa bình luận; mức cảnh cáo người thao tác=LIGHT — E9.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E9.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E10

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E10.1 | ACT-002 | An gửi upvote cho P1 của mình. — actor U-A=author U-A; nội dung còn hiển thị; Gamification=true — E10.2 — FR-M12-01.07 |
| E10.2 | SYSTEM | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. — Count/điểm giữ; không có self-vote — END:REJECTED — FR-M12-01.06, FR-M12-01.07, BR-M12-03 |

#### SC-M12-001/E11

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E11.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa toàn bộ; mức cảnh cáo người thao tác=LIGHT — E11.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E11.2 | SYSTEM | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. — P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu — END:REJECTED — FR-M12-01.10, BR-M12-04, FR-M03-14.06 |

#### SC-M12-001/E12

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E12.1 | ACT-002 | Cường bấm lại upvote hiệu lực của mình trên P1 của An. — P1/An; Post Star; đã có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa toàn bộ; mức cảnh cáo người thao tác=LIGHT — E12.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E12.2 | SYSTEM | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. — P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu — END:REJECTED — FR-M12-01.10, BR-M12-04, FR-M03-14.06 |

#### SC-M12-001/E13

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E13.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; P1 hiện Đã xóa không còn hiển thị với Cường — E13.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E13.2 | SYSTEM | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. — Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm — END:REJECTED — FR-M12-01.12, BR-M12-04, BR-M12-08 |

#### SC-M12-001/E14

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E14.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; P1 hiện Bị ẩn không còn hiển thị với Cường — E14.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E14.2 | SYSTEM | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. — Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm — END:REJECTED — FR-M12-01.12, BR-M12-04, BR-M12-08 |

#### SC-M12-001/E15

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E15.1 | ACT-002 | An gửi upvote cho C1 của mình. — actor U-A=author U-A; nội dung còn hiển thị; Gamification=true — E15.2 — FR-M12-01.07 |
| E15.2 | SYSTEM | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. — Count/điểm giữ; không có self-vote — END:REJECTED — FR-M12-01.06, FR-M12-01.07, BR-M12-03 |

#### SC-M12-001/E16

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E16.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa toàn bộ; mức cảnh cáo người thao tác=LIGHT — E16.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E16.2 | SYSTEM | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. — P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu — END:REJECTED — FR-M12-01.10, BR-M12-04, FR-M03-14.06 |

#### SC-M12-001/E17

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E17.1 | ACT-002 | Cường bấm lại upvote hiệu lực của mình trên C1 của An. — C1/An; Comment Star; đã có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Khóa toàn bộ; mức cảnh cáo người thao tác=LIGHT — E17.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E17.2 | SYSTEM | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. — P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu — END:REJECTED — FR-M12-01.10, BR-M12-04, FR-M03-14.06 |

#### SC-M12-001/E18

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E18.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; C1 hiện Đã xóa không còn hiển thị với Cường — E18.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E18.2 | SYSTEM | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. — Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm — END:REJECTED — FR-M12-01.12, BR-M12-04, BR-M12-08 |

#### SC-M12-001/E19

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E19.1 | ACT-002 | Cường bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Cường; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; C1 hiện Bị ẩn không còn hiển thị với Cường — E19.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E19.2 | SYSTEM | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. — Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm — END:REJECTED — FR-M12-01.12, BR-M12-04, BR-M12-08 |

#### SC-M12-001/E20

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E20.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=Public, Cường người ngoài nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E20.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E20.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Public, Cường người ngoài nhóm. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |

#### SC-M12-001/E21

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E21.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=Private, Cường thành viên nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E21.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E21.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Private, Cường thành viên nhóm. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M11-03.08, FR-M11-03.13 |

#### SC-M12-001/E22

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E22.1 | SYSTEM | Hệ thống kiểm quyền nhóm hiện tại và từ chối; bản P1 đã tải công khai không cấp quyền tương tác mới. — P1 nhóm Private; U-C ngoài nhóm; count3/An 10 giữ — END:REJECTED — FR-M12-01.11, BR-M12-04, FR-M11-02.03, FR-M11-03.07 |

#### SC-M12-001/E23

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E23.1 | SYSTEM | Hệ thống từ chối tương tác vote của nhóm Bị khóa, kể cả người có vai trò quản trị nhóm; không tạo lượt/điểm mới. — Nhóm Bị khóa; P1 vẫn có thể đọc theo quyền, không upvote mới — END:REJECTED — FR-M11-16.04 |

#### SC-M12-001/E24

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E24.1 | SYSTEM | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau” theo cờ Group dù Gamification vẫn Bật. Không ghi upvote/điểm. — Gamification=true; Group=false; Cường USER; count3/An 10 giữ — END:REJECTED — FR-M11-17.08 |

#### SC-M12-001/E25

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E25.1 | SYSTEM | Hệ thống áp M01, từ chối thao tác thường của tài khoản BANNED; HEAVY có quyền vote không có nghĩa BANNED được vote. — Người thao tác BANNED; yêu cầu không hợp lệ; count/điểm giữ — END:REJECTED — FR-M01-05.06 |

#### SC-M12-001/E26

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E26.1 | SYSTEM | Hệ thống kiểm quyền Cường/nội dung bình thường; giữ3 Post Star cũ gồm một lượt không còn ghi người cho do DELETED, thêm lượt Cường tại T: P1 count3→4, An 10→12. Không xóa lượt/điểm của người đã xóa, không khôi phục danh tính người cho; gửi sự kiện mới của Cường cho M07 và trả trạng thái. — P1 count4; An 12; lượt cũ DELETED vẫn tính nhưng không ghi người cho; new Cường/T — END:SUCCESS — FR-M12-01.01, FR-M12-01.03, FR-M12-01.13, FR-M12-02.01, FR-M12-02.04, BR-M12-05, BR-M12-07, FR-M01-12.09, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E27

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E27.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1 của An; count3; Cường chưa vote; tổng trước=23 gồm phần P1 và nội dung khác đang tính; huy hiệu ngưỡng 25 chưa có; quyền/cờ bình thường — E27.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E27.2 | SYSTEM | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 23→25. AUT003 trao huy hiệu Người mới nổi chưa có vì đạt ngưỡng 25, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. — P1 Có hiệu lực/count4; An=25; Người mới nổi ngày đầu11/11/2026; recipient An — END:SUCCESS — FR-M12-01.01, FR-M12-01.13, FR-M12-02.01, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-07, BR-M12-11, BR-M12-12, BR-M12-26, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E28

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E28.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1 của An; count3; Cường chưa vote; tổng trước=99 gồm phần P1 và nội dung khác đang tính; huy hiệu ngưỡng 100 chưa có; quyền/cờ bình thường — E28.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E28.2 | SYSTEM | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 99→101. AUT003 trao huy hiệu Cây bút triển vọng chưa có vì đạt ngưỡng 100, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. — P1 Có hiệu lực/count4; An=101; Cây bút triển vọng ngày đầu11/11/2026; recipient An — END:SUCCESS — FR-M12-01.01, FR-M12-01.13, FR-M12-02.01, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-07, BR-M12-11, BR-M12-12, BR-M12-26, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E29

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E29.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1 của An; count3; Cường chưa vote; tổng trước=299 gồm phần P1 và nội dung khác đang tính; huy hiệu ngưỡng 300 chưa có; quyền/cờ bình thường — E29.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E29.2 | SYSTEM | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 299→301. AUT003 trao huy hiệu Cây bút tích cực chưa có vì đạt ngưỡng 300, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. — P1 Có hiệu lực/count4; An=301; Cây bút tích cực ngày đầu11/11/2026; recipient An — END:SUCCESS — FR-M12-01.01, FR-M12-01.13, FR-M12-02.01, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-07, BR-M12-11, BR-M12-12, BR-M12-26, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E30

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E30.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1 của An; count3; Cường chưa vote; tổng trước=599 gồm phần P1 và nội dung khác đang tính; huy hiệu ngưỡng 600 chưa có; quyền/cờ bình thường — E30.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E30.2 | SYSTEM | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 599→601. AUT003 trao huy hiệu Chuyên gia cộng đồng chưa có vì đạt ngưỡng 600, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. — P1 Có hiệu lực/count4; An=601; Chuyên gia cộng đồng ngày đầu11/11/2026; recipient An — END:SUCCESS — FR-M12-01.01, FR-M12-01.13, FR-M12-02.01, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-07, BR-M12-11, BR-M12-12, BR-M12-26, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E31

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E31.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1 của An; count3; Cường chưa vote; tổng trước=999 gồm phần P1 và nội dung khác đang tính; huy hiệu ngưỡng 1000 chưa có; quyền/cờ bình thường — E31.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E31.2 | SYSTEM | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 999→1001. AUT003 trao huy hiệu Huyền thoại iShare chưa có vì đạt ngưỡng 1000, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. — P1 Có hiệu lực/count4; An=1001; Huyền thoại iShare ngày đầu11/11/2026; recipient An — END:SUCCESS — FR-M12-01.01, FR-M12-01.13, FR-M12-02.01, FR-M12-03.01, FR-M12-03.02, FR-M12-03.05, FR-M12-03.10, FR-M12-03.12, BR-M12-07, BR-M12-11, BR-M12-12, BR-M12-26, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E32

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E32.1 | SYSTEM | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; nút upvote/lối vào bảng vẫn hiện, số upvote/điểm/thành tích/nhãn vẫn hiện theo quyền. Không ghi nhận lần bấm hoặc mở bảng thành công. Dữliệu và tác vụ nền vẫn chạy; bật lại không bù yêu cầu bịtừ chối. — Gamification=false; không ADMIN; yêu cầu hiện tại bị chặn — END:REJECTED — FR-M12-08.01, FR-M12-08.02, FR-M12-08.03, FR-M12-08.04, FR-M12-08.05, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.09, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |

#### SC-M12-001/E33

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E33.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; tác giả An hiện HEAVY nhưng P1 vẫn hiển thị bình thường; Cường ACTIVE, khác người bị loại — E33.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E33.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang HEAVY, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Không công bố mức cảnh cáo của An trên nội dung; loại khỏi bảng không là loại khỏi Trending. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |

#### SC-M12-001/E34

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E34.1 | ACT-002 | Cường bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Cường; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT; tác giả An hiện BANNED nhưng P1 vẫn hiển thị bình thường; Cường ACTIVE, khác người bị loại — E34.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E34.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang BANNED, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Nhãn Tài khoản đã bị khóa được cung cấp tại tên An nếu được owner hiển thị, không tự ẩn P1 vì ban. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05, FR-M12-04.19, FR-M12-07.01, FR-M12-07.02, BR-M12-20, BR-M12-27, FR-M14-01.06 |

#### SC-M12-001/E35

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E35.1 | ACT-001 | Guest bấm upvote P1 của An. — Guest chưa đăng nhập; P1 còn hiển thị/cờ Bật — E35.2 — FR-M12-01.08 |
| E35.2 | SYSTEM | Hệ thống từ chối vì chưa đăng nhập; không upvote hoặc cộng điểm, không tự tạo phiên M01. — P1 count3/An 10 giữ; chưa có lượt mới — END:REJECTED — FR-M12-01.08, BR-M12-04 |

#### SC-M12-001/E36

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E36.1 | ACT-008 | Minh bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Minh; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E36.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E36.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E37

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E37.1 | ACT-008 | Minh bấm lại upvote hiệu lực của mình trên P1 của An. — P1/An; Post Star; đã có hiệu lực của Minh; count=3; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E37.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E37.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E38

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E38.1 | ACT-008 | Minh bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Minh; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E38.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E38.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E39

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E39.1 | ACT-008 | Minh bấm lại upvote hiệu lực của mình trên C1 của An. — C1/An; Comment Star; đã có hiệu lực của Minh; count=4; total An=10; T; cờ Gamification=True; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E39.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E39.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E40

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E40.1 | ACT-008 | Minh bấm upvote P1. — MODERATOR; Gamification=false; quyền nội dung đủ — E40.2 — FR-M12-08.01 |
| E40.2 | SYSTEM | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; Mod không được miễn cờ. — Không lượt/điểm mới — END:REJECTED — FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E41

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E41.1 | ACT-007 | Hòa bấm upvote trên P1 của An. — P1/An; Post Star; chưa có hiệu lực của Hòa; count=3; total An=10; T; cờ Gamification=False; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E41.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E41.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E42

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E42.1 | ACT-007 | Hòa bấm lại upvote hiệu lực của mình trên P1 của An. — P1/An; Post Star; đã có hiệu lực của Hòa; count=3; total An=10; T; cờ Gamification=False; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E42.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E42.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E43

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E43.1 | ACT-007 | Hòa bấm upvote trên C1 của An. — C1/An; Comment Star; chưa có hiệu lực của Hòa; count=4; total An=10; T; cờ Gamification=False; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E43.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E43.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. — C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E44

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E44.1 | ACT-007 | Hòa bấm lại upvote hiệu lực của mình trên C1 của An. — C1/An; Comment Star; đã có hiệu lực của Hòa; count=4; total An=10; T; cờ Gamification=False; nhóm=không nhóm; mức khóa bài cha=Không khóa; mức cảnh cáo người thao tác=LIGHT — E44.2 — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |
| E44.2 | SYSTEM | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. — C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại — END:SUCCESS — FR-M12-01.01, FR-M12-01.02, FR-M12-01.03, FR-M12-01.04, FR-M12-01.05, FR-M12-01.06, FR-M12-01.07, FR-M12-01.08, FR-M12-01.09, FR-M12-01.10, FR-M12-01.11, FR-M12-01.12, FR-M12-01.13, FR-M12-02.01, FR-M12-02.02, FR-M12-02.03, FR-M12-02.18, BR-M12-01, BR-M12-02, BR-M12-03, BR-M12-04, BR-M12-05, BR-M12-07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

#### SC-M12-001/E45

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E45.1 | ACT-007 | Hòa yêu cầu upvote vớiđiều kiện tự upvote. — Gamification=false; ADMIN; tự upvote — E45.2 — FR-M12-01.07 |
| E45.2 | SYSTEM | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện tự upvote; không đặc quyền nội dung/self-vote. — Không lượt/điểm mới — END:REJECTED — FR-M12-01.07, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E46

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E46.1 | ACT-007 | Hòa yêu cầu upvote vớiđiều kiện bài cha Khóa toàn bộ. — Gamification=false; ADMIN; bài cha Khóa toàn bộ — E46.2 — FR-M12-01.10 |
| E46.2 | SYSTEM | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện bài cha Khóa toàn bộ; không đặc quyền nội dung/self-vote. — Không lượt/điểm mới — END:REJECTED — FR-M12-01.10, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### SC-M12-001/E47

| Step | Actor | Hành động/data/expected outcome nguồn |
|---|---|---|
| E47.1 | ACT-007 | Hòa yêu cầu upvote vớiđiều kiện nhóm Private mình không thành viên. — Gamification=false; ADMIN; nhóm Private mình không thành viên — E47.2 — FR-M12-01.11 |
| E47.2 | SYSTEM | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện nhóm Private mình không thành viên; không đặc quyền nội dung/self-vote. — Không lượt/điểm mới — END:REJECTED — FR-M12-01.11, FR-M12-08.01, FR-M12-08.02, FR-M12-08.06, FR-M12-08.07, FR-M12-08.08, FR-M12-08.10, BR-M12-28, FR-M10-12.04, FR-M10-12.08 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E1.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E2.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E3.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E4.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E5.6 | SUCCESS | Hệ thống kiểm quyền, ghi một lượt Có hiệu lực tại10:02, count3→4 và tổng An 10→12 ngay; không dùng timestamp10:00 cho lượt mới. Gửi sự kiện M07; upvote lại cùng người/cùng cửa sổ10:00–trước 10:05 không đếm thêm một người hoặc mở lại cửa sổ. Trả kết quả bật. Dữ liệu kết quả theo bước: P1 state Có hiệu lực; effective At10:02; count4; An 12; cùng cửa sổ M07 không thêm người |
| E6.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E7.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E8.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E9.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E10.2 | REJECTED | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. Dữ liệu kết quả theo bước: Count/điểm giữ; không có self-vote |
| E11.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E12.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; P1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E13.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm |
| E14.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì P1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm |
| E15.2 | REJECTED | Hệ thống từ chối tự upvote, không đổi count/điểm hoặc phát sự kiện upvote. Nút trên nội dung của chính người xem phải ẩn hoặc tắt nhưng yêu cầu vẫn bị kiểm. Dữ liệu kết quả theo bước: Count/điểm giữ; không có self-vote |
| E16.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E17.2 | REJECTED | Hệ thống kiểm bài cha đang Khóa toàn bộ và từ chối cả upvote mới/rút, trên bài và mọi bình luận. Không dùng quyền đọc bình luận cũ để vượt khóa. Dữ liệu kết quả theo bước: P1 Khóa toàn bộ; C1; upvote/counter/điểm giữ theo snapshot ban đầu |
| E18.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Đã xóa; không lượt upvote mới hoặc điểm do lần bấm |
| E19.2 | REJECTED | Hệ thống kiểm lại quyền nội dung và từ chối vì C1 không còn hiển thị; không tạo upvote/cập nhật điểm từ yêu cầu này. Tình trạng điểm đã được trừ hay giữ do nguyên nhân nội dung thuộc AUT001, không suy từ lần bấm bị chặn. Dữ liệu kết quả theo bước: Nội dung Bị ẩn; không lượt upvote mới hoặc điểm do lần bấm |
| E20.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Public, Cường người ngoài nhóm. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E21.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Quyền nhóm đã kiểm: Private, Cường thành viên nhóm. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E22.1 | REJECTED | Hệ thống kiểm quyền nhóm hiện tại và từ chối; bản P1 đã tải công khai không cấp quyền tương tác mới. Dữ liệu kết quả theo bước: P1 nhóm Private; U-C ngoài nhóm; count3/An 10 giữ |
| E23.1 | REJECTED | Hệ thống từ chối tương tác vote của nhóm Bị khóa, kể cả người có vai trò quản trị nhóm; không tạo lượt/điểm mới. Dữ liệu kết quả theo bước: Nhóm Bị khóa; P1 vẫn có thể đọc theo quyền, không upvote mới |
| E24.1 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau” theo cờ Group dù Gamification vẫn Bật. Không ghi upvote/điểm. Dữ liệu kết quả theo bước: Gamification=true; Group=false; Cường USER; count3/An 10 giữ |
| E25.1 | REJECTED | Hệ thống áp M01, từ chối thao tác thường của tài khoản BANNED; HEAVY có quyền vote không có nghĩa BANNED được vote. Dữ liệu kết quả theo bước: Người thao tác BANNED; yêu cầu không hợp lệ; count/điểm giữ |
| E26.1 | SUCCESS | Hệ thống kiểm quyền Cường/nội dung bình thường; giữ3 Post Star cũ gồm một lượt không còn ghi người cho do DELETED, thêm lượt Cường tại T: P1 count3→4, An 10→12. Không xóa lượt/điểm của người đã xóa, không khôi phục danh tính người cho; gửi sự kiện mới của Cường cho M07 và trả trạng thái. Dữ liệu kết quả theo bước: P1 count4; An 12; lượt cũ DELETED vẫn tính nhưng không ghi người cho; new Cường/T |
| E27.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 23→25. AUT003 trao huy hiệu Người mới nổi chưa có vì đạt ngưỡng 25, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=25; Người mới nổi ngày đầu11/11/2026; recipient An |
| E28.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 99→101. AUT003 trao huy hiệu Cây bút triển vọng chưa có vì đạt ngưỡng 100, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=101; Cây bút triển vọng ngày đầu11/11/2026; recipient An |
| E29.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 299→301. AUT003 trao huy hiệu Cây bút tích cực chưa có vì đạt ngưỡng 300, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=301; Cây bút tích cực ngày đầu11/11/2026; recipient An |
| E30.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 599→601. AUT003 trao huy hiệu Chuyên gia cộng đồng chưa có vì đạt ngưỡng 600, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=601; Chuyên gia cộng đồng ngày đầu11/11/2026; recipient An |
| E31.2 | SUCCESS | Hệ thống kiểm quyền/cờ, ghi Post Star Cường/T, count3→4, cộng ngay2: tổng 999→1001. AUT003 trao huy hiệu Huyền thoại iShare chưa có vì đạt ngưỡng 1000, ghi ngày11/11/2026; giữ các huy hiệu thấp hơn đã đạt. Cung cấp M07 một sự kiện upvote và một sự kiện đạt huy hiệu tương ứng, không thêm thông báo mốc điểm riêng, không email. Trả upvote mới và cung cấp tổng/thành tích cho M02. Dữ liệu kết quả theo bước: P1 Có hiệu lực/count4; An=1001; Huyền thoại iShare ngày đầu11/11/2026; recipient An |
| E32.1 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; nút upvote/lối vào bảng vẫn hiện, số upvote/điểm/thành tích/nhãn vẫn hiện theo quyền. Không ghi nhận lần bấm hoặc mở bảng thành công. Dữliệu và tác vụ nền vẫn chạy; bật lại không bù yêu cầu bịtừ chối. Dữ liệu kết quả theo bước: Gamification=false; không ADMIN; yêu cầu hiện tại bị chặn |
| E33.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang HEAVY, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Không công bố mức cảnh cáo của An trên nội dung; loại khỏi bảng không là loại khỏi Trending. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E34.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. An là tác giả đang BANNED, vẫn tích điểm; việc bị loại khỏi bảng xếp hạng không chặn nhận điểm từ upvote hợp lệ của Cường. Nhãn Tài khoản đã bị khóa được cung cấp tại tên An nếu được owner hiển thị, không tự ẩn P1 vì ban. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E35.2 | REJECTED | Hệ thống từ chối vì chưa đăng nhập; không upvote hoặc cộng điểm, không tự tạo phiên M01. Dữ liệu kết quả theo bước: P1 count3/An 10 giữ; chưa có lượt mới |
| E36.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E37.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E38.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E39.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E40.2 | REJECTED | Hệ thống từ chối “Hệ thống đang bận, vui lòng thử lại sau”; Mod không được miễn cờ. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E41.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→4, tổng An 10→12. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: P1; state=Có hiệu lực; count=4; total An=12; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E42.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 2 điểm của An vì nội dung Đang tính điểm, số upvote 3→2, tổng An 10→8. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: P1; state=Đã rút; count=2; total An=8; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E43.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 ghi nhận đúng một lượt: Chưa có/Đã rút→Có hiệu lực, thời điểm upvote=T của lượt mới. UC003 cập nhật ngay cộng 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→5, tổng An 10→11. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện upvote cho M07 theo cửa sổ riêng của nội dung; không tạo hai sự kiện do cùng xử lý được mô tả ở nhiều UC. Dữ liệu kết quả theo bước: C1; state=Có hiệu lực; count=5; total An=11; effective At=T; recipient An; M07 gộp theo nguồn; kết quả bảng hiện hành không bị tính lại |
| E44.2 | SUCCESS | Hệ thống mở UC004: cờ Gamification cho phép hoặc ADMIN được qua cờ; UC001 kiểm phiên, người thao tác khác tác giả, nội dung còn hiển thị/tương tác được, bài cha không Khóa toàn bộ, quyền nhóm hiện hành cho phép. HEAVY không tự chặn quyền upvote. UC002 rút lại đúng một lượt: Có hiệu lực→Đã rút. UC003 cập nhật ngay trừ 1 điểm của An vì nội dung Đang tính điểm, số upvote 4→3, tổng An 10→9. Trả trạng thái nút/số upvote mới, cung cấp tổng tức thời cho M02; AUT003 xét huy hiệu chưa đạt nếu đủ mốc, không đợi batch bảng. AUT006 cung cấp một sự kiện rút upvote cho M07; giữ nguyên thông báo đã tạo. Dữ liệu kết quả theo bước: C1; state=Đã rút; count=3; total An=9; thông báo cũ không đổi; kết quả bảng hiện hành không bị tính lại |
| E45.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện tự upvote; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E46.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện bài cha Khóa toàn bộ; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |
| E47.2 | REJECTED | Hệ thống cho ADMIN qua cờ, rồi từ chối theo điều kiện nhóm Private mình không thành viên; không đặc quyền nội dung/self-vote. Dữ liệu kết quả theo bước: Không lượt/điểm mới |

## 9. Automation và FR/BR

### AUT-M12-001


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-001 | M03/M04/M08/M11 báo nội dung bị xóa/gỡ/ẩn hoặc kết luận bình luận AI. | Có nội dung/tác giả/nguyên nhân/thời điểm, các upvote còn hiệu lực, trạng thái tính điểm; không suy chỉ từ việc nội dung không còn hiển thị. | Trừ trực tiếp: bài tự xóa khi Đã xóa hẳn (hết 7 ngày khôi phục của M03); bài bị Mod/Admin ẩn vì vi phạm trừ ngay; bình luận tác giả tự xóa hoặc Mod/Admin ẩn vi phạm trừ ngay; AI ẩn bình luận điểm ≥0.9 trừ ngay; điểm 0.5–<0.9 chỉ trừ lúc staff kết luận vi phạm, không vi phạm không trừ. Số trừ bằng phần upvote hiệu lực tại mốc trừ theo trọng số, ghi số điểm đã trừ cho nội dung/lần gỡ cần hoàn. | Nội dung bị trừ chuyển Đã trừ điểm, không còn tính các upvote trên nó vào tổng và không trừ thêm khi tiếp tục bị xóa/gỡ. Những trường hợp gián tiếp giữ Đang tính điểm/tổng. Điểm cá nhân đổi tức thời, không sửa bảng đã chốt. | Giữ điểm khi bài tự xóa còn trong thời hạn/khôi phục trước Đã xóa hẳn; nhóm bị xóa; tác giả rời/kick; Owner/Group Mod gỡ khỏi nhóm; bình luận ẩn theo bài cha vì bất kỳ lý do. Nội dung đã trừ không trừ lần nữa. Upvote cũ không tạo một khoản âm sai chu kỳ hiện hành. Vẫn chạy khi cờ Gamification tắt. Không dựng actor AI hoặc một chức năng gỡ vi phạm của M12. | FR-M12-02, BR-M12-05, BR-M12-08, BR-M12-09, BR-M12-15, BR-M12-28, FR-M03-17.01, FR-M04-05.01, FR-M08-08.04, FR-M08-07.04, FR-M11-14.07 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-02.08 | Khi bài viết do tác giả tự xóa chuyển sang Đã xóa hẳn (M03), hệ thống phải trừ khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bài và ghi số điểm đã trừ (BR-M12-08, BR-M12-09). |
| FR-M12-02.09 | Nếu bài viết do tác giả tự xóa được khôi phục trước khi chuyển sang Đã xóa hẳn, hệ thống phải không trừ điểm của bài (BR-M12-09). |
| FR-M12-02.10 | Khi Mod hoặc Admin hệ thống gỡ một bài viết vì vi phạm (bài sang Bị ẩn), hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bài và ghi số điểm đã trừ (BR-M12-08, BR-M12-09). |
| FR-M12-02.11 | Khi Mod hoặc Admin hệ thống ẩn một bình luận vì vi phạm, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.14 | Khi nhóm bị Owner xóa, hệ thống phải giữ nguyên điểm của thành viên từ bài viết, bình luận trong nhóm (BR-M12-08). |
| FR-M12-02.15 | Khi một người rời hoặc bị kick khỏi nhóm, hệ thống phải giữ nguyên điểm của người đó từ bài viết, bình luận trong nhóm (BR-M12-08). |
| FR-M12-02.16 | Khi Owner hoặc Group Mod gỡ một bài viết hoặc bình luận khỏi nhóm, hệ thống phải không trừ điểm của tác giả (BR-M12-08). |
| FR-M12-02.17 | Khi một bình luận bị ẩn theo bài cha bị gỡ hoặc bị xóa, hệ thống phải không trừ điểm của tác giả bình luận (BR-M12-08). |
| FR-M12-02.18 | Nếu điểm của một nội dung đã bị trừ, hệ thống phải không cộng vào điểm các upvote trên nội dung đó và không trừ lại lần nữa khi nội dung tiếp tục bị xóa hoặc gỡ (BR-M12-05). |
| FR-M12-02.19 | Khi tác giả tự xóa một bình luận, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.20 | Khi AI tự ẩn một bình luận với điểm quét từ 0,9 trở lên, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.21 | Khi Mod hoặc Admin kết luận một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 là vi phạm, hệ thống phải trừ khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận tại lúc kết luận (BR-M12-09). |
| FR-M12-02.22 | Nếu Mod hoặc Admin kết luận một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 là không vi phạm, hệ thống phải không trừ điểm của bình luận đó (BR-M12-09). |
| BR-M12-08 | Điểm từ upvote của một nội dung bị trừ khi nội dung mất đi do trực tiếp: tác giả tự xóa; Mod hoặc Admin hệ thống gỡ vì vi phạm của chính nội dung đó (bài sang Bị ẩn, bình luận bị Ẩn); AI tự ẩn bình luận với điểm quét từ 0,9; bình luận bị AI ẩn với điểm quét 0,5–< 0,9 được Mod, Admin kết luận vi phạm. Điểm được giữ khi nội dung mất đi gián tiếp: nhóm bị Owner xóa; tác giả rời hoặc bị kick khỏi nhóm; Owner, Group Mod gỡ khỏi nhóm; bình luận bị ẩn theo bài cha bị gỡ hoặc bị xóa vì bất kỳ lý do gì. |
| BR-M12-09 | Thời điểm trừ: bài do tác giả tự xóa bị trừ lúc bài chuyển sang Đã xóa hẳn (M03); bài được khôi phục trước đó thì không bao giờ bị trừ. Bình luận do tác giả tự xóa bị trừ ngay lúc xóa. Nội dung bị Mod, Admin gỡ vì vi phạm, bình luận bị AI ẩn với điểm từ 0,9 bị trừ ngay; bình luận bị AI ẩn với điểm 0,5–< 0,9 bị trừ lúc Mod, Admin kết luận vi phạm, không bị trừ nếu kết luận không vi phạm. Phần trừ là điểm từ các upvote đang có hiệu lực trên nội dung ở thời điểm trừ. |





### AUT-M12-002


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-002 | M09 chấp nhận khiếu nại lần gỡ bài vì vi phạm. | Có quyết định M09 hợp lệ và số điểm đã trừ vì chính lần gỡ đó; nội dung là bài, không bình luận. | Cộng lại đúng số điểm đã ghi của lần gỡ, không tính một khoản hoàn mới từ số upvote hiện tại hoặc hoàn điểm bình luận. Chuyển phần nội dung về Đang tính điểm theo chuyển trạng thái nguồn, cung cấp tổng mới tức thời và để AUT003 kiểm huy hiệu. | Điểm tác giả được hoàn đúng lần gỡ; không sửa bảng tuần/tháng đã chốt, không coi khoản hoàn là upvote mới của tuần hiện tại. Trường hợp chốt dùng lại upvote có timestamp thuộc đúng chu kỳ theo RULE003. | Không hoàn bình luận hoặc khoản trừ bài tự xóa, không cho yêu cầu hoàn tay. Nhiều lần trừ/gỡ/hoàn cùng nội dung và xử lý sự kiện lặp chưa chốt cơ chế ở NOTE-M12-03/07; không tự thêm giao dịch hoặc hoàn lặp. Vẫn chạy khi cờ tắt. | FR-M12-02.12, FR-M12-02.13, BR-M12-10, BR-M12-15, BR-M12-28, FR-M09-08.09 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-02.12 | Khi khiếu nại bài bị gỡ được chấp nhận (M09), hệ thống phải cộng lại cho tác giả số điểm đã trừ vì lần gỡ đó (BR-M12-10). |
| FR-M12-02.13 | Hệ thống phải không hoàn điểm đã trừ của bình luận bị gỡ (BR-M12-10). |
| BR-M12-10 | Khi khiếu nại bài bị gỡ được chấp nhận (M09), điểm đã trừ vì lần gỡ đó được hoàn lại. Bình luận bị gỡ không có khiếu nại; điểm đã trừ của bình luận không được hoàn. |





### AUT-M12-006


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M12-006 | Upvote được ghi/rút hợp lệ; một huy hiệu được trao; một danh hiệu tuần được trao. | Có tác giả/người nhận, nội dung/loại thành tích và thời điểm do M12 cung cấp. | Gửi sự kiện upvote/rút cho M07; M07 gộp riêng từng bài/bình luận theo cửa sổ5 phút của mình, rút không đổi thông báo đã gửi. Badge mỗi huy hiệu có sự kiện đạt tương ứng, chính là mốc điểm; danh hiệu có sự kiện tuần đạt. | M07 xử lý thông báo ứng dụng đúng phạm vi. Không gửi email thành tích, không có thông báo mốc điểm riêng, không báo chốt tháng. | Không để mô tả sự kiện ở core020 và UC002 thành hai lần phát cho một thay đổi; đây là cùng sự kiện nghiệp vụ. Upvote lại trong cùng cửa sổ M07 không đếm thêm một người. Khi cờ tắt badge/danh hiệu vẫn báo; không tạo upvote bị từ chối. Kỹ thuật chống lặp/giao thất bại chưa chốt ở NOTE-M12-07. | FR-M12-01.13, FR-M12-03.10, FR-M12-03.12, FR-M12-05.07, FR-M12-05.11, FR-M12-08.09, BR-M12-26, BR-M12-28, FR-M07-02.03, FR-M07-02.19, BR-M07-05 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc tại đây, không thay đặc tả hành vi bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M12-01.13 | Khi một upvote được ghi nhận hoặc được rút lại, hệ thống phải gửi sự kiện tương ứng cho M07 để thông báo cho tác giả theo cách gộp của M07 (BR-M12-26). |
| FR-M12-03.10 | Khi trao một huy hiệu, hệ thống phải gửi sự kiện đạt huy hiệu cho M07 để thông báo trong ứng dụng; đây cũng là sự kiện "mốc điểm" (BR-M12-26). |
| FR-M12-03.12 | Hệ thống phải không gửi thông báo mốc điểm riêng ngoài thông báo đạt huy hiệu (BR-M12-26). |
| FR-M12-05.07 | Khi trao danh hiệu, hệ thống phải gửi sự kiện đạt danh hiệu tuần cho M07 để thông báo trong ứng dụng (BR-M12-26). |
| BR-M12-26 | Đạt huy hiệu và đạt danh hiệu tuần được thông báo trong ứng dụng (M07), không gửi email. "Mốc điểm" là đạt huy hiệu: mỗi huy hiệu một thông báo, không có thông báo mốc điểm riêng. Upvote được thông báo theo cách gộp của M07; rút upvote không đổi thông báo đã gửi. |



| ID | Yêu cầu nguồn |
|---|---|
| FR-M12-01.01 | Khi người dùng đã đăng nhập bấm upvote trên một bài viết hoặc bình luận của người khác mà người đó chưa có upvote đang có hiệu lực, hệ thống phải ghi nhận upvote kèm thời điểm upvote (BR-M12-02). |
| FR-M12-01.02 | Khi người dùng bấm lại vào upvote đang có hiệu lực của mình, hệ thống phải rút lại upvote đó (BR-M12-02). |
| FR-M12-01.03 | Nếu người dùng đã có upvote đang có hiệu lực trên một nội dung, hệ thống phải không ghi nhận thêm upvote thứ hai của người đó trên nội dung ấy (BR-M12-02). |
| FR-M12-01.04 | Hệ thống phải phân biệt upvote bài viết (Post Star) với upvote bình luận (Comment Star) (BR-M12-01). |
| FR-M12-01.05 | Hệ thống phải không có downvote hay phản ứng nào khác ngoài upvote trên bài viết và bình luận (BR-M12-01). |
| FR-M12-01.06 | Hệ thống phải ẩn hoặc tắt nút upvote trên bài viết và bình luận của chính người xem (BR-M12-03). |
| FR-M12-01.07 | Nếu người dùng gửi upvote cho bài viết hoặc bình luận của chính mình, hệ thống phải từ chối (BR-M12-03). |
| FR-M12-01.08 | Nếu người chưa đăng nhập upvote, hệ thống phải từ chối (BR-M12-04). |
| FR-M12-01.09 | Hệ thống phải cho người dùng ở mức cảnh cáo HEAVY upvote như người dùng khác (BR-M12-04). |
| FR-M12-01.10 | Nếu bài viết đang ở mức Khóa toàn bộ, hệ thống phải từ chối upvote mới và rút lại upvote trên bài viết đó và trên mọi bình luận của bài (BR-M12-04). |
| FR-M12-01.11 | Nếu người không là thành viên upvote bài của nhóm Private, kể cả bài của nhóm vừa chuyển sang Private, hệ thống phải từ chối (BR-M12-04). |
| FR-M12-01.12 | Nếu bài viết hoặc bình luận không còn hiển thị với người dùng (đã xóa, bị ẩn), hệ thống phải từ chối upvote trên nội dung đó. |
| FR-M12-01.13 | Khi một upvote được ghi nhận hoặc được rút lại, hệ thống phải gửi sự kiện tương ứng cho M07 để thông báo cho tác giả theo cách gộp của M07 (BR-M12-26). |
| FR-M12-02.01 | Khi một upvote bài viết được ghi nhận, hệ thống phải cộng ngay 2 điểm cho tác giả bài viết (BR-M12-05, BR-M12-07). |
| FR-M12-02.02 | Khi một upvote bình luận được ghi nhận, hệ thống phải cộng ngay 1 điểm cho tác giả bình luận (BR-M12-05, BR-M12-07). |
| FR-M12-02.03 | Khi một upvote được rút lại, hệ thống phải trừ ngay khỏi điểm của tác giả đúng số điểm upvote đó đã cộng (BR-M12-07). |
| FR-M12-02.04 | Hệ thống phải giữ trong điểm của người nhận các upvote do tài khoản nay đã xóa trao (BR-M12-05). |
| FR-M12-02.05 | Hệ thống phải không giảm điểm theo thời gian (BR-M12-06). |
| FR-M12-02.06 | Hệ thống phải không cho AI, Mod hay Admin cộng, trừ tay điểm của người dùng (BR-M12-06). |
| FR-M12-02.07 | Hệ thống phải không cộng điểm từ nguồn nào khác ngoài upvote bài viết và upvote bình luận (BR-M12-06). |
| FR-M12-02.08 | Khi bài viết do tác giả tự xóa chuyển sang Đã xóa hẳn (M03), hệ thống phải trừ khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bài và ghi số điểm đã trừ (BR-M12-08, BR-M12-09). |
| FR-M12-02.09 | Nếu bài viết do tác giả tự xóa được khôi phục trước khi chuyển sang Đã xóa hẳn, hệ thống phải không trừ điểm của bài (BR-M12-09). |
| FR-M12-02.10 | Khi Mod hoặc Admin hệ thống gỡ một bài viết vì vi phạm (bài sang Bị ẩn), hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bài và ghi số điểm đã trừ (BR-M12-08, BR-M12-09). |
| FR-M12-02.11 | Khi Mod hoặc Admin hệ thống ẩn một bình luận vì vi phạm, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.12 | Khi khiếu nại bài bị gỡ được chấp nhận (M09), hệ thống phải cộng lại cho tác giả số điểm đã trừ vì lần gỡ đó (BR-M12-10). |
| FR-M12-02.13 | Hệ thống phải không hoàn điểm đã trừ của bình luận bị gỡ (BR-M12-10). |
| FR-M12-02.14 | Khi nhóm bị Owner xóa, hệ thống phải giữ nguyên điểm của thành viên từ bài viết, bình luận trong nhóm (BR-M12-08). |
| FR-M12-02.15 | Khi một người rời hoặc bị kick khỏi nhóm, hệ thống phải giữ nguyên điểm của người đó từ bài viết, bình luận trong nhóm (BR-M12-08). |
| FR-M12-02.16 | Khi Owner hoặc Group Mod gỡ một bài viết hoặc bình luận khỏi nhóm, hệ thống phải không trừ điểm của tác giả (BR-M12-08). |
| FR-M12-02.17 | Khi một bình luận bị ẩn theo bài cha bị gỡ hoặc bị xóa, hệ thống phải không trừ điểm của tác giả bình luận (BR-M12-08). |
| FR-M12-02.18 | Nếu điểm của một nội dung đã bị trừ, hệ thống phải không cộng vào điểm các upvote trên nội dung đó và không trừ lại lần nữa khi nội dung tiếp tục bị xóa hoặc gỡ (BR-M12-05). |
| FR-M12-02.19 | Khi tác giả tự xóa một bình luận, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.20 | Khi AI tự ẩn một bình luận với điểm quét từ 0,9 trở lên, hệ thống phải trừ ngay khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận (BR-M12-08, BR-M12-09). |
| FR-M12-02.21 | Khi Mod hoặc Admin kết luận một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 là vi phạm, hệ thống phải trừ khỏi điểm của tác giả phần điểm từ các upvote đang có hiệu lực trên bình luận tại lúc kết luận (BR-M12-09). |
| FR-M12-02.22 | Nếu Mod hoặc Admin kết luận một bình luận bị AI ẩn với điểm quét từ 0,5 đến dưới 0,9 là không vi phạm, hệ thống phải không trừ điểm của bình luận đó (BR-M12-09). |
| FR-M12-03.01 | Hệ thống phải có đúng 5 huy hiệu với ngưỡng tổng điểm: Người mới nổi 25, Cây bút triển vọng 100, Cây bút tích cực 300, Chuyên gia cộng đồng 600, Huyền thoại iShare 1000 (BR-M12-11). |
| FR-M12-03.02 | Khi tổng điểm của người dùng lớn hơn hoặc bằng ngưỡng của một huy hiệu người đó chưa có, hệ thống phải trao huy hiệu đó và ghi ngày đạt (BR-M12-11, BR-M12-12). |
| FR-M12-03.05 | Nếu người dùng đã có một huy hiệu, hệ thống phải không trao lại huy hiệu đó khi điểm chạm ngưỡng lần nữa và giữ ngày đạt đầu tiên (BR-M12-12). |
| FR-M12-03.10 | Khi trao một huy hiệu, hệ thống phải gửi sự kiện đạt huy hiệu cho M07 để thông báo trong ứng dụng; đây cũng là sự kiện "mốc điểm" (BR-M12-26). |
| FR-M12-03.12 | Hệ thống phải không gửi thông báo mốc điểm riêng ngoài thông báo đạt huy hiệu (BR-M12-26). |
| FR-M12-04.19 | Hệ thống phải tiếp tục tính điểm cho người đang bị loại khỏi bảng xếp hạng, để khi trở lại người đó có đủ điểm trong chu kỳ (BR-M12-20). |
| FR-M12-07.01 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải hiển thị nhãn "Tài khoản đã bị khóa" cạnh tên tài khoản ở mọi nơi tên đó xuất hiện, gồm trang hồ sơ, tên tác giả trên bài viết, bình luận, kể cả trong Trending (BR-M12-27). |
| FR-M12-07.02 | Trong khi tài khoản ở trạng thái BANNED, hệ thống phải tiếp tục hiển thị hồ sơ, bài viết, bình luận của tài khoản như bình thường (BR-M12-27). |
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
| BR-M12-01 | Sự kiện |
| BR-M12-02 | Ràng buộc |
| BR-M12-03 | Ràng buộc |
| BR-M12-04 | Ràng buộc |
| BR-M12-05 | Tính toán |
| BR-M12-07 | Kích hoạt |
| BR-M12-08 | Suy diễn |
| BR-M12-11 | Ràng buộc |
| BR-M12-12 | Sự kiện |
| BR-M12-20 | Suy diễn |
| BR-M12-26 | Sự kiện |
| BR-M12-27 | Suy diễn |
| BR-M12-28 | Suy diễn |

## 10. Acceptance khi triển khai

Các ca IMP là test cần viết/chạy sau gen code; chưa có application/PostgreSQL test được báo pass. Expected outcome dựa SC/FR, không phải log chạy thật.

- IMP-01: Post±2, Comment±1; replay/no-change không đổi tổng/notice hai lần.
- IMP-02: Direct/indirect FR02.08–.22 và timing self-delete Post/Comment phải khác nhau.
- IMP-03: Post appeal stored debit6 hoàn6 dù stars đổi; không hoàn comment hoặc cùng debit hai lần.
- IMP-04: Restore90+220→310 check badge100/300, giảm điểm không revoke.
- IMP-05: FlagOFF maintenance vẫn chạy, caller chặn upvote nonADMIN trước receipt.
- IMP-06: DB failure receipt/badge/Notification rollback whole writes; delivery unknown không addPoints lại.
- IMP-OWNER: kiểm không foreign SQL/repository, không trả entity graph hoặc private identity thiếu quyền; DB aggregation không tải toàn bộ bảng vào RAM.
- IMP-TX: inject failure owner query/write/notification persistence để xác minh rollback hoặc không partial-success; kiểm PostgreSQL FK/unique/isolation/lock protocol thật. Delivery sau commit không được hiểu là DB rollback.

## 11. Quyết định nguồn và dependency còn mở

| GAP-SC-M12-003 | NOTE-M12-03; FR-M12-02.12, FR-M12-02.18, BR-M12-05, BR-M12-07, BR-M12-10 | SC001/UC003 và AUT001/002: nhiều lần gỡ/trừ/hoàn hoặc rút trên nội dung đã trừ nhưng đọc được trong ngữ cảnh staff chưa chốt đầy đủ. Không tự cấp quyền rút/tạo khoản âm/trừ lặp/hoàn theo upvote hiện tại. | SC-M12-001, UC-M12-003 | yes | open | - |

| GAP-SC-M12-006 | NOTE-M12-07; FR-M12-01.03, FR-M12-01.13, BR-M12-07, BR-M12-25 | SC001/AUT: trùng/đồng thời/lỗi lưu hoặc giao thông báo, gián đoạn batch chưa có hợp đồng xử lý. Giữ một lượt/tức thời/deadline60 phút; không tự viết rollback/retry/atomicity/outbox/cron/backfill hoặc thông báo lỗi mới. | SC-M12-001 và AUT / đồng thời | yes | open | - |

- DR-POST-UPVOTE-HISTORY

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
