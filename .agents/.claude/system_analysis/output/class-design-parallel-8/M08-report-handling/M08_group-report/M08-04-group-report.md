<!-- [Vietnamese Doc] Report rút từ M08-04-group-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. M08 — Xử lý báo cáo vi phạm (Biến thể Nhóm)

- **Tác nhân:** `ACT-008` (Mod) và `ACT-007` (Admin). Người bị báo cáo của vụ nhóm là Owner (BR-M08-50); vụ về nhóm do chính người xem sở hữu, hoặc có Owner là Mod khi người xem là Mod, bị ẩn.
- **Kích hoạt và phạm vi:** Mod/Admin mở **Hàng chờ báo cáo**, chọn vụ về nhóm, mở **Chi tiết vụ**, **Nhận xử lý**, rồi áp biện pháp: **Ẩn nhóm**, **Khóa nhóm**, **Cảnh cáo Owner**, **Ban Owner**; cuối cùng **Kết luận vụ**. Mở khóa nhóm làm trực tiếp, không cần vụ (ngoài phạm vi).
- **Kết quả nghiệp vụ:**
  - **Ẩn nhóm**: nhóm và mọi nội dung không hiện với ai, kể cả Owner; không có bỏ ẩn. **Khóa nhóm**: chặn đăng, bình luận, upvote, bình chọn, tham gia, mời; vẫn đọc và báo cáo được. Nhóm Bị ẩn không nhận thêm thao tác; nhóm Bị khóa vẫn ẩn được (FR-M08-18).
  - **Cảnh cáo, Ban Owner** như biến thể Tài khoản; ban Owner kéo theo chuyển Owner theo M11.
  - **Kết luận:** Owner nhận kết quả khi Có xử lý, không kèm đường khiếu nại cho ẩn, khóa nhóm; có đường khiếu nại khi Owner bị cảnh cáo hoặc ban (FR-M08-18.11, FR-M08-05.11).
