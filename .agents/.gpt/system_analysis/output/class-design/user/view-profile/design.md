# Xem hồ sơ theo quyền người xem — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:view-profile revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Guest hoặc người có phiên mở /u/{username}. resolve username **hiện hành** không phân biệt hoa/thường; own/visitor quyết định backend theo viewer principal, không query isOwner từ FE. Target ACTIVE/BANNED có hồ sơ; DEACTIVATED/DELETED hoặc username không tồn tại trả cùng not found. user giữ thông tin cá nhân, điểm scalar; interaction giữ Follow/Bookmark, statistics giữ badge/danh hiệu, post giữ bài, chat giữ conversation. Các thao tác đó chỉ handoff/owner API, không chuyển dữ liệu về user module.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md)
- [US-M02.md](../../../../../../../docs/specs/us/US-M02.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [DB-M01.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [user.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [design.md](../login-and-access/design.md)
- [design.md](../logout/design.md)
- [SCR-M02-01--BANNED--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned--desktop.dc.html)
- [SCR-M02-01--BANNED-following--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--banned-following--desktop.dc.html)
- [SCR-M02-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop--dark.dc.html)
- [SCR-M02-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--default--desktop.dc.html)
- [SCR-M02-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--empty--desktop.dc.html)
- [SCR-M02-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--guest--desktop.dc.html)
- [SCR-M02-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--loading--desktop.dc.html)
- [SCR-M02-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--long--desktop.dc.html)
- [SCR-M02-01--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--mod--desktop.dc.html)
- [SCR-M02-01--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--not-found--desktop.dc.html)
- [SCR-M02-01--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner--desktop.dc.html)
- [SCR-M02-01--owner-bookmark-empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-bookmark-empty--desktop.dc.html)
- [SCR-M02-01--owner-DELETED--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--owner-deleted--desktop.dc.html)
- [SCR-M02-01--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-01--visitor--desktop.dc.html)
- [SCR-M02-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop--dark.dc.html)
- [SCR-M02-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--default--desktop.dc.html)
- [SCR-M02-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--empty--desktop.dc.html)
- [SCR-M02-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--guest--desktop.dc.html)
- [SCR-M02-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-02--loading--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| avatar/name/bio/grade/joinedAt/points/badges/title/counts | out | ProfileQueryService.view(username,viewer):ProfileView; user scalar+owner DTO |
| Tabs posts/bookmark/DELETED | out/sub | post/interaction APIs kiểm self và quyền nhóm, không FE lọc dữ liệu đã leak |
| Edit / followers / Following / Message | sub | Edit chính chủ; counts authenticated mở interaction; direct chat authenticated khác self mở chat owner |


## 3. Thiết kế client và UI trace

SCR-M02-01 owner/visitor/guest/BANNED/BANNED-following/owner-DELETED/bookmark-empty/empty/not-found/loading/long/mod và dark; SCR-M02-02 follow dialog thuộc interaction được đọc để đúng handoff. header avatar/tên; own3tabs, visitor1tab. Guest không nhắn tin/edit, click follow counts yêu cầu login. Không hiện warning/username history/social links/stars hoặc tiến độ badge.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| ProfilePage:username:string,viewer:CurrentUser\|null | route/session verified | route-change tăng generation; cancel request cũ, không cho user A response vào user B |
| tab:posts/bookmark/DELETED,cursor:string\|null,items:typed[] | posts/null/[] | đổi tab reset cursor; preserve targetId từ response; API kiểm self |
| view:ProfileView\|null,PENDING,error,canMessage | null/false/null/serverDTO | self không message/edit only self; BANNED targetlabel không làm viewer BANNED by pass gate |
| Interaction/Chat handoff:targetId:number | verified ProfileView.id | Guest counts→login; chat POST(owner command) không direct SQL user |


```mermaid
classDiagram
    direction TB
    namespace View {
      class ProfilePage {
        +avatar Avatar
        +bioText Text
        +grade GradeLabel
        +points Text
        +badges Badge[]
        +followersButton Button
        +followingButton Button
        +editLink Link
        +messageButton Button
        +tabs Tabs
        -username string
        -viewerId number
        -tab ProfileTab
        -cursor string
        -requestEpoch number
        -view ProfileView
        +load() Promise~void~
        +onTabChange(tab) Promise~void~
        +onFollowers() void
        +onMessage() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +viewProfile(username) Promise~ProfileView~
      }
      class PostApi {
        +profilePosts(targetId,tab,cursor) Promise~PostPage~
      }
      class InteractionApi {
        +followers(targetId) Promise~UserPage~
        +bookmarks(cursor) Promise~BookmarkPage~
      }
      class ChatApi {
        +openDirect(targetId) Promise~ConversationRef~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Types {
      class ProfileView {
        +id number
        +username string
        +displayName string
        +avatarUrl string
        +bio string
        +gradeLevel GradeLevel
        +joinedAt string
        +points number
        +badges BadgeView[]
        +weeklyTitle TitleView
        +followers number
        +following number
        +isOwner boolean
        +isBanned boolean
        +canMessage boolean
        +tabs ProfileTab[]
      }
      class AuthStore {
        +mergeIfEpoch(snapshot,epoch) void
      }
      class AccessRouter {
        +resolve(access,next) void
      }
    }
    ProfilePage --> UserApi
    ProfilePage --> PostApi
    ProfilePage --> InteractionApi
    ProfilePage --> ChatApi
    ProfilePage --> ProfileView
    UserApi --> SharedApi
    PostApi --> SharedApi
    InteractionApi --> SharedApi
    ChatApi --> SharedApi
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

ProfileController → user.service.ProfileQueryService/Impl; UserRepository.findCurrentByUsernameIgnoreCase dùng lower(username)=lower(:input), không tra Alias/history. ProfileRepository.findByUserId cùng owner; user.totalPoints trả ngay current scalar, không query bảng leaderboard snapshot. FollowQueryService.counts (interaction) lọc và đếm theo status hiện hành; RewardQueryService.earnedForProfile (statistics) chỉ earned badge và title tuần vừa chốt, không progress/historical wins. Ports read theo ADR Q5, không query foreign repo qua JPA user.getEarnedBadges hoặc user.getFollowers.

ProfileViewMapper.map construct DTO: id/username/displayName/createdAt/totalPoints từ user; avatar/bio/grade từ Profile hoặc default avatar; status chỉ hiển thị isBanned, không warning; fields denied không serialize. isOwner=viewerId==targetId sau xác thực, tabs và canMessage backend-derived. user 1–0..1Profile; không trả email/password/googleLink/isRoot/deactivatedAt/code collections.

profilePosts **owner PostApi**: page(targetId,viewer,tab,cursor) khóa quyền ở post/group owner. Visitor chỉ publish ed nonhidden/nonanonymous, private group chỉ member; self thêm draft/PENDING/rejected/self hidden/anonymous có nhãn, không lẫn DELETED tab. Sort createdAt DESC,id DESC (tie id kỹ thuật), cursor default20/max50 đề xuất. Bookmark tab do interaction, stub Nội dung không tồn tại giữ vị trí; DELETED tab self do post. ProfileQueryService có thể chỉ trả header và FE tải tab sau; không buộc aggregation one transaction với mọi list. Không tự mở quyền guest vì endpoint user Profile public.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class ProfileController {
        +view(username,viewer) ApiResponse~ProfileView~
      }
    }
    namespace Service {
      class ProfileQueryService {
        <<interface>>
        +view(username,viewer) ProfileView
      }
      class ProfileQueryServiceImpl {
        +view(username,viewer) ProfileView
      }
      class ProfileViewMapper {
        +map(user,profile,counts,rewards,viewer) ProfileView
      }
    }
    namespace Repositories {
      class UserRepository {
        +findCurrentByUsernameIgnoreCase(username) Optional~User~
      }
      class ProfileRepository {
        +findByUserId(id) Optional~Profile~
      }
    }
    namespace OwnerReadPorts {
      class FollowQueryService {
        +counts(targetId,viewer) FollowCounts
      }
      class RewardQueryService {
        +earnedForProfile(targetId,currentWeek) RewardSummary
      }
      class ProfilePostQueryService {
        +page(targetId,viewer,tab,cursor) PostPage
      }
    }
    namespace Entities {
      class User {
        +id Long
        +username String
        +displayName String
        +status AccountStatus
        +createdAt Instant
        +totalPoints int
      }
      class Profile {
        +avatar String
        +bio String
        +gradeLevel GradeLevel
      }
    }
    ProfileController --> ProfileQueryService
    ProfileQueryServiceImpl ..|> ProfileQueryService
    ProfileQueryServiceImpl --> UserRepository
    ProfileQueryServiceImpl --> ProfileRepository
    ProfileQueryServiceImpl --> ProfileViewMapper
    ProfileQueryServiceImpl --> FollowQueryService
    ProfileQueryServiceImpl --> RewardQueryService
    UserRepository --> User
    ProfileRepository --> Profile
    User "1" -- "0..1" Profile
    namespace ContentOwner {
      class ViewerAccessService {
        +resolveViewer(viewer) ViewerContext
      }
      class ProfilePostController {
        +page(targetId,viewer,tab,cursor) ApiResponse~PostPage~
      }
      class GroupReadService {
        +visibleMembershipScope(viewer,targetId) VisibilityScope
      }
      class PostRepository {
        +pageVisibleToViewer(targetId,scope,tab,cursor) List~PostCardProjection~
      }
    }
    ProfileQueryServiceImpl --> ViewerAccessService
    ProfilePostController --> ProfilePostQueryService
    ProfilePostQueryService --> GroupReadService
    ProfilePostQueryService --> PostRepository
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| Declaring/implementing owner | typed signature và data access |
|---|---|
| ProfileQueryService/Impl | view(username:String,viewer:optional<CurrentUser>):ProfileView, read-only; user repositories only |
| ViewerAccessService | resolveViewer(optional<CurrentUser>):ViewerContext; session/status/current permission qua user owner |
| ProfileViewMapper | map(user,optional<Profile>,FollowCounts,RewardSummary,ViewerContext):ProfileView; constructor DTO allowlist |
| Post controller → ProfilePostQueryService | page(targetId:long,viewer:ViewerContext,tab:ProfileTab,cursor:Cursor?):PostPage; PostRepository.pageVisibleToViewer(...):List<PostCardProjection> |
| GroupReadService | visibleMembershipScope(viewer,targetId):VisibilityScope, read owner group; before post pagination |
| InteractionApi/owner | GET /me/bookmarks, GET /users/{id}/followers|following; guest lists401, no arbitrary foreign bookmark query |

header is pure read: không user/Profile constructor hoặc mutation/notification/transaction commit giả. Mapping joinedAt=user.createdAt, points=user.totalPoints, bio/grade nullable, badges chỉ earned, weeklyTitle duy nhất closedWeek; no field được trả mà không có projection/owner source. Read aggregation nhiều owner không hứa snapshot atomic; khi target lifecycle đổi trong lúc đọc, recheck presentation trước response hoặc dùng snapshot/version nhất quán để không leak private data. no-store theo viewer đơn giản an toàn nhưng giảm cache hit; cache có key viewer+permissions+version hiệu quả hơn, cần invalidation khi logout/status đổi. Không sửa code application ở lượt tài liệu.

Các participant bổ sung trong server sequence là owner hợp đồng triển khai: ViewerAccessService thuộc user; ProfilePostController/ProfilePostQueryService/PostRepository thuộc post; GroupReadService thuộc group. ProfileQueryService không inject PostRepository. Handoff follow/chat/edit chỉ dùng targetId từ DTO đã authorize; actions của TV2 không bị biến thành implementation user. Dùng UI controls và artboard đã dẫn; PENDING/error/abort/request-generation thêm ở FE, không FR mới.

## 5. HTTP, DTO và guard

```typescript
type ProfileTab = 'posts'|'bookmark'|'deleted'
type ProfileView = {id:number;username:string;displayName:string;avatarUrl:string;
  bio:string|null;gradeLevel:'GRADE_10'|'GRADE_11'|'GRADE_12'|null;joinedAt:string;
  points:number;badges:BadgeView[];weeklyTitle:TitleView|null;followers:number;following:number;
  isOwner:boolean;isBanned:boolean;canMessage:boolean;tabs:ProfileTab[]}
type BadgeView = {id:number;name:string;earnedAt:string}
type TitleView = {name:string;closedWeekId:string}
```

GET /users/by-username/{username}:200 ProfileView, 404 cùng message cho unknown/DEACTIVATED/DELETED; invalid session không được ngầm own. header data private per viewer không public cache; Cache-Control no-store hoặc key ed viewer cache đề xuất, tránh shared cache own fields. GET /users/{id}/posts?tab=posts|DELETED&cursor owner post; GET /me/bookmarks owner interaction, foreign user's bookmark403. Follow lists owner interaction authenticated, guest401→login. ChatApi.openDirect(targetId) handoff TV2, không claim conversation đã tồn tại trong ProfileView.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. resolve username hiện hành casefold; user target visibility gate trước khi gọi counts/rewards/list. DEACTIVATED/DELETED404 và không đọc phụ để leak existence. BANNED **target** vẫn public, BANNED **viewer** bị AccountGate chung, hai khái niệm độc lập.
2. Read user+optional Profile scalar/projection cùng owner, derive self từ authenticated viewer. Không get lazy graph. Read counts/rewards qua batch/owner API; failure không thay bằng zero nếu chưa có kết quả thật.
3. ProfileViewMapper construct toàn bộ fields §5, DTO không chứa warning/private auth info. default avatar dùng asset chung, no delete/default secret.
4. FE show header, sau đó gọi tab API đúng module; post service recheck membership/status từng batch và filter **trước** pagination để không leak số lượng/cursor private. Own tab DELETED/bookmark không mở chỉ vì đổi query string.
5. followers click authenticated → interaction list; Guest→login. Edit→/Profile/edit; message chỉ authenticated khác self→chat handoff. Không tự đánh dấu follow/created conversation khi mới click link chưa có owner response.
6. username đổi không Alias: old route trống404 hoặc resolve user mới nếu old username được nhận lại. response hiện hành username từ owner canonical, không redirect tới tác giả cũ.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant U as Người xem
    participant P as ProfilePage
    participant API as UserApi
    participant PA as PostApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open current username route
    P->>API: viewProfile(username)
    API->>H: apiFetch header read
    H->>S: GET /api/v1/users/by-username/username
    alt Available target
    S-->>H: 200 ProfileView
    H-->>API: typed data
    API-->>P: ProfileView
    P->>PA: profilePosts(targetId,tab,cursor)
    PA->>H: apiFetch authorized page
    H->>S: GET content page
    S-->>H: PostPage or denied
    H-->>PA: typed page
    PA-->>P: items and nextCursor
    else Target unavailable
    S-->>H: 404 safe message
    H-->>API: target unavailable
    API-->>P: NotFound state
    end
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route/u/username lấy input, default tab posts; username cũ không tự redirect.

2. Capture route generation+viewer epoch, cancel request trước, clear header cũ để không hiện sai account.

3. optional authenticated policy; không tin self từ URL.

4. Một Server boundary, result tách header khỏi nội dung list.

5. authority tabs/permissions và fields whitelist từ backend.

6. Validate numeric envelope, không giả trạng thái bằng message.

7. apply chỉ nếu route+epoch hiện hành; render avatar tròn/default, bio trống không block.

8. default posts, select ed tab reset cursor; bookmarks gọi InteractionApi riêng self.

9. Không tái dùng private own list cho visitor, cache key gồm target/viewer/tab/cursor.

10. owner BE kiểm private group/anonymity/self trước query pagination.

11. List có nextCursor, DELETED/bookmark của người khác403 dù FE giả tab.

12. Giữ lỗi list độc lập header, không đổi404header thành empty mọi trường hợp.

13. Merge tránh trùng id, bỏ stale page của tab trước; no infinite retry.

14. unknown/lifecycle đều không có header/private links.

15. Transport typed404 không reveal email hay owner cũ.

16. Ẩn nút/tabs/header cũ, không redirect sang username mới.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as ProfileController
    participant A as ProfileQueryServiceImpl
    participant R as UserRepository
    participant V as ViewerAccessService
    participant P as ProfileRepository
    participant F as FollowQueryService
    participant S as RewardQueryService
    participant M as ProfileViewMapper
    participant PC as ProfilePostController
    participant PQ as ProfilePostQueryService
    participant PG as GroupReadService
    participant PR as PostRepository
    C->>A: view(username,verifiedViewer)
    A->>R: findCurrentByUsernameIgnoreCase(username)
    R-->>A: Optional User
    break Target unavailable
    A-->>C: 404 numeric envelope
    end
    A->>V: resolveViewer(verifiedViewer)
    V-->>A: ViewerContext
    A->>P: findByUserId(target.id)
    P-->>A: Optional Profile
    A->>F: counts(targetId,viewer)
    F-->>A: FollowCounts
    A->>S: earnedForProfile(targetId,closedWeek)
    S-->>A: RewardSummary
    A->>M: map(user,profile,counts,rewards,viewer)
    M-->>A: ProfileView
    A-->>C: ProfileView
    opt Separate content tab request
    PC->>PQ: page(targetId,viewer,tab,cursor)
    PQ->>PG: visibleMembershipScope(viewer,targetId)
    PG-->>PQ: permitted group ids or scope
    PQ->>PR: pageVisibleToViewer(targetId,scope,tab,cursor)
    PR-->>PQ: visible Post projections
    PQ-->>PC: PostPage(items,nextCursor)
    end
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller bind current username route và optional verified principal, không nhận isOwner từ query.

2. Query lower(username)=lower(input), chỉ current username, không Alias/history redirect.

3. ORM hydrate implicit; missing/DEACTIVATED/DELETED phải đi rejection trước đọc Profile.

4. Thông điệp người dùng không tồn tại giống nhau, không trả email/status lifecycle/old-username owner.

5. Viewer authority kiểm sid/status/access gate nếu gửi credential; invalid credential không tự coi là owner.

6. Guest readonly hoặc authenticated permissions; target BANNED chỉ là nhãn, không cấp quyền viewer BANNED.

7. Profile thuộc user owner; missingProfile dùng default avatar/null bio/grade thay vì tạo row chỉ vì GET.

8. Hydrate fields cần thiết, không load user foreign collections để đếm followers/badges.

9. Interaction owner đếm theo trạng thái hiện hành, excludes BANNED/DEACTIVATED accounts theo FR02.02.

10. scalar followers/following, không leak danh sách khi Guest chỉ xem số đếm.

11. Statistics owner trả earned badge và danh hiệu tuần vừa chốt; không all history/progress/stars.

12. DTO earned fields, không query leaderboard snapshot để lấy user.totalPoints hiện tại.

13. mapper lấy id/username/displayName/createdAt/totalPoints, Profile avatar/bio/grade và owner-derived permissions.

14. Construct explicit DTO allowlist: tabs self3/visitor1, canMessage chỉ auth khác self; không warning/email/password/history.

15. Read-only response serialize DTO trong owner boundary; no shared public cache của own fields.

16. Post controller/service là owner của list, không ProfileQueryService đọc PostRepository.

17. Group read port cấp quyền private-group, không tin tab/canView FE.

18. Quyền dùng trong query trước pagination, không lấy trang thô rồi FE lọc.

19. predicate self/visitor, status/anonymity/DELETED, createdAt DESC/id DESC; keyset limit có tie-break.

20. Guest/visitor chỉ publish ed nonhidden nonanonymous; self có thêm state theo FR, DELETED riêng self.

21. Map post cards bằng owner; bookmark thuộc InteractionApi riêng, không lộ dữ liệu trước authorization.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **14 nhánh E, 15 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M02-001 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan yêu cầu trang /u/LAN_12 của mình. | U-LAN ACTIVE; username=lan_12, display_name=Lan, avatar=lan-old.png, bio="Thích Toán 📐", Lớp=11, tham gia=01/09/2026, điểm=150, badge đã đạt=B100; chưa đạt B300; đạt Ngôi sao tuần ở tuần vừa chốt; followers=2, following=2; so username bỏ phân biệt hoa/thường | M2 | FR-M02-01.20, BR-M02-01, BR-M02-34 |
| M2 | SYSTEM | Hệ thống phân giải về U-LAN; xác định chính chủ, trả các trường hồ sơ, nút sửa và ba tab Bài viết/Bookmark/Đã xóa; mở Bài viết mặc định. Lọc nội dung theo UC-M02-008 rồi trả danh sách mới nhất trước, không hiện nút Nhắn tin cho chính mình. | avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Thứ tự tab Bài viết: P102, P101, P103, P104, P105, P106, P107 (dấu ẩn danh); không đưa P108/P109 vào tab này. Lan còn là thành viên G12; P109 thuộc tab Đã xóa. | END:SUCCESS | FR-M02-01.01, FR-M02-01.02, FR-M02-01.03, FR-M02-01.05, FR-M02-01.07, FR-M02-01.09, FR-M02-01.10, FR-M02-01.13, FR-M02-01.14, FR-M02-01.15, FR-M02-01.17, FR-M02-01.19, FR-M02-01.23, FR-M02-01.24, FR-M02-01.25, FR-M02-01.27, BR-M02-01, BR-M02-02, BR-M02-03, BR-M02-08, BR-M02-11, BR-M02-12, BR-M02-13, BR-M02-17, BR-M02-19, BR-M02-20, BR-M02-28, BR-M02-31, BR-M02-37 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | username không tồn tại, kể cả username cũ đã đổi và chưa có người nhận lại | 404 | E1.1 | E1.1 REJECTED: Hệ thống trả "người dùng không tồn tại"; không chuyển hướng theo tên cũ. Dữ liệu kết quả theo bước: /u/lan_old không có chủ hiện hành; Lan đã đổi sang lan_12 | FR-M02-01.21, FR-M02-01.22, BR-M02-34 |
| E2 | Tài khoản đích là DEACTIVATED hoặc DELETED | 404 | E2.1 | E2.1 REJECTED: Hệ thống thay toàn bộ nội dung hồ sơ bằng "người dùng không tồn tại"; không cung cấp danh sách theo dõi. Dữ liệu kết quả theo bước: U-LAN DEACTIVATED hoặc DELETED; không lộ bio/nội dung/danh tính | FR-M02-01.11, FR-M02-02.04, BR-M02-15 |
| E3 | username cũ đã được tài khoản khác nhận lại | 200 current owner of reused name | E3.1 | E3.1 SUCCESS: Hệ thống mở hồ sơ chủ hiện hành của username đó, không chuyển sang người sở hữu cũ; áp ngữ cảnh người xem và lọc bài của chủ mới. Dữ liệu kết quả theo bước: /u/lan_old nay thuộc U-TU ACTIVE; trả hồ sơ Tú, chỉ Bài viết và Nhắn tin vì Lan có phiên; không trả hồ sơ Lan | FR-M02-01.20, FR-M02-01.22, FR-M02-01.06, FR-M02-01.26, BR-M02-34 |
| E4 | Người có phiên đang xem hồ sơ người khác | 200 visitor | E4.1 | E4.1 SUCCESS: Hệ thống trả hồ sơ công khai, chỉ tab Bài viết, không nút sửa; có nút Nhắn tin dẫn tới M16. Lọc bài theo quyền hiện tại. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; người xem Minh không trong G12; nút Nhắn tin hiện | FR-M02-01.01, FR-M02-01.02, FR-M02-01.06, FR-M02-01.07, FR-M02-01.26, BR-M02-01, BR-M02-03, BR-M02-28 |
| E5 | Tài khoản đích BANNED, người yêu cầu khác chủ có phiên hợp lệ | 200 BANNED target | E5.1 | E5.1 SUCCESS: Hệ thống trả hồ sơ công khai với nhãn "Tài khoản đã bị khóa"; chỉ Bài viết theo quyền của người xem, không cấp quyền dùng phiên bình thường cho chủ tài khoản BANNED. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; U-LAN BANNED, Minh ACTIVE xem | FR-M02-01.01, FR-M02-01.06, FR-M02-01.07, FR-M02-01.12, BR-M02-16, FR-M01-05.06 |
| E6 | Bio rỗng, chưa đặt avatar/Lớp và không đạt danh hiệu tuần vừa chốt | 200 optional fields absent | E6.1 | E6.1 SUCCESS: Hệ thống trả hồ sơ theo quyền, dùng avatar mặc định dạng tròn, không hiển thị gì ở vị trí bio/Lớp; giữ badge đã đạt vĩnh viễn nhưng không hiện danh hiệu của các tuần cũ. Dữ liệu kết quả theo bước: U-LAN ACTIVE; username=lan_12, display_name=Lan, avatar=lan-old.png, bio="Thích Toán 📐", Lớp=11, tham gia=01/09/2026, điểm=150, badge đã đạt=B100; chưa đạt B300; đạt Ngôi sao tuần ở tuần vừa chốt; followers=2, following=2 thay bio="", avatar chưa đặt, Lớp trống; B100 vẫn có; chỉ đạt danh hiệu tuần cũ | FR-M02-01.02, FR-M02-01.03, FR-M02-01.04, FR-M02-01.10, FR-M02-01.18, FR-M02-01.24, FR-M02-01.25, BR-M02-05, BR-M02-08, BR-M02-13, BR-M02-32, BR-M02-37 |
| E7 | Người xem có phiên là thành viên G12 | 200 member-filtered post page | E7.1 | E7.1 SUCCESS: Hệ thống trả hồ sơ công khai người khác, chỉ tab Bài viết, nút Nhắn tin; đưa cả bài private G12 được phép vào đúng thứ tự tạo. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; P102 rồi P101, các bài còn lại loại; không lộ bài ẩn danh của người khác | FR-M02-01.06, FR-M02-01.07, FR-M02-01.19, FR-M02-01.26, BR-M02-28, BR-M02-31 |
| E8 | Chính chủ chọn tab Đã xóa sau khi hồ sơ đã được trả | 200 DELETED tab self, handoff post | E8.1 → E8.2 → E8.3 | E8.3 SUCCESS: Hệ thống hiển thị bài đã xóa còn được giữ của Lan tại tab Đã xóa theo M03; không thực hiện khôi phục. Dữ liệu kết quả theo bước: P109 thuộc Lan, đã xóa lúc 07/11 08:00, chưa bị xóa hẳn; không lẫn vào Bài viết | FR-M02-01.01, FR-M02-01.02, FR-M02-01.03, FR-M02-01.05, FR-M02-01.07, FR-M02-01.09, FR-M02-01.10, FR-M02-01.13, FR-M02-01.14, FR-M02-01.15, FR-M02-01.17, FR-M02-01.19, FR-M02-01.23, FR-M02-01.24, FR-M02-01.25, FR-M02-01.27, BR-M02-01, BR-M02-02, BR-M02-03, BR-M02-08, BR-M02-11, BR-M02-12, BR-M02-13, BR-M02-17, BR-M02-19, BR-M02-20, BR-M02-28, BR-M02-31, BR-M02-37, FR-M02-01.08, FR-M03-15.03 |
| E9 | Tại EP-Profile-FOLLOW, người có phiên chọn số followers sau khi xem hồ sơ | 200 Profile then handoff authenticated follow list | E9.1 → E9.2 → E9.3 | E9.3 SUCCESS: Hệ thống kiểm phiên và tài khoản đích, lọc trạng thái, trả danh sách followers mới nhất trước trong ngữ cảnh hồ sơ. Dữ liệu kết quả theo bước: Theo hướng followers: Minh, Tú; tổng 2. Theo hướng following: Minh, Tú; tổng 2. Mỗi hướng xếp theo đúng thời điểm bắt đầu quan hệ của hướng đó; không có tùy chọn ẩn danh sách.; Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. | FR-M02-01.01, FR-M02-01.02, FR-M02-01.03, FR-M02-01.05, FR-M02-01.07, FR-M02-01.09, FR-M02-01.10, FR-M02-01.13, FR-M02-01.14, FR-M02-01.15, FR-M02-01.17, FR-M02-01.19, FR-M02-01.23, FR-M02-01.24, FR-M02-01.25, FR-M02-01.27, BR-M02-01, BR-M02-02, BR-M02-03, BR-M02-08, BR-M02-11, BR-M02-12, BR-M02-13, BR-M02-17, BR-M02-19, BR-M02-20, BR-M02-28, BR-M02-31, BR-M02-37, FR-M02-02.01, FR-M02-02.02, FR-M02-02.03, FR-M02-02.06, FR-M02-02.07, FR-M02-02.08, FR-M02-02.09, BR-M02-14, BR-M02-27 |
| E10 | Tập bài đủ điều kiện của người xem là rỗng | 200 empty list | E10.1 | E10.1 SUCCESS: Hệ thống vẫn trả các thông tin hồ sơ và tab Bài viết theo đúng ngữ cảnh, danh sách bài rỗng; không chèn các bài không đủ quyền hoặc placeholder Bookmark vào tab này. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; snapshot không có bài đủ điều kiện: Bài viết=[] | FR-M02-01.02, FR-M02-01.05, FR-M02-01.06, FR-M02-01.07, FR-M02-01.17, FR-M02-01.19, BR-M02-28, BR-M02-31 |
| E11 | ACT-001 — Người khởi tạo là ACT-001 Guest: thay toàn bộ M1→M2, không giả lập đăng nhập. Kết quả chuẩn của đường này: END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | 200 Guest visitor | E11.1 → E11.2 | E11.2 SUCCESS: Hệ thống mở hồ sơ người khác chỉ đọc: trả thông tin công khai, chỉ Bài viết; không sửa/Bookmark/Đã xóa/Nhắn tin. Lọc private như người ngoài nhóm; không lộ bài ẩn danh. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; Guest chỉ thấy P101; trạng thái chuẩn ACTIVE | FR-M02-01.01, FR-M02-01.06, FR-M02-01.07, FR-M02-01.11, FR-M02-01.12, FR-M02-01.16, FR-M02-01.20, FR-M02-01.21, FR-M02-01.27, BR-M02-26, BR-M02-28, BR-M02-34 |
| E12 | ACT-001 — Guest tra cứu hồ sơ BANNED; thay toàn bộ M1→M2. Kết quả chuẩn của đường này: END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | 200 Guest BANNED target | E12.1 → E12.2 | E12.2 SUCCESS: Hệ thống trả hồ sơ chỉ đọc với nhãn Tài khoản đã bị khóa; chỉ tab Bài viết và P101 đủ quyền, không nút sửa hoặc Nhắn tin. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; U-LAN BANNED; Guest ngoài G12 | FR-M02-01.01, FR-M02-01.06, FR-M02-01.07, FR-M02-01.12, FR-M02-01.16, FR-M02-01.27, BR-M02-16, BR-M02-26, BR-M02-28 |
| E13 | ACT-001 — Guest tra cứu username không tồn tại hoặc tên cũ chưa có chủ hiện hành. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 404 Guest unknown | E13.1 → E13.2 | E13.2 REJECTED: Hệ thống trả người dùng không tồn tại, không chuyển hướng sang username mới. Dữ liệu kết quả theo bước: /u/lan_old không có tài khoản hiện hành | FR-M02-01.21, FR-M02-01.22, BR-M02-34 |
| E14 | ACT-001 — Guest tra cứu hồ sơ DEACTIVATED hoặc DELETED. Kết quả chuẩn của đường này: END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | 404 Guest nonvisible | E14.1 → E14.2 | E14.2 REJECTED: Hệ thống trả người dùng không tồn tại thay toàn bộ hồ sơ; không cung cấp danh sách riêng tư. Dữ liệu kết quả theo bước: U-LAN DEACTIVATED hoặc DELETED | FR-M02-01.11, FR-M02-02.04, BR-M02-15 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M2 | SUCCESS | Hệ thống phân giải về U-LAN; xác định chính chủ, trả các trường hồ sơ, nút sửa và ba tab Bài viết/Bookmark/Đã xóa; mở Bài viết mặc định. Lọc nội dung theo UC-M02-008 rồi trả danh sách mới nhất trước, không hiện nút Nhắn tin cho chính mình. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Thứ tự tab Bài viết: P102, P101, P103, P104, P105, P106, P107 (dấu ẩn danh); không đưa P108/P109 vào tab này. Lan còn là thành viên G12; P109 thuộc tab Đã xóa. |
| E1.1 | REJECTED | Hệ thống trả "người dùng không tồn tại"; không chuyển hướng theo tên cũ. Dữ liệu kết quả theo bước: /u/lan_old không có chủ hiện hành; Lan đã đổi sang lan_12 |
| E2.1 | REJECTED | Hệ thống thay toàn bộ nội dung hồ sơ bằng "người dùng không tồn tại"; không cung cấp danh sách theo dõi. Dữ liệu kết quả theo bước: U-LAN DEACTIVATED hoặc DELETED; không lộ bio/nội dung/danh tính |
| E3.1 | SUCCESS | Hệ thống mở hồ sơ chủ hiện hành của username đó, không chuyển sang người sở hữu cũ; áp ngữ cảnh người xem và lọc bài của chủ mới. Dữ liệu kết quả theo bước: /u/lan_old nay thuộc U-TU ACTIVE; trả hồ sơ Tú, chỉ Bài viết và Nhắn tin vì Lan có phiên; không trả hồ sơ Lan |
| E4.1 | SUCCESS | Hệ thống trả hồ sơ công khai, chỉ tab Bài viết, không nút sửa; có nút Nhắn tin dẫn tới M16. Lọc bài theo quyền hiện tại. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; người xem Minh không trong G12; nút Nhắn tin hiện |
| E5.1 | SUCCESS | Hệ thống trả hồ sơ công khai với nhãn "Tài khoản đã bị khóa"; chỉ Bài viết theo quyền của người xem, không cấp quyền dùng phiên bình thường cho chủ tài khoản BANNED. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; U-LAN BANNED, Minh ACTIVE xem |
| E6.1 | SUCCESS | Hệ thống trả hồ sơ theo quyền, dùng avatar mặc định dạng tròn, không hiển thị gì ở vị trí bio/Lớp; giữ badge đã đạt vĩnh viễn nhưng không hiện danh hiệu của các tuần cũ. Dữ liệu kết quả theo bước: U-LAN ACTIVE; username=lan_12, display_name=Lan, avatar=lan-old.png, bio="Thích Toán 📐", Lớp=11, tham gia=01/09/2026, điểm=150, badge đã đạt=B100; chưa đạt B300; đạt Ngôi sao tuần ở tuần vừa chốt; followers=2, following=2 thay bio="", avatar chưa đặt, Lớp trống; B100 vẫn có; chỉ đạt danh hiệu tuần cũ |
| E7.1 | SUCCESS | Hệ thống trả hồ sơ công khai người khác, chỉ tab Bài viết, nút Nhắn tin; đưa cả bài private G12 được phép vào đúng thứ tự tạo. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; P102 rồi P101, các bài còn lại loại; không lộ bài ẩn danh của người khác |
| E8.3 | SUCCESS | Hệ thống hiển thị bài đã xóa còn được giữ của Lan tại tab Đã xóa theo M03; không thực hiện khôi phục. Dữ liệu kết quả theo bước: P109 thuộc Lan, đã xóa lúc 07/11 08:00, chưa bị xóa hẳn; không lẫn vào Bài viết |
| E9.3 | SUCCESS | Hệ thống kiểm phiên và tài khoản đích, lọc trạng thái, trả danh sách followers mới nhất trước trong ngữ cảnh hồ sơ. Dữ liệu kết quả theo bước: Theo hướng followers: Minh, Tú; tổng 2. Theo hướng following: Minh, Tú; tổng 2. Mỗi hướng xếp theo đúng thời điểm bắt đầu quan hệ của hướng đó; không có tùy chọn ẩn danh sách.; Minh theo dõi Lan lúc 08/11 09:00; Tú theo dõi Lan lúc 07/11 10:00; Hà (BANNED) và Bình (DEACTIVATED) có quan hệ nhưng bị lọc. Lan theo dõi Minh lúc 08/11 08:00, Tú lúc 06/11 08:00, Hà/Bình bị lọc; Topic Toán và bài P101 không phải quan hệ người dùng. |
| E10.1 | SUCCESS | Hệ thống vẫn trả các thông tin hồ sơ và tab Bài viết theo đúng ngữ cảnh, danh sách bài rỗng; không chèn các bài không đủ quyền hoặc placeholder Bookmark vào tab này. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; snapshot không có bài đủ điều kiện: Bài viết=[] |
| E11.2 | SUCCESS | Hệ thống mở hồ sơ người khác chỉ đọc: trả thông tin công khai, chỉ Bài viết; không sửa/Bookmark/Đã xóa/Nhắn tin. Lọc private như người ngoài nhóm; không lộ bài ẩn danh. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; Người ngoài G12 chỉ thấy P101; thành viên G12 thấy P102 rồi P101. Không thấy P103–P109; không dùng dòng thay thế Bookmark trong tab Bài viết.; Guest chỉ thấy P101; trạng thái chuẩn ACTIVE |
| E12.2 | SUCCESS | Hệ thống trả hồ sơ chỉ đọc với nhãn Tài khoản đã bị khóa; chỉ tab Bài viết và P101 đủ quyền, không nút sửa hoặc Nhắn tin. Dữ liệu kết quả theo bước: avatar tròn; display_name Lan, username lan_12, bio Thích Toán 📐, Lớp 11, ngày tham gia 01/09/2026, tổng điểm 150, badge B100, danh hiệu tuần vừa chốt cạnh badge, followers=2/following=2. Không hiện tiến độ B300, mức cảnh báo, lịch sử username, liên kết mạng xã hội, stars nhận/cho, số lần/lịch sử danh hiệu tuần.; U-LAN BANNED; Guest ngoài G12 |
| E13.2 | REJECTED | Hệ thống trả người dùng không tồn tại, không chuyển hướng sang username mới. Dữ liệu kết quả theo bước: /u/lan_old không có tài khoản hiện hành |
| E14.2 | REJECTED | Hệ thống trả người dùng không tồn tại thay toàn bộ hồ sơ; không cung cấp danh sách riêng tư. Dữ liệu kết quả theo bước: U-LAN DEACTIVATED hoặc DELETED |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | Same URL owner/visitor/guest | 3 tabs vs1, edit/message privacy fields đúng |
| IMP-02 | BANNED target vs BANNED viewer | Targetlabel hiển thị, viewer không by pass gate |
| IMP-03 | Casefold old username reused | resolve current owner, không redirect user cũ |
| IMP-04 | private-group post + cursor pages | Filter quyền trước pagination, không anonymous/draft leak |
| IMP-05 | Rewards/count source failure | Không fake0, earnedonly/currentweekonly |
| IMP-06 | fields reverse trace | Không email/password/warning/star/history leak |
| IMP-07 | Own Bookmark/DELETED query tampering | 403 ở ownerAPI, user Profile public không cho private tab |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | Case-insensitive/current-only username | old alias404,no redirect; current case differences open target |
| R2-02 | Read privacy mapping | No password/email/warnings/history/star/progress in JSON, target hidden404 |
| R2-03 | owner→visitor navigation race | Abort/epoch/cache keys prevent owner private list leaking |
| R2-04 | Post private/anonymity pages | Authorization predicate before keyset LIMIT, no FE filtering leak |
| R2-05 | status changes mid-read | Final presentation authoritative, no stale identifiable Profile after lifecycle |
| R2-06 | optional auth/guest counts/chat | Guest header allowed, follow lists401, chat hidden self/guest |

## 11. Quyết định, dependency và đánh đổi

view header hoàn toàn read-only, service owner direct phù hợp ADR Q5; phương án work flow fa ça de thêm coordination cho nhiều read không làm chúng atomic với nhau. Chọn FE tải header/tab riêng giúp giảm contention và giữ ownership, đổi lại UI có loading/error riêng từng phần. Need TV2 FollowQuery/RewardQuery/ChatApi giữ contract dự kiến, không reimplement dữ liệu trong user. Cursor/tie20/50 là cấu hình kỹ thuật đề xuất. Không tự đổi dữ liệu điểm/gamification theo nội dung Profile.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `docs/specs/scenarios/M02/SC-M02.md` | e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203 |
| `source/backend/src/main/java/vn/ishare/user/entity/Profile.java` | 195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +2sequence, 4SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 48tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 7ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/2sequence; số message theo từng sequence là 16, 21. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
