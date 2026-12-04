# Bước 2 — Làm

[Vietnamese Doc]

**Mục tiêu:** thay trang tạm của đợt bằng màn hình thật, đủ trạng thái, nối API, theo `input/CONVENTIONS.md`.

## Đầu vào

- Mục "Đợt N" đã duyệt trong `FRONTEND.md` (kèm câu trả lời của người dùng).
- `input/CONVENTIONS.md`, `input/CHECKLIST.md`, `src/shared/ui/index.ts`, `UI-KIT.md` (props của component dùng tới).

## Làm (theo thứ tự)

1. **`types.ts`** — kiểu nhận/gửi đúng record DTO của backend (tên trường, kiểu, null). Kiểu liệt kê là union chuỗi.
2. **`api.ts`** — hàm gọi HTTP + hook React Query + query key. Tên hàm theo §7.5. Mutation làm mới đúng key.
3. **`components/`** — thành phần riêng của feature (hộp thoại, ngăn, khối) ghép từ UI Kit. Mỗi tệp một thành phần
   chính, nhận dữ liệu qua props, gọi hook của `api.ts` khi cần.
4. **`pages/`** — viết lại từng trang tạm: bỏ `PlaceholderPage`, dựng bố cục đúng khung và artboard, làm lần lượt
   **mọi** trạng thái của mục đợt (đang tải → có dữ liệu → trống → lỗi → trạng thái nghiệp vụ → không có quyền).
5. **Chữ** — thêm khóa `<feature>.*`, `errors.<CODE>`, `enums.*` vào `src/shared/vi.json`, nguyên văn nguồn. Gỡ
   `screens.<SCR>` không còn dùng.
6. **SSE** — `useSseEvent` cho sự kiện của đợt, cập nhật cache.
7. **CSS** — chỉ khi class tiện ích có sẵn không đủ: thêm `app-<feature>-…` vào `app.css`, chỉ `var(--…)`.
8. **Logic có nhánh** (biến đổi dữ liệu, tính toán) → tách hàm thuần trong `api.ts`/tệp cạnh trang và viết
   `*.test.ts`.
9. Chạy `npm run dev`, xem từng màn hình ở hai theme; đối chiếu artboard. Chạy
   `python3 $SK/tools/check_frontend.py --root $FE --feature <feature>` và `npm run lint`, sửa tới khi ERROR=0.
10. Ghi vào mục đợt: tệp đã tạo/sửa, quyết định nhỏ đã lấy, chỗ lệch nguồn, endpoint chưa nối thật. Cập nhật
    `buoc_hien_tai: 2`.

## Lưu ý

- Thiếu dữ liệu backend để xem một trạng thái → tạm gán dữ liệu trong lúc chạy thử rồi gỡ trước cổng; ghi trạng thái
  đó "chưa xem với dữ liệu thật".
- Cần sửa `shared/ui` (lỗi, thiếu prop UI-KIT đã đặc tả) → sửa tối thiểu, giữ `/__kit` đúng, nêu ở cổng.
- Cần sửa khung `app/` (thêm nút ở header, đổi điều hướng) → chỉ khi đợt đòi; nêu ở cổng.
- Phát hiện nguồn sai/thiếu khi đang làm → dừng phần đó, ghi câu hỏi, làm tiếp phần khác.

## Cổng

Gửi theo mẫu cổng của SKILL.md. "Kết quả": danh sách tệp theo loại, trạng thái đã làm của từng màn hình, khóa chữ đã
thêm; "Lệch nguồn / chưa nối thật": liệt kê đủ. Dừng, chờ người dùng xem (họ có thể tự chạy `npm run dev`).
