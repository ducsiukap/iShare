<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh, biến thể đăng ký bằng email. -->

# M01-01 — Đăng ký bằng email: kết quả phân tích và thiết kế tĩnh

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

**Biến thể đã xác nhận.** Guest (ACT-001) mở `/register`, nhập email, mật khẩu và đánh dấu đồng ý, rồi gửi (bước 1). Hệ thống tạo tài khoản ACTIVE/NONE và gửi magic link qua ACT-005. Chủ tài khoản chờ ở SCR-M01-02 và có thể xin gửi lại. Khi mở link còn hạn, tài khoản lên EMAIL_VERIFIED và thiết bị được đăng nhập (bước 2). Chủ tài khoản (ACT-002) hoàn tất bước 3 dùng chung, tài khoản thành SETUP_COMPLETED.

**Vì sao tách khỏi biến thể Google.** Biến thể này có bốn lệnh (register, resend, verify, setup), ghi mật khẩu băm và vòng đời magic link (hạn 1 giờ, dùng một lần, link mới làm link cũ mất hiệu lực, gửi lại cách 60 giây), có tích hợp SMTP và chỉ mở phiên ở bước xác minh.

**Truy vết.** SC-M01-001 M1–M8, E1–E15, E27–E44 · UC-M01-001, 002, 016, 003, 013 (điểm mở rộng EP-REG-POLICY, EP-VERIFY-LINK) · FR-M01-01, FR-M01-02, FR-M01-03, FR-M02-03/04 · BR-M01-01–06, 10, 11, 33, 35, 37, 38. Nguồn và trạng thái duyệt: [phần chung §0](../M01_common/M01-00-common-detail.md#0-danh-sách-luồng-đã-xác-nhận-và-nguồn).

[Detail triển khai](M01-01-email-registration-detail.md) · [Report](M01-01-email-registration.md) · [Phần chung](../M01_common/M01-00-common-detail.md)

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Dùng lại |
|---|---|---|---|
| M1–M3, E1–E7 | SCR-M01-01 Đăng ký bước 1, `/register` | RegistrationForm | Dùng chung với biến thể Google. Biến thể này dùng phần form email. |
| E7.1–E7.3 | SCR-M01-09 trang chính sách (tab mới) | Không thiết kế ở đây | Điểm mở rộng EP-REG-POLICY, [phần chung S2](../M01_common/M01-00-common-detail.md#12-s2--điểm-đọc-chính-sách-ep-reg-policy). |
| M4 → M5, E42–E44 | SCR-M01-02 Chờ xác minh email, `/register/verify` | VerificationScreen (chế độ chờ) | Một lớp biên với chế độ mở link. Hai đường dẫn cùng một trang theo routes.md. |
| M5–M6, E8–E10, E38–E41 | SCR-M01-02, `/verify-email?token=…` (trạng thái expired, error) | VerificationScreen (chế độ mở link) | Như trên. Lỗi link dùng trạng thái `expired` của handoff. |
| M7–M8, E11–E15, E27–E37 | SCR-M01-03 Thiết lập tài khoản | AccountSetupForm | [Phần chung S3](../M01_common/M01-00-common-detail.md#14-s3--bước-3-thiết-lập-tài-khoản). |

### 1.2 Đầu vào, đầu ra và nút gửi

| SC, US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| M2, FR-M01-01.13, FR-M01-01.15 | RegistrationForm | Chỉ báo bước, tiêu đề | `out` | Bước 1/3. Không có ô tuổi hay ngày sinh. |
| M3, FR-M01-01.01/07 | RegistrationForm | Email | `in` | Địa chỉ email. Gửi vào A02. |
| M3, FR-M01-01.10/11, BR-M01-35 | RegistrationForm | Mật khẩu | `in` | 8–64 ký tự, nhận mọi ký tự, không tự cắt khoảng trắng. Một ô, không có ô nhập lại (GAP-SC-M01-001). |
| M2–M3, FR-M01-01.13, FR-M01-01.04 | RegistrationForm | Ô đồng ý và liên kết chính sách | `in`, `sub` | Câu đồng ý cố định. Liên kết mở trang chính sách. Phiên bản hiện hành lấy từ A01. |
| M3 | RegistrationForm | Tạo tài khoản | `sub` | Gọi A02. |
| E1–E6 | RegistrationForm | Lỗi theo ô, banner | `out` | Lỗi định dạng hoặc độ dài, chưa đồng ý, email đã có tài khoản (kèm lối Đăng nhập, Quên mật khẩu), tạm dừng đăng ký, bảo trì. |
| M4–M5, E42–E44 | VerificationScreen | Email đang chờ, hướng dẫn, hạn 1 giờ | `out` | Email lấy từ kết quả A02. |
| E8–E9, E42–E44, FR-M01-02.04/05 | VerificationScreen | Gửi lại email | `sub`, `out` | Gọi A03. Hiện kết quả gửi, lỗi chưa đủ 60 giây, lỗi gửi. |
| M5–M6, E8–E10, E38–E41 | VerificationScreen | Trạng thái link | `out`, `sub` | Đang xác minh, hết hạn, bị thay, đã dùng (kèm lối sang đăng nhập), không hợp lệ. Mở link gọi A04. |
| M7–M8 | AccountSetupForm | Toàn bộ form bước 3 | `in`, `out`, `sub` | Xem phần chung S3. Gọi A07. |

### 1.3 Thao tác và owner

| Mã và thao tác logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A01 `loadCurrentPolicy` (chung) | Mở RegistrationForm | — | Phiên bản chính sách hiện hành (id, số phiên bản) | Trả về `PolicyVersion`, nên lớp này sở hữu truy vấn "bản mới nhất" (BR-M01-44). |
| A02 `registerWithEmail` | Bấm Tạo tài khoản | email, mật khẩu, ID phiên bản đã đồng ý | User mới ACTIVE/NONE/USER. PolicyConsent mới. MagicLink xác minh mới. Email đã gửi (sau khi lưu). | Trả về `User` mới: User sở hữu factory và giá trị khởi tạo. Use case EmailRegistration điều phối công tắc, kiểm email trùng, ghi PolicyConsent, MagicLink và gửi email. |
| A03 `resendVerification` | Bấm Gửi lại email | email từ A02 hoặc từ lỗi link (A04) | MagicLink mới, link xác minh cũ mất hiệu lực. Email đã gửi trong cùng giao dịch. | Trả về `MagicLink` mới: MagicLink sở hữu cách phát và hiệu lực (BR-M01-38). Quy tắc 60 giây dựa trên `sentAt` của link mới nhất (BR-M01-11). Use case kiểm mức NONE và điều phối gửi. |
| A04 `verifyEmail` | Mở magic link | token trong URL, thông tin thiết bị | MagicLink đã dùng. User EMAIL_VERIFIED. LoginSession mới. | Input là MagicLink: MagicLink sở hữu bất biến hết hạn và dùng một lần. User sở hữu chuyển NONE → EMAIL_VERIFIED. Use case điều phối mở phiên (S4). |
| A07 `completeSetup` (chung) | Bấm Hoàn tất | Xem phần chung | User SETUP_COMPLETED, Profile | [Phần chung §1.4.1](../M01_common/M01-00-common-detail.md#141-phân-tích). |

### 1.4 Sơ đồ lớp logic

Biến thể dùng [sơ đồ phân tích chuẩn của phần chung](../M01_common/M01-00-common-detail.md#21-sơ-đồ-lớp-phân-tích-chuẩn). Lớp điều khiển `EmailRegistration` sở hữu A02–A04. `RegisterAccount` sở hữu A01, A07.

[![Sơ đồ lớp phân tích dùng chung](../M01_common/diagrams/M01-00-analysis-classes.svg)](../M01_common/diagrams/M01-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

- **SCR-M01-01 (`RegisterPage`, `/register`, guard `guest`, `CenterLayout`).** Thứ tự: `StepIndicator`, tiêu đề "Tạo tài khoản iShare" và câu phụ, khối `GoogleLoginButton` (biến thể M01-02), dòng phân cách "hoặc", `TextField` Email, `TextField` Mật khẩu (biến thể mật khẩu, có nút Hiện/Ẩn, `autocomplete="new-password"` theo QA-F-04) kèm gợi ý "8–64 ký tự, dùng được khoảng trắng và chữ có dấu", `Checkbox` đồng ý chứa `Link` "Điều khoản và Chính sách quyền riêng tư", nút Tạo tài khoản, dòng "Đã có tài khoản? Đăng nhập". Trạng thái handoff: `default`, `validation` (lỗi dưới ô), `error` (banner "Email này đã có tài khoản" với hai nút Đăng nhập, Quên mật khẩu), `paused` (banner "iShare đang tạm dừng đăng ký…"). Bọc nội dung bằng `main` (QA-F-06).
- **SCR-M01-02 (`VerifyEmailPage`).** `StepIndicator` (bước 1 xong), tiêu đề "Kiểm tra email của bạn", câu có email, "Liên kết có hạn 1 giờ", nút Gửi lại email. Trạng thái `expired` (link hết hạn hoặc bị thay), `error` ("Hệ thống đang bận…"). Thiết kế bỏ link **"Đổi email"** của canvas vì FR và SC không có hành vi này (quyết định D1). Cần ghi lại cho bàn giao UI. Chế độ mở link hiện trạng thái đang xác minh, rồi chuyển trang khi thành công.
- **SCR-M01-03.** Xem [phần chung](../M01_common/M01-00-common-detail.md#142-thiết-kế-tĩnh).

### 2.2 Lớp client cụ thể và thuộc tính

| Lớp biên và trang | Thành phần tường minh, kiểu | Dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích |
|---|---|---|---|
| RegistrationForm → `RegisterPage` | `StepIndicator steps current=0` | Cố định | — |
| `RegisterPage` | `TextField` email (`type="email"`, `autocomplete="email"`, `error?: string`) | `form.email`, lỗi từ `fieldErrors.email` | `onChange` cập nhật `form.email`, xóa lỗi ô. |
| `RegisterPage` | `TextField` password (biến thể mật khẩu, `error?`) | `form.password`, không trim | `onChange`. |
| `RegisterPage` | `Checkbox` consent (`checked: boolean`, `error?`) chứa `Link to="/policy" target="_blank"` | `form.consent`. Tắt khi chưa tải được `policy`. | `onChange(checked)`. Liên kết mở tab mới (S2). |
| `RegisterPage` | `Button` Tạo tài khoản (`loading`) | `registerMutation.isPending` | `onSubmit` → `submitRegister()`. |
| `RegisterPage` | `Alert` banner (`variant`) | `banner` ∈ `EMAIL_TAKEN`, `REGISTRATION_PAUSED`, `GENERIC` | Nút Đăng nhập (`/login`), Quên mật khẩu (`/forgot-password`) khi `EMAIL_TAKEN`. |
| VerificationScreen → `VerifyEmailPage` | `StepIndicator current=1` | Cố định | — |
| `VerifyEmailPage` | Văn bản email (`outPendingEmail`) | `pendingEmail`. Không có email (mở trực tiếp `/register/verify` ở tab khác) thì ẩn câu và nút Gửi lại, hiện lối Đăng nhập. | — |
| `VerifyEmailPage` | `Alert` trạng thái link | `linkState` ∈ `verifying`, `expired`, `superseded`, `used`, `invalid`, `resent`, `sendError`, `tooSoon` | `used`: link Đăng nhập. `expired`, `superseded`: nút Gửi lại. |
| `VerifyEmailPage` | `Button` Gửi lại email (`loading`, `disabled`) | Hiện khi có `pendingEmail` và chưa xác minh. Khóa khi đang gửi. | `onClick` → `resend()`. |

| Owner | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật hoặc reset | Nơi dùng |
|---|---|---|---|---|
| `RegisterPage` | `form: RegisterForm { email: string; password: string; consent: boolean }` | Rỗng, `consent = false` | `onChange` của từng ô. Giữ khi lỗi. `POLICY_VERSION_CHANGED` đặt `consent = false`. | Payload A02. |
| `RegisterPage` | `policy: CurrentPolicy { id: number; version: string } \| undefined` | `useCurrentPolicy()` → `GET /policies/current` | Refetch khi `POLICY_VERSION_CHANGED` | `acceptedPolicyVersionId = policy.id` khi `consent = true`. |
| `RegisterPage` | `fieldErrors: FieldErrorMap`, `banner: RegisterBanner \| null` | `{}`, `null` | Từ lỗi kiểm ở client (email rỗng hoặc sai dạng, mật khẩu ngoài 8–64, chưa đồng ý) và từ `ApiError` | Thuộc tính `error` của ô, `Alert`. |
| `VerifyEmailPage` | `mode: 'pending' \| 'link'` | Có query `token` thì `link`, không có thì `pending` | — | Chọn hành vi khi mount. |
| `VerifyEmailPage` | `token: string \| null` | `useSearchParams().get('token')` | — | A04. |
| `VerifyEmailPage` | `pendingEmail: string \| null` | `location.state.email`, nếu không có thì đọc `sessionStorage["ishare.registerEmail"]` (try/catch) | Đặt từ `ApiError.extra.email` khi link `expired`/`superseded` | Hiển thị và A03. |
| `VerifyEmailPage` | `linkState: LinkState`, `retryAfterSeconds: number \| null` | `verifying` (chế độ link) hoặc `idle` | Theo kết quả A03/A04. `tooSoon` lấy `extra.retryAfterSeconds`. | `Alert`, khóa nút Gửi lại tới khi hết thời gian chờ. |
| `VerifyEmailPage` | `verifyStarted: useRef<boolean>` | `false` | Đặt `true` trước khi gọi A04 | Chặn gọi A04 hai lần (StrictMode, render lại), vì link chỉ dùng một lần. |

### 2.3 Lớp server, hàm và truy cập dữ liệu

| Module, package, layer | Lớp hoặc hợp đồng, lớp triển khai | Trách nhiệm |
|---|---|---|
| user · `vn.ishare.user.controller` | `AuthController`, `PolicyController`, `RefreshCookies`, DTO `RegisterRequest`, `RegisterResponse`, `ResendVerificationRequest`, `ResendResponse`, `VerifyEmailRequest`, `AuthResponse` | Nhận HTTP, kiểm dạng (Bean Validation), ánh xạ DTO ↔ command/result, đặt cookie refresh. |
| user · `vn.ishare.user.service.interfaces` / `impl` | `AuthService` → `AuthServiceImpl`; `EmailVerificationService` → `EmailVerificationServiceImpl`; `PolicyService` → `PolicyServiceImpl`; `SessionService` → `SessionServiceImpl`; `AccessTokenService` → `AccessTokenServiceImpl` | Use case bước 1, gửi lại, xác minh, chính sách, phiên. |
| user · `vn.ishare.user.service` | `TokenHasher`, `SignupGuard` *(đề xuất)*, `UserErrorCode`, `PasswordEncoder` (bean Argon2id) | Băm token, kiểm công tắc tạo tài khoản, mã lỗi, băm mật khẩu. |
| user · `vn.ishare.user.repository` | `UserRepository`, `MagicLinkRepository`, `PolicyVersionRepository`, `PolicyConsentRepository`, `LoginSessionRepository` (Spring Data JPA) | Đọc, khóa và lưu (vai trò DAO). |
| user · `vn.ishare.user.entity` | `User`, `MagicLink`, `PolicyVersion`, `PolicyConsent`, `LoginSession`, `VerificationLevel`, `MagicLinkPurpose` | Trạng thái và bất biến. |
| common | `FeatureSwitchService`, `SmtpMailGateway`, `BusinessException`, `RequestGateFilter`, `Clock` | Công tắc, gửi SMTP, lỗi, cổng, thời gian. |

| Phân tích | Lớp khai báo và hàm | Input có kiểu và nguồn | Output có kiểu | Mục đích, caller, lỗi và ghi |
|---|---|---|---|---|
| A01 | `PolicyController.current()` → `PolicyService.current(): PolicyVersion` → `PolicyVersionRepository.findTopByOrderByReleasedAtDesc(): Optional<PolicyVersion>` | — | `200 CurrentPolicyResponse { id, version, releasedAt }` | Đọc công khai. |
| A02 HTTP | `AuthController.register(@Valid RegisterRequest req): ResponseEntity<RegisterResponse>` | Body `{ email, password, acceptedPolicyVersionId }` | `201 { email, nextStep: "VERIFY_EMAIL", emailSent }` | `POST /api/v1/auth/register`. Thiếu hoặc sai dạng thì `400 VALIDATION_FAILED`. |
| A02 | `AuthService.register(RegisterCommand cmd): RegisterResult` → `AuthServiceImpl` | `RegisterCommand(String email, String rawPassword, Long acceptedPolicyVersionId)`. Email đã trim và đổi chữ thường. | `RegisterResult(long userId, String email, boolean emailSent)` | Không `@Transactional` ở điểm vào. Ghi trong `TransactionTemplate`, gửi email sau commit (GAP-SC-M01-008). |
| A02 | `SignupGuard.assertSignupOpen(): void` | — | — | `503 MAINTENANCE`, `403 REGISTRATION_PAUSED`. Xem S1. |
| A02 | `PolicyService.requireCurrent(long acceptedPolicyVersionId): PolicyVersion` | ID từ request | Bản hiện hành | `409 POLICY_VERSION_CHANGED`. |
| A02 | `UserRepository.existsByEmailIgnoreCase(String email): boolean` | email | `true` nếu email đã thuộc tài khoản (tài khoản DELETED có `email = null`) | `409 EMAIL_TAKEN` (FR-M01-01.06). Unique index trên `users.email` chặn đua ghi. |
| A02 | `PasswordEncoder.encode(CharSequence raw): String` | Mật khẩu gốc | Chuỗi băm Argon2id | Không dùng BCrypt vì BCrypt bỏ qua phần sau 72 byte, trong khi 64 ký tự có dấu có thể dài tới 192 byte UTF-8. |
| A02 | `User.registerWithEmail(String email, String passwordHash, Instant now): User` | Đã kiểm | User mới | `role = USER`, `status = ACTIVE`, `verificationLevel = NONE`, `createdAt = now`, `isRoot = false`, `totalPoints = 0`. |
| A02 | `UserRepository.save(User)`; `PolicyService.recordConsent(User, PolicyVersion, Instant): PolicyConsent` | — | — | Ghi `users`, `policy_consents`. |
| A02/A03 | `EmailVerificationService.issueLink(User user, Instant now): IssuedLink` | User đã lưu, `now` | `IssuedLink(String rawToken, Instant sentAt)` | `Propagation.MANDATORY`. Gọi `MagicLinkRepository.invalidateActive(userId, EMAIL_VERIFICATION)`, `TokenHasher.newOpaqueToken()`, `hash`, `MagicLink.issue(...)`, `save`. |
| A02/A03 | `EmailVerificationService.sendLinkEmail(String email, String rawToken): void` | email, token gốc | — | Dựng URL `{frontendBaseUrl}/verify-email?token={raw}`, gọi `SmtpMailGateway.send(to, subject, text)`. Lỗi thì ném `EmailDeliveryException` *(đề xuất)*. |
| A03 HTTP | `AuthController.resendVerification(@Valid ResendVerificationRequest req): ResendResponse` | Body `{ email }` | `200 { email, sentAt, retryAfterSeconds: 60 }` | `POST /api/v1/auth/register/resend`. |
| A03 | `EmailVerificationService.resend(String email): ResendResult` → `@Transactional` | email | `ResendResult(String email, Instant sentAt)` | `409 VERIFICATION_NOT_PENDING`, `429 RESEND_TOO_SOON` (+`retryAfterSeconds`), `503 EMAIL_SEND_FAILED`. Gửi email trong giao dịch. |
| A03 | `UserRepository.findByEmailIgnoreCaseForUpdate(String email): Optional<User>` | email | User đã khóa | Tuần tự hóa các lần gửi lại và xác minh của cùng tài khoản. |
| A03 | `MagicLinkRepository.findTopByUserIdAndPurposeOrderBySentAtDesc(long userId, MagicLinkPurpose purpose): Optional<MagicLink>` | userId, EMAIL_VERIFICATION | Link mới nhất | Tính `now - sentAt < 60 giây`. |
| A03 | `MagicLinkRepository.invalidateActive(long userId, MagicLinkPurpose purpose): int` (`@Modifying` JPQL `update MagicLink m set m.isUsed = true where m.user.id = :userId and m.purpose = :purpose and m.isUsed = false`) | — | Số dòng đổi | Link cũ mất hiệu lực (FR-M01-02.07). |
| A04 HTTP | `AuthController.verifyEmail(@Valid VerifyEmailRequest req): ResponseEntity<AuthResponse>` | Body `{ token, device }` | `200 AuthResponse` + `Set-Cookie ISHARE_RT` | `POST /api/v1/auth/verify-email`. |
| A04 | `EmailVerificationService.verify(String rawToken, String device): AuthResult` → `@Transactional` | Token gốc, thiết bị | `AuthResult(UserSummary user, IssuedSession session, NextStep nextStep)` | `404 MAGIC_LINK_INVALID`, `409 MAGIC_LINK_USED`, `409 MAGIC_LINK_SUPERSEDED` (+`email`), `409 MAGIC_LINK_EXPIRED` (+`email`). |
| A04 | `MagicLinkRepository.findUserIdByTokenAndPurpose(String tokenHash, MagicLinkPurpose purpose): Optional<Long>` | Hash | userId | Chỉ lấy ID, chưa nạp entity link, để khóa User trước. |
| A04 | `UserRepository.findByIdForUpdate(long id)`; `MagicLinkRepository.findByTokenAndPurpose(String tokenHash, MagicLinkPurpose purpose): Optional<MagicLink>` | — | User đã khóa, MagicLink | Thứ tự khóa User trước link, giống A03, để tránh deadlock. |
| A04 | `MagicLink.isExpired(Instant now): boolean`, `MagicLink.markUsed(): void`, `User.verifyEmail(): void` | `now` | — | Hết hạn khi `now > sentAt + 1 giờ` (GAP-SC-M01-004). `markUsed` gán `isUsed = true`. `verifyEmail` đổi NONE → EMAIL_VERIFIED. |
| A04 | `SessionService.open(User, String, Instant): IssuedSession` | — | — | S4. |
| A07 | Xem [phần chung §1.4.2](../M01_common/M01-00-common-detail.md#142-thiết-kế-tĩnh) | | | |

### 2.4 Thực thể và sơ đồ

| Thực thể (CD-M01 / DB-M01) | Trường dùng trong biến thể | Hàm thực thể *(đề xuất)* |
|---|---|---|
| `User` · `users` | `id`, `email` (lưu chữ thường, unique), `password` (băm), `role`, `status`, `verificationLevel`, `createdAt`, `isRoot`, `totalPoints`, `magicLinks`, `policyConsents`, `loginSessions` | `registerWithEmail`, `verifyEmail`, `completeSetup` |
| `MagicLink` · `magic_links` | `id`, `user` (`@ManyToOne`, FK `user_id`), `purpose`, `token` (lưu hash), `sentAt`, `isUsed`. `expiresAt` là dẫn xuất, không có cột. | `issue(User, MagicLinkPurpose, String tokenHash, Instant now)`, `isExpired(Instant now)`, `markUsed()` |
| `PolicyVersion` · `policy_versions` | `id`, `version`, `releasedAt` | — |
| `PolicyConsent` · `policy_consents` | `id`, `user`, `policyVersion`, `agreedAt` | `of(User, PolicyVersion, Instant)` |
| `LoginSession` · `login_sessions` | `id`, `user`, `device`, `accessExpiresAt`, `refreshToken` (hash), `refreshExpiresAt` | `open(User, String device, String refreshHash, Instant now)` |
| `Profile` · `profiles` | Xem phần chung S3 | `createForSetup`, `applySetup` |

Sơ đồ lớp client chuẩn nằm ở [phần chung §2.2](../M01_common/M01-00-common-detail.md#22-sơ-đồ-lớp-client-chuẩn). Sơ đồ lớp server hợp nhất của biến thể nằm ở [detail §2](M01-01-email-registration-detail.md#2-sơ-đồ-lớp).

**Giả định theo GAP của SC.** GAP-SC-M01-001: không có ô nhập lại mật khẩu, căn cứ FR-M01-01 và canvas SCR-M01-01. GAP-SC-M01-002: phiên mở khi xác minh (ARCH-001 §8.1). GAP-SC-M01-004: còn hiệu lực khi `now ≤ sentAt + 1 giờ`. GAP-SC-M01-008: bước 1 gửi sau commit, gửi lại gửi trong giao dịch (đã xác nhận). Chi tiết ở [detail §5](M01-01-email-registration-detail.md#5-kiểm-tra-gap-và-quyết-định-còn-mở).
