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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình đăng ký:** Guest (`ACT-001`) truy cập `/register` (`SCR-M01-01`) để bắt đầu tạo tài khoản mới bằng email và mật khẩu.
2. **Yêu cầu tải cấu hình công khai và chính sách hiện hành:** Khi trang mount, `RegisterPage` gọi đồng thời `user/api.ts#getPublicConfig()` và `getCurrentPolicy()` để biết trạng thái công tắc tạm dừng đăng ký và lấy `policyVersionId` bắt buộc gửi kèm lệnh đăng ký (`FR-M01-01.14`).
3. **Ủy thác lớp gửi HTTP dùng chung:** `user/api.ts` chuyển hai yêu cầu `GET /config/public` và `GET /policies/current` xuống `shared/api.ts`.
4. **Gửi yêu cầu đọc cấu hình và chính sách tới máy chủ:** `shared/api.ts` gọi `GET /api/v1/config/public` và `GET /api/v1/policies/current` sang `Server (/api/v1)`.
5. **Nhận trạng thái công tắc và phiên bản chính sách:** Máy chủ trả `200 OK` gồm cờ `{ REGISTRATION_PAUSED, MAINTENANCE_MODE }` và bản ghi chính sách hiện hành `{ id, version }`.
6. **Cập nhật trạng thái khởi tạo trang đăng ký:** `shared/api.ts` trả dữ liệu về `RegisterPage` để lưu `isRegistrationPaused` và `policyVersionId` vào state cục bộ.
7. *(Nhánh `REGISTRATION_PAUSED == true`)* Nếu hệ thống đang tạm dừng đăng ký mới (`E5`), `RegisterPage` hiển thị `InlineAlert` thông báo tạm dừng và khóa toàn bộ biểu mẫu (`SCR-M01-01--paused`).
8. *(Nhánh cho phép đăng ký — tùy chọn đọc chính sách `E7`)* Guest bấm liên kết `"Điều khoản và Chính sách quyền riêng tư"` cạnh ô đồng ý để xem nội dung đầy đủ trước khi quyết định.
9. *(Tùy chọn đọc chính sách)* `RegisterPage` mở `PolicyPage` (`/policy`) ở tab mới nhằm giữ nguyên các giá trị email/mật khẩu đang nhập dở trên tab đăng ký.
10. *(Tùy chọn đọc chính sách)* `PolicyPage` gửi `GET /api/v1/policies/current` lên máy chủ để nạp toàn văn chính sách hiện hành.
11. *(Tùy chọn đọc chính sách)* Máy chủ trả `200 PolicyVersionResponse` (thao tác chỉ đọc, **không** tự ghi `PolicyConsent` theo `FR-M01-15.05`).
12. *(Tùy chọn đọc chính sách)* `PolicyPage` hiển thị đầy đủ phiên bản, mục lục `TableOfContents` và nội dung chính sách (`SCR-M01-09`) cho Guest đọc rồi quay lại tab đăng ký.
13. **Nhập thông tin đăng ký và gửi biểu mẫu:** Guest điền `email`, `password` (giữ nguyên mọi khoảng trắng đầu/cuối/giữa theo `FR-M01-01.11`), đánh dấu ô đồng ý chính sách và bấm nút **Tạo tài khoản**.
14. **Kiểm tra nhanh phía client:** `RegisterPage` kiểm tra định dạng email, độ dài mật khẩu `8–64` ký tự và `consentAccepted === true` trước khi phát request mạng.
15. *(Nhánh lỗi validation cục bộ `E1`, `E2`, `E4`)* Nếu thiếu email/mật khẩu, độ dài ngoài `8–64` ký tự hoặc chưa đánh dấu đồng ý, `RegisterPage` hiển thị lỗi ngay cạnh từng ô và giữ nguyên giá trị đã nhập (`SCR-M01-01--validation`).
16. *(Nhánh hợp lệ cục bộ)* `RegisterPage` gọi `user/api.ts#register({ email, password, policyVersionId })` (bật trạng thái `busy` chống gửi lặp).
17. **Chuẩn bị lệnh `POST /auth/register`:** `user/api.ts` chuyển payload xuống `shared/api.ts#apiFetch("/auth/register", { method: "POST", body })`.
18. **Gửi yêu cầu tạo tài khoản lên máy chủ:** `shared/api.ts` phát `POST /api/v1/auth/register` tới `Server (/api/v1)`.
19. *(Nhánh `201 Created` — `M4`)* Máy chủ tạo tài khoản `NONE`, ghi `PolicyConsent`, phát magic link đầu tiên và trả `201 { email, verificationSentAt, resendCooldownSeconds: 60 }`.
20. *(Nhánh `201 Created`)* `shared/api.ts` giải mã JSON và trả `RegisterResponse` về `RegisterPage`.
21. *(Nhánh `201 Created`)* `RegisterPage` lưu `pendingEmail` vào router state kèm `sessionStorage` (để giữ địa chỉ email khi tải lại trang) rồi điều hướng sang `VerifyEmailPage` (`/register/verify`).
22. *(Nhánh `201 Created`)* `VerifyEmailPage` hiển thị trạng thái chờ xác minh có bộ đếm lùi 60 giây (`SCR-M01-02--cooldown`, nút `"Gửi lại sau 60 giây"`).
23. *(Nhánh `409 EMAIL_TAKEN` — `E3`)* Nếu email đã thuộc một tài khoản tồn tại, máy chủ trả `409 ProblemDetail { code: "EMAIL_TAKEN" }`.
24. *(Nhánh `409 EMAIL_TAKEN`)* `shared/api.ts` ném `ApiError` về `RegisterPage` để xử lý cục bộ.
25. *(Nhánh `409 EMAIL_TAKEN`)* `RegisterPage` hiển thị `InlineAlert` màu đỏ kèm lối chuyển nhanh sang **Đăng nhập** và **Quên mật khẩu** (`SCR-M01-01--error`).
26. *(Nhánh `400 VALIDATION_FAILED` hoặc `403 REGISTRATION_PAUSED`)* Nếu dữ liệu vi phạm kiểm tra máy chủ hoặc công tắc tạm dừng vừa bật trước lúc gửi, máy chủ trả `400` hoặc `403 ProblemDetail`.
27. *(Nhánh `400`/`403`)* `shared/api.ts` ném `ApiError` về `RegisterPage` xử lý tại chỗ.
28. *(Nhánh `400`/`403`)* `RegisterPage` hiển thị lỗi dưới từng trường (`fieldErrors`) hoặc khóa form sang trạng thái `paused`.
29. *(Nhánh `503 MAINTENANCE` — `E6`)* Nếu hệ thống đang bật chế độ bảo trì, `RequestGateFilter` trả `503 ProblemDetail { code: "MAINTENANCE" }`.
30. *(Nhánh `503 MAINTENANCE`)* `shared/api.ts` phát sự kiện lỗi toàn hệ thống `emitGlobal(ApiError)` sang `AppGate`.
31. *(Nhánh `503 MAINTENANCE`)* `AppGate` chuyển toàn màn hình sang `MaintenancePage` (`SCR-SHARED-03`).
32. *(Tùy chọn gửi lại email xác minh — `E42`, `E43`, `E44`)* Khi hết thời gian chờ (hoặc người dùng cần link mới), Guest bấm nút **Gửi lại email** trên `VerifyEmailPage`.
33. *(Tùy chọn gửi lại)* `VerifyEmailPage` gọi `user/api.ts#resendVerification(pendingEmail)` với địa chỉ email đang chờ xác minh.
34. *(Tùy chọn gửi lại)* `user/api.ts` gọi `shared/api.ts` chuẩn bị yêu cầu `POST /api/v1/auth/register/resend { email }`.
35. *(Tùy chọn gửi lại)* `shared/api.ts` gửi `POST /api/v1/auth/register/resend` sang máy chủ.
36. *(Nhánh gửi lại `200 OK` — đủ 60 giây)* Máy chủ vô hiệu link cũ, phát link mới qua SMTP và trả `200 { sentAt, resendCooldownSeconds: 60 }`.
37. *(Nhánh gửi lại `200 OK`)* `shared/api.ts` trả kết quả về `VerifyEmailPage` để đặt lại `cooldownSeconds = 60`.
38. *(Nhánh gửi lại `200 OK`)* `VerifyEmailPage` hiển thị `SCR-M01-02--cooldown` thông báo đã gửi email mới và liên kết cũ đã hết hiệu lực.
39. *(Nhánh `429 RATE_LIMITED` — chưa đủ 60 giây, `E44`)* Nếu chưa đủ 60 giây kể từ `magic_links.sent_at`, máy chủ từ chối bằng `429 ProblemDetail { code: "RATE_LIMITED", retryAfterSeconds }`.
40. *(Nhánh `429 RATE_LIMITED`)* `shared/api.ts` ném `ApiError` về `VerifyEmailPage` xử lý cục bộ.
41. *(Nhánh `429 RATE_LIMITED`)* `VerifyEmailPage` đồng bộ bộ đếm lùi bằng `retryAfterSeconds` và khóa nút `"Gửi lại sau {retryAfterSeconds} giây"`.
42. *(Nhánh `503` lỗi gửi email — `GAP-SC-M01-008`)* Nếu máy chủ gặp lỗi SMTP sau khi đã phát link mới, máy chủ trả `503 ProblemDetail`.
43. *(Nhánh `503` lỗi gửi email)* `shared/api.ts` ném `ApiError` về `VerifyEmailPage` xử lý cục bộ.
44. *(Nhánh `503` lỗi gửi email)* `VerifyEmailPage` hiển thị trạng thái `SCR-M01-02--error` (`"Hệ thống đang bận, vui lòng thử lại sau"`).
45. **Mở magic link xác minh từ hộp thư:** Guest bấm liên kết trong email mở URL `/verify-email?token=...` trên `VerifyEmailPage`.
46. **Tự động kích hoạt lệnh xác minh:** `VerifyEmailPage` dùng `verifiedRefGuard` (tránh React StrictMode gọi trùng) gọi `user/api.ts#verifyEmail(token, navigator.userAgent)` gửi kèm chuỗi mô tả thiết bị.
47. **Ủy thác lớp gọi HTTP:** `user/api.ts` chuyển payload `{ token, device }` sang `shared/api.ts` để gọi `POST /api/v1/auth/verify-email`.
48. **Gửi yêu cầu xác minh tới máy chủ:** `shared/api.ts` gửi `POST /api/v1/auth/verify-email` lên `Server (/api/v1)`.
49. *(Nhánh `200 OK AuthResponse` — `M6`, `E38`)* Máy chủ xác minh thành công, nâng tài khoản `NONE → EMAIL_VERIFIED`, mở phiên đăng nhập và trả `200 { accessToken, user, nextStep: "SETUP" }` kèm cookie HttpOnly `Set-Cookie: ISHARE_RT`.
50. *(Nhánh `200 OK`)* `shared/api.ts` giải mã JSON và trả `AuthResponse` về `VerifyEmailPage`.
51. *(Nhánh `200 OK`)* `VerifyEmailPage` gọi `shared/auth.ts#acceptAuthResponse(res)` để lưu `accessToken` vào bộ nhớ RAM của tab, cập nhật ngữ cảnh `ACT-002` và xóa `pendingEmail` trong `sessionStorage`.
52. *(Nhánh `200 OK`)* `VerifyEmailPage` điều hướng thẳng sang `/register/setup` (`SCR-M01-03`) để thực hiện bước 3.
53. *(Nhánh `409 MAGIC_LINK_EXPIRED` — `E8`, `E39`)* Nếu liên kết đã quá 1 giờ kể từ `sent_at`, máy chủ trả `409 ProblemDetail { code: "MAGIC_LINK_EXPIRED" }`.
54. *(Nhánh `409 MAGIC_LINK_EXPIRED`)* `shared/api.ts` ném `ApiError` về `VerifyEmailPage`.
55. *(Nhánh `409 MAGIC_LINK_EXPIRED`)* `VerifyEmailPage` hiển thị cảnh báo hết hạn (`SCR-M01-02--expired`) kèm nút **Gửi lại email** để phát liên kết mới.
56. *(Nhánh `409 MAGIC_LINK_USED` với `reason == "REPLACED"` — `E9`, `E41`)* Nếu Guest bấm vào link cũ đã bị thay thế bởi lần gửi lại mới hơn, máy chủ trả `409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "REPLACED" }`.
57. *(Nhánh `REPLACED`)* `shared/api.ts` ném `ApiError` về `VerifyEmailPage`.
58. *(Nhánh `REPLACED`)* `VerifyEmailPage` hiển thị trạng thái `SCR-M01-02--replaced` cảnh báo liên kết cũ không còn hiệu lực (nhắc mở email mới nhất).
59. *(Nhánh `409 MAGIC_LINK_USED` với `reason == "USED"` — `E10`, `E40`)* Nếu liên kết đã được dùng trước đó (hoặc tài khoản đã xác minh), máy chủ trả `409 ProblemDetail { code: "MAGIC_LINK_USED", reason: "USED" }` mà không hạ mức xác minh.
60. *(Nhánh `USED`)* `shared/api.ts` ném `ApiError` về `VerifyEmailPage`.
61. *(Nhánh `USED`)* `VerifyEmailPage` hiển thị trạng thái `SCR-M01-02--used` kèm nút **Đăng nhập** để chủ tài khoản đăng nhập và đi tiếp bước còn lại.

