### Đợt N — <feature>: <tên ngắn>

**Phạm vi (bước 1)**

| Màn hình | Đường dẫn | Guard | Trạng thái phải làm | Nguồn |
|---|---|---|---|---|
| SCR-… <tên> | `/…` | auth | mặc định, đang tải, trống, lỗi, … | FR-M…, UC-…, SC-… |

Thành phần riêng: `<Tên>Dialog` (SCR-…), …

| Endpoint | Dùng ở | Backend |
|---|---|---|
| `GET /…` → `getX` / `useX` | SCR-… | Có / Chưa có |

SSE: `<sự kiện>` → <cập nhật gì> (hoặc "không").
Chữ mới: khoảng N khóa `<feature>.*`, mã lỗi `errors.…`.

Câu hỏi:
1. <câu hỏi> — Đề xuất: <…> vì <…>. → Trả lời: <…>

**Làm (bước 2)**

Tệp: `types.ts`, `api.ts`, `components/…`, `pages/…`, `vi.json` (+N khóa), `app.css` (nếu có).
Quyết định: <quyết định kỹ thuật nhỏ đã lấy>.
Lệch nguồn / chưa nối thật: <…> (hoặc "không").

**Kiểm (bước 3)**

check_frontend ERROR=0 WARN=n (<lý do>) · lint ✓ · test ✓ (n) · build ✓ · backend: có / chưa chạy
Checklist chưa đạt: <mục — lý do> (hoặc "không").
Còn nợ: <…> (hoặc "không").
Nghiệm thu: YYYY-MM-DD · commit `<hash>`
