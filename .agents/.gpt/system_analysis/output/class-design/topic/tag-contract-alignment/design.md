# Rà ADR và bổ sung contract code cho vô hiệu hóa/kích hoạt Tag — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

Tài liệu bổ sung cho mục rà ADR Tag, **không journey mới**. Giữ nguyên bộ Gemini3file báo cáo, xử lý khác biệt numericenvelope/AuditCommandService/optional lý do/entity/owner và no-op policy.

- [FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md)
- [US-M05.md](../../../../../../../docs/specs/us/US-M05.md)
- [SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/topic/routes.tsx)
- [TopicsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/TopicsPage.tsx)
- [AdminTopicsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/AdminTopicsPage.tsx)
- [ModTagsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/ModTagsPage.tsx)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java)
- [RateLimiter.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/RateLimiter.java)
- [ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java)
- [PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java)
- [PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java)
- [SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java)
- [Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java)
- [Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java)
- [TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java)
- [TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java)
- [analysis-design.md](../../../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable/analysis-design.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable/detail.md)
- [AdminEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java)
- [ModerationEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/audit/ModerationEntry.java)
- [ModerationLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| ModTagTable/filter | in/out/sub | TagService.listModeration includesdisabled authorizedscope |
| Disable/Enableactions | sub/out | Desiredstatuscommands, nottoggle |
| Reason/Confirm/Cancel | in/sub/out | Optionalreason→commonaction-specificpolicy; cancelnowrite |

### SC-M05-007 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-003 | Mod Mai yêu cầu vô hiệu hóa #abc, có thể kèm lý do. | abc hoạt động; P530.Tag={abc, bayes}; lý do giả lập=Ngừng hiển thị trong khủng hoảng | M2 | FR-M05-09.01 |
| M2 | SYSTEM | Hệ thống kiểm quyền Mod/Admin và trạng thái, chuyển abc sang vô hiệu hóa; giữ Tag/liên kết P530, ngừng hiện trong gợi ý, tìm Tag, danh sách, Trending và nhãn bài. Lần nhập mới tên abc chỉ thành văn bản, không liên kết mới. Ghi nhật ký kiểm duyệt rồi trả Tag đã vô hiệu hóa. | abc vô hiệu; P530 liên kết abc vẫn còn nhưng không hiện; P531 nhập#abc chỉ là chữ; log Mai/vô hiệu Tag/abc/lý do đã nhập/10:15+07 | END:SUCCESS | FR-M05-09.01, FR-M05-09.02, FR-M05-09.03, FR-M05-09.07, FR-M05-03.09, FR-M05-04.03, FR-M05-04.05, FR-M05-05.07, BR-M05-26, FR-M08-16.02, FR-M06-03.04 |

### SC-M05-008 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-003 | Mod Mai yêu cầu kích hoạt lại #abc. | abc vô hiệu; P530 có liên kết; P531 chỉ có chữ; lý do tùy chọn=Khủng hoảng đã qua | M2 | FR-M05-10.01 |
| M2 | SYSTEM | Hệ thống kiểm quyền/trạng thái, chuyển abc sang hoạt động; cho hiển thị lại trong gợi ý, danh sách, trên P530 còn liên kết và Trending theo điểm/kỳ tính. Không biến chữ #abc của P531 thành Tag. Ghi log kiểm duyệt và trả Tag hoạt động. | abc hoạt động; P530 hiện#abc; P531 vẫn chỉ chữ; log Mai/kích hoạt Tag/abc/lý do đã nhập/10:20+07; không tạo hạng Trending điểm0 | END:SUCCESS | FR-M05-10.01, FR-M05-10.02, FR-M05-10.03, FR-M05-10.06, FR-M05-05.10, FR-M05-05.14, BR-M05-27, BR-M05-30, BR-M05-31, FR-M08-16.02 |

## 3. Client: composition, typed state và lớp

Bản bổ sung chỉ phục vụ code, tái sử dụng M05-tag-enable-disable analysis/detail/report. SCR-M05-04bảng status/rowactions; dialogreasonoptional, cancelclose/escnowrite, pendingdisableclose theohandoff busy. Enablemodal suyđốixứngtừdisableđượcgắnproposedkhôngsourceartboardriêng. Bảng Mod Tag được phép query disabled, public GETtags không. Confirm target status command không toggle; UI success chỉ sau commit, lỗi giữ reason/dialog, unknown network re fetch trước retry.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ModTagsPage {
        +queryInput SearchField
        +statusFilter Select
        +tagTable DataTable
        +disableButton Button
        +enableButton Button
        +reasonInput TextArea
        +confirmButton Button
        +cancelButton Button
        -tagId number nullable
        -desired ACTIVE_OR_DISABLED
        -reason string
        -dialogOpen boolean
        -model TagView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +listTags(input) Promise~void~
        +disable(input) Promise~void~
        +enable(input) Promise~void~
      }
    }
    namespace API {
      class TopicApi {
        +listTags(input) Promise~ModTagPage~
        +disable(input) Promise~TagView~
        +enable(input) Promise~TagView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class TagView {
        +id number
        +name string
        +status TagStatus
        +changed boolean
      }
    }
    ModTagsPage --> TopicApi
    TopicApi --> SharedApi
    ModTagsPage --> TagView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M05-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--default--desktop--dark.dc.html): 9controls; labels: “M”, “Vô hiệu hóa”, “Vô hiệu hóa”, “Vô hiệu hóa”, “Kích hoạt lại”, “Vô hiệu hóa”, “Vô hiệu hóa”.
