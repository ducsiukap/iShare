<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho biến thể M01 — Đăng ký tài khoản bằng Google. -->

# 5. Thiết kế theo module

## 5.1. Đăng ký tài khoản bằng Google

Biến thể **Đăng ký tài khoản bằng Google** (`M01_google-registration`) cho phép **Guest (`ACT-001`)** tạo tài khoản mới qua Google Identity Services (`ACT-004`) mà bỏ qua bước xác minh email bằng magic link: sau khi lấy Google ID token từ `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`), nếu email chưa có tài khoản thì hệ thống trả `SIGNUP_CONSENT_REQUIRED` để mở hộp thoại `GoogleSignupConsentDialog`, chỉ tạo tài khoản (`ACTIVE / USER / EMAIL_VERIFIED`, không mật khẩu iShare, lưu `PolicyConsent`, điền sẵn tên Google) khi người dùng đồng ý rõ ràng và gửi pha 2, rồi đưa sang bước 3 `/register/setup` (`SCR-M01-03`) để hoàn tất `SETUP_COMPLETED`. Khi email Google trùng một tài khoản email đã tồn tại, hệ thống tự liên kết Google không cần xác nhận (`DEC-010`), nâng `NONE → EMAIL_VERIFIED` nếu cần, đồng thời gửi thông báo trong ứng dụng và email bảo mật `GOOGLE_LINKED` qua module `notification`.

- **Yêu cầu gốc:** `FR-M01` v1.10 (`FR-M01-01.02/04/12/13/15`, `FR-M01-03`, `FR-M01-04`, `FR-M01-05`, `FR-M01-15`), `FR-M02` v1.6 (`FR-M02-03/04`), `FR-M07` v1.5 (`FR-M07-04`), `US-M01` (Chờ duyệt: `UC-M01-020`, `UC-M01-004`, `UC-M01-015`, `UC-M01-017`, `UC-M01-018`, `UC-M01-003`, `UC-M01-013`), `SC-M01` (Đang soạn: `SC-M01-001` `E16–E26`, `SC-M01-007` `E68–E79`).
- **Tài liệu thiết kế đầy đủ:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Kết quả phân tích & thiết kế tĩnh](analysis-design.md) · [Chi tiết triển khai](detail.md).

### 5.1.2. Biểu đồ lớp

