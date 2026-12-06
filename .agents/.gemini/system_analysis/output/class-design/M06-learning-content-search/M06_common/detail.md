<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết phần dùng chung cho M06 — Tìm kiếm nội dung học tập. -->

# M06-00 — Thiết kế chi tiết dùng chung: Tìm kiếm nội dung học tập

## 1. Tổng quan phạm vi và danh sách biến thể đã xác nhận

Tính năng **M06 — Tìm kiếm nội dung học tập** (`discovery` ở tầng 7 backend và feature `discovery` ở frontend) cho phép mọi vai trò (**Guest**, **User**, **Mod**, **Admin**) tra cứu nhanh tên thực thể khi gõ, tìm bài viết (ngữ nghĩa hoặc full-text dự phòng) kèm kết quả phụ, duyệt toàn bộ bài viết theo Chủ đề/Tag/bộ lọc với truy vấn rỗng, và quản lý lịch sử tìm kiếm cục bộ trên trình duyệt.

**Danh sách biến thể đã xác nhận (4 biến thể + 1 phần dùng chung):**

| Luồng / Biến thể | Tác nhân, điểm vào và kết quả nghiệp vụ | Lý do tách biến thể (khác biệt thiết kế) | Phạm vi SC / US | Tài liệu chi tiết & báo cáo |
|---|---|---|---|---|
| **M06-00 Dùng chung** | Mọi vai trò (`ACT-001`, `ACT-002`, `ACT-003`); thanh tìm kiếm `SCR-M06-01`, khung trang `SCR-M06-02`, cổng chặn `RequestGateFilter`, điều kiện đọc `VisiblePostSql` / `FollowingScopeSql`, bộ giới hạn `InMemoryRateLimiter` | Dùng chung lớp biên/component UI, chính sách hiển thị bài, chính sách Guest vs User, bộ đếm tần suất và cơ chế thử lại `TOKEN_EXPIRED` | Dùng chung cho `SC-M06-001`..`SC-M06-006` | Chính tài liệu này |
| **M06-01 Gợi ý khi gõ** (`M06_autocomplete`) | Guest/User/Mod/Admin gõ vào ô tìm kiếm (`SCR-M06-01`) và dừng 300 ms → nhận tối đa 3 mục mỗi loại (Người dùng, Tag, Chủ đề, Nhóm) | Trigger debounce 300 ms từ 1 ký tự; endpoint riêng `GET /api/v1/search/suggest`; ngân sách rate-limit gợi ý tách biệt (Guest 30/phút, User 45/phút); không tìm bài, không gọi AI, không ghi lịch sử | `SC-M06-001`, `UC-M06-001`, `UC-M06-006`, `UC-M06-007`, `UC-M06-021` | [analysis-design.md](../M06_autocomplete/analysis-design.md) · [detail.md](../M06_autocomplete/detail.md) · [report.md](../M06_autocomplete/report.md) |
| **M06-02 Tìm kiếm theo từ khóa** (`M06_query-search`) | Guest/User/Mod/Admin gửi truy vấn có chữ (Enter, nút tìm, hoặc chọn mục lịch sử) hoặc đổi bộ lọc/sắp xếp khi có chữ → trang kết quả hỗn hợp `SCR-M06-02` | Nhánh chọn AI ngữ nghĩa (`AI_ENABLED` & `AI_SEARCH` bật + đã đăng nhập, gọi đồng bộ `AiService.embedQuery` qua OpenAI, thử lại 1 lần sau 2 giây) vs full-text bỏ dấu dự phòng; chấm điểm `0,8×relevance + 0,2×engagement`, giảm hạng `HEAVY ×0,5` khi xếp Liên quan; tập ứng viên tối đa 120 bài + trạng thái `end-cap`; kết quả phụ tối đa 3/loại; Guest có nút `Tìm kiếm thông minh` → popover mời đăng nhập | `SC-M06-002`, `SC-M06-003` (có chữ), `SC-M06-005`, `UC-M06-020`, `UC-M06-002`, `UC-M06-003`, `UC-M06-006`, `UC-M06-007`, `UC-M06-008` | [analysis-design.md](../M06_query-search/analysis-design.md) · [detail.md](../M06_query-search/detail.md) · [report.md](../M06_query-search/report.md) |
| **M06-03 Duyệt bài theo bộ lọc / Trang Chủ đề–Tag** (`M06_filter-browse`) | Guest/User/Mod/Admin mở trang bài của Chủ đề/Tag hoặc chọn ≥ 1 bộ lọc khi `q` rỗng → liệt kê mọi bài khớp trên `SCR-M06-02` | Truy vấn rỗng (`q=""`), **không** gọi AI, **không** tìm kết quả phụ, **không** có tùy chọn sắp xếp `Liên quan` (mặc định `Mới nhất`, đổi được `Nhiều upvote nhất`), **không** giới hạn 120 kết quả (keyset pagination vô hạn), không thêm vào lịch sử; khi lọc đúng 1 Chủ đề có header Chủ đề + số người theo dõi + `TopicFollowButton` | `SC-M06-003` (E15–E20, E23–E26 khi `q` rỗng), `UC-M06-004`, `UC-M06-002`, `UC-M06-006`, `UC-M06-008` | [analysis-design.md](../M06_filter-browse/analysis-design.md) · [detail.md](../M06_filter-browse/detail.md) · [report.md](../M06_filter-browse/report.md) |
| **M06-04 Lịch sử tìm kiếm cục bộ** (`M06_search-history`) | Guest/User/Mod/Admin focus ô tìm kiếm trống (`SCR-M06-01`), chọn mục cũ để gửi ngay, bấm "Xóa toàn bộ", hoặc đăng xuất (`AUT-M06-002`) | **100% phía client (`localStorage`)**, không gọi API ghi/đọc lịch sử máy chủ, không gắn với tài khoản; tối đa 10 chuỗi không trùng, mới nhất trước; chỉ xóa toàn bộ; xóa tự động khi `logout()` (`BR-M06-20`) | `SC-M06-004`, `SC-M06-005`, `SC-M06-006`, `AUT-M06-001`, `AUT-M06-002`, `UC-M06-005`, `UC-M06-009`, `UC-M06-022` | [analysis-design.md](../M06_search-history/analysis-design.md) · [detail.md](../M06_search-history/detail.md) · [report.md](../M06_search-history/report.md) |

