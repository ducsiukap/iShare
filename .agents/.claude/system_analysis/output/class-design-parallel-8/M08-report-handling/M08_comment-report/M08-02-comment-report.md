<!-- [Vietnamese Doc] Report rút từ M08-02-comment-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. Xử lý vụ báo cáo bình luận (M08)

Mod hoặc Admin chọn một vụ về bình luận, nhận giữ, xem bình luận và bài chứa nó. Người giữ có thể ẩn bình luận, xét bình luận đã bị AI ẩn với điểm trung bình (hiện lại hoặc xác nhận vi phạm), cảnh cáo hay ban tác giả. Sau đó người giữ kết luận vụ. Thông báo về bình luận bị ẩn không có đường khiếu nại. [FR-M08](../../../../../../../docs/specs/fr/FR-M08.md) · [SC-M08-004, SC-M08-006](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) · [Phân tích và thiết kế tĩnh](M08-02-comment-report-analysis-design.md) · [Detail triển khai](M08-02-comment-report-detail.md)

### 5.x.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | Dùng chung bốn biến thể. `CaseTargetPreview` hiện bình luận bằng thành phần `Comment` và nhãn “AI ẩn, chờ xét”. `CaseActionPanel` có hai nút Ẩn bình luận và Xét bình luận. |
| Server | `CaseResolutionService` gọi `CommentService` để đọc bình luận và `PostModerationService` để ẩn hoặc hiện lại. Bình luận “chờ xét” được suy từ mục AI của vụ và nhật ký vụ, vì mô hình bình luận không có trạng thái riêng. Xác nhận vi phạm ghi dòng `HIDE_CONTENT`, trừ điểm qua M12, và đánh dấu yêu cầu ban nếu tác giả đang HEAVY. |

Chi tiết thành phần và chữ ký ở [kết quả phân tích và thiết kế tĩnh](M08-02-comment-report-analysis-design.md).

#### Lớp phía client

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Lớp phía server

[![Sơ đồ lớp server biến thể bình luận](diagrams/M08-02-server-classes.svg)](diagrams/M08-02-server-classes.svg)

### 5.x.3. Biểu đồ tuần tự

1. Mở hàng chờ, chọn vụ về bình luận, nhận giữ như các biến thể khác (SC-004 E7.1–E7.4).
2. Ẩn bình luận chuyển bình luận sang Bị ẩn, ghi nhật ký và trừ điểm (E7.5–E7.6).
3. Xét bình luận AI ẩn: chọn Không vi phạm thì bình luận hiện lại. Chọn Vi phạm thì bình luận giữ ẩn, ghi dấu đã xét, trừ điểm, và đánh dấu yêu cầu ban nếu tác giả đang HEAVY (SC-006 E2–E5). Cảnh cáo là lệnh riêng sau đó (E14).
4. Kết luận đóng vụ. Tác giả nhận chi tiết, chỉ có đường khiếu nại khi vụ có cảnh cáo hoặc ban (E7.8, E14.10, E16.8).

