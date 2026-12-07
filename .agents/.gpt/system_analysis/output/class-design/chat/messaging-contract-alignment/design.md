# Bổ sung hợp đồng gửi và thu hồi tin nhắn theo ADR — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chat / Thành viên 2. Một design.md cuối cùng; chưa application code/runtime, chờ user review.

## 1. Phạm vi và nguồn

Bổ sung rà ADR cho hai luồng đại diện gửi/thu hồi; giữ nguyên bộ analysis/detail/report cũ, không tính thêm journey primary. Đọc [CONTRACTS.md](../CONTRACTS.md) cùng tài liệu này trước khi gen code. FR-M16 v 1.0 Đã chốt, US Chờ duyệt, SC v 1.5 Đang soạn; method/DTO/schema mới là đề xuất.

- [FR-M16.md](../../../../../../../docs/specs/fr/FR-M16.md)
- [US-M16.md](../../../../../../../docs/specs/us/US-M16.md)
- [SC-M16.md](../../../../../../../docs/specs/scenarios/M16/SC-M16.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/chat/routes.tsx)
- [sse.ts](../../../../../../../source/frontend/src/shared/sse.ts)
- [Sse Service.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [Api Exception Handler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [design.md](../../notification/chat-popup-and-badge/design.md)
- [design.md](../../notification/mute-conversation/design.md)
- [Chat Join Request.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java)
- [Chat Member Proposal.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java)
- [Conversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java)
- [ConversationMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java)
- [Message.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/entity/Message.java)
- [Chat Request Status.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRequestStatus.java)
- [ChatRole.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ChatRole.java)
- [ConversationMemberStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationMemberStatus.java)
- [ConversationType.java](../../../../../../../source/backend/src/main/java/vn/ishare/chat/enums/ConversationType.java)
- [Chat Invite Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/ChatInvitePage.tsx)
- [Conversation Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/ConversationPage.tsx)
- [Messages Page.tsx](../../../../../../../source/frontend/src/features/chat/pages/MessagesPage.tsx)
- [analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/analysis-design.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/detail.md)
- [report.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/report.md)
- [analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/analysis-design.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/detail.md)
- [report.md](../../../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/report.md)
- [CONTRACTS.md](../CONTRACTS.md)

## 2. Boundary/control → operation/owner

| Control/trigger | in/out/sub | Operation và kết quả |
|---|---|---|
| TextArea nội dung plain text/emoji | in | SendInput.content, draft riêng chưa committed |
| Gửi/pending/rate error | sub/out | send201,429 theo(sender,cid), không attachments |
| selectedMessageId/owner/deadline UX | in hidden | Menu bubble own message, backend kiểm lại |
| Thu hồi/confirm/cancel | sub | recall200, không sửa/xóa phía tôi |
| MessageBubble placeholder/receipt | out | Safe MessageView, không title/ARIA chứa content gốc |

### SC-M16-004 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-012 | Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. | D4 A current C-AB, B ACTIVE, t=10:01:00 UTC+7, trước gửi có 29 tin A trong (10:00:00, 10:01:00], mốc A=#45. | M2 | FR-M16-05.01, FR-M16-05.02, FR-M16-05.03, FR-M16-05.04, FR-M16-05.05, FR-M16-05.06, FR-M16-05.07, FR-M16-05.08, FR-M16-05.09, FR-M16-05.10, FR-M16-05.11, FR-M16-05.12, FR-M16-05.13, FR-M16-05.14, FR-M16-01.02, FR-M16-07.01, FR-M16-07.02, FR-M16-07.03, FR-M16-07.04, FR-M16-07.05, FR-M16-07.06, FR-M16-07.07, FR-M16-07.08, FR-M16-07.09, FR-M16-07.10, FR-M16-07.11, BR-M16-13, BR-M16-14, BR-M16-15, BR-M16-16, FR-M16-06.09, FR-M07-07.02, FR-M07-07.06, BR-M07-02, BR-M07-08, BR-M16-08, BR-M16-09, BR-M16-10, BR-M16-18, BR-M16-20, BR-M16-21, BR-M16-25 |
| M2 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current membership, văn bản/emoji không rỗng/chỉ trắng, tối đa 1.000 từ ngăn cách bằng khoảng trắng, không ảnh/tệp. Đếm riêng (A, C-AB) các tin có thời điểm lớn hơn t−60 giây. Trong 1-1 kiểm B chưa DELETED. Ghi tin #46 với A và thời điểm hệ thống nhận. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Ứng viên của người gửi là #46 theo sự kiện gửi. AUT-M16-002 giao ngay tới thành viên hợp lệ đang mở, cung cấp M07 sự kiện tin mới/thành viên/mốc/cuộc đang mở để thông báo trong ứng dụng. Tin giữ vĩnh viễn, không sửa, không quét AI, không báo cáo/Block ở MS1. Tin đầu 1-1 giao không đợi chấp nhận. | Tin #46 nhận 10:01:00, mốc A=#46, B chưa đọc nên Đã gửi, nội dung đến view hợp lệ và sự kiện M07 được cung cấp. Không email, chuông hoặc thông báo được mời. | END:SUCCESS | FR-M16-05.01, FR-M16-05.02, FR-M16-05.03, FR-M16-05.04, FR-M16-05.05, FR-M16-05.06, FR-M16-05.07, FR-M16-05.08, FR-M16-05.09, FR-M16-05.10, FR-M16-05.11, FR-M16-05.12, FR-M16-05.13, FR-M16-05.14, FR-M16-01.02, FR-M16-07.01, FR-M16-07.02, FR-M16-07.03, FR-M16-07.04, FR-M16-07.05, FR-M16-07.06, FR-M16-07.07, FR-M16-07.08, FR-M16-07.09, FR-M16-07.10, FR-M16-07.11, BR-M16-13, BR-M16-14, BR-M16-15, BR-M16-16, FR-M16-06.09, FR-M07-07.02, FR-M07-07.06, BR-M07-02, BR-M07-08, BR-M16-08, BR-M16-09, BR-M16-10, BR-M16-18, BR-M16-20, BR-M16-21, BR-M16-25, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |

### SC-M16-005 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-012 | Chọn thu hồi tin #50 trong G50. | D5 #50 gửi 20:00:00, yêu cầu nhận 20:04:59, A là sender/current. Tin cuối #50, B đã đọc #50. | M2 | FR-M16-06.01, FR-M16-06.02, FR-M16-06.03, FR-M16-06.04, FR-M16-06.05, FR-M16-06.06, FR-M16-06.07, FR-M16-06.08, FR-M16-06.09, FR-M16-05.08, BR-M16-11, BR-M16-12, BR-M16-15, BR-M16-18 |
| M2 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current, đúng sender A, chưa thu hồi và thời gian trôi không quá 300 giây. Gắn cờ thu hồi, giữ gốc lâu dài. Trả placeholder Tin nhắn đã bị thu hồi ở vị trí #50 cho mọi phía, AUT-M16-002 cập nhật tức thời cho view hợp lệ. Tin cuối vẫn #50, giữ cơ chế receipt UC-M16-007 theo mốc, chỉ một kiểu thu hồi toàn cuộc. | #50 gắn đã thu hồi, gốc được giữ và che với mọi actor kể cả staff. Tin cuối là placeholder #50, Đã xem do B đã đọc, vị trí/thời điểm tin giữ nguyên. | END:SUCCESS | FR-M16-06.01, FR-M16-06.02, FR-M16-06.03, FR-M16-06.04, FR-M16-06.05, FR-M16-06.06, FR-M16-06.07, FR-M16-06.08, FR-M16-06.09, FR-M16-05.08, BR-M16-11, BR-M16-12, BR-M16-15, BR-M16-18, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |

## 3. Client: com position/state

Bản bổ sung này áp cho MessageComposer/Message Bubble trong Conversation Page. Text Area plain text/emoji, send single-flight, không attachments/edit/Block/report. Draft chỉ clear sau committed 201 hoặc sự kiện xác định đúng message, không retry POST unknown tự động vì chưa idempotency key. Menu Thu hồi của own message trong 5 phút chỉ là UX, backend kiểm deadline. Recalled placeholder thay đúng row, không expose original trong tooltip/title/ARIA/SSE/snippet. SSE đến trước HTTP ack dedup messageId. Read Receipt/currentvisibility dùng chung history, không mark mọi member đã đọc khi SSE được giao.

```mermaid
classDiagram
    direction TB
    namespace View {
      class MessageComposer {
        +conversationId Long
        -draftText string
        -selectedMessageId Long nullable
        -model MessageView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +send(input) Promise~void~
        +recall(input) Promise~void~
      }
    }
    namespace API {
      class ChatApi {
        +send(input) Promise~MessageView~
        +recall(input) Promise~MessageView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class MessageView {
        +sender UserChatIdentity
        +id Long
        +conversationId Long
        +content string nullable
        +displayText string
        +sentAt Instant
        +isRecalled boolean
        +receipt Receipt nullable
      }
    }
    MessageComposer --> ChatApi
    ChatApi --> SharedApi
    MessageComposer --> MessageView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboards đã đọc

- [SCR-M16-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--banned--desktop.dc.html): 10 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--default--desktop--dark.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--default--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--deleted-account--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--deleted-account--desktop.dc.html): 8 controls; “2”, “MA”, “”, “”, “”.
- [SCR-M16-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--empty--desktop.dc.html): 10 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--error--desktop.dc.html): 13 controls; “”, “Nhập tin nhắn”, “”, “Gửi lại”, “”.
- [SCR-M16-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--forbidden--desktop.dc.html): 8 controls; “2”, “MA”, “”, “”, “”.
- [SCR-M16-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--loading--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--long--desktop.dc.html): 12 controls; “”, “”, “Tin mới”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--recall-expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--recall-expired--desktop.dc.html): 13 controls; “”, “”, “Thu hồi”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--recall-menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--recall-menu--desktop.dc.html): 13 controls; “”, “”, “Thu hồi”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--removed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--removed--desktop.dc.html): 8 controls; “2”, “MA”, “”, “”, “”.
- [SCR-M16-02--senders--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--senders--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--validation--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--validation-empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--validation-empty--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.
- [SCR-M16-02--validation-long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-02--validation-long--desktop.dc.html): 11 controls; “”, “”, “”, “Nhập tin nhắn”, “”.

## 4. Class server: interface/impl, repository, entity

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class MessageController {
        +send(path,body,principal) MessageView
        +recall(path,body,principal) MessageView
      }
    }
    namespace Service {
      class MessageService {
        <<interface>>
        +send(actor,input) MessageView
        +recall(actor,input) MessageView
      }
      class MessageServiceImpl {
        +send(actor,input) MessageView
        +recall(actor,input) MessageView
      }
    }
    namespace Repository {
      class MessageRepository {
        +history(cid,cutoff,key,limit) MessagePage
        +visibleLastPerConversation(uid,cursor,limit) InboxRows
        +findScoped(cid,messageId) Message
        +countRecent(sender,cid,after) long
        +save(message) Message
        +findForUpdate(id) Message
      }
      class ConversationRepository {
        +findByIdForUpdate(id) Conversation
        +findByInviteCode(code) Conversation nullable
        +save(conversation) Conversation
        +findDirectPair(low,high) Conversation nullable
      }
      class ConversationMemberRepository {
        +currentCount(cid) long
        +findMembership(cid,uid) ConversationMember nullable
        +save(member) ConversationMember
        +currentMembers(cid) MemberRows
      }
    }
    namespace Entities {
      class Conversation {
        +id Long
        +type ConversationType
        +name String nullable
        +isApprovalOn Boolean nullable
        +inviteLink String nullable
        +Conversation(type,name,isApprovalOn,inviteLink)
      }
      class ConversationMember {
        +id Long
        +role ChatRole nullable
        +status ConversationMemberStatus
        +leftAt Instant nullable
        +user User
        +conversation Conversation
        +lastReadMessage Message nullable
        +ConversationMember(role,status,leftAt,user,conversation,lastReadMessage)
        +advanceRead(candidate) boolean
      }
      class Message {
        +id Long
        +content String
        +sentAt Instant
        +isRecalled boolean
        +conversation Conversation
        +sender User
        +Message(content,sentAt,isRecalled,conversation,sender)
        +recall(now) void
      }
    }
    namespace OwnerContracts {
      class ChatAccessService {
        +requireActor(principal,action) ActorContext
        +lockUsersOrdered(ids) LockedUsers
        +batchIdentities(ids) UserIdentityMap
        +requireEligibleTargets(ids) UserRefMap
      }
      class ChatWorkflowService {
        +send(principal,input) MessageView
        +recall(principal,input) MessageView
      }
      class ChatRealtimeService {
        +pushMessage(outcome) void
        +pushRecalled(outcome) void
        +pushRead(outcome) void
      }
      class NotificationChatDispatcher {
        +prepare(messageOutcome) ChatDeliveryPlan
        +dispatchAfterCommit(plan) void
      }
    }
    MessageServiceImpl ..|> MessageService
    MessageServiceImpl --> MessageRepository
    MessageServiceImpl --> ConversationRepository
    MessageServiceImpl --> ConversationMemberRepository
    MessageController --> ChatWorkflowService
    ChatWorkflowService --> MessageService
    ChatWorkflowService --> ChatAccessService
    MessageRepository --> Message
    ConversationRepository --> Conversation
    ConversationMemberRepository --> ConversationMember
    Conversation "1" <-- "0..*" ConversationMember
    Conversation "1" <-- "0..*" Message
    namespace DTO {
      class MessageView {
        +sender UserChatIdentity
        +id Long
        +conversationId Long
        +content string nullable
        +displayText string
        +sentAt Instant
        +isRecalled boolean
        +receipt Receipt nullable
      }
      class ChatViewMapper {
        +map(outcome,viewer) MessageView
      }
    }
    ChatWorkflowService --> ChatViewMapper
    ChatWorkflowService --> ChatRealtimeService
    ChatWorkflowService --> NotificationChatDispatcher
    namespace RealtimeImplementation {
      class ChatRealtimeQueryService {
        +currentDeliveryContexts(cid,event) DeliveryContextList
      }
      class ChatRecipientAccessService {
        +batchCurrentChatAccess(userIds) RecipientAccessMap
      }
      class ChatRealtimeMapper {
        +mapForViewer(event,context) SseMessage
      }
      class SseService {
        +send(uid,message) void
      }
      class DeliveryContext {
        +viewerId Long
        +currentMember boolean
        +canReceiveChat boolean
        +safeMessage MessageView
        +viewerReceipt Receipt nullable
      }
    }
    ChatRealtimeService --> ChatRealtimeQueryService
    ChatRealtimeQueryService --> ChatRecipientAccessService
    ChatRealtimeService --> ChatRealtimeMapper
    ChatRealtimeService --> SseService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, DTO và query mapping

Send POST 201 ApiResponse<MessageView>, body chỉ content. Blank/whitespace/1001 words/files 400; 30 tin trước đó trong cùng(sender,cid) với sentAt>now−60 s →429. Đúng 60 giây ra ngoài window, đúng 1000 words allowed. Count recalled messages vì đó vẫn là tin người đã gửi. 1-1 existing target BANNED/DEACT still send, target DELETED403. Group cópeer BANNED/DEACT/DELETED vẫn send; current actor BANNED403. No message request, no AI/email.

Recall POST 200 safe MessageView; own sender chỉ khi now−sentAt<=300 s, đúng 300 sallowed. Expired 403, other owner 403 (Chat Admin không override), already recalled 409 theo SC005E4, không idempotent success fake. Set isRecalled=true **giữ content DB** nhưng wire content=null/display Text placeholder. Giữ last Message/receipt; không chuyển latest về message cũ.

Constructor source Message(content,now,false,conversation,sender)5 args; không copy Message.create signature/constructor order từ report cũ. Message.recall(now) domainmutator cần bổ sung. Send atomically update sender read marker mới hơn, repo query count scope exact; unique marker membership, no stored SENT/SEEN column. Legacy RFC9457 re pl ac ed numeric envelope; errorenum chỉ internal hoặc data.reason nếu định nghĩa. ChatRealtimeService +NotificationChatDispatcher contract TV1, không raw sse thêm stream.

## 6. Thực thi, transaction, failure và trade-off

Send preplan User actor/1-1 peer (để kiểm DELETED race)→Conversation lock→current member→countRecent→new Message/save→sender.advanceRead(saved)→workflow Notification.prepare. Commit message+marker required; after commit pushMessage +dispatchAfterCommit. Không suppress Chatdeliverydo Mute; Popup Notification mới xét mute/open ed route. Recall preflight cid/author→User/Conversation/Message lock→recheck own/deadline/current member→Message.recall(now)→commit→pushRecalled. Không chỉ FRONTEND hide content. Receipt projection viewer-specific, không broadcast một danh sách avatar chung như thể mọi viewer đều nhau.

Trade-off Conversation lock serialize send của mọi user cùng cuộc nhưng giữ chronological/rate/membership/cutoff protocol simple; pair-specificratelock parallel hơn nhưng cần lock ordering và message ordering độc lập. Chọn Conversation lock trước, đo throughput thật; không coi 30/phút ngăn concurrency race. Network unknown không exactlyonce: giữ draft với outcome unknown, người dùng refetch trước gửi lại; nguồn GAP001 vẫnmở.

Required transaction, khóa, envelope, current access, safe projection và side effects phải tuân [contract chung](../CONTRACTS.md), không copy framework/error schema từ report cũ.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as MessageComposer
    participant A as ChatApi
    participant H as SharedApi
    participant S as Server
    U->>P: open boundary
    P->>P: initialize generation and viewerEpoch
    alt Gửi tin văn bản
    U->>P: send(input)
    P->>A: send(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/conversations/{id}/messages
    S-->>H: MessageView or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: MessageView
    else Thu hồi tin của mình
    U->>P: recall(input)
    P->>A: recall(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/messages/{id}/recall
    S-->>H: MessageView or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: MessageView
    end
    P->>P: render result and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở đúng route/dialog của luồng; tạo state theo target hiện tại, chưa submit mutation.

2. Chụp cid/target/epoch, hủy hoặc bỏ response cũ khi đổi route/account; draft không bị reset bởi query stale.

3. Control “Gửi tin văn bản” nhận Send Input{content}; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

4. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

5. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actorId.

6. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

7. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

8. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

9. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

10. Map typed projection, không JPA entity/private content đã thu hồi.

11. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

12. Control “Thu hồi tin của mình” nhận No Body; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

13. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

14. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actorId.

15. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

16. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

17. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

18. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

19. Map typed projection, không JPA entity/private content đã thu hồi.

20. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

21. Escape plain text, aria-live pending/error, trả focus control mở dialog; các mutation khác là yêu cầu độc lập.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as MessageController
    participant W as ChatWorkflowService
    participant A as ChatAccessService
    participant S as MessageService
    participant R as MessageRepository
    participant MB as ConversationMember
    participant MSG as Message
    participant NL as NotificationChatDispatcher
    participant RT as ChatRealtimeService
    participant MR as ConversationMemberRepository
    participant MP as ChatViewMapper
    participant CR as ConversationRepository
    C->>W: send(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: send(actor,input)
    S->>A: lockUsersOrdered(actorPeerIds)
    S->>CR: findByIdForUpdate(cid)
    S->>R: countRecent(sender,cid,after)
    S->>MSG: Message(content,now,false,conversation,sender)
    S->>R: save(message)
    S->>MR: findMembership(cid,actorId)
    S->>MB: advanceRead(savedMessage)
    S-->>W: MessageOutcome
    W->>NL: prepare(messageOutcome)
    W->>W: commit required writes
    W->>RT: pushMessage(outcome)
    W->>NL: dispatchAfterCommit(plan)
    W->>MP: map(outcome,viewer)
    MP-->>W: MessageView
    W-->>C: committed MessageView
```

[![Sequence — server-send](diagrams/server-send.svg)](diagrams/server-send.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Preplan actor/peer User trước Conversation; 1-1DELETED check current.

7. Sau preplan User locks, khóa Conversation và recheck current membership; send/recall/leave/kick dùng cùng khóa, rate/cutoff không dựa snapshot cũ.

8. Own messages count strict>now−60 s, gồm recalled; Conversation lock đã giữ.

9. Constructor 5 args, words≤1000, now do Clock server.

10. Insert 1 message, no duplicatepersist.

11. Domain service lấy đúng membership managed của actor trong cuộc trước khi đổi marker; không hydrate thành viên tùy ý từ body.

12. Sender marker cùng transaction send, không suy ra người khác đã đọc.

13. Required service result, chưa gửi SSE.

14. Notification owner chuẩn bị plan theo existing contract; không bell/email.

15. Transaction commit message+marker trước network.

16. Đọc current recipients/access sau commit, safe payload.

17. Popup/count TV1, mute gating không đổi dữ liệu tin.

18. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

19. Projection đúng field schema mục 5, conditional fields theo membership.

20. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as MessageController
    participant W as ChatWorkflowService
    participant A as ChatAccessService
    participant S as MessageService
    participant R as MessageRepository
    participant MB as ConversationMember
    participant MSG as Message
    participant NL as NotificationChatDispatcher
    participant RT as ChatRealtimeService
    participant MR as ConversationMemberRepository
    participant MP as ChatViewMapper
    participant CR as ConversationRepository
    C->>W: recall(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: recall(actor,input)
    S->>CR: findByIdForUpdate(cid)
    S->>R: findForUpdate(messageId)
    S->>MSG: recall(now)
    S-->>W: RecalledOutcome
    W->>W: commit required writes
    W->>RT: pushRecalled(outcome)
    W->>MP: map(outcome,viewer)
    MP-->>W: MessageView
    W-->>C: committed MessageView
```

[![Sequence — server-recall](diagrams/server-recall.svg)](diagrams/server-recall.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Sau preplan User locks, khóa Conversation và recheck current membership; send/recall/leave/kick dùng cùng khóa, rate/cutoff không dựa snapshot cũ.

7. Message+Conversation lock, current member check và own sender.

8. <=300 s inclusive, repeated 409, giữ raw content DB.

9. Safe DTO không raw content.

10. Commit isRecalled trước event.

11. Current valid recipients, placeholder đúng position, last receipt giữ.

12. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

13. Projection đúng field schema mục 5, conditional fields theo membership.

14. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant R as ChatRealtimeService
    participant Q as ChatRealtimeQueryService
    participant A as ChatRecipientAccessService
    participant M as ChatRealtimeMapper
    participant S as SseService
    R->>Q: currentDeliveryContexts(cid,event)
    Q->>A: batchCurrentChatAccess(userIds)
    A-->>Q: RecipientAccessMap
    Q-->>R: DeliveryContextList
    loop current authorized recipients only
    R->>M: mapForViewer(event,context)
    M-->>R: SseMessage
    R->>S: send(uid,message)
    end
```

[![Sequence — server-realtime-delivery](diagrams/server-realtime-delivery.svg)](diagrams/server-realtime-delivery.svg)

<!-- sequence-steps:authored:start -->

1. Entry sau commit của send/recall/read. Query lại membership hiện tại, scope same cid; không dùng danh sách recipient từ trước leave/kick.

2. User/current-role/Chat-flag eligibility theo owner batch; policy stream-revocation đề xuất vẫn thuộc GAP001. Không query User/ban tables từ Chat.

3. Không treat missing/owner failure là grant. BANNED không được dùng system ADMIN để vượt account gate.

4. Own message/read rows và identity owner safe projection, không future data cho former hoặc outsider, không raw recalled content.

5. Message payload safe; read receipts tính theo viewer, loại sender/viewer khỏi avatar nhưng SEEN dựa đã đọc thật, không gửi cùng avatarlist cho mọi viewer.

6. type chat.message/chat.recalled/chat.read, data chứa cid/messageId/position và safe projection; mãnguyên content recalled không được đi lên event.

7. Common SSE hiện có, best effort sau commit. Không transaction/DB locks qua socket, không broadcast userbase hoặc tạo stream thứhai.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi nhánh E và terminal

### SC-M16-004 — guard → HTTP → writes/UI

| E | Guard nguồn | HTTP đề xuất | Hiệu ứng/continuation nguồn phải giữ |
|---|---|---|---|
| E1 | Tin trống hoặc chỉ có khoảng trắng. | 400 | E1.1: Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Nội dung ba dấu cách, không có #46 mới. → END:REJECTED |
| E2 | Tin có 1.001 từ. | 400 | E2.1: Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu gồm 1.001 chuỗi ngăn cách bằng khoảng trắng, không có tin mới. → END:REJECTED |
| E3 | Actor gửi ảnh hoặc tệp đính kèm. | 400 | E3.1: Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Một tệp minh họa bài-tập.pdf hoặc một ảnh, không ghi tin này. → END:REJECTED |
| E4 | Đã có 30 tin của A trong cùng C-AB sau t−60 giây. | 429 | E4.1: Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. D4-rate t=10:00:59, 30 tin từ 10:00:00 đến 10:00:40, tin thứ 31 bị từ chối và báo gửi quá nhanh. → END:REJECTED |
| E5 | B trong cuộc 1-1 cũ đã DELETED. | 403 | E5.1: Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. C-AB giữ lịch sử nhưng không có tin #46 gửi mới đến B. → END:REJECTED |
| E6 | B trong 1-1 cũ BANNED hoặc DEACTIVATED, A vẫn hợp lệ. | 201 | E6.1: Nhận văn bản như đường chuẩn, ghi người gửi/thời điểm, cập nhật mốc sender và sự kiện M07. B được đọc khi hoạt động lại, không yêu cầu B chấp nhận. D4-state C-AB có sẵn, tin #46 được giữ để B đọc khi trở lại. → END:SUCCESS |
| E7 | Tin ở đúng ranh giới 1.000 từ và đúng 60 giây sau tin sớm nhất trong 30 tin. | 201 | E7.1: Loại tin 10:00:00 khỏi cửa sổ tại t=10:01:00. Còn 29 lượt của A trong C-AB, nhận tin 1.000 từ, ghi #46, cập nhật mốc người gửi và giao tin/sự kiện M07. D4-boundary 30 lượt trước đó, 1 lượt đúng t−60 giây nên chỉ đếm 29, sau nhận có 30. Cuộc C-AC có cửa sổ riêng. → END:SUCCESS |
| E8 | A gửi vào nhóm mình đang thuộc, một thành viên khác BANNED, DEACTIVATED hoặc DELETED. | 201 | E8.1: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nội dung và cửa sổ gửi của A trong nhóm, nhận tin hợp lệ, ghi mốc sender, cung cấp sự kiện M07 và giao tới view thành viên được phép. Các tài khoản không ACTIVE vẫn giữ tư cách và tính vào số thành viên. D4-group A ACTIVE current, nhóm có B DELETED vẫn là thành viên, tin #46 do A được nhận. Không áp điều kiện đích 1-1 DELETED lên toàn nhóm. → END:SUCCESS |
| E9 | Tài khoản người yêu cầu đang BANNED khi thao tác. | 403 | E9.1: UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. → END:REJECTED |
| E10 | Cờ Chat Tắt, người yêu cầu không ADMIN hệ thống, kể cả Admin nhóm chat. | 503 | E10.1: UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. → END:REJECTED |
| E11 | ACT-001 — Guest yêu cầu chức năng từ đầu khi cờ Bật. | 401 | E11.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. Không có phiên đăng nhập, dữ liệu đích như đường chính. → E11.2<br/>E11.2: Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. → END:REJECTED |
| E12 | ACT-007 — ADMIN hệ thống ACTIVE, đã đủ membership/vai trò nhóm/sở hữu/giới hạn như đường chính, cờ Tắt. | 201 | E12.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. D4 A current C-AB, B ACTIVE, t=10:01:00 UTC+7, trước gửi có 29 tin A trong (10:00:00, 10:01:00], mốc A=#45. Đường V này tài khoản khởi tạo là ADMIN hệ thống, có đủ tư cách cuộc/nhóm theo đường chính, cờ Tắt. → E12.2<br/>E12.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current membership, văn bản/emoji không rỗng/chỉ trắng, tối đa 1.000 từ ngăn cách bằng khoảng trắng, không ảnh/tệp. Đếm riêng (A, C-AB) các tin có thời điểm lớn hơn t−60 giây. Trong 1-1 kiểm B chưa DELETED. Ghi tin #46 với A và thời điểm hệ thống nhận. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Ứng viên của người gửi là #46 theo sự kiện gửi. AUT-M16-002 giao ngay tới thành viên hợp lệ đang mở, cung cấp M07 sự kiện tin mới/thành viên/mốc/cuộc đang mở để thông báo trong ứng dụng. Tin giữ vĩnh viễn, không sửa, không quét AI, không báo cáo/Block ở MS1. Tin đầu 1-1 giao không đợi chấp nhận. Tin #46 nhận 10:01:00, mốc A=#46, B chưa đọc nên Đã gửi, nội dung đến view hợp lệ và sự kiện M07 được cung cấp. Không email, chuông hoặc thông báo được mời. → END:SUCCESS |
| E13 | ACT-002 — Người dùng ngoài cuộc, chưa từng là thành viên nhóm. | 404 | E13.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. Cờ Bật, phiên hợp lệ nhưng thiếu vai trò thành viên hiện tại. → E13.2<br/>E13.2: UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. → END:REJECTED |
| E14 | ACT-014 — Cựu đã rời hoặc bị xóa yêu cầu thao tác cần tư cách current. | 404 | E14.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. Có cutoff rời, chưa gia nhập lại, cờ Bật. → E14.2<br/>E14.2: Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. → END:REJECTED |
| E15 | ACT-008 — Staff ACTIVE ngoài cuộc, cờ Bật hoặc ADMIN khi cờ Tắt. | 404 | E15.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. Staff không là current hoặc former của cuộc được chọn. → E15.2<br/>E15.2: Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Không trả lịch sử hoặc ghi tin gửi trái quyền. → END:REJECTED |
| E16 | ACT-007 — Staff ACTIVE ngoài cuộc, cờ Bật hoặc ADMIN khi cờ Tắt. | 404 | E16.1: Nhập và gửi tin văn bản “Mai ôn thi nhé 😀” vào C-AB. Staff không là current hoặc former của cuộc được chọn. → E16.2<br/>E16.2: Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Không trả lịch sử hoặc ghi tin gửi trái quyền. → END:REJECTED |

### Terminal nguồn SC-M16-004

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current membership, văn bản/emoji không rỗng/chỉ trắng, tối đa 1.000 từ ngăn cách bằng khoảng trắng, không ảnh/tệp. Đếm riêng (A, C-AB) các tin có thời điểm lớn hơn t−60 giây. Trong 1-1 kiểm B chưa DELETED. Ghi tin #46 với A và thời điểm hệ thống nhận. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Ứng viên của người gửi là #46 theo sự kiện gửi. AUT-M16-002 giao ngay tới thành viên hợp lệ đang mở, cung cấp M07 sự kiện tin mới/thành viên/mốc/cuộc đang mở để thông báo trong ứng dụng. Tin giữ vĩnh viễn, không sửa, không quét AI, không báo cáo/Block ở MS1. Tin đầu 1-1 giao không đợi chấp nhận. Dữ liệu kết quả theo bước: Tin #46 nhận 10:01:00, mốc A=#46, B chưa đọc nên Đã gửi, nội dung đến view hợp lệ và sự kiện M07 được cung cấp. Không email, chuông hoặc thông báo được mời. |
| E1.1 | REJECTED | Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu kết quả theo bước: Nội dung ba dấu cách, không có #46 mới. |
| E2.1 | REJECTED | Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu kết quả theo bước: Dữ liệu gồm 1.001 chuỗi ngăn cách bằng khoảng trắng, không có tin mới. |
| E3.1 | REJECTED | Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu kết quả theo bước: Một tệp minh họa bài-tập.pdf hoặc một ảnh, không ghi tin này. |
| E4.1 | REJECTED | Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu kết quả theo bước: D4-rate t=10:00:59, 30 tin từ 10:00:00 đến 10:00:40, tin thứ 31 bị từ chối và báo gửi quá nhanh. |
| E5.1 | REJECTED | Kiểm yêu cầu và từ chối gửi theo điều kiện, trả kết quả không nhận tin này. Dữ liệu kết quả theo bước: C-AB giữ lịch sử nhưng không có tin #46 gửi mới đến B. |
| E6.1 | SUCCESS | Nhận văn bản như đường chuẩn, ghi người gửi/thời điểm, cập nhật mốc sender và sự kiện M07. B được đọc khi hoạt động lại, không yêu cầu B chấp nhận. Dữ liệu kết quả theo bước: D4-state C-AB có sẵn, tin #46 được giữ để B đọc khi trở lại. |
| E7.1 | SUCCESS | Loại tin 10:00:00 khỏi cửa sổ tại t=10:01:00. Còn 29 lượt của A trong C-AB, nhận tin 1.000 từ, ghi #46, cập nhật mốc người gửi và giao tin/sự kiện M07. Dữ liệu kết quả theo bước: D4-boundary 30 lượt trước đó, 1 lượt đúng t−60 giây nên chỉ đếm 29, sau nhận có 30. Cuộc C-AC có cửa sổ riêng. |
| E8.1 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm nội dung và cửa sổ gửi của A trong nhóm, nhận tin hợp lệ, ghi mốc sender, cung cấp sự kiện M07 và giao tới view thành viên được phép. Các tài khoản không ACTIVE vẫn giữ tư cách và tính vào số thành viên. Dữ liệu kết quả theo bước: D4-group A ACTIVE current, nhóm có B DELETED vẫn là thành viên, tin #46 do A được nhận. Không áp điều kiện đích 1-1 DELETED lên toàn nhóm. |
| E9.1 | REJECTED | UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Dữ liệu kết quả theo bước: Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. |
| E10.1 | REJECTED | UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Dữ liệu kết quả theo bước: Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. |
| E11.2 | REJECTED | Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Dữ liệu kết quả theo bước: Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. |
| E12.2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current membership, văn bản/emoji không rỗng/chỉ trắng, tối đa 1.000 từ ngăn cách bằng khoảng trắng, không ảnh/tệp. Đếm riêng (A, C-AB) các tin có thời điểm lớn hơn t−60 giây. Trong 1-1 kiểm B chưa DELETED. Ghi tin #46 với A và thời điểm hệ thống nhận. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Ứng viên của người gửi là #46 theo sự kiện gửi. AUT-M16-002 giao ngay tới thành viên hợp lệ đang mở, cung cấp M07 sự kiện tin mới/thành viên/mốc/cuộc đang mở để thông báo trong ứng dụng. Tin giữ vĩnh viễn, không sửa, không quét AI, không báo cáo/Block ở MS1. Tin đầu 1-1 giao không đợi chấp nhận. Dữ liệu kết quả theo bước: Tin #46 nhận 10:01:00, mốc A=#46, B chưa đọc nên Đã gửi, nội dung đến view hợp lệ và sự kiện M07 được cung cấp. Không email, chuông hoặc thông báo được mời. |
| E13.2 | REJECTED | UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Dữ liệu kết quả theo bước: Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. |
| E14.2 | REJECTED | Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Dữ liệu kết quả theo bước: Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. |
| E15.2 | REJECTED | Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Dữ liệu kết quả theo bước: Không trả lịch sử hoặc ghi tin gửi trái quyền. |
| E16.2 | REJECTED | Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Dữ liệu kết quả theo bước: Không trả lịch sử hoặc ghi tin gửi trái quyền. |

### SC-M16-005 — guard → HTTP → writes/UI

| E | Guard nguồn | HTTP đề xuất | Hiệu ứng/continuation nguồn phải giữ |
|---|---|---|---|
| E1 | Yêu cầu ở đúng 20:05:00, tin gửi 20:00:00. | 200 | E1.1: Thu hồi ở đúng 300 giây, gắn cờ, che gốc và trả placeholder cho mọi phía ngay, giữ tin cuối/receipt. #50 thu hồi thành công ở ranh giới đúng 5 phút. → END:SUCCESS |
| E2 | Yêu cầu ở 20:05:01 hoặc cờ vừa bật lại sau khi hạn đã hết. | 403 | E2.1: Từ chối thu hồi vì đã quá 300 giây, không gia hạn vì thời gian Chat tắt. #50 giữ nội dung/trạng thái trước yêu cầu, trôi 301 giây. → END:REJECTED |
| E3 | A chọn tin của B, gồm khi A là Admin nhóm chat. | 403 | E3.1: Từ chối thu hồi do không phải người gửi. #50 sender B, caller A, nội dung và cờ thu hồi giữ nguyên. → END:REJECTED |
| E4 | #50 đã thu hồi trước yêu cầu. | 409 | E4.1: Từ chối thu hồi lần nữa, trả kết quả cho yêu cầu lặp. #50 vẫn là placeholder, gốc được giữ. → END:REJECTED |
| E5 | A thu hồi #49 chưa phải tin mới nhất, vẫn còn hạn. | 200 | E5.1: Chọn thu hồi tin #49 của mình thay vì tin mới nhất #50. D5-old tin 49 gửi 20:00:00, tin 50 gửi 20:01:00, actor chọn 49 lúc 20:04:59. → E5.2<br/>E5.2: Gắn cờ #49, cập nhật placeholder tại #49 cho mọi phía, tin cuối vẫn #50 và chỉ #50 có trạng thái đọc. Tin #49 gửi 20:00:00, thu hồi 20:04:59, #50 gửi 20:01:00. → END:SUCCESS |
| E6 | Tài khoản người yêu cầu đang BANNED khi thao tác. | 403 | E6.1: UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. → END:REJECTED |
| E7 | Cờ Chat Tắt, người yêu cầu không ADMIN hệ thống, kể cả Admin nhóm chat. | 503 | E7.1: UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. → END:REJECTED |
| E8 | ACT-001 — Guest yêu cầu chức năng từ đầu khi cờ Bật. | 401 | E8.1: Chọn thu hồi tin #50 trong G50. Không có phiên đăng nhập, dữ liệu đích như đường chính. → E8.2<br/>E8.2: Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. → END:REJECTED |
| E9 | ACT-007 — ADMIN hệ thống ACTIVE, đã đủ membership/vai trò nhóm/sở hữu/giới hạn như đường chính, cờ Tắt. | 200 | E9.1: Chọn thu hồi tin #50 trong G50. D5 #50 gửi 20:00:00, yêu cầu nhận 20:04:59, A là sender/current. Tin cuối #50, B đã đọc #50. Đường V này tài khoản khởi tạo là ADMIN hệ thống, có đủ tư cách cuộc/nhóm theo đường chính, cờ Tắt. → E9.2<br/>E9.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current, đúng sender A, chưa thu hồi và thời gian trôi không quá 300 giây. Gắn cờ thu hồi, giữ gốc lâu dài. Trả placeholder Tin nhắn đã bị thu hồi ở vị trí #50 cho mọi phía, AUT-M16-002 cập nhật tức thời cho view hợp lệ. Tin cuối vẫn #50, giữ cơ chế receipt UC-M16-007 theo mốc, chỉ một kiểu thu hồi toàn cuộc. #50 gắn đã thu hồi, gốc được giữ và che với mọi actor kể cả staff. Tin cuối là placeholder #50, Đã xem do B đã đọc, vị trí/thời điểm tin giữ nguyên. → END:SUCCESS |
| E10 | ACT-002 — Người dùng ngoài cuộc, chưa từng là thành viên nhóm. | 404 | E10.1: Chọn thu hồi tin #50 trong G50. Cờ Bật, phiên hợp lệ nhưng thiếu vai trò thành viên hiện tại. → E10.2<br/>E10.2: UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. → END:REJECTED |
| E11 | ACT-014 — Cựu đã rời hoặc bị xóa yêu cầu thao tác cần tư cách current. | 404 | E11.1: Chọn thu hồi tin #50 trong G50. Có cutoff rời, chưa gia nhập lại, cờ Bật. → E11.2<br/>E11.2: Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. → END:REJECTED |

### Terminal nguồn SC-M16-005

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current, đúng sender A, chưa thu hồi và thời gian trôi không quá 300 giây. Gắn cờ thu hồi, giữ gốc lâu dài. Trả placeholder Tin nhắn đã bị thu hồi ở vị trí #50 cho mọi phía, AUT-M16-002 cập nhật tức thời cho view hợp lệ. Tin cuối vẫn #50, giữ cơ chế receipt UC-M16-007 theo mốc, chỉ một kiểu thu hồi toàn cuộc. Dữ liệu kết quả theo bước: #50 gắn đã thu hồi, gốc được giữ và che với mọi actor kể cả staff. Tin cuối là placeholder #50, Đã xem do B đã đọc, vị trí/thời điểm tin giữ nguyên. |
| E1.1 | SUCCESS | Thu hồi ở đúng 300 giây, gắn cờ, che gốc và trả placeholder cho mọi phía ngay, giữ tin cuối/receipt. Dữ liệu kết quả theo bước: #50 thu hồi thành công ở ranh giới đúng 5 phút. |
| E2.1 | REJECTED | Từ chối thu hồi vì đã quá 300 giây, không gia hạn vì thời gian Chat tắt. Dữ liệu kết quả theo bước: #50 giữ nội dung/trạng thái trước yêu cầu, trôi 301 giây. |
| E3.1 | REJECTED | Từ chối thu hồi do không phải người gửi. Dữ liệu kết quả theo bước: #50 sender B, caller A, nội dung và cờ thu hồi giữ nguyên. |
| E4.1 | REJECTED | Từ chối thu hồi lần nữa, trả kết quả cho yêu cầu lặp. Dữ liệu kết quả theo bước: #50 vẫn là placeholder, gốc được giữ. |
| E5.2 | SUCCESS | Gắn cờ #49, cập nhật placeholder tại #49 cho mọi phía, tin cuối vẫn #50 và chỉ #50 có trạng thái đọc. Dữ liệu kết quả theo bước: Tin #49 gửi 20:00:00, thu hồi 20:04:59, #50 gửi 20:01:00. |
| E6.1 | REJECTED | UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Dữ liệu kết quả theo bước: Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. |
| E7.1 | REJECTED | UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Dữ liệu kết quả theo bước: Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. |
| E8.2 | REJECTED | Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Dữ liệu kết quả theo bước: Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. |
| E9.2 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Kiểm current, đúng sender A, chưa thu hồi và thời gian trôi không quá 300 giây. Gắn cờ thu hồi, giữ gốc lâu dài. Trả placeholder Tin nhắn đã bị thu hồi ở vị trí #50 cho mọi phía, AUT-M16-002 cập nhật tức thời cho view hợp lệ. Tin cuối vẫn #50, giữ cơ chế receipt UC-M16-007 theo mốc, chỉ một kiểu thu hồi toàn cuộc. Dữ liệu kết quả theo bước: #50 gắn đã thu hồi, gốc được giữ và che với mọi actor kể cả staff. Tin cuối là placeholder #50, Đã xem do B đã đọc, vị trí/thời điểm tin giữ nguyên. |
| E10.2 | REJECTED | UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Dữ liệu kết quả theo bước: Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. |
| E11.2 | REJECTED | Từ chối thao tác cần current membership. Cựu chỉ đọc lịch sử trước cutoff theo SC-M16-003/E13, vào lại qua SC-M16-007 hoặc SC-M16-009. Dữ liệu kết quả theo bước: Nhóm/hộp thư/lịch sử trước cutoff của cựu được giữ, không có thay đổi từ thao tác trái quyền. |

### AUT handoff



User/receipt identities đi qua ChatAccessService.batchIdentities một lần cho tập ID trên trang; không N+1 User HTTP hoặc JOIN bảng users. Mapper escape plain text trên FE; nội dung recalled không nằm trong data/ARIA/title/event gốc.

### Failure path kỹ thuật cần nghiệm thu

Với mutation, nếu flush/required owner write lỗi sau entity transition thì toàn transaction rollback, callback SSE không chạy; HTTP500 hoặc503 theo ApiExceptionHandler, numeric envelope cùng status. Client nhận ApiError, giữ draft/selection, không cập nhật committed model hoặc tự retry POST. Mất kết nối khi server có thể đã commit là outcome UNKNOWN, khác DB rollback đã xác nhận: refetch DB trước thao tác tiếp; GAP001 không cho khẳng định exactly-once/replay. Với read, owner/query failure là lỗi kỹ thuật, không giả items[] hoặc canRequest=true.

## 10. Kiểm thử nghiệm thu dự kiến

Chưa chạy runtime. Dùng Postgre SQL thật kiểm khóa/unique/rollback, browser kiểm visibility/focus/epoch, fake SSE không gửi dữ liệu riêng tư thật.

| IMP | Trigger | Expected |
|---|---|---|
| IMP-01 | 1000/1001/blank/files | 1000 allowed, cònlại 400 |
| IMP-02 | Tin 31 ở 59.999 s/60 s | 429 trước 60, ra khỏi window đúng 60 |
| IMP-03 | 1-1 peer BANNED/DEACT/DELETED | Accept BANNED/DEACT, reject DELETED |
| IMP-04 | Recall 300 s/300.001 s | 300 allowed, beyond 403 |
| IMP-05 | Other owner/already recalled | 403/409, không mutation |
| IMP-06 | DBfail sauinsert trước marker flush | Rollback cả message+marker, không SSE |
| IMP-07 | Recall history/snippet/SSE | Không payload gốc cho ai dù staff |
| IMP-08 | Guest hoặc current account BANNED | 401/403 trước write; system ADMIN không vượt account gate |
| IMP-09 | Chat tắt, system ADMIN vs Chat Admin thường | Chỉ system ADMIN qua cờ; membership/role vẫn kiểm |
| IMP-10 | Outsider hoặc former gọi command current | 404, không leak private content hoặc thay dữ liệu |
| IMP-11 | DB flush thất bại sau write đầu | Rollback mọi required writes, không SSE/popup trước commit |
| IMP-12 | HTTP/SSE/route response khác epoch | Không apply vào viewer/target mới; không tự replay mutation |

## 11. Điểm mở và quyết định review

| GAP nguồn | Nội dung giữ nguyên, chưa coi đã phê duyệt |
|---|---|
| GAP-SC-M16-001 | Chưa chốt lỗi giao/ghi, gửi lại/reconnect/replay, tin cùng thời điểm, nhiều thiết bị/sự kiện đảo, mất quyền/BANNED/cờ đổi khi stream đang mở; tạo nhóm nhiều người không hợp lệ chưa có cam kết nguyên tử. Không tự tạo retry/offline queue/transaction/khóa/message ID tie-break hoặc cho stale stream vượt quyền; giữ tức thời/không lùi/duy nhất mỗi cặp/100/ownership theo nghiệp vụ. Giữ hợp đồng thành công và nhánh từ chối đã chốt; xác định bảo đảm kỹ thuật/giao dịch và lỗi về phân tích/kỹ thuật, không tự thêm UI hoặc triển khai. |
| GAP-SC-M16-003 | Cựu chỉ đọc tới cutoff nhưng nguồn chưa quy định rõ cập nhật mốc khi họ đọc lại và cách hiển thị receipt khi tin mới nhất toàn cuộc nằm sau cutoff; danh sách người xem sau khi rời cũng chưa rõ. Không ghi mốc cựu tới tin toàn cuộc chưa được thấy, không lộ tin/avatar/hoạt động sau cutoff hoặc tự đổi định nghĩa tin mới nhất sang tin cuối cựu được thấy cho receipt. UC003 gọi UC006 cho current; cựu giữ lịch sử và unread trong phạm vi thấy được. Quy tắc mốc/receipt cho cựu cần làm rõ với M07, không tuyên bố đã chốt thuật toán. |
| GAP-SC-M16-005 | Chưa mô tả đầy đủ receipt/hiển thị avatar của tài khoản DEACTIVATED/DELETED trong danh sách đã xem, hoặc mốc khi cựu vào lại. M07 rõ bỏ mute riêng khi rời nhưng không nói reset mốc. Không khôi phục danh tính đã xóa, tự reset mốc/read-all hoặc thay số cuộc bằng số tin. Tin thu hồi vẫn là tin cuối/readstate có thật. Dùng M01/M 02 cho danh tính được cung cấp, một mốc không lùi; quy tắc hiển thị giao nhau cần review, không tự thiết kế. |

Các phương án kỹ thuật trong mục 5/6 chỉ là đề xuất để review phần bị ảnh hưởng; không tự bổ sung business state/exception vào nguồn hoặc tuyên bố đóng GAP. Phần đường chính/guard đã rõ vẫn có đủ method/DTO/query/call order ở trên.

## 12. QA và snapshot nguồn

Đã render/check 6 Mermaid/SVG, kiểm 4 sequence có diễn giải authored 1..N và xem preview nền tối ngày 07/12/2026. Audit 72 liên kết, SHA-256 source và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa application compile/PostgreSQL/browser runtime; user review pending. Giữ điểm mở mục11, chưa tích hoàn tất.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M16.md` | c8ef96e52479806637b0eac334bbe57fa9fe4f73bdacc73913467960050f0671 |
| `docs/specs/us/US-M16.md` | 5648d0c18cefb6d308c9208ffa67621d5013e58b7ada3ef292dacdb785a4596a |
| `docs/specs/scenarios/M16/SC-M16.md` | cedf00717052448ec8806e42a41f6465017dc7b46a6232de38e6b71aa089112c |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/frontend/src/features/chat/routes.tsx` | b9f51c719f35d2023cc0ec0109c6fc4caea7b32d4b5b6567934146ab63caff1b |
| `source/frontend/src/shared/sse.ts` | 61776e5bd0c0196f33031e094f00e056825faa4e7a8be8854bbba68718083c14 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java` | 68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9 |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `.agents/.gpt/system_analysis/output/class-design/notification/chat-popup-and-badge/design.md` | 25d927059a606a91dfc41f972d47e464230bdde934ae2ae89fad4dcb996df4bb |
| `.agents/.gpt/system_analysis/output/class-design/notification/mute-conversation/design.md` | f1a8b7ca4a28eb8be1be6b77de40e4023065d681c4d01a16b5d68178fa0492d1 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ChatJoinRequest.java` | fc65130ac372fc6aaed22848ab09dc33b6f3a8a135c70adbfd608674889a2d74 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ChatMemberProposal.java` | def0d74aa27cba88d43796608fde7089038497632d88b2d3825769cd2eb6fc38 |
| `source/backend/src/main/java/vn/ishare/chat/entity/Conversation.java` | 39e765eaf552ba2315b92dedee2019941ac923adc9af577b09778572ca240974 |
| `source/backend/src/main/java/vn/ishare/chat/entity/ConversationMember.java` | 73921196d229e5b9aa2334138c1517be1409e1330fdd0311056240db8e74ab57 |
| `source/backend/src/main/java/vn/ishare/chat/entity/Message.java` | ffb6c14358c1f92b9c594296a6082b4974db76bbc6eeb5197febbb348c863fdd |
| `source/backend/src/main/java/vn/ishare/chat/enums/ChatRequestStatus.java` | ecc6b72c320192c871cbc371f6afedba302bedf8b7262c5402d8fb1253cf8a25 |
| `source/backend/src/main/java/vn/ishare/chat/enums/ChatRole.java` | a9df658385d1ae4db95f850b5f6cadf85111b7f172caabcec3851ed4321c78dc |
| `source/backend/src/main/java/vn/ishare/chat/enums/ConversationMemberStatus.java` | e35aa51ace8a66882231814a0cec337aeecd774676381b595a826e2568f8536f |
| `source/backend/src/main/java/vn/ishare/chat/enums/ConversationType.java` | 376fd1df8349b2a5207f65c6657aaa6f17941a0584be9c131e92b5b62792701b |
| `source/frontend/src/features/chat/pages/ChatInvitePage.tsx` | 4a910c2a9787a029d5dc8603b9fadee209781a710af59256a1459737ae26c511 |
| `source/frontend/src/features/chat/pages/ConversationPage.tsx` | 27e31c10097af7dec77fb81413f3cdb3869d1bb76e7ec910c67d6b2a4ec7e048 |
| `source/frontend/src/features/chat/pages/MessagesPage.tsx` | ed70e261b61f2a8811f04e13585585da5ed2a0bd8dc71936f19b36e8d74c0d69 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/analysis-design.md` | 0ac7ad730b4b3de2055b8b42ab675bfde48ede2d4d57638a32857bc81633782b |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/detail.md` | f478a2c15e1de97f66582494ac61d70077350930cc00f0f4454d242f2447fd2a |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/report.md` | bf64ad3a5ef31ce8b6c096bf4eac5dcc79b6ebc7dc72e3b2cde37459374d90e1 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/analysis-design.md` | b97c734888053742bcf6b4f9b62e8363a78950da61f8feffe41540cc293867c7 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/detail.md` | a8d830a2ab03691b004cec89af2acb6f76ad3ff72974b10f8683cdc30aa71cb7 |
| `.agents/.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/report.md` | 493fb3cfee6ef02c430e4127d1ebe420faf29caacd960cea3095218530989e11 |
| `.agents/.gpt/system_analysis/output/class-design/chat/CONTRACTS.md` | 9561be43fd37be0627257cd9293f033c30531c177c0991cd4a990e682c2f66f2 |
