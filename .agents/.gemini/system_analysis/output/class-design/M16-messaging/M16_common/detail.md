<!-- [Vietnamese Doc] Đặc tả dùng chung cho tính năng M16 — Gửi và quản lý tin nhắn (M16-messaging). -->

# M16-00 — Đặc tả dùng chung: Hộp thư và mở cuộc trò chuyện (M16 Chat & Messaging)

Tài liệu này mô tả phạm vi đã xác nhận, các giai đoạn dùng chung (mở hộp thư Chat và mở cuộc trò chuyện kèm lịch sử tin nhắn) và các sơ đồ chuẩn dùng lại cho hai biến thể thuộc tính năng **M16 — Gửi và quản lý tin nhắn** (`M16-messaging`): `M16_send-message` và `M16_recall-message`.

## 1. Danh sách biến thể và nguồn áp dụng

### 1.1 Danh sách luồng đã xác nhận

Theo quyết định phạm vi đã chốt, **không tách trò chuyện 1-1 và nhóm chat thành hai biến thể riêng** (chúng là nhánh nội bộ theo `Conversation.type` trong cùng luồng gửi/thu hồi), và **luồng cập nhật mốc đọc phía người nhận (`POST /conversations/{id}/read`, `SC-M16-003` E2–E5) nằm ngoài phạm vi thiết kế biến thể riêng** (chỉ tham chiếu mốc đọc của người gửi trong cùng giao dịch gửi tin theo `FR-M16-07.11` và ngữ cảnh mở cuộc ở giai đoạn chung).

| Biến thể / phần | Tác nhân, điểm vào và kết quả nghiệp vụ | Khác biệt thiết kế làm lý do tách | Bao phủ SC / US | Tài liệu chi tiết & báo cáo |
|---|---|---|---|---|
| **M16_common** (giai đoạn dùng chung) | `ACT-002` / `ACT-012` / `ACT-014` (và `ACT-007` khi cờ tắt): mở `/messages` (`SCR-M16-01`), chọn cuộc trò chuyện `/messages/:id` (`SCR-M16-02`), tải 20 tin/trang theo cursor, xem danh tính người gửi theo trạng thái tài khoản, xem trạng thái đọc tin mới nhất và nhận luồng SSE. | Đường vào chung, màn hình `SCR-M16-01`/`SCR-M16-02`, khung client và cổng kiểm tra `RequestGateFilter` + `FeatureSwitchService(CHAT_ENABLED)` dùng chung cho cả hai lệnh. | `SC-M16-002`, `SC-M16-003` (mở & tải trang lịch sử), `UC-M16-002`, `UC-M16-003`, `UC-M16-018`, `UC-M16-007` | [M16_common/detail.md](detail.md) |
| **M16_send-message** (Gửi tin nhắn) | `ACT-012` (và `ACT-007` là thành viên khi cờ tắt): từ `SCR-M16-02` nhập văn bản (kèm emoji, tối đa 1.000 từ, không ảnh/tệp) và gửi vào cuộc 1-1 hoặc nhóm chat → lưu `Message`, đưa mốc đọc người gửi tới tin mới, sau commit đẩy SSE `chat.message`, `chat.read` và `notification.chat`. | Ghi mới `Message` + cập nhật `ConversationMember.lastReadMessage`; kiểm giới hạn tần suất từ DB 30 tin/60 giây theo `(senderId, conversationId)`; nhánh 1-1 chặn đối phương `DELETED` (cho phép `BANNED`/`DEACTIVATED`); điều phối xuyên module qua `workflow` (`ChatWorkflowService` → `chat` + `notification`). | `SC-M16-004` (M1–M2, E1–E16), `UC-M16-004`, `UC-M16-006` (sender), `UC-M16-007`, `UC-M16-018` | [analysis-design.md](../M16_send-message/analysis-design.md) · [detail.md](../M16_send-message/detail.md) · [report.md](../M16_send-message/report.md) |
| **M16_recall-message** (Thu hồi tin nhắn) | `ACT-012` (và `ACT-007` là thành viên khi cờ tắt): từ menu `"…"` trên tin nhắn của mình tại `SCR-M16-02` chọn `"Thu hồi"` trong hạn ≤ 300 giây → đặt `Message.isRecalled = true` (xóa mềm, giữ `content` gốc nhưng không trả ra API), sau commit đẩy SSE `chat.recalled`. | Cập nhật xóa mềm một lần trên `Message` tồn tại; kiểm quyền sở hữu `senderId` (Admin nhóm chat cũng không thu hồi được tin người khác) và hạn thực `≤ 300 giây` (không đóng băng khi cờ tắt); xử lý nội bộ trong `chat` (không qua `notification`), giữ tin mới nhất và receipt nguyên trạng. | `SC-M16-005` (M1–M2, E1–E11), `UC-M16-005`, `UC-M16-007`, `UC-M16-018` | [analysis-design.md](../M16_recall-message/analysis-design.md) · [detail.md](../M16_recall-message/detail.md) · [report.md](../M16_recall-message/report.md) |

### 1.2 Baseline nguồn và trạng thái phê duyệt

| Tài liệu nguồn | Đường dẫn tương đối từ repo root | Phiên bản / mốc | Trạng thái phê duyệt nguồn |
|---|---|---|---|
| FR-M16 | `docs/specs/fr/FR-M16.md` | 1.0 (2026-10-24) | Đã chốt |
| US-M16 | `docs/specs/us/US-M16.md` | revision skill 2.3 (2026-11-24) | Chờ duyệt (`approved_steps: -`) |
| SC-M16 | `docs/specs/scenarios/M16/SC-M16.md` | v1.5 (2026-11-29) | Đang soạn (6 GAP mở) |
| ARCH-001 | `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | v0.5 (2026-12-05) | Đã chốt (mục 2, 3, 9–13); một số mục đề xuất đang áp dụng |
| Downstream changes v0.5 | `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | 2026-12-05 | Danh mục thay đổi chờ cập nhật DB/CD/UI |
| CD-M16 | `.agents/.claude/system_analysis/output/data-model/cd/CD-M16.md` | 1.0 (front matter; bảng thân còn ghi nháp 0.1 — chờ đồng bộ) | Đã chốt (2026-11-20) |
| DB-M16 | `.agents/.claude/system_analysis/output/data-model/db/DB-M16.md` | 1.0 (2026-11-22) | Đã chốt (chờ migration chỉ mục `messages(conversation_id, sender_id, sent_at)`) |
| CD-M01 / CD-M02 / CD-M07 | `.agents/.claude/system_analysis/output/data-model/cd/CD-M01.md`, `CD-M02.md`, `CD-M07.md` | 1.0 | Đã chốt |
| UI Handoff | `docs/specs/design/screen-inventory.md` (1.1), `handoff/routes.md` (1.1), `handoff/UI-KIT.md`, `DESIGN.md` (1.3) | 2026-12-05 | Đã chốt |
| Artboard cục bộ | `docs/resources/design/canvas/giao-dien/project/SCR-M16-01--*.dc.html`, `SCR-M16-02--*.dc.html` | 2026-12-05 | Đã bàn giao |
| Mã nguồn nền FE | `source/frontend/src/shared/{api.ts,auth.ts,sse.ts,vi.json}`, `shared/ui/{ConversationItem,MessageBubble,CommentComposer}.tsx`, `features/chat/routes.tsx` | Hiện hành | Skeleton nền |

---

## 2. Hợp đồng dùng chung và các giai đoạn trước lệnh

### 2.1 Quy tắc dùng chung cho mọi điểm vào M16

