# Cảnh báo và xóa dữ liệu tài khoản hết hạn vô hiệu hóa — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:account-lifecycle-job revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

AUT-M01-003 xếp email cảnh báo trước hạn 24 giờ; AUT-M01-002 tại đủ 14 × 24 giờ chuyển DELETED vĩnh viễn và xóa dữ liệu cá nhân. Trigger là scheduler mỗi phút theo ARCH, không có client/page/HTTP actor. Mỗi account/cycle là một đơn vị transaction; giữ username, role và tombstone, giữ nội dung/nhật ký theo nguồn. Không tạo endpoint xóa trực tiếp hoặc đợi job chạy mới từ chối kích hoạt lại quá hạn.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [DB-M01.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [user.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [design.md](../login-and-access/design.md)
- [design.md](../logout/design.md)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| Scheduler tick/candidateids | trigger/out | AccountLifecycleJob.tick(now); UserRepository ownerquerycandidate |
| Warning due window | command | AccountLifecycleWorkflow.warn(userId,cycle,now):JobOutcome → EmailQueueService, no APP notification |
| Deletion deadline | command | AccountLifecycleWorkflow.purge(userId,cycle,now):JobOutcome; Ownererasurecrossmodules+Usertombstone |


## 3. Thiết kế client và UI trace

Client N/A: trigger là scheduler nội bộ, không có actor người dùng hoặc HTTP page. Không dựng client class/sequence giả cho job.

## 4. Thiết kế server, dữ liệu và query

user.job.AccountLifecycleJob gọi owner UserLifecycleService để lấy scalar candidates. Mỗi warning/purge chạy một work flow transaction riêng qua bean proxy; không khóa toàn bộ batch trong một transaction. Chọn keyset theo userId, limit100 đề xuất, Clock UTC và tick một phút theo ARCH. Scan chỉ chọn ứng viên; transaction xử lý phải khóa user và kiểm lại state/cycle/deadline.

source user chỉ có deactivatedAt, chưa có deactivation_ends_at như một số ví dụ ARCH cũ. Deadline được tính deactivatedAt + Duration.ofDays(14). Warning due khi deadline-24h ≤ now < deadline và chưa enqueue cho cycle hiện tại. purge due khi now ≥ deadline. Đề xuất migration deletionWarningQueuedFor:Instant? trên user, bằng deactivatedAt của cycle đã xếp email; reset marker khi bắt đầu cycle mới hoặc kích hoạt lại. Marker và NotificationEmail được ghi trong cùng transaction. EmailEventType.DELETION_WARNING đã có; NotificationEmail không đòi một notification trong ứng dụng nên giữ đúng yêu cầu chỉ email.

purge giữ user.id/username/role/status DELETED. user owner xóa email/password/googleLink/displayName, PII trong Profile, sessions/consents/magicLinks/reactivationCodes. Interaction owner xóa bookmark, follows người dùng/Topic hai chiều; Post owner đặt Upvote.upvoter=null, giữ row và điểm người nhận. Mapping Upvote.upvoter nullable đã được đối chiếu source. Topic owner bỏ danh tính khỏi feedback nhưng giữ nội dung; comment/message/audit giữ theo username và tên thay thế. Không traverse foreign JPA collections từ user hoặc dùng work flow gọi repository module khác.

Trước khi xóa Profile metadata, stage một UserAssetCleanupPlan bền trong cùng erasure transaction, chứa minimal StoredFile và status; không raw email/password/token. Sau commit mới xóa provider asset. Thành công thì dọn plan, thất bại giữ STORAGE_PENDING để repair. Plan/schema/retention là dependency DR-purge-ASSET, không khẳng định URL hiện tại đã đủ. Group side effect phải qua GroupAccountLifecycleService theo luật FR-M11 đã đối chiếu, còn edge case DR-GROUP bên dưới. Không hard-delete user vì phải giữ username và FK từ nội dung/nhật ký.

### Hợp đồng kế nhiệm đã đối chiếu FR-M11 v1.3

FR-M11-11.01–07 và BR-M11-26 quy định cả tự vô hiệu hóa cũng kích hoạt chuyển owner ngay: ưu tiên Group Mod có modAppointedAt (lần bổ nhiệm gần nhất) sớm nhất; nếu không có Group Mod thì Member có joinedAt sớm nhất; owner là thành viên duy nhất thì xóa mềm nhóm. owner cũ được giữ làm Member, không tự trở lại owner khi kích hoạt lại. Hệ thống vẫn thực hiện khi cờ Group tắt hoặc nhóm Bị khóa. source GroupMember có modAppointedAt và joinedAt đã được đối chiếu.

Group owner khóa các Group theo id tăng dần và recheck owner hiện tại để không chuyển hai lần. Trả SuccessionPlan gồm các groupId/newOwnerId thực sự thay đổi và các nhóm soft-DELETED; work flow gọi NotificationService.ownerTransferred(plan) trong cùng transaction theo FR-M11-11.07. Thông báo chỉ cho owner mới; SSE sau commit. Lúc purge, nếu đã chuyển ở deactivation thì không chuyển/gửi lại; không xóa mọi GroupMember bằng suy luận cleanup PII, vì source yêu cầu giữ owner cũ như Member.

DR-GROUP chỉ còn edge case: nguồn này chưa nói chọn thế nào khi các ứng viên đều mất khả năng làm owner hoặc thâm niên bằng nhau. Đề xuất tie-break id ổn định là lựa chọn kỹ thuật cần review; không tự gán lọc ACTIVE rồi soft-delete một nhóm vẫn có thành viên khi nguồn chỉ cho xóa nhóm một thành viên. Luật thông thường đã có nguồn, không coi toàn bộ kế nhiệm là thiếu yêu cầu.


```mermaid
classDiagram
    direction TB
    namespace Trigger {
      class AccountLifecycleJob {
        +tick(now) BatchResult
      }
      class UserLifecycleQueryService {
        +deletionCandidates(now,cursor,limit) UserIdPage
        +warningCandidates(now,cursor,limit) UserIdPage
      }
    }
    namespace Workflow {
      class AccountLifecycleWorkflow {
        <<interface>>
        +warn(userId,cycle) JobOutcome
        +purge(userId,cycle) JobOutcome
      }
      class AccountLifecycleWorkflowImpl {
        -transactionTemplate TransactionTemplate
        +warn(userId,cycle) JobOutcome
        +purge(userId,cycle) JobOutcome
      }
    }
    namespace UserOwner {
      class UserLifecycleService {
        +lockEligible(userId,cycle) LifecycleSnapshot
        +markWarningQueued(userId,cycle) void
        +eraseOwnedData(userId) void
      }
      class UserRepository {
        +findByIdForUpdate(id) Optional~User~
        +deletionCandidates(now,cursor,limit) UserIdPage
        +warningCandidates(now,cursor,limit) UserIdPage
      }
      class User {
        +id Long
        +username String
        +status AccountStatus
        +deactivatedAt Instant
        +deletionWarningQueuedFor Instant proposed
        +markWarningQueued(cycle) void
        +softDeleteAndErasePII() void
      }
      class UserOwnedDataRepository {
        +eraseAuthAndProfileRows(userId) ErasureCounts
      }
    }
    namespace OwnerServices {
      class EmailQueueService {
        +enqueueDeletionWarning(recipient,cycle,now) void
        +cancelIneligibleWarnings(userId) void
      }
      class InteractionErasureService {
        +eraseFollowsAndBookmarks(userId) ErasureCounts
      }
      class PostErasureService {
        +anonymizeGivenUpvotes(userId) long
      }
      class TopicFeedbackService {
        +anonymizeFeedback(userId) long
      }
      class GroupAccountLifecycleService {
        +finalizeDeletedAccount(userId) SuccessionPlan
      }
      class NotificationService {
        +ownerTransferred(plan,now) List~NotificationReceipt~
      }
      class SessionStreamCloser {
        +closeSessions(userId,oldSids) void
      }
      class UserAssetCleanupService {
        +stage(userId,assets) CleanupPlanRef
        +deleteAfterCommit(plan) CleanupOutcome
      }
    }
    namespace Persistence {
      class NotificationEmailRepository {
        +save(mail) NotificationEmail
      }
      class NotificationEmail {
        +NotificationEmail(type,queuedAt,status,retryCount,appealLink,recipient)
        +attachLifecycleCycle(cycle) void proposed
      }
      class UserAssetCleanupPlanRepository {
        +save(plan) CleanupPlanRef
        +ackAsset(plan,key) void
      }
      class UserAssetCleanupPlan {
        +id Long proposed
        +assets StoredFile[] proposed
        +status CleanupStatus proposed
      }
      class Upvote {
        +upvoter User nullable
        +changeUpvoter(user) void
      }
      class TopicSuggestion {
        +author User nullable
        +post Post currently required
        +anonymizeForRetention() void proposed
      }
    }
    AccountLifecycleJob --> UserLifecycleQueryService
    UserLifecycleQueryService --> UserRepository
    AccountLifecycleJob --> AccountLifecycleWorkflow
    AccountLifecycleWorkflowImpl ..|> AccountLifecycleWorkflow
    AccountLifecycleWorkflowImpl --> UserLifecycleService
    UserLifecycleService --> UserRepository
    UserRepository --> User
    UserLifecycleService --> UserOwnedDataRepository
    AccountLifecycleWorkflowImpl --> EmailQueueService
    EmailQueueService --> NotificationEmailRepository
    NotificationEmailRepository --> NotificationEmail
    AccountLifecycleWorkflowImpl --> InteractionErasureService
    AccountLifecycleWorkflowImpl --> PostErasureService
    PostErasureService --> Upvote
    AccountLifecycleWorkflowImpl --> TopicFeedbackService
    TopicFeedbackService --> TopicSuggestion
    AccountLifecycleWorkflowImpl --> GroupAccountLifecycleService
    AccountLifecycleWorkflowImpl --> NotificationService
    AccountLifecycleWorkflowImpl --> SessionStreamCloser
    AccountLifecycleWorkflowImpl --> UserAssetCleanupService
    UserAssetCleanupService --> UserAssetCleanupPlanRepository
    UserAssetCleanupPlanRepository --> UserAssetCleanupPlan
    namespace OwnerQueries {
      class InteractionErasureRepository {
        +eraseOwnedRelations(userId) ErasureCounts
      }
      class UpvoteRepository {
        +clearUpvoter(userId) long
      }
      class TopicSuggestionRepository {
        +detachIdentityForRetention(userId) long proposed
      }
    }
    InteractionErasureService --> InteractionErasureRepository
    PostErasureService --> UpvoteRepository
    TopicFeedbackService --> TopicSuggestionRepository
```

[![Class diagram chi tiết](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| owner / operation typed | Query hoặc effect cụ thể |
|---|---|
| UserLifecycleQueryService.warningCandidates/deletionCandidates(now,cursor,limit):UserIdPage | UserRepository thuộc user, scalar(keyset id,cycle); sorting idASC, limit100 là tuning đề xuất |
| AccountLifecycleWorkflow/Impl.warn/purge(userId:long,cycle:Instant):JobOutcome | Coordinator dùng TransactionTemplate một account/tx; callback join owner MANDATORY, now kiểm lại sau Userlock |
| UserLifecycleService.lockEligible(userId,cycle):LifecycleSnapshot | SELECTUserFORUPDATE, current state/cycle/window, tránh stale scan; user marker proposed |
| EmailQueueService.enqueueDeletionWarning(recipient,cycle,now):void | new NotificationEmail(DELETION_WARNING,now,PENDING,0,null,recipient), attachcycle metadata proposed rồi save; no APP notice |
| InteractionErasureService.eraseFollowsAndBookmarks(userId):ErasureCounts | BookmarkRepository.deleteByUserId; FollowRepository.deleteByFollowerIdOrFollowedUserId, includesTopicfollow qua follower |
| PostErasureService.anonymizeGivenUpvotes(userId):long | UpvoteRepository.clearUpvoter(userId), nullable FK source; giữ points/row/target |
| TopicFeedbackService.anonymizeFeedback(userId):long | owner TopicSuggestionRepository; tách author/post identity links theo migration dưới đây, giữ feedback graph |
| UserLifecycleService.eraseOwnedData(userId):void | Owneddelete LoginSession/PolicyConsent/MagicLink/ReactivationCode/Profile; source FK/hydration phải kiểm, noharddeleteUser |
| UserAssetCleanupService.stage / deleteAfterCommit | stage durable plan trongpurgetx trước Profile delete; provider delete/ack ngoài tx, đúng publicId+resourceType |

**schema delta bắt buộc, chưa có source implementation:** user.deletionWarningQueuedFor:Instant?; NotificationEmail.lifecycleCycle:Instant? choDELETION_WARNING; UserAssetCleanupPlan với owner userId/id, minimalassets, status và ack per a sse t. Marker+email cùng tx, cycle metadata để worker kiểm currentDEACTIVATED/samecycle trước I/O. Nếu đã qua deadline hoặc reactivate/cycle đổi thì STOPPED, không SMTP. SmtpMailGateway source sends once, retry thuộc worker M07 ch ứ không a da pter; warning worker có cửa sổ saurecheck-trước s end, mail đã h and off không thu hồi được. Không giữ user lock qua SMTP để hứa a to mic DB/mail.

**DR-feedback-LINK — phụ thuộc mapping phát hiện khi review:** TopicSuggestionFeedback có FK tới TopicSuggestion; TopicSuggestion.author nullable nhưng postFK currently mandatory và post có author. Chỉ null author vẫn giữ đường identity qua post. Phương án đề xuất: nới TopicSuggestion.post nullable cho bản retained-anonymous, bổ sung anonymizeForRetention() null cả author/post nhưng giữ suggest ed/chosen/feedbackrows và pay load đánh giá cần thiết không user/post id. Constructornew suggestion vẫn đòi Post lúc tạo; retentiondomainmethod/DBnullablemigration riêng. Phương án khác là anonymous feedback snapshot độc lập, tốn thêm co py/schema nhưng có thể giữ suggestion source cho audit. Cần review chốt phương án trước nghiệm thu privacy; không âmthầm sửa mapping/FR trong lượt tài liệu. Moderation/AIaudit đã có yêu cầu giữ liên kết user qua username không bị lẫn sang dataset feedback anonymous.

Minimal cleanup StoredFile có url/publicId/resourceType/bytes/contentType, originalName phải được xóa/chuẩn hóa thành nhãn phi PII khi stage vì FR đòi xóa PII. Không giữ URL Profile làm đủ metadata. Stagefail rollback trước giải phóng email; provider delete fail sau commit trả STO RA GE_PENDING, giữ r ep ai r trace và retention policy DR-purge-ASSET. Không claim full physicaler as ure khiassetpending, crashrecoveryplan phải đọc lại bền sau restart.

user.softDeleteAndErasePII() chưa có trong source; không reset username hoặc hard delete user, không delete bài/comment/message/audit, không trừ r ec eiver points. BulkownerSQL phải flush/cl ea r hợp lý tránh m an ag ed graph stale, không cl ea r user đang được mut at e mà không reload. Query batch bounded không bảo đảm một account follow volume lớn sẽ nh anh: requiredatomicpurge có thể giữ khóa lâu, cần đo SQL/indices/timeout; chunkingpartialerase đổi a to mic it y nên không tự chọn. Duewindow đúng336h/24h từ Clock; d own time quá deadline bỏ warning và purge, không đổi FR thành cron be st-effort.

Không client/HTTP/TokenPair chojob. Chính sách polling/retention/r ep ai r còn DR-SCHEDULER/DR-purge-ASSET; schema đề xuất không chứng minh65bản ghi ện có tự đủ. Groupnormalbehavior đã chốt, eligibility/tieedge vẫn DR-GROUP. Các write của interaction/post/topic/group/notification qua owner service trong cùng tx, không user tra verse for eigncoll ec ti on để xóa.

## 5. HTTP, DTO và guard

Không HTTP public/FE. Internal contracts:

```typescript
type LifecycleCycle = {userId:number;deactivatedAt:string}
type JobOutcome = 'SKIPPED'|'WARNING_QUEUED'|'PURGED'|'COMMITTED_STORAGE_PENDING'
type BatchResult = {scanned:number;warningQueued:number;purged:number;skipped:number;failed:number;storagePending:number}
```

WarningQueue(userId,cycle) không TokenPair/response cho actor; SMTPproviderworkerM07 sở hữu retry/sending. Failed owner transaction được job ghi nhận fail ed và retry ở tick kế tiếp saurecheck, không consume ngân sách retry SMTP của M07. Không tự thêm cleanup deadline/TTLchoaudit/providerlogs chưa FR chốt.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. tick với Clock UTC, ưu tiên deletionCandidates trước warningCandidates để không gửi cảnh báo sai cho account đã đến hạn. Phân trang keyset bounded; mỗi transaction xử lý một account và kiểm lại state/cycle dưới user lock.
2. Warning: chỉ DEACTIVATED đúng cycle, đang trong cửa sổ 24 giờ và chưa marker. Ghi marker cùng EmailQueueService.enqueueDeletionWarning trong một transaction. Queue insert lỗi thì rollback marker; SMTP do worker M07 gửi sau commit. Không APP notification/SSE. worker phải kiểm account vẫn DEACTIVATED cùng cycle trước khi gửi; mail đã gửi không thể thu hồi.
3. purge: khóa user, kiểm cycle/deadline; stage đủ asset metadata bền trước khi xóa Profile. Gọi các service owner interaction/post/topic/group để xóa hoặc bỏ danh tính theo đúng luật. user owner xóa PII/own ed records và set DELETED, giữ username/role/tombstone.
4. Bất kỳ required write lỗi đều rollback tất cả, không partial-DELETED hoặc giải phóng email trước khi cleanup bắt buộc thành công. tick sau recheck rồi thử lại; không trừ ngân sách retry SMTP của M07 cho lỗi transaction ở job.
5. Sau commit đóng phiên/stream còn sót và xóa external asset từ durable plan. provider failure không rollback tombstone; báo COMMITTED_STORAGE_PENDING và giữ repair trace. Chưa gọi full physical erasure hoàn tất khi còn asset PENDING. Không bulk ghi đè các cờ ẩn/kiểm duyệt của bài.
6. Service reactivate tự từ chối khi now>=deadline, không chờ cron. Trạng thái DB do job cập nhật có thể trễ theo tick/runtime/downtime; đây là giới hạn triển khai, không đổi mốc nghiệp vụ. Cảnh báo được xếp khi vào due window rồi worker gửi; không hứa email đến chính xác một giây. Nếu downtime đã qua deadline thì bỏ warning “còn24h”, ưu tiên purge và ghi nhận missed-schedule metric.

## 7. Sequence client

Client N/A theo trigger hệ thống đã mô tả ở §1.

## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant J as AccountLifecycleJob
    participant Q as UserLifecycleQueryService
    participant R as UserRepository
    participant W as AccountLifecycleWorkflowImpl
    participant T as TransactionTemplate
    participant A as UserLifecycleService
    participant U as User
    participant E as EmailQueueService
    participant M as NotificationEmail
    participant ER as NotificationEmailRepository
    J->>Q: warningCandidates(now,cursor,100)
    Q->>R: warningCandidates(now,cursor,limit)
    R-->>Q: UserIdPage with cycle
    Q-->>J: candidates
    loop Each candidate
    J->>W: warn(userId,cycle)
    W->>T: execute warning callback
    T->>A: lockEligible(userId,cycle)
    A->>R: findByIdForUpdate(userId)
    R-->>A: current managed User
    A-->>T: LifecycleSnapshot or skip
    opt Eligible warning not queued
    T->>A: markWarningQueued(userId,cycle)
    A->>U: markWarningQueued(cycle)
    T->>E: enqueueDeletionWarning(recipientRef,cycle,now)
    E->>M: new NotificationEmail(DELETION_WARNING,now,PENDING,0,null,recipient)
    E->>M: attachLifecycleCycle(cycle)
    E->>ER: save(mail)
    end
    T-->>W: committed WARNING_QUEUED or SKIPPED
    W-->>J: JobOutcome
    end
```

[![Sequence chi tiết](diagrams/warning-server-sequence.svg)](diagrams/warning-server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Job mỗi phút theo ARCH, scan keyset bounded, không giữ transaction toàn batch;100 là tuning đề xuất.

2. predicate DEACTIVATED và deadline-24h<=now<deadline, marker khác cycle; scan chỉ là ứng viên.

3. scalar userId/deactivatedAt và next Cur so r, không chuyển managed user giữa transaction.

4. Deadline quá hạn không enqueue cảnh báo còn24h, ưu tiên purge tick này.

5. Gọi coordinator qua service, không job tự đọc repo của notification.

6. transaction riêng cho một account/cycle, không SMTP trong callback.

7. user owner lấy rowlock trước đọc thời điểm cuối cùng.

8. recheck status/cycle/deadline sau chờ khóa, serialize reactivate/purge.

9. Clock.instant sau lock; ACTIVE/cycle mới/đã mark er/đã deadline phải SKIPPED.

10. snapshot nội bộ gồm recipientRef,cycle,now/deadline; reference chỉ attach FK cùng tx.

11. Field mới đề xuất bằng deactivatedAt của cycle; không reset marker theo tick hoặc làm biến thời gian deactivate.

12. user owner gọi do main method trên managed user: marker bằng cycle hiện hành. Workflow không trực tiếp sửa entity thuộc owner khác.

13. notification owner join cùng tx, không APP notification vì account không đăng nhập được.

14. Constructor6tham số đúng source; raw email không copy sang job log.

15. metadata cycle mới đề xuất để worker không gửi email của chu kỳ cũ; source hiện chưa có field này.

16. QueueINSERT bắt buộc, lỗi rollback cả user marker để tick sau thử lại đúng.

17. commit marker+mail cùng nhau, không trả queued nếu flush/commit fail.

18. worker M07 gửi sau commit, retry ngân sách SMTP riêng; job DB failure không tiêu retry SMTP.

<!-- sequence-steps:authored:end -->


```mermaid
sequenceDiagram
    autonumber
    participant J as AccountLifecycleJob
    participant Q as UserLifecycleQueryService
    participant R as UserRepository
    participant W as AccountLifecycleWorkflowImpl
    participant T as TransactionTemplate
    participant A as UserLifecycleService
    participant U as User
    participant UR as UserOwnedDataRepository
    participant AS as UserAssetCleanupService
    participant AR as UserAssetCleanupPlanRepository
    participant I as InteractionErasureService
    participant P as PostErasureService
    participant F as TopicFeedbackService
    participant G as GroupAccountLifecycleService
    participant N as NotificationService
    participant E as EmailQueueService
    participant SC as SessionStreamCloser
    participant IR as InteractionErasureRepository
    participant PR as UpvoteRepository
    participant FR as TopicSuggestionRepository
    J->>Q: deletionCandidates(now,cursor,100)
    Q->>R: deletionCandidates(now,cursor,limit)
    R-->>Q: UserIdPage
    Q-->>J: deletion cycles
    loop Each due candidate
    J->>W: purge(userId,cycle)
    W->>T: execute purge callback
    T->>A: lockEligible(userId,cycle)
    A->>R: findByIdForUpdate(userId)
    R-->>A: current managed User
    A-->>T: LifecycleSnapshot or skip
    opt Still eligible due account
    T->>AS: stage(userId,ownedAssets)
    AS->>AR: save(cleanupPlan)
    AR-->>AS: CleanupPlanRef
    AS-->>T: CleanupPlanRef
    T->>I: eraseFollowsAndBookmarks(userId)
    I->>IR: eraseOwnedRelations(userId)
    IR-->>I: ErasureCounts
    I-->>T: ErasureCounts
    T->>P: anonymizeGivenUpvotes(userId)
    P->>PR: clearUpvoter(userId)
    PR-->>P: affected rows
    P-->>T: affected count
    T->>F: anonymizeFeedback(userId)
    F->>FR: detachIdentityForRetention(userId)
    FR-->>F: affected rows
    F-->>T: affected count
    T->>G: finalizeDeletedAccount(userId)
    G-->>T: actual SuccessionPlan
    T->>N: ownerTransferred(plan,now)
    T->>E: cancelIneligibleWarnings(userId)
    T->>A: eraseOwnedData(userId)
    A->>UR: eraseAuthAndProfileRows(userId)
    UR-->>A: ErasureCounts
    A->>U: softDeleteAndErasePII()
    A-->>T: scalar erasure receipt
    end
    alt Required write or commit fails
    T-->>W: rollback all, retry next tick after recheck
    else Commit succeeds
    T-->>W: committed result with oldSids and plan
    W->>SC: closeSessions(userId,oldSids)
    W->>AS: deleteAfterCommit(plan)
    AS-->>W: DONE or STORAGE_PENDING
    W-->>J: PURGED or COMMITTED_STORAGE_PENDING
    end
    end
```

[![Sequence chi tiết](diagrams/purge-server-sequence.svg)](diagrams/purge-server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Ưu tiên ứng viên due trước warning, keyset bounded, không thêm HTTP xóa trực tiếp.

2. DEACTIVATED và deactivatedAt<=now-336h, trả scalar id/cycle, chưa quyết định purge cuối cùng.

3. Không hydrate cả user graph/foreign collections để tìm ứng viên.

4. Mỗi user/cycle xử lý transaction độc lập, không atomic cả batch.

5. Không tin trạng thái scan cũ; work flow phối hợp owner service trực tiếp.

6. Mở transaction ghi chung user và các owner required cleanup.

7. user owner serialize với reactivate/warning/deactivate bằng user lock.

8. Đọc lại status/cycle và Clock sau lock, không dùng now scan trước chờ.

9. Chỉ DEACTIVATED samecycle và now>=deadline; DELETED/ACTIVE skip, không xóa account đã reactivate.

10. snapshot có asset metadata, sid scalar, recipient ref trong callback; không publicize PII.

11. Phải stage bền minimal StoredFile trước khi xóa Profile metadata; URL đơn lẻ chưa đủ.

12. insert cleanup plan cùng tx; publicId/resourceType và ownership, không raw email/password/original filename cần xóa.

13. Planid scalar để effect ngoài tx/restart repair, schema mới ch ứ chưa có source.

14. Không gọi Cloudinary trong callback, plan rỗng hợp lệ nếu không own ed asset.

15. Interaction owner delete bookmark:userId và follow:followerId=userId OR followedUserId=userId, gồm Topic follow.

16. Interaction owner thực hiện delete bookmarks theo userId và follows theo followerId hoặc followedUserId, bao gồm follow Topic; không SQL xuyên owner.

17. Trả số row đã xóa, cùng transaction purge; không đổi điểm hoặc xóa nội dung post.

18. Không sửa điểm người nhận hoặc foreignUser row từ interaction, no user graph cascade.

19. Post owner update upvotes SET upvoter_id=null WHERE upvoter_id=userId; giữ row/target/time/receiverpoints.

20. Post owner conditional update upvotes SET upvoter_id=null WHERE upvoter_id=userId, giữ target và thời điểm.

21. Không delete Upvote hay chạy nghiệp vụ đảo điểm, dùng nullable FK đã có trong source.

22. source nullable upvoter cho phép; không delete hoặc phát event đảo điểm.

23. Topic owner giữ feedback/chosen/suggested topics, tách author và đường post→author theo schema proposal ở§4.

24. Topic owner query/mutation theo phương án migration: tách author và post identity link, giữ feedback/chosen/suggested topics.

25. Query này chỉ có thể triển khai đầy đủ sau sửa mapping nullable post hoặc chốt snapshot độc lập; dependency được ghi rõ, không giả source hiện tại đã đủ.

26. Mapping hiện tại postFK bắt buộc cần thay đổi mới bảo đảm không liên kết identity; không claim author null đã đủ.

27. recheck owner groups, bình thường đã chuyển ở deactivate thì plan rỗng; không chuyển lại hoặc mất old Member.

28. fallback nếu còn own ed group dùng FR-M11-11, edgeeligibility/tie vẫn DR-GROUP.

29. Chỉ actual successor nhận notice, cùng tx; không báo lại transfer đã hoàn tất ở deactivation.

30. notification owner STOPPED queue warning stale, không xóa log khác hoặc gửi warning sau deadline.

31. user owner xóa sessions/consents/magic links/reactivationcodes/Profile PII; không repository xuyên module.

32. Owned SQL/managed deletion đảm bảo FK và persistence-context coherence, snapshot sid trước delete.

33. Giữ user tombstone để post/comment/message/audit FK vẫn có row; không cascade delete user.

34. Set DELETED irreversible, null email/password/googleLink/displayName, giữ username/role/id, giữ deadline/cycle cho trace theo retention chưa chốt.

35. Không trả raw PII đã xóa trong log/BatchResult; username giữ cho audit theoFR.

36. Không partial DELETED/email fr ee; plan cũng rollback, không provider/SSE trước commit.

37. DELETED/email fr ee/required erasure đã commit, chưa có nghĩa asset physical deletion đã xong.

38. Effect sau commit sid snapshot; không kết luận core user-onlySSE đã có session awa read apter.

39. Dùng FileStorage.delete full metadata ngoài DB tx, mỗi a sse tac k riêng, idempotent notfound.

40. Providerfail giữ p lan repair, không đổi DELETED về DEACTIVATED hoặc hứa full erasure.

41. BatchResult scalar count không PII, runtimepolling/downtime có thể trễ nhưng reactivate tự chặn deadline.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **2 automation AUT, không áp dụng nhánh SC E/terminal của hành trình UI**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

| AUT | Trigger/guard | owner calls / writes | Kết quả và invariant |
|---|---|---|---|
| AUT-M01-003 | deadline-24h&lt;=now&lt;deadline, DEACTIVATED, chưa marker samecycle | Usermarker+NotificationEmail DELETION_WARNING cùng tx; SMTPM07sau | Một email queued/cycle, no APP notification; sourceFR12.05/BR32 |
| AUT-M01-002 | now&gt;=deactivatedAt+14×24h, vẫn DEACTIVATED cùng cycle | Workflow Account→ownererase services→Usertombstone→assetcleanup | DELETEDirreversible; email fr ee,username/rolekept; giữ điểm/audit/comment/message,sourceFR12.01–11/BR47 |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | Warningtwojobsconcurrent và queue insert fail | Một queued/cycle, marker rollback nếu mail row fail |
| IMP-02 | reactivate/purge tranh khóa ở deadline | RecheckUsernow, không delete ACTIVE khi correct reactivate commit trước hạn |
| IMP-03 | Cycledeactivate/reactivate/deactivate | Warning cũ không chặn cảnh báo chu kỳ mới, old queue không gửi Nhầm |
| IMP-04 | Ownerinteraction/topic/post write fail | rollback tất cả required writes, không partial DELETED |
| IMP-05 | Upvotegiveranonymization | Nullableupvoter, row+receiverpointskept |
| IMP-06 | Retention/audit identity and username | Không hard delete user, username 永久reserv ed, role giữ, email fr ee |
| IMP-07 | Providerassetdeletefail/restart | Durablependingplan, không lost metadata after Profile delete |
| IMP-08 | Downtimeexceedsdeadline/1min scan | Không false24hwarning, reactivate vẫn reject đúng mốc dù job ch ậm |
| IMP-09 | Group ownership đã chuyển ở deactivation | purge idempotent, không chuyển lại hoặc gửi thêm notification nếu plan rỗng |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | samecycle duplicate warning workers | Userlock+marker+queue atomic, đúng1queue/cycle, metadataworkerrecheck |
| R2-02 | Warning and SMTP race | SourceSmtp sends once, worker retry; đã h and off không thu hồi; không warn quá deadline |
| R2-03 | purge and reactivate lock | Clocksaulock/samecycle, ACTIVEskip, deadlineexactrejectreactivate |
| R2-04 | Follow/bookmark/points erasure | DELETE2directionsfollow+topic+bookmarks, NULLupvoter giữ r ec eiver points |
| R2-05 | feedback identity path | Không claim author null đủ; nullable post hoặc snapshot migration chờ review |
| R2-06 | Required owner failure | rollback tất cả user/email fr ee/plan/relationships, provider chưa c all |
| R2-07 | Asset restart repair | P lan bền phi PII, deleteAfterCommit, PENDING không tombstone rollback |
| R2-08 | Tombstone and audit | Giữ username/role/id/audit/comments/messages, noPII trongBatchResult |

## 11. Quyết định, dependency và đánh đổi

DR-feedback-LINK: mapping TopicSuggestion.post hiện bắt buộc khi ến đường liên kết danh tính vẫn tồn tại dù author null. Phương án nullable post cho bản retained-anonymous hoặc anonymous snapshot độc lập cần được review trước nghiệm thu erasure. Chi tiết/migration tại §4; không tự thay FR hay schema trong lượt này.

DR-LIFECYCLE-schema: warning cycle marker và durable asset cleanup plan là migration cần triển khai, không query deadline column không tồn tại.

DR-GROUP chỉ còn edge case eligibility/tie; normal succession và thông báo owner mới đã có FR-M11. purge không chuyển/gửi lại khi deactivation đã xử lý.

DR-purge-ASSET: cần review retention và repair khi provider lỗi; đề xuất plan bền không chứa raw auth PII. DR-SCHEDULER: FR chốt mốc14 ngày/24h, còn polling một phút/downtime không bảo đảm DB status đổi đúng giây; reactivate phải kiểm deadline trực tiếp.

Chọn một account một transaction giảm thời gian giữ khóa; không cần atomic cả batch. Không tự đặt retention audit/provider log hoặc ngân sách retry SMTP mới.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java` | 168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8 |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java` | 90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58 |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java` | b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c |
| `source/backend/src/main/java/vn/ishare/post/entity/Upvote.java` | d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 1class +2sequence, 3SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 28tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 9ca IMP và8ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 1class/2sequence; số message theo từng sequence là 18, 41. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
