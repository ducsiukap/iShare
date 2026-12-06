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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang hàng chờ hoặc lọc vụ Người dùng:** Mod hoặc Admin truy cập `/mod/reports` (`SCR-M08-02`) hoặc đổi bộ lọc `Đối tượng = Người dùng`, `Nguồn` hay chuyển trang để tìm vụ cần xử lý.
2. **Đọc tham số lọc từ URL:** `ModReportsPage` đọc `targetType`, `source` và `page` từ query string nhằm giữ nguyên bộ lọc khi quay lại từ chi tiết vụ.
3. **Gọi API tải danh sách vụ mở:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter)` để nạp các vụ đang `OPEN` xếp ưu tiên giảm dần.
4. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ tham số truy vấn xuống `SharedApi.apiFetch`.
5. **Gửi request HTTP sang máy chủ:** `SharedApi.apiFetch` gắn `Authorization` token hiện hành và gửi `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20` tới `Server`.
6. **Nhánh `401 TOKEN_EXPIRED` — access token hết hạn:** Khi access token hết hạn 1 giờ, `Server` trả `401 problem+json` kèm mã `TOKEN_EXPIRED`.
7. **Tự động làm mới phiên một lần:** `SharedApi.apiFetch` gọi `AuthStore.refreshOnce()` để dùng cookie refresh token đổi cặp token mới.
8. **Nhận xác nhận có access token mới:** `AuthStore` lưu access token mới và trả `true` về cho `SharedApi.apiFetch`.
9. **Gửi lại yêu cầu đọc hàng chờ:** `SharedApi.apiFetch` tự động phát lại `GET /api/v1/mod/reports` với token mới.
10. **Nhánh `200 OK` — nhận trang dữ liệu hàng chờ:** `Server` trả `PagedResult<CaseRowView>` gồm danh sách vụ mở, nhãn `Yêu cầu ban` (khi đã chạm trần `HEAVY`), điểm ưu tiên và trạng thái giữ vụ.
11. **Giải mã dữ liệu phân trang:** `SharedApi.apiFetch` parse JSON thành đối tượng trang chuẩn hóa trả về `AdministrationApi`.
12. **Trả danh sách vụ cho màn hình:** `AdministrationApi` trả `CaseRowView[]` kèm `totalItems` cho `ModReportsPage`.
13. **Hiển thị bảng hàng chờ hoặc trạng thái rỗng:** `ModReportsPage` render `DataTable` hoặc `EmptyState` nếu không có vụ khớp bộ lọc.
14. **Nhánh lỗi `403 FORBIDDEN` hoặc `503 MAINTENANCE`:** Khi tài khoản bị thu hồi quyền kiểm duyệt hoặc hệ thống bảo trì (chặn Mod), `Server` trả `problem+json`.
15. **Xử lý lỗi quyền hoặc bảo trì trên giao diện:** `SharedApi.apiFetch` ném `ApiError(code)` hoặc phát `emitGlobal` để chuyển sang `ErrorState` hoặc `AppGate MaintenancePage`.
16. **Chọn vụ Người dùng cần điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ.
17. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` gọi `navigate('/mod/reports/81')` mở `ModReportCasePage` (`SCR-M08-03`).
18. **Gọi API đọc chi tiết vụ Người dùng:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để nạp hồ sơ tài khoản, lịch sử cảnh cáo/ban, danh sách báo cáo và chỉ số tập trung 90 ngày.
19. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` chuyển đường dẫn `/mod/reports/81` xuống `SharedApi.apiFetch`.
20. **Gửi request đọc chi tiết vụ tới máy chủ:** `SharedApi.apiFetch` phát `GET /api/v1/mod/reports/81` tới `Server`.
21. **Nhánh `200 OK` — nhận `CaseDetailView`:** `Server` trả `200 OK` chứa hồ sơ tài khoản (không kèm thao tác sửa avatar/bio theo `BR-M08-17`), trạng thái cảnh cáo/ban và `holdState`.
22. **Giải mã chi tiết vụ:** `SharedApi.apiFetch` giải mã JSON trả về `AdministrationApi`.
23. **Đưa dữ liệu chi tiết về trang điều tra:** `AdministrationApi` trả `CaseDetailView` cho `ModReportCasePage`.
24. **Render thanh trạng thái giữ vụ (`CaseHoldBar`):** `ModReportCasePage` truyền `holdState` và `holderName` cho `CaseHoldBar` (`HELD_BY_OTHER` chỉ đọc và ẩn `CaseActionPanel`, `RESOLVED` hiển thị khối kết luận đã lưu).
25. **Nhánh `holdState = UNHELD` — bấm Nhận xử lý:** Khi vụ chưa có người giữ hợp lệ, Mod/Admin bấm nút **Nhận xử lý** trên `CaseHoldBar`.
26. **Chuyển sự kiện nhận xử lý về trang cha:** `CaseHoldBar` gọi `onClaim()` báo cho `ModReportCasePage`.
27. **Khóa nút trong lúc gửi lệnh:** `ModReportCasePage` đặt `setClaimBusy(true)` tránh gửi lặp.
28. **Gọi hàm nghiệp vụ nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)`.
29. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)`.
30. **Gửi request nhận vụ lên máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/81/claim` tới `Server`.
31. **Nhánh thành công `200 OK`:** `Server` gán quyền giữ vụ nguyên tử (không ghi `ModerationLog`) và trả `ClaimResponse`.
32. **Giải mã `ClaimResponse`:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
33. **Trả kết quả nhận vụ về trang:** `AdministrationApi` chuyển `ClaimResponse` về `ModReportCasePage`.
34. **Mở khóa khung chế tài tài khoản:** `ModReportCasePage` gọi `clearReleasedNotice()`, `invalidateCaseQueries(81)` (mở nút `Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý`) và `showToast(success)`.
35. **Nhánh tranh chấp `409` khi nhận vụ:** Nếu người khác vừa nhận vụ (`CASE_HELD_BY_OTHER`) hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
36. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
37. **Truyền lỗi `409` về trang chi tiết:** `AdministrationApi` ném `ApiError(code)` lên `ModReportCasePage`.
38. **Đồng bộ lại trạng thái thực tế của vụ:** `ModReportCasePage` gọi `invalidateCaseQueries(81)` và hiện `Toast` cảnh báo.
39. **Giải phóng trạng thái bận:** `ModReportCasePage` luôn chạy `finally setClaimBusy(false)`.
40. **Nhánh `404 NOT_FOUND` khi mở chi tiết:** Nếu vụ không tồn tại hoặc là vụ tự thân / vụ về Mod khác (`BR-M08-46`), `Server` trả `404 problem+json`.
41. **Hiển thị trang không tìm thấy:** `SharedApi.apiFetch` chuyển `ApiError(NOT_FOUND)` về `ModReportCasePage` để hiển thị `ErrorState` (`SCR-SHARED-04 not-found`).