- **Tài liệu căn cứ và chi tiết:** [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), [SC-M08](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [phân tích và thiết kế tĩnh](M08-04-group-report-analysis-design.md), [đặc tả triển khai](M08-04-group-report-detail.md), [phần dùng chung](../M08_common/M08-00-common-detail.md). Cảnh cáo và Ban dùng chung luồng với [biến thể Tài khoản](../M08_user-report/M08-03-user-report.md) (ngưỡng HEAVY 5 cảnh cáo, chốt 2026-12-11).

### 5.x.2. Biểu đồ lớp

Biểu đồ lớp chỉ thể hiện các thành phần cốt lõi theo từng tầng. Lớp hạ tầng dùng chung (`RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, DTO, enum) được đặc tả trong [phần dùng chung](../M08_common/M08-00-common-detail.md).

#### Phía client

Ứng dụng client dùng chung cho bốn biến thể M08, tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`): giữ `filter` và `page`; bảng vụ có nhãn người giữ và `Yêu cầu ban`; `openCase(caseId)`.
  - `ModReportCasePage` (`/mod/reports/:id`): giữ `caseId`, `currentCase`, `dialogMode`, `actionError`, `submitting`; `handleClaim()`, `openDialog(mode)`, `submitDecision(draft)`; tải lại vụ sau mọi lệnh.
  - `CaseTargetPreview`: với biến thể này hiển thị nhóm (`GroupCard`), Owner hiện tại, trạng thái kiểm duyệt của nhóm.
  - `CaseActionLog`: nhật ký các thao tác đã làm trong chính vụ này (ẩn, cảnh cáo, ban, đánh dấu yêu cầu ban…) kèm tên người làm, lý do và thời điểm, để người nhận vụ sau biết việc đã làm (chốt 2026-12-11).
  - `CaseReportsTable`, `CaseHistoryTable`: báo cáo trong vụ kèm ảnh bằng chứng, chỉ số tập trung 90 ngày; các vụ đã xử lý trước về cùng đối tượng.
  - `CaseActionPanel`: các nút theo `allowed: AllowedActions` do máy chủ tính: **Ẩn nhóm**, **Khóa nhóm**, **Cảnh cáo Owner**, **Ban Owner** hoặc **Kết luận**.
  - `CaseDecisionDialog` (`SCR-M08-04`): với thao tác nhóm có lựa chọn Ẩn/Khóa theo trạng thái hiện tại, với Cảnh cáo có danh sách Owner và người báo cáo; lý do bắt buộc; dữ liệu gom trong `DecisionDraft`.
- **Tầng gọi API (`API`):** `AdministrationApi` (`moderateCaseGroup`, `warnInCase`, `banInCase` hoặc `concludeCase`, cùng `getReportCases`, `getReportCase`, `claimCase`) qua `http: SharedApi`; `SharedApi.apiFetch` gắn token từ `authStore` và chuyển lỗi RFC 9457 thành `ApiError`.
- **Tầng dữ liệu:** `CaseRow`, `CaseView`, `MeasureResult`, `WarningResult`, `BanResult`, `ConclusionResult`.

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Phía server

Phía server (Spring Boot + JPA theo ARCH-001 v0.5) tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):** `ModReportController` (`queue`, `getCase`, `claim`, `moderateGroup`) và `ModerationWorkflowController` (`warn`, `ban`, `conclude`). Lệnh nhóm chỉ ghi `administration` và `group` nên đi thẳng vào `CaseResolutionService`, không qua workflow.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueServiceImpl`: hàng chờ, chi tiết vụ, nhận vụ; dùng `ReportTargetResolver` (người bị báo cáo là Owner nhóm), `CaseAccessPolicy`, `FalseReportMetric`.
  - `ModerationWorkflowServiceImpl`: không gắn `@Transactional`; mở giao dịch bằng `transactionTemplate`, rồi gọi các module khác (trừ điểm, thông báo, email, chuyển Owner) trong cùng giao dịch.
  - `CaseResolutionServiceImpl`: khóa `ReportCase`, kiểm đang giữ vụ trong hạn 30 phút, kiểm biện pháp hợp với loại đích, áp biện pháp, ghi nhật ký, đánh dấu yêu cầu ban.
  - `SanctionServiceImpl` và `SanctionPolicy`: cảnh cáo, ban với ngưỡng HEAVY 5 cảnh cáo, thử thách 7/10/15 ngày, giảm bậc, thời hạn ban 30 ngày → 90 ngày → vĩnh viễn.
  - Hợp đồng module khác: `GroupQueryService.findGroup` và `GroupService.applyModeration` của M11; `OwnerSuccessionService.handleOwnerUnavailable` khi ban Owner; `UserQueryService`, `AccountService` của M01; `AuditService`; `NotificationService`, `EmailQueueService` của M07.
- **Tầng truy xuất dữ liệu (`Repository`):** `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository`.
- **Tầng thực thể (`Entities`):** `ReportCase` (`claim`, `requireHeldBy`, `touch`, `markBanRequest`, `resolve`), `Report`, `ReportEvidence`, `Warning`, `Ban`, cùng `WarningStatusView` của M01.

[![Sơ đồ lớp server biến thể nhóm](diagrams/M08-04-server-classes.svg)](diagrams/M08-04-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** mọi biện pháp làm trong vụ đang giữ (BR-M08-48); chỉ Admin xử lý đối tượng là Mod, không ai chế tài Admin (BR-M08-46); báo cáo của người dùng không đổi trạng thái kiểm duyệt (FR-M08-07.10); mọi biện pháp ghi nhật ký kiểm duyệt bất biến (BR-M08-39, 40); vụ có yêu cầu ban thì chỉ kết luận Có xử lý được sau khi đã ban, Bác bỏ vẫn được (chốt 2026-12-11); đang HEAVY (từ 5 cảnh cáo) thì không cảnh cáo thêm mà thành yêu cầu ban (FR-M08-10.10, 14.11).
- **Đề xuất thiết kế:** khóa theo thứ tự `report_cases` rồi `user_warning_statuses`; `SanctionPolicy.decay`, `isAtCeiling`; đánh dấu yêu cầu ban ngay trong lệnh ẩn hoặc xét nội dung khi tác giả đang HEAVY (giả định A5).
- **Phụ thuộc chờ cập nhật:** xem [phần dùng chung](../M08_common/M08-00-common-detail.md) mục GAP và giả định, đặc biệt GAP-SC-M08-006 (người nhận kết luận khi Owner đã đổi).

### 5.x.3. Biểu đồ tuần tự

Các biểu đồ trình bày luồng chuẩn từ hàng chờ tới kết luận. Lỗi xác thực, bảo trì và làm mới token do cổng bảo mật dùng chung xử lý. Sơ đồ Cảnh cáo và Ban xem ở [biến thể Tài khoản](../M08_user-report/M08-03-user-report.md); ca kiểm tra ở [đặc tả triển khai](M08-04-group-report-detail.md).

#### Phía client

[![Từ hàng chờ đến kết luận](../M08_common/diagrams/M08-00-fe-report-journey.svg)](../M08_common/diagrams/M08-00-fe-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**


*Hàng chờ và chi tiết vụ*

1. **Mở hàng chờ:** Mod hoặc Admin vào `/mod/reports` và chọn loại đích **Nhóm**.
2. **Tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter, page)`.
3. **Ủy thác HTTP:** `AdministrationApi` gọi `SharedApi.apiFetch` với đường dẫn và tham số lọc.
4. **Gửi request:** `SharedApi` gắn token và gửi `GET /api/v1/mod/reports`.
5. **Nhận hàng chờ:** máy chủ trả `200 PageResponse` gồm các vụ Mở xếp theo điểm ưu tiên giảm dần, vụ mở trước đứng trước khi bằng điểm (BR-M08-06, 07); vụ nhắm chính người xem và vụ nhắm nội dung, tài khoản của Mod khác (khi người xem là Mod) đã bị loại (BR-M08-46).
6. **Giải mã:** `SharedApi` trả `PageResponse<CaseRow>`.
7. **Hiển thị:** `AdministrationApi` trả `rows`, `total` cho `ModReportsPage` vẽ bảng, kèm nhãn người đang giữ, nhãn `Yêu cầu ban` và nhãn `Đã áp biện pháp, chờ kết luận` cho vụ đã có biện pháp nhưng chưa đóng.
8. **Chọn vụ:** Mod/Admin bấm một vụ về nhóm.
9. **Điều hướng:** `ModReportsPage` chuyển tới `ModReportCasePage` với `caseId`.
10. **Tải chi tiết vụ:** `ModReportCasePage` gọi `getReportCase(caseId)`.
11. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path)`.
12. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/{caseId}`.
13. **Nhận chi tiết:** máy chủ trả `200 CaseView` (nhóm (`GroupCard`), Owner hiện tại, trạng thái kiểm duyệt của nhóm, các báo cáo, lịch sử vụ đã xử lý, mức cảnh cáo của Owner nhóm, `allowedActions`) hoặc `404 NOT_FOUND` nếu vụ ngoài phạm vi người xem.
14. **Giải mã:** `SharedApi` trả `CaseView` hoặc `ApiError`.
15. **Trả về trang:** `AdministrationApi` trả dữ liệu hoặc lỗi cho `ModReportCasePage`.
16. *(Ngoài phạm vi hoặc chỉ đọc)* **Hiển thị theo quyền:** `404` hiện trang không tìm thấy; vụ do người khác giữ vẫn hiện thông tin nhóm nhưng khóa các nút biện pháp.

