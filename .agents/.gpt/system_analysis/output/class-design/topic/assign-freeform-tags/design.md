# Gắn và chốt Tag tự do cho bài — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M05-002: chọn và chốt phân loại trongContentworkflow. Nếu đã có Post design thì giữ publicowner/route/permission và bổ sung Topicimplementationcontract, không viết report.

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
- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [design.md](../../post/mention-in-content/design.md)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| TopicMultiSelect/chip | in/out/sub | LocalTopicIDs→Postcommand→ClassificationService |
| TagInput/removal | in/out/sub | TagEditPatchkeep/remove/add→normalize/currentstatus→PostTagdiff/plaintext |
| SaveDraft/Submit/SaveEdit | sub/out | Postmodeguard→requiredclassification→Postreceipt |
| Suggestion/stalewarning | sub/out | SeparateTopicSuggestionflow, noAIinsidewritetx |

### SC-M05-002 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu gắn Tag cho P503 của mình. | P503 Nháp; Topic={Toán học}; Tag=[]; title/body như D-POST | M2 | FR-M05-03.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên/quyền bài, nhận tập Tag tự do để tác giả nhập; giữ ngữ cảnh Topic hợp lệ. Không dùng AI gợi ý hoặc gắn Tag. | Tag hiện có=[]; D-TAG; tối đa 5; chỉ chữ/số/_; có chữ; ≤30 ký tự | M3 | FR-M05-03.01, FR-M05-03.11, BR-M05-20, BR-M05-22, BR-M05-23 |
| M3 | ACT-002 | Lan nhập #Bayes2026 và #XácSuất rồi gửi bài. | Tên nhập={Bayes2026, XácSuất}; Topic giữ={Toán học} | M4 | FR-M05-03.01 |
| M4 | SYSTEM | Hệ thống chuẩn hóa chỉ hoa thành thường, kiểm tên/độ dài/số lượng, dùng lại xácsuất đã có và tạo bayes2026 chưa có ở trạng thái hoạt động, không duyệt. Lưu hai liên kết Tag cho sự kiện gửi hợp lệ, kiểm Topic hiện có, hiển thị #bayes2026 và #xácsuất; không tạo Tag từ AI. | P503.Tag={bayes2026, xácsuất}; Topic={Toán học}; Tag mới bayes2026: tên/thời điểm09/11/2026 10:00 +07/trạng thái hoạt động, không lưu người tạo; M03 tiếp nhận Chờ duyệt | END:SUCCESS | FR-M05-03.01, FR-M05-03.02, FR-M05-03.03, FR-M05-03.04, FR-M05-03.05, FR-M05-03.06, FR-M05-03.07, FR-M05-03.08, FR-M05-03.09, FR-M05-03.14, BR-M05-20, BR-M05-21, BR-M05-22, BR-M05-23, BR-M05-24, BR-M05-26, FR-M05-01.02, FR-M05-03.11 |

## 3. Client: composition, typed state và lớp

SCR-M03-01 PostWritePage/PostEditPage của PostTV1 chứa TopicMultiSelect/TagInput từ TopicTV2. Chọn/bỏ chip là localstate khôngHTTPclassifymỗi lần. 0–3Topic khi nháp; gửi/sửa đã gửi1–3; Tag0–5. mode và readonly/currentgrant từ Postowner, không đưa boolean submittingfalse làm quyền giảm hạn mức. Guest nhắc đăng nhập, không autosubmit sau login. Đường GETposts/id/edit là bổ sung/handoff theo ownerPosteditor chưa source API riêng được ARCH chốt, không duplicatePostdetail logic. FullPostpayload theo bộ Post, ở đây chỉ typedclassification fields.

TagInput giữ disabled-existingIDs ẩn riêng, không drop khi nhận chỉ active display. Các controlbỏchipdisabled phải explicit theo model/nút“bỏ nhãn đã ngừng” proposed có quyền; server vẫn reject ID không thuộc bài. Gợi ý AI chỉ tác giả, call riêng luồng suggest, không autoonmount/oninput; failure không tự chọn Khác. Dirtygeneration riêng draft/title/text, không lateAIresponseghiđèselection mới. Save/error khôi phục focus và giữ draft; pending không xóa dirtytracking.

