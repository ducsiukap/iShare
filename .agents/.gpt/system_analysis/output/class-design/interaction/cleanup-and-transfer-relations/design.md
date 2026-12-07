# Dọn Bookmark và chuyển/dọn quan hệ theo lifecycle — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `interaction`, Thành viên 2. Một design.md cuối cùng và SVG, không chương báo cáo. Chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

AUT-M02-003 primary; Topicmerge/delete và Userdeletion handoffs. SC-M01-022 chỉ countercase bảo toàn khi vô hiệu hóa tạm. Không tính các handoff này thành SC primary mới.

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
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md)
- [SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md)

- [account-lifecycle-job/design.md](../../user/account-lifecycle-job/design.md)

- [delete-restore-post/design.md](../../post/delete-restore-post/design.md)

## 2. Boundary, controls và operation suy ra

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| Post permanent transition | in | purge Post in Contentworkflow |
| User DELETED | in | purge Deleted User in Userworkflow |
| Topic merge/delete | in | Interaction Topic Service bridge |
| DEACTIVATED/BANNED | in | No cleanup; retainedrows |
| list/query state | out | saucommit không permanent orphan |

## 3. Client: composition, state và lớp

N/A: nội bộ từ Content/User/Topic workflow sau quyết định lifecycle hợp lệ. Không tạo màn hình, actor Scheduler, REST purge admin hoặc job định kỳ mới. Diagrams tập trung lớp server và sequencecaller thật.

Client N/A: lời gọi nội bộ từ workflow/lifecycle, không dựng trang, HTTP admin hoặc actor Scheduler giả.

## 4. Server: lớp, entity và owner

Các service interface/impl và method mới là proposed contracts; không nhận entity source là use-case implementation đã chạy.

