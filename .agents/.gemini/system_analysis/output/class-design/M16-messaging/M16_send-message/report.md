<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự cho biến thể M16_send-message (Gửi tin nhắn); định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.16. M16 — Gửi tin nhắn (`M16_send-message`)

- **Tác nhân:** `ACT-012` (Thành viên hiện tại của cuộc trò chuyện 1-1 hoặc nhóm chat) và `ACT-007` (`ADMIN` hệ thống là thành viên hiện tại khi cờ `CHAT_ENABLED = OFF`). Tài khoản `BANNED`, Guest, người ngoài cuộc (kể cả `MODERATOR`/`ADMIN`) và thành viên cũ (`LEFT`/`REMOVED`) bị từ chối ở cổng bảo mật hoặc bước kiểm tra tư cách.
- **Kích hoạt và phạm vi:** Thành viên đang mở màn hình **Cuộc trò chuyện** (`SCR-M16-02`, `/messages/:id` — nối tiếp giai đoạn mở hộp thư và lịch sử dùng chung ở `M16_common`) nhập tin nhắn văn bản (kèm emoji, `1..1.000` từ, không ảnh/tệp đính kèm) rồi bấm gửi hoặc nhấn `Enter` (`SC-M16-004`, `UC-M16-004`, `FR-M16-05`). Hai loại cuộc 1-1 và nhóm chat được xử lý bằng nhánh nội bộ theo `Conversation.type` thay vì tách biến thể.
- **Kết quả nghiệp vụ:** Tin nhắn mới được lưu bền vững vào bảng `messages` (`sent_at` UTC, `is_recalled = false`, không quét AI, không cho sửa) đồng thời cập nhật mốc đã đọc `conversation_members.last_read_message_id` của chính người gửi trong cùng một giao dịch PostgreSQL (`FR-M16-07.11`); chỉ sau khi giao dịch commit xong, máy chủ mới đẩy SSE `chat.message`, `chat.read` tới các thành viên `ACTIVE` và đẩy SSE `notification.chat` (M07, không chèn bảng `notifications`, không gửi email) tới các thành viên `ACTIVE` khác có `User.status != DELETED`.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M16 v1.0](../../../../../../../docs/specs/fr/FR-M16.md), đặc tả use case [US-M16 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M16.md), kịch bản [SC-M16 (Đang soạn)](../../../../../../../docs/specs/scenarios/M16/SC-M16.md), [Đặc tả dùng chung (`M16_common/detail.md`)](../M16_common/detail.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.16.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực và làm mới token `authStore`, cổng chặn lỗi `AppGate`, bộ lọc bảo mật `RequestGateFilter` / `AccountGate`, công tắc `FeatureSwitchService`, trình xử lý lỗi tập trung `ApiExceptionHandler`, DTO wrapper và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`M16_common/detail.md`](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung), [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#1-hợp-đồng-yêu-cầu-sơ-đồ-lớp-và-giao-thức-truyền-tải).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng **Gửi tin nhắn** được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ConversationPage` (`/messages/:id`, `SCR-M16-02`): điều phối dữ liệu cuộc trò chuyện, danh sách tin nhắn, trạng thái bản nháp (`draftText`), gửi lệnh tạo tin nhắn (`handleSendMessage`), khử trùng tin mới theo `id`, cập nhật hộp thư và xử lý sự kiện SSE thời gian thực (`onSseChatMessage`, `onSseChatRead`).
  - `MessageComposer`: ô soạn thảo văn bản và emoji (giãn 1–5 dòng), đếm số từ `wordCount` so với giới hạn `1.000` từ, khóa nút gửi khi `busy = true` và chỉ xóa `draftText` khi gửi thành công.
  - `MessageListView`: hiển thị danh sách bong bóng tin nhắn (cũ → mới), trạng thái đọc ở tin mới nhất và tự cuộn xuống cuối khi người gửi vừa gửi tin mới.
  - `ConversationList`: cột hộp thư (`SCR-M16-01`) cập nhật đưa cuộc vừa nhắn lên đầu kèm trích đoạn mới nhất.
- **Tầng gọi API (`API`):**
  - `ChatApi`: cung cấp các hàm nghiệp vụ `getInbox(cursor?)`, `getConversation(id)`, `getMessages(id, cursor?)` và `sendMessage(conversationId, content)`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) đảm nhiệm gọi backend, gắn xác thực và giải mã JSON.
  - `SseProvider`: kênh lắng nghe sự kiện thời gian thực (`useSseEvent`) nhận `chat.message`, `chat.read` và `notification.chat` sau commit.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `MessageView`: mô hình một tin nhắn trong cuộc trò chuyện (`id`, `conversationId`, `senderId`, `senderDisplayName`, `senderAvatarUrl`, `senderState`, `content`, `sentAt`, `recalled`, `receipt`).
  - `ConversationDetail`: mô hình thông tin đầu cuộc trò chuyện (`id`, `type`, `name`, `memberStatus`, `partnerStatus`, `readOnly`).
  - `ConversationSummary`: mô hình một dòng cuộc trò chuyện trong hộp thư (`id`, `type`, `name`, `lastMessage`, `lastMessageAt`, `unread`, `muted`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class ConversationPage {
            -conversationId: number
            -draftText: string
            -isAtBottom: boolean
            +handleSendMessage(text: string) void
            +onSseChatMessage(event: MessageView) void
            +onSseChatRead(event: ChatReadEvent) void
        }

        class MessageComposer {
            +value: string
            +maxWords: number
            +wordCount: number
            +busy: boolean
            +onChange(value: string) void
            +onSubmit(text: string) void
        }

        class MessageListView {
            +messages: MessageView[]
            +currentUserId: number
            +onLoadOlder() void
        }

        class ConversationList {
            +items: ConversationSummary[]
            +activeId: number | null
            +onSelect(id: number) void
        }
    }

    namespace API {
        class ChatApi {
            +getInbox(cursor?: string) Promise~ConversationSummary[]~
            +getConversation(id: number) Promise~ConversationDetail~
            +getMessages(id: number, cursor?: string) Promise~MessageView[]~
            +sendMessage(conversationId: number, content: string) Promise~MessageView~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }

        class SseProvider {
            +useSseEvent~T~(name: string, handler: SseHandler~T~) void
        }
    }

    namespace Entities {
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

        class ConversationDetail {
            +id: number
            +type: ConversationType
            +name: string
            +memberStatus: ConversationMemberStatus
            +partnerStatus: AccountStatus | null
            +readOnly: boolean
        }

        class ConversationSummary {
            +id: number
            +type: ConversationType
            +name: string
            +lastMessage: string | null
            +lastMessageAt: string | null
            +unread: boolean
            +muted: boolean
        }
    }

    ConversationPage *-- MessageComposer : soạn và gửi tin
    ConversationPage *-- MessageListView : hiển thị luồng tin
    ConversationPage *-- ConversationList : đồng bộ hộp thư
    ConversationPage ..> ChatApi : gọi API nhắn tin
    ConversationPage ..> SseProvider : nhận sự kiện thời gian thực
    MessageListView o-- MessageView : hiển thị tin nhắn
    ConversationList o-- ConversationSummary : hiển thị dòng hộp thư
    ConversationPage ..> ConversationDetail : đọc ngữ cảnh cuộc trò chuyện
    ChatApi ..> SharedApi : gửi HTTP qua apiFetch
    ChatApi ..> MessageView : trả tin nhắn mới
    ChatApi ..> ConversationDetail : trả chi tiết cuộc
    ChatApi ..> ConversationSummary : trả danh sách hộp thư
