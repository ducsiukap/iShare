# AI — danh mục thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Thành viên2 theo module code `ai` trong PLAN-002. Đã soạn6/6 luồng, mỗi luồng một design.md cùng Mermaid/SVG; không tạo ba tầng báo cáo hoặc triển khai application.

Bắt đầu bằng [CONTRACTS](CONTRACTS.md), xem [REVIEW](REVIEW.md), rồi mở từng flow. Bộ này có7 class diagrams và10 sequence diagrams, tổng17 SVG nền trắng. Các flow nội bộ ghi client N/A; summary bổ sung boundary client do Post sở hữu để đối chiếu HTTP và cache, không tạo UI/endpoint AI mới.

| Luồng | Đầu ra | Caller / kết quả |
|---|---|---|
| Gọi provider AI với cờ hiệu lực, timeout và ngân sách retry | [design.md](provider-call-budget/design.md) | Foundation timeout/cờ/retry; phân biệt INLINE và job CALLER-managed budget |
| Chấm điểm kiểm duyệt bài và bình luận | [design.md](moderate-content/design.md) | Post/comment→4 điểm→finding; Content/Administration quyết nghiệp vụ |
| Tạo vector cho bài và truy vấn tìm kiếm | [design.md](generate-embeddings/design.md) | Post vector bền và query vector tạm; Post giữ version/backfill, Discovery giữ search |
| Gọi AI lấy gợi ý Topic | [design.md](suggest-topics/design.md) | Raw gợi ý/log→Topic authoritative catalog filter/selection/feedback |
| Tạo, tái sử dụng và vô hiệu hóa tóm tắt | [design.md](summarize-and-invalidate-cache/design.md) | Post boundary→cache24h/compute/apply→SummaryView, edit/TTL invalidate |
| Ghi nhật ký AI theo loại lời gọi | [design.md](record-ai-decision-log/design.md) | Một row/logical call thực; đọc evidence chỉ qua appeal đã authorize |

## Hợp đồng cần giữ khi gen

1. AiCallExecutor/OpenAiClient dùng một retry owner. SDK không tự retry; job dùng attempt một lần sau reserve bền, request sync dùng execute tối đa2 attempts.
2. AI chỉ phụ thuộc Common. Không dùng Post/User/Topic/Administration repositories để tự kiểm quyền hoặc ghi nghiệp vụ caller.
3. SummaryView public giữ summary/textVersion của Post; entity giữ content/sourceTextVersion. Cache hit không cấp quyền và không gia hạn TTL.
4. Raw Topic log giữ tên ngoài catalog, Topic lọc danh mục. Query embedding và summary không ghi AiDecisionLog.
5. Source GAP vẫn mở; các phương án fail-safe/version/unique callId được ghi rõ là proposal và schema cần bổ sung.

Gộp các method trong sơ đồ vào cùng AiService/AiServiceImpl, không tạo một class trùng tên mỗi folder. Facade `AiService.isAvailable(AiFeature)` dùng Common effective switches; facade `AiService.decisionsFor(AiSubject)` có thể delegate AiDecisionLogService sau caller authorization theo ARCH. Các facade này không sinh journey/HTTP mới. `SummaryService` dùng split lookup/generate/store để không giữ transaction qua provider.

## Trạng thái

Đã tự kiểm render, số bước authored, method/số tham số class–sequence, link và SHA nguồn. Cả6 flow còn quyết định nguồn mở nên checklist giữ [ ]; đây không phải thiếu tài liệu. Mọi flow chờ người dùng review, runtime false. Statistics chất lượng Topic/FR-M13-10 thuộc module Statistics tiếp theo, không bị bỏ sót khỏi inventory hoặc đưa thành LLM evaluation trong AI.
