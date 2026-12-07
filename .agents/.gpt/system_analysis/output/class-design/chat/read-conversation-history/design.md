# Xem cuộc trò chuyện, lịch sử và cập nhật mốc đọc — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chat / Thành viên 2. Một design.md cuối cùng; chưa application code/runtime, chờ user review.

## 1. Phạm vi và nguồn

Luồng mới/completion theo check list. Đọc [CONTRACTS.md](../CONTRACTS.md) cùng tài liệu này trước khi gen code. FR-M16 v 1.0 Đã chốt, US Chờ duyệt, SC v 1.5 Đang soạn; method/DTO/schema mới là đề xuất.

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
- [ConversationPage.tsx](../../../../../../../source/frontend/src/features/chat/pages/ConversationPage.tsx)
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
| Header tên/allowedActions/readOnly | out | ConversationController.getConversation → ConversationView |
| MessageBubble nội dung/người gửi/time | out | history safe projection, recalled content luôn null |
| Cuộn lên tải cũ | sub | history(cursor), prepend20 giữ anchor |
| Nhãn Tin nhắn mới / về cuối | out/sub | atEnd+visible → markRead candidate hợp lệ |
| visibilitychange/route/viewerEpoch | in hidden | Chỉ current, visible và atEnd mới auto-read |
| Composer / menu Thu hồi | in/sub | messaging-contract-alignment, không viết lại send/recall |

### SC-M16-003 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-012 | Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. | D3 G45 có #1–#45, A current, mốc A=#40, #45 do B gửi, B/C đã đọc #45, D=#42. | M2 | FR-M16-04.01, FR-M16-04.02, FR-M16-04.03, FR-M16-04.04, FR-M16-04.05, FR-M16-04.06, FR-M16-04.07, FR-M16-04.08, FR-M16-04.09, FR-M16-04.10, FR-M16-04.11, FR-M16-04.12, FR-M16-07.01, FR-M16-07.02, FR-M16-07.03, FR-M16-07.04, FR-M16-07.05, FR-M16-07.06, FR-M16-07.07, FR-M16-07.08, FR-M16-07.09, FR-M16-07.10, FR-M16-07.11, BR-M16-13, BR-M16-14, BR-M16-15, BR-M16-16, FR-M16-06.09, FR-M07-07.02, FR-M07-07.06, BR-M07-02, BR-M07-08, BR-M16-12, BR-M16-17, BR-M16-19, BR-M16-26, BR-M16-27, FR-M01-13.06, FR-M01-13.07 |
| M2 | SYSTEM | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả #26–#45 trong D3 theo trang 20 tin, mỗi tin có người gửi/nội dung/thời điểm UTC+7. Mở cuộc current có tin gọi UC-M16-006 với #45. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Cung cấp M07 cuộc đang mở. Tin đã thu hồi hiển thị placeholder tại vị trí cũ. Người gửi DELETED dùng [Người dùng đã xóa], DEACTIVATED dùng Tài khoản tạm thời vô hiệu hoá/avatar mặc định, BANNED dùng danh tính bình thường. | A nhận #26–#45, mốc #40→#45. Tin #45 Đã xem, A xem thấy avatar C, loại B người gửi và A người xem. D chưa đọc không có avatar, tin cũ không có trạng thái. | M3 | FR-M16-04.01, FR-M16-04.02, FR-M16-04.03, FR-M16-04.04, FR-M16-04.05, FR-M16-04.06, FR-M16-04.07, FR-M16-04.08, FR-M16-04.09, FR-M16-04.10, FR-M16-04.11, FR-M16-04.12, FR-M16-07.01, FR-M16-07.02, FR-M16-07.03, FR-M16-07.04, FR-M16-07.05, FR-M16-07.06, FR-M16-07.07, FR-M16-07.08, FR-M16-07.09, FR-M16-07.10, FR-M16-07.11, BR-M16-13, BR-M16-14, BR-M16-15, BR-M16-16, FR-M16-06.09, FR-M07-07.02, FR-M07-07.06, BR-M07-02, BR-M07-08, BR-M16-12, BR-M16-17, BR-M16-19, BR-M16-26, BR-M16-27, FR-M01-13.06, FR-M01-13.07, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |
| M3 | ACT-012 | Cuộn lên đến tin cũ nhất đang hiển thị. | Đang có #26–#45, yêu cầu tin trước #26. | M4 | FR-M16-04.02 |
| M4 | SYSTEM | Kiểm quyền rồi trả 20 tin cũ hơn #6–#25, giữ vị trí đọc. Không đưa mốc từ #45 lùi xuống #25. | A đã thấy #6–#45, mốc A vẫn #45. | M5 | FR-M16-04.02, FR-M16-04.03, FR-M16-07.05, BR-M16-13, BR-M16-17, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28 |
| M5 | ACT-012 | Cuộn lên tiếp đến đầu phần lịch sử đã tải. | Yêu cầu các tin trước #6. | M6 | FR-M16-04.02, FR-M16-04.03 |
| M6 | SYSTEM | Kiểm quyền, trả #1–#5 và dừng tải cũ vì đã tới tin đầu. Cùng chu kỳ 20 tin mỗi lần áp cho lịch sử dài hơn, không giới hạn tổng. AUT-M16-002/003 áp cho tin mới trong lúc đọc theo các nhánh E. | A xem được #1–#45, mốc #45, không có tin cũ hơn #1. | END:SUCCESS | FR-M16-04.01, FR-M16-04.02, FR-M16-04.03, FR-M16-04.05, FR-M16-04.06, FR-M16-03.03, FR-M16-15.01, FR-M16-15.02, FR-M16-15.03, FR-M16-15.04, FR-M16-15.05, FR-M16-15.06, FR-M16-15.07, FR-M16-15.08, BR-M16-02, BR-M16-05, BR-M16-22, BR-M16-23, BR-M01-18, FR-M10-12.08, BR-M10-28, BR-M16-17 |

