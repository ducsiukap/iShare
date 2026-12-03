# Bước 1 — Phạm vi đợt

[Vietnamese Doc]

**Mục tiêu:** chốt đợt này làm những màn hình nào, mỗi màn hình cần trạng thái gì, gọi endpoint nào, dùng component
nào, chữ nào; gom mọi câu hỏi trước khi viết code.

## Đầu vào

- Đợt người dùng chọn (một feature hoặc vài màn hình). Chưa chọn → đề xuất theo thứ tự ở SKILL.md, có lý do (backend
  đã có module nào, màn hình nào phụ thuộc màn hình nào).
- `python3 $SK/tools/check_frontend.py --root $FE --summary` — trang tạm còn lại.

## Làm

1. **Màn hình.** Với mỗi màn hình của đợt, đọc:
   - hàng của nó trong `routes.md` (đường dẫn, vai trò, khung, component chính, artboard);
   - mục của nó trong `screen-inventory.md` (trạng thái phải làm, FR/UC/SC truy vết);
   - artboard mặc định và các artboard trạng thái trên canvas (bản sao `docs/resources/design/canvas/giao-dien/`);
   - FR của module (chức năng, BR, giới hạn), UC và SC liên quan (luồng, câu chữ lỗi, thông báo).
   Màn hình không có đường dẫn riêng (hộp thoại, ngăn) đi cùng trang chứa nó.
2. **Hợp đồng API.** Đọc ARCH-001 §7.5 (hàng của feature) và §6. Mở controller và record DTO của module trong
   `source/backend/` để lấy đường dẫn, phương thức, trường, mã lỗi thật. Lập bảng endpoint: đường dẫn, dùng ở màn hình
   nào, có ở backend chưa. Endpoint thiếu hoặc lệch ARCH → ghi vào câu hỏi.
3. **Component.** Liệt kê component UI Kit cần cho từng màn hình (đối chiếu cột "Component chính" và artboard). Thành
   phần riêng của feature (hộp thoại, ngăn, khối) đặt tên theo bảng §7.5. Thứ không có trong UI Kit → câu hỏi (không
   tự vẽ).
4. **Sự kiện thời gian thực.** Sự kiện SSE nào màn hình phải nghe (ARCH §6.9).
5. **Chữ.** Đếm chữ cần thêm vào `vi.json` (nhãn, thông báo, lỗi `errors.<CODE>`, kiểu liệt kê). Chữ không tìm thấy
   trong artboard/SC/FR → câu hỏi.
6. **Phân quyền.** Guard của trang (đã có trong `routes.tsx`) và quyền theo dữ liệu (ai thấy nút nào).
7. Ghi mục "Đợt N" vào `.agents/.claude/coding/FRONTEND.md` theo `output/slice-template.md`; cập nhật frontmatter
   (`dot_hien_tai: N`, `buoc_hien_tai: 1`).

## Tự kiểm trước cổng

- [ ] Mỗi màn hình có đủ danh sách trạng thái từ `screen-inventory.md`.
- [ ] Mỗi endpoint có nguồn (ARCH §7.5 hoặc controller), ghi rõ "chưa có ở backend" nếu chưa có.
- [ ] Không có màn hình, nút, trạng thái nào ngoài nguồn.
- [ ] Câu hỏi có đề xuất và lý do.

## Cổng

Gửi theo mẫu cổng của SKILL.md. "Kết quả" gồm: danh sách màn hình + số trạng thái, số endpoint (có / chưa có), số
khóa chữ mới, thành phần riêng sẽ tạo. Dừng, chờ người dùng duyệt phạm vi và trả lời câu hỏi.
