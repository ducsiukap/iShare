# Yêu cầu và xem tóm tắt bài viết — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:summarize-post revision:1 -->

## 1. Hành trình, phạm vi và nguồn

Một output cho SC-M13-006 (request/cache/provider) và AUT-M13-004 (invalidate/expiry). Owner HTTP/FE post, SummaryService/cache/provider thuộc ai TV2; không tóm tắt bình luận.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md)
- [US-M13.md](../../../../../../../docs/specs/us/US-M13.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [PostSummary.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Nút Tóm tắt | sub | requestSummary, chỉ panel pending |
| WordCount title+plainBody | out | >=300 hiện nút, kể cả Guest/AIoff |
| Summary/disclaimer | out | SummaryView với TTL shared24h |
| Text edit/TTL | system | invalidate hoặc evictExpired, không auto-generate |

### SC-M13-006 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An bấm Tóm tắt trên P-SUM. | P-SUM, quyền đọc hợp lệ, D-SUM, T=11/11/2026 10:00+07. | M2 | FR-M13-07.01, FR-M13-07.02 |
| M2 | SYSTEM | Hệ thống mở UC007 kiểm đăng nhập, quyền xem, số từ và tổng Bật. UC006 nhận cache miss, mở UC008 gửi duy nhất tiêu đề/nội dung chữ tới AI thật, chờ tối đa 10 giây. Bài đầy đủ tiếp tục hiển thị. | P-SUM, wordCount=368, cache miss, attempt1. Poll/tệp/ảnh nằm ngoài payload tóm tắt. | M3 | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-07, BR-M13-09 |
| M3 | ACT-006 | Dịch vụ AI trả tóm tắt ở giây 3. | Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. | M4 | FR-M13-06.01, FR-M13-06.02 |
| M4 | SYSTEM | Hệ thống nhận nội dung tóm tắt, giữ một kết quả cho P-SUM trong 24 giờ kể từ thời điểm tạo 11/11/2026 10:00:03+07. Trả tóm tắt kèm ghi chú “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Bài đầy đủ tiếp tục cho đọc theo quyền hiện tại. Loại lời gọi tóm tắt thuộc phạm vi ngoài nhật ký quyết định AI. | summary=Xác định các hệ số, tính biệt thức để xét số nghiệm, áp dụng công thức rồi thế nghiệm vào phương trình ban đầu. Với bài toán thực tế, chọn nghiệm thỏa điều kiện. createdAt=11/11 10:00:03+07, expiresAt=12/11 10:00:03+07. | END:SUCCESS | FR-M13-06.01, FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.06, FR-M13-06.07, FR-M13-06.08, FR-M13-06.09, FR-M13-06.10, FR-M13-06.11, FR-M13-07.01, FR-M13-07.02, FR-M13-07.03, FR-M13-07.04, FR-M13-07.05, FR-M13-07.06, FR-M13-07.07, FR-M13-07.08, BR-M13-06, BR-M13-08, BR-M13-10, BR-M13-19, BR-M13-20, BR-M13-26, BR-M13-27, BR-M13-28, FR-M13-08.05 |

## 3. Thiết kế client: composition, state, API và UML

PostDetailPage chứa PostSummaryPanel, nội dung đầy đủ vẫn đọc được trong khi chờ. Nút hiện khi wordCount>=300 kể cả AI tổng Tắt và Guest. Guest bấm hiển thị yêu cầu đăng nhập; không tự tiếp tục request sau login. Chỉ panel pending, không khóa toàn trang. HTTP timeout của client phải >22 giây cộng overhead để chứa hai attempts10s và delay2s; không dùng default10s rồi tự retry. Ghi chú luôn hiện đúng “Tóm tắt chưa bao gồm nội dung tệp đính kèm”. Khi title/body thay đổi, xóa summary cũ; thay poll/tag/attachment không tự vô hiệu summary. Không dùng response của post/auth epoch cũ. Lỗi bận chỉ ở panel, giữ full article theo quyền hiện tại.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostSummaryPanel {
        +summarizeButton Button
        +summaryText Text
        +disclaimer Text
        +loadingIndicator Status
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view SummaryView
        -summary SummaryView nullable
        -summaryPending boolean
        +load() Promise~void~
        +requestSummary(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +requestSummary(postId,input) Promise~SummaryView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class SummaryView {
        +postId number
        +summary string
        +createdAt string
        +expiresAt string
        +textVersion number
        +disclaimer string
      }
    }
    PostSummaryPanel --> PostApi
    PostApi --> SharedApi
    PostSummaryPanel --> SummaryView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--anonymous--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--banned--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop--dark.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--forbidden--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--group-mod--desktop.dc.html): 45input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--guest--desktop.dc.html): 33input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--long--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--menu-muted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu-muted--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 48input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--not-found--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 49input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--pending--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 38input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected-ai--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--review-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review-deleted--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--tag-disabled--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostSummaryWorkflow ở workflow điều phối PostTextReadService, SummaryService thuộc ai và FeatureFlagService thuộc common. Post cấp snapshot title/plain body/textVersion/wordCount sau quyền đọc. AI sở hữu PostSummaryRepository, provider và cache24h. Provider gọi ngoài transaction/lock. Hai pha read/compute/apply, apply ngắn qua workflow tx khóa Post rồi owner cache để so version và loại kết quả cũ; không giữ User/Post lock22 giây. Tất cả API/method mới là đề xuất trên skeleton ai hiện chỉ có entity.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class PostSummaryController {
        +request(actor,id) ApiResponse~SummaryView~
      }
      class PostSummaryWorkflow {
        +request(actor,id) SummaryView
      }
      class SummaryApplyTx {
        +apply(actor,snapshot,computed) SummaryView
      }
    }
    namespace Service {
      class PostTextReadService {
        +authorizedSnapshot(actor,id) PostTextSnapshot
        +lockAndRecheck(actor,id,version) PostTextSnapshot
      }
      class UserReadAccess {
        +requireCurrent(actor) ActorGrant
      }
      class FeatureFlagService {
        +requireAiMasterEnabled() void
      }
      class SummaryService {
        <<interface>>
        +findValid(postId,version,now) Optional~SummaryView~
        +compute(snapshot) ComputedSummary
        +storeIfCurrent(snapshot,computed) SummaryView
        +invalidate(postId) void
        +evictExpired(now,limit) long
      }
      class SummaryServiceImpl {
        +findValid(postId,version,now) Optional~SummaryView~
        +compute(snapshot) ComputedSummary
        +storeIfCurrent(snapshot,computed) SummaryView
        +invalidate(postId) void
        +evictExpired(now,limit) long
      }
      class SummaryProvider {
        +summarize(title,plainBody,timeout) String
      }
      class SummaryCacheExpiryJob {
        +tick() long
      }
    }
    namespace Repository {
      class PostSummaryRepository {
        +findByPostId(id) Optional~PostSummary~
        +deleteByPostId(id) void
        +save(summary) PostSummary
        +deleteExpired(cutoff,limit) long
      }
    }
    namespace Entity {
      class PostSummary {
        +id Long
        +content String
        +createdAt Instant
        +post Post
        +PostSummary(content,createdAt,post)
        +sourceTextVersion long proposed
      }
    }
    namespace DTO {
      class PostTextSnapshot {
        +postId long
        +title String
        +plainBody String
        +textVersion long
        +wordCount int
      }
      class SummaryView {
        +postId long
        +summary String
        +createdAt Instant
        +expiresAt Instant
        +textVersion long
        +disclaimer String
      }
    }
    PostSummaryController --> PostSummaryWorkflow
    PostSummaryWorkflow --> PostTextReadService
    PostSummaryWorkflow --> UserReadAccess
    PostSummaryWorkflow --> FeatureFlagService
    PostSummaryWorkflow --> SummaryService
    PostSummaryWorkflow --> SummaryApplyTx
    SummaryApplyTx --> PostTextReadService
    SummaryApplyTx --> SummaryService
    SummaryApplyTx --> FeatureFlagService
    SummaryServiceImpl ..|> SummaryService
    SummaryServiceImpl --> SummaryProvider
    SummaryServiceImpl --> PostSummaryRepository
    PostSummaryRepository --> PostSummary
    SummaryCacheExpiryJob --> SummaryService
    PostSummaryWorkflow --> PostTextSnapshot
    SummaryServiceImpl --> SummaryView
    namespace PostMutationOwner {
      class PostTextMutationService {
        +updateTitleOrBody(command) TextChangeOutcome
      }
    }
    SummaryServiceImpl --> FeatureFlagService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type SummaryView={postId:number;summary:string;createdAt:string;expiresAt:string;textVersion:number;disclaimer:'Tóm tắt chưa bao gồm nội dung tệp đính kèm'}
