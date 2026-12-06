<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-04 — Lịch sử tìm kiếm cục bộ. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 4: Lịch sử tìm kiếm cục bộ)

- **Tác nhân:** Mọi vai trò (`ACT-001` Guest, `ACT-002` User, `ACT-003` Mod / Admin). Guest và người đã đăng nhập đều lưu, xem, chọn và xóa toàn bộ lịch sử cục bộ trên trình duyệt hiện tại; riêng người đã đăng nhập còn được tự động xóa sạch lịch sử đa tab khi đăng xuất (`AUT-M06-002`).
- **Kích hoạt và phạm vi:** Focus ô tìm kiếm `SCR-M06-01` khi ô đang trống (`SC-M06-004`), chọn một mục lịch sử để gửi tìm kiếm ngay (`SC-M06-005`), bấm `"Xóa toàn bộ"` (`SC-M06-006`), ghi nhận khi gửi từ khóa có chữ (`AUT-M06-001`) hoặc đăng xuất khỏi tài khoản (`AUT-M06-002`, `FR-M06-05`, `BR-M06-20`).
- **Kết quả nghiệp vụ:** Hoạt động **100% phía Client bằng `localStorage`** (`Zero Server Footprint`), lưu tối đa 10 chuỗi không trùng (so khớp chính xác sau `trim()`, mới nhất ở đầu), chỉ hỗ trợ `"Xóa toàn bộ"` (không xóa từng dòng, không hộp thoại xác nhận), tuyệt đối không gửi hay lưu từ khóa tìm kiếm lên máy chủ, và đồng bộ xóa sạch trên mọi tab đang mở khi đăng xuất.
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M06 v1.5](../../../../../../../docs/specs/fr/FR-M06.md), đặc tả use case [US-M06 (Chờ duyệt)](../../../../../../../docs/specs/us/US-M06.md), kịch bản [SC-M06 (Đang soạn)](../../../../../../../docs/specs/scenarios/M06/SC-M06.md), [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md), [Chi tiết triển khai biến thể (`detail.md`)](detail.md) và [Thiết kế dùng chung M06 (`M06_common/detail.md`)](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

Biểu đồ lớp trong mục này thể hiện **các thành phần cốt lõi của biến thể M06-04 theo 3 tầng phía Client** (phù hợp chuẩn trình bày báo cáo). Chi tiết thuật toán `parseSafe`/`writeSafe`, cơ chế dự phòng `memoryFallback` khi trình duyệt chặn Web Storage (`SecurityError`/`QuotaExceededError`) và khung giao diện dùng chung M06 được đặc tả đầy đủ trong [`detail.md`](detail.md#2-thiết-kế-chi-tiết-phía-client) và [`M06_common/detail.md`](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng lịch sử tìm kiếm cục bộ được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `SearchBox` (`SCR-M06-01`): lắng nghe focus trên ô trống để nạp lịch sử, đẩy mục được chọn lên đầu rồi điều hướng `/search?q=...`, xử lý lệnh `"Xóa toàn bộ"` và đồng bộ xóa state khi nhận thông báo đăng xuất từ tab khác.
  - `SearchField`: ô nhập liệu kích hoạt `onFocus()` khi trống hoặc `onClear()` khi xóa hết chữ.
  - `Combobox`: popover `SCR-M06-01--empty` hiển thị tiêu đề `"Tìm kiếm gần đây trên thiết bị này"`, nút `"Xóa toàn bộ"` và danh sách 1..10 chuỗi lịch sử.
- **Tầng lưu trữ cục bộ & đồng bộ phiên (`API`):**
  - `SearchHistoryStore`: quản lý khóa `"ishare.search.history.v1"` với 3 lệnh cốt lõi `read()`, `record(rawQuery)` (`trim()`, khử trùng đưa lên đầu, cắt tối đa 10 phần tử) và `clear()`.
  - `WindowLocalStorage`: giao diện Web Storage của trình duyệt (`getItem`, `setItem`, `removeItem`) để lưu bền vững trên thiết bị hiện tại.
  - `AuthSession` và `AuthBroadcastChannel` (`BroadcastChannel('ishare-auth')`): bắt buộc gọi `SearchHistoryStore.clear()` trong khối `finally` của `logout()` và phát sự kiện `'logout'` để mọi tab đang mở đồng bộ dọn sạch lịch sử (`AUT-M06-002`, `BR-M06-20`).
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `SearchHistoryEntry`: mô hình một mục lịch sử tìm kiếm cục bộ (`queryText`, `position` từ `0` đến `9`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class SearchBox {
            +query: string
            +isOpen: boolean
            +historyItems: SearchHistoryEntry[]
            +onFocus() void
            +onSelectHistory(q: string) void
            +onClearHistory() void
            +syncHistoryFromStorage() void
        }

        class SearchField {
            +value: string
            +onFocus() void
            +onClear() void
        }

        class Combobox {
            +open: boolean
            +items: SearchHistoryEntry[]
            +onSelect(q: string) void
            +onClearAll() void
        }
    }

    namespace API {
        class SearchHistoryStore {
            +STORAGE_KEY: string
            +MAX_ITEMS: number
            +read() SearchHistoryEntry[]
            +record(rawQuery: string) SearchHistoryEntry[]
            +clear() void
        }

        class WindowLocalStorage {
            +getItem(key: string) string
            +setItem(key: string, value: string) void
            +removeItem(key: string) void
        }

        class AuthSession {
            +logout() Promise~void~
        }

        class AuthBroadcastChannel {
            +postMessage(event: string) void
        }
    }

    namespace Entities {
        class SearchHistoryEntry {
            +queryText: string
            +position: number
        }
    }

    SearchBox *-- SearchField : gắn ô nhập tìm kiếm
    SearchBox *-- Combobox : mở popover lịch sử
    SearchBox ..> SearchHistoryStore : đọc, ghi và xóa lịch sử
    SearchBox o-- SearchHistoryEntry : giữ danh sách 0..10 mục
    Combobox o-- SearchHistoryEntry : hiển thị mới nhất trước
    SearchHistoryStore ..> WindowLocalStorage : lưu JSON array cục bộ
    SearchHistoryStore ..> SearchHistoryEntry : chuẩn hóa và giới hạn 10 mục
    AuthSession ..> SearchHistoryStore : xóa sạch khi đăng xuất
    AuthSession ..> AuthBroadcastChannel : phát tín hiệu đăng xuất đa tab
    AuthBroadcastChannel ..> SearchBox : đồng bộ xóa trên tab khác
```

[![Biểu đồ lớp phía client — M06-04 lịch sử tìm kiếm cục bộ](diagrams/M06-search-history-report-client-classes.svg)](diagrams/M06-search-history-report-client-classes.svg)

#### Phía server

**Không có biểu đồ lớp phía Server (`Zero Server Footprint`).** Theo `FR-M06-05.02`, `BR-M06-20` và `DB-M06` (đã chốt), lịch sử tìm kiếm hoạt động hoàn toàn cục bộ trên trình duyệt hiện tại; backend `vn.ishare.discovery` không có endpoint, service, repository hay bảng DB lưu từ khóa tìm kiếm của người dùng.

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** Chỉ lưu chuỗi có chữ sau `trim()` khi gửi tìm kiếm (`AUT-M06-001`) hoặc chọn lại mục lịch sử; không lưu khi chọn gợi ý thực thể (`M06-01`), gửi ô trống hay duyệt Chủ đề/Tag (`M06-03`); giới hạn tối đa 10 chuỗi, không hỗ trợ xóa từng dòng lẻ và luôn xóa sạch khi đăng xuất (`BR-M06-20`).
- **Quy ước so trùng (`NOTE-M06-02`):** So khớp chính xác chuỗi đã `trim()` (giữ nguyên dấu tiếng Việt và chữ hoa/thường theo đúng chuỗi người dùng gửi).
- **Khả năng chịu lỗi bộ nhớ trình duyệt:** Khi trình duyệt ở chế độ chặn Web Storage (`SecurityError`/`QuotaExceededError`) hoặc dữ liệu JSON bị hỏng, `SearchHistoryStore` tự dọn khóa lỗi hoặc dùng `memoryFallback` mà không bao giờ làm gián đoạn luồng tìm kiếm.

### 5.6.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các thành phần cốt lõi ở mục `5.6.2`. Các nhánh biên như lịch sử rỗng 0 mục (giữ popover đóng), dữ liệu JSON hỏng tự dọn, lỗi `SecurityError`/`QuotaExceededError` rơi về `memoryFallback` và ma trận kiểm chứng `SC-M06-004`/`SC-M06-005`/`SC-M06-006` được đặc tả chi tiết trong [`detail.md`](detail.md#4-kịch-bản-tương-tác-chi-tiết).

#### Phía client

##### 1. Xem lịch sử cục bộ và chọn một mục để tìm lại (`SC-M06-004`, `SC-M06-005`)

Trình bày luồng chuẩn 100% phía Client khi người dùng focus vào ô tìm kiếm trống (đã có 1..10 mục lịch sử hợp lệ trong `localStorage`), mở `Combobox` và chọn một mục `q` để đẩy lên đầu danh sách rồi điều hướng sang `/search?q=...`.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant SF as SearchField
    participant SB as SearchBox
    participant ST as SearchHistoryStore
    participant LS as WindowLocalStorage
    participant CB as Combobox

    U->>SF: Focus vào ô tìm kiếm đang trống
    SF->>SB: onFocus()
    SB->>ST: read()
    ST->>LS: getItem("ishare.search.history.v1")
    LS-->>ST: JSON array (1..10 chuỗi, mới nhất ở vị trí 0)
    ST-->>SB: SearchHistoryEntry[]
    SB->>CB: Mở Combobox ("Tìm kiếm gần đây trên thiết bị này" + "Xóa toàn bộ")
    U->>CB: Chọn một mục lịch sử q
    CB->>SB: onSelectHistory(q)
    SB->>ST: record(q)
    ST->>LS: setItem("ishare.search.history.v1", JSON mới đã đưa q lên đầu)
    ST-->>SB: SearchHistoryEntry[]
    SB->>CB: Đóng popover Combobox
    SB->>SB: Điều hướng /search?q=... (bàn giao sang M06_query-search)
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — xem và chọn mục lịch sử tìm kiếm](diagrams/M06-search-history-report-client-select-sequence.svg)](diagrams/M06-search-history-report-client-select-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Focus vào ô tìm kiếm đang trống:** Người dùng đặt con trỏ vào `SearchField` trên `AppHeader` khi ô nhập chưa có ký tự nào.
2. **Thông báo sự kiện focus lên `SearchBox`:** `SearchField` gọi callback `onFocus()` của `SearchBox`.
3. **Đọc danh sách lịch sử cục bộ:** `SearchBox` gọi `SearchHistoryStore.read()` để nạp danh sách từ khóa gần đây của trình duyệt hiện tại (không gọi API máy chủ).
4. **Đọc khóa lưu trữ từ `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.getItem("ishare.search.history.v1")`.
5. **Nhận mảng JSON lịch sử hợp lệ:** `WindowLocalStorage` trả chuỗi JSON chứa từ 1 đến 10 chuỗi tìm kiếm đã sắp mới nhất ở vị trí `0`.
6. **Chuyển đổi sang `SearchHistoryEntry[]`:** `SearchHistoryStore` parse JSON hợp lệ và trả danh sách mục lịch sử về `SearchBox`.
7. **Mở popover lịch sử (`SCR-M06-01--empty`):** `SearchBox` mở `Combobox` hiển thị tiêu đề `"Tìm kiếm gần đây trên thiết bị này"`, tối đa 10 mục lịch sử và nút `"Xóa toàn bộ"`.
8. **Chọn một mục lịch sử để tìm lại:** Người dùng bấm chuột hoặc nhấn `Enter` vào một mục `q` trên `Combobox`.
9. **Chuyển chuỗi `q` về `SearchBox`:** `Combobox` gọi `onSelectHistory(q)` gửi từ khóa được chọn lên `SearchBox`.
10. **Cập nhật thứ tự lịch sử trước khi tìm kiếm (`AUT-M06-001`):** `SearchBox` gọi `SearchHistoryStore.record(q)` để `trim()`, loại bản sao trùng chính xác, chèn `q` lên đầu danh sách (`position = 0`) và giữ tối đa 10 phần tử.
11. **Lưu mảng lịch sử mới xuống `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.setItem("ishare.search.history.v1", ...)` ghi bền vững thứ tự mới ngay trên trình duyệt.
12. **Trả danh sách vừa cập nhật về `SearchBox`:** `SearchHistoryStore` trả `SearchHistoryEntry[]` mới để đồng bộ state hiển thị của `SearchBox`.
13. **Đóng popover lịch sử:** `SearchBox` đóng `Combobox` và điền `q` vào ô nhập liệu.
14. **Điều hướng sang trang kết quả tìm kiếm:** `SearchBox` điều hướng sang `/search?q=...`, bàn giao luồng gửi yêu cầu tìm bài viết cho biến thể `M06_query-search`.

<!-- sequence-steps:authored:end -->

##### 2. Xóa toàn bộ lịch sử và tự động xóa đa tab khi đăng xuất (`SC-M06-006`, `AUT-M06-002`)

Trình bày luồng chuẩn hai hành động xóa sạch lịch sử: người dùng chủ động bấm `"Xóa toàn bộ"` trên popover và hệ thống tự động xóa sạch đồng bộ mọi tab khi người dùng đăng xuất khỏi tài khoản.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant CB as Combobox
    participant SB as SearchBox
    participant AS as AuthSession
    participant ST as SearchHistoryStore
    participant LS as WindowLocalStorage
    participant BC as AuthBroadcastChannel

    U->>CB: Bấm nút "Xóa toàn bộ" trên popover lịch sử
    CB->>SB: onClearHistory()
    SB->>ST: clear()
    ST->>LS: removeItem("ishare.search.history.v1")
    ST-->>SB: []
    SB->>CB: Đóng popover Combobox tức thì
    Note over U,BC: Khi người dùng đã đăng nhập bấm Đăng xuất (AUT-M06-002)
    U->>AS: Bấm Đăng xuất -> logout()
    AS->>ST: clear() (trong khối finally sau yêu cầu đăng xuất M01)
    ST->>LS: removeItem("ishare.search.history.v1")
    AS->>BC: postMessage("logout")
    BC-->>SB: Đồng bộ các tab đang mở đặt historyItems = []
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — xóa toàn bộ lịch sử và xóa khi đăng xuất](diagrams/M06-search-history-report-client-clear-sequence.svg)](diagrams/M06-search-history-report-client-clear-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Bấm nút `"Xóa toàn bộ"` trên popover:** Người dùng bấm trực tiếp nút `"Xóa toàn bộ"` ở góc trên `Combobox` (không có nút xóa từng dòng lẻ và không mở hộp thoại xác nhận).
2. **Kích hoạt xử lý xóa tại `SearchBox`:** `Combobox` gọi callback `onClearHistory()` lên `SearchBox`.
3. **Yêu cầu xóa sạch kho lưu trữ cục bộ:** `SearchBox` gọi `SearchHistoryStore.clear()` ngay trên trình duyệt mà không phát sinh request máy chủ.
4. **Gỡ khóa lưu trữ khỏi `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.removeItem("ishare.search.history.v1")` xóa hoàn toàn mảng lịch sử.
5. **Trả mảng rỗng về `SearchBox`:** `SearchHistoryStore` trả `[]` để làm rỗng state `historyItems` của `SearchBox`.
6. **Đóng popover tức thì:** `SearchBox` đóng `Combobox` ngay lập tức vì không còn mục lịch sử nào để hiển thị.
7. **Người dùng đã đăng nhập bấm Đăng xuất (`AUT-M06-002`):** Khi kết thúc phiên làm việc, người dùng bấm nút Đăng xuất gọi `AuthSession.logout()` (sau khi gửi yêu cầu thu hồi phiên M01).
8. **Tự động xóa sạch lịch sử trong khối `finally`:** `AuthSession` luôn gọi `SearchHistoryStore.clear()` trong khối `finally` nhằm bảo vệ quyền riêng tư trên máy dùng chung theo `BR-M06-20`.
9. **Xóa khóa lịch sử khỏi `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.removeItem("ishare.search.history.v1")`.
10. **Phát thông điệp đăng xuất tới mọi tab trình duyệt:** `AuthSession` gọi `AuthBroadcastChannel.postMessage("logout")` trên kênh `"ishare-auth"`.
11. **Đồng bộ dọn state trên các tab khác:** `AuthBroadcastChannel` chuyển sự kiện tới `SearchBox` đang mở ở các tab khác để đặt `historyItems = []` và đóng popover lịch sử ngay lập tức.

<!-- sequence-steps:authored:end -->

#### Phía server

**Không có biểu đồ tuần tự phía Server** vì toàn bộ vòng đời lịch sử tìm kiếm nằm 100% phía trình duyệt (`FR-M06-05.02`, `BR-M06-20`, `DB-M06`). Khi người dùng chọn một mục lịch sử để tìm lại, luồng HTTP tìm bài viết tương ứng được đặc tả tại [M06-02 Tìm kiếm theo từ khóa](../M06_query-search/report.md#563-biểu-đồ-tuần-tự).
