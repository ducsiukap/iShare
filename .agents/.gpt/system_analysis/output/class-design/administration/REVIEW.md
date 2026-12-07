# Administration — kết quả tự review và điểm cần chốt

[Vietnamese Doc] — 07/12/2026. Chờ người dùng review. Chưa triển khai application hoặc chạy integration test; các IMP trong từng flow là acceptance cần viết khi gen code.

## Phạm vi và kiểm chứng

Đã viết29 luồng mới/hoàn thiện theo checklist và4 alignment cho bộ báo cáo cũ, không đổi ownership/ID của inventory. Nguồn chính gồm40 SC và16 AUT do Administration đảm nhiệm; supplementary SC được giữ riêng, không đếm thành luồng mới. Có61 class diagrams,62 sequence diagrams,123 SVG nền trắng. Các hành trình interactive có class/sequence cả client và server;5 luồng system/internal ghi client N/A đúng điểm vào. Decay có sequence riêng, claim expiry là lazy lifecycle chứ không cron mới.

- Mermaid đã render thành công và `render_mermaid.py --check` đạt cho123 source/SVG.
- `sync_sequence_steps.py --check --require-authored` đạt62 sequence.
- Không có link local gãy, source SHA drift hoặc lời gọi sequence thiếu method trong class tương ứng.
- Đã xem33 contact previews trên nền tối qua6 overview sheets; sơ đồ server chi tiết cần mở SVG để zoom, không phải hình rút gọn cho báo cáo.
- Kiểm tĩnh không chứng minh SQL/transaction/permission implementation đã chạy đúng. Runtime vẫn false, user review pending.

## Những sai lệch baseline đã xử lý cho gen code

| Vấn đề đã xác minh | Thiết kế hiện hành |
|---|---|
| Detail báo cáo cũ dùng RFC9457/problem+json và code chuỗi | Numeric ApiResponse khớp HTTP, data.errors/data.reason có schema rõ |
| Detail User-report cũ dùng thử thách90 ngày | LIGHT7d/MEDIUM10d/HEAVY15d theo nguồn hiện tại, decay4/2/0 |
| Ban cũ revokeAll và session.revoked | BANNED vẫn có quyền đăng nhập/màn khóa/appeal ban theo whitelist, không thêm logout bắt buộc |
| Claim nhìn như cần job riêng | Common ClaimRules pure predicates, expired đúng30 phút, owner atomic claim; không job nhả claim |
| Local Case→Content lock order tự nhận deadlock-safe | Workflow preplan User/content/case locks thống nhất các owner, integration test mới xác nhận |
| Common API bị suy diễn | Adapter audit gọi AuditCommandService.admin/moderation; adapter cấu hình gọi snapshot/set(SwitchStatus)/isAiOn(ConfigSwitchName)/initializeDefaults thực |

## GAP nguồn vẫn mở

| Nguồn | Phần chưa đủ để chốt tất cả nhánh | Ảnh hưởng |
|---|---|---|
| GAP-SC-M08-001 | Concentration mẫu số0 | Không tự đặt0%,100%, lỗi hoặc chặn điều tra |
| GAP-SC-M08-002; GAP-SC-M09-002 | Bỏ AI khi count0; appeal warning đã REMOVED | Không mượn sàn0 của M09 hoặc trừ hai lần |
| GAP-SC-M08-003 | Lô AI cùng tác giả vượt HEAVY | Không đặt thứ tự business bằng lock/scanID hoặc tạo warning thứ7 |
| GAP-SC-M08-004/006 | Self-handle group; Owner đổi sau ban và nhận kết luận | Không tự cấm/cho hoặc gửi chi tiết kết tội Owner mới |
| GAP-SC-M08-005 | Sau áp biện pháp chọn DISMISSED; chỉ cảnh cáo reporter | Không rollback/ép kết luận thay stakeholder |
| GAP-SC-M09-001 | Đọc hồ sơ rộng khi BANNED | Handoff /banned có status tối thiểu; không tự mở portal toàn lịch sử |
| GAP-SC-M09-003; GAP-SC-M10-004 | Lỗi nhiều writes, audit/delivery và race | Có proposal REQUIRED/after-commit theo ADR, không tự đổi trạng thái GAP nguồn thành closed |
| GAP-SC-M09-004 | Removal chồng, group locked/hidden/đổi điều kiện | Không ghi đè lớp xử lý khác hoặc bypass gate |
| GAP-SC-M10-001 | Proposal bị từ chối vì role/account hiện tại | Không chốt state sau lỗi hoặc khả năng retry chưa có nguồn |
| GAP-SC-M10-002/003 | Dấu đóng banner auth; Unicode; sửa cùng nội dung | ARCH account row/revision là proposal, không tự chốt luật nguồn |
| GAP-SC-M10-005; GAP-SC-M01-006 | Tập Admin search DELETED; fuzzy/tie | Không dùng public filter/limit3 hoặc tự định threshold nghiệp vụ |

