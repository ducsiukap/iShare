# Account workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV1; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Điều phối account transitions xuyên User, Group, Interaction và Notification; tích hợp cả anonymization Post/Topic khi DELETED. Các bước credential, validation, policy/onboarding và session được giữ ở User. Các sequence dưới đây chi tiết ba đơn vị transaction khác nhau, không nối change-password với deactivate thành một hành trình.

- [user/deactivate-account/design.md](../../user/deactivate-account/design.md)
- [user/account-lifecycle-job/design.md](../../user/account-lifecycle-job/design.md)
- [user/change-password/design.md](../../user/change-password/design.md)
- [user/reset-password/design.md](../../user/reset-password/design.md)
- [user/login-and-access/design.md](../../user/login-and-access/design.md)
- [group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md)
- [interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md)
- [notification/email-queue-job/design.md](../../notification/email-queue-job/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Controls giữ tại Settings, reset-password, Google callback và AppGate của User. HTTP/password/deactivate/reset/Google giữ nguyên method/path trong từng canonical design, một handler ở AccountWorkflowController khi cần phối hợp. Không chuyển mọi auth/profile read sang workflow. Lifecycle trigger là candidate page + (userId, deactivatedAt cycle), mỗi item transaction riêng. Reset request cần chống enumeration, response không tiết lộ email tồn tại; raw reset token/password không vào delivery plan/log.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class AccountFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class AccountApi {
        +submit(input CommandInput) Promise~CommittedView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace ViewModel {
      class CommittedView {
        +resourceId number nullable
        +state string
        +allowedActions List~string~
      }
      class CommandInput {
        +resourceKey ResourceKey
        +expectedVersion number nullable
        +fields TypedCommandFields
      }
    }
    AccountFeatureBoundary --> AccountApi
    AccountApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant AccountFeatureBoundary as AccountFeatureBoundary
    participant AccountApi as AccountApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>AccountFeatureBoundary: submit(input)
    AccountFeatureBoundary->>AccountApi: submit(input)
    AccountApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>AccountApi: unwrapped data or structured error
    AccountApi-->>AccountFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>AccountFeatureBoundary: ApiError or network unknown
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện dùng control của feature hiện có; xem bảng route bên dưới. Đây là boundary tích hợp, không tạo màn hình Workflow mới.

2. Boundary giữ typed input, pending, generation và viewerEpoch. Chỉ gửi dữ kiện command, actor/role do credential và server xác định.

3. Chọn đúng method/path trong bảng route, whitelist body, không đổi command thành endpoint generic /workflow/execute.

4. Một Server tại HTTP boundary, một handler duy nhất cho verb/path. Server recheck quyền, version/claim và transaction theo sequence tương ứng.

5. Success sau commit required writes. Riêng committed non-2xx như BAN_REQUIRED cần đọc data.reason, không mặc định mọi lỗi HTTP đã rollback.

6. SharedApi unwrap một lần; code số bằng HTTP, field errors trong data.errors. Không phân nhánh bằng message.

7. Chỉ apply khi resource, generation và epoch còn khớp. Refresh owner query/cache liên quan, không làm lại side effect ở FE.

8. Lỗi validation/quyền/claim có semantics từng command. Mất kết nối sau commit có thể không có HTTP response; đây không phải bằng chứng rollback.

9. Không tự replay mutation unknown. Giữ draft hợp lệ, refetch bằng owner read có authorization; clear dữ liệu riêng khi mất quyền.

<!-- sequence-steps:authored:end -->

## 3. Command, giao dịch và outcome

| Command / trigger | Điều kiện và input | Required writes / service owner | Kết quả và sau commit |
|---|---|---|---|
| Đổi mật khẩu / hoàn tất reset | ChangePasswordInput hoặc ResetInput token+newPassword, current gate theo User | User password/token/session + Notification/email required | Chỉ trả thành công sau commit; access/session theo đúng luồng User |
| Request reset / Google callback | Email hoặc callback proof, state/nonce và account gate | User token/account/session; mail delivery theo canonical auth contract | Không giữ transaction qua Google/email provider; gate/onboarding không bị bypass |
| Tự deactivate | Actor current; SuccessionPlan trước khóa | User DEACTIVATED+revoke, Group succession, notices | Close stream sau commit; chưa xóa ảnh |
| Cảnh báo / delete expired | userId + cycle và deadline sau khóa | User marker/erasure, Interaction/Post/Topic cleanup, Group, email/notices | Cleanup assets sau commit qua User plan; stale item SKIPPED |

Preplan actor và toàn bộ candidate Owner IDs trước khi khóa group. Lifecycle scan keyset bounded ngoài item transaction; mỗi item recheck cycle sau lock. Asset cleanup chỉ chạy sau committed DELETE_DUE; failure cleanup không đổi account thành ACTIVE. Cần tách cleanup ref khỏi Notification refs trong committed envelope.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class AccountWorkflowController {
        +changePassword(principal Principal, input ChangePasswordInput) CommittedResult
        +deactivate(principal Principal, input DeactivateInput) CommittedResult
        +lifecycle(principal Principal, input LifecycleInput) CommittedResult
        +requestReset(principal Principal, input ResetRequestInput) CommittedResult
        +completeReset(principal Principal, input ResetInput) CommittedResult
        +googleCallback(principal Principal, input GoogleCallbackInput) CommittedResult
      }
    }
    namespace Workflow {
      class AccountWorkflowService {
        +changePassword(principal Principal, input ChangePasswordInput) CommittedResult
        +deactivate(principal Principal, input DeactivateInput) CommittedResult
        +lifecycle(principal Principal, input LifecycleInput) CommittedResult
        +requestReset(principal Principal, input ResetRequestInput) CommittedResult
        +completeReset(principal Principal, input ResetInput) CommittedResult
        +googleCallback(principal Principal, input GoogleCallbackInput) CommittedResult
      }
      class AccountWorkflowServiceImpl {
        +changePassword(principal Principal, input ChangePasswordInput) CommittedResult
        +deactivate(principal Principal, input DeactivateInput) CommittedResult
        +lifecycle(principal Principal, input LifecycleInput) CommittedResult
        +requestReset(principal Principal, input ResetRequestInput) CommittedResult
        +completeReset(principal Principal, input ResetInput) CommittedResult
        +googleCallback(principal Principal, input GoogleCallbackInput) CommittedResult
      }
      class AccountTransaction {
        +changePassword(plan LockPlan, input ChangePasswordInput) CommittedResult
        +deactivate(plan LockPlan, input DeactivateInput) CommittedResult
        +lifecycle(plan LockPlan, input LifecycleInput) CommittedResult
        +requestReset(plan LockPlan, input ResetRequestInput) CommittedResult
        +completeReset(plan LockPlan, input ResetInput) CommittedResult
        +googleCallback(plan LockPlan, input GoogleCallbackInput) CommittedResult
      }
      class WorkflowPreflight {
        +plan(principal Principal, key ResourceKey) LockPlan
      }
      class UserActionService {
        +lockActorAndTargets(actor ActorContext, targetIds List~Long~) LockedUsers
      }
      class WorkflowResultMapper {
        +committed(outcome OwnerOutcome, refs DeliveryRefs) CommittedResult
      }
      class NotificationDeliveryAdapter {
        +dispatchCommitted(refs DeliveryRefs) void
      }
    }
    namespace OwnerInterfaces {
      class UserSessionRealtimeAdapter {
        +closeAndNotify(outcome OwnerOutcome) void
      }
      class AccountService {
        +deactivateSelf(actor ActorContext) DeactivationContext
      }
      class UserPasswordService {
        +changePassword(actor ActorContext, input ChangePasswordInput, now Instant) PasswordChangedContext
      }
      class SessionService {
        +revokeAll(userId long) SessionRefs
      }
      class GroupAccountLifecycleService {
        +onDeactivated(userId long, now Instant) SuccessionPlan
        +finalizeDeletedAccount(userId long) SuccessionPlan
      }
      class NotificationService {
        +ownerTransferred(plan SuccessionPlan, now Instant) DeliveryRefs
        +passwordChanged(context PasswordChangedContext) DeliveryRefs
      }
      class EmailQueueService {
        +enqueuePasswordChanged(context PasswordChangedContext) void
        +enqueueDeletionWarning(recipient UserRef, cycle Instant, now Instant) void
      }
      class UserLifecycleService {
        +lockEligible(userId long, cycle Instant) LifecycleSnapshot
        +markWarningQueued(userId long, cycle Instant) void
        +eraseOwnedData(userId long) void
      }
      class InteractionErasureService {
        +eraseFollowsAndBookmarks(userId long) ErasureCounts
      }
      class PostErasureService {
        +anonymizeGivenUpvotes(userId long) long
      }
      class TopicFeedbackService {
        +anonymizeFeedback(userId long) long
      }
      class UserAssetCleanupService {
        +stage(userId long, assets AssetRefs) CleanupPlanRef
        +deleteAfterCommit(plan CleanupPlanRef) CleanupOutcome
      }
    }
    namespace IntegrationDTO {
      class LockPlan {
        +actor ActorContext
        +userIds List~Long~
        +resource ResourceKey
        +revision long nullable
      }
      class CommittedResult {
        +outcome OwnerOutcome
        +status int
        +committed boolean
        +deliveryRefs DeliveryRefs
      }
    }
    AccountWorkflowController --> AccountWorkflowService
    AccountWorkflowServiceImpl ..|> AccountWorkflowService
    AccountWorkflowServiceImpl --> AccountTransaction
    AccountWorkflowServiceImpl --> WorkflowPreflight
    AccountWorkflowServiceImpl --> NotificationDeliveryAdapter
    AccountTransaction --> UserActionService
    AccountTransaction --> WorkflowResultMapper
    AccountTransaction --> AccountService
    AccountTransaction --> UserPasswordService
    AccountTransaction --> SessionService
    AccountTransaction --> GroupAccountLifecycleService
    AccountTransaction --> NotificationService
    AccountTransaction --> EmailQueueService
    AccountTransaction --> UserLifecycleService
    AccountTransaction --> InteractionErasureService
    AccountTransaction --> PostErasureService
    AccountTransaction --> TopicFeedbackService
    AccountTransaction --> UserAssetCleanupService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### password-change-sequence

```mermaid
sequenceDiagram
    autonumber
    participant AccountWorkflowController as AccountWorkflowController
    participant AccountWorkflowService as AccountWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant AccountTransaction as AccountTransaction
    participant UserActionService as UserActionService
    participant UserPasswordService as UserPasswordService
    participant NotificationService as NotificationService
    participant EmailQueueService as EmailQueueService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    AccountWorkflowController->>AccountWorkflowService: changePassword(principal,input)
    AccountWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>AccountWorkflowService: LockPlan
    AccountWorkflowService->>AccountTransaction: changePassword(plan,input)
    AccountTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>AccountTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    AccountTransaction->>UserPasswordService: changePassword(actor,input,now)
    UserPasswordService-->>AccountTransaction: PasswordChangedContext
    AccountTransaction->>NotificationService: passwordChanged(context)
    NotificationService-->>AccountTransaction: DeliveryRefs
    AccountTransaction->>EmailQueueService: enqueuePasswordChanged(context)
    AccountTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>AccountTransaction: CommittedResult candidate
    AccountTransaction-->>AccountWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    AccountTransaction-->>AccountWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    AccountTransaction-->>AccountWorkflowService: failure after rollback
    end
    opt result committed
    AccountWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    AccountWorkflowService-->>AccountWorkflowController: typed outcome and committed status
```

[![Sequence — password-change-sequence](diagrams/password-change-sequence.svg)](diagrams/password-change-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. User owner kiểm mật khẩu cũ, chính sách và current session; đổi hash theo canonical User design. Input không nhận userId/role để đổi cho người khác.

8. Context gồm affected user, thời điểm và session disposition đã xác định trong thiết kế đổi mật khẩu, không raw/hash password.

9. Notification owner lưu notice bắt buộc theo event contract; facade delegate create, không hai notification rows cho cùng outcome.

10. Chỉ IDs/minimal safe payload để dispatch sau commit.

11. Ghi email history/queue cùng transaction, không gọi SMTP ở đây. Session revoke/retention do UserPasswordService thực hiện đúng contract, không revoke lần hai ở workflow.

12. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

13. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

14. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

15. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

16. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

17. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

18. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### deactivate-sequence

```mermaid
sequenceDiagram
    autonumber
    participant AccountWorkflowController as AccountWorkflowController
    participant AccountWorkflowService as AccountWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant AccountTransaction as AccountTransaction
    participant UserActionService as UserActionService
    participant AccountService as AccountService
    participant GroupAccountLifecycleService as GroupAccountLifecycleService
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    participant UserSessionRealtimeAdapter as UserSessionRealtimeAdapter
    AccountWorkflowController->>AccountWorkflowService: deactivate(principal,input)
    AccountWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>AccountWorkflowService: LockPlan
    AccountWorkflowService->>AccountTransaction: deactivate(plan,input)
    AccountTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>AccountTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    AccountTransaction->>AccountService: deactivateSelf(actor)
    AccountService-->>AccountTransaction: DeactivationContext
    AccountTransaction->>GroupAccountLifecycleService: onDeactivated(userId,now)
    GroupAccountLifecycleService-->>AccountTransaction: SuccessionPlan
    AccountTransaction->>NotificationService: ownerTransferred(plan,now)
    NotificationService-->>AccountTransaction: DeliveryRefs
    AccountTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>AccountTransaction: CommittedResult candidate
    AccountTransaction-->>AccountWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    AccountTransaction-->>AccountWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    AccountTransaction-->>AccountWorkflowService: failure after rollback
    end
    opt result committed
    AccountWorkflowService->>UserSessionRealtimeAdapter: closeAndNotify(outcome)
    AccountWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    AccountWorkflowService-->>AccountWorkflowController: typed outcome and committed status
```

[![Sequence — deactivate-sequence](diagrams/deactivate-sequence.svg)](diagrams/deactivate-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. User owner recheck trạng thái/quyền và vô hiệu hóa; dùng deactivatedAt làm cycle, revoke phiên theo canonical Account design.

8. Context chứa transition thực, affected session refs và User ID, không đánh dấu success trước commit.

9. Group owner áp succession theo eligibility hiện tại và plan User đã khóa; không giữ Owner vô hiệu hóa hoặc xóa group tùy ý.

10. Kết quả actual transfers và recipient refs. Tie/no-candidate giữ GAP Group, không chọn người ngẫu nhiên.

11. Lưu đúng notices kế nhiệm trong transaction. Chỉ chuyển quyền thực mới thông báo; không tự thêm email vô hiệu hóa khi nguồn không yêu cầu.

12. Sau commit close sessions/stream theo User adapter và push recipients. Không Cloudinary delete khi chỉ DEACTIVATED.

13. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

14. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

15. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

16. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

17. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

18. User/SSE adapter sau commit đóng đúng revoked sessions/user stream và xử lý session.revoked theo canonical User contract. Lỗi adapter không rollback account; request sau vẫn kiểm DB gate.

19. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

20. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->



### account-lifecycle-sequence

```mermaid
sequenceDiagram
    autonumber
    participant AccountLifecycleJob as AccountLifecycleJob
    participant AccountWorkflowService as AccountWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant AccountTransaction as AccountTransaction
    participant UserActionService as UserActionService
    participant UserLifecycleService as UserLifecycleService
    participant EmailQueueService as EmailQueueService
    participant UserAssetCleanupService as UserAssetCleanupService
    participant InteractionErasureService as InteractionErasureService
    participant PostErasureService as PostErasureService
    participant TopicFeedbackService as TopicFeedbackService
    participant GroupAccountLifecycleService as GroupAccountLifecycleService
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    AccountLifecycleJob->>AccountWorkflowService: lifecycle(principal,input)
    AccountWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>AccountWorkflowService: LockPlan
    AccountWorkflowService->>AccountTransaction: lifecycle(plan,input)
    AccountTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>AccountTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    AccountTransaction->>UserLifecycleService: lockEligible(userId,cycle)
    UserLifecycleService-->>AccountTransaction: LifecycleSnapshot
    alt warning due
    AccountTransaction->>UserLifecycleService: markWarningQueued(userId,cycle)
    AccountTransaction->>EmailQueueService: enqueueDeletionWarning(recipient,cycle,now)
    else delete due
    AccountTransaction->>UserAssetCleanupService: stage(userId,assets)
    AccountTransaction->>UserLifecycleService: eraseOwnedData(userId)
    AccountTransaction->>InteractionErasureService: eraseFollowsAndBookmarks(userId)
    AccountTransaction->>PostErasureService: anonymizeGivenUpvotes(userId)
    AccountTransaction->>TopicFeedbackService: anonymizeFeedback(userId)
    AccountTransaction->>GroupAccountLifecycleService: finalizeDeletedAccount(userId)
    GroupAccountLifecycleService-->>AccountTransaction: SuccessionPlan
    AccountTransaction->>NotificationService: ownerTransferred(plan,now)
    else no longer eligible
    Note over AccountTransaction: no writes for stale cycle or reactivated user
    end
    AccountTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>AccountTransaction: CommittedResult candidate
    AccountTransaction-->>AccountWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    AccountTransaction-->>AccountWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    AccountTransaction-->>AccountWorkflowService: failure after rollback
    end
    opt result committed
    opt committed delete has asset plan
    AccountWorkflowService->>UserAssetCleanupService: deleteAfterCommit(cleanupPlan)
    end
    AccountWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    AccountWorkflowService-->>AccountLifecycleJob: typed outcome and committed status
```

[![Sequence — account-lifecycle-sequence](diagrams/account-lifecycle-sequence.svg)](diagrams/account-lifecycle-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. User owner đọc lại status/cycle/deadline dưới khóa với Clock hiện tại. Candidate scan trước đó không đủ để xóa người vừa reactivate.

8. Snapshot phân biệt WARNING_DUE, DELETE_DUE hoặc SKIPPED; xóa có ưu tiên khi đã tới hạn, không gửi cảnh báo trễ.

9. Gán marker đúng cycle chống enqueue trùng; field/schema là proposal ở User.

10. Queue email và marker commit cùng nhau. Worker kiểm cycle/status trước SMTP theo canonical email design.

11. User owner lưu cleanup plan trước erasure, không bảng workflow/outbox. Không xóa Cloudinary trước DB commit.

12. User chuyển DELETED và xóa dữ liệu thuộc mình theo canonical policy; đây là retained data/anonymization, không cascade xóa toàn Post/Chat.

13. Interaction dọn các quan hệ thuộc User và bookmarks bị ảnh hưởng, delegate bounded authored-post scan khi cần. Không gọi thêm facade cleanup lần hai.

14. Post bỏ identity người đã cho upvote nhưng giữ điểm lịch sử theo FR; không trừ tổng tác giả.

15. Giữ feedback/suggested/chosen lịch sử cho quality statistics, chỉ ẩn identity cần xóa.

16. Group hoàn tất cleanup/kế nhiệm còn cần theo current transition, không nhân đôi transfer đã làm khi deactivate.

17. Chỉ actual newly transferred owners sinh notice.

18. Required notices commit cùng erasure. Asset cleanup sau commit dùng CleanupPlanRef; Chat recovery là job riêng, không vòng Account→Chat→Administration.

19. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

20. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

21. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

22. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

23. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

24. Chỉ sau committed DELETED mới xóa các Cloudinary assets trong User cleanup plan; cleanup failure giữ pending plan để phục hồi, không làm lại erasure hoặc đảo account.

25. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

26. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->



## 6. Mapping DTO, owner queries và persistence

WorkflowInput là union: ChangePasswordInput{currentPassword,newPassword}; ResetInput{token,newPassword}; DeactivateInput{}; LifecycleInput{userId,cycle,mode}; GoogleCallbackInput{code,state}. Production methods dùng đúng subtype, không map fields tùy ý. Password result giữ canonical User DTO; LifecycleSnapshot chứa status/cycle/deadline/recipient/assets, SuccessionPlan chứa actual transfer refs. User owner query trả ID pages; Interaction tự page authored Post IDs qua Post owner, không User workflow đọc foreign tables.

## 7. Failure, concurrency và đánh đổi

Token đã dùng/expired, state đổi hoặc reactivate thắng lock phải reject/skip. Required cleanup failure rollback DELETED và mọi thay đổi liên quan. Account auth mail network outcome và token persistence không tự đạt exactly-once; theo User reset GAP. Sau proxy commit dispatch/revoke stream và asset delete được bắt lỗi riêng, không throw thành lỗi DB. Không mặc định password change revoke tất cả nếu canonical User giữ phiên hiện tại.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Inject failure Notification/email làm rollback password hoặc marker; không gửi provider trước commit.
- IMP-02: Reactivate cạnh tranh purge/cảnh báo: cycle cũ không xóa hoặc gửi cảnh báo.
- IMP-03: Purge chạy lại không đổi điểm và không xóa feedback/Chat/Post retained history.
- IMP-04: DEACTIVATED giữ ảnh; DELETED cleanup plan chỉ chứa User assets và chạy sau commit.
- IMP-05: Succession tập candidate đổi sau preflight phải replan, không khóa User muộn.
- IMP-06: Reset token replay, Google callback repeat và auth enumeration theo IMP User.
- IMP-07: Dispatch lỗi sau commit vẫn trả committed outcome và có thể refetch.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- WF-02 lịch lifecycle chưa coi là lịch đã duyệt; deadline và cycle theo nguồn User.
- GAP User reset/deactivate/lifecycle và Group succession giữ nguyên, tham chiếu canonical designs.
- WF-04/06: chốt facade auth/reset overloaded Notification và audit policy theo từng command trước gen.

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
| [.agents/.gpt/system_analysis/output/class-design/user/deactivate-account/design.md](../../user/deactivate-account/design.md) | `b345ceda8de145293dc1479bae71f515eda2a1ee62e6d1e5cbba1951021e6e1b` |
| [.agents/.gpt/system_analysis/output/class-design/user/account-lifecycle-job/design.md](../../user/account-lifecycle-job/design.md) | `331977df64bef1f2559c116952e5e7b63ef515042fa8fe97abf4c8750e6d9ca8` |
| [.agents/.gpt/system_analysis/output/class-design/user/change-password/design.md](../../user/change-password/design.md) | `76516a5cb53813ccb9d6e8bf3484040b91ed8017c4cc724b047e6604100a1d6b` |
| [.agents/.gpt/system_analysis/output/class-design/user/reset-password/design.md](../../user/reset-password/design.md) | `a23be6f93d7cc9a144b71747ed1c6a0ad947c2c16c2cec7015afc8066ad11049` |
| [.agents/.gpt/system_analysis/output/class-design/user/login-and-access/design.md](../../user/login-and-access/design.md) | `a085b100f08278bdcacde306dd71add53db8a6be9e5b1b002a1031f799a6485c` |
| [.agents/.gpt/system_analysis/output/class-design/group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md) | `92acd11f682eeb035586310493f5b7c60abc962c7efae34480dd9c5ce2f2560a` |
| [.agents/.gpt/system_analysis/output/class-design/interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md) | `d67e2c310f9991a518807e57a9d2a5a6a22130b8443034129463167e7fd2ded5` |
| [.agents/.gpt/system_analysis/output/class-design/notification/email-queue-job/design.md](../../notification/email-queue-job/design.md) | `a0ff2899e55a25329f5bc919336f0257a061b19385ab71eae9f77241aaf9c054` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md) | `eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa` |
| [docs/specs/scenarios/M05/SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md) | `260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/package-info.java) | `e37895ea41948ded904c46f9eb2c129c4ddd212113df1de5095a2aacd9cfc6f2` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
| [source/backend/src/main/java/vn/ishare/group/entity/Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java) | `8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java) | `7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java) | `19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java) | `f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341` |
| [source/backend/src/main/java/vn/ishare/group/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/package-info.java) | `3e8deed15042dade11c1f124ea3d41450c56f14487bfbda4eaf24e48c72fe2c0` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java) | `f0f8f4d7d49c6453abb34640838598105452bcefa67fa3d3f217a75b5c2804dd` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java) | `a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java) | `9a6e1e94dc0369035dd5c21731cf0da40c02cdd7ce95f9e560eaf4af2e51b188` |
| [source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java) | `bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java) | `9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java) | `09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java) | `8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java) | `168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java) | `d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96` |
| [source/backend/src/main/java/vn/ishare/notification/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/package-info.java) | `d784400c0ee8b2d9134ba584e5d9258b64b90263e10e9778723db1fe6deb9f0c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java) | `79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe` |
| [source/backend/src/main/java/vn/ishare/topic/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/package-info.java) | `74ef58210c6d5a22904c8a94e3fd34973af243e4136bd716ce1ac45b149ea3d1` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java) | `cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java) | `2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36` |
| [source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java) | `72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java) | `81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java) | `9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java) | `90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java) | `b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c` |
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

UserSessionRealtimeAdapter là integration adapter đề xuất của User/SSE do TV1 cung cấp. Nó đóng stream theo revoked session refs trong committed outcome; không sửa User state hoặc phát notification nghiệp vụ thứ hai.