## 2. Cơ sở nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Phiên bản | Ngày | Trạng thái | Ghi chú áp dụng |
|---|---|---|---|---|
| `docs/specs/fr/FR-M06.md` | 1.5 | 2026-10-24 | **Đã chốt** | Luật nghiệp vụ gốc (`FR-M06-01`..`05`, `BR-M06-01`..`25`) |
| `docs/specs/us/US-M06.md` | skill 2.3 | 2026-11-24 | **Chờ duyệt** | 3 UC chính, 9 UC con, 2 AUT, 3 RULE |
| `docs/specs/scenarios/M06/SC-M06.md` | skill 1.5 | 2026-11-29 | **Đang soạn** | `SC-M06-001`..`SC-M06-006`, `NOTE-M06-01`..`04`, `TBD-M06-01` |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 | 2026-12-05 | **Bản thiết kế v0.5 — chờ duyệt triển khai** | §5.1–5.7, §5.9, §5.16 (`discovery`), §6, §7.1–7.5 |
| `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | — | 2026-12-05 | **Danh sách chờ áp dụng** | Chỉ mục vật lý HNSW/pg_trgm/unaccent/FTS; đồng bộ bảng đầu `CD-M06` |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M06.md` | 1.0 | 2026-11-20 | **Đã chốt** (lưu ý bảng đầu còn ghi nháp 0.1) | Lớp dẫn xuất `PostSearchStat` kế thừa `Post` (`R-M06-01`) |
| `.agents/.claude/system_analysis/output/data-model/db/DB-M06.md` | 1.0 | 2026-11-22 | **Đã chốt** | Không có bảng riêng (`post_search_stats` bị loại ở bước 5) |
| `DB-M01`, `DB-M03`, `DB-M04`, `DB-M05`, `DB-M07`, `DB-M08`, `DB-M11`, `DB-M12` | 1.0 | 2026-11-22 | **Đã chốt** | Bảng chỉ đọc xuyên module của `SearchReadRepository` |
| `docs/specs/design/screen-inventory.md`, `handoff/routes.md`, `handoff/UI-KIT.md`, `DESIGN.md` | 1.1 / 1.1 / 1.2 / 1.3 | 2026-12-05 | **Đã chốt** | `SCR-M06-01` (4 trạng thái sáng), `SCR-M06-02` (9 trạng thái sáng), `DD-UI-09`, `DD-UI-16`, `DD-UI-46` |
| `docs/resources/design/canvas/giao-dien/project/SCR-M06-*.dc.html` | 2026-12-05 | 2026-12-05 | **Đã chốt** | 13 artboard sáng + 2 artboard tối `default--dark` |
| `source/frontend/src/shared/api.ts`, `shared/auth.ts`, `features/discovery/routes.tsx` | skeleton | — | **Mã nền hiện hành** | `apiFetch`, `ApiError`, `CursorPage<T>`, `refreshOnce()`, `logout()` |

## 3. Các giai đoạn và hợp đồng dùng chung

### 3.1 Giai đoạn S1 — Thanh tìm kiếm toàn cục (`SCR-M06-01`) & phân nhánh điều hướng