1. **Cổng bảo mật và tài khoản (`RequestGateFilter` → `AccountGate`):**
   - Chạy trước phân quyền cho mọi endpoint `/api/v1/conversations/**`, `/api/v1/messages/**`:
     1. Kiểm `MAINTENANCE_MODE`: nếu đang bật và vai trò hiện tại ≠ `ADMIN` → `503 MAINTENANCE`.
     2. Xác thực JWT HS256: thiếu/sai → `401 UNAUTHENTICATED`; hết hạn → `401 TOKEN_EXPIRED` (FE tự gọi `refreshOnce()` một lần rồi gửi lại).
     3. Kiểm `sid` phiên (`login_sessions`) còn hiệu lực: đã thu hồi/hết hạn → `401 UNAUTHENTICATED`.
     4. Đọc vai trò hiện tại từ DB (`AccountGate.check(userId, sessionId, path)`) và cập nhật `SecurityContext`.
     5. Kiểm `GateDecision`: `BANNED` → `403 ACCOUNT_BANNED` (chặn toàn bộ Chat theo `FR-M16-03.03`, `BR-M16-22`); `ONBOARDING_REQUIRED` → `403 ONBOARDING_REQUIRED` kèm `step`; `POLICY_CONSENT_REQUIRED` → `403 POLICY_CONSENT_REQUIRED`; `INVALID_ACCOUNT` (`DEACTIVATED`/`DELETED`) → `401 UNAUTHENTICATED`.
2. **Cờ tính năng `CHAT_ENABLED` (`FeatureSwitchService.requireOn`):**
   - Chỉ đặt ở điểm vào của người dùng (controller của `chat` và `ChatWorkflowController`), **không** đặt ở `ChatQueryService.unreadConversationCount` (biểu tượng Tin nhắn của M07 vẫn hiển thị số cuộc chưa đọc theo `FR-M16-15.07`).
   - Nếu `CHAT_ENABLED = OFF` và `!currentUser.isAdmin()` → ném `BusinessException(CommonErrorCode.FEATURE_DISABLED, "Hệ thống đang bận, vui lòng thử lại sau")` → HTTP `403` (`FR-M16-15.01`, `FR-M16-15.04`, `BR-M16-23`).
   - `ADMIN` hệ thống đi qua cổng cờ nhưng **vẫn chịu đầy đủ** kiểm tra tư cách thành viên, quyền sở hữu tin, giới hạn tần suất và thời hạn thu hồi (`SC-M16-004 E12/E16`, `SC-M16-005 E9`).
3. **Phân biệt người ngoài cuộc và thành viên cũ:**
   - **Người ngoài cuộc** (không có bản ghi trong `conversation_members`, kể cả `MODERATOR`/`ADMIN` hệ thống) → `404 NOT_FOUND` để không lộ sự tồn tại của cuộc trò chuyện (`FR-M16-04.08`, `FR-M16-05.06`, `ARCH-001 §5.14`, `03-rerun-brief.md §3`).
   - **Thành viên cũ** (`status IN (LEFT, REMOVED)`) → được mở hộp thư và đọc lịch sử gửi **trước `leftAt`** (`sent_at < left_at`, `FR-M16-04.10`, `BR-M16-27`); mọi lệnh ghi (gửi tin, thu hồi tin) bị từ chối bằng `403 FORBIDDEN` (`SC-M16-004 E14`, `SC-M16-005 E11`).
4. **Che danh tính người gửi theo trạng thái tài khoản (`BR-M16-19`, `BR-M16-26`, `FR-M16-04.07/.11/.12`):**
   - `ACTIVE` hoặc `BANNED` → `displayName` thật, `avatarUrl` từ `Profile.avatar`, `senderState = "active"`.
   - `DEACTIVATED` → `displayName = "Tài khoản tạm thời vô hiệu hoá"`, `avatarUrl = null` (avatar mặc định), `senderState = "deactivated"`.
   - `DELETED` → `displayName = "[Người dùng đã xóa]"`, `avatarUrl = null`, `senderState = "deleted"`.
5. **Quy ước thời gian và che nội dung thu hồi:**
   - Mọi `Instant` lưu UTC, trả ISO-8601 UTC có hậu tố `Z` (`ARCH-001 §6.3`), FE định dạng theo múi giờ `Asia/Ho_Chi_Minh` (`DEC-127`).
   - Khi `Message.isRecalled == true`, backend **luôn** trả `content = null`, `recalled = true` cho mọi vai trò kể cả `MODERATOR`/`ADMIN` (`FR-M16-06.07`, `BR-M16-12`).

---

### 2.2 Giai đoạn chung S1 — Mở và tải thêm Hộp thư Chat (`SCR-M16-01`)

#### Truy vết phân tích (SC → màn hình → control → thao tác)

