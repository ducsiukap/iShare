<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự biến thể M08_user-report — Xử lý báo cáo vi phạm đối với Người dùng. -->

# 5. Thiết kế theo module

## 5.8. Xử lý báo cáo vi phạm — Biến thể Người dùng

Biến thể **Người dùng** (`M08_user-report`) đặc tả luồng xử lý vụ báo cáo có đối tượng `USER` trên `/mod/reports` (`SCR-M08-02`), `/mod/reports/:id` (`SCR-M08-03`) và hộp thoại chế tài (`SCR-M08-04`), đồng thời cung cấp hai lệnh dùng chung `POST /warnings` và `POST /bans` cho toàn bộ tính năng M08. Theo `BR-M08-17`, biến thể này không gỡ avatar/bio mà chỉ áp chế tài tài khoản: **Cảnh cáo** (leo thang 1–6 kèm hạn thử thách 90 ngày; người ở mức `HEAVY` sẽ **commit** `report_cases.is_ban_request = true` và trả `409 BAN_REQUIRED`) và **Ban** (leo thang 30/90/vĩnh viễn hoặc `Ban vĩnh viễn` thủ công, thu hồi phiên, thu hồi vai trò Mod nếu Admin ban Mod, chuyển Owner nhóm M11, gửi thông báo + email có `appealLink` và đẩy SSE `session.revoked` sau commit).

Chi tiết hợp đồng API, bảng gọi theo bước, phụ thuộc DB/CD và ma trận kiểm chứng nằm tại [detail.md](detail.md), [analysis-design.md](analysis-design.md) và [M08_common/detail.md](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

#### Phía client

![Biểu đồ lớp thiết kế phía client — biến thể Người dùng (dùng chung M08)](../M08_common/diagrams/m08-common-client-classes.svg)

| Lớp / Thành phần | Vai trò trong biến thể Người dùng |
|---|---|
| `ModReportsPage` (`SCR-M08-02`) | Lọc hàng chờ theo `Đối tượng = Người dùng`, hiển thị nhãn `Yêu cầu ban` và trạng thái giữ vụ. |
| `ModReportCasePage` (`SCR-M08-03`) | Hiển thị hồ sơ bị báo cáo, khung chế tài (`Cảnh cáo`, `Ban`, `Cảnh cáo người báo cáo ác ý`), banner `Vụ có yêu cầu ban` (khóa `Kết luận: Có xử lý` cho tới khi ban) và trạng thái `ban-active`. |
| `CaseDecisionDialog` (`SCR-M08-04--warn`, `ban`) | Thu thập lý do cảnh cáo/ban, chọn `Ban theo bậc` hoặc `Ban vĩnh viễn`, chọn người báo cáo ác ý (khi cần), và xử lý `409 BAN_REQUIRED`. |
| `AdministrationApi` | Gọi `POST /warnings`, `POST /bans`, `POST /conclude` qua `apiFetch` (tự refresh khi `401 TOKEN_EXPIRED`). |

#### Phía server

![Biểu đồ lớp thiết kế phía server — biến thể Người dùng](diagrams/m08-user-server-classes.svg)

| Tầng / Lớp | Vai trò chính |
|---|---|
| `ModerationWorkflowController` & `ModerationWorkflowServiceImpl` (`workflow`) | Điều phối `POST /warnings`, `POST /bans`, `POST /conclude`; quản lý `TransactionTemplate` (bao gồm commit non-2xx cho `BAN_REQUIRED`) và đẩy SSE/email sau commit. |
| `SanctionServiceImpl`, `WarningEscalationPolicy`, `BanEscalationPolicy` (`administration`) | Tính bậc cảnh cáo 1–6 / hết hạn 90 ngày, tính thời hạn ban 30/90/vĩnh viễn, kiểm không trùng ban `ACTIVE` và lưu `Warning` / `Ban` kèm `targetRole`. |
| `AccountService` & `SessionService` (`user`) | Khóa và cập nhật `UserWarningStatus` (`warningCount`, `level`, `probationEndsAt`, `banEndsAt`), đặt `User.status = BANNED`, thu hồi vai trò Mod khi Admin ban Mod, thu hồi mọi phiên. |
| `OwnerSuccessionService` (`group`) | Chuyển Owner (hoặc xóa mềm nhóm 1 thành viên) khi người bị ban đang sở hữu nhóm (M11). |
| `AuditService`, `NotificationService`, `EmailService`, `SseService` | Ghi `ModerationLog` (+ `AdminLog` gồm `REVOKE_MOD_ON_BAN`), lưu thông báo có `appealLink`, gửi email `BANNED` và đẩy SSE `session.revoked` sau commit. |

### 5.8.3. Biểu đồ tuần tự

#### Phía client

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

#### Phía server

Sơ đồ tuần tự tóm tắt dưới đây tổng hợp hai nhánh chế tài tài khoản phía server (`Cảnh cáo` gồm nhánh committed non-2xx `409 BAN_REQUIRED` và `Ban` gồm thu hồi phiên + chuyển Owner + SSE sau commit); luồng đầy đủ từng endpoint nằm tại [detail.md §5.2](detail.md#52-phía-server):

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

    alt Biện pháp Cảnh cáo (POST /warnings)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}
        C->>W: warnUser(actor, caseId, targetUserId, reason)
        W->>CS: lockAndVerifyHeld + requireValidSanctionTarget
        W->>AS: getWarningStatusForUpdate(targetUserId)
        alt Đang ở mức HEAVY (count == 6)
            W->>CS: markBanRequest(caseId) (đặt is_ban_request=true)
            W->>W: COMMIT giao dịch trước khi báo lỗi
            Note over W,HTTP: ApiExceptionHandler trả 409 BAN_REQUIRED (committed non-2xx)
            W-->>HTTP: 409 BAN_REQUIRED ProblemDetail
        else Mức hiện tại < HEAVY
            W->>SS: createWarning(targetRole, levelAfter, caseId, reason)
            W->>AS: applyWarningStatus(nextCount, levelAfter, now + 90d)
            W->>AU: ghi ModerationLog WARN (+ AdminLog nếu Admin)
            W->>NS: notify(targetUserId, WARNING_ISSUED + appealLink)
            W->>W: COMMIT và đẩy SSE notification.created
            W-->>C: WarningResponse
            C-->>HTTP: 200 OK WarningResponse
        end
    else Biện pháp Ban (POST /bans)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind, reason}
        C->>W: banUser(actor, caseId, targetUserId, kind, reason)
        W->>CS: lockAndVerifyHeld + requireValidSanctionTarget(isBan=true)
        W->>AS: getWarningStatusForUpdate(targetUserId)
        W->>SS: createBan(kiểm không trùng ACTIVE, tính 30d/90d/PERMANENT, lưu targetRole)
        W->>AS: changeStatus(BANNED, endsAt) (+ revokeModeratorRole nếu ban Mod)
        Note over W,AS: Trong cùng giao dịch gọi SessionService.revokeAll và OwnerSuccessionService.handleOwnerUnavailable
        W->>AU: ghi ModerationLog BAN (+ AdminLog BAN và REVOKE_MOD_ON_BAN nếu Admin ban Mod)
        W->>NS: notify(targetUserId, BANNED + appealLink)
        W->>W: COMMIT, rồi đẩy SSE session.revoked + notification.created và gửi email BANNED
        W-->>C: BanResponse
        C-->>HTTP: 200 OK BanResponse
    end
