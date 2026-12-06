<!-- [Vietnamese Doc] Report rút từ M08-01-post-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. Xử lý vụ báo cáo bài viết (M08)

Mod hoặc Admin mở hàng chờ báo cáo, chọn một vụ về bài viết, nhận giữ vụ, rồi xem bài và các báo cáo. Người giữ có thể ẩn bài, xét bài bị AI gắn cờ (giữ hoặc ẩn), cảnh cáo hay ban tác giả. Mỗi biện pháp có hiệu lực ngay khi vụ vẫn mở. Cuối cùng người giữ kết luận **Có xử lý** hoặc **Bác bỏ** kèm lý do. Người báo cáo nhận kết quả chung. Tác giả nhận chi tiết khi vụ Có xử lý, kèm đường khiếu nại nếu bài bị ẩn hoặc có cảnh cáo, ban. [FR-M08](../../../../../../../docs/specs/fr/FR-M08.md) · [SC-M08-004](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) · [Phân tích và thiết kế tĩnh](M08-01-post-report-analysis-design.md) · [Detail triển khai](M08-01-post-report-detail.md)

### 5.x.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | `ModReportsPage` hiện hàng chờ theo ưu tiên. `ModReportCasePage` dựng chi tiết vụ: `CaseTargetPreview` hiện bài (`PostCard`, cả bản lưu và tác giả thật của bài ẩn danh), `CaseReportsTable`, `CaseHistoryTable`, và `CaseActionPanel` hiện nút theo quyền giữ. `CaseDecisionDialog` nhận lựa chọn và lý do cho từng biện pháp hoặc kết luận. Mọi lời gọi đi qua `AdministrationApi` rồi `SharedApi.apiFetch`. |
| Server | `ModReportController` đọc hàng chờ, chi tiết và nhận giữ vụ. `ModerationWorkflowController` nhận năm lệnh có hiệu ứng liên module. `ModerationWorkflowService` mở giao dịch và gọi điểm M12, thông báo M07. `CaseResolutionService` khóa vụ, kiểm người giữ, gọi `PostModerationService` để đổi trạng thái bài và `SanctionService` để cảnh cáo, ban. `ReportCase` giữ người giữ, cờ yêu cầu ban và kết luận. |

Xem thành phần từng màn hình, thuộc tính tường minh và ẩn, và chữ ký hàm trong [kết quả phân tích và thiết kế tĩnh](M08-01-post-report-analysis-design.md).

#### Lớp phía client

`in` là phần nhập, `out` là phần hiển thị, `sub` là thao tác gửi. Các thuộc tính còn lại là state, props và cache nội bộ. Sơ đồ dùng chung cho bốn biến thể.

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Lớp phía server

Các service interface có lớp triển khai tương ứng. Hợp đồng xử lý cờ và trừ điểm theo ARCH v0.5 §5.11, §5.15 và §8.4.

[![Sơ đồ lớp server biến thể bài viết](diagrams/M08-01-server-classes.svg)](diagrams/M08-01-server-classes.svg)

### 5.x.3. Biểu đồ tuần tự

1. Hàng chờ lọc vụ theo quyền thấy (không thấy vụ về chính mình, Mod không thấy vụ về Mod khác) rồi sắp theo ưu tiên và thời điểm mở (SC-004 M1–M2).
2. Mở chi tiết trả bài, báo cáo, lịch sử, mức cảnh cáo của tác giả. Nếu người mở đang giữ vụ, mốc giữ được làm mới (M3–M4, E1).
3. Nhận giữ khóa hàng vụ và gán người giữ. Người khác đang giữ hoặc vụ đã đóng thì trả 409 (E2, E3).
4. Ẩn bài đổi bài sang Bị ẩn, ghi nhật ký và trừ điểm trong cùng giao dịch (E6). Xét bài Bị gắn cờ giữ bài về Bình thường, hoặc ẩn bài như trên (E13, E28).
5. Cảnh cáo tác giả cập nhật mức cảnh cáo. Nếu tác giả đang HEAVY, vụ được đánh dấu yêu cầu ban, kết quả đã commit nhưng trả 409 (E8, E23). Ban tạo lệnh ban, chuyển tài khoản sang BANNED và gửi thông báo, email (E9, E10).
6. Kết luận đóng vụ, ghi nhật ký và lưu thông báo theo từng người nhận (M5–M6, E15). Mất quyền giữ sau 30 phút thì lệnh bị từ chối và người dùng nhận lại vụ (E19, E20).

[Ca kiểm tra của biến thể](M08-01-post-report-detail.md#kiểm-tra-và-quyết-định-còn-mở) · [Ca kiểm tra dùng chung](../M08_common/M08-00-common-detail.md#ca-kiểm-tra-dùng-chung)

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

[![Nhận vụ, ẩn bài và kết luận](diagrams/M08-01-be-report-journey.svg)](diagrams/M08-01-be-report-journey.svg)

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
21. `CaseResolutionServiceImpl` → `PostModerationService` — `hideByModeration(postId, actor.id, reason)`
22. `PostModerationService` → `CaseResolutionServiceImpl` — `nội dung đã ẩn`
23. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
24. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ContentMeasureOutcome(POST, contentId, authorId, expiresAt)`
25. `ModerationWorkflowServiceImpl` → `PointsService` — `deductForContent(POST, contentId)`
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

Hình đi theo lệnh ẩn bài. Các biện pháp khác, giao dịch, audit và kết quả từng lời gọi nằm trong [đặc tả triển khai](M08-01-post-report-detail.md) và [giao dịch dùng chung](../M08_common/M08-00-common-detail.md#sơ-đồ-phía-server).
