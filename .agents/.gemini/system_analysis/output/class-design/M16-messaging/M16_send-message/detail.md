<!-- [Vietnamese Doc] Đặc tả chi tiết thực thi cho biến thể M16_send-message (Gửi tin nhắn). -->

# M16 — Gửi tin nhắn (`M16_send-message`) — Đặc tả chi tiết thực thi

- **Biến thể đã xác nhận:** `M16_send-message` — Gửi tin nhắn văn bản (kèm emoji) trong trò chuyện 1-1 hoặc nhóm chat (hai loại cuộc xử lý bằng nhánh nội bộ, không tách biến thể).
- **Tác nhân chính:** `ACT-012` (Thành viên cuộc trò chuyện — 1-1 hoặc nhóm chat) và `ACT-007` (`ADMIN` hệ thống là thành viên hiện tại khi cờ `CHAT_ENABLED = OFF`).
- **Điểm kích hoạt:** Actor nhập văn bản/emoji vào ô soạn trên `SCR-M16-02` (`/messages/:id`) và bấm nút gửi hoặc nhấn `Enter`.
- **Tiền điều kiện:** Actor đã mở cuộc trò chuyện (giai đoạn dùng chung S1/S2 tại [M16_common/detail.md](../M16_common/detail.md)); cổng bảo mật, cờ `CHAT_ENABLED`, tư cách thành viên, nội dung và tần suất đều được kiểm tra lại tại máy chủ trong luồng thực thi.
- **Kết quả nghiệp vụ:** Tin nhắn mới được lưu bền vững vào `messages` với `sent_at = now` (UTC) và `is_recalled = false`, không quét AI, không cho sửa; `conversation_members.last_read_message_id` của người gửi được cập nhật tới tin mới trong cùng giao dịch; sau khi commit, máy chủ đẩy SSE `chat.message` + `chat.read` tới các thành viên `ACTIVE` đang trực tuyến và đẩy SSE `notification.chat` (M07, không tạo bản ghi `notifications`, không email) tới các thành viên `ACTIVE` khác (trừ tài khoản `DELETED`).
- **Baseline nguồn:** `FR-M16` v1.0 (**Đã chốt**), `US-M16` revision 2.3 (**Chờ duyệt**), `SC-M16` v1.5 (**Đang soạn**, `SC-M16-004`), `ARCH-001` v0.5, `CD-M16` v1.0, `DB-M16` v1.0, `downstream-changes.md`.
- **Liên kết tài liệu:** [M16_common/detail.md](../M16_common/detail.md) · [analysis-design.md](analysis-design.md) · [report.md](report.md).

---

## 1. Hợp đồng yêu cầu, sơ đồ lớp và giao thức truyền tải

### 1.1 Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh / điều kiện | Mã SC / FR / BR | Thao tác phân tích | Kết quả HTTP & hệ quả lưu trữ |
|---|---|---|---|
| Gửi tin hợp lệ 1-1 hoặc nhóm (kể cả tin đầu 1-1 không cần chấp nhận) | `SC-M16-004 M1–M2, E6, E7, E8, E12`; `FR-M16-05.01/.02/.03/.14`, `FR-M16-01.02`, `FR-M16-07.11`, `FR-M16-15.04` | `C00`, `A01`–`A06` | `201 Created`; ghi `messages` + cập nhật `conversation_members.last_read_message_id` người gửi; sau commit đẩy SSE `chat.message`, `chat.read`, `notification.chat`. |
| Tin trống hoặc toàn khoảng trắng | `SC-M16-004 E1`; `FR-M16-05.11`, `BR-M16-08` | `A02` | `400 VALIDATION_FAILED` (`errors[0].field = "content"`); không ghi DB; FE giữ nháp và hiện lỗi tại chỗ. |
| Tin vượt 1.000 từ (`1.001` từ) | `SC-M16-004 E2`; `FR-M16-05.12`, `BR-M16-08` | `A02` | `400 VALIDATION_FAILED` (`errors[0].field = "content"`); không ghi DB; FE hiện bộ đếm màu `danger`. |
| Đính kèm ảnh hoặc tệp | `SC-M16-004 E3`; `FR-M16-05.04`, `BR-M16-08` | `A01`, `A02` | FE chặn kéo thả/dán tệp; API chỉ nhận `application/json`, từ chối `multipart/form-data` bằng `415 UNSUPPORTED_MEDIA_TYPE` (hoặc trường tệp lạ bằng `400 VALIDATION_FAILED`); không ghi DB. |
| Vượt 30 tin / 60 giây gần nhất trong cùng cuộc | `SC-M16-004 E4`; `FR-M16-05.05`, `BR-M16-09` | `A04` | `429 RATE_LIMITED` + header `Retry-After` + `retryAfterSeconds`; không ghi DB; FE giữ nháp, hiện cảnh báo tại chỗ và khóa tạm nút gửi. |
| Ranh giới 1.000 từ và đúng 60 giây sau tin thứ 1 (`sent_at > t - 60s`) | `SC-M16-004 E7`; `FR-M16-05.05/.12`, `BR-M16-08`, `BR-M16-09` | `A02`, `A04`, `A05` | `201 Created` (tin gửi đúng 60 giây trước bị loại khỏi cửa sổ, còn 29 tin → chấp nhận). |
| 1-1 với đối phương đã `DELETED` | `SC-M16-004 E5`; `FR-M16-05.13`, `BR-M16-25` | `A03` | `403 FORBIDDEN` (`detail`: `"Tài khoản này đã bị xóa nên bạn không gửi tin được."`); không ghi DB. |
| 1-1 với đối phương `BANNED`/`DEACTIVATED`, hoặc nhóm có thành viên `DELETED`/`BANNED`/`DEACTIVATED` | `SC-M16-004 E6, E8`; `FR-M16-05.14`, `BR-M16-25` | `A03`, `A05`, `A06` | `201 Created`; nhóm không áp luật chặn 1-1 `DELETED`; `notification.chat` bỏ qua thành viên `DELETED`. |
| Tài khoản người gọi `BANNED` | `SC-M16-004 E9`; `FR-M16-03.03`, `BR-M16-22` | `C00` (`RequestGateFilter`) | `403 ACCOUNT_BANNED`; `AppGate` chuyển `/banned`. |
| Cờ `CHAT_ENABLED = OFF` và người gọi ≠ `ADMIN` (kể cả Admin nhóm chat) | `SC-M16-004 E10`; `FR-M16-15.01/.05/.06`, `BR-M16-23` | `C00` (`FeatureSwitchService`) | `403 FEATURE_DISABLED` (`detail`: `"Hệ thống đang bận, vui lòng thử lại sau"`); không ghi DB; FE giữ nháp, hiện Toast + nút `"Gửi lại"`; bật lại cờ không tự gửi bù. |
| Guest chưa đăng nhập hoặc phiên đã thu hồi | `SC-M16-004 E11`; `FR-M16-01.03`, `BR-M16-02` | `C00` (`RequestGateFilter`) | `401 UNAUTHENTICATED`; không ghi DB; FE mở hộp đăng nhập và giữ bản nháp (`ARCH-001 §6.5 Q5`). |
| Người ngoài cuộc (User/Mod/Admin hệ thống) | `SC-M16-004 E13, E15, E16`; `FR-M16-05.06`, `FR-M16-04.08` | `A03` | `404 NOT_FOUND` (không lộ sự tồn tại cuộc trò chuyện); không ghi DB. |
| Thành viên cũ (`LEFT` hoặc `REMOVED`) | `SC-M16-004 E14`; `FR-M16-04.10`, `FR-M16-05.06`, `BR-M16-27` | `A03` | `403 FORBIDDEN`; không ghi DB; giữ lịch sử trước `leftAt`. |

### 1.2 Biểu đồ lớp Client và Server