## 3. Client: com position/state

GET /conversations/{id} lấy header/allowed Actions/invite Code nếu current trước hoặc cùng history query. Message List tải latest 20, prepend older 20 giữ anchor, đến tin đầu dừng; không auto scroll khi đọc cũ. Shared SSE cập nhật tin/placeholder/receipt, dedup messageId, sau reconnect refetch DB. Mở có tin và visible/current mới POST/read tới latestVisibleId sau render; visibilitychange/scroll-to-bottom đủ visible+atEnd mới advance. Hidden hoặc đang đọc cũ chỉ nhãn Tin nhắn mới. Former không composer/management/invite và không markRead lên latest toàn cuộc. Receipt component chỉ gắn latest, SEEN độc lập avatar[].

```mermaid
classDiagram
    direction TB
    namespace View {
      class ConversationPage {
        +conversationId Long
        -messages MessageView[]
        -atEnd boolean
        -documentVisible boolean
        -oldestCursor string nullable
        -model ConversationHistory nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +history(input) Promise~void~
        +markRead(input) Promise~void~
      }
    }
    namespace API {
      class ChatApi {
        +history(input) Promise~ConversationHistory~
        +markRead(input) Promise~ReadReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class ConversationHistory {
        +items MessageView[]
        +nextCursor string nullable
        +latestVisibleId Long nullable
        +readOnly boolean
      }
    }
    ConversationPage --> ChatApi
    ChatApi --> SharedApi
    ConversationPage --> ConversationHistory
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
        +history(path,body,principal) ConversationHistory
        +markRead(path,body,principal) ReadReceipt
      }
    }
    namespace Service {
      class MessageService {
        <<interface>>
        +history(actor,input) ConversationHistory
        +markRead(actor,input) ReadReceipt
      }
      class MessageServiceImpl {
        +history(actor,input) ConversationHistory
        +markRead(actor,input) ReadReceipt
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
        +findById(id) Conversation nullable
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
        +history(principal,input) ConversationHistory
        +markRead(principal,input) ReadReceipt
      }
      class ChatRealtimeService {
        +pushMessage(outcome) void
        +pushRecalled(outcome) void
        +pushRead(outcome) void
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
      class ConversationHistory {
        +items MessageView[]
        +nextCursor string nullable
        +latestVisibleId Long nullable
        +readOnly boolean
      }
      class ChatViewMapper {
        +mapReadReceipt(outcome,viewer) ReadReceipt
        +map(outcome,viewer) ConversationHistory
      }
    }
    ChatWorkflowService --> ChatViewMapper
    ChatWorkflowService --> ChatRealtimeService
    namespace AdditionalDTO {
      class ReadReceipt {
        +conversationId Long
        +lastReadMessageId Long
        +changed boolean
      }
    }
    namespace HeaderRead {
      class ConversationController {
        +getConversation(id,principal) ConversationView
      }
      class ConversationService {
        +getConversation(actor,cid) ConversationView
      }
      class ConversationHeaderMapper {
        +mapHeader(conversation,membership) ConversationView
      }
      class ConversationView {
        +conversationId Long
        +type ConversationType
        +name String nullable
        +isApprovalOn Boolean nullable
        +viewerMembership ConversationMemberStatus
        +viewerRole ChatRole nullable
        +readOnly boolean
        +inviteCode String nullable
        +allowedActions StringList
      }
    }
    ConversationController --> ConversationService
    ConversationService --> ConversationRepository
    ConversationService --> ConversationMemberRepository
    ConversationService --> ConversationHeaderMapper
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, DTO và query mapping

Header: GET `/api/v1/conversations/{id}` → ConversationController.getConversation → ConversationService.getConversation → mapper ConversationView. Former chỉ header tối thiểu/readOnly, không current inviteCode hoặc latest toàn cuộc. GET không đổi marker. FE ConversationPage load header trước controls rồi history; initial response khác route/epoch bị bỏ, lỗi không render stale private metadata. Lời gọi này bổ sung sequence server-header ở mục8; MessageService vẫn sở hữu history/markRead, không chuyển header sang MessageService.


GET messages 200 ConversationHistory; item MessageView `{id,conversationId,sender:UserChatIdentity,content:string|null,displayText,sentAt,isRecalled,receipt:Receipt|null}`. Recalled content null/display Text placeholder. Receipt `{status:SENT|SEEN,readers:UserChatIdentity[]}` chỉ current latest theo policy đãchốt; former chưa chốt receipt trả null theo proposal không leak, giữ GAP003. History query WHERE cid, keyset sentAt/id, former strict sentAt<leftAt, DESC limit 21 rồi đảo items ASC cho FE. Không giới hạn tổng hoặc chỉ 300 tin. Detail header không trả member-list/latest/invite mới cho former.

POST/read body lastMessageId là ứng viên đã thấy; validate same cid/existence/viewability; locks Conversation+own member và compare candidate position với existing scopedmarker. ReadReceipt `{conversationId,lastReadMessageId,changed}`; late #38 giữ#40, #45 thành#45. Current only; former marker/receipt GAP003 chưa tự resolve. MessageService.markRead sau commit pushRead qua workflow. Auth current account/cờ kiểm mọi endpoint. GET history không write/mark Read ngầm.

## 6. Thực thi, transaction, failure và trade-off

Workflow history RO snapshot queries 20 visible+lookahead, batch safe User identity, mapper receipt. markRead requiredtx recheck current under Conversation lock, load candidate+existing message cùng cid, chỉ advance khi mới hơn. Gửi tin cũng gọi cùng internal advance method trong txsend, không endpoint read lầnhai. SSE chat.message không phải bằng chứng đãđọc; FEvisibility/at End mới là trigger gửi markRead. Membership cutoff áp HTTP, event dispatch và Unread. Trade-off explicit POST read tránh read-prefetch ghi marker nhưng cần FE lifecycle chính xác; server auto-read khi chỉ deliver SSE sai vì hidden/scroll up. Timestamp+id total order là technical proposal dưới GAP001, không dùng globallygreatest ID.

Required transaction, khóa, envelope, current access, safe projection và side effects phải tuân [contract chung](../CONTRACTS.md), không copy framework/error schema từ report cũ.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as ConversationPage
    participant A as ChatApi
    participant H as SharedApi
    participant S as Server
    U->>P: open boundary
    P->>P: initialize generation and viewerEpoch
    alt Mở cuộc/cuộn tin cũ
    U->>P: history(input)
    P->>A: history(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/conversations/{id}/messages?cursor=
    S-->>H: ConversationHistory or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: ConversationHistory
    else Mở current hoặc hiển thị tại cuối
    U->>P: markRead(input)
    P->>A: markRead(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/conversations/{id}/read
    S-->>H: ReadReceipt or numeric rejection
    break rejected or transport unknown
    H-->>A: ApiError
    A-->>P: failed outcome
    end
    H-->>A: validated envelope data
    A-->>P: ReadReceipt
    end
    P->>P: render result and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở đúng route/dialog của luồng; tạo state theo target hiện tại, chưa submit mutation.

2. Chụp cid/target/epoch, hủy hoặc bỏ response cũ khi đổi route/account; draft không bị reset bởi query stale.

3. Control “Mở cuộc/cuộn tin cũ” nhận History Query; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

4. Single-flight mutation theo target, read/loadmore giữ cursor đúng generation; không tự retry write unknown.

5. Chọn HTTP/body theo mục 5, credential từ shared auth, không body actorId.

6. Chỉ một Server ở HTTP boundary; controllers/services/repositories ở sequence server.

7. Success write sau commit; numeric status/data.errors/data.reason theo contract, không ProblemDetail.

8. 401 cần signin,403 clear quyền mất,404 không lộ cuộc riêng,409 refetch,503 cờ/lỗi kỹ thuật theo response; không mọi endpoint đều có mọi mã.

9. Giữ draft và thông báo lỗi tại control; không success giả, không gửi lại mutation tự động khi cờ bật.

10. Map typed projection, không JPA entity/private content đã thu hồi.

11. Apply đúng viewerEpoch/generation/target; invalidate keys và continuation cụ thể mục 6.

12. Control “Mở current hoặc hiển thị tại cuối” nhận Read Input{lastMessageId}; điều kiện visible/pending trong mục 2/3, không tin quyền FE thay backend.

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
    participant MR as ConversationMemberRepository
    participant RT as ChatRealtimeService
    participant MP as ChatViewMapper
    participant CR as ConversationRepository
    C->>W: history(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: history(actor,input)
    S->>MR: findMembership(cid,uid)
    S->>R: history(cid,cutoff,key,21)
    S->>A: batchIdentities(senderIds)
    S-->>W: ConversationHistory source rows
    W->>MP: map(outcome,viewer)
    MP-->>W: ConversationHistory
    W-->>C: committed ConversationHistory
```

