<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể M16_send-message (Gửi tin nhắn). -->

# 5. Thiết kế theo module

## 5.16. Gửi tin nhắn (`M16_send-message`)

Luồng **Gửi tin nhắn** cho phép thành viên hiện tại của một cuộc trò chuyện 1-1 hoặc nhóm chat (`ACT-012`, và `ACT-007` khi cờ `CHAT_ENABLED = OFF`) soạn và gửi tin nhắn văn bản (kèm emoji, tối đa 1.000 từ, không ảnh/tệp đính kèm) từ màn hình cuộc trò chuyện (`SCR-M16-02`). Hai loại cuộc 1-1 và nhóm chat được xử lý bằng nhánh nội bộ theo `Conversation.type` thay vì tách biến thể. Khi gửi thành công, hệ thống lưu bền vững tin nhắn mới, cập nhật mốc đã đọc của chính người gửi trong cùng giao dịch, rồi đẩy sự kiện thời gian thực `chat.message`, `chat.read` và `notification.chat` (M07, không email, không tạo bản ghi `notifications`) sau khi commit.

- **Yêu cầu và kịch bản tham chiếu:** `FR-M16` v1.0 (**Đã chốt**, `FR-M16-05`, `FR-M16-01.02`, `FR-M16-07.11`, `FR-M16-15`), `US-M16` revision 2.3 (**Chờ duyệt**, `UC-M16-004`), `SC-M16` v1.5 (**Đang soạn**, `SC-M16-004`).
- **Tài liệu nguồn thiết kế:** [Đặc tả dùng chung M16_common](../M16_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Chi tiết thực thi](detail.md).

### 5.16.2. Biểu đồ lớp

#### Biểu đồ lớp Client

