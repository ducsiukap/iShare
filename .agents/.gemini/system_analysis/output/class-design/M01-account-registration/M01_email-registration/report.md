<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể M01 — Đăng ký tài khoản bằng email. -->

# 5. Thiết kế theo module

## 5.1. Đăng ký tài khoản bằng email

Biến thể **Đăng ký tài khoản bằng email** (`M01_email-registration`) cho phép **Guest (`ACT-001`)** tạo tài khoản mới bằng email và mật khẩu qua ba bước tuần tự: (1) nhập email, mật khẩu và đồng ý Privacy Policy/ToS tại `/register` (`SCR-M01-01`), (2) xác minh email qua magic link hạn 1 giờ (hỗ trợ gửi lại sau 60 giây) tại `/register/verify` và `/verify-email?token=` (`SCR-M01-02`), và (3) thiết lập `username`, `display_name` cùng các trường hồ sơ tùy chọn (`bio`, `gradeLevel`, `avatar`) tại `/register/setup` (`SCR-M01-03`) với ngữ cảnh người dùng đã có phiên (`ACT-002`). Kết quả cuối là tài khoản ở trạng thái `ACTIVE`, vai trò `USER`, mức xác minh `SETUP_COMPLETED`, có bản ghi `PolicyConsent` và hồ sơ `Profile`.

- **Yêu cầu gốc:** `FR-M01` v1.10 (`FR-M01-01..03`, `FR-M01-15`), `FR-M02` v1.6 (`FR-M02-03/04`), `US-M01` (Chờ duyệt: `UC-M01-020`, `UC-M01-001..003`, `UC-M01-013`, `UC-M01-016`), `SC-M01` (Đang soạn: `SC-M01-001` `M1–M8`, `E1–E15`, `E27–E44`).
- **Tài liệu thiết kế đầy đủ:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Kết quả phân tích & thiết kế tĩnh](analysis-design.md) · [Chi tiết triển khai](detail.md).

### 5.1.2. Biểu đồ lớp

