# Theo dõi và bỏ theo dõi User hoặc Topic — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `interaction`, Thành viên 2. Một design.md cuối cùng và SVG, không chương báo cáo. Chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M07-001/002; FR-M07-01. Phạm vi quan hệ cá nhân USER/TOPIC, không subscriptions Tag/Group/Post hoặc module Notification thứ hai.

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
| Follow Button USER/TOPIC | in | set User/set Topic desired=true |
| Đang theo dõi → bỏ | in | desired=false own pair |
| host initial/count/feed invalidation | sub | Interaction Query Service owner projections |
| first User follow | out | Notification Service durable first-ever contract |

### SC-M07-001 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bấm Theo dõi trên hồ sơ Bình. | actor=U-LAN; target=U-BINH ACTIVE; Bình có 10 người theo dõi; cặp này chưa từng được báo | M2 | FR-M07-01.01 |
| M2 | SYSTEM | Hệ thống kiểm đăng nhập, target là người dùng khác mình và không BANNED; tạo quan hệ Lan–Bình kèm thời điểm bắt đầu. Ghi nhận sự kiện người theo dõi mới lần đầu của cặp, lưu thông báo chưa đọc cho Bình theo AUT001 trước khi đẩy theo AUT003; trả quan hệ đã theo dõi cho Lan. | Quan hệ U-LAN→U-BINH, bắt đầu09/11 10:00+07; count Bình10→11; thông báo của Bình có causer Lan, không phải thông báo cho Lan; không email | END:SUCCESS | FR-M07-01.01, FR-M07-01.04, FR-M07-01.11, FR-M07-01.12, FR-M07-02.01, FR-M07-02.02, FR-M07-02.25, FR-M07-03.01, FR-M07-03.02, BR-M07-15, BR-M07-24, BR-M07-25 |

### SC-M07-002 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bấm Bỏ theo dõi Bình. | Quan hệ U-LAN→U-BINH đang tồn tại; Bình ACTIVE | M2 | FR-M07-01.08 |
| M2 | SYSTEM | Hệ thống kiểm phiên và quan hệ của Lan, xóa quan hệ này, giảm số người theo dõi Bình một đơn vị và trả đã bỏ theo dõi. Không tạo thông báo cho ai; giữ dấu đã từng báo follow để lần theo dõi lại không phát lặp. | U-LAN→U-BINH không còn; count 11→10; không xóa thông báo follow đã lưu trước đây | END:SUCCESS | FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, BR-M07-25 |

## 3. Client: composition, state và lớp

Follow Button được nhúng trong profile, User Row và Topic Row. Host cung cấp target/initial từ projection owner + Interaction Query Service batch; không tự GET một endpoint chưa được thiết kế. Chỉ USER hoặc TOPIC được chấp nhận, không nút theo dõi Post/Group/Tag. Guest mở đăng nhập khi bấm; backend vẫn401. Nút Theo dõi ↔ Đang theo dõi, pending khóa đúng target; không biến hover thành write. Bấm nút trong User Row phải stop Propagation để không mở hồ sơ. Thành công invalidate own follow state, public counts/list và Following feed; không tăng count trước ack. Lỗi mạng chưa rõ kết quả giữ trạng thái unknown và refetch qua host projection trước khi bật lại, không replay POST mù. Chuyển profile/đăng xuất bỏ response epoch cũ. Không gộp các thao tác nhanh thành hai HTTP cạnh tranh.

