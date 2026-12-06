<!-- [Vietnamese Doc] Chi tiết triển khai, biến thể đăng ký bằng Google. -->

# M01-02 — Đăng ký bằng Google: chi tiết triển khai

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

**Phạm vi.**

- **Actor:** ACT-001 Guest, thành ACT-002 khi có phiên. ACT-004 Google Identity hỗ trợ.
- **Kích hoạt:** Guest bấm "Tiếp tục với Google" trên `/register`, hoặc trên `/login` khi email Google chưa có tài khoản (SC-M01-007 E56).
- **Tiền điều kiện:** chưa có phiên. Email Google chưa thuộc tài khoản nào.
- **Kết quả:** tài khoản Google ACTIVE/USER/SETUP_COMPLETED, `google_link` là `sub` của Google, không có mật khẩu, có bản ghi đồng ý.
- **Baseline:** SC-M01-001 E16–E26 (v1.5, Đang soạn) và UC-M01-004/003 (US rev 2.3, Chờ duyệt).

Các giai đoạn dùng chung S1, S2, S3, S4 ở [phần chung](../M01_common/M01-00-common-detail.md). Danh mục màn hình và hợp đồng hàm ở [phân tích–thiết kế](M01-02-google-registration-analysis-design.md). Tóm tắt ở [report](M01-02-google-registration.md).

## 1. Yêu cầu và hợp đồng thiết kế

| Căn cứ | Nhánh hoặc trạng thái | Thao tác |
|---|---|---|
| FR-M01-04.01, BR-M01-08 | Email mới: tạo tài khoản Google ACTIVE/EMAIL_VERIFIED, đưa tới bước 3 | A06 → `AuthService.signInWithGoogle` |
| FR-M01-04.07/12/13, BR-M01-03 | Phải đánh dấu cùng ô đồng ý, lưu phiên bản và thời điểm | A05 trả `SIGNUP_CONSENT_REQUIRED`, A06 nhận `acceptedPolicyVersionId` |
| FR-M01-04.10, FR-M01-01.12, BR-M01-33/37 | Tạm dừng đăng ký, bảo trì | S1 trong A06 |
| FR-M01-04.02/03 | Điền sẵn display_name bằng tên Google, username tự đặt | `prefill.displayName` của response, S3 |
| FR-M01-04.04/06, BR-M01-09 | Email đã có: liên kết hoặc đăng nhập | Chuyển sang SC-M01-007 (ngoài phạm vi) |
| FR-M01-04.08 | Đăng nhập Google tạo phiên mới cho thiết bị | S4 trong A06 |

### 1.1 HTTP và DTO

