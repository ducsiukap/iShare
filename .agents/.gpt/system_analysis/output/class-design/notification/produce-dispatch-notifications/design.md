# Tạo, gộp và đẩy thông báo theo kết quả nghiệp vụ — phân tích và thiết kế phục vụ code

[Vietnamese Doc] — 07/12/2026. Module code `notification`, Thành viên1. Một design.md cuối cùng và SVG kèm theo, không chương báo cáo. Chưa application code/runtime; user review pending.

## 1. Phạm vi và căn cứ

AUT001/002/003/006: tiếp nhận owner transitions, tạo/gộp Notification và push sau commit. Không viết thay producer nghiệp vụ của Post/Interaction/Administration/Statistics; ghi đủ contract bàn giao. Bao gồm shared authenticated stream foundation thuộc TV1, vì có consumer thực nên bổ sung client class/sequence dù manifest giữ loại system.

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
- [sse.ts](../../../../../../../source/frontend/src/shared/sse.ts)
- [App.tsx](../../../../../../../source/frontend/src/app/App.tsx)
- [SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java)
- [SseMessage.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/sse/SseMessage.java)
- [SseHttpLifecycleBridge.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/web/sse/SseHttpLifecycleBridge.java)
- [SseConnectionRegistry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/web/sse/SseConnectionRegistry.java)
- [SseProperties.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/config/properties/SseProperties.java)
- [NotificationEventType.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/NotificationEventType.java)

## 2. Suy dẫn boundary, control và operation

| Control/trigger SC | in/out/sub | Operation/owner/result |
|---|---|---|
| Owner transition | in/sub | Direct NotificationService.create in same required transaction |
| Upvote actual change | in/sub | UpvoteNotificationService.recordLocked under target lock |
| First public post | in/sub | Interaction currentUserFollowers→perrecipient permission→create |
| Authenticated app/tab | in/out | Shared fetch SSE, current API catch-up |

## 3. Thiết kế client và state

Luồng nghiệp vụ là trigger nền, không có trang tạo Notification. Client thật là shared SSE consumer của app shell: `SseProvider`, `SseBus`, `useSseEvent`, đã có ở source/frontend/src/shared/sse.ts; App.tsx cũng đã invalidateQueries khi reconnect. Tái sử dụng một fetch stream/tab có Authorization, không tạo EventSource trong NotificationBell/ChatPopup. NotificationPage hiện chưa có nghiệp vụ hoàn chỉnh.

Delta cần làm: parser hiện hỗ trợ UTF-8 qua TextDecoderStream, CRLF, nhiều data line/comment, nhưng buffer không bounded, JSON sai vẫn emit string và useSseEvent chỉ cast T. Bổ sung schema guard từng event và giới hạn frame/buffer khớp maxEventBytes cấu hình server. Loop hiện retry vô hạn với backoff cap30s, chưa phân biệt403/429/503; thiết kế tiếp tục reconnect nhưng dừng khi session/account mất quyền, tôn trọng Retry-After, cleanup cả timer bằng AbortSignal, không tạo loop mới chồng loop cũ. Không coi cap30s là tổng thời gian retry.

Initial data load và stream readiness có race: provider báo ready sau HTTP headers/first heartbeat, các surface đánh dấu dirty khi nhận invalidation trong lúc GET đang pending; sau initial GET refetch nếu dirty, nếu GET trước ready thì catch-up khi ready. Reconnect chỉ GET current bell/count/Chat owner view, không replay popup offline. Bỏ response cũ theo viewerEpoch và abort khi logout. notification.created/unread-count là invalidation/hint, không tự cộng count và không tin payload cũ hơn response mới. Với grouped upvote dùng unread-count invalidation kể cả không có row mới; không tự tạo event type mới.

