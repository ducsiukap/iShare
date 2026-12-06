<!-- [Vietnamese Doc] Thiết kế chi tiết biến thể M08_user-report — Xử lý báo cáo vi phạm đối với Người dùng. -->

# Thiết kế chi tiết: M08 — Xử lý báo cáo vi phạm (Biến thể Người dùng)

Tài liệu này đặc tả hợp đồng API, cấu trúc lớp server, thứ tự thực thi (bao gồm giao dịch **commit non-2xx** cho `409 BAN_REQUIRED` và các hiệu ứng phụ sau commit cho Ban), sơ đồ tuần tự và ma trận kiểm chứng cho biến thể **Người dùng (`targetType = USER`)** cũng như hai lệnh chế tài tài khoản dùng chung `POST /warnings` và `POST /bans`. Các giai đoạn dùng chung (`S1`, `S2`, `S3`, `S5`) nằm tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phạm vi nhánh và truy vết sang yêu cầu

| Nhánh nghiệp vụ | Yêu cầu FR / BR | Kịch bản SC / US | Thao tác |
|---|---|---|---|
| Hàng chờ lọc Người dùng, mở chi tiết hồ sơ + lịch sử cảnh cáo/ban, nhận xử lý vụ | `FR-M08-02.*`, `03.*`, `04.*`; `BR-M08-06..09`, `17`, `46` | `SC-M08-002`, `SC-M08-003`; `UC-M08-021`, `003`, `004` | `A01`, `A02`, `A03` ([M08_common](../M08_common/detail.md)) |
| Cảnh cáo đối tượng hoặc người báo cáo ác ý (leo thang 1–6, thử thách 90 ngày, `HEAVY` → **commit** `is_ban_request = true` + trả `409 BAN_REQUIRED`) | `FR-M08-08.01..06`, `FR-M08-10.01..06`; `BR-M08-01..03`, `20..22` | `SC-M08-004` (`E8`, `E23`), `SC-M08-008` (`M1–M2`, `E1–E17`); `UC-M08-009` | `A10` |
| Ban đối tượng (leo thang 30d/90d/vĩnh viễn hoặc `Ban vĩnh viễn` thủ công, khóa trùng `ACTIVE`, thu hồi phiên, thu hồi vai trò Mod nếu Admin ban Mod, chuyển Owner nhóm M11, app + email + SSE `session.revoked`) | `FR-M08-09.01..07`, `FR-M08-11.01..08`; `BR-M08-01..03`, `23..27` | `SC-M08-004` (`E9–E10`, `E24–E25`), `SC-M08-010` (`M1–M2`, `E1–E14`); `UC-M08-011` | `A11` |
| Kết luận vụ Người dùng (`ACTION_TAKEN` có `appealLink` / `DISMISSED`, chặn `ACTION_TAKEN` nếu còn `isBanRequest` chưa ban) | `FR-M08-05.01..12`; `BR-M08-12..14` | `SC-M08-004` (`M5–M6`), `SC-M08-005` (`E6`); `UC-M08-005` | `A04` ([M08_common](../M08_common/detail.md)) |

---

## 2. Biểu đồ lớp thiết kế

### 2.1 Biểu đồ lớp phía client

