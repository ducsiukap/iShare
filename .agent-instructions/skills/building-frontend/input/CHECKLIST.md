# Checklist trước cổng

[Vietnamese Doc] — Rà bằng mắt và bằng tay những gì `check_frontend.py` không bắt được. Sàn chất lượng giống phase
Design (`.agent-instructions/skills/designing-ui/input/QUALITY-FLOOR.md`, `ANTI-PATTERNS.md`).

## A. Đúng nguồn

- [ ] Mọi màn hình của đợt khớp artboard mặc định và **đủ trạng thái** liệt kê trong `screen-inventory.md` (trống, lỗi,
      đang tải, không có quyền, các trạng thái nghiệp vụ…).
- [ ] Chữ trên giao diện đúng nguyên văn artboard / SC; không câu tự viết.
- [ ] Không có nút, trường, tính năng ngoài FR (ví dụ đã kiểm: không Accepted Answer, không downvote, không ảnh bìa,
      không chèn ảnh trong bài).
- [ ] Luật nghiệp vụ hiển thị đúng (giới hạn số Tag/Chủ đề, độ dài, ai thấy nút nào, khi nào khóa).

## B. Đúng thiết kế (không "dáng AI")

- [ ] Chỉ component UI Kit + token; không màu, cỡ chữ, bóng, bo góc, gradient, hiệu ứng mới.
- [ ] Không emoji làm icon, không "→" trong nút, không nhãn viết hoa dày đặc, không card lồng card.
- [ ] Bố cục đúng khung (`two` / `three` / `chat` / `admin` / `admin3` / center) như cột "Khung" của `routes.md`.
- [ ] Đúng ở cả theme sáng và tối (đổi trong menu tài khoản).
- [ ] Không vỡ ở bề rộng 1280px (máy tính; chưa làm điện thoại — DD-UI-02).

## C. Truy cập (WCAG 2.2 AA)

- [ ] Đi hết màn hình bằng bàn phím: thứ tự Tab hợp lý, thấy vòng focus, Esc đóng hộp thoại/menu, focus trả về nút mở.
- [ ] Mọi ô nhập có nhãn; lỗi nối `aria-describedby`; nút chỉ icon có `aria-label` (số đếm nằm trong nhãn).
- [ ] Mỗi trang một `h1`, tiêu đề không nhảy cấp.
- [ ] Trạng thái không chỉ dựa vào màu (luôn có chữ hoặc icon kèm nhãn).
- [ ] Danh sách cập nhật động (kết quả lọc, tin nhắn) có `aria-live` đúng chỗ (component đã có thì dùng đúng prop).

## D. Dữ liệu và lỗi

- [ ] Tải lần đầu, tải thêm, làm mới sau thao tác đều đúng (cache React Query cập nhật, không cần F5).
- [ ] Lỗi ô nhập hiện dưới đúng ô, dữ liệu đã nhập còn nguyên.
- [ ] Lỗi nghiệp vụ hiện đúng chữ `errors.<CODE>`; không lộ `detail` tiếng Anh của backend.
- [ ] Thao tác bấm nhanh hai lần không gửi hai lần (nút `busy` / `disabled`).
- [ ] Sự kiện SSE của đợt (nếu có) cập nhật giao diện ở tab khác.

## E. Bằng chứng

- [ ] `check_frontend.py` ERROR=0 (WARN còn lại có lý do).
- [ ] `npm run lint`, `npm test`, `npm run build` qua — chạy lại ngay trước cổng bước 3.
- [ ] Đã chạy thử `npm run dev` (có backend thì chạy cả backend) và đi qua từng trạng thái; ghi trạng thái nào chưa xem
      được (ví dụ cần dữ liệu backend chưa có).
