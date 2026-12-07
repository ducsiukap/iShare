# Gọi AI lấy gợi ý Topic — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner AI / Thành viên 2. Một `design.md` cuối cùng và SVG, không tạo chương báo cáo. Chờ người dùng review; chưa gen/chạy application.

## 1. Phạm vi, hành trình và nguồn

Topic caller đã kiểm quyền, số từ và rate, chuyển title/body/catalog để AI lấy gợi ý. Hành trình AI kết thúc ở provider result + immutable raw log; Topic đối chiếu danh mục, chọn sẵn và lưu feedback khi submit/save. Không AI tự gán Topic hoặc Tag.

FR-M13 v 1.3 Đã chốt; US-M13 Chờ duyệt; SC giữ trạng thái nguồn và GAP mở. ARCH v 0.11/ADR-001/003/PLAN-002 quy định module code. SC dưới đây là **supplementary/integration trace**, không chuyển primary ownership từ Post/Discovery/Topic/Administration sang AI. Các signatures bổ sung là proposed implementation contracts, không khẳng định skeleton đã có services.

Đọc [CONTRACTS.md](../CONTRACTS.md) cùng flow này để gen đúng payload, retry owner, transaction và sự khác nhau với caller cũ.

## 2. Phân tích input/output và logical owner

| Control / trigger | in/out/sub | Kiểu dữ liệu, operation và owner |
|---|---|---|
| draft text / catalog | in | title String, plainBody String, catalog List<String>, AiSubject bền hoặc identity cần review. |
| suggest trigger | sub | Topic own-author only, ≥20 từ,10 requests/60 s; cả Admin/Mod chỉnh bài người khác không có quyền suggest. |
| raw list / log | out | TopicSuggestionResult rawNames và rawOutput; log raw trước catalog filter. |
| selection / feedback | out/sub | Do Topic owner giữ tập≤3 và suggestion latest/version; không AI persist selection/feedback. |

Client của flow nội bộ N/A; điểm vào là service/workflow ở mục 4, không tạo page/HTTP/Scheduler giả. Boundary người dùng thuộc caller, không AI tự kiểm quyền bằng repository tầng cao.

## 3. Client và boundary caller

N/A — không có feature UI của AI. Tham số từ trusted caller sau authorization và validation của owner; AI không nhận actor/role trực tiếp từ FE.


## 4. Class server — layers, signatures, entity

Interfaces/impl trong package AI tương ứng; các lớp `CallerBoundary` chỉ mô tả phía gọi, không trở thành dependency của AI. Owner service gọi repository/entity của chính mình; workflow gọi các owner ports. Không generic execute endpoint hoặc trả receipt trước xử lý.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class TopicSuggestionService {
        +request(actorId Long, input TopicSuggestionInput) TopicSuggestionView
        +filterCatalog(names List~String~, catalog TopicCatalog) TopicSuggestionView
      }
    }
    namespace Service {
      class AiService {
        +suggestTopics(title String, content String, catalog List~String~, subject AiSubject) TopicSuggestionResult
      }
      class AiServiceImpl {
        +suggestTopics(title String, content String, catalog List~String~, subject AiSubject) TopicSuggestionResult
      }
      class AiCallExecutor {
        +execute(operation ProviderOperation, payload AiPayload, context CallContext) LogicalOutcome
        +attempt(operation ProviderOperation, payload AiPayload, context AttemptContext) AttemptOutcome
      }
      class TopicResponseMapper {
        +parseNames(raw String) List~String~
      }
      class AiDecisionLogService {
        +record(envelope AiLogEnvelope, subject SubjectReferences) LogReceipt
        +decisionsFor(subject AiSubject) List~AiDecisionView~
      }
    }
    namespace Values {
      class TopicSuggestionResult {
        +status SuggestionOutcome
        +rawNames List~String~
        +rawOutput String nullable
        +callId UUID
      }
      class AiLogEnvelope {
        +callId UUID
        +callType AiCallType
        +success boolean
        +raw String nullable
        +scoreBand ScoreBand nullable
      }
    }
    TopicSuggestionService --> AiService
    TopicSuggestionService --> AiDecisionLogService
    AiServiceImpl ..|> AiService
    AiServiceImpl --> AiCallExecutor
    AiServiceImpl --> TopicResponseMapper
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed contract, data access và reverse field mapping

Signature ARCH `suggestTopics(title,content,catalog,subject)` giữ được adapter tiện ích; context logicalCallId phải được cấp nội bộ một lần cho request để finish/log dedup, không tạo mới mỗi attempt. Prompt được hướng theo catalog và tối đa 3, nhưng authoritative catalog validation thuộc Topic như SC-M13-005 M4 và FR05.02. Không AI query TopicRepository hoặc dùng stale catalog để gán ID.

