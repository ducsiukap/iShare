# Chi tiết thiết kế — Đăng ký tài khoản

[FR-M01](../../../../../../docs/specs/fr/FR-M01.md) · [US-M01](../../../../../../docs/specs/us/US-M01.md) · [SC-M01](../../../../../../docs/specs/scenarios/M01/SC-M01.md) · [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md). Xem [phân tích](analysis-design.md). Một hành trình kết thúc ở SETUP_COMPLETED. Email và Google có cùng bước định danh nhưng riêng cách chứng minh email, cách mở phiên và nhánh bàn giao. Các tên lớp/hàm FE bổ sung và helper/factory mới dưới đây là chữ ký thiết kế. Điểm vào server theo ARCH §5, §8.1; kiểu DTO dưới đây chốt đề xuất triển khai ở chỗ ARCH chưa có chi tiết.

## Biểu đồ lớp client

```mermaid
classDiagram
class RegisterPage {
  -policy: PolicyView
  -email: string
  -password: string
  -confirmPassword: string
  -consent: boolean
  -verificationPending: boolean
  -googleRegistrationContext: string?
  -requestError: ApiError?
  +loadPolicy()
  +onRegister(form)
  +onResend()
  +onGoogleCredential(credential)
  +onGoogleConsent()
}
class VerifyEmailPage {
  -rawToken: string
  -result: VerifyResult?
  +onOpen(rawToken)
}
class AccountSetupPage {
  -form: SetupForm
  -fieldErrors: FieldErrors
  -submitting: boolean
  +onSubmit(form)
}
class AppGate {
  -verificationLevel: VerificationLevel
  +routeFrom(me)
}
class UserFeatureApi {
  +currentPolicy() PolicyView
  +register(input) RegisterResult
  +resend(email) ResendResult
  +verifyEmail(token) SessionView
  +google(request) GoogleResult
  +completeSetup(input) SessionUserView
}
class SharedApi {
  +apiFetch(path, options) Response
}
RegisterPage --> UserFeatureApi
VerifyEmailPage --> UserFeatureApi
AccountSetupPage --> UserFeatureApi
AccountSetupPage --> AppGate
VerifyEmailPage --> AppGate
UserFeatureApi --> SharedApi
```

![Lớp client của đăng ký](diagrams/m01-client-classes.svg)

## Biểu đồ lớp server

```mermaid
classDiagram
class AuthController {
  -auth: AuthService
  +register(request) RegisterResult
  +resend(request) ResendResult
  +verify(request, device) SessionView
  +google(request, device) GoogleResult
}
class AccountController {
  -accounts: AccountService
  +completeSetup(principal, request) SessionUserView
}
class AuthService {
  -users: UserRepository
  -policies: PolicyService
  -passwordEncoder: PasswordEncoder
  -verification: EmailVerificationService
  -sessions: SessionService
  +register(email, password, policyVersionId) RegisterResult
  +loginWithGoogle(idToken, device) GoogleResult
  +registerWithGoogle(context, policyVersionId, device) GoogleResult
}
class EmailVerificationService {
  -links: MagicLinkRepository
  -users: UserRepository
  -hashing: TokenHasher
  +sendVerification(userId) RegisterResult
  +resend(userId) ResendResult
  +verify(rawToken) User
}
class AccountService {
  -users: UserRepository
  -profiles: ProfileRepository
  +completeSetup(userId, command) SessionUserView
}
class SessionService {
  -repository: LoginSessionRepository
  +open(userId, device) SessionView
}
class PolicyService {
  +current() PolicyVersion
  +recordConsent(userId, policyVersionId, now)
}
class PasswordEncoder {
  +encode(password) string
}
class UserRepository {
  +findByEmailKey(key) User
  +findForUpdate(id) User
  +existsByUsernameKey(key) boolean
  +save(user) User
}
class MagicLinkRepository {
  +findUserIdByDigest(hash) Long?
  +findByTokenForUpdate(hash) MagicLink
  +findLatestForUpdate(userId, purpose) MagicLink
  +save(link) MagicLink
}
class LoginSessionRepository {
  +save(session) LoginSession
}
class ProfileRepository {
  +save(profile) Profile
}
class User {
  +id: long
  +email: string
  +passwordHash: string?
  +googleLink: string?
  +username: string?
  +displayName: string?
  +role: Role
  +status: AccountStatus
  +verificationLevel: VerificationLevel
  +createEmail(email, passwordHash, now) User
  +createGoogle(email, googleSubject, now) User
  +verifyEmail()
  +completeSetup(username, displayName)
}
class MagicLink {
  +userId: long
  +purpose: Purpose
  +token: string
  +sentAt: Instant
  +used: boolean
  +newEmailVerification(userId, hash, now) MagicLink
  +consume(now)
  +invalidate()
}
class LoginSession {
  +userId: long
  +device: Device
  +refreshTokenHash: string
  +accessExpiresAt: Instant
  +refreshExpiresAt: Instant
  +create(userId, device, refreshHash, accessExpiry, refreshExpiry) LoginSession
}
class Profile {
  +userId: long
  +avatar: ObjectKey?
  +gradeLevel: int?
  +bio: string?
  +setup(userId, avatar, gradeLevel, bio) Profile
}
class TokenHasher {
  +newOpaqueToken() string
  +hash(raw) string
}
class EmailDelivery {
  +recordVerification(userId, rawToken, expiresAt) long
}
class GoogleIdTokenVerifier {
  +verify(idToken) GoogleIdentity
}
AuthController --> AuthService
AuthController --> EmailVerificationService
AuthController --> SessionService
AccountController --> AccountService
AuthService --> PolicyService
AuthService --> PasswordEncoder
AuthService --> UserRepository
AuthService --> EmailVerificationService
AuthService --> SessionService
AuthService --> GoogleIdTokenVerifier
EmailVerificationService --> UserRepository
EmailVerificationService --> TokenHasher
EmailVerificationService --> MagicLinkRepository
EmailVerificationService --> EmailDelivery
SessionService --> LoginSessionRepository
AccountService --> UserRepository
AccountService --> ProfileRepository
UserRepository --> User
MagicLinkRepository --> MagicLink
LoginSessionRepository --> LoginSession
ProfileRepository --> Profile
User "1" --> "*" MagicLink
User "1" --> "*" LoginSession
User "1" --> "0..1" Profile
```