- [SCR-M05-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--default--desktop.dc.html): 9controls; labels: “M”, “Vô hiệu hóa”, “Vô hiệu hóa”, “Vô hiệu hóa”, “Kích hoạt lại”, “Vô hiệu hóa”, “Vô hiệu hóa”.
- [SCR-M05-04--disable-busy--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-busy--desktop.dc.html): 13controls; labels: “Vô hiệu hóa”, “Kích hoạt lại”, “Vô hiệu hóa”, “Vô hiệu hóa”, “”, “Hủy”, “Đang vô hiệu hóa…”.
- [SCR-M05-04--disable-dialog--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-dialog--desktop.dc.html): 13controls; labels: “Vô hiệu hóa”, “Kích hoạt lại”, “Vô hiệu hóa”, “Vô hiệu hóa”, “”, “Hủy”, “Vô hiệu hóa”.
- [SCR-M05-04--disable-error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--disable-error--desktop.dc.html): 13controls; labels: “Vô hiệu hóa”, “Kích hoạt lại”, “Vô hiệu hóa”, “Vô hiệu hóa”, “”, “Hủy”, “Vô hiệu hóa”.
- [SCR-M05-04--no-result--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-04--no-result--desktop.dc.html): 3controls; labels: “Tìm Tag”, “”, “M”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class ModTagController {
        +list(actor,input) ApiResponse~ModTagPage~
        +disable(actor,id,reason) ApiResponse~TagView~
        +enable(actor,id,reason) ApiResponse~TagView~
      }
    }
    namespace Service {
      class TagService {
        <<interface>>
        +listModeration(actor,input) ModTagPage
        +setStatus(actor,id,desired,reason) TagView
      }
      class TagServiceImpl {
        +listModeration(actor,input) ModTagPage
        +setStatus(actor,id,desired,reason) TagView
      }
    }
    namespace Repository {
      class TagRepository {
        +pageModeration(query,status,key) TagRows
        +findForUpdate(id) Optional~Tag~
        +flush() void
      }
    }
    namespace Entities {
      class Tag {
        +id Long
        +name String
        +status TagStatus
        +createdAt Instant
        +Tag(name,status,createdAt)
        +setDesiredStatus(desired) boolean
      }
    }
    namespace OwnerContracts {
      class UserAccessService {
        +lockModerator(proof) ActorReference
      }
      class AuditEntryMapper {
        +moderationTag(actor,tag,reason,action) ModerationEntry
        +adminTag(actor,tag,reason,action) AdminEntry
      }
      class AuditCommandService {
        +moderation(entry) void
        +admin(entry) void
      }
      class TagMapper {
        +view(tag,changed) TagView
      }
    }
    ModTagController --> TagService
    TagServiceImpl ..|> TagService
    TagServiceImpl --> TagRepository
    TagServiceImpl --> UserAccessService
    TagServiceImpl --> AuditEntryMapper
    TagServiceImpl --> AuditCommandService
    TagServiceImpl --> TagMapper
    TagRepository --> Tag
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

GET `/api/v1/mod/tags?query=&status=&cursor=` →ModTagPage; POST `/api/v1/mod/tags/{id}/disable|enable` body `{reason?:string}` →200 `{id,name,status,changed}`.400invalidinput,401session,403notModAdmin,404Tagmissing,503DB/auditfailure. Currentrole gatebeforequery/write; sourceoptionalreasonkhôngsửadữliệunhuactor đã nhập.

Tagstatusenum ACTIVE/DISABLED hiện có; constructorTag(name,status,createdAt) chỉcreateTagởassignment, **không new Tag khi đổi status**. findForUpdate hydrateimplicit→setDesiredStatus→managedflush. Đếm/exposepostusageModquery nếu UI cần thì workflow Post owner batch, không Tag Repo JOIN posts; disable/enable khôngđụngPostTag hoặc Postbody.

### Audit optional reason: mâu thuẫn sourcecode đã xác minh

