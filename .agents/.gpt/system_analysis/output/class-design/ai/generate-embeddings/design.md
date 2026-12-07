# Tạo vector cho bài và truy vấn tìm kiếm — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner AI / Thành viên 2. Một `design.md` cuối cùng và SVG, không tạo chương báo cáo. Chờ người dùng review; chưa gen/chạy application.

## 1. Phạm vi, hành trình và nguồn

Hai input variants dùng cùng provider: Post published text cần vector bền và authenticated search query cần vector tạm. Post owner giữ version/needs marker/backfill; Discovery giữ quyền và full-text fallback. AI không sở hữu Post embedding hoặc tạo job backfill mới.

FR-M13 v 1.3 Đã chốt; US-M13 Chờ duyệt; SC giữ trạng thái nguồn và GAP mở. ARCH v 0.11/ADR-001/003/PLAN-002 quy định module code. SC dưới đây là **supplementary/integration trace**, không chuyển primary ownership từ Post/Discovery/Topic/Administration sang AI. Các signatures bổ sung là proposed implementation contracts, không khẳng định skeleton đã có services.

Đọc [CONTRACTS.md](../CONTRACTS.md) cùng flow này để gen đúng payload, retry owner, transaction và sự khác nhau với caller cũ.

## 2. Phân tích input/output và logical owner

| Control / trigger | in/out/sub | Kiểu dữ liệu, operation và owner |
|---|---|---|
| post title/body | in | PostEmbeddingPayload{postId, textVersion, title, plainBody} từ Post claim owner. |
| query text | in | String normalized query từ Discovery sau session/rate validation; Guest không được gọi embedQuery. |
| vector / status | out | EmbeddingResult có 1536 finite floats hoặc AI_OFF/FAILED/invalid; không vector 0 fallback. |
| persist / backfill | sub | Post owner apply vector nếu current; off/failure giữ needs marker. Query chỉ trong request, không persistent row/log. |

Client của flow nội bộ N/A; điểm vào là service/workflow ở mục 4, không tạo page/HTTP/Scheduler giả. Boundary người dùng thuộc caller, không AI tự kiểm quyền bằng repository tầng cao.

## 3. Client và boundary caller

N/A — không có feature UI của AI. Tham số từ trusted caller sau authorization và validation của owner; AI không nhận actor/role trực tiếp từ FE.


## 4. Class server — layers, signatures, entity

Interfaces/impl trong package AI tương ứng; các lớp `CallerBoundary` chỉ mô tả phía gọi, không trở thành dependency của AI. Owner service gọi repository/entity của chính mình; workflow gọi các owner ports. Không generic execute endpoint hoặc trả receipt trước xử lý.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class EmbeddingWorkflow {
        +process(claim EmbeddingClaim) EmbeddingReceipt
        +finish(claim EmbeddingClaim, result EmbeddingResult) EmbeddingReceipt
      }
      class PostEmbeddingService {
        +reserveAttempt(claim EmbeddingClaim) AttemptContext
        +applyCurrent(claim EmbeddingClaim, result EmbeddingResult) EmbeddingReceipt
      }
      class DiscoverySearchService {
        +search(query String) SearchPage
        +fullText(query String) SearchPage
      }
    }
    namespace Service {
      class AiService {
        +embed(text String, subject AiSubject, context CallContext) EmbeddingResult
        +embedAttempt(text String, context AttemptContext) EmbeddingResult
        +embedQuery(query String, context CallContext) EmbeddingResult
      }
      class AiServiceImpl {
        +embed(text String, subject AiSubject, context CallContext) EmbeddingResult
        +embedAttempt(text String, context AttemptContext) EmbeddingResult
        +embedQuery(query String, context CallContext) EmbeddingResult
      }
      class AiCallExecutor {
        +execute(operation ProviderOperation, payload AiPayload, context CallContext) LogicalOutcome
        +attempt(operation ProviderOperation, payload AiPayload, context AttemptContext) AttemptOutcome
      }
      class EmbeddingMapper {
        +parse(raw String) floatArray
        +validate(vector floatArray) boolean
      }
      class AiDecisionLogService {
        +record(envelope AiLogEnvelope, subject SubjectReferences) LogReceipt
        +decisionsFor(subject AiSubject) List~AiDecisionView~
      }
    }
    namespace Values {
      class EmbeddingResult {
        +status EmbeddingOutcome
        +vector floatArray nullable
        +raw String nullable
        +callId UUID
      }
      class EmbeddingClaim {
        +postId Long
        +textVersion long
        +cycleId UUID
        +attemptCount int
        +claimToken String
      }
    }
    EmbeddingWorkflow --> AiService
    EmbeddingWorkflow --> PostEmbeddingService
    EmbeddingWorkflow --> AiDecisionLogService
    DiscoverySearchService --> AiService
    AiServiceImpl ..|> AiService
    AiServiceImpl --> AiCallExecutor
    AiServiceImpl --> EmbeddingMapper
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed contract, data access và reverse field mapping

