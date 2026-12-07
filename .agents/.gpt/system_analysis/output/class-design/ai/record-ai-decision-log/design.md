# Ghi nhật ký AI theo loại lời gọi — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner AI / Thành viên 2. Một `design.md` cuối cùng và SVG, không tạo chương báo cáo. Chờ người dùng review; chưa gen/chạy application.

## 1. Phạm vi, hành trình và nguồn

Một logical call moderation, post embedding hoặc Topic suggestion đã kết thúc sau tối đa 2 attempts. Ghi đúng một immutable row với raw thực và subject liên quan; workflow chỉ đọc log trong appeal AI-rejected đã authorize. Không thêm trang log/toàn bộ AI history, không log summary/query embedding.

FR-M13 v 1.3 Đã chốt; US-M13 Chờ duyệt; SC giữ trạng thái nguồn và GAP mở. ARCH v 0.11/ADR-001/003/PLAN-002 quy định module code. SC dưới đây là **supplementary/integration trace**, không chuyển primary ownership từ Post/Discovery/Topic/Administration sang AI. Các signatures bổ sung là proposed implementation contracts, không khẳng định skeleton đã có services.

Đọc [CONTRACTS.md](../CONTRACTS.md) cùng flow này để gen đúng payload, retry owner, transaction và sự khác nhau với caller cũ.

## 2. Phân tích input/output và logical owner

| Control / trigger | in/out/sub | Kiểu dữ liệu, operation và owner |
|---|---|---|
| completed call | in | AiLogEnvelope{logicalCallId, type, success, raw?, band?, completedAt}; không record mỗi attempt. |
| subject refs | in | Post XOR Comment owner-issued; nullable association trong JPA không cho phép vi phạm FR subject. |
| record / read | sub | AI service record transaction ngắn, Adminappealworkflowauthorize rồi gọi decisionsFor(subject). |
| receipt / evidence | out | LogReceipt{id, callId}; AiDecisionView chỉ loại call, success, raw, band, createdAt đúng subject. |

Client của flow nội bộ N/A; điểm vào là service/workflow ở mục 4, không tạo page/HTTP/Scheduler giả. Boundary người dùng thuộc caller, không AI tự kiểm quyền bằng repository tầng cao.

## 3. Client và boundary caller

N/A — không có feature UI của AI. Tham số từ trusted caller sau authorization và validation của owner; AI không nhận actor/role trực tiếp từ FE.


## 4. Class server — layers, signatures, entity

Interfaces/impl trong package AI tương ứng; các lớp `CallerBoundary` chỉ mô tả phía gọi, không trở thành dependency của AI. Owner service gọi repository/entity của chính mình; workflow gọi các owner ports. Không generic execute endpoint hoặc trả receipt trước xử lý.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class AiFinishWorkflow {
        +finish(envelope AiLogEnvelope, subject SubjectReferences) LogReceipt
      }
      class AuthorizedAppealWorkflow {
        +loadAiEvidence(appealId Long) List~AiDecisionView~
      }
    }
    namespace Service {
      class AiDecisionLogService {
        +record(envelope AiLogEnvelope, subject SubjectReferences) LogReceipt
        +decisionsFor(subject AiSubject) List~AiDecisionView~
      }
      class AiDecisionLogServiceImpl {
        +record(envelope AiLogEnvelope, subject SubjectReferences) LogReceipt
        +decisionsFor(subject AiSubject) List~AiDecisionView~
      }
    }
    namespace Repository {
      class AiDecisionLogRepository {
        +findByLogicalCallId(callId UUID) Optional~AiDecisionLog~
        +save(log AiDecisionLog) AiDecisionLog
        +findForSubject(subject AiSubject) List~AiDecisionLog~
      }
    }
    namespace Entities {
      class AiDecisionLog {
        -id Long nullable
        -callType AiCallType
        -isSuccess boolean
        -rawOutput String nullable
        -createdAt Instant
        -scoreBand ScoreBand nullable
        -post Post nullable
        -comment Comment nullable
        -logicalCallId UUID proposed
        +AiDecisionLog(type AiCallType, success boolean, raw String, createdAt Instant, band ScoreBand, post Post, comment Comment)
      }
    }
    namespace Values {
      class AiLogEnvelope {
        +logicalCallId UUID
        +callType AiCallType
        +isSuccess boolean
        +rawOutput String nullable
        +createdAt Instant
        +scoreBand ScoreBand nullable
      }
      class SubjectReferences {
        +post PostReference nullable
        +comment CommentReference nullable
      }
      class AiDecisionView {
        +id Long
        +type AiCallType
        +success boolean
        +raw String nullable
        +band ScoreBand nullable
        +createdAt Instant
      }
      class LogReceipt {
        +id Long
        +logicalCallId UUID
      }
    }
    AiFinishWorkflow --> AiDecisionLogService
    AuthorizedAppealWorkflow --> AiDecisionLogService
    AiDecisionLogServiceImpl ..|> AiDecisionLogService
    AiDecisionLogServiceImpl --> AiDecisionLogRepository
    AiDecisionLogRepository --> AiDecisionLog
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed contract, data access và reverse field mapping

