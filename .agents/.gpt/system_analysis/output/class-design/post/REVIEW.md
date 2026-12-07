# Review toàn bộ module Post — Thành viên 1

[Vietnamese Doc] — 07/12/2026. Đã soạn và tự review kỹ thuật **12/12 luồng cần bổ sung**. Chờ bạn review; chưa triển khai application code hoặc nghiệm thu runtime. Đã nghỉ15 giây giữa các luồng trong đợt soạn tuần tự theo yêu cầu.

Mỗi luồng có một tài liệu đọc chính `design.md`, gộp phân tích, thiết kế lớp và hợp đồng triển khai; SVG nằm cạnh trong `diagrams/`. Luồng tương tác có class client/server và sequence client/server; embedding là job hệ thống nên ghi client N/A, không tạo giao diện giả. Các sequence job/notification/invalidation được tách khi có cấu trúc riêng.

## 1. Danh mục để review

`[x]` trong bảng này nghĩa là **đã viết, render và tự review kỹ thuật**, không phải user approval. Checklist gốc giữ `[ ]` cho các luồng còn quyết định nguồn/schema; cả hai trạng thái được ghi riêng trong manifest.

| Tài liệu | Tự review | Class / sequence | Truy vết E / terminal / AUT | Điểm mở |
|---|---|---:|---:|---|
| [Đọc bài viết và kết quả poll theo quyền](read-post/design.md) | [x] | 2 / 2 | 11 / 12 / 0 | Không còn điểm mở riêng |
| [Bỏ phiếu, đổi và rút phiếu poll](vote-poll/design.md) | [x] | 2 / 2 | 7 / 7 / 0 | Không còn điểm mở riêng |
| [Đổi hạn, kết thúc và thêm lựa chọn poll](manage-poll/design.md) | [x] | 2 / 3 | 15 / 18 / 2 | Không còn điểm mở riêng |
| [Xem lịch sử sửa bài](view-revisions/design.md) | [x] | 2 / 2 | 3 / 4 / 0 | Không còn điểm mở riêng |
| [Tự ẩn và hiện lại bài](hide-unhide-post/design.md) | [x] | 2 / 3 | 27 / 30 / 0 | GAP-SC-M13-001, GAP-SC-M13-002, GAP-SC-M13-003, DR-POST-SCAN-SCHEMA |
| [Khóa, hạ mức khóa và mở khóa bài](lock-unlock-post/design.md) | [x] | 2 / 2 | 11 / 13 / 0 | DR-POST-LOCK-AUDIT |
| [Xóa mềm và khôi phục bài](delete-restore-post/design.md) | [x] | 2 / 3 | 11 / 13 / 1 | GAP-SC-M12-003 |
| [Xem lại bài trong ngữ cảnh xử lý hoặc khiếu nại](review-own-content/design.md) | [x] | 2 / 2 | 8 / 10 / 0 | DR-POST-REVIEW-IDENTITY |
| [Nhắc tên trong nội dung từ gợi ý tới thông báo](mention-in-content/design.md) | [x] | 2 / 3 | 16 / 17 / 1 | DR-POST-MENTION-POLICY, DR-POST-RICHTEXT-FORMAT |
| [Yêu cầu và xem tóm tắt bài viết](summarize-post/design.md) | [x] | 2 / 3 | 16 / 17 / 1 | GAP-SC-M13-001, GAP-SC-M13-002, GAP-SC-M13-003, DR-POST-TEXT-NORMALIZATION, DR-POST-AI-VERSION-SCHEMA |
| [Đặt trạng thái upvote bài và bình luận](upvote-content/design.md) | [x] | 2 / 3 | 47 / 48 / 1 | GAP-SC-M12-003, GAP-SC-M12-005, GAP-SC-M12-006, DR-POST-UPVOTE-HISTORY |
| [Tạo và tạo bù embedding bài](embedding-job/design.md) | [x] | 1 / 2 | 0 / 0 / 2 | GAP-SC-M13-001, GAP-SC-M13-002, GAP-SC-M13-003, GAP-SC-M13-005, DR-POST-AI-VERSION-SCHEMA, DR-POST-TEXT-NORMALIZATION |

Mở SVG gốc bên dưới mỗi Mermaid để zoom sơ đồ rộng. Đọc mục5 cho HTTP/DTO/query/field mapping, mục6 cho thuật toán/transaction, mục7–8 cho lời gọi từng bước, mục9 cho toàn bộ nhánh nguồn, mục10 cho ca nghiệm thu dự kiến, mục11 cho quyết định/dependency.

## 2. Mẫu đối chiếu và phạm vi không sinh lại

Các mẫu sau đã đọc để đối chiếu độ chi tiết: control→operation, lớp typed FE/BE, constructor, query, transaction, return/error và sequence authored. Chúng giữ baseline riêng; ARCH v0.11/ADR003 thay các phần kỹ thuật cũ như ProblemDetail, SQL xuyên owner, retry và OAuth. Không ghi đè bộ báo cáo cũ.

