<!-- [Vietnamese Doc] Tài liệu phân tích và thiết kế lớp cho M06-02 — Tìm kiếm theo từ khóa (Query Search). -->

# M06-02 — Phân tích & Thiết kế lớp: Tìm kiếm theo từ khóa

> **Phần dùng chung:** Hợp đồng khung `SCR-M06-01`/`SCR-M06-02`, điều kiện `VisiblePostSql`, `FollowingScopeSql.forSearch()`, `PostCardAssembler`, chính sách Guest vs Đã đăng nhập và tuần tự thử lại `apiFetch` dùng chung tại [M06_common/detail.md](../M06_common/detail.md).

## Cơ sở nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Phần trích dẫn | Trạng thái nguồn |
|---|---|---|
| `docs/specs/fr/FR-M06.md` (v1.5) | `FR-M06-02` (01–31), `FR-M06-03` (01–07), `FR-M06-04` (01–21), `BR-M06-05`..`25` | **Đã chốt** |
| `docs/specs/us/US-M06.md` (skill 2.3) | `UC-M06-020`, `UC-M06-002`, `UC-M06-003`, `UC-M06-006`, `UC-M06-007`, `UC-M06-008`, `RULE-M06-002` | **Chờ duyệt** |
| `docs/specs/scenarios/M06/SC-M06.md` (skill 1.5) | `SC-M06-002` (M1–M4, E1–E31), `SC-M06-003` nhánh có từ khóa (M1–M2, E1–E14, E20–E26), `NOTE-M06-01`..`04` | **Đang soạn** |
| `ARCH-001-kien-truc-va-skeleton.md` (v0.5) | §5.5 (AI đồng bộ), §5.6, §5.7.5, §5.11 (`EmbeddingJob`), §5.16 (`discovery`), §5.21 | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| `CD-M06.md`, `DB-M06.md`, `DB-M01`/`M03`/`M04`/`M05`/`M07`/`M08`/`M11`/`M12` (v1.0) | `PostSearchStat`, `posts.embedding`, `user_warning_statuses`, `follows`, `upvotes`, `comments`, `config_switches` | **Đã chốt** (`CD-M06` bảng đầu còn nháp 0.1) |
| `screen-inventory.md` (v1.1), `UI-KIT.md` (v1.2), artboards `SCR-M06-02` | `default`, `guest`, `guest-prompt`, `idle`, `end-cap`, `no-result`, `loading`, `error` | **Đã chốt** |

---

## 1. Phân tích bài toán

### 1.1 Phạm vi, tác nhân và ranh giới biến thể

- **Tác nhân:** `ACT-001` (Guest — luôn tìm full-text, thấy công tắc `"Tìm kiếm thông minh"` và checkbox `"Chỉ nội dung đang theo dõi"` mở popover mời đăng nhập), `ACT-002` (User — dùng AI ngữ nghĩa khi bật và dự phòng full-text khi tắt/lỗi), `ACT-003` (Mod, Admin — kết quả, thứ hạng và hạn mức tìm kiếm **y hệt** User).
- **Điểm vào:**
  1. Gửi truy vấn có chữ từ `SCR-M06-01` (nhấn Enter, bấm dòng chân gợi ý hoặc chọn mục trong lịch sử cục bộ) → điều hướng `/search?q={trimmed}`.
  2. Mở trực tiếp URL `/search?q=...` (có hoặc không có bộ lọc `topicId`, `tag`, `time`, `following`, `sort`).
  3. Đổi bộ lọc hoặc kiểu sắp xếp trên `SCR-M06-02` khi `q` đang có chữ.
  4. Truy cập `/search` với `q` rỗng/toàn khoảng trắng và không có bộ lọc → dừng tại trạng thái `idle` (không gọi API, không ghi lịch sử).
