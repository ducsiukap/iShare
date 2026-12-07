# AI — hợp đồng triển khai dùng chung

[Vietnamese Doc] — 07/12/2026. Phục vụ gen code theo sáu luồng trong checklist TV2. FR-M13 v1.3 đã chốt; US-M13 chờ duyệt, SC còn các GAP được giữ nguyên. Các quyết định kỹ thuật dưới đây là đề xuất triển khai, không phải thay đổi yêu cầu đã duyệt.

## Ownership và điểm vào

`ai` tầng2 chỉ phụ thuộc `common`, sở hữu `AiDecisionLog`, `PostSummary`, provider adapter và chính sách timeout/retry. Không import User/Post/Topic/Administration repository hoặc gọi service tầng cao để tự cấp quyền. FK JPA tới Post/Comment không cho phép truy cập nghiệp vụ xuyên association. Trusted caller cấp payload/snapshot và reference đã được owner xác minh; ORM reference chỉ dùng trong transaction ngắn để attach FK. Các helper association hiện tại có thể hydrate inverse collection, phải tính chi phí và không gọi ngoài transaction.

Post sở hữu publish/hide, scan tasks, textVersion/scanVersion, vector và hàng tạo bù. Administration sở hữu warning/ban/case/appeal. Topic sở hữu danh mục, đối chiếu kết quả, suggestion/feedback; Statistics tính chất lượng gợi ý, không AI đánh dấu đúng/sai. Discovery sở hữu tìm kiếm/quyền xem/rate limit. Workflow phối hợp owner services. AI không có HTTP controller hay trang riêng. Summary có boundary người dùng do Post sở hữu; tài liệu AI chỉ dẫn contract và bổ sung sơ đồ client để đối chiếu, không tạo feature FE `ai` trùng.

## Kiểu dữ liệu và API nội bộ

| Kiểu | Thành phần / bất biến |
|---|---|
| `ProviderOperation` | MODERATION, POST_EMBEDDING, QUERY_EMBEDDING, TOPIC_SUGGESTION, SUMMARY; enum kỹ thuật đề xuất, khác AiCallType chỉ có3 giá trị được ghi log |
| `AiSubject` | postId XOR commentId; một subject bền cho loại cần log. Query embedding/summary không dùng subject để tạo AiDecisionLog |
| `CallContext` | logicalCallId UUID, operation, inputVersion?, payloadDigest, retryOwner INLINE hoặc CALLER, attemptOrdinal; không chứa credential hoặc quyền do FE tự khai |
| `AttemptOutcome<T>` | SUCCESS(value,raw), PROVIDER_ERROR, TIMEOUT, INVALID_OUTPUT đề xuất; không biến INVALID_OUTPUT thành điểm sạch hoặc vector0 |
| `LogicalOutcome<T>` | SUCCESS, AI_OFF, FAILED, INVALID_OUTPUT đề xuất; giữ raw cuối có được, attemptsUsed và callId. INVALID_OUTPUT còn GAP001 về retry/logstatus |
| `ModerationResult` | SCORED(score,category,band,raw,callId), AI_OFF, FAILED; Admin exclusion là caller guard, không trả score0 giả |
| `EmbeddingResult` | SUCCESS(float[1536]), AI_OFF, FAILED; optional wrapper `embed/embedQuery` ánh xạ non-success thành Optional.empty, caller vẫn giữ chi tiết nội bộ khi cần log |
| `TopicSuggestionResult` | rawNames List<String>, rawOutput, provider outcome; Topic lọc danh mục hiện tại, không ghi đè raw để log |
| `SummaryView` | postId, summary, createdAt, expiresAt, textVersion, disclaimer; không trả JPA PostSummary/Post graph |

