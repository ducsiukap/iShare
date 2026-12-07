# Xóa mềm và khôi phục bài — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:delete-restore-post revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-015/016 từ author soft-delete tới restore trong168giờ; AUT-M03-003 đánh dấu permanent sau cửa sổ. Permanent không xóa vật lý, vẫn còn đường review hẹp ở flow review-own-content. Points/bookmark effect chỉ phát sinh tại permanence theo FR-M12/FR-M02.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [Upvote.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Upvote.java)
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
| Xóa bài | sub | softDelete(actor,id):PostLifecycleView |
| Khôi phục ởtabĐãxóa | sub | restore(actor,id):PostLifecycleView |
| Hạnrestore/state | out | deletedAt+168h,server-authoritative |
| Expiryjob | system | PostPermanenceTx phối hợpowner points/bookmark |

### SC-M03-015 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Xóa P301 của mình. | P301 Đã đăng/Bình thường/Khóa bình luận | M2 | FR-M03-15.01 |
| M2 | SYSTEM | Hệ thống kiểm chủ và chưa Đã xóa, ghi thời điểm xóa và trạng thái trước, chuyển Đã xóa; bỏ hiển thị feed/công khai, đưa vào tab Đã xóa của Lan trong hạn. Trả kết quả xóa mềm, không xóa vật lý dữ liệu. | P301 deleted_at=08/11/2026 10:00; prior=Đã đăng; hạn=15/11/2026 10:00; kiểm duyệt/khóa còn giữ | END:SUCCESS | FR-M03-15.01, FR-M03-15.02, FR-M03-15.03, FR-M03-15.04, FR-M03-15.05, FR-M03-16.02, BR-M03-34, BR-M03-35 |

### SC-M03-016 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu Khôi phục P301 của mình từ tab Đã xóa. | deleted_at=01/11/2026 10:00; prior=Đã đăng; request=08/11 09:59 | M2 | FR-M03-16.01 |
| M2 | SYSTEM | Hệ thống kiểm chủ, trạng thái Đã xóa, chưa hết 7×24h và không Bị Mod ẩn; khôi phục về trạng thái trước xóa, giữ kiểm duyệt/khóa và dữ liệu. Trả bài đã khôi phục; không tự quét lại hoặc gửi lại chỉ do khôi phục. | P301 Đã đăng/Bình thường/Khóa bình luận; cờ permanent=false; không làm mất lịch sử/poll/phiếu | END:SUCCESS | FR-M03-16.01, FR-M03-16.02, FR-M03-16.03, FR-M03-16.04, FR-M03-16.05, BR-M03-35, BR-M03-36, BR-M03-38 |

## 3. Thiết kế client: composition, state, API và UML