| Bước SC và kết quả quan sát | Màn hình / lớp biên | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M16-002 M1–M2` (Mở hộp thư từ biểu tượng Tin nhắn trên `AppHeader`, nhận tối đa 20 cuộc mới nhất trước; loại 1-1 rỗng; thành viên cũ chỉ xét tin `< leftAt`) | `SCR-M16-01` — `InboxScreen` (`MessagesPage`) | `out` danh sách cuộc trò chuyện (tên nhóm hoặc `displayName` + avatar đối phương, nội dung tin cuối / `"Tin nhắn đã bị thu hồi"`, thời điểm UTC+7, dấu chấm chưa đọc, biểu tượng tắt thông báo); `sub` chọn một cuộc trò chuyện | `C01 loadInbox(viewerId, cursor?)` → `CursorPage<ConversationSummary>` · Chủ sở hữu logic: `Conversation` (trả danh sách đối tượng `Conversation` kết hợp `ConversationMember` của người xem và `Message` cuối cùng được phép thấy). |
| `SC-M16-002 M3–M4` (Cuộn xuống cuối cột hộp thư tải thêm 20 cuộc kế tiếp cho tới hết) | `SCR-M16-01` — `InboxScreen` | `sub` sự kiện cuộn tới cuối danh sách hộp thư (`nextCursor != null`) | `C01 loadInbox(viewerId, nextCursor)` → `CursorPage<ConversationSummary>`. |
| `SC-M16-002 E1` (Không có cuộc hợp lệ hoặc chỉ có 1-1 rỗng) | `SCR-M16-01` — `InboxScreen` (`empty`) | `out` trạng thái rỗng `"Chưa có cuộc trò chuyện nào"`, gợi ý nhắn từ hồ sơ hoặc tạo nhóm, nút `"Tạo nhóm chat"` | `C01` trả `{ items: [], nextCursor: null }`. |
| `SC-M16-002 E2–E7` (BANNED → chặn; cờ tắt ≠ ADMIN → `"Hệ thống đang bận, vui lòng thử lại sau"`; Guest → yêu cầu đăng nhập; ADMIN cờ tắt → thành công) | `SCR-M16-01` (`error`) / `AppGate` (`SCR-SHARED-05`, `/login`) | `out` `ErrorState` `"Hệ thống đang bận, vui lòng thử lại sau"` + nút `"Thử lại"` (`sub`) | `C00 verifyChatAccess(currentUser)` → cho phép hoặc ném `ACCOUNT_BANNED` / `FEATURE_DISABLED` / `UNAUTHENTICATED`. |

#### Thiết kế tĩnh FE cho giai đoạn S1

| Control & trạng thái bàn giao FE | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn (kiểu, chủ sở hữu, nguồn, reset) | Request / hành động cục bộ | Kết quả / lỗi hiển thị |
|---|---|---|---|---|
| Hộp thư mặc định (`SCR-M16-01--default`) | `ConversationList` chứa nhiều `ConversationItem`, cuộn vô hạn qua `IntersectionObserver` | Hiển thị: `items: ConversationSummary[]`; ẩn: `nextCursor: string \| null` (chủ sở hữu: React Query `useInbox()` key `["chat","inbox"]`, reset khi đăng xuất/chuyển tài khoản); `activeConversationId: number \| null` (từ URL param `:id`). | `GET /api/v1/conversations?cursor=` qua `chatApi.getInbox(cursor)` → `apiFetch` | Hiển thị từng dòng `ConversationItem` (tên, avatar, snippet hoặc `"Tin nhắn đã bị thu hồi"`, giờ ngắn, `UnreadDot`, icon tắt thông báo). |
| Đang tải (`SCR-M16-01--loading`) | `Skeleton` + dòng `"Đang tải hộp thư…"` | Ẩn: `isPending: boolean`, `isFetchingNextPage: boolean` (từ `useInfiniteQuery`). | Chờ response | Khung giữ chỗ cột trái 340px (`inbox-w`). |
| Rỗng (`SCR-M16-01--empty`) | `EmptyState` + nút `Button` `"Tạo nhóm chat"` | Hiển thị khi `items.length === 0` sau khi tải xong. | Bấm `"Tạo nhóm chat"` mở `CreateGroupChatDialog` (`SCR-M16-03`). | Khung phải hiện `"Chọn một cuộc trò chuyện"`. |
| Lỗi / Cờ Chat tắt (`SCR-M16-01--error`) | `ErrorState` (`"Hệ thống đang bận, vui lòng thử lại sau"`, `"Chưa tải được hộp thư."`, nút `"Thử lại"`) | Ẩn: `error: ApiError \| null` (`meta.handledCodes: ['FEATURE_DISABLED', 'NETWORK_ERROR']` — xử lý tại màn hình theo `ARCH-001 §6.5`). | Bấm `"Thử lại"` gọi `refetch()` | Giữ nguyên biểu tượng Tin nhắn và lối vào (`FR-M16-15.02`, `.07`). |

#### Thiết kế tĩnh BE cho giai đoạn S1

| Thao tác | Package, lớp & phương thức triển khai | Tham số & kết quả có kiểu | Truy vấn repository, entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `C00` (cổng truy cập) | `vn.ishare.common.controller.RequestGateFilter#doFilterInternal`, `vn.ishare.common.service.impl.FeatureSwitchServiceImpl#requireOn` | `(HttpServletRequest, HttpServletResponse)`, `(ConfigSwitchName.CHAT_ENABLED, CurrentUser)` → `void` | `AccountGate.check(userId, sessionId, path)` (cache ngắn theo `userId`), `ConfigSwitchRepository` (cache bộ nhớ) | Không mở giao dịch ghi. Ném `401 UNAUTHENTICATED`/`TOKEN_EXPIRED`, `403 ACCOUNT_BANNED`/`FEATURE_DISABLED`, `503 MAINTENANCE`. |
| `C01` (tải hộp thư) | `vn.ishare.chat.controller.ConversationController#getInbox` → `vn.ishare.chat.service.impl.ConversationServiceImpl#inbox` | `(long userId, String cursor)` → `CursorPage<ConversationView>` | `ConversationMemberRepository` + `MessageRepository` (JPQL đọc trên `Conversation`, `ConversationMember`, `Message`, `User`, `Profile`; lọc loại DIRECT chưa có tin; với `LEFT`/`REMOVED` lọc `m.sentAt < cm.leftAt`; sắp giảm dần theo `(lastVisibleSentAt, conversation.id)`, trang 20) + `MuteService`? **Lưu ý ranh giới tầng:** `chat` (tầng 5) không gọi `notification` (tầng 7) → xem ghi chú mục 2.4! | `@Transactional(readOnly = true)`. Không ghi DB. Nếu cờ tắt (≠ ADMIN) → `403 FEATURE_DISABLED`; lỗi giữa lúc tải trang tiếp (`SC-M16-002 E4/E5`) giữ các dòng đã tải trên client. |

> **Lưu ý kiến trúc tầng cho trường `ConversationView.muted` (đề xuất kỹ thuật):** `ARCH-001 §5.14` ghi `GET /api/v1/conversations` trả kèm trường `muted` (từ `muted_conversations` do `notification` tầng 7 sở hữu), nhưng `ARCH-001 §5.2` chỉ cho `chat` (tầng 5) phụ thuộc `common` và `user`. Để không vi phạm ranh giới tầng, `GET /api/v1/conversations` và `GET /api/v1/conversations/{id}` hoặc: (a) được phục vụ qua `workflow.controller.ChatWorkflowController` (điều phối `ConversationService` + `MuteService.mutedConversationIds(userId)`), hoặc (b) FE đọc trạng thái mute từ endpoint riêng của `notification` nếu cần tách. Tài liệu này áp dụng phương án **(a) đọc qua `ChatQuery`/`ConversationController` với trường `muted` ghép tại `ChatWorkflowService` khi cần**, hoặc giữ `ConversationController` cho đọc thuần `chat` và khai báo interface đảo chiều/workflow ghép `muted` — ghi rõ trong danh mục phụ thuộc kiến trúc.

---

### 2.3 Giai đoạn chung S2 — Mở cuộc trò chuyện và tải lịch sử tin nhắn (`SCR-M16-02`)

#### Truy vết phân tích (SC → màn hình → control → thao tác)

| Bước SC và kết quả quan sát | Màn hình / lớp biên | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, đầu ra và chủ sở hữu |
|---|---|---|---|
| `SC-M16-003 M1–M2` (Mở cuộc trò chuyện từ hộp thư hoặc URL `/messages/:id`, nhận thông tin đầu cuộc và 20 tin mới nhất kèm trạng thái đọc tin mới nhất) | `SCR-M16-02` — `ConversationScreen` (`ConversationPage`) | `out` tiêu đề cuộc trò chuyện (tên nhóm + số thành viên, hoặc `displayName` + `@username` đối phương, hoặc dòng trạng thái đã rời/bị xóa kèm mốc `leftAt`); `out` danh sách tin nhắn (người gửi đã che theo trạng thái tài khoản, nội dung hoặc `"Tin nhắn đã bị thu hồi"`, giờ UTC+7, ngăn ngày, receipt ở tin mới nhất); `out` trạng thái đọc-chỉ (`readOnly`, `blockedReason`) | `C02 getConversation(viewerId, conversationId)` → `ConversationDetailView` (chủ sở hữu: `Conversation`); `C03 loadMessages(viewerId, conversationId, cursor?)` → `CursorPage<MessageView>` (chủ sở hữu: `Message`, kiểm tư cách qua `ConversationMember`). |
| `SC-M16-003 M3–M6` (Cuộn lên tới đầu danh sách tải thêm 20 tin cũ hơn cho tới tin đầu tiên) | `SCR-M16-02` — `ConversationScreen` | `sub` sự kiện cuộn tới đỉnh khung tin nhắn (`hasOlderPages`) | `C03 loadMessages(viewerId, conversationId, nextCursor)` → `CursorPage<MessageView>`. |
| `SC-M16-003 E13` (Thành viên cũ mở nhóm đã rời/bị xóa) | `SCR-M16-02` (`forbidden` / `removed`) | `out` phụ đề `"Bạn đã rời nhóm lúc …"` / `"Bạn bị xóa khỏi nhóm lúc …"`, lịch sử lọc `sentAt < leftAt`, thanh khóa thay ô soạn | `C02` trả `memberStatus = LEFT \| REMOVED`, `leftAt`, `readOnly = true`; `C03` chỉ trả tin có `sentAt < leftAt`. |
| `SC-M16-003 E14, E16–E18` (Guest; người ngoài cuộc kể cả `MODERATOR`/`ADMIN`) | `SCR-SHARED-04` (`not-found`) / `/login` | `out` `ErrorState` `"Nội dung không tồn tại"` | `C02`/`C03` ném `404 NOT_FOUND` (không lộ cuộc tồn tại). |