[Ca kiểm tra](M08-02-comment-report-detail.md#kiểm-tra-và-quyết-định-còn-mở)

#### Phía client

[![Từ hàng chờ đến kết luận](../M08_common/diagrams/M08-00-fe-report-journey.svg)](../M08_common/diagrams/M08-00-fe-report-journey.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModReportsPage` — `Mở hàng chờ và chọn loại đích`
2. `ModReportsPage` → `AdministrationApi` — `getReportCases(filter, page)`
3. `AdministrationApi` → `SharedApi` — `apiFetch(path, query)`
4. `SharedApi` → `Server` — `GET /api/v1/mod/reports`
5. `Server` → `SharedApi` — `200 PageResponse`
6. `SharedApi` → `AdministrationApi` — `PageResponse of CaseRow`
7. `AdministrationApi` → `ModReportsPage` — `rows, total`
8. `Mod/Admin` → `ModReportsPage` — `Chọn vụ`
9. `ModReportsPage` → `ModReportCasePage` — `navigate(caseId)`
10. `ModReportCasePage` → `AdministrationApi` — `getReportCase(caseId)`
11. `AdministrationApi` → `SharedApi` — `apiFetch(path)`
12. `SharedApi` → `Server` — `GET /api/v1/mod/reports/{caseId}`
13. `Server` → `SharedApi` — `200 CaseView hoặc 404 NOT_FOUND`
14. `SharedApi` → `AdministrationApi` — `CaseView hoặc ApiError`
15. `AdministrationApi` → `ModReportCasePage` — `view hoặc error`
16. `ModReportCasePage` → `ModReportCasePage` — `404 hiển thị không tìm thấy, 200 do người khác giữ hiện hồ sơ và khóa nút` · Nhánh `Ngoài phạm vi hoặc chỉ đọc`
17. `Mod/Admin` → `CaseActionPanel` — `Nhận xử lý`
18. `CaseActionPanel` → `ModReportCasePage` — `onClaim()`
19. `ModReportCasePage` → `AdministrationApi` — `claimCase(caseId)`
20. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST)`
21. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/claim`
22. `Server` → `SharedApi` — `200 ClaimResult hoặc 409 CASE_HELD_BY_OTHER`
23. `SharedApi` → `AdministrationApi` — `result hoặc ApiError`
24. `AdministrationApi` → `ModReportCasePage` — `result hoặc ApiError`
25. `ModReportCasePage` → `AdministrationApi` — `getReportCase(caseId)` · Nhánh `Tranh chấp khi nhận`
26. `AdministrationApi` → `ModReportCasePage` — `CaseView chỉ đọc`
27. `Mod/Admin` → `CaseActionPanel` — `chọn lệnh từ allowedActions` · Nhánh `Xác nhận từng biện pháp rồi kết luận`
28. `CaseActionPanel` → `ModReportCasePage` — `onOpen(mode)`
29. `ModReportCasePage` → `CaseDecisionDialog` — `open(mode, subjects)`
30. `Mod/Admin` → `CaseDecisionDialog` — `nhập lý do và xác nhận`
31. `CaseDecisionDialog` → `ModReportCasePage` — `onConfirm(draft)`
32. `ModReportCasePage` → `AdministrationApi` — `gọi hàm theo mode và caseId`
33. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST, body)`
34. `SharedApi` → `Server` — `POST lệnh đã chọn`
35. `Server` → `SharedApi` — `200/201 DTO hoặc 400/403/404/409 ApiError`
36. `SharedApi` → `AdministrationApi` — `result hoặc ApiError`
37. `AdministrationApi` → `ModReportCasePage` — `result hoặc ApiError`
38. `ModReportCasePage` → `AdministrationApi` — `getReportCase(caseId)` · Nhánh `Xác nhận từng biện pháp rồi kết luận` → `Thành công hoặc BAN_REQUIRED đã đánh dấu vụ`
39. `AdministrationApi` → `ModReportCasePage` — `CaseView mới`
40. `ModReportCasePage` → `ModReportCasePage` — `hiển thị lịch sử và quyền mới`
41. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error) hoặc đóng thao tác theo code` · Nhánh `Xác nhận từng biện pháp rồi kết luận` → `Lỗi`

<!-- sequence-steps:end -->

#### Phía server

[![Nhận vụ, ẩn bình luận và kết luận](diagrams/M08-02-be-report-journey.svg)](diagrams/M08-02-be-report-journey.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `queue(actor, filter, page, size)`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findOpenQueueRows(filter.targetType)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `projections`
4. `ReportQueueServiceImpl` → `ModReportController` — `PageResponse of CaseRow`
5. `ModReportController` → `ReportQueueServiceImpl` — `getCase(actor, caseId)`
6. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findDetailById(caseId)`
7. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase`
8. `ReportQueueServiceImpl` → `ModReportController` — `404 NOT_FOUND` · Nhánh `Ngoài phạm vi`
9. `ReportQueueServiceImpl` → `ModReportController` — `200 CaseView`
   - Ngữ cảnh: Nhánh `Vụ do người khác giữ` · `200 hiển thị hồ sơ chỉ đọc`
10. `ModReportController` → `ReportQueueServiceImpl` — `claim(actor, caseId)`
11. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
12. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase managed`
13. `ReportQueueServiceImpl` → `ReportCase` — `claim(actor.id, now)`
14. `ReportQueueServiceImpl` → `ModReportController` — `ClaimResult sau commit`
15. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `hideContent(actor, caseId, reason)`
16. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `hideContentInCase(actor, caseId, reason)`
17. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
18. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
19. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
20. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
21. `CaseResolutionServiceImpl` → `PostModerationService` — `hideCommentByModeration(commentId, actor.id, reason)`
22. `PostModerationService` → `CaseResolutionServiceImpl` — `nội dung đã ẩn`
23. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
24. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(COMMENT, contentId, authorId, expiresAt)`
25. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(COMMENT, contentId)`
26. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 MeasureResult sau commit`
27. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
28. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
29. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
30. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
31. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
32. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
33. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
34. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
35. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->

Hình đi theo lệnh ẩn bình luận. Các biện pháp khác, giao dịch, audit và kết quả từng lời gọi nằm trong [đặc tả triển khai](M08-02-comment-report-detail.md) và [giao dịch dùng chung](../M08_common/M08-00-common-detail.md#sơ-đồ-phía-server).