Các GAP không chặn viết đường thành công đã rõ, nhưng agent không được tự code kết quả nhánh chưa chốt như chính sách đã được duyệt. Mỗi design có nguyên guard, alternate và terminal nguồn để đối chiếu riêng. Schema delta trong CONTRACTS phải được review/triển khai trước nhánh dependent: roleAtAction trên measure, original removal/rejection identity, scan dedup identity, banner revision và uniqueness theo đúng target.

## Checklist tài liệu

- [ ] [Gửi báo cáo vi phạm một đối tượng](submit-violation-report/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M08-004.
- [ ] [Duyệt nội dung trong hàng chờ hệ thống sau AI](review-system-pending-content/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M08-003.
- [ ] [Bỏ cảnh cáo do AI đã áp dụng](remove-ai-warning/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M08-002, GAP-SC-M09-002.
- [x] [Gỡ sớm ban đang hiệu lực](lift-active-ban/design.md) — tự kiểm đạt, chờ user review.
- [x] [Xem mức cảnh cáo và hạn thử thách](view-warning-probation/design.md) — tự kiểm đạt, chờ user review.
- [x] [Mở khóa nhóm bị khóa do kiểm duyệt](unlock-moderated-group/design.md) — tự kiểm đạt, chờ user review.
- [x] [Tra cứu nhật ký kiểm duyệt](view-moderation-log/design.md) — tự kiểm đạt, chờ user review.
- [ ] [Gửi và xem hồ sơ khiếu nại của mình](submit-view-own-appeal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M09-001, GAP-SC-M09-004.
- [ ] [Giải quyết hoàn chỉnh khiếu nại bài do con người xử lý](resolve-post-appeal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M09-002, GAP-SC-M09-003, GAP-SC-M09-004.
- [ ] [Giải quyết hoàn chỉnh khiếu nại bài bị AI tự từ chối](resolve-ai-rejected-post-appeal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M09-002, GAP-SC-M09-003, GAP-SC-M09-004.
- [ ] [Giải quyết hoàn chỉnh khiếu nại cảnh cáo](resolve-warning-appeal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M09-002, GAP-SC-M09-003.
- [ ] [Giải quyết hoàn chỉnh khiếu nại ban](resolve-ban-appeal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M09-003.
- [ ] [Tra cứu người dùng và hành động quản trị](browse-admin-users/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-005, GAP-SC-M01-006.
- [ ] [Gửi đề xuất nhận vai trò Mod hoặc Admin](propose-mod-admin/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Trả lời đề xuất nhận vai trò của mình](respond-role-proposal/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-001, GAP-SC-M10-004.
- [ ] [Giáng Mod hoặc thu hồi vai trò Admin](demote-revoke-roles/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Tự từ chức vai trò](resign-role/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Điều chỉnh AI tổng và từng phạm vi](configure-ai-scopes/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Bật hoặc tắt bảo trì](toggle-maintenance/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Tạm dừng hoặc mở đăng ký mới](toggle-registration/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Bật hoặc tắt Group, Chat, Gamification](toggle-feature-flags/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-004.
- [ ] [Tạo, sửa và gỡ banner toàn trang](manage-global-banner/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-002, GAP-SC-M10-003, GAP-SC-M10-004.
- [ ] [Xem và đóng riêng banner hiện tại](view-dismiss-banner/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M10-002, GAP-SC-M10-003.
- [x] [Tra cứu nhật ký thao tác Admin](view-admin-log/design.md) — tự kiểm đạt, chờ user review.
- [x] [Nhả quyền giữ vụ và khiếu nại khi hết thời gian không thao tác](release-idle-claims/design.md) — tự kiểm đạt, chờ user review.
- [ ] [Áp cảnh cáo AI và giảm mức khi hết thử thách](apply-ai-sanctions-and-probation/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M08-003.
- [x] [Kết thúc ban tạm thời và thu hồi vai trò Mod theo chế tài](expire-temporary-bans/design.md) — tự kiểm đạt, chờ user review.
- [ ] [Đưa kết quả AI và yêu cầu ban vào vụ, kết quả xử lý liên quan](ingest-ai-findings/design.md) — đã viết và kiểm sơ đồ; còn GAP-SC-M08-003.
- [x] [Khởi tạo tài khoản gốc và cấu hình hệ thống](bootstrap-root-configuration/design.md) — tự kiểm đạt, chờ user review.

Bốn alignment giữ trạng thái có quyết định mở, không biến tick baseline báo cáo thành tuyên bố tất cả nhánh nghiệp vụ đã chốt. Xem [index](README.md) để đi từng tài liệu.
