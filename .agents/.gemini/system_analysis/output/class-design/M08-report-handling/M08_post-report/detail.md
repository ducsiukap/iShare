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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang hàng chờ hoặc lọc vụ Bài viết:** Mod hoặc Admin truy cập `/mod/reports` (`SCR-M08-02`) hoặc đổi bộ lọc `Đối tượng = Bài viết`, `Nguồn` (`Người dùng` / `AI gắn cờ`) hay chuyển trang để tìm vụ cần xử lý.
2. **Đọc tham số lọc từ URL:** `ModReportsPage` đọc `targetType`, `source` và `page` từ query params nhằm bảo toàn bộ lọc khi tải lại trang hoặc quay về từ chi tiết vụ.
3. **Gọi API tải danh sách vụ mở:** `ModReportsPage` truyền bộ lọc `filter` vào `AdministrationApi.getReportCases(filter)` (qua React Query) để lấy các vụ `OPEN` xếp ưu tiên giảm dần.
4. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ tham số truy vấn xuống `SharedApi.apiFetch`.
5. **Gửi request HTTP sang máy chủ:** `SharedApi.apiFetch` gắn `Authorization` token hiện hành và gửi `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20` tới `Server`.
6. **Nhánh `401 TOKEN_EXPIRED` — access token hết hạn:** Khi access token hết hạn 1 giờ, `Server` trả `401 problem+json` với mã lỗi `TOKEN_EXPIRED`.
7. **Tự động làm mới phiên một lần:** `SharedApi.apiFetch` gọi `AuthStore.refreshOnce()` để dùng cookie refresh token đổi cặp token mới.
8. **Nhận xác nhận có access token mới:** `AuthStore` cập nhật access token mới vào phiên và trả `true` về cho `SharedApi.apiFetch`.
9. **Gửi lại yêu cầu đọc hàng chờ:** `SharedApi.apiFetch` tự động phát lại `GET /api/v1/mod/reports` với token vừa làm mới.
10. **Nhánh `200 OK` — nhận trang dữ liệu hàng chờ:** `Server` trả `PagedResult<CaseRowView>` gồm các dòng vụ đang mở, nhãn `Yêu cầu ban` (nếu có), điểm ưu tiên và trạng thái giữ vụ.
11. **Giải mã dữ liệu phân trang:** `SharedApi.apiFetch` parse JSON thành đối tượng trang chuẩn hóa trả về `AdministrationApi`.
12. **Trả danh sách vụ cho màn hình:** `AdministrationApi` trả `CaseRowView[]` kèm `totalItems` cho `ModReportsPage`.
13. **Hiển thị bảng hàng chờ hoặc trạng thái rỗng:** `ModReportsPage` hiển thị `DataTable` danh sách vụ; nếu không có vụ khớp bộ lọc thì hiển thị `EmptyState`.
14. **Nhánh lỗi `403 FORBIDDEN` hoặc `503 MAINTENANCE`:** Khi tài khoản bị thu hồi quyền kiểm duyệt hoặc hệ thống đang bảo trì (chặn Mod), `Server` trả `problem+json`.
15. **Xử lý lỗi quyền hoặc bảo trì trên giao diện:** `SharedApi.apiFetch` ném `ApiError(code)` hoặc phát `emitGlobal` để `ModReportsPage` chuyển sang `ErrorState` hoặc `AppGate` mở `MaintenancePage`.
16. **Chọn vụ Bài viết cần điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ.
17. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` gọi `navigate('/mod/reports/81')` mở `ModReportCasePage` (`SCR-M08-03`).
18. **Gọi API đọc chi tiết vụ Bài viết:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để nạp nội dung bài viết (kể cả bản lưu đã xóa hoặc tác giả ẩn danh), danh sách báo cáo và chỉ số tập trung 90 ngày.
19. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81', GET)`.
20. **Gửi request đọc chi tiết vụ tới máy chủ:** `SharedApi.apiFetch` phát `GET /api/v1/mod/reports/81` tới `Server`.
21. **Nhánh `200 OK` — nhận `CaseDetailView`:** `Server` trả `200 OK` kèm đầy đủ ngữ cảnh bài viết, chứng cứ, lịch sử và trạng thái giữ vụ `holdState`.
22. **Giải mã chi tiết vụ:** `SharedApi.apiFetch` giải mã JSON trả về `AdministrationApi`.
23. **Đưa dữ liệu chi tiết về trang điều tra:** `AdministrationApi` trả `CaseDetailView` cho `ModReportCasePage` hiển thị `CaseTargetView`, bảng báo cáo và cột phụ.
24. **Render thanh trạng thái giữ vụ (`CaseHoldBar`):** `ModReportCasePage` truyền `holdState` và `holderName` cho `CaseHoldBar` (`HELD_BY_OTHER` chỉ đọc và ẩn `CaseActionPanel`, `RESOLVED` hiển thị khối kết luận đã lưu).
25. **Nhánh `holdState = UNHELD` — bấm Nhận xử lý:** Khi vụ đang mở và chưa có người giữ hợp lệ, Mod/Admin bấm nút **Nhận xử lý** trên `CaseHoldBar`.
26. **Chuyển sự kiện nhận xử lý về trang cha:** `CaseHoldBar` gọi `onClaim()` thông báo cho `ModReportCasePage`.
27. **Khóa nút trong lúc gửi lệnh:** `ModReportCasePage` gọi `setClaimBusy(true)` để chống bấm lặp.
28. **Gọi hàm nghiệp vụ nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)`.
29. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)`.
30. **Gửi request nhận vụ lên máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/81/claim` tới `Server`.
31. **Nhánh thành công `200 OK`:** `Server` gán quyền giữ vụ nguyên tử (không ghi `ModerationLog`) và trả `ClaimResponse`.
32. **Giải mã `ClaimResponse`:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
33. **Trả kết quả nhận vụ về trang:** `AdministrationApi` trả `ClaimResponse` cho `ModReportCasePage`.
34. **Mở khóa khung biện pháp cho bài viết:** `ModReportCasePage` gọi `clearReleasedNotice()`, `invalidateCaseQueries(81)` (chuyển sang `HELD_BY_ME` hiện nút `Ẩn bài` / `Xét cờ AI`) và `showToast(success)`.
35. **Nhánh tranh chấp `409` khi nhận vụ:** Nếu người khác vừa nhận vụ (`CASE_HELD_BY_OTHER`) hoặc vụ vừa đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
36. **Chuyển lỗi `409` sang `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
37. **Truyền lỗi `409` về trang chi tiết:** `AdministrationApi` ném `ApiError(code)` lên `ModReportCasePage`.
38. **Đồng bộ lại trạng thái thực tế của vụ:** `ModReportCasePage` gọi `invalidateCaseQueries(81)` và hiện `Toast` cảnh báo.
39. **Giải phóng trạng thái bận:** `ModReportCasePage` luôn chạy `finally setClaimBusy(false)` sau khi hoàn tất nhánh nhận vụ.
40. **Nhánh `404 NOT_FOUND` khi mở chi tiết:** Nếu vụ không tồn tại hoặc là vụ tự thân / vụ về bài viết của Mod khác (`BR-M08-46`), `Server` trả `404 problem+json`.
41. **Hiển thị trang không tìm thấy:** `SharedApi.apiFetch` chuyển `ApiError(NOT_FOUND)` về `ModReportCasePage` để hiển thị `ErrorState` (`SCR-SHARED-04 not-found`).