#### Thiết kế tĩnh FE cho giai đoạn S2

| Control & trạng thái bàn giao FE | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn | Request / hành động cục bộ | Kết quả / lỗi hiển thị |
|---|---|---|---|---|
| Khung cuộc trò chuyện (`SCR-M16-02--default`, `--banned`, `--senders`, `--empty`) | `PageLayout variant="chat"` chứa `ConversationList` (cột trái) + đầu cuộc + `MessageList` (`DateSeparator`, `MessageBubble`, `JumpToLatest`) + `MessageComposer` (`ChatComposer`) | Hiển thị: `conversation: ConversationDetailView`, `messages: MessageView[]`; ẩn: `conversationId: number` (URL `:id`), `isAtBottom: boolean` (mặc định `true`), `hasUnreadBelow: boolean` (hiện `JumpToLatest` `"Tin mới"` khi cuộn lên nhận SSE `chat.message`), `openMenuMessageId: number \| null`. | `GET /api/v1/conversations/{id}` + `GET /api/v1/conversations/{id}/messages?cursor=` (song song khi mở trang); lắng nghe `useSseEvent('chat.message' \| 'chat.recalled' \| 'chat.read')` | Hiển thị lịch sử 20 tin/lần (đảo chiều cũ→mới trên UI); `MessageBubble` tự áp `senderState` (`active`/`deleted`/`deactivated`) và `recalled`; `receipt` chỉ gắn vào tin mới nhất. |
| Chỉ đọc (`--deleted-account`, `--forbidden`, `--removed`) | `ChatComposer` nhận `blockedReason` (ẩn ô nhập, hiện dòng khóa) | Ẩn: `blockedReason: string \| null` suy từ `conversation.partnerStatus === 'DELETED'` (1-1) hoặc `conversation.memberStatus === 'LEFT' \| 'REMOVED'` (nhóm). | Không cho gửi/thu hồi | Đúng câu artboard: `"Tài khoản này đã bị xóa nên bạn không gửi tin được."`, `"Bạn đã rời nhóm chat này nên chỉ đọc được tin tới lúc rời."`, `"Admin nhóm chat đã xóa bạn khỏi nhóm nên bạn chỉ đọc được tin tới lúc đó."` |
| Không tìm thấy / người ngoài cuộc (`404 NOT_FOUND`) | `ErrorState` (`SCR-SHARED-04` `not-found`) | `error.code === 'NOT_FOUND'` | Hiển thị lỗi không lộ sự tồn tại | `"Nội dung không tồn tại"`. |
| Mất kết nối SSE và nối lại (`SseProvider.onReconnect`) | `SseProvider` | `opened: boolean`, backoff `1s → 30s` | `onReconnect` gọi `queryClient.invalidateQueries({ queryKey: ['chat'] })` | Đồng bộ lại hộp thư và lịch sử từ DB (`DEC-069`). |

#### Thiết kế tĩnh BE cho giai đoạn S2

| Thao tác | Package, lớp & phương thức triển khai | Tham số & kết quả có kiểu | Truy vấn repository, entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `C02` (mở chi tiết cuộc) | `vn.ishare.chat.controller.ConversationController#getConversation` → `ConversationServiceImpl#getDetail` | `(long viewerId, long conversationId)` → `ConversationDetailView` | `ConversationMemberRepository.findByConversationIdAndUserId(convId, viewerId)` + `ConversationRepository.findById(convId)` + đọc `User`/`Profile` đối phương (1-1) hoặc đếm thành viên `ACTIVE` (nhóm). | `@Transactional(readOnly = true)`. Không có `ConversationMember` → `404 NOT_FOUND`. Cờ tắt (≠ ADMIN) → `403 FEATURE_DISABLED`. |
| `C03` (tải lịch sử 20 tin) | `vn.ishare.chat.controller.MessageController#getMessages` → `MessageServiceImpl#history` | `(long viewerId, long conversationId, String cursor)` → `CursorPage<MessageView>` | `ConversationMemberRepository.findByConversationIdAndUserId` (kiểm tư cách; lấy `leftAt` nếu `LEFT`/`REMOVED`); `MessageRepository.findPageBeforeCursor(convId, cutoffOrNull, cursorSentAt, cursorId, PageRequest.of(0, 21))` (lấy `20 + 1` tính `nextCursor`); đọc `ConversationMember.lastReadMessage` của thành viên `ACTIVE` để dựng `receipt` cho tin mới nhất (trang đầu, chỉ thành viên hiện tại). | `@Transactional(readOnly = true)`. Không là thành viên hay thành viên cũ → `404 NOT_FOUND`. Cờ tắt (≠ ADMIN) → `403 FEATURE_DISABLED`. |

> **Ghi chú biên độ nhận mốc đọc (ngoài phạm vi biến thể riêng):** Khi thành viên `ACTIVE` mở cuộc có tin hoặc cuộn về cuối lúc cửa sổ đang hiển thị (`SC-M16-003 M2/E2–E5`), FE gọi `POST /api/v1/conversations/{id}/read { lastMessageId }` (`MessageController#markRead` → `MessageServiceImpl#markRead`) để tăng đơn điệu `last_read_message_id` và đẩy SSE `chat.read` sau commit. Theo `03-rerun-brief.md §3`, luồng đánh dấu đã đọc phía người nhận không tách thành biến thể riêng.

---

### 2.4 Giả định kỹ thuật và GAP dùng chung

| Mã GAP / nguồn | Nội dung chưa chốt trong FR/SC | Quyết định kỹ thuật áp dụng trong thiết kế |
|---|---|---|
| `GAP-SC-M16-001` (`NOTE-M16-01`) | Mất kết nối/gửi lại/replay, thứ tự tin trùng timestamp, thu hồi quyền hoặc đổi cờ khi SSE đang mở. | SSE là best-effort (`DEC-069`), reconnect kích hoạt refetch từ DB; mọi lệnh HTTP kiểm lại `RequestGateFilter` + `FeatureSwitchService`; phân trang dùng khóa `(sentAt, id)` ổn định khi trùng timestamp (**đề xuất thiết kế**); client không tự tạo hàng đợi offline tự động gửi bù (`FR-M16-15.05`). |
| `GAP-SC-M16-002` (`NOTE-M16-02`) | Nhóm chat mới tạo chưa có tin nhắn: vị trí sắp xếp, trích nội dung và thời điểm trong hộp thư (lưu ý `DB-M16` bảng `conversations` chưa có cột `created_at`). | Trạng thái rỗng toàn hộp thư dùng đúng artboard `SCR-M16-01--empty`. Với nhóm chat chưa có tin nhắn, tạm hiển thị `lastMessage = null`, `lastMessageAt = null` và xếp sau các cuộc đã có tin theo `conversation.id DESC` (**đề xuất thiết kế**, cần BA chốt nếu muốn thêm cột `conversations.created_at`). |
| `GAP-SC-M16-003` (`NOTE-M16-03`) | Cập nhật mốc đọc và hiển thị receipt cho thành viên cũ khi tin mới nhất toàn cuộc nằm sau `leftAt`. | Thành viên cũ chỉ nhận tin có `sent_at < left_at`, `readOnly = true`, không gọi `POST /read`, không nhận SSE mới sau khi rời/bị xóa, `receipt = null` trên lịch sử chỉ đọc để tránh lộ hoạt động sau cutoff. |
| `GAP-SC-M16-005` (`NOTE-M16-05`) | Hiển thị avatar của tài khoản `DEACTIVATED`/`DELETED` trong danh sách đã xem. | Áp dụng nhất quán quy tắc che danh tính M01/M02 (`BR-M16-26`): tài khoản `DELETED` dùng `[Người dùng đã xóa]` + avatar mặc định, `DEACTIVATED` dùng `Tài khoản tạm thời vô hiệu hoá` + avatar mặc định; giữ mở cho BA xác nhận thêm. |

