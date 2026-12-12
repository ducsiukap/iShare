<!-- [Vietnamese Doc] Báo cáo đầu-cuối (luồng chuẩn) cho biến thể M16_send-message: mở hộp thư → chọn cuộc trò chuyện → gửi tin nhắn; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.16. M16 — Gửi tin nhắn (`M16_send-message`) — bản đầu-cuối

- **Tác nhân:** `ACT-012`, thành viên hiện tại (`ACTIVE`) của một cuộc trò chuyện 1-1 hoặc nhóm chat.
- **Phạm vi bản này:** Toàn bộ hành trình **luồng chuẩn (happy path)** của người dùng, gồm ba giai đoạn liền nhau:
  1. **S1 — Mở hộp thư** `/messages` (`SCR-M16-01`, `SC-M16-002`): tải danh sách cuộc trò chuyện.
  2. **S2 — Mở cuộc trò chuyện** `/messages/:id` (`SCR-M16-02`, `SC-M16-003`): tải thông tin đầu cuộc và 20 tin mới nhất, bắt đầu nghe SSE, rồi **ghi mốc đã đọc** tới tin mới nhất (`FR-M16-07.01`, `UC-M16-006`).
  3. **S3 — Gửi tin nhắn** (`SC-M16-004`, `UC-M16-004`, `FR-M16-05`): lưu tin, cập nhật mốc đã đọc của người gửi, đẩy SSE sau commit.
- **Những gì không vẽ ở đây:** cổng bảo mật dùng chung (`RequestGateFilter`, `AccountGate`), công tắc `CHAT_ENABLED`, làm mới token, các nhánh lỗi và ngoại lệ, phân trang tải thêm, và các trường hợp ghi mốc đọc khác ngoài lúc mở cuộc (cuộn về cuối, cửa sổ ẩn rồi hiện lại — `FR-M16-07.02–07.04`). Các phần này đã đặc tả trong [`M16_common/detail.md`](../M16_common/detail.md) và [`detail.md`](detail.md).
- **Quan hệ với [`report.md`](report.md):** `report.md` chỉ trình bày S3. Bản này gộp thêm S1 và S2 để đọc liền mạch; nội dung S3 giữ nguyên như `report.md`.
- **Tên lớp và hàm giữ đúng theo output Gemini** ([`report.md`](report.md), [`M16_common/detail.md`](../M16_common/detail.md)). Những phần dưới đây là **bổ sung**, không có trong output Gemini:
  - Lớp `MessagesPage` (trang `/messages`); các interface `ConversationService`, `MessageService`, `ChatWorkflowService` trên sơ đồ lớp.
  - Bước S2 đọc đầu cuộc `GET /conversations/{id}` trên sơ đồ server, với `ConversationRepository.findById`, `ConversationMemberRepository.findDirectPartner` và `countActiveMembers` (hai tên sau là đề xuất).
  - Bước ghi mốc đã đọc khi mở cuộc (`FR-M16-07.01`): `ChatApi.markRead`, `ConversationPage.markConversationRead`, `MessageController.markRead` (thuộc tính `-chatRealtime`), `MessageService.markRead`, `MessageRepository.findByIdAndConversationId`, và sơ đồ server "S2 — Ghi mốc đã đọc". Output Gemini để bước này ngoài phạm vi.
  - Thuộc tính thêm: `ChatApi.-http`, `SharedApi.-authStore`, `SseProvider.-eventSource/-opened/-handlers`, `MessageServiceImpl.-clock`, các trường trạng thái của `MessagesPage`, `ConversationPage` và vài trường thực thể (`avatarUrl`, `memberCount`, quan hệ trên entity).

| Giai đoạn | Màn hình | Thao tác người dùng | Request | Lớp server xử lý |
|---|---|---|---|---|
| S1 | `SCR-M16-01` `/messages` | Bấm biểu tượng Tin nhắn | `GET /api/v1/conversations` | `ConversationController` → `ConversationServiceImpl.inbox` |
| S2 | `SCR-M16-02` `/messages/:id` | Chọn một cuộc trong hộp thư | `GET /api/v1/conversations/{id}` và `GET /api/v1/conversations/{id}/messages` (song song), sau đó `POST /api/v1/conversations/{id}/read` | `ConversationServiceImpl.getDetail`, `MessageServiceImpl.history`, `MessageServiceImpl.markRead` |
| S3 | `SCR-M16-02` | Nhập tin rồi bấm Gửi / `Enter` | `POST /api/v1/conversations/{id}/messages` | `ChatWorkflowController` → `ChatWorkflowServiceImpl` → `MessageServiceImpl.send` |

### 5.16.2. Biểu đồ lớp

Chỉ gồm các thành phần cốt lõi phục vụ luồng chuẩn của cả ba giai đoạn.

#### Phía client

- **Tầng giao diện (`View`):**
  - `MessagesPage` (`/messages`, `SCR-M16-01`): trang hộp thư, nạp danh sách cuộc trò chuyện.
  - `ConversationList`: cột hộp thư, hiển thị các dòng cuộc trò chuyện; bấm một dòng để mở cuộc.
  - `ConversationPage` (`/messages/:id`, `SCR-M16-02`): nạp thông tin đầu cuộc và lịch sử tin, giữ bản nháp, gửi tin và nhận sự kiện SSE.
  - `MessageListView`: hiển thị bong bóng tin (cũ → mới), trạng thái đọc ở tin mới nhất.
  - `MessageComposer`: ô soạn văn bản/emoji, kiểm `1..1.000` từ, khóa nút gửi khi `busy`.
- **Tầng gọi API (`API`):**
  - `ChatApi`: `getInbox`, `getConversation`, `getMessages`, `sendMessage`.
  - `SharedApi`: `apiFetch` gửi HTTP, gắn xác thực, giải mã JSON.
  - `SseProvider`: `useSseEvent` nhận `chat.message`, `chat.read`.
- **Tầng thực thể (`Entities`):** `ConversationSummary` (một dòng hộp thư), `ConversationDetail` (thông tin đầu cuộc), `MessageView` (một tin nhắn).

