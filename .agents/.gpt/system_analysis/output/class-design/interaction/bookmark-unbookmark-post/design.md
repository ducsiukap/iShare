# Lưu và bỏ lưu bài viết — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `interaction`, Thành viên 2. Một design.md cuối cùng và SVG, không chương báo cáo. Chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M02-005/006, FR-M02-05/06. Own Bookmark chỉ một pair/user-post; save cần viewpermission, delete own pair không cần mở Post.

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
| Lưu/Bỏ lưu | in | desired-state own Bookmark |
| Placeholder Bỏ lưu | in | DELETE không Post readgrant |
| Post Card host initial | sub | Interaction Query Service bookmarked Among |
| own list invalidation | out | view-bookmarks refetch |

### SC-M02-005 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Lưu bài P201. | U-LAN; P201 chưa lưu; lúc 08/11/2026 10:00 +07 | M2 | FR-M02-05.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên và bài chưa lưu, thêm đúng một bookmark cá nhân với thời điểm lưu, trả kết quả bài đã được lưu. Không đăng ký theo dõi hoặc gửi thông báo chỉ vì lưu bài. | Bookmark(U-LAN,P201,08/11 10:00); chỉ chủ xem danh sách; không thêm quan hệ Follow | END:SUCCESS | FR-M02-05.01, FR-M02-05.03, FR-M02-05.05, BR-M02-21, BR-M02-22, BR-M02-23, BR-M02-24 |

### SC-M02-006 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Bỏ lưu bài P201 đang lưu. | Bookmark(U-LAN,P201,08/11 10:00) tồn tại | M2 | FR-M02-06.01 |
| M2 | SYSTEM | Hệ thống kiểm phiên, xóa bookmark P201 của Lan và trả kết quả không còn lưu; không xóa bài gốc và không đổi danh sách người khác. | Bookmark U-LAN/P201 không còn; P201 còn nguyên; bookmark U-MINH/P201 nếu có giữ nguyên | END:SUCCESS | FR-M02-06.01, BR-M02-24 |

## 3. Client: composition, state và lớp

Bookmark Button dùng tại Post Detail/actions và Bookmark List, không tạo Post Card route hay Post Card API thứ hai. Source Post Card Props hiện chưa có bookmark action: bổ sung optional slot/action composition do Post/UI owner review, không giả đã có props on Bookmark. Initialsaved từ host batch query, không thêm per-card GET. Nút Lưu/Bỏ lưu, single-flight, cập nhật sau ack và invalidate own Bookmark List +host state. Placeholder có Bỏ lưu dù không mở bài được; không render title/link bí mật chỉ để đặt action. FULLY_LOCKED không disable action này. Guest signin, response chậm khác post/viewer bị bỏ. Network unknown giữ pending-unknown rồi reload host state, không hiện thành công giả hoặc replay write vô hạn. Mất quyền xem Post không được chặn un-save riêng.

