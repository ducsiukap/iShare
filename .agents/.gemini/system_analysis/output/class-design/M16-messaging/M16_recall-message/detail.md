<!-- [Vietnamese Doc] Đặc tả chi tiết thực thi cho biến thể M16_recall-message (Thu hồi tin nhắn). -->

# M16 — Thu hồi tin nhắn (`M16_recall-message`) — Đặc tả chi tiết thực thi

- **Biến thể đã xác nhận:** `M16_recall-message` — Thu hồi tin nhắn của chính mình trong thời hạn tối đa 5 phút (300 giây) cho toàn bộ thành viên của cuộc trò chuyện (1-1 hoặc nhóm chat).
- **Tác nhân chính:** `ACT-012` (Thành viên hiện tại và là người gửi tin nhắn) và `ACT-007` (`ADMIN` hệ thống thỏa mãn điều kiện thành viên hiện tại + người gửi khi cờ `CHAT_ENABLED = OFF`).
- **Điểm kích hoạt:** Actor mở menu `"…"` trên bong bóng tin nhắn của chính mình tại `SCR-M16-02` (`/messages/:id`) và chọn `"Thu hồi"`.
- **Tiền điều kiện:** Actor đang xem cuộc trò chuyện (giai đoạn chung S1/S2 tại [M16_common/detail.md](../M16_common/detail.md)); cổng bảo mật, cờ `CHAT_ENABLED`, tư cách thành viên, quyền sở hữu, trạng thái chưa thu hồi và giới hạn 300 giây đều được kiểm tra lại tại máy chủ.
- **Kết quả nghiệp vụ:** Tin nhắn được đánh dấu xóa mềm (`messages.is_recalled = true`) với `messages.content` gốc được giữ nguyên trong DB nhưng che tuyệt đối với mọi vai trò kể cả `MODERATOR`/`ADMIN` (`BR-M16-12`, `FR-M16-06.07`); mọi thành viên thấy dòng `"Tin nhắn đã bị thu hồi"` tại đúng vị trí và thời điểm cũ; nếu là tin mới nhất, dòng giữ chỗ tiếp tục là tin mới nhất với trạng thái `"Đã gửi"` / avatar đã xem và cập nhật snippet hộp thư; sau khi commit, máy chủ đẩy SSE `chat.recalled` tới các thành viên `ACTIVE`.
- **Baseline nguồn:** `FR-M16` v1.0 (**Đã chốt**), `US-M16` revision 2.3 (**Chờ duyệt**), `SC-M16` v1.5 (**Đang soạn**, `SC-M16-005`), `ARCH-001` v0.5, `CD-M16` v1.0, `DB-M16` v1.0.
- **Liên kết tài liệu:** [M16_common/detail.md](../M16_common/detail.md) · [analysis-design.md](analysis-design.md) · [report.md](report.md).

---

## 1. Hợp đồng yêu cầu, sơ đồ lớp và giao thức truyền tải

