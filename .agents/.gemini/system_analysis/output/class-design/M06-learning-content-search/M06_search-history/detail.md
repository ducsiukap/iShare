<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết cho M06-04 — Lịch sử tìm kiếm cục bộ (Client-only Search History). -->

# M06-04 — Thiết kế chi tiết: Lịch sử tìm kiếm cục bộ

> **Tài liệu liên quan:** [analysis-design.md](analysis-design.md) · [M06_common/detail.md](../M06_common/detail.md) · [report.md](report.md)

## 1. Phạm vi nhánh luồng và liên kết phần dùng chung

Biến thể **M06-04** xử lý trọn vẹn vòng đời lịch sử tìm kiếm cục bộ trên trình duyệt (`SC-M06-004`, `SC-M06-005`, `SC-M06-006`, `AUT-M06-001`, `AUT-M06-002`):

- **Xem lịch sử (`SC-M06-004`):** Focus ô `SCR-M06-01` khi đang trống (hoặc xóa sạch chữ trong ô) → nếu có ≥ 1 mục trong `localStorage`, mở `SCR-M06-01--empty` (`"Tìm kiếm gần đây trên thiết bị này"` + nút `"Xóa toàn bộ"`, tối đa 10 chuỗi, mới nhất trên cùng); nếu rỗng (0 mục), không mở khung lịch sử.
- **Ghi lịch sử (`AUT-M06-001`):** Chỉ ghi khi gửi truy vấn có chữ (`trimmed !== ""`) qua Enter, nút tìm hoặc chọn lại một mục lịch sử. Khử trùng chuỗi chính xác đã `trim()`, đưa lên đầu và giới hạn tối đa 10 mục. Không ghi khi gửi rỗng, chọn gợi ý thực thể hay duyệt Chủ đề/Tag.
- **Chọn mục lịch sử (`SC-M06-005`):** Bấm hoặc Enter vào một mục lịch sử → đẩy mục đó lên đầu danh sách trước khi điều hướng `/search?q=...` (bàn giao sang `M06_query-search`; lịch sử vẫn được cập nhật kể cả khi trang kết quả gặp `429` hay không có bài).
- **Xóa toàn bộ (`SC-M06-006`):** Bấm `"Xóa toàn bộ"` → xóa sạch `localStorage`, đóng popover tức thì (không có xóa từng dòng, không có hộp thoại xác nhận, không gọi API).
- **Tự động xóa khi đăng xuất (`AUT-M06-002`, `BR-M06-20`):** `AuthSession.logout()` xóa sạch `SearchHistoryStore` và đồng bộ tới mọi tab khác đang mở qua `BroadcastChannel('ishare-auth')` và sự kiện `storage`.

---

## 2. Thiết kế chi tiết phía Client

Biến thể M06-04 nằm trong kiến trúc Client dùng chung ([M06_common/detail.md §5](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02)) và được phóng to riêng tầng lưu trữ cục bộ cùng đồng bộ đa tab dưới đây.

### 2.1 Biểu đồ lớp Client tổng thể (dùng chung M06)

![Sơ đồ lớp Client chuẩn cho SCR-M06-01 và SCR-M06-02](../M06_common/diagrams/m06-00-client-classes.svg)

### 2.2 Biểu đồ lớp Client chuyên sâu cho Lịch sử tìm kiếm cục bộ (`M06-04`)

