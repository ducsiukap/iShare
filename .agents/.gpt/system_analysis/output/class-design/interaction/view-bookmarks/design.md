# Xem danh sách Bookmark cá nhân — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `interaction`, Thành viên 2. Một design.md cuối cùng và SVG, không chương báo cáo. Chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M02-007, FR-M02-07. Danh sách riêng owner; retained-unavailable placeholders là yêu cầu chức năng, không data rác để filter bỏ.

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
| own profile tab Đã lưu | in | GET /me/bookmarks |
| Xem tiếp | in | raw bookmark keyset |
| visible card | out | Post read via normal route |
| placeholder Bỏ lưu | sub | bookmark-unbookmark-post |
| lifecycle permanent | sub | cleanup-and-transfer-relations trước đọc |

### SC-M02-007 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở tab Bookmark trên hồ sơ của mình. | U-LAN có ba bookmark trong D-BOOK | M2 | FR-M02-07.01 |
| M2 | SYSTEM | Hệ thống kiểm đúng chủ đang có phiên; lấy bookmark còn tồn tại, áp UC-M02-008 theo khả năng xem từng bài. Trả danh sách mới nhất trước theo thời điểm lưu; bài tạm không xem được có dòng thay thế đúng vị trí, không kèm lý do và vẫn cho bỏ lưu. | Lan lưu P201 lúc 08/11 10:00, P202 lúc 07/11 09:00, P203 lúc 06/11 08:00. P201/P203 xem được, P202 tạm bị ẩn. Thứ tự theo lưu: P201, dòng Nội dung không tồn tại (P202), P203; lý do ẩn chỉ là dữ liệu kiểm tra, không trả trong dòng hiển thị. | END:SUCCESS | FR-M02-07.01, FR-M02-07.03, FR-M02-07.04, FR-M02-07.07, BR-M02-23, BR-M02-29, BR-M02-31 |

## 3. Client: composition, state và lớp

Tab Đã lưu chỉ trên own profile `/u/:username?tab=bookmark`; owner Tab là UX, backend luôn/me và principal. Các artboard owner-bookmark-empty là empty UI thực có; state unavailable placeholder từ FR/SC không mặc định source đã có màn riêng. Bookmark List map discriminated union VISIBLE hoặc UNAVAILABLE. VISIBLE dùng Post Card cùng props owner Post projection; UNAVAILABLE chỉ dòng “Nội dung không tồn tại” và Bỏ lưu, không avatar/title/tóm tắt/reason/private URL. Giữ mỗi slot trong đúng saved At order, không filter rows hoặc đánh lại thứ tự theo Post created At. Bỏ lưu gọi Bookmark Button riêng, success remove đúng item và invalidate; navigation không gọi save. Loadmore append cursor +dedup bookmark Id, mới login reset cả dữ liệu/cursor/epoch; empty chỉ khi thực sự không row, không khi có toàn placeholder. 401clear data/signin;503 hiển thị retry giữ danh sách cũ không biến thành empty. Xem tiếp là GET retry được, không tự retry mutation.

