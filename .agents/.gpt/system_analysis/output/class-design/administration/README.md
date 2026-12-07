# Administration — index thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Thành viên 2 theo PLAN-002; đây là module code mới gom M08/M09/M10, không tách theo module báo cáo cũ.

Đã viết **29/29 luồng mới/hoàn thiện** và **4 bản alignment** cho các luồng báo cáo đã có. Mỗi flow một `design.md` và SVG. Có **61 class diagrams +62 sequence diagrams =123 SVG**; client N/A cho5 luồng nội bộ/system. Không tạo ba tầng báo cáo. Tất cả chờ người dùng review; chưa gen/chạy application.

Đọc [CONTRACTS](CONTRACTS.md) trước, rồi [REVIEW](REVIEW.md) và từng flow. `[x]` trong checklist là tự kiểm tài liệu đạt và không còn quyết định nguồn mở, không phải user approval/runtime pass. Có 8 luồng đủ điều kiện này; 21 luồng đã có thiết kế nhưng giữ GAP để review.

| Luồng | Nguồn chính | Đầu ra | Tự kiểm / quyết định mở |
|---|---|---|---|
| Gửi báo cáo vi phạm một đối tượng | SC-M08-001 | [design.md](submit-violation-report/design.md) | GAP-SC-M08-004 |
| Duyệt nội dung trong hàng chờ hệ thống sau AI | SC-M03-006, SC-M08-006, AUT-M08-006, AUT-M08-007 | [design.md](review-system-pending-content/design.md) | GAP-SC-M08-003 |
| Bỏ cảnh cáo do AI đã áp dụng | SC-M08-009, AUT-M08-006, AUT-M08-007 | [design.md](remove-ai-warning/design.md) | GAP-SC-M08-002, GAP-SC-M09-002 |
| Gỡ sớm ban đang hiệu lực | SC-M08-011, AUT-M08-006, AUT-M08-007 | [design.md](lift-active-ban/design.md) | Đạt, chờ user review |
| Xem mức cảnh cáo và hạn thử thách | SC-M08-012 | [design.md](view-warning-probation/design.md) | Đạt, chờ user review |
| Mở khóa nhóm bị khóa do kiểm duyệt | SC-M08-015, AUT-M08-006, AUT-M08-007 | [design.md](unlock-moderated-group/design.md) | Đạt, chờ user review |
| Tra cứu nhật ký kiểm duyệt | SC-M08-016 | [design.md](view-moderation-log/design.md) | Đạt, chờ user review |
| Gửi và xem hồ sơ khiếu nại của mình | SC-M09-001, SC-M09-002 | [design.md](submit-view-own-appeal/design.md) | GAP-SC-M09-001, GAP-SC-M09-004 |
| Giải quyết hoàn chỉnh khiếu nại bài do con người xử lý | SC-M09-003, SC-M09-004, SC-M09-005, SC-M09-006, AUT-M09-003, AUT-M08-006 | [design.md](resolve-post-appeal/design.md) | GAP-SC-M09-002, GAP-SC-M09-003, GAP-SC-M09-004 |
| Giải quyết hoàn chỉnh khiếu nại bài bị AI tự từ chối | SC-M09-003, SC-M09-004, SC-M09-005, SC-M09-006, SC-M13-007, AUT-M09-003, AUT-M08-006, AUT-M11-004 | [design.md](resolve-ai-rejected-post-appeal/design.md) | GAP-SC-M09-002, GAP-SC-M09-003, GAP-SC-M09-004 |
| Giải quyết hoàn chỉnh khiếu nại cảnh cáo | SC-M09-003, SC-M09-004, SC-M09-005, SC-M09-006, AUT-M09-003, AUT-M08-006 | [design.md](resolve-warning-appeal/design.md) | GAP-SC-M09-002, GAP-SC-M09-003 |
| Giải quyết hoàn chỉnh khiếu nại ban | SC-M09-003, SC-M09-004, SC-M09-005, SC-M09-006, AUT-M09-003, AUT-M08-006 | [design.md](resolve-ban-appeal/design.md) | GAP-SC-M09-003 |
| Tra cứu người dùng và hành động quản trị | SC-M10-001 | [design.md](browse-admin-users/design.md) | GAP-SC-M10-005, GAP-SC-M01-006 |
| Gửi đề xuất nhận vai trò Mod hoặc Admin | SC-M10-002, SC-M10-003, AUT-M10-002, AUT-M10-004 | [design.md](propose-mod-admin/design.md) | GAP-SC-M10-004 |
| Trả lời đề xuất nhận vai trò của mình | SC-M10-004, SC-M07-006, AUT-M10-002, AUT-M10-004 | [design.md](respond-role-proposal/design.md) | GAP-SC-M10-001, GAP-SC-M10-004 |
| Giáng Mod hoặc thu hồi vai trò Admin | SC-M10-005, SC-M10-006, AUT-M10-004 | [design.md](demote-revoke-roles/design.md) | GAP-SC-M10-004 |
| Tự từ chức vai trò | SC-M10-007, AUT-M10-004 | [design.md](resign-role/design.md) | GAP-SC-M10-004 |
| Điều chỉnh AI tổng và từng phạm vi | SC-M10-008, AUT-M10-004 | [design.md](configure-ai-scopes/design.md) | GAP-SC-M10-004 |
| Bật hoặc tắt bảo trì | SC-M10-009, AUT-M10-004 | [design.md](toggle-maintenance/design.md) | GAP-SC-M10-004 |
| Tạm dừng hoặc mở đăng ký mới | SC-M10-010, AUT-M10-004 | [design.md](toggle-registration/design.md) | GAP-SC-M10-004 |
| Bật hoặc tắt Group, Chat, Gamification | SC-M10-011, AUT-M10-004 | [design.md](toggle-feature-flags/design.md) | GAP-SC-M10-004 |
| Tạo, sửa và gỡ banner toàn trang | SC-M10-012, SC-M10-013, AUT-M10-004 | [design.md](manage-global-banner/design.md) | GAP-SC-M10-002, GAP-SC-M10-003, GAP-SC-M10-004 |
| Xem và đóng riêng banner hiện tại | SC-M10-014 | [design.md](view-dismiss-banner/design.md) | GAP-SC-M10-002, GAP-SC-M10-003 |
| Tra cứu nhật ký thao tác Admin | SC-M10-015 | [design.md](view-admin-log/design.md) | Đạt, chờ user review |
| Nhả quyền giữ vụ và khiếu nại khi hết thời gian không thao tác | AUT-M08-001, AUT-M09-002 | [design.md](release-idle-claims/design.md) | Đạt, chờ user review |
| Áp cảnh cáo AI và giảm mức khi hết thử thách | AUT-M08-003, AUT-M08-005 | [design.md](apply-ai-sanctions-and-probation/design.md) | GAP-SC-M08-003 |
| Kết thúc ban tạm thời và thu hồi vai trò Mod theo chế tài | AUT-M01-004, AUT-M08-008, AUT-M10-003 | [design.md](expire-temporary-bans/design.md) | Đạt, chờ user review |
| Đưa kết quả AI và yêu cầu ban vào vụ, kết quả xử lý liên quan | AUT-M08-004, AUT-M09-001 | [design.md](ingest-ai-findings/design.md) | GAP-SC-M08-003 |
| Khởi tạo tài khoản gốc và cấu hình hệ thống | AUT-M10-001 | [design.md](bootstrap-root-configuration/design.md) | Đạt, chờ user review |

