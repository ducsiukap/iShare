# Xếp hàng, gửi và retry email — phân tích và thiết kế phục vụ code

[Vietnamese Doc] — 07/12/2026. Module code `notification`, Thành viên1. Một design.md cuối cùng và SVG kèm theo, không chương báo cáo. Chưa application code/runtime; user review pending.

## 1. Phạm vi và căn cứ

AUT004/005: enqueue đúng6 loại và quét hàng đợi mỗi60s, gửi lần đầu+3retry tối đa. Client N/A vì workflow/job nền, không tạo trang gửi email hoặc nút retry thủ công ngoài yêu cầu.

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
- [MailGateway.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/MailGateway.java)
- [SmtpMailGateway.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/integration/mail/SmtpMailGateway.java)
- [EmailEventType.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/EmailEventType.java)
- [EmailStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/enums/EmailStatus.java)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)

## 2. Suy dẫn boundary, control và operation

| Control/trigger SC | in/out/sub | Operation/owner/result |
|---|---|---|
| Owner approved event | in/sub | NotificationEmailService.enqueue→own row, no SMTP wait |
| M01 deletion warning24h | in/sub | DeletionLifecycleWorkflow actual marker+enqueue same transaction |
| 60second tick | in/out | claim→SMTP outside tx→fenced completion |

## 3. Thiết kế client và state

Không có client/route nghiệp vụ. Các hành trình đổi mật khẩu/liên kết Google/ban/khiếu nại đã có UI của owner và chỉ nhận committed business outcome, không đợi mail. Email không dùng shared SSE provider. Job/ACT-005 tương tác kỹ thuật thể hiện ở server sequence, không giả SYSTEM là người dùng thao tác form.

Client nghiệp vụ N/A: trigger nền, không tạo trang/HTTP actor giả. Consumer runtime nếu có được dẫn từ luồng delivery.

## 4. Thiết kế server, lớp thực thể và owner

Chỉ vẽ entity và methods tham gia luồng. Các domain methods mới phải được viết; source hiện có fields/constructors/association helpers, không phải use-case implementation.

