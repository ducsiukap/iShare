# Thiết kế module Interaction

[Vietnamese Doc] — 07/12/2026. Thành viên 2; một design.md mỗi luồng phục vụ gen code.

[Đọc review tổng hợp và các điểm mở](REVIEW.md) · [Checklist](../CHECKLIST.md#tv2--interaction).

| Luồng | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Lưu và bỏ lưu bài viết](bookmark-unbookmark-post/design.md) | 2 / 3 / 5 | 6 / 8 | 10 | NOTE-M02-04 |
| [Dọn Bookmark và chuyển/dọn quan hệ theo lifecycle](cleanup-and-transfer-relations/design.md) | 1 / 3 / 4 | 0 / 0 | 12 | DR-TOPIC-CATALOG-GUARD |
| [Theo dõi và bỏ theo dõi User hoặc Topic](follow-unfollow-user-topic/design.md) | 2 / 3 / 5 | 14 / 16 | 10 | GAP-SC-M07-002, DR-TOPIC-CATALOG-GUARD |
| [Xem danh sách Bookmark cá nhân](view-bookmarks/design.md) | 2 / 2 / 4 | 6 / 7 | 11 | Đạt tự review tài liệu |
| [Xem danh sách follower và following](view-follow-lists/design.md) | 2 / 2 / 4 | 5 / 6 | 9 | Đạt tự review tài liệu |

Tổng5 luồng,22 SVG;52 ca IMP chưa chạy runtime. Hai query đã đạt tự review tài liệu; ba luồng còn GAP/NOTE/DR giữ chưa tích. Chờ user review toàn bộ module.
