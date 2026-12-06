<!-- [Vietnamese Doc] Tài liệu phân tích và thiết kế lớp cho M06-04 — Lịch sử tìm kiếm cục bộ (Client-only Search History). -->

# M06-04 — Phân tích & Thiết kế lớp: Lịch sử tìm kiếm cục bộ

> **Phần dùng chung:** Khung thanh tìm kiếm `SCR-M06-01`, hợp đồng `SearchBox`/`SearchField`/`Combobox` và luồng `AuthSession` dùng chung được quy định tại [M06_common/detail.md](../M06_common/detail.md).

## Cơ sở nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Phần trích dẫn | Trạng thái nguồn |
|---|---|---|
| `docs/specs/fr/FR-M06.md` (v1.5) | `FR-M06-05.01`..`05.10`, `BR-M06-20` | **Đã chốt** |
| `docs/specs/us/US-M06.md` (skill 2.3) | `UC-M06-005`, `UC-M06-009`, `UC-M06-022`, `AUT-M06-001`, `AUT-M06-002` | **Chờ duyệt** |
| `docs/specs/scenarios/M06/SC-M06.md` (skill 1.5) | `SC-M06-004` (M1–M2, E1–E3), `SC-M06-005` (M1–M4, E1–E7), `SC-M06-006` (M1–M2, E1), `NOTE-M06-02` | **Đang soạn** |
| `ARCH-001-kien-truc-va-skeleton.md` (v0.5) | §5.16 (`discovery` không lưu lịch sử server), §7.2 (`auth.ts` + `BroadcastChannel('ishare-auth')`) | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| `DB-M06.md` (v1.0) | Xác nhận không có bảng DB lịch sử tìm kiếm | **Đã chốt** |
| `screen-inventory.md` (v1.1), `UI-KIT.md` (v1.2), artboard `SCR-M06-01--empty` | Đầu mục `"Tìm kiếm gần đây trên thiết bị này"` + nút `"Xóa toàn bộ"` | **Đã chốt** |
| `source/frontend/src/shared/auth.ts` | `logout()`, `BroadcastChannel('ishare-auth')` (cần bổ sung gọi `searchHistoryStore.clear()`) | **Mã nền hiện hành** |

---

## 1. Phân tích bài toán

### 1.1 Phạm vi, tác nhân và ranh giới biến thể

- **Tác nhân:** Mọi vai trò (`ACT-001` Guest, `ACT-002` User, `ACT-003` Mod/Admin) thao tác trên thanh tìm kiếm toàn cục `SCR-M06-01` trên cùng một trình duyệt/thiết bị.
- **Nguyên tắc kiến trúc cốt lõi — 100% phía Client (`FR-M06-05.02`, `BR-M06-20`):**
  - Toàn bộ danh sách tối đa **10** từ khóa tìm kiếm gần đây chỉ được lưu trong **`localStorage`** của trình duyệt, **tuyệt đối không gửi lên máy chủ**, **không tạo bảng DB**, và **không đồng bộ** giữa các thiết bị hay trình duyệt khác nhau.
  - Không gắn khóa lưu trữ theo `userId` (vì hoạt động giống nhau cho cả Guest và người đăng nhập trên thiết bị đó), nhưng **bắt buộc xóa sạch toàn bộ khi đăng xuất** (`FR-M06-05.10`, `AUT-M06-002`) để bảo vệ quyền riêng tư trên máy dùng chung.
- **Ranh giới loại trừ:**
  - **Không** có chức năng xóa từng mục lẻ — chỉ có nút `"Xóa toàn bộ"` (`FR-M06-05.08`, `SC-M06-006` M2).
  - **Không** ghi lịch sử khi: (a) gửi chuỗi rỗng/toàn khoảng trắng, (b) bấm chọn mục gợi ý thực thể (`M06_autocomplete`), (c) mở trang Chủ đề/Tag hay đổi bộ lọc/sắp xếp (`M06_filter-browse`).
  - Khi người dùng bấm chọn một mục trong danh sách lịch sử, biến thể này cập nhật thứ tự lịch sử rồi bàn giao việc gọi API tìm bài sang biến thể [M06_query-search](../M06_query-search/analysis-design.md).

### 1.2 Bảng truy vết Kịch bản — Màn hình — Thao tác logic