```mermaid
classDiagram
    class SearchBox {
        <<SCR-M06-01>>
        +query: string
        +isOpen: boolean
        +activeIndex: number
        +historyItems: string[]
        +onFocus(): void
        +onSubmit(e: FormEvent): void
        +onSelectHistory(q: string): void
        +onClearHistory(): void
        +syncHistoryFromStorage(): void
    }

    class SearchField {
        <<UI-KIT>>
        +value: string
        +onFocus(): void
        +onClear(): void
    }

    class Combobox {
        <<UI-KIT>>
        +open: boolean
        +headerTitle: string
        +clearActionLabel: string
        +items: string[]
        +activeIndex: number
        +onSelect(q: string): void
        +onClearAll(): void
    }

    class SearchHistoryStore {
        <<features/discovery/history.ts>>
        +STORAGE_KEY: string
        +MAX_ITEMS: number
        -memoryFallback: string[]
        -listeners: Set~HistoryListener~
        +read(): string[]
        +record(rawQuery: string): string[]
        +clear(): void
        +subscribe(fn: HistoryListener): Unsubscribe
        -parseSafe(raw: string): string[]
        -writeSafe(items: string[]): void
    }

    class WindowLocalStorage {
        <<Browser Web Storage API>>
        +getItem(key: string): string
        +setItem(key: string, value: string): void
        +removeItem(key: string): void
    }

    class AuthSession {
        <<shared/auth.ts>>
        -channel: BroadcastChannel
        +logout(): Promise~void~
        -onBroadcastMessage(msg: string): void
    }

    class AuthBroadcastChannel {
        <<Browser BroadcastChannel ishare-auth>>
        +postMessage(event: string): void
        +onmessage: EventHandler
    }

    SearchBox *-- SearchField : mounts input
    SearchBox *-- Combobox : renders SCR-M06-01--empty
    SearchBox --> SearchHistoryStore : reads records clears subscribes
    SearchHistoryStore --> WindowLocalStorage : persists JSON array
    AuthSession --> SearchHistoryStore : clears on logout
    AuthSession --> AuthBroadcastChannel : broadcasts logout to all tabs
```
![Sơ đồ lớp Client chuyên sâu cho biến thể M06-04 Lịch sử tìm kiếm cục bộ](diagrams/m06-04-client-classes.svg)

### 2.3 Hợp đồng dữ liệu `localStorage` và xử lý ngoại lệ trình duyệt

- **Khóa lưu trữ:** `"ishare.search.history.v1"` (JSON array tối đa 10 phần tử kiểu `string`):
```json
[
  "tích phân từng phần",
  "định luật bảo toàn động lượng",
  "cấu trúc dữ liệu cây nhị phân"
]
```
- **Thuật toán `SearchHistoryStore.record(rawQuery)`:**
  1. `const trimmed = rawQuery.trim();`
  2. Nếu `trimmed.length === 0` → trả nguyên danh sách hiện tại (không sửa `localStorage`).
  3. Đọc mảng `current = read()`.
  4. Tạo `next = [trimmed, ...current.filter((item) => item !== trimmed)].slice(0, 10)`.
  5. Ghi `writeSafe(next)` vào `localStorage` (và cập nhật `memoryFallback`), thông báo `listeners`.
- **Xử lý lỗi `localStorage` an toàn:**
  - Nếu `localStorage.getItem` chứa JSON lỗi hoặc không phải `string[]` → `parseSafe` xóa khóa lỗi bằng `removeItem` và trả `[]`.
  - Nếu `localStorage.setItem` / `removeItem` ném `SecurityError` hoặc `QuotaExceededError` (trình duyệt chặn storage) → giữ dữ liệu trong `memoryFallback` và không ném ngoại lệ làm gián đoạn điều hướng sang `/search?q=...`.

---

## 3. Thiết kế chi tiết phía Server

**Không áp dụng (Zero Server Footprint).** Theo `FR-M06-05.02`, `BR-M06-20` và `DB-M06` (đã chốt):
- Máy chủ backend (`vn.ishare.discovery`) **không** cung cấp endpoint đọc/ghi/xóa lịch sử tìm kiếm và **không** lưu nội dung từ khóa tìm kiếm của người dùng vào cơ sở dữ liệu hay bảng log (`FR-M13-08.01`, `RULE-M06-002`).
- Khi người dùng bấm đăng xuất, `AuthSession.logout()` gọi `POST /api/v1/auth/logout` (thuộc M01) để thu hồi phiên, đồng thời gọi cục bộ `SearchHistoryStore.clear()` ngay trong trình duyệt (kể cả khi request đăng xuất mạng bị lỗi vẫn phải xóa sạch lịch sử cục bộ trong khối `finally`).

---

## 4. Kịch bản tương tác chi tiết

### 4.1 Bảng thứ tự thực thi (4 thao tác chính + nhánh lỗi bộ nhớ trình duyệt)

