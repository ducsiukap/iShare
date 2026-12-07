# Xem danh sách follower và following — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `interaction`, Thành viên 2. Một design.md cuối cùng và SVG, không chương báo cáo. Chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M02-002; FR-M02-02. Interaction owns relations; User owns mini profiles/access. Public counts và authenticated modal có quyền khác nhau.

- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [US-M02.md](../../../../../../../docs/specs/us/US-M02.md)
- [SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [US-M07.md](../../../../../../../docs/specs/us/US-M07.md)
- [SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md)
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
- [Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java)
- [Bookmark.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java)
- [Api Response.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [Api Exception Handler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [Profile Page.tsx](../../../../../../../source/frontend/src/features/user/pages/ProfilePage.tsx)
- [Post Card.tsx](../../../../../../../source/frontend/src/shared/ui/PostCard.tsx)
- [design.md](../../topic/merge-topics/design.md)
- [design.md](../../topic/delete-unused-topic/design.md)
- [design.md](../../notification/produce-dispatch-notifications/design.md)

## 2. Boundary, controls và operation suy ra

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| profile counts | in | open Dialog direction; counts từ host projection |
| dialog tabs/X/Escape | in | load direction/reset hoặc close |
| Xem tiếp | in | cursor query append |
| User Row/Follow Button | sub | profile navigation hoặc follow-unfollow-user-topic |

### SC-M02-002 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Minh chọn số Người theo dõi trên hồ sơ Lan. | Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. | M2 | FR-M02-02.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên và tài khoản đích; đọc các quan hệ giữa người dùng, loại/không đếm DEACTIVATED/BANNED; trả followers theo thời điểm bắt đầu, mới nhất trước trong ngữ cảnh hồ sơ. | Theo hướng followers: Minh, Tú; tổng 2. Theo hướng following: Minh, Tú; tổng 2. Mỗi hướng xếp theo đúng thời điểm bắt đầu quan hệ của hướng đó; không có tùy chọn ẩn danh sách.; Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. | END:SUCCESS | FR-M02-02.01, FR-M02-02.02, FR-M02-02.03, FR-M02-02.06, FR-M02-02.07, FR-M02-02.08, FR-M02-02.09, BR-M02-14, BR-M02-27, BR-M02-31 |

## 3. Client: composition, state và lớp

Profile hiển thị counts từ host User Profile projection (Guest cũng thấy khi profile được phép). Bấm count mở Follow List Dialog SCR-M02-02, mặc định tab tương ứng; hai tab Người theo dõi/Đang theo dõi và nút đóng. Guest bấm cần signin, không nhận danh sách từ count projection. Dialog mới query một tab, đổi subject/tab reset cursor/rows/generation; xem tiếp append dedup immutable user Id. Đóng/hủy giữ profile; focus về count đã mở, dialog trap focus/Escape/aria-label. User Row nhãn tên/username/avatar/link profile và own Follow Button từ batch initial state; không click row tự follow. Counts0 và empty có trạng thái rõ, không spinning mãi. Query stale/tab/viewer cũ không append. Follow Button trong row gọi luồng riêng và invalidate list/count; không copy mutation vào query.

```mermaid
classDiagram
    direction TB
    namespace View {
      class FollowListDialog {
        +subjectUsername string
        +tab FOLLOWERS_or_FOLLOWING
        -cursor string nullable
        -rows UserRowModel[]
        -model FollowListPage nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +load(input) Promise~void~
      }
    }
    namespace API {
      class InteractionApi {
        +load(input) Promise~FollowListPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class FollowListPage {
        +items UserRowModel[]
        +nextCursor string nullable
        +hasMore boolean
        +followersCount long
        +followingCount long
      }
    }
    FollowListDialog --> InteractionApi
    InteractionApi --> SharedApi
    FollowListDialog --> FollowListPage
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M02-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop--dark.dc.html): 14controls; labels chính: “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”, “Đang theo dõi”, “Theo dõi”.
- [SCR-M02-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop.dc.html): 14controls; labels chính: “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”, “Đang theo dõi”, “Theo dõi”.
- [SCR-M02-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--empty--desktop.dc.html): 12controls; labels chính: “Nhắn tin”, “”, “Bài viết”, “”, “Người theo dõi (0)”, “Đang theo dõi (1)”.
- [SCR-M02-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--guest--desktop.dc.html): 9controls; labels chính: “Theo dõi”, “”, “Bài viết”, “”, “Đăng ký”, “Đăng nhập”.
- [SCR-M02-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--loading--desktop.dc.html): 12controls; labels chính: “Nhắn tin”, “”, “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”.

## 4. Server: lớp, entity và owner

Các service interface/impl và method mới là proposed contracts; không nhận entity source là use-case implementation đã chạy.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class FollowController {
        +followers(username,cursor,principal) FollowListPage
        +following(username,cursor,principal) FollowListPage
      }
    }
    namespace Service {
      class InteractionQueryService {
        <<interface>>
        +listPeople(viewer,subject,direction,cursor) FollowListPage
        +publicPeopleCounts(subject) FollowCounts
        +followingAmong(viewer,userIds,topicIds) FollowStateMap
        +rawFollowingScope(viewer,cursor) RelationPage
      }
      class InteractionQueryServiceImpl {
        +listPeople(viewer,subject,direction,cursor) FollowListPage
        +publicPeopleCounts(subject) FollowCounts
        +followingAmong(viewer,userIds,topicIds) FollowStateMap
        +rawFollowingScope(viewer,cursor) RelationPage
      }
    }
    namespace Repository {
      class FollowRepository {
        +pageIncomingUser(subject,key,limit) RelationPage
        +pageOutgoingUsers(subject,key,limit) RelationPage
        +rawPeopleRelationPages(subject,direction,key,limit) RelationPage
        +pairsAmong(viewer,userIds,topicIds) FollowStateMap
      }
    }
    namespace Entities {
      class Follow {
        +id Long
        +followedAt Instant
        +follower User required
        +followedUser User nullable
        +topic Topic nullable
        +Follow(followedAt,follower,followedUser,topic)
      }
    }
    namespace OwnerContracts {
      class UserAccessService {
        +requireCurrent(principal) ActorContext
        +resolveIds(actor,target) LockPlan
        +lockOrdered(plan) LockedUsers
        +resolveRelationTarget(username) UserRef
        +batchActive(ids) UserProjectionMap
        +requireProfileListAccess(viewer,subject) ProfileGrant
      }
      class FollowCursorCodec {
        +decode(cursor,subject,direction,viewer) RelationKey
        +encode(key,subject,direction,viewer) String
      }
      class FollowListMapper {
        +toRows(relations,activeUsers,ownStates) UserRowModelList
      }
    }
    FollowController --> InteractionQueryService
    InteractionQueryServiceImpl ..|> InteractionQueryService
    InteractionQueryServiceImpl --> FollowRepository
    FollowController --> UserAccessService
    InteractionQueryServiceImpl --> UserAccessService
    InteractionQueryServiceImpl --> FollowCursorCodec
    InteractionQueryServiceImpl --> FollowListMapper
    namespace DTO {
      class FollowCounts {
        +followers long
        +following long
      }
      class FollowListPage {
        +items UserRowModel[]
        +nextCursor string nullable
        +hasMore boolean
        +followersCount long
        +followingCount long
      }
      class UserRowModel {
        +userId Long
        +username String
        +displayName String
        +avatarUrl String nullable
        +following boolean
      }
      class RelationKey {
        +followedAt Instant
        +id Long
      }
    }
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và field mapping

GET /api/v1/users/{username}/followers?cursor= and /following?cursor= →200 Api Response<Follow List Page>. Proposed page size20, raw batch200, both configurable bounded per query, no totalpopulation cap. Malformed/cross-subject/direction/viewer cursor400, Guest 401, inaccessible subject DEACTIVATED/DELETED404, owner failure503. Subject BANNED không blanket403: FR-M02-02.04 không yêu cầu chặn đọc danh sách đó; current viewer gate vẫn áp dụng. `FollowCounts` được User Profile owner compose qua public People Counts, không thêm public count/list endpoint cho Guest. Counts là User ACTIVE peers, following không gồm Topic.

Follow List Page fields như UML; User Row chỉ public mini profile User owner cung cấp + viewer-own following state. Không role/email/status/private biography. Relation order followed At DESC,id DESC. Incoming filter followed_user_id=subject, outgoing filter follower_id=subject AND followed_user_id IS NOT NULL; không JOIN users. Tuple cursor `(followed_at,id)<(:ts,:id)` và ORDER BY tương ứng, bind params, limit. Cursor opaque integrity-checked theo common mechanism đề xuất, bound subject/direction/viewer, chứa last returned raw relation key; không offset trên subset đã lọc. User IDs batch Active → map eligible ACTIVE. Scan raw batches tới 20 eligible +1 lookahead hoặc EOF, next Cursor từ last returned eligible row; không advance qua lookahead chưa trả. Không có next nếu không còn eligible, dù raw còn inactive; lúc đó đã scan tới EOF. Re-activation làm peer hiện lại với timestamp gốc. Counts phải scan **toàn bộ** relation space cùng read snapshot, theo batch và cộng active peers; không count trang đầu hoặc count(raw) gồm inactive. UI list/count cùng request RO repeatable-read nếu owners cùng DB và join tx; không hứa snapshot giữa nhiều HTTP requests.

following Among dùng own relation state (không UI ACTIVE filter cho raw User/Topic state); raw Following Scope để Discovery áp dụng Post visibility riêng. Notification recipient queries cũng không reuse public People Counts/list filtering: BANNED/DEACTIVATED recipients vẫn có policy lưu Notice của Notification. Giao các port này cho caller qua explicit contract, không SQL join follows của Discovery/Notification.

### Baseline và quyền sở hữu

FR-M02 v1.6 và FR-M07 v1.5 đã chốt; US còn Chờ duyệt, SC v1.5 Đang soạn. ARCH v0.11, ADR001/003 và PLAN002 giao Follow/Bookmark cho Interaction TV2; upvote thuộc Post, Notification thuộc TV1. Interaction sở hữu bảng follows/bookmarks. Không thêm Follow History để thay lịch sử Notification được giữ vô thời hạn.

Checkout mới có entity/association helpers/package-info của Interaction, chưa có nghiệp vụ hoàn chỉnh. Profile Page hiện dùng Placeholder Page; Post Card Props chưa có action Bookmark. Các service, DTO, owner ports, constraints và frontend components trong tài liệu là đích cần triển khai, chưa phải bằng chứng chạy được. Constructor thực tế: `Follow(Instant,User,User nullable,Topic nullable)` và `Bookmark(Instant,User,Post)`. Constructor chỉ dùng khi tạo mới; hydration repository là implicit. Cần đo SQL do association helpers có thể khởi tạo inverse collections lớn.

HTTP dùng numeric `ApiResponse<T>={code:number,message:string,data:T}`, code khớp HTTP status, validation `data.errors:[{field,message}]`; không thay bằng Problem Detail hoặc mã lỗi chuỗi. Principal/session/current role/account/consent do User owner cấp, không lấy actor Id/role từ request body. MOD/ADMIN cũng chỉ thay quan hệ cá nhân của chính mình. Guest xem được public Follow Counts trên profile hợp lệ, nhưng không được mở danh sách hoặc mutation cá nhân.

Required writes trong cùng workflow transaction; không REQUIRES_NEW tách Follow khỏi required Notification hoặc tách cleanup khỏi lifecycle. SSE sau commit, lỗi delivery không đảo committed outcome. Follow/Bookmark không gửi email, không tự phát điểm, audit hoặc Trending job. Không thêm eventbus/outbox/@Async/Flyway.

### Persistence, khóa và query

Follow phải có đúng một trong followed_user_id/topic_id, follower bắt buộc và không self-follow. Constructor/schema hiện chưa đủ XOR/unique: bổ sung validation tuple trước khi gọi association helpers, DB `CHECK(num_nonnulls(followed_user_id,topic_id)=1)`, self-check và hai unique pair `(follower_id,followed_user_id)`, `(follower_id,topic_id)`. Postgre SQL NULL distinct phù hợp hai loại target. Bookmark unique `(user_id,post_id)`. Không thêm target Type column khi hai FK đã biểu diễn đủ. Schema/Hibernate update phải được kiểm trên database thật; dữ liệu trùng cũ cần xử lý có kiểm soát. Không catch constraint violation rồi tiếp tục một transaction rollback-only.

Preplan mọi User ID qua owner, khóa theo ID tăng dần trước Post/Topic/Interaction rows. Save Bookmark khóa actor/author rồi Post và recheck quyền; un-save chỉ xóa own pair, không yêu cầu mở Post. Follow Topic dùng `ClassificationMutationGuard.tryShared()`; merge/delete dùng try Exclusive theo [hợp đồng Topic](../../topic/merge-topics/design.md). Chỉ try, busy 409 abort trước write, không chờ guard theo vòng ngược. Merge xóa source duplicates trước rồi UPDATE remaining FK, không insert lại Follow hoặc lấy User lock muộn.

Interaction chỉ query bảng mình sở hữu. Dòng JOIN users.status cũ ở ARCH §5.13 mâu thuẫn ADR003Q05; gen code theo ADR003 bằng batch User owner ports. Public people list/count chỉ gồm peer ACTIVE. Feed/Notification dùng raw relation scope và policy của caller; không áp bộ lọc UI ACTIVE cho mọi consumer. Batch tối đa200 IDs/raw page200 là đề xuất kỹ thuật có thể cấu hình, không cap tổng quan hệ. List scan tới đủ eligible/lookahead hoặc EOF; count phải scan toàn bộ population.

### Package và thứ tự gen code

- HTTP adapters: `vn.ishare.interaction.controller.FollowController`, `BookmarkController`; chỉ parse/validate, principal và gọi use case, không SQL/transaction business trong controller.
- Services: interface trong `vn.ishare.interaction.service.interfaces`, implementation trong `service.impl`; repositories trong `interaction.repository`, DTO request/response trong `interaction.dto.request/response`, mapper trong `interaction.mapper`. Các lớp trong UML là tập con theo luồng; gộp methods cùng class khi triển khai toàn module, không tạo một service cùng tên ở mỗi folder tài liệu.
- `FollowWorkflow`/`BookmarkWorkflow` và tích hợp User/Content/Topic thuộc package workflow theo ARCH; owner ports đặt trong module sở hữu. `AfterCommitDelivery` là adapter đề xuất cho receipt của Notification, không một nguồn Notification thứ hai hoặc SSE stream thứ hai.
- Frontend: `features/interaction/api.ts`, `queries.ts`, `components/*` ghép vào màn hình User/Post/Topic; không thêm page/route khi chỉ cần control.
- Làm theo thứ tự: schema validation/unique được chốt → owner ports + DTO/cursor codec → own repositories → service/workflow transaction → HTTP mapper → FE state/controls → chạy các IMP với Postgre SQL/browser. Không coi danh sách IMP ở đây là tests đã chạy.

### Cursor và lỗi chung

Đề xuất cursor base64url(payload)+HMAC-SHA256, payload `{v:1,scope,ownerOrSubjectId,direction,viewerId,lastAt,lastId}`; Bookmark scope không direction, Follow scope có direction. Secret thuộc server config, không trả ra FE, không lấy từ username hoặc token client. Decode kiểm version/scope/binding/signature/Instant/positive ID, constant-time compare và query bind parameters; invalid 400. Page query không có cursor bắt đầu từ đầu. Không dựa opaque encoding để cấp quyền: mỗi request vẫn check current principal/profile grant. Secret rotation làm cursor cũ 400, UI refetch trang đầu sau xác nhận; không silently đổi subject.

Read request dùng RO REPEATABLE_READ khi owner ports cùng database và propagation REQUIRED; không override isolation bên trong một transaction đã mở. Workflow/API entry mở transaction tương ứng trước owner calls. Mutation không cần giữ snapshot qua HTTP; User/Post/guard locks và unique bảo vệ current write invariants. Deadlock/locktimeout rollback toàn request, numeric 409 hoặc 503 theo common adapter được cấu hình; không success một phần. Downstream lỗi không được đổi thành tập rỗng hoặc grant mặc định.

Subject grant được kiểm **bên trong** transaction của listPeople, không chỉ dựa precheck ở controller. publicPeopleCounts cũng lấy User owner profile/count grant trong snapshot trước scan; Guest không nhận list.

## 6. Thực thi, transaction, failure và trade-off

Controller current viewer→User require Profile List Access và subjectref; Query service chỉ đọc own follows. Một RO repeatable-read request chứa list scan, owner batch active profiles, counts scan và batch own relation flags. User owner methods propagation REQUIRED, không REQUIRES_NEW/read-uncommitted phá snapshot. Không một gọi profile một row, không FE N+1 HTTP. Mapping giữ order của relation, không order map/alpha. Empty rawbatch/filteredbatch không đồng nghĩa toàn bộ empty; scan tiếp đến EOF. Count cache nếu có không thay exact result mà chưa định nghĩa invalidation—baseline chưa cache.

Trade-off: full scan +batch owner giữ module boundary và exact active counts nhưng O(n) với người nhiều followers. Cross-owner JOIN/denormalized status ở Interaction nhanh hơn nhưng vi phạm ADR003 hoặc cần synchronization state chưa được thiết kế. Chọn batch exact trước, đo SQL/timing rồi tối ưu owner-supported bulk projection hoặc readmodel qua quyết định riêng. API không cap1000 để làm số đẹp. Pagination live có thể thay đổi khi peer state đổi giữa request; FE dedup và refresh counts/list khi mutation, không tuyên bố immutable snapshot xuyên phiên.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as FollowListDialog
    participant A as InteractionApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Mở dialog/chuyển tab/xem tiếp
    U->>P: load(input)
    P->>A: load(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/users/{username}/followers?cursor= OR /following?cursor=
    S-->>H: FollowListPage or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: FollowListPage
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Mở dialog/chuyển tab/xem tiếp truyền Follow List Query theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. Base URL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retry After Seconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như Api Response.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as FollowController
    participant U as UserAccessService
    participant Q as InteractionQueryService
    participant K as FollowCursorCodec
    participant R as FollowRepository
    participant M as FollowListMapper
    C->>U: requireCurrent(principal)
    C->>Q: listPeople(viewer,subject,direction,cursor)
    Q->>U: requireProfileListAccess(viewer,subject)
    Q->>K: decode(cursor,subject,direction,viewer)
    loop raw batches until enough eligible plus lookahead or EOF
    Q->>R: rawPeopleRelationPages(subject,direction,key,200)
    Q->>U: batchActive(ids)
    U-->>Q: active mini profiles
    end
    Q->>Q: publicPeopleCounts(subject)
    loop each direction to EOF
    Q->>R: rawPeopleRelationPages(subject,direction,key,200)
    Q->>U: batchActive(ids)
    end
    Q->>R: pairsAmong(viewer,userIds,topicIds)
    Q->>M: toRows(relations,activeUsers,ownStates)
    Q->>K: encode(key,subject,direction,viewer)
    Q-->>C: FollowListPage
```

[![Sequence — server-follow-list](diagrams/server-follow-list.svg)](diagrams/server-follow-list.svg)

<!-- sequence-steps:authored:start -->

1. Guest 401, counts trên host vẫn không trả private list.

2. Bắt đầu listPeople trong RO REPEATABLE_READ transaction; không cấp quyền từ snapshot ngoài transaction.

3. Trong snapshot đó, User owner kiểm subject và current viewer; DEACTIVATED/DELETED từ chối, BANNED subject không tự bị chặn.

4. Kiểm binding, malformed400 trước query.

5. Own follows only, User peers; followed At/id descending.

6. Batch User owner lọc peer ACTIVE, giữ raw relationship không DELETE.

7. Giữ raw key/order và lookup ID, không N+1.

8. Scan toàn bộ hai hướng cùng snapshot, không lấy size trang.

9. Không giới hạn tổng dân số relation.

10. Count chỉ active User peers; Topic không đi vào population.

11. Một batch trạng thái own Follow cho User Row, không một query mỗi row.

12. Bảo toàn relation ordering, không expose raw account status.

13. Key từ last returned eligible, không bỏ lookahead.

14. Items +counts +cursor; empty hợp lệ200.

<!-- sequence-steps:authored:end -->

## 9. Trace E, terminal, AUT và giới hạn nguồn

### SC-M02-002 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | Người xem chọn Đang theo dõi thay vì Người theo dõi | 200 | Following chỉ people ACTIVE, không Topic |
| E2 | Tài khoản đích DEACTIVATED hoặc DELETED | 404 | Không list/count payload private subject DEACT/DELETED |
| E3 | Hà/Bình đã trở lại ACTIVE và các quan hệ vẫn còn | 200 | Peer active lại xuất hiện với followed At gốc |
| E4 | Không có quan hệ đủ điều kiện sau lọc | 200 | Empty rows, counts0, cursor null |
| E5 | ACT-001 — ACT-001 Guest chọn một trong hai số; thay toàn bộ M1→M2. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 401 | Guest không list, public count projection vẫn hợp lệ |

### SC-M02-002 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và tài khoản đích; đọc các quan hệ giữa người dùng, loại/không đếm DEACTIVATED/BANNED; trả followers theo thời điểm bắt đầu, mới nhất trước trong ngữ cảnh hồ sơ. Dữ liệu kết quả theo bước: Theo hướng followers: Minh, Tú; tổng 2. Theo hướng following: Minh, Tú; tổng 2. Mỗi hướng xếp theo đúng thời điểm bắt đầu quan hệ của hướng đó; không có tùy chọn ẩn danh sách.; Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. |
| E1.2 | SUCCESS | Hệ thống trả following là những người Lan theo dõi, chỉ người dùng, không Topic/bài; áp lọc và thứ tự theo thời điểm bắt đầu theo dõi của từng quan hệ. Dữ liệu kết quả theo bước: Theo hướng followers: Minh, Tú; tổng 2. Theo hướng following: Minh, Tú; tổng 2. Mỗi hướng xếp theo đúng thời điểm bắt đầu quan hệ của hướng đó; không có tùy chọn ẩn danh sách.; Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. |
| E2.1 | REJECTED | Hệ thống không hiển thị danh sách theo dõi của tài khoản đó. Dữ liệu kết quả theo bước: U-LAN DEACTIVATED/DELETED; không lộ danh sách |
| E3.1 | SUCCESS | Hệ thống hiển thị và đếm lại Hà/Bình; không tạo mới quan hệ và vẫn xếp theo thời điểm bắt đầu ban đầu. Dữ liệu kết quả theo bước: Hà: 08/11 08:30, Bình: 06/11 10:00; followers Minh,Hà,Tú,Bình; tổng=4 |
| E4.1 | SUCCESS | Hệ thống trả danh sách người theo dõi đã chọn là rỗng, số đếm bằng 0; không tự tạo quan hệ hoặc nêu một lỗi không có trong nguồn. Dữ liệu kết quả theo bước: followers=[]; count=0; snapshot không có quan hệ ACTIVE |
| E5.2 | REJECTED | Hệ thống yêu cầu đăng nhập, chưa mở danh sách; Guest vẫn được xem hai con số trên hồ sơ. Không tự đăng nhập hoặc thêm UC login vào hành trình. Dữ liệu kết quả theo bước: U-LAN ACTIVE; Guest chưa có phiên; hai số 2/2 |

RULE-M02 theo US-M02 về quyền profile/own Bookmark/state/listorder; RULE-M07 theo US-M07 về Follow/first notice. AUT của owner khác là handoff, không chuyển ownership hoặc tự tạo cron. GAP bio counter M02-001, security self M07-001 và proposal M07-003 không thuộc các luồng này. GAP-M07-002 chỉ ảnh hưởng bắt đầu Follow DEACTIVATED; NOTE-M02-04 chưa chốt unbookmark absent/network/storage behavior. Không tự đổi source status hoặc biến IMP thành SC nguồn.

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Dùng Postgre SQL thật kiểm unique/FK/locks/rollback, browser kiểm focus/generation/current account và fake delivery để không gửi email/SSE thật khi kiểm tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Raw batch đầu toàn inactive, sau có ACTIVE | Không empty sai hoặc thiếu eligible rows |
| IMP-02 | 201+quan hệ, Topic xen vào outgoing | Full active usercounts, Topic excluded |
| IMP-03 | Peer deactivate/reactivate | Relation/timestamp không thay; list hide/reappear |
| IMP-04 | Guest counts vs modal | Counts public, list401 |
| IMP-05 | BANNED subject vs BANNED peer | Subject không blanketdeny; peer bị lọc ACTIVE |
| IMP-06 | Cursor tab/viewer/subject tampered | 400, không leak list |
| IMP-07 | Owner projection lỗi | 503, không giả empty |
| IMP-08 | Concurrent account state update | Consistent per request snapshot, live next request |
| IMP-09 | Bấm Follow trong row | Không mở hồ sơ; ack invalidate lists/counts |

## 11. Quyết định và dependency cần review

Không có GAP riêng chặn thiết kế truy vấn. Phương án được chọn là batch owner ports +full exact count scan; bỏ dòng JOIN users.status cũ trong ARCH khi gen code theo ADR003. Ports mới là đích triển khai, chưa đo hiệu năng runtime.

Điểm còn mở: Không có điểm mở riêng chặn bước tài liệu; owner contracts vẫn cần implement và nghiệm thu tích hợp..

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 2 sequence có diễn giải authored 1..N ngày 07/12/2026; đã xem preview trên nền tối. Audit 40 liên kết, snapshot SHA-256 và đối chiếu method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu; chưa compile application hoặc chạy PostgreSQL/browser runtime, user review pending. Hoàn tất bước tài liệu và tự review kỹ thuật; chưa nghiệm thu code.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `docs/specs/us/US-M02.md` | 602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6 |
| `docs/specs/scenarios/M02/SC-M02.md` | e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M07.md` | a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9 |
| `docs/specs/scenarios/M07/SC-M07.md` | eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203 |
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
| `source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java` | a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8 |
| `source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java` | f0f8f4d7d49c6453abb34640838598105452bcefa67fa3d3f217a75b5c2804dd |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/frontend/src/features/user/pages/ProfilePage.tsx` | f30e6dcd02f9ddd70d53abfd6dfbe5e783ba9f03fcf01caadb49255de79ad398 |
| `source/frontend/src/shared/ui/PostCard.tsx` | d80d5a1a8a52eae8348a51e4cad9704f0d7cc0730d8bff3606a544431805d22b |
| `.agents/.gpt/system_analysis/output/class-design/topic/merge-topics/design.md` | f30c5a186e30012dc454bf0d1ec2103cb773be0c80fd99c985d026a1b9fa3507 |
| `.agents/.gpt/system_analysis/output/class-design/topic/delete-unused-topic/design.md` | 47a0009f0d96cac0d2e7b026a08b8601735c57667473c06760dbbdf1cb8b718b |
| `.agents/.gpt/system_analysis/output/class-design/notification/produce-dispatch-notifications/design.md` | d0657a578b443cf93febdd96a8c7b6677654400fede5c6dd39ab55c75f2696a3 |
