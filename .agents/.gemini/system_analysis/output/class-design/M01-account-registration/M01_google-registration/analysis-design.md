<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho biến thể M01 — Đăng ký tài khoản bằng Google. -->

# M01 — Đăng ký tài khoản bằng Google — kết quả phân tích và thiết kế tĩnh

- **Biến thể đã xác nhận:** Đăng ký tài khoản mới bằng Google ID token qua quy trình đồng ý chính sách hai pha và nhánh tự liên kết khi email Google trùng tài khoản email sẵn có (`M01_google-registration`).
- **Lý do tách biến thể:** Bỏ qua bước xác minh email bằng magic link (`SCR-M01-02`, `MagicLink`, `SmtpMailGateway`); xác thực danh tính ngoài qua `GoogleIdTokenVerifier` (JWKS, `aud`, `email_verified`); sử dụng hộp thoại đồng ý chính sách hai pha (`SIGNUP_CONSENT_REQUIRED` → `GoogleSignupConsentDialog`); tạo tài khoản Google không có mật khẩu iShare ở mức `EMAIL_VERIFIED` với tên Google điền sẵn cho bước 3; đồng thời điểm vào `POST /api/v1/auth/google` phải đi qua `workflow` (`AccountWorkflowController` / `AccountWorkflowService`) để khi email trùng tài khoản email sẵn có thì tự liên kết, nâng `NONE → EMAIL_VERIFIED` và ghi nguyên tử `Notification` + `NotificationEmail` (`GOOGLE_LINKED`, tầng 7) trong cùng giao dịch rồi đẩy SSE sau commit.
- **Hành trình đầy đủ:** Guest (`ACT-001`) bấm nút Google tại `/register` (`SCR-M01-01`) hoặc `/login` (`SCR-M01-04`) → xác thực với Google (`ACT-004`) nhận `idToken` → gửi pha 1 tới iShare:
  - *Nhánh tạo mới:* nhận `SIGNUP_CONSENT_REQUIRED` → mở `GoogleSignupConsentDialog` (có thể đọc `/policy`, `SCR-M01-09`) → đánh dấu đồng ý và gửi pha 2 kèm `acceptedPolicyVersionId` → tạo tài khoản `ACTIVE/USER/EMAIL_VERIFIED`, lưu `PolicyConsent`, mở phiên (`ACT-002`) → chuyển sang bước 3 `/register/setup` (`SCR-M01-03`) với `display_name` điền sẵn từ tên Google → `ACTIVE/USER/SETUP_COMPLETED`.
  - *Nhánh tự liên kết email sẵn có:* nhận diện tài khoản email cùng địa chỉ → kiểm bảo trì và cổng trạng thái → gắn `google_link = sub` (nâng `NONE → EMAIL_VERIFIED` nếu chưa xác minh), lưu thông báo in-app + xếp email `GOOGLE_LINKED`, mở phiên → đi tới `/register/setup` (nếu `EMAIL_VERIFIED`) hoặc vào ứng dụng (nếu đã `SETUP_COMPLETED`).
- **Mã yêu cầu liên quan:** `FR-M01-01.02/04/12/13/15`, `FR-M01-03.01..14`, `FR-M01-04.01..13`, `FR-M01-05.01/03/04/05/11/12/19`, `FR-M01-15.01..09`, `FR-M02-03/04`, `FR-M07-04.01/03`; `BR-M01-01/03/05..09/18/33/37`, `BR-M07-03/11`; `UC-M01-020`, `UC-M01-004`, `UC-M01-015`, `UC-M01-017`, `UC-M01-018`, `UC-M01-003`, `UC-M01-013`; `SC-M01-001` (`E16–E26`), `SC-M01-007` (`E68–E79`).
- **Baseline nguồn và trạng thái phê duyệt:** `FR-M01` v1.10 (Đã chốt), `FR-M02` v1.6 (Đã chốt), `US-M01` skill 2.3 (Chờ duyệt), `SC-M01` skill 1.5 (Đang soạn), `ARCH-001` v0.5 (Bản thiết kế — chờ duyệt triển khai), `CD-M01/02` v1.0 (Đã chốt, bảng đầu lệch 0.1), `DB-M01/02` v1.0 (Đã chốt), `screen-inventory` 1.1 / `routes` 1.1 / `UI-KIT` 1.2 / `DESIGN` 1.3 (Đã chốt).
- **Liên kết tài liệu:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Chi tiết triển khai](detail.md) · [Báo cáo thiết kế](report.md).

---

## 1. Kết quả phân tích

### 1.1 Trình tự màn hình và lớp biên logic

Đi theo trình tự bước của `SC-M01-001` (`E16–E26`) và nhánh tự liên kết `SC-M01-007` (`E68–E79`):