```

[![Biểu đồ lớp phía client — M16 gửi tin nhắn](diagrams/M16-send-report-client-classes.svg)](diagrams/M16-send-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA tuân thủ nghiêm ranh giới tầng `ARCH-001` v0.5 §5.2) được tổ chức thành **4 tầng** (giả định request đã vượt qua bộ lọc bảo mật chung `RequestGateFilter` / `AccountGate` và công tắc `CHAT_ENABLED`):

- **Tầng giao tiếp API (`Controller`):**
  - `ChatWorkflowController` (`workflow.controller`): tiếp nhận `POST /api/v1/conversations/{id}/messages` (`application/json`), lấy `senderId` từ phiên hiện tại và chuyển sang tầng điều phối `ChatWorkflowService`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ChatWorkflowService` / `ChatWorkflowServiceImpl` (`workflow`): **không gắn `@Transactional`**; ủy quyền giao dịch ghi cho `MessageService.send`, và chỉ sau khi commit mới điều phối `ChatRealtime` cùng các dịch vụ M07 (`MuteService`, `ChatQueryService`, `NotificationService`) đẩy SSE (`ARCH-001` §5.5).
  - `MessageService` / `MessageServiceImpl` (`chat`, tầng 5): mở `@Transactional`, khóa dòng thành viên người gửi, kiểm tư cách `ACTIVE` và nhánh 1-1, gọi `Message.create`, kiểm giới hạn 30 tin/60 giây, lưu `Message` và gọi `ConversationMember.advanceLastRead`.
  - `ChatRealtime` và `SseService`: đẩy sự kiện `chat.message`, `chat.read` tới mọi thành viên `ACTIVE` đang trực tuyến sau commit.
  - `MuteService`, `ChatQueryService` và `NotificationService`: kiểm trạng thái tắt thông báo của từng người nhận, đếm số cuộc chưa đọc và đẩy SSE `notification.chat` (không lưu bảng `notifications`, không gửi email).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `ConversationMemberRepository`: khóa hàng bi quan thành viên người gửi (`findByConversationIdAndUserIdForUpdate`), đọc trạng thái đối phương 1-1 (`findDirectPartnerStatus`) và tải tập thành viên `ACTIVE` kèm thông tin chỉ đọc từ `User`/`Profile` (`findActiveRecipients`).
  - `MessageRepository`: đếm tin trong cửa sổ 60 giây (`countRecentBySenderInConversation`) và lưu tin nhắn mới (`save`).