```mermaid
classDiagram
    direction TB
    namespace View {
      class FollowButton {
        +target FollowTarget
        +initial FollowState
        -desired boolean
        -model FollowState nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +follow(input) Promise~void~
        +unfollow(input) Promise~void~
      }
    }
    namespace API {
      class InteractionApi {
        +follow(input) Promise~FollowState~
        +unfollow(input) Promise~FollowState~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class FollowState {
        +targetType USER_or_TOPIC
        +targetKey string
        +following boolean
        +followedAt Instant nullable
      }
    }
    FollowButton --> InteractionApi
    InteractionApi --> SharedApi
    FollowButton --> FollowState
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
- [SCR-M02-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop--dark.dc.html): 14controls; labels chính: “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”, “Đang theo dõi”, “Theo dõi”.
- [SCR-M02-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop.dc.html): 14controls; labels chính: “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”, “Đang theo dõi”, “Theo dõi”.
- [SCR-M02-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--empty--desktop.dc.html): 12controls; labels chính: “Nhắn tin”, “”, “Bài viết”, “”, “Người theo dõi (0)”, “Đang theo dõi (1)”.
- [SCR-M02-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--guest--desktop.dc.html): 9controls; labels chính: “Theo dõi”, “”, “Bài viết”, “”, “Đăng ký”, “Đăng nhập”.
- [SCR-M02-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--loading--desktop.dc.html): 12controls; labels chính: “Nhắn tin”, “”, “Bài viết”, “”, “Người theo dõi (2)”, “Đang theo dõi (2)”.
- [SCR-M05-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--default--desktop--dark.dc.html): 16controls; labels chính: “Đang theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--default--desktop.dc.html): 16controls; labels chính: “Đang theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--guest--desktop.dc.html): 17controls; labels chính: “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”, “Theo dõi”.
- [SCR-M05-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M05-01--loading--desktop.dc.html): 5controls; labels chính: “Tìm kiếm”, “Viết bài”, “3”, “2”, “MA”.

## 4. Server: lớp, entity và owner

Các service interface/impl và method mới là proposed contracts; không nhận entity source là use-case implementation đã chạy.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class FollowController {
        +followUser(username,principal) FollowState
        +unfollowUser(username,principal) FollowState
        +followTopic(id,principal) FollowState
        +unfollowTopic(id,principal) FollowState
      }
    }
    namespace Service {
      class FollowService {
        <<interface>>
        +setUser(actor,target,desired) FollowOutcome
        +setTopic(actor,topic,desired) FollowOutcome
      }
      class FollowServiceImpl {
        +setUser(actor,target,desired) FollowOutcome
        +setTopic(actor,topic,desired) FollowOutcome
      }
    }
    namespace Repository {
      class FollowRepository {
        +findUserPairForUpdate(actor,target) Follow nullable
        +findTopicPairForUpdate(actor,topic) Follow nullable
        +save(follow) Follow
        +delete(follow) void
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
      class ClassificationMutationGuard {
        +tryShared() Guard
        +tryExclusive() Guard
      }
      class FollowWorkflow {
        +setUser(principal,username,desired) FollowState
        +setTopic(principal,id,desired) FollowState
      }
      class TopicCatalogService {
        +requireFollowable(id) TopicRef
      }
      class NotificationService {
        +onFirstFollow(outcome) DeliveryReceipt
      }
      class AfterCommitDelivery {
        +register(receipt) void
      }
    }
    FollowServiceImpl ..|> FollowService
    FollowServiceImpl --> FollowRepository
    FollowController --> FollowWorkflow
    FollowWorkflow --> UserAccessService
    FollowWorkflow --> FollowService
    FollowWorkflow --> NotificationService
    FollowWorkflow --> ClassificationMutationGuard
    FollowWorkflow --> TopicCatalogService
    FollowWorkflow --> AfterCommitDelivery
    Follow --> User : follower or followedUser
    Follow --> Topic : optional target
    namespace DTO {
      class FollowOutcome {
        +actorId Long
        +targetId Long
        +targetType USER_or_TOPIC
        +following boolean
        +created boolean
        +followedAt Instant nullable
      }
      class FollowState {
        +targetType USER_or_TOPIC
        +targetKey string
        +following boolean
        +followedAt Instant nullable
      }
    }
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và field mapping

| HTTP | Request → data | Quyền / failures |
|---|---|---|
| POST /users/{username}/follow | No body → Follow State(USER, username, true, followed At) | current session; self400, BANNED target403, missing/DELETED404; DEACTIVATED new-follow theo GAP dưới |
| DELETE /users/{username}/follow | No body → Follow State(USER, username, false, null) | current session; target lookup cho phép BANNED/DEACTIVATED để bỏ quan hệ |
| POST /topics/{id}/follow | No body → Follow State(TOPIC, decimal ID, true, followed At) | live Topic; unknown/tombstone404; catalog busy 409 |
| DELETE /topics/{id}/follow | No body → Follow State(TOPIC, decimal ID, false, null) | own pair; catalog guard; không cần nguồn tin mới để unfollow |

Mọi path bắt đầu /api/v1. Success200 kể cả existing desired state, technical idempotency để chống retry trùng, không refresh followed At. Không body actor Id, target Type hoặc timestamp tùy ý. Username được User owner resolve → immutable ID; topic ID parse positive Long400. No API Follow generic nhận TAG/GROUP/POST: không route tương ứng/404. Guest 401; current account/session restrictions theo User gate, role MOD/ADMIN không thay ownership. Follow State chỉ target public key và own relation, không Notification ID hoặc target security fields.

Follow Outcome.created chỉ true nếu insert mới thực sự. Follow Workflow gọi Notification Service.on First Follow chỉ created USER; Notification owns exists First Follow + unique NEW_FOLLOWER actor-recipient và giữ lịch sử. Không lấy created=true làm bằng chứng lần đầu trong đời. Unfollow không xóa lịch sử Notification; Topic không thông báo khi Follow hoặc khi có bài mới. Hai transaction cạnh tranh first-follow phải serialize/dedup owner và rollback toàn bộ nếu required Notification persistence thất bại; SSE delivery sau commit không rollback Follow.

Đề xuất schema/index follows(follower_id,followed_user_id) unique, follows(follower_id,topic_id) unique, indexes(followed_user_id,followed_at DESC,id DESC) và(follower_id,followed_at DESC,id DESC). DB XOR/self checks như baseline. Không lưu target Type hai nơi. Repository chỉ query follows theo IDs; không join users/topics để lấy trạng thái. User/Topic managed refs từ owner trong cùng persistence context; new Follow(now,follower Ref,user Ref,null) hoặc(now,follower Ref,null,topic Ref), không cả hai null/cùng nonnull.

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

1. Controller parse path, không serialize entity; Follow Workflow lấy current actor và resolve target IDs để lập Lock Plan. Khóa mọi User theo ID tăng dần, rồi recheck current account, target state và self. BANNED không bắt đầu Follow mới; DELETED không tồn tại theo owner. Riêng DEACTIVATED new-follow chưa có quyết định nguồn, không tự triển khai policy ACTIVE-only. Bỏ Follow dùng relation target lookup, không public-profile grant.
2. Với Topic: try Shared catalog guard sau User locks, busy abort409; recheck live Topic dưới guard. Cùng transaction lấy own pair for update. User target đã được khóa nên concurrent create serialize dù pair chưa tồn tại; Topic branch actor lock +guard ổn định target.
3. desired=true existing → no-op, giữ followed At; missing → constructor4 args, validate XOR/self rồi save đúng một lần. desired=false existing → delete; missing → technical no-op 200. Không thêm Follow History hoặc timestamp cập nhật vào entity.
4. Workflow chuyển actual outcome cho Notification khi new USER row. Notification durable once-ever giữ trong transaction; after Commit receipt chỉ đăng ký khi có notification mới. Mapper trả200 sau commit. Exception persistence/locktimeout rollback Follow+required notification; không catch unique rồi tiếp tục transaction hỏng.

Trade-off: actor/target User locks làm writes của một actor serialize nhưng ngăn create-vs-delete/account race và duplicate không phải dựa exception rollback-only. Unique-only + retry transaction giảm lock time nhưng cần orchestration retry toàn transaction và thứ tự lifecycle riêng; chưa chọn. Postgre SQL advisory catalog guard tái dùng Topic đảm bảo merge/delete không mất follow; không dùng khóa JVM vì đa instance không bảo vệ DB. Phần này phụ thuộc DR-TOPIC-CATALOG-GUARD đã mở ở Topic.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as FollowButton
    participant A as InteractionApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Theo dõi
    U->>P: follow(input)
    P->>A: follow(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/users/{username}/follow OR /api/v1/topics/{id}/follow
    S-->>H: FollowState or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: FollowState
    else Bỏ theo dõi
    U->>P: unfollow(input)
    P->>A: unfollow(input)
    A->>H: apiFetch(path,options)
    H->>S: DELETE /api/v1/users/{username}/follow OR /api/v1/topics/{id}/follow
    S-->>H: FollowState or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: FollowState
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Theo dõi truyền No Body theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. Base URL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retry After Seconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như Api Response.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Control Bỏ theo dõi truyền No Body theo mục2/5; actor không gửi role/user Id tùy ý để cấp quyền.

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
    participant C as FollowController
    participant W as FollowWorkflow
    participant U as UserAccessService
    participant S as FollowService
    participant R as FollowRepository
    participant E as Follow
    participant N as NotificationService
    participant D as AfterCommitDelivery
    C->>W: setUser(principal,username,desired)
    W->>U: requireCurrent(principal)
    W->>U: resolveIds(actor,target)
    W->>U: lockOrdered(plan)
    W->>S: setUser(actor,target,desired)
    S->>R: findUserPairForUpdate(actor,target)
    alt desired true and missing
    S->>E: Follow(now,follower,user,null)
    S->>R: save(follow)
    S-->>W: created USER outcome
    W->>N: onFirstFollow(outcome)
    N-->>W: receipt or already delivered before
    W->>D: register(receipt)
    else desired false and exists
    S->>R: delete(follow)
    else already desired state
    S-->>W: unchanged outcome
    end
    W-->>C: committed FollowState
```

