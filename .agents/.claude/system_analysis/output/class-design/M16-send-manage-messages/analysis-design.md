# M16 · Phân tích và thiết kế gửi, đọc và quản lý tin nhắn

## 1. Phân tích

Nguồn trên nhánh hiện tại gồm [FR-M16](../../../../../../docs/specs/fr/FR-M16.md), [US-M16](../../../../../../docs/specs/us/US-M16.md), [SC-M16](../../../../../../docs/specs/scenarios/M16/SC-M16.md), [FR-M07](../../../../../../docs/specs/fr/FR-M07.md), [ARCH-001 §5.14, §8.5](../../architecture/ARCH-001-kien-truc-va-skeleton.md), [CD-M16](../../data-model/cd/CD-M16.md), [DB-M16](../../data-model/db/DB-M16.md) và [giao diện SCR-M16-01/02](../../../../../../docs/resources/design/canvas/giao-dien/project/). Hai trang chat hiện là skeleton. Thành phần, query và DTO dưới đây thuộc thiết kế dự kiến.

### 1.1 Xác định actor, mục tiêu, phạm vi

| Hành trình | Điểm vào → đích | Nguồn |
|---|---|---|
| Thành viên bắt đầu cuộc 1–1 | Hồ sơ → tái dùng hoặc tạo cuộc đúng cặp → xem/gửi/đọc/thu hồi | UC-M16-001/003–007, SC-M16-001/003–005 |
| Thành viên mở cuộc hiện có | Hộp thư → lịch sử nhóm hoặc 1–1 → gửi/đọc/thu hồi trong cùng màn | UC-M16-002/003–007, SC-M16-002–005 |
| Cựu thành viên nhóm | Hộp thư → đọc lát lịch sử trước lúc rời/bị xóa | SC-M16-003 E13, BR-M16-27 |
| Thành viên nhận sự kiện | Tab ứng dụng mở → đồng bộ cuộc, badge và popup; cập nhật mốc khi đủ điều kiện | AUT-M16-002/003; FR-M07-07 |
| Guest, tài khoản bị ban, staff ngoài cuộc | Thử truy cập hoặc thao tác → từ chối theo phiên, cờ và tư cách | UC-M16-018, SC-M16-003 E7–E18 |

Một bộ thiết kế cho hành trình nhắn tin. Mở mới 1–1 có nhánh ghi hai membership, nhóm/cựu thành viên thay đổi quyền và query. Sau khi chọn cuộc, các bên dùng chung hợp đồng lịch sử, nhận và quản lý tin. Tạo nhóm, quản trị membership, link, rời nhóm, mute settings và tác vụ vòng đời tài khoản có use case riêng. Dùng kết quả của chúng làm dữ liệu đầu vào cho hành trình này.

### 1.2 Tìm lớp biên, điều khiển, thực thể

| Bước SC | Lớp biên và dữ liệu tường minh | Trạng thái ẩn và điều khiển | Khái niệm dữ liệu |
|---|---|---|---|
| SC001 chọn Nhắn tin | ProfileMessageButton: nút Nhắn tin, trạng thái chờ/lỗi | otherUserId từ hồ sơ, mutation; điều hướng theo ID trả về | Conversation, hai ConversationMember |
| SC002 mở/ cuộn hộp thư | MessagesPage, InboxList, ConversationRow: tên/avatar, snippet, mới đọc/chưa đọc, giờ địa phương | cursor, queryKey, lỗi tải thêm, viewport sentinel | Lát cuộc nhìn thấy, tin cuối, mốc |
| SC003 mở/ cuộn lịch sử | ConversationPage, MessageTimeline, MessageBubble: tên, nội dung, giờ, receipt, avatar | conversationId, beforeCursor, vị trí/anchor, tabVisible, pendingReadId, isAtBottom, isFormer | ConversationMember, Message, User |
| SC004 gửi và SC005 thu hồi | Composer: ô text/emoji và nút gửi; RecallDialog: xác nhận/hủy; lỗi tại nơi thao tác | draft và sendPending do trang/trình soạn giữ; selectedMessageId, recallPending | Nội dung, đồng hồ server, trạng thái thu hồi |
| UC006/007 và M07 | NewMessagesIndicator, ChatBadge, ChatPopup: số cuộc, tên người gửi, snippet | currentConversationId, cửa sổ hiện/ẩn, SSE, mute và read watermark | Latest receipt, unread, member cutoff, notification |

### 1.3 Phân trách nhiệm và quan hệ

