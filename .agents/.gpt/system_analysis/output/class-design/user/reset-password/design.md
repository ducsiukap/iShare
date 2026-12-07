# Quên và đặt lại mật khẩu — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision 2. Owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải chương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:reset-password revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Guest yêu cầu reset cho tài khoản có password ACTIVE/BANNED; nhận magic link mới hạn 15 phút rồi đặt mật khẩu mới. Thành công chấm dứt mọi phiên cũ và cấp một phiên mới cho thiết bị đang reset, giữ trạng thái BANNED nếu có. Email không tồn tại dùng cùng câu chung; Google-only báo dùng Google, DEACTIVATED dẫn reactivate. Không tự đăng ký account không có email trong hệ thống.

Nguồn nghiệp vụ: FR-M01 v1.10, FR-M07 v1.5 đã chốt; FR-M02 chỉ là ngữ cảnh hồ sơ, không là owner reset; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành workflow ghi.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [DB-M01.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [design.md](../login-and-access/design.md)
- [design.md](../logout/design.md)
- [SCR-M01-05--deactivated--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--deactivated--desktop.dc.html)
- [SCR-M01-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--default--desktop--dark.dc.html)
- [SCR-M01-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--default--desktop.dc.html)
- [SCR-M01-05--google--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--google--desktop.dc.html)
- [SCR-M01-05--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--submitted--desktop.dc.html)
- [SCR-M01-05--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-05--validation--desktop.dc.html)
- [SCR-M01-06--banned-done--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--banned-done--desktop.dc.html)
- [SCR-M01-06--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--default--desktop--dark.dc.html)
- [SCR-M01-06--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--default--desktop.dc.html)
- [SCR-M01-06--expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--expired--desktop.dc.html)
- [SCR-M01-06--same-password--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--same-password--desktop.dc.html)
- [SCR-M01-06--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-06--validation--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| ForgotPasswordPage email + gửi link | in/sub | requestReset(email):ResetRequestView; User+MagicLink owner |
| ResetPasswordPage token hidden, new/repeat, submit | in/in/in/sub | completeReset(token,new,repeat,device):AuthView; workflow atomically Password+link+sessions+notifications |
| Hiện/ẩn từng mật khẩu | in/sub | toggleNewVisible()/toggleRepeatVisible():void; ResetPasswordPage, chỉ đổi input type |
| Quay về đăng nhập / xin link mới / kích hoạt lại | sub | navigation theo routes, không consume token hoặc gọi lại mutation tự động |
| Result BANNED hoặc APP/SETUP/POLICY | out | AccessDecisionService giữ quyền hiện hành; không reset account state |


## 3. Thiết kế client và UI trace

SCR-M01-05 /forgot-password (default/submitted/google/deactivated/validation) và SCR-M01-06 /reset-password?token (default/expired/same-password/validation/banned-done), gồm dark. ForgotPasswordPage là boundary riêng tái dùng TextField; request email không lấy currentSession. Không thêm CAPTCHA/attempt budget vì nguồn chưa quy định.

| Owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| ForgotPasswordPage:email:string, requestState:idle/sent/google/deactivated/error | rỗng/idle | requestReset; same sentence cho eligible/unknown, không hiện email tồn tại |
| ResetPasswordPage:token:string\|null,new/repeat:string | query token vào memory, fields rỗng | clear token/password sau success/unmount; không URL leak |
| ResetPasswordPage:pending,fieldErrors,epoch | false/[]/capture generation | mỗi submit single-flight; expiry/replaced render state phù hợp |
| ResetView:auth:AuthView | response verified | auth mới không tự route APP; forgot delivery result không đồng nghĩa link đã tới mailbox |


```mermaid
classDiagram
    direction TB
    namespace View {
      class ResetPasswordPage {
        +newPassword TextField
        +repeatPassword TextField
        +resetButton Button
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view ResetView
        -input ResetRequest
        -token string
        -newVisible boolean
        -repeatVisible boolean
        +toggleNewVisible() void
        +toggleRepeatVisible() void
        +onReset() Promise~void~
      }
      class ForgotPasswordPage {
        +email TextField
        +sendButton Button
        -pending boolean
        -email string
        -result ResetRequestView
        +onRequestLink() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +completeReset(input) Promise~ResetView~
        +requestReset(email) Promise~ResetRequestView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class ResetView {
        +auth AuthView
      }
      class AuthStore {
        +applyNewAuthIfGeneration(auth,requestEpoch) boolean
      }
      class AccessRouter {
        +resolve(access,next) void
      }
      class ResetRequestView {
        +next ResetRequestNext
        +message string
      }
    }
    ResetPasswordPage --> UserApi
    UserApi --> SharedApi
    ResetPasswordPage --> ResetView
    ResetPasswordPage --> AuthStore
    ResetPasswordPage --> AccessRouter
    ForgotPasswordPage --> UserApi
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

Mọi chữ ký nghiệp vụ dưới đây **đề xuất để code**, chưa có triển khai trong skeleton. `ResetController` ở workflow.controller là HTTP boundary; `AccountWorkflowServiceImpl` là coordinator không transaction bao SMTP. Dùng `TransactionTemplate.execute` cho complete và bean `AccountServiceImpl.prepareReset` qua proxy REQUIRED cho request; không self-invocation để giả commit. AccountService giữ repository user, SessionService giữ session; notification/email owner giữ repository của mình. Tất cả owner write của complete join cùng transaction, không REQUIRES_NEW.

| Package / declaring → implementing owner | Chữ ký đề xuất | Kết quả / trách nhiệm |
|---|---|---|
| workflow.controller.ResetController | requestReset(ForgotPasswordRequest):ApiResponse<ResetRequestView>; completeReset(ResetRequest):ApiResponse<ResetView> | Bind/validate shape; response sau coordinator; không đọc repo |
| workflow.service.AccountWorkflowService → Impl | requestReset(email:String):ResetRequestView; completeReset(input:ResetRequest):ResetView | Owner lấy now từ Clock sau User lock; request commit trước send; complete commit trước close streams/HTTP |
| user.service.AccountService → Impl | prepareReset(email:String):PreparedReset; validateResetAndChange(input:ResetRequest):ResetContext | prepareReset REQUIRED; complete MANDATORY; lock User, kiểm proof/status/password rồi mutate |
| user.service.SessionService → Impl | revokeAll(userId:long):List<Long>; issue(user:User,device:String,now:Instant):IssuedSession | MANDATORY; snapshot old sid, delete rows; persist mới rồi ký access JWT với sid, refresh chỉ lưu hash |
| notification.service.NotificationService → Impl | passwordChanged(recipient:User,now:Instant):NotificationReceipt | INSERT notification, trả immutable receipt cho after-commit push |
| notification.service.EmailQueueService → Impl | enqueuePasswordChanged(recipient:User,now:Instant):void | INSERT email PASSWORD_CHANGED/PENDING cùng tx |
| user.service.AuthMailService → adapter | sendReset(email:String,url:String):DeliveryResult | Ngoài write tx, không logging raw URL; DR-AUTH-MAIL còn mở |
| user.service.AccessDecisionService → Impl | resolve(snapshot:UserSnapshot):AccessView | Dùng contract login hiện hành, lấy ban/policy qua service owner, không foreign repository |
| common/user adapter SessionStreamCloser | closeSessions(userId:long,oldSids:List<Long>):void | Sau commit chỉ đóng stream thuộc sid cũ, không broadcast logout toàn user |

`PreparedReset` là sealed union: `NoSend(next,message)` hoặc `Send(userId,email,rawToken,linkId,sentAt)`. Không dùng null field để suy đoán branch. `ResetContext(userRef:User,snapshot:UserSnapshot,occurredAt:Instant)` chỉ dùng nội bộ tx; managed User chỉ attach FK theo ADR Q07, tuyệt đối không serialize. `IssuedSession(sid:long,tokens:TokenPair)`; `ResetCommitted(view:ResetView,userId:long,oldSids:List<Long>,notice:NotificationReceipt)` là immutable result của callback transaction, không mang entity qua commit. `TokenPair/AuthView/AccessView` dùng đúng contract login, không phát minh JWT shape thứ hai.

| Repository / query đề xuất | Predicate, result, lock/persistence |
|---|---|
| UserRepository.findByEmail(email):Optional<UserIdentity> | Projection UserIdentity(id,email,status,hasPassword), tránh managed User stale trước lock; không gửi kết quả ra HTTP; canonical email theo đăng ký/login, không tự đổi normalization riêng |
| UserRepository.findByIdForUpdate(id):Optional<User> | SELECT User FOR UPDATE; recheck email/status/password sau khi chờ lock |
| MagicLinkRepository.lookupReset(hash):Optional<ResetLinkKey> | Projection `ResetLinkKey(linkId,userId)` từ token hash AND purpose PASSWORD_RESET; SELECT ban đầu không khóa child trước User |
| MagicLinkRepository.findByIdAndUserId(linkId,userId):Optional<MagicLink> | Re-read target managed sau User lock, hash/purpose phải vẫn khớp; ORM hydrate implicit |
| MagicLinkRepository.latestResetId(userId):Optional<Long> | purpose PASSWORD_RESET, ORDER BY sentAt DESC,id DESC LIMIT1; chạy sau User lock |
| MagicLinkRepository.save(link):MagicLink | INSERT constructor đã xác định; latest semantics vô hiệu link cũ, không sửa email-verification links |
| LoginSessionRepository.findAllByUserIdOrderById(userId):List<LoginSession> | User lock đã giữ; snapshot sid trước xóa; refresh/login/reset dùng cùng lock order |
| LoginSessionRepository.deleteAll(rows):void; saveAndFlush(session):LoginSession | Xóa các managed row, giữ inverse association nhất quán; flush cấp identity trước ký JWT; không bulk-delete rồi giữ stale collection |
| NotificationRepository.save(notification); NotificationEmailRepository.save(email) | Chỉ notification owner gọi; lỗi bắt buộc propagate để rollback complete |

Không có `MagicLink.expiresAt` hay `LoginSession.revokedAt` trong source. Link TTL tính từ sentAt; access/refresh expiry có field riêng. Cần index tra hash+purpose và latest(user_id,purpose,sent_at,id) khi triển khai, không tự thêm Flyway trái ADR Q06. Hash-collision phải thất bại an toàn nếu lookup nhiều row, không lấy tùy ý một user.

```mermaid
classDiagram
    direction TB
    namespace HTTP_Workflow {
      class ResetController {
        +requestReset(input) ApiResponse~ResetRequestView~
        +completeReset(input) ApiResponse~ResetView~
      }
      class AccountWorkflowService {
        <<interface>>
        +requestReset(email) ResetRequestView
        +completeReset(input) ResetView
      }
      class AccountWorkflowServiceImpl {
        +requestReset(email) ResetRequestView
        +completeReset(input) ResetView
        -transactionTemplate TransactionTemplate
      }
    }
    namespace UserOwner {
      class AccountService {
        <<interface>>
        +prepareReset(email) PreparedReset
        +validateResetAndChange(input) ResetContext
      }
      class AccountServiceImpl {
        +prepareReset(email) PreparedReset
        +validateResetAndChange(input) ResetContext
      }
      class UserRepository {
        +findByEmail(email) Optional~UserIdentity~
        +findByIdForUpdate(id) Optional~User~
      }
      class MagicLinkRepository {
        +lookupReset(hash) Optional~ResetLinkKey~
        +findByIdAndUserId(linkId,userId) Optional~MagicLink~
        +latestResetId(userId) Optional~Long~
        +save(link) MagicLink
      }
      class User {
        +id Long
        +email String
        +password String
        +status AccountStatus
        +verificationLevel VerificationLevel
        +changePassword(hash) void
      }
      class MagicLink {
        +id Long
        +purpose MagicLinkPurpose
        +token String
        +sentAt Instant
        +isUsed boolean
        +MagicLink(purpose,hash,sentAt,isUsed,user)
        +markUsed() void
      }
      class PasswordEncoder {
        +matches(raw,hash) boolean
        +encode(raw) String
      }
      class SessionService {
        +revokeAll(userId) List~Long~
        +issue(user,device,now) IssuedSession
      }
      class LoginSessionRepository {
        +findAllByUserIdOrderById(userId) List~LoginSession~
        +deleteAll(rows) void
        +saveAndFlush(session) LoginSession
      }
      class LoginSession {
        +id Long
        +device String
        +accessExpiresAt Instant
        +refreshToken String
        +refreshExpiresAt Instant
        +LoginSession(device,accessExp,refreshHash,refreshExp,user)
      }
    }
    namespace OwnerPorts {
      class NotificationService {
        +passwordChanged(recipient,now) NotificationReceipt
      }
      class EmailQueueService {
        +enqueuePasswordChanged(recipient,now) void
      }
      class AuthMailService {
        +sendReset(email,url) DeliveryResult
      }
      class AccessDecisionService {
        +resolve(snapshot) AccessView
      }
      class SessionStreamCloser {
        +closeSessions(userId,oldSids) void
      }
    }
    ResetController --> AccountWorkflowService
    AccountWorkflowServiceImpl ..|> AccountWorkflowService
    AccountWorkflowServiceImpl --> AccountService
    AccountServiceImpl ..|> AccountService
    AccountServiceImpl --> UserRepository
    AccountServiceImpl --> MagicLinkRepository
    AccountServiceImpl --> PasswordEncoder
    UserRepository --> User
    MagicLinkRepository --> MagicLink
    AccountWorkflowServiceImpl --> SessionService
    SessionService --> LoginSessionRepository
    LoginSessionRepository --> LoginSession
    AccountWorkflowServiceImpl --> NotificationService
    AccountWorkflowServiceImpl --> EmailQueueService
    AccountWorkflowServiceImpl --> AuthMailService
    AccountWorkflowServiceImpl --> AccessDecisionService
    AccountWorkflowServiceImpl --> SessionStreamCloser
    User "1" -- "0..*" MagicLink
    User "1" -- "0..*" LoginSession
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### Cấu trúc code cần bổ sung

FE: giữ hai boundary đã có ở `source/frontend/src/features/user/pages/ForgotPasswordPage.tsx` và `ResetPasswordPage.tsx` (hiện là placeholder); thêm types/API trong feature user. Sửa shared/auth.ts và shared/api.ts để đạt contract ADR hiện tại trước khi nối page. BE: triển khai interface trong `user/service/interfaces`, lớp trong `user/service/impl`, owner repository ở user/repository; workflow controller/service theo skeleton ARCH; notification chỉ ghi qua owner của nó. Source entity đã có constructor nhưng chưa có nghiệp vụ changePassword/markUsed; không coi thiết kế này là source implementation.

Ngoài các DTO tại §5, AuthView phải giữ schema login: `{accessToken,accessExpiresAt,refreshToken,refreshExpiresAt,user:SessionUser,access:AccessView}`. ResetView bọc `{auth:AuthView}`; mapper lấy các token từ IssuedSession.tokens, user scalar từ snapshot, access từ AccessDecisionService. Không trả magic link token hoặc password trong bất cứ DTO kết quả nào. Controller bọc `new ApiResponse<>(200,message,data)` sau coordinator trả về; advice map exception độc lập, không được service gọi như hàm bình thường.

`prepareReset` và `validateResetAndChange` inject cùng Clock với auth module, lấy thời điểm sau lock/re-read; callback lấy now từ ResetContext.occurredAt cho session/notice/email. Đợi khóa lâu không được kéo dài thời gian sử dụng proof bằng timestamp cũ. Mọi field/enum mới của error DTO và adapter session-aware close đều là đề xuất cần code, không có sẵn trong core.

### Constructor, mapping và commit

1. `new MagicLink(PASSWORD_RESET,SHA256(rawToken),now,false,user)` đúng constructor source. Raw token random 32 byte Base64URL là lựa chọn kỹ thuật, không đưa vào response hoặc DB. Không lấy timestamp từ client.
2. `PasswordEncoder.matches(newPassword,user.password)` kiểm trùng; không encode rồi so hai salted hash. Sau mọi validation, `encode(newPassword)` → proposed `User.changePassword(hash)` và `MagicLink.markUsed()` trên managed entities. Hai domain method chưa có trong source và phải thêm khi code. Không thay status/verificationLevel/googleLink.
3. Session owner revoke snapshot P01/L01 rồi `new LoginSession(device,now+1h,SHA256(rawRefresh),now+30d,user)`, saveAndFlush để có sid; ký JWT rồi tạo TokenPair. Constructor source có thể load User.loginSessions qua association helper; đo SQL thật, không khẳng định không lazy query.
4. Notification owner construct `new Notification(PASSWORD_CHANGED,false,now,now,null,recipient,null,null,null,null,null,null,null,null,null,null,null)` (17 đối số), save rồi map receipt(id,eventType,occurredAt). Email owner construct `new NotificationEmail(PASSWORD_CHANGED,now,PENDING,0,null,recipient)`, save. Không truyền password/token/email-link vào notice payload. Cả hai join tx complete.
5. `new ResetView(new AuthView(...IssuedSession.tokens,AccessView...))` dùng mapper/schema login; serialize chỉ scalar DTO. AccessView truy từ User snapshot/current policy/ban owner; dependency lý do ban/hạn khiếu nại dùng chung login D03, không tự query BanRepository xuyên owner.
6. TransactionTemplate trả `ResetCommitted` **chỉ khi commit thành công**; coordinator close oldSids và push notification receipt sau đó, từng best-effort có log an toàn. Lỗi SSE không đổi một reset đã commit thành HTTP500. Email worker M07 xử lý event mail sau commit theo lịch đã chốt; không chờ SMTP.

## 5. HTTP, DTO và guard

```typescript
type ResetRequest = { token:string; newPassword:string; repeatPassword:string; device:string }
type ResetRequestView = { next:'CHECK_EMAIL'|'USE_GOOGLE'|'REACTIVATE'; message:string }
type ResetView = { auth:AuthView } // AuthView/AccessView theo login
```

POST /api/v1/auth/password/forgot {email}:200 ResetRequestView; eligible ACTIVE/BANNED và unknown đều CHECK_EMAIL + cùng câu FR-M01-09.13, unknown không tạo link; Google-only USE_GOOGLE, DEACTIVATED REACTIVATE; 400 email malformed, 503 transport mail theo proposal DR-AUTH-MAIL. Không tự đưa tên account/hash vào response. DELETED coi như email đã giải phóng.

POST /api/v1/auth/password/reset ResetRequest:200 ResetView; 400 repeat/new length/same; 409 used/replaced/state changed; 410 >15 phút; token unknown 400 generic; không Bearer/cookie. Exact 15m còn GAP-SC-M01-004. 503 mail failure chỉ áp request link, không trả 503 vì SMTP queue gửi PASSWORD_CHANGED về sau thất bại.

### DTO lỗi và UI outcome cụ thể

`ForgotPasswordRequest={email:string}`; `FieldError={field:string,message:string}`; validation response dùng **data.errors:[{field,message}]** theo ApiExceptionHandler hiện tại, không data.fields/ProblemDetail hoặc echo rejectedValue. Domain token error đề xuất `data.reason:'INVALID'|'USED'|'REPLACED'|'EXPIRED'|'ACCOUNT_CHANGED'`; code vẫn là số HTTP. Field same-password gắn newPassword; repeat gắn repeatPassword. Chưa thêm enum/method lỗi này vào source.

| HTTP / data | Ghi và UI |
|---|---|
| 200 CHECK_EMAIL | Eligible đã commit link rồi gửi thành công theo happy path; unknown/DELETED không ghi/gửi. Chính xác câu “Liên kết đã được gửi, vui lòng kiểm tra email của bạn”; không trả userId, deliveryState hay token để phân biệt |
| 200 USE_GOOGLE | Không ghi/gửi, câu Google FR-M01-09.07, link về login Google |
| 200 REACTIVATE | Không ghi/gửi, chuyển lối vào kích hoạt lại; không activate tự động |
| 400 data.errors | Email malformed hoặc new/repeat sai/length/same: giữ form để sửa; reset link chưa bị consume |
| 400 reason INVALID | Token thiếu/sai purpose/không tồn tại: không thay password, xin link mới |
| 409 USED/REPLACED/ACCOUNT_CHANGED | Token đã dùng/bị thay hoặc user không còn eligible sau lock; không viết; xin link mới hoặc reactivate theo nguồn |
| 410 EXPIRED | Quá15phút không viết; SCR-M01-06 expired. Đúng15phút vẫn DR-TIME |
| 500 persistence/signing/commit failure | Complete rollback toàn bộ; FE không apply auth. Không auto retry mutation |
| 503 auth-mail failure (đề xuất, chưa chốt) | Request link đã commit nhưng provider lỗi/timeout; không tuyên bố rollback link hay mailbox đã nhận. DR-AUTH-MAIL phải quyết định response/retry/privacy trước nghiệm thu nhánh này |

Không áp OTP/code/cooldown/429/countdown từ reactivate vào reset: nguồn reset không quy định. Maintenance chỉ là tiền điều kiện tắt trong SC-M01-018; không tự suy ra public reset vượt bảo trì hay bị generic authenticated gate chặn BANNED. Cần dùng policy chung login khi đưa vào code, không thay approved FR để tiện cấu hình filter.

### UI lifecycle và an toàn proof

Hai page dùng TextField, Button, icon hiện/ẩn, error aria-describedby/aria-invalid và thông báo kết quả theo12artboard đã dẫn. `newVisible/repeatVisible:boolean=false` đổi type từng field, không thay giá trị. Pending chặn double submit; liên kết về đăng nhập/xin link mới/reactivate chỉ navigation. Các bước đọc form không cần GET dữ liệu; **mở link, prefetch hoặc scanner GET tuyệt đối không markUsed/đổi mật khẩu/cấp phiên**. Token lấy vào memory khi route mount, xóa query bằng history.replaceState, giữ qua re-render; StrictMode không đọc lại URL đã xóa rồi ghi đè token thành null. Reload sau khi xóa query cần mở lại email link nếu chưa submit. Không tự thêm endpoint GET consume proof.

Response reset thành công chỉ được apply nếu `applyNewAuthIfGeneration(auth,requestEpoch)` trả accepted; route sau accepted, bỏ stale response khi account/tab generation đã đổi. AuthStore ghi cặp access/refresh cùng record epoch mới theo login/logout, không merge vào guest record. Trường hợp response về nhưng storage write lỗi: backend vẫn đã commit, hiển thị đăng nhập lại; không nói reset thất bại/rollback. Password và proof không đưa vào cache/store/log/analytics; Referrer-Policy:no-referrer, Cache-Control:no-store, không tài nguyên third-party đọc query ở route reset. Log handler hiện tại có LOG.error(exception): business exception/validation/transport DTO tuyệt đối không kèm raw secret trong exception message/toString.

### Hợp đồng nền dùng nhất quán

Envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/domain DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. Shared API dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự bypass.

Request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. Public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất User → owned token/session/profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc SELECT. Ghi bắt buộc đa module qua workflow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. Component mới chỉ ghép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/pending là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu chí nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

**Request email:** phân loại User có password và trạng thái; unknown không write nhưng cùng message; Google-only/deactivated domain next theo nguồn. Eligible lock User, phát raw random32 bytes/hash và sentAt, insert latest link; provider send sau commit. Gửi link thất bại không báo delivery success giả, giữ GAP008 và policy auth-mail tập trung trong REVIEW.md.

**Complete:** hash token+purpose lookup, lock User → re-read link/latest → lấy now từ Clock; NONE/EMAIL_VERIFIED tiếp tục guard theo AccessView, không nâng verification bằng reset. Còn ACTIVE/BANNED có password, chưa used/replaced và now trước deadline theo proposal; old password hash snapshot phải current. New8–64, repeat exact, new khác current. Sau validation mới encode và User.changePassword, MagicLink.markUsed.

**Atomicity:** revokeAll old sid, issue(new sid,new1h/30d) và Notification PASSWORD_CHANGED+NotificationEmail phải chung tx; JWT signer/save email lỗi rollback password/link/session revocation. Tách SMTP/SSE ngoài tx; không revoke trên FE thay cho BE. SessionService owner có ordered locks User→sessions id tăng; mọi refresh login cũng recheck User lock. Sau commit đóng streams cũ bằng snapshot sid cũ; client P02 lưu epoch mới.

**Password contract:** giữ nguyên Unicode/khoảng trắng, không trim/normalize; cùng encoder của đăng ký/login/change-password. Đề xuất đếm Unicode code points bằng FE Array.from và Java codePointCount (8–64), không dựa JS length/Java UTF-16 length. Encoder phải xử lý toàn bộ hợp lệ, không âm thầm truncate byte; bean/thuật toán còn là phụ thuộc triển khai, chưa có evidence source đã cấu hình.

**Biên:** owner dùng Clock.instant() sau khi lấy User lock và re-read target để kiểm expiry, không dùng thời điểm request trước khi chờ lock; reset đối với BANNED chỉ tạo restricted session; không gỡ ban. Old link sau request mới409; đã used409; quá15m410; đúng15m giữ GAP004. Ngay khi reset hoàn tất không giữ raw new password/token trong UI hoặc logs.

## 7. Sequence client

### Yêu cầu email

```mermaid
sequenceDiagram
    autonumber
    actor A as Người yêu cầu
    participant P as ForgotPasswordPage
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    A->>P: Nhập email và yêu cầu gửi
    P->>U: requestReset(email)
    U->>H: apiFetch public request endpoint
    H->>S: POST /api/v1/auth/password/forgot
    alt Request accepted or generic no-send
    S-->>H: 200 numeric envelope with next state
    H-->>U: ResetRequestView
    U-->>P: safe next and message
    else Invalid input or delivery failure
    S-->>H: 400 or proposed 503 delivery uncertainty
    H-->>U: typed validation or delivery error
    U-->>P: keep email and render retry state
    end
    P->>P: release pending without accepting auth
```

[![Sequence client — yêu cầu link qua email](diagrams/request-client-sequence.svg)](diagrams/request-client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor chủ động yêu cầu email reset, không cần một phiên đăng nhập cũ; không lẫn với command xác nhận mật khẩu hoặc mã.
2. Page validate shape email, set pending và giữ email trong state của đúng request; không gửi userId/role hoặc lấy email target từ session khác.
3. Feature API chọn public auth policy không tự refresh hoặc gắn stale Bearer, giữ request-generation guard.
4. Một Server tại HTTP boundary; backend mới xác định eligible/no-send và delivery result theo nguồn.
5. Eligible và noneligible thuộc vùng thông điệp chung được bảo vệ không lộ identity; Google-only/deactivated của forgot dùng domain next riêng mà FR cho phép.
6. HTTP helper kiểm code/status/shape, không lấy câu message để rẽ nhánh nghiệp vụ.
7. Page chuyển CHECK_EMAIL hoặc Google/reactivate theo typed next; raw link không được gửi về FE response.
8. Backend không nói đã nhận mailbox khi SMTP thất bại; policy auth-mail còn GAP008, không tự tạo retry queue sự kiện.
9. SharedApi trả typed error giữ status và data.errors; không áp cooldown/OTP của luồng khác.
10. Giữ form để sửa hoặc yêu cầu gửi lại theo thao tác chủ động; không tự gửi lặp nhiều mail hoặc tạo session mới.
11. Đây chỉ là request email; không apply TokenPair hoặc tự chuyển User.status. Xác nhận bằng token có sequence riêng bên dưới.

<!-- sequence-steps:authored:end -->


### Hoàn tất bằng magic link

```mermaid
sequenceDiagram
    autonumber
    actor A as Người thực hiện
    participant V as ResetPasswordPage
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    participant R as AccessRouter
    A->>V: Mở link reset và gửi mật khẩu mới/nhập lại
    V->>V: capture input and request epoch
    V->>U: completeReset(input)
    U->>H: apiFetch endpoint with explicit auth policy
    H->>S: POST /api/v1/auth/password/reset
    alt Request đạt hợp đồng thành công
    S-->>H: ApiResponse with typed data
    H-->>U: unwrap typed data
    U-->>V: ResetView
    V->>T: applyNewAuthIfGeneration(auth,requestEpoch)
    V->>R: resolve only if auth generation accepted
    else Validation hoặc quyền hoặc persistence/network lỗi
    S-->>H: numeric error or no response
    H-->>U: typed error or network uncertainty
    U-->>V: failure state
    end
    V->>V: release pending and announce result
```

[![Sequence client — Quên và đặt lại mật khẩu](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Sau bước request email ở ForgotPasswordPage, người có link vào SCR-M01-06; reset không đòi đang login.
2. Đọc raw token vào memory, history.replaceState bỏ query token; new/repeat nguyên giá trị, không persist/log. Device metadata không dùng làm quyền.
3. completeReset gửi token,newPassword,repeatPassword,device không Bearer; request email là API riêng requestReset mô tả §5.
4. Feature API chọn đúng path/method/body theo bảng HTTP, giữ typed input; public token command không tự gửi một stale Bearer gây gate sai.
5. HTTP boundary chỉ có một Server; owner/controller/service cụ thể nằm trong sequence server, không gọi repository từ client.
6. Server serialize sau transaction commit hoặc sau read query; data theo schema của luồng và không JPA entity/lazy collection.
7. SharedApi kiểm status/code/shape, không phân nhánh bằng câu message hoặc mã lỗi chuỗi của code FE cũ.
8. ResetView chứa AuthView sau commit; các row phiên cũ đã mất, account vẫn trạng thái hiện tại; BANNED đi /banned, pending setup/policy theo AccessView.
9. Dùng auth epoch mới cho phiên P02, persist TokenPair atomically qua shared AuthStore; response cũ từ phiên P01 không được apply trở lại.
10. Chỉ route theo AccessView server, không mặc định APP từ việc đổi password thành công; BANNED không được unban.
11. HTTP error có thể chỉ ra no-write hoặc committed domain outcome khác của module user, nhưng riêng reset validation là no-write; mất response không đủ chứng minh rollback, không retry mutation vô điều kiện.
12. Transport giữ status và payload lỗi field/domain; request-epoch guard ngăn kết quả của account/tab cũ hiện vào form mới.
13. 400 giữ new form phù hợp, 409 used/replaced, 410 expired hiện lối xin link mới; không tự consume token hoặc xóa phiên cũ trên FE khi reset chưa commit.
14. finally bỏ pending cho đúng request epoch, khôi phục focus/aria-live; không ghi token/password/link/OTP vào log hoặc localStorage ngoài auth record đã chốt.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as ResetController
    participant W as AccountWorkflowServiceImpl
    participant T as TransactionTemplate
    participant A as AccountServiceImpl
    participant R as UserRepository
    participant M as MagicLinkRepository
    participant L as MagicLink
    participant U as User
    participant P as PasswordEncoder
    participant S as SessionService
    participant SR as LoginSessionRepository
    participant LS as LoginSession
    participant N as NotificationService
    participant E as EmailQueueService
    participant D as AccessDecisionService
    participant Mail as AuthMailService
    participant SSE as SessionStreamCloser
    alt Request link
    C->>W: requestReset(email)
    W->>A: prepareReset(email)
    A->>R: findByEmail(email)
    R-->>A: Optional UserIdentity
    alt Unknown, Google-only or DEACTIVATED
    A-->>W: NoSend(next,message), commit read-only outcome
    else Eligible ACTIVE or BANNED with password
    A->>R: findByIdForUpdate(userId)
    R-->>A: managed User after recheck
    A->>L: new MagicLink(PASSWORD_RESET,hash,now,false,user)
    A->>M: save(link)
    A-->>W: Send(userId,email,rawToken,linkId,sentAt) after commit
    W->>Mail: sendReset(email,configuredFrontendUrl)
    Mail-->>W: DeliveryResult
    end
    W-->>C: ResetRequestView(next,message)
    else Confirm reset
    C->>W: completeReset(input)
    W->>T: execute callback
    T->>A: validateResetAndChange(input)
    A->>M: lookupReset(SHA256(token))
    M-->>A: ResetLinkKey or empty
    break Token lookup empty
    A-->>T: invalid proof 400
    T-->>W: rollback and propagate invalid proof
    end
    A->>R: findByIdForUpdate(userId)
    R-->>A: managed current User
    A->>M: findByIdAndUserId then latestResetId
    M-->>A: managed target and latest id
    break User, target, purpose, used, latest or deadline invalid
    A-->>T: proof or account exception 400,409,410
    T-->>W: rollback and propagate proof failure
    end
    A->>P: matches(newPassword,currentHash)
    P-->>A: same boolean
    break Password field invalid
    A-->>T: typed exception 400,409,410
    T-->>W: rollback and propagate
    end
    A->>P: encode(newPassword)
    P-->>A: newHash
    A->>U: changePassword(newHash)
    A->>L: markUsed()
    A-->>T: ResetContext(userRef,snapshot,now)
    T->>S: revokeAll(userId)
    S->>SR: findAllByUserIdOrderById and deleteAll
    S-->>T: oldSids
    T->>S: issue(userRef,device,now)
    S->>LS: new LoginSession(device,accessExp,refreshHash,refreshExp,user)
    S->>SR: saveAndFlush(session)
    S-->>T: IssuedSession(sid,tokens)
    T->>N: passwordChanged(userRef,now)
    T->>E: enqueuePasswordChanged(userRef,now)
    T->>D: resolve(snapshot)
    D-->>T: AccessView
    T-->>W: ResetCommitted after successful commit
    W->>SSE: closeSessions(userId,oldSids)
    W-->>C: ResetView with new auth
    end
```

[![Sequence server — request link và reset atomic](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller chuyển email đã bind shape sang coordinator public; chưa có phiên hoặc proof.

2. Gọi bean proxy REQUIRED để tạo proof trong transaction riêng, không bao SMTP.

3. User owner tra identity, không tiết lộ kết quả lookup qua response.

4. Projection UserIdentity(id,email,status,hasPassword) không load User managed trước lock; unknown không được tạo account mới.

5. Trả CHECK_EMAIL/USE_GOOGLE/REACTIVATE theo FR, không tạo link hoặc gửi email.

6. Khóa User rồi recheck eligibility/email, serialize với reset/deactivate/request khác.

7. Nếu trạng thái thay đổi, trả NoSend phù hợp trước khi tạo proof.

8. Sinh raw random token, chỉ truyền hash vào constructor đúng source, không ghi raw xuống DB.

9. INSERT link mới, latest cùng purpose làm link trước mất hiệu lực, không sửa proof xác minh email.

10. Proxy commit xong mới trả prepared result nội bộ, không đưa raw token vào HTTP.

11. Coordinator dựng URL từ trusted FE origin và raw token, gọi provider ngoài write lock.

12. Thành công đi CHECK_EMAIL; lỗi/timeout giữ DR-AUTH-MAIL, không rollback giả một link đã commit.

13. NoSend và happy Send map safe view; eligible/unknown cùng shape và exact sentence, không delivery flag.

14. Bind token/new/repeat/device từ public request, không tin userId hoặc role client.

15. Mở một transaction cho password/proof/session/notification/event-email, owner lấy Clock now sau khi chờ User lock.

16. Callback gọi user owner MANDATORY join tx, chưa phát token phiên.

17. Tra projection identity bằng hash và purpose PASSWORD_RESET, không khóa child trước User.

18. Unknown proof reject400 trước bất kỳ mutation, không fallback EMAIL_VERIFICATION.

19. Nếu metadata rỗng, AccountService trả lỗi INVALID400 trước truy cập userId hoặc query User.

20. TransactionTemplate rollback và chuyển lỗi ra coordinator, không tiếp tục các bước happy path.

21. User lock là điểm serialize mọi command tạo/thu hồi phiên của account.

22. Đọc current password/status, không dùng snapshot cũ trước khi chờ lock.

23. Re-read target và latest cùng purpose dưới User lock, kiểm hash/used/deadline/state.

24. Target phải còn hiện hữu, thuộc đúng user, chưa used và còn là newest link.

25. User/target biến mất hoặc proof used/replaced/expired/sai purpose bị reject trước PasswordEncoder.matches; đúng15phút còn DR-TIME.

26. Lỗi proof/state thoát transaction callback và giữ password/link/sessions không đổi.

27. Sau proof guard, so raw giữ nguyên với current hash để loại E6; current password phải hiện hữu.

28. Không so hai salted hash. Nếu same, gắn lỗi newPassword và không consume link.

29. User owner từ chối length/repeat/same bằng400 trước encode/markUsed; proof đã được kiểm ở nhánh trước.

30. Password validation failure thoát callback và không ghi; advice chuyển data.errors, controller không success.

31. Chỉ encode sau mọi validation; encoder dùng chung auth và không truncate input hợp lệ.

32. Không giữ raw mật khẩu trong context trả về hoặc log.

33. Domain method đề xuất chỉ thay password, không activate/unban/verify account.

34. Managed link đánh dùng cùng transaction; chỉ dirty-flush khi commit, chưa độc lập ghi thành công.

35. Chuyển managed FK reference cho owner notification/session trong cùng tx, không serialize entity.

36. Session owner giữ lock order User rồi các session theo id; chụp sid cũ để after-commit close.

37. Query managed rows và DELETE trong tx; không dựa FE logout để thu hồi refresh/access.

38. Trả scalar sid snapshot, không bao sid phiên mới chưa tạo.

39. Dùng ResetContext.occurredAt làm now cho các owner còn lại, Session owner chuẩn bị refresh random/hash và access1h/refresh30d theo ADR.

40. Constructor đúng source, refreshToken field chỉ hash; ORM helper có thể load inverse collection.

41. Persist identity trước ký access JWT có sid; signer/flush lỗi phải propagate rollback.

42. Ký JWT và tạo TokenPair trong owner, chỉ raw refresh trả trong auth DTO.

43. Notification owner construct17đối số và save như §4, receipt trả về phục vụ push sau commit.

44. Email owner construct NotificationEmail PASSWORD_CHANGED/PENDING/0 rồi save cùng tx, chưa gọi SMTP.

45. Access owner xác định lane hiện hành, BANNED vẫn restricted, không query repo khác từ workflow.

46. Nhận next và dữ liệu tối thiểu theo login, không tự nâng verification/consent.

47. Callback map immutable ResetView/AuthView và receipts, flush/commit toàn bộ rồi mới trả coordinator.

48. After commit chỉ đóng stream cũ, session-aware adapter đề xuất; lỗi best-effort không biến success thành rollback.

49. Coordinator trả view cho200 sau commit, không revoke phiên P02 vừa cấp. Notification receipt push cũng sau commit theo port login/change-password.

<!-- sequence-steps:authored:end -->

## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **19 nhánh E, 20 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-018 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-001 | Chủ tài khoản nhập email ở Quên mật khẩu rồi gửi. | an.study@example.test; A01 email ACTIVE | M2 | FR-M01-09.01 |
| M2 | SYSTEM | Hệ thống phân loại email; gửi link đặt lại mới cho tài khoản email ACTIVE/BANNED, làm link cũ mất hiệu lực và hiển thị cùng thông điệp chung cho trường hợp được bảo vệ. | Reset-L2 gửi 09:00, hạn 15 phút; Reset-L1 mất hiệu lực; "Liên kết đã được gửi, vui lòng kiểm tra email của bạn" | M3 | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39 |
| M3 | ACT-001 | Chủ tài khoản mở link mới lúc 09:10, nhập mật khẩu mới và nhập lại trùng rồi gửi. | Reset-L2; new=repeat="mật khẩu mới 2026"; khác mật khẩu cũ; P02 | M4 | FR-M01-09.02 |
| M4 | SYSTEM | Hệ thống kiểm link còn hiệu lực, nhập lại trùng, mật khẩu khác cũ và 8–64 ký tự; thay mật khẩu, làm link không dùng lại, chấm dứt mọi phiên cũ, cấp phiên mới cho P02 và cho vào ứng dụng theo quyền. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. | P01/L01 hết phiên; P02 có phiên mới; A01 ACTIVE/SETUP_COMPLETED; email sự kiện mật khẩu đã đổi được xếp gửi | END:SUCCESS | FR-M01-09.02, FR-M01-09.03, FR-M01-09.04, FR-M01-09.12, FR-M01-09.16, BR-M01-12, BR-M01-13, BR-M01-35, BR-M01-38, BR-M01-39, FR-M07-04.01, FR-M07-04.02, FR-M07-04.03, FR-M07-04.09, FR-M07-04.10, BR-M07-11, BR-M07-26 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Link đã quá 15 phút | 410→sửa xin link | E1.1 | E1.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Gửi 09:00, mở/gửi lúc 09:16 | FR-M01-09.05, BR-M01-12, BR-M01-35, BR-M01-38 |
| E2 | Link đã dùng | 409 used | E2.1 | E2.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L1 đã dùng thành công trước đây | FR-M01-09.10, BR-M01-12, BR-M01-35, BR-M01-38 |
| E3 | Link cũ đã bị thay bằng link mới | 409 replaced | E3.1 | E3.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L2 gửi mới; đang mở Reset-L1 | FR-M01-09.11, BR-M01-12, BR-M01-35, BR-M01-38 |
| E4 | Nhập lại không khớp | 400 repeat | E4.1 | E4.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="khac 2026" | FR-M01-09.06, BR-M01-12, BR-M01-35, BR-M01-38 |
| E5 | Mật khẩu mới ngoài 8–64 ký tự | 400 length | E5.1 | E5.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 | FR-M01-09.08, BR-M01-12, BR-M01-35, BR-M01-38 |
| E6 | Mật khẩu mới trùng hiện tại | 400 same | E6.1 | E6.1 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " | FR-M01-09.09, BR-M01-12, BR-M01-35, BR-M01-38 |
| E7 | Email không thuộc tài khoản nào | 200 CHECK_EMAIL no send | E7.1 | E7.1 REJECTED: Hệ thống hiển thị đúng thông điệp chung nhưng không gửi link. Dữ liệu kết quả theo bước: nobody@example.test; "Liên kết đã được gửi, vui lòng kiểm tra email của bạn" | FR-M01-09.13, FR-M01-09.14, BR-M01-15, BR-M01-39 |
| E8 | Email thuộc tài khoản chỉ Google | 200 USE_GOOGLE | E8.1 | E8.1 REJECTED: Hệ thống không gửi link, hiển thị yêu cầu dùng Google. Dữ liệu kết quả theo bước: "Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập" | FR-M01-09.07, BR-M01-15, BR-M01-39 |
| E9 | Email thuộc DEACTIVATED | 200 REACTIVATE | E9.1 | E9.1 REJECTED: Hệ thống không gửi link và hướng tới trang kích hoạt lại. Dữ liệu kết quả theo bước: A01 DEACTIVATED giữ nguyên; mục tiêu tiếp theo UC-M01-010 | FR-M01-09.15, BR-M01-15, BR-M01-39 |
| E10 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế | 200 ResetView BANNED | E10.1 → E10.2 → E10.3 → E10.4 | E10.4 SUCCESS: Hệ thống kiểm link và mật khẩu, thay mật khẩu, làm link không dùng lại, chấm dứt mọi phiên cũ và cấp phiên hạn chế mới cho P02; chỉ hiển thị màn hình bị khóa với lý do, OK và khiếu nại/thời gian khi còn hạn. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. Dữ liệu kết quả theo bước: P01/L01 hết phiên; P02 có phiên mới; A03 vẫn BANNED, không mở ứng dụng thông thường; email sự kiện mật khẩu đã đổi được xếp gửi | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.03, FR-M01-09.04, FR-M01-09.12, FR-M01-09.16, BR-M01-13, BR-M01-35, FR-M07-04.01, FR-M07-04.02, FR-M07-04.03, FR-M07-04.09, FR-M07-04.10, BR-M07-11, BR-M07-26 |
| E11 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Link đã quá 15 phút | Tương ứng E1; giữ BANNED và sửa/resend theo step nguồn | E11.1 → E11.2 → E11.3 → E11.4 | E11.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Gửi 09:00, mở/gửi lúc 09:16 | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.05, BR-M01-35 |
| E12 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Link đã dùng | Tương ứng E2; giữ BANNED và sửa/resend theo step nguồn | E12.1 → E12.2 → E12.3 → E12.4 | E12.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L1 đã dùng thành công trước đây | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.10, BR-M01-35 |
| E13 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Link cũ đã bị thay bằng link mới | Tương ứng E3; giữ BANNED và sửa/resend theo step nguồn | E13.1 → E13.2 → E13.3 → E13.4 | E13.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L2 gửi mới; đang mở Reset-L1 | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, BR-M01-35 |
| E14 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Nhập lại không khớp | Tương ứng E4; giữ BANNED và sửa/resend theo step nguồn | E14.1 → E14.2 → E14.3 → E14.4 | E14.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="khac 2026" | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.06, BR-M01-35 |
| E15 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Mật khẩu mới ngoài 8–64 ký tự | Tương ứng E5; giữ BANNED và sửa/resend theo step nguồn | E15.1 → E15.2 → E15.3 → E15.4 | E15.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.08, BR-M01-35 |
| E16 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Mật khẩu mới trùng hiện tại | Tương ứng E6; giữ BANNED và sửa/resend theo step nguồn | E16.1 → E16.2 → E16.3 → E16.4 | E16.4 REJECTED: Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " | FR-M01-09.01, FR-M01-09.11, FR-M01-09.13, FR-M01-09.14, BR-M01-12, BR-M01-38, BR-M01-39, FR-M01-09.02, FR-M01-09.09, BR-M01-35 |
| E17 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Email không thuộc tài khoản nào | Tương ứng E7; giữ BANNED và sửa/resend theo step nguồn | E17.1 → E17.2 | E17.2 REJECTED: Hệ thống hiển thị đúng thông điệp chung nhưng không gửi link. Dữ liệu kết quả theo bước: nobody@example.test; "Liên kết đã được gửi, vui lòng kiểm tra email của bạn" | FR-M01-09.01, FR-M01-09.13, FR-M01-09.14, BR-M01-15, BR-M01-39 |
| E18 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Email thuộc tài khoản chỉ Google | Tương ứng E8; giữ BANNED và sửa/resend theo step nguồn | E18.1 → E18.2 | E18.2 REJECTED: Hệ thống không gửi link, hiển thị yêu cầu dùng Google. Dữ liệu kết quả theo bước: "Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập" | FR-M01-09.01, FR-M01-09.07, BR-M01-15, BR-M01-39 |
| E19 | Tài khoản email BANNED yêu cầu lấy lại mật khẩu; kết quả vẫn là phiên hạn chế; Email thuộc DEACTIVATED | Tương ứng E9; giữ BANNED và sửa/resend theo step nguồn | E19.1 → E19.2 | E19.2 REJECTED: Hệ thống không gửi link và hướng tới trang kích hoạt lại. Dữ liệu kết quả theo bước: A01 DEACTIVATED giữ nguyên; mục tiêu tiếp theo UC-M01-010 | FR-M01-09.01, FR-M01-09.15, BR-M01-15, BR-M01-39 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M4 | SUCCESS | Hệ thống kiểm link còn hiệu lực, nhập lại trùng, mật khẩu khác cũ và 8–64 ký tự; thay mật khẩu, làm link không dùng lại, chấm dứt mọi phiên cũ, cấp phiên mới cho P02 và cho vào ứng dụng theo quyền. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. Dữ liệu kết quả theo bước: P01/L01 hết phiên; P02 có phiên mới; A01 ACTIVE/SETUP_COMPLETED; email sự kiện mật khẩu đã đổi được xếp gửi |
| E1.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Gửi 09:00, mở/gửi lúc 09:16 |
| E2.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L1 đã dùng thành công trước đây |
| E3.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L2 gửi mới; đang mở Reset-L1 |
| E4.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="khac 2026" |
| E5.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 |
| E6.1 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " |
| E7.1 | REJECTED | Hệ thống hiển thị đúng thông điệp chung nhưng không gửi link. Dữ liệu kết quả theo bước: nobody@example.test; "Liên kết đã được gửi, vui lòng kiểm tra email của bạn" |
| E8.1 | REJECTED | Hệ thống không gửi link, hiển thị yêu cầu dùng Google. Dữ liệu kết quả theo bước: "Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập" |
| E9.1 | REJECTED | Hệ thống không gửi link và hướng tới trang kích hoạt lại. Dữ liệu kết quả theo bước: A01 DEACTIVATED giữ nguyên; mục tiêu tiếp theo UC-M01-010 |
| E10.4 | SUCCESS | Hệ thống kiểm link và mật khẩu, thay mật khẩu, làm link không dùng lại, chấm dứt mọi phiên cũ và cấp phiên hạn chế mới cho P02; chỉ hiển thị màn hình bị khóa với lý do, OK và khiếu nại/thời gian khi còn hạn. Ghi thông báo trong ứng dụng và một email sự kiện mật khẩu đã đổi vào hàng đợi M07; hoàn tất thay đổi không chờ gửi email. Dữ liệu kết quả theo bước: P01/L01 hết phiên; P02 có phiên mới; A03 vẫn BANNED, không mở ứng dụng thông thường; email sự kiện mật khẩu đã đổi được xếp gửi |
| E11.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Gửi 09:00, mở/gửi lúc 09:16 |
| E12.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L1 đã dùng thành công trước đây |
| E13.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: Reset-L2 gửi mới; đang mở Reset-L1 |
| E14.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="mật khẩu mới 2026"; repeat="khac 2026" |
| E15.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new="1234567" hoặc "A"×65 |
| E16.4 | REJECTED | Hệ thống từ chối đặt lại cho lần gửi này; không thay mật khẩu hoặc cấp phiên mới do yêu cầu không hợp lệ; không làm sống lại link cũ. Dữ liệu kết quả theo bước: new=old="  Mật khẩu 2026  " |
| E17.2 | REJECTED | Hệ thống hiển thị đúng thông điệp chung nhưng không gửi link. Dữ liệu kết quả theo bước: nobody@example.test; "Liên kết đã được gửi, vui lòng kiểm tra email của bạn" |
| E18.2 | REJECTED | Hệ thống không gửi link, hiển thị yêu cầu dùng Google. Dữ liệu kết quả theo bước: "Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập" |
| E19.2 | REJECTED | Hệ thống không gửi link và hướng tới trang kích hoạt lại. Dữ liệu kết quả theo bước: A01 DEACTIVATED giữ nguyên; mục tiêu tiếp theo UC-M01-010 |


## 10. Kiểm thử nghiệm thu dự kiến

Các ca IMP sau là tiêu chí cần chạy khi gen code, **chưa thực thi runtime**. Bảng §9 giữ đủ19E/20terminal của nguồn.

| ID | Trigger | Expected acceptance |
|---|---|---|
| IMP-01 | Unknown/ACTIVE/BANNED request | Cùng exact sentence/shape; unknown không send/insert, Google và DEACTIVATED theo19E nguồn |
| IMP-02 | Mở link/prefetch/scanner/StrictMode | Không consume hoặc issue phiên; re-render không mất token memory |
| IMP-03 | Expired/used/replaced/wrong purpose | 410/409/400, password/link/session không ghi; đúng15phút giữ quyết định mở |
| IMP-04 | Unicode/spaces/8–64/new=old/repeat | FE và BE cùng count, không trim/truncate, same dùng encoder.matches |
| IMP-05 | Hai submit cùng proof | Chỉ một200, lần còn lại409, đúng một lần notification/email/newsession |
| IMP-06 | Request mới vs confirm cũ | Serialize User lock, latest kiểm lại; không hồi sinh proof bị thay |
| IMP-07 | Reset vs refresh/login/change/deactivate | Cùng lock User trước session, không dựng lại sid bị revoke từ stale read |
| IMP-08 | Signer/flush/event-mail/notice/commit lỗi | Rollback password+isUsed+oldsession delete+newsession+notice+eventmail |
| IMP-09 | BANNED success và event mail | Vẫn BANNED, old P01/L01 mất phiên; P02 restricted, đúng1notice+1queuedemail |
| IMP-10 | SSE snapshot | Chỉ đóng oldSids sau commit, không session.revoked broadcast toàn user |
| IMP-11 | Auth-mail error/timeout/out-of-order send | Đánh giá DR-AUTH-MAIL; latest semantics không revive old link dù mail cũ tới sau |
| IMP-12 | Thất lạc reset HTTP response | Không autoretry; backend có thể commit, quay login bằng password mới |
| IMP-13 | Epoch đổi khi request còn chạy | Bỏ stale response và không route; không ghi đè auth account/tab mới |
| IMP-14 | LocalStorage/SSE/push lỗi sau commit | Không báo DB rollback; storage failure hướng đăng nhập, server không500 do SSE |
| IMP-15 | Privacy/log/URL | Không raw secret trong DB/log/trace/data.errors/referrer; request success không lộ eligible flag |
| IMP-16 | SMTP event worker | Reset200 không đợi SMTP; PENDING được M07 quét/retry1+3, không áp sang auth link |
| IMP-17 | Public endpoint security/maintenance | Route allowlist riêng, không Bearer/cookie stale; BANNED được reset, không vô tình mở các API protected |
| IMP-18 | Postgres mapping/fetch plan | Kiểm delete managed rows, FK recipient/constructors/helpers, generatedsid và hashlookup/latest index thực tế |

## 11. Quyết định, dependency và đánh đổi

GAP-SC-M01-004 (exact 15 phút) và GAP-SC-M01-008 (auth email gửi thất bại/retry) giữ mở. Đề xuất deadline now<sentAt+15m, auth-mail trực tiếp sau commit với delivery outcome, không tự áp retry queue sự kiện; review tập trung DR-TIME/DR-AUTH-MAIL. Hệ thống đã chốt notification/password queue nhưng chưa chốt email magic link dùng chung queue. Full codegen acceptance hai nhánh này phải theo quyết định owner; các nhánh bình thường có contract cụ thể. Đánh đổi token chỉ lưu hash, latest query cần index(user_id,purpose,sent_at,id); không dùng ORM User.magicLinks toàn graph.

| Lựa chọn | Phương án dùng / phương án khác và cái giá |
|---|---|
| Proof invalidation | Latest(sentAt,id) không thêm field/schema, nhưng cần indexed query và đồng hồ thống nhất. Phương án đánh invalid tất cả link cũ rõ hơn nhưng thêm cập nhật/locking/schema; không tự chọn khi source chưa chốt |
| Transaction/SSE | Commit DB trước close stream giảm lỗi rollback giả, có cửa sổ stream cũ còn mở rất ngắn; protected request vẫn phải kiểm sid DB. Close trước commit giảm cửa sổ nhưng có thể đá phiên khi reset rollback, không chọn |
| Auth mail | Direct send sau commit đơn giản, giải phóng lock nhanh nhưng timeout/delivery/privacy/retry chưa bảo đảm. Durable auth queue dễ retry nhưng cần payload secret, retention và policy mới; không dùng event queue M07 thay thế khi GAP008 chưa chốt |

Hai request tạo link có thể commit/gửi đảo thứ tự: URL cũ tới mailbox sau vẫn phải bị latest guard từ chối; không khóa User qua SMTP để đổi lấy thứ tự mail. Khi đồng hồ nhiều instance lệch, latest theo sentAt có thể sai trật tự: implementation cần timestamp từ cùng authority và tăng đơn điệu dưới User lock, id tie-break; không tuyên bố chỉ index đã giải quyết race này.

Các method domain mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao

Revision2 ngày07/12/2026 rà riêng flow này: source19E/20terminal giữ nguyên;2class+3sequence SVG, typed owners/query/constructors, transaction và failure path được cụ thể hóa. Đã bỏ các mô tả OTP/cooldown không thuộc reset. Các kiểm tra render, authored numbering, local links và preview được ghi trong bảng QA bên dưới. Chưa có application implementation hoặc runtime verification;18ca IMP chờ lần code.

Trạng thái `reviewed_with_open_decisions`, user review completed07/12/2026. Giữ DR-TIME và DR-AUTH-MAIL mở tại §11; dependency contract AccessView/ban theo login D03. Checklist không tích “hoàn tất” khi nguồn chưa chốt; việc đã soạn/tự review được ghi riêng. Không sửa FR/US/SC, không sinh thêm analysis/detail/report.

### Snapshot nguồn revision2

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M01.md` | e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9 |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java` | d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9 |
| `source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java` | db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |


### Kết quả kiểm tra revision2 — 07/12/2026

| Kiểm tra | Kết quả |
|---|---|
| Mermaid/SVG | Verified5Mermaid sources and5referencedSVGs; render và --check pass |
| Authored sequence | Checked3sequences; numbering11 +14 +49 message khớp, --require-authored pass |
| Tham chiếu local | 45tham chiếu đã kiểm;0link hỏng |
| Trace nguồn |19nhánhE và20terminal rows SC-M01-018 giữ đủ;18ca IMP là acceptance dự kiến |
| Trực quan | Preview cả5SVG nền tối; nền SVG trắng, không cắt khung. Server có nhiều lifeline, mở SVG gốc để zoom |
| Giới hạn | Chưa gen code/chạy backend/PostgreSQL/SMTP/SSE; không có runtime test pass để báo |

Hai quyết định nguồn DR-TIME/DR-AUTH-MAIL vẫn mở; đã tự review tài liệu, bạn đã review revision2 ngày07/12/2026. Checklist giữ chưa tích hoàn tất flow, ghi rõ bản revision2 và đường dẫn.
