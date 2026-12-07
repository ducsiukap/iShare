# Feed người dùng và Topic đang theo dõi — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module code `discovery`, Thành viên1. Một design.md và SVG kèm theo; chưa application code/runtime.

## 1. Phạm vi và nguồn

SC-M14-003 và SC-M14-006/AUT-M14-002: chọn Following→đọc/paging→poll banner→chèn toàn bộ bài mới→giữ vị trí đọc. Phạm vi khác biệt: Không nhóm hoặc nhóm PUBLIC; (not anonymous AND author thuộc followedUserIds) OR topic giao followedTopicIds; PRIVATE bị loại kể cả thành viên. DISTINCT Post.id trước pagination.

FR-M14 v1.1 Đã chốt; US-M14 Chờ duyệt; SC-M14 v1.5 **Đang soạn** vì GAP001–006. ARCH v0.11/ADR003 dùng ownership hiện hành. Không copy snapshot/repository/envelope cũ từ mẫu. Mọi method/DTO/cursor/batch/isolation/error contract mới là đề xuất kỹ thuật.

- [FR-M14.md](../../../../../../../docs/specs/fr/FR-M14.md)
- [US-M14.md](../../../../../../../docs/specs/us/US-M14.md)
- [SC-M14.md](../../../../../../../docs/specs/scenarios/M14/SC-M14.md)
- [FR-M06.md](../../../../../../../docs/specs/fr/FR-M06.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md)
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
- [routes.tsx](../../../../../../../source/frontend/src/features/discovery/routes.tsx)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_common/detail.md)
- [Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java)
- [PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java)

## 2. Suy dẫn boundary, control và operation

| SC/control | in/out/sub | FE event → operation/owner → kết quả |
|---|---|---|
| SC-M14-003/M1 Tab Following | sub | HomeFeedPage.selectTab→FeedService.read→FeedPage |
| SC-M14-003/M2 cards | out | FeedList/PostCard nhận safe PostCardView từ Post owner |
| Cuộn cuối list | sub/out | FeedList.loadMore→FeedReadSession.loadPage(tail)→20 bài tiếp |
| AUT002 Có bài mới | out | NewPostsBanner.poll→FeedService.hasNewer→hasNew boolean |
| SC006/M1 Banner click | sub/out | prependAll→read(after/prependCursor)→drain mọi trang rồi mergePrepend |
| Empty state | out/sub | Khám phá nội dung → /search |
| Open card / tương tác | sub | Post/Group/Interaction owner endpoint mới, check current quyền/cờ/lock; không grant từ card |

### Main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An chọn tab Following. | D-SET, follows={U,Toán}, các cờ Bật. | M2 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15 |
| M2 | SYSTEM | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. | D-SET, Q03 thỏa cả U và Toán nên chỉ có một lần. Q08 hiện Ẩn danh. Q07 ẩn danh/Văn bị loại dù theo dõi U, Q06 Private bị loại dù An là thành viên. Q11 có nhãn BANNED, Q12 hiển thị bình thường, đã hết 8 bài. Bài trả về=Q12, Q11, Q09, Q08, Q05, Q03, Q02, Q01, số lượng=8, vị trí tải tiếp=Q01. | END:SUCCESS | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19 |

SC006 có ba biến thể tab dùng chung protocol; mỗi tài liệu chỉ chạy nhánh đúng tab, nhánh khác được trace làm handoff tới hai tài liệu còn lại. Không coi một request chạy cả ba feed.

## 3. Client: composition, visible/hidden state

HomeFeedPage dùng Tabs, FeedList, PostCard, NewPostsBanner và EmptyState đúng handoff SCR-M14-01. State đầu cards=[], head/tail=null, hasMore=true, banner=false, pending flags=false, buffer=[]; epoch/generation theo phiên/route. Các tab đều hiện với Guest; Following/Group chọn vào mời đăng nhập. Không đổi tab mặc định Trending Post của Home.

```mermaid
classDiagram
    direction TB
    namespace View {
      class HomeFeedPage {
        +tabs Tabs
        +feed FeedList
        +banner NewPostsBanner
        +emptyState EmptyState
        +loginPrompt Dialog
        -activeTab FeedTab
        -routeGeneration number
        -viewerEpoch number
        +selectTab(tab) void
        +openPost(id) void
        +openEmptyTarget() void
      }
      class FeedList {
        +cards PostCardViewList
        +loadMoreSentinel Element
        -tailCursor string nullable
        -hasMore boolean
        -loadPending boolean
        +loadMore() Promise~void~
      }
      class NewPostsBanner {
        +visible boolean
        +label string
        -pollTimer number nullable
        -pollPending boolean
        -prependPending boolean
        -headCursor string nullable
        -prependBuffer PostCardViewList
        -prependCursor string nullable
        -scopeFingerprint string nullable
        -anchor ScrollAnchor nullable
        +poll() Promise~void~
        +prependAll() Promise~void~
      }
      class FeedReadSession {
        -cards PostCardViewList
        -headCursor string nullable
        -tailCursor string nullable
        -scopeFingerprint string nullable
        -error ApiError nullable
        +loadPage(input) Promise~void~
        +acceptPage(page) void
        +mergePrepend(buffer) void
        +clear() void
      }
    }
    namespace API {
      class DiscoveryApi {
        +getFeed(input) Promise~FeedPage~
        +hasNewPosts(input) Promise~NewPostsHint~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class FeedPage {
        +items PostCardViewList
        +head string nullable
        +nextCursor string nullable
        +prependCursor string nullable
        +hasMore boolean
        +scopeFingerprint string
      }
      class PostCardView {
        +id number
        +publishedAt string
        +title string
        +gradeLevel GradeLevel nullable
        +excerpt string nullable
        +author PublicAuthor
        +group GroupLabel nullable
        +topics TopicChipList
        +tags TagList
        +upvoteCount number
        +commentCount number
        +bookmarked boolean
        +allowedActions ActionList
      }
    }
    HomeFeedPage *-- FeedList
    HomeFeedPage *-- NewPostsBanner
    FeedList --> FeedReadSession
    NewPostsBanner --> FeedReadSession
    FeedReadSession --> DiscoveryApi
    DiscoveryApi --> SharedApi
    FeedReadSession --> FeedPage
    FeedPage o-- PostCardView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard hiện hành đã đọc

- [SCR-M14-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--default--desktop--dark.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M14-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--default--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M14-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--empty--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M14-01--empty-following--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--empty-following--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M14-01--empty-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--empty-group--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M14-01--empty-group-joined--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--empty-group-joined--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M14-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--error--desktop.dc.html): 12 button, 1 input/select/textarea.
- [SCR-M14-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--guest--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M14-01--guest-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--guest-group--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M14-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--loading--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M14-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--long--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M14-01--trending-topics--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M14-01--trending-topics--desktop.dc.html): 11 button, 1 input/select/textarea.

Exact label “Có bài mới” không đếm số. error “Chưa tải được bảng tin”, không featureOFF. Following empty/no-follow và Group no-membership/empty-joined đã có state riêng. Newest empty copy/initial-empty watermark là proposed GAP001/003. Dữ liệu article/author/labels render an toàn, PostCard không nhận identity bị cấm rồi ẩn CSS.

## 4. Server: interface, implementation, owner và participating entities

FeedService thuộc Discovery, repository posts chỉ ở Post owner. Entity Post/User/Group/Follow/PostTopic là read context, không nằm trong Discovery persistence. Không tạo method save/constructor entity cho GET. Foreign ports được khai báo như hợp đồng owner, chưa khẳng định implementation TV2 đã có. GroupMember.leftAt chưa có source, chỉ xuất hiện proposed theo DR-GROUP-MEMBERSHIP-LIFECYCLE của bộ Group.

```mermaid
classDiagram
    direction TB
    namespace DiscoveryController {
      class FeedController {
        +getFeed(viewer,request) ApiResponse~FeedPage~
        +newCount(viewer,request) ApiResponse~NewPostsHint~
      }
    }
    namespace DiscoveryService {
      class FeedService {
        <<interface>>
        +read(viewer,request) FeedPage
        +hasNewer(viewer,request) NewPostsHint
      }
      class FeedServiceImpl {
        +read(viewer,request) FeedPage
        +hasNewer(viewer,request) NewPostsHint
      }
      class FeedScopeResolver {
        +resolve(viewer,tab,postRows) FeedScope
      }
      class FeedEligibility {
        +filter(rows,scope,authors,groups,topics) PostRowList
      }
      class FeedCursorCodec {
        +decodeAndValidate(token,viewer,tab,mode) FeedPosition
        +encode(position) string
      }
      class FeedPageMapper {
        +page(cards,positions,scope) FeedPage
      }
    }
    namespace PostOwner {
      class PostQueryService {
        +seekFeedRows(range,limit) PostRowPage
        +cardsForFeed(rows,viewer,context) PostCardViewList
      }
      class PostQueryServiceImpl {
        +seekFeedRows(range,limit) PostRowPage
        +cardsForFeed(rows,viewer,context) PostCardViewList
      }
      class PostRepository {
        +seekFeedRows(range,limit) PostRowPage
      }
      class Post {
        +id Long
        +publishedAt Instant nullable
        +gradeLevel GradeLevel nullable
        +publishState PublishState
        +modState ModState
        +isAnonymous boolean
        +isRemovedFromGroup boolean
        +author User
        +group Group nullable
      }
    }
    namespace UserOwner {
      class UserQueryService {
        +currentFeedViewer(proof,tab) ViewerContext
        +feedAuthors(ids) AuthorEligibilityMap
      }
      class User {
        +id Long
        +displayName String nullable
        +status AccountStatus
        +role UserRole
      }
    }
    namespace GroupOwner {
      class GroupQueryService {
        +joinedGroupIds(uid) IdSet
        +findGroups(ids) GroupRefMap
      }
      class Group {
        +id Long
        +privacy GroupPrivacy
        +isDeleted boolean
        +modState GroupModState
      }
      class GroupMember {
        +id Long
        +role GroupRole
        +leftAt Instant nullable proposed
        +user User
        +group Group
      }
    }
    namespace TopicOwner {
      class ClassificationQueryService {
        +topicsForPosts(ids) PostTopicMap
      }
      class PostTopic {
        +id Long
        +post Post
        +topic Topic
      }
      class Topic {
        +id Long
        +name String
      }
    }
    namespace InteractionOwner {
      class InteractionQueryService {
        +followingScope(uid) FollowingScope
      }
      class Follow {
        +id Long
        +followedAt Instant
        +follower User
        +followedUser User nullable
        +topic Topic nullable
      }
    }
    FeedController --> FeedService
    FeedServiceImpl ..|> FeedService
    FeedServiceImpl --> FeedScopeResolver
    FeedServiceImpl --> FeedEligibility
    FeedServiceImpl --> FeedCursorCodec
    FeedServiceImpl --> FeedPageMapper
    FeedServiceImpl --> PostQueryService
    FeedServiceImpl --> UserQueryService
    FeedScopeResolver --> GroupQueryService
    FeedScopeResolver --> ClassificationQueryService
    PostQueryServiceImpl ..|> PostQueryService
    PostQueryServiceImpl --> PostRepository
    PostRepository --> Post
    Post --> User
    Post --> Group
    GroupMember --> Group
    GroupMember --> User
    PostTopic --> Post
    PostTopic --> Topic
    Follow --> User
    Follow --> Topic
    FeedScopeResolver --> InteractionQueryService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse mapping