```mermaid
classDiagram
    direction TB

    namespace View {
        class MessagesPage {
            -items: ConversationSummary[]
            -nextCursor: string | null
            -isPending: boolean
            +loadInbox() void
            +loadMoreInbox() void
        }

        class ConversationList {
            +items: ConversationSummary[]
            +activeId: number | null
            +onSelect(id: number) void
        }

        class ConversationPage {
            -conversationId: number
            -conversation: ConversationDetail
            -messages: MessageView[]
            -draftText: string
            -busy: boolean
            -isAtBottom: boolean
            +loadConversation(id: number) void
            +markConversationRead(lastMessageId: number) void
            +handleSendMessage(text: string) void
            +onSseChatMessage(event: MessageView) void
            +onSseChatRead(event: ChatReadEvent) void
        }

        class MessageListView {
            +messages: MessageView[]
            +currentUserId: number
            +onLoadOlder() void
        }

        class MessageComposer {
            +value: string
            +maxWords: number
            +wordCount: number
            +busy: boolean
            +onChange(value: string) void
            +onSubmit(text: string) void
        }
    }

    namespace API {
        class ChatApi {
            -http: SharedApi
            +getInbox(cursor?: string) Promise~ConversationSummary[]~
            +getConversation(id: number) Promise~ConversationDetail~
            +getMessages(id: number, cursor?: string) Promise~MessageView[]~
            +markRead(conversationId: number, lastMessageId: number) Promise~void~
            +sendMessage(conversationId: number, content: string) Promise~MessageView~
        }

        class SharedApi {
            +API_BASE: string
            -authStore: AuthStore
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }

        class SseProvider {
            -eventSource: EventSource
            -opened: boolean
            -handlers: Map~string, SseHandler~
            +useSseEvent~T~(name: string, handler: SseHandler~T~) void
        }
    }

    namespace Entities {
        class ConversationSummary {
            +id: number
            +type: ConversationType
            +name: string
            +avatarUrl: string | null
            +lastMessage: string | null
            +lastMessageAt: string | null
            +unread: boolean
            +muted: boolean
        }

        class ConversationDetail {
            +id: number
            +type: ConversationType
            +name: string
            +memberCount: number | null
            +memberStatus: ConversationMemberStatus
            +partnerStatus: AccountStatus | null
            +readOnly: boolean
        }

        class MessageView {
            +id: number
            +conversationId: number
            +senderId: number
            +senderDisplayName: string
            +senderAvatarUrl: string | null
            +senderState: SenderState
            +content: string | null
            +sentAt: string
            +recalled: boolean
            +receipt: ReceiptView | null
        }
    }

    MessagesPage *-- ConversationList : hiển thị hộp thư
    MessagesPage ..> ChatApi : tải hộp thư
    ConversationList ..> ConversationPage : điều hướng tới cuộc đã chọn
    ConversationPage *-- ConversationList : cột hộp thư
    ConversationPage *-- MessageListView : hiển thị luồng tin
    ConversationPage *-- MessageComposer : soạn và gửi tin
    ConversationPage ..> ChatApi : đọc cuộc, lịch sử và gửi tin
    ConversationPage ..> SseProvider : nhận sự kiện thời gian thực
    ChatApi --> SharedApi : gửi HTTP qua apiFetch
    ConversationList o-- ConversationSummary
    ConversationPage --> ConversationDetail
    MessageListView o-- MessageView
```

[![Biểu đồ lớp phía client — M16 gửi tin nhắn (đầu-cuối)](diagrams/M16-send-full-client-classes.svg)](diagrams/M16-send-full-client-classes.svg)

#### Phía server