---

## 3. Biểu đồ lớp phân tích chuẩn (dùng chung)

Biểu đồ lớp phân tích dưới đây mô tả các lớp biên logic, các thao tác dùng chung (`C00`–`C03`) cùng thao tác của hai biến thể (`S01` gửi tin nhắn, `R01` thu hồi tin nhắn) và các thực thể nghiệp vụ với bội số khớp `CD-M16`, `CD-M01`, `CD-M02`, `CD-M07` (không pha framework hay kiểu triển khai).

```mermaid
classDiagram
    class InboxScreen {
        <<boundary>>
        +conversations
        +emptyMessage
        +errorMessage
        +openInbox()
        +loadMoreConversations()
        +selectConversation()
    }

    class ConversationScreen {
        <<boundary>>
        +conversationHeader
        +messages
        +messageDraft
        +wordCount
        +blockedNotice
        +validationNotice
        +recallMenu
        +openConversation()
        +loadOlderMessages()
        +sendMessage()
        +recallMessage()
    }

    class MessagingControl {
        <<control>>
        +C00_verifyChatAccess()
        +C01_loadInbox()
        +C02_getConversation()
        +C03_loadMessages()
        +S01_sendMessage()
        +R01_recallMessage()
    }

    class Conversation {
        <<entity>>
        +id
        +type
        +name
        +isApprovalOn
        +inviteLink
    }

    class ConversationMember {
        <<entity>>
        +id
        +role
        +status
        +leftAt
        +isActive()
        +advanceLastRead()
    }

    class Message {
        <<entity>>
        +id
        +content
        +sentAt
        +isRecalled
        +validateContent()
        +recall()
    }

    class User {
        <<entity>>
        +id
        +username
        +displayName
        +role
        +status
    }

    class Profile {
        <<entity>>
        +id
        +avatar
    }

    class NotificationSetting {
        <<entity>>
        +id
        +isAllChatMuted
    }

    class MutedConversation {
        <<entity>>
        +id
    }

    InboxScreen ..> MessagingControl : triggers C01
    ConversationScreen ..> MessagingControl : triggers C02, C03, S01, R01
    InboxScreen ..> ConversationScreen : navigates
    MessagingControl ..> Conversation
    MessagingControl ..> ConversationMember
    MessagingControl ..> Message
    MessagingControl ..> User
    MessagingControl ..> Profile
    MessagingControl ..> NotificationSetting
    MessagingControl ..> MutedConversation

    Conversation "1" o-- "1..*" ConversationMember : R-M16-02 members
    User "1" -- "0..*" ConversationMember : R-M16-01 user
    Conversation "1" o-- "0..*" Message : R-M16-03 messages
    User "1" -- "0..*" Message : R-M16-04 sender
    Message "0..1" -- "0..*" ConversationMember : R-M16-05 lastReadMessage
    User "1" o-- "1" Profile : R-M02-01 profile
    User "1" o-- "0..1" NotificationSetting : R-M07-19 setting
    User "1" o-- "0..*" MutedConversation : R-M07-22 mutedConversations
    Conversation "1" -- "0..*" MutedConversation : R-M07-23 conversation
```

![Biểu đồ lớp phân tích chuẩn cho tính năng M16 Gửi và quản lý tin nhắn](diagrams/logical-analysis-classes.svg)

---

## 4. Biểu đồ lớp Client chuẩn (dùng chung)

Hai biến thể `M16_send-message` và `M16_recall-message` dùng chung cùng cặp màn hình `MessagesPage` (`SCR-M16-01`) và `ConversationPage` (`SCR-M16-02`), cùng tập component trình bày từ `shared/ui/` và cùng lớp truy cập `features/chat/api.ts` + `shared/api.ts` + `shared/sse.ts`.

```mermaid
classDiagram
    class MessagesPage {
        <<page>>
        -activeConversationId: number?
        -createGroupOpen: boolean
        +render(): ReactNode
        +handleRetryInbox(): void
    }

    class ConversationPage {
        <<page>>
        -conversationId: number
        -isAtBottom: boolean
        -hasUnreadBelow: boolean
        -openMenuMessageId: number?
        -recallingMessageId: number?
        -sendError: string?
        -retryAfterSeconds: number?
        -draftText: string
        +handleLoadOlder(): void
        +handleSendMessage(text: string): void
        +handleRecallMessage(messageId: number): void
        +handleJumpToLatest(): void
        +onSseChatMessage(event: MessageView): void
        +onSseChatRecalled(event: MessageRecalledEvent): void
        +onSseChatRead(event: ChatReadEvent): void
    }

    class ConversationList {
        <<component>>
        +items: ConversationSummary[]
        +activeId: number?
        +isLoading: boolean
        +error: ApiError?
        +hasNextPage: boolean
        +onLoadMore(): void
        +onRetry(): void
    }

    class ConversationItem {
        <<shared.ui>>
        +href: string
        +name: string
        +avatarUrl: string?
        +lastMessage: string?
        +lastRecalled: boolean
        +time: string?
        +unread: boolean
        +current: boolean
        +muted: boolean
    }

    class MessageListView {
        <<component>>
        +messages: MessageView[]
        +currentUserId: number
        +conversationType: ConversationType
        +isLoading: boolean
        +isFetchingOlder: boolean
        +hasUnreadBelow: boolean
        +openMenuMessageId: number?
        +recallingMessageId: number?
        +onLoadOlder(): void
        +onOpenMenu(messageId: number?): void
        +onRecall(messageId: number): void
        +onJumpToLatest(): void
    }

    class MessageBubble {
        <<shared.ui>>
        +text: string
        +time: string
        +mine: boolean
        +sender: ChatPerson
        +senderState: SenderState
        +showSender: boolean
        +recalled: boolean
        +receipt: ReceiptView?
        +menu: ReactNode
    }

    class MessageComposer {
        <<component>>
        +value: string
        +maxWords: number
        +wordCount: number
        +disabled: boolean
        +busy: boolean
        +blockedReason: string?
        +inlineError: string?
        +onChange(value: string): void
        +onSubmit(text: string): void
    }

    class ChatComposer {
        <<shared.ui>>
        +value: string
        +disabled: boolean
        +blockedReason: string?
        +onChange(value: string): void
        +onSend(text: string): void
    }

    class Menu {
        <<shared.ui>>
        +items: MenuItem[]
    }

    class chatApi {
        <<feature.api>>
        +getInbox(cursor?: string): Promise~InboxCursorPage~
        +getConversation(id: number): Promise~ConversationDetailView~
        +getMessages(id: number, cursor?: string): Promise~MessageCursorPage~
        +sendMessage(id: number, content: string): Promise~MessageView~
        +recall(messageId: number): Promise~MessageRecalledResponse~
        +useInbox()
        +useConversation(id: number)
        +useMessages(id: number)
        +useSendMessageMutation(id: number)
        +useRecallMessageMutation(id: number)
    }

    class apiFetch {
        <<shared.api>>
        +apiFetch~T~(path: string, options: RequestOptions): Promise~T~
        +onGlobalError(listener: GlobalErrorListener): Unsubscribe
    }

    class authStore {
        <<shared.auth>>
        +getToken(): string?
        +refreshOnce(): Promise~boolean~
        +useSession(): SessionSnapshot
    }

    class SseProvider {
        <<shared.sse>>
        +useSseEvent~T~(name: SseEventName, handler: SseHandler): void
    }

    class AppGate {
        <<app>>
        +handleGlobalError(error: ApiError): void
    }

    MessagesPage *-- ConversationList
    ConversationPage *-- ConversationList
    ConversationPage *-- MessageListView
    ConversationPage *-- MessageComposer
    ConversationList *-- ConversationItem
    MessageListView *-- MessageBubble
    MessageListView *-- Menu
    MessageComposer *-- ChatComposer
    MessagesPage ..> chatApi
    ConversationPage ..> chatApi
    ConversationPage ..> SseProvider
    chatApi ..> apiFetch
    apiFetch ..> authStore
    apiFetch ..> AppGate : unhandled global codes
```

