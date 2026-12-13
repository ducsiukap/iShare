---
ma_tai_lieu: FRONTEND
nhanh: docs/report
dot_hien_tai: 2
buoc_hien_tai: 3
dot_da_xong: []
cap_nhat: 2026-12-13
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
| SCR-M08-01 Báo cáo (người dùng) | administration | `ReportUserDialog` trên hồ sơ | 2 | Xong (chỉ đối tượng người dùng; tối đa 3 ảnh bằng chứng) |
| SCR-M08-02 Hàng chờ báo cáo | administration | `ModReportsPage` | 2 | Xong (chỉ vụ tài khoản) |
| SCR-M08-03 Chi tiết vụ báo cáo | administration | `ModReportCasePage` | 2 | Xong (biến thể tài khoản) |
| SCR-M08-04 Lý do cho biện pháp và kết luận | administration | `CaseDecisionDialog` | 2 | Xong (Cảnh cáo, Ban, Kết luận) |
| SCR-M08-07 Xử phạt người dùng | administration | `ModUserSanctionsPage` | 2 | Tạm: chỉ xem (hiện trạng, cảnh cáo, ban); chưa có Gỡ ban, Bỏ cảnh cáo AI, tìm theo username |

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

### Đợt 2 — administration: báo cáo người dùng vi phạm (hàng chờ, chi tiết vụ, cảnh cáo, ban, kết luận)

Bám `.agents/.claude/system_analysis/output/class-design-parallel-8/M08-report-handling/` (M08_common, M08_user-report); kế hoạch ở `PLAN-M08-xu-ly-nguoi-dung-vi-pham.md`.

**Làm**

Tệp: `features/administration/{types.ts, model.ts, api.ts}`, `components/{CaseTargetPreview, CaseReportsTable, CaseActionLog, CaseHistoryTable, CaseActionPanel, CaseDecisionDialog, ReportUserDialog, ReportUserButton}.tsx`, `pages/{ModReportsPage, ModReportCasePage}.tsx`, `vi.json` (+`administration.*`, `enums.*`).
Sửa ngoài feature: `user/pages/ProfilePage.tsx` (nút "Báo cáo").

API nối thật: `GET /mod/reports`, `GET /mod/reports/{id}`, `POST /mod/reports/{id}/{claim|warnings|bans|conclude}`, `POST /reports`.

Quyết định:
- Backend trả cùng HTTP 409 cho nhiều lỗi nên màn hình phân biệt bằng `data.error` (`CASE_ALREADY_CONCLUDED`, `CASE_HELD_BY_OTHER`, `BAN_REQUIRED`, `BAN_REQUEST_PENDING`); 409 không kèm mã là `CONFLICT` (mất quyền giữ, ban chồng). `apiFetch` dùng `handles` để toast chung bỏ qua 409/429.
- Lỗi do trạng thái vụ đã đổi (đã kết luận, người khác giữ, hết 30 phút, yêu cầu ban) đóng hộp thoại, hiện thông báo và tải lại vụ; lỗi còn lại giữ hộp thoại và lý do đã nhập.
- "Có xử lý" bị khóa trong hộp thoại kết luận khi vụ có yêu cầu ban mà chưa ban (`canConcludeActionTaken = false`); mặc định chọn "Bác bỏ".
- Hàng chờ tự làm mới mỗi 60 giây để vụ hết giữ hiện lại là chưa ai giữ.
- Ảnh bằng chứng: hộp thoại báo cáo gửi multipart (ARCH §6) với tối đa 3 ảnh JPEG/PNG/WebP, mỗi ảnh ≤ 5 MB, lỗi báo từng ảnh ngay tại vùng chọn tệp; bảng "Các báo cáo" có cột "Bằng chứng" (ảnh nhỏ, bấm mở xem lớn, có Ảnh trước/Ảnh sau). Chỉ Mod, Admin thấy (BR-M08-14).
- Cảnh cáo một người mỗi lần: nút "Cảnh cáo" ở khu Xử lý chỉ cảnh cáo người bị báo cáo; mọi việc với người báo cáo nằm ở menu "…" (cột "Thao tác") ở dòng báo cáo của họ: "Xem trang cá nhân" (khi hồ sơ còn xem được) và "Cảnh cáo người báo cáo" (chỉ khi đang giữ vụ và được phép cảnh cáo). Không có Ban cho người báo cáo: thiết kế chỉ cho cảnh cáo thông thường (BR-M08-18, giả định A2).
- Người dùng được nhắc trên màn hình kiểm duyệt (hàng chờ, người bị báo cáo, người báo cáo, người giữ vụ, nhật ký trong vụ, các vụ trước, hộp thoại cảnh cáo) hiện avatar kèm tên là liên kết tới hồ sơ xử phạt `/mod/users/<id>` ngay trong khu quản trị, không chuyển sang giao diện người dùng (`components/Person.tsx`). Không liên kết: chính mình, Admin, Mod (khi người xem là Mod) và tài khoản đã xóa, cùng giới hạn với vụ báo cáo (BR-M08-46). Trang hồ sơ xử phạt có link "Trang cá nhân" mở tab mới. Backend trả `PersonRef` (username, avatar, trạng thái, vai trò) và `GET /mod/users/{id}`.
- Thoát khi đang giữ vụ: vụ đang mở và do mình giữ thì mọi đường rời màn hình (liên kết, thanh menu, nút Quay lại, đóng tab, tải lại) đều hiện ô "Rời khỏi vụ đang xử lý?" (Ở lại / Rời đi); đóng hộp thoại có nội dung đã nhập thì hỏi "Bỏ nội dung đang nhập?". Cài ở `shared/LeaveGuard.tsx` (chặn điều hướng + `beforeunload`) và `components/DiscardConfirm.tsx`. Trình duyệt chỉ cho một bộ chặn điều hướng một lúc nên bộ chặn nằm ở cấp trang.
- Cảnh cáo lại: hộp thoại cảnh cáo hiện mức hiện tại của người nhận ("Mức LIGHT (2 lần) · Đã cảnh cáo 1 lần trong vụ này"); nếu người này đã bị cảnh cáo trong chính vụ thì bấm Xác nhận chuyển sang bước hỏi lại, liệt kê các lần trước (người làm, lúc, mức, lý do), mức sẽ lên và nút "Vẫn cảnh cáo" / "Quay lại". Ban và kết luận không cần bước này (ban chồng bị chặn, kết luận chỉ một lần).
- Khu kiểm duyệt: thanh menu trái cao đủ khung nhìn ở mọi trang và đứng yên khi cuộn (`app.css`, không sửa `components.css`).

