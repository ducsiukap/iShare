# Moderation workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV2; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Orchestration moderation/appeal/role/sanction liên quan cả TV1 và TV2. Administration giữ luật vụ/khiếu nại; Post/User/Group giữ invariant dữ liệu của mình; Statistics bookkeeping; Notification/email theo actual outcomes.

- [administration/CONTRACTS.md](../../administration/CONTRACTS.md)
- [administration/report-post-adr-alignment/design.md](../../administration/report-post-adr-alignment/design.md)
- [administration/report-comment-adr-alignment/design.md](../../administration/report-comment-adr-alignment/design.md)
- [administration/report-user-adr-alignment/design.md](../../administration/report-user-adr-alignment/design.md)
- [administration/report-group-adr-alignment/design.md](../../administration/report-group-adr-alignment/design.md)
- [administration/resolve-post-appeal/design.md](../../administration/resolve-post-appeal/design.md)
- [administration/resolve-ban-appeal/design.md](../../administration/resolve-ban-appeal/design.md)
- [administration/resolve-warning-appeal/design.md](../../administration/resolve-warning-appeal/design.md)
- [administration/resolve-ai-rejected-post-appeal/design.md](../../administration/resolve-ai-rejected-post-appeal/design.md)
- [administration/lift-active-ban/design.md](../../administration/lift-active-ban/design.md)
- [administration/respond-role-proposal/design.md](../../administration/respond-role-proposal/design.md)
- [administration/expire-temporary-bans/design.md](../../administration/expire-temporary-bans/design.md)
- [statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md)
- [group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Giữ scoped report/case/appeal/mod/admin routes canonical. Từng action, conclude, claim, decide là command HTTP riêng, không giữ transaction cả hành trình queue→view→dialog→conclude. Public report submission chỉ vào Administration owner, không toàn bộ report tự chạy biện pháp. Jobs sanction expiry/release claim gọi đúng owner protocol, không tự nhận quyền từ role snapshot.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class ModerationFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class ModerationApi {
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
    ModerationFeatureBoundary --> ModerationApi
    ModerationApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant ModerationFeatureBoundary as ModerationFeatureBoundary
    participant ModerationApi as ModerationApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>ModerationFeatureBoundary: submit(input)
    ModerationFeatureBoundary->>ModerationApi: submit(input)
    ModerationApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>ModerationApi: unwrapped data or structured error
    ModerationApi-->>ModerationFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>ModerationFeatureBoundary: ApiError or network unknown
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
| Apply measure/conclude case | CaseCommand scoped target + claim/version | Administration/Post/User/Group measure effects + points direct + audit + notices/email required | 409 BAN_REQUIRED có thể commit request; không tự ban |
| Ban/lift/expiry | Trusted staff/system command + current measure | Sanction/User/revoke role/session, Group succession khi ban, audit/queue | Expiry/LIFTED không restore role/Owner/content tự động |
| Decide appeal | AppealDecisionInput{appealId,decision,reason,claimRef} | Appeal/inverse sanctions/content + eligible original Post reward restore + badge + notices/audit | Reject/no-scope không inverse; accepted không duplicate restore |
| Role proposals/actions | Typed RoleCommand + root/current role gate | Administration proposal + User role change + audit/notice | Lazy expired outcome có thể commit EXPIRED rồi409 |
| System review / AI findings | Generation/context grant theo canonical | Administration/Post finding/review decisions | AI gọi ở scan ngoài write tx, không AI tự ban; claim không audit giả |

Preplan toàn bộ actor/subject/Owner candidates/linked original action IDs trước transaction. User→content/group→case/appeal/sanction lock protocol qua owner và recheck tập. Mỗi multi-measure inverse bắt buộc commit cùng decision. Khi hành vi source cho phép committed409, transaction trả CommittedOutcome và controller map sau proxy, không throw để rollback ban request hoặc lazy proposal expiry.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class ModerationWorkflowController {
        +applyMeasure(principal Principal, input MeasureInput) CommittedResult
        +decideAppeal(principal Principal, input AppealDecisionInput) CommittedResult
        +roleOrExpiry(principal Principal, input RoleOrExpiryInput) CommittedResult
      }
    }
    namespace Workflow {
      class ModerationWorkflowService {
        +applyMeasure(principal Principal, input MeasureInput) CommittedResult
        +decideAppeal(principal Principal, input AppealDecisionInput) CommittedResult
        +roleOrExpiry(principal Principal, input RoleOrExpiryInput) CommittedResult
      }
      class ModerationWorkflowServiceImpl {
        +applyMeasure(principal Principal, input MeasureInput) CommittedResult
        +decideAppeal(principal Principal, input AppealDecisionInput) CommittedResult
        +roleOrExpiry(principal Principal, input RoleOrExpiryInput) CommittedResult
      }
      class ModerationTransaction {
        +applyMeasure(plan LockPlan, input MeasureInput) CommittedResult
        +decideAppeal(plan LockPlan, input AppealDecisionInput) CommittedResult
        +roleOrExpiry(plan LockPlan, input RoleOrExpiryInput) CommittedResult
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
      class CaseResolutionService {
        +apply(actor ActorContext, input CaseCommand) MeasureOutcome
      }
      class SanctionService {
        +ban(actor ActorContext, input BanInput) SanctionOutcome
        +lift(actor ActorContext, input LiftBanInput) SanctionOutcome
        +expire(input ExpiryInput) SanctionOutcome
      }
      class AppealDecisionService {
        +decide(actor ActorContext, input AppealDecisionInput) AppealOutcome
      }
      class OwnerSuccessionService {
        +applyOwnerUnavailable(uid long, transition AccountTransition, plan SuccessionPlan) SuccessionOutcome
      }
      class PointsService {
        +deduct(context RewardContext, cause RemovalCause) PointsResult
        +restore(context RewardContext, removalId ActionId) PointsResult
      }
      class BadgeService {
        +checkThresholds(userId long, totalPoints int) BadgeAwards
      }
      class RewardNotificationService {
        +prepareBadges(awards BadgeAwards) DeliveryRefs
      }
      class ContentPublicationEffects {
        +prepare(outcome PublicationOutcome) DeliveryRefs
      }
      class NotificationService {
        +prepareModeration(outcome ModerationOutcome) DeliveryRefs
      }
      class EmailQueueService {
        +enqueueModeration(outcome ModerationOutcome) void
      }
      class RoleService {
        +apply(actor ActorContext, input RoleCommand) RoleOutcome
      }
      class AuditCommandService {
        +moderation(entry ModerationAuditInput) void
        +admin(entry AdminAuditInput) void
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
    ModerationWorkflowController --> ModerationWorkflowService
    ModerationWorkflowServiceImpl ..|> ModerationWorkflowService
    ModerationWorkflowServiceImpl --> ModerationTransaction
    ModerationWorkflowServiceImpl --> WorkflowPreflight
    ModerationWorkflowServiceImpl --> NotificationDeliveryAdapter
    ModerationTransaction --> UserActionService
    ModerationTransaction --> WorkflowResultMapper
    ModerationTransaction --> CaseResolutionService
    ModerationTransaction --> SanctionService
    ModerationTransaction --> AppealDecisionService
    ModerationTransaction --> OwnerSuccessionService
    ModerationTransaction --> PointsService
    ModerationTransaction --> BadgeService
    ModerationTransaction --> RewardNotificationService
    ModerationTransaction --> ContentPublicationEffects
    ModerationTransaction --> NotificationService
    ModerationTransaction --> EmailQueueService
    ModerationTransaction --> RoleService
    ModerationTransaction --> AuditCommandService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### moderation-measure-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ModerationWorkflowController as ModerationWorkflowController
    participant ModerationWorkflowService as ModerationWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ModerationTransaction as ModerationTransaction
    participant UserActionService as UserActionService
    participant CaseResolutionService as CaseResolutionService
    participant SanctionService as SanctionService
    participant OwnerSuccessionService as OwnerSuccessionService
    participant PointsService as PointsService
    participant AuditCommandService as AuditCommandService
    participant NotificationService as NotificationService
    participant EmailQueueService as EmailQueueService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    participant UserSessionRealtimeAdapter as UserSessionRealtimeAdapter
    ModerationWorkflowController->>ModerationWorkflowService: applyMeasure(principal,input)
    ModerationWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ModerationWorkflowService: LockPlan
    ModerationWorkflowService->>ModerationTransaction: applyMeasure(plan,input)
    ModerationTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ModerationTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt explicit ban command allowed
    ModerationTransaction->>SanctionService: ban(actor,input)
    SanctionService-->>ModerationTransaction: SanctionOutcome
    ModerationTransaction->>OwnerSuccessionService: applyOwnerUnavailable(uid,transition,plan)
    else other case measure command
    ModerationTransaction->>CaseResolutionService: apply(actor,input)
    CaseResolutionService-->>ModerationTransaction: MeasureOutcome
    end
    opt actual direct content removal
    ModerationTransaction->>PointsService: deduct(context,cause)
    end
    ModerationTransaction->>AuditCommandService: moderation(entry)
    ModerationTransaction->>NotificationService: prepareModeration(outcome)
    ModerationTransaction->>EmailQueueService: enqueueModeration(outcome)
    ModerationTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ModerationTransaction: CommittedResult candidate
    ModerationTransaction-->>ModerationWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ModerationTransaction-->>ModerationWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ModerationTransaction-->>ModerationWorkflowService: failure after rollback
    end
    opt result committed
    opt committed account restriction revoked sessions
    ModerationWorkflowService->>UserSessionRealtimeAdapter: closeAndNotify(outcome)
    end
    ModerationWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ModerationWorkflowService-->>ModerationWorkflowController: typed outcome and committed status
```

[![Sequence — moderation-measure-sequence](diagrams/moderation-measure-sequence.svg)](diagrams/moderation-measure-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Chỉ ban do con người theo case hợp lệ, User BANNED/revoke sessions và revoke Mod khi cần theo source. Không tự ban vì AI finding.

8. Verified account transition cùng role-at-action snapshot; không confuse BANNED với profile visibility.

9. Group owner succession trong cùng ban transaction theo plan đủ User IDs; không giữ Owner BANNED hoặc khôi phục tự động sau unban.

10. Administration kiểm context target/actor, current holder+unexpired claim và lệnh thuộc vụ. Owner Post/User/Group được gọi qua interface trong service canonical.

11. Actual measure, affected content, action identity và response disposition. HEAVY warn có thể tạo ban-request OPEN và 409 BAN_REQUIRED, không tự ban.

12. Trừ đúng lần direct violation, không group indirect hide/delete; cause/action identity bind receipt để appeal có thể hoàn đúng stored amount.

13. Audit required của actual measure theo canonical command. Không thêm log claim hoặc blanket rollback mọi auth log.

14. Thông báo đúng target/actor policy và actual transition; không expose reporter/evidence cho appellant.

15. Chỉ event có email được FR/Notification whitelist, gồm ban/unban khi required. Queue cùng transaction, SMTP ngoài.

16. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

17. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

18. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

19. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

20. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

21. User/SSE adapter đóng session stream sau ban/revoke commit; catch lỗi transport riêng, current gate vẫn từ chối request kế tiếp.

22. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

23. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->





### moderation-appeal-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ModerationWorkflowController as ModerationWorkflowController
    participant ModerationWorkflowService as ModerationWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ModerationTransaction as ModerationTransaction
    participant UserActionService as UserActionService
    participant AppealDecisionService as AppealDecisionService
    participant PointsService as PointsService
    participant BadgeService as BadgeService
    participant RewardNotificationService as RewardNotificationService
    participant ContentPublicationEffects as ContentPublicationEffects
    participant AuditCommandService as AuditCommandService
    participant NotificationService as NotificationService
    participant EmailQueueService as EmailQueueService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ModerationWorkflowController->>ModerationWorkflowService: decideAppeal(principal,input)
    ModerationWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ModerationWorkflowService: LockPlan
    ModerationWorkflowService->>ModerationTransaction: decideAppeal(plan,input)
    ModerationTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ModerationTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ModerationTransaction->>AppealDecisionService: decide(actor,input)
    AppealDecisionService-->>ModerationTransaction: AppealOutcome
    opt accepted eligible Post removal appeal
    ModerationTransaction->>PointsService: restore(context,removalId)
    PointsService-->>ModerationTransaction: PointsResult
    opt actual positive restore
    ModerationTransaction->>BadgeService: checkThresholds(userId,totalPoints)
    BadgeService-->>ModerationTransaction: BadgeAwards
    ModerationTransaction->>RewardNotificationService: prepareBadges(awards)
    end
    end
    opt actual publication after accepted AI rejection appeal
    ModerationTransaction->>ContentPublicationEffects: prepare(publication)
    end
    ModerationTransaction->>AuditCommandService: moderation(entry)
    ModerationTransaction->>NotificationService: prepareModeration(outcome)
    ModerationTransaction->>EmailQueueService: enqueueModeration(outcome)
    ModerationTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ModerationTransaction: CommittedResult candidate
    ModerationTransaction-->>ModerationWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ModerationTransaction-->>ModerationWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ModerationTransaction-->>ModerationWorkflowService: failure after rollback
    end
    opt result committed
    ModerationWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ModerationWorkflowService-->>ModerationWorkflowController: typed outcome and committed status
```

[![Sequence — moderation-appeal-sequence](diagrams/moderation-appeal-sequence.svg)](diagrams/moderation-appeal-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Kiểm riêng appeal predicate: Mod không xét xử lý do mình ra hoặc appellant role-at-action MODERATOR; Admin vẫn xét theo nguồn. Recheck holder/current deadline và original action identity.

8. Accepted/rejected thực, inverse effects thực và linked removal identity. Không lấy mọi sanction cùng case để lật.

9. Chỉ hoàn original stored debit đúng lần của POST; không current vote count, không Comment hoặc self-final-delete.

10. Replay đã hoàn không tăng lại; tổng mới do User owner trả.

11. Hoàn điểm cũng check mọi missing threshold; badge vĩnh viễn, không thay ngày đạt cũ.

12. Chỉ actual new earned rows.

13. Required in-app notices cho từng new badge, không extra milestone.

14. Shared workflow helper giữ đúng Group queue/publication policy của Post owner; accepted appeal không blanket public publish vượt điều kiện nhóm.

15. Lưu appeal decision/inverse action theo canonical audit contract cùng required effects.

16. Lưu result notice đúng appellant và recipients, không reporter data. Failure rollback cả conclusion và inverse points/state.

17. Chỉ whitelist email outcome, không tự email mọi appeal. User role/Owner cũ không tự khôi phục khi unban.

18. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

19. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

20. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

21. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

22. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

23. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

24. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### moderation-role-expiry-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ModerationWorkflowController as ModerationWorkflowController
    participant ModerationWorkflowService as ModerationWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ModerationTransaction as ModerationTransaction
    participant UserActionService as UserActionService
    participant RoleService as RoleService
    participant AuditCommandService as AuditCommandService
    participant SanctionService as SanctionService
    participant NotificationService as NotificationService
    participant EmailQueueService as EmailQueueService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ModerationWorkflowController->>ModerationWorkflowService: roleOrExpiry(principal,input)
    ModerationWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ModerationWorkflowService: LockPlan
    ModerationWorkflowService->>ModerationTransaction: roleOrExpiry(plan,input)
    ModerationTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ModerationTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt propose accept decline demote resign role
    ModerationTransaction->>RoleService: apply(actor,input)
    RoleService-->>ModerationTransaction: RoleOutcome
    ModerationTransaction->>AuditCommandService: admin(entry)
    else lift ban or scheduled expiry
    alt manual lift command
    ModerationTransaction->>SanctionService: lift(actor,input)
    else scheduled expiry command
    ModerationTransaction->>SanctionService: expire(input)
    end
    SanctionService-->>ModerationTransaction: SanctionOutcome
    ModerationTransaction->>AuditCommandService: moderation(entry)
    end
    ModerationTransaction->>NotificationService: prepareModeration(outcome)
    ModerationTransaction->>EmailQueueService: enqueueModeration(outcome)
    ModerationTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ModerationTransaction: CommittedResult candidate
    ModerationTransaction-->>ModerationWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ModerationTransaction-->>ModerationWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ModerationTransaction-->>ModerationWorkflowService: failure after rollback
    end
    opt result committed
    ModerationWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ModerationWorkflowService-->>ModerationWorkflowController: typed outcome and committed status
```

[![Sequence — moderation-role-expiry-sequence](diagrams/moderation-role-expiry-sequence.svg)](diagrams/moderation-role-expiry-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Delegate RoleService command canonical, root guard và lazy expiry; EXPIRED có thể là committed non-2xx, không rollback bằng exception sau ghi.

8. Actual role/proposal transition, role gate/session cache invalidation theo User owner, không trust role từ request.

9. AdminLog theo actual transition, giữ system actor cho auto revoke đã định nghĩa.

10. Manual lift command. Job expiry dùng expire(input) riêng với trusted system actor, không gọi manual lift để làm mất lịch sử reason/time.

11. Job gọi expiry owner operation riêng, recheck current deadline/measure; EXPIRED khác manual LIFTED và appeal OVERTURNED, không làm mất historical manual-unban timestamp.

12. LIFTED/EXPIRED/OVERTURNED khác nhau; manual unban audit giữ được thời điểm kể cả về sau bị overturn.

13. Audit đúng manual/system policy theo từng source command, không log claim auto-release.

14. Required notices của role/ban expiry/lift theo canonical whitelist; không tự phục hồi Mod hoặc Owner sau expiry.

15. Persist required email history nếu event cho phép; failure rollback các writes cùng command.

16. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

17. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

18. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

19. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

20. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

21. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

22. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->



## 6. Mapping DTO, owner queries và persistence

WorkflowInput union: CaseCommand{caseId,targetKind,action,claimRef,expectedVersion}; BanInput/LiftBanInput{measureId,caseGrant,reason}; AppealDecisionInput{appealId,decision,reason,claimRef}; RoleCommand{kind,proposalId?/targetId?,type?}; ExpiryInput{measureId,deadlineSnapshot}. Không dùng một Map command cho mọi target. ModerationOutcome có changed effects/actionIds, response disposition, recipient refs; AppealOutcome originalRemovalId/linked sanction IDs giữ dữ liệu role-at-action và rejectedAt theo schema proposal. Workflow không truy Post→User associations để cấp quyền.

## 7. Failure, concurrency và đánh đổi

Queue/view/claim/conclude dùng cùng predicate riêng của report; appeal dùng predicate khác. BANNED actor chỉ appeal ban hiện hành theo User/Administration, không portal staff. Nhiều biện pháp phải plan đủ trước lock, không lật warning rồi mới phát hiện ban cần User lock khác. Notification/audit required/ledger failure rollback kết luận và toàn inverse. Sau commit session stream close/revocation cần User/SSE adapter, không chỉ rely frontend AppGate.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Warn HEAVY tạo ban-request OPEN và409 sau commit, không thêm warning/tự ban.
- IMP-02: Claim expired đúng30phút phải nhận lại, không canHandle bằng !heldByOther.
- IMP-03: Apply measure fail points/notice/audit required rollback mọi owner writes.
- IMP-04: Accepted Post appeal hoàn đúng original debit một lần, check badge khi tăng; không hoàn Comment.
- IMP-05: Role-at-action MODERATOR khác current role khi xét appeal predicate.
- IMP-06: Ban Mod revoke role/session và Group succession cùng tx; rollback khôi phục toàn state trước command.
- IMP-07: Manual LIFTED, EXPIRED, OVERTURNED và manual-unban audit historical không bị gộp.
- IMP-08: Lazy proposal expiry committed409 khác validation rejection không-write.
- IMP-09: Mất SSE sau ban không cấp lại quyền ở request tiếp theo; stream/session bị đóng đúng user/session.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- WF-03/04: canonical original action identity và RewardOperation schema cần align Post/Administration/Statistics.
- WF-06: audit disposition per command, không blanket apply core.
- GAP M08/M09/M10 và Group succession/AI source giữ mở; xem canonical REVIEW.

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
| [.agents/.gpt/system_analysis/output/class-design/administration/CONTRACTS.md](../../administration/CONTRACTS.md) | `e7fec1f74f028a740f170f2750a2c232e7647001c72d2616b9fa24e67f4f2c8a` |
| [.agents/.gpt/system_analysis/output/class-design/administration/report-post-adr-alignment/design.md](../../administration/report-post-adr-alignment/design.md) | `9475fc8627dc0b96d4138ac62c188f31b662fb37a1b14e474a2950733859ac93` |
| [.agents/.gpt/system_analysis/output/class-design/administration/report-comment-adr-alignment/design.md](../../administration/report-comment-adr-alignment/design.md) | `8e6a8b0d09871c75ea245e38412923321d44f3365f1f77f8537c150bd9abe59b` |
| [.agents/.gpt/system_analysis/output/class-design/administration/report-user-adr-alignment/design.md](../../administration/report-user-adr-alignment/design.md) | `b1b7a07f44e8afce741845de788509edc8cbcb0f4e09205274dc7dd9d8ea9287` |
| [.agents/.gpt/system_analysis/output/class-design/administration/report-group-adr-alignment/design.md](../../administration/report-group-adr-alignment/design.md) | `d73279c3fc332a39f67565d54c399ae61f9dc1944aeeaa184a148c4ee73a61f8` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-post-appeal/design.md](../../administration/resolve-post-appeal/design.md) | `f0c062f787edf7180586cc16dfa0e4a864f6a1364e7c5dd188e592a0552bd809` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-ban-appeal/design.md](../../administration/resolve-ban-appeal/design.md) | `15521ba6481c04db30c0e0ed092f6ed6c27866bde74b78ca23ea319b4a9cc4ba` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-warning-appeal/design.md](../../administration/resolve-warning-appeal/design.md) | `a366030a480df735aa9606377ba3f0672e82ac1e6383cae5fcde06c22f8078e7` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-ai-rejected-post-appeal/design.md](../../administration/resolve-ai-rejected-post-appeal/design.md) | `b7083dadd51bde916dce0f5e44631c15db971103ec2e560c23ca508459a0373e` |
| [.agents/.gpt/system_analysis/output/class-design/administration/lift-active-ban/design.md](../../administration/lift-active-ban/design.md) | `e32503a06a39a1d6ac1cc382f03cc9fa98b8b6db3bcacf770453b75fa26fde77` |
| [.agents/.gpt/system_analysis/output/class-design/administration/respond-role-proposal/design.md](../../administration/respond-role-proposal/design.md) | `362e04918088e8528e7e88768af886c3e095ae8c17ed17560c12b062ad68a797` |
| [.agents/.gpt/system_analysis/output/class-design/administration/expire-temporary-bans/design.md](../../administration/expire-temporary-bans/design.md) | `1c994e02324be35599c02fb2fe8b0ed2728410b9bd5b61e2e69d3691069cf269` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md) | `f40b17a6abeb43444c5575f24c4ecc1df17a94553addfeaef0ccb3cd13d53589` |
| [.agents/.gpt/system_analysis/output/class-design/group/leave-and-succeed-owner/design.md](../../group/leave-and-succeed-owner/design.md) | `92acd11f682eeb035586310493f5b7c60abc962c7efae34480dd9c5ce2f2560a` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/us/US-M03.md](../../../../../../../docs/specs/us/US-M03.md) | `f31b294060b86ffbc41009b08e9580f4b7dfee31302be91ace9c9a89a78edbb6` |
| [docs/specs/scenarios/M03/SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) | `cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/us/US-M08.md](../../../../../../../docs/specs/us/US-M08.md) | `67c78f14949a9aa0f9d70638f33af0f291c13083ab54e2f08e68c4820f652eb7` |
| [docs/specs/scenarios/M08/SC-M08.md](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) | `dc3e833fd54c02f841f8d6ddd72e38349b421afa9bd24f9ce34acbb00d7df77f` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/us/US-M09.md](../../../../../../../docs/specs/us/US-M09.md) | `9cf2b9584fd2e88c1321ab5c3c999a4d7f9b2eb47d01e90aed87efff27670bab` |
| [docs/specs/scenarios/M09/SC-M09.md](../../../../../../../docs/specs/scenarios/M09/SC-M09.md) | `09c8d00b3da526b038aa7a02425d8c7e13c1193044d882e4dc9485deba7099d0` |
| [docs/specs/fr/FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md) | `3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c` |
| [docs/specs/us/US-M10.md](../../../../../../../docs/specs/us/US-M10.md) | `0eb44f5511d1b5e94924ca6c4e3c818328d9ee36764fc11c205b87dda59f3246` |
| [docs/specs/scenarios/M10/SC-M10.md](../../../../../../../docs/specs/scenarios/M10/SC-M10.md) | `5fc8ef368ed132ee4bda9d6ec192bb8eb6a15afdc8b790069df69fd6a8251107` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/fr/FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md) | `7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430` |
| [docs/specs/us/US-M12.md](../../../../../../../docs/specs/us/US-M12.md) | `9528b1ec4c5c7e61336126d1d6c53c79ea2b7d2db6434b2dd61056d4057f74d9` |
| [docs/specs/scenarios/M12/SC-M12.md](../../../../../../../docs/specs/scenarios/M12/SC-M12.md) | `2a6d2360bc2b254b45cdb3d1d015f0c7b5eff4eb430569414a499849b1af3099` |
| [docs/specs/fr/FR-M15.md](../../../../../../../docs/specs/fr/FR-M15.md) | `a35e509a64d314b76ddb49a2c077b360e6a70dd6366123b7900917f19780d3a1` |
| [docs/specs/us/US-M15.md](../../../../../../../docs/specs/us/US-M15.md) | `f14d00fd3a680e2914a13115d9d6a1f1f8ce7418e1cdafffcf57189b0f25f94a` |
| [docs/specs/scenarios/M15/SC-M15.md](../../../../../../../docs/specs/scenarios/M15/SC-M15.md) | `db152d9ecab770e7441ca4584bb8fb3e5e83c1de100401e84c9955a50e6eb1ea` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Appeal.java) | `1a30741b8e3d2810c73e81b541b884bc78b9c0d2ed43228d6b54e3a72ef3c51d` |
| [source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/AppealEvidence.java) | `66a7fe8f43d0e7c880ece51d9b5d0916b154a308ea8480353d8eb70b59a95473` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Ban.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Ban.java) | `825a01d0cca4c2793f94c762a831bce85ba88abb5023055074a05dce5c79cd04` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Banner.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Banner.java) | `184e6ac6bbd90d4b909b882c7e492c818cf53ee18d6087579164e2567f734912` |
| [source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/BannerDismissal.java) | `0bb59227cd0a81ec7387bb29db7642905ad46562d8cb62a0148dcc3d6b571a8e` |
| [source/backend/src/main/java/vn/ishare/administration/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/package-info.java) | `6c9d7611971b2f3b60cff2ea07a3137c8b2e903cb19b3b8e21c45a042ac21911` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Proposal.java) | `f1e016f8f23b53ca809d98690dc108723f83661c8f1909db2e6db5121e288b31` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Report.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Report.java) | `fe7d2faa255213f0fb03cb73c54038bd280ab1b4116bc16e59028691b5834ee2` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportCase.java) | `15beca1edf994a6c98ae86b8bb84df47dc1035497e84cddb4e80d7d354c15ff1` |
| [source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/ReportEvidence.java) | `6230b02dc072cc060a80b28c10a6344d7c5dc21e3cb6c45075a8a510b43f5cad` |
| [source/backend/src/main/java/vn/ishare/administration/entity/Warning.java](../../../../../../../source/backend/src/main/java/vn/ishare/administration/entity/Warning.java) | `398d54c6596a881f43268188e1def1052e0ea6ef23df2e05f5f424d9e33260b4` |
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
| [source/backend/src/main/java/vn/ishare/group/entity/Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java) | `8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java) | `7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java) | `19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java) | `f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341` |
| [source/backend/src/main/java/vn/ishare/group/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/package-info.java) | `3e8deed15042dade11c1f124ea3d41450c56f14487bfbda4eaf24e48c72fe2c0` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Badge.java) | `6e79411355b43adf31821e36dac142abe03c1941b2bf22147a1e5faf8ba9b7b4` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedBadge.java) | `d35e737ba456b11fa7c446cfc3f3067364e88a33982ab5641041c58d6ee787fc` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/EarnedTitle.java) | `6991fa0ee88a532d8a5f1785ec1f392b2fe5d1c67045a355a1e768f9c660fd49` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/Leaderboard.java) | `ef375928b10f3f0669ce516c174e70d4f23147c2cd5dbd07e1c05112b3f92188` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/LeaderboardEntry.java) | `39c10d911540d3a80e10aae3fa6a3ea8c97a2c5a1e24955dfa85843e287fd557` |
| [source/backend/src/main/java/vn/ishare/statistics/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/statistics/entity/package-info.java) | `6f5282663eedf962014b0348af6d5934ced54a0e2fef3fb7633c821318c64bb6` |
| [source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java) | `bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java) | `9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java) | `09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java) | `8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java) | `168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java) | `d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96` |
| [source/backend/src/main/java/vn/ishare/notification/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/package-info.java) | `d784400c0ee8b2d9134ba584e5d9258b64b90263e10e9778723db1fe6deb9f0c` |
| [source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java) | `48850cbed125b6c03d151ea311c45cd3d5a5377d42839ebef910ede621e5b7ca` |
| [source/backend/src/main/java/vn/ishare/ai/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/package-info.java) | `74550fbb1346604ac24b05366527a7d1fa248961fd7e8136897d324fb40bd160` |
| [source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java) | `9628112e05325a3c3a5140ecd025b125e62e2c46ea9fb34aff58f8754d7b60af` |

UserSessionRealtimeAdapter là integration adapter đề xuất của User/SSE do TV1 cung cấp. Nó đóng stream theo revoked session refs trong committed outcome; không sửa User state hoặc phát notification nghiệp vụ thứ hai.