<!-- sequence-steps:authored:end -->

![Biểu đồ tuần tự phía client — mở hộp thoại biện pháp và kết luận vụ](../M08_common/diagrams/m08-common-fe-measure-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn chế tài tài khoản hoặc kết luận vụ:** Khi đang giữ vụ, Mod/Admin bấm `Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý` hoặc nút **Kết luận** trên `CaseActionPanel`.
2. **Gửi mã lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onCommand(kind, preset)` truyền thao tác và giá trị chọn sẵn cho `ModReportCasePage`.
3. **Lưu ngữ cảnh hộp thoại:** `ModReportCasePage` gọi `setDialogState(kind, preset)` để mở hộp thoại tương ứng.
4. **Mở hộp thoại `CaseDecisionDialog` (`SCR-M08-04`):** `ModReportCasePage` render `CaseDecisionDialog` với `open = true`, `kind` và `preset`.
5. **Chọn hình thức/đối tượng, nhập lý do và bấm xác nhận:** Mod/Admin chọn `BanKind` (`TEMPORARY` / `PERMANENT`) hoặc `targetUserId` (nếu cảnh cáo người báo cáo ác ý), nhập lý do và bấm xác nhận.
6. **Kiểm tra dữ liệu cục bộ:** `CaseDecisionDialog` chạy `validateInput(kind, selectedOption, reason.trim)` trước khi gửi HTTP.
7. **Nhánh thiếu dữ liệu bắt buộc:** Nếu lý do rỗng hoặc thiếu lựa chọn bắt buộc, `CaseDecisionDialog` đặt `setFieldError("Vui lòng nhập lý do")`, giữ hộp thoại và chặn gửi yêu cầu.
8. **Nhánh hợp lệ — gửi dữ liệu về trang cha:** `CaseDecisionDialog` gọi `onSubmit(input)` chuyển dữ liệu hợp lệ lên `ModReportCasePage`.
9. **Khóa thao tác trong lúc gửi:** `ModReportCasePage` đặt `setIsMutating(true)` và xóa lỗi cũ (`setCommandError(null)`).
10. **Gọi hàm API chế tài hoặc kết luận:** `ModReportCasePage` gọi `AdministrationApi.warnInCase`, `banInCase` hoặc `concludeCase`.
11. **Đóng gói yêu cầu `POST`:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)`.
12. **Gửi lệnh sang máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/{caseId}/{command}` tới `Server`.
13. **Nhánh thành công `200 OK` hoặc `201 Created`:** Máy chủ commit chế tài (hoặc kết luận vụ) và trả `WarningResponse`, `BanResponse` hoặc `CaseConcludedResponse`.
14. **Giải mã kết quả phản hồi:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
15. **Trả kết quả về trang chi tiết:** `AdministrationApi` chuyển `result` về `ModReportCasePage`.
16. **Đóng hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
17. **Làm mới dữ liệu vụ và báo thành công:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(success)` (cảnh cáo/ban xong vụ vẫn `OPEN` và cập nhật `Đã áp dụng`, kết luận xong chuyển `concluded`).
18. **Nhánh `409 BAN_REQUIRED` (committed non-2xx):** Khi cảnh cáo người đang ở mức `HEAVY`, máy chủ đã commit `report_cases.is_ban_request = true` rồi trả `409 problem+json (BAN_REQUIRED)`.
19. **Đóng gói `ApiError(BAN_REQUIRED)`:** `SharedApi.apiFetch` trả lỗi cho `AdministrationApi`.
20. **Chuyển lỗi lên trang chi tiết:** `AdministrationApi` đưa `ApiError(BAN_REQUIRED)` lên `ModReportCasePage`.
21. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
22. **Tải lại vụ bật banner `Yêu cầu ban`:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(warning)` để hiện `InlineAlert` yêu cầu ban và gợi ý mở hộp Ban.
23. **Nhánh `409` mất quyền giữ hoặc vụ đã đóng:** Khi vụ tự nhả sau 30 phút (`CASE_NOT_HELD`), người khác đã nhận (`CASE_HELD_BY_OTHER`), hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
24. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
25. **Truyền lỗi lên trang:** `AdministrationApi` báo `ApiError(code)` lên `ModReportCasePage`.
26. **Đóng hộp thoại hiện tại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
27. **Chuyển giao diện về đúng trạng thái vụ:** `ModReportCasePage` đặt `setWasReleasedNotice(code == CASE_NOT_HELD)` và gọi `invalidateCaseQueries(caseId)` để hiện `released`, `held-by-other` hoặc `concluded`.
28. **Nhánh lỗi kiểm tra hoặc xung đột nghiệp vụ (`400`/`403`/`409 CONFLICT`):** Khi thiếu lý do, Mod cố phạt Mod/Admin, hoặc đối tượng đang có ban `ACTIVE`, `Server` trả `problem+json`.
29. **Giải mã mã lỗi và danh sách lỗi trường:** `SharedApi.apiFetch` trả `ApiError(code, errors)` cho `AdministrationApi`.
30. **Chuyển lỗi về trang chi tiết:** `AdministrationApi` đưa `ApiError(code, errors)` lên `ModReportCasePage`.
31. **Hiển thị lỗi ngay trên hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.showFieldOrServerError(code, errors)` giữ nguyên hộp thoại và lý do đã nhập.
32. **Giải phóng trạng thái đang gửi:** `ModReportCasePage` chạy `finally setIsMutating(false)` ở mọi nhánh.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh cảnh cáo người dùng:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/warnings` kèm `{ targetUserId, reason }` tới `ModerationWorkflowController` (đã qua `RequestGateFilter` xác thực phiên và vai trò DB).
2. **Đọc người thao tác và kiểm hợp lệ đầu vào:** `ModerationWorkflowController` lấy `CurrentUser` và kiểm `@Valid WarnUserRequest` (`targetUserId` hợp lệ, `reason` không rỗng).
3. **Chuyển lệnh vào tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.warnUser(actor, caseId, targetUserId, reason)` (phương thức công khai không gắn `@Transactional` để hỗ trợ commit non-2xx và đẩy SSE sau commit).
4. **Mở giao dịch viết bằng `TransactionTemplate`:** `ModerationWorkflowServiceImpl` thực thi `tx.execute(...)` bắt đầu giao dịch DB.
5. **Khóa và xác minh quyền giữ vụ:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, now)`.
6. **Kiểm tra trạng thái vụ và gia hạn mốc giữ:** `CaseResolutionServiceImpl` khóa bi quan `ReportCase`, kiểm quy tắc ẩn `BR-M08-46`, vụ còn `OPEN`, quyền giữ trong hạn 30 phút và gọi `touchHold(now)`.
7. **Kiểm tra hợp lệ đối tượng bị cảnh cáo:** `CaseResolutionServiceImpl` gọi `requireValidSanctionTarget(ctx, actor, target, isBan=false)` xác nhận `targetUserId` thuộc đối tượng vụ hoặc người báo cáo người dùng (`!isAiCreated`) và tuân thủ phân cấp vai trò (`Mod` không phạt `Mod`/`Admin`, `Admin` không phạt `Admin`/chính mình).
8. **Nhánh vi phạm quyền giữ, trạng thái vụ hoặc phân cấp vai trò:** Nếu không hợp lệ, `CaseResolutionServiceImpl` ném `BusinessException(403 / 404 / 409)`.
9. **Rollback toàn bộ và trả `ProblemDetail`:** Ngoại lệ làm rollback sạch giao dịch và `ApiExceptionHandler` trả `403` / `404` / `409 ProblemDetail` về `Client`.
10. **Khóa bi quan trạng thái cảnh cáo của đối tượng:** `ModerationWorkflowServiceImpl` gọi `AccountService.getWarningStatusForUpdate(targetUserId)` để tuần tự hóa các lệnh cảnh cáo đồng thời trên cùng tài khoản.
11. **Nhận `UserWarningStatus` đang khóa:** `AccountService` trả thực thể `UserWarningStatus` dưới khóa `PESSIMISTIC_WRITE`.
12. **Đánh giá bậc cảnh cáo leo thang:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.evaluateEscalation(warningStatus, now)` — tự động đặt lại bộ đếm về `0` nếu `probationEndsAt <= now` (hết hạn thử thách 90 ngày) trước khi tính bậc tiếp theo.
13. **Nhánh đối tượng đang ở mức `HEAVY` (`effectiveCount == 6`) — đánh dấu yêu cầu ban:** Nếu `targetUserId == caseSubjectUserId`, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.markBanRequest(caseId)` đặt `report_cases.is_ban_request = true` và tuyệt đối không tạo cảnh cáo thứ 7.
14. **COMMIT giao dịch trước khi báo lỗi (`committed non-2xx`):** `tx.execute(...)` trả về `WarnTxOutcome.BanRequired` và **commit** `is_ban_request = true` cùng `last_holder_action_at` xuống PostgreSQL.
15. **Ném ngoại lệ `BAN_REQUIRED` ngoài giao dịch:** Sau khi DB đã commit, `ModerationWorkflowServiceImpl` ném `BusinessException(BAN_REQUIRED, caseId, targetUserId, isBanRequest)`.
16. **Trả `409 BAN_REQUIRED ProblemDetail`:** `ApiExceptionHandler` ánh xạ ngoại lệ thành `409 BAN_REQUIRED` trả về `Client` để tải lại vụ và hiện banner `Vụ có yêu cầu ban`.
17. **Nhánh `effectiveCount < 6` — tạo bản ghi cảnh cáo:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.createWarning(targetUserId, targetRole, actorId, caseId, levelAfter, reason, now)` lưu bản ghi `Warning` kèm snapshot `targetRole` và `levelAfter` (`LIGHT` / `MEDIUM` / `HEAVY`).
18. **Nhận thực thể `Warning` đã lưu:** `SanctionServiceImpl` trả `Warning` vừa chèn về `ModerationWorkflowServiceImpl`.
19. **Cập nhật bộ đếm cảnh cáo và hạn thử thách 90 ngày:** `ModerationWorkflowServiceImpl` gọi `AccountService.applyWarningStatus(targetUserId, nextCount, levelAfter, now + 90d)` cập nhật bảng `user_warning_statuses`.
20. **Ghi nhật ký khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(WARN), AdminEntry(WARN))` lưu đồng thời `ModerationLog` và `AdminLog`.
21. **Ghi nhật ký khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(WARN))` lưu `ModerationLog`.
22. **Lưu thông báo cảnh cáo kèm đường dẫn khiếu nại:** `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(targetUserId, WARNING_ISSUED, warningRefs + appealLink)` trong cùng giao dịch (`BR-M08-13`).
23. **Commit giao dịch nguyên tử:** `TransactionTemplate` commit đồng thời `Warning`, `UserWarningStatus`, `ReportCase.lastHolderActionAt`, nhật ký và thông báo xuống DB.
24. **Đẩy SSE thông báo thời gian thực sau commit:** Ngoài giao dịch DB, `ModerationWorkflowServiceImpl` gọi `SseService.send(targetUserId, notification.created + notification.unread-count)` tới các phiên đang mở của người bị cảnh cáo.
25. **Trả DTO kết quả cảnh cáo về controller:** `ModerationWorkflowServiceImpl` trả `WarningResponse` về `ModerationWorkflowController`.
26. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK WarningResponse` cho `Client` đóng hộp thoại và cập nhật vụ.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ban tài khoản:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/bans` kèm `{ targetUserId, kind, reason }` (`TEMPORARY` leo thang hoặc `PERMANENT` thủ công) tới `ModerationWorkflowController`.
2. **Đọc người thao tác và kiểm hợp lệ đầu vào:** `ModerationWorkflowController` lấy `CurrentUser` và kiểm `@Valid BanUserRequest` (`targetUserId`, `kind`, `reason` bắt buộc).
3. **Chuyển yêu cầu vào tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.banUser(actor, caseId, targetUserId, kind, reason)` (không gắn `@Transactional` để gửi SSE và email sau khi commit).
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` gọi `tx.execute(...)` gói toàn bộ nghiệp vụ ban vào một giao dịch PostgreSQL duy nhất.
5. **Khóa vụ, xác minh quyền giữ và phân cấp đối tượng:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld` + `requireValidSanctionTarget(isBan=true)` để khóa `ReportCase`, kiểm hạn giữ 30 phút, kiểm phân cấp vai trò và gọi `touchHold(now)`.
6. **Khóa bi quan trạng thái tài khoản bị ban:** `ModerationWorkflowServiceImpl` gọi `AccountService.getWarningStatusForUpdate(targetUserId)` nhằm ngăn hai lệnh ban đồng thời lên cùng một người dùng.
7. **Khởi tạo bản ghi `Ban` kèm tính thời hạn leo thang:** `ModerationWorkflowServiceImpl` gọi `SanctionServiceImpl.createBan(...)` để kiểm không tồn tại ban `ACTIVE` (kết hợp partial unique index ở DB), đếm số ban hiệu lực (bỏ qua ban đã gỡ khiếu nại) nhằm tính `30d` / `90d` / `PERMANENT` và lưu `Ban` cùng snapshot `targetRole`.
8. **Nhánh đã có ban `ACTIVE` hoặc vi phạm quyền:** Nếu tài khoản đã bị ban đang hiệu lực hoặc vi phạm phân cấp vai trò, `SanctionServiceImpl` ném `BusinessException(CONFLICT / FORBIDDEN)`.
9. **Rollback toàn bộ và trả `409` / `403 ProblemDetail`:** Ngoại lệ làm rollback sạch (kể cả `touchHold`, không thu hồi phiên, không chuyển Owner, không ghi log) và `ApiExceptionHandler` trả `409` / `403 ProblemDetail` về `Client`.
10. **Nhận thực thể `Ban` đã lưu:** `SanctionServiceImpl` trả `Ban(banId, kind, duration, endsAt)` về `ModerationWorkflowServiceImpl`.
11. **Đổi trạng thái tài khoản sang `BANNED`:** `ModerationWorkflowServiceImpl` gọi `AccountService.changeStatus(targetUserId, BANNED, endsAt)` để cập nhật `users.status = BANNED` và `user_warning_statuses.ban_ends_at = endsAt`.
12. **Thu hồi vai trò Mod khi Admin ban Mod:** Trong nhánh `targetRole == MODERATOR` (chỉ Admin có quyền), `ModerationWorkflowServiceImpl` gọi `AccountService.revokeModeratorRole(targetUserId)` đưa `users.role` về `USER`.
13. **Ghi nhật ký quản trị thu hồi vai trò Mod:** Tiếp theo trong cùng nhánh, `ModerationWorkflowServiceImpl` gọi `AuditService.admin(AdminEntry(REVOKE_MOD_ON_BAN, USER, targetUserId, reason))` lưu riêng bản ghi `AdminLog`.
14. **Thu hồi toàn bộ phiên đăng nhập:** `ModerationWorkflowServiceImpl` gọi `SessionService.revokeAll(targetUserId)` vô hiệu hóa tất cả phiên `sid` hiện hành của người bị ban trong cùng giao dịch.
15. **Kích hoạt kế thừa Owner nhóm (M11):** `ModerationWorkflowServiceImpl` gọi `OwnerSuccessionService.handleOwnerUnavailable(targetUserId)` để chuyển quyền Owner cho thành viên phù hợp hoặc xóa mềm nhóm chỉ có 1 thành viên.
16. **Ghi nhật ký `BAN` khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(BAN), AdminEntry(BAN))` lưu đồng thời `ModerationLog` và `AdminLog`.
17. **Ghi nhật ký `BAN` khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(BAN))` lưu `ModerationLog`.
18. **Lưu thông báo bị ban kèm đường dẫn khiếu nại:** `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(targetUserId, BANNED, banRefs + appealLink)` trong cùng giao dịch (`BR-M08-13`).
19. **Commit giao dịch nguyên tử:** `TransactionTemplate` commit đồng thời `Ban`, `User`, `UserWarningStatus`, `Session`, chuyển Owner nhóm, nhật ký và thông báo xuống PostgreSQL.
20. **Đẩy SSE `session.revoked` sau commit:** Ngoài giao dịch DB, `ModerationWorkflowServiceImpl` gọi `SseService.send(targetUserId, session.revoked)` để đẩy người bị ban ra khỏi mọi tab trình duyệt đang mở tức thời.
21. **Đẩy SSE thông báo mới sau commit:** Tiếp tục gọi `SseService.send(targetUserId, notification.created + notification.unread-count)`.
22. **Gửi email thông báo bị ban kèm đường dẫn khiếu nại:** Gọi `EmailService.sendBanNotification(targetEmail, banPayload + appealLink)` ngoài giao dịch DB (lỗi SSE/SMTP sau commit chỉ ghi log, không rollback lệnh ban).
23. **Trả DTO kết quả ban về controller:** `ModerationWorkflowServiceImpl` trả `BanResponse(banId, caseId, targetUserId, kind, duration, endsAt, modRoleRevoked)` về `ModerationWorkflowController`.
24. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK BanResponse` cho `Client` để đóng hộp thoại, cập nhật `Đã áp dụng: Ban` và mở khóa nút `Kết luận: Có xử lý`.

<!-- sequence-steps:authored:end -->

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
