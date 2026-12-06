<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho biến thể M16_send-message (Gửi tin nhắn). -->

# M16 — Gửi tin nhắn (`M16_send-message`) — Kết quả phân tích và thiết kế tĩnh

## Thông tin biến thể và nguồn

- **Biến thể đã xác nhận:** `M16_send-message` — Gửi tin nhắn văn bản (kèm emoji) trong cuộc trò chuyện 1-1 hoặc nhóm chat (hai loại cuộc là nhánh nội bộ theo `Conversation.type`, không tách biến thể).
- **Lý do thay đổi thiết kế:** Đây là lệnh ghi tạo mới `Message`, đồng thời cập nhật `ConversationMember.lastReadMessage` của người gửi trong cùng giao dịch, thực hiện đếm giới hạn tần suất từ DB (30 tin / 60 giây trên `messages.sent_at` theo cặp `(senderId, conversationId)`), áp quy tắc nhánh riêng cho 1-1 với tài khoản `DELETED` (`FR-M16-05.13`) so với `BANNED`/`DEACTIVATED` (`FR-M16-05.14`) và nhóm chat (`SC-M16-004 E8`), và cần lớp điều phối xuyên module `workflow` (`ChatWorkflowService`) để đẩy SSE `chat.message`, `chat.read` và thông báo ứng dụng `notification.chat` (M07) sau commit.
- **Hành trình đầy đủ:** Mở hộp thư Chat (`SCR-M16-01`, giai đoạn chung S1) → chọn/mở cuộc trò chuyện (`SCR-M16-02`, giai đoạn chung S2) → nhập văn bản (kèm emoji) vào ô soạn tin → bấm gửi (hoặc nhấn `Enter`) → máy chủ kiểm cổng bảo mật, cờ `CHAT_ENABLED`, tư cách thành viên hiện tại, nội dung (không rỗng, ≤ 1.000 từ, không ảnh/tệp), nhánh 1-1 không gửi tới tài khoản `DELETED`, giới hạn tần suất 30 tin/60 giây → lưu `Message`, đưa mốc đọc người gửi tới tin mới, commit → đẩy SSE `chat.message`, `chat.read` tới các thành viên `ACTIVE` và đẩy SSE `notification.chat` tới thành viên `ACTIVE` khác (M07) → cập nhật dòng tin và hộp thư trên giao diện.
- **Định danh nghiệp vụ bao phủ:** `FR-M16-05` (`05.01`–`05.14`), `FR-M16-01.02`, `FR-M16-03.03`, `FR-M16-04.05`, `FR-M16-04.09`, `FR-M16-07.11`, `FR-M16-15.01`–`.08`; `BR-M16-08`, `BR-M16-09`, `BR-M16-10`, `BR-M16-13`, `BR-M16-15`, `BR-M16-16`, `BR-M16-18`, `BR-M16-20`, `BR-M16-21`, `BR-M16-22`, `BR-M16-23`, `BR-M16-25`, `BR-M16-27`; `UC-M16-004`, `UC-M16-006` (phía người gửi), `UC-M16-007`, `UC-M16-018`; `SC-M16-004` (`M1`–`M2`, `E1`–`E16`).
- **Tài liệu liên kết:**
  - Đặc tả dùng chung: [M16_common/detail.md](../M16_common/detail.md)
  - Đặc tả chi tiết thực thi: [detail.md](detail.md)
  - Báo cáo thiết kế (mục 5.16): [report.md](report.md)
- **Baseline và trạng thái nguồn:** Khớp mục 1.2 của [M16_common/detail.md](../M16_common/detail.md) — `FR-M16` v1.0 (**Đã chốt**), `US-M16` revision 2.3 (**Chờ duyệt**), `SC-M16` v1.5 (**Đang soạn**), `ARCH-001` v0.5 (**Đã chốt** phần khung chính), `CD-M16` v1.0 / `DB-M16` v1.0 (**Đã chốt**, chờ cập nhật chỉ mục từ `downstream-changes.md`), `screen-inventory.md` 1.1 / `routes.md` 1.1 / `DESIGN.md` 1.3 (**Đã chốt**).

---

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước kịch bản (`SC-M16-004` & giai đoạn chung) | Màn hình / hộp thoại | Lớp biên logic | Tái sử dụng & ghi chú |
|---|---|---|---|
| Giai đoạn chung S1 (`SC-M16-002 M1–M4`) | `SCR-M16-01` — Hộp thư Chat (`/messages`) | `InboxScreen` | Dùng chung từ [M16_common/detail.md §2.2](../M16_common/detail.md#22-giai-đoạn-chung-s1--mở-và-tải-thêm-hộp-thư-chat-scr-m16-01). |
| Giai đoạn chung S2 (`SC-M16-003 M1–M2`) | `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`) | `ConversationScreen` | Dùng chung từ [M16_common/detail.md §2.3](../M16_common/detail.md#23-giai-đoạn-chung-s2--mở-cuộc-trò-chuyện-và-tải-lịch-sử-tin-nhắn-scr-m16-02). |
| `SC-M16-004 M1` (nhập văn bản/emoji và gửi), `E1` (rỗng/khoảng trắng), `E2` (1.001 từ), `E3` (cố đính ảnh/tệp), `E4` (vượt 30 tin/60s), `E5` (1-1 với tài khoản `DELETED`), `E6` (1-1 với `BANNED`/`DEACTIVATED`), `E7` (biên 1.000 từ & đúng 60s), `E8` (nhóm có thành viên không ACTIVE), `E10` (cờ Chat tắt), `E12` (ADMIN cờ tắt), `E14` (thành viên cũ) | `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`) | `ConversationScreen` (tái sử dụng) | Toàn bộ thao tác nhập, báo lỗi nội dung/tần suất, khóa ô nhập (`deleted-account`, `forbidden`, `removed`), và cập nhật dòng tin/hộp thư diễn ra ngay trên `ConversationScreen` và cột `InboxScreen` đi kèm. |
| `SC-M16-004 E9` (`BANNED`), `E11` (`Guest`), `E13`/`E15`/`E16` (người ngoài cuộc kể cả `MODERATOR`/`ADMIN`) | `SCR-SHARED-05` (`/banned`), `/login`, `SCR-SHARED-04` (`not-found`) | Cổng lỗi toàn cục / `ErrorScreen` | Không tạo lớp biên mới cho M16; dùng màn hình chung của hệ thống. |

