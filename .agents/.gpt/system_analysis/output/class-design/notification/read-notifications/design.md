# Xem, đọc, mở đích và đánh dấu thông báo — phân tích và thiết kế phục vụ code

[Vietnamese Doc] — 07/12/2026. Module code `notification`, Thành viên1. Một design.md cuối cùng và SVG kèm theo, không chương báo cáo. Chưa application code/runtime; user review pending.

## 1. Phạm vi và căn cứ

SC-M07-003/004/005: chuông10, page20, read-before-target, mark-all toàn own set. SC-M07-006/AUT007 được mô tả **handoff phụ** cho NotificationItem proposal; code role vẫn Administration/TV2, không đổi primary ownership checklist.

Các endpoint/method/DTO/domain methods và index/schema bổ sung là đề xuất triển khai, không khẳng định skeleton đã có. Source status giữ nguyên; dùng mẫu đại diện để kiểm độ chi tiết, ưu tiên ARCH/ADR hiện hành ở technical contract.

- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [US-M07.md](../../../../../../../docs/specs/us/US-M07.md)
- [SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java)
- [MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java)
- [MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java)
- [NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M04.md](../../../../../../../docs/specs/fr/FR-M04.md)
- [FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md)
- [design.md](../../post/review-own-content/design.md)
- [NotificationsPage.tsx](../../../../../../../source/frontend/src/features/notification/pages/NotificationsPage.tsx)

## 2. Suy dẫn boundary, control và operation

| Control/trigger SC | in/out/sub | Operation/owner/result |
|---|---|---|
| Bell/page list | sub/out | NotificationQueryService.list→NotificationPageView, read-only |
| Row click | sub/out | markRead commit→resolveTarget request riêng→owner route/read-only/unavailable |
| Mark all | sub/out | NotificationService.markAllRead→own unread set, không Chat |
| Proposal row actions | sub/out | ProposalService owner M10→state projection/canRespond |

### SC-M07-003 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bấm chuông thông báo. | D-NOT: N001…N055 đều thuộc Lan/U-LAN, cập nhật cuối của N thứ i là T−i phút, T=09/11/2026 10:00+07. N001, N003, N011 chưa đọc; 52 bản còn lại đã đọc. N001: upvote bài P701; N003: trả lời bình luận C701 trong P701; N011: nhắc tên. Các đích chuẩn còn tồn tại và Lan được xem; không có bản ghi Chat trong tập này. | M2 | FR-M07-05.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên và tài khoản không BANNED, tải thông báo của Lan từ nguồn đã lưu dù đẩy trước đó có lỗi. Trả10 mục gần nhất theo lần cập nhật cuối, nhãn read/unread, giờ Việt Nam và số chưa đọc của toàn tập; chỉ mở chuông nên không đánh dấu đọc. | Hiện N001…N010; chuông=3 (gồm N011 ngoài 10 mục); N001/N003/N011 vẫn chưa đọc; Chat=3 cuộc, không cộng vào chuông | END:SUCCESS | FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24 |

### SC-M07-004 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bấm N003 trong danh sách thông báo của mình. | N003 unread; target=C701 trong P701; unread tổng 3 | M2 | FR-M07-06.01, FR-M07-06.02 |
| M2 | SYSTEM | Hệ thống kiểm phiên/quyền thông báo của Lan, chuyển N003 thành đã đọc rồi kiểm đích/quyền hiện tại và đưa Lan tới C701/P701 được phép xem. Giữ bản ghi thông báo và trạng thái đọc của Chat. | N003 read; chuông 3→2; bản ghi vẫn55; Chat vẫn3 cuộc; không tự đánh dấu thông báo khác | END:SUCCESS | FR-M07-05.05, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.04, BR-M07-14, BR-M07-27 |

### SC-M07-005 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bấm Đánh dấu tất cả đã đọc. | Người thao tác U-LAN; D-NOT55; chỉ đang thấy10 mục chuông | M2 | FR-M07-06.03 |
| M2 | SYSTEM | Hệ thống kiểm phiên và phạm vi dữ liệu của Lan; chuyển mọi thông báo chưa đọc của Lan thành đã đọc kể cả ngoài phần đang hiển thị, giữ các bản vốn đã đọc. Trả chuông 0 và giữ mốc đọc/số cuộc Chat, không xóa thông báo. | N001, N003, N011 đều read; unread 3→0; vẫn55 bản; thông báo Bình không đổi; Chat 3 cuộc/8 tin được thấy chưa đọc giữ nguyên | END:SUCCESS | FR-M07-05.05, FR-M07-06.03, FR-M07-06.05, FR-M07-06.06, BR-M07-14 |

### SC-M07-006 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở trang Thông báo để phản hồi đề xuất R841. | D-PROP: N841 của Lan, gắn đề xuất R841 làm Mod do Admin gửi 03/11/2026 09:00+07, Chưa trả lời; hết hạn 10/11 09:00. Lúc thao tác09/11 10:00, Lan ACTIVE/USER, xong Bước 3. N841 là snapshot riêng, không cộng vào D-NOT55. | M2 | FR-M07-05.02 |
| M2 | SYSTEM | Hệ thống kiểm quyền xem danh sách của Lan, tải N841 từ dữ liệu đã lưu cùng trạng thái đề xuất hiện tại; R841 còn hiệu lực, chưa trả lời nên hiện Chấp nhận/Từ chối ở EP-PROPOSAL. Chỉ xem danh sách không tự đổi trạng thái đọc. | N841/R841 đúng Lan; USER; hai lựa chọn còn dùng được; giờ 09/11 10:00 trước 10/11 09:00 | M3 | FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.14, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20 |
| M3 | ACT-002 | Lan chọn Chấp nhận trên N841. | R841 đề xuất làm Mod; điều kiện tài khoản/vai trò và hiệu lực phải được kiểm lại khi xử lý lựa chọn | M4 | FR-M07-02.15 |
| M4 | SYSTEM | Hệ thống kiểm lại đúng người nhận, hiệu lực/chưa trả lời và vai trò/tài khoản M10 hiện tại; chuyển lựa chọn cho M10 và hoàn tất đổi vai trò MODERATOR ngay. Ghi đề xuất Đã chấp nhận, hiện lựa chọn trên N841, khóa chọn lại và trả kết quả trong danh sách thông báo. | Lan USER→MODERATOR; R841 Đã chấp nhận; N841 hiện lựa chọn đã chấp nhận, không còn lựa chọn mới; không xóa N841 | END:SUCCESS | FR-M07-02.15, FR-M07-02.28, BR-M07-20, FR-M10-03.01, FR-M10-03.02, FR-M10-03.04, FR-M10-03.10, FR-M10-03.11 |

## 3. Thiết kế client và state

SCR-M07-01/02 dùng chung NotificationItem và counter, chuông10/trang20. Mở list không đọc; row click gọi markRead rồi resolveTarget riêng sau commit. Time DTO UTC, hiển thị Asia/Ho_Chi_Minh. NotificationItem có action đề xuất/appeal nhưng không lồng button trong anchor: action stopPropagation, không ngầm chạy row click. Superseded không nút/không nhãn hết hạn; expired đúng7×24h có nhãn; invalid theo HMI chỉ tắt controls, không tự quyết state M10. SSE là invalidation, API mới nhất là nguồn read/count; không áp payload cũ ghi đè read vừa commit.

