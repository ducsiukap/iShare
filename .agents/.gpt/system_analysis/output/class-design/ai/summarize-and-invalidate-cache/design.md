# Tạo, tái sử dụng và vô hiệu hóa tóm tắt — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner AI / Thành viên 2. Một `design.md` cuối cùng và SVG, không tạo chương báo cáo. Chờ người dùng review; chưa gen/chạy application.

## 1. Phạm vi, hành trình và nguồn

PostSummaryWorkflow nhận yêu cầu đọc tóm tắt, dùng cache 24 h theo đúng textVersion hoặc compute ngoài transaction rồi apply dưới Post fence. Kết thúc SummaryView hợp lệ hoặc lỗi không chặn đọc bài; edit/expiry bỏ cache, không auto generate/backfill. User boundary thuộc Post, AI chỉ cache/provider.

FR-M13 v 1.3 Đã chốt; US-M13 Chờ duyệt; SC giữ trạng thái nguồn và GAP mở. ARCH v 0.11/ADR-001/003/PLAN-002 quy định module code. SC dưới đây là **supplementary/integration trace**, không chuyển primary ownership từ Post/Discovery/Topic/Administration sang AI. Các signatures bổ sung là proposed implementation contracts, không khẳng định skeleton đã có services.

Đọc [CONTRACTS.md](../CONTRACTS.md) cùng flow này để gen đúng payload, retry owner, transaction và sự khác nhau với caller cũ.

## 2. Phân tích input/output và logical owner

| Control / trigger | in/out/sub | Kiểu dữ liệu, operation và owner |
|---|---|---|
| Tóm tắt button | sub | Chỉ title+plain body≥300 từ; vẫn hiện master OFF; Guest không provider/cachepayload. |
| summary / note | out | SummaryView:content+“Tóm tắt chưa bao gồm nội dung tệp đính kèm”, createdAt/expiresAt. |
| lookup / generate / store | in/sub/out | Snapshot postId, textVersion, title, plainBody; lookupcache, computetext, store chỉ sau current owner fence. |
| invalidate / expire | sub | Text edit cùng transaction invalidate, expirecreatedAt≤now−24 h; không tạo AIDecisionLog. |

Boundary người dùng thuộc Post và được mô tả bổ sung ở mục 3 để kiểm hai chiều control→HTTP→AI→result.

## 3. Client và boundary caller