Mọi trang người dùng sử dụng `UserLayout` (`SCR-SHARED-01`) đều gắn `SearchBox` (`SCR-M06-01`) ở vùng giữa `AppHeader` (`DD-UI-09`, bo tròn hai đầu, rộng tối đa 560 px).

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control đầu vào, đầu ra hoặc gửi | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M06-004` M1 / `SC-M06-001` M1 / `SC-M06-002` M1 | `SCR-M06-01` (`SearchBoxBoundary`) | `inputQuery` (`in`), `clearInputBtn` (`sub`), `submitSearchAction` (`sub`, Enter), `popoverPanel` (`out`) | `A00_normalizeInput(raw)` (client) → phân nhánh: `trimmed === ""` mở danh sách lịch sử (`M06_search-history`); `trimmed.length >= 1` chạy debounce 300 ms (`M06_autocomplete`); nhấn Enter với `trimmed !== ""` ghi lịch sử cục bộ rồi điều hướng `/search?q=...` (`M06_query-search`) |
| `SC-M06-002` E9 (gửi ô trống / toàn khoảng trắng không bộ lọc) | `SCR-M06-01` → `SCR-M06-02` | `submitSearchAction` (`sub`), `idleHintText` (`out`) | Không ghi lịch sử, không gọi API tìm kiếm; nếu đang ở `/search` không bộ lọc thì giữ trạng thái `idle` với dòng hướng dẫn `"Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài"` (`DD-UI-46` #7) |

| Control và trạng thái FE bàn giao | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn (kiểu, chủ sở hữu, nguồn, reset) | Request hoặc hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Ô nhập tìm kiếm (`SCR-M06-01` mọi trạng thái) | `SearchField` (`role="search"`, `<input role="combobox" aria-expanded aria-controls="goi-y">`) — `onFocus`, `onChange`, `onKeyDown`, `onSubmit` | Hiển thị: `query: string` (placeholder `"Tìm bài viết, Chủ đề, Tag, người dùng, nhóm"`). Ẩn trong `SearchBox`: `isOpen: boolean` (`false` khi mount, `true` khi focus, `false` khi Esc/click ngoài/submit); `debouncedQuery: string` (cập nhật sau 300 ms); `activeIndex: number` (`-1`, di chuyển bằng ArrowUp/ArrowDown, reset khi đổi `query`) | Cục bộ + điều hướng `navigate('/search?q=...')` hoặc `useSuggest(debouncedQuery)` | Mở `Combobox` popover (`is-pop`): lịch sử khi rỗng, gợi ý khi có chữ |
| Nút xóa chữ trong ô (`SearchField`) | `IconButton` (`is-search__clear`) — `onClick` | Hiển thị khi `query.length > 0` | `setQuery("")`, giữ focus vào input | Chuyển popover về danh sách lịch sử (`SCR-M06-01--empty`) |

### 3.2 Giai đoạn S2 — Chính sách hiển thị bài (`VisiblePostSql`), phạm vi Following (`FollowingScopeSql`) và lắp ráp thẻ bài (`PostCardAssembler`)

Hai biến thể `M06_query-search` và `M06_filter-browse` dùng chung lớp truy vấn chỉ đọc xuyên module `SearchReadRepository` (`ARCH-001` §5.6 & §5.16, `JdbcClient`) và các thành phần hạ tầng đọc sau:

| Thao tác dùng chung | Package, lớp và phương thức cài đặt | Đầu vào & đầu ra có kiểu | Bảng/cột DB đọc và quy tắc lọc | Giao dịch và xử lý lỗi |
|---|---|---|---|---|
| Cổng bảo mật & danh tính người xem | `vn.ishare.common.controller.RequestGateFilter#doFilterInternal(...)` → `AccountGate#check(userId, sessionId, path)` | `HttpServletRequest` → `CurrentUser.viewerIdOrNull(): Long?` | Với Guest (không có header `Authorization`): chỉ kiểm `MAINTENANCE_MODE` (`503 MAINTENANCE`), cho đi qua với `viewerId = null`. Với người có Bearer token: kiểm JWT chữ ký/hạn (`401 TOKEN_EXPIRED` / `UNAUTHENTICATED`), kiểm bảo trì (trừ ADMIN), kiểm `sid` còn hiệu lực, đọc vai trò DB hiện tại, kiểm `BANNED` / `ONBOARDING_REQUIRED` / `POLICY_CONSENT_REQUIRED` (`403`) | Filter chạy trước controller; không mở giao dịch ghi |
| Kiểm tra giới hạn tần suất cửa sổ trượt 60 giây | `vn.ishare.common.service.InMemoryRateLimiter#check(String key, RateLimitRule rule)` | `key: String` (`suggest:user:{id}`, `suggest:ip:{ip}`, `search:user:{id}`, `search:ip:{ip}`), `rule: RateLimitRule(limit, Duration.ofSeconds(60))` → `void` | Đếm mốc thời gian trong cửa sổ trượt 60 giây trong bộ nhớ tiến trình (1 instance, `ARCH-001` §5.7.5). Hằng tại `DiscoveryLimits`: `SUGGEST_GUEST(30, 60s)`, `SUGGEST_USER(45, 60s)`, `SEARCH_GUEST(10, 60s)`, `SEARCH_USER(20, 60s)`. **Không** gọi khi tải thêm trang tiếp (`cursor != null`, `FR-M06-02.30`) | Không dùng DB. Vượt ngưỡng ném `BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds", sec)` → `429` + header `Retry-After`; không captcha, không khóa tài khoản (`FR-M06-02.21`) |
| Điều kiện bài đang hiển thị công khai | `vn.ishare.discovery.repository.VisiblePostSql#predicate()` | Tham số SQL `:viewerId` (`Long`, có thể `NULL` với Guest) | Đọc `posts p`, `users u` (`p.author_id = u.id`), `LEFT JOIN groups g ON g.id = p.group_id`: `p.publish_state = 'PUBLISHED' AND p.mod_state = 'NORMAL' AND p.is_removed_from_group = false AND p.is_permanently_deleted = false AND u.status NOT IN ('DEACTIVATED', 'DELETED') AND (p.group_id IS NULL OR (g.is_deleted = false AND g.mod_state <> 'HIDDEN' AND (g.privacy = 'PUBLIC' OR (:viewerId IS NOT NULL AND EXISTS (SELECT 1 FROM group_members gm WHERE gm.group_id = g.id AND gm.user_id = :viewerId)))))` (`FR-M06-02.07`, `02.08`, `02.09`, `02.13`, `BR-M06-11`, `BR-M06-12`). Lưu ý: bài của tác giả `BANNED` vẫn được giữ; Mod/Admin không có ngoại lệ nhóm Private hay tác giả `DEACTIVATED` trong Search (`SC-M06-002` E15, E30, E31) | Chỉ đọc trong `@Transactional(readOnly = true)` |
| Điều kiện bộ lọc `Chỉ nội dung đang theo dõi` | `vn.ishare.discovery.repository.FollowingScopeSql#forSearch()` | Tham số SQL `:viewerId` (bắt buộc khác null; nếu Guest gửi trực tiếp `following=true` qua API → `401 UNAUTHENTICATED` hoặc bỏ qua? Quy ước API: `401 UNAUTHENTICATED`, còn UI chặn ngay bằng Guest prompt) | Đọc `follows f`, `post_topics pt`: `((NOT p.is_anonymous AND EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = :viewerId AND f.followed_user_id = p.author_id)) OR EXISTS (SELECT 1 FROM post_topics pt JOIN follows f ON f.topic_id = pt.topic_id WHERE pt.post_id = p.id AND f.follower_id = :viewerId))`. **Chú ý xung đột SC–ARCH:** `forSearch()` **không** loại bài nhóm Private mà viewer là thành viên (tuân `FR-M06-04.04`, `BR-M06-15`, `SC-M06-003` E10), khác với `forFeed()` của M14 tab Following | Chỉ đọc |
| Chuyển đổi khoảng thời gian theo lịch giờ Việt Nam | `vn.ishare.common.service.BusinessTime` (`startOfDay`, `startOfWeek`, `startOfMonth`) | `timeFilter: SearchTimeRange` (`ALL`, `TODAY`, `THIS_WEEK`, `THIS_MONTH`), `Instant now` → `Instant publishedAfter` (nullable) | Múi giờ `Asia/Ho_Chi_Minh` (`DEC-127`): `TODAY` = 00:00 hôm nay; `THIS_WEEK` = 00:00 thứ Hai tuần hiện tại; `THIS_MONTH` = 00:00 ngày 1 tháng hiện tại; `ALL` = `null` (`FR-M06-04.03`, `BR-M06-15`). So sánh `p.published_at >= :publishedAfter` | Hàm thuần dùng `Clock` |
| Cắt đoạn trích & lắp ráp thẻ bài | `vn.ishare.discovery.service.PostCardAssembler#assemble(List<PostRow> rows, Long viewerId)` + `PostCardAssembler#buildSnippet(String contentJson)` | `List<PostRow>`, `viewerId: Long?` → `List<PostCardView>` | Tách chữ thuần bằng `ContentDocument.plainText(row.content())`; cắt đoạn trích đúng `BR-M06-18` (≤ 150 ký tự giữ nguyên không dấu `…`; > 150 ký tự cắt trước từ bị chia đôi ở vị trí 150 rồi thêm `…`; rỗng → `null`; **không tô sáng**). Ghép tác giả theo lô qua `UserQueryService.findSummaries` + `publicAuthor` (bài ẩn danh → `anonymous = true`, ẩn tác giả; tác giả `BANNED` → `authorBanned = true` để UI hiện nhãn `StatusLabel` `"Tài khoản đã bị khóa"` theo `FR-M06-02.14`). Ghép Chủ đề & Tag hoạt động theo lô qua `ClassificationService.getClassifications(postIds)` | Chỉ đọc; tránh N+1 bằng truy vấn lô |

