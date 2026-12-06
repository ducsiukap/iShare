<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-01 — Gợi ý thực thể khi gõ. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 1: Gợi ý thực thể khi gõ)

Biến thể **M06-01** phụ trách chức năng gợi ý nhanh thực thể trên thanh tìm kiếm toàn cục `SCR-M06-01` khi người dùng nhập từ 1 ký tự trở lên và dừng gõ 300 ms (`SC-M06-001`, `FR-M06-01`). Luồng này tách biệt khỏi tìm kiếm bài viết về endpoint (`GET /api/v1/search/suggest`), hạn mức tần suất (Guest 30 lượt/60 giây, User/Mod/Admin 45 lượt/60 giây), không gọi AI và không ghi lịch sử tìm kiếm khi chọn mục gợi ý. Chi tiết đầy đủ các bảng kiểm chứng và phần dùng chung nằm tại [detail.md](detail.md) và [M06_common/detail.md](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

#### a) Phía Client (`SCR-M06-01` trên kiến trúc dùng chung M06)

Phía Client tái sử dụng khung lớp chuẩn của M06, trong đó biến thể M06-01 vận hành trực tiếp chuỗi `UserLayout` → `SearchBox` (`SearchField`, `Combobox`) → `DiscoveryApi` (`useSuggest`) → `ApiClient` (`apiFetch`) cùng `AuthSession` (cung cấp `viewerKey` để tách cache gợi ý nhóm Private giữa Guest và người đăng nhập).

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

#### b) Phía Server (`vn.ishare.discovery` — nhánh Suggest)

Phía Server sử dụng kiến trúc read-only xuyên module đã được phê duyệt trong `ARCH-001` §5.16: `SearchController` tiếp nhận yêu cầu, `EntitySuggestServiceImpl` kiểm tra ngưỡng cửa sổ trượt 60 giây tại `InMemoryRateLimiter` rồi gọi `SearchReadRepository` (`JdbcClient`) truy vấn tối đa 3 bản ghi cho mỗi nhóm (`users`, `tags`, `topics`, `groups`) với điều kiện lọc quyền xem và bỏ dấu tiếng Việt `immutable_unaccent`.

![Sơ đồ lớp Server cho biến thể M06-01 Gợi ý thực thể khi gõ](diagrams/m06-01-server-classes.svg)

| Lớp / Thành phần | Vai trò tóm tắt |
|---|---|
| `SearchBox`, `SearchField`, `Combobox` | Thu nhận chuỗi gõ, debounce 300 ms, hủy request cũ bằng `AbortSignal`, tô đậm khớp không dấu và điều hướng khi chọn mục |
| `SearchController` | Điểm vào `GET /api/v1/search/suggest?q=...`, trích xuất `viewerIdOrNull()` và IP client |
| `EntitySuggestServiceImpl` | Kiểm tra hạn mức gợi ý (`30/60s` Guest, `45/60s` User/Mod/Admin), chuẩn hóa chuỗi thoát wildcard `LIKE`, tổng hợp `SuggestResponse` trong giao dịch chỉ đọc |
| `SearchReadRepository` | Truy vấn chỉ đọc trên `users` (`ACTIVE` + `SETUP_COMPLETED`), `tags` (`ACTIVE`), `topics` (chưa xóa), `groups` (`PUBLIC` hoặc `PRIVATE` có `group_members` khớp `viewerId`) |

### 5.6.3. Biểu đồ tuần tự

#### a) Tuần tự phía Client

Luồng Client bảo đảm độ trễ 300 ms chống gửi thừa, tự động hủy yêu cầu cũ khi gõ tiếp, xử lý tại chỗ trạng thái không có gợi ý (`SCR-M06-01--no-result`) và lỗi quá tần suất (`SCR-M06-01--error`) mà không làm gián đoạn thao tác nhấn Enter để tìm bài viết.

![Biểu đồ tuần tự phía Client cho biến thể M06-01 Gợi ý thực thể khi gõ](diagrams/m06-01-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người dùng (Guest/User)` → `SearchBox (SCR-M06-01)` — `Gõ ký tự vào SearchField (vd. "toan")`
2. `SearchBox (SCR-M06-01)` → `SearchBox (SCR-M06-01)` — `Cập nhật query, đặt lại timer debounce 300 ms`
3. `SearchBox (SCR-M06-01)` → `DiscoveryApi (useSuggest)` — `Hủy timer và AbortSignal yêu cầu đang chờ` · Nhánh `Xóa hết chữ hoặc chỉ còn khoảng trắng`
4. `SearchBox (SCR-M06-01)` → `Combobox Popover` — `Chuyển về danh sách lịch sử cục bộ (SCR-M06-01--empty)`
5. `SearchBox (SCR-M06-01)` → `DiscoveryApi (useSuggest)` — `Kích hoạt useSuggest(debouncedQuery, viewerKey)` · Nhánh `Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)`
6. `DiscoveryApi (useSuggest)` → `Server (/api/v1/search/suggest)` — `GET /api/v1/search/suggest?q=toan [Bearer tùy chọn]`
   - Ngữ cảnh: `Hủy request trước qua AbortSignal nếu còn dang dở`
7. `Server (/api/v1/search/suggest)` → `DiscoveryApi (useSuggest)` — `200 SuggestResponse (users, tags, topics, groups)` · Nhánh `Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)` → `200 OK có ít nhất 1 mục gợi ý`
8. `DiscoveryApi (useSuggest)` → `SearchBox (SCR-M06-01)` — `Trả dữ liệu gợi ý`
9. `SearchBox (SCR-M06-01)` → `Combobox Popover` — `Render các nhóm không rỗng, tô đậm chuỗi khớp và dòng chân Enter`
10. `Người dùng (Guest/User)` → `Combobox Popover` — `Bấm chọn User / Tag / Topic / Group` · Nhánh `Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)` → `200 OK có ít nhất 1 mục gợi ý` → `Người dùng chọn một mục gợi ý`
11. `Combobox Popover` → `SearchBox (SCR-M06-01)` — `onSelectSuggestion(item)`
12. `SearchBox (SCR-M06-01)` → `React Router` — `navigate(/u/... | /search?tag=... | /search?topic=... | /g/...)`
   - Ngữ cảnh: `Không gọi SearchHistoryStore.record() (BR-M06-20)`
13. `Server (/api/v1/search/suggest)` → `DiscoveryApi (useSuggest)` — `200 { users:[], tags:[], topics:[], groups:[] }` · Nhánh `Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)` → `200 OK cả 4 danh sách đều rỗng`
14. `DiscoveryApi (useSuggest)` → `SearchBox (SCR-M06-01)` — `Trả dữ liệu rỗng`
15. `SearchBox (SCR-M06-01)` → `Combobox Popover` — `Hiện SCR-M06-01--no-result ("Không có gợi ý cho ...")`
16. `Server (/api/v1/search/suggest)` → `DiscoveryApi (useSuggest)` — `429 application/problem+json (Retry-After)` · Nhánh `Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)` → `429 RATE_LIMITED (vượt 30/phút Guest hoặc 45/phút User)`
17. `DiscoveryApi (useSuggest)` → `SearchBox (SCR-M06-01)` — `ApiError(429, RATE_LIMITED) (xử lý cục bộ, không nhảy AppGate)`
18. `SearchBox (SCR-M06-01)` → `Combobox Popover` — `Hiện SCR-M06-01--error ("Quá nhiều yêu cầu tìm kiếm...")`
   - Ngữ cảnh: `Người dùng vẫn có thể nhấn Enter để gửi tìm bài viết`

<!-- sequence-steps:end -->

#### b) Tuần tự phía Server

Luồng Server chạy hoàn toàn đồng bộ trên PostgreSQL (không gọi AI, không ghi dữ liệu), tách riêng hạn mức `suggest:*` khỏi `search:*`, và trả về `429 application/problem+json` kèm `Retry-After` thông qua `@RestControllerAdvice` (`ApiExceptionHandler`) khi vượt ngưỡng.

![Biểu đồ tuần tự phía Server cho biến thể M06-01 Gợi ý thực thể khi gõ](diagrams/m06-01-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client (DiscoveryApi)` → `RequestGateFilter` — `GET /api/v1/search/suggest?q=toan`
2. `RequestGateFilter` → `RequestGateFilter` — `Kiểm bảo trì và xác thực Bearer (nếu có)`
3. `RequestGateFilter` → `SearchController` — `Chuyển tiếp request cùng SecurityContext (viewerId hoặc null)`
4. `SearchController` → `SearchController` — `Trích xuất viewerIdOrNull() và clientIp`
5. `SearchController` → `EntitySuggestServiceImpl` — `suggest("toan", viewerId, clientIp)`
6. `EntitySuggestServiceImpl` → `EntitySuggestServiceImpl` — `Chuẩn hóa rawQuery.trim()`
7. `EntitySuggestServiceImpl` → `SearchController` — `SuggestResponse.empty()` · Nhánh `Chuỗi sau trim rỗng`
8. `SearchController` → `Client (DiscoveryApi)` — `200 { users:[], tags:[], topics:[], groups:[] }`
9. `EntitySuggestServiceImpl` → `InMemoryRateLimiter` — `check(key, Guest 30/60s hoặc User 45/60s)` · Nhánh `Có ký tự hợp lệ`
10. `InMemoryRateLimiter` → `EntitySuggestServiceImpl` — `ném BusinessException(RATE_LIMITED, retryAfterSeconds)` · Nhánh `Có ký tự hợp lệ` → `Vượt ngưỡng tần suất gợi ý`
11. `SearchController` → `Client (DiscoveryApi)` — `429 application/problem+json + Header Retry-After`
   - Ngữ cảnh: `Spring @RestControllerAdvice (ApiExceptionHandler) bắt ngoại lệ`