![Lớp server của đăng ký, xác minh và thiết lập](diagrams/m01-server-classes.svg)

## Hợp đồng HTTP và owner

| Điểm vào | Lệnh và trách nhiệm | Kết quả |
|---|---|---|
| Chính sách hiện hành | GET `/api/v1/policies/current`, PolicyService.current() | PolicyView gồm ID phiên bản và nội dung hiển thị. Chỉ gửi ID phiên bản sau khi người dùng đồng ý. |
| AuthController.register | POST `/api/v1/auth/register`, RegisterRequest{email,password,policyVersionId}; form xác nhận mật khẩu giữ phía client. T1 tạo User, consent, link hash và bản ghi email. | RegisterResult{stage:EMAIL_PENDING,resendAvailableAt}; 400 VALIDATION_FAILED, 409 EMAIL_ALREADY_EXISTS, 503 khi tạm dừng/bảo trì theo mã chuẩn. |
| AuthController.resend | POST `/api/v1/auth/register/resend`, ResendRequest{email}; lấy account đang NONE; khóa account trước link; nếu đủ 60s đánh dấu link cũ không dùng được. | Đề xuất trả ResendResult{resendAvailableAt}; 429 TOO_MANY_REQUESTS nếu đến sớm. Không thông báo email chưa đăng ký cho yêu cầu mù. |
| AuthController.verify | POST `/api/v1/auth/verify-email`, VerifyRequest{token}; nhận đường dẫn mở từ trình duyệt bất kỳ. T2 khóa account rồi link, xét đồng thời purpose, expiry, used và NONE, dùng link và mở phiên. | SessionView{accessToken,expiresAt,user}; refresh cookie HTTP-only; 400 khi link sai/hết hạn/đã dùng với code tương ứng. |
| AuthController.google | POST `/api/v1/auth/google`. GoogleRequest{credential? hoặc registrationContext?,policyVersionId?}; lần đầu kiểm ID token, dùng context ngắn hạn và chỉ dùng một lần cho xác nhận mới. | Trả CONSENT_REQUIRED, hoặc trạng thái bàn giao SC-M01-007, hoặc SessionView với EMAIL_VERIFIED sau tạo mới. |
| AccountController.completeSetup | POST `/api/v1/me/setup`, SetupRequest{username,displayName,avatar?,gradeLevel?,bio?}, principal từ phiên. Avatar kiểm M02 rồi chuyển thành object key được cấp cho chính người dùng, bù file chưa gắn khi T4 thất bại. | SessionUserView đã SETUP_COMPLETED; 401 thiếu phiên, 403 sai mức, 400 lỗi trường, 409 trùng username. AppGate định tuyến theo dữ liệu mới. |