FR-M05 cho lý do tùy chọn; SC009E8/E9/E10 và SC007E2/SC008E3 thành công khi trống. Nhưng source **ModerationEntry constructor** và **ModerationLog constructor** đều reject `reason==null || reason.isBlank()`; DB reason NOTNULL. Không thể gọi common hiện có với lý do trống và tuyên bố luồng đúng; không thêm chuỗi “Không có lý do” giả như actor đã nhập.

Đề xuất **DR-TOPIC-OPTIONAL-AUDIT-REASON**: common adapter maps absentreason→`""`; sửa validation **cả ModerationEntry và ModerationLog** cho phép blank riêng3action `DISABLE_TAG`, `ENABLE_TAG`, `CHANGE_POST_TOPIC_TAG`, giữ nonblank với các action chế tài khác. Không cần DBnullable vì "" vẫn non null; query/FElog hiển thị vắng lý do như dữ liệuabsent, không bịa user text. Phương án nullableString/column cũng hợp nghiệp vụ nhưng rộng schema/callers hơn. Actionwhitelist phải được review commonTV2, có testregression các action còn lại; chưa sửa app code trong lượt này.

`AuditCommandService` thực có `moderation(ModerationEntry)` và `admin(AdminEntry)`, **không `both`**. Mod gọi moderation1entry; Admin gọi moderation+admin2entries trong cùng required caller transaction như technical policy cho actualchanges, failure2nd rollback1st+classification/status. Common không tự đảm bảocombinedatomicity, actor/targets do authorizedcaller cấp. DTO14fieldAdminEntry dùngbuilder `.actionType(...).reason(reasonOrNull).bySystem(false).actorId(uid).postId(id)` hoặc tagId, không dùngparameterkhôngtồntại createdAt/targetTopicName. ModerationEntry builder `.actionType(...).reason(reasonOrEmpty).byAi(false).actorId(uid).postId(id)` hoặc tagId; common gán timestamp bằng Clock khi append, không callerinventDTOtimestampfield.

Source NOTE05 chưa chốt auditno-op/repeat và lỗi storage chung: đề xuất no-opactualunchanged→không log mới, returnchangedfalse; đây là policy cần review, không source đã chốt. Requiredrollback cho actualchanges là lựa chọn transaction đề xuất theoADR, không bổ sung bấtbiếnsourcechoallcallers. Không fire-and-forgetaudit/REQUIRES_NEW tách log khỏi business commit.


### Baseline, owner và phương án kỹ thuật dùng chung

FR-M05 v1.7 Đã chốt; US-M05 Chờ duyệt; SC-M05 v1.5 Đang soạn. FR-M13/US/SC được dẫn theo phần AI; không đổi approval status. ARCH v0.11 và ADR003 ưu tiên hơn detail/report cũ về kỹ thuật. `topic` sở hữu8bảng: topics,tags,post_topics,post_tags,topic_suggestions,suggested_topics,topic_suggestion_feedbacks,chosen_topics. Trending thuộc Discovery, Follow thuộc Interaction, Post text/state/revisions thuộc Post; common sở hữu audit. Topic tầng3 không import PostQueryService/InteractionRepository tầng cao để chạy workflow. Entity FK cross-module không cho phép đọc/SQL xuyên owner.

HTTP JSON `ApiResponse<T>={code:number,message:string,data:T}`, code khớp HTTP, validation `data.errors:[{field,message}]`. Không ProblemDetail/businessCode chuỗi trên wire. DTO/property/endpoint mới được ghi là đề xuất nếu chưa có source; Spring package hiện chủ yếu package-info, entity/helpers và FE PlaceholderPage không là use-case code hoàn chỉnh. JSONack200 cho delete/idempotent commands, không tạo response204rồi parse JSON.

Mutation principal/session/current role/account/consent qua User owner, không bodyactorId. Guest401 với writes, role không đủ403; public catalog cho Guest độc lập quyền đọc một Post. Normal Post grant và điều kiện sửa/nháp/submit thuộc Post/Group. Không bypass bài PENDING/DELETED/MOD_HIDDEN bằng API Topic. Owner caller cung cấp `ClassificationWriteContext` trusted (postRef,authorId,mode,guardedVersion,current relationships/permission) sau lock/check. Mode DRAFT cho0–3Topic; SUBMIT và EDIT_SUBMITTED cho1–3; không lấy boolean submitting=false để cho bài đã gửi0Topic. Grant không phải DTO public hoặc permission token tái dùng giữa request.

Required classification/Post/feedback/audit và merge/delete/Follow cleanup chung workflow transaction trực tiếp; audit common không tự REQUIRES_NEW/both/afterCommit. AI ngoài write transaction/locks, SSE nếu có saucommit. Không eventbus/broker/outbox/@Async, không Flyway. Các delta schema/JPA/unique phải được duyệt/triển khai theo Hibernate update, không tự SQL migration vào code trong lượt thiết kế.

