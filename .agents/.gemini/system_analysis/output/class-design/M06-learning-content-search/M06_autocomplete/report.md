<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-01 — Gợi ý thực thể khi gõ. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 1: Gợi ý thực thể khi gõ)

- **Tác nhân:** Mọi vai trò (`ACT-001` Guest, `ACT-002` User, `ACT-003` Mod / Admin). Guest chỉ nhận gợi ý nhóm `PUBLIC`; người đã đăng nhập nhận thêm nhóm `PRIVATE` mà bản thân là thành viên (Mod/Admin không có ngoại lệ xem nhóm `PRIVATE` chưa tham gia).
- **Kích hoạt và phạm vi:** Người dùng gõ từ 1 ký tự không phải khoảng trắng vào thanh tìm kiếm toàn cục `SCR-M06-01` trên `AppHeader` và dừng gõ 300 ms (`SC-M06-001`, `UC-M06-001`, `FR-M06-01`). Luồng này tách biệt hoàn toàn với tìm kiếm bài viết về endpoint (`GET /api/v1/search/suggest`), ngân sách giới hạn tần suất (Guest 30 lượt/60 giây theo IP, User/Mod/Admin 45 lượt/60 giây theo tài khoản), không gọi AI và không ghi lịch sử tìm kiếm khi chọn mục gợi ý.
- **Kết quả nghiệp vụ:** Hiển thị tối đa 3 mục cho từng nhóm `Người dùng`, `Tag`, `Chủ đề`, `Nhóm` (chỉ hiện nhóm không rỗng, tô đậm chuỗi khớp bỏ dấu tiếng Việt); chọn một mục điều hướng thẳng tới `/u/{username}`, `/search?tag={name}`, `/search?topic={id}` hoặc `/g/{id}` mà không lưu vào lịch sử cục bộ (`BR-M06-20`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M06 v1.5](../../../../../../../docs/specs/fr/FR-M06.md), đặc tả use case [US-M06 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M06.md), kịch bản [SC-M06 (Đang soạn)](../../../../../../../docs/specs/scenarios/M06/SC-M06.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Thiết kế dùng chung M06 (`M06_common/detail.md`)](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của biến thể M06-01 theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (`UserLayout`, `AuthSession`, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, `ClientIpResolver`, `CurrentUser`, `DiscoveryLimits`, xử lý `AbortSignal` và retry `TOKEN_EXPIRED`) được đặc tả đầy đủ tại [`detail.md`](detail.md#2-thiết-kế-chi-tiết-phía-client) và [`M06_common/detail.md`](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng gợi ý thực thể khi gõ được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `SearchBox` (`SCR-M06-01`): điều phối chuỗi gõ `query`, bộ đếm debounce 300 ms (`debouncedQuery`), tách đoạn tô đậm bỏ dấu và điều hướng thẳng tới trang đích khi chọn mục gợi ý.
  - `SearchField`: ô nhập liệu chuẩn UI-KIT thu nhận sự kiện gõ (`onChange`), xóa nhanh (`onClear`) và gửi tìm (`onSubmit`).
  - `Combobox`: popover hiển thị các nhóm gợi ý không rỗng (tối đa 3 mục mỗi loại) kèm điều hướng bàn phím (`activeIndex`) và chọn mục (`onSelect`).
- **Tầng gọi API (`API`):**
  - `DiscoveryApi`: cung cấp hàm nghiệp vụ `suggest(q, signal?)` gọi endpoint `/search/suggest`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) gắn header xác thực tùy chọn và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `SuggestResult`: mô hình phản hồi gộp 4 danh sách gợi ý (`users`, `tags`, `topics`, `groups`).
  - `UserSuggestItem`, `TagSuggestItem`, `TopicSuggestItem`, `GroupSuggestItem`: các mô hình hiển thị gọn cho từng loại thực thể trong popover.

```mermaid
classDiagram
    direction TB

    namespace View {
        class SearchBox {
            +query: string
            +isOpen: boolean
            +debouncedQuery: string
            +activeIndex: number
            +onChange(value: string) void
            +onSelectSuggestion(item: SuggestOption) void
        }

        class SearchField {
            +value: string
            +placeholder: string
            +onChange(value: string) void
            +onClear() void
        }

        class Combobox {
            +open: boolean
            +activeIndex: number
            +onSelect(option: SuggestOption) void
        }
    }

    namespace API {
        class DiscoveryApi {
            +suggest(q: string, signal?: AbortSignal) Promise~SuggestResult~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class SuggestResult {
            +users: UserSuggestItem[]
            +tags: TagSuggestItem[]
            +topics: TopicSuggestItem[]
            +groups: GroupSuggestItem[]
        }

        class UserSuggestItem {
            +id: number
            +username: string
            +displayName: string
            +avatarUrl: string
        }

        class TagSuggestItem {
            +id: number
            +name: string
        }

        class TopicSuggestItem {
            +id: number
            +name: string
        }

        class GroupSuggestItem {
            +id: number
            +name: string
            +privacy: string
        }
    }

    SearchBox *-- SearchField : hiển thị ô nhập tìm kiếm
    SearchBox *-- Combobox : hiển thị popover gợi ý
    SearchBox ..> DiscoveryApi : gọi lấy gợi ý sau 300 ms
    SearchBox o-- SuggestResult : hiển thị các nhóm không rỗng
    DiscoveryApi ..> SharedApi : gửi request qua apiFetch
    DiscoveryApi ..> SuggestResult : trả kết quả gợi ý
    SuggestResult *-- UserSuggestItem : 0..3 người dùng
    SuggestResult *-- TagSuggestItem : 0..3 Tag hoạt động
    SuggestResult *-- TopicSuggestItem : 0..3 Chủ đề
    SuggestResult *-- GroupSuggestItem : 0..3 Nhóm hợp lệ
```

[![Biểu đồ lớp phía client — M06-01 gợi ý thực thể khi gõ](diagrams/M06-autocomplete-report-client-classes.svg)](diagrams/M06-autocomplete-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + `JdbcClient` theo `ARCH-001` v0.5 §5.16) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `SearchController` (`/api/v1/search`): tiếp nhận endpoint `suggest(q)` và truyền danh tính người xem (có thể `null` với Guest) cùng IP client xuống tầng dịch vụ.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `EntitySuggestService` / `EntitySuggestServiceImpl`: chuẩn hóa chuỗi đầu vào, thoát ký tự wildcard `LIKE`, kiểm tra hạn mức gợi ý tách biệt (`suggest:*`) và tổng hợp tối đa 3 mục/loại trong giao dịch chỉ đọc `@Transactional(readOnly = true)` (không gọi AI).
  - `InMemoryRateLimiter`: kiểm soát cửa sổ trượt 60 giây cho hạn mức gợi ý (30 lượt/60s cho Guest theo IP, 45 lượt/60s cho người đăng nhập theo `userId`).
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `SearchReadRepository`: kho truy vấn chỉ đọc xuyên module được duyệt tại `ARCH-001` §5.6, cung cấp 4 phương thức `suggestUsers`, `suggestTags`, `suggestTopics`, `suggestGroups` dùng `immutable_unaccent`, ưu tiên khớp đầu chuỗi và `LIMIT 3`.
- **Tầng thực thể (`Entities`):**
  - Các thực thể đọc từ các module gốc: `User` (`ACTIVE` + `SETUP_COMPLETED`), `Tag` (`ACTIVE`), `Topic` (`deletedAt == null`), `Group` (`!isDeleted && modState != HIDDEN`) và `GroupMember` (kiểm tra quyền thấy nhóm `PRIVATE`).

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class SearchController {
            -entitySuggestService: EntitySuggestService
            +suggest(q: String) SuggestResponse
        }
    }

    namespace Service {
        class EntitySuggestService {
            <<interface>>
            +suggest(rawQuery: String, viewerId: Long, clientIp: String) SuggestResponse
            +findSecondaryResults(rawQuery: String, viewerId: Long) SuggestResponse
        }

        class EntitySuggestServiceImpl {
            -searchReadRepository: SearchReadRepository
            -rateLimiter: InMemoryRateLimiter
            +suggest(rawQuery: String, viewerId: Long, clientIp: String) SuggestResponse
            +findSecondaryResults(rawQuery: String, viewerId: Long) SuggestResponse
        }

        class InMemoryRateLimiter {
            +check(key: String, rule: RateLimitRule) void
        }
    }

    namespace Repository {
        class SearchReadRepository {
            +suggestUsers(containsPattern: String, prefixPattern: String, limit: int) List~UserSuggestItem~
            +suggestTags(containsPattern: String, prefixPattern: String, limit: int) List~TagSuggestItem~
            +suggestTopics(containsPattern: String, prefixPattern: String, limit: int) List~TopicSuggestItem~
            +suggestGroups(containsPattern: String, prefixPattern: String, viewerId: Long, limit: int) List~GroupSuggestItem~
        }
    }

    namespace Entities {
        class User {
            -id: Long
            -username: String
            -displayName: String
            -avatarUrl: String
            -status: UserStatus
            -verificationLevel: VerificationLevel
        }

        class Tag {
            -id: Long
            -name: String
            -status: TagStatus
        }

        class Topic {
            -id: Long
            -name: String
            -deletedAt: Instant
        }

        class Group {
            -id: Long
            -name: String
            -privacy: GroupPrivacy
            -modState: ModState
            -isDeleted: boolean
        }

        class GroupMember {
            -groupId: Long
            -userId: Long
            -role: GroupMemberRole
        }
    }

    SearchController --> EntitySuggestService : ủy thác gợi ý
    EntitySuggestService <|.. EntitySuggestServiceImpl
    EntitySuggestServiceImpl --> InMemoryRateLimiter : kiểm hạn mức suggest
    EntitySuggestServiceImpl --> SearchReadRepository : truy vấn 4 nhóm thực thể
    SearchReadRepository ..> User : đọc ACTIVE và SETUP_COMPLETED
    SearchReadRepository ..> Tag : đọc ACTIVE
    SearchReadRepository ..> Topic : đọc chưa xóa
    SearchReadRepository ..> Group : đọc PUBLIC hoặc PRIVATE hợp lệ
    SearchReadRepository ..> GroupMember : kiểm thành viên nhóm PRIVATE
    Group "1" o-- "0..*" GroupMember : danh sách thành viên
    User "1" o-- "0..*" GroupMember : tham gia nhóm
