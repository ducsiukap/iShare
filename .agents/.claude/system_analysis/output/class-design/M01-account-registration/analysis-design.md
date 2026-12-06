# Phân tích và thiết kế — Đăng ký tài khoản

## 1. Phân tích

### 1.1 Phạm vi và biến thể
[FR-M01](../../../../../../docs/specs/fr/FR-M01.md) · [US-M01](../../../../../../docs/specs/us/US-M01.md) · [SC-M01](../../../../../../docs/specs/scenarios/M01/SC-M01.md) · [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md) ? [CD-M01](../../data-model/cd/CD-M01.md) ? [DB-M01](../../data-model/db/DB-M01.md) ? [Danh m?c m?n h?nh](../../../../../../docs/specs/design/screen-inventory.md). FR v1.10 ?? ch?t. UC-M01-001/SC-M01-001 từ Guest chấp nhận chính sách đến người dùng SETUP_COMPLETED. Kênh email tạo NONE, kiểm bằng magic link; Google xác minh danh tính từ provider, tạo ngay EMAIL_VERIFIED chỉ sau consent, chuyển tài khoản đã tồn tại sang UC-M01-015. Cả hai dùng thiết lập định danh chung. Tạm dừng tạo mới không chặn bước còn thiếu của tài khoản đã tạo.

### 1.2 Màn hình, thành phần và thuộc tính

| Bước | Boundary / thành phần | in | out | sub | State ẩn |
|---|---|---|---|---|---|
| M1–M4 | RegisterPage với email form, nút Google, hộp chính sách | email, password, xác nhận, đồng ý | điều khoản, lỗi trường, nhắc kiểm tra email | đăng ký, mở Google, gửi lại | policyVersionId, loading, resendAvailableAt, registrationContext |
| M5–M6 | VerifyEmailPage | raw token trên đường dẫn | đã xác minh hoặc link sai/ hết hạn/ đã dùng | mở link, tiếp tục | raw token, pending, phiên mới |
| M7–M8 | AccountSetupPage và AppGate | username, display name, ảnh, lớp, bio | lỗi từng trường, thông tin hiển thị | lưu và tiếp tục | field errors, upload reference, verificationLevel |
| E16–E20 | RegisterPage với consent Google | credential và xác nhận consent | yêu cầu consent hoặc kết quả chuyển bước | xác nhận, quay lại đăng nhập hiện có | context có TTL, chưa tạo user |

### 1.3 Lớp và phép nghiệp vụ

| Bước nguồn | Owner | Input → Output |
|---|---|---|
| M4 | AuthService | email/password/version → User NONE + consent + yêu cầu email |
| M5–M6 | EmailVerificationService và SessionService | token/device → User EMAIL_VERIFIED và phiên, hoặc kết quả từ chối |
| E16 | AuthService | danh tính Google đã kiểm và consent → User EMAIL_VERIFIED hoặc bàn giao |
| M7–M8 | AccountService | userId + setup → User SETUP_COMPLETED + Profile tùy chọn |

### 1.4 Mô hình nghiệp vụ

```mermaid
classDiagram
class TaiKhoan {
  email
  mucXacMinh
}
class DongYChinhSach {
  phienBan
  thoiDiem
}
class LienKetXacMinh {
  mucDich
  tinhTrang
}
class HoSo {
  tenHienThi
  thongTinTuyChon
}
class PhienDangNhap {
  thietBi
  hanDung
}
TaiKhoan "1" --> "*" DongYChinhSach
TaiKhoan "1" --> "*" LienKetXacMinh
TaiKhoan "1" --> "*" PhienDangNhap
TaiKhoan "1" --> "0..1" HoSo
```

![Khái niệm tài khoản, xác minh và đồng ý](diagrams/m01-analysis.svg)

## 2. Thiết kế

1. Gắn state email/Google vào RegisterPage và state thiết lập vào AccountSetupPage. Lấy policyVersion từ query, chỉ gửi input sau consent, phân tuyến bằng verificationLevel đã nhận từ server.
2. Bổ sung kiểm dữ liệu CAS/unique trong lớp ghi của User và khóa thứ tự account trước link cho resend/verify. Sau khi commit mới hiện quyền truy cập và dùng cookie.
3. Đặt consent và hàng email vào giao dịch tạo; tạo User từ Google chỉ sau consent, đưa email đã tồn tại sang UC-M01-015. Ghi hồ sơ tùy chọn cùng lần đổi SETUP_COMPLETED, bù avatar mới chưa được gắn nếu ghi thất bại.
4. Đọc [chữ ký, UML thiết kế và các ca xác nhận](detail.md), [bản tóm tắt](report.md).

## 3. Đối chiếu nguồn

SC-M01-001 E17 và E20 đòi Google có consent trước ghi mới và chuyển tài khoản đã có; chữ ký Google trong ARCH chỉ mô tả token/device. Dùng một hợp đồng theo hai giai đoạn cùng route, ghi đề xuất mở rộng request để giữ cả hai hành vi của SC. Context, cách lưu hàng email và ánh xạ lỗi Google là lựa chọn thiết kế nội bộ.