**Protocol catalog lifecycle đề xuất:** `ClassificationMutationGuard.tryShared()` cho assign/save/state-transition/Follow Topic, `tryExclusive()` cho merge/delete, implementation dùng PostgreSQL transaction-scoped advisory key cố định riêng Topic (bindparam, không hashcode JVM). Sau User locks đã preplan và target Post lock nếu có, chỉ **try**, không chờ guard đang bị giữ; thất bại abort toàn transaction trước write, trả409 kèm data.reason=CLASSIFICATION_BUSY và refetch, không retry mutation mù. Merge/delete exclusive rồi Post owner khóa affected post IDs tăng dần; preflight snapshot→recheck set dưới guard, guard mọi writer thay relationship và mọi transition draft→nonDraft. Post đang bị mutation khác giữ lock sẽ hoàn tất hoặc tryShared fail/rollback, không chờ guard vòng ngược. Nếu caller không tham gia protocol thì chưa được bật merge/delete: `existsNonDraft` ngoài transaction không chống race. Transaction scoped guard tự release khi commit/rollback; timeout/deadlock PostgreSQL rollback whole request, không giả partial success.

Merge Follow qua Interaction **UPDATE topic FK +delete duplicates trên own follows**, không insert lại User relations/lateUserwrite locks; Topic không query Follow. Post classification joins do Topic cập nhật own rows; Post owner chỉ cung cấp states/refs/lock/counters context. Preplan mọi User locks tăng dần trước Post; không late User lock sau Post/Topic. Cần acceptance thật với Usercleanup/Follow/Postsubmit/Topicmerge; protocol là technicalproposal, không proof mọi deadlock đã loại.

`Topic.deletedAt` hiện có cho phép tombstone để bỏ khỏi catalog mà giữ SuggestedTopic/ChosenTopic lịch sử; mọi live query/selection dùng deletedAtNULL. Không cascade delete lịch sử gợi ý/feedback. Source `Topic.name unique=true` hiện chưa bảo đảm canonical equivalence hoặc re-add tombstoned name: cần quyết định index/schema ở mục11, không gọi existsByName là đủ chống concurrent create.


### Vị trí lớp và cách bắt đầu gen code

| Nhóm | Package/file đích và trách nhiệm |
|---|---|
| HTTP catalog/admin/tag | `vn.ishare.topic.controller.TopicController`, `AdminTopicController`, `ModTagController`; chỉ parse HTTP, lấy principal và gọi use case |
| HTTP bài viết | `vn.ishare.post.controller.PostController`, `ModPostController`; các route `/posts/**`/`/mod/posts/**` giữ một handler duy nhất |
| Topic nghiệp vụ | Interfaces trong `vn.ishare.topic.service.interfaces`; implementation trong `service.impl`. Classification, catalog, Tag, suggestion là các service riêng như UML |
| Persistence Topic | Repository trong `vn.ishare.topic.repository`; DTO request/response trong `topic.dto.request/response`; mapper trong `topic.mapper`; entity và enum giữ đúng source |
| Điều phối | `vn.ishare.workflow` theo ARCH §5.5: bổ sung service interface/impl của TopicWorkflow, Content integration hoặc Suggestion workflow theo luồng. Package này chưa có trong source hiện tại; không giả đã có các class đó |
| Hợp đồng owner | Post/User/Interaction/AI cung cấp interface thuộc module sở hữu. Các kiểu Context/Receipt ở đây là proposed contracts cần chốt cùng caller, không tạo lớp tổng bao mọi service |
| Frontend | `features/topic/api.ts`, `queries.ts`, `components/*`, thay PlaceholderPage cho Topics/AdminTopics/ModTags. Post editor/detail tiếp nhận Topic components theo props/events và API của đúng owner; không tạo Post page thứ hai |

Trước khi gen phần bị ảnh hưởng: triển khai delta schema/validation được chốt ở mục11, rồi owner ports và queries, service transaction, mapper/DTO, HTTP adapter, FE state/event. Chạy ca IMP tương ứng sau khi có code. Các đoạn SQL mô tả query shape, không phải migration đã được áp dụng hay query đã đo hiệu năng.


## 6. Thực thi, transaction, concurrency và trade-off

