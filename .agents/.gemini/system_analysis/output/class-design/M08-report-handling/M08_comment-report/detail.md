<!-- [Vietnamese Doc] Thiết kế chi tiết biến thể M08_comment-report — Xử lý báo cáo vi phạm đối với Bình luận. -->

# Thiết kế chi tiết: M08 — Xử lý báo cáo vi phạm (Biến thể Bình luận)

Tài liệu này đặc tả hợp đồng API, cấu trúc lớp server, thứ tự thực thi, sơ đồ tuần tự và ma trận kiểm chứng cho biến thể **xử lý báo cáo đối với Bình luận (`targetType = COMMENT`)**. Các giai đoạn dùng chung (`S1` hàng chờ, `S2` mở chi tiết, `S3` nhận xử lý, `S5` kết luận vụ) nằm tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phạm vi nhánh và truy vết sang yêu cầu

| Nhánh nghiệp vụ | Yêu cầu FR / BR | Kịch bản SC / US | Thao tác |
|---|---|---|---|
| Hàng chờ lọc Bình luận, mở chi tiết (kể cả bình luận đã xóa/xóa hẳn và ngữ cảnh bài cha), nhận xử lý | `FR-M08-02.*`, `03.*`, `04.*`; `BR-M08-06..09`, `46` | `SC-M08-002`, `SC-M08-003`; `UC-M08-021`, `003`, `004` | `A01`, `A02`, `A03` ([M08_common](../M08_common/detail.md)) |
| Ẩn bình luận vi phạm & trừ `1` điểm/upvote | `FR-M08-06.01..06`, `FR-M08-16.01`; `BR-M08-10`, `28` | `SC-M08-004` (`E7`, `E14`, `E16`), `SC-M08-007` (`E1`, `E3–E8`); `UC-M08-006`, `008` | `A08` |
| Xét bình luận bị AI ẩn tạm (0,5–<0,9): Khôi phục (`NORMAL`, không trừ điểm) hoặc Xác nhận vi phạm (giữ `HIDDEN`, trừ `1` điểm/upvote, đặt `isBanRequest = true` nếu tác giả `HEAVY`) | `FR-M08-07.01..05`, `FR-M08-14.11`; `BR-M08-29`, `30` | `SC-M08-006` (`E2–E5`, `E6–E10`); `UC-M08-007` | `A09` |
| Cảnh cáo / Ban tác giả hoặc cảnh cáo người báo cáo ác ý trong cùng vụ Bình luận | `FR-M08-08..11`; `BR-M08-20..27` | `SC-M08-004` (`E8–E10`), `SC-M08-008`, `SC-M08-010` | `A07` → ủy quyền [M08_user-report](../M08_user-report/detail.md) |
| Kết luận vụ Bình luận (`ACTION_TAKEN` gửi `COMMENT_HIDDEN` với **`appealLink = null`** / `DISMISSED`) | `FR-M08-05.01..12`; `BR-M08-12..14` | `SC-M08-004` (`M5–M6`), `SC-M08-005` (`E4`); `UC-M08-005` | `A04` ([M08_common](../M08_common/detail.md)) |

---

## 2. Biểu đồ lớp thiết kế

### 2.1 Biểu đồ lớp phía client