Route FE `/?tab=following`; API prefix `/api/v1`. GET `/feed?tab=following&cursor=` (first/tail), GET `/feed/new-count?tab=following&after=`, GET `/feed?tab=following&after=` (first prepend), GET `/feed?tab=following&prependCursor=` (next prepend). cursor/after/prependCursor mutually exclusive; malformed400. Controller rejects TRENDING here, uses existing /trending routes. Code numeric HTTP, `ApiResponse<T>={code:number,message:string,data:T}`, validation `data.errors:[{field,message}]`; no204 with body. No comparison by error message.

```typescript
type FeedTab='FOLLOWING'|'GROUP'|'NEWEST'
type FeedRequest={tab:FeedTab;cursor?:string;after?:string;prependCursor?:string}
type FeedPage={items:PostCardView[];head:string|null;nextCursor:string|null;
  prependCursor:string|null;hasMore:boolean;scopeFingerprint:string;
  emptyReason:'NO_RELATION'|'NO_MATCH'|null}
type NewPostsHint={hasNew:boolean}
type ScrollAnchor={postId:number;viewportTop:number;scrollTop:number}
// PostCardView is the shared safe presentation contract of Post owner.
```

Predicate riêng: **Không nhóm hoặc nhóm PUBLIC; (not anonymous AND author thuộc followedUserIds) OR topic giao followedTopicIds; PRIVATE bị loại kể cả thành viên. DISTINCT Post.id trước pagination.**. Đây là read policy độc lập normal detail: group featureOFF vẫn card, mở detail bị owner gate nếu nonADMIN. Với lỗi503 từ read dependency, dùng “Chưa tải được bảng tin” theo UI, không dùng message featureOFF để nói feed bị tắt.

| HTTP | Ý nghĩa | DB/notice | FE |
|---|---|---|---|
| 200 | page/hint hợp lệ, kể cả empty | Không ghi | Append/merge đúng mode, empty CTA `/search` |
| 400 | tab/mode/cursor tamper/shape sai | Không ghi | Giữ model, không tự sửa token rồi bỏ hàng |
| 401 | private tab Guest hoặc proof hết hiệu lực | Không ghi | Clear private data, mời login, không tự submit sau login |
| 409 | scope fingerprint/cursor protocol không còn hợp lệ | Không ghi | Discard prepend buffer, giữ old model, restart có chủ đích; policy lỗi cursor còn GAP001/005 |
| 503 | owner query/deadline/dependency failure | Không ghi | Giữ old list/cursors, read retry có kiểm soát, poll tick sau |

| Returned field | Nguồn và constructor/projection |
|---|---|
| items[id,title,publishedAt,excerpt] | PostRepository scalar projection→PostQueryService safe card; không new Post khi SELECT |
| items.author | User owner public-author mapping; ẩn danh không kèm ID/username/avatar thật; warning không public |
| items.group | Group owner current metadata sau predicate, null khi không nhóm |
| items.topics/tags | Classification/Topic owner batch, không SQL join foreign tables |
| items.upvoteCount/commentCount | Post owner aggregate, count vẫn hiển thị khi GamificationOFF |
| items.bookmarked/allowedActions | Interaction/Group/Post current policy, chỉ UX, command phải recheck |
| head/nextCursor/prependCursor/hasMore | FeedCursorCodec +21-eligible lookahead, không raw last skipped row |
| scopeFingerprint/emptyReason | FeedScopeResolver + mapper, không serialize followed/group ID sets |

### Phân trang và consistency contract đề xuất

Feed đọc, không tạo FeedItem/FeedSnapshot/JPA entity mới hoặc ghi Post/Follow/Notification. Discovery không có FeedRepository đọc bảng module khác: Post owner chỉ query posts của mình; User, Group, Topic, Interaction trả batch projections qua service. Service mới dưới đây là **đề xuất cần triển khai**, không phải method đã có trong skeleton.

Head anchor token có kind=HEAD, được decode cho HINT hoặc first PREPEND; tailCursor có kind=TAIL, prependCursor có kind=PREPEND. Không bắt token HEAD phải có mode HINT được phát hành riêng. Token HEAD/TAIL không khóa quan hệ theo snapshot cũ: unfollow/rời nhóm trước fetch hoặc trước click phải trả tập hợp lệ hiện tại (SC003/004 E3, SC006 E4/E5), không409 chỉ vì relation đã đổi. Fingerprint dùng để giữ nhất quán các trang của **cùng một prepend đang drain**: chụp mới tại first click, chỉ kiểm mismatch từ trang prepend thứ2 trở đi. Poll và old-tail vẫn resolve scope mới trên từng request. Không dùng fingerprint của ngày tải card đầu để cản chính yêu cầu cập nhật quyền của nguồn.

Mỗi read request dùng transaction read-only REPEATABLE_READ, owner read beans join cùng transaction, không REQUIRES_NEW. Đây là lựa chọn kỹ thuật tạo một snapshot nhất quán mỗi request, không đóng GAP005 hoặc hứa snapshot xuyên nhiều HTTP. Optional principal phải xác minh sid/expiry/current state qua User owner; invalid credential trả401, không tự rơi về Guest để che lỗi. Guest NEWEST không cần phiên; FOLLOWING/GROUP401. Không ghi view count, history hoặc đánh dấu thông báo đã đọc khi tải feed.

Post owner seek theo `(published_at DESC,id DESC)`, id là tie-break kỹ thuật cần review GAP002, không đổi publishedAt khi sửa metadata. Cursor opaque có version, mode, tab, viewer binding, key và upper bound khi cần; authenticate bằng HMAC hoặc authenticated encryption, validate mọi field và không coi cursor là quyền. Giữ chính xác Instant và Long ở server; không dùng timestamp đã làm tròn milliseconds từ DOM để tạo cursor. Mỗi response chứa tối đa20 cards; hasMore xác định bằng **21 eligible rows**, không từ raw page length. nextCursor lấy bài hợp lệ cuối đã trả, không lấy lookahead21 hoặc raw cuối bỏ qua. Row bị ẩn/xóa vẫn dùng scalar key để tiếp tục, không bắt buộc lookup anchor entity còn sống.

PostRepository.seekFeedRows chỉ lọc cột own Post và key range. Thuật toán scan raw chunks100, batch Group/User/Topic/classification/Interaction dữ liệu cần thiết, filter current visibility/scope, lặp đến21 eligible hoặc thật sự EOF. Không cắt100 raw rồi trả empty/end-of-feed. Đạt deadline hạ tầng thì503, không trả thành công một phần hoặc advance cursor. Scanner không giữ toàn bộ raw dataset trong memory; tối đa một chunk và21 eligible, trừ buffer frontend của prepend. Batch size/deadline là technical choice cần đo trên PostgreSQL. Sparse feed có thể tốn nhiều scan; tối ưu bằng owner-provided candidate iterators/ranges, không giải bằng SQL xuyên module hoặc materialized Feed entity không có nguồn.

Eligible chung: PUBLISHED, modState NORMAL theo M14, chưa xóa/permanent/isRemovedFromGroup, author không DEACTIVATED/DELETED, Group không deleted/HIDDEN và privacy đúng tab. BANNED/HEAVY vẫn có bài, **không ×0.5 ở feed**; ban label chỉ tại danh tính được phép hiện, warning level không trả trong public DTO. FLAGGED tương tác với generic Post visibility phải đối chiếu RULE006/M03, không tự nới feed sang mọi state. Post lock không làm bài biến mất, chỉ owner command gate. GroupOFF/GamificationOFF không gate feed, vẫn card/upvote; khi mở bài hoặc tương tác là request mới theo owner. Private, anonymity và staff-context chưa rõ giữ GAP004, không dùng case reviewer làm normal-feed grant.

