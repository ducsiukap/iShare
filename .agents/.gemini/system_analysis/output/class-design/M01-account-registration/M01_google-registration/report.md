<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự cho biến thể M01 — Đăng ký tài khoản bằng Google; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.1. M01 — Đăng ký tài khoản bằng Google

- **Tác nhân:** `ACT-001` (Guest) khởi tạo xác thực Google trên `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`); Dịch vụ xác thực Google (`ACT-004`) cấp Google ID token đã xác minh; ngay sau khi tài khoản được tạo (hoặc tự liên kết) và mở phiên, ngữ cảnh chuyển sang `ACT-002` (Chủ tài khoản đã đăng nhập) để hoàn tất bước 3 tại `/register/setup` (`SCR-M01-03`).
- **Kích hoạt và phạm vi:** Guest chọn nút Google trên `/register` hoặc `/login`. Với email chưa có tài khoản iShare, quy trình chạy hai pha (`SIGNUP_CONSENT_REQUIRED` → hộp thoại `GoogleSignupConsentDialog`) để bảo đảm người dùng đồng ý rõ ràng với Privacy Policy/ToS trước khi tạo tài khoản (`ACTIVE / USER / EMAIL_VERIFIED`, không mật khẩu, nạp sẵn tên Google), bỏ qua hoàn toàn bước `MagicLink` (`SCR-M01-02`), rồi sang bước 3 hoàn tất hồ sơ (`SETUP_COMPLETED`). Khi email Google trùng tài khoản email sẵn có, hệ thống tự liên kết không cần xác nhận (`DEC-010`), nâng `NONE → EMAIL_VERIFIED` nếu cần, đồng thời ghi `Notification` và xếp hàng đợi `NotificationEmail` (`GOOGLE_LINKED`) trong cùng giao dịch.
- **Kết quả nghiệp vụ:** Tài khoản mới đạt `ACTIVE / USER / SETUP_COMPLETED` với `password = null`, `google_link = sub`, bản ghi `PolicyConsent`, phiên `LoginSession` và hồ sơ `Profile`; ở nhánh tự liên kết, tài khoản email sẵn có gắn thêm `google_link = sub`, giữ nguyên mật khẩu cũ và nhận thông báo bảo mật `GOOGLE_LINKED` (in-app + email hàng đợi).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M01 v1.10](../../../../../../../docs/specs/fr/FR-M01.md), [FR-M02 v1.6](../../../../../../../docs/specs/fr/FR-M02.md) và [FR-M07 v1.5](../../../../../../../docs/specs/fr/FR-M07.md), đặc tả use case [US-M01 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M01.md), kịch bản [SC-M01 (Đang soạn)](../../../../../../../docs/specs/scenarios/M01/SC-M01.md), [Chi tiết dùng chung M01-00](../M01_common/detail.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.1.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token/cookie, bộ lọc bảo mật, công tắc tính năng, kênh SSE dùng chung, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể đăng ký bằng Google được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `RegisterPage` (`/register`, `SCR-M01-01`) và `LoginPage` (`/login`, `SCR-M01-04`): cùng gắn `GoogleLoginButton` và `GoogleSignupConsentDialog`; điều phối hai pha gửi Google ID token và điều hướng sang bước 3 (`/register/setup`) hoặc trang chủ (`/`).
  - `GoogleLoginButton`: kết nối Google Identity Services (`ACT-004`) và phát `onIdToken(idToken)` về trang chủ quản.
  - `GoogleSignupConsentDialog`: hộp thoại xác nhận đồng ý Privacy Policy/ToS hiển thị email Google, ô checkbox đồng ý và liên kết mở `PolicyPage`.
  - `AccountSetupPage` (`/register/setup`, `SCR-M01-03`): nạp sẵn `displayName` từ Google qua `GET /me`, tiếp nhận `username` cùng các trường tùy chọn (`bio`, `gradeLevel`, `avatarFile`) và hoàn tất bước 3.
  - `PolicyPage` (`/policy`, `SCR-M01-09`): hiển thị toàn văn chính sách hiện hành ở tab mới (chỉ đọc, không tự ghi đồng ý).
- **Tầng gọi API (`API`):**
  - `UserApi`: cung cấp `loginWithGoogle(idToken, acceptedPolicyVersionId?)` (ở mức triển khai chi tiết trong `detail.md` được bọc qua `shared/auth.ts`), `getCurrentPolicy()`, `getMe()` và `completeSetup(input, avatar)`.
  - `SharedApi`: lớp gọi HTTP và kiểm tra tệp tải lên dùng chung (`apiFetch`, `checkUpload`).
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `GoogleConsentChallenge`: ngữ cảnh chờ đồng ý pha 2 (`idToken`, `email`, `policyVersionId`, `policyVersion`).
  - `AuthSession`: gói phiên sau khi tạo tài khoản hoặc tự liên kết (`accessToken`, `expiresAt`, `user`, `nextStep`).
  - `AccountProfile`: mô hình hồ sơ tài khoản ở bước 3 (`id`, `email`, `username`, `displayName`, `avatarUrl`, `bio`, `gradeLevel`, `verificationLevel`).
  - `PolicyVersion`: mô hình phiên bản chính sách hiện hành (`id`, `version`, `content`, `releasedAt`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class RegisterPage {
            -pendingConsent: GoogleConsentChallenge | null
            +handleGoogleIdToken(idToken: string) void
            +handleConsentConfirm(policyVersionId: number) void
        }

        class LoginPage {
            -pendingConsent: GoogleConsentChallenge | null
            +handleGoogleIdToken(idToken: string) void
            +handleConsentConfirm(policyVersionId: number) void
        }

        class GoogleLoginButton {
            +label: string
            +onIdToken(idToken: string) void
        }

        class GoogleSignupConsentDialog {
            +open: boolean
            +email: string
            +policyVersionId: number
            -checked: boolean
            +onConfirm(policyVersionId: number) void
            +onCancel() void
        }

        class AccountSetupPage {
            +username: string
            +displayName: string
            +bio: string
            +gradeLevel: GradeLevel | null
            -avatarFile: File | null
            +handleAvatarChange(file: File | null) void
            +handleSubmit() void
        }

        class PolicyPage {
            +policy: PolicyVersion | null
        }
    }

    namespace API {
        class UserApi {
            +loginWithGoogle(idToken: string, acceptedPolicyVersionId?: number) Promise~AuthSession~
            +getCurrentPolicy() Promise~PolicyVersion~
            +getMe() Promise~AccountProfile~
            +completeSetup(input: SetupInput, avatar: File | null) Promise~AccountProfile~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
            +checkUpload(file: File, kinds: string[]) string | null
        }
    }

    namespace Entities {
        class GoogleConsentChallenge {
            +idToken: string
            +email: string
            +policyVersionId: number
            +policyVersion: string
        }

        class AuthSession {
            +accessToken: string
            +expiresAt: string
            +user: AccountProfile
            +nextStep: string | null
        }

        class AccountProfile {
            +id: number
            +email: string
            +username: string | null
            +displayName: string | null
            +avatarUrl: string | null
            +bio: string | null
            +gradeLevel: GradeLevel | null
            +verificationLevel: VerificationLevel
        }

        class PolicyVersion {
            +id: number
            +version: string
            +content: string
            +releasedAt: string
        }
    }

    RegisterPage *-- GoogleLoginButton : chứa nút Google
    RegisterPage *-- GoogleSignupConsentDialog : mở khi email mới
    LoginPage *-- GoogleLoginButton : chứa nút Google
    LoginPage *-- GoogleSignupConsentDialog : mở khi email mới
    GoogleSignupConsentDialog ..> PolicyPage : mở đọc chính sách
    RegisterPage ..> AccountSetupPage : chuyển sau pha 2
    LoginPage ..> AccountSetupPage : chuyển sau pha 2
    RegisterPage ..> UserApi : gọi loginWithGoogle
    LoginPage ..> UserApi : gọi loginWithGoogle
    AccountSetupPage ..> UserApi : đọc hồ sơ và hoàn tất bước 3
    AccountSetupPage ..> SharedApi : kiểm tệp ảnh bằng checkUpload
    PolicyPage ..> UserApi : tải phiên bản chính sách
    UserApi ..> SharedApi : gửi HTTP qua apiFetch
    UserApi ..> AuthSession : trả phiên đăng nhập
    UserApi ..> AccountProfile : trả hồ sơ tài khoản
    UserApi ..> PolicyVersion : trả chính sách hiện hành
    RegisterPage o-- GoogleConsentChallenge : lưu trạng thái chờ pha 2
    LoginPage o-- GoogleConsentChallenge : lưu trạng thái chờ pha 2
    AuthSession *-- AccountProfile : chứa thông tin người dùng
```

[![Biểu đồ lớp phía client — M01 đăng ký tài khoản bằng Google](diagrams/M01-google-report-client-classes.svg)](diagrams/M01-google-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5 §5.2 và §5.19) đặt điểm vào `POST /api/v1/auth/google` duy nhất tại tầng điều phối `workflow` để điều phối nguyên tử liên module xuống `user` (tầng 2) và `notification` (tầng 7) mà không vi phạm ranh giới phụ thuộc một chiều, được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `AccountWorkflowController` (`/api/v1/auth/google`): tiếp nhận cả pha 1, pha 2 tạo mới và nhánh tự liên kết, gắn cookie refresh `ISHARE_RT` khi thành công.
  - `MeController` (`/api/v1/me`, `/api/v1/me/setup`): tiếp nhận `me()` và `completeSetup(data, avatar)` cho bước 3 dùng chung.
  - `PolicyController` (`/api/v1/policies/current`): cung cấp endpoint chỉ đọc `current()` cho `PolicyPage`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `AccountWorkflowService` / `AccountWorkflowServiceImpl`: xác thực Google ID token ngoài giao dịch DB, mở một `TransactionTemplate` duy nhất gọi `AuthService.authenticateGoogleInTx`, đồng thời gọi `NotificationService.notify` và `EmailQueueService.enqueue` (`GOOGLE_LINKED`) trong cùng giao dịch khi nhánh tự liên kết xảy ra, rồi đẩy SSE sau commit.
  - `AuthService` / `AuthServiceImpl` và `GoogleIdTokenVerifier`: xác minh chữ ký RS256/JWKS Google ngoài TX DB, phân tách nhánh tạo mới hai pha và nhánh tự liên kết, tạo `User` + `PolicyConsent` và mở phiên.
  - `PolicyService` / `PolicyServiceImpl`, `SessionService` / `SessionServiceImpl`, `AccountService` / `AccountServiceImpl` và `CloudinaryFileStorage`: quản lý phiên bản chính sách, mở `LoginSession` và hoàn tất bước 3.
  - `NotificationService` / `NotificationServiceImpl` và `EmailQueueService` / `EmailQueueServiceImpl` (module `notification`): ghi thông báo in-app và xếp hàng đợi email bảo mật `GOOGLE_LINKED` trong cùng giao dịch DB, đẩy SSE sau commit.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `UserRepository`, `PolicyVersionRepository`, `PolicyConsentRepository`, `LoginSessionRepository`, `ProfileRepository`, `NotificationRepository` và `NotificationEmailRepository`.
- **Tầng thực thể (`Entities`):**
  - `User` (`createGoogleUser`, `linkGoogle`, `completeSetup`), `PolicyVersion`, `PolicyConsent`, `LoginSession`, `Profile`, `Notification` và `NotificationEmail`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class AccountWorkflowController {
            -accountWorkflowService: AccountWorkflowService
            +google(req: GoogleAuthRequest) ResponseEntity~AuthResponse~
        }

        class MeController {
            -accountService: AccountService
            +me() MeResponse
            +completeSetup(data: SetupRequest, avatar: MultipartFile) SetupResponse
        }

        class PolicyController {
            -policyService: PolicyService
            +current() PolicyVersionResponse
        }
    }

    namespace Service {
        class AccountWorkflowService {
            <<interface>>
            +loginWithGoogle(cmd: GoogleAuthCommand) AuthSessionResult
        }

        class AccountWorkflowServiceImpl {
            -authService: AuthService
            -notificationService: NotificationService
            -emailQueueService: EmailQueueService
            +loginWithGoogle(cmd: GoogleAuthCommand) AuthSessionResult
        }

        class AuthService {
            <<interface>>
            +verifyGoogleIdentity(idToken: String) GoogleIdentity
            +authenticateGoogleInTx(identity: GoogleIdentity, acceptedPolicyVersionId: Long, device: String) GoogleAuthOutcome
        }

        class AuthServiceImpl {
            -googleVerifier: GoogleIdTokenVerifier
            -policyService: PolicyService
            -sessionService: SessionService
            -userRepository: UserRepository
            -policyConsentRepository: PolicyConsentRepository
            +verifyGoogleIdentity(idToken: String) GoogleIdentity
            +authenticateGoogleInTx(identity: GoogleIdentity, acceptedPolicyVersionId: Long, device: String) GoogleAuthOutcome
        }

        class GoogleIdTokenVerifier {
            +verify(idToken: String) GoogleIdentity
        }

        class PolicyService {
            <<interface>>
            +current() PolicyVersion
            +requireCurrentVersion(versionId: long) PolicyVersion
        }

        class PolicyServiceImpl {
            -policyVersionRepository: PolicyVersionRepository
            +current() PolicyVersion
            +requireCurrentVersion(versionId: long) PolicyVersion
        }

        class SessionService {
            <<interface>>
            +open(user: User, device: String) IssuedSession
        }

        class SessionServiceImpl {
            -sessionRepository: LoginSessionRepository
            +open(user: User, device: String) IssuedSession
        }

        class AccountService {
            <<interface>>
            +getCurrentAccount(userId: long) MeResponse
            +completeSetup(userId: long, cmd: SetupCommand, avatar: MultipartFile) SetupResult
        }

        class AccountServiceImpl {
            -userRepository: UserRepository
            -profileRepository: ProfileRepository
            -fileStorage: CloudinaryFileStorage
            +getCurrentAccount(userId: long) MeResponse
            +completeSetup(userId: long, cmd: SetupCommand, avatar: MultipartFile) SetupResult
        }

        class NotificationService {
            <<interface>>
            +notify(recipientId: long, type: NotificationEventType, refs: NotificationRefs) SavedNotification
            +pushAfterCommit(saved: SavedNotification) void
        }

        class NotificationServiceImpl {
            -notificationRepository: NotificationRepository
            +notify(recipientId: long, type: NotificationEventType, refs: NotificationRefs) SavedNotification
            +pushAfterCommit(saved: SavedNotification) void
        }

        class EmailQueueService {
            <<interface>>
            +enqueue(recipientId: long, type: EmailEventType, appealLink: String) void
        }

        class EmailQueueServiceImpl {
            -notificationEmailRepository: NotificationEmailRepository
            +enqueue(recipientId: long, type: EmailEventType, appealLink: String) void
        }

        class CloudinaryFileStorage {
            +store(file: MultipartFile, policy: UploadPolicy, folder: String) StoredFile
        }
    }

    namespace Repository {
        class UserRepository {
            <<interface>>
            +findByGoogleLink(googleSub: String) Optional~User~
            +findByEmailIgnoreCase(email: String) Optional~User~
            +existsByUsernameLower(usernameLower: String) boolean
            +findById(id: Long) Optional~User~
            +save(user: User) User
        }

        class PolicyVersionRepository {
            <<interface>>
            +findTopByOrderByReleasedAtDesc() Optional~PolicyVersion~
        }

        class PolicyConsentRepository {
            <<interface>>
            +save(consent: PolicyConsent) PolicyConsent
        }

        class LoginSessionRepository {
            <<interface>>
            +save(session: LoginSession) LoginSession
        }

        class ProfileRepository {
            <<interface>>
            +findByUserId(userId: long) Optional~Profile~
            +save(profile: Profile) Profile
        }

        class NotificationRepository {
            <<interface>>
            +save(notification: Notification) Notification
            +countByRecipientIdAndReadFalse(recipientId: long) long
        }

        class NotificationEmailRepository {
            <<interface>>
            +save(email: NotificationEmail) NotificationEmail
        }
    }

    namespace Entities {
        class User {
            -id: Long
            -email: String
            -password: String
            -username: String
            -displayName: String
            -role: UserRole
            -status: AccountStatus
            -verificationLevel: VerificationLevel
            -googleLink: String
            -createdAt: Instant
            +createGoogleUser(email: String, googleSub: String, googleName: String, now: Instant) User
            +linkGoogle(googleSub: String) void
            +completeSetup(username: String, displayName: String) void
        }

        class PolicyVersion {
            -id: Long
            -version: String
            -content: String
            -releasedAt: Instant
        }

        class PolicyConsent {
            -id: Long
            -user: User
            -policyVersion: PolicyVersion
            -agreedAt: Instant
            +create(user: User, version: PolicyVersion, now: Instant) PolicyConsent
        }

        class LoginSession {
            -id: Long
            -user: User
            -device: String
            -accessExpiresAt: Instant
            -refreshToken: String
            -refreshExpiresAt: Instant
            +create(user: User, device: String, refreshHash: String, now: Instant) LoginSession
        }

        class Profile {
            -id: Long
            -user: User
            -avatar: String
            -bio: String
            -gradeLevel: GradeLevel
            +create(user: User, avatar: String, bio: String, gradeLevel: GradeLevel) Profile
        }

        class Notification {
            -id: Long
            -recipientId: Long
            -eventType: NotificationEventType
            -read: boolean
            -occurredAt: Instant
        }

        class NotificationEmail {
            -id: Long
            -recipientId: Long
            -eventType: EmailEventType
            -status: EmailStatus
            -retryCount: int
        }
    }

    AccountWorkflowController --> AccountWorkflowService : điều phối đăng nhập Google
    MeController --> AccountService : đọc và hoàn tất bước 3
    PolicyController --> PolicyService : đọc chính sách

    AccountWorkflowService <|.. AccountWorkflowServiceImpl
    AuthService <|.. AuthServiceImpl
    PolicyService <|.. PolicyServiceImpl
    SessionService <|.. SessionServiceImpl
    AccountService <|.. AccountServiceImpl
    NotificationService <|.. NotificationServiceImpl
    EmailQueueService <|.. EmailQueueServiceImpl

    AccountWorkflowServiceImpl --> AuthService : xác thực Google và lưu User
    AccountWorkflowServiceImpl --> NotificationService : ghi thông báo và đẩy SSE
    AccountWorkflowServiceImpl --> EmailQueueService : xếp hàng đợi email bảo mật
    AuthServiceImpl --> GoogleIdTokenVerifier : xác minh ID token ngoài TX
    AuthServiceImpl --> PolicyService : đọc và kiểm phiên bản chính sách
    AuthServiceImpl --> SessionService : mở phiên đăng nhập
    AuthServiceImpl --> UserRepository : tìm và lưu User
    AuthServiceImpl --> PolicyConsentRepository : lưu đồng ý chính sách
    PolicyServiceImpl --> PolicyVersionRepository : truy vấn bản hiện hành
    SessionServiceImpl --> LoginSessionRepository : lưu phiên đăng nhập
    AccountServiceImpl --> UserRepository : đọc và cập nhật User
    AccountServiceImpl --> ProfileRepository : lưu hồ sơ
    AccountServiceImpl --> CloudinaryFileStorage : tải ảnh ngoài TX
    NotificationServiceImpl --> NotificationRepository : lưu thông báo
    EmailQueueServiceImpl --> NotificationEmailRepository : lưu hàng đợi email

    UserRepository ..> User : quản lý
    PolicyVersionRepository ..> PolicyVersion : quản lý
    PolicyConsentRepository ..> PolicyConsent : lưu trữ
    LoginSessionRepository ..> LoginSession : lưu trữ
    ProfileRepository ..> Profile : lưu trữ
    NotificationRepository ..> Notification : lưu trữ
    NotificationEmailRepository ..> NotificationEmail : lưu trữ

    User "1" o-- "0..*" LoginSession : R-M01-03
    User "1" o-- "0..*" PolicyConsent : R-M01-04
    PolicyVersion "1" o-- "0..*" PolicyConsent : R-M01-05
    User "1" o-- "1" Profile : R-M01-09 và R-M02-01
```

[![Biểu đồ lớp phía server — M01 đăng ký tài khoản bằng Google](diagrams/M01-google-report-server-classes.svg)](diagrams/M01-google-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** tài khoản Google mới chỉ được tạo ở pha 2 khi có `acceptedPolicyVersionId` khớp phiên bản chính sách hiện hành, không có mật khẩu (`password = null`), bỏ qua `MagicLink` và khởi tạo ở `EMAIL_VERIFIED` với `displayName` điền sẵn từ tên Google; nhánh tự liên kết tài khoản email sẵn có giữ nguyên mật khẩu cũ, nâng `NONE → EMAIL_VERIFIED` nếu cần, và ghi đồng thời `Notification` + `NotificationEmail` (`GOOGLE_LINKED`) trong cùng giao dịch DB rồi mới đẩy SSE sau commit.
- **Đề xuất thiết kế đã ghi nhận:** đặt điểm vào `POST /api/v1/auth/google` duy nhất tại `AccountWorkflowController` (bỏ khỏi `AuthController` theo `ARCH-001` §5.19); bổ sung `REGISTRATION_PAUSED` và `ACCOUNT_DEACTIVATED` vào `UserErrorCode`; mở rộng chữ ký `shared/auth.ts#loginWithGoogle(idToken, acceptedPolicyVersionId?)` và giữ trường `extra` trên lỗi `SIGNUP_CONSENT_REQUIRED`.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DB-M01` cần bổ sung chỉ mục duy nhất chức năng `lower(users.username)` (`downstream-changes.md` §1.3).

### 5.1.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.1.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, nhánh hủy popup Google, hủy hộp thoại đồng ý chính sách, đọc `/policy`, các nhánh lỗi (`400`/`401`/`403`/`409`/`413`/`503`, `REGISTRATION_PAUSED`, `ACCOUNT_DEACTIVATED`, `MAINTENANCE`, làm mới token hết hạn, rollback liên module khi ghi thông báo/hàng đợi email lỗi và dọn ảnh Cloudinary) cùng ma trận kiểm chứng `SC-M01-001` và `SC-M01-007` được đặc tả chi tiết trong [`detail.md`](detail.md#sơ-đồ-tuần-tự) và [M01-00](../M01_common/detail.md#biểu-đồ-client-dùng-chung-giai-đoạn-s2--thiết-lập-tài-khoản-bước-3).

#### Phía client

Trình bày luồng chuẩn đăng ký tài khoản Google mới trên trình duyệt: bấm nút Google trên `RegisterPage` hoặc `LoginPage`, nhận `idToken` từ Google Identity Services, gửi pha 1 nhận yêu cầu đồng ý chính sách, xác nhận trên `GoogleSignupConsentDialog`, gửi pha 2 mở phiên và hoàn tất bước 3 tại `AccountSetupPage` (đã điền sẵn `displayName` từ Google).

```mermaid
sequenceDiagram
    autonumber
    actor G as Guest / Chủ tài khoản
    participant P as RegisterPage / LoginPage
    participant B as GoogleLoginButton
    participant GI as Google Identity (ACT-004)
    participant D as GoogleSignupConsentDialog
    participant S as AccountSetupPage
    participant A as UserApi
    participant H as SharedApi
    participant SV as Server

    G->>B: Bấm nút Google trên /register hoặc /login
    B->>GI: Khởi tạo xác thực Google Identity Services
    GI-->>B: Trả Google idToken đã ký
    B->>P: onIdToken(idToken)
    P->>A: loginWithGoogle(idToken) (pha 1)
    A->>H: apiFetch('/auth/google', POST, { idToken, device })
    H->>SV: POST /api/v1/auth/google
    SV-->>H: SIGNUP_CONSENT_REQUIRED (email, policyVersionId, policyVersion)
    H-->>A: GoogleConsentChallenge
    A-->>P: Trả thông tin yêu cầu đồng ý chính sách
    P->>D: Mở GoogleSignupConsentDialog(email, policyVersionId)

    G->>D: Đánh dấu đồng ý chính sách và bấm Tạo tài khoản
    D->>P: onConfirm(policyVersionId)
    P->>A: loginWithGoogle(idToken, policyVersionId) (pha 2)
    A->>H: apiFetch('/auth/google', POST, { idToken, acceptedPolicyVersionId, device })
    H->>SV: POST /api/v1/auth/google
    SV-->>H: 200 OK AuthSession(accessToken, user, nextStep=SETUP) + Cookie ISHARE_RT
    H-->>A: AuthSession
    A-->>P: onSuccess(AuthSession)
    P->>S: Lưu phiên bộ nhớ, đóng dialog và điều hướng sang /register/setup

    S->>A: getMe()
    A->>H: apiFetch('/me', GET)
    H->>SV: GET /api/v1/me (Bearer accessToken)
    SV-->>H: 200 OK AccountProfile(displayName Google, EMAIL_VERIFIED)
    H-->>A: AccountProfile
    A-->>S: Hiển thị biểu mẫu bước 3 với tên Google đã điền sẵn

    G->>S: Nhập username, giữ hoặc sửa displayName, tùy chọn bio/gradeLevel/avatar và bấm Hoàn tất
    S->>H: checkUpload(avatarFile, ['image']) (nếu có chọn ảnh)
    H-->>S: null (tệp ảnh hợp lệ)
    S->>A: completeSetup(input, avatarFile)
    A->>H: apiFetch('/me/setup', PUT, FormData)
    H->>SV: PUT /api/v1/me/setup (multipart/form-data, Bearer)
    SV-->>H: 200 OK AccountProfile(verificationLevel=SETUP_COMPLETED)
    H-->>A: AccountProfile
    A-->>S: onSuccess(AccountProfile)
    S->>S: Cập nhật hồ sơ phiên và điều hướng sang trang chủ /
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M01 đăng ký tài khoản bằng Google](diagrams/M01-google-report-client-sequence.svg)](diagrams/M01-google-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Bấm nút Google để bắt đầu:** Guest bấm nút Google (`GoogleLoginButton`) trên màn hình `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`).
2. **Khởi tạo xác thực Google Identity Services:** `GoogleLoginButton` mở luồng xác thực với nhà cung cấp Google Identity Services (`ACT-004`).
3. **Nhận `idToken` từ Google:** Sau khi Guest chọn tài khoản Google, Google Identity Services trả chuỗi JWT `idToken` đã ký về `GoogleLoginButton`.
4. **Chuyển `idToken` lên trang chủ quản:** `GoogleLoginButton` gọi callback `onIdToken(idToken)` lên `RegisterPage` hoặc `LoginPage`.
5. **Gửi pha 1 xác thực Google:** Trang gọi `UserApi.loginWithGoogle(idToken)` mà chưa truyền `acceptedPolicyVersionId` nhằm kiểm tra email Google là tài khoản mới hay đã tồn tại.
6. **Ủy thác gửi HTTP pha 1:** `UserApi` gọi `SharedApi.apiFetch('/auth/google', POST, { idToken, device })`.
7. **Phát yêu cầu pha 1 sang máy chủ:** `SharedApi` gửi `POST /api/v1/auth/google` tới `Server`.
8. **Nhận yêu cầu đồng ý chính sách từ máy chủ:** Vì email Google chưa có tài khoản iShare, `Server` phản hồi tín hiệu hai pha `SIGNUP_CONSENT_REQUIRED` mang `{ email, policyVersionId, policyVersion }` (trên dây HTTP là mã `409 Conflict` chuẩn theo `ARCH-001` §5.8, chưa ghi DB).
9. **Giải mã đối tượng `GoogleConsentChallenge`:** `SharedApi` chuyển dữ liệu thách thức đồng ý về `UserApi`.
10. **Trả thông tin đồng ý về trang:** `UserApi` trả `GoogleConsentChallenge` lên `RegisterPage` / `LoginPage` để lưu `pendingConsent`.
11. **Mở hộp thoại đồng ý chính sách:** Trang mở `GoogleSignupConsentDialog` hiển thị email Google, phiên bản chính sách và ô checkbox đồng ý mặc định chưa đánh dấu.
12. **Đồng ý chính sách và xác nhận tạo tài khoản:** Guest đánh dấu checkbox đồng ý Privacy Policy/ToS rồi bấm **Tạo tài khoản** trên `GoogleSignupConsentDialog`.
13. **Gửi mã phiên bản đã đồng ý về trang:** `GoogleSignupConsentDialog` gọi `onConfirm(policyVersionId)` lên `RegisterPage` / `LoginPage`.
14. **Gửi pha 2 xác thực kèm xác nhận chính sách:** Trang gọi `UserApi.loginWithGoogle(idToken, policyVersionId)` với `idToken` đã giữ từ pha 1 và `policyVersionId` vừa xác nhận.
15. **Ủy thác gửi HTTP pha 2:** `UserApi` gọi `SharedApi.apiFetch('/auth/google', POST, { idToken, acceptedPolicyVersionId, device })`.
16. **Phát yêu cầu pha 2 sang máy chủ:** `SharedApi` gửi `POST /api/v1/auth/google` tới `Server`.
17. **Nhận phiên đăng nhập sau khi tạo tài khoản Google:** `Server` tạo tài khoản Google (`EMAIL_VERIFIED`, không mật khẩu, điền sẵn tên Google), lưu `PolicyConsent`, mở phiên và trả `200 OK AuthSession(accessToken, user, nextStep = "SETUP")` cùng cookie HttpOnly `ISHARE_RT`.
18. **Giải mã `AuthSession`:** `SharedApi` trả đối tượng `AuthSession` về `UserApi`.
19. **Báo tạo tài khoản thành công về trang:** `UserApi` gọi `onSuccess(AuthSession)` trên `RegisterPage` / `LoginPage`.
20. **Lưu phiên và chuyển sang bước 3:** Trang lưu `accessToken` vào bộ nhớ tab (chuyển sang ngữ cảnh `ACT-002`), đóng `GoogleSignupConsentDialog`, xóa `pendingConsent` và điều hướng sang `AccountSetupPage` (`/register/setup`).
21. **Đọc tiến độ và tên gợi ý bước 3:** `AccountSetupPage` gọi `UserApi.getMe()` khi mount để lấy `verificationLevel` và `displayName` điền sẵn từ tên Google (`FR-M01-04.02`).
22. **Ủy thác `GET /me`:** `UserApi` gọi `SharedApi.apiFetch('/me', GET)`.
23. **Gửi yêu cầu đọc hồ sơ kèm Bearer token:** `SharedApi` gửi `GET /api/v1/me` kèm header `Authorization: Bearer <accessToken>` tới `Server`.
24. **Nhận `AccountProfile`:** `Server` trả `200 OK AccountProfile` với `displayName` từ Google và `verificationLevel = "EMAIL_VERIFIED"`.
25. **Giải mã `AccountProfile`:** `SharedApi` trả `AccountProfile` về `UserApi`.
26. **Hiển thị biểu mẫu bước 3:** `UserApi` trả dữ liệu cho `AccountSetupPage` để hiển thị biểu mẫu `SCR-M01-03` đã nạp sẵn tên Google (cho phép giữ nguyên hoặc chỉnh sửa).
27. **Nhập thông tin hồ sơ và bấm Hoàn tất:** Chủ tài khoản nhập `username` bắt buộc, giữ/sửa `displayName`, nhập tùy chọn `bio`/`gradeLevel`/`avatar` và bấm **Hoàn tất**.
28. **Kiểm nhanh ảnh đại diện ở client:** Nếu người dùng đính kèm ảnh đại diện, `AccountSetupPage` gọi `SharedApi.checkUpload(avatarFile, ['image'])` kiểm định dạng JPEG/PNG/WebP và dung lượng `≤ 5 MB` (bỏ qua nếu không chọn ảnh).
29. **Xác nhận tệp ảnh hợp lệ:** `SharedApi` trả `null` xác nhận tệp ảnh đạt yêu cầu.
30. **Gọi hàm hoàn tất thiết lập bước 3:** `AccountSetupPage` gọi `UserApi.completeSetup(input, avatarFile)` để đóng gói `FormData` gồm phần JSON `data` và phần tệp tùy chọn `avatar`.
31. **Ủy thác gửi `multipart/form-data`:** `UserApi` gọi `SharedApi.apiFetch('/me/setup', PUT, FormData)`.
32. **Gửi lệnh hoàn tất bước 3 lên máy chủ:** `SharedApi` gắn Bearer token và gửi `PUT /api/v1/me/setup` tới `Server`.
33. **Nhận kết quả hoàn tất bước 3:** `Server` cập nhật `User` lên `SETUP_COMPLETED`, lưu `Profile` và trả `200 OK AccountProfile(verificationLevel = "SETUP_COMPLETED")`.
34. **Giải mã hồ sơ đã hoàn tất:** `SharedApi` trả `AccountProfile` về `UserApi`.
35. **Báo hoàn tất về trang bước 3:** `UserApi` gọi `onSuccess(AccountProfile)` của `AccountSetupPage`.
36. **Cập nhật phiên và vào trang chủ:** `AccountSetupPage` cập nhật thông tin người dùng trong phiên hiện hành, xóa `nextStep` và điều hướng về trang chủ `/` (`SCR-M14-01`).

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Đăng ký tài khoản Google mới hai pha (`POST /api/v1/auth/google`)