Biểu đồ lớp giao diện phía client dùng chung được định nghĩa tại [M08_common §6.2](../M08_common/detail.md#62-biểu-đồ-lớp-phía-client-dùng-chung-canonical-client-class-diagram):

![Biểu đồ lớp thiết kế phía client dùng chung M08](../M08_common/diagrams/m08-common-client-classes.svg)

Điểm gắn kết đặc thù của biến thể **Bình luận**:
- `CaseTargetView` đọc `target.kind === 'COMMENT'` để hiển thị nội dung bình luận, tiêu đề/liên kết bài viết cha, nhãn trạng thái `NORMAL` / `AI đã ẩn chờ xét` / `Đã ẩn` và chú thích bình luận bị ẩn không hỗ trợ khiếu nại.
- `CaseActionPanel` hiển thị `Ẩn bình luận` (vụ thường `target-comment`) hoặc `Khôi phục bình luận` + `Giữ ẩn (xác nhận vi phạm)` (vụ AI ẩn `flagged-comment`), cùng các nút chế tài tác giả/người báo cáo.

### 2.2 Biểu đồ lớp phía server

Sơ đồ dưới đây hợp nhất các lớp server cho hai lệnh đặc thù (`POST /content-hide` và `POST /flag-review` trên `COMMENT`), tuân thủ ranh giới tầng `ARCH-001` §5.2:

```mermaid
classDiagram
    direction TB

    class ModerationWorkflowController {
        <<controller>>
        -ModerationWorkflowService workflowService
        +hideContent(long caseId, HideContentRequest req) ContentHideResponse
        +reviewFlag(long caseId, ReviewFlagRequest req) FlagReviewResponse
        +conclude(long caseId, ConcludeCaseRequest req) CaseConcludedResponse
    }

    class HideContentRequest {
        <<dto>>
        +String reason
    }

    class ReviewFlagRequest {
        <<dto>>
        +FlagReviewDecision decision
        +String reason
    }

    class ContentHideResponse {
        <<dto>>
        +long caseId
        +String targetType
        +long targetId
        +String modState
        +int deductedPoints
        +Instant appliedAt
    }

    class FlagReviewResponse {
        <<dto>>
        +long caseId
        +long targetId
        +FlagReviewDecision decision
        +String modState
        +int deductedPoints
        +boolean isBanRequest
    }

    class ModerationWorkflowServiceImpl {
        <<service>>
        -TransactionTemplate tx
        -CaseResolutionService caseResolutionService
        -PostModerationService postModerationService
        -UserQueryService userQueryService
        -AccountService accountService
        -AuditService auditService
        +hideContent(CurrentUser actor, long caseId, String reason) ContentHideResponse
        +reviewFlag(CurrentUser actor, long caseId, FlagReviewDecision decision, String reason) FlagReviewResponse
    }

    class CaseResolutionServiceImpl {
        <<service>>
        -ReportCaseRepository reportCaseRepository
        -ReportRepository reportRepository
        -CaseAccessGuard caseAccessGuard
        +lockAndVerifyHeld(CurrentUser actor, long caseId, ReportTargetType expectedType, Instant now) HeldCaseContext
        +requirePendingAiReview(long caseId) void
        +markBanRequest(long caseId) void
    }

    class CaseAccessGuard {
        <<policy>>
        +requireHeldByActor(CurrentUser actor, ReportCase reportCase, UserSummary subject, Instant now) void
    }

    class AuditService {
        <<service>>
        -ModerationLogRepository moderationLogRepository
        -AdminLogRepository adminLogRepository
        +moderation(ModerationEntry entry) void
        +both(ModerationEntry modEntry, AdminEntry adminEntry) void
    }

    class PostModerationService {
        <<service>>
        -CommentRepository commentRepository
        +hideComment(long commentId, long actorId) CommentHideOutcome
        +restoreAiHiddenComment(long commentId, long actorId) CommentFlagOutcome
        +confirmAiHiddenCommentViolation(long commentId, long actorId) CommentHideOutcome
    }

    class AccountService {
        <<service>>
        -UserRepository userRepository
        +addPoints(long userId, int delta) void
    }

    class UserQueryService {
        <<service>>
        +getUserSummary(long userId) UserSummary
        +getRestriction(long userId) UserRestrictionView
    }

    class ReportCaseRepository {
        <<repository>>
        +findByIdForUpdate(long caseId) Optional~ReportCase~
    }

    class ReportRepository {
        <<repository>>
        +existsAiMidConfidenceReport(long caseId) boolean
    }

    class CommentRepository {
        <<repository>>
        +findByIdForUpdate(long commentId) Optional~Comment~
    }

    class ReportCase {
        <<entity>>
        +long id
        +ReportTargetType targetType
        +Long commentId
        +ReportCaseStatus status
        +Long holderId
        +Instant lastHolderActionAt
        +boolean isBanRequest
        +touchHold(Instant now) void
        +markBanRequest() void
    }

    class Comment {
        <<entity>>
        +long id
        +long postId
        +long authorId
        +CommentStatus status
        +CommentModState modState
        +int upvoteCount
        +boolean pointsDeducted
        +hide() int
        +restoreFromAiHide() void
        +confirmViolationDeductPoints() int
    }

    class ModerationLog {
        <<entity>>
        +long id
        +long moderatorId
        +ModerationActionType actionType
        +String targetType
        +long targetId
        +Long reportCaseId
        +String reason
        +Instant createdAt
    }

    class AdminLog {
        <<entity>>
        +long id
        +long adminId
        +AdminActionType actionType
        +String targetType
        +long targetId
        +String reason
        +Instant createdAt
    }

    ModerationWorkflowController --> ModerationWorkflowServiceImpl : delegates
    ModerationWorkflowController ..> HideContentRequest : validates
    ModerationWorkflowController ..> ReviewFlagRequest : validates
    ModerationWorkflowController ..> ContentHideResponse : returns
    ModerationWorkflowController ..> FlagReviewResponse : returns
    ModerationWorkflowServiceImpl --> CaseResolutionServiceImpl : verifies hold
    ModerationWorkflowServiceImpl --> PostModerationService : mutates comment
    ModerationWorkflowServiceImpl --> UserQueryService : reads author
    ModerationWorkflowServiceImpl --> AccountService : deducts points
    ModerationWorkflowServiceImpl --> AuditService : writes audit
    CaseResolutionServiceImpl --> ReportCaseRepository : locks case
    CaseResolutionServiceImpl --> ReportRepository : checks AI report
    CaseResolutionServiceImpl --> CaseAccessGuard : checks scope and hold
    ReportCaseRepository ..> ReportCase : manages
    PostModerationService --> CommentRepository : locks comment
    CommentRepository ..> Comment : manages
    AuditService ..> ModerationLog : inserts
    AuditService ..> AdminLog : inserts for Admin
```

![Biểu đồ lớp thiết kế phía server — biến thể Bình luận](diagrams/m08-comment-server-classes.svg)

---

## 3. Hợp đồng API, ví dụ payload JSON và lỗi RFC 9457

### 3.1 `POST /api/v1/mod/reports/{caseId}/content-hide` (Ẩn bình luận)

Request JSON:
```json
{
  "reason": "Bình luận xúc phạm trực tiếp thành viên khác trong chủ đề thảo luận."
}
```

Response `200 OK`:
```json
{
  "caseId": 84,
  "targetType": "COMMENT",
  "targetId": 1920,
  "modState": "HIDDEN",
  "deductedPoints": 5,
  "appliedAt": "2026-12-06T03:20:10Z"
}
```

### 3.2 `POST /api/v1/mod/reports/{caseId}/flag-review` (Xét bình luận bị AI ẩn 0,5–<0,9)

Request JSON (khôi phục — không vi phạm):
```json
{
  "decision": "RESTORE",
  "reason": "Bình luận bị AI nhận nhầm ngữ cảnh, không vi phạm."
}
```

Request JSON (xác nhận vi phạm — giữ ẩn):
```json
{
  "decision": "CONFIRM_VIOLATION",
  "reason": "Xác nhận bình luận công kích cá nhân theo điểm AI 0.78."
}
```

Response `200 OK` (xác nhận vi phạm khi tác giả đang mức `HEAVY`):
```json
{
  "caseId": 95,
  "targetId": 2044,
  "decision": "CONFIRM_VIOLATION",
  "modState": "HIDDEN",
  "deductedPoints": 3,
  "isBanRequest": true
}
```

### 3.3 Ví dụ lỗi RFC 9457 (`409 CONFLICT` — bình luận không ở trạng thái AI ẩn chờ xét)

```json
{
  "type": "about:blank",
  "title": "Không thể xét lại bình luận",
  "status": 409,
  "detail": "Bình luận #2044 đã được xét trước đó hoặc không phải bình luận bị AI ẩn tạm.",
  "instance": "/api/v1/mod/reports/95/flag-review",
  "code": "CONFLICT"
}
```

---

## 4. Bảng thực thi theo thứ tự lời gọi

Bảng dưới mô tả thứ tự lời gọi thực tế cho thao tác **Xét bình luận bị AI ẩn (`POST /flag-review`, nhánh `CONFIRM_VIOLATION`)** kèm hai ca lỗi cụ thể sau bước khóa/kiểm tra:

| Bước | Thành phần gọi → nhận | Hành động thực thi | Trạng thái DB / Giao dịch | Phản hồi HTTP & UI |
|---|---|---|---|---|
| 1 | `Client` → `RequestGateFilter` | Kiểm JWT, `sid`, vai trò DB (`MODERATOR`/`ADMIN`), trạng thái tài khoản, `MAINTENANCE`. | Chỉ đọc. | `401 TOKEN_EXPIRED` → `refreshOnce()`; `503 MAINTENANCE` (Mod). |
| 2 | `ModerationWorkflowController` → `ModerationWorkflowServiceImpl.reviewFlag` | Bind `caseId`, kiểm `@Valid ReviewFlagRequest` (`decision = CONFIRM_VIOLATION` yêu cầu `reason` không rỗng), mở giao dịch `TransactionTemplate.execute(...)`. | Bắt đầu giao dịch DB. | Thiếu `reason` → `400 VALIDATION_FAILED`, FE giữ dialog và báo lỗi tại ô `reason`. |
| 3 | `CaseResolutionServiceImpl` → `ReportCaseRepository.findByIdForUpdate` + `CaseAccessGuard` | Khóa bi quan `ReportCase`, kiểm `targetType == COMMENT`, phạm vi `BR-M08-46`, `status == OPEN`, giữ hợp lệ 30 phút và `reportCase.touchHold(now)`. Kiểm `ReportRepository.existsAiMidConfidenceReport(caseId)`. | `SELECT ... FOR UPDATE` trên `report_cases`; cập nhật `lastHolderActionAt` trong bộ nhớ entity. | **Ca lỗi 1 (người khác đã nhận sau khi quá 30 phút):** ném `BusinessException(CASE_HELD_BY_OTHER)` → **rollback toàn bộ**, HTTP `409 CASE_HELD_BY_OTHER`; FE đóng dialog, tải lại vụ về chế độ chỉ đọc `held-by-other`. |
| 4 | `PostModerationService` → `CommentRepository.findByIdForUpdate` | Khóa bi quan `Comment`. Kiểm `comment.modState == HIDDEN`, `comment.status != PURGED` và `!comment.pointsDeducted` (chưa từng xác nhận vi phạm trước đó). | `SELECT ... FOR UPDATE` trên `comments`. | **Ca lỗi 2 (bình luận đã được xét trước đó hoặc đã xóa hẳn sau bước touchHold):** ném `BusinessException(CONFLICT)` → **rollback toàn bộ** (kể cả `touchHold`, không trừ điểm, không đặt `isBanRequest`, không ghi log), HTTP `409 CONFLICT`; FE tải lại vụ để đồng bộ trạng thái thật. |
| 5 | `PostModerationService` → `Comment.confirmViolationDeductPoints()` | Giữ nguyên `modState = HIDDEN`, đặt `pointsDeducted = true`, tính `deductedPoints = upvoteCount * PointRules.COMMENT_UPVOTE` (`1`). | Thay đổi managed entity `Comment`. | Tiếp tục trong cùng giao dịch. |
| 6 | `ModerationWorkflowServiceImpl` → `AccountService.addPoints` | Nếu `deductedPoints > 0` → trừ `deductedPoints` khỏi `users.total_points` của tác giả. | `UPDATE users` trong cùng giao dịch. | Tiếp tục trong cùng giao dịch. |
| 7 | `ModerationWorkflowServiceImpl` → `UserQueryService.getRestriction` + `CaseResolutionServiceImpl.markBanRequest` | Đọc mức cảnh cáo hiện hành của tác giả. Nếu `warningLevel == HEAVY` → gọi `reportCase.markBanRequest()` (`is_ban_request = true`, **không** phát sinh cảnh cáo thứ 7 theo `SC-M08-006 E5.4`). | Thay đổi managed entity `ReportCase.isBanRequest = true`. | Tiếp tục trong cùng giao dịch. |
| 8 | `ModerationWorkflowServiceImpl` → `AuditService` | Mod → `auditService.moderation(HIDE_CONTENT, COMMENT, commentId, caseId, reason)`; Admin → `auditService.both(...)`. | `INSERT moderation_logs` (+ `admin_logs` nếu Admin). | Tiếp tục trong cùng giao dịch. |
| 9 | `TransactionTemplate` commit → `Controller` | Commit giao dịch (JPA dirty-checking flush `Comment`, `ReportCase`, `User`, logs). | DB **đã commit** xác nhận ẩn bình luận, trừ điểm và cờ `is_ban_request` (nếu `HEAVY`); vụ vẫn `OPEN`. | `200 OK FlagReviewResponse`. FE invalidate cache vụ; nếu `isBanRequest == true`, màn hình chuyển sang hiển thị banner `Vụ có yêu cầu ban` và tắt `Kết luận: Có xử lý` tới khi ban. Nếu mất mạng sau commit → dữ liệu đã lưu, FE không suy ra rollback mà tải lại vụ. |

---

## 5. Biểu đồ tuần tự chi tiết

### 5.1 Phía client

Luồng phía client dùng chung cho mở hàng chờ, mở chi tiết, nhận xử lý, mở hộp thoại biện pháp và kết luận vụ tại [M08_common §7](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung):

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
- [Sơ đồ tuần tự server — S5 Kết luận vụ](../M08_common/diagrams/m08-common-be-conclude-sequence.svg) *(lưu ý cho biến thể Bình luận: `NotificationService.notify` gửi `COMMENT_HIDDEN` với `appealLink = null`)*

#### 5.2.1 Ẩn bình luận vi phạm (`POST /api/v1/mod/reports/{caseId}/content-hide`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant CG as CaseAccessGuard
    participant RCR as ReportCaseRepository
    participant PM as PostModerationService
    participant CR as CommentRepository
    participant CM as Comment
    participant AS as AccountService
    participant AU as AuditService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/content-hide {reason}
    C->>C: lấy CurrentUser, kiểm @Valid HideContentRequest
    C->>W: hideContent(actor, caseId, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, COMMENT, now)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: Optional<ReportCase> (PESSIMISTIC_WRITE)
    CS->>CG: requireHeldByActor(actor, reportCase, authorSummary, now)
    break Không thấy, ẩn BR-M08-46, đã đóng, tự nhả 30 phút hoặc người khác giữ
        CG-->>CS: ném BusinessException(404 / 409)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler trả ProblemDetail
        W-->>HTTP: 404 / 409 ProblemDetail
    end
    CS->>CS: reportCase.touchHold(now)
    CS-->>W: HeldCaseContext(caseId, commentId, authorId)
    W->>PM: hideComment(commentId, actor.id)
    PM->>CR: findByIdForUpdate(commentId)
    CR-->>PM: Optional<Comment> (PESSIMISTIC_WRITE)
    break Bình luận đã HIDDEN hoặc status == PURGED
        PM-->>W: ném BusinessException(CONFLICT)
        Note over W,HTTP: Giao dịch rollback hoàn toàn, không trừ điểm, không ghi audit
        W-->>HTTP: 409 CONFLICT ProblemDetail
    end
    PM->>CM: hide()
    Note over PM,CM: Đặt modState=HIDDEN, tính deductedPoints = upvoteCount*1 nếu chưa pointsDeducted
    PM-->>W: CommentHideOutcome(commentId, authorId, deductedPoints)
    opt deductedPoints > 0
        W->>AS: addPoints(authorId, -deductedPoints)
    end
    alt actor là ADMIN
        W->>AU: both(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason), AdminEntry(HIDE_CONTENT))
    else actor là MODERATOR
        W->>AU: moderation(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason))
    end
    W->>W: commit giao dịch (JPA flush Comment, ReportCase.lastHolderActionAt, User, logs)
    W-->>C: ContentHideResponse(caseId, COMMENT, commentId, HIDDEN, deductedPoints, now)
    C-->>HTTP: 200 OK ContentHideResponse