Quy tắc validation: mật khẩu 8–64 ký tự, giữ khoảng trắng nhập. Username ASCII A–Z/a–z/0–9/_ dài 3–20, lưu kiểu chữ gốc, chỉ mục duy nhất theo khóa lowercase kể cả bản ghi DELETED. DisplayName trim, dài 1–50, gồm chữ (có dấu), số, khoảng trắng và dấu theo FR. Dùng cùng rule server để kiểm các entry points. Profile theo M02, avatar giữ ảnh gốc. Lỗi unique email/username do ghi đồng thời được dịch thành cùng code với lỗi kiểm trước, không đổi bản ghi có sẵn.

Không ghi raw token vào magic_links. LoginSession dùng access 1h, refresh 30 ngày theo ARCH; tên thuộc tính domain refreshTokenHash ánh xạ cột refresh_token. Ghi hàng email trong T1 theo M07; giao email sau commit. AuthService và EmailVerificationService phối hợp cùng đơn vị transaction trong nhánh mở phiên sau xác minh để lỗi tạo phiên không làm mất lượt xác minh.

## Tuần tự client

```mermaid
sequenceDiagram
    autonumber
actor U as Guest / User
participant R as RegisterPage
participant V as VerifyEmailPage
participant P as AccountSetupPage
participant G as AppGate
participant F as UserFeatureApi
participant A as SharedApi
participant H as Server
U->>R: open()
R->>F: currentPolicy()
F->>A: apiFetch(policies/current, GET)
A->>H: GET /api/v1/policies/current
H-->>A: HTTP 200 PolicyView
A-->>F: response
F-->>R: PolicyView
alt Tạo qua email
  U->>R: onRegister(form)
  R->>F: register({email,password,policyVersionId})
  F->>A: apiFetch(auth/register, POST input)
  A->>H: POST /api/v1/auth/register
  H-->>A: HTTP 2xx EMAIL_PENDING hoặc 400/409/503
  A-->>F: response
  F-->>R: RegisterResult hoặc ApiError
  opt Đã tạo và cần gửi lại
    U->>R: onResend()
    R->>F: resend(email)
    F->>A: apiFetch(auth/register/resend, POST email)
    A->>H: POST /api/v1/auth/register/resend
    H-->>A: HTTP 2xx ResendResult hoặc 429 TOO_MANY_REQUESTS
    A-->>F: response
    F-->>R: resendAvailableAt hoặc lỗi
  end
  opt Người dùng mở đường dẫn xác minh
    U->>V: onOpen(rawToken)
    V->>F: verifyEmail(rawToken)
    F->>A: apiFetch(auth/verify-email, POST token)
    A->>H: POST /api/v1/auth/verify-email
    H-->>A: HTTP 200 SessionView hoặc 400 theo code
    A-->>F: response
    F-->>V: SessionView hoặc ApiError
  end
else Google
  U->>R: onGoogleCredential(credential)
  R->>F: google({credential})
  F->>A: apiFetch(auth/google, POST request)
  A->>H: POST /api/v1/auth/google
  H-->>A: CONSENT_REQUIRED, handoff hoặc HTTP 401
  A-->>F: response
  F-->>R: GoogleResult hoặc ApiError
  opt CONSENT_REQUIRED và người dùng đồng ý
    U->>R: onGoogleConsent()
    R->>F: google({registrationContext,policyVersionId})
    F->>A: apiFetch(auth/google, POST request)
    A->>H: POST /api/v1/auth/google
    H-->>A: HTTP 2xx SessionView hoặc 400/409/503
    A-->>F: response
    F-->>R: SessionView hoặc ApiError
  end
end
opt Nhận phiên EMAIL_VERIFIED
  U->>P: onSubmit(setupForm)
  P->>F: completeSetup(setupInput)
  F->>A: apiFetch(me/setup, POST input)
  A->>H: POST /api/v1/me/setup
  H-->>A: HTTP 200 SessionUserView hoặc 400/401/403/409
  A-->>F: response
  F-->>P: kết quả có verificationLevel hoặc ApiError
  alt 200 SETUP_COMPLETED
    P->>G: routeFrom(user)
  else lỗi
    P-->>U: giữ form và hiển thị lỗi tương ứng
  end
end
```

