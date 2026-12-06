<!-- [Vietnamese Doc] Tài liệu phân tích và thiết kế lớp cho M06-03 — Duyệt bài theo bộ lọc / Trang Chủ đề–Tag. -->

# M06-03 — Phân tích & Thiết kế lớp: Duyệt bài theo bộ lọc / Trang Chủ đề–Tag

> **Phần dùng chung:** Hợp đồng khung `SCR-M06-02`, điều kiện `VisiblePostSql`, `FollowingScopeSql.forSearch()`, `PostCardAssembler`, bộ giới hạn `InMemoryRateLimiter` và cơ chế thử lại `apiFetch` dùng chung tại [M06_common/detail.md](../M06_common/detail.md).

## Cơ sở nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Phần trích dẫn | Trạng thái nguồn |
|---|---|---|
| `docs/specs/fr/FR-M06.md` (v1.5) | `FR-M06-04.01`..`04.21`, `BR-M06-15`, `BR-M06-17`, `BR-M06-19`, `BR-M06-21` | **Đã chốt** |
| `docs/specs/fr/FR-M05.md` | `FR-M05-09.02` (Tag bị vô hiệu hóa không xuất hiện trong bộ lọc/tìm kiếm) | **Đã chốt** |
| `docs/specs/us/US-M06.md` (skill 2.3) | `UC-M06-004`, `UC-M06-002`, `UC-M06-006`, `UC-M06-008` | **Chờ duyệt** |
| `docs/specs/scenarios/M06/SC-M06.md` (skill 1.5) | `SC-M06-003` nhánh `q` rỗng (E15–E20, E23–E26), `NOTE-M06-03` | **Đang soạn** |
| `ARCH-001-kien-truc-va-skeleton.md` (v0.5) | §5.10 (`topic`), §5.12 (`interaction` — follow topic), §5.16 (`discovery`) | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| `DB-M03`, `DB-M04`, `DB-M05`, `DB-M06`, `DB-M07`, `DB-M11`, `DB-M12` (v1.0) | `posts`, `topics`, `tags`, `post_topics`, `post_tags`, `follows`, `upvotes`, `comments` | **Đã chốt** |
| `screen-inventory.md` (v1.1), `UI-KIT.md` (v1.2), artboard `SCR-M06-02--long` | Trang Chủ đề (`Toán học`, `46 người theo dõi`, `Đang theo dõi`, chỉ 2 tùy chọn sort, tải thêm không giới hạn) | **Đã chốt** |

---

## 1. Phân tích bài toán

### 1.1 Phạm vi, tác nhân và ranh giới biến thể

- **Tác nhân:** `ACT-001` (Guest — duyệt bài công khai theo Chủ đề/Tag/Thời gian; bấm `"Chỉ nội dung đang theo dõi"` mở `GuestLoginPromptPopover`; bấm `TopicFollowButton` chuyển luồng đăng nhập), `ACT-002` (User — đầy đủ bộ lọc và theo dõi/bỏ theo dõi Chủ đề), `ACT-003` (Mod, Admin — kết quả duyệt và hạn mức **y hệt** User).
- **Điểm vào:**
  1. Bấm vào một Chủ đề hoặc Tag trên thẻ bài viết, chi tiết bài (`SCR-M03-02`), bảng tin hoặc gợi ý `SCR-M06-01` → `/search?topic={id}` hoặc `/search?tag={name}`.
  2. Chọn ít nhất 1 bộ lọc (`topicId`, `tag`, `time`, `following`) trên `SCR-M06-02` khi ô tìm kiếm đang trống (`q=""`).
