# Skill: building-frontend

[Vietnamese Doc]

Skill này giúp agent **làm frontend iShare theo từng đợt**, trên base đã dựng ở `source/frontend` (React 19 + Vite +
TypeScript, React Router, TanStack Query, Base UI, i18next, Tiptap). Mỗi đợt là một feature (hoặc vài màn hình của
một feature): agent đọc thiết kế và nghiệp vụ, hỏi chỗ thiếu, viết code, tự kiểm, rồi dừng chờ bạn duyệt.

Base đã có sẵn: khung app (header, menu trái, khu kiểm duyệt), gọi API và xử lý lỗi chung, phiên đăng nhập (access
token trong bộ nhớ, refresh cookie), SSE, đổi theme sáng/tối, 68 component UI Kit (xem ở `/__kit` khi chạy dev), trình
soạn bài và bình luận, và **trang tạm** cho mọi đường dẫn của `routes.md`. Việc của skill là thay trang tạm bằng màn
hình thật.

## Ba bước của một đợt

| Bước | Agent làm | Bạn duyệt |
|---|---|---|
| 1. Phạm vi | Đọc `routes.md`, `screen-inventory.md`, artboard, FR/UC/SC, ARCH §7.5 và backend; lập danh sách màn hình, trạng thái, endpoint, component, chữ; gom câu hỏi | Phạm vi; trả lời câu hỏi |
| 2. Làm | `types.ts`, `api.ts`, `components/`, `pages/`, chữ trong `vi.json`, SSE; chạy thử hai theme | Màn hình (bạn có thể tự `npm run dev`) |
| 3. Kiểm và bàn giao | Chạy tool + lint + test + build, rà checklist, ghi `FRONTEND.md` | Nói "Nghiệm thu" → agent commit |

Agent chỉ dùng component và token đã có, không tự thêm màu, cỡ chữ, nút hay tính năng. Thiếu gì trong thiết kế hoặc
nghiệp vụ thì agent hỏi ở cổng.

## Dùng skill

Bắt đầu (agent tạo `FRONTEND.md`, liệt kê trang tạm, đề xuất đợt đầu):

```
Dùng skill building-frontend. Bắt đầu.
```

Chọn đợt:

```
Dùng skill building-frontend, làm đợt đăng ký và đăng nhập (user).
```

Tiếp tục ở phiên mới (agent đọc trạng thái trong `FRONTEND.md`):

```
Dùng skill building-frontend, làm tiếp.
```

Trả lời ở cổng: `ok` để sang bước sau, hoặc nói chỗ cần sửa. Ở bước 3: `Nghiệm thu`. Câu mơ hồ hay câu hỏi ngược lại
không được tính là đồng ý.

## Kết quả nằm ở đâu

| | Đường dẫn |
|---|---|
| Code | `source/frontend/src/features/<feature>/` (`pages/`, `components/`, `api.ts`, `types.ts`), `src/shared/vi.json` |
| Tiến độ, quyết định, câu hỏi từng đợt | `.agents/.claude/coding/FRONTEND.md` |
| Commit | Một commit mỗi đợt sau khi nghiệm thu: `[coding] <Feature>: <việc>` |

## Tool

Chạy từ gốc repo, cần Python 3. Xem bảng lệnh trong [SKILL.md](SKILL.md#tool).

```
python3 .agent-instructions/skills/building-frontend/tools/check_frontend.py --root source/frontend --specs docs/specs
python3 .agent-instructions/skills/building-frontend/tools/check_frontend.py --root source/frontend --summary
```

Tự thử tool với dữ liệu mẫu (cố ý sai đủ mọi luật):

```
cd .agent-instructions/skills/building-frontend/tools
python3 check_frontend.py --root fixtures/sample --specs fixtures/sample/specs
python3 -m unittest test_check_frontend
```

## Kiểm thử

Theo ngoại lệ frontend của COMMON-RULES Rule 6: mỗi đợt phải qua `npm run lint`, `npm test`, `npm run build` và chạy
thử bằng tay theo checklist; Vitest chỉ bắt buộc cho logic dùng chung hoặc logic có nhánh, không đòi phủ 80% cho
component hiển thị.

## Tệp trong skill

| Tệp | Nội dung |
|---|---|
| `SKILL.md` | Hướng dẫn cho agent: nguyên tắc, cổng, bước, tool, việc không làm |
| `input/INPUTS.md` | Nguồn đọc ở đâu (FR, ARCH, thiết kế, base) |
| `input/CONVENTIONS.md` | Luật code: cấu trúc feature, gọi API, lỗi, giao diện, chữ, form, quyền, test, git |
| `input/CHECKLIST.md` | Rà trước cổng: đúng nguồn, đúng thiết kế, truy cập, dữ liệu, bằng chứng |
| `steps/01-scope.md` … `03-verify.md` | Từng bước |
| `output/frontend-template.md`, `slice-template.md` | Mẫu `FRONTEND.md` và mục từng đợt |
| `tools/check_frontend.py` | Kiểm luật tự động; `fixtures/sample/` và `test_check_frontend.py` để tự thử |