- **Kết quả nghiệp vụ:** Hiển thị trang kết quả hỗn hợp gồm khối **"Kết quả khác"** (tối đa 3 mục cho từng nhóm Người dùng, Tag, Chủ đề, Nhóm — ẩn nhóm rỗng) và danh sách **bài viết chính** (15 bài/lượt tải, cuộn vô hạn tối đa 120 bài rồi hiện thông báo `end-cap`).
- **Ranh giới loại trừ:**
  - Nếu người dùng xóa từ khóa thành rỗng nhưng vẫn còn ≥ 1 bộ lọc, luồng chuyển sang biến thể [M06_filter-browse](../M06_filter-browse/analysis-design.md) (không AI, không kết quả phụ, không giới hạn 120 bài).
  - Việc sinh vector `posts.embedding` cho bài viết mới/sửa là tác vụ bất đồng bộ của module `post` (`EmbeddingJob`, chu kỳ 1 phút đọc `posts.needs_embedding = true`, `ARCH-001` §5.11); M06 chỉ **gọi đồng bộ** `AiService.embedQuery(q)` cho chuỗi truy vấn tìm kiếm và **không** ghi `ai_decision_logs` hay lưu nội dung truy vấn (`FR-M13-08.01`, `RULE-M06-002`).

### 1.2 Bảng truy vết Kịch bản — Màn hình — Thao tác logic

