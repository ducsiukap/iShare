<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể M16_recall-message (Thu hồi tin nhắn). -->

# 5. Thiết kế theo module

## 5.16. Thu hồi tin nhắn (`M16_recall-message`)

Luồng **Thu hồi tin nhắn** cho phép người gửi (`ACT-012`, và `ACT-007` khi cờ `CHAT_ENABLED = OFF`) gỡ tin nhắn của chính mình trong thời hạn tối đa 5 phút (300 giây) kể từ thời điểm gửi, áp dụng cho mọi thành viên của cuộc trò chuyện 1-1 hoặc nhóm chat (chỉ có một kiểu thu hồi toàn cuộc, không có "xóa chỉ ở phía tôi" và không cho sửa tin). Thu hồi được thiết kế theo cơ chế xóa mềm (`messages.is_recalled = true`, giữ nội dung gốc vĩnh viễn trong DB nhưng che tuyệt đối với mọi vai trò kể cả `MODERATOR`/`ADMIN`). Sau khi commit, hệ thống đẩy SSE `chat.recalled` tới các thành viên hiện tại để thay nội dung tại chỗ bằng `"Tin nhắn đã bị thu hồi"` mà vẫn giữ nguyên vị trí, thời điểm và trạng thái đọc nếu đó là tin nhắn mới nhất.