| HTTP | Hàm frontend | Thành công | Lỗi (problem+json, `code`) |
|---|---|---|---|
| `POST /api/v1/auth/google` pha 1 `{ idToken, device }` | `loginWithGoogle(idToken)` | Email đã có: `200 AuthResponse` (ngoài phạm vi) | `409 SIGNUP_CONSENT_REQUIRED` (`email`, `googleName`, `policyVersionId`, `policyVersion`) · `401 GOOGLE_TOKEN_INVALID` · `400 VALIDATION_FAILED` |
| `POST /api/v1/auth/google` pha 2 `{ idToken, device, acceptedPolicyVersionId }` | `loginWithGoogle(idToken, policyVersionId)` | `201 AuthResponse { nextStep: "SETUP", prefill: { displayName } }` + `Set-Cookie ISHARE_RT` | `403 REGISTRATION_PAUSED` · `503 MAINTENANCE` · `409 POLICY_VERSION_CHANGED` · `401 GOOGLE_TOKEN_INVALID` (token đã hết hạn, khoảng 1 giờ) · `409 EMAIL_TAKEN` (đua ghi) |
| `PUT /api/v1/me/setup` | `completeSetup(form, avatarFile)` | Xem [S3](../M01_common/M01-00-common-detail.md#143-thứ-tự-gọi-và-lỗi) | |

Ví dụ pha 1 (SC-M01-001 E16.3–E16.4):

```json
{ "idToken": "eyJhbGciOiJSUzI1NiIs…", "device": "Mozilla/5.0 …" }
```

```json
{ "status": 409, "code": "SIGNUP_CONSENT_REQUIRED", "email": "binh.study@example.test", "googleName": "Trần Bình", "policyVersionId": 2, "policyVersion": "2.0" }
```

Ví dụ pha 2 (E16.5–E16.6):

```json
{ "idToken": "eyJhbGciOiJSUzI1NiIs…", "device": "Mozilla/5.0 …", "acceptedPolicyVersionId": 2 }
```

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9…", "expiresAt": "2026-11-06T03:00:00Z", "user": { "id": 102, "username": null, "displayName": null, "avatarUrl": null, "role": "USER" }, "nextStep": "SETUP", "prefill": { "displayName": "Trần Bình" } }
```

`GoogleAuthRequest` có ba trường. `idToken` là `@NotBlank`. `device` là `@NotBlank @Size(max = 255)`. `acceptedPolicyVersionId` là `Long`, có thể `null`. Client chỉ gửi trường này từ hộp thoại đồng ý, không lấy từ ô đồng ý của form email, để giữ đúng thứ tự của SC (danh tính trước, đồng ý sau).

## 2. Sơ đồ lớp

Lớp client dùng [sơ đồ chung §2.2](../M01_common/M01-00-common-detail.md#22-sơ-đồ-lớp-client-chuẩn). Sơ đồ server dưới đây hợp nhất các lớp của biến thể, kể cả bước 3.

```mermaid
classDiagram
    direction LR
    class AccountWorkflowController {
        -AccountWorkflowService accountWorkflowService
        -RefreshCookies refreshCookies
        +google(GoogleAuthRequest) AuthResponse
    }
    class GoogleAuthRequest {
        +String idToken
        +String device
        +Long? acceptedPolicyVersionId
    }
    class MeController {
        -AccountService accountService
        +completeSetup(CurrentUser, SetupRequest, MultipartFile) SetupResponse
    }
    class RefreshCookies {
        +issue(String rawRefreshToken) ResponseCookie
    }
    class AccountWorkflowService {
        <<interface>>
        +continueWithGoogle(GoogleAuthCommand) GoogleSignInResult
    }
    class AccountWorkflowServiceImpl {
        -AuthService authService
        -NotificationService notificationService
    }
    class AuthService {
        <<interface>>
        +verifyGoogleToken(String idToken) GoogleIdentity
        +signInWithGoogle(GoogleIdentity, Long acceptedPolicyVersionId, String device) GoogleSignInResult
    }
    class AuthServiceImpl {
        -GoogleIdTokenVerifier googleIdTokenVerifier
        -SignupGuard signupGuard
        -PolicyService policyService
        -SessionService sessionService
        -UserRepository userRepository
        -Clock clock
    }
    class GoogleIdTokenVerifier {
        +verify(String idToken) GoogleIdentity
    }
    class GoogleIdentity {
        +String subject
        +String email
        +boolean emailVerified
        +String name
    }
    class GoogleSignInResult {
        +Kind kind
        +AuthResult auth
        +String? prefillDisplayName
    }
    class SignupGuard {
        -FeatureSwitchService featureSwitchService
        +assertSignupOpen()
    }
    class FeatureSwitchService {
        <<interface>>
        +isOn(ConfigSwitchName) boolean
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
    class AccountService {
        <<interface>>
        +completeSetup(long userId, SetupCommand, MultipartFile) SetupResult
    }
    class UserRepository {
        <<interface>>
        +findByGoogleLink(String subject) Optional~User~
        +findByEmailIgnoreCaseForUpdate(String email) Optional~User~
        +findByIdForUpdate(long) Optional~User~
        +existsByUsernameIgnoreCaseAndIdNot(String, long) boolean
        +save(User) User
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
        +registerWithGoogle(String email, String googleSubject, Instant now)$ User
        +completeSetup(String username, String displayName)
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
    note for AccountWorkflowServiceImpl "NotificationService chỉ dùng ở nhánh liên kết, ngoài phạm vi"
    AccountWorkflowController ..> AccountWorkflowService
    AccountWorkflowController ..> GoogleAuthRequest
    AccountWorkflowController ..> RefreshCookies
    MeController ..> AccountService
    AccountWorkflowService <|.. AccountWorkflowServiceImpl
    AccountWorkflowServiceImpl ..> AuthService
    AuthService <|.. AuthServiceImpl
    AuthServiceImpl ..> GoogleIdTokenVerifier
    GoogleIdTokenVerifier ..> GoogleIdentity
    AuthServiceImpl ..> GoogleSignInResult
    AuthServiceImpl ..> SignupGuard
    AuthServiceImpl ..> PolicyService
    AuthServiceImpl ..> SessionService
    AuthServiceImpl ..> UserRepository
    SignupGuard ..> FeatureSwitchService
    PolicyService ..> PolicyVersionRepository
    PolicyService ..> PolicyConsentRepository
    SessionService ..> LoginSessionRepository
    SessionService ..> AccessTokenService
    AccountService ..> UserRepository
    AccountService ..> ProfileRepository
    UserRepository ..> User
    LoginSessionRepository ..> LoginSession
    ProfileRepository ..> Profile
    User "1" o-- "0..*" PolicyConsent
    PolicyConsent "0..*" --> "1" PolicyVersion
    User "1" o-- "0..*" LoginSession
    User "1" o-- "0..1" Profile
```

[![Sơ đồ lớp server hợp nhất của biến thể đăng ký bằng Google](diagrams/M01-02-server-classes.svg)](diagrams/M01-02-server-classes.svg)

## 3. Thứ tự gọi

| Thứ tự và owner | Lời gọi, đối số và dữ liệu đọc | Điều kiện và gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `AccountWorkflowController` | Bean Validation. `accountWorkflowService.continueWithGoogle(new GoogleAuthCommand(req.idToken(), req.device(), req.acceptedPolicyVersionId()))` | `RequestGateFilter` không chặn `/auth/google` khi bảo trì, vì ADMIN cần đăng nhập. | `400 VALIDATION_FAILED` |
| 2 `AccountWorkflowServiceImpl` (không giao dịch) | `identity = authService.verifyGoogleToken(cmd.idToken())` → `googleIdTokenVerifier.verify(idToken)` | Kiểm chữ ký theo JWKS (có cache), `aud = ishare.security.google-client-id`, `exp`, `email_verified = true`. | `401 GOOGLE_TOKEN_INVALID`. Không ghi gì. |
| 3 | `result = authService.signInWithGoogle(identity, cmd.acceptedPolicyVersionId(), cmd.device())` | Bắt đầu giao dịch `@Transactional` trong `AuthServiceImpl`. | — |
| 4 `AuthServiceImpl` | `now = clock.instant()`. `existing = userRepository.findByGoogleLink(identity.subject())`, rỗng thì `userRepository.findByEmailIgnoreCaseForUpdate(identity.email().toLowerCase(Locale.ROOT))` | Có User thì chuyển sang nhánh đăng nhập hoặc liên kết của SC-M01-007 (cổng đăng nhập, liên kết, thông báo), trả `SIGNED_IN` hoặc `LINKED`. | `200 AuthResponse` hoặc lỗi cổng. E20.4 END:HANDED_OFF. Không thiết kế ở đây. |
| 5 | Email mới và `acceptedPolicyVersionId == null` | `current = policyService.current()`. Ném `SIGNUP_CONSENT_REQUIRED` kèm `email`, `googleName = identity.name()`, `policyVersionId = current.getId()`, `policyVersion = current.getVersion()`. | `409 SIGNUP_CONSENT_REQUIRED`. Giao dịch chỉ đọc, rollback, không ghi gì (E16.4, E17). |
| 6 | `signupGuard.assertSignupOpen()` | S1. | `503 MAINTENANCE` (E19.6), `403 REGISTRATION_PAUSED` (E18.6). Không ghi gì. |
| 7 | `version = policyService.requireCurrent(acceptedPolicyVersionId)` | S1. | `409 POLICY_VERSION_CHANGED` |
| 8 | `user = User.registerWithGoogle(email, identity.subject(), now)` → `userRepository.save(user)` | `setEmail(email)`, `setGoogleLink(subject)`, `setPassword(null)`, `setRole(USER)`, `setStatus(ACTIVE)`, `setVerificationLevel(EMAIL_VERIFIED)`, `setCreatedAt(now)`, `setIsRoot(false)`, `setTotalPoints(0)`. | Lỗi unique `email` hoặc `google_link` (đua ghi) dịch thành `409 EMAIL_TAKEN`. Client gửi lại pha 1 một lần và đi vào nhánh đăng nhập. |
| 9 | `policyService.recordConsent(user, version, now)` | `PolicyConsent.of(user, version, now)` → `policyConsentRepository.save`. | — |
| 10 | `session = sessionService.open(user, device, now)` | S4. | — |
| 11 | Trả `GoogleSignInResult(SIGNED_UP, new AuthResult(summary(user), session, SETUP), identity.name())` | Commit: insert `users`, `policy_consents`, `login_sessions`. | Lỗi DB thì rollback toàn bộ, `500`. |
| 12 `AccountWorkflowServiceImpl` | Kind `SIGNED_UP` không có hiệu ứng thông báo. | — | Trả cho controller. |
| 13 `AccountWorkflowController` | `refreshCookies.issue(session.rawRefreshToken())`. Ánh xạ `AuthResponse` với `prefill = { displayName }`. | Đặt cookie sau khi giao dịch đã commit. | `201` |

**Biên ID token.** Pha 2 dùng lại ID token của pha 1. Token Google có hạn khoảng 1 giờ. Nếu người dùng để hộp thoại quá lâu, pha 2 nhận `401 GOOGLE_TOKEN_INVALID`. Client đóng hộp thoại, xóa token và mời bấm Google lại. Không cần trạng thái chờ phía server.

## 4. Sơ đồ tuần tự

### 4.1 Client

```mermaid
sequenceDiagram
    actor G as Guest
    participant R as RegisterPage
    participant B as GoogleLoginButton
    participant D as GoogleSignupConsentDialog
    participant GI as Google Identity Services
    participant Au as SharedAuth
    participant S as Server

    G->>B: Bấm Tiếp tục với Google
    B->>GI: requestIdToken()
    alt Hủy hoặc Google lỗi
        GI-->>B: reject
        Note over B: outGoogleError, không gọi server
    else Có ID token
        GI-->>B: idToken
        B->>Au: loginWithGoogle(idToken)
        Au->>S: POST /api/v1/auth/google idToken, device
        alt 409 SIGNUP_CONSENT_REQUIRED
            S-->>Au: email, googleName, policyVersionId
            Au-->>B: AuthError với extra
            B->>D: Mở với prompt
            opt Đọc chính sách
                G->>D: Bấm liên kết chính sách
                Note over D: /policy mở ở tab mới
            end
            alt Hủy
                G->>D: Bấm Hủy
                D->>B: onCancel()
                Note over B: Xóa idToken và prompt, không có tài khoản
            else Đánh dấu đồng ý và bấm Tạo tài khoản
                G->>D: Đánh dấu, bấm Tạo tài khoản
                D->>B: onConfirm()
                B->>Au: loginWithGoogle(idToken, policyVersionId)
                Au->>S: POST /api/v1/auth/google kèm acceptedPolicyVersionId
                alt 201
                    S-->>Au: AuthResponse nextStep SETUP, prefill và Set-Cookie
                    Au->>Au: applyAuth(res)
                    Au-->>B: AuthResponse
                    B->>R: onSignedIn(res)
                    Note over R: Lưu sessionStorage setupPrefill, điều hướng /register/setup
                else 403 REGISTRATION_PAUSED
                    S-->>Au: problem+json
                    Au-->>B: AuthError
                    B->>R: onError(REGISTRATION_PAUSED)
                    Note over R: Đóng hộp thoại, banner paused
                else 409 POLICY_VERSION_CHANGED
                    S-->>Au: problem+json
                    Au-->>B: AuthError
                    Note over D: Cập nhật phiên bản, bỏ đánh dấu, giữ hộp thoại
                else 401 GOOGLE_TOKEN_INVALID
                    S-->>Au: problem+json
                    Au-->>B: AuthError
                    Note over B: Đóng hộp thoại, mời bấm Google lại
                else 503 MAINTENANCE
                    S-->>Au: problem+json
                    Au-->>B: AuthError
                    Note over R: Hiện trạng thái bảo trì
                end
            end
        else 200 email đã có tài khoản
            S-->>Au: AuthResponse
            Au-->>B: AuthResponse
            B->>R: onSignedIn(res)
            Note over R: Theo nextStep, hành trình đăng nhập SC-M01-007
        else 401 GOOGLE_TOKEN_INVALID
            S-->>Au: problem+json
            Au-->>B: AuthError
            Note over B: outGoogleError
        end
    end
```

[![Tuần tự client của đăng ký bằng Google](diagrams/M01-02-fe-google-sequence.svg)](diagrams/M01-02-fe-google-sequence.svg)

Bước 3 phía client dùng [sơ đồ chung](../M01_common/M01-00-common-detail.md#23-tuần-tự-client-của-bước-3). Ô tên hiển thị được điền sẵn từ `prefill`.

### 4.2 Server

```mermaid
sequenceDiagram
    participant C as AccountWorkflowController
    participant W as AccountWorkflowServiceImpl
    participant A as AuthServiceImpl
    participant V as GoogleIdTokenVerifier
    participant UR as UserRepository
    participant P as PolicyService
    participant Gd as SignupGuard
    participant U as User
    participant Ss as SessionService
    participant LS as LoginSession

    C->>W: continueWithGoogle(GoogleAuthCommand)
    W->>A: verifyGoogleToken(idToken)
    A->>V: verify(idToken)
    break Chữ ký, aud, exp sai hoặc email chưa xác minh
        W-->>C: 401 GOOGLE_TOKEN_INVALID
    end
    V-->>A: GoogleIdentity
    A-->>W: GoogleIdentity
    W->>A: signInWithGoogle(identity, acceptedPolicyVersionId, device)
    Note over A: Giao dịch @Transactional
    A->>UR: findByGoogleLink(subject)
    A->>UR: findByEmailIgnoreCaseForUpdate(email)
    alt Đã có tài khoản
        Note over A: Chuyển nhánh đăng nhập hoặc liên kết SC-M01-007, ngoài phạm vi
        A-->>W: SIGNED_IN hoặc LINKED
        W-->>C: 200 AuthResponse
    else Email mới, chưa có acceptedPolicyVersionId
        A->>P: current()
        P-->>A: PolicyVersion
        A-->>W: 409 SIGNUP_CONSENT_REQUIRED, rollback, không ghi gì
        W-->>C: problem+json email, googleName, policyVersionId
    else Email mới, có acceptedPolicyVersionId
        A->>Gd: assertSignupOpen()
        break Bảo trì hoặc tạm dừng đăng ký
            A-->>C: 503 MAINTENANCE hoặc 403 REGISTRATION_PAUSED
        end
        A->>P: requireCurrent(acceptedPolicyVersionId)
        A->>U: registerWithGoogle(email, subject, now)
        U-->>A: user ACTIVE, EMAIL_VERIFIED, USER
        A->>UR: save(user)
        A->>P: recordConsent(user, version, now)
        A->>Ss: open(user, device, now)
        Ss->>LS: open(user, device, refreshHash, now)
        Note over Ss: LoginSessionRepository.save, AccessTokenService.issue
        Ss-->>A: IssuedSession
        Note over A,UR: Commit, insert users, policy_consents, login_sessions
        A-->>W: SIGNED_UP kèm prefillDisplayName
        W-->>C: GoogleSignInResult
        C-->>C: RefreshCookies.issue(rawRefreshToken), 201 AuthResponse
    end
```

[![Tuần tự server của đăng ký bằng Google](diagrams/M01-02-be-google-sequence.svg)](diagrams/M01-02-be-google-sequence.svg)

Bước 3 phía server dùng [sơ đồ chung](../M01_common/M01-00-common-detail.md#24-tuần-tự-server-của-bước-3).

## 5. Kiểm tra, GAP và quyết định còn mở

### 5.1 Ca kiểm tra theo SC

| SC và sự kiện | Input | HTTP và mã | Dữ liệu lưu, hiệu ứng và UI |
|---|---|---|---|
| SC-M01-001 E16.1–E16.4 | ID token hợp lệ của `binh.study@example.test`, tên "Trần Bình", chưa có tài khoản | 409 `SIGNUP_CONSENT_REQUIRED` | Không có dòng mới. Hộp thoại hiện email, tên và câu đồng ý. |
| E16.5–E16.6 | Cùng token, `acceptedPolicyVersionId = 2` | 201, `nextStep = SETUP`, `prefill.displayName = "Trần Bình"` | `users`: `google_link = sub`, `password = null`, ACTIVE/EMAIL_VERIFIED/USER. Một dòng `policy_consents` (version 2) và một dòng `login_sessions`. Cookie `ISHARE_RT`. UI chuyển `/register/setup`. |
| E16.7–E16.8 | Sửa tên thành "Bình Trần", username `Binh_12A1` | 200 (S3) | `display_name = "Bình Trần"`, SETUP_COMPLETED. |
| E17 | Không đánh dấu, bấm Hủy, hoặc gửi pha 2 không có `acceptedPolicyVersionId` | Client không gửi, hoặc server trả 409 `SIGNUP_CONSENT_REQUIRED` | Không có tài khoản. |
| E18 | `REGISTRATION_PAUSED = ON`, pha 2 | 403 `REGISTRATION_PAUSED` | Không ghi. Hộp thoại đóng, banner `paused`. |
| E19 | `MAINTENANCE_MODE = ON`, pha 2 | 503 `MAINTENANCE` | Không ghi. Trang bảo trì. |
| E20 | Email Google đã thuộc tài khoản | 200 (nhánh đăng nhập) | Không tạo tài khoản thứ hai. SC-M01-007 xử lý tiếp. |
| E21 | Mở chính sách trong hộp thoại rồi đồng ý | 201 như E16.6 | Đọc chính sách không ghi đồng ý. |
| E22–E26 | Lỗi bước 3 | Xem [S3](../M01_common/M01-00-common-detail.md#3-gap-giả-định-và-kiểm-tra-của-phần-chung) | Mức vẫn EMAIL_VERIFIED. |
| GAP-SC-M01-007 *(chỉ triển khai — §2.2 phân tích–thiết kế)* | Người dùng đóng cửa sổ Google | Không có request | Thông báo lỗi trên nút, ở lại trang. |
| *Chỉ triển khai — §3 bước 2* | ID token sai `aud` hoặc đã hết hạn | 401 `GOOGLE_TOKEN_INVALID` | Không ghi. |
| *Chỉ triển khai — §3 bước 8* | Hai tab cùng gửi pha 2 | Một 201, một 409 `EMAIL_TAKEN` rồi gửi lại pha 1 và vào nhánh đăng nhập | Chỉ một tài khoản (unique `email`, `google_link`). |
| *Chỉ triển khai — §3 bước 7* | Phiên bản chính sách mới phát hành giữa hai pha | 409 `POLICY_VERSION_CHANGED` | Hộp thoại cập nhật phiên bản và yêu cầu đánh dấu lại. |

### 5.2 GAP và giả định

| Mã | Quyết định hoặc giả định | Hành vi bị ảnh hưởng |
|---|---|---|
| C1 (đã xác nhận) | Một endpoint `POST /auth/google` hai pha. Pha 1 thiếu đồng ý thì trả `SIGNUP_CONSENT_REQUIRED` và không ghi gì. Pha 2 gửi lại cùng ID token kèm đồng ý. | A05, A06 |
| GAP-SC-M01-007 | Hủy hoặc lỗi ở Google Identity Services thì client báo lỗi và không gọi server. Token sai thì `401 GOOGLE_TOKEN_INVALID`. Không bổ sung hành vi khác (nút thử lại chỉ là bấm lại nút Google). | GoogleLoginButton |
| GAP-SC-M01-002 | Phiên mở ngay khi tạo tài khoản Google. | A06, S3 |
| A-05 | Tên điền sẵn trả trong `prefill` và giữ ở `sessionStorage`. Không ghi vào `users` trước bước 3. | S3 |
| A-08 | Thứ tự kiểm ở pha 2 theo SC E18, E19: hỏi đồng ý trước, kiểm công tắc khi tạo. Có thể cân nhắc kiểm công tắc ngay ở pha 1 để người dùng không phải đồng ý vô ích. Việc này cần stakeholder đồng ý vì khác thứ tự của SC. | A05, A06 |
| D2 | Hộp thoại đồng ý cho Google chưa có trong handoff. Dựng từ `Dialog`, `Checkbox`, `Link`, `Button` của UI-KIT, cần bổ sung vào bàn giao UI. | UI |

### 5.3 Mâu thuẫn SC ↔ ARCH, code và đề xuất sửa nguồn

| Mã | SC hoặc nguồn | ARCH-001 / code | Tác động | Đề xuất sửa |
|---|---|---|---|---|
| C1 | SC-M01-001 E16.4–E16.6, E17. FR-M01-04.07/12/13 | §5.8 `loginWithGoogle(idToken, device)` và §6.6 mục 2 `POST /auth/google {idToken, device}` tạo tài khoản mới mà không có đồng ý | Tài khoản được tạo khi chưa đồng ý chính sách | §5.8: thay bằng `verifyGoogleToken(idToken)` và `signInWithGoogle(identity, acceptedPolicyVersionId, device)`. §6.6 mục 2: body thêm `acceptedPolicyVersionId?`, mô tả pha `409 SIGNUP_CONSENT_REQUIRED`. §6.5: thêm `SIGNUP_CONSENT_REQUIRED`, `GOOGLE_TOKEN_INVALID`, `REGISTRATION_PAUSED`, `POLICY_VERSION_CHANGED`. §7.5.1: `GoogleLoginButton` mở `GoogleSignupConsentDialog`. |
| C5 | Checkout | §5.1 gốc `com.ishare`. Backend skeleton dùng `vn.ishare` và cấu hình Spring OAuth2 client kiểu chuyển hướng (`/login/oauth2/code/google`, test `GoogleOAuthConfigurationTests`) | Lệch package. Lệch cách đăng nhập Google so với ARCH §9 mục 7 và frontend base (ID token). | ARCH đổi gốc sang `vn.ishare`. Skeleton backend bỏ cấu hình `oauth2-client` chuyển hướng và dùng `GoogleIdTokenVerifier` với `ishare.security.google-client-id`. |
| C7 | `shared/auth.ts` hiện tại | `AuthError(status, code)` không giữ thuộc tính problem+json. `loginWithGoogle(idToken)` không có tham số đồng ý. | Client không đọc được `email`, `googleName`, `policyVersionId` | Thêm `extra` vào `AuthError` và tham số `acceptedPolicyVersionId?` cho `loginWithGoogle`. |

**Lỗi dữ liệu SC (đề xuất sửa SC):**

- E17.5 ghi Guest đánh dấu (`consent=true`), trong khi điều kiện nhánh và E17.6 là không đồng ý.
- E22.9–E26.9 sửa về dữ liệu email (`An_12A1`, "Minh An"), trong khi kết quả E22.10–E26.10 ghi `Binh_12A1`, "Bình Trần".

Ca kiểm thử dùng dữ liệu nhất quán như bảng §5.1.

**Còn mở.** A-08 (thứ tự kiểm công tắc ở pha 1) và D2 (bổ sung hộp thoại vào bàn giao UI) cần stakeholder quyết. Không điểm nào chặn triển khai.
