# Thiết kế module Chat — phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Thành viên 2 theo ARCH v 0.11/PLAN002.

Đã soạn và tự review 14/14 luồng mới/completion, cộng 1 bản rà ADR cho gửi/thu hồi đã có report. Chưa application code/runtime; chờ user review.

[Review tổng hợp](REVIEW.md) · [Hợp đồng dùng chung](CONTRACTS.md) · [Check list](../CHECKLIST.md#tv2--chat).

| Tài liệu | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Thêm hoặc đề nghị thêm thành viên](add-propose-chat-members/design.md) | 2 / 2 / 4 | 12 / 13 | 9 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005 |
| [Bật hoặc tắt duyệt thành viên mới](change-chat-approval-policy/design.md) | 2 / 3 / 5 | 10 / 11 | 10 | GAP-SC-M16-001, GAP-SC-M16-004 |
| [Tạo nhóm chat](create-chat-group/design.md) | 2 / 2 / 4 | 9 / 10 | 9 | GAP-SC-M16-001 |
| [Lấy link mời nhóm chat](get-chat-invite-link/design.md) | 2 / 2 / 4 | 6 / 7 | 9 | Đạt tự review tài liệu |
| [Xin gia nhập qua link mời](join-chat-by-invite/design.md) | 2 / 3 / 5 | 11 / 12 | 10 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005, GAP-SC-M16-006 |
| [Rời nhóm chat](leave-chat-group/design.md) | 2 / 2 / 4 | 8 / 9 | 9 | GAP-SC-M16-001, GAP-SC-M16-003, GAP-SC-M16-005, GAP-SC-M16-006 |
| [Bắt đầu hoặc mở lại cuộc trò chuyện 1-1](open-direct-conversation/design.md) | 2 / 2 / 4 | 7 / 8 | 9 | GAP-SC-M16-001, GAP-SC-M16-005 |
| [Xem cuộc trò chuyện, lịch sử và cập nhật mốc đọc](read-conversation-history/design.md) | 2 / 4 / 6 | 18 / 19 | 11 | GAP-SC-M16-001, GAP-SC-M16-003, GAP-SC-M16-005 |
| [Xử lý Admin nhóm chat không thể khôi phục](recover-unavailable-chat-admin/design.md) | 1 / 1 / 2 | 0 / 0 | 7 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-006 |
| [Xóa Member khỏi nhóm chat](remove-chat-member/design.md) | 2 / 2 / 4 | 6 / 7 | 10 | GAP-SC-M16-001, GAP-SC-M16-003 |
| [Đổi tên nhóm chat](rename-chat-group/design.md) | 2 / 2 / 4 | 8 / 9 | 9 | Đạt tự review tài liệu |
| [Duyệt người chờ vào nhóm chat](review-chat-join-requests/design.md) | 2 / 3 / 5 | 11 / 12 | 10 | GAP-SC-M16-001, GAP-SC-M16-004, GAP-SC-M16-005 |
| [Chuyển quyền Admin nhóm chat](transfer-chat-admin/design.md) | 2 / 2 / 4 | 7 / 8 | 9 | GAP-SC-M16-001, GAP-SC-M16-006 |
| [Xem hộp thư Chat](view-inbox/design.md) | 2 / 2 / 4 | 7 / 8 | 10 | GAP-SC-M16-001, GAP-SC-M16-002, GAP-SC-M16-003 |

| Tài liệu | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Bổ sung hợp đồng gửi và thu hồi tin nhắn theo ADR](messaging-contract-alignment/design.md) | 2 / 4 / 6 | 27 / 29 | 12 | GAP-SC-M16-001, GAP-SC-M16-003, GAP-SC-M16-005 |

14 luồng mới có 27 class+32 sequence=59SVG. Bản rà ADR có 2 class+4 sequence=6SVG. Toàn lượt 29 class+36 sequence=65SVG,147E/162 terminal,143 ca IMP theo từng tài liệu (có ca nền dùng lại), chưa chạy runtime.

Đọc CONTRACTS trước, rồi open-direct/inbox/history, create/add/link/join/review/policy, remove/rename/transfer/leave, recovery và messaging alignment. Hai luồng lấy link/đổi tên đạt tự review tài liệu;12 luồng còn điểm mở giữ chưa tích. Không đổi 15SC/3AUT ownership hoặc viết lại report cũ.
