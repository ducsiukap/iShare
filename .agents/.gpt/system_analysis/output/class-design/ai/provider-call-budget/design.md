# Gọi provider AI với cờ hiệu lực, timeout và ngân sách retry — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner AI / Thành viên 2. Một `design.md` cuối cùng và SVG, không tạo chương báo cáo. Chờ người dùng review; chưa gen/chạy application.

## 1. Phạm vi, hành trình và nguồn

Trusted caller cần một kết quả AI. Bắt đầu từ payload đã được owner kiểm, chọn một retry owner, kiểm cờ và gọi provider thật; kết thúc SUCCESS/AI_OFF/FAILED hoặc typed invalid output để caller xử lý. Đây là foundation dùng chung, không một journey UI mới.

FR-M13 v 1.3 Đã chốt; US-M13 Chờ duyệt; SC giữ trạng thái nguồn và GAP mở. ARCH v 0.11/ADR-001/003/PLAN-002 quy định module code. SC dưới đây là **supplementary/integration trace**, không chuyển primary ownership từ Post/Discovery/Topic/Administration sang AI. Các signatures bổ sung là proposed implementation contracts, không khẳng định skeleton đã có services.

Đọc [CONTRACTS.md](../CONTRACTS.md) cùng flow này để gen đúng payload, retry owner, transaction và sự khác nhau với caller cũ.

## 2. Phân tích input/output và logical owner

| Control / trigger | in/out/sub | Kiểu dữ liệu, operation và owner |
|---|---|---|
| operation / payload | in | ProviderOperation và AiPayload typed union; không cho caller đưa URL provider tùy ý. |
| retry admission | in/sub | CallContext INLINE cho request đồng bộ; AttemptContext CALLER cho job đã reserve ngân sách bền. |
| effective switch | in | Common FeatureSwitchService ánh xạ operation; Summary chỉ master. |
| typed outcome | out | LogicalOutcome/AttemptOutcome có status, attemptsUsed, raw khi có; không đổi cờ hoặc làm nghiệp vụ caller. |

Client của flow nội bộ N/A; điểm vào là service/workflow ở mục 4, không tạo page/HTTP/Scheduler giả. Boundary người dùng thuộc caller, không AI tự kiểm quyền bằng repository tầng cao.

## 3. Client và boundary caller

N/A — không có feature UI của AI. Tham số từ trusted caller sau authorization và validation của owner; AI không nhận actor/role trực tiếp từ FE.


## 4. Class server — layers, signatures, entity

Interfaces/impl trong package AI tương ứng; các lớp `CallerBoundary` chỉ mô tả phía gọi, không trở thành dependency của AI. Owner service gọi repository/entity của chính mình; workflow gọi các owner ports. Không generic execute endpoint hoặc trả receipt trước xử lý.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class TrustedAiCaller {
        +invoke(operation ProviderOperation, payload AiPayload) LogicalOutcome
      }
    }
    namespace Service {
      class AiCallExecutor {
        +execute(operation ProviderOperation, payload AiPayload, context CallContext) LogicalOutcome
        +attempt(operation ProviderOperation, payload AiPayload, context AttemptContext) AttemptOutcome
      }
      class AiCallExecutorImpl {
        +execute(operation ProviderOperation, payload AiPayload, context CallContext) LogicalOutcome
        +attempt(operation ProviderOperation, payload AiPayload, context AttemptContext) AttemptOutcome
      }
      class AiRetryPolicy {
        +timeoutFor(operation ProviderOperation) Duration
        +canRetry(attempt int, outcome AttemptOutcome) boolean
        +delayAfterFailure() Duration
      }
    }
    namespace Infrastructure {
      class OpenAiClient {
        +callOnce(operation ProviderOperation, payload AiPayload, timeout Duration) ProviderReply
      }
      class FeatureSwitchService {
        +isOn(name ConfigSwitchName) boolean
        +isAiOn(feature ConfigSwitchName) boolean
      }
      class DelayClock {
        +waitDelay(duration Duration) void
        +now() Instant
      }
    }
    namespace Values {
      class CallContext {
        +logicalCallId UUID
        +retryOwner RetryOwner
        +operation ProviderOperation
        +inputVersion Long nullable
      }
      class AttemptContext {
        +logicalCallId UUID
        +attemptOrdinal int
        +reserved boolean
        +remaining int
      }
      class LogicalOutcome {
        +status LogicalStatus
        +value AiValue nullable
        +raw String nullable
        +attemptsUsed int
      }
      class ProviderReply {
        +raw String
        +receivedAt Instant
      }
    }
    TrustedAiCaller --> AiCallExecutor
    AiCallExecutorImpl ..|> AiCallExecutor
    AiCallExecutorImpl --> AiRetryPolicy
    AiCallExecutorImpl --> FeatureSwitchService
    AiCallExecutorImpl --> OpenAiClient
    AiCallExecutorImpl --> DelayClock
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed contract, data access và reverse field mapping