![Client — chọn email hoặc Google và hoàn tất](diagrams/m01-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Guest / User` → `RegisterPage` — `open()`
2. `RegisterPage` → `UserFeatureApi` — `currentPolicy()`
3. `UserFeatureApi` → `SharedApi` — `apiFetch(policies/current, GET)`
4. `SharedApi` → `Server` — `GET /api/v1/policies/current`
5. `Server` → `SharedApi` — `HTTP 200 PolicyView`
6. `SharedApi` → `UserFeatureApi` — `response`
7. `UserFeatureApi` → `RegisterPage` — `PolicyView`
8. `Guest / User` → `RegisterPage` — `onRegister(form)` · Nhánh `Tạo qua email`
9. `RegisterPage` → `UserFeatureApi` — `register({email,password,policyVersionId})`
10. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/register, POST input)`
11. `SharedApi` → `Server` — `POST /api/v1/auth/register`
12. `Server` → `SharedApi` — `HTTP 2xx EMAIL_PENDING hoặc 400/409/503`
13. `SharedApi` → `UserFeatureApi` — `response`
14. `UserFeatureApi` → `RegisterPage` — `RegisterResult hoặc ApiError`
15. `Guest / User` → `RegisterPage` — `onResend()` · Nhánh `Tạo qua email` → `Đã tạo và cần gửi lại`
16. `RegisterPage` → `UserFeatureApi` — `resend(email)`
17. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/register/resend, POST email)`
18. `SharedApi` → `Server` — `POST /api/v1/auth/register/resend`
19. `Server` → `SharedApi` — `HTTP 2xx ResendResult hoặc 429 TOO_MANY_REQUESTS`
20. `SharedApi` → `UserFeatureApi` — `response`
21. `UserFeatureApi` → `RegisterPage` — `resendAvailableAt hoặc lỗi`
22. `Guest / User` → `VerifyEmailPage` — `onOpen(rawToken)` · Nhánh `Tạo qua email` → `Người dùng mở đường dẫn xác minh`
23. `VerifyEmailPage` → `UserFeatureApi` — `verifyEmail(rawToken)`
24. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/verify-email, POST token)`
25. `SharedApi` → `Server` — `POST /api/v1/auth/verify-email`
26. `Server` → `SharedApi` — `HTTP 200 SessionView hoặc 400 theo code`
27. `SharedApi` → `UserFeatureApi` — `response`
28. `UserFeatureApi` → `VerifyEmailPage` — `SessionView hoặc ApiError`
29. `Guest / User` → `RegisterPage` — `onGoogleCredential(credential)` · Nhánh `Google`
30. `RegisterPage` → `UserFeatureApi` — `google({credential})`
31. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/google, POST request)`
32. `SharedApi` → `Server` — `POST /api/v1/auth/google`
33. `Server` → `SharedApi` — `CONSENT_REQUIRED, handoff hoặc HTTP 401`
34. `SharedApi` → `UserFeatureApi` — `response`
35. `UserFeatureApi` → `RegisterPage` — `GoogleResult hoặc ApiError`
36. `Guest / User` → `RegisterPage` — `onGoogleConsent()` · Nhánh `Google` → `CONSENT_REQUIRED và người dùng đồng ý`
37. `RegisterPage` → `UserFeatureApi` — `google({registrationContext,policyVersionId})`
38. `UserFeatureApi` → `SharedApi` — `apiFetch(auth/google, POST request)`
39. `SharedApi` → `Server` — `POST /api/v1/auth/google`
40. `Server` → `SharedApi` — `HTTP 2xx SessionView hoặc 400/409/503`
41. `SharedApi` → `UserFeatureApi` — `response`
42. `UserFeatureApi` → `RegisterPage` — `SessionView hoặc ApiError`
43. `Guest / User` → `AccountSetupPage` — `onSubmit(setupForm)` · Nhánh `Nhận phiên EMAIL_VERIFIED`
44. `AccountSetupPage` → `UserFeatureApi` — `completeSetup(setupInput)`
45. `UserFeatureApi` → `SharedApi` — `apiFetch(me/setup, POST input)`
46. `SharedApi` → `Server` — `POST /api/v1/me/setup`
47. `Server` → `SharedApi` — `HTTP 200 SessionUserView hoặc 400/401/403/409`
48. `SharedApi` → `UserFeatureApi` — `response`
49. `UserFeatureApi` → `AccountSetupPage` — `kết quả có verificationLevel hoặc ApiError`
50. `AccountSetupPage` → `AppGate` — `routeFrom(user)` · Nhánh `Nhận phiên EMAIL_VERIFIED` → `200 SETUP_COMPLETED`
51. `AccountSetupPage` → `Guest / User` — `giữ form và hiển thị lỗi tương ứng` · Nhánh `Nhận phiên EMAIL_VERIFIED` → `lỗi`

<!-- sequence-steps:end -->

## Tuần tự server — đăng ký email

```mermaid
sequenceDiagram
    autonumber
