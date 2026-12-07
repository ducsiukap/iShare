# Xóa Topic không có bài ngoài nháp — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M05-006: quản lý catalogAdmin theo đúng journey; scope chung bảng đọc là dependency/handoff, không nhânđôibaadminpages.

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
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md)
- [AdminEntry.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java)
- [AdminLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| AdminTopicTable | out/sub | TopicWorkflow.adminCatalog→nonDraftcounts/canDelete snapshot |
| NameInput/Add | in/sub | create→canonicalname→newTopic |
| Source/TargetSelect/Merge | in/out/sub | mergewholejourney, previewnotauthority |
| Delete/Confirm/Cancel | sub/out | deletecurrentusage→cleanup/tombstone hoặc409; cancelnowrite |

### SC-M05-006 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-007 | Admin An yêu cầu xóa Topic Thử nghiệm. | P520 Nháp:{Thử nghiệm}; P521 Nháp:{Thử nghiệm, Toán học}; follow={U1, U2} | M2 | FR-M05-08.01 |
| M2 | SYSTEM | Hệ thống kiểm Admin và toàn bộ liên kết bài, xác nhận không có bài ngoài nháp; xóa Topic khỏi danh mục, bỏ khỏi các nháp và bỏ mọi follow Topic đó. Không cho chọn/gợi ý Topic đã xóa; ghi log Admin và trả kết quả xóa. | P520.Topic=[]; P521.Topic={Toán học}; follow Thử nghiệm=[]; không còn danh mục; log An/xóa/Thử nghiệm/lý do trống/10:10+07 | END:SUCCESS | FR-M05-08.01, FR-M05-08.03, FR-M05-08.04, FR-M05-08.05, FR-M05-08.06, BR-M05-08, FR-M10-14.01, FR-M10-14.02, FR-M10-14.09 |

## 3. Client: composition, typed state và lớp

SCR-M05-02/03 /admin/topics: input “Thêm Chủ đề”, button “Thêm”, bảng có tên/Số bài/Gộp vào…/Xóa. Số bài là nonDraftusage cho delete guard, không số bài publicfeed. canDelete chỉ UX; server kiểm lại khi command. Merge dialog có nguồn/đích, hậu quả số bài/follow dự kiến, Hủy/Gộp; source==target bị chặn, targetoptions live. Delete confirmation nhỏ là đề xuất dùng Dialog hiện có vì chưa có artboarddelete riêng; không suy thao tác xóa bài. Query/projection nhạy cảm chỉ Admin. Loading/errors không mặc định count0cho phép xóa. Cancel không HTTP write. Command unknownnetwork→refetchcatalog trước retry; không tự gộp hoặc đổi source sau409.

```mermaid
classDiagram
    direction TB
    namespace View {
      class AdminTopicsPage {
        +nameInput TextField
        +addButton Button
        +topicTable DataTable
        +mergeButton Button
        +deleteButton Button
        +targetSelect Select
        +confirmDialog Dialog
        +cancelButton Button
        -sourceId number nullable
        -targetId number nullable
        -draftName string
        -dialogMode CREATE_MERGE_DELETE
        -currentRows AdminTopicRowList
        -model DeleteTopicReceipt nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +loadAdminCatalog(input) Promise~void~
        +deleteTopic(input) Promise~void~
      }
    }
    namespace API {
      class TopicApi {
        +loadAdminCatalog(input) Promise~AdminTopicRowList~
        +deleteTopic(input) Promise~DeleteTopicReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class DeleteTopicReceipt {
        +topicId number
        +changed boolean
        +removedDraftLinks number
        +removedFollows number
      }
    }
    AdminTopicsPage --> TopicApi
    TopicApi --> SharedApi
    AdminTopicsPage --> DeleteTopicReceipt
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M05-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-02--default--desktop--dark.dc.html): 30controls; labels: “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”.
- [SCR-M05-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-02--default--desktop.dc.html): 30controls; labels: “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”.
- [SCR-M05-02--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-02--validation--desktop.dc.html): 30controls; labels: “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”, “Gộp vào…”, “Xóa”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class AdminTopicController {
        +list(actor) ApiResponse~AdminTopicRowList~
        +delete(actor,input) ApiResponse~DeleteTopicReceipt~
      }
    }
    namespace Service {
      class TopicCatalogService {
        <<interface>>
        +add(context,name) TopicRef
        +lockLiveReferences(context,ids) TopicList
        +mergeLocked(context,source,target) MergeTopicReceipt
        +deleteLocked(context,topicId) DeleteTopicReceipt
        +retireCatalog(context,topicId) void
        +listCatalog() TopicRefList
      }
      class TopicCatalogServiceImpl {
        +add(context,name) TopicRef
        +lockLiveReferences(context,ids) TopicList
        +mergeLocked(context,source,target) MergeTopicReceipt
        +deleteLocked(context,topicId) DeleteTopicReceipt
        +retireCatalog(context,topicId) void
        +listCatalog() TopicRefList
      }
    }
    namespace Repository {
      class TopicRepository {
        +findLiveForUpdate(ids) TopicList
        +existsCanonicalActive(key) boolean
        +save(entity) Topic
        +flush() void
      }
      class PostTopicRepository {
        +pagePostIds(topicId,cursor,limit) IdPage
        +replaceSourceDeduplicated(source,target) long
        +removeTopicLinks(topicId) long
      }
    }
    namespace Entities {
      class Topic {
        +id Long
        +name String
        +deletedAt Instant nullable
        +Topic(name,deletedAt)
        +retire(now) void
        +setCanonicalKey(key) void
        +canonicalName String nullable proposed
      }
      class PostTopic {
        +id Long
        +topic Topic required
        +post Post required
        +PostTopic(topic,post)
      }
      class Post {
        +id Long
      }
    }
    namespace OwnerContracts {
      class TopicWorkflow {
        +create(actor,input) TopicRef
        +merge(actor,source,target) MergeTopicReceipt
        +delete(actor,id) DeleteTopicReceipt
        +adminCatalog(actor) AdminTopicRowList
      }
      class UserAccessService {
        +requireAdmin(proof) ActorReference
      }
      class ClassificationMutationGuard {
        +tryExclusive() void
      }
      class PostClassificationQueryService {
        +lockClassificationTargets(ids) PostStateList
        +nonDraftUsage(ids) UsageProjection
      }
      class InteractionTopicService {
        +transferFollows(source,target) TransferReceipt
        +removeTopicFollows(id) long
        +followCount(id) long
      }
      class AuditCommandService {
        +admin(entry) void
      }
      class TopicNameCanonicalizer {
        +canonical(name) string
        +display(name) string
      }
      class AdminCatalogMapper {
        +view(topics,usage) AdminTopicRowList
      }
    }
    AdminTopicController --> TopicCatalogService
    TopicCatalogServiceImpl ..|> TopicCatalogService
    TopicCatalogServiceImpl --> TopicRepository
    TopicCatalogServiceImpl --> PostTopicRepository
    AdminTopicController --> TopicWorkflow
    TopicWorkflow --> UserAccessService
    TopicWorkflow --> ClassificationMutationGuard
    TopicWorkflow --> TopicCatalogService
    TopicWorkflow --> PostClassificationQueryService
    TopicWorkflow --> InteractionTopicService
    TopicWorkflow --> AuditCommandService
    TopicWorkflow --> AdminCatalogMapper
    TopicCatalogServiceImpl --> TopicNameCanonicalizer
    PostTopic "0..*" --> "1" Topic
    PostTopic "0..*" --> "1" Post
    class TopicAffectedPosts {
      +pageAffectedPostIds(topicId,cursor,limit) IdPage
      +replaceSourceDeduplicated(source,target) long
      +removeTopicLinks(topicId) long
    }
    TopicWorkflow --> TopicAffectedPosts
    TopicAffectedPosts --> PostTopicRepository
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

### Admin read contract dùng chung

GET `/api/v1/admin/topics` đề xuất protectedread cho artboard Số bài/canDelete; TopicWorkflow.adminCatalog→TopicCatalogService.listCatalog→TopicAffectedPosts page own IDs→PostClassificationQueryService.nonDraftUsage batch→AdminCatalogMapper.view. AdminTopicRow `{id,name,nonDraftPostCount,canDelete}`; `canDelete=nonDraftPostCount===0` tại readtime, không commitgrant. Counts gồm mọi states khác DRAFT, không publicfeedcount. Merge preview thêm `InteractionTopicService.followCount(source)` theo owner; stats snapshot chỉ UX. Không TopicRepository JOIN posts/follows. Bảng catalog không giới hạn3/20; IDbatch≤200technical, stream tớiEOF.

```typescript
type CreateTopicRequest={name:string}
type MergeTopicRequest={targetId:number}
type MergeTopicReceipt={sourceId:number;targetId:number;changed:boolean;affectedPostLinks:number;transferredFollows:number}
type DeleteTopicReceipt={topicId:number;changed:boolean;removedDraftLinks:number;removedFollows:number}
type AdminTopicRow={id:number;name:string;nonDraftPostCount:number;canDelete:boolean}
```

DELETE /api/v1/admin/topics/id →200 DeleteTopicReceipt; input400, Guest401, nonAdmin403, missing/retiredID404, duplicate/inuse/busy409, DB/owner/audit503. No arbitraryactorId/SQL/queryfilter/stateclientauthority. Return receipts từ affectedrows/owneroutputs saucommit, not predicted counts.

Tên Topic display collapse whitespace giữ dấu/casing; canonical lowercase/collapse whitespace giữ dấu. Canonical equivalence tests Tin học/tin học/ Tin  học ; Tin hoc khác. Catalogunbounded không user-defined cap100. Proposed `canonicalName` nullable unique onlyactive (retirednull) + droprawnameglobalunique; activecanonicalnotnullcheck. Hibernate update không bảo đảm drop oldunique, phải review controlledschema correction/backfill/conflicts; không tự thêm Flyway hoặc raw migration như mặc định. Nếu chưa chốt delta khôngtuyênbốexistscheckđủ.

Topic.retire(now) chỉ đặt deleted At và nếu schemađãduyệtclearcanonicalkey; giữ displayname/historyFK. PostTopic unique(post,topic), ownUPDATE/delete dùng SQL topic tables. Interactiontransfer giữ UserFK không đổi, no foreignSQL hoặc harddeletePost. BulkJPQL/native cần flushbefore và clear/evictownpersistencecontext saumutation để managedcollections không stale; không clearforeigncallerentityvôkiểmsoát, dùng bounded owner EntityManagercoordination và returnedrefs IDs.

Admin audit là callerpolicy REQUIRED cho actualchanges, gồm ADD/MERGE/DELETE_TOPIC; common method `admin(AdminEntry)` hiện có, DTOexactsource phải đượcconstruct và giữ trusted nullable refs. Source NOTE05 chưa quy định no-op/lưu trữ chung: lựa chọn requiredrollback cho các lệnh thực change là technicalproposal, không tự đóng NOTE khi reviewTagretry.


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

1. Controller mapping duy nhất ở Topic/Workflow, authactualrole trước phân tích command. Readadmincounts có thể stale, mutation khóa/guard/recheck mới quyết định.
2. Create canonicalize→guard→checkliveequivalence→constructorTopic(name,null)→save/flush→Adminaudit→commit. No autoassignoldposts, noTopicchildren/rename. Canonicaluniquedelta phải triển khai trước bật productioncreate.
3. Merge: Admin→tryexclusivecatalog→locklivepair→enumerateallaffectedPostIDs quaTopicownedlinks→Postownerlocks/states→replace/dedupePostTopic→Interactiontransfer/dedupe→retire→audit→commit. Bài pending/deleted vẫn được transfer; 1–3topics không tăng quá trần bởi thay1nguồn thành1đích, có cả hai thì giảm1.
4. Delete: cùng exclusiveguard nhưng **chặn mọi linkednonDraft**. Không dùng publicvisibility, removed/restorableflag để bỏ link. Chỉ saurecheck0nonDraft mớiclearDraftPostTopic+allTopicFollow→retire→audit. Suggested/Chosen refs vẫn trỏ tombstone, không cascadehistory.
5. Guardtryfail/no waiting chu kỳ Post→guard là trade-off để giữ requiredatomicity giữa nhiều owner; requester409phải re fetch, không vô hạn retry. Giữ lock mọi affectedPost trong mộttx có thể chậm nếu sourceTopicrấtlớn. BatchSQL/read giảm RAM, không batchcommit/aftercommitcleanup vì sẽ lộ partialmerge/xóa. Benchmark locktime; nếu vượt budget cần review kiến trúc, không tự outbox.
6. Chọn tombstone vì source đã có deletedAt và lịch sử gợi ý/feedback có FK Topic; physicaldelete/cascade dễ làm mất feedback hoặc FKfailure. Tombstone đòi mọilivequeryfiltervàactivecanonicaluniqueness. Đánh đổi/schema ởDR, không tạo redirect/alias nguồn sang đích ngoài nguồn.
7. Anyowner/audit/persistencefailure rollback requiredwrites, no partialsuccess/notification. Logsafe actor/IDs/counts, không rawcontent/privateusernames. No externalprovider hoặc SSE trong write locks.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as AdminTopicsPage
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Đọc bảng và current canDelete
    U->>P: loadAdminCatalog(input)
    P->>A: loadAdminCatalog(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/admin/topics
    S-->>H: AdminTopicRowList or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: AdminTopicRowList
    else Xóa Topic không có bài ngoài nháp
    U->>P: deleteTopic(input)
    P->>A: deleteTopic(input)
    A->>H: apiFetch(path,options)
    H->>S: DELETE /api/v1/admin/topics/id
    S-->>H: DeleteTopicReceipt or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: DeleteTopicReceipt
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Đọc bảng và current canDelete truyền EmptyInput theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Xóa Topic không có bài ngoài nháp truyền DeleteTopicInput theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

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
    participant C as AdminTopicController
    participant W as TopicWorkflow
    participant U as UserAccessService
    participant S as TopicCatalogServiceImpl
    participant P as TopicAffectedPosts
    participant Q as PostClassificationQueryService
    participant M as AdminCatalogMapper
    C->>W: adminCatalog(actor)
    W->>U: requireAdmin(proof)
    W->>S: listCatalog()
    loop Topic and bounded linked post ID pages
    W->>P: pageAffectedPostIds(topicId,cursor,limit)
    W->>Q: nonDraftUsage(ids)
    Q-->>W: UsageProjection
    end
    W->>M: view(topics,usage)
    M-->>W: AdminTopicRowList
    W-->>C:200 admin projection
```

[![Sequence — server-admin-read-sequence](diagrams/server-admin-read-sequence.svg)](diagrams/server-admin-read-sequence.svg)

<!-- sequence-steps:authored:start -->

1. GET bảo vệ Admin cho bảng quản lý, không gọi endpoint public để lấy count nhạy cảm.

2. Currentrole và phiên; read transaction kết thúc trước actor nhập/chọn, không khóa User qua UI.

3. Full live catalog, không giới hạn11/100; dữ liệu Topic chỉ own projection.

4. Owner Topic trả IDpages tới EOF, workflow không inject PostTopicRepository trực tiếp.

5. Post owner aggregate các IDs được cấp bởi trusted admin lifecycle/readcontext, bao mọi nonDraft states, không dùng public feed visibility.

6. Count theo topic đang scan, không tải body/entity toàn DB; duplicateIDs trong mỗi topic dedup.

7. Construct AdminTopicRow với count/canDelete snapshot; count lỗi không biến thành0 để mở Deletebutton.

8. Display tên/Số bài/action, mọi mutation vẫn recheck dưới lifecycleguard.

9. No classification/follow/audit writes vì chỉ đọc bảng, no stale canDelete grant.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as AdminTopicController
    participant W as TopicWorkflow
    participant U as UserAccessService
    participant G as ClassificationMutationGuard
    participant S as TopicCatalogServiceImpl
    participant R as TopicRepository
    participant P as TopicAffectedPosts
    participant Q as PostClassificationQueryService
    participant I as InteractionTopicService
    participant E as Topic
    participant N as TopicNameCanonicalizer
    participant A as AuditCommandService
    C->>W: delete(actor,input)
    W->>U: requireAdmin(proof)
    W->>G: tryExclusive()
    W->>S: lockLiveReferences(context,ids)
    S->>R: findLiveForUpdate(ids)
    W->>P: pageAffectedPostIds(topicId,cursor,limit)
    P-->>W: bounded post ID pages
    W->>Q: lockClassificationTargets(ids)
    W->>Q: nonDraftUsage(ids)
    break Any non draft post exists
    Q-->>W:409 TOPIC_IN_USE details
    end
    W->>S: deleteLocked(context,topicId)
    S->>P: removeTopicLinks(topicId)
    W->>I: removeTopicFollows(id)
    W->>S: retireCatalog(context,topicId)
    S->>E: retire(now)
    S->>R: flush()
    W->>A: admin(entry)
    W-->>C:200 DeleteTopicReceipt after commit
```

[![Sequence — server-delete-sequence](diagrams/server-delete-sequence.svg)](diagrams/server-delete-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor từ verifiedprincipal, validatedrequest, một workflow transaction proxy, Topicservice không tự import Post/Interaction.

2. CurrentroleADMIN, Guest401/UserMod403, staleprivileges không đủ; planned actorreference lock trước businesswrites.

3. Catalog/globaltryguard để serialize lifecycle với mọi classification/Follow/statewriter. Busy409 abort trước writes; không chờ giữ Postlock gây cycle.

4. Resolve current live IDs, source/target missing404, selfmerge400 trước có writes.

5. Live topic rows IDs tăng dần; merge2/delete1. Snapshot source linkIDs phải được recheck sau exclusiveguard.

6. Own Topic links projection, bước cụ thể thuộc Topic repository qua Topicowner service; không workflow tự inject repository khi code. Gọi owner internal pageAffectedPostIds được khai báo mục5.

7. Không load Post body hoặc inversecollection toàn DB; khi exclusiveguardsetstablescan mọi IDs tớiEOF.

8. Post owner khóa IDs tăng dần/batch trong cùngtx, currentpublishstate kể cả hidden/deleted/harddeleted giữ row, không foreignSQLTopic→Post.

9. Count tất cả linkedposts publishState!=DRAFT, không lọcvisibility, không bỏ soft/harddeleted row khi link còn.

10. Không xóa PostTopic/Follow/Topic, UI refetchcount; không tự chuyển thành merge hoặc xóa bài.

11. Grant complete IDs và currentusage0 dưới guard, không tin canDelete FE.

12. Chỉ sau allcurrentlinkedposts DRAFT; nháp có thể còn0Topic đúng source, không auto add Khác.

13. Owner xóa allTopicfollows không đổi userfollows/unrelatedpairs; sameworkflowtx.

14. Workflow gọi finalretire sau requiredclassification và Interactionwrites, cùng caller transaction, không một service frame tựresume saureturn.

15. Set deletedAt; tombstone giữ FK historySuggested/Chosen, không cascadehistory hoặc commitservice riêng.

16. Own rows/retirement cùngrequiredtx, không coi save là commitack.

17. Một AdminEntry ADD/MERGE/DELETE_TOPIC với actor target scalar ref/timestamp và reason null theo source. Proposed caller REQUIRED audit cùngtx; không AuditService.both không có thật.

18. Currentcatalog refreshed, source đãretire không chọn/gợi ý; no Notification, no Trendingjob immediate, no autoassignoldposts.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M05-006 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Topic còn ít nhất một bài ngoài nháp: Chờ duyệt | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E2 | Topic còn ít nhất một bài ngoài nháp: Đã đăng | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E3 | Topic còn ít nhất một bài ngoài nháp: Tự ẩn | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E4 | Topic còn ít nhất một bài ngoài nháp: Bị từ chối | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E5 | Topic còn ít nhất một bài ngoài nháp: Đã xóa 2 ngày trước, còn 7 ngày khôi phục | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E6 | Topic còn ít nhất một bài ngoài nháp: Đã xóa hẳn nhưng M03 vẫn giữ liên kết bài–Topic | 409 | Còn nonDraftstate kể cả Deleted/HARDdeletedcònlink: không dọn Topic/follow/draft, source terminalREJECTED. |
| E7 | Topic chưa có bài viết nào, cũng không có follow | 200 | Đúng currentcatalog/relationships/audit của nhánh; no publicPosthistory/notification/provider. |
| E8 | ACT-001 — Guest yêu cầu chức năng chỉ Admin. Actor khởi tạo ACT-001, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | Guest401, User/Mod không Admin403; nowrite. |
| E9 | ACT-002 — User yêu cầu chức năng chỉ Admin. Actor khởi tạo ACT-002, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | Guest401, User/Mod không Admin403; nowrite. |
| E10 | ACT-003 — Mod không có quyền Admin yêu cầu chức năng chỉ Admin. Actor khởi tạo ACT-003, END:REJECTED, dùng hậu điều kiện tương ứng mục 4. | 401/403 | Guest401, User/Mod không Admin403; nowrite. |

### SC-M05-006 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm Admin và toàn bộ liên kết bài, xác nhận không có bài ngoài nháp; xóa Topic khỏi danh mục, bỏ khỏi các nháp và bỏ mọi follow Topic đó. Không cho chọn/gợi ý Topic đã xóa; ghi log Admin và trả kết quả xóa. Dữ liệu kết quả theo bước: P520.Topic=[]; P521.Topic={Toán học}; follow Thử nghiệm=[]; không còn danh mục; log An/xóa/Thử nghiệm/lý do trống/10:10+07 |
| E1.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Chờ duyệt; các nháp có thể vẫn tồn tại |
| E2.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Đã đăng; các nháp có thể vẫn tồn tại |
| E3.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Tự ẩn; các nháp có thể vẫn tồn tại |
| E4.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Bị từ chối; các nháp có thể vẫn tồn tại |
| E5.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Đã xóa 2 ngày trước, còn 7 ngày khôi phục; các nháp có thể vẫn tồn tại |
| E6.1 | REJECTED | Hệ thống từ chối xóa Topic; không dọn liên kết bài, xóa bài hoặc tự chuyển sang gộp để vượt điều kiện. Dữ liệu kết quả theo bước: Một bài gắn Thử nghiệm ở trạng thái Đã xóa hẳn nhưng M03 vẫn giữ liên kết bài–Topic; các nháp có thể vẫn tồn tại |
| E7.1 | SUCCESS | Hệ thống kiểm Admin và không có bài ngoài nháp, xóa Topic khỏi danh mục, không cho chọn/gợi ý, ghi log và trả thành công; không cần tạo dữ liệu nháp/follow để xóa. Dữ liệu kết quả theo bước: Topic Thử nghiệm: bài=[], follow=[]; sau xóa không còn danh mục |
| E8.2 | REJECTED | Hệ thống kiểm vai trò thực tế và từ chối; không gán quyền Admin theo tên gọi nhóm vai trò Mod/Admin. Dữ liệu kết quả theo bước: Không thực hiện thêm/gộp/xóa từ yêu cầu này |
| E9.2 | REJECTED | Hệ thống kiểm vai trò thực tế và từ chối; không gán quyền Admin theo tên gọi nhóm vai trò Mod/Admin. Dữ liệu kết quả theo bước: Không thực hiện thêm/gộp/xóa từ yêu cầu này |
| E10.2 | REJECTED | Hệ thống kiểm vai trò thực tế và từ chối; không gán quyền Admin theo tên gọi nhóm vai trò Mod/Admin. Dữ liệu kết quả theo bước: Không thực hiện thêm/gộp/xóa từ yêu cầu này |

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
| IMP-01 | Guest/User/Mod stale role | 401/403 trước writes, Admincurrentonly |
| IMP-02 | Adminrows count | NonDraftcount bao hidden/deleted/harddeletedcònlinks; canDeletenotauthority |
| IMP-03 | Tin học/tin học/ Tin  học /Tin hoc | First3canonicalduplicate, accentdistinct |
| IMP-04 | Catalog100→101 | No cap100/no oldPostautoassign |
| IMP-05 | Two concurrent canonicalcreates | Một created, một409; nottwoTopic |
| IMP-06 | Merge P510/P511/P512 +U1/U2/U3 | Allstatesmoved, Topicdedup/followunion, nguồn không catalog |
| IMP-07 | Merge self/missing/retired | 400/404 nowrite |
| IMP-08 | Delete DRAFT-only | Draftmay0Topic, followsremoved |
| IMP-09 | NonDraft6states | Delete409kểcảharddeletedstilllinked |
| IMP-10 | Concurrent submit/assign/follow with lifecycle | Tryguard+ownerlock no orphan/partiallinks, failedtxrollback |
| IMP-11 | History Suggested/Chosen refs | Remainreadable/tombstone, nocascade |
| IMP-12 | Requiredowner/auditfailure | Fullrollback, UI giữ current và refetchafterunknown |
| IMP-13 | Large fanout | BoundedIDpages/SQL; no RAMallentity or splitcommits |

## 11. Quyết định và phụ thuộc cần review

**DR-TOPIC-CANONICAL-SCHEMA**: raw unique(name) không đáp ứng equivalencecase/space và tombstonereadd; proposed canonicalName activekey/constraintbackfill/dropoldunique cần chốt. **DR-TOPIC-CATALOG-GUARD**: lockprotocol tryshared/exclusive là hợp đồng mới phải đồng bộ Postsave/submit/statechanges, InteractionTopicFollow/cleanup và Usercleanup; nếu caller không tham gia thì chưa thể chứng minh merge/delete an toàn. Không có GAP-SC-M05 structuredsource, đây là designdependencies, không ID GAP tự bịa. Auditrequiredactualchange là technicalchoice; NOTE05 ở Tagno-op giữ mở.

Danh sách còn mở: `DR-TOPIC-CATALOG-GUARD`.

Không sửa/duyệt FR/US/SC/ARCH hoặc tự đóng NOTE; user được review một lượt sau khi đủ module.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Audit 48 liên kết, SHA256 nguồn và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa compiler/PostgreSQL/browser runtime; user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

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
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M10.md` | 3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c |
| `source/backend/src/main/java/vn/ishare/common/dto/audit/AdminEntry.java` | 633c2e06f78e2639424ba14f03daef3b35438780f18b6e7cc254ef1659ccd5b8 |
| `source/backend/src/main/java/vn/ishare/common/entity/AdminLog.java` | 0f68cb8db90108a88b3449e2f5cdd02143e27f2e9bdcc107fd7c90946076356f |