```mermaid
classDiagram
    direction TB
    namespace SharedClient {
      class SseProvider {
        -controller AbortController
        -viewerEpoch number
        -ready boolean
        -attempt number
        +connect(session) Promise~void~
        +readStream(signal) Promise~void~
        +stop() void
      }
      class SseParser {
        -buffer string
        -maxFrameBytes number
        +parseSseChunk(chunk) EventFrameList
        +validate(frame) SafeEvent
      }
      class SseBus {
        +on(name,handler) Unsubscribe
        +emit(name,data) void
      }
      class NotificationInvalidation {
        -dirty boolean
        -pending boolean
        +onEvent(data) void
        +catchUp(epoch) Promise~void~
      }
      class NotificationApi {
        +getCurrent() Promise~NotificationSnapshot~
      }
    }
    SseProvider --> SseParser
    SseProvider --> SseBus
    NotificationInvalidation --> SseBus
    NotificationInvalidation --> NotificationApi
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

## 4. Thiết kế server, lớp thực thể và owner

Chỉ vẽ entity và methods tham gia luồng. Các domain methods mới phải được viết; source hiện có fields/constructors/association helpers, không phải use-case implementation.

```mermaid
classDiagram
    direction TB
    namespace Service {
      class NotificationService {
        <<interface>>
        +create(command) DeliveryReceipt
        +eligibility(command) DeliveryDecision
        +onFirstPublicPost(outcome) DeliveryBatch
        +onFirstFollow(outcome) DeliveryReceipt
      }
      class NotificationServiceImpl {
        +create(command) DeliveryReceipt
        +eligibility(command) DeliveryDecision
        +onFirstPublicPost(outcome) DeliveryBatch
        +onFirstFollow(outcome) DeliveryReceipt
      }
    }
    namespace Repository {
      class NotificationRepository {
        +save(entity) Notification
        +existsFirstFollow(actor,recipient) boolean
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
        +Notification(type,read,occurred,updated,link,recipient,actor,post,comment,group,report,warning,ban,appeal,proposal,badge,title)
      }
      class CountedUpvoter {
        +id Long
        +notification Notification
        +upvoter User
        +CountedUpvoter(notification,upvoter)
      }
      class MutedPost {
        +id Long
        +user User
        +post Post
        +MutedPost(user,post)
      }
    }
    namespace Policy {
      class NotificationPolicy {
        +evaluate(command,recipientContext) DeliveryDecision
      }
      class NotificationDeliveryCommand {
        +eventType NotificationEventType
        +occurredAt Instant
        +recipientId long
        +actorId Long nullable
        +context OwnerContext
        +transitionKey String
      }
      class UserQueryService {
        +deliveryContext(uid) RecipientContext
      }
      class ContentAccessService {
        +canReceive(context,uid) boolean
      }
      class MuteService {
        +isPostMuted(uid,postId) boolean
      }
      class InteractionQueryService {
        +currentUserFollowers(uid,cursor) FollowerPage
      }
    }
    namespace Aggregation {
      class UpvoteNotificationService {
        +recordLocked(outcome) GroupedReceipt
      }
      class NotificationAggregationRepository {
        +findOpenWindowForUpdate(key,now) Optional~Notification~
      }
      class CountedUpvoterRepository {
        +exists(notificationId,uid) boolean
        +save(entity) CountedUpvoter
        +count(notificationId) long
      }
      class GroupedNotificationMutation {
        +appendDistinct(notification,actor,now) void
      }
    }
    namespace Delivery {
      class NotificationPushDispatcher {
        +afterCommit(receipt) void
      }
      class SseService {
        <<interface>>
        +open(uid) SseEmitter
        +send(uid,message) void
      }
      class StreamController {
        +open(proof,request) SseEmitter
      }
      class StreamSessionAuthorizationAdapter {
        +openAuthorized(proof,request) SseEmitter
        +closeSession(uid,sid) void
        +closeUser(uid) void
        +expire(now) void
      }
      class SseHttpLifecycleBridge {
        +bind(request,emitter) void
      }
      class SseConnectionRegistry {
        +connectionsFor(uid) SseConnectionList
        +close(connection) void
      }
      class OwnerWorkflow {
        +perform(command) OwnerOutcome
      }
    }
    NotificationServiceImpl ..|> NotificationService
    NotificationServiceImpl --> NotificationRepository
    NotificationServiceImpl --> NotificationPolicy
    NotificationServiceImpl --> UserQueryService
    NotificationServiceImpl --> ContentAccessService
    NotificationServiceImpl --> MuteService
    NotificationServiceImpl --> InteractionQueryService
    OwnerWorkflow --> NotificationService
    OwnerWorkflow --> UpvoteNotificationService
    NotificationServiceImpl --> NotificationPushDispatcher
    NotificationPushDispatcher --> SseService
    UpvoteNotificationService --> NotificationAggregationRepository
    UpvoteNotificationService --> CountedUpvoterRepository
    UpvoteNotificationService --> GroupedNotificationMutation
    NotificationAggregationRepository --> Notification
    CountedUpvoterRepository --> CountedUpvoter
    CountedUpvoter "0..*" --> "1" Notification
    StreamController --> StreamSessionAuthorizationAdapter
    StreamSessionAuthorizationAdapter --> SseService
    StreamSessionAuthorizationAdapter --> SseHttpLifecycleBridge
    StreamSessionAuthorizationAdapter --> SseConnectionRegistry
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP/trigger, DTO, query và reverse mapping

### Trigger/DTO và routing

`NotificationDeliveryCommand{eventType,occurredAt,recipientId,actorId?,context,transitionKey}` là internal immutable DTO, không public POST notifications. Context typed union chứa đúng refs: PostContext(post),CommentContext(comment,parentPost),GroupContext(group),ReportContext(report),DisciplineContext(warning/ban/appeal,appealLink),ProposalContext(proposal),RewardContext(badge/earnedTitle),AccountContext. Receipt `{notificationId?,recipientId,changed,newRow,skipReason?}`; batch stats không lộ PII. UUID/string transitionKey dùng trace/idempotency của owner, **không tự là field Notification hiện có**.

32 event types duy nhất trong NotificationEventType source: PASSWORD_CHANGED,GOOGLE_LINKED,NEW_FOLLOWER,FOLLOWED_USER_NEW_POST,POST_PUBLISHED,POST_REJECTED,POST_HIDDEN,POLL_ENDED,POST_UPVOTED,COMMENT_UPVOTED,NEW_COMMENT,REPLY,MENTION,COMMENT_HIDDEN,REPORT_RESULT,WARNING_ISSUED,BANNED,UNBANNED,BAN_APPEAL_CONCLUDED,POST_APPEAL_CONCLUDED,WARNING_APPEAL_CONCLUDED,GROUP_INVITED,GROUP_JOIN_REQUESTED,GROUP_JOIN_APPROVED,GROUP_MOD_APPOINTED,GROUP_KICKED,GROUP_OWNER_TRANSFERRED,GROUP_CONTENT_REMOVED,BADGE_EARNED,WEEKLY_STAR_EARNED,MOD_PROPOSAL,ADMIN_PROPOSAL.