```mermaid
classDiagram
    direction TB
    namespace View {
      class NotificationsSurface {
        +respondProposal(input) Promise~void~
        +bellButton Button
        +unreadBadge Counter
        +recentItems NotificationItemList
        +allItems NotificationItemList
        +markAllButton Button
        +allNotificationsLink Link
        +proposalActions ButtonPair
        -bellOpen boolean
        -cursor string nullable
        -hasMore boolean
        -selectedNoticeId number nullable
        -seenIds IdSet
        -model NotificationPageView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +loadBell(input) Promise~void~
        +loadPage(input) Promise~void~
        +markRead(input) Promise~void~
        +markAllRead(input) Promise~void~
      }
    }
    namespace API {
      class NotificationApi {
        +resolveTarget(id) Promise~NotificationTarget~
        +respondProposal(input) Promise~ProposalActionView~
        +loadBell(input) Promise~NotificationPageView~
        +loadPage(input) Promise~NotificationPageView~
        +markRead(input) Promise~ReadReceipt~
        +markAllRead(input) Promise~ReadAllReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class NotificationPageView {
        +items NotificationViewList
        +nextCursor string nullable
        +unreadCount number
      }
    }
    NotificationsSurface --> NotificationApi
    NotificationApi --> SharedApi
    NotificationsSurface --> NotificationPageView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M07-01--answered--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--answered--desktop.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--default--desktop--dark.dc.html): 15 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--default--desktop.dc.html): 15 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--empty--desktop.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-01--expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--expired--desktop.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--loading--desktop.dc.html): 13 controls, labels chính: “Chủ đề”, “Tag”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-01--superseded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-01--superseded--desktop.dc.html): 15 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-02--answered--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--answered--desktop.dc.html): 6 controls, labels chính: “2”, “PL”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--default--desktop--dark.dc.html): 8 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--default--desktop.dc.html): 8 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--empty--desktop.dc.html): 6 controls, labels chính: “2”, “PL”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-02--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--error--desktop.dc.html): 7 controls, labels chính: “PL”, “Đánh dấu tất cả đã đọc”, “Thử lại”.
- [SCR-M07-02--expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--expired--desktop.dc.html): 6 controls, labels chính: “2”, “PL”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-02--invalid--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--invalid--desktop.dc.html): 8 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.
- [SCR-M07-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--loading--desktop.dc.html): 6 controls, labels chính: “2”, “PL”, “Đánh dấu tất cả đã đọc”.
- [SCR-M07-02--superseded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M07-02--superseded--desktop.dc.html): 8 controls, labels chính: “Đánh dấu tất cả đã đọc”, “Chấp nhận”, “Từ chối”.

## 4. Thiết kế server, lớp thực thể và owner

Chỉ vẽ entity và methods tham gia luồng. Các domain methods mới phải được viết; source hiện có fields/constructors/association helpers, không phải use-case implementation.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class NotificationController {
        +unread(actor) ApiResponse~UnreadCountView~
        +list(actor,input) ApiResponse~NotificationPageView~
        +markRead(actor,id) ApiResponse~ReadReceipt~
        +markAll(actor) ApiResponse~ReadAllReceipt~
        +target(actor,id) ApiResponse~NotificationTarget~
      }
    }
    namespace Service {
      class NotificationService {
        <<interface>>
        +markRead(actor,id) ReadReceipt
        +markAllRead(actor) ReadAllReceipt
      }
      class NotificationServiceImpl {
        +markRead(actor,id) ReadReceipt
        +markAllRead(actor) ReadAllReceipt
      }
    }
    namespace Repository {
      class NotificationRepository {
        +findOwnedForUpdate(uid,id) Optional~Notification~
        +markAllOwnedUnread(uid) long
        +countUnread(uid) long
        +pageOwned(uid,key,limit) NotificationRows
        +findOwned(uid,id) Optional~NotificationRow~
        +flush() void
      }
    }
    namespace Entities {
      class Notification {
        +id Long
        +eventType NotificationEventType
        +isRead boolean
        +occurredAt Instant
        +lastUpdatedAt Instant
        +appealLink String nullable
        +recipient User
        +actor User nullable
        +post Post nullable
        +comment Comment nullable
        +group Group nullable
        +report Report nullable
        +warning Warning nullable
        +ban Ban nullable
        +appeal Appeal nullable
        +proposal Proposal nullable
        +badge Badge nullable
        +earnedTitle EarnedTitle nullable
        +markRead() boolean
      }
    }
    namespace Query {
      class NotificationQueryService {
        +unread(actor) UnreadCountView
        <<interface>>
        +list(actor,input) NotificationPageView
      }
      class NotificationQueryServiceImpl {
        +unread(actor) UnreadCountView
        +list(actor,input) NotificationPageView
      }
      class NoticeMapper {
        +page(rows,context,cursor,count) NotificationPageView
      }
      class NoticeCursorCodec {
        +decode(token,uid,surface) NoticeKey
        +encode(lastUpdatedAt,id,uid) string
      }
    }
    namespace Owners {
      class UserAccessService {
        +requireNotificationReader(proof) ActorContext
      }
      class UserQueryService {
        +publicActors(ids,viewer) PublicActorMap
      }
      class NotificationTargetService {
        +resolve(actor,id) NotificationTarget
      }
      class NotificationTargetResolver {
        +resolveOwnedNotice(actor,notice) NotificationTarget
      }
      class OwnerContextQueryService {
        +noticeLabelsAndActions(actor,refs) NoticeContextMap
      }
      class ProposalService {
        +notificationState(actor,proposalIds) ProposalViewMap
        +respond(actor,proposalId,choice) ProposalActionView
      }
    }
    NotificationController --> NotificationService
    NotificationServiceImpl ..|> NotificationService
    NotificationServiceImpl --> NotificationRepository
    NotificationController --> NotificationQueryService
    NotificationQueryServiceImpl ..|> NotificationQueryService
    NotificationQueryServiceImpl --> NotificationRepository
    NotificationQueryServiceImpl --> UserAccessService
    NotificationQueryServiceImpl --> UserQueryService
    NotificationQueryServiceImpl --> OwnerContextQueryService
    NotificationQueryServiceImpl --> ProposalService
    NotificationQueryServiceImpl --> NoticeMapper
    NotificationQueryServiceImpl --> NoticeCursorCodec
    NotificationServiceImpl --> UserAccessService
    NotificationRepository --> Notification
    NotificationController --> NotificationTargetService
    NotificationTargetService --> NotificationRepository
    NotificationTargetService --> NotificationTargetResolver
    class AdministrationProposalController {
      +respond(actor,proposalId,choice) ProposalActionView
    }
    AdministrationProposalController --> ProposalService
    NotificationTargetService --> UserAccessService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP/trigger, DTO, query và reverse mapping

GET /api/v1/notifications?surface=bell →10, surface=page&cursor →20; GET /notifications/unread-count →{count}; POST /notifications/{id}/read →ReadReceipt; POST /notifications/read-all →ReadAllReceipt. GET `/notifications/{id}/target` là endpoint read-only đề xuất, sau read commit; owner target routes vẫn kiểm current authority.

```typescript
type NotificationView={id:number;eventType:NotificationEventType;isRead:boolean;
 occurredAt:string;lastUpdatedAt:string;actor:PublicActor|null;text:string;
 proposal?:{id:number;state:'open'|'answered'|'expired'|'superseded'|'invalid';choice:string|null;canRespond:boolean};
 canAppeal:boolean;targetKind:string}