![Biểu đồ lớp Client chuẩn cho M16 Gửi và quản lý tin nhắn](diagrams/client-classes.svg)

---

## 5. Sơ đồ tuần tự dùng chung — Mở hộp thư và cuộc trò chuyện

### 5.1 Phía Client (Mở hộp thư & mở cuộc trò chuyện)

```mermaid
sequenceDiagram
    autonumber
    actor U as Thành viên / Người dùng
    participant MsgPage as MessagesPage / ConversationPage
    participant ConvoList as ConversationList
    participant MsgList as MessageListView
    participant ChatApi as chatApi
    participant Api as apiFetch
    participant Auth as authStore
    participant AppGate as AppGate
    participant Server as Server

    U->>MsgPage: Mở /messages từ biểu tượng Tin nhắn
    MsgPage->>ChatApi: useInbox() → getInbox(undefined)
    ChatApi->>Api: apiFetch("/conversations", { method: "GET" })
    Api->>Server: GET /api/v1/conversations (Bearer JWT)
    alt 401 TOKEN_EXPIRED
        Server-->>Api: 401 { code: "TOKEN_EXPIRED" }
        Api->>Auth: refreshOnce()
        Auth-->>Api: true (token mới)
        Api->>Server: GET /api/v1/conversations (Bearer JWT mới)
    end
    alt 200 OK (hộp thư hợp lệ hoặc rỗng)
        Server-->>Api: 200 CursorPage~ConversationSummary~
        Api-->>ChatApi: CursorPage~ConversationSummary~
        ChatApi-->>ConvoList: render items (hoặc EmptyState nếu rỗng)
    else 403 FEATURE_DISABLED (cờ Chat tắt, không phải ADMIN)
        Server-->>Api: 403 { code: "FEATURE_DISABLED", detail: "Hệ thống đang bận, vui lòng thử lại sau" }
        Api-->>ChatApi: throw ApiError
        ChatApi-->>ConvoList: hiển thị ErrorState "Hệ thống đang bận, vui lòng thử lại sau" + Thử lại
    else 403 ACCOUNT_BANNED / 503 MAINTENANCE / 401 UNAUTHENTICATED
        Server-->>Api: 403 / 503 / 401 ProblemDetail
        Api-->>AppGate: chuyển mã toàn cục chưa được màn hình xử lý
        AppGate-->>U: điều hướng /banned, trang bảo trì hoặc /login
    end

    U->>ConvoList: Chọn cuộc trò chuyện id
    ConvoList->>MsgPage: navigate("/messages/" + id)
    MsgPage->>ChatApi: useConversation(id) + useMessages(id)
    ChatApi->>Api: apiFetch("/conversations/" + id) + apiFetch("/conversations/" + id + "/messages")
    Api->>Server: GET /api/v1/conversations/{id} & GET /api/v1/conversations/{id}/messages
    alt 200 OK (thành viên hiện tại hoặc thành viên cũ)
        Server-->>Api: 200 ConversationDetailView + CursorPage~MessageView~
        Api-->>ChatApi: chi tiết cuộc + 20 tin mới nhất
        ChatApi-->>MsgList: hiển thị lịch sử, áp blockedReason nếu readOnly hoặc 1-1 DELETED
        Note over MsgPage,MsgList: Thành viên hiện tại mở cuộc có tin sẽ gọi thêm POST /conversations/{id}/read (ngoài phạm vi biến thể)
    else 404 NOT_FOUND (người ngoài cuộc hoặc cuộc không tồn tại)
        Server-->>Api: 404 { code: "NOT_FOUND" }
        Api-->>ChatApi: throw ApiError
        ChatApi-->>MsgPage: hiển thị ErrorState "Nội dung không tồn tại"
    end
```