```mermaid
classDiagram
    direction TB
    namespace Service {
      class InteractionLifecycleService {
        <<interface>>
        +purgePost(postId) CleanupReceipt
        +purgeDeletedUser(userId) CleanupReceipt
        +transferTopic(sourceId,targetId) TransferReceipt
        +removeTopic(topicId) CleanupReceipt
      }
      class InteractionLifecycleServiceImpl {
        +purgePost(postId) CleanupReceipt
        +purgeDeletedUser(userId) CleanupReceipt
        +transferTopic(sourceId,targetId) TransferReceipt
        +removeTopic(topicId) CleanupReceipt
      }
    }
    namespace Repository {
      class FollowRepository {
        +deleteByFollower(userId) long
        +deleteIncomingUser(userId) long
        +deleteByTopic(topicId) long
        +countByTopic(topicId) long
        +deleteSourceTopicDuplicates(sourceId,targetId) long
        +moveRemainingTopic(sourceId,targetId) long
      }
      class BookmarkRepository {
        +deleteByPost(postId) long
        +deleteByPosts(postIds) long
        +deleteByOwner(userId) long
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
      class Bookmark {
        +id Long
        +savedAt Instant
        +user User required
        +post Post required
        +Bookmark(savedAt,user,post)
      }
    }
    namespace OwnerContracts {
      class PostPermanenceTx {
        +expire(candidate,now) JobOutcome
      }
      class AccountLifecycleWorkflowImpl {
        +purge(userId,cycle) JobOutcome
      }
      class TopicWorkflow {
        +mergeTopics(actor,sourceId,targetId) void
        +deleteTopic(actor,topicId) void
      }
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
      class PostLifecycleService {
        +lockAndDelete(postId) DeletedPostContext
        +pageAllAuthoredPostIds(userId,cursor,limit) PostIdPage
      }
      class TopicLifecycleService {
        +lockAndValidateMerge(sourceId,targetId) TopicMergeContext
        +validateDelete(topicId) TopicDeleteContext
        +retire(topicId) void
      }
      class InteractionTopicService {
        +transferFollows(sourceId,targetId) TransferReceipt
        +followCount(topicId) long
        +removeTopicFollows(topicId) long
      }
    }
    InteractionLifecycleServiceImpl ..|> InteractionLifecycleService
    InteractionLifecycleServiceImpl --> FollowRepository
    InteractionLifecycleServiceImpl --> BookmarkRepository
    TopicWorkflow --> InteractionTopicService
    InteractionTopicService --> InteractionLifecycleService
    InteractionTopicService --> FollowRepository : preview count only
    AccountLifecycleWorkflowImpl --> PostLifecycleService
    PostPermanenceTx --> PostLifecycleService
    TopicWorkflow --> TopicLifecycleService
    TopicWorkflow --> ClassificationMutationGuard
    namespace DTO {
      class CleanupReceipt {
        +bookmarksRemoved long
        +userFollowsRemoved long
        +topicFollowsRemoved long
      }
      class TransferReceipt {
        +sourceId Long
        +targetId Long
        +duplicatesRemoved long
        +relationsMoved long
      }
    }
    namespace ExistingCallerBridges {
      class BookmarkCleanupService {
        +removeForPermanentPost(id) long
      }
      class InteractionErasureService {
        +eraseFollowsAndBookmarks(userId) ErasureCounts
      }
      class UserLifecycleService {
        +lockEligible(userId,cycle) LifecycleSnapshot
      }
      class ErasureCounts {
        +bookmarksRemoved long
        +userFollowsRemoved long
        +topicFollowsRemoved long
      }
    }
    PostPermanenceTx --> BookmarkCleanupService
    BookmarkCleanupService --> InteractionLifecycleService
    AccountLifecycleWorkflowImpl --> InteractionErasureService
    InteractionErasureService --> InteractionLifecycleService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và field mapping

Không public HTTP. Các method nội bộ thuộc Interaction, được workflow gọi trong transaction REQUIRED; receipt chứa số dòng thực sự bị ảnh hưởng, không tạo audit hoặc Notice mới. `InteractionTopicService` là bridge khớp Topic design; logic relation nằm ở `InteractionLifecycleService`. Với Post/User, owner phải khóa và xác nhận đủ điều kiện chuyển trạng thái vĩnh viễn; cleanup và thay đổi trạng thái commit cùng nhau. Callback có thể chạy trước lệnh ghi tombstone cuối transaction theo Account design hiện có. Không yêu cầu trạng thái DELETED đã commit ở transaction khác và không nhận flag permanent=true từ client để cấp quyền.

| Trigger đúng | Writes Interaction | Không làm |
|---|---|---|
| Post permanent deleted | DELETE bookmarks WHERE post_id=:id cho mọi owner | Không remove chỉ visible/current owner; không xóa follows |
| User **DELETED** | DELETE own bookmarks; DELETE bookmarks cho **mọi** Post author ID qua Post owner; DELETE follows follower_id=user OR followed_user_id=user | Không cascade lịch sử Notification/feedback/upvote/points của owner khác |
| User DEACTIVATED/BANNED | **No cleanup** follows/bookmarks | Không delete quan hệ tạm; list filter/placeholder thuộc read policy |
| Topic source→target merge | Delete source pair trùng target rồi UPDATE remaining source.topic_id→target | Không tạo Notice, không timestamp refresh/new Follow insert |
| Topic standalone delete | DELETE follows WHERE topic_id=:topic | Không xóa User Follow, không quyết delete Topic thay Topic owner |

SC-M01-022 là **vô hiệu hóa tạm**, supplementary countercase no-op; không dùng nó làm purge. Nguồn xóa User vĩnh viễn FR-M01-12.08/AUT-M01-002. Bổ sung SC-M05-006 đúng nguồn delete Topic, SC-M05-005 merge. AUT-M02-003 explicitly không Scheduler; trigger lifecycle được điều phối trực tiếp.

Topic dedup SQL shape: DELETE FROM follows s WHERE s.topic_id=:src AND EXISTS(SELECT 1 FROM follows t WHERE t.follower_id=s.follower_id AND t.topic_id=:dst); UPDATE follows SET topic_id=:dst WHERE topic_id=:src. Cả hai own-table, bind params, exclusive guard; giữ target followed At nếu duplicate, source followed At/id nếu moved. Follow constructor không gọi khi merge; tránh User FK late locks. Unique pair +XOR phải vẫn đúng sau merge. Source/target không same và live do Topic owner kiểm.

User deletion authored Post IDs phải lấy Post Lifecycle Service.page All Authored Post Ids including hidden/pending/permanent, không public search/feed/ACTIVE only. Batch 200 technical, loop EOF, xóa Bookmark theo batch không total cap. Return counts cộng actual delete, own bookmark vs authored bookmark có giao nhau thì đã xóa không double count. User Follow.delete outgoing +incoming không self nên cộng được; self dirty data cần sanitize trước schema. Không log toàn bộ IDs/private content vào receipt. Bulk SQL clear/evict affected managed Follow/Bookmark hoặc repository flush strategy để tránh persistence context giữ stale rows; không clear nguyên context làm mất các managed Post/Topic chưa flush. Cần explicit flush trước bulk và detach affected entities theo controlled owner API.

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

### Nối đúng contract đã công bố của các module

- Post design gọi `BookmarkCleanupService.removeForPermanentPost(id):long` từ `PostPermanenceTx`. Bridge delegate `InteractionLifecycleService.purgePost`, trả bookmarksRemoved. Outer ExpireDeletedPostJob đã thuộc Post workflow; không tạo job Interaction thứ hai.
- Account design gọi `InteractionErasureService.eraseFollowsAndBookmarks(userId):ErasureCounts` từ `AccountLifecycleWorkflowImpl` qua TransactionTemplate. Bridge delegate `purgeDeletedUser`; User owner giữ quyền quyết định deadline/cycle và thời điểm ghi tombstone. Required cleanup có thể chạy trước lệnh ghi DELETED cuối transaction, miễn owner đã lock/recheck eligible và **commit cùng nhau**; không yêu cầu state đã commit DELETED trước callback.
- Topic dùng đúng `InteractionTopicService.transferFollows(source,target):TransferReceipt`, `removeTopicFollows(id):long`, `followCount(id):long`. Bridge không có repository của Topic/Post. followCount gọi FollowRepository.countByTopic, đọc own follows WHERE topic_id=id cho admin preview tổng quan hệ thô, không public people count; snapshot preview không commit grant.
- Method mới trong tài liệu là phần hiện thực cho các port trên, không thay tên caller mà không sửa hợp đồng. Đây là interface adaptation trong code sắp gen; không sửa tài liệu User/Post/Topic đã review trong lượt này.

## 6. Thực thi, transaction, failure và trade-off

**Content permanent:** workflow authorized actor→preplan User locks→Post lock +mark permanent→Interaction purge Post→required owner writes→commit. Nếu purge fails rollback Post state, không trả xóa thành công rồi hẹn job. Session current gate khác job internal, không actor Scheduler.

**User deletion:** User Lifecycle locks User và state DELETED trong required tx, Post owner lấy authored IDs của User (all states, immutable author invariant), block concurrent author writes vì cùng User lock. Khóa affected Posts ascending khi owner state cần write theo lifecycle; Interaction purge Deleted User deletes ownerbookmarks, bookmarks trên bài của tác giả qua owner paged IDs, outgoing+incoming User follows. Bookmark save prelocks actor/author→Post nên không sống lại row sau cleanup. User cleanup không khóa User khác sau Post; delete FK children chỉ thao tác own rows. Lỗi tại bất kỳ stage rollback account state+cleanup. Khối lượng lớn giữ transaction lâu; đo execution và timeout, không tự chia commit để claim atomicity. Nếu muốn soft-delete/phased purge cần ADR mới cùng read policy.

**Topic merge/delete:** Topic Workflow exclusive catalog guard try-only; validate classification via Topic/Post owners theo Topic design. Gọi Interaction Topic Service bridge, bulk dedup+move hoặc delete Topic follows trong cùng tx, Topic retire sau required writes. Không User late lock/new FK insert. Standalone Topic delete không tự approved bằng zero public Post count; Topic owner phải kiểm mọi linked non Draft. Concurrent Follow Topic try Shared bận409, retry user sau refetch; không lost follow. Audit workflow nếu Topic requires thuộc common, không tạo Follow audit/Notice.

Trade-off: synchronous required cleanup giữ post/account/topic với relation consistent nhưng transaction có thể dài. Async job/outbox dễ scale hơn nhưng có orphan window +đòi read guard/repair/state-machine, ngoài baseline ADR. Chọn trực tiếp đồng bộ, đo thật trước đổi; không tự tạo Scheduler vì thấy AUT. Merge update tại chỗ giữ timestamps/rẻ hơn delete+reinsert nhưng cần dedup trước unique và clear stale context đúng scope.

## 7. Sequence client

N/A — trigger nội bộ, không request UI giả.

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant W as PostPermanenceTx
    participant U as UserAccessService
    participant P as PostLifecycleService
    participant BC as BookmarkCleanupService
    participant I as InteractionLifecycleService
    participant B as BookmarkRepository
    W->>U: lockOrdered(actorAuthorPlan)
    W->>P: lockAndDelete(postId)
    W->>BC: removeForPermanentPost(postId)
    BC->>I: purgePost(postId)
    I->>B: deleteByPost(postId)
    I-->>BC: CleanupReceipt
    BC-->>W: bookmarksRemoved
    W-->>W: commit required lifecycle
```