1. Reusejourney/sourceSC007/008 và existingSVG ởbộGemini; technical delta đủ gen narrowTagservice/controller/FE. Không viết lại report hoặcnhậncodeoldđãruntimepass.
2. CurrentModrole→Taglock→alreadydesiredno-op hoặc set status→constructactualauditDTO→Modlog/Admin2logs→commit→rowack. Auditreasonblanksourcepaths còn blocked cho tới commonfix, no fakeplaceholder.
3. Disabled làm readpredicates hide Tag ở catalog/autocomplete/search/label/Trending, giữ old links. Newtypeddisabled phảiplaintextviaPostschemaDRởcoreTagassignment. Enable hiện old linked Tag, khôngconvertP531text thành link hoặcrecalculatesnapshotimmediate.
4. No-oppolicy chọnnologextra giảm duplicate audit nhưng source NOTE05chưa chốt; lựachọnlogeveryattempt sẽtăngauditnoise và retrysemantics, không được tự coi đã duyệt. Actualchangeauditrequiredtxrollback là lựa chọn kỹ thuật theoADR.
5. Currentcommonmethod chỉ admin/moderation; managedTag và common repo append join caller transaction, sourcehelpers khôngautorollbackCombined. NeedPostgreSQLrollback khiAdmin2ndappendfail; không gọi AuditService.both method không tồn tại.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as ModTagsPage
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Đọc bảng Tag theo quyền
    U->>P: listTags(input)
    P->>A: listTags(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/tags?query=&status=&cursor=
    S-->>H: ModTagPage or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: ModTagPage
    else Vô hiệu hóa
    U->>P: disable(input)
    P->>A: disable(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/tags/id/disable
    S-->>H: TagView or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: TagView
    else Kích hoạt lại
    U->>P: enable(input)
    P->>A: enable(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/mod/tags/id/enable
    S-->>H: TagView or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: TagView
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Đọc bảng Tag theo quyền truyền ModTagInput theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Vô hiệu hóa truyền TagStateRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

13. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

14. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

15. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

16. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

17. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

18. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

19. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

20. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

21. Control Kích hoạt lại truyền TagStateRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

22. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

23. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

24. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

25. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

26. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

27. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

28. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

29. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

30. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải

```mermaid
sequenceDiagram
    autonumber
    participant C as ModTagController
    participant S as TagServiceImpl
    participant U as UserAccessService
    participant R as TagRepository
    participant E as Tag
    participant M as AuditEntryMapper
    participant A as AuditCommandService
    participant V as TagMapper
    C->>S: setStatus(actor,id,desired,reason)
    S->>U: lockModerator(proof)
    S->>R: findForUpdate(id)
    break Already desired status
    S->>V: view(tag,false)
    S-->>C:200 unchanged TagView
    end
    S->>E: setDesiredStatus(desired)
    S->>M: moderationTag(actor,tag,reason,action)
    M-->>S: ModerationEntry
    S->>A: moderation(entry)
    opt Actor ADMIN
    S->>M: adminTag(actor,tag,reason,action)
    M-->>S: AdminEntry
    S->>A: admin(entry)
    end
    S->>R: flush()
    S->>V: view(tag,true)
    V-->>S: TagView
    S-->>C:200 after commit
```

[![Sequence — server-tag-state-sequence](diagrams/server-tag-state-sequence.svg)](diagrams/server-tag-state-sequence.svg)

<!-- sequence-steps:authored:start -->

1. disable→DISABLED/enable→ACTIVE, không bật/tắt theo current client boolean. Authcurrentbymethod, nãohalfcompletedengine.

2. CurrentroleMod/Admin, actor User lock trước target Tag, noGuest/User; authoritymấtkhôngdùngrolecũ.

3. OnlyownTag, missing404; rowlockcùngTagresolveassignment, không queryPost hoặcDiscoveryrepositories.

4. Idempotentdesiredno-op; đề xuất không log thêm, NOTE05cần review chưa chốt.

5. No associationdeletion/create/notice/revision/Trendingsweep.

6. Domainmethodproposedonlystatus, giữ name/createdAt/PostTaglinks; no harddelete hoặc recreateTag.

7. BuildModerationEntry DISABLE_TAG/ENABLE_TAG,byAi=false; blankreasonneedsDRfixDTO+entity.

8. Trustedactor/tagrefs, rawactorreasonorabsence, no fakeplaceholder.

9. Actualchange1requiredmoderationlog, sourceauditbuildernotAuditService.both.

10. BuildAdminEntry sameaction/bySystemfalse,nullableoptionalreason.

11. Adminlogseparatefrommoderation, trustedscalarrefs.

12. Samecallertransaction2ndrequiredappend; throwobservablerollbackstatus+bothlogs.

13. Write Tag+audits samecommitboundary; provider/networkoutside.

14. Mapid/name/status/changed, khôngcopyinversecollections.

15. UI row action đổi saucommittedstate, old PostTag không mất.

16. Publicactivequeriescậpnhậttheopredicate, no immediateTrendingjob; P531plain text không thành link khienable.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M05-007 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Tag đã bị vô hiệu hóa từ trước | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |
| E2 | Mod không nhập lý do | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |
| E3 | Phiên hoặc vai trò điều phối không còn hợp lệ khi yêu cầu | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E4 | ACT-001 — Guest không có quyền điều phối. Actor khởi tạo ACT-001, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E5 | ACT-002 — User không phải tác giả đối tượng khi đổi bài không có quyền điều phối. Actor khởi tạo ACT-002, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E6 | ACT-007 — Admin thực hiện cùng chức năng với quyền điều phối kế thừa. Actor khởi tạo ACT-007, END:SUCCESS, dùng hậu điều kiện tương ứng mục 4. | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |

### SC-M05-007 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền Mod/Admin và trạng thái, chuyển abc sang vô hiệu hóa; giữ Tag/liên kết P530, ngừng hiện trong gợi ý, tìm Tag, danh sách, Trending và nhãn bài. Lần nhập mới tên abc chỉ thành văn bản, không liên kết mới. Ghi nhật ký kiểm duyệt rồi trả Tag đã vô hiệu hóa. Dữ liệu kết quả theo bước: abc vô hiệu; P530 liên kết abc vẫn còn nhưng không hiện; P531 nhập#abc chỉ là chữ; log Mai/vô hiệu Tag/abc/lý do đã nhập/10:15+07 |
| E1.1 | SUCCESS | Hệ thống giữ abc ở trạng thái vô hiệu hóa, giữ liên kết cũ và trả trạng thái hiện tại; không xóa Tag hay tái tạo Tag khác. Nguồn chưa quy định có thêm log cho yêu cầu không đổi trạng thái. Dữ liệu kết quả theo bước: abc vẫn vô hiệu; P530 liên kết giữ; chưa khẳng định số log tăng |
| E2.2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, vô hiệu hóa abc, giữ liên kết cũ và ngừng hiển thị/gắn mới theo quy tắc; ghi log với lý do trống và trả kết quả. Dữ liệu kết quả theo bước: log Mai/vô hiệu Tag/abc/lý do trống/10:15+07; abc vô hiệu |
| E3.1 | REJECTED | Hệ thống từ chối thao tác cần quyền; không dùng kết quả quyền cũ để tiếp tục. Dữ liệu kết quả theo bước: Snapshot: mất vai trò điều phối hoặc phiên làm mới đã hết30 ngày |
| E4.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E5.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E6.2 | SUCCESS | Hệ thống kiểm quyền Mod/Admin và trạng thái, chuyển abc sang vô hiệu hóa; giữ Tag/liên kết P530, ngừng hiện trong gợi ý, tìm Tag, danh sách, Trending và nhãn bài. Lần nhập mới tên abc chỉ thành văn bản, không liên kết mới. Ghi nhật ký kiểm duyệt rồi trả Tag đã vô hiệu hóa. Đồng thời ghi thêm một mục nhật ký thao tác Admin riêng, không thay thế nhật ký kiểm duyệt. Dữ liệu kết quả theo bước: abc vô hiệu; P530 liên kết abc vẫn còn nhưng không hiện; P531 nhập#abc chỉ là chữ; log An/vô hiệu Tag/abc/lý do đã nhập/10:15+07 |

### SC-M05-008 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Tag đã hoạt động | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |
| E2 | Tag được kích hoạt lại nhưng điểm Trending gần nhất bằng0 hoặc chưa có kỳ tính sau kích hoạt | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |
| E3 | Mod để trống lý do khi kích hoạt lại | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |
| E4 | Phiên hoặc vai trò điều phối không còn hợp lệ khi yêu cầu | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E5 | ACT-001 — Guest không có quyền điều phối. Actor khởi tạo ACT-001, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E6 | ACT-002 — User không phải tác giả đối tượng khi đổi bài không có quyền điều phối. Actor khởi tạo ACT-002, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | CurrentGuest/session401, User/noMod403, no status/auditsuccess. |
| E7 | ACT-007 — Admin thực hiện cùng chức năng với quyền điều phối kế thừa. Actor khởi tạo ACT-007, END:SUCCESS, dùng hậu điều kiện tương ứng mục 4. | 200 | Desiredstatus/oldlinks/plaintext/Trendingsnapshot đúng terminal; no-oplogpolicyNOTE05 chưa đóng; emptyreasonneedsDRfix. |

### SC-M05-008 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, chuyển abc sang hoạt động; cho hiển thị lại trong gợi ý, danh sách, trên P530 còn liên kết và Trending theo điểm/kỳ tính. Không biến chữ #abc của P531 thành Tag. Ghi log kiểm duyệt và trả Tag hoạt động. Dữ liệu kết quả theo bước: abc hoạt động; P530 hiện#abc; P531 vẫn chỉ chữ; log Mai/kích hoạt Tag/abc/lý do đã nhập/10:20+07; không tạo hạng Trending điểm0 |
| E1.1 | SUCCESS | Hệ thống giữ abc hoạt động, trả trạng thái hiện tại; không thêm liên kết P531 từ chữ nhập trước. Không tự quy định log cho lần không đổi trạng thái. Dữ liệu kết quả theo bước: abc hoạt động trước/sau; P531.Tag không có abc |
| E2.1 | SUCCESS | Hệ thống kích hoạt abc, hiện lại danh sách/gợi ý/nhãn liên kết cũ và ghi log; Trending vẫn dùng kỳ gần nhất, chỉ có hạng khi dữ liệu đủ điều kiện cho điểm>0. Không tạo hạng điểm0 hoặc tự chọn chu kỳ mới. Dữ liệu kết quả theo bước: abc hoạt động; P530 hiện#abc; P531 vẫn chữ; kỳ10:00 chưa có hạng abc, kỳ kế trong chu kỳ15–30 phút |
| E3.2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, kích hoạt abc, cho hiển thị liên kết cũ và giữ phần chữ P531; ghi log với lý do trống và trả kết quả. Trending tuân điểm dương/kỳ tính. Dữ liệu kết quả theo bước: abc hoạt động; log Mai/kích hoạt Tag/abc/lý do trống/10:20+07 |
| E4.1 | REJECTED | Hệ thống từ chối thao tác cần quyền; không dùng kết quả quyền cũ để tiếp tục. Dữ liệu kết quả theo bước: Snapshot: mất vai trò điều phối hoặc phiên làm mới đã hết30 ngày |
| E5.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E6.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E7.2 | SUCCESS | Hệ thống kiểm quyền/trạng thái, chuyển abc sang hoạt động; cho hiển thị lại trong gợi ý, danh sách, trên P530 còn liên kết và Trending theo điểm/kỳ tính. Không biến chữ #abc của P531 thành Tag. Ghi log kiểm duyệt và trả Tag hoạt động. Đồng thời ghi thêm một mục nhật ký thao tác Admin riêng, không thay thế nhật ký kiểm duyệt. Dữ liệu kết quả theo bước: abc hoạt động; P530 hiện#abc; P531 vẫn chỉ chữ; log An/kích hoạt Tag/abc/lý do đã nhập/10:20+07; không tạo hạng Trending điểm0 |

### AUT/RULE và NOTE liên quan

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M05-003 | Mod/Admin hoàn tất vô hiệu/kích hoạt Tag hoặc đổi phân loại bài người khác | Ghi người thực hiện, thao tác, đối tượng Tag/bài, lý do nếu có, thời điểm vào log kiểm duyệt M08. Admin có thêm log Admin M10 riêng; không ghi thao tác tác giả thường vào log Admin. Không thông báo tác giả và không ghi lịch sử sửa công khai khi Mod/Admin đổi phân loại bài người khác. Nguồn chỉ chốt giữ trạng thái với yêu cầu bật/tắt lặp, chưa chốt phát sinh log cho lần không đổi trạng thái; không tự thêm audit lần thử bị từ chối/rollback. | FR-M05-09.05, FR-M05-09.07, FR-M05-10.05, FR-M05-10.06, FR-M05-11.05, FR-M05-11.06, FR-M05-11.07, FR-M08-16.02, FR-M10-14.01, FR-M10-14.02, FR-M10-14.03, FR-M10-14.08, FR-M10-14.09 |

RULE áp dụng theo US-M05 và nếu có US-M13, không biến RULE thành job.

| NOTE | Phần chưa chốt/ranh giới | Hướng xử lý nguồn |
|---|---|---|
| TBD-M05-01 | SSR/SEO/preview link công khai hoãn OPEN-006 | Ngoài phạm vi scenario MS1, không tự thêm luồng |
| TBD-M05-02 | View không là tương tác Trending ở MS1 | Không tính view, không tạo bộ đếm mới |
| NOTE-M05-01 | UI hòa giải Topic đã chọn trước khi có gợi ý mới chưa quy định | Không khẳng định tự hợp nhất/thay toàn bộ tập cũ. SC001 ghi tập gợi ý hợp lệ chọn sẵn theo nguồn rồi actor chủ động chốt tập cuối rõ ràng; chi tiết UI vẫn cần thiết kế/chốt nếu ảnh hưởng lựa chọn |
| NOTE-M05-02 | Tag kích hoạt lại và Trending | Vẫn điểm>0/kỳ gần nhất; không tính realtime hoặc tạo hạng điểm0 |
| NOTE-M05-03 | Gộp khác xóa độc lập | Gộp chuyển mọi bài trước bỏ nguồn; xóa độc lập chặn mọi bài ngoài nháp kể cả còn liên kết theo M03 |
| NOTE-M05-04 | Mô tả cũ nói thông báo Topic có bài mới | Áp FR-M07-02.24 hiện hành: không tạo thông báo; vẫn chuyển/bỏ follow đúng nguồn |
| NOTE-M05-05 | Chưa chốt log của yêu cầu lặp không đổi trạng thái và lỗi lưu trữ/transaction | Chỉ ghi giữ trạng thái; không tự cam kết thêm log, retry hoặc rollback. Không dùng khoảng trống này làm cớ cắt ngắn đường có thay đổi thành công |

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Các IMP dưới đây cần PostgreSQL thật cho locks/FK/unique/transaction, browser cho controls/stale response và fake AI cho timeout/retry/log; không gọi provider thật trong lượt tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | SC007/008normal +Adminvariant | Mod1log/Admin2logs, oldPostTagkept |
| IMP-02 | Reasonabsent/blank | CurrentDTO/entityreject→requiresaction-specificfix, nofakevalue |
| IMP-03 | Repeatdesiredstate | Noopchangedfalse; no-oplogpolicyreview |
| IMP-04 | Rolelost/Guest/User | 401/403nowrite |
| IMP-05 | DB/audit2failure | Rollbackrequiredstatus/logs, no successUI |
| IMP-06 | EnableP530vsP531 | Oldlinkreturns, plaintextdoesnotconvert |
| IMP-07 | Trending0/missing snapshot | No fakezeroRank/no immediatejob |
| IMP-08 | Concurrentassign/disable | SameTaglock no newlinkusingstaleACTIVE |

## 11. Quyết định và phụ thuộc cần review

**DR-TOPIC-OPTIONAL-AUDIT-REASON** và **NOTE-M05-05** còn mở, nên chưa đánh dấu mục ADR Tag hoàn tất. DR-TOPIC-INACTIVE-TEXT là dependencyphầnnhậpmớiP531được đặt tại core Tag flow; Tagstatuscommandkhôngsửabodyđểné. Các file báo cáo cũ giữ nguyên, bộ này chỉ bổ sung gen-codecontract.

Danh sách còn mở: `DR-TOPIC-OPTIONAL-AUDIT-REASON`, `NOTE-M05-05`.

Không sửa/duyệt FR/US/SC/ARCH hoặc tự đóng NOTE; user được review một lượt sau khi đủ module.

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 2 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Audit 49 liên kết, SHA256 nguồn và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa compiler/PostgreSQL/browser runtime; user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M05.md` | eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa |
| `docs/specs/us/US-M05.md` | 1068c2ef4dc86d394fdbdc217b04153cfa69ea12ae996ac95a758aba92eac55b |
| `docs/specs/scenarios/M05/SC-M05.md` | 260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764 |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/frontend/src/features/topic/routes.tsx` | 284f3f03d98dc62f737e223da707fc8fc47b0171f176487a266d84defa8ba864 |
| `source/frontend/src/features/topic/pages/TopicsPage.tsx` | 99f7971ee166051c68a63c6f4c98bedd7519aa8fee330ce84e8a4705fa02520b |
| `source/frontend/src/features/topic/pages/AdminTopicsPage.tsx` | f689c165f5373b9026c28fec339928359fc66f5d2ae72118c8d72c02659737b6 |
| `source/frontend/src/features/topic/pages/ModTagsPage.tsx` | 8b59f21dbce5300ea75ea3d352ab262fff785b05bc2ce1566ea01dd17fc7d14b |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java` | 3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/RateLimiter.java` | 036c6f6c3158ba6078e3c8cbb4628b7eed03be89cfc269ec38230d97a255e4cd |
| `source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java` | 79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe |
| `source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java` | cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c |
| `source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java` | 2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36 |
| `source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java` | 72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c |
| `source/backend/src/main/java/vn/ishare/topic/entity/Tag.java` | 81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6 |
| `source/backend/src/main/java/vn/ishare/topic/entity/Topic.java` | 9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java` | 90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58 |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java` | b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c |
| `.agents/.gemini/system_analysis/output/class-design/M05-tag-enable-disable/analysis-design.md` | 936796e698a635a6ee6e68d3c6ec0682d7b514fd5b578f11cd869aa4e881432b |
| `.agents/.gemini/system_analysis/output/class-design/M05-tag-enable-disable/detail.md` | 8801e8c6b0044152ad9d5202450368da3a3eeb66213b8087cdedb0f993421431 |
| `source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java` | 633c2e06f78e2639424ba14f03daef3b35438780f18b6e7cc254ef1659ccd5b8 |
| `source/backend/src/main/java/vn/ishare/common/dto/audit/ModerationEntry.java` | 5c4dad6d3e3381e9874ce153138ebf1eeddba5a215eccd3856df55bc9630a111 |
| `source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java` | 1d3b38af509b1e34f433708be77abefd7a4e74531347404f68e3ec6b02a17c43 |