participant C as AuthController
participant S as AuthService
participant P as PolicyService
participant R as UserRepository
participant U as User
participant X as PasswordEncoder
participant V as EmailVerificationService
participant H as TokenHasher
participant L as MagicLink
participant B as MagicLinkRepository
participant E as EmailDelivery
C->>S: register(request.email,request.password,request.policyVersionId)
S->>P: current()
P-->>S: activeVersion
S->>R: findByEmailKey(emailKey)
R-->>S: found hoặc empty
alt Không đồng ý, email đã dùng, dữ liệu sai hoặc tạo mới tạm dừng
  S-->>C: DomainError với 400/409/503
else Đủ điều kiện
  Note over S,E: T1 lưu User, PolicyConsent, MagicLink và yêu cầu gửi
  S->>X: encode(password)
  X-->>S: passwordHash
  S->>U: createEmail(email,passwordHash,now)
  U-->>S: User ACTIVE/USER/NONE với username=null
  S->>R: save(user)
  R-->>S: persistedUser với id
  S->>P: recordConsent(persistedUser.id,activeVersion.id,now)
  S->>V: sendVerification(persistedUser.id)
  V->>H: newOpaqueToken()
  H-->>V: rawToken
  V->>H: hash(rawToken)
  H-->>V: tokenHash
  V->>L: newEmailVerification(userId,tokenHash,now)
  L-->>V: newLink với used=false
  V->>B: save(newLink)
  B-->>V: persistedLink với sentAt
  V->>E: recordVerification(userId,rawToken,now+1h)
  E-->>V: deliveryId
  V-->>S: RegisterResult(EMAIL_PENDING,now+60s)
  S-->>C: kết quả sau commit T1
end
```

![Server — tạo tài khoản email và bản ghi gửi link](diagrams/m01-email-register.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `AuthService` — `register(request.email,request.password,request.policyVersionId)`
2. `AuthService` → `PolicyService` — `current()`
3. `PolicyService` → `AuthService` — `activeVersion`
4. `AuthService` → `UserRepository` — `findByEmailKey(emailKey)`
5. `UserRepository` → `AuthService` — `found hoặc empty`
6. `AuthService` → `AuthController` — `DomainError với 400/409/503` · Nhánh `Không đồng ý, email đã dùng, dữ liệu sai hoặc tạo mới tạm dừng`
7. `AuthService` → `PasswordEncoder` — `encode(password)` · Nhánh `Đủ điều kiện`
   - Ngữ cảnh: `T1 lưu User, PolicyConsent, MagicLink và yêu cầu gửi`
8. `PasswordEncoder` → `AuthService` — `passwordHash`
9. `AuthService` → `User` — `createEmail(email,passwordHash,now)`
10. `User` → `AuthService` — `User ACTIVE/USER/NONE với username=null`
11. `AuthService` → `UserRepository` — `save(user)`
12. `UserRepository` → `AuthService` — `persistedUser với id`
13. `AuthService` → `PolicyService` — `recordConsent(persistedUser.id,activeVersion.id,now)`
14. `AuthService` → `EmailVerificationService` — `sendVerification(persistedUser.id)`
15. `EmailVerificationService` → `TokenHasher` — `newOpaqueToken()`
16. `TokenHasher` → `EmailVerificationService` — `rawToken`
17. `EmailVerificationService` → `TokenHasher` — `hash(rawToken)`
18. `TokenHasher` → `EmailVerificationService` — `tokenHash`
19. `EmailVerificationService` → `MagicLink` — `newEmailVerification(userId,tokenHash,now)`
20. `MagicLink` → `EmailVerificationService` — `newLink với used=false`
21. `EmailVerificationService` → `MagicLinkRepository` — `save(newLink)`
22. `MagicLinkRepository` → `EmailVerificationService` — `persistedLink với sentAt`
23. `EmailVerificationService` → `EmailDelivery` — `recordVerification(userId,rawToken,now+1h)`
24. `EmailDelivery` → `EmailVerificationService` — `deliveryId`
25. `EmailVerificationService` → `AuthService` — `RegisterResult(EMAIL_PENDING,now+60s)`
26. `AuthService` → `AuthController` — `kết quả sau commit T1`

<!-- sequence-steps:end -->

## Tuần tự server — gửi lại và xác minh

```mermaid
sequenceDiagram
    autonumber