AiCallType thực chỉ có MODERATION_SCAN, POST_EMBEDDING, TOPIC_SUGGESTION. Không thêm SUMMARY hoặc QUERY_EMBEDDING vào enum log. `record` kiểm loại được phép, logical call đã kết thúc và subject đúng Post XOR Comment. Band chỉ áp cho moderation có điểm hợp lệ; failed call không nhận CLEAN giả. Raw nullable khi provider không trả output.

Constructor AiDecisionLog thực7 args: `(type,success,raw,createdAt,band,post,comment)`. logicalCallId chưa có trong source: đề xuất thêm field unique và factory/mutator để gán, không truyền như thể constructor hiện có8 args. Một logical call có outbound phải có một row cuối, không một row mỗi attempt.

Idempotence: tìm theo logicalCallId, nếu đã có thì so type/subject/outcome/raw digest và trả receipt khi khớp. Mismatch là integrity error; không overwrite log bất biến. Unique constraint chống hai inserts cùng key. Unique violation phải rollback rồi read bằng transaction mới nếu cần; không catch rồi tiếp tục transaction đã rollback-only. Caller finish/task lock giúp serialize nhưng không thay unique constraint.

`decisionsFor(subject)` chỉ là API nội bộ sau khi Administration xác minh appeal AI-rejected và quyền staff. Query toàn bộ log đúng Post, theo createdAt/id ổn định, gồm cả Topic success/failure, không chỉ latest scan. Tác giả DELETED không làm mất chứng cứ; identity/username do caller lấy qua owner. Không có HTTP browse log hoặc update/delete/TTL cleanup cho decision log.

Draft chưa định danh, malformed result và cờ đổi trong call còn GAP001/003/006. Không log subjectnull rồi coi đã đáp ứng FR08.03; không đổi actual outbound thành AI_OFF như chưa hề gọi để bỏ chứng cứ.

## 6. Thực thi, transaction, failure và trade-off

Finish transaction bắt đầu sau provider. Nếu log là required write cùng content apply, workflow gọi record REQUIRED trên cùng database, không REQUIRES_NEW và không nuốt lỗi. Provider không rollback được; DB failure phải để caller giữ receipt/result để retry finish, không gọi provider thêm ngoài budget.

Tạo entity trong transaction ngắn với owner references đã được kiểm. Association helpers hiện tại có thể hydrate inverse collections: phải đo N+1, không dùng helpers để tự authorize target. Save trả managed identity chưa đồng nghĩa transaction commit; workflow chỉ trả final receipt sau commit.

Raw của actual call được giữ kể cả content đã stale và không được apply. Không sửa raw để khớp bản Post hiện tại. Log được giữ vô hạn và không xóa cùng tài khoản tác giả.

Unique logicalCallId thêm schema nhưng chống row lặp khi retry finish/restart. In-memory set đơn giản hơn nhưng mất trạng thái khi process chết. Thiết kế chỉ bảo đảm dedup row trong DB với đúng protocol; không tuyên bố exactly-once outbound qua mạng khi crash unknown.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant AiFinishWorkflow as AiFinishWorkflow
    participant AiDecisionLogService as AiDecisionLogService
    participant AiDecisionLogRepository as AiDecisionLogRepository
    participant AiDecisionLog as AiDecisionLog
    AiFinishWorkflow->>AiDecisionLogService: record(envelope,subject)
    AiDecisionLogService->>AiDecisionLogRepository: findByLogicalCallId(callId)
    AiDecisionLogRepository-->>AiDecisionLogService: Optional AiDecisionLog
    alt existing matching row
    AiDecisionLogService-->>AiFinishWorkflow: existing LogReceipt
    else new call
    AiDecisionLogService->>AiDecisionLog: AiDecisionLog(type,success,raw,createdAt,band,post,comment)
    AiDecisionLogService->>AiDecisionLogRepository: save(log)
    AiDecisionLogRepository-->>AiDecisionLogService: AiDecisionLog
    AiDecisionLogService-->>AiFinishWorkflow: LogReceipt
    end
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. AiFinishWorkflow chuyển final logical outcome và subject references đã được owner cấp cho AiDecisionLogService. Caller đã mở transaction ngắn nếu log phải commit cùng content apply; không gọi record cho từng attempt.