```mermaid
classDiagram
    direction TB
    namespace View {
      class BookmarkButton {
        +postId Long
        +initialSaved boolean
        -saved boolean
        -model BookmarkState nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +save(input) Promise~void~
        +unsave(input) Promise~void~
      }
    }
    namespace API {
      class InteractionApi {
        +save(input) Promise~BookmarkState~
        +unsave(input) Promise~BookmarkState~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class BookmarkState {
        +postId Long
        +saved boolean
        +savedAt Instant nullable
      }
    }
    BookmarkButton --> InteractionApi
    InteractionApi --> SharedApi
    BookmarkButton --> BookmarkState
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
- [SCR-M03-02--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--anonymous--desktop.dc.html): 9controls; labels chính: “2”, “MA”, “”, “Upvote · 13”, “Lưu”, “Báo cáo”.
- [SCR-M03-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--banned--desktop.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop--dark.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 13controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 12controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--forbidden--desktop.dc.html): 7controls; labels chính: “Viết bài”, “3”, “2”, “MA”, “Xem nhóm”, “Về trang chủ”.
- [SCR-M03-02--group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--group-mod--desktop.dc.html): 45controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--guest--desktop.dc.html): 33controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 13controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--loading--desktop.dc.html): 5controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 28controls; labels chính: “0”, “”, “8”, “”, “2”, “”.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 28controls; labels chính: “0”, “”, “7”, “”, “2”, “”.
- [SCR-M03-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--long--desktop.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu--desktop.dc.html): 44controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--menu-muted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu-muted--desktop.dc.html): 44controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 48controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 14controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--not-found--desktop.dc.html): 6controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”, “Về trang chủ”.
- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 49controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 35controls; labels chính: “0”, “”, “8”, “”, “2”, “”.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 35controls; labels chính: “0”, “”, “8”, “”, “2”, “”.
- [SCR-M03-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--pending--desktop.dc.html): 12controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 38controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected--desktop.dc.html): 13controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected-ai--desktop.dc.html): 14controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--review--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review--desktop.dc.html): 6controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”, “”.
- [SCR-M03-02--review-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review-deleted--desktop.dc.html): 5controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “PL”.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 12controls; labels chính: “”, “Phương pháp thế”, “Phân tích nhân tử”, “Dùng công thức”, “Bình chọn”, “Quản lý bình chọn”.
- [SCR-M03-02--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--tag-disabled--desktop.dc.html): 42controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.
- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 40controls; labels chính: “8”, “Trả lời”, “”, “2”, “Trả lời”, “”.

## 4. Server: lớp, entity và owner

Các service interface/impl và method mới là proposed contracts; không nhận entity source là use-case implementation đã chạy.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class BookmarkController {
        +save(id,principal) BookmarkState
        +unsave(id,principal) BookmarkState
      }
    }
    namespace Service {
      class BookmarkService {
        <<interface>>
        +setSaved(actor,postContext,desired) BookmarkOutcome
        +removeOwn(actorId,postId) BookmarkOutcome
      }
      class BookmarkServiceImpl {
        +setSaved(actor,postContext,desired) BookmarkOutcome
        +removeOwn(actorId,postId) BookmarkOutcome
      }
    }
    namespace Repository {
      class BookmarkRepository {
        +findOwnPairForUpdate(userId,postId) Bookmark nullable
        +save(bookmark) Bookmark
        +delete(bookmark) void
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
      class BookmarkWorkflow {
        +save(principal,postId) BookmarkState
        +unsave(principal,postId) BookmarkState
      }
      class PostBookmarkContextService {
        +preflightAuthor(postId) Long
        +lockAndAuthorizeBookmark(actor,postId) PostBookmarkContext
      }
    }
    BookmarkServiceImpl ..|> BookmarkService
    BookmarkServiceImpl --> BookmarkRepository
    BookmarkController --> BookmarkWorkflow
    BookmarkWorkflow --> UserAccessService
    BookmarkWorkflow --> PostBookmarkContextService
    BookmarkWorkflow --> BookmarkService
    namespace DTO {
      class BookmarkState {
        +postId Long
        +saved boolean
        +savedAt Instant nullable
      }
      class BookmarkOutcome {
        +postId Long
        +saved boolean
        +savedAt Instant nullable
        +changed boolean
      }
      class PostBookmarkContext {
        +postRef Post
        +authorId Long
        +viewerId Long
        +viewable boolean
      }
    }
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và field mapping

POST /api/v1/posts/{id}/bookmark No Body →200 Bookmark State{post Id,saved:true,saved At}. DELETE same path →200{post Id,saved:false,saved At:null}. post Id positive Long400; principal session401; User gate403 where applicable; Post save not viewable404 generic; owner service unavailable503, lock/transaction conflict409 per common adapter. Không role override Bookmark owner. saved At server Instant do entity persisted, duplicate POST giữ nguyên timestamp. Bookmark Outcome.changed nội bộ không cần wire; Bookmark State không Post title/status/owner data.

**DELETE không gọi Post.can View/lock And Authorize Bookmark**, không require Post tồn tại hoặc mở được, không dùng global routegate kiểu mọi /posts/{id}/** phải Post Detail readgrant. Bookmark Controller sở hữu route hai verb này; filter current account gate khác với Post visibility. DELETE own pair không thấy row → technical proposal idempotent200 false, không tiết lộ có Post không. NOTE-M02-04 vẫn chưa chốt absent/network/storage behavior; đây không phải nhánh SC đã duyệt. Không dùng403not viewable cho owner đang bỏ placeholder.

Save preflight author ID qua Post owner → User lockplan(actor+author sorted) → Post owner khóa/recheck author current state/Post readpermission với **FULLY_LOCKED vẫn được bookmark**, trả managed Post Ref. Không truyền can Edit/can Interact Full Lock thay can View For Bookmark. Owner Post context là trusted internal object scoped transaction, không public client bool viewable. Repo own pair user_id/post_id, unique pair, index(user_id,saved_at DESC,id DESC), index(post_id) phục vụ cleanup. New Bookmark(now,user Ref,post Ref)3 args, save một lần. Không điểm/Notice/email; Discovery đọc saved At qua owner query nếu cần Trending sau này, không gọi Trendingjob ở mutation.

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

Save workflow required transaction: resolve principal/current actor, Post preflight lấy author ID để lockplan; User khóa actor/author tăng dần và recheck, Post khóa +revalidate Post visibility/author not DELETED. Sau đó Bookmark Service own pair lookup: existing giữ saved At, missing constructor+save. Author cleanup User lock→Post lifecycle→Bookmark delete phải cùng lock order, không save lại vào author DELETED sau cleanup. Không late User locks sau Post.

Unsave workflow required tx lấy actor/khóa actor rồi Bookmark Service.remove Own(actor Id,post Id), không Post/Group/author lookup. Delete own pair nếu có, absent theo technical 200 proposal. Chỉ stateown pair trả về; permanent Post đã purge không làm thao tác này leak metadata. Constraint/DB errors rollback, không optimistic success. Không transaction qua user input/socket.

Trade-off: desired-state POST/DELETE idempotent cho network retry và duplicateclick tốt hơn toggle endpoint phụ thuộc trạng thái cũ; HTTPpath hiện có theo ARCH nên giữ hai verb. Save kiểm viewability qua owner cần batch/lock integration nhưng không dùng broad global Postgate vì sẽ sai placeholderunsave. Unique DB cùng actor serialization dễ kiểm chứng hơn check-exists ngoài transaction; không giả source có unique sẵn.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as BookmarkButton
    participant A as InteractionApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Lưu bài viết
    U->>P: save(input)
    P->>A: save(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/posts/{id}/bookmark
    S-->>H: BookmarkState or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: BookmarkState
    else Bỏ lưu bài viết
    U->>P: unsave(input)
    P->>A: unsave(input)
    A->>H: apiFetch(path,options)
    H->>S: DELETE /api/v1/posts/{id}/bookmark
    S-->>H: BookmarkState or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: BookmarkState
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Lưu bài viết truyền No Body theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. Base URL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retry After Seconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như Api Response.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Bỏ lưu bài viết truyền No Body theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

13. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

14. Dùng đúng HTTP/body/auth ở mục5. Base URL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

15. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

16. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

17. Status số/data.errors/retry After Seconds khi có; không phân nhánh bằng message tiếng Việt.

18. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

19. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như Api Response.

20. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

21. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as BookmarkController
    participant W as BookmarkWorkflow
    participant U as UserAccessService
    participant P as PostBookmarkContextService
    participant S as BookmarkService
    participant R as BookmarkRepository
    participant E as Bookmark
    C->>W: save(principal,postId)
    W->>U: requireCurrent(principal)
    W->>P: preflightAuthor(postId)
    W->>U: lockOrdered(actorAuthorPlan)
    W->>P: lockAndAuthorizeBookmark(actor,postId)
    W->>S: setSaved(actor,postContext,true)
    S->>R: findOwnPairForUpdate(actorId,postId)
    alt pair missing
    S->>E: Bookmark(now,user,post)
    S->>R: save(bookmark)
    else already saved
    R-->>S: original savedAt
    end
    S-->>W: BookmarkOutcome
    W-->>C: committed BookmarkState
```

