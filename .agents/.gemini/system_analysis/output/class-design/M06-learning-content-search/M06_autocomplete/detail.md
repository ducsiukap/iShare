<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết cho M06-01 — Gợi ý thực thể khi gõ (Autocomplete). -->

# M06-01 — Thiết kế chi tiết: Gợi ý thực thể khi gõ

> **Tài liệu liên quan:** [analysis-design.md](analysis-design.md) · [M06_common/detail.md](../M06_common/detail.md) · [report.md](report.md)

## 1. Phạm vi nhánh luồng và liên kết phần dùng chung

Biến thể **M06-01** triển khai toàn bộ luồng gợi ý thực thể theo thời gian thực trên thanh tìm kiếm toàn cục `SCR-M06-01` (`SC-M06-001` M1–M2, E1–E20):

- **Nhánh chính (M1–M2):** Gõ ≥ 1 ký tự không phải khoảng trắng → debounce 300 ms → `GET /api/v1/search/suggest?q=...` → hiển thị tối đa 3 mục cho từng nhóm `Người dùng`, `Tag`, `Chủ đề`, `Nhóm` (tô đậm chuỗi khớp) → chọn một mục điều hướng thẳng sang trang đích mà không lưu lịch sử.
- **Nhánh biên & thay thế:**
  - Gõ liên tục trước 300 ms hoặc gõ tiếp khi request trước chưa xong → hủy timer / hủy HTTP cũ bằng `AbortSignal` (`E3`).
  - Xóa hết chữ hoặc chỉ còn khoảng trắng → hủy debounce/request, chuyển popover về danh sách lịch sử cục bộ (`E4`, bàn giao sang `M06_search-history`).
  - Không có thực thể nào khớp → hiện `SCR-M06-01--no-result` (`E9`–`E18` khi mọi ứng viên bị lọc hoặc không khớp).
  - Vượt giới hạn gợi ý (Guest 30/phút, User/Mod/Admin 45/phút) → hiện `SCR-M06-01--error` trong popover; người dùng vẫn có thể nhấn Enter để gửi tìm bài (`E19`–`E20`).
  - Lỗi `401 TOKEN_EXPIRED`, `403`, `503` → xử lý theo tuần tự dùng chung tại [M06_common/detail.md §6.2](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

---

## 2. Thiết kế chi tiết phía Client

Biến thể M06-01 dùng lại trực tiếp lớp Client chuẩn tại [M06_common/detail.md §5](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02) (tập trung vào `UserLayout`, `SearchBox`, `SearchField`, `Combobox`, `DiscoveryApi`, `ApiClient`, `AuthSession`).

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

### Hợp đồng phương thức và tiện ích phía Client (bổ sung chi tiết cho M06-01)

| Thành phần | Phương thức / Hook | Tham số & Kiểu trả về | Quy tắc cài đặt |
|---|---|---|---|
| `SearchBox` (`features/discovery/components/SearchBox.tsx`) | `useDebounce(value, 300)` | `(query: string, delayMs: 300) => string` | Trim trước khi đẩy sang `useSuggest`; nếu `query.trim() === ""` trả ngay `""` (không đợi 300 ms) để chuyển tức thì về lịch sử |
| `SearchBox` | `onSelectSuggestion(item: SuggestOption)` | `void` | `USER` → `navigate('/u/' + item.username)`; `TAG` → `navigate('/search?tag=' + encodeURIComponent(item.name))`; `TOPIC` → `navigate('/search?topic=' + item.id)`; `GROUP` → `navigate('/g/' + item.id)`. Đóng popover, **không** gọi `SearchHistoryStore.record()` |
| `SearchHighlight` (helper thuần trong `features/discovery/utils/highlight.ts`) | `splitHighlightSegments(text: string, query: string)` | `Array<{ text: string; matched: boolean }>` | Chuẩn hóa NFD bỏ dấu tiếng Việt (xử lý `đ`/`Đ`) và `toLowerCase()` song song với chỉ số ký tự gốc để tô `<b>` chính xác ngay cả khi người dùng gõ không dấu (`"toan"` tô đậm `"Toán"` trong `"Toán học"`) |
| `DiscoveryApi` (`features/discovery/api.ts`) | `useSuggest(debouncedQuery: string)` | `UseQueryResult<SuggestResponse, ApiError>` | `queryKey: ['discovery', 'suggest', debouncedQuery, viewerKey]`, `enabled: debouncedQuery.length >= 1`, `staleTime: 15_000`, `retry: false`, `meta: { handledCodes: ['RATE_LIMITED'] }` |

---

## 3. Thiết kế chi tiết phía Server

### 3.1 Biểu đồ lớp phía Server (biến thể M06-01)

```mermaid
classDiagram
    class SearchController {
        <<RestController /api/v1/search>>
        -entitySuggestService: EntitySuggestService
        -clientIpResolver: ClientIpResolver
        +suggest(q: String, req: HttpServletRequest): SuggestResponse
    }

    class EntitySuggestService {
        <<interface>>
        +suggest(rawQuery: String, viewerId: Long, clientIp: String): SuggestResponse
        +findSecondaryResults(rawQuery: String, viewerId: Long): SuggestResponse
    }

    class EntitySuggestServiceImpl {
        <<Service>>
        -searchReadRepository: SearchReadRepository
        -rateLimiter: InMemoryRateLimiter
        +suggest(rawQuery: String, viewerId: Long, clientIp: String): SuggestResponse
        +findSecondaryResults(rawQuery: String, viewerId: Long): SuggestResponse
        -escapeLikePattern(normalized: String): String
    }

    class SearchReadRepository {
        <<Repository JdbcClient>>
        -jdbc: JdbcClient
        +suggestUsers(containsPattern: String, prefixPattern: String, limit: int): List~UserSuggestItem~
        +suggestTags(containsPattern: String, prefixPattern: String, limit: int): List~TagSuggestItem~
        +suggestTopics(containsPattern: String, prefixPattern: String, limit: int): List~TopicSuggestItem~
        +suggestGroups(containsPattern: String, prefixPattern: String, viewerId: Long, limit: int): List~GroupSuggestItem~
    }

    class InMemoryRateLimiter {
        <<common.service>>
        +check(key: String, rule: RateLimitRule): void
    }

    class DiscoveryLimits {
        <<discovery.service>>
        +MAX_SUGGEST_PER_TYPE: int
        +SUGGEST_GUEST: RateLimitRule
        +SUGGEST_USER: RateLimitRule
    }

    class ClientIpResolver {
        <<common.controller>>
        +resolve(req: HttpServletRequest): String
    }

    class SuggestResponse {
        <<record DTO>>
        +users: List~UserSuggestItem~
        +tags: List~TagSuggestItem~
        +topics: List~TopicSuggestItem~
        +groups: List~GroupSuggestItem~
        +empty(): SuggestResponse
    }

    class UserSuggestItem {
        <<record DTO>>
        +id: long
        +username: String
        +displayName: String
        +avatarUrl: String
    }

    class TagSuggestItem {
        <<record DTO>>
        +id: long
        +name: String
    }

    class TopicSuggestItem {
        <<record DTO>>
        +id: long
        +name: String
    }

    class GroupSuggestItem {
        <<record DTO>>
        +id: long
        +name: String
        +privacy: String
    }

    class UserTable {
        <<table users>>
        +id: bigint
        +username: varchar
        +display_name: varchar
        +avatar_url: text
        +status: varchar
        +verification_level: varchar
    }

    class TagTable {
        <<table tags>>
        +id: bigint
        +name: varchar
        +status: varchar
    }

    class TopicTable {
        <<table topics>>
        +id: bigint
        +name: varchar
        +deleted_at: timestamptz
    }

    class GroupTable {
        <<table groups>>
        +id: bigint
        +name: varchar
        +privacy: varchar
        +is_deleted: boolean
        +mod_state: varchar
    }

    class GroupMemberTable {
        <<table group_members>>
        +group_id: bigint
        +user_id: bigint
    }

    SearchController --> EntitySuggestService : delegates
    SearchController --> ClientIpResolver : extracts IP
    EntitySuggestService <|.. EntitySuggestServiceImpl : implements
    EntitySuggestServiceImpl --> SearchReadRepository : queries 4 entity types
    EntitySuggestServiceImpl --> InMemoryRateLimiter : checks suggest quota
    EntitySuggestServiceImpl ..> DiscoveryLimits : reads rules and max 3
    EntitySuggestServiceImpl ..> SuggestResponse : builds
    SuggestResponse *-- UserSuggestItem : 0..3
    SuggestResponse *-- TagSuggestItem : 0..3
    SuggestResponse *-- TopicSuggestItem : 0..3
    SuggestResponse *-- GroupSuggestItem : 0..3
    SearchReadRepository ..> UserTable : reads ACTIVE and SETUP_COMPLETED
    SearchReadRepository ..> TagTable : reads ACTIVE only
    SearchReadRepository ..> TopicTable : reads deleted_at IS NULL
    SearchReadRepository ..> GroupTable : reads PUBLIC or member PRIVATE
    SearchReadRepository ..> GroupMemberTable : checks viewer membership
```
![Sơ đồ lớp Server cho biến thể M06-01 Gợi ý thực thể khi gõ](diagrams/m06-01-server-classes.svg)

> **Lưu ý thiết kế:** `EntitySuggestService` tách riêng hai phương thức `suggest(rawQuery, viewerId, clientIp)` (có kiểm `InMemoryRateLimiter` nhóm `suggest:*`, dùng cho `M06_autocomplete`) và `findSecondaryResults(rawQuery, viewerId)` (không tính rate-limit gợi ý vì đã tính ở hạn mức tìm kiếm, tái sử dụng chung truy vấn `SearchReadRepository` cho khối "Kết quả khác" của `M06_query-search`).

### 3.2 Hợp đồng API, JSON Payload và Lỗi RFC 9457

**Endpoint:** `GET /api/v1/search/suggest?q={trimmed}` (`Authorization: Bearer <token>` tùy chọn — Guest không gửi).

- **Response `200 OK` (có kết quả — khớp `SCR-M06-01--default`):**
```json
{
  "users": [
    { "id": 104, "username": "minh.toan", "displayName": "Minh Toán", "avatarUrl": "/media/avatars/104.webp" },
    { "id": 218, "username": "toan.nguyen", "displayName": "Toàn Nguyễn", "avatarUrl": null }
  ],
  "tags": [
    { "id": 12, "name": "toan-12" },
    { "id": 19, "name": "toan-cao-cap" }
  ],
  "topics": [
    { "id": 1, "name": "Toán học" }
  ],
  "groups": [
    { "id": 55, "name": "Ôn thi Toán THPT", "privacy": "PUBLIC" },
    { "id": 72, "name": "CLB Toán rời rạc", "privacy": "PRIVATE" }
  ]
}
```
- **Response `200 OK` (không có gợi ý — khớp `SCR-M06-01--no-result`):**
```json
{ "users": [], "tags": [], "topics": [], "groups": [] }
```
- **Response `429 Too Many Requests` (vượt 30/60s Guest hoặc 45/60s User — khớp `SCR-M06-01--error`):**
  - Header: `Content-Type: application/problem+json`, `Retry-After: 18`
```json
{
  "type": "about:blank",
  "title": "Quá nhiều yêu cầu tìm kiếm",
  "status": 429,
  "code": "RATE_LIMITED",
  "detail": "Quá nhiều yêu cầu tìm kiếm. Bạn đợi ít giây rồi gõ tiếp.",
  "retryAfterSeconds": 18
}
```

### 3.3 Quy tắc truy vấn SQL và giao dịch

- Toàn bộ `EntitySuggestServiceImpl.suggest(...)` chạy với `@Transactional(readOnly = true)` (không mở giao dịch ghi, không ghi bảng nào).
- **Thoát ký tự wildcard:** thay `\` → `\\`, `%` → `\%`, `_` → `\_` trên chuỗi đã chuẩn hóa `q.trim()`, tạo `containsPattern = "%" + escaped + "%"` và `prefixPattern = escaped + "%"`.
- **Bộ lọc cứng cho từng nhóm (thực thi trực tiếp trong SQL `SearchReadRepository`):**
  1. `users`: `status = 'ACTIVE' AND verification_level = 'SETUP_COMPLETED'` AND `(immutable_unaccent(lower(display_name)) LIKE immutable_unaccent(lower(:contains)) ESCAPE '\' OR lower(username) LIKE lower(:contains) ESCAPE '\')` → `ORDER BY (CASE WHEN immutable_unaccent(lower(display_name)) LIKE immutable_unaccent(lower(:prefix)) ESCAPE '\' OR lower(username) LIKE lower(:prefix) ESCAPE '\' THEN 0 ELSE 1 END), length(display_name) ASC, id ASC LIMIT 3`.
  2. `tags`: `status = 'ACTIVE'` AND `immutable_unaccent(lower(name)) LIKE immutable_unaccent(lower(:contains)) ESCAPE '\'` → `LIMIT 3` (tuyệt đối loại Tag `DISABLED` theo `FR-M05-09.02` & `FR-M06-03.04`).
  3. `topics`: `deleted_at IS NULL` AND `immutable_unaccent(lower(name)) LIKE immutable_unaccent(lower(:contains)) ESCAPE '\'` → `LIMIT 3`.
  4. `groups`: `is_deleted = false AND mod_state <> 'HIDDEN'` AND `(privacy = 'PUBLIC' OR (:viewerId IS NOT NULL AND EXISTS (SELECT 1 FROM group_members gm WHERE gm.group_id = g.id AND gm.user_id = :viewerId)))` AND `immutable_unaccent(lower(name)) LIKE immutable_unaccent(lower(:contains)) ESCAPE '\'` → `LIMIT 3`.

---

## 4. Kịch bản tương tác chi tiết

### 4.1 Bảng thứ tự thực thi (luồng chính & nhánh lỗi/thay thế cụ thể)

| Bước | Phía | Luồng / Nhánh | Thành phần gọi → bị gọi | Đầu vào / Điều kiện | Kết quả & Xử lý lỗi |
|---|---|---|---|---|---|
| 1 | Client | Chính | `SearchField` → `SearchBox.onChange(value)` | Người dùng gõ `"toan"` (≥ 1 ký tự không phải khoảng trắng) | Cập nhật `query`, giữ `isOpen = true`, reset `activeIndex = -1`, khởi động lại bộ đếm debounce 300 ms |
| 2 | Client | Thay thế (E3 — gõ nhanh) | `SearchBox` → `useDebounce` / `AbortController` | Người dùng gõ thêm trước khi đủ 300 ms hoặc khi request trước chưa xong | Hủy timer cũ; nếu request HTTP trước đang chạy, TanStack Query hủy qua `AbortSignal` |
| 3 | Client | Thay thế (E4 — xóa trắng) | `SearchField` → `SearchBox.onChange("")` | `query.trim() === ""` | Hủy debounce/request, chuyển popover về danh sách lịch sử cục bộ (`SCR-M06-01--empty`) |
| 4 | Client | Chính | `SearchBox` → `DiscoveryApi.useSuggest(debouncedQuery)` → `apiFetch` | Sau 300 ms không gõ thêm, `debouncedQuery = "toan"` | Gửi `GET /api/v1/search/suggest?q=toan` (kèm `Bearer` nếu đã đăng nhập, `signal`) |
| 5 | Server | Chính | `RequestGateFilter` → `AccountGate` → `SearchController.suggest` | Request vượt cổng bảo trì và xác thực phiên | Nạp `viewerId` (`null` nếu Guest) và `clientIp` qua `ClientIpResolver` |
| 6 | Server | Chính & Lỗi (E19–E20) | `EntitySuggestServiceImpl` → `InMemoryRateLimiter.check(key, rule)` | `key = "suggest:user:{id}"` (`45/60s`) hoặc `"suggest:ip:{ip}"` (`30/60s`) | Trong ngưỡng → tiếp tục bước 7. Vượt ngưỡng → ném `BusinessException(RATE_LIMITED)`, `@RestControllerAdvice` (`ApiExceptionHandler`) trả `429` + `Retry-After` → Client hiện `SCR-M06-01--error` trong popover |
| 7 | Server | Chính | `EntitySuggestServiceImpl` → `SearchReadRepository` (`suggestUsers`, `suggestTags`, `suggestTopics`, `suggestGroups`) | `@Transactional(readOnly = true)`, `containsPattern`, `prefixPattern`, `viewerId`, `limit = 3` | Đọc đồng nhất điều kiện lọc quyền xem; không gọi `AiService`; không ghi DB |
| 8 | Server → Client | Chính & Rỗng | `SearchController` → `DiscoveryApi` → `SearchBox` → `Combobox` | `200 OK SuggestResponse` | Có ≥ 1 mục → render nhóm không rỗng, tô đậm chuỗi khớp (`SCR-M06-01--default`); cả 4 mảng rỗng → render `SCR-M06-01--no-result` |
| 9 | Client | Chính (M2, E5–E8) | `Combobox` → `SearchBox.onSelectSuggestion(item)` → `Router.navigate` | Người dùng bấm hoặc nhấn Enter trên một mục gợi ý | Đóng popover, điều hướng tới `/u/{username}`, `/search?tag=...`, `/search?topic=...` hoặc `/g/{id}`; **không** gọi `SearchHistoryStore.record()` |

### 4.2 Biểu đồ tuần tự phía Client (`SCR-M06-01`)

```mermaid
sequenceDiagram
    autonumber
    participant U as Người dùng (Guest/User)
    participant SB as SearchBox (SCR-M06-01)
    participant Pop as Combobox Popover
    participant API as DiscoveryApi (useSuggest)
    participant S as Server (/api/v1/search/suggest)
    participant Router as React Router

    U->>SB: Gõ ký tự vào SearchField (vd. "toan")
    SB->>SB: Cập nhật query, đặt lại timer debounce 300 ms
    alt Xóa hết chữ hoặc chỉ còn khoảng trắng
        SB->>API: Hủy timer và AbortSignal yêu cầu đang chờ
        SB->>Pop: Chuyển về danh sách lịch sử cục bộ (SCR-M06-01--empty)
    else Đủ 300 ms không gõ thêm (trimmed >= 1 ký tự)
        SB->>API: Kích hoạt useSuggest(debouncedQuery, viewerKey)
        Note over API: Hủy request trước qua AbortSignal nếu còn dang dở
        API->>S: GET /api/v1/search/suggest?q=toan [Bearer tùy chọn]
        alt 200 OK có ít nhất 1 mục gợi ý
            S-->>API: 200 SuggestResponse (users, tags, topics, groups)
            API-->>SB: Trả dữ liệu gợi ý
            SB->>Pop: Render các nhóm không rỗng, tô đậm chuỗi khớp và dòng chân Enter
            opt Người dùng chọn một mục gợi ý
                U->>Pop: Bấm chọn User / Tag / Topic / Group
                Pop->>SB: onSelectSuggestion(item)
                Note over SB: Không gọi SearchHistoryStore.record() (BR-M06-20)
                SB->>Router: navigate(/u/... | /search?tag=... | /search?topic=... | /g/...)
            end
        else 200 OK cả 4 danh sách đều rỗng
            S-->>API: 200 { users:[], tags:[], topics:[], groups:[] }
            API-->>SB: Trả dữ liệu rỗng
            SB->>Pop: Hiện SCR-M06-01--no-result ("Không có gợi ý cho ...")
        else 429 RATE_LIMITED (vượt 30/phút Guest hoặc 45/phút User)
            S-->>API: 429 application/problem+json (Retry-After)
            API-->>SB: ApiError(429, RATE_LIMITED) (xử lý cục bộ, không nhảy AppGate)
            SB->>Pop: Hiện SCR-M06-01--error ("Quá nhiều yêu cầu tìm kiếm...")
            Note over SB: Người dùng vẫn có thể nhấn Enter để gửi tìm bài viết
        end
    end
```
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

### 4.3 Biểu đồ tuần tự phía Server (`GET /api/v1/search/suggest`)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client (DiscoveryApi)
    participant Gate as RequestGateFilter
    participant Ctrl as SearchController
    participant Svc as EntitySuggestServiceImpl
    participant Lim as InMemoryRateLimiter
    participant Repo as SearchReadRepository
    participant DB as PostgreSQL

    C->>Gate: GET /api/v1/search/suggest?q=toan
    Gate->>Gate: Kiểm bảo trì và xác thực Bearer (nếu có)
    Gate->>Ctrl: Chuyển tiếp request cùng SecurityContext (viewerId hoặc null)
    Ctrl->>Ctrl: Trích xuất viewerIdOrNull() và clientIp
    Ctrl->>Svc: suggest("toan", viewerId, clientIp)
    Svc->>Svc: Chuẩn hóa rawQuery.trim()
    alt Chuỗi sau trim rỗng
        Svc-->>Ctrl: SuggestResponse.empty()
        Ctrl-->>C: 200 { users:[], tags:[], topics:[], groups:[] }
    else Có ký tự hợp lệ
        Svc->>Lim: check(key, Guest 30/60s hoặc User 45/60s)
        alt Vượt ngưỡng tần suất gợi ý
            Lim-->>Svc: ném BusinessException(RATE_LIMITED, retryAfterSeconds)
            Note over Ctrl: Spring @RestControllerAdvice (ApiExceptionHandler) bắt ngoại lệ
            Ctrl-->>C: 429 application/problem+json + Header Retry-After
        else Trong ngưỡng cho phép
            Lim-->>Svc: hợp lệ
            Note over Svc: Không gọi AiService, mở giao dịch chỉ đọc
            Svc->>Repo: suggestUsers(contains, prefix, 3)
            Repo->>DB: SELECT users (ACTIVE và SETUP_COMPLETED, unaccent) LIMIT 3
            DB-->>Repo: List~UserSuggestItem~
            Svc->>Repo: suggestTags(contains, prefix, 3)
            Repo->>DB: SELECT tags (status = ACTIVE, unaccent) LIMIT 3
            DB-->>Repo: List~TagSuggestItem~
            Svc->>Repo: suggestTopics(contains, prefix, 3)
            Repo->>DB: SELECT topics (deleted_at IS NULL, unaccent) LIMIT 3
            DB-->>Repo: List~TopicSuggestItem~
            Svc->>Repo: suggestGroups(contains, prefix, viewerId, 3)
            Repo->>DB: SELECT groups (PUBLIC hoặc PRIVATE có viewerId trong group_members) LIMIT 3
            DB-->>Repo: List~GroupSuggestItem~
            Repo-->>Svc: Tổng hợp 4 danh sách (mỗi loại 0..3 mục)
            Svc-->>Ctrl: SuggestResponse
            Ctrl-->>C: 200 OK SuggestResponse
        end
    end
```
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

---

## 5. Ma trận kiểm chứng kịch bản (`SC-M06-001`)

| Mã SC / Quy tắc | Mô tả tình huống | Thành phần xử lý trong thiết kế | Trạng thái phủ |
|---|---|---|---|
| `SC-M06-001` M1, E1–E2 | Gõ ≥ 1 ký tự không phải khoảng trắng, đợi 300 ms trả tối đa 3 mục/loại, tô đậm khớp không dấu | `SearchBox` (`useDebounce(300)`), `SearchHighlight`, `SearchReadRepository` (`immutable_unaccent`, `LIMIT 3`) | Đầy đủ |
| `SC-M06-001` E3 | Gõ liên tục / thay đổi trước khi response cũ về | `useDebounce(300)` + TanStack Query `AbortSignal` hủy request cũ | Đầy đủ |
| `SC-M06-001` E4 | Xóa trắng hoặc toàn khoảng trắng | `SearchBox.onChange` hủy debounce/request, chuyển popover về `SCR-M06-01--empty` | Đầy đủ |
| `SC-M06-001` M2, E5–E8 | Chọn User / Tag / Topic / Group đi đúng trang đích, không ghi lịch sử | `SearchBox.onSelectSuggestion` điều hướng `/u/{username}`, `/search?tag=...`, `/search?topic=...`, `/g/{id}`; không gọi `SearchHistoryStore.record()` | Đầy đủ |
| `SC-M06-001` E9–E12 | Loại User chưa hoàn tất bước 3, `UNVERIFIED`, `BANNED`, `DEACTIVATED`, `DELETED` | `SearchReadRepository.suggestUsers`: `status = 'ACTIVE' AND verification_level = 'SETUP_COMPLETED'` | Đầy đủ |
| `SC-M06-001` E13 | Loại Tag `DISABLED` (`FR-M05-09.02`, `FR-M06-03.04`) | `SearchReadRepository.suggestTags`: `status = 'ACTIVE'` | Đầy đủ |
| `SC-M06-001` E14 | Gợi ý vẫn hoạt động khi `AI_ENABLED` hoặc `AI_SEARCH` tắt | `EntitySuggestServiceImpl` hoàn toàn không phụ thuộc `AiService` hay `FeatureSwitchService` | Đầy đủ |
| `SC-M06-001` E15–E18 | Guest chỉ thấy nhóm Public; User/Mod/Admin thấy Public + Private là thành viên; loại nhóm đã xóa/HIDDEN | `SearchReadRepository.suggestGroups`: `is_deleted = false AND mod_state <> 'HIDDEN'` + kiểm `group_members` theo `viewerId` (không miễn Mod/Admin) | Đầy đủ |
| `SC-M06-001` E19–E20 | Vượt 30 lượt/phút (Guest) hoặc 45 lượt/phút (User/Mod/Admin) → lỗi trong popover, không ảnh hưởng hạn mức tìm bài | `InMemoryRateLimiter` khóa `suggest:ip:*` / `suggest:user:*` độc lập với `search:*`; UI hiện `SCR-M06-01--error` | Đầy đủ |
| `IMP-M06` (không gợi ý bài) | Bài viết không xuất hiện trong dropdown gợi ý | `SuggestResponse` chỉ gồm 4 nhóm thực thể; dòng chân popover hướng dẫn nhấn Enter để tìm bài | Đầy đủ |
