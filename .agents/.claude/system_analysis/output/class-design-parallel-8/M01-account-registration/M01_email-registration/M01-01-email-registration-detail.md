<!-- [Vietnamese Doc] Chi tiết triển khai, biến thể đăng ký bằng email. -->

# M01-01 — Đăng ký bằng email: chi tiết triển khai

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

**Phạm vi.** Actor chính là ACT-001 Guest. Sau khi xác minh và có phiên, người này là ACT-002. ACT-005 gửi email.

- **Kích hoạt:** Guest gửi form đăng ký email trên `/register`.
- **Tiền điều kiện:** thiết bị chưa có phiên, email chưa thuộc tài khoản nào.
- **Kết quả:** tài khoản ACTIVE/USER/SETUP_COMPLETED, có bản ghi đồng ý phiên bản hiện hành, email đã xác minh, định danh hợp lệ.
- **Baseline:** SC-M01-001 (v1.5, Đang soạn) và UC-M01-001/002/016/003 (US rev 2.3, Chờ duyệt).

Các giai đoạn dùng chung S1 (kiểm điều kiện tạo), S2 (đọc chính sách), S3 (bước 3) và S4 (mở phiên) ở [phần chung](../M01_common/M01-00-common-detail.md). Danh mục màn hình, thuộc tính và hợp đồng hàm ở [kết quả phân tích–thiết kế](M01-01-email-registration-analysis-design.md). Tóm tắt ở [report](M01-01-email-registration.md).

## 1. Yêu cầu và hợp đồng thiết kế