- **Khác biệt thiết kế so với `M06_query-search` (`FR-M06-04.15`..`04.18`):**
  - Truy vấn từ khóa rỗng (`q.trim() === ""`) nên **không gọi AI**, **không trả kết quả phụ** (`SecondaryResultsCard` ẩn).
  - **Không có tùy chọn sắp xếp `Liên quan`:** hộp Sắp xếp chỉ còn `Mới nhất` (mặc định) và `Nhiều upvote nhất`. Do đó **không** áp dụng giảm hạng `HEAVY ×0,5` (`BR-M06-14`).
  - **Không giới hạn trần 120 bài (`FR-M06-04.17`, `SC-M06-003` E17):** phân trang bằng keyset cursor liên tục 15 bài/lượt cho tới khi hết toàn bộ bài khớp (ví dụ 130 bài tải hết qua 9 lượt, không bao giờ hiện dòng `end-cap`).
  - **Không hiển thị công tắc `"Tìm kiếm thông minh"`** cho Guest và **không ghi lịch sử** vào `localStorage` (`BR-M06-20`).
  - Khi lọc theo **đúng 1 Chủ đề** (`topicId != null`, `q` rỗng): hiển thị `TopicHeaderBar` gồm tên Chủ đề, số người theo dõi (`"{n} người theo dõi"`) và nút `TopicFollowButton` (`Theo dõi` / `Đang theo dõi`) gọi qua ranh giới module `interaction` (M07).
- **Chuyển trạng thái ra khỏi biến thể:**
  - Bấm `"Xóa bộ lọc"` khi `q` đang rỗng → chuyển ngay về trạng thái `SCR-M06-02--idle` (không gọi API).
  - Nhập từ khóa có chữ vào `SearchBox` và nhấn Enter → chuyển sang biến thể [M06_query-search](../M06_query-search/analysis-design.md).

### 1.2 Bảng truy vết Kịch bản — Màn hình — Thao tác logic