```mermaid
classDiagram
    direction TB
    namespace Service {
      class NotificationEmailService {
        <<interface>>
        +enqueue(command) EmailQueueReceipt
      }
      class NotificationEmailServiceImpl {
        +enqueue(command) EmailQueueReceipt
      }
    }
    namespace Repository {
      class NotificationEmailRepository {
        +save(entity) NotificationEmail
        +claimDue(now,limit,lease) EmailClaimList
        +complete(id,token,outcome,now) CompletionResult
        +recoverExpired(now) long
      }
    }
    namespace Entities {
      class NotificationEmail {
        +id Long
        +eventType EmailEventType
        +queuedAt Instant
        +status EmailStatus
        +retryCount int
        +appealLink String nullable
        +recipient User
        +NotificationEmail(type,queuedAt,status,retryCount,link,recipient)
        +attemptsStarted int proposed
        +claimToken UUID nullable proposed
        +leaseUntil Instant nullable proposed
        +nextAttemptAt Instant nullable proposed
        +reserveAttempt(token,now,lease) EmailClaim
        +finish(token,outcome,now) CompletionResult
      }
    }
    namespace Job {
      class NotificationEmailJob {
        +tick(now) JobSummary
      }
      class NotificationEmailAttemptService {
        +claim(now,limit) EmailClaimList
        +finish(claim,outcome,now) CompletionResult
      }
      class NotificationEmailDispatcher {
        +dispatch(claim) SendOutcome
      }
      class EmailTemplateRenderer {
        +render(type,context) PlainMail
      }
      class MailGateway {
        <<interface>>
        +send(to,subject,text) void
      }
      class SmtpMailGateway {
        +send(to,subject,text) void
      }
    }
    namespace Owner {
      class OwnerWorkflow {
        +perform(command) OwnerOutcome
      }
      class UserEmailQueryService {
        +deliveryRecipient(uid,type) EmailRecipient
        +emailContext(uid,type,link) EmailContext
      }
      class DeletionLifecycleWorkflow {
        +queueWarning(now) WarningOutcome
      }
    }
    namespace Models {
      class EmailClaim {
        +queueId long
        +claimToken UUID
        +attemptNumber int
        +eventType EmailEventType
        +recipientId long
        +appealLink String nullable
      }
      class SendOutcome {
        +kind SENT_OR_FAILED_OR_UNKNOWN
        +safeCategory String
      }
      class PlainMail {
        +to String
        +subject String
        +text String
      }
    }
    NotificationEmailServiceImpl ..|> NotificationEmailService
    NotificationEmailServiceImpl --> NotificationEmailRepository
    OwnerWorkflow --> NotificationEmailService
    DeletionLifecycleWorkflow --> NotificationEmailService
    NotificationEmailJob --> NotificationEmailAttemptService
    NotificationEmailJob --> NotificationEmailDispatcher
    NotificationEmailAttemptService --> NotificationEmailRepository
    NotificationEmailDispatcher --> UserEmailQueryService
    NotificationEmailDispatcher --> EmailTemplateRenderer
    NotificationEmailDispatcher --> MailGateway
    SmtpMailGateway ..|> MailGateway
    NotificationEmailRepository --> NotificationEmail
    NotificationEmailDispatcher --> EmailClaim
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP/trigger, DTO, query và reverse mapping

### Queue command và channel whitelist

`EmailQueueCommand{eventType:EmailEventType,recipientId:long,occurredAt:Instant,appealLink?:string,transitionKey:string}` từ trusted owner; `EmailQueueReceipt{queueId,queuedAt}`. Không public POST send-email. `queuedAt=Clock.instant()` tại enqueue, occurredAt chỉ contextual nếu template cần; source không lưu occurredAt/body/subject/email snapshot vào NotificationEmail. Nếu template cần dữ liệu không có queue FK phải lấy qua owner hoặc chốt context schema trước, không bịa `queue.payload` tồn tại.

| EmailEventType | Trigger/owner và dữ liệu |
|---|---|
| PASSWORD_CHANGED | User đổi hoặc đặt lại mật khẩu thành công; không gửi password/reset token, thông báo thay đổi bảo mật |
| GOOGLE_LINKED | User liên kết Google đã commit; không phát lại do OAuth callback duplicate |
| DELETION_WARNING | M01 xác định còn24h đến DELETED, đúng một queue row nhờ lifecycle warning marker và enqueue chung tx; email-only, không tạo bell |
| BANNED | Administration ban effect đã áp dụng, kèm appealLink hợp lệ do owner cấp |
| UNBANNED | Ban kết thúc/gỡ thực sự, cùng owner outcome guard |
| BAN_APPEAL_CONCLUDED | Actual ban appeal conclusion, không áp sang post/warning appeals |

Không gửi Chat/cảnh cáo đơn thuần/khiếu nại bài/khiếu nại cảnh cáo/digest. Bell security self GAP001 không tự chặn kênh email đã chốt. Sự kiện có hai channel phải tạo bell/email trong required workflow tương ứng, không email dispatcher tự sinh bell.

### Repository / persistence delta cần duyệt

Source chỉ có status PENDING,SENT,STOPPED và retryCount0..3. Chỉ `PENDING + retryCount=0` **không phân biệt chưa thử với lần đầu đã thất bại**; cũng chưa có claim/recovery metadata. Vì vậy mô hình source chưa đủ cho bounded retries qua restart/concurrent jobs. Đề xuất **DR-NOTIFICATION-EMAIL-ATTEMPTS**: thêm `attemptsStarted:int default0 check0..4`, `claimToken:UUID nullable`, `leaseUntil:Instant nullable`, `nextAttemptAt:Instant nullable` vào own NotificationEmail. Giữ nguyên EmailStatus3giá trị; không invent SENDING/FAILED enum. Constraint live claim token/lease cả hai null hoặc cả hai notnull; nonPENDING không claim; retryCount=max(0,attemptsStarted−1), except pristine attemptsStarted0→0. Partial due index(status,nextAttemptAt,id), conditional token completion. JPA/Hibernate update theo ARCH, không tự tạo Flyway.

| Dispatch thực tế | attemptsStarted sau reserve | retryCount | Nếu lỗi |
|---|---:|---:|---|
| Initial | 1 | 0 | PENDING, tick sau retry |
| Retry1 | 2 | 1 | PENDING, tick sau retry |
| Retry2 | 3 | 2 | PENDING, tick sau retry |
| Retry3 | 4 | 3 | STOPPED |

SENT/STOPPED terminal, không xoá queue/no manual retry/reset budget. Cho tick alignment: enqueue10:00:01, initial10:01, fail→10:02 retry1→10:03 retry2→10:04 retry3, fail cuốiSTOPPED. nextAttemptAt là next scheduled minute boundary sau failure, không exponentialbackoff. Late scheduler không catchup nhiều retry trong một tick.

Reservation short tx với SKIPLOCKED, commit trước send, completion short tx conditional token. LeaseTTL phải lớn hơn worst-case configured SMTP connect+write+read deadlines cộng margin; chỉ claim số có thể dispatch ngay bằng bounded worker capacity. Recheck valid lease/token trước SMTP. Không dùng lease thay provider idempotency: worker bị pause sau check vẫn có thể gửi trễ; fenced DB update không thể thu hồi email. Unknown/crash đã reserve attempt vẫn tiêu budget, không hoàn lại retryCount.

`MailGateway.send(String to,String subject,String text):void` và SmtpMailGateway hiện có, không overload MessageId/idempotencyKey. Gateway không queue/retry, chỉ một provider send; SQL không giữ qua SMTP. Safe metrics(type,status,outcome,attemptNo), không log address/token/body hoặc raw providererror. Error HTTP từ gateway là technicalfailure, job không trả HTTP cho user.

`UserEmailQueryService.deliveryRecipient(uid,type)` lấy current validated address qua owner, không recipient từ client. **DR-NOTIFICATION-EMAIL-LIFECYCLE**: email đã queue nhưng user xóa/anonymize, đổi address hoặc thu hồi yêu cầu xóa trước dispatch chưa có chính sách nguồn rõ; không tự chốt snapshot hay suppress. Template deletion warning về đúng deadline phải dùng M01 current lifecycle context. Pending cases này cần owner quyết định trước codegen branch, không bỏ qua rồi ghi SENT giả.

### Baseline kiến trúc và transaction

FR-M07 v1.5 Đã chốt; US-M07 Chờ duyệt; SC-M07 v1.5 **Đang soạn**. ARCH v0.11/ADR001/003 xác định `notification` sở hữu6 bảng: notifications,notification_emails,notification_settings,muted_posts,muted_conversations,counted_upvoters. Follow/Bookmark thuộc interaction, Chat messages/read markers thuộc chat, role proposal thuộc administration, Post/Comment thuộc post. Không SQL/repository xuyên owner hoặc dùng JPA association để thay service quyền. Foreign service signatures ở đây là proposed contracts nếu chưa có implementation.

HTTP dùng `ApiResponse<T>={code:number,message:string,data:T}`, numeric code khớp HTTP; validation `data.errors:[{field,message}]`. JSON success không dùng204; không copy ProblemDetail/businessCode chuỗi từ mẫu cũ. SSE khác HTTP JSON: `event: type`, `data: JSON của data`, không bọc ApiResponse, theo SseMessage source.

Viewer/principal/sid/current account qua User owner. Guest401; BANNED không được chuông/page/mark-read, DEACTIVATED/DELETED không tự có phiên ứng dụng. Mod/Admin chỉ có dữ liệu cá nhân. Điều kiện **tạo cho recipient** khác điều kiện **viewer**: BANNED/DEACTIVATED vẫn được lưu thông báo, DELETED không tạo mới. Causer DEACTIVATED/DELETED thay tên backend, không lấy tên/PII cũ từ snapshot để lộ. Không báo self ở sự kiện thường; bảo mật M01 còn GAP001, không gán actor=null hoặc bypass self tùy tiện.

Required owner writes cùng một workflow transaction proxy/TransactionTemplate, không REQUIRES_NEW nối tiếp hoặc @Async/broker/outbox cho dữ liệu bắt buộc. SSE sau commit, SMTP ngoài write transaction/locks. Khi cần nhiều User/reference lock, caller preplan scalar IDs và khóa tăng dần trước Group/Post/Conversation→notification rows; plan đổi thì abort/replan trước write. Notification service không tự lấy late User write lock sau khi caller đã giữ Post/Conversation. FK refs qua owner, không Notification tự tìm User/Post repo. Các read chỉ dùng projection/mapper, ORM hydrate implicit; constructor chỉ khi tạo entity/DTO mới. Helper JPA có thể initialize association, cần đo SQL thật.

Không event bus, durable SSE replay, Last-Event-ID hay exactly-once. Một stream có Authorization mỗi tab; mở nhiều tab tạo nhiều connection của cùng user là hợp lệ. DB lưu thông báo là nguồn tải lại; Chat badge lấy mốc đọc/tin được thấy từ Chat, không COUNT Notification hay cộng local số tin. Không cron xóa notifications cũ.


## 6. Thực thi, invariant, failure và đánh đổi

1. Owner actual transition/receipt guard bảo đảm enqueue một lần cùng writes bắt buộc. Deletion warning marker thuộc M01, Notification không tự quét User dueDelete lúc gửi để phát sinh sự kiện lần nữa. Failed transaction không mail, enqueue DB failure rollback owner action theo required contract.
2. Job60s claim bounded own rows, chỉ statesPENDING và due; reservation commit trước network để crash không reset attempt. No @Async/broker/outbox theo ARCH; job worker là owner integration, không fire-and-forget required businesswrite.
3. Sau claim, lấy current recipient và render immutable plaintext, network ngoài tx/locks. Timeout bounded. Không catch-error rồi gọi gateway lần2 trong cùng attempt. Template/data resolution failure cũng consume reserved attempt nếu thuộc technical dispatchfailure; source-lifecycle chưa chốt không tự map thành success hoặc silent suppress.
4. Finish thành công terminalSENT (accepted), fail/unknown attempt1..3 chờ tick tiếp, attempt4STOPPED. Completion DB lỗi sau SMTPsuccess: recovery unknown có thể retry trong budget→duplicate. Không hứa exactly-once. Record safe unknown metric; lastattempt unknown hếtlease stop với unknown diagnostic, chưa kết luận delivery thất bại thật.
5. Crash trước SMTP saureserve có thể mất một opportunity; crash sau SMTP trướccompletion có thể gửi lặp. Đây là giới hạn không có distributed transaction/provideridempotency. Claim metadata cho restartbounded và concurrentworkers, không giải quyết SMTP atomicity. Nguồn “tối đa4lần thử” được hiểu tối đa4reservation/networksend opportunities, không bảo đảm đủ4SMTPcalls khi crash; chốt kỹ thuật ở DR.
6. Phương án chỉ dùng retryCount trong memory đơn giản nhưng reset khi restart và vượtbudget. Phương án giữ rowlock/tx xuyênSMTP tránh một số claimrace nhưng giữ DBlock lâu, SMTPaccept/DBrollback vẫn duplicate, không giải quyết exactlyonce. Metadata+lease tốt hơn cho bounded/recoverable dispatch, đổi lại schema/conditionalquery/deadline cần review. Provider idempotency có thể giảm duplicate nhưng gateway hiện không có, không đưa vào baseline giả.
7. Không gửi mail thật khi tạo/QA tài liệu. Khi implement dùng fake gateway+PostgreSQL+clockcontrolled, test cả restart và lease race, không lấy unitretryloop chứng minh distributed guarantees.

## 7. Sequence client

N/A: không có UI/request người dùng trong trigger nền này.

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant W as OwnerWorkflow
    participant S as NotificationEmailServiceImpl
    participant U as UserEmailQueryService
    participant E as NotificationEmail
    participant R as NotificationEmailRepository
    W->>S: enqueue(command)
    S->>U: emailContext(uid,type,link)
    U-->>S: EmailContext
    S->>E: new NotificationEmail(type,queuedAt,PENDING,0,link,recipient)
    S->>R: save(entity)
    S-->>W: EmailQueueReceipt
```

