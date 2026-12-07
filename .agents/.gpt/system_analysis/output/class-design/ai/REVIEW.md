# AI — tự review và quyết định cần chốt

[Vietnamese Doc] — 07/12/2026. Đã soạn6/6 luồng AI phục vụ gen code, chờ người dùng review. Chưa gọi provider, triển khai application, chạy PostgreSQL hoặc báo các IMP là test đã pass.

## Kiểm chứng tài liệu

- [x]7 class diagrams và10 sequence diagrams render thành17 SVG, nền trắng và có Mermaid editable.
- [x]10 sequence có autonumber/diễn giải authored khớp số message; đã rà riêng transaction, final return và constructor/cache/log.
- [x]Không có lời gọi thiếu method hoặc lệch số tham số trong class tương ứng.
- [x]Không có đường dẫn local gãy hoặc source SHA drift trong các flow.
- [x]Đã xem preview6 folder trên nền tối và contact sheet toàn module; dùng SVG để zoom constructor/sequence chi tiết.
- [x]Giữ nguyên primary ownership: AI không có primary SC;6 SC-M13-001..006 là supplementary integration trace. Hai AUT do AI chịu trách nhiệm là log003 và cache004; embedding AUT001/002 vẫn thuộc Post.

Có135 nhánh E khác nhau từ6 supplementary SC được đối chiếu trong các tài liệu liên quan. Nhánh publish, warning, group gate, search ranking, Topic selection thuộc caller đã ghi rõ, không được hiểu AI sẽ implement tất cả iShare scenario. Tổng42 acceptance IMP là kế hoạch kiểm khi gen, không phải kết quả runtime.

## Những alignment đã làm rõ

| Điểm cần tránh | Thiết kế hiện hành |
|---|---|
| SDK/service/job mỗi tầng retry2 lần | Một retry owner; callOnce không retry, attempt cho job, execute cho sync |
| Đợi cron1/10 phút thay retry2 giây | Hai attempts normal path cách2s ngoài transaction; cron dành cho initial/backfill cycles |
| AI tự lọc/gán Topic theo cách đọc ARCH cũ | SC-M13-005 M4/FR05.02: Topic owner authoritative filter, raw log giữ nguyên |
| Public summary đổi field thành content | SummaryView của Post dùng summary và textVersion; map entity.content/sourceTextVersion |
| Cache hit coi như đã có quyền | Post gate trước lookup và recheck trước return/apply; masterOFF không trả cache |
| Ghi row mỗi attempt hoặc log cả summary/query | Một log cuối/logical call chỉ cho3 AiCallType thực |
| Constructor summary mới dù đã có inverse row | Existing cache dùng managed replaceText; new constructor3args và gán sourceTextVersion đề xuất |

## GAP và phụ thuộc còn mở

| Nguồn | Ảnh hưởng / cần review |
|---|---|
| GAP-SC-M13-001 | Malformed raw, thiếu/sai điểm, vector sai chiều, Topic/summary sai hợp đồng: phân loại retryable và logstatus chưa chốt. Có proposal strict typed invalid-output, không silently clean/success. |
| GAP-SC-M13-002 | Edit trong lúc provider chạy, hai cache miss, vector cũ: đề xuất monotonic version/fence, Post→cache lock và single-flight; chưa tự đóng BA GAP. |
| GAP-SC-M13-003 | Flag/quyền thay đổi giữa attempts/cache/return, response muộn: recheck/cancel/discard là technical proposal cần review phối hợp caller. |
| GAP-SC-M13-005 | Cadence/ưu tiên backfill, bài đổi trạng thái và thời điểm hoàn tất: Post owner giữ queue; AI không tạo queue/job thứ hai. |
| GAP-SC-M13-006 | Draft chưa có identity bền và log khi cờ chặn trước outbound: không coi subjectnull/AI_OFF log giả là hợp đồng đã đủ. |
| DR-POST-TEXT-NORMALIZATION | Summary word count/plain text dùng utility chung của Post, không tự chốt tokenizer khác tại AI. |

GAP-SC-M13-004 về mẫu số chất lượng Topic bằng0 thuộc Statistics/FR-M13-10, không phải một provider capability thiếu trong6 flow này. Thiết kế hiện hành đã có đường thành công và lỗi đã rõ; agent phải giữ các nhánh chưa chốt trong decision list thay vì tự biến proposal thành yêu cầu đã duyệt.

## Schema và triển khai cần thực hiện sau review

AiDecisionLog cần logicalCallId unique để chống duplicate finish, PostSummary cần sourceTextVersion để gắn cache đúng text. Constructors source7/3 args không tự có các field bổ sung. Post persisted tasks/version/budget thuộc thiết kế caller. Tất cả schema/method additions trong tài liệu là công việc gen/implement tiếp theo, chưa sửa Java/DB/CD/FR trong lượt viết tài liệu.

Database/cache/ledger writes dùng transaction ngắn và ownership rõ; network không atomic với DB. Nếu persistence log lỗi, retry finish từ receipt thay gọi provider lại mù. Unique receipt cho row không chứng minh exactly-once outbound qua crash. SDK adapter phải được kiểm phiên bản thực khi triển khai; tài liệu không khẳng định đã gọi đúng một API SDK chưa có trong skeleton.

## Checklist luồng

- [ ] [Gọi provider AI với cờ hiệu lực, timeout và ngân sách retry](provider-call-budget/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-003.
- [ ] [Chấm điểm kiểm duyệt bài và bình luận](moderate-content/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-003.
- [ ] [Tạo vector cho bài và truy vấn tìm kiếm](generate-embeddings/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-002, GAP-SC-M13-003, GAP-SC-M13-005.
- [ ] [Gọi AI lấy gợi ý Topic](suggest-topics/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-003, GAP-SC-M13-006.
- [ ] [Tạo, tái sử dụng và vô hiệu hóa tóm tắt](summarize-and-invalidate-cache/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-002, GAP-SC-M13-003, DR-POST-TEXT-NORMALIZATION.
- [ ] [Ghi nhật ký AI theo loại lời gọi](record-ai-decision-log/design.md) — đã viết và qua tự kiểm tĩnh; còn GAP-SC-M13-001, GAP-SC-M13-003, GAP-SC-M13-006.

Tất cả user review pending và runtime false. Xem [index](README.md) và [hợp đồng chung](CONTRACTS.md) trước khi gen.