Public Post save/submit/edit requests tái sử dụng PostApi của features/post/api.ts; Topic components phát props/events và dùng TopicApi riêng cho catalog. Không tạo bộ write API thứ hai trong features/topic để lưu toàn Post.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostClassificationEditor {
        +topicSelect TopicMultiSelect
        +selectedChips TopicChipList
        +tagInput TagInput
        +removeChip Button
        +saveDraftButton Button
        +submitButton Button
        +saveEditButton Button
        +suggestButton Button
        +staleWarning InlineAlert
        +postId number
        +mode DRAFT_SUBMIT_EDIT
        -topicIds IdSet
        -tagPatch TagEditPatch
        -retainedDisabledTagIds IdSet
        -inactiveTagText stringList
        -suggestionId number nullable
        -textDirty boolean
        -model ClassificationEditorModel nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +loadClassification(input) Promise~void~
        +saveDraft(input) Promise~void~
        +submit(input) Promise~void~
        +saveEdit(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +loadClassification(input) Promise~ClassificationEditorModel~
        +saveDraft(input) Promise~PostWriteReceipt~
        +submit(input) Promise~PostWriteReceipt~
        +saveEdit(input) Promise~PostWriteReceipt~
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
    PostClassificationEditor --> PostApi
    PostApi --> SharedApi
    PostClassificationEditor --> ClassificationEditorModel
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M03-01--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--anonymous--desktop.dc.html): 38controls; labels: “Chọn tệp”, “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “Đăng ẩn danh Người xem thấy “Ẩn danh” thay cho tên bạn. Owner, Group Mod của nhóm và Mod, Admin của iShare vẫn thấy danh tính thật.”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop--dark.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--error--desktop.dc.html): 42controls; labels: “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”, “Thử lại”, “”.
- [SCR-M03-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--long--desktop.dc.html): 60controls; labels: “”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--pending--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Đang gửi…”, “Lưu nháp”.
- [SCR-M03-01--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected--desktop.dc.html): 40controls; labels: “”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi lại”, “Lưu thay đổi”.
- [SCR-M03-01--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected-ai--desktop.dc.html): 41controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi lại”, “Lưu thay đổi”.
- [SCR-M03-01--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--tag-disabled--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-rate-limited--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-rate-limited--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-stale--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-stale--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý lại”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-suggested--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-suggested--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-too-short--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-too-short--desktop.dc.html): 39controls; labels: “”, “Thêm bình chọn”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation--desktop.dc.html): 39controls; labels: “”, “Thêm bình chọn”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation-attach-tag--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-attach-tag--desktop.dc.html): 43controls; labels: “”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation-draft--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-draft--desktop.dc.html): 36controls; labels: “”, “”, “Chọn tệp”, “Thêm bình chọn”, “Gợi ý chủ đề”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--warned--desktop.dc.html): 41controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class PostController {
        +editContext(actor,id) ApiResponse~ClassificationEditorModel~
        +saveDraft(actor,input) ApiResponse~PostWriteReceipt~
        +submit(actor,input) ApiResponse~PostWriteReceipt~
        +saveEdit(actor,input) ApiResponse~PostWriteReceipt~
      }
    }
    namespace Service {
      class ClassificationService {
        <<interface>>
        +assignToPost(context,topicIds,tagPatch) ClassificationOutcome
        +getForEditor(context) ClassificationEditorModel
      }
      class ClassificationServiceImpl {
        +assignToPost(context,topicIds,tagPatch) ClassificationOutcome
        +getForEditor(context) ClassificationEditorModel
      }
    }
    namespace Repository {
      class TopicRepository {
        +findLiveReferences(ids) TopicList
      }
      class PostTopicRepository {
        +findByPost(postId) PostTopicList
        +deleteRemoved(postId,ids) long
        +save(entity) PostTopic
        +flush() void
      }
      class TagRepository {
        +lockByNormalizedNames(names) TagList
        +insertIfAbsentNormalized(candidate) long
      }
      class PostTagRepository {
        +findByPost(postId) PostTagList
        +deleteRemoved(postId,ids) long
        +save(entity) PostTag
        +flush() void
      }
    }
    namespace Entities {
      class Topic {
        +id Long
        +name String
        +deletedAt Instant nullable
        +Topic(name,deletedAt)
      }
      class PostTopic {
        +id Long
        +topic Topic required
        +post Post required
        +PostTopic(topic,post)
      }
      class Tag {
        +id Long
        +name String
        +status TagStatus
        +createdAt Instant
        +Tag(name,status,createdAt)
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
      class ContentWorkflow {
        +write(actor,input) PostWriteReceipt
      }
      class PostService {
        +lockAndAuthorizeEdit(actor,input) ClassificationWriteContext
        +persistInactiveTagText(context,text) void
        +applyWrite(context,input) PostWriteReceipt
      }
      class UserAccessService {
        +lockWriter(proof) ActorReference
      }
      class ClassificationMutationGuard {
        +tryShared() void
      }
      class TagNames {
        +normalize(raw) string
        +validate(names) NormalizedNames
      }
      class TopicSuggestionService {
        +recordFeedback(context,ids,fingerprint,suggestionId) FeedbackReceipt
      }
      class PostContentTextExtractor {
        +fingerprint(title,body) TextFingerprint
      }
      class ClassificationMapper {
        +outcome(context,topics,tags,text) ClassificationOutcome
      }
    }
    PostController --> ClassificationService
    ClassificationServiceImpl ..|> ClassificationService
    ClassificationServiceImpl --> TopicRepository
    ClassificationServiceImpl --> PostTopicRepository
    ClassificationServiceImpl --> TagRepository
    ClassificationServiceImpl --> PostTagRepository
    PostController --> ContentWorkflow
    ContentWorkflow --> UserAccessService
    ContentWorkflow --> PostService
    ContentWorkflow --> ClassificationMutationGuard
    ContentWorkflow --> ClassificationService
    ContentWorkflow --> TopicSuggestionService
    ContentWorkflow --> PostContentTextExtractor
    ClassificationServiceImpl --> TagNames
    ClassificationServiceImpl --> ClassificationMapper
    PostTopic "0..*" --> "1" Topic
    PostTopic "0..*" --> "1" Post
    PostTag "0..*" --> "1" Tag
    PostTag "0..*" --> "1" Post
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

### Command boundaries và typed classification fields

POST `/api/v1/posts` tạo nháp để có PostID trước gợi ý; GET `/api/v1/posts/{id}/edit` proposedauthorizededitorprojection; PUT `/api/v1/posts/{id}` với fullownerPostpayload cho nháp/sửa; POST `/api/v1/posts/{id}/submit` kiểm actual draft và samepayloadclassification. Không publicPOST /topic/assign riêng bypassPost. Nếu bộ Post đã chốt GET edit projection đường khác thì reusechínhrouteowner, không thêm handler cùng method path.

```typescript
type ClassificationFields={topicIds:number[]; tagPatch?:TagEditPatch;
 suggestionId?:number|null; suggestionInvalidated?:boolean}
type TagEditPatch={keepExistingTagIds:number[];removeExistingTagIds:number[];addNames:string[]}
type ClassificationEditorModel={topicIds:number[];activeTags:TagRef[];
 retainedDisabledTagIds:number[];inactiveTagText:string[]}
type ClassificationOutcome={topicIds:number[];activeTags:TagRef[];
 retainedDisabledTagIds:number[];inactiveTagText:string[]}
// PostWriteReceipt/fullPostrequest stay Post owner contracts.
```

200onlyaftercommit;400invalidcounts/currentcatalog/names,401invalidsession,403wrongauthor/account,404missingPost,409currentstate/version/busyguard,503owner/DBfailure. Local4thTopic/6thTagreject không làm các input hợp lệ đã gửi trước đó đượcpersist. TopicIdsasarrayvalidate/dedup, nottrustSetdeserializationdropinputconstraints. Existing tags unchanged nếu fieldomitted; nếu change Tag phải dùng delta modelkhôngreplacechỉactiveUIlist.

ClassificationService.assignToPost là internalservice, `ClassificationWriteContext` từ Post guard,requiredmanagedPostref; không resolvePostRepository trongTopic. SELECTpost_topics/post_tags chỉ PostID thuộc grant, Topic/Tag ownjoins; Tag rows lock trước PostTag apply, topicreferencescurrentlive dướitrysharedcatalog. ValidateallTopic/Tagbeforecreate/write, flushconstraintfailure rollbackwholeworkflow.

### Tag rules và dữ liệu disabled phải giữ

TagNames.normalize: bỏ một ký tự `#` trình bày ở ranh giới UI, `toLowerCase(Locale.ROOT)` giữ dấu, không unaccent/trim bên trong/bỏ dấu cách/punctuation để biến invalid thành valid. Technical Unicode contract: đếm codepoints sau lowercase, regex `[\p{L}\p{Nd}_]+` và ít nhất một Letter,1..30codepoints; decomposed combining mark không tự NFC hóa vì nguồn chỉ lowercase, cần kiểm fixture Unicode khi duyệt. Dedup normalized names trước tính5; raw name không phải SQLpattern. Lowercase của FE chỉ preview, BE authoritative. Không max5 rawduplicatearray thành reject giả; giới hạn payloadtransport chống abuse riêng.

Existing disabled liên kết cũ **khác** rawname mới được nhập trong lúc disabled. `ClassificationReadModel{activeTags:[{id,name}],retainedDisabledTagIds:number[],inactiveTagText:string[]}` internal own-author/mod view giữ IDs hidden để không xóa do UI chỉ thấy active. `TagEditPatch{keepExistingTagIds:number[],removeExistingTagIds:number[],addNames:string[]}` là proposal transportdelta khi sửa: mọi ID phải đang thuộc Post, keep/remove không giao nhau và patch phải account mọi existinglink. Unchangedfield=preserve. Disabledexisting chỉ xóa nếu commandremoveexplicit; nhập lại tên disabled không tự addlink. Tổng existingkept(active+disabled)+newactive ≤5; plain text names disablednew là text không PostTag, vẫn hạn mức5tokeninput theo technicalcontract cần review biên source không chốt distincttext+hidden interplay.

`Post.inactiveTagText` **chưa có sourceentity** dù ARCH yêu cầu. Topic trả `ClassificationOutcome{classification, inactiveTagText}` cho Postowner.persistInactiveTagText trong cùng transaction; không TopicSQL posts. Text giữ qua enable, không tự link thành Tag. Không chèn vào Richtextbody hoặc đoán vị trí văn bản trong bài. Đề xuất Post field List<String> JSON/array theo stack/handoff được chốt chung, render vùngtextsafe trongclassificationlabels. Giữ source schema gap `DR-TOPIC-INACTIVE-TEXT` trước gen các nhánh disablednew.

Tag row constructor `(name,TagStatus.ACTIVE,now)`3args, không createdBy. `TagRepository.insertIfAbsentNormalized` own atomicupsert hoặc serialized keylock, **không catch uniqueexception rồi tiếp tục transactionrollbackonly**. Sau upsert đọc row currentstatus dưới share/writeprotocol; Tagdisable/enable và assign tranh chấp dùng cùng rowlock. ExistingTag không active không bypass bằng tạo mới name khác hoa. PostTag `(tagRef,postRef)`2args, unique(post,tag), chỉ new links đượcconstruct; deletediff chỉ explicitremoved, no harddeleteTag.


Feedback đầy đủ ở [assign-topic-to-own-post](../assign-topic-to-own-post/design.md); sửa Tag không dùng AI/topicfreshfeedback thì không tự recordfeedback. Handoff cùng Content workflow, khôngengineclassificationthứhai.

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

1. Openeditor→Postauthcurrentstate→Topiccatalog+classification readmodel; preserve ownhiddenTagIDs/text. Read không tạo Tag/PostTopic hoặc gợi ý AI.
2. Chip/topic/tag edits local, confirm/save/submit mới transaction. PostcallerUserlocks→Postlock/state/author→trysharedcatalog→Topicvalidatefullpayload/currentTopicrefs/Tagpatch. Modeguards phân biệt DRAFT0–3 và editedsubmitted1–3, statechanged sauopen vẫn reject.
3. Tagcanonicalreuse/upsert+rowlock currentstatus, relationaldiffunique, constructornewlink đúngargorder. Newdisabledtextreturn→Postownerpersist field, giữ existing disabled links và tổng links đã re ta in ed. Wholetext/state/classification/feedbackrequiredwrites cùng commit, không tạoorphanTag nếuPostsubmissionfailed.
4. SUBMIT/EDIT_SUBMITTED freshlatesteligible→feedbackonce; DRAFTsave/invalidmutation/stale/manualnoAI skip, notfailure. ExistingM05EbranchAItraces handoff tới suggest-and-confirm-topic, không service classification tự gọi provider trongwrite tx.
5. Chọn deltaTagpatch tránh xóa hiddenlinks từ filter ed DTO, đổi lại transport/state phức tạp hơn simplefullreplacement. Simple replacementchỉchấpnhậnnếucungcấpđủmọilink và nguồn chốt remove explicit; active only UI không đủ. UUID/clientIDkhôngtựlàpermission.
6. HandoffPostfullwrite có khả năng quét/đặt PENDING/history/embedding theoPostrules; TopickhôngpublishhoặccopyPostengine. SSE/Notification nếu Post actual business outcome yêu cầu doContentworkflow, không eventcho mỗi classificationchip.
7. Current sourceassociationshelperscóthểinitinversecollections; benchmarkSQL, dùngownrepo/projections/batch đểkhônghydratewholeUser/Posthistory. Không đổi id/quyền bằng cách new foreign entity with id.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as PostClassificationEditor
    participant A as PostApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Mở trình soạn có quyền
    U->>P: loadClassification(input)
    P->>A: loadClassification(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/posts/id/edit
    S-->>H: ClassificationEditorModel or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: ClassificationEditorModel
    else Lưu nháp
    U->>P: saveDraft(input)
    P->>A: saveDraft(input)
    A->>H: apiFetch(path,options)
    H->>S: PUT /api/v1/posts/id
    S-->>H: PostWriteReceipt or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: PostWriteReceipt
    else Gửi bài
    U->>P: submit(input)
    P->>A: submit(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/posts/id/submit
    S-->>H: PostWriteReceipt or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: PostWriteReceipt
    else Lưu sửa bài đã gửi
    U->>P: saveEdit(input)
    P->>A: saveEdit(input)
    A->>H: apiFetch(path,options)
    H->>S: PUT /api/v1/posts/id
    S-->>H: PostWriteReceipt or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: PostWriteReceipt
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Mở trình soạn có quyền truyền PostId theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Lưu nháp truyền DraftPostRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

13. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

14. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

15. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

16. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

17. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

18. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

19. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

20. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

21. Control Gửi bài truyền SubmitPostRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

22. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

23. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

24. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

25. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

26. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

27. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

28. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

29. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

30. Control Lưu sửa bài đã gửi truyền EditPostRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

31. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

32. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

33. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

34. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

35. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

36. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

37. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

38. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

39. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải

```mermaid
sequenceDiagram
    autonumber
    participant C as PostController
    participant W as ContentWorkflow
    participant U as UserAccessService
    participant P as PostService
    participant G as ClassificationMutationGuard
    participant S as ClassificationServiceImpl
    participant T as TopicRepository
    participant PT as PostTopicRepository
    participant N as TagNames
    participant R as TagRepository
    participant PR as PostTagRepository
    participant E as PostTopic
    participant TE as Tag
    participant PE as PostTag
    participant M as ClassificationMapper
    C->>W: write(actor,input)
    W->>U: lockWriter(proof)
    W->>P: lockAndAuthorizeEdit(actor,input)
    W->>G: tryShared()
    W->>S: assignToPost(context,topicIds,tagPatch)
    S->>T: findLiveReferences(ids)
    break Invalid classification or lost grant
    S-->>W:400403409 no classification saved
    end
    S->>PT: findByPost(postId)
    S->>N: normalize(raw)
    S->>N: validate(names)
    S->>PR: findByPost(postId)
    S->>R: lockByNormalizedNames(names)
    alt Missing normalized tag
    S->>TE: new Tag(name,ACTIVE,now)
    S->>R: insertIfAbsentNormalized(candidate)
    S->>R: lockByNormalizedNames(names)
    else Existing disabled tag newly typed
    S->>S: keep plain text without new association
    end
    S->>PT: deleteRemoved(postId,ids)
    loop Each new distinct selected topic
    S->>E: new PostTopic(topicRef,postRef)
    S->>PT: save(entity)
    end
    S->>PR: deleteRemoved(postId,ids)
    loop Each new active tag association
    S->>PE: new PostTag(tagRef,postRef)
    S->>PR: save(entity)
    end
    S->>M: outcome(context,topics,tags,text)
    M-->>S: ClassificationOutcome
    S-->>W: ClassificationOutcome
    W->>P: persistInactiveTagText(context,text)
    W->>P: applyWrite(context,input)
    W-->>C:200 PostWriteReceipt after required commit
```

[![Sequence — server-classification-sequence](diagrams/server-classification-sequence.svg)](diagrams/server-classification-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Một routePostwrite theo mode, no Topiccontroller publicassignbypass. PathpostId/body đủ typed, actual fullPostrequest theo ownerdocs.

2. Current session/account/role/restrictions/consent, allplannedUserlocks trước Post. Guest401/denied403 no changes.

3. Postowner lockrow, kiểm author và currentstate/group/lock, modeDRAFT/EDIT/SUBMIT và expectedversion. ORM hydrate implicit; không Topic query foreign Post.

4. Nonblockingcatalogguard sauownerlocks, merge/delete đang chạy→409 rollbackbeforewrite, không đợi vòng ngược.

5. TrustedPostreference+mode từ owner, không FE tự gán is Draft. Requiredtransactionthamgiaworkflow.

6. OwnliveTopics dedupID; max3 và min0DRAFT/min1submitted, deleted/missing400, không fallback Khác.

7. Không createTag/feedback/links trước validatefullpayload; UI giữ draft, cácE sửa/chọnlạireentercommand mới.

8. CurrentPostTopic set, không lấy FEactivechip làm currentDBset.

9. Caseonly giữ dấu, bỏ#UIprefix, không tựdeletepunctuation/space làm valid.

10. 0–5distincteffectivekept+addedlinks;1..30codepoints,Letterrequired,charallowlist. Validate tất cả trước writes.

11. Bao disabledexistingIDs để preserve/deleteexplicit, không query chỉ ACTIVE rồi replaceall.

12. ExistingTag rowlock IDs stable, serial với disable/enable; không dùng staleautocompleteSTATE.

13. Source3args tạo candidate chỉtrongnhánhmissing; khôngtựpersist/createdBy. Nếuconcurrentinsert đã thành công, candidate bị bỏ.

14. Own INSERT ON CONFLICT DO NOTHING trả id/thenreadrow, không repository gọi constructor thêm lần2 hoặc catch rollback only rồicontinue.

15. Re-readwinner/currentstatus dưới Tag row lock trướcattach, disable thắng thì plaintextbranch không new link.

16. ReturninactiveTagText, no duplicateTag/newlink/re-enable; keptoldlink vẫn tồn tại nếu không explicitremove.

17. Onlyrelationshipdiff, không deleteTopic hoặc allPost/entity.

18. Constructor đúng Topic trước Post; onlynewlink, requiredmanagedrefs, oldlinkretained.

19. Unique(post,topic), no repeatedlinkbecausechipduplicate.

20. Onlyexplicitremovedtaglinks, giữ disabled existing khi chỉ sửa Topic hoặc thêm Tag khác.

21. Source2args Tag trước Post, disabled new không vào loop.

22. Unique(post,tag), không creator record hoặc AIforTag.

23. Construct safeclassification +inactiveText, counts không cộng local, no rawJPA graph.

24. Topicids/tagnames/rawtext mapping theo actualsavedsets; fields chưa có schema ghiDR.

25. Không commit service riêng.

26. Postownerwrite proposedfield trongcùngtx, không Topic SQL posts hoặc chèn body HTML.

27. Postowner quản text/state/revision/scan/embeddingmarkers; Topic không khẳng định submit=published. FlowM05fixtureModerationON→PENDING.

28. Commit ack chỉ sau optionalfeedback và mọirequiredsideeffects ởseqfeedback. Nếu DB fail rollbackfullPost+classification+feedback.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M05-002 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Tác giả không muốn gắn Tag hoặc bỏ hết Tag | 200 at committed write | Đúng finalset ở bước actor gần nhất, không tự thay bằng tập chuẩn; currentPostgates và requiredwrites atomic. |
| E2 | Tag thứ sáu; tác giả sửa rồi gửi | 400 tại invalidinput →200 sau actor sửa | No invalidTagpersist; actor chỉnh tập cuối rồi gửi command mới, terminal SUCCESS không nghĩa lần invalid success. |
| E3 | Tên Tag 31 ký tự không tính #; tác giả sửa rồi gửi | 400 tại invalidinput →200 sau actor sửa | No invalidTagpersist; actor chỉnh tập cuối rồi gửi command mới, terminal SUCCESS không nghĩa lần invalid success. |
| E4 | Tên có ký tự không hợp lệ; tác giả sửa rồi gửi | 400 tại invalidinput →200 sau actor sửa | No invalidTagpersist; actor chỉnh tập cuối rồi gửi command mới, terminal SUCCESS không nghĩa lần invalid success. |
| E5 | Tên không có chữ cái; tác giả sửa rồi gửi | 400 tại invalidinput →200 sau actor sửa | No invalidTagpersist; actor chỉnh tập cuối rồi gửi command mới, terminal SUCCESS không nghĩa lần invalid success. |
| E6 | Tác giả nhập cùng tên Tag khác chữ hoa/thường hai lần | 200 at committed write | Đúng finalset ở bước actor gần nhất, không tự thay bằng tập chuẩn; currentPostgates và requiredwrites atomic. |
| E7 | Tên có dấu và không dấu khác nhau, đều hợp lệ | 200 at committed write | Đúng finalset ở bước actor gần nhất, không tự thay bằng tập chuẩn; currentPostgates và requiredwrites atomic. |
| E8 | Tác giả nhập lại #abc đang bị vô hiệu hóa | 200 | abcdisablednew→plaintext/noPostTag, bayes active còn gắn; schemaDR giữ mở. |
| E9 | Tác giả thêm/bỏ Tag khi sửa bài đã gửi | 200 at committed write | Đúng finalset ở bước actor gần nhất, không tự thay bằng tập chuẩn; currentPostgates và requiredwrites atomic. |
| E10 | Cổng gửi M03 không đạt vì Topic hiện có bị xóa hoặc không còn Topic hợp lệ | 400 | Tag valid không thay min Topic, submitrejectednoTag/orphancreate. |
| E11 | User có phiên nhưng đang đổi phân loại bài người khác mà không là Mod/Admin | 403/409 | Wrongauthor/statechanged hoặc forbidden edit no write; Postgatesowner. |
| E12 | User có phiên nhưng đang đổi phân loại bài người khác mà không là Mod/Admin | 403/409 | Wrongauthor/statechanged hoặc forbidden edit no write; Postgatesowner. |
| E13 | Tác giả yêu cầu sửa phân loại bài Chờ duyệt/Đã xóa hoặc Bị Mod ẩn | 403/409 | Wrongauthor/statechanged hoặc forbidden edit no write; Postgatesowner. |
| E14 | Trạng thái bài chuyển sang không cho sửa sau khi đã mở sửa hợp lệ | 403/409 | Wrongauthor/statechanged hoặc forbidden edit no write; Postgatesowner. |
| E15 | Phiên đã hết hiệu lực và không làm mới được tại thời điểm ghi | 401 | No session valid/refreshfailed, noTagwrite. |
| E16 | Sửa Tag khác trong khi bài đang giữ liên kết với Tag bị vô hiệu hóa | 200 | Giữ bayes/disabledabc existing, thêm xácsuất, 3links/2visible; không replacethếhiddenvìUIẩn. |
| E17 | ACT-001 — Guest chưa có phiên thử gắn/đổi Tag. Actor khởi tạo ACT-001, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401 | No session valid/refreshfailed, noTagwrite. |

### SC-M05-002 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống chuẩn hóa chỉ hoa thành thường, kiểm tên/độ dài/số lượng, dùng lại xácsuất đã có và tạo bayes2026 chưa có ở trạng thái hoạt động, không duyệt. Lưu hai liên kết Tag cho sự kiện gửi hợp lệ, kiểm Topic hiện có, hiển thị #bayes2026 và #xácsuất; không tạo Tag từ AI. Dữ liệu kết quả theo bước: P503.Tag={bayes2026, xácsuất}; Topic={Toán học}; Tag mới bayes2026: tên/thời điểm09/11/2026 10:00 +07/trạng thái hoạt động, không lưu người tạo; M03 tiếp nhận Chờ duyệt |
| E1.2 | SUCCESS | Hệ thống kiểm Topic hiện có và chốt tập Tag rỗng hợp lệ cho lần gửi; không bắt nhập Tag hoặc tự gợi ý Tag bằng AI. Dữ liệu kết quả theo bước: P503.Tag=[]; không tạo Tag; M03 tiếp nhận Chờ duyệt |
| E2.4 | SUCCESS | Hệ thống kiểm lại tập cuối, chuẩn hóa, dùng lại/tạo Tag hợp lệ rồi lưu và trả đúng tập Tag đã chốt; Topic vẫn Toán học. Không coi Tag bị từ chối ở bước trước là đã gắn. Dữ liệu kết quả theo bước: P503.Tag={bayes, xácsuất, đạo_hàm, lớp12, covid19} (tên chuẩn hóa không gồm #); hiển thị từng tên kèm #; M03 tiếp nhận Chờ duyệt |
| E3.4 | SUCCESS | Hệ thống kiểm lại tập cuối, chuẩn hóa, dùng lại/tạo Tag hợp lệ rồi lưu và trả đúng tập Tag đã chốt; Topic vẫn Toán học. Không coi Tag bị từ chối ở bước trước là đã gắn. Dữ liệu kết quả theo bước: P503.Tag={aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa} (tên chuẩn hóa không gồm #); hiển thị từng tên kèm #; M03 tiếp nhận Chờ duyệt |
| E4.4 | SUCCESS | Hệ thống kiểm lại tập cuối, chuẩn hóa, dùng lại/tạo Tag hợp lệ rồi lưu và trả đúng tập Tag đã chốt; Topic vẫn Toán học. Không coi Tag bị từ chối ở bước trước là đã gắn. Dữ liệu kết quả theo bước: P503.Tag={xácsuất} (tên chuẩn hóa không gồm #); hiển thị từng tên kèm #; M03 tiếp nhận Chờ duyệt |
| E5.4 | SUCCESS | Hệ thống kiểm lại tập cuối, chuẩn hóa, dùng lại/tạo Tag hợp lệ rồi lưu và trả đúng tập Tag đã chốt; Topic vẫn Toán học. Không coi Tag bị từ chối ở bước trước là đã gắn. Dữ liệu kết quả theo bước: P503.Tag={lớp12} (tên chuẩn hóa không gồm #); hiển thị từng tên kèm #; M03 tiếp nhận Chờ duyệt |
| E6.2 | SUCCESS | Hệ thống chuẩn hóa thành bayes, dùng lại Tag hiện có và chỉ lưu một liên kết; trả #bayes, không tạo Tag hay liên kết thứ hai. Dữ liệu kết quả theo bước: P503.Tag={bayes}; Topic={Toán học}; M03 tiếp nhận Chờ duyệt |
| E7.2 | SUCCESS | Hệ thống giữ dấu, chuẩn hóa hoa thành thường; dùng lại xácsuất và tạo xacsuat hoạt động; lưu hai Tag khác nhau, trả #xácsuất và #xacsuat. Dữ liệu kết quả theo bước: P503.Tag={xácsuất, xacsuat}; không gộp hai tên |
| E8.2 | SUCCESS | Hệ thống giữ phần nhập #abc như văn bản, không tạo Tag hoạt động cùng tên và không thêm liên kết abc; lưu bayes hợp lệ, trả #bayes là Tag và #abc là chữ thường trong phần nhập được hiển thị. Dữ liệu kết quả theo bước: P503.Tag={bayes}; văn bản=#abc; không suy vị trí/lưu trữ văn bản trên HMI |
| E9.4 | SUCCESS | Hệ thống kiểm tối đa 5, tên hợp lệ, chuẩn hóa, dùng lại/tạo Tag cần thiết rồi lưu tập cuối; trả #bayes và #đạo_hàm. Topic không bị thay, không ghi phản hồi gợi ý khi không dùng Topic suggestion. Dữ liệu kết quả theo bước: P504.Tag={bayes, đạo_hàm}; Topic={Toán học} |
| E10.1 | REJECTED | Hệ thống từ chối gửi/chốt phân loại thiếu Topic hợp lệ; có Tag hợp lệ không thay được Topic bắt buộc. Tác giả chọn Topic bằng SC001 trong lần thao tác tiếp theo nếu muốn. Dữ liệu kết quả theo bước: P503.Topic=[] hoặc Toán học đã bị xóa trước gửi; Tag nhập vẫn hợp lệ |
| E11.1 | REJECTED | Hệ thống từ chối; quyền tác giả của User không áp dụng cho bài người khác. Dữ liệu kết quả theo bước: Actor Lan; bài của Minh; Lan không có vai trò điều phối |
| E12.1 | REJECTED | Hệ thống từ chối; quyền tác giả của User không áp dụng cho bài người khác. Dữ liệu kết quả theo bước: Actor Lan; bài của Minh; Lan không có vai trò điều phối |
| E13.2 | REJECTED | Hệ thống áp cổng sửa M03, từ chối yêu cầu; không dùng M05 để vượt điều kiện trạng thái. Dữ liệu kết quả theo bước: Không ghi thay đổi phân loại từ lần yêu cầu này |
| E14.4 | REJECTED | Hệ thống kiểm trạng thái hiện tại, từ chối lưu bản sửa không còn được phép; không dùng quyền lúc mở để vượt trạng thái khi lưu. Dữ liệu kết quả theo bước: Không ghi tập sửa của lần lưu bị từ chối |
| E15.1 | REJECTED | Hệ thống từ chối thao tác cần phiên, yêu cầu đăng nhập lại theo M01; không ghi chốt phân loại từ yêu cầu không có phiên hợp lệ. Dữ liệu kết quả theo bước: Phiên làm mới đã hết30 ngày; không chỉ là phiên truy cập hết1 giờ |
| E16.4 | SUCCESS | Hệ thống kiểm phần thêm, dùng lại xácsuất hoạt động, lưu thêm liên kết và giữ bayes/abc cũ; trả #bayes, #xácsuất, tiếp tục ẩn abc. Không tự bỏ abc chỉ vì không hiển thị. Dữ liệu kết quả theo bước: P504.Tag liên kết={bayes, abc, xácsuất}; 3 liên kết≤5; hiển thị2 Tag; Topic={Toán học} |
| E17.2 | REJECTED | Hệ thống từ chối thao tác phân loại của Guest; không lưu thay đổi hoặc tự đăng nhập giúp. Dữ liệu kết quả theo bước: Không ghi Topic/Tag từ yêu cầu này |

### AUT/RULE và NOTE liên quan

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|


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
| IMP-01 | Submit0/4topics vs DRAFT0/3 | Rejectinvalidsubmit, validDRAFTno feedback |
| IMP-02 | Duplicate/fourthTopicthenfinal | Deduponce, localguardnocommit, savedexactfinal |
| IMP-03 | Topicretiredafteropen | Recheckreject/reload, no fallback Khác |
| IMP-04 | Wrongauthor/Guest/statechanged | Nowrite401/403/409currentgate |
| IMP-05 | Tag5/6;30/31chars;letters/digits/_ | Validateboundary, no partialcreatedTag |
| IMP-06 | Bayes/bayes vs xácsuất/xacsuat | Caseonlydedup, accentsdistinct |
| IMP-07 | Newdisabledabc vs oldlinkedabc | Newplaintextnolink, oldpreservedandcounted |
| IMP-08 | ConcurrentTagcreate/disable | Uniqueandrowprotocol, noduplicateactiveabc |
| IMP-09 | Post/auditrequiredfailure | Rollback Post/Tag/joins/feedback |
| IMP-10 | Two overlappingtabs/lateAI | Generation+currentfingerprint/order, no staleoverwrite |
| IMP-11 | Freshsuggestionkeepall/changeall | Feedbackbothsets once onlyafter successfulsubmit/edit |
| IMP-12 | Draftwithvalidsuggestion | Nofeedback/consume |
| IMP-13 | Changefileonly vs changetitle/text | Filekeepsfresh, textstale skipfeedback |
| IMP-14 | InvalidPostTopicafterAI | No feedback on rejectedcommand |

## 11. Quyết định và phụ thuộc cần review

**DR-TOPIC-INACTIVE-TEXT**: Post entity chưa có inactive Tag Text; sharedPostownerfield/transport và render plaintext phải chốt trước disabled new branch. **DR-TOPIC-TAG-EDIT-PATCH**: delta protocol giữ existing disabled IDs, counts/missingfieldsemantics phải nối các Post FE/BEcaller cũ đang tags:string[]. Không âm thầm dùng PATCH rồi xóa hiddenlinks. Feedback phụthuộcluồngTopicassign, không genhai bản.

Danh sách còn mở: `DR-TOPIC-INACTIVE-TEXT`, `DR-TOPIC-TAG-EDIT-PATCH`.

Không sửa/duyệt FR/US/SC/ARCH hoặc tự đóng NOTE; user được review một lượt sau khi đủ module.

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 2 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Audit 60 liên kết, SHA256 nguồn và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa compiler/PostgreSQL/browser runtime; user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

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
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `.agents/.gpt/system_analysis/output/class-design/post/mention-in-content/design.md` | 9168667ff2de05fa036f7b645176e76d2ba98c79cf54040d8328b180b282bd09 |
