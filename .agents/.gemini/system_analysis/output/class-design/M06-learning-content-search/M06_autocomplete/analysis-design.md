<!-- [Vietnamese Doc] Tài liệu phân tích và thiết kế lớp cho M06-01 — Gợi ý thực thể khi gõ (Autocomplete). -->

# M06-01 — Phân tích & Thiết kế lớp: Gợi ý thực thể khi gõ

> **Phần dùng chung:** Mọi hợp đồng khung thanh tìm kiếm `SCR-M06-01`, cổng `RequestGateFilter`, giới hạn `InMemoryRateLimiter` và cơ chế thử lại `apiFetch` được quy định tập trung tại [M06_common/detail.md](../M06_common/detail.md).

## Cơ sở nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Phần trích dẫn | Trạng thái nguồn |
|---|---|---|
| `docs/specs/fr/FR-M06.md` (v1.5) | `FR-M06-01.01`..`01.14`, `FR-M06-03.04`, `BR-M06-01`..`04`, `BR-M06-21`, `BR-M06-25` | **Đã chốt** |
| `docs/specs/us/US-M06.md` (skill 2.3) | `UC-M06-001`, `UC-M06-006`, `UC-M06-007`, `UC-M06-021` | **Chờ duyệt** |
| `docs/specs/scenarios/M06/SC-M06.md` (skill 1.5) | `SC-M06-001` (M1–M2, E1–E20) | **Đang soạn** |
| `ARCH-001-kien-truc-va-skeleton.md` (v0.5) | §5.6, §5.7.5, §5.16 (`discovery`), §6.3, §7.5 | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| `DB-M01`, `DB-M05`, `DB-M06`, `DB-M11` (v1.0) | `users`, `topics`, `tags`, `groups`, `group_members` | **Đã chốt** |
| `screen-inventory.md` (v1.1), `UI-KIT.md` (v1.2), artboards `SCR-M06-01` | `SCR-M06-01--default`, `--empty`, `--no-result`, `--error` | **Đã chốt** |

---

## 1. Phân tích bài toán

### 1.1 Phạm vi, tác nhân và ranh giới biến thể

- **Tác nhân:** `ACT-001` (Guest — khách chưa đăng nhập), `ACT-002` (User — thành viên đã hoàn tất thiết lập), `ACT-003` (Mod, Admin — có quyền gợi ý **y hệt** User, không có ngoại lệ xem nhóm Private hay tài khoản bị ẩn).
- **Điểm vào:** Ô tìm kiếm toàn cục `SCR-M06-01` gắn trên `AppHeader` của mọi màn người dùng (`UserLayout`).
- **Kết quả nghiệp vụ:** Khi người dùng nhập ít nhất 1 ký tự không phải khoảng trắng và dừng gõ 300 ms, hệ thống trả về danh sách gợi ý phân theo 4 nhóm thực thể (**Người dùng**, **Tag**, **Chủ đề**, **Nhóm**), tối đa 3 mục mỗi nhóm, tô đậm phần chữ khớp (không phân biệt hoa/thường và dấu tiếng Việt). Bấm chọn một mục sẽ điều hướng thẳng đến trang thực thể hoặc trang kết quả lọc mà **không** ghi vào lịch sử tìm kiếm cục bộ.
- **Ranh giới loại trừ:**
  - **Không** gợi ý bài viết (`FR-M06-01.03`).
  - **Không** gọi AI (`FR-M06-01.04`, `BR-M06-02`); hoạt động bình thường khi `AI_ENABLED` hoặc `AI_SEARCH` đang tắt.
  - **Không** dùng chung ngân sách giới hạn tần suất với luồng gửi tìm kiếm bài viết (`BR-M06-21`).
  - **Không** lưu chuỗi truy vấn lên máy chủ và **không** ghi vào `localStorage` khi chọn gợi ý (`FR-M06-05.05`).

### 1.2 Bảng truy vết Kịch bản — Màn hình — Thao tác logic