[![Sequence — server-enqueue-sequence](diagrams/server-enqueue-sequence.svg)](diagrams/server-enqueue-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actual approved event guard trong workflow required transaction. Không HTTP endpoint để tự gửi người khác; thao tác gốc không chờ SMTP.

2. Owner refs/context hợp lệ; type chỉ whitelist6. Deletion warning chỉ owner M01 quyết đúng mốc còn24h và một lần.

3. Managed recipient ref và contextual appealLink an toàn, không lấy recipient email từ untrusted body.

4. Constructor source6args; queuedAt là enqueue time immutable, không là attempt timestamp.

5. Own queue row cùng owner required writes. Proposed attemptsStarted0/claim null/lease null/nextAttemptAt queuedAt được factory/default thiết lập nếu schema được chốt.

6. Commit cùng actual owner transition. Rollback noqueue; duplicate command không duplicate queue nhờ owner guard. Không gọi SMTP/SSE bell trong method này.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as NotificationEmailJob
    participant A as NotificationEmailAttemptService
    participant R as NotificationEmailRepository
    participant E as NotificationEmail
    participant D as NotificationEmailDispatcher
    participant U as UserEmailQueryService
    participant T as EmailTemplateRenderer
    participant M as MailGateway
    J->>A: claim(now,limit)
    A->>R: recoverExpired(now)
    A->>R: claimDue(now,limit,lease)
    R->>E: reserveAttempt(token,now,lease)
    E-->>R: EmailClaim
    R-->>A: EmailClaimList
    A-->>J: committed claims
    loop Each bounded claim
    J->>D: dispatch(claim)
    D->>U: deliveryRecipient(uid,type)
    D->>T: render(type,context)
    T-->>D: PlainMail
    D->>M: send(to,subject,text)
    alt SMTP accepted
    M-->>D: returned normally
    D-->>J: SENT
    else SMTP rejected timeout or transport failure
    M-->>D: BusinessException or unknown delivery
    D-->>J: FAILED or UNKNOWN
    end
    J->>A: finish(claim,outcome,now)
    A->>R: complete(id,token,outcome,now)
    R-->>A: CompletionResult
    A-->>J: safe summary
    end
```

[![Sequence — server-email-job-sequence](diagrams/server-email-job-sequence.svg)](diagrams/server-email-job-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Mỗi60s, nonoverlap trong process; nhiều process vẫn phải DB claim. Transaction ngắn riêng cho reservation, không mở job-wide write tx.

2. Lease hết phải tiêu thụ budget đã reserve, không reset retryCount. UNKNOWN do crash giữ uncertainty, follow source retry budget, last exhausted→STOPPED.

3. WHERE PENDING,nextAttemptAt<=now,no live lease,attemptsStarted<4 ORDER BY nextAttemptAt,id FOR UPDATE SKIP LOCKED, batch bounded.

4. attemptNo=attemptsStarted+1, retryCount=max(0,attemptNo−1), new unique token,leaseUntil; commit trước network. Initial0retry, retries1/2/3.

5. Immutable id/type/recipient/link/token/attempt, không ORM entity lazy qua tx.

6. ORM hydration implicit, managed mutation flush khi reservation commit.

7. Không reserve lượng lớn hơn workers có thể bắt đầu trước lease, không claim cả backlog rồi gửi tuần tự hết lease.

8. Không active write tx và không giữ row/User lock khi network SMTP. Dispatch chỉ khi token còn valid và lease đủ deadline.

9. User owner current email và lifecycle, không Notification tự query User repo. Missing/lifecycle ambiguity theo DR, không đoán address giả.

10. PlaintextUTF8 template whitelist; subject CRLF rejected, links internal approved https base, không log password/reset token/rawemail.

11. Only required safe fields, no embedded user HTML, templates không tự gọi DB.

12. Actual MailGateway3args, SmtpMailGateway gọi provider đúng1lần, không retry ngầm. Timeout hữu hạn từ config.

13. Provider accepted không có nghĩa delivered/read; không promise exactly-once.

14. Không giữ SMTP exception chứa PII trong durable row.

15. Classify safe failure; SMTP timeout có thể đã accept, không khẳng định chưa gửi.

16. Không retry ngay trong dispatch cùng tick.

17. Transaction ngắn mới, exact token fencing; stale worker result không ghi đè claim mới.

18. Success→SENT,clearclaim; failure attemptsStarted<4→PENDING,next eligible tick;4thfailure→STOPPED. queuedAt immutable.

19. Conditional updated row or stale token no-op, error không tự resend network cùng attempt.

20. Metrics count/type/category only, no recipients/tokens/subjects/body.

<!-- sequence-steps:authored:end -->

## 9. Trace exceptions, terminal và tự động hóa

### AUT/RULE liên quan

| ID | Trigger/phạm vi | Contract/kết quả | Nguồn |
|---|---|---|---|
| AUT-M07-004 | Sự kiện đúng whitelist email từ owner | Đưa một email vào hàng đợi, thao tác gốc hoàn tất không chờ gửi. Chỉ mật khẩu đã đổi (đổi/đặt lại), liên kết Google, cảnh báo tự xóa, ban/gỡ ban, kết luận khiếu nại ban. Email ban có link khiếu nại. Cảnh báo tự xóa chỉ email, đúng một email lúc còn 24 giờ trước DELETED do M01 xác định; không thêm chuông cho cảnh báo này. Không email Chat/cảnh cáo/khiếu nại bài/khiếu nại cảnh cáo hoặc digest. | FR-M07-04.01, FR-M07-04.03, FR-M07-04.04, FR-M07-04.06, FR-M07-04.08, BR-M07-03, BR-M07-04, BR-M07-11, FR-M01-12.05 |
| AUT-M07-005 | Quét hàng đợi email mỗi 60 giây | Gửi email chưa thành công qua ACT-005. Thành công ghi đã gửi; lỗi giữ trong hàng đợi để lần quét kế tiếp gửi lại, tối đa3 lần gửi lại sau lần đầu (tối đa4 lần thử). Lỗi cả3 retry thì dừng, không tự thêm retry thủ công/backoff/xóa hàng đợi. Đây là tác vụ tự động, không BF giao tiếp giữa SYSTEM với dịch vụ email. | FR-M07-04.02, FR-M07-04.09, FR-M07-04.10, BR-M07-11, BR-M07-26 |
| RULE-M07-001 | Kênh/người nhận/quyền | Chỉ các loại BR01/03, đúng owner và quyền Private; không tự nhận sự kiện của mình, không tạo cho DELETED; giữ tạo cho BANNED/DEACTIVATED nhưng quyền xem độc lập. Không Accepted Answer, nhắc Lớp/Khối, thông báo Topic có bài mới, đổi Topic/Tag bởi Mod/Admin, khiếu nại chỉ ADMIN thấy, digest hay cài đặt theo loại. Nhắc tên vẫn chịu quyền/recipient chung và mốc công khai của M01; bảo mật cần làm rõ causer theo GAP001. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.10, FR-M07-02.11, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, BR-M07-01, BR-M07-03, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24 |
| RULE-M07-002 | Lưu/hiện/đọc/mở | Giữ vô thời hạn, lưu UTC và hiện Asia/Ho_Chi_Minh; chuông 10/trang 20 mỗi lần, cập nhật cuối giảm dần, số unread toàn tập không tính Chat. Chỉ xem của mình, Guest bị từ chối, BANNED không xem. Mở danh sách không đọc; click từng thông báo đọc trước kiểm đích, đã đọc giữ nguyên; mark-all chỉ thông báo mình. Đích xóa/ẩn/mất quyền hiện Nội dung không tồn tại vẫn giữ read/bản ghi; ngoại lệ chủ nội dung chỉ đọc thuộc M03/M04. Causer DEACTIVATED/DELETED hiện nhãn đã chốt, không tự đổi thông báo về unread ngoài gộp upvote. | FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.06, FR-M07-05.07, FR-M07-05.09, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.03, FR-M07-06.04, FR-M07-06.05, FR-M07-06.06, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-14, BR-M07-22, BR-M07-24, BR-M07-27 |
| RULE-M07-003 | Follow và vòng đời | Chỉ User/Topic; phiên bắt buộc, không tự follow mình hoặc bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ; M01 xóa quan hệ khi DELETED, M05 chuyển/bỏ follow khi gộp/xóa Topic. Unfollow không báo; follow lại không lặp sự kiện của cặp; Topic không sinh thông báo. Chưa tự chốt bắt đầu follow DEACTIVATED ngoài nguồn (GAP002). | FR-M07-01.01, FR-M07-01.02, FR-M07-01.03, FR-M07-01.04, FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, FR-M07-01.11, FR-M07-01.12, FR-M07-01.13, BR-M07-15, BR-M07-25, FR-M01-12.08, FR-M05-07.06, FR-M05-08.06 |
| RULE-M07-004 | Mute Chat, popup và chỉ báo | Popup cần thành viên+đang mở ứng dụng+không xem đúng cuộc+không mute riêng+không global mute. Global chặn mọi cuộc không ngoại lệ; bỏ global giữ per mute; mute không đổi số cuộc unread. Rời/kick nhóm chat reset per mute khi vào lại, global vẫn chi phối. Mark-all chuông không đọc Chat. ACT-003 có quyền cá nhân như User, không xem thông báo hay mốc tin của người khác. | FR-M07-07.02, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.01, FR-M07-09.02, FR-M07-09.03, FR-M07-09.04, FR-M07-09.05, FR-M07-09.06, FR-M07-09.07, FR-M07-09.08, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-07.10 |
| RULE-M07-005 | Mute theo bài | Công tắc mọi bài cho người đăng nhập, không đòi từng tương tác/tác giả. Theo cặp người–bài, chặn4 nhóm: bình luận mới/trả lời/upvote bài/upvote bình luận mình trong bài. Nhắc tên và xử lý khác vẫn theo điều kiện quyền/recipient. Bật lại nhận từ thời điểm đó; không ảnh hưởng người khác hay xóa thông báo cũ, không tự thêm replay sự kiện đã mute. | FR-M07-08.01, FR-M07-08.02, FR-M07-08.03, FR-M07-08.04, FR-M07-08.05, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, BR-M07-06, BR-M07-07 |

## 10. Nghiệm thu dự kiến khi code

Chưa chạy runtime; test PostgreSQL thật cho transaction/unique/locks, browser cho focus/epoch/SSE, fake SMTP kiểm số lần thử mà không gửi email thật.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Whitelist6 + excluded types | Chỉ6 email, no Chat/digest/nonbanappeal |
| IMP-02 | Owner rollback / duplicate callback | Noqueue afterrollback; actual transitionguard1row |
| IMP-03 | Deletion warning24h repeated scheduler | Onequeue/email event, no bell |
| IMP-04 | All4attemptsfail | retryCount0/1/2/3, attemptsStarted1/2/3/4, STOPPED |
| IMP-05 | First or retry succeeds | SENT terminal, no later scan send |
| IMP-06 | Crash afterreserve beforeSMTP | Budget survives restart, no phantom unbounded retries |
| IMP-07 | SMTPaccept then completionDBfailure | Unknown/duplicate possibility explicit, bounded total reservations |
| IMP-08 | Two jobs claim same row | SKIPLOCKED/livelease prevent ordinary doubleclaim |
| IMP-09 | Stale token completion | No overwrite newerclaim/SENT state |
| IMP-10 | Long SMTP/expiredlease | Finite timeout, capacitybound, lease protocol; no exactonceclaim |
| IMP-11 | Recipient/lifecycle changes | OpenDR not silently SENT/suppressed |
| IMP-12 | Template unsafe link/CRLF | Safe reject/error budget, no injection/PIIlogs |
| IMP-13 | Queue backlog + ticklate | Bounded batch, no same-tick retrycatchup |
| IMP-14 | 429/503 gatewaytechnicalfailure | No businessHTTP rollback after committed enqueue, retry nexttick |

## 11. Quyết định, dependency và source GAP

**DR-NOTIFICATION-EMAIL-ATTEMPTS** cần chốt schema delta và crash/unknown semantics trước codegen job; source fields hiện tại không đủ. **DR-NOTIFICATION-EMAIL-LIFECYCLE** cần User/Administration owner quyết định recipient/address/withdrawaldeletion sau enqueue. Core whitelist/queue/normal dispatch có thiết kế đầy đủ, không được đánh dấu toàn bộ job đã sẵn sàng code production khi hai DR này chưa chốt. Source SC không có E riêng cho job; nghiệm thu dự kiến bám AUT004/005/RULE và các failure kỹ thuật, không bịa SC mới.

Không tự sửa/duyệt nguồn hoặc cho rằng technical proposal đã đóng GAP. Codegen phải dùng cùng owner contract, các phụ thuộc TV2 là interface bàn giao, chưa xác nhận đã implement.

## 12. QA và snapshot nguồn

Đã render/check 3 Mermaid/SVG và kiểm 2 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Đã audit 33 liên kết, hash nguồn và đối chiếu called methods với class declarations: không phát hiện lỗi. Đây là kiểm định tài liệu, không Java compiler/DB/browser runtime. User review pending. Các quyết định mục11 còn mở, chưa tích hoàn tất.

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
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/MailGateway.java` | b6d4cc67bf8e44965ef1249558f7dd66dbc2bea73b4cc85d890178d3eb4c3d1a |
| `source/backend/src/main/java/vn/ishare/common/integration/mail/SmtpMailGateway.java` | 878a6f7a380e45e457aea2f3e542865c6d5a883f1721cd70d981f9ca7962034c |
| `source/backend/src/main/java/vn/ishare/notification/enums/EmailEventType.java` | 757a3a75b6bb7bfe09707447f3f53512657397a6d015bade285254da613eee6b |
| `source/backend/src/main/java/vn/ishare/notification/enums/EmailStatus.java` | 0b09bad53ec81bfdbe016b418328f88cd5f83b33e22bdf299c5fbb605750ea45 |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
