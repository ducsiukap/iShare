# Content workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV1; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Gom orchestration xuất bản, scan, vote/reward, comment/mention, poll và vòng đời Post do TV1 chủ trì. Group/System moderation và appeals có entry riêng nhưng dùng cùng publication-effect helper. Không chuyển toàn bộ luật của Post/AI/Statistics vào workflow.

- [post/upvote-content/design.md](../../post/upvote-content/design.md)
- [post/mention-in-content/design.md](../../post/mention-in-content/design.md)
- [post/delete-restore-post/design.md](../../post/delete-restore-post/design.md)
- [post/manage-poll/design.md](../../post/manage-poll/design.md)
- [post/hide-unhide-post/design.md](../../post/hide-unhide-post/design.md)
- [post/embedding-job/design.md](../../post/embedding-job/design.md)
- [group/review-group-posts/design.md](../../group/review-group-posts/design.md)
- [ai/moderate-content/design.md](../../ai/moderate-content/design.md)
- [statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md)
- [statistics/award-threshold-badges/design.md](../../statistics/award-threshold-badges/design.md)
- [notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Post editor/detail, comment/reply, upvote desired-state, close poll và restore/delete dùng controls/route canonical Post. Tạo bài/scan đủ mẫu tại bundle M03 Gemini, không tạo trang thứ hai. Submit trả trạng thái hiện hành; SSE là completion hint, không HTTP ack thay cho commit apply. GET/summarize/feed thuần không thành mutation workflow. PendingScanJob và CommentScanJob là trigger nội bộ.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class ContentFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class ContentApi {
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
    ContentFeatureBoundary --> ContentApi
    ContentApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant ContentFeatureBoundary as ContentFeatureBoundary
    participant ContentApi as ContentApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>ContentFeatureBoundary: submit(input)
    ContentFeatureBoundary->>ContentApi: submit(input)
    ContentApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>ContentApi: unwrapped data or structured error
    ContentApi-->>ContentFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>ContentFeatureBoundary: ApiError or network unknown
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
| Submit/edit/restore/rescan | Typed Post command + revision, role/group/current policy | Post/Topic attachment/selection + publication effects khi actual publish | PENDING ack không có nghĩa đã xuất bản; scan chạy riêng |
| Apply Post/Comment scan | Task identity + revision + typed AI result | Post state + Administration finding/warning + points khi cần + required notices | Commit rồi scan-completed; Comment >=0.9 trừ ngay, 0.5–<0.9 chỉ trừ sau staff violation |
| Upvote/rút | ContentKey + desired active, actual delta | Post vote + Statistics receipt/User total + badges + Notification batch | Một transaction; no-op không cộng điểm/notice lại |
| Comment/mention/poll | Command input đúng owner, publication/read gate | Post mention/diff/poll + Notification required | Không trùng notification từ hai caller |
| Permanent Post delete / direct Comment self-delete | Original removal identity + deadline/accounting | Post flags + Statistics debit + Interaction bookmark cleanup khi Post final | Group/parent indirect removal giữ điểm; retained source không physical delete |

Mỗi submit/apply/upvote/close/purge một transaction. AI call ngoài write transaction, apply dùng version fence. Required publication fanout cùng commit; needs_embedding chỉ là state Post, EmbeddingJob gọi AI riêng. CommentScanJob dùng cùng network/apply split, typed finding; high score direct hidden debit ngay, medium score chờ moderation conclusion. Không workflow→workflow gọi lồng gây thực thi points/publish hai lần.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class ContentWorkflowController {
        +submit(principal Principal, input SubmitInput) CommittedResult
        +applyScan(principal Principal, input ApplyScanInput) CommittedResult
        +setUpvote(principal Principal, input UpvoteInput) CommittedResult
        +lifecycle(principal Principal, input ContentLifecycleInput) CommittedResult
      }
    }
    namespace Workflow {
      class ContentWorkflowService {
        +submit(principal Principal, input SubmitInput) CommittedResult
        +applyScan(principal Principal, input ApplyScanInput) CommittedResult
        +setUpvote(principal Principal, input UpvoteInput) CommittedResult
        +lifecycle(principal Principal, input ContentLifecycleInput) CommittedResult
      }
      class ContentWorkflowServiceImpl {
        +submit(principal Principal, input SubmitInput) CommittedResult
        +applyScan(principal Principal, input ApplyScanInput) CommittedResult
        +setUpvote(principal Principal, input UpvoteInput) CommittedResult
        +lifecycle(principal Principal, input ContentLifecycleInput) CommittedResult
      }
      class ContentTransaction {
        +submit(plan LockPlan, input SubmitInput) CommittedResult
        +applyScan(plan LockPlan, input ApplyScanInput) CommittedResult
        +setUpvote(plan LockPlan, input UpvoteInput) CommittedResult
        +lifecycle(plan LockPlan, input ContentLifecycleInput) CommittedResult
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
      class PostService {
        +submit(actor ActorContext, command SubmitInput) SubmissionOutcome
      }
      class PostScanService {
        +callAi(task ScanTask) ScanResult
        +apply(task ScanTask, result ScanResult) ScanOutcome
      }
      class AiFindingsService {
        +apply(finding AiFinding) FindingOutcome
      }
      class UpvoteService {
        +setState(actor ActorContext, target ContentKey, active boolean) UpvoteDelta
      }
      class PointsService {
        +applyVote(context RewardContext, delta UpvoteDelta) PointsResult
        +deduct(context RewardContext, cause RemovalCause) PointsResult
      }
      class BadgeService {
        +checkThresholds(userId long, totalPoints int) BadgeAwards
      }
      class ContentPublicationEffects {
        +prepare(outcome PublicationOutcome) DeliveryRefs
      }
      class NotificationService {
        +prepareScan(outcome ScanOutcome) DeliveryRefs
        +recordMention(actor ActorContext, target UserRef, content ContentRef) DeliveryRefs
        +recordPollEnded(outcome PollOutcome) DeliveryRefs
      }
      class UpvoteNotificationService {
        +recordLocked(outcome UpvoteDelta) DeliveryRefs
      }
      class RewardNotificationService {
        +prepareBadges(awards BadgeAwards) DeliveryRefs
      }
      class CommentService {
        +create(actor ActorContext, input CommentInput) CommentOutcome
      }
      class MentionService {
        +sync(content ContentRef, document RichDocument, visibility Visibility) MentionDelta
      }
      class PollService {
        +close(actor ActorContext, key PollKey) PollOutcome
      }
      class PostLifecycleService {
        +markPermanent(key PostKey) PermanenceContext
      }
      class BookmarkCleanupService {
        +removeForPermanentPost(id long) long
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
    namespace ScanCoordinator {
      class ContentScanCoordinator {
        +scan(task ScanTask) void
      }
      class PendingScanJob {
        +tick() void
      }
    }
    ContentWorkflowController --> ContentWorkflowService
    ContentWorkflowServiceImpl ..|> ContentWorkflowService
    ContentWorkflowServiceImpl --> ContentTransaction
    ContentWorkflowServiceImpl --> WorkflowPreflight
    ContentWorkflowServiceImpl --> NotificationDeliveryAdapter
    ContentTransaction --> UserActionService
    ContentTransaction --> WorkflowResultMapper
    ContentTransaction --> PostService
    ContentTransaction --> PostScanService
    ContentTransaction --> AiFindingsService
    ContentTransaction --> UpvoteService
    ContentTransaction --> PointsService
    ContentTransaction --> BadgeService
    ContentTransaction --> ContentPublicationEffects
    ContentTransaction --> NotificationService
    ContentTransaction --> UpvoteNotificationService
    ContentTransaction --> RewardNotificationService
    ContentTransaction --> CommentService
    ContentTransaction --> MentionService
    ContentTransaction --> PollService
    ContentTransaction --> PostLifecycleService
    ContentTransaction --> BookmarkCleanupService
    PendingScanJob --> ContentScanCoordinator
    ContentScanCoordinator --> PostScanService
    ContentScanCoordinator --> ContentWorkflowService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### submit-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ContentWorkflowController as ContentWorkflowController
    participant ContentWorkflowService as ContentWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ContentTransaction as ContentTransaction
    participant UserActionService as UserActionService
    participant PostService as PostService
    participant ContentPublicationEffects as ContentPublicationEffects
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ContentWorkflowController->>ContentWorkflowService: submit(principal,input)
    ContentWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ContentWorkflowService: LockPlan
    ContentWorkflowService->>ContentTransaction: submit(plan,input)
    ContentTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ContentTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ContentTransaction->>PostService: submit(actor,command)
    PostService-->>ContentTransaction: SubmissionOutcome
    opt actual publication without scan
    ContentTransaction->>ContentPublicationEffects: prepare(publication)
    ContentPublicationEffects-->>ContentTransaction: DeliveryRefs
    end
    ContentTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ContentTransaction: CommittedResult candidate
    ContentTransaction-->>ContentWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ContentTransaction-->>ContentWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ContentTransaction-->>ContentWorkflowService: failure after rollback
    end
    opt result committed
    ContentWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ContentWorkflowService-->>ContentWorkflowController: typed outcome and committed status
```

[![Sequence — submit-sequence](diagrams/submit-sequence.svg)](diagrams/submit-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Post owner kiểm actor/group/classification và revision, lưu text/attachments/Topic selection theo canonical publish design. Không gọi provider trong request transaction.

8. Outcome phân biệt DRAFT/PENDING/actual publication, needs_embedding và generation. Chỉ actual first publication đi publication effects.

9. Workflow helper đồng bộ mentions/recipient scope và Notification first-public-post theo canonical sources. Không Post domain gọi workflow.

10. Required notices và first-public marker lưu cùng publication, fail rollback; không tạo duplicate khi edit/resubmit.

11. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

12. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

13. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

14. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

15. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

16. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

17. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### scan-network-sequence

```mermaid
sequenceDiagram
    autonumber
    participant PendingScanJob as PendingScanJob
    participant ContentScanCoordinator as ContentScanCoordinator
    participant PostScanService as PostScanService
    participant ContentWorkflowService as ContentWorkflowService
    PendingScanJob->>ContentScanCoordinator: scan(task)
    ContentScanCoordinator->>PostScanService: callAi(task)
    PostScanService-->>ContentScanCoordinator: ScanResult
    ContentScanCoordinator->>ContentWorkflowService: applyScan(principal,input)
```

[![Sequence — scan-network-sequence](diagrams/scan-network-sequence.svg)](diagrams/scan-network-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Task do Post owner claim/snapshot bằng stable revision. Lịch là trigger, không cấp quyền apply kết quả cũ.

2. Gọi AI ngoài write transaction, theo một retry budget tối đa hai attempts do AI/caller contract phân trách nhiệm. Không giữ User/Post locks qua provider.

3. Typed result chứa subject/revision/finding hoặc exhausted failure; raw không đưa cho frontend và không tự publish.

4. Đóng gói trusted system principal và task/result vào ApplyScanInput, gọi transaction apply riêng. Đổi revision/status/flag trong lúc chờ phải recheck theo policy caller.

<!-- sequence-steps:authored:end -->

### apply-scan-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ContentWorkflowController as ContentWorkflowController
    participant ContentWorkflowService as ContentWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ContentTransaction as ContentTransaction
    participant UserActionService as UserActionService
    participant PostScanService as PostScanService
    participant AiFindingsService as AiFindingsService
    participant ContentPublicationEffects as ContentPublicationEffects
    participant NotificationService as NotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ContentWorkflowController->>ContentWorkflowService: applyScan(principal,input)
    ContentWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ContentWorkflowService: LockPlan
    ContentWorkflowService->>ContentTransaction: applyScan(plan,input)
    ContentTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ContentTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ContentTransaction->>PostScanService: apply(task,result)
    PostScanService-->>ContentTransaction: ScanOutcome
    opt actual finding needs administration
    ContentTransaction->>AiFindingsService: apply(finding)
    end
    opt actual first publication
    ContentTransaction->>ContentPublicationEffects: prepare(publication)
    end
    ContentTransaction->>NotificationService: prepareScan(outcome)
    ContentTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ContentTransaction: CommittedResult candidate
    ContentTransaction-->>ContentWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ContentTransaction-->>ContentWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ContentTransaction-->>ContentWorkflowService: failure after rollback
    end
    opt result committed
    ContentWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ContentWorkflowService-->>ContentWorkflowController: typed outcome and committed status
```

[![Sequence — apply-scan-sequence](diagrams/apply-scan-sequence.svg)](diagrams/apply-scan-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Post owner khóa/recheck generation và current state trước apply. Stale result không publish, warn hoặc notify.

8. Outcome là first publication, system/group pending hoặc reject theo role/group/score matrix nguồn; không lấy một threshold chung cho mọi loại actor.

9. Administration ghi đúng report/warning một lần theo scan generation; không AI tự ban.

10. Chuẩn bị mọi required publication notices, mention và embedding marker trong owner transaction, không call embedding provider.

11. Notification owner map đúng event gộp/kết quả scan; commit cùng state/finding. Sau commit adapter gửi post.scan-completed, mất SSE thì refetch Post.

12. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

13. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

14. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

15. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

16. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

17. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

18. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### upvote-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ContentWorkflowController as ContentWorkflowController
    participant ContentWorkflowService as ContentWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ContentTransaction as ContentTransaction
    participant UserActionService as UserActionService
    participant UpvoteService as UpvoteService
    participant PointsService as PointsService
    participant BadgeService as BadgeService
    participant RewardNotificationService as RewardNotificationService
    participant UpvoteNotificationService as UpvoteNotificationService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ContentWorkflowController->>ContentWorkflowService: setUpvote(principal,input)
    ContentWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ContentWorkflowService: LockPlan
    ContentWorkflowService->>ContentTransaction: setUpvote(plan,input)
    ContentTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ContentTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ContentTransaction->>UpvoteService: setState(actor,target,active)
    UpvoteService-->>ContentTransaction: UpvoteDelta
    opt actual eligible transition
    ContentTransaction->>PointsService: applyVote(context,delta)
    PointsService-->>ContentTransaction: PointsResult
    opt actual positive increase
    ContentTransaction->>BadgeService: checkThresholds(userId,totalPoints)
    BadgeService-->>ContentTransaction: BadgeAwards
    ContentTransaction->>RewardNotificationService: prepareBadges(awards)
    end
    ContentTransaction->>UpvoteNotificationService: recordLocked(delta)
    end
    ContentTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ContentTransaction: CommittedResult candidate
    ContentTransaction-->>ContentWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ContentTransaction-->>ContentWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ContentTransaction-->>ContentWorkflowService: failure after rollback
    end
    opt result committed
    ContentWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ContentWorkflowService-->>ContentWorkflowController: typed outcome and committed status
```

[![Sequence — upvote-sequence](diagrams/upvote-sequence.svg)](diagrams/upvote-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Post owner kiểm cờ access, visibility/self/group/parent và ghi desired state theo lock target. State không đổi trả delta.changed=false, không toggle ngầm.

8. Delta chứa actual transition/event identity, beneficiary, content kind, time và accounting state. Không dùng body amount để cộng điểm.

9. Statistics gọi User.addPoints và own canonical receipt trong cùng transaction. Cờ Gamification tắt không tự ngừng điểm; gate thao tác thuộc Post.

10. Result chứa tổng mới và replay/changed, checked overflow. Chỉ actual positive increase check badge.

11. Trao tất cả missing thresholds, không thu hồi badge khi điểm giảm và không trao lại sau replay.

12. Chỉ các rows vừa tạo cùng ngày đạt đầu tiên.

13. Lưu mỗi badge mới một notice, không milestone email/notice riêng.

14. Chỉ một caller ghi batching upvote 5 phút theo policy Notification. Không PointsService tạo bản thứ hai; rút/re-up dùng counted-user/window semantics canonical.

15. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

16. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

17. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

18. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

19. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

20. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

21. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

### content-dependent-writes-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ContentWorkflowController as ContentWorkflowController
    participant ContentWorkflowService as ContentWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ContentTransaction as ContentTransaction
    participant UserActionService as UserActionService
    participant CommentService as CommentService
    participant MentionService as MentionService
    participant NotificationService as NotificationService
    participant PollService as PollService
    participant PostLifecycleService as PostLifecycleService
    participant PointsService as PointsService
    participant BookmarkCleanupService as BookmarkCleanupService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ContentWorkflowController->>ContentWorkflowService: lifecycle(principal,input)
    ContentWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ContentWorkflowService: LockPlan
    ContentWorkflowService->>ContentTransaction: lifecycle(plan,input)
    ContentTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ContentTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt create comment or reply
    ContentTransaction->>CommentService: create(actor,input)
    CommentService-->>ContentTransaction: CommentOutcome
    ContentTransaction->>MentionService: sync(content,document,visibility)
    MentionService-->>ContentTransaction: MentionDelta
    ContentTransaction->>NotificationService: recordMention(actor,target,content)
    else close poll by user or job
    ContentTransaction->>PollService: close(actor,key)
    PollService-->>ContentTransaction: PollOutcome
    ContentTransaction->>NotificationService: recordPollEnded(outcome)
    else purge expired soft deleted post
    ContentTransaction->>PostLifecycleService: markPermanent(key)
    PostLifecycleService-->>ContentTransaction: PermanenceContext
    ContentTransaction->>PointsService: deduct(context,cause)
    ContentTransaction->>BookmarkCleanupService: removeForPermanentPost(id)
    end
    ContentTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ContentTransaction: CommittedResult candidate
    ContentTransaction-->>ContentWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ContentTransaction-->>ContentWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ContentTransaction-->>ContentWorkflowService: failure after rollback
    end
    opt result committed
    ContentWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ContentWorkflowService-->>ContentWorkflowController: typed outcome and committed status
```

[![Sequence — content-dependent-writes-sequence](diagrams/content-dependent-writes-sequence.svg)](diagrams/content-dependent-writes-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Post owner kiểm quyền/limit/parent và tạo Comment, không Chat hoặc Interaction sở hữu comment.

8. Result có content ref, document và visibility, không public-notify nội dung chưa được phép.

9. Owner lưu mention diff; Notification chỉ nhận actual new eligible recipients. Không notify theo raw text regex từ frontend.

10. Safe target IDs và cause cho reply/mention dedup theo Notification contract.

11. Mỗi actual eligible mention/reply map đúng event; recipient policy/self/mute do Notification, scope do Post owner.

12. Post owner chỉ actual OPEN→CLOSED sinh outcome; job expiry và manual close dùng cùng invariant.

13. Already closed trả no-op để không gửi notice lần hai.

14. Chỉ actual close mới persist POLL_ENDED; không biến vote/change vote thành close notice.

15. Recheck soft-delete cycle và đủ 7 ngày; retain data, chỉ chuyển trạng thái không thể khôi phục theo nguồn.

16. Cause POST_SELF_FINAL_DELETE và original identity; không lấy group removal làm trực tiếp trừ điểm.

17. Trừ đúng lần theo receipt/accounting flags, giữ badge đã đạt; không trừ ngay lúc soft delete Post.

18. Interaction cleanup bắt buộc cùng transaction, không sau commit.

19. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

20. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

21. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

22. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

23. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

24. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

25. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

WorkflowInput union: SubmitInput{postId?,revision,document,groupId?,topicSelection,attachments}; ApplyScanInput{task,result}; UpvoteInput{target,active}; CommentInput{postId,parentCommentId?,document}; PollCloseInput{pollKey}; PurgeInput{postId,deleteCycle}. owner result/source fields giữ canonical thiết kế; create-submit M03 đại diện cần đọc cùng Post source. PublicationEffects helper trả delivery refs và actual transition, không expose author ẩn danh, not raw AI scores. Post/Topic validation theo guard; User lock plan gồm author/actor/target recipients cần ghi theo owner.

## 7. Failure, concurrency và đánh đổi

AI off/admin bypass và manual queue theo role/group matrix, không blanket publish hết khi provider fail. Source edit/scan race và history GAP vẫn mở. Post flag/account/Topic đổi lúc network chờ cần caller recheck. No-op setState không lấy receipt mới để cộng lại. Required Notification/ledger/cleanup failure rollback toàn command, không chỉ log. Không tự trừ điểm vì group remove/kick hoặc soft Post delete; không hoàn comment. Comment create return trước scan không được hiểu đã kiểm duyệt cuối.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Chạy Post submit→AI fail exhausted→đúng system/group queue, không publish mặc định.
- IMP-02: Revision đổi trước apply không warn, trừ điểm hoặc thông báo từ kết quả cũ.
- IMP-03: Concurrent same desired upvote chỉ một delta; re-up legitimate xử lý đúng event identity.
- IMP-04: Fail badge/Notification persistence rollback vote, total và receipt.
- IMP-05: Gamification OFF vẫn bookkeeping khi thao tác hợp lệ/bypass; đúng FR-M12-08.
- IMP-06: Comment >=0.9 debit ngay; 0.5–<0.9 chưa debit trước staff conclusion.
- IMP-07: Poll close job/manual cạnh tranh chỉ một POLL_ENDED.
- IMP-08: Post soft delete chưa debit; purge sau7d chỉ một debit/cleanup; restore thắng khóa phải skip purge.
- IMP-09: Publication qua group approval hoặc appeal không nhân first-post/mention effects.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- WF-01: dùng FR-M12-08 thay ví dụ gate bookkeeping trong ARCH §8.3.
- WF-03: align Post upvote history với RewardOperation trước gen schema.
- WF-05: publication fanout cùng transaction cần benchmark, không batch commit tùy ý.
- AI/Post/Topic source GAP về scan revision, cờ và history còn mở.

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
| [.agents/.gpt/system_analysis/output/class-design/post/upvote-content/design.md](../../post/upvote-content/design.md) | `f2123ac05c99d938f5d4eecb04b8ca29e1c8d079a96bf581d78db09223331448` |
| [.agents/.gpt/system_analysis/output/class-design/post/mention-in-content/design.md](../../post/mention-in-content/design.md) | `9168667ff2de05fa036f7b645176e76d2ba98c79cf54040d8328b180b282bd09` |
| [.agents/.gpt/system_analysis/output/class-design/post/delete-restore-post/design.md](../../post/delete-restore-post/design.md) | `ee8be5a363b0412598d88669c0653318747f11acb104548e1b0be59652c9d6b7` |
| [.agents/.gpt/system_analysis/output/class-design/post/manage-poll/design.md](../../post/manage-poll/design.md) | `9bf4f1d91165c812015b464ece5a31f34b73eda297954424bd6231f3debc0e44` |
| [.agents/.gpt/system_analysis/output/class-design/post/hide-unhide-post/design.md](../../post/hide-unhide-post/design.md) | `8b394996f540bed4cd66490a4cbf113737a9ae1aefea1e429c1b9b7f6e0cdeeb` |
| [.agents/.gpt/system_analysis/output/class-design/post/embedding-job/design.md](../../post/embedding-job/design.md) | `dd7cb986e4b0e1abbb48f009ae218b021bfbb31b342cc10e7e098d2867a9c295` |
| [.agents/.gpt/system_analysis/output/class-design/group/review-group-posts/design.md](../../group/review-group-posts/design.md) | `bcb7bead55c8bc3079300a4b8813ddc75dc2f2fab87c595deffb8a03fcfd37ac` |
| [.agents/.gpt/system_analysis/output/class-design/ai/moderate-content/design.md](../../ai/moderate-content/design.md) | `c2138925c256bd036249d30936a174ce42c4df91e1f24e1c7b950884050076e6` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/apply-reverse-reward-points/design.md](../../statistics/apply-reverse-reward-points/design.md) | `f40b17a6abeb43444c5575f24c4ecc1df17a94553addfeaef0ccb3cd13d53589` |
| [.agents/.gpt/system_analysis/output/class-design/statistics/award-threshold-badges/design.md](../../statistics/award-threshold-badges/design.md) | `cc845bdebdc9355cccfae6ff0e5da89cfdef2b036229006b8f6326439f25c3b2` |
| [.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md) | `d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3` |
| [docs/specs/fr/FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md) | `7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430` |
| [docs/specs/scenarios/M12/SC-M12.md](../../../../../../../docs/specs/scenarios/M12/SC-M12.md) | `2a6d2360bc2b254b45cdb3d1d015f0c7b5eff4eb430569414a499849b1af3099` |
| [docs/specs/us/US-M12.md](../../../../../../../docs/specs/us/US-M12.md) | `9528b1ec4c5c7e61336126d1d6c53c79ea2b7d2db6434b2dd61056d4057f74d9` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M03/SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) | `cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687` |
| [docs/specs/us/US-M03.md](../../../../../../../docs/specs/us/US-M03.md) | `f31b294060b86ffbc41009b08e9580f4b7dfee31302be91ace9c9a89a78edbb6` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/fr/FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md) | `a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0` |
| [docs/specs/fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md) | `1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307` |
| [docs/specs/scenarios/M11/SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) | `9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b` |
| [docs/specs/us/US-M11.md](../../../../../../../docs/specs/us/US-M11.md) | `3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76` |
| [docs/specs/fr/FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md) | `8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/fr/FR-M15.md](../../../../../../../docs/specs/fr/FR-M15.md) | `a35e509a64d314b76ddb49a2c077b360e6a70dd6366123b7900917f19780d3a1` |
| [docs/specs/us/US-M15.md](../../../../../../../docs/specs/us/US-M15.md) | `f14d00fd3a680e2914a13115d9d6a1f1f8ce7418e1cdafffcf57189b0f25f94a` |
| [docs/specs/scenarios/M15/SC-M15.md](../../../../../../../docs/specs/scenarios/M15/SC-M15.md) | `db152d9ecab770e7441ca4584bb8fb3e5e83c1de100401e84c9955a50e6eb1ea` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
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
| [source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java) | `79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe` |
| [source/backend/src/main/java/vn/ishare/topic/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/package-info.java) | `74ef58210c6d5a22904c8a94e3fd34973af243e4136bd716ce1ac45b149ea3d1` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java) | `cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java) | `2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36` |
| [source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java) | `72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java) | `81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java) | `9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java) | `90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java) | `b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c` |
| [source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java) | `48850cbed125b6c03d151ea311c45cd3d5a5377d42839ebef910ede621e5b7ca` |
| [source/backend/src/main/java/vn/ishare/ai/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/package-info.java) | `74550fbb1346604ac24b05366527a7d1fa248961fd7e8136897d324fb40bd160` |
| [source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java) | `9628112e05325a3c3a5140ecd025b125e62e2c46ea9fb34aff58f8754d7b60af` |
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
| [source/backend/src/main/java/vn/ishare/group/entity/Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java) | `8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java) | `7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java) | `19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2` |
| [source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java) | `f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341` |
| [source/backend/src/main/java/vn/ishare/group/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/package-info.java) | `3e8deed15042dade11c1f124ea3d41450c56f14487bfbda4eaf24e48c72fe2c0` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java) | `f0f8f4d7d49c6453abb34640838598105452bcefa67fa3d3f217a75b5c2804dd` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java) | `a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java) | `9a6e1e94dc0369035dd5c21731cf0da40c02cdd7ce95f9e560eaf4af2e51b188` |

## Mẫu đại diện M03 cần đọc cùng

[detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md) — dùng cấu trúc submit/scan/publish, đối chiếu ADR hiện hành và version/failure policy AI; không sao chép wire error cũ trái numeric envelope.

| Nguồn | SHA-256 |
|---|---|
| [.agents/.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md) | `156614c30619a437284f585924265306ada29c5b13bdb25b6599220d9704edcc` |