```
POST `/api/v1/posts/{id}/summary`, empty body:200 SummaryView;401 guest;403/404 no-read/missing;422 below300;409 text changed while waiting;503 masteroff/providerfailure. Error bận: “hệ thống đang bận, vui lòng thử lại sau”. Không trả stale-summary fallback. Numeric code/status, no permanent summary row retention.

PostSummary source thực có id/content/createdAt/post, constructor `(content,createdAt,post)`; không source expiresAt/version. TTL derive Instant+Duration.ofHours24, exact expiry invalid. Đề xuất unique postId + sourceTextVersion bigint trên cache, Post.textVersion tăng chỉ khi title/plainBody đổi. Format RichTextDocument → sanitized plain text thống nhất read/embedding, wordCount đề xuất Unicode whitespace tokens bỏ empty (không tính HTML markup/poll/tệp); quy tắc ngôn ngữ chi tiết là DR-POST-TEXT-NORMALIZATION.

Cache validity phải đọc được hiện tại + authenticated + masterON + wordCount>=300 + versionmatch + now<createdAt+24h. Người B dùng result của A không tăng TTL. Public content edit gọi ai.invalidate same tx (workflow) và version increment; poll/tag/attachment-only không invalidation. A→B→A vẫn tăng version, không dùng hash đơn thuần khiến response cũ được nhận lại.

Single-flight local future map(postId,version) giảm duplicate outbound trong một instance; nhiều instance vẫn có thể tính hai lần nhưng Post lock+unique cache quyết định một winner. Đề xuất deployment hiện single process dùng cơ chế này, chưa cần broker/redis. Không quota tóm tắt hoặc lấy topic10/60s áp nhầm. SummaryProvider không ghi AiDecisionLog; operational metrics chỉ timing/error không lưu raw summary vào log audit.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Chỉ theo yêu cầu đã đăng nhập, Post đọc được hiện tại và title+plainBody>=300 từ. Thứ tự: session→read grant→word count→master flag→cache. Tổng Tắt trả bận ngay kể cả cache còn hạn; các công tắc riêng không chặn tóm tắt. Guest bấm chỉ nhắc login.
2. Cache chung mỗi Post, hợp lệ khi đúng textVersion và now<createdAt+24h. Cache hit không gọi AI hoặc gia hạn TTL; kiểm lại quyền/cờ/version trước return. Đúng24h, title/body đổi hoặc dưới300 phải bỏ cache cũ.
3. Miss lấy snapshot rồi đóng transaction trước gọi provider. Chỉ gửi title/plainBody, không poll/tệp/ảnh/comments.10s mỗi attempt, đúng một retry sau2s, SDK retries tắt; hai timeout mất22s. Invalid raw là failure theo đề xuất GAP001, không cache lỗi.
4. Apply proxy transaction ngắn khóa Post, kiểm current quyền/group/flags/version/wordCount. Stale409 hoặc denied, không lưu/trả summary cũ. AI owner lấy concurrent winner còn hạn hoặc delete old+new PostSummary; createdAt theo thời điểm tạo kết quả, không theo lúc click/commit muộn.
5. Workflow edit title/body gọi SummaryService.invalidate cùng transaction với textVersion; metadata-only không invalidate. TTL job chỉ cleanup, không tự generate hoặc backfill. Summary không ghi AiDecisionLog, không quota riêng.
6. UI giữ full article nếu quyền đọc vẫn còn, chỉ panel pending; timeout client phải chứa22s+overhead, không tự replay mutation. Luôn ghi chú Tóm tắt chưa bao gồm nội dung tệp đính kèm, render output như text an toàn.
7. Cache DB thêm query/write nhưng shared và invalidate atomic; memory-only dễ hơn nhưng khó đúng với restart/đa process. Single-flight chỉ giảm phí provider, correctness vẫn dựa Post version/lock và unique cache.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PostSummaryPanel
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Yêu cầu tóm tắt
    U->>P: Yêu cầu tóm tắt
    P->>P: validate and capture EmptyCommand
    P->>API: requestSummary(postId,input)
    API->>H: apiFetch requestSummary
    H->>BE: POST /api/v1/posts/id/summary
    BE-->>H: SummaryView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: SummaryView
    end
    P->>P: finalize pending for live request
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Khởi mở dùng read-post contract để lấy model/allowedActions; không lấy quyền từ role trên FE.

2. Chụp route generation và auth epoch, hủy/loại response cũ khi chuyển trang hoặc tài khoản.

3. Normal read, contextual review nếu flow yêu cầu phải thay bằng endpoint context riêng đã mô tả.

4. Model được BE lọc; chỉ dựng controls khi có quyền, lỗi không đưa dữ liệu cũ lên màn hình.

5. Numeric envelope, đọc scalar view thay JPA entity.

6. Khởi tạo state từ phiên bản/quyền hiện hành; model chỉ giúp UX, command vẫn phải recheck.

7. Actor chủ động thực hiện nhánh Yêu cầu tóm tắt; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng EmptyCommand, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Refresh DTO/cache theo committed state, bỏ stale result; khôi phục focus/aria-live. Không làm mất draft của command khác trên cùng trang.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostSummaryController
    participant W as PostSummaryWorkflow
    participant U as UserReadAccess
    participant P as PostTextReadService
    participant F as FeatureFlagService
    participant S as SummaryServiceImpl
    participant R as PostSummaryRepository
    participant V as SummaryProvider
    participant T as SummaryApplyTx
    participant E as PostSummary
    C->>W: request(actor,id)
    W->>U: requireCurrent(actor)
    W->>P: authorizedSnapshot(actor,id)
    P-->>W: PostTextSnapshot
    W->>F: requireAiMasterEnabled()
    W->>S: findValid(id,textVersion,now)
    S->>R: findByPostId(id)
    R-->>S: Optional PostSummary
    S-->>W: Optional SummaryView
    alt Valid cache
    W->>P: authorizedSnapshot(actor,id)
    W->>F: requireAiMasterEnabled()
    W-->>C:200 existing SummaryView
    else Cache miss
    W->>S: compute(snapshot)
    S->>V: summarize(title,plainBody,10s)
    alt First attempt fails or times out
    S->>S: wait2s and check cancellation
    S->>F: requireAiMasterEnabled()
    S->>V: summarize(same payload,10s)
    end
    V-->>S: usable summary or final failure
    S-->>W: ComputedSummary or503
    W->>T: apply(actor,snapshot,computed)
    T->>P: lockAndRecheck(actor,id,textVersion)
    T->>F: requireAiMasterEnabled()
    T->>S: storeIfCurrent(snapshot,computed)
    S->>R: findByPostId(id)
    opt No valid winner
    S->>R: deleteByPostId(id)
    S->>E: new PostSummary(content,computed.createdAt,postRef)
    S->>R: save(summary)
    end
    T-->>W: committed SummaryView
    W-->>C:200 SummaryView with disclaimer
    end
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. POST tạo cache theo yêu cầu, không tự generate lúc mở bài.

2. Guest401 trước cache/provider; kiểm current sid/status, không nâng staff quyền đọc.

3. M03/M11 normal read grant, projection title/plainBody/version; không gửi hidden/private body nếu thiếu quyền.

4. WordCount theo title+plain body,>=300;299 từ chối422 và FE ẩn nút sau refresh.

5. Tổng Tắt trả503 bận ngay kể cả còn cache; Search/Moderation/Topic không liên quan.

6. Cache key shared per post, không theo requester.

7. Chỉ đọc owner ai repository. expiresAt derived createdAt+24h, exact deadline hết hạn.

8. Check sourceTextVersion; không trả cache khác version hoặc expired.

9. Cache hit không extend TTL, không gọi AI.

10. Recheck current read/version trước response, không dùng cached grant vượt thu hồi.

11. Không trả cache nếu tổng bị tắt trong lúc chờ.

12. Nếu version/eligibility đổi thì409 refresh, không lộ summary cũ.

13. Ngoài DB tx/locks, single-flight per post+version là optimization, không quota.

14. Live provider chỉ title/body text; không poll/ảnh/file/comments/PII. SDK retry tắt.

15. Đúng một retry tuần tự, không retry song song hoặc reset vì network unknown.

16. Nếu cờ Tắt không gửi attempt tiếp; trả bận, không đổi cấu hình hệ thống.

17. Attempt2, maximum timeline0→10→12→22s; late attempt1 không được thắng sau timeout.

18. Invalid/empty/raw hợp đồng chưa chốt thuộc GAP001; đề xuất coi failure, không cache dữ liệu sai.

19. Hai lỗi không giữ kết quả, không log AiDecisionLog và không backfill queue.

20. Proxy tx ngắn, mọi failure trước đây không giữ DBlock.

21. Current session/read/group/version/wordcount; changed409, denied403/404, không trả old summary.

22. Cờ Tắt trước apply không store hoặc return; technical policy ghi GAP003.

23. Post lock serialize publish/edit/apply; owner ai kiểm cache hợp lệ thắng trước đó.

24. Nếu concurrent result đã lưu cùngversion và còn hạn, dùng first result, không extend TTL.

25. Xóa cache cũ trước tạo mới trong same tx, không UPDATE nội dung bản cũ.

26. Constructor source3args, sourceTextVersion là schema bổ sung; createdAt tại actual result creation.

27. Unique postId đề xuất, foreign ref chỉ attach FK, expiresAt không cần column.

28. Store/recheck rollback nếu failure; không chờ provider trong tx.

29. FE render plain sanitized text, không execute markup/provider instruction.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant E as ContentEditWorkflow
    participant P as PostTextMutationService
    participant S as SummaryService
    participant R as PostSummaryRepository
    participant J as SummaryCacheExpiryJob
    E->>P: updateTitleOrBody(command)
    P-->>E: actualTextChanged and newVersion
    opt Actual text changed or wordCount below300
    E->>S: invalidate(postId)
    S->>R: deleteByPostId(postId)
    end
    E->>E: commit text and invalidation
    J->>S: evictExpired(now,limit)
    S->>R: deleteExpired(nowMinus24h,limit)
    R-->>S: removed count
    S-->>J: removed count
```