| Bước SC / Luật | Màn hình & Trạng thái | Control vào / ra / gửi | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M06-004` M1–M2, E1–E3 | `SCR-M06-01--empty` | `inputQuery` (`in`, `onFocus`), `historyList` (`out`), `clearAllBtn` (`sub`) | `A10_openRecentHistory()` (client) → đọc `SearchHistoryStore.read()`; nếu có ≥ 1 mục mở popover `"Tìm kiếm gần đây trên thiết bị này"` kèm nút `"Xóa toàn bộ"`; nếu rỗng (0 mục) thì không mở khung lịch sử rỗng |
| `AUT-M06-001`, `NOTE-M06-02` | `SCR-M06-01` (khi nhấn Enter) | `submitSearchAction` (`sub`) | `A11_recordQueryLocally(rawQ)` (client) → `trimmed = rawQ.trim()`; nếu rỗng bỏ qua; ngược lại xóa phần tử trùng chính xác chuỗi đã `trim()` (nếu có), chèn lên vị trí `0`, cắt giữ tối đa 10 phần tử và lưu `localStorage` |
| `SC-M06-005` M1–M4, E1–E7 | `SCR-M06-01--empty` → `SCR-M06-02` | `historyItemOption` (`sub`) | `A12_selectHistoryItemAndSearch(q)` (client) → gọi `A11_recordQueryLocally(q)` (đẩy lên đầu danh sách trước khi gửi HTTP — vẫn giữ lịch sử kể cả khi tìm kiếm sau đó bị `429` hoặc 0 kết quả), đóng popover và điều hướng `/search?q={encodeURIComponent(q)}` sang `M06_query-search` |
| `SC-M06-006` M1–M2 | `SCR-M06-01--empty` | `clearAllBtn` (`sub`) | `A13_clearAllHistory()` (client) → xóa khóa `localStorage`, đặt `historyItems = []`, đóng popover tức thì; không gọi API, không hỏi xác nhận |
| `SC-M06-006` E1, `AUT-M06-002` | Mọi màn có nút Đăng xuất (`UserLayout`) | `logoutAction` (`sub`) | `A14_clearHistoryOnLogout()` (client) → `AuthSession.logout()` gọi `SearchHistoryStore.clear()` và phát thông điệp `'logout'` qua `BroadcastChannel('ishare-auth')`; mọi tab đang mở tự đồng bộ xóa `historyItems` về `[]` |

### 1.3 Danh sách lớp phân tích tham gia biến thể

| Lớp phân tích | Stereotype | Vai trò trong biến thể M06-04 |
|---|---|---|
| `SearchBoxBoundary` | `<<boundary>>` | Mở danh sách lịch sử khi focus ô trống, nhận thao tác chọn mục hoặc bấm `"Xóa toàn bộ"`, đóng popover |
| `SearchHistoryItem` | `<<local-entity>>` | Thực thể cục bộ trên trình duyệt (`0..10` mục) gồm `queryText` và thứ tự `position` (`0` = mới nhất) |
| `SearchResultBoundary` | `<<boundary>>` | Đích điều hướng `/search?q=...` khi người dùng chọn một mục lịch sử (`M06_query-search`) |

> **Không có thực thể Server / DB:** Biến thể M06-04 không đọc và không ghi bất kỳ thực thể backend nào (`FR-M06-05.02`, `DB-M06`).

### 1.4 Biểu đồ lớp phân tích

Biến thể M06-04 chỉ sử dụng nhánh bên trái phía trên (`SearchBoxBoundary` → `0..10 SearchHistoryItem` và điều hướng sang `SearchResultBoundary`) trong sơ đồ lớp phân tích chuẩn tại [M06_common/detail.md §4](../M06_common/detail.md#4-sơ-đồ-lớp-phân-tích-chuẩn-dùng-chung-cho-4-biến-thể):

![Sơ đồ lớp phân tích chuẩn cho M06 (M06-04 chỉ dùng SearchBoxBoundary và SearchHistoryItem cục bộ)](../M06_common/diagrams/m06-00-analysis-classes.svg)

---

## 2. Thiết kế kiến trúc lớp (Client-only — không có tầng Server)

### 2.1 Kiến trúc phía Client

#### Bảng 2.1a — Các control hiển thị trên giao diện (`SCR-M06-01--empty`)

| Control giao diện | Component UI-KIT | Sự kiện | Dữ liệu hiển thị | Hành vi xử lý |
|---|---|---|---|---|
| Ô nhập trống được focus | `SearchField` (`<input role="combobox">`) | `onFocus`, `onKeyDown` | `query === ""` | Khi `historyItems.length > 0`, mở `Combobox` hiển thị danh sách lịch sử; hỗ trợ di chuyển bằng `ArrowDown`/`ArrowUp` và `Enter` |
| Tiêu đề khối lịch sử | `ComboboxGroupHeader` | — | `"Tìm kiếm gần đây trên thiết bị này"` | Luôn hiển thị cùng nút `"Xóa toàn bộ"` khi có ≥ 1 mục lịch sử |
| Nút Xóa toàn bộ | `Button` (`variant="ghost"`, size nhỏ) | `onClick` | Nhãn `"Xóa toàn bộ"` | Gọi `SearchHistoryStore.clear()`, đặt `historyItems = []`, đóng popover tức thì (không có nút xóa từng dòng lẻ) |
| Từng dòng lịch sử | `ComboboxOption` (icon đồng hồ + văn bản `q`) | `onClick` / `Enter` | Tối đa 10 chuỗi, mới nhất đứng đầu | Gọi `SearchHistoryStore.record(q)` (đẩy lên đầu), gán `query = q`, đóng popover và `navigate('/search?q=...')` |

#### Bảng 2.1b — Trạng thái ẩn và vòng đời phía Client

| Tên trạng thái ẩn | Kiểu dữ liệu | Chủ sở hữu | Nguồn khởi tạo | Quy tắc cập nhật & Reset |
|---|---|---|---|---|
| `STORAGE_KEY` | `const string` (`"ishare.search.history.v1"`) | `SearchHistoryStore` | Hằng module `features/discovery/history.ts` | Khóa duy nhất lưu mảng JSON chuỗi trong `window.localStorage` |
| `memoryFallback` | `string[]` | `SearchHistoryStore` | `[]` | Chỉ dùng dự phòng trong bộ nhớ phiên tab khi `localStorage` bị chặn (`SecurityError` / `QuotaExceededError` ở chế độ ẩn danh nghiêm ngặt) |
| `historyItems` | `string[]` (0..10 phần tử) | `SearchBox` | `SearchHistoryStore.read()` khi mount và mỗi lần `onFocus` | Cập nhật ngay sau `record()`, `clear()`, sự kiện `window` `'storage'` (tab khác sửa/xóa), hoặc sự kiện `'logout'` từ `BroadcastChannel('ishare-auth')` |
| `isOpen` & `activeIndex` | `boolean`, `number` | `SearchBox` | `false`, `-1` | Khi `query.trim() === ""` và `historyItems.length === 0` thì giữ popover ẩn; khi `clear()` đặt `isOpen = false`, `activeIndex = -1` |

### 2.2 Kiến trúc phía Server

**Không có thành phần Server.** Theo `FR-M06-05.02`, `BR-M06-20` và `DB-M06` (đã chốt), lịch sử tìm kiếm hoàn toàn cục bộ trên trình duyệt:
- Không có Controller, Service, Repository hay bảng PostgreSQL nào dành cho lịch sử tìm kiếm.
- Luồng đăng xuất phía Server (`POST /api/v1/auth/logout` thuộc M01) chỉ thu hồi `session` / cookie `ISHARE_RT` như hiện hành; việc xóa lịch sử tìm kiếm diễn ra hoàn toàn trong `shared/auth.ts#logout()` và listener `BroadcastChannel('ishare-auth')` phía Client.