`embed` INLINE và `embedAttempt` CALLER_MANAGED là variants của cùng provider operation POST_EMBEDDING; `embedQuery` INLINE dùng QUERY_EMBEDDING. ARCH Optional<float[]> wrapper được map từ typed result; nếu caller cần failure/raw/log receipt phải dùng detailed result thay vì mất thông tin. Đây là overload/adapter bổ sung, không thay Optional.empty thành vector 0.

Embedding model/dimensions theo ARCH: text-embedding-3-small,1536. Request input Post chỉ title/plain body, không Topic/Tag/images/files/poll. Query chỉ chữ, không Post subject và không log query vào ai_decision_logs. Vector validation trước apply: đúng 1536, mọi phần tử finite; không pad/truncate và không gọi search semantic bằng vector lỗi.

AI không truy vấn Post hoặc lưu vector. Post.applyCurrent chịu textVersion/claim/state/flags checks và một vector/post. Candidate scan/task/backfill schemas thuộc Post design, không tạo AiEmbeddingTaskRepository. Full-text fallback và relevance/permission filtering do Discovery; không AI trả các bài chưa được authorize.

Post completed logical call ghi AiCallType.POST_EMBEDDING, scoreBand=null, comment=null, raw thật, postRef đúng. Query/Guest path không có AiDecisionLog. Bài đổi trạng thái trong backfill và vector cũ trong khi thiếu current còn GAP002/005; chọn fail-safe không dùng vector sai version là technical proposal đã có ở Post, không biến thành rule BA đã duyệt.

## 6. Thực thi, transaction, failure và trade-off

Post workflow reserve attempt bền và compute ngoài transaction; finish transaction khóa Post/task, kiểm textVersion/token và log qua AI owner. Successful current result thay vector cũ, needs=false; stale/off/failure không clear marker. Lỗi log bắt buộc không silent-complete task; giữ computed receipt để retry finish thay gọi lại provider.

Post backfill cycle mới theo cadence đã mô tả trong Post, không reset budget immediate của cùng call; AI không quét bù moderation/summary. Initial job 1 min/retry 10 min theo ARCH là lịch caller, source GAP005 vẫn giữ.

Query execute 5 s+2 s+5 s inline rồi semantic hoặc full-text riêng request; lỗi của A không làm B mất semantic. User đã hết rate ở Discovery không được đến AI dù provider còn sức chứa.

Gộp hai payload trong provider tiết kiệm adapter/policy; phải giữ log/persistence khác nhau bằng operation discriminator. Cache query/vector chung đơn giản hơn để tái sử dụng nhưng lưu dữ liệu không có nguồn và có nguy cơ nhầm subject, nên không áp.