[![Sequence — server-post-cleanup](diagrams/server-post-cleanup.svg)](diagrams/server-post-cleanup.svg)

<!-- sequence-steps:authored:start -->

1. PostPermanenceTx lập User lock plan theo Content/User protocol; đây là outer lifecycle đã được thiết kế, không HTTP purge mới.

2. Post owner khóa và recheck candidate/cycle, ghi permanent state trong transaction chưa commit.

3. Gọi đúng BookmarkCleanupService.removeForPermanentPost đã được Post design công bố.

4. Bridge delegate purgePost trong cùng transaction; không afterCommit hoặc cron Interaction.

5. Xóa Bookmark của mọi owner trên Post, trả actual count.

6. Interaction trả CleanupReceipt về bridge, lỗi required write rollback cả Post state.

7. Bridge trả bookmarksRemoved đúng kiểu long mà Post caller công bố, không serialize receipt nội bộ vào HTTP.

8. Workflow commit sau các required owner writes; GET sau commit không giữ placeholder cho Post permanent.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as AccountLifecycleWorkflowImpl
    participant U as UserLifecycleService
    participant E as InteractionErasureService
    participant I as InteractionLifecycleService
    participant P as PostLifecycleService
    participant B as BookmarkRepository
    participant F as FollowRepository
    alt temporary DEACTIVATED or BANNED
    W->>W: preserve relations
    else eligible irreversible purge cycle
    W->>U: lockEligible(userId,cycle)
    W->>E: eraseFollowsAndBookmarks(userId)
    E->>I: purgeDeletedUser(userId)
    I->>B: deleteByOwner(userId)
    loop every authored Post ID batch to EOF
    I->>P: pageAllAuthoredPostIds(userId,cursor,200)
    I->>B: deleteByPosts(postIds)
    end
    I->>F: deleteByFollower(userId)
    I->>F: deleteIncomingUser(userId)
    I-->>E: CleanupReceipt
    E-->>W: ErasureCounts
    W-->>W: commit required account lifecycle
    end
