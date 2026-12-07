# Tìm kiếm — đối chiếu ADR và hợp đồng bổ sung cho bốn biến thể đã có

[Vietnamese Doc] — 07/12/2026. Module `discovery`, Thành viên1. Đây là tài liệu hoàn thiện mục rà ADR tìm kiếm ở checklist, **không thêm hành trình thứ50** và không thay bốn bộ báo cáo cũ. Chưa gen code/runtime; user review pending.

## 1. Phạm vi, nguồn và tình trạng

FR-M06 v1.5 Đã chốt; US-M06 Chờ duyệt; SC-M06 v1.5 Đang soạn, NOTE01/02/03 chưa chốt. Bốn biến thể: autocomplete SC001; query-search SC002; filter-browse SC003; local history SC004/005/006 và AUT001/002. Bản này giữ nguồn hành vi và bổ sung contract hiện hành về owner, envelope, privacy, candidate/paging, quota và local history. Không chứng nhận bộ cũ đã tương thích hoàn toàn hoặc đóng các NOTE vì có đề xuất kỹ thuật.

- [fr/FR-M06.md](../../../../../../../docs/specs/fr/FR-M06.md)
- [us/US-M06.md](../../../../../../../docs/specs/us/US-M06.md)
- [M06/SC-M06.md](../../../../../../../docs/specs/scenarios/M06/SC-M06.md)
- [fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [fr/FR-M14.md](../../../../../../../docs/specs/fr/FR-M14.md)
- [fr/FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [cd/CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [db/DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [design/DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [design/screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [handoff/routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [handoff/UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [discovery/routes.tsx](../../../../../../../source/frontend/src/features/discovery/routes.tsx)
- [response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [exception/ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [M06_common/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_common/detail.md)
- [M06_autocomplete/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_autocomplete/detail.md)
- [M06_query-search/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_query-search/detail.md)
- [M06_filter-browse/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_filter-browse/detail.md)
- [M06_search-history/detail.md](../../../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_search-history/detail.md)
- [entity/Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [embedding-job/design.md](../../post/embedding-job/design.md)

## 2. Kết quả đối chiếu có bằng chứng

| Điểm | Bằng chứng thiết kế cũ | Contract áp dụng khi code |
|---|---|---|
| Owner SQL | M06_query-search/detail §3.2 và sequence: SearchReadRepository→SELECT posts JOIN users/groups; M06_common §3.2 VisiblePostSql/FollowingScopeSql | ADR003 Q05, ARCH §5.16: Discovery không repository foreign; owner service batch, Post owner chỉ query posts/upvotes/comments sở hữu, Group/User/Topic/Interaction tự query bảng mình. |
| Envelope | Query detail §3.2 đề mục RFC9457, các nhánh dùng businessCode chuỗi | Source ApiResponse/ApiExceptionHandler: `{code:number,message,data}`, errors tại data.errors; numeric HTTP, không compare message. |
| Candidate cap | Query detail đặt capped=rows>120 ở SQL LIMIT121 | FR02.19/SC002E22: đủ120 đã phải end-cap khi cuộn thêm, không chỉ>120. capReached=initialCandidateCount==120, loadedCount mới quyết định đã đủ120 hiển thị. |
| Top120 và lọc | Thiết kế cũ lọc trước SQL LIMIT120 | NOTE-M06-01 nói thứ tự chưa chốt khi làm đổi tập. Không tự phê duyệt cách cũ; giữ DR-SEARCH-CANDIDATE-FILTER. |
| History duplicate | Thiết kế cũ record(trim(query)), khử trùng trimmed | NOTE-M06-02 chưa chốt case/space/dấu. Baseline chỉ exact original-string duplicate; normalize để xác định có chữ không đồng nghĩa normalize chuỗi lưu. Cần review các chuỗi khác khoảng trắng. |
| Feed vs search | FollowingScope dùng chung ý nghĩa người/Topic, nhưng visibility khác | Search Private member được tìm; Following feed loại mọi Private. HEAVY penalty chỉ search RELEVANCE, không feed/NEWEST/TOP. Không share whole predicate. |
| Browse | Filter-browse không trần120,15/lần/no AI | Giữ, thêm current owner query/cursor; follow Topic mutation thuộc interaction dù BA M07. Nút chỉ là handoff, không implement Topic owner ở Discovery. |
| AI transaction | Thiết kế cũ đã chỉ ra outbound trước DB | Giữ bằng SearchService orchestration + SearchReadTx proxy, không self-invocation @Transactional hoặc giữ connection12s. |

## 3. Control, state và class phía client

| Boundary/control | in/out/sub | Operation/kết quả |
|---|---|---|
| SearchBox query | in/sub | onType debounce300ms→suggest, Enter→submit text; hai request khác nhau |
| Combobox4 groups | out/sub | mỗi loại≤3, chọn entity→route, không history write |
| SearchFilterPanel | in/sub | một Topic/mộtTag/mộtTime/Following, AND; change tính lượt submit mới |
| Sort | in/sub | có chữ relevance/newest/top trong Top120; rỗng newest/top vô hạn |
| FeedList sentinel | sub/out |15 tiếp bằng cursor, không quota/AI; endcap sau đủ120 và cuộn tiếp |
| Guest controls | sub | Smart search/Following chỉ prompt login, không apply semantic/following và không auto-submit |
| History list/clear | out/sub | local10 original strings, exact duplicate lên đầu, clear-all/logout không HTTP |

SearchBox thuộc shared header, SearchPage ở /search route. draft/committed/cursor/generation/epoch riêng, pending/error typed, không dùng stale response. Return empty idle khi q vàfilter rỗng, không gọi API. Chọn history gửi ngay **không áp bộ lọc cũ** theo SC005; entity navigation Topic/Tag không ghi history. Gửi chữ ghi history trước response,429 vẫn giữ query ở đầu. Storage lỗi hiển thị suy giảm local, không chặn server search hoặc gửi history lên server. Error/idle/end-cap/guest-prompt theo handoff cập nhật05/12.

```mermaid
classDiagram
    direction TB
    namespace View {
      class SearchBox {
        +queryField SearchField
        +suggestions Combobox
        +historyRows TextList
        +clearHistoryButton Button
        -draft string
        -debounceTimer number nullable
        -requestGeneration number
        -viewerEpoch number
        +onType(value) void
        +submit(query) Promise~void~
        +chooseHistory(query) Promise~void~
        +chooseSuggestion(item) void
      }
      class SearchPage {
        +filterPanel SearchFilterPanel
        +sortSelect Select
        +results FeedList
        +secondary SecondaryResults
        +guestSmartSearch Button
        +guestFollowing Checkbox
        -committed SearchInput
        -cursor string nullable
        -loadedCount number
        -capReached boolean
        -pending boolean
        -error ApiError nullable
        +search(input) Promise~void~
        +loadMore() Promise~void~
      }
      class SearchHistoryStore {
        -entries StringList
        +read() StringList
        +recordExact(query) void
        +clearAll() void
      }
    }
    namespace API {
      class DiscoveryApi {
        +searchPosts(input) Promise~SearchPageView~
        +suggest(query) Promise~SuggestView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class SearchPageView {
        +items PostCardViewList
        +secondary SuggestView nullable
        +nextCursor string nullable
        +capReached boolean
        +loadedCount number
      }
    }
    SearchBox --> DiscoveryApi
    SearchBox --> SearchHistoryStore
    SearchBox --> SearchPage
    SearchPage --> DiscoveryApi
    DiscoveryApi --> SharedApi
    SearchPage --> SearchPageView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


### Artboard tìm kiếm đã đọc

- [SCR-M06-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-01--default--desktop--dark.dc.html): 11 button; labels chính: “Mới nhất”, “Bài viết”, “Chủ đề”, “Tag”.
- [SCR-M06-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-01--default--desktop.dc.html): 11 button; labels chính: “Mới nhất”, “Bài viết”, “Chủ đề”, “Tag”.
- [SCR-M06-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-01--empty--desktop.dc.html): 12 button; labels chính: “Bài viết”, “Chủ đề”, “Tag”, “Xóa toàn bộ”.
- [SCR-M06-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-01--error--desktop.dc.html): 11 button; labels chính: “Mới nhất”, “Bài viết”, “Chủ đề”, “Tag”.
- [SCR-M06-01--no-result--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-01--no-result--desktop.dc.html): 11 button; labels chính: “Mới nhất”, “Bài viết”, “Chủ đề”, “Tag”.
- [SCR-M06-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--default--desktop--dark.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.
- [SCR-M06-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--default--desktop.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.
- [SCR-M06-02--end-cap--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--end-cap--desktop.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.
- [SCR-M06-02--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--error--desktop.dc.html): 6 button; labels chính: “2”, “PL”, “Thử lại”, “Xóa bộ lọc”.
- [SCR-M06-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--guest--desktop.dc.html): 4 button; labels chính: “Đăng nhập”, “Đăng ký”, “Tìm kiếm thông minh Cần đăng nhập”, “Xóa bộ lọc”.
- [SCR-M06-02--guest-prompt--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--guest-prompt--desktop.dc.html): 7 button; labels chính: “”, “Đăng ký”, “Đăng nhập”, “Xóa bộ lọc”.
- [SCR-M06-02--idle--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--idle--desktop.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.
- [SCR-M06-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--loading--desktop.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.
- [SCR-M06-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--long--desktop.dc.html): 7 button; labels chính: “PL”, “Đang theo dõi”, “Đang tải thêm…”, “Xóa bộ lọc”.
- [SCR-M06-02--no-result--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M06-02--no-result--desktop.dc.html): 5 button; labels chính: “3”, “2”, “PL”, “Xóa bộ lọc”.

## 4. Class server và ownership

Repository Discovery chỉ ba bảng Trending, không có SearchReadRepository đọc users/posts/follows/topics/groups. PostQueryService là port foreign owner; PostQueryServiceImpl/PostRepository nằm trong Post package. SearchRanking là lớp thuần, restriction input không xuất ra public DTO. SearchHistoryStore chỉ FE, không server entity hoặc SearchHistoryController.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class SearchController {
        +posts(viewer,input) ApiResponse~SearchPageView~
        +suggest(viewer,q) ApiResponse~SuggestView~
      }
    }
    namespace DiscoveryService {
      class SearchService {
        <<interface>>
        +search(viewer,input) SearchPageView
      }
      class SearchServiceImpl {
        +search(viewer,input) SearchPageView
      }
      class SearchReadTx {
        +firstPage(viewer,input,embedding) SearchPageView
        +nextPage(viewer,input,cursor) SearchPageView
      }
      class SearchRanking {
        +rank(candidates,sort,restrictions) RankedIdList
      }
      class SearchCursorCodec {
        +decode(token,viewer,input) SearchWindow
        +encode(window) string
      }
      class SearchScopeResolver {
        +batchContext(viewer,rows,filters) SearchScope
      }
      class EntitySuggestService {
        +secondary(q,viewer) SuggestView
        <<interface>>
        +suggest(q,viewer) SuggestView
      }
      class EntitySuggestServiceImpl {
        +secondary(q,viewer) SuggestView
        +suggest(q,viewer) SuggestView
      }
      class SearchRateLimiter {
        +acquire(viewer,ip,bucket) RatePermit
      }
    }
    namespace OwnerPorts {
      class AiService {
        +embedQuery(q) Optional~FloatVector~
      }
      class PostQueryService {
        +seekSearchRows(plan,position,limit) SearchRowPage
        +cardsForSearch(ids,viewer,scope) PostCardViewList
      }
      class UserQueryService {
        +currentSearchViewer(proof) ViewerContext
        +searchAuthors(ids) AuthorRestrictionMap
        +suggestUsers(q,viewer,limit) UserSuggestList
      }
      class GroupQueryService {
        +searchScope(viewer,groupIds) GroupScope
        +suggestGroups(q,viewer,limit) GroupSuggestList
      }
      class InteractionQueryService {
        +followingScope(uid) FollowingScope
      }
      class ClassificationQueryService {
        +forPosts(ids) ClassificationMap
      }
      class TopicQueryService {
        +suggestTopics(q,limit) TopicSuggestList
        +suggestActiveTags(q,limit) TagSuggestList
      }
    }
    namespace PostOwner {
      class PostQueryServiceImpl {
        +seekSearchRows(plan,position,limit) SearchRowPage
        +cardsForSearch(ids,viewer,scope) PostCardViewList
      }
      class PostRepository {
        +seekSemanticRows(vector,key,limit) SearchRowPage
        +scanContentRows(key,limit) PostRawPage
        +seekBrowseRows(filter,key,limit) SearchRowPage
      }
      class Post {
        +id Long
        +title String
        +content String nullable
        +publishedAt Instant nullable
        +embedding FloatVector nullable
        +needsEmbedding boolean
        +author User
        +group Group nullable
      }
      class User {
        +id Long
        +status AccountStatus
      }
      class Group {
        +id Long
        +privacy GroupPrivacy
      }
    }
    SearchController --> SearchService
    SearchController --> EntitySuggestService
    SearchServiceImpl ..|> SearchService
    SearchServiceImpl --> SearchRateLimiter
    SearchServiceImpl --> AiService
    SearchServiceImpl --> SearchReadTx
    SearchReadTx --> PostQueryService
    SearchReadTx --> SearchScopeResolver
    SearchReadTx --> SearchRanking
    SearchReadTx --> SearchCursorCodec
    SearchScopeResolver --> UserQueryService
    SearchScopeResolver --> GroupQueryService
    SearchScopeResolver --> InteractionQueryService
    SearchScopeResolver --> ClassificationQueryService
    EntitySuggestServiceImpl ..|> EntitySuggestService
    EntitySuggestServiceImpl --> SearchRateLimiter
    EntitySuggestServiceImpl --> UserQueryService
    EntitySuggestServiceImpl --> GroupQueryService
    EntitySuggestServiceImpl --> TopicQueryService
    PostQueryServiceImpl ..|> PostQueryService
    PostQueryServiceImpl --> PostRepository
    PostRepository --> Post
    Post --> User
    Post --> Group
    SearchReadTx --> EntitySuggestService
    class PostContentTextExtractor {
      +extract(content) String
    }
    PostQueryServiceImpl --> PostContentTextExtractor
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed input/output và thuật toán

```typescript
type SearchInput={q:string;topic?:number;tag?:string;time?:'TODAY'|'WEEK'|'MONTH'|'ALL';
 following?:boolean;sort?:'RELEVANCE'|'NEWEST'|'TOP';cursor?:string}
type SuggestView={users:UserSuggestion[];tags:TagSuggestion[];topics:TopicSuggestion[];groups:GroupSuggestion[]}
type SearchPageView={items:PostCardView[];secondary:SuggestView|null;nextCursor:string|null;
 capReached:boolean;loadedCount:number}
type ApiResponse<T>={code:number;message:string;data:T}
```

GET `/api/v1/search/posts` query input; GET `/api/v1/search/suggest?q=`. 200 safe results/empty,400 invalid shape/tampered token/blank-no-filter called directly,401 invalid session/Guest following request,429 budget,409 proposed expired/changed cursor,503 DB/ownerfailure. AI timeout **không503 toàn search** khi fallback full-text còn khả dụng. data.errors cho validation; data.retryAfterSeconds và Retry-After cho quota. Người dùng không chọn semantic mode bằng body; Guest luôn text.

**Ranking:** tokens query chia khoảng trắng và bỏ dấu cho match trên title/plainText, ít nhất1token. Text rel=matched/queryTokenCount, semantic rel=(cos+1)/2. Không search comment/tệp/poll content. Candidate<=120 theo rel cao nhất; raw=2ln(1+U)+ln(1+C), norm minmax trên chính tập candidate (max=min→0), final=.8rel+.2norm, HEAVY×.5 chỉ RELEVANCE. Sau đó tie final→rel→publishedAt, NEWEST/TOP theo key tương ứng và publishedAt. Nếu cả khóa nguồn bằng nhau: ID DESC chỉ là đề xuất NOTE03, không business decision đã chốt. Dùng double đủ ổn định, không round score trước sort. BANNED giữ bài/không penalty, nhưng không gợi ý account BANNED trong user names. Warning không trả ra DTO.

**DR-SEARCH-CANDIDATE-FILTER / NOTE01:** khi tổng dataset/filter khiến hai thứ tự (lọc→Top120) và (Top120→lọc) trả tập khác, chưa được nguồn chọn. Đề xuất lọc quyền trước mọi disclosure luôn bắt buộc; thứ tự **business filters** so với Top120 cần xác nhận. Phương án lọc business trước đảm bảo120 phù hợp nhưng khác “trong Top120 toàn query”; phương án Top120 trước giữ global relevance pool nhưng có thể ít kết quả khi lọc. Với fixture≤120 hoặc filters không thay tập, cả hai đều chạy được. Không biến unresolved design branch thành một HTTP lỗi nghiệp vụ tự bịa rồi coi hoàn tất.

**Owner batch candidate plan:** Post owner cung cấp seek stream own relevance/keys, Group/User/Classification/Interaction owner trả batch constraints. Scanner có exact ranking và eligibility đủ chứng minh Top120, không lấy raw120 rồi drop mất eligible thứ121 trở đi. ANN top-k cần đo recall/recheck hoặc exact cosine trong scope demo, không gọi approximate top120 là exact theo FR. q rỗng+filter: scan/keyset15eligible+lookahead, no AI/no120/no secondary, ALL không tự là business filter nếu UI không chọn gì; validation cách canonical filter cần review. Time bounds TODAY/WEEK/MONTH tính Asia/Ho_Chi_Minh, week Monday00:00, month ngày1; chuyển Instant UTC, không máy chủ-local midnight.

**Field nguồn và text projection:** Post.java hiện có `content` JSON Tiptap, không có cột `plainText`/`content_text` trong CODE baseline. `plainText` trong DTO/công thức là derived projection do PostContentTextExtractor.extract(content) tạo theo node schema editor, không regex strip HTML hoặc search trực tiếp JSON markup. Post owner triển khai cùng extractor dùng cho giới hạn từ/embedding/summary; bảo toàn text người đọc thấy, bỏ mention metadata và formatting, không lấy poll/tệp. PostRepository chỉ scan own raw rows; nếu chưa có SQL expression đã kiểm chứng, PostQueryServiceImpl scan bounded raw chunks, extract và tính relevance ở Java, giữ bounded heap/range để trả exact sorted stream. Đổi lại full scan đắt, phải benchmark dataset thật. Không vẽ truy vấn unaccent(plain_text) vào cột không tồn tại. Cột materialized searchText/index hoặc SQL JSON extractor là phương án tối ưu cần review schema/đồng bộ mọi content edit, không implementation đã có. TextVersion/embeddingTextVersion trong thiết kế Post cũng proposed, không có sẵn ở Post.java; gắn phụ thuộc trước khi dùng current-vector search.

**Visibility/scope:** Search Private chỉ current members, staff nonmember cũng bị loại; GroupOFF vẫn entries, mở/tương tác do Group gate. Following filter match (nonanonymous author followed OR Topic followed), nhưng không loại Private member chỉ vì dùng following filter — đây là khác biệt với Following feed. Source anonymity/staff intersections không tự mở bằng system role. Classification/tag status cho names và filter không đồng nghĩa gỡ mọi bài đã gắn tag; owner trả policy chính xác.

**Cursor NOTE03 proposal:** text first page giữ ordered candidate IDs tối đa120 và các scalar sort keys trong authenticated-encrypted client cursor, no raw q/vector, bound principal/IPscope/filterhash/issuedAt/mode;10min TTL proposed. Không lưu SearchSession/raw query lên server, không ghi q vào access/error/AI logs/tracing. Subsequent pages parse valid token,15current-visible từ ordered pool, skip removed/revoked and fill tiếp trong pool, no re-embed/quota. loadedCount đếm unique delivered cards, capReached chỉ candidatepool120; không hiện lời “đã xem120” nếu mới tải119 do revoked. Rerank khi state đổi/candidate bổ sung và authenticated replay-budget policy còn NOTE03, không tự giải bằng cursor. Browse NEWEST keyset timestamp+id, TOP dùng frozen sort keys/window proposal vì upvote thay đổi dễ trôi; không tuyên bố no-missing tuyệt đối nếu chưa chốt strategy. Client-held cursor ít server state nhưng phải giới hạn token length/TTL/key rotation; opaque server cache nhỏ hơn token nhưng lưu query/window phía server cần đánh giá lại yêu cầu không lưu query, không âm thầm thêm cache.

**Rate limiter:** hai deque timestamps/bucket theo account hoặc trusted client IP, prune t<=now−60s, check+append atomic; Guest30suggest/10submit, account45/20 kể cả ADMIN. Forwarded IP chỉ từ trusted proxy; no XFF arbitrary. Denied chỉ lượt đó, no captcha/ban và không consume peer bucket. Scroll chỉ miễn khi token hợp lệ/cùng input; invalid cursor không được biến thành first-submit miễn hạn. In-memory theo ARCH phù hợp một process, restart reset và multi-instance cần thiết kế shared quota nếu mở rộng; không khẳng định distributed enforcement đã có.

**AI:** User có q và master+Search ON mới AiService.embedQuery,5s mỗi attempt, một retry sau2s, tổng12s trước DB; success dimension1536 finite, invalid output xử lý như attempt failure. AiService sở hữu retries, SDK không retry thêm. Hai lần lỗi fallback text riêng request, request sau vẫn semantic nếu provider tốt. Query embedding không cache/persist/query log hoặc AiDecisionLog. Post vector stale/missing dùng hợp đồng embedding-job đã có, chưa tự coi mọi nonnull vector là đúng contentVersion. Current-vector search fallback khi chưa có vector vẫn phụ thuộc GAP-M13 ở bộ Post, không đánh dấu đã giải.

**Reverse mapping:** items→Post safe mapper, excerpt150ký tự body/cắt trước từ dở/null không body, title/body-only cho search; author→User public-author, group→Group scoped metadata, taxonomy→Topic owner, counters→Post owner, bookmarked/follow→Interaction. Secondary names→owner suggestion methods filter trước limit3, không áp filters Post vào secondary. cap/cursor/loadedCount→SearchWindow/mapper, không cột entity persisted. History→localStorage trình duyệt, không thuộc tài khoản; exact-string duplication là phạm vi nguồn đã minh họa. NOTE02 vẫn mở với khác case/space/dấu.

## 6. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người tìm
    participant B as SearchBox
    participant P as SearchPage
    participant L as SearchHistoryStore
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server
    U->>B: onType(value)
    B->>A: suggest(query)
    A->>H: apiFetch(suggest path,read options)
    H->>S: GET /api/v1/search/suggest?q=query
    S-->>H:200 SuggestView or429
    H-->>A: numeric envelope
    A-->>B: current SuggestView
    U->>B: submit(query)
    B->>L: recordExact(query)
    B->>P: search(input)
    P->>A: searchPosts(input)
    A->>H: apiFetch(search path,read options)
    H->>S: GET /api/v1/search/posts?params
    S-->>H:200 SearchPageView or400/401/429/503
    H-->>A: numeric envelope data or error
    A-->>P: SearchPageView
    U->>P: loadMore()
    P->>A: searchPosts(cursorInput)
    A-->>P: next SearchPageView
    U->>L: clearAll()
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Gõ chỉ cập nhật draft và debounce300ms, không tìm Post trước submit; IME đang composing không gửi chuỗi dở.

2. Từ ký tự đầu, cancel timer/request cũ, không ghi history và không AI.

3. Auth hiện hành và AbortSignal, không gộp ngân sách gợi ý với lượt gửi.

4. Owner fan-out, tối đa3 mỗi loại user/tag/topic/group.

5. 429 popover lỗi, vẫn cho Enter tìm Post bằng ngân sách gửi độc lập.

6. code HTTP số, không ProblemDetail/businessCode chuỗi.

7. Loại response sai query/generation/epoch, render safe text cho tên.

8. Enter/nút tìm khi có chữ, hoặc chooseHistory gọi cùng submit ngay. Blank+no-filter→idle/no request.

9. Lưu chuỗi gốc có chữ trước HTTP, exact duplicate lên đầu, max10. Không chuẩn hóa tên/fuzzy cho history.

10. Input tách draft/committed, reset cursor/loadedCount vì đây là lượt gửi mới.

11. q/filter/sort gửi mới tính1 lượt, không kèm recipient/role hoặc requested method semantic từ Guest.

12. Timeout chứa tối đa12s embedding+DB overhead, không auto-retry tạo nhiều lượt gửi.

13. Cùng một Server. Blank+filter không AI, có chữ User theo hai tầng flags.

14. 429 không rollback history đã ghi local, không đổi committed model thành success giả.

15. Validation data.errors, rate limit data.retryAfterSeconds đề xuất và Retry-After.

16. 15 bài, secondary chỉ first page khi có q; capReached phân biệt với hasMore.

17. Cursor đã cấp bởi server, không trừ lượt gửi/gọi AI; nếu đã đủ120 và cuộn thêm chỉ hiện end-cap.

18. Không biến scroll thành first submit bằng bỏ cursor; token sai trả400, không tự gửi query lại.

19. Transport như request đầu, current visibility được lọc lại; không thay candidate order giữa trang theo suy đoán.

20. Xóa toàn bộ history local, không HTTP và không có nút xóa từng dòng. Logout cũng gọi clearAll sau flow logout đã xác định.

<!-- sequence-steps:authored:end -->

## 7. Sequence server: tìm bài/browse và autocomplete

```mermaid
sequenceDiagram
    autonumber
    participant C as SearchController
    participant S as SearchServiceImpl
    participant U as UserQueryService
    participant R as SearchRateLimiter
    participant AI as AiService
    participant T as SearchReadTx
    participant P as PostQueryServiceImpl
    participant DB as PostRepository
    participant SC as SearchScopeResolver
    participant K as SearchCursorCodec
    participant RK as SearchRanking
    participant X as PostContentTextExtractor
    participant ES as EntitySuggestServiceImpl
    C->>S: search(viewer,input)
    S->>U: currentSearchViewer(proof)
    alt Valid continuation cursor
    S->>K: decode(cursor,viewer,input)
    S->>T: nextPage(viewer,input,cursor)
    T->>P: seekSearchRows(cursorPlan,position,100)
    P-->>T: current SearchRowPage
    T->>SC: batchContext(viewer,rows,filters)
    SC-->>T: current SearchScope
    T->>P: cardsForSearch(selectedIds,viewer,scope)
    P-->>T: PostCardViewList
    T->>K: encode(updatedWindow)
    K-->>T: next cursor ornull
    T-->>S: SearchPageView for continuation
    else First submit or filter/sort/history/Topic navigation
    S->>R: acquire(viewer,ip,SUBMIT)
    break Rate limit denied
    R-->>S: denied with retryAfterSeconds
    S-->>C:429 numeric envelope
    end
    opt Has text and verified User and both AI flags on
    S->>AI: embedQuery(q)
    AI-->>S: vector or empty after two failures
    end
    S->>T: firstPage(viewer,input,embedding)
    loop Owner batches until exact candidate scope resolved or EOF
    T->>P: seekSearchRows(plan,position,100)
    alt Semantic
    P->>DB: seekSemanticRows(vector,key,100)
    else Full text
    P->>DB: scanContentRows(key,100)
    else Blank query browse
    P->>DB: seekBrowseRows(filter,key,100)
    end
    DB-->>P: SearchRowPage
    opt Raw full-text content batch
    P->>X: extract(content)
    X-->>P: derived plain text
    end
    P-->>T: SearchRowPage
    T->>SC: batchContext(viewer,rows,filters)
    SC-->>T: SearchScope or unresolved design dependency
    end
    T->>RK: rank(candidates,sort,restrictions)
    RK-->>T: RankedIdList
    T->>K: encode(window)
    K-->>T: encrypted continuation
    T->>P: cardsForSearch(selectedIds,viewer,scope)
    P-->>T: PostCardViewList
    opt First page with text
    T->>ES: secondary(q,viewer)
    ES-->>T: SuggestView
    end
    T-->>S: SearchPageView
    end
    S-->>C:200 SearchPageView
```

[![Sequence — server-search-sequence](diagrams/server-search-sequence.svg)](diagrams/server-search-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Input allowlist q/topic/tag/time/following/sort/cursor. Blank+no-filter không search, HTTP400 nếu gọi trái UI idle.

2. Current account/sid/role, Guest không tự yêu cầu semantic hoặc following; staff không thêm Private grant.

3. Authenticated token đúng viewer/IP scope, q/filter/sort fingerprint, mode và TTL. Tamper400/expired409 proposal, không fallback first search để né quota.

4. Separate proxy read-only transaction, không quota/embed, chỉ current read và allowed subset trong window cũ.

5. Text continuation đọc theo ordered IDs đã ký, không tìm lại Top120; browse dùng own-key scan và fill15eligible. Đọc fields hiện tại, không body cũ trong cursor.

6. Không hydrate Post từ client token. Post owner chỉ query own table và giữ input order của text window.

7. Kiểm quyền/Private/relations/current states lại trong read snapshot, loại revoked/removed, không tin grant của first-page token.

8. Không rerank/re-embed hay thêm candidate ngoài window trong nhánh có chữ; concurrency khác còn NOTE03.

9. Tối đa15 current visible từ vị trí window, skip bị loại và fill tiếp đến15 hoặc pool hết; browse scan tiếp nếu raw bị lọc.

10. Metadata và excerpt hiện tại, không secondary lần2, không lưu history/query.

11. Advance position/loadedCount theo unique cards đã gửi, preserve capReached và authenticated input binding.

12. Browse không cap120, text pool120 vẫn không hiện end-cap khi chưa thực sự đủ120 delivered.

13. Constructor DTO posts/cursor/loadedCount/capReached, secondary=null; không quota/provider hoặc DB business write.

14. Atomic sliding60s: Guest10/account20. Counter increment trước expensive work, denied429 không tạo AI/DB query.

15. Không chặn dài/captcha, ngân sách suggest riêng. Không rollback local history vì đây là state browser.

16. No business DB writes/AI, người dùng giữ kết quả trước và có thể thử sau cửa sổ.

17. Ngoài read transaction/connection:1536 finite dimensions,5s/attempt, một retry sau2s, SDK extra retry tắt.

18. Không query persistence/log/cache query/ai_decision_logs; failure riêng request→full-text, không tắt cờ cho lần sau.

19. Proxy read transaction sau outbound. Guest/AIoff/failed→text; q rỗng+filter→browse/no AI.

20. Post owner only; exact relevance stream khi có chữ, browse key khi rỗng. Không Discovery SearchReadRepository JOIN foreign tables.

21. Cosine own posts embedding, không tự LIMIT120 raw trước visibility; exact query hoặc ANN có chứng minh recall cho yêu cầu Top120.

22. Full-text fallback đọc raw content own Post theo key, không query cột plain_text không tồn tại; T giữ bounded top-relevance heap khi đã đọc/phân loại toàn bộ candidate stream.

23. Không global120, thứ tự newest hoặc upvote, own-column conditions trước foreign filter qua ports.

24. Projected Post IDs/title/plainText/relevance/author/group/current counters, ORM implicit, không new Post.

25. Trích text từ node JSON Tiptap theo schema editor, không tìm raw markup hoặc poll/tệp. Tính tỷ lệ query-token matches tại Post owner.

26. Projection tạm cho relevance/excerpt, không tự tạo cột searchText hoặc lưu query.

27. Không query comments/attachments để tìm từ khóa; no query body vào logs.

28. User restrictions, Group privacy/membership, Classification/Following batch qua service owner. Thứ tự filter vs120 còn NOTE01, không âm thầm chốt.

29. Khi hai cách lọc cho tập khác nhau ở>120, cần DR-SEARCH-CANDIDATE-FILTER; không bịa runtime HTTP để đóng nguồn.

30. ≤120 theo relevance rồi sort trong chính tập đó. Raw ln interaction/minmax, final0.8rel+0.2norm, HEAVY×0.5 chỉ RELEVANCE.

31. BANNED không downrank, private restriction không public; tie source rồi technical final tie đề xuất NOTE03.

32. AEAD client-held orderedIDs/window+position+scope fingerprint, không raw q/vector và không SearchSession table. TTL/size cần review NOTE03.

33. Text window≤120, browse dùng keyset không candidatecap. No raw query lưu trên server.

34. 15 current visible cards, excerpt≤150 cắt trước từ dở, null khi body rỗng. Query revision stale không trả vector sai textVersion theo DR integration.

35. Author/group/taxonomy via owner batch, không warning level hoặc anonymous identity bị cấm.

36. Lookup cùng bốn owner như autocomplete, trong snapshot đọc; không acquire ngân sách SUGGEST vì submit đã tính một lượt.

37. Mỗi loại≤3, không áp Post filters, không AI, không nhập kết quả từ cache chưa lọc quyền.

38. Secondary entity results first page có chữ, mỗi loại≤3; không consume suggest budget lần2.

39. Numeric response, no DB business write. Continuation giữ order cũ; concurrency/rerank chưa chốt NOTE03, không claim snapshot tuyệt đối.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as SearchController
    participant S as EntitySuggestServiceImpl
    participant R as SearchRateLimiter
    participant U as UserQueryService
    participant G as GroupQueryService
    participant T as TopicQueryService
    C->>S: suggest(q,viewer)
    S->>U: currentSearchViewer(proof)
    S->>R: acquire(viewer,ip,SUGGEST)
    S->>U: suggestUsers(q,viewer,3)
    U-->>S: UserSuggestList
    S->>T: suggestActiveTags(q,3)
    T-->>S: TagSuggestList
    S->>T: suggestTopics(q,3)
    T-->>S: TopicSuggestList
    S->>G: suggestGroups(q,viewer,3)
    G-->>S: GroupSuggestList
    S-->>C:200 SuggestView
```

[![Sequence — server-suggest-sequence](diagrams/server-suggest-sequence.svg)](diagrams/server-suggest-sequence.svg)

<!-- sequence-steps:authored:start -->

1. q có ít nhất1 ký tự theo control, không tìm Post; login optional nhưng proof sai không tự Guest.

2. Xác minh current viewer trước xác định account/IP bucket; proof sai401, không downgrade Guest.

3. Guest30/account45 trong60s, atomic clock/sliding window; denied429 trước owner queries.

4. Khớp displayName/username substring/fuzzy/unaccent, chỉ ACTIVE đã xong bước3, lọc trước limit3.

5. BANNED user không tên gợi ý dù bài của họ vẫn có thể tìm.

6. Topic owner query tag của mình, chỉ ACTIVE, reactivation có lại, no AI.

7. Không xóa PostTag vì tag bị disable.

8. Theo tên, bỏ dấu/khác hoa thường/gõ sai nhẹ; fuzzy threshold chưa được nguồn chốt.

9. Không đòi đủ3 khi ít kết quả.

10. Group name only, current Public hoặc Private đã là member, không dựa description/system role. FeatureOFF vẫn lối vào.

11. Không trả Private rồi nhờ FE ẩn. Membership theo DR baseline Group.

12. Map4 lists, không AI, history hoặc Post title; secondary search gọi owner fanout không consume budget suggest thêm.

<!-- sequence-steps:authored:end -->

## 8. SC coverage và phần tái sử dụng

Bảng sau liệt kê đầy đủ các E của6 SC nguồn để kiểm kê phần phải chạy khi code. Đây là mapping source→contract và tài liệu cũ, không phải tuyên bố88 runtime cases đã pass. Terminal đầy đủ nằm tại source được link và bộ detail cũ; các NOTE được giữ nguyên. Các nhánh role/permission vẫn kiểm hiện tại, không lấy staff context từ báo cáo làm Search grant.

### SC-M06-001

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan gõ toan rồi ngừng gõ đủ 300 mili giây, chưa nhấn Enter/bấm tìm. | q=toan; không bộ lọc; history=[bayes, vat ly] | M2 | FR-M06-01.01, FR-M06-02.02, BR-M06-02, BR-M06-03 |
| M2 | SYSTEM | Hệ thống kiểm một lượt gợi ý theo tài khoản, ngân sách 45/60 giây tách biệt lượt gửi. Khớp display_name/username, tên Tag/Topic/Group ở bất kỳ vị trí, không phân biệt hoa/thường/dấu và chấp nhận sai nhẹ; chỉ tài khoản ACTIVE xong Bước 3, Tag hoạt động, nhóm Private của thành viên. Trả tối đa 3 mỗi loại theo độ giống, không title bài, không AI, chưa tìm bài và chưa ghi history. | U61: Nguyễn Văn Toàn/toan_nv, ACTIVE, hoàn tất Bước 3; Tag toan12 hoạt động; Topic Toán học; G61 Public CLB Toán 12; G62 Private Đội Toán, Lan không là thành viên; kết quả=Người dùng={U61}; Tag={#toan12}; Topic={Toán học}; Group={G61}; G62 bị loại với người ngoài; tối đa 3 mỗi loại, không bắt đủ 3; history không đổi; 0→1 lượt gợi ý, lượt gửi0 | END:SUCCESS | FR-M06-01.01, FR-M06-01.02, FR-M06-01.03, FR-M06-01.04, FR-M06-01.05, FR-M06-01.06, FR-M06-01.07, FR-M06-01.08, FR-M06-01.09, FR-M06-01.10, FR-M06-01.11, FR-M06-01.12, FR-M06-01.13, FR-M06-02.02, FR-M06-02.21, BR-M06-02, BR-M06-03, BR-M06-04, BR-M06-09, BR-M06-21, BR-M06-22, BR-M06-24, BR-M06-25 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | Gõ thêm trước 300 ms nên chuỗi cũ không được gợi ý | §5 suggestion/role/quota + server-suggest |
| E2 | Chuỗi chỉ một ký tự vẫn được gợi ý | §5 suggestion/role/quota + server-suggest |
| E3 | Người tìm nhập Nam | §5 suggestion/role/quota + server-suggest |
| E4 | Người tìm nhập duc_pv | §5 suggestion/role/quota + server-suggest |
| E5 | Người tìm nhập tóan | §5 suggestion/role/quota + server-suggest |
| E6 | Có 5 Tag hoạt động khớp, cần giới hạn 3 trong cùng loại | §5 suggestion/role/quota + server-suggest |
| E7 | Tên U61 khớp nhưng tài khoản BANNED | §5 suggestion/role/quota + server-suggest |
| E8 | Tên U61 khớp nhưng tài khoản DEACTIVATED | §5 suggestion/role/quota + server-suggest |
| E9 | Tên U61 khớp nhưng tài khoản DELETED | §5 suggestion/role/quota + server-suggest |
| E10 | Tên U61 khớp nhưng tài khoản ACTIVE nhưng chưa xong Bước 3 | §5 suggestion/role/quota + server-suggest |
| E11 | Tag toan12 đang vô hiệu hóa | §5 suggestion/role/quota + server-suggest |
| E12 | Tag toan12 đã được kích hoạt lại | §5 suggestion/role/quota + server-suggest |
| E13 | Lan đã là thành viên G62 Private | §5 suggestion/role/quota + server-suggest |
| E14 | Chuỗi chỉ có trong mô tả Group, không có trong tên | §5 suggestion/role/quota + server-suggest |
| E15 | AI tổng hoặc Search đang tắt hay dịch vụ AI đang lỗi | §5 suggestion/role/quota + server-suggest |
| E16 | Đã dùng 45 lượt gợi ý tài khoản trong 60 giây gần nhất | §5 suggestion/role/quota + server-suggest |
| E17 | Một lượt cũ ra khỏi cửa sổ nên yêu cầu mới được phép | §5 suggestion/role/quota + server-suggest |
| E18 | ACT-001 — Guest nhận gợi ý theo IP, không phải tài khoản. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 suggestion/role/quota + server-suggest |
| E19 | ACT-001 — Guest đã dùng 30 lượt gợi ý của IP trong 60 giây. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §5 suggestion/role/quota + server-suggest |
| E20 | ACT-003 — Mod/Admin tìm như User, không miễn ngân sách hoặc quyền Private. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 suggestion/role/quota + server-suggest |
### SC-M06-002

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan nhập toan và nhấn Enter hoặc bấm tìm. | q=toan; không lọc; sort chưa chọn nên Liên quan; history ban đầu=[bayes, vat ly] | M2 | FR-M06-02.01 |
| M2 | SYSTEM | Hệ thống nhận sự kiện gửi có chữ và cập nhật lịch sử trên trình duyệt; kiểm đúng một lượt gửi theo tài khoản trong 60 giây, không tính riêng phần bài/tên phụ. Hai cờ AI đang bật nên gửi chuỗi truy vấn qua M13 để tạo embedding.  | q=toan; User trước lượt có 0/20 lượt gửi, ngân sách gợi ý riêng45; history=[bayes, vat ly]→[toan, bayes, vat ly]; không lưu truy vấn/lịch sử trên máy chủ; timeout5 giây/lần, lỗi lần đầu đợi2 giây rồi retry đúng một lần | M3 | FR-M06-02.01, FR-M06-02.03, BR-M06-05, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-04.01, FR-M06-01.07, FR-M06-02.20, FR-M06-02.21, FR-M06-02.30, FR-M06-04.20, BR-M06-21, FR-M06-05.01, FR-M06-05.02, FR-M06-05.03, FR-M06-05.06, FR-M06-05.07, BR-M06-20 |
| M3 | ACT-006 | Dịch vụ AI trả embedding của truy vấn đã nhận. | Embedding E-Q601 của chuỗi toan; không phải danh sách bài đã xếp hạng. | M4 | FR-M13-04.01 |
| M4 | SYSTEM | Hệ thống dùng embedding để tìm theo ý nghĩa title/nội dung chữ; chỉ giữ bài được xem, áp các bộ lọc hiện hành và ràng buộc Top 120 theo liên quan trước sort, tính/xếp theo công thức. Bổ sung tên phụ đúng quyền tại EP-SEARCH-AUX, không đếm lượt gửi lần nữa; trả trang cuộn chung không tab, lô đầu tối đa 15 bài kèm đoạn trích 150 ký tự không tô sáng. Chỉ Guest có lựa chọn Tìm kiếm thông minh.  | D-POST: P603(0.76), P602(0.74), P601(0.72); 3/3 bài, mỗi body≤150 ký tự nên hiện nguyên không dấu…, không tô sáng; tên phụ D-AUX | END:SUCCESS | FR-M06-02.01, FR-M06-02.03, FR-M06-02.06, FR-M06-02.22, FR-M06-02.24, FR-M06-02.26, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.11, FR-M06-02.12, FR-M06-02.13, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-04.05, FR-M06-04.06, FR-M06-04.07, FR-M06-04.10, FR-M06-04.11, FR-M06-04.14, FR-M06-04.15, FR-M06-04.16, BR-M06-11, BR-M06-12, BR-M06-13, BR-M06-14, BR-M06-15, FR-M06-02.14, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.30, FR-M06-02.32, FR-M06-03.02, FR-M06-04.12, BR-M06-17, BR-M06-18, BR-M06-19, FR-M06-01.03, FR-M06-01.04, FR-M06-01.05, FR-M06-01.10, FR-M06-01.11, FR-M06-01.12, FR-M06-01.13, FR-M06-03.01, FR-M06-03.03, FR-M06-03.04, FR-M06-03.05, FR-M06-03.06, FR-M06-03.07, FR-M06-03.08, FR-M06-03.09, FR-M06-03.10, BR-M06-01, BR-M06-04, BR-M06-09, BR-M06-10, BR-M06-22, BR-M06-24, BR-M06-25 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | Người có phiên gửi khi AI tổng Tắt/Search Bật | §5 ranking/privacy/paging/quota + server-search |
| E2 | Người có phiên gửi khi AI tổng Bật/Search Tắt | §5 ranking/privacy/paging/quota + server-search |
| E3 | Người có phiên gửi khi cả hai Tắt | §5 ranking/privacy/paging/quota + server-search |
| E4 | Lần embedding đầu lỗi hoặc quá 5 giây, lần thứ hai thành công | §5 ranking/privacy/paging/quota + server-search |
| E5 | Cả hai lần embedding thất bại rồi truy vấn sau vẫn được tìm ngữ nghĩa | §5 ranking/privacy/paging/quota + server-search |
| E6 | Tìm full-text bằng chuỗi tiếng Việt không dấu nhiều từ | §5 ranking/privacy/paging/quota + server-search |
| E7 | Không có bài/tên khớp theo phương thức và quyền | §5 ranking/privacy/paging/quota + server-search |
| E8 | Lượt gửi thứ 21 của tài khoản trong 60 giây | §5 ranking/privacy/paging/quota + server-search |
| E9 | Gửi ô trống không bộ lọc | §5 ranking/privacy/paging/quota + server-search |
| E10 | Tác giả P603 ở HEAVY | §5 ranking/privacy/paging/quota + server-search |
| E11 | Tác giả P602 BANNED | §5 ranking/privacy/paging/quota + server-search |
| E12 | Mọi ứng viên cùng điểm tương tác thô | §5 ranking/privacy/paging/quota + server-search |
| E13 | Điểm cuối bằng nhau, khác liên quan | §5 ranking/privacy/paging/quota + server-search |
| E14 | Điểm cuối và liên quan bằng nhau | §5 ranking/privacy/paging/quota + server-search |
| E15 | Bài Nháp/Chờ duyệt/Tự ẩn/Đã xóa/Bị Mod ẩn hoặc tác giả DEACTIVATED/DELETED | §5 ranking/privacy/paging/quota + server-search |
| E16 | Nhóm Public vừa đổi Private, người tìm không là thành viên | §5 ranking/privacy/paging/quota + server-search |
| E17 | Người tìm đã là thành viên nhóm Private | §5 ranking/privacy/paging/quota + server-search |
| E18 | Body 120 ký tự | §5 ranking/privacy/paging/quota + server-search |
| E19 | Ký tự150 nằm giữa một từ | §5 ranking/privacy/paging/quota + server-search |
| E20 | Bài chỉ có poll, không body | §5 ranking/privacy/paging/quota + server-search |
| E21 | Tên phụ bị loại theo trạng thái nhưng kết quả bài hợp lệ vẫn được trả | §5 ranking/privacy/paging/quota + server-search |
| E22 | Tập có chữ đủ 120 ứng viên, người tìm cuộn đến trần rồi cuộn tiếp | §5 ranking/privacy/paging/quota + server-search |
| E23 | Kết quả ít hơn120, lô cuối chỉ có phần còn lại | §5 ranking/privacy/paging/quota + server-search |
| E24 | Gửi truy vấn mới thứ 11 trong history có 10 mục | §5 ranking/privacy/paging/quota + server-search |
| E25 | Gửi lại nguyên chuỗi đã có trong history | §5 ranking/privacy/paging/quota + server-search |
| E26 | ACT-001 — Guest gửi truy vấn có chữ khi cả hai AI Bật. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E27 | ACT-001 — Guest gửi truy vấn có chữ khi AI tổng/Search có ít nhất một cờ Tắt. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E28 | ACT-001 — Guest bấm Tìm kiếm thông minh saukhi đã có kết quả full-text, kể cả AI tắt. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E29 | ACT-001 — Guest gửi lần thứ 11 của cùng IP trong 60 giây. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E30 | ACT-003 — Mod/Admin tìm như User, không miễn ngân sách hoặc quyền Private. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E31 | ACT-003 — Mod/Admin không là thành viên Private, không có quyền tìm vượt Private. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
### SC-M06-003

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn bộ lọc Topic=Toán học trên trang kết quả. | q=toan giữ nguyên; Topic=Toán học; Tag/thời gian/Following không áp | M2 | FR-M06-04.01 |
| M2 | SYSTEM | Hệ thống cập nhật lịch sử cho sự kiện gửi có chữ, kiểm đúng một lượt gửi; tìm full-text bỏ dấu ở hai phía trên title/nội dung chữ, có ít nhất một từ khớp. Kiểm quyền/bộ lọc, Top 120-trước-sort, công thức Liên quan/HEAVY; tìm tên phụ không AI với tối đa 3 mỗi loại, đúng quyền và không chịu lọc bài. Trả một trang không tab, tối đa 15 bài/lô, đoạn trích theo BR18 và nhãn BANNED khi có tên tác giả. Đây là lượt gửi do đổi Topic: kiểm ngân sách đúng một lần, tính lại kết quả bài theo điều kiện mới; không chỉ lọc lô 15 bài đang thấy trên máy. | q=toan; User theo tài khoản, một lượt gửi trong hạn 20/60 giây; toan đã ở đầu, vẫn một mục; không ghi tên bộ lọc vào history; q=toan: chỉ P601 có ít nhất một từ truy vấn trong title/body; P601 liên quan1, tương tác chuẩn hóa0 (chỉ một ứng viên), điểm cuối0.8; 1/1 bài; tên phụ D-AUX; bộ lọc Toán học chỉ áp bài, các tên D-AUX giữ theo q/quyền | END:SUCCESS | FR-M06-02.04, FR-M06-02.05, FR-M06-02.06, FR-M06-02.23, FR-M06-02.26, FR-M06-02.27, BR-M06-06, BR-M06-07, BR-M06-08, BR-M06-13, BR-M06-23, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.11, FR-M06-02.12, FR-M06-02.13, FR-M06-02.28, FR-M06-02.29, FR-M06-04.05, FR-M06-04.06, FR-M06-04.07, FR-M06-04.10, FR-M06-04.11, FR-M06-04.14, FR-M06-04.15, FR-M06-04.16, BR-M06-11, BR-M06-12, BR-M06-14, BR-M06-15, FR-M06-02.14, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.30, FR-M06-02.32, FR-M06-03.02, FR-M06-04.12, BR-M06-17, BR-M06-18, BR-M06-19, FR-M06-01.03, FR-M06-01.04, FR-M06-01.05, FR-M06-01.10, FR-M06-01.11, FR-M06-01.12, FR-M06-01.13, FR-M06-03.01, FR-M06-03.03, FR-M06-03.04, FR-M06-03.05, FR-M06-03.06, FR-M06-03.07, FR-M06-03.08, FR-M06-03.09, FR-M06-03.10, BR-M06-01, BR-M06-04, BR-M06-09, BR-M06-10, BR-M06-22, BR-M06-24, BR-M06-25, FR-M06-05.01, FR-M06-05.02, FR-M06-05.03, FR-M06-05.06, FR-M06-05.07, BR-M06-20, FR-M06-01.07, FR-M06-02.20, FR-M06-02.21, FR-M06-04.20, BR-M06-21 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | Chọn Tag đạo_hàm | §5 ranking/privacy/paging/quota + server-search |
| E2 | Chọn Mới nhất cho truy vấn có chữ | §5 ranking/privacy/paging/quota + server-search |
| E3 | Chọn Nhiều upvote nhất cho truy vấn có chữ | §5 ranking/privacy/paging/quota + server-search |
| E4 | Chọn khoảng thời gian Hôm nay | §5 ranking/privacy/paging/quota + server-search |
| E5 | Chọn khoảng thời gian Tuần này | §5 ranking/privacy/paging/quota + server-search |
| E6 | Chọn khoảng thời gian Tháng này | §5 ranking/privacy/paging/quota + server-search |
| E7 | Chọn khoảng thời gian Tất cả | §5 ranking/privacy/paging/quota + server-search |
| E8 | Nhiều bộ lọc kết hợp AND, thay giá trị cùng loại thay vì chọn hai giá trị | §5 ranking/privacy/paging/quota + server-search |
| E9 | Chọn một Topic mới thay Topic đang lọc | §5 ranking/privacy/paging/quota + server-search |
| E10 | User bật chỉ nội dung đang theo dõi | §5 ranking/privacy/paging/quota + server-search |
| E11 | User bật Following nhưng chưa theo dõi người dùng/Topic nào | §5 ranking/privacy/paging/quota + server-search |
| E12 | Lượt đổi bộ lọc/sort thứ 21 trong 60 giây của tài khoản | §5 ranking/privacy/paging/quota + server-search |
| E13 | Cả hai cờ AI bật ở lần đổi lọc với truy vấn có chữ | §5 ranking/privacy/paging/quota + server-search |
| E14 | Embedding lỗi khi thực hiện lượt đổi bộ lọc có chữ | §5 ranking/privacy/paging/quota + server-search |
| E15 | Mở xem các bài của Topic với truy vấn rỗng | §5 ranking/privacy/paging/quota + server-search |
| E16 | Mở xem các bài của Tag với truy vấn rỗng | §5 ranking/privacy/paging/quota + server-search |
| E17 | Xem Topic rỗng có lọc, tải hết130 bài vượt120 | §5 ranking/privacy/paging/quota + server-search |
| E18 | Rỗng có lọc đổi sang Nhiều upvote nhất | §5 ranking/privacy/paging/quota + server-search |
| E19 | Xóa hết bộ lọc trong khi ô tìm rỗng | §5 ranking/privacy/paging/quota + server-search |
| E20 | Từ trang Topic rỗng nhập chữ và gửi, trở lại giới hạn có chữ | §5 ranking/privacy/paging/quota + server-search |
| E21 | Có chữ, chọn Upvote vẫn chỉ xếp lại Top 120 theo liên quan | §5 ranking/privacy/paging/quota + server-search |
| E22 | Hòa upvote dùng thời điểm đăng sau | §5 ranking/privacy/paging/quota + server-search |
| E23 | ACT-001 — Guest dùng bộ lọc chung và sort theo quyền công khai. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E24 | ACT-001 — Guest bấm chỉ nội dung đang theo dõi. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E25 | ACT-001 — Guest đổi sort là lượt gửi thứ 11 trong 60 giây. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
| E26 | ACT-003 — Mod/Admin tìm như User, không miễn ngân sách hoặc quyền Private. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện mục 4. | §5 ranking/privacy/paging/quota + server-search |
### SC-M06-004

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest đặt con trỏ vào ô tìm kiếm để xem các truy vấn gần đây. | Trình duyệt A; history=D-H10 | M2 | FR-M06-05.04 |
| M2 | SYSTEM | Hệ thống đọc/hiện tối đa 10 chuỗi lịch sử ở trình duyệt này, gần nhất trước; không tìm bài/tên hoặc tự gửi truy vấn khi mới focus, không truy xuất lịch sử tài khoản từ máy chủ. | ['bayes', 'phuong trinh bac hai', 'toan', 'vat ly', 'tieng anh', 'hoa hoc', 'hinh hoc', 'lap trinh', 'lich su', 'huong nghiep']; 0 lượt gửi/gợi ý vì chưa gõ hoặc chọn truy vấn | END:SUCCESS | FR-M06-05.02, FR-M06-05.04, FR-M06-05.08, BR-M06-20 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | Chưa có lịch sử hoặc đã xóa/logout trên trình duyệt này | §3 history + §5 local/submit + client sequence |
| E2 | Hai người lần lượt dùng chung trình duyệt mà chưa đăng xuất/xóa lịch sử | §3 history + §5 local/submit + client sequence |
| E3 | ACT-002 — User có phiên thao tác cùng history trình duyệt, Mod/Admin kế thừa quyền. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện mục 4. | §3 history + §5 local/submit + client sequence |
### SC-M06-005

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn mục toan từ lịch sử đang hiển thị. | Trình duyệt A; D-H10; q=toan ở vị trí3; bộ lọc hiện tại không áp | M2 | FR-M06-05.08 |
| M2 | SYSTEM | Hệ thống nhận sự kiện gửi có chữ và cập nhật lịch sử trên trình duyệt; kiểm đúng một lượt gửi theo tài khoản trong 60 giây, không tính riêng phần bài/tên phụ. Hai cờ AI đang bật nên gửi chuỗi truy vấn qua M13 để tạo embedding.  | q=toan; User trước lượt có 0/20 lượt gửi, ngân sách gợi ý riêng45; history=D-H10→D-HREUSE; toan lên đầu, vẫn10 mục; không lưu truy vấn/lịch sử trên máy chủ; timeout5 giây/lần, lỗi lần đầu đợi2 giây rồi retry đúng một lần | M3 | FR-M06-02.01, FR-M06-02.03, BR-M06-05, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-04.01, FR-M06-01.07, FR-M06-02.20, FR-M06-02.21, FR-M06-02.30, FR-M06-04.20, BR-M06-21, FR-M06-05.01, FR-M06-05.02, FR-M06-05.03, FR-M06-05.06, FR-M06-05.07, BR-M06-20 |
| M3 | ACT-006 | Dịch vụ AI trả embedding của truy vấn đã nhận. | Embedding E-Q601 của chuỗi toan; không phải danh sách bài đã xếp hạng. | M4 | FR-M13-04.01 |
| M4 | SYSTEM | Hệ thống dùng embedding để tìm theo ý nghĩa title/nội dung chữ; chỉ giữ bài được xem, áp các bộ lọc hiện hành và ràng buộc Top 120 theo liên quan trước sort, tính/xếp theo công thức. Bổ sung tên phụ đúng quyền tại EP-SEARCH-AUX, không đếm lượt gửi lần nữa; trả trang cuộn chung không tab, lô đầu tối đa 15 bài kèm đoạn trích 150 ký tự không tô sáng. Chỉ Guest có lựa chọn Tìm kiếm thông minh. Đây là gửi ngay từ mục đã chọn, không chỉ điền ô và không bắt nhấn Enter thêm. | D-POST: P603(0.76), P602(0.74), P601(0.72); 3/3 bài, mỗi body≤150 ký tự nên hiện nguyên không dấu…, không tô sáng; tên phụ D-AUX | END:SUCCESS | FR-M06-02.01, FR-M06-02.03, FR-M06-02.06, FR-M06-02.22, FR-M06-02.24, FR-M06-02.26, FR-M06-02.07, FR-M06-02.08, FR-M06-02.09, FR-M06-02.10, FR-M06-02.11, FR-M06-02.12, FR-M06-02.13, FR-M06-02.27, FR-M06-02.28, FR-M06-02.29, FR-M06-04.05, FR-M06-04.06, FR-M06-04.07, FR-M06-04.10, FR-M06-04.11, FR-M06-04.14, FR-M06-04.15, FR-M06-04.16, BR-M06-11, BR-M06-12, BR-M06-13, BR-M06-14, BR-M06-15, FR-M06-02.14, FR-M06-02.15, FR-M06-02.16, FR-M06-02.17, FR-M06-02.18, FR-M06-02.19, FR-M06-02.30, FR-M06-02.32, FR-M06-03.02, FR-M06-04.12, BR-M06-17, BR-M06-18, BR-M06-19, FR-M06-01.03, FR-M06-01.04, FR-M06-01.05, FR-M06-01.10, FR-M06-01.11, FR-M06-01.12, FR-M06-01.13, FR-M06-03.01, FR-M06-03.03, FR-M06-03.04, FR-M06-03.05, FR-M06-03.06, FR-M06-03.07, FR-M06-03.08, FR-M06-03.09, FR-M06-03.10, BR-M06-01, BR-M06-04, BR-M06-09, BR-M06-10, BR-M06-22, BR-M06-24, BR-M06-25 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | Chọn history tạo lượt gửi thứ 21 của tài khoản trong 60 giây | §3 history + §5 local/submit + client sequence |
| E2 | AI tổng hoặc Search tắt khi dùng lại history | §3 history + §5 local/submit + client sequence |
| E3 | Embedding lỗi hai lần khi dùng lại history | §3 history + §5 local/submit + client sequence |
| E4 | Quyền/thực thể đã thay đổi từ lần lưu chuỗi cũ | §3 history + §5 local/submit + client sequence |
| E5 | ACT-001 — Guest chọn truy vấn history vẫn gửi ngay bằng full-text. Actor khởi tạo ACT-001; END:SUCCESS; dùng hậu điều kiện mục 4. | §3 history + §5 local/submit + client sequence |
| E6 | ACT-001 — Guest chọn history thành lượt gửi thứ 11 theo IP. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện mục 4. | §3 history + §5 local/submit + client sequence |
| E7 | ACT-003 — Mod/Admin tìm như User, không miễn ngân sách hoặc quyền Private. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện mục 4. | §3 history + §5 local/submit + client sequence |
### SC-M06-006

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest bấm xóa lịch sử tìm kiếm. | Trình duyệt A.history=D-H10; trình duyệt B.history=[bayes] | M2 | FR-M06-05.05 |
| M2 | SYSTEM | Hệ thống xóa toàn bộ history tìm kiếm của trình duyệt A, trả danh sách lịch sử rỗng; không tạo yêu cầu tìm hoặc xóa lịch sử tài khoản/thiết bị khác, không thêm hộp xác nhận chưa có nguồn. | A.history=[]; B.history=[bayes] giữ nguyên | END:SUCCESS | FR-M06-05.02, FR-M06-05.05, FR-M06-05.09, BR-M06-20 |

| E | Điều kiện nguồn | Địa chỉ contract |
|---|---|---|
| E1 | ACT-002 — User có phiên thao tác cùng history trình duyệt, Mod/Admin kế thừa quyền. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện mục 4. | §3 history + §5 local/submit + client sequence |

## 9. Nghiệm thu bổ sung khi triển khai

| IMP | Trigger | Expected |
|---|---|---|
| 01 | Raw relevance Top120 có nhiều Private nonmember | Không lộ, không truncate raw trước current eligibility; NOTE01 business filter riêng |
| 02 | Đúng120 ứng viên rồi scroll lần9 | Không request tiếp, hiện end-cap dù không có ứng viên thứ121 |
| 03 | q rỗng Topic có130 bài |15×8+10, noAI/no cap/endcap |
| 04 | Guest flagsON, User flagsOFF/failed | Guest text; User fallback text riêng request; suggestion không AI |
| 05 | Provider timeout2attempts |5+2+5s, no DB connection held, no query log/AiDecisionLog |
| 06 | Normalization rawscore equal |norm0, công thức/tie đúng, no NaN |
| 07 | HEAVY relevance vs newest/top/feed | Chỉ relevance×.5, warning không public, feed không penalty |
| 08 | Staff nonmember Private/GroupOFF | Search không vượt Private, listing OFF còn, detail gate riêng |
| 09 | Anonymous followed author vs Topic | Author-follow không match anonymous, Topic match; Private rule Search riêng |
| 10 | Suggest partial inactive/account notsetup | Lọc trước limit3 đúng từng owner, tên group không description |
| 11 | 45suggest/20submit account và30/10 Guest | Bucket độc lập, atomic window, scroll valid exempt, ADMIN không exempt |
| 12 | Forged/expired/different-input cursor |400/409, không quota bypass hoặc auto first submit |
| 13 | History429/emptyresult/duplicate11th/logout | Original string local10, exact duplicate move, no server history, clear-all |
| 14 | History chọn lại khi filter cũ khác | Submit query ngay, không áp filter cũ; current permissions |
| 15 | Excerpt body120/word146–151/poll-only | Nguyên120;145+ellipsis;null, không tìm poll/tệp |
| 16 | Upvote thay đổi khi browse TOP và revoked giữa trang | NOTE03 cần strategy đã review, không claim keyset động tự đủ |
| 17 | Source filter vs120 khác tập, case/space history | NOTE01/02 phải có quyết định, không đóng bằng implementation guess |

## 10. Quyết định mở và QA

- DR-SEARCH-CANDIDATE-FILTER: NOTE-M06-01, thứ tự business filters/Top120.
- DR-SEARCH-HISTORY-EQUALITY: NOTE-M06-02, case/space/dấu; giữ exact original examples, không trim/dedup rộng.
- DR-SEARCH-CURSOR-CONSISTENCY: NOTE-M06-03, snapshot/order/tie/dynamic TOP/current permissions/TTL/replay.
- DR-GROUP-MEMBERSHIP-LIFECYCLE: current-membership consumer cần cùng baseline Group, không thêm foreign repository.
- Phụ thuộc Post embedding current-version contract; không tạo embedding Post trong Search, không sửa schema vector hoặc bịa Feed personalization.

Đã render và tự review kỹ thuật; user review pending. Các contract mới cần dùng cùng bộ cũ, ưu tiên ADR003 numeric envelope/ownership. Chưa sửa nguồn/thiết kế Gemini, chưa runtime hoặc chứng nhận bộ search cũ hoàn tất ADR.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M06.md` | 63606046efb11356276a2c9180f53cadad76f83e2e86502ed00341d915e0b084 |
| `docs/specs/us/US-M06.md` | fe6da469384e411674a9eb75059e209a09c5385bb25cd3ad8a89991796842178 |
| `docs/specs/scenarios/M06/SC-M06.md` | 7f7f1add4625fead788b0cb4310afb735763f5d6d046cb47d7799b9a917f4413 |
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `docs/specs/fr/FR-M14.md` | 2dd6163664e86a1ebf9406a463764c2c592490ac0134acabf6df6b1383109e5c |
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/frontend/src/features/discovery/routes.tsx` | 094fb56a2ff1803b3a3bb831deef960a3737a7f20807198db1b4b74638177cdd |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `.agents/.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_common/detail.md` | 64dbd046ba0652e5e6be85d6677d68a0f6b8a9b819c9df0eef3a075e21fade91 |
| `.agents/.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_autocomplete/detail.md` | 94303398a3c0673efe8105ded5594bae48b829a528cc37655594805a5074f4e2 |
| `.agents/.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_query-search/detail.md` | e5f5c398c60dfcaffd6cd0d0e5608b6058811b3426ce7101f3e6f65057dcb881 |
| `.agents/.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_filter-browse/detail.md` | 44abfd2bf9d64501c81960e1ec3d23160420bd0bbd63988ccda5165c89068d71 |
| `.agents/.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_search-history/detail.md` | edb355b6f7d0dce254f8538b94b6041d2f632c02e6cfa01ae7dfb23d9a1ca066 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `.agents/.gpt/system_analysis/output/class-design/post/embedding-job/design.md` | dd7cb986e4b0e1abbb48f009ae218b021bfbb31b342cc10e7e098d2867a9c295 |

<!-- discovery-qa:completed -->

### Kết quả tự kiểm tra 07/12/2026

- 2 class và 3 sequence/5 SVG render/check đạt, nền trắng; đã xem preview trên nền tối.
- 3 authored sequence check đạt, số bước khớp message1..N.
- Local links/source SHA/method calls đối chiếu lớp đạt; không có link hỏng, hash drift hoặc method thiếu trong sơ đồ được khai báo.
- 88 nhánh E được kiểm kê cho bộ tái sử dụng; không phải chứng nhận bộ cũ hoặc runtime pass.
- 17 IMP cases dự kiến; user review pending và các quyết định nguồn/contract còn mở. Không application code hoặc runtime test.
