# Sổ mâu thuẫn và phụ thuộc — chạy lại class design (song song)

[Vietnamese Doc] Mỗi dòng một mâu thuẫn giữa nguồn (SC/FR, ARCH v0.5, DB/CD, bàn giao UI) phát hiện khi thiết kế. Tài liệu thiết kế chỉ dẫn mã ở đây.

| Mã | Feature | Loại | Nguồn lệch | Vấn đề | Đề xuất | Trạng thái |
|---|---|---|---|---|---|---|
| AC-M05-01 | M05 | DB | FR-M10-14.02 ↔ DB-M10/DB-SYS `admin_logs` | `admin_logs` không có `tag_id` (cũng không có cột trỏ Topic cho ADD/MERGE/DELETE_TOPIC), nên dòng nhật ký Admin DISABLE_TAG/ENABLE_TAG không trỏ được tới Tag | Thêm `admin_logs.tag_id` (FK `tags(id)`, null được); xem xét `topic_id` cho thao tác Chủ đề. Bổ sung vào `review-v0.5/downstream-changes.md` | Mở |
| AC-M05-02 | M05 | ARCH | ARCH §5.10 `disable(actorId, tagId, reason)` | Service cần biết người làm có phải ADMIN để gọi `AuditService.both` | `disable(actorId, actorRole, tagId, reason)`, vai trò lấy từ cổng chặn | Đề xuất |
| AC-M05-03 | M05 | UI | screen-inventory SCR-M05-04 ↔ SC-M05-008 | Chỉ có artboard cho hộp thoại vô hiệu hóa; kích hoạt lại cũng có lý do tùy chọn nên cần hộp thoại tương tự. Artboard `disable-dialog` lấy `#abc` (đang "Vô hiệu hóa" trên bảng) làm ví dụ | Thêm `enable-dialog`, `enable-busy`, `enable-error` dùng lại `TagStatusDialog`; đổi ví dụ dialog sang Tag đang hoạt động | Đề xuất |
| AC-M05-04 | M05 | SC | SC-M05-007 E1.1, SC-M05-008 E1.1 | Nguồn chưa quy định có ghi nhật ký cho lệnh không đổi trạng thái | Giả định không ghi (không có thao tác) | Giả định |