### 2.3 Ánh xạ thao tác logic → thành phần cài đặt

| Mã thao tác logic | Thành phần cài đặt | Phương thức | Ghi chú kỹ thuật |
|---|---|---|---|
| `A10_openRecentHistory` | `SearchBox` → `SearchHistoryStore` | `onFocus()` → `read()` | Đồng bộ lại từ `localStorage` mỗi lần focus để phản ánh thay đổi từ tab khác |
| `A11_recordQueryLocally` | `SearchHistoryStore` | `record(rawQuery: string): string[]` | `trim()` → loại trùng khớp chính xác (`!== trimmed`) → chèn đầu → `slice(0, 10)` → `localStorage.setItem` |
| `A12_selectHistoryItemAndSearch` | `SearchBox` → `SearchHistoryStore` + `Router` | `onSelectHistory(q)` → `record(q)` → `navigate('/search?q=...')` | Ghi lịch sử trước khi điều hướng để bảo toàn dù API trả `429` (`SC-M06-005` E6) |
| `A13_clearAllHistory` | `SearchBox` → `SearchHistoryStore` | `onClearHistory()` → `clear()` | `localStorage.removeItem(STORAGE_KEY)` + xóa `memoryFallback` + phát listener nội bộ |
| `A14_clearHistoryOnLogout` | `AuthSession` (`shared/auth.ts`) → `SearchHistoryStore` + `BroadcastChannel` | `logout()` → `searchHistoryStore.clear()` + `channel.postMessage('logout')` | Khép khoảng trống mã nền hiện hành của `source/frontend/src/shared/auth.ts` |

### 2.4 Ánh xạ dữ liệu cục bộ (`localStorage`) và xử lý điểm mở

- **Cấu trúc giá trị trong `localStorage`:**
  - Key: `"ishare.search.history.v1"` (đề xuất quy ước đặt tên khóa có phiên bản).
  - Value: JSON array gồm tối đa 10 chuỗi đã `trim()`, ví dụ `["tích phân từng phần", "cơ học lượng tử", "ngữ văn 12"]`.
  - Nếu dữ liệu cũ bị hỏng cú pháp JSON hoặc không phải mảng chuỗi hợp lệ → `read()` bắt ngoại lệ, xóa khóa hỏng và trả `[]`.
- **Xử lý `NOTE-M06-02` (chuẩn hóa khi so trùng):**
  - Cắt khoảng trắng đầu/cuối (`trim()`); giữ nguyên chữ hoa/thường và dấu tiếng Việt khi hiển thị.
  - So trùng khớp chính xác trên chuỗi đã `trim()` (không đổi dấu, không hợp nhất fuzzy). Nếu chuỗi đã tồn tại → đẩy lên vị trí đầu tiên (`index 0`).