type NotificationPageView={items:NotificationView[];nextCursor:string|null;unreadCount:number}
type ReadReceipt={notificationId:number;isRead:true;unreadCount:number}
type ReadAllReceipt={changedCount:number;unreadCount:number}
type NotificationTarget={mode:'NORMAL'|'OWNER_REVIEW';url:string}
```

400 invalid input/cursor,401 no session,403 BANNED,404 missing/foreign notice hoặc target unavailable,503 dependency/DB failure. **Target404 chỉ sau read200**, không cùng transaction rollback. Owner-review Post dùng contract `/api/v1/posts/{id}/review?contextType=...&contextId=...` đã có; Comment owner-review theo Post/Comment port với notice thuộc đúng author. Không nhận arbitrary redirect URL, allowlist internal route và opaque invite/case locator, không token trong URL.

Repository exact queries: pageOwned recipient filter/keyset(last_updated_at,id), indexes(recipient,last_updated_atDESC,idDESC) và unread partial index; findOwned(uid,id) projection, findOwnedForUpdate lock one own notice; markAll conditional SQL only own unread set. MarkRead chỉ isRead, không lastUpdatedAt. unreadCount COUNT toàn tập, không User.unreadNotificationCount field source đã derive. List actor names qua User, target labels và proposal states qua owner batch; warn/appeal/proposal FK one-to-one không thêm record tương ứng chỉ vì read.

Time JSON Instant UTC; FE Intl.DateTimeFormat vi-VN timeZone Asia/Ho_Chi_Minh, hiển thị occurredAt/eventtime và có lastUpdatedAt để order/update label, không đổi persisted timezone. Upvote actor mới nhất/count distinct do producer contract derive. Dữ liệu đích đã mất quyền chỉ generic label, không fetch private body; author anonymous identity policy do owner. SSE payload/count là invalidation để tránh frame cũ overwrite read ack; bump request generation sau mutation rồi refetch current API.

### Baseline kiến trúc và transaction

FR-M07 v1.5 Đã chốt; US-M07 Chờ duyệt; SC-M07 v1.5 **Đang soạn**. ARCH v0.11/ADR001/003 xác định `notification` sở hữu6 bảng: notifications,notification_emails,notification_settings,muted_posts,muted_conversations,counted_upvoters. Follow/Bookmark thuộc interaction, Chat messages/read markers thuộc chat, role proposal thuộc administration, Post/Comment thuộc post. Không SQL/repository xuyên owner hoặc dùng JPA association để thay service quyền. Foreign service signatures ở đây là proposed contracts nếu chưa có implementation.

HTTP dùng `ApiResponse<T>={code:number,message:string,data:T}`, numeric code khớp HTTP; validation `data.errors:[{field,message}]`. JSON success không dùng204; không copy ProblemDetail/businessCode chuỗi từ mẫu cũ. SSE khác HTTP JSON: `event: type`, `data: JSON của data`, không bọc ApiResponse, theo SseMessage source.

Viewer/principal/sid/current account qua User owner. Guest401; BANNED không được chuông/page/mark-read, DEACTIVATED/DELETED không tự có phiên ứng dụng. Mod/Admin chỉ có dữ liệu cá nhân. Điều kiện **tạo cho recipient** khác điều kiện **viewer**: BANNED/DEACTIVATED vẫn được lưu thông báo, DELETED không tạo mới. Causer DEACTIVATED/DELETED thay tên backend, không lấy tên/PII cũ từ snapshot để lộ. Không báo self ở sự kiện thường; bảo mật M01 còn GAP001, không gán actor=null hoặc bypass self tùy tiện.

Required owner writes cùng một workflow transaction proxy/TransactionTemplate, không REQUIRES_NEW nối tiếp hoặc @Async/broker/outbox cho dữ liệu bắt buộc. SSE sau commit, SMTP ngoài write transaction/locks. Khi cần nhiều User/reference lock, caller preplan scalar IDs và khóa tăng dần trước Group/Post/Conversation→notification rows; plan đổi thì abort/replan trước write. Notification service không tự lấy late User write lock sau khi caller đã giữ Post/Conversation. FK refs qua owner, không Notification tự tìm User/Post repo. Các read chỉ dùng projection/mapper, ORM hydrate implicit; constructor chỉ khi tạo entity/DTO mới. Helper JPA có thể initialize association, cần đo SQL thật.

Không event bus, durable SSE replay, Last-Event-ID hay exactly-once. Một stream có Authorization mỗi tab; mở nhiều tab tạo nhiều connection của cùng user là hợp lệ. DB lưu thông báo là nguồn tải lại; Chat badge lấy mốc đọc/tin được thấy từ Chat, không COUNT Notification hay cộng local số tin. Không cron xóa notifications cũ.


## 6. Thực thi, invariant, failure và đánh đổi

1. Read own list/current account,10/20projection và count toàn tập trong read snapshot; không đánh dấu đọc khi mở bell/page. Giữ infinite retention,20/20/15 fixture55.
2. Click: tx1 verify actor/recipient, lock notification, markRead idempotent, flush/count và commit. Sau ACK mới request target hiện hành. Foreign/BANNED/Guest bị từ chối trước writes.
3. Tx2 target chỉ đọc: owner grant normal hoặc narrow own-result context. Notfound/hidden/lostPrivate404 vẫn giữ isRead đã commit, no Chat changes. Trả URL internal không dùng href cũ làm authority.
4. Mark-all một UPDATE own unread kể cả ngoài10/20 đang thấy, không mảng IDs trên UI; unchanged states idempotent. Concurrent create/group update sau boundary được phép unread, source NOTE04 cần review exact semantics.
5. Proposal chỉ projection/handoff M10; deadline read-time không yêu cầu notification expiry job, không tự đổi persisted proposal state ở invalid E6/E7. HMI disable controls không bằng owner đã chốt trạng thái.
6. Keyset tốt hơn offset khi upvote lên đầu nhưng row lastUpdatedAt động có thể vượt head giữa pages; dedup id/current refresh tránh trùng UI, chưa chứng minh không thiếu dưới mọi concurrency. NOTE04/DR-NOTIFICATION-PAGINATION cần chốt snapshot/reconciliation; không tạo notification_snapshot table tự phát.
7. Hai request read→target giữ committed read khi target lỗi, đổi lại thêm round trip; một transaction duy nhất dễ rollback sai BR27. Internal resolver endpoint thêm contract nhưng tập trung safe route, không grant by arbitrary notificationId.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as NotificationsSurface
    participant A as NotificationApi
    participant H as SharedApi
    participant S as Server
    U->>P: open personal surface
    P->>P: capture route and viewer epoch
    alt Mở chuông10
    U->>P: loadBell(input)
    P->>A: loadBell(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/notifications?surface=bell
    S-->>H: NotificationPageView or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: NotificationPageView
    else Mở trang/cuộn20
    U->>P: loadPage(input)
    P->>A: loadPage(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/notifications?surface=page&cursor=...
    S-->>H: NotificationPageView or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: NotificationPageView
    else Bấm thông báo
    U->>P: markRead(input)
    P->>A: markRead(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/notifications/id/read
    S-->>H: ReadReceipt or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: ReadReceipt
    P->>A: resolveTarget(id)
    A->>H: apiFetch(target path,read options)
    H->>S: GET /api/v1/notifications/id/target
    S-->>H:200 NotificationTarget or404/503
    H-->>A: target result
    A-->>P: target result
    else Đánh dấu tất cả
    U->>P: markAllRead(input)
    P->>A: markAllRead(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/notifications/read-all
    S-->>H: ReadAllReceipt or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: ReadAllReceipt
    end
    P->>P: render safe current state
    U->>P: respondProposal(input)
    P->>A: respondProposal(input)
    A->>H: apiFetch(proposal path,post options)
    H->>S: POST proposal accept or decline
    S-->>H: ProposalActionView or typed rejection
    H-->>A: response or ApiError
    A-->>P: current action result
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor vào boundary thuộc luồng này, controls/state theo mục3. Không lấy userId tùy ý để xem/chỉnh người khác.

2. Khởi tạo model=null, pending=false; hủy/loại response cũ khi đổi target hoặc phiên.

3. Actor chọn nhánh Mở chuông10, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

4. Typed EmptyInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

5. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

6. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

7. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

8. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

9. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

10. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

11. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

12. Actor chọn nhánh Mở trang/cuộn20, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

13. Typed NoticePageInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

14. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

15. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

16. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

17. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

18. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

19. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

20. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

21. Actor chọn nhánh Bấm thông báo, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

22. Typed EmptyInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

23. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

24. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

25. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

26. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

27. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

28. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

29. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

30. ReadReceipt đã commit, FE apply read/count trước request đích.

31. Không rollback cache read hoặc resend mark-read khi target query lỗi.

32. Owner xác minh lại target/current quyền, không dùng href cached như grant.

33. 404 Nội dung không tồn tại là target result sau committed read, không phải write rollback.

34. Safe internal route hoặc error, không private content payload ở notice.

35. Navigate khi200;404 hiện Nội dung không tồn tại,503 read error, luôn giữ isRead đã commit.

36. Actor chọn nhánh Đánh dấu tất cả, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

37. Typed EmptyInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

38. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

39. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

40. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

41. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

42. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

43. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

44. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

45. Tên/text render an toàn, kiểm A11y/focus/menu keyboard theo UI Kit; role/quyền UI chỉ UX.

46. Action button stopPropagation, không chạy row markRead/navigation; current canRespond chỉ UX.

47. Pending riêng proposalId, choice accept/decline, không nhận recipient/role mới từ form.

48. Reuse Administration API contract POST /api/v1/me/proposals/id/accept hoặc /decline, numeric envelope.

49. Một Server boundary, owner Administration kiểm current subject/state/deadline/account.

50. Success role đổi theo owner;403/409 invalid không tự coi proposal expired, GAP003 giữ.

51. Không auto retry mutation sau timeout, refetch proposal/current principal trước cho chọn lại.

52. Success invalidate notice/currentUser; error giữ truthful state từ owner, không local grant role.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as NotificationController
    participant Q as NotificationQueryServiceImpl
    participant U as UserAccessService
    participant R as NotificationRepository
    participant A as UserQueryService
    participant O as OwnerContextQueryService
    participant P as ProposalService
    participant K as NoticeCursorCodec
    participant M as NoticeMapper
    participant S as NotificationServiceImpl
    participant E as Notification
    participant T as NotificationTargetService
    participant X as NotificationTargetResolver
    C->>Q: list(actor,input)
    Q->>U: requireNotificationReader(proof)
    Q->>K: decode(cursor,uid,surface)
    Q->>R: pageOwned(uid,key,limit)
    R-->>Q: NotificationRows
    Q->>R: countUnread(uid)
    Q->>A: publicActors(actorIds,viewer)
    Q->>O: noticeLabelsAndActions(actor,refs)
    Q->>P: notificationState(actor,proposalIds)
    Q->>M: page(rows,context,cursor,count)
    M-->>Q: NotificationPageView
    Q-->>C:200 read-only page
    C->>S: markRead(actor,id)
    S->>U: requireNotificationReader(proof)
    S->>R: findOwnedForUpdate(uid,id)
    S->>E: markRead()
    S->>R: flush()
    S->>R: countUnread(uid)
    S-->>C:200 ReadReceipt after commit
    C->>T: resolve(actor,id)
    T->>U: requireNotificationReader(proof)
    T->>R: findOwned(uid,id)
    T->>X: resolveOwnedNotice(actor,notice)
    X-->>T: safe target or404
    T-->>C:200 target or404 after read commit
    C->>S: markAllRead(actor)
    S->>U: requireNotificationReader(proof)
    S->>R: markAllOwnedUnread(uid)
    S->>R: countUnread(uid)
    S-->>C:200 ReadAllReceipt after commit
    C->>Q: unread(actor)
    Q->>U: requireNotificationReader(proof)
    Q->>R: countUnread(uid)
    Q-->>C:200 UnreadCountView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. surface=bell limit10/cursor absent, surface=page limit20/cursor; actor từ principal. Current own data dù ADMIN.

2. Session/current account, Guest401/BANNED403 trước query cá nhân.

3. Opaque authenticated scalar key(lastUpdatedAt,id); không query theo recipientId từ URL, token của người khác400.

4. SQL chỉ notifications với recipient=actor, order lastUpdatedAtDESC,idDESC, limit+1; không lọc isRead để giữ cả read/unread.

5. Projection/ORM hydrate implicit; không constructor entity hoặc markRead khi GET.

6. COUNT toàn bộ own isRead=false, không đếm10row hoặc Chat. List/count cùng read snapshot.

7. Batch current display: DEACTIVATED/DELETED labels, avatar mặc định/no link; không khôi phục PII.

8. Owner services Post/Group/Administration/Reward trả labels/actions có quyền, không join foreign repositories hoặc lấy hidden body để render notification.

9. Current proposal status/deadline/canRespond theo M10, không một field status độc lập ở Notification.

10. Construct safe NotificationView/NotificationPageView, time UTC; lastUpdatedAt sort, occurredAt giữ eventtime.

11. Không private text/anonymous real identity ngoài authority. Empty list/count0 không giả Chat rows.

12. Mở chuông/trang không thay isRead; giữ bản ghi vô thời hạn.

13. Request riêng khi click; server không resolve target trước write.

14. BANNED403/Guest401 no-write. Notice người khác404/no-write để tránh IDOR.

15. WHERE id+recipient dưới row lock, missing/foreign404; không trust targetRef hoặc count từ client.

16. isRead=true nếu trước false; đã true no-op; **giữ lastUpdatedAt/occurredAt**, read không đẩy lên đầu.

17. Commit read transaction độc lập, chỉ own notice. Lỗi persist rollback write và không resolve/navigation.

18. Actual count ack, không decrement client local khi read lại.

19. Từ đây read đã commit kể cả target request sau404/503. Không tự mark Chat hoặc notice khác.

20. HTTP GET target kế tiếp sau read acknowledgment, không bọc chung write transaction dễ rollback read.

21. Target endpoint kiểm current actor/session trước own query kể cả client gọi thẳng mà chưa markRead; không dùng endpoint như quyền đọc ngoài account gate.

22. Query đúng notificationId+recipient sau UserAccessService check; không page theo locator giả hoặc foreign record.

23. Current target permission qua owner: normal route, narrowly-scoped owner review, hoặc unavailable. NotificationId không thành blanket grant.

24. Deleted/hidden/lostPrivate→404 Nội dung không tồn tại; source ngoại lệ chủ Post/Comment trả owner-review, không restore.

25. UI vẫn cập nhật read/count dù navigation bị từ chối; target query lỗi503 cũng không undo read.

26. Không body recipient hoặc list10 IDs; principal scope duy nhất.

27. Auth/account trước UPDATE, không cho BANNED đi đường trực tiếp.

28. Một conditional UPDATE isRead=true WHERE recipient=uid AND isRead=false, kể cả ngoài page; lastUpdatedAt không đổi.

29. Count theo boundary cập nhật, concurrent new/group event sau boundary có thể unread, không hứa0vĩnh viễn.

30. Fixture3→0, Chat3cuộc/readmarker không đổi; API response thế hệ mới hơn mới apply.

31. GET /notifications/unread-count cho badge/catch-up không cần load list.

32. Own reader gate như GET list, no query userId tùy ý.

33. COUNT toàn own unread set, không Chat và không user cached counter.

34. {count:number}, read-only; query lỗi503 không fakecount0.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as NotificationController
    participant Q as NotificationQueryServiceImpl
    participant P as ProposalService
    participant AC as AdministrationProposalController
    C->>Q: list(actor,input)
    Q->>P: notificationState(actor,proposalIds)
    P-->>Q: ProposalViewMap
    Q-->>C:200 notification view
    AC->>P: respond(actor,proposalId,choice)
    P-->>AC: accepted or declined or typed rejection
    C->>Q: list(actor,input)
    Q-->>C: current proposal presentation
```

