<!-- [Vietnamese Doc] Chi tiết triển khai cho biến thể M01 — Đăng ký tài khoản bằng email. -->

# M01 — Đăng ký tài khoản bằng email — chi tiết triển khai

- **Biến thể đã xác nhận:** `M01_email-registration` — Đăng ký tài khoản mới bằng email và mật khẩu qua 3 bước (`SCR-M01-01` → `SCR-M01-02` → `SCR-M01-03`).
- **Tác nhân:** Guest (`ACT-001`) ở bước 1–2; chuyển ngữ cảnh sang Chủ tài khoản đã có phiên (`ACT-002`) ngay sau khi xác minh email thành công để thực hiện bước 3; dịch vụ SMTP bên ngoài (`ACT-005`) gửi magic link xác minh.
- **Kích hoạt:** Guest gửi biểu mẫu đăng ký email/mật khẩu kèm đồng ý Privacy Policy/ToS tại `/register`.
- **Phạm vi:** Tạo tài khoản email (`ACTIVE/USER/NONE`), lưu `PolicyConsent`, phát/gửi lại/xác minh `MagicLink` (hạn 1 giờ, gửi lại cách 60 giây, dùng 1 lần, link mới vô hiệu link cũ), mở `LoginSession`, và nối sang giai đoạn dùng chung bước 3 (`PUT /api/v1/me/setup`). Đọc chính sách (`/policy`) và bước 3 dùng chung tại [M01-00](../M01_common/detail.md).
- **Tiền điều kiện:** Thiết bị `P01` chưa có phiên đăng nhập; ở đường chuẩn `MAINTENANCE_MODE=OFF`, `REGISTRATION_PAUSED=OFF`, email chưa thuộc tài khoản nào.
- **Kết quả nghiệp vụ:** Tài khoản đạt `ACTIVE / USER / SETUP_COMPLETED`, mật khẩu băm được lưu (không cắt khoảng trắng), có bản ghi `PolicyConsent` đúng phiên bản hiện hành, email đã xác minh, `username` duy nhất không phân biệt hoa/thường (giữ nguyên hoa/thường khi hiển thị), `displayName` đã trim và `Profile` được tạo (tùy chọn `bio`, `gradeLevel`, `avatar`).
- **Baseline SC/US:** `SC-M01-001` (`M1–M8`, `E1–E15`, `E27–E44`); `UC-M01-020`, `UC-M01-001`, `UC-M01-002`, `UC-M01-016`, `UC-M01-003`, `UC-M01-013`.
- **Liên kết tài liệu:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

---

## Yêu cầu và hợp đồng thiết kế

### Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh / thay đổi trạng thái | Nguồn FR / BR / SC | Thao tác phân tích và endpoint HTTP |
|---|---|---|
| Nạp trạng thái `REGISTRATION_PAUSED` và `PolicyVersion` hiện hành | `FR-M01-01.04/08/14`, `SC-M01-001/M2, E5` | `A00` (`GET /api/v1/config/public`), `A10` (`GET /api/v1/policies/current`) |
| Đọc trang Privacy Policy/ToS không ghi đồng ý | `FR-M01-15.01..09`, `SC-M01-001/E7` | `A10` (`GET /api/v1/policies/current`) — xem [M01-00 S1](../M01_common/detail.md#giai-đoạn-dùng-chung-s1--đọc-trang-privacy-policytos-từ-điểm-đồng-ý-scr-m01-09) |
| Tạo tài khoản email `ACTIVE/USER/NONE` + `PolicyConsent` + `MagicLink` (1h) + gửi SMTP | `FR-M01-01.01..15`, `BR-M01-01..04`, `BR-M01-33`, `BR-M01-35`, `BR-M01-37`, `SC-M01-001/M3–M4, E1–E6` | `A01` (`POST /api/v1/auth/register`) |
| Gửi lại email xác minh (cách ≥60s từ `magic_links.sent_at`, vô hiệu link cũ, cho phép cả khi `REGISTRATION_PAUSED=ON`) | `FR-M01-02.04/05/07`, `FR-M01-01.09`, `BR-M01-11`, `BR-M01-33`, `BR-M01-38`, `SC-M01-001/E8.2–E8.3, E9.2–E9.3, E42–E44` | `A03` (`POST /api/v1/auth/register/resend`) |
| Mở magic link xác minh: nâng `NONE → EMAIL_VERIFIED`, đánh dấu `isUsed=true`, mở `LoginSession`, từ chối link quá 1h / đã dùng / bị thay | `FR-M01-02.01..03/06/07`, `BR-M01-10`, `BR-M01-38`, `SC-M01-001/M5–M6, E8–E10, E38–E41` | `A02` (`POST /api/v1/auth/verify-email`) |
| Hoàn tất bước 3 (`EMAIL_VERIFIED → SETUP_COMPLETED`), lưu `username`, `displayName`, tùy chọn `Profile` (`bio`, `gradeLevel`, `avatar`) | `FR-M01-03.01..14`, `FR-M02-03/04`, `SC-M01-001/M7–M8, E11–E15, E27–E37` | `A11` (`GET /api/v1/me`), `A12` (`PUT /api/v1/me/setup`) — xem [M01-00 S2](../M01_common/detail.md#giai-đoạn-dùng-chung-s2--thiết-lập-tài-khoản-bước-3-scr-m01-03) |

### Biểu đồ lớp Client

Biểu đồ lớp Client hợp nhất dưới đây thể hiện các trang tham gia biến thể email (`RegisterPage`, `VerifyEmailPage`, `AccountSetupPage` và liên kết sang `PolicyPage`), các component UI-KIT, thuộc tính hiển thị và trạng thái ẩn bên trong từng lớp, cùng lớp gọi API và phiên dùng chung.

```mermaid
classDiagram
    class RegisterPage {
        <<page SCR-M01-01>>
        +StepIndicator stepIndicator
        +InlineAlert pausedAlert
        +InlineAlert duplicateEmailAlert
        +GoogleButton googleButton
        +TextField emailField
        +TextField passwordField
        +Checkbox consentCheckbox
        +Link policyLink
        +Button submitButton
        +Link loginLink
        -string email
        -string password
        -boolean showPassword
        -boolean consentAccepted
        -Nullable~number~ policyVersionId
        -boolean isRegistrationPaused
        -Record~string,string~ fieldErrors
        -boolean emailTakenError
        +handleEmailSubmit() void
        +handleFieldChange(field: string, value: string) void
    }

    class VerifyEmailPage {
        <<page SCR-M01-02>>
        +StepIndicator stepIndicator
        +InlineAlert statusAlert
        +Button resendButton
        -Nullable~string~ pendingEmail
        -Nullable~string~ token
        -VerifyUiStatus verifyStatus
        -number cooldownSeconds
        -boolean verifiedRefGuard
        +runAutoVerify(token: string) void
        +handleResend() void
    }

    class AccountSetupPage {
        <<page SCR-M01-03>>
        +StepIndicator stepIndicator
        +AvatarUpload avatarUpload
        +TextField usernameField
        +TextField displayNameField
        +TextArea bioField
        +Select gradeLevelSelect
        +Button submitButton
        -string username
        -string displayName
        -string bio
        -Nullable~GradeLevel~ gradeLevel
        -Nullable~File~ avatarFile
        -Nullable~string~ avatarPreviewUrl
        -Record~string,string~ fieldErrors
        +handleSubmit() void
    }

    class PolicyPage {
        <<page SCR-M01-09>>
        +TableOfContents toc
        -Nullable~PolicyVersionResponse~ policy
    }

    class UserApi {
        <<feature api>>
        +getPublicConfig() Promise~PublicConfigMap~
        +getCurrentPolicy() Promise~PolicyVersionResponse~
        +register(input: RegisterInput) Promise~RegisterResponse~
        +resendVerification(email: string) Promise~ResendResponse~
        +verifyEmail(token: string, device: string) Promise~AuthResponse~
        +getMe() Promise~MeResponse~
        +completeSetup(input: SetupInput, avatar: Nullable~File~) Promise~SetupResponse~
    }

    class SharedApi {
        <<shared api>>
        +apiFetch(path: string, options: RequestOptions) Promise~T~
        +checkUpload(file: File, kinds: List~UploadKind~) Nullable~UploadErrorCode~
        +onGlobalError(listener: GlobalErrorListener) void
    }

    class SharedAuth {
        <<shared auth>>
        -Nullable~string~ accessToken
        -SessionState state
        +acceptAuthResponse(res: AuthResponse) void
        +updateSessionUser(patch: Partial~SessionUser~, nextStep: Nullable~OnboardingStep~) void
        +refreshOnce() Promise~boolean~
        +clearSession() void
        +useSession() SessionSnapshot
    }

    class AppGate {
        <<app guard>>
        -Gate gate
        +handleGlobalError(error: ApiError) void
    }

    RegisterPage ..> PolicyPage : mở /policy
    RegisterPage ..> VerifyEmailPage : 201 -> /register/verify
    VerifyEmailPage ..> AccountSetupPage : 200 -> /register/setup
    RegisterPage --> UserApi : usePublicConfig / useCurrentPolicy / useRegisterMutation
    VerifyEmailPage --> UserApi : useVerifyEmailMutation / useResendVerificationMutation / useMe
    VerifyEmailPage --> SharedAuth : acceptAuthResponse
    AccountSetupPage --> UserApi : useMe / useCompleteSetupMutation
    AccountSetupPage --> SharedAuth : updateSessionUser
    AccountSetupPage --> SharedApi : checkUpload
    PolicyPage --> UserApi : useCurrentPolicy
    UserApi --> SharedApi : apiFetch
    SharedApi --> SharedAuth : getToken / refreshOnce
    AppGate ..> SharedApi : onGlobalError
    AppGate --> SharedAuth : clearSession
```

[![Biểu đồ lớp Client cho biến thể Đăng ký tài khoản bằng email](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Biểu đồ lớp Server

Biểu đồ lớp Server hợp nhất bao phủ trọn vẹn biến thể email trên hai module `common` (tầng 1) và `user` (tầng 2), tuân thủ đúng 4 layer của `ARCH-001` §5.3 (`controller → service → repository → entity`), không có phụ thuộc ngược lên tầng cao.

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -FeatureSwitchService featureSwitchService
        -AccountGate accountGate
        -ProblemWriter problemWriter
        +doFilterInternal(req, res, chain) void
    }

    class PublicConfigController {
        <<common.controller>>
        +publicConfig() Map~ConfigSwitchName,Boolean~
    }

    class AuthController {
        <<user.controller>>
        +register(req: RegisterRequest) ResponseEntity~RegisterResponse~
        +resend(req: ResendVerificationRequest) ResponseEntity~ResendVerificationResponse~
        +verifyEmail(req: VerifyEmailRequest) ResponseEntity~AuthResponse~
    }

    class MeController {
        <<user.controller>>
        +me() MeResponse
        +completeSetup(data: SetupRequest, avatar: MultipartFile) SetupResponse
    }

    class PolicyController {
        <<user.controller>>
        +current() PolicyVersionResponse
    }

    note for PublicConfigController "GET /api/v1/config/public"
    note for AuthController "POST /api/v1/auth/register\nPOST /api/v1/auth/register/resend\nPOST /api/v1/auth/verify-email"
    note for MeController "GET /api/v1/me\nPUT /api/v1/me/setup"
    note for PolicyController "GET /api/v1/policies/current"

    class RefreshCookies {
        <<user.controller>>
        +issue(rawRefreshToken: String) ResponseCookie
        +clear() ResponseCookie
        +name() String
    }

    class FeatureSwitchService {
        <<interface common.service>>
        +isOn(name: ConfigSwitchName) boolean
        +snapshot() Map~ConfigSwitchName,Boolean~
    }

    class AccountGate {
        <<interface common.service>>
        +check(userId: long, sessionId: long, path: String) GateResult
        +evict(userId: long) void
    }

    class SmtpMailGateway {
        <<common.service>>
        +send(to: String, subject: String, text: String) void
    }

    class CloudinaryFileStorage {
        <<common.service>>
        +store(file: MultipartFile, policy: UploadPolicy, folder: String) StoredFile
        +delete(publicId: String) void
    }

    class AuthServiceImpl {
        <<user.service.impl>>
        -FeatureSwitchService switches
        -PolicyService policyService
        -EmailVerificationService emailVerificationService
        -UserRepository userRepository
        -PolicyConsentRepository policyConsentRepository
        -PasswordEncoder passwordEncoder
        -TransactionTemplate tx
        +register(cmd: RegisterCommand) RegisterResult
    }

    class EmailVerificationServiceImpl {
        <<user.service.impl>>
        -FeatureSwitchService switches
        -UserRepository userRepository
        -MagicLinkRepository magicLinkRepository
        -SessionService sessionService
        -AccountGate accountGate
        -TokenHasher tokenHasher
        -SmtpMailGateway mailGateway
        -TransactionTemplate tx
        -Clock clock
        +createLinkInTx(user: User, now: Instant) String
        +deliverVerificationEmail(email: String, rawToken: String) boolean
        +resend(email: String) ResendResult
        +verify(rawToken: String, device: String) AuthSessionResult
    }

    class SessionServiceImpl {
        <<user.service.impl>>
        -LoginSessionRepository sessionRepository
        -AccessTokenService accessTokenService
        -TokenHasher tokenHasher
        -Clock clock
        +open(user: User, device: String) IssuedSession
    }

    class AccessTokenServiceImpl {
        <<user.service.impl>>
        -JwtEncoder jwtEncoder
        -Clock clock
        +issue(userId: long, role: UserRole, sessionId: long) IssuedToken
    }

    class AccountServiceImpl {
        <<user.service.impl>>
        -UserRepository userRepository
        -ProfileRepository profileRepository
        -CloudinaryFileStorage fileStorage
        -AccountGate accountGate
        -TransactionTemplate tx
        +getCurrentAccount(userId: long) MeResponse
        +completeSetup(userId: long, cmd: SetupCommand, avatar: MultipartFile) SetupResult
    }

    class PolicyServiceImpl {
        <<user.service.impl>>
        -PolicyVersionRepository policyVersionRepository
        +current() PolicyVersion
        +requireCurrentVersion(versionId: long) PolicyVersion
    }

    class AccountGateImpl {
        <<user.service.impl>>
        -UserRepository userRepository
        -LoginSessionRepository sessionRepository
        -UserWarningStatusRepository warningStatusRepository
        -PolicyService policyService
        +check(userId: long, sessionId: long, path: String) GateResult
        +evict(userId: long) void
    }

    class TokenHasher {
        <<user.service>>
        +newOpaqueToken() String
        +hash(raw: String) String
    }

    class UserRepository {
        <<interface user.repository>>
        +existsByEmailIgnoreCase(email: String) boolean
        +findByEmailIgnoreCase(email: String) Optional~User~
        +existsByUsernameLower(usernameLower: String) boolean
        +findById(id: Long) Optional~User~
        +save(user: User) User
    }

    class MagicLinkRepository {
        <<interface user.repository>>
        +findByToken(tokenHash: String) Optional~MagicLink~
        +findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId: long, purpose: MagicLinkPurpose) Optional~MagicLink~
        +invalidateUnusedByUserAndPurpose(userId: long, purpose: MagicLinkPurpose) int
        +save(link: MagicLink) MagicLink
    }

    class LoginSessionRepository {
        <<interface user.repository>>
        +save(session: LoginSession) LoginSession
        +findByIdAndUserId(id: long, userId: long) Optional~LoginSession~
    }

    class PolicyVersionRepository {
        <<interface user.repository>>
        +findTopByOrderByReleasedAtDesc() Optional~PolicyVersion~
    }

    class PolicyConsentRepository {
        <<interface user.repository>>
        +save(consent: PolicyConsent) PolicyConsent
    }

    class ProfileRepository {
        <<interface user.repository>>
        +findByUserId(userId: long) Optional~Profile~
        +save(profile: Profile) Profile
    }

    class User {
        <<entity users>>
        -Long id
        -String email
        -String password
        -String username
        -String displayName
        -UserRole role
        -AccountStatus status
        -VerificationLevel verificationLevel
        -Instant createdAt
        +createEmailUser(email: String, passwordHash: String, now: Instant) User
        +markEmailVerified() void
        +completeSetup(username: String, displayName: String) void
    }

    class MagicLink {
        <<entity magic_links>>
        -Long id
        -User user
        -MagicLinkPurpose purpose
        -String token
        -Instant sentAt
        -boolean isUsed
        +createVerification(user: User, tokenHash: String, now: Instant) MagicLink
        +isExpired(now: Instant) boolean
        +markUsed() void
    }

    class LoginSession {
        <<entity login_sessions>>
        -Long id
        -User user
        -String device
        -Instant accessExpiresAt
        -String refreshToken
        -Instant refreshExpiresAt
        +create(user: User, device: String, refreshHash: String, now: Instant) LoginSession
    }

    class PolicyVersion {
        <<entity policy_versions>>
        -Long id
        -String version
        -String content
        -Instant releasedAt
    }

    class PolicyConsent {
        <<entity policy_consents>>
        -Long id
        -User user
        -PolicyVersion policyVersion
        -Instant agreedAt
        +create(user: User, version: PolicyVersion, now: Instant) PolicyConsent
    }

    class Profile {
        <<entity profiles>>
        -Long id
        -User user
        -String avatar
        -String bio
        -GradeLevel gradeLevel
        +create(user: User, avatar: String, bio: String, gradeLevel: GradeLevel) Profile
    }

    RequestGateFilter --> FeatureSwitchService
    RequestGateFilter --> AccountGate
    AccountGate <|.. AccountGateImpl
    PublicConfigController --> FeatureSwitchService
    AuthController --> AuthServiceImpl
    AuthController --> EmailVerificationServiceImpl
    AuthController --> RefreshCookies
    MeController --> AccountServiceImpl
    PolicyController --> PolicyServiceImpl

    AuthServiceImpl --> FeatureSwitchService
    AuthServiceImpl --> PolicyServiceImpl
    AuthServiceImpl --> EmailVerificationServiceImpl
    AuthServiceImpl --> UserRepository
    AuthServiceImpl --> PolicyConsentRepository

    EmailVerificationServiceImpl --> FeatureSwitchService
    EmailVerificationServiceImpl --> UserRepository
    EmailVerificationServiceImpl --> MagicLinkRepository
    EmailVerificationServiceImpl --> SessionServiceImpl
    EmailVerificationServiceImpl --> AccountGate
    EmailVerificationServiceImpl --> TokenHasher
    EmailVerificationServiceImpl --> SmtpMailGateway

    SessionServiceImpl --> LoginSessionRepository
    SessionServiceImpl --> AccessTokenServiceImpl
    SessionServiceImpl --> TokenHasher

    AccountServiceImpl --> UserRepository
    AccountServiceImpl --> ProfileRepository
    AccountServiceImpl --> CloudinaryFileStorage
    AccountServiceImpl --> AccountGate

    PolicyServiceImpl --> PolicyVersionRepository
    AccountGateImpl --> UserRepository
    AccountGateImpl --> LoginSessionRepository
    AccountGateImpl --> PolicyServiceImpl

    UserRepository ..> User
    MagicLinkRepository ..> MagicLink
    LoginSessionRepository ..> LoginSession
    PolicyVersionRepository ..> PolicyVersion
    PolicyConsentRepository ..> PolicyConsent
    ProfileRepository ..> Profile

    User "1" o-- "0..*" MagicLink : R-M01-01
    User "1" o-- "0..*" LoginSession : R-M01-03
    User "1" o-- "0..*" PolicyConsent : R-M01-04
    PolicyVersion "1" o-- "0..*" PolicyConsent : R-M01-05
    User "1" o-- "1" Profile : R-M01-09 / R-M02-01
```

[![Biểu đồ lớp Server hợp nhất cho biến thể Đăng ký tài khoản bằng email](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### Hợp đồng payload HTTP và lỗi (RFC 9457)

1. **`POST /api/v1/auth/register` (Bước 1 — tạo tài khoản email):**
   - Request JSON:
     ```json
     {
       "email": "an.study@example.test",
       "password": "  Mật khẩu 2026  ",
       "policyVersionId": 2
     }
     ```
   - Response `201 Created`:
     ```json
     {
       "email": "an.study@example.test",
       "verificationSentAt": "2026-11-06T02:00:00Z",
       "resendCooldownSeconds": 60,
       "verificationEmailSent": true
     }
     ```
   - Lỗi `400 VALIDATION_FAILED` (`application/problem+json`):
     ```json
     {
       "type": "about:blank",
       "title": "Dữ liệu gửi lên không hợp lệ",
       "status": 400,
       "detail": "Dữ liệu gửi lên không hợp lệ",
       "instance": "/api/v1/auth/register",
       "code": "VALIDATION_FAILED",
       "errors": [
         { "field": "password", "message": "Mật khẩu cần 8–64 ký tự." },
         { "field": "policyVersionId", "message": "Bạn cần đồng ý với Điều khoản để tạo tài khoản." }
       ]
     }
     ```
   - Lỗi `409 EMAIL_TAKEN` (`application/problem+json`):
     ```json
     {
       "type": "about:blank",
       "title": "Email này đã có tài khoản",
       "status": 409,
       "detail": "Email này đã có tài khoản",
       "instance": "/api/v1/auth/register",
       "code": "EMAIL_TAKEN"
     }
     ```
   - Lỗi `403 REGISTRATION_PAUSED` *(đề xuất bổ sung `UserErrorCode` theo §6.5 Q4 để FE chuyển sang trạng thái `paused`)* hoặc `503 MAINTENANCE` (`RequestGateFilter` trả về khi `MAINTENANCE_MODE=ON`).

2. **`POST /api/v1/auth/register/resend` (Bước 2 — gửi lại email xác minh):**
   - Request JSON: `{ "email": "an.study@example.test" }`
   - Response `200 OK`: `{ "sentAt": "2026-11-06T02:01:05Z", "resendCooldownSeconds": 60 }`
   - Lỗi `429 RATE_LIMITED` (kèm header `Retry-After: 15`):
     ```json
     {
       "type": "about:blank",
       "title": "Vui lòng chờ trước khi gửi lại email xác minh",
       "status": 429,
       "detail": "Mỗi lần gửi lại cách nhau ít nhất 60 giây.",
       "instance": "/api/v1/auth/register/resend",
       "code": "RATE_LIMITED",
       "retryAfterSeconds": 15
     }
     ```

3. **`POST /api/v1/auth/verify-email` (Bước 2 — xác minh magic link):**
   - Request JSON: `{ "token": "8xK2...opaque32bytes...", "device": "Mozilla/5.0 ..." }`
   - Response `200 OK` + Header `Set-Cookie: ISHARE_RT=<rawRefreshToken>; HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth; Max-Age=2592000`:
     ```json
     {
       "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
       "expiresAt": "2026-11-06T03:10:00Z",
       "user": {
         "id": 101,
         "username": null,
         "displayName": null,
         "avatarUrl": null,
         "role": "USER"
       },
       "nextStep": "SETUP"
     }
     ```
   - Lỗi `409 MAGIC_LINK_EXPIRED` (quá 1 giờ) và `409 MAGIC_LINK_USED` (phân biệt `reason: "USED"` với `reason: "REPLACED"` để FE hiển thị đúng `SCR-M01-02--used` so với `SCR-M01-02--replaced`):
     ```json
     {
       "type": "about:blank",
       "title": "Liên kết này không còn hiệu lực",
       "status": 409,
       "detail": "Bạn đã yêu cầu gửi lại nên liên kết cũ mất hiệu lực.",
       "instance": "/api/v1/auth/verify-email",
       "code": "MAGIC_LINK_USED",
       "reason": "REPLACED"
     }
     ```

---

## Thực thi theo thứ tự lời gọi

### Bảng thực thi chi tiết (Bước 1 tạo tài khoản, Bước 2 gửi lại và xác minh email)

> Giai đoạn bước 3 (`PUT /api/v1/me/setup`) dùng chung giữa hai biến thể; xem bảng thực thi 10 bước (gồm cả ca đua tranh `USERNAME_TAKEN` sau upload Cloudinary) tại [M01-00 — Bảng thực thi giai đoạn S2](../M01_common/detail.md#bảng-thực-thi-theo-thứ-tự-lời-gọi--giai-đoạn-s2-put-apiv1mesetup).

| Thứ tự và chủ sở hữu | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| **A1.** `RegisterPage` → `user/api.ts` | `handleEmailSubmit()` kiểm `email`, `password.length` (8–64, **không trim** — `FR-M01-01.11`), `consentAccepted === true`, `policyVersionId != null`; gọi `register({ email, password, policyVersionId })` → `apiFetch("/auth/register", { method: "POST", body })` | Nếu thiếu/sai phía client → gán `fieldErrors`, không gọi HTTP | Gửi `POST /api/v1/auth/register` |
| **A2.** `RequestGateFilter` | Kiểm `featureSwitchService.isOn(MAINTENANCE_MODE)` cho đường ẩn danh tạo tài khoản (`/api/v1/auth/register`) | Nếu `MAINTENANCE_MODE == ON` → `problemWriter.write(res, MAINTENANCE, ...)` (không đi vào controller, no write — `FR-M01-01.12`) | Cho qua tới `AuthController` khi bảo trì tắt |
| **A3.** `AuthController` → `AuthServiceImpl` | `register(@Valid RegisterRequest)` tạo `RegisterCommand(email.trim().toLowerCase(Locale.ROOT), req.password(), req.policyVersionId())` (chú ý: chỉ chuẩn hóa email, **giữ nguyên khoảng trắng của password**); gọi `authService.register(cmd)` | Ngoại lệ nghiệp vụ thoát khỏi `AuthController` được `@RestControllerAdvice` (`ApiExceptionHandler`) chuyển thành `application/problem+json` | Chờ `RegisterResult` |
| **A4.** `AuthServiceImpl` (ngoài TX, kiểm điều kiện) | Kiểm `switches.isOn(MAINTENANCE_MODE)` (phòng vệ), `switches.isOn(REGISTRATION_PAUSED)`, kiểm định dạng email, độ dài mật khẩu (`8 <= password.length() <= 64`, tính theo ký tự Java/Unicode theo `FR-M01-01.10`), gọi `policyService.requireCurrentVersion(policyVersionId)`, `userRepository.existsByEmailIgnoreCase(normalizedEmail)` | `REGISTRATION_PAUSED == ON` → `403 REGISTRATION_PAUSED` (no write). Lỗi định dạng/chính sách không khớp bản hiện hành → `400 VALIDATION_FAILED` (no write). Email đã tồn tại → `409 EMAIL_TAKEN` (no write). Băm mật khẩu `passwordEncoder.encode(cmd.password())` ngoài TX DB để tránh giữ kết nối DB trong khi BCrypt chạy | Tiếp tục bước A5 |
| **A5.** `AuthServiceImpl` (`TransactionTemplate`) | Lưu nguyên tử trong 1 TX:<br>1. `User u = User.createEmailUser(normalizedEmail, passwordHash, now)` (`status=ACTIVE`, `role=USER`, `verificationLevel=NONE`, `isRoot=false`, `totalPoints=0`) → `userRepository.save(u)`<br>2. `PolicyConsent c = PolicyConsent.create(u, policyVersion, now)` → `policyConsentRepository.save(c)`<br>3. `String rawToken = emailVerificationService.createLinkInTx(u, now)` (sinh 32 byte bằng `tokenHasher.newOpaqueToken()`, băm SHA-256 bằng `tokenHasher.hash(rawToken)`, tạo `MagicLink.createVerification(u, tokenHash, now)` với `purpose=EMAIL_VERIFICATION`, `isUsed=false`, gọi `magicLinkRepository.save(link)`) | **Ca lỗi A1 (đua tranh email đồng thời):** hai request dùng cùng `an.study@example.test` vượt qua bước A4 cùng lúc; `INSERT users` của request thứ hai đụng ràng buộc duy nhất `users.email` → `DataIntegrityViolationException` → Spring rollback toàn bộ TX (`users`, `policy_consents`, `magic_links` đều không ghi) → ném `BusinessException(EMAIL_TAKEN)` (`409`); `RegisterPage` hiện `SCR-M01-01--error` kèm nút `Đăng nhập` / `Quên mật khẩu` | Commit thành công 3 bảng `users`, `policy_consents`, `magic_links` |
| **A6.** `AuthServiceImpl` → `EmailVerificationServiceImpl` → `SmtpMailGateway` (**sau commit**) | Gọi `deliverVerificationEmail(normalizedEmail, rawToken)` dựng link `${frontendBaseUrl}/verify-email?token=${rawToken}` và gọi `smtpMailGateway.send(email, subject, body)` | **Sau commit:** nếu SMTP thành công → `verificationEmailSent = true`. Nếu SMTP ném `MailException` (`GAP-SC-M01-008`) → ghi log cảnh báo, đặt `verificationEmailSent = false` và vẫn trả `201 Created` để người dùng sang `/register/verify` bấm `"Gửi lại email"` (tránh kẹt ở `/register` với lỗi `EMAIL_TAKEN` vì tài khoản đã commit) — `(đề xuất thiết kế)` | `AuthController` trả `201 Created RegisterResponse`; `RegisterPage` lưu `pendingEmail` vào router state + `sessionStorage` và chuyển `/register/verify` |
| **B1.** `VerifyEmailPage` → `AuthController` (`POST /auth/register/resend`) | Người dùng bấm `"Gửi lại email"` → `resendVerification(pendingEmail)` → `AuthController.resend` → `emailVerificationService.resend(normalizedEmail)` | Kiểm `switches.isOn(MAINTENANCE_MODE)` (`503 MAINTENANCE`, no write). **Không** kiểm `REGISTRATION_PAUSED` (`FR-M01-01.09`). Tải `userRepository.findByEmailIgnoreCase(normalizedEmail)`: nếu trống hoặc `status != ACTIVE` hoặc `verificationLevel != NONE` → trả `200 ResendResult` không ghi DB và không gửi email (chống lộ tài khoản) | Tiếp tục bước B2 khi tài khoản là `ACTIVE + NONE` |
| **B2.** `EmailVerificationServiceImpl` (`TransactionTemplate`) | Trong TX: đọc `magicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(user.id, EMAIL_VERIFICATION)` | **Ca lỗi B1 (no-write rejection `429 RATE_LIMITED`):** `elapsed = Duration.between(latest.sentAt, now) < 60s` → tính `retryAfter = 60 - elapsed.getSeconds()`, ném `BusinessException(RATE_LIMITED).with("retryAfterSeconds", retryAfter)` (kèm header `Retry-After`). DB không ghi gì, link cũ `L1` giữ nguyên hiệu lực. FE cập nhật `cooldownSeconds = retryAfter` sang `SCR-M01-02--cooldown`.<br>**Nếu `elapsed >= 60s`:** gọi `magicLinkRepository.invalidateUnusedByUserAndPurpose(user.id, EMAIL_VERIFICATION)` (`UPDATE magic_links SET is_used = true WHERE ...`), tạo và lưu `MagicLink L2` mới (`sentAt = now`, `token = sha256(rawToken2)`), commit TX | Trả `rawToken2` và `sentAt` ra ngoài TX |
| **B3.** `EmailVerificationServiceImpl` → `SmtpMailGateway` (**sau commit**) | Gọi `smtpMailGateway.send(user.email, subject, bodyWithL2)` | **Ca lỗi B2 (committed non-2xx — `GAP-SC-M01-008`):** `L2` đã commit và `L1` đã bị vô hiệu ở bước B2, sau đó SMTP lỗi ném `MailException` → ném `BusinessException(SERVICE_UNAVAILABLE, "Chưa gửi lại được email xác minh")` (`503`). **Trạng thái lưu:** DB đã giữ `L2` với `sent_at = now` (cần chờ hết 60s hoặc xử lý ở tầng vận hành — ghi nhận mở theo `GAP-SC-M01-008`). **UI thấy:** `VerifyEmailPage` chuyển trạng thái `SCR-M01-02--error` (`InlineAlert danger` `"Hệ thống đang bận, vui lòng thử lại sau"`). **Mất kết nối sau commit:** nếu email đã gửi nhưng phản hồi HTTP rơi mạng, client báo lỗi mạng nhưng `L2` vẫn có hiệu lực trong hộp thư | Thành công: `200 OK ResendVerificationResponse`; `VerifyEmailPage` đặt `cooldownSeconds = 60` (`SCR-M01-02--cooldown`) |
| **C1.** `VerifyEmailPage` → `AuthController` (`POST /auth/verify-email`) | Chủ tài khoản bấm link trong email mở `/verify-email?token=…` → `VerifyEmailPage` mount gọi `verifyEmail(token, navigator.userAgent)` → `AuthController.verifyEmail` → `emailVerificationService.verify(rawToken, device)` | Kiểm `switches.isOn(MAINTENANCE_MODE)` (`503 MAINTENANCE`, no write). Băm `tokenHash = tokenHasher.hash(rawToken)` | Vào bước C2 |
| **C2.** `EmailVerificationServiceImpl` (`TransactionTemplate`) | Trong TX: `magicLinkRepository.findByToken(tokenHash)` (managed `MagicLink`, nạp `user` thuộc cùng TX); nếu không có → ném `409 MAGIC_LINK_USED` (`reason="USED"`, no write). Tải `latest = magicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(user.id, EMAIL_VERIFICATION)` | **Thứ tự kiểm (tất cả đều no-write rejection, giữ nguyên `user.verificationLevel`, không hạ về `NONE`):**<br>1. `latest.id != link.id` (có link mới hơn) → ném `409 MAGIC_LINK_USED` với `extra.reason = "REPLACED"` (`E9`, `E41`) → FE hiện `SCR-M01-02--replaced`.<br>2. `link.isUsed()` hoặc `user.verificationLevel != NONE` → ném `409 MAGIC_LINK_USED` với `extra.reason = "USED"` (`E10`, `E40`) → FE hiện `SCR-M01-02--used` kèm nút `"Đăng nhập"`.<br>3. `now.isAfter(link.sentAt.plus(Duration.ofHours(1)))` (`GAP-SC-M01-004`) → ném `409 MAGIC_LINK_EXPIRED` (`E8`, `E39`) → FE hiện `SCR-M01-02--expired`.<br>4. `user.status != ACTIVE` → ném `403 FORBIDDEN`. | Đủ điều kiện xác minh |
| **C3.** `EmailVerificationServiceImpl` → `MagicLink`, `User`, `SessionServiceImpl` (trong TX) | 1. Gọi `link.markUsed()` (`isUsed = true`)<br>2. Gọi `user.markEmailVerified()` (`verificationLevel = EMAIL_VERIFIED`)<br>3. Gọi `sessionService.open(user, device)` → sinh `rawRefreshToken`, lưu `LoginSession` (`refreshToken = sha256(rawRefreshToken)`, `accessExpiresAt = now + 1h`, `refreshExpiresAt = now + 30d`), gọi `accessTokenService.issue(user.id, user.role, session.id)` phát JWT HS256 1 giờ | Dirty-checking của JPA tự động flush UPDATE `magic_links(is_used=true)` và `users(verification_level='EMAIL_VERIFIED')` cùng INSERT `login_sessions` khi TX commit. Nếu lỗi DB → rollback toàn bộ (link vẫn chưa dùng, tài khoản vẫn `NONE`) | Commit TX thành công; sau commit gọi `accountGate.evict(user.id)` |
| **C4.** `AuthController` → `VerifyEmailPage` | `AuthController` gắn header `Set-Cookie` bằng `refreshCookies.issue(result.rawRefreshToken())` và trả `200 OK AuthResponse` (`nextStep = "SETUP"`) | `VerifyEmailPage` gọi `acceptAuthResponse(res)` (`shared/auth.ts`), xóa `sessionStorage("ishare:pendingVerifyEmail")`, chuyển hướng sang `/register/setup` (`SCR-M01-03`). **Mất kết nối sau commit:** DB đã nâng `EMAIL_VERIFIED` và `L1` đã dùng; nếu mở lại `L1` sẽ thấy `SCR-M01-02--used` với nút `"Đăng nhập"`, đăng nhập xong cổng `ONBOARDING_REQUIRED (step="SETUP")` đưa thẳng tới `/register/setup` | Chuyển sang bước 3 (`AccountSetupPage`) |

---

## Sơ đồ tuần tự

### Sơ đồ tuần tự Client

#### Bước 1 & Bước 2 — Đăng ký email, gửi lại và xác minh email (`SCR-M01-01` → `SCR-M01-02`)

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Guest (ACT-001)
    participant Reg as RegisterPage
    participant Policy as PolicyPage
    participant Verify as VerifyEmailPage
    participant Api as user/api.ts
    participant Fetch as shared/api.ts
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    Guest->>Reg: Mở /register
    Reg->>Api: getPublicConfig() và getCurrentPolicy()
    Api->>Fetch: GET /config/public và GET /policies/current
    Fetch->>Server: GET /api/v1/config/public & /policies/current
    Server-->>Fetch: 200 { REGISTRATION_PAUSED, MAINTENANCE_MODE } & { id, version }
    Fetch-->>Reg: Cập nhật isRegistrationPaused, policyVersionId

    alt REGISTRATION_PAUSED == true
        Reg-->>Guest: Hiện InlineAlert tạm dừng, khóa form (SCR-M01-01--paused)
    else Cho phép đăng ký
        opt Guest chọn đọc chính sách trước khi đồng ý (E7)
            Guest->>Reg: Bấm liên kết "Điều khoản và Chính sách quyền riêng tư"
            Reg->>Policy: Mở /policy ở tab mới (giữ nguyên dữ liệu đang nhập)
            Policy->>Server: GET /api/v1/policies/current
            Server-->>Policy: 200 PolicyVersionResponse (không ghi đồng ý)
            Policy-->>Guest: Hiển thị trang chính sách (SCR-M01-09)
        end

        Guest->>Reg: Nhập email, mật khẩu (giữ khoảng trắng), đánh dấu đồng ý và bấm "Tạo tài khoản"
        Reg->>Reg: Kiểm tra nhanh phía client (email, độ dài 8-64, consentAccepted)
        alt Lỗi validation cục bộ (E1, E2, E4)
            Reg-->>Guest: Hiện lỗi cạnh từng ô, giữ nguyên giá trị đã nhập (SCR-M01-01--validation)
        else Hợp lệ cục bộ
            Reg->>Api: register({ email, password, policyVersionId })
            Api->>Fetch: apiFetch("/auth/register", { method: "POST", body })
            Fetch->>Server: POST /api/v1/auth/register
            alt 201 Created (M4)
                Server-->>Fetch: 201 { email, verificationSentAt, resendCooldownSeconds: 60 }
                Fetch-->>Reg: Trả RegisterResponse
                Reg->>Verify: Lưu pendingEmail vào state/sessionStorage, chuyển /register/verify
                Verify-->>Guest: Hiện SCR-M01-02--cooldown (nút "Gửi lại sau 60 giây")
            else 409 EMAIL_TAKEN (E3)
                Server-->>Fetch: 409 ProblemDetail { code: "EMAIL_TAKEN" }
                Fetch-->>Reg: ApiError (handled locally)
                Reg-->>Guest: Hiện InlineAlert đỏ kèm nút "Đăng nhập" và "Quên mật khẩu" (SCR-M01-01--error)
            else 400 VALIDATION_FAILED / 403 REGISTRATION_PAUSED
                Server-->>Fetch: 400 / 403 ProblemDetail
                Fetch-->>Reg: ApiError (handled locally)
                Reg-->>Guest: Hiện fieldErrors hoặc trạng thái paused
            else 503 MAINTENANCE (E6)
                Server-->>Fetch: 503 ProblemDetail { code: "MAINTENANCE" }
                Fetch->>Gate: emitGlobal(ApiError)
                Gate-->>Guest: Hiển thị MaintenancePage (SCR-SHARED-03)
            end
        end
    end

    opt Chủ tài khoản yêu cầu gửi lại email xác minh (E42, E43, E44)
        Guest->>Verify: Bấm "Gửi lại email"
        Verify->>Api: resendVerification(pendingEmail)
        Api->>Fetch: POST /api/v1/auth/register/resend { email }
        Fetch->>Server: POST /api/v1/auth/register/resend
        alt 200 OK (đủ 60 giây)
            Server-->>Fetch: 200 { sentAt, resendCooldownSeconds: 60 }
            Fetch-->>Verify: Đặt cooldownSeconds = 60
            Verify-->>Guest: Hiện SCR-M01-02--cooldown (link cũ mất hiệu lực)
        else 429 RATE_LIMITED (chưa đủ 60 giây - E44)
            Server-->>Fetch: 429 ProblemDetail { code: "RATE_LIMITED", retryAfterSeconds }
            Fetch-->>Verify: ApiError (handled locally)
            Verify-->>Guest: Khóa nút "Gửi lại sau {retryAfterSeconds} giây"
        else 503 lỗi gửi email (GAP-SC-M01-008)
            Server-->>Fetch: 503 ProblemDetail
            Fetch-->>Verify: ApiError (handled locally)
            Verify-->>Guest: Hiện SCR-M01-02--error ("Hệ thống đang bận, vui lòng thử lại sau")
        end
    end

    Guest->>Verify: Mở magic link từ hộp thư (/verify-email?token=...)
    Verify->>Api: verifyEmail(token, navigator.userAgent)
    Api->>Fetch: POST /api/v1/auth/verify-email { token, device }
    Fetch->>Server: POST /api/v1/auth/verify-email
    alt 200 OK AuthResponse (M6, E38)
        Server-->>Fetch: 200 { accessToken, user, nextStep: "SETUP" } + Set-Cookie ISHARE_RT
        Fetch-->>Verify: Trả AuthResponse
        Verify->>Auth: acceptAuthResponse(res)
        Verify-->>Guest: Chuyển hướng sang /register/setup (SCR-M01-03)
    else 409 MAGIC_LINK_EXPIRED (E8, E39)
        Server-->>Fetch: 409 ProblemDetail { code: "MAGIC_LINK_EXPIRED" }
        Fetch-->>Verify: ApiError
        Verify-->>Guest: Hiện SCR-M01-02--expired + nút "Gửi lại email"
    else 409 MAGIC_LINK_USED (reason == REPLACED - E9, E41)
        Server-->>Fetch: 409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "REPLACED" }
        Fetch-->>Verify: ApiError
        Verify-->>Guest: Hiện SCR-M01-02--replaced (cảnh báo link cũ không còn hiệu lực)
    else 409 MAGIC_LINK_USED (reason == USED - E10, E40)
        Server-->>Fetch: 409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "USED" }
        Fetch-->>Verify: ApiError
        Verify-->>Guest: Hiện SCR-M01-02--used kèm nút "Đăng nhập"
    end
```

[![Sơ đồ tuần tự Client cho Bước 1 và Bước 2 Đăng ký email](diagrams/email-client-sequence.svg)](diagrams/email-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Guest (ACT-001)` → `RegisterPage` — `Mở /register`
2. `RegisterPage` → `user/api.ts` — `getPublicConfig() và getCurrentPolicy()`
3. `user/api.ts` → `shared/api.ts` — `GET /config/public và GET /policies/current`
4. `shared/api.ts` → `Server (/api/v1)` — `GET /api/v1/config/public & /policies/current`
5. `Server (/api/v1)` → `shared/api.ts` — `200 { REGISTRATION_PAUSED, MAINTENANCE_MODE } & { id, version }`
6. `shared/api.ts` → `RegisterPage` — `Cập nhật isRegistrationPaused, policyVersionId`
7. `RegisterPage` → `Guest (ACT-001)` — `Hiện InlineAlert tạm dừng, khóa form (SCR-M01-01--paused)` · Nhánh `REGISTRATION_PAUSED == true`
8. `Guest (ACT-001)` → `RegisterPage` — `Bấm liên kết "Điều khoản và Chính sách quyền riêng tư"` · Nhánh `Cho phép đăng ký` → `Guest chọn đọc chính sách trước khi đồng ý (E7)`
9. `RegisterPage` → `PolicyPage` — `Mở /policy ở tab mới (giữ nguyên dữ liệu đang nhập)`
10. `PolicyPage` → `Server (/api/v1)` — `GET /api/v1/policies/current`
11. `Server (/api/v1)` → `PolicyPage` — `200 PolicyVersionResponse (không ghi đồng ý)`
12. `PolicyPage` → `Guest (ACT-001)` — `Hiển thị trang chính sách (SCR-M01-09)`
13. `Guest (ACT-001)` → `RegisterPage` — `Nhập email, mật khẩu (giữ khoảng trắng), đánh dấu đồng ý và bấm "Tạo tài khoản"` · Nhánh `Cho phép đăng ký`
14. `RegisterPage` → `RegisterPage` — `Kiểm tra nhanh phía client (email, độ dài 8-64, consentAccepted)`
15. `RegisterPage` → `Guest (ACT-001)` — `Hiện lỗi cạnh từng ô, giữ nguyên giá trị đã nhập (SCR-M01-01--validation)` · Nhánh `Cho phép đăng ký` → `Lỗi validation cục bộ (E1, E2, E4)`
16. `RegisterPage` → `user/api.ts` — `register({ email, password, policyVersionId })` · Nhánh `Cho phép đăng ký` → `Hợp lệ cục bộ`
17. `user/api.ts` → `shared/api.ts` — `apiFetch("/auth/register", { method: "POST", body })`
18. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/register`
19. `Server (/api/v1)` → `shared/api.ts` — `201 { email, verificationSentAt, resendCooldownSeconds: 60 }` · Nhánh `Cho phép đăng ký` → `Hợp lệ cục bộ` → `201 Created (M4)`
20. `shared/api.ts` → `RegisterPage` — `Trả RegisterResponse`
21. `RegisterPage` → `VerifyEmailPage` — `Lưu pendingEmail vào state/sessionStorage, chuyển /register/verify`
22. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--cooldown (nút "Gửi lại sau 60 giây")`
23. `Server (/api/v1)` → `shared/api.ts` — `409 ProblemDetail { code: "EMAIL_TAKEN" }` · Nhánh `Cho phép đăng ký` → `Hợp lệ cục bộ` → `409 EMAIL_TAKEN (E3)`
24. `shared/api.ts` → `RegisterPage` — `ApiError (handled locally)`
25. `RegisterPage` → `Guest (ACT-001)` — `Hiện InlineAlert đỏ kèm nút "Đăng nhập" và "Quên mật khẩu" (SCR-M01-01--error)`
26. `Server (/api/v1)` → `shared/api.ts` — `400 / 403 ProblemDetail` · Nhánh `Cho phép đăng ký` → `Hợp lệ cục bộ` → `400 VALIDATION_FAILED / 403 REGISTRATION_PAUSED`
27. `shared/api.ts` → `RegisterPage` — `ApiError (handled locally)`
28. `RegisterPage` → `Guest (ACT-001)` — `Hiện fieldErrors hoặc trạng thái paused`
29. `Server (/api/v1)` → `shared/api.ts` — `503 ProblemDetail { code: "MAINTENANCE" }` · Nhánh `Cho phép đăng ký` → `Hợp lệ cục bộ` → `503 MAINTENANCE (E6)`
30. `shared/api.ts` → `AppGate` — `emitGlobal(ApiError)`
31. `AppGate` → `Guest (ACT-001)` — `Hiển thị MaintenancePage (SCR-SHARED-03)`
32. `Guest (ACT-001)` → `VerifyEmailPage` — `Bấm "Gửi lại email"` · Nhánh `Chủ tài khoản yêu cầu gửi lại email xác minh (E42, E43, E44)`
33. `VerifyEmailPage` → `user/api.ts` — `resendVerification(pendingEmail)`
34. `user/api.ts` → `shared/api.ts` — `POST /api/v1/auth/register/resend { email }`
35. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/register/resend`
36. `Server (/api/v1)` → `shared/api.ts` — `200 { sentAt, resendCooldownSeconds: 60 }` · Nhánh `Chủ tài khoản yêu cầu gửi lại email xác minh (E42, E43, E44)` → `200 OK (đủ 60 giây)`
37. `shared/api.ts` → `VerifyEmailPage` — `Đặt cooldownSeconds = 60`
38. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--cooldown (link cũ mất hiệu lực)`
39. `Server (/api/v1)` → `shared/api.ts` — `429 ProblemDetail { code: "RATE_LIMITED", retryAfterSeconds }` · Nhánh `Chủ tài khoản yêu cầu gửi lại email xác minh (E42, E43, E44)` → `429 RATE_LIMITED (chưa đủ 60 giây - E44)`
40. `shared/api.ts` → `VerifyEmailPage` — `ApiError (handled locally)`
41. `VerifyEmailPage` → `Guest (ACT-001)` — `Khóa nút "Gửi lại sau {retryAfterSeconds} giây"`
42. `Server (/api/v1)` → `shared/api.ts` — `503 ProblemDetail` · Nhánh `Chủ tài khoản yêu cầu gửi lại email xác minh (E42, E43, E44)` → `503 lỗi gửi email (GAP-SC-M01-008)`
43. `shared/api.ts` → `VerifyEmailPage` — `ApiError (handled locally)`
44. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--error ("Hệ thống đang bận, vui lòng thử lại sau")`
45. `Guest (ACT-001)` → `VerifyEmailPage` — `Mở magic link từ hộp thư (/verify-email?token=...)`
46. `VerifyEmailPage` → `user/api.ts` — `verifyEmail(token, navigator.userAgent)`
47. `user/api.ts` → `shared/api.ts` — `POST /api/v1/auth/verify-email { token, device }`
48. `shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/verify-email`
49. `Server (/api/v1)` → `shared/api.ts` — `200 { accessToken, user, nextStep: "SETUP" } + Set-Cookie ISHARE_RT` · Nhánh `200 OK AuthResponse (M6, E38)`
50. `shared/api.ts` → `VerifyEmailPage` — `Trả AuthResponse`
51. `VerifyEmailPage` → `shared/auth.ts` — `acceptAuthResponse(res)`
52. `VerifyEmailPage` → `Guest (ACT-001)` — `Chuyển hướng sang /register/setup (SCR-M01-03)`
53. `Server (/api/v1)` → `shared/api.ts` — `409 ProblemDetail { code: "MAGIC_LINK_EXPIRED" }` · Nhánh `409 MAGIC_LINK_EXPIRED (E8, E39)`
54. `shared/api.ts` → `VerifyEmailPage` — `ApiError`
55. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--expired + nút "Gửi lại email"`
56. `Server (/api/v1)` → `shared/api.ts` — `409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "REPLACED" }` · Nhánh `409 MAGIC_LINK_USED (reason == REPLACED - E9, E41)`
57. `shared/api.ts` → `VerifyEmailPage` — `ApiError`
58. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--replaced (cảnh báo link cũ không còn hiệu lực)`
59. `Server (/api/v1)` → `shared/api.ts` — `409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "USED" }` · Nhánh `409 MAGIC_LINK_USED (reason == USED - E10, E40)`
60. `shared/api.ts` → `VerifyEmailPage` — `ApiError`
61. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--used kèm nút "Đăng nhập"`

<!-- sequence-steps:end -->

#### Bước 3 — Thiết lập tài khoản dùng chung (`SCR-M01-03`)

Sơ đồ tuần tự Client cho bước 3 (`PUT /api/v1/me/setup`) được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Client bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-client-cho-bước-3-scr-m01-03):

[![Sơ đồ tuần tự Client dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-client-sequence.svg)](../M01_common/diagrams/setup-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Chủ tài khoản (ACT-002)` → `AccountSetupPage` — `Mở /register/setup`
2. `AccountSetupPage` → `user/api.ts` — `useMe() -> getMe()`
3. `user/api.ts` → `shared/api.ts (apiFetch)` — `apiFetch("/me", { method: "GET" })`
4. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `GET /api/v1/me (Bearer accessToken)`
5. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `200 MeResponse { verificationLevel, displayName, ... }`
6. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Trả MeResponse`
7. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Chuyển hướng /register/verify (FR-M01-03.08)` · Nhánh `verificationLevel == NONE`
8. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Chuyển hướng / (đã hoàn tất)` · Nhánh `verificationLevel == SETUP_COMPLETED`
9. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiển thị form bước 3, điền sẵn displayName nếu có (từ Google)` · Nhánh `verificationLevel == EMAIL_VERIFIED`
10. `Chủ tài khoản (ACT-002)` → `AvatarUpload` — `Chọn tệp ảnh avatar` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn`
11. `AvatarUpload` → `shared/api.ts (apiFetch)` — `checkUpload(file, ["image"])`
12. `shared/api.ts (apiFetch)` → `AvatarUpload` — `"FILE_TYPE_NOT_ALLOWED" | "FILE_TOO_LARGE"` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn` → `Sai định dạng (kể cả GIF) hoặc > 5 MB`
13. `AvatarUpload` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới AvatarUpload, không gắn tệp`
14. `shared/api.ts (apiFetch)` → `AvatarUpload` — `null` · Nhánh `Chủ tài khoản chọn ảnh đại diện tùy chọn` → `Hợp lệ (JPEG/PNG/WebP <= 5 MB)`
15. `AvatarUpload` → `AccountSetupPage` — `onChange(file) -> lưu avatarFile, tạo preview tròn`
16. `Chủ tài khoản (ACT-002)` → `AccountSetupPage` — `Nhập username, displayName, tùy chọn bio/gradeLevel rồi bấm "Hoàn tất"`
17. `AccountSetupPage` → `AccountSetupPage` — `Kiểm tra nhanh phía client, đóng gói FormData(data, avatar?)`
18. `AccountSetupPage` → `user/api.ts` — `completeSetup(input, avatarFile)`
19. `user/api.ts` → `shared/api.ts (apiFetch)` — `apiFetch("/me/setup", { method: "PUT", body: formData })`
20. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `PUT /api/v1/me/setup (multipart/form-data, Bearer)`
21. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `401 ProblemDetail { code: "TOKEN_EXPIRED" }` · Nhánh `Access token hết hạn (401 TOKEN_EXPIRED)`
22. `shared/api.ts (apiFetch)` → `shared/auth.ts` — `refreshOnce() (navigator.locks "ishare-refresh")`
23. `shared/auth.ts` → `Server (/api/v1)` — `POST /api/v1/auth/refresh (Cookie ISHARE_RT)`
24. `Server (/api/v1)` → `shared/auth.ts` — `200 AuthResponse + Set-Cookie mới`
25. `shared/api.ts (apiFetch)` → `Server (/api/v1)` — `Gửi lại PUT /api/v1/me/setup với accessToken mới`
26. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `200 { username, displayName, avatarUrl, verificationLevel: "SETUP_COMPLETED" }` · Nhánh `200 OK (SetupResponse)`
27. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Trả SetupResponse`
28. `AccountSetupPage` → `shared/auth.ts` — `updateSessionUser({ username, displayName, avatarUrl }, null)`
29. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Điều hướng sang / (SCR-M14-01)`
30. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `400 ProblemDetail { code: "VALIDATION_FAILED", errors[] }` · Nhánh `400 VALIDATION_FAILED`
31. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
32. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới từng ô theo errors[].field, giữ nguyên giá trị đã nhập`
33. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `409 ProblemDetail { code: "USERNAME_TAKEN" }` · Nhánh `409 USERNAME_TAKEN`
34. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
35. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới ô Username ("Username đã có người dùng")`
36. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `413 ProblemDetail { code: "PAYLOAD_TOO_LARGE", maxBytes }` · Nhánh `413 PAYLOAD_TOO_LARGE`
37. `shared/api.ts (apiFetch)` → `AccountSetupPage` — `Ném ApiError (handled locally)`
38. `AccountSetupPage` → `Chủ tài khoản (ACT-002)` — `Hiện lỗi dưới AvatarUpload ("Ảnh tối đa 5 MB")`
39. `Server (/api/v1)` → `shared/api.ts (apiFetch)` — `403 / 503 / 401 ProblemDetail` · Nhánh `403 ONBOARDING_REQUIRED / 503 MAINTENANCE / 401 UNAUTHENTICATED`
40. `shared/api.ts (apiFetch)` → `AppGate` — `emitGlobal(ApiError)`
41. `AppGate` → `Chủ tài khoản (ACT-002)` — `Chuyển /register/verify, MaintenancePage hoặc /login?next=/register/setup`

<!-- sequence-steps:end -->

---

### Sơ đồ tuần tự Server

#### Bước 1 & Bước 2 — `POST /auth/register`, `POST /auth/register/resend` và `POST /auth/verify-email`

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant Filter as RequestGateFilter
    participant Ctrl as AuthController
    participant AuthSvc as AuthServiceImpl
    participant VerifySvc as EmailVerificationServiceImpl
    participant PolicySvc as PolicyServiceImpl
    participant UserRepo as UserRepository
    participant LinkRepo as MagicLinkRepository
    participant ConsentRepo as PolicyConsentRepository
    participant SessSvc as SessionServiceImpl
    participant Mail as SmtpMailGateway

    Note over Client,Mail: Luồng 1 - Bước 1 Đăng ký bằng email (POST /api/v1/auth/register)
    Client->>Filter: POST /api/v1/auth/register { email, password, policyVersionId }
    alt MAINTENANCE_MODE == ON (E6)
        Filter-->>Client: 503 MAINTENANCE (no write)
    else Bảo trì tắt
        Filter->>Ctrl: register(RegisterRequest)
        Ctrl->>AuthSvc: register(RegisterCommand)
        AuthSvc->>AuthSvc: Kiểm REGISTRATION_PAUSED, email, password 8-64 (không trim)
        AuthSvc->>PolicySvc: requireCurrentVersion(policyVersionId)
        PolicySvc-->>AuthSvc: PolicyVersion
        AuthSvc->>UserRepo: existsByEmailIgnoreCase(email)
        UserRepo-->>AuthSvc: boolean exists
        alt Vi phạm công tắc / validation / email trùng (E1-E5)
            Note over Ctrl,AuthSvc: Ném BusinessException -> ApiExceptionHandler ánh xạ ProblemDetail
            AuthSvc-->>Client: 403 REGISTRATION_PAUSED / 400 VALIDATION_FAILED / 409 EMAIL_TAKEN (no write)
        else Hợp lệ
            Note over AuthSvc: Băm mật khẩu bằng PasswordEncoder ngoài TX, rồi mở TransactionTemplate
            AuthSvc->>UserRepo: save(User.createEmailUser(email, hash, now))
            UserRepo-->>AuthSvc: User (ACTIVE, USER, NONE)
            AuthSvc->>ConsentRepo: save(PolicyConsent.create(user, policyVersion, now))
            ConsentRepo-->>AuthSvc: PolicyConsent
            AuthSvc->>VerifySvc: createLinkInTx(user, now)
            VerifySvc->>LinkRepo: save(MagicLink.createVerification(user, sha256(rawToken), now))
            LinkRepo-->>VerifySvc: MagicLink (L1, isUsed=false)
            Note over AuthSvc: Commit giao dịch DB (rollback nếu đua tranh email UNIQUE -> 409 EMAIL_TAKEN)
            AuthSvc->>VerifySvc: deliverVerificationEmail(email, rawToken) (sau commit)
            VerifySvc->>Mail: send(email, subject, verifyLink)
            Mail-->>VerifySvc: Hoàn tất (hoặc bắt MailException -> verificationEmailSent=false)
            AuthSvc-->>Ctrl: RegisterResult
            Ctrl-->>Client: 201 Created RegisterResponse
        end
    end

    Note over Client,Mail: Luồng 2 - Gửi lại email xác minh (POST /api/v1/auth/register/resend)
    Client->>Ctrl: POST /api/v1/auth/register/resend { email }
    Ctrl->>VerifySvc: resend(email)
    VerifySvc->>UserRepo: findByEmailIgnoreCase(email)
    UserRepo-->>VerifySvc: Optional~User~ (managed entity)
    opt Tài khoản ACTIVE và verificationLevel == NONE
        Note over VerifySvc: Mở TransactionTemplate (không bị chặn bởi REGISTRATION_PAUSED)
        VerifySvc->>LinkRepo: findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)
        LinkRepo-->>VerifySvc: Optional~MagicLink~ (L1)
        alt now - L1.sentAt < 60 giây (E44)
            VerifySvc-->>Client: 429 RATE_LIMITED + Retry-After + retryAfterSeconds (no write)
        else Đủ 60 giây (E42, E43)
            VerifySvc->>LinkRepo: invalidateUnusedByUserAndPurpose(userId, EMAIL_VERIFICATION)
            VerifySvc->>LinkRepo: save(MagicLink.createVerification(user, sha256(rawToken2), now))
            LinkRepo-->>VerifySvc: MagicLink (L2)
            Note over VerifySvc: Commit giao dịch DB
            VerifySvc->>Mail: send(email, subject, verifyLink2) (sau commit)
            alt SMTP lỗi sau commit (GAP-SC-M01-008)
                Mail-->>VerifySvc: MailException
                VerifySvc-->>Client: 503 SERVICE_UNAVAILABLE (committed non-2xx)
            else SMTP thành công
                Mail-->>VerifySvc: OK
                VerifySvc-->>Ctrl: ResendResult
                Ctrl-->>Client: 200 OK ResendVerificationResponse
            end
        end
    end

    Note over Client,Mail: Luồng 3 - Xác minh magic link (POST /api/v1/auth/verify-email)
    Client->>Ctrl: POST /api/v1/auth/verify-email { token, device }
    Ctrl->>VerifySvc: verify(rawToken, device)
    Note over VerifySvc: Băm tokenHasher.hash(rawToken) và mở TransactionTemplate
    VerifySvc->>LinkRepo: findByToken(tokenHash)
    LinkRepo-->>VerifySvc: Optional~MagicLink~ (managed entity + User)
    VerifySvc->>LinkRepo: findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)
    LinkRepo-->>VerifySvc: Optional~MagicLink~ (latestLink)
    alt Link bị link mới hơn thay thế (E9, E41)
        VerifySvc-->>Client: 409 MAGIC_LINK_USED (reason="REPLACED", no write)
    else Link đã dùng hoặc user != NONE (E10, E40)
        VerifySvc-->>Client: 409 MAGIC_LINK_USED (reason="USED", no write)
    else Quá 1 giờ từ sentAt (E8, E39)
        VerifySvc-->>Client: 409 MAGIC_LINK_EXPIRED (no write)
    else Link hợp lệ (M6, E38)
        VerifySvc->>VerifySvc: link.markUsed() và user.markEmailVerified() (NONE -> EMAIL_VERIFIED)
        VerifySvc->>SessSvc: open(user, device)
        SessSvc-->>VerifySvc: IssuedSession (JWT 1h + rawRefreshToken 30d)
        Note over VerifySvc: Commit TX (dirty-checking flush MagicLink & User + INSERT LoginSession), xóa cache AccountGate
        VerifySvc-->>Ctrl: AuthSessionResult
        Ctrl-->>Client: 200 OK AuthResponse (nextStep="SETUP") + Set-Cookie ISHARE_RT
    end
```

[![Sơ đồ tuần tự Server cho Bước 1 và Bước 2 Đăng ký email](diagrams/email-server-sequence.svg)](diagrams/email-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `POST /api/v1/auth/register { email, password, policyVersionId }`
   - Ngữ cảnh: `Luồng 1 - Bước 1 Đăng ký bằng email (POST /api/v1/auth/register)`
2. `RequestGateFilter` → `Client` — `503 MAINTENANCE (no write)` · Nhánh `MAINTENANCE_MODE == ON (E6)`
3. `RequestGateFilter` → `AuthController` — `register(RegisterRequest)` · Nhánh `Bảo trì tắt`
4. `AuthController` → `AuthServiceImpl` — `register(RegisterCommand)`
5. `AuthServiceImpl` → `AuthServiceImpl` — `Kiểm REGISTRATION_PAUSED, email, password 8-64 (không trim)`
6. `AuthServiceImpl` → `PolicyServiceImpl` — `requireCurrentVersion(policyVersionId)`
7. `PolicyServiceImpl` → `AuthServiceImpl` — `PolicyVersion`
8. `AuthServiceImpl` → `UserRepository` — `existsByEmailIgnoreCase(email)`
9. `UserRepository` → `AuthServiceImpl` — `boolean exists`
10. `AuthServiceImpl` → `Client` — `403 REGISTRATION_PAUSED / 400 VALIDATION_FAILED / 409 EMAIL_TAKEN (no write)` · Nhánh `Bảo trì tắt` → `Vi phạm công tắc / validation / email trùng (E1-E5)`
   - Ngữ cảnh: `Ném BusinessException -> ApiExceptionHandler ánh xạ ProblemDetail`
11. `AuthServiceImpl` → `UserRepository` — `save(User.createEmailUser(email, hash, now))` · Nhánh `Bảo trì tắt` → `Hợp lệ`
   - Ngữ cảnh: `Băm mật khẩu bằng PasswordEncoder ngoài TX, rồi mở TransactionTemplate`
12. `UserRepository` → `AuthServiceImpl` — `User (ACTIVE, USER, NONE)`
13. `AuthServiceImpl` → `PolicyConsentRepository` — `save(PolicyConsent.create(user, policyVersion, now))`
14. `PolicyConsentRepository` → `AuthServiceImpl` — `PolicyConsent`
15. `AuthServiceImpl` → `EmailVerificationServiceImpl` — `createLinkInTx(user, now)`
16. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `save(MagicLink.createVerification(user, sha256(rawToken), now))`
17. `MagicLinkRepository` → `EmailVerificationServiceImpl` — `MagicLink (L1, isUsed=false)`
18. `AuthServiceImpl` → `EmailVerificationServiceImpl` — `deliverVerificationEmail(email, rawToken) (sau commit)`
   - Ngữ cảnh: `Commit giao dịch DB (rollback nếu đua tranh email UNIQUE -> 409 EMAIL_TAKEN)`
19. `EmailVerificationServiceImpl` → `SmtpMailGateway` — `send(email, subject, verifyLink)`
20. `SmtpMailGateway` → `EmailVerificationServiceImpl` — `Hoàn tất (hoặc bắt MailException -> verificationEmailSent=false)`
21. `AuthServiceImpl` → `AuthController` — `RegisterResult`
22. `AuthController` → `Client` — `201 Created RegisterResponse`
23. `Client` → `AuthController` — `POST /api/v1/auth/register/resend { email }`
   - Ngữ cảnh: `Luồng 2 - Gửi lại email xác minh (POST /api/v1/auth/register/resend)`
24. `AuthController` → `EmailVerificationServiceImpl` — `resend(email)`
25. `EmailVerificationServiceImpl` → `UserRepository` — `findByEmailIgnoreCase(email)`
26. `UserRepository` → `EmailVerificationServiceImpl` — `Optional~User~ (managed entity)`
27. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)` · Nhánh `Tài khoản ACTIVE và verificationLevel == NONE`
   - Ngữ cảnh: `Mở TransactionTemplate (không bị chặn bởi REGISTRATION_PAUSED)`
28. `MagicLinkRepository` → `EmailVerificationServiceImpl` — `Optional~MagicLink~ (L1)`
29. `EmailVerificationServiceImpl` → `Client` — `429 RATE_LIMITED + Retry-After + retryAfterSeconds (no write)` · Nhánh `Tài khoản ACTIVE và verificationLevel == NONE` → `now - L1.sentAt < 60 giây (E44)`
30. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `invalidateUnusedByUserAndPurpose(userId, EMAIL_VERIFICATION)` · Nhánh `Tài khoản ACTIVE và verificationLevel == NONE` → `Đủ 60 giây (E42, E43)`
31. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `save(MagicLink.createVerification(user, sha256(rawToken2), now))`
32. `MagicLinkRepository` → `EmailVerificationServiceImpl` — `MagicLink (L2)`
33. `EmailVerificationServiceImpl` → `SmtpMailGateway` — `send(email, subject, verifyLink2) (sau commit)`
   - Ngữ cảnh: `Commit giao dịch DB`
34. `SmtpMailGateway` → `EmailVerificationServiceImpl` — `MailException` · Nhánh `Tài khoản ACTIVE và verificationLevel == NONE` → `Đủ 60 giây (E42, E43)` → `SMTP lỗi sau commit (GAP-SC-M01-008)`
35. `EmailVerificationServiceImpl` → `Client` — `503 SERVICE_UNAVAILABLE (committed non-2xx)`
36. `SmtpMailGateway` → `EmailVerificationServiceImpl` — `OK` · Nhánh `Tài khoản ACTIVE và verificationLevel == NONE` → `Đủ 60 giây (E42, E43)` → `SMTP thành công`
37. `EmailVerificationServiceImpl` → `AuthController` — `ResendResult`
38. `AuthController` → `Client` — `200 OK ResendVerificationResponse`
39. `Client` → `AuthController` — `POST /api/v1/auth/verify-email { token, device }`
   - Ngữ cảnh: `Luồng 3 - Xác minh magic link (POST /api/v1/auth/verify-email)`
40. `AuthController` → `EmailVerificationServiceImpl` — `verify(rawToken, device)`
41. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `findByToken(tokenHash)`
   - Ngữ cảnh: `Băm tokenHasher.hash(rawToken) và mở TransactionTemplate`
42. `MagicLinkRepository` → `EmailVerificationServiceImpl` — `Optional~MagicLink~ (managed entity + User)`
43. `EmailVerificationServiceImpl` → `MagicLinkRepository` — `findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)`
44. `MagicLinkRepository` → `EmailVerificationServiceImpl` — `Optional~MagicLink~ (latestLink)`
45. `EmailVerificationServiceImpl` → `Client` — `409 MAGIC_LINK_USED (reason="REPLACED", no write)` · Nhánh `Link bị link mới hơn thay thế (E9, E41)`
46. `EmailVerificationServiceImpl` → `Client` — `409 MAGIC_LINK_USED (reason="USED", no write)` · Nhánh `Link đã dùng hoặc user != NONE (E10, E40)`
47. `EmailVerificationServiceImpl` → `Client` — `409 MAGIC_LINK_EXPIRED (no write)` · Nhánh `Quá 1 giờ từ sentAt (E8, E39)`
48. `EmailVerificationServiceImpl` → `EmailVerificationServiceImpl` — `link.markUsed() và user.markEmailVerified() (NONE -> EMAIL_VERIFIED)` · Nhánh `Link hợp lệ (M6, E38)`
49. `EmailVerificationServiceImpl` → `SessionServiceImpl` — `open(user, device)`
50. `SessionServiceImpl` → `EmailVerificationServiceImpl` — `IssuedSession (JWT 1h + rawRefreshToken 30d)`
51. `EmailVerificationServiceImpl` → `AuthController` — `AuthSessionResult`
   - Ngữ cảnh: `Commit TX (dirty-checking flush MagicLink & User + INSERT LoginSession), xóa cache AccountGate`
52. `AuthController` → `Client` — `200 OK AuthResponse (nextStep="SETUP") + Set-Cookie ISHARE_RT`

<!-- sequence-steps:end -->

#### Bước 3 — `PUT /api/v1/me/setup` dùng chung

Sơ đồ tuần tự Server cho bước 3 được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Server bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-server-cho-put-apiv1mesetup):

[![Sơ đồ tuần tự Server dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-server-sequence.svg)](../M01_common/diagrams/setup-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client (AccountSetupPage)` → `RequestGateFilter` — `PUT /api/v1/me/setup (Bearer JWT, multipart data + avatar?)`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, "/api/v1/me/setup")`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult (MAINTENANCE / SESSION_REVOKED / BANNED)` · Nhánh `Bảo trì (non-ADMIN) / phiên thu hồi / BANNED`
4. `RequestGateFilter` → `Client (AccountSetupPage)` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 ACCOUNT_BANNED (no write)`
5. `AccountGateImpl` → `RequestGateFilter` — `GateResult(ONBOARDING_REQUIRED hoặc ALLOW, currentRole)` · Nhánh `Cho phép đi vào endpoint allowlist`
6. `RequestGateFilter` → `MeController` — `Chuyển request tới MeController.completeSetup(req, avatar)`
7. `MeController` → `AccountServiceImpl` — `completeSetup(userId, SetupCommand, avatar)`
8. `AccountServiceImpl` → `UserRepository` — `existsByUsernameLower(username.toLowerCase())`
   - Ngữ cảnh: `Kiểm định danh ngoài giao dịch DB (username, displayName, bio grapheme, gradeLevel)`
9. `UserRepository` → `AccountServiceImpl` — `boolean exists`
10. `AccountServiceImpl` → `Client (AccountSetupPage)` — `400 VALIDATION_FAILED (errors[]) hoặc 409 USERNAME_TAKEN (no write)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu sai định dạng hoặc username đã tồn tại`
   - Ngữ cảnh: `Service ném BusinessException, ApiExceptionHandler ánh xạ RFC 9457`
11. `AccountServiceImpl` → `CloudinaryFileStorage` — `store(avatar, UploadPolicy.AVATAR, "avatars")` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar`
12. `CloudinaryFileStorage` → `Client (AccountSetupPage)` — `400 VALIDATION_FAILED / 413 PAYLOAD_TOO_LARGE (no write)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar` → `Sai loại (kể cả GIF) hoặc > 5 MB`
13. `CloudinaryFileStorage` → `AccountServiceImpl` — `StoredFile(url, publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `Có tệp avatar` → `Upload thành công`
14. `AccountServiceImpl` → `UserRepository` — `findById(userId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ`
   - Ngữ cảnh: `Mở giao dịch DB qua TransactionTemplate`
15. `UserRepository` → `AccountServiceImpl` — `Optional~User~ (managed entity, ORM hydration ngầm)`
16. `AccountServiceImpl` → `CloudinaryFileStorage` — `delete(storedFile.publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `status != ACTIVE hoặc verificationLevel == NONE` → `Đã upload avatar trước đó`
17. `AccountServiceImpl` → `Client (AccountSetupPage)` — `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL") hoặc 403 FORBIDDEN (rollback)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `status != ACTIVE hoặc verificationLevel == NONE`
18. `AccountServiceImpl` → `User` — `completeSetup(username, trimmedDisplayName)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED`
19. `AccountServiceImpl` → `ProfileRepository` — `save(Profile.create(user, avatarUrl, normalizedBio, gradeLevel))`
   - Ngữ cảnh: `Đặt username (giữ hoa/thường), displayName, verificationLevel = SETUP_COMPLETED`
20. `ProfileRepository` → `AccountServiceImpl` — `Profile đã lưu`
21. `AccountServiceImpl` → `CloudinaryFileStorage` — `delete(storedFile.publicId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Vi phạm duy nhất lower(username) do đua tranh đồng thời` → `Đã upload avatar trước đó`
   - Ngữ cảnh: `DataIntegrityViolationException -> rollback toàn bộ TX`
22. `AccountServiceImpl` → `Client (AccountSetupPage)` — `409 USERNAME_TAKEN (ApiExceptionHandler)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Vi phạm duy nhất lower(username) do đua tranh đồng thời`
23. `AccountServiceImpl` → `AccountGateImpl` — `evict(userId)` · Nhánh `Cho phép đi vào endpoint allowlist` → `Dữ liệu hợp lệ` → `ACTIVE và EMAIL_VERIFIED` → `Commit giao dịch thành công (dirty-checking flush User + INSERT Profile)`
24. `AccountServiceImpl` → `MeController` — `SetupResult`
25. `MeController` → `Client (AccountSetupPage)` — `200 OK SetupResponse`

<!-- sequence-steps:end -->

---

## Kiểm chứng và quyết định mở

### Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M01-001`)

| Mã SC và sự kiện / ngoại lệ | Đầu vào tiêu biểu | HTTP status và `code` | Lưu trữ, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M01-001 M1–M8` | `an.study@example.test`, password `"  Mật khẩu 2026  "`, consent=true → mở `L1` (10 phút) → `username="An_12A1"`, `displayName="  Minh An  "`, bỏ qua bio/lớp/avatar | `201` → `200` (+ cookie `ISHARE_RT`) → `200` | `users` (`ACTIVE/USER/SETUP_COMPLETED`, `username="An_12A1"`, `display_name="Minh An"`, mật khẩu băm giữ khoảng trắng); `policy_consents` lưu `P2.0`; `magic_links.is_used=true`; `login_sessions` có phiên `P01`; `profiles` có dòng với `bio/grade_level/avatar=null`; UI vào `/` |
| `SC-M01-001 E1` | `consent=false` (`policyVersionId` thiếu) | Client chặn / `400 VALIDATION_FAILED` | Không ghi DB; `SCR-M01-01--validation` hiện lỗi dưới ô checkbox |
| `SC-M01-001 E2` | `email=""` hoặc `password=""` | Client chặn / `400 VALIDATION_FAILED` | Không ghi DB; `SCR-M01-01--validation` hiện lỗi dưới ô trống |
| `SC-M01-001 E3` | `email="an.study@example.test"` đã tồn tại | `409 EMAIL_TAKEN` | Không tạo tài khoản thứ hai; `SCR-M01-01--error` hiện `InlineAlert` đỏ + nút `"Đăng nhập"` / `"Quên mật khẩu"` |
| `SC-M01-001 E4` | `password="1234567"` (7) hoặc `"A"×65` | Client chặn / `400 VALIDATION_FAILED` | Không ghi DB; `SCR-M01-01--validation` hiện `"Mật khẩu cần 8–64 ký tự."` |
| `SC-M01-001 E5` | `REGISTRATION_PAUSED=true` | `GET /config/public` hoặc `403 REGISTRATION_PAUSED` | Không tạo mới; `SCR-M01-01--paused` khóa form; tài khoản đã qua bước 1 vẫn làm tiếp bước 2–3 |
| `SC-M01-001 E6` | `MAINTENANCE_MODE=true` | `503 MAINTENANCE` (từ `RequestGateFilter`) | Không ghi DB; `AppGate` hiển thị `SCR-SHARED-03` (`MaintenancePage`) |
| `SC-M01-001 E7` | Bấm liên kết Privacy Policy/ToS rồi quay lại gửi | `200` (`GET /policies/current`) → `201` | Đọc `/policy` không ghi `policy_consents`; chỉ ghi khi bấm `"Tạo tài khoản"` với `consent=true` |
| `SC-M01-001 E8`, `E39` | Mở `L1` sau 1 giờ (09:00 → 10:01) | `409 MAGIC_LINK_EXPIRED` | Không nâng mức xác minh (`NONE`); `SCR-M01-02--expired` hiện cảnh báo + nút `"Gửi lại email"` |
| `SC-M01-001 E9`, `E41` | Mở `L1` sau khi đã gửi lại `L2` | `409 MAGIC_LINK_USED` (`reason="REPLACED"`) | Không nâng mức xác minh; `SCR-M01-02--replaced` báo link cũ không còn hiệu lực |
| `SC-M01-001 E10`, `E40` | Mở lại `L1` đã dùng | `409 MAGIC_LINK_USED` (`reason="USED"`) | Không thay đổi hay hạ mức xác minh (`EMAIL_VERIFIED` hoặc `SETUP_COMPLETED`); `SCR-M01-02--used` kèm nút `"Đăng nhập"` |
| `SC-M01-001 E11–E15`, `E28–E32` | Thiếu/sai định dạng/trùng `username` (kể cả `DELETED`), hoặc `displayName` sai quy tắc | `400 VALIDATION_FAILED` / `409 USERNAME_TAKEN` | Rollback / no-write; giữ `EMAIL_VERIFIED`; `SCR-M01-03--validation` giữ dữ liệu và cho sửa gửi lại thành công |
| `SC-M01-001 E27`, `E34–E37` | Nhập thêm `bio` (có emoji), `gradeLevel`, `avatar`; ca lỗi `bio>155`, `gradeLevel` sai, `avatar=GIF`, `avatar>5MB` | Lỗi: `400 VALIDATION_FAILED` / `413 PAYLOAD_TOO_LARGE`; hợp lệ: `200 OK` | Lỗi tùy chọn không hoàn tất bước 3 và không lưu ảnh rác; sửa/bỏ trường lỗi → lưu `Profile` + ảnh gốc Cloudinary và chuyển `SETUP_COMPLETED` |
| `SC-M01-001 E33` | Gọi `PUT /me/setup` không có phiên đăng nhập | `401 UNAUTHENTICATED` | Không ghi DB; `RequireAuth`/`AppGate` chuyển `/login?next=/register/setup` |
| `SC-M01-001 E38`, `E42`, `E43` | Mở `L1` hợp lệ, hoặc gửi lại sau ≥60s (`L2`) rồi mở `L2` (kể cả khi `REGISTRATION_PAUSED=true`) | `200` (resend) → `200` (verify) → `200` (setup) | `L1` vô hiệu khi phát `L2`; `L2` xác minh thành công → `EMAIL_VERIFIED` → `SETUP_COMPLETED` |
| `SC-M01-001 E44` | Gửi lại lúc 09:00:45 (chưa đủ 60s), đợi đủ 60s rồi gửi lại | `429 RATE_LIMITED` (`retryAfterSeconds: 15`) → `200` | Lần 1 không phát link mới; lần 2 phát `L2`, vô hiệu `L1`, hoàn tất đến `SETUP_COMPLETED` |

### Kiểm chứng bổ sung mức triển khai (`IMP`)

| Mã kiểm chứng | Nguồn thiết kế | Tình huống kỹ thuật | Kết quả HTTP và trạng thái lưu trữ / UI kỳ vọng |
|---|---|---|---|
| `IMP-E01` | `DB-M01` UNIQUE `users.email`, `ARCH-001` §5.5 | Hai request `POST /auth/register` gửi song song cùng email | Request 1 commit `201`; Request 2 bắt `DataIntegrityViolationException`, rollback sạch (`users`, `policy_consents`, `magic_links`), trả `409 EMAIL_TAKEN` |
| `IMP-E02` | `downstream-changes.md` §1.3, `M01_common` S2 | Hai request `PUT /me/setup` song song chọn `"An_12A1"` và `"an_12a1"` có kèm avatar | Request 2 đụng `uq_users_username_lower` → rollback DB + gọi `CloudinaryFileStorage.delete(publicId)` dọn ảnh mồ côi → trả `409 USERNAME_TAKEN` |
| `IMP-E03` | `ARCH-001` §5.7.3, `source/frontend/src/shared/api.ts` | Access token hết hạn ngay trước khi bấm `"Hoàn tất"` bước 3 | `apiFetch` nhận `401 TOKEN_EXPIRED` → gọi `refreshOnce()` trong `navigator.locks` → tự gửi lại `PUT /me/setup` thành công `200` không mất dữ liệu form |
| `IMP-E04` | `ARCH-001` §5.7.3, `FR-M01-01.12` | Bật `MAINTENANCE_MODE` ngay trước khi Guest bấm `"Tạo tài khoản"` | `RequestGateFilter` chặn `POST /auth/register` bằng `503 MAINTENANCE`, không vào controller, không ghi DB; `AppGate` hiện `SCR-SHARED-03` |
| `IMP-E05` | `ARCH-001` §5.5, `GAP-SC-M01-008` | `SmtpMailGateway.send()` ném `MailException` sau khi `POST /auth/register/resend` đã commit `L2` | **Committed non-2xx (`503`):** `L2` đã lưu và `L1` đã vô hiệu; UI hiện `SCR-M01-02--error`; không giả vờ rollback DB |
| `IMP-E06` | `SKILL.md`, `QUALITY-STANDARD.md` §2.8 | Mất kết nối mạng sau khi server đã commit `POST /auth/verify-email` hoặc `PUT /me/setup` | Client nhận `NETWORK_ERROR` (không tự suy ra rollback); mở lại link `L1` trả `MAGIC_LINK_USED (USED)` dẫn sang `/login` và `AppGate` đưa đúng tới bước còn lại (`/register/setup` hoặc `/`) |

### Quyết định mở và xung đột SC–ARCH ghi nhận

1. **Giữ nguyên GAP nguồn:** `GAP-SC-M01-001` (không thêm ô nhập lại mật khẩu), `GAP-SC-M01-002` (mở phiên khi xác minh email theo `ARCH-001` §8.1), `GAP-SC-M01-004` (biên tròn 1 giờ coi là còn hạn: `now.isAfter(sentAt + 1h)`), `GAP-SC-M01-008` (xử lý khi SMTP lỗi sau commit).
2. **Đề xuất bổ sung ARCH v0.5 (để tổng hợp vào `arch-conflicts.md`):**
   - `ARCH-001` §5.8 chưa liệt kê mã lỗi `REGISTRATION_PAUSED` (hiện chỉ có `FEATURE_DISABLED` ở `common`, nhưng `AppGate` hiện toast chung cho `FEATURE_DISABLED` thay vì để `RegisterPage` chuyển sang trạng thái `SCR-M01-01--paused`). Đề xuất thêm `REGISTRATION_PAUSED` (`403`) vào `UserErrorCode`.
   - `ARCH-001` §5.8 chỉ có `MAGIC_LINK_EXPIRED` và `MAGIC_LINK_USED`, chưa tách `replaced` (`SCR-M01-02--replaced` tone `warning`, không có nút `"Đăng nhập"`) khỏi `used` (`SCR-M01-02--used` tone `info`, có nút `"Đăng nhập"`). Hiện dùng `MAGIC_LINK_USED` kèm `extra.reason = "USED" | "REPLACED"` và đề xuất cân nhắc bổ sung `MAGIC_LINK_REPLACED` (`409`) vào `UserErrorCode` theo quy tắc §6.5 Q4.
   - Artboard `SCR-M01-01--default/validation/error/paused` thiếu liên kết bấm được tới `/policy` trong nhãn checkbox (trái `FR-M01-01.04` và `SC-M01-001/E7.1`) và `SCR-M01-01--paused` chưa đặt `disabled` cho nút Google — cần đồng bộ khi cài đặt FE/cập nhật artboard.