[![Sequence — server-save-bookmark](diagrams/server-save-bookmark.svg)](diagrams/server-save-bookmark.svg)

<!-- sequence-steps:authored:start -->

1. POST desired true, no body owner.

2. Session/current account gate.

3. Resolve author ID trước lockplan, không dùng snapshot cấp permission.

4. Khóa User actor+author tăng dần, lifecycle dùng cùng protocol.

5. Khóa Post, recheck current read permission; FULLY_LOCKED cho phép.

6. Trusted managed ref, required tx.

7. Own table only.

8. Constructor3 args, timestamp server.

9. Một insert, unique own pair.

10. Không update/refresh order.

11. Không Notice/points/Trending effect.

12. 200 sau commit.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as BookmarkController
    participant W as BookmarkWorkflow
    participant U as UserAccessService
    participant S as BookmarkService
    participant R as BookmarkRepository
    C->>W: unsave(principal,postId)
    W->>U: requireCurrent(principal)
    W->>U: lockOrdered(actorPlan)
    W->>S: removeOwn(actorId,postId)
    S->>R: findOwnPairForUpdate(actorId,postId)
    alt own pair exists
    S->>R: delete(bookmark)
    else own pair absent
    S-->>W: unchanged false
    end
    S-->>W: BookmarkOutcome
    W-->>C: committed BookmarkState