participant C as AuthController
participant V as EmailVerificationService
participant R as UserRepository
participant B as MagicLinkRepository
participant H as TokenHasher
participant L as MagicLink
participant U as User
participant S as SessionService
participant M as LoginSession
participant D as LoginSessionRepository
alt Gửi lại
  C->>V: resend(userId từ email)
  V->>R: findForUpdate(userId)
  R-->>V: account
  V->>B: findLatestForUpdate(userId,EMAIL_VERIFICATION)
  B-->>V: previousLink
  alt Chưa đủ 60 giây
    V-->>C: 429 TOO_MANY_REQUESTS
  else NONE và đủ 60 giây
    V->>L: invalidate() trên previousLink
    V->>B: save(previousLink)
    B-->>V: invalidatedLink
    V->>V: sendVerification(userId)
    V-->>C: ResendResult sau commit
  end
else Dùng link
  C->>V: verify(rawToken)
  V->>H: hash(rawToken)
  H-->>V: digest
  V->>B: findUserIdByDigest(digest)
  B-->>V: userId hoặc empty
  opt Có userId
    V->>R: findForUpdate(userId)
    R-->>V: account
    V->>B: findByTokenForUpdate(digest)
    B-->>V: link
  end
  alt Link thiếu, quá hạn, sai mục đích, đã dùng hoặc account không còn NONE
    V-->>C: 400 với code của link
  else Link hợp lệ
    V->>L: consume(now) trên link
    L-->>V: link.used=true
    V->>U: verifyEmail() trên account
    U-->>V: account.verificationLevel=EMAIL_VERIFIED
    V->>B: save(link)
    B-->>V: persistedLink
    V->>R: save(account)
    R-->>V: persistedAccount
    V-->>C: verifiedUser
    C->>S: open(verifiedUser.id,device)
    S->>M: create(userId,device,refreshHash,accessExpiry,refreshExpiry)
    M-->>S: newSession
    S->>D: save(newSession)
    D-->>S: persistedSession
    S-->>C: SessionView dùng persistedSession
    Note over C,D: T2 commit rồi mới trả access token và refresh cookie
  end
end
```

![Server — khóa, thay link hoặc dùng link và mở phiên](diagrams/m01-verify-email.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `EmailVerificationService` — `resend(userId từ email)` · Nhánh `Gửi lại`
2. `EmailVerificationService` → `UserRepository` — `findForUpdate(userId)`
3. `UserRepository` → `EmailVerificationService` — `account`
4. `EmailVerificationService` → `MagicLinkRepository` — `findLatestForUpdate(userId,EMAIL_VERIFICATION)`
5. `MagicLinkRepository` → `EmailVerificationService` — `previousLink`
6. `EmailVerificationService` → `AuthController` — `429 TOO_MANY_REQUESTS` · Nhánh `Gửi lại` → `Chưa đủ 60 giây`
7. `EmailVerificationService` → `MagicLink` — `invalidate() trên previousLink` · Nhánh `Gửi lại` → `NONE và đủ 60 giây`
8. `EmailVerificationService` → `MagicLinkRepository` — `save(previousLink)`
9. `MagicLinkRepository` → `EmailVerificationService` — `invalidatedLink`
10. `EmailVerificationService` → `EmailVerificationService` — `sendVerification(userId)`
11. `EmailVerificationService` → `AuthController` — `ResendResult sau commit`
12. `AuthController` → `EmailVerificationService` — `verify(rawToken)` · Nhánh `Dùng link`
13. `EmailVerificationService` → `TokenHasher` — `hash(rawToken)`
14. `TokenHasher` → `EmailVerificationService` — `digest`
15. `EmailVerificationService` → `MagicLinkRepository` — `findUserIdByDigest(digest)`
16. `MagicLinkRepository` → `EmailVerificationService` — `userId hoặc empty`
17. `EmailVerificationService` → `UserRepository` — `findForUpdate(userId)` · Nhánh `Dùng link` → `Có userId`
18. `UserRepository` → `EmailVerificationService` — `account`
19. `EmailVerificationService` → `MagicLinkRepository` — `findByTokenForUpdate(digest)`
20. `MagicLinkRepository` → `EmailVerificationService` — `link`
21. `EmailVerificationService` → `AuthController` — `400 với code của link` · Nhánh `Dùng link` → `Link thiếu, quá hạn, sai mục đích, đã dùng hoặc account không còn NONE`
22. `EmailVerificationService` → `MagicLink` — `consume(now) trên link` · Nhánh `Dùng link` → `Link hợp lệ`
23. `MagicLink` → `EmailVerificationService` — `link.used=true`
24. `EmailVerificationService` → `User` — `verifyEmail() trên account`
25. `User` → `EmailVerificationService` — `account.verificationLevel=EMAIL_VERIFIED`
26. `EmailVerificationService` → `MagicLinkRepository` — `save(link)`
27. `MagicLinkRepository` → `EmailVerificationService` — `persistedLink`
28. `EmailVerificationService` → `UserRepository` — `save(account)`
29. `UserRepository` → `EmailVerificationService` — `persistedAccount`
30. `EmailVerificationService` → `AuthController` — `verifiedUser`
31. `AuthController` → `SessionService` — `open(verifiedUser.id,device)`
32. `SessionService` → `LoginSession` — `create(userId,device,refreshHash,accessExpiry,refreshExpiry)`
33. `LoginSession` → `SessionService` — `newSession`
34. `SessionService` → `LoginSessionRepository` — `save(newSession)`
35. `LoginSessionRepository` → `SessionService` — `persistedSession`
36. `SessionService` → `AuthController` — `SessionView dùng persistedSession`
   - Ngữ cảnh: `T2 commit rồi mới trả access token và refresh cookie`

<!-- sequence-steps:end -->

## Tuần tự server — Google

```mermaid
sequenceDiagram
    autonumber
