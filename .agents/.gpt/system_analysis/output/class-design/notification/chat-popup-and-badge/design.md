# Popup và số cuộc trò chuyện chưa đọc — phân tích và thiết kế phục vụ code

[Vietnamese Doc] — 07/12/2026. Module code `notification`, Thành viên1. Một design.md cuối cùng và SVG kèm theo, không chương báo cáo. Chưa application code/runtime; user review pending.

## 1. Phạm vi và căn cứ

SC-M07-007/AUT008: initial/catch-up unread conversation count và popup mỗi actual new message. Chat owner giữ tin/read markers; Notification chỉ personal badge facade/mute/popup delivery.

Các endpoint/method/DTO/domain methods và index/schema bổ sung là đề xuất triển khai, không khẳng định skeleton đã có. Source status giữ nguyên; dùng mẫu đại diện để kiểm độ chi tiết, ưu tiên ARCH/ADR hiện hành ở technical contract.

- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [US-M07.md](../../../../../../../docs/specs/us/US-M07.md)
- [SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md)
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
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java)
- [MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java)
- [MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java)
- [NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java)
- [FR-M16.md](../../../../../../../docs/specs/fr/FR-M16.md)
- [SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [SseMessage.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/sse/SseMessage.java)

## 2. Suy dẫn boundary, control và operation

| Control/trigger SC | in/out/sub | Operation/owner/result |
|---|---|---|
| Message icon/count | out/sub | NotificationQueryService.chatUnread→ChatQueryService count→/messages |
| Popup message | out/sub | NotificationChatDispatcher→sharedSSE→NewMessagePopupHost; route suppression per tab |
| Chat read/send/recall events | in | Invalidate count API, kể cả per/global mute |

### SC-M07-007 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở ứng dụng để kiểm tra tin nhắn mới. | D-CHAT: C71 (1-1 với Bình) có 5 tin chưa đọc được thấy; C72 (nhóm đang là thành viên) có 2; C73 (nhóm đã rời09:00) có 1 tin08:50 chưa đọc, 1 tin09:10 không được thấy, mốc đọc08:30. C74 không có quyền nên không tính; C75 là nhóm cũ chỉ có tin sau lúc rời nên không tính. Số cuộc chưa đọc=3, số tin chưa đọc được thấy=8. C71 mute riêng, C72 Đang nhận, global mute=false. | M2 | FR-M07-07.01, FR-M07-07.02 |
| M2 | SYSTEM | Hệ thống xác định Lan có phiên, lấy mốc đọc và tin được thấy từ M16; đếm mỗi cuộc có ít nhất một tin chưa đọc được thấy một lần, kể cả cuộc mute. Hiện biểu tượng Tin nhắn riêng với số3, tách chuông; không tự đánh dấu tin hay thông báo đã đọc. | C71, C72, C73 đóng góp3; C74/C75 không góp; 8 tin được thấy không biến thành badge 8; chuông 3 giữ riêng | END:SUCCESS | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10 |

## 3. Thiết kế client và state

SCR-M07-03 ở app shell, không mở thêm SSE stream. MessageIconBadge dẫn /messages; mở inbox không tự đọc mọi cuộc. Count0 ẩn Counter; hiển thị là số cuộc, không tổng tin. NewMessagePopupHost nhận notification.chat theo event contract, không NotificationItem/chuông. Sử dụng useSseEvent của shared provider, không tạo EventSource riêng. ChatOFF vẫn icon/count; click do Chat owner trả gate. Popup mỗi tin mới chỉ trên tab không đang xem đúng cuộc, không phát lại khi reconnect. Mute chỉ popup, không số đếm.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ChatNotificationSurface {
        +onChatEvent(event) void
        +openInbox() void
        +openPopup(conversationId) void
        +messageIcon Button
        +badge Counter
        +popupHost NewMessagePopupHost
        +popupClose Button
        -unreadConversations number
        -activeConversationId number nullable
        -seenMessageIds IdSet
        -popup ChatPopupView nullable
        -model ChatUnreadView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +getChatUnreadCount(input) Promise~void~
      }
    }
    namespace API {
      class NotificationApi {
        +getChatUnreadCount(input) Promise~ChatUnreadView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class ChatUnreadView {
        +unreadConversations number
      }
    }
    ChatNotificationSurface --> NotificationApi
    NotificationApi --> SharedApi
    ChatNotificationSurface --> ChatUnreadView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M07-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-03--default--desktop--dark.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “”.
- [SCR-M07-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-03--default--desktop.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “”.

## 4. Thiết kế server, lớp thực thể và owner

Chỉ vẽ entity và methods tham gia luồng. Các domain methods mới phải được viết; source hiện có fields/constructors/association helpers, không phải use-case implementation.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class NotificationController {
        +chatUnread(actor) ApiResponse~ChatUnreadView~
      }
    }
    namespace Service {
      class NotificationQueryService {
        <<interface>>
        +chatUnread(actor) ChatUnreadView
      }
      class NotificationQueryServiceImpl {
        +chatUnread(actor) ChatUnreadView
      }
    }
    namespace Owners {
      class UserAccessService {
        +requireAuthenticated(proof,action) ActorContext
      }
      class ChatQueryService {
        +unreadConversationCount(uid) long
        +popupContext(messageId,recipientId) ChatDeliveryContext
      }
      class MuteService {
        +isChatMuted(uid,conversationId) boolean
      }
      class NotificationChatDispatcher {
        +prepare(messageOutcome) ChatDeliveryPlan
        +dispatchAfterCommit(plan) void
      }
      class SseService {
        <<interface>>
        +send(uid,message) void
      }
      class ChatWorkflow {
        +sendMessage(actor,input) MessageOutcome
      }
      class ChatPopupMapper {
        +view(context) ChatPopupView
      }
    }
    NotificationController --> NotificationQueryService
    NotificationQueryServiceImpl ..|> NotificationQueryService
    NotificationQueryServiceImpl --> UserAccessService
    NotificationQueryServiceImpl --> ChatQueryService
    ChatWorkflow --> NotificationChatDispatcher
    NotificationChatDispatcher --> ChatQueryService
    NotificationChatDispatcher --> MuteService
    NotificationChatDispatcher --> ChatPopupMapper
    NotificationChatDispatcher --> SseService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP/trigger, DTO, query và reverse mapping

GET `/api/v1/notifications/chat-unread-count` →200 `{unreadConversations:number}`;401 Guest/invalid session,403 account không truy cập,503 owner failure. ChatOFF không503 ở **badge query**, không đồng nghĩa mở inbox được phép.

```typescript
type ChatUnreadView={unreadConversations:number}
type ChatPopupView={conversationId:number;messageId:number;senderName:string;preview:string;
 unreadConversations?:number} // count in event is an optional hint, API is authoritative.
```

notification.chat chỉ tạo popup khi current member,not own sender,not global/per mute. Shared subscriber per-tab suppress nếu route đang mở đúng cuộc. Mute không được chặn cập nhật badge: dùng **chat.message/chat.read/chat.recalled** đã có trong ARCH để coalesce GET badge; initial/reconnect API bổ sung gaps. Không cần event mới hoặc send popup rỗng khi mute. Owner Chat bắt buộc vẫn phát invalidation của chính dữ liệu message/read đủ quyền cho các tab/thiết bị, không lọc toàn bộ chat.* bằng Notification mute. Đây là integration contract làm rõ câu ARCH “nếu không tắt” chỉ áp notification.chat popup, không mọi unread updates.

ChatQueryService count predicate: mỗi visible conversation có message position lớn hơn read marker, exclude messages viewer không thấy; member cũ cutoff leftAt, không tự đọc tin sau cutoff. Missing read marker theo owner M16, không Notification đoán0/unreadAll. Sender/preview từ Chat safe presentation, count từ query không sắp xếp bằng notification dates. Không gửi Chat email/bell, không lưu popup backlog. Data object public DTOnames chỉ proposal, giữ current auth trên catchup/push.

### Baseline kiến trúc và transaction

FR-M07 v1.5 Đã chốt; US-M07 Chờ duyệt; SC-M07 v1.5 **Đang soạn**. ARCH v0.11/ADR001/003 xác định `notification` sở hữu6 bảng: notifications,notification_emails,notification_settings,muted_posts,muted_conversations,counted_upvoters. Follow/Bookmark thuộc interaction, Chat messages/read markers thuộc chat, role proposal thuộc administration, Post/Comment thuộc post. Không SQL/repository xuyên owner hoặc dùng JPA association để thay service quyền. Foreign service signatures ở đây là proposed contracts nếu chưa có implementation.

HTTP dùng `ApiResponse<T>={code:number,message:string,data:T}`, numeric code khớp HTTP; validation `data.errors:[{field,message}]`. JSON success không dùng204; không copy ProblemDetail/businessCode chuỗi từ mẫu cũ. SSE khác HTTP JSON: `event: type`, `data: JSON của data`, không bọc ApiResponse, theo SseMessage source.

Viewer/principal/sid/current account qua User owner. Guest401; BANNED không được chuông/page/mark-read, DEACTIVATED/DELETED không tự có phiên ứng dụng. Mod/Admin chỉ có dữ liệu cá nhân. Điều kiện **tạo cho recipient** khác điều kiện **viewer**: BANNED/DEACTIVATED vẫn được lưu thông báo, DELETED không tạo mới. Causer DEACTIVATED/DELETED thay tên backend, không lấy tên/PII cũ từ snapshot để lộ. Không báo self ở sự kiện thường; bảo mật M01 còn GAP001, không gán actor=null hoặc bypass self tùy tiện.

Required owner writes cùng một workflow transaction proxy/TransactionTemplate, không REQUIRES_NEW nối tiếp hoặc @Async/broker/outbox cho dữ liệu bắt buộc. SSE sau commit, SMTP ngoài write transaction/locks. Khi cần nhiều User/reference lock, caller preplan scalar IDs và khóa tăng dần trước Group/Post/Conversation→notification rows; plan đổi thì abort/replan trước write. Notification service không tự lấy late User write lock sau khi caller đã giữ Post/Conversation. FK refs qua owner, không Notification tự tìm User/Post repo. Các read chỉ dùng projection/mapper, ORM hydrate implicit; constructor chỉ khi tạo entity/DTO mới. Helper JPA có thể initialize association, cần đo SQL thật.

Không event bus, durable SSE replay, Last-Event-ID hay exactly-once. Một stream có Authorization mỗi tab; mở nhiều tab tạo nhiều connection của cùng user là hợp lệ. DB lưu thông báo là nguồn tải lại; Chat badge lấy mốc đọc/tin được thấy từ Chat, không COUNT Notification hay cộng local số tin. Không cron xóa notifications cũ.


## 6. Thực thi, invariant, failure và đánh đổi

1. On mount/after reconnect lấy count qua Notification facade→Chat owner, không có Chat feature gate ở internal count. Guest không icon, account states theo User owner.
2. Khi message thực sự commit, owner phát chat.message; mute policy chỉ quyết notification.chat popup. Count listen chat.message/read/recalled rồi refetch, không bị mute mất badge.
3. Popup plan chỉ gửi current recipient member có quyền tin, exclude sender; no bell/email. Saucommit transport best-effort, disconnect không resend popup, API catchup count/message theo M16.
4. FE mỗi tab tự đối chiếu conversation route, tránh server-global suppression làm mất popup ở thiết bị khác. Một message nhiều unread tin vẫn chỉ một conversation count.
5. Click icon mở inbox, click popup mở cuộc theo owner. Không lấy hành vi mở inbox làm read-all, không thay read marker cục bộ.
6. Reuse chat.* + badge API tránh schema/event mới nhưng thêm HTTP refetch; coalesce burst và bỏ stale responses. Đưa count vào popup-only event ít request hơn nhưng sai khi muted. Best-effort nhiều tab không hứa popup exactly once toàn user hoặc replay offline.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as ChatNotificationSurface
    participant A as NotificationApi
    participant H as SharedApi
    participant S as Server
    U->>P: open personal surface
    P->>P: capture route and viewer epoch
    alt Tải số cuộc chưa đọc
    U->>P: getChatUnreadCount(input)
    P->>A: getChatUnreadCount(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/notifications/chat-unread-count
    S-->>H: ChatUnreadView or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: ChatUnreadView
    end
    P->>P: render safe current state
    S-->>P: notification.chat over shared SSE
    P->>P: onChatEvent(event)
    P->>A: getChatUnreadCount(input)
    A-->>P: ChatUnreadView
    U->>P: openInbox()
    U->>P: openPopup(conversationId)
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor vào boundary thuộc luồng này, controls/state theo mục3. Không lấy userId tùy ý để xem/chỉnh người khác.

2. Khởi tạo model=null, pending=false; hủy/loại response cũ khi đổi target hoặc phiên.

3. Actor chọn nhánh Tải số cuộc chưa đọc, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

4. Typed EmptyInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

5. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

6. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

7. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

8. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

9. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

10. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

11. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

12. Tên/text render an toàn, kiểm A11y/focus/menu keyboard theo UI Kit; role/quyền UI chỉ UX.

13. Một transport Server, event không ApiResponse; shared parser/provider ở luồng delivery, no extra connection.

14. Nếu current route conversationId khớp thì không popup trên tab này, tab khác vẫn có thể hiện. Dedup messageId bounded theo session, không replay popup cũ.

15. Nghe cả chat.message/chat.read/chat.recalled để invalidate count kể cả muted, debounce/coalesce requests, không đếm local sốmessage.

16. Transport HTTP như sequence đầu; count API source M16 luôn áp quyền hiện tại, kể cả ChatOFF.

17. Navigate/messages, không auto mark all Chat hoặc bell read.

18. Navigate cuộc cụ thể, Chat owner kiểm quyền/cờ tại request mới; closepopup chỉ UX, không read marker.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as NotificationController
    participant S as NotificationQueryServiceImpl
    participant U as UserAccessService
    participant Q as ChatQueryService
    C->>S: chatUnread(actor)
    S->>U: requireAuthenticated(proof,READ_CHAT_BADGE)
    S->>Q: unreadConversationCount(uid)
    Q-->>S: unread conversation count
    S-->>C:200 ChatUnreadView
```

[![Sequence — server-count-sequence](diagrams/server-count-sequence.svg)](diagrams/server-count-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Notification endpoint không blanket gate CHAT_ENABLED, principal chỉ của chính viewer.

2. Current account/session; Guest401, invalid account/session denied theo User owner, không lấy userId khác.

3. Chat owner query messages/read marker/current hoặcformer membership. Internal count không kiểm Chat feature gate để giữ lối vào khiOFF.

4. COUNT distinct cuộc có≥1tin được thấy và chưa đọc; mute không tham gia predicate. Former member chỉ sentAt trước leftAt theo M16.

5. D-CHAT=3cuộc/8tin→3. Không update read marker, không notifications insert hoặc email.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as ChatWorkflow
    participant D as NotificationChatDispatcher
    participant Q as ChatQueryService
    participant M as MuteService
    participant MAP as ChatPopupMapper
    participant SSE as SseService
    W->>D: prepare(messageOutcome)
    D->>Q: popupContext(messageId,recipientId)
    Q-->>D: ChatDeliveryContext
    D->>M: isChatMuted(uid,conversationId)
    M-->>D: muted boolean
    D->>MAP: view(context)
    MAP-->>D: ChatPopupView
    W->>D: dispatchAfterCommit(plan)
    opt Current recipient eligible and not muted
    D->>SSE: send(uid,message)
    end
```

[![Sequence — server-popup-sequence](diagrams/server-popup-sequence.svg)](diagrams/server-popup-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Chỉ actual message persisted trong Chat tx; caller phát chat.message/read events theo Chat contract, không DB bell row.

2. Mỗi recipient khác sender và current member được nhận message. Data/presentation của Chat, không Notification tự query ChatRepo.

3. Former members không popup cho tin sau rời; recipient không quyền không có preview.

4. global OR per; true thì không notification.chat, nhưng chat.* owner event vẫn invalidate badge.

5. Không lookup MutedPost hoặc tạo Notification record cho Chat.

6. Plaintext preview ngắn đề xuất64codepoints, sender presentation theo Chat/User owner, không rawHTML hoặc full transcript.

7. conversationId/messageId/senderName/preview; không coi unreadCount trong event là authority duy nhất.

8. Đăng hook trong tx, thực thi sau toàn Chat required writes commit. Rollback không popup; no SMTP hoặc socket I/O under tx.

9. SseMessage(notification.chat,safe DTO), fanout mọi ready connection; server không suppress cho cảuser chỉ vì một tab đang mở cuộc.

<!-- sequence-steps:authored:end -->

## 9. Trace exceptions, terminal và tự động hóa

### SC-M07-007 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M2 | Lan chọn mở hộp thư từ biểu tượng sau khi kiểm tra số tin | E1.1 | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10, FR-M16-03.01, FR-M16-07.01 |
| E2 | system | M2 | Toàn bộ Chat bị mute hoặc các cuộc có tin đều mute riêng | E2.1 | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10, FR-M07-09.03 |
| E3 | system | M2 | Cờ Chat tắt | E3.1 | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10 |
| E4 | system | M2 | Chỉ nhóm cũ có tin mới sau lúc rời, không còn tin chưa đọc được thấy | E4.1 | FR-M07-07.02, BR-M07-02, FR-M16-07.10 |
| E5 | system | M2 | Chỉ một cuộc nhận nhiều tin chưa đọc | E5.1 | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10 |
| E6 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M07-07.04 |
| E7 | system | M1 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-09.07, BR-M07-02, BR-M07-08, FR-M16-07.10 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |
| E2 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |
| E3 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |
| E4 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |
| E5 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |
| E6 | 401 | Guest không icon/dữ liệu Chat, no-write. |
| E7 | 200 badge; owner route nếu mở | Đếm cuộc được thấy theo M16, gồm mute và tin trước khi rời; không Chat rows trong chuông/email. |

### SC-M07-007 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống xác định Lan có phiên, lấy mốc đọc và tin được thấy từ M16; đếm mỗi cuộc có ít nhất một tin chưa đọc được thấy một lần, kể cả cuộc mute. Hiện biểu tượng Tin nhắn riêng với số3, tách chuông; không tự đánh dấu tin hay thông báo đã đọc. Dữ liệu kết quả theo bước: C71, C72, C73 đóng góp3; C74/C75 không góp; 8 tin được thấy không biến thành badge 8; chuông 3 giữ riêng |
| E1.3 | SUCCESS | Hệ thống chuyển tới hộp thư Chat M16, hiển thị các cuộc Lan là thành viên hoặc thành viên cũ theo quyền. Không coi mở hộp thư là đọc hết mọi cuộc; thao tác mở/đọc từng cuộc thuộc M16. Dữ liệu kết quả theo bước: Hộp thư của Lan; chỉ báo vẫn theo read marker M16, không tự ghi badge 0 hoặc thay chuông |
| E2.1 | SUCCESS | Hệ thống vẫn đếm đủ C71, C72, C73 theo dữ liệu được thấy, trả số3; mute chỉ chặn popup, không làm badge 0 hoặc đưa tin vào chuông/email. Dữ liệu kết quả theo bước: global mute=true hoặc per-conversation mute=true; Chat 3, chuông 3 |
| E3.1 | SUCCESS | Hệ thống vẫn trả biểu tượng và số cuộc chưa đọc theo dữ liệu M16; không tự coi cờ tắt là hết tin hoặc xóa lịch sử. Hành vi thao tác bên trong Chat khi mở do M16 sở hữu. Dữ liệu kết quả theo bước: D-CHAT cho badge 3; chưa yêu cầu mở hộp thư trong đường này |
| E4.1 | SUCCESS | Hệ thống dùng quyền tin/mốc đọc của M16, không đếm tin gửi sau lúc rời. Trả số0 nếu không cuộc nào còn tin chưa đọc được thấy; không đổi mốc để tạo kết quả này. Dữ liệu kết quả theo bước: C73 trước rời đã đọc hết; chỉ tin09:10 sau lúc rời09:00 chưa đọc nhưng không được thấy; C71/C72 không unread |
| E5.1 | SUCCESS | Hệ thống đếm cuộc có tin chưa đọc, không đếm số tin; trả1 và giữ số chuông độc lập. Dữ liệu kết quả theo bước: C71 có 5 tin được thấy chưa đọc; mọi cuộc khác không unread; badge 1, không5 |
| E6.2 | REJECTED | Hệ thống không hiện biểu tượng Tin nhắn cho Guest; không trả dữ liệu cuộc trò chuyện. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E7.2 | SUCCESS | Hệ thống xác định Mod Mai có phiên, lấy mốc đọc và tin được thấy từ M16; đếm mỗi cuộc có ít nhất một tin chưa đọc được thấy một lần, kể cả cuộc mute. Hiện biểu tượng Tin nhắn riêng với số3, tách chuông; không tự đánh dấu tin hay thông báo đã đọc. Dữ liệu kết quả theo bước: C71, C72, C73 đóng góp3; C74/C75 không góp; 8 tin được thấy không biến thành badge 8; chuông 3 giữ riêng |

### AUT/RULE liên quan

| ID | Trigger/phạm vi | Contract/kết quả | Nguồn |
|---|---|---|---|
| AUT-M07-008 | M16 phát tin mới hoặc dữ liệu unread | Mỗi tin mới hiện một popup cho thành viên đang mở ứng dụng, trừ đang xem đúng cuộc, mute riêng hoặc global mute. Không tạo bản ghi chuông/email Chat. Số cuộc theo read marker/tin được thấy M16 gồm mute; người cũ chỉ tính tin trước lúc rời. Cờ Chat tắt vẫn hiện biểu tượng/số; thao tác Chat khi mở do M16. Không tự thêm retry popup/nội dung popup chưa có nguồn. | FR-M07-02.10, FR-M07-07.01, FR-M07-07.02, FR-M07-07.03, FR-M07-07.04, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.07, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-05.03, FR-M16-07.10 |
| RULE-M07-001 | Kênh/người nhận/quyền | Chỉ các loại BR01/03, đúng owner và quyền Private; không tự nhận sự kiện của mình, không tạo cho DELETED; giữ tạo cho BANNED/DEACTIVATED nhưng quyền xem độc lập. Không Accepted Answer, nhắc Lớp/Khối, thông báo Topic có bài mới, đổi Topic/Tag bởi Mod/Admin, khiếu nại chỉ ADMIN thấy, digest hay cài đặt theo loại. Nhắc tên vẫn chịu quyền/recipient chung và mốc công khai của M01; bảo mật cần làm rõ causer theo GAP001. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.10, FR-M07-02.11, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, BR-M07-01, BR-M07-03, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24 |
| RULE-M07-002 | Lưu/hiện/đọc/mở | Giữ vô thời hạn, lưu UTC và hiện Asia/Ho_Chi_Minh; chuông 10/trang 20 mỗi lần, cập nhật cuối giảm dần, số unread toàn tập không tính Chat. Chỉ xem của mình, Guest bị từ chối, BANNED không xem. Mở danh sách không đọc; click từng thông báo đọc trước kiểm đích, đã đọc giữ nguyên; mark-all chỉ thông báo mình. Đích xóa/ẩn/mất quyền hiện Nội dung không tồn tại vẫn giữ read/bản ghi; ngoại lệ chủ nội dung chỉ đọc thuộc M03/M04. Causer DEACTIVATED/DELETED hiện nhãn đã chốt, không tự đổi thông báo về unread ngoài gộp upvote. | FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.06, FR-M07-05.07, FR-M07-05.09, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.03, FR-M07-06.04, FR-M07-06.05, FR-M07-06.06, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-14, BR-M07-22, BR-M07-24, BR-M07-27 |
| RULE-M07-003 | Follow và vòng đời | Chỉ User/Topic; phiên bắt buộc, không tự follow mình hoặc bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ; M01 xóa quan hệ khi DELETED, M05 chuyển/bỏ follow khi gộp/xóa Topic. Unfollow không báo; follow lại không lặp sự kiện của cặp; Topic không sinh thông báo. Chưa tự chốt bắt đầu follow DEACTIVATED ngoài nguồn (GAP002). | FR-M07-01.01, FR-M07-01.02, FR-M07-01.03, FR-M07-01.04, FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, FR-M07-01.11, FR-M07-01.12, FR-M07-01.13, BR-M07-15, BR-M07-25, FR-M01-12.08, FR-M05-07.06, FR-M05-08.06 |
| RULE-M07-004 | Mute Chat, popup và chỉ báo | Popup cần thành viên+đang mở ứng dụng+không xem đúng cuộc+không mute riêng+không global mute. Global chặn mọi cuộc không ngoại lệ; bỏ global giữ per mute; mute không đổi số cuộc unread. Rời/kick nhóm chat reset per mute khi vào lại, global vẫn chi phối. Mark-all chuông không đọc Chat. ACT-003 có quyền cá nhân như User, không xem thông báo hay mốc tin của người khác. | FR-M07-07.02, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.01, FR-M07-09.02, FR-M07-09.03, FR-M07-09.04, FR-M07-09.05, FR-M07-09.06, FR-M07-09.07, FR-M07-09.08, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-07.10 |
| RULE-M07-005 | Mute theo bài | Công tắc mọi bài cho người đăng nhập, không đòi từng tương tác/tác giả. Theo cặp người–bài, chặn4 nhóm: bình luận mới/trả lời/upvote bài/upvote bình luận mình trong bài. Nhắc tên và xử lý khác vẫn theo điều kiện quyền/recipient. Bật lại nhận từ thời điểm đó; không ảnh hưởng người khác hay xóa thông báo cũ, không tự thêm replay sự kiện đã mute. | FR-M07-08.01, FR-M07-08.02, FR-M07-08.03, FR-M07-08.04, FR-M07-08.05, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, BR-M07-06, BR-M07-07 |

## 10. Nghiệm thu dự kiến khi code

Chưa chạy runtime; test PostgreSQL thật cho transaction/unique/locks, browser cho focus/epoch/SSE, fake SMTP kiểm số lần thử mà không gửi email thật.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | D-CHAT3cuộc/8tin | badge3, không8 |
| IMP-02 | Mute per/global | Popup bị chặn, badge3 không0 |
| IMP-03 | ChatOFF | Count/icon giữ; inbox command owner gate |
| IMP-04 | Former member cutoff | Tin trước rời có thể unread, tin sau rời không count/popup |
| IMP-05 | One conversation5messages | badge1 |
| IMP-06 | Two tabs/one reading conversation | Chỉ tab đang đọc suppress popup, tab khác độc lập |
| IMP-07 | SSE gaps/duplicate frame | API catchup count, bounded dedup; no popup replay |
| IMP-08 | Read-all bell | Không thay Chat badge/read marker |
| IMP-09 | Owner query/permission failure | Không private preview/fake count0, typed error |
| IMP-10 | Burst muted messages | Coalesced badge fetch nhờ chat.* dù no notification.chat |

## 11. Quyết định, dependency và source GAP

Owner Chat phải cung cấp current/previous membership cutoff và invalidations không bị mute; source NOTE04 chưa chốt đồng bộ multi-device tức thì nhưng không chặn count/popup theo actual owner data. Preview64 và bounded session dedup là technical choices, không thêm inbox/Chat implementation vào Notification. Không có source GAP độc lập chặn luồng này.

Không tự sửa/duyệt nguồn hoặc cho rằng technical proposal đã đóng GAP. Codegen phải dùng cùng owner contract, các phụ thuộc TV2 là interface bàn giao, chưa xác nhận đã implement.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Đã audit 37 liên kết, hash nguồn và đối chiếu called methods với class declarations: không phát hiện lỗi. Đây là kiểm định tài liệu, không Java compiler/DB/browser runtime. User review pending. Tích hoàn tất bước tài liệu/tự review kỹ thuật, chưa nghiệm thu code.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M07.md` | a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9 |
| `docs/specs/scenarios/M07/SC-M07.md` | eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203 |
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
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java` | bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137 |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java` | 9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java` | 09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java` | 168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8 |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java` | d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96 |
| `docs/specs/fr/FR-M16.md` | c8ef96e52479806637b0eac334bbe57fa9fe4f73bdacc73913467960050f0671 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java` | 68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9 |
| `source/backend/src/main/java/vn/ishare/common/dto/sse/SseMessage.java` | 8ef8f82eb04c6c443c52474b3720fe3df937d2a12c975a0c0ec32f9c1169512d |
