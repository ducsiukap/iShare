<!-- [Vietnamese Doc] Phân tích và thiết kế biến thể M08_post-report — Xử lý báo cáo vi phạm đối với Bài viết. -->

# Phân tích & Thiết kế: M08 — Xử lý báo cáo vi phạm (Biến thể Bài viết)

Tài liệu này phân tích và thiết kế biến thể **xử lý báo cáo đối với Bài viết (`targetType = POST`)** trong tính năng **M08 — Xử lý báo cáo vi phạm**. Toàn bộ giai đoạn dùng chung gồm xem hàng chờ (`S1`), mở điều tra (`S2`), nhận xử lý (`S3`), khung hộp thoại biện pháp (`S4`), kết luận vụ (`S5`), hợp đồng lỗi RFC 9457 và danh mục nguồn/phê duyệt được chuẩn hóa tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phân tích

### 1.1 Luồng màn hình, bước tương tác và lớp biên

| Giai đoạn / Bước SC | Màn hình / hộp thoại | Lớp biên logic | Trạng thái trước → sau |
|---|---|---|---|
| **S1 — Mở hàng chờ lọc Bài viết** (`SC-M08-002 M1–M2`, `E2`, `E4–E10`) | `SCR-M08-02` (`/mod/reports`) | `ReportQueueScreen` | Xem toàn bộ hàng chờ hoặc lọc `Đối tượng = Bài viết`, `Nguồn = Người dùng / AI gắn cờ` → bảng cập nhật vụ `POST` đang `OPEN` (xem chi tiết tại [M08_common §3.1](../M08_common/detail.md#31-giai-đoạn-s1--xem-hàng-chờ-vụ-báo-cáo-sc-m08-002-m1m2-e2-e4e10)). |
| **S2 — Mở điều tra vụ Bài viết** (`SC-M08-002 M3–M4`, `E1`, `E3–E5`) | `SCR-M08-03` (`/mod/reports/:id`) | `ReportCaseDetailScreen` | Mở vụ `POST`: xem đầy đủ bài gốc (kể cả đã xóa/tự ẩn/xóa hẳn theo bản lưu, hoặc danh tính thật tác giả ẩn danh / `DEACTIVATED`), danh sách báo cáo + ảnh bằng chứng, lịch sử vụ bài/tác giả, thông tin chế tài tác giả, chỉ số tập trung 90 ngày. Nếu người khác đang giữ → chế độ **chỉ đọc** (`held-by-other`), không gia hạn mốc giữ. |
| **S3 — Nhận xử lý vụ** (`SC-M08-003`) | `SCR-M08-03` (`pending` / `released`) | `ReportCaseDetailScreen` | `UNHELD` → `HELD_BY_ME` (`default` hoặc `flagged` nếu bài đang `FLAGGED`). Không ghi `ModerationLog`. |
| **S4a — Ẩn bài viết** (`SC-M08-004 M4`, `E6`, `E13`, `E16`; `SC-M08-007 M1–M2`, `E2–E8`) | `SCR-M08-03` → `SCR-M08-04` (ẩn nội dung) | `ReportCaseDetailScreen` → `CaseActionDialog` | Bài đang `PUBLISHED` (`NORMAL` hoặc `FLAGGED`) → `modState = HIDDEN`, trừ `2` điểm/upvote của tác giả (nếu bài còn điểm chưa trừ), đánh dấu `pointsDeducted = true`, ghi audit; vụ vẫn `OPEN` để Mod/Admin áp thêm cảnh cáo/ban hoặc kết luận. |
| **S4b — Xét bài bị AI gắn cờ** (`SC-M08-006 M1–M2`, `E1`, `E6–E10`) | `SCR-M08-03` (`flagged`) → `SCR-M08-04` | `ReportCaseDetailScreen` → `CaseActionDialog` | Bài đang `modState = FLAGGED` (`PUBLISHED`): chọn **Giữ bài (gỡ cờ)** → `modState = NORMAL`, không trừ điểm; hoặc **Ẩn bài** → chuyển `modState = HIDDEN`, trừ `2` điểm/upvote (nếu chưa trừ), ghi audit; nếu tác giả đang `HEAVY` và quy trình xác nhận vi phạm kích hoạt yêu cầu ban → đánh dấu `isBanRequest = true` *(chi tiết lệch SC–ARCH tại §2.4)*. |
| **S4c — Chế tài tác giả hoặc người báo cáo ác ý trong vụ Bài viết** (`SC-M08-004 M4`, `E8–E10`; `SC-M08-008`, `SC-M08-010`) | `SCR-M08-03` → `SCR-M08-04` | `ReportCaseDetailScreen` → `CaseActionDialog` | Tùy chọn áp thêm `Cảnh cáo tác giả`, `Ban tác giả` hoặc `Cảnh cáo người báo cáo ác ý` trong cùng vụ `OPEN`. Luồng chế tài tài khoản tái sử dụng hợp đồng của [M08_user-report](../M08_user-report/detail.md). |
| **S5 — Kết luận vụ Bài viết** (`SC-M08-004 M5–M6`, `SC-M08-005 M1–M2, E3`) | `SCR-M08-03` → `SCR-M08-04--conclude` | `ReportCaseDetailScreen` → `CaseActionDialog` | `OPEN → RESOLVED` (`ACTION_TAKEN` hoặc `DISMISSED`). Gửi `REPORT_RESULT` chung cho người báo cáo là người dùng; nếu `ACTION_TAKEN` gửi `POST_HIDDEN` / chi tiết chế tài cho tác giả kèm **đường dẫn khiếu nại (`appealLink`, M09)** theo `BR-M08-13` (xem [M08_common §3.5](../M08_common/detail.md#35-giai-đoạn-s5--kết-luận-vụ-báo-cáo-sc-m08-004-m5m6-e4-e5-e15-e19-e20-e26-sc-m08-005)). |

### 1.2 Bảng thành phần giao diện (`in` / `out` / `sub`)

Các control dùng chung của hàng chờ (`SCR-M08-02`), thanh giữ vụ, bảng báo cáo, ảnh bằng chứng, thanh bên điều tra và hộp thoại kết luận nằm ở [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Bảng dưới liệt kê phần đặc thù cho biến thể **Bài viết**:

| Màn hình / Hộp thoại | Thành phần / Control | Vai trò | Mô tả dữ liệu và quy tắc hiển thị |
|---|---|---|---|
| `SCR-M08-03` (khu vực `targetCard`) | `postTitleAndBody` | `out` | Tiêu đề, nội dung đầy đủ, ảnh/mã nguồn đính kèm, chủ đề, trạng thái bài (`PUBLISHED / DELETED / PURGED`, `modState`: `NORMAL / FLAGGED / HIDDEN`), điểm upvote. Nếu tác giả ẩn danh → hiện kèm danh tính thật + nhãn `"Đăng ẩn danh"` (`SCR-M08-03--target-anonymous`); nếu bài đã xóa/tự ẩn/xóa hẳn → hiện bản lưu kèm `InlineAlert` (`SCR-M08-03--deleted`). |
| `SCR-M08-03` (khu vực `CaseActionPanel` — vụ thường) | `hidePostBtn` | `sub` | Nút `"Ẩn bài"`. Hiện khi vụ ở trạng thái `HELD_BY_ME` và `post.modState != HIDDEN` và bài chưa `PURGED` (hoặc disable khi đã ẩn trong vụ kèm trạng thái `Đã áp dụng: Ẩn bài`). |
| `SCR-M08-03` (khu vực `CaseActionPanel` — vụ AI gắn cờ `SCR-M08-03--flagged`) | `keepFlaggedPostBtn`, `hideFlaggedPostBtn` | `sub` | Hai nút xét cờ AI: `"Giữ bài (gỡ cờ)"` và `"Ẩn bài"` khi `post.modState == FLAGGED` và vụ đang `HELD_BY_ME`. *(Ghi nhận sai lệch artboard `SCR-M08-03--flagged` ở §2.1.)* |
| `SCR-M08-03` (khu vực `CaseActionPanel` — chế tài kèm theo) | `warnAuthorBtn`, `banAuthorBtn`, `warnMaliciousReporterBtn` | `sub` | Mở hộp thoại cảnh cáo tác giả, ban tác giả, hoặc cảnh cáo người báo cáo ác ý (`targetAuthorId` / `reporterId`). Nếu tác giả là `MODERATOR` (trường hợp đổi vai trò sau khi mở vụ) hoặc `ADMIN` → vô hiệu hóa nút cảnh cáo/ban theo `BR-M08-02/03` (`SCR-M08-03--target-mod`, `target-admin`). |
| `SCR-M08-04` (hộp thoại ẩn bài / xét cờ) | `hideReasonInput` | `in` | Ô `TextArea` nhập lý do ẩn bài (bắt buộc khi ẩn bài, không bắt buộc trùng lý do báo cáo `FR-M08-05.03`). Với `Giữ bài (gỡ cờ)`: cho phép xác nhận trực tiếp hoặc nhập ghi chú tùy chọn `(đề xuất thiết kế)`. |
| `SCR-M08-04` (hộp thoại ẩn bài / xét cờ) | `confirmHideBtn`, `cancelBtn`, `dialogErrorAlert` | `sub` / `out` | Nút xác nhận gửi lệnh `content-hide` hoặc `flag-review`, nút hủy đóng dialog, vùng `InlineAlert` hiển thị lỗi trả về. |

### 1.3 Bảng thao tác phân tích và lý do sở hữu

Các thao tác `A01` (xem hàng chờ), `A02` (mở chi tiết vụ), `A03` (nhận xử lý), `A04` (kết luận vụ) dùng chung tại [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Thao tác đặc thù của biến thể **Bài viết**:

| Mã | Tên thao tác logic | Đầu vào | Đầu ra | Thực thể sở hữu chính & lý do sở hữu |
|---|---|---|---|---|
| `A05` | `hideReportedPost(actor, caseId, reason)` | `actor`, `caseId`, `reason` | `ContentHideResult(postId, modState=HIDDEN, deductedPoints, appliedAt)` | **`Post`** (sở hữu `modState`, `pointsDeducted`, quy tắc chỉ ẩn bài chưa `HIDDEN` và tính điểm khấu trừ `upvoteCount × 2`) phối hợp **`User`** (trừ `totalPoints`) và **`ReportCase`** (kiểm tra quyền giữ `HELD_BY_ME` và gia hạn `lastHolderActionAt`). |
| `A06` | `reviewFlaggedPost(actor, caseId, decision, reason?)` | `actor`, `caseId`, `decision (KEEP \| HIDE)`, `reason?` | `FlagReviewResult(postId, modState, deductedPoints, isBanRequest)` | **`Post`** (sở hữu trạng thái `FLAGGED → NORMAL \| HIDDEN` và trạng thái trừ điểm) phối hợp **`ReportCase`** (kiểm quyền giữ, gia hạn `lastHolderActionAt`, và đánh dấu `isBanRequest` nếu áp dụng nhánh tác giả `HEAVY`) và **`User`** (trừ điểm khi chọn `HIDE`). |
| `A07` | `sanctionPostAuthorOrReporter(...)` | Tham số cảnh cáo/ban | `WarningResult` / `BanResult` | Ủy quyền hoàn toàn cho thao tác `A10` (`warnUser`) / `A11` (`banUser`) thuộc biến thể [M08_user-report](../M08_user-report/analysis-design.md#13-bảng-thao-tác-phân-tích-và-lý-do-sở-hữu) gắn `reportCaseId = caseId`. |

### 1.4 Biểu đồ lớp phân tích

Biểu đồ lớp phân tích hợp nhất toàn tính năng được định nghĩa tại [M08_common §6.1](../M08_common/detail.md#61-biểu-đồ-lớp-phân-tích-dùng-chung-canonical-analysis-class-diagram):

![Biểu đồ lớp phân tích dùng chung M08](../M08_common/diagrams/m08-common-analysis-classes.svg)

Phạm vi thực thể và quan hệ tham gia trong biến thể **Bài viết**:
- **Thực thể chính:** `ReportCase`, `Report`, `ReportEvidence`, `Post` (`id`, `title`, `content`, `status`, `modState`, `isAnonymous`, `upvoteCount`, `pointsDeducted`), `User` (tác giả, người báo cáo, Mod/Admin xử lý), `UserWarningStatus`, `ModerationLog`, `AdminLog`, `Notification` (và tùy chọn `Warning`, `Ban` nếu staff áp thêm chế tài tác giả/người báo cáo trong cùng vụ).
- **Quan hệ chính:** `R-M08-01` (`ReportCase` chứa `Report`), `R-M08-02` (`Report` có `ReportEvidence`), `R-M08-03` (`ReportCase` nhắm `Post`), `R-M08-07` (`ReportCase` do `User` giữ/kết luận), `R-M08-08` (`Report` do `User` gửi), `R-M08-11` (`Post` có tác giả `User`), `R-M08-13` (`ModerationLog` ghi hành động), `R-M08-14` (`AdminLog` khi Admin thực hiện), `R-M08-15` (`Notification` thông báo kết quả & `POST_HIDDEN` kèm `appealLink`).

---

## 2. Thiết kế

### 2.1 Trạng thái màn hình (Đã bàn giao vs Đề xuất suy ra)

| Màn hình | Trạng thái | Nguồn | Mô tả cụ thể cho biến thể Bài viết |
|---|---|---|---|
| `SCR-M08-02` | `default`, `flagged`, `empty`, `loading` | **Đã bàn giao** (`SCR-M08-02--*.dc.html`) | Hàng chờ lọc `Bài viết`, dòng vụ AI có nguồn `AI gắn cờ`, vụ nặng có nhãn `Yêu cầu ban`. |
| `SCR-M08-03` | `pending`, `held-by-other`, `default`, `released`, `concluded` | **Đã bàn giao** (`SCR-M08-03--*.dc.html`) | Vòng đời giữ vụ, xem chỉ đọc khi người khác giữ, khung `Biện pháp` (`Ẩn bài`, `Cảnh cáo tác giả`, `Ban tác giả`, `Cảnh cáo người báo cáo ác ý`), tự nhả 30 phút và kết luận chỉ đọc. |
| `SCR-M08-03` | `flagged` | **Đã bàn giao** (`SCR-M08-03--flagged.dc.html`) | Biến thể vụ bài viết bị AI gắn cờ (`Giữ bài (gỡ cờ)` / `Ẩn bài`). **Lưu ý lệch nguồn artboard:** phụ đề trên artboard ghi *"Bài đang bị ẩn do AI gắn cờ"* là **chưa chính xác với `FR-M03-05` / `FR-M08-07.01–02`** (bài `FLAGGED` vẫn đang `PUBLISHED`, chưa bị ẩn; chỉ bình luận 0,5–<0,9 mới bị AI ẩn). Ngoài ra artboard bỏ bớt nút `Ban tác giả` và `Cảnh cáo người báo cáo ác ý`. Thiết kế giữ bản chất nghiệp vụ: sửa phụ đề thành *"Bài đang bị AI gắn cờ chờ kiểm duyệt"* `(đề xuất chỉnh copy UI)` và vẫn hiển thị `Ban tác giả` khi `isBanRequest = true` hoặc cần ban ngay. |
| `SCR-M08-03` | `deleted`, `target-anonymous`, `ban-required`, `ban-active`, `target-mod`, `target-admin` | **Đã bàn giao** (`SCR-M08-03--*.dc.html`) | Bài đã xóa/xóa hẳn hiển thị bản lưu (`deleted`); bài ẩn danh lộ danh tính thật tác giả (`target-anonymous`); tác giả `HEAVY` hiện banner `Vụ có yêu cầu ban` và tắt nút `Kết luận: Có xử lý` cho tới khi ban (`ban-required`); tác giả đang bị ban (`ban-active`); tác giả là Mod/Admin (`target-mod`/`target-admin` chỉ xuất hiện khi vai trò đổi sau khi mở vụ, vì bình thường `BR-M08-46` ẩn vụ Mod và `FR-M08-01.20` cấm báo cáo bài Admin). |
| `SCR-M08-04` | `conclude`, `warn`, `ban` | **Đã bàn giao** (`SCR-M08-04--*.dc.html`) | Hộp thoại kết luận, cảnh cáo tác giả/người báo cáo và ban tác giả. |
| `SCR-M08-04` | `hide-post`, `flag-review-post` | **Đề xuất suy ra** từ `SCR-M08-04` & `FR-M08-05.03` | Dùng cùng khung `CaseDecisionDialog` (`Dialog` + `TextArea` lý do + nút xác nhận) để nhập lý do ẩn bài hoặc xác nhận gỡ cờ AI, giữ nhất quán UI-KIT. |
| `SCR-SHARED-04` | `not-found`, `forbidden` | **Đã bàn giao** (`screen-inventory.md`) | Hiển thị khi vụ không tồn tại hoặc bị ẩn theo `BR-M08-46` (`404 NOT_FOUND`), hoặc không có quyền staff (`403 FORBIDDEN`). |

### 2.2 Thuộc tính giao diện hiển thị và trạng thái ẩn

#### 2.2.1 Thuộc tính / Control hiển thị (`Visible Controls`)

| Component FE | Control / Prop hiển thị | Kiểu dữ liệu | Nguồn dữ liệu | Hành vi / Sự kiện |
|---|---|---|---|---|
| `CaseTargetView` | `target.post.title`, `bodyMarkdown`, `attachments`, `topicName`, `status`, `modState`, `upvoteCount` | `PostTargetSnapshot` | `CaseDetailView.target` | Hiển thị nguyên văn bài viết (kể cả snapshot đã xóa/purged). Khi `modState === 'FLAGGED'` hiện `StatusLabel tone="warning"` `"AI gắn cờ"`; khi `HIDDEN` hiện `"Đã ẩn"`. |
| `CaseTargetView` | `target.post.author` (`displayName`, `username`, `isAnonymous`, `accountStatus`) | `AuthorSnapshot` | `CaseDetailView.target` | Luôn hiển thị danh tính thật cho Mod/Admin; gắn nhãn `"Đăng ẩn danh"` nếu `isAnonymous === true`, hoặc `"Tài khoản đã vô hiệu hóa"` nếu `DEACTIVATED`. |
| `CaseActionPanel` | Nút `Ẩn bài` (`hidePostBtn`) | `Button` (`variant="danger"`) | `holdState === 'HELD_BY_ME'` và `modState === 'NORMAL'` | `onClick` → mở `CaseDecisionDialog` với `kind = 'HIDE_POST'`. Vô hiệu khi bài đã `HIDDEN` hoặc `PURGED`. |
| `CaseActionPanel` | Nút `Giữ bài (gỡ cờ)` / `Ẩn bài` (`flagReviewBtns`) | `Button` (`secondary` / `danger`) | `holdState === 'HELD_BY_ME'` và `modState === 'FLAGGED'` | `onClick` → mở `CaseDecisionDialog` với `kind = 'FLAG_REVIEW'` và `decision = 'KEEP' \| 'HIDE'`. |
| `CaseActionPanel` | Nút `Cảnh cáo tác giả`, `Ban tác giả`, `Cảnh cáo người báo cáo ác ý` | `Button` | `holdState === 'HELD_BY_ME'`, cờ quyền theo vai trò tác giả | `onClick` → mở `CaseDecisionDialog` (`WARN` / `BAN` / `WARN_REPORTER`). |
| `CaseActionPanel` | Danh sách `appliedMeasures` | `string[]` | `CaseDetailView.appliedMeasures` | Hiển thị các biện pháp đã commit trong vụ (ví dụ: `"Đã ẩn bài (-14 điểm)"`). |
| `CaseDecisionDialog` | `reasonTextArea`, `confirmButton`, `errorAlert` | `TextArea`, `Button`, `InlineAlert` | State cục bộ hộp thoại | Kiểm `reason.trim()` bắt buộc khi ẩn bài; gửi mutation tương ứng khi bấm xác nhận. |

#### 2.2.2 Thuộc tính / Trạng thái ẩn (`Hidden State`)

| Tên trạng thái | Kiểu | Chủ sở hữu | Giá trị khởi tạo | Khi nào reset | Nơi sử dụng |
|---|---|---|---|---|---|
| `caseId` | `number` | `ModReportCasePage` | Đọc từ `useParams().id` | Khi chuyển route `/mod/reports/:id` | Gọi `useReportCase(caseId)` và mọi mutation |
| `dialogState` | `DecisionDialogState \| null` | `ModReportCasePage` | `null` | Khi bấm Hủy, thành công `200`, hoặc lỗi mất quyền giữ `409 CASE_NOT_HELD/HELD_BY_OTHER/ALREADY_CONCLUDED` | Điều khiển mở/đóng `CaseDecisionDialog` (`HIDE_POST`, `FLAG_REVIEW`, `WARN`, `BAN`, `CONCLUDE`) |
| `flagDecision` | `'KEEP' \| 'HIDE' \| null` | `CaseDecisionDialog` | Preset từ nút vừa bấm | Khi đóng dialog | Gửi vào `POST /flag-review` |
| `reason` | `string` | `CaseDecisionDialog` | `''` | Khi đóng dialog hoặc đổi `kind` | Payload `reason` cho `content-hide` / `flag-review` |
| `fieldError` | `string \| null` | `CaseDecisionDialog` | `null` | Khi người dùng sửa `reason` hoặc đóng dialog | Lỗi validation cục bộ hoặc `400 VALIDATION_FAILED` |
| `wasReleasedNotice` | `boolean` | `ModReportCasePage` | `false` | Đặt `true` khi nhận `409 CASE_NOT_HELD`; reset `false` khi `claim` thành công hoặc đổi `caseId` | Hiện banner `SCR-M08-03--released` |
| `hideMutation.isPending` / `flagMutation.isPending` | `boolean` | TanStack Query `useMutation` | `false` | Tự động khi request hoàn tất | Khóa nút gửi (`disabled` + `aria-busy`) tránh gửi đúp |

### 2.3 Danh mục lớp thiết kế theo tầng và ánh xạ thao tác

#### Danh mục lớp thiết kế theo tầng (tuân thủ `ARCH-001` §5.2)

| Tầng / Module | Lớp thiết kế | Trách nhiệm trong biến thể Bài viết |
|---|---|---|
| **FE — Feature `administration`** | `ModReportsPage`, `ModReportCasePage`, `CaseTargetView`, `CaseHoldBar`, `CaseActionPanel`, `CaseDecisionDialog`, `AdministrationApi`, `useHideContentMutation`, `useReviewFlagMutation` | Hiển thị vụ bài viết (kể cả snapshot xóa/ẩn danh), mở hộp thoại ẩn bài / xét cờ AI, gửi API và đồng bộ lại cache TanStack Query. |
| **BE — `common`** | `RequestGateFilter`, `ApiExceptionHandler`, `BusinessException`, `ErrorCode`, `PointRules` (`POST_UPVOTE = 2`), `ClaimRules` (`TIMEOUT = 30m`) | Cổng xác thực/vai trò/bảo trì, ánh xạ RFC 9457, hằng số quy tắc điểm và thời hạn giữ vụ. |
| **BE — `workflow` (Orchestration)** | `ModerationWorkflowController`, `ModerationWorkflowServiceImpl` | Điểm vào `POST /content-hide`, `POST /flag-review`, `POST /conclude`; điều phối `TransactionTemplate`, gọi `administration` + `post` + `user` + `notification`, đẩy SSE sau commit. |
| **BE — `administration` (L6)** | `ModReportController`, `ReportQueueServiceImpl`, `CaseResolutionServiceImpl`, `CaseAccessGuard`, `AuditService`, `ReportCaseRepository`, `ReportRepository`, `ModerationLogRepository`, `AdminLogRepository` | Kiểm phạm vi & quyền giữ `ReportCase`, cập nhật `lastHolderActionAt` / `isBanRequest`, ghi `ModerationLog` (+ `AdminLog` nếu Admin), lưu và đóng vụ. |
| **BE — `post` (L4)** | `PostQueryService`, `PostModerationService`, `PostRepository`, `Post` | Đọc bài trong ngữ cảnh vụ (`getForModeration` gồm bài đã xóa/purged và tác giả thật), ẩn bài (`hide`), gỡ cờ AI (`clearFlag`), đánh dấu đã trừ điểm (`markPointsDeducted`). |
| **BE — `user` (L2)** | `UserQueryService`, `AccountService` | Đọc thông tin & mức cảnh cáo tác giả (`getRestriction`), trừ điểm tác giả (`addPoints(authorId, -points)`). |
| **BE — `notification` (L7)** | `NotificationService`, `SseService` | Tạo thông báo kết luận vụ (`REPORT_RESULT` cho người báo cáo; `POST_HIDDEN` kèm `appealLink` cho tác giả khi `ACTION_TAKEN`) và đẩy SSE sau commit. |

#### Ánh xạ thao tác phân tích sang lớp thiết kế

| Thao tác | FE Hook / API | BE Controller → Orchestrator / Service | Repository / Entity chịu tác động |
|---|---|---|---|
| `A01..A04` | Xem [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh) | `ModReportController` / `ModerationWorkflowController` | `ReportCase`, `Report`, `ModerationLog`, `AdminLog`, `Notification` |
| `A05` (Ẩn bài) | `useHideContentMutation` → `POST /api/v1/mod/reports/{caseId}/content-hide` | `ModerationWorkflowController.hideContent` → `ModerationWorkflowServiceImpl.hideContent` → `CaseResolutionServiceImpl.verifyHeldAndTouch` + `PostModerationService.hidePost` + `AccountService.addPoints` + `AuditService` | `ReportCase` (`lastHolderActionAt`), `Post` (`modState=HIDDEN`, `pointsDeducted=true`), `User` (`totalPoints -= upvoteCount * 2`), `ModerationLog` (+ `AdminLog`) |
| `A06` (Xét bài AI gắn cờ) | `useReviewFlagMutation` → `POST /api/v1/mod/reports/{caseId}/flag-review` | `ModerationWorkflowController.reviewFlag` → `ModerationWorkflowServiceImpl.reviewFlag` → `CaseResolutionServiceImpl` + `PostModerationService.clearPostFlag` / `hidePost` + `AccountService.addPoints` + `AuditService` | `ReportCase` (`lastHolderActionAt`, tùy chọn `isBanRequest`), `Post` (`modState=NORMAL \| HIDDEN`, `pointsDeducted`), `User` (`totalPoints` khi ẩn), `ModerationLog` (+ `AdminLog`) |

### 2.4 Ánh xạ mô hình dữ liệu (CD / DB), giả định và phụ thuộc

| Thực thể / Bảng (`CD` / `DB`) | Trường trọng yếu của biến thể Bài viết | Ghi chú & Phụ thuộc |
|---|---|---|
| `ReportCase` (`report_cases`, `DB-M08`) | `id`, `target_type='POST'`, `post_id`, `status`, `holder_id`, `last_holder_action_at`, `is_ban_request`, `conclusion`, `conclusion_reason`, `concluded_by_id`, `concluded_at` | `is_ban_request` đã có trong `DB-M08` v1.0. Chờ bổ sung chỉ mục duy nhất một phần `report_cases(post_id) WHERE status = 'OPEN' AND post_id IS NOT NULL` (`DEP-DB-M08-v0.5`). |
| `Post` (`posts`, `DB-M03`) | `id`, `author_id`, `title`, `content`, `status` (`PUBLISHED/DELETED/PURGED`), `mod_state` (`NORMAL/FLAGGED/HIDDEN`), `is_anonymous`, `upvote_count`, `points_deducted` | Trạng thái kiểm duyệt `mod_state` thuộc `post` module; không đổi `status` của tác giả khi Mod ẩn bài. |
| `User` (`users`, `DB-M01`) | `id`, `role`, `status`, `total_points` | Trừ điểm `upvote_count * 2` khi ẩn bài; điểm có thể giảm về `0` hoặc theo quy tắc `PointRules` (`AccountService.addPoints`). |
| `ModerationLog` (`moderation_logs`, `DB-M08`) / `AdminLog` (`admin_logs`, `DB-M10`) | `action_type='HIDE_CONTENT'`, `target_type='POST'`, `target_id=postId`, `reason`, `report_case_id` | Admin ghi đồng thời cả hai qua `AuditService.both`; Mod chỉ ghi `ModerationLog`. |
| **Phụ thuộc `H41` (`downstream-changes.md` §1.1)** | Vai trò tác giả tại thời điểm ẩn bài (phục vụ kiểm tra thẩm quyền khiếu nại ở M09) | **Chờ chốt DB-M08:** bảng/cột lưu `author_role_at_hide` (hoặc lưu trong bản ghi ẩn bài / `moderation_logs`) chưa chốt ở `DB-M08` v1.0; thiết kế truyền `authorRole` vào `AuditService` và đánh dấu điểm mở rộng trong `PostModerationService.hidePost`. |
| **Lệch SC–ARCH (`SC-M08-006` vs `ARCH-001` §5.15.1)** | Hành vi khi xác nhận vi phạm trên nội dung AI gắn cờ mà tác giả đang ở mức `HEAVY` | `ARCH-001` §5.15.1 chưa nêu rõ việc đánh dấu `is_ban_request = true` trong `reviewFlag` / `hideContent`; thiết kế giữ nhánh cập nhật `reportCase.markBanRequest()` khi tác giả đang `HEAVY` và ghi nhận để đồng bộ `ARCH-001`. |