- **Tầng giao tiếp API (`Controller`):**
  - `ConversationController` (`chat`): `GET /conversations` (S1) và `GET /conversations/{id}` (S2).
  - `MessageController` (`chat`): `GET /conversations/{id}/messages` và `POST /conversations/{id}/read` (S2); sau khi `markRead` commit thì đẩy `chat.read` qua `ChatRealtime`.
  - `ChatWorkflowController` (`workflow`): `POST /conversations/{id}/messages` (S3).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ConversationServiceImpl`: `inbox` đọc hộp thư, `getDetail` đọc thông tin đầu cuộc (chỉ đọc).
  - `MessageServiceImpl`: `history` đọc 20 tin mới nhất (chỉ đọc); `markRead` đưa mốc đã đọc của người xem tới tin mới nhất, không bao giờ lùi; `send` ghi tin và cập nhật mốc đọc trong một giao dịch.
  - `ChatWorkflowServiceImpl`: không mở giao dịch; gọi `MessageService.send`, sau commit mới đẩy SSE qua `ChatRealtime` và thông báo chat qua `NotificationService` (kèm `MuteService`, `ChatQueryService`).
  - `SseService`: gửi sự kiện tới các kết nối SSE đang mở.
- **Tầng truy xuất dữ liệu (`Repository`):** `ConversationRepository`, `ConversationMemberRepository`, `MessageRepository`.
- **Tầng thực thể (`Entities`):** `Conversation`, `ConversationMember`, `Message`, cùng `User`, `Profile` chỉ đọc.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class ConversationController {
            -conversationService: ConversationService
            +getInbox(cursor: String) ResponseEntity~CursorPage~
            +getConversation(id: long) ResponseEntity~ConversationDetailView~
        }

        class MessageController {
            -messageService: MessageService
            -chatRealtime: ChatRealtime
            +getMessages(id: long, cursor: String) ResponseEntity~CursorPage~
            +markRead(id: long, request: MarkReadRequest) ResponseEntity~Void~
        }

        class ChatWorkflowController {
            -chatWorkflowService: ChatWorkflowService
            +sendMessage(conversationId: long, request: SendMessageRequest) ResponseEntity~MessageResponse~
        }
    }

    namespace Service {
        class ConversationService {
            <<interface>>
            +inbox(userId: long, cursor: String) CursorPage~ConversationView~
            +getDetail(viewerId: long, conversationId: long) ConversationDetailView
        }

        class ConversationServiceImpl {
            -conversationRepository: ConversationRepository
            -memberRepository: ConversationMemberRepository
            +inbox(userId: long, cursor: String) CursorPage~ConversationView~
            +getDetail(viewerId: long, conversationId: long) ConversationDetailView
        }

        class MessageService {
            <<interface>>
            +history(viewerId: long, conversationId: long, cursor: String) CursorPage~MessageView~
            +markRead(viewerId: long, conversationId: long, lastMessageId: long) ReadMarkResult
            +send(senderId: long, conversationId: long, content: String) SendMessageResult
        }

        class MessageServiceImpl {
            -memberRepository: ConversationMemberRepository
            -messageRepository: MessageRepository
            -clock: Clock
            +history(viewerId: long, conversationId: long, cursor: String) CursorPage~MessageView~
            +markRead(viewerId: long, conversationId: long, lastMessageId: long) ReadMarkResult
            +send(senderId: long, conversationId: long, content: String) SendMessageResult
        }

        class ChatWorkflowService {
            <<interface>>
            +sendMessage(senderId: long, conversationId: long, content: String) MessageView
        }

        class ChatWorkflowServiceImpl {
            -messageService: MessageService
            -chatRealtime: ChatRealtime
            -chatQueryService: ChatQueryService
            -muteService: MuteService
            -notificationService: NotificationService
            +sendMessage(senderId: long, conversationId: long, content: String) MessageView
            -deliverAfterCommit(result: SendMessageResult) void
        }

        class ChatRealtime {
            -sseService: SseService
            +pushMessage(recipientIds: List~Long~, msg: MessageView) void
            +pushRead(recipientIds: List~Long~, event: ChatReadEvent) void
        }

        class MuteService {
            <<interface>>
            +isChatMuted(userId: long, conversationId: long) boolean
        }

        class ChatQueryService {
            <<interface>>
            +unreadConversationCount(userId: long) long
        }

        class NotificationService {
            <<interface>>
            +pushChatNotification(recipientId: long, payload: ChatNotificationEvent) void
        }

        class SseService {
            <<interface>>
            +send(userId: long, msg: SseMessage) void
            +sendToAll(userIds: Iterable~Long~, msg: SseMessage) void
        }
    }

    namespace Repository {
        class ConversationRepository {
            <<interface>>
            +findById(id: long) Optional~Conversation~
        }

        class ConversationMemberRepository {
            <<interface>>
            +findInboxPage(userId: long, cursor: CursorPos, limit: int) List~InboxRow~
            +findByConversationIdAndUserId(convId: long, userId: long) Optional~ConversationMember~
            +findDirectPartner(convId: long, viewerId: long) Optional~PartnerRow~
            +countActiveMembers(convId: long) long
            +findByConversationIdAndUserIdForUpdate(convId: long, userId: long) Optional~ConversationMember~
            +findDirectPartnerStatus(convId: long, senderId: long) Optional~AccountStatus~
            +findActiveRecipients(convId: long) List~ActiveRecipientRow~
        }

        class MessageRepository {
            <<interface>>
            +findHistoryPage(convId: long, cutoff: Instant, cursor: CursorPos, limit: int) List~MessageRow~
            +findByIdAndConversationId(id: long, convId: long) Optional~Message~
            +countRecentBySenderInConversation(convId: long, senderId: long, windowStart: Instant) long
            +save(entity: Message) Message
        }
    }

    namespace Entities {
        class Conversation {
            -id: Long
            -type: ConversationType
            -name: String
            -members: List~ConversationMember~
            +isDirect() boolean
        }

        class ConversationMember {
            -id: Long
            -conversation: Conversation
            -userId: Long
            -role: ChatRole
            -status: ConversationMemberStatus
            -leftAt: Instant
            -lastReadMessage: Message
            +isActive() boolean
            +advanceLastRead(message: Message) void
        }

        class Message {
            -id: Long
            -conversation: Conversation
            -senderId: Long
            -content: String
            -sentAt: Instant
            -recalled: boolean
            +create(conv: Conversation, senderId: long, content: String, sentAt: Instant) Message
        }

        class User {
            -id: Long
            -username: String
            -displayName: String
            -status: AccountStatus
            -role: UserRole
        }

        class Profile {
            -id: Long
            -userId: Long
            -avatar: String
        }
    }

    ConversationController --> ConversationService : S1, S2 chi tiết cuộc
    MessageController --> MessageService : S2 lịch sử và ghi mốc đọc
    MessageController --> ChatRealtime : chat.read sau commit
    ChatWorkflowController --> ChatWorkflowService : S3 gửi tin
    ConversationService <|.. ConversationServiceImpl
    MessageService <|.. MessageServiceImpl
    ChatWorkflowService <|.. ChatWorkflowServiceImpl
    ChatWorkflowServiceImpl --> MessageService : ghi tin trong giao dịch
    ChatWorkflowServiceImpl --> ChatRealtime : chat.message, chat.read
    ChatWorkflowServiceImpl --> MuteService : kiểm tắt thông báo
    ChatWorkflowServiceImpl --> ChatQueryService : đếm cuộc chưa đọc
    ChatWorkflowServiceImpl --> NotificationService : notification.chat
    ChatRealtime --> SseService
    NotificationService --> SseService
    ConversationServiceImpl --> ConversationRepository
    ConversationServiceImpl --> ConversationMemberRepository
    MessageServiceImpl --> ConversationMemberRepository
    MessageServiceImpl --> MessageRepository
    MessageServiceImpl ..> Message : create
    MessageServiceImpl ..> ConversationMember : advanceLastRead
    ConversationRepository ..> Conversation
    ConversationMemberRepository ..> ConversationMember
    ConversationMemberRepository ..> User : tên, trạng thái
    ConversationMemberRepository ..> Profile : ảnh đại diện
    MessageRepository ..> Message
    Conversation "1" o-- "1..*" ConversationMember : R-M16-02
    Conversation "1" o-- "0..*" Message : R-M16-03
    Message "0..1" <-- "0..*" ConversationMember : R-M16-05
```

[![Biểu đồ lớp phía server — M16 gửi tin nhắn (đầu-cuối)](diagrams/M16-send-full-server-classes.svg)](diagrams/M16-send-full-server-classes.svg)

> `findDirectPartner` và `countActiveMembers` là tên phương thức đề xuất cho bước đọc đối phương 1-1 / đếm thành viên nhóm mà [`M16_common/detail.md` §2.3](../M16_common/detail.md) mô tả nhưng chưa đặt tên.

### 5.16.3. Biểu đồ tuần tự

#### Phía client (S1 → S2 → S3)