| Bước | Phía | Luồng / Nhánh | Thành phần gọi → bị gọi | Đầu vào / Điều kiện | Kết quả & Xử lý lỗi |
|---|---|---|---|---|---|
| 1 | Client | Xem lịch sử (`SC-M06-004`) | `SearchField.onFocus` → `SearchBox` → `SearchHistoryStore.read()` → `WindowLocalStorage.getItem` | `query.trim() === ""` | Có 1..10 mục → mở `Combobox` (`SCR-M06-01--empty`); 0 mục → giữ popover đóng. JSON hỏng → tự dọn khóa và trả `[]` |
| 2 | Client | Chọn mục lịch sử (`SC-M06-005`) | `Combobox.onSelect(q)` → `SearchBox.onSelectHistory(q)` → `SearchHistoryStore.record(q)` → `Router.navigate` | Người dùng bấm hoặc nhấn Enter trên mục `q` | Đẩy `q` lên `index 0`, cắt tối đa 10 mục, gán `query = q`, đóng popover, điều hướng `/search?q=...` sang `M06_query-search` (lưu thành công trước khi HTTP tìm kiếm chạy) |
| 3 | Client | Lỗi Web Storage (ẩn danh nghiêm ngặt) | `SearchHistoryStore.writeSafe` → `WindowLocalStorage.setItem` | Trình duyệt ném `SecurityError` hoặc `QuotaExceededError` | Bắt ngoại lệ, cập nhật `memoryFallback`, vẫn tiếp tục điều hướng `/search?q=...` bình thường |
| 4 | Client | Xóa toàn bộ (`SC-M06-006`) | `Combobox.onClearAll` → `SearchBox.onClearHistory` → `SearchHistoryStore.clear()` | Người dùng bấm `"Xóa toàn bộ"` | Gọi `removeItem(STORAGE_KEY)`, đặt `historyItems = []`, đóng popover tức thì, không gọi API |
| 5 | Client | Xóa khi đăng xuất (`AUT-M06-002`) | `UserLayout` (nút Đăng xuất) → `AuthSession.logout()` → `SearchHistoryStore.clear()` + `BroadcastChannel.postMessage('logout')` | User/Mod/Admin đăng xuất ở Tab A | Trong khối `finally` của `logout()`: xóa sạch `localStorage` + phát `'logout'`; Tab B đang mở nhận sự kiện và đặt `historyItems = []` ngay lập tức |

### 4.2 Biểu đồ tuần tự phía Client (`M06-04` — Xem, Chọn, Xóa toàn bộ & Đăng xuất đa tab)

