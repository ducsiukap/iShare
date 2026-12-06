<!-- [Vietnamese Doc] Chi tiết triển khai cho biến thể M01 — Đăng ký tài khoản bằng Google. -->

# M01 — Đăng ký tài khoản bằng Google — chi tiết triển khai

- **Biến thể đã xác nhận:** `M01_google-registration` — Đăng ký tài khoản mới bằng Google ID token qua đồng ý chính sách hai pha (`SIGNUP_CONSENT_REQUIRED` → `GoogleSignupConsentDialog`) → thiết lập bước 3 (`SCR-M01-03`), cùng nhánh tự liên kết khi email Google trùng tài khoản email sẵn có (`DEC-010`, `FR-M01-04.04/.05/.09/.11`).
- **Tác nhân:** Guest (`ACT-001`) ở bước bấm nút Google và hộp thoại đồng ý chính sách; Dịch vụ xác thực Google (`ACT-004`) cấp ID token đã xác minh; chuyển ngữ cảnh Chủ tài khoản đã có phiên (`ACT-002`) tại bước 3; dịch vụ SMTP (`ACT-005`) gửi email sự kiện `GOOGLE_LINKED` bất đồng bộ qua `EmailQueueJob` (M07) ở nhánh tự liên kết.
- **Kích hoạt:** Guest chọn nút Google trên `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`).
- **Phạm vi:** Lấy và xác thực Google ID token (`GoogleIdTokenVerifier`), quy trình hai pha tạo tài khoản Google (`ACTIVE/USER/EMAIL_VERIFIED`, không mật khẩu, điền sẵn tên Google), nhánh tự liên kết tài khoản email sẵn có (`NONE → EMAIL_VERIFIED`, ghi `Notification` + xếp `NotificationEmail` cùng TX và đẩy SSE sau commit), mở `LoginSession`, và nối sang giai đoạn dùng chung bước 3 (`PUT /api/v1/me/setup`).
- **Tiền điều kiện:** Thiết bị `P01` chưa có phiên đăng nhập; ứng dụng đã cấu hình `VITE_GOOGLE_CLIENT_ID` (FE) và `ISHARE_GOOGLE_CLIENT_ID` (BE).
- **Kết quả nghiệp vụ:**
  - *Tạo mới:* Tài khoản Google đạt `ACTIVE / USER / SETUP_COMPLETED` (`password = null`, `google_link = sub`), có `PolicyConsent` bản hiện hành, `LoginSession` trên `P01`, `username` người dùng tự đặt, `displayName` có thể giữ/sửa từ tên Google, và `Profile` được tạo.
  - *Tự liên kết:* Tài khoản email sẵn có gắn thêm `google_link = sub`, không tạo tài khoản thứ hai, nếu đang `NONE` thì chuyển `EMAIL_VERIFIED` và tới bước 3, có thông báo in-app + email hàng đợi `GOOGLE_LINKED`.
- **Baseline SC/US:** `SC-M01-001` (`E16–E26`), `SC-M01-007` (`E68–E79`); `UC-M01-020`, `UC-M01-004`, `UC-M01-015`, `UC-M01-017`, `UC-M01-018`, `UC-M01-003`, `UC-M01-013`.
- **Liên kết tài liệu:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

---

## Yêu cầu và hợp đồng thiết kế

### Truy vết nhánh nghiệp vụ sang yêu cầu và thao tác

