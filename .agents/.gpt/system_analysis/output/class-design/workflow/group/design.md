# Group workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV1; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Điều phối các command Group có side effects Post/Notification. Succession thuộc Group owner và được gọi trực tiếp từ Account/Moderation transaction, không tạo vòng workflow→workflow.

- [group/edit-group/design.md](../../group/edit-group/design.md)
- [group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md)
- [group/review-group-posts/design.md](../../group/review-group-posts/design.md)
- [group/remove-group-content/design.md](../../group/remove-group-content/design.md)
- [group/review-join-requests/design.md](../../group/review-join-requests/design.md)
- [group/invite-to-group/design.md](../../group/invite-to-group/design.md)
- [group/kick-member/design.md](../../group/kick-member/design.md)
- [group/delete-group/design.md](../../group/delete-group/design.md)
- [notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Các dialog settings/join/invite/approve/kick/role/leave và queue của Group giữ route canonical. Queue command có gid, pid, action và expected claim/version khi canonical yêu cầu; GET queue/detail vẫn contextual read. Ban/deactivate Owner được Account hoặc Moderation chủ trì, gọi OwnerSuccessionService của Group; Group workflow không tự ban hoặc xóa User.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class GroupFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class GroupApi {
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
    GroupFeatureBoundary --> GroupApi
    GroupApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant GroupFeatureBoundary as GroupFeatureBoundary
    participant GroupApi as GroupApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>GroupFeatureBoundary: submit(input)
    GroupFeatureBoundary->>GroupApi: submit(input)
    GroupApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>GroupApi: unwrapped data or structured error
    GroupApi-->>GroupFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>GroupFeatureBoundary: ApiError or network unknown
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
| Settings/admission | GroupSettingsInput + plan pending users | Group policy/pending/member transitions + notices | Không auto nhận lại người không đủ điều kiện; no partial admission nếu failure required |
| Join/invite/approve/kick/role/leave | Typed MemberCommand/LeaveInput, current group role | Group memberships/owner/request rows + Notification | Không trừ điểm content gián tiếp; group không là chat |
| Queue view/claim/decide | Scoped gid/pid grant và claim | Group/Post state và notices/publication helper | View/claim không phát publication; stale claim reject |
| Owner unavailable callback | Verified account transition + succession plan | Group owner/member changes + notice trong tx caller Account/Moderation | Không mở transaction riêng trong Group helper, không gọi workflow ngược |
| Remove/delete group | Group target scope và current role | Group/Post context effects; notices theo source | Giữ retained history, điểm không tự trừ; common post publication chỉ khi actual publish |

Preflight Group IDs/owner/candidate/pending set trước locks; User IDs tăng dần rồi Group/Post theo scoped owner protocol. Membership/policy/queue decisions và notices commit cùng nhau. Manual UI confirmation không giữ transaction mở. Unavailable-owner callback join caller REQUIRED, không REQUIRES_NEW để giữ owner transfer khi ban bị rollback.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class GroupWorkflowController {
        +settings(principal Principal, input GroupSettingsInput) CommittedResult
        +membership(principal Principal, input MemberCommand) CommittedResult
        +reviewPost(principal Principal, input QueueCommand) CommittedResult
      }
    }
    namespace Workflow {
      class GroupWorkflowService {
        +settings(principal Principal, input GroupSettingsInput) CommittedResult
        +membership(principal Principal, input MemberCommand) CommittedResult
        +reviewPost(principal Principal, input QueueCommand) CommittedResult
      }
      class GroupWorkflowServiceImpl {
        +settings(principal Principal, input GroupSettingsInput) CommittedResult
        +membership(principal Principal, input MemberCommand) CommittedResult
        +reviewPost(principal Principal, input QueueCommand) CommittedResult
      }
      class GroupTransaction {
        +settings(plan LockPlan, input GroupSettingsInput) CommittedResult
        +membership(plan LockPlan, input MemberCommand) CommittedResult
        +reviewPost(plan LockPlan, input QueueCommand) CommittedResult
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
      class GroupService {
        +planSettings(actor ActorContext, id long, input GroupSettingsInput) SettingsPlan
        +updateSettings(actor ActorContext, id long, input GroupSettingsInput, plan SettingsPlan) SettingsOutcome
      }
      class MembershipService {
        +leave(actor ActorContext, gid long, input LeaveInput) LeaveTransition
        +applyMemberCommand(actor ActorContext, gid long, input MemberCommand) MembershipOutcome
      }
      class OwnerSuccessionService {
        +planOwnerUnavailable(uid long) SuccessionPlan
        +applyOwnerUnavailable(uid long, transition AccountTransition, plan SuccessionPlan) SuccessionOutcome
      }
      class GroupQueueService {
        +execute(actor ActorContext, gid long, pid long, input QueueCommand) QueueOutcome
      }
      class ContentPublicationEffects {
        +prepare(outcome PublicationOutcome) DeliveryRefs
      }
      class NotificationService {
        +recordGroupJoinsApproved(group GroupRef, ids List~Long~) DeliveryRefs
        +recordOwnerTransferred(context SuccessionOutcome) DeliveryRefs
        +recordPostRejected(context QueueOutcome) DeliveryRefs
        +recordMembership(outcome MembershipOutcome) DeliveryRefs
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
    GroupWorkflowController --> GroupWorkflowService
    GroupWorkflowServiceImpl ..|> GroupWorkflowService
    GroupWorkflowServiceImpl --> GroupTransaction
    GroupWorkflowServiceImpl --> WorkflowPreflight
    GroupWorkflowServiceImpl --> NotificationDeliveryAdapter
    GroupTransaction --> UserActionService
    GroupTransaction --> WorkflowResultMapper
    GroupTransaction --> GroupService
    GroupTransaction --> MembershipService
    GroupTransaction --> OwnerSuccessionService
    GroupTransaction --> GroupQueueService
    GroupTransaction --> ContentPublicationEffects
    GroupTransaction --> NotificationService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### group-settings-sequence

```mermaid
sequenceDiagram
    autonumber
    participant GroupWorkflowController as GroupWorkflowController
    participant GroupWorkflowService as GroupWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant GroupTransaction as GroupTransaction
    participant UserActionService as UserActionService
    participant GroupService as GroupService
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    GroupWorkflowController->>GroupWorkflowService: settings(principal,input)
    GroupWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>GroupWorkflowService: LockPlan
    GroupWorkflowService->>GroupTransaction: settings(plan,input)
    GroupTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>GroupTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    GroupTransaction->>GroupService: updateSettings(actor,id,input,plan)
    GroupService-->>GroupTransaction: SettingsOutcome
    GroupTransaction->>NotificationService: recordGroupJoinsApproved(group,ids)
    GroupTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>GroupTransaction: CommittedResult candidate
    GroupTransaction-->>GroupWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    GroupTransaction-->>GroupWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    GroupTransaction-->>GroupWorkflowService: failure after rollback
    end
    opt result committed
    GroupWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    GroupWorkflowService-->>GroupWorkflowController: typed outcome and committed status
```

[![Sequence — group-settings-sequence](diagrams/group-settings-sequence.svg)](diagrams/group-settings-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. SettingsPlan preflight đã gồm pending users; dưới Group lock owner recheck toàn bộ pending set/actor. Nếu khác plan phải rollback/replan, không khóa User muộn.

8. Khi tắt duyệt join, outcome chỉ các user vừa được nhận thực và policy hiện hành; không gửi cho mọi pending cũ bị từ chối.

9. Notification lưu từng GROUP_JOIN_APPROVED cho actual admissions cùng transaction; không send provider ở đây.

10. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

11. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

12. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

13. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

14. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

15. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

16. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### group-membership-sequence

```mermaid
sequenceDiagram
    autonumber
    participant GroupWorkflowController as GroupWorkflowController
    participant GroupWorkflowService as GroupWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant GroupTransaction as GroupTransaction
    participant UserActionService as UserActionService
    participant MembershipService as MembershipService
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    GroupWorkflowController->>GroupWorkflowService: membership(principal,input)
    GroupWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>GroupWorkflowService: LockPlan
    GroupWorkflowService->>GroupTransaction: membership(plan,input)
    GroupTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>GroupTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt voluntary leave or transfer
    GroupTransaction->>MembershipService: leave(actor,gid,input)
    MembershipService-->>GroupTransaction: LeaveTransition
    else invitation admission kick or moderation role command
    GroupTransaction->>MembershipService: applyMemberCommand(actor,gid,input)
    MembershipService-->>GroupTransaction: MembershipOutcome
    end
    GroupTransaction->>NotificationService: recordMembership(outcome)
    GroupTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>GroupTransaction: CommittedResult candidate
    GroupTransaction-->>GroupWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    GroupTransaction-->>GroupWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    GroupTransaction-->>GroupWorkflowService: failure after rollback
    end
    opt result committed
    GroupWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    GroupWorkflowService-->>GroupWorkflowController: typed outcome and committed status
```

[![Sequence — group-membership-sequence](diagrams/group-membership-sequence.svg)](diagrams/group-membership-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Group owner kiểm Owner last-member/manual transfer/current eligibility đúng canonical Group design, không dùng system role làm group role.

8. Transition bao gồm actual membership/owner effect. Nếu yêu cầu chọn người kế nhiệm thì reject trước commit, không auto chọn ngoài nguồn.

9. Integration facade proposed delegate JoinService/MembershipService theo subtype; recheck ban, member count và target state dưới locks. Không nhận recipient/role tùy ý từ body.

10. Safe actual transition cho Notification; no-op không là một admission mới.

11. Whitelist membership event của FR-M11/M07, self/deleted policy từ Notification. Không biến leave/kick thành content point debit.

12. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

13. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

14. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

15. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

16. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

17. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

18. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### group-queue-sequence

```mermaid
sequenceDiagram
    autonumber
    participant GroupWorkflowController as GroupWorkflowController
    participant GroupWorkflowService as GroupWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant GroupTransaction as GroupTransaction
    participant UserActionService as UserActionService
    participant GroupQueueService as GroupQueueService
    participant ContentPublicationEffects as ContentPublicationEffects
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    GroupWorkflowController->>GroupWorkflowService: reviewPost(principal,input)
    GroupWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>GroupWorkflowService: LockPlan
    GroupWorkflowService->>GroupTransaction: reviewPost(plan,input)
    GroupTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>GroupTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    GroupTransaction->>GroupQueueService: execute(actor,gid,pid,input)
    GroupQueueService-->>GroupTransaction: QueueOutcome
    alt actual publication
    GroupTransaction->>ContentPublicationEffects: prepare(publication)
    else actual rejection
    GroupTransaction->>NotificationService: recordPostRejected(context)
    end
    GroupTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>GroupTransaction: CommittedResult candidate
    GroupTransaction-->>GroupWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    GroupTransaction-->>GroupWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    GroupTransaction-->>GroupWorkflowService: failure after rollback
    end
    opt result committed
    GroupWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    GroupWorkflowService-->>GroupWorkflowController: typed outcome and committed status
```

[![Sequence — group-queue-sequence](diagrams/group-queue-sequence.svg)](diagrams/group-queue-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Group owner kiểm queue grant/claim/current role và gọi PostModerationService quyết định Post. Context phải cùng gid/pid, không public GET đọc retained content.

8. Outcome phân biệt VIEW/CLAIM/APPROVED/REJECTED, giữ claim-expiry và publish version theo Post owner.

9. Shared workflow helper làm publication effects khi Post đã chuyển actual publish trong cùng transaction; không Group domain import ContentWorkflowService.

10. Required rejection notice commit cùng queue/post decision; claim/view không gửi rejection notice.

11. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

12. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

13. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

14. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

15. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

16. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

17. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

WorkflowInput union: GroupSettingsInput{approval/settings fields whitelist}; MemberCommand{kind,targetId/requestId/inviteCode}; LeaveInput{successorId?}; QueueCommand{kind,expectedVersion?,claimRef?}. Facade applyMemberCommand dispatch cụ thể, không service runtime nhận mọi field Map. SettingsOutcome{group,admittedIds,currentSettings}; QueueOutcome{kind,postRef,publication?,rejection?}; SuccessionOutcome{changed,newOwnerId,groupRefs}. Domain Group implementation tự quản query/repository, không workflow đọc Group entity graph để đoán quyền.

## 7. Failure, concurrency và đánh đổi

Pending set thay đổi không được lấy User lock bổ sung trong khi đang giữ Group. Cap/duplicate requests/Owner eligibility theo canonical source GAP, không tự áp điều kiện Chat hoặc Follow. Bài gỡ do Group Mod, parent/group hide/delete hoặc kick không tự debit points. Group bị xóa/khóa trong khi queue mở phải recheck owner gate; không publish vì UI allowedActions cũ.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Settings OFF race join requests: đúng admission set, không thiếu required notices.
- IMP-02: Fail notice rollback pending/member/settings transition.
- IMP-03: Leave Owner/no candidate/tie xử lý đúng nguồn, không random succession.
- IMP-04: Deactivation/ban rollback phải rollback cả Group succession.
- IMP-05: Queue claim expiry hoặc role đổi reject, không publish/notify.
- IMP-06: Group approve→publication effects đúng một lần, retry không first-post duplicate.
- IMP-07: Group Mod removal/delete/kick không debit reward points.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- WF-04: hợp nhất GroupSettings/Leave/Queue workflow names thành command entry duy nhất.
- GAP Group owner eligibility/tie, concurrent queue/policy giữ mở theo REVIEW Group.
- WF-05: pending bulk/Group deletion fanout cần kiểm lock budget, không đổi atomicity.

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
| [.agents/.gpt/system_analysis/output/class-design/group/edit-group/design.md](../../group/edit-group/design.md) | `b6114c69c09c665377feba2d6ab0f27046b8a3754995122eeda57d15c853f8d9` |
| [.agents/.gpt/system_analysis/output/class-design/group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md) | `92acd11f682eeb035586310493f5b7c60abc962c7efae34480dd9c5ce2f2560a` |
| [.agents/.gpt/system_analysis/output/class-design/group/review-group-posts/design.md](../../group/review-group-posts/design.md) | `bcb7bead55c8bc3079300a4b8813ddc75dc2f2fab87c595deffb8a03fcfd37ac` |
| [.agents/.gpt/system_analysis/output/class-design/group/remove-group-content/design.md](../../group/remove-group-content/design.md) | `41e1182487837be01c03f007d9133dba7d2f6fd70bdeab620d5a0529c63c8c2f` |
| [.agents/.gpt/system_analysis/output/class-design/group/review-join-requests/design.md](../../group/review-join-requests/design.md) | `d5db4484e76d38edfce82c35f0c5d445c642938b50b96be40d520757e99a08a5` |
| [.agents/.gpt/system_analysis/output/class-design/group/invite-to-group/design.md](../../group/invite-to-group/design.md) | `309ec0759b5950b75ca8128840ebb80b732d24e531a4f349c1a1f905c9e02cd0` |
| [.agents/.gpt/system_analysis/output/class-design/group/kick-member/design.md](../../group/kick-member/design.md) | `fcbd06ab45bba7818ad20186636d97c5cfd579018dc3afdacdbd041b73a87e6f` |
| [.agents/.gpt/system_analysis/output/class-design/group/delete-group/design.md](../../group/delete-group/design.md) | `9cc43eff54ea19261c0b8d666d5b2e8098036509441d8b06feef792f2f89b166` |
| [.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md) | `d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/fr/FR-M04.md](../../../../../../../docs/specs/fr/FR-M04.md) | `c2fe0e4f6c4bc6835af27585cb711ac03f9fed516d435e759d20ddd58bfd1039` |
| [docs/specs/fr/FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md) | `7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [source/backend/src/main/java/vn/ishare/group/entity/Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java) | `8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java) | `7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java) | `19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java) | `f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341` |
| [source/backend/src/main/java/vn/ishare/group/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/package-info.java) | `3e8deed15042dade11c1f124ea3d41450c56f14487bfbda4eaf24e48c72fe2c0` |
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
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/package-info.java) | `e37895ea41948ded904c46f9eb2c129c4ddd212113df1de5095a2aacd9cfc6f2` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
