# Thiết kế module Topic phục vụ gen code

[Vietnamese Doc] — 07/12/2026. [Review toàn module](REVIEW.md) · [Checklist chung](../CHECKLIST.md) · [Manifest TV2](../flow-manifest-tv2.json).

Đã có8/8luồng mới và1bản bổ sung Tag, tổng42SVG/24sequence. Chưa gen code/runtime; user review pending.

| Tài liệu | Class / sequence / SVG | E / terminal | IMP | Điểm mở |
|---|---|---|---|---|
| [Gắn và chốt Tag tự do cho bài](assign-freeform-tags/design.md) | 2 / 2 / 4 | 17 / 18 | 14 | DR-TOPIC-INACTIVE-TEXT, DR-TOPIC-TAG-EDIT-PATCH |
| [Gán và chốt Topic cho bài của mình](assign-topic-to-own-post/design.md) | 2 / 3 / 5 | 39 / 32 | 14 | DR-TOPIC-INACTIVE-TEXT, DR-TOPIC-TAG-EDIT-PATCH, DR-TOPIC-SUGGESTION-SCHEMA, DR-POST-TEXT-NORMALIZATION |
| [Xem danh mục Topic và Tag](browse-topic-tag-catalog/design.md) | 2 / 3 / 5 | 5 / 6 | 8 | Không điểm mở riêng |
| [Thêm Topic vào danh mục](create-topic/design.md) | 2 / 3 / 5 | 6 / 7 | 13 | DR-TOPIC-CANONICAL-SCHEMA |
| [Xóa Topic không có bài ngoài nháp](delete-unused-topic/design.md) | 2 / 3 / 5 | 10 / 11 | 13 | DR-TOPIC-CATALOG-GUARD |
| [Gộp Topic nguồn vào Topic đích](merge-topics/design.md) | 2 / 3 / 5 | 5 / 6 | 13 | DR-TOPIC-CATALOG-GUARD, DR-TOPIC-MERGE-AUDIT-CONTEXT |
| [Đổi Topic và Tag trên bài người khác](moderate-post-classification/design.md) | 2 / 2 / 4 | 20 / 20 | 11 | DR-TOPIC-OPTIONAL-AUDIT-REASON, DR-TOPIC-TAG-EDIT-PATCH, DR-TOPIC-INACTIVE-TEXT, NOTE-M05-05 |
| [Lấy gợi ý và hoàn tất lựa chọn Topic](suggest-and-confirm-topic/design.md) | 2 / 3 / 5 | 20 / 21 | 15 | DR-TOPIC-SUGGESTION-SCHEMA, DR-POST-TEXT-NORMALIZATION, NOTE-M05-01 |

[Bổ sung contract Tag và rà ADR](tag-contract-alignment/design.md) —2class/2sequence/4SVG, không tạo lại báo cáo.
