<!-- [Vietnamese Doc] Phân tích và thiết kế biến thể M08_user-report — Xử lý báo cáo vi phạm đối với Người dùng. -->

# Phân tích & Thiết kế: M08 — Xử lý báo cáo vi phạm (Biến thể Người dùng)

Tài liệu này phân tích và thiết kế biến thể **xử lý báo cáo đối với Người dùng (`targetType = USER`)** — đồng thời là **nguồn đặc tả chuẩn cho hai lệnh chế tài tài khoản (`POST /warnings` và `POST /bans`)** được tái sử dụng khi xử phạt tác giả bài viết, tác giả bình luận, Owner nhóm hoặc người báo cáo ác ý ở ba biến thể còn lại. Toàn bộ giai đoạn dùng chung (`S1`, `S2`, `S3`, `S5`), hợp đồng lỗi RFC 9457 và danh mục nguồn nằm tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phân tích

### 1.1 Luồng màn hình, bước tương tác và lớp biên

| Giai đoạn / Bước SC | Màn hình / hộp thoại | Lớp biên logic | Trạng thái trước → sau |
|---|---|---|---|
| **S1 — Mở hàng chờ lọc Người dùng** (`SC-M08-002 M1–M2`, `E4–E10`) | `SCR-M08-02` (`/mod/reports`) | `ReportQueueScreen` | Lọc `Đối tượng = Người dùng` → bảng hiển thị vụ `USER` đang `OPEN` (loại vụ về chính mình và vụ về Mod khác khi người xem là Mod theo `BR-M08-46`). |
| **S2 — Mở điều tra vụ Người dùng** (`SC-M08-002 M3–M4`, `E4–E5`) | `SCR-M08-03` (`target-user`) | `ReportCaseDetailScreen` | Xem hồ sơ tài khoản bị báo cáo (`displayName`, `username`, `role`, `status`, ngày tạo, điểm), số lần cảnh cáo / mức (`NONE/LIGHT/MEDIUM/HEAVY`) / hạn thử thách 90 ngày, số lần ban hiệu lực / trạng thái đang ban, danh sách báo cáo + ảnh bằng chứng, lịch sử vụ và chỉ số tập trung 90 ngày. **Không có** thao tác gỡ avatar/bio (`BR-M08-17`). Người khác giữ → chỉ đọc (`held-by-other`). |
| **S3 — Nhận xử lý vụ** (`SC-M08-003`) | `SCR-M08-03` (`pending` / `released`) | `ReportCaseDetailScreen` | `UNHELD` → `HELD_BY_ME` (`target-user`). Không ghi `ModerationLog`. |
| **S4a — Cảnh cáo người dùng hoặc người báo cáo ác ý** (`SC-M08-004 M4, E8, E23`; `SC-M08-008 M1–M2, E1–E17`) | `SCR-M08-03` → `SCR-M08-04--warn` | `ReportCaseDetailScreen` → `CaseActionDialog` | Nhập lý do bắt buộc → nếu mức hiện tại `< HEAVY`: tạo `Warning` (lưu `targetRole`, `levelAfter`), tăng số lần cảnh cáo (`1–2 LIGHT`, `3–4 MEDIUM`, `5–6 HEAVY`), đặt lại hạn thử thách `+90 ngày`, ghi audit, gửi thông báo `WARNING_ISSUED` có `appealLink`; vụ vẫn `OPEN`. **Nếu đã ở mức `HEAVY` (`count == 6`):** không tạo cảnh cáo thứ 7, **commit** `report_cases.is_ban_request = true` (nếu mục tiêu là đối tượng của vụ) và trả `409 BAN_REQUIRED` để chuyển sang Ban. |
| **S4b — Ban người dùng (leo thang 30/90/vĩnh viễn hoặc Ban vĩnh viễn thủ công)** (`SC-M08-004 E9–E10, E24–E25`; `SC-M08-010 M1–M2, E1–E14`) | `SCR-M08-03` → `SCR-M08-04--ban` | `ReportCaseDetailScreen` → `CaseActionDialog` | Chọn `Ban theo bậc` (`TEMPORARY`: lần 1 → 30 ngày, lần 2 → 90 ngày, lần 3+ → Vĩnh viễn) hoặc `Ban vĩnh viễn` (`PERMANENT`) + nhập lý do bắt buộc → tạo `Ban` (`ACTIVE`, `targetRole`), đổi `User.status = BANNED` và `user_warning_statuses.ban_ends_at`, thu hồi mọi phiên (`SessionService.revokeAll`), nếu mục tiêu là Mod (Admin ban) thu hồi vai trò Mod + ghi `AdminLog(REVOKE_MOD_ON_BAN)`, chuyển Owner nhóm (`OwnerSuccessionService.handleOwnerUnavailable`), ghi audit, tạo thông báo `BANNED` (app + email) có `appealLink`, và đẩy SSE `session.revoked` + `notification.created` sau commit. Vụ vẫn `OPEN`. |
| **S5 — Kết luận vụ Người dùng** (`SC-M08-004 M5–M6`, `SC-M08-005 E6`) | `SCR-M08-03` → `SCR-M08-04--conclude` | `ReportCaseDetailScreen` → `CaseActionDialog` | `OPEN → RESOLVED` (`ACTION_TAKEN` / `DISMISSED`). Nếu `isBanRequest = true` mà chưa có `Ban` trong vụ → khóa nút `Kết luận: Có xử lý` (`SCR-M08-03--ban-required`, `409 BAN_REQUIRED`). Gửi `REPORT_RESULT` chung cho người báo cáo; nếu `ACTION_TAKEN` đảm bảo người bị báo cáo nhận thông báo chi tiết chế tài kèm `appealLink` (`BR-M08-13`). |

