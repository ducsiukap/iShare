<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự cho M06-04 — Lịch sử tìm kiếm cục bộ. -->

## 5.6. M06 — Tìm kiếm nội dung học tập (Biến thể 4: Lịch sử tìm kiếm cục bộ)

Biến thể **M06-04** phụ trách quản lý tối đa 10 chuỗi tìm kiếm gần đây ngay trên trình duyệt tại `SCR-M06-01` (`SC-M06-004`, `SC-M06-005`, `SC-M06-006`, `AUT-M06-001`, `AUT-M06-002`). Theo `FR-M06-05.02`, `BR-M06-20` và `DB-M06` (đã chốt), lịch sử tìm kiếm hoạt động **100% phía Client bằng `localStorage`**, không phát sinh API hay bảng cơ sở dữ liệu phía Server, không hỗ trợ xóa từng dòng lẻ (chỉ có `"Xóa toàn bộ"`), và tự động xóa sạch trên mọi tab khi người dùng đăng xuất. Chi tiết đầy đủ nằm tại [detail.md](detail.md) và [M06_common/detail.md](../M06_common/detail.md).

### 5.6.2. Biểu đồ lớp

#### a) Phía Client (`SCR-M06-01--empty` & `SearchHistoryStore`)

Biểu đồ chuyên sâu dưới đây làm rõ cách `SearchBox` (`SearchField`, `Combobox`) tương tác với `SearchHistoryStore` (`localStorage` kèm bộ nhớ dự phòng khi trình duyệt chặn Web Storage) và điểm nối bắt buộc từ `AuthSession.logout()` cùng `BroadcastChannel('ishare-auth')` để dọn sạch lịch sử khi đăng xuất. Khung giao diện tổng thể dùng chung nằm tại [M06_common/detail.md §5](../M06_common/detail.md#5-sơ-đồ-lớp-client-chuẩn-dùng-chung-cho-scr-m06-01-và-scr-m06-02).

![Sơ đồ lớp Client chuyên sâu cho biến thể M06-04 Lịch sử tìm kiếm cục bộ](diagrams/m06-04-client-classes.svg)

| Lớp / Thành phần | Vai trò tóm tắt |
|---|---|
| `SearchBox`, `SearchField`, `Combobox` | Mở danh sách `"Tìm kiếm gần đây trên thiết bị này"` khi focus ô trống có ≥ 1 mục; chọn mục để gửi ngay sang `M06_query-search`; bấm `"Xóa toàn bộ"` đóng popover tức thì |
| `SearchHistoryStore` | Quản lý khóa `"ishare.search.history.v1"` trong `localStorage`: `trim()`, khử trùng chính xác đưa lên đầu, giới hạn tối đa 10 phần tử, chịu lỗi `SecurityError`/`QuotaExceededError` bằng `memoryFallback` |
| `AuthSession` & `BroadcastChannel('ishare-auth')` | Gọi `SearchHistoryStore.clear()` trong khối `finally` của `logout()` và phát sự kiện `'logout'` để mọi tab đang mở đồng bộ dọn sạch lịch sử trên máy dùng chung |

#### b) Phía Server

**Không có biểu đồ lớp phía Server** vì biến thể M06-04 không gửi, không lưu và không đọc bất kỳ dữ liệu lịch sử tìm kiếm nào ở backend (`FR-M06-05.02`, `BR-M06-20`, `DB-M06`).

### 5.6.3. Biểu đồ tuần tự

#### a) Tuần tự phía Client

Luồng Client bao phủ toàn bộ 4 kịch bản: focus ô trống đọc lịch sử, chọn một mục lịch sử đẩy lên đầu rồi điều hướng `/search?q=...`, bấm `"Xóa toàn bộ"` dọn sạch ngay lập tức, và xóa tự động đồng bộ đa tab khi đăng xuất.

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

#### b) Phía Server

**Không có biểu đồ tuần tự phía Server** vì lịch sử tìm kiếm hoàn toàn cục bộ trên trình duyệt; khi người dùng chọn một mục lịch sử để tìm lại, luồng HTTP tìm kiếm bài viết thuộc phạm vi biến thể [M06-02 Tìm kiếm theo từ khóa](../M06_query-search/report.md).