Biểu đồ lớp giao diện phía client dùng chung nằm tại [M08_common §6.2](../M08_common/detail.md#62-biểu-đồ-lớp-phía-client-dùng-chung-canonical-client-class-diagram):

![Biểu đồ lớp thiết kế phía client dùng chung M08](../M08_common/diagrams/m08-common-client-classes.svg)

Điểm gắn kết đặc thù của biến thể **Người dùng**:
- `CaseTargetView` hiển thị hồ sơ tài khoản bị báo cáo (`target.kind === 'USER'`), không hiển thị nút sửa/gỡ avatar hay bio (`BR-M08-17`).
- `CaseDecisionDialog` hỗ trợ hai chế độ đặc thù: `WARN` / `WARN_REPORTER` (chọn `targetUserId` + nhập `reason`, hiển thị bậc cảnh cáo dự kiến; khi gặp `409 BAN_REQUIRED` tự tải lại vụ để bật banner `Vụ có yêu cầu ban` và gợi ý chuyển sang hộp `Ban`) và `BAN` (chọn `BanKind` `TEMPORARY` / `PERMANENT` + nhập `reason`, hiện cảnh báo thu hồi vai trò Mod nếu Admin đang ban Mod).

### 2.2 Biểu đồ lớp phía server

Sơ đồ dưới đây hợp nhất các lớp server tham gia hai lệnh `POST /warnings` và `POST /bans`, tuân thủ nghiêm ranh giới tầng `ARCH-001` §5.2 (`workflow` điều phối trực tiếp `administration` L6, `user` L2, `group` L5 và `notification` L7; không dùng Spring events / `@Async`):

```mermaid
classDiagram
    direction TB

    class ModerationWorkflowController {
        <<controller>>
        -ModerationWorkflowService workflowService
        +warnUser(long caseId, WarnUserRequest req) WarningResponse
        +banUser(long caseId, BanUserRequest req) BanResponse
        +conclude(long caseId, ConcludeCaseRequest req) CaseConcludedResponse
    }

    class WarnUserRequest {
        <<dto>>
        +long targetUserId
        +String reason
    }

    class BanUserRequest {
        <<dto>>
        +long targetUserId
        +BanKind kind
        +String reason
    }

    class WarningResponse {
        <<dto>>
        +long warningId
        +long caseId
        +long targetUserId
        +int warningCount
        +WarningLevel levelAfter
        +Instant probationEndsAt
    }

    class BanResponse {
        <<dto>>
        +long banId
        +long caseId
        +long targetUserId
        +BanKind kind
        +BanDuration duration
        +Instant endsAt
        +boolean modRoleRevoked
    }

    class ModerationWorkflowServiceImpl {
        <<service>>
        -TransactionTemplate tx
        -CaseResolutionService caseResolutionService
        -SanctionService sanctionService
        -AccountService accountService
        -SessionService sessionService
        -OwnerSuccessionService ownerSuccessionService
        -AuditService auditService
        -NotificationService notificationService
        -EmailService emailService
        -SseService sseService
        +warnUser(CurrentUser actor, long caseId, long targetUserId, String reason) WarningResponse
        +banUser(CurrentUser actor, long caseId, long targetUserId, BanKind kind, String reason) BanResponse
    }

    class CaseResolutionServiceImpl {
        <<service>>
        -ReportCaseRepository reportCaseRepository
        -ReportRepository reportRepository
        -CaseAccessGuard caseAccessGuard
        +lockAndVerifyHeld(CurrentUser actor, long caseId, Instant now) HeldCaseContext
        +requireValidSanctionTarget(HeldCaseContext ctx, CurrentUser actor, UserSummary target, boolean isBan) void
        +markBanRequest(long caseId) void
    }

    class SanctionServiceImpl {
        <<service>>
        -WarningRepository warningRepository
        -BanRepository banRepository
        -WarningEscalationPolicy warningPolicy
        -BanEscalationPolicy banPolicy
        +createWarning(long targetUserId, Role targetRole, long actorId, long caseId, WarningLevel levelAfter, String reason, Instant now) Warning
        +createBan(long targetUserId, Role targetRole, long actorId, long caseId, BanKind kind, String reason, Instant now) Ban
    }

    class WarningEscalationPolicy {
        <<policy>>
        +evaluate(UserWarningStatus status, Instant now) WarningEvaluation
    }

    class BanEscalationPolicy {
        <<policy>>
        +resolveDuration(BanKind kind, int effectiveBanCount, Instant now) BanTerm
    }

    class AccountService {
        <<service>>
        -UserRepository userRepository
        -UserWarningStatusRepository warningStatusRepository
        +getWarningStatusForUpdate(long userId) UserWarningStatus
        +applyWarningStatus(long userId, int count, WarningLevel level, Instant probationEndsAt) void
        +changeStatus(long userId, AccountStatus status, Instant banEndsAt) void
        +revokeModeratorRole(long userId) void
    }

    class SessionService {
        <<service>>
        +revokeAll(long userId) void
    }

    class OwnerSuccessionService {
        <<service>>
        +handleOwnerUnavailable(long userId) int
    }

    class AuditService {
        <<service>>
        +moderation(ModerationEntry entry) void
        +both(ModerationEntry modEntry, AdminEntry adminEntry) void
        +admin(AdminEntry adminEntry) void
    }

    class NotificationService {
        <<service>>
        +notify(long recipientId, NotificationEventType type, NotificationPayload payload) NotificationView
    }

    class EmailService {
        <<service>>
        +sendBanNotification(String email, BanEmailPayload payload) void
    }

    class SseService {
        <<service>>
        +send(long userId, String eventName, Object data) void
    }

    class WarningRepository {
        <<repository>>
        +save(Warning warning) Warning
    }

    class BanRepository {
        <<repository>>
        +existsActiveByBannedUserId(long userId) boolean
        +countEffectiveBans(long userId) int
        +save(Ban ban) Ban
    }

    class UserWarningStatus {
        <<entity>>
        +long userId
        +int warningCount
        +WarningLevel level
        +Instant probationEndsAt
        +Instant banEndsAt
    }

    class Warning {
        <<entity>>
        +long id
        +long userId
        +long issuedById
        +Long reportCaseId
        +Role targetRole
        +WarningLevel levelAfter
        +String reason
        +WarningStatus status
        +Instant issuedAt
    }

    class Ban {
        <<entity>>
        +long id
        +long bannedUserId
        +long bannedById
        +Long reportCaseId
        +Role targetRole
        +BanKind kind
        +BanDuration duration
        +BanStatus status
        +Instant endsAt
        +String reason
    }

    ModerationWorkflowController --> ModerationWorkflowServiceImpl : delegates
    ModerationWorkflowController ..> WarnUserRequest : validates
    ModerationWorkflowController ..> BanUserRequest : validates
    ModerationWorkflowController ..> WarningResponse : returns
    ModerationWorkflowController ..> BanResponse : returns
    ModerationWorkflowServiceImpl --> CaseResolutionServiceImpl : locks case
    ModerationWorkflowServiceImpl --> SanctionServiceImpl : persists sanctions
    ModerationWorkflowServiceImpl --> AccountService : updates user status
    ModerationWorkflowServiceImpl --> SessionService : revokes sessions
    ModerationWorkflowServiceImpl --> OwnerSuccessionService : transfers owned groups
    ModerationWorkflowServiceImpl --> AuditService : logs actions
    ModerationWorkflowServiceImpl --> NotificationService : saves notifications
    ModerationWorkflowServiceImpl --> EmailService : sends email post commit
    ModerationWorkflowServiceImpl --> SseService : pushes events post commit
    SanctionServiceImpl --> WarningEscalationPolicy : computes level
    SanctionServiceImpl --> BanEscalationPolicy : computes duration
    SanctionServiceImpl --> WarningRepository : saves warning
    SanctionServiceImpl --> BanRepository : checks and saves ban
    WarningRepository ..> Warning : manages
    BanRepository ..> Ban : manages
    AccountService ..> UserWarningStatus : locks and updates
```

![Biểu đồ lớp thiết kế phía server — biến thể Người dùng](diagrams/m08-user-server-classes.svg)

---

## 3. Hợp đồng API, ví dụ payload JSON và lỗi RFC 9457

### 3.1 `POST /api/v1/mod/reports/{caseId}/warnings` (Cảnh cáo đối tượng / người báo cáo ác ý)

Request JSON:
```json
{
  "targetUserId": 308,
  "reason": "Tài khoản liên tục gửi bình luận công kích cá nhân nhiều thành viên."
}
```

Response `200 OK` (mức hiện tại `< HEAVY`):
```json
{
  "warningId": 512,
  "caseId": 88,
  "targetUserId": 308,
  "warningCount": 3,
  "levelAfter": "MEDIUM",
  "probationEndsAt": "2027-03-06T03:30:00Z"
}
```

Response **`409 BAN_REQUIRED` (đã commit `report_cases.is_ban_request = true`, tương đương `WARNING_LEVEL_HEAVY`)**:
```json
{
  "type": "about:blank",
  "title": "Người dùng đã ở mức cảnh cáo Nặng — cần ban",
  "status": 409,
  "detail": "Tài khoản #308 đã có 6 cảnh cáo (mức Nặng). Hệ thống không thêm cảnh cáo thứ 7 và đã gắn cờ yêu cầu ban cho vụ #88.",
  "instance": "/api/v1/mod/reports/88/warnings",
  "code": "BAN_REQUIRED",
  "caseId": 88,
  "userId": 308,
  "isBanRequest": true
}
```

### 3.2 `POST /api/v1/mod/reports/{caseId}/bans` (Ban leo thang hoặc Ban vĩnh viễn)

Request JSON:
```json
{
  "targetUserId": 308,
  "kind": "TEMPORARY",
  "reason": "Tái phạm nghiêm trọng sau khi đạt mức cảnh cáo Nặng (6 lần)."
}
```

Response `200 OK`:
```json
{
  "banId": 79,
  "caseId": 88,
  "targetUserId": 308,
  "kind": "TEMPORARY",
  "duration": "DAYS_30",
  "endsAt": "2027-01-05T03:35:00Z",
  "modRoleRevoked": false
}
```

### 3.3 Ví dụ lỗi RFC 9457 (`409 CONFLICT` — người dùng đang có ban `ACTIVE`)

```json
{
  "type": "about:blank",
  "title": "Tài khoản đang bị ban",
  "status": 409,
  "detail": "Tài khoản #308 đang có lệnh ban hiệu lực nên không thể tạo thêm lệnh ban chồng.",
  "instance": "/api/v1/mod/reports/88/bans",
  "code": "CONFLICT"
}
```

---

## 4. Bảng thực thi theo thứ tự lời gọi

Bảng dưới mô tả thứ tự gọi thực tế cho **hai lệnh chế tài trọng yếu**, nhấn mạnh **ranh giới commit non-2xx** của Cảnh cáo mức `HEAVY` và **ca lỗi rollback** khi Ban gặp tài khoản đang bị ban:

| Bước | Thành phần gọi → nhận | Hành động thực thi | Trạng thái DB / Giao dịch | Phản hồi HTTP & UI |
|---|---|---|---|---|
| 1 | `Client` → `RequestGateFilter` | Kiểm JWT, `sid`, vai trò DB hiện hành, `MAINTENANCE`. | Chỉ đọc. | `401 TOKEN_EXPIRED` → `refreshOnce()`; `503 MAINTENANCE` (Mod). |
| 2 | `ModerationWorkflowController` → `ModerationWorkflowServiceImpl.warnUser` | Kiểm `@Valid WarnUserRequest`, gọi `tx.execute(...)` (phương thức công khai **không** gắn `@Transactional` để kiểm soát commit non-2xx và đẩy SSE sau commit). | Bắt đầu giao dịch DB. | Thiếu `reason` → `400 VALIDATION_FAILED`, giữ dialog & nội dung đã nhập. |
| 3 | `CaseResolutionServiceImpl` → `ReportCaseRepository.findByIdForUpdate` + `CaseAccessGuard` | Khóa `ReportCase`, kiểm `BR-M08-46`, `OPEN`, giữ hợp lệ 30 phút, `touchHold(now)`. Kiểm `targetUserId` thuộc đối tượng vụ hoặc người báo cáo người dùng (`!isAiCreated`), kiểm phân cấp vai trò (`Mod` không phạt `Mod`/`Admin`; `Admin` không phạt `Admin`/`self`). | `SELECT ... FOR UPDATE` trên `report_cases`. | Vi phạm vai trò → rollback, `403 FORBIDDEN`; tự nhả 30 phút → rollback, `409 CASE_NOT_HELD`. |
| 4 | `ModerationWorkflowServiceImpl` → `AccountService.getWarningStatusForUpdate` + `WarningEscalationPolicy.evaluate` | Khóa bi quan `user_warning_statuses` của `targetUserId` (tránh hai Mod cảnh cáo đồng thời sai bậc). Xét hết hạn thử thách 90 ngày rồi đánh giá bậc hiện tại. | `SELECT ... FOR UPDATE` trên `user_warning_statuses`. | **Ca lỗi đặc biệt — Committed non-2xx (`HEAVY`, `count == 6`):** gọi `reportCase.markBanRequest()` (nếu `targetUserId == caseSubjectUserId`), `tx.execute(...)` trả kết quả `WarnTxOutcome.BanRequired` → **DB COMMIT `is_ban_request = true` và `last_holder_action_at`** (không tạo cảnh cáo thứ 7). Sau khi giao dịch đã commit, `warnUser` ném `BusinessException(BAN_REQUIRED)` → `ApiExceptionHandler` trả `409 BAN_REQUIRED`. FE tải lại vụ thấy banner `Vụ có yêu cầu ban` và gợi ý mở hộp `Ban`. |
| 5 | *(Nhánh `< HEAVY`)* `SanctionServiceImpl.createWarning` + `AccountService.applyWarningStatus` + `AuditService` + `NotificationService` | Lưu `Warning(targetRole, levelAfter, caseId)`, cập nhật `user_warning_statuses(warningCount+1, levelAfter, now+90d)`, ghi `ModerationLog(WARN)` (+ `AdminLog(WARN)` nếu Admin), lưu `Notification(WARNING_ISSUED, appealLink)`. | Commit giao dịch (`INSERT warnings`, `UPDATE user_warning_statuses`, `UPDATE report_cases`, `INSERT logs`, `INSERT notifications`). | Sau commit: đẩy SSE `notification.created` + `notification.unread-count`. Trả `200 OK WarningResponse`; FE đóng dialog, invalidate cache vụ. |
| 6 | *(Lệnh Ban — `POST /bans`)* `ModerationWorkflowServiceImpl.banUser` → `CaseResolutionServiceImpl` → `AccountService.getWarningStatusForUpdate` → `BanRepository.existsActiveByBannedUserId` | Khóa `ReportCase` (`touchHold`), kiểm quyền & phân cấp vai trò, khóa `user_warning_statuses`, kiểm tra người dùng chưa có ban `ACTIVE` (bảo vệ tầng 2 bằng partial unique index `bans(banned_user_id) WHERE status='ACTIVE'`). | `SELECT ... FOR UPDATE` trên `report_cases`, `user_warning_statuses`. | **Ca lỗi rollback ngay sau `touchHold`:** nếu đã có ban `ACTIVE` → ném `BusinessException(CONFLICT)` → **rollback toàn bộ** (kể cả `touchHold`, không thu hồi phiên, không chuyển Owner, không ghi log), HTTP `409 CONFLICT`; FE tải lại vụ về trạng thái `ban-active`. |
| 7 | `SanctionServiceImpl.createBan` + `AccountService.changeStatus` (+ `revokeModeratorRole`) + `SessionService.revokeAll` + `OwnerSuccessionService.handleOwnerUnavailable` + `AuditService` + `NotificationService` | Tính thời hạn (`30d/90d/PERMANENT` theo số ban hiệu lực không tính ban đã gỡ khiếu nại, hoặc `PERMANENT` thủ công), lưu `Ban(targetRole)`, đặt `User.status = BANNED` và `user_warning_statuses.ban_ends_at`, nếu target là Mod thì đổi `role = USER` + `AuditService.admin(REVOKE_MOD_ON_BAN)`, thu hồi mọi phiên, chuyển Owner nhóm M11, ghi audit `BAN`, lưu thông báo `BANNED` (có `appealLink`). | **Commit nguyên tử** toàn bộ DB trong 1 giao dịch. | Nếu bất kỳ bước nào trước commit lỗi (kể cả vi phạm unique index `ACTIVE`) → rollback toàn bộ. |
| 8 | *(Sau commit Ban)* `SseService.send` + `EmailService.sendBanNotification` | Ngoài `TransactionTemplate`: đẩy SSE `session.revoked` (đá mọi tab đang mở của người bị ban), đẩy `notification.created` và gửi email `BANNED` (có `appealLink`). | DB đã commit; lỗi SMTP/SSE được ghi log và **không** rollback lệnh ban. | Trả `200 OK BanResponse`. FE đóng dialog, cập nhật `Đã áp dụng: Ban ...`, mở khóa nút `Kết luận: Có xử lý`. Nếu mất mạng sau commit → lệnh ban đã hiệu lực, FE tải lại vụ để đồng bộ. |

---

## 5. Biểu đồ tuần tự chi tiết

### 5.1 Phía client

Luồng phía client dùng chung cho mở hàng chờ, mở chi tiết, nhận xử lý, mở hộp thoại Cảnh cáo / Ban và kết luận vụ tại [M08_common §7](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung):

![Biểu đồ tuần tự phía client — hàng chờ, mở chi tiết và nhận xử lý](../M08_common/diagrams/m08-common-fe-queue-open-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModReportsPage` — `Mở /mod/reports hoặc đổi bộ lọc`
2. `ModReportsPage` → `ModReportsPage` — `Đọc query params (targetType, source, page)`
3. `ModReportsPage` → `AdministrationApi` — `getReportCases(filter)`
4. `AdministrationApi` → `SharedApi.apiFetch` — `apiFetch('/mod/reports', GET, query)`
5. `SharedApi.apiFetch` → `Server` — `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20`
6. `Server` → `SharedApi.apiFetch` — `401 problem+json (TOKEN_EXPIRED)` · Nhánh `401 TOKEN_EXPIRED`
7. `SharedApi.apiFetch` → `AuthStore` — `refreshOnce()`
8. `AuthStore` → `SharedApi.apiFetch` — `true (accessToken mới)`
9. `SharedApi.apiFetch` → `Server` — `Gửi lại GET /api/v1/mod/reports`
10. `Server` → `SharedApi.apiFetch` — `PagedResult<CaseRowView>` · Nhánh `200 OK`
11. `SharedApi.apiFetch` → `AdministrationApi` — `decoded page`
12. `AdministrationApi` → `ModReportsPage` — `CaseRowView[] + totalItems`
13. `ModReportsPage` → `ModReportsPage` — `Hiển thị DataTable (hoặc EmptyState nếu rỗng)`
14. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `403 FORBIDDEN hoặc 503 MAINTENANCE`
15. `SharedApi.apiFetch` → `ModReportsPage` — `ApiError(code) / emitGlobal`
   - Ngữ cảnh: `Chuyển ErrorState hoặc AppGate MaintenancePage`
16. `Mod/Admin` → `ModReportsPage` — `Bấm dòng vụ K81`
17. `ModReportsPage` → `ModReportCasePage` — `navigate('/mod/reports/81')`
18. `ModReportCasePage` → `AdministrationApi` — `getReportCase(81)`
19. `AdministrationApi` → `SharedApi.apiFetch` — `apiFetch('/mod/reports/81', GET)`
20. `SharedApi.apiFetch` → `Server` — `GET /api/v1/mod/reports/81`
21. `Server` → `SharedApi.apiFetch` — `CaseDetailView` · Nhánh `200 OK`
22. `SharedApi.apiFetch` → `AdministrationApi` — `decoded detail`
23. `AdministrationApi` → `ModReportCasePage` — `CaseDetailView (holdState, target, reports, history, metrics)`
24. `ModReportCasePage` → `CaseHoldBar` — `render(holdState, holderName)`
   - Ngữ cảnh: Nhánh `200 OK` → `holdState = HELD_BY_OTHER` · `Chỉ đọc, nút Nhận xử lý tắt, ẩn CaseActionPanel`
   - Ngữ cảnh: Nhánh `200 OK` → `holdState = RESOLVED` · `Chỉ đọc, hiện khối kết luận đã lưu`
25. `Mod/Admin` → `CaseHoldBar` — `Bấm Nhận xử lý` · Nhánh `200 OK` → `holdState = UNHELD`
   - Ngữ cảnh: `Hiện nút Nhận xử lý đang bật`
26. `CaseHoldBar` → `ModReportCasePage` — `onClaim()`
27. `ModReportCasePage` → `ModReportCasePage` — `setClaimBusy(true)`
28. `ModReportCasePage` → `AdministrationApi` — `claimCase(81)`
29. `AdministrationApi` → `SharedApi.apiFetch` — `apiFetch('/mod/reports/81/claim', POST)`
30. `SharedApi.apiFetch` → `Server` — `POST /api/v1/mod/reports/81/claim`
31. `Server` → `SharedApi.apiFetch` — `ClaimResponse` · Nhánh `200 OK` → `holdState = UNHELD` → `200 OK`
32. `SharedApi.apiFetch` → `AdministrationApi` — `decoded ClaimResponse`
33. `AdministrationApi` → `ModReportCasePage` — `ClaimResponse`
34. `ModReportCasePage` → `ModReportCasePage` — `clearReleasedNotice(), invalidateCaseQueries(81), showToast(success)`
35. `Server` → `SharedApi.apiFetch` — `409 problem+json` · Nhánh `200 OK` → `holdState = UNHELD` → `409 CASE_HELD_BY_OTHER hoặc CASE_ALREADY_CONCLUDED`
36. `SharedApi.apiFetch` → `AdministrationApi` — `ApiError(code)`
37. `AdministrationApi` → `ModReportCasePage` — `ApiError(code)`
38. `ModReportCasePage` → `ModReportCasePage` — `invalidateCaseQueries(81), showToast(warning)`
39. `ModReportCasePage` → `ModReportCasePage` — `finally setClaimBusy(false)` · Nhánh `200 OK` → `holdState = UNHELD`
40. `Server` → `SharedApi.apiFetch` — `404 problem+json` · Nhánh `404 NOT_FOUND (vụ tự thân, vụ về Mod khác hoặc không tồn tại)`
41. `SharedApi.apiFetch` → `ModReportCasePage` — `ApiError(NOT_FOUND)`
   - Ngữ cảnh: `Hiển thị ErrorState (SCR-SHARED-04 not-found)`

<!-- sequence-steps:end -->

![Biểu đồ tuần tự phía client — mở hộp thoại biện pháp và kết luận vụ](../M08_common/diagrams/m08-common-fe-measure-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Chọn một biện pháp hoặc nút Kết luận`
2. `CaseActionPanel` → `ModReportCasePage` — `onCommand(kind, preset)`
3. `ModReportCasePage` → `ModReportCasePage` — `setDialogState(kind, preset)`
4. `ModReportCasePage` → `CaseDecisionDialog` — `render(open=true, kind, preset)`
5. `Mod/Admin` → `CaseDecisionDialog` — `Chọn hình thức/đối tượng (nếu có) và nhập lý do, bấm xác nhận`
6. `CaseDecisionDialog` → `CaseDecisionDialog` — `validateInput(kind, selectedOption, reason.trim)`
7. `CaseDecisionDialog` → `CaseDecisionDialog` — `setFieldError("Vui lòng nhập lý do")` · Nhánh `Thiếu lý do hoặc lựa chọn bắt buộc`
   - Ngữ cảnh: `Giữ hộp thoại, chặn gửi HTTP`
8. `CaseDecisionDialog` → `ModReportCasePage` — `onSubmit(input)` · Nhánh `Hợp lệ`
9. `ModReportCasePage` → `ModReportCasePage` — `setIsMutating(true), setCommandError(null)`
10. `ModReportCasePage` → `AdministrationApi` — `gọi hàm API tương ứng (measure hoặc concludeCase)`
11. `AdministrationApi` → `SharedApi.apiFetch` — `apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)`
12. `SharedApi.apiFetch` → `Server` — `POST /api/v1/mod/reports/{caseId}/{command}`
13. `Server` → `SharedApi.apiFetch` — `MeasureResponse hoặc CaseConcludedResponse` · Nhánh `Hợp lệ` → `200 OK hoặc 201 Created`
14. `SharedApi.apiFetch` → `AdministrationApi` — `decoded response`
15. `AdministrationApi` → `ModReportCasePage` — `result`
16. `ModReportCasePage` → `CaseDecisionDialog` — `close()`
17. `ModReportCasePage` → `ModReportCasePage` — `invalidateCaseQueries(caseId), showToast(success)`
   - Ngữ cảnh: `Biện pháp xong vụ vẫn OPEN, Kết luận xong chuyển trạng thái concluded`
18. `Server` → `SharedApi.apiFetch` — `409 problem+json (BAN_REQUIRED, isBanRequest=true)` · Nhánh `Hợp lệ` → `409 BAN_REQUIRED (đã commit is_ban_request=true trên server)`
19. `SharedApi.apiFetch` → `AdministrationApi` — `ApiError(BAN_REQUIRED)`
20. `AdministrationApi` → `ModReportCasePage` — `ApiError(BAN_REQUIRED)`
21. `ModReportCasePage` → `CaseDecisionDialog` — `close()`
22. `ModReportCasePage` → `ModReportCasePage` — `invalidateCaseQueries(caseId), showToast(warning)`
   - Ngữ cảnh: `Tải lại vụ với InlineAlert Yêu cầu ban, gợi ý mở hộp Ban`
23. `Server` → `SharedApi.apiFetch` — `409 problem+json` · Nhánh `Hợp lệ` → `409 CASE_NOT_HELD (tự nhả 30 phút) hoặc CASE_HELD_BY_OTHER / CASE_ALREADY_CONCLUDED`
24. `SharedApi.apiFetch` → `AdministrationApi` — `ApiError(code)`
25. `AdministrationApi` → `ModReportCasePage` — `ApiError(code)`
26. `ModReportCasePage` → `CaseDecisionDialog` — `close()`
27. `ModReportCasePage` → `ModReportCasePage` — `setWasReleasedNotice(code == CASE_NOT_HELD), invalidateCaseQueries(caseId)`
   - Ngữ cảnh: `Hiện trạng thái released, held-by-other hoặc concluded`
28. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `Hợp lệ` → `400 VALIDATION_FAILED, 403 FORBIDDEN hoặc 409 CONFLICT`
29. `SharedApi.apiFetch` → `AdministrationApi` — `ApiError(code, errors)`
30. `AdministrationApi` → `ModReportCasePage` — `ApiError(code, errors)`
31. `ModReportCasePage` → `CaseDecisionDialog` — `showFieldOrServerError(code, errors)`
   - Ngữ cảnh: `Giữ hộp thoại và lý do đã nhập để sửa`
32. `ModReportCasePage` → `ModReportCasePage` — `finally setIsMutating(false)` · Nhánh `Hợp lệ`

<!-- sequence-steps:end -->

### 5.2 Phía server

Các giai đoạn hàng chờ, mở chi tiết, nhận xử lý (`S1–S3`) và kết luận vụ (`S5`) dùng chung tại [M08_common §8](../M08_common/detail.md#8-sơ-đồ-tuần-tự-phía-server-dùng-chung):
- [Sơ đồ tuần tự server — S1/S2/S3](../M08_common/diagrams/m08-common-be-queue-open-claim-sequence.svg)
- [Sơ đồ tuần tự server — S5 Kết luận vụ](../M08_common/diagrams/m08-common-be-conclude-sequence.svg)

#### 5.2.1 Cảnh cáo người dùng / người báo cáo ác ý (`POST /api/v1/mod/reports/{caseId}/warnings`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant AS as AccountService
    participant SS as SanctionServiceImpl
    participant AU as AuditService
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}
    C->>C: lấy CurrentUser, kiểm @Valid WarnUserRequest
    C->>W: warnUser(actor, caseId, targetUserId, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, now)
    CS->>CS: khóa ReportCase, kiểm BR-M08-46, OPEN, giữ 30 phút và touchHold(now)
    CS->>CS: requireValidSanctionTarget(ctx, actor, target, isBan=false)
    break Mất quyền giữ, đã đóng hoặc vi phạm phân cấp vai trò (Mod phạt Mod/Admin, phạt AI)
        CS-->>W: ném BusinessException(403 / 404 / 409)
        Note over W,HTTP: Giao dịch rollback hoàn toàn, ApiExceptionHandler trả ProblemDetail
        W-->>HTTP: 403 / 404 / 409 ProblemDetail
    end
    W->>AS: getWarningStatusForUpdate(targetUserId)
    AS-->>W: UserWarningStatus (khóa PESSIMISTIC_WRITE)
    W->>SS: evaluateEscalation(warningStatus, now)
    Note over SS: Nếu probationEndsAt <= now thì reset đếm về 0 trước khi kiểm bậc
    alt Đang ở mức HEAVY (effectiveCount == 6)
        opt targetUserId == caseSubjectUserId
            W->>CS: markBanRequest(caseId)
            Note over W,CS: Đặt report_cases.is_ban_request=true, không tạo cảnh cáo thứ 7
        end
        W->>W: COMMIT giao dịch (tx.execute trả WarnTxOutcome.BanRequired)
        W-->>W: ném BusinessException(BAN_REQUIRED, caseId, targetUserId, isBanRequest)
        Note over W,HTTP: Giao dịch ĐÃ COMMIT trước khi ApiExceptionHandler ánh xạ sang 409 BAN_REQUIRED
        W-->>HTTP: 409 BAN_REQUIRED ProblemDetail (committed non-2xx)
    else effectiveCount < 6 (mức mới LIGHT / MEDIUM / HEAVY)
        W->>SS: createWarning(targetUserId, targetRole, actorId, caseId, levelAfter, reason, now)
        SS-->>W: Warning
        W->>AS: applyWarningStatus(targetUserId, nextCount, levelAfter, now + 90d)
        alt actor là ADMIN
            W->>AU: both(ModerationEntry(WARN), AdminEntry(WARN))
        else actor là MODERATOR
            W->>AU: moderation(ModerationEntry(WARN))
        end
        W->>NS: notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)
        W->>W: COMMIT giao dịch
        W->>SSE: send(targetUserId, notification.created + notification.unread-count)
        W-->>C: WarningResponse
        C-->>HTTP: 200 OK WarningResponse
    end
```

![Biểu đồ tuần tự phía server — cảnh cáo người dùng và nhánh committed non-2xx BAN_REQUIRED](diagrams/m08-user-be-warn-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, kiểm @Valid WarnUserRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warnUser(actor, caseId, targetUserId, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, now)`
6. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `khóa ReportCase, kiểm BR-M08-46, OPEN, giữ 30 phút và touchHold(now)`
7. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `requireValidSanctionTarget(ctx, actor, target, isBan=false)`
8. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ném BusinessException(403 / 404 / 409)` · Nhánh `Mất quyền giữ, đã đóng hoặc vi phạm phân cấp vai trò (Mod phạt Mod/Admin, phạt AI)`
9. `ModerationWorkflowServiceImpl` → `Client` — `403 / 404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback hoàn toàn, ApiExceptionHandler trả ProblemDetail`
10. `ModerationWorkflowServiceImpl` → `AccountService` — `getWarningStatusForUpdate(targetUserId)`
11. `AccountService` → `ModerationWorkflowServiceImpl` — `UserWarningStatus (khóa PESSIMISTIC_WRITE)`
12. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `evaluateEscalation(warningStatus, now)`
13. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `markBanRequest(caseId)` · Nhánh `Đang ở mức HEAVY (effectiveCount == 6)` → `targetUserId == caseSubjectUserId`
   - Ngữ cảnh: `Nếu probationEndsAt <= now thì reset đếm về 0 trước khi kiểm bậc`
   - Ngữ cảnh: `Đặt report_cases.is_ban_request=true, không tạo cảnh cáo thứ 7`
14. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT giao dịch (tx.execute trả WarnTxOutcome.BanRequired)` · Nhánh `Đang ở mức HEAVY (effectiveCount == 6)`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `ném BusinessException(BAN_REQUIRED, caseId, targetUserId, isBanRequest)`
16. `ModerationWorkflowServiceImpl` → `Client` — `409 BAN_REQUIRED ProblemDetail (committed non-2xx)`
   - Ngữ cảnh: `Giao dịch ĐÃ COMMIT trước khi ApiExceptionHandler ánh xạ sang 409 BAN_REQUIRED`
17. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `createWarning(targetUserId, targetRole, actorId, caseId, levelAfter, reason, now)` · Nhánh `effectiveCount < 6 (mức mới LIGHT / MEDIUM / HEAVY)`
18. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `Warning`
19. `ModerationWorkflowServiceImpl` → `AccountService` — `applyWarningStatus(targetUserId, nextCount, levelAfter, now + 90d)`
20. `ModerationWorkflowServiceImpl` → `AuditService` — `both(ModerationEntry(WARN), AdminEntry(WARN))` · Nhánh `effectiveCount < 6 (mức mới LIGHT / MEDIUM / HEAVY)` → `actor là ADMIN`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `moderation(ModerationEntry(WARN))` · Nhánh `effectiveCount < 6 (mức mới LIGHT / MEDIUM / HEAVY)` → `actor là MODERATOR`
22. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)` · Nhánh `effectiveCount < 6 (mức mới LIGHT / MEDIUM / HEAVY)`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT giao dịch`
24. `ModerationWorkflowServiceImpl` → `SseService` — `send(targetUserId, notification.created + notification.unread-count)`
25. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `WarningResponse`
26. `ModerationWorkflowController` → `Client` — `200 OK WarningResponse`