`execute(operation,payload,CallContext{retryOwner:INLINE})` chạy tối đa 2 attempts. `attempt(operation,payload,AttemptContext{retryOwner:CALLER,ordinal:1\|2,reserved:true})` chạy đúng 1 lần. Sai retryOwner/ordinal là lỗi lập trình nội bộ trước outbound, không thêm public HTTP input. Không chấp nhận caller sửa ordinal để vượt persisted budget của Post; job chỉ nhận context từ task claim owner.

`OpenAiClient.callOnce` chuyển typed payload sang SDK request, model được chọn theo OpenAiProperties/ARCH. Endpoint/key là deployment configuration, không lấy từ request. Thiết kế không hardcode SDK fluent methods chưa có trong skeleton; adapter phải được implement và kiểm bằng contract test SDK thực, retries tắt. Moderation/embedding 5 s, Topic/summary 10 s; transport cancellation không được tự coi response muộn là success.

`LogicalOutcome` do executor dựng sau attempt cuối; không persist row trong flow này. SUCCESS raw chuyển cho parser của capability; AI_OFF có attemptsUsed=0 nếu bị chặn trước call; FAILED giữ lỗi nội bộ đã redacted. Provider business protocol không được serialize secret/raw prompt vào ApiError. Provider exception khác DB persistence failure: không retry outbound do save log thất bại.

Đường cờ đổi giữa attempts và protocol-invalid còn GAP001/003. Technical proposal là kiểm lại cờ trước mỗi outbound, không tăng budget nếu bỏ retry và trả outcome nêu rõ đã có attempt; stakeholder cần chốt cách kết hợp outcome với log khi bị ngắt. Không coi AI_OFF sau attempt 1 như chưa hề có call.

## 6. Thực thi, transaction, failure và trade-off

1. Caller chốt INLINE hoặc CALLER; không mở transaction dài. INLINE executor kiểm master/scope và lấy timeout theo operation.
2. Gọi callOnce ngoài lock. Timeout/error lần đầu → delay đúng 2 s từ lúc thất bại; chỉ retry khi còn lượt, không chạy đồng thời. Lần cuối lỗi trả FAILED cho đúng request, không tắt AI hay chặn request khác.
3. CALLER dùng cùng policy nhưng tự reserve từng attempt bền và nextAttemptAt; executor.attempt không delay/retry ngầm. Với crash unknown, chủ task quyết định finish/recover trong budget, không reset attemptCount.
4. Parsing, log và apply thuộc flow capability/caller. Tài liệu này không log một row cho mỗi callOnce.

Phương án một SDK retry mặc định cộng service/job retry dễ vượt 2, bị loại. Một retry owner INLINE đơn giản cho sync; job-managed budget thêm persisted state nhưng tránh retry chồng và restart reset. Không thêm global limiter/circuit breaker vì FR01.07/.08.