```

[![Sequence — server-user-cleanup](diagrams/server-user-cleanup.svg)](diagrams/server-user-cleanup.svg)

<!-- sequence-steps:authored:start -->

1. Nhánh vô hiệu hóa tạm hoặc ban giữ Follow/Bookmark; đây là countercase, không chạy purge.

2. AccountLifecycleWorkflowImpl gọi lockEligible để khóa User và recheck cycle/deadline trước quyết định purge; không đòi trạng thái DELETED đã commit.

3. Gọi InteractionErasureService.eraseFollowsAndBookmarks đúng contract Account design.

4. Bridge delegate purgeDeletedUser trong cùng required transaction.

5. Xóa Bookmark do tài khoản sở hữu; count không cộng trùng ở authored loop.

6. Post owner trả từng batch tất cả authored Post IDs gồm hidden/pending/permanent, không foreign SQL hoặc public filter.

7. Xóa Bookmark của mọi owner trên các Post đó, loop tới EOF không cap tổng.

8. Xóa mọi outgoing User/Topic Follow của User.

9. Xóa incoming User Follow tới User; không xóa Topic relation của người khác.

10. Interaction trả actual receipt cho bridge, không xóa lịch sử Notification.

11. Bridge map sang ErasureCounts đúng contract User caller.

12. Commit cleanup cùng User tombstone; lỗi required owner rollback toàn transaction.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as TopicWorkflow
    participant G as ClassificationMutationGuard
    participant T as TopicLifecycleService
    participant S as InteractionTopicService
    participant I as InteractionLifecycleService
    participant F as FollowRepository
    W->>G: tryExclusive()
    alt merge source to target
    W->>T: lockAndValidateMerge(sourceId,targetId)
    W->>S: transferFollows(sourceId,targetId)
    S->>I: transferTopic(sourceId,targetId)
    I->>F: deleteSourceTopicDuplicates(sourceId,targetId)
    I->>F: moveRemainingTopic(sourceId,targetId)
    I-->>S: TransferReceipt
    else standalone Topic delete
    W->>T: validateDelete(topicId)
    W->>S: removeTopicFollows(topicId)
    S->>I: removeTopic(topicId)
    I->>F: deleteByTopic(topicId)
    end
    W->>T: retire(topicId)
    W-->>W: commit required workflow
```

[![Sequence — server-topic-transfer](diagrams/server-topic-transfer.svg)](diagrams/server-topic-transfer.svg)

<!-- sequence-steps:authored:start -->

1. Catalog lifecycle guard cùngprotocol writers; busy 409 abort.

2. Owner kiểm live/not self+Post classification contracts.