Nút menu author và tab Đã xóa trên hồ sơ; SC không có bước xác nhận bổ sung. Không nhãn Xóa vĩnh viễn bằng tay. Sau soft-delete bỏ bài khỏi các list thường, giữ item ở tab Deleted của chính tác giả đến hạn; restore thành công dùng state trả về, không ép PUBLISHED nếu prior=PENDING→DRAFT. Server deadline hiển thị theo locale, FE countdown không cấp quyền restore. Unknown response không tự retry DELETE hoặc reset deadline.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostLifecycleAction {
        +deleteButton Button
        +restoreButton Button
        +restoreDeadline Text
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PostLifecycleView
        -deletedAt string nullable
        +load() Promise~void~
        +softDeletePost(input) Promise~void~
        +restorePost(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +softDeletePost(postId,input) Promise~PostLifecycleView~
        +restorePost(postId,input) Promise~PostLifecycleView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PostLifecycleView {
        +id number
        +publishState PublishState
        +restoreEndsAt string nullable
        +isPermanentlyDeleted boolean
      }
    }
    PostLifecycleAction --> PostApi
    PostApi --> SharedApi
    PostLifecycleAction --> PostLifecycleView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M02-01--owner-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html): 11input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostLifecycleController → PostLifecycleService/Impl xử lý author command. ExpireDeletedPostJob ở workflow chỉ gọi scan/apply qua owner services. PostPermanenceTx phối hợp PostLifecycleService, StatisticsService và BookmarkCleanupService trong cùng tx; Post giữ tombstone/content và điểm-deduction snapshot, không FileStorage/delete vật lý. Source Post có đầy đủ delete fields, không cần bịa restoreEndsAt column.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class PostLifecycleController {
        +softDelete(actor,id) ApiResponse~PostLifecycleView~
        +restore(actor,id) ApiResponse~PostLifecycleView~
      }
      class ExpireDeletedPostJob {
        +tick() BatchResult
      }
      class PostPermanenceTx {
        +expire(key) PermanenceReceipt
      }
    }
    namespace Service {
      class PostLifecycleService {
        <<interface>>
        +softDelete(actor,id) PostLifecycleView
        +restore(actor,id) PostLifecycleView
        +expiredCandidates(now,cursor,limit) IdPage
        +markPermanent(key) PermanenceContext
        +recordPointDeduction(postId,result) void
      }
      class PostLifecycleServiceImpl {
        +softDelete(actor,id) PostLifecycleView
        +restore(actor,id) PostLifecycleView
        +expiredCandidates(now,cursor,limit) IdPage
        +markPermanent(key) PermanenceContext
        +recordPointDeduction(postId,result) void
      }
      class UserMutationAccess {
        +lockAndRequire(actor) ActorGrant
        +lockSystemUser(id) UserRef
      }
      class StatisticsService {
        +onPostPermanentlyDeleted(ctx) PointDeduction
      }
      class BookmarkCleanupService {
        +removeForPermanentPost(id) long
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
        +expiredDeletedKeys(now,cursor,limit) IdPage
        +flush() void
      }
      class UpvoteRepository {
        +effectiveCountForPost(id) long
      }
    }
    namespace Entity {
      class Post {
        +publishState PublishState
        +deletedAt Instant nullable
        +publishStateBeforeDelete PublishState nullable
        +isPermanentlyDeleted boolean
        +isPointsDeducted boolean
        +deductedPoints Integer nullable
        +softDelete(now) void
        +restoreBeforeDeadline(now) void
        +markPermanent(now) boolean
        +recordPointDeduction(result) void
      }
    }
    PostLifecycleController --> PostLifecycleService
    PostLifecycleServiceImpl ..|> PostLifecycleService
    PostLifecycleServiceImpl --> UserMutationAccess
    PostLifecycleServiceImpl --> PostRepository
    PostRepository --> Post
    ExpireDeletedPostJob --> PostLifecycleService
    ExpireDeletedPostJob --> PostPermanenceTx
    PostPermanenceTx --> PostLifecycleService
    PostPermanenceTx --> UserMutationAccess
    PostPermanenceTx --> StatisticsService
    PostPermanenceTx --> BookmarkCleanupService
    PostLifecycleServiceImpl --> UpvoteRepository
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type PostLifecycleView={id:number;publishState:PublishState;restoreEndsAt:string|null;isPermanentlyDeleted:boolean}
type ExpiredPostKey={postId:number;authorId:number;deletedAt:string}
```
DELETE `/api/v1/posts/{id}` vàPOST`/restore` no body:200view;401proof;403non-author/restoremodHIDDEN;404missing;409wrongstate/expired. No directpermanent-deleteHTTP. Softdeleteprior stored inpublishStateBeforeDelete; restoredeadline làderivedDuration.ofDays7, notghostcolumn.

Requiredexpiryqueries: PostRepository.expiredDeletedKeys(predicateDELETED,false,deletedAt<=cutoff,id>cursor); Userauthoritysystemlock; PostfindByIdForUpdate recheckcycle. Bookmarkcleanupownerinteraction; pointsownerstatistics. Existing fieldsisPointsDeducted/deductedPoints làmnormal-pathidempotency snapshot, khôngbịa xóaallpoints hoặcđảođiểmcommentcủabài. SourceFR12.02.08/09 nóisoftrestorebeforepermanent khôngtrừđiểm.

DTOid/state/permanent từPost, deadline derived, no content deletion ack. Task/SSEscan/result cũ applyphảirecheckDELETED/version, khôngresurrect. Poll expiry giữClockthực trongsoftwindow, restorekhôngđảopollđãclose.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Chỉ tác giả soft-delete, User→Post lock. Bài chưa DELETED: lưu publishStateBeforeDelete và deletedAt, đặt DELETED; clear review queue/group review holder flags. Giữ mod/lock và toàn bộ nội dung, tệp, poll, selections, comments, mentions, revisions.
2. Soft window không trừ điểm hoặc xóa bookmark. Delete lặp không reset deletedAt. Restore chỉ trước deletedAt+168 giờ, không permanent và modState!=HIDDEN. Đúng deadline bị409 dù job chưa gắn permanent.
3. Restore prior PENDING→DRAFT, không tự enqueue duyệt/quét; prior khác giữ nguyên. Không ép PUBLISHED. Poll vẫn theo deadline thật, không mở lại chỉ vì restore.
4. Expiry job qua owner service scan scalar keys postId/authorId/deletedAt. Transaction từng bài khóa User tác giả→Post, kiểm lại đúng delete cycle/time/state; restore thắng trước thì skip. Không hard-delete entity hoặc storage file.
5. Khi thật sự chuyển permanent, Post owner query số upvote còn hiệu lực gồm giver=null; workflow gọi Statistics và Bookmark cleanup owner cùng transaction, rồi Post owner ghi deduction snapshot. Any failure rollback flag/points/snapshot/bookmark. Không trừ lại nếu đã trừ và không ghi đè snapshot cũ bằng0.
6. Normal route trả404 cho permanent kể cả tác giả. Retained content chỉ còn context review đã cấp quyền. Chuỗi gỡ/trừ/hoàn lặp còn GAP-M12-003; không tự tính hoàn bằng upvote hiện tại.
7. Atomic expiry dễ giữ invariant nhưng bài nhiều bookmark/vote có thể giữ lock lâu; test index và SQL PostgreSQL thật. Eventual cleanup giảm lock nhưng có partial state, chưa phù hợp ADR required writes.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PostLifecycleAction
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Xóa mềm bài của mình
    U->>P: Xóa mềm bài của mình
    P->>P: validate and capture EmptyCommand
    P->>API: softDeletePost(postId,input)
    API->>H: apiFetch softDeletePost
    H->>BE: DELETE /api/v1/posts/id
    BE-->>H: PostLifecycleView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PostLifecycleView
    else Khôi phục từ tab Đã xóa
    U->>P: Khôi phục từ tab Đã xóa
    P->>P: validate and capture EmptyCommand
    P->>API: restorePost(postId,input)
    API->>H: apiFetch restorePost
    H->>BE: POST /api/v1/posts/id/restore
    BE-->>H: PostLifecycleView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PostLifecycleView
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

7. Actor chủ động thực hiện nhánh Xóa mềm bài của mình; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng EmptyCommand, actor/role từ credential chứ không body.

10. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

11. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

12. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

13. Giữ status/data.errors và domain details, không điều khiển bằng message.

14. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

15. Actor chủ động thực hiện nhánh Khôi phục từ tab Đã xóa; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

16. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

17. Feature API nhận đúng EmptyCommand, actor/role từ credential chứ không body.

18. Chọn đúng HTTP/body/auth policy dưới đây; không dùng toggle hoặc tự retry mutation sau network unknown.

19. Một Server tại boundary; query, authorization, entity changes và transaction ở sequence server.

20. Success chỉ sau commit nếu có write; 400/401/403/404/409/503 theo bảng từng flow, network unknown không chứng minh rollback.

21. Giữ status/data.errors và domain details, không điều khiển bằng message.

22. Apply đúng postId+generation+epoch; lỗi giữ model/input và hiển thị lý do hợp lệ, không route hay success giả.

23. Refresh DTO/cache theo committed state, bỏ stale result; khôi phục focus/aria-live. Không làm mất draft của command khác trên cùng trang.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostLifecycleController
    participant A as PostLifecycleServiceImpl
    participant U as UserMutationAccess
    participant R as PostRepository
    participant P as Post
    C->>A: softDelete(actor,id) or restore(actor,id)
    A->>U: lockAndRequire(actor)
    A->>R: findByIdForUpdate(id)
    R-->>A: current Post
    alt Soft delete
    A->>P: softDelete(now)
    else Restore within 168 hours
    A->>P: restoreBeforeDeadline(now)
    end
    A->>R: flush()
    A->>A: map PostLifecycleView
    A-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Hai lệnh rõ ràng, actor từverifiedprincipal, no bodytargetstate tùyý.

2. Useractor/sid/currentauthority trướcPost, authorchỉ, staffkhôngtựxóa bài người khác.

3. Managed Post hoặc404 abort, Clock sau lock đểđúngdeadline.

4. No duplicate delete/resetdeadline, non-author403, permanent/state guards trướcmutation.

5. SnapshotpriorpublishState, setDELETED/deletedAt, clearreviewqueue/groupclaim flags; giữmod/lock/content/files/poll/history/mentions.

6. now<deletedAt+168h vànotmodHIDDEN; priorPENDING→DRAFT, otherprior giữ; khôngscan/submit chỉvìrestore.

7. Writeatomic, khôngtrừđiểm hoặcxóabookmark trongsoftwindow; failedcommitrollbackstate/time.

8. restoreEndsAt=deletedAt+Duration.ofDays7, khôngcalendar+7days hoặccolumnsourcekhôngcó.

9. FE list/cachedetail update đúngepoch; trườnghợprestoreDraft routeeditor, không hứapostpublic.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as ExpireDeletedPostJob
    participant A as PostLifecycleService
    participant T as PostPermanenceTx
    participant U as UserMutationAccess
    participant R as PostRepository
    participant P as Post
    participant VR as UpvoteRepository
    participant S as StatisticsService
    participant B as BookmarkCleanupService
    J->>A: expiredCandidates(now,cursor,limit)
    A->>R: expiredDeletedKeys(now,cursor,limit)
    R-->>A: candidate keys
    A-->>J: IdPage
    loop Each candidate
    J->>T: expire(key)
    T->>U: lockSystemUser(key.authorId)
    T->>A: markPermanent(key)
    A->>R: findByIdForUpdate(postId)
    A->>P: markPermanent(now)
    opt Actual permanent transition
    A->>VR: effectiveCountForPost(id)
    VR-->>A: count
    end
    A-->>T: PermanenceContext or skip
    opt Actual transition
    T->>S: onPostPermanentlyDeleted(context)
    S-->>T: PointDeduction
    T->>A: recordPointDeduction(postId,result)
    T->>B: removeForPermanentPost(id)
    B-->>T: affected count
    end
    T-->>J: committed PermanenceReceipt
    end
```

