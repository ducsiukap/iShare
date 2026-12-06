# M16 · Chi tiết gửi, đọc và quản lý tin nhắn

[Phân tích, thành phần giao diện và lớp](analysis-design.md) · [Báo cáo mục 5](report.md)

## 1. Hợp đồng biên dùng chung

Tất cả path dưới đây có tiền tố `/api/v1`. Controller lấy `userId` từ principal đã được RequestGateFilter/AccountGate xử lý. MessageController chỉ bind request rồi gọi owner tương ứng. Tên DTO, kiểu cursor và mã lỗi chat bên dưới là hợp đồng thiết kế dự kiến; cây nguồn hiện mới có skeleton. Định tuyến, tên lớp đã nêu trong ARCH và hành vi SC được dùng làm ràng buộc.

| HTTP | Owner và input | Kết quả thành công | Client đọc kết quả |
|---|---|---|---|
| POST /conversations/direct | ConversationController.openDirect(principal,{otherUserId}) → ConversationServiceImpl.openDirect(userId,otherUserId) | 200 {conversationId} cho cả tạo/tái dùng | điều hướng /messages/:id |
| GET /conversations?cursor= | ConversationController.inbox(principal,cursor) → ConversationServiceImpl.inbox(userId,cursor) | 200 {items,nextCursor,unreadConversationCount} | nối trang; badge lấy số từ toàn tập đủ quyền |
| GET /conversations/{id} | ConversationController.get(principal,id) → ConversationServiceImpl.get(userId,id) | 200 {id,type,title,avatar,membershipStatus,canSend,lastReadMessageId} | hiển thị heading và composer theo khả năng |
| GET /conversations/{id}/messages?cursor= | MessageController.history(principal,id,cursor) → MessageServiceImpl.history(userId,id,cursor) | 200 {items,nextCursor,latestReceipt} | trang đầu thay snapshot; trang cũ prepend giữ anchor |
| POST /conversations/{id}/messages | MessageController.send(principal,id,{content}) → ChatWorkflowServiceImpl.send(userId,id,content) | 201 MessageView | upsert theo id; chỉ xóa draft đã gửi thành công, giữ nội dung đang gõ tiếp |
| POST /conversations/{id}/read | MessageController.markRead(principal,id,{lastMessageId}) → ChatWorkflowServiceImpl.markRead(userId,id,lastMessageId) | 204, kể cả mốc không tiến | clear riêng candidate đã được ack; đồng bộ receipt/badge |
| POST /messages/{id}/recall | MessageController.recall(principal,id) → ChatWorkflowServiceImpl.recall(userId,id) | 204, sự kiện hoặc refetch trả placeholder | đóng dialog, thay đúng ID, không đổi vị trí |

`MessageView={id,conversationId,author:{id,displayName,avatar},content,sentAt,isRecalled}`. Tin thu hồi có content=null và client dùng chuỗi “Tin nhắn đã bị thu hồi”. Dòng hộp thư `ConversationView={id,type,title,avatar,snippet,lastMessageAt,unread,membershipStatus}`. Receipt `{messageId,state,readers[]}` là nullable, gắn vào tin cuối nếu được phép. Tất cả Instant truyền UTC, FE định dạng Asia/Ho_Chi_Minh; offset client không quyết định hạn thu hồi.

| Status · code dự kiến | Nguyên nhân | Client xử lý |
|---|---|---|
| 401 · AUTH_REQUIRED | Guest/phiên hết | Gate đăng nhập |
| 403 · ACCOUNT_BANNED / CHAT_ACCESS_DENIED | Tài khoản bị ban hoặc ngoài phạm vi | AppGate tới /banned nếu ban; trang hoặc action hiển thị từ chối, bỏ tải tiếp |
| 503 · CHAT_DISABLED | Cờ tắt, actor không phải ADMIN hệ thống ACTIVE | “Hệ thống đang bận, vui lòng thử lại sau”; giữ điểm vào và badge, không tự phát lại mutation |
| 400 · SELF_DIRECT / INVALID_CHAT_CONTENT / INVALID_READ_CANDIDATE / INVALID_CURSOR | Lỗi đích, dữ liệu, mốc không thuộc cuộc và cursor không hợp lệ | lỗi tại nơi phát sinh, giữ draft; cursor hỏng cho tải lại trang đầu |
| 403 · CHAT_MEMBER_REQUIRED / RECALL_NOT_OWNER | Former đòi ghi hoặc không sở hữu tin | giữ read-only/lỗi dialog, không cập nhật thành công giả |
| 409 · RECIPIENT_UNAVAILABLE / RECIPIENT_DELETED / RECALL_EXPIRED / ALREADY_RECALLED | Đích cuộc mới không ACTIVE, peer cũ đã xóa, hết hạn hoặc đã thu hồi | giữ lịch sử/draft; recall hết hạn hoặc đã thu hồi thì tải lại tình trạng |
| 429 · CHAT_RATE_LIMITED | Đủ 30 tin trong cửa sổ | giữ draft; người gửi thử lại sau |
| 404 · CHAT_RESOURCE_NOT_FOUND | Cuộc/tin không tồn tại hoặc truy cập ID tin không đủ quyền nếu cần chống lộ | hiển thị lỗi an toàn |
| 5xx / mạng | Lỗi luồng kỹ thuật | giữ draft/kết quả đã tải, refetch để đối soát trước khi người dùng chủ động gửi lại |

## 2. Phía client · Từ điểm vào đến xử lý tin

