<!-- [Vietnamese Doc] Sổ theo dõi tiến độ thiết kế Class Diagram & Sequence Diagram cho 8 tính năng. -->

# Tiến độ thiết kế Class Diagram — 8 tính năng iShare

Cập nhật: 2026-12-06 10:50+07 · Trạng thái: **HOÀN TẤT 100%** (8/8 tính năng đã nâng cấp theo chuẩn báo cáo mới — **190 SVG** nền trắng, **112 sơ đồ tuần tự** đều có thuyết minh tiếng Việt tự viết đạt `--check --require-authored`, `report.md` dùng biểu đồ lớp phân tầng gọn `namespace` + tuần tự thuần luồng chuẩn happy path, 0 lỗi `--check`, 0 liên kết hỏng).

| # | Module & Tính năng | Thư mục | Cấu trúc | Đợt | Trạng thái | Kết quả xác minh |
|---|---|---|---|---|---|---|
| 0 | M05 Vô hiệu hóa / kích hoạt lại Tag | `M05-tag-enable-disable/` | 1 luồng (2 lệnh đối xứng) | Mẫu | `rendered_verified` | 3 `.md`, **11 SVG**, 6 sequence (`--check --require-authored` PASS) |
| 1 | M04 Bình luận và trả lời bình luận | `M04-comment-and-reply/` | 1 luồng (gốc + trả lời) | Đợt 1 | `rendered_verified` | 3 `.md`, **13 SVG**, 8 sequence (`--check --require-authored` PASS) |
| 2 | M01 Đăng ký tài khoản | `M01-account-registration/` | `M01_common/` + 2 biến thể | Đợt 1 | `rendered_verified` | 7 `.md`, **23 SVG**, 13 sequence (`--check --require-authored` PASS) |
| 3 | M16 Gửi và quản lý tin nhắn | `M16-messaging/` | `M16_common/` + 2 biến thể | Đợt 1 | `rendered_verified` | 7 `.md`, **19 SVG**, 11 sequence (`--check --require-authored` PASS) |
| 4 | M03 Tạo và đăng bài viết | `M03-create-and-publish-post/` | `M03_common/` + 2 biến thể | Đợt 1 | `rendered_verified` | 7 `.md`, **24 SVG**, 16 sequence (`--check --require-authored` PASS) |
| 5 | M06 Tìm kiếm nội dung học tập | `M06-learning-content-search/` | `M06_common/` + 4 biến thể | Đợt 2 | `rendered_verified` | 13 `.md`, **32 SVG**, 18 sequence (`--check --require-authored` PASS) |
| 6 | M08 Xử lý báo cáo vi phạm | `M08-report-handling/` | `M08_common/` + 4 biến thể | Đợt 2 | `rendered_verified` | 13 `.md`, **41 SVG**, 27 sequence (`--check --require-authored` PASS) |
| 7 | M14 Khám phá nội dung thịnh hành | `M14-trending-discovery/` | `M14_common/` + 4 biến thể | Đợt 2 | `rendered_verified` | 13 `.md`, **27 SVG**, 13 sequence (`--check --require-authored` PASS) |
