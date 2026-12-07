# Khóa, hạ mức khóa và mở khóa bài — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:lock-unlock-post revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-014/021: tác giả hoặc staff đặt mức khóa, hạ hoặc mở khóa. Read visibility và moderation state là trục khác; full lock không xóa dữ liệu hoặc ẩn bài.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [ModerationActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/ModerationActionType.java)
- [AdminActionType.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/enums/AdminActionType.java)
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
| Khóa bình luận/toàn bộ/mở | sub | setLock(actor,id,LockLevel):PostLockView |
| Nhân tố ai khóa | out | lockedBy AUTHOR/MOD từDB, không gửi lênlàmquyền |
| Bình luận/poll/upvote cũ | out | Giữ đọc, chỉ chặn thao tác theo mức khóa |

### SC-M03-014 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Khóa bình luận cho P301 của mình. | P301 Đã đăng/Bình thường/Không khóa | M2 | FR-M03-14.01 |
| M2 | SYSTEM | Hệ thống kiểm tác giả và quyền đổi mức, đặt Khóa bình luận, ghi người khóa Lan và trả kết quả. Chặn bình luận mới, tiếp tục hiện bình luận cũ; không ẩn bài. | P301 mức=Khóa bình luận, locker=U-LAN; trạng thái đăng/kiểm duyệt giữ nguyên | END:SUCCESS | FR-M03-14.01, FR-M03-14.04, FR-M03-14.05, BR-M03-17, BR-M03-30, BR-M03-32 |

### SC-M03-021 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu mở khóa bình luận P301 do mình khóa. | level=Khóa bình luận; locker=U-LAN | M2 | FR-M03-14.07 |
| M2 | SYSTEM | Hệ thống kiểm chính tác giả và người khóa, đặt Không khóa, trả mức mới; giữ các chiều trạng thái khác và các cổng quyền không thuộc mức khóa. | P301 level=Không khóa; không tự bỏ Bị gắn cờ/Bị Mod ẩn | END:SUCCESS | FR-M03-14.07, BR-M03-32 |

## 3. Thiết kế client: composition, state, API và UML