<!-- sequence-steps:authored:end -->

![Biểu đồ tuần tự phía client — mở hộp thoại biện pháp và kết luận vụ](../M08_common/diagrams/m08-common-fe-measure-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn biện pháp xử lý bài viết hoặc kết luận vụ:** Khi đang giữ vụ, Mod/Admin bấm `Ẩn bài`, `Giữ bài (gỡ cờ)` / `Ẩn bài` (AI gắn cờ), cảnh cáo/ban tác giả hoặc nút **Kết luận** trên `CaseActionPanel`.
2. **Gửi mã lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onCommand(kind, preset)` báo loại thao tác và giá trị chọn sẵn cho `ModReportCasePage`.
3. **Lưu ngữ cảnh hộp thoại:** `ModReportCasePage` gọi `setDialogState(kind, preset)` để chuẩn bị mở hộp thoại xác nhận.
4. **Mở hộp thoại `CaseDecisionDialog` (`SCR-M08-04`):** `ModReportCasePage` render `CaseDecisionDialog` với `open = true`, `kind` và `preset`.
5. **Nhập lý do và xác nhận:** Mod/Admin chọn hình thức/đối tượng (nếu có), nhập lý do xử lý và bấm nút xác nhận.
6. **Kiểm tra dữ liệu tại client:** `CaseDecisionDialog` chạy `validateInput(kind, selectedOption, reason.trim)` kiểm tra các trường bắt buộc trước khi gửi HTTP.
7. **Nhánh thiếu dữ liệu bắt buộc:** Nếu thiếu lý do hoặc lựa chọn bắt buộc, `CaseDecisionDialog` đặt `setFieldError("Vui lòng nhập lý do")`, giữ hộp thoại và chặn gửi yêu cầu.
8. **Nhánh hợp lệ — gửi dữ liệu về trang cha:** `CaseDecisionDialog` gọi `onSubmit(input)` chuyển payload hợp lệ cho `ModReportCasePage`.
9. **Khóa thao tác trong lúc gửi:** `ModReportCasePage` bật `setIsMutating(true)` và xóa lỗi cũ (`setCommandError(null)`).
10. **Gọi hàm API tương ứng:** `ModReportCasePage` gọi hàm tương ứng của `AdministrationApi` (`hideContent`, `reviewFlagged`, `warnInCase`, `banInCase` hoặc `concludeCase`).
11. **Đóng gói yêu cầu `POST`:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)`.
12. **Gửi lệnh sang máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/{caseId}/{command}` kèm token xác thực tới `Server`.
13. **Nhánh thành công `200 OK` hoặc `201 Created`:** Máy chủ commit độc lập biện pháp (hoặc kết luận đóng vụ) và trả `MeasureResponse` / `CaseConcludedResponse`.
14. **Giải mã kết quả phản hồi:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
15. **Trả kết quả về trang chi tiết:** `AdministrationApi` chuyển `result` về `ModReportCasePage`.
16. **Đóng hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
17. **Làm mới dữ liệu vụ và thông báo thành công:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(success)` (áp biện pháp xong vụ vẫn `OPEN` với nhãn `Đã áp dụng`, kết luận xong vụ chuyển `concluded`).
18. **Nhánh `409 BAN_REQUIRED` (committed non-2xx):** Khi cảnh cáo tác giả đang ở mức `HEAVY`, máy chủ đã commit `is_ban_request = true` rồi trả `409 problem+json (BAN_REQUIRED)`.
19. **Đóng gói `ApiError(BAN_REQUIRED)`:** `SharedApi.apiFetch` trả lỗi cho `AdministrationApi`.
20. **Chuyển lỗi lên trang chi tiết:** `AdministrationApi` truyền `ApiError(BAN_REQUIRED)` lên `ModReportCasePage`.
21. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` đóng `CaseDecisionDialog`.
22. **Tải lại vụ bật banner `Yêu cầu ban`:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(warning)` để hiển thị `InlineAlert` yêu cầu ban và gợi ý mở hộp Ban.
23. **Nhánh `409` mất quyền giữ hoặc vụ đã đóng:** Khi vụ tự nhả sau 30 phút (`CASE_NOT_HELD`), người khác đã nhận (`CASE_HELD_BY_OTHER`), hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
24. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
25. **Truyền lỗi lên trang:** `AdministrationApi` báo `ApiError(code)` lên `ModReportCasePage`.
26. **Đóng hộp thoại hiện tại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
27. **Chuyển giao diện về đúng trạng thái vụ:** `ModReportCasePage` cập nhật `setWasReleasedNotice(code == CASE_NOT_HELD)` và gọi `invalidateCaseQueries(caseId)` để hiện `released`, `held-by-other` hoặc `concluded`.
28. **Nhánh lỗi kiểm tra hoặc xung đột nghiệp vụ (`400`/`403`/`409 CONFLICT`):** Khi lý do không hợp lệ, thiếu quyền hoặc bài đã ẩn/không còn `FLAGGED`, `Server` trả `problem+json`.
29. **Giải mã mã lỗi và lỗi từng trường:** `SharedApi.apiFetch` đóng gói `ApiError(code, errors)` cho `AdministrationApi`.
30. **Chuyển lỗi về trang chi tiết:** `AdministrationApi` truyền `ApiError(code, errors)` lên `ModReportCasePage`.
31. **Hiển thị lỗi ngay trên hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.showFieldOrServerError(code, errors)` giữ nguyên hộp thoại và nội dung đã nhập để chỉnh sửa.
32. **Giải phóng trạng thái đang gửi:** `ModReportCasePage` chạy `finally setIsMutating(false)` ở mọi nhánh.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ẩn bài viết:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/content-hide` kèm `{ reason }` tới `ModerationWorkflowController` (sau khi đã qua `RequestGateFilter` xác thực phiên và vai trò DB).
2. **Đọc người thao tác và kiểm hợp lệ đầu vào:** `ModerationWorkflowController` trích `CurrentUser` từ `SecurityContext` và kiểm `@Valid HideContentRequest` (bảo đảm `reason` không rỗng).
3. **Gọi tầng điều phối workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.hideContent(actor, caseId, reason)`.
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` thực thi `tx.execute(...)` để gói toàn bộ quá trình khóa vụ, ẩn bài, trừ điểm và ghi nhật ký vào một giao dịch PostgreSQL.
5. **Khóa và xác minh quyền giữ vụ Bài viết:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, POST, now)`.
6. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)` (`SELECT ... FOR UPDATE`) theo thứ tự khóa cố định `ReportCase` trước `Post` để tránh deadlock.
7. **Nhận thực thể `ReportCase` đã khóa:** `ReportCaseRepository` trả `Optional<ReportCase>` managed dưới khóa `PESSIMISTIC_WRITE`.
8. **Kiểm tra phạm vi và hạn giữ 30 phút:** `CaseResolutionServiceImpl` gọi `CaseAccessGuard.requireHeldByActor(actor, reportCase, authorSummary, now)` kiểm tra tồn tại, `BR-M08-46`, trạng thái `OPEN`, đúng `holderId` và chưa quá 30 phút.
9. **Nhánh không hợp lệ về vụ hoặc quyền giữ:** Nếu vụ không tồn tại, bị ẩn theo `BR-M08-46`, đã đóng, tự nhả sau 30 phút (`CASE_NOT_HELD`) hoặc bị người khác giữ (`CASE_HELD_BY_OTHER`), `CaseAccessGuard` ném `BusinessException(404/409)`.
10. **Rollback và trả lỗi `404` / `409 ProblemDetail`:** Ngoại lệ làm rollback toàn bộ giao dịch và `ApiExceptionHandler` ánh xạ thành `404` / `409 ProblemDetail` trả về `Client`.
11. **Gia hạn mốc giữ vụ:** Khi hợp lệ, `CaseResolutionServiceImpl` gọi `reportCase.touchHold(now)` cập nhật `lastHolderActionAt` trên managed entity.
12. **Trả ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, postId, authorId, authorRole)` cho `ModerationWorkflowServiceImpl`.
13. **Ủy thác ẩn bài sang module `post`:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.hidePost(postId, actor.id)` tuân thủ ranh giới module `ARCH-001` §5.2.
14. **Khóa bi quan bản ghi `Post`:** `PostModerationService` gọi `PostRepository.findByIdForUpdate(postId)` để ngăn hai thao tác kiểm duyệt đồng thời trên cùng bài viết.
15. **Nhận thực thể `Post` đã khóa:** `PostRepository` trả `Optional<Post>` managed dưới khóa `PESSIMISTIC_WRITE`.
16. **Nhánh bài đã ẩn hoặc đã xóa hẳn:** Nếu `post.modState == HIDDEN` hoặc `post.status == PURGED`, `PostModerationService` ném `BusinessException(CONFLICT)`.
17. **Rollback toàn bộ kể cả `touchHold`:** Ngoại lệ thoát khỏi `tx.execute(...)` làm rollback sạch cả cập nhật `lastHolderActionAt` ở bước 11, không trừ điểm, không ghi nhật ký, và trả `409 CONFLICT ProblemDetail` về `Client`.
18. **Thực thi hàm miền ẩn bài trên `Post`:** `PostModerationService` gọi `Post.hide()` đặt `modState = HIDDEN`; nếu `!pointsDeducted` thì tính `deductedPoints = upvoteCount * 2` (`PointRules.POST_UPVOTE`) và bật `pointsDeducted = true` (tránh trừ điểm hai lần).
19. **Trả kết quả ẩn bài về workflow:** `PostModerationService` trả `PostHideOutcome(postId, authorId, deductedPoints)` cho `ModerationWorkflowServiceImpl`.
20. **Trừ điểm tác giả khi có điểm cần khấu trừ:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` cập nhật `users.total_points` trong cùng giao dịch.
21. **Ghi nhật ký khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason), AdminEntry(HIDE_CONTENT))` để lưu đồng thời `ModerationLog` và `AdminLog`.
22. **Ghi nhật ký khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(HIDE_CONTENT, POST, postId, caseId, reason))` để lưu `ModerationLog`.
23. **Commit giao dịch nguyên tử:** `TransactionTemplate` kết thúc và commit; Hibernate dirty-checking đồng thời flush `Post.modState`, `Post.pointsDeducted`, `ReportCase.lastHolderActionAt`, `User.totalPoints` và các bản ghi log (vụ vẫn `OPEN`).
24. **Trả DTO kết quả ẩn bài về controller:** `ModerationWorkflowServiceImpl` trả `ContentHideResponse(caseId, POST, postId, HIDDEN, deductedPoints, now)` về `ModerationWorkflowController`.
25. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK ContentHideResponse` cho `Client` để đóng hộp thoại và cập nhật mục `Đã áp dụng: Ẩn bài`.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh xét bài AI gắn cờ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/flag-review` kèm `{ decision, reason }` (`KEEP` hoặc `HIDE`) tới `ModerationWorkflowController`.
2. **Kiểm tra hợp lệ đầu vào:** `ModerationWorkflowController` xác thực `@Valid ReviewFlagRequest` (đặc biệt khi `decision == HIDE` thì `reason` bắt buộc không rỗng).
3. **Chuyển yêu cầu vào tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.reviewFlag(actor, caseId, decision, reason)`.
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` gọi `tx.execute(...)` khởi tạo giao dịch DB.
5. **Khóa vụ và xác minh quyền giữ 30 phút:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, POST, now)` để khóa `ReportCase`, kiểm `BR-M08-46`, kiểm vụ `OPEN` đang do `actor` giữ và gọi `touchHold(now)`.
6. **Nhận ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, postId, authorId)` cho `ModerationWorkflowServiceImpl`.
7. **Tải và xác minh bài đang bị AI gắn cờ:** `ModerationWorkflowServiceImpl` gọi `PostModerationService.loadAndValidateFlaggedPost(postId)`.
8. **Khóa bi quan bản ghi `Post`:** `PostModerationService` gọi `PostRepository.findByIdForUpdate(postId)` nhằm tuần tự hóa việc xét cờ trên cùng bài viết.
9. **Nhận thực thể `Post` managed:** `PostRepository` trả `Optional<Post>` đang chịu khóa `PESSIMISTIC_WRITE`.
10. **Nhánh bài không còn ở trạng thái `FLAGGED`:** Nếu bài đã được gỡ cờ, đã bị ẩn hoặc đã xóa hẳn trước đó, `PostModerationService` ném `BusinessException(CONFLICT)`.
11. **Rollback và trả `409 CONFLICT`:** Giao dịch rollback toàn bộ (kể cả `touchHold`) và `ApiExceptionHandler` trả `409 CONFLICT ProblemDetail` về `Client`.
12. **Nhánh `decision == KEEP` — gỡ cờ AI trên thực thể `Post`:** `PostModerationService` gọi `Post.clearFlag()` chuyển `modState` từ `FLAGGED` về `NORMAL` và tuyệt đối không trừ điểm tác giả (`BR-M08-30`).
13. **Ghi nhật ký gỡ cờ AI:** `ModerationWorkflowServiceImpl` gọi `AuditService` (`both` cho Admin, `moderation` cho Mod) ghi lại thao tác gỡ cờ cùng lý do trong cùng giao dịch.
14. **Commit giao dịch gỡ cờ:** `TransactionTemplate` commit thay đổi `Post.modState = NORMAL`, `ReportCase.lastHolderActionAt` và bản ghi log.
15. **Trả kết quả gỡ cờ về controller:** `ModerationWorkflowServiceImpl` trả `FlagReviewResponse(caseId, postId, KEEP, NORMAL, 0, false)` về `ModerationWorkflowController`.
16. **Nhánh `decision == HIDE` — xác nhận vi phạm và ẩn bài:** `PostModerationService` gọi `Post.hide()` chuyển `modState = HIDDEN`, đồng thời tính `deductedPoints = upvoteCount * 2` và đặt `pointsDeducted = true` nếu chưa trừ trước đó.
17. **Trừ điểm tác giả nếu có:** Trong nhánh `deductedPoints > 0`, `ModerationWorkflowServiceImpl` gọi `AccountService.addPoints(authorId, -deductedPoints)` khấu trừ điểm của tác giả trong cùng giao dịch.
18. **Kiểm tra mức cảnh cáo hiện hành của tác giả:** `ModerationWorkflowServiceImpl` gọi `UserQueryService.getRestriction(authorId)` để biết tác giả có đang ở mức `HEAVY` hay không.
19. **Nhận mức cảnh cáo hiện hành:** `UserQueryService` trả `UserRestrictionView(warningLevel)`.
20. **Đánh dấu yêu cầu ban khi tác giả đang `HEAVY`:** Nếu `warningLevel == HEAVY`, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.markBanRequest(caseId)` đặt `report_cases.is_ban_request = true` (đồng bộ `SC-M08-006`).
21. **Ghi nhật ký ẩn bài vi phạm:** `ModerationWorkflowServiceImpl` gọi `AuditService` (`both` cho Admin, `moderation` cho Mod) ghi mã `HIDE_CONTENT` trong cùng giao dịch.
22. **Commit giao dịch xác nhận vi phạm:** `TransactionTemplate` commit đồng thời `Post`, `User.totalPoints`, `ReportCase` (`lastHolderActionAt`, `isBanRequest`) và các bản ghi nhật ký.
23. **Trả kết quả xác nhận vi phạm về controller:** `ModerationWorkflowServiceImpl` trả `FlagReviewResponse(caseId, postId, HIDE, HIDDEN, deductedPoints, isBanRequest)` về `ModerationWorkflowController`.
24. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK FlagReviewResponse` cho `Client` cập nhật trạng thái bài và (nếu `isBanRequest == true`) hiển thị banner `Vụ có yêu cầu ban`.

<!-- sequence-steps:authored:end -->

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