[![Sequence — invalidation-sequence](diagrams/invalidation-sequence.svg)](diagrams/invalidation-sequence.svg)

<!-- sequence-steps:authored:start -->

1. User/Post guards và rowlock trong content tx của chức năng đại diện.

2. Chỉ title/plainBody đổi; không poll/tag/file-only.

3. AUT004 direct owner call required same tx với content update/version increment.

4. No durable cache cũ sau edit; lỗi delete rollback edit, không eventual event.

5. Không generate mới, request tiếp hợp lệ mới tạo.

6. Chỉ cleanup cache, không generate/backfill summary.

7. Batch bounded predicate createdAt<=cutoff, transaction ngắn.

8. Lazy validity check mỗi request bảo đảm hết24h ngay dù cleanup job chậm.

9. Trả kết quả cleanup qua owner service, không repository trả thẳng workflow job.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M13-006 — nhánh nguồn và hợp đồng kết quả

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

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 200 | Cache hit shared, không AI/không extend TTL. |
| E2 | 503 | Tổng Tắt trước cache, báo bận, full article vẫn đọc. |
| E3 | 200 after regeneration | Đủ24h invalidate, eligible request mới generate. |
| E4 | 200 after regeneration | Title/body đổi invalidates oldcache, currentversion only. |
| E5 | 200 | Retry sau2s thành công, cache24h mới. |
| E6 | 503 | Hai errors, khôngcache, không AIdecisionlog. |
| E7 | 503 | Timeout10+2+10=22s, khôngcache, không khóa full article. |
| E8 | 503 | Error rồitimeout, đúng2attempts. |
| E9 | 503 | Timeout rồierror, đúng2attempts. |
| E10 | 200 | Timeout rồi success, createdAt tại kết quả thật, TTLkhông từclick. |
| E11 | 403/404 | Không read grant trước cache/provider, không leak private summary. |
| E12 | 422 | Current299words invalidateoldcache, FEẩn nút, noAI. |
| E13 | 200 | Đúng300 từ eligible, không dùng >300. |
| E14 | 401 | Guest yêu cầu đăng nhập, khôngcache/provider. |
| E15 | 200 | ADMIN vẫn chỉ theo master; toggles riêngTắt không chặn. |
| E16 | 200 | MODERATOR cũng chỉ theo master, không exemption khỏi read grant. |

