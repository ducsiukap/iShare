# Xem danh mục Topic và Tag — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M05-003: public catalog và nhãn phân loại bài theo Postgrant, không viết Search/Follow/Trending thay owners.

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
- [FR-M06.md](../../../../../../../docs/specs/fr/FR-M06.md)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| TopicList/card link | out/sub | TopicCatalogService.listCatalog→refs; /search?topic=id |
| TagList/chip link | out/sub | listActiveTags→cursorpage; /search?tag=name |
| FollowTopicButton | out/sub | Interaction actor-specific handoff; Guest không auto-write |
| Post labels | out | PostReadWorkflow authorized projection→Topic getClassifications |

### SC-M05-003 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở danh sách Topic. | Loại danh sách=Topic | M2 | FR-M05-04.01 |
| M2 | SYSTEM | Hệ thống trả mọi Topic hiện tại trong danh mục phẳng: 11 Topic ban đầu và các Topic được Admin thêm còn tồn tại; không yêu cầu đăng nhập và không tính lại Trending do mở danh sách. | Snapshot D-CAT gồm 11 Topic; không Topic con; không tự áp giới hạn3/20 lên danh mục | END:SUCCESS | FR-M05-04.01, FR-M05-04.06, BR-M05-01, BR-M05-02, FR-M05-05.10 |

## 3. Client: composition, typed state và lớp

SCR-M05-01 /topics và ?tab=tag dùng TopicsPage/TopicList/TagList, links đưa sang /search?topic={id} hoặc ?tag={encodedName}, q rỗng theo Discovery hiện hành. Artboard là hai vùng Topic/Tag có các FollowTopicButton cho người có phiên, Guest không tự follow. Đọc catalog không gọi AI/Trending job. Topic không bị cắt3/20: load đủ List<TopicRef>; Tag được keyset50/tiếp tục tới EOF (50 là technical page size, không total cap). Existing routes/pages chỉ PlaceholderPage, chưa có query/hooks/UI thật. Follow control/API là Interaction TV2, không new endpoint Follow ở Topic.