- **Yêu cầu và kịch bản tham chiếu:** `FR-M16` v1.0 (**Đã chốt**, `FR-M16-06`, `FR-M16-03.05`, `FR-M16-05.08`, `FR-M16-15`), `US-M16` revision 2.3 (**Chờ duyệt**, `UC-M16-005`), `SC-M16` v1.5 (**Đang soạn**, `SC-M16-005`).
- **Tài liệu nguồn thiết kế:** [Đặc tả dùng chung M16_common](../M16_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.16.2. Biểu đồ lớp

#### Biểu đồ lớp Client

Phía Client dùng chung cấu trúc màn hình `MessagesPage` (`SCR-M16-01`) và `ConversationPage` (`SCR-M16-02`) tại [M16_common/detail.md §4](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung). Trên `MessageListView`, nút mở `Menu` `"…"` chỉ xuất hiện trên tin chưa thu hồi của chính người gửi đang là thành viên `ACTIVE`; mục `"Thu hồi"` tự bật trong 5 phút đầu (`recall-menu`) và chuyển sang tắt kèm dòng giải thích khi quá 5 phút (`recall-expired`). Khi thu hồi thành công hoặc nhận SSE `chat.recalled`, `ConversationPage` cập nhật tại chỗ bong bóng tin sang trạng thái `recalled = true` (giữ nguyên receipt của tin mới nhất) và cập nhật snippet hộp thư nếu tin bị thu hồi là tin mới nhất. Danh mục control và trạng thái ẩn xem tại [analysis-design.md §2.1–2.2](analysis-design.md#2-kết-quả-thiết-kế-tĩnh).

[![Biểu đồ lớp Client chuẩn cho M16 Gửi và quản lý tin nhắn](../M16_common/diagrams/client-classes.svg)](../M16_common/diagrams/client-classes.svg)

#### Biểu đồ lớp Server

Vì thu hồi tin nhắn không phát sinh thông báo M07 và không làm đổi số cuộc chưa đọc, luồng này khép kín hoàn toàn trong module `chat` (tầng 5) và `common` (tầng 1):
- `RequestGateFilter` → `AccountGate` (`AccountGateImpl`) kiểm bảo trì, `sid`, vai trò DB hiện hành và chặn tài khoản `BANNED`.
- `MessageController` đăng ký `POST /api/v1/messages/{id}/recall`, gọi `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)` (miễn `ADMIN`), rồi chuyển cho `MessageServiceImpl#recall`.
- `MessageServiceImpl#recall` chạy ngoài `@Transactional`, dùng `TransactionTemplate.execute(...)` để khóa dòng `Message` (`findByIdForUpdate`), kiểm tư cách `ConversationMember` (`404 NOT_FOUND` cho người ngoài cuộc, `403 FORBIDDEN` cho thành viên cũ), và gọi phương thức miền `Message#recall(callerId, now)` kiểm đúng `senderId` (Admin nhóm chat cũng bị chặn → `403 MESSAGE_RECALL_FORBIDDEN`), chưa thu hồi (`409 CONFLICT`) và thời gian trôi `≤ 300 giây` (`403 MESSAGE_RECALL_FORBIDDEN`).
- Sau khi `TransactionTemplate` commit bản cập nhật `messages.is_recalled = true` (giữ nguyên `content` gốc và không sửa `last_read_message_id`), `MessageServiceImpl#recall` mới gọi `ChatRealtime.pushRecalled` → `SseService.sendToAll` để phát sự kiện `chat.recalled` tới các thành viên `ACTIVE`.

[![Biểu đồ lớp Server hợp nhất cho M16_recall-message](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.16.3. Biểu đồ tuần tự

Các sơ đồ tuần tự dưới đây tóm lược luồng thực thi chính và các nhánh nghiệp vụ quan trọng từ [detail.md §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết). Luồng mở hộp thư/cuộc trò chuyện và toàn bộ chi tiết ánh xạ trường, retry `TOKEN_EXPIRED`, và ma trận kiểm chứng `SC-M16-005` được đặc tả đầy đủ tại [M16_common/detail.md](../M16_common/detail.md) và [detail.md §2–4](detail.md).

#### Client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người gửi
    participant Bubble as MessageBubble / Menu
    participant Page as ConversationPage
    participant ChatApi as chatApi / apiFetch
    participant Sse as SseProvider
    participant Server as Server

    U->>Bubble: Bấm nút "..." trên tin nhắn của mình
    alt Đã quá 5 phút (SC-M16-005 E2)
        Bubble-->>U: Menu tắt "Thu hồi" + "Đã quá 5 phút từ lúc gửi nên không thu hồi được."
    else Trong hạn <= 5 phút (M1, E1, E5)
        U->>Bubble: Chọn "Thu hồi" (trực tiếp, không hộp xác nhận)
        Bubble->>Page: onRecall(messageId)
        Page->>ChatApi: recall(messageId)
        ChatApi->>Server: POST /api/v1/messages/{id}/recall (Bearer JWT)
        alt 200 OK (M2, E1, E5, E9)
            Server-->>ChatApi: 200 { conversationId, messageId, recalled: true }
            ChatApi-->>Page: MessageRecalledResponse
            Page-->>U: Đổi tin thành "Tin nhắn đã bị thu hồi" (giữ vị trí, giờ, receipt tin cuối), cập nhật hộp thư nếu là tin mới nhất
        else 403 MESSAGE_RECALL_FORBIDDEN (E2, E3) hoặc 403 FEATURE_DISABLED (E7)
            Server-->>ChatApi: 403 ProblemDetail
            ChatApi-->>Page: Giữ nguyên bong bóng, hiện Toast lỗi tương ứng
        else 409 CONFLICT (E4)
            Server-->>ChatApi: 409 ProblemDetail
            ChatApi-->>Page: Đồng bộ bong bóng sang trạng thái placeholder
        else 403 FORBIDDEN (E11) / 404 NOT_FOUND (E10) / lỗi toàn cục (E6, E8)
            Server-->>ChatApi: 403 / 404 / 401 ProblemDetail
            ChatApi-->>Page: Cập nhật trạng thái chỉ đọc, ErrorState 404 hoặc giao AppGate
        end
    end
    Server-->>Sse: SSE chat.recalled { conversationId, messageId } (tới tab/thành viên ACTIVE khác)
    Sse-->>Page: Cập nhật ngay bong bóng thành "Tin nhắn đã bị thu hồi" và hộp thư nếu là tin mới nhất
```

[![Sơ đồ tuần tự Client — M16 Thu hồi tin nhắn](diagrams/report-recall-client-sequence.svg)](diagrams/report-recall-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người gửi` → `MessageBubble / Menu` — `Bấm nút "..." trên tin nhắn của mình`
2. `MessageBubble / Menu` → `Người gửi` — `Menu tắt "Thu hồi" + "Đã quá 5 phút từ lúc gửi nên không thu hồi được."` · Nhánh `Đã quá 5 phút (SC-M16-005 E2)`
3. `Người gửi` → `MessageBubble / Menu` — `Chọn "Thu hồi" (trực tiếp, không hộp xác nhận)` · Nhánh `Trong hạn <= 5 phút (M1, E1, E5)`
4. `MessageBubble / Menu` → `ConversationPage` — `onRecall(messageId)`
5. `ConversationPage` → `chatApi / apiFetch` — `recall(messageId)`
6. `chatApi / apiFetch` → `Server` — `POST /api/v1/messages/{id}/recall (Bearer JWT)`
7. `Server` → `chatApi / apiFetch` — `200 { conversationId, messageId, recalled: true }` · Nhánh `Trong hạn <= 5 phút (M1, E1, E5)` → `200 OK (M2, E1, E5, E9)`
8. `chatApi / apiFetch` → `ConversationPage` — `MessageRecalledResponse`
9. `ConversationPage` → `Người gửi` — `Đổi tin thành "Tin nhắn đã bị thu hồi" (giữ vị trí, giờ, receipt tin cuối), cập nhật hộp thư nếu là tin mới nhất`
10. `Server` → `chatApi / apiFetch` — `403 ProblemDetail` · Nhánh `Trong hạn <= 5 phút (M1, E1, E5)` → `403 MESSAGE_RECALL_FORBIDDEN (E2, E3) hoặc 403 FEATURE_DISABLED (E7)`
11. `chatApi / apiFetch` → `ConversationPage` — `Giữ nguyên bong bóng, hiện Toast lỗi tương ứng`
12. `Server` → `chatApi / apiFetch` — `409 ProblemDetail` · Nhánh `Trong hạn <= 5 phút (M1, E1, E5)` → `409 CONFLICT (E4)`
13. `chatApi / apiFetch` → `ConversationPage` — `Đồng bộ bong bóng sang trạng thái placeholder`
14. `Server` → `chatApi / apiFetch` — `403 / 404 / 401 ProblemDetail` · Nhánh `Trong hạn <= 5 phút (M1, E1, E5)` → `403 FORBIDDEN (E11) / 404 NOT_FOUND (E10) / lỗi toàn cục (E6, E8)`
15. `chatApi / apiFetch` → `ConversationPage` — `Cập nhật trạng thái chỉ đọc, ErrorState 404 hoặc giao AppGate`
16. `Server` → `SseProvider` — `SSE chat.recalled { conversationId, messageId } (tới tab/thành viên ACTIVE khác)`
17. `SseProvider` → `ConversationPage` — `Cập nhật ngay bong bóng thành "Tin nhắn đã bị thu hồi" và hộp thư nếu là tin mới nhất`

<!-- sequence-steps:end -->

#### Server

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter / AccountGate
    participant Ctrl as MessageController
    participant MsgSvc as MessageServiceImpl
    participant Tx as TransactionTemplate
    participant Repos as MessageRepo / MemberRepo
    participant MsgEnt as Message
    participant Realtime as ChatRealtime / SseService

    Gate->>Ctrl: Đã xác thực phiên sid, vai trò DB và trạng thái ACTIVE (từ chối BANNED 403 / Guest 401)
    Ctrl->>Ctrl: FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser) (miễn ADMIN)
    Ctrl->>MsgSvc: recall(callerId, messageId)
    MsgSvc->>Tx: execute(TransactionCallback)
    Tx->>Repos: findByIdForUpdate(messageId) & findByConversationIdAndUserId(convId, callerId)
    alt Tin không tồn tại hoặc người ngoài cuộc (E10)
        Repos-->>Tx: Optional.empty() → ném NOT_FOUND (404)
    else Thành viên cũ LEFT/REMOVED (E11)
        Repos-->>Tx: ConversationMember(!ACTIVE) → ném FORBIDDEN (403)
    else Thành viên ACTIVE
        Repos-->>Tx: Message (locked) + ConversationMember(ACTIVE)
        Tx->>MsgEnt: recall(callerId, clock.instant())
        alt Không phải sender (E3) hoặc quá 300 giây (E2)
            MsgEnt-->>Tx: ném MESSAGE_RECALL_FORBIDDEN (403)
        else Đã thu hồi trước đó (E4)
            MsgEnt-->>Tx: ném CONFLICT (409)
        else Hợp lệ (M2, E1, E5, E9)
            Note over MsgEnt: Đặt isRecalled=true, giữ content gốc, không đổi last_read_message_id
            Tx->>Repos: findActiveUserIdsByConversationId(convId)
            Tx-->>MsgSvc: RecallCommitResult (Flush UPDATE & COMMIT giao dịch)
            MsgSvc->>Realtime: Sau commit: pushRecalled(activeMemberIds, MessageRecalledEvent) → SseService.sendToAll
            MsgSvc-->>Ctrl: MessageRecalledView
            Ctrl-->>Gate: 200 OK (MessageRecalledResponse)
        end
    end
```

[![Sơ đồ tuần tự Server — M16 Thu hồi tin nhắn](diagrams/report-recall-server-sequence.svg)](diagrams/report-recall-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter / AccountGate` → `MessageController` — `Đã xác thực phiên sid, vai trò DB và trạng thái ACTIVE (từ chối BANNED 403 / Guest 401)`
2. `MessageController` → `MessageController` — `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser) (miễn ADMIN)`
3. `MessageController` → `MessageServiceImpl` — `recall(callerId, messageId)`
4. `MessageServiceImpl` → `TransactionTemplate` — `execute(TransactionCallback)`
5. `TransactionTemplate` → `MessageRepo / MemberRepo` — `findByIdForUpdate(messageId) & findByConversationIdAndUserId(convId, callerId)`
6. `MessageRepo / MemberRepo` → `TransactionTemplate` — `Optional.empty() → ném NOT_FOUND (404)` · Nhánh `Tin không tồn tại hoặc người ngoài cuộc (E10)`
7. `MessageRepo / MemberRepo` → `TransactionTemplate` — `ConversationMember(!ACTIVE) → ném FORBIDDEN (403)` · Nhánh `Thành viên cũ LEFT/REMOVED (E11)`
8. `MessageRepo / MemberRepo` → `TransactionTemplate` — `Message (locked) + ConversationMember(ACTIVE)` · Nhánh `Thành viên ACTIVE`
9. `TransactionTemplate` → `Message` — `recall(callerId, clock.instant())`
10. `Message` → `TransactionTemplate` — `ném MESSAGE_RECALL_FORBIDDEN (403)` · Nhánh `Thành viên ACTIVE` → `Không phải sender (E3) hoặc quá 300 giây (E2)`
11. `Message` → `TransactionTemplate` — `ném CONFLICT (409)` · Nhánh `Thành viên ACTIVE` → `Đã thu hồi trước đó (E4)`
12. `TransactionTemplate` → `MessageRepo / MemberRepo` — `findActiveUserIdsByConversationId(convId)` · Nhánh `Thành viên ACTIVE` → `Hợp lệ (M2, E1, E5, E9)`
   - Ngữ cảnh: `Đặt isRecalled=true, giữ content gốc, không đổi last_read_message_id`
13. `TransactionTemplate` → `MessageServiceImpl` — `RecallCommitResult (Flush UPDATE & COMMIT giao dịch)`
14. `MessageServiceImpl` → `ChatRealtime / SseService` — `Sau commit: pushRecalled(activeMemberIds, MessageRecalledEvent) → SseService.sendToAll`
15. `MessageServiceImpl` → `MessageController` — `MessageRecalledView`
16. `MessageController` → `RequestGateFilter / AccountGate` — `200 OK (MessageRecalledResponse)`

<!-- sequence-steps:end -->
