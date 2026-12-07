# Statistics — tự review kỹ thuật

[Vietnamese Doc] — 07/12/2026. Hoàn tất tài liệu 10/10 luồng, chờ người dùng review. Các IMP là acceptance criteria cho lần implement sau, không phải test application đã pass.

## Kiểm chứng đầu ra

- [x] 16 class diagrams và 21 sequence diagrams render thành 37 SVG có nền trắng, đi kèm Mermaid editable.
- [x] 21 sequence có autonumber và diễn giải authored khớp số message.
- [x] Không có lời gọi thiếu method hoặc lệch số tham số so với class tương ứng trong tài liệu.
- [x] Không có local link gãy hoặc source SHA drift trong 10 flow.
- [x] Đã xem preview toàn bộ 10 flow trên nền tối; SVG cho phép zoom đọc chi tiết.
- [x] Giữ 6 primary SC, 1 supplementary SC và 7 AUT. Có 134 nhánh E khác nhau trong 7 SC được đối chiếu; primary SC chiếm 87 nhánh.

Có 73 acceptance criteria IMP. Chưa chạy PostgreSQL, frontend, scheduler, Notification hoặc kiểm concurrency trên runtime. Static method/arity check không chứng minh truy vấn, khóa hay transaction proxy đã hoạt động.

## Các điểm đã sửa khi tự review

Receipt hoàn điểm được tạo riêng với debit gốc và lưu cả hai trong cùng transaction; không tính lại amount bằng current upvote. Board mới được save lấy ID trước batch insert entries. Close no-op không đổi version/computedAt. Winners được đọc qua mọi trang, gồm mọi đồng hạng ở global rank <=3. Adapter Topic distribution do Statistics điều phối Post cohort IDs theo batch rồi gọi Topic owner; không tạo dependency Topic→Post. Sửa cú pháp khối opt hoàn điểm và render lại.

## Quyết định nguồn và tích hợp còn mở

| ID | Cần chốt / giới hạn proposal |
|---|---|
| GAP-SC-M12-001 | Default tab, chuyển kỳ và before-first-close; UI hiện có empty chung, NOT_BUILT/BUILT_EMPTY là contract proposal. |
| GAP-SC-M12-002 | Biến động giữa cutoff và batch, downtime và deadline chốt; không tự quyết as-of-cutoff thay as-of-batch. |
| GAP-SC-M12-003 | Withdraw khi giữ điểm, nhiều lần remove/restore; receipt history không tự giải quyết policy nghiệp vụ chồng lớp. |
| GAP-SC-M12-004 | Thứ tự grade rerank/live hide và ưu tiên trạng thái giao nhau; pipeline trong thiết kế là proposal. |
| GAP-SC-M12-005 | Nhãn ban cạnh Ẩn danh và cập nhật thông báo khi người cho đã xóa; không lộ tác giả/người cho cũ để hiển thị nhãn. User owner vẫn quyết profile visibility. |
| GAP-SC-M12-006 | Idempotency/concurrency/failure; cần kiểm lock, FK, unique và rollback trên PostgreSQL thật. |
| GAP-SC-M13-004, GAP-SC-M15-004 | Có feedback nhưng mẫu số 0; không tự trả 0%/100%. |
| GAP-SC-M15-001 | Role thay đổi và partial failure; ingress/final recheck là proposal, không cam kết network atomic. |
| GAP-SC-M15-002 | Origin ALL_TIME khi hệ thống rỗng và cách hiển thị bucket; không hardcode tháng fixture. |
| GAP-SC-M15-003 | Historical warning/manual-unban/AI-reason mapping phải do owner cung cấp. |
| DR-POST-UPVOTE-HISTORY | Chọn canonical RewardOperation receipt history, tránh đồng thời tạo ledger khác tại Post; cần alignment caller trước gen schema. |
| DR-STATS-SNAPSHOT-USERNAME | sortUsernameSnapshot cho keyset owner-local, display username hiện tại; cần chốt semantics khi rename. |

Các quyết định kỹ thuật dùng để review: receipt/unique/locks thay thao tác read-then-write không khóa; snapshot+version thay cursor trên bảng đang bị thay; aggregate owner ports và bounded IDs thay cross-owner SQL hoặc tải toàn bộ entity vào RAM. Đổi lại cần schema bổ sung, điều phối transaction và query/index phù hợp. Isolation đồng database cần REQUIRED; cùng timestamp nhưng khác snapshot không đủ bảo đảm nhất quán.

## Checklist từng luồng

- [ ] [Xem bảng xếp hạng theo chu kỳ và Lớp/Khối](view-leaderboards/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-001, GAP-SC-M12-004, GAP-SC-M12-006, DR-STATS-SNAPSHOT-USERNAME.
- [ ] [Xem điểm và thành tích trên hồ sơ](view-profile-achievements/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-001, GAP-SC-M12-005.
- [ ] [Xem tỷ lệ Topic gợi ý được giữ lại](view-topic-suggestion-quality/design.md) — đã viết và tự kiểm; còn GAP-SC-M13-004, GAP-SC-M15-001, GAP-SC-M15-002, GAP-SC-M15-004.
- [ ] [Xem thống kê người dùng](user-statistics/design.md) — đã viết và tự kiểm; còn GAP-SC-M15-001, GAP-SC-M15-002.
- [ ] [Xem thống kê nội dung](content-statistics/design.md) — đã viết và tự kiểm; còn GAP-SC-M15-001, GAP-SC-M15-002, GAP-SC-M15-004, GAP-SC-M13-004.
- [ ] [Xem thống kê kiểm duyệt](moderation-statistics/design.md) — đã viết và tự kiểm; còn GAP-SC-M15-001, GAP-SC-M15-002, GAP-SC-M15-003.
- [ ] [Cộng, trừ và hoàn điểm đóng góp đúng lần](apply-reverse-reward-points/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-003, GAP-SC-M12-006, DR-POST-UPVOTE-HISTORY.
- [ ] [Trao huy hiệu theo mốc tổng điểm](award-threshold-badges/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-006.
- [ ] [Tính bảng xếp hạng toàn thời gian định kỳ](refresh-all-time-ranking/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-006, DR-STATS-SNAPSHOT-USERNAME.
- [ ] [Chốt tuần, tháng và trao Ngôi sao tuần](close-period-award-weekly-star/design.md) — đã viết và tự kiểm; còn GAP-SC-M12-001, GAP-SC-M12-002, GAP-SC-M12-006, DR-POST-UPVOTE-HISTORY, DR-STATS-SNAPSHOT-USERNAME.

Checkbox giữ mở là trạng thái nghiệm thu có quyết định còn mở, không có nghĩa chưa viết tài liệu. Tất cả user review pending và runtime false. Xem [index](README.md), [CONTRACTS](CONTRACTS.md) và [checklist toàn dự án](../CHECKLIST.md).
