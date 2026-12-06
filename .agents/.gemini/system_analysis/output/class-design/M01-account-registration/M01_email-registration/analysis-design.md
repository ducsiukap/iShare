<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho biến thể M01 — Đăng ký tài khoản bằng email. -->

# M01 — Đăng ký tài khoản bằng email — kết quả phân tích và thiết kế tĩnh

- **Biến thể đã xác nhận:** Đăng ký tài khoản mới bằng email và mật khẩu qua 3 bước (`M01_email-registration`).
- **Lý do tách biến thể:** Có bước xác minh email riêng (`SCR-M01-02`, quản lý vòng đời `MagicLink` SHA-256 hạn 1 giờ, giới hạn gửi lại 60 giây đếm từ DB `magic_links.sent_at`, gửi trực tiếp qua `SmtpMailGateway` sau commit), lưu mật khẩu băm (`users.password`), không gọi Google ID token và không cần điều phối `workflow`/`notification`.
- **Hành trình đầy đủ:** Guest (`ACT-001`) vào `/register` (`SCR-M01-01`) → có thể mở `/policy` (`SCR-M01-09`) đọc chính sách → nhập email, mật khẩu, đánh dấu đồng ý → tạo tài khoản `ACTIVE/USER/NONE` và nhận magic link → chờ xác minh hoặc yêu cầu gửi lại tại `/register/verify` (`SCR-M01-02`) → mở `/verify-email?token=…` chuyển `NONE → EMAIL_VERIFIED` và mở phiên (`ACT-002`) → hoàn tất bước 3 tại `/register/setup` (`SCR-M01-03`) → `ACTIVE/USER/SETUP_COMPLETED`.
- **Mã yêu cầu liên quan:** `FR-M01-01.01..15`, `FR-M01-02.01..07`, `FR-M01-03.01..14`, `FR-M01-15.01..09`, `FR-M02-03.03..07`, `FR-M02-03.11..13`, `FR-M02-04.01..04`; `BR-M01-01..07`, `BR-M01-10..11`, `BR-M01-33`, `BR-M01-35`, `BR-M01-37..38`, `BR-M01-42..46`; `UC-M01-020`, `UC-M01-001`, `UC-M01-002`, `UC-M01-016`, `UC-M01-003`, `UC-M01-013`; `SC-M01-001` (`M1–M8`, `E1–E15`, `E27–E44`).
- **Baseline nguồn và trạng thái phê duyệt:** `FR-M01` v1.10 (Đã chốt), `FR-M02` v1.6 (Đã chốt), `US-M01` skill 2.3 (Chờ duyệt), `SC-M01` skill 1.5 (Đang soạn), `ARCH-001` v0.5 (Bản thiết kế — chờ duyệt triển khai), `CD-M01/02` v1.0 (Đã chốt, bảng đầu lệch 0.1), `DB-M01/02` v1.0 (Đã chốt), `screen-inventory` 1.1 / `routes` 1.1 / `UI-KIT` 1.2 / `DESIGN` 1.3 (Đã chốt).
- **Liên kết tài liệu:** [Chi tiết dùng chung M01-00](../M01_common/detail.md) · [Chi tiết triển khai](detail.md) · [Báo cáo thiết kế](report.md).

---

## 1. Kết quả phân tích

### 1.1 Trình tự màn hình và lớp biên logic

Đi theo trình tự bước của `SC-M01-001` (`M1–M8` và các nhánh `E1–E15`, `E27–E44`):