```mermaid
sequenceDiagram
    autonumber
    actor U as Thành viên
    participant MP as MessagesPage
    participant CL as ConversationList
    participant CP as ConversationPage
    participant ML as MessageListView
    participant MC as MessageComposer
    participant A as ChatApi
    participant H as SharedApi
    participant Sse as SseProvider
    participant S as Server

    Note over U,S: S1 — Mở hộp thư /messages
    U->>MP: Bấm biểu tượng Tin nhắn
    MP->>A: getInbox()
    A->>H: apiFetch('/conversations', GET)
    H->>S: GET /api/v1/conversations
    S-->>H: 200 CursorPage~ConversationSummary~
    H-->>A: ConversationSummary[]
    A-->>CL: Danh sách cuộc trò chuyện
    CL-->>U: Hiển thị các dòng hộp thư

    Note over U,S: S2 — Mở cuộc trò chuyện /messages/:id
    U->>CL: Chọn một cuộc trò chuyện
    CL->>CP: navigate('/messages/' + id)
    par Thông tin đầu cuộc
        CP->>A: getConversation(id)
        A->>H: apiFetch('/conversations/' + id, GET)
        H->>S: GET /api/v1/conversations/{id}
        S-->>H: 200 ConversationDetail
    and Lịch sử tin nhắn
        CP->>A: getMessages(id)
        A->>H: apiFetch('/conversations/' + id + '/messages', GET)
        H->>S: GET /api/v1/conversations/{id}/messages
        S-->>H: 200 CursorPage~MessageView~
    end
    H-->>A: ConversationDetail + MessageView[]
    A-->>CP: Dữ liệu cuộc + 20 tin mới nhất
    CP->>ML: Hiển thị lịch sử (cũ → mới)
    CP->>MC: Hiện ô soạn (readOnly = false)
    CP->>Sse: useSseEvent('chat.message', 'chat.read')
    opt Thành viên ACTIVE, cuộc có tin và cửa sổ đang hiển thị
        CP->>A: markRead(id, latestMessageId)
        A->>H: apiFetch('/conversations/' + id + '/read', POST, { lastMessageId })
        H->>S: POST /api/v1/conversations/{id}/read
        S-->>H: 204 No Content
        H-->>A: void
        A-->>CP: onSuccess
        CP->>CL: Bỏ dấu chưa đọc của cuộc, giảm số cuộc chưa đọc
    end
    Note over S: Sau commit đẩy chat.read, thành viên khác thấy avatar "Đã xem"

    Note over U,S: S3 — Gửi tin nhắn
    U->>MC: Nhập văn bản / emoji, bấm Gửi
    MC->>MC: Kiểm tra hợp lệ (1..1.000 từ)
    MC->>CP: onSubmit(draftText)
    CP->>CP: busy = true
    CP->>A: sendMessage(id, draftText)
    A->>H: apiFetch('/conversations/' + id + '/messages', POST, { content })
    H->>S: POST /api/v1/conversations/{id}/messages
    S-->>H: 201 Created MessageResponse(#46)
    H-->>A: MessageView
    A-->>CP: onSuccess(MessageView)
    CP->>MC: draftText = "", busy = false
    CP->>ML: Chèn tin #46 "Đã gửi", cuộn xuống cuối
    CP->>CL: Đưa cuộc lên đầu hộp thư
    S-->>Sse: SSE chat.message + chat.read (sau commit)
    Sse-->>CP: Đồng bộ tin mới trên tab / thành viên khác
    Note over CP,S: Thành viên nhận đang ở cuối khung tin thì gọi markRead(id, #46) như bước 24–29
```