Kết quả danh sách đúng kiểu nhưng toàn tên lạ: provider transport success, logsuccess raw vẫn nguyên; Topic sau lọc không còn tên thì recommendation failed/empty không chặn soạn. Phân biệt outcome provider và outcome filtered recommendation, không sửa isSuccess của log bằng số Topic được người dùng giữ. Prompt injection trong bài là untrusted content, không thành system instruction/tool call.

Subject draft chưa Post ID bền còn GAP006. Thiết kế path đã rõ dùng Post draftRef được owner cấp trước call; không invent logpostId=null đủ nguồn. Schema log callId đề xuất ở record flow. Khi đủ subject, caller/wrapper chỉ chọn một điểm record; không Topic và AI mỗi bên log một row.

AiDecisionLogService nhận envelope TOPIC_SUGGESTION, band=null, rawNames đầy đủ trước lọc. Topic suggestion/feedback rows do Topic ghi, đánh giá thống kê thuộc Statistics; không thêm LLM chấm đúng/sai.

## 6. Thực thi, transaction, failure và trade-off

Request callback/inline execute có tối đa 22 s outbound, không giữ Topic/Post row lock. Gọi provider một logical call, parse danh sách sau response; log sau lần cuối, gồm failure nếu cả hai attempts lỗi. Caller cập nhật selection chỉ khi vẫn đúng editor generation/text version/catalog; lỗi nonblocking giữ selection/draft cũ.

Nguồn ARCH §5.9 mô tả lọc tên tại AI; SC/FR hiện hành giao M05. Thiết kế chọn Topic owner và giữ raw log, tránh AI phụ thuộc tầng 3. Đây là alignment cần dùng khi gen, không sửa ARCH trong lượt tài liệu.

Filter ngay AI đơn giản cho caller nhưng mất raw semantics và trói catalog lifecycle; filter ở Topic thêm bước map nhưng giữ owner và phiên bản danh mục. Không giới hạn frequency thêm ở executor, caller chịu M05 rate.

Không giữ write transaction/DB lock qua provider hoặc delay. Những lời gọi network và persistence là các bước khác nhau; commit/rollback chỉ áp dụng database. AI không tự công bố nội dung, cảnh cáo/ban hoặc cộng điểm. Chuẩn HTTP ngoài boundary là numeric ApiResponse theo caller, không ProblemDetail.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant TopicSuggestionService as TopicSuggestionService
    participant AiService as AiService
    participant AiCallExecutor as AiCallExecutor
    participant TopicResponseMapper as TopicResponseMapper
    participant AiDecisionLogService as AiDecisionLogService
    TopicSuggestionService->>AiService: suggestTopics(title,content,catalog,subject)
    AiService->>AiCallExecutor: execute(TOPIC_SUGGESTION,payload,context)
    AiCallExecutor-->>AiService: LogicalOutcome
    alt successful reply
    AiService->>TopicResponseMapper: parseNames(raw)
    TopicResponseMapper-->>AiService: List of raw names
    end
    AiService-->>TopicSuggestionService: TopicSuggestionResult
    TopicSuggestionService->>AiDecisionLogService: record(envelope,subject)
    AiDecisionLogService-->>TopicSuggestionService: LogReceipt
    TopicSuggestionService->>TopicSuggestionService: filterCatalog(rawNames,currentCatalog)
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Topic đã kiểm own-author,20 từ và rate; chỉ chữ/catalog đi vào prompt, không poll/files/tags.

2. INLINE executor kiểm master/Topic scope và timeout 10 s, tối đa 2 attempts sau delay 2 s.

3. Một final provider outcome; lỗi giữ cờ và không chặn tự chọn Topic.

4. Parse raw list names, chưa lọc catalog, không gán Topic IDs hoặc thay selection.

5. Giữ tên ngoài catalog trong raw evidence; output sai kiểu sang GAP001 path.

6. Caller nhận rawNames/raw và callId, chưa là final Topic selection.

7. Workflow/Topic orchestration chọn đúng một điểm record logical result trước authoritative filter; không gọi method record từ cả wrapper và caller lần nữa.

8. Log ghi đúng subject bền và raw cả tên lạ; caller phải quan sát lỗi persistence, không silently ignore.

9. M05 đối chiếu catalog hiện tại, loại tên lạ, giới hạn≤3 và chọn sẵn theo contract Topic. Feedback chưa được ghi khi mới gợi ý.

<!-- sequence-steps:authored:end -->

## 8. Truy vết SC / alternate / terminal

