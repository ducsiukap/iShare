<!-- [Vietnamese Doc] Report rút từ M01-02-google-registration-detail.md. -->

# 5. Thiết kế cho từng module

## 5.2. Đăng ký tài khoản bằng Google (M01)

[Vietnamese Doc] — Bản thiết kế chờ duyệt, ngày 2026-12-05.

Guest bấm "Tiếp tục với Google" trên trang Đăng ký, hoặc trên trang Đăng nhập khi email Google chưa có tài khoản. Google trả danh tính đã xác thực. Hệ thống yêu cầu đánh dấu cùng ô đồng ý như khi đăng ký bằng email, rồi tạo tài khoản Google đã xác minh email, không có mật khẩu, và đăng nhập thiết bị. Người dùng đặt username và có thể sửa tên hiển thị lấy từ Google để hoàn tất đăng ký. Email Google đã thuộc một tài khoản thì không tạo tài khoản mới mà chuyển sang hành trình đăng nhập.

Căn cứ: [FR-M01 v1.10](../../../../../../../docs/specs/fr/FR-M01.md) §5.4, [SC-M01-001](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) E16–E26, UC-M01-004/003. [Kết quả phân tích–thiết kế](M01-02-google-registration-analysis-design.md) · [Detail triển khai](M01-02-google-registration-detail.md) · [Phần chung](../M01_common/M01-00-common-detail.md).

### 5.2.2. Biểu đồ lớp

| Phía | Lớp và trách nhiệm |
|---|---|
| Client | `GoogleLoginButton` lấy ID token từ Google Identity Services, gửi pha 1 và giữ token để gửi pha 2. `GoogleSignupConsentDialog` hiện email, tên Google và ô đồng ý. `RegisterPage` điều hướng sang bước 3 với tên điền sẵn. `SharedAuth.loginWithGoogle` gọi server và lưu token. `AccountSetupPage` hoàn tất bước 3. |
| Server | `AccountWorkflowController` là điểm vào duy nhất của `POST /auth/google`. `AccountWorkflowService` kiểm ID token ngoài giao dịch (`GoogleIdTokenVerifier`), rồi gọi `AuthService.signInWithGoogle`. Trong giao dịch, service này chọn nhánh: tài khoản đã có, cần đồng ý, hoặc tạo mới. Khi tạo mới, `SignupGuard` kiểm công tắc, `PolicyService` lưu đồng ý, `SessionService` mở phiên. |

Endpoint chạy hai pha. Pha 1 không có đồng ý thì nhận `409 SIGNUP_CONSENT_REQUIRED` và không có dữ liệu nào được ghi. Pha 2 gửi lại đúng ID token kèm phiên bản đã đồng ý, rồi nhận `201` cùng tên điền sẵn. Server không giữ trạng thái chờ giữa hai pha.

#### Lớp phía client

Sơ đồ dùng chung với biến thể email. Biến thể này dùng `GoogleLoginButton`, `GoogleSignupConsentDialog` và `AccountSetupPage`.

[![Biểu đồ lớp client của tính năng Đăng ký tài khoản](../M01_common/diagrams/M01-00-client-classes.svg)](../M01_common/diagrams/M01-00-client-classes.svg)

#### Lớp phía server

[![Biểu đồ lớp server hợp nhất của đăng ký bằng Google](diagrams/M01-02-server-classes.svg)](diagrams/M01-02-server-classes.svg)

### 5.2.3. Biểu đồ tuần tự

1. **Nhận danh tính** (E16.1–E16.3). Google trả ID token. Người dùng hủy hoặc Google lỗi thì client báo lỗi và không gọi server (GAP-SC-M01-007).
2. **Pha 1** (E16.4, E20). Server kiểm ID token. Email đã có tài khoản thì chuyển sang đăng nhập (SC-M01-007). Email mới thì trả `409 SIGNUP_CONSENT_REQUIRED` kèm email, tên Google và phiên bản chính sách.
3. **Đồng ý** (E16.5, E17, E21). Hộp thoại chỉ cho tạo khi đã đánh dấu. Hủy thì không có tài khoản. Liên kết chính sách mở ở tab mới.
4. **Pha 2** (E16.6, E18, E19). Server kiểm bảo trì (503), tạm dừng đăng ký (403) và phiên bản (409). Sau đó tạo tài khoản ACTIVE/EMAIL_VERIFIED/USER có `google_link`, lưu đồng ý, mở phiên và trả `201`.
5. **Bước 3** (E16.7–E16.8, E22–E26). Giống biến thể email, với ô tên hiển thị điền sẵn tên Google.

Ca kiểm tra theo từng nhánh SC: [detail §5.1](M01-02-google-registration-detail.md#51-ca-kiểm-tra-theo-sc).

#### Phía client

[![Tuần tự client của đăng ký bằng Google](diagrams/M01-02-fe-google-sequence.svg)](diagrams/M01-02-fe-google-sequence.svg)

Bước 3 thiết lập tài khoản (dùng chung):

[![Tuần tự client của bước 3 thiết lập tài khoản](../M01_common/diagrams/M01-00-fe-setup-sequence.svg)](../M01_common/diagrams/M01-00-fe-setup-sequence.svg)

#### Phía server

[![Tuần tự server của đăng ký bằng Google](diagrams/M01-02-be-google-sequence.svg)](diagrams/M01-02-be-google-sequence.svg)

Bước 3 thiết lập tài khoản (dùng chung):

[![Tuần tự server của bước 3 thiết lập tài khoản](../M01_common/diagrams/M01-00-be-setup-sequence.svg)](../M01_common/diagrams/M01-00-be-setup-sequence.svg)

Các điểm cần duyệt:

- Sửa ARCH-001 §5.8 và §6.6 cho lệnh Google hai pha (C1).
- Đổi gốc package thành `vn.ishare`, chuyển skeleton backend sang kiểm ID token (C5).
- Bổ sung hộp thoại đồng ý vào bàn giao UI (D2).
- Chốt thứ tự kiểm công tắc ở pha 1 (A-08).

Xem [detail §5](M01-02-google-registration-detail.md#5-kiểm-tra-gap-và-quyết-định-còn-mở).