Phía Client dùng chung cặp trang `MessagesPage` (`SCR-M16-01`) và `ConversationPage` (`SCR-M16-02`) cùng bộ component trình bày `ConversationList`, `ConversationItem`, `MessageListView`, `MessageBubble`, `MessageComposer` / `ChatComposer`. Trạng thái bản nháp (`draftText`), đếm từ (`wordCount`), lỗi tại chỗ (`inlineError`) và trạng thái bận (`isPending`) được quản lý có kiểm soát để không làm mất nội dung người dùng khi gặp lỗi tần suất (`429`) hoặc cờ tắt (`403`). Toàn bộ lệnh HTTP đi qua `chatApi` và `apiFetch` (tự động xoay vòng access token khi gặp `401 TOKEN_EXPIRED`), còn cập nhật thời gian thực đi qua `SseProvider`. Danh mục đầy đủ control và trạng thái ẩn xem tại [analysis-design.md §2.1–2.2](analysis-design.md#2-kết-quả-thiết-kế-tĩnh).

[![Biểu đồ lớp Client chuẩn cho M16 Gửi và quản lý tin nhắn](../M16_common/diagrams/client-classes.svg)](../M16_common/diagrams/client-classes.svg)

#### Biểu đồ lớp Server

Phía Server tuân thủ nghiêm ranh giới 4 layer và phân tầng của `ARCH-001` v0.5 (§5.2):
- `RequestGateFilter` → `AccountGate` (`AccountGateImpl`) kiểm phiên `sid`, vai trò DB hiện hành, bảo trì và trạng thái tài khoản (`BANNED` bị chặn mọi thao tác Chat).
- `ChatWorkflowController` (tầng điều phối `workflow`) đăng ký `POST /api/v1/conversations/{id}/messages`, kiểm cờ `CHAT_ENABLED` qua `FeatureSwitchService.requireOn` (miễn `ADMIN`), rồi chuyển cho `ChatWorkflowServiceImpl`.
- `ChatWorkflowServiceImpl` **không đặt `@Transactional`**; nó ủy quyền toàn bộ giao dịch ghi cho `MessageServiceImpl#send` (`@Transactional`, module `chat` tầng 5) để kiểm tư cách thành viên hiện tại (`404 NOT_FOUND` cho người ngoài cuộc, `403 FORBIDDEN` cho thành viên cũ), nhánh 1-1 đối phương `DELETED` (`403`), bất biến nội dung trên `Message.create` (1..1.000 từ, không rỗng), đếm giới hạn 30 tin/60 giây từ `messages.sent_at`, lưu `Message` và gọi `ConversationMember.advanceLastRead`.
- Chỉ sau khi giao dịch commit xong, `ChatWorkflowServiceImpl` mới gọi `ChatRealtime` (`chat.message`, `chat.read`) và điều phối `MuteService` + `ChatQueryService` + `NotificationService` (`notification.chat`) qua `SseService`.
- **Phụ thuộc chờ cập nhật:** cần bổ sung chỉ mục DB `messages(conversation_id, sender_id, sent_at)` (`downstream-changes.md §1.3`) và cập nhật `ARCH-001 §5.18, §6.9` bổ sung cờ `muted` trong `notification.chat` để giữ đúng `SC-M16 N3`.

[![Biểu đồ lớp Server hợp nhất cho M16_send-message](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.16.3. Biểu đồ tuần tự

Các sơ đồ tuần tự dưới đây được rút gọn từ [detail.md §3](detail.md#3-sơ-đồ-tuần-tự-chi-tiết) nhằm làm nổi bật các thành phần chính, điểm quyết định, dựng thực thể, ranh giới giao dịch và luồng đẩy SSE sau commit. Bản chi tiết đầy đủ (gồm mở hộp thư/cuộc trò chuyện, `TOKEN_EXPIRED` retry và bảng ánh xạ từng trường) nằm ở [M16_common/detail.md](../M16_common/detail.md) và [detail.md §2–3](detail.md).

#### Client

```mermaid
sequenceDiagram
    autonumber
    actor U as Thành viên
    participant Composer as MessageComposer
    participant Page as ConversationPage
    participant ChatApi as chatApi / apiFetch
    participant Sse as SseProvider
    participant Server as Server

    U->>Composer: Nhập văn bản / emoji và bấm Gửi (Enter)
    alt Rỗng, > 1.000 từ hoặc thả tệp/ảnh (SC-M16-004 E1–E3)
        Composer-->>U: Giữ nháp, hiện lỗi tại chỗ, không gọi HTTP
    else Hợp lệ
        Composer->>Page: onSubmit(draftText)
        Page->>ChatApi: sendMessage(conversationId, draftText)
        ChatApi->>Server: POST /api/v1/conversations/{id}/messages (Bearer JWT)
        alt 201 Created (M2, E6, E7, E8, E12)
            Server-->>ChatApi: 201 MessageResponse (#46, receipt SENT)
            ChatApi-->>Page: MessageView
            Page->>Composer: Xóa nháp, tắt busy
            Page-->>U: Chèn tin #46 (Đã gửi), cuộn cuối, cập nhật hộp thư
        else 429 RATE_LIMITED (E4) hoặc 400 VALIDATION_FAILED (E1–E2)
            Server-->>ChatApi: 429 / 400 ProblemDetail
            ChatApi-->>Page: ApiError (xử lý tại màn hình)
            Page->>Composer: Giữ nháp, hiện lỗi tại chỗ và khóa tạm theo retryAfterSeconds
        else 403 FEATURE_DISABLED (E10) hoặc lỗi mạng
            Server-->>ChatApi: 403 FEATURE_DISABLED / NETWORK_ERROR
            ChatApi-->>Page: ApiError
            Page-->>U: Giữ nháp, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau" + "Gửi lại"
        else 403 FORBIDDEN (E5, E14) / 404 NOT_FOUND (E13, E15, E16) / lỗi toàn cục (E9, E11)
            Server-->>ChatApi: 403 / 404 / 401 ProblemDetail
            ChatApi-->>Page: Chuyển chế độ chỉ đọc, ErrorState 404 hoặc giao AppGate
        end
    end
    Server-->>Sse: SSE chat.message + chat.read + notification.chat (tới tab/thành viên khác)
    Sse-->>Page: Cập nhật luồng tin, hộp thư, badge chưa đọc (và popup nếu !muted)
```

[![Sơ đồ tuần tự Client — M16 Gửi tin nhắn](diagrams/report-send-client-sequence.svg)](diagrams/report-send-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Thành viên` → `MessageComposer` — `Nhập văn bản / emoji và bấm Gửi (Enter)`
2. `MessageComposer` → `Thành viên` — `Giữ nháp, hiện lỗi tại chỗ, không gọi HTTP` · Nhánh `Rỗng, > 1.000 từ hoặc thả tệp/ảnh (SC-M16-004 E1–E3)`
3. `MessageComposer` → `ConversationPage` — `onSubmit(draftText)` · Nhánh `Hợp lệ`
4. `ConversationPage` → `chatApi / apiFetch` — `sendMessage(conversationId, draftText)`
5. `chatApi / apiFetch` → `Server` — `POST /api/v1/conversations/{id}/messages (Bearer JWT)`
6. `Server` → `chatApi / apiFetch` — `201 MessageResponse (#46, receipt SENT)` · Nhánh `Hợp lệ` → `201 Created (M2, E6, E7, E8, E12)`
7. `chatApi / apiFetch` → `ConversationPage` — `MessageView`
8. `ConversationPage` → `MessageComposer` — `Xóa nháp, tắt busy`
9. `ConversationPage` → `Thành viên` — `Chèn tin #46 (Đã gửi), cuộn cuối, cập nhật hộp thư`
10. `Server` → `chatApi / apiFetch` — `429 / 400 ProblemDetail` · Nhánh `Hợp lệ` → `429 RATE_LIMITED (E4) hoặc 400 VALIDATION_FAILED (E1–E2)`
11. `chatApi / apiFetch` → `ConversationPage` — `ApiError (xử lý tại màn hình)`
12. `ConversationPage` → `MessageComposer` — `Giữ nháp, hiện lỗi tại chỗ và khóa tạm theo retryAfterSeconds`
13. `Server` → `chatApi / apiFetch` — `403 FEATURE_DISABLED / NETWORK_ERROR` · Nhánh `Hợp lệ` → `403 FEATURE_DISABLED (E10) hoặc lỗi mạng`
14. `chatApi / apiFetch` → `ConversationPage` — `ApiError`
15. `ConversationPage` → `Thành viên` — `Giữ nháp, hiện Toast "Hệ thống đang bận, vui lòng thử lại sau" + "Gửi lại"`
16. `Server` → `chatApi / apiFetch` — `403 / 404 / 401 ProblemDetail` · Nhánh `Hợp lệ` → `403 FORBIDDEN (E5, E14) / 404 NOT_FOUND (E13, E15, E16) / lỗi toàn cục (E9, E11)`
17. `chatApi / apiFetch` → `ConversationPage` — `Chuyển chế độ chỉ đọc, ErrorState 404 hoặc giao AppGate`
18. `Server` → `SseProvider` — `SSE chat.message + chat.read + notification.chat (tới tab/thành viên khác)`
19. `SseProvider` → `ConversationPage` — `Cập nhật luồng tin, hộp thư, badge chưa đọc (và popup nếu !muted)`

<!-- sequence-steps:end -->

#### Server

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter / AccountGate
    participant Ctrl as ChatWorkflowController
    participant Wf as ChatWorkflowServiceImpl
    participant MsgSvc as MessageServiceImpl (@Transactional)
    participant Repos as MemberRepo / MessageRepo
    participant Entities as Message / ConversationMember
    participant Realtime as ChatRealtime / NotificationService
    participant Sse as SseService

    Gate->>Ctrl: Đã xác thực phiên sid, vai trò DB và trạng thái ACTIVE (từ chối BANNED 403 / Guest 401)
    Ctrl->>Ctrl: FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser) (miễn ADMIN)
    Ctrl->>Wf: sendMessage(senderId, conversationId, content)
    Wf->>MsgSvc: send(senderId, conversationId, content)
    MsgSvc->>Repos: findByConversationIdAndUserIdForUpdate(convId, senderId)
    alt Người ngoài cuộc (E13, E15, E16)
        Repos-->>MsgSvc: Optional.empty() → ném NOT_FOUND (404)
    else Thành viên cũ LEFT/REMOVED (E14) hoặc 1-1 đối phương DELETED (E5)
        Repos-->>MsgSvc: Tư cách / đối phương không hợp lệ → ném FORBIDDEN (403)
    else Thành viên ACTIVE hợp lệ (1-1 khác DELETED hoặc nhóm chat)
        Repos-->>MsgSvc: ConversationMember (locked) + Conversation
        MsgSvc->>Entities: Message.create(conversation, senderId, content, now)
        Note over Entities: Kiểm không rỗng và <= 1.000 từ (lỗi -> 400 VALIDATION_FAILED)
        MsgSvc->>Repos: countRecentBySenderInConversation(convId, senderId, now - 60s)
        alt Đã có >= 30 tin trong (now - 60s, now] (E4)
            Repos-->>MsgSvc: count >= 30 → ném RATE_LIMITED (429 + Retry-After)
        else Dưới 30 tin (kể cả biên E7)
            MsgSvc->>Repos: save(message) → INSERT messages (#46)
            MsgSvc->>Entities: senderMember.advanceLastRead(savedMessage)
            Note over MsgSvc: Flush UPDATE last_read_message_id và COMMIT giao dịch PostgreSQL
            MsgSvc-->>Wf: SendMessageResult (MessageView, activeMemberIds, eligibleRecipients)
            Wf->>Realtime: Sau commit: pushMessage + pushRead + pushChatNotification (kiểm MuteService & unreadCount)
            Realtime->>Sse: sendToAll(chat.message, chat.read) & send(notification.chat)
            Wf-->>Ctrl: MessageView
            Ctrl-->>Gate: 201 Created (MessageResponse)
        end
    end
```

[![Sơ đồ tuần tự Server — M16 Gửi tin nhắn](diagrams/report-send-server-sequence.svg)](diagrams/report-send-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter / AccountGate` → `ChatWorkflowController` — `Đã xác thực phiên sid, vai trò DB và trạng thái ACTIVE (từ chối BANNED 403 / Guest 401)`
2. `ChatWorkflowController` → `ChatWorkflowController` — `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser) (miễn ADMIN)`
3. `ChatWorkflowController` → `ChatWorkflowServiceImpl` — `sendMessage(senderId, conversationId, content)`
4. `ChatWorkflowServiceImpl` → `MessageServiceImpl (@Transactional)` — `send(senderId, conversationId, content)`
5. `MessageServiceImpl (@Transactional)` → `MemberRepo / MessageRepo` — `findByConversationIdAndUserIdForUpdate(convId, senderId)`
6. `MemberRepo / MessageRepo` → `MessageServiceImpl (@Transactional)` — `Optional.empty() → ném NOT_FOUND (404)` · Nhánh `Người ngoài cuộc (E13, E15, E16)`
7. `MemberRepo / MessageRepo` → `MessageServiceImpl (@Transactional)` — `Tư cách / đối phương không hợp lệ → ném FORBIDDEN (403)` · Nhánh `Thành viên cũ LEFT/REMOVED (E14) hoặc 1-1 đối phương DELETED (E5)`
8. `MemberRepo / MessageRepo` → `MessageServiceImpl (@Transactional)` — `ConversationMember (locked) + Conversation` · Nhánh `Thành viên ACTIVE hợp lệ (1-1 khác DELETED hoặc nhóm chat)`
9. `MessageServiceImpl (@Transactional)` → `Message / ConversationMember` — `Message.create(conversation, senderId, content, now)`
10. `MessageServiceImpl (@Transactional)` → `MemberRepo / MessageRepo` — `countRecentBySenderInConversation(convId, senderId, now - 60s)`
   - Ngữ cảnh: `Kiểm không rỗng và <= 1.000 từ (lỗi -> 400 VALIDATION_FAILED)`
11. `MemberRepo / MessageRepo` → `MessageServiceImpl (@Transactional)` — `count >= 30 → ném RATE_LIMITED (429 + Retry-After)` · Nhánh `Thành viên ACTIVE hợp lệ (1-1 khác DELETED hoặc nhóm chat)` → `Đã có >= 30 tin trong (now - 60s, now] (E4)`
12. `MessageServiceImpl (@Transactional)` → `MemberRepo / MessageRepo` — `save(message) → INSERT messages (#46)` · Nhánh `Thành viên ACTIVE hợp lệ (1-1 khác DELETED hoặc nhóm chat)` → `Dưới 30 tin (kể cả biên E7)`
13. `MessageServiceImpl (@Transactional)` → `Message / ConversationMember` — `senderMember.advanceLastRead(savedMessage)`
14. `MessageServiceImpl (@Transactional)` → `ChatWorkflowServiceImpl` — `SendMessageResult (MessageView, activeMemberIds, eligibleRecipients)`
   - Ngữ cảnh: `Flush UPDATE last_read_message_id và COMMIT giao dịch PostgreSQL`
15. `ChatWorkflowServiceImpl` → `ChatRealtime / NotificationService` — `Sau commit: pushMessage + pushRead + pushChatNotification (kiểm MuteService & unreadCount)`
16. `ChatRealtime / NotificationService` → `SseService` — `sendToAll(chat.message, chat.read) & send(notification.chat)`
17. `ChatWorkflowServiceImpl` → `ChatWorkflowController` — `MessageView`
18. `ChatWorkflowController` → `RequestGateFilter / AccountGate` — `201 Created (MessageResponse)`

<!-- sequence-steps:end -->