```

[![Biểu đồ lớp phía server — M06-01 gợi ý thực thể khi gõ](diagrams/M06-autocomplete-report-server-classes.svg)](diagrams/M06-autocomplete-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Gợi ý khi gõ tuyệt đối không tìm bài viết, không gọi `AiService`, không ghi lịch sử tìm kiếm khi chọn mục (`BR-M06-20`), luôn loại Tag `DISABLED` (`FR-M05-09.02`), User chưa `SETUP_COMPLETED` hoặc không `ACTIVE`, nhóm đã xóa/`HIDDEN` và nhóm `PRIVATE` mà người xem không phải thành viên (kể cả Mod/Admin).
- **Tách ngân sách tần suất:** Hạn mức gợi ý (`suggest:ip:*` 30/60s, `suggest:user:*` 45/60s) độc lập với hạn mức tìm bài (`search:*`) để người dùng vẫn có thể nhấn `Enter` tìm bài khi gợi ý tạm chạm ngưỡng.
- **Phụ thuộc hạ tầng DB chờ áp dụng:** Cần chỉ mục `pg_trgm` kết hợp hàm `immutable_unaccent` cho các cột tên của `users`, `tags`, `topics`, `groups` (đã ghi nhận tại `downstream-changes.md`).

### 5.6.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.6.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ nhánh hủy debounce/`AbortSignal` khi gõ nhanh, xóa trắng chuyển về lịch sử, không có gợi ý (`SCR-M06-01--no-result`), vượt ngưỡng `429 RATE_LIMITED` (`SCR-M06-01--error`), thử lại `401 TOKEN_EXPIRED` và ma trận kiểm chứng `SC-M06-001` được đặc tả chi tiết trong [`detail.md`](detail.md#4-kịch-bản-tương-tác-chi-tiết) và [`M06_common/detail.md`](../M06_common/detail.md#62-tuần-tự-dùng-chung-apifetch-thử-lại-token_expired-và-chuyển-lỗi-toàn-cục-sang-appgate).

#### Phía client

Trình bày luồng chuẩn trên thanh tìm kiếm `SCR-M06-01`: người dùng gõ từ khóa, chờ đủ 300 ms debounce, gọi `GET /api/v1/search/suggest`, hiển thị các nhóm thực thể kèm tô đậm chuỗi khớp trong `Combobox` và chọn một mục để điều hướng thẳng tới trang đích (không ghi lịch sử).

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant SF as SearchField
    participant SB as SearchBox
    participant CB as Combobox
    participant A as DiscoveryApi
    participant H as SharedApi
    participant S as Server

    U->>SF: Gõ từ khóa vào ô tìm kiếm (vd. "toan")
    SF->>SB: onChange("toan")
    SB->>SB: Cập nhật query và chờ debounce 300 ms
    SB->>A: suggest(debouncedQuery)
    A->>H: apiFetch('/search/suggest', GET, { q })
    H->>S: GET /api/v1/search/suggest?q=toan
    S-->>H: 200 OK SuggestResponse(users, tags, topics, groups)
    H-->>A: SuggestResult
    A-->>SB: data(SuggestResult)
    SB->>SB: Tách đoạn khớp bỏ dấu để tô đậm chuỗi trùng
    SB->>CB: Mở Combobox hiển thị các nhóm không rỗng (tối đa 3 mục/loại)
    U->>CB: Chọn một mục gợi ý (User / Tag / Topic / Group)
    CB->>SB: onSelectSuggestion(item)
    SB->>CB: Đóng popover Combobox
    SB->>SB: Điều hướng tới /u/..., /search?tag=..., /search?topic=... hoặc /g/...
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M06-01 gợi ý thực thể khi gõ](diagrams/M06-autocomplete-report-client-sequence.svg)](diagrams/M06-autocomplete-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Nhập ký tự tìm kiếm trên thanh đầu trang:** Người dùng (Guest hoặc đã đăng nhập) gõ từ khóa (ví dụ `"toan"`) vào `SearchField` nằm trên `AppHeader`.
2. **Chuyển sự kiện thay đổi chuỗi về `SearchBox`:** `SearchField` kích hoạt callback `onChange("toan")` truyền giá trị mới lên `SearchBox`.
3. **Cập nhật trạng thái và đợi debounce 300 ms:** `SearchBox` lưu `query = "toan"`, đặt lại `activeIndex = -1` và đợi đủ 300 ms không gõ thêm để gộp các phím bấm liên tiếp thành một yêu cầu duy nhất (`debouncedQuery = "toan"`).
4. **Gọi hàm nghiệp vụ lấy gợi ý thực thể:** `SearchBox` gọi `DiscoveryApi.suggest(debouncedQuery)` (qua hook React Query `useSuggest`).
5. **Ủy thác lớp gửi HTTP dùng chung:** `DiscoveryApi` gọi `SharedApi.apiFetch('/search/suggest', GET, { q })` kèm `AbortSignal` để sẵn sàng hủy nếu người dùng tiếp tục gõ.
6. **Gửi request gợi ý sang máy chủ:** `SharedApi` đính kèm header xác thực (nếu đã đăng nhập) và gửi `GET /api/v1/search/suggest?q=toan` tới `Server`.
7. **Nhận phản hồi gợi ý từ máy chủ:** `Server` trả `200 OK` kèm JSON `SuggestResponse` gồm 4 mảng `users`, `tags`, `topics`, `groups` (mỗi loại từ 0 đến tối đa 3 phần tử).
8. **Giải mã đối tượng `SuggestResult`:** `SharedApi` chuyển JSON thành `SuggestResult` trả về cho `DiscoveryApi`.
9. **Cập nhật dữ liệu về `SearchBox`:** `DiscoveryApi` lưu cache ngắn hạn và trả `SuggestResult` cho `SearchBox`.
10. **Tính toán đoạn chuỗi khớp để tô đậm:** `SearchBox` chuẩn hóa bỏ dấu tiếng Việt song song với chỉ số ký tự gốc để tách phần trùng khớp (ví dụ `"toan"` tô đậm `"Toán"` trong `"Toán học"`).
11. **Hiển thị danh sách gợi ý trên `Combobox`:** `SearchBox` mở `Combobox` chỉ render các nhóm không rỗng (tối đa 3 mục mỗi nhóm) cùng dòng chân hướng dẫn nhấn `Enter` để tìm bài viết.
12. **Chọn một mục gợi ý:** Người dùng bấm chuột hoặc nhấn `Enter` vào một mục `User`, `Tag`, `Topic` hoặc `Group` trên `Combobox`.
13. **Chuyển mục đã chọn lên `SearchBox`:** `Combobox` gọi `onSelectSuggestion(item)` báo loại thực thể và mã/tên đích cho `SearchBox`.
14. **Đóng popover gợi ý:** `SearchBox` đóng `Combobox` ngay lập tức để nhường khung nhìn cho trang đích.
15. **Điều hướng thẳng tới trang đích (không ghi lịch sử):** `SearchBox` điều hướng sang `/u/{username}`, `/search?tag={name}`, `/search?topic={id}` hoặc `/g/{id}` mà **không** lưu mục gợi ý vào lịch sử tìm kiếm cục bộ (`BR-M06-20`).

<!-- sequence-steps:authored:end -->

#### Phía server

Trình bày luồng chuẩn xử lý `GET /api/v1/search/suggest` (giả định request đã vượt qua bộ lọc bảo mật chung): trích xuất danh tính người xem, kiểm tra hạn mức gợi ý, mở giao dịch chỉ đọc và truy vấn đồng nhất 4 nhóm thực thể từ `SearchReadRepository`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as SearchController
    participant S as EntitySuggestServiceImpl
    participant L as InMemoryRateLimiter
    participant R as SearchReadRepository

    HTTP->>C: GET /api/v1/search/suggest?q=toan
    C->>C: Lấy viewerId (hoặc null nếu Guest) và clientIp
    C->>S: suggest("toan", viewerId, clientIp)
    S->>S: Chuẩn hóa rawQuery.trim() và thoát wildcard LIKE
    S->>L: check(key, rule) (Guest 30/60s hoặc User 45/60s)
    L-->>S: void (trong ngưỡng cho phép)
    Note over S: Mở @Transactional(readOnly = true), không gọi AiService
    S->>R: suggestUsers(contains, prefix, 3)
    R-->>S: List~UserSuggestItem~ (0..3 mục ACTIVE và SETUP_COMPLETED)
    S->>R: suggestTags(contains, prefix, 3)
    R-->>S: List~TagSuggestItem~ (0..3 mục ACTIVE)
    S->>R: suggestTopics(contains, prefix, 3)
    R-->>S: List~TopicSuggestItem~ (0..3 mục chưa xóa)
    S->>R: suggestGroups(contains, prefix, viewerId, 3)
    R-->>S: List~GroupSuggestItem~ (0..3 nhóm PUBLIC hoặc PRIVATE là thành viên)
    S->>S: Đóng gói SuggestResponse(users, tags, topics, groups)
    S-->>C: SuggestResponse
    C-->>HTTP: 200 OK SuggestResponse
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — M06-01 gợi ý thực thể khi gõ](diagrams/M06-autocomplete-report-server-sequence.svg)](diagrams/M06-autocomplete-report-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu gợi ý thực thể:** `Client` gửi `GET /api/v1/search/suggest?q=toan` tới `SearchController` (sau khi đã đi qua bộ lọc bảo mật chung).
2. **Trích xuất ngữ cảnh người xem và địa chỉ IP:** `SearchController` lấy `viewerId` từ phiên hiện hành (`null` nếu là Guest) và xác định `clientIp` để phục vụ kiểm soát tần suất.
3. **Ủy thác xuống dịch vụ gợi ý:** `SearchController` gọi `EntitySuggestServiceImpl.suggest("toan", viewerId, clientIp)`.
4. **Chuẩn hóa chuỗi và thoát ký tự wildcard:** `EntitySuggestServiceImpl` cắt khoảng trắng hai đầu bằng `rawQuery.trim()` và thoát các ký tự đặc biệt `\`, `%`, `_` để tạo `containsPattern` (`%...%`) và `prefixPattern` (`...%`) an toàn cho truy vấn `LIKE`.
5. **Kiểm tra hạn mức tần suất gợi ý:** `EntitySuggestServiceImpl` gọi `InMemoryRateLimiter.check(key, rule)` với khóa `suggest:ip:{ip}` (`30 lượt/60s` cho Guest) hoặc `suggest:user:{id}` (`45 lượt/60s` cho User/Mod/Admin).
6. **Xác nhận trong ngưỡng cho phép:** `InMemoryRateLimiter` ghi nhận mốc thời gian vào cửa sổ trượt 60 giây và trả quyền tiếp tục cho `EntitySuggestServiceImpl`; dịch vụ mở giao dịch chỉ đọc `@Transactional(readOnly = true)` và không gọi `AiService`.
7. **Truy vấn gợi ý Người dùng:** `EntitySuggestServiceImpl` gọi `SearchReadRepository.suggestUsers(contains, prefix, 3)` với `immutable_unaccent`, ưu tiên khớp đầu chuỗi trên `display_name` hoặc `username`.
8. **Nhận tối đa 3 `UserSuggestItem`:** `SearchReadRepository` chỉ trả về những tài khoản có `status = 'ACTIVE'` và `verification_level = 'SETUP_COMPLETED'`.
9. **Truy vấn gợi ý Tag:** `EntitySuggestServiceImpl` gọi `SearchReadRepository.suggestTags(contains, prefix, 3)`.
10. **Nhận tối đa 3 `TagSuggestItem`:** `SearchReadRepository` lọc cứng `status = 'ACTIVE'` (loại hoàn toàn Tag `DISABLED` theo `FR-M05-09.02`).
11. **Truy vấn gợi ý Chủ đề:** `EntitySuggestServiceImpl` gọi `SearchReadRepository.suggestTopics(contains, prefix, 3)`.
12. **Nhận tối đa 3 `TopicSuggestItem`:** `SearchReadRepository` lọc các Chủ đề còn hiệu lực (`deleted_at IS NULL`).
13. **Truy vấn gợi ý Nhóm theo quyền xem:** `EntitySuggestServiceImpl` gọi `SearchReadRepository.suggestGroups(contains, prefix, viewerId, 3)`.
14. **Nhận tối đa 3 `GroupSuggestItem`:** `SearchReadRepository` lọc `is_deleted = false AND mod_state <> 'HIDDEN'` và chỉ lấy nhóm `PUBLIC` hoặc nhóm `PRIVATE` có `viewerId` tồn tại trong `group_members`.
15. **Tổng hợp bản ghi `SuggestResponse`:** `EntitySuggestServiceImpl` đóng gói 4 danh sách vào `SuggestResponse(users, tags, topics, groups)` và kết thúc giao dịch chỉ đọc.
16. **Trả kết quả về controller:** `EntitySuggestServiceImpl` trả `SuggestResponse` cho `SearchController`.
17. **Phản hồi `200 OK` về client:** `SearchController` trả JSON `SuggestResponse` mã `200 OK` về `Client` để render ngay các nhóm gợi ý trên `SCR-M06-01`.

<!-- sequence-steps:authored:end -->