*Nhận vụ*

17. **Nhận xử lý:** Mod/Admin bấm **Nhận xử lý** trên `CaseActionPanel`.
18. **Báo lên trang:** `CaseActionPanel` gọi `onClaim()`.
19. **Gọi API nhận vụ:** `ModReportCasePage.handleClaim()` gọi `claimCase(caseId)`.
20. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path, POST)`.
21. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/{caseId}/claim`.
22. **Nhận kết quả:** máy chủ trả `200 ClaimResult` (người giữ, hạn giữ 30 phút) hoặc `409 CASE_HELD_BY_OTHER` khi người khác vừa nhận.
23. **Giải mã:** `SharedApi` trả kết quả hoặc `ApiError`.
24. **Trả về trang:** `AdministrationApi` trả cho `ModReportCasePage`.
25. *(Tranh chấp khi nhận)* **Tải lại vụ:** `ModReportCasePage` gọi lại `getReportCase(caseId)`.
26. *(Tranh chấp khi nhận)* **Chuyển chế độ chỉ đọc:** trang nhận `CaseView` mới và hiện vụ ở chế độ chỉ đọc kèm tên người giữ.

*Áp biện pháp và kết luận*

27. **Chọn biện pháp:** Mod/Admin chọn **Ẩn nhóm**, **Khóa nhóm**, **Cảnh cáo Owner**, **Ban Owner** hoặc **Kết luận** trong các lệnh `allowedActions` cho phép.
28. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(mode)`.
29. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` với `mode`; với thao tác nhóm có lựa chọn Ẩn/Khóa theo trạng thái hiện tại, với Cảnh cáo có danh sách Owner và người báo cáo.
30. **Xác nhận:** Mod/Admin chọn giá trị cần thiết, nhập lý do bắt buộc và bấm xác nhận.
31. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
32. **Gọi API theo lệnh:** `ModReportCasePage` bật `submitting` và gọi `moderateCaseGroup`, `warnInCase`, `banInCase` hoặc `concludeCase` với `caseId`.
33. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path, POST, body)`.
34. **Gửi request:** `SharedApi` gửi `POST …/group-moderation`, `/warnings`, `/bans` hoặc `/conclude`.
35. **Nhận kết quả:** máy chủ trả `200 MeasureResult`, `201 WarningResult`, `201 BanResult` hoặc `200 ConclusionResult`, hoặc lỗi `400` (thiếu lý do), `403` (sai phân cấp vai trò), `404`, `409` (mất quyền giữ, nhóm đã bị ẩn, khóa lại nhóm đang khóa, đang có ban, `BAN_REQUIRED`).
36. **Giải mã:** `SharedApi` trả kết quả hoặc `ApiError`.
37. **Trả về trang:** `AdministrationApi` trả cho `ModReportCasePage`.
38. *(Thành công, hoặc `BAN_REQUIRED` đã đánh dấu vụ)* **Tải lại vụ:** trang gọi lại `getReportCase(caseId)` để lấy trạng thái mới.
39. **Nhận vụ mới:** `AdministrationApi` trả `CaseView` mới.
40. **Cập nhật giao diện:** trang hiển thị trạng thái kiểm duyệt mới của nhóm, biện pháp đã áp, nhãn `Yêu cầu ban` (khi có) và các nút còn được phép; sau kết luận, vụ chuyển chỉ đọc.
41. *(Lỗi)* **Hiện lỗi:** trang gọi `CaseDecisionDialog.setError(error)` để giữ hộp thoại và nội dung đã nhập, hoặc đóng hộp thoại và tải lại vụ khi lỗi là mất quyền giữ.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Nhận vụ, khóa hoặc ẩn nhóm và kết luận

[![Nhận vụ, khóa hoặc ẩn nhóm và kết luận](diagrams/M08-04-be-report-journey.svg)](diagrams/M08-04-be-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**


*Hàng chờ và chi tiết vụ*

1. **Tiếp nhận yêu cầu hàng chờ:** `ModReportController` gọi `ReportQueueServiceImpl.queue(actor, filter, page, size)`.
2. **Đọc vụ Mở:** dịch vụ gọi `ReportCaseRepository.findOpenQueueRows(GROUP)`: một truy vấn đếm báo cáo và lấy trọng số lý do nặng nhất của từng vụ.
3. **Nhận dữ liệu:** repository trả các dòng chiếu `CaseQueueRow`. Dịch vụ xác định người bị báo cáo qua `ReportTargetResolver.resolveAll`, lọc bằng `CaseAccessPolicy.canSee`, tính điểm ưu tiên `max(trọng số) + 2 × số báo cáo`, sắp xếp và cắt trang.
4. **Trả hàng chờ:** dịch vụ trả `PageResponse<CaseRow>` cho controller.
5. **Tiếp nhận yêu cầu chi tiết:** controller gọi `getCase(actor, caseId)`.
6. **Đọc vụ:** dịch vụ gọi `findDetailById(caseId)` (nạp sẵn báo cáo và ảnh bằng chứng).
7. **Nhận vụ:** repository trả `ReportCase`.
8. *(Ngoài phạm vi)* **Ẩn vụ:** vụ về nhóm do chính người xem sở hữu, hoặc nhóm có Owner là Mod khi người xem là Mod, trả `404 NOT_FOUND` để không lộ sự tồn tại (BR-M08-46).
9. **Trả chi tiết:** dịch vụ dựng `CaseView` (nhóm qua `GroupQueryService.findGroup`, Owner hiện tại, trạng thái cảnh cáo của Owner, `allowedActions.groupActions`: Bình thường → Ẩn hoặc Khóa; Bị khóa → chỉ Ẩn; Bị ẩn → không còn thao tác) và trả `200`. Nếu người mở đang giữ vụ thì mốc giữ được làm mới; vụ do người khác giữ trả `200` ở chế độ chỉ đọc.

*Nhận vụ*

10. **Tiếp nhận lệnh nhận vụ:** controller gọi `claim(actor, caseId)`.
11. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)` (`SELECT … FOR UPDATE`).
12. **Nhận vụ đã khóa:** repository trả `ReportCase` managed.
13. **Gán người giữ:** dịch vụ gọi `ReportCase.claim(actor.id, now)`: đặt `holderId` và `lastHolderActionAt`; người khác đang giữ trong hạn 30 phút thì ném `CASE_HELD_BY_OTHER`, vụ đã đóng thì `CASE_ALREADY_CONCLUDED`.
14. **Trả kết quả:** sau commit, dịch vụ trả `ClaimResult`.