Methods cụ thể ở từng class diagram, interface trong `ai.service.interfaces`, impl trong `ai.service.impl`, DTO/value types thuộc AI; `OpenAiClient` là adapter SDK và `OpenAiProperties` đọc cấu hình provider từ môi trường. Không ghi secret, token, request text hay raw query vào operational log. Model IDs/dimensions theo ARCH, không coi việc đọc tài liệu này là đã kiểm phiên bản SDK hoặc khả năng provider hiện tại.

## Một owner duy nhất cho retry

SDK adapter `callOnce` **chỉ một attempt**, tắt retry tự động ở SDK/HTTP transport khi triển khai. AiCallExecutor cung cấp hai cách dùng chung policy:

1. `execute` cho request đồng bộ: INLINE là retry owner, tối đa2 attempts tuần tự, delay2 giây sau lần đầu lỗi; Topic/Discovery/Summary caller không retry lần nữa.
2. `attempt` cho job đã có persisted budget: CALLER là retry owner, AI chỉ chạy một attempt. Post workflow reserve attempt trên task trước outbound, sử dụng cùng DelayPolicy2 giây và chỉ gọi lại khi attemptCount còn nhỏ hơn2. Không gọi `scan/execute` tự retry2 lần bên trong vòng lặp job2 lần. Job crash sau admission vẫn tính lượt đã reserve; không tự mở lượt thứ3 cho cùng logical scan/version.

Moderation và embedding5s mỗi attempt, Topic/summary10s. Budget outbound tối đa12s hoặc22s theo source; thời gian DB/queue và serialization không được quảng cáo là đã nằm trọn trong network budget. Transport timeout phải bao phủ toàn lần gọi đến khi nhận đủ kết quả; cancellation/fencing loại response muộn. Không chạy hai attempts song song. Không thêm circuit breaker tự tắt cờ, global AI quota hoặc nhân retry vì ghi DB lỗi. Rate limit Topic10/60s và Search20/60s nằm caller, summary không quota riêng.

Backfill embedding là logical call mới theo cadence/cycle của Post, không retry vô hạn một call. Initial/retry jobs và persisted budget đã có thiết kế trong Post; AI không tạo job hàng bù thứ hai. Chưa chốt malformed output là retryable hay không và cờ đổi giữa attempts: mô tả đường lỗi riêng, giữ GAP001/003 mở. Lựa chọn kỹ thuật đề xuất là fail-closed typed INVALID_OUTPUT và không cấp thêm attempt ngoài2; chưa được coi là chính sách BA đã chốt.

## Feature switches thực tế

Common `FeatureSwitchService` có `isOn(ConfigSwitchName)`, `isAiOn(ConfigSwitchName)`, `snapshot()`, `set(name,SwitchStatus)`, `initializeDefaults()`. Map Moderation→AI_MODERATION, cả embedding→AI_SEARCH, Topic→AI_TOPIC_SUGGESTION. Summary chỉ `isOn(AI_ENABLED)`. AI_OFF trước outbound: không provider call, không log quyết định giả, caller áp fallback. Summary masterOFF không được trả cache dù còn24h.

Mỗi logical call mới đọc trạng thái mới; phương án recheck trước attempt2 và trước trả cache/apply được ghi thành đề xuất cho GAP003, không tự chốt kết quả đang in-flight. Không giữ transaction database hoặc lock User/Post trong lúc gọi provider hay đợi2s. Người dùng/provider trả lỗi không làm thay công tắc.

## Payload, outcome và log

Moderation: post gửi title/plain body/poll/ảnh, không PDF/DOCX/XLSX/PPTX; comment chỉ chữ. Cấm scan Admin và chat trước khi gọi AI. Bốn điểm hữu hạn trong[0,1], max; hòa ưu tiên HARASSMENT→HATE→SEXUAL→VIOLENCE. HIGH≥0.9, SUSPICIOUS≥0.5 và<0.9, CLEAN<0.5. Spam/plagiarism/misinformation không là classifier AI. Một result được caller dùng chung cho cổng nội dung và sanction, không gọi AI lần hai để quyết warning.

