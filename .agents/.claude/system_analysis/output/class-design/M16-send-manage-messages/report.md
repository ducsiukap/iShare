# M16 · Gửi và quản lý tin nhắn

[Phân tích và thiết kế](analysis-design.md) · [Chi tiết triển khai và ma trận kiểm thử](detail.md)

## 5.1 Phạm vi

Người dùng mở hộp thư hoặc khởi tạo từ hồ sơ, xem lịch sử, gửi văn bản/emoji, nhận tin và thu hồi tin của mình. Cuộc 1–1 có một định danh theo cặp, hộp thư ẩn cuộc chưa có tin. Thành viên nhóm hiện tại thao tác theo tư cách trong cuộc. Cựu thành viên đọc trước mốc rời. Các trách nhiệm tạo nhóm, duyệt và quản trị thành viên đứng trong use case riêng.

## 5.2 Biểu đồ lớp

### Phía client

[![Biểu đồ lớp client M16](diagrams/client-class.svg)](diagrams/client-class.svg)

Tin nhắn vào qua ProfileMessageButton hoặc MessagesPage. ConversationPage điều phối MessageTimeline, MessageBubble, Composer và RecallDialog. ChatApi dùng apiFetch ở biên HTTP. ChatStream cấp dữ liệu realtime cho trang và điểm vào M07. ChatViewContext cho biết cuộc đang xem để áp dụng quy tắc popup.

### Phía server

[![Biểu đồ lớp server M16](diagrams/server-class.svg)](diagrams/server-class.svg)

ConversationController chuyển yêu cầu mở và inbox vào ConversationServiceImpl. MessageController đọc qua MessageServiceImpl và gửi lệnh qua ChatWorkflowServiceImpl. Tầng service xác định phạm vi truy cập, Message và ConversationMember giữ trạng thái tin/mốc, repository áp dụng cutoff/cursor. Workflow phát SSE và điều phối M07 sau commit.

## 5.3 Biểu đồ tuần tự

### Phía client

[![Mở cuộc, đọc, gửi và thu hồi](diagrams/client-interaction.svg)](diagrams/client-interaction.svg)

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

[![Nhận tin tức thời, ghi mốc và cập nhật M07](diagrams/client-stream.svg)](diagrams/client-stream.svg)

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

Trang chỉ gửi mốc đọc khi có quyền current, tab hiện và tin mới nhất đã được trình bày ở cuối. Khi đang đọc cũ, trang giữ vị trí và báo có tin mới. Hộp thoại thu hồi đổi đúng tin tại chỗ. Khi cờ tắt hoặc thao tác lỗi, trang phản hồi ngay tại điểm vào/thao tác và giữ dữ liệu đang soạn.

### Phía server

[![Mở cuộc, hộp thư, metadata và lịch sử](diagrams/server-open-read.svg)](diagrams/server-open-read.svg)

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

[![Gửi, đánh dấu đã đọc, thu hồi và giao sự kiện sau commit](diagrams/server-commands.svg)](diagrams/server-commands.svg)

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

Lệnh gửi lưu tin và tăng mốc cùng giao dịch. Lệnh thu hồi kiểm owner và hạn 300 giây; projection thay nội dung bằng placeholder cùng ID. Hộp thư và lịch sử dùng phạm vi được thấy. M07 dùng số cuộc có tin chưa đọc, kể cả mute, và chỉ bật popup khi đủ điều kiện.

## 5.4 Nguồn và quyết định kỹ thuật

Hành vi theo SC-M16-001 đến 005 và UC-M16-006/007/018, kèm FR-M07-07. Thiết kế đề xuất khóa giao dịch khi mở cặp, định thứ tự đồng thời bằng timestamp và ID, refetch khi SSE reconnect, và xử lý nhóm rỗng và former theo các giả định ghi trong tài liệu phân tích. [Đối chiếu kiến trúc, GAP và giả định](analysis-design.md#24-chốt-thiết-kế-và-đối-chiếu).