### Polling và chèn tất cả bài mới

`GET /feed/new-count` trả `{hasNew:boolean}`, **không số đếm trên banner**. Dùng cùng scanner/filter/scope với list, seek `key>head`, dừng ở1 eligible. FE poll mỗi30s, một request in-flight, request timeout5s là lựa chọn UX kỹ thuật. Ở tab đang hoạt động, healthy service/network đáp ứng hạn≤60s; nếu mất mạng/server lỗi/browser throttling không thể bảo đảm deadline tuyệt đối. Hiển thị trạng thái kiểm tra lỗi nhẹ, giữ model và thử lại tick kế; không giả hasNew=false hay khẳng định SLA đạt trong outage. Không dùng SSE realtime thay AUT002.

Bấm banner đóng băng `base=head` và upper=max eligible key tại request đầu, đọc range `(base,upper]` theo DESC. Proposal API giữ route ARCH: GET `/feed?tab=&after={base}` →20 cards + prependCursor/upper/hasMore; các trang tiếp dùng prependCursor đã bound mode, không old-tail cursor. Client drain **mọi trang** vào prependBuffer, dedup ID, một click single-flight. Không trần200 và không ép reload toàn tab. Bài tới sau upper chờ poll/click tiếp. Không reset old-tail cursor, không tự chèn vì poll. Tập mới empty, initial-empty head=null, bài bằng timestamp, restore/quan hệ đổi với bài cũ là GAP003: đề xuất initial-empty watermark lúc first-read và key tuple, nhưng phải review trước nhánh này, không tự gọi đó là yêu cầu đã chốt.

Chỉ apply buffer sau khi drain thành công, cùng tab/routeGeneration/viewerEpoch và scope fingerprint. Membership/follow/privacy thay đổi giữa các trang: trả409 scope conflict và discard buffer/restart từ base, mọi trang vẫn kiểm quyền hiện tại; giao nhau nội dung biến đổi không được snapshot xuyên HTTP giải quyết hoàn toàn, giữ GAP005. Chưa thể chứng minh đủ contract nguồn cho snapshot liên trang khi restore/backdate xảy ra; không coi fixed-upper đã giải mọi trường hợp. Request lỗi giữ nguyên old cards/head/tail, giữ banner để thử lại;401/403 clear dữ liệu private. Không tự retry click vô hạn.

Scroll: capture bài đang đọc (postId,top viewport offset) trước merge, disable browser overflow-anchor trong controlled prepend để tránh bù hai lần. useLayoutEffect sau DOM merge tìm lại anchor và scrollBy(newTop−oldTop); ResizeObserver bù ảnh/font late nếu người dùng chưa tự scroll. Anchor mất thì dùng anchor kế tiếp còn sống và offset dự phòng, ghi đây là UX proposal. Không dùng index làm React key hoặc chỉ tăng scrollHeight trước khi ảnh load. O35 cũ vẫn tại offset cũ dù từ index35 thành65 sau30 bài mới.


### Mapping transport và card dùng chung

DiscoveryApi serialize FeedTab enum FOLLOWING/GROUP/NEWEST thành following/group/newest trên URL; controller parse allowlist lowercase về enum nội bộ, không chấp nhận arbitrary tab. PostCardView.gradeLevel lấy Post.gradeLevel và render GradeLabel, nullable theo source; các props card dùng chung (preview/media, viewer upvoted/bookmarked, author/group/taxonomy) do Post owner mapper trả theo chính sách presentation, không bổ sung JPA graph ở Discovery. FeedPage.emptyReason là output DTO, không cột persistence. FE HomeFeedPage hiện là PlaceholderPage, các component/state/method trong UML là phần cần triển khai.

## 6. Thứ tự thực thi và đánh đổi

1. Chọn tab/reset session phía FE, xác minh viewer tại BE và decode cursor bound tab/viewer/mode. Không đọc body trước quyền của private tab.
2. Scope resolver đọc relation hiện hành qua owner. Scanner đọc Post chunks, ghép batch context, filter theo predicate của tab; lặp đến21 eligible/EOF. Mapper trả20, lookahead giữ riêng, cursor của row cuối đã trả.
3. Mỗi fetch đều có snapshot riêng: unfollow/rời nhóm/public→private từ lần tải kế áp current scope. Old downloaded Public card có thể còn trên trình duyệt, không cho click/mutation vượt owner gate.
4. Poll30s trên tab temporal đang active, hint chỉ bật banner. User click capture base/upper/anchor, drain mọi prepend page rồi merge một lần, không reset tail. Tập source30 mới phải thêm đủ30, O35 giữ offset. Lỗi giữ nguyên old list/cursor; private authority mất thì clear.
5. Không ghi DB business state, notification, email, audit AI hoặc dùng provider. Cần kiểm SQL PostgreSQL/owner batch thật khi code; tài liệu không chứng minh runtime performance.
6. Keyset không bị new top posts làm trôi như offset, đổi lại không có nhảy trang tùy ý và phải review tie đồng timestamp. Batch owner calls giữ ownership và tránh N+1, nhưng scan sparse scope tốn hơn cross-table join; không dùng vi phạm ADR để đổi lấy query dễ hơn.
7. Drain nhiều request tránh response vô hạn và giữ20 mỗi lần, nhưng snapshot current authority xuyên nhiều request chưa có nguồn đầy đủ. Trả tất cả một HTTP đơn giản hơn nhưng memory/timeout khó kiểm và mâu thuẫn paging; không đặt trần200 thay yêu cầu. Các giao nhau còn GAP003/005 được giữ để review.

## 7. Sequence client và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người đọc
    participant P as HomeFeedPage
    participant L as FeedReadSession
    participant B as NewPostsBanner
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server
    U->>P: selectTab(Following)
    P->>L: clear()
    P->>L: loadPage(firstRequest)
    L->>A: getFeed(firstRequest)
    A->>H: apiFetch(feed path,read options)
    H->>S: GET /api/v1/feed?tab=following
    S-->>H:200 FeedPage or typed rejection
    break HTTP not200
    H-->>A: typed ApiError
    A-->>L: failed read
    end
    H-->>A: validated numeric envelope
    A-->>L: FeedPage
    L->>L: acceptPage(page)
    alt Scroll and hasMore
    U->>L: loadPage(tailRequest)
    L->>A: getFeed(tailRequest)
    A-->>L: FeedPage or typed error
    L->>L: acceptPage(page)
    else Empty list
    P->>P: openEmptyTarget()
    end
    loop Every30s while active temporal tab
    B->>A: hasNewPosts(headRequest)
    A->>H: apiFetch(new-count path,read options)
    H->>S: GET /api/v1/feed/new-count?tab=following&after=head
    S-->>H:200 NewPostsHint or error
    H-->>A: NewPostsHint
    A-->>B: hasNew
    end
    U->>B: prependAll()
    loop Drain bounded prepend pages until complete
    B->>A: getFeed(prependRequest)
    A->>H: apiFetch(prepend path,read options)
    H->>S: GET /api/v1/feed?tab=following&after=base
    S-->>H:200 FeedPage or typed rejection
    break HTTP not200
    H-->>A: typed ApiError
    A-->>L: failed read
    end
    H-->>A: bounded prepend page
    A-->>B: FeedPage
    break Page failed or scope changed
    B->>B: discard uncommitted buffer
    end
    end
    B->>L: mergePrepend(buffer)
    P->>P: restore anchor in layout effect
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người đọc chọn tab Following. Trang chủ không có tab query mặc định Trending Post, không tự ép tab này làm mặc định.

2. Khởi tạo cards=[], head/tail=null, pending=false; tăng routeGeneration và capture viewerEpoch, abort request cũ.

3. Chỉ load tab hiện tại. Following/Group nếu Guest hiển thị prompt đăng nhập và không lấy dữ liệu private.

4. Input tab và cursor null, không nhận viewerId từ URL để xem feed người khác.

5. Shared auth/envelope xử lý numeric code, AbortSignal và timeout; không log tokens.

6. HTTP request read riêng, BE recheck session và scope.

7. 200≤20 cards;401 login,400 invalid cursor,409 scope/cursor expired,503 read failure. Feed không có feature-off error riêng.

8. Shared API giữ HTTP numeric, không map lỗi thành FeedPage rỗng.

9. Không acceptPage hoặc advance head/tail;401 clear private model,503 giữ list/cursor và hiện lỗi read.

10. Không điều khiển bằng message hoặc chuyển network failure thành empty page.

11. Chỉ accept cùng tab/generation/epoch, commit model head/tail từ server.

12. Append unique IDs theo thứ tự, giữ head hiện có khi tải đuôi; hasMore=false mới dừng sentinel.

13. Single-flight, gửi tailCursor cũ nguyên vẹn, không reset vì có bài mới ở trên.

14. Trang tiếp vẫn≤20 và current scope; lỗi giữ tail cũ, không tự advance.

15. HTTP qua SharedApi và cùng một Server như request đầu, rút gọn lặp transport ở nhánh này.