### 3.3 Giai đoạn S3 — Quy tắc Guest vs Đã đăng nhập & Popover mời đăng nhập (`SCR-M06-02--guest-prompt`)

| Khía cạnh | Guest (`ACT-001`, `viewerId == null`) | Đã đăng nhập (`ACT-002` User / `ACT-003` Mod, Admin) | Căn cứ |
|---|---|---|---|
| Gợi ý khi gõ | Được dùng; 30 lượt/60 giây theo IP; chỉ nhóm Public | Được dùng; 45 lượt/60 giây theo tài khoản; gồm nhóm Private là thành viên | `FR-M06-01.06`, `01.13`, `BR-M06-21`, `BR-M06-25` |
| Phương thức tìm bài | **Luôn full-text** kể cả khi AI bật | Ngữ nghĩa khi `AI_ENABLED` & `AI_SEARCH` đều bật; full-text khi tắt hoặc lỗi | `FR-M06-02.03`..`05`, `02.23`, `BR-M06-23` |
| Công tắc `"Tìm kiếm thông minh"` | **Hiển thị** cạnh Select Sắp xếp (`Switch`, mô tả `"Cần đăng nhập"`, luôn `aria-checked="false"`). Bấm → mở `GuestLoginPromptPopover`, giữ kết quả full-text, kể cả AI tắt | **Không hiển thị** (`FR-M06-02.24`, `BR-M06-23`) | `FR-M06-02.24`, `02.25`, `SC-M06-002` E28 |
| Checkbox `"Chỉ nội dung đang theo dõi"` | **Hiển thị** ở bảng lọc cột phải, luôn `checked = false`. Bấm → mở `GuestLoginPromptPopover`, không đổi URL, không gọi API | Bật/tắt bình thường; đổi giá trị gửi lượt tìm mới (tính 1 lượt gửi) | `FR-M06-04.04`, `04.13`, `SC-M06-003` E24 |
| Giới hạn lượt gửi tìm | 10 lượt/60 giây theo IP (đổi lọc, đổi sort, mở Topic/Tag, chọn lịch sử đều tính) | 20 lượt/60 giây theo tài khoản (Mod/Admin không miễn) | `FR-M06-02.20`, `04.20`, `BR-M06-21` |
| Lịch sử trình duyệt | Lưu tối đa 10 chuỗi trong `localStorage` của thiết bị; xem, chọn gửi, xóa toàn bộ | Như Guest; thêm xóa toàn bộ khi đăng xuất (`AUT-M06-002`) | `FR-M06-05.01`..`10`, `BR-M06-20` |

### 3.4 Thứ tự lời gọi nền chung (Client `apiFetch` retry & Server `RequestGateFilter`)

1. Client component/hook gọi hàm trong `features/discovery/api.ts` → `apiFetch<T>(path, { query, signal })`.
2. `apiFetch` gắn `Authorization: Bearer <token>` nếu `getToken() != null`, gửi `GET /api/v1/search/...` với `AbortSignal` (hủy request cũ khi gõ tiếp hoặc đổi lọc nhanh).
3. Server chạy `SpringSecurity` → `RequestGateFilter`:
   - Nếu bảo trì bật và không phải ADMIN → `503 MAINTENANCE`.
   - Nếu có Bearer token hết hạn → `401 TOKEN_EXPIRED` → `apiFetch` gọi `refreshOnce()` (bọc `navigator.locks("ishare-refresh")`) một lần rồi gửi lại request gốc.
   - Nếu `sid` bị thu hồi → `401 UNAUTHENTICATED` → `AppGate` xóa phiên và chuyển `/login?next=...`.
   - Nếu tài khoản `BANNED` / `ONBOARDING_REQUIRED` / `POLICY_CONSENT_REQUIRED` → `403` → `AppGate` chuyển tới màn tương ứng.
4. Nếu hợp lệ → vào `SearchController` → kiểm `InMemoryRateLimiter` (trừ khi tải thêm `cursor != null`) → thực thi truy vấn đọc ở `SearchService` / `EntitySuggestService` → trả JSON `200 OK`.
5. Nếu lỗi `429 RATE_LIMITED`: màn hình xử lý cục bộ (`meta.handledCodes = ['RATE_LIMITED']`) — `SCR-M06-01` hiện dòng lỗi trong popover (`SCR-M06-01--error`), `SCR-M06-02` hiện trạng thái lỗi kèm nút `"Thử lại"` (`SCR-M06-02--error`).

### 3.5 Điểm mở, giả định và xung đột nguồn dùng chung