Một Conversation có nhiều ConversationMember và Message. Một membership giữ tối đa một mốc đọc trỏ vào Message cùng cuộc. User cung cấp trạng thái và tên/avatar theo M01/M02. Nhóm former chỉ đọc lát tin có sentAt nhỏ hơn leftAt. Thu hồi giữ Message sống cùng ID và vị trí. Boundary lấy actor từ phiên, điều khiển nghiệp vụ chọn snapshot quyền và giao dịch, domain Entity bảo vệ thay đổi nội tại, projection che nội dung thu hồi. Badge và popup đi qua M07.

```mermaid
classDiagram
  class ChatBoundary {
    +showInbox()
    +showConversation()
    +sendText()
    +confirmRecall()
    +showUnread()
  }
  class ChatInteraction {
    +openDirect()
    +readHistory()
    +recordVisibleRead()
    +send()
    +recall()
  }
  class Conversation {
    +id
    +type
    +name
  }
  class ConversationMember {
    +userId
    +status
    +leftAt
    +lastReadMessageId
  }
  class Message {
    +id
    +senderId
    +content
    +sentAt
    +isRecalled
  }
  class User {
    +id
    +status
    +displayName
    +avatar
  }
  ChatBoundary --> ChatInteraction
  ChatInteraction --> Conversation
  Conversation "1" *-- "*" ConversationMember
  Conversation "1" *-- "*" Message
  ConversationMember --> "0..1" Message : watermark
  ConversationMember --> User
  Message --> User : author
```
![Biểu đồ lớp phân tích M16](diagrams/analysis.svg)

## 2. Thiết kế lớp

### 2.1 Chuyển lớp phân tích thành lớp triển khai

| Nhóm | Lớp → trách nhiệm và hợp đồng |
|---|---|
| Client | ProfileMessageButton mở DM. MessagesPage giữ query hộp thư. ConversationPage giữ query lịch sử, mốc và trạng thái viewport. Timeline/Bubble render tin và receipt, Composer thu thập text, RecallDialog xác nhận. ChatApi gọi apiFetch, ChatStream và ChatViewContext đồng bộ với M07. |
| Controller | ConversationController nhận openDirect/list/get; MessageController nhận history/send/markRead/recall. Lấy principal, bind DTO, gọi service hoặc workflow, trả status/body. |
| Workflow | ChatWorkflowServiceImpl phối hợp send, recall, markRead với MessageService và gửi tín hiệu sau commit. ConversationServiceImpl xử lý tái dùng/tạo DM, inbox, metadata. |
| Service | MessageServiceImpl xử lý kiểm quyền thao tác, candidate đọc, cửa sổ gửi và thu hồi. ChatAccessPolicy gom kiểm actor/cờ/tư cách đề xuất. ChatViewMapper che nội dung thu hồi, chiếu tên/receipt và các cờ UI. |
| Repository | ConversationRepository tìm và khóa định danh cuộc/cặp. ConversationMemberRepository đọc/khóa tư cách và mốc. MessageRepository truy vấn tin thấy được, cursor, cửa sổ gửi và khóa tin bị thu hồi. |
| Entity | Conversation.direct, ConversationMember.activeDirect/advanceRead và Message.create/recall là API lớp của thiết kế. Hồ sơ người dùng tra qua contract M01/M02. |
| Tích hợp | ChatRealtime gửi SSE theo phạm vi được phép. MuteService lọc popup, NotificationService điều phối popup và badge từ dữ liệu unread. |

### 2.2 Biểu đồ lớp client