*Ẩn hoặc khóa nhóm*

15. **Tiếp nhận lệnh:** `ModReportController` nhận `POST …/group-moderation` với `action` (`HIDE` hoặc `LOCK`) và lý do, gọi `CaseResolutionServiceImpl.moderateGroupInCase(...)` trong một giao dịch.
16. **Khóa vụ:** `CaseResolutionServiceImpl` gọi `findByIdForUpdate(caseId)`.
17. **Nhận vụ:** repository trả `ReportCase`.
18. **Kiểm giữ vụ:** gọi `ReportCase.requireHeldBy(actor.id, now)`: người gọi phải đang giữ vụ và chưa quá 30 phút không thao tác (BR-M08-08, 09, 48).
19. *(Đã kết luận hoặc mất quyền giữ)* **Từ chối:** `ReportCase` ném `CASE_ALREADY_CONCLUDED`, `CASE_HELD_BY_OTHER` hoặc `CONFLICT`; giao dịch rollback, không ghi gì.
20. **Đọc nhóm:** gọi `GroupQueryService.findGroup(groupId)`.
21. **Kiểm trạng thái:** nhóm Bị ẩn thì mọi thao tác bị từ chối `409` (FR-M08-18.09); khóa lại nhóm đang Bị khóa cũng `409`; nhóm Bị khóa vẫn ẩn được (FR-M08-18.08).
22. **Đổi trạng thái nhóm:** gọi `GroupService.applyModeration(groupId, HIDDEN hoặc LOCKED, actor.id, reason)`. Ẩn: nhóm và mọi nội dung không hiện với ai, không có bỏ ẩn (FR-M08-18.01–18.03). Khóa: chặn đăng bài, bình luận, upvote, bình chọn, tham gia, mời; vẫn đọc, lưu bài và báo cáo được (FR-M08-18.04–18.06).
23. **Nhận kết quả:** M11 xác nhận trạng thái mới.
24. **Ghi nhật ký:** gọi `AuditService.moderation(HIDE_GROUP hoặc LOCK_GROUP)`, hoặc `both(...)` khi người làm là Admin.
25. **Gia hạn giữ vụ:** gọi `ReportCase.touch(now)`. Lệnh không tự cảnh cáo hay ban Owner và không đóng vụ.
26. **Phản hồi:** giao dịch commit; controller trả `200 MeasureResult(HIDE_GROUP hoặc LOCK_GROUP)`.