<!-- sequence-steps:end -->

#### 5.2.2 Ban người dùng (`POST /api/v1/mod/reports/{caseId}/bans`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant AS as AccountService
    participant SS as SanctionServiceImpl
    participant SE as SessionService
    participant OS as OwnerSuccessionService
    participant AU as AuditService
    participant NS as NotificationService
    participant EM as EmailService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind, reason}
    C->>C: lấy CurrentUser, kiểm @Valid BanUserRequest
    C->>W: banUser(actor, caseId, targetUserId, kind, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, now) + requireValidSanctionTarget(isBan=true)
    Note over CS: Khóa ReportCase, kiểm giữ 30 phút, phân cấp vai trò và touchHold(now)
    W->>AS: getWarningStatusForUpdate(targetUserId)
    W->>SS: createBan(targetUserId, targetRole, actorId, caseId, kind, reason, now)
    Note over SS: Kiểm không có ban ACTIVE (và partial unique index DB), đếm ban hiệu lực tính 30d/90d/PERMANENT
    break Người dùng đã có ban ACTIVE hoặc vi phạm quyền
        SS-->>W: ném BusinessException(CONFLICT / FORBIDDEN)
        Note over W,HTTP: Giao dịch rollback hoàn toàn, ApiExceptionHandler trả 409 / 403
        W-->>HTTP: 409 / 403 ProblemDetail
    end
    SS-->>W: Ban(banId, kind, duration, endsAt)
    W->>AS: changeStatus(targetUserId, BANNED, endsAt)
    Note over AS: Cập nhật users.status=BANNED và user_warning_statuses.ban_ends_at=endsAt
    opt targetRole == MODERATOR (actor là ADMIN)
        W->>AS: revokeModeratorRole(targetUserId)
        W->>AU: admin(AdminEntry(REVOKE_MOD_ON_BAN, USER, targetUserId, reason))
    end
    W->>SE: revokeAll(targetUserId)
    W->>OS: handleOwnerUnavailable(targetUserId)
    Note over OS: Chuyển Owner nhóm do người bị ban sở hữu hoặc xóa mềm nhóm 1 thành viên (M11)
    alt actor là ADMIN
        W->>AU: both(ModerationEntry(BAN), AdminEntry(BAN))
    else actor là MODERATOR
        W->>AU: moderation(ModerationEntry(BAN))
    end
    W->>NS: notify(targetUserId, BANNED, banRefs + appealLink)
    W->>W: COMMIT giao dịch
    W->>SSE: send(targetUserId, session.revoked)
    W->>SSE: send(targetUserId, notification.created + notification.unread-count)
    W->>EM: sendBanNotification(targetEmail, banPayload + appealLink)
    Note over W,EM: Lỗi SSE hoặc SMTP sau commit chỉ ghi log, không rollback lệnh ban
    W-->>C: BanResponse(banId, caseId, targetUserId, kind, duration, endsAt, modRoleRevoked)
    C-->>HTTP: 200 OK BanResponse