```mermaid
classDiagram
  class ProfileMessageButton {
    -otherUserId: Long
    -pending: Boolean
    -errorCode: String
    +onClick()
  }
  class MessagesPage {
    -pages: ConversationPageData[]
    -nextCursor: String
    -listError: String
    +loadInbox()
    +loadNext(cursor)
  }
  class InboxList {
    +rows: ConversationRowData[]
    +loadingNext: Boolean
    +onReachEnd()
  }
  class ConversationPage {
    -conversationId: Long
    -olderCursor: String
    -isAtBottom: Boolean
    -tabVisible: Boolean
    -pendingReadId: Long
    -selectedMessageId: Long
    +open(conversationId)
    +loadOlder(cursor)
    +applyStream(event)
    +requestVisibleRead()
    +submit(content)
    +confirmRecall()
  }
  class MessageTimeline {
    +messages: MessageView[]
    +receipt: ReceiptView
    -anchorMessageId: Long
    +prependKeepingAnchor(page)
    +upsert(message)
    +showNewMessages()
  }
  class MessageBubble {
    +message: MessageView
    +receipt: ReceiptView
    +canRecall: Boolean
    +selectRecall()
  }
  class Composer {
    -draft: String
    +disabled: Boolean
    +pending: Boolean
    +errorCode: String
    +submitText()
  }
  class RecallDialog {
    +messageId: Long
    +pending: Boolean
    +errorCode: String
    +confirm()
    +cancel()
  }
  class ChatApi {
    +openDirect(otherUserId)
    +inbox(cursor)
    +conversation(conversationId)
    +history(conversationId,cursor)
    +send(conversationId,content)
    +markRead(conversationId,lastMessageId)
    +recall(messageId)
  }
  class ApiFetch {
    +request(path,options)
  }
  class ChatStream {
    -sessionId: String
    +subscribe()
    +onReconnect()
  }
  class ChatViewContext {
    -currentConversationId: Long
    -visible: Boolean
    +enter(conversationId)
    +leave()
    +isViewing(conversationId)
  }
  class ChatIndicator {
    -unreadCount: Number
    +refreshUnread()
    +maybeShowPopup(event)
  }
  ProfileMessageButton --> ChatApi
  MessagesPage *-- InboxList
  MessagesPage --> ChatApi
  ConversationPage *-- MessageTimeline
  MessageTimeline *-- MessageBubble
  ConversationPage *-- Composer
  ConversationPage *-- RecallDialog
  ConversationPage --> ChatApi
  ConversationPage --> ChatViewContext
  ChatApi --> ApiFetch
  ChatStream --> ConversationPage
  ChatStream --> ChatIndicator
  ChatIndicator --> ChatViewContext
```
![Biểu đồ lớp client M16](diagrams/client-class.svg)

### 2.3 Biểu đồ lớp server

```mermaid
classDiagram
  class ConversationController {
    +openDirect(principal,request) HttpResponse
    +inbox(principal,cursor) HttpResponse
    +get(principal,id) HttpResponse
  }
  class MessageController {
    +history(principal,id,cursor) HttpResponse
    +send(principal,id,request) HttpResponse
    +recall(principal,id) HttpResponse
    +markRead(principal,id,request) HttpResponse
  }
  class ConversationServiceImpl {
    -conversationRepository: ConversationRepository
    -memberRepository: ConversationMemberRepository
    +openDirect(userId,otherUserId) long
    +inbox(userId,cursor) InboxView
    +get(userId,conversationId) ConversationDetailView
  }
  class ChatWorkflowServiceImpl {
    -messageService: MessageServiceImpl
    -realtime: ChatRealtime
    +send(senderId,conversationId,content) MessageView
    +recall(senderId,messageId) void
    +markRead(userId,conversationId,lastMessageId) void
  }
  class MessageServiceImpl {
    -messageRepository: MessageRepository
    -memberRepository: ConversationMemberRepository
    +history(userId,conversationId,cursor) MessagePageView
    +send(senderId,conversationId,content) MessageView
    +recall(senderId,messageId) void
    +markRead(userId,conversationId,lastMessageId) void
  }
  class ChatAccessPolicy {
    +checkActor(userId)
    +checkConversation(userId,conversationId,operation) ChatScope
  }
  class ChatViewMapper {
    +toMessageView(message,author) MessageView
    +toInboxRow(conversation,member,visibleLast) ConversationView
    +toReceipt(latest,viewerId,readers) ReceiptView
  }
  class ConversationRepository {
    +findDirectByPair(first,second)
    +save(conversation)
    +findInbox(userId,cursor,limit)
  }
  class ConversationMemberRepository {
    +findMember(conversationId,userId)
    +lockMember(conversationId,userId)
    +saveAll(members)
    +save(member)
    +findReadMarks(conversationId)
  }
  class MessageRepository {
    +findVisiblePage(conversationId,cutoff,cursor,limit)
    +findByConversationAndId(conversationId,id)
    +countSentInWindow(conversationId,senderId,start,end)
    +findByIdForUpdate(id)
    +save(message)
  }
  class Conversation {
    -id: Long
    -type: ConversationType
    -name: String
    -isApprovalOn: Boolean
    -inviteLink: String
    +direct() Conversation
  }
  class ConversationMember {
    -id: Long
    -conversationId: Long
    -userId: Long
    -role: ChatRole
    -status: ConversationMemberStatus
    -leftAt: Instant
    -lastReadMessageId: Long
    +activeDirect(conversationId,userId) ConversationMember
    +advanceRead(candidate,current) Boolean
  }
  class Message {
    -id: Long
    -conversationId: Long
    -senderId: Long
    -content: String
    -sentAt: Instant
    -isRecalled: Boolean
    +create(conversationId,senderId,content,sentAt) Message
    +recall(actorId,now) void
  }
  class ChatRealtime {
    +pushMessage(conversationId,messageView)
    +pushRecall(conversationId,messageId)
    +pushRead(conversationId,userId,lastMessageId)
  }
  class MuteService {
    +isChatPopupMuted(userId,conversationId) Boolean
  }
  class NotificationService {
    +pushChatPopup(userId,payload)
    +refreshChatUnread(userIds)
  }
  ConversationController --> ConversationServiceImpl
  MessageController --> MessageServiceImpl : history
  MessageController --> ChatWorkflowServiceImpl : commands
  ChatWorkflowServiceImpl --> MessageServiceImpl
  ChatWorkflowServiceImpl --> ChatRealtime
  ChatWorkflowServiceImpl --> MuteService
  ChatWorkflowServiceImpl --> NotificationService
  ConversationServiceImpl --> ChatAccessPolicy
  ConversationServiceImpl --> ChatViewMapper
  ConversationServiceImpl --> ConversationRepository
  ConversationServiceImpl --> ConversationMemberRepository
  MessageServiceImpl --> ChatAccessPolicy
  MessageServiceImpl --> ChatViewMapper
  MessageServiceImpl --> ConversationMemberRepository
  MessageServiceImpl --> MessageRepository
  ConversationRepository --> Conversation
  ConversationMemberRepository --> ConversationMember
  MessageRepository --> Message
  Conversation "1" *-- "*" ConversationMember
  Conversation "1" *-- "*" Message
  ConversationMember --> "0..1" Message : lastRead
```
![Biểu đồ lớp server M16](diagrams/server-class.svg)