- **Tầng thực thể (`Entities`):**
  - `Conversation`, `ConversationMember` (sở hữu bất biến `advanceLastRead`), `Message` (sở hữu factory `create` kiểm 1..1.000 từ), cùng thực thể chỉ đọc `User` và `Profile` từ module `user` (tầng 2).

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class ChatWorkflowController {
            -chatWorkflowService: ChatWorkflowService
            +sendMessage(conversationId: long, request: SendMessageRequest) ResponseEntity~MessageResponse~
        }
    }

    namespace Service {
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

        class MessageService {
            <<interface>>
            +send(senderId: long, conversationId: long, content: String) SendMessageResult
        }

        class MessageServiceImpl {
            -memberRepository: ConversationMemberRepository
            -messageRepository: MessageRepository
            +send(senderId: long, conversationId: long, content: String) SendMessageResult
        }

        class ChatRealtime {
            -sseService: SseService
            +pushMessage(recipientIds: List~Long~, msg: MessageView) void
            +pushRead(recipientIds: List~Long~, event: ChatReadEvent) void
        }

        class ChatQueryService {
            <<interface>>
            +unreadConversationCount(userId: long) long
        }

        class MuteService {
            <<interface>>
            +isChatMuted(userId: long, conversationId: long) boolean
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
        class ConversationMemberRepository {
            <<interface>>
            +findByConversationIdAndUserIdForUpdate(convId: long, userId: long) Optional~ConversationMember~
            +findDirectPartnerStatus(convId: long, senderId: long) Optional~AccountStatus~
            +findActiveRecipients(convId: long) List~ActiveRecipientRow~
        }

        class MessageRepository {
            <<interface>>
            +countRecentBySenderInConversation(convId: long, senderId: long, windowStart: Instant) long
            +save(entity: Message) Message
        }
    }

    namespace Entities {
        class Conversation {
            -id: Long
            -type: ConversationType
            -name: String
            +isDirect() boolean
        }

        class ConversationMember {
            -id: Long
            -userId: Long
            -role: ChatRole
            -status: ConversationMemberStatus
            -leftAt: Instant
            +isActive() boolean
            +advanceLastRead(message: Message) void
        }

        class Message {
            -id: Long
            -senderId: Long
            -content: String
            -sentAt: Instant
            -recalled: boolean
            +create(conv: Conversation, senderId: long, content: String, sentAt: Instant) Message
        }

        class User {
            -id: Long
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

    ChatWorkflowController --> ChatWorkflowService : điều phối gửi tin
    ChatWorkflowService <|.. ChatWorkflowServiceImpl
    MessageService <|.. MessageServiceImpl
    ChatWorkflowServiceImpl --> MessageService : ghi tin trong giao dịch
    ChatWorkflowServiceImpl --> ChatRealtime : đẩy chat.message và chat.read
    ChatWorkflowServiceImpl --> ChatQueryService : đếm cuộc chưa đọc
    ChatWorkflowServiceImpl --> MuteService : kiểm tắt thông báo
    ChatWorkflowServiceImpl --> NotificationService : đẩy notification.chat
    MessageServiceImpl --> ConversationMemberRepository : khóa và đọc thành viên
    MessageServiceImpl --> MessageRepository : đếm tần suất và lưu tin
    MessageServiceImpl ..> Message : create
    MessageServiceImpl ..> ConversationMember : advanceLastRead
    ChatRealtime --> SseService : gửi SSE đa thiết bị
    NotificationService --> SseService : gửi SSE thông báo chat
    ConversationMemberRepository ..> ConversationMember : quản lý
    ConversationMemberRepository ..> Conversation : tải kèm cuộc trò chuyện
    ConversationMemberRepository ..> User : đọc trạng thái và tên
    ConversationMemberRepository ..> Profile : đọc ảnh đại diện
    MessageRepository ..> Message : lưu trữ
    Conversation "1" o-- "1..*" ConversationMember : R-M16-02
    Conversation "1" o-- "0..*" Message : R-M16-03
    Message "0..1" <-- "0..*" ConversationMember : R-M16-05
```

[![Biểu đồ lớp phía server — M16 gửi tin nhắn](diagrams/M16-send-report-server-classes.svg)](diagrams/M16-send-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Tin nhắn chỉ gồm văn bản và emoji từ `1..1.000` từ (`BR-M16-08`), lưu vĩnh viễn không cho sửa (`BR-M16-10`, `BR-M16-18`); giới hạn tối đa 30 tin trong cửa sổ 60 giây nghiêm ngặt `sent_at > now - 60s` theo từng cặp `(senderId, conversationId)` (`BR-M16-09`); cuộc 1-1 chỉ chặn khi đối phương `DELETED` (`FR-M16-05.13`), vẫn cho gửi khi `BANNED`/`DEACTIVATED` và trong nhóm chat (`FR-M16-05.14`); mốc `last_read_message_id` của người gửi luôn tiến đơn điệu cùng giao dịch (`FR-M16-07.11`, `BR-M16-13`).
- **Đề xuất thiết kế đã ghi nhận:** khóa bi quan `SELECT ... FOR UPDATE` dòng `conversation_members(convId, senderId)` để tuần tự hóa kiểm tra giới hạn 30 tin/60 giây giữa nhiều tab của cùng người gửi mà không khóa thành viên khác; bổ sung trường `muted: boolean` vào sự kiện SSE `notification.chat` để FE luôn cập nhật số chưa đọc trên biểu tượng Tin nhắn nhưng chỉ bật popup khi `!muted` (`SC-M16 N3`).
- **Phụ thuộc DB/ARCH còn chờ áp dụng:** cần thêm chỉ mục `messages(conversation_id, sender_id, sent_at)` trong `DB-M16` (`downstream-changes.md §1.3`), đề xuất bổ sung `UNIQUE(conversation_id, user_id)` trên `conversation_members`, và cập nhật `ARCH-001 §5.18, §6.9` bổ sung cờ `muted` trong `notification.chat`.

### 5.16.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.16.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ giai đoạn mở hộp thư và lịch sử (`S1`/`S2`), cổng bảo mật `RequestGateFilter` / `AccountGate`, công tắc `CHAT_ENABLED`, các nhánh ngoại lệ (`400`/`401`/`403`/`404`/`415`/`429`/`500`, làm mới token hết hạn, rollback khi lỗi lưu DB, mất kết nối sau commit) cùng ma trận kiểm chứng `SC-M16-004` được đặc tả chi tiết trong [`M16_common/detail.md`](../M16_common/detail.md#5-sơ-đồ-tuần-tự-dùng-chung--mở-hộp-thư-và-cuộc-trò-chuyện) và [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Trình bày luồng chuẩn trên màn hình `SCR-M16-02`: thành viên nhập văn bản/emoji hợp lệ vào `MessageComposer`, gửi `POST /api/v1/conversations/{id}/messages`, nhận `201 Created`, xóa nháp, chèn bong bóng tin mới với trạng thái `"Đã gửi"`, đồng thời đồng bộ thời gian thực qua `SseProvider` tới các tab và thành viên `ACTIVE` khác.

```mermaid
sequenceDiagram
    autonumber
    actor U as Thành viên
    participant C as MessageComposer
    participant P as ConversationPage
    participant A as ChatApi
    participant H as SharedApi
    participant Sse as SseProvider
    participant S as Server

    U->>C: Nhập văn bản / emoji và bấm Gửi (hoặc nhấn Enter)
    C->>C: Kiểm tra hợp lệ tại chỗ (không rỗng, 1..1.000 từ, chỉ văn bản)
    C->>P: onSubmit(draftText)
    P->>P: Giữ draftText, bật busy=true khóa nút gửi lặp
    P->>A: sendMessage(conversationId, draftText)
    A->>H: apiFetch('/conversations/' + id + '/messages', POST, { content })
    H->>S: POST /api/v1/conversations/{id}/messages
    S-->>H: 201 Created MessageResponse(#46, receipt SENT)
    H-->>A: MessageView
    A-->>P: onSuccess(MessageView)
    P->>C: Reset draftText="", tắt busy=false
    P->>P: Chèn tin #46 (khử trùng id), hiện "Đã gửi", cuộn cuối và cập nhật hộp thư
    S-->>Sse: SSE chat.message + chat.read + notification.chat (sau commit)
    Sse-->>P: Cập nhật danh sách tin, hộp thư và số cuộc chưa đọc trên tab/thành viên khác
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M16 gửi tin nhắn](diagrams/M16-send-report-client-sequence.svg)](diagrams/M16-send-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhập nội dung và kích hoạt gửi tin:** Thành viên đang mở cuộc trò chuyện tại `/messages/:id` gõ văn bản thuần kèm emoji vào `MessageComposer` rồi bấm nút Gửi hoặc nhấn phím `Enter`.
2. **Kiểm tra hợp lệ sơ bộ tại ô soạn:** `MessageComposer` xác nhận nội dung không rỗng/không toàn khoảng trắng, tổng số từ nằm trong phạm vi `1..1.000` và không chứa tệp/ảnh đính kèm.
3. **Chuyển nội dung nháp lên trang cuộc trò chuyện:** `MessageComposer` gọi callback `onSubmit(draftText)` truyền nguyên văn nội dung (giữ nguyên emoji) lên `ConversationPage`.
4. **Giữ bản nháp và khóa thao tác gửi lặp:** `ConversationPage` giữ nguyên `draftText` trong state (chưa xóa cho tới khi server xác nhận thành công) và bật `busy = true` để khóa nút gửi trong lúc chờ phản hồi.
5. **Gọi hàm nghiệp vụ gửi tin nhắn:** `ConversationPage` gọi `ChatApi.sendMessage(conversationId, draftText)` thông qua mutation React Query.
6. **Ủy thác lớp gọi HTTP dùng chung:** `ChatApi` gọi `SharedApi.apiFetch` với đường dẫn `/conversations/{id}/messages`, phương thức `POST` và JSON body `{ content }`.
7. **Gửi yêu cầu tạo tin nhắn tới máy chủ:** `SharedApi` gắn header xác thực hiện hành cùng `Content-Type: application/json` và gửi `POST /api/v1/conversations/{id}/messages` sang `Server`.
8. **Nhận phản hồi `201 Created` từ máy chủ:** `Server` hoàn tất lưu tin nhắn `#46`, cập nhật mốc đã đọc của người gửi, commit giao dịch và trả `201 Created` kèm JSON `MessageResponse` (có `receipt = { status: "SENT", readers: [] }`).
9. **Giải mã đối tượng `MessageView`:** `SharedApi` chuyển JSON phản hồi thành đối tượng `MessageView` trả về cho `ChatApi`.
10. **Báo gửi thành công về trang:** `ChatApi` kích hoạt callback `onSuccess(MessageView)` trên `ConversationPage`.
11. **Xóa bản nháp và mở khóa ô soạn:** `ConversationPage` chỉ lúc này mới xóa `draftText = ""` và tắt `busy = false` trên `MessageComposer` để sẵn sàng cho tin nhắn tiếp theo.
12. **Cập nhật luồng tin và hộp thư trên màn hình người gửi:** `ConversationPage` chèn tin `#46` vào cache `MessageListView` có khử trùng theo `id` (tránh lặp nếu SSE tới trước), hiển thị trạng thái `"Đã gửi"`, cuộn xuống cuối khung tin và đưa cuộc trò chuyện lên đầu `ConversationList`.
13. **Nhận luồng SSE sau commit ở các tab và thành viên khác:** Sau khi PostgreSQL commit, `Server` phát các sự kiện `chat.message`, `chat.read` và `notification.chat` tới `SseProvider` của mọi tab và thành viên `ACTIVE` đang trực tuyến.
14. **Đồng bộ giao diện thời gian thực:** `SseProvider` chuyển sự kiện tới `ConversationPage` để hiển thị tin mới (khử trùng theo `id`), cập nhật snippet hộp thư và cập nhật số cuộc chưa đọc trên biểu tượng Tin nhắn.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Lưu tin nhắn và cập nhật mốc đọc trong giao dịch (`POST /api/v1/conversations/{id}/messages`)

Trình bày luồng chuẩn tạo mới tin nhắn và cập nhật mốc đã đọc của người gửi (sau khi request đã qua bộ lọc bảo mật chung và công tắc `CHAT_ENABLED`): `ChatWorkflowController` chuyển cho `ChatWorkflowServiceImpl` (ngoài `@Transactional`), ủy quyền giao dịch ghi `@Transactional` cho `MessageServiceImpl#send` để khóa hàng thành viên người gửi, kiểm tra nhánh 1-1, khởi tạo thực thể `Message`, kiểm tra tần suất dưới 30 tin/60 giây, lưu tin `#46`, cập nhật `ConversationMember.advanceLastRead`, commit nguyên tử rồi mới kích hoạt đẩy SSE sau commit.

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
    Note over MemberRepo: SELECT ... FOR UPDATE khóa dòng thành viên người gửi
    MemberRepo-->>MsgSvc: ConversationMember(ACTIVE) + Conversation
    opt Cuộc trò chuyện 1-1 (Conversation.type == DIRECT)
        MsgSvc->>MemberRepo: findDirectPartnerStatus(conversationId, senderId)
        MemberRepo-->>MsgSvc: partnerStatus (ACTIVE / BANNED / DEACTIVATED)
    end
    MsgSvc->>MsgEnt: create(conversation, senderId, content, now)
    MsgEnt-->>MsgSvc: Message (hợp lệ 1..1.000 từ, recalled=false)
    MsgSvc->>MsgRepo: countRecentBySenderInConversation(convId, senderId, now - 60s)
    MsgRepo-->>MsgSvc: recentCount (< 30 tin)
    MsgSvc->>MsgRepo: save(message)
    MsgRepo-->>MsgSvc: savedMessage (id=#46)
    MsgSvc->>MemberEnt: advanceLastRead(savedMessage)
    Note over MemberEnt: Cập nhật last_read_message_id=#46 theo dirty-checking
    MsgSvc->>MemberRepo: findActiveRecipients(conversationId)
    MemberRepo-->>MsgSvc: activeRecipients (kèm User.status, Profile.avatar)
    Note over MsgSvc,MemberEnt: Flush UPDATE conversation_members và COMMIT giao dịch PostgreSQL
    MsgSvc-->>Wf: SendMessageResult(MessageView, activeMemberIds, eligibleRecipients)
    Wf->>Wf: deliverAfterCommit(result) (đẩy SSE sau commit ở sơ đồ kế tiếp)
    Wf-->>Ctrl: MessageView
    Ctrl-->>HTTP: 201 Created MessageResponse(#46, receipt SENT)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — ghi tin nhắn và cập nhật mốc đọc](diagrams/M16-send-report-server-write-sequence.svg)](diagrams/M16-send-report-server-write-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu gửi tin nhắn:** `Client` gửi `POST /api/v1/conversations/{id}/messages` với JSON body `{ content }` tới `ChatWorkflowController` (đã vượt qua bộ lọc bảo mật xác nhận phiên `sid`, tài khoản `ACTIVE` và công tắc `CHAT_ENABLED`).
2. **Chuyển yêu cầu sang tầng điều phối `workflow`:** `ChatWorkflowController` trích `senderId` từ phiên hiện tại và gọi `ChatWorkflowServiceImpl.sendMessage(senderId, conversationId, content)`. Phương thức này **không đặt `@Transactional`** để tách biệt thời điểm commit DB với bước phát SSE.
3. **Mở giao dịch ghi tại module `chat`:** `ChatWorkflowServiceImpl` gọi `MessageServiceImpl.send(senderId, conversationId, content)`; proxy Spring `@Transactional` mở một giao dịch PostgreSQL duy nhất cho toàn bộ lệnh ghi.
4. **Khóa bi quan bản ghi thành viên của người gửi:** `MessageServiceImpl` gọi `ConversationMemberRepository.findByConversationIdAndUserIdForUpdate(conversationId, senderId)` phát sinh `SELECT ... FOR UPDATE` (join `Conversation`) để xác nhận tư cách thành viên và tuần tự hóa phép đếm 30 tin/60 giây khi người gửi bắn nhiều request đồng thời.
5. **Nhận bản ghi thành viên `ACTIVE` và cuộc trò chuyện:** `ConversationMemberRepository` trả entity `ConversationMember` ở trạng thái managed (đang `ACTIVE`) cùng thực thể `Conversation` đã được Hibernate ORM hydrate.
6. *(Tùy chọn cho cuộc trò chuyện 1-1 — `Conversation.type == DIRECT`)* `MessageServiceImpl` gọi `ConversationMemberRepository.findDirectPartnerStatus(conversationId, senderId)` để kiểm tra trạng thái tài khoản đối phương (cuộc nhóm chat bỏ qua bước này).
7. *(Tùy chọn cho cuộc trò chuyện 1-1)* `ConversationMemberRepository` trả về `partnerStatus` hợp lệ để gửi tin (`ACTIVE`, `BANNED` hoặc `DEACTIVATED` — khác `DELETED`).
8. **Kiểm tra nội dung và khởi tạo thực thể `Message`:** `MessageServiceImpl` gọi factory miền `Message.create(conversation, senderId, content, now)` (với `now` theo đồng hồ UTC) để xác thực chuỗi không rỗng và số từ trong đoạn `1..1.000`.
9. **Nhận thực thể `Message` hợp lệ:** `Message` trả đối tượng transient mới với `sentAt = now` và `recalled = false`.
10. **Đếm số tin nhắn gần đây trong cửa sổ 60 giây:** `MessageServiceImpl` gọi `MessageRepository.countRecentBySenderInConversation(convId, senderId, now - 60s)` với điều kiện nghiêm ngặt `sent_at > now - 60s` trên chỉ mục `(conversation_id, sender_id, sent_at)`.
11. **Xác nhận dưới hạn mức tần suất:** `MessageRepository` trả `recentCount < 30`, cho phép ghi tin mới vào cuộc trò chuyện.
12. **Lưu bản ghi tin nhắn mới:** `MessageServiceImpl` gọi `MessageRepository.save(message)` phát sinh lệnh `INSERT INTO messages (...)`.
13. **Nhận tin nhắn đã được cấp mã:** `MessageRepository` trả entity `savedMessage` đã được PostgreSQL sinh khóa `id = #46`.
14. **Đưa mốc đã đọc của chính người gửi tới tin mới:** `MessageServiceImpl` gọi `ConversationMember.advanceLastRead(savedMessage)` trên thực thể managed của người gửi (`FR-M16-07.11`); cơ chế dirty-checking của JPA ghi nhận thay đổi `last_read_message_id = #46` để flush lúc commit.
15. **Đọc danh sách thành viên `ACTIVE` phục vụ đẩy SSE:** `MessageServiceImpl` gọi `ConversationMemberRepository.findActiveRecipients(conversationId)` nạp tập thành viên hiện tại cùng thông tin chỉ đọc từ `User` và `Profile`.
16. **Nhận tập người nhận và dựng gói kết quả:** `ConversationMemberRepository` trả `activeRecipients` để `MessageServiceImpl` đóng gói `MessageView` (`receipt = { status: "SENT", readers: [] }`), danh sách `activeMemberIds` và danh sách `eligibleRecipients` (`ACTIVE`, khác người gửi, `User.status != DELETED`).
17. **Flush & commit giao dịch PostgreSQL nguyên tử:** Khi thoát `MessageServiceImpl.send`, Hibernate tự flush `UPDATE conversation_members SET last_read_message_id = #46` và commit đồng thời cả tin `#46` lẫn mốc đọc người gửi vào PostgreSQL, rồi trả `SendMessageResult` về `ChatWorkflowServiceImpl`.
18. **Kích hoạt đẩy SSE và thông báo sau commit:** `ChatWorkflowServiceImpl` gọi `deliverAfterCommit(result)` ngoài giao dịch để phát `chat.message`, `chat.read` và `notification.chat` (chi tiết ở sơ đồ 2 ngay bên dưới).
19. **Trả `MessageView` về controller:** Sau khi hoàn tất phát sự kiện SSE best-effort, `ChatWorkflowServiceImpl` trả đối tượng `MessageView` cho `ChatWorkflowController`.
20. **Phản hồi `201 Created` về trình duyệt:** `ChatWorkflowController` ánh xạ `MessageView` sang `MessageResponse` và trả HTTP `201 Created` về cho `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Đẩy sự kiện thời gian thực và thông báo sau commit (`deliverAfterCommit`)

Trình bày luồng chuẩn sau khi giao dịch DB đã commit: `ChatWorkflowServiceImpl` đẩy `chat.message` và `chat.read` tới mọi thành viên `ACTIVE` qua `ChatRealtime` → `SseService`, rồi lặp qua từng thành viên `ACTIVE` khác người gửi (có `User.status != DELETED`) để đọc trạng thái tắt thông báo (`MuteService`), số cuộc chưa đọc (`ChatQueryService`) và đẩy SSE `notification.chat` qua `NotificationService` → `SseService`.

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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — đẩy sự kiện SSE và thông báo chat sau commit](diagrams/M16-send-report-server-realtime-sequence.svg)](diagrams/M16-send-report-server-realtime-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Phát sự kiện tin nhắn mới tới thành viên `ACTIVE`:** Ngay sau khi giao dịch DB đã commit, `ChatWorkflowServiceImpl` gọi `ChatRealtime.pushMessage(activeMemberIds, messageView)` để gửi tin `#46` tới mọi thành viên hiện tại của cuộc trò chuyện (không gửi cho thành viên cũ `LEFT`/`REMOVED`).
2. **Gửi SSE `chat.message` đa thiết bị:** `ChatRealtime` bọc `messageView` vào `SseMessage("chat.message", messageView)` và gọi `SseService.sendToAll(activeMemberIds, ...)` phát best-effort tới mọi kết nối SSE đang mở của từng người dùng.
3. **Hoàn tất gửi `chat.message`:** `SseService` hoàn thành phát sự kiện và trả `void` về cho `ChatRealtime`.
4. **Phát sự kiện cập nhật mốc đọc của người gửi:** `ChatWorkflowServiceImpl` gọi `ChatRealtime.pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))` nhằm đồng bộ mốc `lastReadMessageId = #46` của người gửi trên các tab và thành viên khác.
5. **Gửi SSE `chat.read` đa thiết bị:** `ChatRealtime` gọi `SseService.sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))`.
6. **Hoàn tất gửi `chat.read`:** `SseService` trả `void` về cho `ChatRealtime`.
7. *(Vòng lặp từng `recipientId` là thành viên `ACTIVE`, khác `senderId` và có `User.status != DELETED`)* `ChatWorkflowServiceImpl` gọi `MuteService.isChatMuted(recipientId, conversationId)` (module `notification`) để kiểm tra người nhận có đang bật tắt toàn bộ thông báo chat hoặc tắt riêng cuộc này không.
8. *(Vòng lặp người nhận M07)* `MuteService` trả giá trị `muted` (`boolean`) cho `ChatWorkflowServiceImpl`.
9. *(Vòng lặp người nhận M07)* `ChatWorkflowServiceImpl` gọi `ChatQueryService.unreadConversationCount(recipientId)` (không chịu chặn của cờ `CHAT_ENABLED` theo `FR-M16-15.07`) để lấy tổng số cuộc trò chuyện chưa đọc mới nhất của người nhận.
10. *(Vòng lặp người nhận M07)* `ChatQueryService` trả số nguyên `unreadConversations` cho `ChatWorkflowServiceImpl`.
11. *(Vòng lặp người nhận M07)* `ChatWorkflowServiceImpl` đóng gói `ChatNotificationEvent` gồm `conversationId`, `messageId`, `senderName`, `preview`, `unreadConversations` và `muted`, rồi gọi `NotificationService.pushChatNotification(recipientId, event)` (không tạo bản ghi trong `notifications`, không gửi email theo `BR-M16-21`).
12. *(Vòng lặp người nhận M07)* `NotificationService` gọi `SseService.send(recipientId, SseMessage("notification.chat", payload))` đẩy sự kiện tới trình duyệt người nhận để luôn cập nhật số trên biểu tượng Tin nhắn và chỉ hiện popup khi `!muted` và không đang mở đúng cuộc trò chuyện đó.
13. *(Vòng lặp người nhận M07)* `SseService` xác nhận hoàn tất gửi best-effort và trả `void` về cho `NotificationService`.

<!-- sequence-steps:authored:end -->
