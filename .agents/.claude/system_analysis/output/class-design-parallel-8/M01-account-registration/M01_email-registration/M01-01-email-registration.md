<!-- [Vietnamese Doc] Report rút từ M01-01-email-registration-detail.md. -->

# 5. Thiết kế cho từng module

## 5.1. Đăng ký tài khoản bằng email (M01)

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

Guest mở trang Đăng ký, nhập email và mật khẩu, đánh dấu đồng ý Điều khoản và Chính sách quyền riêng tư. Hệ thống tạo tài khoản ở mức "chưa xác minh" và gửi liên kết xác minh có hạn 1 giờ. Người dùng mở liên kết (hoặc xin gửi lại sau ít nhất 60 giây) thì email được xác minh và thiết bị được đăng nhập. Sau đó người dùng đặt username, tên hiển thị và các thông tin tùy chọn để hoàn tất đăng ký.

Căn cứ: [FR-M01 v1.10](../../../../../../../docs/specs/fr/FR-M01.md), [SC-M01-001](../../../../../../../docs/specs/scenarios/M01/SC-M01.md), UC-M01-001/002/016/003. [Kết quả phân tích–thiết kế](M01-01-email-registration-analysis-design.md) · [Detail triển khai](M01-01-email-registration-detail.md) · [Phần chung](../M01_common/M01-00-common-detail.md).

### 5.1.2. Biểu đồ lớp

| Phía | Lớp và trách nhiệm |
|---|---|
| Client | `RegisterPage` giữ form bước 1 và phiên bản chính sách cần đồng ý. `VerifyEmailPage` vừa là trang chờ (gửi lại email), vừa xử lý magic link. `AccountSetupPage` giữ form bước 3. Các hàm gọi server nằm ở `UserApi` qua `SharedApi.apiFetch`. Token được lưu qua `SharedAuth`. |
| Server | `AuthController` nhận ba lệnh bước 1, gửi lại và xác minh. `AuthService` tạo tài khoản sau khi `SignupGuard` kiểm bảo trì và tạm dừng đăng ký. `EmailVerificationService` sở hữu vòng đời magic link (phát, làm mất hiệu lực link cũ, kiểm hạn và dùng một lần) và gửi email qua `SmtpMailGateway`. `SessionService` mở phiên khi xác minh. `MeController` và `AccountService` hoàn tất bước 3. |

`User` sở hữu các chuyển mức NONE → EMAIL_VERIFIED → SETUP_COMPLETED. `MagicLink` sở hữu bất biến hết hạn và dùng một lần. Mỗi lần đăng ký ghi một `PolicyConsent` gắn với phiên bản chính sách hiện hành. Mọi lệnh ghi đều chạy trong một giao dịch. Bước 1 gửi email sau khi commit, còn lệnh gửi lại gửi email ngay trong giao dịch để link cũ không bị mất khi gửi thất bại.

#### Lớp phía client

`in` là phần nhập hoặc chọn, `out` là phần hiển thị, `sub` là thao tác của người dùng. Các thuộc tính còn lại là state nội bộ. Sơ đồ dùng chung với biến thể Google.

[![Biểu đồ lớp client của tính năng Đăng ký tài khoản](../M01_common/diagrams/M01-00-client-classes.svg)](../M01_common/diagrams/M01-00-client-classes.svg)

#### Lớp phía server

Dấu `?` chỉ thuộc tính có thể rỗng, `$` chỉ factory tĩnh của entity.

[![Biểu đồ lớp server hợp nhất của đăng ký bằng email](diagrams/M01-01-server-classes.svg)](diagrams/M01-01-server-classes.svg)

### 5.1.3. Biểu đồ tuần tự

1. **Bước 1** (SC-M01-001 M1–M4). Trang tải phiên bản chính sách hiện hành. Client chặn sớm lỗi định dạng và lỗi chưa đồng ý. Server kiểm bảo trì (503) và tạm dừng đăng ký (403), kiểm phiên bản (409), kiểm email trùng (409 `EMAIL_TAKEN`). Sau đó server tạo tài khoản ACTIVE/NONE/USER, lưu đồng ý, phát magic link, commit và gửi email (E1–E6).
2. **Chờ và gửi lại** (E42–E44). Trang chờ hiện email. Gửi lại khi chưa đủ 60 giây thì nhận `429 RESEND_TOO_SOON`. Gửi thành công thì link cũ mất hiệu lực. Gửi lỗi thì rollback, link cũ vẫn dùng được.
3. **Mở link** (M5–M6, E8–E10, E38–E41). Link còn hạn và chưa dùng thì tài khoản lên EMAIL_VERIFIED và thiết bị nhận phiên. Link hết hạn hoặc đã bị thay thì trang hiện trạng thái hết hạn và nút Gửi lại. Link đã dùng thì trang dẫn sang Đăng nhập.
4. **Bước 3** (M7–M8, E11–E15, E27–E37). Server kiểm toàn bộ trường trước khi ghi. Username trùng, kể cả với tài khoản đã xóa, trả 409. Lưu username, tên hiển thị đã cắt khoảng trắng và hồ sơ, rồi chuyển SETUP_COMPLETED.

Ca kiểm tra theo từng nhánh SC: [detail §5.1](M01-01-email-registration-detail.md#51-ca-kiểm-tra-theo-sc).

#### Phía client

Đăng ký và chờ xác minh:

[![Tuần tự client của bước 1 và gửi lại email xác minh](diagrams/M01-01-fe-register-sequence.svg)](diagrams/M01-01-fe-register-sequence.svg)

Mở magic link:

[![Tuần tự client khi mở magic link xác minh](diagrams/M01-01-fe-verify-sequence.svg)](diagrams/M01-01-fe-verify-sequence.svg)

Bước 3 thiết lập tài khoản (dùng chung):

[![Tuần tự client của bước 3 thiết lập tài khoản](../M01_common/diagrams/M01-00-fe-setup-sequence.svg)](../M01_common/diagrams/M01-00-fe-setup-sequence.svg)

#### Phía server

Bước 1 tạo tài khoản:

[![Tuần tự server của bước 1 đăng ký bằng email](diagrams/M01-01-be-register-sequence.svg)](diagrams/M01-01-be-register-sequence.svg)

Gửi lại email xác minh:

[![Tuần tự server khi gửi lại email xác minh](diagrams/M01-01-be-resend-sequence.svg)](diagrams/M01-01-be-resend-sequence.svg)

Xác minh email:

[![Tuần tự server khi xác minh email bằng magic link](diagrams/M01-01-be-verify-sequence.svg)](diagrams/M01-01-be-verify-sequence.svg)

Bước 3 thiết lập tài khoản (dùng chung):

[![Tuần tự server của bước 3 thiết lập tài khoản](../M01_common/diagrams/M01-00-be-setup-sequence.svg)](../M01_common/diagrams/M01-00-be-setup-sequence.svg)

Các điểm cần duyệt cùng baseline:

- Thêm mã lỗi đề xuất vào ARCH-001 §6.5.
- Đổi `resend(userId)` thành `resend(email)`.
- Kiểm bảo trì trong lệnh tạo tài khoản.
- Unique index `lower(username)`.
- Bỏ link "Đổi email" khỏi bàn giao UI.

Xem [detail §5](M01-01-email-registration-detail.md#5-kiểm-tra-gap-và-quyết-định-còn-mở).