| Mã / Chủ đề | Nội dung | Quyết định thiết kế áp dụng |
|---|---|---|
| `NOTE-M06-01` | FR/SC chưa chốt áp bộ lọc trước hay sau khi lấy Top 120 ứng viên | Áp `VisiblePostSql` và mọi bộ lọc hiện hành **trước** khi chọn Top 120 theo `relevanceScore` (đề xuất thiết kế), để kết quả lọc trên Topic/Tag hẹp không bị cắt oan; vẫn giữ đúng quy tắc Top-120-trước-sort cho `newest`/`top` (`FR-M06-04.14`) |
| `NOTE-M06-02` | FR/SC chưa chốt chuẩn hóa hoa/thường/khoảng trắng/dấu khi so trùng lịch sử | `trim()` khoảng trắng hai đầu trước khi kiểm rỗng; so trùng khớp chính xác chuỗi đã `trim()` (không đổi dấu/hoa-thường, không fuzzy) |
| `NOTE-M06-03` | FR/SC chưa chốt cơ chế chống trôi trang khi dữ liệu đổi đồng thời và khóa hòa cuối | Với truy vấn có chữ (`≤ 120` bài): chốt danh sách ID ứng viên vào cursor ở lần tìm đầu, mỗi lần tải trang lọc lại `VisiblePostSql`; với truy vấn rỗng có lọc: keyset cursor với khóa hòa cuối `id DESC` (đề xuất thiết kế) |
| `NOTE-M06-04` | Phụ lục `Q12` cũ nhắc "theo dõi bài", `FR-M06` v1.5 đã bỏ | Chỉ lọc theo người dùng đang theo dõi và Topic đang theo dõi; bài ẩn danh chỉ giữ nếu thuộc Topic đang theo dõi |
| `TBD-M06-01` | SEO/SSR cho trang tìm kiếm công khai hoãn ở MS1 (`OPEN-006`) | SPA thuần phía client, không dựng SSR |
| **Xung đột SC–ARCH #1** | `ARCH-001` §5.16 ghi `FollowingScopeSql` loại bài nhóm Private cho cả tab Following và Search `following=true`; `FR-M06-04.04` & `SC-M06-003` E10 không loại bài nhóm Private của thành viên | Tách `FollowingScopeSql.forSearch()` (giữ nhóm Private nếu là thành viên qua `VisiblePostSql`) và `FollowingScopeSql.forFeed()` (loại nhóm Private cho M14). Đề xuất cập nhật `ARCH-001` §5.16 |
| **Sai lệch UI–ARCH #1** | `SCR-M06-02--long` hiện `"46 người theo dõi"` và `TopicFollowButton` khi lọc đúng 1 Chủ đề, nhưng `GET /api/v1/topics` trong `ARCH-001` §5.10 chưa nêu `followerCount`/`following` | Bổ sung `activeTopic: TopicHeaderView?` (id, name, followerCount, following) trong `SearchResponse` khi lọc đúng 1 Topic (đề xuất thiết kế) |
| **Sai lệch UI–ARCH #2** | Artboard `SCR-M06-02` vẽ bộ lọc Tag bằng `<select>`, nhưng Tag là từ khóa tự do có thể rất nhiều | Giữ giao diện cột lọc nhất quán; nạp danh sách Tag hoạt động từ `GET /api/v1/tags` (hoặc nâng cấp sang `Combobox` có gõ lọc khi danh sách dài — đề xuất thiết kế) |

---

## 4. Sơ đồ lớp phân tích chuẩn (dùng chung cho 4 biến thể)

Sơ đồ dưới đây mô tả các lớp biên logic, bộ điều phối nghiệp vụ logic và thực thể tham gia của toàn bộ M06 ở mức phân tích (không gắn kiểu triển khai framework). Thực thể `PostSearchStat` kế thừa `Post` theo `CD-M06` (`R-M06-01`); các thực thể còn lại đều là thực thể chỉ đọc thuộc module khác (`M01`, `M03`, `M04`, `M05`, `M07`, `M08`, `M10`, `M11`, `M12`).

```mermaid
classDiagram
    class SearchBoxBoundary {
        <<boundary>>
        +queryText
        +suggestionGroups
        +recentQueries
        +rateLimitError
        +focusInput()
        +typeQuery(text)
        +submitQuery(text)
        +selectSuggestion(target)
        +selectHistoryItem(text)
        +clearAllHistory()
    }

    class SearchResultBoundary {
        <<boundary>>
        +queryText
        +selectedTopic
        +selectedTag
        +selectedTimeRange
        +followingOnly
        +selectedSort
        +activeTopicHeader
        +secondaryResults
        +postResults
        +isEndCapped
        +isIdle
        +loadMorePosts()
        +changeFilter(filter)
        +changeSort(sort)
        +clearFilters()
        +clickSmartSearchAsGuest()
        +clickFollowingAsGuest()
    }

    class GuestLoginPromptBoundary {
        <<boundary>>
        +promptTitle
        +promptMessage
        +goToLogin()
        +goToRegister()
        +closePrompt()
    }

    class SearchHistoryItem {
        <<local-entity>>
        +queryText
        +position
    }

    class SearchRateBudget {
        <<transient>>
        +kind
        +subjectKey
        +windowTimestamps
    }

    class Post {
        <<entity M03>>
        +title
        +contentText
        +publishState
        +modState
        +publishedAt
        +isAnonymous
        +isRemovedFromGroup
        +embedding
    }

    class PostSearchStat {
        <<derived M06>>
        +relevanceScore
        +engagementRaw
        +engagementScore
        +finalScore
        +snippet
    }

    class User {
        <<entity M01>>
        +username
        +displayName
        +avatarUrl
        +status
        +verificationLevel
        +role
    }

    class UserWarningStatus {
        <<entity M08>>
        +warningCount
        +probationEndsAt
    }

    class Topic {
        <<entity M05>>
        +name
        +deletedAt
    }

    class Tag {
        <<entity M05>>
        +name
        +status
    }

    class Group {
        <<entity M11>>
        +name
        +privacy
        +modState
        +isDeleted
    }

    class GroupMember {
        <<entity M11>>
        +role
    }

    class Follow {
        <<entity M07>>
        +followedAt
    }

    class Upvote {
        <<entity M12>>
        +upvotedAt
    }

    class Comment {
        <<entity M04>>
        +modState
        +deletedAt
    }

    class ConfigSwitch {
        <<entity M10>>
        +name
        +status
    }

    SearchBoxBoundary --> SearchResultBoundary : navigates on submit
    SearchBoxBoundary "1" --> "0..10" SearchHistoryItem : manages locally
    SearchResultBoundary --> GuestLoginPromptBoundary : opens for Guest

    Post <|-- PostSearchStat : R-M06-01
    User "1" --> "0..*" Post : authors
    User "1" --> "0..1" UserWarningStatus : has restriction
    Group "0..1" <-- "0..*" Post : belongs to
    Group "1" --> "0..*" GroupMember : has members
    User "1" --> "0..*" GroupMember : joins
    Post "0..*" --> "1..3" Topic : categorized by
    Post "0..*" --> "0..5" Tag : tagged with
    Post "1" --> "0..*" Upvote : receives
    Post "1" --> "0..*" Comment : has
    User "1" --> "0..*" Follow : follows user or topic
    Topic "0..1" <-- "0..*" Follow : followed topic

    SearchBoxBoundary ..> SearchRateBudget : checks suggest quota
    SearchResultBoundary ..> SearchRateBudget : checks search quota
    SearchResultBoundary ..> ConfigSwitch : checks AI switches
    SearchResultBoundary ..> PostSearchStat : displays ranked posts
```
![Sơ đồ lớp phân tích chuẩn cho toàn bộ M06](diagrams/m06-00-analysis-classes.svg)