Menu SCR-M03-02 owner/mod/locked states, không dialog xác nhận mới theo SC. Một target-level input NONE/COMMENT_LOCKED/FULLY_LOCKED từ action được chọn; không gửi lockedBy hoặc actorRole. Tác giả thấy own-unlock khi author lock, không thấy override Mod; staff có thể đặt/hạ mức. Sau response reload allowedActions của poll/comment/upvote, giữ các bình luận cũ hiển thị. Không optimistic coi đã mở khóa khi request lỗi.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostLockAction {
        +commentLockButton Button
        +fullLockButton Button
        +unlockButton Button
        +lockBadge StatusLabel
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PostLockView
        -desiredLevel LockLevel
        +load() Promise~void~
        +setPostLock(input) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getPost(postId) Promise~PostDetailView~
        +setPostLock(postId,input) Promise~PostLockView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PostLockView {
        +id number
        +lockLevel LockLevel
        +lockedBy LockedBy nullable
        +allowedActions string[]
      }
    }
    PostLockAction --> PostApi
    PostApi --> SharedApi
    PostLockAction --> PostLockView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 48input/button/select/textarea trong artboard nguồn.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostLockController → PostLockService/Impl; PostLockPolicy quyết định author/staff/lockedBy từ current grant. UserMutationAccess và GroupPostPolicy kiểm quyền theo context, không riêng một đường /mod là đủ. Post.setLock(level,by) là method domain cần thêm, chỉ thay2field lock. Không gọi AI/statistics/interaction để khóa dữ liệu lịch sử.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PostLockController {
        +setLock(actor,id,input) ApiResponse~PostLockView~
      }
    }
    namespace Service {
      class PostLockService {
        <<interface>>
        +setLock(actor,id,level) PostLockView
      }
      class PostLockServiceImpl {
        +setLock(actor,id,level) PostLockView
      }
      class UserMutationAccess {
        +lockAndRequire(actor) ActorGrant
      }
      class GroupPostPolicy {
        +requireLockAccess(post,actor) void
      }
      class PostLockPolicy {
        +authorizeAndResolve(post,actor,level) LockChange
      }
      class PostLockMapper {
        +map(post,actor) PostLockView
      }
    }
    namespace Repository {
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
        +flush() void
      }
    }
    namespace Entity {
      class Post {
        +id Long
        +lockLevel LockLevel
        +lockedBy LockedBy nullable
        +setLock(level,by) boolean
      }
    }
    PostLockController --> PostLockService
    PostLockServiceImpl ..|> PostLockService
    PostLockServiceImpl --> UserMutationAccess
    PostLockServiceImpl --> GroupPostPolicy
    PostLockServiceImpl --> PostLockPolicy
    PostLockServiceImpl --> PostLockMapper
    PostLockServiceImpl --> PostRepository
    PostRepository --> Post
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type PostLockRequest={level:'NONE'|'COMMENT_LOCKED'|'FULLY_LOCKED'}
type PostLockView={id:number;lockLevel:LockLevel;lockedBy:'AUTHOR'|'MOD'|null;allowedActions:PostAction[]}
```
PUT `/api/v1/posts/{id}/lock`:200 committed view;400 unknown enum/extra lockedBy;401invalidproof;403actor/override/full-level denied;404target khôngđủreadcontext. DBsource cólockLevel enumNONE/COMMENT_LOCKED/FULLY_LOCKED vàlockedBy enumAUTHOR/MOD nullable, khônglockedByUserId/history.

Policy matrix: ordinaryauthor NONE→COMMENT/AUTHOR, AUTHORCOMMENT→NONE/null; author gặpMODlock không đổi. Staff bấtkỳ mứcđích cho phép→MOD, NONE→null; staff trên bài mình vẫn xétstaffrole thực, không tinclientasAuthor. Group Owner/Group Mod không tự là system MODERATOR.

Không sửa publishState/modState hoặc xóa existingrows. Command comment/vote/upvote phải cùngPostlock để recheck FULL; đọc vẫnđược, bookmark/report khôngbịfull-lock chặn theoFR14.12. Sourceaudit enums không cóLOCK_POST/UNLOCK_POST; không dùngLOCK_GROUP thay thế hoặc gọiModerationEntry với reason rỗng.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Request chỉ nhận lockLevel đích, không nhận lockedBy/role. Khóa User→Post, kiểm current role, session và quyền đọc/context/nhóm liên quan.
2. Tác giả thường chỉ đặt COMMENT_LOCKED với lockedBy=AUTHOR và mở khóa do chính tác giả đặt. Không được mở/hạ khóa MOD, không tự đặt FULLY_LOCKED.
3. Staff hệ thống MODERATOR/ADMIN được đặt/hạ mức theo nguồn; GroupMod không tự là staff hệ thống. Mức còn khóa do staff đặt dùng lockedBy=MOD, kể cả actor ADMIN; source enum không có ADMIN. NONE phải đi với lockedBy=null.
4. Domain setLock chỉ thay lockLevel/lockedBy; không thay publishState/modState, không xóa phiếu/upvote/bình luận. Authorized no-op không tạo effect khác. Commit hai field cùng nhau hoặc rollback.
5. FULLY_LOCKED chặn bình luận mới, thay đổi poll và thêm/rút upvote cả bài lẫn bình luận. Bình luận cũ vẫn đọc; bookmark/report được dùng theo quyền. Các command khác phải recheck lock dưới Post lock, không tin allowedActions từ FE.
6. Audit action khóa bài chưa có trong enum hiện tại: giữ DR-POST-LOCK-AUDIT, không gán LOCK_GROUP cho Post hoặc tự thêm reason vào UI. Đặt trạng thái đích dễ retry hơn toggle nhưng vẫn cần authorization cho mỗi lần gọi.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PostLockAction
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    P->>API: getPost(postId)
    API->>H: apiFetch initial model
    H->>BE: GET /api/v1/posts/id
    BE-->>H:200 PostDetailView or denied
    H-->>API: validated initial data
    API-->>P: current model
    alt Đặt mức khóa đích
    U->>P: Đặt mức khóa đích
    P->>P: validate and capture PostLockRequest
    P->>API: setPostLock(postId,input)
    API->>H: apiFetch setPostLock
    H->>BE: PUT /api/v1/posts/id/lock
    BE-->>H: PostLockView or typed rejection
    H-->>API: numeric envelope data or error
    API-->>P: PostLockView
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

7. Actor chủ động thực hiện nhánh Đặt mức khóa đích; không chạy các nhánh khác nối tiếp vì vừa hoàn tất.

8. Dữ liệu thuộc control/state đã mô tả; single-flight pending, giữ input khi lỗi, không optimistic committed result.

9. Feature API nhận đúng PostLockRequest, actor/role từ credential chứ không body.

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
    participant C as PostLockController
    participant A as PostLockServiceImpl
    participant U as UserMutationAccess
    participant R as PostRepository
    participant G as GroupPostPolicy
    participant P as PostLockPolicy
    participant E as Post
    participant M as PostLockMapper
    C->>A: setLock(actor,id,level)
    A->>U: lockAndRequire(actor)
    U-->>A: ActorGrant
    A->>R: findByIdForUpdate(postId)
    R-->>A: current managed Post
    A->>G: requireLockAccess(post,actor)
    A->>P: authorizeAndResolve(post,actor,level)
    P-->>A: LockChange or403
    A->>E: setLock(level,resolvedBy)
    E-->>A: changed boolean
    A->>R: flush()
    A->>M: map(post,actor)
    M-->>A: PostLockView
    A-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Body chỉ enumlevel, không lockedBy hoặc reason bắt buộc tự thêm.

2. Tx khóa currentactor/sid, lấy role thật; MODERATOR/ADMIN là staff, sourceLockedBy chỉMOD/AUTHOR.

3. Guest401, account gate hiện hành, không dùng JWTrole stale.

4. Serialize với vote/comment/upvote và đổi trạng thái; missing404 abort.

5. LockLevel/lockedBy đọc DB, không nhận FE currentstate.

6. Không dùng lock endpoint để truy cập bài không có quyền/context; group restrictions qua owner.

7. Non-author nonstaff403; author cấm override lockedByMOD; full chỉstaff.

8. Stafflower/full/comment →byMOD; ordinaryauthorcomment→AUTHOR; NONE→null.

9. Chỉ update lockLevel/lockedBy; giữpublish/mod/content, không xóa phiếu/bình luận/upvote.

10. No-op authorized giữ state, không sinh notification hoặc điểm trùng.

11. Same tx, lỗi rollback2field cùng nhau, không serializedsuccess trướccommit.

12. Map lock fields và allowedActions cho quyền hiện hành, không raw staffUserId không cótrongentity.

13. FULL chặn new/withdraw upvote cảcomment vàpoll/newcomment; reading/bookmark/report vẫn cótheoquyền.

14. FE cập nhật nút từ grant mới; race command khác phải recheck lock trong own transaction.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-014 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người khóa là Mod/Admin và tác giả muốn mở hoặc đổi mức | E1.1 | FR-M03-14.09, BR-M03-32 |
| E2 | system | M2 | Người yêu cầu không là tác giả, Mod hoặc Admin | E2.1 | FR-M03-14.11 |
| E3 | system | M2 | Người không phải Mod/Admin yêu cầu Khóa toàn bộ | E3.1 | FR-M03-14.10 |
| E4 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E4.1 | FR-M03-07.06 |
| E5 | system | M1 | ACT-003 — Mod/Admin đặt Khóa bình luận. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E5.1 | FR-M03-14.02, FR-M03-14.04, FR-M03-14.05, FR-M03-14.06, FR-M03-14.12, BR-M03-30, BR-M03-31, BR-M03-32 |
| E6 | system | M1 | ACT-003 — Mod/Admin đặt Khóa toàn bộ. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E6.1 | FR-M03-14.03, FR-M03-14.04, FR-M03-14.05, FR-M03-14.06, FR-M03-14.12, BR-M03-30, BR-M03-31, BR-M03-32 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Author không override MOD lock. |
| E2 | 403 | Non-author/nonstaff no-write. |
| E3 | 403 | Full level chỉstaff, no-write. |
| E4 | 401 | Guest no-write. |
| E5 | 200 | COMMENT_LOCKED/MOD, giữ comment cũ. |
| E6 | 200 | FULLY_LOCKED/MOD, không xóa interaction cũ. |

### SC-M03-014 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm tác giả và quyền đổi mức, đặt Khóa bình luận, ghi người khóa Lan và trả kết quả. Chặn bình luận mới, tiếp tục hiện bình luận cũ; không ẩn bài. Dữ liệu kết quả theo bước: P301 mức=Khóa bình luận, locker=U-LAN; trạng thái đăng/kiểm duyệt giữ nguyên |
| E1.1 | REJECTED | Hệ thống từ chối tác giả đổi/mở khóa do Mod/Admin đặt. Dữ liệu kết quả theo bước: locker=U-MOD; actor=Lan tác giả |
| E2.1 | REJECTED | Hệ thống từ chối thao tác khóa/mở khóa bình luận của người khác. Dữ liệu kết quả theo bước: actor=Minh thường; author=Lan |
| E3.1 | REJECTED | Hệ thống từ chối đặt Khóa toàn bộ. Dữ liệu kết quả theo bước: actor=Lan tác giả nhưng không Mod/Admin |
| E4.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |
| E5.2 | SUCCESS | Hệ thống kiểm quyền rồi ghi mức khóa và người khóa là Mod/Admin hiện tại, trả kết quả; không ẩn bài. Áp chặn tương tác theo mức, giữ bình luận cũ. Dữ liệu kết quả theo bước: level=Khóa bình luận; locker=U-MOD; Khóa toàn bộ chặn cả đổi/bỏ vote và rút upvote, không chặn bookmark/báo cáo |
| E6.2 | SUCCESS | Hệ thống kiểm quyền rồi ghi mức khóa và người khóa là Mod/Admin hiện tại, trả kết quả; không ẩn bài. Áp chặn tương tác theo mức, giữ bình luận cũ. Dữ liệu kết quả theo bước: level=Khóa toàn bộ; locker=U-MOD; Khóa toàn bộ chặn cả đổi/bỏ vote và rút upvote, không chặn bookmark/báo cáo |

### SC-M03-021 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người khóa là Mod/Admin và tác giả muốn mở hoặc đổi mức | E1.1 | FR-M03-14.09, BR-M03-32 |
| E2 | system | M2 | Người yêu cầu không là tác giả, Mod hoặc Admin | E2.1 | FR-M03-14.11 |
| E3 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E3.1 | FR-M03-07.06 |
| E4 | system | M1 | ACT-003 — Mod/Admin mở hoặc hạ mức xuống Không khóa. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E4.1 | FR-M03-14.08, BR-M03-32 |
| E5 | system | M1 | ACT-003 — Mod/Admin mở hoặc hạ mức xuống Khóa bình luận. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E5.1 | FR-M03-14.08, BR-M03-32 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Author không mở/hạMODlock. |
| E2 | 403 | Non-author/nonstaff no-write. |
| E3 | 401 | Guest no-write. |
| E4 | 200 | NONE,lockedBy=null. |
| E5 | 200 | COMMENT_LOCKED,lockedBy=MOD. |

### SC-M03-021 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm chính tác giả và người khóa, đặt Không khóa, trả mức mới; giữ các chiều trạng thái khác và các cổng quyền không thuộc mức khóa. Dữ liệu kết quả theo bước: P301 level=Không khóa; không tự bỏ Bị gắn cờ/Bị Mod ẩn |
| E1.1 | REJECTED | Hệ thống từ chối tác giả đổi/mở khóa do Mod/Admin đặt. Dữ liệu kết quả theo bước: locker=U-MOD; actor=Lan tác giả |
| E2.1 | REJECTED | Hệ thống từ chối thao tác khóa/mở khóa bình luận của người khác. Dữ liệu kết quả theo bước: actor=Minh thường; author=Lan |
| E3.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |
| E4.2 | SUCCESS | Hệ thống kiểm quyền Mod/Admin rồi đặt mức mới, trả kết quả; không đổi trạng thái đăng/kiểm duyệt. Khi mức mới còn hạn chế, cập nhật người khóa theo chủ thể đặt hạn chế. Dữ liệu kết quả theo bước: level=Không khóa; không cho tác giả vượt khóa của Mod |
| E5.2 | SUCCESS | Hệ thống kiểm quyền Mod/Admin rồi đặt mức mới, trả kết quả; không đổi trạng thái đăng/kiểm duyệt. Khi mức mới còn hạn chế, cập nhật người khóa theo chủ thể đặt hạn chế. Dữ liệu kết quả theo bước: level=Khóa bình luận; không cho tác giả vượt khóa của Mod |

Kiểm kê luồng này: **11nhánh E, 13terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Author cannot overrideMOD | 403 nofieldchange, kểcảauthor làownerUI |
| IMP-02 | Staff level transitions | NONE/null,COMMENT/MOD,FULL/MOD consistent |
| IMP-03 | GroupRole vs systemrole | GroupMod không đượcsystemFullpermission |
| IMP-04 | Lock vs vote/upvote/comment race | SamePostlock, quyết địnhtheocommittedlevel |
| IMP-05 | Fullread/bookmark/report | Existingdata/read giữ, không blankpage vìfull |
| IMP-06 | Unknown lockedBy tampering | 400 noassign, resolvedfromserver |
| IMP-07 | Commit failure | Rollbacklevel+by, UIkhôngunlockoptimistic |
| IMP-08 | Audit enum mismatch | KhôngfakeLOCK_GROUP/emptyreason; theoDRmapping |

## 11. Quyết định, source gap, dependency và trade-off

DR-POST-LOCK-AUDIT: common audit source chỉ có12moderation/27admin action đã chốt, khôngLOCK_POST; FR-M03 yêu cầu khóa nhưng chưa cung cấp mapping actionpostlock trong danh mục audit. Đường khóa có thiết kế đầy đủ, phần audit nếu bắt buộc cần chủ nguồn chốt loại thao tác/reason trước code, không tự thêmUIxácnhận. Lưu enumby đơn giản đúngsource nhưng không lưu actorid chi tiết; thêmhistory/log làthayđổihợpđồng, không giả có.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `docs/specs/fr/FR-M10.md` | 3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |

### Kết quả tự review07/12/2026

- Render/--check: 4Mermaid/4SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 35tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 11E/13terminal và0AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