#### Biểu đồ lớp Client (dùng chung)

Biến thể `M16_send-message` dùng nguyên biểu đồ lớp Client chuẩn tại [M16_common/detail.md §4](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung) (`ConversationPage`, `ConversationList`, `MessageListView`, `MessageBubble`, `MessageComposer`, `ChatComposer`, `chatApi`, `apiFetch`, `authStore`, `SseProvider`, `AppGate`).

[![Biểu đồ lớp Client chuẩn (dùng chung M16)](../M16_common/diagrams/client-classes.svg)](../M16_common/diagrams/client-classes.svg)

#### Biểu đồ lớp Server hợp nhất

Biểu đồ dưới đây hợp nhất toàn bộ lớp tham gia luồng `POST /api/v1/conversations/{id}/messages` theo đúng ranh giới tầng `ARCH-001 §5.2`: `workflow` điều phối `chat` (tầng 5) và `notification` (tầng 7); `chat` chỉ phụ thuộc `common` (tầng 1) và đọc entity `user` (tầng 2); không có phụ thuộc ngược từ `chat` lên `notification` hay `workflow`.

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -accountGate: AccountGate
        -featureSwitchService: FeatureSwitchService
        -problemWriter: ProblemWriter
        #doFilterInternal(req, res, chain): void
    }

    class AccountGate {
        <<common.service.interfaces>>
        +check(userId: long, sessionId: long, path: String): GateResult
    }

    class AccountGateImpl {
        <<user.service.impl>>
        +check(userId: long, sessionId: long, path: String): GateResult
    }

    class FeatureSwitchService {
        <<common.service.interfaces>>
        +requireOn(name: ConfigSwitchName, user: CurrentUser): void
        +isOn(name: ConfigSwitchName): boolean
    }

    class SseService {
        <<common.service.interfaces>>
        +send(userId: long, msg: SseMessage): void
        +sendToAll(userIds: Iterable~Long~, msg: SseMessage): void
    }

    class ChatWorkflowController {
        <<workflow.controller>>
        -featureSwitchService: FeatureSwitchService
        -chatWorkflowService: ChatWorkflowService
        +sendMessage(conversationId: long, req: SendMessageRequest): ResponseEntity~MessageResponse~
    }

    class ChatWorkflowService {
        <<workflow.service.interfaces>>
        +sendMessage(senderId: long, conversationId: long, content: String): MessageView
    }

    class ChatWorkflowServiceImpl {
        <<workflow.service.impl>>
        -messageService: MessageService
        -chatRealtime: ChatRealtime
        -chatQueryService: ChatQueryService
        -muteService: MuteService
        -notificationService: NotificationService
        +sendMessage(senderId: long, conversationId: long, content: String): MessageView
        -deliverAfterCommit(result: SendMessageResult): void
    }

    class MessageService {
        <<chat.service.interfaces>>
        +send(senderId: long, conversationId: long, content: String): SendMessageResult
    }

    class MessageServiceImpl {
        <<chat.service.impl>>
        -memberRepository: ConversationMemberRepository
        -messageRepository: MessageRepository
        -clock: Clock
        +send(senderId: long, conversationId: long, content: String): SendMessageResult
    }

    class ChatRealtime {
        <<chat.service>>
        -sseService: SseService
        +pushMessage(recipientIds: List~Long~, msg: MessageView): void
        +pushRead(recipientIds: List~Long~, event: ChatReadEvent): void
    }

    class ChatQueryService {
        <<chat.service.interfaces>>
        +unreadConversationCount(userId: long): long
    }

    class MuteService {
        <<notification.service.interfaces>>
        +isChatMuted(userId: long, conversationId: long): boolean
    }

    class NotificationService {
        <<notification.service.interfaces>>
        +pushChatNotification(recipientId: long, payload: ChatNotificationEvent): void
    }

    class ConversationMemberRepository {
        <<chat.repository>>
        +findByConversationIdAndUserIdForUpdate(convId: long, userId: long): Optional~ConversationMember~
        +findDirectPartnerStatus(convId: long, senderId: long): Optional~AccountStatus~
        +findActiveRecipients(convId: long): List~ActiveRecipientRow~
    }

    class MessageRepository {
        <<chat.repository>>
        +countRecentBySenderInConversation(convId: long, senderId: long, windowStart: Instant): long
        +findOldestSentAtAfter(convId: long, senderId: long, windowStart: Instant): Optional~Instant~
        +save(entity: Message): Message
    }

    class Conversation {
        <<chat.entity>>
        -id: Long
        -type: ConversationType
        -name: String
        +isDirect(): boolean
    }

    class ConversationMember {
        <<chat.entity>>
        -id: Long
        -conversation: Conversation
        -userId: Long
        -role: ChatRole
        -status: ConversationMemberStatus
        -leftAt: Instant
        -lastReadMessage: Message
        +isActive(): boolean
        +advanceLastRead(message: Message): void
    }

    class Message {
        <<chat.entity>>
        -id: Long
        -conversation: Conversation
        -senderId: Long
        -content: String
        -sentAt: Instant
        -recalled: boolean
        +create(conv: Conversation, senderId: long, content: String, sentAt: Instant): Message
        +countWords(content: String): int
    }

    class User {
        <<user.entity>>
        -id: Long
        -displayName: String
        -status: AccountStatus
        -role: UserRole
    }

    class Profile {
        <<user.entity>>
        -id: Long
        -userId: Long
        -avatar: String
    }

    RequestGateFilter --> AccountGate
    AccountGateImpl ..|> AccountGate
    ChatWorkflowController --> FeatureSwitchService
    ChatWorkflowController --> ChatWorkflowService
    ChatWorkflowServiceImpl ..|> ChatWorkflowService
    ChatWorkflowServiceImpl --> MessageService
    ChatWorkflowServiceImpl --> ChatRealtime
    ChatWorkflowServiceImpl --> ChatQueryService
    ChatWorkflowServiceImpl --> MuteService
    ChatWorkflowServiceImpl --> NotificationService
    MessageServiceImpl ..|> MessageService
    MessageServiceImpl --> ConversationMemberRepository
    MessageServiceImpl --> MessageRepository
    ChatRealtime --> SseService
    NotificationService --> SseService
    ConversationMemberRepository ..> ConversationMember
    ConversationMemberRepository ..> Conversation
    ConversationMemberRepository ..> User : read-only JPQL
    ConversationMemberRepository ..> Profile : read-only JPQL
    MessageRepository ..> Message
    Conversation "1" o-- "1..*" ConversationMember : R-M16-02
    Conversation "1" o-- "0..*" Message : R-M16-03
    Message "0..1" <-- "0..*" ConversationMember : R-M16-05
```

![Biểu đồ lớp Server hợp nhất cho M16_send-message](diagrams/server-classes.svg)

### 1.3 Hợp đồng HTTP, JSON và SSE

#### Request — `POST /api/v1/conversations/{id}/messages`

```http
POST /api/v1/conversations/101/messages HTTP/1.1
Authorization: Bearer <accessToken>
Content-Type: application/json
Accept: application/json

