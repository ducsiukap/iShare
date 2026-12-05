# MessageBubble

Tin nhắn trong cuộc trò chuyện: tin của người khác bên trái, của mình bên phải nền `primary-soft`.

**Dùng khi:** Cuộc trò chuyện 1-1 và nhóm chat (SCR-M16-02).

**Không dùng khi:** bình luận bài (dùng Comment).

## Biến thể và trạng thái

- Nhóm chat: tên người gửi trên tin đầu của chuỗi; 1-1: không có tên.
- Dưới tin mới nhất: "Đã gửi" hoặc avatar người đã đọc; tin cũ hơn không có trạng thái. Tin đã thu hồi: khung nét đứt, chữ nghiêng "Tin nhắn đã bị thu hồi".
- Người gửi đã xóa tài khoản: "[Người dùng đã xóa]"; đang vô hiệu hóa: "Tài khoản tạm thời vô hiệu hoá", avatar mặc định; đang bị ban: như tài khoản thường (FR-M16-04.07, .11, .12).
- Không có tin hệ thống (FR không quy định); dải ngày ngăn theo ngày.
- Đang đọc tin cũ mà có tin mới: nút "Tin mới" để nhảy xuống (SC-M16-003).

## Cần cung cấp

- Nội dung, người gửi (và trạng thái tài khoản), thời điểm, mốc đã đọc của các thành viên, đã thu hồi.

## Khả năng truy cập

- Danh sách tin có `role="log"` và `aria-live="polite"`; thời điểm đọc được.

## Class và token

`is-msgs`, `is-msg`, `is-msg--out`, `is-bubble`, `is-msg__meta`, `is-msg--recalled`, `is-datesep` (`is-sysmsg` còn trong CSS nhưng không dùng) · token `primary-soft`, `surface`, `line`, `bg`, `body-comment`.
