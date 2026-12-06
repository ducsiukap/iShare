<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự cho biến thể M01 — Đăng ký tài khoản bằng email; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.1. M01 — Đăng ký tài khoản bằng email

- **Tác nhân:** `ACT-001` (Guest) thực hiện bước 1–2; ngay sau khi xác minh email thành công và mở phiên, ngữ cảnh chuyển sang `ACT-002` (Chủ tài khoản đã đăng nhập) để hoàn tất bước 3; dịch vụ SMTP bên ngoài (`ACT-005`) gửi email chứa magic link xác minh.
- **Kích hoạt và phạm vi:** Guest truy cập `/register` (`SCR-M01-01`), nhập email, mật khẩu (8–64 ký tự, giữ nguyên khoảng trắng) và đồng ý Privacy Policy/ToS; mở magic link hạn 1 giờ gửi qua email tại `/verify-email?token=` (`SCR-M01-02`, hỗ trợ gửi lại sau 60 giây); rồi hoàn tất hồ sơ (`username`, `displayName` bắt buộc; `bio`, `gradeLevel`, `avatar` tùy chọn) tại `/register/setup` (`SCR-M01-03`).
- **Kết quả nghiệp vụ:** Tài khoản đạt trạng thái `ACTIVE`, vai trò `USER`, mức xác minh `SETUP_COMPLETED`, mật khẩu băm được lưu, có bản ghi `PolicyConsent` theo phiên bản chính sách hiện hành, `MagicLink` đánh dấu đã dùng, `LoginSession` hoạt động và hồ sơ `Profile` được khởi tạo.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M01 v1.10](../../../../../../../docs/specs/fr/FR-M01.md) và [FR-M02 v1.6](../../../../../../../docs/specs/fr/FR-M02.md), đặc tả use case [US-M01 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M01.md), kịch bản [SC-M01 (Đang soạn)](../../../../../../../docs/specs/scenarios/M01/SC-M01.md), [Chi tiết dùng chung M01-00](../M01_common/detail.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.1.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token/cookie, bộ lọc bảo mật, công tắc tính năng, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho biến thể đăng ký bằng email được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `RegisterPage` (`/register`, `SCR-M01-01`): tiếp nhận email, mật khẩu (giữ nguyên khoảng trắng), ô đồng ý chính sách và liên kết mở `PolicyPage`; gửi lệnh tạo tài khoản rồi lưu `pendingEmail` chuyển sang bước 2.
  - `VerifyEmailPage` (`/register/verify`, `/verify-email`, `SCR-M01-02`): hiển thị màn hình chờ xác minh kèm đếm lùi gửi lại 60 giây (`handleResend`), tự động gọi `runAutoVerify(token)` khi mở magic link từ hộp thư và chuyển sang bước 3 sau khi mở phiên.
  - `AccountSetupPage` (`/register/setup`, `SCR-M01-03`): nạp tiến độ tài khoản, tiếp nhận `username`, `displayName` và các trường tùy chọn (`bio`, `gradeLevel`, `avatarFile`), gửi `multipart/form-data` hoàn tất bước 3 và điều hướng về trang chủ `/`.
  - `PolicyPage` (`/policy`, `SCR-M01-09`): hiển thị toàn văn phiên bản Privacy Policy/ToS hiện hành (chỉ đọc, không tự ghi đồng ý).
- **Tầng gọi API (`API`):**
  - `UserApi`: cung cấp các hàm nghiệp vụ `getCurrentPolicy()`, `register(input)`, `resendVerification(email)`, `verifyEmail(token, device)`, `getMe()` và `completeSetup(input, avatar)`.
  - `SharedApi`: lớp gửi HTTP và kiểm tra tệp tải lên dùng chung (`apiFetch`, `checkUpload`) chịu trách nhiệm gọi backend, gắn Bearer token và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `PolicyVersion`: mô hình phiên bản chính sách hiện hành (`id`, `version`, `content`, `releasedAt`).
  - `RegisterResult`: kết quả bước 1 gồm email chờ xác minh và thời gian đếm lùi gửi lại (`email`, `verificationSentAt`, `resendCooldownSeconds`).
  - `AuthSession`: gói phiên sau xác minh email (`accessToken`, `expiresAt`, `user`, `nextStep`).
  - `AccountProfile`: mô hình hồ sơ tài khoản ở bước 3 (`id`, `email`, `username`, `displayName`, `avatarUrl`, `bio`, `gradeLevel`, `verificationLevel`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class RegisterPage {
            +email: string
            +password: string
            +consentAccepted: boolean
            -policyVersionId: number | null
            +handleEmailSubmit() void
            +openPolicy() void
        }

        class VerifyEmailPage {
            +pendingEmail: string | null
            +cooldownSeconds: number
            -token: string | null
            +runAutoVerify(token: string) void
            +handleResend() void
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
            +getCurrentPolicy() Promise~PolicyVersion~
            +register(input: RegisterInput) Promise~RegisterResult~
            +resendVerification(email: string) Promise~ResendResult~
            +verifyEmail(token: string, device: string) Promise~AuthSession~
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
        class PolicyVersion {
            +id: number
            +version: string
            +content: string
            +releasedAt: string
        }

        class RegisterResult {
            +email: string
            +verificationSentAt: string
            +resendCooldownSeconds: number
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
    }

    RegisterPage ..> PolicyPage : mở đọc chính sách
    RegisterPage ..> VerifyEmailPage : chuyển sau tạo tài khoản
    VerifyEmailPage ..> AccountSetupPage : chuyển sau xác minh email
    RegisterPage ..> UserApi : đọc chính sách và đăng ký
    VerifyEmailPage ..> UserApi : gửi lại và xác minh email
    AccountSetupPage ..> UserApi : đọc hồ sơ và hoàn tất bước 3
    AccountSetupPage ..> SharedApi : kiểm tệp ảnh bằng checkUpload
    PolicyPage ..> UserApi : tải phiên bản chính sách
    UserApi ..> SharedApi : gửi HTTP qua apiFetch
    UserApi ..> PolicyVersion : trả chính sách hiện hành
    UserApi ..> RegisterResult : trả kết quả bước 1
    UserApi ..> AuthSession : trả phiên đăng nhập
    UserApi ..> AccountProfile : trả hồ sơ tài khoản
    AuthSession *-- AccountProfile : chứa thông tin người dùng
```

[![Biểu đồ lớp phía client — M01 đăng ký tài khoản bằng email](diagrams/M01-email-report-client-classes.svg)](diagrams/M01-email-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) cho biến thể email nằm gọn trong hai module `common` (tầng 1) và `user` (tầng 2), được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `PolicyController` (`/api/v1/policies/current`): cung cấp endpoint chỉ đọc `current()` trả về phiên bản chính sách hiện hành.
  - `AuthController` (`/api/v1/auth`): tiếp nhận `register(req)`, `resend(req)` và `verifyEmail(req)` (đặt cookie refresh `ISHARE_RT` khi xác minh thành công).
  - `MeController` (`/api/v1/me`, `/api/v1/me/setup`): tiếp nhận `me()` và `completeSetup(data, avatar)` cho bước 3 thiết lập hồ sơ.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `PolicyService` / `PolicyServiceImpl`: đọc và xác minh phiên bản chính sách hiện hành (`current`, `requireCurrentVersion`).
  - `AuthService` / `AuthServiceImpl`: điều phối bước 1 (`register`) — kiểm hợp lệ, băm mật khẩu ngoài giao dịch DB, lưu nguyên tử `User`, `PolicyConsent` và `MagicLink`, sau đó gửi email xác minh sau commit.
  - `EmailVerificationService` / `EmailVerificationServiceImpl`: khởi tạo và xoay vòng `MagicLink` (SHA-256, hạn 1 giờ, giới hạn gửi lại 60 giây), gửi thư trực tiếp qua `SmtpMailGateway` sau commit và xác minh token (`verify`) nâng `NONE → EMAIL_VERIFIED` cùng mở phiên.
  - `SessionService` / `SessionServiceImpl`: tạo `LoginSession` và phát cặp access token (1 giờ) + refresh token (30 ngày).
  - `AccountService` / `AccountServiceImpl`: đọc tiến độ tài khoản (`getCurrentAccount`) và xử lý bước 3 (`completeSetup`) — tải ảnh đại diện ngoài giao dịch DB qua `CloudinaryFileStorage`, cập nhật `User` lên `SETUP_COMPLETED` và tạo `Profile`.
  - `SmtpMailGateway` và `CloudinaryFileStorage`: hai dịch vụ hạ tầng dùng trực tiếp sau commit / ngoài giao dịch DB để gửi magic link tức thời và lưu ảnh đại diện.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `UserRepository`, `PolicyVersionRepository`, `PolicyConsentRepository`, `MagicLinkRepository`, `LoginSessionRepository` và `ProfileRepository`.
- **Tầng thực thể (`Entities`):**
  - `User` (sở hữu các hàm miền `createEmailUser`, `markEmailVerified`, `completeSetup`), `PolicyVersion`, `PolicyConsent`, `MagicLink` (`createVerification`, `markUsed`), `LoginSession` và `Profile`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class PolicyController {
            -policyService: PolicyService
            +current() PolicyVersionResponse
        }

        class AuthController {
            -authService: AuthService
            -emailVerificationService: EmailVerificationService
            +register(req: RegisterRequest) ResponseEntity~RegisterResponse~
            +resend(req: ResendVerificationRequest) ResponseEntity~ResendVerificationResponse~
            +verifyEmail(req: VerifyEmailRequest) ResponseEntity~AuthResponse~
        }

        class MeController {
            -accountService: AccountService
            +me() MeResponse
            +completeSetup(data: SetupRequest, avatar: MultipartFile) SetupResponse
        }
    }

    namespace Service {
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

        class AuthService {
            <<interface>>
            +register(cmd: RegisterCommand) RegisterResult
        }

        class AuthServiceImpl {
            -policyService: PolicyService
            -emailVerificationService: EmailVerificationService
            -userRepository: UserRepository
            -policyConsentRepository: PolicyConsentRepository
            +register(cmd: RegisterCommand) RegisterResult
        }

        class EmailVerificationService {
            <<interface>>
            +createLinkInTx(user: User, now: Instant) String
            +deliverVerificationEmail(email: String, rawToken: String) boolean
            +resend(email: String) ResendResult
            +verify(rawToken: String, device: String) AuthSessionResult
        }

        class EmailVerificationServiceImpl {
            -userRepository: UserRepository
            -magicLinkRepository: MagicLinkRepository
            -sessionService: SessionService
            -mailGateway: SmtpMailGateway
            +createLinkInTx(user: User, now: Instant) String
            +deliverVerificationEmail(email: String, rawToken: String) boolean
            +resend(email: String) ResendResult
            +verify(rawToken: String, device: String) AuthSessionResult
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

        class SmtpMailGateway {
            +send(to: String, subject: String, text: String) void
        }

        class CloudinaryFileStorage {
            +store(file: MultipartFile, policy: UploadPolicy, folder: String) StoredFile
        }
    }

    namespace Repository {
        class PolicyVersionRepository {
            <<interface>>
            +findTopByOrderByReleasedAtDesc() Optional~PolicyVersion~
        }

        class UserRepository {
            <<interface>>
            +existsByEmailIgnoreCase(email: String) boolean
            +findByEmailIgnoreCase(email: String) Optional~User~
            +existsByUsernameLower(usernameLower: String) boolean
            +findById(id: Long) Optional~User~
            +save(user: User) User
        }

        class PolicyConsentRepository {
            <<interface>>
            +save(consent: PolicyConsent) PolicyConsent
        }

        class MagicLinkRepository {
            <<interface>>
            +findByToken(tokenHash: String) Optional~MagicLink~
            +findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId: long, purpose: MagicLinkPurpose) Optional~MagicLink~
            +invalidateUnusedByUserAndPurpose(userId: long, purpose: MagicLinkPurpose) int
            +save(link: MagicLink) MagicLink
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
            -createdAt: Instant
            +createEmailUser(email: String, passwordHash: String, now: Instant) User
            +markEmailVerified() void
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

        class MagicLink {
            -id: Long
            -user: User
            -purpose: MagicLinkPurpose
            -token: String
            -sentAt: Instant
            -isUsed: boolean
            +createVerification(user: User, tokenHash: String, now: Instant) MagicLink
            +markUsed() void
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
    }

    PolicyController --> PolicyService : đọc chính sách
    AuthController --> AuthService : đăng ký email
    AuthController --> EmailVerificationService : gửi lại và xác minh
    MeController --> AccountService : đọc và hoàn tất bước 3

    PolicyService <|.. PolicyServiceImpl
    AuthService <|.. AuthServiceImpl
    EmailVerificationService <|.. EmailVerificationServiceImpl
    SessionService <|.. SessionServiceImpl
    AccountService <|.. AccountServiceImpl

    PolicyServiceImpl --> PolicyVersionRepository : truy vấn bản hiện hành
    AuthServiceImpl --> PolicyService : kiểm phiên bản chính sách
    AuthServiceImpl --> EmailVerificationService : tạo và gửi magic link
    AuthServiceImpl --> UserRepository : lưu User mới
    AuthServiceImpl --> PolicyConsentRepository : lưu đồng ý chính sách
    EmailVerificationServiceImpl --> UserRepository : tìm User theo email
    EmailVerificationServiceImpl --> MagicLinkRepository : quản lý magic link
    EmailVerificationServiceImpl --> SessionService : mở phiên sau xác minh
    EmailVerificationServiceImpl --> SmtpMailGateway : gửi email sau commit
    SessionServiceImpl --> LoginSessionRepository : lưu phiên đăng nhập
    AccountServiceImpl --> UserRepository : đọc và cập nhật User
    AccountServiceImpl --> ProfileRepository : lưu hồ sơ
    AccountServiceImpl --> CloudinaryFileStorage : tải ảnh ngoài TX

    PolicyVersionRepository ..> PolicyVersion : quản lý
    UserRepository ..> User : quản lý
    PolicyConsentRepository ..> PolicyConsent : lưu trữ
    MagicLinkRepository ..> MagicLink : quản lý
    LoginSessionRepository ..> LoginSession : lưu trữ
    ProfileRepository ..> Profile : lưu trữ

    User "1" o-- "0..*" MagicLink : R-M01-01
    User "1" o-- "0..*" LoginSession : R-M01-03
    User "1" o-- "0..*" PolicyConsent : R-M01-04
    PolicyVersion "1" o-- "0..*" PolicyConsent : R-M01-05
    User "1" o-- "1" Profile : R-M01-09 và R-M02-01
```

[![Biểu đồ lớp phía server — M01 đăng ký tài khoản bằng email](diagrams/M01-email-report-server-classes.svg)](diagrams/M01-email-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** mật khẩu giữ nguyên mọi khoảng trắng (`FR-M01-01.11`, 8–64 ký tự); đọc `/policy` không tự ghi `PolicyConsent`; mỗi lần xác minh email chỉ cho phép một lần trên liên kết mới nhất chưa quá 1 giờ và không bao giờ hạ mức xác minh; `username` duy nhất không phân biệt hoa/thường (kể cả tài khoản `DELETED`) nhưng giữ nguyên chữ hoa/thường khi hiển thị; giao dịch DB không bao giờ ôm mạng ngoài (`SmtpMailGateway` gửi sau commit, `CloudinaryFileStorage` tải ngoài giao dịch).
- **Đề xuất thiết kế đã ghi nhận:** bổ sung mã `REGISTRATION_PAUSED` (`403`) và cân nhắc `MAGIC_LINK_REPLACED` (`409`) vào `UserErrorCode` để FE phân biệt rõ trạng thái `SCR-M01-01--paused`, `SCR-M01-02--replaced` và `SCR-M01-02--used`; giữ nguyên `verificationEmailSent` trên phản hồi bước 1 để người dùng không bị kẹt khi SMTP lỗi sau commit (`GAP-SC-M01-008`).
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DB-M01` cần bổ sung chỉ mục duy nhất chức năng `lower(users.username)` (`downstream-changes.md` §1.3) và chỉ mục `magic_links(user_id, purpose, sent_at DESC)` phục vụ giới hạn gửi lại 60 giây; artboard `SCR-M01-01` cần bổ sung liên kết tới `/policy` trong nhãn checkbox đồng ý.

### 5.1.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.1.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, kiểm tra công tắc `REGISTRATION_PAUSED` / `MAINTENANCE_MODE`, nhánh đọc `/policy`, gửi lại email (và giới hạn 60 giây `429`), các nhánh lỗi (`400`/`401`/`403`/`409`/`413`/`503`, làm mới token hết hạn, rollback khi đua tranh email/username, dọn ảnh Cloudinary và lỗi SMTP sau commit) cùng ma trận kiểm chứng `SC-M01-001` được đặc tả chi tiết trong [`detail.md`](detail.md#sơ-đồ-tuần-tự) và [M01-00](../M01_common/detail.md#biểu-đồ-client-dùng-chung-giai-đoạn-s2--thiết-lập-tài-khoản-bước-3).

#### Phía client

Trình bày luồng chuẩn xuyên suốt cả 3 bước trên trình duyệt: tạo tài khoản email tại `RegisterPage` (`/register`), xác minh magic link tại `VerifyEmailPage` (`/verify-email?token=...`) để nhận phiên, và hoàn tất hồ sơ tại `AccountSetupPage` (`/register/setup`) trước khi vào trang chủ `/`.

```mermaid
sequenceDiagram
    autonumber
    actor G as Guest / Chủ tài khoản
    participant R as RegisterPage
    participant V as VerifyEmailPage
    participant S as AccountSetupPage
    participant A as UserApi
    participant H as SharedApi
    participant SV as Server

    G->>R: Mở màn hình /register
    R->>A: getCurrentPolicy()
    A->>H: apiFetch('/policies/current', GET)
    H->>SV: GET /api/v1/policies/current
    SV-->>H: 200 OK PolicyVersion(id, version)
    H-->>A: PolicyVersion
    A-->>R: Lưu policyVersionId hiện hành

    G->>R: Nhập email, mật khẩu (8-64), đồng ý chính sách và bấm Tạo tài khoản
    R->>A: register({ email, password, policyVersionId })
    A->>H: apiFetch('/auth/register', POST, body)
    H->>SV: POST /api/v1/auth/register
    SV-->>H: 201 Created RegisterResult(email, resendCooldownSeconds=60)
    H-->>A: RegisterResult
    A-->>R: onSuccess(RegisterResult)
    R->>V: Lưu pendingEmail và điều hướng sang /register/verify

    G->>V: Mở magic link từ email (/verify-email?token=...)
    V->>A: verifyEmail(token, device)
    A->>H: apiFetch('/auth/verify-email', POST, { token, device })
    H->>SV: POST /api/v1/auth/verify-email
    SV-->>H: 200 OK AuthSession(accessToken, user, nextStep=SETUP) + Cookie ISHARE_RT
    H-->>A: AuthSession
    A-->>V: onSuccess(AuthSession)
    V->>S: Lưu phiên bộ nhớ và điều hướng sang /register/setup

    S->>A: getMe()
    A->>H: apiFetch('/me', GET)
    H->>SV: GET /api/v1/me (Bearer accessToken)
    SV-->>H: 200 OK AccountProfile(verificationLevel=EMAIL_VERIFIED)
    H-->>A: AccountProfile
    A-->>S: Hiển thị biểu mẫu thiết lập hồ sơ bước 3

    G->>S: Nhập username, displayName, tùy chọn bio/gradeLevel/avatar và bấm Hoàn tất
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

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M01 đăng ký tài khoản bằng email](diagrams/M01-email-report-client-sequence.svg)](diagrams/M01-email-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình đăng ký:** Guest truy cập `/register` (`SCR-M01-01`) khi hệ thống đang mở đăng ký bình thường.
2. **Yêu cầu tải chính sách hiện hành:** `RegisterPage` gọi `UserApi.getCurrentPolicy()` để lấy `policyVersionId` của phiên bản Privacy Policy/ToS hiện hành bắt buộc gửi kèm yêu cầu đăng ký (`FR-M01-01.14`).
3. **Ủy thác lớp gọi HTTP dùng chung:** `UserApi` chuyển lệnh `GET /policies/current` xuống `SharedApi.apiFetch`.
4. **Gửi yêu cầu đọc chính sách sang máy chủ:** `SharedApi` phát `GET /api/v1/policies/current` tới `Server`.
5. **Nhận thông tin phiên bản chính sách:** `Server` trả `200 OK` kèm `PolicyVersion(id, version)`.
6. **Giải mã `PolicyVersion`:** `SharedApi` giải mã JSON thành đối tượng `PolicyVersion` trả về `UserApi`.
7. **Lưu `policyVersionId` trên trang đăng ký:** `UserApi` trả kết quả về `RegisterPage` để lưu `policyVersionId` sẵn sàng gắn vào lệnh tạo tài khoản.
8. **Nhập thông tin đăng ký và bấm Tạo tài khoản:** Guest nhập email hợp lệ, mật khẩu `8–64` ký tự (giữ nguyên khoảng trắng theo `FR-M01-01.11`), đánh dấu ô đồng ý chính sách rồi bấm **Tạo tài khoản**.
9. **Gọi hàm nghiệp vụ tạo tài khoản:** `RegisterPage` gọi `UserApi.register({ email, password, policyVersionId })` sau khi dữ liệu đạt kiểm tra cơ bản.
10. **Chuẩn bị lệnh `POST /auth/register`:** `UserApi` gọi `SharedApi.apiFetch('/auth/register', POST, body)`.
11. **Gửi yêu cầu tạo tài khoản lên máy chủ:** `SharedApi` phát `POST /api/v1/auth/register` tới `Server`.
12. **Nhận phản hồi `201 Created`:** `Server` tạo tài khoản (`NONE`), lưu đồng ý chính sách, gửi magic link xác minh và trả `201 Created RegisterResult(email, resendCooldownSeconds = 60)`.
13. **Giải mã `RegisterResult`:** `SharedApi` chuyển JSON thành `RegisterResult` trả về `UserApi`.
14. **Báo tạo tài khoản thành công về `RegisterPage`:** `UserApi` gọi `onSuccess(RegisterResult)`.
15. **Chuyển sang màn hình chờ xác minh email:** `RegisterPage` lưu `pendingEmail` và điều hướng sang `VerifyEmailPage` (`/register/verify`) hiển thị đồng hồ đếm lùi 60 giây.
16. **Mở magic link xác minh từ hộp thư:** Guest bấm vào liên kết xác minh trong email để mở URL `/verify-email?token=...` trên `VerifyEmailPage`.
17. **Gọi hàm xác minh email:** `VerifyEmailPage` tự động gọi `UserApi.verifyEmail(token, device)` mang token từ query string và mô tả thiết bị hiện tại.
18. **Chuẩn bị lệnh `POST /auth/verify-email`:** `UserApi` chuyển `{ token, device }` xuống `SharedApi.apiFetch`.
19. **Gửi yêu cầu xác minh sang máy chủ:** `SharedApi` phát `POST /api/v1/auth/verify-email` tới `Server`.
20. **Nhận phiên đăng nhập sau xác minh:** `Server` xác minh hợp lệ, nâng mức `NONE → EMAIL_VERIFIED`, mở phiên và trả `200 OK AuthSession(accessToken, user, nextStep = "SETUP")` cùng cookie HttpOnly `ISHARE_RT`.
21. **Giải mã `AuthSession`:** `SharedApi` giải mã JSON trả `AuthSession` về `UserApi`.
22. **Báo xác minh thành công về `VerifyEmailPage`:** `UserApi` gọi `onSuccess(AuthSession)`.
23. **Lưu phiên và chuyển sang bước 3:** `VerifyEmailPage` lưu `accessToken` cùng ngữ cảnh phiên vào bộ nhớ tab (chuyển sang vai trò `ACT-002`) rồi điều hướng tới `AccountSetupPage` (`/register/setup`).
24. **Kiểm tra hồ sơ hiện hành tại bước 3:** `AccountSetupPage` gọi `UserApi.getMe()` khi mount để xác nhận mức `EMAIL_VERIFIED` và nạp thông tin hiện có.
25. **Ủy thác `GET /me`:** `UserApi` gọi `SharedApi.apiFetch('/me', GET)`.
26. **Gửi yêu cầu đọc tài khoản kèm Bearer token:** `SharedApi` gắn `Authorization: Bearer <accessToken>` và gửi `GET /api/v1/me` tới `Server`.
27. **Nhận `AccountProfile`:** `Server` trả `200 OK AccountProfile(verificationLevel = "EMAIL_VERIFIED")`.
28. **Giải mã `AccountProfile`:** `SharedApi` trả đối tượng `AccountProfile` về `UserApi`.
29. **Hiển thị biểu mẫu bước 3:** `UserApi` trả dữ liệu cho `AccountSetupPage` để hiển thị biểu mẫu `SCR-M01-03` (`gradeLevel` mặc định rỗng).
30. **Điền thông tin hồ sơ và bấm Hoàn tất:** Chủ tài khoản nhập `username`, `displayName` bắt buộc và các trường tùy chọn (`bio`, `gradeLevel`, chọn ảnh `avatar` nếu muốn), rồi bấm **Hoàn tất**.
31. **Kiểm nhanh ảnh đại diện ở client:** Nếu người dùng đính kèm ảnh, `AccountSetupPage` gọi `SharedApi.checkUpload(avatarFile, ['image'])` kiểm định dạng JPEG/PNG/WebP và dung lượng `≤ 5 MB` (nếu không chọn ảnh thì bỏ qua bước này).
32. **Xác nhận tệp ảnh hợp lệ:** `SharedApi` trả `null` xác nhận tệp ảnh đạt yêu cầu.
33. **Gọi hàm hoàn tất thiết lập bước 3:** `AccountSetupPage` gọi `UserApi.completeSetup(input, avatarFile)` để đóng gói `FormData` gồm phần JSON `data` và phần tệp tùy chọn `avatar`.
34. **Ủy thác gửi `multipart/form-data`:** `UserApi` gọi `SharedApi.apiFetch('/me/setup', PUT, FormData)`.
35. **Gửi lệnh hoàn tất bước 3 lên máy chủ:** `SharedApi` gắn Bearer token và gửi `PUT /api/v1/me/setup` tới `Server`.
36. **Nhận kết quả hoàn tất bước 3:** `Server` cập nhật `User` lên `SETUP_COMPLETED`, lưu `Profile` và trả `200 OK AccountProfile(verificationLevel = "SETUP_COMPLETED")`.
37. **Giải mã hồ sơ đã hoàn tất:** `SharedApi` trả `AccountProfile` về `UserApi`.
38. **Báo hoàn tất về trang bước 3:** `UserApi` gọi `onSuccess(AccountProfile)` của `AccountSetupPage`.
39. **Cập nhật phiên và vào trang chủ:** `AccountSetupPage` đồng bộ `username`, `displayName`, `avatarUrl` vào phiên hiện hành, xóa `nextStep` và điều hướng sang trang chủ `/` (`SCR-M14-01`).

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Bước 1 & Bước 2 — Tạo tài khoản email và xác minh magic link (`POST /api/v1/auth/register` & `POST /api/v1/auth/verify-email`)

Trình bày luồng chuẩn xử lý bước 1 tạo tài khoản kèm phát magic link qua SMTP sau commit, và bước 2 xác minh magic link nâng `NONE → EMAIL_VERIFIED` cùng mở `LoginSession` (giả định request đã qua bộ lọc bảo mật và các điều kiện công tắc/dữ liệu đều hợp lệ).

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as AuthController
    participant AS as AuthServiceImpl
    participant PS as PolicyServiceImpl
    participant UR as UserRepository
    participant CR as PolicyConsentRepository
    participant ES as EmailVerificationServiceImpl
    participant MR as MagicLinkRepository
    participant MG as SmtpMailGateway
    participant SS as SessionServiceImpl

    Note over HTTP,SS: Bước 1 - Tạo tài khoản email (POST /api/v1/auth/register)
    HTTP->>C: POST /api/v1/auth/register { email, password, policyVersionId }
    C->>AS: register(RegisterCommand)
    AS->>PS: requireCurrentVersion(policyVersionId)
    PS-->>AS: PolicyVersion hiện hành
    AS->>UR: existsByEmailIgnoreCase(email)
    UR-->>AS: false
    Note over AS: Băm mật khẩu ngoài TX DB, sau đó mở giao dịch TransactionTemplate
    AS->>UR: save(User.createEmailUser(email, passwordHash, now))
    UR-->>AS: User (ACTIVE, USER, NONE)
    AS->>CR: save(PolicyConsent.create(user, policyVersion, now))
    CR-->>AS: PolicyConsent
    AS->>ES: createLinkInTx(user, now)
    ES->>MR: save(MagicLink.createVerification(user, sha256(rawToken), now))
    MR-->>ES: MagicLink (L1, isUsed=false)
    ES-->>AS: rawToken
    Note over AS: Commit nguyên tử users, policy_consents và magic_links
    AS->>ES: deliverVerificationEmail(email, rawToken)
    ES->>MG: send(email, subject, verifyLink)
    MG-->>ES: Đã gửi email xác minh
    ES-->>AS: verificationEmailSent = true
    AS-->>C: RegisterResult
    C-->>HTTP: 201 Created RegisterResponse

    Note over HTTP,SS: Bước 2 - Xác minh magic link và mở phiên (POST /api/v1/auth/verify-email)
    HTTP->>C: POST /api/v1/auth/verify-email { token, device }
    C->>ES: verify(rawToken, device)
    Note over ES: Băm SHA-256(rawToken) và mở giao dịch TransactionTemplate
    ES->>MR: findByToken(tokenHash)
    MR-->>ES: MagicLink managed kèm User (NONE)
    ES->>MR: findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)
    MR-->>ES: MagicLink mới nhất khớp link hiện tại
    ES->>ES: link.markUsed() và user.markEmailVerified() (NONE -> EMAIL_VERIFIED)
    ES->>SS: open(user, device)
    SS-->>ES: IssuedSession (JWT 1h + rawRefreshToken 30d)
    Note over ES: Commit TX (dirty-checking flush MagicLink & User + INSERT LoginSession)
    ES-->>C: AuthSessionResult
    C-->>HTTP: 200 OK AuthResponse (nextStep=SETUP) + Set-Cookie ISHARE_RT
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — Bước 1 và Bước 2 đăng ký email](diagrams/M01-email-report-server-register-verify-sequence.svg)](diagrams/M01-email-report-server-register-verify-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu tạo tài khoản email:** `Client` gửi `POST /api/v1/auth/register` kèm `{ email, password, policyVersionId }` tới `AuthController`.
2. **Chuyển lệnh đăng ký xuống tầng dịch vụ:** `AuthController` chuẩn hóa `email` (trim + lowercase), giữ nguyên khoảng trắng của `password`, tạo `RegisterCommand` và gọi `AuthServiceImpl.register(cmd)`.
3. **Xác minh phiên bản chính sách hiện hành:** `AuthServiceImpl` gọi `PolicyServiceImpl.requireCurrentVersion(policyVersionId)` để chắc chắn người dùng đồng ý đúng bản Privacy Policy/ToS mới nhất.
4. **Nhận thực thể `PolicyVersion`:** `PolicyServiceImpl` trả về `PolicyVersion` hiện hành.
5. **Kiểm tra email chưa tồn tại:** `AuthServiceImpl` gọi `UserRepository.existsByEmailIgnoreCase(email)` ngoài giao dịch DB.
6. **Xác nhận email khả dụng:** `UserRepository` trả `false`. Sau bước này `AuthServiceImpl` băm mật khẩu ngoài giao dịch DB (tránh giữ kết nối PostgreSQL khi BCrypt chạy) rồi mở một `TransactionTemplate`.
7. **Lưu thực thể `User` mới:** Trong giao dịch, `AuthServiceImpl` gọi `UserRepository.save(User.createEmailUser(email, passwordHash, now))`.
8. **Nhận `User` đã tạo:** `UserRepository` trả về `User` ở trạng thái `ACTIVE`, vai trò `USER`, mức xác minh `NONE`.
9. **Lưu bản ghi đồng ý chính sách:** Trong cùng giao dịch, `AuthServiceImpl` gọi `PolicyConsentRepository.save(PolicyConsent.create(user, policyVersion, now))`.
10. **Xác nhận lưu `PolicyConsent`:** `PolicyConsentRepository` trả về `PolicyConsent` đã persist.
11. **Khởi tạo magic link xác minh trong cùng giao dịch:** `AuthServiceImpl` gọi `EmailVerificationServiceImpl.createLinkInTx(user, now)` để sinh token ngẫu nhiên 32 byte và băm SHA-256.
12. **Lưu `MagicLink` (`L1`):** `EmailVerificationServiceImpl` gọi `MagicLinkRepository.save(MagicLink.createVerification(user, sha256(rawToken), now))` với `purpose = EMAIL_VERIFICATION` và `isUsed = false`.
13. **Nhận `MagicLink` đã persist:** `MagicLinkRepository` trả `MagicLink (L1)` về `EmailVerificationServiceImpl`.
14. **Trả token gốc về `AuthServiceImpl`:** `EmailVerificationServiceImpl` trả `rawToken` để dựng liên kết xác minh; kết thúc `TransactionTemplate` và commit nguyên tử 3 bảng `users`, `policy_consents`, `magic_links`.
15. **Kích hoạt gửi email xác minh sau commit:** Khi dữ liệu đã chốt trong DB (`ARCH-001` §5.5), `AuthServiceImpl` gọi `EmailVerificationServiceImpl.deliverVerificationEmail(email, rawToken)`.
16. **Gửi thư trực tiếp qua SMTP:** `EmailVerificationServiceImpl` tạo liên kết `${frontendBaseUrl}/verify-email?token=${rawToken}` và gọi `SmtpMailGateway.send(email, subject, verifyLink)`.
17. **Xác nhận gửi SMTP hoàn tất:** `SmtpMailGateway` hoàn tất gửi thư xác minh tới hộp thư người dùng.
18. **Báo trạng thái gửi email về `AuthServiceImpl`:** `EmailVerificationServiceImpl` trả `verificationEmailSent = true`.
19. **Trả `RegisterResult` về controller:** `AuthServiceImpl` đóng gói `RegisterResult(email, verificationSentAt, 60, true)` trả cho `AuthController`.
20. **Phản hồi `201 Created`:** `AuthController` trả `201 Created RegisterResponse` về `Client`.
21. **Tiếp nhận yêu cầu xác minh magic link:** `Client` gửi `POST /api/v1/auth/verify-email { token, device }` tới `AuthController`.
22. **Ủy thác xác minh token:** `AuthController` gọi `EmailVerificationServiceImpl.verify(rawToken, device)`. Service băm `SHA-256(rawToken)` rồi mở `TransactionTemplate`.
23. **Tìm `MagicLink` theo bản băm:** `EmailVerificationServiceImpl` gọi `MagicLinkRepository.findByToken(tokenHash)`.
24. **Nhận thực thể `MagicLink` managed kèm `User`:** `MagicLinkRepository` trả về `MagicLink` (còn hạn 1 giờ, `isUsed = false`) cùng thực thể `User` đang ở mức `NONE`.
25. **Đối chiếu liên kết mới nhất:** `EmailVerificationServiceImpl` gọi `MagicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)`.
26. **Xác nhận là liên kết mới nhất đang hiệu lực:** `MagicLinkRepository` trả về đúng `MagicLink` hiện tại.
27. **Cập nhật trạng thái miền trên thực thể managed:** `EmailVerificationServiceImpl` gọi `link.markUsed()` (`isUsed = true`) và `user.markEmailVerified()` (nâng `verificationLevel` từ `NONE → EMAIL_VERIFIED`).
28. **Mở phiên đăng nhập trong cùng giao dịch:** `EmailVerificationServiceImpl` gọi `SessionServiceImpl.open(user, device)` để tạo `LoginSession` (lưu SHA-256 refresh token hạn 30 ngày) và phát JWT HS256 hạn 1 giờ.
29. **Nhận cặp token phiên mới:** `SessionServiceImpl` trả `IssuedSession` gồm `accessToken` và `rawRefreshToken`.
30. **Commit giao dịch nguyên tử và trả kết quả về controller:** Khi thoát `TransactionTemplate`, Hibernate dirty-checking flush `UPDATE magic_links` và `UPDATE users` cùng `INSERT login_sessions`; `EmailVerificationServiceImpl` trả `AuthSessionResult` về `AuthController`.
31. **Gắn cookie refresh và trả `200 OK`:** `AuthController` gắn header `Set-Cookie: ISHARE_RT` (HttpOnly, Secure, SameSite=Strict) và trả `200 OK AuthResponse (nextStep = "SETUP")` về `Client`.

<!-- sequence-steps:authored:end -->

##### 2. Bước 3 — Thiết lập hồ sơ tài khoản (`PUT /api/v1/me/setup`)

Trình bày luồng chuẩn hoàn tất bước 3 (giả định request đã qua cổng bảo mật với phiên hợp lệ ở mức `EMAIL_VERIFIED`): kiểm tra dữ liệu và `username` ngoài giao dịch, tải ảnh đại diện tùy chọn lên `CloudinaryFileStorage`, sau đó mở giao dịch DB cập nhật `User` lên `SETUP_COMPLETED`, lưu `Profile` và trả `200 OK SetupResponse`.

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

[![Biểu đồ tuần tự phía server (luồng chuẩn) — Bước 3 thiết lập hồ sơ tài khoản](diagrams/M01-email-report-server-setup-sequence.svg)](diagrams/M01-email-report-server-setup-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh hoàn tất bước 3:** `Client` gửi `PUT /api/v1/me/setup` dạng `multipart/form-data` (phần JSON `data` chứa `username`, `displayName`, `bio`, `gradeLevel` và phần tệp tùy chọn `avatar`) kèm Bearer JWT tới `MeController`.
2. **Ủy thác tầng dịch vụ xử lý:** `MeController` trích `userId` từ phiên hiện tại, đóng gói `SetupCommand` và gọi `AccountServiceImpl.completeSetup(userId, SetupCommand, avatar)`.
3. **Kiểm tra dữ liệu và kiểm trùng `username` ngoài giao dịch DB:** `AccountServiceImpl` xác thực các ràng buộc (`username` 3–20 `[A-Za-z0-9_]`, `displayName` trim 1–50 theo `BR-M01-06`, `bio` trim ≤ 155 grapheme, `gradeLevel`) rồi gọi `UserRepository.existsByUsernameLower(username.toLowerCase())` kiểm trùng không phân biệt hoa/thường.
4. **Xác nhận `username` khả dụng:** `UserRepository` trả `false`.
5. **Tải ảnh đại diện tùy chọn lên Cloudinary ngoài TX DB:** Nếu người dùng đính kèm tệp `avatar`, `AccountServiceImpl` gọi `CloudinaryFileStorage.store(avatar, UploadPolicy.AVATAR, 'avatars')` ngoài giao dịch DB để không giữ kết nối PostgreSQL khi gọi mạng ngoài (nếu bỏ qua ảnh đại diện thì bỏ qua bước 5–6 và dùng `avatarUrl = null`).
6. **Nhận thông tin tệp đã lưu:** `CloudinaryFileStorage` trả bản ghi `StoredFile(url, publicId)` chứa đường dẫn ảnh gốc lưu trữ trên Cloudinary.
7. **Mở giao dịch DB và tải thực thể `User`:** `AccountServiceImpl` mở `TransactionTemplate` và gọi `UserRepository.findById(userId)`.
8. **Nhận thực thể `User` managed:** `UserRepository` trả về thực thể `User` đang ở trạng thái `ACTIVE` và `EMAIL_VERIFIED` (được Hibernate ORM hydrate sẵn).
9. **Thực thi hàm miền hoàn tất bước 3:** `AccountServiceImpl` gọi `User.completeSetup(username, trimmedDisplayName)` để chính thực thể `User` đảm bảo bất biến chuyển mức.
10. **Cập nhật trạng thái trên `User` managed:** `User` gán `username` (giữ nguyên chữ hoa/thường), `displayName` đã trim và nâng `verificationLevel = SETUP_COMPLETED`.
11. **Khởi tạo và lưu thực thể `Profile`:** Trong cùng giao dịch, `AccountServiceImpl` tạo `Profile.create(user, avatarUrl, normalizedBio, gradeLevel)` và gọi `ProfileRepository.save(...)`.
12. **Xác nhận persist `Profile`:** `ProfileRepository` trả về `Profile` đã được ghi vào persistence context.
13. **Commit giao dịch nguyên tử và trả `SetupResult`:** Khi thoát `TransactionTemplate`, Hibernate dirty-checking tự chạy `UPDATE users` đồng thời với `INSERT profiles` trong một giao dịch duy nhất; `AccountServiceImpl` đóng gói `SetupResult` (tách rời JPA entity) trả về `MeController`.
14. **Phản hồi `200 OK SetupResponse`:** `MeController` ánh xạ `SetupResult` sang `SetupResponse` và trả `200 OK` về `Client` để cập nhật phiên và chuyển vào trang chủ `/`.

<!-- sequence-steps:authored:end -->