`PostDetailPage` nhúng `PostSummaryPanel`; routes/HTTP thuộc Post. Panel state initialized IDLE, summary null; mở đặt loading, đóng chỉ ẩn panel, không xóa server cache. Button hiện khi title+plain body≥300 từ dù AI tắt. Guest nhận yêu cầu đăng nhập; bài đầy đủ vẫn đọc trong loading/error. Generation/viewerEpoch loại response cũ khi đổi post/account/quyền; plaintext content và disclaimer luôn đi cùng. Các method mới đề xuất phải nối existing Post API, không tạo AI route.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostSummaryPanel {
        -postId number
        -textVersion number
        -viewerEpoch number
        -generation number
        -status SummaryPanelStatus
        -summary SummaryView nullable
        -error ApiError nullable
        +requestSummary() Promise~void~
        +close() void
      }
    }
    namespace API {
      class PostApi {
        +summarize(postId number) Promise~SummaryView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace Models {
      class SummaryView {
        +postId number
        +summary string
        +createdAt string
        +expiresAt string
        +disclaimer string
        +textVersion number
      }
    }
    PostSummaryPanel --> PostApi
    PostApi --> SharedApi
    PostSummaryPanel --> SummaryView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người đọc
    participant PostSummaryPanel as PostSummaryPanel
    participant PostApi as PostApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>PostSummaryPanel: requestSummary()
    PostSummaryPanel->>PostApi: summarize(postId)
    PostApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: POST /api/v1/posts/{postId}/summary
    alt success
    Server-->>SharedApi: 200 SummaryView
    SharedApi-->>PostApi: SummaryView
    PostApi-->>PostSummaryPanel: SummaryView
    else denied or unavailable
    Server-->>SharedApi: numeric ApiError
    SharedApi-->>PostApi: ApiError
    PostApi-->>PostSummaryPanel: failed outcome
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người đọc chủ động bấm Tóm tắt trên bài≥300 từ; chưa có request không tự generate.

2. Panel chụp postId/version/generation/epoch, đặt loading và giữ bài gốc hiện đầy đủ.

3. Feature Post dùng POST /api/v1/posts/{postId}/summary, credential từ shared auth, không gửi role/wordCount để cấp quyền.

4. Một Server tại HTTP boundary; backend kiểm authenticated/current visibility/master/wordCount trước cache.

5. Data chứa content, createdAt, expiresAt và disclaimer; success chỉ khi cache/version và quyền đã được recheck theo workflow.

6. Shared API unwrap numeric envelope, feature không unwrap hai lần.

7. Apply chỉ đúng generation/post/epoch; render text cùng ghi chú chưa gồm files.

8. Guest 401 cần login;403/404 mất quyền phải clear summary;409 stale refetch;503 off/failed báo bận theo Post contract.

9. Không trả summarycache cũ để che provider lỗi hoặc masterOFF.

10. Panel tắt loading, hiện error/login cần thiết, giữ khả năng đọc bài và không auto retry/generatebackfill.

<!-- sequence-steps:authored:end -->

### Artboard/handoff đã đọc

- [SCR-M13-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop--dark.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”.
- [SCR-M13-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”.
- [SCR-M13-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--error--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”.
- [SCR-M13-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--guest--desktop.dc.html): “Tìm kiếm”, “Đăng nhập”, “Đăng ký”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Đăng nhập”, “Upvote · 24”.
- [SCR-M13-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--loading--desktop.dc.html): “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Giải phương trình bậc hai”, “Tệp đính kèm (2)”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”.

## 4. Class server — layers, signatures, entity

Interfaces/impl trong package AI tương ứng; các lớp `CallerBoundary` chỉ mô tả phía gọi, không trở thành dependency của AI. Owner service gọi repository/entity của chính mình; workflow gọi các owner ports. Không generic execute endpoint hoặc trả receipt trước xử lý.

```mermaid
classDiagram
    direction TB
    namespace CallerBoundary {
      class PostSummaryWorkflow {
        +summarize(actorId Long, postId Long) SummaryView
      }
      class PostTextReadService {
        +snapshotForSummary(actorId Long, postId Long) SummarySnapshot
        +requireCurrentForSummary(actorId Long, snapshot SummarySnapshot) PostReference
      }
    }
    namespace Service {
      class SummaryService {
        +lookup(postId Long, textVersion long, now Instant) Optional~SummaryView~
        +generate(snapshot SummarySnapshot) SummaryComputation
        +store(postRef PostReference, computation SummaryComputation) SummaryView
        +invalidate(postId Long) void
        +evictExpired(now Instant, limit int) int
      }
      class SummaryServiceImpl {
        +lookup(postId Long, textVersion long, now Instant) Optional~SummaryView~
        +generate(snapshot SummarySnapshot) SummaryComputation
        +store(postRef PostReference, computation SummaryComputation) SummaryView
        +invalidate(postId Long) void
        +evictExpired(now Instant, limit int) int
      }
      class AiCallExecutor {
        +execute(operation ProviderOperation, payload AiPayload, context CallContext) LogicalOutcome
        +attempt(operation ProviderOperation, payload AiPayload, context AttemptContext) AttemptOutcome
      }
    }
    namespace Repository {
      class PostSummaryRepository {
        +findCurrent(postId Long, textVersion long, cutoff Instant) Optional~PostSummary~
        +findByPostForUpdate(postId Long) Optional~PostSummary~
        +save(summary PostSummary) PostSummary
        +deleteByPostId(postId Long) int
        +deleteExpiredBatch(cutoff Instant, limit int) int
      }
    }
    namespace Entities {
      class PostSummary {
        -id Long nullable
        -content String
        -createdAt Instant
        -post Post nullable
        -sourceTextVersion long proposed
        +PostSummary(content String, createdAt Instant, post Post)
        +replaceText(content String, createdAt Instant, textVersion long) void
        +assignSourceTextVersion(value long) void
      }
    }
    namespace Values {
      class SummarySnapshot {
        +postId Long
        +textVersion long
        +title String
        +plainBody String
        +wordCount int
      }
      class SummaryComputation {
        +postId Long
        +textVersion long
        +content String
        +createdAt Instant
      }
      class SummaryView {
        +postId Long
        +summary String
        +createdAt Instant
        +expiresAt Instant
        +disclaimer String
        +textVersion long
      }
    }
    PostSummaryWorkflow --> PostTextReadService
    PostSummaryWorkflow --> SummaryService
    SummaryServiceImpl ..|> SummaryService
    SummaryServiceImpl --> AiCallExecutor
    SummaryServiceImpl --> PostSummaryRepository
    PostSummaryRepository --> PostSummary
    SummaryServiceImpl --> SummaryView
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Typed contract, data access và reverse field mapping

HTTP do Post sở hữu: `POST /api/v1/posts/{id}/summary` trả200 SummaryView; Guest401, mất quyền403/404, stale version409 đề xuất, AI tắt/lỗi503. Không có endpoint AI riêng. Post cấp `SummarySnapshot{postId,textVersion,title,plainBody,wordCount}` sau khi kiểm quyền và ngưỡng300 từ. Word count dùng utility của Post; không phát minh tokenizer khác trong AI.

Query cache là `post_id=:id AND source_text_version=:version AND created_at>:now−24h`. `expiresAt=createdAt+24h`; hit không sửa createdAt. PostSummary hiện chưa có textVersion, cần thêm scalar schema/mutator. Constructor thực3 args chỉ tạo khi chưa có row; row cũ dùng `replaceText(content,createdAt,textVersion)`, tránh tạo đối tượng thứ hai trong khi Post.summary vẫn gắn row cũ.

Compute ngoài transaction. Sau đó workflow mở transaction apply, gọi Post owner `requireCurrentForSummary` để khóa Post và kiểm version/quyền/master/wordCount, rồi gọi AI store và khóa cache. Các owner tham gia cùng database transaction REQUIRED. Cache hit cũng phải qua gate hiện tại; masterOFF không trả cached summary. Không chuyển private summary tới FE rồi trông FE tự ẩn.

`invalidate(postId)` gọi deleteByPostId cùng transaction sửa title/body; poll/Tag/Topic/ảnh/files-only không invalidate. `evictExpired(now,limit)` xóa cache hết hạn theo cutoff cố định; lookup tự chặn hết hạn ngay cả cleanup trễ. Workflow có thể chạy cleanup mỗi phút như lựa chọn kỹ thuật, không tự tạo summary mới.

GAP002/003 còn mở cho concurrent miss, kết quả cũ và quyền/cờ thay đổi trong lúc chờ. Technical proposal dùng monotonic textVersion, lock Post→cache, single-flight theo post/version và recheck trước trả. Không coi proposal là BA approval. Không ghi AiDecisionLog cho SUMMARY.

## 6. Thực thi, transaction, failure và trade-off

Read phase kiểm quyền và master trước cache. Miss chỉ gọi provider khi bài vẫn đủ300 từ; timeout10s mỗi attempt, tối đa2 attempts tuần tự, delay2s; không giữ JDBC lock. Single-flight cục bộ chỉ giảm chi phí, không thay unique constraint hoặc version fence giữa nhiều instance.

Apply phase xác minh current Post, lưu cache và map DTO trong transaction ngắn. Provider lỗi không lưu placeholder thất bại. DB lỗi rollback cache/apply và trả lỗi, không200; nếu retry lưu computation đã có thì phải recheck fence, không gọi AI lại mù. createdAt lấy thời điểm tạo kết quả, không thời điểm cache hit; computation đã quá24h không được store/return như mới.

Workflow trả SummaryView sau commit thành công và recheck quyền theo proposal. Response đã gửi trước revoke không thể thu hồi, các request sau phải bị chặn. Unavailable/stale giữ khả năng đọc bài gốc, không có backfill hoặc generate tự động.

DB cache dùng chung, invalidate được cùng transaction nhưng thêm query/write. Memory-only đơn giản hơn nhưng khó giữ đúng qua restart/nhiều process. Hash-only có lỗi ABA, vì vậy textVersion phải tăng mỗi lần title/body edit; A→B→A vẫn là version mới.

## 7. Sequence server và diễn giải authored

```mermaid
sequenceDiagram
    autonumber
    participant PostSummaryWorkflow as PostSummaryWorkflow
    participant PostTextReadService as PostTextReadService
    participant SummaryService as SummaryService
    participant PostSummaryRepository as PostSummaryRepository
    participant AiCallExecutor as AiCallExecutor
    PostSummaryWorkflow->>PostTextReadService: snapshotForSummary(actorId,postId)
    PostTextReadService-->>PostSummaryWorkflow: SummarySnapshot
    PostSummaryWorkflow->>SummaryService: lookup(postId,textVersion,now)
    SummaryService->>PostSummaryRepository: findCurrent(postId,textVersion,cutoff)
    PostSummaryRepository-->>SummaryService: Optional PostSummary
    SummaryService-->>PostSummaryWorkflow: Optional SummaryView
    alt miss
    PostSummaryWorkflow->>SummaryService: generate(snapshot)
    SummaryService->>AiCallExecutor: execute(SUMMARY,textPayload,context)
    AiCallExecutor-->>SummaryService: LogicalOutcome
    SummaryService-->>PostSummaryWorkflow: SummaryComputation or unavailable
    else hit
    PostSummaryWorkflow->>PostTextReadService: requireCurrentForSummary(actorId,snapshot)
    PostTextReadService-->>PostSummaryWorkflow: authorized PostReference
    end
```

[![Sequence — summary-request-sequence](diagrams/summary-request-sequence.svg)](diagrams/summary-request-sequence.svg)

<!-- sequence-steps:authored:start -->

1. PostSummaryWorkflow yêu cầu Post owner cấp snapshot cho actor/post hiện tại. Owner kiểm session, visibility, word count và master gate trước khi cho sử dụng cache; không lấy quyền do client tự gửi.

2. Post owner trả postId, monotonic textVersion, title, plainBody và wordCount. Snapshot không chứa poll, ảnh hoặc tệp để đưa vào prompt tóm tắt.

3. Workflow gọi SummaryService.lookup với postId/version và Clock hiện tại. AI nhận snapshot đã authorize, không tự truy vấn Post/User repository.

4. SummaryService query cache theo đúng post, sourceTextVersion và createdAt lớn hơn now−24h. ORM hydrate PostSummary nếu có, không tạo entity mới cho read.

5. Repository trả row còn hạn và đúng version hoặc empty. Query không làm tăng TTL; row hết hạn bị coi là miss ngay cả cleanup chưa chạy.

6. SummaryService map row hợp lệ thành Optional SummaryView với summary từ entity.content, textVersion từ sourceTextVersion, expiry dẫn xuất và disclaimer. Workflow vẫn phải recheck quyền trước khi trả hit.

7. Ở nhánh miss, workflow yêu cầu generate từ snapshot. Đây là computation ngoài transaction/lock và chỉ do người dùng chủ động yêu cầu, không phải tác vụ tự tạo.

8. SummaryService gọi AiCallExecutor.execute cho SUMMARY. Chỉ master gate áp dụng; timeout10s mỗi attempt, tối đa2 attempts tuần tự và delay2s. Không ghi AiDecisionLog.

9. Executor trả final LogicalOutcome. Raw text sai định dạng đi typed invalid-output proposal, provider error/off không được biến thành cache success.

10. SummaryService trả computation có postId/version/content/createdAt hoặc unavailable. Success còn phải qua apply sequence, chưa được gửi200 về FE; failure do Post map503 và giữ khả năng đọc bài.

11. Ở nhánh hit, workflow gọi Post owner requireCurrentForSummary để kiểm lại current visibility, master, word count và textVersion. Cached content không được dùng làm bằng chứng cấp quyền.

12. Post owner trả reference/current context đã xác minh hoặc từ chối. Chỉ lúc hợp lệ workflow mới trả hit DTO; cache hit không save lại và không kéo dài createdAt.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
autonumber
participant PostSummaryWorkflow as PostSummaryWorkflow
participant PostTextReadService as PostTextReadService
participant SummaryService as SummaryService
participant PostSummaryRepository as PostSummaryRepository
participant PostSummary as PostSummary
    PostSummaryWorkflow->>PostTextReadService: requireCurrentForSummary(actorId,snapshot)
    PostTextReadService-->>PostSummaryWorkflow: PostReference
    PostSummaryWorkflow->>SummaryService: store(postRef,computation)
    SummaryService->>PostSummaryRepository: findByPostForUpdate(postId)
    PostSummaryRepository-->>SummaryService: Optional PostSummary
    alt existing row
    SummaryService->>PostSummary: replaceText(content,createdAt,textVersion)
    else no row
    SummaryService->>PostSummary: PostSummary(content,createdAt,post)
    SummaryService->>PostSummary: assignSourceTextVersion(textVersion)
    end
    SummaryService->>PostSummaryRepository: save(summary)
    PostSummaryRepository-->>SummaryService: PostSummary
    SummaryService-->>PostSummaryWorkflow: SummaryView
```

[![Sequence — summary-apply-sequence](diagrams/summary-apply-sequence.svg)](diagrams/summary-apply-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Sau compute, workflow mở apply transaction và yêu cầu Post owner khóa/kiểm current Post. Version, quyền, master và word count phải hợp lệ; sai guard dừng trước cache mutation.

2. Post owner trả PostReference trong transaction hiện tại. AI chỉ dùng reference để attach FK; không tự đọc foreign repository nhằm thay authorization.

3. Workflow gọi SummaryService.store với successful computation đã qua version fence. Không chuyển output của version cũ vào nhánh store current.

4. SummaryService tìm cache row FOR UPDATE sau khi owner đã khóa Post. Post lock serialize cả first-insert race; SELECT cache miss FOR UPDATE đơn lẻ không đủ.

5. Repository trả existing managed row hoặc empty. Existing row được ORM hydrate ngầm và sẽ được update, tránh vi phạm inverse Post.summary khi dựng đối tượng thứ hai.

6. Nếu đã có row, service gọi replaceText để cập nhật content, createdAt của kết quả mới và sourceTextVersion, giữ nguyên row identity/association.

7. Nếu chưa có row, service gọi constructor PostSummary(content,createdAt,post) đúng3 args source. Constructor chỉ tạo row mới; source hiện chưa có version scalar.

8. Service gán sourceTextVersion bằng mutator bổ sung sau constructor và trước save. Tham số textVersion lấy từ snapshot đã được Post owner kiểm, không dùng updatedAt hoặc hash-only.

9. Service save cache sau mọi guard. DB failure ném lỗi để rollback apply, không nuốt lỗi và trả200 như thể cache đã được lưu.

10. Repository trả PostSummary có identity; đây chưa là commit. Mapper lấy entity.content thành public summary và sourceTextVersion thành public textVersion, expiry bằng createdAt+24h.

11. SummaryService trả SummaryView cho workflow, gồm disclaimer theo FR07.04. Workflow chỉ gửi HTTP success sau commit thành công và recheck authority theo proposal đã ghi; không trả final receipt trước lưu.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant PostSummaryWorkflow as PostSummaryWorkflow
    participant SummaryService as SummaryService
    participant PostSummaryRepository as PostSummaryRepository
    PostSummaryWorkflow->>SummaryService: invalidate(postId)
    SummaryService->>PostSummaryRepository: deleteByPostId(postId)
    PostSummaryRepository-->>SummaryService: deleted count
    opt scheduled cleanup after deadline
    PostSummaryWorkflow->>SummaryService: evictExpired(now,limit)
    SummaryService->>PostSummaryRepository: deleteExpiredBatch(cutoff,limit)
    PostSummaryRepository-->>SummaryService: deleted count
    end
```

[![Sequence — summary-invalidation-sequence](diagrams/summary-invalidation-sequence.svg)](diagrams/summary-invalidation-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Trong transaction sửa title/body, Post workflow tăng monotonic textVersion và gọi SummaryService.invalidate. Thay Tag/Topic/poll/ảnh/tệp đơn thuần không kích hoạt nhánh này.

2. SummaryService xóa cache theo postId trong cùng transaction nội dung. Không xóa Post hoặc AiDecisionLog; lỗi DB rollback cùng content edit theo hợp đồng workflow.

3. Repository trả số row đã xóa. Count0 là idempotent khi chưa có cache, không cần tạo row placeholder hoặc gọi provider.

4. Ở nhánh cleanup theo lịch kỹ thuật đề xuất, workflow cấp fixed now và batch limit cho evictExpired. Không cần người dùng bấm và không tự regenerate summary.

5. SummaryService gọi conditional delete theo createdAt≤now−24h. Phải kiểm điều kiện tại lúc delete để không xóa row vừa được store mới trong khi batch đang chạy.

6. Repository trả deleted count cho việc tiếp tục batch nếu cần. Lookup vẫn kiểm TTL độc lập, nên scheduler trễ không làm summary hết hạn được trả cho người đọc.

<!-- sequence-steps:authored:end -->

## 8. Truy vết SC / alternate / terminal

Các main/E dưới đây mô tả hành trình toàn iShare. AI chỉ đảm nhiệm đoạn input→provider→typed result/log/cache; những đoạn publish, chọn Topic, search ranking, quyền đọc hoặc sanction do caller như mục 1/5/6. Không coi mỗi nhánh là một journey mới.

### SC-M13-006

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An bấm Tóm tắt trên P-SUM. | P-SUM, quyền đọc hợp lệ, D-SUM, T=11/11/2026 10:00+07. | M2 | FR-M13-07.01, FR-M13-07.02 |
| M2 | SYSTEM | Hệ thống mở UC007 kiểm đăng nhập, quyền xem, số từ và tổng Bật. UC006 nhận cache miss, mở UC008 gửi duy nhất tiêu đề/nội dung chữ tới AI thật, chờ tối đa 10 giây. Bài đầy đủ tiếp tục hiển thị. | P-SUM, wordCount=368, cache miss, attempt 1. Poll/tệp/ảnh nằm ngoài payload tóm tắt. | M3 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| M3 | ACT-006 | Dịch vụ AI trả tóm tắt ở giây 3. | Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. | M4 | FR-M13-06.01, FR-M13-06.02 |
| M4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. | summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. | END:SUCCESS | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Có tóm tắt hợp lệ được tạo bởi Bình trước đó | E1.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E2 | system | M2 | Tổng đang Tắt và vẫn có một tóm tắt còn hạn | E2.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.02 |
| E3 | system | M2 | Bản tóm tắt cũ hết đúng 24 giờ, bài hiện tại vẫn đủ 300 từ | E3.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |
| E4 | system | M2 | Bản tóm tắt cũ tiêu đề hoặc nội dung chữ đã đổi trước yêu cầu, bài hiện tại vẫn đủ 300 từ | E4.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |
| E5 | system | M3 | Lần đầu lỗi, retry trả tóm tắt hợp lệ | E5.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-06.02, FR-M13-06.01, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |
| E6 | system | M3 | Hai lần thử đều báo lỗi | E6.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E7 | system | M1 | Hai lần thử đều hết 10 giây | E7.1 | FR-M13-07.01, FR-M13-07.02, FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E8 | system | M3 | Lần đầu báo lỗi, lần hai hết thời gian chờ | E8.1 | FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19, FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E9 | system | M1 | Lần đầu hết 10 giây, lần hai báo lỗi | E9.1 | FR-M13-07.01, FR-M13-07.02, FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E10 | system | M1 | Lần đầu hết 10 giây, lần hai trả tóm tắt hợp lệ | E10.1 | FR-M13-07.01, FR-M13-07.02, FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |
| E11 | system | M2 | Người yêu cầu thiếu quyền đọc P-SUM theo M03/M11 | E11.1 | FR-M13-07.01, BR-M13-20, FR-M11-02.03, FR-M11-03.07 |
| E12 | system | M2 | Bài đã giảm còn 299 từ trước lượt yêu cầu cũ được gửi tới | E12.1 | FR-M13-07.02, FR-M13-06.05, BR-M13-20, BR-M13-27 |
| E13 | system | M1 | Bài có đúng 300 từ và An có quyền đọc | E13.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |
| E14 | system | M1 | ACT-001 — Guest bấm nút Tóm tắt trên bài đủ 300 từ. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E14.1 | FR-M13-07.03, FR-M13-07.08 |
| E15 | system | M1 | ACT-007 — Hòa ADMIN yêu cầu tóm tắt, các công tắc riêng đều Tắt. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E15.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |
| E16 | system | M1 | ACT-008 — Minh MODERATOR yêu cầu tóm tắt, các công tắc riêng đều Tắt. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E16.1 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09, FR-M13-08.05 |

#### SC-M13-006/E1

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E1.1 | SYSTEM | Hệ thống kiểm UC007 cho An đủ điều kiện và tổng Bật trước cache. UC006 trả bản tóm tắt do Bình yêu cầu tạo lúc 10/11 10:00:05+07, kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Hạn của bản này kết thúc đúng 11/11 10:00:05+07. — Lúc yêu cầu 11/11 10:00:00+07, còn 5 giây, outbound=0 lời gọi, expiresAt=11/11 10:00:05+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |

#### SC-M13-006/E2

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E2.1 | SYSTEM | Hệ thống kiểm tổng trước cache và báo hệ thống đang bận ngay. Tiếp tục cho đọc bài đầy đủ theo quyền xem. — P-SUM, tổng=Tắt, outbound=0 lời gọi, nút Tóm tắt hiện vì đủ 300 từ. — END:REJECTED — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.02 |

#### SC-M13-006/E3

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E3.1 | SYSTEM | Hệ thống kiểm UC007 đủ điều kiện, AUT004 đã loại bản cũ theo điều kiện hết đúng 24 giờ. UC006 cache miss, gửi tiêu đề/chữ hiện tại theo UC008, chờ 10 giây. — Nếu bản cũ tạo 10/11 10:00:00+07 thì lúc T đã đủ 24 giờ. Payload hiện tại D-SUM. — E3.2 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E3.2 | ACT-006 | Dịch vụ AI trả tóm tắt nội dung hiện tại ở giây 3. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E3.3 — FR-M13-06.01, FR-M13-06.02 |
| E3.3 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E4

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E4.1 | SYSTEM | Hệ thống kiểm UC007 đủ điều kiện, AUT004 đã loại bản cũ theo điều kiện tiêu đề hoặc nội dung chữ đã đổi trước yêu cầu. UC006 cache miss, gửi tiêu đề/chữ hiện tại theo UC008, chờ 10 giây. — Tiêu đề hoặc nội dung chữ của P-SUM đổi trước T. Bài hiện tại có 368 từ và dùng payload D-SUM của phiên bản hiện tại. — E4.2 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E4.2 | ACT-006 | Dịch vụ AI trả tóm tắt nội dung hiện tại ở giây 3. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E4.3 — FR-M13-06.01, FR-M13-06.02 |
| E4.3 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E5

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E5.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu tại giây 0,5. — attempt 1. — E5.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E5.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng tiêu đề/chữ một lần, chờ 10 giây. — attempt 2 gửi t=2,5 giây. — E5.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E5.3 | ACT-006 | Dịch vụ AI trả tóm tắt ở lần hai, tại t=3 giây toàn lời gọi. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E5.4 — FR-M13-06.02 |
| E5.4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E6

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E6.1 | ACT-006 | Dịch vụ AI báo lỗi lần đầu. — t=0,5 giây. — E6.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E6.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng payload một lần. — attempt 2 gửi t=2,5 giây. — E6.3 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E6.3 | ACT-006 | Dịch vụ AI báo lỗi lần hai. — attempts=2. — E6.4 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E6.4 | SYSTEM | Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. — P-SUM, summary mới rỗng, fullArticle được đọc, tổng/Search/Topic/Moderation theo cấu hình hiện hành. — END:REJECTED — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |

#### SC-M13-006/E7

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E7.1 | ACT-002 | An bấm Tóm tắt trên P-SUM. — P-SUM, quyền đọc hợp lệ, D-SUM, T=11/11/2026 10:00+07. — E7.2 — FR-M13-07.01, FR-M13-07.02 |
| E7.2 | SYSTEM | Hệ thống kiểm UC007 đủ điều kiện, cache miss, gửi tiêu đề/chữ theo UC008. Hết 10 giây, đợi 2 giây, gửi lại đúng một lần, chờ thêm 10 giây. Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. — Timeline 0→10→12→22 giây, chưa có tóm tắt mới. — END:REJECTED — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |

#### SC-M13-006/E8

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E8.1 | ACT-006 | Dịch vụ AI báo lỗi tại giây 0,5. — attempt 1. — E8.2 — FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| E8.2 | SYSTEM | Hệ thống đợi 2 giây rồi gửi lại cùng payload một lần. Sau 10 giây của lần hai chưa có phản hồi. Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. — Tổng 12,5 giây, chưa có tóm tắt mới. — END:REJECTED — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |

#### SC-M13-006/E9

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E9.1 | ACT-002 | An bấm Tóm tắt trên P-SUM. — P-SUM, quyền đọc hợp lệ, D-SUM, T=11/11/2026 10:00+07. — E9.2 — FR-M13-07.01, FR-M13-07.02 |
| E9.2 | SYSTEM | Hệ thống kiểm UC007 đủ điều kiện, cache miss, gửi payload chữ. Hết 10 giây, đợi 2 giây rồi gửi lại cùng payload. — attempt 2 gửi t=12 giây. — E9.3 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E9.3 | ACT-006 | Dịch vụ AI báo lỗi ở giây 12,5. — attempts=2, lỗi. — E9.4 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E9.4 | SYSTEM | Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. — P-SUM, summary mới rỗng, fullArticle được đọc, tổng/Search/Topic/Moderation theo cấu hình hiện hành. — END:REJECTED — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |

#### SC-M13-006/E10

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E10.1 | ACT-002 | An bấm Tóm tắt trên P-SUM. — P-SUM, quyền đọc hợp lệ, D-SUM, T=11/11/2026 10:00+07. — E10.2 — FR-M13-07.01, FR-M13-07.02 |
| E10.2 | SYSTEM | Hệ thống kiểm UC007 đủ điều kiện, cache miss, gửi payload chữ. Hết 10 giây, đợi 2 giây rồi gửi lại cùng payload. — attempt 2 gửi t=12 giây. — E10.3 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E10.3 | ACT-006 | Dịch vụ AI trả tóm tắt ở giây 15. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E10.4 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E10.4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:15+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:15+07, expiresAt=12/11 10:00:15+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E11

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E11.1 | SYSTEM | Hệ thống kiểm quyền đọc và từ chối cung cấp tóm tắt trước cache hoặc gọi AI. — P-SUM thuộc Private, An ngoài nhóm, kể cả cache còn hạn. — END:REJECTED — FR-M13-07.01, BR-M13-20, FR-M11-02.03, FR-M11-03.07 |

#### SC-M13-006/E12

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E12.1 | SYSTEM | Hệ thống bỏ bản tóm tắt cũ theo AUT004, kiểm số từ hiện tại và từ chối tạo/trả tóm tắt. Trên bài 299 từ, nút Tóm tắt được ẩn. — wordCount=299, fullArticle tiếp tục đọc theo quyền. — END:REJECTED — FR-M13-07.02, FR-M13-06.05, BR-M13-20, BR-M13-27 |

#### SC-M13-006/E13

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E13.1 | ACT-002 | An bấm Tóm tắt trên bản D-SUM-W300. — title+body=300 từ, tổng Bật, cache miss. — E13.2 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E13.2 | SYSTEM | Hệ thống kiểm UC007 thấy đúng 300 từ nên cho dùng, UC006/008 gửi title/body của D-SUM-W300 và chờ 10 giây. — wordCount=300, attempt 1. — E13.3 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E13.3 | ACT-006 | Dịch vụ AI trả tóm tắt hợp lệ ở giây 3. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E13.4 — FR-M13-06.02 |
| E13.4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E14

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E14.1 | ACT-001 | Guest bấm Tóm tắt trên P-SUM đang đọc được. — Guest, đủ 300 từ, có thể đã có cache. — E14.2 — FR-M13-07.03 |
| E14.2 | SYSTEM | Hệ thống yêu cầu đăng nhập để dùng tính năng, kết thúc lượt yêu cầu của Guest trước cache/gọi AI. Bài đầy đủ tiếp tục được đọc theo quyền. — outbound=0 lời gọi, chưa cung cấp tóm tắt. — END:REJECTED — FR-M13-07.03, FR-M13-07.08 |

#### SC-M13-006/E15

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E15.1 | ACT-007 | Hòa ADMIN yêu cầu Tóm tắt trên P-SUM mình được phép đọc. — D-SUM, tổng Bật, cache miss. Search/Moderation/Topic đều Tắt, AI tổng Bật. — E15.2 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E15.2 | SYSTEM | Hệ thống mở UC007 kiểm đăng nhập, quyền xem, số từ và tổng Bật. UC006 nhận cache miss, mở UC008 gửi duy nhất tiêu đề/nội dung chữ tới AI thật, chờ tối đa 10 giây. Bài đầy đủ tiếp tục hiển thị. — P-SUM, wordCount=368, cache miss, attempt 1. Poll/tệp/ảnh nằm ngoài payload tóm tắt. — E15.3 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E15.3 | ACT-006 | Dịch vụ AI trả tóm tắt ở giây 3. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E15.4 — FR-M13-06.01, FR-M13-06.02 |
| E15.4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### SC-M13-006/E16

| Step | Actor | Hành động / dữ liệu / kết quả nguồn |
|---|---|---|
| E16.1 | ACT-008 | Minh MODERATOR yêu cầu Tóm tắt trên P-SUM mình được phép đọc. — D-SUM, tổng Bật, cache miss. Search/Moderation/Topic đều Tắt, AI tổng Bật. — E16.2 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28 |
| E16.2 | SYSTEM | Hệ thống mở UC007 kiểm đăng nhập, quyền xem, số từ và tổng Bật. UC006 nhận cache miss, mở UC008 gửi duy nhất tiêu đề/nội dung chữ tới AI thật, chờ tối đa 10 giây. Bài đầy đủ tiếp tục hiển thị. — P-SUM, wordCount=368, cache miss, attempt 1. Poll/tệp/ảnh nằm ngoài payload tóm tắt. — E16.3 — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| E16.3 | ACT-006 | Dịch vụ AI trả tóm tắt ở giây 3. — Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. — E16.4 — FR-M13-06.01, FR-M13-06.02 |
| E16.4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. — summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. — END:SUCCESS — FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

#### Terminal conditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E1.1 | SUCCESS | Hệ thống kiểm UC007 cho An đủ điều kiện và tổng Bật trước cache. UC006 trả bản tóm tắt do Bình yêu cầu tạo lúc 10/11 10:00:05+07, kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Hạn của bản này kết thúc đúng 11/11 10:00:05+07. Dữ liệu kết quả theo bước: Lúc yêu cầu 11/11 10:00:00+07, còn 5 giây, outbound=0 lời gọi, expiresAt=11/11 10:00:05+07. |
| E2.1 | REJECTED | Hệ thống kiểm tổng trước cache và báo hệ thống đang bận ngay. Tiếp tục cho đọc bài đầy đủ theo quyền xem. Dữ liệu kết quả theo bước: P-SUM, tổng=Tắt, outbound=0 lời gọi, nút Tóm tắt hiện vì đủ 300 từ. |
| E3.3 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E4.3 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E5.4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E6.4 | REJECTED | Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. Dữ liệu kết quả theo bước: P-SUM, summary mới rỗng, fullArticle được đọc, tổng/Search/Topic/Moderation theo cấu hình hiện hành. |
| E7.2 | REJECTED | Hệ thống kiểm UC007 đủ điều kiện, cache miss, gửi tiêu đề/chữ theo UC008. Hết 10 giây, đợi 2 giây, gửi lại đúng một lần, chờ thêm 10 giây. Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. Dữ liệu kết quả theo bước: Timeline 0→10→12→22 giây, chưa có tóm tắt mới. |
| E8.2 | REJECTED | Hệ thống đợi 2 giây rồi gửi lại cùng payload một lần. Sau 10 giây của lần hai chưa có phản hồi. Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. Dữ liệu kết quả theo bước: Tổng 12,5 giây, chưa có tóm tắt mới. |
| E9.4 | REJECTED | Hệ thống kết luận lời gọi thất bại sau hai lần thử, hiển thị hệ thống đang bận, vui lòng thử lại sau, tiếp tục cho đọc bài đầy đủ theo quyền xem. Kết quả thất bại được loại khỏi dữ liệu tóm tắt đang giữ. Dữ liệu kết quả theo bước: P-SUM, summary mới rỗng, fullArticle được đọc, tổng/Search/Topic/Moderation theo cấu hình hiện hành. |
| E10.4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:15+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:15+07, expiresAt=12/11 10:00:15+07. |
| E11.1 | REJECTED | Hệ thống kiểm quyền đọc và từ chối cung cấp tóm tắt trước cache hoặc gọi AI. Dữ liệu kết quả theo bước: P-SUM thuộc Private, An ngoài nhóm, kể cả cache còn hạn. |
| E12.1 | REJECTED | Hệ thống bỏ bản tóm tắt cũ theo AUT004, kiểm số từ hiện tại và từ chối tạo/trả tóm tắt. Trên bài 299 từ, nút Tóm tắt được ẩn. Dữ liệu kết quả theo bước: wordCount=299, fullArticle tiếp tục đọc theo quyền. |
| E13.4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E14.2 | REJECTED | Hệ thống yêu cầu đăng nhập để dùng tính năng, kết thúc lượt yêu cầu của Guest trước cache/gọi AI. Bài đầy đủ tiếp tục được đọc theo quyền. Dữ liệu kết quả theo bước: outbound=0 lời gọi, chưa cung cấp tóm tắt. |
| E15.4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |
| E16.4 | SUCCESS | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. Dữ liệu kết quả theo bước: summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. |

## 9. AUT và FR liên quan

### AUT-M13-004


| ID | Trigger | Điều kiện/trạng thái trước | Hành vi | Kết quả/trạng thái sau | Quy tắc dữ liệu | Nguồn |
|---|---|---|---|---|---|---|
| AUT-M13-004 | Kết quả tóm tắt đang giữ đủ 24 giờ từ tạo; tiêu đề/nội dung chữ thay đổi; bài còn dưới 300 từ. | Có kết quả đang giữ của bài. | Bỏ kết quả; dưới 300 từ không hiện nút hoặc tạo bản mới. Nếu vẫn đủ từ và có yêu cầu hợp lệ sau đó, UC006 mới gọi lại AI. | Không trả bản đã hết hạn/lỗi thời, không giữ lâu dài, không tạo lại tự động hoặc đưa tóm tắt vào hàng bù. | 24 giờ là 24×60 phút, không ngày lịch, cache hit không kéo dài hạn. Đổi quyền xem/cờ không tự tạo một bản riêng theo người; mỗi lượt vẫn qua UC007, cờ tắt không phải trigger xóa cache nguồn đã nêu. Race kết quả đang về lúc nội dung đổi tại NOTE-M13-02/03. | FR-M13-06.04, FR-M13-06.05, FR-M13-06.08, FR-M13-06.11, BR-M13-20, BR-M13-26, BR-M13-27 |

**Tiêu chí nguồn phải bảo toàn:** đối chiếu nguyên nghĩa với luồng/quy tắc, không thay đặc tả bằng danh sách mã.

| Mã | Nội dung đối chiếu |
|---|---|
| FR-M13-06.04 | Khi kết quả tóm tắt đang giữ đủ 24 giờ, hệ thống phải bỏ kết quả đó (BR-M13-27). |
| FR-M13-06.05 | Khi tiêu đề hoặc nội dung chữ của bài thay đổi, hệ thống phải bỏ kết quả tóm tắt đang giữ của bài (BR-M13-27). |



| ID | Yêu cầu/rule nguồn |
|---|---|
| FR-M13-06.01 | Khi có yêu cầu tóm tắt một bài viết mà bài chưa có kết quả tóm tắt đang giữ, hệ thống phải gửi tiêu đề và nội dung chữ của bài tới AI qua FR-M13-01, không gửi tệp đính kèm và bình chọn (BR-M13-28). |
| FR-M13-06.02 | Khi AI trả kết quả tóm tắt, hệ thống phải giữ tạm kết quả đó cho bài trong 24 giờ kể từ lúc tạo (BR-M13-27). |
| FR-M13-06.03 | Khi có yêu cầu tóm tắt một bài đang có kết quả tóm tắt đang giữ, hệ thống phải trả kết quả đó mà không gọi AI, bất kể người yêu cầu là ai (BR-M13-27). |
| FR-M13-06.04 | Khi kết quả tóm tắt đang giữ đủ 24 giờ, hệ thống phải bỏ kết quả đó (BR-M13-27). |
| FR-M13-06.05 | Khi tiêu đề hoặc nội dung chữ của bài thay đổi, hệ thống phải bỏ kết quả tóm tắt đang giữ của bài (BR-M13-27). |
| FR-M13-06.06 | Hệ thống phải dùng thời gian chờ 10 giây cho mỗi lần thử tóm tắt, và chỉ đổi con số này qua một lần triển khai mới (BR-M13-08). |
| FR-M13-06.07 | Nếu lời gọi tóm tắt thất bại sau hai lần thử, hệ thống phải không giữ kết quả nào và báo thất bại cho FR-M13-07 (BR-M13-10). |
| FR-M13-06.08 | Hệ thống phải không tạo tóm tắt tự động và không giữ tóm tắt quá thời gian giữ tạm (BR-M13-20). |
| FR-M13-06.09 | Hệ thống phải không tạo tóm tắt cho luồng bình luận (BR-M13-20). |
| FR-M13-06.10 | Hệ thống phải không áp giới hạn tần suất riêng cho yêu cầu tóm tắt (BR-M13-19). |
| FR-M13-06.11 | Hệ thống phải không đưa bài vào hàng chờ tạo bù cho tóm tắt (BR-M13-26). |
| FR-M13-07.01 | Ở nơi công tắc AI tổng bật, khi một người dùng đã đăng nhập bấm "Tóm tắt" trên một bài viết mà họ xem được, hệ thống phải hiển thị tóm tắt của bài lấy từ FR-M13-06 (BR-M13-20). |
| FR-M13-07.02 | Hệ thống phải chỉ hiển thị nút "Tóm tắt" trên bài viết có tiêu đề cộng nội dung chữ từ 300 từ trở lên (BR-M13-20). |
| FR-M13-07.03 | Nếu Guest bấm "Tóm tắt", hệ thống phải không tạo tóm tắt và hiển thị thông báo yêu cầu đăng nhập để sử dụng tính năng. |
| FR-M13-07.04 | Khi hiển thị tóm tắt, hệ thống phải hiển thị kèm ghi chú "Tóm tắt chưa bao gồm nội dung tệp đính kèm" (BR-M13-28). |
| FR-M13-07.05 | Nếu lời gọi tóm tắt thất bại, hệ thống phải hiển thị thông báo hệ thống đang bận, vui lòng thử lại sau, và vẫn cho đọc bài bình thường (BR-M13-10). |
| FR-M13-07.06 | Trong khi công tắc AI tổng tắt, hệ thống phải vẫn hiển thị nút "Tóm tắt" trên bài viết từ 300 từ. |
| FR-M13-07.07 | Khi người dùng bấm "Tóm tắt" trong lúc công tắc AI tổng tắt, hệ thống phải hiển thị ngay thông báo hệ thống đang bận mà không gọi AI (BR-M13-06). |
| FR-M13-07.08 | Hệ thống phải hiển thị bài viết đầy đủ dù tóm tắt chưa được yêu cầu, đang chờ AI hay thất bại. |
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

- IMP-01: Cachehit người khác dùng chung giữ createdAt; master OFF dù cachehit vẫn bận và 0 provider.
- IMP-02: 299 từkhônggenerate,300 được; Guest không cache/privatepayload; disclaimerluônhiện, full post giữ trong loading/error.
- IMP-03: Đúng 24 hmiss; title/bodyeditinvalidate, Tag/poll/files-only không invalidate; ABA text tăng version.
- IMP-04: Hai instance cachemiss chỉ một row/post, managed existing update không constructor helper throw.
- IMP-05: Staleproviderresult/quyền đổi/flag đổi không public old output; fail-safe proposal giữ GAP để review.
- IMP-06: DB failure store không 200 success; noAiDecisionLog, noautomaticgeneration/backfill/summaryquota.
- IMP-BOUNDARY: spy owner ports/DAO xác nhận AI không query foreign repository, không giữ transaction qua outbound và không sửa cờ khi lỗi provider.
- IMP-CONCURRENCY: fake Clock/provider và transaction failure để kiểm cancellation, stale version, duplicate finish/log; không dùng sleep thực trong unit test. Integration PostgreSQL phải kiểm FK/unique/locking, không suy từ diagram.

## 11. Quyết định mở

| GAP-SC-M13-001 | NOTE-M13-01 / FR-M13-01.04, FR-M13-02.04, FR-M13-02.05, FR-M13-02.06, FR-M13-02.07, BR-M13-08, BR-M13-12 | Đầu ra AI thiếu điểm, sai kiểu/range, vector/Topic/tóm tắt sai hợp đồng hoặc transport thành công nhưng raw chưa dùng được. | SC001–006 và AUT001/002/003. Chưa có hợp đồng phân loại lỗi, retry và logstatus của dữ liệu bất thường. | yes | open | - |

| GAP-SC-M13-002 | NOTE-M13-02 / FR-M13-03.02, FR-M13-03.03, FR-M13-06.02, BR-M13-26, BR-M13-27 | Sửa bài trong lúc tạo embedding/tóm tắt, hai cache miss đồng thời, cách dùng vector cũ khi bản hiện tại còn thiếu. | AUT001/002/004, SC004/006. Cần quyết định công bố kết quả theo nội dung và xử lý tranh chấp. | yes | open | - |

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
| [docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop--dark.dc.html) | `69d1bc081f4b560f7a754b04ce25b77f9b26a4d76af5686f000872e5403b645a` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--default--desktop.dc.html) | `366049257f56854330068621b1935ba2abf6d46198370593f7939671e262bb21` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M13-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--error--desktop.dc.html) | `c0e0dfa35589329850154e20090ea13a532512c06692780a0050810d8b618a04` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M13-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--guest--desktop.dc.html) | `b865116b0123d5b2ede0fe25f5692e294c8851bfe42bad43d4320d761ea4492b` |
| [docs/resources/design/canvas/giao-dien/project/SCR-M13-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M13-01--loading--desktop.dc.html) | `501bff3d8235ed9a7429a1638a7d62fe18b69d9e6c84e12925046582424a327f` |
| [docs/specs/design/screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md) | `61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539` |
| [docs/specs/design/handoff/routes.md](../../../../../../../docs/specs/design/handoff/routes.md) | `aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5` |
| [docs/specs/design/handoff/UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md) | `3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071` |
| [docs/specs/design/DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md) | `44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2` |

## Mapping chuẩn với Post summarize-post

Public `SummaryView` phải giữ đúng contract Post: `{postId,summary,createdAt,expiresAt,textVersion,disclaimer}`. `summary` lấy từ entity `PostSummary.content`; `textVersion` lấy `PostSummary.sourceTextVersion`. Không đổi field public thành content và làm FE cũ đọc undefined. `SummaryComputation.content` là giá trị nội bộ, mapper chuyển sang summary ở response.

Delta cache schema thống nhất với Post là `sourceTextVersion`/`source_text_version`, còn snapshot/request vẫn gọi textVersion. Predicate cache `source_text_version=:snapshotTextVersion`; methods nhận tham số textVersion không có nghĩa tên cột cũng text_version. Constructor thực vẫn3 args; mutator mới gán sourceTextVersion cho row mới. HTTP below300 dùng422 theo Post design; các status khác giữ nguyên200/401/403/404/409/503.

Chính sách word count/normalize còn phụ thuộc `DR-POST-TEXT-NORMALIZATION` trong tài liệu Post; AI không đóng quyết định này bằng tokenizer riêng. Title/plainBody do Post owner cung cấp. Không thay đổi file nguồn/caller đã có trong lượt này.