Ở phía **Client**, hai màn hình `RegisterPage` (`/register`) và `LoginPage` (`/login`) dùng chung bộ thành phần `GoogleLoginButton` (bọc `GoogleButton` kết nối Google Identity Services) và `GoogleSignupConsentDialog` (bọc `Dialog`, `Checkbox`, `Link` tới `/policy`). Hai pha gọi `POST /api/v1/auth/google` đi qua `shared/auth.ts` (`loginWithGoogle(idToken, acceptedPolicyVersionId?)` — cần mở rộng từ skeleton hiện hành để truyền `acceptedPolicyVersionId` và giữ trường `extra` của `SIGNUP_CONSENT_REQUIRED`). Sau khi mở phiên với `nextStep === "SETUP"`, hành trình chuyển sang `AccountSetupPage` dùng chung, nạp sẵn `displayName` lấy từ Google qua `GET /api/v1/me` và cho người dùng sửa. Chi tiết toàn bộ control hiển thị và trạng thái ẩn xem tại [Phân tích & thiết kế tĩnh mục 2.2](analysis-design.md#22-lớp-và-thuộc-tính-phía-client).

[![Biểu đồ lớp Client cho biến thể Đăng ký tài khoản bằng Google](diagrams/client-classes.svg)](diagrams/client-classes.svg)

Ở phía **Server**, điểm vào `POST /api/v1/auth/google` được đặt duy nhất tại `AccountWorkflowController` (`vn.ishare.workflow.controller`, theo `ARCH-001` v0.5 §5.19) thay vì `AuthController`, nhằm điều phối nguyên tử liên module mà vẫn giữ đúng chiều phụ thuộc một chiều từ trên xuống:

- **Điều phối liên module (`workflow`):** `AccountWorkflowServiceImpl` xác thực ID token ngoài giao dịch DB (`AuthServiceImpl.verifyGoogleIdentity` → `GoogleIdTokenVerifier`), sau đó mở một `TransactionTemplate` duy nhất gọi `AuthServiceImpl.authenticateGoogleInTx(...)`; khi nhánh tự liên kết xảy ra (`newlyLinked == true`), workflow gọi ngay `NotificationService.notify(..., GOOGLE_LINKED)` và `EmailQueueService.enqueue(..., GOOGLE_LINKED, null)` trong **cùng giao dịch** để mọi thay đổi cùng commit hoặc cùng rollback; sau commit mới xóa cache `AccountGate` và đẩy SSE `notification.created` / `notification.unread-count` (best-effort).
- **Xử lý nghiệp vụ tài khoản và hồ sơ (`user`):** `AuthServiceImpl` phân tách ba nhánh (tạo mới hai pha `SIGNUP_CONSENT_REQUIRED`, tự liên kết tài khoản email sẵn có, và đăng nhập Google đã liên kết), kiểm `MAINTENANCE_MODE` trước mọi thay đổi dữ liệu (`GAP-SC-M01-003`), miễn `REGISTRATION_PAUSED` cho tài khoản sẵn có (`FR-M01-04.11`), lưu `User(password=null, googleLink=sub, verificationLevel=EMAIL_VERIFIED)` + `PolicyConsent`, và mở `LoginSession` qua `SessionServiceImpl` + `AccessTokenServiceImpl` + `RefreshCookies`. Bước 3 dùng chung `MeController` → `AccountServiceImpl` + `CloudinaryFileStorage`.
- **Phụ thuộc còn chờ cập nhật:** `DB-M01` cần bổ sung chỉ mục duy nhất `lower(users.username)` (`downstream-changes.md` §1.3); `source/frontend/src/shared/auth.ts` cần mở rộng chữ ký `loginWithGoogle` và giữ `extra` trên lỗi; `UserErrorCode` đề xuất bổ sung `REGISTRATION_PAUSED` và `ACCOUNT_DEACTIVATED`.

[![Biểu đồ lớp Server hợp nhất cho biến thể Đăng ký tài khoản bằng Google](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.1.3. Biểu đồ tuần tự

Các sơ đồ dưới đây tóm tắt các thành phần và lời gọi chính của quy trình đăng ký/tự liên kết Google (giữ đầy đủ hai pha đồng ý chính sách, nhánh tự liên kết kèm thông báo/email hàng đợi, kiểm bảo trì và trả về) và nhúng trực tiếp sơ đồ bước 3 dùng chung từ `M01_common`. Chi tiết ánh xạ trường, payload RFC 9457 và các ca lỗi giao dịch xem tại [Chi tiết triển khai](detail.md#thực-thi-theo-thứ-tự-lời-gọi).

#### Client

##### Bước Google — Hai pha đồng ý chính sách và nhánh tự liên kết

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Guest (ACT-001)
    participant Page as RegisterPage / LoginPage
    participant Google as Google Identity (ACT-004)
    participant Dialog as GoogleSignupConsentDialog
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant Server as Server (/api/v1)

    Guest->>Page: Bấm nút Google trên /register hoặc /login
    Page->>Google: Khởi tạo xác thực Google Identity Services
    Google-->>Page: Trả Google idToken đã xác thực
    Page->>Auth: loginWithGoogle(idToken) (pha 1)
    Auth->>Server: POST /api/v1/auth/google { idToken, device }

    alt 409 SIGNUP_CONSENT_REQUIRED - Email mới (E16.4)
        Server-->>Auth: 409 ProblemDetail { email, policyVersionId, policyVersion }
        Auth-->>Page: Ném ApiError (handled locally)
        Page->>Dialog: Mở hộp thoại đồng ý chính sách (SCR-M01-01/04--google-consent)
        opt Guest chọn đọc chính sách (E21)
            Guest->>Dialog: Mở /policy ở tab mới (không ghi đồng ý)
        end
        alt Guest hủy hoặc không đồng ý (E17)
            Guest->>Dialog: Bấm "Hủy" (hoặc báo lỗi dưới checkbox)
            Dialog-->>Page: Đóng hộp thoại, xóa pendingConsent, chưa tạo tài khoản
        else Guest đánh dấu đồng ý và bấm "Tạo tài khoản" (E16.5)
            Guest->>Dialog: Tích checkbox và xác nhận
            Dialog->>Page: onConfirm(policyVersionId)
            Page->>Auth: loginWithGoogle(idToken, policyVersionId) (pha 2)
            Auth->>Server: POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }
            Server-->>Auth: 200 AuthResponse (displayName Google, nextStep="SETUP") + Cookie ISHARE_RT
            Auth-->>Page: applyAuth(res) -> đóng dialog, chuyển /register/setup (E16.6)
        end
    else 200 OK - Tự liên kết email sẵn có hoặc đăng nhập cũ (E20, SC-M01-007 E68)
        Server-->>Auth: 200 AuthResponse (nextStep="SETUP" | null) + Cookie ISHARE_RT
        Auth-->>Page: applyAuth(res) -> chuyển /register/setup hoặc /
    else 403 REGISTRATION_PAUSED / ACCOUNT_DEACTIVATED (E18, E69)
        Server-->>Auth: 403 ProblemDetail
        Auth-->>Page: Hiện InlineAlert tạm dừng hoặc dẫn sang /reactivate
    else 503 MAINTENANCE (E19, E71)
        Server-->>Auth: 503 ProblemDetail { code: "MAINTENANCE" }
        Auth->>Gate: emitGlobal(ApiError)
        Gate-->>Guest: Hiển thị MaintenancePage (SCR-SHARED-03)
    end
```

[![Sơ đồ tuần tự Client tóm tắt cho Đăng ký và tự liên kết bằng Google](diagrams/report-google-client-sequence.svg)](diagrams/report-google-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Guest (ACT-001)` → `RegisterPage / LoginPage` — `Bấm nút Google trên /register hoặc /login`
2. `RegisterPage / LoginPage` → `Google Identity (ACT-004)` — `Khởi tạo xác thực Google Identity Services`
3. `Google Identity (ACT-004)` → `RegisterPage / LoginPage` — `Trả Google idToken đã xác thực`
4. `RegisterPage / LoginPage` → `shared/auth.ts` — `loginWithGoogle(idToken) (pha 1)`
5. `shared/auth.ts` → `Server (/api/v1)` — `POST /api/v1/auth/google { idToken, device }`
6. `Server (/api/v1)` → `shared/auth.ts` — `409 ProblemDetail { email, policyVersionId, policyVersion }` · Nhánh `409 SIGNUP_CONSENT_REQUIRED - Email mới (E16.4)`
7. `shared/auth.ts` → `RegisterPage / LoginPage` — `Ném ApiError (handled locally)`
8. `RegisterPage / LoginPage` → `GoogleSignupConsentDialog` — `Mở hộp thoại đồng ý chính sách (SCR-M01-01/04--google-consent)`
9. `Guest (ACT-001)` → `GoogleSignupConsentDialog` — `Mở /policy ở tab mới (không ghi đồng ý)` · Nhánh `409 SIGNUP_CONSENT_REQUIRED - Email mới (E16.4)` → `Guest chọn đọc chính sách (E21)`
10. `Guest (ACT-001)` → `GoogleSignupConsentDialog` — `Bấm "Hủy" (hoặc báo lỗi dưới checkbox)` · Nhánh `409 SIGNUP_CONSENT_REQUIRED - Email mới (E16.4)` → `Guest hủy hoặc không đồng ý (E17)`
11. `GoogleSignupConsentDialog` → `RegisterPage / LoginPage` — `Đóng hộp thoại, xóa pendingConsent, chưa tạo tài khoản`
12. `Guest (ACT-001)` → `GoogleSignupConsentDialog` — `Tích checkbox và xác nhận` · Nhánh `409 SIGNUP_CONSENT_REQUIRED - Email mới (E16.4)` → `Guest đánh dấu đồng ý và bấm "Tạo tài khoản" (E16.5)`
13. `GoogleSignupConsentDialog` → `RegisterPage / LoginPage` — `onConfirm(policyVersionId)`
14. `RegisterPage / LoginPage` → `shared/auth.ts` — `loginWithGoogle(idToken, policyVersionId) (pha 2)`
15. `shared/auth.ts` → `Server (/api/v1)` — `POST /api/v1/auth/google { idToken, acceptedPolicyVersionId, device }`
16. `Server (/api/v1)` → `shared/auth.ts` — `200 AuthResponse (displayName Google, nextStep="SETUP") + Cookie ISHARE_RT`
17. `shared/auth.ts` → `RegisterPage / LoginPage` — `applyAuth(res) -> đóng dialog, chuyển /register/setup (E16.6)`
18. `Server (/api/v1)` → `shared/auth.ts` — `200 AuthResponse (nextStep="SETUP" | null) + Cookie ISHARE_RT` · Nhánh `200 OK - Tự liên kết email sẵn có hoặc đăng nhập cũ (E20, SC-M01-007 E68)`
19. `shared/auth.ts` → `RegisterPage / LoginPage` — `applyAuth(res) -> chuyển /register/setup hoặc /`
20. `Server (/api/v1)` → `shared/auth.ts` — `403 ProblemDetail` · Nhánh `403 REGISTRATION_PAUSED / ACCOUNT_DEACTIVATED (E18, E69)`
21. `shared/auth.ts` → `RegisterPage / LoginPage` — `Hiện InlineAlert tạm dừng hoặc dẫn sang /reactivate`
22. `Server (/api/v1)` → `shared/auth.ts` — `503 ProblemDetail { code: "MAINTENANCE" }` · Nhánh `503 MAINTENANCE (E19, E71)`
23. `shared/auth.ts` → `AppGate` — `emitGlobal(ApiError)`
24. `AppGate` → `Guest (ACT-001)` — `Hiển thị MaintenancePage (SCR-SHARED-03)`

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

##### `POST /api/v1/auth/google` — Xác thực Google, đồng ý hai pha và tự liên kết liên module

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant WCtrl as AccountWorkflowController
    participant WSvc as AccountWorkflowServiceImpl
    participant AuthSvc as AuthServiceImpl
    participant Verifier as GoogleIdTokenVerifier
    participant UserRepos as User/Consent/Session Repos
    participant Notif as Notification & EmailQueue

    Client->>WCtrl: POST /api/v1/auth/google { idToken, acceptedPolicyVersionId?, device }
    WCtrl->>WSvc: loginWithGoogle(GoogleAuthCommand)
    WSvc->>AuthSvc: verifyGoogleIdentity(idToken) (ngoài TX DB)
    AuthSvc->>Verifier: verify(idToken) (JWKS, aud, email_verified)
    Verifier-->>AuthSvc: GoogleIdentity(sub, email, name) (hoặc 401 UNAUTHENTICATED)

    Note over WSvc: Mở 1 giao dịch DB qua TransactionTemplate
    WSvc->>AuthSvc: authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)
    AuthSvc->>UserRepos: Tìm theo googleLink (sub), nếu chưa có thì tìm theo email

    alt Nhánh A - Email mới (E16-E19)
        alt MAINTENANCE_MODE hoặc REGISTRATION_PAUSED đang bật
            AuthSvc-->>Client: 503 MAINTENANCE / 403 REGISTRATION_PAUSED (no write)
        else Pha 1 - acceptedPolicyVersionId == null (E16.4)
            AuthSvc-->>Client: 409 SIGNUP_CONSENT_REQUIRED { email, policyVersionId, policyVersion } (no write)
        else Pha 2 - có acceptedPolicyVersionId hợp lệ (E16.6)
            AuthSvc->>UserRepos: Lưu User(ACTIVE/USER/EMAIL_VERIFIED, password=null), PolicyConsent, LoginSession
            AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=false)
        end
    else Nhánh B - Trùng email tài khoản email sẵn có (E20, SC-M01-007 E68-E71)
        alt Bảo trì (role != ADMIN) hoặc DEACTIVATED
            AuthSvc-->>Client: 503 MAINTENANCE / 403 ACCOUNT_DEACTIVATED (no write)
        else Hợp lệ (không chịu REGISTRATION_PAUSED)
            AuthSvc->>UserRepos: user.linkGoogle(sub) (NONE -> EMAIL_VERIFIED) và mở LoginSession
            AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=true)
            WSvc->>Notif: Trong cùng TX lưu Notification và xếp NotificationEmail (GOOGLE_LINKED)
            Notif-->>WSvc: SavedNotification
        end
    else Nhánh C - Đã gắn googleLink sẵn
        AuthSvc->>UserRepos: Kiểm cổng trạng thái và mở LoginSession
        AuthSvc-->>WSvc: GoogleAuthOutcome(authSession, newlyLinked=false)
    end

    Note over WSvc: Commit TX DB (lỗi ghi Notification/EmailQueue -> rollback toàn bộ)
    opt newlyLinked == true
        WSvc->>Notif: Sau commit đẩy SSE notification.created và notification.unread-count (best-effort)
    end
    WSvc-->>WCtrl: AuthSessionResult
    WCtrl-->>Client: 200 OK AuthResponse (nextStep="SETUP" | null) + Set-Cookie ISHARE_RT