16. 20/20/5 ở fixture45; new top posts không chen vào old-tail range.

17. Following dẫn /search idle, Group dẫn /groups directory, Newest dùng empty copy đề xuất GAP001, không bịa CTA bắt buộc.

18. AUT002 không chạy Trending; không poll chồng, không dùng count label.

19. Request riêng dùng cùng auth epoch/head hiện tại.

20. Server cùng predicate với page, scope hiện tại, không nhận client boolean quyền.

21. hasNew=true chỉ bật banner; lỗi không reset danh sách và không giả không có bài.

22. Numeric envelope, response lỗi xử lý theo contract.

23. Chỉ apply generation hiện tại, hiện Có bài mới và chưa chèn.

24. Actor bấm banner, capture base/head và ScrollAnchor, set prependPending, khóa click đồng thời.

25. First after=base, tiếp prependCursor cùng upper; không trần200 hoặc xóa old cards.

26. Không đổi tab/tail, hủy khi logout/route đổi.

27. Trang tiếp dùng prependCursor, mode khác tail. Current authorization từng request.

28. 20cards/page, upper frozen; lỗi bất kỳ chưa được apply buffer. Scope drift409 discard và review GAP005.

29. Shared API giữ HTTP numeric, không map lỗi thành FeedPage rỗng.

30. Không acceptPage hoặc advance head/tail;401 clear private model,503 giữ list/cursor và hiện lỗi read.

31. Không coi một trang20 là toàn bộ30 bài mới.

32. Buffer dedup IDs, kiểm scopeFingerprint/generation/epoch, không render sớm.

33. Không merge một phần, giữ old list/head/tail; quyền phiên mất thì clear private state. Chỉ retry do actor, không vô hạn.

34. Chỉ sau drain thành công, update head, giữ tail và phần bài cũ, no lost model on failure.

35. Bù theo postId/viewport offset, ResizeObserver cho ảnh/font, không double-compensate browser anchoring.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: list và banner

```mermaid
sequenceDiagram
    autonumber
    participant C as FeedController
    participant S as FeedServiceImpl
    participant U as UserQueryService
    participant K as FeedCursorCodec
    participant R as FeedScopeResolver
    participant I as InteractionQueryService
    participant G as GroupQueryService
    participant T as ClassificationQueryService
    participant P as PostQueryServiceImpl
    participant DB as PostRepository
    participant E as FeedEligibility
    participant M as FeedPageMapper
    C->>S: read(viewer,request)
    S->>U: currentFeedViewer(proof,tab)
    U-->>S: ViewerContext or401
    break Invalid session or private tab Guest
    S-->>C:401 numeric envelope
    end
    S->>K: decodeAndValidate(token,viewer,tab,mode)
    K-->>S: FeedPosition
    break Invalid or mismatched cursor
    S-->>C:400 or409 numeric envelope
    end
    S->>R: resolve(viewer,tab,emptyRows)
    R->>I: followingScope(viewerId)
    I-->>R: FollowingScope
    R-->>S: FeedScope
    loop Raw batches until21 eligible or EOF
    S->>P: seekFeedRows(range,100)
    P->>DB: seekFeedRows(range,100)
    DB-->>P: PostRowPage
    break Query failure or deadline
    P-->>S: read dependency failure
    S-->>C:503 numeric envelope
    end
    P-->>S: PostRowPage
    S->>U: feedAuthors(authorIds)
    S->>R: resolve(viewer,tab,postRows)
    R->>G: findGroups(groupIds)
    G-->>R: GroupRefMap
    R->>T: topicsForPosts(postIds)
    T-->>R: PostTopicMap
    R-->>S: scoped batch context
    S->>E: filter(rows,scope,authors,groups,topics)
    E-->>S: eligible rows in original order
    end
    S->>P: cardsForFeed(selectedRows,viewer,context)
    P-->>S: PostCardViewList
    S->>K: encode(position)
    K-->>S: opaque cursors
    S->>M: page(cards,positions,scope)
    M-->>S: FeedPage
    S-->>C:200 after read transaction
```