| Bước SC / Luật | Màn hình & Trạng thái | Control vào / ra / gửi | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M06-003` E15–E16 | `SCR-M06-02--long` / `--default` | `topicHeaderBar` (`out`), `sortSelect` (`in`/`out`), `postFeedList` (`out`) | `A07_openFilterBrowse(filters)` (client) → đồng bộ URL (không `q`), giới hạn tùy chọn `sortSelect` còn `Mới nhất` (mặc định) & `Nhiều upvote nhất`, gọi `S09_browsePostsByFilters(filters, sort, cursor=null, viewerId, clientIp)` (server) → đọc `VisiblePostSql` + bộ lọc, trả trang 1 (15 bài) + `activeTopic` nếu lọc đúng 1 Topic |
| `SC-M06-003` E17 | `SCR-M06-02--long` | `feedListSentinel` (`sub`), `loadMoreSpinner` (`out`) | `S10_loadNextFilterPage(filters, sort, keysetCursor, viewerId)` (server) → bỏ qua `InMemoryRateLimiter`, truy vấn tiếp 15 bài bằng keyset cursor `(published_at DESC, id DESC)` hoặc `(upvote_count DESC, published_at DESC, id DESC)`, **không** giới hạn 120 bài (`capped = false`) |
| `SC-M06-003` E18 | `SCR-M06-02--idle` | `clearFiltersBtn` (`sub`), `idleHintText` (`out`) | `A08_clearFiltersWhenQueryEmpty()` (client) → xóa toàn bộ query params về `/search`, dừng gọi API và hiện `SCR-M06-02--idle` |
| `SC-M06-003` E19 | `SCR-M06-02--no-result` | `tagSelect` (`in`), `emptyState` (`out`) | `S11_filterActiveTagOnly(tagName)` (server) → danh sách Tag bộ lọc chỉ chứa Tag `ACTIVE`; nếu truy cập trực tiếp URL chứa Tag `DISABLED` hoặc bộ lọc không khớp bài nào → trả danh sách rỗng và hiện `EmptyState` |
| `SC-M06-003` E20 | `SCR-M06-02--error` | `retryButton` (`sub`) | `S08_checkSearchRateLimit(viewerId, clientIp)` (server) → mở trang Chủ đề/Tag, đổi lọc hoặc đổi sort (`cursor == null`) đều tính 1 lượt vào hạn mức tìm kiếm (Guest 10/60s, User 20/60s); vượt ngưỡng trả `429 RATE_LIMITED` |
| `SC-M06-003` E24 | `SCR-M06-02--guest-prompt` | `followingCheckbox` (`sub`), `guestPromptPopover` (`out`) | `A05_openGuestLoginPrompt('following')` (client) → Guest bấm checkbox Following mở `GuestLoginPromptPopover`, giữ OFF |
| `SCR-M06-02--long` (M07 boundary) | `SCR-M06-02--long` | `topicFollowButton` (`sub`), `followerCountText` (`out`) | `A09_toggleTopicFollow(topicId)` (client) → Guest chuyển `/login?next=...`; User gọi `POST/DELETE /api/v1/topics/{id}/follow` (`FollowController` → `FollowService`) rồi cập nhật trạng thái `following` và `followerCount` |

### 1.3 Danh sách lớp phân tích tham gia biến thể

| Lớp phân tích | Stereotype | Vai trò trong biến thể M06-03 |
|---|---|---|
| `SearchResultBoundary` | `<<boundary>>` | Hiển thị `TopicHeaderBar` (khi lọc 1 Chủ đề), Select Sắp xếp 2 lựa chọn, cột bộ lọc và `FeedList` cuộn vô hạn không trần 120 |
| `GuestLoginPromptBoundary` | `<<boundary>>` | Popover mời đăng nhập khi Guest bấm `"Chỉ nội dung đang theo dõi"` |
| `Post` | `<<entity M03>>` | Thực thể bài viết được lọc qua `VisiblePostSql` và sắp xếp trực tiếp theo `publishedAt` hoặc `upvoteCount` (không tính `relevanceScore` / `PostSearchStat`) |
| `Topic`, `Tag` | `<<entity M05>>` | Tiêu chí lọc chính và dữ liệu hiển thị tiêu đề `TopicHeaderBar` |
| `Follow` | `<<entity M07>>` | Vừa dùng chỉ đọc cho `FollowingScopeSql.forSearch()` + đếm `followerCount`, vừa là thực thể ghi ở ranh giới M07 khi bấm `TopicFollowButton` |
| `Group`, `GroupMember`, `User`, `Upvote`, `Comment` | `<<entity M11/M01/M12/M04>>` | Tham gia điều kiện `VisiblePostSql`, tính tổng upvote/comment trên thẻ bài và sắp xếp `TOP` |
| `SearchRateBudget` | `<<transient>>` | Bộ đếm cửa sổ trượt 60s cho mỗi lượt mở trang / đổi lọc / đổi sort (`cursor == null`) |

### 1.4 Biểu đồ lớp phân tích

Biến thể M06-03 dùng tập con không chứa `ConfigSwitch` và `PostSearchStat` của sơ đồ lớp phân tích chuẩn tại [M06_common/detail.md §4](../M06_common/detail.md#4-sơ-đồ-lớp-phân-tích-chuẩn-dùng-chung-cho-4-biến-thể):

![Sơ đồ lớp phân tích chuẩn cho M06 (M06-03 không dùng ConfigSwitch và không tính PostSearchStat)](../M06_common/diagrams/m06-00-analysis-classes.svg)

---

## 2. Thiết kế kiến trúc lớp (Client & Server)

### 2.1 Kiến trúc phía Client

#### Bảng 2.1a — Các control hiển thị trên giao diện (`SCR-M06-02--long` & chế độ lọc rỗng từ khóa)

| Control giao diện | Component UI-KIT | Sự kiện | Dữ liệu hiển thị | Hành vi xử lý |
|---|---|---|---|---|
| Đầu trang Chủ đề (chỉ khi lọc 1 Topic & `q` rỗng) | `TopicHeaderBar` + `TopicFollowButton` | `onToggle` | Nhãn trên `"Chủ đề"`, `<h1>{topic.name}</h1>`, `"{followerCount} người theo dõi"`, nút `Theo dõi` / `Đang theo dõi` (`aria-pressed`) | Guest bấm → chuyển `/login?next={currentUrl}`; User bấm → gọi `POST/DELETE /api/v1/topics/{id}/follow` và cập nhật `following` + `followerCount` |
| Đầu trang Tag / Nhiều bộ lọc | `<h1>` trong `SearchPage` | — | `"Tag #{tag}"` (khi chỉ lọc 1 Tag) hoặc `"Bài viết đã lọc"` | Không hiển thị nút Theo dõi và không hiển thị công tắc `"Tìm kiếm thông minh"` |
| Hộp chọn Sắp xếp (2 lựa chọn) | `Select` (`id="sap-xep"`) | `onChange` | **Chỉ 2 lựa chọn:** `Mới nhất` (mặc định) và `Nhiều upvote nhất` (ẩn `Liên quan`) | Đổi giá trị cập nhật URL `sort=NEWEST|TOP` và gửi truy vấn mới (`cursor = null`) |
| Danh sách bài viết vô hạn | `FeedList` + `PostCard` | `IntersectionObserver` (`onReachEnd`) | 15 bài/lượt, thanh chỉ báo `"Đang tải thêm…"` khi kéo trang tiếp; **không** hiện dòng `end-cap` | Tải liên tục cho đến khi `nextCursor === null` |
| Cột bộ lọc bên phải | `SearchFilterPanel` | `onChange`, `onGuestFollowingClick`, `onClearAll` | `Select` Chủ đề, `Select` Tag (`ACTIVE`), `Select` Thời gian, `Checkbox` `"Chỉ nội dung đang theo dõi"`, nút `"Xóa bộ lọc"` | Bấm `"Xóa bộ lọc"` khi `q` rỗng → điều hướng `/search` (`idle`, không gọi API) |

#### Bảng 2.1b — Trạng thái ẩn và vòng đời phía Client

| Tên trạng thái ẩn | Kiểu dữ liệu | Chủ sở hữu | Nguồn khởi tạo | Quy tắc cập nhật & Reset |
|---|---|---|---|---|
| `isFilterBrowseMode` | `boolean` (derived) | `SearchPage` | `normalizedQ === "" && hasAnyFilter` | Quyết định ẩn `SecondaryResultsCard`, ẩn Switch `"Tìm kiếm thông minh"`, thu hẹp `sortOptions` còn `NEWEST`/`TOP` |
| `effectiveSort` | `'NEWEST' \| 'TOP'` (derived) | `SearchPage` | Nếu URL `sort === 'TOP'` thì `'TOP'`, ngược lại ép `'NEWEST'` | Tránh gửi `sort=RELEVANCE` khi người dùng xóa `q` hoặc chuyển từ tìm từ khóa sang duyệt bộ lọc |
| `infiniteBrowseCache` (`['discovery','posts', browseParams, viewerKey]`) | `UseInfiniteQueryResult<SearchResponse, ApiError>` | React Query (`useSearchPosts`) | `enabled: isFilterBrowseMode` | Lưu chuỗi keyset `pageParam = nextCursor`; `retry: false` với `429`; `meta: { handledCodes: ['RATE_LIMITED'] }` |
| `topicFollowMutation` | `UseMutationResult<void, ApiError, boolean>` | `TopicFollowButton` (`features/interaction`) | Gắn theo `activeTopic.id` | Khóa nút (`isPending`) khi đang gửi `POST/DELETE /api/v1/topics/{id}/follow`; thành công cập nhật cache `activeTopic` (`following`, `followerCount ± 1`) |

### 2.2 Kiến trúc phía Server (`vn.ishare.discovery` + ranh giới `vn.ishare.interaction`)

| Tầng | Lớp / Giao diện | Package | Trách nhiệm chính trong M06-03 |
|---|---|---|---|
| Controller (M06) | `SearchController` | `vn.ishare.discovery.controller` | Dùng chung endpoint `GET /api/v1/search/posts` với `q` rỗng và ≥ 1 bộ lọc; ép `sort = NEWEST` nếu client gửi `RELEVANCE` hoặc bỏ trống |
| Service (M06) | `SearchService` / `SearchServiceImpl` | `vn.ishare.discovery.service` | Nhánh `browseByFilters`: kiểm `InMemoryRateLimiter` (chỉ khi `cursor == null`), **không** gọi `AiService` / `EntitySuggestService` / `SearchRanking`, gọi `SearchReadRepository.browsePostsByKeyset(...)` (`LIMIT 16` lấy 15 bài + kiểm `hasMore`), gọi `SearchReadRepository.findTopicHeader(topicId, viewerId)` khi lọc 1 Topic, mã hóa keyset cursor bằng `Cursors` |
| Read Repository (M06) | `SearchReadRepository` | `vn.ishare.discovery.repository` | `browsePostsByKeyset(spec, sort, keysetCursor, viewerId, pageSizePlusOne)` ghép `VisiblePostSql`, `FollowingScopeSql.forSearch()`, lọc Topic/Tag/Time và điều kiện keyset; `findTopicHeader(topicId, viewerId)` đọc `topics` + đếm `follows` + kiểm viewer có follow không |
| Boundary M07 (Follow Topic) | `FollowController` → `FollowService` | `vn.ishare.interaction.*` | Tiếp nhận `POST /api/v1/topics/{id}/follow` và `DELETE /api/v1/topics/{id}/follow` khi người dùng bấm `TopicFollowButton` trên `TopicHeaderBar` (đã chốt trong `ARCH-001` §5.12) |

### 2.3 Ánh xạ thao tác logic → thành phần cài đặt

| Mã thao tác logic | Thành phần cài đặt | Phương thức | Ghi chú kỹ thuật |
|---|---|---|---|
| `A07_openFilterBrowse` | `SearchPage` + `DiscoveryApi` | `useSearchPosts({ q: '', topicId, tag, time, following, sort: effectiveSort })` | Gọi `GET /api/v1/search/posts` không kèm `q` |
| `A08_clearFiltersWhenQueryEmpty` | `SearchFilterPanel` → `SearchPage` | `onClearFilters()` → `setSearchParams({})` | Điều hướng `/search`, `enabled = false` nên không phát HTTP |
| `A09_toggleTopicFollow` | `TopicFollowButton` → `InteractionApi` | `followTopic(topicId)` / `unfollowTopic(topicId)` | Guest điều hướng `/login?next=...` |
| `S09_browsePostsByFilters` | `SearchServiceImpl` → `SearchReadRepository` | `browseByFilters(criteria, viewerId, clientIp)` → `browsePostsByKeyset` + `findTopicHeader` | Lấy `pageSize + 1 = 16` dòng để kiểm `hasMore`; `capped = false`, `secondaryResults = null` |
| `S10_loadNextFilterPage` | `SearchServiceImpl` → `Cursors` → `SearchReadRepository` | `decodeKeyset(cursor)` → `browsePostsByKeyset(..., keyset, ...)` | Bỏ qua `InMemoryRateLimiter`; đọc vô hạn qua toàn bộ tập bài khớp |
| `S11_filterActiveTagOnly` | `SearchReadRepository` | `JOIN post_tags pt ... JOIN tags t ON t.id = pt.tag_id AND t.status = 'ACTIVE'` | Đảm bảo Tag bị vô hiệu hóa không hiện bài khi truy cập trực tiếp URL |

### 2.4 Ánh xạ dữ liệu (CD / DB) và quy tắc xử lý điểm mở

- **Keyset cursor (`NOTE-M06-03`, đề xuất thiết kế):**
  - Với `sort = NEWEST`: `ORDER BY p.published_at DESC, p.id DESC`, điều kiện trang kế `(p.published_at, p.id) < (:lastPublishedAt, :lastId)`.
  - Với `sort = TOP`: `ORDER BY upvote_count DESC, p.published_at DESC, p.id DESC`, điều kiện trang kế `(upvote_count, p.published_at, p.id) < (:lastUpvotes, :lastPublishedAt, :lastId)`.
  - Khóa hòa cuối `p.id DESC` ngăn trùng hoặc bỏ sót bài viết khi hai bài có cùng `published_at` hoặc cùng `upvote_count`.
- **Sai lệch UI–ARCH #1 (`TopicHeaderBar`):** `SCR-M06-02--long` hiển thị `"{n} người theo dõi"` và trạng thái nút `Đang theo dõi`, trong khi `GET /api/v1/topics` ở `ARCH-001` §5.10 chỉ nêu `TopicRef(id, name)`. **Đề xuất thiết kế:** trả `activeTopic: TopicHeaderView?` (`id, name, followerCount, following`) trong trang 1 của `SearchResponse` khi lọc đúng 1 Topic (tính từ `topics` và `follows` chỉ đọc).
- **Topic không tồn tại hoặc đã xóa mềm (`deleted_at IS NOT NULL`):** `findTopicHeader` trả `null`, danh sách bài rỗng (`posts = []`), UI hiện `EmptyState` rõ ràng thay vì lỗi 500.