{
  "content": "Mai ôn thi nhé 😀"
}
```

#### Response thành công — `201 Created`

```json
{
  "id": 46,
  "conversationId": 101,
  "senderId": 12,
  "senderDisplayName": "Nguyễn Văn An",
  "senderAvatarUrl": "https://res.cloudinary.com/ishare/image/upload/v1/avatars/u12.webp",
  "senderState": "active",
  "content": "Mai ôn thi nhé 😀",
  "sentAt": "2026-12-06T03:01:00Z",
  "recalled": false,
  "receipt": {
    "status": "SENT",
    "readers": []
  }
}
```

#### Các mẫu lỗi RFC 9457 (`application/problem+json`)

- **Vượt giới hạn 30 tin / 60 giây (`429 Too Many Requests` + `Retry-After: 12`):**

```json
{
  "type": "about:blank",
  "title": "Thao tác quá nhanh",
  "status": 429,
  "detail": "Bạn gửi quá nhanh. Đợi một chút rồi gửi tiếp nhé (tối đa 30 tin trong 60 giây).",
  "instance": "/api/v1/conversations/101/messages",
  "code": "RATE_LIMITED",
  "retryAfterSeconds": 12
}
```

- **Nội dung quá 1.000 từ hoặc rỗng (`400 Bad Request`):**

```json
{
  "type": "about:blank",
  "title": "Dữ liệu gửi lên không hợp lệ",
  "status": 400,
  "detail": "Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại.",
  "instance": "/api/v1/conversations/101/messages",
  "code": "VALIDATION_FAILED",
  "errors": [
    { "field": "content", "message": "Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại." }
  ]
}
```

- **Cờ Chat tắt với người không phải ADMIN (`403 Forbidden`):**

```json
{
  "type": "about:blank",
  "title": "Tính năng đang tạm tắt",
  "status": 403,
  "detail": "Hệ thống đang bận, vui lòng thử lại sau",
  "instance": "/api/v1/conversations/101/messages",
  "code": "FEATURE_DISABLED"
}
```

- **1-1 với tài khoản `DELETED` hoặc thành viên cũ (`403 Forbidden`):**

```json
{
  "type": "about:blank",
  "title": "Không có quyền thực hiện",
  "status": 403,
  "detail": "Tài khoản này đã bị xóa nên bạn không gửi tin được.",
  "instance": "/api/v1/conversations/101/messages",
  "code": "FORBIDDEN"
}
```

#### Sự kiện SSE đẩy sau commit (`GET /api/v1/stream`)

1. `event: chat.message` (tới mọi thành viên `ACTIVE` của cuộc): `data` là JSON `MessageView` như trên.
2. `event: chat.read` (tới mọi thành viên `ACTIVE` của cuộc): `data`: `{ "conversationId": 101, "userId": 12, "lastReadMessageId": 46 }`.
3. `event: notification.chat` (tới từng thành viên `ACTIVE` khác người gửi và có `User.status != DELETED`):
   `data`: `{ "conversationId": 101, "messageId": 46, "senderName": "Nguyễn Văn An", "preview": "Mai ôn thi nhé 😀", "unreadConversations": 3, "muted": false }` (xem ghi chú Xung đột SC–ARCH #1: FE luôn cập nhật `MessageIconBadge` bằng `unreadConversations`, chỉ mở `NewMessagePopup` khi `!muted && activeConversationId !== 101`).

---

## 2. Trình tự thực thi theo thứ tự lời gọi

### 2.1 Bảng thực thi luồng chính và các nhánh lỗi cụ thể

| Thứ tự & chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường và ghi dữ liệu | Kết quả trả về hoặc lỗi |
|---|---|---|---|
| **1. Client — `MessageComposer`** | `handleSubmit(draftText)` từ click `IconButton(send)` hoặc phím `Enter` | Kiểm sơ bộ: nếu `draftText.trim() === ""` → đặt `inlineError = "Tin nhắn không được để trống."`, dừng; nếu `countWords(draftText) > 1000` → đặt `inlineError = "Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại."`, dừng; nếu kéo thả/dán `File` → đặt `inlineError` từ chối tệp (`FR-M16-05.04`), dừng. | Không gọi HTTP nếu sai ở client; ngược lại gọi `ConversationPage.handleSendMessage(draftText)`. |
| **2. Client — `ConversationPage` → `chatApi` → `apiFetch`** | `sendMessageMutation.mutate({ conversationId, content: draftText })` → `apiFetch<MessageView>("/conversations/" + id + "/messages", { method: "POST", body: { content } })` | Giữ nguyên `draftText` trong state, đặt `busy = true`. Gắn `Authorization: Bearer <accessToken>` từ `authStore.getToken()`. | Gửi HTTP `POST /api/v1/conversations/{id}/messages`. Nếu nhận `401 TOKEN_EXPIRED`, gọi `refreshOnce()` một lần rồi gửi lại request y nguyên. |
| **3. Server — `RequestGateFilter`** | `doFilterInternal` → `accountGate.check(jwt.userId, jwt.sid, "/api/v1/conversations/101/messages")` | Kiểm `MAINTENANCE_MODE` (chặn ≠ ADMIN → `503`), kiểm `sid` còn hiệu lực (`401`), cập nhật vai trò hiện tại từ DB, kiểm `GateDecision` (`BANNED` → `403 ACCOUNT_BANNED`, `ONBOARDING_REQUIRED` → `403`, `POLICY_CONSENT_REQUIRED` → `403`). | Nếu `ALLOW` → chuyển sang `ChatWorkflowController#sendMessage`; nếu từ chối → `ProblemWriter.write(...)`, **không mở giao dịch DB**. |
| **4. Server — `ChatWorkflowController`** | `sendMessage(conversationId, req)` → `featureSwitchService.requireOn(ConfigSwitchName.CHAT_ENABLED, CurrentUser.require())` | Spring MVC kiểm `Content-Type: application/json` (từ chối `multipart/form-data` → `415`). `requireOn` kiểm `CHAT_ENABLED`: nếu `OFF` và `!currentUser.isAdmin()` → ném `BusinessException(FEATURE_DISABLED, "Hệ thống đang bận, vui lòng thử lại sau")`. | Nếu vượt qua → gọi `chatWorkflowService.sendMessage(currentUser.id(), conversationId, req.content())`. |
| **5. Server — `ChatWorkflowServiceImpl`** *(ngoài `@Transactional`)* | `sendMessage(senderId, conversationId, content)` → gọi `messageService.send(senderId, conversationId, content)` | Phương thức `ChatWorkflowServiceImpl#sendMessage` **không** gắn `@Transactional` để đảm bảo lời gọi vào `MessageServiceImpl#send` mở và **commit xong** giao dịch trước khi đẩy SSE (`ARCH-001 §5.5`). | Chuyển quyền vào giao dịch `@Transactional` của `MessageServiceImpl#send`. |
| **6. Server — `MessageServiceImpl#send`** *(`@Transactional`)* | `memberRepository.findByConversationIdAndUserIdForUpdate(conversationId, senderId)` (SQL `SELECT ... FOR UPDATE`, join fetch `conversation`) | Khóa dòng `conversation_members` của đúng `(conversationId, senderId)` để tuần tự hóa đếm giới hạn tần suất (**đề xuất thiết kế**). Nếu `Optional.empty()` → ném `BusinessException(NOT_FOUND)` (`404`, người ngoài cuộc kể cả `MODERATOR`/`ADMIN`). Nếu `!member.isActive()` (`LEFT`/`REMOVED`) → ném `BusinessException(FORBIDDEN)` (`403`, thành viên cũ). | Trả `ConversationMember` managed kèm `Conversation` đã nạp (hydration ngầm của Hibernate). |
| **7. Server — `MessageServiceImpl#send`** | Nếu `conversation.isDirect()`: gọi `memberRepository.findDirectPartnerStatus(conversationId, senderId)` | Nhánh 1-1: nếu `partnerStatus == AccountStatus.DELETED` → ném `BusinessException(FORBIDDEN, "Tài khoản này đã bị xóa nên bạn không gửi tin được.")`. Nếu `BANNED` hoặc `DEACTIVATED` → cho phép đi tiếp (`FR-M16-05.14`). Nhánh `GROUP` bỏ qua bước này (`SC-M16-004 E8`). | Vượt qua điều kiện loại cuộc (không ghi DB nếu bị từ chối). |
| **8. Server — `Message` (miền)** | `Message.create(conversation, senderId, content, now)` với `now = clock.instant()` | Kiểm `content != null && !content.isBlank()` và `countWords(content) <= 1000`. Nếu sai → ném `BusinessException(VALIDATION_FAILED)` kèm `errors[field="content"]`. Ngược lại khởi tạo đối tượng `Message(conversation, senderId, content, sentAt=now, recalled=false)`. | Trả `Message` transient hợp lệ (hoặc ném `400`, rollback sạch). |
| **9. Server — `MessageServiceImpl#send`** | `windowStart = now.minusSeconds(60)`; `count = messageRepository.countRecentBySenderInConversation(conversationId, senderId, windowStart)` | Đếm bằng `sent_at > :windowStart` (loại tin gửi đúng 60 giây trước theo `BR-M16-09`, `SC-M16-004 E7`) dùng chỉ mục `messages(conversation_id, sender_id, sent_at)`. Nếu `count >= 30`: gọi `findOldestSentAtAfter(...)`, tính `retryAfterSeconds = max(1, ceil(60 - elapsed))`, ném `BusinessException(RATE_LIMITED).with("retryAfterSeconds", retryAfterSeconds)`. | Nếu `< 30` → tiếp tục bước lưu; nếu `>= 30` → `429` + `Retry-After`, không ghi DB. |
| **10. Server — `MessageServiceImpl#send`** | `saved = messageRepository.save(message)`; `senderMember.advanceLastRead(saved)`; `memberRepository.findActiveRecipients(conversationId)` | `save` phát `INSERT INTO messages (...) RETURNING id`; `senderMember.advanceLastRead(saved)` đặt `senderMember.lastReadMessage = saved` (chỉ cập nhật khi null hoặc `saved.sentAt >= current.sentAt` — `BR-M16-13`); Hibernate dirty-checking tự phát `UPDATE conversation_members SET last_read_message_id = ? WHERE id = ?` khi flush. Đọc danh sách thành viên `ACTIVE` + thông tin `User`/`Profile` người gửi dựng `MessageView` (`receipt = { status: "SENT", readers: [] }`). | Kết thúc `MessageServiceImpl#send` → Spring proxy **COMMIT** giao dịch PostgreSQL, trả `SendMessageResult`. |
| **10-ERR. Ca lỗi cụ thể ngay sau mutation DB** | Giả lập lỗi DB lúc flush `UPDATE conversation_members` (ví dụ mất kết nối PostgreSQL / `DataAccessException` sau khi đã phát `INSERT INTO messages`) | Vì `INSERT messages` và `UPDATE conversation_members.last_read_message_id` nằm chung một `@Transactional` trên `MessageServiceImpl#send`, Spring đánh dấu **ROLLBACK toàn bộ giao dịch**. Không bản ghi `messages` nào tồn tại, `last_read_message_id` giữ giá trị cũ (`#45`), bước 11 (SSE) **không bao giờ chạy**. | `ApiExceptionHandler#handleUnexpected` trả `500 INTERNAL_SERVER_ERROR` (`ProblemDetail`); FE giữ nguyên `draftText` trong ô nhập và hiện Toast `"Hệ thống đang bận, vui lòng thử lại sau"` + `"Gửi lại"`. |
| **11. Server — `ChatWorkflowServiceImpl#deliverAfterCommit`** *(sau commit)* | `chatRealtime.pushMessage(activeMemberIds, view)` → `sseService.sendToAll(...)`; `chatRealtime.pushRead(activeMemberIds, new ChatReadEvent(convId, senderId, savedId))` → `sseService.sendToAll(...)` | Giao dịch đã commit xong nên người nhận thấy đúng dữ liệu khi tải lại. Đẩy SSE `chat.message` và `chat.read` tới mọi kết nối đang mở của các thành viên `ACTIVE` (không đẩy cho thành viên cũ `LEFT`/`REMOVED`). | Best-effort SSE; lỗi gửi emitter của một tab bị bắt cục bộ, không làm hỏng HTTP `201` của người gửi. |
| **12. Server — `ChatWorkflowServiceImpl#deliverAfterCommit`** *(sau commit)* | Với từng `recipientId` ∈ `eligibleNotificationRecipientIds` (`ACTIVE`, khác `senderId`, `User.status != DELETED`): `muted = muteService.isChatMuted(recipientId, convId)`; `unreadCount = chatQueryService.unreadConversationCount(recipientId)`; `notificationService.pushChatNotification(recipientId, payload)` | Không chèn dòng vào bảng `notifications`, không xếp `notification_emails` (`BR-M16-21`, `ARCH-001 §5.18`). `NotificationService` đẩy `SseMessage("notification.chat", { conversationId, messageId, senderName, preview, unreadConversations, muted })` qua `SseService.send`. | Người nhận đang ở trang khác cập nhật số `MessageIconBadge`; nếu `!muted` và tab không mở đúng `/messages/{convId}` thì `NewMessagePopupHost` hiện `NewMessagePopup` (`SCR-M07-03`). |
| **13. Server → Client (`201 Created`)** | `ChatWorkflowController` trả `ResponseEntity.status(201).body(MessageResponse.from(view))` | `useSendMessageMutation.onSuccess`: xóa `draftText = ""`, xóa `inlineError = null`, chèn/khử trùng `MessageView` theo `id` vào cache `["chat","messages", conversationId]` (khử trùng với SSE `chat.message` nếu SSE tới trước), cuộn xuống cuối danh sách, làm mới `["chat","inbox"]`. | Người gửi thấy bong bóng #46 kèm `"Đã gửi"` và cuộc nhảy lên đầu hộp thư. **Lưu ý mất kết nối sau commit:** nếu mạng đứt giữa bước 10 (đã commit) và bước 13, FE nhận `NETWORK_ERROR` (giữ nháp + Toast `"Gửi lại"`), **không tự suy ra rollback** — khi SSE nối lại hoặc tải lại trang, tin #46 xuất hiện từ DB (`DEC-069`). |

