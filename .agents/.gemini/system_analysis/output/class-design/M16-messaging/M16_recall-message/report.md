<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự cho biến thể M16_recall-message (Thu hồi tin nhắn); định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.16. M16 — Thu hồi tin nhắn (`M16_recall-message`)

- **Tác nhân:** `ACT-012` (Thành viên hiện tại và là người gửi tin nhắn trong cuộc trò chuyện 1-1 hoặc nhóm chat) và `ACT-007` (`ADMIN` hệ thống thỏa mãn điều kiện thành viên hiện tại + người gửi khi cờ `CHAT_ENABLED = OFF`). Mọi thành viên khác (kể cả Admin nhóm chat), thành viên cũ (`LEFT`/`REMOVED`), người ngoài cuộc, tài khoản `BANNED` và Guest đều bị từ chối.
- **Kích hoạt và phạm vi:** Người gửi đang xem màn hình **Cuộc trò chuyện** (`SCR-M16-02`, `/messages/:id` — nối tiếp giai đoạn dùng chung `M16_common`) mở menu `"…"` trên tin nhắn của chính mình trong thời hạn tối đa 5 phút (`≤ 300 giây`) kể từ thời điểm gửi rồi chọn `"Thu hồi"` trực tiếp (không có hộp thoại xác nhận phụ, chỉ có một kiểu thu hồi cho toàn bộ thành viên, không có "xóa chỉ ở phía tôi" hay sửa tin; `SC-M16-005`, `UC-M16-005`, `FR-M16-06`).
- **Kết quả nghiệp vụ:** Tin nhắn được đánh dấu xóa mềm (`messages.is_recalled = true`) với `messages.content` gốc được giữ nguyên trong DB nhưng che tuyệt đối khỏi mọi API kể cả `MODERATOR`/`ADMIN` (`BR-M16-12`, `FR-M16-06.07`); mọi thành viên thấy dòng giữ chỗ `"Tin nhắn đã bị thu hồi"` tại đúng vị trí và thời điểm cũ; không thay đổi `conversation_members.last_read_message_id` nên nếu là tin mới nhất thì dòng giữ chỗ tiếp tục mang trạng thái đọc (`"Đã gửi"` / avatar đã xem) và cập nhật snippet hộp thư; sau khi commit, máy chủ đẩy SSE `chat.recalled` tới các thành viên `ACTIVE` (không tạo thông báo M07 và không đổi số cuộc chưa đọc).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M16 v1.0](../../../../../../../docs/specs/fr/FR-M16.md), đặc tả use case [US-M16 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M16.md), kịch bản [SC-M16 (Đang soạn)](../../../../../../../docs/specs/scenarios/M16/SC-M16.md), [Đặc tả dùng chung (`M16_common/detail.md`)](../M16_common/detail.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết thực thi (`detail.md`)](detail.md).

### 5.16.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token `authStore`, cổng lỗi `AppGate`, bộ lọc bảo mật `RequestGateFilter` / `AccountGate`, công tắc `FeatureSwitchService`, trình xử lý lỗi tập trung `ApiExceptionHandler`, mã lỗi `ChatErrorCode`, DTO wrapper và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`M16_common/detail.md`](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung), [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#1-hợp-đồng-yêu-cầu-sơ-đồ-lớp-và-giao-thức-truyền-tải).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng **Thu hồi tin nhắn** được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ConversationPage` (`/messages/:id`, `SCR-M16-02`): điều phối lệnh thu hồi (`handleRecallMessage`), theo dõi menu đang mở (`openMenuMessageId`) và chống bấm lặp (`recallingMessageId`), cập nhật tại chỗ bong bóng sang `recalled = true` (giữ nguyên vị trí, giờ gửi và receipt tin cuối), cập nhật snippet hộp thư nếu là tin mới nhất và đồng bộ qua SSE (`onSseChatRecalled`).
  - `MessageListView`: hiển thị danh sách bong bóng tin nhắn và truyền menu thao tác `"…"` chỉ cho các tin chưa thu hồi của chính người gửi đang là thành viên `ACTIVE`.
  - `MessageBubble`: hiển thị nội dung tin hoặc khung nét đứt `"Tin nhắn đã bị thu hồi"` khi `recalled = true`, chứa nút mở menu `"…"` và kích hoạt trực tiếp mục `"Thu hồi"` trong hạn 5 phút.
  - `ConversationList`: cột hộp thư (`SCR-M16-01`) đổi dòng trích tin cuối thành `"Tin nhắn đã bị thu hồi"` khi tin bị thu hồi là tin mới nhất của cuộc.