### 1.2 Kiểm kê thành phần vào, ra và gửi (`in`, `out`, `sub`)

Các control dùng chung cho tải hộp thư (`C01`) và đọc lịch sử (`C02`, `C03`) đã được liệt kê tại [M16_common/detail.md §2.2–2.3](../M16_common/detail.md). Bảng dưới liệt kê toàn bộ control tham gia vào hành trình **Gửi tin nhắn** trên `ConversationScreen` và cập nhật trên `InboxScreen`.

| Mã SC, bước/nhánh và nguồn US/FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác được kích hoạt |
|---|---|---|---|---|
| `SC-M16-004 M1, E1, E2, E7`; `FR-M16-05.01/.11/.12` | `ConversationScreen` | Ô nhập nội dung tin nhắn (`messageDraft`) | `in`, `out` | Nhập văn bản thuần kèm emoji; giữ nguyên giá trị khi gửi lỗi; xóa rỗng khi gửi thành công (`201`). |
| `SC-M16-004 E2, E7`; `FR-M16-05.12`, `BR-M16-08` | `ConversationScreen` | Bộ đếm số từ (`wordCount`) | `out` | Đếm số từ ngăn cách bằng khoảng trắng (`N/1.000 từ`), nổi màu lỗi khi > 1.000 từ (`SCR-M16-02--validation-long`). |
| `SC-M16-004 M1, E3`; `FR-M16-05.01/.04` | `ConversationScreen` | Nút gửi tin nhắn (`sendButton`) và phím `Enter` | `sub` | Kích hoạt `S01_sendMessage(conversationId, content)`; không cung cấp nút đính kèm ảnh/tệp và từ chối thao tác dán/thả tệp (kết hợp chặn ở backend). |
| `SC-M16-004 E1, E2, E3, E4`; `FR-M16-05.04/.05/.11/.12` | `ConversationScreen` | Dòng báo lỗi tại chỗ dưới ô soạn (`validationNotice`) | `out` | Hiện lỗi rỗng (`"Tin nhắn không được để trống."`), quá 1.000 từ (`"Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại."`), vượt tần suất (`"Bạn gửi quá nhanh. Đợi một chút rồi gửi tiếp nhé (tối đa 30 tin trong 60 giây)."`), hoặc từ chối tệp đính kèm. |
| `SC-M16-004 E5, E14`; `FR-M16-05.13`, `FR-M16-04.10` | `ConversationScreen` | Dòng giải thích thay thế ô soạn (`blockedNotice`) | `out` | Thay thế hoàn toàn ô nhập khi 1-1 với tài khoản `DELETED` (`"Tài khoản này đã bị xóa nên bạn không gửi tin được."`) hoặc thành viên cũ (`LEFT`/`REMOVED`). |
| `SC-M16-004 E10`; `FR-M16-15.01`, `FR-M16-15.05` | `ConversationScreen` | Thông báo lỗi gửi dạng Toast kèm nút `"Gửi lại"` (`sendErrorToast`) | `out`, `sub` | Hiện `"Hệ thống đang bận, vui lòng thử lại sau"` khi cờ Chat tắt hoặc lỗi mạng; bấm `"Gửi lại"` phát lại `S01_sendMessage` thủ công (không tự gửi bù). |
| `SC-M16-004 M2, E6, E7, E8, E12`; `FR-M16-05.01/.02`, `FR-M16-07.07/.11` | `ConversationScreen` | Danh sách bong bóng tin nhắn (`messages`) và trạng thái đọc tin mới nhất (`latestReceipt`) | `out` | Chèn tin nhắn mới (#46) kèm thời điểm giờ VN (UTC+7); tin mới nhất hiển thị `"Đã gửi"` khi chưa có thành viên khác đọc tới. |
| `SC-M16-004 M2`; `FR-M16-03.04/.05/.07` | `InboxScreen` | Dòng cuộc trò chuyện tương ứng (`conversations`) | `out` | Đưa cuộc lên đầu hộp thư với snippet `"Bạn: …"` và thời điểm tin vừa gửi (đồng thời xuất hiện cuộc 1-1 lần đầu khi có tin đầu tiên theo `FR-M16-03.07`). |

### 1.3 Thao tác suy ra và chủ sở hữu logic

Các thao tác dùng chung `C00` (kiểm cổng Chat), `C01` (tải hộp thư), `C02` (mở chi tiết cuộc), `C03` (tải lịch sử 20 tin) được đặc tả ở [M16_common/detail.md](../M16_common/detail.md). Dưới đây là các thao tác thuộc hành trình gửi tin nhắn:

| Mã và tên thao tác logic | Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `A01` (`S01`) `sendMessage` | Actor nhấn nút gửi / `Enter` trên `ConversationScreen` (`SC-M16-004 M1`) | `senderId` (phiên xác thực), `conversationId` (URL), `content` (`messageDraft` trên `ConversationScreen`) | Điều phối trọn vẹn lệnh gửi: kiểm cổng → lưu `Message` → cập nhật mốc đọc người gửi → sau commit đẩy tin thời gian thực và thông báo M07; trả `MessageView`. | `MessagingControl` (use case điều phối) vì thao tác cắt ngang nhiều thực thể (`Conversation`, `ConversationMember`, `Message`, `User`, `NotificationSetting`, `MutedConversation`). |
| `A02` `validateMessageContent` | Gọi trong `A01` trước khi kiểm tần suất/ghi DB (`SC-M16-004 M2, E1, E2, E3, E7`) | `content` (chuỗi văn bản), kiểm không kèm tệp/ảnh | Hợp lệ (không rỗng/chỉ trắng, số từ 1..1.000) hoặc từ chối (`VALIDATION_FAILED`). | `Message` vì bất biến nội dung văn bản/emoji và giới hạn 1.000 từ thuộc trực tiếp về thực thể `Message` (`BR-M16-08`). |
| `A03` `verifySendEligibility` | Gọi trong `A01` (`SC-M16-004 M2, E5, E6, E8, E13–E16`) | `conversationId`, `senderId` | Xác nhận `ConversationMember` tồn tại và `status == ACTIVE`; nếu `Conversation.type == DIRECT`, kiểm tra `User.status` đối phương khác `DELETED` (cho phép `ACTIVE`/`BANNED`/`DEACTIVATED`); nếu `GROUP`, bỏ qua trạng thái thành viên khác. | `Conversation` kết hợp `ConversationMember` vì phạm vi tư cách và luật cuộc 1-1/nhóm do `Conversation` làm lớp chứa (`R-M16-02`). |
| `A04` `enforceRateLimit` | Gọi trong `A01` sau kiểm tư cách (`SC-M16-004 M2, E4, E7`) | `conversationId`, `senderId`, `now` (`Clock`) | Đếm số `Message` của `(conversationId, senderId)` có `sentAt > now - 60s`; nếu `≥ 30` từ chối kèm `retryAfterSeconds`. | `Message` (tập bản ghi theo `(conversationId, senderId, sentAt)`) vì mốc `sentAt` là thuộc tính của `Message` (`BR-M16-09`). |
| `A05` `createMessageAndAdvanceSenderRead` | Gọi trong `A01` khi mọi điều kiện đạt (`SC-M16-004 M2`) | `conversation`, `senderId`, `content`, `now` | Tạo `Message(content, sentAt=now, isRecalled=false)`, lưu bền vững; cập nhật `ConversationMember.lastReadMessage` của người gửi tới tin mới (không lùi, `FR-M16-07.11`). | `Message` (tạo mới) và `ConversationMember` (`advanceLastRead` bảo vệ bất biến mốc không lùi `BR-M16-13`). |
| `A06` `deliverRealtimeAndChatNotification` | Gọi trong `A01` **sau khi giao dịch commit** (`SC-M16-004 M2`, `AUT-M16-002`, `FR-M16-05.02/.03`) | `conversationId`, `savedMessage`, danh sách thành viên `ACTIVE`, cài đặt mute của người nhận | Đẩy `chat.message` + `chat.read` tới thành viên `ACTIVE`; đọc `NotificationSetting` + `MutedConversation` và số cuộc chưa đọc để đẩy `notification.chat` tới các thành viên `ACTIVE` khác (không email, không dòng `notifications`, không đẩy cho `DELETED`). | `MessagingControl` (điều phối tầng `workflow` kết hợp `chat` và `notification`). |

### 1.4 Biểu đồ lớp phân tích

Biến thể `M16_send-message` dùng chung cấu trúc lớp biên và thực thể trong **biểu đồ lớp phân tích chuẩn** đặt tại [M16_common/detail.md §3](../M16_common/detail.md#3-biểu-đồ-lớp-phân-tích-chuẩn-dùng-chung) (`../M16_common/diagrams/logical-analysis-classes.svg`).

[![Biểu đồ lớp phân tích chuẩn (dùng chung M16)](../M16_common/diagrams/logical-analysis-classes.svg)](../M16_common/diagrams/logical-analysis-classes.svg)

Trong biểu đồ dùng chung này, biến thể `M16_send-message` sở hữu luồng thao tác `S01_sendMessage` (`A01`–`A06`), tác động trực tiếp vào:
- `Conversation` (`1` – `1..*` `ConversationMember` `R-M16-02`; `1` – `0..*` `Message` `R-M16-03`): đọc `type` (phân nhánh `DIRECT`/`GROUP`).
- `ConversationMember` (`1` `User` – `0..*` `R-M16-01`; `0..1` `Message` – `0..*` `R-M16-05`): kiểm `status == ACTIVE` và cập nhật `lastReadMessage`.
- `Message` (`1` `User` – `0..*` `R-M16-04`): tạo bản ghi mới (`content`, `sentAt`, `isRecalled = false`) và đếm cửa sổ 60 giây.
- `User` (`1` – `1` `Profile` `R-M02-01`): đọc trạng thái đối phương trong 1-1 và dựng thông tin người gửi.
- `NotificationSetting` (`R-M07-19`) và `MutedConversation` (`R-M07-22`, `R-M07-23`): kiểm trạng thái tắt thông báo để gán cờ `muted` cho sự kiện `notification.chat` sau commit.

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Cấu trúc màn hình và đối chiếu bàn giao UI

- **Màn hình chính:** `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`, `ConversationPage`), nằm trong `PageLayout` biến thể `--chat` cạnh cột trái `ConversationList` (`SCR-M16-01`, rộng `inbox-w = 340px`).
- **Quyết định DESIGN áp dụng:** `DD-UI-02` (desktop 1440/1280), `DD-UI-20` (biểu tượng Tin nhắn có số cuộc chưa đọc trên `AppHeader`), `DD-UI-23` (popup tin mới góc dưới phải `SCR-M07-03`), `DD-UI-37` (ô soạn chat cao 1 dòng tự giãn tới 5 dòng rồi cuộn trong ô, không tay kéo), `DD-UI-40` (`PageLayout --chat`, token `inbox-w`), `DD-UI-45` (CSS class `is-*`, không Tailwind).

| Trạng thái `SCR-M16-02` (nguồn) | Sự kiện đi vào | Thành phần / chữ thay đổi | Lối ra khi thành công / thử lại / hủy |
|---|---|---|---|
| `default` (đã bàn giao — `SCR-M16-02--default`) | Mở cuộc có tin với tư cách `ACTIVE` | Đầu cuộc (tên nhóm + số thành viên hoặc tên + `@username`), danh sách `MessageBubble`, ô `ChatComposer` placeholder `"Nhập tin nhắn"`, nút icon gửi `aria-label="Gửi tin nhắn"`. | Gửi thành công → xóa nháp, thêm bong bóng mới với `"Đã gửi"`, đẩy cuộc lên đầu hộp thư. |
| `empty` (đã bàn giao — `SCR-M16-02--empty`) | Mở cuộc 1-1 hoặc nhóm chưa có tin | `EmptyState` `"Bắt đầu trò chuyện với <tên>"` / `"Tin nhắn chỉ là văn bản, tối đa 1.000 từ."`; ô `ChatComposer` vẫn mở. | Gửi tin đầu tiên → chuyển sang `default` và xuất hiện dòng mới trên hộp thư (`FR-M16-03.07`). |
| `banned` (đã bàn giao — `SCR-M16-02--banned`) | Mở 1-1 đã có với tài khoản đang `BANNED` | Đối phương hiển thị tên thật và `@username` bình thường (`FR-M16-04.12`), ô `ChatComposer` **vẫn cho gửi** (`FR-M16-05.14`). | Gửi thành công như `default`. |
| `senders` (đã bàn giao — `SCR-M16-02--senders`) | Cuộc có tin từ tài khoản `DELETED` hoặc `DEACTIVATED` | Tin của `DELETED` hiện `"[Người dùng đã xóa]"`; tin của `DEACTIVATED` hiện `"Tài khoản tạm thời vô hiệu hoá"` + avatar mặc định; ô gửi vẫn mở (nhóm chat hoặc 1-1 với `DEACTIVATED`). | Gửi thành công như `default`. |
| `deleted-account` (đã bàn giao — `SCR-M16-02--deleted-account`) | Mở 1-1 với tài khoản đã `DELETED` (`SC-M16-004 E5`) | Đầu cuộc hiện `"[Người dùng đã xóa]"` · `"Trò chuyện 1-1"`; ô soạn bị thay bằng dòng khóa `"Tài khoản này đã bị xóa nên bạn không gửi tin được."` | Chỉ đọc lịch sử cũ; nếu cố gửi API trực tiếp → `403 FORBIDDEN`. |
| `forbidden` / `removed` (đã bàn giao — `SCR-M16-02--forbidden`, `--removed`) | Thành viên cũ mở nhóm đã tự rời hoặc bị xóa (`SC-M16-004 E14`) | Phụ đề ghi mốc `leftAt`; ô soạn bị thay bằng `"Bạn đã rời nhóm chat này nên chỉ đọc được tin tới lúc rời."` hoặc `"Admin nhóm chat đã xóa bạn khỏi nhóm nên bạn chỉ đọc được tin tới lúc đó."` | Chỉ đọc tin trước `leftAt`; gọi API trực tiếp → `403 FORBIDDEN`. |
| `validation-empty` (đã bàn giao — `SCR-M16-02--validation-empty`) | Bấm gửi / `Enter` khi chuỗi rỗng hoặc toàn khoảng trắng (`SC-M16-004 E1`) | Hiện lỗi tại chỗ dưới ô soạn: `"Tin nhắn không được để trống."`; không gọi HTTP (và backend cũng kiểm lại trả `400 VALIDATION_FAILED`). | Người dùng gõ nội dung hợp lệ → xóa lỗi. |
| `validation-long` (đã bàn giao — `SCR-M16-02--validation-long`) | Nội dung vượt 1.000 từ (`SC-M16-004 E2`) | Hiện lỗi tại chỗ `"Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại."` kèm bộ đếm màu `danger` (`1.024/1.000 từ`); giữ nguyên nháp, tắt nút gửi. | Rút gọn về ≤ 1.000 từ → bật lại nút gửi, xóa lỗi. |
| `validation` (đã bàn giao — `SCR-M16-02--validation`) | Backend trả `429 RATE_LIMITED` (`SC-M16-004 E4`) | Hiện lỗi tại chỗ dưới ô soạn: `"Bạn gửi quá nhanh. Đợi một chút rồi gửi tiếp nhé (tối đa 30 tin trong 60 giây)."` Giữ nguyên nháp trong ô nhập; tạm khóa nút gửi theo `retryAfterSeconds`. | Hết `retryAfterSeconds` → mở lại nút gửi; người dùng bấm gửi lại thủ công. |
| `error` (đã bàn giao — `SCR-M16-02--error`) | Backend trả `403 FEATURE_DISABLED` (`SC-M16-004 E10`) hoặc `NETWORK_ERROR` / `5xx` | Hiện `Toast` (`role="alert"`) `"Hệ thống đang bận, vui lòng thử lại sau"` kèm nút `"Gửi lại"` và nút đóng; giữ nguyên nháp trong ô nhập. | Bấm `"Gửi lại"` phát request mới thủ công; bấm đóng ẩn Toast. |
| `sending` (**đề xuất suy ra**) | Đang chờ phản hồi `POST /conversations/{id}/messages` | Nút gửi bật trạng thái bận (`disabled`/`aria-busy`), tránh bấm đúp tạo tin trùng; giữ nháp cho tới khi nhận `201`. | `201` → xóa nháp; lỗi → giữ nháp và hiện trạng thái lỗi tương ứng. |
| `file-rejected` (**đề xuất suy ra** cho `SC-M16-004 E3`) | Người dùng kéo thả hoặc dán tệp/ảnh vào ô soạn | Không chèn tệp vào ô nhập, hiện thông báo tại chỗ `"Tin nhắn chỉ hỗ trợ văn bản, không gửi được ảnh hoặc tệp đính kèm."` (nếu gọi API multipart/kèm tệp trực tiếp, backend trả `415`/`400 VALIDATION_FAILED`). | Người dùng tiếp tục nhập văn bản bình thường. |

> **Sai lệch mã nguồn FE hiện hành so với artboard (cần cập nhật khi coding):**
> 1. `source/frontend/src/shared/ui/CommentComposer.tsx` (`ChatComposer`) hiện dùng state nội bộ `useState('')` và xóa `text` ngay trong `send()` trước khi request kết thúc, chưa nhận `value`/`onChange`, chưa có bộ đếm từ `1.000` và dòng lỗi tại chỗ như `SCR-M16-02--validation*`. Thiết kế bọc `ChatComposer` trong `features/chat/components/MessageComposer.tsx` (hoặc nâng cấp `ChatComposer` thành controlled props) để giữ nguyên nháp khi lỗi và chỉ xóa nháp trong `onSuccess`.
> 2. `source/frontend/src/shared/api.ts` hiện gọi `emitGlobal(error)` trước khi `throw` đối với `FEATURE_DISABLED` và `RATE_LIMITED`, lệch với `ARCH-001 §6.5 (Q5)` ("màn hình xử lý trước qua `meta.handledCodes`"). Khi triển khai cần chuyển phát sự kiện toàn cục vào `QueryCache`/`MutationCache` sau khi kiểm `meta.handledCodes` để `SCR-M16-02` tự hiện lỗi tại chỗ cho `RATE_LIMITED` và Toast có nút `"Gửi lại"` cho `FEATURE_DISABLED`.

### 2.2 Lớp Client cụ thể và thuộc tính

#### Bảng 1 — Thành phần và thuộc tính hiển thị

| Lớp biên & trang / component cha | Thành phần hoặc thuộc tính hiển thị, kiểu | Ràng buộc dữ liệu & điều kiện hiển thị | Sự kiện, callback & đích gọi |
|---|---|---|---|
| `ConversationScreen` → `ConversationPage` | `MessageListView` (`messages: MessageView[]`, `hasUnreadBelow: boolean`) | Render danh sách `DateSeparator` + `MessageBubble`; chỉ tin mới nhất nhận `receipt` (`'sent'` hoặc `ChatPerson[]`); `JumpToLatest` hiện khi `!isAtBottom && hasUnreadBelow`. | `onLoadOlder` → `fetchNextPage()`; `onJumpToLatest` → cuộn cuối danh sách. |
| `ConversationScreen` → `ConversationPage` | `MessageComposer` → `ChatComposer` (`value: string`, `maxWords: 1000`, `wordCount: number`, `disabled: boolean`, `busy: boolean`) | Hiện khi `blockedReason == null`; ô nhập tự giãn 1–5 dòng (`DD-UI-37`); bộ đếm hiện khi vượt hoặc chạm ngưỡng hiển thị (`SCR-M16-02--validation-long`); nút `IconButton(send)` tắt khi `busy \|\| wordCount > 1000 \|\| retryAfterSeconds > 0`. | `onChange(v)` cập nhật `draftText`, tính lại `wordCount`, xóa `inlineError`; `onSubmit(v)` (click hoặc `Enter` không `Shift`/IME) → `ConversationPage.handleSendMessage(v)`; `onDrop`/`onPaste` có file → từ chối tệp (`FR-M16-05.04`). |
| `ConversationScreen` → `ConversationPage` | `MessageComposer.blockedReason: string \| null` | Hiện dòng khóa thay ô nhập khi `conversation.type === 'DIRECT' && partnerStatus === 'DELETED'`, hoặc `memberStatus === 'LEFT' \| 'REMOVED'`. | Không có sự kiện gửi. |
| `ConversationScreen` → `ConversationPage` | `MessageComposer.inlineError: string \| null` | Hiện dưới ô nhập cho `validation-empty`, `validation-long`, `RATE_LIMITED` (429), hoặc `file-rejected`. | Tự xóa khi người dùng sửa văn bản hoặc hết thời gian đếm ngược `retryAfterSeconds`. |
| `ConversationScreen` → `ConversationPage` | `Toast` (`toastError: { message: string; retryable: boolean } \| null`) | Hiện khi `403 FEATURE_DISABLED` (`"Hệ thống đang bận, vui lòng thử lại sau"` + nút `"Gửi lại"`) hoặc `NETWORK_ERROR`/`5xx`. | Nút `"Gửi lại"` → gọi lại `handleSendMessage(draftText)`; nút đóng → đặt `toastError = null`. |
| `InboxScreen` → `ConversationList` | `ConversationItem` (`lastMessage`, `time`, `unread`, `current`) | Cập nhật lạc quan hoặc qua SSE `chat.message` / invalidate `["chat","inbox"]` khi gửi thành công. | Click chọn cuộc → `navigate("/messages/" + id)`. |

#### Bảng 2 — Thuộc tính và trạng thái ẩn

| Chủ sở hữu | Thuộc tính ẩn, kiểu & tùy chọn | Giá trị khởi tạo & nguồn | Cập nhật hoặc reset | Nơi tiêu thụ, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `ConversationPage` | `conversationId: number` (bắt buộc) | Parse từ React Router param `:id` | Đổi khi người dùng chọn cuộc khác | Truyền vào `useConversation(id)`, `useMessages(id)`, `useSendMessageMutation(id)` → path `POST /conversations/{id}/messages`. |
| `ConversationPage` | `draftText: string` (bắt buộc) | `""` | Cập nhật theo `onChange`; **chỉ reset về `""` trong `onSuccess`**; reset khi đổi `conversationId` | Ánh xạ thành body `{ content: draftText }` (không xóa khoảng trắng bên trong, chỉ kiểm không toàn khoảng trắng; giữ nguyên emoji). |
| `ConversationPage` | `wordCount: number` (bắt buộc) | `0` (tính bằng `countWords(draftText)` — tách theo `\s+` sau `trim`) | Tính lại mỗi lần `draftText` đổi | So với hằng `1000` (`BR-M16-08`) để bật/tắt nút gửi và hiện lỗi `validation-long`. |
| `ConversationPage` | `inlineError: string \| null` (tùy chọn) | `null` | Đặt khi lỗi nhập/tệp/400/429; xóa khi sửa `draftText` hoặc đổi `conversationId` | Truyền xuống `MessageComposer.inlineError`. |
| `ConversationPage` | `retryAfterSeconds: number \| null` (tùy chọn) | `null` | Đặt từ `ApiError.extra.retryAfterSeconds` khi nhận `429 RATE_LIMITED`; đếm ngược mỗi giây tới `null`; reset khi đổi `conversationId` | Khóa nút gửi tạm thời trong thời gian chờ. |
| `ConversationPage` | `isAtBottom: boolean`, `hasUnreadBelow: boolean` | `true`, `false` | Cập nhật theo sự kiện cuộn `MessageList` và khi nhận SSE `chat.message` | Quyết định tự cuộn xuống khi gửi tin của chính mình hay giữ vị trí & hiện `JumpToLatest` khi tin người khác tới lúc đang đọc tin cũ. |
| `useSendMessageMutation` (React Query) | `isPending: boolean`, `meta.handledCodes: string[]` | `false`, `['VALIDATION_FAILED', 'RATE_LIMITED', 'FEATURE_DISABLED', 'FORBIDDEN', 'NOT_FOUND', 'NETWORK_ERROR']` | `isPending` do React Query quản lý suốt vòng đời mutation | Truyền `busy={isPending}` xuống `MessageComposer`; ngăn `AppGate` nuốt các mã lỗi mà màn hình đã tự xử lý (`ARCH-001 §6.5`). |
| `authStore` (`shared/auth.ts`) | `accessToken: string \| null`, `session.user: SessionUser \| null` | Bộ nhớ tab qua `bootstrapSession()` | Xoay vòng qua `refreshOnce()` khi `401 TOKEN_EXPIRED`; xóa khi đăng xuất/thu hồi | `apiFetch` gắn `Authorization: Bearer <token>`; `ConversationPage` dùng `session.user.id` xác định `mine` và lọc `receipt`. |

### 2.3 Lớp Server, phương thức và truy cập dữ liệu

#### Danh mục lớp theo module, package và layer

| Module, package và layer | Lớp / hợp đồng & lớp triển khai | Trách nhiệm |
|---|---|---|
| `common` · `vn.ishare.common.controller` (tầng 1) | `RequestGateFilter`, `ApiExceptionHandler` | Chặn bảo trì, xác thực JWT + `sid`, nạp vai trò DB hiện tại qua `AccountGate`, chặn `BANNED`/`ONBOARDING_REQUIRED`/`POLICY_CONSENT_REQUIRED`; ánh xạ `BusinessException` / `MethodArgumentNotValidException` / `HttpMediaTypeNotSupportedException` sang RFC 9457 `application/problem+json`. |
| `common` · `vn.ishare.common.service` (tầng 1) | `FeatureSwitchService` → `FeatureSwitchServiceImpl`; `SseService` → `SseServiceImpl`; `AccountGate` (triển khai ở `user`: `AccountGateImpl`) | Kiểm công tắc `CHAT_ENABLED` (miễn `ADMIN`); giữ kết nối `SseEmitter` đa thiết bị theo `userId` và gửi SSE best-effort. |
| `workflow` · `vn.ishare.workflow.controller` (điều phối) | `ChatWorkflowController` | Đăng ký `POST /api/v1/conversations/{id}/messages` (chỉ nhận `application/json`, từ chối multipart); gọi `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)` rồi chuyển cho `ChatWorkflowService`. |
| `workflow` · `vn.ishare.workflow.service` (điều phối) | `ChatWorkflowService` → `ChatWorkflowServiceImpl` | **Không đặt `@Transactional`** trên `sendMessage`: gọi `MessageService.send` (commit giao dịch lưu tin + mốc đọc người gửi), sau commit gọi `ChatRealtime.pushMessage`, `ChatRealtime.pushRead`, rồi kiểm `MuteService` + `ChatQueryService.unreadConversationCount` + `NotificationService.pushChatNotification`. |
| `chat` · `vn.ishare.chat.service` (tầng 5) | `MessageService` → `MessageServiceImpl`; `ChatQueryService` → `ChatQueryServiceImpl`; `ChatRealtime` | `MessageServiceImpl#send` (`@Transactional`): khóa dòng `ConversationMember` người gửi, kiểm tư cách hiện tại, nhánh 1-1 `DELETED`, nội dung ≤ 1.000 từ, đếm 30 tin/60 giây từ `messages.sent_at`, tạo `Message`, cập nhật `lastReadMessage` người gửi. `ChatRealtime`: đẩy `chat.message` & `chat.read` tới thành viên `ACTIVE`. `ChatQueryService`: đếm số cuộc chưa đọc cho M07 (không chịu cờ `CHAT_ENABLED`). |
| `chat` · `vn.ishare.chat.repository` (tầng 5) | `ConversationRepository`, `ConversationMemberRepository`, `MessageRepository` (Spring Data JPA interface) | Truy vấn `Conversation`, khóa và đọc `ConversationMember`, đọc trạng thái `User`/`Profile` (JPQL đọc xuyên module được duyệt theo `ARCH-001 §5.1–5.2`), đếm và lưu `Message`. |
| `chat` · `vn.ishare.chat.entity` (tầng 5) | `Conversation`, `ConversationMember`, `Message`, `ConversationType`, `ConversationMemberStatus` | Thực thể JPA và bất biến miền (`Message.createValidated`, `ConversationMember.advanceLastRead`). |
| `user` · `vn.ishare.user.entity` (tầng 2, chỉ đọc) | `User`, `Profile`, `AccountStatus` | Import chỉ đọc để kiểm đối phương 1-1 không `DELETED` và lấy `displayName`, `avatar`, `status` dựng `MessageView`. |
| `notification` · `vn.ishare.notification.service` (tầng 7) | `MuteService` → `MuteServiceImpl`; `NotificationService` → `NotificationServiceImpl` | `MuteService.isChatMuted(userId, conversationId)` kiểm `NotificationSetting.isAllChatMuted` và `MutedConversation`; `NotificationService.pushChatNotification(...)` đẩy SSE `notification.chat` (không lưu bảng `notifications`, không gửi email). |

#### Ánh xạ thao tác phân tích sang phương thức Backend và truy cập dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu & nguồn | Đầu ra có kiểu & ý nghĩa | Mục đích, bên gọi & lỗi/ghi liên quan |
|---|---|---|---|---|
| `C00` | `FeatureSwitchService#requireOn` (`FeatureSwitchServiceImpl`) | `(ConfigSwitchName.CHAT_ENABLED, CurrentUser)` (từ `ChatWorkflowController`) | `void` | Bỏ qua khi `currentUser.isAdmin()`; ngược lại khi cờ OFF ném `BusinessException(FEATURE_DISABLED, "Hệ thống đang bận, vui lòng thử lại sau")` → `403`. |
| `A01` | `ChatWorkflowController#sendMessage` → `ChatWorkflowService#sendMessage` (`ChatWorkflowServiceImpl`) | `(long senderId, long conversationId, SendMessageRequest req)` (`@PathVariable id`, `@Valid @RequestBody`, `CurrentUser.require()`) | `ResponseEntity<MessageResponse>` (`201 Created`) | Gọi `MessageService.send(...)` trong giao dịch; sau khi trả về (đã commit), gọi `deliverAfterCommit(...)`. Nếu request gửi `multipart/form-data` → Spring MVC ném `HttpMediaTypeNotSupportedException` (`415` / `400 VALIDATION_FAILED`, `SC-M16-004 E3`). |
| `A02` | `Message.create(Conversation conv, long senderId, String content, Instant sentAt)` (factory miền trên `Message`) | `content: String`, `sentAt: Instant` (`clock.instant()`) | `Message` (mới, `isRecalled = false`) | Kiểm `content != null && !content.isBlank()` (`FR-M16-05.11`) và đếm từ tách theo khoảng trắng (`1..1000`, `FR-M16-05.12`); vi phạm ném `BusinessException(VALIDATION_FAILED)` → `400` (không ghi DB). |
| `A03` | `ConversationMemberRepository#findByConversationIdAndUserIdForUpdate` + `ConversationMemberRepository#findDirectPartnerStatus` | `(long conversationId, long senderId)` | `Optional<ConversationMember>` (khóa `PESSIMISTIC_WRITE` dòng thành viên của người gửi — **đề xuất kỹ thuật** chặn race condition rate limit); `AccountStatus` đối phương (khi `DIRECT`) | Không tìm thấy dòng `ConversationMember` → `404 NOT_FOUND` (`SC-M16-004 E13/E15/E16`); `status != ACTIVE` (`LEFT`/`REMOVED`) → `403 FORBIDDEN` (`SC-M16-004 E14`); `DIRECT` và đối phương `DELETED` → `403 FORBIDDEN` (`SC-M16-004 E5`); `DIRECT` đối phương `BANNED`/`DEACTIVATED` hoặc `GROUP` có thành viên `DELETED` → đi tiếp (`E6`, `E8`). |
| `A04` | `MessageRepository#countRecentBySenderInConversation` + `findOldestSentAtAfter` | `(long conversationId, long senderId, Instant windowStart)` với `windowStart = now.minusSeconds(60)` | `long count`, `Optional<Instant> oldest` | JPQL `SELECT COUNT(m) FROM Message m WHERE m.conversation.id = :convId AND m.senderId = :senderId AND m.sentAt > :windowStart` (dùng dấu `>` nghiêm ngặt nên tin đúng `t - 60s` không tính theo `SC-M16-004 E7`). Nếu `count >= 30` → tính `retryAfterSeconds = max(1, ceil(60 - elapsed))`, ném `BusinessException(RATE_LIMITED).with("retryAfterSeconds", retryAfterSeconds)` → `429` (không ghi DB). |
| `A05` | `MessageRepository#save` + `ConversationMember#advanceLastRead` (dirty-checking JPA) | `Message` mới, `ConversationMember` managed của người gửi | `SendMessageResult(MessageView view, List<Long> activeMemberIds, List<Long> eligibleNotificationRecipientIds, String senderDisplayName, String preview)` | Lưu bản ghi `messages` (`INSERT`), gọi `senderMember.advanceLastRead(savedMessage)` cập nhật `conversation_members.last_read_message_id` (chỉ tăng khi `lastReadMessage == null \|\| savedMessage.sentAt >= lastReadMessage.sentAt`, flush tự động khi commit `@Transactional`). |
| `A06` | `ChatRealtime#pushMessage`, `ChatRealtime#pushRead`; `MuteService#isChatMuted`; `ChatQueryService#unreadConversationCount`; `NotificationService#pushChatNotification` | `activeMemberIds`, `MessageView`, `recipientId`, `conversationId` | `void` (best-effort SSE sau commit) | Đọc lại hoặc dùng danh sách `activeMemberIds` đã chốt để gọi `SseService.sendToAll(activeMemberIds, SseMessage("chat.message", view))` và `SseMessage("chat.read", ...)`. Với từng `recipientId` trong `eligibleNotificationRecipientIds` (`ACTIVE`, khác `senderId`, `User.status != DELETED`): kiểm `muted = muteService.isChatMuted(recipientId, conversationId)`, đọc `unreadConversations = chatQueryService.unreadConversationCount(recipientId)`, gọi `notificationService.pushChatNotification(recipientId, payload)` đẩy `SseMessage("notification.chat", { conversationId, messageId, senderName, preview, unreadConversations, muted })` — không lưu bảng `notifications`, không gửi email. |

### 2.4 Thực thể, sơ đồ lớp và phụ thuộc chờ cập nhật

#### Ánh xạ thực thể với CD-M16 / DB-M16 / CD-M01 / CD-M02 / CD-M07

| Thực thể | Bảng DB | Thuộc tính / cột sử dụng trong `M16_send-message` | Quan hệ CD & quy ước JPA (`ARCH-001 §5.4`) |
|---|---|---|---|
| `Conversation` | `conversations` | `id`, `type` (`DIRECT`/`GROUP`), `name` (nullable, nhóm) | Khóa nội bộ: `@OneToMany` `members` (`R-M16-02`), `messages` (`R-M16-03`). Chỉ đọc trong lệnh gửi. |
| `ConversationMember` | `conversation_members` | `id`, `status` (`ACTIVE`/`LEFT`/`REMOVED`), `left_at`, `user_id` (`Long`), `conversation_id` (`@ManyToOne LAZY`), `last_read_message_id` (`@ManyToOne LAZY Message`) | `R-M16-01`, `R-M16-02`, `R-M16-05`. Ghi cập nhật `last_read_message_id` của người gửi cùng giao dịch. |
| `Message` | `messages` | `id` (`IDENTITY`), `content` (`text`), `sent_at` (`timestamptz`), `is_recalled` (`boolean`, mặc định `false`), `conversation_id` (`@ManyToOne LAZY`), `sender_id` (`Long`) | `R-M16-03`, `R-M16-04`. Ghi `INSERT` mới; giữ vĩnh viễn (`BR-M16-18`), không sửa (`BR-M16-10`). |
| `User` (M01, chỉ đọc) | `users` | `id`, `display_name`, `status` (`ACTIVE`/`DEACTIVATED`/`DELETED`/`BANNED`), `role` | Đọc bằng JPQL join theo `id` (không gọi setter từ `chat`). |
| `Profile` (M02, chỉ đọc) | `profiles` | `user_id`, `avatar` | Đọc bằng JPQL join dựng `senderAvatarUrl`. |
| `NotificationSetting` / `MutedConversation` (M07) | `notification_settings`, `muted_conversations` | `is_all_chat_muted`, `(user_id, conversation_id)` | Chỉ đọc qua `MuteService` (tầng 7, do `ChatWorkflowService` gọi sau commit). |

#### Tham chiếu sơ đồ lớp thiết kế

- **Biểu đồ lớp Client chuẩn (dùng chung):** [M16_common/diagrams/client-classes.svg](../M16_common/diagrams/client-classes.svg) (định nghĩa nguồn tại [M16_common/detail.md §4](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung)).
- **Biểu đồ lớp Server hợp nhất cho `M16_send-message`:** [diagrams/server-classes.svg](diagrams/server-classes.svg) (định nghĩa nguồn tại [detail.md §1.2](detail.md#12-biểu-đồ-lớp-server-hợp-nhất)).

#### Giả định theo SC GAP và phụ thuộc chờ cập nhật DB/CD

| Mã / loại | Nội dung | Tác động & hướng xử lý |
|---|---|---|
| **Chờ cập nhật DB** (`downstream-changes.md §1.3`) | Chỉ mục `messages(conversation_id, sender_id, sent_at)` chưa có trong `DB-M16` v1.0. | Bắt buộc thêm trong Flyway migration chỉ mục trước khi chạy truy vấn đếm 30 tin/60 giây. |
| **Đề xuất bổ sung DB** | Ràng buộc duy nhất `UNIQUE(conversation_id, user_id)` trên `conversation_members` và chỉ mục `messages(conversation_id, sent_at DESC, id DESC)`. | Bảo đảm mỗi người chỉ có một dòng tư cách trong một cuộc và tối ưu truy vấn lịch sử keyset + khóa dòng người gửi. |
| **Chờ đồng bộ CD-M16** (`downstream-changes.md §2`) | Bảng đầu trang của `CD-M16.md` còn ghi `Bản nháp / 0.1` lệch với front matter `1.0 / Đã chốt`. | Ghi nhận nguyên trạng; đồng bộ bảng đầu tài liệu ở lượt cập nhật CD. |
| **Xung đột SC–ARCH #1** | `ARCH-001 §5.18 & §5.19` mô tả chỉ đẩy `notification.chat` khi không mute, nhưng `SC-M16 N3` (`FR-M07-07`, `BR-M07-08`) yêu cầu biểu tượng Tin nhắn vẫn cập nhật số cuộc chưa đọc kể cả khi cuộc bị mute (chỉ tắt popup). | Theo SC: luôn đẩy `notification.chat` tới thành viên `ACTIVE` khác (trừ `DELETED`) kèm trường `muted: boolean` để FE luôn cập nhật `unreadConversations` trên `MessageIconBadge` và chỉ ẩn `NewMessagePopup` khi `muted == true` hoặc tab đang mở đúng cuộc đó. Đề xuất cập nhật `ARCH-001 §5.18, §6.9`. |
| **Giả định `GAP-SC-M16-001`** | Race condition khi cùng một người gửi đồng thời 2 request sát ngưỡng 30 tin/60s và hành vi khi mất kết nối sau commit. | Khóa `SELECT ... FOR UPDATE` dòng `conversation_members` của chính `(conversationId, senderId)` (**đề xuất thiết kế** — không khóa cả cuộc nên không cản thành viên khác); nếu mất kết nối sau commit, client không tự suy ra rollback và đồng bộ lại từ DB khi tải lại / SSE nối lại. |