```

[![Sơ đồ tuần tự Server tóm tắt cho Đăng ký và tự liên kết bằng Google](diagrams/report-google-server-sequence.svg)](diagrams/report-google-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `AccountWorkflowController` — `POST /api/v1/auth/google { idToken, acceptedPolicyVersionId?, device }`
2. `AccountWorkflowController` → `AccountWorkflowServiceImpl` — `loginWithGoogle(GoogleAuthCommand)`
3. `AccountWorkflowServiceImpl` → `AuthServiceImpl` — `verifyGoogleIdentity(idToken) (ngoài TX DB)`
4. `AuthServiceImpl` → `GoogleIdTokenVerifier` — `verify(idToken) (JWKS, aud, email_verified)`
5. `GoogleIdTokenVerifier` → `AuthServiceImpl` — `GoogleIdentity(sub, email, name) (hoặc 401 UNAUTHENTICATED)`
6. `AccountWorkflowServiceImpl` → `AuthServiceImpl` — `authenticateGoogleInTx(identity, acceptedPolicyVersionId, device)`
   - Ngữ cảnh: `Mở 1 giao dịch DB qua TransactionTemplate`
7. `AuthServiceImpl` → `User/Consent/Session Repos` — `Tìm theo googleLink (sub), nếu chưa có thì tìm theo email`
8. `AuthServiceImpl` → `Client` — `503 MAINTENANCE / 403 REGISTRATION_PAUSED (no write)` · Nhánh `Nhánh A - Email mới (E16-E19)` → `MAINTENANCE_MODE hoặc REGISTRATION_PAUSED đang bật`
9. `AuthServiceImpl` → `Client` — `409 SIGNUP_CONSENT_REQUIRED { email, policyVersionId, policyVersion } (no write)` · Nhánh `Nhánh A - Email mới (E16-E19)` → `Pha 1 - acceptedPolicyVersionId == null (E16.4)`
10. `AuthServiceImpl` → `User/Consent/Session Repos` — `Lưu User(ACTIVE/USER/EMAIL_VERIFIED, password=null), PolicyConsent, LoginSession` · Nhánh `Nhánh A - Email mới (E16-E19)` → `Pha 2 - có acceptedPolicyVersionId hợp lệ (E16.6)`
11. `AuthServiceImpl` → `AccountWorkflowServiceImpl` — `GoogleAuthOutcome(authSession, newlyLinked=false)`
12. `AuthServiceImpl` → `Client` — `503 MAINTENANCE / 403 ACCOUNT_DEACTIVATED (no write)` · Nhánh `Nhánh B - Trùng email tài khoản email sẵn có (E20, SC-M01-007 E68-E71)` → `Bảo trì (role != ADMIN) hoặc DEACTIVATED`
13. `AuthServiceImpl` → `User/Consent/Session Repos` — `user.linkGoogle(sub) (NONE -> EMAIL_VERIFIED) và mở LoginSession` · Nhánh `Nhánh B - Trùng email tài khoản email sẵn có (E20, SC-M01-007 E68-E71)` → `Hợp lệ (không chịu REGISTRATION_PAUSED)`
14. `AuthServiceImpl` → `AccountWorkflowServiceImpl` — `GoogleAuthOutcome(authSession, newlyLinked=true)`
15. `AccountWorkflowServiceImpl` → `Notification & EmailQueue` — `Trong cùng TX lưu Notification và xếp NotificationEmail (GOOGLE_LINKED)`
16. `Notification & EmailQueue` → `AccountWorkflowServiceImpl` — `SavedNotification`
17. `AuthServiceImpl` → `User/Consent/Session Repos` — `Kiểm cổng trạng thái và mở LoginSession` · Nhánh `Nhánh C - Đã gắn googleLink sẵn`
18. `AuthServiceImpl` → `AccountWorkflowServiceImpl` — `GoogleAuthOutcome(authSession, newlyLinked=false)`
19. `AccountWorkflowServiceImpl` → `Notification & EmailQueue` — `Sau commit đẩy SSE notification.created và notification.unread-count (best-effort)` · Nhánh `newlyLinked == true`
   - Ngữ cảnh: `Commit TX DB (lỗi ghi Notification/EmailQueue -> rollback toàn bộ)`
20. `AccountWorkflowServiceImpl` → `AccountWorkflowController` — `AuthSessionResult`
21. `AccountWorkflowController` → `Client` — `200 OK AuthResponse (nextStep="SETUP" | null) + Set-Cookie ISHARE_RT`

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