[![Sequence — server-read-sequence](diagrams/server-read-sequence.svg)](diagrams/server-read-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller validate tab/mode/shape, service proxy mở shared read-only snapshot. Không lấy foreign repository ở discovery.

2. Guest chỉ NEWEST, private tab cần current verified viewer; invalid proof không downgrade thành Guest.

3. Current session/account đọc qua owner, không tin role trong query.

4. Kết thúc trước owner query Post/Group/Follow, không DB business write/notice; UI nhận401 và clear private data.

5. Validate signature/version/tab/viewer/key precision/range, first page không token; lỗi400/409 không có dữ liệu.

6. Scalar anchor kể cả Post anchor đã xóa; tail và prepend mode không hoán đổi.

7. Không scan dữ liệu rồi mới từ chối token, không tự reset cursor làm mất vị trí người đọc.

8. Lấy scope gốc trước scan. Snapshot chỉ per request, không cache membership/follow từ trang trước.

9. Owner Interaction query own follows lấy distinct followedUserIds/topicIds cho chính viewer, không nhầm Follow owner là Notification.

10. Không lộ IDs này ra API public; empty scope→empty Following có CTA /search.

11. Fingerprint là hash scope kỹ thuật, không quyền từ client; Newest là scope không nhóm.

12. Post owner nhận key/range và own-column filters; không Discovery SQL posts join users/groups/topics/follows.

13. Own Post columns: PUBLISHED/NORMAL/notremoved, key DESC và group=null khi Newest, projected fields scalar.

14. ORM/projection hydrate implicit, không new Post/FeedItem khi đọc. Raw cursor nội bộ không public success cursor.

15. Không giả EOF khi query lỗi, snapshot đóng mà không business writes.

16. Không page một phần/advance cursor, FE giữ model và lỗi read có thể thử lại.

17. Advance scanner nội bộ bằng raw last key để không vòng lặp khi toàn bộ row bị filter.

18. Batch eligibility/presentation, BANNED giữ, HEAVY không downrank, DEACTIVATED/DELETED bị loại normal feed.

19. Batch context những groups/topics thực xuất hiện, không query per card.

20. Current privacy/deleted/HIDDEN/roles, không áp feature gate cho feed entry.

21. LOCKED giữ read đúng privacy, không suy ra tương tác được phép.

22. Classification owner query post_topics của mình, không Discovery join bảng này.

23. Following topic match OR không làm trùng Post, Group dùng labels ở card projection.

24. Context không tự cho system staff vượt Private hoặc giải GAP004.

25. Predicate của tab Following và normal feed visibility. Không dùng query search HEAVY penalty.

26. Accumulate≤21, giữ lookahead riêng. EOF thật mới kết thúc dưới20; deadline503 không giả empty.

27. Chọn20 IDs, Post owner dựng safe card, đọc counts/labels qua owner ports, không serialize entity hoặc identity bị cấm.

28. Title/excerpt/publishedAt từ Post, public author qua User; topics/tags qua Topic; upvote/comment own Post, bookmark qua Interaction. Không GET detail từngcard.

29. nextCursor theo last returned, head theo newest row; upper/prependCursor đúng mode. Ký token không lưu truy vấn hoặc Feed DB.

30. hasMore theo eligible lookahead, không cursor của row lookahead.

31. Constructor FeedPage với items/head/nextCursor/prependCursor/hasMore/fingerprint. Empty reason phân biệt không relation/no matching content.

32. Allowlist fields, no raw warning/account/private graph.

33. Read kết thúc, không write/notice/SSE/AI. Error snapshot không trả page nửa vời.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as FeedController
    participant S as FeedServiceImpl
    participant K as FeedCursorCodec
    participant U as UserQueryService
    participant R as FeedScopeResolver
    participant P as PostQueryServiceImpl
    participant E as FeedEligibility
    participant M as FeedPageMapper
    C->>S: hasNewer(viewer,request)
    S->>U: currentFeedViewer(proof,tab)
    S->>K: decodeAndValidate(after,viewer,tab,HINT)
    S->>R: resolve(viewer,tab,rows)
    loop Until one eligible above head or EOF
    S->>P: seekFeedRows(aboveHeadRange,100)
    S->>E: filter(rows,scope,authors,groups,topics)
    end
    S-->>C:200 hasNew boolean
    C->>S: read(viewer,afterRequest)
    S->>R: resolve(viewer,tab,rows)
    S->>P: seekFeedRows(aboveBaseRange,100)
    S->>E: filter(rows,scope,authors,groups,topics)
    S->>K: encode(prependPosition)
    S->>M: page(cards,positions,scope)
    M-->>S: FeedPage
    S-->>C:200 prepend page or typed error
```

[![Sequence — server-banner-sequence](diagrams/server-banner-sequence.svg)](diagrams/server-banner-sequence.svg)

<!-- sequence-steps:authored:start -->

1. AUT002 read polling, không client realtime subscription. Chu kỳ FE30s và hạn source60s.

2. Recheck private-tab session;401 dừng trước dữ liệu. Các read sau cũng thực hiện gate này.

3. Head anchor do server cấp, không timestamp tùy ý hoặc anchor của viewer khác.

4. Cùng current scope/predicate với list, không dùng raw newPostCount toàn site.

5. Query keys>head, own Post projection; batch context từ scope resolver như read sequence.

6. Ngoài scope không bật banner; Private không lọt Following/Newest, không nhóm không lọt Group.

7. Không body mới hoặc counts, không thay feed và không mark notification.

8. Click mới, không tin kết quả poll cũ là quyền đọc. Tập hiện hành có thể loại bớt N01/N02.

9. Recheck relations/privacy và fingerprint tại snapshot của request click.

10. First request xác định upper=max eligible key, tiếp tục range(base,upper] và batch như read sequence.

11. At most21 eligible để trả20; N tới sau upper không chen vào batch này.

12. Token bound base/upper/lastKey/mode/viewer/tab/fingerprint. Changed scope409, không tự đổi base.

13. FeedPage≤20, hasMore/prependCursor để client drain toàn bộ; không trần200.

14. Đường30 mới cần2trang20+10, 205 cần11trang; frontend chỉ merge khi complete.

15. Mọi lần tiếp dùng read sequence/current auth, giao nhau chưa chốt giữ GAP003/005. Không tác động old-tail cursor hoặc DB.

<!-- sequence-steps:authored:end -->

## 9. Trace mọi exception và terminal nguồn

### SC-M14-003

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Người xem đọc hết bộ 45 bài của Following qua các lần cuộn | E1.1 | FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E2 | system | M1 | Có ba bài mới được đăng sau trang đầu, actor tiếp tục đọc phần cũ | E2.1 | FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E3 | system | M1 | An đã bỏ theo dõi U trước lần tải kế tiếp, vẫn theo dõi Topic Toán | E3.1 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E4 | system | M2 | Cờ Group và Gamification Tắt, quan hệ D-SET còn hiệu lực | E4.1 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19 |
| E5 | system | M2 | An chưa theo dõi người dùng hoặc Topic nào | E5.1 | FR-M14-04.05, BR-M14-20 |
| E6 | user-choice | M2 | An chưa theo dõi người dùng hoặc Topic nào, An chọn tiếp lối tìm kiếm | E6.1 | FR-M14-04.05, BR-M14-20, FR-M06-02.31 |
| E7 | system | M2 | An đã theo dõi U/Toán nhưng snapshot này chưa có bài phù hợp | E7.1 | FR-M14-04.11, BR-M14-20 |
| E8 | user-choice | M2 | An đã theo dõi U/Toán nhưng snapshot này chưa có bài phù hợp, An chọn tiếp lối tìm kiếm | E8.1 | FR-M14-04.11, BR-M14-20, FR-M06-02.31 |
| E9 | user-choice | M1 | Group Tắt, An chọn mở bài nhóm được liệt kê | E9.1 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.07, FR-M14-02.08, FR-M14-03.11, FR-M14-05.08, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.08, FR-M11-17.03, FR-M11-17.07, FR-M11-17.08, FR-M12-08.06, FR-M12-08.10, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19, FR-M03-07.04, FR-M11-03.04, FR-M11-03.05, FR-M11-03.06 |
| E10 | system | M1 | ACT-001 — Guest chọn Following. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E10.1 | FR-M14-01.01, FR-M14-01.02, FR-M14-01.03, FR-M14-01.04, FR-M14-01.05, FR-M14-01.06, FR-M14-01.07, FR-M14-01.08, FR-M14-01.09, FR-M14-02.01, FR-M14-02.02, BR-M14-01, BR-M14-02, BR-M14-03, BR-M14-22, BR-M10-19, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-08, BR-M14-09, BR-M14-20, FR-M07-01.01, BR-M07-15 |
| E11 | system | M1 | ACT-008 — Minh xem Following theo các quan hệ của chính mình. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E11.1 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19 |
| E12 | system | M1 | ACT-007 — Hòa xem Following theo các quan hệ của chính mình. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E12.1 | FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, BR-M14-16, BR-M14-19 |
| E13 | system | M1 | ACT-007 — Hòa ADMIN chọn mở bài nhóm khi Group Tắt. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E13.1 | FR-M14-01.07, FR-M14-02.08, FR-M14-03.11, FR-M14-04.12, FR-M14-05.08, BR-M14-22, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.08, FR-M11-17.03, FR-M11-17.07, FR-M11-17.08, FR-M12-08.06, FR-M12-08.10, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-09, BR-M14-20, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M03-07.04, FR-M11-03.04, FR-M11-03.05, FR-M11-03.06 |

| E | HTTP/result | State, UI và owner effect |
|---|---|---|
| E1 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E2 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E3 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E4 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E5 | 200 empty | Không relation hoặc có relation nhưng không bài: CTA đúng tab. |
| E6 | 200 → route handoff | Following→/search idle không tự search q rỗng; Group→/groups theo directory policy. |
| E7 | 200 empty | Không relation hoặc có relation nhưng không bài: CTA đúng tab. |
| E8 | 200 → route handoff | Following→/search idle không tự search q rỗng; Group→/groups theo directory policy. |
| E9 | 200 list →503 khi mở nhóm | Danh sách vẫn có khi GroupOFF; GET detail do Post/Group owner trả bận, không đổi feed. |
| E10 | 401 | Guest được thấy tab nhưng không cấp private feed; prompt login, no write. |
| E11 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E12 | 200 | Current scope/visibility,20/20/5 paging hoặc relation thay đổi theo fixture; không write/notice. |
| E13 | 200 list +200 detail nếu current grant | ADMIN chỉ miễn GroupOFF, không miễn quyền Private; mở qua owner, không local body reuse làm permission. |

### Terminal SC-M14-003 (nguyên văn để đối chiếu)

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: D-SET, Q03 thỏa cả U và Toán nên chỉ có một lần. Q08 hiện Ẩn danh. Q07 ẩn danh/Văn bị loại dù theo dõi U, Q06 Private bị loại dù An là thành viên. Q11 có nhãn BANNED, Q12 hiển thị bình thường, đã hết 8 bài. Bài trả về=Q12, Q11, Q09, Q08, Q05, Q03, Q02, Q01, số lượng=8, vị trí tải tiếp=Q01. |
| E1.6 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: D-TIME45-F, 45 bài của U, Topic Văn trừ R21 có Toán, An theo dõi U và Toán, đã hết 45 bài và dừng tải thêm. Bài trả về=R41, R42, R43, R44, R45, số lượng=5, vị trí tải tiếp=R45. |
| E2.2 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: D-TIME45-F, 45 bài của U, Topic Văn trừ R21 có Toán, An theo dõi U và Toán, tải sau R20. AUT002 có thể báo ba bài mới theo hạn 60 giây, danh sách được trả ở lượt cuộn này tiếp tục R21–R40. Bài trả về=R21, R22, R23, R24, R25, R26, R27, R28, R29, R30, R31, R32, R33, R34, R35, R36, R37, R38, R39, R40, số lượng=20, vị trí tải tiếp=R40. |
| E3.2 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: Quan hệ hiện tại chỉ còn Toán, R21 vẫn thỏa nên được trả một lần. R22–R45 chỉ nhờ U đã bỏ nên bị loại, phần chưa tải đã hết. Bài trả về=R21, số lượng=1, vị trí tải tiếp=R21. |
| E4.1 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: Q05/Q08/Q09 Public vẫn là lối vào, số upvote/nhãn BANNED tiếp tục hiển thị, mở bài nhóm theo M11. Group/Gamification=Tắt. Bài trả về=Q12, Q11, Q09, Q08, Q05, Q03, Q02, Q01, số lượng=8, vị trí tải tiếp=Q01. |
| E5.1 | SUCCESS | Hệ thống kiểm phiên và quan hệ của An, xác định Following rỗng và hiển thị nút dẫn sang trang tìm kiếm. Dữ liệu kết quả theo bước: An chưa theo dõi người dùng hoặc Topic nào, Following=[] cùng lối sang M06. |
| E6.3 | HANDED_OFF | Hệ thống mở trang tìm kiếm M06 để tiếp nhận mục tiêu tìm kiếm của An. Dữ liệu minh họa chưa có truy vấn hoặc bộ lọc gửi đi. Dữ liệu kết quả theo bước: M06 nhận ngữ cảnh trang tìm kiếm, query trống/filter trống nên chưa chạy tìm theo FR-M06-02.31. |
| E7.1 | SUCCESS | Hệ thống kiểm phiên và quan hệ của An, xác định Following rỗng và hiển thị nút dẫn sang trang tìm kiếm. Dữ liệu kết quả theo bước: An đã theo dõi U/Toán nhưng snapshot này chưa có bài phù hợp, Following=[] cùng lối sang M06. |
| E8.3 | HANDED_OFF | Hệ thống mở trang tìm kiếm M06 để tiếp nhận mục tiêu tìm kiếm của An. Dữ liệu minh họa chưa có truy vấn hoặc bộ lọc gửi đi. Dữ liệu kết quả theo bước: M06 nhận ngữ cảnh trang tìm kiếm, query trống/filter trống nên chưa chạy tìm theo FR-M06-02.31. |
| E9.4 | REJECTED | Hệ thống chuyển yêu cầu mở tới cổng M11, từ chối và hiển thị “Hệ thống đang bận, vui lòng thử lại sau”. Dữ liệu kết quả theo bước: Q05, yêu cầu mở bị từ chối do Group=Tắt. |
| E10.2 | REJECTED | Hệ thống kiểm phiên và yêu cầu đăng nhập để xem Following. Dữ liệu kết quả theo bước: Guest chưa nhận bài của Following. |
| E11.2 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: D-STAFF, S01 ngoài nhóm của U/Toán, S02 Public GJ của V/Toán, Minh theo dõi U/Toán, hai bài đủ điều kiện. Bài trả về=S02, S01, số lượng=2, vị trí tải tiếp=S01. |
| E12.2 | SUCCESS | Hệ thống mở UC004 và chèn UC003. Kiểm phiên và quan hệ theo dõi của chính người xem. Giữ bài ngoài nhóm/nhóm Public có tác giả được theo dõi hoặc Topic được theo dõi. Bài ẩn danh chỉ thỏa qua Topic, mọi bài Private bị loại. Mỗi bài chỉ được trả một lần, xếp thời điểm đăng sau trước. Kiểm trạng thái hiện hành của bài/tác giả/nhóm theo nguồn. Trả danh sách và vị trí tải tiếp. Tại tên được phép hiện, BANNED có nhãn “Tài khoản đã bị khóa”, mức cảnh cáo được bảo vệ. Dữ liệu kết quả theo bước: D-STAFF, S01 ngoài nhóm của U/Toán, S02 Public GJ của V/Toán, Hòa theo dõi U/Toán, hai bài đủ điều kiện. Bài trả về=S02, S01, số lượng=2, vị trí tải tiếp=S01. |
| E13.4 | SUCCESS | Hệ thống áp ngoại lệ ADMIN của M10/M11, kiểm quyền bài và trả bài S01 được phép mở. Hiển thị tiêu đề “Bài S01”, nội dung “Nội dung minh họa S01”, tác giả U, Lớp/Khối 11 và ngữ cảnh nhóm GJ, dữ liệu bài này có tập tệp/poll rỗng. Dữ liệu kết quả theo bước: S01 Đã đăng/Bình thường, tác giả ACTIVE, Hòa nhận nội dung theo quyền hiện hành. |

### SC-M14-006

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | An nhận bài mới trong Following | E1.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E2 | user-choice | M1 | An nhận bài mới trong Group | E2.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-05.05, FR-M14-05.06, FR-M14-05.07, FR-M14-05.08, BR-M14-02, BR-M14-07, BR-M14-21, BR-M14-22, FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, BR-M11-14, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E3 | system | M2 | N01 bị xóa mềm và N02 bị Mod ẩn trước lúc An bấm, 28 bài còn lại hợp lệ | E3.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, FR-M14-06.04, BR-M14-02, BR-M14-06 |
| E4 | system | M1 | An bỏ theo dõi U trước click nhưng vẫn theo dõi Toán, 29 bài mới còn thỏa Topic | E4.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E5 | system | M1 | An rời GJ trước click, còn là thành viên GK, 15 bài mới còn hợp lệ | E5.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-05.05, FR-M14-05.06, FR-M14-05.07, FR-M14-05.08, BR-M14-02, BR-M14-07, BR-M14-21, BR-M14-22, FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, BR-M11-14, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E6 | user-choice | M1 | Chỉ có ba bài mới hợp lệ, actor chọn nhận | E6.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, FR-M14-06.04, BR-M14-02, BR-M14-06 |
| E7 | system | M1 | Cờ Group Tắt, An nhận bài mới tại Group theo quyền thành viên | E7.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-05.05, FR-M14-05.06, FR-M14-05.07, FR-M14-05.08, BR-M14-02, BR-M14-07, BR-M14-21, BR-M14-22, FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, BR-M11-14, FR-M14-01.07, FR-M14-02.08, FR-M14-03.11, FR-M14-04.12, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.08, FR-M11-17.03, FR-M11-17.07, FR-M11-17.08, FR-M12-08.06, FR-M12-08.10, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27 |
| E8 | system | M1 | ACT-001 — Guest nhận banner Newest. Actor khởi tạo ACT-001, kết thúc END:SUCCESS. | E8.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, FR-M14-06.04, BR-M14-02, BR-M14-06 |
| E9 | system | M1 | ACT-008 — Minh nhận banner Newest. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E9.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, FR-M14-06.04, BR-M14-02, BR-M14-06 |
| E10 | system | M1 | ACT-007 — Hòa nhận banner Newest. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E10.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, FR-M14-06.04, BR-M14-02, BR-M14-06 |
| E11 | system | M1 | ACT-001 — Guest yêu cầu banner cũ của Following. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E11.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-04.04, BR-M14-02 |
| E12 | system | M1 | ACT-008 — Minh nhận banner Following. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E12.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15 |
| E13 | system | M1 | ACT-007 — Hòa nhận banner Following. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E13.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.04, FR-M14-04.05, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.11, FR-M14-04.12, FR-M14-04.13, BR-M14-02, BR-M14-08, BR-M14-20, BR-M14-22, FR-M07-01.01, BR-M07-15 |
| E14 | system | M1 | ACT-001 — Guest yêu cầu banner cũ của Group. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | E14.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-05.05, BR-M14-02 |
| E15 | system | M1 | ACT-008 — Minh nhận banner Group. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | E15.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-05.05, FR-M14-05.06, FR-M14-05.07, FR-M14-05.08, BR-M14-02, BR-M14-07, BR-M14-21, BR-M14-22, FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, BR-M11-14 |
| E16 | system | M1 | ACT-007 — Hòa nhận banner Group. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | E16.1 | FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-09, BR-M14-17, BR-M14-18, FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, BR-M14-04, BR-M14-15, FR-M01-13.01, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M12-27, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-05.05, FR-M14-05.06, FR-M14-05.07, FR-M14-05.08, BR-M14-02, BR-M14-07, BR-M14-21, BR-M14-22, FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, BR-M11-14 |

| E | HTTP/result | State, UI và owner effect |
|---|---|---|
| E1 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E2 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E3 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E4 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E5 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E6 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E7 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E8 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E9 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E10 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E11 | 401 | Guest không nhận bài Following/Group dù banner cũ còn; clear private buffer. |
| E12 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E13 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E14 | 401 | Guest không nhận bài Following/Group dù banner cũ còn; clear private buffer. |
| E15 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |
| E16 | 200 pages → merge complete | Đúng tab và current scope:30→20+10, loại bớt trước click theo terminal; giữ O35 và old-tail, no write. |

### Terminal SC-M14-006 (nguyên văn để đối chiếu)

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30 tất cả 30 bài mới thuộc Newest, 45 bài cũ vẫn trong phần đã tải. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E1.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài nhóm/nhóm Public thỏa người hoặc Topic đang theo dõi, ẩn danh chỉ qua Topic, Private bị loại. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-F, An theo dõi U và Toán, N01–N30 của U/Toán ngoài nhóm hoặc Public, cùng bài thỏa hai điều kiện chỉ tính một lần. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E2.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài của nhóm Public/Private người xem hiện là thành viên. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-G, N01/N03/…/N29 ở Public GJ, N02/N04/…/N30 ở Private GK, An là thành viên cả hai. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E3.1 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Thay đổi tại 10:11:50 trước click. UC003 loại N01/N02, thêm N30–N03 đúng 28 bài còn hợp lệ. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, tổng thêm=28, số cũ=45. O35 ở vị trí danh sách 63 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=73. |
| E4.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài nhóm/nhóm Public thỏa người hoặc Topic đang theo dõi, ẩn danh chỉ qua Topic, Private bị loại. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Quan hệ hiện tại giữ N02–N30 qua Toán, N01 chỉ nhờ U bị loại trước chèn. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, tổng thêm=29, số cũ=45. O35 ở vị trí danh sách 64 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=74. |
| E5.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài của nhóm Public/Private người xem hiện là thành viên. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Chỉ N chẵn thuộc GK còn được tải, N lẻ GJ đã rời bị loại dù Public. Bài thêm=N30, N28, N26, N24, N22, N20, N18, N16, N14, N12, N10, N08, N06, N04, N02, tổng thêm=15, số cũ=45. O35 ở vị trí danh sách 50 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=60. |
| E6.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Ba bài mới được đăng 10:11:01–03, tất cả ngoài nhóm. Bài thêm=N03, N02, N01, tổng thêm=3, số cũ=45. O35 ở vị trí danh sách 38 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=48. |
| E7.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài của nhóm Public/Private người xem hiện là thành viên. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Feed vẫn liệt kê bài nhóm làm lối vào khi Group Tắt, thao tác mở bài được M11 kiểm riêng. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E8.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: Guest đủ quyền Newest, 30 bài ngoài nhóm. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E9.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30, tất cả ngoài nhóm. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E10.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài mọi nhóm. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30, tất cả ngoài nhóm. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E11.2 | REJECTED | Hệ thống kiểm phiên và yêu cầu đăng nhập theo quyền của tab Following. Dữ liệu kết quả theo bước: Lượt yêu cầu của Guest kết thúc trước cấp dữ liệu riêng. |
| E12.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài nhóm/nhóm Public thỏa người hoặc Topic đang theo dõi, ẩn danh chỉ qua Topic, Private bị loại. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-F, theo dõi U/Toán của chính người xem. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E13.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài ngoài nhóm/nhóm Public thỏa người hoặc Topic đang theo dõi, ẩn danh chỉ qua Topic, Private bị loại. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-F, theo dõi U/Toán của chính người xem. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E14.2 | REJECTED | Hệ thống kiểm phiên và yêu cầu đăng nhập theo quyền của tab Group. Dữ liệu kết quả theo bước: Lượt yêu cầu của Guest kết thúc trước cấp dữ liệu riêng. |
| E15.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài của nhóm Public/Private người xem hiện là thành viên. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-G, người xem là thành viên GJ/GK. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |
| E16.2 | SUCCESS | Hệ thống kiểm quyền tab và chèn UC003 để kiểm bài/nhóm/tác giả hiện tại. Chỉ lấy bài mới hơn O01 lúc 10:00 và thuộc phạm vi bài của nhóm Public/Private người xem hiện là thành viên. Chèn toàn bộ tập hợp lệ theo thời điểm đăng sau trước lên đầu, mỗi bài một lần. Giữ chỗ đọc tại O35 và phần bài cũ đã tải, hoàn tất lượt nhận bài mới. Dữ liệu kết quả theo bước: D-NEW30-G, người xem là thành viên GJ/GK. Bài thêm=N30, N29, N28, N27, N26, N25, N24, N23, N22, N21, N20, N19, N18, N17, N16, N15, N14, N13, N12, N11, N10, N09, N08, N07, N06, N05, N04, N03, N02, N01, tổng thêm=30, số cũ=45. O35 ở vị trí danh sách 65 nhưng chỗ đọc trên màn hình vẫn tại O35. Tổng bài đã tải=75. |

### AUT/RULE nguồn

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M14-002 | Người xem đang ở Newest/Following/Group được phép xem | SYSTEM kiểm tra định kỳ cách nhau tối đa 60 giây, so với bài mới nhất đang hiện. Chỉ tính bài thuộc tab và mới hơn theo thời điểm đăng, hiện banner có bài mới chậm nhất 60 giây từ lúc bài được đăng. Danh sách được chèn sau thao tác actor bấm theo SC006. Polling tiếp tục khi còn ở tab được phép. Các lượt Trending dùng hợp đồng giữ kết quả riêng. D-POLL đối soát thời điểm, phạm vi và bài trên màn hình trước/sau. | FR-M14-08.01, FR-M14-08.02, FR-M14-08.05, FR-M14-08.06, FR-M14-02.07, BR-M14-17, BR-M14-18, BR-M14-19 |
| RULE-M14-001 | Mở trang chủ và chọn tab | Trang chủ có đúng bốn tab Trending/Following/Group/Newest, Trending có ba mục Post/Topic/Tag. Mọi actor mở trang chủ đều vào Trending Post. Guest thấy bốn tab và được đọc Trending/Newest, Following/Group yêu cầu đăng nhập. User/Mod/Admin dùng quan hệ theo dõi và thành viên của chính mình. Cổng tài khoản M01 quyết định người được vào hệ thống, tài khoản BANNED được M01 đưa tới màn hình bị khóa. Phạm vi M14 chỉ có bốn tab theo nguồn và kết quả chung hoặc các quan hệ người xem đã chọn. | FR-M14-01.01, FR-M14-01.02, FR-M14-01.03, FR-M14-01.04, FR-M14-01.05, FR-M14-01.06, FR-M14-01.07, FR-M14-01.08, FR-M14-01.09, FR-M14-02.01, FR-M14-02.02, FR-M14-04.04, FR-M14-05.05, FR-M14-06.04, BR-M14-01, BR-M14-02, BR-M14-03, BR-M01-18 |
| RULE-M14-002 | Mỗi lần cấp dữ liệu bài trong tab | Trending Post dùng feed chính ngoài nhóm/Public trong kết quả đã tính. Following dùng OR người/Topic theo dõi, loại Private dù người xem là thành viên, ẩn danh chỉ qua Topic và mỗi bài một lần. Group dùng nhóm hiện tham gia gồm Public/Private, loại nhóm đã rời hoặc chưa tham gia. Newest chỉ ngoài mọi nhóm. Ba tab thời gian dùng thời điểm đăng sau trước. D-SET và D-TIME45 kiểm phạm vi, OR, ẩn danh và cập nhật quan hệ ở lần tải sau. M07 cung cấp quan hệ người/Topic, M11 cung cấp thành viên. | FR-M14-02.04, FR-M14-02.09, FR-M14-04.01, FR-M14-04.02, FR-M14-04.03, FR-M14-04.06, FR-M14-04.07, FR-M14-04.09, FR-M14-04.10, FR-M14-04.13, FR-M14-05.01, FR-M14-05.02, FR-M14-05.03, FR-M14-05.04, FR-M14-06.01, FR-M14-06.02, FR-M14-06.03, BR-M14-05, BR-M14-06, BR-M14-07, BR-M14-08, BR-M14-09, BR-M14-23, FR-M07-01.01, BR-M07-15, BR-M11-14 |
| RULE-M14-003 | Dữ liệu điểm và danh sách thịnh hành | Tuổi Post=(lúc tính−lúc chuyển Đã đăng)/24 giờ, giữ phần lẻ. Đúng 28 ngày còn hợp lệ, >28 loại ở lần tính. Mọi bài trong phạm vi có mặt kể cả U=C=B=0. Tín hiệu chỉ gồm U/C/B đang có theo owner, C tính cả reply bình thường. Lượt xem thuộc tập tín hiệu ngoài công thức S. BANNED/HEAVY dùng cùng công thức. Topic/Tag do M05 cung cấp, dùng cửa sổ tương tác 7 ngày và thứ tự điểm, số bài mới, tên A–Z. M14 nhận mọi mục điểm dương, Tag còn hoạt động, tối đa 20 mục/lần. D-SCORE/D-CURRENT/D-TIE đối soát đầu vào và thứ tự. | FR-M14-03.01, FR-M14-03.02, FR-M14-03.03, FR-M14-03.04, FR-M14-03.05, FR-M14-03.06, FR-M14-03.07, FR-M14-03.08, FR-M14-03.09, FR-M14-03.10, FR-M14-03.11, FR-M14-03.12, FR-M14-03.13, FR-M14-03.14, FR-M14-03.15, FR-M14-02.06, FR-M14-02.10, BR-M14-10, BR-M14-11, BR-M14-12, BR-M14-13, BR-M14-14, BR-M14-15, BR-M14-24, BR-M04-18, BR-M05-26, BR-M05-29, BR-M05-30, BR-M05-31 |
| RULE-M14-004 | Lượt xem, tải tiếp và banner | UC004 dùng vị trí bài/mục cuối đã tải để cấp tối đa 20 phần tử tiếp theo, giữ ngữ cảnh tab/mục. Một lượt Trending kéo dài tới rời tab hoặc reload, dùng cùng kết quả và kiểm điều kiện hiện tại khi tải. Mở lại/reload nhận kết quả gần nhất, chuyển mục con trong cùng lượt giữ kết quả Post. Bài mới ở tab thời gian được báo theo AUT002, chỉ thêm khi bấm banner. UC005 thêm tất cả bài mới hợp lệ hơn mốc, giữ chỗ đọc. D45 minh họa 20+20+5, D-NEW30 thêm 30 và giữ O35. Nguồn yêu cầu bảo toàn danh sách và chỗ đọc, các chi tiết đồng thời/khóa phụ nằm tại GAP002/003/005. | FR-M14-02.07, FR-M14-02.10, FR-M14-02.11, FR-M14-02.12, FR-M14-07.01, FR-M14-07.02, FR-M14-07.03, FR-M14-07.04, FR-M14-07.05, FR-M14-08.01, FR-M14-08.02, FR-M14-08.03, FR-M14-08.04, FR-M14-08.05, FR-M14-08.06, FR-M14-08.07, BR-M14-16, BR-M14-17, BR-M14-18, BR-M14-19, BR-M14-24 |
| RULE-M14-005 | Cờ tính năng và lối vào owner | M14 là trang chủ luôn có lối truy cập. Group Tắt vẫn liệt kê bài Public ở Trending/Following, bài theo thành viên ở Group và danh sách nhóm của M11. Người khác ADMIN chọn mở nhóm/bài nhóm/tương tác được M11 trả đúng thông báo bận. ADMIN được dùng M11 như cờ Bật nhưng vẫn chịu quyền Private/nội dung. Gamification Tắt vẫn hiển thị số upvote và nhãn BANNED, Trending Post dùng số U hiện có. Quyền upvote/rút tại M12 tuân theo cổng M12 và ngoại lệ ADMIN. Các thao tác bookmark/bình luận/theo dõi/báo cáo/thành viên/đánh giá tiếp tục theo hợp đồng owner, các lựa chọn mở bài trong SC đi đến kết quả được cấp hoặc từ chối. | FR-M14-01.07, FR-M14-02.08, FR-M14-03.11, FR-M14-04.12, FR-M14-05.08, BR-M14-22, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.08, FR-M11-17.03, FR-M11-17.07, FR-M11-17.08, FR-M12-08.06, FR-M12-08.10, FR-M10-12.01, FR-M10-12.06, FR-M11-17.01, FR-M11-17.02, FR-M12-08.01, FR-M12-08.08 |
| RULE-M14-006 | Điều kiện bài, trạng thái tác giả và ẩn danh | Mỗi lần cấp bài dùng Đã đăng/Bình thường, còn hiển thị theo M03/M01/M11. Nhóm bị ẩn, bài bị gỡ/xóa/ẩn, tác giả DEACTIVATED/DELETED bị loại khỏi tập feed thông thường. Mức khóa chỉ giới hạn tương tác theo owner. Tác giả BANNED/HEAVY vẫn có bài và điểm như thường, nhãn ban đặt tại tên được phép hiện, mức cảnh cáo được bảo vệ. Member thường thấy Ẩn danh theo dữ liệu M14. Public→Private giữ quyền đọc phần đã hiện sẵn của người ngoài nhóm theo M11, các lần tải sau chỉ nhận bài đúng phạm vi hiện tại, mở lại bằng link dùng thông báo nguồn. Phạm vi staff và nhãn ban/ẩn danh giao nhau nằm tại GAP004. | FR-M14-01.05, FR-M14-01.06, FR-M14-02.05, FR-M14-02.09, FR-M14-04.09, FR-M14-04.10, FR-M14-04.13, BR-M14-04, BR-M14-05, BR-M14-08, BR-M14-15, BR-M14-23, FR-M01-13.01, FR-M01-13.05, BR-M01-41, FR-M03-07.01, FR-M03-15.02, BR-M08-32, BR-M11-15, BR-M11-17, BR-M12-27 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. PostgreSQL thật cho keyset/snapshot/index và batch query, browser cho anchor/epoch/polling.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | D-SET Following | Q12,Q11,Q09,Q08,Q05,Q03,Q02,Q01 đúng scope, no duplicates, privacy/anonymity/current author |
| IMP-02 | 45 bài, thêm3top giữa hai page | 20/20/5, tail không lặp/mất bài |
| IMP-03 | Raw chunk100 đều bị lọc nhưng chunk sau còn bài | Không false empty/EOF; scan tiếp hoặc503 giữ cursor |
| IMP-04 | New-count ngoài scope | hasNew=false, không raw global count |
| IMP-05 | 30 bài mới | Drain20+10, thêm đủ30, O35 không dịch offset |
| IMP-06 | 205 bài mới | 11pages, không truncate200/reloadtab |
| IMP-07 | Prepend trang2 lỗi | Giữ old list/head/tail, discard draft, retry có chủ đích |
| IMP-08 | Duplicate click và stale response | Một prepend in-flight, epoch/generation không apply sai tab |
| IMP-09 | Unfollow/leave trước fetch/click | Current scope loại bài chỉ dựa relation đã bỏ |
| IMP-10 | Private/deleted/HIDDEN/removed trước fetch | Loại đúng scope, không system-role blanket read |
| IMP-11 | BANNED/HEAVY authors | Giữ bài/thứ tự, ban label đúng identity, warning không public |
| IMP-12 | Group/GamificationOFF | Feed/card/count giữ; mở/interact do owner gate |
| IMP-13 | Guest/private tab hoặc expired proof | 401 không private data, no auto replay after login |
| IMP-14 | Cursor tamper/mode swap/anchor deleted | 400 sai token, scalar key vẫn paging khi anchor row xóa |
| IMP-15 | Image/font load sau prepend | Anchor ResizeObserver không double-compensate khi user scroll |
| IMP-16 | DB/owner timeout | 503 UI read error, không featureOFF, không write |
| IMP-17 | Initial empty/tie/restore/scope race | GAP001/002/003/005 giữ review, không mặc định đã giải |

## 11. Quyết định, mâu thuẫn và phụ thuộc cần review

**DR-DISCOVERY-BANNER-ALL:** ARCH §5.16 đặt trần200 và gợi ý reload, mâu thuẫn FR-M14-08.07/BR18/SC00630 mới phải chèn tất cả. Theo skill ưu tiên SC/FR: đề xuất giữ route nhưng thêm prependCursor/base/upper và drain mọi trang20, bỏ trần200. ARCH chưa được sửa trong tác vụ tài liệu này.

ARCH cũ còn nhắc VisiblePostSql/FollowingScopeSql nhưng ADR003 Q05 và ngay §5.16 cấm SQL xuyên owner. Thay bằng FeedScopeResolver, batch owner projections và Post-owned seek; không tạo Discovery repository truy bảng foreign. Khóa/cấp quyền tại Post detail không tái dùng y nguyên để gate feed khi GroupOFF vì feed là lối vào còn hiển thị.

Current membership phải dùng baseline [Group REVIEW](../../group/REVIEW.md): leftAt proposed, không query historical như member. Follow owner là interaction theo ADR001, không notification dù BA nguồn M07.

| GAP | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M14-001 | NOTE-M14-01 / FR-M14-02.03, FR-M14-02.06, FR-M14-06.01, FR-M14-07.02, BR-M14-14 | Kết quả trước lần tính Trending đầu tiên, cách trình bày rỗng Trending/Newest/Topic/Tag, lỗi dữ liệu/tải và con trỏ mất hiệu lực. | SC001/002/005 và UC004. Các đường đủ dữ liệu đã có kết quả dùng để soạn, các tình huống khởi tạo/rỗng/lỗi cần hợp đồng bổ sung. Following/Group rỗng đã có nguồn riêng. | yes | open | - |
| GAP-SC-M14-002 | NOTE-M14-02 / FR-M14-02.11, FR-M14-07.04, BR-M14-13, BR-M14-16, BR-M14-19, BR-M14-24, BR-M05-26, BR-M05-30, BR-M05-31 | Hòa cả điểm/thời điểm đăng, các bài cùng thời điểm ở tab thời gian, giao tiếp giữ kết quả M05 khi danh mục/thứ tự thay đổi. | SC001–005/UC004. Fixture dùng thời điểm phân biệt hoặc tie-break đã có, M05 cung cấp danh sách ổn định trong các đường Topic/Tag. Cơ chế bảo toàn kết quả khi có thay đổi cần làm rõ. | yes | open | - |
| GAP-SC-M14-003 | NOTE-M14-03 / FR-M14-04.06, FR-M14-05.04, FR-M14-08.03, FR-M14-08.05, FR-M14-08.07, BR-M14-17, BR-M14-18 | Mốc bài mới khi ban đầu rỗng, bài cùng thời điểm, khôi phục/quan hệ đổi với bài cũ, tập mới rỗng trước click hoặc có bài tới trong lúc chèn. | SC003/004/006 và AUT002. Đường chèn dùng mốc O01 rõ, ít nhất một bài mới hợp lệ và dữ liệu ổn định trong call. Tập thay đổi trước click có đường loại bớt nhưng còn kết quả, các giao nhau còn lại cần nguồn. | yes | open | - |
| GAP-SC-M14-004 | NOTE-M14-04 / FR-M14-01.05, FR-M14-01.06, FR-M14-04.10, BR-M14-15, FR-M01-13.05, BR-M01-41, BR-M11-17, BR-M12-27 | Phạm vi quyền staff đọc tác giả DEACTIVATED/danh tính ẩn danh trên feed chung và nhãn ban khi tác giả chỉ được hiện Ẩn danh. | UC003, các SC có bài và đường staff. Ví dụ staff dùng bài thường đủ quyền, Member thường dùng Ẩn danh, ban dùng tác giả hiện tên. Trường hợp giao nhau cần xác nhận phạm vi áp dụng. | yes | open | - |
| GAP-SC-M14-005 | NOTE-M14-05 / FR-M14-03.03, FR-M14-03.15, FR-M14-08.01, FR-M14-08.06, BR-M14-16, BR-M14-18 | Lỗi tính/polling/tải/chèn, nhấp đồng thời, dữ liệu hoặc tư cách đổi trong lúc lấy trang, cách bảo đảm khi thất bại. | AUT001/002, SC001–006. Giữ deadline 15–30 phút/30 phút/60 giây và yêu cầu quyền hiện tại/bảo toàn danh sách. Bảo đảm khi lỗi/đồng thời cần hợp đồng bổ sung. | yes | open | - |

GAP006 về tuổi Trending không nằm ba temporal feed; không tự đóng. Các GAP hiện có được giữ, technical proposal không phải stakeholder approval.

## 12. QA và snapshot nguồn

Đã render và tự review kỹ thuật; user review pending. Không application code/runtime.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M14.md` | 2dd6163664e86a1ebf9406a463764c2c592490ac0134acabf6df6b1383109e5c |
| `docs/specs/us/US-M14.md` | 7de28eabf86a4110f8c521ff8f1870e695d68233eb4a1cb5167132ae68d48619 |
| `docs/specs/scenarios/M14/SC-M14.md` | c31be39de040da5d41eff7a9a5aa3a5e03d0c42cae8b995390222fe69c9086b4 |
| `docs/specs/fr/FR-M06.md` | 63606046efb11356276a2c9180f53cadad76f83e2e86502ed00341d915e0b084 |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/fr/FR-M12.md` | 7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430 |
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
| `source/frontend/src/features/discovery/routes.tsx` | 094fb56a2ff1803b3a3bb831deef960a3737a7f20807198db1b4b74638177cdd |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/user/entity/User.java` | cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `.agents/.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_common/detail.md` | f8efa667ef45fc388adb786507b020c550357409dce2a2e1b79f9ad66520c40b |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |
| `source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java` | a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8 |
| `source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java` | 2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36 |

<!-- discovery-qa:completed -->

### Kết quả tự kiểm tra 07/12/2026

- 2 class và 3 sequence/5 SVG render/check đạt, nền trắng; đã xem preview trên nền tối.
- 3 authored sequence check đạt, số bước khớp message1..N.
- Local links/source SHA/method calls đối chiếu lớp đạt; không có link hỏng, hash drift hoặc method thiếu trong sơ đồ được khai báo.
- 29 nhánh E được trace trong tài liệu, 31 terminal rows đối chiếu nguyên văn; SC006 được dùng chung, không nhân thành business flows mới.
- 17 IMP cases dự kiến; user review pending và các quyết định nguồn/contract còn mở. Không application code hoặc runtime test.