| Căn cứ | Nhánh hoặc trạng thái | Thao tác (phân tích → thiết kế) |
|---|---|---|
| FR-M01-01.01/02/03/14, BR-M01-01/02 | Tạo tài khoản ACTIVE/NONE/USER, lưu đồng ý, gửi link | A02 → `AuthService.register` |
| FR-M01-01.05/07/10/11, BR-M01-35 | Từ chối khi chưa đồng ý, thiếu dữ liệu, mật khẩu ngoài 8–64 | A02 → Bean Validation ở `RegisterRequest` (gồm `@PasswordLength`) |
| FR-M01-01.06, BR-M01-04 | Từ chối email đã có tài khoản | A02 → `existsByEmailIgnoreCase` |
| FR-M01-01.08/09/12, BR-M01-33/37 | Tạm dừng đăng ký, bảo trì | S1 `SignupGuard` |
| FR-M01-02.01/02/03/06, BR-M01-10/38 | Xác minh link, chuyển EMAIL_VERIFIED, tới bước 3 | A04 → `EmailVerificationService.verify` |
| FR-M01-02.04/05/07, BR-M01-11 | Gửi lại, cách 60 giây, link cũ mất hiệu lực | A03 → `EmailVerificationService.resend` |
| FR-M01-03, FR-M02-03/04 | Bước 3 | A07 → [S3](../M01_common/M01-00-common-detail.md#14-s3--bước-3-thiết-lập-tài-khoản) |

**Đặt mã.** Gốc package là `vn.ishare` (quyết định đã xác nhận, khác `com.ishare` của ARCH-001 §5.1). Controller ở `vn.ishare.user.controller`. Service ở `vn.ishare.user.service.interfaces` và `.impl`. Repository ở `vn.ishare.user.repository`, entity ở `vn.ishare.user.entity`. Client ở `source/frontend/src/features/user/`.

### 1.1 HTTP và DTO

| HTTP | Hàm frontend | Thành công | Lỗi (problem+json, `code`) |
|---|---|---|---|
| `GET /api/v1/policies/current` | `getCurrentPolicy()` | `200 { id, version, releasedAt }` | — |
| `POST /api/v1/auth/register` | `register(input)` | `201 { email, nextStep: "VERIFY_EMAIL", emailSent }` | `400 VALIDATION_FAILED` (`errors[]` cho `email`, `password`, `acceptedPolicyVersionId`) · `409 EMAIL_TAKEN` · `409 POLICY_VERSION_CHANGED` · `403 REGISTRATION_PAUSED` · `503 MAINTENANCE` |
| `POST /api/v1/auth/register/resend` | `resendVerification(email)` | `200 { email, sentAt, retryAfterSeconds: 60 }` | `400 VALIDATION_FAILED` · `409 VERIFICATION_NOT_PENDING` · `429 RESEND_TOO_SOON` (`retryAfterSeconds`) · `503 EMAIL_SEND_FAILED` · `503 MAINTENANCE` |
| `POST /api/v1/auth/verify-email` | `verifyEmail(token)` | `200 AuthResponse` + `Set-Cookie: ISHARE_RT=…; HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth; Max-Age=2592000` | `404 MAGIC_LINK_INVALID` · `409 MAGIC_LINK_USED` · `409 MAGIC_LINK_SUPERSEDED` (`email`) · `409 MAGIC_LINK_EXPIRED` (`email`) · `503 MAINTENANCE` |
| `PUT /api/v1/me/setup` | `completeSetup(form, avatarFile)` | Xem [S3](../M01_common/M01-00-common-detail.md#143-thứ-tự-gọi-và-lỗi) | |

Ví dụ bước 1 (SC-M01-001 M3):

```json
{ "email": "an.study@example.test", "password": "  Mật khẩu 2026  ", "acceptedPolicyVersionId": 2 }
```

```json
{ "email": "an.study@example.test", "nextStep": "VERIFY_EMAIL", "emailSent": true }
```

Ví dụ lỗi chưa đồng ý (E1):

```json
{ "status": 400, "code": "VALIDATION_FAILED", "errors": [ { "field": "acceptedPolicyVersionId", "message": "POLICY_CONSENT_MISSING" } ] }
```

Ví dụ link hết hạn (E8, E39):

```json
{ "status": 409, "code": "MAGIC_LINK_EXPIRED", "email": "an.study@example.test" }
```

Ví dụ xác minh thành công (M6):

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9…", "expiresAt": "2026-11-06T03:10:00Z", "user": { "id": 101, "username": null, "displayName": null, "avatarUrl": null, "role": "USER" }, "nextStep": "SETUP", "prefill": null }
```

`RegisterRequest` có ba trường. `email` là `@NotBlank @Email @Size(max = 254)`, được trim và đổi chữ thường trong controller. `password` là `@NotEmpty`, kèm `@PasswordLength(min = 8, max = 64)` *(đề xuất)* đếm code point sau chuẩn hóa NFC và không trim. `acceptedPolicyVersionId` là `@NotNull` và mang nghĩa đã đánh dấu đồng ý. Client chỉ gửi ID khi ô đồng ý được đánh dấu.

## 2. Sơ đồ lớp

Sơ đồ lớp client dùng chung ở [phần chung §2.2](../M01_common/M01-00-common-detail.md#22-sơ-đồ-lớp-client-chuẩn). Sơ đồ server dưới đây hợp nhất các lớp tham gia biến thể email, kể cả bước 3.

```mermaid
classDiagram
    direction LR
    class AuthController {
        -AuthService authService
        -EmailVerificationService emailVerificationService
        -RefreshCookies refreshCookies
        +register(RegisterRequest) RegisterResponse
        +resendVerification(ResendVerificationRequest) ResendResponse
        +verifyEmail(VerifyEmailRequest) AuthResponse
    }
    class MeController {
        -AccountService accountService
        +completeSetup(CurrentUser, SetupRequest, MultipartFile) SetupResponse
    }
    class PolicyController {
        -PolicyService policyService
        +current() CurrentPolicyResponse
    }
    class RefreshCookies {
        +issue(String rawRefreshToken) ResponseCookie
    }
    class RegisterRequest {
        +String email
        +String password
        +Long acceptedPolicyVersionId
    }
    class AuthService {
        <<interface>>
        +register(RegisterCommand) RegisterResult
    }
    class AuthServiceImpl {
        -TransactionTemplate tx
        -SignupGuard signupGuard
        -PolicyService policyService
        -UserRepository userRepository
        -PasswordEncoder passwordEncoder
        -EmailVerificationService emailVerificationService
        -Clock clock
    }
    class EmailVerificationService {
        <<interface>>
        +issueLink(User, Instant) IssuedLink
        +sendLinkEmail(String email, String rawToken)
        +resend(String email) ResendResult
        +verify(String rawToken, String device) AuthResult
    }
    class EmailVerificationServiceImpl {
        -UserRepository userRepository
        -MagicLinkRepository magicLinkRepository
        -TokenHasher tokenHasher
        -SmtpMailGateway mailGateway
        -SessionService sessionService
        -Clock clock
    }
    class AccountService {
        <<interface>>
        +completeSetup(long userId, SetupCommand, MultipartFile) SetupResult
    }
    class AccountServiceImpl {
        -SetupValidator setupValidator
        -CloudinaryFileStorage fileStorage
        -TransactionTemplate tx
        -UserRepository userRepository
        -ProfileRepository profileRepository
    }
    class PolicyService {
        <<interface>>
        +current() PolicyVersion
        +requireCurrent(long id) PolicyVersion
        +recordConsent(User, PolicyVersion, Instant) PolicyConsent
    }
    class SessionService {
        <<interface>>
        +open(User, String device, Instant now) IssuedSession
    }
    class AccessTokenService {
        <<interface>>
        +issue(long userId, String role, long sessionId) IssuedToken
    }
    class SignupGuard {
        -FeatureSwitchService featureSwitchService
        +assertSignupOpen()
    }
    class TokenHasher {
        +newOpaqueToken() String
        +hash(String raw) String
    }
    class SmtpMailGateway {
        +send(String to, String subject, String text)
    }
    class FeatureSwitchService {
        <<interface>>
        +isOn(ConfigSwitchName) boolean
    }
    class UserRepository {
        <<interface>>
        +existsByEmailIgnoreCase(String) boolean
        +findByEmailIgnoreCaseForUpdate(String) Optional~User~
        +findByIdForUpdate(long) Optional~User~
        +existsByUsernameIgnoreCaseAndIdNot(String, long) boolean
        +save(User) User
    }
    class MagicLinkRepository {
        <<interface>>
        +findTopByUserIdAndPurposeOrderBySentAtDesc(long, MagicLinkPurpose) Optional~MagicLink~
        +invalidateActive(long userId, MagicLinkPurpose) int
        +findUserIdByTokenAndPurpose(String, MagicLinkPurpose) Optional~Long~
        +findByTokenAndPurpose(String, MagicLinkPurpose) Optional~MagicLink~
        +save(MagicLink) MagicLink
    }
    class PolicyVersionRepository {
        <<interface>>
        +findTopByOrderByReleasedAtDesc() Optional~PolicyVersion~
    }
    class PolicyConsentRepository {
        <<interface>>
        +save(PolicyConsent) PolicyConsent
    }
    class LoginSessionRepository {
        <<interface>>
        +save(LoginSession) LoginSession
    }
    class ProfileRepository {
        <<interface>>
        +findByUserId(long) Optional~Profile~
        +save(Profile) Profile
    }
    class User {
        -long id
        -String? email
        -String? password
        -String? username
        -String? displayName
        -UserRole role
        -AccountStatus status
        -VerificationLevel verificationLevel
        -String? googleLink
        -Instant createdAt
        -boolean isRoot
        -int totalPoints
        +registerWithEmail(String email, String passwordHash, Instant now)$ User
        +verifyEmail()
        +completeSetup(String username, String displayName)
    }
    class MagicLink {
        -long id
        -User user
        -MagicLinkPurpose purpose
        -String token
        -Instant sentAt
        -boolean isUsed
        +issue(User, MagicLinkPurpose, String tokenHash, Instant now)$ MagicLink
        +isExpired(Instant now) boolean
        +markUsed()
    }
    class PolicyVersion {
        -long id
        -String version
        -Instant releasedAt
    }
    class PolicyConsent {
        -long id
        -User user
        -PolicyVersion policyVersion
        -Instant agreedAt
        +of(User, PolicyVersion, Instant)$ PolicyConsent
    }
    class LoginSession {
        -long id
        -User user
        -String device
        -Instant accessExpiresAt
        -String refreshToken
        -Instant refreshExpiresAt
        +open(User, String device, String refreshHash, Instant now)$ LoginSession
    }
    class Profile {
        -long id
        -User user
        -String? avatar
        -String? bio
        -GradeLevel? gradeLevel
        +createForSetup(User, String bio, GradeLevel, String avatarUrl)$ Profile
    }
    AuthController ..> AuthService
    AuthController ..> EmailVerificationService
    AuthController ..> RefreshCookies
    AuthController ..> RegisterRequest
    MeController ..> AccountService
    PolicyController ..> PolicyService
    AuthService <|.. AuthServiceImpl
    EmailVerificationService <|.. EmailVerificationServiceImpl
    AccountService <|.. AccountServiceImpl
    AuthServiceImpl ..> SignupGuard
    AuthServiceImpl ..> PolicyService
    AuthServiceImpl ..> UserRepository
    AuthServiceImpl ..> EmailVerificationService
    SignupGuard ..> FeatureSwitchService
    EmailVerificationServiceImpl ..> UserRepository
    EmailVerificationServiceImpl ..> MagicLinkRepository
    EmailVerificationServiceImpl ..> TokenHasher
    EmailVerificationServiceImpl ..> SmtpMailGateway
    EmailVerificationServiceImpl ..> SessionService
    SessionService ..> LoginSessionRepository
    SessionService ..> AccessTokenService
    PolicyService ..> PolicyVersionRepository
    PolicyService ..> PolicyConsentRepository
    AccountServiceImpl ..> UserRepository
    AccountServiceImpl ..> ProfileRepository
    UserRepository ..> User
    MagicLinkRepository ..> MagicLink
    LoginSessionRepository ..> LoginSession
    ProfileRepository ..> Profile
    User "1" o-- "0..*" MagicLink
    User "1" o-- "0..*" PolicyConsent
    PolicyConsent "0..*" --> "1" PolicyVersion
    User "1" o-- "0..*" LoginSession
    User "1" o-- "0..1" Profile
```

[![Sơ đồ lớp server hợp nhất của biến thể đăng ký bằng email](diagrams/M01-01-server-classes.svg)](diagrams/M01-01-server-classes.svg)

Hai lớp `AccountServiceImpl` và `ProfileRepository` cùng `Profile` phục vụ bước 3 dùng chung. Các phụ thuộc chi tiết của bước 3 (`SetupValidator`, `CloudinaryFileStorage`) có ở [S3](../M01_common/M01-00-common-detail.md#142-thiết-kế-tĩnh).

## 3. Thứ tự gọi

### 3.1 Bước 1 — tạo tài khoản (A02)

| Thứ tự và owner | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `AuthController` | Bean Validation trên `RegisterRequest`. `email = req.email().strip().toLowerCase(Locale.ROOT)`. Gọi `authService.register(new RegisterCommand(email, req.password(), req.acceptedPolicyVersionId()))`. | Lỗi dạng trả về trước khi vào service. | `400 VALIDATION_FAILED` (E1, E2, E4). Không ghi gì. |
| 2 `AuthServiceImpl` | `now = clock.instant()`. Gọi `tx.execute(status -> …)`. | Mở giao dịch ghi. | — |
| 3 | `signupGuard.assertSignupOpen()` | S1 bước 1–2. | `503 MAINTENANCE` (E6), `403 REGISTRATION_PAUSED` (E5). Rollback, không ghi gì. |
| 4 | `version = policyService.requireCurrent(cmd.acceptedPolicyVersionId())` | S1 bước 3. | `409 POLICY_VERSION_CHANGED`. |
| 5 | `userRepository.existsByEmailIgnoreCase(cmd.email())` | `true` thì ném. | `409 EMAIL_TAKEN` (E3). Response không nêu thêm trạng thái tài khoản. |
| 6 | `hash = passwordEncoder.encode(cmd.rawPassword())` | Mật khẩu giữ nguyên khoảng trắng (FR-M01-01.11). | — |
| 7 | `user = User.registerWithEmail(cmd.email(), hash, now)` → `userRepository.save(user)` | `setEmail`, `setPassword(hash)`, `setRole(USER)`, `setStatus(ACTIVE)`, `setVerificationLevel(NONE)`, `setCreatedAt(now)`, `setIsRoot(false)`, `setTotalPoints(0)`. `username`, `displayName`, `googleLink` để `null`. | Lỗi unique `users.email` (đua ghi) dịch thành `409 EMAIL_TAKEN`. |
| 8 | `policyService.recordConsent(user, version, now)` → `PolicyConsent.of(user, version, now)` → `policyConsentRepository.save` | `setUser`, `setPolicyVersion`, `setAgreedAt(now)`. | — |
| 9 | `link = emailVerificationService.issueLink(user, now)` | `invalidateActive(userId, EMAIL_VERIFICATION)` (không có dòng nào). `raw = tokenHasher.newOpaqueToken()`. `MagicLink.issue(user, EMAIL_VERIFICATION, tokenHasher.hash(raw), now)` gán `setUser`, `setPurpose`, `setToken(hash)`, `setSentAt(now)`, `setIsUsed(false)`. `magicLinkRepository.save`. | Trả `IssuedLink(raw, now)` ra khỏi giao dịch. |
| 10 | Commit | Insert `users`, `policy_consents`, `magic_links`. | Lỗi DB: rollback, `500`. |
| 11 `AuthServiceImpl` sau commit | `emailVerificationService.sendLinkEmail(email, link.rawToken())` | Lỗi SMTP được bắt và ghi log, `emailSent = false`. Tài khoản và link vẫn còn. Người dùng xin gửi lại (GAP-SC-M01-008, quyết định đã xác nhận). | — |
| 12 `AuthController` | `RegisterResult` → `RegisterResponse` | — | `201 { email, nextStep: "VERIFY_EMAIL", emailSent }` |

### 3.2 Gửi lại email xác minh (A03)

| Thứ tự và owner | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `AuthController` | `emailVerificationService.resend(normalize(req.email()))` | — | — |
| 2 `EmailVerificationServiceImpl.resend` `@Transactional` | `user = userRepository.findByEmailIgnoreCaseForUpdate(email)` | Không có, hoặc `status != ACTIVE`, hoặc `verificationLevel != NONE`, thì ném. Công tắc tạm dừng không được kiểm (FR-M01-01.09). | `409 VERIFICATION_NOT_PENDING` *(đề xuất)*. |
| 3 | `now = clock.instant()`. `last = magicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDesc(user.getId(), EMAIL_VERIFICATION)` | `now < last.sentAt + 60 giây` thì ném. `retryAfterSeconds = ceil((last.sentAt + 60s − now) / 1s)`. | `429 RESEND_TOO_SOON` (E44.6). Không ghi gì, link cũ còn hiệu lực. |
| 4 | `link = issueLink(user, now)` | `invalidateActive` gán `is_used = true` cho link cũ chưa dùng. Tạo link mới như §3.1 bước 9. | — |
| 5 | `sendLinkEmail(user.getEmail(), link.rawToken())` **trong giao dịch** | SMTP lỗi thì ném `EmailDeliveryException`, dịch thành `BusinessException(EMAIL_SEND_FAILED)`. | `503 EMAIL_SEND_FAILED` *(đề xuất)*. Rollback: link cũ vẫn dùng được, không có link mới. Trạng thái `error` của SCR-M01-02. |
| 6 | Commit | Update link cũ, insert link mới. | `200 { email, sentAt: now, retryAfterSeconds: 60 }` (E8.3, E42.6, E43.6, E44.8) |

Hệ quả đã chấp nhận: nếu SMTP gửi được mà commit lỗi, người dùng nhận một link không có trong DB (`404 MAGIC_LINK_INVALID`), còn link cũ vẫn hợp lệ. Trong khi chờ SMTP, khóa hàng `users` của tài khoản đó bị giữ. Với quy mô MS1, điều này chấp nhận được.

### 3.3 Xác minh email (A04)

| Thứ tự và owner | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `AuthController` | `emailVerificationService.verify(req.token(), req.device())` | — | — |
| 2 `EmailVerificationServiceImpl.verify` `@Transactional` | `hash = tokenHasher.hash(rawToken)`. `userId = magicLinkRepository.findUserIdByTokenAndPurpose(hash, EMAIL_VERIFICATION)` | Không có thì ném. | `404 MAGIC_LINK_INVALID` *(đề xuất)*. |
| 3 | `user = userRepository.findByIdForUpdate(userId)`. `link = magicLinkRepository.findByTokenAndPurpose(hash, EMAIL_VERIFICATION)` | Khóa User trước để tuần tự hóa với lệnh gửi lại. Nạp link sau khi khóa. | — |
| 4 | `now = clock.instant()`. Kiểm `link.isUsed()` | Đã dùng mà `user.verificationLevel == NONE` thì link đã bị thay khi gửi lại (E9, E41). Đã dùng mà mức ≥ EMAIL_VERIFIED thì link đã dùng (E10, E40). | `409 MAGIC_LINK_SUPERSEDED` (+`email`) hoặc `409 MAGIC_LINK_USED`. Không ghi gì, mức không đổi. |
| 5 | `link.isExpired(now)`, tức `now > sentAt + 1 giờ` | Hết hạn thì ném. | `409 MAGIC_LINK_EXPIRED` (+`email`) (E8, E39). |
| 6 | Kiểm `user.status == ACTIVE && user.verificationLevel == NONE` | Mức đã lên EMAIL_VERIFIED mà link chưa dùng (tài khoản được liên kết Google trước đó, FR-M01-04.09) thì gọi `link.markUsed()` và trả lỗi đã dùng. Trạng thái khác ACTIVE thì `409 ACCOUNT_NOT_ACTIVE` *(chỉ triển khai)*. | `409 MAGIC_LINK_USED` |
| 7 | `link.markUsed()` → `setIsUsed(true)`. `user.verifyEmail()` → `setVerificationLevel(EMAIL_VERIFIED)` | Không kiểm công tắc tạm dừng (FR-M01-01.09). | — |
| 8 | `session = sessionService.open(user, device, now)` | S4: insert `login_sessions`, phát JWT. | — |
| 9 | Commit | Flush `magic_links`, `users`, insert `login_sessions`. | Lỗi thì rollback toàn bộ, link vẫn chưa dùng. |
| 10 `AuthController` | `refreshCookies.issue(session.rawRefreshToken())` | Chỉ đặt cookie sau khi service trả về (đã commit). | `200 AuthResponse { …, nextStep: "SETUP" }` (M6, E8.4, E42.8, E43.8) |

## 4. Sơ đồ tuần tự

### 4.1 Client — đăng ký và chờ xác minh

```mermaid
sequenceDiagram
    actor G as Guest
    participant R as RegisterPage
    participant V as VerifyEmailPage
    participant F as UserApi
    participant H as SharedApi
    participant AG as AppGate
    participant S as Server

    G->>R: Mở /register
    R->>F: useCurrentPolicy()
    F->>H: apiFetch("/policies/current")
    H->>S: GET /api/v1/policies/current
    S-->>H: 200 id, version
    H-->>R: policy
    opt Đọc chính sách
        G->>R: Bấm liên kết chính sách
        Note over R: Mở /policy ở tab mới, form giữ nguyên
    end
    G->>R: Nhập email, mật khẩu, đánh dấu đồng ý, bấm Tạo tài khoản
    R->>R: submitRegister() kiểm ở client
    break Lỗi ở client
        Note over R: fieldErrors email, password hoặc consent, không gọi server
    end
    R->>F: register(email, password, policy.id)
    F->>H: apiFetch("/auth/register", POST)
    H->>S: POST /api/v1/auth/register
    alt 201
        S-->>H: email, nextStep VERIFY_EMAIL, emailSent
        H-->>R: RegisterResponse
        Note over R: Lưu sessionStorage registerEmail, điều hướng /register/verify với state email
    else 400 VALIDATION_FAILED
        S-->>H: errors
        H-->>R: ApiError
        Note over R: fieldErrors theo errors[].field
    else 409 EMAIL_TAKEN
        S-->>H: problem+json
        H-->>R: ApiError
        Note over R: banner EMAIL_TAKEN, nút Đăng nhập và Quên mật khẩu
    else 409 POLICY_VERSION_CHANGED
        S-->>H: problem+json
        H-->>R: ApiError
        Note over R: Tải lại policy, bỏ đánh dấu đồng ý
    else 403 REGISTRATION_PAUSED
        S-->>H: problem+json
        H-->>R: ApiError
        Note over R: banner trạng thái paused
    else 503 MAINTENANCE
        S-->>H: problem+json
        H->>AG: onGlobalError(error)
        Note over AG: Hiện MaintenancePage
    end
    G->>V: Ở trang chờ, bấm Gửi lại email
    V->>F: resendVerification(pendingEmail)
    F->>H: apiFetch("/auth/register/resend", POST)
    H->>S: POST /api/v1/auth/register/resend
    alt 200
        S-->>H: email, sentAt, retryAfterSeconds
        H-->>V: ResendResponse
        Note over V: linkState resent, khóa nút 60 giây
    else 429 RESEND_TOO_SOON
        S-->>H: retryAfterSeconds
        H-->>V: ApiError
        Note over V: linkState tooSoon, khóa nút theo retryAfterSeconds
    else 503 EMAIL_SEND_FAILED
        S-->>H: problem+json
        H-->>V: ApiError
        Note over V: Trạng thái error, link cũ vẫn dùng được
    else 409 VERIFICATION_NOT_PENDING
        S-->>H: problem+json
        H-->>V: ApiError
        Note over V: Báo đã xác minh, lối sang Đăng nhập
    end
```

[![Tuần tự client của bước 1 và gửi lại email xác minh](diagrams/M01-01-fe-register-sequence.svg)](diagrams/M01-01-fe-register-sequence.svg)

### 4.2 Client — mở magic link

```mermaid
sequenceDiagram
    actor O as Chủ tài khoản
    participant V as VerifyEmailPage
    participant F as UserApi
    participant H as SharedApi
    participant Au as SharedAuth
    participant S as Server

    O->>V: Mở /verify-email?token=L1
    Note over V: mode link, verifyStarted chặn gọi lặp
    V->>F: verifyEmail(token)
    F->>H: apiFetch("/auth/verify-email", POST token, device)
    H->>S: POST /api/v1/auth/verify-email
    alt 200
        S-->>H: AuthResponse nextStep SETUP và Set-Cookie
        H-->>F: AuthResponse
        F->>Au: acceptAuthResponse(res)
        F-->>V: thành công
        Note over V: Xóa registerEmail, điều hướng /register/setup
    else 409 MAGIC_LINK_EXPIRED hoặc MAGIC_LINK_SUPERSEDED
        S-->>H: problem+json email
        H-->>V: ApiError
        Note over V: linkState expired, pendingEmail = extra.email, hiện Gửi lại
    else 409 MAGIC_LINK_USED
        S-->>H: problem+json
        H-->>V: ApiError
        Note over V: linkState used, lối sang Đăng nhập
    else 404 MAGIC_LINK_INVALID
        S-->>H: problem+json
        H-->>V: ApiError
        Note over V: linkState invalid
    end
```

[![Tuần tự client khi mở magic link xác minh](diagrams/M01-01-fe-verify-sequence.svg)](diagrams/M01-01-fe-verify-sequence.svg)

Bước 3 phía client dùng [sơ đồ chung](../M01_common/M01-00-common-detail.md#23-tuần-tự-client-của-bước-3).

### 4.3 Server — bước 1

```mermaid
sequenceDiagram
    participant C as AuthController
    participant A as AuthServiceImpl
    participant Gd as SignupGuard
    participant P as PolicyService
    participant UR as UserRepository
    participant U as User
    participant E as EmailVerificationService
    participant MR as MagicLinkRepository
    participant ML as MagicLink
    participant M as SmtpMailGateway

    C->>A: register(RegisterCommand)
    Note over A: Mở giao dịch bằng TransactionTemplate
    A->>Gd: assertSignupOpen()
    break Bảo trì hoặc tạm dừng đăng ký
        A-->>C: 503 MAINTENANCE hoặc 403 REGISTRATION_PAUSED, rollback
    end
    A->>P: requireCurrent(acceptedPolicyVersionId)
    P-->>A: PolicyVersion hiện hành
    A->>UR: existsByEmailIgnoreCase(email)
    break Email đã thuộc tài khoản
        A-->>C: 409 EMAIL_TAKEN, rollback
    end
    A->>U: registerWithEmail(email, passwordHash, now)
    U-->>A: user ACTIVE, NONE, USER
    A->>UR: save(user)
    A->>P: recordConsent(user, version, now)
    Note over P: PolicyConsent.of rồi PolicyConsentRepository.save
    A->>E: issueLink(user, now)
    E->>MR: invalidateActive(userId, EMAIL_VERIFICATION)
    E->>ML: issue(user, EMAIL_VERIFICATION, tokenHash, now)
    E->>MR: save(link)
    E-->>A: IssuedLink rawToken
    Note over A,MR: Commit, insert users, policy_consents, magic_links
    A->>E: sendLinkEmail(email, rawToken)
    E->>M: send(email, subject, text có link)
    alt Gửi được
        M-->>E: ok
    else Lỗi SMTP
        M-->>E: lỗi
        Note over A: emailSent = false, ghi log, tài khoản giữ nguyên
    end
    A-->>C: RegisterResult
    C-->>C: 201 RegisterResponse
```

[![Tuần tự server của bước 1 đăng ký bằng email](diagrams/M01-01-be-register-sequence.svg)](diagrams/M01-01-be-register-sequence.svg)

### 4.4 Server — gửi lại email xác minh

```mermaid
sequenceDiagram
    participant C as AuthController
    participant E as EmailVerificationServiceImpl
    participant UR as UserRepository
    participant MR as MagicLinkRepository
    participant ML as MagicLink
    participant M as SmtpMailGateway

    C->>E: resend(email)
    Note over E: Giao dịch @Transactional
    E->>UR: findByEmailIgnoreCaseForUpdate(email)
    UR-->>E: User đã khóa
    break Không có, không ACTIVE hoặc không còn NONE
        E-->>C: 409 VERIFICATION_NOT_PENDING
    end
    E->>MR: findTopByUserIdAndPurposeOrderBySentAtDesc(userId, EMAIL_VERIFICATION)
    MR-->>E: link mới nhất
    break Chưa đủ 60 giây từ sentAt
        E-->>C: 429 RESEND_TOO_SOON retryAfterSeconds
    end
    E->>MR: invalidateActive(userId, EMAIL_VERIFICATION)
    Note over MR: UPDATE is_used = true cho link cũ chưa dùng
    E->>ML: issue(user, EMAIL_VERIFICATION, tokenHash, now)
    E->>MR: save(newLink)
    E->>M: send(email, subject, text có link mới)
    alt Gửi được
        Note over E,MR: Commit, link cũ mất hiệu lực, link mới có hiệu lực
        E-->>C: ResendResult
        C-->>C: 200 ResendResponse
    else Lỗi SMTP
        Note over E,MR: Rollback, link cũ vẫn hiệu lực
        E-->>C: 503 EMAIL_SEND_FAILED
    end
```

[![Tuần tự server khi gửi lại email xác minh](diagrams/M01-01-be-resend-sequence.svg)](diagrams/M01-01-be-resend-sequence.svg)

### 4.5 Server — xác minh email

```mermaid
sequenceDiagram
    participant C as AuthController
    participant E as EmailVerificationServiceImpl
    participant MR as MagicLinkRepository
    participant UR as UserRepository
    participant ML as MagicLink
    participant U as User
    participant Ss as SessionService
    participant LR as LoginSessionRepository
    participant LS as LoginSession

    C->>E: verify(rawToken, device)
    Note over E: Giao dịch @Transactional, hash = TokenHasher.hash(rawToken)
    E->>MR: findUserIdByTokenAndPurpose(hash, EMAIL_VERIFICATION)
    break Không có link
        E-->>C: 404 MAGIC_LINK_INVALID
    end
    E->>UR: findByIdForUpdate(userId)
    UR-->>E: User đã khóa
    E->>MR: findByTokenAndPurpose(hash, EMAIL_VERIFICATION)
    MR-->>E: MagicLink
    break Link đã dùng
        E-->>C: 409 MAGIC_LINK_SUPERSEDED nếu user còn NONE, ngược lại 409 MAGIC_LINK_USED
    end
    E->>ML: isExpired(now)
    break now lớn hơn sentAt + 1 giờ
        E-->>C: 409 MAGIC_LINK_EXPIRED kèm email
    end
    E->>ML: markUsed()
    E->>U: verifyEmail()
    Note over U: NONE thành EMAIL_VERIFIED
    E->>Ss: open(user, device, now)
    Ss->>LS: open(user, device, refreshHash, now)
    Ss->>LR: save(session)
    Note over Ss: AccessTokenService.issue(userId, role, sessionId)
    Ss-->>E: IssuedSession
    Note over E,LR: Commit, flush magic_links và users, insert login_sessions
    E-->>C: AuthResult nextStep SETUP
    C-->>C: RefreshCookies.issue(rawRefreshToken), 200 AuthResponse
```

[![Tuần tự server khi xác minh email bằng magic link](diagrams/M01-01-be-verify-sequence.svg)](diagrams/M01-01-be-verify-sequence.svg)

Bước 3 phía server dùng [sơ đồ chung](../M01_common/M01-00-common-detail.md#24-tuần-tự-server-của-bước-3).

## 5. Kiểm tra, GAP và quyết định còn mở

### 5.1 Ca kiểm tra theo SC

| SC và sự kiện | Input | HTTP và mã | Dữ liệu lưu, hiệu ứng và UI |
|---|---|---|---|
| SC-M01-001 M3–M4 | `an.study@example.test`, `"  Mật khẩu 2026  "`, policy 2 | 201, `emailSent = true` | `users`: email chữ thường, `password` là chuỗi băm của chuỗi giữ nguyên khoảng trắng, ACTIVE/NONE/USER. Một dòng `policy_consents` (version 2, `agreed_at = now`). Một dòng `magic_links` EMAIL_VERIFICATION chưa dùng. SMTP nhận một email. UI chuyển `/register/verify`. |
| E1 | Không đánh dấu đồng ý | 400 `VALIDATION_FAILED` (`acceptedPolicyVersionId`) | Không có dòng mới. Client chặn trước. |
| E2 | email hoặc password rỗng | 400 `VALIDATION_FAILED` | Không ghi. |
| E3 | Email đã có | 409 `EMAIL_TAKEN` | Không ghi. Banner `error` của handoff. |
| E4 | `1234567`, `A`×65 | 400 `VALIDATION_FAILED` (`password`) | Không ghi. 8 và 64 ký tự (kể cả 64 ký tự có dấu) được nhận. |
| E5 | `REGISTRATION_PAUSED = ON` | 403 `REGISTRATION_PAUSED` | Không ghi. Banner `paused`. |
| E6 | `MAINTENANCE_MODE = ON` | 503 `MAINTENANCE` | Không ghi. AppGate hiện trang bảo trì. |
| E7 | Mở chính sách rồi gửi | 201 như M4 | Đọc chính sách không tạo dòng `policy_consents`. |
| M5–M6, E38 | Mở L1 lúc 09:10 (gửi 09:00) | 200 `nextStep = SETUP` + cookie | L1 `is_used = true`. User EMAIL_VERIFIED. Một dòng `login_sessions`. UI chuyển `/register/setup`. |
| E8, E39 | Mở L1 lúc 10:01 | 409 `MAGIC_LINK_EXPIRED`, `email` | Không đổi. UI `expired` có nút Gửi lại dùng `email`. |
| E9, E41 | Mở L1 sau khi L2 đã gửi | 409 `MAGIC_LINK_SUPERSEDED`, `email` | Không đổi. User vẫn NONE. |
| E10, E40 | Mở L1 lần hai | 409 `MAGIC_LINK_USED` | Không đổi mức, không phát phiên mới. |
| E42–E43 | Gửi lại lúc 09:02 (lần trước 09:00) | 200 | L1 `is_used = true`, L2 mới. Mở L2 thì 200. |
| E44.6 | Gửi lại lúc 09:00:45 | 429 `RESEND_TOO_SOON`, `retryAfterSeconds = 15` | Không ghi, L1 vẫn hiệu lực. |
| E44.8 | Gửi lại lúc 09:01:05 | 200 | Như E42. |
| FR-M01-01.09 | Tạm dừng bật sau bước 1, rồi resend và verify | 200 | Resend và verify không kiểm công tắc tạm dừng. |
| M7–M8, E11–E15, E27–E37, E33 | Bước 3 | Xem [S3](../M01_common/M01-00-common-detail.md#3-gap-giả-định-và-kiểm-tra-của-phần-chung) | |
| *Chỉ triển khai — §3.2* | SMTP lỗi khi resend | 503 `EMAIL_SEND_FAILED` | Rollback, L1 còn dùng được. |
| *Chỉ triển khai — §3.1* | SMTP lỗi ở bước 1 | 201 `emailSent = false` | Tài khoản và link vẫn lưu. UI trang chờ hiện trạng thái `error` và nút Gửi lại. |
| *Chỉ triển khai — §3.3* | Hai tab mở cùng link | Một 200, một 409 `MAGIC_LINK_USED` | Khóa hàng User tuần tự hóa. Chỉ một phiên được tạo. |

### 5.2 GAP và giả định

| Mã | Quyết định hoặc giả định | Hành vi bị ảnh hưởng |
|---|---|---|
| GAP-SC-M01-001 | Không có ô nhập lại mật khẩu. FR-M01-01 không nêu, canvas SCR-M01-01 chỉ có một ô mật khẩu. | Form bước 1. |
| GAP-SC-M01-002 | Phiên mở khi xác minh thành công (ARCH-001 §8.1). Bước 1 không mở phiên. | A04, S3. |
| GAP-SC-M01-004 | Link còn hiệu lực khi `now ≤ sentAt + 1 giờ`. Hết hiệu lực từ khi `now > sentAt + 1 giờ`. | A04. |
| GAP-SC-M01-008 | Bước 1 gửi email sau commit và báo `emailSent`. Gửi lại gửi trong giao dịch và rollback khi lỗi. | A02, A03. |
| A-06 | Lệnh gửi lại xác định tài khoản bằng `email`. Email lấy từ kết quả bước 1 hoặc từ thuộc tính `email` của lỗi link. Không có rủi ro dò email mới, vì E3 vốn đã báo email trùng. | A03. |
| A-07 | Email lưu sau khi trim và đổi chữ thường. Mật khẩu băm bằng Argon2id. | A02. |
| D1 | Bỏ link "Đổi email" trên SCR-M01-02 (không có nguồn FR/SC). | UI. Ghi cho bàn giao UI. |

### 5.3 Mâu thuẫn SC ↔ ARCH và đề xuất sửa nguồn

| Mã | SC hoặc nguồn | ARCH-001 | Tác động | Đề xuất sửa ARCH |
|---|---|---|---|---|
| C2 | SC-M01-001 E6, FR-M01-01.12 | §5.8 `register` chỉ chặn REGISTRATION_PAUSED. §5.7.3 kiểm bảo trì "sau khi xác thực". | Lệnh ẩn danh có thể tạo tài khoản trong khi bảo trì. | §5.8: `register` gọi `SignupGuard` kiểm cả MAINTENANCE_MODE (503). §5.7.3: nói rõ cổng bảo trì áp cho request ẩn danh, trừ các endpoint đăng nhập. |
| C3 | SC-M01-001 E8.2, E42.5 | §5.8 `resend(userId)` trên endpoint ẩn danh, trong khi bước 1 không mở phiên (§8.1). | Không xác định được tài khoản. | `resend(String email)`, body `{ email }`. Thêm mã `VERIFICATION_NOT_PENDING`, `EMAIL_SEND_FAILED`. |
| C5 | Checkout hiện tại | §5.1 gốc `com.ishare` | Lệch tên package. | Đổi ARCH sang `vn.ishare` theo skeleton. |
| C6 | SC-M01-001 E9, E41 | §5.8 chỉ có `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED` | Không phân biệt link bị thay với link đã dùng. | Thêm `MAGIC_LINK_SUPERSEDED`, `MAGIC_LINK_INVALID`, `POLICY_VERSION_CHANGED`, `REGISTRATION_PAUSED` vào §5.8 và §6.5. `verify(rawToken, device)` trả `AuthResult`. |
| DB-1 | BR-M01-05 (trùng không phân biệt hoa thường) | DB-M01 `users.username` UNIQUE phân biệt hoa thường | Đua ghi có thể tạo `An_12A1` và `an_12a1`. | Thêm unique index `lower(username)` trong migration chỉ mục. Email đã lưu chữ thường nên dùng UNIQUE hiện có. |

**Lỗi dữ liệu SC-M01-001 (đề xuất sửa SC, không chặn thiết kế):**

- E39.5 ghi mở lúc 09:10, còn E39.6 ghi 10:01.
- E42.8 ghi "L1 đã dùng", đúng ra là L2.
- E43.7 và E44.9 ghi mở L1, trong khi L1 đã bị L2 thay.
- E44.5, E44.6, E44.8 có ba mốc 09:01, "45 giây" và 09:01:05 không khớp nhau.

Ca kiểm thử dùng mốc trong bảng §5.1.

**Còn mở.** Chưa có quyết định nào chặn triển khai. Các mã lỗi đánh dấu *(đề xuất)* cần được đưa vào ARCH-001 §6.5 khi duyệt.
