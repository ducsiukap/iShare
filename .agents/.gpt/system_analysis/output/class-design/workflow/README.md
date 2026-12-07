# Workflow của cả hai thành viên — danh mục thiết kế

[Vietnamese Doc] — 07/12/2026. Đã soạn và tự review tĩnh 8/8 nhóm workflow theo PLAN-002 §5.2. Đây là tài liệu phục vụ gen code, chưa triển khai application hoặc chạy integration tests.

Đọc [CONTRACTS](CONTRACTS.md) để nắm ownership, transaction, alias và quyết định mở; [HANDOFF](HANDOFF.md) để chia file/owner ports và 12 ca nghiệm thu liên module; [REVIEW](REVIEW.md) để xem bằng chứng và giới hạn kiểm chứng.

| Workflow | Chủ trì | Tài liệu cuối | Class / sequence |
|---|---|---|---|
| Account workflow | TV1 | [design.md](account/design.md) | 2 / 4 |
| Content workflow | TV1 | [design.md](content/design.md) | 2 / 6 |
| Group workflow | TV1 | [design.md](group/design.md) | 2 / 4 |
| Topic workflow | TV2 | [design.md](topic/design.md) | 2 / 2 |
| Interaction workflow | TV2 | [design.md](interaction/design.md) | 2 / 2 |
| Chat workflow | TV2 | [design.md](chat/design.md) | 2 / 4 |
| Moderation workflow | TV2 | [design.md](moderation/design.md) | 2 / 4 |
| Reward workflow | TV2 | [design.md](reward/design.md) | 1 / 1 |

Bộ này có 15 class diagrams, 27 sequence diagrams và 42 SVG nền trắng. Account/Content/Group/Topic/Interaction/Chat/Moderation có client boundary tích hợp và class server; Reward là scheduler nội bộ, client N/A. Từng design chứa command matrix, typed input/result mapping, required writes, query/lock ownership, commit/rejection/unknown outcome, callback và tiêu chí kiểm thử. Không tạo UI, bảng hay endpoint /workflow mới.

## Cách dùng để gen

1. Chọn workflow và command, đọc thiết kế owner liên kết ngay đầu file; không copy toàn bộ owner service vào workflow.
2. Thống nhất adapter aliases, typed DTO và schema delta trước khi implement caller. Những method mới là proposed contract, không khẳng định source đã có.
3. Giữ transaction proxy riêng và owner services REQUIRED cho writes bắt buộc. AI/provider ngoài write transaction, delivery sau commit.
4. Chạy IMP trong từng design và E2E-WF trong HANDOFF khi có application code; review GAP/decision trước nghiệm thu nhánh bị ảnh hưởng.

8 nhóm này là lớp tích hợp của các journey đã thiết kế, không cộng thêm vào inventory 49 TV1/79 TV2 hoặc tạo thêm primary SC/AUT. Hai manifest module giữ nguyên byte hash. Common/shared FE C1–C6 vẫn là công việc riêng, không được đánh hoàn thành trong lượt này.