```

![Biểu đồ tuần tự phía server — ẩn bình luận bị báo cáo](diagrams/m08-comment-be-hide-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/content-hide {reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, kiểm @Valid HideContentRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, COMMENT, now)`
6. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
7. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `Optional<ReportCase> (PESSIMISTIC_WRITE)`
8. `CaseResolutionServiceImpl` → `CaseAccessGuard` — `requireHeldByActor(actor, reportCase, authorSummary, now)`
9. `CaseAccessGuard` → `CaseResolutionServiceImpl` — `ném BusinessException(404 / 409)` · Nhánh `Không thấy, ẩn BR-M08-46, đã đóng, tự nhả 30 phút hoặc người khác giữ`
10. `ModerationWorkflowServiceImpl` → `Client` — `404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả ProblemDetail`
11. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `reportCase.touchHold(now)`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `HeldCaseContext(caseId, commentId, authorId)`
13. `ModerationWorkflowServiceImpl` → `PostModerationService` — `hideComment(commentId, actor.id)`
14. `PostModerationService` → `CommentRepository` — `findByIdForUpdate(commentId)`
15. `CommentRepository` → `PostModerationService` — `Optional<Comment> (PESSIMISTIC_WRITE)`
16. `PostModerationService` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT)` · Nhánh `Bình luận đã HIDDEN hoặc status == PURGED`
17. `ModerationWorkflowServiceImpl` → `Client` — `409 CONFLICT ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback hoàn toàn, không trừ điểm, không ghi audit`
18. `PostModerationService` → `Comment` — `hide()`
19. `PostModerationService` → `ModerationWorkflowServiceImpl` — `CommentHideOutcome(commentId, authorId, deductedPoints)`
   - Ngữ cảnh: `Đặt modState=HIDDEN, tính deductedPoints = upvoteCount*1 nếu chưa pointsDeducted`
20. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `deductedPoints > 0`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `both(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason), AdminEntry(HIDE_CONTENT))` · Nhánh `actor là ADMIN`
22. `ModerationWorkflowServiceImpl` → `AuditService` — `moderation(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason))` · Nhánh `actor là MODERATOR`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch (JPA flush Comment, ReportCase.lastHolderActionAt, User, logs)`
24. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `ContentHideResponse(caseId, COMMENT, commentId, HIDDEN, deductedPoints, now)`
25. `ModerationWorkflowController` → `Client` — `200 OK ContentHideResponse`