1. **Bước khởi đầu (`E16.1–E16.3`, `E20.1–E20.3`, `SC-M01-007/E68.1–E68.3`, `E72`):** Guest (`ACT-001`) bấm nút Google trên `RegisterScreen` (`SCR-M01-01`) hoặc `LoginScreen` (`SCR-M01-04`). Google Identity Services (`ACT-004`) xác thực và trả danh tính đã xác minh (`idToken` chứa `sub`, `email`, `name`).
2. **Bước quyết định pha 1 — Email mới (`E16.4–E16.6`, `E17–E19`, `E21`):** Hệ thống xác định email Google chưa thuộc tài khoản nào (và không bảo trì, không tạm dừng đăng ký), chưa ghi dữ liệu, trả yêu cầu đồng ý chính sách → mở lớp biên `GoogleConsentDialog` (hộp thoại nổi trên `SCR-M01-01` hoặc `SCR-M01-04`, tái sử dụng ở cả hai màn hình). Guest có thể mở `PolicyScreen` (`SCR-M01-09`, dùng chung giai đoạn S1 — `E21`), hủy bỏ (`E17`), hoặc đánh dấu đồng ý và xác nhận tạo tài khoản (`E16.5–E16.6`). Khi xác nhận, hệ thống tạo tài khoản Google `ACTIVE/USER/EMAIL_VERIFIED` không mật khẩu, lưu `PolicyConsent`, mở `LoginSession`, và chuyển tới bước 3.
3. **Bước quyết định pha 1 — Email đã có tài khoản (`E20`, `SC-M01-007/E68–E71`):** Hệ thống nhận diện email trùng tài khoản email hiện có, **không** tạo bản ghi thứ hai và **không** mở `GoogleConsentDialog`. Sau khi kiểm bảo trì và cổng trạng thái (`DEACTIVATED` từ chối — `E69`; bảo trì với người không phải `ADMIN` từ chối — `E71`), hệ thống tự liên kết Google vào tài khoản đó, nâng `NONE → EMAIL_VERIFIED` nếu cần (`E68`), ghi thông báo trong ứng dụng và xếp email `GOOGLE_LINKED`, mở phiên, và điều hướng tới bước 3 (`EMAIL_VERIFIED`) hoặc ứng dụng (`SETUP_COMPLETED`).
4. **Bước thiết lập hồ sơ (`E16.7–E16.8`, `E22–E26`, `SC-M01-007/E68.5–E68.6`, `E73–E79` — dùng chung S2):** Chủ tài khoản (`ACT-002`) vào `AccountSetupScreen` (`SCR-M01-03`) với `display_name` điền sẵn từ tên Google (được phép sửa), tự đặt `username`, nhập hoặc bỏ qua `bio`, `gradeLevel`, `avatar` → `SETUP_COMPLETED`.

### 1.2 Đầu vào, đầu ra và nút gửi