```

![Biểu đồ tuần tự phía server — ban người dùng, thu hồi phiên và chuyển Owner](diagrams/m08-user-be-ban-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, kiểm @Valid BanUserRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `banUser(actor, caseId, targetUserId, kind, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, now) + requireValidSanctionTarget(isBan=true)`
6. `ModerationWorkflowServiceImpl` → `AccountService` — `getWarningStatusForUpdate(targetUserId)`
   - Ngữ cảnh: `Khóa ReportCase, kiểm giữ 30 phút, phân cấp vai trò và touchHold(now)`
7. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `createBan(targetUserId, targetRole, actorId, caseId, kind, reason, now)`
8. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT / FORBIDDEN)` · Nhánh `Người dùng đã có ban ACTIVE hoặc vi phạm quyền`
   - Ngữ cảnh: `Kiểm không có ban ACTIVE (và partial unique index DB), đếm ban hiệu lực tính 30d/90d/PERMANENT`
9. `ModerationWorkflowServiceImpl` → `Client` — `409 / 403 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback hoàn toàn, ApiExceptionHandler trả 409 / 403`
10. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `Ban(banId, kind, duration, endsAt)`
11. `ModerationWorkflowServiceImpl` → `AccountService` — `changeStatus(targetUserId, BANNED, endsAt)`
12. `ModerationWorkflowServiceImpl` → `AccountService` — `revokeModeratorRole(targetUserId)` · Nhánh `targetRole == MODERATOR (actor là ADMIN)`
   - Ngữ cảnh: `Cập nhật users.status=BANNED và user_warning_statuses.ban_ends_at=endsAt`