[![Sequence — server-user-follow](diagrams/server-user-follow.svg)](diagrams/server-user-follow.svg)

<!-- sequence-steps:authored:start -->

1. Đúng route, desired từ HTTP verb, không từ body actor.

2. Lấy actor hiện tại, không tin role/state từ FE.

3. Lookup ID để preplan khóa; chưa cấp quyền dựa snapshot.

4. Khóa actor/target tăng dần rồi recheck status/self; new DEACTIVATED giữ GAP cần chốt.

5. Required workflow transaction, không tách commit.

6. Chỉ bảng follows, target User đã khóa.

7. Constructor bốn args, XOR/self trước helpers.

8. Một insert; followed At thời gian server.

9. Chỉ actual new row mới đưa vào notification handoff.

10. Notification dedup lịch sử actor-recipient kể cả re-follow; không Interaction query repository khác.

11. Required persistence có lỗi thì rollback toàn workflow.

12. Delivery thực sự sau commit, receipt rỗng không gửi.

13. Xóa đúng own pair, không xóa Notification.

14. Giữ timestamp nếu đã follow; unfollow absent technical no-op.

15. HTTP ack chỉ sau transaction thành công, không notification khi unfollow.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as FollowWorkflow
    participant U as UserAccessService
    participant G as ClassificationMutationGuard
    participant T as TopicCatalogService
    participant S as FollowService
    participant R as FollowRepository
    participant E as Follow
    W->>U: requireCurrent(principal)
    W->>U: lockOrdered(actorPlan)
    W->>G: tryShared()
    W->>T: requireFollowable(id)
    W->>S: setTopic(actor,topic,desired)
    S->>R: findTopicPairForUpdate(actor,topic)
    alt follow missing
    S->>E: Follow(now,follower,null,topic)
    S->>R: save(follow)
    else unfollow existing
    S->>R: delete(follow)
    else duplicate desired state
    S-->>W: unchanged state
    end
    S-->>W: FollowOutcome
