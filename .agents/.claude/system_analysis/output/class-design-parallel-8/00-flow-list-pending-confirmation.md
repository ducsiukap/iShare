# Danh sách luồng chờ xác nhận — thử nghiệm `designing-class-diagrams` trên 8 feature

Pha 1 (đọc nguồn, đề xuất danh sách luồng) đã xong cho cả 8 feature. Chưa có tài liệu thiết kế nào được ghi: skill yêu cầu xác nhận danh sách luồng trước khi thiết kế chi tiết.
Mọi kết quả thiết kế sẽ là bản nháp (US Chờ duyệt, SC Đang soạn, ARCH chờ duyệt triển khai). Không agent nào gặp blocker.

## Quyết định chung

- **G1 — Gốc package:** code dùng `vn.ishare` + Gradle, ARCH ghi `com.ishare` + Maven. Khuyến nghị: theo code (`vn.ishare`), giữ lớp/layer theo ARCH, ghi đề xuất sửa ARCH.
- Ở mọi feature: SC lệch ARCH → theo SC, ghi đề xuất sửa ARCH; chỗ trống trong nguồn → dùng giả định agent đã nêu.

## Danh sách luồng và điểm cần quyết (khuyến nghị in đậm)

| # | Feature / thư mục | Luồng đề xuất | Cần quyết |
|---|---|---|---|
| 1 | M01 Đăng ký — `M01-account-registration/` | `M01_email-registration`, `M01_google-registration`, `M01_common` (bước 3 thiết lập, kiểm tra trước khi tạo, mở phiên) | **C1:** ARCH tạo tài khoản Google không thu đồng ý → **một endpoint `/auth/google` hai pha (`SIGNUP_CONSENT_REQUIRED`, không ghi gì; lần sau gửi kèm đồng ý)** hoặc tách `/auth/google/register`. **D1:** link "Đổi email" không có trong FR/SC → **bỏ**. Email lỗi → **gửi sau commit ở bước 1; lệnh gửi lại gửi trong giao dịch** |
| 2 | M03 Tạo và đăng bài — `M03-create-and-publish-post/` | `M03_standalone-post`, `M03_group-post`, `M03_common` (soạn, lưu nháp, gửi, quét AI) | Loại SC-M03-006 (Mod duyệt hàng chờ) thành feature riêng: **có**. Luồng nhóm phủ SC-M11-018: **có**. Gọi M08 tự cảnh cáo (≥ 0.9): **có**. C1: ARCH không cho nháp chỉ có tệp → **endpoint tải tạm (`uploadId`)** |
| 3 | M04 Bình luận và trả lời — `M04-comment-and-reply/` | **Một luồng** (bình luận gốc và trả lời là nhánh) | Bắt đầu khi bình luận đã tải; chỉ thiết kế tới điểm chuyển giao quét M08: **đồng ý**. C-01: ARCH chạy AI đồng bộ (~12 giây) trái SC "hiện ngay" → **đưa quét ra khỏi request** |
| 4 | M05 Vô hiệu hóa / kích hoạt lại Tag — `M05-tag-enable-disable/` | **Một luồng**, hai lệnh disable/enable | `moderation_logs.reason` NOT NULL nhưng lý do tùy chọn → **lưu `""` tạm, đề xuất sửa DB**. UI thiếu ô lý do → **thêm `TagStatusDialog` từ UI-KIT** |
| 5 | M06 Tìm kiếm — `M06-learning-content-search/` | `M06_typeahead-suggestion`, `M06_query-search`, `M06_filter-browse`, `M06_search-history` (chỉ client), `M06_common` | Phạm vi: **giữ cả 4** hay chỉ query-search + filter-browse? Không gộp filter-browse vào query-search; SC-005 (chọn lịch sử) là lối vào của query-search: **đồng ý**. Truy vấn chỉ có khoảng trắng → **coi là rỗng** |
| 6 | M14 Thịnh hành — `M14-trending-discovery/` | `M14_trending-post`, `M14_trending-topic-tag`, `M14_post-scoring` (job), `M14_topic-tag-scoring` (job), `M14_common` | Đưa job tính điểm Topic/Tag (yêu cầu thuộc M05) vào: **có, tách riêng**. Lấy `id` làm khóa xếp cuối: **chấp nhận**. Snapshot giữ N lần tính, quá hạn → `TRENDING_SNAPSHOT_EXPIRED`: **N = 3** |
| 7 | M08 Xử lý báo cáo (chạy lại) — `M08-report-handling/` | `M08_post-report`, `M08_comment-report`, `M08_user-report`, `M08_group-report`, `M08_common` | Mở khóa nhóm (SC-015) **ngoài phạm vi**. Sequence Cảnh cáo/Ban **dùng chung**, nhóm thêm sequence Ban Owner. GAP-005: **không chặn, không rollback**. Dấu "bình luận chờ xét" **suy từ nhật ký HIDE_CONTENT**. C1: ARCH gộp mọi biện pháp vào kết luận, SC commit từng biện pháp → **theo SC, endpoint riêng cho từng biện pháp** |
| 8 | M16 Tin nhắn — `M16-messaging/` | `M16_send-message`, `M16_recall-message`, `M16_common`; không tách 1-1 / nhóm | Mốc đọc phía người nhận (SC-M16-003): **ngoài phạm vi**. Người ngoài cuộc 404, thành viên cũ 403 |
