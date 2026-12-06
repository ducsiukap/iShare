<!-- [Vietnamese Doc] Báo cáo thiết kế lớp và tuần tự biến thể M08_comment-report — Xử lý báo cáo vi phạm đối với Bình luận. -->

# 5. Thiết kế theo module

## 5.8. Xử lý báo cáo vi phạm — Biến thể Bình luận

Biến thể **Bình luận** (`M08_comment-report`) bao phủ quy trình Mod/Admin điều tra và xử lý vụ báo cáo có đối tượng là `COMMENT` từ hàng chờ `/mod/reports` (`SCR-M08-02`) đến trang chi tiết `/mod/reports/:id` (`SCR-M08-03`) và hộp thoại biện pháp/kết luận (`SCR-M08-04`). Điểm khác biệt cốt lõi so với Bài viết là: (1) mức khấu trừ là `1` điểm/upvote; (2) bình luận vùng AI 0,5–<0,9 đã ở trạng thái `HIDDEN` chờ xét **Khôi phục** (không trừ điểm) hoặc **Xác nhận vi phạm** (giữ ẩn, trừ điểm, và đặt `is_ban_request = true` nếu tác giả đang `HEAVY` theo `SC-M08-006 E5.4`); và (3) bình luận bị ẩn **không có đường dẫn khiếu nại (`appealLink = null`)** theo `BR-M08-13`.

Chi tiết hợp đồng API, bảng gọi theo bước, xung đột SC–ARCH và ma trận kiểm chứng nằm tại [detail.md](detail.md), [analysis-design.md](analysis-design.md) và [M08_common/detail.md](../M08_common/detail.md).

### 5.8.2. Biểu đồ lớp

#### Phía client

![Biểu đồ lớp thiết kế phía client — biến thể Bình luận (dùng chung M08)](../M08_common/diagrams/m08-common-client-classes.svg)

| Lớp / Thành phần | Vai trò trong biến thể Bình luận |
|---|---|
| `ModReportsPage` (`SCR-M08-02`) | Lọc hàng chờ theo `Đối tượng = Bình luận` và nguồn (`Người dùng` / `AI gắn cờ`), hiển thị nhãn `Yêu cầu ban` và trạng thái giữ vụ. |
| `ModReportCasePage` (`SCR-M08-03`) | Điều phối giữ vụ, xem chỉ đọc khi người khác giữ, và phản hồi khi vụ tự nhả sau 30 phút (`409 CASE_NOT_HELD`). |
| `CaseTargetView` | Hiển thị nội dung bình luận, ngữ cảnh bài viết cha, trạng thái `NORMAL` / `AI đã ẩn chờ xét` / `Đã ẩn` và bản lưu nếu đã xóa. |
| `CaseActionPanel` & `CaseDecisionDialog` (`SCR-M08-04`) | Cung cấp nút `Ẩn bình luận` (vụ thường), `Khôi phục bình luận` / `Giữ ẩn (xác nhận vi phạm)` (vụ AI ẩn), cùng chế tài tác giả/người báo cáo và kết luận vụ. |

#### Phía server

![Biểu đồ lớp thiết kế phía server — biến thể Bình luận](diagrams/m08-comment-server-classes.svg)

| Tầng / Lớp | Vai trò chính |
|---|---|
| `ModerationWorkflowController` & `ModerationWorkflowServiceImpl` (`workflow`) | Tiếp nhận `POST /content-hide`, `POST /flag-review`, `POST /conclude`; quản lý `TransactionTemplate` và đẩy SSE sau commit. |
| `CaseResolutionServiceImpl` & `CaseAccessGuard` (`administration`) | Khóa `ReportCase`, kiểm quyền giữ 30 phút, xác minh báo cáo AI chờ xét và đặt `is_ban_request = true` khi tác giả `HEAVY`. |
| `PostModerationService` & `Comment` (`post`) | Sở hữu `hideComment`, `restoreAiHiddenComment` và `confirmAiHiddenCommentViolation` (tính `1` điểm/upvote). |
| `AccountService` & `UserQueryService` (`user`) | Trừ điểm tác giả và cung cấp mức cảnh cáo hiện hành (`HEAVY`). |
| `AuditService` (`administration`) | Ghi `ModerationLog` (Mod) hoặc đồng thời `ModerationLog` + `AdminLog` (Admin) trong cùng giao dịch. |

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