*Kết luận*

27. **Tiếp nhận lệnh kết luận:** `ModerationWorkflowController` gọi `conclude(actor, caseId, conclusion, reason)`; lý do trống đã bị chặn `400` (FR-M08-05.09).
28. **Ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.conclude(...)`.
29. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
30. **Nhận vụ:** repository trả `ReportCase`.
31. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)` (FR-M08-05.07, 05.08). Nếu chọn **Có xử lý** mà vụ có yêu cầu ban nhưng chưa có ban (và người bị báo cáo không có ban Đang hiệu lực), dịch vụ trả `409 BAN_REQUEST_PENDING`, không ghi gì; **Bác bỏ** vẫn được (chốt 2026-12-11).
32. **Đóng vụ:** gọi `ReportCase.resolve(actor.id, conclusion, reason, now)`: đặt `RESOLVED`, kết luận, lý do, người và thời điểm kết luận, xóa người giữ; mọi báo cáo Mở trong vụ nhận kết luận của vụ (FR-M08-05.01, 05.02). Nhật ký `CONCLUDE_CASE` ghi trong cùng giao dịch.
33. **Trả kết quả:** dịch vụ trả `ConclusionOutcome` gồm người báo cáo là người dùng, Owner nhóm và tóm tắt biện pháp (nhóm bị ẩn hoặc khóa, cảnh cáo, ban của Owner).
34. **Thông báo:** workflow không gửi gì cho người báo cáo (họ chỉ nhận lời cảm ơn ngay khi gửi báo cáo; chốt 2026-12-11). Nếu kết luận **Có xử lý**, Owner nhóm nhận lý do và mức xử lý, chỉ kèm đường khiếu nại khi Owner bị cảnh cáo hoặc ban; ẩn, khóa nhóm không có đường khiếu nại (FR-M08-18.11); không lộ người báo cáo (BR-M08-13, 14). Kết luận **Bác bỏ** không gửi cho người bị báo cáo (FR-M08-05.10).
35. **Phản hồi:** giao dịch commit; controller trả `200 ConclusionResult`. M07 đẩy SSE sau commit.

