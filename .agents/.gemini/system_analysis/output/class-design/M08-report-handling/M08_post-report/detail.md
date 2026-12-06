<!-- [Vietnamese Doc] Thiết kế chi tiết biến thể M08_post-report — Xử lý báo cáo vi phạm đối với Bài viết. -->

# Thiết kế chi tiết: M08 — Xử lý báo cáo vi phạm (Biến thể Bài viết)

Tài liệu này mô tả chi tiết hợp đồng API, cấu trúc lớp phía server, thứ tự thực thi, sơ đồ tuần tự và ma trận kiểm chứng cho biến thể **xử lý báo cáo đối với Bài viết (`targetType = POST`)**. Các giai đoạn dùng chung (`S1` hàng chờ, `S2` mở chi tiết, `S3` nhận xử lý, `S5` kết luận vụ) được định nghĩa đầy đủ tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phạm vi nhánh và truy vết sang yêu cầu

| Nhánh nghiệp vụ | Yêu cầu FR / BR | Kịch bản SC / US | Thao tác |
|---|---|---|---|
| Xem hàng chờ lọc Bài viết, mở điều tra vụ Bài viết (gồm bài đã xóa/tự ẩn/xóa hẳn và tác giả ẩn danh), nhận xử lý vụ | `FR-M08-02.*`, `03.*`, `04.*`; `BR-M08-06..09`, `46` | `SC-M08-002`, `SC-M08-003`; `UC-M08-021`, `003`, `004` | `A01`, `A02`, `A03` ([M08_common](../M08_common/detail.md)) |
| Ẩn bài viết vi phạm & trừ `2` điểm/upvote | `FR-M08-06.01..06`, `FR-M08-16.01`; `BR-M08-10`, `28` | `SC-M08-004` (`M4`, `E6`, `E13`, `E16`), `SC-M08-007` (`M1–M2`, `E2–E8`); `UC-M08-006`, `008` | `A05` |
| Xét bài bị AI gắn cờ (`FLAGGED`): Giữ bài (gỡ cờ → `NORMAL`) hoặc Ẩn bài (`HIDDEN` + trừ điểm) | `FR-M08-07.01..05`; `BR-M08-29`, `30` | `SC-M08-006` (`M1–M2`, `E1`, `E6–E10`); `UC-M08-007` | `A06` |
| Cảnh cáo / Ban tác giả hoặc cảnh cáo người báo cáo ác ý trong cùng vụ Bài viết | `FR-M08-08..11`; `BR-M08-20..27` | `SC-M08-004` (`E8–E10`), `SC-M08-008`, `SC-M08-010` | `A07` → ủy quyền [M08_user-report](../M08_user-report/detail.md) |
| Kết luận vụ Bài viết (`ACTION_TAKEN` có `appealLink` cho bài bị ẩn / `DISMISSED`) | `FR-M08-05.01..12`; `BR-M08-12..14` | `SC-M08-004` (`M5–M6`), `SC-M08-005` (`M1–M2`, `E3`); `UC-M08-005` | `A04` ([M08_common](../M08_common/detail.md)) |

---

## 2. Biểu đồ lớp thiết kế

### 2.1 Biểu đồ lớp phía client