<!-- sequence-steps:end -->

#### 5.2.2 Xét bình luận bị AI ẩn 0,5–<0,9 (`POST /api/v1/mod/reports/{caseId}/flag-review`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant PM as PostModerationService
    participant CR as CommentRepository
    participant CM as Comment
    participant UQ as UserQueryService
    participant AS as AccountService
    participant AU as AuditService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}
    C->>C: kiểm @Valid ReviewFlagRequest
    C->>W: reviewFlag(actor, caseId, decision, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, COMMENT, now)
    CS->>CS: requirePendingAiReview(caseId) và touchHold(now)
    CS-->>W: HeldCaseContext(caseId, commentId, authorId)
    W->>PM: loadAiHiddenCommentForUpdate(commentId)
    PM->>CR: findByIdForUpdate(commentId)
    CR-->>PM: Optional<Comment>
    break Bình luận không ở trạng thái HIDDEN chờ xét hoặc đã PURGED
        PM-->>W: ném BusinessException(CONFLICT)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler trả 409 CONFLICT
        W-->>HTTP: 409 CONFLICT ProblemDetail
    end
    alt decision == RESTORE (Không vi phạm, khôi phục hiển thị)
        PM->>CM: restoreFromAiHide()
        Note over PM,CM: Đặt modState=NORMAL, không trừ điểm (BR-M08-30)
        W->>AU: ghi audit khôi phục bình luận (Admin dùng both, Mod dùng moderation)
        W->>W: commit giao dịch
        W-->>C: FlagReviewResponse(caseId, commentId, RESTORE, NORMAL, 0, false)
    else decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)
        PM->>CM: confirmViolationDeductPoints()
        Note over PM,CM: Giữ modState=HIDDEN, đặt pointsDeducted=true, tính upvoteCount*1
        opt deductedPoints > 0
            W->>AS: addPoints(authorId, -deductedPoints)
        end
        W->>UQ: getRestriction(authorId)
        UQ-->>W: UserRestrictionView(warningLevel)
        opt warningLevel == HEAVY
            W->>CS: markBanRequest(caseId)
            Note over W,CS: Không thêm cảnh cáo thứ 7, đặt is_ban_request=true (SC-M08-006 E5.4)
        end
        W->>AU: ghi audit HIDE_CONTENT (Admin dùng both, Mod dùng moderation)
        W->>W: commit giao dịch
        W-->>C: FlagReviewResponse(caseId, commentId, CONFIRM_VIOLATION, HIDDEN, deductedPoints, isBanRequest)
    end
    C-->>HTTP: 200 OK FlagReviewResponse