- **Tầng gọi API (`API`):**
  - `ChatApi`: cung cấp hàm nghiệp vụ `recall(messageId)` gọi endpoint thu hồi tin nhắn.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) đảm nhiệm gọi backend, gắn xác thực và giải mã JSON.
  - `SseProvider`: kênh lắng nghe sự kiện thời gian thực (`useSseEvent`) nhận `chat.recalled` sau commit.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `MessageView`: mô hình một tin nhắn hiển thị trong cuộc (`id`, `conversationId`, `senderId`, `content`, `sentAt`, `recalled`, `receipt`).
  - `MessageRecalledView`: mô hình kết quả trả về sau khi thu hồi (`conversationId`, `messageId`, `recalled`).
  - `ConversationSummary`: mô hình một dòng cuộc trò chuyện trong hộp thư (`id`, `name`, `lastMessage`, `lastRecalled`, `lastMessageAt`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class ConversationPage {
            -conversationId: number
            -openMenuMessageId: number | null
            -recallingMessageId: number | null
            +handleRecallMessage(messageId: number) void
            +onSseChatRecalled(event: MessageRecalledEvent) void
        }

        class MessageListView {
            +messages: MessageView[]
            +currentUserId: number
            +openMenuMessageId: number | null
            +onOpenMenu(messageId: number | null) void
            +onRecall(messageId: number) void
        }

        class MessageBubble {
            +text: string | null
            +time: string
            +mine: boolean
            +recalled: boolean
            +receipt: ReceiptView | null
            +onOpenMenu() void
            +onRecall() void
        }

        class ConversationList {
            +items: ConversationSummary[]
            +activeId: number | null
        }
    }

    namespace API {
        class ChatApi {
            +recall(messageId: number) Promise~MessageRecalledView~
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
            +content: string | null
            +sentAt: string
            +recalled: boolean
            +receipt: ReceiptView | null
        }

        class MessageRecalledView {
            +conversationId: number
            +messageId: number
            +recalled: boolean
        }

        class ConversationSummary {
            +id: number
            +name: string
            +lastMessage: string | null
            +lastRecalled: boolean
            +lastMessageAt: string | null
        }
    }

    ConversationPage *-- MessageListView : quản lý luồng tin
    ConversationPage *-- ConversationList : cập nhật snippet hộp thư
    MessageListView *-- MessageBubble : hiển thị từng bong bóng và menu
    ConversationPage ..> ChatApi : gửi lệnh thu hồi
    ConversationPage ..> SseProvider : nhận sự kiện chat.recalled
    MessageListView o-- MessageView : hiển thị danh sách tin
    ConversationList o-- ConversationSummary : hiển thị dòng hộp thư
    ChatApi ..> SharedApi : gửi HTTP qua apiFetch
    ChatApi ..> MessageRecalledView : trả kết quả thu hồi