Sơ đồ tuần tự tóm tắt dưới đây gộp hai biện pháp đặc thù của biến thể Bình luận (`Ẩn bình luận` và `Xét bình luận bị AI ẩn 0,5–<0,9`); luồng chi tiết từng endpoint nằm tại [detail.md §5.2](detail.md#52-phía-server):

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant PM as PostModerationService
    participant AS as AccountService
    participant AU as AuditService

    alt Biện pháp Ẩn bình luận thường (POST /content-hide)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/content-hide {reason}
        C->>W: hideContent(actor, caseId, reason)
        W->>CS: lockAndVerifyHeld(actor, caseId, COMMENT, now)
        W->>PM: hideComment(commentId, actor.id)
        Note over PM: Khóa Comment, đặt modState=HIDDEN, tính upvoteCount*1 nếu chưa trừ
        PM-->>W: CommentHideOutcome(authorId, deductedPoints)
        opt deductedPoints > 0
            W->>AS: addPoints(authorId, -deductedPoints)
        end
        W->>AU: ghi ModerationLog HIDE_CONTENT (+ AdminLog nếu Admin)
        W-->>C: commit và trả ContentHideResponse
        C-->>HTTP: 200 OK ContentHideResponse
    else Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)
        HTTP->>C: POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}
        C->>W: reviewFlag(actor, caseId, decision, reason)
        W->>CS: lockAndVerifyHeld + requirePendingAiReview(caseId)
        alt decision == RESTORE (Không vi phạm)
            W->>PM: restoreAiHiddenComment(commentId, actor.id)
            Note over PM: Đặt modState=NORMAL, không trừ điểm (BR-M08-30)
        else decision == CONFIRM_VIOLATION (Xác nhận vi phạm)
            W->>PM: confirmAiHiddenCommentViolation(commentId, actor.id)
            opt deductedPoints > 0
                W->>AS: addPoints(authorId, -deductedPoints)
            end
            Note over W,CS: Nếu tác giả đang HEAVY thì đặt is_ban_request=true, không thêm cảnh cáo thứ 7
        end
        W->>AU: ghi audit (ModerationLog, thêm AdminLog nếu Admin)
        W-->>C: commit và trả FlagReviewResponse
        C-->>HTTP: 200 OK FlagReviewResponse
    end
```

![Biểu đồ tuần tự phía server tóm tắt — biện pháp xử lý vụ Bình luận](diagrams/m08-comment-report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/content-hide {reason}` · Nhánh `Biện pháp Ẩn bình luận thường (POST /content-hide)`
2. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
3. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, COMMENT, now)`
4. `ModerationWorkflowServiceImpl` → `PostModerationService` — `hideComment(commentId, actor.id)`
5. `PostModerationService` → `ModerationWorkflowServiceImpl` — `CommentHideOutcome(authorId, deductedPoints)`
   - Ngữ cảnh: `Khóa Comment, đặt modState=HIDDEN, tính upvoteCount*1 nếu chưa trừ`
6. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `Biện pháp Ẩn bình luận thường (POST /content-hide)` → `deductedPoints > 0`
7. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi ModerationLog HIDE_CONTENT (+ AdminLog nếu Admin)` · Nhánh `Biện pháp Ẩn bình luận thường (POST /content-hide)`
8. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `commit và trả ContentHideResponse`
9. `ModerationWorkflowController` → `Client` — `200 OK ContentHideResponse`
10. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/flag-review {decision, reason}` · Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)`
11. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `reviewFlag(actor, caseId, decision, reason)`
12. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld + requirePendingAiReview(caseId)`
13. `ModerationWorkflowServiceImpl` → `PostModerationService` — `restoreAiHiddenComment(commentId, actor.id)` · Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)` → `decision == RESTORE (Không vi phạm)`
   - Ngữ cảnh: `Đặt modState=NORMAL, không trừ điểm (BR-M08-30)`
14. `ModerationWorkflowServiceImpl` → `PostModerationService` — `confirmAiHiddenCommentViolation(commentId, actor.id)` · Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)` → `decision == CONFIRM_VIOLATION (Xác nhận vi phạm)`
15. `ModerationWorkflowServiceImpl` → `AccountService` — `addPoints(authorId, -deductedPoints)` · Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)` → `decision == CONFIRM_VIOLATION (Xác nhận vi phạm)` → `deductedPoints > 0`
   - Ngữ cảnh: Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)` → `decision == CONFIRM_VIOLATION (Xác nhận vi phạm)` · `Nếu tác giả đang HEAVY thì đặt is_ban_request=true, không thêm cảnh cáo thứ 7`
16. `ModerationWorkflowServiceImpl` → `AuditService` — `ghi audit (ModerationLog, thêm AdminLog nếu Admin)` · Nhánh `Biện pháp Xét bình luận AI ẩn 0,5-<0,9 (POST /flag-review)`
17. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `commit và trả FlagReviewResponse`
18. `ModerationWorkflowController` → `Client` — `200 OK FlagReviewResponse`

<!-- sequence-steps:end -->

Sau khi áp biện pháp, Mod/Admin gửi lệnh kết luận vụ (`POST /conclude`) theo sơ đồ tuần tự dùng chung dưới đây (với biến thể Bình luận, thông báo `COMMENT_HIDDEN` cho tác giả **không** có `appealLink`):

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
