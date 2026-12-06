<!-- [Vietnamese Doc] Phân tích và thiết kế biến thể M08_comment-report — Xử lý báo cáo vi phạm đối với Bình luận. -->

# Phân tích & Thiết kế: M08 — Xử lý báo cáo vi phạm (Biến thể Bình luận)

Tài liệu này phân tích và thiết kế biến thể **xử lý báo cáo đối với Bình luận (`targetType = COMMENT`)** trong tính năng **M08 — Xử lý báo cáo vi phạm**. Toàn bộ giai đoạn dùng chung gồm xem hàng chờ (`S1`), mở điều tra (`S2`), nhận xử lý (`S3`), khung hộp thoại biện pháp (`S4`), kết luận vụ (`S5`), hợp đồng lỗi RFC 9457 và danh mục nguồn/phê duyệt được chuẩn hóa tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phân tích

### 1.1 Luồng màn hình, bước tương tác và lớp biên

| Giai đoạn / Bước SC | Màn hình / hộp thoại | Lớp biên logic | Trạng thái trước → sau |
|---|---|---|---|
| **S1 — Mở hàng chờ lọc Bình luận** (`SC-M08-002 M1–M2`, `E2`, `E4–E10`) | `SCR-M08-02` (`/mod/reports`) | `ReportQueueScreen` | Lọc `Đối tượng = Bình luận`, tùy chọn `Nguồn = Người dùng / AI gắn cờ` → bảng hiển thị vụ `COMMENT` đang `OPEN` (xem [M08_common §3.1](../M08_common/detail.md#31-giai-đoạn-s1--xem-hàng-chờ-vụ-báo-cáo-sc-m08-002-m1m2-e2-e4e10)). |
| **S2 — Mở điều tra vụ Bình luận** (`SC-M08-002 M3–M4`, `E1`, `E3–E5`) | `SCR-M08-03` (`/mod/reports/:id`) | `ReportCaseDetailScreen` | Xem nội dung bình luận bị báo cáo, ngữ cảnh bài viết chứa bình luận (kể cả bình luận đã xóa/tự ẩn/xóa hẳn theo bản lưu, hoặc bình luận đang bị AI ẩn vùng 0,5–<0,9), danh sách báo cáo + ảnh bằng chứng, lịch sử vụ, thông tin chế tài tác giả, chỉ số tập trung 90 ngày. Nếu người khác giữ → chỉ đọc (`held-by-other`). |
| **S3 — Nhận xử lý vụ** (`SC-M08-003`) | `SCR-M08-03` (`pending` / `released`) | `ReportCaseDetailScreen` | `UNHELD` → `HELD_BY_ME` (`target-comment` hoặc `flagged-comment` nếu là bình luận bị AI ẩn 0,5–<0,9). Không ghi `ModerationLog`. |
| **S4a — Ẩn bình luận vi phạm** (`SC-M08-004 E7`, `E14`, `E16`; `SC-M08-007 E1`, `E3–E8`) | `SCR-M08-03` (`target-comment`) → `SCR-M08-04` | `ReportCaseDetailScreen` → `CaseActionDialog` | Bình luận `modState = NORMAL` → `HIDDEN`, trừ `1` điểm/upvote của tác giả (nếu chưa trừ), đặt `pointsDeducted = true`, ghi audit; vụ vẫn `OPEN`. |
| **S4b — Xét bình luận bị AI ẩn (vùng 0,5–<0,9)** (`SC-M08-006 E2–E5`, `E6–E10`) | `SCR-M08-03` (`flagged-comment`) → `SCR-M08-04` | `ReportCaseDetailScreen` → `CaseActionDialog` | Bình luận đang `modState = HIDDEN` (do AI ẩn tạm và tạo vụ): chọn **Khôi phục bình luận** → `modState = NORMAL`, **không trừ điểm** (`BR-M08-30`); hoặc **Xác nhận vi phạm (giữ ẩn)** → giữ `modState = HIDDEN`, trừ `1` điểm/upvote (nếu chưa trừ), đánh dấu `pointsDeducted = true`; nếu tác giả đang ở mức `HEAVY` → không tạo cảnh cáo thứ 7 và đánh dấu `report_cases.is_ban_request = true` (`SC-M08-006 E5.4`, `FR-M08-14.11`). |
| **S4c — Chế tài tác giả hoặc người báo cáo ác ý trong vụ Bình luận** (`SC-M08-004 E8–E10`, `SC-M08-008`, `SC-M08-010`) | `SCR-M08-03` → `SCR-M08-04` | `ReportCaseDetailScreen` → `CaseActionDialog` | Tùy chọn áp thêm `Cảnh cáo tác giả`, `Ban tác giả` hoặc `Cảnh cáo người báo cáo ác ý` trong cùng vụ `OPEN`; ủy quyền hợp đồng của [M08_user-report](../M08_user-report/detail.md). |
| **S5 — Kết luận vụ Bình luận** (`SC-M08-004 M5–M6`, `SC-M08-005 E4`) | `SCR-M08-03` → `SCR-M08-04--conclude` | `ReportCaseDetailScreen` → `CaseActionDialog` | `OPEN → RESOLVED`. Gửi `REPORT_RESULT` chung cho người báo cáo là người dùng; nếu `ACTION_TAKEN` gửi `COMMENT_HIDDEN` (và/hoặc thông báo cảnh cáo/ban nếu có) cho tác giả — lưu ý **bình luận bị ẩn không có đường dẫn khiếu nại (`appealLink = null`)** theo `BR-M08-13` / `FR-M08-05.11` (chỉ cảnh cáo/ban mới có `appealLink`). |

### 1.2 Bảng thành phần giao diện (`in` / `out` / `sub`)

Các control dùng chung nằm ở [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Bảng dưới liệt kê phần đặc thù cho biến thể **Bình luận**:

| Màn hình / Hộp thoại | Thành phần / Control | Vai trò | Mô tả dữ liệu và quy tắc hiển thị |
|---|---|---|---|
| `SCR-M08-03` (`targetCard` — `target-comment`, `flagged-comment`) | `commentBodyAndContext` | `out` | Nội dung bình luận bị báo cáo, liên kết tham chiếu bài viết chứa bình luận, thời điểm tạo, số upvote, `status` (`ACTIVE / DELETED / PURGED`), `modState` (`NORMAL / HIDDEN`), cờ `isAiHiddenReview` (khi có báo cáo AI vùng 0,5–<0,9 chưa xét). Hiện danh tính thật nếu tài khoản `DEACTIVATED` hoặc bản lưu nếu đã xóa (`deleted`). |
| `SCR-M08-03` (`CaseActionPanel` — vụ thường `target-comment`) | `hideCommentBtn` | `sub` | Nút `"Ẩn bình luận"`. Bật khi `HELD_BY_ME` và `comment.modState === 'NORMAL'` và chưa `PURGED`. |
| `SCR-M08-03` (`CaseActionPanel` — vụ AI ẩn `flagged-comment`) | `restoreCommentBtn`, `confirmHideCommentBtn` | `sub` | Hai nút xét bình luận AI ẩn: `"Khôi phục bình luận"` (`RESTORE`) và `"Giữ ẩn (xác nhận vi phạm)"` (`CONFIRM_VIOLATION`) khi `HELD_BY_ME` và `isAiHiddenReview === true`. *(Ghi nhận sai lệch artboard `SCR-M08-03--flagged-comment` tại §2.1.)* |
| `SCR-M08-03` (`CaseActionPanel` — chế tài kèm theo) | `warnAuthorBtn`, `banAuthorBtn`, `warnMaliciousReporterBtn` | `sub` | Mở hộp thoại cảnh cáo tác giả, ban tác giả, hoặc cảnh cáo người báo cáo ác ý. Vô hiệu nút cảnh cáo/ban tác giả nếu tác giả là `MODERATOR`/`ADMIN` (`target-mod`, `target-admin`). |
| `SCR-M08-04` (hộp thoại ẩn / xét bình luận AI) | `reasonInput`, `confirmBtn`, `cancelBtn`, `dialogErrorAlert` | `in` / `sub` / `out` | Nhập lý do (bắt buộc khi ẩn hoặc xác nhận vi phạm; tùy chọn khi khôi phục `(đề xuất thiết kế)`), gửi lệnh `content-hide` hoặc `flag-review`. |

### 1.3 Bảng thao tác phân tích và lý do sở hữu

Các thao tác `A01..A04` dùng chung tại [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Thao tác đặc thù của biến thể **Bình luận**:

| Mã | Tên thao tác logic | Đầu vào | Đầu ra | Thực thể sở hữu chính & lý do sở hữu |
|---|---|---|---|---|
| `A08` | `hideReportedComment(actor, caseId, reason)` | `actor`, `caseId`, `reason` | `ContentHideResult(commentId, modState=HIDDEN, deductedPoints, appliedAt)` | **`Comment`** (sở hữu `modState`, `pointsDeducted`, quy tắc không ẩn lặp và công thức khấu trừ `upvoteCount × 1`) phối hợp **`User`** (trừ `totalPoints`) và **`ReportCase`** (kiểm quyền giữ `HELD_BY_ME`, gia hạn `lastHolderActionAt`). |
| `A09` | `reviewAiHiddenComment(actor, caseId, decision, reason?)` | `actor`, `caseId`, `decision (RESTORE \| CONFIRM_VIOLATION)`, `reason?` | `FlagReviewResult(commentId, modState, deductedPoints, isBanRequest)` | **`Comment`** (sở hữu trạng thái `HIDDEN → NORMAL` không trừ điểm khi `RESTORE`, hoặc giữ `HIDDEN` + trừ `1` điểm/upvote khi `CONFIRM_VIOLATION`) phối hợp **`User`** (trừ điểm), **`UserWarningStatus`** (kiểm mức `HEAVY`) và **`ReportCase`** (đặt `isBanRequest = true` theo `SC-M08-006 E5.4`). |
| `A07` | `sanctionCommentAuthorOrReporter(...)` | Tham số cảnh cáo/ban | `WarningResult` / `BanResult` | Ủy quyền cho thao tác `A10` (`warnUser`) / `A11` (`banUser`) thuộc biến thể [M08_user-report](../M08_user-report/analysis-design.md#13-bảng-thao-tác-phân-tích-và-lý-do-sở-hữu). |

### 1.4 Biểu đồ lớp phân tích

Biểu đồ lớp phân tích hợp nhất toàn tính năng được định nghĩa tại [M08_common §6.1](../M08_common/detail.md#61-biểu-đồ-lớp-phân-tích-dùng-chung-canonical-analysis-class-diagram):

![Biểu đồ lớp phân tích dùng chung M08](../M08_common/diagrams/m08-common-analysis-classes.svg)

Phạm vi thực thể và quan hệ tham gia trong biến thể **Bình luận**:
- **Thực thể chính:** `ReportCase`, `Report`, `ReportEvidence`, `Comment` (`id`, `postId`, `authorId`, `content`, `status`, `modState`, `upvoteCount`, `pointsDeducted`), `Post` (chỉ đọc tiêu đề/liên kết làm ngữ cảnh điều tra), `User`, `UserWarningStatus`, `ModerationLog`, `AdminLog`, `Notification` (và tùy chọn `Warning`, `Ban`).
- **Quan hệ chính:** `R-M08-01`, `R-M08-02`, `R-M08-04` (`ReportCase` nhắm `Comment`), `R-M08-07`, `R-M08-08`, `R-M08-12` (`Comment` thuộc `Post` và có tác giả `User`), `R-M08-13`, `R-M08-14`, `R-M08-15` (`COMMENT_HIDDEN` với `appealLink = null`).

---

## 2. Thiết kế

### 2.1 Trạng thái màn hình (Đã bàn giao vs Đề xuất suy ra)

| Màn hình | Trạng thái | Nguồn | Mô tả cụ thể cho biến thể Bình luận |
|---|---|---|---|
| `SCR-M08-02` | `default`, `flagged`, `empty`, `loading` | **Đã bàn giao** (`SCR-M08-02--*.dc.html`) | Hàng chờ lọc `Bình luận`, gồm vụ từ người dùng và vụ từ `AI gắn cờ` (bình luận 0,5–<0,9 bị AI ẩn tạm). |
| `SCR-M08-03` | `target-comment` | **Đã bàn giao** (`SCR-M08-03--target-comment.dc.html`) | Vụ bình luận do người dùng báo cáo khi đang giữ: khung `Biện pháp` có `Ẩn bình luận`, `Cảnh cáo tác giả`, `Ban tác giả`, `Cảnh cáo người báo cáo ác ý` và 2 nút kết luận. |
| `SCR-M08-03` | `flagged-comment` | **Đã bàn giao** (`SCR-M08-03--flagged-comment.dc.html`) | Vụ bình luận bị AI ẩn tạm (0,5–<0,9): khung `Biện pháp` hiển thị `Khôi phục bình luận` và `Giữ ẩn bình luận`. **Lưu ý lệch nguồn artboard:** artboard `flagged-comment` bỏ bớt nút `Ban tác giả` và `Cảnh cáo người báo cáo ác ý`, trong khi `SC-M08-006 E5.4` có thể kích hoạt `isBanRequest = true` (buộc ban tác giả `HEAVY`) và `FR-M08-10.04` cho phép cảnh cáo người báo cáo ác ý nếu vụ còn có thêm báo cáo người dùng. Thiết kế vẫn hiển thị `Ban tác giả` (đặc biệt khi `isBanRequest = true`) và `Cảnh cáo người báo cáo ác ý` khi có báo cáo không phải AI `(đề xuất bổ sung UI khớp SC/FR)`. |
| `SCR-M08-03` | `pending`, `held-by-other`, `released`, `concluded`, `deleted`, `ban-required`, `ban-active`, `target-mod`, `target-admin` | **Đã bàn giao** (`SCR-M08-03--*.dc.html`) | Dùng chung vòng đời giữ vụ, xem bản lưu khi bình luận đã xóa/xóa hẳn, banner yêu cầu ban khi tác giả `HEAVY`. |
| `SCR-M08-04` | `conclude`, `warn`, `ban` | **Đã bàn giao** (`SCR-M08-04--*.dc.html`) | Hộp thoại kết luận, cảnh cáo tác giả/người báo cáo và ban tác giả. |
| `SCR-M08-04` | `hide-comment`, `flag-review-comment` | **Đề xuất suy ra** từ `SCR-M08-04` & `SC-M08-006/007` | Tái sử dụng `CaseDecisionDialog` để xác nhận ẩn bình luận, khôi phục bình luận AI ẩn hoặc xác nhận giữ ẩn vi phạm. |

### 2.2 Thuộc tính giao diện hiển thị và trạng thái ẩn

#### 2.2.1 Thuộc tính / Control hiển thị (`Visible Controls`)

| Component FE | Control / Prop hiển thị | Kiểu dữ liệu | Nguồn dữ liệu | Hành vi / Sự kiện |
|---|---|---|---|---|
| `CaseTargetView` | `target.comment.content`, `postTitle`, `postId`, `status`, `modState`, `upvoteCount`, `aiHiddenPendingReview` | `CommentTargetSnapshot` | `CaseDetailView.target` | Hiển thị nội dung bình luận, ngữ cảnh bài cha, nhãn `StatusLabel` (`Đang hiện` / `AI đã ẩn chờ xét` / `Đã ẩn`), lưu ý *"Bình luận bị ẩn không hỗ trợ khiếu nại"*. |
| `CaseActionPanel` | Nút `Ẩn bình luận` (`hideCommentBtn`) | `Button` (`danger`) | `holdState === 'HELD_BY_ME'`, `modState === 'NORMAL'` | `onClick` → mở `CaseDecisionDialog` (`kind = 'HIDE_COMMENT'`). |
| `CaseActionPanel` | Nút `Khôi phục bình luận` & `Giữ ẩn (xác nhận vi phạm)` | `Button` (`secondary` / `danger`) | `holdState === 'HELD_BY_ME'`, `aiHiddenPendingReview === true` | `onClick` → mở `CaseDecisionDialog` (`kind = 'FLAG_REVIEW'`, `decision = 'RESTORE' \| 'CONFIRM_VIOLATION'`). |
| `CaseActionPanel` | Nút `Cảnh cáo tác giả`, `Ban tác giả`, `Cảnh cáo người báo cáo ác ý` | `Button` | `holdState === 'HELD_BY_ME'`, quyền theo vai trò | `onClick` → mở `CaseDecisionDialog` (`WARN` / `BAN` / `WARN_REPORTER`). |
| `CaseDecisionDialog` | `reasonTextArea`, `confirmButton`, `errorAlert` | `TextArea`, `Button`, `InlineAlert` | State cục bộ hộp thoại | Kiểm `reason.trim()` bắt buộc khi ẩn / xác nhận vi phạm; gửi mutation `content-hide` hoặc `flag-review`. |

#### 2.2.2 Thuộc tính / Trạng thái ẩn (`Hidden State`)

| Tên trạng thái | Kiểu | Chủ sở hữu | Giá trị khởi tạo | Khi nào reset | Nơi sử dụng |
|---|---|---|---|---|---|
| `caseId` | `number` | `ModReportCasePage` | `Number(useParams().id)` | Khi đổi route | Query & mutation vụ bình luận |
| `dialogState` | `DecisionDialogState \| null` | `ModReportCasePage` | `null` | Khi đóng, thành công `200`, hoặc lỗi mất giữ `409` | Điều khiển `CaseDecisionDialog` (`HIDE_COMMENT`, `FLAG_REVIEW`, `WARN`, `BAN`, `CONCLUDE`) |
| `flagDecision` | `'RESTORE' \| 'CONFIRM_VIOLATION' \| null` | `CaseDecisionDialog` | Preset từ nút đã bấm | Khi đóng dialog | Gửi trường `decision` tới `POST /flag-review` |
| `reason` | `string` | `CaseDecisionDialog` | `''` | Khi đóng dialog | Payload `reason` |
| `fieldError` | `string \| null` | `CaseDecisionDialog` | `null` | Khi sửa input hoặc đóng dialog | Lỗi kiểm hợp lệ cục bộ hoặc `400 VALIDATION_FAILED` |
| `wasReleasedNotice` | `boolean` | `ModReportCasePage` | `false` | Đặt `true` khi `409 CASE_NOT_HELD`; reset khi `claim` thành công | Hiển thị `SCR-M08-03--released` |
| `mutation.isPending` | `boolean` | TanStack Query | `false` | Tự động khi request hoàn tất | Khóa nút gửi chống bấm đúp |

### 2.3 Danh mục lớp thiết kế theo tầng và ánh xạ thao tác

| Tầng / Module | Lớp thiết kế | Trách nhiệm trong biến thể Bình luận |
|---|---|---|
| **FE — Feature `administration`** | `ModReportsPage`, `ModReportCasePage`, `CaseTargetView`, `CaseActionPanel`, `CaseDecisionDialog`, `AdministrationApi`, `useHideContentMutation`, `useReviewFlagMutation` | Hiển thị bình luận + ngữ cảnh bài cha, xử lý nhánh ẩn thường và nhánh xét AI ẩn 0,5–<0,9. |
| **BE — `common`** | `RequestGateFilter`, `ApiExceptionHandler`, `BusinessException`, `PointRules` (`COMMENT_UPVOTE = 1`), `ClaimRules` (`TIMEOUT = 30m`) | Cổng bảo mật/vai trò/bảo trì, ánh xạ lỗi RFC 9457, quy tắc điểm bình luận (`1` điểm/upvote). |
| **BE — `workflow`** | `ModerationWorkflowController`, `ModerationWorkflowServiceImpl` | Tiếp nhận `POST /content-hide`, `POST /flag-review`, `POST /conclude`; quản lý `TransactionTemplate`, điều phối `administration` + `post` + `user` + `notification`, đẩy SSE sau commit. |
| **BE — `administration` (L6)** | `CaseResolutionServiceImpl`, `CaseAccessGuard`, `AuditService`, `ReportCaseRepository`, `ReportRepository`, `ModerationLogRepository`, `AdminLogRepository` | Khóa & kiểm quyền giữ `ReportCase`, kiểm có báo cáo AI (0,5–<0,9) chờ xét, đặt `isBanRequest = true` khi tác giả `HEAVY`, ghi audit. |
| **BE — `post` (L4)** | `PostQueryService`, `PostModerationService`, `CommentRepository`, `Comment` | Đọc bình luận + ngữ cảnh bài cha (`getForModeration`), ẩn bình luận (`hideComment`), khôi phục bình luận AI ẩn (`restoreAiHiddenComment`), xác nhận vi phạm trên bình luận AI ẩn (`confirmAiHiddenCommentViolation` — *đề xuất hoàn thiện `ARCH-001` §5.11*). |
| **BE — `user` (L2)** | `UserQueryService`, `AccountService` | Đọc thông tin & mức cảnh cáo tác giả (`getRestriction`), trừ điểm tác giả (`addPoints(authorId, -deductedPoints)`). |
| **BE — `notification` (L7)** | `NotificationService`, `SseService` | Gửi `REPORT_RESULT` cho người báo cáo và `COMMENT_HIDDEN` (`appealLink = null`) cho tác giả khi kết luận `ACTION_TAKEN`. |

#### Ánh xạ thao tác phân tích sang lớp thiết kế

| Thao tác | FE Hook / API | BE Controller → Orchestrator / Service | Repository / Entity chịu tác động |
|---|---|---|---|
| `A01..A04` | Xem [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh) | `ModReportController` / `ModerationWorkflowController` | `ReportCase`, `Report`, `ModerationLog`, `AdminLog`, `Notification` |
| `A08` (Ẩn bình luận) | `useHideContentMutation` → `POST /api/v1/mod/reports/{caseId}/content-hide` | `ModerationWorkflowController.hideContent` → `ModerationWorkflowServiceImpl.hideContent` → `CaseResolutionServiceImpl` + `PostModerationService.hideComment` + `AccountService.addPoints` + `AuditService` | `ReportCase` (`lastHolderActionAt`), `Comment` (`modState=HIDDEN`, `pointsDeducted=true`), `User` (`totalPoints -= upvoteCount * 1`), `ModerationLog` (+ `AdminLog`) |
| `A09` (Xét bình luận AI ẩn) | `useReviewFlagMutation` → `POST /api/v1/mod/reports/{caseId}/flag-review` | `ModerationWorkflowController.reviewFlag` → `ModerationWorkflowServiceImpl.reviewFlag` → `CaseResolutionServiceImpl` + `PostModerationService.restoreAiHiddenComment` / `confirmAiHiddenCommentViolation` + `AccountService.addPoints` + `UserQueryService.getRestriction` + `AuditService` | `ReportCase` (`lastHolderActionAt`, `isBanRequest` nếu `HEAVY`), `Comment` (`modState=NORMAL \| HIDDEN`, `pointsDeducted`), `User` (`totalPoints` khi xác nhận vi phạm), `ModerationLog` (+ `AdminLog`) |

### 2.4 Ánh xạ mô hình dữ liệu (CD / DB), giả định và phụ thuộc

| Thực thể / Bảng (`CD` / `DB`) | Trường trọng yếu của biến thể Bình luận | Ghi chú & Phụ thuộc |
|---|---|---|
| `ReportCase` (`report_cases`, `DB-M08`) | `id`, `target_type='COMMENT'`, `comment_id`, `status`, `holder_id`, `last_holder_action_at`, `is_ban_request`, `conclusion` | Chờ chỉ mục duy nhất một phần `report_cases(comment_id) WHERE status = 'OPEN' AND comment_id IS NOT NULL` (`DEP-DB-M08-v0.5`). |
| `Comment` (`comments`, `DB-M03`) | `id`, `post_id`, `author_id`, `content`, `status` (`ACTIVE/DELETED/PURGED`), `mod_state` (`NORMAL/HIDDEN`), `upvote_count`, `points_deducted` | Khác với `Post`, `CommentModState` chỉ có `NORMAL` và `HIDDEN` (`CD-M03`). Bình luận AI vùng 0,5–<0,9 được `AiFindingsService` đặt `mod_state = HIDDEN`, `points_deducted = false` và tạo `Report(is_ai_created = true, scan_score ∈ [0.5, 0.9))` gắn vào `ReportCase`. |
| `Notification` (`notifications`, `DB-M07`) | `event_type = 'COMMENT_HIDDEN'`, `appealLink = null` | Bắt buộc **không** gắn đường dẫn khiếu nại cho bình luận bị ẩn (`BR-M08-13`, `FR-M08-05.11`). |
| **Xung đột SC–ARCH #1 (`SC-M08-006 E5.4` vs `ARCH-001` §5.15.1)** | Khi Mod xác nhận vi phạm trên bình luận bị AI ẩn (0,5–<0,9) mà tác giả đang ở mức `HEAVY` | `SC-M08-006 E5.4` & `FR-M08-14.11` yêu cầu giữ ẩn bình luận, trừ điểm, không tạo cảnh cáo thứ 7 và **đặt `report_cases.is_ban_request = true`**. `ARCH-001` §5.15.1 mới nêu đặt `is_ban_request` trong `warn()` và `AiFindingsService`, chưa nêu trong `reviewFlag()`. Thiết kế tuân theo `SC-M08-006 E5.4` và ghi nhận cập nhật `ARCH-001`. |
| **Xung đột SC–ARCH #2 (`SC-M08-006 E3/E4` vs `ARCH-001` §5.11)** | Hợp đồng `PostModerationService` cho bình luận AI đã ẩn sẵn | `ARCH-001` §5.11 mới liệt kê `restoreAiHiddenComment(commentId, actorId)`, chưa có phương thức riêng để xác nhận vi phạm và khấu trừ điểm trên bình luận vốn đã `modState = HIDDEN` (nếu gọi `hideComment` sẽ ném `CONFLICT` vì đã ẩn). Thiết kế bổ sung phương thức `confirmAiHiddenCommentViolation(long commentId, long actorId)` `(đề xuất bổ sung ARCH-001 §5.11)`. |