| Owner | Actual transition, recipient/context, idempotency |
|---|---|
| user | Password changed/Google linked cho chính account. Email6 route độc lập. Bell self causer vướng GAP001, không né bằng actor null. |
| interaction | NEW_FOLLOWER chỉ lần đầu ever actor→recipient. Unfollow/refollow không mới; Topic follow không thông báo. Lock pair và existsFirstFollow backed partial unique(eventType,actor,recipient) WHERE NEW_FOLLOWER proposed, không dùng current Follow.createdAt làm lịch sử. GAP002 quyền bắt đầu follow DEACTIVATED thuộc owner. |
| post/group publication | POST_PUBLISHED cho author và FOLLOWED_USER_NEW_POST cho current User followers ở **lần đầu public**; loại anonymous/private không đủ quyền, edit/restore không lặp. Owner first-public marker/actual transition guard, không Notification copy field. Batch owner IDs/canReceive, không N+1 Notification SQL xuyên module. |
| post/comments | NEW_COMMENT/REPLY/MENTION/upvote/hidden/poll end theo actual publish/vote/end transition; mention mới owner resolve và không spam lại mention cũ. Target author/parent commenter/mentioned IDs theo source, không broadcast mọi participant. Upvote source count lịch sử như sequence. |
| administration/ai workflows | Report result/discipline/appeal/proposal cho affected recipients theo owner; Proposal FK và Warning/Appeal OneToOne unique phải giữ. AI từ chối kèm warning dùng một notice phù hợp chứa cả context, không hai notice cùng warning FK. Không thông báo cập nhật classification admin-only hoặc nonapproved types. |
| group | Invitation/request approval/mod appointed/kicked/owner transfer/content removed theo membership transition, each recipient row riêng; inviter/current role không suy từ Notification FK. |
| statistics | Badge/weekly-star actual award, existing award guard. Không thông báo accepted answer, điểm lớp hoặc digest. |

Notification aggregate rows query index proposed(recipient_user_id,last_updated_at DESC,id DESC); partial first-follow unique; CountedUpvoter unique(notification_id,upvoter_user_id); open-window predicate index recipient,eventType,target,occurredAt. Index/schema deltas qua JPA/Hibernate update theo ARCH, không tự thêm Flyway. **Một workflow retry phải guard actual owner transition/receipt trước khi gọi lại**, không dedup bằng eventType+recipient cho mọi loại vì nhiều lần đổi mật khẩu là sự kiện khác nhau. Legacy owner không có receipt/guard phải bàn giao trước bật producer, không giả transitionKey đã được lưu.

GET `/api/v1/stream` →200 text/event-stream;401 auth,403 account,429 per-user,503 global admission. Open qua adapter+common bridge như sequence. Events theo ARCH: notification.created `{notificationId}`, notification.unread-count `{unreadCount?}` invalidates; notification.chat theo popup flow; chat.message/read/recalled do Chat owner; banner/session owner tương ứng. Payload projections có quyền hiện tại, no raw entity/token/private body. JSON của data không envelope. Client schema cho invalidation chấp nhận chỉ id/count hợp lệ, unknown frame ignore. No durable replay/Last-Event-ID.

Constructor Notification17args thể hiện đầy đủ ở sequence; helper builders typed từng context phải gọi constructor này, không zeroargs new tùy tiện. CountedUpvoter2args với Notification persisted và managed User ref. occurredAt nguồn transition; group fixed window half-open, read mark không cập nhật lastUpdatedAt.

### Baseline kiến trúc và transaction

FR-M07 v1.5 Đã chốt; US-M07 Chờ duyệt; SC-M07 v1.5 **Đang soạn**. ARCH v0.11/ADR001/003 xác định `notification` sở hữu6 bảng: notifications,notification_emails,notification_settings,muted_posts,muted_conversations,counted_upvoters. Follow/Bookmark thuộc interaction, Chat messages/read markers thuộc chat, role proposal thuộc administration, Post/Comment thuộc post. Không SQL/repository xuyên owner hoặc dùng JPA association để thay service quyền. Foreign service signatures ở đây là proposed contracts nếu chưa có implementation.

HTTP dùng `ApiResponse<T>={code:number,message:string,data:T}`, numeric code khớp HTTP; validation `data.errors:[{field,message}]`. JSON success không dùng204; không copy ProblemDetail/businessCode chuỗi từ mẫu cũ. SSE khác HTTP JSON: `event: type`, `data: JSON của data`, không bọc ApiResponse, theo SseMessage source.

Viewer/principal/sid/current account qua User owner. Guest401; BANNED không được chuông/page/mark-read, DEACTIVATED/DELETED không tự có phiên ứng dụng. Mod/Admin chỉ có dữ liệu cá nhân. Điều kiện **tạo cho recipient** khác điều kiện **viewer**: BANNED/DEACTIVATED vẫn được lưu thông báo, DELETED không tạo mới. Causer DEACTIVATED/DELETED thay tên backend, không lấy tên/PII cũ từ snapshot để lộ. Không báo self ở sự kiện thường; bảo mật M01 còn GAP001, không gán actor=null hoặc bypass self tùy tiện.

