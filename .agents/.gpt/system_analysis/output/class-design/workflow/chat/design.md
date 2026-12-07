# Chat workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV2; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Chat orchestration do TV2 chủ trì với Notification/User/SSE của TV1. Messaging legacy alignment là canonical codegen adapter; workflow không tạo UI Chat mới hoặc bảng delivery queue.

- [chat/messaging-contract-alignment/design.md](../../chat/messaging-contract-alignment/design.md)
- [chat/read-conversation-history/design.md](../../chat/read-conversation-history/design.md)
- [chat/change-chat-approval-policy/design.md](../../chat/change-chat-approval-policy/design.md)
- [chat/leave-chat-group/design.md](../../chat/leave-chat-group/design.md)
- [chat/remove-chat-member/design.md](../../chat/remove-chat-member/design.md)
- [chat/recover-unavailable-chat-admin/design.md](../../chat/recover-unavailable-chat-admin/design.md)
- [notification/chat-popup-and-badge/design.md](../../notification/chat-popup-and-badge/design.md)
- [chat/CONTRACTS.md](../../chat/CONTRACTS.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

POST /conversations/{id}/messages, POST /conversations/{id}/read và recall giữ routes canonical; PATCH /conversations/{id} chỉ một union handler rename hoặc approval. Các membership commands map đúng Chat routes; GET history không markRead ngầm. Shared SSE không đổi endpoint/transport. Reconnect refetch DB, không replay send/recall.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class ChatFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class ChatApi {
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
    ChatFeatureBoundary --> ChatApi
    ChatApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant ChatFeatureBoundary as ChatFeatureBoundary
    participant ChatApi as ChatApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>ChatFeatureBoundary: submit(input)
    ChatFeatureBoundary->>ChatApi: submit(input)
    ChatApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>ChatApi: unwrapped data or structured error
    ChatApi-->>ChatFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>ChatFeatureBoundary: ApiError or network unknown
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
| Send | SendMessageInput{conversationId,text}; current actor/member | Chat Message + sender read marker, prepared Notification metadata | Sau commit ChatRealtime.pushMessage và popup/badge dispatch |
| Read/recall | ReadInput latest visible ID / own message ID | Chat marker monotonic hoặc recall state | Sau commit pushRead/pushRecalled, payload viewer-specific redacted |
| Membership/policy | Typed union command + preplan pending users | Chat member/request/policy + Notification mute cleanup required | Dispatch chỉ current recipients, former cutoff không leak |
| Admin recovery job | Conversation ID + candidate User states/sanction eligibility | Chat role/member changes sau recheck | Group M11 succession độc lập; nguồn chưa chốt tie giữ decision |

Mọi command User locks đã preplan rồi Conversation/member/message/pending locks. Direct pair creation serialize cả khi chưa có conversation; bulk OFF recheck pending set và cap, không lấy User lock muộn. Required mute cleanup cùng transaction leave/kick; ChatRealtime.pushMessage/pushRead/pushRecalled và NotificationChatDispatcher.dispatchAfterCommit do NotificationDeliveryAdapter chạy sau proxy commit.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class ChatWorkflowController {
        +send(principal Principal, input SendMessageInput) CommittedResult
        +mutate(principal Principal, input ChatMutationInput) CommittedResult
        +recover(principal Principal, input RecoveryInput) CommittedResult
      }
    }
    namespace Workflow {
      class ChatWorkflowService {
        +send(principal Principal, input SendMessageInput) CommittedResult
        +mutate(principal Principal, input ChatMutationInput) CommittedResult
        +recover(principal Principal, input RecoveryInput) CommittedResult
      }
      class ChatWorkflowServiceImpl {
        +send(principal Principal, input SendMessageInput) CommittedResult
        +mutate(principal Principal, input ChatMutationInput) CommittedResult
        +recover(principal Principal, input RecoveryInput) CommittedResult
      }
      class ChatTransaction {
        +send(plan LockPlan, input SendMessageInput) CommittedResult
        +mutate(plan LockPlan, input ChatMutationInput) CommittedResult
        +recover(plan LockPlan, input RecoveryInput) CommittedResult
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
      class MessageService {
        +send(actor ActorContext, input SendMessageInput) MessageOutcome
        +recall(actor ActorContext, messageId long) RecallOutcome
      }
      class ChatReadService {
        +markRead(actor ActorContext, input ReadInput) ReadOutcome
      }
      class ConversationCommandService {
        +apply(actor ActorContext, input ConversationInput) ConversationOutcome
      }
      class NotificationChatDispatcher {
        +prepare(messageOutcome MessageOutcome) ChatDeliveryPlan
        +dispatchAfterCommit(plan ChatDeliveryPlan) void
      }
      class MuteService {
        +clearForDeparture(userId long, conversationId long) void
      }
      class ChatRealtimeService {
        +pushMessage(outcome MessageOutcome) void
        +pushRecalled(outcome RecallOutcome) void
        +pushRead(outcome ReadOutcome) void
      }
      class UserStateQueryService {
        +recoveryStates(ids List~Long~) RecoveryUserMap
      }
      class SanctionEligibilityService {
        +chatAdminRecoveryEligibility(ids List~Long~, now Instant) RecoveryEligibility
      }
      class ChatAdminRecoveryService {
        +recover(context RecoveryContext, cid long) RecoveryOutcome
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
    ChatWorkflowController --> ChatWorkflowService
    ChatWorkflowServiceImpl ..|> ChatWorkflowService
    ChatWorkflowServiceImpl --> ChatTransaction
    ChatWorkflowServiceImpl --> WorkflowPreflight
    ChatWorkflowServiceImpl --> NotificationDeliveryAdapter
    ChatTransaction --> UserActionService
    ChatTransaction --> WorkflowResultMapper
    ChatTransaction --> MessageService
    ChatTransaction --> ChatReadService
    ChatTransaction --> ConversationCommandService
    ChatTransaction --> NotificationChatDispatcher
    ChatTransaction --> MuteService
    ChatTransaction --> ChatRealtimeService
    ChatTransaction --> UserStateQueryService
    ChatTransaction --> SanctionEligibilityService
    ChatTransaction --> ChatAdminRecoveryService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### chat-send-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ChatWorkflowController as ChatWorkflowController
    participant ChatWorkflowService as ChatWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ChatTransaction as ChatTransaction
    participant UserActionService as UserActionService
    participant MessageService as MessageService
    participant NotificationChatDispatcher as NotificationChatDispatcher
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    participant ChatRealtimeService as ChatRealtimeService
    ChatWorkflowController->>ChatWorkflowService: send(principal,input)
    ChatWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ChatWorkflowService: LockPlan
    ChatWorkflowService->>ChatTransaction: send(plan,input)
    ChatTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ChatTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ChatTransaction->>MessageService: send(actor,input)
    MessageService-->>ChatTransaction: MessageOutcome
    ChatTransaction->>NotificationChatDispatcher: prepare(messageOutcome)
    NotificationChatDispatcher-->>ChatTransaction: ChatDeliveryPlan
    ChatTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ChatTransaction: CommittedResult candidate
    ChatTransaction-->>ChatWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ChatTransaction-->>ChatWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ChatTransaction-->>ChatWorkflowService: failure after rollback
    end
    opt result committed
    ChatWorkflowService->>ChatRealtimeService: pushMessage(outcome)
    ChatWorkflowService->>NotificationChatDispatcher: dispatchAfterCommit(plan)
    end
    ChatWorkflowService-->>ChatWorkflowController: typed outcome and committed status
```

[![Sequence — chat-send-sequence](diagrams/chat-send-sequence.svg)](diagrams/chat-send-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Chat owner khóa Conversation, recheck member/account/cờ/cap/rate, tạo Message và sender marker trong cùng transaction. Không nhận senderId/sentAt từ body.

8. Persisted message ID/position và safe ref; recall/redaction do current mapper, không serialize raw entity.

9. Chuẩn bị metadata popup/badge theo Notification canonical, không bell/email rows cho mỗi chat message. Transport dispatch chỉ sau commit.

10. Plan không snapshot recipient grant vĩnh viễn. Recheck current membership/session/mute ở dispatch, unread lấy số cuộc từ Chat.

11. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

12. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

13. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

14. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

15. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

16. Sau commit, Chat owner mapper recheck membership/visibility và tạo safe chat.message cho từng recipient. Mute không chặn delivery của conversation.

17. Sau message commit, Notification dispatcher xét mute/current route/current permission rồi push popup/badge. Catch từng delivery failure, không throw làm HTTP giống chưa commit.

18. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->



### chat-dependent-state-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ChatWorkflowController as ChatWorkflowController
    participant ChatWorkflowService as ChatWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ChatTransaction as ChatTransaction
    participant UserActionService as UserActionService
    participant ChatReadService as ChatReadService
    participant MessageService as MessageService
    participant ConversationCommandService as ConversationCommandService
    participant MuteService as MuteService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    participant ChatRealtimeService as ChatRealtimeService
    ChatWorkflowController->>ChatWorkflowService: mutate(principal,input)
    ChatWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ChatWorkflowService: LockPlan
    ChatWorkflowService->>ChatTransaction: mutate(plan,input)
    ChatTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ChatTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    alt mark read
    ChatTransaction->>ChatReadService: markRead(actor,input)
    ChatReadService-->>ChatTransaction: ReadOutcome
    else recall own message
    ChatTransaction->>MessageService: recall(actor,messageId)
    MessageService-->>ChatTransaction: RecallOutcome
    else conversation membership or policy command
    ChatTransaction->>ConversationCommandService: apply(actor,input)
    ConversationCommandService-->>ChatTransaction: ConversationOutcome
    opt actual leave or kick
    ChatTransaction->>MuteService: clearForDeparture(userId,conversationId)
    end
    end
    ChatTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ChatTransaction: CommittedResult candidate
    ChatTransaction-->>ChatWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ChatTransaction-->>ChatWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ChatTransaction-->>ChatWorkflowService: failure after rollback
    end
    opt result committed
    alt committed read change
    ChatWorkflowService->>ChatRealtimeService: pushRead(outcome)
    else committed recall change
    ChatWorkflowService->>ChatRealtimeService: pushRecalled(outcome)
    end
    ChatWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ChatWorkflowService-->>ChatWorkflowController: typed outcome and committed status
```

[![Sequence — chat-dependent-state-sequence](diagrams/chat-dependent-state-sequence.svg)](diagrams/chat-dependent-state-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Chat owner kiểm candidate thuộc cuộc/được xem, marker chỉ tiến theo position trong cùng conversation, không greatest ID toàn bảng.

8. Chỉ actual marker change sinh realtime ref; former không được ghi mốc latest toàn cuộc.

9. Recheck ownership/current member/deadline dưới khóa và Clock hiện tại, không deadline chụp lúc dialog mở.

10. Recalled payload không có content gốc ở HTTP/SSE/snippet, kể cả staff.

11. Facade proposed dispatch vào Conversation/Admission/Member services canonical; unique member/cap100/pending union và preplanned users giữ đúng lock protocol.

12. Actual join/leave/kick/transfer/policy outcome; no-op không gửi greeting/system message ngoài nguồn.

13. Required riêng mute nhóm, không global mute. Rollback leave/kick nếu cleanup fail; rejoin không mang mute riêng cũ.

14. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

15. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

16. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

17. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

18. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

19. Dispatch chat.read sau marker commit, projection receipt theo viewer, không broadcast avatar list chung làm lộ former.

20. Dispatch recalled representation không text gốc; HTTP/SSE out-of-order phải giữ recall, không khôi phục text từ cache cũ.

21. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

22. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->



### chat-admin-recovery-sequence

```mermaid
sequenceDiagram
    autonumber
    participant ChatAdminRecoveryJob as ChatAdminRecoveryJob
    participant ChatWorkflowService as ChatWorkflowService
    participant WorkflowPreflight as WorkflowPreflight
    participant ChatTransaction as ChatTransaction
    participant UserActionService as UserActionService
    participant UserStateQueryService as UserStateQueryService
    participant SanctionEligibilityService as SanctionEligibilityService
    participant ChatAdminRecoveryService as ChatAdminRecoveryService
    participant WorkflowResultMapper as WorkflowResultMapper
    participant NotificationDeliveryAdapter as NotificationDeliveryAdapter
    ChatAdminRecoveryJob->>ChatWorkflowService: recover(principal,input)
    ChatWorkflowService->>WorkflowPreflight: plan(principal,key)
    WorkflowPreflight-->>ChatWorkflowService: LockPlan
    ChatWorkflowService->>ChatTransaction: recover(plan,input)
    ChatTransaction->>UserActionService: lockActorAndTargets(actor,userIds)
    UserActionService-->>ChatTransaction: LockedUsers
    alt owner gates satisfied and command applicable
    ChatTransaction->>UserStateQueryService: recoveryStates(ids)
    UserStateQueryService-->>ChatTransaction: RecoveryUserMap
    ChatTransaction->>SanctionEligibilityService: chatAdminRecoveryEligibility(ids,now)
    SanctionEligibilityService-->>ChatTransaction: RecoveryEligibility
    ChatTransaction->>ChatAdminRecoveryService: recover(context,cid)
    ChatAdminRecoveryService-->>ChatTransaction: RecoveryOutcome
    ChatTransaction->>WorkflowResultMapper: committed(outcome,refs)
    WorkflowResultMapper-->>ChatTransaction: CommittedResult candidate
    ChatTransaction-->>ChatWorkflowService: CommittedResult after proxy commit
    else invalid current state or stale plan
    ChatTransaction-->>ChatWorkflowService: typed rejection without business writes
    else persistence or required dependency failure
    ChatTransaction-->>ChatWorkflowService: failure after rollback
    end
    opt result committed
    ChatWorkflowService->>NotificationDeliveryAdapter: dispatchCommitted(refs)
    end
    ChatWorkflowService-->>ChatAdminRecoveryJob: typed outcome and committed status
```

[![Sequence — chat-admin-recovery-sequence](diagrams/chat-admin-recovery-sequence.svg)](diagrams/chat-admin-recovery-sequence.svg)

<!-- sequence-steps:authored:start -->

1. HTTP/job adapter chọn đúng command đã xác định, không chạy tất cả nhánh nghiệp vụ trong một transaction.

2. Preflight gọi owner projection để xác định toàn bộ IDs/revision cho lock plan. Không giữ grant từ FE hoặc coi preflight là authorization cuối.

3. Plan mang actor hiện hành, resource key, candidate User IDs và revision. Command-specific dependency được mô tả ở bảng mapping, không chứa entity managed.

4. Gọi bean transaction riêng qua proxy. Mở một transaction cho command hoặc một item job, không network/provider trong callback.

5. User owner khóa các User đã lập kế hoạch theo ID tăng dần. Các owner calls sau đó khóa target và recheck quyền/version/claim; thiếu ID mới phải rollback/replan.

6. Chỉ references/current projections hợp lệ, không cấp quyền đọc retained content nếu chưa có contextual owner grant.

7. Workflow hỏi User owner current states sau preplan/locks, Chat không import Administration hoặc tự đoán trạng thái User.

8. Map tối thiểu theo candidate IDs, không raw ban/appeal PII gửi ra client.

9. Administration owner quyết ban/appeal deadline eligibility theo nguồn; không facade User import Administration tạo vòng module.

10. Trusted eligibility cho group chat admin recovery, khác Group M11 owner succession.

11. Chat owner khóa conversation/recheck current admin/candidates và apply actual recovery; tie/no-candidate giữ GAP nguồn.

12. Outcome no-op hoặc role/membership changes actual. Không tự gửi bell/email hoặc reset lịch sử/mốc đọc.

13. Mapper dựng internal result từ actual owner transitions và delivery references. Chưa trả HTTP hoặc thực hiện provider trước commit.

14. Candidate không là commit acknowledgement, không mang JPA graph/private fields ra HTTP.

15. Required owner writes được flush và commit bởi interceptor trước khi coordinator nhận result. Commit failure đi nhánh rollback bên dưới.

16. Owner ném typed rollback rejection trước mutation hoặc toàn transaction rollback nếu phát hiện muộn. Non-2xx có commit như BAN_REQUIRED đi nhánh committed outcome, không nhánh này.

17. Lỗi owner/unique/Notification persistence/audit required rollback toàn command. Không trả success partial, không dispatch.

18. Adapter gọi Notification/Chat/SSE sau commit, recheck current recipient access. Catch/log lỗi delivery riêng, không đổi result đã commit thành DB failure hoặc replay command.

19. Controller map đúng ApiResponse/status sau commit; job ghi outcome item. HTTP body chỉ safe DTO, không expose internal lock plan.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

SendMessageInput{conversationId,text}; ReadInput{conversationId,messageId}; RecallInput{messageId}; ConversationInput union rename/approval/add/propose/approve/leave/kick/transfer; RecoveryInput{conversationId,candidateIds}. MessageOutcome chứa persisted ID/position/safe view; ChatDeliveryPlan chỉ refs, dispatcher requery scope. Former history dùng sentAt<leftAt và mask User identity đúng source. ConversationCommandService là facade proposed delegate canonical, không entity/repository mới. Badge query Notification gọi Chat unreadConversationCount, không count Notification rows hoặc trừ mute.

## 7. Failure, concurrency và đánh đổi

Không hứa exactly-once send khi thiếu idempotency key source. HTTP unknown không auto replay; SSE trước HTTP ack dedup message ID. Mute không chặn chat.message hoặc unread-conversation count. Actor/recipient mất quyền trước dispatch phải skip private payload; FE epoch/cid filter + refetch cutoff, không toàn bộ connection Chat tắt rồi làm mất notifications khác.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Commit message failure không push Chat hoặc popup; delivery fail sau commit không mất message.
- IMP-02: HTTP ack/SSE out-of-order dedup, recalled payload không chứa text cũ.
- IMP-03: MarkRead không lùi/cross-conversation; former không viết read marker hiện tại.
- IMP-04: Leave/kick fail mute clear rollback membership.
- IMP-05: Bulk admission race cap100 và pending set cần rollback/replan đúng.
- IMP-06: Muted chat vẫn message realtime và unread-conversation count, popup bị chặn theo policy.
- IMP-07: Recovery hỏi User+Administration ở workflow, không tạo Chat→Administration dependency.
- IMP-08: Former không nhận current invite/members/metadata sau cutoff.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- GAP-SC-M16-001..006 về stream/tie/pending/former/rejoin/recovery giữ mở theo Chat REVIEW.
- WF-04: typed ConversationCommandService facade delegate canonical, User lookup/header ports còn proposed.
- WF-07: source không cho tự thêm generic send idempotency key/queue.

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
| [.agents/.gpt/system_analysis/output/class-design/chat/messaging-contract-alignment/design.md](../../chat/messaging-contract-alignment/design.md) | `5595dc85f1cffaac7f2df89cc0fcd3e1097078cb1d335905d5f354580831329d` |
| [.agents/.gpt/system_analysis/output/class-design/chat/read-conversation-history/design.md](../../chat/read-conversation-history/design.md) | `e25c926910d4bc8fbbb2cbcb697db2c99390edcedffadb7cc9ad8e6d5a7656a6` |
| [.agents/.gpt/system_analysis/output/class-design/chat/change-chat-approval-policy/design.md](../../chat/change-chat-approval-policy/design.md) | `0f68d2e81951a1b42ffdb8b892898bafbc2b8e22afd5cbfe21afc94832598cca` |
| [.agents/.gpt/system_analysis/output/class-design/chat/leave-chat-group/design.md](../../chat/leave-chat-group/design.md) | `f6a3cc555b6cf89bba1a51f8d4ce692d269ec647b0b6b5808c2945e6d92214bf` |
| [.agents/.gpt/system_analysis/output/class-design/chat/remove-chat-member/design.md](../../chat/remove-chat-member/design.md) | `9353d3a4c79e188269bc453f9d7f3485b6de6680c82607be10253a6531bfa960` |
| [.agents/.gpt/system_analysis/output/class-design/chat/recover-unavailable-chat-admin/design.md](../../chat/recover-unavailable-chat-admin/design.md) | `85cf19f0030122848993ec357c08a32b01340836d094a55664d82cd7a4973a4d` |
| [.agents/.gpt/system_analysis/output/class-design/notification/chat-popup-and-badge/design.md](../../notification/chat-popup-and-badge/design.md) | `25d927059a606a91dfc41f972d47e464230bdde934ae2ae89fad4dcb996df4bb` |
| [.agents/.gpt/system_analysis/output/class-design/chat/CONTRACTS.md](../../chat/CONTRACTS.md) | `9561be43fd37be0627257cd9293f033c30531c177c0991cd4a990e682c2f66f2` |
| [docs/specs/fr/FR-M16.md](../../../../../../../docs/specs/fr/FR-M16.md) | `c8ef96e52479806637b0eac334bbe57fa9fe4f73bdacc73913467960050f0671` |
| [docs/specs/us/US-M16.md](../../../../../../../docs/specs/us/US-M16.md) | `5648d0c18cefb6d308c9208ffa67621d5013e58b7ada3ef292dacdb785a4596a` |
| [docs/specs/scenarios/M16/SC-M16.md](../../../../../../../docs/specs/scenarios/M16/SC-M16.md) | `cedf00717052448ec8806e42a41f6465017dc7b46a6232de38e6b71aa089112c` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java) | `fc65130ac372fc6aaed22848ab09dc33b6f3a8a135c70adbfd608674889a2d74` |
| [source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java) | `def0d74aa27cba88d43796608fde7089038497632d88b2d3825769cd2eb6fc38` |
| [source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java) | `39e765eaf552ba2315b92dedee2019941ac923adc9af577b09778572ca240974` |
| [source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java) | `73921196d229e5b9aa2334138c1517be1409e1330fdd0311056240db8e74ab57` |
| [source/backend/src/main/java/vn/ishare/chat/entity/Message.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Message.java) | `ffb6c14358c1f92b9c594296a6082b4974db76bbc6eeb5197febbb348c863fdd` |
| [source/backend/src/main/java/vn/ishare/chat/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/package-info.java) | `d4a1240e5fc96f598d6744b16c6c63feeb2f29e187ddad513264a84b52bedb49` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/package-info.java) | `e37895ea41948ded904c46f9eb2c129c4ddd212113df1de5095a2aacd9cfc6f2` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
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