### 1.1 Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh / điều kiện | Mã SC / FR / BR | Thao tác phân tích | Kết quả HTTP & hệ quả lưu trữ |
|---|---|---|---|
| Thu hồi tin mới nhất (#50) trong hạn (`20:04:59` hoặc đúng biên `300s` tại `20:05:00`) | `SC-M16-005 M1–M2, E1, E9`; `FR-M16-06.01/.02/.07/.08/.09`, `FR-M16-15.04`, `BR-M16-11`, `BR-M16-12` | `C00`, `A01`–`A04` | `200 OK`; cập nhật `messages.is_recalled = true` (giữ `content` gốc); giữ nguyên `last_read_message_id` & receipt của #50; sau commit đẩy SSE `chat.recalled`; cập nhật snippet hộp thư. |
| Thu hồi tin cũ hơn (#49) chưa phải tin mới nhất (#50), vẫn trong hạn | `SC-M16-005 E5`; `FR-M16-06.01/.02/.07/.08`, `FR-M16-07.08`, `BR-M16-12`, `BR-M16-15` | `C00`, `A01`–`A04` | `200 OK`; `#49` đổi thành placeholder tại chỗ, `#50` vẫn là tin mới nhất và chỉ `#50` mang trạng thái đọc; không đổi snippet hộp thư. |
| Quá 5 phút (`301s`, `20:05:01`) kể cả khi cờ Chat từng tắt trong khoảng đó | `SC-M16-005 E2`; `FR-M16-06.03`, `FR-M16-15.05/.08`, `BR-M16-11`, `BR-M16-23` | `A03` | `403 MESSAGE_RECALL_FORBIDDEN`; không ghi DB, không SSE; UI menu `recall-expired` tắt sẵn hoặc hiện Toast quá hạn nếu sát ranh giới. |
| Không phải người gửi (kể cả Admin nhóm chat) | `SC-M16-005 E3`; `FR-M16-06.04`, `BR-M16-11` | `A03` | `403 MESSAGE_RECALL_FORBIDDEN`; không ghi DB, không SSE; UI không hiển thị menu thu hồi trên tin người khác. |
| Tin nhắn đã bị thu hồi trước đó | `SC-M16-005 E4`; `FR-M16-06.06` | `A03` | `409 CONFLICT`; không ghi DB, không SSE; FE đồng bộ lại bong bóng về trạng thái placeholder. |
| Tài khoản người gọi `BANNED` | `SC-M16-005 E6`; `FR-M16-03.03`, `BR-M16-22` | `C00` (`RequestGateFilter`) | `403 ACCOUNT_BANNED`; `AppGate` chuyển `/banned`. |
| Cờ `CHAT_ENABLED = OFF` và người gọi ≠ `ADMIN` | `SC-M16-005 E7`; `FR-M16-15.01/.05/.06/.08`, `BR-M16-23` | `C00` (`FeatureSwitchService`) | `403 FEATURE_DISABLED` (`"Hệ thống đang bận, vui lòng thử lại sau"`); không ghi DB; hạn 5 phút vẫn trôi thực; bật lại cờ không tự thu hồi bù. |
| Guest chưa đăng nhập hoặc phiên đã thu hồi | `SC-M16-005 E8`; `FR-M16-03.02`, `BR-M16-02` | `C00` (`RequestGateFilter`) | `401 UNAUTHENTICATED`; không ghi DB. |
| Người ngoài cuộc (kể cả `MODERATOR`/`ADMIN` hệ thống) hoặc `messageId` không tồn tại | `SC-M16-005 E10`; `FR-M16-04.08`, `FR-M16-05.06` | `A02` | `404 NOT_FOUND` (không lộ sự tồn tại tin/cuộc); không ghi DB. |
| Thành viên cũ (`LEFT` hoặc `REMOVED`) | `SC-M16-005 E11`; `FR-M16-04.10`, `BR-M16-27` | `A02` | `403 FORBIDDEN`; không ghi DB; lịch sử trước `leftAt` giữ nguyên. |

### 1.2 Biểu đồ lớp Client và Server

#### Biểu đồ lớp Client (dùng chung)

Biến thể `M16_recall-message` tái sử dụng biểu đồ lớp Client chuẩn tại [M16_common/detail.md §4](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung) (`ConversationPage`, `MessageListView`, `MessageBubble`, `Menu`, `ConversationList`, `chatApi`, `apiFetch`, `authStore`, `SseProvider`, `AppGate`).

[![Biểu đồ lớp Client chuẩn (dùng chung M16)](../M16_common/diagrams/client-classes.svg)](../M16_common/diagrams/client-classes.svg)

#### Biểu đồ lớp Server hợp nhất

Luồng thu hồi chỉ chạm module `chat` (tầng 5) và `common` (tầng 1) — không phụ thuộc `notification` hay `workflow`. `MessageServiceImpl#recall` dùng `TransactionTemplate` để commit giao dịch trước rồi mới gọi `ChatRealtime.pushRecalled`.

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
    }

    class SseService {
        <<common.service.interfaces>>
        +sendToAll(userIds: Iterable~Long~, msg: SseMessage): void
    }

    class MessageController {
        <<chat.controller>>
        -featureSwitchService: FeatureSwitchService
        -messageService: MessageService
        +recall(messageId: long): ResponseEntity~MessageRecalledResponse~
    }

    class MessageService {
        <<chat.service.interfaces>>
        +recall(callerId: long, messageId: long): MessageRecalledView
    }

    class MessageServiceImpl {
        <<chat.service.impl>>
        -transactionTemplate: TransactionTemplate
        -messageRepository: MessageRepository
        -memberRepository: ConversationMemberRepository
        -chatRealtime: ChatRealtime
        -clock: Clock
        +recall(callerId: long, messageId: long): MessageRecalledView
    }

    class ChatRealtime {
        <<chat.service>>
        -sseService: SseService
        +pushRecalled(recipientIds: List~Long~, event: MessageRecalledEvent): void
    }

    class ChatErrorCode {
        <<chat.service>>
        +MESSAGE_RECALL_FORBIDDEN
    }

    class MessageRepository {
        <<chat.repository>>
        +findByIdForUpdate(messageId: long): Optional~Message~
    }

    class ConversationMemberRepository {
        <<chat.repository>>
        +findByConversationIdAndUserId(convId: long, userId: long): Optional~ConversationMember~
        +findActiveUserIdsByConversationId(convId: long): List~Long~
    }

    class Conversation {
        <<chat.entity>>
        -id: Long
        -type: ConversationType
    }

    class ConversationMember {
        <<chat.entity>>
        -id: Long
        -conversation: Conversation
        -userId: Long
        -status: ConversationMemberStatus
        -lastReadMessage: Message
        +isActive(): boolean
    }

    class Message {
        <<chat.entity>>
        -id: Long
        -conversation: Conversation
        -senderId: Long
        -content: String
        -sentAt: Instant
        -recalled: boolean
        +recall(callerId: long, now: Instant): void
    }

    RequestGateFilter --> AccountGate
    AccountGateImpl ..|> AccountGate
    MessageController --> FeatureSwitchService
    MessageController --> MessageService
    MessageServiceImpl ..|> MessageService
    MessageServiceImpl --> MessageRepository
    MessageServiceImpl --> ConversationMemberRepository
    MessageServiceImpl --> ChatRealtime
    MessageServiceImpl ..> ChatErrorCode
    ChatRealtime --> SseService
    MessageRepository ..> Message
    ConversationMemberRepository ..> ConversationMember
    Conversation "1" o-- "1..*" ConversationMember : R-M16-02
    Conversation "1" o-- "0..*" Message : R-M16-03
    Message "0..1" <-- "0..*" ConversationMember : R-M16-05
```

![Biểu đồ lớp Server hợp nhất cho M16_recall-message](diagrams/server-classes.svg)

### 1.3 Hợp đồng HTTP, JSON và SSE

#### Request — `POST /api/v1/messages/{id}/recall`

```http
POST /api/v1/messages/50/recall HTTP/1.1
Authorization: Bearer <accessToken>
Accept: application/json
```

#### Response thành công — `200 OK`

```json
{
  "conversationId": 205,
  "messageId": 50,
  "recalled": true
}
```

#### Các mẫu lỗi RFC 9457 (`application/problem+json`)

- **Quá hạn 5 phút hoặc không phải người gửi (`403 Forbidden`):**

```json
{
  "type": "about:blank",
  "title": "Không thể thu hồi tin nhắn",
  "status": 403,
  "detail": "Đã quá 5 phút từ lúc gửi nên không thu hồi được.",
  "instance": "/api/v1/messages/50/recall",
  "code": "MESSAGE_RECALL_FORBIDDEN"
}
```

- **Tin nhắn đã thu hồi trước đó (`409 Conflict`):**

```json
{
  "type": "about:blank",
  "title": "Xung đột trạng thái",
  "status": 409,
  "detail": "Tin nhắn này đã được thu hồi trước đó.",
  "instance": "/api/v1/messages/50/recall",
  "code": "CONFLICT"
}
```

- **Cờ Chat tắt (`403 Forbidden`):**

```json
{
  "type": "about:blank",
  "title": "Tính năng đang tạm tắt",
  "status": 403,
  "detail": "Hệ thống đang bận, vui lòng thử lại sau",
  "instance": "/api/v1/messages/50/recall",
  "code": "FEATURE_DISABLED"
}
```

#### Sự kiện SSE đẩy sau commit (`GET /api/v1/stream`)

- `event: chat.recalled` (tới mọi thành viên `ACTIVE` của cuộc):
  `data`: `{ "conversationId": 205, "messageId": 50 }`

---

## 2. Trình tự thực thi theo thứ tự lời gọi

### 2.1 Bảng thực thi luồng chính và các nhánh lỗi cụ thể

| Thứ tự & chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường và ghi dữ liệu | Kết quả trả về hoặc lỗi |
|---|---|---|---|
| **1. Client — `MessageListView` & `Menu`** | Actor bấm `IconButton` `"…"` trên `MessageBubble` của mình (`mine && !recalled && active`) | Tính `expired = Date.now() - Date.parse(message.sentAt) > 300_000`. Nếu `expired`: mở `Menu` với mục `"Thu hồi"` bị tắt (`aria-disabled="true"`) + ghi chú `"Đã quá 5 phút từ lúc gửi nên không thu hồi được."` (`recall-expired`), **không gọi API**. Nếu chưa hết hạn: bật mục `"Thu hồi"` (`recall-menu`). | Khi Actor bấm `"Thu hồi"` → đóng `Menu`, gọi `ConversationPage.handleRecallMessage(message.id)`. |
| **2. Client — `ConversationPage` → `chatApi` → `apiFetch`** | `recallMutation.mutate(messageId)` → `apiFetch<MessageRecalledResponse>("/messages/" + id + "/recall", { method: "POST" })` | Đặt `recallingMessageId = messageId` để chống bấm lặp. Gắn `Authorization: Bearer <accessToken>`. | Gửi HTTP `POST /api/v1/messages/{id}/recall`. Nếu `401 TOKEN_EXPIRED`, gọi `refreshOnce()` một lần rồi gửi lại. |
| **3. Server — `RequestGateFilter`** | `doFilterInternal` → `accountGate.check(jwt.userId, jwt.sid, "/api/v1/messages/50/recall")` | Kiểm bảo trì (`503`), `sid` còn hiệu lực (`401`), vai trò DB hiện tại, trạng thái `BANNED` (`403 ACCOUNT_BANNED`), `ONBOARDING_REQUIRED`/`POLICY_CONSENT_REQUIRED`. | Nếu `ALLOW` → chuyển sang `MessageController#recall`. |
| **4. Server — `MessageController`** | `recall(messageId)` → `featureSwitchService.requireOn(ConfigSwitchName.CHAT_ENABLED, CurrentUser.require())` | Nếu `CHAT_ENABLED == OFF` và `!currentUser.isAdmin()` → ném `BusinessException(FEATURE_DISABLED, "Hệ thống đang bận, vui lòng thử lại sau")` (`403`). Nếu `ADMIN` hoặc cờ bật → đi tiếp. | Gọi `messageService.recall(currentUser.id(), messageId)`. |
| **5. Server — `MessageServiceImpl#recall`** *(ngoài `@Transactional`)* | `RecallCommitResult res = transactionTemplate.execute(status -> ...)` | Mở giao dịch tường minh qua `TransactionTemplate` để kiểm soát chính xác thời điểm commit trước khi gọi `ChatRealtime` (`ARCH-001 §5.5`). | Bắt đầu giao dịch PostgreSQL. |
| **6. Server — bên trong `TransactionTemplate`** | `msg = messageRepository.findByIdForUpdate(messageId)` (SQL `SELECT ... FOR UPDATE`, join `conversation`); `member = memberRepository.findByConversationIdAndUserId(msg.conversationId, callerId)` | Nếu `msg` rỗng hoặc `member` rỗng (người ngoài cuộc kể cả `MODERATOR`/`ADMIN`) → ném `BusinessException(NOT_FOUND)` (`404`, không lộ tồn tại tin/cuộc). Nếu `!member.isActive()` (`LEFT`/`REMOVED`) → ném `BusinessException(FORBIDDEN)` (`403`, thành viên cũ). | Có `Message` managed (đã khóa dòng) và `ConversationMember` `ACTIVE`. |
| **7. Server — `Message#recall`** *(bên trong `TransactionTemplate`)* | `msg.recall(callerId, clock.instant())` | (a) `!msg.senderId.equals(callerId)` → ném `BusinessException(MESSAGE_RECALL_FORBIDDEN)` (`403`, kể cả Admin nhóm chat); (b) `msg.isRecalled()` → ném `BusinessException(CONFLICT)` (`409`, thu hồi lặp); (c) `Duration.between(msg.sentAt, now).compareTo(Duration.ofSeconds(300)) > 0` → ném `BusinessException(MESSAGE_RECALL_FORBIDDEN)` (`403`, đúng 300s vẫn hợp lệ theo `SC-M16-005 E1`). Nếu hợp lệ: đặt `this.recalled = true`, **giữ nguyên `this.content`**. | Hibernate dirty-checking tự phát `UPDATE messages SET is_recalled = true WHERE id = ?` khi giao dịch kết thúc. Không đụng tới `conversation_members.last_read_message_id`. |
| **8. Server — kết thúc `TransactionTemplate`** | `activeMemberIds = memberRepository.findActiveUserIdsByConversationId(convId)`; trả `RecallCommitResult(convId, messageId, activeMemberIds)` | Spring `TransactionTemplate` thực hiện **COMMIT** giao dịch PostgreSQL. | Dữ liệu `is_recalled = true` đã bền vững trong DB. |
| **8-ERR. Ca lỗi cụ thể ngay sau mutation DB** | Giả lập lỗi DB lúc commit `UPDATE messages SET is_recalled = true` (ví dụ `DataAccessException` / timeout kết nối DB ngay tại bước flush) | `TransactionTemplate` thực hiện **ROLLBACK** toàn bộ giao dịch; bản ghi `messages` vẫn giữ `is_recalled = false`, `content` giữ nguyên; bước 9 (`ChatRealtime.pushRecalled`) **không được gọi**. | `ApiExceptionHandler#handleUnexpected` trả `500 INTERNAL_SERVER_ERROR`; FE giữ nguyên bong bóng tin cũ, đặt lại `recallingMessageId = null`, hiện Toast lỗi. |
| **9. Server — `MessageServiceImpl#recall`** *(sau commit)* | `chatRealtime.pushRecalled(res.activeMemberIds(), new MessageRecalledEvent(res.conversationId(), res.messageId()))` → `sseService.sendToAll(...)` | Chỉ đẩy tới thành viên `ACTIVE` (không đẩy cho thành viên cũ `LEFT`/`REMOVED`). Không gọi `notification` (`FR-M16-06`). | Best-effort SSE; lỗi một emitter không ảnh hưởng kết quả `200 OK`. |
| **10. Server → Client (`200 OK`)** | `MessageController` trả `200 OK` `{ conversationId, messageId, recalled: true }` | `useRecallMessageMutation.onSuccess`: cập nhật tin `messageId` trong cache `["chat","messages", convId]` thành `{ content: null, recalled: true }` (giữ nguyên vị trí, `sentAt` và `receipt` nếu là tin mới nhất); nếu là tin mới nhất, cập nhật snippet dòng hộp thư thành `"Tin nhắn đã bị thu hồi"`. | Bong bóng đổi ngay thành khung nét đứt `"Tin nhắn đã bị thu hồi"`, nút `"…"` biến mất. **Lưu ý mất kết nối sau commit:** nếu mạng đứt giữa bước 8 và bước 10, DB đã giữ `is_recalled = true`; FE không tự suy ra rollback và sẽ đồng bộ sang placeholder khi SSE nối lại hoặc tải lại trang (`DEC-069`). |

### 2.2 Ranh giới giao dịch, đồng thời và phân biệt lỗi

- **Ranh giới giao dịch:** `TransactionTemplate` trong `MessageServiceImpl#recall` bọc đúng vùng đọc khóa + kiểm bất biến + dirty-checking flush `messages.is_recalled = true`. `ChatRealtime.pushRecalled` chạy hoàn toàn ngoài giao dịch sau khi commit thành công.
- **Từ chối không ghi:** Mọi nhánh `401`, `403`, `404`, `409` đều kết thúc trước bước commit và không tạo thay đổi DB.
- **Đồng thời:** Khóa bi quan `SELECT ... FOR UPDATE` trên bản ghi `messages(id)` bảo đảm hai yêu cầu thu hồi đồng thời vào cùng một tin chỉ có 1 yêu cầu thành công (`200 OK`), yêu cầu còn lại nhận `409 CONFLICT` (`SC-M16-005 E4`).

---

## 3. Sơ đồ tuần tự chi tiết

### 3.1 Sơ đồ tuần tự Client (chi tiết)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người gửi (ACT-012 / ACT-007)
    participant Bubble as MessageBubble / Menu
    participant Page as ConversationPage
    participant ChatApi as chatApi
    participant Api as apiFetch
    participant Auth as authStore
    participant AppGate as AppGate
    participant Sse as SseProvider
    participant Server as Server

    U->>Bubble: Bấm nút "..." trên tin nhắn của mình
    alt Đã quá 5 phút (Date.now() - sentAt > 300000ms)
        Bubble-->>U: Mở Menu với "Thu hồi" tắt (aria-disabled) + "Đã quá 5 phút từ lúc gửi nên không thu hồi được." (recall-expired)
    else Trong hạn <= 5 phút (recall-menu)
        Bubble-->>U: Mở Menu với mục "Thu hồi" đang bật
        U->>Bubble: Chọn "Thu hồi" (trực tiếp, không hộp xác nhận)
        Bubble->>Page: onRecall(messageId)
        Note over Page: Đóng Menu, đặt recallingMessageId=messageId chống bấm lặp
        Page->>ChatApi: useRecallMessageMutation.mutate(messageId)
        ChatApi->>Api: apiFetch("/messages/" + messageId + "/recall", POST)
        Api->>Server: POST /api/v1/messages/{id}/recall (Bearer JWT)
        alt 401 TOKEN_EXPIRED
            Server-->>Api: 401 { code: "TOKEN_EXPIRED" }
            Api->>Auth: refreshOnce()
            Auth-->>Api: true (accessToken mới)
            Api->>Server: POST /api/v1/messages/{id}/recall (Bearer JWT mới)
        end
        alt 200 OK
            Server-->>Api: 200 { conversationId, messageId, recalled: true }
            Api-->>ChatApi: MessageRecalledResponse
            ChatApi-->>Page: onSuccess(res)
            Page-->>U: Đổi tin thành "Tin nhắn đã bị thu hồi" (giữ vị trí, giờ, receipt tin cuối), cập nhật hộp thư nếu là tin mới nhất
        else 403 MESSAGE_RECALL_FORBIDDEN (quá 300s sát mốc hoặc không phải người gửi)
            Server-->>Api: 403 { code: "MESSAGE_RECALL_FORBIDDEN", detail }
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError → giữ nguyên bong bóng, hiện Toast lỗi quá hạn / không có quyền
        else 409 CONFLICT (tin đã thu hồi từ tab khác)
            Server-->>Api: 409 { code: "CONFLICT" }
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError → cập nhật bong bóng thành placeholder và làm mới cache
        else 403 FEATURE_DISABLED hoặc NETWORK_ERROR / 5xx
            Server-->>Api: 403 FEATURE_DISABLED / lỗi mạng
            Api-->>ChatApi: throw ApiError (handled by screen)
            ChatApi-->>Page: onError → giữ nguyên bong bóng, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau"
            Note over Page: Nếu đứt mạng sau commit, SSE nối lại hoặc tải lại sẽ đồng bộ placeholder từ DB
        else 403 FORBIDDEN (thành viên cũ) / 404 NOT_FOUND (người ngoài cuộc)
            Server-->>Api: 403 / 404 ProblemDetail
            Api-->>ChatApi: throw ApiError
            ChatApi-->>Page: Làm mới trạng thái chỉ đọc hoặc hiện ErrorState "Nội dung không tồn tại"
        else 403 ACCOUNT_BANNED / 503 MAINTENANCE / 401 UNAUTHENTICATED
            Server-->>Api: 403 / 503 / 401 ProblemDetail
            Api-->>AppGate: Mã toàn cục chưa xử lý ở màn hình
            AppGate-->>U: Điều hướng /banned, trang bảo trì hoặc mở hộp đăng nhập
        end
    end

    Note over Sse,U: Phía các tab và thành viên ACTIVE khác (sau commit)
    Server-->>Sse: event: chat.recalled { conversationId, messageId }
    Sse-->>Page: Đổi tin messageId thành "Tin nhắn đã bị thu hồi" ngay lập tức, giữ receipt tin cuối, cập nhật hộp thư nếu là tin mới nhất
```

![Sơ đồ tuần tự Client chi tiết — M16 Thu hồi tin nhắn](diagrams/recall-message-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người gửi (ACT-012 / ACT-007)` → `MessageBubble / Menu` — `Bấm nút "..." trên tin nhắn của mình`
2. `MessageBubble / Menu` → `Người gửi (ACT-012 / ACT-007)` — `Mở Menu với "Thu hồi" tắt (aria-disabled) + "Đã quá 5 phút từ lúc gửi nên không thu hồi được." (recall-expired)` · Nhánh `Đã quá 5 phút (Date.now() - sentAt > 300000ms)`
3. `MessageBubble / Menu` → `Người gửi (ACT-012 / ACT-007)` — `Mở Menu với mục "Thu hồi" đang bật` · Nhánh `Trong hạn <= 5 phút (recall-menu)`
4. `Người gửi (ACT-012 / ACT-007)` → `MessageBubble / Menu` — `Chọn "Thu hồi" (trực tiếp, không hộp xác nhận)`
5. `MessageBubble / Menu` → `ConversationPage` — `onRecall(messageId)`
6. `ConversationPage` → `chatApi` — `useRecallMessageMutation.mutate(messageId)`
   - Ngữ cảnh: `Đóng Menu, đặt recallingMessageId=messageId chống bấm lặp`
7. `chatApi` → `apiFetch` — `apiFetch("/messages/" + messageId + "/recall", POST)`
8. `apiFetch` → `Server` — `POST /api/v1/messages/{id}/recall (Bearer JWT)`
9. `Server` → `apiFetch` — `401 { code: "TOKEN_EXPIRED" }` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `401 TOKEN_EXPIRED`
10. `apiFetch` → `authStore` — `refreshOnce()`
11. `authStore` → `apiFetch` — `true (accessToken mới)`
12. `apiFetch` → `Server` — `POST /api/v1/messages/{id}/recall (Bearer JWT mới)`
13. `Server` → `apiFetch` — `200 { conversationId, messageId, recalled: true }` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `200 OK`
14. `apiFetch` → `chatApi` — `MessageRecalledResponse`
15. `chatApi` → `ConversationPage` — `onSuccess(res)`
16. `ConversationPage` → `Người gửi (ACT-012 / ACT-007)` — `Đổi tin thành "Tin nhắn đã bị thu hồi" (giữ vị trí, giờ, receipt tin cuối), cập nhật hộp thư nếu là tin mới nhất`
17. `Server` → `apiFetch` — `403 { code: "MESSAGE_RECALL_FORBIDDEN", detail }` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `403 MESSAGE_RECALL_FORBIDDEN (quá 300s sát mốc hoặc không phải người gửi)`
18. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
19. `chatApi` → `ConversationPage` — `onError → giữ nguyên bong bóng, hiện Toast lỗi quá hạn / không có quyền`
20. `Server` → `apiFetch` — `409 { code: "CONFLICT" }` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `409 CONFLICT (tin đã thu hồi từ tab khác)`
21. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
22. `chatApi` → `ConversationPage` — `onError → cập nhật bong bóng thành placeholder và làm mới cache`
23. `Server` → `apiFetch` — `403 FEATURE_DISABLED / lỗi mạng` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `403 FEATURE_DISABLED hoặc NETWORK_ERROR / 5xx`
24. `apiFetch` → `chatApi` — `throw ApiError (handled by screen)`
25. `chatApi` → `ConversationPage` — `onError → giữ nguyên bong bóng, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau"`
   - Ngữ cảnh: `Nếu đứt mạng sau commit, SSE nối lại hoặc tải lại sẽ đồng bộ placeholder từ DB`
26. `Server` → `apiFetch` — `403 / 404 ProblemDetail` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `403 FORBIDDEN (thành viên cũ) / 404 NOT_FOUND (người ngoài cuộc)`
27. `apiFetch` → `chatApi` — `throw ApiError`
28. `chatApi` → `ConversationPage` — `Làm mới trạng thái chỉ đọc hoặc hiện ErrorState "Nội dung không tồn tại"`
29. `Server` → `apiFetch` — `403 / 503 / 401 ProblemDetail` · Nhánh `Trong hạn <= 5 phút (recall-menu)` → `403 ACCOUNT_BANNED / 503 MAINTENANCE / 401 UNAUTHENTICATED`
30. `apiFetch` → `AppGate` — `Mã toàn cục chưa xử lý ở màn hình`
31. `AppGate` → `Người gửi (ACT-012 / ACT-007)` — `Điều hướng /banned, trang bảo trì hoặc mở hộp đăng nhập`
32. `Server` → `SseProvider` — `event: chat.recalled { conversationId, messageId }`
   - Ngữ cảnh: `Phía các tab và thành viên ACTIVE khác (sau commit)`
33. `SseProvider` → `ConversationPage` — `Đổi tin messageId thành "Tin nhắn đã bị thu hồi" ngay lập tức, giữ receipt tin cuối, cập nhật hộp thư nếu là tin mới nhất`

<!-- sequence-steps:end -->

### 3.2 Sơ đồ tuần tự Server (chi tiết)

```mermaid
sequenceDiagram
    autonumber
    participant Filter as RequestGateFilter
    participant Gate as AccountGate
    participant Ctrl as MessageController
    participant Switch as FeatureSwitchService
    participant MsgSvc as MessageServiceImpl
    participant Tx as TransactionTemplate
    participant MsgRepo as MessageRepository
    participant MemberRepo as ConversationMemberRepository
    participant MsgEnt as Message
    participant Realtime as ChatRealtime
    participant Sse as SseService

    Filter->>Gate: check(userId, sessionId, path)
    alt Bảo trì, phiên thu hồi hoặc BANNED / ONBOARDING / POLICY
        Gate-->>Filter: GateResult(!ALLOW)
        Note over Filter: ProblemWriter trả 503 / 401 / 403, dừng trước controller
    else GateResult(ALLOW, currentRole)
        Gate-->>Filter: GateResult(ALLOW, currentRole)
        Filter->>Ctrl: recall(messageId)
        Ctrl->>Switch: requireOn(CHAT_ENABLED, currentUser)
        alt Cờ tắt và !currentUser.isAdmin()
            Switch-->>Ctrl: throw BusinessException(FEATURE_DISABLED)
            Note over Ctrl: ApiExceptionHandler trả 403 "Hệ thống đang bận, vui lòng thử lại sau"
        else Cờ bật hoặc ADMIN
            Ctrl->>MsgSvc: recall(callerId, messageId)
            MsgSvc->>Tx: execute(TransactionCallback)
            Note over Tx: Bắt đầu giao dịch PostgreSQL
            Tx->>MsgRepo: findByIdForUpdate(messageId)
            alt Không tồn tại tin nhắn
                MsgRepo-->>Tx: Optional.empty()
                Tx-->>MsgSvc: throw BusinessException(NOT_FOUND)
                Note over Ctrl: ApiExceptionHandler trả 404 NOT_FOUND
            else Tìm thấy Message (managed, locked)
                MsgRepo-->>Tx: Message (id=#50, conversationId)
                Tx->>MemberRepo: findByConversationIdAndUserId(conversationId, callerId)
                alt Không có bản ghi thành viên (người ngoài cuộc kể cả MOD/ADMIN)
                    MemberRepo-->>Tx: Optional.empty()
                    Tx-->>MsgSvc: throw BusinessException(NOT_FOUND)
                else Thành viên cũ (LEFT / REMOVED)
                    MemberRepo-->>Tx: ConversationMember(LEFT/REMOVED)
                    Tx-->>MsgSvc: throw BusinessException(FORBIDDEN)
                else Thành viên ACTIVE
                    MemberRepo-->>Tx: ConversationMember(ACTIVE)
                    Tx->>MsgEnt: recall(callerId, clock.instant())
                    alt Không phải senderId (kể cả Admin nhóm chat)
                        MsgEnt-->>Tx: throw BusinessException(MESSAGE_RECALL_FORBIDDEN)
                    else Đã thu hồi trước đó (isRecalled == true)
                        MsgEnt-->>Tx: throw BusinessException(CONFLICT)
                    else Quá 300 giây (now - sentAt > 300s)
                        MsgEnt-->>Tx: throw BusinessException(MESSAGE_RECALL_FORBIDDEN)
                    else Hợp lệ (đúng sender, chưa thu hồi, elapsed <= 300s)
                        Note over MsgEnt: Đặt isRecalled=true, giữ nguyên content gốc, không sửa last_read_message_id
                        MsgEnt-->>Tx: void (dirty-checking đánh dấu UPDATE)
                        Tx->>MemberRepo: findActiveUserIdsByConversationId(conversationId)
                        MemberRepo-->>Tx: activeMemberIds
                        Tx-->>MsgSvc: RecallCommitResult (Flush UPDATE & COMMIT giao dịch)
                        Note over MsgSvc: Giao dịch đã commit — bắt đầu đẩy SSE sau commit
                        MsgSvc->>Realtime: pushRecalled(activeMemberIds, MessageRecalledEvent(convId, messageId))
                        Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.recalled", event))
                        MsgSvc-->>Ctrl: MessageRecalledView(convId, messageId, true)
                        Ctrl-->>Filter: 200 OK (MessageRecalledResponse)
                    end
                end
            end
        end
    end
```

![Sơ đồ tuần tự Server chi tiết — M16 Thu hồi tin nhắn](diagrams/recall-message-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `AccountGate` — `check(userId, sessionId, path)`
2. `AccountGate` → `RequestGateFilter` — `GateResult(!ALLOW)` · Nhánh `Bảo trì, phiên thu hồi hoặc BANNED / ONBOARDING / POLICY`
   - Ngữ cảnh: `ProblemWriter trả 503 / 401 / 403, dừng trước controller`
3. `AccountGate` → `RequestGateFilter` — `GateResult(ALLOW, currentRole)` · Nhánh `GateResult(ALLOW, currentRole)`
4. `RequestGateFilter` → `MessageController` — `recall(messageId)`
5. `MessageController` → `FeatureSwitchService` — `requireOn(CHAT_ENABLED, currentUser)`
6. `FeatureSwitchService` → `MessageController` — `throw BusinessException(FEATURE_DISABLED)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ tắt và !currentUser.isAdmin()`
   - Ngữ cảnh: `ApiExceptionHandler trả 403 "Hệ thống đang bận, vui lòng thử lại sau"`
7. `MessageController` → `MessageServiceImpl` — `recall(callerId, messageId)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN`
8. `MessageServiceImpl` → `TransactionTemplate` — `execute(TransactionCallback)`
9. `TransactionTemplate` → `MessageRepository` — `findByIdForUpdate(messageId)`
   - Ngữ cảnh: `Bắt đầu giao dịch PostgreSQL`
10. `MessageRepository` → `TransactionTemplate` — `Optional.empty()` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Không tồn tại tin nhắn`
11. `TransactionTemplate` → `MessageServiceImpl` — `throw BusinessException(NOT_FOUND)`
   - Ngữ cảnh: `ApiExceptionHandler trả 404 NOT_FOUND`
12. `MessageRepository` → `TransactionTemplate` — `Message (id=#50, conversationId)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)`
13. `TransactionTemplate` → `ConversationMemberRepository` — `findByConversationIdAndUserId(conversationId, callerId)`
14. `ConversationMemberRepository` → `TransactionTemplate` — `Optional.empty()` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Không có bản ghi thành viên (người ngoài cuộc kể cả MOD/ADMIN)`
15. `TransactionTemplate` → `MessageServiceImpl` — `throw BusinessException(NOT_FOUND)`
16. `ConversationMemberRepository` → `TransactionTemplate` — `ConversationMember(LEFT/REMOVED)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên cũ (LEFT / REMOVED)`
17. `TransactionTemplate` → `MessageServiceImpl` — `throw BusinessException(FORBIDDEN)`
18. `ConversationMemberRepository` → `TransactionTemplate` — `ConversationMember(ACTIVE)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên ACTIVE`
19. `TransactionTemplate` → `Message` — `recall(callerId, clock.instant())`
20. `Message` → `TransactionTemplate` — `throw BusinessException(MESSAGE_RECALL_FORBIDDEN)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên ACTIVE` → `Không phải senderId (kể cả Admin nhóm chat)`
21. `Message` → `TransactionTemplate` — `throw BusinessException(CONFLICT)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên ACTIVE` → `Đã thu hồi trước đó (isRecalled == true)`
22. `Message` → `TransactionTemplate` — `throw BusinessException(MESSAGE_RECALL_FORBIDDEN)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên ACTIVE` → `Quá 300 giây (now - sentAt > 300s)`
23. `Message` → `TransactionTemplate` — `void (dirty-checking đánh dấu UPDATE)` · Nhánh `GateResult(ALLOW, currentRole)` → `Cờ bật hoặc ADMIN` → `Tìm thấy Message (managed, locked)` → `Thành viên ACTIVE` → `Hợp lệ (đúng sender, chưa thu hồi, elapsed <= 300s)`
   - Ngữ cảnh: `Đặt isRecalled=true, giữ nguyên content gốc, không sửa last_read_message_id`
24. `TransactionTemplate` → `ConversationMemberRepository` — `findActiveUserIdsByConversationId(conversationId)`
25. `ConversationMemberRepository` → `TransactionTemplate` — `activeMemberIds`
26. `TransactionTemplate` → `MessageServiceImpl` — `RecallCommitResult (Flush UPDATE & COMMIT giao dịch)`
27. `MessageServiceImpl` → `ChatRealtime` — `pushRecalled(activeMemberIds, MessageRecalledEvent(convId, messageId))`
   - Ngữ cảnh: `Giao dịch đã commit — bắt đầu đẩy SSE sau commit`
28. `ChatRealtime` → `SseService` — `sendToAll(activeMemberIds, SseMessage("chat.recalled", event))`
29. `MessageServiceImpl` → `MessageController` — `MessageRecalledView(convId, messageId, true)`
30. `MessageController` → `RequestGateFilter` — `200 OK (MessageRecalledResponse)`

<!-- sequence-steps:end -->

---

## 4. Ma trận kiểm chứng và điểm mở

### 4.1 Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M16-005`)

| Mã SC & sự kiện / ngoại lệ | Đầu vào tiêu biểu | HTTP status & `code` | Lưu trữ, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M16-005 M1–M2` | `ACT-012` `A` thu hồi tin mới nhất #50 của mình trong `G50` (gửi `20:00:00`, thu hồi `20:04:59`; `B` đã đọc #50) | `200 OK` | `messages.is_recalled = true`, `content` gốc giữ nguyên trong DB nhưng không trả ra API; SSE `chat.recalled` tới mọi thành viên `ACTIVE`; tin #50 đổi thành `"Tin nhắn đã bị thu hồi"` tại chỗ, vẫn là tin mới nhất và giữ trạng thái `"Đã xem"` (avatar `B`); hộp thư đổi snippet thành `"Tin nhắn đã bị thu hồi"`. |
| `SC-M16-005 E1` | Thu hồi #50 tại đúng `20:05:00` (tròn `300s` từ `20:00:00`) | `200 OK` | Thu hồi thành công tại ranh giới đúng 5 phút; hành vi giống `M2`. |
| `SC-M16-005 E2` | Thu hồi #50 tại `20:05:01` (`301s`), kể cả trường hợp cờ Chat từng tắt rồi bật lại sau khi hết hạn | `403 MESSAGE_RECALL_FORBIDDEN` | Không ghi DB, không SSE; `is_recalled` giữ `false`; UI menu `recall-expired` tắt sẵn hoặc hiện Toast quá hạn nếu sát mốc. |
| `SC-M16-005 E3` | `A` (kể cả khi `A` là Admin nhóm chat) cố thu hồi tin #50 do `B` gửi | `403 MESSAGE_RECALL_FORBIDDEN` | Không ghi DB, không SSE; nội dung và cờ giữ nguyên. |
| `SC-M16-005 E4` | `A` thu hồi lặp lại tin #50 vốn đã `is_recalled = true` | `409 CONFLICT` | Không ghi DB, không đẩy SSE lặp; #50 vẫn là placeholder và giữ gốc trong DB; FE đồng bộ hiển thị placeholder. |
| `SC-M16-005 E5` | `A` thu hồi tin cũ #49 (`20:00:00`, thu hồi `20:04:59`) khi cuộc đã có tin mới nhất #50 (`20:01:00`) | `200 OK` | `#49` đổi thành placeholder tại chỗ, không có trạng thái đọc; `#50` tiếp tục là tin mới nhất mang trạng thái đọc (`FR-M16-07.08`); snippet hộp thư giữ tin #50. |
| `SC-M16-005 E6` | Tài khoản `A` đang `BANNED` | `403 ACCOUNT_BANNED` | Chặn tại `RequestGateFilter`, không ghi DB; `AppGate` chuyển `/banned`. |
| `SC-M16-005 E7` | `CHAT_ENABLED = OFF`, `A` ≠ `ADMIN` hệ thống (kể cả Admin nhóm chat) | `403 FEATURE_DISABLED` | Không ghi DB, không SSE; hiện Toast `"Hệ thống đang bận, vui lòng thử lại sau"`; đồng hồ 5 phút tiếp tục trôi (`FR-M16-15.08`), bật lại cờ không thu hồi bù. |
| `SC-M16-005 E8` | `ACT-001` Guest | `401 UNAUTHENTICATED` | Không ghi DB; yêu cầu đăng nhập. |
| `SC-M16-005 E9` | `ACT-007` (`ADMIN` hệ thống là thành viên `ACTIVE` + người gửi) thu hồi khi `CHAT_ENABLED = OFF` | `200 OK` | Đi qua cổng cờ, vẫn kiểm đầy đủ quyền sở hữu/300s; ghi `is_recalled = true` và đẩy SSE `chat.recalled`. |
| `SC-M16-005 E10` | `ACT-002` người ngoài cuộc (hoặc `MODERATOR`/`ADMIN` ngoài cuộc) gọi API thu hồi | `404 NOT_FOUND` | Không ghi DB, không lộ tồn tại tin nhắn/cuộc trò chuyện. |
| `SC-M16-005 E11` | `ACT-014` thành viên cũ (`LEFT`/`REMOVED`) gọi API thu hồi tin cũ của mình trong hạn | `403 FORBIDDEN` | Không ghi DB; cựu chỉ đọc lịch sử trước `leftAt`. |

### 4.2 Kiểm chứng mức triển khai (ngoài SC)

| Mã kiểm chứng | Nguồn thiết kế | Kịch bản kỹ thuật | Kết quả kỳ vọng |
|---|---|---|---|
| `IMP-M16-07` | `ARCH-001 §6.6` | Access token hết hạn ngay lúc bấm `"Thu hồi"` (`401 TOKEN_EXPIRED`) | `apiFetch` gọi `refreshOnce()` một lần rồi gửi lại `POST /messages/{id}/recall`, trả `200 OK` nếu vẫn `≤ 300s`. |
| `IMP-M16-08` | `ARCH-001 §5.5`, bước `8-ERR` | Lỗi DB lúc commit `UPDATE messages SET is_recalled = true` | `TransactionTemplate` rollback hoàn toàn, `is_recalled` giữ `false`, **không đẩy SSE `chat.recalled`**; FE giữ nguyên nội dung tin và hiện Toast lỗi. |
| `IMP-M16-09` | `GAP-SC-M16-001`, đề xuất thiết kế | Hai tab của người gửi bấm `"Thu hồi"` đồng thời cùng một `messageId` | `SELECT ... FOR UPDATE` tuần tự hóa: tab 1 nhận `200 OK`, tab 2 nhận `409 CONFLICT` và đồng bộ placeholder. |
| `IMP-M16-10` | `FR-M16-06.07`, `BR-M16-12` | `MODERATOR` / `ADMIN` gọi `GET /conversations/{id}/messages` sau khi tin bị thu hồi | Response JSON luôn có `"content": null, "recalled": true`; nội dung gốc không bao giờ lọt ra bất kỳ API MS1 nào. |

### 4.3 Điểm mở và ghi chú kiến trúc

- Luồng `M16_recall-message` không phát sinh xung đột mới với `ARCH-001` ngoài quy ước mã lỗi phân biệt thành viên cũ (`403 FORBIDDEN`) vs người ngoài cuộc (`404 NOT_FOUND`) đã thống nhất với `M16_send-message` và `03-rerun-brief.md §3`.
- Giữ nguyên ghi chú `GAP-SC-M16-001` và `GAP-SC-M16-005` như đã liệt kê tại [analysis-design.md §2.4](analysis-design.md#24-thực-thể-sơ-đồ-lớp-và-phụ-thuộc-chờ-cập-nhật).
