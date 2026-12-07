# Đổi Topic và Tag trên bài người khác — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M05-009: Mod/Admin currentcontext →manualclassificationedit→requiredlog→commit. Không sửa bài đầy đủ thayPost, không gửinoticeauthor/ghiRevision.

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
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md)
- [AdminEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java)
- [ModerationEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/audit/ModerationEntry.java)
- [ModerationLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| TopicMultiSelect | in/out/sub | Local1–3 IDs→currentlivevalidation |
| TagInput/hiddenexistingIDs | in/out/sub | TagEditPatch→sameclassificationengine |
| ReasonTextArea | in | Optionalusertext→auditbuilder theo DRkhôngfakevalue |
| Hủy/Lưu | sub/out | Cancelnowrite; PUTfreshgrant→audit→committedclassification |

### SC-M05-009 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-003 | Mod Mai yêu cầu đổi phân loại P540 của Lan. | P540.Topic={Tin học}; Tag={bayes}; Mai khác tác giả | M2 | FR-M05-11.01, FR-M05-11.02 |
| M2 | SYSTEM | Hệ thống kiểm quyền điều phối và trạng thái bài, trả phân loại/danh mục hiện tại; không cung cấp AI gợi ý trên bài người khác, không mở quyền sửa nội dung bài. | Topic={Tin học}; Tag={bayes}; danh mục D-CAT, D-TAG | M3 | FR-M05-11.04, FR-M05-02.21, FR-M03-11.04, FR-M03-11.07 |
| M3 | ACT-003 | Mod Mai bỏ Tin học, chọn Toán học, thay #bayes bằng #XácSuất và lưu. | Topic cuối={Toán học}; Tag cuối={XácSuất}; lý do tùy chọn=Điều chỉnh phân loại | M4 | FR-M05-11.01, FR-M05-11.02 |
| M4 | SYSTEM | Hệ thống kiểm Topic 1–3 thuộc danh mục, Tag 0–5 đúng tên/chuẩn hóa/trạng thái, dùng lại hoặc tạo Tag theo tập vừa gửi; lưu và trả đúng phân loại cuối. Ghi log kiểm duyệt, không gửi thông báo cho tác giả, không ghi lần đổi này vào lịch sử sửa công khai; không dùng AI. | Đường chuẩn P540.Topic={Toán học}; Tag={xácsuất}; khi nhập lại từ nhánh dùng chính tập Topic/Tag/lý do của bước gửi gần nhất. Log Mai/đổi phân loại/P540/lý do nếu có/10:25+07; title/body/tệp giữ nguyên | END:SUCCESS | FR-M05-11.01, FR-M05-11.02, FR-M05-11.05, FR-M05-11.06, FR-M05-11.07, FR-M05-02.21, FR-M05-01.01, FR-M05-01.02, FR-M05-01.03, FR-M05-01.04, FR-M05-01.05, FR-M05-01.07, FR-M05-01.09, FR-M05-01.10, BR-M05-03, BR-M05-04, FR-M05-03.01, FR-M05-03.02, FR-M05-03.03, FR-M05-03.04, FR-M05-03.05, FR-M05-03.06, FR-M05-03.07, FR-M05-03.08, FR-M05-03.09, FR-M05-03.14, BR-M05-20, BR-M05-21, BR-M05-22, BR-M05-23, BR-M05-24, BR-M05-26, FR-M08-16.02, FR-M03-11.05, FR-M03-11.06 |

## 3. Client: composition, typed state và lớp

SCR-M05-05 nằm trongPostDetailPage ownerPost; tên bài/tác giả từ currentauthorizedcontext, không thêm PostDetail giả. Dialog có “Chủ đề (1–3)”, “Tag (tối đa5)”, “Ghi chú cho nhật ký (không bắt buộc)”, “Hủy”, “Lưu”. Không nút AI trong context bài người khác. GETmodclassification là bổ sung editorread/context endpoint, khôngpublicauthority; nếu Post edit projection đã có thì reuse. Omittedfieldgiữcurrent, topics[]invalid, tagPatch explicitallremove có thể0Tag. HiddenTagIDs giữ riêng không tự bỏ chỉ vì không render. Reason giữ draft khierrors; blankvalidUXnhưng currentcommonvalidation phải sửa theoDR. Pendinglockcontrols, cancelnowrite/focusreturn, nooptimisticcommit.

```mermaid
classDiagram
    direction TB
    namespace View {
      class ChangeClassificationDialog {
        +topicSelect TopicMultiSelect
        +tagInput TagInput
        +reasonInput TextArea
        +saveButton Button
        +cancelButton Button
        +postId number
        -topicIds IdSet
        -tagPatch TagEditPatch
        -retainedDisabledTagIds IdSet
        -original ClassificationEditorModel
        -reason string
        -model ClassificationEditorModel nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +loadEditContext(input) Promise~void~
        +changeClassification(input) Promise~void~
      }
    }
    namespace API {
      class TopicApi {
        +loadEditContext(input) Promise~ClassificationEditorModel~
        +changeClassification(input) Promise~ClassificationReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class ClassificationEditorModel {
        +topicIds IdSet
        +activeTags TagRefList
        +retainedDisabledTagIds IdSet
        +inactiveTagText stringList
      }
    }
    ChangeClassificationDialog --> TopicApi
    TopicApi --> SharedApi
    ChangeClassificationDialog --> ClassificationEditorModel
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M05-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-05--default--desktop--dark.dc.html): 51controls; labels: “”, “”, “”, “”, “”, “Hủy”, “Lưu”.
- [SCR-M05-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-05--default--desktop.dc.html): 51controls; labels: “”, “”, “”, “”, “”, “Hủy”, “Lưu”.
- [SCR-M05-05--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-05--validation--desktop.dc.html): 50controls; labels: “Trả lời”, “”, “”, “”, “”, “Hủy”, “Lưu”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class ModPostController {
        +classification(actor,id) ApiResponse~ClassificationEditorModel~
        +change(actor,id,input) ApiResponse~ClassificationReceipt~
      }
    }
    namespace Service {
      class ClassificationService {
        <<interface>>
        +getForEditor(context) ClassificationEditorModel
        +assignToPost(context,topicIds,tagPatch) ClassificationOutcome
      }
      class ClassificationServiceImpl {
        +getForEditor(context) ClassificationEditorModel
        +assignToPost(context,topicIds,tagPatch) ClassificationOutcome
      }
    }
    namespace Repository {
      class TopicRepository {
        +findLiveReferences(ids) TopicList
      }
      class PostTopicRepository {
        +findByPost(postId) PostTopicList
        +replaceDiff(context,ids) void
      }
      class PostTagRepository {
        +findByPost(postId) PostTagList
        +replaceDiff(context,patch) void
      }
      class TagRepository {
        +resolveLocked(names) TagList
      }
    }
    namespace Entities {
      class Topic {
        +id Long
        +name String
        +deletedAt Instant nullable
        +Topic(name,deletedAt)
      }
      class Tag {
        +id Long
        +name String
        +status TagStatus
        +createdAt Instant
        +Tag(name,status,createdAt)
      }
      class PostTopic {
        +id Long
        +topic Topic required
        +post Post required
        +PostTopic(topic,post)
      }
      class PostTag {
        +id Long
        +tag Tag required
        +post Post required
        +PostTag(tag,post)
      }
      class Post {
        +id Long
        +inactiveTagText stringList proposed
      }
    }
    namespace OwnerContracts {
      class ClassificationModerationWorkflow {
        +read(actor,id) ClassificationEditorModel
        +change(actor,id,input) ClassificationReceipt
      }
      class UserAccessService {
        +lockModerator(proof) ActorReference
      }
      class PostClassificationService {
        +lockForModerator(actor,id) ClassificationWriteContext
        +persistInactiveTagText(context,text) void
      }
      class ClassificationMutationGuard {
        +tryShared() void
      }
      class AuditCommandService {
        +moderation(entry) void
        +admin(entry) void
      }
      class AuditEntryMapper {
        +moderation(actor,post,reason) ModerationEntry
        +admin(actor,post,reason) AdminEntry
      }
    }
    ModPostController --> ClassificationService
    ClassificationServiceImpl ..|> ClassificationService
    ClassificationServiceImpl --> TopicRepository
    ClassificationServiceImpl --> PostTopicRepository
    ClassificationServiceImpl --> PostTagRepository
    ClassificationServiceImpl --> TagRepository
    ModPostController --> ClassificationModerationWorkflow
    ClassificationModerationWorkflow --> UserAccessService
    ClassificationModerationWorkflow --> PostClassificationService
    ClassificationModerationWorkflow --> ClassificationMutationGuard
    ClassificationModerationWorkflow --> ClassificationService
    ClassificationModerationWorkflow --> AuditCommandService
    ClassificationModerationWorkflow --> AuditEntryMapper
    PostTopic "0..*" --> "1" Topic
    PostTag "0..*" --> "1" Tag
    PostTopic "0..*" --> "1" Post
    PostTag "0..*" --> "1" Post
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

GET `/api/v1/mod/posts/{id}/classification` proposedprotectededitorread; PUT cùng path `{topicIds?:number[],tagPatch?:TagEditPatch,reason?:string}` theo ARCH existingPUTtopicIds/tags contract cần bổ sung delta field. Missingfieldpreserve, emptytopics400, emptyTagpatchremoveall được phép; ít nhất1field thay đổi hoặc no-optechnicalpolicyreviewNOTE05. `{changed:boolean,classification:ClassificationEditorModel}`200aftercommit.400validation,401guest/session,403role/context,404missing,409changedstate/version/busy,503owner/DB/audit. Actorrolefromprincipal, targetauthornotrequestauthority.

Topicservice implementation tái sử dụng [assign-topic-to-own-post](../assign-topic-to-own-post/design.md) và [assign-freeform-tags](../assign-freeform-tags/design.md), không thirdengine. Own repositories chỉ8topic tables, Postgrant/fieldwritequaowner, HTTPcontrollerPost/Workflow tránh Topic→Postdependencycycle. NoTopicrename/noCommentclassification, no AIforModeditingothers.

### Tag rules và dữ liệu disabled phải giữ

TagNames.normalize: bỏ một ký tự `#` trình bày ở ranh giới UI, `toLowerCase(Locale.ROOT)` giữ dấu, không unaccent/trim bên trong/bỏ dấu cách/punctuation để biến invalid thành valid. Technical Unicode contract: đếm codepoints sau lowercase, regex `[\p{L}\p{Nd}_]+` và ít nhất một Letter,1..30codepoints; decomposed combining mark không tự NFC hóa vì nguồn chỉ lowercase, cần kiểm fixture Unicode khi duyệt. Dedup normalized names trước tính5; raw name không phải SQLpattern. Lowercase của FE chỉ preview, BE authoritative. Không max5 rawduplicatearray thành reject giả; giới hạn payloadtransport chống abuse riêng.

Existing disabled liên kết cũ **khác** rawname mới được nhập trong lúc disabled. `ClassificationReadModel{activeTags:[{id,name}],retainedDisabledTagIds:number[],inactiveTagText:string[]}` internal own-author/mod view giữ IDs hidden để không xóa do UI chỉ thấy active. `TagEditPatch{keepExistingTagIds:number[],removeExistingTagIds:number[],addNames:string[]}` là proposal transportdelta khi sửa: mọi ID phải đang thuộc Post, keep/remove không giao nhau và patch phải account mọi existinglink. Unchangedfield=preserve. Disabledexisting chỉ xóa nếu commandremoveexplicit; nhập lại tên disabled không tự addlink. Tổng existingkept(active+disabled)+newactive ≤5; plain text names disablednew là text không PostTag, vẫn hạn mức5tokeninput theo technicalcontract cần review biên source không chốt distincttext+hidden interplay.

`Post.inactiveTagText` **chưa có sourceentity** dù ARCH yêu cầu. Topic trả `ClassificationOutcome{classification, inactiveTagText}` cho Postowner.persistInactiveTagText trong cùng transaction; không TopicSQL posts. Text giữ qua enable, không tự link thành Tag. Không chèn vào Richtextbody hoặc đoán vị trí văn bản trong bài. Đề xuất Post field List<String> JSON/array theo stack/handoff được chốt chung, render vùngtextsafe trongclassificationlabels. Giữ source schema gap `DR-TOPIC-INACTIVE-TEXT` trước gen các nhánh disablednew.

Tag row constructor `(name,TagStatus.ACTIVE,now)`3args, không createdBy. `TagRepository.insertIfAbsentNormalized` own atomicupsert hoặc serialized keylock, **không catch uniqueexception rồi tiếp tục transactionrollbackonly**. Sau upsert đọc row currentstatus dưới share/writeprotocol; Tagdisable/enable và assign tranh chấp dùng cùng rowlock. ExistingTag không active không bypass bằng tạo mới name khác hoa. PostTag `(tagRef,postRef)`2args, unique(post,tag), chỉ new links đượcconstruct; deletediff chỉ explicitremoved, no harddeleteTag.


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

1. DialogreadcurrentPostgrant+classification, closereadtx; userediting không giữ DB locks. UpdatePUTfreshrole/Poststate underlock, no authoritybystaleUI.
2. Mergeprovidedfields onto fullcurrentclassification internally, validateallconstraints trướcwrites. OmittedTagfieldgiữdisabledexisting; providedTagdeltaexplicitremove, không countvisibleonly.
3. Sameassignengine tạo/reuselinks/Tags, returninactiveText cho Postownerpersist, title/body/files/versionmarker không tự đổi chỉ vì classification command. Giữ noRevision/noNotice/noAI/nofeedbackinvariants source.
4. ConstructactualauditDTO, Modmoderation/Admin2entries requiredsamecallertransaction. Blankreasonnhánhsourcechưa chạy được với common hiện có, phải action-specificvalidationfix theoDR, khônghackplaceholder.
5. AlternativefullPosteditreusecode nhanh nhưng dễtạoRevision/rescan/Notification saiFR; chọn narrowclassificationworkflow, giáphảiđồngbộPostgrant và partial tag transport. Delta vs replacementtradeoff như coreTagflow.
6. SourceNOTE05no-oplog/bulkstoragepolicy chưa chốt; đề xuất changed false/no extralognhưng giữ open. Nếu audit2failure rollbackwholeactualchange, không báosuccesschỉvìlabelsđãupdateRAM. Externaltransportnằmngoàiwritetx.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as ChangeClassificationDialog
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Mở dialog có current grant
    U->>P: loadEditContext(input)
    P->>A: loadEditContext(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/mod/posts/id/classification
    S-->>H: ClassificationEditorModel or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: ClassificationEditorModel
    else Lưu phân loại
    U->>P: changeClassification(input)
    P->>A: changeClassification(input)
    A->>H: apiFetch(path,options)
    H->>S: PUT /api/v1/mod/posts/id/classification
    S-->>H: ClassificationReceipt or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: ClassificationReceipt
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Mở dialog có current grant truyền PostId theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Lưu phân loại truyền ModerateClassificationRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

13. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

14. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

15. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

16. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

17. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

18. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

19. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

20. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

21. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải

```mermaid
sequenceDiagram
    autonumber
    participant C as ModPostController
    participant W as ClassificationModerationWorkflow
    participant U as UserAccessService
    participant P as PostClassificationService
    participant G as ClassificationMutationGuard
    participant S as ClassificationServiceImpl
    participant T as TopicRepository
    participant PT as PostTopicRepository
    participant TR as TagRepository
    participant PR as PostTagRepository
    participant M as AuditEntryMapper
    participant A as AuditCommandService
    C->>W: read(actor,id)
    W->>U: lockModerator(proof)
    W->>P: lockForModerator(actor,id)
    W->>S: getForEditor(context)
    S->>PT: findByPost(postId)
    S->>PR: findByPost(postId)
    S-->>W: ClassificationEditorModel
    W-->>C:200 editable projection
    C->>W: change(actor,id,input)
    W->>U: lockModerator(proof)
    W->>P: lockForModerator(actor,id)
    W->>G: tryShared()
    W->>S: assignToPost(context,topicIds,tagPatch)
    S->>T: findLiveReferences(ids)
    S->>TR: resolveLocked(names)
    break Invalid field or owner gate
    S-->>W:400403409 no write
    end
    S->>PT: replaceDiff(context,ids)
    S->>PR: replaceDiff(context,patch)
    S-->>W: ClassificationOutcome
    W->>P: persistInactiveTagText(context,text)
    W->>M: moderation(actor,post,reason)
    M-->>W: ModerationEntry
    W->>A: moderation(entry)
    opt Actor ADMIN
    W->>M: admin(actor,post,reason)
    M-->>W: AdminEntry
    W->>A: admin(entry)
    end
    W-->>C:200 ClassificationReceipt after commit
```

[![Sequence — server-classification-moderation-sequence](diagrams/server-classification-moderation-sequence.svg)](diagrams/server-classification-moderation-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Dialoginitialread riêng, không tựmarkPostrevision hoặc audit read.

2. Read có thể require Moderator không write User, methodcontextgate giữ tên contract; currentMOD/ADMIN, Guest/Userdeny. SourceP540actor khác author.

3. Postowner contextgrant/state/Grouppolicy, chỉ current được sửa. Read-onlyquerygrant variant dùngreadtx, không giữ lock qua thời gianactor nhập.

4. Ownclassificationread có full re ta in ed Disabled IDs cho authorizededitor, no publicleak.

5. Topicrelationships includes currenthiddenTagmetadata qua PostTag query kế.

6. Allownedlinks để editorpreservehidden, khôngchỉgetACTIVErồireplaceall.

7. Map safe labels +retained IDs, Postinfođãđượcownergrant.

8. HTTP read kết thúc, khônggiữtxđợiuser.

9. RequestPUT mới, role/account/state có thể đổi từ read; neverreusepreviousgrant.

10. Currentrole/session, requiredtxUser→Post, rolelost403/expired401.

11. CurrentPoststate PENDING/DELETED/MOD_HIDDENdenied, contextgrant không vượt quyền private/group theoPostowner.

12. Trycatalogguard để không race merge/delete; busy409rollback trướcwrites.

13. ModeMODERATE_SUBMITTEDmin1max3; omittedtopics/tagfieldpreserveexisting, không fielddefaultempty.

14. CurrentvaliddistinctTopics; missing/retired400, không chọn Khác hoặc dựa vào UI catalog cũ.

15. ReuseTagNames+3argsfactory+unique/currentstatus như assign-freeform-tags. Newdisabled→plaintext; olddisabledkeep.

16. Noauditfinalsuccess/notice/revision, UI draft giữ để sửa. AIrequest trên bài người khác403, có thể chọn manual sau đó.

17. Onlychangedfielddiff ownPostTopic, constructornewPostTopic(topic,post) và repo Save theo coreassignmentseq được dẫn, không full Post edit.

18. OnlyexplicitTagremove/add, constructornewPostTag(tag,post), max5countincludingretaineddisabled.

19. OwnDTOsavedsets/inactiveText, nọ serializedentity graph.

20. ChỉPostownerproposedfield, title/body/attachments/publishstate giữ, khôngrevision/scan/embeddingtrigger.

21. ConstructModerationEntry actualbuilder/optionalreasonpolicyDR trước append, không tạo placeholder lý do.

22. ActionCHANGE_POST_TOPIC_TAG,byAi=false,actor/posttrusted, nullableotherrefs.

23. Requiredappend cho actualchange, không notification auth or/historypublic.

24. ConstructAdminEntry actionCHANGE_POST_TOPIC_TAG,bySystem=false,actor/post/optionalreason.

25. Không coi AdminlogthayModerationlog.

26. Secondrequiredappend samecallertransaction; fail rollback cả first append+classification.

27. Refetchclassification invalidatePostlabels/searchaffectedcards, giữ title/body/tệp; no Notice/email/AI/freshfeedback.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M05-009 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Không còn Topic | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E2 | Có hơn3 Topic | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E3 | Có hơn5 Tag | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E4 | Topic đã bị xóa hoặc không thuộc danh mục | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E5 | Tag dài31 ký tự | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E6 | Tag có ký tự sai | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E7 | Tag không có chữ cái | 400 | Invalidcounts/currentTopic/Tagname, nowrite/auditsuccess; không tựrepairinput. |
| E8 | Mod chỉ đổi Topic, phần không sửa được giữ | 200 after commit | Savedexactfinalfields, unchangedfieldspreserve, auditMod1/Admin2; no notice/revision/AI. |
| E9 | Mod chỉ đổi Tag, phần không sửa được giữ | 200 after commit | Savedexactfinalfields, unchangedfieldspreserve, auditMod1/Admin2; no notice/revision/AI. |
| E10 | Mod bỏ hết Tag, phần không sửa được giữ | 200 after commit | Savedexactfinalfields, unchangedfieldspreserve, auditMod1/Admin2; no notice/revision/AI. |
| E11 | Mod nhập Tag mới chưa có hoặc trùng sau chuẩn hóa | 200 after commit | Savedexactfinalfields, unchangedfieldspreserve, auditMod1/Admin2; no notice/revision/AI. |
| E12 | Mod nhập tên Tag bị vô hiệu hóa | 200 | NewdisabledTag→plaintextnolink; cần PostinactiveTagTextschema, no automaticenable. |
| E13 | Mod thử bấm yêu cầu gợi ý cho bài người khác rồi chọn thủ công | 403 suggestion →200 manualclassification | No AIforothersPost; actor chọn manual rồi gửi command mới, nofreshfeedback. |
| E14 | Phiên hoặc vai trò điều phối không còn hợp lệ khi yêu cầu | 401/403/409 | Currentprivilege/session/Posteditstate denied, no mutation/auditsuccess; initialreadgrantkhôngbypass. |
| E15 | Bài không được phép sửa theo cổng trạng thái M03 | 401/403/409 | Currentprivilege/session/Posteditstate denied, no mutation/auditsuccess; initialreadgrantkhôngbypass. |
| E16 | Bài không được phép sửa theo cổng trạng thái M03 | 401/403/409 | Currentprivilege/session/Posteditstate denied, no mutation/auditsuccess; initialreadgrantkhôngbypass. |
| E17 | Mod chỉ đổi Topic, bài vẫn giữ Tag cũ đang vô hiệu hóa | 200 | Đổi Topic giữ bayes+disabledabc3rdstateexisting, chỉ bayes hiện; no hiddenlinkdrop. |
| E18 | ACT-001 — Guest không có quyền điều phối. Actor khởi tạo ACT-001, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401 | GuestnoMODentry no changes. |
| E19 | ACT-002 — User không phải tác giả đối tượng khi đổi bài không có quyền điều phối. Actor khởi tạo ACT-002, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403/409 | Currentprivilege/session/Posteditstate denied, no mutation/auditsuccess; initialreadgrantkhôngbypass. |
| E20 | ACT-007 — Admin thực hiện cùng chức năng với quyền điều phối kế thừa. Actor khởi tạo ACT-007, END:SUCCESS, dùng hậu điều kiện tương ứng mục 4. | 200 after commit | Savedexactfinalfields, unchangedfieldspreserve, auditMod1/Admin2; no notice/revision/AI. |

### SC-M05-009 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm Topic 1–3 thuộc danh mục, Tag 0–5 đúng tên/chuẩn hóa/trạng thái, dùng lại hoặc tạo Tag theo tập vừa gửi; lưu và trả đúng phân loại cuối. Ghi log kiểm duyệt, không gửi thông báo cho tác giả, không ghi lần đổi này vào lịch sử sửa công khai; không dùng AI. Dữ liệu kết quả theo bước: Đường chuẩn P540.Topic={Toán học}; Tag={xácsuất}; khi nhập lại từ nhánh dùng chính tập Topic/Tag/lý do của bước gửi gần nhất. Log Mai/đổi phân loại/P540/lý do nếu có/10:25+07; title/body/tệp giữ nguyên |
| E1.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Topic=[]; Tag={bayes} |
| E2.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Topic={Toán học, Tin học, Khác, Góc Chill}; Tag={bayes} |
| E3.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Topic={Toán học}; Tag={bayes, xácsuất, đạo_hàm, lớp12, covid19, tag_sáu} |
| E4.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Topic={Vật lý}; Vật lý không có D-CAT |
| E5.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Tag gồm "a" lặp31 lần, không tính# |
| E6.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Tag={node.js}; Topic={Toán học} |
| E7.1 | REJECTED | Hệ thống từ chối tập thay đổi không hợp lệ, không tự đổi Topic Khác/sửa tên Tag để chốt thay actor; không ghi đây là lần đổi phân loại thành công. Dữ liệu kết quả theo bước: Tag={2024}; Topic={Toán học} |
| E8.2 | SUCCESS | Hệ thống áp UC012 cho phần đổi và giữ các phần hiện có hợp lệ, lưu đúng tập cuối; ghi log kiểm duyệt với lý do trống, trả kết quả, không báo tác giả/lịch sử công khai/AI. Dữ liệu kết quả theo bước: P540.Topic={Toán học}; Tag={bayes}; title/body/tệp giữ nguyên |
| E9.2 | SUCCESS | Hệ thống áp UC012 cho phần đổi và giữ các phần hiện có hợp lệ, lưu đúng tập cuối; ghi log kiểm duyệt với lý do trống, trả kết quả, không báo tác giả/lịch sử công khai/AI. Dữ liệu kết quả theo bước: P540.Topic={Tin học}; Tag={xácsuất}; title/body/tệp giữ nguyên |
| E10.2 | SUCCESS | Hệ thống áp UC012 cho phần đổi và giữ các phần hiện có hợp lệ, lưu đúng tập cuối; ghi log kiểm duyệt với lý do trống, trả kết quả, không báo tác giả/lịch sử công khai/AI. Dữ liệu kết quả theo bước: P540.Topic={Tin học}; Tag={}; title/body/tệp giữ nguyên |
| E11.2 | SUCCESS | Hệ thống chuẩn hóa, tạo một Tag bayes2026 hoạt động, không cần duyệt và chỉ gắn một liên kết; lưu phân loại, ghi log kiểm duyệt và trả kết quả. Không báo tác giả/lịch sử công khai/AI. Dữ liệu kết quả theo bước: P540.Topic={Tin học}; Tag={bayes2026}; không lưu người tạo của Tag |
| E12.2 | SUCCESS | Hệ thống giữ phần nhập abc như văn bản, không liên kết mới hoặc tái tạo Tag abc; lưu bayes hợp lệ, ghi log kiểm duyệt và trả kết quả. Không báo tác giả/lịch sử công khai/AI. Dữ liệu kết quả theo bước: P540.Tag={bayes}; phần chữ=#abc; Topic={Tin học} |
| E14.1 | REJECTED | Hệ thống từ chối thao tác cần quyền; không dùng kết quả quyền cũ để tiếp tục. Dữ liệu kết quả theo bước: Snapshot: mất vai trò điều phối hoặc phiên làm mới đã hết30 ngày |
| E15.1 | REJECTED | Hệ thống từ chối đổi phân loại, không dùng vai trò điều phối để vượt cổng trạng thái sửa bài. Dữ liệu kết quả theo bước: P540 Chờ duyệt/Đã xóa/Bị Mod ẩn; các điều kiện quyền khác có thể đạt |
| E16.1 | REJECTED | Hệ thống từ chối đổi phân loại, không dùng vai trò điều phối để vượt cổng trạng thái sửa bài. Dữ liệu kết quả theo bước: P540 Chờ duyệt/Đã xóa/Bị Mod ẩn; các điều kiện quyền khác có thể đạt |
| E17.2 | SUCCESS | Hệ thống kiểm và lưu Topic Toán học, giữ toàn bộ liên kết Tag cũ kể cả abc vô hiệu, chỉ hiện#bayes. Ghi log kiểm duyệt, không thông báo/lịch sử sửa/AI; không dùng việc Tag bị ẩn làm thao tác bỏ liên kết. Dữ liệu kết quả theo bước: P540.Topic={Toán học}; Tag liên kết={bayes, abc}; Tag hiển thị={#bayes} |
| E18.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E19.2 | REJECTED | Hệ thống từ chối, không thay trạng thái Tag hay phân loại bài từ yêu cầu không quyền. Dữ liệu kết quả theo bước: Không ghi kết quả điều phối thành công |
| E20.4 | SUCCESS | Hệ thống kiểm Topic 1–3 thuộc danh mục, Tag 0–5 đúng tên/chuẩn hóa/trạng thái, dùng lại hoặc tạo Tag theo tập vừa gửi; lưu và trả đúng phân loại cuối. Ghi log kiểm duyệt, không gửi thông báo cho tác giả, không ghi lần đổi này vào lịch sử sửa công khai; không dùng AI. Đồng thời ghi thêm một mục nhật ký thao tác Admin riêng, không thay thế nhật ký kiểm duyệt. Dữ liệu kết quả theo bước: Đường chuẩn P540.Topic={Toán học}; Tag={xácsuất}; khi nhập lại từ nhánh dùng chính tập Topic/Tag/lý do của bước gửi gần nhất. Log An/đổi phân loại/P540/lý do nếu có/10:25+07; title/body/tệp giữ nguyên |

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
| IMP-01 | ModonlyTopic/onlyTag/removeallTags | Unchangedpartpreserved, validminmax |
| IMP-02 | WrongUser/Guest/rolelostafteropen | No edit401/403 |
| IMP-03 | PENDING/DELETED/MOD_HIDDENatPUT | Rejectnoclassificationbypass |
| IMP-04 | Topicdeleted/currentTagdisabledafteropen | Freshowner/catalogcheck, no invalidlink |
| IMP-05 | P540existingabcdisabled +Topicchange | abcassociationkept/displayhidden |
| IMP-06 | Modnewabcdisabled | Plaintextno link/newTag/enable |
| IMP-07 | BlankreasonSC009E8/E9/E10 | NeedscommonDTO+entityfix, nofakeplaceholder |
| IMP-08 | Adminlog2appendfail | Rollbackfirstlog+classification |
| IMP-09 | Labels-onlychange | Title/body/files/state/revision/embeddingmarkersunchanged |
| IMP-10 | NoAI/noauthornotice | NooutboundAI/NotificationEmail/bell |
| IMP-11 | Overlappingrequests/409 | Refetchcurrent, no optimistic/automaticmutationretry |

## 11. Quyết định và phụ thuộc cần review

**DR-TOPIC-OPTIONAL-AUDIT-REASON** là mâu thuẫn đã xác minh DTO/entity với FR optional reason. **DR-TOPIC-TAG-EDIT-PATCH**, **DR-TOPIC-INACTIVE-TEXT** sharedvớiPostassignment. NOTE05 no-opauditgiữmở; không tự duyệt source. Fullsourceguards currentrole/Poststate vẫn doowner, khôngmodblanketreadcontextgrant.

Danh sách còn mở: `DR-TOPIC-OPTIONAL-AUDIT-REASON`, `DR-TOPIC-TAG-EDIT-PATCH`, `DR-TOPIC-INACTIVE-TEXT`, `NOTE-M05-05`.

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
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `docs/specs/fr/FR-M10.md` | 3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c |
| `source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java` | 633c2e06f78e2639424ba14f03daef3b35438780f18b6e7cc254ef1659ccd5b8 |
| `source/backend/src/main/java/vn/ishare/common/dto/audit/ModerationEntry.java` | 5c4dad6d3e3381e9874ce153138ebf1eeddba5a215eccd3856df55bc9630a111 |
| `source/backend/src/main/java/vn/ishare/common/entity/ModerationLog.java` | 1d3b38af509b1e34f433708be77abefd7a4e74531347404f68e3ec6b02a17c43 |