![Sơ đồ tuần tự Client — Mở hộp thư và mở cuộc trò chuyện](diagrams/open-conversation-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình hộp thư Chat:** Người dùng hoặc thành viên bấm biểu tượng Tin nhắn trên `AppHeader` để điều hướng tới `/messages` (`MessagesPage` / `ConversationPage`, `SCR-M16-01`).
2. **Kích hoạt phép đọc hộp thư:** Trang giao diện gọi hook `chatApi.useInbox()`, từ đó gọi `getInbox(undefined)` để nạp trang đầu tiên (tối đa 20 cuộc trò chuyện mới nhất) mà chưa cần cursor.
3. **Ủy thác lớp gọi HTTP dùng chung:** `chatApi` chuyển yêu cầu `GET /conversations` xuống `apiFetch` (tầng tập trung gắn header xác thực, giải mã JSON và phân loại lỗi toàn cục).
4. **Gửi yêu cầu tải hộp thư tới máy chủ:** `apiFetch` đính kèm `Authorization: Bearer <accessToken>` và gửi `GET /api/v1/conversations` sang `Server`.
5. *(Nhánh `401 TOKEN_EXPIRED`)* Nếu access token vừa hết hạn 1 giờ, `Server` từ chối yêu cầu với `401` kèm mã `code: "TOKEN_EXPIRED"` để báo hiệu phiên vẫn có thể làm mới.
6. *(Nhánh `401 TOKEN_EXPIRED`)* `apiFetch` tự động gọi `authStore.refreshOnce()` (khóa bằng `navigator.locks` để nhiều tab không xoay vòng trùng refresh cookie) nhằm xin access token mới.
7. *(Nhánh `401 TOKEN_EXPIRED`)* `authStore` làm mới phiên thành công, cập nhật token trong bộ nhớ và trả `true` về cho `apiFetch`.
8. *(Nhánh `401 TOKEN_EXPIRED`)* `apiFetch` tự động phát lại đúng yêu cầu `GET /api/v1/conversations` với Bearer JWT mới một cách trong suốt với người dùng.
9. *(Nhánh `200 OK`)* `Server` trả `200 OK` kèm JSON `CursorPage<ConversationSummary>` chứa tối đa 20 cuộc trò chuyện hợp lệ (đã lọc bỏ 1-1 rỗng và áp mốc `leftAt` cho thành viên cũ) cùng `nextCursor` (nếu còn trang tiếp).
10. *(Nhánh `200 OK`)* `apiFetch` giải mã JSON thành đối tượng `CursorPage<ConversationSummary>` trả về cho `chatApi`.
11. *(Nhánh `200 OK`)* `chatApi` lưu cache React Query (`["chat","inbox"]`) và trả dữ liệu cho `ConversationList` để render các dòng `ConversationItem` (hoặc hiển thị `EmptyState` `"Chưa có cuộc trò chuyện nào"` kèm nút `"Tạo nhóm chat"` nếu danh sách rỗng).
12. *(Nhánh `403 FEATURE_DISABLED`)* Nếu cờ `CHAT_ENABLED = OFF` và người gọi không phải `ADMIN` hệ thống, `Server` trả `403` dạng RFC 9457 kèm `code: "FEATURE_DISABLED"` và thông điệp `"Hệ thống đang bận, vui lòng thử lại sau"`.
13. *(Nhánh `403 FEATURE_DISABLED`)* `apiFetch` chuyển payload lỗi thành ngoại lệ `ApiError` (được màn hình đánh dấu trong `meta.handledCodes` để tự xử lý cục bộ) và ném lên `chatApi`.
14. *(Nhánh `403 FEATURE_DISABLED`)* `chatApi` trả trạng thái lỗi về `ConversationList` để hiển thị `ErrorState` `"Hệ thống đang bận, vui lòng thử lại sau"` cùng nút `"Thử lại"`, vẫn giữ nguyên lối vào hộp thư (`FR-M16-15.02`).
15. *(Nhánh lỗi toàn cục `403 ACCOUNT_BANNED` / `503 MAINTENANCE` / `401 UNAUTHENTICATED`)* Khi tài khoản bị khóa, hệ thống đang bảo trì hoặc phiên đăng nhập đã hết hiệu lực/thu hồi, `Server` trả `ProblemDetail` tương ứng.
16. *(Nhánh lỗi toàn cục)* `apiFetch` nhận diện đây là mã lỗi toàn cục không được màn hình xử lý cục bộ nên chuyển tiếp sang `AppGate`.
17. *(Nhánh lỗi toàn cục)* `AppGate` điều hướng người dùng sang trang khóa tài khoản `/banned` (`SCR-SHARED-05`), trang bảo trì hoặc trang đăng nhập `/login`.
18. **Chọn một cuộc trò chuyện trong hộp thư:** Người dùng bấm vào một dòng cuộc trò chuyện có mã `id` trên `ConversationList`.
19. **Điều hướng sang màn hình cuộc trò chuyện:** `ConversationList` gọi `navigate("/messages/" + id)` để kích hoạt `ConversationPage` (`SCR-M16-02`) gắn URL param `:id`.
20. **Gọi song song dữ liệu đầu cuộc và lịch sử tin nhắn:** `ConversationPage` đồng thời gọi `chatApi.useConversation(id)` (đọc tiêu đề, tư cách thành viên, trạng thái đối phương) và `chatApi.useMessages(id)` (đọc 20 tin mới nhất theo cursor).
21. **Chuyển cặp yêu cầu đọc xuống `apiFetch`:** `chatApi` gọi song song `apiFetch("/conversations/" + id)` và `apiFetch("/conversations/" + id + "/messages")` nhằm giảm độ trễ mở cuộc trò chuyện.
22. **Gửi hai yêu cầu HTTP tới máy chủ:** `apiFetch` gửi `GET /api/v1/conversations/{id}` và `GET /api/v1/conversations/{id}/messages` kèm Bearer JWT lên `Server`.
23. *(Nhánh `200 OK`)* Khi người xem là thành viên `ACTIVE` hoặc thành viên cũ (`LEFT`/`REMOVED`), `Server` trả `200 OK` gồm `ConversationDetailView` (thông tin đầu cuộc, cờ `readOnly`, `memberStatus`, `partnerStatus`) và `CursorPage<MessageView>` (20 tin gần nhất đã che nội dung thu hồi và che danh tính tài khoản `DELETED`/`DEACTIVATED`).
24. *(Nhánh `200 OK`)* `apiFetch` giải mã JSON chi tiết cuộc trò chuyện và trang 20 tin nhắn mới nhất trả về cho `chatApi`.
25. *(Nhánh `200 OK`)* `chatApi` cấp dữ liệu cho `MessageListView` để dựng danh sách bong bóng tin theo thứ tự cũ → mới kèm ngăn ngày và trạng thái đọc trên tin mới nhất; nếu cuộc ở chế độ `readOnly` (thành viên cũ) hoặc 1-1 với tài khoản `DELETED`, giao diện áp `blockedReason` thay cho ô soạn. *(Ghi chú: với thành viên `ACTIVE` mở cuộc có tin, FE gọi thêm `POST /conversations/{id}/read` để cập nhật mốc đọc phía người nhận — nằm ngoài phạm vi biến thể riêng.)*
26. *(Nhánh `404 NOT_FOUND`)* Nếu cuộc trò chuyện không tồn tại hoặc người xem là người ngoài cuộc (kể cả `MODERATOR`/`ADMIN` hệ thống), `Server` trả `404` kèm `code: "NOT_FOUND"` để không lộ sự tồn tại của cuộc trò chuyện.
27. *(Nhánh `404 NOT_FOUND`)* `apiFetch` ném `ApiError(NOT_FOUND)` lên `chatApi`.
28. *(Nhánh `404 NOT_FOUND`)* `chatApi` chuyển trạng thái lỗi về `ConversationPage` để hiển thị màn hình `ErrorState` `"Nội dung không tồn tại"` (`SCR-SHARED-04`).

<!-- sequence-steps:authored:end -->

### 5.2 Phía Server (Đọc hộp thư, chi tiết cuộc và lịch sử tin nhắn)

```mermaid
sequenceDiagram
    autonumber
    participant Filter as RequestGateFilter
    participant Gate as AccountGate
    participant ConvCtrl as ConversationController
    participant MsgCtrl as MessageController
    participant Switch as FeatureSwitchService
    participant ConvSvc as ConversationServiceImpl
    participant MsgSvc as MessageServiceImpl
    participant MemberRepo as ConversationMemberRepository
    participant MsgRepo as MessageRepository

    Note over Filter,MsgRepo: Giai đoạn S1 — GET /api/v1/conversations?cursor=
    Filter->>Gate: check(userId, sessionId, "/api/v1/conversations")
    Gate-->>Filter: GateResult(ALLOW, currentRole)
    Filter->>ConvCtrl: getInbox(currentUser, cursor)
    ConvCtrl->>Switch: requireOn(CHAT_ENABLED, currentUser)
    alt Cờ tắt và !currentUser.isAdmin()
        Switch-->>ConvCtrl: throw BusinessException(FEATURE_DISABLED)
        Note over ConvCtrl: @RestControllerAdvice ApiExceptionHandler ánh xạ thành 403 ProblemDetail
    else Cờ bật hoặc ADMIN
        ConvCtrl->>ConvSvc: inbox(currentUser.id(), cursor)
        ConvSvc->>MemberRepo: findInboxPage(userId, cursorPos, 21)
        MemberRepo-->>ConvSvc: danh sách cuộc hợp lệ (loại 1-1 rỗng, lọc sentAt < leftAt cho cựu)
        ConvSvc-->>ConvCtrl: CursorPage~ConversationView~
    end

    Note over Filter,MsgRepo: Giai đoạn S2 — GET /api/v1/conversations/{id}/messages?cursor=
    Filter->>Gate: check(userId, sessionId, "/api/v1/conversations/{id}/messages")
    Gate-->>Filter: GateResult(ALLOW, currentRole)
    Filter->>MsgCtrl: getMessages(currentUser, conversationId, cursor)
    MsgCtrl->>Switch: requireOn(CHAT_ENABLED, currentUser)
    MsgCtrl->>MsgSvc: history(currentUser.id(), conversationId, cursor)
    MsgSvc->>MemberRepo: findByConversationIdAndUserId(conversationId, viewerId)
    alt Không có bản ghi thành viên (người ngoài cuộc, kể cả MOD/ADMIN)
        MemberRepo-->>MsgSvc: Optional.empty()
        MsgSvc-->>MsgCtrl: throw BusinessException(NOT_FOUND)
        Note over MsgCtrl: ApiExceptionHandler trả 404 NOT_FOUND (không lộ sự tồn tại)
    else Thành viên ACTIVE hoặc cựu thành viên (LEFT / REMOVED)
        MemberRepo-->>MsgSvc: ConversationMember (managed)
        Note over MsgSvc: Nếu status != ACTIVE đặt cutoff = member.getLeftAt(), ngược lại cutoff = null
        MsgSvc->>MsgRepo: findHistoryPage(conversationId, cutoff, cursorPos, 21)
        MsgRepo-->>MsgSvc: List~MessageRow~ (kèm sender status/displayName/avatar)
        MsgSvc-->>MsgCtrl: CursorPage~MessageView~ (che content nếu recalled, che danh tính DELETED/DEACTIVATED, gắn receipt tin cuối)
    end
```

![Sơ đồ tuần tự Server — Mở hộp thư và tải lịch sử tin nhắn](diagrams/open-conversation-server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Kiểm tra cổng tài khoản cho yêu cầu tải hộp thư (Giai đoạn S1 — `GET /api/v1/conversations?cursor=`):** `RequestGateFilter` giải mã JWT lấy `userId`, `sessionId` rồi gọi `AccountGate.check(userId, sessionId, "/api/v1/conversations")` để kiểm bảo trì, hiệu lực phiên `sid`, trạng thái tài khoản (`BANNED`/`DEACTIVATED`/`DELETED`) và nạp vai trò hiện hành từ DB.
2. **Xác nhận quyền qua cổng:** `AccountGate` trả `GateResult(ALLOW, currentRole)` để `RequestGateFilter` gắn `CurrentUser` vào `SecurityContext` và cho phép request đi tới controller.
3. **Chuyển yêu cầu vào `ConversationController`:** `RequestGateFilter` chuyển request tới `ConversationController.getInbox(currentUser, cursor)`.
4. **Kiểm tra công tắc tính năng `CHAT_ENABLED`:** `ConversationController` gọi `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)` để kiểm tra tính năng Chat đang bật hay không (miễn chặn với `ADMIN` hệ thống).
5. *(Nhánh cờ `CHAT_ENABLED` tắt và không phải `ADMIN`)* `FeatureSwitchService` ném `BusinessException(FEATURE_DISABLED)` kèm thông điệp `"Hệ thống đang bận, vui lòng thử lại sau"`; ngoại lệ thoát ra ngoài và được `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ thành HTTP `403` `application/problem+json` mà không truy vấn bảng `chat`.
6. *(Nhánh cờ bật hoặc `ADMIN`)* `ConversationController` gọi `ConversationServiceImpl.inbox(currentUser.id(), cursor)` (mở giao dịch chỉ đọc `@Transactional(readOnly = true)`).
7. **Truy vấn trang hộp thư theo cursor:** `ConversationServiceImpl` giải mã `cursor` thành vị trí `cursorPos` rồi gọi `ConversationMemberRepository.findInboxPage(userId, cursorPos, 21)` (lấy dư 1 dòng `20 + 1` để biết còn trang sau hay không mà không cần chạy `COUNT(*)`).
8. **Nhận danh sách cuộc trò chuyện hợp lệ:** `ConversationMemberRepository` trả về tối đa 21 cuộc trò chuyện đã lọc bỏ cuộc 1-1 chưa có tin nhắn, áp mốc cắt `sentAt < leftAt` cho các nhóm mà người xem là thành viên cũ (`LEFT`/`REMOVED`), sắp giảm dần theo thời điểm tin mới nhất được thấy và `conversation.id`.
9. **Đóng gói và trả `CursorPage<ConversationView>`:** `ConversationServiceImpl` tách tối đa 20 mục, dựng `nextCursor` từ mục cuối nếu còn dư, đóng gói các đối tượng `ConversationView` (che nội dung tin cuối nếu `recalled = true`, che danh tính đối phương `DELETED`/`DEACTIVATED`) và trả về `ConversationController` để phản hồi `200 OK`.
10. **Kiểm tra cổng tài khoản cho yêu cầu đọc lịch sử tin nhắn (Giai đoạn S2 — `GET /api/v1/conversations/{id}/messages?cursor=`):** Khi người dùng mở một cuộc trò chuyện, `RequestGateFilter` tiếp tục gọi `AccountGate.check(userId, sessionId, "/api/v1/conversations/{id}/messages")` xác thực phiên và trạng thái tài khoản mới nhất.
11. **Xác nhận quyền qua cổng:** `AccountGate` trả `GateResult(ALLOW, currentRole)` cho phép đi tiếp.
12. **Chuyển yêu cầu vào `MessageController`:** `RequestGateFilter` chuyển request vào `MessageController.getMessages(currentUser, conversationId, cursor)`.
13. **Kiểm tra công tắc `CHAT_ENABLED`:** `MessageController` gọi `FeatureSwitchService.requireOn(CHAT_ENABLED, currentUser)` (chặn người dùng không phải `ADMIN` khi cờ Chat đang tắt).
14. **Gọi tầng nghiệp vụ đọc lịch sử tin nhắn:** `MessageController` gọi `MessageServiceImpl.history(currentUser.id(), conversationId, cursor)` bên trong `@Transactional(readOnly = true)`.
15. **Kiểm tra tư cách thành viên của người xem:** `MessageServiceImpl` gọi `ConversationMemberRepository.findByConversationIdAndUserId(conversationId, viewerId)` để xác định người gọi là thành viên hiện tại, thành viên cũ hay người ngoài cuộc.
16. *(Nhánh người ngoài cuộc, kể cả `MODERATOR`/`ADMIN` hệ thống)* `ConversationMemberRepository` trả `Optional.empty()` vì người gọi không có bản ghi nào trong `conversation_members` của cuộc này.
17. *(Nhánh người ngoài cuộc)* `MessageServiceImpl` ném `BusinessException(NOT_FOUND)` thoát ra khỏi controller; `ApiExceptionHandler` ánh xạ thành `404 NOT_FOUND` nhằm không lộ sự tồn tại của cuộc trò chuyện.
18. *(Nhánh thành viên `ACTIVE` hoặc thành viên cũ `LEFT`/`REMOVED`)* `ConversationMemberRepository` trả entity `ConversationMember` managed; `MessageServiceImpl` kiểm tra trạng thái thành viên: nếu `status != ACTIVE` thì đặt mốc cắt `cutoff = member.getLeftAt()`, ngược lại đặt `cutoff = null`.
19. **Truy vấn trang lịch sử 20 tin nhắn theo keyset cursor:** `MessageServiceImpl` gọi `MessageRepository.findHistoryPage(conversationId, cutoff, cursorPos, 21)` lọc theo khóa ổn định `(sentAt, id)` (và `sentAt < cutoff` đối với thành viên cũ) để lấy `20 + 1` dòng tin.
20. **Nhận các dòng dữ liệu `MessageRow`:** `MessageRepository` trả về `List<MessageRow>` gồm trường của `Message` ghép thông tin chỉ đọc từ `User` (`status`, `displayName`) và `Profile` (`avatar`) của người gửi.
21. **Che dữ liệu nhạy cảm, gắn receipt và trả `CursorPage<MessageView>`:** `MessageServiceImpl` chuyển từng `MessageRow` thành `MessageView` — luôn đặt `content = null` nếu `isRecalled == true` (với mọi vai trò kể cả `MODERATOR`/`ADMIN`), thay tên/avatar người gửi khi tài khoản `DELETED`/`DEACTIVATED`, gắn trạng thái đọc `receipt` cho tin mới nhất ở trang đầu (chỉ với thành viên `ACTIVE`), tính `nextCursor` và trả `CursorPage<MessageView>` về `MessageController`.

<!-- sequence-steps:authored:end -->