participant C as AuthController
participant S as AuthService
participant G as GoogleIdTokenVerifier
participant R as UserRepository
participant P as PolicyService
participant U as User
participant X as SessionService
alt Nhận credential
  C->>S: loginWithGoogle(idToken,device)
  S->>G: verify(idToken)
  G-->>S: verified subject/email hoặc lỗi
  alt Credential không hợp lệ
    S-->>C: 401 GOOGLE_TOKEN_INVALID
  else Danh tính hợp lệ
    S->>R: findByEmailKey(emailKey)
    R-->>S: account hoặc empty
    alt Email đã có
      S-->>C: chuyển danh tính đã kiểm sang SC-M01-007
    else Email mới
      S-->>C: CONSENT_REQUIRED(registrationContext)
    end
  end
else Xác nhận đồng ý
  C->>S: registerWithGoogle(registrationContext,policyVersionId,device)
  S->>P: current()
  P-->>S: activeVersion
  S->>R: findByEmailKey(emailKey từ context)
  R-->>S: account hoặc empty
  alt Context/dữ liệu sai, tạo mới bị chặn hoặc email đã được tạo
    S-->>C: lỗi hoặc bàn giao Google cho tài khoản vừa tồn tại
  else T3 tạo tài khoản mới
    S->>U: createGoogle(email,googleSubject,now)
    U-->>S: ACTIVE/USER/EMAIL_VERIFIED, passwordHash=null
    S->>R: save(user)
    R-->>S: persistedUser
    S->>P: recordConsent(user.id,activeVersion.id,now)
    S->>X: open(user.id,device)
    X-->>S: SessionView
    S-->>C: 2xx với phiên sau commit
  end
end
```

![Server — Google mới hoặc bàn giao tài khoản hiện có](diagrams/m01-google-register.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AuthController` → `AuthService` — `loginWithGoogle(idToken,device)` · Nhánh `Nhận credential`
2. `AuthService` → `GoogleIdTokenVerifier` — `verify(idToken)`
3. `GoogleIdTokenVerifier` → `AuthService` — `verified subject/email hoặc lỗi`
4. `AuthService` → `AuthController` — `401 GOOGLE_TOKEN_INVALID` · Nhánh `Nhận credential` → `Credential không hợp lệ`
5. `AuthService` → `UserRepository` — `findByEmailKey(emailKey)` · Nhánh `Nhận credential` → `Danh tính hợp lệ`
6. `UserRepository` → `AuthService` — `account hoặc empty`
7. `AuthService` → `AuthController` — `chuyển danh tính đã kiểm sang SC-M01-007` · Nhánh `Nhận credential` → `Danh tính hợp lệ` → `Email đã có`
8. `AuthService` → `AuthController` — `CONSENT_REQUIRED(registrationContext)` · Nhánh `Nhận credential` → `Danh tính hợp lệ` → `Email mới`
9. `AuthController` → `AuthService` — `registerWithGoogle(registrationContext,policyVersionId,device)` · Nhánh `Xác nhận đồng ý`
10. `AuthService` → `PolicyService` — `current()`
11. `PolicyService` → `AuthService` — `activeVersion`
12. `AuthService` → `UserRepository` — `findByEmailKey(emailKey từ context)`
13. `UserRepository` → `AuthService` — `account hoặc empty`
14. `AuthService` → `AuthController` — `lỗi hoặc bàn giao Google cho tài khoản vừa tồn tại` · Nhánh `Xác nhận đồng ý` → `Context/dữ liệu sai, tạo mới bị chặn hoặc email đã được tạo`
15. `AuthService` → `User` — `createGoogle(email,googleSubject,now)` · Nhánh `Xác nhận đồng ý` → `T3 tạo tài khoản mới`
16. `User` → `AuthService` — `ACTIVE/USER/EMAIL_VERIFIED, passwordHash=null`
17. `AuthService` → `UserRepository` — `save(user)`
18. `UserRepository` → `AuthService` — `persistedUser`
19. `AuthService` → `PolicyService` — `recordConsent(user.id,activeVersion.id,now)`
20. `AuthService` → `SessionService` — `open(user.id,device)`
21. `SessionService` → `AuthService` — `SessionView`
22. `AuthService` → `AuthController` — `2xx với phiên sau commit`

