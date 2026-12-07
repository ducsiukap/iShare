# Kích hoạt lại tài khoản bằng mã email — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:reactivate-account revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Guest/chủ account DEACTIVATED yêu cầu mã email6digits, gửi đúng trong cửa sổ14×24h để ACTIVE và có session mới. Resend có cooldown60s; mã15m, sai lần5 mất hiệu lực. Sự kiện sai mã có ghi failedAttemptCount bền dù HTTP400. Không cho DELETED phục hồi, không đổi mật khẩu hoặc xóa warning/role/verification.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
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
- [SCR-M01-08--deadline-passed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--deadline-passed--desktop.dc.html)
- [SCR-M01-08--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--default--desktop--dark.dc.html)
- [SCR-M01-08--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--default--desktop.dc.html)
- [SCR-M01-08--expired--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--expired--desktop.dc.html)
- [SCR-M01-08--request--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--request--desktop.dc.html)
- [SCR-M01-08--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-08--validation--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| Email + Gửi mã/Gửi lại | in/sub/sub | requestCode(email):CodeRequestView; user/ReactivationCode owner |
| Mã6 digits + Xác nhận | in/sub | reactivate(email,code,device):ReactivationOutcome; user+code+session atomically |
| Countdown/validation/deadline-pass ed | out | Server authoritative sendAt, failedAttemptCount/window; không reset bộ đếm FE |


## 3. Thiết kế client và UI trace

SCR-M01-08 request/default/validation/expired/deadline-pass ed và dark. baseline screen-inventory ghi request luôn câu chung cho email không đủ điều kiện (quyết định UI05/12), source FR chỉ “không gửi”; dùng generic CHECK_EMAIL không lộ trạng thái. Không tự tạo nút đổi email nếu handoff không có.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| phase:request/verify,email:string,code:string | request/rỗng | code inputMode numeric pattern6digits, string không Number |
| nextResendAt:Instant\|null,serverNow:Instant | response request | countdown view, server kiểm &gt;=60s mọi lần; unmount clear timer |
| PENDING,fieldErrors,requestEpoch | false/[]/captured epoch | disable duplicate, giữ form cho sửa mã; không lưu OTP ở storage |


```mermaid
classDiagram
    direction TB
    namespace View {
      class ReactivatePage {
        +email TextField
        +code TextField
        +sendButton Button
        +resendButton Button
        +activateButton Button
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view ReactivationView
        -input ReactivateRequest
        +onVerifyCode() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +reactivate(input) Promise~ReactivationView~
        +requestCode(email) Promise~CodeRequestView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class ReactivationView {
        +auth AuthView
        +result ACTIVE
      }
      class AuthStore {
        +applyNewAuthIfGeneration(auth,requestEpoch) boolean
      }
      class AccessRouter {
        +resolve(access,next) void
      }
      class CodeRequestView {
        +next CHECK_EMAIL
        +nextResendAt string
        +serverNow string
      }
    }
    ReactivatePage --> UserApi
    UserApi --> SharedApi
    ReactivatePage --> ReactivationView
    ReactivatePage --> AuthStore
    ReactivatePage --> AccessRouter
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

ReactivationController.requestCode/reactivate → owner ReactivationService và work flow phiên. ReactivationCode mapping thật có `code` varchar(6), sentAt, failedAttemptCount, user FK; **không isUsed/expiresAt**. Không nh ét SHA25664 ký tự vào cột6; phương án schema hiện tại giữ code6 trong DB, hạn15m/5fails và không log; nếu chọn HMAC phải migration rộng cột và secret management, không tự claim đã có. Có thể xóa codes lúc success (cùng tx), ACTIVE gate ngăn reuse. Trước resend lock user; lookup latest sentAt để cooldown. Quy tắc codes trước sau resend chưa được nguồn chốt, giữ GAP005 thay vì suy magic link latest-only.

Khóa user serialize confirm/resend/lifecycle purge. Query latestForUserForUpdate đủ cho đường dùng **mã mới**, không là khẳng định mã cũ mất hiệu lực. confirm resolve đúng mã theo policy được chốt; recordFailure trên code attempt có commit riêng trong kết quả do main. Service **return WrongCode outcome** (không né m rollback exception) để controller map400 sau commit. Fifth sets failedAttemptCount=5, lần sau code đó không dùng; người dùng xin mã mới sau60s. correct ACTIVE/session issuance cùng tx; hết14 days từ chối dù lifecyclejob chưa cập nhật status.

Trong luồng này status/code/session đều thuộc user nên ReactivationServiceImpl là owner thực thi transactional, không cần work flow liên module. requestCode facade gọi bean request-code transaction trước, rồi AuthMailService ngoài tx; confirm service trả committed outcome trước controller map status. Không @transactional bao cả SMTP.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class ReactivationController {
        +requestCode(input) ApiResponse~CodeRequestView~
        +reactivate(input) ApiResponse~ReactivationView~
      }
    }
    namespace UserService {
      class ReactivationFacade {
        +requestCode(email) CodeRequestView
        +reactivate(input) ReactivationOutcome
      }
      class ReactivationService {
        <<interface>>
        +prepareCode(email) PreparedCode
        +confirm(input) ReactivationOutcome
      }
      class ReactivationServiceImpl {
        +prepareCode(email) PreparedCode
        +confirm(input) ReactivationOutcome
      }
      class SessionService {
        +issue(user,device,now) IssuedSession
      }
      class AccessDecisionService {
        +resolve(snapshot) AccessView
      }
      class AuthMailService {
        +sendReactivation(email,code) DeliveryResult
      }
    }
    namespace Repository {
      class UserRepository {
        +identityByEmail(email) Optional~UserKey~
        +findByIdForUpdate(id) Optional~User~
      }
      class ReactivationCodeRepository {
        +latestForUser(userId) Optional~ReactivationCode~
        +save(code) ReactivationCode
        +deleteAllByUserId(userId) void
      }
      class LoginSessionRepository {
        +saveAndFlush(session) LoginSession
      }
    }
    namespace Entity {
      class User {
        +status AccountStatus
        +deactivatedAt Instant
        +reactivate(now) void
      }
      class ReactivationCode {
        +code String
        +sentAt Instant
        +failedAttemptCount int
        +ReactivationCode(code,sentAt,count,user)
        +recordFailure() int
      }
      class LoginSession {
        +id Long
        +LoginSession(device,accessExp,refreshHash,refreshExp,user)
      }
    }
    ReactivationController --> ReactivationFacade
    ReactivationFacade --> ReactivationService
    ReactivationFacade --> AuthMailService
    ReactivationServiceImpl ..|> ReactivationService
    ReactivationServiceImpl --> UserRepository
    ReactivationServiceImpl --> ReactivationCodeRepository
    ReactivationServiceImpl --> SessionService
    ReactivationServiceImpl --> AccessDecisionService
    SessionService --> LoginSessionRepository
    UserRepository --> User
    ReactivationCodeRepository --> ReactivationCode
    LoginSessionRepository --> LoginSession
    User "1" -- "0..*" ReactivationCode
    User "1" -- "0..*" LoginSession
```

[![Class diagram chi tiết](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| owner / chữ ký đề xuất | Query / mapping / lỗi |
|---|---|
| ReactivationFacade.requestCode(email):CodeRequestView | Ngoài transaction, gọi ReactivationService.prepareCode rồi mail; PreparedCode=Send(email,rawCode)/NoSend, không serialize raw |
| ReactivationServiceImpl.prepareCode(email):PreparedCode | @transactional proxy, projection identity → user lock → latest sentAt; now sau lock; constructor ReactivationCode(code,now,0,user) |
| ReactivationServiceImpl.confirm(input):ReactivationOutcome | @transactional, user lock→code; WrongCode return để commit count; ACTIVE gồm AuthView; no-write errors mới throw |
| UserRepository.identityByEmail(email):optional<UserKey> | projection id, không hydrate user trước findByIdForUpdate; code repo chỉ user owner gọi |
| ReactivationCodeRepository.latestForUser(userId):optional<ReactivationCode> | sentAt DESC,id DESC, sau user lock; latest-only chỉ đường mã mới, không đóng GAP005 |
| SessionService.issue(user,device,now):IssuedSession | MANDATORY cùng tx, saveAndFlush sid → sign JWT → tokens; AuthView schema login |

user.reactivate(now) và ReactivationCode.recordFailure() phải bổ sung, không có sẵn trong entity getter. constructor source helper có thể hydrate inverse collections; đo SQL PostgreSQL. Khi consume codes không bulk delete rồi giữ collection stale. Toàn bộ no-write/committed-non2xx đi qua numeric envelope, validation data.errors. Sai code lần5 phải chặn sử dụng tiếp mã đó kể cả request con current. request/code expiry dùng Clock sau chờ lock, không request timestamp cũ; window336h exact đã chốt, exact15m còn GAP004. public endpoint path đầy đủ /api/v1/auth/reactivate/request và /api/v1/auth/reactivate; không xác nhận khi chỉ gửi lại code. Nguyên tắc privacy countdown và SMTP lỗi còn quyết định source, không báo mọi nhánh đã code gen-ready vô điều kiện.

Trade-off: plaintext6digits giữ mapping hiện tại nhưng DB access đọc được; HMAC cần mở rộng schema và quản lý secret. return WrongCode giúp commit fail count nhưng đòi transport map sau tx; exception mặc định dễ rollback sai. Không thêm queue/retry mới để che GAP008.

## 5. HTTP, DTO và guard

```typescript
type ReactivateRequest = { email:string; code:string; device:string }
type CodeRequestView = { next:'CHECK_EMAIL'; nextResendAt:string; serverNow:string }
type ReactivationOutcome = {kind:'WRONG_CODE'|'CODE_INVALIDATED'; remainingAttempts:number} | {kind:'ACTIVE'; auth:AuthView}
type ReactivationView = {auth:AuthView; result:'ACTIVE'}
```

POST /auth/reactivate/request {email}:200 CodeRequestView chung cho eligible/noneligible (noneligible không gửi); eligible quá sớm không gửi mới, public acknowledgement theo đoạn privacy bên dưới; lần mới có sentAt server. POST /auth/reactivate {email,code,device}:200 ReactivationView sau commit ACTIVE+new session; wrong code400 data={remainingAttempts} với count đã commit; fifth400 remaining0 và invalidated. 410 code expired/>=14 days window; 409 state không DEACTIVATED; unknown mã/email dùng lỗi an toàn, không cung cấp PII. Boundary đúng15m còn GAP004, mã cũ sau resend GAP005. request SMTP lỗi theo GAP008, không áp email event queue M07 vô điều kiện.

**Chuẩn hóa public acknowledgement (đề xuất cho privacy của UI):** với email đúng shape, trả 200 CHECK_EMAIL cùng shape và public countdown60s cho cả eligible, noneligible và resend đang cooldown. Backend vẫn từ chối tạo/gửi mã mới nếu sentAt chưa đủ60s; HTTP200 ở đây chỉ là nhận request công khai, không chứng minh đã gửi email. nextResendAt công khai = requestNow+60s cho mọi trường hợp, không trả null riêng cho email không đủ điều kiện. Phản hồi sai shape400/dịch vụ chung503 không phụ thuộc existence. Không dùng 429 chỉ cho account thật vì nó làm lộ điều kiện đang DEACTIVATED. Đây là lựa chọn transport để giữ câu chung của UI05/12, không thay đổi rule60s thực tế; cần review cùng DR-OTP.


### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

**request/resend:** đọc email DEACTIVATED, now trước deactivatedAt+14 days; noneligible generic response/no code. Lock user, latest sentAt; elapsed<60s không ghi/gửi mã mới, wire200 acknowledgement chung theo §5; sinh cryptographically random integer6digits padLeft0, new ReactivationCode(code,now,0,user), save. SMTP ngoài tx; xử lý failure còn GAP008.

**wrong code:** khóa user→code, kiểm window và expiry/current validity trước compare; sai thì recordFailure min(count+1,5). return committed WrongCode outcome, controller map400 sau transaction proxy trả bình thường. Throw BusinessException trong @transactional default rollback sẽ làm mất count, đây là cách làm **không được dùng**. Malformed shape trước compare không tự tính fail nếu source không quy định.

**correct:** nếu count<5 và thời gian hợp lệ, user.reactivate(Clock.now) set ACTIVE/clear deactivatedAt, không reset role/verification; xóa/consume codes owner, SessionService.issue new sid, AccessDecisionService.resolve; commit status+codes+session trước tokens tới FE. refresh/login cũ không sống lại. Post/Comment/Chat presentation read owner nay có danh tính thật theo permissions, vẫn giữ post flags cũ. Không tự trả lại vai trò Group đã được kế nhiệm lúc deactivate.

**Races:** purge và reactivate cùng user lock, đúng deadline ưu tiên hết window và không phục hồi DELETED. Resend/guess tranh khóa cùng user, không reset count của code cũ ngoài quyết định GAP005; giữ mọi branch sửa mã/xin mới ở SC. Persistence/JWT failure rollback activation+codes+session, ngoại trừ wrong-code count là committed non2xx đã nêu.

public request endpoint chuẩn hóa acknowledgement theo §5; cooldown thật vẫn kiểm từ DB. Nhánh E12 không phát mã dù wire trả public200. Không coi message/cooldown công khai là bằng chứng email có account.

## 7. Sequence client

### Yêu cầu email

```mermaid
sequenceDiagram
    autonumber
    actor A as Người yêu cầu
    participant P as ReactivatePage
    participant U as UserApi
    participant H as SharedApi
    participant S as Server
    A->>P: Nhập email và yêu cầu gửi
    P->>U: requestCode(email)
    U->>H: apiFetch public request endpoint
    H->>S: POST /api/v1/auth/reactivate/request
    alt Request accepted or generic no-send
    S-->>H: 200 numeric envelope with next state
    H-->>U: CodeRequestView
    U-->>P: safe next and timing
    else Invalid input or delivery failure
    S-->>H: 400 or proposed delivery error
    H-->>U: typed validation or service error
    U-->>P: keep email and render retry state
    end
    P->>P: release pending without accepting auth
```

[![Sequence client — yêu cầu link hoặc mã qua email](diagrams/request-client-sequence.svg)](diagrams/request-client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor chủ động yêu cầu email/link/code, không cần một phiên đăng nhập cũ; không lẫn với command xác nhận mật khẩu hoặc mã.
2. page validate shape email, set PENDING và giữ email trong state của đúng request; không gửi userId/role hoặc lấy email target từ session khác.
3. Feature API chọn public auth policy không tự refresh hoặc gắn stale Bearer, giữ request-generation guard.
4. Một Server tại HTTP boundary; backend mới xác định eligible/no-send/cooldown và delivery result theo nguồn.
5. Eligible và noneligible thuộc vùng thông điệp chung được bảo vệ không lộ identity; Google-only/DEACTIVATED của forgot dùng do main next riêng mà FR cho phép.
6. HTTP helper kiểm code/status/shape, không lấy câu message để rẽ nhánh nghiệp vụ.
7. page chuyển CHECK_EMAIL/form-code hoặc Google/reactivate theo typed next; code/link không được gửi về FE response, cooldown do server cấp.
8. Backend không nói đã nhận mailbox khi SMTP thất bại; policy auth-mail còn GAP008, không tự tạo retry queue sự kiện.
9. Public200 countdown chung không chứng minh đã gửi mã; cooldown DB vẫn chặn gửi thật trước60s.
10. Giữ form để sửa hoặc đợi đủ cooldown; không tự gửi lặp nhiều mail hoặc tạo session mới.
11. Đây chỉ là request email; không apply TokenPair hoặc tự chuyển user.status. Xác nhận bằng token/code có sequence riêng bên dưới.

<!-- sequence-steps:authored:end -->


### Hoàn tất bằng token hoặc mã

```mermaid
sequenceDiagram
    autonumber
    participant A as Chủ tài khoản
    participant P as ReactivatePage
    participant API as UserApi
    participant H as SharedApi
    participant BE as Server
    participant T as AuthStore
    A->>P: Nhập email và code rồi xác nhận
    P->>P: capture epoch and code as string
    P->>API: reactivate(input)
    API->>H: public no-refresh request
    H->>BE: POST /api/v1/auth/reactivate
    alt Activation committed
    BE-->>H: 200 ReactivationView
    H-->>API: verified data
    API-->>P: ReactivationView
    P->>T: applyNewAuthIfGeneration(auth,epoch)
    P->>P: route only if auth accepted
    else Wrong proof or unavailable
    BE-->>H: committed400 or no-write409,410
    H-->>API: status and remainingAttempts
    API-->>P: render error, fifth invalidated or resend
    end
    P->>P: release pending for live request
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor trên ReactivatePage dùng code đã nhận, không OTP đăng nhập hoặc reset password.

2. Giữ6digits gồm leading zero, PENDING single-flight, không persist raw code.

3. Input email/code/device có typed shape, không có userId/status.

4. Không gửi stale Bearer/cookie và không tự retry mutation khi network unknown.

5. Một Server tại HTTP boundary, xác thực Proof thuộc owner backend.

6. status+consume code+session đã commit, response AuthView theo login schema.

7. numeric envelope và shape được kiểm, không branch bằng message.

8. FE nhận access lane có thể SETUP/POLICY, không tự APP.

9. Ghi auth generation mới nếu request vẫn hiện hành; stale outcome không đè login khác.

10. Clear code sau success; nếu storage write fail backend vẫn committed, hướng đăng nhập lại.

11. wrong-code400 đã commit count; expiry/state không có activation, phân biệt với network unknown.

12. Giữ payload typed, không auto retry code sai hoặc đặt count từ FE.

13. Hiện còn lần thử/cần xin mã mới; timer không cấp quyền vượt60s DB.

14. unmount/epoch guard chặn update tab cũ, không logging secret.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as ReactivationController
    participant F as ReactivationFacade
    participant A as ReactivationServiceImpl
    participant R as UserRepository
    participant K as ReactivationCodeRepository
    participant E as ReactivationCode
    participant U as User
    participant S as SessionService
    participant L as LoginSession
    participant SR as LoginSessionRepository
    participant D as AccessDecisionService
    participant M as AuthMailService
    alt Request or resend
    C->>F: requestCode(email)
    F->>A: prepareCode(email)
    A->>R: identityByEmail(email)
    R-->>A: Optional UserKey
    opt Eligible DEACTIVATED within14days
    A->>R: findByIdForUpdate(userId)
    A->>K: latestForUser(userId)
    K-->>A: latest code or empty
    opt Allowed to send new code
    A->>E: new ReactivationCode(code,now,0,user)
    A->>K: save(code)
    end
    end
    A-->>F: PreparedCode after commit
    opt Prepared Send
    F->>M: sendReactivation(email,code)
    M-->>F: DeliveryResult
    end
    F-->>C: CodeRequestView
    else Confirm received newest code
    C->>F: reactivate(email,code,device)
    F->>A: confirm(input)
    A->>R: identityByEmail then findByIdForUpdate
    R-->>A: current managed User
    A->>K: latestForUser(userId)
    K-->>A: managed ReactivationCode
    alt Wrong code and proof otherwise usable
    A->>E: recordFailure()
    E-->>A: failedAttemptCount
    A-->>F: WrongCode after commit
    F-->>C: committed400 outcome
    else Correct code and usable
    A->>U: reactivate(now)
    A->>K: deleteAllByUserId(userId)
    A->>S: issue(user,device,now)
    S->>L: new LoginSession(device,accessExp,refreshHash,refreshExp,user)
    S->>SR: saveAndFlush(session)
    S-->>A: IssuedSession
    A->>D: resolve(snapshot)
    D-->>A: AccessView
    A-->>F: Active outcome after commit
    F-->>C: ReactivationView
    end
    end
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller bind email shape, public endpoint không Bearer và không tạo account mới.

2. Facade gọi bean proxy transaction riêng, SMTP chưa nằm trong write lock.

3. projection userId không hydrate user trước khóa, tránh stale persistence context.

4. unknown/noneligible đi generic acknowledgement không insert/send; chỉ eligible đi nhánh dưới.

5. Khóa user, recheck email/state và Clock sau chờ khóa, serialize với purge và confirm.

6. Đọc latest sentAt để rule60s; đây không phải quyết định mã cũ bị vô hiệu sau resend.

7. Nếu chưa đủ60s, không ghi/gửi mới nhưng public response chung theo§5.

8. Random6digits có leading zero, constructor đúng varchar6 source; không nh ét hash64chars vào cột6.

9. Lưu code/sentAt/count0 cùng tx; count mã trước không bị tự reset ngoài GAP005.

10. Trả Send hoặc NoSend sealed result; raw code chỉ nội bộ gửi mail, không HTTP DTO.

11. provider ngoài tx, lỗi/timeout theo GAP008 chưa tự áp event queue M07.

12. Không rollback giả code đã commit; error/privacy retry policy còn DR-AUTH-MAIL.

13. Wire countdown requestNow+60s chung, không lộ eligibility bằng null/429/actualsentAt.

14. Input email/code6digits/device, không tin targetId/role từ client.

15. Bean transaction trả outcome bình thường cả wrong-code, controller chưa map400.

16. resolve id rồi khóa user trước code; unknown reject an toàn không dùng null user.

17. recheck DEACTIVATED và now<deactivatedAt+336h sau lock; DELETED không hồi phục.

18. Đường mã mới, re-read count/expiry dưới user lock; mã trước theo DR-OTP không tự chốt.

19. Nếu missing/expired/count>=5 hoặc window hết: no-write rejection trước compare/mutation.

20. Tăng count bền min(count+1,5), lần5 code này mất hiệu lực, không rollback bằng exception.

21. Tạo WrongCode(countRemaining) từ count mới; không echo code hiện tại/đúng.

22. transaction proxy commit dirty entity trước facade trả do main outcome400.

23. Controller tạo numeric400/remainingAttempts sau commit; không né m rollback exception trong service.

24. Set ACTIVE/clear deactivatedAt, giữ role/verification/password; không trả owner nhóm đã chuyển.

25. Consume codes owner trong tx bằng managed delete hợp nhất association state, không isUsed giả.

26. session owner join tx, old revoked sessions không sống lại.

27. constructor hiện có, access1h/refresh30d, DB chỉ giữ hash refresh.

28. Cấp sid trước ký JWT; signer/flush lỗi rollback activation và consume code.

29. Raw tokens chỉ vào AuthView, không log/store dưới dạng field user.

30. Lane theo current verification/policy, không mặc định APP hoặc tự SETUP complete.

31. mapper tạo ReactivationView(auth,result=ACTIVE), chỉ scalar DTO.

32. commit user+codes+new session trước HTTP; lỗi required write rollback tất cả, khác wrong-code400.

33. Controller200 sau commit, FE applyNewAuthIfGeneration rồi route khi accepted.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **12 nhánh E, 10 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-023 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-001 | Chủ tài khoản nhập email tại trang kích hoạt và yêu cầu gửi mã. | an.study@example.test; A01 DEACTIVATED; yêu cầu 09:01 | M2 | FR-M01-11.01 |
| M2 | SYSTEM | Hệ thống kiểm tài khoản/cửa sổ và khoảng cách gửi lại; gửi mã 6 chữ số tới email. | Code=482731, gửi 09:01; A01 vẫn DEACTIVATED | M3 | FR-M01-11.01, FR-M01-11.09, BR-M01-22 |
| M3 | ACT-001 | Chủ tài khoản nhập mã nhận trong email và gửi xác nhận. | 482731 lúc 09:10; không có phiên trước yêu cầu | M4 | FR-M01-11.02 |
| M4 | SYSTEM | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. | A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | END:SUCCESS | FR-M01-11.02, FR-M01-11.03, FR-M01-11.04, FR-M01-11.05, FR-M01-11.06, FR-M01-11.07, FR-M01-11.08, BR-M01-22, BR-M01-25 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Email không thuộc tài khoản DEACTIVATED | 200 generic no-send | E1.1 | E1.1 REJECTED: Hệ thống không gửi mã kích hoạt lại. Dữ liệu kết quả theo bước: email=noaccount@example.test hoặc ACTIVE/BANNED/DELETED; không suy ra thông điệp chưa có trong FR | FR-M01-11.10 |
| E2 | Hết đủ 14×24 giờ trước lúc xác nhận | 410 window | E2.1 | E2.1 REJECTED: Hệ thống từ chối kích hoạt lại; tài khoản hết hạn chuyển DELETED theo tác vụ vòng đời và không được phục hồi. Dữ liệu kết quả theo bước: 01/11 09:00 vô hiệu hóa; xác nhận 15/11 09:00 hoặc sau đó | FR-M01-11.05, FR-M01-12.01, FR-M01-12.04, BR-M01-21 |
| E3 | Nhập sai mã nhưng tổng số lần sai chưa đến 5 | 400 count committed → sửa mã200 | E3.1 → E3.2 | M4 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.04, FR-M01-11.08, BR-M01-22, FR-M01-11.02 |
| E4 | Lần sai này là lần sai thứ 5 | 400 fifth → resend → confirm200 | E4.1 → E4.2 → E4.3 → E4.4 | M4 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.04, FR-M01-11.08, FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02 |
| E5 | Mã đã quá 15 phút kể từ lúc gửi | 410 code → resend → confirm200 | E5.1 → E5.2 → E5.3 → E5.4 | M4 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.07, FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02 |
| E6 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại | 200 new code → confirm200 | E6.1 → E6.2 → E6.3 → E6.4 | E6.4 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.03, FR-M01-11.04, FR-M01-11.05, FR-M01-11.06, FR-M01-11.07, FR-M01-11.08, BR-M01-25 |
| E7 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Email không thuộc tài khoản DEACTIVATED | 200 generic no-send | E7.1 → E7.2 | E7.2 REJECTED: Hệ thống không gửi mã kích hoạt lại. Dữ liệu kết quả theo bước: email=noaccount@example.test hoặc ACTIVE/BANNED/DELETED; không suy ra thông điệp chưa có trong FR | FR-M01-11.01, FR-M01-11.10 |
| E8 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Hết đủ 14×24 giờ trước lúc xác nhận | 410 window | E8.1 → E8.2 → E8.3 → E8.4 | E8.4 REJECTED: Hệ thống từ chối kích hoạt lại; tài khoản hết hạn chuyển DELETED theo tác vụ vòng đời và không được phục hồi. Dữ liệu kết quả theo bước: 01/11 09:00 vô hiệu hóa; xác nhận 15/11 09:00 hoặc sau đó | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.05, FR-M01-12.01, FR-M01-12.04, BR-M01-21 |
| E9 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Nhập sai mã nhưng tổng số lần sai chưa đến 5 | 400 count committed → sửa200 | E9.1 → E9.2 → E9.3 → E9.4 → E9.5 → E9.6 | E9.6 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.04, FR-M01-11.08, FR-M01-11.03, FR-M01-11.05, FR-M01-11.06, FR-M01-11.07, BR-M01-25 |
| E10 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Lần sai này là lần sai thứ 5 | 400 fifth → resend200 | E10.1 → E10.2 → E10.3 → E10.4 → E10.5 → E10.6 → E10.7 → E10.8 | E10.8 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.04, FR-M01-11.08, FR-M01-11.03, FR-M01-11.05, FR-M01-11.06, FR-M01-11.07, BR-M01-25 |
| E11 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Mã đã quá 15 phút kể từ lúc gửi | 410 code → resend200 | E11.1 → E11.2 → E11.3 → E11.4 → E11.5 → E11.6 → E11.7 → E11.8 | E11.8 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.07, FR-M01-11.03, FR-M01-11.04, FR-M01-11.05, FR-M01-11.06, FR-M01-11.08, BR-M01-25 |
| E12 | Chủ tài khoản yêu cầu gửi lại mã trong cùng hành trình kích hoạt lại; Đang yêu cầu gửi lại nhưng chưa đủ 60 giây từ lần gửi trước | 200 generic acknowledgement nhưng không gửi mã khi chưa60s → đợi → resend/confirm200 | E12.1 → E12.2 → E12.3 → E12.4 → E12.5 → E12.6 | E12.6 SUCCESS: Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ | FR-M01-11.01, FR-M01-11.09, BR-M01-22, FR-M01-11.02, FR-M01-11.03, FR-M01-11.04, FR-M01-11.05, FR-M01-11.06, FR-M01-11.07, FR-M01-11.08, BR-M01-25 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M4 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |
| E1.1 | REJECTED | Hệ thống không gửi mã kích hoạt lại. Dữ liệu kết quả theo bước: email=noaccount@example.test hoặc ACTIVE/BANNED/DELETED; không suy ra thông điệp chưa có trong FR |
| E2.1 | REJECTED | Hệ thống từ chối kích hoạt lại; tài khoản hết hạn chuyển DELETED theo tác vụ vòng đời và không được phục hồi. Dữ liệu kết quả theo bước: 01/11 09:00 vô hiệu hóa; xác nhận 15/11 09:00 hoặc sau đó |
| E6.4 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |
| E7.2 | REJECTED | Hệ thống không gửi mã kích hoạt lại. Dữ liệu kết quả theo bước: email=noaccount@example.test hoặc ACTIVE/BANNED/DELETED; không suy ra thông điệp chưa có trong FR |
| E8.4 | REJECTED | Hệ thống từ chối kích hoạt lại; tài khoản hết hạn chuyển DELETED theo tác vụ vòng đời và không được phục hồi. Dữ liệu kết quả theo bước: 01/11 09:00 vô hiệu hóa; xác nhận 15/11 09:00 hoặc sau đó |
| E9.6 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |
| E10.8 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |
| E11.8 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |
| E12.6 | SUCCESS | Hệ thống kiểm mã còn hiệu lực/hạn và cửa sổ 14 ngày; chuyển ACTIVE, hiển thị lại bài/bình luận với tên/avatar chủ tài khoản và cấp phiên mới cho P01. Dữ liệu kết quả theo bước: A01 ACTIVE; P01 phiên mới; bài P101 và bình luận C101 phục hồi cách hiển thị tên Minh An/avatar cũ |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | wrong code1..5 con current requests | count bền và đúng5 invalidated dù HTTP400; không rollback count |
| IMP-02 | Leading-zero OTP, input malformed | String6digits, không integer mất0; malformed không tự cộng fail ngoài nguồn |
| IMP-03 | 59s/60s resend, 14 days exact | Cooldownserver, rejectactivation ở now&gt;=deadline |
| IMP-04 | Resend old code ambiguity | Chỉ nghiệm thu đường mã mới; giữ GAP005 |
| IMP-05 | Activation vs purge race | user lock, không phục hồi DELETED |
| IMP-06 | JWT/sign/save session failure | rollback ACTIVE và codes, không token response |
| IMP-07 | Generic request/no-send + SMTP error | Không leak account state, GAP008 giữ rõ |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | wrong-code rollback trap | count commit trước400, lần5 count5 không dùng tiếp |
| R2-02 | Code resend/old code | 60s DB authority, không chốt old-code semantics ngoài GAP005 |
| R2-03 | Clock và purge race | user lock rồi now, reject tại336h dù purge ch ậm |
| R2-04 | JWT/flush fail | rollback ACTIVE+consume codes+session mới |
| R2-05 | epoch/storage/network | Không retry unknown, stale response không ghi đè auth mới |
| R2-06 | privacy mail failure | NoSend/Send cùng public shape; GAP008 không giả rollback/mail delivered |

## 11. Quyết định, dependency và đánh đổi

DR-OTP (GAP-SC-M01-005): mã trước còn hiệu lực sau resend và đếm sai theo mã chưa chốt. DR-TIME (GAP004): đúng15m; DR-AUTH-MAIL(GAP008): delivery/retry auth email. Đường dùng mã mới có thiết kế đầy đủ; không chốt source chỉ để tích completed. Lựa chọn plaintext6digits trong schema hiện tại là đánh đổi giữ mapping với secret tồn tại ngắn hạn, DBaccess vẫn đọc được; HMAC/column migration là phương án bảo mật khác phải thống nhất source/migration khi triển khai. Không thêm field isUsed/expiresAt không tồn tại.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java` | 28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +3sequence, 5SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 37tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 7ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/3sequence; số message theo từng sequence là 11, 14, 33. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