Không giữ write transaction/DB lock qua provider hoặc delay. Những lời gọi network và persistence là các bước khác nhau; commit/rollback chỉ áp dụng database. AI không tự công bố nội dung, cảnh cáo/ban hoặc cộng điểm. Chuẩn HTTP ngoài boundary là numeric ApiResponse theo caller, không ProblemDetail.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant EmbeddingWorkflow as EmbeddingWorkflow
    participant PostEmbeddingService as PostEmbeddingService
    participant AiService as AiService
    participant AiCallExecutor as AiCallExecutor
    participant EmbeddingMapper as EmbeddingMapper
    participant AiDecisionLogService as AiDecisionLogService
    EmbeddingWorkflow->>PostEmbeddingService: reserveAttempt(claim)
    PostEmbeddingService-->>EmbeddingWorkflow: AttemptContext
    EmbeddingWorkflow->>AiService: embedAttempt(text,context)
    AiService->>AiCallExecutor: attempt(POST_EMBEDDING,text,context)
    AiCallExecutor-->>AiService: AttemptOutcome
    alt provider success
    AiService->>EmbeddingMapper: parse(raw)
    EmbeddingMapper-->>AiService: floatArray
    AiService->>EmbeddingMapper: validate(vector)
    EmbeddingMapper-->>AiService: valid or invalid
    end
    AiService-->>EmbeddingWorkflow: EmbeddingResult
    EmbeddingWorkflow->>AiDecisionLogService: record(envelope,subject)
    AiDecisionLogService-->>EmbeddingWorkflow: LogReceipt
    EmbeddingWorkflow->>PostEmbeddingService: applyCurrent(claim,result)
    PostEmbeddingService-->>EmbeddingWorkflow: EmbeddingReceipt
```

[![Sequence — post-embedding-sequence](diagrams/post-embedding-sequence.svg)](diagrams/post-embedding-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Post owner giữ task/version và reserve lượt trước call; title/body lấy current snapshot của claim, không DB read từ AI.

2. Reserve commit trước network; ordinal không reset vì worker restart.

3. Workflow gọi one-attempt method phù hợp task, không gọi embed wrapper tự retry 2 lần.

4. Executor kiểm master/Search và timeout 5 s; chưa có call thì không tạo failed-call log giả.

5. Raw/error/timeout thuộc logical cycle hiện hành.

6. Đọc vector từ provider reply và giữ raw riêng cho log, không mutate raw để vừa schema.

7. Trả mảng đã parse, không attach vào Post.

8. Kiểm đủ 1536 finite components; invalid không được apply hoặc semantic query.

9. Kết quả invalid được báo typed để review GAP001 về retry/logstatus.

10. Caller xử lý delay/reserve retry 2 nếu còn budget; chỉ khi logical call đã kết thúc mới finish/log.

11. Sau logical outcome cuối có outbound, finish transaction ghi đúng một POST_EMBEDDING log; envelope giữ callId/raw/subject.

12. Log persisted trong transaction caller, chưa là commit acknowledgement toàn workflow.

13. Trong cùng finish transaction, owner kiểm version/state/token/flags trước thay vector; failure/stale giữ marker, không clear vì log đã ghi.

14. Chỉ workflow caller trả receipt cuối sau transaction proxy commit, không báo vector current trước commit.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
autonumber
participant DiscoverySearchService as DiscoverySearchService
participant AiService as AiService
participant AiCallExecutor as AiCallExecutor
participant EmbeddingMapper as EmbeddingMapper
    DiscoverySearchService->>AiService: embedQuery(query,context)
    AiService->>AiCallExecutor: execute(QUERY_EMBEDDING,query,context)
    AiCallExecutor-->>AiService: LogicalOutcome
    alt valid provider result
    AiService->>EmbeddingMapper: parse(raw)
    EmbeddingMapper-->>AiService: floatArray
    AiService->>EmbeddingMapper: validate(vector)
    EmbeddingMapper-->>AiService: valid or invalid
    end
    AiService-->>DiscoverySearchService: EmbeddingResult
    opt guest or AI off or failed or invalid result
    DiscoverySearchService->>DiscoverySearchService: fullText(query)
    end
```