### SC-M13-006 — hậu điều kiện cuối nguồn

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

### AUT-M13-004

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M13-004 | Bản tóm tắt đủ 24 giờ, title/body đổi hoặc bài giảm dưới 300 từ | Loại bản đang giữ. Lượt yêu cầu đủ điều kiện tiếp theo mới tạo lại. Mỗi lượt cache hit giữ hạn tính từ lần tạo. D-CACHE thể hiện trước/đúng hạn và sau sửa. Tóm tắt thất bại được loại khỏi tập đang giữ và thuộc phạm vi chỉ tạo theo yêu cầu. | FR-M13-06.02, FR-M13-06.03, FR-M13-06.04, FR-M13-06.05, FR-M13-06.07, FR-M13-06.08, FR-M13-06.11, BR-M13-20, BR-M13-26, BR-M13-27 |

Kiểm kê luồng này: **16nhánh E, 17terminal rows**, 1AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Cache across users + exactTTL | Same result until <24h, exactexpiryregenerate, noTTLextension |
| IMP-02 | Masteroff withcache | 503beforecache/noAI, buttonstillvisible |
| IMP-03 | 299/300 and Guest | 299422/hide,300eligible,Guest401noAI |
| IMP-04 | Payload and disclaimers | Onlytitle/plainbody, notealwayspresent, noAIdecisionlog |
| IMP-05 | All failure combinations | One retryafter2s, perattempt10s, twoTimeout22s,noresult |
| IMP-06 | Concurrentmiss and editABA | Onecachewinner, oldversionresponse409,nooldcache |
| IMP-07 | Read/role/group/master change | Recheck apply/return, no private result |
| IMP-08 | Text vsmetadata edit | Onlytitle/body invalidate sameTx, noauto/backfill |
| IMP-09 | Cachewritefail | No200orpartialcache, content remains readableifallowed |

## 11. Quyết định, source gap, dependency và trade-off

Giữ GAP-SC-M13-001/002/003 về raw không hợp lệ, cạnh tranh/version và cờ/quyền/phản hồi muộn; contract trên đưa ra lựa chọn kỹ thuật cần review, không tự đóng source GAP. DR-POST-TEXT-NORMALIZATION chốt cách rút plain text/đếm từ và dùng chung embedding. DR-POST-AI-VERSION-SCHEMA bổ sung version/claim metadata đồng bộ với rescan/embedding, không khẳng định source hiện có.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `docs/specs/scenarios/M13/SC-M13.md` | aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `source/backend/src/main/java/vn/ishare/ai/entity/PostSummary.java` | 9628112e05325a3c3a5140ecd025b125e62e2c46ea9fb34aff58f8754d7b60af |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 61tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 16E/17terminal và1AUT; 9ca IMP dự kiến. Không có runtime pass được báo.