[![Biểu đồ tuần tự phía client S1 → S3 — M16 gửi tin nhắn](diagrams/M16-send-full-client-sequence.svg)](diagrams/M16-send-full-client-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

*S1 — Mở hộp thư*

1. **Mở hộp thư:** Thành viên bấm biểu tượng Tin nhắn trên thanh đầu trang, ứng dụng chuyển tới `/messages` và hiển thị `MessagesPage`.
2. **Yêu cầu danh sách cuộc trò chuyện:** `MessagesPage` gọi `ChatApi.getInbox()` để lấy trang đầu (tối đa 20 cuộc mới nhất).
3. **Ủy thác lớp HTTP dùng chung:** `ChatApi` gọi `SharedApi.apiFetch('/conversations', GET)`.
4. **Gửi request:** `SharedApi` gắn header xác thực và gửi `GET /api/v1/conversations`.
5. **Nhận hộp thư:** `Server` trả `200 OK` kèm `CursorPage<ConversationSummary>`.
6. **Giải mã dữ liệu:** `SharedApi` chuyển JSON thành mảng `ConversationSummary` trả cho `ChatApi`.
7. **Cấp dữ liệu cho cột hộp thư:** `ChatApi` đưa danh sách tới `ConversationList`.
8. **Hiển thị:** `ConversationList` vẽ từng dòng gồm tên, avatar, tin cuối, thời điểm và dấu chưa đọc.

*S2 — Mở cuộc trò chuyện*

9. **Chọn cuộc:** Thành viên bấm một dòng trong `ConversationList`.
10. **Điều hướng:** `ConversationList` gọi `navigate('/messages/' + id)`, ứng dụng hiển thị `ConversationPage` với tham số `:id`.
11. **Yêu cầu thông tin đầu cuộc:** `ConversationPage` gọi `ChatApi.getConversation(id)`; song song với bước 15.
12. **Ủy thác HTTP:** `ChatApi` gọi `SharedApi.apiFetch('/conversations/' + id, GET)`.
13. **Gửi request:** `SharedApi` gửi `GET /api/v1/conversations/{id}`.
14. **Nhận thông tin đầu cuộc:** `Server` trả `200 OK` kèm `ConversationDetail` (tên cuộc, loại, `memberStatus = ACTIVE`, `readOnly = false`).
15. **Yêu cầu lịch sử tin:** Đồng thời, `ConversationPage` gọi `ChatApi.getMessages(id)`.
16. **Ủy thác HTTP:** `ChatApi` gọi `SharedApi.apiFetch('/conversations/' + id + '/messages', GET)`.
17. **Gửi request:** `SharedApi` gửi `GET /api/v1/conversations/{id}/messages`.
18. **Nhận lịch sử:** `Server` trả `200 OK` kèm `CursorPage<MessageView>` gồm 20 tin mới nhất, tin mới nhất có `receipt`.
19. **Giải mã dữ liệu:** `SharedApi` trả `ConversationDetail` và mảng `MessageView` cho `ChatApi`.
20. **Cấp dữ liệu cho trang:** `ChatApi` trả cả hai cho `ConversationPage`.
21. **Hiển thị lịch sử:** `ConversationPage` đưa tin vào `MessageListView`, hiển thị theo thứ tự cũ → mới kèm trạng thái đọc ở tin cuối.
22. **Mở ô soạn:** Vì `readOnly = false`, `ConversationPage` hiển thị `MessageComposer` để thành viên nhập tin.
23. **Đăng ký nhận sự kiện:** `ConversationPage` đăng ký `useSseEvent` cho `chat.message` và `chat.read` qua `SseProvider`.
24. *(Thành viên `ACTIVE`, cuộc có tin, cửa sổ đang hiển thị)* **Ghi mốc đã đọc:** Vì khung tin mở ở cuối, `ConversationPage` gọi `ChatApi.markRead(id, latestMessageId)` với `latestMessageId` là `id` của tin mới nhất vừa tải (`FR-M16-07.01`).
25. **Ủy thác HTTP:** `ChatApi` gọi `SharedApi.apiFetch('/conversations/' + id + '/read', POST, { lastMessageId })`.
26. **Gửi request:** `SharedApi` gửi `POST /api/v1/conversations/{id}/read`.
27. **Nhận kết quả:** `Server` đưa mốc đã đọc tiến tới tin đó (không lùi mốc), commit và trả `204 No Content`.
28. **Trả kết quả:** `SharedApi` trả `void` cho `ChatApi`.
29. **Báo thành công:** `ChatApi` gọi `onSuccess` trên `ConversationPage`.
30. **Cập nhật hộp thư:** `ConversationPage` bỏ dấu chưa đọc của cuộc này trong `ConversationList` và làm mới số cuộc chưa đọc trên biểu tượng Tin nhắn. Sau commit, máy chủ đẩy `chat.read` để các thành viên khác đang mở cuộc thấy avatar của người này dưới tin mới nhất (`FR-M16-07.06`, `07.09`).

*S3 — Gửi tin nhắn*

24. **Nhập và gửi:** Thành viên gõ văn bản/emoji vào `MessageComposer` rồi bấm Gửi hoặc nhấn `Enter`.
25. **Kiểm tra tại chỗ:** `MessageComposer` xác nhận nội dung không rỗng, trong `1..1.000` từ và chỉ là văn bản.
26. **Chuyển nháp lên trang:** `MessageComposer` gọi `onSubmit(draftText)` trên `ConversationPage`.
27. **Khóa gửi lặp:** `ConversationPage` giữ `draftText` và bật `busy = true`.
28. **Gọi hàm gửi tin:** `ConversationPage` gọi `ChatApi.sendMessage(id, draftText)`.
29. **Ủy thác HTTP:** `ChatApi` gọi `SharedApi.apiFetch` với `POST` và body `{ content }`.
30. **Gửi request:** `SharedApi` gửi `POST /api/v1/conversations/{id}/messages`.
31. **Nhận kết quả:** `Server` lưu tin `#46`, commit và trả `201 Created` kèm `MessageResponse` (`receipt.status = SENT`).
32. **Giải mã dữ liệu:** `SharedApi` chuyển JSON thành `MessageView` trả cho `ChatApi`.
33. **Báo thành công:** `ChatApi` gọi `onSuccess(MessageView)` trên `ConversationPage`.
34. **Mở khóa ô soạn:** `ConversationPage` xóa `draftText` và tắt `busy`.
35. **Hiển thị tin vừa gửi:** `ConversationPage` chèn tin `#46` vào `MessageListView` (khử trùng theo `id`), hiện "Đã gửi" và cuộn xuống cuối.
36. **Cập nhật hộp thư:** `ConversationPage` đưa cuộc lên đầu `ConversationList` với trích đoạn mới.
37. **Nhận SSE sau commit:** `Server` đẩy `chat.message` và `chat.read` tới `SseProvider` của các tab và thành viên `ACTIVE` khác.
38. **Đồng bộ thời gian thực:** `SseProvider` chuyển sự kiện tới `ConversationPage` của các tab/thành viên đó để hiển thị tin mới.

#### Phía server

##### 1. S1 — Tải hộp thư (`GET /api/v1/conversations`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant Ctrl as ConversationController
    participant Svc as ConversationServiceImpl
    participant MemberRepo as ConversationMemberRepository

    HTTP->>Ctrl: GET /api/v1/conversations
    Ctrl->>Svc: inbox(userId, cursor = null)
    Note over Svc: @Transactional(readOnly = true)
    Svc->>MemberRepo: findInboxPage(userId, null, 21)
    MemberRepo-->>Svc: List~InboxRow~ (cuộc + tin cuối + đối phương)
    Svc-->>Ctrl: CursorPage~ConversationView~
    Ctrl-->>HTTP: 200 OK CursorPage~ConversationSummary~
```

[![Biểu đồ tuần tự phía server S1 — tải hộp thư](diagrams/M16-send-full-server-inbox-sequence.svg)](diagrams/M16-send-full-server-inbox-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận request:** `Client` gửi `GET /api/v1/conversations` tới `ConversationController`.
2. **Gọi tầng nghiệp vụ:** `ConversationController` lấy `userId` từ phiên và gọi `ConversationServiceImpl.inbox(userId, null)` trong giao dịch chỉ đọc.
3. **Truy vấn trang hộp thư:** `ConversationServiceImpl` gọi `ConversationMemberRepository.findInboxPage(userId, null, 21)`, lấy dư 1 dòng để biết còn trang sau; bỏ cuộc 1-1 chưa có tin, sắp giảm dần theo thời điểm tin cuối.
4. **Nhận dữ liệu:** Repository trả các dòng `InboxRow` gồm cuộc trò chuyện, tin cuối và tên/avatar đối phương (1-1) hoặc tên nhóm.
5. **Đóng gói:** `ConversationServiceImpl` lấy 20 dòng đầu, tính `nextCursor`, dựng `CursorPage<ConversationView>`.
6. **Phản hồi:** `ConversationController` trả `200 OK` về `Client`.

##### 2. S2 — Mở cuộc trò chuyện (`GET /api/v1/conversations/{id}` và `GET /api/v1/conversations/{id}/messages`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant ConvCtrl as ConversationController
    participant MsgCtrl as MessageController
    participant ConvSvc as ConversationServiceImpl
    participant MsgSvc as MessageServiceImpl
    participant ConvRepo as ConversationRepository
    participant MemberRepo as ConversationMemberRepository
    participant MsgRepo as MessageRepository

    Note over HTTP,MsgRepo: Thông tin đầu cuộc
    HTTP->>ConvCtrl: GET /api/v1/conversations/{id}
    ConvCtrl->>ConvSvc: getDetail(viewerId, id)
    ConvSvc->>MemberRepo: findByConversationIdAndUserId(id, viewerId)
    MemberRepo-->>ConvSvc: ConversationMember(ACTIVE)
    ConvSvc->>ConvRepo: findById(id)
    ConvRepo-->>ConvSvc: Conversation
    alt Cuộc 1-1 (DIRECT)
        ConvSvc->>MemberRepo: findDirectPartner(id, viewerId)
        MemberRepo-->>ConvSvc: PartnerRow (displayName, username, avatar, status)
    else Nhóm chat (GROUP)
        ConvSvc->>MemberRepo: countActiveMembers(id)
        MemberRepo-->>ConvSvc: số thành viên
    end
    ConvSvc-->>ConvCtrl: ConversationDetailView(readOnly = false)
    ConvCtrl-->>HTTP: 200 OK ConversationDetail

    Note over HTTP,MsgRepo: Lịch sử 20 tin mới nhất
    HTTP->>MsgCtrl: GET /api/v1/conversations/{id}/messages
    MsgCtrl->>MsgSvc: history(viewerId, id, cursor = null)
    MsgSvc->>MemberRepo: findByConversationIdAndUserId(id, viewerId)
    MemberRepo-->>MsgSvc: ConversationMember(ACTIVE)
    MsgSvc->>MsgRepo: findHistoryPage(id, cutoff = null, null, 21)
    MsgRepo-->>MsgSvc: List~MessageRow~ (kèm tên, avatar người gửi)
    MsgSvc-->>MsgCtrl: CursorPage~MessageView~ (receipt ở tin mới nhất)
    MsgCtrl-->>HTTP: 200 OK CursorPage~MessageView~
```

[![Biểu đồ tuần tự phía server S2 — mở cuộc trò chuyện](diagrams/M16-send-full-server-open-sequence.svg)](diagrams/M16-send-full-server-open-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận request đầu cuộc:** `Client` gửi `GET /api/v1/conversations/{id}` tới `ConversationController`.
2. **Gọi tầng nghiệp vụ:** `ConversationController` gọi `ConversationServiceImpl.getDetail(viewerId, id)` trong giao dịch chỉ đọc.
3. **Kiểm tư cách thành viên:** `ConversationServiceImpl` gọi `ConversationMemberRepository.findByConversationIdAndUserId(id, viewerId)`.
4. **Nhận bản ghi thành viên:** Repository trả `ConversationMember` trạng thái `ACTIVE`.
5. **Đọc cuộc trò chuyện:** `ConversationServiceImpl` gọi `ConversationRepository.findById(id)`.
6. **Nhận cuộc trò chuyện:** Repository trả `Conversation` (loại, tên nhóm).
7. *(Cuộc 1-1)* **Đọc đối phương:** `ConversationServiceImpl` gọi `findDirectPartner(id, viewerId)` để lấy tên hiển thị, `@username`, avatar và trạng thái tài khoản đối phương.
8. *(Cuộc 1-1)* Repository trả `PartnerRow`.
9. *(Nhóm chat)* **Đếm thành viên:** `ConversationServiceImpl` gọi `countActiveMembers(id)`.
10. *(Nhóm chat)* Repository trả số thành viên `ACTIVE`.
11. **Đóng gói:** `ConversationServiceImpl` dựng `ConversationDetailView` với `memberStatus = ACTIVE`, `readOnly = false`.
12. **Phản hồi:** `ConversationController` trả `200 OK` về `Client`.
13. **Tiếp nhận request lịch sử:** `Client` gửi (song song) `GET /api/v1/conversations/{id}/messages` tới `MessageController`.
14. **Gọi tầng nghiệp vụ:** `MessageController` gọi `MessageServiceImpl.history(viewerId, id, null)` trong giao dịch chỉ đọc.
15. **Kiểm tư cách thành viên:** `MessageServiceImpl` gọi `findByConversationIdAndUserId(id, viewerId)`.
16. **Nhận bản ghi thành viên:** Repository trả `ConversationMember(ACTIVE)`; vì đang `ACTIVE` nên không có mốc cắt (`cutoff = null`).
17. **Truy vấn trang tin:** `MessageServiceImpl` gọi `MessageRepository.findHistoryPage(id, null, null, 21)` theo khóa `(sentAt, id)` giảm dần.
18. **Nhận dữ liệu:** Repository trả các dòng `MessageRow` kèm tên và avatar người gửi.
19. **Đóng gói:** `MessageServiceImpl` dựng `MessageView` cho 20 tin, gắn `receipt` vào tin mới nhất và tính `nextCursor`.
20. **Phản hồi:** `MessageController` trả `200 OK` về `Client`.

##### 3. S2 — Ghi mốc đã đọc khi mở cuộc (`POST /api/v1/conversations/{id}/read`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant MsgCtrl as MessageController
    participant MsgSvc as MessageServiceImpl
    participant MemberRepo as ConversationMemberRepository
    participant MsgRepo as MessageRepository
    participant MemberEnt as ConversationMember
    participant Realtime as ChatRealtime
    participant Sse as SseService

    HTTP->>MsgCtrl: POST /api/v1/conversations/{id}/read { lastMessageId }
    MsgCtrl->>MsgSvc: markRead(viewerId, id, lastMessageId)
    Note over MsgSvc: Mở @Transactional tại module chat
    MsgSvc->>MemberRepo: findByConversationIdAndUserIdForUpdate(id, viewerId)
    MemberRepo-->>MsgSvc: ConversationMember(ACTIVE)
    MsgSvc->>MsgRepo: findByIdAndConversationId(lastMessageId, id)
    MsgRepo-->>MsgSvc: Message
    MsgSvc->>MemberEnt: advanceLastRead(message)
    Note over MemberEnt: Chỉ tiến khi message.id lớn hơn mốc hiện tại, không lùi mốc
    MsgSvc->>MemberRepo: findActiveRecipients(id)
    MemberRepo-->>MsgSvc: activeRecipients
    Note over MsgSvc,MemberEnt: Flush UPDATE conversation_members và COMMIT
    MsgSvc-->>MsgCtrl: ReadMarkResult(advanced = true, lastReadMessageId, activeMemberIds)
    MsgCtrl->>Realtime: pushRead(activeMemberIds, ChatReadEvent(id, viewerId, lastReadMessageId))
    Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))
    Sse-->>Realtime: void
    MsgCtrl-->>HTTP: 204 No Content