Không giữ write transaction/DB lock qua provider hoặc delay. Những lời gọi network và persistence là các bước khác nhau; commit/rollback chỉ áp dụng database. AI không tự công bố nội dung, cảnh cáo/ban hoặc cộng điểm. Chuẩn HTTP ngoài boundary là numeric ApiResponse theo caller, không ProblemDetail.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
autonumber
participant TrustedAiCaller as TrustedAiCaller
participant AiCallExecutor as AiCallExecutor
participant AiRetryPolicy as AiRetryPolicy
participant FeatureSwitchService as FeatureSwitchService
participant OpenAiClient as OpenAiClient
participant DelayClock as DelayClock
    TrustedAiCaller->>AiCallExecutor: execute(operation,payload,context)
    AiCallExecutor->>FeatureSwitchService: isOn(AI_ENABLED)
    FeatureSwitchService-->>AiCallExecutor: masterEnabled
    opt master enabled and operation has dedicated scope
    AiCallExecutor->>FeatureSwitchService: isAiOn(mappedFeature)
    FeatureSwitchService-->>AiCallExecutor: scopeEnabled
    end
    alt disabled before outbound
    AiCallExecutor-->>TrustedAiCaller: AI_OFF attemptsUsed0
    else enabled
    AiCallExecutor->>AiRetryPolicy: timeoutFor(operation)
    AiRetryPolicy-->>AiCallExecutor: Duration
    AiCallExecutor->>OpenAiClient: callOnce(operation,payload,timeout)
    OpenAiClient-->>AiCallExecutor: reply or provider error
    alt first attempt failed
    AiCallExecutor->>AiRetryPolicy: canRetry(1,outcome)
    AiRetryPolicy-->>AiCallExecutor: permitted retry
    AiCallExecutor->>DelayClock: waitDelay(twoSeconds)
    AiCallExecutor->>OpenAiClient: callOnce(operation,payload,timeout)
    OpenAiClient-->>AiCallExecutor: final reply or failure
    end
    AiCallExecutor-->>TrustedAiCaller: LogicalOutcome
    end
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Caller gửi một logical call INLINE có callId và payload đã kiểm, không giữ write transaction.

2. Executor đọc master trước; mọi capability kể cả Summary đều chịu công tắc này.

3. Common trả master hiện tại, không lấy trạng thái từ lỗi provider.

4. Với Moderation/Search/Topic, đọc effective master AND scope; Summary bỏ qua nhánh này vì chỉ chịu master.

5. Effective flag hiện tại quyết định có outbound. Không tự bật/tắt cờ khi provider lỗi.

6. Không outbound, không retry và không tạo log quyết định giả.

7. Lấy timeout 5 s hoặc 10 s theo operation; cùng timeout áp cho mỗi lần thử.

8. Policy trả Duration; không lấy timeout do client tùy chỉnh.

9. Adapter gửi attempt 1 duy nhất với SDK retries tắt và deadline toàn request.

10. Trả raw/reply hoặc phân loại error/timeout; không tự phát attempt 2 trong adapter.

11. Kiểm ngân sách một retry còn lại; protocol-invalid chưa tự coi retryable khi GAP001 chưa chốt.

12. Đường đã rõ provider error/timeout được retry một lần; nhánh thiếu contract giữ typed failure riêng.

13. Đợi 2 giây kể từ error/timeout; không giữ DB transaction và không song song hai attempts.

14. Attempt 2 chỉ chạy sau delay và gate recheck theo proposal GAP003; đây là lượt cuối.

15. Response attempt 1 muộn bị fencing/cancellation, không được thay kết quả attempt 2 hoặc tạo hai outcomes.

16. Caller nhận một final outcome sau execution; không có receipt success trước outbound. Caller quyết fallback và flow log theo operation.

<!-- sequence-steps:authored:end -->

## 8. Truy vết SC / alternate / terminal

Các main/E dưới đây mô tả hành trình toàn iShare. AI chỉ đảm nhiệm đoạn input→provider→typed result/log/cache; những đoạn publish, chọn Topic, search ranking, quyền đọc hoặc sanction do caller như mục 1/5/6. Không coi mỗi nhánh là một journey mới.

## 9. AUT và FR liên quan