[![Sequence — proposal-handoff-sequence](diagrams/proposal-handoff-sequence.svg)](diagrams/proposal-handoff-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Xem proposal notice không tự read, scope own notice như list sequence.

2. M10 xét exact7×24h, answered/superseded/expired/invalid; không tự gắn expired cho replaced.

3. Notification mapper chỉ hiện current choices/label. Role decision chỉ M10.

4. Render HMI current state, không cập nhật Notification.isRead vì chỉ list.

5. Frontend gọi endpoint Administration đã có, subject binding từ verified notification/Proposal owner; không NotificationRepository viết User.role. Đây là request mới vào controller Administration, không NotificationController đổi role.

6. ACCEPT đổi role ngay theo M10;DECLINE giữ role. Invalid role/account E6/E7 giữ GAP003, không tự expire proposal để lấp source.

7. Invalidate own list/current principal sau success; UI invalid khóa controls theo handoff, không khẳng định persisted M10 state đã biết.

8. Notice cũ giữ vô thời hạn, đề xuất mới dùng notice ID mới, không overwrite cũ.

<!-- sequence-steps:authored:end -->

## 9. Trace exceptions, terminal và tự động hóa

### SC-M07-003 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Xem trang Thông báo và tải tới thông báo cũ nhất | E1.1 | FR-M07-05.02, FR-M07-03.04, FR-M07-05.01, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24 |
| E2 | system | M2 | Chưa có thông báo được lưu | E2.1 | FR-M07-05.01, FR-M07-05.02, FR-M07-05.05, FR-M07-05.10, BR-M07-02, BR-M07-12 |
| E3 | system | M2 | Đẩy trước đó tới thiết bị hiện tại đã thất bại | E3.1 | FR-M07-03.03, FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24 |
| E4 | system | M2 | Người gây N001 chuyển DEACTIVATED | E4.1 | FR-M07-05.12, BR-M07-24, FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22 |
| E5 | system | M2 | Người gây N001 chuyển DELETED | E5.1 | FR-M07-05.12, BR-M07-24, FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22 |
| E6 | system | M2 | Thông báo upvote đã đọc được gộp thêm trong cửa sổ5 phút | E6.1 | FR-M07-02.03, FR-M07-02.04, FR-M07-02.18, FR-M07-02.20, FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, BR-M07-05 |
| E7 | system | M2 | Lan ACTIVE trở lại sau thời gian DEACTIVATED hoặc BANNED | E7.1 | FR-M07-02.26, FR-M07-05.05, FR-M07-05.09, FR-M07-03.04, FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24 |
| E8 | system | M2 | Người yêu cầu đang BANNED | E8.1 | FR-M07-05.09, FR-M07-02.26, BR-M07-24 |
| E9 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M07-05.06 |
| E10 | system | M1 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M07-05.01, FR-M07-03.04, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E2 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E3 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E4 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E5 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E6 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E7 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E8 | 403 | BANNED/Guest không đọc, giữ bản ghi và unread. |
| E9 | 401 | BANNED/Guest không đọc, giữ bản ghi và unread. |
| E10 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |

### SC-M07-003 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và tài khoản không BANNED, tải thông báo của Lan từ nguồn đã lưu dù đẩy trước đó có lỗi. Trả10 mục gần nhất theo lần cập nhật cuối, nhãn read/unread, giờ Việt Nam và số chưa đọc của toàn tập; chỉ mở chuông nên không đánh dấu đọc. Dữ liệu kết quả theo bước: Hiện N001…N010; chuông=3 (gồm N011 ngoài 10 mục); N001/N003/N011 vẫn chưa đọc; Chat=3 cuộc, không cộng vào chuông |
| E1.6 | SUCCESS | Hệ thống tiếp tục trả tối đa20 thông báo kế tiếp của Lan tới mục cũ nhất; giữ toàn bộ bản ghi và trạng thái đọc. Dữ liệu kết quả theo bước: N041…N055; tổng 55/55; chưa đọc3; lô cuối15 |
| E2.1 | SUCCESS | Hệ thống trả danh sách rỗng và số chưa đọc0, không tạo thông báo giả hoặc đưa tin Chat vào để lấp. Dữ liệu kết quả theo bước: notifications=[]; chuông 0; Chat vẫn3 theo D-CHAT |
| E3.1 | SUCCESS | Hệ thống tải từ bản ghi đã lưu và trả10 mục D-NOT gần nhất cùng số chưa đọc; không đẩy lại như retry email và không coi push lỗi là mất thông báo. Dữ liệu kết quả theo bước: N001…N010; chưa đọc3; bản ghi nguồn vẫn55; thiết bị khác không có bản ghi riêng cho cùng người nhận |
| E4.1 | SUCCESS | Hệ thống trả danh sách của Lan, thay tên causer theo trạng thái hiện tại, không xóa thông báo hoặc đồng nhất causer với người nhận. Dữ liệu kết quả theo bước: N001 hiện tên “Tài khoản tạm thời vô hiệu hoá”; giữ 55 bản và unread 3; Lan vẫn ACTIVE |
| E5.1 | SUCCESS | Hệ thống trả danh sách của Lan, thay tên causer theo trạng thái hiện tại, không xóa thông báo hoặc đồng nhất causer với người nhận. Dữ liệu kết quả theo bước: N001 hiện tên “[Người dùng đã xóa]”; giữ 55 bản và unread 3; Lan vẫn ACTIVE |
| E6.1 | SUCCESS | Hệ thống đọc trạng thái mới đã lưu sau AUT002: đưa thông báo gộp lên đầu theo cập nhật cuối, hiện causer mới nhất và số người khác nhau, unread lại. Không khẳng định có đẩy lại mọi cập nhật gộp. Dữ liệu kết quả theo bước: Snapshot riêng: N900 tạo10:00, đã đọc; 10:02 thêm người mới→N900 unread, lên đầu; trước unread 3, sau4; cửa sổ vẫn hết10:05 |
| E7.1 | SUCCESS | Hệ thống kiểm trạng thái ACTIVE hiện tại rồi trả những thông báo của Lan đã được lưu cả trong thời gian bị hạn chế; không tạo lại bản sao chỉ vì tài khoản hoạt động trở lại. Dữ liệu kết quả theo bước: N901 phát khi Lan DEACTIVATED, N902 phát khi BANNED, đều đã lưu; hiện lại theo thứ tự cập nhật thực tế và trạng thái đã lưu |
| E8.1 | REJECTED | Hệ thống không cho xem chuông/trang Thông báo; các bản ghi được tạo và giữ theo quy tắc người nhận, không xóa do bị từ chối xem. Dữ liệu kết quả theo bước: Lan BANNED; D-NOT vẫn lưu |
| E9.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E10.2 | SUCCESS | Hệ thống kiểm phiên và tài khoản không BANNED, tải thông báo của Mod Mai từ nguồn đã lưu dù đẩy trước đó có lỗi. Trả10 mục gần nhất theo lần cập nhật cuối, nhãn read/unread, giờ Việt Nam và số chưa đọc của toàn tập; chỉ mở chuông nên không đánh dấu đọc. Dữ liệu kết quả theo bước: Hiện N001…N010; chuông=3 (gồm N011 ngoài 10 mục); N001/N003/N011 vẫn chưa đọc; Chat=3 cuộc, không cộng vào chuông |

### SC-M07-004 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | N003 vốn đã đọc | E1.1 | FR-M07-06.02, FR-M07-06.04, FR-M07-05.05, BR-M07-14 |
| E2 | system | M2 | Đích không khả dụng: nội dung đã bị xóa | E2.1 | FR-M07-05.13, FR-M07-06.01, BR-M07-27 |
| E3 | system | M2 | Đích không khả dụng: nội dung bị ẩn, người mở không thuộc ngoại lệ chủ nội dung | E3.1 | FR-M07-05.13, FR-M07-06.01, BR-M07-27 |
| E4 | system | M2 | Đích không khả dụng: Lan rời nhóm Private nên không còn quyền xem đích | E4.1 | FR-M07-05.13, FR-M07-06.01, BR-M07-27 |
| E5 | user-choice | M1 | Chủ bài mở thông báo kết quả xử lý về bài đã xóa hẳn của mình | E5.1 | FR-M07-06.01, FR-M07-06.02, FR-M07-05.13, FR-M07-05.05, FR-M07-06.04, BR-M07-14, BR-M07-27, FR-M03-07.08, FR-M03-07.09 |
| E6 | user-choice | M1 | Tác giả mở thông báo bình luận của mình bị ẩn | E6.1 | FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-05.05, FR-M07-06.04, BR-M07-14, BR-M07-27, FR-M04-06.01, FR-M04-06.04 |
| E7 | system | M2 | Yêu cầu trỏ thông báo của người khác | E7.1 | FR-M07-05.05 |
| E8 | system | M2 | Lan đang BANNED | E8.1 | FR-M07-05.09 |
| E9 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M07-05.06, FR-M07-06.06 |
| E10 | system | M1 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M07-06.01, FR-M07-06.02, FR-M07-05.05, FR-M07-05.13, FR-M07-06.04, BR-M07-14, BR-M07-27 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E2 | 200 read →404 target | isRead đã commit, count3→2, giữ notice; owner target không khả dụng. |
| E3 | 200 read →404 target | isRead đã commit, count3→2, giữ notice; owner target không khả dụng. |
| E4 | 200 read →404 target | isRead đã commit, count3→2, giữ notice; owner target không khả dụng. |
| E5 | 200 read +200 owner-review | Đúng chủ nội dung, read-only context Post/Comment; không restore/mutation/report identity. |
| E6 | 200 read +200 owner-review | Đúng chủ nội dung, read-only context Post/Comment; không restore/mutation/report identity. |
| E7 | 404 | Chặn trước read mutation, không thay notice người khác/BANNED/Guest. |
| E8 | 403 | Chặn trước read mutation, không thay notice người khác/BANNED/Guest. |
| E9 | 401 | Chặn trước read mutation, không thay notice người khác/BANNED/Guest. |
| E10 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |

### SC-M07-004 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên/quyền thông báo của Lan, chuyển N003 thành đã đọc rồi kiểm đích/quyền hiện tại và đưa Lan tới C701/P701 được phép xem. Giữ bản ghi thông báo và trạng thái đọc của Chat. Dữ liệu kết quả theo bước: N003 read; chuông 3→2; bản ghi vẫn55; Chat vẫn3 cuộc; không tự đánh dấu thông báo khác |
| E1.1 | SUCCESS | Hệ thống giữ N003 đã đọc, kiểm đích/quyền và mở C701/P701 hợp lệ; không giảm số chưa đọc thêm một lần. Dữ liệu kết quả theo bước: N003 read trước/sau; snapshot unread 2→2; Chat 3 |
| E2.1 | REJECTED | Hệ thống xác nhận N003 của Lan, đánh dấu đã đọc trước; đích không được mở nên hiện “Nội dung không tồn tại”. Giữ thông báo và không sửa read marker Chat. Dữ liệu kết quả theo bước: N003 unread→read; chuông 3→2; bản ghi vẫn55; nguyên nhân=nội dung đã bị xóa |
| E3.1 | REJECTED | Hệ thống xác nhận N003 của Lan, đánh dấu đã đọc trước; đích không được mở nên hiện “Nội dung không tồn tại”. Giữ thông báo và không sửa read marker Chat. Dữ liệu kết quả theo bước: N003 unread→read; chuông 3→2; bản ghi vẫn55; nguyên nhân=nội dung bị ẩn, người mở không thuộc ngoại lệ chủ nội dung |
| E4.1 | REJECTED | Hệ thống xác nhận N003 của Lan, đánh dấu đã đọc trước; đích không được mở nên hiện “Nội dung không tồn tại”. Giữ thông báo và không sửa read marker Chat. Dữ liệu kết quả theo bước: N003 unread→read; chuông 3→2; bản ghi vẫn55; nguyên nhân=Lan rời nhóm Private nên không còn quyền xem đích |
| E5.2 | SUCCESS | Hệ thống đánh dấu N910 đã đọc, thực hiện đường xem lại M03: trả nội dung P702 ở chế độ chỉ đọc, không cho khôi phục/sửa qua đường này và không lộ người báo cáo. Không dùng thông báo để công khai bài cho người khác. Dữ liệu kết quả theo bước: N910 read; P702 chỉ đọc; không khẳng định bài được phục hồi |
| E6.2 | SUCCESS | Hệ thống đánh dấu N911 đã đọc, trả nội dung C702 chỉ đọc kèm nhãn cho biết bình luận đang bị ẩn theo M04; không gỡ ẩn/sửa/xóa hoặc tạo khiếu nại bình luận riêng. Dữ liệu kết quả theo bước: N911 read; C702 vẫn Bị ẩn; không tiết lộ thông tin người báo cáo |
| E7.1 | REJECTED | Hệ thống từ chối đọc/cập nhật/chuyển đích từ bản ghi không thuộc Lan; không dùng ID trực tiếp để vượt quyền. Dữ liệu kết quả theo bước: N003 trong snapshot nhánh thuộc Bình; trạng thái của Bình không đổi |
| E8.1 | REJECTED | Hệ thống từ chối truy cập thông báo, không cập nhật read bằng đường trực tiếp khi tài khoản không được xem. Dữ liệu kết quả theo bước: Lan BANNED; N003 của Lan chưa đọc vẫn giữ |
| E9.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E10.2 | SUCCESS | Hệ thống kiểm phiên/quyền thông báo của Mod Mai, chuyển N003 thành đã đọc rồi kiểm đích/quyền hiện tại và đưa Mod Mai tới C701/P701 được phép xem. Giữ bản ghi thông báo và trạng thái đọc của Chat. Dữ liệu kết quả theo bước: N003 read; chuông 3→2; bản ghi vẫn55; Chat vẫn3 cuộc; không tự đánh dấu thông báo khác |

### SC-M07-005 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Tập thông báo đã đọc hết hoặc rỗng | E1.1 | FR-M07-06.03, FR-M07-06.05, FR-M07-05.05, BR-M07-14 |
| E2 | system | M2 | Yêu cầu muốn đánh dấu dữ liệu của người khác | E2.1 | FR-M07-05.05 |
| E3 | system | M2 | Tài khoản không được truy cập thông báo vì BANNED | E3.1 | FR-M07-05.09, FR-M07-06.06 |
| E4 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M07-06.06 |
| E5 | system | M1 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M07-06.03, FR-M07-05.05, FR-M07-06.05, FR-M07-06.06, BR-M07-14 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E2 | 400/403 | Không nhận target recipient trong body hoặc cập nhật dữ liệu không thuộc actor; no-write. |
| E3 | 403 | Không nhận target recipient trong body hoặc cập nhật dữ liệu không thuộc actor; no-write. |
| E4 | 401 | Không nhận target recipient trong body hoặc cập nhật dữ liệu không thuộc actor; no-write. |
| E5 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |

### SC-M07-005 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và phạm vi dữ liệu của Lan; chuyển mọi thông báo chưa đọc của Lan thành đã đọc kể cả ngoài phần đang hiển thị, giữ các bản vốn đã đọc. Trả chuông 0 và giữ mốc đọc/số cuộc Chat, không xóa thông báo. Dữ liệu kết quả theo bước: N001, N003, N011 đều read; unread 3→0; vẫn55 bản; thông báo Bình không đổi; Chat 3 cuộc/8 tin được thấy chưa đọc giữ nguyên |
| E1.1 | SUCCESS | Hệ thống xác nhận người thao tác, giữ tập read/rỗng và trả unread 0, không phát sinh thay đổi Chat hoặc bản ghi thông báo mới. Dữ liệu kết quả theo bước: notifications=[] hoặc55 bản đều read; unread 0→0; Chat 3 |
| E2.1 | REJECTED | Hệ thống chỉ cho thao tác phạm vi của chính Lan, từ chối yêu cầu chỉ định toàn bộ thông báo của Bình. Dữ liệu kết quả theo bước: target recipient=U-BINH; read/unread của Bình không đổi |
| E3.1 | REJECTED | Hệ thống áp quyền truy cập trước cập nhật, từ chối đường đánh dấu từ trang thông báo không được phép xem. Dữ liệu kết quả theo bước: Lan BANNED; không thay unread từ yêu cầu này |
| E4.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E5.2 | SUCCESS | Hệ thống kiểm phiên và phạm vi dữ liệu của Mod Mai; chuyển mọi thông báo chưa đọc của Mod Mai thành đã đọc kể cả ngoài phần đang hiển thị, giữ các bản vốn đã đọc. Trả chuông 0 và giữ mốc đọc/số cuộc Chat, không xóa thông báo. Dữ liệu kết quả theo bước: N001, N003, N011 đều read; unread 3→0; vẫn55 bản; thông báo Bình không đổi; Chat 3 cuộc/8 tin được thấy chưa đọc giữ nguyên |

### SC-M07-006 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Người nhận chọn Từ chối đề xuất còn hiệu lực | E1.1 | FR-M07-02.16, FR-M07-02.28, BR-M07-20, FR-M10-03.03, FR-M10-03.04 |
| E2 | user-choice | M1 | Người dùng USER chấp nhận đề xuất làm Admin do ADMIN gốc gửi | E2.1 | FR-M07-05.02, FR-M07-02.14, FR-M07-03.04, FR-M07-05.01, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05, FR-M10-07.06, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |
| E3 | system | M4 | Đề xuất đã được trả lời sau lúc hiển thị, trước xử lý lựa chọn mới | E3.1 | FR-M07-02.28, FR-M10-03.06 |
| E4 | system | M4 | Đề xuất hết hạn sau lúc hiển thị, trước xử lý lựa chọn | E4.1 | FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M10-03.08 |
| E5 | system | M4 | Đề xuất cũ bị thay sau lúc hiển thị, trước xử lý lựa chọn | E5.1 | FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M10-03.08 |
| E6 | system | M4 | Vai trò không còn hợp lệ ở lúc chấp nhận | E6.1 | FR-M10-03.10 |
| E7 | system | M4 | Tài khoản không còn ACTIVE tại lúc chấp nhận | E7.1 | FR-M10-03.11 |
| E8 | user-choice | M1 | Đề xuất đã trả lời trước khi mở danh sách | E8.1 | FR-M07-05.02, FR-M07-02.28, FR-M10-03.06, FR-M07-05.05 |
| E9 | user-choice | M1 | Đề xuất đã hết hạn trước khi mở danh sách | E9.1 | FR-M07-05.02, FR-M07-02.31, BR-M07-20, FR-M10-02.10, FR-M07-05.05 |
| E10 | user-choice | M1 | Đề xuất đã bị thay thế trước khi mở danh sách | E10.1 | FR-M07-05.02, FR-M07-02.30, FR-M07-02.32, BR-M07-20, FR-M10-02.08, FR-M07-05.05 |
| E11 | system | M2 | Thông báo đề xuất không thuộc người đang xem | E11.1 | FR-M07-05.05, FR-M10-03.07 |
| E12 | system | M4 | Người gửi lựa chọn khác người được đề xuất | E12.1 | FR-M10-03.07 |
| E13 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M07-05.06 |
| E14 | system | M1 | ACT-003 — Người đang MODERATOR chấp nhận đề xuất làm Admin của ADMIN gốc. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M07-05.02, FR-M07-02.14, FR-M07-03.04, FR-M07-05.01, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.07, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-22, BR-M07-24, FR-M07-02.15, FR-M07-02.16, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-07.05, FR-M10-03.02, FR-M10-03.09, FR-M10-03.10, FR-M10-03.11 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E2 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |
| E3 | 409 từ M10 | Current state không nhận lựa chọn; answered/expired/superseded trình bày đúng lý do, không đổi role. |
| E4 | 409 từ M10 | Current state không nhận lựa chọn; answered/expired/superseded trình bày đúng lý do, không đổi role. |
| E5 | 409 từ M10 | Current state không nhận lựa chọn; answered/expired/superseded trình bày đúng lý do, không đổi role. |
| E6 | 403/409 theo M10 | Role/account invalid, role giữ; proposal state/retry giữ GAP003, không tự chốt. |
| E7 | 403/409 theo M10 | Role/account invalid, role giữ; proposal state/retry giữ GAP003, không tự chốt. |
| E8 | 200 list, action unavailable | END:REJECTED là mục tiêu phản hồi không được thực hiện, không phải GET list bị lỗi; trạng thái đúng source. |
| E9 | 200 list, action unavailable | END:REJECTED là mục tiêu phản hồi không được thực hiện, không phải GET list bị lỗi; trạng thái đúng source. |
| E10 | 200 list, action unavailable | END:REJECTED là mục tiêu phản hồi không được thực hiện, không phải GET list bị lỗi; trạng thái đúng source. |
| E11 | 404/403 | Sai owner/actor hoặc Guest không phản hồi hộ, no role/write. |
| E12 | 404/403 | Sai owner/actor hoặc Guest không phản hồi hộ, no role/write. |
| E13 | 401 | Sai owner/actor hoặc Guest không phản hồi hộ, no role/write. |
| E14 | 200 | Đúng own scope và terminal nguồn; không ghi khi chỉ GET, không tác động Chat. |

### SC-M07-006 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm lại đúng người nhận, hiệu lực/chưa trả lời và vai trò/tài khoản M10 hiện tại; chuyển lựa chọn cho M10 và hoàn tất đổi vai trò MODERATOR ngay. Ghi đề xuất Đã chấp nhận, hiện lựa chọn trên N841, khóa chọn lại và trả kết quả trong danh sách thông báo. Dữ liệu kết quả theo bước: Lan USER→MODERATOR; R841 Đã chấp nhận; N841 hiện lựa chọn đã chấp nhận, không còn lựa chọn mới; không xóa N841 |
| E1.2 | SUCCESS | Hệ thống kiểm đúng người nhận/hiệu lực, ghi R841 Đã từ chối, giữ vai trò USER; hiện lựa chọn đã từ chối trên N841, khóa chọn lại và trả kết quả. Đây là hoàn thành phản hồi của actor. Dữ liệu kết quả theo bước: Lan USER→USER; R841 Đã từ chối; N841 được giữ |
| E2.4 | SUCCESS | Hệ thống kiểm lại điều kiện M10, đổi vai trò ADMIN ngay; ghi Đã chấp nhận, hiện lựa chọn và khóa chọn lại, giữ thông báo. Dữ liệu kết quả theo bước: Lan USER→ADMIN; R842 Đã chấp nhận |
| E3.1 | REJECTED | Hệ thống từ chối nhận lựa chọn mới, giữ quyết định và vai trò đã có, hiện lựa chọn đã chọn trên thông báo. Dữ liệu kết quả theo bước: R841 còn hiệu lực lúc M2; trước xử lý M4 đã Đã từ chối; người nhận vẫn USER |
| E4.1 | REJECTED | Hệ thống dùng trạng thái M10, hiện “Đã hết hạn”, không cho Chấp nhận/Từ chối, giữ nguyên vai trò. Dữ liệu kết quả theo bước: R841 gửi 03/11 09:00; M2 lúc09/11 10:00 còn hạn; lựa chọn xử lý10/11 09:00:01 đã quá hạn, chưa trả lời |
| E5.1 | REJECTED | Hệ thống từ chối lựa chọn trên đề xuất cũ, giữ thông báo mới riêng; không tự gán nhãn hết hạn cho nguyên nhân thay thế. Dữ liệu kết quả theo bước: R841 còn hiệu lực lúc M2; trước M4 có R843 mới cùng loại/cùng người nên R841 Hết hiệu lực; N843 khác N841 |
| E6.1 | REJECTED | Hệ thống từ chối chấp nhận theo M10, không đổi vai trò hoặc ghi một lần chấp nhận thành công giả. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. Dữ liệu kết quả theo bước: R841 đề xuất Mod nhưng Lan đã là ADMIN ở lúc chọn |
| E7.1 | REJECTED | Hệ thống từ chối chấp nhận theo M10, giữ vai trò; không dùng điều kiện ACTIVE lúc mở danh sách thay điều kiện khi chọn. Nhận kết quả từ chối của M10. Trạng thái đề xuất sau lần xử lý và khả năng thử lại thuộc GAP-SC-M07-003. Dữ liệu kết quả theo bước: Lan chuyển DEACTIVATED/BANNED trước xử lý lựa chọn |
| E8.2 | REJECTED | Hệ thống trả thông báo của Lan với lựa chọn đã từ chối, không hiện hai lựa chọn còn dùng được và không nhận quyết định mới. Dữ liệu kết quả theo bước: R841 đã Đã từ chối; vai trò USER |
| E9.2 | REJECTED | Hệ thống trả thông báo hiện Đã hết hạn theo M10, không cho chọn Chấp nhận/Từ chối, không đổi vai trò. Dữ liệu kết quả theo bước: R841 gửi 01/11 09:00; lúc mở09/11 10:00 đã quá7×24 giờ, chưa trả lời |
| E10.2 | REJECTED | Hệ thống trả thông báo cũ không còn lựa chọn có hiệu lực và giữ thông báo mới riêng; không gán nhãn hết hạn cho nguyên nhân thay thế. Dữ liệu kết quả theo bước: R841 cũ Hết hiệu lực; R843 mới cùng loại/cùng Lan còn hiệu lực, N843 mới khác N841 |
| E11.1 | REJECTED | Hệ thống không hiển thị thông báo đề xuất của Bình qua danh sách/ID cho Lan và không cho phản hồi hộ. Dữ liệu kết quả theo bước: N841 trong snapshot nhánh thuộc U-BINH |
| E12.1 | REJECTED | Hệ thống từ chối phản hồi, không đổi vai trò hoặc quyết định của người nhận thật. Dữ liệu kết quả theo bước: Lan gửi lựa chọn cho R841 của Bình |
| E13.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E14.4 | SUCCESS | Hệ thống kiểm điều kiện M10 và đổi vai trò ADMIN ngay, ghi Đã chấp nhận, hiện lựa chọn/khóa chọn lại và giữ N844. Dữ liệu kết quả theo bước: Mai MODERATOR→ADMIN; R844 Đã chấp nhận |

### AUT/RULE liên quan

| ID | Trigger/phạm vi | Contract/kết quả | Nguồn |
|---|---|---|---|
| AUT-M07-007 | Vòng đời đề xuất từ M10 | Đề xuất mới có thông báo mới; trả lời hiện lựa chọn/khóa chọn lại. Đủ 7×24 giờ mà chưa trả lời: Hết hiệu lực, thông báo Đã hết hạn; đề xuất mới cùng loại/cùng người thay đề xuất cũ cũng khóa lựa chọn cũ nhưng không tự đặt nhãn hết hạn cho lý do thay thế. Không xóa thông báo cũ, không đổi role do thời gian trôi hoặc chỉ có đề xuất mới. | FR-M07-02.14, FR-M07-02.28, FR-M07-02.30, FR-M07-02.31, FR-M07-02.32, BR-M07-20, FR-M10-02.10, FR-M10-07.10 |
| RULE-M07-001 | Kênh/người nhận/quyền | Chỉ các loại BR01/03, đúng owner và quyền Private; không tự nhận sự kiện của mình, không tạo cho DELETED; giữ tạo cho BANNED/DEACTIVATED nhưng quyền xem độc lập. Không Accepted Answer, nhắc Lớp/Khối, thông báo Topic có bài mới, đổi Topic/Tag bởi Mod/Admin, khiếu nại chỉ ADMIN thấy, digest hay cài đặt theo loại. Nhắc tên vẫn chịu quyền/recipient chung và mốc công khai của M01; bảo mật cần làm rõ causer theo GAP001. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.10, FR-M07-02.11, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, BR-M07-01, BR-M07-03, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24 |
| RULE-M07-002 | Lưu/hiện/đọc/mở | Giữ vô thời hạn, lưu UTC và hiện Asia/Ho_Chi_Minh; chuông 10/trang 20 mỗi lần, cập nhật cuối giảm dần, số unread toàn tập không tính Chat. Chỉ xem của mình, Guest bị từ chối, BANNED không xem. Mở danh sách không đọc; click từng thông báo đọc trước kiểm đích, đã đọc giữ nguyên; mark-all chỉ thông báo mình. Đích xóa/ẩn/mất quyền hiện Nội dung không tồn tại vẫn giữ read/bản ghi; ngoại lệ chủ nội dung chỉ đọc thuộc M03/M04. Causer DEACTIVATED/DELETED hiện nhãn đã chốt, không tự đổi thông báo về unread ngoài gộp upvote. | FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.06, FR-M07-05.07, FR-M07-05.09, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.03, FR-M07-06.04, FR-M07-06.05, FR-M07-06.06, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-14, BR-M07-22, BR-M07-24, BR-M07-27 |
| RULE-M07-003 | Follow và vòng đời | Chỉ User/Topic; phiên bắt buộc, không tự follow mình hoặc bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ; M01 xóa quan hệ khi DELETED, M05 chuyển/bỏ follow khi gộp/xóa Topic. Unfollow không báo; follow lại không lặp sự kiện của cặp; Topic không sinh thông báo. Chưa tự chốt bắt đầu follow DEACTIVATED ngoài nguồn (GAP002). | FR-M07-01.01, FR-M07-01.02, FR-M07-01.03, FR-M07-01.04, FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, FR-M07-01.11, FR-M07-01.12, FR-M07-01.13, BR-M07-15, BR-M07-25, FR-M01-12.08, FR-M05-07.06, FR-M05-08.06 |
| RULE-M07-004 | Mute Chat, popup và chỉ báo | Popup cần thành viên+đang mở ứng dụng+không xem đúng cuộc+không mute riêng+không global mute. Global chặn mọi cuộc không ngoại lệ; bỏ global giữ per mute; mute không đổi số cuộc unread. Rời/kick nhóm chat reset per mute khi vào lại, global vẫn chi phối. Mark-all chuông không đọc Chat. ACT-003 có quyền cá nhân như User, không xem thông báo hay mốc tin của người khác. | FR-M07-07.02, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.01, FR-M07-09.02, FR-M07-09.03, FR-M07-09.04, FR-M07-09.05, FR-M07-09.06, FR-M07-09.07, FR-M07-09.08, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-07.10 |
| RULE-M07-005 | Mute theo bài | Công tắc mọi bài cho người đăng nhập, không đòi từng tương tác/tác giả. Theo cặp người–bài, chặn4 nhóm: bình luận mới/trả lời/upvote bài/upvote bình luận mình trong bài. Nhắc tên và xử lý khác vẫn theo điều kiện quyền/recipient. Bật lại nhận từ thời điểm đó; không ảnh hưởng người khác hay xóa thông báo cũ, không tự thêm replay sự kiện đã mute. | FR-M07-08.01, FR-M07-08.02, FR-M07-08.03, FR-M07-08.04, FR-M07-08.05, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, BR-M07-06, BR-M07-07 |

## 10. Nghiệm thu dự kiến khi code

Chưa chạy runtime; test PostgreSQL thật cho transaction/unique/locks, browser cho focus/epoch/SSE, fake SMTP kiểm số lần thử mà không gửi email thật.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | D-NOT55 bell/page | 10,20/20/15, unread3 toàn tập kể cảN011, GET không read |
| IMP-02 | Own vs foreign/BANNED/Guest | No unauthorized data/read writes; ADMIN cá nhân |
| IMP-03 | Click valid/read-again | 3→2,2→2, lastUpdatedAt giữ |
| IMP-04 | Target deleted/hidden/lostPrivate | read200 commit rồi404, Chat giữ |
| IMP-05 | Own processed Post/Comment | Read-only narrow context, no restore/report identity |
| IMP-06 | Mark-all only10visible | N001/N003/N011 read, Chat3cuộc/8tin giữ |
| IMP-07 | Concurrent upvote/read/count | Row lock current state, old SSE không overwrite ack; NOTE04 giữ |
| IMP-08 | Actor deactivated/deleted | Backend placeholder/no PII, notice retained |
| IMP-09 | SSE failed/reopen | DB API trả đủ, no push retry |
| IMP-10 | Proposal 7days/superseded/answered | Projection từ M10, exactdeadline, no wrong expired label |
| IMP-11 | Invalid proposal/account | M10 rejection/role giữ, GAP003 không tự expire |
| IMP-12 | DB writefail vs targetfail | Writefail rollback/no navigation; targetfail không rollback read |

## 11. Quyết định, dependency và source GAP

GAP-SC-M07-003 giữ owner proposal state/retry. NOTE-M07-04 chưa chốt concurrent paging/read multi-device; DR-NOTIFICATION-PAGINATION ghi keyset/dedup/refresh như proposal, chưa claim snapshot tuyệt đối. Source GAP001 tạo bảo mật không chặn read độc lập. API target là kỹ thuật để giữ read-before-rejection.

| GAP | Căn cứ | Unknown | Scope | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M07-003 | UC-M07-006/A4, UC-M10-005, UC-M10-009, FR-M10-03.10, FR-M10-03.11, BR-M10-27 | M10 đã trả từ chối và vai trò không đổi. Trạng thái đề xuất sau lần xử lý và khả năng thử lại chưa xác định tại owner M10. | SC-M07-006/E6.1, SC-M07-006/E7.1, GAP-SC-M10-001 | yes | open | - |

Không tự sửa/duyệt nguồn hoặc cho rằng technical proposal đã đóng GAP. Codegen phải dùng cùng owner contract, các phụ thuộc TV2 là interface bàn giao, chưa xác nhận đã implement.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Đã audit 54 liên kết, hash nguồn và đối chiếu called methods với class declarations: không phát hiện lỗi. Đây là kiểm định tài liệu, không Java compiler/DB/browser runtime. User review pending. Các quyết định mục11 còn mở, chưa tích hoàn tất.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M07.md` | a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9 |
| `docs/specs/scenarios/M07/SC-M07.md` | eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203 |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java` | bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137 |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java` | 9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java` | 09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java` | 168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8 |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java` | d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96 |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M04.md` | c2fe0e4f6c4bc6835af27585cb711ac03f9fed516d435e759d20ddd58bfd1039 |
| `docs/specs/fr/FR-M10.md` | 3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c |
| `.agents/.gpt/system_analysis/output/class-design/post/review-own-content/design.md` | 6fe5ed56f2ae3f728dc18c86337b13e6f61970461c6c4b9869d9d1d55fa2c8bb |
| `source/frontend/src/features/notification/pages/NotificationsPage.tsx` | 2dcf20768cf1a00adbdebe77240e99d7bb2af5562140edc153b182726b6637de |
