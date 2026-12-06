<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh, biến thể đăng ký bằng Google. -->

# M01-02 — Đăng ký bằng Google: kết quả phân tích và thiết kế tĩnh

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

**Biến thể đã xác nhận.** Guest (ACT-001) bấm "Tiếp tục với Google" trên SCR-M01-01, hoặc trên SCR-M01-04 khi email Google chưa có tài khoản (SC-M01-007 E56). Google Identity (ACT-004) trả ID token. Hệ thống thấy email chưa thuộc tài khoản nào thì yêu cầu đồng ý chính sách. Guest đánh dấu đồng ý. Hệ thống tạo tài khoản Google ACTIVE/EMAIL_VERIFIED/USER không có mật khẩu, lưu đồng ý, đăng nhập thiết bị và mở bước 3 với display_name điền sẵn từ Google. Chủ tài khoản (ACT-002) hoàn tất bước 3 dùng chung.

**Vì sao tách khỏi biến thể email.** Danh tính đến từ hệ thống ngoài. Endpoint `POST /auth/google` dùng chung với đăng nhập Google và chạy hai pha (quyết định C1): pha đầu không có đồng ý thì từ chối với `SIGNUP_CONSENT_REQUIRED` và không ghi gì, pha sau gửi lại cùng ID token kèm đồng ý. Biến thể không có mật khẩu, magic link hay bước 2. Phiên mở ngay khi tạo tài khoản. Email đã có tài khoản thì chuyển sang hành trình đăng nhập (E20, END:HANDED_OFF).

