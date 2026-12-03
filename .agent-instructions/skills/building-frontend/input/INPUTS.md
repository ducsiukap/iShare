# Nguồn đầu vào

[Vietnamese Doc]

Đọc theo thứ tự cần. Đường dẫn tính từ gốc repo.

## Nghiệp vụ (nguồn sự thật về "làm gì")

| Nguồn | Đường dẫn | Dùng để |
|---|---|---|
| Functional Requirements | `docs/specs/fr/FR-M01.md` … `FR-M16.md` | Chức năng, luật nghiệp vụ (BR-…), giới hạn, thông báo |
| Use case | nhánh `docs/use-case` (hoặc bản đã gộp trên nhánh làm việc) | Luồng chính / phụ của từng thao tác |
| Scenario (SC) | nhánh `docs/scenario` | Câu chữ lỗi, thông báo, dữ liệu mẫu; luồng ngoại lệ |
| Register phân tích | `.agents/.claude/system_analysis/output/registers/` (`decisions.md`…) | DEC-… khi FR dẫn tới |

Mã module M01–M16 là mã truy vết; feature frontend đặt tên theo module backend (ARCH ADR-001):

| Feature | Module FR |
|---|---|
| `user` | M01 Tài khoản, M02 Hồ sơ |
| `topic` | M05 Chủ đề & Tag |
| `post` | M03 Bài viết, M04 Bình luận, M13 Tóm tắt AI |
| `interaction` | Theo dõi, Bookmark (không có trang riêng) |
| `group` | M11 Nhóm |
| `chat` | M16 Nhắn tin |
| `administration` | M08 Báo cáo/kiểm duyệt, M09 Khiếu nại, M10 Quản trị |
| `discovery` | M06 Tìm kiếm, M14 Bảng tin |
| `statistics` | M12 Điểm/Bảng xếp hạng, M15 Thống kê |
| `notification` | M07 Thông báo |

## Kiến trúc và hợp đồng

| Nguồn | Đường dẫn | Dùng để |
|---|---|---|
| ARCH-001 | `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` (nhánh làm việc chưa có thì đọc `git show docs/architecture-design:<đường dẫn>`) | §6 hợp đồng HTTP (đường dẫn, JSON, phân trang, lỗi, xác thực, SSE, upload); §7 frontend; **§7.5 bảng trang/thành phần/hàm API của từng feature** |
| ADR-001, ADR-002 | `.agents/.claude/system_analysis/output/adr/` | Ranh giới module |
| Backend | `source/backend/` — controller và record DTO của module | Đường dẫn và trường thật; Swagger UI `/swagger-ui.html` khi backend chạy |

## Thiết kế (nguồn sự thật về "trông thế nào")

| Nguồn | Đường dẫn | Dùng để |
|---|---|---|
| Bảng màn hình → đường dẫn | `docs/specs/design/handoff/routes.md` | Màn hình, đường dẫn, vai trò, khung, component chính, artboard, frame Figma |
| Đặc tả UI Kit | `docs/specs/design/handoff/UI-KIT.md` | Props, trạng thái, a11y của 68 component |
| Danh mục màn hình | `docs/specs/design/screen-inventory.md` | Trạng thái phải làm của từng màn hình |
| Quyết định thiết kế | `docs/specs/design/DESIGN.md` (DD-UI-…) | Lý do bố cục, mật độ, theme |
| Canvas "iShare — Giao diện" | link trong `routes.md`; bản sao `docs/resources/design/canvas/giao-dien/project/SCR-*.dc.html` | Artboard từng trạng thái — đọc HTML của artboard để lấy đúng cấu trúc, chữ, thứ tự |
| Design system | `docs/resources/design/canvas/design-system/project/components/<Tên>/preview.html` | Markup chuẩn của từng component |
| Figma "iShare — UI" | link trong `routes.md` | Bản lưu để so (không sửa) |

## Base frontend

| Phần | Đường dẫn |
|---|---|
| Dự án | `source/frontend/` (README.md mô tả cấu trúc, script) |
| Gọi API, phiên, SSE | `src/shared/api.ts`, `auth.ts`, `sse.ts` |
| UI Kit | `src/shared/ui/` (`index.ts` liệt kê mọi export) |
| Trình soạn | `src/shared/editor/`, `RichText`, `useRichEditor`, `EditorToolbar`, `CommentComposer` |
| Chữ giao diện | `src/shared/vi.json` |
| Khung app | `src/app/` (router, layout, `UserPage`, guard, `AppGate`) |
| Trang tạm | `src/features/<feature>/pages/*.tsx` dùng `PlaceholderPage` |
| Tiến độ | `.agents/.claude/coding/FRONTEND.md` (tạo từ `output/frontend-template.md`) |