Các main/E dưới đây mô tả hành trình toàn iShare. AI chỉ đảm nhiệm đoạn input→provider→typed result/log/cache; những đoạn publish, chọn Topic, search ranking, quyền đọc hoặc sanction do caller như mục 1/5/6. Không coi mỗi nhánh là một journey mới.

### SC-M13-005

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An bấm Gợi ý Topic cho P-TOPIC. | P-TOPIC, tiêu đề/nội dung D-POST, lượt 1/60 giây. | M2 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| M2 | SYSTEM | Hệ thống kiểm quyền tác giả, ngưỡng 20 từ và hạn mức M05. UC005 mở UC008, kiểm tổng/Topic Bật, chỉ gửi tiêu đề và nội dung chữ tới AI thật, chờ tối đa 10 giây. | Payload chữ của P-TOPIC, files/images/poll nằm ngoài payload gợi ý. | M3 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| M3 | ACT-006 | Dịch vụ AI trả danh sách Topic gợi ý trong thời gian chờ. | {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Kết quả ở giây 3. | M4 | FR-M13-05.01, FR-M13-05.02 |
| M4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. | P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. | M5 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| M5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. | Chọn từ danh mục, hai Topic phân biệt. Bỏ Tin học, giữ Toán học, thêm Lịch sử. | M6 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| M6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. | selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. | END:SUCCESS | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | AI tổng Tắt | E1.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.02, FR-M13-01.03, BR-M13-06, BR-M13-23 |
| E2 | system | M2 | Topic suggestion Tắt | E2.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.02, FR-M13-01.03, BR-M13-06, BR-M13-23 |
| E3 | system | M3 | Lần đầu lỗi, retry trả gợi ý hợp lệ | E3.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-05.02, FR-M13-05.01, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E4 | system | M3 | Hai lần thử đều báo lỗi | E4.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E5 | system | M1 | Hai lần thử đều hết 10 giây | E5.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E6 | system | M3 | Lần đầu lỗi, lần hai hết 10 giây | E6.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E7 | system | M1 | Lần đầu hết 10 giây, retry báo lỗi | E7.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E8 | system | M1 | Lần đầu hết 10 giây, retry thành công | E8.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E9 | system | M3 | Danh sách AI đúng kiểu nhưng mọi Topic đều ngoài danh mục | E9.1 | FR-M13-05.02, FR-M13-05.01, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E10 | user-choice | M5 | An giữ nguyên hai Topic được chọn sẵn | E10.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E11 | user-choice | M5 | An sửa nội dung sau khi nhận gợi ý rồi chọn thủ công | E11.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12 | user-choice | M5 | An chọn Topic thứ tư rồi hoàn tất tập hai Topic hợp lệ | E12.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E13 | system | M2 | Bản soạn có tiêu đề cộng nội dung chữ chỉ 19 từ | E13.1 | FR-M05-02.05 |
| E14 | system | M2 | Đã có 10 yêu cầu gợi ý trong 60 giây gần nhất | E14.1 | FR-M05-02.15 |
| E15 | user-choice | M5 | An sửa chữ, yêu cầu gợi ý lại rồi chọn tập cuối mới | E15.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E16 | system | M1 | ACT-001 — Guest yêu cầu gợi ý Topic. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E16.1 | FR-M05-02.18 |
| E17 | system | M1 | ACT-007 — Hòa ADMIN gợi ý Topic trên bài của chính mình. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E17.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E18 | system | M1 | ACT-008 — Minh MODERATOR gợi ý Topic trên bài của chính mình. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E18.1 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22, BR-M13-23 |
| E19 | system | M1 | ACT-007 — Hòa ADMIN đang đổi Topic bài của tác giả khác. Actor khởi tạo ACT-007, kết thúc END:REJECTED. | E19.1 | FR-M05-02.21 |
| E20 | system | M1 | ACT-008 — Minh MODERATOR đang đổi Topic bài của tác giả khác. Actor khởi tạo ACT-008, kết thúc END:REJECTED. | E20.1 | FR-M05-02.21 |

#### SC-M13-005/E1

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm quyền/dữ liệu M05, nhận AI tổng Tắt, cung cấp danh mục để An tự chọn Topic. — P-TOPIC, outbound gợi ý=0 lời gọi, danh mục D-TOPIC. — E1.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.02, FR-M13-01.03, BR-M13-06 |
| E1.2 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E1.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E1.3 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E2

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm quyền/dữ liệu M05, nhận Topic suggestion Tắt, cung cấp danh mục để An tự chọn Topic. — P-TOPIC, outbound gợi ý=0 lời gọi, danh mục D-TOPIC. — E2.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.02, FR-M13-01.03, BR-M13-06 |
| E2.2 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E2.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E2.3 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E3

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E3.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu. — Lỗi t=0,5 giây. — E3.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E3.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng tiêu đề/nội dung một lần, chờ 10 giây. — attempt 2 gửi t=2,5 giây. — E3.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E3.3 | ACT-006 | Dịch vụ AI trả danh sách gợi ý ở lần hai. — {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. — E3.4 — FR-M13-05.02 |
| E3.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. — P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. — E3.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E3.5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Bỏ Tin học, giữ Toán học, thêm Lịch sử. — E3.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E3.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E4

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E4.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu. — t=0,5 giây. — E4.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại một lần. — attempt 2 gửi t=2,5 giây. — E4.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.3 | ACT-006 | Dịch vụ AI báo lỗi lần thứ hai. — attempts=2, chưa có danh sách dùng được. — E4.4 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thất bại gắn P-TOPIC, raw khi có. M05 hiển thị lỗi không chặn “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”, mở lựa chọn thủ công từ danh mục cho tác giả. — P-TOPIC, logTopic=1. Gợi ý hiển thị rỗng, tác giả tiếp tục chọn thủ công. — E4.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E4.5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E4.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E4.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E5

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E5.1 | ACT-002 | An bấm Gợi ý Topic cho P-TOPIC. — P-TOPIC, tiêu đề/nội dung D-POST, lượt 1/60 giây. — E5.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E5.2 | SYSTEM | Hệ thống kiểm tác giả/20 từ/hạn mức và tổng/Topic, gửi tiêu đề/chữ. Hết 10 giây, đợi 2 giây rồi gửi lại cùng payload. Hết 10 giây lần hai, kết luận thất bại. Hệ thống ghi một log gợi ý Topic thất bại gắn P-TOPIC, raw khi có. M05 hiển thị lỗi không chặn “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”, mở lựa chọn thủ công từ danh mục cho tác giả. — P-TOPIC, timeline 0→10→12→22 giây, một log thất bại, chọn thủ công mở. — E5.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E5.3 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E5.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E5.4 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E6

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E6.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu tại giây 0,5. — attempt 1. — E6.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E6.2 | SYSTEM | Hệ thống đợi 2 giây, gửi lại cùng payload một lần, hết 10 giây chưa có phản hồi. Hệ thống ghi một log gợi ý Topic thất bại gắn P-TOPIC, raw khi có. M05 hiển thị lỗi không chặn “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”, mở lựa chọn thủ công từ danh mục cho tác giả. — P-TOPIC, kết thúc t=12,5 giây, log thất bại=1. — E6.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E6.3 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E6.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E6.4 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E7

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E7.1 | ACT-002 | An bấm Gợi ý Topic cho P-TOPIC. — P-TOPIC, tiêu đề/nội dung D-POST, lượt 1/60 giây. — E7.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E7.2 | SYSTEM | Hệ thống kiểm tác giả/20 từ/hạn mức và tổng/Topic, gửi payload chữ. Hết 10 giây, đợi 2 giây rồi gửi lại cùng payload một lần. — attempt 2 gửi t=12 giây. — E7.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E7.3 | ACT-006 | Dịch vụ AI báo lỗi lần hai. — attempt 2 lỗi, attempts=2. — E7.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E7.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thất bại gắn P-TOPIC, raw khi có. M05 hiển thị lỗi không chặn “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”, mở lựa chọn thủ công từ danh mục cho tác giả. — P-TOPIC, logTopic=1. Gợi ý hiển thị rỗng, tác giả tiếp tục chọn thủ công. — E7.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E7.5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E7.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E7.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E8

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E8.1 | ACT-002 | An bấm Gợi ý Topic cho P-TOPIC. — P-TOPIC, tiêu đề/nội dung D-POST, lượt 1/60 giây. — E8.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E8.2 | SYSTEM | Hệ thống kiểm tác giả/20 từ/hạn mức và tổng/Topic, gửi payload chữ. Hết 10 giây, đợi 2 giây rồi gửi lại cùng payload một lần. — attempt 2 gửi t=12 giây. — E8.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E8.3 | ACT-006 | Dịch vụ AI trả danh sách hợp lệ. — {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. — E8.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E8.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. — P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. — E8.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E8.5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Bỏ Tin học, giữ Toán học, thêm Lịch sử. — E8.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E8.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E9

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E9.1 | ACT-006 | Dịch vụ AI trả {Sinh vật lạ, Thiên văn ngoài danh mục}. — Danh sách đúng hợp đồng, không phần tử nào thuộc D-TOPIC. — E9.2 — FR-M13-05.02 |
| E9.2 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 hiển thị lỗi không chặn “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”, mở lựa chọn thủ công từ danh mục cho tác giả. — P-TOPIC, logTopic=1. Gợi ý hiển thị rỗng, tác giả tiếp tục chọn thủ công. — E9.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E9.3 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. — Chọn từ danh mục, hai Topic phân biệt. Chọn thủ công. — E9.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E9.4 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E10

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E10.1 | ACT-002 | An giữ Toán học và Tin học làm lựa chọn của bản soạn. — selected={Toán học, Tin học}. — E10.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E10.2 | SYSTEM | Hệ thống hiển thị tập hai Topic hợp lệ đã được An giữ lại trên bản soạn. — selected={Toán học, Tin học}, phản hồi chờ sự kiện gửi/lưu sửa hợp lệ. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |

#### SC-M13-005/E11

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E11.1 | ACT-002 | An bổ sung nội dung chữ và chọn Toán học/Lịch sử. — Body đổi sau lượt gợi ý, selected={Toán học, Lịch sử}. — E11.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E11.2 | SYSTEM | Hệ thống đánh dấu gợi ý cũ hết hiệu lực, hiển thị cảnh báo nhẹ và khả năng gợi ý lại, áp dụng tập Topic An chọn. Nếu An gửi bài mà chưa gợi ý lại, M05 bỏ ghi phản hồi từ lượt cũ. — P-TOPIC, stale=true, selected={Toán học, Lịch sử}. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |

#### SC-M13-005/E12

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E12.1 | ACT-002 | An chọn thêm Vật lý ngoài hai Topic đang chọn. — Trước={Toán học, Tin học}, Vật lý là Topic thứ ba. — E12.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12.2 | SYSTEM | Hệ thống áp dụng và hiển thị tập ba Topic hợp lệ. — selected={Toán học, Tin học, Vật lý}. — E12.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12.3 | ACT-002 | An chọn thêm Hóa học. — Ba Topic đang chọn, Hóa học là Topic thứ tư. — E12.4 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12.4 | SYSTEM | Hệ thống từ chối Topic thứ tư Hóa học, trả tập đang có ba Topic. — selected={Toán học, Tin học, Vật lý}. — E12.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12.5 | ACT-002 | An bỏ Tin học, giữ Toán học/Vật lý làm lựa chọn cuối. — selected={Toán học, Vật lý}. — E12.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E12.6 | SYSTEM | Hệ thống áp dụng và hiển thị hai Topic hợp lệ trên bản soạn. — selected={Toán học, Vật lý}. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |

#### SC-M13-005/E13

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E13.1 | SYSTEM | Hệ thống từ chối gợi ý vì chưa đủ 20 từ và cho tác giả tiếp tục soạn. — wordCount=19, outbound=0 lời gọi. — END:REJECTED — FR-M05-02.05 |

#### SC-M13-005/E14

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E14.1 | SYSTEM | Hệ thống từ chối yêu cầu thứ 11 theo M05, tác giả còn lựa chọn thủ công. — 11/60 giây, outbound=0 lời gọi. — END:REJECTED — FR-M05-02.15 |

#### SC-M13-005/E15

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E15.1 | ACT-002 | An sửa nội dung chữ và bấm Gợi ý topic một lần nữa. — P-TOPIC, body bổ sung bước kiểm tra nghiệm, tổng từ vẫn ≥20, lượt 2 trong 60 giây. — E15.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E15.2 | SYSTEM | Hệ thống đánh dấu gợi ý trước lỗi thời, kiểm quyền/ngưỡng/hạn mức và tổng/Topic Bật, gửi title/body hiện tại theo UC005/008, chờ 10 giây. — P-TOPIC, payload mới, call gợi ý thứ hai. — E15.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E15.3 | ACT-006 | Dịch vụ AI trả {Toán học, Vật lý} cho nội dung mới. — Hai Topic đều trong danh mục, kết quả trong 10 giây. — E15.4 — FR-M13-05.02 |
| E15.4 | SYSTEM | Hệ thống ghi một log thành công cho call mới, M05 đối chiếu danh mục và hiển thị/chọn sẵn Toán học/Vật lý. Lượt gợi ý mới là lượt gần nhất còn hiệu lực. — logTopic tổng của hai call=2, suggestedLatest={Toán học, Vật lý}, stale=false. — E15.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E15.5 | ACT-002 | An giữ hai Topic mới cho bản soạn. — selected={Toán học, Vật lý}. — E15.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E15.6 | SYSTEM | Hệ thống áp dụng lựa chọn cuối hiện tại. Khi An gửi/lưu bản sửa mà gợi ý này vẫn còn hiệu lực, M05 ghi phản hồi cho lượt mới nhất với tập gợi ý/chọn cuối tương ứng. — selected={Toán học, Vật lý}, feedback của sự kiện gửi/lưu sau đó dùng lượt gợi ý thứ hai. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |

#### SC-M13-005/E16

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E16.1 | ACT-001 | Guest yêu cầu gợi ý Topic cho bản soạn. — Chưa đăng nhập. — E16.2 — FR-M05-02.18 |
| E16.2 | SYSTEM | Hệ thống từ chối quyền gợi ý của Guest. — outbound=0 lời gọi. — END:REJECTED — FR-M05-02.18 |

#### SC-M13-005/E17

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E17.1 | ACT-007 | Hòa ADMIN bấm Gợi ý Topic trên bản soạn của mình. — P-TOPIC thuộc người thao tác, đủ 20 từ, trong hạn mức. — E17.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E17.2 | SYSTEM | Hệ thống kiểm quyền tác giả, ngưỡng 20 từ và hạn mức M05. UC005 mở UC008, kiểm tổng/Topic Bật, chỉ gửi tiêu đề và nội dung chữ tới AI thật, chờ tối đa 10 giây. — Payload chữ của P-TOPIC, files/images/poll nằm ngoài payload gợi ý. — E17.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E17.3 | ACT-006 | Dịch vụ AI trả danh sách Topic gợi ý trong thời gian chờ. — {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Kết quả ở giây 3. — E17.4 — FR-M13-05.01, FR-M13-05.02 |
| E17.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. — P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. — E17.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E17.5 | ACT-007 | Hòa ADMIN chọn Toán học/Lịch sử. — Hai Topic hợp lệ. — E17.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E17.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E18

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E18.1 | ACT-008 | Minh MODERATOR bấm Gợi ý Topic trên bản soạn của mình. — P-TOPIC thuộc người thao tác, đủ 20 từ, trong hạn mức. — E18.2 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E18.2 | SYSTEM | Hệ thống kiểm quyền tác giả, ngưỡng 20 từ và hạn mức M05. UC005 mở UC008, kiểm tổng/Topic Bật, chỉ gửi tiêu đề và nội dung chữ tới AI thật, chờ tối đa 10 giây. — Payload chữ của P-TOPIC, files/images/poll nằm ngoài payload gợi ý. — E18.3 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E18.3 | ACT-006 | Dịch vụ AI trả danh sách Topic gợi ý trong thời gian chờ. — {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Kết quả ở giây 3. — E18.4 — FR-M13-05.01, FR-M13-05.02 |
| E18.4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. — P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. — E18.5 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| E18.5 | ACT-008 | Minh MODERATOR chọn Toán học/Lịch sử. — Hai Topic hợp lệ. — E18.6 — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| E18.6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. — selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. — END:SUCCESS — FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

#### SC-M13-005/E19

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E19.1 | ACT-007 | Hòa ADMIN yêu cầu gợi ý AI khi đổi Topic P-OTHER của An. — P-OTHER thuộc tác giả U-A, người thao tác khác tác giả. — E19.2 — FR-M05-02.21 |
| E19.2 | SYSTEM | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. — outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. — END:REJECTED — FR-M05-02.21 |

#### SC-M13-005/E20

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E20.1 | ACT-008 | Minh MODERATOR yêu cầu gợi ý AI khi đổi Topic P-OTHER của An. — P-OTHER thuộc tác giả U-A, người thao tác khác tác giả. — E20.2 — FR-M05-02.21 |
| E20.2 | SYSTEM | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. — outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. — END:REJECTED — FR-M05-02.21 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E1.3 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E2.3 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E3.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E4.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E5.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E6.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E7.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E8.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E9.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E10.2 | SUCCESS | Hệ thống hiển thị tập hai Topic hợp lệ đã được An giữ lại trên bản soạn. Dữ liệu kết quả theo bước: selected={Toán học, Tin học}, phản hồi chờ sự kiện gửi/lưu sửa hợp lệ. |
| E11.2 | SUCCESS | Hệ thống đánh dấu gợi ý cũ hết hiệu lực, hiển thị cảnh báo nhẹ và khả năng gợi ý lại, áp dụng tập Topic An chọn. Nếu An gửi bài mà chưa gợi ý lại, M05 bỏ ghi phản hồi từ lượt cũ. Dữ liệu kết quả theo bước: P-TOPIC, stale=true, selected={Toán học, Lịch sử}. |
| E12.6 | SUCCESS | Hệ thống áp dụng và hiển thị hai Topic hợp lệ trên bản soạn. Dữ liệu kết quả theo bước: selected={Toán học, Vật lý}. |
| E13.1 | REJECTED | Hệ thống từ chối gợi ý vì chưa đủ 20 từ và cho tác giả tiếp tục soạn. Dữ liệu kết quả theo bước: wordCount=19, outbound=0 lời gọi. |
| E14.1 | REJECTED | Hệ thống từ chối yêu cầu thứ 11 theo M05, tác giả còn lựa chọn thủ công. Dữ liệu kết quả theo bước: 11/60 giây, outbound=0 lời gọi. |
| E15.6 | SUCCESS | Hệ thống áp dụng lựa chọn cuối hiện tại. Khi An gửi/lưu bản sửa mà gợi ý này vẫn còn hiệu lực, M05 ghi phản hồi cho lượt mới nhất với tập gợi ý/chọn cuối tương ứng. Dữ liệu kết quả theo bước: selected={Toán học, Vật lý}, feedback của sự kiện gửi/lưu sau đó dùng lượt gợi ý thứ hai. |
| E16.2 | REJECTED | Hệ thống từ chối quyền gợi ý của Guest. Dữ liệu kết quả theo bước: outbound=0 lời gọi. |
| E17.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E18.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E19.2 | REJECTED | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. Dữ liệu kết quả theo bước: outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. |
| E20.2 | REJECTED | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. Dữ liệu kết quả theo bước: outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. |

## 9. AUT và FR liên quan

| ID | Yêu cầu/rule nguồn |
|---|---|
| FR-M13-05.01 | Ở nơi công tắc AI tổng và công tắc Topic suggestion đều bật, khi M05 chuyển một yêu cầu gợi ý Topic, hệ thống phải gửi tiêu đề và nội dung chữ của bài, không gồm tệp đính kèm, tới AI gợi ý Topic qua FR-M13-01. |
| FR-M13-05.02 | Khi AI trả kết quả, hệ thống phải chuyển các Topic AI trả về cho M05 để M05 đối chiếu với danh mục Topic và hiển thị cho tác giả. |
| FR-M13-05.03 | Nếu lời gọi gợi ý Topic thất bại sau hai lần thử, hệ thống phải báo thất bại cho M05 để M05 hiện lỗi không chặn và tác giả tự chọn Topic (BR-M13-10). |
| FR-M13-05.04 | Trong khi công tắc AI tổng hoặc công tắc Topic suggestion tắt, hệ thống phải không lấy gợi ý Topic (BR-M13-06). |
| FR-M13-05.05 | Hệ thống phải không lấy gợi ý Tag từ AI. |
| BR-M13-01 | Sự kiện |
| BR-M13-02 | Ràng buộc |
| BR-M13-03 | Ràng buộc |
| BR-M13-04 | Sự kiện |
| BR-M13-05 | Sự kiện |
| BR-M13-06 | Ràng buộc |
| BR-M13-07 | Sự kiện |
| BR-M13-08 | Ràng buộc |
| BR-M13-09 | Kích hoạt |
| BR-M13-10 | Suy diễn |
| BR-M13-11 | Sự kiện |
| BR-M13-12 | Tính toán |
| BR-M13-13 | Ràng buộc |
| BR-M13-14 | Ràng buộc |
| BR-M13-15 | Sự kiện |
| BR-M13-16 | Ràng buộc |
| BR-M13-17 | Ràng buộc |
| BR-M13-18 | Kích hoạt |
| BR-M13-19 | Ràng buộc |
| BR-M13-20 | Ràng buộc |
| BR-M13-21 | Sự kiện |
| BR-M13-22 | Ràng buộc |
| BR-M13-23 | Sự kiện |
| BR-M13-24 | Ràng buộc |
| BR-M13-25 | Ràng buộc |
| BR-M13-26 | Kích hoạt |
| BR-M13-27 | Ràng buộc |
| BR-M13-28 | Ràng buộc |
| BR-M13-29 | Tính toán |

## 10. Acceptance khi triển khai

Đây là ca IMP cần thực hiện sau gen code; chưa có runtime/provider/PostgreSQL test nào được báo là pass. Các SC đã trích là nguồn expected outcome, không kết quả chạy.

- IMP-01: Provider trả{Toán học, Tin học, Sinh vật lạ}: rawlog đủ 3, Topic chỉ chọn 2 hợp lệ.
- IMP-02: Tất cả tên lạ vẫn provider successlog; filtered recommendation empty/failed không chặn editor.
- IMP-03: 19 từ/rate 11/Guest/non-author không đến provider; Admin own-author vẫn chịu cùng rate.
- IMP-04: Hai provider errors→một failed log, draft/selection cũ giữ; không auto-post hoặc Tag suggestion.
- IMP-05: Draft chưa ID và malformed list không bị silently lognull/success; giữ GAP để review.
- IMP-BOUNDARY: spy owner ports/DAO xác nhận AI không query foreign repository, không giữ transaction qua outbound và không sửa cờ khi lỗi provider.
- IMP-CONCURRENCY: fake Clock/provider và transaction failure để kiểm cancellation, stale version, duplicate finish/log; không dùng sleep thực trong unit test. Integration PostgreSQL phải kiểm FK/unique/locking, không suy từ diagram.

## 11. Quyết định mở

| GAP-SC-M13-001 | NOTE-M13-01 / FR-M13-01.04, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, BR-M13-08, BR-M13-12 | Đầu ra AI thiếu điểm, sai kiểu/range, vector/Topic/tóm tắt sai hợp đồng hoặc transport thành công nhưng raw chưa dùng được. | SC001–006 và AUT001/002/003. Chưa có hợp đồng phân loại lỗi, retry và logstatus của dữ liệu bất thường. | yes | open | - |

| GAP-SC-M13-003 | NOTE-M13-03 / FR-M13-01.05, FR-M13-01.09, FR-M13-07.07, BR-M13-27 | Cờ đổi giữa hai attempts/giữa kiểm và trả cache, phản hồi muộn, quyền đọc đổi lúc đang chờ. | SC001–006 và AUT001/002. Cần hợp đồng giao nhau về cờ, quyền và phản hồi. | yes | open | - |

| GAP-SC-M13-006 | NOTE-M13-06 / FR-M13-08.01, FR-M13-08.03, FR-M13-08.09, FR-M13-09.04, FR-M05-02.01 | Liên kết log với bản soạn chưa có định danh bền và loại log khi cờ chặn trước outbound. | SC005/AUT003/RULE005. Cần hợp đồng định danh bản soạn và phạm vi bản ghi khi chưa có call thực tế. Quyền đọc log tiếp tục theo ngữ cảnh M09 đã có hợp đồng. | yes | open | - |

Các lựa chọn kỹ thuật chi tiết đã có để review, nhưng source GAP không tự chuyển closed. Chỉ gen nhánh đã có quy tắc hoặc proposal được chấp nhận; không bịa outcome nhánh còn thiếu.

## 12. Nguồn và SHA-256

| Nguồn | SHA-256 |
|---|---|
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md) | `c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1` |
| [.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md) | `56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6` |
| [source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java) | `48850cbed125b6c03d151ea311c45cd3d5a5377d42839ebef910ede621e5b7ca` |
| [source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java) | `9628112e05325a3c3a5140ecd025b125e62e2c46ea9fb34aff58f8754d7b60af` |
| [source/backend/src/main/java/vn/ishare/ai/enums/AiCallType.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/enums/AiCallType.java) | `782df38c3d0b056a1c43e9293c8cf7047c090bda4093cc7dea12df1d124d98b4` |
| [source/backend/src/main/java/vn/ishare/ai/enums/ScoreBand.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/enums/ScoreBand.java) | `ab8d3b4999f8d0fdac9124d072a66933f01d4a1040652c29b8894e9a08ab8dd2` |
| [source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java) | `0476ddfddcd2d61fc86e96bc3a7990abdbe00cc90d7fafdec63ad9a44e2c4528` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [.agents/.gpt/system_analysis/output/class-design/post/embedding-job/design.md](../../post/embedding-job/design.md) | `dd7cb986e4b0e1abbb48f009ae218b021bfbb31b342cc10e7e098d2867a9c295` |
| [.agents/.gpt/system_analysis/output/class-design/post/hide-unhide-post/design.md](../../post/hide-unhide-post/design.md) | `8b394996f540bed4cd66490a4cbf113737a9ae1aefea1e429c1b9b7f6e0cdeeb` |
| [.agents/.gpt/system_analysis/output/class-design/post/summarize-post/design.md](../../post/summarize-post/design.md) | `5b853433ce936b80f965c68d549c829643480c153c63e423c9101cd2d7d92a0e` |
| [.agents/.gpt/system_analysis/output/class-design/topic/suggest-and-confirm-topic/design.md](../../topic/suggest-and-confirm-topic/design.md) | `e24d4a4c9c2d6d7cd09fc39fefe53c8d002e2b406213cdc307e7fc8f1b028346` |
| [.agents/.gpt/system_analysis/output/class-design/administration/ingest-ai-findings/design.md](../../administration/ingest-ai-findings/design.md) | `a166f544eaa1c807a2fbcb81411c59fdf14a0ed89d5a4adab4dc3507c6ee43f1` |
| [.agents/.gpt/system_analysis/output/class-design/administration/resolve-ai-rejected-post-appeal/design.md](../../administration/resolve-ai-rejected-post-appeal/design.md) | `b7083dadd51bde916dce0f5e44631c15db971103ec2e560c23ca508459a0373e` |
| [.agents/.gpt/system_analysis/output/class-design/ai/CONTRACTS.md](../CONTRACTS.md) | `1b9e31dbc73c2768b058ccab1c9c002ed62eef58442522be92dd6ad222733f78` |