<!-- sequence-steps:authored:end -->

#### Bước 3 — Thiết lập tài khoản dùng chung (`SCR-M01-03`)

Sơ đồ tuần tự Client cho bước 3 (`PUT /api/v1/me/setup`) được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Client bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-client-cho-bước-3-scr-m01-03):

[![Sơ đồ tuần tự Client dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-client-sequence.svg)](../M01_common/diagrams/setup-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình thiết lập hồ sơ bước 3:** Chủ tài khoản đã có phiên (`ACT-002`) điều hướng vào `/register/setup` (`SCR-M01-03`) ngay sau khi xác minh email thành công ở bước 2.
2. **Yêu cầu kiểm tra tiến độ tài khoản:** `AccountSetupPage` gọi hook `useMe()` của `user/api.ts` (`getMe()`) để đọc `verificationLevel` và thông tin tài khoản hiện hành từ máy chủ.
3. **Ủy thác lớp gọi HTTP dùng chung:** `user/api.ts` gọi `apiFetch("/me", { method: "GET" })` qua `shared/api.ts` để gắn header Bearer JWT và xử lý lỗi chuẩn hóa.
4. **Gửi yêu cầu đọc hồ sơ hiện tại:** `shared/api.ts` gửi `GET /api/v1/me` kèm `accessToken` sang máy chủ `/api/v1`.
5. **Nhận `MeResponse` từ máy chủ:** Máy chủ trả `200 OK` gồm `verificationLevel`, `displayName`, `email`, `status`, `role`.
6. **Chuyển `MeResponse` về trang bước 3:** `shared/api.ts` giải mã JSON và trả `MeResponse` cho `AccountSetupPage`.
7. *(Nhánh `verificationLevel == NONE`)* Nếu tài khoản chưa xác minh email (`FR-M01-03.08`), `AccountSetupPage` chuyển hướng về `/register/verify`.
8. *(Nhánh `verificationLevel == SETUP_COMPLETED`)* Nếu tài khoản đã hoàn tất bước 3 trước đó, `AccountSetupPage` chuyển hướng thẳng về trang chủ `/`.
9. *(Nhánh `verificationLevel == EMAIL_VERIFIED`)* Đúng trạng thái bước 3; `AccountSetupPage` hiển thị biểu mẫu `SCR-M01-03` (`gradeLevel` mặc định `null`, `displayName` rỗng ở luồng email hoặc điền sẵn nếu có từ Google).
10. *(Tùy chọn ảnh đại diện)* Chủ tài khoản chọn một tệp ảnh trên thành phần `AvatarUpload`.
11. *(Tùy chọn ảnh đại diện)* `AvatarUpload` gọi `shared/api.ts#checkUpload(file, ["image"])` để kiểm nhanh MIME và dung lượng.
12. *(Nhánh ảnh sai định dạng hoặc > 5 MB)* Nếu tệp là GIF/định dạng không hỗ trợ hoặc quá 5 MB, `checkUpload` trả `"FILE_TYPE_NOT_ALLOWED"` hoặc `"FILE_TOO_LARGE"`.
13. *(Nhánh ảnh không hợp lệ)* `AvatarUpload` báo lỗi ngay dưới khung ảnh và không gắn tệp lỗi vào state.
14. *(Nhánh ảnh hợp lệ)* Với tệp JPEG/PNG/WebP `≤ 5 MB`, `checkUpload` trả `null`.
15. *(Nhánh ảnh hợp lệ)* `AvatarUpload` gọi `onChange(file)` lên `AccountSetupPage` để lưu `avatarFile` và dựng xem trước hình tròn.
16. **Nhập dữ liệu hồ sơ và bấm Hoàn tất:** Chủ tài khoản nhập `username`, `displayName` và các trường tùy chọn (`bio`, `gradeLevel`) rồi bấm **Hoàn tất**.
17. **Kiểm tra nhanh và đóng gói `FormData`:** `AccountSetupPage` kiểm sơ bộ phía client và tạo `FormData` chứa JSON part `data` cùng tệp tùy chọn `avatar`.
18. **Gọi hàm nghiệp vụ hoàn tất bước 3:** `AccountSetupPage` gọi `user/api.ts#completeSetup(input, avatarFile)`.
19. **Chuyển `FormData` sang lớp gọi HTTP:** `user/api.ts` gọi `apiFetch("/me/setup", { method: "PUT", body: formData })`.
20. **Gửi request `multipart/form-data` lên máy chủ:** `shared/api.ts` gửi `PUT /api/v1/me/setup` kèm Bearer JWT tới `Server (/api/v1)`.
21. *(Tùy chọn `401 TOKEN_EXPIRED`)* Nếu access token vừa hết hạn 1 giờ, máy chủ trả `401 ProblemDetail { code: "TOKEN_EXPIRED" }`.
22. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/api.ts` gọi `shared/auth.ts#refreshOnce()` dưới khóa `navigator.locks("ishare-refresh")` để làm mới phiên an toàn giữa các tab.
23. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/auth.ts` gửi `POST /api/v1/auth/refresh` kèm cookie HttpOnly `ISHARE_RT`.
24. *(Tùy chọn `401 TOKEN_EXPIRED`)* Máy chủ xoay vòng phiên và trả `200 AuthResponse` cùng `Set-Cookie` mới.
25. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/api.ts` tự động gửi lại `PUT /api/v1/me/setup` với `accessToken` mới mà không làm mất dữ liệu biểu mẫu.
26. *(Nhánh `200 OK`)* Máy chủ hoàn tất cập nhật `User` và `Profile`, trả `200 SetupResponse` với `verificationLevel: "SETUP_COMPLETED"`.
27. *(Nhánh `200 OK`)* `shared/api.ts` giải mã và trả `SetupResponse` về `AccountSetupPage`.
28. *(Nhánh `200 OK`)* `AccountSetupPage` gọi `shared/auth.ts#updateSessionUser({ username, displayName, avatarUrl }, null)` đồng bộ thông tin phiên và xóa `nextStep`.
29. *(Nhánh `200 OK`)* `AccountSetupPage` điều hướng người dùng sang trang chủ `/` (`SCR-M14-01`).
30. *(Nhánh `400 VALIDATION_FAILED`)* Nếu dữ liệu vi phạm kiểm tra máy chủ, máy chủ trả `400 ProblemDetail` kèm mảng `errors[]`.
31. *(Nhánh `400 VALIDATION_FAILED`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage` xử lý cục bộ.
32. *(Nhánh `400 VALIDATION_FAILED`)* `AccountSetupPage` hiển thị lỗi cạnh đúng các trường trong `errors[]` và giữ nguyên giá trị đã nhập.
33. *(Nhánh `409 USERNAME_TAKEN`)* Nếu `username` đã trùng không phân biệt hoa/thường (kể cả tài khoản `DELETED`), máy chủ trả `409 ProblemDetail { code: "USERNAME_TAKEN" }`.
34. *(Nhánh `409 USERNAME_TAKEN`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage`.
35. *(Nhánh `409 USERNAME_TAKEN`)* `AccountSetupPage` hiển thị lỗi `"Username đã có người dùng"` dưới ô `Username`.
36. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* Nếu tệp ảnh vượt `5 MB`, máy chủ trả `413 ProblemDetail { code: "PAYLOAD_TOO_LARGE", maxBytes }`.
37. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage`.
38. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* `AccountSetupPage` báo `"Ảnh tối đa 5 MB"` ngay dưới `AvatarUpload`.
39. *(Nhánh lỗi toàn hệ thống `403`/`503`/`401`)* Khi chưa xác minh email (`ONBOARDING_REQUIRED`), hệ thống bảo trì (`MAINTENANCE`), hoặc hết phiên (`UNAUTHENTICATED`), máy chủ trả `ProblemDetail` tương ứng.
40. *(Nhánh lỗi toàn hệ thống)* `shared/api.ts` phát `emitGlobal(ApiError)` sang `AppGate`.
41. *(Nhánh lỗi toàn hệ thống)* `AppGate` điều hướng người dùng tới `/register/verify`, `MaintenancePage` hoặc `/login?next=/register/setup`.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tạo tài khoản email (Luồng 1):** `Client` gửi `POST /api/v1/auth/register` kèm `{ email, password, policyVersionId }` tới bộ lọc bảo mật `RequestGateFilter`.
2. *(Nhánh `MAINTENANCE_MODE == ON` — `E6`)* Khi chế độ bảo trì đang bật (`FR-M01-01.12`), `RequestGateFilter` chặn ngay trước controller và trả `503 MAINTENANCE` (không ghi bất kỳ dữ liệu nào vào DB).
3. *(Nhánh bảo trì tắt)* `RequestGateFilter` chuyển request tới `AuthController.register(RegisterRequest)`.
4. **Ủy thác xử lý đăng ký cho tầng dịch vụ:** `AuthController` chuẩn hóa `email` (trim + lowercase), **giữ nguyên khoảng trắng của `password`**, tạo `RegisterCommand` và gọi `AuthServiceImpl.register(RegisterCommand)`.
5. **Kiểm tra công tắc tạm dừng và định dạng đầu vào:** Ngoài giao dịch DB, `AuthServiceImpl` kiểm tra `REGISTRATION_PAUSED`, định dạng email và độ dài mật khẩu `8–64` ký tự (không cắt khoảng trắng theo `FR-M01-01.11`).
6. **Xác minh phiên bản chính sách được đồng ý:** `AuthServiceImpl` gọi `PolicyServiceImpl.requireCurrentVersion(policyVersionId)` để đảm bảo `policyVersionId` khớp đúng phiên bản chính sách hiện hành mới nhất (`FR-M01-01.14`).
7. **Nhận thực thể `PolicyVersion` hiện hành:** `PolicyServiceImpl` trả về `PolicyVersion` hợp lệ để gắn vào bản ghi `PolicyConsent`.
8. **Kiểm tra trùng email:** `AuthServiceImpl` gọi `UserRepository.existsByEmailIgnoreCase(email)` để phát hiện sớm email đã có tài khoản.
9. **Nhận kết quả kiểm tra email:** `UserRepository` trả `boolean exists` về `AuthServiceImpl`.
10. *(Nhánh vi phạm công tắc / validation / email trùng — `E1–E5`)* `AuthServiceImpl` ném `BusinessException` và để `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ thành `403 REGISTRATION_PAUSED`, `400 VALIDATION_FAILED` hoặc `409 EMAIL_TAKEN` về `Client` (no-write rejection).
11. *(Nhánh hợp lệ — bắt đầu lưu nguyên tử)* Sau khi băm mật khẩu bằng `PasswordEncoder` **ngoài TX DB** (tránh giữ kết nối DB lúc BCrypt chạy), `AuthServiceImpl` mở `TransactionTemplate` và gọi `UserRepository.save(User.createEmailUser(email, hash, now))`.
12. **Nhận thực thể `User` đã lưu:** `UserRepository` trả `User` mới ở trạng thái `ACTIVE`, vai trò `USER`, mức xác minh `NONE` (`isRoot = false`, `totalPoints = 0`).
13. **Lưu bằng chứng đồng ý chính sách:** Trong cùng giao dịch, `AuthServiceImpl` gọi `PolicyConsentRepository.save(PolicyConsent.create(user, policyVersion, now))` để ghi bảng `policy_consents`.
14. **Xác nhận lưu `PolicyConsent`:** `PolicyConsentRepository` trả về `PolicyConsent` đã persist.
15. **Khởi tạo magic link xác minh trong cùng giao dịch:** `AuthServiceImpl` gọi `EmailVerificationServiceImpl.createLinkInTx(user, now)` để sinh token ngẫu nhiên 32 byte (`TokenHasher.newOpaqueToken`) và băm SHA-256 trước khi lưu.
16. **Lưu thực thể `MagicLink`:** `EmailVerificationServiceImpl` gọi `MagicLinkRepository.save(MagicLink.createVerification(user, sha256(rawToken), now))` với `purpose = EMAIL_VERIFICATION` và `isUsed = false`.
17. **Xác nhận lưu `MagicLink` đầu tiên (`L1`):** `MagicLinkRepository` trả `MagicLink (L1)` về `EmailVerificationServiceImpl`; kết thúc khối `TransactionTemplate` và commit nguyên tử 3 bảng `users`, `policy_consents`, `magic_links` (nếu hai request cùng email đua tranh `UNIQUE`, Spring rollback sạch cả 3 bảng và trả `409 EMAIL_TAKEN`).
18. **Gửi email xác minh sau commit:** Khi dữ liệu đã chắc chắn commit vào PostgreSQL (theo `ARCH-001` §5.5), `AuthServiceImpl` gọi `EmailVerificationServiceImpl.deliverVerificationEmail(email, rawToken)`.
19. **Phát email trực tiếp qua SMTP:** `EmailVerificationServiceImpl` dựng đường dẫn `${frontendBaseUrl}/verify-email?token=${rawToken}` và gọi `SmtpMailGateway.send(email, subject, verifyLink)` (không qua hàng đợi M07 để email đến tức thời).
20. **Nhận kết quả gửi SMTP:** `SmtpMailGateway` hoàn tất gửi thư (hoặc nếu gặp `MailException` theo `GAP-SC-M01-008`, service ghi log cảnh báo và đặt `verificationEmailSent = false` để người dùng vẫn sang màn hình chờ bấm gửi lại).
21. **Trả kết quả đăng ký về controller:** `AuthServiceImpl` đóng gói `RegisterResult` trả về `AuthController`.
22. **Phản hồi `201 Created`:** `AuthController` trả `201 Created RegisterResponse` (gồm `email`, `verificationSentAt`, `resendCooldownSeconds = 60`, `verificationEmailSent`) về `Client`.
23. **Tiếp nhận yêu cầu gửi lại email xác minh (Luồng 2):** `Client` gửi `POST /api/v1/auth/register/resend { email }` tới `AuthController`.
24. **Ủy thác xử lý gửi lại:** `AuthController` chuẩn hóa email và gọi `EmailVerificationServiceImpl.resend(email)` (không bị chặn bởi `REGISTRATION_PAUSED` theo `FR-M01-01.09`).
25. **Đọc tài khoản theo email:** `EmailVerificationServiceImpl` gọi `UserRepository.findByEmailIgnoreCase(email)` để tìm tài khoản cần phát link mới.
26. **Nhận kết quả tìm tài khoản:** `UserRepository` trả `Optional<User>` (managed entity; nếu không tồn tại hoặc không phải `ACTIVE/NONE`, service trả `200` im lặng chống lộ email).
27. *(Tùy chọn khi tài khoản `ACTIVE` và `verificationLevel == NONE`)* Mở `TransactionTemplate`, `EmailVerificationServiceImpl` gọi `MagicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)` để lấy liên kết gần nhất `L1` làm mốc tính giới hạn 60 giây.
28. **Nhận magic link gần nhất (`L1`):** `MagicLinkRepository` trả `Optional<MagicLink> (L1)` chứa dấu thời gian `sentAt`.
29. *(Nhánh chưa đủ 60 giây — `E44`)* Nếu `now - L1.sentAt < 60 giây`, `EmailVerificationServiceImpl` tính `retryAfterSeconds` và ném `BusinessException(RATE_LIMITED)` → `ApiExceptionHandler` trả `429 RATE_LIMITED` kèm header `Retry-After` mà không ghi DB, giữ nguyên hiệu lực của `L1`.
30. *(Nhánh đủ 60 giây — `E42`, `E43`)* `EmailVerificationServiceImpl` gọi `MagicLinkRepository.invalidateUnusedByUserAndPurpose(userId, EMAIL_VERIFICATION)` đánh dấu `is_used = true` cho các link chưa dùng trước đó nhằm vô hiệu hoàn toàn `L1`.
31. **Lưu magic link mới (`L2`):** Trong cùng giao dịch, `EmailVerificationServiceImpl` tạo token ngẫu nhiên mới, băm SHA-256 và gọi `MagicLinkRepository.save(MagicLink.createVerification(user, sha256(rawToken2), now))`.
32. **Xác nhận lưu `L2` và commit TX:** `MagicLinkRepository` trả `MagicLink (L2)` và `TransactionTemplate` commit nguyên tử việc vô hiệu `L1` + chèn `L2`.
33. **Gửi email chứa link `L2` sau commit:** Sau khi commit DB, `EmailVerificationServiceImpl` gọi `SmtpMailGateway.send(email, subject, verifyLink2)`.
34. *(Nhánh SMTP lỗi sau commit — `GAP-SC-M01-008`)* `SmtpMailGateway` ném `MailException` do lỗi hạ tầng gửi thư.
35. *(Nhánh SMTP lỗi sau commit)* `EmailVerificationServiceImpl` ném `BusinessException(SERVICE_UNAVAILABLE)` → `Client` nhận `503 SERVICE_UNAVAILABLE` (ca **committed non-2xx**: DB đã lưu `L2` và vô hiệu `L1`, không giả vờ rollback).
36. *(Nhánh SMTP thành công)* `SmtpMailGateway` xác nhận gửi thư thành công (`OK`).
37. *(Nhánh SMTP thành công)* `EmailVerificationServiceImpl` trả `ResendResult(sentAt, 60)` về `AuthController`.
38. *(Nhánh SMTP thành công)* `AuthController` trả `200 OK ResendVerificationResponse` về `Client`.
39. **Tiếp nhận yêu cầu xác minh magic link (Luồng 3):** `Client` gửi `POST /api/v1/auth/verify-email { token, device }` tới `AuthController`.
40. **Ủy thác xác minh token:** `AuthController` gọi `EmailVerificationServiceImpl.verify(rawToken, device)`.
41. **Tra cứu `MagicLink` theo bản băm SHA-256:** `EmailVerificationServiceImpl` băm `tokenHasher.hash(rawToken)`, mở `TransactionTemplate` và gọi `MagicLinkRepository.findByToken(tokenHash)`.
42. **Nhận thực thể `MagicLink` kèm `User`:** `MagicLinkRepository` trả `Optional<MagicLink>` ở trạng thái managed cùng quan hệ `User` trong persistence context.
43. **Tra cứu liên kết mới nhất của tài khoản:** `EmailVerificationServiceImpl` gọi `MagicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)` để phân biệt liên kết đã bị thay thế (`REPLACED`) với liên kết đã dùng (`USED`).
44. **Nhận `latestLink`:** `MagicLinkRepository` trả `Optional<MagicLink> (latestLink)` về `EmailVerificationServiceImpl`.
45. *(Nhánh link bị link mới hơn thay thế — `E9`, `E41`)* Nếu `latestLink.id != link.id`, service ném lỗi `409 MAGIC_LINK_USED` kèm `reason = "REPLACED"` về `Client` (no-write).
46. *(Nhánh link đã dùng hoặc tài khoản không còn `NONE` — `E10`, `E40`)* Nếu `link.isUsed == true` hoặc `user.verificationLevel != NONE`, service ném lỗi `409 MAGIC_LINK_USED` kèm `reason = "USED"` về `Client` (giữ nguyên trạng thái tài khoản, không hạ về `NONE`).
47. *(Nhánh link quá 1 giờ — `E8`, `E39`)* Nếu `now.isAfter(link.sentAt + 1h)`, service ném lỗi `409 MAGIC_LINK_EXPIRED` về `Client` (no-write).
48. *(Nhánh link hợp lệ — `M6`, `E38`)* `EmailVerificationServiceImpl` gọi hai hàm miền `link.markUsed()` (`isUsed = true`) và `user.markEmailVerified()` (chuyển `verificationLevel` từ `NONE → EMAIL_VERIFIED`) trên các thực thể managed.
49. **Mở phiên đăng nhập ngay trong cùng giao dịch:** `EmailVerificationServiceImpl` gọi `SessionServiceImpl.open(user, device)` để tạo `LoginSession` (`refreshToken` băm SHA-256, hạn 30 ngày) và phát JWT HS256 hạn 1 giờ (`GAP-SC-M01-002` / `ARCH-001` §8.1).
50. **Nhận cặp token phiên mới:** `SessionServiceImpl` trả `IssuedSession` (gồm `accessToken` và `rawRefreshToken`) về `EmailVerificationServiceImpl`.
51. **Commit nguyên tử và xóa cache cổng chặn:** `TransactionTemplate` commit đồng thời `UPDATE magic_links`, `UPDATE users` (qua Hibernate dirty-checking) và `INSERT login_sessions`; ngay sau commit, service gọi `AccountGate.evict(user.id)` và trả `AuthSessionResult` về `AuthController`.
52. **Gắn cookie refresh và phản hồi `200 OK`:** `AuthController` đặt header `Set-Cookie: ISHARE_RT` (HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`) qua `RefreshCookies` và trả `200 OK AuthResponse (nextStep = "SETUP")` về `Client`.

<!-- sequence-steps:authored:end -->

#### Bước 3 — `PUT /api/v1/me/setup` dùng chung

Sơ đồ tuần tự Server cho bước 3 được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Server bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-server-cho-put-apiv1mesetup):

[![Sơ đồ tuần tự Server dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-server-sequence.svg)](../M01_common/diagrams/setup-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu thiết lập bước 3:** `Client (AccountSetupPage)` gửi `PUT /api/v1/me/setup` kèm Bearer JWT và thân `multipart/form-data` (phần JSON `data` + tệp `avatar` tùy chọn) tới `RequestGateFilter`.
2. **Kiểm tra cổng bảo mật theo phiên và CSDL:** `RequestGateFilter` gọi `AccountGateImpl.check(userId, sessionId, "/api/v1/me/setup")` để kiểm tra công tắc `MAINTENANCE_MODE`, phiên `sid`, vai trò DB hiện hành và trạng thái tài khoản.
3. *(Nhánh bị chặn tại cổng)* Nếu hệ thống đang bảo trì (tài khoản khác `ADMIN`), phiên `sid` đã bị thu hồi/hết hạn, hoặc tài khoản đang `BANNED`, `AccountGateImpl` trả `GateResult` từ chối tương ứng.
4. *(Nhánh bị chặn tại cổng)* `RequestGateFilter` dừng request trước controller và ghi `503 MAINTENANCE`, `401 UNAUTHENTICATED` hoặc `403 ACCOUNT_BANNED` về `Client` (no-write).
5. *(Nhánh hợp lệ đi vào allowlist)* Vì `PUT /api/v1/me/setup` thuộc allowlist của bước onboarding, `AccountGateImpl` trả `GateResult(ONBOARDING_REQUIRED hoặc ALLOW, currentRole)` về cho bộ lọc.
6. **Chuyển tiếp request tới controller:** `RequestGateFilter` cập nhật `authorities` theo vai trò DB hiện tại và chuyển request vào `MeController.completeSetup(req, avatar)`.
7. **Ủy thác tầng dịch vụ:** `MeController` lấy `userId` từ `CurrentUser.require()`, dựng `SetupCommand` và gọi `AccountServiceImpl.completeSetup(userId, SetupCommand, avatar)`.
8. **Kiểm tra dữ liệu và kiểm trùng `username` ngoài giao dịch DB:** `AccountServiceImpl` kiểm tra toàn bộ ràng buộc trường (`username`, `displayName`, `bio` grapheme ≤ 155, `gradeLevel`) rồi gọi `UserRepository.existsByUsernameLower(username.toLowerCase())` kiểm trùng không phân biệt hoa/thường (kể cả tài khoản `DELETED`).
9. **Nhận kết quả kiểm tra `username`:** `UserRepository` trả `boolean exists` về `AccountServiceImpl`.
10. *(Nhánh dữ liệu sai hoặc trùng `username`)* `AccountServiceImpl` ném `BusinessException(VALIDATION_FAILED)` hoặc `BusinessException(USERNAME_TAKEN)`; `ApiExceptionHandler` ánh xạ thành `400 VALIDATION_FAILED (errors[])` hoặc `409 USERNAME_TAKEN` về `Client` (no-write).
11. *(Nhánh hợp lệ — tùy chọn có tệp `avatar`)* Vẫn ngoài giao dịch DB, `AccountServiceImpl` gọi `CloudinaryFileStorage.store(avatar, UploadPolicy.AVATAR, "avatars")` để kiểm định dạng/magic bytes, giới hạn 5 MB và tải ảnh lên Cloudinary.
12. *(Nhánh ảnh sai định dạng hoặc quá 5 MB)* Nếu tệp sai loại (kể cả GIF) hoặc vượt `5 MB`, lỗi từ `CloudinaryFileStorage` được ánh xạ thành `400 VALIDATION_FAILED` hoặc `413 PAYLOAD_TOO_LARGE` mà không mở TX DB.
13. *(Nhánh tải ảnh thành công)* `CloudinaryFileStorage` trả về `StoredFile(url, publicId)` dùng cho bước lưu `Profile` và dự phòng xóa bù nếu TX DB sau đó rollback.
14. **Mở giao dịch DB và đọc `User`:** `AccountServiceImpl` mở `TransactionTemplate` và gọi `UserRepository.findById(userId)`.
15. **Nhận thực thể `User` managed:** `UserRepository` trả về `Optional<User>` đã được Hibernate ORM hydrate ngầm.
16. *(Nhánh sai điều kiện trạng thái — tùy chọn dọn ảnh)* Nếu `status != ACTIVE` hoặc `verificationLevel == NONE` và đã tải ảnh trước đó, `AccountServiceImpl` gọi bù `CloudinaryFileStorage.delete(storedFile.publicId)`.
17. *(Nhánh sai điều kiện trạng thái)* Giao dịch rollback không ghi DB; `ApiExceptionHandler` trả `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL")` hoặc `403 FORBIDDEN` về `Client`.
18. *(Nhánh hợp lệ `ACTIVE` và `EMAIL_VERIFIED`)* `AccountServiceImpl` gọi hàm miền `User.completeSetup(username, trimmedDisplayName)` để gán `username` (giữ hoa/thường), `displayName` đã trim và nâng `verificationLevel = SETUP_COMPLETED`.
19. **Tạo và lưu thực thể `Profile`:** Trong cùng giao dịch, `AccountServiceImpl` tạo `Profile.create(user, avatarUrl, normalizedBio, gradeLevel)` và gọi `ProfileRepository.save(...)`.
20. **Xác nhận lưu `Profile`:** `ProfileRepository` trả về bản ghi `Profile` đã được persist.
21. *(Nhánh đua tranh `lower(username)` — tùy chọn dọn ảnh)* Nếu hai request song song đụng chỉ mục duy nhất `uq_users_username_lower` ném `DataIntegrityViolationException`, Spring rollback toàn bộ TX và `AccountServiceImpl` gọi `CloudinaryFileStorage.delete(storedFile.publicId)` để xóa ảnh mồ côi.
22. *(Nhánh đua tranh `lower(username)`)* `AccountServiceImpl` ném `BusinessException(USERNAME_TAKEN)` để `ApiExceptionHandler` trả `409 USERNAME_TAKEN` về `Client`.
23. *(Nhánh commit thành công)* Hibernate dirty-checking tự động flush `UPDATE users` cùng `INSERT profiles` khi commit TX; ngay sau commit, `AccountServiceImpl` gọi `AccountGateImpl.evict(userId)` để làm mới cache cổng chặn.
24. **Trả kết quả dịch vụ:** `AccountServiceImpl` trả bản ghi `SetupResult` (tách khỏi JPA entity) về `MeController`.
25. **Phản hồi `200 OK`:** `MeController` ánh xạ sang `SetupResponse` và trả `200 OK` về `Client (AccountSetupPage)`.

<!-- sequence-steps:authored:end -->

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