### 2.2 Ranh giới giao dịch, đồng thời và phân biệt lỗi

- **Ranh giới giao dịch:** Duy nhất `MessageServiceImpl#send` gắn `@Transactional`. Toàn bộ ghi bắt buộc (`INSERT messages` + `UPDATE conversation_members.last_read_message_id`) cùng commit hoặc cùng rollback. `ChatWorkflowServiceImpl#sendMessage` không gắn `@Transactional`, gọi `deliverAfterCommit` sau khi `MessageServiceImpl#send` trả về.
- **Từ chối không ghi vs trạng thái đã commit:** Mọi lỗi nghiệp vụ (`400`, `401`, `403`, `404`, `415`, `429`) đều phát sinh **trước bước 10** và **không ghi DB** (no-write rejection). Không có nhánh non-2xx nào commit dữ liệu trong luồng gửi tin.
- **Kiểm soát đồng thời:** Khóa bi quan `SELECT ... FOR UPDATE` trên dòng `conversation_members` của cặp `(conversationId, senderId)` đảm bảo hai request gửi đồng thời từ cùng một người gửi (ví dụ 2 tab) vào cùng một cuộc luôn tuần tự khi đếm 30 tin/60 giây, không vượt hạn mức và không khóa các thành viên khác trong nhóm chat 100 người.

---

## 3. Sơ đồ tuần tự chi tiết

### 3.1 Sơ đồ tuần tự Client (chi tiết)