```mermaid
sequenceDiagram
    autonumber
    participant U as Người dùng (Guest/User)
    participant SB as SearchBox (SCR-M06-01)
    participant Store as SearchHistoryStore
    participant LS as WindowLocalStorage
    participant Router as React Router
    participant Auth as AuthSession (shared/auth.ts)
    participant BC as BroadcastChannel (ishare-auth)

    Note over SB,LS: 100% phía Client, không có lời gọi API ghi hay đọc lịch sử máy chủ
    U->>SB: Focus vào SearchField khi ô trống
    SB->>Store: read()
    Store->>LS: getItem("ishare.search.history.v1")
    alt Có 1..10 mục hợp lệ
        LS-->>Store: JSON array (mới nhất ở vị trí 0)
        Store-->>SB: historyItems (1..10 phần tử)
        SB->>SB: Mở Combobox ("Tìm kiếm gần đây trên thiết bị này" + "Xóa toàn bộ")
        alt Người dùng chọn một mục lịch sử q
            U->>SB: Bấm hoặc nhấn Enter trên mục q
            SB->>Store: record(q) (trim, xóa trùng, chèn đầu, cắt còn 10)
            Store->>LS: setItem("ishare.search.history.v1", JSON)
            Note over Store: Nếu StorageError thì giữ memoryFallback, không chặn tìm kiếm
            Store-->>SB: Danh sách mới đã cập nhật
            SB->>Router: navigate("/search?q=" + encodeURIComponent(q))
            Note over Router: Bàn giao sang M06_query-search để gọi API tìm bài viết
        else Người dùng bấm "Xóa toàn bộ"
            U->>SB: Bấm nút "Xóa toàn bộ"
            SB->>Store: clear()
            Store->>LS: removeItem("ishare.search.history.v1")
            Store-->>SB: []
            SB->>SB: Đóng popover tức thì (không gọi API)
        end
    else Danh sách rỗng (0 mục) hoặc dữ liệu JSON hỏng đã tự dọn
        LS-->>Store: null
        Store-->>SB: []
        SB->>SB: Giữ popover lịch sử đóng
    end

    opt Người dùng đã đăng nhập bấm Đăng xuất (AUT-M06-002)
        U->>Auth: logout()
        Note over Auth: Gọi POST /api/v1/auth/logout (M01) thu hồi phiên
        Auth->>Store: clear() (trong khối finally để luôn xóa lịch sử cục bộ)
        Store->>LS: removeItem("ishare.search.history.v1")
        Auth->>BC: postMessage("logout")
        BC-->>SB: Thông báo các tab khác đặt historyItems = []
    end
```
![Biểu đồ tuần tự phía Client cho biến thể M06-04 Lịch sử tìm kiếm cục bộ](diagrams/m06-04-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Focus vào ô tìm kiếm đang trống:** Người dùng (Guest hoặc người đã đăng nhập) đặt con trỏ vào `SearchField` trên `SearchBox` (`SCR-M06-01`) khi ô nhập đang rỗng; toàn bộ thao tác lịch sử diễn ra 100% phía Client và không gọi API máy chủ.
2. **Đọc danh sách lịch sử từ bộ quản lý cục bộ:** `SearchBox` gọi `SearchHistoryStore.read()` để nạp danh sách từ khóa gần đây lưu trên trình duyệt hiện tại.
3. **Truy xuất chuỗi JSON từ `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.getItem("ishare.search.history.v1")` để đọc dữ liệu bền vững cục bộ.
4. **Nhánh có 1..10 mục hợp lệ — Nhận mảng JSON đã lưu:** `WindowLocalStorage` trả về chuỗi JSON array gồm 1..10 từ khóa đã được sắp theo thứ tự mới nhất ở vị trí đầu (`index 0`).
5. **Trả danh sách lịch sử về `SearchBox`:** `SearchHistoryStore` kiểm tra hợp lệ qua `parseSafe` và trả mảng `historyItems` (1..10 phần tử) về `SearchBox`.
6. **Mở popover lịch sử cục bộ (`SCR-M06-01--empty`):** `SearchBox` mở `Combobox` hiển thị tiêu đề `"Tìm kiếm gần đây trên thiết bị này"`, tối đa 10 chuỗi tìm kiếm và nút `"Xóa toàn bộ"` (không có nút xóa từng dòng lẻ).
7. **Nhánh người dùng chọn một mục lịch sử `q`:** Người dùng bấm chuột hoặc nhấn `Enter` vào một mục `q` trong danh sách lịch sử của `SearchBox`.
8. **Đẩy mục vừa chọn lên đầu danh sách (`AUT-M06-001`):** `SearchBox` gọi `SearchHistoryStore.record(q)` để `trim()`, loại bản sao trùng chính xác, chèn `q` vào vị trí 0 và cắt tối đa 10 phần tử trước khi điều hướng.
9. **Ghi đè mảng lịch sử mới vào `localStorage`:** `SearchHistoryStore` tuần tự hóa mảng mới thành JSON và gọi `WindowLocalStorage.setItem("ishare.search.history.v1", JSON)` (nếu trình duyệt ném `SecurityError` hoặc `QuotaExceededError`, store bắt lỗi an toàn và giữ trong `memoryFallback` để không chặn việc tìm kiếm).
10. **Cập nhật state danh sách mới về `SearchBox`:** `SearchHistoryStore` trả mảng `historyItems` vừa cập nhật về `SearchBox` và thông báo cho các listener đăng ký.
11. **Điều hướng sang trang kết quả tìm kiếm (`M06_query-search`):** `SearchBox` đóng popover và gọi `React Router.navigate("/search?q=" + encodeURIComponent(q))` để bàn giao sang luồng tìm bài viết (kể cả trang đích sau đó gặp `429` hay 0 kết quả thì mục `q` vẫn đã được đẩy lên đầu).
12. **Nhánh người dùng bấm `"Xóa toàn bộ"` (`SC-M06-006`):** Người dùng bấm nút `"Xóa toàn bộ"` ở góc trên popover lịch sử trên `SearchBox`.
13. **Kích hoạt lệnh xóa sạch cục bộ:** `SearchBox` gọi `SearchHistoryStore.clear()` ngay lập tức mà không mở hộp thoại xác nhận và không gọi API máy chủ.
14. **Xóa khóa lưu trữ khỏi `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.removeItem("ishare.search.history.v1")` đồng thời làm rỗng `memoryFallback`.
15. **Trả danh sách rỗng về `SearchBox`:** `SearchHistoryStore` trả `[]` để cập nhật state `historyItems` trên giao diện.
16. **Đóng popover lịch sử tức thì:** `SearchBox` đóng `Combobox` ngay lập tức (do danh sách rỗng 0 mục không hiển thị khung lịch sử).
17. **Nhánh danh sách rỗng (0 mục) hoặc JSON hỏng đã tự dọn:** Khi chưa từng tìm kiếm hoặc dữ liệu lỗi bị `parseSafe` xóa khóa, `WindowLocalStorage` trả `null`.
18. **Trả mảng rỗng về `SearchBox`:** `SearchHistoryStore` trả `[]` cho `SearchBox`.
19. **Giữ popover lịch sử đóng:** `SearchBox` giữ `Combobox` ở trạng thái đóng, không hiện khung lịch sử rỗng trên giao diện.
20. **Nhánh tùy chọn — Người dùng đã đăng nhập bấm Đăng xuất (`AUT-M06-002`):** Người dùng bấm đăng xuất kích hoạt `AuthSession.logout()` trong `shared/auth.ts` (gọi `POST /api/v1/auth/logout` thuộc M01 để thu hồi phiên trên máy chủ).
21. **Tự động xóa sạch lịch sử trong khối `finally`:** `AuthSession` luôn gọi `SearchHistoryStore.clear()` trong khối `finally` (bảo đảm lịch sử cục bộ vẫn bị xóa sạch theo `BR-M06-20` ngay cả khi request đăng xuất mạng bị lỗi).
22. **Gỡ bỏ khóa lịch sử khỏi `localStorage`:** `SearchHistoryStore` gọi `WindowLocalStorage.removeItem("ishare.search.history.v1")` xóa hoàn toàn lịch sử trên thiết bị dùng chung.
23. **Phát tín hiệu đăng xuất tới mọi tab trình duyệt đang mở:** `AuthSession` gọi `BroadcastChannel("ishare-auth").postMessage("logout")` để đồng bộ đa tab tức thì.
24. **Các tab khác tự động xóa state lịch sử đang giữ:** `BroadcastChannel` chuyển thông điệp `"logout"` tới `SearchBox` ở mọi tab khác đang mở, đặt `historyItems = []` và đóng popover lịch sử nếu đang mở.

<!-- sequence-steps:authored:end -->

---

## 5. Ma trận kiểm chứng kịch bản (`SC-M06-004`, `SC-M06-005`, `SC-M06-006`, `AUT-M06-001`, `AUT-M06-002`)

| Mã SC / Quy tắc | Mô tả tình huống | Thành phần xử lý trong thiết kế | Trạng thái phủ |
|---|---|---|---|
| `SC-M06-004` M1–M2, E1 | Focus ô trống hiển thị tối đa 10 chuỗi mới nhất trước cùng nút `"Xóa toàn bộ"`; danh sách rỗng không hiện khung lịch sử | `SearchBox.onFocus`, `SearchHistoryStore.read`, `Combobox` (`SCR-M06-01--empty`) | Đầy đủ |
| `SC-M06-004` E2–E3 | Chỉ lưu trên trình duyệt hiện tại, không đồng bộ thiết bị khác; hoạt động cho cả Guest và User | `WindowLocalStorage` (`"ishare.search.history.v1"`), không gọi API server | Đầy đủ |
| `AUT-M06-001`, `NOTE-M06-02` | `trim()` chuỗi, khử trùng chính xác đưa lên đầu, vượt 10 mục tự bỏ mục cũ nhất | `SearchHistoryStore.record(rawQuery)` | Đầy đủ |
| `SC-M06-005` M1–M4, E1–E7 | Chọn mục lịch sử đẩy lên đầu và gửi tìm kiếm ngay (kể cả khi tìm kiếm bị `429` hoặc 0 bài thì mục lịch sử vẫn được đẩy lên đầu); tính 1 lượt vào hạn mức tìm kiếm ở `M06_query-search` | `SearchBox.onSelectHistory` gọi `record(q)` trước `navigate('/search?q=...')` | Đầy đủ |
| `SC-M06-006` M1–M2 | Bấm `"Xóa toàn bộ"` xóa sạch ngay lập tức, đóng popover, không có nút xóa từng mục lẻ | `SearchBox.onClearHistory`, `SearchHistoryStore.clear`, `Combobox` không render nút xóa từng dòng | Đầy đủ |
| `SC-M06-006` E1, `AUT-M06-002` | Đăng xuất xóa sạch lịch sử trình duyệt và đồng bộ các tab đang mở | `AuthSession.logout()` gọi `SearchHistoryStore.clear()` trong `finally` + `BroadcastChannel('ishare-auth')` | Đầy đủ |
| `FR-M06-05.05`, `BR-M06-20` | Chọn gợi ý thực thể, gửi ô trống, hoặc mở trang Chủ đề/Tag không ghi vào lịch sử | `M06_autocomplete` và `M06_filter-browse` tuyệt đối không gọi `SearchHistoryStore.record()` | Đầy đủ |