### 1.2 Bảng thành phần giao diện (`in` / `out` / `sub`)

Các control dùng chung nằm ở [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Bảng dưới liệt kê phần đặc thù cho biến thể **Người dùng** và hai hộp thoại chế tài `SCR-M08-04--warn`, `SCR-M08-04--ban`:

| Màn hình / Hộp thoại | Thành phần / Control | Vai trò | Mô tả dữ liệu và quy tắc hiển thị |
|---|---|---|---|
| `SCR-M08-03` (`targetCard` — `target-user`) | `userProfileSummary` | `out` | Tên hiển thị, `@username`, vai trò (`USER` / `MODERATOR`), trạng thái tài khoản (`ACTIVE` / `BANNED` / `DEACTIVATED`), ngày tham gia, điểm đóng góp, thống kê cảnh cáo/ban hiện tại. Không hiển thị nút sửa/gỡ avatar hay bio (`BR-M08-17`). |
| `SCR-M08-03` (`CaseActionPanel` — `target-user`) | `warnUserBtn`, `banUserBtn`, `warnMaliciousReporterBtn` | `sub` | Nút `"Cảnh cáo"`, `"Ban"` và `"Cảnh cáo người báo cáo ác ý"` khi `HELD_BY_ME`. Khi người dùng đang có ban `ACTIVE` → vô hiệu hóa nút `Ban` và hiện banner `SCR-M08-03--ban-active`. Khi `isBanRequest === true` → hiện `InlineAlert` `"Vụ có yêu cầu ban"` (`SCR-M08-03--ban-required`), làm nổi nút `Ban` và tắt `Kết luận: Có xử lý` cho tới khi ban. *(Xem lưu ý lệch artboard `target-user` ở §2.1.)* |
| `SCR-M08-04--warn` | `warnTargetSummary` | `out` | Hiển thị tên đối tượng bị cảnh cáo, số lần cảnh cáo hiện tại, mức dự kiến sau khi cảnh cáo (`Nhẹ` / `Trung bình` / `Nặng` hoặc cảnh báo đang ở mức `Nặng` sẽ chuyển sang yêu cầu ban). Khi cảnh cáo người báo cáo ác ý: bổ sung `Select` chọn `reporterId` trong danh sách người báo cáo là người dùng (`!isAiCreated`). |
| `SCR-M08-04--warn` | `warnReasonInput`, `confirmWarnBtn`, `cancelBtn` | `in` / `sub` | Ô `TextArea` lý do cảnh cáo (bắt buộc), nút `"Gửi cảnh cáo"`, nút `"Hủy"`. |
| `SCR-M08-04--ban` | `banKindRadio` (`Ban theo bậc` / `Ban vĩnh viễn`), `escalatedDurationPreview` | `in` / `out` | Hai tùy chọn `Radio` theo `FR-M08-11.01–02`; hiển thị sẵn thời hạn dự kiến của `Ban theo bậc` dựa trên số lần ban hiệu lực trước đó (`Lần 1: 30 ngày`, `Lần 2: 90 ngày`, `Lần 3+: Vĩnh viễn`). Nếu target là `MODERATOR` (Admin đang thao tác) → hiện `InlineAlert` lưu ý ban sẽ đồng thời thu hồi vai trò Mod. |
| `SCR-M08-04--ban` | `banReasonInput`, `confirmBanBtn`, `cancelBtn` | `in` / `sub` | Ô `TextArea` lý do ban (bắt buộc), nút `"Xác nhận ban"` (`variant="danger"`), nút `"Hủy"`. |

### 1.3 Bảng thao tác phân tích và lý do sở hữu

Các thao tác `A01..A04` dùng chung tại [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Thao tác đặc thù của biến thể **Người dùng** (và dùng chung cho chế tài tài khoản ở các biến thể khác):

| Mã | Tên thao tác logic | Đầu vào | Đầu ra | Thực thể sở hữu chính & lý do sở hữu |
|---|---|---|---|---|
| `A10` | `warnUserInCase(actor, caseId, targetUserId, reason)` | `actor`, `caseId`, `targetUserId`, `reason` | `WarningIssuedResult(warningId, targetUserId, warningCount, levelAfter, probationEndsAt)` hoặc `BanRequiredResult(isBanRequest=true)` | **`Warning`** (tạo bản ghi cảnh cáo có `targetRole`, `levelAfter`) và **`UserWarningStatus`** (sở hữu quy tắc leo thang 1–6, hết hạn thử thách 90 ngày và ngưỡng chặn mức `HEAVY`) phối hợp **`ReportCase`** (kiểm giữ 30 phút, đặt `isBanRequest = true` khi `HEAVY`). |
| `A11` | `banUserInCase(actor, caseId, targetUserId, kind, reason)` | `actor`, `caseId`, `targetUserId`, `kind (TEMPORARY \| PERMANENT)`, `reason` | `BanIssuedResult(banId, targetUserId, kind, duration, endsAt, modRoleRevoked, groupsTransferred)` | **`Ban`** (sở hữu chu kỳ leo thang 30/90/vĩnh viễn, loại trừ ban đã gỡ khiếu nại và chống ban trùng `ACTIVE`) phối hợp **`User`** & **`UserWarningStatus`** (đặt `status=BANNED`, `banEndsAt`, thu hồi vai trò Mod nếu Admin ban Mod), **`Session`** (thu hồi mọi phiên) và **`Group`** (chuyển Owner khi Owner bị ban). |

### 1.4 Biểu đồ lớp phân tích

Biểu đồ lớp phân tích hợp nhất toàn tính năng được định nghĩa tại [M08_common §6.1](../M08_common/detail.md#61-biểu-đồ-lớp-phân-tích-dùng-chung-canonical-analysis-class-diagram):

![Biểu đồ lớp phân tích dùng chung M08](../M08_common/diagrams/m08-common-analysis-classes.svg)

Phạm vi thực thể và quan hệ tham gia trong biến thể **Người dùng**:
- **Thực thể chính:** `ReportCase`, `Report`, `ReportEvidence`, `User`, `UserWarningStatus`, `Warning`, `Ban`, `Group` (chỉ khi người bị ban đang là Owner nhóm cần chuyển giao theo M11), `ModerationLog`, `AdminLog`, `Notification`.
- **Quan hệ chính:** `R-M08-01`, `R-M08-02`, `R-M08-05` (`ReportCase` nhắm `User`), `R-M08-07`, `R-M08-08`, `R-M08-09` (`User` có 1 `UserWarningStatus` và nhiều `Warning`/`Ban`), `R-M08-10` (`Warning`/`Ban` gắn `ReportCase`), `R-M08-13` (`ModerationLog`), `R-M08-14` (`AdminLog` gồm cả `REVOKE_MOD_ON_BAN`), `R-M08-15` (`Notification`: `WARNING_ISSUED` / `BANNED` có `appealLink`).

---

## 2. Thiết kế

### 2.1 Trạng thái màn hình (Đã bàn giao vs Đề xuất suy ra)

| Màn hình | Trạng thái | Nguồn | Mô tả cụ thể cho biến thể Người dùng |
|---|---|---|---|
| `SCR-M08-02` | `default`, `empty`, `loading` | **Đã bàn giao** (`SCR-M08-02--*.dc.html`) | Hàng chờ lọc `Người dùng`; hiển thị nhãn `Yêu cầu ban` khi `isBanRequest === true`. |
| `SCR-M08-03` | `target-user` | **Đã bàn giao** (`SCR-M08-03--target-user.dc.html`) | Vụ người dùng khi đang giữ: khung `Biện pháp` có `Cảnh cáo`, `Ban`, `Kết luận: Có xử lý`, `Kết luận: Bác bỏ`. **Lưu ý lệch nguồn artboard:** artboard `SCR-M08-03--target-user` bỏ bớt nút `"Cảnh cáo người báo cáo ác ý"` (khác với `default`, `target-comment`, `target-group`), trong khi `FR-M08-10.04` và `SC-M08-008 E5` cho phép cảnh cáo người báo cáo ác ý trong mọi vụ đang giữ (nếu có báo cáo từ người dùng). Thiết kế giữ nút `"Cảnh cáo người báo cáo ác ý"` trên `CaseActionPanel` khi `reports` có người báo cáo hợp lệ `(đề xuất bổ sung UI khớp FR/SC)`. |
| `SCR-M08-03` | `ban-required`, `ban-active`, `pending`, `held-by-other`, `released`, `concluded`, `target-mod`, `target-admin` | **Đã bàn giao** (`SCR-M08-03--*.dc.html`) | Banner `Vụ có yêu cầu ban` + khóa `Kết luận: Có xử lý` khi `isBanRequest && !hasBanInCase`; vô hiệu nút `Ban` khi đang có ban `ACTIVE` (`ban-active`); vô hiệu nút cảnh cáo/ban đối tượng khi target là Mod (Mod gọi) hoặc Admin (`target-mod`, `target-admin`). |
| `SCR-M08-04` | `warn`, `ban`, `conclude` | **Đã bàn giao** (`SCR-M08-04--*.dc.html`) | Hộp thoại Cảnh cáo, hộp thoại Ban (chọn `Ban theo bậc` / `Ban vĩnh viễn` + lý do) và hộp thoại Kết luận. |
| `SCR-M08-04` | `warn-reporter` | **Đề xuất suy ra** từ `SCR-M08-04--warn` & `FR-M08-10.04` | Dùng lại `CaseDecisionDialog` chế độ `WARN` kèm `Select` chọn người báo cáo (`reporterId`, chỉ liệt kê tài khoản người dùng không phải AI và không phải Mod/Admin tùy vai trò người xử lý). |

### 2.2 Thuộc tính giao diện hiển thị và trạng thái ẩn

#### 2.2.1 Thuộc tính / Control hiển thị (`Visible Controls`)

| Component FE | Control / Prop hiển thị | Kiểu dữ liệu | Nguồn dữ liệu | Hành vi / Sự kiện |
|---|---|---|---|---|
| `CaseTargetView` | `target.user` (`displayName`, `username`, `role`, `status`, `createdAt`, `totalPoints`) | `UserTargetSnapshot` | `CaseDetailView.target` | Hiển thị hồ sơ người dùng bị báo cáo; không có control gỡ avatar/bio (`BR-M08-17`). |
| `CaseAsidePanel` | `subjectSanctionSummary` (`warningCount`, `warningLevel`, `probationEndsAt`, `effectiveBanCount`, `activeBan`) | `SubjectSanctionSummary` | `CaseDetailView.subjectSanctionSummary` | Hiển thị trạng thái chế tài hiện tại và link `Xem trang xử phạt` (`/mod/users/:id`). |
| `CaseActionPanel` | Nút `Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý` | `Button` | `holdState === 'HELD_BY_ME'`, cờ `canWarnTarget`, `canBanTarget`, `hasActiveBan` | `onClick` → mở `CaseDecisionDialog` (`WARN` / `BAN` / `WARN_REPORTER`). |
| `CaseDecisionDialog` (`warn`) | `targetSelect` (chỉ khi `WARN_REPORTER`), `escalationHint`, `reasonTextArea`, `confirmBtn` | `Select`, `InlineAlert`, `TextArea`, `Button` | `CaseDetailView.reports` + state dialog | Kiểm `reason.trim()` bắt buộc; gọi `POST /warnings`. Khi gặp `409 BAN_REQUIRED`, hiển thị gợi ý chuyển nhanh sang hộp thoại `Ban`. |
| `CaseDecisionDialog` (`ban`) | `banKindRadio` (`TEMPORARY` / `PERMANENT`), `durationPreview`, `modRevokeWarning`, `reasonTextArea`, `confirmBtn` | `Radio`, `InlineAlert`, `TextArea`, `Button` | `subjectSanctionSummary` + state dialog | Kiểm `reason.trim()` bắt buộc; gọi `POST /bans`. |

#### 2.2.2 Thuộc tính / Trạng thái ẩn (`Hidden State`)

| Tên trạng thái | Kiểu | Chủ sở hữu | Giá trị khởi tạo | Khi nào reset | Nơi sử dụng |
|---|---|---|---|---|---|
| `caseId` | `number` | `ModReportCasePage` | `Number(useParams().id)` | Khi đổi route | Query & mọi mutation của vụ |
| `dialogState` | `DecisionDialogState \| null` | `ModReportCasePage` | `null` | Khi đóng, thành công `200`, hoặc lỗi mất giữ `409` | Điều khiển mở `CaseDecisionDialog` (`WARN`, `WARN_REPORTER`, `BAN`, `CONCLUDE`) |
| `selectedTargetUserId` | `number \| null` | `CaseDecisionDialog` | `subjectUserId` (khi `WARN`/`BAN`) hoặc reporter đầu tiên (khi `WARN_REPORTER`) | Khi đóng dialog hoặc đổi `kind` | Payload `targetUserId` cho `POST /warnings` hoặc `POST /bans` |
| `banKind` | `'TEMPORARY' \| 'PERMANENT'` | `CaseDecisionDialog` | `'TEMPORARY'` | Khi đóng dialog | Payload `kind` cho `POST /bans` |
| `reason` | `string` | `CaseDecisionDialog` | `''` | Khi đóng dialog | Payload `reason` cho `POST /warnings` / `POST /bans` |
| `fieldError` / `commandError` | `string \| null` | `CaseDecisionDialog` | `null` | Khi sửa input hoặc đóng dialog | Lỗi `400 VALIDATION_FAILED`, `403 FORBIDDEN`, `409 CONFLICT` |
| `wasReleasedNotice` | `boolean` | `ModReportCasePage` | `false` | Đặt `true` khi `409 CASE_NOT_HELD`; reset khi `claim` thành công | Hiển thị `SCR-M08-03--released` |
| `warnMutation.isPending` / `banMutation.isPending` | `boolean` | TanStack Query | `false` | Tự động sau khi request hoàn tất | Khóa nút gửi tránh tạo cảnh cáo/ban trùng |

### 2.3 Danh mục lớp thiết kế theo tầng và ánh xạ thao tác

| Tầng / Module | Lớp thiết kế | Trách nhiệm trong biến thể Người dùng |
|---|---|---|
| **FE — Feature `administration`** | `ModReportsPage`, `ModReportCasePage`, `CaseTargetView`, `CaseAsidePanel`, `CaseActionPanel`, `CaseDecisionDialog`, `AdministrationApi`, `useWarnUserMutation`, `useBanUserMutation` | Điều tra hồ sơ & lịch sử chế tài, mở hộp thoại Cảnh cáo / Ban, xử lý `409 BAN_REQUIRED` (tải lại banner `Vụ có yêu cầu ban`) và đồng bộ cache. |
| **BE — `common`** | `RequestGateFilter`, `ApiExceptionHandler`, `BusinessException`, `ErrorCode`, `ClaimRules` | Cổng bảo mật/vai trò/bảo trì, ánh xạ RFC 9457 (kể cả `409 BAN_REQUIRED` đã commit). |
| **BE — `workflow`** | `ModerationWorkflowController`, `ModerationWorkflowServiceImpl` | Điểm vào `POST /warnings`, `POST /bans`, `POST /conclude`; kiểm soát `TransactionTemplate` để commit non-2xx cho `BAN_REQUIRED` và đẩy SSE/email **sau commit** (`ARCH-001` §5.5). |
| **BE — `administration` (L6)** | `CaseResolutionServiceImpl`, `CaseAccessGuard`, `SanctionServiceImpl`, `WarningEscalationPolicy`, `BanEscalationPolicy`, `AuditService`, `WarningRepository`, `BanRepository`, `ReportCaseRepository` | Khóa vụ, kiểm quyền giữ & phân cấp vai trò, tính leo thang cảnh cáo/ban, lưu `Warning`/`Ban` (có `targetRole`), cập nhật `isBanRequest`, ghi `ModerationLog` (+ `AdminLog`). |
| **BE — `user` (L2)** | `UserQueryService`, `AccountService`, `SessionService`, `UserRepository`, `UserWarningStatusRepository` | Khóa & cập nhật `UserWarningStatus` (`warningCount`, `level`, `probationEndsAt`, `banEndsAt`), đổi `User.status = BANNED`, thu hồi vai trò Mod (`revokeModeratorRole`), thu hồi mọi phiên (`SessionService.revokeAll`). |
| **BE — `group` (L5)** | `OwnerSuccessionService` | Chuyển quyền Owner (hoặc xóa mềm nhóm nếu chỉ còn Owner) cho các nhóm do người bị ban sở hữu (`handleOwnerUnavailable`). |
| **BE — `notification` (L7)** | `NotificationService`, `EmailService`, `SseService` | Tạo thông báo `WARNING_ISSUED` / `BANNED` (kèm `appealLink`), gửi email `BANNED` sau commit, đẩy SSE `session.revoked` + `notification.created` sau commit. |

#### Ánh xạ thao tác phân tích sang lớp thiết kế

| Thao tác | FE Hook / API | BE Controller → Orchestrator / Service | Repository / Entity chịu tác động |
|---|---|---|---|
| `A01..A04` | Xem [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh) | `ModReportController` / `ModerationWorkflowController` | `ReportCase`, `Report`, `ModerationLog`, `AdminLog`, `Notification` |
| `A10` (Cảnh cáo) | `useWarnUserMutation` → `POST /api/v1/mod/reports/{caseId}/warnings` | `ModerationWorkflowController.warnUser` → `ModerationWorkflowServiceImpl.warnUser` → `CaseResolutionServiceImpl` + `AccountService.getWarningStatusForUpdate` + `SanctionServiceImpl.issueWarning` + `AccountService.applyWarningStatus` + `AuditService` + `NotificationService` + `SseService` | `ReportCase` (`lastHolderActionAt`, và `isBanRequest=true` nếu `HEAVY` **commit non-2xx**), `Warning` (INSERT), `UserWarningStatus` (UPDATE), `ModerationLog` (+ `AdminLog`), `Notification` (`WARNING_ISSUED` có `appealLink`) |
| `A11` (Ban) | `useBanUserMutation` → `POST /api/v1/mod/reports/{caseId}/bans` | `ModerationWorkflowController.banUser` → `ModerationWorkflowServiceImpl.banUser` → `CaseResolutionServiceImpl` + `SanctionServiceImpl.issueBan` + `AccountService.changeStatus` (+ `revokeModeratorRole`) + `SessionService.revokeAll` + `OwnerSuccessionService.handleOwnerUnavailable` + `AuditService` + `NotificationService` + `EmailService` + `SseService` | `ReportCase` (`lastHolderActionAt`), `Ban` (INSERT `ACTIVE`), `User` (`status=BANNED`, có thể `role=USER`), `UserWarningStatus` (`banEndsAt`), `Session` (`revokedAt`), `Group` / `GroupMember` (nếu Owner), `ModerationLog` (+ `AdminLog` gồm `REVOKE_MOD_ON_BAN`), `Notification` (`BANNED` có `appealLink`) |

### 2.4 Ánh xạ mô hình dữ liệu (CD / DB), giả định và phụ thuộc

| Thực thể / Bảng (`CD` / `DB`) | Trường trọng yếu của biến thể Người dùng | Ghi chú & Phụ thuộc (`DEP-DB-M08-v0.5`) |
|---|---|---|
| `ReportCase` (`report_cases`, `DB-M08`) | `id`, `target_type='USER'`, `reported_user_id`, `status`, `holder_id`, `last_holder_action_at`, `is_ban_request` | `is_ban_request` đã có trong `DB-M08` v1.0. Chờ chỉ mục duy nhất một phần `report_cases(reported_user_id) WHERE status = 'OPEN' AND reported_user_id IS NOT NULL`. |
| `UserWarningStatus` (`user_warning_statuses`) | `user_id`, `warning_count`, `level`, `probation_ends_at`, **`ban_ends_at`** *(chờ thêm)* | **Phụ thuộc `downstream-changes.md` §1.1 & §2:** chờ thêm cột `ban_ends_at timestamptz` và chuyển quyền sở hữu bảng/thực thể từ `administration` sang module `user` (`AccountService` khóa/cập nhật). |
| `Warning` (`warnings`, `DB-M08`) | `id`, `user_id`, `issued_by_id`, `report_case_id`, `reason`, `is_issued_by_ai`, `status`, `level_after`, **`target_role`** *(chờ thêm)* | **Phụ thuộc `downstream-changes.md` §1.1:** chờ thêm `target_role varchar(30) NOT NULL` lưu vai trò người bị cảnh cáo tại thời điểm phạt để M09 phân thẩm quyền khiếu nại. |
| `Ban` (`bans`, `DB-M08`) | `id`, `banned_user_id`, `banned_by_id`, `report_case_id`, `kind`, `duration`, `reason`, `status`, `ends_at`, **`target_role`** *(chờ thêm)* | **Phụ thuộc `downstream-changes.md` §1.1 & §1.3:** chờ thêm `target_role varchar(30) NOT NULL` và chỉ mục duy nhất một phần `bans(banned_user_id) WHERE status = 'ACTIVE'` chống tạo hai ban hiệu lực song song. |
| **Quy ước phạm vi `is_ban_request` khi cảnh cáo người báo cáo ác ý** | Khi người báo cáo ác ý đang ở mức `HEAVY` (`SC-M08-008 E5`) | Không tạo cảnh cáo thứ 7 và trả `409 BAN_REQUIRED`. Chỉ đặt `report_cases.is_ban_request = true` trên vụ hiện hành khi `targetUserId == caseSubjectUserId` `(đề xuất bảo vệ ngữ nghĩa)` để tránh khóa nhầm nút `Kết luận: Có xử lý` của vụ đang nhắm một người khác. |