Embedding: title+plain body của Post hoặc query text của authenticated search. Vector1536, finite; không dùng vector sai chiều/NaN, không tự pad/truncate. Query không persistent cache/log/raw request. Post owner lưu đúng một vector hiện tại, đánh dấu thiếu/backfill khi off/failure; không ghi Post embedding từ AI repository.

Topic: chỉ title/plain body và catalog prompt của caller, không files/poll/tags. Kết quả raw được log trước lọc. ARCH mô tả AI đối chiếu catalog, nhưng SC-M13-005 M4 và FR-M13-05.02 giao đối chiếu cho M05: **giữ Topic owner làm authoritative filter**, cần sửa cách hiểu ARCH §5.9. AI adapter có thể hướng prompt theo catalog nhưng không ghi selection hoặc feedback. Kết quả danh sách hợp lệ nhưng toàn tên lạ vẫn là provider success trong AI log; Topic trả empty/failed recommendation riêng.

AiDecisionLog chỉ MODERATION_SCAN, POST_EMBEDDING, TOPIC_SUGGESTION; một row cho toàn logical call thực tế, không một row mỗi attempt. Không log SUMMARY hoặc QUERY_EMBEDDING. Initial error rồi success→một success; hai error→một failed row; raw nullable theo dữ liệu thực có, band chỉ cho moderation hợp lệ. Gắn đúng Post/Comment và giữ vô hạn kể cả tác giả DELETED. AI log khác audit Mod/Admin, không notification lỗi mới hoặc trang log toàn cục. Administration scope appeal phải được kiểm trước `decisionsFor(subject)`; service AI nhận subject nội bộ, không tự nhập User/Appeal để tạo vòng phụ thuộc.

`AiDecisionLog` constructor thực7 args `(callType,isSuccess,rawOutput,createdAt,scoreBand,post,comment)`. Bổ sung `logicalCallId` unique là schema đề xuất để chống log lặp do retry finish; raw/subject/callType phải khớp nếu trùng key, không silently overwrite. Subject bản soạn chưa ID bền và AI_OFF log còn GAP006: đường đã rõ yêu cầu Post tạo draft ID bền trước call hoặc caller giữ receipt để bind hợp lệ; không log null subject như thể đã đáp ứng FR08.03.

## Summary, version và transaction

Caller Post kiểm session/quyền đọc, ≥300 từ title+plain body, masterON trước cache lookup và kiểm lại quyền trước trả kết quả. Cache dùng chung theo Post/textVersion, không theo user; hit không kéo dài TTL. Valid khi `createdAt > now−24h`, đúng24h invalid. Edit title/body tăng monotonic textVersion và invalidate trong cùng content transaction; A→B→A vẫn là version mới. Chỉ poll/ảnh/tag/topic/files đổi không invalidate text summary. Không hash-only fencing.

AI không tự gọi Post service để đọc latest version. Workflow giữ snapshot, compute ngoài transaction, sau đó transaction ngắn khóa Post qua owner trước khi gọi AI cache apply. `SummaryService.lookup`, `generate`, `store`, `invalidate`, `evictExpired` là bổ sung cần implement; existing `summarize` ARCH chỉ dùng khi caller không giữ write transaction và đi qua workflow bảo vệ version. Chọn dùng split protocol trong PostSummaryWorkflow, không gọi convenience summarize rồi lưu lần nữa.

`PostSummary` constructor thực `(content,createdAt,postRef)`, unique post_id; source chưa có textVersion. Đề xuất thêm sourceTextVersion bền vào summary row; update managed row bằng mutator mới khi row đã tồn tại. Không tạo PostSummary thứ hai trong khi inverse Post.summary còn gắn row khác, vì constructor helper hiện sẽ throw. Lock Post ổn định trước summary row giải quyết first-insert race, không coi SELECT cache miss FOR UPDATE là khóa. Local single-flight(postId,textVersion) chỉ tối ưu phí; correctness dùng owner version/row constraint. Không giữ JDBC lock22s, không tạo backfill summary hoặc log decision summary.