```

![Biểu đồ tuần tự phía server — xét bình luận bị AI ẩn tạm](diagrams/m08-comment-be-flag-review-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `kiểm @Valid ReviewFlagRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `reviewFlag(actor, caseId, decision, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, COMMENT, now)`
6. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `requirePendingAiReview(caseId) và touchHold(now)`
7. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `HeldCaseContext(caseId, commentId, authorId)`
8. `ModerationWorkflowServiceImpl` → `PostModerationService` — `loadAiHiddenCommentForUpdate(commentId)`
9. `PostModerationService` → `CommentRepository` — `findByIdForUpdate(commentId)`
10. `CommentRepository` → `PostModerationService` — `Optional<Comment>`
11. `PostModerationService` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT)` · Nhánh `Bình luận không ở trạng thái HIDDEN chờ xét hoặc đã PURGED`
12. `ModerationWorkflowServiceImpl` → `Client` — `409 CONFLICT ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả 409 CONFLICT`
13. `PostModerationService` → `Comment` — `restoreFromAiHide()` · Nhánh `decision == RESTORE (Không vi phạm, khôi phục hiển thị)`
14. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi audit khôi phục bình luận (Admin dùng both, Mod dùng moderation)`
   - Ngữ cảnh: `Đặt modState=NORMAL, không trừ điểm (BR-M08-30)`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch`
16. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `FlagReviewResponse(caseId, commentId, RESTORE, NORMAL, 0, false)`
17. `PostModerationService` → `Comment` — `confirmViolationDeductPoints()` · Nhánh `decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)`
18. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)` → `deductedPoints > 0`
   - Ngữ cảnh: `Giữ modState=HIDDEN, đặt pointsDeducted=true, tính upvoteCount*1`