Required owner writes cùng một workflow transaction proxy/TransactionTemplate, không REQUIRES_NEW nối tiếp hoặc @Async/broker/outbox cho dữ liệu bắt buộc. SSE sau commit, SMTP ngoài write transaction/locks. Khi cần nhiều User/reference lock, caller preplan scalar IDs và khóa tăng dần trước Group/Post/Conversation→notification rows; plan đổi thì abort/replan trước write. Notification service không tự lấy late User write lock sau khi caller đã giữ Post/Conversation. FK refs qua owner, không Notification tự tìm User/Post repo. Các read chỉ dùng projection/mapper, ORM hydrate implicit; constructor chỉ khi tạo entity/DTO mới. Helper JPA có thể initialize association, cần đo SQL thật.

Không event bus, durable SSE replay, Last-Event-ID hay exactly-once. Một stream có Authorization mỗi tab; mở nhiều tab tạo nhiều connection của cùng user là hợp lệ. DB lưu thông báo là nguồn tải lại; Chat badge lấy mốc đọc/tin được thấy từ Chat, không COUNT Notification hay cộng local số tin. Không cron xóa notifications cũ.


## 6. Thực thi, invariant, failure và đánh đổi

1. Workflow xác định outcome thực sự và recipient set từ owner trong transaction; preplan User locks tăng dần trước target rows. Policy kiểm whitelist/current scope/self/deleted/mute, rồi tạo own unread row từng người. Recipient BANNED/DEACTIVATED vẫn được lưu, không có nghĩa stream/viewer được phép.
2. Các writes bắt buộc rollback cùng nghiệp vụ nếu fail, ngoại trừ recipient hợp lệ bị policy skip. Required notification DB write không được chuyển sang afterCommit hay @Async. Nếu follower fanout lớn, benchmark transaction/lock budget; source chưa cho phép chuyển sang outbox để tự giảm atomicity. Chunk query/projection không chunk commit.
3. Target owner serialize mọi upvote call cho cùng target kể cả khi chưa có Notification row để khóa. Append/new window phải atomic cùng vote; exact +5min tạo mới. Counted user rút rồi up lại không thay row, không mở rộng cửa sổ bằng lastUpdatedAt. No autosweep close flag cần lưu.
4. Immutable safe payload và ids được capture khi authorized; afterCommit recheck recipient stream session/current permission trước private delivery. Quyền có thể đổi sau check, không thể thu hồi bytes đã gửi; do đó prefer minimal invalidation cần current HTTP authorization thay full private content. Shared core fanout nhiều connection, queuesbounded/offline no-op, không hứa thứ tự toàn cục giữa producer hoặc exactly-once.
5. SSE adapter sở hữu ephemeral session binding, User owner gọi closeSession/closeUser khi revoke/ban/deactivate, timer expiry đóng đúng connection. Không coi SseService.isOnline là session hợp lệ. Core SseService/bridge/registry hiện có; StreamController/auth adapter là delta phải implement.
6. Trực tiếp same tx đáp ứng required outcome và dễ debug, đổi lại fanout giữ transaction dài hơn. Outbox giảm latency nhưng trái ARCH hiện hành và cần delivery semantics mới. API catchup+minimal SSE tránh leak/replay tables, đổi lại best-effort mất instant update khi disconnect, không mất stored notification. Existing FE parser/provider được nâng cấp thay viết provider thứ hai.
7. Source event table cần dùng làm routing registry exhaustive enum switch, compile/test không default silently accept arbitrary event. Email routing ở luồng email, Chat không bell/email, DELETION_WARNING chỉ email. Không cron xóa Notification và không update row chỉ vì popup gửi thất bại.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant P as SseProvider
    participant X as SseParser
    participant B as SseBus
    participant I as NotificationInvalidation
    participant A as NotificationApi
    participant S as Server
    P->>S: GET /api/v1/stream
    S-->>P:200 stream headers and heartbeat
    P->>P: capture viewer epoch and readiness
    loop Complete frames while connected
    S-->>P: named event and JSON data
    P->>X: parseSseChunk(chunk)
    X->>X: validate(frame)
    X-->>P: SafeEvent
    P->>B: emit(name,data)
    B->>I: onEvent(data)
    I->>A: getCurrent()
    A->>S: GET current notification surfaces
    S-->>A:200 current projections
    A-->>I: NotificationSnapshot
    end
    alt Network closed or transient429503
    P->>P: backoff then reconnect
    else HTTP401 or account forbidden
    P->>P: refresh once or stop
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Authenticated app/tab, fetch Bearer, Accept text/event-stream; không token trong query/log.

2. Headers không ApiResponse, lỗi trước commit còn numeric JSON. Initial readiness phải trigger catch-up để vá GET trước connect.

3. Một abort controller quản lý reader/timer. Không cho stream user trước update state user sau.

4. Server chỉ gửi safeDTO cho current recipient, không entity/lazy proxy/HTML.