Ở phía **Client**, hành trình đăng ký bằng email gồm ba trang chính dưới `CenterLayout` (`RegisterPage`, `VerifyEmailPage`, `AccountSetupPage`) cùng lối đọc `PolicyPage` (`/policy`). Các trang chỉ sử dụng component trình bày từ `shared/ui` (`StepIndicator`, `TextField`, `TextArea`, `Select`, `Checkbox`, `AvatarUpload`, `Button`, `InlineAlert`, `Link`), không gọi `fetch` trực tiếp mà đi qua `user/api.ts` → `shared/api.ts` (`apiFetch`, `checkUpload`) và cập nhật phiên bộ nhớ qua `shared/auth.ts` (`acceptAuthResponse`, `updateSessionUser`). Màn hình tự xử lý lỗi cục bộ (`VALIDATION_FAILED`, `EMAIL_TAKEN`, `USERNAME_TAKEN`, `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED`, `RATE_LIMITED`, `REGISTRATION_PAUSED`), còn `AppGate` xử lý mã toàn hệ thống (`MAINTENANCE`, `ONBOARDING_REQUIRED`, `UNAUTHENTICATED`). Danh mục đầy đủ control hiển thị và trạng thái ẩn xem tại [Phân tích & thiết kế tĩnh mục 2.2](analysis-design.md#22-lớp-và-thuộc-tính-phía-client).

[![Biểu đồ lớp Client cho biến thể Đăng ký tài khoản bằng email](diagrams/client-classes.svg)](diagrams/client-classes.svg)

Ở phía **Server**, toàn bộ biến thể email nằm gọn trong hai module `common` (tầng 1) và `user` (tầng 2), tuân thủ chặt cấu trúc bốn layer (`controller → service → repository → entity`) của `ARCH-001` v0.5 §5.3 và không cần điều phối qua `workflow`:

- **Cổng bảo mật & cấu hình (`common`):** `RequestGateFilter` chặn yêu cầu ẩn danh `POST /api/v1/auth/register` khi `MAINTENANCE_MODE` bật (`503 MAINTENANCE`, `FR-M01-01.12`) và kiểm `sid`, vai trò DB hiện hành, allowlist `ONBOARDING_REQUIRED` qua `AccountGate` cho `GET /api/v1/me` và `PUT /api/v1/me/setup`. `PublicConfigController` cung cấp trạng thái công tắc cho `/register`.
- **Đăng ký và xác minh email (`user`):** `AuthController` tiếp nhận `POST /api/v1/auth/register`, `POST /api/v1/auth/register/resend`, `POST /api/v1/auth/verify-email` và đặt cookie refresh `ISHARE_RT` (HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`, 30 ngày) qua `RefreshCookies`. `AuthServiceImpl` lưu nguyên tử `User(ACTIVE/USER/NONE)`, `PolicyConsent` và `MagicLink` (SHA-256 qua `TokenHasher`), rồi gửi email trực tiếp qua `SmtpMailGateway` **sau commit** (không dùng hàng đợi M07). `EmailVerificationServiceImpl` kiểm giới hạn 60 giây trên `magic_links.sent_at`, vô hiệu link cũ khi phát link mới, phân biệt `expired`/`used`/`replaced`, nâng `NONE → EMAIL_VERIFIED` và mở `LoginSession` qua `SessionServiceImpl` + `AccessTokenServiceImpl`.
- **Thiết lập bước 3 (`user`):** `MeController` tiếp nhận `GET /api/v1/me` và `PUT /api/v1/me/setup` (multipart); `AccountServiceImpl` tải ảnh tùy chọn lên `CloudinaryFileStorage` ngoài giao dịch DB (kèm xóa bù nếu commit thất bại), cập nhật `User` lên `SETUP_COMPLETED`, tạo `Profile` và xóa cache `AccountGate`.
- **Phụ thuộc DB/CD còn chờ cập nhật (`downstream-changes.md` §1.3):** Cần bổ sung chỉ mục duy nhất chức năng `lower(users.username)` (kể cả tài khoản `DELETED`) và chỉ mục `magic_links(user_id, purpose, sent_at DESC)` trong `DB-M01`/migration Flyway.

[![Biểu đồ lớp Server hợp nhất cho biến thể Đăng ký tài khoản bằng email](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.1.3. Biểu đồ tuần tự

Các sơ đồ tuần tự dưới đây rút gọn các thành phần chính cho bước 1–2 của biến thể email (giữ nguyên quyết định nghiệp vụ, dựng đối tượng, ghi lưu trữ, lỗi và kết quả trả về) và tái sử dụng trực tiếp sơ đồ bước 3 dùng chung từ `M01_common`. Chi tiết ánh xạ từng trường, payload JSON/RFC 9457 và xử lý lỗi sau commit xem tại [Chi tiết triển khai](detail.md#thực-thi-theo-thứ-tự-lời-gọi).

#### Client

##### Bước 1 & Bước 2 — Đăng ký email, gửi lại và xác minh (`SCR-M01-01` → `SCR-M01-02`)

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Guest (ACT-001)
    participant Reg as RegisterPage
    participant Verify as VerifyEmailPage
    participant Api as user/api.ts & shared/api.ts
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    Guest->>Reg: Mở /register
    Reg->>Api: getPublicConfig() và getCurrentPolicy()
    Api->>Server: GET /config/public & GET /policies/current
    Server-->>Api: 200 { REGISTRATION_PAUSED } & { policyVersionId }
    Api-->>Reg: Nạp trạng thái công tắc và policyVersionId

    alt REGISTRATION_PAUSED == true (E5)
        Reg-->>Guest: Hiện InlineAlert tạm dừng, khóa form (SCR-M01-01--paused)
    else Cho phép đăng ký
        Guest->>Reg: Nhập email, mật khẩu (8-64, giữ khoảng trắng), đồng ý chính sách và bấm "Tạo tài khoản"
        Reg->>Api: register({ email, password, policyVersionId })
        Api->>Server: POST /api/v1/auth/register
        alt 201 Created (M4)
            Server-->>Api: 201 { email, verificationSentAt, resendCooldownSeconds: 60 }
            Api-->>Reg: Trả RegisterResponse
            Reg->>Verify: Lưu pendingEmail, chuyển /register/verify (cooldown 60s)
        else 409 EMAIL_TAKEN / 400 VALIDATION_FAILED (E1-E4)
            Server-->>Api: 409 / 400 ProblemDetail
            Api-->>Reg: ApiError (handled locally)
            Reg-->>Guest: Hiện lỗi tại chỗ (SCR-M01-01--error hoặc --validation)
        else 503 MAINTENANCE (E6)
            Server-->>Api: 503 ProblemDetail { code: "MAINTENANCE" }
            Api->>Gate: emitGlobal(ApiError)
            Gate-->>Guest: Hiển thị MaintenancePage
        end
    end

    opt Yêu cầu gửi lại email xác minh (E42, E43, E44)
        Guest->>Verify: Bấm "Gửi lại email"
        Verify->>Api: resendVerification(pendingEmail)
        Api->>Server: POST /api/v1/auth/register/resend
        alt 200 OK (đủ 60 giây)
            Server-->>Api: 200 { sentAt, resendCooldownSeconds: 60 }
            Api-->>Verify: Đặt lại đếm lùi 60s (SCR-M01-02--cooldown)
        else 429 RATE_LIMITED (E44) hoặc 503 lỗi gửi
            Server-->>Api: 429 (retryAfterSeconds) / 503 ProblemDetail
            Api-->>Verify: Hiện đếm lùi hoặc SCR-M01-02--error
        end
    end

    Guest->>Verify: Mở magic link từ email (/verify-email?token=...)
    Verify->>Api: verifyEmail(token, device)
    Api->>Server: POST /api/v1/auth/verify-email
    alt 200 OK AuthResponse (M6, E38)
        Server-->>Api: 200 { accessToken, user, nextStep: "SETUP" } + Cookie ISHARE_RT
        Api-->>Verify: Trả AuthResponse
        Verify->>Auth: acceptAuthResponse(res)
        Verify-->>Guest: Chuyển sang /register/setup (SCR-M01-03)
    else 409 MAGIC_LINK_EXPIRED / MAGIC_LINK_USED (E8-E10, E39-E41)
        Server-->>Api: 409 ProblemDetail (code & reason: USED | REPLACED)
        Api-->>Verify: ApiError
        Verify-->>Guest: Hiện SCR-M01-02--expired, --replaced hoặc --used (kèm nút "Đăng nhập")
    end
```

[![Sơ đồ tuần tự Client tóm tắt cho Bước 1 và Bước 2 Đăng ký email](diagrams/report-email-client-sequence.svg)](diagrams/report-email-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Guest (ACT-001)` → `RegisterPage` — `Mở /register`
2. `RegisterPage` → `user/api.ts & shared/api.ts` — `getPublicConfig() và getCurrentPolicy()`
3. `user/api.ts & shared/api.ts` → `Server (/api/v1)` — `GET /config/public & GET /policies/current`
4. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `200 { REGISTRATION_PAUSED } & { policyVersionId }`
5. `user/api.ts & shared/api.ts` → `RegisterPage` — `Nạp trạng thái công tắc và policyVersionId`
6. `RegisterPage` → `Guest (ACT-001)` — `Hiện InlineAlert tạm dừng, khóa form (SCR-M01-01--paused)` · Nhánh `REGISTRATION_PAUSED == true (E5)`
7. `Guest (ACT-001)` → `RegisterPage` — `Nhập email, mật khẩu (8-64, giữ khoảng trắng), đồng ý chính sách và bấm "Tạo tài khoản"` · Nhánh `Cho phép đăng ký`
8. `RegisterPage` → `user/api.ts & shared/api.ts` — `register({ email, password, policyVersionId })`
9. `user/api.ts & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/register`
10. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `201 { email, verificationSentAt, resendCooldownSeconds: 60 }` · Nhánh `Cho phép đăng ký` → `201 Created (M4)`
11. `user/api.ts & shared/api.ts` → `RegisterPage` — `Trả RegisterResponse`
12. `RegisterPage` → `VerifyEmailPage` — `Lưu pendingEmail, chuyển /register/verify (cooldown 60s)`
13. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `409 / 400 ProblemDetail` · Nhánh `Cho phép đăng ký` → `409 EMAIL_TAKEN / 400 VALIDATION_FAILED (E1-E4)`
14. `user/api.ts & shared/api.ts` → `RegisterPage` — `ApiError (handled locally)`
15. `RegisterPage` → `Guest (ACT-001)` — `Hiện lỗi tại chỗ (SCR-M01-01--error hoặc --validation)`
16. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `503 ProblemDetail { code: "MAINTENANCE" }` · Nhánh `Cho phép đăng ký` → `503 MAINTENANCE (E6)`
17. `user/api.ts & shared/api.ts` → `AppGate` — `emitGlobal(ApiError)`
18. `AppGate` → `Guest (ACT-001)` — `Hiển thị MaintenancePage`
19. `Guest (ACT-001)` → `VerifyEmailPage` — `Bấm "Gửi lại email"` · Nhánh `Yêu cầu gửi lại email xác minh (E42, E43, E44)`
20. `VerifyEmailPage` → `user/api.ts & shared/api.ts` — `resendVerification(pendingEmail)`
21. `user/api.ts & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/register/resend`
22. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `200 { sentAt, resendCooldownSeconds: 60 }` · Nhánh `Yêu cầu gửi lại email xác minh (E42, E43, E44)` → `200 OK (đủ 60 giây)`
23. `user/api.ts & shared/api.ts` → `VerifyEmailPage` — `Đặt lại đếm lùi 60s (SCR-M01-02--cooldown)`
24. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `429 (retryAfterSeconds) / 503 ProblemDetail` · Nhánh `Yêu cầu gửi lại email xác minh (E42, E43, E44)` → `429 RATE_LIMITED (E44) hoặc 503 lỗi gửi`
25. `user/api.ts & shared/api.ts` → `VerifyEmailPage` — `Hiện đếm lùi hoặc SCR-M01-02--error`
26. `Guest (ACT-001)` → `VerifyEmailPage` — `Mở magic link từ email (/verify-email?token=...)`
27. `VerifyEmailPage` → `user/api.ts & shared/api.ts` — `verifyEmail(token, device)`
28. `user/api.ts & shared/api.ts` → `Server (/api/v1)` — `POST /api/v1/auth/verify-email`
29. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `200 { accessToken, user, nextStep: "SETUP" } + Cookie ISHARE_RT` · Nhánh `200 OK AuthResponse (M6, E38)`
30. `user/api.ts & shared/api.ts` → `VerifyEmailPage` — `Trả AuthResponse`
31. `VerifyEmailPage` → `shared/auth.ts` — `acceptAuthResponse(res)`
32. `VerifyEmailPage` → `Guest (ACT-001)` — `Chuyển sang /register/setup (SCR-M01-03)`
33. `Server (/api/v1)` → `user/api.ts & shared/api.ts` — `409 ProblemDetail (code & reason: USED | REPLACED)` · Nhánh `409 MAGIC_LINK_EXPIRED / MAGIC_LINK_USED (E8-E10, E39-E41)`
34. `user/api.ts & shared/api.ts` → `VerifyEmailPage` — `ApiError`
35. `VerifyEmailPage` → `Guest (ACT-001)` — `Hiện SCR-M01-02--expired, --replaced hoặc --used (kèm nút "Đăng nhập")`

<!-- sequence-steps:end -->

##### Bước 3 — Thiết lập tài khoản dùng chung (`SCR-M01-03`)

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

#### Server

##### Bước 1 & Bước 2 — Đăng ký, gửi lại và xác minh magic link

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant Filter as RequestGateFilter
    participant Ctrl as AuthController
    participant AuthSvc as AuthServiceImpl
    participant VerifySvc as EmailVerificationServiceImpl
    participant Repos as User/Consent/MagicLink Repos
    participant SessSvc as SessionServiceImpl
    participant Mail as SmtpMailGateway

    Note over Client,Mail: Bước 1 - POST /api/v1/auth/register
    Client->>Filter: POST /api/v1/auth/register { email, password, policyVersionId }
    alt MAINTENANCE_MODE == ON (E6)
        Filter-->>Client: 503 MAINTENANCE (no write)
    else Bảo trì tắt
        Filter->>Ctrl: register(RegisterRequest)
        Ctrl->>AuthSvc: register(RegisterCommand)
        AuthSvc->>Repos: Kiểm REGISTRATION_PAUSED, chính sách hiện hành và email trùng
        alt Vi phạm điều kiện (E1-E5)
            AuthSvc-->>Client: 403 REGISTRATION_PAUSED / 400 VALIDATION_FAILED / 409 EMAIL_TAKEN (no write)
        else Hợp lệ
            AuthSvc->>Repos: Trong TX lưu User(ACTIVE/USER/NONE), PolicyConsent và MagicLink(SHA-256)
            Repos-->>AuthSvc: Commit TX thành công (rollback nếu đua tranh email -> 409)
            AuthSvc->>Mail: Sau commit gửi magic link xác minh trực tiếp qua SMTP
            Mail-->>AuthSvc: Hoàn tất (hoặc log lỗi -> verificationEmailSent=false)
            AuthSvc-->>Ctrl: RegisterResult
            Ctrl-->>Client: 201 Created RegisterResponse
        end
    end

    Note over Client,Mail: Bước 2a - POST /api/v1/auth/register/resend
    Client->>Ctrl: POST /api/v1/auth/register/resend { email }
    Ctrl->>VerifySvc: resend(email)
    VerifySvc->>Repos: Đọc User(ACTIVE/NONE) và MagicLink mới nhất (sent_at)
    alt Chưa đủ 60 giây (E44)
        VerifySvc-->>Client: 429 RATE_LIMITED + Retry-After (no write)
    else Đủ 60 giây (E42, E43)
        VerifySvc->>Repos: Trong TX vô hiệu link cũ và lưu MagicLink mới (L2)
        Repos-->>VerifySvc: Commit TX thành công
        VerifySvc->>Mail: Sau commit gửi magic link mới (SMTP lỗi -> 503 committed non-2xx)
        VerifySvc-->>Ctrl: ResendResult
        Ctrl-->>Client: 200 OK ResendVerificationResponse
    end

    Note over Client,Mail: Bước 2b - POST /api/v1/auth/verify-email
    Client->>Ctrl: POST /api/v1/auth/verify-email { token, device }
    Ctrl->>VerifySvc: verify(rawToken, device)
    VerifySvc->>Repos: Tìm MagicLink theo SHA-256(rawToken) và link mới nhất cùng loại
    alt Link bị thay thế / đã dùng / quá 1 giờ (E8-E10, E39-E41)
        VerifySvc-->>Client: 409 MAGIC_LINK_USED (REPLACED | USED) hoặc MAGIC_LINK_EXPIRED (no write)
    else Link hợp lệ (M6, E38)
        VerifySvc->>Repos: Trong TX gọi link.markUsed() và user.markEmailVerified() (NONE -> EMAIL_VERIFIED)
        VerifySvc->>SessSvc: open(user, device) -> lưu LoginSession và phát JWT 1h
        SessSvc-->>VerifySvc: IssuedSession (accessToken + rawRefreshToken)
        Note over VerifySvc: Commit TX và xóa cache AccountGate
        VerifySvc-->>Ctrl: AuthSessionResult
        Ctrl-->>Client: 200 OK AuthResponse (nextStep="SETUP") + Set-Cookie ISHARE_RT
    end
```

[![Sơ đồ tuần tự Server tóm tắt cho Bước 1 và Bước 2 Đăng ký email](diagrams/report-email-server-sequence.svg)](diagrams/report-email-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `POST /api/v1/auth/register { email, password, policyVersionId }`
   - Ngữ cảnh: `Bước 1 - POST /api/v1/auth/register`
2. `RequestGateFilter` → `Client` — `503 MAINTENANCE (no write)` · Nhánh `MAINTENANCE_MODE == ON (E6)`
3. `RequestGateFilter` → `AuthController` — `register(RegisterRequest)` · Nhánh `Bảo trì tắt`
4. `AuthController` → `AuthServiceImpl` — `register(RegisterCommand)`
5. `AuthServiceImpl` → `User/Consent/MagicLink Repos` — `Kiểm REGISTRATION_PAUSED, chính sách hiện hành và email trùng`
6. `AuthServiceImpl` → `Client` — `403 REGISTRATION_PAUSED / 400 VALIDATION_FAILED / 409 EMAIL_TAKEN (no write)` · Nhánh `Bảo trì tắt` → `Vi phạm điều kiện (E1-E5)`
7. `AuthServiceImpl` → `User/Consent/MagicLink Repos` — `Trong TX lưu User(ACTIVE/USER/NONE), PolicyConsent và MagicLink(SHA-256)` · Nhánh `Bảo trì tắt` → `Hợp lệ`
8. `User/Consent/MagicLink Repos` → `AuthServiceImpl` — `Commit TX thành công (rollback nếu đua tranh email -> 409)`
9. `AuthServiceImpl` → `SmtpMailGateway` — `Sau commit gửi magic link xác minh trực tiếp qua SMTP`
10. `SmtpMailGateway` → `AuthServiceImpl` — `Hoàn tất (hoặc log lỗi -> verificationEmailSent=false)`
11. `AuthServiceImpl` → `AuthController` — `RegisterResult`
12. `AuthController` → `Client` — `201 Created RegisterResponse`
13. `Client` → `AuthController` — `POST /api/v1/auth/register/resend { email }`
   - Ngữ cảnh: `Bước 2a - POST /api/v1/auth/register/resend`
14. `AuthController` → `EmailVerificationServiceImpl` — `resend(email)`
15. `EmailVerificationServiceImpl` → `User/Consent/MagicLink Repos` — `Đọc User(ACTIVE/NONE) và MagicLink mới nhất (sent_at)`
16. `EmailVerificationServiceImpl` → `Client` — `429 RATE_LIMITED + Retry-After (no write)` · Nhánh `Chưa đủ 60 giây (E44)`
17. `EmailVerificationServiceImpl` → `User/Consent/MagicLink Repos` — `Trong TX vô hiệu link cũ và lưu MagicLink mới (L2)` · Nhánh `Đủ 60 giây (E42, E43)`
18. `User/Consent/MagicLink Repos` → `EmailVerificationServiceImpl` — `Commit TX thành công`
19. `EmailVerificationServiceImpl` → `SmtpMailGateway` — `Sau commit gửi magic link mới (SMTP lỗi -> 503 committed non-2xx)`
20. `EmailVerificationServiceImpl` → `AuthController` — `ResendResult`
21. `AuthController` → `Client` — `200 OK ResendVerificationResponse`
22. `Client` → `AuthController` — `POST /api/v1/auth/verify-email { token, device }`
   - Ngữ cảnh: `Bước 2b - POST /api/v1/auth/verify-email`
23. `AuthController` → `EmailVerificationServiceImpl` — `verify(rawToken, device)`
24. `EmailVerificationServiceImpl` → `User/Consent/MagicLink Repos` — `Tìm MagicLink theo SHA-256(rawToken) và link mới nhất cùng loại`
25. `EmailVerificationServiceImpl` → `Client` — `409 MAGIC_LINK_USED (REPLACED | USED) hoặc MAGIC_LINK_EXPIRED (no write)` · Nhánh `Link bị thay thế / đã dùng / quá 1 giờ (E8-E10, E39-E41)`
26. `EmailVerificationServiceImpl` → `User/Consent/MagicLink Repos` — `Trong TX gọi link.markUsed() và user.markEmailVerified() (NONE -> EMAIL_VERIFIED)` · Nhánh `Link hợp lệ (M6, E38)`
27. `EmailVerificationServiceImpl` → `SessionServiceImpl` — `open(user, device) -> lưu LoginSession và phát JWT 1h`
28. `SessionServiceImpl` → `EmailVerificationServiceImpl` — `IssuedSession (accessToken + rawRefreshToken)`
29. `EmailVerificationServiceImpl` → `AuthController` — `AuthSessionResult`
   - Ngữ cảnh: `Commit TX và xóa cache AccountGate`
30. `AuthController` → `Client` — `200 OK AuthResponse (nextStep="SETUP") + Set-Cookie ISHARE_RT`

<!-- sequence-steps:end -->

##### Bước 3 — Thiết lập tài khoản dùng chung (`PUT /api/v1/me/setup`)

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