```

[![Biểu đồ lớp phía client — M16 thu hồi tin nhắn](diagrams/M16-recall-report-client-classes.svg)](diagrams/M16-recall-report-client-classes.svg)

#### Phía server

Vì thu hồi tin nhắn không phát sinh thông báo M07 và không làm thay đổi số cuộc chưa đọc, phía Server khép kín trong module `chat` (tầng 5) và `common` (tầng 1) theo **4 tầng** (giả định request đã vượt qua bộ lọc bảo mật chung `RequestGateFilter` / `AccountGate` và công tắc `CHAT_ENABLED`):

- **Tầng giao tiếp API (`Controller`):**
  - `MessageController` (`chat.controller`): tiếp nhận `POST /api/v1/messages/{id}/recall`, lấy `callerId` từ phiên hiện tại và gọi `MessageService.recall`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `MessageService` / `MessageServiceImpl` (`chat`): chạy ngoài `@Transactional`, dùng `TransactionTemplate` bên trong để khóa dòng `Message`, kiểm tra tư cách `ConversationMember`, gọi bất biến miền `Message.recall(callerId, now)` và commit giao dịch; chỉ sau khi commit xong mới gọi `ChatRealtime.pushRecalled` (`ARCH-001` §5.5).
  - `ChatRealtime` và `SseService`: phát sự kiện `chat.recalled` best-effort tới mọi kết nối SSE đang mở của các thành viên `ACTIVE`.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `MessageRepository`: khóa hàng bi quan bản ghi tin nhắn cần thu hồi (`findByIdForUpdate`) chống thu hồi lặp đồng thời.
  - `ConversationMemberRepository`: kiểm tra tư cách thành viên (`findByConversationIdAndUserId`) và đọc danh sách `userId` của các thành viên `ACTIVE` để đẩy SSE (`findActiveUserIdsByConversationId`).
- **Tầng thực thể (`Entities`):**
  - `Message` (sở hữu bất biến miền `recall(callerId, now)` đặt `recalled = true` và giữ nguyên `content`), `ConversationMember` (kiểm `isActive()`, không sửa `lastReadMessage`) và `Conversation`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class MessageController {
            -messageService: MessageService
            +recall(messageId: long) ResponseEntity~MessageRecalledResponse~
        }
    }

    namespace Service {
        class MessageService {
            <<interface>>
            +recall(callerId: long, messageId: long) MessageRecalledView
        }

        class MessageServiceImpl {
            -messageRepository: MessageRepository
            -memberRepository: ConversationMemberRepository
            -chatRealtime: ChatRealtime
            +recall(callerId: long, messageId: long) MessageRecalledView
        }

        class ChatRealtime {
            -sseService: SseService
            +pushRecalled(recipientIds: List~Long~, event: MessageRecalledEvent) void
        }

        class SseService {
            <<interface>>
            +sendToAll(userIds: Iterable~Long~, msg: SseMessage) void
        }
    }

    namespace Repository {
        class MessageRepository {
            <<interface>>
            +findByIdForUpdate(messageId: long) Optional~Message~
        }

        class ConversationMemberRepository {
            <<interface>>
            +findByConversationIdAndUserId(convId: long, userId: long) Optional~ConversationMember~
            +findActiveUserIdsByConversationId(convId: long) List~Long~
        }
    }

    namespace Entities {
        class Conversation {
            -id: Long
            -type: ConversationType
        }

        class ConversationMember {
            -id: Long
            -userId: Long
            -status: ConversationMemberStatus
            +isActive() boolean
        }

        class Message {
            -id: Long
            -senderId: Long
            -content: String
            -sentAt: Instant
            -recalled: boolean
            +recall(callerId: long, now: Instant) void
        }
    }

    MessageController --> MessageService : gọi lệnh thu hồi
    MessageService <|.. MessageServiceImpl
    MessageServiceImpl --> MessageRepository : khóa và đọc tin nhắn
    MessageServiceImpl --> ConversationMemberRepository : kiểm thành viên và đọc người nhận SSE
    MessageServiceImpl --> ChatRealtime : đẩy chat.recalled sau commit
    MessageServiceImpl ..> Message : recall
    ChatRealtime --> SseService : gửi SSE đa thiết bị
    MessageRepository ..> Message : quản lý
    ConversationMemberRepository ..> ConversationMember : truy vấn
    Conversation "1" o-- "1..*" ConversationMember : R-M16-02
    Conversation "1" o-- "0..*" Message : R-M16-03
    Message "0..1" <-- "0..*" ConversationMember : R-M16-05
```