```mermaid
classDiagram
    direction TB
    namespace View {
      class TopicsPage {
        +topicList TopicList
        +tagList TagList
        +topicLink Link
        +tagLink Link
        +followButton FollowTopicButton
        -tab TOPIC_OR_TAG
        -tagCursor string nullable
        -hasMore boolean
        -model CatalogView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +loadTopics(input) Promise~void~
        +loadTags(input) Promise~void~
      }
    }
    namespace API {
      class TopicApi {
        +loadTopics(input) Promise~TopicRefList~
        +loadTags(input) Promise~TagPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class CatalogView {
        +topics TopicRefList
        +tags TagRefList
        +nextCursor string nullable
      }
    }
    TopicsPage --> TopicApi
    TopicApi --> SharedApi
    TopicsPage --> CatalogView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M05-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--default--desktop--dark.dc.html): 16controls; labels: “Theo dõi”, “Đang theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--default--desktop.dc.html): 16controls; labels: “Theo dõi”, “Đang theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--guest--desktop.dc.html): 17controls; labels: “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--loading--desktop.dc.html): 5controls; labels: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class TopicController {
        +topics() ApiResponse~TopicRefList~
        +tags(input) ApiResponse~TagPage~
      }
    }
    namespace Service {
      class TopicCatalogService {
        <<interface>>
        +listCatalog() TopicRefList
        +listActiveTags(input) TagPage
      }
      class TopicCatalogServiceImpl {
        +listCatalog() TopicRefList
        +listActiveTags(input) TagPage
      }
    }
    namespace Repository {
      class TopicRepository {
        +findLiveOrdered() TopicRows
      }
      class TagRepository {
        +pageActive(query,key,limit) TagRows
      }
      class PostTopicRepository {
        +findByPostIds(ids) PostTopicRows
      }
      class PostTagRepository {
        +findVisibleByPostIds(ids) PostTagRows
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
    }
    namespace OwnerContracts {
      class CatalogMapper {
        +topics(rows) TopicRefList
        +tags(rows,next) TagPage
      }
      class CatalogCursor {
        +decode(token,query) TagKey
        +encode(name,id,query) string
      }
      class PostReadWorkflow {
        +read(actor,postId) PostView
      }
      class PostQueryService {
        +authorizedProjection(actor,postId) PostProjection
      }
      class Post {
        +id Long
      }
    }
    TopicController --> TopicCatalogService
    TopicCatalogServiceImpl ..|> TopicCatalogService
    TopicCatalogServiceImpl --> TopicRepository
    TopicCatalogServiceImpl --> TagRepository
    ClassificationServiceImpl --> PostTopicRepository
    ClassificationServiceImpl --> PostTagRepository
    TopicCatalogServiceImpl --> CatalogMapper
    TopicCatalogServiceImpl --> CatalogCursor
    PostReadWorkflow --> PostQueryService
    PostReadWorkflow --> ClassificationService
    PostTopic "0..*" --> "1" Topic
    PostTopic "0..*" --> "1" Post
    PostTag "0..*" --> "1" Tag
    PostTag "0..*" --> "1" Post
    class ClassificationService {
      <<interface>>
      +getClassifications(postIds) ClassificationMap
    }
    class ClassificationServiceImpl {
      +getClassifications(postIds) ClassificationMap
    }
    ClassificationServiceImpl ..|> ClassificationService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

GET `/api/v1/topics` →200 `TopicRef[]` đầy đủ; GET `/api/v1/tags?query=&cursor=` →200 `TagPage`. No custompublic GET Postclassification endpoint; nhãn thuộc Post read response theo current grant. Lỗi input/cursor400, dependency/DB503 không fakeempty.

```typescript
type TopicRef={id:number;name:string}
type TagRef={id:number;name:string} // stored lower, UI adds # once
type TagPage={items:TagRef[];nextCursor:string|null}
type CatalogView={topics:TopicRef[];tags:TagRef[];nextCursor:string|null}
```

getClassifications(ids≤200 technicalbatch) trả map từ post_topics→topics live và post_tags→tagsACTIVE, projection id/name, noSQLPost/User. Caller chia batch nếu nhiều hơn, không ngầm truncate. Post.inactiveTagText thuộc Postprojection, không tự có field này trong Topic entities. Names HTMLescaped; linkquery encodeURIComponent tránh dùng tên Tag thành đường HTML/JS. Sorttechnicalname+id không khẳng định source đã chốt collation A–Z của catalog (Trending sort khác).

11seed do initialization workflow/idempotent seed tạo, không seed khi GET. Danh sách toàn Topic cho selection/menu dùng cùng service, không duy trì hardcodedenum11 trên FE. Disabled Tag đọc qua ModTag route audit riêng, không includeDisabled public flag.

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

1. Public Topic GET listalllive, Tag GET pagedACTIVE; hydrate/map only fields cần hiển thị, tránhinversecollectionN+1. FullTopiccatalog tránh che Topic thứ101; paginate tags để không RAMalltags, giá phải trả là extrarequests và keyset/reconcile nếu status đổi giữa pages.
2. Post label read do Post workflow authorize trước, Topic nhận trustedIDs. Lookup FK không thành quyền đọc hidden/private content. Disable không xóa PostTag, enable làm existing link hiện lại qua predicateACTIVE.
3. On click link navigate Discovery queryempty +filter đúng ID/name, không tự lấy semanticembedding hoặc dựng TopicPostPage mới. Followbuttons gọi Interaction contracts, danh mục vẫn dùng được nếu guest.
4. No write/audit/email/Notification trong read; errors giữ currentdisplay/errorstate chứ không success0. APIbatch+ownjoins tốt hơn PostDetailN+1 nhưng caller phải cấp authorizedIDs, không expose internalbatch cho arbitraryclient.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as TopicsPage
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Mở danh mục Topic
    U->>P: loadTopics(input)
    P->>A: loadTopics(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/topics
    S-->>H: TopicRefList or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: TopicRefList
    else Đọc tiếp danh sách Tag hoạt động
    U->>P: loadTags(input)
    P->>A: loadTags(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/tags?query=&cursor=
    S-->>H: TagPage or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: TagPage
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Mở danh mục Topic truyền EmptyInput theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Đọc tiếp danh sách Tag hoạt động truyền TagPageInput theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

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
    participant C as TopicController
    participant S as TopicCatalogServiceImpl
    participant R as TopicRepository
    participant T as TagRepository
    participant K as CatalogCursor
    participant M as CatalogMapper
    alt Topic catalog
    C->>S: listCatalog()
    S->>R: findLiveOrdered()
    R-->>S: TopicRows
    S->>M: topics(rows)
    M-->>S: TopicRefList
    else Active tags
    C->>S: listActiveTags(input)
    S->>K: decode(token,query)
    S->>T: pageActive(query,key,limit)
    S->>M: tags(rows,next)
    M-->>S: TagPage
    end
    S-->>C:200 typed catalog
```