| ID | Yêu cầu/rule nguồn |
|---|---|
| FR-M13-01.01 | Ở nơi công tắc AI tổng bật, khi một module yêu cầu kết quả AI, hệ thống phải gửi yêu cầu tới dịch vụ AI của bên thứ ba (BR-M13-03, BR-M13-05). |
| FR-M13-01.02 | Trong khi công tắc AI tổng tắt, hệ thống phải không gửi lời gọi AI nào và báo cho module gọi rằng AI đang tắt (BR-M13-06). |
| FR-M13-01.03 | Trong khi công tắc AI tổng bật và công tắc riêng của loại yêu cầu tắt (Moderation với chấm điểm kiểm duyệt; Search với embedding bài và embedding truy vấn; Topic suggestion với gợi ý Topic), hệ thống phải không gửi lời gọi đó và báo cho module gọi rằng AI đang tắt (BR-M13-06). |
| FR-M13-01.04 | Hệ thống phải tính một lần thử là lỗi khi dịch vụ AI báo lỗi hoặc chưa có kết quả sau thời gian chờ: 5 giây với chấm điểm kiểm duyệt và embedding, 10 giây với gợi ý Topic và tóm tắt (BR-M13-08). |
| FR-M13-01.05 | Nếu lần thử đầu lỗi, hệ thống phải đợi 2 giây rồi thử lại đúng một lần, không gửi hai lần thử cùng lúc (BR-M13-09). |
| FR-M13-01.06 | Nếu cả hai lần thử đều lỗi, hệ thống phải báo lời gọi thất bại cho module gọi để module đó xử lý theo cách đã định (BR-M13-10). |
| FR-M13-01.07 | Khi một lời gọi thất bại, hệ thống phải giữ nguyên các công tắc AI và tiếp tục xử lý các lời gọi AI khác như bình thường (BR-M13-07). |
| FR-M13-01.08 | Hệ thống phải không áp giới hạn tần suất riêng cho lời gọi AI, ngoài giới hạn tìm kiếm của M06 và giới hạn gợi ý Topic của M05 (BR-M13-19). |
| FR-M13-01.09 | Khi Admin đổi một công tắc AI (M10), hệ thống phải áp dụng trạng thái mới cho các lời gọi AI sau đó mà không cần triển khai lại. |
| FR-M13-01.10 | Hệ thống phải cung cấp qua lớp AI năm năng lực: chấm điểm kiểm duyệt (FR-M13-02), embedding cho tìm kiếm ngữ nghĩa (FR-M13-03, FR-M13-04), gợi ý Topic (FR-M13-05), tóm tắt bài viết (FR-M13-06, FR-M13-07) và đánh giá chất lượng gợi ý Topic (FR-M13-10) (BR-M13-04). |
| FR-M13-01.11 | Hệ thống phải không tự xây, train hay fine-tune mô hình AI riêng, và không có chatbot, RAG phức tạp, multi-agent (BR-M13-03). |
| FR-M13-01.12 | Hệ thống phải không để AI ban tài khoản, tự cộng hoặc trừ điểm, tự trao badge, hay tự viết bài, bình luận (BR-M13-02). |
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

- IMP-01: Fake clock:5 s+2 s+5 s=12 s outbound budget;10+2+10=22 s. First error 0.5 s → retry lúc 2.5 s, không lúc 2 s từ đầu call.
- IMP-02: SDK spy xác nhận tối đa 2 requests với INLINE, đúng 1 với CALLER; job không gọi INLINE trong vòng retry.
- IMP-03: AI_OFF trước call →0 requests; lỗi request A không đổi switches và request B vẫn chạy.
- IMP-04: Late attempt 1 không được ghi đè attempt 2; cancellation/invalid protocol được phân loại rõ, không điểm 0 hoặc success giả.
- IMP-BOUNDARY: spy owner ports/DAO xác nhận AI không query foreign repository, không giữ transaction qua outbound và không sửa cờ khi lỗi provider.
- IMP-CONCURRENCY: fake Clock/provider và transaction failure để kiểm cancellation, stale version, duplicate finish/log; không dùng sleep thực trong unit test. Integration PostgreSQL phải kiểm FK/unique/locking, không suy từ diagram.

## 11. Quyết định mở

| GAP-SC-M13-001 | NOTE-M13-01 / FR-M13-01.04, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, BR-M13-08, BR-M13-12 | Đầu ra AI thiếu điểm, sai kiểu/range, vector/Topic/tóm tắt sai hợp đồng hoặc transport thành công nhưng raw chưa dùng được. | SC001–006 và AUT001/002/003. Chưa có hợp đồng phân loại lỗi, retry và logstatus của dữ liệu bất thường. | yes | open | - |

| GAP-SC-M13-003 | NOTE-M13-03 / FR-M13-01.05, FR-M13-01.09, FR-M13-07.07, BR-M13-27 | Cờ đổi giữa hai attempts/giữa kiểm và trả cache, phản hồi muộn, quyền đọc đổi lúc đang chờ. | SC001–006 và AUT001/002. Cần hợp đồng giao nhau về cờ, quyền và phản hồi. | yes | open | - |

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