Lookup phải chặn expired row ngay cả cleanup job chưa chạy. Cleanup delete expired summaries là bỏ cache, không xóa AiDecisionLog. Đề xuất cleanup job theo scheduler workflow riêng cho cache, cadence kỹ thuật phải ghi rõ, không hứa nguồn quy định. Việc đổi quyền/cờ khi chờ, stale output, concurrent miss còn GAP002/003; fail-safe discard/refetch là proposal cần review, không tự áp công khai kết quả cũ.

## Tích hợp với các tài liệu đã có

| Caller đã thiết kế | Contract cần dùng khi gen |
|---|---|
| Post embedding-job `embedAttempt(payload,attempt)` | Giữ one-attempt method, persisted reserve/cycle ở Post; AiCallExecutor.attempt không có retry ngầm |
| Post scan/rescan tasks | Cùng one-attempt protocol, tối đa2 cho logical scan/version; một result đi Content và Administration |
| Post summarize-post | Dùng lookup/generate/store + apply transaction dưới Post version fence; không gọi provider trong transaction |
| Topic suggest-and-confirm-topic | Topic giữ20 từ/10 requests/60s, catalog validation, max3 và feedback; AI chỉ provider/log |
| Administration AI findings/appeal | Findings không quyết state trong AI; log read chỉ qua appeal access đã xác minh; role snapshot do owner |
| Statistics chất lượng gợi ý | Không thêm flow đánh giá bằng LLM, dùng feedback Topic theo PLAN/ADR |

Không sửa các tài liệu caller cũ trong lượt này; khi có chỗ mô tả khác, dùng bảng alignment và quyết định nguồn trên đây để review tích hợp. Không nâng source GAP thành closed chỉ vì đã chọn thuật toán kỹ thuật.

## Trade-off và acceptance nền

Gọi trực tiếp service trong modular monolith ít hạ tầng, dễ giữ ownership; đổi lại phải thống nhất transaction boundaries và persisted attempts giữa caller/AI. Đưa mọi retry vào AI thuận tiện cho sync nhưng nhân ngân sách khi caller job cũng retry; split attempt/execute có thêm API nhưng giữ một retry owner. Outbox/saga có thể tách process nhưng thêm schema/compensation, không áp khác ADR.

Database summary cache dùng chung và invalidate cùng transaction, nhưng thêm query/write; memory-only đơn giản hơn song khó đồng bộ restart/nhiều instance. Single-flight giảm duplicate calls nhưng không thay version fence. Ghi log sau provider bằng transaction ngắn tránh giữ lock qua network; lỗi persistence phải observable và retry lưu receipt, không gọi lại provider mù để “khôi phục log”.

Chưa chạy provider, application hoặc PostgreSQL. Các IMP trong từng flow là acceptance cần triển khai; kiểm tĩnh diagram/source không chứng minh runtime đúng. Credentials không nằm trong tài liệu. Các GAP được tập hợp tại REVIEW và giữ user review pending.

### Chốt adapter Summary và retry job để tích hợp

Public SummaryView theo Post có field summary (map từ entity.content) và textVersion (map từ cache.sourceTextVersion), không phải content. Cache schema giữ tên sourceTextVersion/source_text_version như Post design; không tạo hai version columns cùng ý nghĩa. Dưới300 từ trả422 ở Post boundary. Chuẩn hóa chữ/số từ phụ thuộc DR-POST-TEXT-NORMALIZATION, chưa tự đóng ở AI.

Normal job retry phải diễn ra trong cùng orchestration ngoài transaction: reserve attempt1→callOnce→nếu lỗi đợi2s→reserve attempt2→callOnce. nextAttemptAt bền dùng để recovery không chạy sớm, không biến retry2s thành chờ cron1/10 phút. Cron là initial/backfill scheduling; crash recovery trễ là tình huống kỹ thuật cần test riêng, không quảng cáo bình thường retry sau60s là đúng FR.