| Nhánh / thay đổi trạng thái | Nguồn FR / BR / SC | Thao tác phân tích và endpoint HTTP |
|---|---|---|
| Pha 1: xác thực Google ID token với email mới → trả `SIGNUP_CONSENT_REQUIRED`, không ghi DB | `FR-M01-04.01/07/12`, `BR-M01-03/08`, `SC-M01-001/E16.1–E16.4, E17` | `A05` (`POST /api/v1/auth/google`, `acceptedPolicyVersionId = null`) |
| Đọc Privacy Policy/ToS từ `GoogleSignupConsentDialog`, quay lại giữ nguyên ngữ cảnh đồng ý | `FR-M01-01.04`, `FR-M01-15.01..09`, `SC-M01-001/E21` | `A10` (`GET /api/v1/policies/current`) — xem [M01-00 S1](../M01_common/detail.md#giai-đoạn-dùng-chung-s1--đọc-trang-privacy-policytos-từ-điểm-đồng-ý-scr-m01-09) |
| Chặn tạo tài khoản Google mới khi `REGISTRATION_PAUSED=ON` hoặc `MAINTENANCE_MODE=ON` | `FR-M01-04.10`, `FR-M01-01.12`, `BR-M01-33/37`, `SC-M01-001/E18, E19` | `A05`/`A06` (`POST /api/v1/auth/google`) |
| Pha 2: tạo tài khoản Google (`ACTIVE/USER/EMAIL_VERIFIED`, `password=null`, `googleLink=sub`, điền sẵn tên Google) + `PolicyConsent` + mở `LoginSession` | `FR-M01-04.01/02/03/08/13`, `FR-M01-01.02`, `BR-M01-01/08`, `SC-M01-001/E16.5–E16.6` | `A06` (`POST /api/v1/auth/google`, có `acceptedPolicyVersionId`) |
| Nhánh tự liên kết email sẵn có: không hỏi xác nhận, cho phép khi `REGISTRATION_PAUSED=ON`, nâng `NONE → EMAIL_VERIFIED`, ghi `Notification` + xếp `NotificationEmail` (`GOOGLE_LINKED`), áp cổng trạng thái (`DEACTIVATED`/`MAINTENANCE` từ chối) | `FR-M01-04.04/05/06/08/09/11`, `FR-M01-05.01/04/19`, `FR-M07-04.01/03`, `BR-M01-09/18/33/37`, `SC-M01-001/E20`, `SC-M01-007/E68–E72` | `A05` + `A07` (`POST /api/v1/auth/google` qua `AccountWorkflowController`) |
| Hoàn tất bước 3 (`EMAIL_VERIFIED → SETUP_COMPLETED`), giữ/sửa `displayName` Google, đặt `username` và tùy chọn `Profile` | `FR-M01-03.01..14`, `FR-M01-04.02/03`, `SC-M01-001/E16.7–E16.8, E22–E26`, `SC-M01-007/E68.5–E79` | `A11` (`GET /api/v1/me`), `A12` (`PUT /api/v1/me/setup`) — xem [M01-00 S2](../M01_common/detail.md#giai-đoạn-dùng-chung-s2--thiết-lập-tài-khoản-bước-3-scr-m01-03) |

### Biểu đồ lớp Client

Biểu đồ lớp Client hợp nhất dưới đây thể hiện hai màn hình khởi đầu (`RegisterPage`, `LoginPage`), bộ thành phần Google (`GoogleLoginButton`, `GoogleSignupConsentDialog`), bước 3 dùng chung (`AccountSetupPage`), lối đọc chính sách (`PolicyPage`), cùng `shared/auth.ts` (mở rộng `loginWithGoogle` nhận `acceptedPolicyVersionId?`), `user/api.ts`, `shared/api.ts` và `AppGate`.

```mermaid
classDiagram
    class RegisterPage {
        <<page SCR-M01-01>>
        +GoogleLoginButton googleLoginButton
        +InlineAlert pausedAlert
        +InlineAlert googleErrorAlert
        +GoogleSignupConsentDialog consentDialog
        -Nullable~GoogleConsentChallenge~ pendingConsent
        -boolean isRegistrationPaused
        -Nullable~UiError~ googleError
        +handleGoogleIdToken(idToken: string) void
        +handleConsentConfirm(policyVersionId: number) void
        +handleConsentCancel() void
    }

    class LoginPage {
        <<page SCR-M01-04>>
        +GoogleLoginButton googleLoginButton
        +InlineAlert authAlert
        +GoogleSignupConsentDialog consentDialog
        -Nullable~GoogleConsentChallenge~ pendingConsent
        -Nullable~UiError~ authError
        +handleGoogleIdToken(idToken: string) void
        +handleConsentConfirm(policyVersionId: number) void
        +handleConsentCancel() void
    }

    class GoogleLoginButton {
        <<feature component>>
        +GoogleButton button
        +string label
        +boolean disabled
        -boolean isGisReady
        -boolean isPending
        +onIdToken(idToken: string) void
        +onProviderError(reason: string) void
    }

    class GoogleSignupConsentDialog {
        <<feature component>>
        +Dialog dialog
        +Checkbox consentCheckbox
        +Link policyLink
        +Button cancelButton
        +Button confirmButton
        +boolean open
        +string email
        +number policyVersionId
        +boolean isSubmitting
        -boolean checked
        -Nullable~string~ consentError
        +onConfirm(policyVersionId: number) void
        +onCancel() void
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
        -Record~string,string~ fieldErrors
        +handleSubmit() void
    }

    class PolicyPage {
        <<page SCR-M01-09>>
        +TableOfContents toc
        -Nullable~PolicyVersionResponse~ policy
    }

    class SharedAuth {
        <<shared auth>>
        -Nullable~string~ accessToken
        -SessionState state
        +loginWithGoogle(idToken: string, acceptedPolicyVersionId: Nullable~number~) Promise~AuthResponse~
        +updateSessionUser(patch: Partial~SessionUser~, nextStep: Nullable~OnboardingStep~) void
        +refreshOnce() Promise~boolean~
        +clearSession() void
        +useSession() SessionSnapshot
    }

    class UserApi {
        <<feature api>>
        +getPublicConfig() Promise~PublicConfigMap~
        +getCurrentPolicy() Promise~PolicyVersionResponse~
        +getMe() Promise~MeResponse~
        +completeSetup(input: SetupInput, avatar: Nullable~File~) Promise~SetupResponse~
    }

    class SharedApi {
        <<shared api>>
        +apiFetch(path: string, options: RequestOptions) Promise~T~
        +checkUpload(file: File, kinds: List~UploadKind~) Nullable~UploadErrorCode~
        +onGlobalError(listener: GlobalErrorListener) void
    }

    class AppGate {
        <<app guard>>
        -Gate gate
        +handleGlobalError(error: ApiError) void
    }

    RegisterPage *-- GoogleLoginButton
    RegisterPage *-- GoogleSignupConsentDialog
    LoginPage *-- GoogleLoginButton
    LoginPage *-- GoogleSignupConsentDialog
    GoogleSignupConsentDialog ..> PolicyPage : mở /policy
    RegisterPage ..> AccountSetupPage : nextStep == SETUP
    LoginPage ..> AccountSetupPage : nextStep == SETUP
    RegisterPage --> SharedAuth : loginWithGoogle
    LoginPage --> SharedAuth : loginWithGoogle
    RegisterPage --> UserApi : usePublicConfig
    AccountSetupPage --> UserApi : useMe / useCompleteSetupMutation
    AccountSetupPage --> SharedAuth : updateSessionUser
    AccountSetupPage --> SharedApi : checkUpload
    PolicyPage --> UserApi : useCurrentPolicy
    UserApi --> SharedApi : apiFetch
    SharedApi --> SharedAuth : getToken / refreshOnce
    AppGate ..> SharedApi : onGlobalError
    AppGate --> SharedAuth : clearSession
```

[![Biểu đồ lớp Client cho biến thể Đăng ký tài khoản bằng Google](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Biểu đồ lớp Server

Biểu đồ lớp Server hợp nhất tôn trọng tuyệt đối ranh giới phân tầng của `ARCH-001` v0.5 §5.2 và §5.19: `workflow` (điều phối trên cùng) gọi xuống `user` (tầng 2), `notification` (tầng 7) và `common` (tầng 1); `user` chỉ phụ thuộc `common`, hoàn toàn không import `notification` hay `workflow`.

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -FeatureSwitchService featureSwitchService
        -AccountGate accountGate
        -ProblemWriter problemWriter
        +doFilterInternal(req, res, chain) void
    }

    class AccountWorkflowController {
        <<workflow.controller>>
        -AccountWorkflowService accountWorkflowService
        -RefreshCookies refreshCookies
        +google(req: GoogleAuthRequest) ResponseEntity~AuthResponse~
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

    note for AccountWorkflowController "POST /api/v1/auth/google"
    note for MeController "GET /api/v1/me\nPUT /api/v1/me/setup"
    note for PolicyController "GET /api/v1/policies/current"

    class RefreshCookies {
        <<user.controller>>
        +issue(rawRefreshToken: String) ResponseCookie
        +clear() ResponseCookie
    }

    class AccountWorkflowServiceImpl {
        <<workflow.service.impl>>
        -AuthService authService
        -NotificationService notificationService
        -EmailQueueService emailQueueService
        -AccountGate accountGate
        -TransactionTemplate tx
        +loginWithGoogle(cmd: GoogleAuthCommand) AuthSessionResult
    }

    class AuthServiceImpl {
        <<user.service.impl>>
        -GoogleIdTokenVerifier googleVerifier
        -FeatureSwitchService switches
        -PolicyService policyService
        -SessionService sessionService
        -UserRepository userRepository
        -PolicyConsentRepository policyConsentRepository
        -Clock clock
        +verifyGoogleIdentity(idToken: String) GoogleIdentity
        +authenticateGoogleInTx(identity: GoogleIdentity, acceptedPolicyVersionId: Long, device: String) GoogleAuthOutcome
    }

    class GoogleIdTokenVerifier {
        <<user.service>>
        -String googleClientId
        +verify(idToken: String) GoogleIdentity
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

    class NotificationServiceImpl {
        <<notification.service.impl>>
        -NotificationRepository notificationRepository
        -SseService sseService
        +notify(recipientId: long, type: NotificationEventType, refs: NotificationRefs) SavedNotification
        +pushAfterCommit(saved: SavedNotification) void
    }

    class EmailQueueServiceImpl {
        <<notification.service.impl>>
        -NotificationEmailRepository notificationEmailRepository
        +enqueue(recipientId: long, type: EmailEventType, appealLink: String) void
    }

    class FeatureSwitchService {
        <<interface common.service>>
        +isOn(name: ConfigSwitchName) boolean
    }

    class AccountGate {
        <<interface common.service>>
        +check(userId: long, sessionId: long, path: String) GateResult
        +evict(userId: long) void
    }

    class SseService {
        <<interface common.service>>
        +send(userId: long, msg: SseMessage) void
    }

    class CloudinaryFileStorage {
        <<common.service>>
        +store(file: MultipartFile, policy: UploadPolicy, folder: String) StoredFile
        +delete(publicId: String) void
    }

    class TokenHasher {
        <<user.service>>
        +newOpaqueToken() String
        +hash(raw: String) String
    }

    class UserRepository {
        <<interface user.repository>>
        +findByGoogleLink(googleSub: String) Optional~User~
        +findByEmailIgnoreCase(email: String) Optional~User~
        +existsByUsernameLower(usernameLower: String) boolean
        +findById(id: Long) Optional~User~
        +save(user: User) User
    }

    class PolicyVersionRepository {
        <<interface user.repository>>
        +findTopByOrderByReleasedAtDesc() Optional~PolicyVersion~
    }

    class PolicyConsentRepository {
        <<interface user.repository>>
        +save(consent: PolicyConsent) PolicyConsent
    }

    class LoginSessionRepository {
        <<interface user.repository>>
        +save(session: LoginSession) LoginSession
    }

    class ProfileRepository {
        <<interface user.repository>>
        +findByUserId(userId: long) Optional~Profile~
        +save(profile: Profile) Profile
    }

    class NotificationRepository {
        <<interface notification.repository>>
        +save(notification: Notification) Notification
        +countByRecipientIdAndReadFalse(recipientId: long) long
    }

    class NotificationEmailRepository {
        <<interface notification.repository>>
        +save(email: NotificationEmail) NotificationEmail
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
        -String googleLink
        -Instant createdAt
        +createGoogleUser(email: String, googleSub: String, googleName: String, now: Instant) User
        +linkGoogle(googleSub: String) void
        +completeSetup(username: String, displayName: String) void
    }

    class PolicyConsent {
        <<entity policy_consents>>
        -Long id
        -User user
        -PolicyVersion policyVersion
        -Instant agreedAt
        +create(user: User, version: PolicyVersion, now: Instant) PolicyConsent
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

    class Profile {
        <<entity profiles>>
        -Long id
        -User user
        -String avatar
        -String bio
        -GradeLevel gradeLevel
        +create(user: User, avatar: String, bio: String, gradeLevel: GradeLevel) Profile
    }

    class Notification {
        <<entity notifications>>
        -Long id
        -Long recipientId
        -NotificationEventType eventType
        -boolean read
        -Instant occurredAt
    }

    class NotificationEmail {
        <<entity notification_emails>>
        -Long id
        -Long recipientId
        -EmailEventType eventType
        -EmailStatus status
        -int retryCount
    }

    RequestGateFilter --> FeatureSwitchService
    RequestGateFilter --> AccountGate
    AccountWorkflowController --> AccountWorkflowServiceImpl
    AccountWorkflowController --> RefreshCookies
    MeController --> AccountServiceImpl
    PolicyController --> PolicyServiceImpl

    AccountWorkflowServiceImpl --> AuthServiceImpl
    AccountWorkflowServiceImpl --> NotificationServiceImpl
    AccountWorkflowServiceImpl --> EmailQueueServiceImpl
    AccountWorkflowServiceImpl --> AccountGate

    AuthServiceImpl --> GoogleIdTokenVerifier
    AuthServiceImpl --> FeatureSwitchService
    AuthServiceImpl --> PolicyServiceImpl
    AuthServiceImpl --> SessionServiceImpl
    AuthServiceImpl --> UserRepository
    AuthServiceImpl --> PolicyConsentRepository

    SessionServiceImpl --> LoginSessionRepository
    SessionServiceImpl --> AccessTokenServiceImpl
    SessionServiceImpl --> TokenHasher
    AccountServiceImpl --> UserRepository
    AccountServiceImpl --> ProfileRepository
    AccountServiceImpl --> CloudinaryFileStorage
    AccountServiceImpl --> AccountGate
    PolicyServiceImpl --> PolicyVersionRepository
    NotificationServiceImpl --> NotificationRepository
    NotificationServiceImpl --> SseService
    EmailQueueServiceImpl --> NotificationEmailRepository

    UserRepository ..> User
    PolicyConsentRepository ..> PolicyConsent
    LoginSessionRepository ..> LoginSession
    ProfileRepository ..> Profile
    NotificationRepository ..> Notification
    NotificationEmailRepository ..> NotificationEmail

    User "1" o-- "0..*" LoginSession : R-M01-03
    User "1" o-- "0..*" PolicyConsent : R-M01-04
    User "1" o-- "1" Profile : R-M01-09 / R-M02-01
```

[![Biểu đồ lớp Server hợp nhất cho biến thể Đăng ký tài khoản bằng Google](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### Hợp đồng payload HTTP và lỗi (RFC 9457)

1. **`POST /api/v1/auth/google` — Pha 1 (chưa đồng ý chính sách):**
   - Request JSON:
     ```json
     {
       "idToken": "eyJhbGciOiJSUzI1NiIsImtpZCI6Ii...",
       "acceptedPolicyVersionId": null,
       "device": "Mozilla/5.0 ..."
     }
     ```
   - Response khi email Google chưa thuộc tài khoản nào — `409 Conflict` (`SIGNUP_CONSENT_REQUIRED`, không ghi DB):
     ```json
     {
       "type": "about:blank",
       "title": "Cần đồng ý chính sách để tạo tài khoản mới",
       "status": 409,
       "detail": "Email này chưa có tài khoản iShare. Vui lòng đồng ý với Điều khoản và Chính sách quyền riêng tư để tiếp tục.",
       "instance": "/api/v1/auth/google",
       "code": "SIGNUP_CONSENT_REQUIRED",
       "email": "binh.study@example.test",
       "policyVersionId": 2,
       "policyVersion": "2.0"
     }
     ```

2. **`POST /api/v1/auth/google` — Pha 2 (đã đồng ý chính sách) hoặc Nhánh tự liên kết:**
   - Request JSON (pha 2):
     ```json
     {
       "idToken": "eyJhbGciOiJSUzI1NiIsImtpZCI6Ii...",
       "acceptedPolicyVersionId": 2,
       "device": "Mozilla/5.0 ..."
     }
     ```
   - Response `200 OK` + Header `Set-Cookie: ISHARE_RT=<rawRefreshToken>; HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth; Max-Age=2592000`:
     ```json
     {
       "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
       "expiresAt": "2026-11-06T03:00:00Z",
       "user": {
         "id": 102,
         "username": null,
         "displayName": "Trần Bình",
         "avatarUrl": null,
         "role": "USER"
       },
       "nextStep": "SETUP"
     }
     ```
   - Lưu ý nhánh tự liên kết khi tài khoản email cũ đã `SETUP_COMPLETED`: `nextStep` trả `null`, `user.username` và `user.displayName` giữ nguyên giá trị cũ của tài khoản email.

3. **Các lỗi RFC 9457 liên quan:**
   - `403 REGISTRATION_PAUSED` *(đề xuất bổ sung `UserErrorCode`)*: tạo mới tài khoản Google khi `REGISTRATION_PAUSED=ON` (không áp cho nhánh tự liên kết tài khoản sẵn có — `FR-M01-04.11`).
   - `503 MAINTENANCE`: bảo trì bật với email mới (`FR-M01-01.12`) hoặc tài khoản sẵn có không phải `ADMIN` (`FR-M01-05.19`, `GAP-SC-M01-003`).
   - `403 ACCOUNT_DEACTIVATED` *(hoặc `FORBIDDEN` kèm `detail` gợi ý `/reactivate`)*: email trùng tài khoản `DEACTIVATED` (`SC-M01-007/E69`).
   - `401 UNAUTHENTICATED`: Google ID token sai chữ ký, sai `aud`, hết hạn hoặc `email_verified=false` (`GAP-SC-M01-007`).
   - `400 VALIDATION_FAILED`: `acceptedPolicyVersionId` không khớp phiên bản chính sách hiện hành (chính sách vừa cập nhật trong lúc mở dialog).

---

## Thực thi theo thứ tự lời gọi

### Bảng thực thi chi tiết (`POST /api/v1/auth/google` — Pha 1, Pha 2 và Tự liên kết)

> Giai đoạn bước 3 (`PUT /api/v1/me/setup`) dùng chung giữa hai biến thể; xem bảng thực thi chi tiết tại [M01-00 — Bảng thực thi giai đoạn S2](../M01_common/detail.md#bảng-thực-thi-theo-thứ-tự-lời-gọi--giai-đoạn-s2-put-apiv1mesetup).

| Thứ tự và chủ sở hữu | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| **G1.** `RegisterPage` / `LoginPage` → `GoogleLoginButton` | Guest bấm nút Google → Google Identity Services (`ACT-004`) xác thực và gọi callback với `idToken` | Nếu người dùng tự đóng popup Google → hủy im lặng; nếu Google trả lỗi (`GAP-SC-M01-007`) → hiện `InlineAlert` thử lại | Gọi `loginWithGoogle(idToken)` (`shared/auth.ts`) gửi `POST /api/v1/auth/google` |
| **G2.** `AccountWorkflowController` → `AccountWorkflowServiceImpl` | `google(@Valid GoogleAuthRequest req)` truyền `GoogleAuthCommand(req.idToken(), req.acceptedPolicyVersionId(), req.device())` tới `accountWorkflowService.loginWithGoogle(cmd)` | Request đi qua `RequestGateFilter` vì cùng URL hỗ trợ tài khoản `ADMIN` đăng nhập khi bảo trì (`FR-M01-05.19`); `MAINTENANCE_MODE` được kiểm bên trong service theo đúng email/vai trò | Gọi bước G3 |
| **G3.** `AccountWorkflowServiceImpl` → `AuthServiceImpl` → `GoogleIdTokenVerifier` (**ngoài TX DB**) | Gọi `authService.verifyGoogleIdentity(cmd.idToken())` → `googleVerifier.verify(idToken)` kiểm chữ ký RS256 theo JWKS Google, `aud == googleClientId`, `exp > now`, `email_verified == true` | **Không** mở TX DB khi gọi JWKS mạng. Nếu không hợp lệ → ném `BusinessException(UNAUTHENTICATED)` (`401`, no write) | Trả `GoogleIdentity(sub, emailLower, true, googleName)` |
| **G4.** `AccountWorkflowServiceImpl` (`TransactionTemplate`) → `AuthServiceImpl` | Mở 1 TX duy nhất qua `tx.execute(...)`, gọi `authService.authenticateGoogleInTx(identity, cmd.acceptedPolicyVersionId(), cmd.device())`:<br>1. `userRepository.findByGoogleLink(identity.googleSubject())`<br>2. Nếu trống, gọi `userRepository.findByEmailIgnoreCase(identity.email())` | Ba nhánh tách biệt hoàn toàn: **(a)** đã có `googleLink`, **(b)** trùng `email` của tài khoản email (`googleLink == null` — tự liên kết), **(c)** chưa có tài khoản nào (tạo mới Google) | Đi vào nhánh tương ứng ở G5a / G5b / G6 |
| **G5a.** *Nhánh email mới — Pha 1* (`AuthServiceImpl`) | Kiểm `switches.isOn(MAINTENANCE_MODE)` rồi `switches.isOn(REGISTRATION_PAUSED)`; khi `acceptedPolicyVersionId == null` gọi `policyService.current()` | `MAINTENANCE_MODE=ON` → `503 MAINTENANCE` (no write, `E19`). `REGISTRATION_PAUSED=ON` → `403 REGISTRATION_PAUSED` (no write, `E18`). Nếu ổn và chưa có `acceptedPolicyVersionId` → ném `BusinessException(SIGNUP_CONSENT_REQUIRED).with("email", email).with("policyVersionId", current.id).with("policyVersion", current.version)` (`409`, no write) | `ApiExceptionHandler` trả `409 SIGNUP_CONSENT_REQUIRED`; FE mở `GoogleSignupConsentDialog` (`E16.4`) |
| **G5b.** *Nhánh email mới — Pha 2* (`GoogleSignupConsentDialog` → `AuthServiceImpl`) | Guest đọc `/policy` (tùy chọn `E21`), đánh dấu checkbox và bấm `"Tạo tài khoản"` → `loginWithGoogle(pendingConsent.idToken, pendingConsent.policyVersionId)` → qua lại G2–G4 → kiểm lại `MAINTENANCE_MODE`, `REGISTRATION_PAUSED`, gọi `policyService.requireCurrentVersion(acceptedPolicyVersionId)` | Nếu `acceptedPolicyVersionId` lỗi thời → `400 VALIDATION_FAILED`. Hợp lệ: tạo `User u = User.createGoogleUser(email, sub, prefillDisplayName(googleName), now)` (`ACTIVE`, `USER`, `EMAIL_VERIFIED`, `password=null`, `googleLink=sub`) → `userRepository.save(u)`; tạo `PolicyConsent.create(u, version, now)` → `policyConsentRepository.save(c)`; mở phiên `sessionService.open(u, device)` → `LoginSession` + JWT 1h (`nextStep="SETUP"`) | Commit TX (3 bảng `users`, `policy_consents`, `login_sessions`), xóa cache `AccountGate`, trả `200 OK AuthResponse` + `Set-Cookie: ISHARE_RT`; FE chuyển `/register/setup` (`E16.6`) |
| **G6.** *Nhánh tự liên kết email sẵn có* (`AuthServiceImpl` + `AccountWorkflowServiceImpl`, trong cùng TX) | Đã tìm thấy managed `User u` qua `findByEmailIgnoreCase(email)` với `u.googleLink == null`:<br>1. **Ca lỗi G1 (`GAP-SC-M01-003` — no-write rejection):** nếu `switches.isOn(MAINTENANCE_MODE) && u.role != ADMIN` → ném `503 MAINTENANCE` ngay **trước khi** sửa `u` (`SC-M01-007/E71`).<br>2. Kiểm trạng thái cổng (`BR-M01-18`): `DEACTIVATED` → ném `403 ACCOUNT_DEACTIVATED` (`E69`, no write, không tự kích hoạt lại); `DELETED` không khớp được email vì email đã xóa (`E70`).<br>3. Gọi `u.linkGoogle(identity.googleSubject())`: đặt `googleLink = sub`; nếu `u.verificationLevel == NONE` thì nâng lên `EMAIL_VERIFIED` (`FR-M01-04.09`, `E68`).<br>4. Gọi `sessionService.open(u, device)` (với `BANNED`, cổng sẽ giữ phiên hạn chế tới `/banned`).<br>5. Vì `outcome.newlyLinked() == true`, `AccountWorkflowServiceImpl` gọi ngay trong **cùng TX**:<br>• `SavedNotification n = notificationService.notify(u.id, GOOGLE_LINKED, NotificationRefs.empty())`<br>• `emailQueueService.enqueue(u.id, GOOGLE_LINKED, null)` | **Ca lỗi G2 (rollback liên module):** Nếu `notificationRepository.save` hoặc `notificationEmailRepository.save` ném lỗi DB → Spring rollback toàn bộ TX (`users.google_link` về `null`, `verification_level` về `NONE`, không có `login_sessions`), đảm bảo không xảy ra liên kết mà mất thông báo bảo mật bắt buộc (`ARCH-001` §5.5).<br>**Dirty-checking flush:** khi TX commit, Hibernate tự flush `UPDATE users` (`google_link`, `verification_level`) cùng `INSERT login_sessions`, `notifications`, `notification_emails`. | Commit TX thành công; sang bước G7 |
| **G7.** `AccountWorkflowServiceImpl` (**sau commit**) → `AccountWorkflowController` → FE | 1. Gọi `accountGate.evict(userId)`<br>2. Nếu `savedNotification != null`, gọi `notificationService.pushAfterCommit(savedNotification)` → `SseService.send(userId, "notification.created", ...)` và `"notification.unread-count"` (best-effort; nếu SSE lỗi/tab chưa mở luồng thì bỏ qua vì DB là nguồn sự thật — `DEC-069`)<br>3. `AccountWorkflowController` gắn `Set-Cookie: ISHARE_RT` bằng `refreshCookies.issue(rawRefreshToken)` và trả `200 OK AuthResponse` | FE gọi `applyAuth(res)` lưu `accessToken` trong bộ nhớ tab, đóng `GoogleSignupConsentDialog`, xóa `pendingConsent`:<br>• `nextStep === "SETUP"` → chuyển `/register/setup` (`SCR-M01-03`, điền sẵn tên Google hoặc giữ tên đã có)<br>• `status === BANNED` → `/banned` (`SCR-SHARED-05`)<br>• `nextStep === null` → `/` (`SCR-M14-01`).<br>**Mất kết nối sau commit:** DB đã tạo tài khoản hoặc đã liên kết thành công; người dùng bấm lại nút Google lần sau sẽ đi thẳng vào nhánh đã có `google_link` và nhận phiên mới mà không tạo trùng tài khoản | Hoàn tất bước Google; nếu `nextStep="SETUP"` thì tiếp tục giai đoạn S2 dùng chung |

---

## Sơ đồ tuần tự

### Sơ đồ tuần tự Client

#### Bước Google — Hai pha đồng ý chính sách và nhánh tự liên kết (`SCR-M01-01`/`04` → `GoogleSignupConsentDialog`)

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Guest (ACT-001)
    participant Page as RegisterPage / LoginPage
    participant Btn as GoogleLoginButton
    participant Google as Google Identity (ACT-004)
    participant Dialog as GoogleSignupConsentDialog
    participant Policy as PolicyPage
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    Guest->>Btn: Bấm nút Google trên /register hoặc /login
    Btn->>Google: Khởi tạo xác thực Google Identity Services
    alt Người dùng hủy hoặc Google lỗi (GAP-SC-M01-007)
        Google-->>Btn: Hủy / lỗi nhà cung cấp
        Btn-->>Page: Không gọi server (hiện InlineAlert nếu lỗi kỹ thuật)
    else Google trả danh tính đã xác thực
        Google-->>Btn: Trả Google idToken
        Btn->>Page: onIdToken(idToken)
        Page->>Auth: loginWithGoogle(idToken) (pha 1, không có acceptedPolicyVersionId)
        Auth->>Server: POST /api/v1/auth/google { idToken, device }

        alt 409 SIGNUP_CONSENT_REQUIRED - Email mới chưa đồng ý (E16.4)
            Server-->>Auth: 409 ProblemDetail { code, email, policyVersionId, policyVersion }
            Auth-->>Page: Ném ApiError (handled locally)
            Page->>Dialog: Mở dialog với pendingConsent = { idToken, email, policyVersionId }
            Dialog-->>Guest: Hiện SCR-M01-01/04--google-consent (checkbox chưa đánh dấu)

            opt Guest chọn đọc chính sách trước khi đồng ý (E21)
                Guest->>Dialog: Bấm "Đọc Điều khoản và Chính sách quyền riêng tư"
                Dialog->>Policy: Mở /policy ở tab mới (giữ nguyên dialog và pendingConsent)
                Policy->>Server: GET /api/v1/policies/current
                Server-->>Policy: 200 PolicyVersionResponse (không ghi đồng ý)
            end

            alt Guest bấm "Hủy" / Đóng hoặc không đánh dấu đồng ý (E17)
                Guest->>Dialog: Bấm "Hủy" (hoặc bấm "Tạo tài khoản" khi checked=false -> lỗi dưới checkbox)
                Dialog->>Page: onCancel() -> xóa pendingConsent, đóng hộp thoại
                Page-->>Guest: Quay về trang trước, chưa tạo tài khoản
            else Guest đánh dấu đồng ý và bấm "Tạo tài khoản" (E16.5)
                Guest->>Dialog: Tích checkbox và bấm "Tạo tài khoản"
                Dialog->>Page: onConfirm(policyVersionId)
                Page->>Auth: loginWithGoogle(idToken, policyVersionId) (pha 2)
                Auth->>Server: POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }
                alt 200 OK AuthResponse (E16.6)
                    Server-->>Auth: 200 { accessToken, user (displayName từ Google), nextStep: "SETUP" } + Cookie ISHARE_RT
                    Auth->>Auth: applyAuth(res)
                    Auth-->>Page: Trả AuthResponse
                    Page-->>Guest: Đóng dialog, chuyển /register/setup (SCR-M01-03)
                else 403 REGISTRATION_PAUSED (E18) hoặc 503 MAINTENANCE (E19)
                    Server-->>Auth: 403 / 503 ProblemDetail
                    Auth-->>Page: ApiError
                    Page-->>Guest: Đóng dialog, hiện paused hoặc chuyển MaintenancePage qua AppGate
                end
            end
        else 200 OK AuthResponse - Tự liên kết email sẵn có hoặc đăng nhập Google cũ (E20, SC-M01-007 E68)
            Server-->>Auth: 200 { accessToken, user, nextStep: "SETUP" | null } + Cookie ISHARE_RT
            Auth->>Auth: applyAuth(res)
            Auth-->>Page: Trả AuthResponse
            Page-->>Guest: Nếu nextStep=="SETUP" -> /register/setup, ngược lại -> /
        else 403 REGISTRATION_PAUSED / ACCOUNT_DEACTIVATED (E18, E69)
            Server-->>Auth: 403 ProblemDetail
            Auth-->>Page: ApiError (handled locally)
            Page-->>Guest: Hiện InlineAlert tạm dừng đăng ký hoặc dẫn sang /reactivate
        else 503 MAINTENANCE (E19, E71)
            Server-->>Auth: 503 ProblemDetail { code: "MAINTENANCE" }
            Auth->>Gate: emitGlobal(ApiError)
            Gate-->>Guest: Hiển thị MaintenancePage (SCR-SHARED-03)
        end
    end
```

[![Sơ đồ tuần tự Client cho Đăng ký và tự liên kết bằng Google](diagrams/google-client-sequence.svg)](diagrams/google-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kích hoạt đăng nhập/đăng ký bằng Google:** Guest (`ACT-001`) bấm nút Google trên màn hình `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`), tương tác trực tiếp với thành phần `GoogleLoginButton`.
2. **Khởi tạo xác thực Google Identity Services:** `GoogleLoginButton` mở luồng chọn tài khoản của Google Identity Services (`ACT-004`) sử dụng `VITE_GOOGLE_CLIENT_ID`.
3. *(Nhánh người dùng hủy hoặc Google lỗi — `GAP-SC-M01-007`)* Nếu người dùng tự đóng popup hoặc nhà cung cấp Google trả lỗi kỹ thuật, Google trả trạng thái hủy/lỗi về `GoogleLoginButton`.
4. *(Nhánh hủy/lỗi nhà cung cấp)* `GoogleLoginButton` dừng tại client mà không gọi API máy chủ (giữ im lặng nếu người dùng tự đóng popup, hoặc báo `InlineAlert` thử lại lên `RegisterPage` / `LoginPage` nếu gặp lỗi kỹ thuật).
5. *(Nhánh Google trả danh tính hợp lệ)* Google Identity Services cấp chuỗi JWT `idToken` đã ký về cho `GoogleLoginButton`.
6. **Chuyển `idToken` lên trang chủ quản:** `GoogleLoginButton` gọi callback `onIdToken(idToken)` lên `RegisterPage` hoặc `LoginPage`.
7. **Gửi pha 1 xác thực Google qua `shared/auth.ts`:** Trang gọi `shared/auth.ts#loginWithGoogle(idToken)` (chưa truyền `acceptedPolicyVersionId` vì chưa biết đây là email mới hay tài khoản đã tồn tại).
8. **Phát request pha 1 sang máy chủ:** `shared/auth.ts` gửi `POST /api/v1/auth/google { idToken, device }` lên `Server (/api/v1)`.
9. *(Nhánh `409 SIGNUP_CONSENT_REQUIRED` — email mới, `E16.4`)* Máy chủ xác nhận email Google chưa có tài khoản iShare và trả `409 ProblemDetail { code: "SIGNUP_CONSENT_REQUIRED", email, policyVersionId, policyVersion }` mà chưa ghi DB.
10. *(Nhánh `SIGNUP_CONSENT_REQUIRED`)* `shared/auth.ts` ném `ApiError` kèm trường `extra` (`email`, `policyVersionId`, `policyVersion`) về trang xử lý cục bộ.
11. **Mở hộp thoại đồng ý chính sách:** `RegisterPage` / `LoginPage` lưu `pendingConsent = { idToken, email, policyVersionId }` và truyền vào `GoogleSignupConsentDialog`.
12. **Hiển thị hộp thoại đồng ý cho Guest:** `GoogleSignupConsentDialog` hiển thị trạng thái `SCR-M01-01/04--google-consent` với địa chỉ email Google, liên kết đọc chính sách và ô checkbox mặc định chưa đánh dấu.
13. *(Tùy chọn đọc chính sách trước khi đồng ý — `E21`)* Guest bấm liên kết `"Đọc Điều khoản và Chính sách quyền riêng tư"` trong `GoogleSignupConsentDialog`.
14. *(Tùy chọn đọc chính sách)* Hộp thoại mở `PolicyPage` (`/policy`) ở tab mới để tab gốc vẫn giữ nguyên hộp thoại mở và `pendingConsent` trong bộ nhớ.
15. *(Tùy chọn đọc chính sách)* `PolicyPage` gửi `GET /api/v1/policies/current` lên máy chủ.
16. *(Tùy chọn đọc chính sách)* Máy chủ trả `200 PolicyVersionResponse` (chỉ đọc, không tự ghi `PolicyConsent`) để Guest đọc rồi quay lại hộp thoại.
17. *(Nhánh hủy hoặc không đồng ý — `E17`)* Guest bấm nút **Hủy** (hoặc bấm **Tạo tài khoản** khi `checked = false`, hộp thoại sẽ chặn cục bộ và báo lỗi dưới checkbox).
18. *(Nhánh hủy)* `GoogleSignupConsentDialog` gọi `onCancel()` lên trang để xóa `pendingConsent` và đóng hộp thoại mà không gửi pha 2.
19. *(Nhánh hủy)* Trang đưa Guest về màn hình trước; chưa có tài khoản hay bản ghi `PolicyConsent` nào được tạo.
20. *(Nhánh xác nhận đồng ý — `E16.5`)* Guest đánh dấu checkbox đồng ý và bấm nút **Tạo tài khoản** trên `GoogleSignupConsentDialog`.
21. *(Nhánh xác nhận đồng ý)* `GoogleSignupConsentDialog` gọi `onConfirm(policyVersionId)` chuyển mã phiên bản chính sách đã đồng ý lên `RegisterPage` / `LoginPage`.
22. **Gửi pha 2 xác thực kèm đồng ý chính sách:** Trang gọi `shared/auth.ts#loginWithGoogle(idToken, policyVersionId)` (bật `isSubmitting` khóa nút tránh bấm lặp).
23. **Phát request pha 2 lên máy chủ:** `shared/auth.ts` gửi `POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }` sang `Server (/api/v1)`.
24. *(Nhánh pha 2 `200 OK AuthResponse` — `E16.6`)* Máy chủ tạo tài khoản Google (`ACTIVE / USER / EMAIL_VERIFIED`, `displayName` lấy sẵn từ tên Google, không mật khẩu), ghi `PolicyConsent`, mở phiên và trả `200 AuthResponse (nextStep: "SETUP")` kèm cookie HttpOnly `ISHARE_RT`.
25. *(Nhánh pha 2 `200 OK`)* `shared/auth.ts` gọi nội bộ `applyAuth(res)` lưu `accessToken` vào bộ nhớ RAM và cập nhật `SessionSnapshot`.
26. *(Nhánh pha 2 `200 OK`)* `shared/auth.ts` trả `AuthResponse` về `RegisterPage` / `LoginPage`.
27. *(Nhánh pha 2 `200 OK`)* Trang đóng `GoogleSignupConsentDialog`, xóa `pendingConsent` và điều hướng sang `/register/setup` (`SCR-M01-03`) để hoàn tất bước 3.
28. *(Nhánh pha 2 lỗi `403 REGISTRATION_PAUSED` `E18` hoặc `503 MAINTENANCE` `E19`)* Nếu công tắc tạm dừng hoặc bảo trì vừa bật trước khi gửi pha 2, máy chủ trả `403` hoặc `503 ProblemDetail`.
29. *(Nhánh pha 2 lỗi `403`/`503`)* `shared/auth.ts` ném `ApiError` về trang (và phát sự kiện toàn cục tới `AppGate` với `503`).
30. *(Nhánh pha 2 lỗi `403`/`503`)* Trang đóng hộp thoại đồng ý và hiển thị trạng thái tạm dừng đăng ký hoặc để `AppGate` chuyển sang `MaintenancePage`.
31. *(Nhánh pha 1 `200 OK` — tự liên kết tài khoản email sẵn có hoặc đăng nhập Google cũ, `E20`, `SC-M01-007/E68`)* Khi email Google trùng tài khoản email hợp lệ (tự liên kết không cần hỏi xác nhận) hoặc đã gắn `googleLink` sẵn, máy chủ trả ngay `200 AuthResponse (nextStep: "SETUP" | null)` cùng cookie `ISHARE_RT`.
32. *(Nhánh pha 1 `200 OK`)* `shared/auth.ts` gọi `applyAuth(res)` lưu phiên vào bộ nhớ.
33. *(Nhánh pha 1 `200 OK`)* `shared/auth.ts` trả `AuthResponse` về trang.
34. *(Nhánh pha 1 `200 OK`)* Trang điều hướng sang `/register/setup` nếu tài khoản vừa nâng `NONE → EMAIL_VERIFIED` (`nextStep === "SETUP"`), hoặc vào thẳng `/` nếu đã `SETUP_COMPLETED`.
35. *(Nhánh pha 1 `403 REGISTRATION_PAUSED` `E18` hoặc `ACCOUNT_DEACTIVATED` `E69`)* Máy chủ từ chối tạo tài khoản Google mới khi tạm dừng đăng ký, hoặc từ chối tự liên kết với tài khoản đang `DEACTIVATED`.
36. *(Nhánh pha 1 `403`)* `shared/auth.ts` ném `ApiError` về trang xử lý cục bộ.
37. *(Nhánh pha 1 `403`)* Trang hiển thị `InlineAlert` thông báo tạm dừng đăng ký hoặc trạng thái `SCR-M01-04--deactivated` dẫn sang `/reactivate`.
38. *(Nhánh pha 1 `503 MAINTENANCE` — `E19`, `E71`)* Khi hệ thống đang bảo trì (email mới hoặc tài khoản sẵn có không phải `ADMIN`), máy chủ trả `503 ProblemDetail { code: "MAINTENANCE" }`.
39. *(Nhánh pha 1 `503 MAINTENANCE`)* `shared/auth.ts` phát sự kiện toàn cục `emitGlobal(ApiError)` sang `AppGate`.
40. *(Nhánh pha 1 `503 MAINTENANCE`)* `AppGate` hiển thị màn hình bảo trì `MaintenancePage` (`SCR-SHARED-03`).

<!-- sequence-steps:authored:end -->

#### Bước 3 — Thiết lập tài khoản dùng chung (`SCR-M01-03`)

Sơ đồ tuần tự Client cho bước 3 (`PUT /api/v1/me/setup`, nạp sẵn tên Google qua `GET /me` và cho sửa) được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Client bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-client-cho-bước-3-scr-m01-03):

[![Sơ đồ tuần tự Client dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-client-sequence.svg)](../M01_common/diagrams/setup-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình thiết lập hồ sơ bước 3:** Chủ tài khoản đã có phiên (`ACT-002`) vào `/register/setup` (`SCR-M01-03`) ngay sau pha 2 tạo tài khoản Google hoặc sau nhánh tự liên kết nâng `NONE → EMAIL_VERIFIED`.
2. **Yêu cầu đọc tiến độ và tên gợi ý:** `AccountSetupPage` gọi hook `useMe()` (`user/api.ts#getMe()`) để kiểm tra `verificationLevel` và nhận `displayName` nạp sẵn từ tên Google (`FR-M01-04.02`).
3. **Ủy thác lớp gọi HTTP dùng chung:** `user/api.ts` gọi `shared/api.ts#apiFetch("/me", { method: "GET" })` gắn Bearer JWT.
4. **Gửi yêu cầu `GET /api/v1/me`:** `shared/api.ts` gửi request có Bearer token sang máy chủ `/api/v1`.
5. **Nhận `MeResponse` từ máy chủ:** Máy chủ trả `200 OK` gồm `verificationLevel`, `displayName` (đã điền sẵn tên Google ở luồng tạo mới), `email`, `status`, `role`.
6. **Chuyển `MeResponse` về trang bước 3:** `shared/api.ts` giải mã JSON trả cho `AccountSetupPage`.
7. *(Nhánh `verificationLevel == NONE`)* Nếu tài khoản chưa xác minh email (`FR-M01-03.08`), `AccountSetupPage` điều hướng về `/register/verify`.
8. *(Nhánh `verificationLevel == SETUP_COMPLETED`)* Nếu tài khoản đã hoàn tất bước 3, `AccountSetupPage` điều hướng thẳng về trang chủ `/`.
9. *(Nhánh `verificationLevel == EMAIL_VERIFIED`)* Đúng trạng thái bước 3; `AccountSetupPage` hiển thị biểu mẫu `SCR-M01-03`, giữ `gradeLevel = null` và điền sẵn `displayName` từ Google (người dùng được phép giữ nguyên hoặc sửa).
10. *(Tùy chọn ảnh đại diện)* Chủ tài khoản chọn tệp ảnh trên thành phần `AvatarUpload`.
11. *(Tùy chọn ảnh đại diện)* `AvatarUpload` gọi `shared/api.ts#checkUpload(file, ["image"])` để kiểm nhanh định dạng và dung lượng.
12. *(Nhánh ảnh không hợp lệ)* Nếu là định dạng cấm (kể cả GIF) hoặc vượt 5 MB, `checkUpload` trả `"FILE_TYPE_NOT_ALLOWED"` hoặc `"FILE_TOO_LARGE"`.
13. *(Nhánh ảnh không hợp lệ)* `AvatarUpload` hiển thị lỗi ngay bên dưới khung ảnh và không gắn tệp lỗi.
14. *(Nhánh ảnh hợp lệ)* Tệp JPEG/PNG/WebP `≤ 5 MB` trả `null`.
15. *(Nhánh ảnh hợp lệ)* `AvatarUpload` gọi `onChange(file)` lên `AccountSetupPage` để lưu `avatarFile` và dựng ảnh xem trước hình tròn.
16. **Điền thông tin hồ sơ và bấm Hoàn tất:** Chủ tài khoản nhập `username` bắt buộc, giữ hoặc sửa `displayName`, nhập tùy chọn `bio`/`gradeLevel` rồi bấm **Hoàn tất**.
17. **Kiểm tra nhanh và đóng gói `FormData`:** `AccountSetupPage` kiểm tra sơ bộ phía client và tạo `FormData` chứa JSON part `data` cùng tệp tùy chọn `avatar`.
18. **Gọi hàm hoàn tất thiết lập:** `AccountSetupPage` gọi `user/api.ts#completeSetup(input, avatarFile)`.
19. **Ủy thác gửi `FormData`:** `user/api.ts` gọi `shared/api.ts#apiFetch("/me/setup", { method: "PUT", body: formData })`.
20. **Gửi `PUT /api/v1/me/setup` sang máy chủ:** `shared/api.ts` gửi request `multipart/form-data` kèm Bearer JWT tới `Server (/api/v1)`.
21. *(Tùy chọn `401 TOKEN_EXPIRED`)* Nếu access token hết hạn 1 giờ trước khi bấm **Hoàn tất**, máy chủ trả `401 ProblemDetail { code: "TOKEN_EXPIRED" }`.
22. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/api.ts` gọi `shared/auth.ts#refreshOnce()` (dưới khóa `navigator.locks("ishare-refresh")`) để làm mới token.
23. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/auth.ts` gửi `POST /api/v1/auth/refresh` kèm cookie `ISHARE_RT`.
24. *(Tùy chọn `401 TOKEN_EXPIRED`)* Máy chủ xoay vòng phiên và trả `200 AuthResponse` cùng `Set-Cookie` mới.
25. *(Tùy chọn `401 TOKEN_EXPIRED`)* `shared/api.ts` tự động gửi lại `PUT /api/v1/me/setup` với `accessToken` mới, giữ nguyên dữ liệu biểu mẫu.
26. *(Nhánh `200 OK`)* Máy chủ cập nhật `User` lên `SETUP_COMPLETED`, lưu `Profile` và trả `200 SetupResponse`.
27. *(Nhánh `200 OK`)* `shared/api.ts` giải mã và trả `SetupResponse` về `AccountSetupPage`.
28. *(Nhánh `200 OK`)* `AccountSetupPage` gọi `shared/auth.ts#updateSessionUser({ username, displayName, avatarUrl }, null)` đồng bộ phiên hiện hành và xóa `nextStep`.
29. *(Nhánh `200 OK`)* `AccountSetupPage` điều hướng sang trang chủ `/` (`SCR-M14-01`).
30. *(Nhánh `400 VALIDATION_FAILED`)* Khi dữ liệu sai quy tắc phía máy chủ, máy chủ trả `400 ProblemDetail` kèm `errors[]`.
31. *(Nhánh `400 VALIDATION_FAILED`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage` xử lý tại chỗ.
32. *(Nhánh `400 VALIDATION_FAILED`)* `AccountSetupPage` hiển thị lỗi cạnh từng ô tương ứng và giữ nguyên các giá trị đã nhập.
33. *(Nhánh `409 USERNAME_TAKEN`)* Khi `username` đã trùng không phân biệt hoa/thường (kể cả tài khoản `DELETED`), máy chủ trả `409 ProblemDetail { code: "USERNAME_TAKEN" }`.
34. *(Nhánh `409 USERNAME_TAKEN`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage`.
35. *(Nhánh `409 USERNAME_TAKEN`)* `AccountSetupPage` hiện thông báo `"Username đã có người dùng"` dưới ô `Username`.
36. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* Khi ảnh đại diện vượt `5 MB`, máy chủ trả `413 ProblemDetail { code: "PAYLOAD_TOO_LARGE", maxBytes }`.
37. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* `shared/api.ts` ném `ApiError` về `AccountSetupPage`.
38. *(Nhánh `413 PAYLOAD_TOO_LARGE`)* `AccountSetupPage` hiện lỗi `"Ảnh tối đa 5 MB"` dưới `AvatarUpload`.
39. *(Nhánh lỗi toàn hệ thống `403`/`503`/`401`)* Khi gặp `ONBOARDING_REQUIRED`, `MAINTENANCE` hoặc `UNAUTHENTICATED`, máy chủ trả `ProblemDetail` tương ứng.
40. *(Nhánh lỗi toàn hệ thống)* `shared/api.ts` phát `emitGlobal(ApiError)` sang `AppGate`.
41. *(Nhánh lỗi toàn hệ thống)* `AppGate` điều hướng tới `/register/verify`, `MaintenancePage` hoặc `/login?next=/register/setup`.

<!-- sequence-steps:authored:end -->

---

### Sơ đồ tuần tự Server

#### `POST /api/v1/auth/google` (Pha 1, Pha 2 và Tự liên kết qua `AccountWorkflowService`)

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant WCtrl as AccountWorkflowController
    participant WSvc as AccountWorkflowServiceImpl
    participant AuthSvc as AuthServiceImpl
    participant Verifier as GoogleIdTokenVerifier
    participant UserRepo as UserRepository
    participant PolicySvc as PolicyServiceImpl
    participant ConsentRepo as PolicyConsentRepository
    participant SessSvc as SessionServiceImpl
    participant NotifSvc as NotificationServiceImpl
    participant EmailQ as EmailQueueServiceImpl
    participant Gate as AccountGate

    Client->>WCtrl: POST /api/v1/auth/google { idToken, acceptedPolicyVersionId?, device }
    WCtrl->>WSvc: loginWithGoogle(GoogleAuthCommand)
    WSvc->>AuthSvc: verifyGoogleIdentity(idToken) (ngoài TX DB)
    AuthSvc->>Verifier: verify(idToken)
    alt ID token không hợp lệ hoặc email chưa xác minh (GAP-SC-M01-007)
        Verifier-->>Client: 401 UNAUTHENTICATED (ApiExceptionHandler, no write)
    else ID token hợp lệ
        Verifier-->>AuthSvc: GoogleIdentity(sub, email, emailVerified=true, googleName)
        AuthSvc-->>WSvc: GoogleIdentity

        Note over WSvc: Mở 1 giao dịch DB qua TransactionTemplate
        WSvc->>AuthSvc: authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)
        AuthSvc->>UserRepo: findByGoogleLink(sub)
        UserRepo-->>AuthSvc: Optional~User~ (bySub)

        alt Không thấy theo sub -> tìm theo email
            AuthSvc->>UserRepo: findByEmailIgnoreCase(email)
            UserRepo-->>AuthSvc: Optional~User~ (byEmail)
        end

        alt Nhánh A - Email mới chưa thuộc tài khoản nào (E16-E19)
            AuthSvc->>AuthSvc: Kiểm MAINTENANCE_MODE và REGISTRATION_PAUSED
            alt Bảo trì bật (E19) hoặc tạm dừng đăng ký bật (E18)
                AuthSvc-->>Client: 503 MAINTENANCE hoặc 403 REGISTRATION_PAUSED (no write)
            else acceptedPolicyVersionId == null (Pha 1 - E16.4)
                AuthSvc->>PolicySvc: current()
                PolicySvc-->>AuthSvc: PolicyVersion (id, version)
                AuthSvc-->>Client: 409 SIGNUP_CONSENT_REQUIRED { email, policyVersionId, policyVersion } (no write)
            else acceptedPolicyVersionId != null (Pha 2 - E16.6)
                AuthSvc->>PolicySvc: requireCurrentVersion(acceptedPolicyVersionId)
                PolicySvc-->>AuthSvc: PolicyVersion
                AuthSvc->>UserRepo: save(User.createGoogleUser(email, sub, prefillName, now))
                UserRepo-->>AuthSvc: User (ACTIVE, USER, EMAIL_VERIFIED, password=null)
                AuthSvc->>ConsentRepo: save(PolicyConsent.create(user, policyVersion, now))
                ConsentRepo-->>AuthSvc: PolicyConsent
                AuthSvc->>SessSvc: open(user, device)
                SessSvc-->>AuthSvc: IssuedSession (JWT 1h + rawRefreshToken 30d)
                AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=false, userId)
            end
        else Nhánh B - Trùng email tài khoản email sẵn có, googleLink == null (E20, SC-M01-007 E68-E71)
            Note over AuthSvc: Không chịu REGISTRATION_PAUSED (FR-M01-04.11)
            alt MAINTENANCE_MODE == ON và user.role != ADMIN (E71, GAP-SC-M01-003)
                AuthSvc-->>Client: 503 MAINTENANCE (no write - chưa gắn googleLink)
            else user.status == DEACTIVATED (E69)
                AuthSvc-->>Client: 403 ACCOUNT_DEACTIVATED (no write - giữ DEACTIVATED)
            else Tài khoản hợp lệ (ACTIVE hoặc BANNED)
                AuthSvc->>AuthSvc: user.linkGoogle(sub) (nếu NONE -> nâng EMAIL_VERIFIED)
                AuthSvc->>SessSvc: open(user, device)
                SessSvc-->>AuthSvc: IssuedSession
                AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=true, userId)
                WSvc->>NotifSvc: notify(userId, GOOGLE_LINKED, emptyRefs) (cùng TX)
                NotifSvc-->>WSvc: SavedNotification
                WSvc->>EmailQ: enqueue(userId, GOOGLE_LINKED, null) (cùng TX)
                EmailQ-->>WSvc: Đã xếp hàng đợi email M07
            end
        else Nhánh C - Tài khoản đã gắn googleLink sẵn
            Note over AuthSvc: Áp cổng trạng thái (MAINTENANCE / DEACTIVATED / BANNED / ACTIVE) và mở LoginSession
            AuthSvc->>SessSvc: open(user, device)
            SessSvc-->>AuthSvc: IssuedSession
            AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=false, userId)
        end

        Note over WSvc: Commit giao dịch DB (nếu lỗi ghi Notification/EmailQueue hoặc đua tranh UNIQUE -> rollback toàn bộ)
        WSvc->>Gate: evict(userId) (sau commit)
        opt newlyLinked == true
            WSvc->>NotifSvc: pushAfterCommit(savedNotification) (SSE best-effort sau commit)
        end
        WSvc-->>WCtrl: AuthSessionResult
        WCtrl-->>Client: 200 OK AuthResponse (nextStep="SETUP" | null) + Set-Cookie ISHARE_RT
    end
```

[![Sơ đồ tuần tự Server cho Đăng ký và tự liên kết bằng Google](diagrams/google-server-sequence.svg)](diagrams/google-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu xác thực Google:** `Client` gửi `POST /api/v1/auth/google { idToken, acceptedPolicyVersionId?, device }` tới điểm vào duy nhất `AccountWorkflowController` (`vn.ishare.workflow.controller`, đặt ở `workflow` theo `ARCH-001` §5.19 để điều phối liên module `user` và `notification`).
2. **Ủy thác điều phối cho `AccountWorkflowServiceImpl`:** Controller dựng `GoogleAuthCommand` và gọi `AccountWorkflowServiceImpl.loginWithGoogle(cmd)`.
3. **Xác thực Google ID token ngoài giao dịch DB:** Để không giữ kết nối PostgreSQL khi kiểm JWKS mạng, `AccountWorkflowServiceImpl` gọi `AuthServiceImpl.verifyGoogleIdentity(idToken)` trước khi mở transaction.
4. **Kiểm tra chữ ký và claims của Google ID token:** `AuthServiceImpl` gọi `GoogleIdTokenVerifier.verify(idToken)` để xác minh chữ ký RS256 qua JWKS Google, `aud == googleClientId`, `exp > now` và `email_verified == true`.
5. *(Nhánh ID token không hợp lệ — `GAP-SC-M01-007`)* Nếu token giả mạo, hết hạn, sai `aud` hoặc chưa xác minh email, ngoại lệ `BusinessException(UNAUTHENTICATED)` thoát ra `ApiExceptionHandler` trả `401 UNAUTHENTICATED` về `Client` (no-write).
6. *(Nhánh ID token hợp lệ)* `GoogleIdTokenVerifier` trả bản ghi `GoogleIdentity(sub, email, emailVerified=true, googleName)` về `AuthServiceImpl`.
7. **Trả danh tính Google đã xác thực về workflow:** `AuthServiceImpl` trả `GoogleIdentity` lên `AccountWorkflowServiceImpl`.
8. **Mở một giao dịch DB duy nhất và ủy thác nghiệp vụ tài khoản:** `AccountWorkflowServiceImpl` mở `TransactionTemplate` và gọi `AuthServiceImpl.authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)`.
9. **Tra cứu tài khoản theo `googleLink` (`sub`):** `AuthServiceImpl` ưu tiên gọi `UserRepository.findByGoogleLink(sub)` để phát hiện tài khoản Google đã liên kết sẵn.
10. **Nhận kết quả tìm theo `sub`:** `UserRepository` trả `Optional<User> (bySub)`.
11. *(Nhánh chưa thấy theo `sub`)* `AuthServiceImpl` gọi `UserRepository.findByEmailIgnoreCase(email)` để kiểm tra xem email Google có trùng tài khoản email sẵn có hay chưa.
12. **Nhận kết quả tìm theo email:** `UserRepository` trả `Optional<User> (byEmail)` (email của tài khoản `DELETED` đã giải phóng nên không khớp).
13. *(Nhánh A — Email mới chưa có tài khoản, `E16–E19`)* `AuthServiceImpl` kiểm tra công tắc `MAINTENANCE_MODE` và `REGISTRATION_PAUSED`.
14. *(Nhánh A — Bảo trì hoặc tạm dừng đang bật)* Nếu `MAINTENANCE_MODE=ON` (`E19`) hoặc `REGISTRATION_PAUSED=ON` (`E18`), service ném lỗi `503 MAINTENANCE` hoặc `403 REGISTRATION_PAUSED` về `Client` mà không ghi DB.
15. *(Nhánh A — Pha 1 `acceptedPolicyVersionId == null`, `E16.4`)* Chưa có xác nhận chính sách từ người dùng; `AuthServiceImpl` gọi `PolicyServiceImpl.current()` để lấy thông tin phiên bản chính sách hiện hành.
16. *(Nhánh A — Pha 1)* `PolicyServiceImpl` trả thực thể `PolicyVersion (id, version)`.
17. *(Nhánh A — Pha 1)* `AuthServiceImpl` ném `BusinessException(SIGNUP_CONSENT_REQUIRED)` mang `email`, `policyVersionId`, `policyVersion` → `ApiExceptionHandler` trả `409 SIGNUP_CONSENT_REQUIRED` về `Client` (không ghi DB) để mở `GoogleSignupConsentDialog`.
18. *(Nhánh A — Pha 2 `acceptedPolicyVersionId != null`, `E16.6`)* Người dùng đã xác nhận đồng ý; `AuthServiceImpl` gọi `PolicyServiceImpl.requireCurrentVersion(acceptedPolicyVersionId)` kiểm khớp phiên bản mới nhất.
19. *(Nhánh A — Pha 2)* `PolicyServiceImpl` trả `PolicyVersion` hợp lệ.
20. *(Nhánh A — Pha 2)* `AuthServiceImpl` tạo thực thể `User.createGoogleUser(email, sub, prefillName, now)` (không mật khẩu, nạp sẵn tên Google) và gọi `UserRepository.save(...)`.
21. *(Nhánh A — Pha 2)* `UserRepository` trả `User` mới ở trạng thái `ACTIVE`, vai trò `USER`, mức xác minh `EMAIL_VERIFIED`, `password = null`.
22. *(Nhánh A — Pha 2)* Trong cùng TX, `AuthServiceImpl` gọi `PolicyConsentRepository.save(PolicyConsent.create(user, policyVersion, now))` để lưu bằng chứng đồng ý chính sách.
23. *(Nhánh A — Pha 2)* `PolicyConsentRepository` trả `PolicyConsent` đã lưu.
24. *(Nhánh A — Pha 2)* `AuthServiceImpl` gọi `SessionServiceImpl.open(user, device)` để tạo `LoginSession` (refresh token 30 ngày) và phát JWT HS256 1 giờ.
25. *(Nhánh A — Pha 2)* `SessionServiceImpl` trả `IssuedSession`.
26. *(Nhánh A — Pha 2)* `AuthServiceImpl` trả `GoogleAuthOutcome(authSession, newlyLinked=false, userId)` về `AccountWorkflowServiceImpl`.
27. *(Nhánh B — Trùng email sẵn có `googleLink == null`, `E71` bảo trì)* Nhánh tự liên kết **không** bị chặn bởi `REGISTRATION_PAUSED` (`FR-M01-04.11`); tuy nhiên nếu `MAINTENANCE_MODE == ON` và `user.role != ADMIN` (`GAP-SC-M01-003`), service dừng ngay trước khi sửa `User` và trả `503 MAINTENANCE` (no-write).
28. *(Nhánh B — Tài khoản `DEACTIVATED`, `E69`)* Nếu tài khoản email sẵn có đang `DEACTIVATED`, service không gắn `googleLink`, không tự kích hoạt lại và trả `403 ACCOUNT_DEACTIVATED` (no-write).
29. *(Nhánh B — Tài khoản hợp lệ `ACTIVE`/`BANNED`, `E20`, `E68`)* `AuthServiceImpl` gọi hàm miền `user.linkGoogle(sub)` để gắn `googleLink = sub`, đồng thời nâng `NONE → EMAIL_VERIFIED` nếu chưa xác minh email (`FR-M01-04.09`), giữ nguyên `password` cũ.
30. *(Nhánh B — Tài khoản hợp lệ)* `AuthServiceImpl` gọi `SessionServiceImpl.open(user, device)` tạo `LoginSession` và JWT.
31. *(Nhánh B — Tài khoản hợp lệ)* `SessionServiceImpl` trả `IssuedSession`.
32. *(Nhánh B — Tài khoản hợp lệ)* `AuthServiceImpl` trả `GoogleAuthOutcome(authSession, newlyLinked=true, userId)` về `AccountWorkflowServiceImpl` để kích hoạt ghi chéo module `notification`.
33. *(Nhánh B — Ghi thông báo trong cùng TX)* Vì `newlyLinked == true`, `AccountWorkflowServiceImpl` gọi `NotificationServiceImpl.notify(userId, GOOGLE_LINKED, emptyRefs)` ngay trong **cùng `TransactionTemplate`** để ghi dòng `notifications`.
34. *(Nhánh B — Ghi thông báo)* `NotificationServiceImpl` trả `SavedNotification` (giữ lại để đẩy SSE sau commit).
35. *(Nhánh B — Xếp hàng đợi email bảo mật trong cùng TX)* `AccountWorkflowServiceImpl` gọi `EmailQueueServiceImpl.enqueue(userId, GOOGLE_LINKED, null)` ghi dòng `notification_emails` cho `EmailQueueJob` (M07) xử lý.
36. *(Nhánh B — Xếp hàng đợi email)* `EmailQueueServiceImpl` xác nhận đã lưu bản ghi hàng đợi email; nếu bước 33 hoặc 35 lỗi DB, Spring rollback toàn bộ TX (hủy cả `googleLink`, nâng `EMAIL_VERIFIED` và `LoginSession`).
37. *(Nhánh C — Tài khoản đã gắn `googleLink` sẵn)* Sau khi áp cổng trạng thái (`MAINTENANCE`, `DEACTIVATED`, `BANNED`, `ACTIVE`), `AuthServiceImpl` gọi `SessionServiceImpl.open(user, device)`.
38. *(Nhánh C)* `SessionServiceImpl` trả `IssuedSession`.
39. *(Nhánh C)* `AuthServiceImpl` trả `GoogleAuthOutcome(authSession, newlyLinked=false, userId)` về `AccountWorkflowServiceImpl`.
40. **Commit giao dịch và xóa cache cổng chặn:** Khi thoát `TransactionTemplate`, mọi thay đổi (`User` dirty-checking, `PolicyConsent`, `LoginSession`, `Notification`, `NotificationEmail`) được commit nguyên tử vào PostgreSQL; sau commit, `AccountWorkflowServiceImpl` gọi `AccountGate.evict(userId)`.
41. *(Tùy chọn sau commit khi `newlyLinked == true`)* `AccountWorkflowServiceImpl` gọi `NotificationServiceImpl.pushAfterCommit(savedNotification)` để đẩy SSE `notification.created` và `notification.unread-count` theo cơ chế best-effort (không làm rollback DB nếu kết nối SSE chưa mở — `DEC-069`).
42. **Trả kết quả phiên về controller:** `AccountWorkflowServiceImpl` trả `AuthSessionResult` cho `AccountWorkflowController`.
43. **Đặt cookie refresh và phản hồi `200 OK`:** `AccountWorkflowController` gắn `Set-Cookie: ISHARE_RT` qua `RefreshCookies` và trả `200 OK AuthResponse (nextStep = "SETUP" | null)` về `Client`.

<!-- sequence-steps:authored:end -->

#### Bước 3 — `PUT /api/v1/me/setup` dùng chung

Sơ đồ tuần tự Server cho bước 3 được tái sử dụng trực tiếp từ [M01-00 — Sơ đồ tuần tự Server bước 3](../M01_common/detail.md#sơ-đồ-tuần-tự-server-cho-put-apiv1mesetup):

[![Sơ đồ tuần tự Server dùng chung cho bước 3 Thiết lập tài khoản](../M01_common/diagrams/setup-server-sequence.svg)](../M01_common/diagrams/setup-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu thiết lập bước 3:** `Client (AccountSetupPage)` gửi `PUT /api/v1/me/setup` kèm Bearer JWT và thân `multipart/form-data` (phần JSON `data` + tệp `avatar` tùy chọn) vào bộ lọc bảo mật `RequestGateFilter`.
2. **Kiểm tra cổng bảo mật theo phiên và CSDL:** `RequestGateFilter` gọi `AccountGateImpl.check(userId, sessionId, "/api/v1/me/setup")` để kiểm tra công tắc `MAINTENANCE_MODE`, phiên `sid`, vai trò DB hiện hành và trạng thái tài khoản.
3. *(Nhánh bị chặn tại cổng)* Nếu bảo trì bật (khác `ADMIN`), phiên bị thu hồi/hết hạn, hoặc tài khoản `BANNED`, `AccountGateImpl` trả `GateResult` từ chối.
4. *(Nhánh bị chặn tại cổng)* `RequestGateFilter` dừng request trước controller và ghi `503 MAINTENANCE`, `401 UNAUTHENTICATED` hoặc `403 ACCOUNT_BANNED` về `Client` (no-write).
5. *(Nhánh hợp lệ đi vào allowlist)* Vì `/api/v1/me/setup` thuộc allowlist onboarding, `AccountGateImpl` trả `GateResult(ONBOARDING_REQUIRED hoặc ALLOW, currentRole)`.
6. **Chuyển tiếp tới controller:** `RequestGateFilter` cập nhật `authorities` theo vai trò DB và chuyển request tới `MeController.completeSetup(req, avatar)`.
7. **Ủy thác tầng dịch vụ:** `MeController` trích `userId` từ `CurrentUser.require()`, dựng `SetupCommand` và gọi `AccountServiceImpl.completeSetup(userId, SetupCommand, avatar)`.
8. **Kiểm tra định danh và trùng `username` ngoài giao dịch DB:** `AccountServiceImpl` kiểm tra toàn bộ quy tắc nhập liệu (`username`, `displayName`, `bio` grapheme ≤ 155, `gradeLevel`) rồi gọi `UserRepository.existsByUsernameLower(username.toLowerCase())` kiểm trùng không phân biệt hoa/thường (kể cả tài khoản `DELETED`).
9. **Nhận kết quả kiểm tra `username`:** `UserRepository` trả `boolean exists` về `AccountServiceImpl`.
10. *(Nhánh dữ liệu sai định dạng hoặc trùng `username`)* `AccountServiceImpl` ném `BusinessException(VALIDATION_FAILED)` hoặc `BusinessException(USERNAME_TAKEN)`; `ApiExceptionHandler` trả `400 VALIDATION_FAILED (errors[])` hoặc `409 USERNAME_TAKEN` về `Client` (no-write).
11. *(Nhánh hợp lệ — tùy chọn có tệp `avatar`)* Vẫn ngoài TX DB, `AccountServiceImpl` gọi `CloudinaryFileStorage.store(avatar, UploadPolicy.AVATAR, "avatars")` kiểm tra magic bytes, giới hạn 5 MB và tải ảnh lên Cloudinary.
12. *(Nhánh ảnh sai định dạng hoặc vượt 5 MB)* Sai định dạng (kể cả GIF) hoặc quá 5 MB được ánh xạ thành `400 VALIDATION_FAILED` hoặc `413 PAYLOAD_TOO_LARGE` mà không mở TX DB.
13. *(Nhánh tải ảnh thành công)* `CloudinaryFileStorage` trả `StoredFile(url, publicId)` cho bước lưu `Profile` và dự phòng xóa bù nếu TX DB sau đó rollback.
14. **Mở giao dịch DB và đọc thực thể `User`:** `AccountServiceImpl` mở `TransactionTemplate` và gọi `UserRepository.findById(userId)`.
15. **Nhận thực thể `User` managed:** `UserRepository` trả `Optional<User>` đã được Hibernate ORM hydrate ngầm.
16. *(Nhánh sai điều kiện trạng thái — tùy chọn dọn ảnh)* Nếu `status != ACTIVE` hoặc `verificationLevel == NONE` và trước đó đã tải ảnh, `AccountServiceImpl` gọi bù `CloudinaryFileStorage.delete(storedFile.publicId)`.
17. *(Nhánh sai điều kiện trạng thái)* Giao dịch rollback không ghi DB; `ApiExceptionHandler` trả `403 ONBOARDING_REQUIRED (step="VERIFY_EMAIL")` hoặc `403 FORBIDDEN` về `Client`.
18. *(Nhánh hợp lệ `ACTIVE` và `EMAIL_VERIFIED`)* `AccountServiceImpl` gọi `User.completeSetup(username, trimmedDisplayName)` để gán `username` (giữ hoa/thường), `displayName` (giữ hoặc đã sửa từ tên Google) và nâng `verificationLevel = SETUP_COMPLETED`.
19. **Tạo và lưu `Profile`:** Trong cùng giao dịch, `AccountServiceImpl` khởi tạo `Profile.create(user, avatarUrl, normalizedBio, gradeLevel)` và gọi `ProfileRepository.save(...)`.
20. **Xác nhận lưu `Profile`:** `ProfileRepository` trả về `Profile` đã persist.
21. *(Nhánh đua tranh `lower(username)` — tùy chọn dọn ảnh)* Nếu đụng chỉ mục duy nhất `uq_users_username_lower` ném `DataIntegrityViolationException`, Spring rollback toàn bộ TX và `AccountServiceImpl` gọi bù `CloudinaryFileStorage.delete(storedFile.publicId)` để xóa ảnh mồ côi.
22. *(Nhánh đua tranh `lower(username)`)* `AccountServiceImpl` ném `BusinessException(USERNAME_TAKEN)` để `ApiExceptionHandler` trả `409 USERNAME_TAKEN` về `Client`.
23. *(Nhánh commit thành công)* Hibernate dirty-checking tự flush `UPDATE users` cùng `INSERT profiles` khi commit; ngay sau commit, `AccountServiceImpl` gọi `AccountGateImpl.evict(userId)` để làm mới cache cổng chặn.
24. **Trả kết quả dịch vụ:** `AccountServiceImpl` trả `SetupResult` (tách khỏi JPA entity) về `MeController`.
25. **Phản hồi `200 OK`:** `MeController` ánh xạ sang `SetupResponse` và trả `200 OK` về `Client (AccountSetupPage)`.

<!-- sequence-steps:authored:end -->

---

## Kiểm chứng và quyết định mở

### Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M01-001` & `SC-M01-007`)

| Mã SC và sự kiện / ngoại lệ | Đầu vào tiêu biểu | HTTP status và `code` | Lưu trữ, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M01-001 E16` | Email mới `binh.study@example.test`, tên Google `"Trần Bình"`, đồng ý `P2.0` → bước 3 đặt `username="Binh_12A1"`, sửa `displayName="Bình Trần"`, bỏ qua tùy chọn | Pha 1: `409 SIGNUP_CONSENT_REQUIRED` → Pha 2: `200 OK` (+ cookie) → Bước 3: `200 OK` | `users` (`ACTIVE/USER/SETUP_COMPLETED`, `password=null`, `google_link=sub`, `username="Binh_12A1"`, `display_name="Bình Trần"`); `policy_consents` lưu `P2.0`; `login_sessions` có phiên `P01`; `profiles` được tạo; không có `magic_links`; UI vào `/` |
| `SC-M01-001 E17` | Email mới, mở `GoogleSignupConsentDialog`, bấm `"Hủy"` hoặc không đánh dấu đồng ý | Pha 1: `409 SIGNUP_CONSENT_REQUIRED`; không gọi pha 2 (hoặc `400 VALIDATION_FAILED`) | Không tạo `users`, `policy_consents`, `login_sessions`; dialog báo lỗi dưới checkbox hoặc đóng về trang trước |
| `SC-M01-001 E18` | Email mới khi `REGISTRATION_PAUSED=true` | `403 REGISTRATION_PAUSED` | Không tạo tài khoản Google mới; `/register` khóa nút, `/login` hiện `InlineAlert` tạm dừng đăng ký |
| `SC-M01-001 E19` | Email mới khi `MAINTENANCE_MODE=true` | `503 MAINTENANCE` | Không ghi DB; `AppGate` hiện `SCR-SHARED-03` (`MaintenancePage`) |
| `SC-M01-001 E20` | Bấm Google trên `/register` với email đã có tài khoản iShare | `200 OK` (nếu `ACTIVE`) hoặc mã cổng đăng nhập | Không tạo tài khoản thứ hai, không mở `GoogleSignupConsentDialog`; xử lý theo nhánh tài khoản sẵn có (`UC-M01-015`) |
| `SC-M01-001 E21` | Mở `/policy` từ `GoogleSignupConsentDialog`, đọc xong quay lại đồng ý và hoàn tất bước 3 | `200` (`GET /policies/current`) → `200` (pha 2) → `200` (setup) | Đọc `/policy` không tự tạo `policy_consents`; dialog ở tab đăng ký giữ nguyên `pendingConsent`, hoàn tất đến `SETUP_COMPLETED` |
| `SC-M01-001 E22–E26` | Sau pha 2, gửi bước 3 với `username` thiếu / sai quy tắc / trùng (kể cả `DELETED`) hoặc `displayName` rỗng / >50 / ký tự cấm (`"An 😊"`), rồi sửa gửi lại | Lỗi: `400 VALIDATION_FAILED` / `409 USERNAME_TAKEN`; sửa lại: `200 OK` | Giữ `EMAIL_VERIFIED` khi lỗi; sửa xong đạt `SETUP_COMPLETED` |
| `SC-M01-007 E68` | Email Google trùng tài khoản email `ACTIVE/NONE` (kể cả khi `REGISTRATION_PAUSED=true`) → tự liên kết → bước 3 | Pha 1: `200 OK` (`nextStep="SETUP"`) → Bước 3: `200 OK` | Gắn `users.google_link = sub`, nâng `NONE → EMAIL_VERIFIED`, giữ nguyên `users.password`, ghi `notifications` + `notification_emails` (`GOOGLE_LINKED`), đẩy SSE sau commit, mở phiên `P01`, hoàn tất bước 3 → `SETUP_COMPLETED` |
| `SC-M01-007 E69` | Email Google trùng tài khoản email `DEACTIVATED` | `403 ACCOUNT_DEACTIVATED` | Không ghi `google_link`, giữ `DEACTIVATED`, không mở phiên; UI hiện `SCR-M01-04--deactivated` dẫn sang `/reactivate` |
| `SC-M01-007 E70` | Email Google trước đây thuộc tài khoản đã `DELETED` (email đã bị xóa/giải phóng theo `BR-M01-47`) | `409 SIGNUP_CONSENT_REQUIRED` (tạo mới) | Không khớp vào dòng `DELETED` cũ; chuyển sang luồng đăng ký mới hai pha bình thường |
| `SC-M01-007 E71` | Email Google trùng tài khoản email `USER/MOD` khi `MAINTENANCE_MODE=true` (`GAP-SC-M01-003`) | `503 MAINTENANCE` | Không ghi `google_link`, không nâng mức xác minh, không ghi thông báo, không mở phiên; UI hiện bảo trì |
| `SC-M01-007 E72` | Bấm Google trên `/login` (`SCR-M01-04`) bằng email chưa có tài khoản | `409 SIGNUP_CONSENT_REQUIRED` | Mở `SCR-M01-04--google-consent`, đi tiếp pha 2 → `/register/setup` |
| `SC-M01-007 E73–E79` | Tự liên kết `NONE → EMAIL_VERIFIED` rồi gặp lỗi bước 3 (thiếu/sai/trùng username, sai displayName, không có phiên) | `400` / `409` / `401`; sửa đúng → `200 OK` | Khi không có phiên ở bước 3 (`E78`/`E67`): `401 UNAUTHENTICATED`, giữ `EMAIL_VERIFIED`; lỗi validation sửa gửi lại → `SETUP_COMPLETED` |

### Kiểm chứng bổ sung mức triển khai (`IMP`)

| Mã kiểm chứng | Nguồn thiết kế | Tình huống kỹ thuật | Kết quả HTTP và trạng thái lưu trữ / UI kỳ vọng |
|---|---|---|---|
| `IMP-G01` | `ARCH-001` §5.2, §5.19 | Kiểm ranh giới module (ArchUnit) | `user` không import `notification` hay `workflow`; chỉ `AccountWorkflowServiceImpl` gọi đồng thời `AuthService`, `NotificationService` và `EmailQueueService` |
| `IMP-G02` | `ARCH-001` §5.5 | Lỗi DB tại `EmailQueueService.enqueue` trong nhánh tự liên kết | Rollback nguyên tử toàn bộ TX: `users.google_link` vẫn `null`, `verification_level` giữ `NONE`, không lưu `notifications` và không lưu `login_sessions`; trả `500` |
| `IMP-G03` | `ARCH-001` §5.5, `DEC-069` | `SseService.send` lỗi sau khi TX tự liên kết đã commit | Không rollback DB, vẫn trả `200 OK AuthResponse`; thông báo `GOOGLE_LINKED` vẫn tồn tại trong `notifications` để client tải khi mở chuông |
| `IMP-G04` | `ARCH-001` §5.7.3, `GAP-SC-M01-007` | Gửi `idToken` giả mạo, sai `aud` hoặc đã hết hạn | `GoogleIdTokenVerifier.verify` từ chối ngoài TX DB → `401 UNAUTHENTICATED`, không ghi DB |
| `IMP-G05` | `DB-M01` UNIQUE `google_link`/`email` | Hai request pha 2 gửi đồng thời cùng `idToken` | Request 1 commit `200`; Request 2 bắt `DataIntegrityViolationException`, rollback sạch, trả `409 CONFLICT` (hoặc người dùng bấm lại sẽ vào nhánh đăng nhập sẵn có) |
| `IMP-G06` | `SKILL.md`, `QUALITY-STANDARD.md` §2.8 | Mất kết nối mạng sau khi server commit pha 2 | Client nhận lỗi mạng; lần bấm Google kế tiếp khớp ngay `users.google_link`, trả `200 AuthResponse(nextStep="SETUP")` mà không hỏi đồng ý lại hay tạo trùng tài khoản |

### Quyết định mở và xung đột SC–ARCH ghi nhận

1. **Giữ nguyên GAP nguồn:** `GAP-SC-M01-003` (chọn cách kiểm `MAINTENANCE_MODE` trước khi ghi `google_link` cho tài khoản khác `ADMIN` để bảo đảm no-write rejection theo `BR-M01-37`), `GAP-SC-M01-007` (xử lý khi người dùng hủy popup hoặc Google trả lỗi).
2. **Đề xuất bổ sung ARCH v0.5 và mã nguồn FE skeleton (để tổng hợp vào `arch-conflicts.md`):**
   - `ARCH-001` §5.8 chưa liệt kê `REGISTRATION_PAUSED` (`403`) và `ACCOUNT_DEACTIVATED` (`403`) trong danh sách mã riêng của `UserErrorCode`, dù FE phải render hai trạng thái artboard khác hẳn nhau (`SCR-M01-01--paused` và `SCR-M01-04--deactivated` kèm nút tới `/reactivate`). Đề xuất bổ sung hai mã này theo quy tắc §6.5 Q4.
   - `source/frontend/src/shared/auth.ts` hiện có chữ ký `loginWithGoogle(idToken: string)` và `AuthError(status, code)` chưa hỗ trợ `acceptedPolicyVersionId?: number` và chưa giữ `extra` (`email`, `policyVersionId`, `policyVersion`) từ `ProblemDetail` — cần cập nhật trước khi cài đặt `GoogleSignupConsentDialog`.
   - `ARCH-001` §5.8 ghi `AuthController` có `POST /google`, trong khi §5.19 ghi `AccountWorkflowController` đăng ký `POST /api/v1/auth/google` (và nhấn mạnh *"Một method/path chỉ có một handler"*). Thiết kế đặt handler `POST /api/v1/auth/google` duy nhất tại `AccountWorkflowController` (để điều phối `notification`), bỏ khỏi `AuthController`.