Trình bày luồng chuẩn hai pha tạo tài khoản Google mới tại `AccountWorkflowController` → `AccountWorkflowServiceImpl` → `AuthServiceImpl`: pha 1 xác minh `idToken` ngoài giao dịch DB và trả yêu cầu đồng ý `SIGNUP_CONSENT_REQUIRED`; pha 2 xác minh lại `idToken`, lưu nguyên tử `User` (`EMAIL_VERIFIED`, `password = null`), `PolicyConsent` và `LoginSession` trong một `TransactionTemplate` rồi trả `200 OK AuthResponse` + cookie `ISHARE_RT`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant WC as AccountWorkflowController
    participant WS as AccountWorkflowServiceImpl
    participant AS as AuthServiceImpl
    participant GV as GoogleIdTokenVerifier
    participant UR as UserRepository
    participant PS as PolicyServiceImpl
    participant CR as PolicyConsentRepository
    participant SS as SessionServiceImpl

    Note over HTTP,SS: Pha 1 - Chưa có acceptedPolicyVersionId (yêu cầu đồng ý chính sách)
    HTTP->>WC: POST /api/v1/auth/google { idToken, device }
    WC->>WS: loginWithGoogle(GoogleAuthCommand)
    WS->>AS: verifyGoogleIdentity(idToken)
    AS->>GV: verify(idToken)
    GV-->>AS: GoogleIdentity(sub, email, googleName)
    AS-->>WS: GoogleIdentity
    Note over WS: Mở giao dịch DB qua TransactionTemplate
    WS->>AS: authenticateGoogleInTx(identity, null, device)
    AS->>UR: findByGoogleLink(sub) và findByEmailIgnoreCase(email)
    UR-->>AS: Trống (email Google mới)
    AS->>PS: current()
    PS-->>AS: PolicyVersion(id, version)
    AS-->>WS: Yêu cầu đồng ý chính sách (SIGNUP_CONSENT_REQUIRED)
    WS-->>WC: Chuyển yêu cầu đồng ý chính sách
    WC-->>HTTP: SIGNUP_CONSENT_REQUIRED (email, policyVersionId, policyVersion)

    Note over HTTP,SS: Pha 2 - Đã có acceptedPolicyVersionId (tạo tài khoản Google và mở phiên)
    HTTP->>WC: POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }
    WC->>WS: loginWithGoogle(GoogleAuthCommand)
    WS->>AS: verifyGoogleIdentity(idToken)
    AS->>GV: verify(idToken)
    GV-->>AS: GoogleIdentity(sub, email, googleName)
    AS-->>WS: GoogleIdentity
    Note over WS: Mở giao dịch DB qua TransactionTemplate
    WS->>AS: authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)
    AS->>UR: findByGoogleLink(sub) và findByEmailIgnoreCase(email)
    UR-->>AS: Trống (email Google mới)
    AS->>PS: requireCurrentVersion(acceptedPolicyVersionId)
    PS-->>AS: PolicyVersion hợp lệ
    AS->>UR: save(User.createGoogleUser(email, sub, googleName, now))
    UR-->>AS: User (ACTIVE, USER, EMAIL_VERIFIED, password=null)
    AS->>CR: save(PolicyConsent.create(user, policyVersion, now))
    CR-->>AS: PolicyConsent
    AS->>SS: open(user, device)
    SS-->>AS: IssuedSession (JWT 1h + rawRefreshToken 30d)
    AS-->>WS: GoogleAuthOutcome(authSession, newlyLinked=false)
    Note over WS: Commit nguyên tử users, policy_consents và login_sessions
    WS-->>WC: AuthSessionResult
    WC-->>HTTP: 200 OK AuthResponse (nextStep=SETUP) + Set-Cookie ISHARE_RT
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — Đăng ký tài khoản Google mới hai pha](diagrams/M01-google-report-server-signup-sequence.svg)](diagrams/M01-google-report-server-signup-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu pha 1:** `Client` gửi `POST /api/v1/auth/google { idToken, device }` (chưa truyền `acceptedPolicyVersionId`) tới `AccountWorkflowController`.
2. **Ủy thác điều phối pha 1:** Controller dựng `GoogleAuthCommand` và gọi `AccountWorkflowServiceImpl.loginWithGoogle(cmd)`.
3. **Xác thực Google ID token ngoài giao dịch DB:** `AccountWorkflowServiceImpl` gọi `AuthServiceImpl.verifyGoogleIdentity(idToken)` trước khi mở transaction để tránh giữ kết nối DB lúc kiểm JWKS.
4. **Kiểm tra chữ ký và claims của Google ID token:** `AuthServiceImpl` gọi `GoogleIdTokenVerifier.verify(idToken)` xác minh chữ ký RS256, `aud`, `exp` và `email_verified = true`.
5. **Nhận `GoogleIdentity` hợp lệ:** `GoogleIdTokenVerifier` trả `GoogleIdentity(sub, email, googleName)` về `AuthServiceImpl`.
6. **Trả `GoogleIdentity` về tầng workflow:** `AuthServiceImpl` trả `GoogleIdentity` cho `AccountWorkflowServiceImpl`.
7. **Mở giao dịch DB kiểm tra tài khoản pha 1:** `AccountWorkflowServiceImpl` mở `TransactionTemplate` và gọi `AuthServiceImpl.authenticateGoogleInTx(identity, null, device)`.
8. **Tra cứu tài khoản theo `sub` và `email`:** `AuthServiceImpl` tìm trong `UserRepository` theo `findByGoogleLink(sub)` rồi `findByEmailIgnoreCase(email)`.
9. **Xác nhận email Google chưa có tài khoản:** `UserRepository` trả rỗng cho cả hai truy vấn.
10. **Đọc phiên bản chính sách hiện hành:** Vì `acceptedPolicyVersionId == null`, `AuthServiceImpl` gọi `PolicyServiceImpl.current()` để lấy mã và số phiên bản chính sách cần trình bày cho người dùng.
11. **Nhận `PolicyVersion` hiện hành:** `PolicyServiceImpl` trả `PolicyVersion(id, version)`.
12. **Trả tín hiệu yêu cầu đồng ý chính sách:** `AuthServiceImpl` phát tín hiệu `SIGNUP_CONSENT_REQUIRED` mang `email`, `policyVersionId`, `policyVersion` ra tầng workflow (không ghi bất kỳ dữ liệu nào vào DB).
13. **Chuyển yêu cầu đồng ý về controller:** `AccountWorkflowServiceImpl` chuyển tín hiệu đồng ý về `AccountWorkflowController`.
14. **Phản hồi pha 1 về trình duyệt:** `AccountWorkflowController` phản hồi `SIGNUP_CONSENT_REQUIRED (email, policyVersionId, policyVersion)` về `Client` (dưới dạng `409 Conflict` theo quy ước `ARCH-001` §5.8) để mở `GoogleSignupConsentDialog`.
15. **Tiếp nhận yêu cầu pha 2 kèm xác nhận chính sách:** Sau khi người dùng đồng ý, `Client` gửi `POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }` tới `AccountWorkflowController`.
16. **Ủy thác điều phối pha 2:** Controller dựng `GoogleAuthCommand` và gọi `AccountWorkflowServiceImpl.loginWithGoogle(cmd)`.
17. **Xác thực lại Google ID token ngoài TX DB:** `AccountWorkflowServiceImpl` gọi `AuthServiceImpl.verifyGoogleIdentity(idToken)` vì mỗi request HTTP là độc lập (stateless).
18. **Xác minh `idToken` lần 2:** `AuthServiceImpl` gọi `GoogleIdTokenVerifier.verify(idToken)`.
19. **Nhận `GoogleIdentity`:** `GoogleIdTokenVerifier` trả `GoogleIdentity(sub, email, googleName)`.
20. **Trả `GoogleIdentity` về workflow:** `AuthServiceImpl` trả `GoogleIdentity` cho `AccountWorkflowServiceImpl`.
21. **Mở giao dịch DB tạo tài khoản pha 2:** `AccountWorkflowServiceImpl` mở một `TransactionTemplate` duy nhất và gọi `AuthServiceImpl.authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)`.
22. **Kiểm tra lại sự tồn tại của tài khoản trong TX:** `AuthServiceImpl` kiểm tra `UserRepository.findByGoogleLink(sub)` và `findByEmailIgnoreCase(email)`.
23. **Xác nhận email vẫn là tài khoản mới:** `UserRepository` trả rỗng.
24. **Xác minh phiên bản chính sách được đồng ý:** `AuthServiceImpl` gọi `PolicyServiceImpl.requireCurrentVersion(acceptedPolicyVersionId)` đảm bảo phiên bản người dùng vừa đồng ý khớp đúng bản hiện hành.
25. **Nhận `PolicyVersion` hợp lệ:** `PolicyServiceImpl` trả thực thể `PolicyVersion`.
26. **Tạo và lưu tài khoản Google mới:** `AuthServiceImpl` gọi `UserRepository.save(User.createGoogleUser(email, sub, googleName, now))` để tạo tài khoản không mật khẩu, điền sẵn `displayName` từ tên Google và đặt ngay mức `EMAIL_VERIFIED`.
27. **Nhận thực thể `User` đã lưu:** `UserRepository` trả `User` (`ACTIVE`, `USER`, `EMAIL_VERIFIED`, `password = null`).
28. **Lưu bằng chứng đồng ý chính sách:** Trong cùng giao dịch, `AuthServiceImpl` gọi `PolicyConsentRepository.save(PolicyConsent.create(user, policyVersion, now))`.
29. **Xác nhận lưu `PolicyConsent`:** `PolicyConsentRepository` trả `PolicyConsent`.
30. **Mở phiên đăng nhập trong cùng giao dịch:** `AuthServiceImpl` gọi `SessionServiceImpl.open(user, device)` để tạo `LoginSession` (refresh token 30 ngày) và phát JWT 1 giờ.
31. **Nhận cặp token phiên mới:** `SessionServiceImpl` trả `IssuedSession`.
32. **Trả `GoogleAuthOutcome` về tầng workflow:** `AuthServiceImpl` trả `GoogleAuthOutcome(authSession, newlyLinked = false)` về `AccountWorkflowServiceImpl`; kết thúc `TransactionTemplate` và commit nguyên tử 3 bảng `users`, `policy_consents`, `login_sessions`.
33. **Trả kết quả phiên về controller:** `AccountWorkflowServiceImpl` trả `AuthSessionResult` cho `AccountWorkflowController`.
34. **Gắn cookie refresh và trả `200 OK`:** `AccountWorkflowController` đặt header `Set-Cookie: ISHARE_RT` (HttpOnly, Secure, SameSite=Strict) và trả `200 OK AuthResponse (nextStep = "SETUP")` về `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Nhánh tự liên kết tài khoản email sẵn có (`POST /api/v1/auth/google`)

Trình bày luồng chuẩn khi email Google trùng một tài khoản email đã tồn tại chưa gắn `googleLink` (`DEC-010`, `FR-M01-04.04/.05/.09`): `AccountWorkflowServiceImpl` điều phối trong **cùng một `TransactionTemplate`** việc gắn `googleLink` (và nâng `NONE → EMAIL_VERIFIED` nếu cần), mở `LoginSession`, lưu thông báo in-app `Notification` và xếp hàng đợi `NotificationEmail` (`GOOGLE_LINKED`), sau đó đẩy SSE sau commit.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant WC as AccountWorkflowController
    participant WS as AccountWorkflowServiceImpl
    participant AS as AuthServiceImpl
    participant GV as GoogleIdTokenVerifier
    participant UR as UserRepository
    participant U as User
    participant SS as SessionServiceImpl
    participant NS as NotificationServiceImpl
    participant EQ as EmailQueueServiceImpl

    HTTP->>WC: POST /api/v1/auth/google { idToken, device }
    WC->>WS: loginWithGoogle(GoogleAuthCommand)
    WS->>AS: verifyGoogleIdentity(idToken)
    AS->>GV: verify(idToken)
    GV-->>AS: GoogleIdentity(sub, email, googleName)
    AS-->>WS: GoogleIdentity
    Note over WS: Mở 1 giao dịch DB duy nhất qua TransactionTemplate
    WS->>AS: authenticateGoogleInTx(identity, null, device)
    AS->>UR: findByGoogleLink(sub)
    UR-->>AS: Trống (chưa từng liên kết sub này)
    AS->>UR: findByEmailIgnoreCase(email)
    UR-->>AS: User managed (tài khoản email sẵn có, googleLink=null)
    AS->>U: linkGoogle(sub)
    U-->>AS: Gắn googleLink=sub và nâng NONE -> EMAIL_VERIFIED nếu cần
    AS->>SS: open(user, device)
    SS-->>AS: IssuedSession (JWT 1h + rawRefreshToken 30d)
    AS-->>WS: GoogleAuthOutcome(authSession, newlyLinked=true, userId)
    WS->>NS: notify(userId, GOOGLE_LINKED, emptyRefs)
    NS-->>WS: SavedNotification
    WS->>EQ: enqueue(userId, GOOGLE_LINKED, null)
    EQ-->>WS: Đã xếp NotificationEmail vào hàng đợi M07
    Note over WS: Commit nguyên tử users, login_sessions, notifications và notification_emails
    WS->>NS: pushAfterCommit(savedNotification)
    NS-->>WS: Đẩy SSE notification.created và notification.unread-count
    WS-->>WC: AuthSessionResult
    WC-->>HTTP: 200 OK AuthResponse (nextStep=SETUP hoặc null) + Set-Cookie ISHARE_RT
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — Nhánh tự liên kết tài khoản email sẵn có](diagrams/M01-google-report-server-autolink-sequence.svg)](diagrams/M01-google-report-server-autolink-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu xác thực Google:** `Client` gửi `POST /api/v1/auth/google { idToken, device }` tới `AccountWorkflowController`.
2. **Ủy thác điều phối liên module:** Controller dựng `GoogleAuthCommand` và gọi `AccountWorkflowServiceImpl.loginWithGoogle(cmd)`.
3. **Xác thực Google ID token ngoài TX DB:** `AccountWorkflowServiceImpl` gọi `AuthServiceImpl.verifyGoogleIdentity(idToken)` trước khi mở giao dịch DB.
4. **Kiểm chữ ký và claims của Google ID token:** `AuthServiceImpl` gọi `GoogleIdTokenVerifier.verify(idToken)`.
5. **Nhận `GoogleIdentity`:** `GoogleIdTokenVerifier` trả `GoogleIdentity(sub, email, googleName)` về `AuthServiceImpl`.
6. **Trả `GoogleIdentity` về tầng workflow:** `AuthServiceImpl` trả `GoogleIdentity` cho `AccountWorkflowServiceImpl`.
7. **Mở một giao dịch DB duy nhất:** `AccountWorkflowServiceImpl` mở `TransactionTemplate` và gọi `AuthServiceImpl.authenticateGoogleInTx(identity, null, device)`.
8. **Tìm theo `googleLink` (`sub`):** `AuthServiceImpl` gọi `UserRepository.findByGoogleLink(sub)` trước tiên.
9. **Xác nhận `sub` chưa từng gắn tài khoản nào:** `UserRepository` trả rỗng.
10. **Tra cứu tài khoản email sẵn có theo địa chỉ email:** `AuthServiceImpl` gọi `UserRepository.findByEmailIgnoreCase(email)`.
11. **Nhận thực thể `User` managed đã tồn tại:** `UserRepository` trả về `User` thuộc tài khoản email sẵn có (`googleLink = null`, giữ nguyên mật khẩu cũ).
12. **Thực thi hàm miền tự liên kết Google:** `AuthServiceImpl` gọi `User.linkGoogle(sub)` mà không yêu cầu mở hộp thoại đồng ý (tài khoản đã đồng ý chính sách lúc tạo và chính sách sản phẩm `DEC-010` cho phép tự liên kết theo email đã xác minh từ Google).
13. **Cập nhật trạng thái trên `User` managed:** `User` gán `googleLink = sub`, giữ nguyên `password`, và nếu `verificationLevel == NONE` thì nâng lên `EMAIL_VERIFIED` (`FR-M01-04.09`).
14. **Mở phiên đăng nhập trong cùng giao dịch:** `AuthServiceImpl` gọi `SessionServiceImpl.open(user, device)` để lưu `LoginSession` và phát JWT 1 giờ + refresh token 30 ngày.
15. **Nhận `IssuedSession`:** `SessionServiceImpl` trả `IssuedSession` về `AuthServiceImpl`.
16. **Báo kết quả tự liên kết về tầng workflow:** `AuthServiceImpl` trả `GoogleAuthOutcome(authSession, newlyLinked = true, userId)` về `AccountWorkflowServiceImpl`.
17. **Ghi thông báo bảo mật trong ứng dụng (cùng TX):** Vì `newlyLinked == true`, `AccountWorkflowServiceImpl` gọi `NotificationServiceImpl.notify(userId, GOOGLE_LINKED, emptyRefs)` để chèn bản ghi `Notification` vào bảng `notifications` trong cùng `TransactionTemplate`.
18. **Nhận `SavedNotification`:** `NotificationServiceImpl` trả `SavedNotification` giữ thông tin cần đẩy SSE sau commit.
19. **Xếp hàng đợi email bảo mật (cùng TX):** Trong cùng `TransactionTemplate`, `AccountWorkflowServiceImpl` gọi `EmailQueueServiceImpl.enqueue(userId, GOOGLE_LINKED, null)` để lưu bản ghi `NotificationEmail` cho `EmailQueueJob` (M07) gửi thư thông báo.
20. **Xác nhận xếp hàng đợi email thành công:** `EmailQueueServiceImpl` hoàn tất lưu `NotificationEmail`; thoát `TransactionTemplate`, Hibernate dirty-checking flush `UPDATE users` đồng thời commit nguyên tử `login_sessions`, `notifications` và `notification_emails`.
21. **Đẩy SSE sau commit:** Khi giao dịch DB đã commit chắc chắn (`ARCH-001` §5.5), `AccountWorkflowServiceImpl` gọi `NotificationServiceImpl.pushAfterCommit(savedNotification)`.
22. **Hoàn tất phát sự kiện SSE:** `NotificationServiceImpl` đẩy sự kiện `notification.created` và `notification.unread-count` tới kết nối SSE của người dùng (best-effort, `DEC-069`).
23. **Trả kết quả phiên về controller:** `AccountWorkflowServiceImpl` trả `AuthSessionResult` cho `AccountWorkflowController`.
24. **Đặt cookie refresh và phản hồi `200 OK`:** `AccountWorkflowController` gắn header `Set-Cookie: ISHARE_RT` và trả `200 OK AuthResponse` (`nextStep = "SETUP"` nếu tài khoản vừa nâng từ `NONE`, hoặc `null` nếu đã `SETUP_COMPLETED`) về `Client`.

<!-- sequence-steps:authored:end -->

##### 3. Bước 3 — Thiết lập hồ sơ tài khoản (`PUT /api/v1/me/setup`)

Trình bày luồng chuẩn hoàn tất bước 3 sau pha 2 tạo tài khoản Google hoặc sau nhánh tự liên kết nâng `NONE → EMAIL_VERIFIED` (giả định request đã qua cổng bảo mật với phiên hợp lệ): kiểm tra dữ liệu và `username` ngoài TX, tải ảnh đại diện tùy chọn lên `CloudinaryFileStorage`, cập nhật `User` lên `SETUP_COMPLETED` và lưu `Profile` trong cùng giao dịch DB.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as MeController
    participant S as AccountServiceImpl
    participant UR as UserRepository
    participant FS as CloudinaryFileStorage
    participant U as User
    participant PR as ProfileRepository

    HTTP->>C: PUT /api/v1/me/setup (multipart data + avatar tùy chọn)
    C->>S: completeSetup(userId, SetupCommand, avatar)
    Note over S: Kiểm định dạng username, displayName, bio grapheme, gradeLevel ngoài TX DB
    S->>UR: existsByUsernameLower(username.toLowerCase())
    UR-->>S: false
    S->>FS: store(avatar, UploadPolicy.AVATAR, 'avatars') (nếu có tệp ảnh)
    FS-->>S: StoredFile(url, publicId)
    Note over S: Mở giao dịch DB qua TransactionTemplate
    S->>UR: findById(userId)
    UR-->>S: User (managed entity, ACTIVE và EMAIL_VERIFIED)
    S->>U: completeSetup(username, trimmedDisplayName)
    U-->>S: Đặt username, displayName và verificationLevel = SETUP_COMPLETED
    S->>PR: save(Profile.create(user, avatarUrl, normalizedBio, gradeLevel))
    PR-->>S: Profile đã lưu
    Note over S,U: Commit TX (Hibernate dirty-checking flush User + INSERT Profile)
    S-->>C: SetupResult
    C-->>HTTP: 200 OK SetupResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — Bước 3 thiết lập hồ sơ tài khoản Google](diagrams/M01-google-report-server-setup-sequence.svg)](diagrams/M01-google-report-server-setup-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh hoàn tất bước 3:** `Client` gửi `PUT /api/v1/me/setup` dạng `multipart/form-data` (phần JSON `data` gồm `username`, `displayName` giữ/sửa từ tên Google, tùy chọn `bio`, `gradeLevel` và phần tệp tùy chọn `avatar`) kèm Bearer JWT tới `MeController`.
2. **Ủy thác tầng dịch vụ:** `MeController` trích `userId` từ phiên hiện tại, tạo `SetupCommand` và gọi `AccountServiceImpl.completeSetup(userId, SetupCommand, avatar)`.
3. **Kiểm tra dữ liệu và kiểm trùng `username` ngoài giao dịch DB:** `AccountServiceImpl` xác thực định dạng các trường (`username` 3–20 `[A-Za-z0-9_]`, `displayName` trim 1–50 theo `BR-M01-06`, `bio` trim ≤ 155 grapheme, `gradeLevel`) và gọi `UserRepository.existsByUsernameLower(username.toLowerCase())`.
4. **Xác nhận `username` khả dụng:** `UserRepository` trả `false`.
5. **Tải ảnh đại diện tùy chọn lên Cloudinary ngoài TX DB:** Nếu có tệp `avatar`, `AccountServiceImpl` gọi `CloudinaryFileStorage.store(avatar, UploadPolicy.AVATAR, 'avatars')` ngoài giao dịch DB để không giữ kết nối PostgreSQL khi tải ảnh (bỏ qua bước 5–6 với `avatarUrl = null` nếu người dùng không chọn ảnh).
6. **Nhận `StoredFile`:** `CloudinaryFileStorage` trả `StoredFile(url, publicId)` chứa đường dẫn ảnh gốc lưu trữ trên Cloudinary.
7. **Mở giao dịch DB và tải thực thể `User`:** `AccountServiceImpl` mở `TransactionTemplate` và gọi `UserRepository.findById(userId)`.
8. **Nhận thực thể `User` managed:** `UserRepository` trả về `User` đang ở trạng thái `ACTIVE` và `EMAIL_VERIFIED` (được Hibernate ORM hydrate ngầm).
9. **Thực thi hàm miền hoàn tất bước 3:** `AccountServiceImpl` gọi `User.completeSetup(username, trimmedDisplayName)` để thực thể `User` áp dụng bất biến chuyển mức.
10. **Cập nhật thuộc tính trên `User` managed:** `User` gán `username` (giữ nguyên chữ hoa/thường), `displayName` đã trim và nâng `verificationLevel = SETUP_COMPLETED`.
11. **Tạo và lưu thực thể `Profile`:** Trong cùng giao dịch, `AccountServiceImpl` khởi tạo `Profile.create(user, avatarUrl, normalizedBio, gradeLevel)` và gọi `ProfileRepository.save(...)`.
12. **Xác nhận persist `Profile`:** `ProfileRepository` trả về `Profile` đã ghi trong persistence context.
13. **Commit giao dịch nguyên tử và trả `SetupResult`:** Khi thoát `TransactionTemplate`, Hibernate dirty-checking flush `UPDATE users` đồng thời với `INSERT profiles`; `AccountServiceImpl` đóng gói `SetupResult` (tách rời JPA entity) trả về `MeController`.
14. **Phản hồi `200 OK SetupResponse`:** `MeController` ánh xạ `SetupResult` sang `SetupResponse` và trả `200 OK` về `Client` để cập nhật phiên và chuyển vào trang chủ `/`.

<!-- sequence-steps:authored:end -->