```mermaid
sequenceDiagram
    autonumber
    actor U as Thành viên (ACT-012 / ACT-007)
    participant Page as ConversationPage
    participant Composer as MessageComposer / ChatComposer
    participant ChatApi as chatApi
    participant Api as apiFetch
    participant Auth as authStore
    participant AppGate as AppGate
    participant Sse as SseProvider
    participant Server as Server

    U->>Composer: Nhập nội dung văn bản / emoji và nhấn Gửi (Enter)
    alt Nội dung rỗng, vượt 1.000 từ hoặc kéo thả tệp/ảnh
        Composer-->>U: Giữ nháp, hiện inlineError (validation-empty / validation-long / file-rejected), không gọi HTTP
    else Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)
        Composer->>Page: onSubmit(draftText)
        Page->>ChatApi: useSendMessageMutation.mutate(conversationId, draftText)
        Note over Page,Composer: Giữ draftText trong state, đặt busy=true khóa nút gửi
        ChatApi->>Api: apiFetch("/conversations/" + id + "/messages", POST, { content })
        Api->>Server: POST /api/v1/conversations/{id}/messages (Bearer JWT, JSON)
        alt 401 TOKEN_EXPIRED
            Server-->>Api: 401 { code: "TOKEN_EXPIRED" }
            Api->>Auth: refreshOnce()
            Auth-->>Api: true (accessToken mới)
            Api->>Server: POST /api/v1/conversations/{id}/messages (Bearer JWT mới)
        end
        alt 201 Created
            Server-->>Api: 201 MessageResponse (#46, receipt SENT)
            Api-->>ChatApi: MessageView
            ChatApi-->>Page: onSuccess(messageView)
            Page->>Composer: Reset draftText="", inlineError=null, busy=false
            Page-->>U: Chèn tin #46 (khử trùng id), hiện "Đã gửi", cuộn xuống cuối, làm mới hộp thư
        else 429 RATE_LIMITED (vượt 30 tin / 60 giây)
            Server-->>Api: 429 ProblemDetail { code: "RATE_LIMITED", retryAfterSeconds }
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError(apiError)
            Page->>Composer: Giữ draftText, hiện inlineError quá nhanh, khóa nút theo retryAfterSeconds
        else 400 VALIDATION_FAILED hoặc 415 UNSUPPORTED_MEDIA_TYPE
            Server-->>Api: 400 / 415 ProblemDetail
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError(apiError)
            Page->>Composer: Giữ draftText, hiện inlineError dưới ô nhập
        else 403 FEATURE_DISABLED hoặc NETWORK_ERROR / 5xx
            Server-->>Api: 403 FEATURE_DISABLED / lỗi mạng
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError(apiError)
            Page-->>U: Giữ draftText, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau" + nút "Gửi lại"
            Note over Page: Nếu đứt mạng sau khi server đã commit, client không tự suy ra rollback mà đồng bộ lại khi tải lại hoặc SSE nối lại
        else 403 FORBIDDEN (1-1 DELETED hoặc thành viên cũ)
            Server-->>Api: 403 { code: "FORBIDDEN", detail }
            Api-->>ChatApi: throw ApiError
            ChatApi-->>Page: onError(apiError) → làm mới conversation, chuyển sang blockedReason
        else 404 NOT_FOUND (người ngoài cuộc)
            Server-->>Api: 404 { code: "NOT_FOUND" }
            Api-->>ChatApi: throw ApiError
            ChatApi-->>Page: Hiện ErrorState "Nội dung không tồn tại"
        else 403 ACCOUNT_BANNED / 503 MAINTENANCE / 401 UNAUTHENTICATED
            Server-->>Api: 403 / 503 / 401 ProblemDetail
            Api-->>AppGate: Mã toàn cục chưa xử lý ở màn hình
            AppGate-->>U: Chuyển /banned, trang bảo trì hoặc mở hộp đăng nhập giữ nháp
        end
    end

    Note over Sse,U: Phía các tab / thành viên khác đang mở SSE (sau commit)
    Server-->>Sse: event: chat.message + chat.read + notification.chat
    Sse-->>Page: Cập nhật danh sách tin (khử trùng id), hộp thư, giữ vị trí + hiện "Tin mới" nếu đang cuộn lên
```