5. Incremental UTF8/CRLF/multiple data lines/comments, bounded bytes theo deployment limit.

6. Whitelist event schema; malformed/oversized không cast trusted DTO. Oversized abort/refetch, không giữ buffer vô hạn.

7. Không parse ApiResponse wrapper, không thực thi URL/HTML từ data.

8. Đúng viewerEpoch, handler lỗi không giết mọi subscriber.

9. Coalesce dirty, không tăng count local theo số event vì duplicate/reorder/multi-tab.

10. HTTP GET current own bell/count/Chat query theo surface đang mount, guard epoch.

11. Một Server boundary, typed numeric envelope ngoài stream.

12. Không mở/read notification chỉ vì catch-up.

13. Nếu dirty xuất hiện trong fetch thì refetch một lần nữa, không discard invalidation.

14. 1/2/4s…cap30s, Retry-After lower bound và jitter đề xuất; abortable timer. Reconnect invalidate current data, không popup replay.

15. 401 dùng refreshOnce; fail/403/logout dừng và clear sensitive state; không retry vô hạn với token không hợp lệ.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant W as OwnerWorkflow
    participant N as NotificationServiceImpl
    participant U as UserQueryService
    participant A as ContentAccessService
    participant M as MuteService
    participant P as NotificationPolicy
    participant E as Notification
    participant R as NotificationRepository
    participant D as NotificationPushDispatcher
    participant SSE as SseService
    W->>N: create(command)
    N->>U: deliveryContext(uid)
    N->>A: canReceive(context,uid)
    N->>M: isPostMuted(uid,postId)
    N->>P: evaluate(command,recipientContext)
    break Policy rejects or security self unresolved
    P-->>N: SKIP or BLOCKED_SOURCE_GAP
    N-->>W: DeliveryReceipt no row
    end
    P-->>N: ALLOW
    N->>E: new Notification(type,false,occurred,occurred,link,recipient,actor,post,comment,group,report,warning,ban,appeal,proposal,badge,title)
    N->>R: save(entity)
    N->>R: flush()
    N-->>W: DeliveryReceipt
    W->>D: afterCommit(receipt)
    D->>SSE: send(uid,message)
```

[![Sequence — server-create-sequence](diagrams/server-create-sequence.svg)](diagrams/server-create-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Trusted outcome từ actual owner transition, không public endpoint nhận recipient/event tùy ý. Required transaction chung, transitionKey idempotency do owner bảo đảm.

2. User owner trả current lifecycle, actor presentation và managed references đã preplan, không SQL xuyên module.

3. Private/group/processed content theo event-context grants, không suy quyền chỉ từ FK.

4. Chỉ khi event thuộc NEW_COMMENT/REPLY/POST_UPVOTED/COMMENT_UPVOTED, parentPost do Post owner resolve.

5. Whitelist32, recipient DELETED skip, BANNED/DEACTIVATED vẫn persist, normal self skip, mention bypass mute không bypass private.

6. Ordinary skip không fail owner business. Security GAP001 không silently drop hoặc actor=null, báo branch chưa đủ căn cứ codegen.

7. Không SSE hoặc unread increment, không đổi nội dung owner vì normal no-op.

8. Required nonnull recipient, actual occurredAt, context FK đúng kiểu.

9. 17args constructor source; null chỉ context không tham gia. Không thêm title/body/isUpvoteWindowOpen vào entity.

10. Persist own notification, ORM assigns id; FK context refs là owner-managed, không tự new User/Post.

11. Unique context/required FK failure rollback cả required workflow; không commit content rồi bỏ qua DB Notification bắt buộc.

12. id,recipient,event,immutable safe projection và invalidation plan; không giữ managed entity cho callback.

13. Register khi tx active, invoke sau commit. Rollback không publish; failure hook không đảo HTTP/business commit.

14. Best-effort ready connections mọi thiết bị; offline no-op, admission/serialization/delivery fail chỉ metric an toàn, DB vẫn catch-up được.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as OwnerWorkflow
    participant G as UpvoteNotificationService
    participant R as NotificationAggregationRepository
    participant C as CountedUpvoterRepository
    participant E as CountedUpvoter
    participant M as GroupedNotificationMutation
    participant N as NotificationServiceImpl
    participant D as NotificationPushDispatcher
    W->>G: recordLocked(outcome)
    G->>N: eligibility(command)
    N-->>G: DeliveryDecision
    G->>R: findOpenWindowForUpdate(key,now)
    alt No current window and vote becomes up
    G->>N: create(command)
    N-->>G: DeliveryReceipt
    G->>E: new CountedUpvoter(notification,upvoter)
    G->>C: save(entity)
    else Current window and vote becomes up
    G->>C: exists(notificationId,uid)
    alt Already counted
    G-->>W: unchanged receipt
    else New distinct actor
    G->>E: new CountedUpvoter(notification,upvoter)
    G->>C: save(entity)
    G->>M: appendDistinct(notification,actor,now)
    G->>C: count(notificationId)
    end
    else Withdrawal
    G-->>W: unchanged receipt
    end
    W->>D: afterCommit(receipt)
```