3. Bridge signature từ Topic design, required tx.

4. Logic own follows một nơi.

5. Giữ existingtargetpair +target followed At.

6. UPDATE FK tại chỗ, giữ source followed At/id; không constructor/late User lock.

7. Actualduplicates/moved, không Notice.

8. Owner kiểm mọi linked non Draft, không public count.

9. Không remove User Follow.

10. Ownscope required.

11. Actualdelete count.

12. Retire source/deleted Topic sau required classifications+followwrites.

13. Failure rollback all; guard release ở transaction end.

<!-- sequence-steps:authored:end -->

## 9. Trace E, terminal, AUT và giới hạn nguồn

### AUT

| ID | Trigger | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M02-003 | Bài lưu bị xóa hẳn hoặc tác giả DELETED; hoặc chính người lưu DELETED | Xóa bookmark bị ảnh hưởng; trường hợp chính người lưu DELETED thì M01 xóa mọi bookmark của họ. Tạm mất quyền không xóa bookmark. Không dựng actor Scheduler. | FR-M02-07.06, BR-M02-30, FR-M01-12.08 |

RULE-M02 theo US-M02 về quyền profile/own Bookmark/state/listorder; RULE-M07 theo US-M07 về Follow/first notice. AUT của owner khác là handoff, không chuyển ownership hoặc tự tạo cron. GAP bio counter M02-001, security self M07-001 và proposal M07-003 không thuộc các luồng này. GAP-M07-002 chỉ ảnh hưởng bắt đầu Follow DEACTIVATED; NOTE-M02-04 chưa chốt unbookmark absent/network/storage behavior. Không tự đổi source status hoặc biến IMP thành SC nguồn.

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Dùng Postgre SQL thật kiểm unique/FK/locks/rollback, browser kiểm focus/generation/current account và fake delivery để không gửi email/SSE thật khi kiểm tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Delete Post nhiều Bookmarkowners | Tất cả related rows removed, Followuntouched |
| IMP-02 | Author DELETED với hidden/pending/permanent Posts | Không Bookmark trên authored Post sốngsót |
| IMP-03 | Owner DELETED không phải tác giả | Own bookmarks +out/in Follows removed |
| IMP-04 | DEACTIVATED/BANNED | Zero deletes; recover old timestamps |
| IMP-05 | Merge A→B cóoverlap | Keep B timestamp; move A-only giữ timestamp/id |
| IMP-06 | Delete Topic | Chỉ Topic follows removed, User follow unchanged |
| IMP-07 | Save/Follow cạnh tranh lifecycle | Lockguardprotocol không dangling row/lost relation |
| IMP-08 | Cleanup fails DB | Rollback Post/User/Topicstate +mọi required writes |
| IMP-09 | Batch201+authored Posts | Loop EOF không truncated 200 |
| IMP-10 | First-follow history after Usercleanup | Không purge Notification bằng Interaction |
| IMP-11 | Bulk query persistence context | Không staleentityflush resurrect relationships |
| IMP-12 | Repeated internalpurge | Counts0/no-op, không lỗi partialstate |

## 11. Quyết định và dependency cần review

DR-TOPIC-CATALOG-GUARD kế thừa Topic: phải nghiệm thu mọi writer cùng protocol trước bật merge/delete. Chỉnh supplementarysource trong register: SC-M01-022 là temporary no-op, thêm SC-M05-006 và FR-M01-12.08/AUT-M01-002 cho delete thật. Không đổi primaryownership77 SC/32 AUT. Atomiccleanup là quyết định technical đã nêu, không lời hứa runtime.

Điểm còn mở: `DR-TOPIC-CATALOG-GUARD`.

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 3 sequence có diễn giải authored 1..N ngày 07/12/2026; đã xem preview trên nền tối. Audit 42 liên kết, snapshot SHA-256 và đối chiếu method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu; chưa compile application hoặc chạy PostgreSQL/browser runtime, user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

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
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/us/US-M01.md` | e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9 |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `docs/specs/fr/FR-M05.md` | eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa |
| `docs/specs/scenarios/M05/SC-M05.md` | 260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764 |
| `.agents/.gpt/system_analysis/output/class-design/user/account-lifecycle-job/design.md` | 331977df64bef1f2559c116952e5e7b63ef515042fa8fe97abf4c8750e6d9ca8 |
| `.agents/.gpt/system_analysis/output/class-design/post/delete-restore-post/design.md` | ee8be5a363b0412598d88669c0653318747f11acb104548e1b0be59652c9d6b7 |