1. **Bước `M1–M4`, `E1–E6` (Tạo tài khoản bước 1):** Guest (`ACT-001`) mở màn hình Đăng ký (`SCR-M01-01`), lớp biên logic `RegisterScreen`. Màn hình nạp cấu hình công tắc `REGISTRATION_PAUSED` và thông tin phiên bản chính sách hiện hành, hiển thị các ô nhập email, mật khẩu, ô đồng ý chính sách (không hỏi tuổi/ngày sinh theo `FR-M01-01.15`) và liên kết tới trang chính sách. Khi gửi hợp lệ, hệ thống tạo tài khoản `ACTIVE/USER/NONE`, lưu `PolicyConsent`, phát `MagicLink` và chuyển sang bước 2; khi từ chối (`E1–E6`), giữ nguyên `RegisterScreen` kèm lỗi tương ứng.
2. **Nhánh `E7` (Đọc chính sách trước khi đồng ý — dùng chung S1):** Từ liên kết chính sách trên `RegisterScreen`, Guest mở `PolicyScreen` (`SCR-M01-09`). Lớp biên này được tái sử dụng cho cả biến thể Google (`M01_common` giai đoạn S1); đọc xong quay lại `RegisterScreen` mà chưa tự tạo `PolicyConsent`.
3. **Bước `M5–M6`, `E8–E10`, `E38–E44` (Chờ xác minh, gửi lại email và mở magic link):** Sau bước 1, người dùng tới màn hình Chờ xác minh email (`SCR-M01-02`), lớp biên logic `VerifyEmailScreen`. Lớp biên này được **tái sử dụng** cho ba ngữ cảnh: (a) trạng thái chờ ngay sau bước 1 (`/register/verify`), (b) yêu cầu gửi lại email xác minh có giới hạn 60 giây (`E42–E44`), và (c) kết quả khi mở magic link từ email (`/verify-email?token=…`) mà link hết hạn (`E8`, `E39`), đã dùng (`E10`, `E40`) hoặc bị thay thế bởi link mới hơn (`E9`, `E41`). Khi link hợp lệ, hệ thống nâng `NONE → EMAIL_VERIFIED`, mở phiên (`GAP-SC-M01-002`) và đưa sang bước 3.
4. **Bước `M7–M8`, `E11–E15`, `E27–E37` (Thiết lập tài khoản bước 3 — dùng chung S2):** Chủ tài khoản (`ACT-002`) tới màn hình Thiết lập hồ sơ (`SCR-M01-03`), lớp biên logic `AccountSetupScreen`. Lớp biên và toàn bộ thao tác bước 3 dùng chung với biến thể Google (xem chi tiết tại [M01-00 Giai đoạn S2](../M01_common/detail.md#giai-đoạn-dùng-chung-s2--thiết-lập-tài-khoản-bước-3-scr-m01-03)).

### 1.2 Đầu vào, đầu ra và nút gửi

| Mã SC và bước/nhánh, nguồn US/FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác được kích hoạt |
|---|---|---|---|---|
| `SC-M01-001/M1–M2`, `E5`, `FR-M01-01.08`, `FR-M10-11` | `RegisterScreen` | Chỉ báo 3 bước đăng ký | `out` | Vị trí bước hiện tại (`1. Tài khoản`) |
| `SC-M01-001/E5`, `FR-M01-01.08`, `BR-M01-33` | `RegisterScreen` | Thông báo tạm dừng đăng ký | `out` | Hiển thị khi `REGISTRATION_PAUSED` bật (từ `A00`), vô hiệu hóa biểu mẫu tạo mới |
| `SC-M01-001/M2–M3`, `E2–E3`, `FR-M01-01.01/06/07` | `RegisterScreen` | Ô nhập `Email` | `in`, `out` | Nhận địa chỉ email; hiển thị lỗi định dạng / bỏ trống / email đã tồn tại |
| `SC-M01-001/M2–M3`, `E2`, `E4`, `FR-M01-01.10/11`, `BR-M01-35` | `RegisterScreen` | Ô nhập `Mật khẩu` (kèm nút Hiện/Ẩn) | `in`, `out` | Nhận mật khẩu 8–64 ký tự (giữ nguyên khoảng trắng và chữ có dấu); hiển thị gợi ý và lỗi độ dài/thiếu |
| `SC-M01-001/M2–M3`, `E1`, `FR-M01-01.05/13/15` | `RegisterScreen` | Ô chọn đồng ý Privacy Policy/ToS | `in`, `out` | Nhận trạng thái đồng ý (gồm câu cam kết dưới 16 tuổi); hiển thị lỗi nếu chưa chọn |
| `SC-M01-001/M2`, `E7.1`, `FR-M01-01.04` | `RegisterScreen` | Liên kết `Điều khoản và Chính sách quyền riêng tư` | `sub` | Mở `PolicyScreen` (`SCR-M01-09`) kích hoạt `A10` |
| `SC-M01-001/M3–M4`, `E1–E6`, `FR-M01-01.01..14` | `RegisterScreen` | Nút `Tạo tài khoản` | `sub` | Kích hoạt `A01 — registerByEmail` |
| `SC-M01-001/E3.1`, `FR-M01-01.06` | `RegisterScreen` | Thông báo lỗi email trùng kèm nút `Đăng nhập` / `Quên mật khẩu` | `out`, `sub` | Hiển thị khi `A01` trả `EMAIL_TAKEN`; điều hướng `/login` hoặc `/forgot-password` |
| `SC-M01-001/M4→M5`, `FR-M01-02` | `VerifyEmailScreen` | Chỉ báo 3 bước + địa chỉ email đã đăng ký + hướng dẫn hạn 1 giờ | `out` | Vị trí bước 2 (`2. Xác minh email`) và email đích vừa gửi link |
| `SC-M01-001/M5–M6`, `E8–E10`, `E38–E41`, `FR-M01-02.01..03/06/07` | `VerifyEmailScreen` | Tham số `token` từ magic link + khối thông báo trạng thái link (`expired`, `used`, `replaced`) | `in`, `out`, `sub` | Tự kích hoạt `A02 — verifyEmailLink` khi mở `/verify-email?token=…`; hiển thị cảnh báo đúng lý do (kèm nút `Đăng nhập` nếu link đã dùng) |
| `SC-M01-001/E8.2`, `E9.2`, `E42–E44`, `FR-M01-02.04/05/07`, `BR-M01-11` | `VerifyEmailScreen` | Nút `Gửi lại email` / nhãn đếm lùi `Gửi lại sau N giây` + thông báo lỗi gửi | `out`, `sub` | Kích hoạt `A03 — resendVerificationEmail`; hiển thị đếm lùi 60 giây hoặc lỗi kỹ thuật khi gửi thất bại |
| `SC-M01-001/M7–M8`, `E11–E15`, `E27–E37` | `AccountSetupScreen` | Các ô `AvatarUpload`, `username`, `displayName`, `bio`, `gradeLevel`, nút `Hoàn tất` | `in`, `out`, `sub` | Dùng chung hoàn toàn — xem bảng chi tiết tại [M01-00 Giai đoạn S2](../M01_common/detail.md#giai-đoạn-dùng-chung-s2--thiết-lập-tài-khoản-bước-3-scr-m01-03) |

### 1.3 Thao tác suy ra và chủ sở hữu logic

| Mã và tên thao tác logic | Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `A00 — loadRegistrationConfig` | Mở `RegisterScreen` (`/register`) | Không | Trạng thái công tắc `REGISTRATION_PAUSED`, `MAINTENANCE_MODE` và `PolicyVersion` hiện hành (`id`, `version`) | `ConfigSwitch` (và `PolicyVersion` cho `A10`): thực thể trực tiếp cung cấp trạng thái cấu hình công khai |
| `A01 — registerByEmail` | Bấm `Tạo tài khoản` trên `RegisterScreen` | `email` (`in`), `password` (`in`, giữ nguyên khoảng trắng), `policyVersionId` (ẩn từ `A00` khi `consentChecked=true`) | Kiểm `MAINTENANCE_MODE`, `REGISTRATION_PAUSED`, định dạng email, độ dài mật khẩu 8–64, email chưa tồn tại; tạo `User` (`ACTIVE`, `USER`, `NONE`, mật khẩu đã băm), tạo `PolicyConsent`, tạo `MagicLink` (`EMAIL_VERIFICATION`, hạn 1 giờ) và gửi email xác minh; trả `{ email, verificationSentAt, resendCooldownSeconds }` | Use case `AuthService` (điều phối xuyên nhiều thực thể `ConfigSwitch`, `PolicyVersion`, `User`, `PolicyConsent`, `MagicLink` và gửi email); bất biến khởi tạo tài khoản thuộc `User`, bất biến tạo link thuộc `MagicLink` |
| `A02 — verifyEmailLink` | Mở liên kết `/verify-email?token=…` (`VerifyEmailScreen`) | `rawToken` (query URL), `device` (ngữ cảnh trình duyệt) | Tìm `MagicLink` theo bản băm; từ chối nếu không tồn tại, bị link mới hơn thay thế (`replaced`), đã dùng (`used`), hoặc quá 1 giờ (`expired`); nếu hợp lệ thì đánh dấu `MagicLink.isUsed = true`, chuyển `User.verificationLevel` từ `NONE → EMAIL_VERIFIED`, mở `LoginSession` (access 1h, refresh 30 ngày) và trả phiên đăng nhập kèm `nextStep = "SETUP"` | Use case `EmailVerificationService` (điều phối `MagicLink`, `User` và `LoginSession`); bất biến nâng mức xác minh không đi ngược thuộc `User`, bất biến dùng một lần thuộc `MagicLink` |
| `A03 — resendVerificationEmail` | Bấm `Gửi lại email` trên `VerifyEmailScreen` | `email` (từ ngữ cảnh đăng ký bước 1 hoặc phiên `NONE`) | Nếu là tài khoản `ACTIVE/NONE`: kiểm `magic_links.sent_at` của link mới nhất cách hiện tại ≥ 60 giây (chưa đủ → từ chối kèm `retryAfterSeconds`); vô hiệu hóa các link xác minh trước đó, tạo `MagicLink` mới hạn 1 giờ và gửi email; trả `{ sentAt, resendCooldownSeconds: 60 }` | `EmailVerificationService` / `MagicLink` (`MagicLink` sở hữu `sentAt`, `purpose`, `isUsed` và quy tắc 60 giây/vô hiệu link cũ của `BR-M01-11`, `BR-M01-38`; service điều phối giao dịch và gửi SMTP sau commit) |
| `A10`, `A11`, `A12` | Đọc chính sách (`E7`), nạp và hoàn tất bước 3 (`M7–M8`, `E11–E15`, `E27–E37`) | Theo [M01-00](../M01_common/detail.md) | `A10`: đọc `PolicyVersion` hiện hành; `A11`: đọc tiến độ `User`; `A12`: lưu `User` (`SETUP_COMPLETED`) + `Profile` | Dùng chung tại [M01-00](../M01_common/detail.md#hợp-đồng-và-giai-đoạn-dùng-chung) |

### 1.4 Biểu đồ lớp phân tích

Cấu trúc thực thể và quan hệ của biến thể đăng ký bằng email dùng chung biểu đồ lớp phân tích chuẩn hóa tại [M01-00 — Biểu đồ phân tích dùng chung](../M01_common/detail.md#biểu-đồ-phân-tích-dùng-chung):

[![Biểu đồ lớp phân tích chuẩn hóa cho M01 Đăng ký tài khoản](../M01_common/diagrams/analysis-classes.svg)](../M01_common/diagrams/analysis-classes.svg)

**Phạm vi thực thể và thao tác tham gia trong biến thể email:**
- Lớp biên tham gia: `RegisterScreen`, `PolicyScreen` (tùy chọn `E7`), `VerifyEmailScreen`, `AccountSetupScreen`.
- Thực thể tham gia: `ConfigSwitch` (kiểm `MAINTENANCE_MODE`, `REGISTRATION_PAUSED`), `PolicyVersion` (`R-M01-05`), `PolicyConsent` (`R-M01-04`), `User` (tạo `ACTIVE/USER/NONE` → `EMAIL_VERIFIED` → `SETUP_COMPLETED`), `MagicLink` (`R-M01-01`, 0..* trên 1 `User`), `LoginSession` (`R-M01-03`, mở khi xác minh email thành công), `Profile` (`R-M01-09` / `R-M02-01`, tạo mới ở bước 3).
- Biến thể email **không** dùng `GoogleConsentDialog`, `Notification` hay `NotificationEmail` (email xác minh đi thẳng `SmtpMailGateway` theo `ARCH-001` §5.7.5).

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Cấu trúc màn hình

#### Màn hình `SCR-M01-01` — Đăng ký (bước 1)
- **Đường dẫn:** `/register` · **Khung:** `CenterLayout` (`AppHeader` · `PageLayout --center`) · **Guard:** `guest` (nếu đã có phiên thì `RequireAuth` chuyển `/`).
- **Quyết định DESIGN áp dụng:** `DD-UI-02` (desktop 1440/1280), `DD-UI-08` (Sổ tay, bo góc 2px), `DD-UI-15` (hỗ trợ cả sáng/tối), `DD-UI-40` (`PageLayout --center`, `SectionCard`), `DD-UI-45` (CSS `is-*`, không Tailwind).
- **Trạng thái artboard đã bàn giao và trạng thái đề xuất:**

| Trạng thái | Phân loại | Sự kiện đi vào | Control / nội dung thay đổi | Lối ra khi thành công, thử lại hoặc hủy |
|---|---|---|---|---|
| `default` | Đã bàn giao (`SCR-M01-01--default--desktop`) | Guest mở `/register` khi `REGISTRATION_PAUSED=false`, `MAINTENANCE_MODE=false` | `StepIndicator` (bước 1 hiện tại), tiêu đề `"Tạo tài khoản iShare"`, `GoogleButton`, ngăn cách `"hoặc"`, `TextField` Email, `TextField` Mật khẩu (có nút Hiện/Ẩn + gợi ý `"8–64 ký tự, dùng được khoảng trắng và chữ có dấu"`), `Checkbox` đồng ý, `Button` `"Tạo tài khoản"`, liên kết `"Đăng nhập"` | Thành công `201` → chuyển `/register/verify` kèm state email; bấm `"Đăng nhập"` → `/login`; bấm liên kết chính sách → mở `/policy` |
| `validation` | Đã bàn giao (`SCR-M01-01--validation--desktop`) | Gửi form khi email trống/sai định dạng, mật khẩu <8 hoặc >64 ký tự, hoặc chưa đánh dấu đồng ý (`E1`, `E2`, `E4`) | Hiện `is-field__error` dưới từng ô (`aria-invalid="true"`), giữ nguyên giá trị người dùng đã nhập (QF-08) | Người dùng sửa ô nhập → xóa lỗi ô tương ứng và gửi lại |
| `error` | Đã bàn giao (`SCR-M01-01--error--desktop`) | `POST /auth/register` trả `409 EMAIL_TAKEN` (`E3`) | Hiện `InlineAlert(tone="danger")` `"Email này đã có tài khoản"` / `"Bạn đăng nhập hoặc lấy lại mật khẩu nếu quên."` kèm hai nút `"Đăng nhập"` và `"Quên mật khẩu"` | Bấm `"Đăng nhập"` → `/login`; bấm `"Quên mật khẩu"` → `/forgot-password`; hoặc sửa sang email khác rồi gửi lại |
| `paused` | Đã bàn giao (`SCR-M01-01--paused--desktop`) | `GET /config/public` trả `REGISTRATION_PAUSED=true` hoặc `POST /auth/register` trả `403 REGISTRATION_PAUSED` (`E5`) | Hiện `InlineAlert(tone="warning")` `"iShare đang tạm dừng đăng ký"`; khóa các ô nhập email, mật khẩu, checkbox và nút `"Tạo tài khoản"` | Guest quay lại `/login` để tiếp tục bước 2/3 của tài khoản đã tạo trước đó |
| `submitting` | **Đề xuất suy ra** (từ trạng thái chung `UI-KIT` §3 `aria-busy`) | Đang chờ phản hồi `POST /auth/register` | Nút `"Tạo tài khoản"` đặt `aria-busy="true"` và vô hiệu hóa để tránh gửi đúp | Về `default`/`validation`/`error` khi có lỗi hoặc sang `/register/verify` khi `201` |

- **Sai lệch artboard phát hiện và quyết định xử lý:**
  1. **Lệch UI-1 (thiếu liên kết `/policy` trên `SCR-M01-01--default/validation/error/paused`):** Artboard vẽ nhãn checkbox là chữ thường không có thẻ `<a>`, trong khi `FR-M01-01.04` và `SC-M01-001/M2, E7.1` bắt buộc hiển thị liên kết tới trang Privacy Policy/ToS tại điểm đồng ý (artboard `SCR-M01-01--google-consent` có liên kết này). **Quyết định:** Giữ nguyên câu chữ bắt buộc của `FR-M01-01.13`, biến cụm `"Điều khoản và Chính sách quyền riêng tư"` thành `Link` trỏ tới `/policy` (mở tab mới để giữ nguyên dữ liệu đang nhập trên `/register` khi quay lại theo `E7.3`).
  2. **Lệch UI-2 (nhãn `GoogleButton`):** Artboard `SCR-M01-01` ghi `"Đăng ký bằng Google"`, còn `UI-KIT.md` §4.3 ghi `"Tiếp tục với Google"`. **Quyết định:** Hỗ trợ prop `label` tùy chọn trên `GoogleButton` (mặc định `"Tiếp tục với Google"`, truyền `"Đăng ký bằng Google"` trên `RegisterPage` nếu giữ đúng artboard).
  3. **Lệch UI-3 (nút Google ở `SCR-M01-01--paused`):** Artboard khóa form email nhưng chưa gắn `disabled` lên nút `"Đăng ký bằng Google"`, dù `InlineAlert` ghi `"Hiện chưa tạo được tài khoản mới, kể cả bằng Google"`. **Quyết định:** Trên `/register` khóa cả `GoogleButton` khi `REGISTRATION_PAUSED=true`; người đã có tài khoản email muốn tự liên kết Google vẫn bấm nút Google tại `/login` (`FR-M01-04.11`).

#### Màn hình `SCR-M01-02` — Chờ xác minh email (bước 2)
- **Đường dẫn:** `/register/verify` và `/verify-email?token=…` · **Khung:** `CenterLayout` (`AppHeader` · `PageLayout --center`) · **Guard:** `public` (mở được từ email khi chưa có phiên, và cũng nhận người dùng có phiên `NONE` từ `AppGate`).
- **Trạng thái artboard đã bàn giao và trạng thái đề xuất:**

| Trạng thái | Phân loại | Sự kiện đi vào | Control / nội dung thay đổi | Lối ra khi thành công, thử lại hoặc hủy |
|---|---|---|---|---|
| `default` | Đã bàn giao (`SCR-M01-02--default--desktop`) | Vào `/register/verify` sau `POST /auth/register` (hoặc sau khi hết đếm lùi 60s) | `StepIndicator` (bước 1 done, bước 2 current), biểu tượng email, `"Kiểm tra email của bạn"`, `"Chúng tôi đã gửi liên kết xác minh tới {email}."`, gợi ý hạn 1 giờ, nút chính `"Gửi lại email"` | Người dùng mở link trong hộp thư → `/verify-email?token=…`; hoặc bấm `"Gửi lại email"` → `cooldown` |
| `cooldown` | Đã bàn giao (`SCR-M01-02--cooldown--desktop`) | Vừa đăng ký xong hoặc vừa gửi lại thành công hoặc nhận `429 RATE_LIMITED` (`E44`) | Gợi ý đổi thành `"Mỗi lần gửi lại cách nhau ít nhất 60 giây. Liên kết có hạn 1 giờ."`, nút chuyển thành disabled `"Gửi lại sau {N} giây"` | Hết đếm lùi (`N = 0`) → quay lại `default` bật nút `"Gửi lại email"` |
| `expired` | Đã bàn giao (`SCR-M01-02--expired--desktop`) | Mở `/verify-email?token=…` và `POST /auth/verify-email` trả `409 MAGIC_LINK_EXPIRED` (`E8`, `E39`) | Hiện `InlineAlert(tone="warning")` `"Liên kết xác minh đã hết hạn"` | Bấm `"Gửi lại email"` để nhận link mới (nếu biết email) hoặc vào `/login` |
| `used` | Đã bàn giao (`SCR-M01-02--used--desktop`) | `POST /auth/verify-email` trả `409 MAGIC_LINK_USED` với `reason="USED"` (`E10`, `E40`) | Hiện `InlineAlert(tone="info")` `"Liên kết này đã được dùng"` kèm nút `"Đăng nhập"` | Bấm `"Đăng nhập"` → `/login` để làm tiếp bước 3 hoặc vào ứng dụng |
| `replaced` | Đã bàn giao (`SCR-M01-02--replaced--desktop`) | `POST /auth/verify-email` trả `409 MAGIC_LINK_USED` với `reason="REPLACED"` (`E9`, `E41`) | Hiện `InlineAlert(tone="warning")` `"Liên kết này không còn hiệu lực"` (không có nút Đăng nhập) | Mở link mới nhất trong hộp thư hoặc bấm `"Gửi lại email"` |
| `error` | Đã bàn giao (`SCR-M01-02--error--desktop`) | Gửi lại email gặp lỗi máy chủ / SMTP (`500`/`503`) hoặc lỗi mạng (`GAP-SC-M01-008`) | Hiện `InlineAlert(tone="danger")` `"Hệ thống đang bận, vui lòng thử lại sau"` / `"Chưa gửi lại được email xác minh."` | Bấm `"Gửi lại email"` để thử lại |
| `verifying` | **Đề xuất suy ra** (từ luồng gọi API tự động khi mở `/verify-email?token=…`) | Trình duyệt mở `/verify-email?token=…` và đang chờ `POST /auth/verify-email` | Hiển thị `Skeleton` / thông báo `"Đang xác minh email…"` và ẩn nút gửi lại trong lúc chờ | `200 AuthResponse` → chuyển thẳng `/register/setup`; lỗi → chuyển sang `expired`/`used`/`replaced`/`error` |

- **Sai lệch nguồn & artboard cần lưu ý:**
  - **Lệch UI-4 (`cooldown` vs `SC-M01-001/E44.7`):** `SC-M01-001/E44.7` ghi không tự suy ra đồng hồ đếm ngược, nhưng artboard bàn giao `SCR-M01-02--cooldown` đã thiết kế nút `"Gửi lại sau 42 giây"`. Thiết kế tuân theo baseline UI bàn giao, lấy `retryAfterSeconds` từ backend làm giá trị khởi tạo bộ đếm, đồng thời backend luôn là nguồn kiểm 60 giây chính thức trên `magic_links.sent_at`.
  - **Chênh lệch `replaced` với `ARCH-001` §5.8:** `ARCH-001` §5.8 chỉ liệt kê `MAGIC_LINK_EXPIRED` và `MAGIC_LINK_USED`, chưa có mã riêng cho `replaced`. Thiết kế dùng `MAGIC_LINK_USED` kèm trường mở rộng `extra.reason = "USED" | "REPLACED"` (giữ tương thích bảng mã ARCH v0.5) và đề xuất bổ sung `MAGIC_LINK_REPLACED` ở mục xung đột/cải tiến ARCH theo quy tắc §6.5 Q4.

#### Màn hình `SCR-M01-03` — Thiết lập tài khoản (bước 3)
Dùng chung hoàn toàn với biến thể Google — xem đặc tả chi tiết cấu trúc màn hình và sai lệch artboard UI-5 tại [M01-00 Giai đoạn S2](../M01_common/detail.md#truy-vết-thiết-kế-fe-scr-m01-03).

---

### 2.2 Lớp và thuộc tính phía Client

#### Bảng thành phần và thuộc tính hiển thị

| Lớp biên và trang / component cha | Thành phần hoặc thuộc tính hiển thị, kiểu | Gắn dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích xử lý |
|---|---|---|---|
| `RegisterScreen` → `RegisterPage` | `stepIndicator: StepIndicator` | `steps=["1. Tài khoản","2. Xác minh email","3. Hồ sơ"]`, `current=0` | Chỉ hiển thị |
| `RegisterPage` | `pausedAlert: InlineAlert` (`tone="warning"`) | Hiển thị khi `isRegistrationPaused === true` | Chỉ hiển thị |
| `RegisterPage` | `duplicateEmailAlert: InlineAlert` (`tone="danger"`) | Hiển thị khi `emailTakenError === true`; kèm `actions`: nút `"Đăng nhập"` và `"Quên mật khẩu"` | `onClick` → `navigate("/login")` / `navigate("/forgot-password")` |
| `RegisterPage` | `googleLoginButton: GoogleLoginButton` | Luôn hiển thị trên ngăn cách `"hoặc"`; `disabled={isRegistrationPaused \|\| isSubmitting}` | Ủy quyền luồng Google (xem biến thể `M01_google-registration`) |
| `RegisterPage` | `emailField: TextField` (`type="email"`) | `value={email}`, `error={fieldErrors.email}`, `disabled={isRegistrationPaused}` | `onChange(v)` → `setEmail(v)` và xóa `fieldErrors.email` |
| `RegisterPage` | `passwordField: TextField` (`type="password"`) | `value={password}` (không trim), `hint="8–64 ký tự, dùng được khoảng trắng và chữ có dấu"`, `error={fieldErrors.password}`, `disabled={isRegistrationPaused}` | `onChange(v)` → `setPassword(v)` (giữ nguyên khoảng trắng), nút mắt đổi `showPassword` |
| `RegisterPage` | `consentCheckbox: Checkbox` + `policyLink: Link` | `checked={consentAccepted}`, `error={fieldErrors.consent}`, nhãn theo `FR-M01-01.13`, `Link` tới `/policy` (`target="_blank"`) | `onChange(b)` → `setConsentAccepted(b)`; bấm `policyLink` → mở `PolicyPage` (`SCR-M01-09`) |
| `RegisterPage` | `submitButton: Button` (`variant="primary"`) | Nhãn `"Tạo tài khoản"`, `disabled={isRegistrationPaused}`, `busy={registerMutation.isPending}` | `onSubmit` → `handleEmailSubmit()` gọi `useRegisterMutation` |
| `RegisterPage` | `loginLink: Link` | `"Đã có tài khoản? Đăng nhập"` → `/login` | `navigate("/login")` |
| `VerifyEmailScreen` → `VerifyEmailPage` | `stepIndicator: StepIndicator` | `steps=[...]`, `current=1` | Chỉ hiển thị |
| `VerifyEmailPage` | `targetEmailText: string` | Hiển thị `"Chúng tôi đã gửi liên kết xác minh tới {pendingEmail}."` khi có `pendingEmail` | Chỉ hiển thị |
| `VerifyEmailPage` | `statusAlert: InlineAlert` | Hiển thị theo `verifyStatus`: `expired` (`warning`), `used` (`info` + nút `"Đăng nhập"`), `replaced` (`warning`), `resend_error` (`danger`) | Nút `"Đăng nhập"` trong `used` → `navigate("/login")` |
| `VerifyEmailPage` | `resendButton: Button` | Nhãn `"Gửi lại email"` (`variant="primary"`) khi `cooldownSeconds === 0`; disabled `"Gửi lại sau {cooldownSeconds} giây"` khi `cooldownSeconds > 0`; ẩn khi `verifyStatus === "verifying"` hoặc không có `pendingEmail` | `onClick` → `handleResend()` gọi `useResendVerificationMutation` |
| `AccountSetupScreen` → `AccountSetupPage` | `AvatarUpload`, `TextField(username)`, `TextField(displayName)`, `TextArea(bio)`, `Select(gradeLevel)`, `Button(Hoàn tất)` | Xem [M01-00 — Biểu đồ lớp Client bước 3](../M01_common/detail.md#biểu-đồ-lớp-client-cho-bước-3-scr-m01-03) | `useMe()` và `useCompleteSetupMutation()` |

#### Bảng thuộc tính và trạng thái ẩn phía Client

| Chủ sở hữu | Thuộc tính ẩn, kiểu và tính tùy chọn | Giá trị khởi tạo và nguồn | Cập nhật hoặc đặt lại | Nơi dùng, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `RegisterPage` | `email: string` (bắt buộc) | `""` | Cập nhật theo `emailField.onChange`; giữ nguyên khi có lỗi (QF-08) | Kiểm cục bộ + ánh xạ `RegisterRequest.email`; truyền sang `/register/verify` qua router state & `sessionStorage` |
| `RegisterPage` | `password: string` (bắt buộc) | `""` | Cập nhật theo `passwordField.onChange` (không gọi `.trim()`); xóa khỏi bộ nhớ khi unmount | Kiểm độ dài 8–64 ký tự + ánh xạ `RegisterRequest.password` |
| `RegisterPage` | `consentAccepted: boolean` (bắt buộc) | `false` | Cập nhật theo `consentCheckbox.onChange` | Bắt buộc `true` trước khi gửi; kiểm cùng `currentPolicy.id` |
| `RegisterPage` | `policyVersionId: number \| null` (tùy chọn khi đang tải) | Từ `useCurrentPolicy().data?.id ?? null` (`GET /api/v1/policies/current`) | Cập nhật khi query chính sách hoàn tất | Ánh xạ `RegisterRequest.policyVersionId` (nếu `null` khi bấm gửi → refetch rồi báo lỗi nếu chưa nạp được) |
| `RegisterPage` | `isRegistrationPaused: boolean` (bắt buộc) | Từ `usePublicConfig().data?.REGISTRATION_PAUSED ?? false` (`GET /api/v1/config/public`) | Cập nhật từ query config hoặc đặt `true` ngay nếu `POST /auth/register` trả `403 REGISTRATION_PAUSED` | Chuyển trạng thái màn hình sang `paused` |
| `RegisterPage` | `fieldErrors: Record<string, string>` (bắt buộc) | `{}` | Đặt theo kiểm cục bộ hoặc `ApiError.errors[]`; xóa theo từng trường khi gõ lại | Truyền vào `error` prop của `emailField`, `passwordField`, `consentCheckbox` |
| `RegisterPage` | `emailTakenError: boolean` (bắt buộc) | `false` | Đặt `true` khi `ApiError.code === "EMAIL_TAKEN"`; đặt `false` khi sửa `email` hoặc gửi lại | Điều khiển hiển thị `duplicateEmailAlert` |
| `VerifyEmailPage` | `pendingEmail: string \| null` (tùy chọn) | Ưu tiên: `location.state?.email` → `sessionStorage.getItem("ishare:pendingVerifyEmail")` → `meQuery.data?.email` (nếu có phiên `NONE`) → `null` | Lưu vào `sessionStorage` khi bước 1 thành công; xóa khi xác minh xong `200` | Hiển thị email đích và gửi `ResendVerificationRequest.email` |
| `VerifyEmailPage` | `token: string \| null` (tùy chọn) | `searchParams.get("token")` tại `/verify-email?token=…` | Đọc một lần lúc mount (`useRef` guard tránh gọi đúp trong React StrictMode) | Truyền vào `POST /api/v1/auth/verify-email` (`{ token, device }`) |
| `VerifyEmailPage` | `verifyStatus: "idle" \| "verifying" \| "expired" \| "used" \| "replaced" \| "resend_error"` | `"verifying"` nếu có `token`, ngược lại `"idle"` | Cập nhật theo `ApiError.code` & `ApiError.extra.reason` của `verifyEmail` hoặc lỗi `resendVerification` | Quyết định trạng thái artboard `default`/`expired`/`used`/`replaced`/`error` |
| `VerifyEmailPage` | `cooldownSeconds: number` (bắt buộc) | Từ `location.state?.resendCooldownSeconds ?? 0` | Giảm 1 mỗi giây bằng `setInterval`; đặt lại bằng `response.resendCooldownSeconds` (60) khi gửi lại thành công hoặc `ApiError.extra.retryAfterSeconds` khi nhận `429 RATE_LIMITED` | Chuyển trạng thái `cooldown` và khóa `resendButton` |
| `AccountSetupPage` | `username`, `displayName`, `bio`, `gradeLevel`, `avatarFile`, `avatarPreviewUrl`, `fieldErrors` | Xem [M01-00 Giai đoạn S2](../M01_common/detail.md#truy-vết-thiết-kế-fe-scr-m01-03) | Theo thao tác nhập/chọn ảnh/gửi | Đóng gói `FormData` gọi `PUT /api/v1/me/setup` |

---

### 2.3 Lớp, phương thức và truy cập dữ liệu phía Server

#### Danh mục lớp theo module, package và layer

| Module, package và layer | Lớp hoặc hợp đồng, chủ sở hữu cài đặt | Trách nhiệm |
|---|---|---|
| `common.controller` | `RequestGateFilter` (class), `ApiExceptionHandler` (`@RestControllerAdvice`), `ProblemWriter` (class), `PublicConfigController` (class) | Chặn `MAINTENANCE` cho `/auth/register` ẩn danh và kiểm `sid`/vai trò/allowlist cho `/me`, `/me/setup`; ánh xạ `BusinessException` và lỗi validation sang RFC 9457 `ProblemDetail`; phục vụ `GET /api/v1/config/public` |
| `common.service.interfaces` / `impl` | `FeatureSwitchService` / `FeatureSwitchServiceImpl`, `AccountGate` (SPI, cài đặt bởi `user.service.impl.AccountGateImpl`) | Đọc công tắc `MAINTENANCE_MODE`, `REGISTRATION_PAUSED` (có cache bộ nhớ); hợp đồng cổng tài khoản |
| `common.service` | `SmtpMailGateway` (class), `CloudinaryFileStorage` (class) | Gửi email magic link trực tiếp qua SMTP (không qua hàng đợi M07); upload/xóa ảnh avatar trên Cloudinary ở bước 3 |
| `user.controller` | `AuthController` (class), `MeController` (class), `PolicyController` (class), `RefreshCookies` (class), DTO HTTP (`RegisterRequest`, `RegisterResponse`, `ResendVerificationRequest`, `ResendVerificationResponse`, `VerifyEmailRequest`, `AuthResponse`, `SetupRequest`, `SetupResponse`, `MeResponse`, `PolicyVersionResponse`) | Nhận HTTP request, kiểm `@Valid`, đọc `CurrentUser`, đặt cookie `ISHARE_RT` (HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`, 30 ngày) và trả response DTO |
| `user.service.interfaces` / `impl` | `AuthService` / `AuthServiceImpl` | Nghiệp vụ đăng ký bước 1 (`register`): kiểm công tắc, mật khẩu, email trùng, chính sách, điều phối tạo `User` + `PolicyConsent` + `MagicLink` trong TX và gọi gửi SMTP sau commit |
| `user.service.interfaces` / `impl` | `EmailVerificationService` / `EmailVerificationServiceImpl` | Phát `MagicLink` (`createVerificationToken` trong TX + `deliverVerificationEmail` sau commit), gửi lại có giới hạn 60 giây trên `magic_links.sent_at` (`resend`), xác minh token 1 giờ / 1 lần / mới nhất (`verify`) |
| `user.service.interfaces` / `impl` | `SessionService` / `SessionServiceImpl`, `AccessTokenService` / `AccessTokenServiceImpl` | Tạo `LoginSession` (`open`), băm refresh token SHA-256, phát JWT HS256 1 giờ mang `sub`, `roles`, `sid` |
| `user.service.interfaces` / `impl` | `AccountService` / `AccountServiceImpl`, `PolicyService` / `PolicyServiceImpl`, `AccountGateImpl` | Đọc `GET /me`, hoàn tất bước 3 `completeSetup` (kiểm định danh, upload Cloudinary ngoài TX, lưu `User` + `Profile` trong TX, xóa cache gate), đọc `PolicyVersion` hiện hành, kiểm cổng tài khoản |
| `user.service` | `TokenHasher` (class), `UserErrorCode` (enum) | Sinh opaque token 32 byte base64url và băm SHA-256; định nghĩa mã lỗi `EMAIL_TAKEN`, `USERNAME_TAKEN`, `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED`, `REGISTRATION_PAUSED` *(đề xuất)* |
| `user.repository` | `UserRepository`, `ProfileRepository`, `MagicLinkRepository`, `LoginSessionRepository`, `PolicyVersionRepository`, `PolicyConsentRepository` (Spring Data JPA interfaces) | Truy vấn và lưu dữ liệu PostgreSQL; không có lớp `*RepositoryImpl` |
| `user.entity` | `User`, `Profile`, `MagicLink`, `LoginSession`, `PolicyVersion`, `PolicyConsent`, `VerificationLevel`, `MagicLinkPurpose` (kèm `UserRole`, `AccountStatus`, `GradeLevel` ở `vn.ishare.user`) | Thực thể JPA và bất biến miền (`User.createEmailUser`, `User.markEmailVerified`, `User.completeSetup`, `MagicLink.createVerification`, `MagicLink.markUsed`, `Profile.create`) |

#### Ánh xạ thao tác phân tích sang phương thức Server và truy cập dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu và nguồn | Đầu ra có kiểu và ý nghĩa | Mục đích, bên gọi và lỗi/ghi liên quan |
|---|---|---|---|---|
| `A00` | `PublicConfigController#publicConfig()` → `FeatureSwitchService#snapshot()` | Không | `Map<ConfigSwitchName, Boolean>` | `RegisterPage` nạp trạng thái `REGISTRATION_PAUSED`/`MAINTENANCE_MODE`; đọc từ cache/DB `config_switches`, không ghi |
| `A01` | `AuthController#register(@Valid RegisterRequest req)` → `AuthService#register(RegisterCommand cmd)` | `RegisterCommand(String email, String password, long policyVersionId)` từ JSON body | `RegisterResult(String email, Instant verificationSentAt, int resendCooldownSeconds)` → HTTP `201 Created` | Kiểm `MAINTENANCE_MODE` (filter + kiểm phòng vệ → `503 MAINTENANCE`), `REGISTRATION_PAUSED` (`403 REGISTRATION_PAUSED`), định dạng email & độ dài mật khẩu 8–64 (không trim → `400 VALIDATION_FAILED`), chính sách hiện hành (`PolicyVersionRepository.findById` so với bản mới nhất → `400 VALIDATION_FAILED`), trùng email (`UserRepository.existsByEmailIgnoreCase` + bắt ràng buộc duy nhất → `409 EMAIL_TAKEN`). Trong 1 TX (`TransactionTemplate`): lưu `User(ACTIVE, USER, NONE, passwordHash)`, `PolicyConsent(user, policyVersion, now)`, `MagicLink(EMAIL_VERIFICATION, sha256(rawToken), sentAt=now, isUsed=false)`. **Sau commit:** gọi `SmtpMailGateway.send(...)` |
| `A02` | `AuthController#verifyEmail(@Valid VerifyEmailRequest req)` → `EmailVerificationService#verify(String rawToken, String device)` | `rawToken: String` (body), `device: String` (body / `User-Agent`) | `AuthSessionResult(AuthResponse body, String rawRefreshToken)` → HTTP `200 OK` + `Set-Cookie: ISHARE_RT` | Tìm `MagicLink` bằng `MagicLinkRepository.findByToken(tokenHasher.hash(rawToken))` (nếu không thấy → `409 MAGIC_LINK_USED` / `NOT_FOUND`). Trong 1 TX: tải link mới nhất `findTopByUserIdAndPurposeOrderBySentAtDescIdDesc(userId, EMAIL_VERIFICATION)`; nếu `link.id < latest.id` → ném `409 MAGIC_LINK_USED` (`extra.reason="REPLACED"`, no write); nếu `link.isUsed()` hoặc `user.verificationLevel != NONE` → ném `409 MAGIC_LINK_USED` (`extra.reason="USED"`, no write); nếu `now.isAfter(link.sentAt.plusHours(1))` → ném `409 MAGIC_LINK_EXPIRED` (no write). Hợp lệ: `link.markUsed()`, `user.markEmailVerified()` (`NONE → EMAIL_VERIFIED`), `SessionService.open(userId, device)` lưu `LoginSession` + phát JWT 1 giờ (`nextStep = "SETUP"`). Sau commit: xóa cache `AccountGate` |
| `A03` | `AuthController#resendVerification(@Valid ResendVerificationRequest req)` → `EmailVerificationService#resend(String email)` | `email: String` (body; chuẩn hóa `trim().toLowerCase(Locale.ROOT)`) | `ResendResult(Instant sentAt, int resendCooldownSeconds)` → HTTP `200 OK` | Kiểm `MAINTENANCE_MODE` (`503 MAINTENANCE`); **không** chặn khi `REGISTRATION_PAUSED=true` (`FR-M01-01.09`). Tìm `UserRepository.findByEmailIgnoreCase(email)`: nếu không tồn tại hoặc không ở `ACTIVE + NONE` → trả `200` ẩn danh không gửi email (chống lộ tài khoản). Nếu là `ACTIVE + NONE`: trong 1 TX khóa nhẹ bằng `findTopByUserIdAndPurposeOrderBySentAtDescIdDesc`: nếu `Duration.between(latest.sentAt, now) < 60s` → ném `429 RATE_LIMITED` kèm `retryAfterSeconds` + header `Retry-After` (no write); ngược lại gọi `MagicLinkRepository.invalidateUnusedByUserAndPurpose(userId, EMAIL_VERIFICATION)` (`UPDATE magic_links SET is_used = true WHERE user_id = :uid AND purpose = 'EMAIL_VERIFICATION' AND is_used = false`), lưu `MagicLink` mới (`sentAt = now`, `token = sha256(rawToken)`). **Sau commit:** gọi `SmtpMailGateway.send(...)` |
| `A10`, `A11`, `A12` | `PolicyController#current()`, `MeController#me()`, `MeController#completeSetup(...)` | Xem [M01-00](../M01_common/detail.md#hợp-đồng-và-giai-đoạn-dùng-chung) | `PolicyVersionResponse`, `MeResponse`, `SetupResponse` | Dùng chung cho cả hai biến thể |

---

### 2.4 Thực thể và biểu đồ lớp kết quả

#### Ánh xạ thực thể với CD-M01/M02 và DB-M01/M02

| Thực thể (`CD`) | Bảng (`DB`) | Trường đọc/ghi trong biến thể email | Ghi chú ràng buộc và cột dẫn xuất |
|---|---|---|---|
| `User` (`CD-M01`) | `users` (`DB-M01`) | `id` (PK), `email` (UNIQUE, chuẩn hóa chữ thường), `password` (`text`, lưu chuỗi băm BCrypt — `DD-M01-01`), `username` (`varchar(20)`, bước 3, duy nhất theo `lower(username)`), `displayName` (`varchar(50)`, bước 3, đã trim), `role` (`USER`), `status` (`ACTIVE`), `verificationLevel` (`NONE → EMAIL_VERIFIED → SETUP_COMPLETED`), `createdAt` (`Instant` UTC), `isRoot` (`false`), `totalPoints` (`0`) | `googleLink`, `deactivatedAt` giữ `null`; `isGoogleAccount` là cột dẫn xuất đã loại ở DB (`password == null`) |
| `MagicLink` (`CD-M01`) | `magic_links` (`DB-M01`) | `id` (PK), `user` (`user_id` FK `R-M01-01`), `purpose` (`EMAIL_VERIFICATION`), `token` (`text`, lưu SHA-256 của token gốc — `ARCH-001` §5.7.3), `sentAt` (`timestamptz`, nguồn tính hạn 1 giờ và cooldown 60 giây), `isUsed` (`boolean`) | `expiresAt` đã loại ở DB (`DB-M01` §5.1), tính tại tầng service là `sentAt.plus(Duration.ofHours(1))` |
| `LoginSession` (`CD-M01`) | `login_sessions` (`DB-M01`) | `id` (PK, nhúng vào JWT claim `sid`), `user` (`user_id` FK `R-M01-03`), `device` (`text`), `accessExpiresAt` (`now + 1h`), `refreshToken` (`text`, lưu SHA-256), `refreshExpiresAt` (`now + 30d`) | Tạo mới tại bước xác minh email thành công (`A02`) |
| `PolicyVersion` (`CD-M01`) | `policy_versions` (`DB-M01`) | `id` (PK), `version` (`text`), `content` (`text`), `releasedAt` (`timestamptz`) | `isCurrent` đã loại ở DB, suy ra từ `ORDER BY released_at DESC LIMIT 1` |
| `PolicyConsent` (`CD-M01`) | `policy_consents` (`DB-M01`) | `id` (PK), `user` (`user_id` FK `R-M01-04`), `policyVersion` (`policy_version_id` FK `R-M01-05`), `agreedAt` (`timestamptz`) | Ghi mới cùng giao dịch tạo `User` ở bước 1 (`FR-M01-01.14`) |
| `Profile` (`CD-M02`) | `profiles` (`DB-M02`) | `id` (PK), `user` (`user_id` FK UNIQUE `R-M02-01` / `R-M01-09`), `avatar` (`text`, URL Cloudinary hoặc `null`), `bio` (`text`, ≤155 grapheme kiểm ở tầng ứng dụng — `DD-M02-01`), `gradeLevel` (`varchar(30)`, `GRADE_10..12` hoặc `null`) | Tạo mới tại bước 3 (`A12`); `followerCount`/`followingCount` đã loại ở DB |
| `ConfigSwitch` (`CD-M10` / `common`) | `config_switches` | `name` (`REGISTRATION_PAUSED`, `MAINTENANCE_MODE`), `status` (`ON`/`OFF`) | Chỉ đọc qua `FeatureSwitchService` |

- **Biểu đồ lớp kết quả (thiết kế chi tiết):**
  - Biểu đồ lớp Client hợp nhất của biến thể email: [Chi tiết triển khai — Biểu đồ lớp Client](detail.md#biểu-đồ-lớp-client) (`diagrams/client-classes.svg`).
  - Biểu đồ lớp Server hợp nhất của biến thể email: [Chi tiết triển khai — Biểu đồ lớp Server](detail.md#biểu-đồ-lớp-server) (`diagrams/server-classes.svg`).
  - Các biểu đồ này được nhúng trực tiếp trong [Báo cáo thiết kế mục 5.1.2](report.md#512-biểu-đồ-lớp).

#### Giả định triển khai theo mã SC GAP và phụ thuộc DB/CD

| Mã GAP / phụ thuộc | Nội dung nguồn | Giả định và xử lý triển khai |
|---|---|---|
| `GAP-SC-M01-001` | `US-M01` nêu nhập lại mật khẩu nhưng `FR-M01-01` và artboard `SCR-M01-01` chỉ có một ô mật khẩu kèm nút Hiện/Ẩn | Giữ đúng 1 ô mật khẩu theo `FR-M01-01` và artboard `SCR-M01-01`; không thêm ô nhập lại nếu FR chưa bổ sung |
| `GAP-SC-M01-002` | FR chưa nêu rõ thời điểm cấp phiên cho bước 3 | Áp dụng `ARCH-001` v0.5 §8.1: bước 1 chưa cấp phiên; bước 2 (`POST /auth/verify-email`) cấp phiên sau khi nâng `EMAIL_VERIFIED` |
| `GAP-SC-M01-004` | FR dùng "quá 1 giờ" vs "còn hạn" cho biên thời gian của magic link | Quy ước `now.isAfter(sentAt.plus(Duration.ofHours(1)))` là hết hạn (đúng mốc tròn 1 giờ vẫn hợp lệ) — `(đề xuất thiết kế)` |
| `GAP-SC-M01-008` | Email giao dịch (magic link) không thuộc hàng đợi retry của M07; chưa rõ xử lý khi gửi SMTP thất bại | Gửi trực tiếp qua `SmtpMailGateway` sau commit TX (`ARCH-001` §5.7.5). Nếu SMTP lỗi sau commit: ở bước 1 trả `201` kèm `verificationEmailSent: false` để người dùng sang `/register/verify` bấm gửi lại (`(đề xuất thiết kế)`); ở gửi lại trả `503` hiển thị `SCR-M01-02--error` (xem chi tiết committed non-2xx ở `detail.md`) |
| Phụ thuộc DB chờ cập nhật | `downstream-changes.md` §1.3 & `ARCH-001` §5.21 | Chờ cập nhật `DB-M01`/migration: chỉ mục duy nhất `lower(users.username)`, chỉ mục `magic_links(user_id, purpose, sent_at DESC)`, `UNIQUE` trên `magic_links(token)`, và khuyến nghị `lower(users.email)` |
