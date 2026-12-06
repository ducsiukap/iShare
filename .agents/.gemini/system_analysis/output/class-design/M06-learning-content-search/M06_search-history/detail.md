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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người dùng (Guest/User)` → `SearchBox (SCR-M06-01)` — `Focus vào SearchField khi ô trống`
   - Ngữ cảnh: `100% phía Client, không có lời gọi API ghi hay đọc lịch sử máy chủ`
2. `SearchBox (SCR-M06-01)` → `SearchHistoryStore` — `read()`
3. `SearchHistoryStore` → `WindowLocalStorage` — `getItem("ishare.search.history.v1")`
4. `WindowLocalStorage` → `SearchHistoryStore` — `JSON array (mới nhất ở vị trí 0)` · Nhánh `Có 1..10 mục hợp lệ`
5. `SearchHistoryStore` → `SearchBox (SCR-M06-01)` — `historyItems (1..10 phần tử)`
6. `SearchBox (SCR-M06-01)` → `SearchBox (SCR-M06-01)` — `Mở Combobox ("Tìm kiếm gần đây trên thiết bị này" + "Xóa toàn bộ")`
7. `Người dùng (Guest/User)` → `SearchBox (SCR-M06-01)` — `Bấm hoặc nhấn Enter trên mục q` · Nhánh `Có 1..10 mục hợp lệ` → `Người dùng chọn một mục lịch sử q`
8. `SearchBox (SCR-M06-01)` → `SearchHistoryStore` — `record(q) (trim, xóa trùng, chèn đầu, cắt còn 10)`
9. `SearchHistoryStore` → `WindowLocalStorage` — `setItem("ishare.search.history.v1", JSON)`
10. `SearchHistoryStore` → `SearchBox (SCR-M06-01)` — `Danh sách mới đã cập nhật`
   - Ngữ cảnh: `Nếu StorageError thì giữ memoryFallback, không chặn tìm kiếm`
11. `SearchBox (SCR-M06-01)` → `React Router` — `navigate("/search?q=" + encodeURIComponent(q))`
   - Ngữ cảnh: `Bàn giao sang M06_query-search để gọi API tìm bài viết`
12. `Người dùng (Guest/User)` → `SearchBox (SCR-M06-01)` — `Bấm nút "Xóa toàn bộ"` · Nhánh `Có 1..10 mục hợp lệ` → `Người dùng bấm "Xóa toàn bộ"`
13. `SearchBox (SCR-M06-01)` → `SearchHistoryStore` — `clear()`
14. `SearchHistoryStore` → `WindowLocalStorage` — `removeItem("ishare.search.history.v1")`
15. `SearchHistoryStore` → `SearchBox (SCR-M06-01)` — `[]`
16. `SearchBox (SCR-M06-01)` → `SearchBox (SCR-M06-01)` — `Đóng popover tức thì (không gọi API)`
17. `WindowLocalStorage` → `SearchHistoryStore` — `null` · Nhánh `Danh sách rỗng (0 mục) hoặc dữ liệu JSON hỏng đã tự dọn`
18. `SearchHistoryStore` → `SearchBox (SCR-M06-01)` — `[]`
19. `SearchBox (SCR-M06-01)` → `SearchBox (SCR-M06-01)` — `Giữ popover lịch sử đóng`
20. `Người dùng (Guest/User)` → `AuthSession (shared/auth.ts)` — `logout()` · Nhánh `Người dùng đã đăng nhập bấm Đăng xuất (AUT-M06-002)`
21. `AuthSession (shared/auth.ts)` → `SearchHistoryStore` — `clear() (trong khối finally để luôn xóa lịch sử cục bộ)`
   - Ngữ cảnh: `Gọi POST /api/v1/auth/logout (M01) thu hồi phiên`
22. `SearchHistoryStore` → `WindowLocalStorage` — `removeItem("ishare.search.history.v1")`
23. `AuthSession (shared/auth.ts)` → `BroadcastChannel (ishare-auth)` — `postMessage("logout")`
24. `BroadcastChannel (ishare-auth)` → `SearchBox (SCR-M06-01)` — `Thông báo các tab khác đặt historyItems = []`

<!-- sequence-steps:end -->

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
