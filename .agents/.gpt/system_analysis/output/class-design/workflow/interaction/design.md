# Interaction workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV2; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Orchestration relation commands giữa User/Post/Topic và Interaction, với first-follow Notification. Các owner cleanup methods là dependency của Account/Content/Topic, không tạo coordinator mới cho mỗi foreign key.

- [interaction/follow-unfollow-user-topic/design.md](../../interaction/follow-unfollow-user-topic/design.md)
- [interaction/bookmark-unbookmark-post/design.md](../../interaction/bookmark-unbookmark-post/design.md)
- [interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md)
- [notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md)
- [topic/merge-topics/design.md](../../topic/merge-topics/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

Follow controls ở profile/Topic và bookmark ở Post giữ routes canonical. Public list/read chỉ dùng owner queries. Cleanup/transfer do Account/Content/Topic transaction gọi owner Interaction ports, không gọi ngược InteractionWorkflowService từ domain module. Không gắn Notification vào bookmark hoặc Topic follow.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class InteractionFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class InteractionApi {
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
    InteractionFeatureBoundary --> InteractionApi
    InteractionApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant InteractionFeatureBoundary as InteractionFeatureBoundary
    participant InteractionApi as InteractionApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>InteractionFeatureBoundary: submit(input)
    InteractionFeatureBoundary->>InteractionApi: submit(input)
    InteractionApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>InteractionApi: unwrapped data or structured error
    InteractionApi-->>InteractionFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>InteractionFeatureBoundary: ApiError or network unknown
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
| Follow/unfollow USER | username resolve current target, desired state | Interaction relation + first-lifetime follower notice khi thực sự eligible | Không tạo lại notice khi re-follow |
| Follow/unfollow TOPIC | Live Topic ID + desired state | Interaction relation, Topic guard validation | Không Notification |
| Bookmark/unbookmark | Post ID + desired state, current Post grant | Interaction bookmark row | Không Notification, hidden/retained access không tự cấp |
| Account/Post cleanup, Topic transfer | Verified owner transition + stable IDs | Interaction own bulk delete/transfer dedup | REQUIRED cùng caller transaction; không riêng endpoint cleanup |

User actor/target IDs preplan và khóa tăng dần trước relation writes. Topic follow tham gia catalog guard protocol. Notification first-pair check và insert phải serialize cả khi chưa có row; unique/existing lifetime marker theo Notification source. Bookmark cleanup không giao sau commit chỉ để giảm transaction.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class InteractionWorkflowController {
        +setRelation(principal Principal, input RelationInput) CommittedResult
      }
    }
    namespace Workflow {
      class InteractionWorkflowService {
        +setRelation(principal Principal, input RelationInput) CommittedResult
      }
      class InteractionWorkflowServiceImpl {
        +setRelation(principal Principal, input RelationInput) CommittedResult
      }
      class InteractionTransaction {
        +setRelation(plan LockPlan, input RelationInput) CommittedResult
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
      class FollowService {
        +setUser(actor ActorContext, target UserRef, desired boolean) FollowOutcome
        +setTopic(actor ActorContext, topic TopicRef, desired boolean) FollowOutcome
      }
      class TopicCatalogService {
        +requireFollowable(id long) TopicRef
      }
      class NotificationService {
        +onFirstFollow(outcome FollowOutcome) DeliveryRefs
      }
      class BookmarkService {
        +setState(actor ActorContext, post PostRef, desired boolean) BookmarkOutcome
      }
      class PostAccessService {
        +requireBookmarkable(actor ActorContext, postId long) PostRef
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
    InteractionWorkflowController --> InteractionWorkflowService
    InteractionWorkflowServiceImpl ..|> InteractionWorkflowService
    InteractionWorkflowServiceImpl --> InteractionTransaction
    InteractionWorkflowServiceImpl --> WorkflowPreflight
    InteractionWorkflowServiceImpl --> NotificationDeliveryAdapter
    InteractionTransaction --> UserActionService
    InteractionTransaction --> WorkflowResultMapper
    InteractionTransaction --> FollowService
    InteractionTransaction --> TopicCatalogService
    InteractionTransaction --> NotificationService
    InteractionTransaction --> BookmarkService
    InteractionTransaction --> PostAccessService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### interaction-relation-sequence

```mermaid
sequenceDiagram
    autonumber
    participant InteractionWorkflowController as InteractionWorkflowController
    participant InteractionWorkflowService as InteractionWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant InteractionTransaction as InteractionTransaction
    participant UserActionService as UserActionService
    participant FollowService as FollowService
    participant NotificationService as NotificationService
    participant TopicCatalogService as TopicCatalogService
    participant PostAccessService as PostAccessService
    participant BookmarkService as BookmarkService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    InteractionWorkflowController->>InteractionWorkflowService: setRelation(principal,input)
    InteractionWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>InteractionWorkflowService: LockPlan
    InteractionWorkflowService->>InteractionTransaction: setRelation(plan,input)
    InteractionTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>InteractionTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt follow or unfollow user
    InteractionTransaction->>FollowService: setUser(actor,target,desired)
    FollowService-->>InteractionTransaction: FollowOutcome
    opt actual created user follow
    InteractionTransaction->>NotificationService: onFirstFollow(outcome)
    end
    else follow or unfollow topic
    InteractionTransaction->>TopicCatalogService: requireFollowable(id)
    TopicCatalogService-->>InteractionTransaction: TopicRef
    InteractionTransaction->>FollowService: setTopic(actor,topic,desired)
    else save or unsave bookmark
    InteractionTransaction->>PostAccessService: requireBookmarkable(actor,postId)
    PostAccessService-->>InteractionTransaction: PostRef
    InteractionTransaction->>BookmarkService: setState(actor,post,desired)
    end
    InteractionTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>InteractionTransaction: CommittedResult candidate
    InteractionTransaction-->>InteractionWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    InteractionTransaction-->>InteractionWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    InteractionTransaction-->>InteractionWorkflowService: failure after rollback
    end
    opt result committed
    InteractionWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    InteractionWorkflowService-->>InteractionWorkflowController: typed outcome and committed status
```

[![Sequence — interaction-relation-sequence](diagrams/interaction-relation-sequence.svg)](diagrams/interaction-relation-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Interaction kiểm target/actor hiện hành qua locked User projections rồi desired-state insert/delete. Self/current target visibility theo canonical, không apply một luật ACTIVE-only chưa chốt cho DEACTIVATED.

8. Outcome.created chỉ actual insert mới, không đủ chứng minh lần đầu trong đời.

9. Notification kiểm lịch sử/dedup pair trong cùng transaction. Unfollow/re-follow không xóa lịch sử hoặc gửi lần nữa, không tự subscribe Topic.

10. Topic owner resolve live target và dùng guard protocol với merge/delete. Tombstone không thể follow lại dù UI cache còn row.

11. Safe FK ref cho Interaction, không lấy nguyên Topic graph.

12. TopicFollow desired state; không có Notification cho Topic follow hoặc bài mới trong Topic.

13. Post owner recheck quyền read/save hiện tại, không phép bookmark retained bài chỉ staff contextual view được đọc.

14. Current grant/ref tối thiểu, không entity graph hoặc leak author anonymous.

15. Interaction owner áp desired-state và bảo vệ unique; không tạo notification và không tự thay thời điểm bookmark cũ theo một retry unknown.

16. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

17. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

18. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

19. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

20. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

21. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

22. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

WorkflowInput là union UserFollowInput{username,desired}; TopicFollowInput{topicId,desired}; BookmarkInput{postId,desired}. FollowOutcome{created,removed,kind,actorId,targetId}; FollowState/BookmarkState public giữ owner DTO, không trả lifetime notification history. Target id từ username do User owner resolve/recheck, body không gán actor/recipient. CleanupReceipt/TransferReceipt chỉ counts và refs, không expose identities người theo dõi ngoài quyền.

## 7. Failure, concurrency và đánh đổi

Current target DELETED hoặc Post inaccessible phải reject theo owner, không coi missing dependency là empty/success. Cạnh tranh merge/Topic follow không được tạo orphan. Network unknown refetch relation state, không tự toggle. Khác biệt tên adapter là integration decision, không gọi lần lượt mọi alias.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Two first-follow transactions tạo tối đa một lifetime notice đúng pair.
- IMP-02: Unfollow/re-follow không xóa lịch sử notice hoặc gửi lại.
- IMP-03: Bookmark/Topic follow không tạo notification/email.
- IMP-04: Post mất quyền hoặc Topic bị retire giữa load và submit phải reject current command.
- IMP-05: Required Notification fail rollback Follow insert.
- IMP-06: Cleanup/transfer failure rollback Account/Post/Topic caller; no foreign SQL.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- GAP Interaction target DEACTIVATED và cleanup ordering giữ theo canonical REVIEW.
- WF-04: thống nhất facade tên cleanup và Follow lifetime dedup Notification.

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
| [.agents/.gpt/system_analysis/output/class-design/interaction/follow-unfollow-user-topic/design.md](../../interaction/follow-unfollow-user-topic/design.md) | `7934f7a820feed343b812f568e0b3c58af8324cc580fb0ded702dcff7423a5fc` |
| [.agents/.gpt/system_analysis/output/class-design/interaction/bookmark-unbookmark-post/design.md](../../interaction/bookmark-unbookmark-post/design.md) | `f720fed4e2755869de1a6decea90dc71530e2a6027db82ccfd4d8ac5615e3579` |
| [.agents/.gpt/system_analysis/output/class-design/interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md) | `d67e2c310f9991a518807e57a9d2a5a6a22130b8443034129463167e7fd2ded5` |
| [.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md](../../notification/produce-dispatch-notifications/design.md) | `d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3` |
| [.agents/.gpt/system_analysis/output/class-design/topic/merge-topics/design.md](../../topic/merge-topics/design.md) | `f30c5a186e30012dc454bf0d1ec2103cb773be0c80fd99c985d026a1b9fa3507` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [docs/specs/fr/FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md) | `eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa` |
| [docs/specs/scenarios/M05/SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md) | `260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764` |
| [docs/specs/us/US-M05.md](../../../../../../../docs/specs/us/US-M05.md) | `1068c2ef4dc86d394fdbdc217b04153cfa69ea12ae996ac95a758aba92eac55b` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/fr/FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md) | `3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java) | `f0f8f4d7d49c6453abb34640838598105452bcefa67fa3d3f217a75b5c2804dd` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java) | `a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java) | `9a6e1e94dc0369035dd5c21731cf0da40c02cdd7ce95f9e560eaf4af2e51b188` |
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
| [source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java) | `79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe` |
| [source/backend/src/main/java/vn/ishare/topic/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/package-info.java) | `74ef58210c6d5a22904c8a94e3fd34973af243e4136bd716ce1ac45b149ea3d1` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java) | `cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java) | `2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36` |
| [source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java) | `72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java) | `81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java) | `9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java) | `90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java) | `b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c` |
| [source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java) | `bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java) | `9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java) | `09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d` |
| [source/backend/src/main/java/vn/ishare/notification/entity/Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java) | `8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java) | `168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8` |
| [source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java) | `d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96` |
| [source/backend/src/main/java/vn/ishare/notification/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/package-info.java) | `d784400c0ee8b2d9134ba584e5d9258b64b90263e10e9778723db1fe6deb9f0c` |