| Bước SC / Luật | Màn hình & Trạng thái | Control vào / ra / gửi | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M06-001` M1, E1–E3 | `SCR-M06-01--default` | `inputQuery` (`in`), `popoverPanel` (`out`), `footerEnterHint` (`out`) | `A01_debounceAndSuggest(rawText)` (client) → chuẩn hóa `trim()`, nếu rỗng dừng; sau 300 ms không gõ thêm hủy request cũ và gọi `S01_suggestEntities(q, viewerId, clientIp)` (server) → trả tối đa 3 mục/nhóm |
| `SC-M06-001` E4 | `SCR-M06-01--empty` | `clearInputBtn` (`sub`), `inputQuery` (`in`) | `A02_cancelSuggestAndShowHistory()` (client) → hủy timer debounce và `AbortController`, chuyển popover về danh sách lịch sử cục bộ (`M06_search-history`) |
| `SC-M06-001` M2, E5–E8 | `SCR-M06-01--default` | `suggestionOption` (`sub`) | `A03_navigateSuggestion(item)` (client) → điều hướng User `/u/{username}`, Tag `/search?tag={name}`, Topic `/search?topic={id}`, Group `/g/{id}`; đóng popover; **không** gọi `SearchHistoryStore.record()` |
| `SC-M06-001` E9–E18 | `SCR-M06-01--default` / `--no-result` | `suggestionGroups` (`out`), `noResultText` (`out`) | `S02_queryVisibleEntities(q, viewerId)` (server) → chỉ đọc User `ACTIVE` + `SETUP_COMPLETED`, Tag `ACTIVE` (loại `DISABLED`), Topic chưa xóa mềm (`deleted_at IS NULL`), Group chưa xóa & không `HIDDEN` (`PUBLIC` hoặc `PRIVATE` có `group_members` khớp `viewerId`). Nếu 4 danh sách đều rỗng → UI hiện `"Không có gợi ý cho “{q}”. Nhấn Enter để tìm trong toàn bộ nội dung."` |
| `SC-M06-001` E19–E20 | `SCR-M06-01--error` | `rateLimitErrorText` (`out`), `submitSearchAction` (`sub`) | `S03_checkSuggestRateLimit(viewerId, clientIp)` (server) → Guest 30 lượt/60s theo IP, User/Mod/Admin 45 lượt/60s theo `userId`; vượt ngưỡng trả `429 RATE_LIMITED` → UI hiện `"Quá nhiều yêu cầu tìm kiếm. Bạn đợi ít giây rồi gõ tiếp."` trong popover; vẫn cho nhấn Enter gửi tìm bài (`M06_query-search`) |

### 1.3 Danh sách lớp phân tích tham gia biến thể

| Lớp phân tích | Stereotype | Vai trò trong biến thể M06-01 |
|---|---|---|
| `SearchBoxBoundary` | `<<boundary>>` | Nhận thao tác gõ, xử lý debounce 300 ms, hiển thị popover 4 nhóm gợi ý / không có gợi ý / lỗi 429, điều hướng khi chọn mục |
| `SearchRateBudget` | `<<transient>>` | Bộ đếm cửa sổ trượt 60 giây riêng cho luồng gợi ý (`suggest:ip:{ip}` hoặc `suggest:user:{id}`) |
| `User` | `<<entity M01>>` | Thực thể chỉ đọc — tìm theo `displayName` và `username` với điều kiện `ACTIVE` và `SETUP_COMPLETED` |
| `Tag` | `<<entity M05>>` | Thực thể chỉ đọc — tìm theo `name` với điều kiện `status = ACTIVE` (loại Tag bị vô hiệu hóa) |
| `Topic` | `<<entity M05>>` | Thực thể chỉ đọc — tìm theo `name` với điều kiện `deletedAt IS NULL` |
| `Group` | `<<entity M11>>` | Thực thể chỉ đọc — tìm theo `name` với điều kiện `isDeleted = false` và `modState <> HIDDEN` |
| `GroupMember` | `<<entity M11>>` | Thực thể chỉ đọc — kiểm tra tư cách thành viên khi lọc nhóm `PRIVATE` cho người đã đăng nhập |

### 1.4 Biểu đồ lớp phân tích

Biến thể M06-01 sử dụng tập con phía trên của sơ đồ lớp phân tích chuẩn tại [M06_common/detail.md §4](../M06_common/detail.md#4-sơ-đồ-lớp-phân-tích-chuẩn-dùng-chung-cho-4-biến-thể) (tập trung vào `SearchBoxBoundary`, `SearchRateBudget`, `User`, `Tag`, `Topic`, `Group`, `GroupMember`; không động tới `Post`, `PostSearchStat`, `ConfigSwitch` hay `Follow`):

![Sơ đồ lớp phân tích chuẩn cho M06 (M06-01 dùng nhánh SearchBoxBoundary và 5 thực thể thực thể gợi ý)](../M06_common/diagrams/m06-00-analysis-classes.svg)

---

## 2. Thiết kế kiến trúc lớp (Client & Server)

### 2.1 Kiến trúc phía Client

#### Bảng 2.1a — Các control hiển thị trên giao diện (`SCR-M06-01`)

| Control giao diện | Component UI-KIT | Sự kiện | Dữ liệu hiển thị | Hành vi xử lý |
|---|---|---|---|---|
| Ô nhập từ khóa | `SearchField` (`<input role="combobox">`) | `onFocus`, `onChange`, `onKeyDown`, `onSubmit` | `query: string`, placeholder `"Tìm bài viết, Chủ đề, Tag, người dùng, nhóm"` | Gõ → cập nhật `query`, kích hoạt debounce 300 ms; Esc đóng popover; ArrowUp/ArrowDown di chuyển `activeIndex`; Enter chọn mục đang sáng hoặc gửi tìm bài |
| Nút xóa nhanh trong ô | `IconButton` (`is-search__clear`) | `onClick` | Hiển thị khi `query.length > 0` | Đặt `query = ""`, hủy timer/request đang chờ, giữ focus và chuyển popover về lịch sử cục bộ |
| Khung gợi ý nổi | `Combobox` (`is-pop`, `id="goi-y"`) | `onSelect` | 4 nhóm có nhãn: `Người dùng`, `Tag`, `Chủ đề`, `Nhóm` (ẩn nhóm rỗng); tên khớp tô đậm bằng `<b>`; nhóm kèm nhãn phụ `Nhóm Public` / `Nhóm Private` | Bấm mục → điều hướng tới `/u/{username}`, `/search?tag={name}`, `/search?topic={id}`, `/g/{id}`; không ghi lịch sử |
| Dòng chân popover | `ComboboxFooter` | `onClick` | `"Nhấn Enter để tìm “{trimmed}” trong bài viết"` | Tương đương nhấn Enter: ghi lịch sử cục bộ và chuyển sang `M06_query-search` (`/search?q=...`) |
| Trạng thái không có gợi ý | `ComboboxEmpty` (`SCR-M06-01--no-result`) | — | `"Không có gợi ý cho “{trimmed}”. Nhấn Enter để tìm trong toàn bộ nội dung."` | Hiển thị khi API trả về cả 4 mảng đều rỗng |
| Trạng thái lỗi 429 | `ComboboxError` (`SCR-M06-01--error`) | — | `"Quá nhiều yêu cầu tìm kiếm. Bạn đợi ít giây rồi gõ tiếp."` | Hiển thị khi nhận `ApiError(429, RATE_LIMITED)`; giữ nguyên chữ trong ô để người dùng vẫn nhấn Enter tìm bài được |

#### Bảng 2.1b — Trạng thái ẩn và vòng đời phía Client

| Tên trạng thái ẩn | Kiểu dữ liệu | Chủ sở hữu | Nguồn khởi tạo | Quy tắc cập nhật & Reset |
|---|---|---|---|---|
| `isOpen` | `boolean` | `SearchBox` | `false` khi mount | `true` khi `onFocus` hoặc `onChange`; `false` khi nhấn `Escape`, click ra ngoài, chọn mục gợi ý hoặc submit |
| `debouncedQuery` | `string` | `SearchBox` (`useDebounce`) | `""` | Cập nhật bằng `query.trim()` sau đúng 300 ms không có thay đổi; đặt ngay `""` khi `query.trim() === ""` |
| `activeIndex` | `number` | `SearchBox` | `-1` | Thay đổi bằng phím `ArrowDown`/`ArrowUp` theo tổng số mục phẳng; reset về `-1` mỗi khi `query` hoặc kết quả gợi ý đổi |
| `queryCache` (`['discovery','suggest', debouncedQuery, viewerKey]`) | `UseQueryResult<SuggestResponse, ApiError>` | React Query (`useSuggest`) | `enabled: debouncedQuery.length >= 1` | Tự truyền `AbortSignal` để hủy HTTP cũ khi `debouncedQuery` đổi; `retry: false` với `429`; `meta: { handledCodes: ['RATE_LIMITED'] }` để không bắn lỗi ra `AppGate` |
| `viewerKey` | `string` (`"guest"` hoặc `String(user.id)`) | `AuthSession` (`useSession`) | Phiên hiện hành | Đưa vào React Query key để sau đăng nhập/đăng xuất không dùng nhầm cache gợi ý nhóm Private của người dùng trước |

### 2.2 Kiến trúc phía Server (`vn.ishare.discovery`)

| Tầng | Lớp / Giao diện | Package | Trách nhiệm chính trong M06-01 |
|---|---|---|---|
| Security Filter | `RequestGateFilter` | `vn.ishare.common.controller` | Kiểm bảo trì (`503`), giải mã JWT nếu có, xác thực `AccountGate` và nạp `CurrentUser` (hoặc để `viewerId = null` cho Guest) |
| Controller | `SearchController` | `vn.ishare.discovery.controller` | Tiếp nhận `GET /api/v1/search/suggest?q=...`, trích xuất `viewerIdOrNull()` và IP client (qua `ClientIpResolver` tôn trọng proxy tin cậy), ủy quyền cho `EntitySuggestService` |
| Service (Interface + Impl) | `EntitySuggestService` / `EntitySuggestServiceImpl` | `vn.ishare.discovery.service` | Chuẩn hóa `q` (`trim()`), kiểm ngưỡng `InMemoryRateLimiter` (Guest 30/60s, User 45/60s), gọi `SearchReadRepository.suggest(...)` trong `@Transactional(readOnly = true)`, không gọi `AiService` |
| Shared Rate Limit | `InMemoryRateLimiter`, `DiscoveryLimits` | `vn.ishare.common.service`, `vn.ishare.discovery.service` | Giữ bộ đếm cửa sổ trượt 60s độc lập (`suggest:ip:*`, `suggest:user:*`); ném `BusinessException(RATE_LIMITED)` khi vượt |
| Repository (Read-only SQL) | `SearchReadRepository` | `vn.ishare.discovery.repository` | Lớp `@Repository` dùng `JdbcClient` (không tạo interface, `ARCH-001` §5.6 & §5.16); chạy 4 truy vấn chỉ đọc trên `users`, `tags`, `topics`, `groups`/`group_members` với `immutable_unaccent` + `LOWER` + `LIMIT 3` mỗi loại |
| Exception Advice | `ApiExceptionHandler` | `vn.ishare.common.controller` | Ánh xạ `BusinessException(RATE_LIMITED)` sang `429 application/problem+json` kèm header `Retry-After` và thuộc tính `retryAfterSeconds` |

### 2.3 Ánh xạ thao tác logic → thành phần cài đặt

| Mã thao tác logic | Thành phần cài đặt | Phương thức | Ghi chú kỹ thuật |
|---|---|---|---|
| `A01_debounceAndSuggest` | `SearchBox` + `DiscoveryApi` | `useDebounce(query, 300)` → `useSuggest(debouncedQuery)` → `apiFetch('/search/suggest', { query: { q }, signal })` | Hủy request cũ tự động bằng `AbortSignal` của TanStack Query |
| `A02_cancelSuggestAndShowHistory` | `SearchBox` + `SearchHistoryStore` | `onClear()` → `setQuery("")` + `read()` | Chuyển trạng thái popover sang `SCR-M06-01--empty` |
| `A03_navigateSuggestion` | `SearchBox` + React Router | `onSelectSuggestion(item)` → `navigate(targetUrl)` | Tuyệt đối không gọi `SearchHistoryStore.record()` |
| `S01_suggestEntities` | `SearchController` → `EntitySuggestServiceImpl` | `suggest(q, req)` → `suggest(q, viewerId, clientIp)` | Nếu `q.trim().isEmpty()` trả ngay `SuggestResponse.empty()` mà không tốn truy vấn DB |
| `S02_queryVisibleEntities` | `SearchReadRepository` | `suggestUsers`, `suggestTags`, `suggestTopics`, `suggestGroups` | Đều giới hạn `LIMIT 3` (`DiscoveryLimits.MAX_SUGGEST_PER_TYPE`); sắp xếp ưu tiên khớp tiền tố trước khớp giữa chuỗi (`đề xuất thiết kế`) |
| `S03_checkSuggestRateLimit` | `InMemoryRateLimiter` | `check(key, rule)` | `SUGGEST_GUEST(30, 60s)` cho Guest theo IP; `SUGGEST_USER(45, 60s)` cho User/Mod/Admin theo `userId` |

### 2.4 Ánh xạ dữ liệu (CD / DB) và quy tắc xử lý điểm mở

| Thực thể CD | Bảng / Cột DB đọc (`DB-M01`, `M05`, `M11`) | Điều kiện lọc bắt buộc | Chỉ mục hỗ trợ (`ARCH-001` §5.21) |
|---|---|---|---|
| `User` | `users(id, username, display_name, avatar_url, status, verification_level)` | `status = 'ACTIVE' AND verification_level = 'SETUP_COMPLETED'` AND (`immutable_unaccent(lower(display_name)) LIKE :pattern` OR `lower(username) LIKE :pattern`) | GIN `pg_trgm` trên `immutable_unaccent(lower(display_name))` và `lower(username)` (đang chờ migration bổ sung trong `downstream-changes.md` §1.3) |
| `Tag` | `tags(id, name, status)` | `status = 'ACTIVE'` AND `immutable_unaccent(lower(name)) LIKE :pattern` (`FR-M05-09.02`, `FR-M06-03.04`) | GIN `pg_trgm` trên `immutable_unaccent(lower(name))` |
| `Topic` | `topics(id, name, deleted_at)` | `deleted_at IS NULL` AND `immutable_unaccent(lower(name)) LIKE :pattern` | GIN `pg_trgm` trên `immutable_unaccent(lower(name))` |
| `Group` & `GroupMember` | `groups(id, name, privacy, is_deleted, mod_state)`, `group_members(group_id, user_id)` | `is_deleted = false AND mod_state <> 'HIDDEN'` AND (`privacy = 'PUBLIC'` OR (`:viewerId IS NOT NULL AND EXISTS (SELECT 1 FROM group_members gm WHERE gm.group_id = g.id AND gm.user_id = :viewerId)`)) AND `immutable_unaccent(lower(name)) LIKE :pattern` | GIN `pg_trgm` trên `immutable_unaccent(lower(name))` + PK `(group_id, user_id)` trên `group_members` |

- **Điểm mở / đề xuất thiết kế (đánh dấu rõ):**
  1. **Thứ tự 3 mục trong từng nhóm gợi ý:** `FR-M06` & `SC-M06-001` quy định giới hạn 3 mục/loại nhưng không chốt tiêu chí xếp hạng nội bộ giữa > 3 thực thể cùng khớp. **Đề xuất thiết kế:** ưu tiên khớp tiền tố (`LIKE :prefixPattern`) trước khớp chứa bên trong, hòa theo độ dài tên tăng dần rồi `id ASC` để ổn định.
  2. **Độ dài tối đa tham số `q` cho suggest:** `FR-M06` không quy định giới hạn ký tự đầu vào. **Đề xuất thiết kế:** giới hạn `@Size(max = 200)` (nếu vượt trả `400 VALIDATION_FAILED`) để bảo vệ bộ chỉ mục `pg_trgm` khỏi chuỗi bất thường, đồng thời không cắt chuỗi tìm kiếm học thuật hợp lệ.
  3. **Thoát ký tự wildcard `LIKE`:** `SearchReadRepository` bắt buộc escape `%`, `_`, `\` trước khi ghép `%...%` để gõ ký tự đặc biệt (`C++`, `100%`, `a_b`) khớp đúng nghĩa đen (`SC-M06-001` / `FR-M06`).