```mermaid
classDiagram
    direction TB
    namespace View {
      class BookmarkList {
        +ownerTab boolean
        -cursor string nullable
        -rows BookmarkItem[]
        -model BookmarkPage nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +load(input) Promise~void~
      }
    }
    namespace API {
      class InteractionApi {
        +load(input) Promise~BookmarkPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class BookmarkPage {
        +items BookmarkItem[]
        +nextCursor string nullable
        +hasMore boolean
      }
    }
    BookmarkList --> InteractionApi
    InteractionApi --> SharedApi
    BookmarkList --> BookmarkPage
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M02-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned--desktop.dc.html): 8controls; labels chính: “3”, “2”, “MA”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--banned-following--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned-following--desktop.dc.html): 9controls; labels chính: “2”, “MA”, “Đang theo dõi”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop--dark.dc.html): 9controls; labels chính: “2”, “MA”, “Theo dõi”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop.dc.html): 9controls; labels chính: “2”, “MA”, “Theo dõi”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--empty--desktop.dc.html): 9controls; labels chính: “2”, “MA”, “Theo dõi”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--guest--desktop.dc.html): 6controls; labels chính: “Tìm kiếm”, “Đăng nhập”, “Đăng ký”, “Theo dõi”, “”, “Bài viết”.
- [SCR-M02-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--loading--desktop.dc.html): 5controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”.
- [SCR-M02-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--long--desktop.dc.html): 10controls; labels chính: “TN”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”, “Đã xóa”, “Bỏ lưu”.
- [SCR-M02-01--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--mod--desktop.dc.html): 9controls; labels chính: “”, “M”, “Gỡ ban”, “Nhắn tin”, “”, “Bài viết”.
- [SCR-M02-01--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--not-found--desktop.dc.html): 6controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Về trang chủ”.
- [SCR-M02-01--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner--desktop.dc.html): 9controls; labels chính: “2”, “PL”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”, “Đã xóa”.
- [SCR-M02-01--owner-bookmark-empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-bookmark-empty--desktop.dc.html): 9controls; labels chính: “2”, “PL”, “Sửa hồ sơ”, “Bài viết”, “Bookmark”, “Đã xóa”.
- [SCR-M02-01--owner-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html): 11controls; labels chính: “Sửa hồ sơ”, “Bài viết”, “Bookmark”, “Đã xóa”, “Khôi phục”, “Khôi phục”.
- [SCR-M02-01--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--visitor--desktop.dc.html): 9controls; labels chính: “2”, “MA”, “Đang theo dõi”, “Nhắn tin”, “”, “Bài viết”.

## 4. Server: lớp, entity và owner

Các service interface/impl và method mới là proposed contracts; không nhận entity source là use-case implementation đã chạy.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class BookmarkController {
        +listMine(cursor,principal) BookmarkPage
      }
    }
    namespace Service {
      class InteractionQueryService {
        <<interface>>
        +listBookmarks(viewer,cursor) BookmarkPage
        +bookmarkedAmong(viewer,postIds) BookmarkStateMap
      }
      class InteractionQueryServiceImpl {
        +listBookmarks(viewer,cursor) BookmarkPage
        +bookmarkedAmong(viewer,postIds) BookmarkStateMap
      }
    }
    namespace Repository {
      class BookmarkRepository {
        +pageOwn(userId,key,limit) BookmarkSlice
        +pairsAmong(userId,postIds) BookmarkStateMap
      }
    }
    namespace Entities {
      class Bookmark {
        +id Long
        +savedAt Instant
        +user User required
        +post Post required
        +Bookmark(savedAt,user,post)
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
      class PostBookmarkProjectionService {
        +batchForBookmarks(viewer,postIds) PostBookmarkProjectionMap
      }
      class BookmarkCursorCodec {
        +decode(cursor,ownerId) BookmarkKey
        +encode(key,ownerId) String
      }
      class BookmarkListMapper {
        +mapSlots(bookmarks,projections) BookmarkItemList
      }
    }
    BookmarkController --> InteractionQueryService
    InteractionQueryServiceImpl ..|> InteractionQueryService
    InteractionQueryServiceImpl --> BookmarkRepository
    BookmarkController --> UserAccessService
    InteractionQueryServiceImpl --> PostBookmarkProjectionService
    InteractionQueryServiceImpl --> BookmarkCursorCodec
    InteractionQueryServiceImpl --> BookmarkListMapper
    namespace DTO {
      class BookmarkPage {
        +items BookmarkItem[]
        +nextCursor string nullable
        +hasMore boolean
      }
      class BookmarkItem {
        +bookmarkId Long
        +postId Long
        +savedAt Instant
        +kind VISIBLE_or_UNAVAILABLE
        +card PostCardProjection nullable
        +label String nullable
      }
      class PostBookmarkProjection {
        +postId Long
        +kind VISIBLE_TEMPORARY_or_PURGED
        +card PostCardProjection nullable
      }
      class BookmarkKey {
        +savedAt Instant
        +id Long
      }
    }
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và field mapping

GET /api/v1/me/bookmarks?cursor= →200 Api Response<Bookmark Page>. Current owner from principal; **không userid/usernamequery thay authority**, query ngoại lai/unsupported400 thay vì silent impersonation. Guest 401; current Useraccess restriction403. Cố đọc Bookmark người khác bằng profile tab không cấp quyền kể cả ADMIN; không public endpoint cho foreign owner. Cursor bound owner, invalid 400; owner downstream error/invariant permanent orphan503.

Raw query bookmarks WHERE user_id=:actor AND (saved_at,id)<(:ts,:id) ORDER BY saved_at DESC,id DESC LIMIT21 (technical page 20 +lookahead). Không join/filter Posts trước pagination. Chọn20 raw Bookmark, post IDs batch Post Bookmark Projection Service. Owner service kiểm trạng thái/quyền hiện tại của viewer với Post/author/Group; trả đủ typed result mỗi request ed ID. Mapping theo raw order, không map iterationorder.

Wire Bookmark Item union: VISIBLE={bookmark Id,post Id,saved At,kind:'VISIBLE',card:Post Card Projection,label:null}; UNAVAILABLE={bookmark Id,post Id,saved At,kind:'UNAVAILABLE',card:null,label:'Nội dung không tồn tại'}. Bookmark Id cho FE key, post Id đã có trong own stored relation để DELETE—not Post read grant. Không trả private title/author/group/reason/tombstonecontext. Post card projection lấy Post owner, đúng schema Post Card Props hiện có (title,href,excerpt,author,time,grade,group,topics,tags,upvotes,comments/status theo readgrant); không JPAserialization/cached private payload. New optional bookmark actionslot cần Post/UIowner bổ sung, không coi current Post Card đã hỗ trợ.

TEMPORARILY_UNAVAILABLE gồm Post tạm mất viewability, author DEACTIVATED, Group privacy/quyền thay đổi theo owner: **giữ Bookmark +saved At**, hiện placeholder. Quyền trở lại map VISIBLE cùng vị trí. FULLY_LOCKED không tự làm mất view nếu Post owner vẫnviewable. PERMANENTLY_PURGED(Post permanent hoặc author DELETED) và Bookmark owner DELETED thuộc required cleanup lifecycle AUT-M02-003; sau committed transition bình thường không còn raw row. GET read-only, không tự DELETE và không giả job đã chạy. Nếu legacydata trái invariant vẫn row nhưng Post owner PURGED:503 +internal repairdiagnostic, không trả misleading temporaryplaceholder hoặc im lặng drop slot. Downstream thiếu ID/exception là503, không đoán privacy vì owner failure.

next Cursor từ last returned raw Bookmark(sat,id), has More từ raw 21st. Không tổng count được yêu cầu, không fakevisiblecount hay count 20. Nhiều trang live không immutable snapshot; FE dedup bookmark Id và refresh khi own save/delete. Post projections trong same RO repeatable-read nếu cùng DB, không foreign SQL trong Interaction.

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

## 6. Thực thi, transaction, failure và trade-off

Read current owner, validatecursor, ownraw page→single batch owner projection→map every slot→return. Không cần write User/Post locks chỉ để query, RO snapshot đủ consistency trong một request. Post/Group access luôn được owner kiểm hiện tại, Interaction không cache private card qua quyền thay đổi. Batch permanent orphan là invariantfailure kỹ thuật phải báo nội bộ, không log private body/token; fix thuộc cleanup-contract và repair có kiểm soát.

Trade-off: raw page giữ placeholder/order đúng nguồn và chỉ một batch Post query, nhưng có thể một trang toàn placeholder; đó là kết quả hợp lệ. Visible-only pagination trông ngắn hơn nhưng làm mất lịch sử đã lưu và vi phạm FR-M02-07. Read-only GET +atomic lifecycle cleanup tránh destructive read/retry và số lượng placeholder sai; async cleanup rẻ hơn transaction dài nhưng có cửa sổ trái yêu cầu permanent deletion, chưa được chọn. Lifecycle largevolume cần đo nhưng không tự bỏ strictness/tạo Scheduler.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as BookmarkList
    participant A as InteractionApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Mở tab đã lưu/xem tiếp
    U->>P: load(input)
    P->>A: load(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/me/bookmarks?cursor=
    S-->>H: BookmarkPage or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: BookmarkPage
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Mở tab đã lưu/xem tiếp truyền Own Bookmark Query theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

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
    participant C as BookmarkController
    participant U as UserAccessService
    participant Q as InteractionQueryService
    participant K as BookmarkCursorCodec
    participant R as BookmarkRepository
    participant P as PostBookmarkProjectionService
    participant M as BookmarkListMapper
    C->>U: requireCurrent(principal)
    C->>Q: listBookmarks(viewer,cursor)
    Q->>K: decode(cursor,ownerId)
    Q->>R: pageOwn(userId,key,21)
    Q->>P: batchForBookmarks(viewer,postIds)
    P-->>Q: typed projection map
    break owner failure or permanent orphan invariant
    Q-->>C: numeric 503
    end
    Q->>M: mapSlots(bookmarks,projections)
    Q->>K: encode(key,ownerId)
    Q-->>C: BookmarkPage
```