Toàn bộ cấu trúc lớp giao diện phía client dùng chung được vẽ tại [M08_common §6.2](../M08_common/detail.md#62-biểu-đồ-lớp-phía-client-dùng-chung-canonical-client-class-diagram):

![Biểu đồ lớp thiết kế phía client dùng chung M08](../M08_common/diagrams/m08-common-client-classes.svg)

Điểm gắn kết đặc thù của biến thể **Bài viết**:
- `CaseTargetView` đọc `target.kind === 'POST'` để hiển thị tiêu đề, nội dung đầy đủ, ảnh/mã nguồn, danh tính thật của tác giả ẩn danh (`target-anonymous`), hoặc banner bản lưu nếu `post.status` là `DELETED` / `PURGED` (`deleted`).
- `CaseActionPanel` render nhóm nút `Ẩn bài` (khi `modState === 'NORMAL'`) hoặc `Giữ bài (gỡ cờ)` + `Ẩn bài` (khi `modState === 'FLAGGED'`), cùng các nút `Cảnh cáo tác giả`, `Ban tác giả`, `Cảnh cáo người báo cáo ác ý`.
- `ModReportCasePage` kích hoạt `AdministrationApi.hideContent(caseId, { reason })` hoặc `AdministrationApi.reviewFlag(caseId, { decision, reason })` qua `useMutation`, sau khi `200` tự invalidate `['administration', 'reports', caseId]` để cập nhật danh sách `appliedMeasures` và trạng thái `modState`.

### 2.2 Biểu đồ lớp phía server

Sơ đồ dưới đây hợp nhất các lớp server tham gia hai lệnh đặc thù (`POST /content-hide` và `POST /flag-review`) cùng phần điều phối vụ bài viết, tuân thủ ranh giới tầng `ARCH-001` §5.2 (`workflow` → `administration` L6 + `post` L4 + `user` L2 + `notification` L7):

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
        -CaseAccessGuard caseAccessGuard
        +lockAndVerifyHeld(CurrentUser actor, long caseId, ReportTargetType expectedType, Instant now) HeldCaseContext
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
        -PostRepository postRepository
        +hidePost(long postId, long actorId) PostHideOutcome
        +clearPostFlag(long postId, long actorId) PostFlagOutcome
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

    class PostRepository {
        <<repository>>
        +findByIdForUpdate(long postId) Optional~Post~
    }

    class ReportCase {
        <<entity>>
        +long id
        +ReportTargetType targetType
        +Long postId
        +ReportCaseStatus status
        +Long holderId
        +Instant lastHolderActionAt
        +boolean isBanRequest
        +touchHold(Instant now) void
        +markBanRequest() void
    }

    class Post {
        <<entity>>
        +long id
        +long authorId
        +PostStatus status
        +PostModState modState
        +int upvoteCount
        +boolean pointsDeducted
        +hide() int
        +clearFlag() void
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
    ModerationWorkflowServiceImpl --> PostModerationService : mutates post
    ModerationWorkflowServiceImpl --> UserQueryService : reads author
    ModerationWorkflowServiceImpl --> AccountService : deducts points
    ModerationWorkflowServiceImpl --> AuditService : writes audit
    CaseResolutionServiceImpl --> ReportCaseRepository : locks case
    CaseResolutionServiceImpl --> CaseAccessGuard : checks scope and hold
    ReportCaseRepository ..> ReportCase : manages
    PostModerationService --> PostRepository : locks post
    PostRepository ..> Post : manages
    AuditService ..> ModerationLog : inserts
    AuditService ..> AdminLog : inserts for Admin
```

![Biểu đồ lớp thiết kế phía server — biến thể Bài viết](diagrams/m08-post-server-classes.svg)

---

## 3. Hợp đồng API, ví dụ payload JSON và lỗi RFC 9457

### 3.1 `POST /api/v1/mod/reports/{caseId}/content-hide` (Ẩn bài viết)

Request JSON:
```json
{
  "reason": "Bài viết chứa nội dung quấy rối cá nhân vi phạm chuẩn mực cộng đồng."
}
```

Response `200 OK`:
```json
{
  "caseId": 81,
  "targetType": "POST",
  "targetId": 412,
  "modState": "HIDDEN",
  "deductedPoints": 14,
  "appliedAt": "2026-12-06T03:15:20Z"
}
```

### 3.2 `POST /api/v1/mod/reports/{caseId}/flag-review` (Xét bài bị AI gắn cờ)

Request JSON (gỡ cờ — giữ bài):
```json
{
  "decision": "KEEP",
  "reason": "Nội dung là trích dẫn học thuật, không vi phạm."
}
```

Request JSON (xác nhận vi phạm — ẩn bài):
```json
{
  "decision": "HIDE",
  "reason": "Xác nhận phát ngôn thù ghét theo báo cáo AI."
}
```

Response `200 OK` (khi ẩn bài, tác giả chưa ở mức `HEAVY`):
```json
{
  "caseId": 92,
  "targetId": 519,
  "decision": "HIDE",
  "modState": "HIDDEN",
  "deductedPoints": 6,
  "isBanRequest": false
}
```

### 3.3 Ví dụ lỗi RFC 9457 (`409 CONFLICT` — bài đã ẩn trước đó)

```json
{
  "type": "about:blank",
  "title": "Nội dung đã bị ẩn trước đó",
  "status": 409,
  "detail": "Bài viết #412 đã ở trạng thái HIDDEN nên không thể ẩn lần nữa.",
  "instance": "/api/v1/mod/reports/81/content-hide",
  "code": "CONFLICT"
}
```

---

## 4. Bảng thực thi theo thứ tự lời gọi

Bảng dưới trình bày thứ tự gọi thực tế cho thao tác **Ẩn bài viết (`POST /content-hide`)** kèm hai ca lỗi điển hình ngay tại và ngay sau kiểm tra đột biến trạng thái:

| Bước | Thành phần gọi → nhận | Hành động thực thi | Trạng thái DB / Giao dịch | Phản hồi HTTP & UI |
|---|---|---|---|---|
| 1 | `Client` → `RequestGateFilter` | Kiểm JWT, `sid` phiên hiệu lực, vai trò DB (`MODERATOR`/`ADMIN`), trạng thái tài khoản, cờ bảo trì `MAINTENANCE`. | Chỉ đọc phiên & cổng tài khoản. | Nếu hết hạn access token → `401 TOKEN_EXPIRED` (FE `refreshOnce` thử lại); nếu bảo trì (Mod) → `503 MAINTENANCE`. |
| 2 | `ModerationWorkflowController` → `ModerationWorkflowServiceImpl.hideContent` | Bind `caseId`, kiểm `@Valid HideContentRequest` (`reason` không rỗng), mở giao dịch viết bằng `TransactionTemplate.execute(...)`. | Bắt đầu giao dịch DB. | Nếu `reason` rỗng → `400 VALIDATION_FAILED`, FE giữ dialog & báo lỗi tại ô `reason`. |
| 3 | `CaseResolutionServiceImpl` → `ReportCaseRepository.findByIdForUpdate` | Khóa bi quan `PESSIMISTIC_WRITE` bản ghi `report_cases` theo `caseId`. Kiểm `targetType == POST`. | `SELECT ... FOR UPDATE` trên `report_cases`. | Không tồn tại hoặc `targetType != POST` → rollback, `404 NOT_FOUND` / `400 VALIDATION_FAILED`. |
| 4 | `CaseResolutionServiceImpl` → `CaseAccessGuard.requireHeldByActor` | Kiểm phạm vi self/Mod (`BR-M08-46`), `status == OPEN`, `holderId == actor.id()` và `!ClaimRules.isExpired(lastHolderActionAt, now)`. Nếu đạt → `reportCase.touchHold(now)`. | Cập nhật `last_holder_action_at` trong bộ nhớ managed entity (chưa flush). | **Ca lỗi 1 (tự nhả 30 phút):** ném `BusinessException(CASE_NOT_HELD)` → **rollback toàn bộ**, HTTP `409 CASE_NOT_HELD`; FE đóng dialog, đặt `wasReleasedNotice = true`, tải lại vụ sang trạng thái `released` (chưa ẩn bài). |
| 5 | `PostModerationService` → `PostRepository.findByIdForUpdate` | Khóa bi quan `Post` theo `reportCase.postId`. Kiểm `post.modState != HIDDEN` và `post.status != PURGED`. | `SELECT ... FOR UPDATE` trên `posts`. | **Ca lỗi 2 (bài đã ẩn hoặc đã xóa hẳn sau bước touchHold):** ném `BusinessException(CONFLICT)` → **rollback toàn bộ** (kể cả `touchHold` ở bước 4, không trừ điểm, không ghi audit), HTTP `409 CONFLICT`; FE báo bài đã ẩn/xóa hẳn và tải lại vụ. |
| 6 | `PostModerationService` → `Post.hide()` | Đặt `post.modState = HIDDEN`. Nếu `!post.pointsDeducted` → tính `deductedPoints = post.upvoteCount * PointRules.POST_UPVOTE` (`2`) và đặt `post.pointsDeducted = true`; ngược lại `deductedPoints = 0`. | Thay đổi managed entity `Post` (JPA dirty-checking sẽ flush khi commit). | Tiếp tục trong cùng giao dịch. |
| 7 | `ModerationWorkflowServiceImpl` → `AccountService.addPoints` | Nếu `deductedPoints > 0` → cập nhật `users.total_points = total_points - deductedPoints` cho `post.authorId`. | `UPDATE users` trong cùng giao dịch. | Tiếp tục trong cùng giao dịch. |
| 8 | `ModerationWorkflowServiceImpl` → `AuditService` | Mod → `auditService.moderation(HIDE_CONTENT, POST, postId, caseId, reason)`; Admin → `auditService.both(HIDE_CONTENT, HIDE_CONTENT, ...)`. | `INSERT moderation_logs` (+ `admin_logs` nếu Admin). | Tiếp tục trong cùng giao dịch. |
| 9 | `TransactionTemplate` commit → `Controller` | Commit giao dịch (JPA flush `Post`, `ReportCase.lastHolderActionAt`, `User`, logs). **Không** gửi thông báo kết quả ngay ở bước này (thông báo tổng hợp gửi khi kết luận vụ `S5`, tránh lộ/lặp). | DB **đã commit** `Post.modState = HIDDEN` và trừ điểm; `ReportCase` vẫn `OPEN`. | `200 OK ContentHideResponse`. FE đóng dialog, invalidate cache vụ (hiện `Đã áp dụng: Ẩn bài`). **Lưu ý mất mạng sau commit:** nếu mạng đứt ngay khi trả `200`, thay đổi đã lưu trên DB; client không giả định rollback mà tải lại vụ để thấy trạng thái thật. |

---

## 5. Biểu đồ tuần tự chi tiết

### 5.1 Phía client

Luồng phía client dùng chung cho mở hàng chờ, mở điều tra, nhận xử lý, mở hộp thoại biện pháp (`HIDE_POST` / `FLAG_REVIEW`) và kết luận vụ được trình bày tại [M08_common §7](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung):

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

Các giai đoạn hàng chờ, mở chi tiết, nhận xử lý (`S1–S3`) và kết luận vụ (`S5`) xem tại [M08_common §8](../M08_common/detail.md#8-sơ-đồ-tuần-tự-phía-server-dùng-chung):
- [Sơ đồ tuần tự server — S1/S2/S3](../M08_common/diagrams/m08-common-be-queue-open-claim-sequence.svg)
- [Sơ đồ tuần tự server — S5 Kết luận vụ](../M08_common/diagrams/m08-common-be-conclude-sequence.svg)

#### 5.2.1 Ẩn bài viết vi phạm (`POST /api/v1/mod/reports/{caseId}/content-hide`)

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
    participant PR as PostRepository
    participant P as Post
    participant AS as AccountService
    participant AU as AuditService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/content-hide {reason}
    C->>C: lấy CurrentUser từ SecurityContext, kiểm @Valid HideContentRequest
    C->>W: hideContent(actor, caseId, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, POST, now)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: Optional<ReportCase> (khóa PESSIMISTIC_WRITE)
    CS->>CG: requireHeldByActor(actor, reportCase, authorSummary, now)
    break Vụ không tồn tại, ẩn theo BR-M08-46, đã đóng, tự nhả 30 phút hoặc người khác giữ
        CG-->>CS: ném BusinessException(404 / 409 CASE_NOT_HELD / CASE_HELD_BY_OTHER / CASE_ALREADY_CONCLUDED)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler ánh xạ sang ProblemDetail
        W-->>HTTP: 404 / 409 ProblemDetail
    end
    CS->>CS: reportCase.touchHold(now)
    CS-->>W: HeldCaseContext(caseId, postId, authorId, authorRole)
    W->>PM: hidePost(postId, actor.id)
    PM->>PR: findByIdForUpdate(postId)
    PR-->>PM: Optional<Post> (khóa PESSIMISTIC_WRITE)
    break Bài đã HIDDEN hoặc status == PURGED
        PM-->>W: ném BusinessException(CONFLICT)
        Note over W,HTTP: Giao dịch rollback cả touchHold, không trừ điểm, không ghi audit
        W-->>HTTP: 409 CONFLICT ProblemDetail
    end
    PM->>P: hide()
    Note over PM,P: Đặt modState=HIDDEN, nếu chưa pointsDeducted thì tính upvoteCount*2 và đặt pointsDeducted=true
    PM-->>W: PostHideOutcome(postId, authorId, deductedPoints)
    opt deductedPoints > 0
        W->>AS: addPoints(authorId, -deductedPoints)
    end
    alt actor là ADMIN
        W->>AU: both(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason), AdminEntry(HIDE_CONTENT))
    else actor là MODERATOR
        W->>AU: moderation(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason))
    end
    W->>W: commit giao dịch (JPA flush Post, ReportCase.lastHolderActionAt, User, logs)
    W-->>C: ContentHideResponse(caseId, POST, postId, HIDDEN, deductedPoints, now)
    C-->>HTTP: 200 OK ContentHideResponse
```

![Biểu đồ tuần tự phía server — ẩn bài viết bị báo cáo](diagrams/m08-post-be-hide-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/content-hide {reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser từ SecurityContext, kiểm @Valid HideContentRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, POST, now)`
6. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
7. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `Optional<ReportCase> (khóa PESSIMISTIC_WRITE)`
8. `CaseResolutionServiceImpl` → `CaseAccessGuard` — `requireHeldByActor(actor, reportCase, authorSummary, now)`
9. `CaseAccessGuard` → `CaseResolutionServiceImpl` — `ném BusinessException(404 / 409 CASE_NOT_HELD / CASE_HELD_BY_OTHER / CASE_ALREADY_CONCLUDED)` · Nhánh `Vụ không tồn tại, ẩn theo BR-M08-46, đã đóng, tự nhả 30 phút hoặc người khác giữ`
10. `ModerationWorkflowServiceImpl` → `Client` — `404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler ánh xạ sang ProblemDetail`
11. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `reportCase.touchHold(now)`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `HeldCaseContext(caseId, postId, authorId, authorRole)`
13. `ModerationWorkflowServiceImpl` → `PostModerationService` — `hidePost(postId, actor.id)`
14. `PostModerationService` → `PostRepository` — `findByIdForUpdate(postId)`
15. `PostRepository` → `PostModerationService` — `Optional<Post> (khóa PESSIMISTIC_WRITE)`
16. `PostModerationService` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT)` · Nhánh `Bài đã HIDDEN hoặc status == PURGED`
17. `ModerationWorkflowServiceImpl` → `Client` — `409 CONFLICT ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback cả touchHold, không trừ điểm, không ghi audit`
18. `PostModerationService` → `Post` — `hide()`
19. `PostModerationService` → `ModerationWorkflowServiceImpl` — `PostHideOutcome(postId, authorId, deductedPoints)`
   - Ngữ cảnh: `Đặt modState=HIDDEN, nếu chưa pointsDeducted thì tính upvoteCount*2 và đặt pointsDeducted=true`
20. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `deductedPoints > 0`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `both(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason), AdminEntry(HIDE_CONTENT))` · Nhánh `actor là ADMIN`
22. `ModerationWorkflowServiceImpl` → `AuditService` — `moderation(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason))` · Nhánh `actor là MODERATOR`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch (JPA flush Post, ReportCase.lastHolderActionAt, User, logs)`
24. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `ContentHideResponse(caseId, POST, postId, HIDDEN, deductedPoints, now)`
25. `ModerationWorkflowController` → `Client` — `200 OK ContentHideResponse`

<!-- sequence-steps:end -->

#### 5.2.2 Xét bài viết bị AI gắn cờ (`POST /api/v1/mod/reports/{caseId}/flag-review`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant PM as PostModerationService
    participant PR as PostRepository
    participant P as Post
    participant UQ as UserQueryService
    participant AS as AccountService
    participant AU as AuditService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}
    C->>C: kiểm @Valid ReviewFlagRequest (khi decision=HIDE thì reason bắt buộc)
    C->>W: reviewFlag(actor, caseId, decision, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, POST, now)
    Note over CS: Khóa ReportCase, kiểm BR-M08-46, OPEN, giữ hợp lệ 30 phút và touchHold(now)
    CS-->>W: HeldCaseContext(caseId, postId, authorId)
    W->>PM: loadAndValidateFlaggedPost(postId)
    PM->>PR: findByIdForUpdate(postId)
    PR-->>PM: Optional<Post>
    break Bài không còn ở trạng thái modState == FLAGGED
        PM-->>W: ném BusinessException(CONFLICT)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler trả 409 CONFLICT
        W-->>HTTP: 409 CONFLICT ProblemDetail
    end
    alt decision == KEEP (Giữ bài, gỡ cờ AI)
        PM->>P: clearFlag()
        Note over PM,P: Đặt modState=NORMAL, không trừ điểm (BR-M08-30)
        W->>AU: ghi audit gỡ cờ (Admin dùng both, Mod dùng moderation)
        W->>W: commit giao dịch
        W-->>C: FlagReviewResponse(caseId, postId, KEEP, NORMAL, 0, false)
    else decision == HIDE (Xác nhận vi phạm, ẩn bài)
        PM->>P: hide()
        Note over PM,P: Đặt modState=HIDDEN, tính deductedPoints = upvoteCount*2 nếu chưa trừ
        opt deductedPoints > 0
            W->>AS: addPoints(authorId, -deductedPoints)
        end
        W->>UQ: getRestriction(authorId)
        UQ-->>W: UserRestrictionView(warningLevel)
        opt warningLevel == HEAVY
            W->>CS: markBanRequest(caseId)
            Note over W,CS: Đánh dấu report_cases.is_ban_request=true (đồng bộ SC-M08-006)
        end
        W->>AU: ghi audit HIDE_CONTENT (Admin dùng both, Mod dùng moderation)
        W->>W: commit giao dịch
        W-->>C: FlagReviewResponse(caseId, postId, HIDE, HIDDEN, deductedPoints, isBanRequest)
    end
    C-->>HTTP: 200 OK FlagReviewResponse
```

![Biểu đồ tuần tự phía server — xét bài viết bị AI gắn cờ](diagrams/m08-post-be-flag-review-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `kiểm @Valid ReviewFlagRequest (khi decision=HIDE thì reason bắt buộc)`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `reviewFlag(actor, caseId, decision, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, POST, now)`
6. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `HeldCaseContext(caseId, postId, authorId)`
   - Ngữ cảnh: `Khóa ReportCase, kiểm BR-M08-46, OPEN, giữ hợp lệ 30 phút và touchHold(now)`
7. `ModerationWorkflowServiceImpl` → `PostModerationService` — `loadAndValidateFlaggedPost(postId)`
8. `PostModerationService` → `PostRepository` — `findByIdForUpdate(postId)`
9. `PostRepository` → `PostModerationService` — `Optional<Post>`
10. `PostModerationService` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT)` · Nhánh `Bài không còn ở trạng thái modState == FLAGGED`
11. `ModerationWorkflowServiceImpl` → `Client` — `409 CONFLICT ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả 409 CONFLICT`
12. `PostModerationService` → `Post` — `clearFlag()` · Nhánh `decision == KEEP (Giữ bài, gỡ cờ AI)`
13. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi audit gỡ cờ (Admin dùng both, Mod dùng moderation)`
   - Ngữ cảnh: `Đặt modState=NORMAL, không trừ điểm (BR-M08-30)`
14. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `FlagReviewResponse(caseId, postId, KEEP, NORMAL, 0, false)`
16. `PostModerationService` → `Post` — `hide()` · Nhánh `decision == HIDE (Xác nhận vi phạm, ẩn bài)`
17. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `decision == HIDE (Xác nhận vi phạm, ẩn bài)` → `deductedPoints > 0`
   - Ngữ cảnh: `Đặt modState=HIDDEN, tính deductedPoints = upvoteCount*2 nếu chưa trừ`
18. `ModerationWorkflowServiceImpl` → `UserQueryService` — `getRestriction(authorId)` · Nhánh `decision == HIDE (Xác nhận vi phạm, ẩn bài)`
19. `UserQueryService` → `ModerationWorkflowServiceImpl` — `UserRestrictionView(warningLevel)`
20. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `markBanRequest(caseId)` · Nhánh `decision == HIDE (Xác nhận vi phạm, ẩn bài)` → `warningLevel == HEAVY`
   - Ngữ cảnh: `Đánh dấu report_cases.is_ban_request=true (đồng bộ SC-M08-006)`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi audit HIDE_CONTENT (Admin dùng both, Mod dùng moderation)` · Nhánh `decision == HIDE (Xác nhận vi phạm, ẩn bài)`
22. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `FlagReviewResponse(caseId, postId, HIDE, HIDDEN, deductedPoints, isBanRequest)`
24. `ModerationWorkflowController` → `Client` — `200 OK FlagReviewResponse`

<!-- sequence-steps:end -->

---

## 6. Ma trận kiểm chứng kịch bản và trường hợp mức triển khai

### 6.1 Ma trận kiểm chứng kịch bản `SC-M08`

| Kịch bản / Nhánh | Nội dung kiểm chứng | Lớp / Cơ chế đáp ứng | Kết quả mong đợi |
|---|---|---|---|
| `SC-M08-002` (`M1–M4`, `E1–E10`) | Xem hàng chờ lọc Bài viết, mở chi tiết (kể cả bài xóa/ẩn danh), chỉ đọc khi người khác giữ, ẩn vụ tự thân/Mod khác | `ReportQueueServiceImpl`, `CaseAccessGuard`, `PostQueryService.getForModeration`, `ModReportCasePage` | Đúng thứ tự ưu tiên; người khác giữ không cập nhật `lastHolderActionAt`; vụ tự thân/Mod trả `404`. |
| `SC-M08-003` (`M1–M2`, `E1–E9`) | Nhận xử lý vụ Bài viết và từ chối khi người khác giữ / vụ đã đóng | `ReportQueueServiceImpl.claim`, SQL cập nhật nguyên tử | `200` khi khả dụng (không ghi `ModerationLog`); `409 CASE_HELD_BY_OTHER` / `CASE_ALREADY_CONCLUDED`. |
| `SC-M08-004` (`M4–M6`, `E6`, `E13`, `E16`) | Ẩn bài trong vụ, bài đã ẩn trước đó, vụ kết hợp nhiều biện pháp rồi kết luận | `ModerationWorkflowServiceImpl.hideContent`, `Post.hide()`, `concludeCase` | Ẩn bài commit độc lập (`-2 điểm/upvote`), bài đã ẩn → `409 CONFLICT`, kết luận đóng vụ và gửi thông báo. |
| `SC-M08-005` (`M1–M2`, `E1–E3`, `E7–E15`) | Kết luận vụ Bài viết `ACTION_TAKEN` hoặc `DISMISSED` | `ModerationWorkflowServiceImpl.concludeCase`, `NotificationService` | `ACTION_TAKEN` gửi `POST_HIDDEN` kèm `appealLink` cho tác giả; `REPORT_RESULT` chung cho người báo cáo. |
| `SC-M08-006` (`M1–M2`, `E1`, `E6–E10`) | Xét bài AI gắn cờ `FLAGGED`: Giữ bài (`NORMAL`, không trừ điểm) hoặc Ẩn bài (`HIDDEN`, trừ điểm) | `ModerationWorkflowServiceImpl.reviewFlag`, `PostModerationService` | Gỡ cờ về `NORMAL` không mất điểm; ẩn bài chuyển `HIDDEN`, trừ `2` điểm/upvote; bài không còn `FLAGGED` → `409 CONFLICT`. |
| `SC-M08-007` (`M1–M2`, `E2–E8`) | Ẩn bài trực tiếp trong vụ, bài đã trừ điểm trước đó (không trừ lần 2), mất quyền giữ 30 phút, Admin ghi cả 2 log | `Post.pointsDeducted`, `CaseAccessGuard`, `AuditService.both` | Không trừ điểm 2 lần; tự nhả sau 30 phút → `409 CASE_NOT_HELD`; Admin ghi cả `ModerationLog` và `AdminLog`. |

### 6.2 Các trường hợp mức triển khai (`IMP-xx`)

| Mã | Tình huống kỹ thuật | Cơ chế xử lý | Trạng thái DB & UI |
|---|---|---|---|
| `IMP-POST-01` | Access token hết hạn 1 giờ đúng lúc bấm `Ẩn bài` | `RequestGateFilter` trả `401 TOKEN_EXPIRED`; `apiFetch` gọi `refreshOnce()` rồi tự gửi lại `POST /content-hide`. | Nếu refresh thành công → thực thi bình thường; nếu phiên đã thu hồi → mở lại đăng nhập, giữ nháp lý do. |
| `IMP-POST-02` | Mod đang giữ vụ bị Admin giáng xuống `USER` trước khi bấm `Ẩn bài` | `AccountGate` đọc vai trò trực tiếp từ DB (`ARCH-001` §5.3) → `403 FORBIDDEN`. | Không sửa `Post`/`ReportCase`; FE gọi refresh phiên và chuyển hướng khỏi trang kiểm duyệt. |
| `IMP-POST-03` | Hệ thống bật chế độ bảo trì (`MAINTENANCE`) | `RequestGateFilter` chặn Mod (`503 MAINTENANCE`), vẫn cho Admin đi qua. | FE Mod chuyển `SCR-SHARED-03`; Admin tiếp tục xử lý bình thường. |
| `IMP-POST-04` | Bài viết có `upvoteCount = 0` hoặc đã bị ẩn và trừ điểm trước đó (`pointsDeducted = true`) | `Post.hide()` trả `deductedPoints = 0`, bỏ qua lệnh `AccountService.addPoints`. | Không phát sinh `UPDATE users` thừa, không trừ trùng điểm. |
| `IMP-POST-05` | Hai yêu cầu mutation cùng tác động lên cùng `caseId` hoặc `postId` | Khóa bi quan `PESSIMISTIC_WRITE` theo thứ tự cố định `ReportCase` → `Post` (tránh deadlock). | Yêu cầu thứ hai chờ khóa rồi gặp `Post.modState == HIDDEN` → rollback, `409 CONFLICT`. |
| `IMP-POST-06` | Mất kết nối mạng sau khi server đã commit `hideContent` | Server đã commit `Post.modState = HIDDEN` và audit; client nhận lỗi mạng. | FE hiển thị thông báo lỗi kết nối và nút tải lại vụ (không khẳng định thao tác bị hủy); khi tải lại thấy `Đã áp dụng: Ẩn bài`. |