2. AiDecisionLogService truy vấn repository của chính AI theo logicalCallId bền. Query không tìm thấy row chưa có nghĩa khóa vắng đã được bảo vệ; vẫn cần caller serialization và unique constraint.

3. Repository trả managed AiDecisionLog hoặc empty. ORM hydrate existing row ngầm, không gọi constructor tạo lại log đã có.

4. Ở nhánh existing, service kiểm type/subject/outcome/raw digest khớp rồi trả LogReceipt idempotent. Không sửa raw, timestamp hoặc status của log bất biến.

5. Ở nhánh new, service gọi constructor thực7 args với type, success, raw, createdAt, band, Post và Comment. logicalCallId được gán qua factory/mutator bổ sung; không giả định constructor source đã có tham số thứ8.

6. Service gọi repository save new log có unique logicalCallId. Lỗi persistence được ném để caller rollback finish; retry lưu lại receipt đã có thay vì gọi provider thêm ngoài budget.

7. Repository trả entity có identity. Save chưa là commit acknowledgement; workflow vẫn cần commit các required writes trước khi công bố thành công.

8. Service trả LogReceipt cho workflow. Nếu commit sau đó thất bại, log và content apply rollback trong DB; provider result không rollback được và phải được giữ đúng protocol recovery.

<!-- sequence-steps:authored:end -->

## 8. Truy vết SC / alternate / terminal

Các main/E dưới đây mô tả hành trình toàn iShare. AI chỉ đảm nhiệm đoạn input→provider→typed result/log/cache; những đoạn publish, chọn Topic, search ranking, quyền đọc hoặc sanction do caller như mục 1/5/6. Không coi mỗi nhánh là một journey mới.

## 9. AUT và FR liên quan

### AUT-M13-003


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M13-003 | Một lời gọi chấm điểm, embedding bài hoặc gợi ý Topic kết thúc, thành công hoặc thất bại. | Có loại lời gọi, kết quả cuối sau tối đa hai lần thử, đầu ra thô khi có và bài/bình luận liên quan. | Ghi đúng một bản ghi cho toàn lời gọi, gồm loại, thành công/thất bại, đầu ra thô khi có; gắn bài hoặc bình luận, qua đó tới tác giả. Quét luồng thì mỗi bình luận được chấm có một log riêng; thất bại bình luận cũng ghi là bản ghi lỗi cho Admin. | Giữ log vĩnh viễn, không sửa/xóa; tác giả DELETED vẫn liên hệ bằng username giữ lại. Chỉ UC009/M09 dùng UI xem trong ngữ cảnh đã chốt. | Không log tóm tắt/embedding truy vấn; không một log mỗi attempt hoặc một log gộp cả luồng. Retry đầu lỗi, sau thành công→một log thành công; hai lần lỗi→một thất bại. Tách nhật ký kiểm duyệt M08 và nhật ký Admin M10; không thêm thông báo lỗi/inbox/tra cứu độc lập vì nhắc Admin. Khi AI tắt không có outbound call, không chế tạo log quyết định AI; log yêu cầu bị cờ chặn/bản soạn chưa định danh còn ở NOTE-M13-06. | FR-M13-08, BR-M13-21, BR-M13-22, FR-M01-12.10, FR-M10-14.05 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc, không thay đặc tả bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M13-08.01 | Khi một lời gọi chấm điểm kiểm duyệt, tạo embedding bài hoặc lấy gợi ý Topic kết thúc, kể cả khi thất bại, hệ thống phải ghi đúng một bản ghi nhật ký quyết định AI cho lời gọi đó (BR-M13-21). |
| FR-M13-08.02 | Hệ thống phải ghi trong mỗi bản ghi loại lời gọi, lời gọi thành công hay thất bại, và đầu ra thô khi có (BR-M13-21). |
| FR-M13-08.03 | Hệ thống phải gắn mỗi bản ghi nhật ký quyết định AI với bài viết hoặc bình luận liên quan (BR-M13-21). |
| FR-M13-08.04 | Khi quét một luồng bình luận, hệ thống phải ghi một bản ghi riêng cho mỗi bình luận được chấm điểm (BR-M13-21). |
| FR-M13-08.05 | Hệ thống phải không ghi lời gọi tóm tắt và lời gọi tạo embedding cho truy vấn vào nhật ký quyết định AI (BR-M13-21). |
| FR-M13-08.06 | Hệ thống phải ghi nhật ký quyết định AI tách khỏi nhật ký kiểm duyệt của Mod, Admin (BR-M13-21). |
| FR-M13-08.07 | Hệ thống phải giữ nhật ký quyết định AI vĩnh viễn, không sửa và không xóa bản ghi (BR-M13-22). |
| FR-M13-08.08 | Khi tài khoản của tác giả chuyển sang DELETED, hệ thống phải giữ nhật ký quyết định AI liên quan và vẫn gắn với tài khoản qua username giữ lại (BR-M13-22). |
| FR-M13-08.09 | Khi quét một bình luận thất bại sau hai lần thử, hệ thống phải ghi bản ghi thất bại của bình luận đó làm bản ghi lỗi cho Admin (BR-M13-21). |
| BR-M13-21 | Mỗi lời gọi chấm điểm kiểm duyệt, embedding bài, gợi ý Topic, kể cả lời gọi thất bại, có đúng một bản ghi nhật ký quyết định AI gồm loại lời gọi, thành công hay thất bại, đầu ra thô; bản ghi gắn với bài viết hoặc bình luận. Quét một luồng bình luận ghi mỗi bình luận một bản ghi. Tóm tắt và embedding truy vấn không được ghi. Nhật ký này tách khỏi nhật ký kiểm duyệt. |
| BR-M13-22 | Nhật ký quyết định AI được giữ vĩnh viễn, không sửa, không xóa. Khi tài khoản chuyển DELETED, nhật ký vẫn gắn với tài khoản qua username giữ lại để Mod, Admin tra cứu khi xét khiếu nại. |