[![Sequence — server-bookmark-list](diagrams/server-bookmark-list.svg)](diagrams/server-bookmark-list.svg)

<!-- sequence-steps:authored:start -->

1. Current owner, không query actor khác.

2. RO transaction, foreign profile tab không authority.

3. Kiểm signed/bound cursor trước query.

4. Own raw rows sorted saved At/id, chưa lọc Post.

5. Một owner batch cho20 rows; access/author/group do Post owner.

6. Đủ result mỗi ID:VISIBLE/TEMPORARILY_UNAVAILABLE/PERMANENTLY_PURGED.

7. Không giả empty, không leak reason hoặc mutate GET; repair thuộc lifecycle.

8. VISIBLE card hoặc safe placeholder cùng position/saved At; không drop unavailable.

9. Key raw last row, raw lookahead quyết định has More.

10. Privateown only; all placeholder cũng không empty, card null khôngserialized metadata.

<!-- sequence-steps:authored:end -->

## 9. Trace E, terminal, AUT và giới hạn nguồn

### SC-M02-007 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | Người yêu cầu khác chủ danh sách hoặc phiên không xác định được chủ | 401/403 | Guest 401; foreign owner không quyền403 nếu có entrypoint, /me không nhận owneroverride |
| E2 | P202 xem được trở lại và không có lưu/bỏ lưu xen giữa | 200 | Quyền trở lại hiệncard đúng saved At/slot |
| E3 | P202 bị xóa hẳn hoặc tác giả chuyển DELETED | 200 sau lifecycle commit | AUT cleanup row mất, không permanent placeholder; invariantlegacy503 |
| E4 | Tại EP-BOOKMARK-REMOVE, Lan chọn bỏ lưu dòng thay thế sau khi xem danh sách | Handoff DELETE200 | Bỏ lưu placeholder qua own pair không Post readgrant |
| E5 | Chủ tài khoản không có bookmark nào còn tồn tại | 200 | items[], cursor null; không rows thật |
| E6 | ACT-001 — Guest yêu cầu danh sách Bookmark riêng tư; thay toàn bộ M1→M2. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 401 | Không list/data, signin |