| Mã SC và bước/nhánh, nguồn US/FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác được kích hoạt |
|---|---|---|---|---|
| `SC-M01-001/E16.1`, `E20.1`, `SC-M01-007/E68.1`, `FR-M01-04.01/04` | `RegisterScreen` / `LoginScreen` | Nút `Đăng ký bằng Google` / `Tiếp tục với Google` | `sub` | Gọi Google Identity Services lấy `idToken`, rồi kích hoạt `A05 — submitGoogleIdentity` |
| `SC-M01-001/E18`, `FR-M01-04.10/11`, `BR-M01-33` | `RegisterScreen` / `LoginScreen` | Thông báo tạm dừng đăng ký | `out` | Khi `REGISTRATION_PAUSED=true`, chặn tạo mới bằng Google (nhưng `/login` vẫn giữ nút Google để liên kết/đăng nhập tài khoản có sẵn) |
| `SC-M01-001/E16.4`, `FR-M01-04.07/12` | `GoogleConsentDialog` | Văn bản nêu email Google chưa có tài khoản (`binh.study@example.test`) | `out` | Hiển thị email Google nhận từ phản hồi `SIGNUP_CONSENT_REQUIRED` |
| `SC-M01-001/E16.4–E16.5`, `E17`, `FR-M01-04.12`, `FR-M01-01.13/15` | `GoogleConsentDialog` | Ô chọn đồng ý Privacy Policy/ToS | `in`, `out` | Nhận quyết định đồng ý (cùng nội dung cam kết dưới 16 tuổi như đăng ký email); hiển thị lỗi nếu chưa chọn |
| `SC-M01-001/E21.5`, `FR-M01-01.04` | `GoogleConsentDialog` | Liên kết `Đọc Điều khoản và Chính sách quyền riêng tư` | `sub` | Mở `PolicyScreen` (`SCR-M01-09`) kích hoạt `A10` |
| `SC-M01-001/E16.5–E16.6`, `E17–E19`, `FR-M01-04.01/07/10/13` | `GoogleConsentDialog` | Nút `Tạo tài khoản` | `sub` | Kích hoạt `A06 — confirmGoogleSignUp` gửi lại `idToken` kèm `acceptedPolicyVersionId` |
| `SC-M01-001/E17`, `FR-M01-04.07` | `GoogleConsentDialog` | Nút `Hủy` / nút `Đóng` (`X`, phím `Esc`) | `sub` | Đóng hộp thoại, hủy `pendingIdToken`, không tạo tài khoản |
| `SC-M01-001/E16.7–E16.8`, `E22–E26`, `SC-M01-007/E68.5–E79` | `AccountSetupScreen` | `AvatarUpload`, `username`, `displayName` (nạp sẵn tên Google), `bio`, `gradeLevel`, nút `Hoàn tất` | `in`, `out`, `sub` | Dùng chung hoàn toàn — xem [M01-00 Giai đoạn S2](../M01_common/detail.md#giai-đoạn-dùng-chung-s2--thiết-lập-tài-khoản-bước-3-scr-m01-03) |

### 1.3 Thao tác suy ra và chủ sở hữu logic

| Mã và tên thao tác logic | Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `A05 — submitGoogleIdentity` | Google Identity Services trả `idToken` sau khi Guest bấm nút Google | `idToken` (từ `ACT-004`), `device` (ngữ cảnh trình duyệt) | Xác thực `idToken` (`sub`, `email`, `name`, `emailVerified=true`).<br>- Nếu khớp `User.googleLink`: áp cổng đăng nhập, mở `LoginSession`.<br>- Nếu khớp `User.email` (`googleLink == null`): kiểm bảo trì (non-ADMIN từ chối, no write) và trạng thái (`DEACTIVATED` từ chối, no write); gắn `googleLink = sub`, nâng `NONE → EMAIL_VERIFIED` nếu cần, ghi `Notification` + `NotificationEmail` (`GOOGLE_LINKED`), mở `LoginSession` (kích hoạt `A07`).<br>- Nếu email mới: kiểm bảo trì và `REGISTRATION_PAUSED`, trả `SIGNUP_CONSENT_REQUIRED` kèm `email`, `policyVersionId`, `policyVersion` (no write). | Use case `AccountWorkflowService` + `AuthService` (`AccountWorkflowService` điều phối xuyên `user` và `notification`; `AuthService` xử lý xác thực Google và tạo/cập nhật `User`) |
| `A06 — confirmGoogleSignUp` | Bấm `Tạo tài khoản` trên `GoogleConsentDialog` khi đã đánh dấu đồng ý | `idToken` (trạng thái ẩn giữ từ pha 1), `acceptedPolicyVersionId` (ẩn từ pha 1), `device` | Kiểm lại `idToken`, `MAINTENANCE_MODE`, `REGISTRATION_PAUSED`, `PolicyVersion` hiện hành; tạo `User` (`ACTIVE`, `USER`, `EMAIL_VERIFIED`, `password = null`, `googleLink = sub`, `displayName` điền sẵn từ tên Google), tạo `PolicyConsent`, mở `LoginSession`, trả phiên kèm `nextStep = "SETUP"` | Use case `AccountWorkflowService` + `AuthService` (điều phối `User`, `PolicyVersion`, `PolicyConsent`, `LoginSession`) |
| `A07 — notifyGoogleAccountLinked` | Nhánh tự liên kết tài khoản email sẵn có trong `A05` | `userId`, loại sự kiện `GOOGLE_LINKED` | Ghi bản ghi `Notification` trong ứng dụng và xếp `NotificationEmail` vào hàng đợi email M07 cùng giao dịch; đẩy SSE thông báo sau commit | `NotificationService` & `EmailQueueService` (module `notification`, tầng 7 — chỉ gọi từ `AccountWorkflowService`) |
| `A10`, `A11`, `A12` | Đọc chính sách (`E21`), nạp và hoàn tất bước 3 (`E16.7–E16.8`, `E22–E26`, `E68.5–E79`) | Theo [M01-00](../M01_common/detail.md) | `A10`: đọc `PolicyVersion`; `A11`: đọc `User` (kèm tên Google điền sẵn); `A12`: lưu `User` (`SETUP_COMPLETED`) + `Profile` | Dùng chung tại [M01-00](../M01_common/detail.md#hợp-đồng-và-giai-đoạn-dùng-chung) |

### 1.4 Biểu đồ lớp phân tích

Biến thể Google dùng chung biểu đồ lớp phân tích chuẩn hóa tại [M01-00 — Biểu đồ phân tích dùng chung](../M01_common/detail.md#biểu-đồ-phân-tích-dùng-chung):

[![Biểu đồ lớp phân tích chuẩn hóa cho M01 Đăng ký tài khoản](../M01_common/diagrams/analysis-classes.svg)](../M01_common/diagrams/analysis-classes.svg)

**Phạm vi thực thể và thao tác tham gia trong biến thể Google:**
- Lớp biên tham gia: `RegisterScreen` (hoặc `LoginScreen`), `GoogleConsentDialog`, `PolicyScreen` (tùy chọn `E21`), `AccountSetupScreen`.
- Thực thể tham gia: `ConfigSwitch` (`MAINTENANCE_MODE`, `REGISTRATION_PAUSED`), `PolicyVersion` (`R-M01-05`), `PolicyConsent` (`R-M01-04`), `User` (`googleLink`, `password = null`, `verificationLevel = EMAIL_VERIFIED → SETUP_COMPLETED`), `LoginSession` (`R-M01-03`), `Profile` (`R-M01-09` / `R-M02-01`), và thêm `Notification`, `NotificationEmail` cho nhánh tự liên kết email sẵn có (`FR-M01-04.05`).
- Biến thể Google **không** dùng `VerifyEmailScreen` hay `MagicLink`.

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Cấu trúc màn hình

#### Điểm vào `SCR-M01-01` (`/register`) và `SCR-M01-04` (`/login`) + Hộp thoại `GoogleSignupConsentDialog`
- **Đường dẫn:** `/register` (`RegisterPage`, guard `guest`) và `/login` (`LoginPage`, guard `guest`). Hộp thoại `GoogleSignupConsentDialog` không có đường dẫn riêng (`DD-UI-24`, `DD-UI-26`), hiển thị nổi (scrim + `Dialog` rộng `520px`) trên cả hai trang.
- **Quyết định DESIGN áp dụng:** `DD-UI-02`, `DD-UI-08`, `DD-UI-15`, `DD-UI-24` (hộp thoại giữa màn hình, nền mờ, giữ focus, `Esc` đóng), `DD-UI-40`, `DD-UI-45`, `downstream-changes.md` §4 (`SCR-M01-01/04`: `GoogleSignupConsentDialog`).
- **Trạng thái artboard đã bàn giao và trạng thái đề xuất:**

| Trạng thái | Phân loại | Sự kiện đi vào | Control / nội dung thay đổi | Lối ra khi thành công, thử lại hoặc hủy |
|---|---|---|---|---|
| `default` (`SCR-M01-01--default`, `SCR-M01-04--default`) | Đã bàn giao | Guest mở `/register` hoặc `/login` | Hiện `GoogleButton` (`"Đăng ký bằng Google"` trên `/register`, `"Tiếp tục với Google"` trên `/login` — xem lệch UI-2) | Bấm nút Google → mở popup Google Identity (`ACT-004`) → nhận `idToken` → gửi pha 1 `POST /api/v1/auth/google` |
| `google-consent` (`SCR-M01-01--google-consent`, `SCR-M01-04--google-consent`) | Đã bàn giao | Pha 1 `POST /api/v1/auth/google` trả `409 SIGNUP_CONSENT_REQUIRED` với `{ email, policyVersionId, policyVersion }` (`E16.4`) | Mở `Dialog` tiêu đề `"Tạo tài khoản bằng Google"`, nút Đóng (`X`), nội dung `"Email {email} chưa có tài khoản iShare. Bạn đồng ý để tạo tài khoản mới bằng Google, sau đó đặt username ở bước 3."`, `Checkbox` chưa chọn sẵn (`FR-M01-01.13`), `Link` `"Đọc Điều khoản và Chính sách quyền riêng tư"`, chân hộp thoại gồm nút phụ `"Hủy"` và nút chính `"Tạo tài khoản"` | Đánh dấu đồng ý + bấm `"Tạo tài khoản"` → gửi pha 2 → `200` chuyển `/register/setup`; bấm `"Hủy"`/`X`/`Esc` → đóng dialog, xóa `pendingIdToken` (`E17`); bấm link chính sách → mở `/policy` ở tab mới (`E21`) |
| `google-consent-validation` | **Đề xuất suy ra** (từ `FR-M01-04.07`, `SC-M01-001/E17` và `SCR-M01-01--validation`) | Bấm `"Tạo tài khoản"` trong `GoogleSignupConsentDialog` khi chưa đánh dấu checkbox | Hiện `is-field__error` `"Bạn cần đồng ý với Điều khoản để tạo tài khoản."` ngay dưới checkbox trong hộp thoại, không gọi API | Đánh dấu checkbox → xóa lỗi và cho bấm `"Tạo tài khoản"` |
| `google-busy` | **Đề xuất suy ra** (từ `UI-KIT.md` §4.3 `GoogleButton.busy`) | Đang chờ Google Identity hoặc đang gửi `POST /auth/google` pha 1/pha 2 | `GoogleButton` đặt `busy={true}` (`aria-busy`, icon xoay thay logo) hoặc nút `"Tạo tài khoản"` trong dialog đặt `busy={true}` | Về trạng thái kết quả khi hoàn tất hoặc lỗi |
| `paused` (`SCR-M01-01--paused`) | Đã bàn giao | `REGISTRATION_PAUSED=true` từ `GET /config/public` hoặc `403 REGISTRATION_PAUSED` khi tạo tài khoản Google mới (`E18`) | Trên `/register`: `InlineAlert(tone="warning")` khóa tạo mới. Trên `/login`: nút Google vẫn mở để đăng nhập/liên kết tài khoản cũ (`FR-M01-04.11`), nhưng nếu gửi email mới mà đang tạm dừng thì đóng dialog (nếu mở) và hiện `InlineAlert(tone="warning")` `"iShare đang tạm dừng đăng ký"` | Người có tài khoản sẵn đăng nhập bình thường; người mới thử lại sau |
| `deactivated` (`SCR-M01-04--deactivated`) | Đã bàn giao | Tự liên kết/đăng nhập Google gặp tài khoản `DEACTIVATED` (`SC-M01-007/E69`) | Hiện `InlineAlert` thông báo tài khoản đang tạm thời vô hiệu hóa kèm lối sang `/reactivate` | Bấm liên kết sang `/reactivate` (`SCR-M01-08`) |
| `maintenance` (`SCR-M01-04--maintenance` / `SCR-SHARED-03`) | Đã bàn giao | `POST /auth/google` trả `503 MAINTENANCE` (`E19`, `SC-M01-007/E71`) | Chặn tạo mới và đăng nhập không phải ADMIN; `AppGate` hoặc `LoginPage` hiện trạng thái bảo trì | Thử lại khi hết bảo trì (hoặc đăng nhập tài khoản ADMIN tại `/login`) |
| `google-provider-error` | **Đề xuất suy ra** (`GAP-SC-M01-007`) | Google Identity Services lỗi, hết hạn token, hoặc người dùng đóng popup Google | Hủy thao tác nếu người dùng tự đóng popup (không hiện lỗi đỏ); hiện `InlineAlert(tone="danger")` `"Không thể xác thực với Google, vui lòng thử lại."` nếu Google trả lỗi hoặc backend trả `401 INVALID_GOOGLE_TOKEN` | Bấm lại nút Google để thử lại |

- **Màn hình `SCR-M01-03` (bước 3):** Dùng chung hoàn toàn — xem [M01-00 Giai đoạn S2](../M01_common/detail.md#truy-vết-thiết-kế-fe-scr-m01-03). Lưu ý `AccountSetupPage` nhận `displayName` điền sẵn từ tên Google (`me.displayName`, `FR-M01-04.02`) và giữ `username = ""` bắt người dùng tự đặt (`FR-M01-04.03`).

---

### 2.2 Lớp và thuộc tính phía Client

#### Bảng thành phần và thuộc tính hiển thị

| Lớp biên và trang / component cha | Thành phần hoặc thuộc tính hiển thị, kiểu | Gắn dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích xử lý |
|---|---|---|---|
| `RegisterPage` / `LoginPage` | `googleLoginButton: GoogleLoginButton` | Bọc `GoogleButton` (`shared/ui`), nhận `label`, `disabled`, `busy={isAuthenticating}` | `onClick` → khởi chạy Google Identity Services lấy `idToken` → `onIdToken(idToken)` gọi `loginWithGoogle(idToken)` |
| `RegisterPage` / `LoginPage` | `authErrorAlert: InlineAlert` | Hiện khi `REGISTRATION_PAUSED`, `ACCOUNT_DEACTIVATED`, hoặc lỗi xác thực Google | Nút dẫn `/reactivate` khi `ACCOUNT_DEACTIVATED` |
| `GoogleConsentDialog` → `GoogleSignupConsentDialog` | `dialog: Dialog` (`width="default"`, `title="Tạo tài khoản bằng Google"`) | `open={pendingConsent !== null}` | `onClose` (nút `X` hoặc `Esc`) → `onCancel()` |
| `GoogleSignupConsentDialog` | `emailNotice: ReactNode` | `"Email {pendingConsent.email} chưa có tài khoản iShare. Bạn đồng ý để tạo tài khoản mới bằng Google, sau đó đặt username ở bước 3."` | Chỉ hiển thị |
| `GoogleSignupConsentDialog` | `consentCheckbox: Checkbox` | `checked={checked}`, nhãn bắt buộc `FR-M01-01.13`, `error={consentError}` | `onChange(b)` → `setChecked(b)` và xóa `consentError` |
| `GoogleSignupConsentDialog` | `policyLink: Link` | `"Đọc Điều khoản và Chính sách quyền riêng tư"`, `href="/policy"`, `target="_blank" rel="noopener noreferrer"` (giữ nguyên dialog & `pendingIdToken` ở tab hiện tại — `E21`) | Mở `PolicyPage` (`SCR-M01-09`) |
| `GoogleSignupConsentDialog` | `cancelButton: Button` (`variant="ghost"`) | Nhãn `"Hủy"`, `disabled={isSubmitting}` | `onClick` → `onCancel()` |
| `GoogleSignupConsentDialog` | `confirmButton: Button` (`variant="primary"`) | Nhãn `"Tạo tài khoản"`, `busy={isSubmitting}` | `onClick` → kiểm `checked === true` rồi gọi `onConfirm(pendingConsent.policyVersionId)` |
| `AccountSetupPage` | `AvatarUpload`, `TextField(username)`, `TextField(displayName)`, `TextArea(bio)`, `Select(gradeLevel)`, `Button(Hoàn tất)` | `displayName` khởi tạo từ `me.displayName` (tên Google) | Xem [M01-00 — Biểu đồ lớp Client bước 3](../M01_common/detail.md#biểu-đồ-lớp-client-cho-bước-3-scr-m01-03) |

#### Bảng thuộc tính và trạng thái ẩn phía Client

| Chủ sở hữu | Thuộc tính ẩn, kiểu và tính tùy chọn | Giá trị khởi tạo và nguồn | Cập nhật hoặc đặt lại | Nơi dùng, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `RegisterPage` / `LoginPage` | `pendingConsent: GoogleConsentChallenge \| null` (`{ idToken: string; email: string; policyVersionId: number; policyVersion: string }`) | `null` | Gán khi pha 1 `loginWithGoogle(idToken)` ném `ApiError` (`code === "SIGNUP_CONSENT_REQUIRED"`) lấy `email`, `policyVersionId`, `policyVersion` từ `error.extra`; đặt lại `null` khi hủy, thành công, hoặc unmount | Mở `GoogleSignupConsentDialog` và cung cấp `idToken` + `acceptedPolicyVersionId` cho pha 2 |
| `RegisterPage` / `LoginPage` | `googleError: { code: string; message: string } \| null` | `null` | Gán khi nhận `REGISTRATION_PAUSED`, `ACCOUNT_DEACTIVATED`, `INVALID_GOOGLE_TOKEN`; xóa khi bắt đầu lần bấm mới | Hiển thị `InlineAlert` cục bộ |
| `GoogleLoginButton` | `isGisReady: boolean`, `isPending: boolean` | `false`, `false` | `isGisReady=true` sau khi script Google Identity Services nạp `VITE_GOOGLE_CLIENT_ID`; `isPending` bật trong khi chờ popup & HTTP | Khóa nút và bật trạng thái `busy` |
| `GoogleSignupConsentDialog` | `checked: boolean` (bắt buộc) | `false` (luôn bắt buộc người dùng tự đánh dấu — `BR-M01-03`) | Cập nhật theo `Checkbox.onChange`; đặt lại `false` mỗi lần mở dialog mới | Kiểm điều kiện trước khi gọi `onConfirm` |
| `GoogleSignupConsentDialog` | `consentError: string \| null` | `null` | Đặt `"Bạn cần đồng ý với Điều khoản để tạo tài khoản."` nếu bấm `"Tạo tài khoản"` khi `checked=false`; xóa khi tích chọn | Hiển thị lỗi ngay dưới checkbox |
| `shared/auth.ts` *(cần mở rộng từ skeleton hiện hành)* | `loginWithGoogle(idToken: string, acceptedPolicyVersionId?: number): Promise<AuthResponse>` | Hàm trong `shared/auth.ts` (hiện tại skeleton mới có 1 tham số `idToken` và `AuthError` chưa giữ `extra` — cần bổ sung tham số tùy chọn thứ hai và dùng `ApiError` hoặc giữ `detail`/`extra`) | Khi `200 AuthResponse`: gọi `applyAuth(data)` lưu `accessToken` trong bộ nhớ tab và `state.nextStep` | Điều hướng theo `res.nextStep`: `"SETUP"` → `/register/setup`, `null` → `/` (hoặc `next` URL trên `/login`) |

---

### 2.3 Lớp, phương thức và truy cập dữ liệu phía Server

#### Danh mục lớp theo module, package và layer

| Module, package và layer | Lớp hoặc hợp đồng, chủ sở hữu cài đặt | Trách nhiệm |
|---|---|---|
| `workflow.controller` | `AccountWorkflowController` (class) | Tiếp nhận `POST /api/v1/auth/google` (cùng URL tại `ARCH-001` §6 — một path chỉ có một handler, không đăng ký trùng ở `AuthController`), đặt cookie `ISHARE_RT` bằng `RefreshCookies`, trả `200 OK AuthResponse` |
| `workflow.service.interfaces` / `impl` | `AccountWorkflowService` / `AccountWorkflowServiceImpl` | Điều phối giao dịch liên module cho đăng nhập/đăng ký Google (`TransactionTemplate`): gọi `AuthService.authenticateGoogle(...)`; nếu `newlyLinked == true` thì trong **cùng giao dịch** gọi `NotificationService.notify(..., GOOGLE_LINKED)` và `EmailQueueService.enqueue(..., GOOGLE_LINKED, null)`; **sau commit** gọi đẩy SSE thông báo (best-effort) |
| `common.controller` / `service` | `RequestGateFilter`, `ApiExceptionHandler`, `FeatureSwitchService`, `AccountGate`, `SseService`, `CloudinaryFileStorage` | Kiểm `MAINTENANCE_MODE`, `REGISTRATION_PAUSED`, cổng bảo mật bước 3, đẩy SSE sau commit, upload avatar bước 3 |
| `user.controller` | `MeController`, `PolicyController`, `RefreshCookies`, DTO HTTP (`GoogleAuthRequest`, `AuthResponse`, `MeResponse`, `SetupRequest`, `SetupResponse`) | Quản lý cookie refresh token; phục vụ bước 3 và đọc chính sách |
| `user.service.interfaces` / `impl` | `AuthService` / `AuthServiceImpl`, `SessionService` / `SessionServiceImpl`, `AccessTokenService` / `AccessTokenServiceImpl`, `AccountService` / `AccountServiceImpl`, `PolicyService` / `PolicyServiceImpl`, `AccountGateImpl` | Xác thực Google ID token, xử lý 3 nhánh (đăng nhập Google cũ / tự liên kết email sẵn có / đăng ký Google mới 2 pha), lưu `User` + `PolicyConsent` + `LoginSession`, xử lý bước 3 |
| `user.service` | `GoogleIdTokenVerifier` (class), `TokenHasher` (class), `UserErrorCode` (enum) | Kiểm chữ ký RS256 của ID token theo JWKS của Google, đối chiếu `aud == googleClientId`, `iss`, `exp`, `email_verified == true` → `GoogleIdentity(googleSubject, email, emailVerified, name)`; băm SHA-256 refresh token; định nghĩa `SIGNUP_CONSENT_REQUIRED`, `REGISTRATION_PAUSED` *(đề xuất)*, `INVALID_GOOGLE_TOKEN` *(đề xuất/hoặc `UNAUTHENTICATED`)*, `ACCOUNT_DEACTIVATED` *(đề xuất/hoặc `FORBIDDEN`)* |
| `user.repository` / `entity` | `UserRepository`, `ProfileRepository`, `LoginSessionRepository`, `PolicyVersionRepository`, `PolicyConsentRepository`; `User`, `Profile`, `LoginSession`, `PolicyVersion`, `PolicyConsent` | Lưu và đọc dữ liệu tài khoản/hồ sơ thuộc module `user` |
| `notification.service.interfaces` / `impl` & `repository` / `entity` | `NotificationService` / `NotificationServiceImpl`, `EmailQueueService` / `EmailQueueServiceImpl`; `NotificationRepository`, `NotificationEmailRepository`; `Notification`, `NotificationEmail`, `NotificationEventType.GOOGLE_LINKED`, `EmailEventType.GOOGLE_LINKED` | Chỉ gọi từ `AccountWorkflowService` khi nhánh tự liên kết diễn ra (`FR-M01-04.05`): lưu thông báo in-app, xếp email vào `notification_emails` cho `EmailQueueJob` (M07), đẩy SSE `notification.created` + `notification.unread-count` sau commit |

#### Ánh xạ thao tác phân tích sang phương thức Server và truy cập dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu và nguồn | Đầu ra có kiểu và ý nghĩa | Mục đích, bên gọi và lỗi/ghi liên quan |
|---|---|---|---|---|
| `A05` & `A06` | `AccountWorkflowController#google(@Valid GoogleAuthRequest req)` → `AccountWorkflowServiceImpl#loginWithGoogle(GoogleAuthCommand cmd)` → `AuthServiceImpl#authenticateGoogle(GoogleAuthCommand cmd)` | `GoogleAuthCommand(String idToken, Long acceptedPolicyVersionId, String device)` từ JSON body | `AuthSessionResult(AuthResponse response, String rawRefreshToken)` → HTTP `200 OK` + `Set-Cookie: ISHARE_RT` | 1. **Ngoài TX DB:** `GoogleIdTokenVerifier.verify(idToken)` → `GoogleIdentity(sub, emailLower, emailVerified, name)`. Nếu token sai/hết hạn/`!emailVerified` → `401 UNAUTHENTICATED` (`INVALID_GOOGLE_TOKEN`, no write).<br>2. **Trong `TransactionTemplate` (do `AccountWorkflowServiceImpl` sở hữu):**<br>• Tìm `UserRepository.findByGoogleLink(sub)`: nếu thấy → áp cổng đăng nhập (`MAINTENANCE` non-ADMIN → `503`, `DEACTIVATED` → `403`, `BANNED` → phiên hạn chế, `ACTIVE` → mở `LoginSession`).<br>• Nếu chưa thấy theo `sub`, tìm `UserRepository.findByEmailIgnoreCase(emailLower)`:<br>  – **Trùng email sẵn có (tự liên kết — `FR-M01-04.04/.05/.09/.11`):** **không** chịu `REGISTRATION_PAUSED`. Kiểm `MAINTENANCE_MODE` trước khi sửa (`role != ADMIN` → `503 MAINTENANCE`, no write — giải quyết an toàn `GAP-SC-M01-003`). Nếu `status == DEACTIVATED` → `403 ACCOUNT_DEACTIVATED` (no write, `E69`). Gọi `user.linkGoogle(sub)` (nếu `verificationLevel == NONE` → tự nâng `EMAIL_VERIFIED`). Mở `LoginSession`. Trả `GoogleAuthOutcome(authSession, newlyLinked = true, userId)`.<br>  – **Email mới (`FR-M01-04.01/.07/.10/.12/.13`):** kiểm `MAINTENANCE_MODE` → `503 MAINTENANCE` (no write); kiểm `REGISTRATION_PAUSED` → `403 REGISTRATION_PAUSED` (no write). Nếu `acceptedPolicyVersionId == null` (pha 1): đọc `PolicyService.current()` và ném `409 SIGNUP_CONSENT_REQUIRED` kèm `email`, `policyVersionId`, `policyVersion` (no write). Nếu có `acceptedPolicyVersionId` (pha 2): gọi `PolicyService.requireCurrentVersion(id)`, tạo `User.createGoogleUser(emailLower, sub, prefilledDisplayName, now)` (`ACTIVE/USER/EMAIL_VERIFIED`, `password=null`), lưu `User` + `PolicyConsent`, mở `LoginSession` (`nextStep="SETUP"`), trả `GoogleAuthOutcome(authSession, newlyLinked = false, userId)`. |
| `A07` | `AccountWorkflowServiceImpl` → `NotificationServiceImpl#notify(...)` & `EmailQueueServiceImpl#enqueue(...)` | `userId: long`, `NotificationEventType.GOOGLE_LINKED`, `EmailEventType.GOOGLE_LINKED` | `SavedNotification` (dùng cho bước đẩy SSE sau commit) | Chỉ chạy khi `outcome.newlyLinked() == true`. **Trong cùng TX với `authenticateGoogle`:** `NotificationRepository.save(...)` và `NotificationEmailRepository.save(...)` (nếu ghi lỗi → rollback cả việc liên kết Google và phiên). **Sau commit:** gọi `NotificationService.pushAfterCommit(savedNotification)` đẩy SSE `notification.created` và `notification.unread-count` (best-effort) |
| `A10`, `A11`, `A12` | `PolicyController#current()`, `MeController#me()`, `MeController#completeSetup(...)` | Xem [M01-00](../M01_common/detail.md#hợp-đồng-và-giai-đoạn-dùng-chung) | `PolicyVersionResponse`, `MeResponse`, `SetupResponse` | Dùng chung hoàn toàn cho bước đọc chính sách và bước 3 |

---

### 2.4 Thực thể và biểu đồ lớp kết quả

#### Ánh xạ thực thể với CD-M01/M02/M07 và DB-M01/M02/M07

| Thực thể (`CD`) | Bảng (`DB`) | Trường đọc/ghi trong biến thể Google | Ghi chú ràng buộc và cột dẫn xuất |
|---|---|---|---|
| `User` (`CD-M01`) | `users` (`DB-M01`) | `id` (PK), `email` (UNIQUE), `password` (`null` với tài khoản Google mới; giữ nguyên hash với tài khoản email tự liên kết), `googleLink` (`varchar(255)` UNIQUE, lưu mã `sub` của Google — `DD-M01-01`), `displayName` (`varchar(50)`, điền sẵn tên Google cắt tối đa 50 ký tự khi tạo mới để nạp bước 3, sau đó người dùng sửa/lưu chính thức ở bước 3), `username` (`varchar(20)`, `null` tới bước 3, duy nhất `lower(username)`), `role` (`USER`), `status` (`ACTIVE`), `verificationLevel` (`EMAIL_VERIFIED` khi tạo mới hoặc nâng từ `NONE` khi tự liên kết → `SETUP_COMPLETED`), `createdAt` | `isGoogleAccount` là thuộc tính dẫn xuất (`password == null`); tài khoản email đã tự liên kết Google vẫn có `password != null` nên không trở thành "tài khoản chỉ Google" |
| `PolicyVersion` & `PolicyConsent` (`CD-M01`) | `policy_versions`, `policy_consents` | Đọc `PolicyVersion` hiện hành ở pha 1 và pha 2; tạo `PolicyConsent(user, policyVersion, now)` ở pha 2 khi tạo tài khoản Google mới (`FR-M01-04.13`) | Nhánh tự liên kết tài khoản sẵn có không tạo `PolicyConsent` mới (tài khoản cũ đã đồng ý lúc tạo, hoặc sẽ gặp `POLICY_CONSENT_REQUIRED` nếu chính sách đổi) |
| `LoginSession` (`CD-M01`) | `login_sessions` | `id`, `user_id` (`R-M01-03`), `device`, `access_expires_at` (`+1h`), `refresh_token` (SHA-256), `refresh_expires_at` (`+30d`) | Mở ngay ở pha 2 (tạo mới) hoặc pha 1 (tự liên kết / đăng nhập cũ) |
| `Profile` (`CD-M02`) | `profiles` | `id`, `user_id` (`R-M02-01`), `avatar`, `bio`, `grade_level` | Tạo ở bước 3 dùng chung (`A12`) |
| `Notification` & `NotificationEmail` (`CD-M07`) | `notifications`, `notification_emails` | Ghi `event_type = GOOGLE_LINKED`, `recipient_id = user.id`, `is_read = false` / `status = PENDING` chỉ ở nhánh tự liên kết (`FR-M01-04.05`) | Module `notification` sở hữu bảng và repository; `AccountWorkflowService` gọi qua service interface |
| `ConfigSwitch` (`common`) | `config_switches` | `MAINTENANCE_MODE`, `REGISTRATION_PAUSED` | Đọc qua `FeatureSwitchService` |

- **Biểu đồ lớp kết quả (thiết kế chi tiết):**
  - Biểu đồ lớp Client hợp nhất của biến thể Google: [Chi tiết triển khai — Biểu đồ lớp Client](detail.md#biểu-đồ-lớp-client) (`diagrams/client-classes.svg`).
  - Biểu đồ lớp Server hợp nhất của biến thể Google: [Chi tiết triển khai — Biểu đồ lớp Server](detail.md#biểu-đồ-lớp-server) (`diagrams/server-classes.svg`).
  - Các biểu đồ này được nhúng trực tiếp trong [Báo cáo thiết kế mục 5.1.2](report.md#512-biểu-đồ-lớp).

#### Giả định triển khai theo mã SC GAP và phụ thuộc DB/CD

| Mã GAP / phụ thuộc | Nội dung nguồn | Giả định và xử lý triển khai |
|---|---|---|
| `GAP-SC-M01-003` | `SC-M01-007/E71`: chưa chốt thứ tự liên kết Google trước hay sau kiểm bảo trì cho tài khoản email không phải ADMIN | **Kiểm `MAINTENANCE_MODE` trước mọi thay đổi DB:** nếu bảo trì bật và tài khoản tìm thấy không phải `ADMIN`, từ chối ngay `503 MAINTENANCE` mà **không** ghi `google_link`, không nâng `NONE → EMAIL_VERIFIED`, không ghi thông báo, không mở phiên (giữ nguyên nguyên tắc `BR-M01-37` và no-write rejection) |
| `GAP-SC-M01-007` | Nguồn chưa mô tả khi Google không trả danh tính, trả lỗi hoặc người dùng hủy popup Google | Nếu người dùng tự đóng popup Google: giữ nguyên trang không báo lỗi; nếu Google trả lỗi hoặc ID token không hợp lệ/hết hạn: trả `401 UNAUTHENTICATED` và hiện `InlineAlert` thử lại (`(đề xuất thiết kế)`) |
| `FR-M01-04.02` & `User.displayName` | Cần điền sẵn `display_name` ở bước 3 bằng tên Google, kể cả khi người dùng quay lại bước 3 sau | Lưu tên Google đã cắt gọn tối đa 50 ký tự (nếu có) vào `users.display_name` lúc tạo tài khoản Google ở mức `EMAIL_VERIFIED` để `GET /me` luôn điền sẵn ở bước 3; bước 3 `PUT /me/setup` vẫn kiểm đầy đủ quy tắc ký tự `BR-M01-06` trước khi chuyển `SETUP_COMPLETED` (`(đề xuất thiết kế)`) |
| Phụ thuộc mã nguồn FE (`shared/auth.ts`) | Skeleton `source/frontend/src/shared/auth.ts` mới có `loginWithGoogle(idToken)` và `AuthError(status, code)` | Cần mở rộng thành `loginWithGoogle(idToken: string, acceptedPolicyVersionId?: number)` và giữ `detail`/`extra` trên lỗi trả về (hoặc dùng chung `ApiError`) để `GoogleSignupConsentDialog` nhận `email`, `policyVersionId`, `policyVersion` từ `SIGNUP_CONSENT_REQUIRED` |
| Phụ thuộc DB chờ cập nhật | `downstream-changes.md` §1.3 | Chỉ mục duy nhất `lower(users.username)` (bước 3) và `UNIQUE` trên `users.google_link` (đã có trong `DB-M01` §6.1) + khuyến nghị `lower(users.email)` |
