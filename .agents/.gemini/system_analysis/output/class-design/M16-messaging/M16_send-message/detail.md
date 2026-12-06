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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Soạn và gửi tin nhắn:** Thành viên (`ACT-012` hoặc `ACT-007` khi cờ tắt) nhập văn bản thuần kèm emoji vào ô `MessageComposer / ChatComposer` trên `SCR-M16-02` rồi bấm nút Gửi hoặc nhấn `Enter`.
2. *(Nhánh dữ liệu không hợp lệ tại client — `SC-M16-004 E1–E3`)* Nếu chuỗi rỗng/toàn khoảng trắng, vượt 1.000 từ hoặc người dùng kéo thả/dán ảnh hay tệp đính kèm, `MessageComposer` chặn ngay ở phía trình duyệt: giữ nguyên `draftText`, hiển thị `inlineError` tương ứng (`validation-empty`, `validation-long` hoặc `file-rejected`) và không phát yêu cầu HTTP.
3. *(Nhánh nội dung hợp lệ 1..1.000 từ, chỉ văn bản)* `MessageComposer` gọi callback `onSubmit(draftText)` chuyển nội dung đã nhập lên trang chủ `ConversationPage`.
4. **Kích hoạt mutation gửi tin:** `ConversationPage` gọi `chatApi.useSendMessageMutation.mutate(conversationId, draftText)`; đồng thời giữ nguyên `draftText` trong state và bật `busy = true` trên ô soạn để tránh bấm gửi lặp.
5. **Ủy thác lớp gọi HTTP dùng chung:** `chatApi` chuyển yêu cầu `POST /conversations/{id}/messages` kèm JSON body `{ content }` xuống `apiFetch` (đánh dấu các mã lỗi màn hình tự xử lý trong `meta.handledCodes`).
6. **Gửi lệnh tạo tin nhắn lên máy chủ:** `apiFetch` gắn `Authorization: Bearer <accessToken>` và `Content-Type: application/json`, gửi `POST /api/v1/conversations/{id}/messages` sang `Server`.
7. *(Nhánh `401 TOKEN_EXPIRED`)* Nếu access token vừa hết hạn 1 giờ, `Server` trả `401` kèm `code: "TOKEN_EXPIRED"`.
8. *(Nhánh `401 TOKEN_EXPIRED`)* `apiFetch` gọi `authStore.refreshOnce()` (bọc trong khóa `navigator.locks("ishare-refresh")`) để xoay vòng refresh cookie xin access token mới.
9. *(Nhánh `401 TOKEN_EXPIRED`)* `authStore` hoàn tất làm mới và trả `true` kèm `accessToken` mới trong bộ nhớ.
10. *(Nhánh `401 TOKEN_EXPIRED`)* `apiFetch` tự động phát lại yêu cầu `POST /api/v1/conversations/{id}/messages` với Bearer JWT mới mà không làm mất `draftText`.
11. *(Nhánh `201 Created`)* `Server` lưu tin `#46`, cập nhật mốc đọc của người gửi, commit giao dịch và trả `201 Created` kèm JSON `MessageResponse` (gồm `id = 46`, `sentAt` UTC, `receipt = { status: "SENT", readers: [] }`).
12. *(Nhánh `201 Created`)* `apiFetch` giải mã JSON thành đối tượng `MessageView` trả về cho `chatApi`.
13. *(Nhánh `201 Created`)* `chatApi` kích hoạt callback `onSuccess(messageView)` trên `ConversationPage`.
14. *(Nhánh `201 Created`)* `ConversationPage` chỉ lúc này mới xóa `draftText = ""`, xóa `inlineError = null` và tắt `busy = false` trên `MessageComposer / ChatComposer`.
15. *(Nhánh `201 Created`)* `ConversationPage` chèn tin `#46` vào cache `["chat","messages", conversationId]` có khử trùng theo `id` (tránh lặp nếu SSE tới trước), hiển thị trạng thái `"Đã gửi"`, cuộn xuống cuối danh sách và làm mới danh sách hộp thư (`["chat","inbox"]`).
16. *(Nhánh `429 RATE_LIMITED` — `SC-M16-004 E4`)* Khi người gửi đã đạt 30 tin trong 60 giây gần nhất của cuộc này, `Server` trả `429` `ProblemDetail` kèm `code: "RATE_LIMITED"` và trường `retryAfterSeconds`.
17. *(Nhánh `429 RATE_LIMITED`)* `apiFetch` đóng gói thành `ApiError` (được màn hình tự xử lý, không chuyển lên `AppGate`) và ném về `chatApi`.
18. *(Nhánh `429 RATE_LIMITED`)* `chatApi` chuyển `apiError` vào callback `onError(apiError)` của `ConversationPage`.
19. *(Nhánh `429 RATE_LIMITED`)* `ConversationPage` giữ nguyên `draftText` trên `MessageComposer`, hiển thị `inlineError` cảnh báo gửi quá nhanh và tạm khóa nút gửi đếm ngược theo `retryAfterSeconds`.
20. *(Nhánh `400 VALIDATION_FAILED` hoặc `415 UNSUPPORTED_MEDIA_TYPE`)* Nếu request gọi thẳng hoặc lệch định dạng bị backend từ chối nội dung/media type, `Server` trả `400` hoặc `415` `ProblemDetail`.
21. *(Nhánh `400` / `415`)* `apiFetch` ném `ApiError` (màn hình tự xử lý) lên `chatApi`.
22. *(Nhánh `400` / `415`)* `chatApi` gọi `onError(apiError)` trên `ConversationPage`.
23. *(Nhánh `400` / `415`)* `ConversationPage` giữ nguyên `draftText` và hiển thị thông báo lỗi `inlineError` ngay dưới ô soạn.
24. *(Nhánh `403 FEATURE_DISABLED`, `NETWORK_ERROR` hoặc `5xx`)* Khi cờ Chat đang tắt với người không phải `ADMIN` (`SC-M16-004 E10`), lỗi hệ thống 5xx hoặc mất kết nối mạng, `Server` (hoặc lớp mạng) trả lỗi tương ứng.
25. *(Nhánh `403 FEATURE_DISABLED` / lỗi mạng / `5xx`)* `apiFetch` ném `ApiError` về `chatApi` để màn hình tự xử lý cục bộ.
26. *(Nhánh `403 FEATURE_DISABLED` / lỗi mạng / `5xx`)* `chatApi` chuyển lỗi cho `ConversationPage.onError(apiError)`.
27. *(Nhánh `403 FEATURE_DISABLED` / lỗi mạng / `5xx`)* `ConversationPage` giữ nguyên `draftText`, hiển thị `Toast` `"Hệ thống đang bận, vui lòng thử lại sau"` kèm nút `"Gửi lại"` thủ công (không tự gửi bù khi bật cờ). Nếu đứt mạng sau khi server đã commit, client không tự suy ra rollback mà đồng bộ lại tin từ DB khi tải lại trang hoặc khi SSE nối lại.
28. *(Nhánh `403 FORBIDDEN` — 1-1 `DELETED` hoặc thành viên cũ)* Khi đối phương 1-1 vừa bị xóa tài khoản hoặc người gửi vừa rời/bị xóa khỏi nhóm, `Server` trả `403` kèm `code: "FORBIDDEN"` và `detail`.
29. *(Nhánh `403 FORBIDDEN`)* `apiFetch` ném `ApiError` lên `chatApi`.
30. *(Nhánh `403 FORBIDDEN`)* `chatApi` báo `onError` để `ConversationPage` nạp lại chi tiết cuộc trò chuyện và chuyển ô soạn sang dòng khóa `blockedReason` tương ứng.
31. *(Nhánh `404 NOT_FOUND` — người ngoài cuộc)* Nếu người gửi không phải thành viên của cuộc trò chuyện (hoặc cuộc không tồn tại), `Server` trả `404` kèm `code: "NOT_FOUND"`.
32. *(Nhánh `404 NOT_FOUND`)* `apiFetch` ném `ApiError(NOT_FOUND)` về `chatApi`.
33. *(Nhánh `404 NOT_FOUND`)* `chatApi` chuyển lỗi về `ConversationPage` để hiển thị màn hình `ErrorState` `"Nội dung không tồn tại"`.
34. *(Nhánh lỗi toàn cục `403 ACCOUNT_BANNED` / `503 MAINTENANCE` / `401 UNAUTHENTICATED`)* Khi tài khoản bị khóa, hệ thống bảo trì hoặc phiên hết hiệu lực, `Server` trả `ProblemDetail` tương ứng.
35. *(Nhánh lỗi toàn cục)* `apiFetch` chuyển mã lỗi chưa được màn hình xử lý sang `AppGate`.
36. *(Nhánh lỗi toàn cục)* `AppGate` điều hướng người dùng tới `/banned`, trang bảo trì, hoặc mở hộp thoại đăng nhập ngay trên trang mà vẫn giữ bản nháp `draftText` (`ARCH-001 §6.5 Q5`).
37. **Nhận sự kiện SSE sau commit ở các tab và thành viên khác:** Sau khi PostgreSQL commit tin `#46`, `Server` đẩy luồng SSE gồm `chat.message`, `chat.read` và `notification.chat` tới `SseProvider` của các tab/thành viên `ACTIVE` đang trực tuyến.
38. **Cập nhật giao diện thời gian thực:** `SseProvider` kích hoạt handler trên `ConversationPage` để chèn tin mới vào danh sách (khử trùng theo `id`), cập nhật snippet hộp thư và số cuộc chưa đọc; nếu người xem đang cuộn lên đọc tin cũ, giữ nguyên vị trí cuộn và bật nút `"Tin mới"` (`JumpToLatest`).

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kiểm tra cổng bảo mật và tài khoản:** `RequestGateFilter` giải mã JWT lấy `userId`, `sessionId` rồi gọi `AccountGate.check(userId, sessionId, path)` để kiểm bảo trì, hiệu lực phiên `sid`, vai trò DB hiện hành và trạng thái tài khoản (`BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`, `DEACTIVATED`/`DELETED`).
2. *(Nhánh cổng từ chối)* Nếu hệ thống bảo trì, phiên đã thu hồi hoặc tài khoản bị khóa/chưa đủ điều kiện, `AccountGate` trả `GateResult(!ALLOW)`; `RequestGateFilter` ghi thẳng `503`/`401`/`403` qua `ProblemWriter` và dừng request trước khi tới controller, không mở giao dịch DB.
3. *(Nhánh cổng cho phép)* `AccountGate` trả `GateResult(ALLOW, currentRole)` để `RequestGateFilter` gắn `CurrentUser` vào `SecurityContext`.
4. **Chuyển yêu cầu vào controller điều phối `workflow`:** `RequestGateFilter` chuyển request `POST /api/v1/conversations/{id}/messages` sang `ChatWorkflowController.sendMessage(conversationId, req)` (Spring MVC đồng thời đảm bảo `Content-Type: application/json`, từ chối `multipart/form-data` bằng `415`).
5. **Kiểm tra công tắc tính năng `CHAT_ENABLED`:** `ChatWorkflowController` gọi `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)` (miễn chặn với `ADMIN` hệ thống).
6. *(Nhánh cờ `CHAT_ENABLED` tắt và không phải `ADMIN`)* `FeatureSwitchService` ném `BusinessException(FEATURE_DISABLED)` kèm thông điệp `"Hệ thống đang bận, vui lòng thử lại sau"`; `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ thành HTTP `403` mà không ghi DB.
7. *(Nhánh cờ bật hoặc `ADMIN`)* `ChatWorkflowController` gọi `ChatWorkflowServiceImpl.sendMessage(senderId, conversationId, req.content())`. Phương thức này **không gắn `@Transactional`** để tách ranh giới commit giao dịch DB khỏi bước đẩy SSE sau commit (`ARCH-001 §5.5`).
8. **Ủy quyền giao dịch ghi cho module `chat`:** `ChatWorkflowServiceImpl` gọi `MessageServiceImpl.send(senderId, conversationId, content)`; Spring proxy mở một giao dịch PostgreSQL (`@Transactional`) cho toàn bộ bước kiểm tra và ghi dữ liệu.
9. **Khóa bi quan bản ghi thành viên người gửi:** `MessageServiceImpl` gọi `ConversationMemberRepository.findByConversationIdAndUserIdForUpdate(conversationId, senderId)` phát sinh `SELECT ... FOR UPDATE` (join `Conversation`) để vừa kiểm tư cách thành viên vừa tuần tự hóa kiểm tra giới hạn 30 tin/60 giây khi cùng người gửi bắn đồng thời từ nhiều tab.
10. *(Nhánh người ngoài cuộc, kể cả `MODERATOR`/`ADMIN` hệ thống)* `ConversationMemberRepository` trả `Optional.empty()` vì người gọi không thuộc cuộc trò chuyện.
11. *(Nhánh người ngoài cuộc)* `MessageServiceImpl` ném `BusinessException(NOT_FOUND)` thoát ra khỏi giao dịch (rollback sạch); `ApiExceptionHandler` trả `404 NOT_FOUND` để không lộ sự tồn tại cuộc trò chuyện.
12. *(Nhánh thành viên cũ `LEFT` hoặc `REMOVED`)* `ConversationMemberRepository` trả bản ghi `ConversationMember` có trạng thái khác `ACTIVE`.
13. *(Nhánh thành viên cũ)* `MessageServiceImpl` ném `BusinessException(FORBIDDEN)` (rollback sạch); `ApiExceptionHandler` trả `403 FORBIDDEN` bảo toàn chế độ chỉ đọc trước `leftAt`.
14. *(Nhánh thành viên `ACTIVE`)* `ConversationMemberRepository` trả entity `ConversationMember` ở trạng thái managed đã khóa hàng kèm `Conversation` được ORM hydrate sẵn.
15. *(Tùy chọn cho cuộc trò chuyện 1-1 — `Conversation.type == DIRECT`)* `MessageServiceImpl` gọi `ConversationMemberRepository.findDirectPartnerStatus(conversationId, senderId)` đọc trạng thái tài khoản (`AccountStatus`) của đối phương (nhánh `GROUP` bỏ qua bước này theo `SC-M16-004 E8`).
16. *(Tùy chọn cho cuộc 1-1)* `ConversationMemberRepository` trả về `partnerStatus` (`ACTIVE`, `BANNED`, `DEACTIVATED` hoặc `DELETED`).
17. *(Nhánh 1-1 với đối phương `DELETED`)* Nếu `partnerStatus == AccountStatus.DELETED`, `MessageServiceImpl` ném `BusinessException(FORBIDDEN)` kèm `"Tài khoản này đã bị xóa nên bạn không gửi tin được."` (`403`, không ghi DB); ngược lại đối phương `BANNED`/`DEACTIVATED` vẫn được phép gửi tiếp (`FR-M16-05.14`).
18. **Kiểm tra bất biến nội dung và khởi tạo thực thể `Message`:** `MessageServiceImpl` gọi factory miền `Message.create(conversation, senderId, content, now)` (với `now = clock.instant()` UTC) để kiểm tra chuỗi không rỗng/không toàn khoảng trắng và số từ nằm trong `1..1.000`.
19. *(Nhánh nội dung rỗng hoặc vượt 1.000 từ)* `Message.create` ném `BusinessException(VALIDATION_FAILED)` (`400`, gắn `field = "content"`), giao dịch rollback sạch.
20. *(Nhánh nội dung hợp lệ)* `Message.create` trả đối tượng `Message` transient hợp lệ với `sentAt = now` và `recalled = false`.
21. **Đếm số tin gửi gần đây trong cửa sổ 60 giây:** `MessageServiceImpl` gọi `MessageRepository.countRecentBySenderInConversation(convId, senderId, now - 60s)` với điều kiện nghiêm ngặt `sent_at > now - 60s` (dùng chỉ mục `messages(conversation_id, sender_id, sent_at)` nên tin gửi đúng 60 giây trước bị loại theo `SC-M16-004 E7`).
22. **Nhận kết quả đếm tần suất:** `MessageRepository` trả về `recentCount`.
23. *(Nhánh vượt giới hạn `recentCount >= 30` — `SC-M16-004 E4`)* `MessageServiceImpl` gọi `MessageRepository.findOldestSentAtAfter(convId, senderId, now - 60s)` để xác định thời điểm tin cũ nhất trong cửa sổ 60 giây hiện hành.
24. *(Nhánh vượt giới hạn)* `MessageRepository` trả về mốc `oldestSentAt`.
25. *(Nhánh vượt giới hạn)* `MessageServiceImpl` tính `retryAfterSeconds = max(1, ceil(60 - elapsed))` rồi ném `BusinessException(RATE_LIMITED, retryAfterSeconds)` (`429 Too Many Requests` kèm header `Retry-After`), không ghi DB.
26. *(Nhánh dưới 30 tin — kể cả biên 29 tin khi tin đúng 60 giây trước vừa hết hạn)* `MessageServiceImpl` gọi `MessageRepository.save(message)` để phát sinh `INSERT INTO messages (...)`.
27. *(Nhánh dưới 30 tin)* `MessageRepository` trả entity `savedMessage` đã được PostgreSQL cấp phát `id = #46`.
28. **Cập nhật mốc đã đọc của chính người gửi:** `MessageServiceImpl` gọi `ConversationMember.advanceLastRead(savedMessage)` trên thực thể managed của người gửi (`FR-M16-07.11`, chỉ tăng đơn điệu không lùi theo `BR-M16-13`); Hibernate dirty-checking sẽ tự phát `UPDATE conversation_members SET last_read_message_id = #46` lúc flush.
29. **Tải danh sách thành viên `ACTIVE` để chuẩn bị dữ liệu SSE:** `MessageServiceImpl` gọi `ConversationMemberRepository.findActiveRecipients(conversationId)` đọc danh sách thành viên `ACTIVE` cùng thông tin chỉ đọc `User.status`, `User.displayName`, `Profile.avatar`.
30. **Nhận tập người nhận hợp lệ:** `ConversationMemberRepository` trả `activeRecipients` để `MessageServiceImpl` dựng `MessageView` (`receipt = { status: "SENT", readers: [] }`), tập `activeMemberIds` và tập `eligibleNotificationRecipientIds` (`ACTIVE`, khác `senderId`, `User.status != DELETED`).
31. **Commit giao dịch PostgreSQL và trả `SendMessageResult`:** Khi thoát `MessageServiceImpl.send`, Spring proxy flush `UPDATE conversation_members` và **COMMIT** nguyên tử cả tin nhắn mới `#46` lẫn mốc đọc người gửi vào PostgreSQL (nếu lỗi ở đây sẽ rollback toàn bộ và không đẩy SSE), rồi trả gói `SendMessageResult` về `ChatWorkflowServiceImpl`.
32. **Đẩy sự kiện `chat.message` sau commit:** `ChatWorkflowServiceImpl` (ngoài giao dịch) gọi `ChatRealtime.pushMessage(activeMemberIds, messageView)` phát tin nhắn mới tới các kết nối đang mở của mọi thành viên `ACTIVE`.
33. **Gửi SSE `chat.message` qua `SseService`:** `ChatRealtime` ủy quyền cho `SseService.sendToAll(activeMemberIds, SseMessage("chat.message", messageView))` gửi best-effort tới mọi tab của các thành viên `ACTIVE` (không đẩy cho thành viên cũ).
34. **Đẩy sự kiện `chat.read` sau commit:** `ChatWorkflowServiceImpl` gọi `ChatRealtime.pushRead(activeMemberIds, ChatReadEvent(convId, senderId, #46))` để đồng bộ mốc đọc mới nhất của người gửi.
35. **Gửi SSE `chat.read` qua `SseService`:** `ChatRealtime` gọi `SseService.sendToAll(activeMemberIds, SseMessage("chat.read", readEvent))`.
36. *(Vòng lặp từng `recipientId` là thành viên `ACTIVE`, khác `senderId` và `User.status != DELETED`)* `ChatWorkflowServiceImpl` gọi `MuteService.isChatMuted(recipientId, conversationId)` (module `notification`) để kiểm tra người nhận có đang tắt thông báo toàn bộ chat hoặc tắt riêng cuộc này không.
37. *(Vòng lặp người nhận M07)* `MuteService` trả cờ `muted` (`boolean`).
38. *(Vòng lặp người nhận M07)* `ChatWorkflowServiceImpl` gọi `ChatQueryService.unreadConversationCount(recipientId)` (không bị chặn bởi cờ `CHAT_ENABLED` theo `FR-M16-15.07`) để lấy tổng số cuộc trò chuyện chưa đọc mới nhất của người nhận.
39. *(Vòng lặp người nhận M07)* `ChatQueryService` trả số nguyên `unreadConversations`.
40. *(Vòng lặp người nhận M07)* `ChatWorkflowServiceImpl` dựng `ChatNotificationEvent` (kèm `unreadConversations` và `muted`) rồi gọi `NotificationService.pushChatNotification(recipientId, event)` — không chèn bảng `notifications`, không gửi email (`BR-M16-21`).
41. *(Vòng lặp người nhận M07)* `NotificationService` gọi `SseService.send(recipientId, SseMessage("notification.chat", payload))` để client cập nhật badge Tin nhắn và chỉ hiện popup khi `!muted` và không đang mở đúng cuộc đó (`SC-M16 N3`).
42. **Trả `MessageView` về controller:** Sau khi hoàn tất phát sự kiện SSE best-effort, `ChatWorkflowServiceImpl` trả `MessageView` về `ChatWorkflowController`.
43. **Phản hồi `201 Created`:** `ChatWorkflowController` chuyển `MessageView` thành `MessageResponse` và trả HTTP `201 Created` qua `RequestGateFilter` về trình duyệt người gửi.

<!-- sequence-steps:authored:end -->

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