![Sơ đồ tuần tự Client chi tiết — M16 Gửi tin nhắn](diagrams/send-message-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Thành viên (ACT-012 / ACT-007)` → `MessageComposer / ChatComposer` — `Nhập nội dung văn bản / emoji và nhấn Gửi (Enter)`
2. `MessageComposer / ChatComposer` → `Thành viên (ACT-012 / ACT-007)` — `Giữ nháp, hiện inlineError (validation-empty / validation-long / file-rejected), không gọi HTTP` · Nhánh `Nội dung rỗng, vượt 1.000 từ hoặc kéo thả tệp/ảnh`
3. `MessageComposer / ChatComposer` → `ConversationPage` — `onSubmit(draftText)` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)`
4. `ConversationPage` → `chatApi` — `useSendMessageMutation.mutate(conversationId, draftText)`
5. `chatApi` → `apiFetch` — `apiFetch("/conversations/" + id + "/messages", POST, { content })`
   - Ngữ cảnh: `Giữ draftText trong state, đặt busy=true khóa nút gửi`
6. `apiFetch` → `Server` — `POST /api/v1/conversations/{id}/messages (Bearer JWT, JSON)`
7. `Server` → `apiFetch` — `401 { code: "TOKEN_EXPIRED" }` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `401 TOKEN_EXPIRED`
8. `apiFetch` → `authStore` — `refreshOnce()`
9. `authStore` → `apiFetch` — `true (accessToken mới)`
10. `apiFetch` → `Server` — `POST /api/v1/conversations/{id}/messages (Bearer JWT mới)`
11. `Server` → `apiFetch` — `201 MessageResponse (#46, receipt SENT)` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `201 Created`
12. `apiFetch` → `chatApi` — `MessageView`
13. `chatApi` → `ConversationPage` — `onSuccess(messageView)`
14. `ConversationPage` → `MessageComposer / ChatComposer` — `Reset draftText="", inlineError=null, busy=false`
15. `ConversationPage` → `Thành viên (ACT-012 / ACT-007)` — `Chèn tin #46 (khử trùng id), hiện "Đã gửi", cuộn xuống cuối, làm mới hộp thư`
16. `Server` → `apiFetch` — `429 ProblemDetail { code: "RATE_LIMITED", retryAfterSeconds }` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `429 RATE_LIMITED (vượt 30 tin / 60 giây)`
17. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
18. `chatApi` → `ConversationPage` — `onError(apiError)`
19. `ConversationPage` → `MessageComposer / ChatComposer` — `Giữ draftText, hiện inlineError quá nhanh, khóa nút theo retryAfterSeconds`
20. `Server` → `apiFetch` — `400 / 415 ProblemDetail` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `400 VALIDATION_FAILED hoặc 415 UNSUPPORTED_MEDIA_TYPE`
21. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
22. `chatApi` → `ConversationPage` — `onError(apiError)`
23. `ConversationPage` → `MessageComposer / ChatComposer` — `Giữ draftText, hiện inlineError dưới ô nhập`
24. `Server` → `apiFetch` — `403 FEATURE_DISABLED / lỗi mạng` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `403 FEATURE_DISABLED hoặc NETWORK_ERROR / 5xx`
25. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
26. `chatApi` → `ConversationPage` — `onError(apiError)`
27. `ConversationPage` → `Thành viên (ACT-012 / ACT-007)` — `Giữ draftText, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau" + nút "Gửi lại"`
   - Ngữ cảnh: `Nếu đứt mạng sau khi server đã commit, client không tự suy ra rollback mà đồng bộ lại khi tải lại hoặc SSE nối lại`
28. `Server` → `apiFetch` — `403 { code: "FORBIDDEN", detail }` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `403 FORBIDDEN (1-1 DELETED hoặc thành viên cũ)`
29. `apiFetch` → `chatApi` — `throw ApiError`
30. `chatApi` → `ConversationPage` — `onError(apiError) → làm mới conversation, chuyển sang blockedReason`
31. `Server` → `apiFetch` — `404 { code: "NOT_FOUND" }` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `404 NOT_FOUND (người ngoài cuộc)`
32. `apiFetch` → `chatApi` — `throw ApiError`
33. `chatApi` → `ConversationPage` — `Hiện ErrorState "Nội dung không tồn tại"`
34. `Server` → `apiFetch` — `403 / 503 / 401 ProblemDetail` · Nhánh `Nội dung hợp lệ (1..1.000 từ, chỉ văn bản)` → `403 ACCOUNT_BANNED / 503 MAINTENANCE / 401 UNAUTHENTICATED`
35. `apiFetch` → `AppGate` — `Mã toàn cục chưa xử lý ở màn hình`
36. `AppGate` → `Thành viên (ACT-012 / ACT-007)` — `Chuyển /banned, trang bảo trì hoặc mở hộp đăng nhập giữ nháp`
37. `Server` → `SseProvider` — `event: chat.message + chat.read + notification.chat`
   - Ngữ cảnh: `Phía các tab / thành viên khác đang mở SSE (sau commit)`
38. `SseProvider` → `ConversationPage` — `Cập nhật danh sách tin (khử trùng id), hộp thư, giữ vị trí + hiện "Tin mới" nếu đang cuộn lên`

<!-- sequence-steps:end -->

### 3.2 Sơ đồ tuần tự Server (chi tiết)

```mermaid
sequenceDiagram
    autonumber
    participant Filter as RequestGateFilter
    participant Gate as AccountGate
    participant Ctrl as ChatWorkflowController
    participant Switch as FeatureSwitchService
    participant Wf as ChatWorkflowServiceImpl
    participant MsgSvc as MessageServiceImpl
    participant MemberRepo as ConversationMemberRepository
    participant MsgRepo as MessageRepository
    participant MsgEnt as Message
    participant MemberEnt as ConversationMember
    participant Realtime as ChatRealtime
    participant MuteSvc as MuteService
    participant QuerySvc as ChatQueryService
    participant NotiSvc as NotificationService
    participant Sse as SseService

    Filter->>Gate: check(userId, sessionId, path)
    alt Bảo trì, phiên thu hồi hoặc BANNED / ONBOARDING / POLICY
        Gate-->>Filter: GateResult(!ALLOW)
        Note over Filter: ProblemWriter ghi 503 / 401 / 403, dừng request trước controller
    else GateResult(ALLOW, currentRole)
        Gate-->>Filter: GateResult(ALLOW, currentRole)
        Filter->>Ctrl: sendMessage(conversationId, req)
        Ctrl->>Switch: requireOn(CHAT_ENABLED, currentUser)
        alt Cờ tắt và !currentUser.isAdmin()
            Switch-->>Ctrl: throw BusinessException(FEATURE_DISABLED)
            Note over Ctrl: @RestControllerAdvice ApiExceptionHandler trả 403 "Hệ thống đang bận, vui lòng thử lại sau"
        else Cờ bật hoặc ADMIN
            Ctrl->>Wf: sendMessage(senderId, conversationId, req.content())
            Note over Wf: Ngoài @Transactional — ủy quyền giao dịch ghi cho MessageServiceImpl
            Wf->>MsgSvc: send(senderId, conversationId, content)
            Note over MsgSvc: Bắt đầu @Transactional
            MsgSvc->>MemberRepo: findByConversationIdAndUserIdForUpdate(conversationId, senderId)
            alt Không tồn tại bản ghi thành viên (người ngoài cuộc kể cả MOD/ADMIN)
                MemberRepo-->>MsgSvc: Optional.empty()
                MsgSvc-->>Wf: throw BusinessException(NOT_FOUND)
                Note over Ctrl: ApiExceptionHandler trả 404 NOT_FOUND
            else Thành viên cũ (status == LEFT hoặc REMOVED)
                MemberRepo-->>MsgSvc: ConversationMember(LEFT/REMOVED)
                MsgSvc-->>Wf: throw BusinessException(FORBIDDEN)
                Note over Ctrl: ApiExceptionHandler trả 403 FORBIDDEN
            else Thành viên ACTIVE
                MemberRepo-->>MsgSvc: ConversationMember (managed, locked)
                opt Conversation.type == DIRECT
                    MsgSvc->>MemberRepo: findDirectPartnerStatus(conversationId, senderId)
                    MemberRepo-->>MsgSvc: partnerStatus (AccountStatus)
                    alt partnerStatus == DELETED
                        MsgSvc-->>Wf: throw BusinessException(FORBIDDEN)
                    end
                end
                MsgSvc->>MsgEnt: create(conversation, senderId, content, now)
                alt Rỗng hoặc > 1.000 từ
                    MsgEnt-->>MsgSvc: throw BusinessException(VALIDATION_FAILED)
                else Nội dung hợp lệ
                    MsgEnt-->>MsgSvc: Message (transient, recalled=false)
                    MsgSvc->>MsgRepo: countRecentBySenderInConversation(convId, senderId, now - 60s)
                    MsgRepo-->>MsgSvc: recentCount
                    alt recentCount >= 30
                        MsgSvc->>MsgRepo: findOldestSentAtAfter(convId, senderId, now - 60s)
                        MsgRepo-->>MsgSvc: oldestSentAt
                        MsgSvc-->>Wf: throw BusinessException(RATE_LIMITED, retryAfterSeconds)
                    else recentCount < 30 (kể cả biên 29 tin khi tin đúng 60s bị loại)
                        MsgSvc->>MsgRepo: save(message)
                        MsgRepo-->>MsgSvc: savedMessage (id=#46)
                        MsgSvc->>MemberEnt: advanceLastRead(savedMessage)
                        Note over MemberEnt: Managed entity dirty-checking sẽ flush UPDATE last_read_message_id lúc commit
                        MsgSvc->>MemberRepo: findActiveRecipients(conversationId)
                        MemberRepo-->>MsgSvc: activeRecipients (kèm User.status, Profile.avatar)
                        MsgSvc-->>Wf: SendMessageResult (COMMIT giao dịch PostgreSQL)
                        Note over Wf: Giao dịch đã commit — bắt đầu hiệu ứng SSE sau commit
                        Wf->>Realtime: pushMessage(activeMemberIds, messageView)
                        Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.message", messageView))
                        Wf->>Realtime: pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))
                        Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))
                        loop Từng recipientId ACTIVE khác senderId và User.status != DELETED
                            Wf->>MuteSvc: isChatMuted(recipientId, conversationId)
                            MuteSvc-->>Wf: muted (boolean)
                            Wf->>QuerySvc: unreadConversationCount(recipientId)
                            QuerySvc-->>Wf: unreadConversations (long)
                            Wf->>NotiSvc: pushChatNotification(recipientId, ChatNotificationEvent)
                            NotiSvc->>Sse: send(recipientId, SseMessage("notification.chat", payload))
                        end
                        Wf-->>Ctrl: MessageView
                        Ctrl-->>Filter: 201 Created (MessageResponse)
                    end
                end
            end
        end
    end
```

![Sơ đồ tuần tự Server chi tiết — M16 Gửi tin nhắn](diagrams/send-message-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `AccountGate` — `check(userId, sessionId, path)`
2. `AccountGate` → `RequestGateFilter` — `GateResult(!ALLOW)` · Nhánh `Bảo trì, phiên thu hồi hoặc BANNED / ONBOARDING / POLICY`
   - Ngữ cảnh: `ProblemWriter ghi 503 / 401 / 403, dừng request trước controller`
3. `AccountGate` → `RequestGateFilter` — `GateResult(ALLOW, currentRole)` · Nhánh `GateResult(ALLOW, currentRole)`
4. `RequestGateFilter` → `ChatWorkflowController` — `sendMessage(conversationId, req)`
5. `ChatWorkflowController` → `FeatureSwitchService` — `requireOn(CHAT_ENABLED, currentUser)`
6. `FeatureSwitchService` → `ChatWorkflowController` — `throw BusinessException(FEATURE_DISABLED)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ tắt và !currentUser.isAdmin()`
   - Ngữ cảnh: `@RestControllerAdvice ApiExceptionHandler trả 403 "Hệ thống đang bận, vui lòng thử lại sau"`
7. `ChatWorkflowController` → `ChatWorkflowServiceImpl` — `sendMessage(senderId, conversationId, req.content())` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN`
8. `ChatWorkflowServiceImpl` → `MessageServiceImpl` — `send(senderId, conversationId, content)`
   - Ngữ cảnh: `Ngoài @Transactional — ủy quyền giao dịch ghi cho MessageServiceImpl`
9. `MessageServiceImpl` → `ConversationMemberRepository` — `findByConversationIdAndUserIdForUpdate(conversationId, senderId)`
   - Ngữ cảnh: `Bắt đầu @Transactional`
10. `ConversationMemberRepository` → `MessageServiceImpl` — `Optional.empty()` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Không tồn tại bản ghi thành viên (người ngoài cuộc kể cả MOD/ADMIN)`
11. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `throw BusinessException(NOT_FOUND)`
   - Ngữ cảnh: `ApiExceptionHandler trả 404 NOT_FOUND`
12. `ConversationMemberRepository` → `MessageServiceImpl` — `ConversationMember(LEFT/REMOVED)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên cũ (status == LEFT hoặc REMOVED)`
13. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `throw BusinessException(FORBIDDEN)`
   - Ngữ cảnh: `ApiExceptionHandler trả 403 FORBIDDEN`
14. `ConversationMemberRepository` → `MessageServiceImpl` — `ConversationMember (managed, locked)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE`
15. `MessageServiceImpl` → `ConversationMemberRepository` — `findDirectPartnerStatus(conversationId, senderId)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Conversation.type == DIRECT`
16. `ConversationMemberRepository` → `MessageServiceImpl` — `partnerStatus (AccountStatus)`
17. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `throw BusinessException(FORBIDDEN)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Conversation.type == DIRECT` → `partnerStatus == DELETED`
18. `MessageServiceImpl` → `Message` — `create(conversation, senderId, content, now)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE`
19. `Message` → `MessageServiceImpl` — `throw BusinessException(VALIDATION_FAILED)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Rỗng hoặc > 1.000 từ`
20. `Message` → `MessageServiceImpl` — `Message (transient, recalled=false)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Nội dung hợp lệ`
21. `MessageServiceImpl` → `MessageRepository` — `countRecentBySenderInConversation(convId, senderId, now - 60s)`
22. `MessageRepository` → `MessageServiceImpl` — `recentCount`
23. `MessageServiceImpl` → `MessageRepository` — `findOldestSentAtAfter(convId, senderId, now - 60s)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Nội dung hợp lệ` → `recentCount >= 30`
24. `MessageRepository` → `MessageServiceImpl` — `oldestSentAt`
25. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `throw BusinessException(RATE_LIMITED, retryAfterSeconds)`
26. `MessageServiceImpl` → `MessageRepository` — `save(message)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Nội dung hợp lệ` → `recentCount < 30 (kể cả biên 29 tin khi tin đúng 60s bị loại)`
27. `MessageRepository` → `MessageServiceImpl` — `savedMessage (id=#46)`
28. `MessageServiceImpl` → `ConversationMember` — `advanceLastRead(savedMessage)`
29. `MessageServiceImpl` → `ConversationMemberRepository` — `findActiveRecipients(conversationId)`
   - Ngữ cảnh: `Managed entity dirty-checking sẽ flush UPDATE last_read_message_id lúc commit`
30. `ConversationMemberRepository` → `MessageServiceImpl` — `activeRecipients (kèm User.status, Profile.avatar)`
31. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `SendMessageResult (COMMIT giao dịch PostgreSQL)`
32. `ChatWorkflowServiceImpl` → `ChatRealtime` — `pushMessage(activeMemberIds, messageView)`
   - Ngữ cảnh: `Giao dịch đã commit — bắt đầu hiệu ứng SSE sau commit`
33. `ChatRealtime` → `SseService` — `sendToAll(activeMemberIds, SseMessage("chat.message", messageView))`
34. `ChatWorkflowServiceImpl` → `ChatRealtime` — `pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))`
35. `ChatRealtime` → `SseService` — `sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))`
36. `ChatWorkflowServiceImpl` → `MuteService` — `isChatMuted(recipientId, conversationId)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Nội dung hợp lệ` → `recentCount < 30 (kể cả biên 29 tin khi tin đúng 60s bị loại)` → `Từng recipientId ACTIVE khác senderId và User.status != DELETED`
37. `MuteService` → `ChatWorkflowServiceImpl` — `muted (boolean)`
38. `ChatWorkflowServiceImpl` → `ChatQueryService` — `unreadConversationCount(recipientId)`
39. `ChatQueryService` → `ChatWorkflowServiceImpl` — `unreadConversations (long)`
40. `ChatWorkflowServiceImpl` → `NotificationService` — `pushChatNotification(recipientId, ChatNotificationEvent)`
41. `NotificationService` → `SseService` — `send(recipientId, SseMessage("notification.chat", payload))`
42. `ChatWorkflowServiceImpl` → `ChatWorkflowController` — `MessageView` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Thành viên ACTIVE` → `Nội dung hợp lệ` → `recentCount < 30 (kể cả biên 29 tin khi tin đúng 60s bị loại)`
43. `ChatWorkflowController` → `RequestGateFilter` — `201 Created (MessageResponse)`

<!-- sequence-steps:end -->

---

## 4. Ma trận kiểm chứng và điểm mở

### 4.1 Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M16-004`)

| Mã SC & sự kiện / ngoại lệ | Đầu vào tiêu biểu | HTTP status & `code` | Lưu trữ, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M16-004 M1–M2` | `ACT-012` gửi `"Mai ôn thi nhé 😀"` vào `C-AB` (`B` `ACTIVE`, 29 tin trong `(10:00:00, 10:01:00]`) | `201 Created` | Ghi `messages` (#46, `sent_at = 10:01:00`, `is_recalled = false`); `last_read_message_id` của `A = #46`; SSE `chat.message`, `chat.read`, `notification.chat` (không dòng `notifications`, không email); UI xóa nháp, hiện tin #46 kèm `"Đã gửi"`. |
| `SC-M16-004 E1` | Chuỗi trống `""` hoặc `"   "` | Client chặn; gọi API → `400 VALIDATION_FAILED` | Không ghi DB, không SSE; UI giữ nháp, hiện `"Tin nhắn không được để trống."` (`validation-empty`). |
| `SC-M16-004 E2` | Văn bản 1.001 từ | Client chặn; gọi API → `400 VALIDATION_FAILED` | Không ghi DB, không SSE; UI giữ nháp, hiện `"Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại."` + bộ đếm đỏ (`validation-long`). |
| `SC-M16-004 E3` | Kéo thả/gửi ảnh hoặc `bai-tap.pdf` | Client chặn; gửi multipart → `415 UNSUPPORTED_MEDIA_TYPE` | Không ghi DB, không upload Cloudinary, không SSE; UI từ chối tệp (`FR-M16-05.04`). |
| `SC-M16-004 E4` | Tin thứ 31 của `A` trong `C-AB` lúc `10:00:59` (30 tin từ `10:00:00`–`10:00:40`) | `429 RATE_LIMITED` + `Retry-After` | Không ghi DB, không SSE; UI giữ nháp, hiện `"Bạn gửi quá nhanh..."` (`SCR-M16-02--validation`), khóa nút tạm thời. Gửi sang cuộc `C-AC` khác vẫn `201`. |
| `SC-M16-004 E5` | Gửi vào cuộc 1-1 cũ mà `B` đã `DELETED` | `403 FORBIDDEN` | Không ghi DB, không SSE; UI hiện trạng thái `deleted-account` (`"Tài khoản này đã bị xóa nên bạn không gửi tin được."`). |
| `SC-M16-004 E6` | Gửi vào cuộc 1-1 cũ mà `B` đang `BANNED` hoặc `DEACTIVATED` | `201 Created` | Ghi tin #46 bình thường, `last_read_message_id` của `A = #46`; `B` đọc được khi hoạt động trở lại (`SCR-M16-02--banned`). |
| `SC-M16-004 E7` | Tin đúng 1.000 từ tại `10:01:00` (tin đầu ở `10:00:00` đúng 60s trước → còn 29 tin trong cửa sổ) | `201 Created` | Ghi tin #46, tổng trong cửa sổ mới là 30; cập nhật mốc người gửi và đẩy SSE bình thường. |
| `SC-M16-004 E8` | Gửi vào nhóm chat mà thành viên `B` đã `DELETED`/`BANNED`/`DEACTIVATED` | `201 Created` | Ghi tin #46 bình thường; nhóm không bị chặn như 1-1 `DELETED`; `notification.chat` bỏ qua `B` nếu `DELETED`. |
| `SC-M16-004 E9` | Tài khoản người gửi đang `BANNED` | `403 ACCOUNT_BANNED` | Chặn tại `RequestGateFilter`, không ghi DB; `AppGate` chuyển `/banned` (`SCR-SHARED-05`). |
| `SC-M16-004 E10` | `CHAT_ENABLED = OFF`, người gửi là User/Mod/Admin nhóm chat (≠ `ADMIN` hệ thống) | `403 FEATURE_DISABLED` | Không ghi DB, không SSE; UI giữ nháp, hiện Toast `"Hệ thống đang bận, vui lòng thử lại sau"` + `"Gửi lại"`; giữ biểu tượng Tin nhắn/lối vào; bật lại cờ không tự gửi bù. |
| `SC-M16-004 E11` | `ACT-001` Guest (không có phiên đăng nhập) | `401 UNAUTHENTICATED` | Không ghi DB; `AppGate` mở hộp đăng nhập và giữ bản nháp (`Q5`). |
| `SC-M16-004 E12` | `ACT-007` (`ADMIN` hệ thống `ACTIVE` và là thành viên `ACTIVE`) gửi khi `CHAT_ENABLED = OFF` | `201 Created` | `FeatureSwitchService.requireOn` miễn cho `ADMIN`; ghi tin #46 và đẩy SSE bình thường. |
| `SC-M16-004 E13` | `ACT-002` người dùng ngoài cuộc gọi thẳng API `POST /conversations/{id}/messages` | `404 NOT_FOUND` | Không ghi DB, không lộ cuộc tồn tại. |
| `SC-M16-004 E14` | `ACT-014` thành viên cũ (`LEFT`/`REMOVED`) gọi API gửi tin | `403 FORBIDDEN` | Không ghi DB; giữ lịch sử trước `leftAt`; UI khóa ô nhập (`forbidden` / `removed`). |
| `SC-M16-004 E15` | `ACT-008` Mod hệ thống ngoài cuộc gọi API gửi tin | `404 NOT_FOUND` | Không ghi DB, không lộ cuộc tồn tại. |
| `SC-M16-004 E16` | `ACT-007` Admin hệ thống ngoài cuộc (cờ bật hoặc tắt) gọi API gửi tin | `404 NOT_FOUND` | Qua cổng cờ nhưng bị chặn tại kiểm tư cách thành viên, không ghi DB. |

### 4.2 Kiểm chứng mức triển khai (ngoài SC)

| Mã kiểm chứng | Nguồn thiết kế | Kịch bản kỹ thuật | Kết quả kỳ vọng |
|---|---|---|---|
| `IMP-M16-01` | `ARCH-001 §6.6` | Access token hết hạn đúng lúc gửi tin (`401 TOKEN_EXPIRED`) | `apiFetch` gọi `refreshOnce()` qua `navigator.locks("ishare-refresh")` một lần rồi gửi lại `POST`, trả `201` trong suốt với người dùng. |
| `IMP-M16-02` | `ARCH-001 §5.5`, bước `10-ERR` | Lỗi DB lúc flush `UPDATE conversation_members` sau khi đã `INSERT messages` | Toàn bộ giao dịch rollback; không có tin mồ côi trong `messages`, `last_read_message_id` không đổi, không đẩy SSE; FE giữ nháp và hiện Toast lỗi. |
| `IMP-M16-03` | `ARCH-001 §5.5`, `DEC-069` | Mạng client đứt sau khi PostgreSQL đã commit tin #46 nhưng trước khi client nhận `201` | DB vẫn giữ tin #46; FE hiện Toast lỗi mạng, không tự khẳng định rollback; khi SSE nối lại `SseProvider.onReconnect` làm mới `["chat"]` và hiển thị tin #46. |
| `IMP-M16-04` | `GAP-SC-M16-001`, đề xuất thiết kế | Hai tab của cùng người gửi bắn đồng thời tin thứ 30 và 31 trong cùng giây | Khóa `SELECT ... FOR UPDATE` dòng `conversation_members(convId, senderId)` tuần tự hóa 2 giao dịch: 1 request `201`, 1 request `429 RATE_LIMITED`. |
| `IMP-M16-05` | `SC-M16 N3`, Xung đột SC–ARCH #1 | Người nhận đã tắt thông báo cuộc trò chuyện (`MutedConversation`) khi có tin mới tới | Server vẫn đẩy `notification.chat` kèm `muted: true` và `unreadConversations` mới; FE cập nhật số trên `MessageIconBadge` nhưng **không** mở `NewMessagePopup`. |
| `IMP-M16-06` | `ARCH-001 §5.2` | Kiểm ArchUnit chiều phụ thuộc module | `vn.ishare.chat..` không import `vn.ishare.notification..` hay `vn.ishare.workflow..`; không dùng `ApplicationEventPublisher` hay `@Async`. |

### 4.3 Điểm mở và xung đột kiến trúc cần ghi nhận

1. **Xung đột SC–ARCH #1 (`ARCH-001 §5.18, §5.19, §6.9` vs `SC-M16 N3`, `BR-M07-08`):** `ARCH-001 §5.18` ghi chỉ đẩy `notification.chat` khi không tắt thông báo, nhưng `SC-M16 N3` yêu cầu biểu tượng Tin nhắn vẫn đếm số cuộc chưa đọc kể cả khi cuộc bị mute. Đề xuất cập nhật `ARCH-001 §5.18, §6.9`: luôn đẩy `notification.chat` kèm `muted: boolean` để FE tách rõ cập nhật số đếm (luôn chạy) và hiện popup (chỉ khi `!muted` và không đang mở đúng cuộc).
2. **Làm rõ mã lỗi thành viên cũ (`ARCH-001 §5.14`):** Đề xuất bổ sung rõ vào `ARCH-001 §5.14`: người ngoài cuộc → `404 NOT_FOUND`, thành viên cũ (`LEFT`/`REMOVED`) → `403 FORBIDDEN` (khớp `03-rerun-brief.md §3`).
3. **Phụ thuộc DB chờ cập nhật:** Chỉ mục `messages(conversation_id, sender_id, sent_at)` (`downstream-changes.md §1.3`) và đề xuất `UNIQUE(conversation_id, user_id)` trên `conversation_members`.
4. **Cập nhật skeleton FE:** Nâng cấp `ChatComposer` / tạo `MessageComposer` hỗ trợ controlled `value`, đếm 1.000 từ, giữ nháp khi lỗi; điều chỉnh `shared/api.ts` kiểm `meta.handledCodes` trước khi phát lỗi toàn cục (`ARCH-001 §6.5 Q5`).
