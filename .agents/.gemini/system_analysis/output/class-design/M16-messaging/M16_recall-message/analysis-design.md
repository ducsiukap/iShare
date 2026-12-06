<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho biến thể M16_recall-message (Thu hồi tin nhắn). -->

# M16 — Thu hồi tin nhắn (`M16_recall-message`) — Kết quả phân tích và thiết kế tĩnh

## Thông tin biến thể và nguồn

- **Biến thể đã xác nhận:** `M16_recall-message` — Người gửi thu hồi một tin nhắn của chính mình trong thời hạn tối đa 5 phút (300 giây) kể từ thời điểm gửi, áp dụng cho cả trò chuyện 1-1 và nhóm chat (không tách biến thể theo loại cuộc).
- **Lý do thay đổi thiết kế:** Khác hoàn toàn với gửi tin nhắn ở bản chất lệnh (cập nhật xóa mềm một lần trên bản ghi `Message` có sẵn, giữ nguyên `content` gốc trong DB nhưng che với mọi vai trò kể cả `MODERATOR`/`ADMIN`), luật phân quyền riêng (chỉ đúng `senderId` đang là thành viên `ACTIVE`, kể cả Admin nhóm chat cũng không thu hồi được tin người khác), kiểm tra cửa sổ thời gian thực `≤ 300 giây` không dừng khi cờ `CHAT_ENABLED = OFF`, và xử lý gọn trong module `chat` (không gọi `notification` vì thu hồi không tạo thông báo M07 và không làm đổi số cuộc chưa đọc) với `TransactionTemplate` bảo đảm đẩy SSE `chat.recalled` sau commit.
- **Hành trình đầy đủ:** Mở hộp thư (`SCR-M16-01`, giai đoạn chung S1) → mở cuộc trò chuyện (`SCR-M16-02`, giai đoạn chung S2) → mở menu `"…"` trên tin nhắn của chính mình → chọn `"Thu hồi"` (không hộp thoại xác nhận phụ) → máy chủ kiểm cổng bảo mật, cờ `CHAT_ENABLED`, tư cách thành viên hiện tại, quyền sở hữu `senderId`, trạng thái chưa thu hồi và `now - sentAt ≤ 300s` → đặt `Message.isRecalled = true` (giữ `content` gốc), commit → sau commit đẩy SSE `chat.recalled` tới các thành viên `ACTIVE` → giao diện đổi bong bóng tại chỗ thành `"Tin nhắn đã bị thu hồi"` (giữ nguyên vị trí, thời điểm và cơ chế receipt nếu là tin mới nhất) đồng thời cập nhật snippet hộp thư nếu tin thu hồi là tin mới nhất.
- **Định danh nghiệp vụ bao phủ:** `FR-M16-06` (`06.01`–`06.09`), `FR-M16-03.05`, `FR-M16-05.08`, `FR-M16-07.08`, `FR-M16-15.01`–`.08`; `BR-M16-11`, `BR-M16-12`, `BR-M16-15`, `BR-M16-18`, `BR-M16-22`, `BR-M16-23`, `BR-M16-27`; `UC-M16-005`, `UC-M16-007`, `UC-M16-018`; `SC-M16-005` (`M1`–`M2`, `E1`–`E11`).
- **Tài liệu liên kết:**
  - Đặc tả dùng chung: [M16_common/detail.md](../M16_common/detail.md)
  - Đặc tả chi tiết thực thi: [detail.md](detail.md)
  - Báo cáo thiết kế (mục 5.16): [report.md](report.md)
- **Baseline và trạng thái nguồn:** Khớp mục 1.2 của [M16_common/detail.md](../M16_common/detail.md) — `FR-M16` v1.0 (**Đã chốt**), `US-M16` revision 2.3 (**Chờ duyệt**), `SC-M16` v1.5 (**Đang soạn**), `ARCH-001` v0.5 (**Đã chốt** phần khung chính), `CD-M16` v1.0 / `DB-M16` v1.0 (**Đã chốt**), `screen-inventory.md` 1.1 / `routes.md` 1.1 / `DESIGN.md` 1.3 (**Đã chốt**).

