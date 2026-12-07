# Checklist thiết kế và nghiệm thu workflow

[Vietnamese Doc] — 07/12/2026. Cột đầu chỉ hoàn tất tài liệu và tự review tĩnh; hai cột còn lại chờ người dùng review và code/runtime. Không dùng render pass để đánh integration tests pass.

| Workflow | Đã viết + tự kiểm tĩnh | Người dùng duyệt | Code / runtime đạt | Bằng chứng |
|---|---|---|---|---|
| Account workflow | [x] | [ ] | [ ] | [TV1 — design](account/design.md) |
| Content workflow | [x] | [ ] | [ ] | [TV1 — design](content/design.md) |
| Group workflow | [x] | [ ] | [ ] | [TV1 — design](group/design.md) |
| Topic workflow | [x] | [ ] | [ ] | [TV2 — design](topic/design.md) |
| Interaction workflow | [x] | [ ] | [ ] | [TV2 — design](interaction/design.md) |
| Chat workflow | [x] | [ ] | [ ] | [TV2 — design](chat/design.md) |
| Moderation workflow | [x] | [ ] | [ ] | [TV2 — design](moderation/design.md) |
| Reward workflow | [x] | [ ] | [ ] | [TV2 — design](reward/design.md) |

- [x] Đối chiếu 8 nhóm và ownership theo PLAN-002 §5.2.
- [x] Class/sequence editable, SVG nền trắng, authored walkthrough, method/arity và source SHA/link đã kiểm.
- [x] [Hợp đồng và aliases](CONTRACTS.md), [bàn giao/12 ca E2E-WF](HANDOFF.md), [review/decision list](REVIEW.md) có đường dẫn.
- [ ] Cả hai thành viên nghiệm thu typed owner ports, schema delta và HTTP handler registry khi implement.
- [ ] Chốt WF-01..07/source GAP cho nhánh bị ảnh hưởng; không biến proposal thành FR đã duyệt.
- [ ] Chạy IMP và E2E-WF trên PostgreSQL/Spring/FE/SSE/provider adapters thực khi được triển khai.

Xem [checklist toàn dự án](../CHECKLIST.md). C1–C6 không được đánh hoàn tất bởi checklist này.