```

[![Sequence — server-unsave-bookmark](diagrams/server-unsave-bookmark.svg)](diagrams/server-unsave-bookmark.svg)

<!-- sequence-steps:authored:start -->

1. DELETE riêng, không Post read gate.

2. Owner luôn từ principal.

3. Không author/Post locks vì chỉ delete own pair.

4. Unavailable placeholder vẫn hợp lệ.

5. Không query Post existence.

6. Xóa chỉ own row.

7. Technical200 proposal theo NOTE-M02-04, không oracle target.

8. saved false/saved At null.

9. UI xóa placeholder/card sauack, không lộ dữ liệu bài.

<!-- sequence-steps:authored:end -->

## 9. Trace E, terminal, AUT và giới hạn nguồn

### SC-M02-005 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | P201 đã được Lan lưu trước lần yêu cầu này | 200 | Existing pair giữ saved At |
| E2 | Bài đang Khóa toàn bộ nhưng người dùng có phiên và chưa lưu | 200 | FULLY_LOCKED vẫn save |
| E3 | ACT-001 — ACT-001 Guest chọn Lưu; thay toàn bộ M1→M2. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 401 | Không row |

### SC-M02-005 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và bài chưa lưu, thêm đúng một bookmark cá nhân với thời điểm lưu, trả kết quả bài đã được lưu. Không đăng ký theo dõi hoặc gửi thông báo chỉ vì lưu bài. Dữ liệu kết quả theo bước: Bookmark(U-LAN,P201,08/11 10:00); chỉ chủ xem danh sách; không thêm quan hệ Follow |
| E1.1 | SUCCESS | Hệ thống không thêm lần nữa, giữ một bookmark đã có; không suy ra làm mới thời điểm lưu. Dữ liệu kết quả theo bước: Bookmark(U-LAN,P201,07/11 09:00) vẫn chỉ một bản; không tự đổi lên 08/11 |
| E2.1 | SUCCESS | Hệ thống vẫn thêm bookmark và trả kết quả đã lưu; Khóa toàn bộ không chặn lưu, không phát thông báo vì bookmark. Dữ liệu kết quả theo bước: P201 Khóa toàn bộ; Bookmark(U-LAN,P201,08/11 10:00) |
| E3.2 | REJECTED | Hệ thống yêu cầu đăng nhập, chưa thêm bookmark; kết thúc yêu cầu lưu hiện tại, không tự chạy đăng nhập. Dữ liệu kết quả theo bước: Guest; P201; chưa có bookmark được tạo từ yêu cầu |

### SC-M02-006 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | Lan chọn bỏ lưu dòng thay thế trong Bookmark | 200 | Bỏ lưu unavailable placeholder không can View |
| E2 | Bài đang Khóa toàn bộ | 200 | FULLY_LOCKED vẫn unsave |
| E3 | ACT-001 — ACT-001 Guest chọn Bỏ lưu; thay toàn bộ M1→M2. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 401 | Không xóa |

### SC-M02-006 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên, xóa bookmark P201 của Lan và trả kết quả không còn lưu; không xóa bài gốc và không đổi danh sách người khác. Dữ liệu kết quả theo bước: Bookmark U-LAN/P201 không còn; P201 còn nguyên; bookmark U-MINH/P201 nếu có giữ nguyên |
| E1.2 | SUCCESS | Hệ thống kiểm phiên và xóa bookmark của chính Lan, bỏ dòng đó khỏi danh sách; không yêu cầu mở được bài. Dữ liệu kết quả theo bước: P202 không còn trong Bookmark của Lan; P201/P203 giữ thứ tự |
| E2.1 | SUCCESS | Hệ thống vẫn xóa bookmark theo yêu cầu hợp lệ, trả kết quả bỏ lưu. Dữ liệu kết quả theo bước: P201 Khóa toàn bộ; bookmark U-LAN/P201 bị xóa |
| E3.2 | REJECTED | Hệ thống yêu cầu đăng nhập, chưa bỏ lưu; không truy cập/xóa bookmark riêng tư khi chưa xác định chủ. Dữ liệu kết quả theo bước: Không có phiên; không xóa bookmark của bất kỳ chủ nào |

RULE-M02 theo US-M02 về quyền profile/own Bookmark/state/listorder; RULE-M07 theo US-M07 về Follow/first notice. AUT của owner khác là handoff, không chuyển ownership hoặc tự tạo cron. GAP bio counter M02-001, security self M07-001 và proposal M07-003 không thuộc các luồng này. GAP-M07-002 chỉ ảnh hưởng bắt đầu Follow DEACTIVATED; NOTE-M02-04 chưa chốt unbookmark absent/network/storage behavior. Không tự đổi source status hoặc biến IMP thành SC nguồn.

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Dùng Postgre SQL thật kiểm unique/FK/locks/rollback, browser kiểm focus/generation/current account và fake delivery để không gửi email/SSE thật khi kiểm tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Hai save cùngpair | Một row, saved At ban đầu |
| IMP-02 | Remove rồi save lại | saved At mới, top list |
| IMP-03 | FULLY_LOCKED Post | Save và remove đều allowed nếu viewable |
| IMP-04 | Unavailable placeholder remove | Delete thành công, không Post readgrant |
| IMP-05 | Absent own pair remove | Theo đề xuất200false, không tiết lộ target |
| IMP-06 | Guest/foreignactorbody | 401/no owneroverride |
| IMP-07 | Author DELETED/save race | Không Bookmark mới sống sau cleanup |
| IMP-08 | Post visibility đổi trước lock | Save reject current state, không staleallow |
| IMP-09 | DB failure | Rollback, FE không báo success |
| IMP-10 | Không side effects ngoài Bookmark | Không Notice/email/điểm/scan |

## 11. Quyết định và dependency cần review

NOTE-M02-04 chưa chốt absent un-save/network/storage UX. Tài liệu chọn đề xuất200 savedfalse cho absent DELETE và refetch khi unknown network, giữ điểm mở nguồn để user review. Save/unsave FULLY_LOCKED và placeholder là yêu cầu đã rõ, không cần mở GAP mới.

Điểm còn mở: `NOTE-M02-04`.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence có diễn giải authored 1..N ngày 07/12/2026; đã xem preview trên nền tối. Audit 83 liên kết, snapshot SHA-256 và đối chiếu method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu; chưa compile application hoặc chạy PostgreSQL/browser runtime, user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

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