[![Biểu đồ lớp phía server — M16 thu hồi tin nhắn](diagrams/M16-recall-report-server-classes.svg)](diagrams/M16-recall-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Chỉ đúng người gửi (`senderId == callerId`) đang là thành viên `ACTIVE` mới được thu hồi (kể cả Admin nhóm chat cũng không thu hồi được tin người khác — `FR-M16-06.04`, `BR-M16-11`); thời hạn thu hồi tính theo thời gian thực `Duration.between(sentAt, now) <= 300s` (đúng `300s` hợp lệ theo `SC-M16-005 E1`, không đóng băng khi cờ Chat tắt theo `FR-M16-15.08`); thu hồi đặt `messages.is_recalled = true`, giữ nguyên `messages.content` gốc nhưng che hoàn toàn với mọi vai trò kể cả `MODERATOR`/`ADMIN` (`BR-M16-12`), và không sửa `conversation_members.last_read_message_id` để giữ nguyên receipt của tin mới nhất (`FR-M16-06.09`).
- **Đề xuất thiết kế đã ghi nhận:** khóa bi quan `SELECT ... FOR UPDATE` trên bản ghi `messages(id)` (`findByIdForUpdate`) kết hợp giao dịch tường minh qua `TransactionTemplate` trong `MessageServiceImpl#recall` để chống thu hồi trùng từ hai tab đồng thời và bảo đảm SSE `chat.recalled` chỉ phát sau khi commit DB thành công (`ARCH-001 §5.5`).
- **Phụ thuộc CD/điểm mở còn chờ đồng bộ:** đồng bộ bảng đầu tài liệu `CD-M16.md` (`downstream-changes.md §2`) và theo dõi điểm mở hiển thị avatar tài khoản `DEACTIVATED`/`DELETED` trong danh sách đã xem của tin mới nhất vừa bị thu hồi (`GAP-SC-M16-005`).

### 5.16.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.16.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ giai đoạn mở hộp thư và lịch sử (`S1`/`S2`), cổng bảo mật `RequestGateFilter` / `AccountGate`, công tắc `CHAT_ENABLED`, các nhánh ngoại lệ (`401`/`403 MESSAGE_RECALL_FORBIDDEN`/`403 FEATURE_DISABLED`/`403 FORBIDDEN`/`404 NOT_FOUND`/`409 CONFLICT`/`500`, menu `recall-expired` quá 5 phút, làm mới token hết hạn, rollback khi lỗi lưu DB) cùng ma trận kiểm chứng `SC-M16-005` được đặc tả chi tiết trong [`M16_common/detail.md`](../M16_common/detail.md#5-sơ-đồ-tuần-tự-dùng-chung--mở-hộp-thư-và-cuộc-trò-chuyện) và [`detail.md`](detail.md#3-sơ-đồ-tuần-tự-chi-tiết).

#### Phía client

Trình bày luồng chuẩn trên màn hình `SCR-M16-02`: người gửi mở menu `"…"` trên tin nhắn của mình trong hạn ≤ 5 phút, chọn `"Thu hồi"` trực tiếp, gửi `POST /api/v1/messages/{id}/recall`, nhận `200 OK`, thay nội dung bong bóng tại chỗ thành `"Tin nhắn đã bị thu hồi"` (giữ nguyên vị trí, giờ và receipt nếu là tin mới nhất), đồng thời đồng bộ tức thời qua SSE `chat.recalled` tới các tab và thành viên `ACTIVE` khác.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người gửi
    participant B as MessageBubble
    participant P as ConversationPage
    participant A as ChatApi
    participant H as SharedApi
    participant Sse as SseProvider
    participant S as Server

    U->>B: Bấm nút "..." trên tin nhắn của mình (trong hạn <= 5 phút)
    B-->>U: Mở menu thao tác với mục "Thu hồi"
    U->>B: Chọn "Thu hồi" (trực tiếp, không hộp xác nhận)
    B->>P: onRecall(messageId)
    P->>P: Đóng menu, đặt recallingMessageId=messageId chống bấm lặp
    P->>A: recall(messageId)
    A->>H: apiFetch('/messages/' + messageId + '/recall', POST)
    H->>S: POST /api/v1/messages/{id}/recall
    S-->>H: 200 OK MessageRecalledResponse(conversationId, messageId, recalled=true)
    H-->>A: MessageRecalledView
    A-->>P: onSuccess(MessageRecalledView)
    P->>P: Đổi bong bóng thành "Tin nhắn đã bị thu hồi" (giữ vị trí, giờ, receipt tin cuối) và cập nhật hộp thư nếu là tin mới nhất
    S-->>Sse: SSE chat.recalled { conversationId, messageId } (sau commit)
    Sse-->>P: Cập nhật ngay bong bóng thành "Tin nhắn đã bị thu hồi" và hộp thư trên tab/thành viên ACTIVE khác
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M16 thu hồi tin nhắn](diagrams/M16-recall-report-client-sequence.svg)](diagrams/M16-recall-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở menu thao tác trên tin nhắn của mình:** Người gửi đang là thành viên `ACTIVE` bấm nút `"…"` trên một bong bóng tin nhắn do chính mình gửi (chưa thu hồi và còn trong hạn ≤ 5 phút) tại `MessageBubble`.
2. **Hiển thị menu thu hồi:** `MessageBubble` mở danh sách thao tác với duy nhất một mục `"Thu hồi"` đang bật (thu hồi toàn cuộc trò chuyện, không có lựa chọn xóa cục bộ hay sửa tin).
3. **Chọn lệnh thu hồi trực tiếp:** Người gửi bấm vào `"Thu hồi"` để thực thi ngay mà không bật hộp thoại xác nhận phụ (`SCR-M16-02--recall-menu`).
4. **Chuyển yêu cầu thu hồi lên trang cuộc trò chuyện:** `MessageBubble` gọi callback `onRecall(messageId)` truyền mã tin nhắn cần thu hồi lên `ConversationPage`.
5. **Đóng menu và khóa bấm lặp:** `ConversationPage` đóng menu đang mở và đặt `recallingMessageId = messageId` nhằm ngăn gửi trùng lệnh thu hồi trên cùng một tin trong khi chờ phản hồi.
6. **Gọi hàm nghiệp vụ thu hồi tin nhắn:** `ConversationPage` gọi `ChatApi.recall(messageId)` thông qua mutation React Query.
7. **Ủy thác lớp gọi HTTP dùng chung:** `ChatApi` gọi `SharedApi.apiFetch` với đường dẫn `/messages/{messageId}/recall` và phương thức `POST`.
8. **Gửi lệnh thu hồi tới máy chủ:** `SharedApi` gắn header xác thực hiện hành và gửi `POST /api/v1/messages/{id}/recall` sang `Server`.
9. **Nhận phản hồi `200 OK` từ máy chủ:** `Server` hoàn tất đánh dấu xóa mềm `messages.is_recalled = true`, commit giao dịch và trả `200 OK` kèm JSON `MessageRecalledResponse(conversationId, messageId, recalled = true)`.
10. **Giải mã đối tượng `MessageRecalledView`:** `SharedApi` chuyển JSON phản hồi thành đối tượng `MessageRecalledView` trả về cho `ChatApi`.
11. **Báo hoàn tất thu hồi về trang:** `ChatApi` kích hoạt callback `onSuccess(MessageRecalledView)` trên `ConversationPage`.
12. **Cập nhật bong bóng tại chỗ và hộp thư:** `ConversationPage` cập nhật tin `messageId` trong cache thành `{ content: null, recalled: true }` (hiển thị khung nét đứt `"Tin nhắn đã bị thu hồi"`, ẩn nút `"…"`, giữ nguyên vị trí, thời điểm gửi và trạng thái đọc nếu là tin mới nhất), đồng thời đổi snippet dòng cuộc trò chuyện trong `ConversationList` nếu đây là tin mới nhất.
13. **Nhận sự kiện SSE `chat.recalled` sau commit ở các tab và thành viên `ACTIVE` khác:** Sau khi PostgreSQL commit, `Server` phát `event: chat.recalled { conversationId, messageId }` tới `SseProvider` của các tab và thành viên `ACTIVE` đang mở kết nối.
14. **Đồng bộ giao diện tức thời qua SSE:** `SseProvider` gọi handler trên `ConversationPage` để lập tức đổi tin `messageId` sang `"Tin nhắn đã bị thu hồi"` (giữ nguyên receipt tin cuối) và cập nhật snippet hộp thư nếu tin đó là tin mới nhất.

<!-- sequence-steps:authored:end -->

#### Phía server

Trình bày luồng chuẩn thực thi `POST /api/v1/messages/{id}/recall` (sau khi request đã qua bộ lọc bảo mật chung và công tắc `CHAT_ENABLED`): `MessageServiceImpl` mở giao dịch tường minh qua `TransactionTemplate`, khóa bi quan bản ghi `Message`, kiểm tra tư cách `ConversationMember(ACTIVE)`, gọi hàm miền `Message.recall(callerId, now)` đặt `isRecalled = true` (giữ nguyên `content` gốc, không đổi `last_read_message_id`), đọc danh sách thành viên `ACTIVE`, commit nguyên tử, rồi sau commit mới đẩy SSE `chat.recalled` qua `ChatRealtime` → `SseService`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant Ctrl as MessageController
    participant MsgSvc as MessageServiceImpl
    participant MsgRepo as MessageRepository
    participant MemberRepo as ConversationMemberRepository
    participant MsgEnt as Message
    participant Realtime as ChatRealtime
    participant Sse as SseService

    HTTP->>Ctrl: POST /api/v1/messages/{id}/recall
    Ctrl->>MsgSvc: recall(callerId, messageId)
    Note over MsgSvc: Mở giao dịch PostgreSQL qua TransactionTemplate.execute
    MsgSvc->>MsgRepo: findByIdForUpdate(messageId)
    Note over MsgRepo: SELECT ... FOR UPDATE khóa dòng Message #50
    MsgRepo-->>MsgSvc: Message (managed, id=#50, conversationId)
    MsgSvc->>MemberRepo: findByConversationIdAndUserId(conversationId, callerId)
    MemberRepo-->>MsgSvc: ConversationMember(ACTIVE)
    MsgSvc->>MsgEnt: recall(callerId, now)
    Note over MsgEnt: Xác nhận đúng senderId, chưa thu hồi, elapsed <= 300s, đặt isRecalled=true và giữ content gốc
    MsgEnt-->>MsgSvc: void (dirty-checking đánh dấu UPDATE messages)
    MsgSvc->>MemberRepo: findActiveUserIdsByConversationId(conversationId)
    MemberRepo-->>MsgSvc: activeMemberIds
    Note over MsgSvc,MsgEnt: Flush UPDATE messages SET is_recalled=true và COMMIT giao dịch
    MsgSvc->>Realtime: pushRecalled(activeMemberIds, MessageRecalledEvent(convId, messageId))
    Realtime->>Sse: sendToAll(activeMemberIds, SseMessage("chat.recalled", event))
    Sse-->>Realtime: void
    MsgSvc-->>Ctrl: MessageRecalledView(convId, messageId, true)
    Ctrl-->>HTTP: 200 OK MessageRecalledResponse(conversationId, messageId, recalled=true)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M16 thu hồi tin nhắn](diagrams/M16-recall-report-server-sequence.svg)](diagrams/M16-recall-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu thu hồi tin nhắn:** `Client` gửi `POST /api/v1/messages/{id}/recall` tới `MessageController` (đã vượt qua bộ lọc bảo mật xác nhận phiên `sid`, tài khoản `ACTIVE` và công tắc `CHAT_ENABLED`).
2. **Gọi tầng dịch vụ thu hồi:** `MessageController` lấy `callerId` từ phiên hiện tại và gọi `MessageServiceImpl.recall(callerId, messageId)`. Phương thức chạy ngoài `@Transactional` và mở giao dịch PostgreSQL tường minh bằng `TransactionTemplate.execute(...)` để đảm bảo SSE chỉ chạy sau commit.
3. **Khóa bi quan bản ghi tin nhắn cần thu hồi:** Bên trong giao dịch, `MessageServiceImpl` gọi `MessageRepository.findByIdForUpdate(messageId)` phát sinh `SELECT ... FOR UPDATE` (join `Conversation`) nhằm khóa hàng tin `#50` và tuần tự hóa các lệnh thu hồi đồng thời.
4. **Nhận thực thể `Message` được JPA quản lý:** `MessageRepository` trả entity `Message` ở trạng thái managed đã khóa dòng (`id = #50`, kèm `conversationId`).
5. **Kiểm tra tư cách thành viên hiện tại của người gọi:** `MessageServiceImpl` gọi `ConversationMemberRepository.findByConversationIdAndUserId(conversationId, callerId)` để xác nhận người gọi là thành viên của cuộc trò chuyện chứa tin nhắn này.
6. **Xác nhận thành viên `ACTIVE`:** `ConversationMemberRepository` trả entity `ConversationMember` có trạng thái `ACTIVE`.
7. **Thực thi bất biến thu hồi trên thực thể miền `Message`:** `MessageServiceImpl` gọi `Message.recall(callerId, now)` (với `now` theo đồng hồ UTC) để chính thực thể `Message` xác nhận đúng chủ sở hữu `senderId`, trạng thái chưa thu hồi và thời gian trôi `≤ 300 giây`, sau đó đặt `isRecalled = true` trong khi **giữ nguyên `content` gốc** và không chạm vào `conversation_members.last_read_message_id`.
8. **Đánh dấu cập nhật theo dirty-checking:** `Message.recall` trả `void`; Hibernate ORM ghi nhận thay đổi trạng thái trên entity managed để phát sinh `UPDATE messages SET is_recalled = true WHERE id = ?` khi flush.
9. **Tải danh sách thành viên `ACTIVE` phục vụ đẩy SSE:** `MessageServiceImpl` gọi `ConversationMemberRepository.findActiveUserIdsByConversationId(conversationId)` lấy danh sách `userId` các thành viên hiện tại của cuộc trò chuyện (loại trừ thành viên cũ).
10. **Nhận tập `activeMemberIds` và commit giao dịch:** `ConversationMemberRepository` trả `List<Long>` `activeMemberIds`; khi thoát khối `TransactionTemplate.execute(...)`, Hibernate flush lệnh `UPDATE messages SET is_recalled = true` và commit bền vững vào PostgreSQL.
11. **Phát sự kiện `chat.recalled` sau commit:** Sau khi giao dịch đã commit, `MessageServiceImpl` gọi `ChatRealtime.pushRecalled(activeMemberIds, MessageRecalledEvent(convId, messageId))` (không gọi module `notification` vì thu hồi không phát sinh thông báo M07 hay đổi số cuộc chưa đọc).
12. **Gửi SSE `chat.recalled` đa thiết bị:** `ChatRealtime` bọc payload vào `SseMessage("chat.recalled", event)` và gọi `SseService.sendToAll(activeMemberIds, ...)` phát best-effort tới mọi kết nối đang mở của thành viên `ACTIVE`.
13. **Hoàn tất gửi SSE:** `SseService` trả `void` về cho `ChatRealtime`.
14. **Trả `MessageRecalledView` về controller:** `MessageServiceImpl` đóng gói `MessageRecalledView(convId, messageId, true)` trả về cho `MessageController`.
15. **Phản hồi `200 OK` về trình duyệt:** `MessageController` ánh xạ sang `MessageRecalledResponse` (`{ conversationId, messageId, recalled: true }`) và trả HTTP `200 OK` về cho `Client`.

<!-- sequence-steps:authored:end -->