---

## 5. Sơ đồ lớp Client chuẩn (dùng chung cho `SCR-M06-01` và `SCR-M06-02`)

Sơ đồ dưới đây chuẩn hóa toàn bộ component UI (`UI-KIT.md` v1.2), trạng thái hiển thị vs trạng thái ẩn, store `localStorage` và lớp gọi API (`source/frontend/src/shared/api.ts`, `shared/auth.ts`, `features/discovery/api.ts`) dùng chung cho 4 biến thể của M06.

```mermaid
classDiagram
    class UserLayout {
        +renderHeader()
    }

    class SearchBox {
        <<SCR-M06-01>>
        +query: string
        +isOpen: boolean
        +debouncedQuery: string
        +activeIndex: number
        +historyItems: string[]
        +onFocus()
        +onChange(value: string)
        +onSubmit(e: FormEvent)
        +onSelectSuggestion(item: SuggestItem)
        +onSelectHistory(q: string)
        +onClearHistory()
        +onKeyDown(e: KeyboardEvent)
    }

    class SearchField {
        <<UI-KIT>>
        +value: string
        +placeholder: string
        +onChange(v: string)
        +onClear()
        +onSubmit()
    }

    class Combobox {
        <<UI-KIT>>
        +open: boolean
        +activeIndex: number
        +emptyText: string
        +errorText: string
        +onSelect(option)
    }

    class SearchHistoryStore {
        <<client localStorage>>
        +STORAGE_KEY: string
        +MAX_ITEMS: number
        +read(): string[]
        +record(rawQuery: string): string[]
        +clear(): void
    }

    class AuthSession {
        <<shared/auth.ts>>
        +status: SessionStatus
        +user: SessionUser
        +getToken(): string
        +useSession(): SessionState
        +refreshOnce(): Promise~boolean~
        +logout(): Promise~void~
    }

    class SearchPage {
        <<SCR-M06-02>>
        +q: string
        +topicId: number
        +tagName: string
        +timeRange: SearchTimeRange
        +followingOnly: boolean
        +sort: SearchSort
        +guestPromptAnchor: string
        +reachedCapMessageVisible: boolean
        +onFilterChange(patch: Partial~SearchParams~)
        +onSortChange(sort: SearchSort)
        +onClearFilters()
        +onGuestFeatureClick(source: string)
        +onLoadMore()
        +onRetry()
    }

    class TopicHeaderBar {
        +topic: TopicHeaderView
        +render()
    }

    class TopicFollowButton {
        <<interaction>>
        +topicId: number
        +following: boolean
        +isPending: boolean
        +onToggle()
    }

    class GuestLoginPromptPopover {
        +open: boolean
        +title: string
        +message: string
        +nextUrl: string
        +onClose()
        +onLoginClick()
        +onRegisterClick()
    }

    class SecondaryResultsCard {
        +users: UserSuggestItem[]
        +tags: TagSuggestItem[]
        +topics: TopicSuggestItem[]
        +groups: GroupSuggestItem[]
        +hasAny(): boolean
    }

    class SearchFilterPanel {
        +topics: TopicRef[]
        +tags: TagRef[]
        +selectedTopicId: number
        +selectedTagName: string
        +selectedTimeRange: SearchTimeRange
        +followingOnly: boolean
        +isGuest: boolean
        +onChange(patch: Partial~SearchParams~)
        +onGuestFollowingClick()
        +onClearAll()
    }

    class FeedList {
        +posts: PostCardView[]
        +hasNextPage: boolean
        +isFetchingNextPage: boolean
        +isCapped: boolean
        +showEndCapNotice: boolean
        +onReachEnd()
    }

    class PostCard {
        <<UI-KIT>>
        +post: PostCardView
        +headingLevel: number
        +showGroup: boolean
    }

    class DiscoveryApi {
        <<features/discovery/api.ts>>
        +suggest(q: string, signal?: AbortSignal): Promise~SuggestResponse~
        +searchPosts(params: SearchParams, cursor?: string, signal?: AbortSignal): Promise~SearchResponse~
        +useSuggest(q: string)
        +useSearchPosts(params: SearchParams)
    }

    class ApiClient {
        <<shared/api.ts>>
        +API_BASE: string
        +apiFetch~T~(path: string, opts?: RequestOptions): Promise~T~
        +onGlobalError(cb: GlobalErrorListener)
    }

    UserLayout *-- SearchBox : mounts in AppHeader
    SearchBox *-- SearchField : renders input
    SearchBox *-- Combobox : renders popover
    SearchBox --> SearchHistoryStore : reads writes clears
    SearchBox --> DiscoveryApi : calls useSuggest
    AuthSession --> SearchHistoryStore : clears on logout

    SearchPage *-- TopicHeaderBar : renders when single topic
    TopicHeaderBar *-- TopicFollowButton : mounts toggle
    SearchPage *-- GuestLoginPromptPopover : opens for Guest
    SearchPage *-- SecondaryResultsCard : renders when query has text
    SearchPage *-- SearchFilterPanel : renders in right aside
    SearchPage *-- FeedList : renders main results
    FeedList *-- PostCard : renders each post
    SearchPage --> DiscoveryApi : calls useSearchPosts
    SearchPage --> AuthSession : reads isGuest
    DiscoveryApi --> ApiClient : delegates HTTP
    ApiClient --> AuthSession : gets token and refreshes
```
![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](diagrams/m06-00-client-classes.svg)