```

![Biểu đồ tuần tự phía server tóm tắt — biện pháp cảnh cáo và ban người dùng](diagrams/m08-user-report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/warnings {targetUserId, reason}` · Nhánh `Biện pháp Cảnh cáo (POST /warnings)`
2. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warnUser(actor, caseId, targetUserId, reason)`
3. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld + requireValidSanctionTarget`
4. `ModerationWorkflowServiceImpl` → `AccountService` — `getWarningStatusForUpdate(targetUserId)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `markBanRequest(caseId) (đặt is_ban_request=true)` · Nhánh `Biện pháp Cảnh cáo (POST /warnings)` → `Đang ở mức HEAVY (count == 6)`
6. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT giao dịch trước khi báo lỗi`
7. `ModerationWorkflowServiceImpl` → `Client` — `409 BAN_REQUIRED ProblemDetail`
   - Ngữ cảnh: `ApiExceptionHandler trả 409 BAN_REQUIRED (committed non-2xx)`
8. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `createWarning(targetRole, levelAfter, caseId, reason)` · Nhánh `Biện pháp Cảnh cáo (POST /warnings)` → `Mức hiện tại < HEAVY`
9. `ModerationWorkflowServiceImpl` → `AccountService` — `applyWarningStatus(nextCount, levelAfter, now + 90d)`
10. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi ModerationLog WARN (+ AdminLog nếu Admin)`
11. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(targetUserId, WARNING_ISSUED + appealLink)`
12. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT và đẩy SSE notification.created`
13. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `WarningResponse`
14. `ModerationWorkflowController` → `Client` — `200 OK WarningResponse`
15. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/bans {targetUserId, kind, reason}` · Nhánh `Biện pháp Ban (POST /bans)`
16. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `banUser(actor, caseId, targetUserId, kind, reason)`
17. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld + requireValidSanctionTarget(isBan=true)`
18. `ModerationWorkflowServiceImpl` → `AccountService` — `getWarningStatusForUpdate(targetUserId)`
19. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `createBan(kiểm không trùng ACTIVE, tính 30d/90d/PERMANENT, lưu targetRole)`
20. `ModerationWorkflowServiceImpl` → `AccountService` — `changeStatus(BANNED, endsAt) (+ revokeModeratorRole nếu ban Mod)`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi ModerationLog BAN (+ AdminLog BAN và REVOKE_MOD_ON_BAN nếu Admin ban Mod)`
   - Ngữ cảnh: `Trong cùng giao dịch gọi SessionService.revokeAll và OwnerSuccessionService.handleOwnerUnavailable`
22. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(targetUserId, BANNED + appealLink)`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `COMMIT, rồi đẩy SSE session.revoked + notification.created và gửi email BANNED`
24. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResponse`
25. `ModerationWorkflowController` → `Client` — `200 OK BanResponse`

<!-- sequence-steps:end -->

Sau khi hoàn tất chế tài, Mod/Admin gửi lệnh kết luận vụ (`POST /conclude`) theo sơ đồ tuần tự dùng chung dưới đây:

![Biểu đồ tuần tự phía server — kết luận vụ báo cáo](../M08_common/diagrams/m08-common-be-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/conclude {conclusion, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, bind caseId, kiểm @Valid ConcludeCaseRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `concludeCase(actor, caseId, conclusion, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(transaction)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
6. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
7. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `Optional<ReportCase> (khóa PESSIMISTIC_WRITE)`
8. `CaseResolutionServiceImpl` → `CaseAccessGuard` — `requireHeldByActor(actor, reportCase, subject, now)`
9. `CaseAccessGuard` → `CaseResolutionServiceImpl` — `ném BusinessException(404/409)` · Nhánh `Không thấy, đã đóng, tự nhả 30 phút hoặc người khác giữ`
10. `ModerationWorkflowServiceImpl` → `Client` — `404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả 404/409 ProblemDetail`
11. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ném BusinessException(BAN_REQUIRED)` · Nhánh `conclusion == ACTION_TAKEN và isBanRequest == true nhưng chưa ban trong vụ`
12. `ModerationWorkflowServiceImpl` → `Client` — `409 BAN_REQUIRED`
   - Ngữ cảnh: `Giao dịch rollback, giữ vụ OPEN`
13. `CaseResolutionServiceImpl` → `ReportCase` — `conclude(conclusion, reason.trim, actorId, now)`
14. `CaseResolutionServiceImpl` → `AuditService` — `both(ModerationEntry(CONCLUDE_CASE), AdminEntry(CONCLUDE_CASE))` · Nhánh `actor là ADMIN`
   - Ngữ cảnh: `Đặt status=RESOLVED, conclusion, conclusionReason, concludedById, concludedAt, xóa holderId`
15. `CaseResolutionServiceImpl` → `AuditService` — `moderation(ModerationEntry(CONCLUDE_CASE))` · Nhánh `actor là MODERATOR`
16. `CaseResolutionServiceImpl` → `ReportRepository` — `findHumanReporterIdsByCaseId(caseId)`
17. `ReportRepository` → `CaseResolutionServiceImpl` — `List<Long> humanReporterIds (loại mục AI)`
18. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId, appliedMeasures)`
19. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(reporterId, REPORT_RESULT, genericOutcomeRefs)` · Nhánh `Từng người báo cáo là người dùng (khác actor)`
   - Ngữ cảnh: `Chỉ kết quả chung, không lộ mức xử lý (BR-M08-12)`
20. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(subjectUserId, detailEventType, detailRefs + appealLinkPolicy)` · Nhánh `conclusion == ACTION_TAKEN và có subjectUserId hợp lệ`
   - Ngữ cảnh: `Ẩn danh tính/lý do/ảnh reporter (BR-M08-14), appealLink chỉ cho bài ẩn/cảnh cáo/ban`
21. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch (JPA dirty-checking flush ReportCase + insert log và notifications)`
22. `ModerationWorkflowServiceImpl` → `SseService` — `send(recipientId, notification.created + notification.unread-count)` · Nhánh `Từng người nhận vừa tạo thông báo`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `CaseConcludedResponse`
24. `ModerationWorkflowController` → `Client` — `200 OK CaseConcludedResponse`

<!-- sequence-steps:end -->
