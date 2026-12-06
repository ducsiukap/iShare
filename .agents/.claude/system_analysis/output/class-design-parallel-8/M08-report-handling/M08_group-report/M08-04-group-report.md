<!-- [Vietnamese Doc] Report rút từ M08-04-group-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. Xử lý vụ báo cáo nhóm (M08)

Mod hoặc Admin chọn một vụ về nhóm, nhận giữ, xem thông tin nhóm, Owner (người bị báo cáo) và các báo cáo. Người giữ có thể Ẩn nhóm hoặc Khóa nhóm, cảnh cáo hay ban Owner như các lựa chọn riêng, rồi kết luận. Ẩn nhóm không bỏ được. Nhóm bị khóa có thể bị ẩn ở vụ sau. Ban Owner làm M11 chuyển Owner ngay. Thông báo về biện pháp nhóm không có đường khiếu nại. [FR-M08](../../../../../../../docs/specs/fr/FR-M08.md) · [SC-M08-004, SC-M08-013, SC-M08-014](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) · [Phân tích và thiết kế tĩnh](M08-04-group-report-analysis-design.md) · [Detail triển khai](M08-04-group-report-detail.md)

### 5.x.2. Biểu đồ lớp

| Phía | Trách nhiệm chính |
|---|---|
| Client | Dùng chung. `CaseTargetPreview` hiện `GroupCard` và Owner. `CaseActionPanel` có nút Ẩn hoặc Khóa nhóm theo trạng thái hiện tại. |
| Server | `ModReportController.moderateGroup` gọi `CaseResolutionService.moderateGroupInCase`, rồi gọi `GroupService.applyModeration` của M11 và ghi nhật ký trong một giao dịch. `ReportTargetResolver` lấy Owner hiện tại qua `GroupQueryService`. Lệnh ban Owner đi qua workflow để gọi `OwnerSuccessionService`. |

#### Lớp phía client

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Lớp phía server

[![Sơ đồ lớp server biến thể nhóm](diagrams/M08-04-server-classes.svg)](diagrams/M08-04-server-classes.svg)

### 5.x.3. Biểu đồ tuần tự

1. Mở hàng chờ, chọn vụ về nhóm, nhận giữ (SC-004 E11.1–E11.4).
2. Ẩn nhóm chuyển nhóm sang Bị ẩn. Khóa nhóm chuyển sang Bị khóa. Nhóm đã ẩn thì từ chối (E11.5–E11.6, E12.5–E12.6, SC-013, SC-014).
3. Cảnh cáo hoặc ban Owner là lệnh riêng. Ban Owner kéo theo chuyển Owner theo M11 (E27.7–E27.8, SC-010 E12).
4. Kết luận gửi chi tiết cho Owner. Đường khiếu nại chỉ có khi Owner bị cảnh cáo hoặc ban (E11.8, E12.8, E27.10). Người nhận sau khi Owner đổi là quyết định còn mở (GAP-SC-M08-006).

[Ca kiểm tra](M08-04-group-report-detail.md#kiểm-tra-và-quyết-định-còn-mở)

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

[![Nhận vụ, khóa hoặc ẩn nhóm và kết luận](diagrams/M08-04-be-report-journey.svg)](diagrams/M08-04-be-report-journey.svg)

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
15. `ModReportController` → `CaseResolutionServiceImpl` — `moderateGroupInCase(actor, caseId, action, reason)`
16. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
   - Ngữ cảnh: `Giao dịch riêng cho biện pháp`
17. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
18. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
19. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED, CASE_HELD_BY_OTHER hoặc CONFLICT` · Nhánh `Đã kết luận hoặc không còn quyền giữ`
   - Ngữ cảnh: `rollback`
20. `CaseResolutionServiceImpl` → `GroupService` — `applyModeration(groupId, state, actor.id, reason)`
21. `GroupService` → `CaseResolutionServiceImpl` — `trạng thái nhóm đã đổi`
22. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
23. `CaseResolutionServiceImpl` → `ModReportController` — `200 MeasureResult sau commit`
24. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
25. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
26. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
27. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase`
28. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
29. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
30. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome với danh sách người nhận`
31. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(recipientId, type, refs) theo kết luận và biện pháp đã ghi`
32. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `200 ConclusionResult`

<!-- sequence-steps:end -->

Hình đi theo lệnh khóa hoặc ẩn nhóm. Các biện pháp khác, giao dịch, audit và kết quả từng lời gọi nằm trong [đặc tả triển khai](M08-04-group-report-detail.md) và [giao dịch dùng chung](../M08_common/M08-00-common-detail.md#sơ-đồ-phía-server).