[![Sequence — expiry-job-sequence](diagrams/expiry-job-sequence.svg)](diagrams/expiry-job-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Post owner scan scalar keys postId/authorId/deletedAt, một phút theoARCH, nojobforeignSQL.

2. publishStateDELETED,isPermanent=false,deletedAt<=now-168h; keyset bounded, khôngfetchcontentgraph.

3. Scan chưaquyếtđịnh quyềnexpire, giữdeletedAtcycle đểchốngstale.

4. No actor UI hoặcHTTPxóavĩnhviễn.

5. Proxy transaction mộtpost vàrequiredowner effects.

6. Userauthor lock trướcPost đểpoints update cùnglockorder; khôngtựgiả guestactor.

7. Ownerrecheckpost/currentauthor/deletedAt/window dướiPostlock, restorecommittrướcthìskip.

8. Clock saulock, comparecycle; nohardDELETE.

9. false→true chỉkhiDELETEDdue, giữmọidữliệunguyênvẹn; repeat/alreadypermanent no-op.

10. Postownerqueryrowupvotecònhiệulực theo policyStatistics; deletedgiverupvoter=null giữđiểmnguồnkhôngbịlọcmù.

11. KhôngDELETEupvotes/childrencomments hoặc đảocount từ FE.

12. Context post/version/author/flags, refs chỉattachFKnộitx, khôngserializePII.

13. Statisticsowner ápFR12 trừđiểmchỉlúcpermanentvàchưatrừ, badge/dashboardhandoff theoowner; requiredwritesjointx.

14. Snapshotamountđãtrừhoặcno-op, không tínhhoàn bằngcurrentupvote ởlầnsau.

15. Owner Post ghi isPointsDeducted/deductedPoints trong cùng transaction; không workflow chạm entity trực tiếp.

16. InteractionownerDELETEbookmarks WHEREpostId, chưaxóatrongsoftwindow.

17. Khôngownerforeignrepo trongpost, bookmarkcleanupfailrollbackpermanence/points.

18. Commit flag+points+snapshot+bookmark hoặcrollbacktấtcả; jobticksaurecheck, khôngeventbroker.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-015 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Không phải tác giả | E1.1 | FR-M03-15.04 |
| E2 | system | M2 | Bài đã Đã xóa | E2.1 | FR-M03-15.05 |
| E3 | system | M2 | Bài đang Chờ duyệt và nằm trong hàng Mod hệ thống | E3.1 | FR-M03-15.01, FR-M03-15.02, FR-M03-15.03, FR-M03-15.06, FR-M03-06.07, BR-M03-34 |
| E4 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E4.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Non-author no-write. |
| E2 | 409 | AlreadyDELETED khôngresetdeletedAt. |
| E3 | 200 | DELETED,priorPENDING; clearModqueue/groupclaim, no pointsdeductionyet. |
| E4 | 401 | Guest no-write. |

### SC-M03-015 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm chủ và chưa Đã xóa, ghi thời điểm xóa và trạng thái trước, chuyển Đã xóa; bỏ hiển thị feed/công khai, đưa vào tab Đã xóa của Lan trong hạn. Trả kết quả xóa mềm, không xóa vật lý dữ liệu. Dữ liệu kết quả theo bước: P301 deleted_at=08/11/2026 10:00; prior=Đã đăng; hạn=15/11/2026 10:00; kiểm duyệt/khóa còn giữ |
| E1.1 | REJECTED | Hệ thống từ chối xóa mềm bài người khác, kể cả Mod/Admin; xử lý kiểm duyệt ở M08. Dữ liệu kết quả theo bước: Minh xóa P301 của Lan |
| E2.1 | REJECTED | Hệ thống từ chối xóa lại, không làm mới hạn khôi phục. Dữ liệu kết quả theo bước: P301 đã xóa 07/11 10:00 |
| E3.1 | SUCCESS | Hệ thống xóa mềm, ghi thời điểm/trạng thái trước Chờ duyệt và đưa bài khỏi hàng chờ Mod; không để quyết định duyệt cũ công bố bài. Dữ liệu kết quả theo bước: P301 Đã xóa; prior=Chờ duyệt; không còn trong hàng; các lần duyệt sau bị từ chối vì sai trạng thái |
| E4.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### SC-M03-016 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Hết hạn, kể cả đúng mốc 7×24h | E1.1 | FR-M03-16.03, BR-M03-35, BR-M03-36 |
| E2 | system | M2 | Bị Mod ẩn | E2.1 | FR-M03-16.04, BR-M03-35, BR-M03-36 |
| E3 | system | M2 | Không phải tác giả | E3.1 | FR-M03-16.05, BR-M03-35, BR-M03-36 |
| E4 | system | M2 | Bài không ở trạng thái Đã xóa | E4.1 | FR-M03-16.01 |
| E5 | system | M2 | Trước khi xóa, bài đang Chờ duyệt | E5.1 | FR-M03-16.01, FR-M03-16.06, BR-M03-35 |
| E6 | system | M2 | Trạng thái trước xóa là Nháp/Bị từ chối/Tự ẩn | E6.1 | FR-M03-16.01, BR-M03-35 |
| E7 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E7.1 | FR-M03-07.06 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 409 deadline elapsed | Đúng168h khôngrestore dùjobchưagắnpermanent. |
| E2 | 403 | ModHIDDEN chặnrestore. |
| E3 | 403 | Non-author chặn. |
| E4 | 409 | KhôngDELETED no-write. |
| E5 | 200 DRAFT | PriorPENDING vềDRAFT, no requeue/rescan. |
| E6 | 200 prior state | DRAFT/REJECTED/HIDDEN giữprior, khôngépPUBLISHED. |
| E7 | 401 | Guest no-write. |

### SC-M03-016 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm chủ, trạng thái Đã xóa, chưa hết 7×24h và không Bị Mod ẩn; khôi phục về trạng thái trước xóa, giữ kiểm duyệt/khóa và dữ liệu. Trả bài đã khôi phục; không tự quét lại hoặc gửi lại chỉ do khôi phục. Dữ liệu kết quả theo bước: P301 Đã đăng/Bình thường/Khóa bình luận; cờ permanent=false; không làm mất lịch sử/poll/phiếu |
| E1.1 | REJECTED | Hệ thống từ chối khôi phục; không bỏ cờ xóa hẳn hoặc gỡ kiểm duyệt. Dữ liệu kết quả theo bước: xóa01/11 10:00; yêu cầu08/11 10:00 hoặc sau; permanent=true |
| E2.1 | REJECTED | Hệ thống từ chối khôi phục; không bỏ cờ xóa hẳn hoặc gỡ kiểm duyệt. Dữ liệu kết quả theo bước: P301 Đã xóa/Bị Mod ẩn |
| E3.1 | REJECTED | Hệ thống từ chối khôi phục; không bỏ cờ xóa hẳn hoặc gỡ kiểm duyệt. Dữ liệu kết quả theo bước: Minh khôi phục P301 của Lan |
| E4.1 | REJECTED | Hệ thống không thực hiện khôi phục bài chưa ở trạng thái được khôi phục; không ghi đè trạng thái hiện hành. Dữ liệu kết quả theo bước: P301 Nháp/Đã đăng/Tự ẩn hoặc đã khôi phục trước yêu cầu này |
| E5.1 | SUCCESS | Hệ thống kiểm quyền/thời hạn và khôi phục về Nháp, không trở lại hàng duyệt cũ; muốn đăng phải gửi bài theo cổng hiện hành. Dữ liệu kết quả theo bước: prior=Chờ duyệt; P301 sau khôi phục Nháp; không gọi AI chỉ vì khôi phục |
| E6.1 | SUCCESS | Hệ thống kiểm điều kiện rồi khôi phục đúng trạng thái trước đó, không tự đổi sang Đã đăng; giữ dữ liệu/kiểm duyệt/khóa. Dữ liệu kết quả theo bước: Snapshot thay thế prior=Nháp hoặc Bị từ chối hoặc Tự ẩn; sau=đúng prior |
| E7.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |

### AUT-M03-003

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M03-003 | Bài Đã xóa đủ 7×24h tính từ deleted_at | Gắn cờ Đã xóa hẳn, không cho phục hồi, bỏ khỏi mọi chỗ thông thường kể cả tab Đã xóa. Giữ toàn bộ nội dung, tệp, poll, phiếu, lịch sử, Topic/Tag, bình luận và lượt nhắc. Phát mốc cho M02 bỏ bookmark, M12 xử lý điểm, M15 thống kê; không xóa vật lý. Vẫn cho đường xem lại hẹp SC018. | FR-M03-17.01, FR-M03-17.02, FR-M03-17.03, FR-M03-17.04, FR-M03-16.02, FR-M03-16.03, BR-M03-35, BR-M03-37 |

Kiểm kê luồng này: **11nhánh E, 13terminal rows**, 1AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Soft delete beforedeadline | Prior/time đúng, no points/bookmark/filedelete |
| IMP-02 | Restoreexact7days | now==deadline409 dùjoblag, beforeallowed |
| IMP-03 | RestorepriorPENDING | DRAFT,noqueue/rescan; lock/modretained |
| IMP-04 | Expiry vsrestore race | Lock/cycle recheck, no expiredrestore/no doublepoint |
| IMP-05 | Ownercleanupfail | Rollbackflag+points+bookmarks, no partialpermanent |
| IMP-06 | Retainedgraph | Allcontent/files/poll/comments/mentions/history giữ |
| IMP-07 | Deductionalreadyapplied | No doubletrừ/no overwritesnapshot; GAPreversalgiữ |
| IMP-08 | Read contexts | Normalroute404permanent, author/staffreview riêng |

## 11. Quyết định, source gap, dependency và trade-off

Giữ GAP-SC-M12-003 vềchuỗitrừ/hoàn lặp chưađủsource. Normal expiry/restore được thiết kế với rowlock/snapshot đểchốngtrừhai lần, khôngtựphêduyệtmọireversal. ADRQ18 đãchốt bàiđủ7ngàychỉflagpermanent, khôngpurgecontent/file. Chọnatomicownerwrites đểkhôngpermanentmàbookmark/point chưaáp; cầnđochi phíPostnhiềuvote/bookmark.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `docs/specs/fr/FR-M12.md` | 7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430 |
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/post/entity/Upvote.java` | d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944 |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 32tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 11E/13terminal và1AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