---

## 6. Sơ đồ lớp hạ tầng Server dùng chung & tuần tự cổng bảo mật

### 6.1 Hạ tầng Server dùng chung (`common` + `discovery`)

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -featureSwitchService: FeatureSwitchService
        -accountGate: AccountGate
        -problemWriter: ProblemWriter
        #doFilterInternal(req, res, chain): void
    }

    class AccountGate {
        <<interface common>>
        +check(userId: long, sessionId: long, path: String): GateResult
    }

    class CurrentUser {
        <<common>>
        +id: long
        +sessionId: long
        +role: String
        +viewerIdOrNull(): Long
        +find(): Optional~CurrentUser~
    }

    class ApiExceptionHandler {
        <<RestControllerAdvice>>
        +handleBusiness(ex: BusinessException): ResponseEntity~ProblemDetail~
        +handleValidation(ex: MethodArgumentNotValidException): ResponseEntity~ProblemDetail~
        +handleUnexpected(ex: Exception): ResponseEntity~ProblemDetail~
    }

    class InMemoryRateLimiter {
        <<common.service>>
        -buckets: ConcurrentMap~String, SlidingWindow~
        -clock: Clock
        +check(key: String, rule: RateLimitRule): void
        +tryAcquire(key: String, rule: RateLimitRule): boolean
    }

    class DiscoveryLimits {
        <<discovery.service>>
        +PAGE_SIZE: int
        +MAX_CANDIDATES: int
        +MAX_SUGGEST_PER_TYPE: int
        +SUGGEST_GUEST: RateLimitRule
        +SUGGEST_USER: RateLimitRule
        +SEARCH_GUEST: RateLimitRule
        +SEARCH_USER: RateLimitRule
    }

    class BusinessTime {
        <<common.service>>
        -clock: Clock
        -zone: ZoneId
        +startOfDay(t: Instant): Instant
        +startOfWeek(t: Instant): Instant
        +startOfMonth(t: Instant): Instant
    }

    class VisiblePostSql {
        <<discovery.repository>>
        +predicate(): String
    }

    class FollowingScopeSql {
        <<discovery.repository>>
        +forSearch(): String
        +forFeed(): String
    }

    class PostCardAssembler {
        <<discovery.service>>
        -userQueryService: UserQueryService
        -classificationService: ClassificationService
        -interactionQueryService: InteractionQueryService
        +assemble(rows: List~PostRow~, viewerId: Long): List~PostCardView~
        +buildSnippet(contentJson: String): String
    }

    class Cursors {
        <<common>>
        +encode(time: Instant, id: long): String
        +encode(score: long, time: Instant, id: long): String
        +encodeCandidateSlice(ids: List~Long~, offset: int, capped: boolean): String
        +decode(cursor: String): Position
    }

    RequestGateFilter --> AccountGate : checks session and account
    RequestGateFilter ..> CurrentUser : populates SecurityContext
    InMemoryRateLimiter ..> DiscoveryLimits : enforces rules
    PostCardAssembler ..> VisiblePostSql : paired with read rows