[![Sequence — server-catalog-sequence](diagrams/server-catalog-sequence.svg)](diagrams/server-catalog-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Public không đòi session, nhưng sharedmaintenance/auth-invalid header theo AppGate, không gán roleAdmin.

2. WHERE deleted_at IS NULL, danh mục phẳng, không LIMIT3/20/100; stable sort proposed name COLLATE agreed+id. NativeSQL chỉ own table.

3. ORM/projection implicit, không write/seed/gọi provider khi GET.

4. Construct refs {id,name}, preserve displayname/diacritics, không serialize inverse follows/postTopics.

5. Có11seed +mọi Topic Admin thêm chưaretire, không normalize display thành tên seed khác.

6. query/cursor scalar validate, filter ACTIVE là bắt buộc kể cả Mod/Admin dùng publicroute.

7. Bound query/order/page size, invalid400, không nhận rawSQL/disabled include flag.

8. Own tags WHERE status=ACTIVE, prefix query escaped, order(name,id), limit51 cho page50; không tính Trending.

9. DTO display #+name lowercase; zero ACTIVE trả items[],nextCursor=null.

10. Không biến DB lỗi thành empty hoặc re-enable Tag để lấp danh sách.

11. Read-only, authviewer không làm disabledTag lộ ra publiccatalog.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as PostReadWorkflow
    participant P as PostQueryService
    participant S as ClassificationServiceImpl
    participant R as PostTopicRepository
    participant T as PostTagRepository
    W->>P: authorizedProjection(actor,postId)
    break Post unavailable or forbidden
    P-->>W: typed404 or403
    end
    W->>S: getClassifications(postIds)
    S->>R: findByPostIds(ids)
    S->>T: findVisibleByPostIds(ids)
    S-->>W: ClassificationMap
```

[![Sequence — server-post-labels-sequence](diagrams/server-post-labels-sequence.svg)](diagrams/server-post-labels-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Đường E2/E3 cần Post currentpermission trước trả nhãn, không public GET classificationbyId bỏ qua Postgate.

2. Không query/serialize nhãn riêng của bài để vượt private/hidden/deleted scope.

3. Trusted batch IDs đã authorized; Topic không import Postservice tầng cao.

4. Own join PostTopic→Topic activecatalog, no foreignpostSQL.

5. Own join PostTag→Tag ACTIVE, giữ linked disabled rows trong DB.

6. Map id→TopicRefList/TagRefList; caller lấy inactive plain text từ Post projection riêng. Chỉ đọc, không xóa association vì bị lọc hiển thị.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M05-003 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | Người xem chọn danh sách Tag thay cho Topic | 200 | Đúng tập Topic live/TagACTIVE hoặc Postlabels có quyền; GET không ghi/xóa links hoặc tính Trending. |
| E2 | Người xem yêu cầu đọc nhãn Topic, Tag trên bài công khai | 200 | Đúng tập Topic live/TagACTIVE hoặc Postlabels có quyền; GET không ghi/xóa links hoặc tính Trending. |
| E3 | Đọc nhãn bài không được phép hiển thị với Guest | 404/403 | Post gate từ chối trước projection nhãn, public catalog vẫn độc lập. |
| E4 | Danh sách Tag không có Tag hoạt động | 200 | Đúng tập Topic live/TagACTIVE hoặc Postlabels có quyền; GET không ghi/xóa links hoặc tính Trending. |
| E5 | ACT-002 — User có phiên xem cùng các danh mục công khai; Mod/Admin kế thừa quyền này. Actor khởi tạo ACT-002, END:SUCCESS, dùng hậu điều kiện tương ứng mục 4. | 200 | Đúng tập Topic live/TagACTIVE hoặc Postlabels có quyền; GET không ghi/xóa links hoặc tính Trending. |

### SC-M05-003 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống trả mọi Topic hiện tại trong danh mục phẳng: 11 Topic ban đầu và các Topic được Admin thêm còn tồn tại; không yêu cầu đăng nhập và không tính lại Trending do mở danh sách. Dữ liệu kết quả theo bước: Snapshot D-CAT gồm 11 Topic; không Topic con; không tự áp giới hạn3/20 lên danh mục |
| E1.2 | SUCCESS | Hệ thống trả các Tag hoạt động bằng tên chữ thường có#; loại abc khỏi danh sách nhưng không xóa Tag hoặc liên kết bài cũ. Dữ liệu kết quả theo bước: #bayes, #xácsuất; không#abc |
| E2.2 | SUCCESS | Hệ thống kiểm quyền đọc bài M03 rồi trả Topic Toán học và #bayes đang hoạt động; không hiện #abc, giữ liên kết abc với bài. Dữ liệu kết quả theo bước: Nhãn Topic={Toán học}; Tag hiển thị={#bayes}; liên kết abc không xóa |
| E3.2 | REJECTED | Hệ thống áp cổng đọc M03, không trả bài và nhãn riêng qua M05 để vượt quyền. Dữ liệu kết quả theo bước: Không lộ Topic/Tag của bài qua đường đọc này; danh mục công khai vẫn độc lập |
| E4.2 | SUCCESS | Hệ thống trả tập Tag hoạt động rỗng, không đưa Tag vô hiệu hóa vào để lấp danh sách. Dữ liệu kết quả theo bước: Tag hoạt động=[] |
| E5.2 | SUCCESS | Hệ thống trả toàn bộ Topic hiện tại hoặc Tag hoạt động đúng loại yêu cầu; không dùng phiên để đưa Tag vô hiệu vào danh sách. Dữ liệu kết quả theo bước: D-CAT hoặc {#bayes, #xácsuất} |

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
| IMP-01 | Guest11seed +AdminTopic thứ101 | Alllive Topics, không cắt11/20/100 |
| IMP-02 | Disabled vs ACTIVE Tag | OnlyACTIVE public; oldPostTag vẫn tồn tại |
| IMP-03 | Alltagsdisabled | items[] đúngsourceE4, không lookup fallback |
| IMP-04 | PrivatePost denied | Không trả labels qua endpoint riêng bypass |
| IMP-05 | ClickTopic/Tag | Searchqemptyfilter đúng value, no TopicPostPage |
| IMP-06 | Guest vs User FollowButton | Catalogsame, FollowownerInteraction |
| IMP-07 | TwoTagpages/querychange | Boundcursor/dedup/currentquery, no fakeEOF |
| IMP-08 | DBfailure | 503/errorstate, không empty success |

## 11. Quyết định và phụ thuộc cần review

Không có điểm mở riêng chặn catalogread; sortname+id/page50 là lựa chọn kỹ thuật có thể hiệu chỉnh, không policybusiness mới. Posttext/label grant và owner batch contracts là dependency phải implement, không source GAP mới. NOTE02 Trending/NOTE04 noTopicnewpostnotification được giữ.

Danh sách còn mở: Không có điểm mở riêng chặn bước tài liệu; các contract proposed vẫn cần implement/acceptance thật..

Không sửa/duyệt FR/US/SC/ARCH hoặc tự đóng NOTE; user được review một lượt sau khi đủ module.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Audit 46 liên kết, SHA256 nguồn và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa compiler/PostgreSQL/browser runtime; user review pending. Hoàn tất bước tài liệu và tự review kỹ thuật, chưa nghiệm thu code.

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
| `docs/specs/fr/FR-M06.md` | 63606046efb11356276a2c9180f53cadad76f83e2e86502ed00341d915e0b084 |