---

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước kịch bản (`SC-M16-005` & giai đoạn chung) | Màn hình / hộp thoại | Lớp biên logic | Tái sử dụng & ghi chú |
|---|---|---|---|
| Giai đoạn chung S1 (`SC-M16-002`) | `SCR-M16-01` — Hộp thư Chat (`/messages`) | `InboxScreen` | Dùng chung từ [M16_common/detail.md §2.2](../M16_common/detail.md#22-giai-đoạn-chung-s1--mở-và-tải-thêm-hộp-thư-chat-scr-m16-01). |
| Giai đoạn chung S2 (`SC-M16-003`) | `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`) | `ConversationScreen` | Dùng chung từ [M16_common/detail.md §2.3](../M16_common/detail.md#23-giai-đoạn-chung-s2--mở-cuộc-trò-chuyện-và-tải-lịch-sử-tin-nhắn-scr-m16-02). |
| `SC-M16-005 M1–M2` (thu hồi tin mới nhất #50 trong hạn), `E1` (đúng mốc 300s), `E2` (quá 300s / `301s`), `E3` (tin của người khác), `E4` (đã thu hồi trước đó), `E5` (thu hồi tin cũ #49 chưa phải tin mới nhất), `E7` (cờ Chat tắt), `E9` (ADMIN cờ tắt), `E11` (thành viên cũ) | `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`) kèm menu `"…"` trên bong bóng tin của mình (`recall-menu` / `recall-expired`) | `ConversationScreen` (tái sử dụng) | Thu hồi diễn ra trực tiếp từ `Menu` gắn trên `MessageBubble` của chính người gửi (không hộp thoại xác nhận phụ); cập nhật ngay trên `ConversationScreen` và cột `InboxScreen`. |
| `SC-M16-005 E6` (`BANNED`), `E8` (`Guest`), `E10` (người ngoài cuộc) | `SCR-SHARED-05` (`/banned`), `/login`, `SCR-SHARED-04` (`not-found`) | Cổng lỗi toàn cục / `ErrorScreen` | Không tạo màn hình riêng cho M16. |

### 1.2 Kiểm kê thành phần vào, ra và gửi (`in`, `out`, `sub`)

| Mã SC, bước/nhánh và nguồn US/FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác được kích hoạt |
|---|---|---|---|---|
| `SC-M16-005 M1, E3, E5`; `FR-M16-06.01/.04` | `ConversationScreen` | Nút mở menu `"…"` trên bong bóng tin nhắn của chính mình (`messageMenuTrigger`) | `sub` | Chỉ hiển thị khi `mine == true`, `recalled == false` và người xem là thành viên `ACTIVE`; mở danh sách thao tác của tin (`recall-menu` hoặc `recall-expired`). Không có trên tin của người khác (kể cả Admin nhóm chat). |
| `SC-M16-005 M1, E1, E2, E5`; `FR-M16-06.01/.03/.05` | `ConversationScreen` | Mục `"Thu hồi"` trong menu tin nhắn (`recallMenuItem`) | `sub`, `out` | Chỉ có duy nhất một kiểu thu hồi cho mọi thành viên (không có "Xóa chỉ ở phía tôi", không có "Sửa"). Bật khi `now - sentAt ≤ 300s` → bấm kích hoạt `R01_recallMessage(messageId)`; tắt (`aria-disabled="true"`) kèm dòng `"Đã quá 5 phút từ lúc gửi nên không thu hồi được."` khi quá hạn (`recall-expired`). |
| `SC-M16-005 M2, E1, E4, E5, E9`; `FR-M16-06.02/.07/.08/.09` | `ConversationScreen` | Bong bóng tin nhắn đã thu hồi (`recalledBubble`) | `out` | Thay nội dung hiển thị bằng `"Tin nhắn đã bị thu hồi"` (khung nét đứt, chữ nghiêng) tại đúng vị trí và thời điểm cũ; gỡ nút menu `"…"`; không hiển thị nội dung gốc cho bất kỳ ai. |
| `SC-M16-005 M2, E5`; `FR-M16-06.09`, `FR-M16-07.08` | `ConversationScreen` | Trạng thái đọc tin nhắn mới nhất (`latestReceipt`) | `out` | Nếu tin thu hồi là tin mới nhất (#50), dòng giữ chỗ tiếp tục là tin mới nhất và giữ nguyên `"Đã gửi"` hoặc danh sách avatar người đã đọc; nếu thu hồi tin cũ (#49), chỉ tin mới nhất (#50) giữ trạng thái đọc. |
| `SC-M16-005 M2, E1`; `FR-M16-03.05` | `InboxScreen` | Dòng trích tin cuối của cuộc trong hộp thư (`lastMessage`) | `out` | Nếu tin bị thu hồi là tin mới nhất của cuộc, dòng trích đổi thành `"Tin nhắn đã bị thu hồi"`, giữ nguyên thứ tự theo `sentAt`. |
| `SC-M16-005 E2, E4, E7`; `FR-M16-06.03/.06`, `FR-M16-15.01` | `ConversationScreen` | Thông báo lỗi `Toast` (`recallErrorToast`) | `out` | Hiện lỗi khi quá hạn lúc gửi yêu cầu (`403 MESSAGE_RECALL_FORBIDDEN`), cờ Chat tắt (`403 FEATURE_DISABLED`: `"Hệ thống đang bận, vui lòng thử lại sau"`), hoặc tin đã thu hồi trước đó (`409 CONFLICT` kèm đồng bộ lại hiển thị placeholder). |

### 1.3 Thao tác suy ra và chủ sở hữu logic

| Mã và tên thao tác logic | Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `A01` (`R01`) `recallMessage` | Actor chọn `"Thu hồi"` trong `Menu` tin nhắn (`SC-M16-005 M1, E5`) | `callerId` (phiên xác thực), `messageId` (bong bóng được chọn) | Điều phối thu hồi: kiểm cổng `CHAT_ENABLED` → tải `Message` và `ConversationMember` → kiểm điều kiện thu hồi → đặt `isRecalled = true` và commit → sau commit đẩy SSE `chat.recalled`; trả `MessageRecalledResponse`. | `MessagingControl` (điều phối trong `chat`: quản lý ranh giới giao dịch và đẩy SSE sau commit). |
| `A02` `verifyRecallAccess` | Gọi trong `A01` (`SC-M16-005 M2, E10, E11`) | `messageId`, `callerId` | Nạp `Message` cùng `conversationId`; nạp `ConversationMember(conversationId, callerId)`: không có bản ghi `Message` hoặc không có `ConversationMember` (người ngoài cuộc) → `404 NOT_FOUND`; `status != ACTIVE` (thành viên cũ `LEFT`/`REMOVED`) → `403 FORBIDDEN`. | `ConversationMember` (và `Message` để xác định `conversationId` chứa tin). |
| `A03` `enforceRecallPolicyAndMarkRecalled` | Gọi trong `A01` trên thực thể `Message` (`SC-M16-005 M2, E1, E2, E3, E4`) | `callerId`, `now` (`Clock`) | Kiểm: (1) `senderId == callerId` (nếu khác → `403 MESSAGE_RECALL_FORBIDDEN`, kể cả Admin nhóm chat); (2) `!isRecalled` (nếu đã thu hồi → `409 CONFLICT`); (3) `Duration.between(sentAt, now) <= 300s` (đúng `300s` hợp lệ, `> 300s` → `403 MESSAGE_RECALL_FORBIDDEN`). Đặt `isRecalled = true`, **giữ nguyên `content` gốc**. | `Message` vì quyền sở hữu `senderId`, trạng thái `isRecalled` và mốc `sentAt` đều là bất biến trực tiếp của thực thể `Message` (`BR-M16-11`, `BR-M16-12`). |
| `A04` `broadcastMessageRecalled` | Gọi trong `A01` **sau khi giao dịch commit** (`SC-M16-005 M2, E1, E5`, `FR-M16-06.08`) | `conversationId`, `messageId`, danh sách `activeMemberIds` | Đẩy SSE `chat.recalled` (`{ conversationId, messageId }`) tới mọi kết nối của các thành viên `ACTIVE` đang mở. Không gửi thông báo M07, không thay đổi `last_read_message_id`. | `MessagingControl` (`ChatRealtime` → `SseService`). |

### 1.4 Biểu đồ lớp phân tích

Biến thể `M16_recall-message` dùng chung **biểu đồ lớp phân tích chuẩn** tại [M16_common/detail.md §3](../M16_common/detail.md#3-biểu-đồ-lớp-phân-tích-chuẩn-dùng-chung) (`../M16_common/diagrams/logical-analysis-classes.svg`).

[![Biểu đồ lớp phân tích chuẩn (dùng chung M16)](../M16_common/diagrams/logical-analysis-classes.svg)](../M16_common/diagrams/logical-analysis-classes.svg)

Trong biểu đồ dùng chung này, biến thể `M16_recall-message` sở hữu luồng thao tác `R01_recallMessage` (`A01`–`A04`), chỉ đọc/ghi trên bộ thực thể gọn:
- `Message` (`R-M16-03` thuộc `Conversation`, `R-M16-04` bởi `User`): kiểm `senderId`, `isRecalled`, `sentAt`, gọi `recall()` đặt `isRecalled = true` và giữ `content`.
- `ConversationMember` (`R-M16-01`, `R-M16-02`): kiểm tư cách `ACTIVE` của người gọi và đọc danh sách thành viên `ACTIVE` để đẩy SSE `chat.recalled`; **không** sửa `lastReadMessage` (`R-M16-05`) để giữ nguyên receipt của tin mới nhất.

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Cấu trúc màn hình và đối chiếu bàn giao UI

- **Màn hình chính:** `SCR-M16-02` — Cuộc trò chuyện (`/messages/:id`, `ConversationPage`), kèm cập nhật dòng tương ứng trong `SCR-M16-01` (`ConversationList`).
- **Quyết định DESIGN áp dụng:** `DD-UI-02`, `DD-UI-34` (bóng `shadow-1` cho `Menu` và `Toast`), `DD-UI-40` (`PageLayout --chat`), `DD-UI-45` (`is-msg--recalled`, `is-menu`, `is-mi`).

| Trạng thái `SCR-M16-02` (nguồn) | Sự kiện đi vào | Thành phần / chữ thay đổi | Lối ra khi thành công / thử lại / hủy |
|---|---|---|---|
| `default` (đã bàn giao — `SCR-M16-02--default`) | Cuộc có tin thường và tin đã thu hồi | Tin đã thu hồi hiện khung nét đứt, chữ nghiêng `"Tin nhắn đã bị thu hồi"` (`is-msg--recalled`), giữ nguyên giờ gửi; không có nút menu `"…"`. | Rê/focus vào tin chưa thu hồi của mình hiện nút `"…"`. |
| `recall-menu` (đã bàn giao — `SCR-M16-02--recall-menu`) | Người gửi bấm nút `"…"` (`aria-label="Thao tác với tin nhắn của bạn lúc HH:mm"`) trên tin của mình khi `elapsed ≤ 5 phút` | Mở `Menu` (`role="menu"`) chứa duy nhất 1 mục `menuitem`: `"Thu hồi"` (bật, bấm trực tiếp không hộp xác nhận). | Bấm `"Thu hồi"` → gọi `POST /messages/{id}/recall`; bấm `Esc` hoặc ra ngoài → đóng menu. |
| `recall-expired` (đã bàn giao — `SCR-M16-02--recall-expired`) | Người gửi bấm nút `"…"` trên tin của mình khi đã quá 5 phút | Mở `Menu` chứa mục `"Thu hồi"` ở trạng thái tắt (`aria-disabled="true"`) kèm dòng giải thích: `"Đã quá 5 phút từ lúc gửi nên không thu hồi được."` | Không gọi HTTP; bấm `Esc` hoặc ra ngoài → đóng menu. |
| `error` (đã bàn giao — `SCR-M16-02--error`, dùng chung Toast lỗi) | Backend trả `403 FEATURE_DISABLED`, `403 MESSAGE_RECALL_FORBIDDEN` (hết hạn đúng sát ranh giới / không phải người gửi), hoặc `NETWORK_ERROR` | Hiện `Toast` lỗi (`"Hệ thống đang bận, vui lòng thử lại sau"` cho cờ tắt, hoặc `"Đã quá 5 phút từ lúc gửi nên không thu hồi được."` cho hết hạn); giữ nguyên bong bóng tin. | Đóng Toast; với `409 CONFLICT` (đã thu hồi từ tab khác) tự cập nhật bong bóng thành `"Tin nhắn đã bị thu hồi"` và hiện Toast nhẹ. |
| `recalling` (**đề xuất suy ra**) | Đang chờ phản hồi `POST /api/v1/messages/{id}/recall` | Đóng `Menu`, khóa thao tác lặp trên cùng `messageId` (`recallingMessageId === message.id`). | `200 OK` → đổi bong bóng sang `recalled = true`, cập nhật hộp thư; lỗi → mở khóa và hiện Toast. |

### 2.2 Lớp Client cụ thể và thuộc tính

#### Bảng 1 — Thành phần và thuộc tính hiển thị

| Lớp biên & trang / component cha | Thành phần hoặc thuộc tính hiển thị, kiểu | Ràng buộc dữ liệu & điều kiện hiển thị | Sự kiện, callback & đích gọi |
|---|---|---|---|
| `ConversationScreen` → `MessageListView` | `MessageBubble` (`recalled: boolean`, `text: string`, `time: string`, `receipt: ReceiptView \| null`, `menu: ReactNode`) | Khi `recalled === true`, `MessageBubble` render `"Tin nhắn đã bị thu hồi"` với lớp `is-msg--recalled` và **ẩn `menu`**; giữ nguyên `time` và `receipt` nếu là tin mới nhất (`FR-M16-06.09`). | — |
| `ConversationScreen` → `MessageListView` | `IconButton` `"…"` + `Menu` (`items: MenuItem[]`) truyền vào prop `menu` của `MessageBubble` | Chỉ gắn khi `message.senderId === currentUserId && !message.recalled && conversation.memberStatus === 'ACTIVE'`. Mục `"Thu hồi"` tính `expired = nowMs - Date.parse(message.sentAt) > 300_000`: nếu `expired` → `{ label: "Thu hồi", disabled: true, note: "Đã quá 5 phút từ lúc gửi nên không thu hồi được." }`; nếu chưa hết hạn → `{ label: "Thu hồi", danger: true, onSelect: () => onRecall(message.id) }`. | `onSelect` → `ConversationPage.handleRecallMessage(message.id)`. |
| `ConversationScreen` → `ConversationPage` | `Toast` (`toastError: { message: string } \| null`) | Hiện lỗi từ `useRecallMessageMutation.onError` (`403 FEATURE_DISABLED`, `403 MESSAGE_RECALL_FORBIDDEN`, `403 FORBIDDEN`, `NETWORK_ERROR`). | Bấm nút đóng → `setToastError(null)`. |
| `InboxScreen` → `ConversationList` | `ConversationItem` (`lastRecalled: boolean`, `lastMessage: string \| null`) | Nếu tin bị thu hồi là tin mới nhất của cuộc, `lastRecalled` đổi thành `true` → hiện `"Tin nhắn đã bị thu hồi"` (`FR-M16-03.05`). | Cập nhật qua `onSuccess` và SSE `chat.recalled`. |

#### Bảng 2 — Thuộc tính và trạng thái ẩn

| Chủ sở hữu | Thuộc tính ẩn, kiểu & tùy chọn | Giá trị khởi tạo & nguồn | Cập nhật hoặc reset | Nơi tiêu thụ, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `ConversationPage` | `openMenuMessageId: number \| null` | `null` | Đặt khi bấm `"…"` trên bong bóng tin của mình; reset về `null` khi chọn `"Thu hồi"`, nhấn `Esc`, bấm ngoài hoặc đổi cuộc | Điều khiển mở/đóng `Menu` của từng `MessageBubble`; thời điểm mở menu kích hoạt tính lại `nowMs` để kiểm 5 phút chính xác. |
| `ConversationPage` | `recallingMessageId: number \| null` | `null` | Đặt bằng `messageId` khi bắt đầu `mutate`; reset về `null` trong `onSettled` | Khóa bấm đúp thu hồi cùng một tin khi request đang bay. |
| `MessageListView` | `message.sentAt: string` (ISO UTC), `message.senderId: number`, `message.recalled: boolean` | Từ React Query cache `["chat","messages", conversationId]` | `message.recalled` đổi thành `true`, `message.content` thành `null` khi `200 OK` hoặc nhận SSE `chat.recalled` | Xác định hiển thị nút `"…"`, trạng thái `disabled` của `"Thu hồi"`, và `messageId` cho path `POST /messages/{id}/recall`. |
| `useRecallMessageMutation` | `isPending: boolean`, `meta.handledCodes: string[]` | `false`, `['MESSAGE_RECALL_FORBIDDEN', 'FEATURE_DISABLED', 'FORBIDDEN', 'NOT_FOUND', 'CONFLICT', 'NETWORK_ERROR']` | React Query quản lý | Đảm bảo lỗi nghiệp vụ thu hồi do `ConversationPage` xử lý tại chỗ thay vì bị `AppGate` chuyển trang. |

### 2.3 Lớp Server, phương thức và truy cập dữ liệu

#### Danh mục lớp theo module, package và layer

| Module, package và layer | Lớp / hợp đồng & lớp triển khai | Trách nhiệm |
|---|---|---|
| `common` · `vn.ishare.common.controller` (tầng 1) | `RequestGateFilter`, `ApiExceptionHandler` | Kiểm bảo trì, JWT + `sid`, vai trò DB hiện tại qua `AccountGate`, chặn `BANNED`/`ONBOARDING_REQUIRED`/`POLICY_CONSENT_REQUIRED`; ánh xạ ngoại lệ sang `application/problem+json`. |
| `common` · `vn.ishare.common.service` (tầng 1) | `FeatureSwitchService` → `FeatureSwitchServiceImpl`; `SseService` → `SseServiceImpl`; `AccountGate` (`AccountGateImpl` ở `user`) | Kiểm công tắc `CHAT_ENABLED` (miễn `ADMIN`); đẩy SSE best-effort `chat.recalled`. |
| `chat` · `vn.ishare.chat.controller` (tầng 5) | `MessageController` | Đăng ký `POST /api/v1/messages/{id}/recall`, kiểm `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)`, gọi `MessageService.recall(currentUser.id(), messageId)` và trả `200 OK` (`MessageRecalledResponse`). |
| `chat` · `vn.ishare.chat.service` (tầng 5) | `MessageService` → `MessageServiceImpl`; `ChatRealtime`; `ChatErrorCode` | `MessageServiceImpl#recall` (**không đặt `@Transactional` ở method ngoài**): dùng `TransactionTemplate.execute(...)` chạy giao dịch kiểm quyền, gọi `message.recall(callerId, now)` và commit; sau khi `execute(...)` trả về mới gọi `ChatRealtime.pushRecalled(activeMemberIds, event)` (`ARCH-001 §5.5`). |
| `chat` · `vn.ishare.chat.repository` (tầng 5) | `MessageRepository`, `ConversationMemberRepository` (Spring Data JPA interface) | Khóa/đọc `Message` (`findByIdForUpdate`), đọc `ConversationMember` của người gọi và danh sách `userId` của thành viên `ACTIVE` để đẩy SSE. |
| `chat` · `vn.ishare.chat.entity` (tầng 5) | `Message`, `ConversationMember`, `Conversation`, `ConversationMemberStatus` | Bất biến miền `Message#recall(long callerId, Instant now)` (sở hữu `senderId`, chưa thu hồi, `elapsed ≤ 300s`, xóa mềm `recalled = true` giữ nguyên `content`). |

#### Ánh xạ thao tác phân tích sang phương thức Backend và truy cập dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu & nguồn | Đầu ra có kiểu & ý nghĩa | Mục đích, bên gọi & lỗi/ghi liên quan |
|---|---|---|---|---|
| `C00` | `FeatureSwitchService#requireOn` | `(ConfigSwitchName.CHAT_ENABLED, CurrentUser)` (từ `MessageController#recall`) | `void` | Bỏ qua khi `currentUser.isAdmin()`; khi cờ OFF ném `403 FEATURE_DISABLED` (`"Hệ thống đang bận, vui lòng thử lại sau"`). Thời gian thực vẫn tiếp tục trôi trong lúc cờ tắt (`FR-M16-15.08`). |
| `A01` | `MessageController#recall` → `MessageServiceImpl#recall` | `(long callerId, long messageId)` (`@PathVariable id`, `CurrentUser.require()`) | `MessageRecalledView(long conversationId, long messageId, boolean recalled)` → `200 OK` | Điều phối giao dịch qua `TransactionTemplate.execute(...)` rồi mới gọi `ChatRealtime.pushRecalled(...)` sau commit (tránh lỗi self-invocation `@Transactional` theo `ARCH-001 §5.5`). |
| `A02` | `MessageRepository#findByIdForUpdate` + `ConversationMemberRepository#findByConversationIdAndUserId` | `(long messageId)`, `(long conversationId, long callerId)` | `Message` (managed, `PESSIMISTIC_WRITE` chống thu hồi lặp đồng thời — **đề xuất thiết kế**); `ConversationMember` | Không thấy `Message` hoặc không thấy `ConversationMember` (người ngoài cuộc kể cả `MODERATOR`/`ADMIN`) → `404 NOT_FOUND` (`SC-M16-005 E10`); `member.status != ACTIVE` (`LEFT`/`REMOVED`) → `403 FORBIDDEN` (`SC-M16-005 E11`). |
| `A03` | `Message#recall(long callerId, Instant now)` (phương thức miền trên entity managed) | `callerId: long`, `now: Instant` (`clock.instant()`) | `void` (đặt `this.recalled = true`, giữ nguyên `this.content`) | (1) `!senderId.equals(callerId)` → `BusinessException(ChatErrorCode.MESSAGE_RECALL_FORBIDDEN)` (`403`, `SC-M16-005 E3`); (2) `this.recalled` → `BusinessException(CommonErrorCode.CONFLICT)` (`409`, `SC-M16-005 E4`); (3) `Duration.between(sentAt, now).compareTo(Duration.ofSeconds(300)) > 0` → `BusinessException(ChatErrorCode.MESSAGE_RECALL_FORBIDDEN)` (`403`, `SC-M16-005 E2`; đúng 300 giây cho phép theo `E1`). Hibernate dirty-checking tự phát `UPDATE messages SET is_recalled = true WHERE id = ?` khi commit. |
| `A04` | `ConversationMemberRepository#findActiveUserIdsByConversationId` + `ChatRealtime#pushRecalled` | `(long conversationId)`, `MessageRecalledEvent(conversationId, messageId)` | `void` (best-effort SSE sau commit) | Gọi `SseService.sendToAll(activeMemberIds, new SseMessage("chat.recalled", event))` chỉ tới thành viên `ACTIVE` (không đẩy cho thành viên cũ). Không chạm `notification` hay `last_read_message_id`. |

### 2.4 Thực thể, sơ đồ lớp và phụ thuộc chờ cập nhật

#### Ánh xạ thực thể với CD-M16 / DB-M16

| Thực thể | Bảng DB | Thuộc tính / cột sử dụng trong `M16_recall-message` | Quan hệ CD & quy ước JPA |
|---|---|---|---|
| `Message` | `messages` | `id`, `conversation_id` (`@ManyToOne LAZY`), `sender_id` (`Long`), `content` (**giữ nguyên**, không xóa, không trả ra API khi `is_recalled = true`), `sent_at` (`timestamptz`), `is_recalled` (`boolean`, cập nhật `false → true` đúng 1 lần) | `R-M16-03`, `R-M16-04`. Xóa mềm vĩnh viễn (`BR-M16-12`, `BR-M16-18`). |
| `ConversationMember` | `conversation_members` | `id`, `conversation_id`, `user_id`, `status` (`ACTIVE`/`LEFT`/`REMOVED`), `last_read_message_id` (**chỉ đọc**, không thay đổi khi thu hồi để giữ receipt tin cuối) | `R-M16-01`, `R-M16-02`, `R-M16-05`. |
| `Conversation` | `conversations` | `id` (được tham chiếu qua `Message.conversation`) | `R-M16-03`. Không sửa đổi. |

#### Tham chiếu sơ đồ lớp thiết kế

- **Biểu đồ lớp Client chuẩn (dùng chung):** [M16_common/diagrams/client-classes.svg](../M16_common/diagrams/client-classes.svg) (nguồn tại [M16_common/detail.md §4](../M16_common/detail.md#4-biểu-đồ-lớp-client-chuẩn-dùng-chung)).
- **Biểu đồ lớp Server hợp nhất cho `M16_recall-message`:** [diagrams/server-classes.svg](diagrams/server-classes.svg) (nguồn tại [detail.md §1.2](detail.md#12-biểu-đồ-lớp-client-và-server)).

#### Giả định theo SC GAP và phụ thuộc chờ cập nhật

| Mã / loại | Nội dung | Tác động & hướng xử lý |
|---|---|---|
| **Chờ đồng bộ CD-M16** (`downstream-changes.md §2`) | Bảng đầu trang `CD-M16.md` còn ghi `Bản nháp / 0.1` lệch front matter `1.0 / Đã chốt`. | Không ảnh hưởng lược đồ `messages.is_recalled`; ghi nhận để đồng bộ tài liệu. |
| **Giả định `GAP-SC-M16-001`** | Hai request thu hồi cùng tin nhắn bắn đồng thời từ hai tab, hoặc mất kết nối sau khi server đã commit thu hồi. | Khóa dòng `SELECT ... FOR UPDATE` trên `messages(id)` (**đề xuất thiết kế**): request đầu commit `is_recalled = true` (`200 OK`), request thứ hai thấy `recalled == true` nhận `409 CONFLICT` (không ghi lặp); nếu mạng đứt sau commit, SSE nối lại hoặc tải lại trang đồng bộ trạng thái `recalled = true` từ DB (`DEC-069`). |
| **Giả định `GAP-SC-M16-005`** | Hiển thị avatar tài khoản `DEACTIVATED`/`DELETED` trong receipt của tin mới nhất vừa bị thu hồi. | Giữ nguyên quy tắc che danh tính M01/M02 và không thay đổi `last_read_message_id`; giữ mở phần hiển thị giao nhau cho BA xác nhận thêm. |