12. `InMemoryRateLimiter` → `EntitySuggestServiceImpl` — `hợp lệ` · Nhánh `Có ký tự hợp lệ` → `Trong ngưỡng cho phép`
13. `EntitySuggestServiceImpl` → `SearchReadRepository` — `suggestUsers(contains, prefix, 3)`
   - Ngữ cảnh: `Không gọi AiService, mở giao dịch chỉ đọc`
14. `SearchReadRepository` → `PostgreSQL` — `SELECT users (ACTIVE và SETUP_COMPLETED, unaccent) LIMIT 3`
15. `PostgreSQL` → `SearchReadRepository` — `List~UserSuggestItem~`
16. `EntitySuggestServiceImpl` → `SearchReadRepository` — `suggestTags(contains, prefix, 3)`
17. `SearchReadRepository` → `PostgreSQL` — `SELECT tags (status = ACTIVE, unaccent) LIMIT 3`
18. `PostgreSQL` → `SearchReadRepository` — `List~TagSuggestItem~`
19. `EntitySuggestServiceImpl` → `SearchReadRepository` — `suggestTopics(contains, prefix, 3)`
20. `SearchReadRepository` → `PostgreSQL` — `SELECT topics (deleted_at IS NULL, unaccent) LIMIT 3`
21. `PostgreSQL` → `SearchReadRepository` — `List~TopicSuggestItem~`
22. `EntitySuggestServiceImpl` → `SearchReadRepository` — `suggestGroups(contains, prefix, viewerId, 3)`
23. `SearchReadRepository` → `PostgreSQL` — `SELECT groups (PUBLIC hoặc PRIVATE có viewerId trong group_members) LIMIT 3`
24. `PostgreSQL` → `SearchReadRepository` — `List~GroupSuggestItem~`
25. `SearchReadRepository` → `EntitySuggestServiceImpl` — `Tổng hợp 4 danh sách (mỗi loại 0..3 mục)`
26. `EntitySuggestServiceImpl` → `SearchController` — `SuggestResponse`
27. `SearchController` → `Client (DiscoveryApi)` — `200 OK SuggestResponse`

<!-- sequence-steps:end -->
