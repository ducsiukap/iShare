---
ma_tai_lieu: FRONTEND
nhanh: docs/report
dot_hien_tai: 1
buoc_hien_tai: 3
dot_da_xong: []
cap_nhat: 2026-12-12
---
# Tiến độ frontend — iShare

[Vietnamese Doc] — Tệp trạng thái của skill `building-frontend`. Đợt 1 làm liền ba bước theo yêu cầu của người dùng
("làm + fix cho tới khi test xong, không dừng lại"); chưa nghiệm thu nên `dot_da_xong` còn trống.

## Bảng tiến độ

| Màn hình | Feature | Trang | Đợt | Trạng thái |
|---|---|---|---|---|
| SCR-M16-01 Hộp thư Chat | chat | `MessagesPage` | 1 | Xong |
| SCR-M16-02 Cuộc trò chuyện | chat | `ConversationPage` | 1 | Xong (1-1; nhóm chat chưa có dữ liệu để xem) |
| SCR-M16-03/04/06 (nhóm chat) | chat | — | – | Chưa làm (ngoài đợt) |
| SCR-M16-05 Xin gia nhập qua link | chat | `ChatInvitePage` | – | Tạm |

## Đợt

### Đợt 1 — chat: hộp thư, cuộc trò chuyện 1-1, gửi tin, đã xem, mở chat từ hồ sơ

**Phạm vi (bước 1)**

| Màn hình | Đường dẫn | Guard | Trạng thái đã làm | Nguồn |
|---|---|---|---|---|
| SCR-M16-01 Hộp thư | `/messages` | auth | default, loading, empty, error (Chat tắt/lỗi tải, "Thử lại") | FR-M16-03, SC-M16-002 |
| SCR-M16-02 Cuộc trò chuyện | `/messages/:id` | auth | default, empty (1-1 mới), loading, error, not-found, validation-empty, validation-long, validation (gửi quá 30 tin/60 giây), deleted-account, forbidden/removed (đọc tới lúc rời), senders (tài khoản đã xóa/vô hiệu hóa), error gửi lỗi ("Gửi lại") | FR-M16-04/05/07, SC-M16-003/004 |
| Nút "Nhắn tin" trên hồ sơ | `/u/:username` | – | thay nút tạm bị khóa | FR-M16-01, ARCH §7.5.6 `StartChatButton` |

| Endpoint | Dùng ở | Backend |
|---|---|---|
| `GET /conversations` → `getInbox` / `useInbox` | SCR-M16-01 | Có |
| `GET /conversations/{id}` → `getConversation` / `useConversation` | SCR-M16-02 | Có |
| `GET /conversations/{id}/messages` → `getMessages` / `useMessages` | SCR-M16-02 | Có |
| `POST /conversations/{id}/messages` → `sendMessage` | SCR-M16-02 | Có |
| `POST /conversations/{id}/read` → `markRead` | SCR-M16-02 | Có |
| `POST /conversations/direct` → `openDirect` | hồ sơ, tìm người | Có |
| `GET /search/suggest?q=` → `suggestUsers` | tìm người trong hộp thư | Có (phần người dùng) |

SSE: `chat.message` (hộp thư đưa cuộc lên đầu; cuộc đang mở thêm tin), `chat.read` (thêm người đã xem vào tin mới nhất).
Chưa nghe `notification.chat` (popup và số chưa đọc ở header thuộc M07).

**Làm (bước 2)**

Tệp: `features/chat/{types.ts, model.ts, api.ts}`, `components/{ConversationList, PeopleSearch, ChatThread, StartChatButton}.tsx`,
`pages/{MessagesPage, ConversationPage}.tsx`, `vi.json` (+`chat.*`), `app.css` (+`app-chat-*`).
Sửa ngoài feature: `shared/api.ts` (tùy chọn `handles`), `shared/ui/CommentComposer.tsx` (`ChatComposer`), `user/pages/ProfilePage.tsx`, `app/pages/KitPage.tsx`.

Quyết định:
- `apiFetch` thêm `handles(error)`: màn hình tự hiện lỗi 429 và 403 `featureDisabled`, toast chung của `AppGate` bỏ qua (ARCH §6.5 `handledCodes`). 401 và cổng ban không đổi.
- `ChatComposer` nhận `onSend` trả Promise: giữ chữ đã nhập tới khi gửi xong (QF-08), thêm `error`, `counter`, `onChange`; bấm gửi khi trống để trang báo "Tin nhắn không được để trống.".
- Ô tìm người dùng chữ mới theo yêu cầu người dùng (không có trong SC): "Tìm người để nhắn tin", "Không tìm thấy người nào.".

**Lệch nguồn / chưa nối thật**
- Nút "Tạo nhóm chat" và công tắc "Tắt thông báo cho toàn bộ Chat" của artboard SCR-M16-01 không làm (nhóm chat, mute nằm ngoài đợt).
- Thu hồi tin, menu "…" của tin, công tắc tắt thông báo từng cuộc: chưa làm.
- Chữ ngoài artboard/SC: `chat.startError`, `chat.inbox.more`, `chat.thread.older`, `chat.search.*` (nút tải thêm, tìm người, lỗi mở chat).
- Tên nhóm gửi trong dòng hộp thư ("Dũng: …") chưa có: backend chưa trả tên người gửi tin cuối của nhóm.

**Kiểm (bước 3)**

check_frontend ERROR=0 WARN=3 (cũ: `localStorage` ở `searchHistory.ts`, `authCoordinator.ts`; không thuộc chat) · lint ✓ · test ✓ (236, trong đó 61 mới) · build ✓ · backend: có chạy (bản `local,integration-test`).
Chạy thật trên Chrome với backend thật: hộp thư cập nhật tức thì qua SSE, mở cuộc, gửi tin (Enter), "Đã gửi" → "Đã xem" khi người kia đọc, tin trống, tin 1.024 từ (đếm "1.024/1.000 từ"), gửi quá 30 tin (khóa ô, giữ chữ), phân trang 20 tin kèm giữ vị trí cuộn, tìm "binh" ra "Bình", mở 1-1 mới từ kết quả, nút "Nhắn tin" từ hồ sơ, theme tối.
Checklist chưa đạt: đi bằng bàn phím chưa kiểm bằng tay (có test cho Enter/Shift+Enter); bề rộng 1280px chưa xem riêng.
Còn nợ: nhãn "Tin mới" (JumpToLatest) chưa xem trên trình duyệt (có logic, chưa có ca thử cuộn lên khi có tin đến).
Nghiệm thu: chờ người dùng.

## Đề nghị bổ sung

| # | Đề nghị | Ở đâu | Lý do |
|---|---|---|---|
| 1 | Ô tìm người trong hộp thư (đã làm theo yêu cầu người dùng) | SCR-M16-01 | Người dùng yêu cầu mở chat 1-1 từ danh sách trò chuyện |