- [Tạo/gửi/sửa bài ngoài nhóm](../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [Post common và job](../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [Bình luận và trả lời](../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

Các luồng tạo bài, nháp/gửi lại/sửa bài và bình luận đã có bộ đại diện được dẫn lại ở checklist/coverage. Đợt này bổ sung12 hành trình còn thiếu theo manifest; không có nghĩa Post chỉ có12 chức năng, cũng không giảm inventory160 luồng chính/64 tự động của toàn hệ thống xuống12 hoặc49.

## 3. Những phần đã chuẩn hóa để gen code

| Nội dung | Hợp đồng cần theo |
|---|---|
| HTTP/errors | Numeric `ApiResponse<T>={code,message,data}`, validation `data.errors`; không dùng ProblemDetail/businessCode cũ |
| Owner | Repository chỉ service cùng module; workflow gọi service Post/User/Group/AI/Statistics/Administration/Interaction/Notification |
| Transaction | Required writes cùng transaction; provider ngoài write lock, SSE sau commit; không REQUIRES_NEW nối tiếp/broker/outbox |
| Poll | Deadline server-authoritative; tập lựa chọn đích, results null khi chưa được phép; tỷ lệ theo selections, không participants |
| Unhide rescan | PUBLISHED trong lúc chờ; điểm>=0.5 chỉ FLAGGED, không REJECTED; lỗi hết lượt không tự manual-queue |
| Delete | Restore trước168 giờ, prior PENDING→DRAFT; permanent giữ dữ liệu, điểm/bookmark chỉ cập nhật đúng transition |
| Review | Context được owner xác minh, read-only; không browse deleted hoặc lộ reporter/PII đã xóa |
| Mention | Gợi ý<=5/debounce300ms, atom theo userId; draft không notice, public edit chỉ target mới; MENTION không email |
| Summary | Gate trước cache,>=300 từ, shared24h,10s/attempt và retry sau2s; không AiDecisionLog/backfill |
| Upvote | Desired active; no-op không point/notice; +2Post/+1Comment, owner xét badge/gộp notice, lịch sử phải giữ riêng |
| Embedding | needs marker cùng contentTx, current text version/token, vector1536;1min initial/10min retry,5s/attempt+2s retry |

Các domain methods/DTO/service signatures/index/constraints ghi proposed là việc cần triển khai trên skeleton, không phải bằng chứng đã có runtime. Không copy toàn bộ source mẫu cũ mà bỏ qua các thay đổi này.

## 4. Schema và hợp đồng liên module cần review trước gen code

| Điểm mở | Luồng ảnh hưởng | Việc cần chốt |
|---|---|---|
| DR-POST-SCAN-SCHEMA; DR-POST-AI-VERSION-SCHEMA | Unhide, summary, embedding | Một migration thống nhất textVersion/scanVersion, embeddingTextVersion, task/lease/token/attempt/cycle và receipt; không dùng updatedAt thay version nội dung |
| DR-POST-TEXT-NORMALIZATION | Summary, embedding | Cùng phép rút plain text, mention labels và đếm từ; snapshot SC summary dùng tách khoảng trắng |
| DR-POST-LOCK-AUDIT | Lock | Audit enum chưa có khóa bài; không dùng LOCK_GROUP cho Post, không tự thêm reason UI |
| DR-POST-REVIEW-IDENTITY | Context review | Map terminal khi tác giả DELETED: retained content và mục tiêu lấy danh tính thật; không phục dựng PII |
| DR-POST-MENTION-POLICY | Mention | Self-mention, target đổi trạng thái giữa chọn/publish, re-notify qua hide/public |
| DR-POST-RICHTEXT-FORMAT | Mention và editor đại diện | Serialize structured mention atom trên contentString, sanitation và version document |
| DR-POST-UPVOTE-HISTORY | Upvote/Statistics | Owner lịch sử actual transitions, timestamps/point receipts cho batch tuần/tháng; source current rows không đủ |
| GAP-SC-M13-001/002/003/005 | Các luồng AI | Raw invalid, cạnh tranh/version, cờ/quyền/late và backfill state; thiết kế đưa đề xuất, không đóng GAP nguồn |
| GAP-SC-M12-003/005/006 | Delete, upvote | Chuỗi trừ/hoàn lặp, nhãn ban/ẩn danh/giver xóa, trùng/lỗi lưu/giao; cần TV2 review phần owner |

Phần Post đã mô tả điểm gọi và dữ liệu trao đổi của các owner TV2; không nhận thay phần triển khai nghiệp vụ AI/Statistics/Administration/Interaction. Cần kiểm tra thống nhất các signature với owner khi bắt đầu code, đặc biệt required writes join transaction và lock order User→Post→child.

## 5. Bằng chứng kiểm tra và giới hạn

- **53 Mermaid/53 SVG**: render và `--check` đạt, nền trắng; đã preview trên nền tối.
- **30 sequence authored**: `sync_sequence_steps.py --check --require-authored` đạt; mỗi message có bước diễn giải đúng1..N.
- **172 nhánh E, 189 terminal rows, 18 SC và 8 AUT được liên kết**. Một tài liệu có thể gộp nhiều SC; không coi số tài liệu là số nghiệp vụ nguồn.
- **616 link trong12 thiết kế**, không link local hỏng; source SHA-256 khớp snapshot.
- **100 ca nghiệm thu dự kiến**; chưa chạy runtime, chưa gen code. Kiểm tra method đã đối chiếu các lời gọi có cú pháp operation trong sequence với lớp; pseudo-step/guard/constructor được review riêng.
- Những sửa qua review: short-circuit Post missing trước authorId; Poll job/rescan qua service owner; log rescan cả final failure; DTO TTL theo thời điểm tạo; persist Notification trước CountedUpvoter; Upvote history và embedding result receipt được nêu rõ.
- Các GAP/DR không tự được đóng chỉ vì đã vẽ sơ đồ. Tự review tài liệu khác với nghiệm thu nghiệp vụ, user approval và runtime acceptance.

## 6. Theo dõi tập trung

- [Checklist Thành viên1](../CHECKLIST.md)
- [Coverage theo SC](../coverage-register.md)
- [Manifest máy đọc được](../flow-manifest.json)