| ID | Yêu cầu/rule nguồn |
|---|---|
| FR-M13-08.01 | Khi một lời gọi chấm điểm kiểm duyệt, tạo embedding bài hoặc lấy gợi ý Topic kết thúc, kể cả khi thất bại, hệ thống phải ghi đúng một bản ghi nhật ký quyết định AI cho lời gọi đó (BR-M13-21). |
| FR-M13-08.02 | Hệ thống phải ghi trong mỗi bản ghi loại lời gọi, lời gọi thành công hay thất bại, và đầu ra thô khi có (BR-M13-21). |
| FR-M13-08.03 | Hệ thống phải gắn mỗi bản ghi nhật ký quyết định AI với bài viết hoặc bình luận liên quan (BR-M13-21). |
| FR-M13-08.04 | Khi quét một luồng bình luận, hệ thống phải ghi một bản ghi riêng cho mỗi bình luận được chấm điểm (BR-M13-21). |
| FR-M13-08.05 | Hệ thống phải không ghi lời gọi tóm tắt và lời gọi tạo embedding cho truy vấn vào nhật ký quyết định AI (BR-M13-21). |
| FR-M13-08.06 | Hệ thống phải ghi nhật ký quyết định AI tách khỏi nhật ký kiểm duyệt của Mod, Admin (BR-M13-21). |
| FR-M13-08.07 | Hệ thống phải giữ nhật ký quyết định AI vĩnh viễn, không sửa và không xóa bản ghi (BR-M13-22). |
| FR-M13-08.08 | Khi tài khoản của tác giả chuyển sang DELETED, hệ thống phải giữ nhật ký quyết định AI liên quan và vẫn gắn với tài khoản qua username giữ lại (BR-M13-22). |
| FR-M13-08.09 | Khi quét một bình luận thất bại sau hai lần thử, hệ thống phải ghi bản ghi thất bại của bình luận đó làm bản ghi lỗi cho Admin (BR-M13-21). |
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

- IMP-01: Errorattempt 1/successattempt 2→đúng 1 successrow; haierror→1 failedrow, không 2 logs.
- IMP-02: Queryembedding/summary/AI OFF trước outbound→0AiDecisionLog; commentthreadNactualcalls→N rows đúng comment.
- IMP-03: Same callId finish retry trả existing row; mismatchsubject/rawintegrityerror, không over write.
- IMP-04: Admin appeal context được xem đủ log gắn post kể cả DELETED author; public/User/direct log browse không được expose.
- IMP-05: DBfailurelogkhôngsilentcompletecontenttask; retry finish không outbound lần 3.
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
