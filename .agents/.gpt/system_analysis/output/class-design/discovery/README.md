# Thiết kế Discovery — Tìm kiếm và Feed

[Vietnamese Doc] — 07/12/2026. Ba feed mới và một bản hoàn thiện rà ADR tìm kiếm, tổng4 design.md/20 SVG. Chưa code/runtime; các source/schema/contract decisions còn mở.

Đọc [REVIEW.md](REVIEW.md) trước khi gen code: có phạm vi, cách đếm SC/E, điểm nguồn chưa chốt và trình tự tích hợp.

| Luồng mới | SC | Class / sequence / SVG | E / terminal occurrences |
|---|---|---|---|
| [Feed người dùng và Topic đang theo dõi](following-feed/design.md) | SC-M14-003, SC-M14-006 | 2 / 3 / 5 | 29/31 |
| [Feed nhóm đang tham gia](group-feed/design.md) | SC-M14-004, SC-M14-006 | 2 / 3 / 5 | 29/31 |
| [Feed bài mới ngoài nhóm](newest-feed/design.md) | SC-M14-005, SC-M14-006 | 2 / 3 / 5 | 22/24 |

[Hoàn thiện contract tìm kiếm cũ](search-contract-alignment/design.md) — mục rà ADR riêng, không thêm vào49 candidate flows.

[Checklist tổng](../CHECKLIST.md) · [Coverage](../coverage-register.md)