## Bốn hành trình báo cáo tái sử dụng

Giữ nguyên bộ tài liệu Gemini cũ cho báo cáo. Khi gen code dùng bản alignment dưới đây cùng CONTRACTS để sửa các khác biệt kỹ thuật đã xác minh; không tính thành4 luồng mới trong inventory72. Mỗi bản vẫn giữ queue→view→claim→measures→conclude, không tách claim/action thành journey.

- [Xử lý báo cáo đối với bài viết](report-post-adr-alignment/design.md) — GAP-SC-M08-001, GAP-SC-M08-005.
- [Xử lý báo cáo đối với bình luận](report-comment-adr-alignment/design.md) — GAP-SC-M08-001, GAP-SC-M08-005.
- [Xử lý báo cáo đối với người dùng](report-user-adr-alignment/design.md) — GAP-SC-M08-001, GAP-SC-M08-005.
- [Xử lý báo cáo đối với nhóm](report-group-adr-alignment/design.md) — GAP-SC-M08-001, GAP-SC-M08-005, GAP-SC-M08-004, GAP-SC-M08-006.

## Thứ tự triển khai đề xuất

1. Bổ sung historic identity/schema và các owner contracts đã ghi trong CONTRACTS; chốt GAP ảnh hưởng nhánh cần gen.
2. Common adapters + access + query/claim, tiếp đến report/sanction và lifecycle.
3. Appeal theo đúng4 target variants và inverse effects/ledger.
4. Role/settings/banner/audit views, sau đó integration kiểm race/rollback/after-commit.

API ghi trong bảng là proposed implementation contract; method execute trên UML là dispatch scope của flow, không phải endpoint generic. Chỉ chạy các nhánh tương ứng request/decision, không gọi mọi method tuần tự cho GET. Mở SVG riêng để zoom các server class diagram có constructor đầy đủ.