[![Sequence — query-embedding-sequence](diagrams/query-embedding-sequence.svg)](diagrams/query-embedding-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Authenticated search đã kiểm query/rate; Guest đi full-text trực tiếp và không đến bước này.

2. INLINE executor sở hữu tối đa 2 attempts 5 s với delay 2 s; Discovery không retry thêm.

3. Outcome giữ status riêng cho request này, không thay cờ toàn hệ thống.

4. Parse query vector vào memory; không tạo AiSubject/PostRef hoặc DB row.

5. Vector query chỉ sống trong request.

6. Validate 1536 finite giống Post variant, không dùng zero vector khi malformed.

7. Caller chỉ semantic khi valid; dữ liệu sai còn GAP001 và được chặn apply.

8. AI không log query. Discovery semantic bằng vector valid, nếu off/failed đi fullText và vẫn kiểm quyền ứng viên.

9. Nhánh off/failure hoặc Guest dùng fallback M06, không tự tắt Search switch vì một request lỗi.

<!-- sequence-steps:authored:end -->

## 8. Truy vết SC / alternate / terminal

Các main/E dưới đây mô tả hành trình toàn iShare. AI chỉ đảm nhiệm đoạn input→provider→typed result/log/cache; những đoạn publish, chọn Topic, search ranking, quyền đọc hoặc sanction do caller như mục 1/5/6. Không coi mỗi nhánh là một journey mới.

### SC-M13-004

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An nhập “phương trình” và gửi tìm bài, chọn sắp xếp Liên quan. | D-SEARCH, account U-A, lượt thứ 1 trong 60 giây. | M2 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| M2 | SYSTEM | Hệ thống kiểm giới hạn và truy vấn M06, mở UC004/008. Kiểm AI tổng/Search Bật, gửi chữ truy vấn tới AI thật, chờ tối đa 5 giây. | q=phương trình, attempt 1, output cần vector V-Q. | M3 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| M3 | ACT-006 | Dịch vụ AI trả embedding của truy vấn trong 5 giây. | V-Q, cos(V-Q, V-A)=0,8, cos(V-Q, V-B)=0,4. | M4 | FR-M13-04.01, BR-M13-08 |
| M4 | SYSTEM | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. | q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. | END:SUCCESS | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | AI tổng Tắt trước khi gửi embedding | E1.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.02, FR-M13-01.03, BR-M13-06, FR-M13-08.05 |
| E2 | system | M2 | Search Tắt trước khi gửi embedding | E2.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.02, FR-M13-01.03, BR-M13-06, FR-M13-08.05 |
| E3 | system | M3 | Lỗi lần đầu, retry thành công | E3.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |
| E4 | system | M3 | Hai lần thử đều báo lỗi | E4.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |
| E5 | system | M1 | Hai lần thử đều hết thời gian chờ | E5.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.05 |
| E6 | system | M3 | Lần đầu lỗi, lần sau hết thời gian chờ | E6.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-08.05 |
| E7 | system | M1 | Lần đầu hết giờ, retry trả lỗi | E7.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |
| E8 | system | M1 | Lần đầu hết giờ, retry trả vector hợp lệ | E8.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |
| E9 | system | M2 | An đã gửi 20 lượt tìm trong 60 giây gần nhất | E9.1 | FR-M06-02.20, FR-M06-02.21, BR-M06-21 |
| E10 | system | M2 | Truy vấn trống và bộ lọc trống | E10.1 | FR-M06-02.31 |
| E11 | system | M1 | ACT-001 — Guest gửi cùng truy vấn trong hạn mức IP. Actor khởi tạo ACT-001, kết thúc END:SUCCESS. | E11.1 | FR-M13-04.04, BR-M06-21, FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20 |
| E12 | system | M1 | ACT-007 — Hòa ADMIN tìm bài theo quyền người đăng nhập. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E12.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |
| E13 | system | M1 | ACT-008 — Minh MODERATOR tìm bài theo quyền người đăng nhập. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E13.1 | FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E1

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm M06 cho yêu cầu hợp lệ và nhận trạng thái AI tổng Tắt. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình, embedding query=0 lời gọi. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.02, FR-M13-01.03, BR-M13-06, FR-M13-08.05 |

#### SC-M13-004/E2

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm M06 cho yêu cầu hợp lệ và nhận trạng thái Search Tắt. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình, embedding query=0 lời gọi. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.02, FR-M13-01.03, BR-M13-06, FR-M13-08.05 |

#### SC-M13-004/E3

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E3.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu. — t=0,5 giây. — E3.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E3.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng q đúng một lần, chờ tối đa 5 giây. — attempt 2 gửi t=2,5 giây. — E3.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E3.3 | ACT-006 | Dịch vụ AI trả V-Q ở lần thử hai. — cos với V-A=0,8 và V-B=0,4. — E3.4 — FR-M13-04.01 |
| E3.4 | SYSTEM | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E4

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E4.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu. — t=0,5 giây. — E4.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng q một lần. — attempt 2 gửi t=2,5 giây. — E4.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.3 | ACT-006 | Dịch vụ AI báo lỗi lần hai. — attempts=2. — E4.4 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E4.4 | SYSTEM | Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E5

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E5.1 | ACT-002 | An nhập “phương trình” và gửi tìm bài, chọn sắp xếp Liên quan. — D-SEARCH, account U-A, lượt thứ 1 trong 60 giây. — E5.2 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| E5.2 | SYSTEM | Hệ thống kiểm truy vấn/hạn mức M06, gửi q khi tổng/Search Bật. Chờ 5 giây, đợi 2 giây rồi gửi lại q một lần, chờ thêm 5 giây. Kết luận thất bại, Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — Timeline 0→5→7→12 giây. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.05 |

#### SC-M13-004/E6

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E6.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu tại giây 0,5. — attempt 1 lỗi. — E6.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E6.2 | SYSTEM | Hệ thống đợi 2 giây, gửi lại q một lần, chờ 5 giây chưa có phản hồi. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — Kết luận t=7,5 giây. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-08.05 |

#### SC-M13-004/E7

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E7.1 | ACT-002 | An nhập “phương trình” và gửi tìm bài, chọn sắp xếp Liên quan. — D-SEARCH, account U-A, lượt thứ 1 trong 60 giây. — E7.2 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| E7.2 | SYSTEM | Hệ thống kiểm M06 và tổng/Search, gửi q, chờ 5 giây chưa có phản hồi, đợi 2 giây rồi gửi lại q. — attempt 2 gửi t=7 giây. — E7.3 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E7.3 | ACT-006 | Dịch vụ AI báo lỗi lần hai. — t=7,5 giây. — E7.4 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E7.4 | SYSTEM | Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E8

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E8.1 | ACT-002 | An nhập “phương trình” và gửi tìm bài, chọn sắp xếp Liên quan. — D-SEARCH, account U-A, lượt thứ 1 trong 60 giây. — E8.2 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| E8.2 | SYSTEM | Hệ thống kiểm M06 và tổng/Search, gửi q, chờ 5 giây, đợi 2 giây rồi gửi lại q. — attempt 2 gửi t=7 giây. — E8.3 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E8.3 | ACT-006 | Dịch vụ AI trả V-Q ở giây 10. — Cosine với V-A=0,8, V-B=0,4. — E8.4 — FR-M13-04.01 |
| E8.4 | SYSTEM | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E9

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E9.1 | SYSTEM | Hệ thống từ chối lượt tìm thứ 21 theo M06 và báo giới hạn tần suất. — Lượt 21 bị chặn trước UC004, hạn mức theo tài khoản, cửa sổ trượt 60 giây. — END:REJECTED — FR-M06-02.20, FR-M06-02.21, BR-M06-21 |

#### SC-M13-004/E10

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E10.1 | SYSTEM | Hệ thống xử lý điều kiện tìm M06 và từ chối chạy tìm với bộ dữ liệu này. — q trống, filter trống, embedding=0 lời gọi. — END:REJECTED — FR-M06-02.31 |

#### SC-M13-004/E11

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E11.1 | ACT-001 | Guest gửi tìm bài “phương trình” với sort Liên quan. — Guest, IP dưới 10 lượt/60 giây, D-SEARCH. — E11.2 — FR-M13-04.04, BR-M06-21 |
| E11.2 | SYSTEM | Hệ thống kiểm hạn mức Guest M06 và thực hiện full-text. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. embedding query=0 lời gọi. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |

#### SC-M13-004/E12

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E12.1 | ACT-007 | Hòa ADMIN gửi tìm bài “phương trình”. — Đã đăng nhập, trong hạn mức 20 lượt tìm/60 giây, D-SEARCH. — E12.2 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| E12.2 | SYSTEM | Hệ thống kiểm giới hạn và truy vấn M06, mở UC004/008. Kiểm AI tổng/Search Bật, gửi chữ truy vấn tới AI thật, chờ tối đa 5 giây. — q=phương trình, attempt 1, output cần vector V-Q. — E12.3 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E12.3 | ACT-006 | Dịch vụ AI trả embedding của truy vấn trong 5 giây. — V-Q, cos(V-Q, V-A)=0,8, cos(V-Q, V-B)=0,4. — E12.4 — FR-M13-04.01, BR-M13-08 |
| E12.4 | SYSTEM | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### SC-M13-004/E13

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E13.1 | ACT-008 | Minh MODERATOR gửi tìm bài “phương trình”. — Đã đăng nhập, trong hạn mức 20 lượt tìm/60 giây, D-SEARCH. — E13.2 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21 |
| E13.2 | SYSTEM | Hệ thống kiểm giới hạn và truy vấn M06, mở UC004/008. Kiểm AI tổng/Search Bật, gửi chữ truy vấn tới AI thật, chờ tối đa 5 giây. — q=phương trình, attempt 1, output cần vector V-Q. — E13.3 — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E13.3 | ACT-006 | Dịch vụ AI trả embedding của truy vấn trong 5 giây. — V-Q, cos(V-Q, V-A)=0,8, cos(V-Q, V-B)=0,4. — E13.4 — FR-M13-04.01, BR-M13-08 |
| E13.4 | SYSTEM | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. — q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. — END:SUCCESS — FR-M13-04.01, FR-M13-04.02, FR-M13-04.03, FR-M13-04.04, FR-M06-02.01, FR-M06-02.03, FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.12, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.20, FR-M06-02.21, FR-M06-02.22, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-02.31, BR-M06-05, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-18, BR-M06-20, BR-M06-21, FR-M13-03.07, FR-M13-08.05, BR-M13-21 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E1.1 | SUCCESS | Hệ thống kiểm M06 cho yêu cầu hợp lệ và nhận trạng thái AI tổng Tắt. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình, embedding query=0 lời gọi. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. |
| E2.1 | SUCCESS | Hệ thống kiểm M06 cho yêu cầu hợp lệ và nhận trạng thái Search Tắt. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình, embedding query=0 lời gọi. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. |
| E3.4 | SUCCESS | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E4.4 | SUCCESS | Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E5.2 | SUCCESS | Hệ thống kiểm truy vấn/hạn mức M06, gửi q khi tổng/Search Bật. Chờ 5 giây, đợi 2 giây rồi gửi lại q một lần, chờ thêm 5 giây. Kết luận thất bại, Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: Timeline 0→5→7→12 giây. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. |
| E6.2 | SUCCESS | Hệ thống đợi 2 giây, gửi lại q một lần, chờ 5 giây chưa có phản hồi. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: Kết luận t=7,5 giây. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. |
| E7.4 | SUCCESS | Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E8.4 | SUCCESS | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E9.1 | REJECTED | Hệ thống từ chối lượt tìm thứ 21 theo M06 và báo giới hạn tần suất. Dữ liệu kết quả theo bước: Lượt 21 bị chặn trước UC004, hạn mức theo tài khoản, cửa sổ trượt 60 giây. |
| E10.1 | REJECTED | Hệ thống xử lý điều kiện tìm M06 và từ chối chạy tìm với bộ dữ liệu này. Dữ liệu kết quả theo bước: q trống, filter trống, embedding=0 lời gọi. |
| E11.2 | SUCCESS | Hệ thống kiểm hạn mức Guest M06 và thực hiện full-text. Hệ thống thực hiện full-text qua M06 trên tiêu đề/nội dung chữ, bỏ dấu tiếng Việt để so các từ của chính truy vấn. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: P-QB đứng trước P-QA. Mỗi bài khớp hai từ truy vấn nên relevance=1, normalizedInteraction=0, final=0,80. Đồng final/relevance thì bài mới hơn P-QB đứng trước. P-QC Private bị loại vì người tìm ngoài nhóm. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. embedding query=0 lời gọi. |
| E12.4 | SUCCESS | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |
| E13.4 | SUCCESS | Hệ thống nhận vector truy vấn từ UC004, cung cấp cho M06 so với vector bài đã có. M06 kiểm quyền hiển thị hiện tại, lấy ứng viên theo relevance, tính điểm, sắp xếp và trả danh sách bài với tiêu đề/đoạn trích theo nguồn. Hai kết quả của bộ này nằm trọn trong trang 15 bài. Dữ liệu kết quả theo bước: q=phương trình. P-QA relevance=0,90, final=0,72 đứng trước P-QB relevance=0,70, final=0,56. Hai bài có tương tác=0 nên normalizedInteraction=0. Cả hai là bài công khai được phép xem, tác giả ACTIVE/LIGHT. P-QC thuộc Private mà người tìm ngoài nhóm bị loại trước trả kết quả. Hai đoạn trích là toàn bộ body ngắn dưới 150 ký tự tại D-SEARCH. Lời gọi embedding truy vấn thuộc loại ngoài nhật ký quyết định AI. |

## 9. AUT và FR liên quan

| ID | Yêu cầu/rule nguồn |
|---|---|
| FR-M13-03.01 | Khi một bài viết chuyển sang Đã đăng (qua bước quét, được Mod duyệt, đăng thẳng khi AI tắt, là bài của Admin, hoặc qua cổng duyệt của nhóm ở M11), hệ thống phải tạo embedding cho bài qua FR-M13-01 (BR-M13-18). |
| FR-M13-03.02 | Khi tiêu đề hoặc nội dung chữ của một bài Đã đăng thay đổi, hệ thống phải tạo lại embedding của bài (BR-M13-18). |
| FR-M13-03.03 | Hệ thống phải giữ đúng một embedding cho mỗi bài viết; embedding tạo lại thay embedding cũ (BR-M13-17). |
| FR-M13-03.04 | Khi chỉ Tag, Topic, ảnh hoặc tài liệu đính kèm của bài thay đổi, hệ thống phải không tạo lại embedding (BR-M13-18). |
| FR-M13-03.05 | Hệ thống phải không tạo embedding cho bài chưa Đã đăng: bài nháp, bài đang chờ, bài bị từ chối (BR-M13-18). |
| FR-M13-03.06 | Hệ thống phải không tạo embedding cho bình luận (BR-M13-17). |
| FR-M13-03.07 | Hệ thống phải cung cấp embedding của bài cho M06 để tìm bài theo ngữ nghĩa. |
| FR-M13-03.08 | Nếu công tắc AI tổng hoặc công tắc Search đang tắt khi một bài cần tạo embedding, hệ thống phải không gọi AI và đưa bài vào hàng chờ tạo bù embedding (BR-M13-26). |
| FR-M13-03.09 | Nếu tạo embedding cho một bài thất bại sau hai lần thử, hệ thống phải đưa bài vào hàng chờ tạo bù embedding (BR-M13-26). |
| FR-M13-03.10 | Ở nơi công tắc AI tổng và công tắc Search đều bật, hệ thống phải tạo embedding theo nội dung hiện tại cho các bài trong hàng chờ tạo bù khi AI trả lời được, rồi đưa bài ra khỏi hàng chờ (BR-M13-26). |
| FR-M13-04.01 | Ở nơi công tắc AI tổng và công tắc Search đều bật, khi M06 nhận một truy vấn tìm bài viết của người dùng đã đăng nhập, hệ thống phải tạo embedding cho truy vấn qua FR-M13-01 và trả cho M06. |
| FR-M13-04.02 | Trong khi công tắc AI tổng hoặc công tắc Search tắt, hệ thống phải không tạo embedding cho truy vấn, để M06 tìm full-text (BR-M13-06). |
| FR-M13-04.03 | Nếu tạo embedding cho truy vấn thất bại sau hai lần thử, hệ thống phải báo thất bại cho M06 để M06 tìm full-text cho riêng truy vấn đó (BR-M13-10). |
| FR-M13-04.04 | Nếu truy vấn đến từ Guest, hệ thống phải không tạo embedding cho truy vấn. |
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

- IMP-01: Post current success→một vector 1536/needsfalse/một log; edit Tag/ảnh không tạo embedding mới.
- IMP-02: Off/error giữ needs và bài published; retry finish do DB lỗi không outbound lần 3.
- IMP-03: Query Guest 0 provider/0 decision log; authenticated failure fallbackfull-text riêng request, không lưu query.
- IMP-04: Stale version không ghi đè vector mới; NaN/sai 1535 hoặc 1537 không pad/truncate.
- IMP-05: Published ban đầu qua group/appeal vẫn là Post marker, không thêm job trong AI.
- IMP-BOUNDARY: spy owner ports/DAO xác nhận AI không query foreign repository, không giữ transaction qua outbound và không sửa cờ khi lỗi provider.
- IMP-CONCURRENCY: fake Clock/provider và transaction failure để kiểm cancellation, stale version, duplicate finish/log; không dùng sleep thực trong unit test. Integration PostgreSQL phải kiểm FK/unique/locking, không suy từ diagram.

## 11. Quyết định mở

| GAP-SC-M13-001 | NOTE-M13-01 / FR-M13-01.04, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, BR-M13-08, BR-M13-12 | Đầu ra AI thiếu điểm, sai kiểu/range, vector/Topic/tóm tắt sai hợp đồng hoặc transport thành công nhưng raw chưa dùng được. | SC001–006 và AUT001/002/003. Chưa có hợp đồng phân loại lỗi, retry và logstatus của dữ liệu bất thường. | yes | open | - |

| GAP-SC-M13-002 | NOTE-M13-02 / FR-M13-03.02, FR-M13-03.03, FR-M13-06.02, BR-M13-26, BR-M13-27 | Sửa bài trong lúc tạo embedding/tóm tắt, hai cache miss đồng thời, cách dùng vector cũ khi bản hiện tại còn thiếu. | AUT001/002/004, SC004/006. Cần quyết định công bố kết quả theo nội dung và xử lý tranh chấp. | yes | open | - |

| GAP-SC-M13-003 | NOTE-M13-03 / FR-M13-01.05, FR-M13-01.09, FR-M13-07.07, BR-M13-27 | Cờ đổi giữa hai attempts/giữa kiểm và trả cache, phản hồi muộn, quyền đọc đổi lúc đang chờ. | SC001–006 và AUT001/002. Cần hợp đồng giao nhau về cờ, quyền và phản hồi. | yes | open | - |

| GAP-SC-M13-005 | NOTE-M13-05 / FR-M13-03.05, FR-M13-03.10, BR-M13-26 | Cadence/ưu tiên tạo bù, mục chờ có bài đổi trạng thái, cờ hoặc AI đổi trong khi bù. | UC003/AUT002. Cần chính sách hàng chờ và thời điểm hoàn thành. | yes | open | - |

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