```
![Sơ đồ lớp hạ tầng Server dùng chung của M06](diagrams/m06-00-server-shared-classes.svg)

### 6.2 Tuần tự dùng chung: `apiFetch` thử lại `TOKEN_EXPIRED` và chuyển lỗi toàn cục sang `AppGate`

```mermaid
sequenceDiagram
    autonumber
    participant C as DiscoveryApi (React Query)
    participant A as apiFetch (shared/api.ts)
    participant Auth as shared/auth.ts
    participant Gate as AppGate
    participant S as Server (/api/v1/search/**)

    C->>A: apiFetch("/search/...", { query, signal })
    A->>Auth: getToken()
    Auth-->>A: accessToken (hoặc null nếu Guest)
    A->>S: GET /api/v1/search/... [Authorization: Bearer ...]
    alt 200 OK
        S-->>A: 200 JSON payload
        A-->>C: resolved typed response
    else 401 TOKEN_EXPIRED
        S-->>A: 401 application/problem+json (code=TOKEN_EXPIRED)
        A->>Auth: refreshOnce()
        Note over Auth: navigator.locks("ishare-refresh") chống 2 tab refresh cùng lúc
        Auth->>S: POST /api/v1/auth/refresh (cookie ISHARE_RT)
        alt Refresh thành công
            S-->>Auth: 200 { accessToken, user } + Set-Cookie mới
            Auth-->>A: true
            A->>S: Gửi lại GET /api/v1/search/... [Bearer mới]
            S-->>A: 200 JSON payload
            A-->>C: resolved typed response
        else Refresh thất bại
            S-->>Auth: 401 REFRESH_TOKEN_INVALID
            Auth->>Auth: clearSession()
            Auth-->>A: false
            A->>Gate: emitGlobal(ApiError 401 UNAUTHENTICATED)
            A-->>C: throw ApiError(401, UNAUTHENTICATED)
        end
    else 403 / 503 lỗi toàn hệ thống (MAINTENANCE, ACCOUNT_BANNED, ONBOARDING_REQUIRED, POLICY_CONSENT_REQUIRED)
        S-->>A: 403/503 application/problem+json
        A->>Gate: emitGlobal(ApiError)
        Note over Gate: Chuyển trang bảo trì, /banned, /register/setup hoặc mở PolicyConsentGate
        A-->>C: throw ApiError
    else 429 RATE_LIMITED hoặc 400 VALIDATION_FAILED
        S-->>A: 429/400 application/problem+json
        Note over C: Màn hình tự xử lý cục bộ qua meta.handledCodes (không nhảy AppGate)
        A-->>C: throw ApiError(status, code, detail, extra)
    end
```
![Tuần tự dùng chung: apiFetch retry TOKEN_EXPIRED và cổng lỗi toàn cục](diagrams/m06-00-fe-auth-retry-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Khởi phát yêu cầu HTTP từ tầng API của feature `discovery`:** `DiscoveryApi` (thông qua hook React Query `useSuggest` hoặc `useSearchPosts`) gọi `apiFetch("/search/...", { query, signal })` trong `shared/api.ts`, truyền kèm tham số truy vấn và `AbortSignal` để có thể hủy ngay request cũ khi người dùng gõ tiếp hoặc đổi bộ lọc.
2. **Đọc access token hiện hành từ bộ quản lý phiên:** `apiFetch` gọi `shared/auth.ts.getToken()` để kiểm tra người dùng hiện tại đã đăng nhập hay đang ở chế độ Guest.
3. **Nhận kết quả token phiên:** `shared/auth.ts` trả về chuỗi `accessToken` trong bộ nhớ (nếu đã đăng nhập) hoặc `null` (nếu là Guest chưa xác thực).
4. **Gửi yêu cầu HTTP tới máy chủ tìm kiếm:** `apiFetch` gửi `GET /api/v1/search/...` tới `Server`, tự động đính kèm header `Authorization: Bearer <accessToken>` khi có token (Guest gửi yêu cầu không có header này).
5. **Nhánh `200 OK` — Nhận dữ liệu hợp lệ từ máy chủ:** Khi request vượt qua `RequestGateFilter` và xử lý thành công, `Server` trả `200 OK` kèm JSON payload của `SuggestResponse` hoặc `SearchResponse`.
6. **Giải mã và trả kết quả về `DiscoveryApi`:** `apiFetch` parse JSON thành đối tượng typed response và trả Promise hoàn tất cho `DiscoveryApi` để cập nhật cache React Query và giao diện.
7. **Nhánh `401 TOKEN_EXPIRED` — Access token đã hết hạn:** Khi người dùng đăng nhập gửi kèm Bearer token quá hạn, `Server` (qua `RequestGateFilter`) từ chối với mã `401` định dạng `application/problem+json` mang `code = "TOKEN_EXPIRED"`.
8. **Kích hoạt làm mới phiên tập trung (`refreshOnce`):** `apiFetch` không đẩy lỗi ngay ra UI mà gọi `shared/auth.ts.refreshOnce()` để tự động xin cấp lại access token mới trước khi thử lại request gốc.
9. **Gọi endpoint làm mới token có khóa liên tab:** `shared/auth.ts` dùng khóa `navigator.locks("ishare-refresh")` nhằm ngăn nhiều tab hoặc nhiều request song song cùng xoay vòng refresh token, rồi gửi `POST /api/v1/auth/refresh` kèm HttpOnly cookie `ISHARE_RT` tới `Server`.
10. **Nhánh `Refresh thành công` — Nhận phiên mới từ máy chủ:** `Server` xác thực cookie `ISHARE_RT`, xoay vòng refresh token mới qua header `Set-Cookie` và trả `200 OK` chứa `{ accessToken, user }` mới.
11. **Xác nhận làm mới thành công về `apiFetch`:** `shared/auth.ts` cập nhật `accessToken` mới vào bộ nhớ và trả `true` về `apiFetch` để kích hoạt lượt gửi lại.
12. **Gửi lại yêu cầu tìm kiếm gốc với Bearer mới:** `apiFetch` tự động phát lại đúng request `GET /api/v1/search/...` ban đầu cùng header `Authorization: Bearer` mới (chỉ thử lại tối đa 1 lần).
13. **Nhận dữ liệu thành công ở lượt thử lại:** `Server` xử lý yêu cầu hợp lệ và trả `200 OK` cùng JSON payload.
14. **Trả kết quả về `DiscoveryApi` một cách trong suốt:** `apiFetch` giải mã JSON và trả về `DiscoveryApi`, giúp người dùng không bị gián đoạn thao tác tìm kiếm hay gợi ý.
15. **Nhánh `Refresh thất bại` — Refresh token không còn hiệu lực:** Nếu phiên đã bị thu hồi hoặc `ISHARE_RT` hết hạn, `Server` trả `401` với `code = "REFRESH_TOKEN_INVALID"`.
16. **Dọn trạng thái phiên cục bộ:** `shared/auth.ts` gọi `clearSession()` để xóa `accessToken` và thông tin người dùng hiện hành trên trình duyệt.
17. **Báo làm mới thất bại về `apiFetch`:** `shared/auth.ts` trả `false` cho `apiFetch` để ngừng thử lại.
18. **Phát sự kiện lỗi xác thực tới `AppGate`:** `apiFetch` gọi `emitGlobal(ApiError 401 UNAUTHENTICATED)` báo cho `AppGate` điều hướng người dùng sang trang đăng nhập kèm tham số `next`.
19. **Ném ngoại lệ `ApiError(401, UNAUTHENTICATED)` về React Query:** `apiFetch` ném `ApiError` về `DiscoveryApi` để kết thúc trạng thái loading của truy vấn hiện tại.
20. **Nhánh `403 / 503 lỗi toàn hệ thống` — Tài khoản hoặc hệ thống bị chặn:** Khi `Server` phát hiện chế độ bảo trì (`503 MAINTENANCE`) hoặc trạng thái tài khoản cần xử lý (`403 ACCOUNT_BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`), máy chủ trả `application/problem+json` tương ứng.
21. **Chuyển tiếp lỗi toàn cục sang `AppGate`:** `apiFetch` gọi `emitGlobal(ApiError)` để `AppGate` chuyển người dùng tới trang bảo trì, `/banned`, `/register/setup` hoặc mở hộp thoại `PolicyConsentGate`.
22. **Ném `ApiError` về `DiscoveryApi`:** `apiFetch` ném ngoại lệ về cho caller để dừng luồng render kết quả tìm kiếm.
23. **Nhánh `429 RATE_LIMITED` hoặc `400 VALIDATION_FAILED` — Lỗi nghiệp vụ xử lý tại chỗ:** Khi vượt hạn mức tần suất hoặc tham số truy vấn sai, `Server` trả `429` (kèm `Retry-After`) hoặc `400` dạng `application/problem+json`.
24. **Ném `ApiError` để màn hình tự xử lý cục bộ:** Vì mã lỗi đã được khai báo trong `meta.handledCodes` của React Query, `apiFetch` không đẩy sang `AppGate` mà ném `ApiError(status, code, detail, extra)` về `DiscoveryApi` để `SearchBox` (`SCR-M06-01--error`) hoặc `SearchPage` (`SCR-M06-02--error`) tự hiển thị thông báo tại chỗ.

<!-- sequence-steps:authored:end -->