19. `ModerationWorkflowServiceImpl` → `UserQueryService` — `getRestriction(authorId)` · Nhánh `decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)`
20. `UserQueryService` → `ModerationWorkflowServiceImpl` — `UserRestrictionView(warningLevel)`
21. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `markBanRequest(caseId)` · Nhánh `decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)` → `warningLevel == HEAVY`
   - Ngữ cảnh: `Không thêm cảnh cáo thứ 7, đặt is_ban_request=true (SC-M08-006 E5.4)`
22. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi audit HIDE_CONTENT (Admin dùng both, Mod dùng moderation)` · Nhánh `decision == CONFIRM_VIOLATION (Xác nhận vi phạm, giữ ẩn)`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch`
24. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `FlagReviewResponse(caseId, commentId, CONFIRM_VIOLATION, HIDDEN, deductedPoints, isBanRequest)`
25. `ModerationWorkflowController` → `Client` — `200 OK FlagReviewResponse`

<!-- sequence-steps:end -->

---

## 6. Ma trận kiểm chứng kịch bản và trường hợp mức triển khai

### 6.1 Ma trận kiểm chứng kịch bản `SC-M08`

| Kịch bản / Nhánh | Nội dung kiểm chứng | Lớp / Cơ chế đáp ứng | Kết quả mong đợi |
|---|---|---|---|
| `SC-M08-002` (`M1–M4`, `E1–E10`) | Hàng chờ lọc Bình luận, xem chi tiết bình luận (kể cả đã xóa/xóa hẳn và bài cha), chế độ chỉ đọc khi người khác giữ | `ReportQueueServiceImpl`, `PostQueryService.getForModeration`, `CaseAccessGuard` | Hiển thị đủ ngữ cảnh; người khác giữ không làm mới `lastHolderActionAt`; vụ tự thân/Mod trả `404`. |
| `SC-M08-003` (`M1–M2`, `E1–E9`) | Nhận xử lý vụ Bình luận và xử lý tranh chấp | `ReportQueueServiceImpl.claim` | Cập nhật nguyên tử; không ghi `ModerationLog`; tranh chấp trả `409 CASE_HELD_BY_OTHER`. |
| `SC-M08-004` (`E7`, `E14`, `E16`) | Ẩn bình luận trong vụ, bình luận đã ẩn trước đó | `ModerationWorkflowServiceImpl.hideContent`, `Comment.hide()` | Trừ `1` điểm/upvote; đã ẩn → `409 CONFLICT`. |
| `SC-M08-005` (`E4`, `E7–E15`) | Kết luận vụ Bình luận `ACTION_TAKEN` / `DISMISSED` | `ModerationWorkflowServiceImpl.concludeCase`, `NotificationService` | Gửi `COMMENT_HIDDEN` với **`appealLink = null`** cho tác giả (không cho khiếu nại bình luận bị ẩn `BR-M08-13`). |
| `SC-M08-006` (`E2–E5`, `E6–E10`) | Xét bình luận bị AI ẩn 0,5–<0,9: Khôi phục (`NORMAL`, 0 điểm trừ) hoặc Xác nhận vi phạm (giữ `HIDDEN`, `-1 điểm/upvote`, tác giả `HEAVY` đặt `is_ban_request = true` không thêm cảnh cáo thứ 7) | `ModerationWorkflowServiceImpl.reviewFlag`, `PostModerationService.restoreAiHiddenComment` / `confirmAiHiddenCommentViolation`, `CaseResolutionServiceImpl.markBanRequest` | Đáp ứng đầy đủ cả hai nhánh `RESTORE` và `CONFIRM_VIOLATION` kể cả ngoại lệ `E5.4`. |
| `SC-M08-007` (`E1`, `E3–E8`) | Ẩn bình luận thường, không trừ điểm 2 lần, tự nhả 30 phút, Admin ghi 2 log | `Comment.pointsDeducted`, `CaseAccessGuard`, `AuditService.both` | Không trừ trùng điểm; quá 30 phút → `409 CASE_NOT_HELD`; Admin ghi đồng thời `ModerationLog` + `AdminLog`. |