<!-- sequence-steps:authored:end -->

##### 2. Ban Owner và chuyển Owner

[![Tuần tự server ban Owner](diagrams/M08-04-be-ban-owner-sequence.svg)](diagrams/M08-04-be-ban-owner-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ban:** `ModerationWorkflowController` nhận `POST …/bans` với `kind` và lý do, gọi `ModerationWorkflowServiceImpl.ban(...)`.
2. **Mở giao dịch và ủy thác:** workflow gọi `CaseResolutionServiceImpl.banInCase(...)` trong `transactionTemplate`.
3. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
4. **Nhận vụ:** repository trả `ReportCase k`.
5. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)`.
6. **Xác định người bị ban:** gọi `ReportTargetResolver.resolve(k)`.
7. **Đọc nhóm:** resolver gọi `GroupQueryService.findGroup(k.groupId)`.
8. **Nhận Owner:** M11 trả `GroupRef` có `ownerId` hiện tại.
9. **Trả người bị ban:** resolver trả `ReportSubject(subjectUserId = ownerId)`; với vụ nhóm, người bị báo cáo là Owner (BR-M08-50).
10. **Ủy thác ban:** gọi `SanctionServiceImpl.ban(actor, ownerId, k, kind, reason)`; các bước kiểm vai trò, ban chồng, đếm số lần ban và tính thời hạn như sơ đồ ban dùng chung.
11. *(Bị từ chối)* **Từ chối:** Owner là Admin, Mod ban Owner là Mod, hoặc Owner đang có ban hiệu lực → `FORBIDDEN` hoặc `CONFLICT`.
12. *(Bị từ chối)* **Rollback:** giao dịch rollback.
13. *(Bị từ chối)* **Phản hồi:** controller trả `403` hoặc `409`.
14. **Ban được tạo:** dịch vụ trả `BanOutcome(banId, ownerId)`; tài khoản Owner chuyển `BANNED`, phiên bị thu hồi.
15. **Gia hạn giữ vụ:** gọi `touch(now)`.
16. **Báo kết quả:** trả `BanOutcome` cho workflow.
17. **Thông báo:** gọi `NotificationService.notify(ownerId, BANNED, ...)` kèm đường khiếu nại.
18. **Xếp email:** gọi `EmailQueueService.enqueue(ownerId, BANNED, appealLink)` (FR-M08-14.04).
19. **Chuyển Owner:** gọi `OwnerSuccessionService.handleOwnerUnavailable(ownerId)`: M11 chuyển Owner cho Group Mod lâu năm nhất, không có thì Member vào sớm nhất, chỉ còn Owner thì xóa mềm nhóm; vẫn chạy khi nhóm đang khóa.
20. **Phản hồi:** giao dịch commit; controller trả `201 BanResult`. Vụ vẫn Mở; người nhận kết luận khi Owner đã đổi còn chờ GAP-SC-M08-006.

<!-- sequence-steps:authored:end -->