| Bước SC / Luật | Màn hình & Trạng thái | Control vào / ra / gửi | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M06-002` M1, E1–E9 | `SCR-M06-01` → `SCR-M06-02--loading` / `--idle` | `inputQuery` (`in`), `submitSearchAction` (`sub`), `idleHintText` (`out`) | `A04_submitKeywordSearch(rawQ)` (client) → `trim()`; nếu rỗng và không lọc giữ `SCR-M06-02--idle` (`"Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"`), không ghi lịch sử, không gọi API; nếu có chữ → ghi lịch sử cục bộ (`SearchHistoryStore.record`) rồi điều hướng `/search?q=...` |
| `SC-M06-002` M2, E10–E12, E27 | `SCR-M06-02--default` / `--guest` | `postFeedList` (`out`), `secondaryResultsCard` (`out`) | `S04_resolveSearchModeAndEmbed(q, viewerId)` (server) → Guest hoặc `AI_ENABLED`/`AI_SEARCH` tắt: dùng full-text; Đã đăng nhập & AI bật: gọi đồng bộ `AiService.embedQuery(q)` (timeout 5s + thử lại 1 lần sau 2s); lỗi → rơi về full-text riêng lượt này (không tắt cờ hệ thống) |
| `SC-M06-002` M2–M3, E13–E16, E29–E31 | `SCR-M06-02--default` | `postCardList` (`out`), `bannedAuthorBadge` (`out`) | `S05_retrieveAndRankPosts(q, vectorOrNull, filters, sort, viewerId)` (server) → lọc `VisiblePostSql` (+ `FollowingScopeSql.forSearch()` nếu `following=true`), lấy Top 120 theo `relevanceScore`, chấm `0,8×relevance + 0,2×engagement`, giảm `×0,5` nếu tác giả `HEAVY` và `sort=RELEVANCE`, sắp theo tiêu chí chọn, lắp `PostCardView` (đoạn trích ≤ 150 ký tự không tô sáng, nhãn `"Tài khoản đã bị khóa"` cho tác giả `BANNED`) |
| `SC-M06-002` E17–E19 | `SCR-M06-02--default` / `--no-result` | `secondaryResultsCard` (`out`), `emptyState` (`out`) | `S06_fetchSecondaryEntities(q, viewerId)` (server) → gọi `EntitySuggestService.findSecondaryResults(q, viewerId)` (không tốn thêm hạn mức gợi ý). Không có bài → hiện `SCR-M06-02--no-result` (vẫn hiện `SecondaryResultsCard` nếu có thực thể khớp) |
| `SC-M06-002` M4, E20–E24 | `SCR-M06-02--default` / `--end-cap` | `feedListSentinel` (`sub`), `endCapNotice` (`out`) | `S07_loadNextSearchPage(cursor, viewerId)` (server) → **không** trừ hạn mức tần suất; giải mã `CandidateSliceCursor`, đọc lại 15 bài kế qua `VisiblePostSql`; chạm trần 120 bài và cuộn tiếp (`capped = true`) → hiện `"Thu hẹp tìm kiếm để có kết quả chính xác hơn"` |
| `SC-M06-002` E25–E26 | `SCR-M06-02--error` | `retryButton` (`sub`), `errorEmptyState` (`out`) | `S08_checkSearchRateLimit(viewerId, clientIp)` (server) → Guest 10 lượt/60s theo IP, User/Mod/Admin 20 lượt/60s theo `userId` (chỉ khi `cursor == null`). Vượt ngưỡng trả `429` → hiện `SCR-M06-02--error` kèm nút `"Thử lại"` |
| `SC-M06-002` E28, `SC-M06-003` E24 | `SCR-M06-02--guest` → `--guest-prompt` | `smartSearchSwitch` (`sub`), `followingCheckbox` (`sub`), `guestPromptPopover` (`out`) | `A05_openGuestLoginPrompt(anchor)` (client) → giữ nguyên công tắc/checkbox ở trạng thái tắt, không gọi API, mở `GuestLoginPromptPopover` với `"Đăng ký"` và `"Đăng nhập"` kèm `next` URL hiện tại |
| `SC-M06-003` M1–M2, E1–E14, E20–E23 | `SCR-M06-02--default` | `topicSelect`, `tagSelect`, `timeSelect`, `followingCheckbox`, `sortSelect`, `clearFiltersBtn` (`in`/`sub`) | `A06_updateFiltersOrSort(patch)` (client) → cập nhật URL query params, đặt lại `cursor = null` (cuộn về đầu danh sách), gửi lượt tìm mới (tính 1 lượt vào hạn mức tìm kiếm) |

### 1.3 Danh sách lớp phân tích tham gia biến thể

| Lớp phân tích | Stereotype | Vai trò trong biến thể M06-02 |
|---|---|---|
| `SearchBoxBoundary` | `<<boundary>>` | Nhận thao tác nhấn Enter / gửi từ khóa, ghi lịch sử cục bộ và điều hướng `/search?q=...` |
| `SearchResultBoundary` | `<<boundary>>` | Hiển thị toàn bộ 8 trạng thái `SCR-M06-02` (`default`, `guest`, `guest-prompt`, `idle`, `end-cap`, `no-result`, `loading`, `error`), quản lý bộ lọc, sắp xếp và cuộn vô hạn |
| `GuestLoginPromptBoundary` | `<<boundary>>` | Popover mời đăng nhập/đăng ký khi Guest bấm `"Tìm kiếm thông minh"` hoặc `"Chỉ nội dung đang theo dõi"` |
| `Post` & `PostSearchStat` | `<<entity M03>>` / `<<derived M06>>` | Bài viết gốc và lớp dẫn xuất `R-M06-01` chứa `relevanceScore`, `engagementRaw`, `engagementScore`, `finalScore`, `snippet` (tính trong bộ nhớ khi truy vấn, không lưu bảng) |
| `User`, `UserWarningStatus` | `<<entity M01>>`, `<<entity M08>>` | Kiểm tra trạng thái tác giả (loại `DEACTIVATED`/`DELETED`, giữ `BANNED` với nhãn riêng) và kiểm hạn chế mức `HEAVY` (`warningCount >= 5` & còn thời hạn thử thách) |
| `Topic`, `Tag`, `Group`, `GroupMember` | `<<entity M05/M11>>` | Lọc quyền xem nhóm, lọc bài theo Chủ đề/Tag, và cung cấp dữ liệu cho khối `"Kết quả khác"` |
| `Follow`, `Upvote`, `Comment` | `<<entity M07/M12/M04>>` | Xác định phạm vi `following=true` và tính `upvoteCount`, `commentCount` cho `engagementRaw` và sắp xếp `TOP` |
| `ConfigSwitch` | `<<entity M10>>` | Đọc cặp công tắc `AI_ENABLED` và `AI_SEARCH` quyết định nhánh ngữ nghĩa hay full-text |
| `SearchRateBudget` | `<<transient>>` | Bộ đếm cửa sổ trượt 60s cho lượt gửi tìm (`10/60s` Guest, `20/60s` User/Mod/Admin; không đếm cuộn tải thêm) |

### 1.4 Biểu đồ lớp phân tích

Biến thể M06-02 vận hành toàn bộ sơ đồ lớp phân tích chuẩn tại [M06_common/detail.md §4](../M06_common/detail.md#4-sơ-đồ-lớp-phân-tích-chuẩn-dùng-chung-cho-4-biến-thể):

![Sơ đồ lớp phân tích chuẩn cho M06](../M06_common/diagrams/m06-00-analysis-classes.svg)

---

## 2. Thiết kế kiến trúc lớp (Client & Server)

### 2.1 Kiến trúc phía Client

#### Bảng 2.1a — Các control hiển thị trên giao diện (`SCR-M06-02`)

| Control giao diện | Component UI-KIT | Sự kiện | Dữ liệu hiển thị | Hành vi xử lý |
|---|---|---|---|---|
| Tiêu đề kết quả | `<h1>` trong `SearchPage` | — | `"Kết quả cho “{q}”"` (khi có chữ) hoặc `"Tìm kiếm"` (khi `idle`) | Cập nhật đồng bộ theo `searchParams.get('q')` |
| Công tắc Tìm kiếm thông minh (chỉ Guest) | `Switch` (`aria-checked="false"`) | `onClick` | Nhãn `"Tìm kiếm thông minh"`, mô tả `"Cần đăng nhập"` | Chỉ render khi `isGuest === true`; bấm → giữ OFF và mở `GuestLoginPromptPopover` |
| Hộp chọn Sắp xếp | `Select` (`id="sap-xep"`) | `onChange` | 3 lựa chọn: `Liên quan` (mặc định khi có `q`), `Mới nhất`, `Nhiều upvote nhất` | Cập nhật URL `sort=...`, reset trang về đầu và gửi lượt tìm mới |
| Popover mời đăng nhập | `GuestLoginPromptPopover` (`Popover`, `role="dialog"`) | `onClose`, `onLoginClick`, `onRegisterClick` | Tiêu đề `"Đăng nhập để dùng tính năng này"`, nội dung cố định, 2 nút `"Đăng ký"` và `"Đăng nhập"` | Đóng khi nhấn Esc/click ngoài; nút đi tới `/login?next={currentUrl}` hoặc `/register?next={currentUrl}` |
| Khối Kết quả khác | `SecondaryResultsCard` (`Card`, `aria-label="Kết quả khác"`) | `onClick` từng liên kết | Tối đa 3 mục/loại (`Người dùng`, `Tag`, `Chủ đề`, `Nhóm`), ẩn nhóm rỗng; ẩn cả thẻ nếu cả 4 đều rỗng | Điều hướng `/u/{username}`, `/search?tag=...`, `/search?topic=...`, `/g/{id}` |
| Danh sách bài viết | `FeedList` + `PostCard` | `IntersectionObserver` (`onReachEnd`) | 15 bài/lượt; tác giả ẩn danh ẩn tên; tác giả `BANNED` hiện `StatusLabel --danger` `"Tài khoản đã bị khóa"`; đoạn trích ≤ 150 ký tự không tô sáng | Tải trang kế bằng `nextCursor` (không trừ hạn mức); khi hết 120 bài và cuộn tiếp hiện dòng `end-cap` `"Thu hẹp tìm kiếm để có kết quả chính xác hơn"` |
| Cột bộ lọc bên phải (`aside`) | `SearchFilterPanel` | `onChange`, `onGuestFollowingClick`, `onClearAll` | `Select` Chủ đề, `Select` Tag (chỉ Tag hoạt động), `Select` Thời gian (`Mọi lúc`, `Hôm nay`, `Tuần này`, `Tháng này`), `Checkbox` `"Chỉ nội dung đang theo dõi"`, nút `"Xóa bộ lọc"` | Guest bấm checkbox Following → mở `GuestLoginPromptPopover` (giữ OFF); User đổi lọc → cập nhật URL và tìm lại; `"Xóa bộ lọc"` giữ nguyên `q`, bỏ toàn bộ lọc |
| Trạng thái phụ (`idle`, `loading`, `no-result`, `error`) | `EmptyState`, `Skeleton` | `onRetry` (ở `error`) | `idle`: `"Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"`; `loading`: `"Đang tìm…"` + 3 skeleton; `no-result`: `"Không tìm thấy bài nào cho “{q}”"`; `error`: `"Quá nhiều yêu cầu tìm kiếm"` + nút `"Thử lại"` | Nút `"Thử lại"` gọi lại `refetch()` cho truy vấn hiện hành |

#### Bảng 2.1b — Trạng thái ẩn và vòng đời phía Client

| Tên trạng thái ẩn | Kiểu dữ liệu | Chủ sở hữu | Nguồn khởi tạo | Quy tắc cập nhật & Reset |
|---|---|---|---|---|
| `urlParams` (`q`, `topicId`, `tag`, `time`, `following`, `sort`) | `URLSearchParams` | React Router (`useSearchParams`) | URL `/search?...` | Nguồn chân lý duy nhất cho truy vấn; mọi thao tác lọc/sort/submit cập nhật URL để hỗ trợ Back/Forward và chia sẻ liên kết |
| `normalizedQ` | `string` | `SearchPage` (derived) | `(urlParams.get('q') ?? '').trim()` | Chuỗi chỉ gồm khoảng trắng được coi là `""`; quyết định chế độ `idle` vs `query-search` vs `filter-browse` |
| `guestPromptAnchor` | `'smart-search' \| 'following' \| null` | `SearchPage` | `null` | Đặt khi Guest bấm 1 trong 2 điều khiển; reset `null` khi đóng popover, đổi route hoặc đăng nhập |
| `reachedCapMessageVisible` | `boolean` | `FeedList` | `false` | Bật `true` khi `isCapped === true` và `!hasNextPage` và người dùng cuộn chạm đáy danh sách (sentinel cuối); reset `false` khi đổi `urlParams` |
| `infiniteQueryCache` (`['discovery','posts', searchParams, viewerKey]`) | `UseInfiniteQueryResult<SearchResponse, ApiError>` | React Query (`useSearchPosts`) | `enabled: normalizedQ.length > 0` | Lưu từng trang `pageParam = cursor`; `retry: false` với `429`; `meta: { handledCodes: ['RATE_LIMITED'] }`; tự hủy request cũ qua `AbortSignal` |
| `filterOptionsCache` | `{ topics: TopicRef[], tags: TagRef[] }` | React Query (`GET /api/v1/topics`, `GET /api/v1/tags`) | Khi mount `SearchPage` | Nạp danh sách Chủ đề chưa xóa và Tag `ACTIVE` cho `SearchFilterPanel` |

### 2.2 Kiến trúc phía Server (`vn.ishare.discovery` + cổng phụ thuộc)

| Tầng | Lớp / Giao diện | Package | Trách nhiệm chính trong M06-02 |
|---|---|---|---|
| Controller | `SearchController` | `vn.ishare.discovery.controller` | Tiếp nhận `GET /api/v1/search/posts`, ánh xạ query params thành `SearchCriteria`, lấy `viewerIdOrNull()` & `clientIp`, kiểm Guest gọi thẳng `following=true` (`401`), ủy quyền `SearchService` |
| Service | `SearchService` / `SearchServiceImpl` | `vn.ishare.discovery.service` | Điều phối: kiểm `InMemoryRateLimiter` (chỉ khi `cursor == null`), phân nhánh trang đầu vs tải trang tiếp (`CandidateSliceCursor`), kiểm `FeatureSwitchService.isAiOn(AI_SEARCH)`, gọi đồng bộ `AiService.embedQuery(q)` + dự phòng full-text khi lỗi, gọi `SearchRanking`, `PostCardAssembler`, `EntitySuggestService.findSecondaryResults` |
| Domain Calculator | `SearchRanking` | `vn.ishare.discovery.service` | Hàm thuần tính `engagementRaw = 2*ln(1+upvotes) + ln(1+comments)`, chuẩn hóa min-max về `[0,1]`, `finalScore = 0.8*relevance + 0.2*engagement`, giảm `×0.5` cho tác giả `HEAVY` khi `sort == RELEVANCE`, và áp dụng khóa hòa theo `SearchSort` |
| Assembler | `PostCardAssembler` | `vn.ishare.discovery.service` | Cắt đoạn trích ≤ 150 ký tự nguyên từ (`BR-M06-18`), ghép tác giả theo lô (`UserQueryService`), nhãn `authorBanned`, ẩn tác giả bài ẩn danh, ghép Chủ đề/Tag theo lô (`ClassificationService`) |
| Read Repository | `SearchReadRepository` | `vn.ishare.discovery.repository` | Lớp `@Repository` dùng `JdbcClient` (`ARCH-001` §5.16): `searchSemanticCandidates`, `searchFullTextCandidates`, `findVisiblePostsByIds`; ghép SQL từ `VisiblePostSql` và `FollowingScopeSql.forSearch()` |
| AI Gateway (module `ai`) | `AiService`, `OpenAiClient` | `vn.ishare.ai.service`, `vn.ishare.ai.client` | `AiService.embedQuery(q)`: kiểm `isAiOn(AI_SEARCH)`, gọi `OpenAiClient.embedding(q)` (timeout 5s + 1 retry sau 2s), trả `Optional<float[]>`; không ghi `ai_decision_logs`, không lưu query |
| Config / Time / Cursor | `FeatureSwitchService`, `BusinessTime`, `Cursors`, `InMemoryRateLimiter` | `vn.ishare.common.*` | Kiểm công tắc `AI_ENABLED`/`AI_SEARCH`, tính mốc thời gian `Asia/Ho_Chi_Minh`, mã hóa/giải mã `CandidateSliceCursor`, kiểm ngưỡng `10/60s` Guest và `20/60s` User |

### 2.3 Ánh xạ thao tác logic → thành phần cài đặt

| Mã thao tác logic | Thành phần cài đặt | Phương thức | Ghi chú kỹ thuật |
|---|---|---|---|
| `A04_submitKeywordSearch` | `SearchBox` + `SearchHistoryStore` | `onSubmit()` → `record(trimmed)` → `navigate('/search?q=...')` | Ghi lịch sử trước khi điều hướng (giữ ngay cả khi API trả 429, `SC-M06-005` E6) |
| `A05_openGuestLoginPrompt` | `SearchPage` + `GuestLoginPromptPopover` | `onGuestFeatureClick(source)` | Giữ công tắc & checkbox OFF; không sửa URL, không gọi API |
| `A06_updateFiltersOrSort` | `SearchPage` + `SearchFilterPanel` | `onFilterChange(patch)`, `onSortChange(sort)`, `onClearFilters()` | Mỗi thay đổi đẩy query params mới (không truyền `cursor`) nên tính 1 lượt gửi |
| `S04_resolveSearchModeAndEmbed` | `SearchServiceImpl` → `FeatureSwitchService` → `AiService` | `resolveQueryEmbedding(q, viewerId)` | Guest bỏ qua AI ngay; User gọi đồng bộ `embedQuery(q)` → `Optional.empty()` chuyển sang full-text riêng lượt này |
| `S05_retrieveAndRankPosts` | `SearchReadRepository` + `SearchRanking` + `PostCardAssembler` | `searchSemanticCandidates` / `searchFullTextCandidates` → `rank` → `assemble` | Lấy `LIMIT 121` để phát hiện chính xác `capped = size > 120` rồi giữ Top 120 trước khi sort |
| `S06_fetchSecondaryEntities` | `EntitySuggestServiceImpl` | `findSecondaryResults(q, viewerId)` | Chỉ chạy khi `cursor == null`; không lọc theo bộ lọc bài viết (`FR-M06-03.05`) và không trừ hạn mức gợi ý |
| `S07_loadNextSearchPage` | `SearchServiceImpl` → `Cursors` → `SearchReadRepository` | `loadNextCandidatePage(cursor, viewerId)` | Bỏ qua `InMemoryRateLimiter`; đọc lại qua `VisiblePostSql` để loại bài vừa bị ẩn/xóa giữa phiên cuộn |
| `S08_checkSearchRateLimit` | `InMemoryRateLimiter` | `check(key, rule)` | `SEARCH_GUEST(10, 60s)` / `SEARCH_USER(20, 60s)` chỉ khi `cursor == null` |

### 2.4 Ánh xạ dữ liệu (CD / DB) và quy tắc xử lý điểm mở

| Thực thể CD | Bảng / Cột DB đọc | Vai trò trong truy vấn M06-02 |
|---|---|---|
| `Post` (`M03`) | `posts(id, title, content, publish_state, mod_state, published_at, is_anonymous, is_removed_from_group, is_permanently_deleted, embedding, author_id, group_id)` | Bảng chính; chỉ đọc bài vượt `VisiblePostSql`. Vector tìm ngữ nghĩa đọc cột `embedding vector(1536)` (index HNSW trong `ARCH-001` §5.21); full-text khớp không dấu trên `title` và văn bản thuần trích từ `content` |
| `PostSearchStat` (`M06` dẫn xuất) | **Không có bảng vật lý** (`DB-M06` đã loại `post_search_stats`) | Tính hoàn toàn ở query-time: `upvote_count` từ `upvotes`, `comment_count` từ `comments WHERE deleted_at IS NULL AND mod_state = 'NORMAL' AND NOT is_removed_from_group`, các điểm số tính trong `SearchRanking` |
| `User` (`M01`) & `UserWarningStatus` (`M08`) | `users(id, username, display_name, avatar_url, status)`, `user_warning_statuses(user_id, warning_count, probation_ends_at)` | Loại tác giả `DEACTIVATED`/`DELETED`; đánh dấu `authorBanned = (status == 'BANNED')`; xác định hạn chế nặng trực tiếp lúc đọc: `warning_count >= 5 AND (probation_ends_at IS NULL OR probation_ends_at > :now)` (không phụ thuộc job quét chậm) |
| `Topic`, `Tag` (`M05`) | `topics`, `tags`, `post_topics`, `post_tags` | Lọc theo `topicId` / `tag` (`tags.status = 'ACTIVE'` với secondary results; với lọc bài theo Tag: bài gắn tag đó vẫn hiển thị theo trạng thái hợp lệ) |
| `Group`, `GroupMember` (`M11`) | `groups`, `group_members` | Kiểm `VisiblePostSql`: bài thuộc nhóm đã xóa hoặc `HIDDEN` bị loại; nhóm `PRIVATE` chỉ hiện cho thành viên (kể cả Mod/Admin không có ngoại lệ) |
| `Follow` (`M07`) | `follows(follower_id, followed_user_id, topic_id)` | Dùng trong `FollowingScopeSql.forSearch()`: giữ bài của người đang theo dõi (nếu không ẩn danh) HOẶC thuộc Chủ đề đang theo dõi; **không** loại bài nhóm Private của thành viên (xung đột SC–ARCH #1 đã ghi ở [M06_common/detail.md §3.5](../M06_common/detail.md#35-điểm-mở-giả-định-và-xung-đột-nguồn-dùng-chung)) |
| `ConfigSwitch` (`M10`) | `config_switches(name, status)` | Đọc `AI_ENABLED` và `AI_SEARCH` qua `FeatureSwitchService.isAiOn(AI_SEARCH)` |

- **Điểm mở & đề xuất thiết kế:**
  - Áp bộ lọc trước khi chọn Top 120 theo `relevanceScore` (`NOTE-M06-01`, đề xuất thiết kế).
  - Khóa hòa cuối `id DESC` và chốt danh sách ID ứng viên vào cursor để chống trôi trang (`NOTE-M06-03`, đề xuất thiết kế).
  - Độ dài tối đa tham số `q` ở API: đề xuất `@Size(max = 300)` để tránh gửi chuỗi bất thường sang OpenAI Embedding API (không có giới hạn cứng trong `FR-M06`).
  - Ranh giới bất đồng bộ `EmbeddingJob`: bài viết mới đăng hoặc vừa sửa nội dung chưa kịp qua chu kỳ 1 phút của `EmbeddingJob` (`posts.embedding IS NULL`) sẽ chưa xuất hiện trong truy vấn vector cho đến khi job chạy xong (vẫn khớp ngay khi tìm full-text).