13. `ModerationWorkflowServiceImpl` → `AuditService` — `admin(AdminEntry(REVOKE_MOD_ON_BAN, USER, targetUserId, reason))`
14. `ModerationWorkflowServiceImpl` → `SessionService` — `revokeAll(targetUserId)`
15. `ModerationWorkflowServiceImpl` → `OwnerSuccessionService` — `handleOwnerUnavailable(targetUserId)`
16. `ModerationWorkflowServiceImpl` → `AuditService` — `both(ModerationEntry(BAN), AdminEntry(BAN))` · Nhánh `actor là ADMIN`
   - Ngữ cảnh: `Chuyển Owner nhóm do người bị ban sở hữu hoặc xóa mềm nhóm 1 thành viên (M11)`
17. `ModerationWorkflowServiceImpl` → `AuditService` — `moderation(ModerationEntry(BAN))` · Nhánh `actor là MODERATOR`
18. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(targetUserId, BANNED, banRefs + appealLink)`
19. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT giao dịch`
20. `ModerationWorkflowServiceImpl` → `SseService` — `send(targetUserId, session.revoked)`
21. `ModerationWorkflowServiceImpl` → `SseService` — `send(targetUserId, notification.created + notification.unread-count)`
22. `ModerationWorkflowServiceImpl` → `EmailService` — `sendBanNotification(targetEmail, banPayload + appealLink)`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResponse(banId, caseId, targetUserId, kind, duration, endsAt, modRoleRevoked)`
   - Ngữ cảnh: `Lỗi SSE hoặc SMTP sau commit chỉ ghi log, không rollback lệnh ban`
24. `ModerationWorkflowController` → `Client` — `200 OK BanResponse`

<!-- sequence-steps:end -->

---

## 6. Ma trận kiểm chứng kịch bản và trường hợp mức triển khai

### 6.1 Ma trận kiểm chứng kịch bản `SC-M08`

| Kịch bản / Nhánh | Nội dung kiểm chứng | Lớp / Cơ chế đáp ứng | Kết quả mong đợi |
|---|---|---|---|
| `SC-M08-002`, `SC-M08-003` | Hàng chờ lọc Người dùng, xem hồ sơ + chế tài (không có gỡ avatar/bio `BR-M08-17`), ẩn vụ self/Mod khác (`BR-M08-46`), nhận xử lý | `ReportQueueServiceImpl`, `CaseAccessGuard`, `CaseTargetView` | Đúng phạm vi hiển thị; không có thao tác sửa hồ sơ; nhận xử lý nguyên tử không ghi `ModerationLog`. |
| `SC-M08-008` (`M1–M2`, `E1–E4`, `E6–E17`) | Cảnh cáo tăng bậc 1→6 (`LIGHT`/`MEDIUM`/`HEAVY`), đặt lại hạn thử thách 90 ngày, hết hạn 90 ngày tự đặt lại từ 0; mức `HEAVY` không tạo cảnh cáo thứ 7 và gắn `is_ban_request = true`; phân cấp Mod/Admin; tự nhả 30 phút | `WarningEscalationPolicy`, `ModerationWorkflowServiceImpl.warnUser` (committed non-2xx), `AccountService`, `AuditService` | Đúng bậc & thử thách; `HEAVY` **commit** `is_ban_request = true` và trả `409 BAN_REQUIRED`; thông báo `WARNING_ISSUED` có `appealLink`. |
| `SC-M08-008` (`E5`) | Cảnh cáo người báo cáo ác ý trong vụ | `CaseResolutionServiceImpl.requireValidSanctionTarget`, `ModerationWorkflowServiceImpl.warnUser` | Chỉ chấp nhận `reporterId` là người dùng (không phải AI), áp cùng quy tắc leo thang & phân cấp vai trò. |
| `SC-M08-010` (`M1–M2`, `E1–E5`, `E7–E14`) | Ban leo thang 30 ngày / 90 ngày / vĩnh viễn (không tính ban đã gỡ khiếu nại), `Ban vĩnh viễn` thủ công, chặn ban chồng khi đang `ACTIVE`, thu hồi mọi phiên, gửi thông báo + email có `appealLink`, tự nhả 30 phút | `BanEscalationPolicy`, `BanRepository` (+ partial unique index), `AccountService`, `SessionService`, `NotificationService`, `EmailService`, `SseService` | Tính đúng kỳ hạn; đang `ACTIVE` → `409 CONFLICT`; phiên lập tức bị thu hồi + SSE `session.revoked`; thông báo & email có `appealLink`. |
| `SC-M08-010` (`E6`) | Admin ban một Moderator | `AccountService.revokeModeratorRole`, `AuditService.both(BAN, BAN)` + `AuditService.admin(REVOKE_MOD_ON_BAN)` | Trong cùng giao dịch: `role → USER`, ghi thêm `AdminLog(REVOKE_MOD_ON_BAN)`, thu hồi phiên. |
| `SC-M08-005` (`E6`) | Kết luận vụ Người dùng `ACTION_TAKEN` / `DISMISSED`, khóa `ACTION_TAKEN` nếu còn `isBanRequest` chưa ban | `ModerationWorkflowServiceImpl.concludeCase`, `SCR-M08-03--ban-required` | Đóng vụ, gửi `REPORT_RESULT` chung cho người báo cáo; không lộ danh tính/lý do người báo cáo (`BR-M08-14`). |

### 6.2 Các trường hợp mức triển khai (`IMP-xx`)

| Mã | Tình huống kỹ thuật | Cơ chế xử lý | Trạng thái DB & UI |
|---|---|---|---|
| `IMP-USR-01` | Hai Mod giữ hai vụ khác nhau về cùng một tài khoản và bấm `Cảnh cáo` hoặc `Ban` đồng thời | `AccountService.getWarningStatusForUpdate` khóa bi quan `user_warning_statuses` theo `targetUserId` + DB partial unique index `bans(banned_user_id) WHERE status = 'ACTIVE'`. | Hai cảnh cáo tuần tự hóa chính xác bậc; hai lệnh ban đồng thời chỉ 1 thành công, lệnh còn lại rollback và trả `409 CONFLICT`. |
| `IMP-USR-02` | Giao dịch `409 BAN_REQUIRED` cần **commit** `is_ban_request = true` trong khi trả lỗi HTTP 409 | `ModerationWorkflowServiceImpl.warnUser` không gắn `@Transactional`; `tx.execute(...)` trả `WarnTxOutcome.BanRequired` bình thường để commit, rồi mới ném `BusinessException(BAN_REQUIRED)` ngoài `tx.execute`. | `report_cases.is_ban_request = true` được giữ vững trong DB; `ApiExceptionHandler` trả `409 ProblemDetail`. |
| `IMP-USR-03` | Lỗi SMTP khi gửi email `BANNED` hoặc người bị ban không mở kết nối SSE | `EmailService` và `SseService` gọi sau khi `tx.execute` đã commit (`ARCH-001` §5.5), bọc bắt lỗi & ghi log. | Lệnh ban vẫn commit thành công (`200 OK`); tài khoản vẫn bị khóa & thu hồi phiên ngay lập tức. |
| `IMP-USR-04` | `401 TOKEN_EXPIRED`, `403 FORBIDDEN` (đổi vai trò DB), `503 MAINTENANCE`, mất mạng sau commit | `RequestGateFilter` + `AccountGate` + `apiFetch.refreshOnce()`. | Bảo toàn ranh giới giao dịch; khi mất mạng sau commit, FE nhắc tải lại vụ để thấy trạng thái thật. |