[![Sequence — server-upvote-sequence](diagrams/server-upvote-sequence.svg)](diagrams/server-upvote-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Post/Comment owner đã serialize actual vote mutation theo target trước Notification access. Lock User refs planned trước target, same protocol mọi producer, không late user lock.

2. Mọi actual upvote mới, kể cả đã có window: cùng policy context User/current content/private/mute/self/deleted như create. Không appendCounted hoặc sửa actor/time/read khi hiện không đủ điều kiện.

3. Nếu SKIP/BLOCKED thì return unchanged trước aggregate access. Rút vote không cần policy write vì luôn giữ Notification/Counted cũ.

4. Key recipient+eventType+postId/commentId, separate post/comment. occurredAt<=now<occurredAt+5min, window anchored occurredAt, không updatedAt.

5. First event creates immediately, source policy áp dụng đầy đủ; muted/self/private skip thì không Counted row.

6. Saved notification id/ref trước Counted FK, occurredAt=now, updatedAt=now.

7. Required refs2args, kể cả initial actor phải được counted.

8. Unique(notification,upvoter); unexpected conflict rollback/replan bằng owner protocol.

9. Distinct ever counted in this fixed window, không lấy current voting aggregate làm lịch sử.

10. Withdraw/re-up của counted actor không actor/time/isRead/ordering change.

11. New membership only, not another bell row.

12. FK notification exists, unique pair.

13. Set latest actor, lastUpdatedAt=now,isRead=false. occurredAt giữ nguyên.

14. otherUpvoterCount=count−1, derived not stored; User scrub giữ FK/count history.

15. No remove Counted, no decrement, no read/time/actor changes.

16. For actual grouped mutation send notification.unread-count invalidation; current API refresh resolves ordering/text, no invented new-row event requirement NOTE02.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as StreamController
    participant A as StreamSessionAuthorizationAdapter
    participant S as SseService
    participant B as SseHttpLifecycleBridge
    participant R as SseConnectionRegistry
    C->>A: openAuthorized(proof,request)
    A->>S: open(uid)
    S-->>A: SseEmitter
    A->>R: connectionsFor(uid)
    A->>B: bind(request,emitter)
    A-->>C: SseEmitter
    opt Logout revoke ban deactivate or expiry
    A->>R: close(connection)
    end
```

[![Sequence — server-stream-sequence](diagrams/server-stream-sequence.svg)](diagrams/server-stream-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Verify User-owned current access token+sid+account, no userId query. Capture expiry/sid binding before returning stream.

2. Actual common core creates PREPARING emitter, peruser429/global503, not ready before MVC init.

3. Core open(uid) alone does not authenticate or bind session.

4. Find matching emitter handle, register ephemeral uid/sid/expiry binding; no DB session ownership moved to Notification.

5. Actual bridge public API binds lifecycle before controller returns; MVC activates once. Do not call package-private registry.bind from Notification.

6. Lifecycle cleanup releases ephemeral mapping, no send before MVC ready.

7. User/session integration closes exact sid or all user handles, scheduled expiry uses current time. Do not invent SseService.closeSession existing method.

<!-- sequence-steps:authored:end -->

## 9. Trace exceptions, terminal và tự động hóa

### AUT/RULE liên quan

| ID | Trigger/phạm vi | Contract/kết quả | Nguồn |
|---|---|---|---|
| AUT-M07-001 | Owner cung cấp sự kiện, recipient, nội dung và thời điểm | Với sự kiện whitelist, tạo một thông báo unread riêng cho mỗi người nhận đủ điều kiện; dùng dữ liệu owner, lưu trước đẩy, giữ vô thời hạn. Xét mute bài, quyền Private và trạng thái recipient: BANNED/DEACTIVATED vẫn tạo, DELETED không tạo. Causer trùng recipient không tự báo; riêng hợp đồng causer của bảo mật còn GAP-SC-M07-001, không tự loại mất thông báo bảo mật hoặc đặt ngoại lệ mới. Chat/cảnh báo tự xóa/các loại bị loại không tạo chuông; bài AI tự từ chối kèm cảnh cáo dùng thông báo gộp M09. Xử lý khiếu nại được có link, đề xuất vai trò gắn đúng ID/loại, mời nhóm chỉ link mời theo owner. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, FR-M07-02.10, FR-M07-02.11, FR-M07-02.13, FR-M07-02.14, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, FR-M07-02.30, BR-M07-01, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24, FR-M09-01.19 |
| AUT-M07-002 | Upvote hoặc bỏ upvote trên từng bài/bình luận | Đầu tiên khi không có cửa sổ mở: tạo thông báo ngay, mở [t0, t0+5 phút). Người mới tiếp theo trong cửa sổ cập nhật cùng bản: A mới nhất, N người khác nhau còn lại, unread và lên đầu; không kéo dài cửa sổ. Bỏ upvote giữ thông báo; người đã đếm bỏ rồi upvote lại không đổi/đếm thêm. Mỗi bài/bình luận cửa sổ riêng; tại đúng t0+5 phút mở bản/cửa sổ mới cho lượt tiếp. Không tự khẳng định đẩy lại mọi cập nhật gộp (NOTE02). | FR-M07-02.03, FR-M07-02.04, FR-M07-02.18, FR-M07-02.19, FR-M07-02.20, BR-M07-05 |
| AUT-M07-003 | Thông báo vừa tạo đã được lưu | Đẩy tới mọi thiết bị đang mở ứng dụng của recipient; lỗi thiết bị nào không thử đẩy lại. Bản ghi của người nhận vẫn là nguồn chính khi bấm chuông/mở trang; không nhân bản theo thiết bị hoặc chọn giao thức realtime. Đồng bộ read thời gian thực/biên đồng thời chưa chốt theo NOTE04. | FR-M07-03.01, FR-M07-03.02, FR-M07-03.03, FR-M07-03.04, BR-M07-09, BR-M07-10 |
| AUT-M07-006 | Bài lần đầu hiển thị công khai từ M03/M11 | Thông báo trong ứng dụng cho từng follower tác giả có quyền xem và đủ điều kiện recipient; không email. Không gửi cho bài ẩn danh, follower ngoài quyền Private, bài bị từ chối/sửa/khôi phục; không dùng follow Topic làm subscription bài mới. M07 không tự chạy quét/duyệt hay tạo sự kiện công bố. | FR-M07-02.21, FR-M07-02.22, FR-M07-02.23, FR-M07-02.24, BR-M07-18, BR-M07-23 |
| RULE-M07-001 | Kênh/người nhận/quyền | Chỉ các loại BR01/03, đúng owner và quyền Private; không tự nhận sự kiện của mình, không tạo cho DELETED; giữ tạo cho BANNED/DEACTIVATED nhưng quyền xem độc lập. Không Accepted Answer, nhắc Lớp/Khối, thông báo Topic có bài mới, đổi Topic/Tag bởi Mod/Admin, khiếu nại chỉ ADMIN thấy, digest hay cài đặt theo loại. Nhắc tên vẫn chịu quyền/recipient chung và mốc công khai của M01; bảo mật cần làm rõ causer theo GAP001. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.10, FR-M07-02.11, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, BR-M07-01, BR-M07-03, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24 |
| RULE-M07-002 | Lưu/hiện/đọc/mở | Giữ vô thời hạn, lưu UTC và hiện Asia/Ho_Chi_Minh; chuông 10/trang 20 mỗi lần, cập nhật cuối giảm dần, số unread toàn tập không tính Chat. Chỉ xem của mình, Guest bị từ chối, BANNED không xem. Mở danh sách không đọc; click từng thông báo đọc trước kiểm đích, đã đọc giữ nguyên; mark-all chỉ thông báo mình. Đích xóa/ẩn/mất quyền hiện Nội dung không tồn tại vẫn giữ read/bản ghi; ngoại lệ chủ nội dung chỉ đọc thuộc M03/M04. Causer DEACTIVATED/DELETED hiện nhãn đã chốt, không tự đổi thông báo về unread ngoài gộp upvote. | FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.06, FR-M07-05.07, FR-M07-05.09, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.03, FR-M07-06.04, FR-M07-06.05, FR-M07-06.06, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-14, BR-M07-22, BR-M07-24, BR-M07-27 |
| RULE-M07-003 | Follow và vòng đời | Chỉ User/Topic; phiên bắt buộc, không tự follow mình hoặc bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ; M01 xóa quan hệ khi DELETED, M05 chuyển/bỏ follow khi gộp/xóa Topic. Unfollow không báo; follow lại không lặp sự kiện của cặp; Topic không sinh thông báo. Chưa tự chốt bắt đầu follow DEACTIVATED ngoài nguồn (GAP002). | FR-M07-01.01, FR-M07-01.02, FR-M07-01.03, FR-M07-01.04, FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, FR-M07-01.11, FR-M07-01.12, FR-M07-01.13, BR-M07-15, BR-M07-25, FR-M01-12.08, FR-M05-07.06, FR-M05-08.06 |
| RULE-M07-004 | Mute Chat, popup và chỉ báo | Popup cần thành viên+đang mở ứng dụng+không xem đúng cuộc+không mute riêng+không global mute. Global chặn mọi cuộc không ngoại lệ; bỏ global giữ per mute; mute không đổi số cuộc unread. Rời/kick nhóm chat reset per mute khi vào lại, global vẫn chi phối. Mark-all chuông không đọc Chat. ACT-003 có quyền cá nhân như User, không xem thông báo hay mốc tin của người khác. | FR-M07-07.02, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.01, FR-M07-09.02, FR-M07-09.03, FR-M07-09.04, FR-M07-09.05, FR-M07-09.06, FR-M07-09.07, FR-M07-09.08, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-07.10 |
| RULE-M07-005 | Mute theo bài | Công tắc mọi bài cho người đăng nhập, không đòi từng tương tác/tác giả. Theo cặp người–bài, chặn4 nhóm: bình luận mới/trả lời/upvote bài/upvote bình luận mình trong bài. Nhắc tên và xử lý khác vẫn theo điều kiện quyền/recipient. Bật lại nhận từ thời điểm đó; không ảnh hưởng người khác hay xóa thông báo cũ, không tự thêm replay sự kiện đã mute. | FR-M07-08.01, FR-M07-08.02, FR-M07-08.03, FR-M07-08.04, FR-M07-08.05, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, BR-M07-06, BR-M07-07 |

## 10. Nghiệm thu dự kiến khi code

Chưa chạy runtime; test PostgreSQL thật cho transaction/unique/locks, browser cho focus/epoch/SSE, fake SMTP kiểm số lần thử mà không gửi email thật.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Owner business rollback | No Notification/Counted row/no SSE |
| IMP-02 | Guest forged public create | Không có endpoint create notification tùy ý |
| IMP-03 | Deleted vs banned/deactivated recipient | Deleted skip, hai trạng thái còn lại lưu; viewer permission độc lập |
| IMP-04 | Private inaccessible mention | No disclosure; mention không bypass private |
| IMP-05 | Muted post four types vs mention | Bốn loại bị chặn, mention có thể tạo khi đủ quyền |
| IMP-06 | Upvote at t0,t0+4:59,t0+5:00 | First2cùng window, boundary tạo row mới |
| IMP-07 | Withdraw/re-up same user | Counted/actor/time/read/ordering không đổi |
| IMP-08 | Concurrent first/distinct upvotes | No doublewindow/count; unique pair and real target lock |
| IMP-09 | Unfollow/refollow vs new distinct actor | Same pair notice ever once; Topic không tạo |
| IMP-10 | First publish vs edit/restore | Follower notice chỉ first public current eligible user followers |
| IMP-11 | AI rejection with warning | OneToOne warning không duplicate row |
| IMP-12 | SSE offline/send failure | DB commit giữ, API catch-up, no business retry |
| IMP-13 | Several tabs / session revocation | All ready authorized connections fanout; exact sid close |
| IMP-14 | UTF8 split, CRLF split, malformed/oversize frame | No corrupted event/unbounded buffer, schema guards |
| IMP-15 | Initial fetch/readiness race + reconnect | No lost dirty invalidation; no popup replay |
| IMP-16 | Burst/reordered count hints | API authority, no local drift |
| IMP-17 | Source security self event | Branch explicitly blocked GAP001, không declared implementation complete |

## 11. Quyết định, dependency và source GAP

**GAP-SC-M07-001 còn mở:** M01 yêu cầu thông báo bảo mật cho chính user trong khi noself M07 chưa có ngoại lệ. Phần ordinary create/group/delivery có contract đủ; security bell branch chưa thể gen code đúng nguồn trước chốt. GAP002 chỉ là dependency của Interaction startfollow, không đổi phạm vi Notification. NOTE02 grouped push chọn invalidation/read API, không thêm event mới hoặc hứa newrow popup; NOTE04 chọn catch-up/dedup eventual theo hiện trạng. Source status không đổi. SMTP job/schema xem luồng email riêng. Authentication/session integration là proposed implementation bắt buộc, không source GAP mới vì đã biết owner và contract.

| GAP | Căn cứ | Unknown | Scope | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M07-001 | NOTE-M07-05; FR-M07-02.25/BR-M07-24 với FR-M01-04.05/08.05/09.12 | M01 yêu cầu thông báo cho chính chủ khi bảo mật thay đổi, nhưng chưa định nghĩa causer để áp lọc self. Cần M01/M07 đối chiếu trước triển khai nhánh tạo bảo mật; giữ kênh/email đã chốt, không gán causer tự động hoặc ngoại lệ self mới. Chặn kết luận đầy đủ phần lọc/tạo bảo mật, không chặn các SC cá nhân độc lập | UC-M07-009 / thông báo bảo mật M01 | yes | open | - |

Không tự sửa/duyệt nguồn hoặc cho rằng technical proposal đã đóng GAP. Codegen phải dùng cùng owner contract, các phụ thuộc TV2 là interface bàn giao, chưa xác nhận đã implement.

## 12. QA và snapshot nguồn

Đã render/check 6 Mermaid/SVG và kiểm 4 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Đã audit 42 liên kết, hash nguồn và đối chiếu called methods với class declarations: không phát hiện lỗi. Đây là kiểm định tài liệu, không Java compiler/DB/browser runtime. User review pending. Các quyết định mục11 còn mở, chưa tích hoàn tất.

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
| `source/frontend/src/shared/sse.ts` | 61776e5bd0c0196f33031e094f00e056825faa4e7a8be8854bbba68718083c14 |
| `source/frontend/src/app/App.tsx` | 5b9140bac0f2ce6b2fd252332275c3c66793ac963e6527553e4fc1f5797ed080 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java` | 68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9 |
| `source/backend/src/main/java/vn/ishare/common/dto/sse/SseMessage.java` | 8ef8f82eb04c6c443c52474b3720fe3df937d2a12c975a0c0ec32f9c1169512d |
| `source/backend/src/main/java/vn/ishare/common/web/sse/SseHttpLifecycleBridge.java` | b15fc7a4ea0c0d2a3ecee9ed59dbbe69838a107532eaa1516a9df36c23c5240e |
| `source/backend/src/main/java/vn/ishare/common/web/sse/SseConnectionRegistry.java` | c765d5846a7163e676cee0e49950578507ea8df53fdf14d109a7bc74b3e27215 |
| `source/backend/src/main/java/vn/ishare/common/config/properties/SseProperties.java` | bac43ceb3966fd251adef33e8e8518579bc15ec7933d9dc674f2e151b446b738 |
| `source/backend/src/main/java/vn/ishare/notification/enums/NotificationEventType.java` | 014af8a5723f848a34f86ecf1ebed1910b6afca9c8c606962bcc242179309351 |