[![Sequence — server-history](diagrams/server-history.svg)](diagrams/server-history.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Current/former thật, outsider 404.

7. Former cutoff trước mọi projection, read-only.

8. Không User SQL, identity masking theo account.

9. 20 visible +cursor; receipt chỉ scope được phép.

10. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

11. Projection đúng field schema mục 5, conditional fields theo membership.

12. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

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
    participant MR as ConversationMemberRepository
    participant RT as ChatRealtimeService
    participant MP as ChatViewMapper
    participant CR as ConversationRepository
    C->>W: markRead(principal,input)
    W->>A: requireActor(principal,action)
    break access rejected
    A-->>W: numeric 401 403 or 503
    W-->>C: typed access rejection
    end
    W->>S: markRead(actor,input)
    S->>CR: findByIdForUpdate(cid)
    S->>R: findScoped(cid,messageId)
    S->>MR: findMembership(cid,actorId)
    S->>MB: advanceRead(candidate)
    S-->>W: ReadReceipt
    W->>W: commit required read-marker transaction
    W->>RT: pushRead(outcome)
    W->>MP: mapReadReceipt(outcome,viewer)
    MP-->>W: ReadReceipt
    W-->>C: committed ReadReceipt
```

[![Sequence — server-markRead](diagrams/server-markRead.svg)](diagrams/server-markRead.svg)

<!-- sequence-steps:authored:start -->

1. Controller parse đúng HTTP/path/body; workflow là transaction entry, actor không lấy từ body.

2. Kiểm current session/account/cờ theo contract; lệnh sau preview/loadmore vẫn kiểm lại.

3. Dừng trước domain write; FE giữ/clear đúng dữ liệu theo status, không tạo success giả.

4. HTTP code số khớp envelope; không ProblemDetail.

5. Gọi domain service cùng required transaction hoặc read snapshot; các preplan/lock ở mục 6 được thực hiện trước row writes.

6. Khóa đúng Conversation trước load candidate/membership; current-only guard được kiểm lại trong cùng transaction.

7. Candidate thuộc đúng cuộc, không nhận arbitrarycrosscid ID.

8. Domain service lấy đúng membership managed của actor trong cuộc trước khi đổi marker; không hydrate thành viên tùy ý từ body.

9. Chỉ current, compare position không lùi, hydrationimplicit.

10. No-op late marker không phát read change giả.

11. Commit marker update trước pushRead; không gửi receipt chưa được database xác nhận.

12. Đăngký sau commit, current recipients recheck; không SSE trước thi nghiệp vụ commit.

13. Mapper dựng DTO từ kết quả owner và safe fields; không trả JPA entity hoặc nội dung recalled.

14. Projection đúng field schema mục 5, conditional fields theo membership.

15. Write chỉ ack sau commit; query không giả ghi mốc hoặc tạo quan hệ khi chỉ preview.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as ConversationController
    participant A as ChatAccessService
    participant S as ConversationService
    participant R as ConversationRepository
    participant M as ConversationMemberRepository
    participant MP as ConversationHeaderMapper
    C->>A: requireActor(principal,READ_HEADER)
    C->>S: getConversation(actor,cid)
    S->>R: findById(cid)
    S->>M: findMembership(cid,actorId)
    S->>MP: mapHeader(conversation,membership)
    MP-->>S: ConversationView
    S-->>C: ConversationView
```

[![Sequence — server-header](diagrams/server-header.svg)](diagrams/server-header.svg)

<!-- sequence-steps:authored:start -->

1. Current session/account/cờ, không dùng metadata cache như grant.

2. RO snapshot, header read khác mutation markRead.

3. Read-only own Conversation lookup, không write lock hoặc tạo dữ liệu; notfound404.

4. Current hoặc former thật, outsider/staff ngoài cuộc404.

5. Current có inviteCode/allowedActions hợp lệ. Former readOnly, không code/current member list hoặc latest activity sau cutoff.

6. Chỉ fields cho phép theo membership và User identity policy.

7. HTTP200 không markRead hoặc tự gửi tin. FE tiếp tục GET history rồi POST/read nếu visible/current có tin.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi nhánh E và terminal

### SC-M16-003 — guard → HTTP → writes/UI

| E | Guard nguồn | HTTP đề xuất | Hiệu ứng/continuation nguồn phải giữ |
|---|---|---|---|
| E1 | Cuộc chưa có tin khi mở. | 200 | E1.1: Kiểm quyền, trả lịch sử rỗng, không tạo tin/mốc/receipt giả. Cung cấp cuộc đang mở cho M07. D3-rỗng có 0 tin, không có ứng viên ghi mốc. → END:SUCCESS |
| E2 | Tin #46 mới tới lúc A đang đọc tin cũ ở #10, sau đó A chọn cuộn về cuối. | 200 | E2.1: Trả trang cũ #6–#25 mà M3 yêu cầu. Khi A đang tại #10 và tin #46 mới tới, AUT-M16-002 hiển thị tin ngay, giữ vị trí #10, hiện nhãn tin nhắn mới. Chưa ghi mốc tới #46, M07 nhận cuộc đang mở nên không popup. Snapshot độc lập có #1–#46, trước tin mới mốc A=#45, sau tin tới vẫn #45. → E2.2<br/>E2.2: Cuộn xuống tới cuối cuộc để đọc tin mới. Cửa sổ hiển thị, tới #46. → E2.3<br/>E2.3: Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. AUT-M16-003 ghi ứng viên #46 khi hiển thị và ở cuối. Mốc A #45→#46, tin #46 được tính đã đọc của A, trạng thái/avatars theo mốc từng thành viên. → END:SUCCESS |
| E3 | Cửa sổ đang ẩn nhận tin #46, A quay lại cửa sổ đang ở cuối. | 200 | E3.1: Chuyển cửa sổ cuộc trò chuyện sang trạng thái ẩn khi danh sách đang ở cuối. Sau M2 đã mở và đọc tới #45, A chuyển sang cửa sổ khác. → E3.2<br/>E3.2: Hoãn ghi mốc cho tin mới trong khi cửa sổ ẩn. AUT-M16-002 giữ tin để view hợp lệ hiển thị theo yêu cầu thời gian thực, không coi đã giao là đã đọc. Mốc A=#45, tin cuối #46 do B, cửa sổ ẩn. → E3.3<br/>E3.3: Đưa cửa sổ cuộc trò chuyện hiển thị lại tại cuối danh sách. A trở về view ở cuối #46. → E3.4<br/>E3.4: Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. AUT-M16-003 ghi tới #46 khi đủ cả hiển thị và ở cuối. Mốc A #45→#46, chưa đọc trong cuộc được tính lại cho M07. → END:SUCCESS |
| E4 | Cửa sổ hiện lại nhưng A vẫn ở phần tin cũ, chưa chọn cuộn tới cuối. | 200 | E4.1: Cuộn lên phần tin đã tải rồi chuyển cửa sổ sang trạng thái ẩn. Sau M2 trang #26–#45, A đọc phần #30, mốc đã ghi #45. → E4.2<br/>E4.2: Khi #46 tới, hoãn ghi vì cửa sổ ẩn và vị trí vẫn ở phần cũ. Mốc A vẫn #45, tin cuối #46. → E4.3<br/>E4.3: Đưa cửa sổ hiển thị lại tại phần tin cũ, chưa cuộn tới cuối. A vẫn ở #30. → E4.4<br/>E4.4: Trả view hợp lệ, giữ vị trí #30 và nhãn tin nhắn mới, mốc vẫn #45. Chỉ sự kiện tới cuối mới ghi #46 như E2. Cửa sổ hiển thị, đang đọc cũ, tin #46 còn chưa đọc của A. → END:SUCCESS |
| E5 | Tin mới tới khi A đang xem ở cuối và cửa sổ hiển thị. | 200 | E5.1: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả trang #26–#45 lúc mở, ghi mốc tới #45. Khi tin #46 tới trong lúc A vẫn ở cuối và cửa sổ hiển thị, AUT-M16-002 hiển thị ngay, AUT-M16-003 ghi tới #46. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. A current, mốc #45→#46, B gửi #46, không cần tải lại trang. → END:SUCCESS |
| E6 | A mở cuộc và là người duy nhất ngoài người gửi B đã đọc tin mới nhất #45. | 200 | E6.1: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả lịch sử, ghi mốc A tới #45, suy trạng thái Đã xem vì A khác người gửi đã đọc. Loại A người xem và B người gửi khỏi avatar, nên danh sách avatar rỗng. Các tin cũ không có trạng thái. D3-sole B gửi #45, mốc B=#45, C/D=#40, A mở và mốc #40→#45. A thấy Đã xem với danh sách avatar rỗng. → END:SUCCESS |
| E7 | Tài khoản người yêu cầu đang BANNED khi thao tác. | 403 | E7.1: UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. → END:REJECTED |
| E8 | Cờ Chat Tắt, người yêu cầu không ADMIN hệ thống, kể cả Admin nhóm chat. | 503 | E8.1: UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. → END:REJECTED |
| E9 | Cờ Chat Tắt với người không ADMIN tại yêu cầu tải tiếp ở bước M3. | 503 | E9.1: Kiểm quyền ở yêu cầu tải tiếp và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả không tải trang tiếp, giữ dữ liệu và không làm bù yêu cầu khi cờ bật lại. Phần đã trả ở các bước trước giữ phạm vi quyền khi được trả. Yêu cầu tải tiếp hiện tại bị từ chối, chính sách stream đang mở giữ GAP-SC-M16-001. → END:REJECTED |
| E10 | Tài khoản BANNED hoặc phiên không còn hợp lệ tại yêu cầu tải tiếp. | 401/403 | E10.1: Kiểm trạng thái/phiên ở yêu cầu hiện tại và từ chối tải thêm, không dựa vào quyền ở lần tải trước. Không trả trang tiếp theo cho yêu cầu bị chặn. Dữ liệu lưu của cuộc/tin được giữ theo chính sách nguồn. → END:REJECTED |
| E11 | Cờ Chat Tắt với người không ADMIN tại yêu cầu tải tiếp ở bước M5. | 503 | E11.1: Kiểm quyền ở yêu cầu tải tiếp và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả không tải trang tiếp, giữ dữ liệu và không làm bù yêu cầu khi cờ bật lại. Phần đã trả ở các bước trước giữ phạm vi quyền khi được trả. Yêu cầu tải tiếp hiện tại bị từ chối, chính sách stream đang mở giữ GAP-SC-M16-001. → END:REJECTED |
| E12 | Tài khoản BANNED hoặc phiên không còn hợp lệ tại yêu cầu tải tiếp. | 401/403 | E12.1: Kiểm trạng thái/phiên ở yêu cầu hiện tại và từ chối tải thêm, không dựa vào quyền ở lần tải trước. Không trả trang tiếp theo cho yêu cầu bị chặn. Dữ liệu lưu của cuộc/tin được giữ theo chính sách nguồn. → END:REJECTED |
| E13 | ACT-014 — A đã rời hoặc bị xóa lúc 21:00, tin #60 gửi 20:59, #61–#80 gửi sau 21:00. | 200 | E13.1: Mở lại nhóm cũ để đọc lịch sử. D3-cựu, cutoff 21:00, trạng thái Đã rời hoặc Bị xóa. → E13.2<br/>E13.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Chỉ trả #41–#60 trong trang đầu thuộc phạm vi trước cutoff, chỉ đọc. Giữ nhóm trong hộp thư và tính chưa đọc từ tin trước cutoff. Chính sách mốc/receipt khi cựu đọc lại giữ GAP-SC-M16-003. Không có #61–#80 trong nội dung trả. Lịch sử trước cutoff giữ nguyên. → E13.3<br/>E13.3: Cuộn lên xem phần cũ hơn. Yêu cầu trước #41. → E13.4<br/>E13.4: Trả #21–#40 trong phạm vi được xem. Lặp tải tối đa 20 tin khi actor cuộn, tới #1 thì kết thúc tải cũ. Cựu chỉ đọc #1–#60, không thấy hoạt động sau cutoff. → END:SUCCESS |
| E14 | ACT-001 — Guest yêu cầu chức năng từ đầu khi cờ Bật. | 401 | E14.1: Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. Không có phiên đăng nhập, dữ liệu đích như đường chính. → E14.2<br/>E14.2: Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. → END:REJECTED |
| E15 | ACT-007 — ADMIN hệ thống ACTIVE, đã đủ membership/vai trò nhóm/sở hữu/giới hạn như đường chính, cờ Tắt. | 200 | E15.1: Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. D3 G45 có #1–#45, A current, mốc A=#40, #45 do B gửi, B/C đã đọc #45, D=#42. Đường V này tài khoản khởi tạo là ADMIN hệ thống, có đủ tư cách cuộc/nhóm theo đường chính, cờ Tắt. → E15.2<br/>E15.2: Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả #26–#45 trong D3 theo trang 20 tin, mỗi tin có người gửi/nội dung/thời điểm UTC+7. Mở cuộc current có tin gọi UC-M16-006 với #45. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Cung cấp M07 cuộc đang mở. Tin đã thu hồi hiển thị placeholder tại vị trí cũ. Người gửi DELETED dùng [Người dùng đã xóa], DEACTIVATED dùng Tài khoản tạm thời vô hiệu hoá/avatar mặc định, BANNED dùng danh tính bình thường. A nhận #26–#45, mốc #40→#45. Tin #45 Đã xem, A xem thấy avatar C, loại B người gửi và A người xem. D chưa đọc không có avatar, tin cũ không có trạng thái. → E15.3<br/>E15.3: Cuộn lên đến tin cũ nhất đang hiển thị. Đang có #26–#45, yêu cầu tin trước #26. → E15.4<br/>E15.4: Kiểm quyền rồi trả 20 tin cũ hơn #6–#25, giữ vị trí đọc. Không đưa mốc từ #45 lùi xuống #25. A đã thấy #6–#45, mốc A vẫn #45. → E15.5<br/>E15.5: Cuộn lên tiếp đến đầu phần lịch sử đã tải. Yêu cầu các tin trước #6. → E15.6<br/>E15.6: Kiểm quyền, trả #1–#5 và dừng tải cũ vì đã tới tin đầu. Cùng chu kỳ 20 tin mỗi lần áp cho lịch sử dài hơn, không giới hạn tổng. AUT-M16-002/003 áp cho tin mới trong lúc đọc theo các nhánh E. A xem được #1–#45, mốc #45, không có tin cũ hơn #1. → END:SUCCESS |
| E16 | ACT-002 — Người dùng ngoài cuộc, chưa từng là thành viên nhóm. | 404 | E16.1: Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. Cờ Bật, phiên hợp lệ nhưng thiếu vai trò thành viên hiện tại. → E16.2<br/>E16.2: UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. → END:REJECTED |
| E17 | ACT-008 — Staff ACTIVE ngoài cuộc, cờ Bật hoặc ADMIN khi cờ Tắt. | 404 | E17.1: Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. Staff không là current hoặc former của cuộc được chọn. → E17.2<br/>E17.2: Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Không trả lịch sử hoặc ghi tin gửi trái quyền. → END:REJECTED |
| E18 | ACT-007 — Staff ACTIVE ngoài cuộc, cờ Bật hoặc ADMIN khi cờ Tắt. | 404 | E18.1: Mở nhóm G45 để đọc cuộc trò chuyện và lịch sử. Staff không là current hoặc former của cuộc được chọn. → E18.2<br/>E18.2: Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Không trả lịch sử hoặc ghi tin gửi trái quyền. → END:REJECTED |

### Terminal nguồn SC-M16-003

| step | result | condition |
| --- | --- | --- |
| M6 | SUCCESS | Kiểm quyền, trả #1–#5 và dừng tải cũ vì đã tới tin đầu. Cùng chu kỳ 20 tin mỗi lần áp cho lịch sử dài hơn, không giới hạn tổng. AUT-M16-002/003 áp cho tin mới trong lúc đọc theo các nhánh E. Dữ liệu kết quả theo bước: A xem được #1–#45, mốc #45, không có tin cũ hơn #1. |
| E1.1 | SUCCESS | Kiểm quyền, trả lịch sử rỗng, không tạo tin/mốc/receipt giả. Cung cấp cuộc đang mở cho M07. Dữ liệu kết quả theo bước: D3-rỗng có 0 tin, không có ứng viên ghi mốc. |
| E2.3 | SUCCESS | Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. AUT-M16-003 ghi ứng viên #46 khi hiển thị và ở cuối. Dữ liệu kết quả theo bước: Mốc A #45→#46, tin #46 được tính đã đọc của A, trạng thái/avatars theo mốc từng thành viên. |
| E3.4 | SUCCESS | Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. AUT-M16-003 ghi tới #46 khi đủ cả hiển thị và ở cuối. Dữ liệu kết quả theo bước: Mốc A #45→#46, chưa đọc trong cuộc được tính lại cho M07. |
| E4.4 | SUCCESS | Trả view hợp lệ, giữ vị trí #30 và nhãn tin nhắn mới, mốc vẫn #45. Chỉ sự kiện tới cuối mới ghi #46 như E2. Dữ liệu kết quả theo bước: Cửa sổ hiển thị, đang đọc cũ, tin #46 còn chưa đọc của A. |
| E5.1 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả trang #26–#45 lúc mở, ghi mốc tới #45. Khi tin #46 tới trong lúc A vẫn ở cuối và cửa sổ hiển thị, AUT-M16-002 hiển thị ngay, AUT-M16-003 ghi tới #46. Ghi một mốc mỗi người mỗi cuộc bằng tin mới hơn giữa mốc hiện tại và ứng viên qua UC-M16-006. UC-M16-007 suy Đã xem khi có thành viên khác người gửi đọc tới tin cuối, còn lại Đã gửi. Chỉ tin cuối có trạng thái, avatar loại người gửi và chính người xem, gộp nhiều người, loại người chưa đọc tới. Cập nhật receipt ngay cho các view hợp lệ và cung cấp mốc/tin chưa đọc được thấy cho M07. Dữ liệu kết quả theo bước: A current, mốc #45→#46, B gửi #46, không cần tải lại trang. |
| E6.1 | SUCCESS | Kiểm phiên và trạng thái người gọi, cờ Chat và quyền theo thao tác trong UC-M16-018. Trả lịch sử, ghi mốc A tới #45, suy trạng thái Đã xem vì A khác người gửi đã đọc. Loại A người xem và B người gửi khỏi avatar, nên danh sách avatar rỗng. Các tin cũ không có trạng thái. Dữ liệu kết quả theo bước: D3-sole B gửi #45, mốc B=#45, C/D=#40, A mở và mốc #40→#45. A thấy Đã xem với danh sách avatar rỗng. |
| E7.1 | REJECTED | UC-M16-018 từ chối thao tác Chat và trả kết quả bị chặn. Tài khoản chỉ có quyền khiếu nại chính lệnh ban theo M09. Dữ liệu kết quả theo bước: Yêu cầu hiện tại chưa được thực hiện, không có quyền Chat từ vai trò thành viên hoặc quản trị hệ thống. |
| E8.1 | REJECTED | UC-M16-018 từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Giữ lối vào, biểu tượng/số chưa đọc M07 và nút Nhắn tin trên hồ sơ, giữ dữ liệu do thao tác này, bật lại không làm bù. Hạn thu hồi vẫn trôi, AUT-M16-001 vẫn xử lý trigger đã chốt. Dữ liệu kết quả theo bước: Yêu cầu này bị từ chối. Không ghi thay đổi từ yêu cầu người dùng. Hiệu ứng AUT độc lập tuân nền N1. |
| E9.1 | REJECTED | Kiểm quyền ở yêu cầu tải tiếp và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả không tải trang tiếp, giữ dữ liệu và không làm bù yêu cầu khi cờ bật lại. Dữ liệu kết quả theo bước: Phần đã trả ở các bước trước giữ phạm vi quyền khi được trả. Yêu cầu tải tiếp hiện tại bị từ chối, chính sách stream đang mở giữ GAP-SC-M16-001. |
| E10.1 | REJECTED | Kiểm trạng thái/phiên ở yêu cầu hiện tại và từ chối tải thêm, không dựa vào quyền ở lần tải trước. Dữ liệu kết quả theo bước: Không trả trang tiếp theo cho yêu cầu bị chặn. Dữ liệu lưu của cuộc/tin được giữ theo chính sách nguồn. |
| E11.1 | REJECTED | Kiểm quyền ở yêu cầu tải tiếp và từ chối với thông báo “Hệ thống đang bận, vui lòng thử lại sau”. Trả kết quả không tải trang tiếp, giữ dữ liệu và không làm bù yêu cầu khi cờ bật lại. Dữ liệu kết quả theo bước: Phần đã trả ở các bước trước giữ phạm vi quyền khi được trả. Yêu cầu tải tiếp hiện tại bị từ chối, chính sách stream đang mở giữ GAP-SC-M16-001. |
| E12.1 | REJECTED | Kiểm trạng thái/phiên ở yêu cầu hiện tại và từ chối tải thêm, không dựa vào quyền ở lần tải trước. Dữ liệu kết quả theo bước: Không trả trang tiếp theo cho yêu cầu bị chặn. Dữ liệu lưu của cuộc/tin được giữ theo chính sách nguồn. |
| E13.4 | SUCCESS | Trả #21–#40 trong phạm vi được xem. Lặp tải tối đa 20 tin khi actor cuộn, tới #1 thì kết thúc tải cũ. Dữ liệu kết quả theo bước: Cựu chỉ đọc #1–#60, không thấy hoạt động sau cutoff. |
| E14.2 | REJECTED | Từ chối yêu cầu Chat của Guest, trả kết quả không được thực hiện chức năng này. Dữ liệu kết quả theo bước: Không cấp quyền thực hiện yêu cầu Chat hoặc xem lịch sử cho Guest. |
| E15.6 | SUCCESS | Kiểm quyền, trả #1–#5 và dừng tải cũ vì đã tới tin đầu. Cùng chu kỳ 20 tin mỗi lần áp cho lịch sử dài hơn, không giới hạn tổng. AUT-M16-002/003 áp cho tin mới trong lúc đọc theo các nhánh E. Dữ liệu kết quả theo bước: A xem được #1–#45, mốc #45, không có tin cũ hơn #1. |
| E16.2 | REJECTED | UC-M16-018 kiểm tư cách đúng cuộc/nhóm và từ chối yêu cầu vì thiếu quyền thành viên hiện tại. Dữ liệu kết quả theo bước: Không đọc dữ liệu hoặc thay đổi trạng thái bằng yêu cầu trái quyền. |
| E17.2 | REJECTED | Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Dữ liệu kết quả theo bước: Không trả lịch sử hoặc ghi tin gửi trái quyền. |
| E18.2 | REJECTED | Kiểm tư cách và từ chối truy cập cuộc của người khác, kể cả ADMIN đã qua cổng cờ. Dữ liệu kết quả theo bước: Không trả lịch sử hoặc ghi tin gửi trái quyền. |

### AUT handoff



User/receipt identities đi qua ChatAccessService.batchIdentities một lần cho tập ID trên trang; không N+1 User HTTP hoặc JOIN bảng users. Mapper escape plain text trên FE; nội dung recalled không nằm trong data/ARIA/title/event gốc.

### Failure path kỹ thuật cần nghiệm thu

Với mutation, nếu flush/required owner write lỗi sau entity transition thì toàn transaction rollback, callback SSE không chạy; HTTP500 hoặc503 theo ApiExceptionHandler, numeric envelope cùng status. Client nhận ApiError, giữ draft/selection, không cập nhật committed model hoặc tự retry POST. Mất kết nối khi server có thể đã commit là outcome UNKNOWN, khác DB rollback đã xác nhận: refetch DB trước thao tác tiếp; GAP001 không cho khẳng định exactly-once/replay. Với read, owner/query failure là lỗi kỹ thuật, không giả items[] hoặc canRequest=true.

## 10. Kiểm thử nghiệm thu dự kiến

Chưa chạy runtime. Dùng Postgre SQL thật kiểm khóa/unique/rollback, browser kiểm visibility/focus/epoch, fake SSE không gửi dữ liệu riêng tư thật.

| IMP | Trigger | Expected |
|---|---|---|
| IMP-01 | 45 tin lịch sử | 20+20+5, marker không lùi khi older |
| IMP-02 | Hidden/scroll up có tin mới | Không advance tới khi visible+atEnd |
| IMP-03 | SEEN chỉ viewer đã đọc | SEEN nhưng avatars rỗng |
| IMP-04 | Former leftAt 21 h | Chỉ tin<21 h, không header/eventfuture |
| IMP-05 | Read candidate cuộc khác | Reject, marker unchanged |
| IMP-06 | Message recalled latest | Vẫn latest/receipt, content gốc ẩn |
| IMP-07 | Guest hoặc current account BANNED | 401/403 trước write; system ADMIN không vượt account gate |
| IMP-08 | Chat tắt, system ADMIN vs Chat Admin thường | Chỉ system ADMIN qua cờ; membership/role vẫn kiểm |
| IMP-09 | Outsider hoặc former gọi command current | 404, không leak private content hoặc thay dữ liệu |
| IMP-10 | DB flush thất bại sau write đầu | Rollback mọi required writes, không SSE/popup trước commit |
| IMP-11 | HTTP/SSE/route response khác epoch | Không apply vào viewer/target mới; không tự replay mutation |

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