```

[![Biểu đồ tuần tự phía server S2 — ghi mốc đã đọc khi mở cuộc](diagrams/M16-send-full-server-read-sequence.svg)](diagrams/M16-send-full-server-read-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận request:** `Client` gửi `POST /api/v1/conversations/{id}/read` kèm `{ lastMessageId }` (tin mới nhất vừa tải) tới `MessageController`.
2. **Gọi tầng nghiệp vụ:** `MessageController` gọi `MessageServiceImpl.markRead(viewerId, id, lastMessageId)`; proxy Spring `@Transactional` mở giao dịch ghi.
3. **Khóa dòng thành viên của người xem:** `MessageServiceImpl` gọi `findByConversationIdAndUserIdForUpdate(id, viewerId)` (`SELECT ... FOR UPDATE`) để hai tab cùng ghi mốc không làm mốc lùi.
4. **Nhận bản ghi thành viên:** Repository trả `ConversationMember` trạng thái `ACTIVE`.
5. **Xác nhận tin thuộc cuộc:** `MessageServiceImpl` gọi `MessageRepository.findByIdAndConversationId(lastMessageId, id)`.
6. **Nhận tin:** Repository trả `Message` tương ứng.
7. **Đưa mốc đã đọc tiến lên:** `MessageServiceImpl` gọi `ConversationMember.advanceLastRead(message)`. Phương thức chỉ đổi `last_read_message_id` khi tin mới hơn mốc hiện tại, nên mốc không bao giờ lùi (`FR-M16-07.05`, `BR-M16-13`).
8. **Đọc thành viên nhận SSE:** `MessageServiceImpl` gọi `findActiveRecipients(id)` để biết cần đẩy `chat.read` cho ai.
9. **Nhận danh sách:** Repository trả các thành viên `ACTIVE`.
10. **Commit và trả kết quả:** Khi thoát `markRead`, Hibernate flush `UPDATE conversation_members` và commit, rồi trả `ReadMarkResult` (mốc có tiến hay không, mốc mới, danh sách thành viên) về controller.
11. **Đẩy `chat.read` sau commit:** Vì mốc đã tiến, `MessageController` gọi `ChatRealtime.pushRead(activeMemberIds, ChatReadEvent(id, viewerId, lastReadMessageId))`. Nếu mốc không đổi thì bỏ qua bước 11–13.
12. **Gửi SSE:** `ChatRealtime` gọi `SseService.sendToAll(...)` tới mọi kết nối SSE đang mở của các thành viên `ACTIVE`.
13. `SseService` hoàn tất và trả `void`.
14. **Phản hồi:** `MessageController` trả `204 No Content` về `Client`.

> **Đề xuất thiết kế:** ARCH-001 §5.14 và §8.5 chỉ quy định `markRead` không lùi mốc và đẩy `chat.read` sau commit, chưa nói lớp nào đẩy. Bản này để `MessageController` gọi `ChatRealtime` sau khi `markRead` commit, vì cả hai lớp đều thuộc module `chat` và lệnh này không cần `notification` như lệnh gửi tin. Mã phản hồi `204 No Content` cũng là đề xuất.

##### 4. S3 — Lưu tin nhắn và cập nhật mốc đọc trong giao dịch (`POST /api/v1/conversations/{id}/messages`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant Ctrl as ChatWorkflowController
    participant Wf as ChatWorkflowServiceImpl
    participant MsgSvc as MessageServiceImpl
    participant MemberRepo as ConversationMemberRepository
    participant MsgEnt as Message
    participant MsgRepo as MessageRepository
    participant MemberEnt as ConversationMember

    HTTP->>Ctrl: POST /api/v1/conversations/{id}/messages { content }
    Ctrl->>Wf: sendMessage(senderId, conversationId, content)
    Wf->>MsgSvc: send(senderId, conversationId, content)
    Note over MsgSvc: Mở @Transactional tại module chat
    MsgSvc->>MemberRepo: findByConversationIdAndUserIdForUpdate(conversationId, senderId)
    MemberRepo-->>MsgSvc: ConversationMember(ACTIVE) + Conversation
    opt Cuộc trò chuyện 1-1 (Conversation.type == DIRECT)
        MsgSvc->>MemberRepo: findDirectPartnerStatus(conversationId, senderId)
        MemberRepo-->>MsgSvc: partnerStatus (khác DELETED)
    end
    MsgSvc->>MsgEnt: create(conversation, senderId, content, now)
    MsgEnt-->>MsgSvc: Message (1..1.000 từ, recalled = false)
    MsgSvc->>MsgRepo: countRecentBySenderInConversation(convId, senderId, now - 60s)
    MsgRepo-->>MsgSvc: recentCount (< 30 tin)
    MsgSvc->>MsgRepo: save(message)
    MsgRepo-->>MsgSvc: savedMessage (id = #46)
    MsgSvc->>MemberEnt: advanceLastRead(savedMessage)
    MsgSvc->>MemberRepo: findActiveRecipients(conversationId)
    MemberRepo-->>MsgSvc: activeRecipients
    Note over MsgSvc,MemberEnt: Flush và COMMIT giao dịch PostgreSQL
    MsgSvc-->>Wf: SendMessageResult(MessageView, activeMemberIds, eligibleRecipients)
    Wf->>Wf: deliverAfterCommit(result)
    Wf-->>Ctrl: MessageView
    Ctrl-->>HTTP: 201 Created MessageResponse(#46, receipt SENT)
```