<!-- sequence-steps:end -->

## Tuần tự server — hoàn tất định danh

```mermaid
sequenceDiagram
    autonumber
participant C as AccountController
participant S as AccountService
participant R as UserRepository
participant U as User
participant P as Profile
participant D as ProfileRepository
C->>S: completeSetup(principal.userId,setupCommand)
S->>R: findForUpdate(userId)
R-->>S: account
S->>R: existsByUsernameKey(lowercase(username))
R-->>S: taken
alt Thiếu phiên, sai mức, trường invalid hoặc trùng username
  S-->>C: 401/403/400/409, không ghi T4
else Dữ liệu hợp lệ
  S->>U: completeSetup(username,trim(displayName)) trên account
  U-->>S: User SETUP_COMPLETED và tên đã chuẩn hóa
  S->>P: setup(userId,avatarKey,gradeLevel,trim(bio))
  P-->>S: Profile
  S->>D: save(profile)
  D-->>S: persistedProfile
  S->>R: save(account)
  R-->>S: persistedUser
  S-->>C: SessionUserView từ persistedUser và persistedProfile
end
```

![Server — hoàn tất định danh và hồ sơ](diagrams/m01-complete-setup.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `AccountController` → `AccountService` — `completeSetup(principal.userId,setupCommand)`
2. `AccountService` → `UserRepository` — `findForUpdate(userId)`
3. `UserRepository` → `AccountService` — `account`
4. `AccountService` → `UserRepository` — `existsByUsernameKey(lowercase(username))`
5. `UserRepository` → `AccountService` — `taken`
6. `AccountService` → `AccountController` — `401/403/400/409, không ghi T4` · Nhánh `Thiếu phiên, sai mức, trường invalid hoặc trùng username`
7. `AccountService` → `User` — `completeSetup(username,trim(displayName)) trên account` · Nhánh `Dữ liệu hợp lệ`
8. `User` → `AccountService` — `User SETUP_COMPLETED và tên đã chuẩn hóa`
9. `AccountService` → `Profile` — `setup(userId,avatarKey,gradeLevel,trim(bio))`
10. `Profile` → `AccountService` — `Profile`
11. `AccountService` → `ProfileRepository` — `save(profile)`
12. `ProfileRepository` → `AccountService` — `persistedProfile`
13. `AccountService` → `UserRepository` — `save(account)`
14. `UserRepository` → `AccountService` — `persistedUser`
15. `AccountService` → `AccountController` — `SessionUserView từ persistedUser và persistedProfile`

<!-- sequence-steps:end -->

## Đối chiếu ca kiểm tra

| Nguồn | Ca và phép khẳng định |
|---|---|
| SC-M01-001 M1–M8, E1–E6 | Đăng ký email, kiểm 8/64 và 7/65, thiếu đồng ý/email, email trùng, bảo trì và tạm dừng. T1 chỉ thành công một lần với yêu cầu đồng thời. |
| SC-M01-001 E7–E15 | Gửi lại ở 59s và 60s, link cũ mới, hết hạn, hai yêu cầu verify cùng token, mở khác thiết bị. Không hạ verification level. |
| SC-M01-001 E16–E20 | Google mới chỉ tạo sau consent, kiểm bảo trì và tạm dừng; danh tính có sẵn bàn giao SC-M01-007. Không ghi link email cho Google mới. |
| SC-M01-001 E21–E34 | Kiểm username, display_name và hồ sơ tùy chọn, master key username phân biệt kiểu chữ khi hiển thị nhưng duy nhất khi so, lỗi thiếu phiên và sai bước. |
| SC-M01-001 M8, E27–E32 | Username giữ nguyên kiểu, display name/bio được trim và avatar gốc; lỗi lưu Profile kéo theo rollback mức xác minh. |

Thiết kế ở mức chữ ký cho provider Google, context và enqueue email. M07 chịu trách nhiệm thực thi giao email, M02 chịu trách nhiệm quy tắc tải avatar; các ca trên kiểm ranh giới đã ghi để không cần gọi provider trong giao dịch.