### 6.2 Các trường hợp mức triển khai (`IMP-xx`)

| Mã | Tình huống kỹ thuật | Cơ chế xử lý | Trạng thái DB & UI |
|---|---|---|---|
| `IMP-CMT-01` | Bình luận bị AI ẩn tạm nhưng tác giả đã tự xóa bình luận trước khi Mod kịp xét | `Comment.status == DELETED`, `modState == HIDDEN`; Mod vẫn xem được bản lưu và có thể xác nhận vi phạm trừ điểm hoặc khôi phục cờ kiểm duyệt (bình luận đã xóa vẫn ẩn với người dùng cuối). | Giao dịch cập nhật `pointsDeducted`/`modState` không làm lộ bình luận đã xóa. |
| `IMP-CMT-02` | Bấm gửi `CONFIRM_VIOLATION` hai lần liên tiếp | `Comment.pointsDeducted` đã là `true` ở lần 2 → `PostModerationService` ném `409 CONFLICT` (cùng khóa `PESSIMISTIC_WRITE` trên `ReportCase` → `Comment`). | Không trừ điểm lần 2, không nhân đôi `ModerationLog`. |
| `IMP-CMT-03` | `401 TOKEN_EXPIRED`, `403 FORBIDDEN` (đổi vai trò DB), `503 MAINTENANCE` | `RequestGateFilter` + `AccountGate` + `apiFetch.refreshOnce()`. | Xử lý đồng nhất như [M08_common §4.2](../M08_common/detail.md#42-chuẩn-lỗi-rfc-9457-applicationproblemjson-dùng-chung). |
| `IMP-CMT-04` | Mất kết nối mạng sau khi server đã commit `flag-review` | DB đã lưu trạng thái mới (`NORMAL` hoặc `HIDDEN` + `pointsDeducted` + `isBanRequest`); FE nhận lỗi mạng. | FE nhắc kiểm tra kết nối và tải lại vụ thay vì khẳng định thất bại. |