[![Biểu đồ tuần tự phía server S3 — ghi tin nhắn và cập nhật mốc đọc](diagrams/M16-send-full-server-write-sequence.svg)](diagrams/M16-send-full-server-write-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận request:** `Client` gửi `POST /api/v1/conversations/{id}/messages` kèm `{ content }` tới `ChatWorkflowController`.
2. **Chuyển sang tầng điều phối:** `ChatWorkflowController` lấy `senderId` từ phiên và gọi `ChatWorkflowServiceImpl.sendMessage(...)`; phương thức này không mở giao dịch để tách commit khỏi bước đẩy SSE.
3. **Mở giao dịch ghi:** `ChatWorkflowServiceImpl` gọi `MessageServiceImpl.send(...)`, Spring mở một giao dịch PostgreSQL.
4. **Khóa dòng thành viên người gửi:** `MessageServiceImpl` gọi `findByConversationIdAndUserIdForUpdate` (`SELECT ... FOR UPDATE`) để xác nhận tư cách và tuần tự hóa phép đếm tần suất.
5. **Nhận thành viên và cuộc:** Repository trả `ConversationMember(ACTIVE)` kèm `Conversation`.
6. *(Cuộc 1-1)* **Kiểm đối phương:** `MessageServiceImpl` gọi `findDirectPartnerStatus` để đọc trạng thái tài khoản đối phương.
7. *(Cuộc 1-1)* Repository trả trạng thái khác `DELETED`, cho phép gửi.
8. **Khởi tạo tin:** `MessageServiceImpl` gọi `Message.create(conversation, senderId, content, now)` để kiểm `1..1.000` từ.
9. **Nhận tin hợp lệ:** `Message` trả đối tượng mới với `sentAt = now`, `recalled = false`.
10. **Đếm tần suất:** `MessageServiceImpl` gọi `countRecentBySenderInConversation(convId, senderId, now - 60s)`.
11. **Dưới hạn mức:** Repository trả `recentCount < 30`.
12. **Lưu tin:** `MessageServiceImpl` gọi `MessageRepository.save(message)`.
13. **Nhận mã tin:** Repository trả `savedMessage` có `id = #46`.
14. **Cập nhật mốc đọc người gửi:** `MessageServiceImpl` gọi `ConversationMember.advanceLastRead(savedMessage)`, đặt `last_read_message_id = #46` (`FR-M16-07.11`).
15. **Đọc người nhận:** `MessageServiceImpl` gọi `findActiveRecipients(conversationId)` để chuẩn bị đẩy SSE.
16. **Nhận danh sách:** Repository trả các thành viên `ACTIVE` kèm trạng thái tài khoản.
17. **Commit:** Khi thoát `send`, Hibernate flush và commit cả tin `#46` lẫn mốc đọc, rồi trả `SendMessageResult` về `ChatWorkflowServiceImpl`.
18. **Đẩy SSE sau commit:** `ChatWorkflowServiceImpl` gọi `deliverAfterCommit(result)` (sơ đồ 4).
19. **Trả kết quả:** `ChatWorkflowServiceImpl` trả `MessageView` cho controller.
20. **Phản hồi:** `ChatWorkflowController` trả `201 Created` kèm `MessageResponse` về `Client`.

##### 5. S3 — Đẩy sự kiện thời gian thực và thông báo sau commit (`deliverAfterCommit`)

```mermaid
sequenceDiagram
    autonumber
    participant Wf as ChatWorkflowServiceImpl
    participant Realtime as ChatRealtime
    participant MuteSvc as MuteService
    participant QuerySvc as ChatQueryService
    participant NotiSvc as NotificationService
    participant Sse as SseService

    Wf->>Realtime: pushMessage(activeMemberIds, messageView)
    Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.message", messageView))
    Sse-->>Realtime: void
    Wf->>Realtime: pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))
    Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))
    Sse-->>Realtime: void
    loop Từng recipientId ACTIVE khác senderId và User.status != DELETED
        Wf->>MuteSvc: isChatMuted(recipientId, conversationId)
        MuteSvc-->>Wf: muted (boolean)
        Wf->>QuerySvc: unreadConversationCount(recipientId)
        QuerySvc-->>Wf: unreadConversations (long)
        Wf->>NotiSvc: pushChatNotification(recipientId, ChatNotificationEvent)
        NotiSvc->>Sse: send(recipientId, SseMessage("notification.chat", payload))
        Sse-->>NotiSvc: void
    end
```

[![Biểu đồ tuần tự phía server S3 — đẩy SSE sau commit](diagrams/M16-send-full-server-realtime-sequence.svg)](diagrams/M16-send-full-server-realtime-sequence.svg)

**Thuyết minh các bước theo số trên sơ đồ**

1. **Phát tin mới:** Sau commit, `ChatWorkflowServiceImpl` gọi `ChatRealtime.pushMessage(activeMemberIds, messageView)`.
2. **Gửi `chat.message`:** `ChatRealtime` gọi `SseService.sendToAll(...)` tới mọi kết nối SSE đang mở của các thành viên `ACTIVE`.
3. `SseService` hoàn tất và trả `void`.
4. **Phát mốc đọc người gửi:** `ChatWorkflowServiceImpl` gọi `ChatRealtime.pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))`.
5. **Gửi `chat.read`:** `ChatRealtime` gọi `SseService.sendToAll(...)`.
6. `SseService` hoàn tất và trả `void`.
7. *(Lặp từng người nhận khác người gửi, tài khoản chưa xóa)* **Kiểm tắt thông báo:** `ChatWorkflowServiceImpl` gọi `MuteService.isChatMuted(recipientId, conversationId)`.
8. `MuteService` trả `muted`.
9. **Đếm cuộc chưa đọc:** `ChatWorkflowServiceImpl` gọi `ChatQueryService.unreadConversationCount(recipientId)`.
10. `ChatQueryService` trả số cuộc chưa đọc.
11. **Đẩy thông báo chat:** `ChatWorkflowServiceImpl` gọi `NotificationService.pushChatNotification(recipientId, event)` (không lưu bảng `notifications`, không gửi email).
12. **Gửi `notification.chat`:** `NotificationService` gọi `SseService.send(recipientId, ...)` để cập nhật số trên biểu tượng Tin nhắn và hiện popup nếu `!muted`.
13. `SseService` hoàn tất và trả `void`.