**Truy vết.** SC-M01-001 E16–E26 · UC-M01-004, 003, 013 · FR-M01-04.01/02/03/07/10/12/13, FR-M01-01.02/04/12/13/15, FR-M01-03 · BR-M01-01, 03, 08, 33, 37. Nguồn và trạng thái duyệt: [phần chung §0](../M01_common/M01-00-common-detail.md#0-danh-sách-luồng-đã-xác-nhận-và-nguồn).

[Detail triển khai](M01-02-google-registration-detail.md) · [Report](M01-02-google-registration.md) · [Phần chung](../M01_common/M01-00-common-detail.md)

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Dùng lại |
|---|---|---|---|
| E16.1 | SCR-M01-01 (`/register`), nút Google. Có thể vào từ SCR-M01-04 (`/login`). | RegistrationForm | Dùng chung form với biến thể email. Biến thể này dùng phần nút Google. Trên `/login` là lớp biên đăng nhập, cùng thành phần Google. |
| E16.2–E16.3 | Cửa sổ của Google Identity Services | Ngoài hệ thống (ACT-004) | — |
| E16.4–E16.5, E17, E21 | Hộp thoại đồng ý khi tạo bằng Google | GoogleConsentDialog | Mới, dựng từ `Dialog`, `Checkbox`, `Link`, `Button` của UI-KIT. Handoff chưa có màn hình này (D2). |
| E21.5 | SCR-M01-09 (tab mới) | Không thiết kế ở đây | EP-REG-POLICY, [S2](../M01_common/M01-00-common-detail.md#12-s2--điểm-đọc-chính-sách-ep-reg-policy). |
| E16.6–E16.8, E22–E26 | SCR-M01-03 với tên Google điền sẵn | AccountSetupForm | [S3](../M01_common/M01-00-common-detail.md#14-s3--bước-3-thiết-lập-tài-khoản). |

### 1.2 Đầu vào, đầu ra và nút gửi

| SC, US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| E16.1, FR-M01-04.01 | RegistrationForm | Tiếp tục với Google | `sub` | Mở Google Identity, nhận ID token, gọi A05. |
| GAP-SC-M01-007 | RegistrationForm | Lỗi Google | `out` | Hủy hoặc lỗi ở Google: báo lỗi, ở lại trang, không gọi server. |
| E18, E19 | RegistrationForm | Banner | `out` | Tạm dừng đăng ký (trạng thái `paused`), bảo trì (trang bảo trì). |
| E16.4, FR-M01-04.12, FR-M01-01.13 | GoogleConsentDialog | Email và tên Google | `out` | Lấy từ phản hồi của A05. |
| E16.4–E16.5, FR-M01-04.12, FR-M01-01.04 | GoogleConsentDialog | Ô đồng ý và liên kết chính sách | `in`, `sub` | Câu đồng ý như FR-M01-01.13, phiên bản chính sách lấy từ phản hồi của A05. |
| E16.5 | GoogleConsentDialog | Tạo tài khoản | `sub` | Chỉ bấm được khi đã đánh dấu. Gọi A06. |
| E17, FR-M01-04.07 | GoogleConsentDialog | Hủy | `sub` | Đóng hộp thoại. Không có tài khoản nào được tạo. |
| E18–E19 | GoogleConsentDialog | Lỗi | `out` | Lỗi của A06 (tạm dừng, đổi phiên bản, ID token hết hạn). |
| E16.6–E16.8 | AccountSetupForm | display_name điền sẵn, username | `in`, `out` | Xem S3. Gọi A07. |

### 1.3 Thao tác và owner

| Mã và thao tác logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A05 `identifyGoogleUser` | Google trả ID token | ID token, thiết bị | Không có tài khoản cùng email: yêu cầu đồng ý (email, tên Google, phiên bản hiện hành), không ghi gì. Có tài khoản: chuyển sang hành trình đăng nhập. | Danh tính Google là dữ kiện ngoài. Tra cứu trả về `User` theo `googleLink` hoặc `email`, nên `User` sở hữu tiêu chí khớp (BR-M01-04, BR-M01-09). Use case GoogleRegistration quyết định nhánh. |
| A06 `signUpWithGoogle` | Bấm Tạo tài khoản trong hộp thoại | Cùng ID token, ID phiên bản đã đồng ý, thiết bị | User mới ACTIVE/EMAIL_VERIFIED/USER, có `googleLink`, không có mật khẩu. PolicyConsent. LoginSession. Tên Google để điền sẵn. | Trả về `User` mới: User sở hữu factory (BR-M01-08). Use case điều phối S1 (công tắc, chính sách), lưu PolicyConsent và mở phiên (S4). |
| A01 `loadCurrentPolicy`, A07 `completeSetup` | Dùng chung | — | — | [Phần chung](../M01_common/M01-00-common-detail.md#141-phân-tích). Ở biến thể này, phiên bản cho hộp thoại đi kèm phản hồi của A05, không cần gọi A01 riêng. |

### 1.4 Sơ đồ lớp logic

Biến thể dùng [sơ đồ phân tích chuẩn](../M01_common/M01-00-common-detail.md#21-sơ-đồ-lớp-phân-tích-chuẩn). Lớp điều khiển `GoogleRegistration` sở hữu A05–A06. Lớp biên `GoogleConsentDialog` chỉ có ở biến thể này.

[![Sơ đồ lớp phân tích dùng chung](../M01_common/diagrams/M01-00-analysis-classes.svg)](../M01_common/diagrams/M01-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục

- **SCR-M01-01.** Như biến thể email ([phân tích–thiết kế email §2.1](../M01_email-registration/M01-01-email-registration-analysis-design.md#21-bố-cục-màn-hình)). Khối `GoogleLoginButton` đặt trên form email, nhãn "Tiếp tục với Google" (UI-KIT GoogleButton). Nếu dùng nút do Google Identity Services cung cấp thì dùng nút đó thay cho component, theo ghi chú của UI-KIT.
- **GoogleSignupConsentDialog (mới, chưa có trong handoff, D2).** `Dialog` tiêu đề "Tạo tài khoản iShare bằng Google". Thân gồm câu "Tài khoản Google: {email}", `Checkbox` với đúng câu đồng ý của FR-M01-01.13 có `Link` tới `/policy` (tab mới), và vùng lỗi. Chân có nút chính "Tạo tài khoản" (khóa khi chưa đánh dấu hoặc đang gửi) và nút phụ "Hủy". Không hỏi tuổi (FR-M01-01.15).
- **SCR-M01-03.** Như [S3](../M01_common/M01-00-common-detail.md#142-thiết-kế-tĩnh), với `form.displayName` khởi tạo bằng tên Google.

### 2.2 Lớp client cụ thể và thuộc tính

| Lớp biên và lớp cụ thể | Thành phần tường minh, kiểu | Dữ liệu và điều kiện | Sự kiện, callback và đích |
|---|---|---|---|
| RegistrationForm → `RegisterPage` chứa `GoogleLoginButton` | `GoogleLoginButton` (props `onSignedIn: (res: AuthResponse) => void`, `onError: (code: string) => void`) | Luôn hiện. | `onSignedIn` → `RegisterPage.handleGoogleSignedIn(res)`: `nextStep === 'SETUP'` và có `prefill` thì ghi `sessionStorage["ishare.setupPrefill"]` rồi điều hướng `/register/setup`. Ngược lại theo `nextStep` (nhánh đăng nhập). `onError('REGISTRATION_PAUSED')` → `banner = paused`. |
| `GoogleLoginButton` | `GoogleButton` (`busy: boolean`, `onClick`) | `busy` khi đang lấy token hoặc gửi pha đầu. | `onClick` → `requestIdToken()`. |
| `GoogleLoginButton` | `Alert` lỗi Google (`outGoogleError`) | Hủy, lỗi Google, `GOOGLE_TOKEN_INVALID`. | — |
| GoogleConsentDialog → `GoogleSignupConsentDialog` | `Dialog open`, văn bản `prompt.email`, `prompt.googleName` | Mở khi `GoogleLoginButton.dialogOpen`. | `onClose` = Hủy. |
| `GoogleSignupConsentDialog` | `Checkbox` (`checked`), `Link to="/policy" target="_blank"` | Câu FR-M01-01.13. Chưa đánh dấu khi mở. | `onChange(checked)`. |
| `GoogleSignupConsentDialog` | `Button` Tạo tài khoản (`loading = busy`, `disabled = !checked`), `Button` Hủy | — | `onConfirm()` → `GoogleLoginButton.confirmConsent()`. `onCancel()` đóng hộp thoại, xóa `idToken` và `prompt`. |
| `GoogleSignupConsentDialog` | Vùng lỗi (`error?: string`) | `dialogError` | — |

| Owner | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật hoặc reset | Nơi dùng |
|---|---|---|---|---|
| `GoogleLoginButton` | `busy: boolean` | `false` | `true` trước `requestIdToken`, `false` trong `finally` | Khóa nút, tránh gửi lặp. |
| `GoogleLoginButton` | `idToken: string \| null` | `null` | Gán từ `googleIdentity.requestIdToken()`. Xóa khi Hủy, khi thành công, khi `GOOGLE_TOKEN_INVALID`. | Pha 2 gửi lại đúng token này. |
| `GoogleLoginButton` | `prompt: SignupConsentPrompt \| null { email; googleName; policyVersionId; policyVersion }` | `null` | Gán từ `AuthError.extra` của `SIGNUP_CONSENT_REQUIRED`. Cập nhật `policyVersionId` khi `POLICY_VERSION_CHANGED` (đọc lại `GET /policies/current`). | Nội dung hộp thoại, `acceptedPolicyVersionId` của pha 2. |
| `GoogleLoginButton` | `dialogOpen: boolean`, `dialogError: string \| null` | `false`, `null` | Mở khi có `prompt`. Lỗi pha 2 giữ hộp thoại mở, trừ `REGISTRATION_PAUSED` (đóng và báo lên trang). | Hộp thoại. |
| `GoogleSignupConsentDialog` | `checked: boolean` | `false` mỗi lần mở | `onChange` | Khóa nút Tạo tài khoản. |
| `AccountSetupPage` | `prefillDisplayName: string \| null` | `sessionStorage["ishare.setupPrefill"]` | Xóa khi bước 3 thành công | Giá trị đầu của ô tên hiển thị (FR-M01-04.02). |
| `SharedAuth` (`shared/auth.ts`) | `AuthError.extra: Record<string, unknown>` *(đề xuất)* | Từ body problem+json | — | Đọc `email`, `googleName`, `policyVersionId`, `policyVersion`. |

Hàm client: `shared/auth.ts::loginWithGoogle(idToken: string, acceptedPolicyVersionId?: number): Promise<AuthResponse>` gửi `{ idToken, device, acceptedPolicyVersionId }`, rồi `applyAuth(res)` khi 200/201. `shared/googleIdentity.ts::requestIdToken(): Promise<string>` *(đề xuất)* bọc Google Identity Services (`google.accounts.id.initialize` với `client_id` từ cấu hình, nhận `credential`), reject khi người dùng hủy hoặc Google lỗi.

### 2.3 Lớp server, hàm và truy cập dữ liệu

| Module, package, layer | Lớp hoặc hợp đồng, lớp triển khai | Trách nhiệm |
|---|---|---|
| workflow · `vn.ishare.workflow.controller` | `AccountWorkflowController`, DTO `GoogleAuthRequest` | Điểm vào duy nhất của `POST /auth/google` (ARCH-001 §5.19, một handler cho mỗi method/path). Đặt cookie qua `RefreshCookies`. |
| workflow · `vn.ishare.workflow.service.interfaces` / `impl` | `AccountWorkflowService` → `AccountWorkflowServiceImpl` | Không `@Transactional`. Kiểm ID token ngoài giao dịch, gọi `AuthService.signInWithGoogle`. Nhánh liên kết thì gọi thông báo (ngoài phạm vi, SC-M01-007). |
| user · `vn.ishare.user.service.interfaces` / `impl` | `AuthService` → `AuthServiceImpl`; `PolicyService`; `SessionService`; `AccessTokenService` | Quyết định nhánh, tạo tài khoản Google, lưu đồng ý, mở phiên. |
| user · `vn.ishare.user.service` | `GoogleIdTokenVerifier`, `SignupGuard` *(đề xuất)*, `TokenHasher` | Kiểm ID token (JWKS, `aud`, `exp`, `email_verified`), kiểm công tắc, băm token. |
| user · `vn.ishare.user.repository` / `entity` | `UserRepository`, `PolicyVersionRepository`, `PolicyConsentRepository`, `LoginSessionRepository`; `User`, `PolicyVersion`, `PolicyConsent`, `LoginSession` | Dữ liệu. |
| common | `FeatureSwitchService`, `BusinessException`, `Clock` | — |

| Phân tích | Lớp khai báo và hàm | Input có kiểu và nguồn | Output có kiểu | Mục đích, caller, lỗi và ghi |
|---|---|---|---|---|
| A05/A06 HTTP | `AccountWorkflowController.google(@Valid GoogleAuthRequest req): ResponseEntity<AuthResponse>` | Body `{ idToken: string, device: string, acceptedPolicyVersionId?: number }` | `201 AuthResponse` (tạo mới) hoặc `200 AuthResponse` (đăng nhập, ngoài phạm vi) + `Set-Cookie` | `POST /api/v1/auth/google`. Ánh xạ sang `GoogleAuthCommand(idToken, device, acceptedPolicyVersionId)`. |
| A05/A06 | `AccountWorkflowService.continueWithGoogle(GoogleAuthCommand cmd): GoogleSignInResult` → `AccountWorkflowServiceImpl` | Từ controller | `GoogleSignInResult(Kind kind, AuthResult auth, String prefillDisplayName)`, `Kind` ∈ `SIGNED_UP`, `SIGNED_IN`, `LINKED` | Điều phối hai bước bên dưới. |
| A05 | `AuthService.verifyGoogleToken(String idToken): GoogleIdentity` → `GoogleIdTokenVerifier.verify(String idToken): GoogleIdentity` | ID token | `GoogleIdentity(String subject, String email, boolean emailVerified, String name)` | Ngoài giao dịch (có gọi mạng tới JWKS, có cache). Chữ ký, `aud`, `exp` sai hoặc `email_verified = false` thì `401 GOOGLE_TOKEN_INVALID` *(đề xuất)*. |
| A05/A06 | `AuthService.signInWithGoogle(GoogleIdentity identity, Long acceptedPolicyVersionId, String device): GoogleSignInResult` → `@Transactional` | Từ workflow | Như trên | Quyết định nhánh và tạo tài khoản. |
| A05 | `UserRepository.findByGoogleLink(String subject): Optional<User>`; `UserRepository.findByEmailIgnoreCaseForUpdate(String email): Optional<User>` | `identity.subject()`, email chữ thường | User có sẵn hoặc rỗng | Có User thì chuyển hành trình đăng nhập hoặc liên kết (SC-M01-007, ngoài phạm vi). |
| A05 | `PolicyService.current(): PolicyVersion` | — | Phiên bản hiện hành | Thiếu `acceptedPolicyVersionId` thì ném `BusinessException(SIGNUP_CONSENT_REQUIRED).with("email", …).with("googleName", …).with("policyVersionId", …).with("policyVersion", …)`, trả `409`. Không ghi gì. |
| A06 | `SignupGuard.assertSignupOpen()`; `PolicyService.requireCurrent(long)` | — | — | S1: `503 MAINTENANCE`, `403 REGISTRATION_PAUSED`, `409 POLICY_VERSION_CHANGED`. |
| A06 | `User.registerWithGoogle(String email, String googleSubject, Instant now): User` | — | User mới | `role = USER`, `status = ACTIVE`, `verificationLevel = EMAIL_VERIFIED`, `googleLink = subject`, `password = null`, `createdAt = now`. |
| A06 | `UserRepository.save(User)`; `PolicyService.recordConsent(User, PolicyVersion, Instant)`; `SessionService.open(User, String, Instant)` | — | — | Insert `users`, `policy_consents`, `login_sessions` trong một giao dịch. |

### 2.4 Thực thể

| Thực thể | Trường dùng | Hàm *(đề xuất)* |
|---|---|---|
| `User` · `users` | `email` (chữ thường, từ Google), `password = null` (dẫn xuất `isGoogleAccount`), `googleLink` (`sub` của Google, unique, varchar 255), `role`, `status`, `verificationLevel = EMAIL_VERIFIED`, `createdAt` | `registerWithGoogle`, `completeSetup` |
| `PolicyConsent`, `PolicyVersion`, `LoginSession`, `Profile` | Như biến thể email | `PolicyConsent.of`, `LoginSession.open`, `Profile.createForSetup` |

Sơ đồ lớp client chuẩn: [phần chung §2.2](../M01_common/M01-00-common-detail.md#22-sơ-đồ-lớp-client-chuẩn). Sơ đồ server hợp nhất: [detail §2](M01-02-google-registration-detail.md#2-sơ-đồ-lớp).

**Giả định theo GAP của SC.** GAP-SC-M01-007: hủy hoặc lỗi ở Google Identity Services thì client báo lỗi, ở lại trang và không gọi server. ID token không hợp lệ thì `401 GOOGLE_TOKEN_INVALID`, không ghi gì. GAP-SC-M01-002: phiên mở ngay khi tạo tài khoản. A-05: tên điền sẵn chỉ giữ ở client. Chi tiết ở [detail §5](M01-02-google-registration-detail.md#5-kiểm-tra-gap-và-quyết-định-còn-mở).