```mermaid
sequenceDiagram
  autonumber
  actor U as Thành viên
  participant Entry as ProfileMessageButton / MessagesPage
  participant Page as ConversationPage
  participant Timeline as MessageTimeline
  participant Action as Composer / RecallDialog
  participant View as ChatViewContext
  participant API as ChatApi
  participant F as apiFetch
  participant S as Server
  alt Mở từ hồ sơ
    U->>Entry: onClick(otherUserId)
    Entry->>API: openDirect(otherUserId)
    API->>F: POST /conversations/direct {otherUserId}
    F->>S: HTTP request
    S-->>F: 200 {conversationId} hoặc status và code
    F-->>API: dữ liệu hoặc lỗi
    API-->>Entry: conversationId hoặc ChatError
  else Mở từ hộp thư
    U->>Entry: loadInbox() / loadNext(cursor)
    Entry->>API: inbox(cursor)
    API->>F: GET /conversations?cursor=
    F->>S: HTTP request
    S-->>F: 200 inboxPage hoặc status và code
    F-->>API: dữ liệu hoặc lỗi
    API-->>Entry: items, nextCursor, unreadConversationCount
    U->>Entry: Chọn dòng cuộc
  end
  alt Đã có conversationId và còn quyền
    Entry->>Page: open(conversationId)
    Page->>API: conversation(conversationId)
    API->>F: GET /conversations/{id}
    F->>S: HTTP request
    S-->>F: 200 metadata hoặc status và code
    F-->>Page: metadata qua ChatApi hoặc ChatError
    Page->>API: history(conversationId,null)
    API->>F: GET /conversations/{id}/messages
    F->>S: HTTP request
    S-->>F: trang mới nhất hoặc status và code
    F-->>Page: page qua ChatApi hoặc ChatError
    alt Metadata và trang đầu hợp lệ
      Page->>Timeline: render items, latestReceipt
      Page->>View: enter(conversationId)
      opt Current và tab hiện, đã render tin cuối
        Page->>API: markRead(conversationId,latestId)
        API->>F: POST /conversations/{id}/read {lastMessageId}
        F->>S: HTTP request
        S-->>F: 204 hoặc status và code
        F-->>Page: ack hoặc ChatError qua ChatApi
      end
      loop Người dùng cuộn lên khi còn trang cũ
        U->>Timeline: Cuộn tới đầu
        Timeline->>Page: loadOlder(olderCursor)
        Page->>API: history(conversationId,olderCursor)
        API->>F: GET history với cursor cũ
        F->>S: HTTP request
        S-->>F: 200 page hoặc status và code
        F-->>Page: page hoặc ChatError qua ChatApi
        Page->>Timeline: prependKeepingAnchor(page) nếu thành công
      end
      opt Current gửi hoặc thu hồi
        U->>Action: Gửi text hoặc xác nhận thu hồi
        Action->>Page: submit(content) hoặc confirmRecall()
        Page->>API: send(conversationId,content) hoặc recall(messageId)
        API->>F: POST messages hoặc POST recall
        F->>S: HTTP request
        S-->>F: 201 MessageView hoặc 204 hoặc status và code
        F-->>Page: kết quả qua ChatApi
        alt Thành công
          Page->>Timeline: upsert tin hoặc thay placeholder theo id
          Page-->>Action: reset draft đã gửi hoặc đóng dialog
        else Bị từ chối
          Page-->>Action: giữ draft/dialog và hiển thị lỗi theo code
        end
      end
    else Lỗi mở lịch sử
      Page->>View: leave() với conversationId tương ứng
    end
  else Lỗi từ điểm vào
    Entry-->>U: báo lỗi theo status và code
  end
```
![Tuần tự client mở và thao tác trên cuộc](diagrams/client-interaction.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Thành viên` → `ProfileMessageButton / MessagesPage` — `onClick(otherUserId)` · Nhánh `Mở từ hồ sơ`
2. `ProfileMessageButton / MessagesPage` → `ChatApi` — `openDirect(otherUserId)`
3. `ChatApi` → `apiFetch` — `POST /conversations/direct {otherUserId}`
4. `apiFetch` → `Server` — `HTTP request`
5. `Server` → `apiFetch` — `200 {conversationId} hoặc status và code`
6. `apiFetch` → `ChatApi` — `dữ liệu hoặc lỗi`
7. `ChatApi` → `ProfileMessageButton / MessagesPage` — `conversationId hoặc ChatError`
8. `Thành viên` → `ProfileMessageButton / MessagesPage` — `loadInbox() / loadNext(cursor)` · Nhánh `Mở từ hộp thư`
9. `ProfileMessageButton / MessagesPage` → `ChatApi` — `inbox(cursor)`
10. `ChatApi` → `apiFetch` — `GET /conversations?cursor=`
11. `apiFetch` → `Server` — `HTTP request`
12. `Server` → `apiFetch` — `200 inboxPage hoặc status và code`
13. `apiFetch` → `ChatApi` — `dữ liệu hoặc lỗi`
14. `ChatApi` → `ProfileMessageButton / MessagesPage` — `items, nextCursor, unreadConversationCount`
15. `Thành viên` → `ProfileMessageButton / MessagesPage` — `Chọn dòng cuộc`
16. `ProfileMessageButton / MessagesPage` → `ConversationPage` — `open(conversationId)` · Nhánh `Đã có conversationId và còn quyền`
17. `ConversationPage` → `ChatApi` — `conversation(conversationId)`
18. `ChatApi` → `apiFetch` — `GET /conversations/{id}`
19. `apiFetch` → `Server` — `HTTP request`
20. `Server` → `apiFetch` — `200 metadata hoặc status và code`
21. `apiFetch` → `ConversationPage` — `metadata qua ChatApi hoặc ChatError`
22. `ConversationPage` → `ChatApi` — `history(conversationId,null)`
23. `ChatApi` → `apiFetch` — `GET /conversations/{id}/messages`
24. `apiFetch` → `Server` — `HTTP request`
25. `Server` → `apiFetch` — `trang mới nhất hoặc status và code`
26. `apiFetch` → `ConversationPage` — `page qua ChatApi hoặc ChatError`
27. `ConversationPage` → `MessageTimeline` — `render items, latestReceipt` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ`
28. `ConversationPage` → `ChatViewContext` — `enter(conversationId)`
29. `ConversationPage` → `ChatApi` — `markRead(conversationId,latestId)` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ` → `Current và tab hiện, đã render tin cuối`
30. `ChatApi` → `apiFetch` — `POST /conversations/{id}/read {lastMessageId}`
31. `apiFetch` → `Server` — `HTTP request`
32. `Server` → `apiFetch` — `204 hoặc status và code`
33. `apiFetch` → `ConversationPage` — `ack hoặc ChatError qua ChatApi`
34. `Thành viên` → `MessageTimeline` — `Cuộn tới đầu` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ` → `Người dùng cuộn lên khi còn trang cũ`
35. `MessageTimeline` → `ConversationPage` — `loadOlder(olderCursor)`
36. `ConversationPage` → `ChatApi` — `history(conversationId,olderCursor)`
37. `ChatApi` → `apiFetch` — `GET history với cursor cũ`
38. `apiFetch` → `Server` — `HTTP request`
39. `Server` → `apiFetch` — `200 page hoặc status và code`
40. `apiFetch` → `ConversationPage` — `page hoặc ChatError qua ChatApi`
41. `ConversationPage` → `MessageTimeline` — `prependKeepingAnchor(page) nếu thành công`
42. `Thành viên` → `Composer / RecallDialog` — `Gửi text hoặc xác nhận thu hồi` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ` → `Current gửi hoặc thu hồi`
43. `Composer / RecallDialog` → `ConversationPage` — `submit(content) hoặc confirmRecall()`
44. `ConversationPage` → `ChatApi` — `send(conversationId,content) hoặc recall(messageId)`
45. `ChatApi` → `apiFetch` — `POST messages hoặc POST recall`
46. `apiFetch` → `Server` — `HTTP request`
47. `Server` → `apiFetch` — `201 MessageView hoặc 204 hoặc status và code`
48. `apiFetch` → `ConversationPage` — `kết quả qua ChatApi`
49. `ConversationPage` → `MessageTimeline` — `upsert tin hoặc thay placeholder theo id` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ` → `Current gửi hoặc thu hồi` → `Thành công`
50. `ConversationPage` → `Composer / RecallDialog` — `reset draft đã gửi hoặc đóng dialog`
51. `ConversationPage` → `Composer / RecallDialog` — `giữ draft/dialog và hiển thị lỗi theo code` · Nhánh `Đã có conversationId và còn quyền` → `Metadata và trang đầu hợp lệ` → `Current gửi hoặc thu hồi` → `Bị từ chối`
52. `ConversationPage` → `ChatViewContext` — `leave() với conversationId tương ứng` · Nhánh `Đã có conversationId và còn quyền` → `Lỗi mở lịch sử`
53. `ProfileMessageButton / MessagesPage` → `Thành viên` — `báo lỗi theo status và code` · Nhánh `Lỗi từ điểm vào`

<!-- sequence-steps:end -->

Khi rời route, logout hoặc lượt mở trang mới hết quyền, xóa context cuộc cũ và hủy callback cũ theo route/session. `ConversationPage` xác định canRecall dựa trên người gửi, server time gần nhất và trạng thái tin; server kiểm lại authoritative. Mutation gửi/thu hồi disable nút đang pending. Một tin SSE đến trước response vẫn có một bubble vì ID là khóa cache. Khi chỉ tải trang cũ, giữ element neo và offset sau khi DOM đổi; thao tác này không đưa mốc về đầu trang cũ.

```mermaid
sequenceDiagram
  autonumber
  participant S as Server
  participant Stream as ChatStream
  participant Page as ConversationPage
  participant Timeline as MessageTimeline
  participant View as ChatViewContext
  participant Badge as ChatIndicator
  participant API as ChatApi
  participant F as apiFetch
  Stream->>S: GET /api/v1/stream với phiên hiện tại
  alt chat.message
    S-->>Stream: MessageView
    Stream->>Badge: refreshUnread()
    opt Cùng cuộc hiện tại và có quyền
      Stream->>Page: applyStream(chat.message)
      Page->>Timeline: upsert(message)
      alt tab hiện và đang ở cuối
        Page->>Page: requestVisibleRead()
      else Ẩn hoặc đang đọc cũ
        Page->>Timeline: showNewMessages() và giữ anchor
      end
    end
  else chat.recalled hoặc chat.read
    S-->>Stream: conversationId, messageId hoặc userId và lastReadMessageId
    Stream->>Page: applyStream(event)
    Page->>API: history(conversationId,null) nếu cần snapshot receipt
    Stream->>Badge: refreshUnread()
  else notification.chat
    S-->>Stream: conversationId, messageId, senderName, preview
    Stream->>Badge: maybeShowPopup(event)
    Badge->>View: isViewing(conversationId)
    View-->>Badge: route và trạng thái hiển thị
    Badge->>Badge: Hiện popup nếu app hiện, khác cuộc đang xem, chưa xử lý messageId
  else Reconnect
    Stream->>Page: reload metadata và trang mới nhất theo quyền mới
    Stream->>Badge: refreshUnread()
  end
  opt tab hiện và ở cuối sau render hoặc vừa quay lại
    Page->>API: markRead(conversationId,latestVisibleId)
    API->>F: POST /conversations/{id}/read
    F->>S: HTTP request
    S-->>F: 204 hoặc status và code
    F-->>Page: ack hoặc ChatError qua ChatApi
  end
  Badge->>API: inbox(null)
  API->>F: GET /conversations
  F->>S: HTTP request
  S-->>F: 200 inbox gồm unreadConversationCount hoặc status và code
  F-->>Badge: count hoặc ChatError qua ChatApi
```
![Tuần tự client nhận thời gian thực và đồng bộ M07](diagrams/client-stream.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ChatStream` → `Server` — `GET /api/v1/stream với phiên hiện tại`
2. `Server` → `ChatStream` — `MessageView` · Nhánh `chat.message`
3. `ChatStream` → `ChatIndicator` — `refreshUnread()`
4. `ChatStream` → `ConversationPage` — `applyStream(chat.message)` · Nhánh `chat.message` → `Cùng cuộc hiện tại và có quyền`
5. `ConversationPage` → `MessageTimeline` — `upsert(message)`
6. `ConversationPage` → `ConversationPage` — `requestVisibleRead()` · Nhánh `chat.message` → `Cùng cuộc hiện tại và có quyền` → `tab hiện và đang ở cuối`
7. `ConversationPage` → `MessageTimeline` — `showNewMessages() và giữ anchor` · Nhánh `chat.message` → `Cùng cuộc hiện tại và có quyền` → `Ẩn hoặc đang đọc cũ`
8. `Server` → `ChatStream` — `conversationId, messageId hoặc userId và lastReadMessageId` · Nhánh `chat.recalled hoặc chat.read`
9. `ChatStream` → `ConversationPage` — `applyStream(event)`
10. `ConversationPage` → `ChatApi` — `history(conversationId,null) nếu cần snapshot receipt`
11. `ChatStream` → `ChatIndicator` — `refreshUnread()`
12. `Server` → `ChatStream` — `conversationId, messageId, senderName, preview` · Nhánh `notification.chat`
13. `ChatStream` → `ChatIndicator` — `maybeShowPopup(event)`
14. `ChatIndicator` → `ChatViewContext` — `isViewing(conversationId)`
15. `ChatViewContext` → `ChatIndicator` — `route và trạng thái hiển thị`
16. `ChatIndicator` → `ChatIndicator` — `Hiện popup nếu app hiện, khác cuộc đang xem, chưa xử lý messageId`
17. `ChatStream` → `ConversationPage` — `reload metadata và trang mới nhất theo quyền mới` · Nhánh `Reconnect`
18. `ChatStream` → `ChatIndicator` — `refreshUnread()`
19. `ConversationPage` → `ChatApi` — `markRead(conversationId,latestVisibleId)` · Nhánh `tab hiện và ở cuối sau render hoặc vừa quay lại`
20. `ChatApi` → `apiFetch` — `POST /conversations/{id}/read`
21. `apiFetch` → `Server` — `HTTP request`
22. `Server` → `apiFetch` — `204 hoặc status và code`
23. `apiFetch` → `ConversationPage` — `ack hoặc ChatError qua ChatApi`
24. `ChatIndicator` → `ChatApi` — `inbox(null)`
25. `ChatApi` → `apiFetch` — `GET /conversations`
26. `apiFetch` → `Server` — `HTTP request`
27. `Server` → `apiFetch` — `200 inbox gồm unreadConversationCount hoặc status và code`
28. `apiFetch` → `ChatIndicator` — `count hoặc ChatError qua ChatApi`

<!-- sequence-steps:end -->

Cờ Chat tắt không xóa badge đang có. `ChatIndicator` gom invalidate inbox và đọc số từ query; thứ tự SSE có thể đảo nên `chat.read` và `chat.recalled` áp dụng ID hoặc refetch snapshot đồng thời, không thay toàn bộ lịch sử đã tải bằng một trang. Sau reconnect chưa có cam kết replay; tải lại metadata, trang mới và badge, bỏ event stale theo session. M07 nhận route cuộc đang mở từ ChatViewContext trong tab hiện hành; không mở API lưu route toàn tài khoản. Bỏ popup khi tab ẩn, app đóng hoặc cuộc đó đang xem, kể cả đang cuộn đọc cũ. Popup của tin cũ khi đổi route không được tái phát.

## 3. Phía server · Mở DM, hộp thư và lịch sử

```mermaid
sequenceDiagram
  autonumber
  participant C as ConversationController / MessageController
  participant CS as ConversationServiceImpl
  participant MS as MessageServiceImpl
  participant P as ChatAccessPolicy
  participant CR as ConversationRepository
  participant MR as ConversationMemberRepository
  participant R as MessageRepository
  participant Conv as Conversation
  participant Member as ConversationMember
  participant Map as ChatViewMapper
  alt POST direct
    C->>CS: openDirect(principal.userId,otherUserId)
    CS->>P: checkActor(userId)
    CS->>CS: reject self, order pair, acquire transaction pair lock
    CS->>CR: findDirectByPair(firstId,secondId)
    CR-->>CS: existing hoặc empty
    alt Đã có cặp
      CS-->>C: existing.id
    else Chưa có và đích ACTIVE
      CS->>Conv: direct()
      Conv-->>CS: type DIRECT, name null, isApprovalOn false, inviteLink null
      CS->>CR: save(conversation)
      CR-->>CS: conversation.id
      loop Mỗi userId trong cặp
        CS->>Member: activeDirect(conversationId,userId)
        Member-->>CS: status ACTIVE, role MEMBER, leftAt/lastReadMessageId null
      end
      CS->>MR: saveAll(twoMembers)
      CS->>CS: commit
      CS-->>C: conversation.id
    else Chưa có và đích không ACTIVE
      CS-->>C: RECIPIENT_UNAVAILABLE
    end
  else GET inbox hoặc metadata
    C->>CS: inbox(userId,cursor) hoặc get(userId,id)
    CS->>P: checkActor(userId) hoặc checkConversation(userId,id,HISTORY)
    CS->>CR: findInbox(userId,cursor,21) hoặc findById(id)
    CR-->>CS: scoped rows hoặc conversation
    CS->>Map: toInboxRow(conversation,member,visibleLast) hoặc metadata projection
    Map-->>CS: danh tính, snippet và cờ quyền ở phạm vi được thấy
    CS-->>C: InboxView hoặc ConversationDetailView
  else GET history
    C->>MS: history(principal.userId,id,cursor)
    MS->>P: checkConversation(userId,id,HISTORY)
    P-->>MS: ChatScope current hoặc former với cutoff
    MS->>R: findVisiblePage(id,cutoff,cursor,21)
    R-->>MS: messages, giới hạn theo cutoff
    loop Mỗi dòng trả trong trang
      MS->>Map: toMessageView(message,authorProjection)
      Map-->>MS: MessageView đã che content nếu recall
    end
    opt Trang đầu của current, có tin cuối
      MS->>MR: findReadMarks(id)
      MR-->>MS: reader marks hiện tại
      MS->>Map: toReceipt(latest,viewerId,readers)
      Map-->>MS: ReceiptView riêng cho viewer
    end
    MS-->>C: MessagePageView
  end
  Note over C,P: ChatError từ bất kỳ guard nào dừng lệnh trước ghi hoặc truy xuất vượt quyền
  C->>C: map 200 hoặc status và error code
```
![Tuần tự server đọc dữ liệu và mở trò chuyện](diagrams/server-open-read.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ConversationController / MessageController` → `ConversationServiceImpl` — `openDirect(principal.userId,otherUserId)` · Nhánh `POST direct`
2. `ConversationServiceImpl` → `ChatAccessPolicy` — `checkActor(userId)`
3. `ConversationServiceImpl` → `ConversationServiceImpl` — `reject self, order pair, acquire transaction pair lock`
4. `ConversationServiceImpl` → `ConversationRepository` — `findDirectByPair(firstId,secondId)`
5. `ConversationRepository` → `ConversationServiceImpl` — `existing hoặc empty`
6. `ConversationServiceImpl` → `ConversationController / MessageController` — `existing.id` · Nhánh `POST direct` → `Đã có cặp`
7. `ConversationServiceImpl` → `Conversation` — `direct()` · Nhánh `POST direct` → `Chưa có và đích ACTIVE`
8. `Conversation` → `ConversationServiceImpl` — `type DIRECT, name null, isApprovalOn false, inviteLink null`
9. `ConversationServiceImpl` → `ConversationRepository` — `save(conversation)`
10. `ConversationRepository` → `ConversationServiceImpl` — `conversation.id`
11. `ConversationServiceImpl` → `ConversationMember` — `activeDirect(conversationId,userId)` · Nhánh `POST direct` → `Chưa có và đích ACTIVE` → `Mỗi userId trong cặp`
12. `ConversationMember` → `ConversationServiceImpl` — `status ACTIVE, role MEMBER, leftAt/lastReadMessageId null`
13. `ConversationServiceImpl` → `ConversationMemberRepository` — `saveAll(twoMembers)` · Nhánh `POST direct` → `Chưa có và đích ACTIVE`
14. `ConversationServiceImpl` → `ConversationServiceImpl` — `commit`
15. `ConversationServiceImpl` → `ConversationController / MessageController` — `conversation.id`
16. `ConversationServiceImpl` → `ConversationController / MessageController` — `RECIPIENT_UNAVAILABLE` · Nhánh `POST direct` → `Chưa có và đích không ACTIVE`
17. `ConversationController / MessageController` → `ConversationServiceImpl` — `inbox(userId,cursor) hoặc get(userId,id)` · Nhánh `GET inbox hoặc metadata`
18. `ConversationServiceImpl` → `ChatAccessPolicy` — `checkActor(userId) hoặc checkConversation(userId,id,HISTORY)`
19. `ConversationServiceImpl` → `ConversationRepository` — `findInbox(userId,cursor,21) hoặc findById(id)`
20. `ConversationRepository` → `ConversationServiceImpl` — `scoped rows hoặc conversation`
21. `ConversationServiceImpl` → `ChatViewMapper` — `toInboxRow(conversation,member,visibleLast) hoặc metadata projection`
22. `ChatViewMapper` → `ConversationServiceImpl` — `danh tính, snippet và cờ quyền ở phạm vi được thấy`
23. `ConversationServiceImpl` → `ConversationController / MessageController` — `InboxView hoặc ConversationDetailView`
24. `ConversationController / MessageController` → `MessageServiceImpl` — `history(principal.userId,id,cursor)` · Nhánh `GET history`
25. `MessageServiceImpl` → `ChatAccessPolicy` — `checkConversation(userId,id,HISTORY)`
26. `ChatAccessPolicy` → `MessageServiceImpl` — `ChatScope current hoặc former với cutoff`
27. `MessageServiceImpl` → `MessageRepository` — `findVisiblePage(id,cutoff,cursor,21)`
28. `MessageRepository` → `MessageServiceImpl` — `messages, giới hạn theo cutoff`
29. `MessageServiceImpl` → `ChatViewMapper` — `toMessageView(message,authorProjection)` · Nhánh `GET history` → `Mỗi dòng trả trong trang`
30. `ChatViewMapper` → `MessageServiceImpl` — `MessageView đã che content nếu recall`
31. `MessageServiceImpl` → `ConversationMemberRepository` — `findReadMarks(id)` · Nhánh `GET history` → `Trang đầu của current, có tin cuối`
32. `ConversationMemberRepository` → `MessageServiceImpl` — `reader marks hiện tại`
33. `MessageServiceImpl` → `ChatViewMapper` — `toReceipt(latest,viewerId,readers)`
34. `ChatViewMapper` → `MessageServiceImpl` — `ReceiptView riêng cho viewer`
35. `MessageServiceImpl` → `ConversationController / MessageController` — `MessagePageView` · Nhánh `GET history`
36. `ConversationController / MessageController` → `ConversationController / MessageController` — `map 200 hoặc status và error code`
   - Ngữ cảnh: `ChatError từ bất kỳ guard nào dừng lệnh trước ghi hoặc truy xuất vượt quyền`

<!-- sequence-steps:end -->

`checkActor(userId)`: security gate kiểm phiên và trạng thái ACTIVE, sau đó cờ Chat. Admin hệ thống ACTIVE qua cờ, vẫn tuân quyền membership/ownership/rate. `checkConversation` đọc ConversationMember và Conversation, trả current nếu ACTIVE, former có cutoff nếu còn lịch sử của GROUP và operation read-only; tài khoản chưa từng là thành viên bị từ chối. Storage ghi role MEMBER cho DIRECT để đáp ứng NOT NULL của DB, permission DIRECT không dựa vào role. Dùng phép < cutoff tại query cho cả snippet, giờ, sắp xếp, history và unread. Không dùng stream để tiết lộ ID hoặc receipt sau cutoff.

`findInbox` join membership theo user, lọc DM rỗng, lấy latestVisible từ mỗi cuộc, left join mốc cùng conversation id. Sắp dần xuống theo thời gian tin cuối rồi ID cuộc, nhóm rỗng đứng cuối. Query tổng count distinct conversation theo đúng điều kiện unread, bỏ ảnh hưởng cursor. `findVisiblePage` lấy descending theo (sentAt,id), limit 21 để xác định nextCursor, đảo 20 phần tử trả theo thứ tự timeline. Cursor gắn conversationId/scope và giá trị biên, không mở rộng cutoff từ request. Nguồn data danh tính M01/M02 tra theo lô user ID; nếu DEACTIVATED dùng “Tài khoản tạm thời vô hiệu hoá” và avatar mặc định, nếu DELETED dùng “[Người dùng đã xóa]”; BANNED giữ hiển thị theo profile.

## 4. Phía server · Gửi, ghi mốc đọc và thu hồi

```mermaid
sequenceDiagram
  autonumber
  participant C as MessageController
  participant W as ChatWorkflowServiceImpl
  participant S as MessageServiceImpl
  participant P as ChatAccessPolicy
  participant MR as ConversationMemberRepository
  participant R as MessageRepository
  participant M as Message
  participant Member as ConversationMember
  participant Map as ChatViewMapper
  participant RT as ChatRealtime
  participant Mute as MuteService
  participant N as NotificationService
  C->>W: send(userId,cid,content) hoặc markRead(userId,cid,lastMessageId) hoặc recall(userId,mid)
  W->>S: Gọi command tương ứng trong transaction
  S->>P: checkActor(userId)
  alt Send
    S->>P: checkConversation(userId,cid,SEND) và kiểm peer DIRECT
    S->>MR: lockMember(cid,userId) và kiểm lại ACTIVE
    S->>S: Kiểm payload, lấy now server, đếm từ 1 tới 1000
    S->>R: countSentInWindow(cid,userId,now-60s,now)
    R-->>S: count
    alt Đủ quyền và count nhỏ hơn 30
      S->>M: create(cid,userId,content,now)
      M-->>S: Message mới, isRecalled=false
      S->>R: save(message), flush để lấy id
      R-->>S: tin đã lưu, id và sentAt
      S->>Member: advanceRead(saved,currentMarkMessage)
      Member-->>S: true nếu lastReadMessageId tăng
      S->>MR: save(member) khi tăng
      S->>Map: toMessageView(saved,authorProjection)
      Map-->>S: MessageView
      S-->>W: MessageView và context afterCommit
    else Validation hoặc rate lỗi
      S-->>W: ChatError, rollback
    end
  else Mark read
    S->>P: checkConversation(userId,cid,MARK_READ)
    S->>MR: lockMember(cid,userId) và kiểm lại ACTIVE
    S->>R: findByConversationAndId(cid,lastMessageId)
    R-->>S: candidate hoặc empty
    alt Candidate hợp lệ
      S->>Member: advanceRead(candidate,currentMarkMessage)
      Member-->>S: true nếu lastReadMessageId tăng
      opt Mốc tăng
        S->>MR: save(member)
      end
      S-->>W: void, đăng ký pushRead chỉ nếu mốc tăng
    else Candidate sai cuộc hoặc thiếu
      S-->>W: INVALID_READ_CANDIDATE, rollback
    end
  else Recall
    S->>R: findByIdForUpdate(mid)
    R-->>S: Message cùng conversationId
    S->>P: checkConversation(userId,cid,RECALL)
    S->>MR: lockMember(cid,userId) và kiểm lại ACTIVE
    S->>M: recall(userId,now)
    alt Owner và còn hạn và chưa thu hồi
      M-->>S: isRecalled=true
      S->>R: save(message)
      S-->>W: void, context gồm cid và mid
    else Không hợp lệ
      M-->>S: RECALL_NOT_OWNER, RECALL_EXPIRED hoặc ALREADY_RECALLED
      S-->>W: ChatError, rollback
    end
  end
  alt Commit thành công
    W->>W: run afterCommit callback
    alt Tin mới
      W->>RT: pushMessage(cid,messageView)
      loop Thành viên hiện tại đủ quyền khác sender
        W->>Mute: isChatPopupMuted(userId,cid)
        opt Có phiên nhận và chưa mute
          W->>N: pushChatPopup(userId,conversationId/messageId/senderName/preview)
        end
      end
      W->>N: refreshChatUnread(affectedUserIds)
    else Thu hồi
      W->>RT: pushRecall(cid,mid)
    else Mốc đọc đã tiến
      W->>RT: pushRead(cid,userId,lastMessageId)
      W->>N: refreshChatUnread(userId)
    end
    W-->>C: MessageView hoặc void
    C->>C: 201 + MessageView hoặc 204
  else Guard lỗi hoặc rollback
    W-->>C: ChatError hoặc lỗi persistence
    C->>C: map status/code, không đẩy sự kiện
  end
```
![Tuần tự server ghi Entity và giao sự kiện sau commit](diagrams/server-commands.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `MessageController` → `ChatWorkflowServiceImpl` — `send(userId,cid,content) hoặc markRead(userId,cid,lastMessageId) hoặc recall(userId,mid)`
2. `ChatWorkflowServiceImpl` → `MessageServiceImpl` — `Gọi command tương ứng trong transaction`
3. `MessageServiceImpl` → `ChatAccessPolicy` — `checkActor(userId)`
4. `MessageServiceImpl` → `ChatAccessPolicy` — `checkConversation(userId,cid,SEND) và kiểm peer DIRECT` · Nhánh `Send`
5. `MessageServiceImpl` → `ConversationMemberRepository` — `lockMember(cid,userId) và kiểm lại ACTIVE`
6. `MessageServiceImpl` → `MessageServiceImpl` — `Kiểm payload, lấy now server, đếm từ 1 tới 1000`
7. `MessageServiceImpl` → `MessageRepository` — `countSentInWindow(cid,userId,now-60s,now)`
8. `MessageRepository` → `MessageServiceImpl` — `count`
9. `MessageServiceImpl` → `Message` — `create(cid,userId,content,now)` · Nhánh `Send` → `Đủ quyền và count nhỏ hơn 30`
10. `Message` → `MessageServiceImpl` — `Message mới, isRecalled=false`
11. `MessageServiceImpl` → `MessageRepository` — `save(message), flush để lấy id`
12. `MessageRepository` → `MessageServiceImpl` — `tin đã lưu, id và sentAt`
13. `MessageServiceImpl` → `ConversationMember` — `advanceRead(saved,currentMarkMessage)`
14. `ConversationMember` → `MessageServiceImpl` — `true nếu lastReadMessageId tăng`
15. `MessageServiceImpl` → `ConversationMemberRepository` — `save(member) khi tăng`
16. `MessageServiceImpl` → `ChatViewMapper` — `toMessageView(saved,authorProjection)`
17. `ChatViewMapper` → `MessageServiceImpl` — `MessageView`
18. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `MessageView và context afterCommit`
19. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `ChatError, rollback` · Nhánh `Send` → `Validation hoặc rate lỗi`
20. `MessageServiceImpl` → `ChatAccessPolicy` — `checkConversation(userId,cid,MARK_READ)` · Nhánh `Mark read`
21. `MessageServiceImpl` → `ConversationMemberRepository` — `lockMember(cid,userId) và kiểm lại ACTIVE`
22. `MessageServiceImpl` → `MessageRepository` — `findByConversationAndId(cid,lastMessageId)`
23. `MessageRepository` → `MessageServiceImpl` — `candidate hoặc empty`
24. `MessageServiceImpl` → `ConversationMember` — `advanceRead(candidate,currentMarkMessage)` · Nhánh `Mark read` → `Candidate hợp lệ`
25. `ConversationMember` → `MessageServiceImpl` — `true nếu lastReadMessageId tăng`
26. `MessageServiceImpl` → `ConversationMemberRepository` — `save(member)` · Nhánh `Mark read` → `Candidate hợp lệ` → `Mốc tăng`
27. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `void, đăng ký pushRead chỉ nếu mốc tăng` · Nhánh `Mark read` → `Candidate hợp lệ`
28. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `INVALID_READ_CANDIDATE, rollback` · Nhánh `Mark read` → `Candidate sai cuộc hoặc thiếu`
29. `MessageServiceImpl` → `MessageRepository` — `findByIdForUpdate(mid)` · Nhánh `Recall`
30. `MessageRepository` → `MessageServiceImpl` — `Message cùng conversationId`
31. `MessageServiceImpl` → `ChatAccessPolicy` — `checkConversation(userId,cid,RECALL)`
32. `MessageServiceImpl` → `ConversationMemberRepository` — `lockMember(cid,userId) và kiểm lại ACTIVE`
33. `MessageServiceImpl` → `Message` — `recall(userId,now)`
34. `Message` → `MessageServiceImpl` — `isRecalled=true` · Nhánh `Recall` → `Owner và còn hạn và chưa thu hồi`
35. `MessageServiceImpl` → `MessageRepository` — `save(message)`
36. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `void, context gồm cid và mid`
37. `Message` → `MessageServiceImpl` — `RECALL_NOT_OWNER, RECALL_EXPIRED hoặc ALREADY_RECALLED` · Nhánh `Recall` → `Không hợp lệ`
38. `MessageServiceImpl` → `ChatWorkflowServiceImpl` — `ChatError, rollback`
39. `ChatWorkflowServiceImpl` → `ChatWorkflowServiceImpl` — `run afterCommit callback` · Nhánh `Commit thành công`
40. `ChatWorkflowServiceImpl` → `ChatRealtime` — `pushMessage(cid,messageView)` · Nhánh `Commit thành công` → `Tin mới`
41. `ChatWorkflowServiceImpl` → `MuteService` — `isChatPopupMuted(userId,cid)` · Nhánh `Commit thành công` → `Tin mới` → `Thành viên hiện tại đủ quyền khác sender`
42. `ChatWorkflowServiceImpl` → `NotificationService` — `pushChatPopup(userId,conversationId/messageId/senderName/preview)` · Nhánh `Commit thành công` → `Tin mới` → `Thành viên hiện tại đủ quyền khác sender` → `Có phiên nhận và chưa mute`
43. `ChatWorkflowServiceImpl` → `NotificationService` — `refreshChatUnread(affectedUserIds)` · Nhánh `Commit thành công` → `Tin mới`
44. `ChatWorkflowServiceImpl` → `ChatRealtime` — `pushRecall(cid,mid)` · Nhánh `Commit thành công` → `Thu hồi`
45. `ChatWorkflowServiceImpl` → `ChatRealtime` — `pushRead(cid,userId,lastMessageId)` · Nhánh `Commit thành công` → `Mốc đọc đã tiến`
46. `ChatWorkflowServiceImpl` → `NotificationService` — `refreshChatUnread(userId)`
47. `ChatWorkflowServiceImpl` → `MessageController` — `MessageView hoặc void` · Nhánh `Commit thành công`
48. `MessageController` → `MessageController` — `201 + MessageView hoặc 204`
49. `ChatWorkflowServiceImpl` → `MessageController` — `ChatError hoặc lỗi persistence` · Nhánh `Guard lỗi hoặc rollback`
50. `MessageController` → `MessageController` — `map status/code, không đẩy sự kiện`

<!-- sequence-steps:end -->

| Owner · phương thức | Tham số, thao tác và ý nghĩa |
|---|---|
| MessageServiceImpl.send | Validate JSON text thuần, text chứa emoji hợp lệ; đếm theo chuỗi đã trim, tách whitespace, tối đa 1.000 từ. Không parse/nhận hình hay file. Sau lock membership đọc server clock, count cùng sender/cùng cid trên khoảng mở bên trái `(now−60s,now]` cùng transaction; gồm tin đã thu hồi vì đã từng gửi thành công. 1–1 cũ cùng BANNED/DEACTIVATED được lưu; DELETED thì từ chối. Với GROUP chỉ xét actor là thành viên hiện tại. |
| Message.create | Cấp Entity với `conversationId=cid`, `senderId=actor`, `content=acceptedText`, `sentAt=now`, `isRecalled=false`. DB tạo ID; lưu tin và mốc gửi trong cùng transaction. Tin đầu DM làm cuộc có mặt ở inbox khi đọc lại. |
| ConversationMember.advanceRead | Candidate và current đã đọc theo cid, phép so `(sentAt,id)`. Nếu current null hoặc candidate mới hơn thì set `lastReadMessageId=candidate.id`, trả true. Nếu cũ/trùng, trả false; request vẫn 204, không SSE. Ghi mốc của actor current, một dòng mỗi người/cuộc. |
| Message.recall | Kiểm `senderId==actorId`, `!isRecalled`, `now<=sentAt+300s`; set `isRecalled=true`, giữ nguyên content, sentAt và id trong DB. Mapping HTTP/SSE/inbox phải che gốc với mọi actor. Ghi tin cũ không thay đổi thứ tự hay tin cuối. |
| ChatViewMapper.toReceipt | Từ latest và mốc của người có quyền: state SEEN khi có người khác sender đọc tới latest; SENT khi không có; reader avatars loại viewer và sender, và loại mốc dưới latest. Chỉ chiếu receipt cho latest, kể cả tin đã recall. Viewer là người duy nhất đã đọc vẫn thấy SEEN và danh sách rỗng. |
| ChatWorkflowServiceImpl / ChatRealtime | Đăng ký afterCommit cùng giao dịch. Khi phát, lấy người nhận từ membership hiện tại và cổng phiên/cờ/ACL còn hợp lệ. MessageView không chứa receipt riêng viewer; khi `chat.read` cần avatars thì client lấy snapshot quyền mới. Former được phép cập nhật placeholder pre-cutoff nếu có lọc theo tin, không gửi mốc/hoạt động mới cho former. Lỗi delivery không rollback tin đã commit. |
| MuteService / NotificationService | Mute riêng hoặc toàn Chat chỉ loại popup; dùng payload ARCH `notification.chat{conversationId,messageId,senderName,preview}`. Loại sender và tài khoản không đủ quyền. Badge lấy số cuộc unread từ inbox chung, kể cả mute; refresh khi gửi thành công hoặc mốc tiến. Receipt/recall chỉ refetch projection nếu cần, không biến recall thành tin mới. Không thêm dòng notifications, chuông hay email. |

## 5. Kiểm thử truy vết

| Nhánh nguồn | Dữ liệu và kết quả cần xem |
|---|---|
| SC-M16-001 M2, E1/E2/E3 | A→B và B→A đồng thời cho cùng một cid, đúng hai membership ACTIVE. Cặp cũ với peer DELETED vẫn mở; cặp mới với peer đó trả RECIPIENT_UNAVAILABLE; self trả SELF_DIRECT. DM rỗng chưa có inbox row hay mốc. |
| SC-M16-001 E4–E7; SC-M16-003 E7–E12, E14–E18 | Guest 401, BANNED 403, Chat off 503 cả khi tải tiếp; ADMIN ACTIVE qua cờ nhưng ngoài cuộc vẫn bị từ chối. Không trả dữ liệu trái quyền hoặc ghi bù khi cờ bật lại. |
| SC-M16-002 M2/M4, E1 | 23 cuộc hợp lệ thành 20+3, loại DM rỗng; nhóm rỗng đứng cuối theo mặc định. Former chỉ dùng tin < cutoff. Badge tính cả cuộc mute nhưng bỏ mọi tin sau cutoff. |
| SC-M16-003 M2/M4/M6, E1/E13 | 45 tin cho các trang #26–45, #6–25, #1–5, không mất anchor. Former cutoff 21:00 xem #60 lúc 20:59, không xem tin đúng 21:00, không được ghi mốc. Trang rỗng không tạo mốc/receipt. |
| SC-M16-003 E2/E3/E4/E5/E6; N3, N7 | Tin mới ở tab ẩn/cuộn cũ giữ mốc, tab hiện tại cuối thì tiến. Ứng viên cũ không lùi mốc. Nếu viewer là người duy nhất khác sender đã đọc, SEEN vẫn đúng và avatars rỗng. |
| SC-M16-004 M2, E1–E8, E13–E16 | Rỗng, 1001 từ, file, tin thứ 31 và peer DELETED bị từ chối; đúng 1000 từ và tin đầu đúng biên trái vẫn chấp nhận. Peer BANNED/DEACTIVATED trong DM cũ chấp nhận; nhóm current gửi dù có người không ACTIVE; former/outside/staff ngoài bị từ chối. |
| SC-M16-005 M2, E1–E5, E10/E11 | Đúng 300s thành công, 301s từ chối; không thu hồi hộ dù là admin nhóm; tin đã recall không ghi lần nữa. Tin cũ/tin cuối đều giữ vị trí, tin cuối giữ receipt, body che ở HTTP/SSE/inbox. |
| SC-M16-004 M2; SC-M16-005 M2; SC-M16-003 E2/E5; AUT-M16-002/003; FR-M07-07 | Commit lỗi không SSE. Popup chỉ sang actor đủ quyền trong app, trừ sender, mute và route trùng; badge vẫn đếm cuộc mute. Refresh sau reconnect tiếp đúng ACL và receipt, không nhân đôi bubble, không chuông/email. |