### 2.4 Chốt thiết kế và đối chiếu

- SC yêu cầu hiện tin ngay với người đủ quyền, kể cả lúc đang đọc tin cũ; ARCH nêu đẩy tới thành viên mở chat. Dùng stream phiên có kiểm người nhận, client ở route chat cập nhật timeline, route khác cập nhật điểm vào M07. Đề xuất bổ sung phân biệt nơi nhận sự kiện và nơi hiển thị vào §5.14/§8.5.
- SC yêu cầu mở lịch sử hiện tại đồng thời ghi mốc. Tách truy vấn lịch sử và lệnh markRead theo endpoint ARCH. Chỉ phát lệnh sau khi trang đầu render thành công và tab hiện. Endpoint tải trang cũ giữ nguyên bởi thao tác đó không làm tin mới đã đọc.
- GAP-SC-M16-001: DB hiện thiếu khóa cặp 1–1 dùng chung. Đề xuất serialize bằng khóa giao dịch theo cặp đã sắp xếp, rồi kiểm lại ở trong giao dịch; môi trường DB cần xác nhận cơ chế khóa phù hợp. Tie-break (sentAt,id), refetch sau reconnect, kiểm quyền gửi sự kiện lại ở server là quyết định kỹ thuật dự kiến. Không xếp hàng offline hoặc retry đột biến khi chưa biết kết quả commit.
- CD/DB mô tả role và isApprovalOn chỉ áp dụng nghiệp vụ GROUP, trong khi DB-M16 khai báo hai cột NOT NULL. Thiết kế ghi giá trị lưu trữ MEMBER/false cho DIRECT, bỏ qua role khi cấp quyền DIRECT. Giữ name/link null theo schema. Đề xuất ghi rõ mặc định này trong DB-M16.
- GAP-SC-M16-002: hiển thị nhóm rỗng cuối danh sách, snippet/giờ trống, sắp ổn định theo ID, giữ cuộc 1–1 rỗng ngoài hộp thư; đây là mặc định thiết kế cần đối chiếu UX. Không tự sinh tin hệ thống.
- GAP-SC-M16-003/005: former giữ mốc và unread trong phạm vi cũ, chỉ trình bày lịch sử; không tính receipt cho tin trước cutoff thay tin cuối của cả cuộc. Rejoin cho phép đọc lại cả lịch sử và giữ mốc tiến dần. Receipt user đã xóa dùng danh tính đã làm mờ; chưa cam kết danh sách avatar former/hiệu lực mute vòng đời nằm ngoài luồng này.
- Chi tiết lời gọi, dữ liệu và ca kiểm tra nằm trong [detail.md](detail.md). Báo cáo mục 5 nằm trong [report.md](report.md).