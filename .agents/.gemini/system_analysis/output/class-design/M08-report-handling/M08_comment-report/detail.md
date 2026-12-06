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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang hàng chờ hoặc lọc vụ Bình luận:** Mod hoặc Admin truy cập `/mod/reports` (`SCR-M08-02`) hoặc đổi bộ lọc `Đối tượng = Bình luận`, `Nguồn` (`Người dùng` / `AI gắn cờ`) hay chuyển trang để tìm vụ cần xử lý.
2. **Đọc tham số lọc từ URL:** `ModReportsPage` đọc `targetType`, `source` và `page` từ query params nhằm bảo toàn ngữ cảnh lọc khi quay lại từ chi tiết vụ.
3. **Gọi API tải danh sách vụ mở:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter)` để nạp các vụ `OPEN` xếp ưu tiên giảm dần.
4. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ tham số truy vấn xuống `SharedApi.apiFetch`.
5. **Gửi request HTTP sang máy chủ:** `SharedApi.apiFetch` gắn `Authorization` token hiện hành và gửi `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20` tới `Server`.
6. **Nhánh `401 TOKEN_EXPIRED` — access token hết hạn:** Khi access token hết hạn 1 giờ, `Server` trả `401 problem+json` kèm mã `TOKEN_EXPIRED`.
7. **Tự động làm mới phiên một lần:** `SharedApi.apiFetch` gọi `AuthStore.refreshOnce()` để đổi cặp token mới bằng cookie refresh token.
8. **Nhận xác nhận có access token mới:** `AuthStore` lưu access token mới và trả `true` về cho `SharedApi.apiFetch`.
9. **Gửi lại yêu cầu đọc hàng chờ:** `SharedApi.apiFetch` tự động phát lại `GET /api/v1/mod/reports` với token mới.
10. **Nhánh `200 OK` — nhận trang dữ liệu hàng chờ:** `Server` trả `PagedResult<CaseRowView>` gồm danh sách vụ mở, nhãn `Yêu cầu ban`, ưu tiên và trạng thái giữ vụ.
11. **Giải mã dữ liệu phân trang:** `SharedApi.apiFetch` parse JSON thành đối tượng trang chuẩn hóa trả về `AdministrationApi`.
12. **Trả danh sách vụ cho màn hình:** `AdministrationApi` chuyển `CaseRowView[]` và `totalItems` về `ModReportsPage`.
13. **Hiển thị bảng hàng chờ hoặc trạng thái rỗng:** `ModReportsPage` hiển thị `DataTable` danh sách vụ hoặc `EmptyState` nếu rỗng.
14. **Nhánh lỗi `403 FORBIDDEN` hoặc `503 MAINTENANCE`:** Khi bị thu hồi quyền kiểm duyệt hoặc hệ thống bảo trì (chặn Mod), `Server` trả `problem+json`.
15. **Xử lý lỗi quyền hoặc bảo trì trên giao diện:** `SharedApi.apiFetch` ném `ApiError(code)` hoặc gọi `emitGlobal` để chuyển sang `ErrorState` hoặc `AppGate MaintenancePage`.
16. **Chọn vụ Bình luận cần điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ.
17. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` gọi `navigate('/mod/reports/81')` mở `ModReportCasePage` (`SCR-M08-03`).
18. **Gọi API đọc chi tiết vụ Bình luận:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để nạp nội dung bình luận, ngữ cảnh bài viết cha, danh sách báo cáo và chỉ số tập trung 90 ngày.
19. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` chuyển đường dẫn `/mod/reports/81` xuống `SharedApi.apiFetch`.
20. **Gửi request đọc chi tiết vụ tới máy chủ:** `SharedApi.apiFetch` gửi `GET /api/v1/mod/reports/81` tới `Server`.
21. **Nhánh `200 OK` — nhận `CaseDetailView`:** `Server` trả `200 OK` chứa nội dung bình luận (kể cả trạng thái `AI đã ẩn chờ xét` hoặc bản lưu đã xóa), lịch sử và `holdState`.
22. **Giải mã chi tiết vụ:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
23. **Đưa dữ liệu chi tiết về trang điều tra:** `AdministrationApi` trả `CaseDetailView` cho `ModReportCasePage`.
24. **Render thanh trạng thái giữ vụ (`CaseHoldBar`):** `ModReportCasePage` truyền `holdState` và `holderName` cho `CaseHoldBar` (`HELD_BY_OTHER` chỉ đọc và ẩn `CaseActionPanel`, `RESOLVED` hiển thị khối kết luận đã lưu).
25. **Nhánh `holdState = UNHELD` — bấm Nhận xử lý:** Khi vụ chưa có người giữ hợp lệ, Mod/Admin bấm nút **Nhận xử lý** trên `CaseHoldBar`.
26. **Chuyển sự kiện nhận xử lý về trang cha:** `CaseHoldBar` gọi `onClaim()` báo cho `ModReportCasePage`.
27. **Khóa nút trong lúc gửi:** `ModReportCasePage` gọi `setClaimBusy(true)` tránh gửi lặp.
28. **Gọi hàm nghiệp vụ nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)`.
29. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)`.
30. **Gửi request nhận vụ lên máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/81/claim` tới `Server`.
31. **Nhánh thành công `200 OK`:** `Server` gán quyền giữ vụ nguyên tử (không ghi `ModerationLog`) và trả `ClaimResponse`.
32. **Giải mã `ClaimResponse`:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
33. **Trả kết quả nhận vụ về trang:** `AdministrationApi` chuyển `ClaimResponse` về `ModReportCasePage`.
34. **Mở khóa khung biện pháp cho bình luận:** `ModReportCasePage` gọi `clearReleasedNotice()`, `invalidateCaseQueries(81)` (mở `Ẩn bình luận` hoặc `Khôi phục` / `Giữ ẩn` AI) và `showToast(success)`.
35. **Nhánh tranh chấp `409` khi nhận vụ:** Nếu người khác vừa nhận vụ (`CASE_HELD_BY_OTHER`) hoặc vụ đã kết luận (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
36. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` cho `AdministrationApi`.
37. **Truyền lỗi `409` về trang chi tiết:** `AdministrationApi` ném `ApiError(code)` lên `ModReportCasePage`.
38. **Đồng bộ lại trạng thái thực tế của vụ:** `ModReportCasePage` gọi `invalidateCaseQueries(81)` và hiện `Toast` cảnh báo.
39. **Giải phóng trạng thái bận:** `ModReportCasePage` luôn chạy `finally setClaimBusy(false)`.
40. **Nhánh `404 NOT_FOUND` khi mở chi tiết:** Nếu vụ không tồn tại hoặc là vụ tự thân / vụ về bình luận của Mod khác (`BR-M08-46`), `Server` trả `404 problem+json`.
41. **Hiển thị trang không tìm thấy:** `SharedApi.apiFetch` ném `ApiError(NOT_FOUND)` về `ModReportCasePage` để render `ErrorState` (`SCR-SHARED-04 not-found`).

<!-- sequence-steps:authored:end -->

![Biểu đồ tuần tự phía client — mở hộp thoại biện pháp và kết luận vụ](../M08_common/diagrams/m08-common-fe-measure-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn biện pháp xử lý bình luận hoặc kết luận vụ:** Khi đang giữ vụ, Mod/Admin bấm `Ẩn bình luận`, `Khôi phục bình luận` / `Giữ ẩn (xác nhận vi phạm)`, chế tài tác giả/người báo cáo hoặc nút **Kết luận** trên `CaseActionPanel`.
2. **Gửi mã lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onCommand(kind, preset)` truyền thao tác và giá trị chọn sẵn cho `ModReportCasePage`.
3. **Lưu ngữ cảnh hộp thoại:** `ModReportCasePage` gọi `setDialogState(kind, preset)` để chuẩn bị mở hộp thoại xác nhận.
4. **Mở hộp thoại `CaseDecisionDialog` (`SCR-M08-04`):** `ModReportCasePage` render `CaseDecisionDialog` với `open = true`, `kind` và `preset`.
5. **Nhập lý do và xác nhận:** Mod/Admin chọn hình thức/đối tượng (nếu có), nhập lý do và bấm xác nhận.
6. **Kiểm tra dữ liệu tại client:** `CaseDecisionDialog` chạy `validateInput(kind, selectedOption, reason.trim)` kiểm tra các trường bắt buộc.
7. **Nhánh thiếu dữ liệu bắt buộc:** Nếu lý do rỗng hoặc thiếu lựa chọn, `CaseDecisionDialog` gọi `setFieldError("Vui lòng nhập lý do")`, giữ nguyên hộp thoại và chặn gửi HTTP.
8. **Nhánh hợp lệ — gửi payload về trang cha:** `CaseDecisionDialog` gọi `onSubmit(input)` đưa dữ liệu hợp lệ cho `ModReportCasePage`.
9. **Khóa thao tác trong lúc gửi:** `ModReportCasePage` đặt `setIsMutating(true)` và `setCommandError(null)`.
10. **Gọi hàm API tương ứng:** `ModReportCasePage` gọi `AdministrationApi` (`hideContent`, `reviewFlagged`, `warnInCase`, `banInCase` hoặc `concludeCase`).
11. **Đóng gói yêu cầu `POST`:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)`.
12. **Gửi lệnh sang máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/{caseId}/{command}` tới `Server`.
13. **Nhánh thành công `200 OK` hoặc `201 Created`:** Máy chủ commit độc lập biện pháp (hoặc kết luận vụ) và trả `MeasureResponse` / `CaseConcludedResponse`.
14. **Giải mã kết quả phản hồi:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
15. **Trả kết quả về trang chi tiết:** `AdministrationApi` chuyển `result` cho `ModReportCasePage`.
16. **Đóng hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
17. **Làm mới dữ liệu vụ và báo thành công:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(success)` (biện pháp xong vụ vẫn `OPEN`, nếu `isBanRequest = true` sẽ hiện banner `Vụ có yêu cầu ban`; kết luận xong chuyển `concluded`).
18. **Nhánh `409 BAN_REQUIRED` (committed non-2xx):** Khi cảnh cáo tác giả đang `HEAVY`, máy chủ đã commit `is_ban_request = true` rồi trả `409 problem+json (BAN_REQUIRED)`.
19. **Đóng gói `ApiError(BAN_REQUIRED)`:** `SharedApi.apiFetch` trả lỗi cho `AdministrationApi`.
20. **Chuyển lỗi lên trang chi tiết:** `AdministrationApi` đưa `ApiError(BAN_REQUIRED)` về `ModReportCasePage`.
21. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
22. **Tải lại vụ bật banner `Yêu cầu ban`:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(warning)`, gợi ý mở hộp Ban.
23. **Nhánh `409` mất quyền giữ hoặc vụ đã đóng:** Khi vụ tự nhả sau 30 phút (`CASE_NOT_HELD`), người khác đã nhận (`CASE_HELD_BY_OTHER`), hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
24. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
25. **Truyền lỗi lên trang:** `AdministrationApi` báo `ApiError(code)` lên `ModReportCasePage`.
26. **Đóng hộp thoại hiện tại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
27. **Chuyển giao diện về đúng trạng thái vụ:** `ModReportCasePage` đặt `setWasReleasedNotice(code == CASE_NOT_HELD)` và gọi `invalidateCaseQueries(caseId)` để hiện `released`, `held-by-other` hoặc `concluded`.
28. **Nhánh lỗi kiểm tra hoặc xung đột nghiệp vụ (`400`/`403`/`409 CONFLICT`):** Khi thiếu lý do, sai quyền hoặc bình luận đã ẩn / đã xét trước đó, `Server` trả `problem+json`.
29. **Giải mã mã lỗi và danh sách lỗi trường:** `SharedApi.apiFetch` trả `ApiError(code, errors)` cho `AdministrationApi`.
30. **Chuyển lỗi về trang chi tiết:** `AdministrationApi` đưa `ApiError(code, errors)` về `ModReportCasePage`.
31. **Hiển thị lỗi ngay trên hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.showFieldOrServerError(code, errors)` giữ nguyên hộp thoại và lý do đã nhập để chỉnh sửa.
32. **Giải phóng trạng thái đang gửi:** `ModReportCasePage` chạy `finally setIsMutating(false)` ở mọi nhánh.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ẩn bình luận:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/content-hide` kèm `{ reason }` tới `ModerationWorkflowController` (sau khi đã qua `RequestGateFilter` xác thực phiên và vai trò DB).
2. **Đọc người thao tác và kiểm hợp lệ đầu vào:** `ModerationWorkflowController` lấy `CurrentUser` và xác thực `@Valid HideContentRequest` (`reason` bắt buộc không rỗng).
3. **Chuyển yêu cầu vào tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.hideContent(actor, caseId, reason)`.
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` thực thi `tx.execute(...)` để gói toàn bộ khóa bản ghi, ẩn bình luận, trừ điểm và ghi nhật ký vào một giao dịch PostgreSQL.
5. **Khóa và xác minh quyền giữ vụ Bình luận:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, COMMENT, now)`.
6. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)` theo thứ tự khóa cố định `ReportCase` → `Comment` để tránh deadlock.
7. **Nhận thực thể `ReportCase` đã khóa:** `ReportCaseRepository` trả `Optional<ReportCase>` managed dưới khóa `PESSIMISTIC_WRITE`.
8. **Kiểm tra phạm vi và hạn giữ 30 phút:** `CaseResolutionServiceImpl` gọi `CaseAccessGuard.requireHeldByActor(actor, reportCase, authorSummary, now)` kiểm tra tồn tại, `BR-M08-46`, trạng thái `OPEN`, đúng người giữ và chưa quá 30 phút.
9. **Nhánh không hợp lệ về vụ hoặc quyền giữ:** Nếu vụ không thấy, bị ẩn theo `BR-M08-46`, đã đóng, tự nhả sau 30 phút hoặc do người khác giữ, `CaseAccessGuard` ném `BusinessException(404/409)`.
10. **Rollback và trả `404` / `409 ProblemDetail`:** Giao dịch rollback toàn bộ và `ApiExceptionHandler` trả `ProblemDetail` về `Client`.
11. **Gia hạn mốc giữ vụ:** Khi hợp lệ, `CaseResolutionServiceImpl` gọi `reportCase.touchHold(now)` làm mới `lastHolderActionAt`.
12. **Trả ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, commentId, authorId)` cho `ModerationWorkflowServiceImpl`.
13. **Ủy thác ẩn bình luận sang module `post`:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.hideComment(commentId, actor.id)` tuân thủ ranh giới tầng `ARCH-001` §5.2.
14. **Khóa bi quan bản ghi `Comment`:** `PostModerationService` gọi `CommentRepository.findByIdForUpdate(commentId)` nhằm tuần tự hóa thao tác trên cùng bình luận.
15. **Nhận thực thể `Comment` đã khóa:** `CommentRepository` trả `Optional<Comment>` managed dưới khóa `PESSIMISTIC_WRITE`.
16. **Nhánh bình luận đã ẩn hoặc đã xóa hẳn:** Nếu `comment.modState == HIDDEN` hoặc `comment.status == PURGED`, `PostModerationService` ném `BusinessException(CONFLICT)`.
17. **Rollback toàn bộ kể cả `touchHold`:** Giao dịch rollback sạch (không giữ `touchHold`, không trừ điểm, không ghi nhật ký) và trả `409 CONFLICT ProblemDetail` về `Client`.
18. **Thực thi hàm miền ẩn bình luận trên `Comment`:** `PostModerationService` gọi `Comment.hide()` đặt `modState = HIDDEN`; nếu `!pointsDeducted` thì tính `deductedPoints = upvoteCount * 1` (`PointRules.COMMENT_UPVOTE`) và bật `pointsDeducted = true`.
19. **Trả kết quả ẩn bình luận về workflow:** `PostModerationService` trả `CommentHideOutcome(commentId, authorId, deductedPoints)` cho `ModerationWorkflowServiceImpl`.
20. **Trừ điểm tác giả khi có điểm khấu trừ:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` cập nhật `users.total_points` trong cùng giao dịch.
21. **Ghi nhật ký khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason), AdminEntry(HIDE_CONTENT))` lưu đồng thời `ModerationLog` và `AdminLog`.
22. **Ghi nhật ký khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(HIDE_CONTENT, COMMENT, commentId, caseId, reason))` lưu `ModerationLog`.
23. **Commit giao dịch nguyên tử:** `TransactionTemplate` commit; Hibernate dirty-checking flush `Comment`, `ReportCase.lastHolderActionAt`, `User` và các bản ghi nhật ký xuống DB (vụ vẫn `OPEN`).
24. **Trả DTO kết quả ẩn bình luận về controller:** `ModerationWorkflowServiceImpl` trả `ContentHideResponse(caseId, COMMENT, commentId, HIDDEN, deductedPoints, now)` về `ModerationWorkflowController`.
25. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK ContentHideResponse` cho `Client` (lưu ý khi kết luận vụ sau đó, thông báo `COMMENT_HIDDEN` không có `appealLink`).

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh xét bình luận AI ẩn tạm:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/flag-review` kèm `{ decision, reason }` (`RESTORE` hoặc `CONFIRM_VIOLATION`) tới `ModerationWorkflowController`.
2. **Kiểm tra hợp lệ đầu vào:** `ModerationWorkflowController` xác thực `@Valid ReviewFlagRequest` bảo đảm giá trị `decision` hợp lệ và có lý do khi bắt buộc.
3. **Chuyển yêu cầu sang tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.reviewFlag(actor, caseId, decision, reason)`.
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` mở giao dịch DB bằng `tx.execute(...)`.
5. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, COMMENT, now)` để khóa `ReportCase`, kiểm `BR-M08-46`, trạng thái `OPEN` và hạn giữ 30 phút.
6. **Xác nhận vụ có báo cáo AI vùng 0,5–<0,9 chờ xét và gia hạn mốc giữ:** `CaseResolutionServiceImpl` gọi `requirePendingAiReview(caseId)` (kiểm tồn tại báo cáo AI trung bình trong vụ) và `touchHold(now)`.
7. **Trả ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, commentId, authorId)` cho `ModerationWorkflowServiceImpl`.
8. **Tải bình luận bị AI ẩn tạm để khóa:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.loadAiHiddenCommentForUpdate(commentId)`.
9. **Khóa bi quan bản ghi `Comment`:** `PostModerationService` gọi `CommentRepository.findByIdForUpdate(commentId)` để chống xét trùng đồng thời.
10. **Nhận thực thể `Comment` managed:** `CommentRepository` trả `Optional<Comment>` chịu khóa `PESSIMISTIC_WRITE`.
11. **Nhánh bình luận không còn ở trạng thái chờ xét hoặc đã xóa hẳn:** Nếu bình luận không ở `modState == HIDDEN`, đã bị `pointsDeducted = true` (đã xét trước đó) hoặc `status == PURGED`, `PostModerationService` ném `BusinessException(CONFLICT)`.
12. **Rollback và trả `409 CONFLICT`:** Giao dịch rollback toàn bộ (kể cả `touchHold`) và `ApiExceptionHandler` trả `409 CONFLICT ProblemDetail` về `Client`.
13. **Nhánh `decision == RESTORE` — khôi phục hiển thị bình luận:** `PostModerationService` gọi `Comment.restoreFromAiHide()` chuyển `modState` từ `HIDDEN` về `NORMAL` và không trừ điểm tác giả (`BR-M08-30`).
14. **Ghi nhật ký khôi phục bình luận:** `ModerationWorkflowServiceImpl` gọi `AuditService` (`both` cho Admin, `moderation` cho Mod) ghi lại thao tác khôi phục trong cùng giao dịch.
15. **Commit giao dịch khôi phục:** `TransactionTemplate` commit thay đổi `Comment.modState = NORMAL`, `ReportCase.lastHolderActionAt` và bản ghi log.
16. **Trả kết quả khôi phục về controller:** `ModerationWorkflowServiceImpl` trả `FlagReviewResponse(caseId, commentId, RESTORE, NORMAL, 0, false)` về `ModerationWorkflowController`.
17. **Nhánh `decision == CONFIRM_VIOLATION` — xác nhận vi phạm và giữ ẩn:** `PostModerationService` gọi `Comment.confirmViolationDeductPoints()` giữ `modState = HIDDEN`, bật `pointsDeducted = true` và tính `deductedPoints = upvoteCount * 1`.
18. **Trừ điểm tác giả nếu có:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` cập nhật `users.total_points`.
19. **Kiểm tra mức cảnh cáo hiện hành của tác giả:** `ModerationWorkflowServiceImpl` gọi `UserQueryService.getRestriction(authorId)` để kiểm tra tác giả có đang ở mức `HEAVY` hay không.
20. **Nhận mức cảnh cáo hiện hành:** `UserQueryService` trả `UserRestrictionView(warningLevel)`.
21. **Đánh dấu yêu cầu ban khi tác giả đang `HEAVY`:** Nếu `warningLevel == HEAVY`, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.markBanRequest(caseId)` đặt `report_cases.is_ban_request = true` và tuyệt đối không tạo cảnh cáo thứ 7 (`SC-M08-006 E5.4`).
22. **Ghi nhật ký xác nhận vi phạm:** `ModerationWorkflowServiceImpl` gọi `AuditService` (`both` cho Admin, `moderation` cho Mod) ghi mã `HIDE_CONTENT` trong cùng giao dịch.
23. **Commit giao dịch xác nhận vi phạm:** `TransactionTemplate` commit đồng thời `Comment`, `User.totalPoints`, `ReportCase` (`lastHolderActionAt`, `isBanRequest`) và log.
24. **Trả kết quả xác nhận vi phạm về controller:** `ModerationWorkflowServiceImpl` trả `FlagReviewResponse(caseId, commentId, CONFIRM_VIOLATION, HIDDEN, deductedPoints, isBanRequest)` về `ModerationWorkflowController`.
25. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK FlagReviewResponse` cho `Client` để cập nhật trạng thái bình luận và bật banner `Vụ có yêu cầu ban` nếu `isBanRequest == true`.

<!-- sequence-steps:authored:end -->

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