**Lệch nguồn / chưa nối thật**
- Artboard không có chữ cho hộp thoại và nhãn trạng thái: toàn bộ chữ trong `administration.*` do mình viết từ FR/SC (ghi ở "Đề nghị bổ sung" #2).
- Chưa làm: liên kết "Xem xử phạt" sang SCR-M08-07 (trang còn tạm), ẩn/khóa nhóm, ẩn nội dung, xét bài gắn cờ, lọc theo loại ngoài "Người dùng".
- Thông báo cho người bị cảnh cáo/ban/kết luận được ghi vào bảng `notifications` và đẩy SSE `notification.created`; trang thông báo (M07) chưa có nên chưa xem được trên giao diện.

**Kiểm (bước 3)**

check_frontend ERROR=0 WARN=3 (cũ, `localStorage`) · lint ✓ · test ✓ (319, trong đó 83 mới) · tsc ✓ · build ✓ · backend 129 test đơn vị + 67 test tích hợp (PostgreSQL thật) ✓.
Chạy thật trên Chrome (Admin) với backend thật: hàng chờ xếp theo ưu tiên, mở vụ, Nhận xử lý, cảnh cáo (thiếu lý do báo lỗi dưới ô), cảnh cáo thứ 6 báo "ở mức cao nhất" và đánh dấu yêu cầu ban, "Có xử lý" bị khóa, Ban 30 ngày (trạng thái người vi phạm đổi "Đang bị ban"), kết luận "Có xử lý", vụ chuyển chỉ đọc; hộp thoại "Báo cáo tài khoản" từ hồ sơ (thiếu mô tả khi chọn "Khác", gửi thành công, toast cảm ơn).
Chưa xem: theme tối, bàn phím cả màn hình, bề rộng 1280px riêng.
Nghiệm thu: chờ người dùng.

## Đề nghị bổ sung

| # | Đề nghị | Ở đâu | Lý do |
|---|---|---|---|
| 1 | Ô tìm người trong hộp thư (đã làm theo yêu cầu người dùng) | SCR-M16-01 | Người dùng yêu cầu mở chat 1-1 từ danh sách trò chuyện |
| 2 | Chữ giao diện của hộp thoại xử lý vụ, nhãn trạng thái hàng chờ, hộp thoại báo cáo tài khoản (`administration.*`) | SCR-M08-01..04 | Artboard/SC không có câu chữ chi tiết; cần Design duyệt hoặc sửa |