### SC-M02-007 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm đúng chủ đang có phiên; lấy bookmark còn tồn tại, áp UC-M02-008 theo khả năng xem từng bài. Trả danh sách mới nhất trước theo thời điểm lưu; bài tạm không xem được có dòng thay thế đúng vị trí, không kèm lý do và vẫn cho bỏ lưu. Dữ liệu kết quả theo bước: Lan lưu P201 lúc 08/11 10:00, P202 lúc 07/11 09:00, P203 lúc 06/11 08:00. P201/P203 xem được, P202 tạm bị ẩn. Thứ tự theo lưu: P201, dòng Nội dung không tồn tại (P202), P203; lý do ẩn chỉ là dữ liệu kiểm tra, không trả trong dòng hiển thị. |
| E1.1 | REJECTED | Hệ thống từ chối hiển thị danh sách Bookmark, không trả các dòng hoặc metadata riêng tư. Dữ liệu kết quả theo bước: Minh yêu cầu Bookmark của Lan hoặc yêu cầu không có phiên hợp lệ |
| E2.1 | SUCCESS | Hệ thống trả lại nội dung P202 thay dòng Nội dung không tồn tại ở vị trí cũ theo thời điểm lưu, không coi là lưu mới. Dữ liệu kết quả theo bước: P201 (08/11), P202 (07/11), P203 (06/11); không đổi timestamp của P202 |
| E3.1 | SUCCESS | Hệ thống áp sự kiện AUT-M02-003 xóa bookmark P202; trả các bookmark còn lại, không giữ placeholder cho bài đã bị xóa hẳn. Dữ liệu kết quả theo bước: P201 rồi P203; bookmark P202 không còn; khác với tạm bị ẩn |
| E4.3 | SUCCESS | Hệ thống kiểm phiên, triển khai bỏ lưu UC-M02-006 bằng cách xóa bookmark U-LAN/P202 và trả lại danh sách còn P201, P203 theo thứ tự lưu; không xóa bài P202. Dữ liệu kết quả theo bước: P201 (08/11), P203 (06/11); không còn dòng thay thế P202 |
| E5.1 | SUCCESS | Hệ thống kiểm chính chủ rồi trả danh sách Bookmark rỗng; không tạo dòng giả hoặc khôi phục bookmark đã xóa. Dữ liệu kết quả theo bước: U-LAN; Bookmark=[] |
| E6.2 | REJECTED | Hệ thống từ chối cung cấp danh sách vì không có phiên xác định chủ; không trả các dòng riêng tư. Dữ liệu kết quả theo bước: Không có phiên; danh sách U-LAN không bị lộ |