```

[![Sequence — server-topic-follow](diagrams/server-topic-follow.svg)](diagrams/server-topic-follow.svg)

<!-- sequence-steps:authored:start -->

1. Chỉ current actor.

2. Khóa User trước topic/own relation.

3. Không chờ ngược chiều guard merge/delete; busy 409 rollback.

4. Kiểm Topic live trong guard.

5. Own mutation cùng transaction.

6. Pair query không join Topic.

7. Exactly one target, không User follower notification.

8. Giữ guard tới commit.

9. Không xóa user Follow hoặc history.

10. No-op giữ followed At.

11. Mapper response target Type TOPIC; không Notice/email.

<!-- sequence-steps:authored:end -->

## 9. Trace E, terminal, AUT và giới hạn nguồn

### SC-M07-001 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | Lan chọn theo dõi Topic thay người dùng | 200 | Topic relation, không Notice |
| E2 | Theo dõi lại Bình sau khi đã bỏ theo dõi và cặp này đã từng được báo | 200 | Timestamp mới sau remove; Notice lịch sử không lặp |
| E3 | Target là Tag | 404 | Không route Tag; không row |
| E4 | Target là Group | 404 | Không route Group; không row |
| E5 | Target là bài viết | 404 | Không route Post; không row |
| E6 | Theo dõi chính mình | 400 | Self rejected, không row |
| E7 | Bắt đầu theo dõi tài khoản BANNED | 403 | New target BANNED rejected |
| E8 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | 401 | Không row, UI signin |
| E9 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | 200 | MOD/ADMIN own User follow; first Notice theo lịch sử |

### SC-M07-001 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm đăng nhập, target là người dùng khác mình và không BANNED; tạo quan hệ Lan–Bình kèm thời điểm bắt đầu. Ghi nhận sự kiện người theo dõi mới lần đầu của cặp, lưu thông báo chưa đọc cho Bình theo AUT001 trước khi đẩy theo AUT003; trả quan hệ đã theo dõi cho Lan. Dữ liệu kết quả theo bước: Quan hệ U-LAN→U-BINH, bắt đầu09/11 10:00+07; count Bình10→11; thông báo của Bình có causer Lan, không phải thông báo cho Lan; không email |
| E1.2 | SUCCESS | Hệ thống kiểm phiên và loại Topic, tạo quan hệ cùng mốc bắt đầu rồi trả đã theo dõi. Không tạo thông báo follow Topic hoặc thông báo khi Topic có bài mới; quan hệ phục vụ Following/lọc theo owner. Dữ liệu kết quả theo bước: U-LAN→T71, 09/11 10:00+07; count 20→21; không thông báo và không email |
| E2.1 | SUCCESS | Hệ thống kiểm điều kiện hiện tại, tạo lại quan hệ Lan–Bình với mốc bắt đầu của lần này và trả đã theo dõi; không tạo lại sự kiện/thông báo người theo dõi mới. Dữ liệu kết quả theo bước: Quan hệ trước lần này không tồn tại; dấu đã từng báo cặp được giữ; count 10→11; mốc mới09/11 10:00+07 |
| E3.1 | REJECTED | Hệ thống từ chối tạo quan hệ theo dõi cho yêu cầu bị cấm; không tăng số theo dõi hoặc tạo sự kiện follow. Dữ liệu kết quả theo bước: target=#bayes |
| E4.1 | REJECTED | Hệ thống từ chối tạo quan hệ theo dõi cho yêu cầu bị cấm; không tăng số theo dõi hoặc tạo sự kiện follow. Dữ liệu kết quả theo bước: target=G71 |
| E5.1 | REJECTED | Hệ thống từ chối tạo quan hệ theo dõi cho yêu cầu bị cấm; không tăng số theo dõi hoặc tạo sự kiện follow. Dữ liệu kết quả theo bước: target=P701 |
| E6.1 | REJECTED | Hệ thống từ chối tạo quan hệ theo dõi cho yêu cầu bị cấm; không tăng số theo dõi hoặc tạo sự kiện follow. Dữ liệu kết quả theo bước: target=U-LAN |
| E7.1 | REJECTED | Hệ thống từ chối tạo quan hệ theo dõi cho yêu cầu bị cấm; không tăng số theo dõi hoặc tạo sự kiện follow. Dữ liệu kết quả theo bước: target=U-BINH BANNED |
| E8.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E9.2 | SUCCESS | Hệ thống kiểm đăng nhập, target là người dùng khác mình và không BANNED; tạo quan hệ Mod Mai–Bình kèm thời điểm bắt đầu. Ghi nhận sự kiện người theo dõi mới lần đầu của cặp, lưu thông báo chưa đọc cho Bình theo AUT001 trước khi đẩy theo AUT003; trả quan hệ đã theo dõi cho Mod Mai. Dữ liệu kết quả theo bước: Quan hệ U-MAI→U-BINH, bắt đầu09/11 10:00+07; count Bình10→11; thông báo của Bình có causer Mod Mai, không phải thông báo cho Mod Mai; không email |

### SC-M07-002 — mọi nhánh

| E | Điều kiện nguồn | HTTP/result | Writes/UI/continuation |
|---|---|---|---|
| E1 | Lan bỏ theo dõi Topic đang theo dõi | 200 | Xóa own Topic pair, không Notice |
| E2 | Target đã chuyển BANNED nhưng quan hệ cũ vẫn còn | 200 | Xóa pair tới BANNED, giữ lịch sử |
| E3 | Target đã chuyển DEACTIVATED nhưng quan hệ cũ vẫn còn | 200 | Xóa pair tới DEACTIVATED, giữ lịch sử |
| E4 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | 401 | Không xóa |
| E5 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | 200 | MOD/ADMIN thao tác own pair |

### SC-M07-002 — hậu điều kiện nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm phiên và quan hệ của Lan, xóa quan hệ này, giảm số người theo dõi Bình một đơn vị và trả đã bỏ theo dõi. Không tạo thông báo cho ai; giữ dấu đã từng báo follow để lần theo dõi lại không phát lặp. Dữ liệu kết quả theo bước: U-LAN→U-BINH không còn; count 11→10; không xóa thông báo follow đã lưu trước đây |
| E1.2 | SUCCESS | Hệ thống kiểm phiên/quyền quan hệ, xóa U-LAN→T71 và trả đã bỏ theo dõi; không tạo thông báo. Dữ liệu kết quả theo bước: Topic count 21→20; không thay quan hệ của người khác |
| E2.1 | SUCCESS | Hệ thống không coi trạng thái target là đã tự xóa follow; kiểm quan hệ hiện có của Lan rồi thực hiện yêu cầu bỏ theo dõi và giảm count. Không phát thông báo. Dữ liệu kết quả theo bước: U-BINH=BANNED; quan hệ cũ có thật, count 11→10; không thêm lệnh cấm unfollow như lệnh cấm bắt đầu follow BANNED |
| E3.1 | SUCCESS | Hệ thống không coi trạng thái target là đã tự xóa follow; kiểm quan hệ hiện có của Lan rồi thực hiện yêu cầu bỏ theo dõi và giảm count. Không phát thông báo. Dữ liệu kết quả theo bước: U-BINH=DEACTIVATED; quan hệ cũ có thật, count 11→10; không thêm lệnh cấm unfollow như lệnh cấm bắt đầu follow BANNED |
| E4.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E5.2 | SUCCESS | Hệ thống kiểm phiên và quan hệ của Mod Mai, xóa quan hệ này, giảm số người theo dõi Bình một đơn vị và trả đã bỏ theo dõi. Không tạo thông báo cho ai; giữ dấu đã từng báo follow để lần theo dõi lại không phát lặp. Dữ liệu kết quả theo bước: U-MAI→U-BINH không còn; count 11→10; không xóa thông báo follow đã lưu trước đây |

RULE-M02 theo US-M02 về quyền profile/own Bookmark/state/listorder; RULE-M07 theo US-M07 về Follow/first notice. AUT của owner khác là handoff, không chuyển ownership hoặc tự tạo cron. GAP bio counter M02-001, security self M07-001 và proposal M07-003 không thuộc các luồng này. GAP-M07-002 chỉ ảnh hưởng bắt đầu Follow DEACTIVATED; NOTE-M02-04 chưa chốt unbookmark absent/network/storage behavior. Không tự đổi source status hoặc biến IMP thành SC nguồn.

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Dùng Postgre SQL thật kiểm unique/FK/locks/rollback, browser kiểm focus/generation/current account và fake delivery để không gửi email/SSE thật khi kiểm tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Hai POST cùng actor-target | Một pair/timestamp; một Notice lifetime |
| IMP-02 | Unfollow rồi Follow lại | Timestamp mới, không Notice lần hai |
| IMP-03 | Self/Guest/BANNED new | Reject, không partial row |
| IMP-04 | Existing DEACT/BANNED unfollow | Thành công dù public profile không mở |
| IMP-05 | Topic merge cạnh tranh Follow | Try guard409 hoặc toàn outcome đúng target, không dangling |
| IMP-06 | Notification persist fails | Rollback Follow; SSE không gửi |
| IMP-07 | SSE offline sau commit | Follow/Notice vẫn committed |
| IMP-08 | XOR/unique source schema | Invalid tuple rejected, duplicate không có |
| IMP-09 | Response cũ khác viewer | Không apply vào session mới |
| IMP-10 | Tag/Group/Post unsupported | Không tạo generic relation |

## 11. Quyết định và dependency cần review

GAP-SC-M07-002 chưa chốt new-follow target DEACTIVATED. Không biến quyết định kỹ thuật thành yêu cầu nguồn. Duplicate desired-state200 là đề xuất idempotency; DR-TOPIC-CATALOG-GUARD kế thừa Topic cần acceptance cạnh tranh trước bật lifecycle.

Điểm còn mở: `GAP-SC-M07-002`, `DR-TOPIC-CATALOG-GUARD`.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence có diễn giải authored 1..N ngày 07/12/2026; đã xem preview trên nền tối. Audit 60 liên kết, snapshot SHA-256 và đối chiếu method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu; chưa compile application hoặc chạy PostgreSQL/browser runtime, user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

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
