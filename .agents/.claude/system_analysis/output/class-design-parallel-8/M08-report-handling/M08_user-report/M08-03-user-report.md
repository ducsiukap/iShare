<!-- [Vietnamese Doc] Report rút từ M08-03-user-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. Xử lý vụ báo cáo tài khoản (M08)

Mod hoặc Admin chọn một vụ về tài khoản, nhận giữ, xem hồ sơ tóm tắt, mức cảnh cáo và các báo cáo. Người giữ chỉ có thể cảnh cáo, ban hoặc ban vĩnh viễn, rồi kết luận. Vụ về tài khoản của Mod chỉ Admin thấy và xử lý. Ban chuyển tài khoản sang BANNED, thu hồi phiên và vai trò Mod nếu có. [FR-M08](../../../../../../../docs/specs/fr/FR-M08.md) · [SC-M08-008, SC-M08-010](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) · [Phân tích và thiết kế tĩnh](M08-03-user-report-analysis-design.md) · [Detail triển khai](M08-03-user-report-detail.md)

### 5.x.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | Dùng chung. `CaseTargetPreview` hiện hồ sơ tóm tắt bằng `DescriptionList`. `CaseActionPanel` chỉ có Cảnh cáo, Ban và Kết luận. |
| Server | `ReportTargetResolver` lấy người bị báo cáo là chính tài khoản. `SanctionService` kiểm vai trò (không chế tài Admin, Mod chỉ do Admin), đọc trạng thái cảnh cáo có khóa, tạo `Warning` hoặc `Ban` và gọi `AccountService` của M01. Lệnh nội dung hoặc nhóm trên vụ tài khoản bị từ chối. |

#### Lớp phía client

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Lớp phía server

[![Sơ đồ lớp server biến thể tài khoản](diagrams/M08-03-server-classes.svg)](diagrams/M08-03-server-classes.svg)

### 5.x.3. Biểu đồ tuần tự

1. Hàng chờ ẩn vụ về tài khoản của chính người xem và vụ về Mod khác với người xem là Mod (SC-004 E17, E18).
2. Nhận giữ như các biến thể khác.
3. Cảnh cáo cập nhật mức và hạn thử thách. Tài khoản đang HEAVY thì vụ được đánh dấu yêu cầu ban và trả 409 (SC-008 E6, E10).
4. Ban tính thời hạn theo số lần đã bị ban, hoặc vĩnh viễn. Hệ thống chuyển tài khoản sang BANNED, thu hồi vai trò Mod, gửi thông báo và email (SC-010).
5. Kết luận gửi chi tiết cho tài khoản bị báo cáo, kèm đường khiếu nại khi có cảnh cáo hoặc ban (SC-005 E6).

[Ca kiểm tra](M08-03-user-report-detail.md#kiểm-tra-và-quyết-định-còn-mở)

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

[![Nhận vụ, cảnh cáo tài khoản và kết luận](diagrams/M08-03-be-report-journey.svg)](diagrams/M08-03-be-report-journey.svg)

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
15. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warn(actor, caseId, userId, reason)`
16. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `warnInCase(actor, caseId, userId, reason)`
17. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
18. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
19. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
20. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
21. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `warn(actor, userId, reason, case, kind, contentId)`
22. `SanctionServiceImpl` → `AccountService` — `getWarningStatusForUpdate(userId)`
23. `AccountService` → `SanctionServiceImpl` — `WarningStatusView`
24. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.heavy()` · Nhánh `HEAVY khi cảnh cáo đối tượng của vụ`
25. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()`
26. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
27. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `escalatedToBanRequest`
28. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `409 BAN_REQUIRED sau commit`
29. `SanctionServiceImpl` → `Warning` — `issuedByStaff(actor.id, userId, reason, case, kind, contentId, levelAfter, target.role, now)`
30. `Warning` → `SanctionServiceImpl` — `Warning`
31. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
32. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, count + 1, probationEndsAt)`
33. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.issued(...)`
34. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
35. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `issued`
36. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, refs)`
37. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `201 WarningResult`
38. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
39. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
40. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
41. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
42. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
43. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
44. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
45. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
46. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->

Hình đi theo lệnh cảnh cáo tài khoản. Các biện pháp khác, giao dịch, audit và kết quả từng lời gọi nằm trong [đặc tả triển khai](M08-03-user-report-detail.md) và [giao dịch dùng chung](../M08_common/M08-00-common-detail.md#sơ-đồ-phía-server).