### AUT

| ID | Trigger | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M02-003 | Bài lưu bị xóa hẳn hoặc tác giả DELETED; hoặc chính người lưu DELETED | Xóa bookmark bị ảnh hưởng; trường hợp chính người lưu DELETED thì M01 xóa mọi bookmark của họ. Tạm mất quyền không xóa bookmark. Không dựng actor Scheduler. | FR-M02-07.06, BR-M02-30, FR-M01-12.08 |

RULE-M02 theo US-M02 về quyền profile/own Bookmark/state/listorder; RULE-M07 theo US-M07 về Follow/first notice. AUT của owner khác là handoff, không chuyển ownership hoặc tự tạo cron. GAP bio counter M02-001, security self M07-001 và proposal M07-003 không thuộc các luồng này. GAP-M07-002 chỉ ảnh hưởng bắt đầu Follow DEACTIVATED; NOTE-M02-04 chưa chốt unbookmark absent/network/storage behavior. Không tự đổi source status hoặc biến IMP thành SC nguồn.

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Dùng Postgre SQL thật kiểm unique/FK/locks/rollback, browser kiểm focus/generation/current account và fake delivery để không gửi email/SSE thật khi kiểm tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | 20 raw rows với10 unavailable | 20 slots đúng order,10 safe placeholders |
| IMP-02 | Mọi row tạm unavailable | Không empty, không title/author leak |
| IMP-03 | Quyền phục hồi | Old saved At/order restored |
| IMP-04 | Author DELETED vs DEACT | DELETEDpurge; DEACTretain placeholder |
| IMP-05 | FULLY_LOCKED nhưng viewable | Card vẫn visible, không tự gate |
| IMP-06 | Foreign owner/Admin/Guest | Không xem data khác, Guest 401 |
| IMP-07 | Cursor owner thay đổi | 400/clear epoch |
| IMP-08 | Post owner failure/missing ID | 503, không giả unavailable |
| IMP-09 | Permanentorphanlegacy | 503 diagnostic, GET không DELETE |
| IMP-10 | Bỏ lưu placeholder | Delete ownrow thành công |
| IMP-11 | 21rows cùngsaved At | ID tie-break không thiếu/nhân bản |

## 11. Quyết định và dependency cần review

Không có GAP nguồn riêng chặn thiết kế danh sách. Contract cleanup atomic được chọn để đáp ứng permanent removal; GET vẫn read-only. NOTE-M02-04 của un-save handoff được theo dõi ở tài liệu mutation, không tự đóng tại đây.

Điểm còn mở: Không có điểm mở riêng chặn bước tài liệu; owner contracts vẫn cần implement và nghiệm thu tích hợp..

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 2 sequence có diễn giải authored 1..N ngày 07/12/2026; đã xem preview trên nền tối. Audit 49 liên kết, snapshot SHA-256 và đối chiếu method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu; chưa compile application hoặc chạy PostgreSQL/browser runtime, user review pending. Hoàn tất bước tài liệu và tự review kỹ thuật; chưa nghiệm thu code.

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
