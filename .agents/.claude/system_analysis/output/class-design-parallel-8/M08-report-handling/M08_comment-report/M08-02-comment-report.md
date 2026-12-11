<!-- [Vietnamese Doc] Report rút từ M08-02-comment-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. M08 — Xử lý báo cáo vi phạm (Biến thể Bình luận)

- **Tác nhân:** `ACT-008` (Mod) và `ACT-007` (Admin). Vụ về bình luận của Mod chỉ Admin xử lý; không ai xử lý vụ về bình luận của chính mình (BR-M08-46).
- **Kích hoạt và phạm vi:** Mod/Admin mở **Hàng chờ báo cáo**, chọn vụ về bình luận, mở **Chi tiết vụ**, **Nhận xử lý**, rồi áp biện pháp: **Ẩn bình luận**, **Xét bình luận do AI ẩn** (điểm quét 0,5 đến dưới 0,9), **Cảnh cáo**, **Ban**; cuối cùng **Kết luận vụ**. Với bình luận, Mod/Admin chỉ có thao tác Ẩn (BR-M08-16).
- **Kết quả nghiệp vụ:**
  - **Ẩn bình luận** chuyển sang Bị ẩn, ghi nhật ký, trừ điểm M12; tác giả đang HEAVY (từ 5 cảnh cáo) thì vụ được đánh dấu yêu cầu ban (FR-M08-06.02, FR-M08-14.11).
  - **Xét bình luận AI ẩn:** không vi phạm → hiện lại; vi phạm → giữ ẩn, ghi dấu đã xét, trừ điểm, đánh dấu yêu cầu ban nếu tác giả HEAVY (FR-M08-07.03–07.05).
  - **Cảnh cáo, Ban** như biến thể Tài khoản, cảnh cáo ghi kèm bình luận liên quan.
  - **Kết luận:** tác giả nhận chi tiết khi Có xử lý; ẩn bình luận không có đường khiếu nại, chỉ có khi vụ kèm cảnh cáo hoặc ban (FR-M08-05.11).
- **Tài liệu căn cứ và chi tiết:** [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md), [SC-M08](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [phân tích và thiết kế tĩnh](M08-02-comment-report-analysis-design.md), [đặc tả triển khai](M08-02-comment-report-detail.md), [phần dùng chung](../M08_common/M08-00-common-detail.md). Cảnh cáo và Ban dùng chung luồng với [biến thể Tài khoản](../M08_user-report/M08-03-user-report.md) (ngưỡng HEAVY 5 cảnh cáo, chốt 2026-12-11).

### 5.x.2. Biểu đồ lớp

Biểu đồ lớp chỉ thể hiện các thành phần cốt lõi theo từng tầng. Lớp hạ tầng dùng chung (`RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, DTO, enum) được đặc tả trong [phần dùng chung](../M08_common/M08-00-common-detail.md).

#### Phía client

Ứng dụng client dùng chung cho bốn biến thể M08, tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`): giữ `filter` và `page`; bảng vụ có nhãn người giữ và `Yêu cầu ban`; `openCase(caseId)`.
  - `ModReportCasePage` (`/mod/reports/:id`): giữ `caseId`, `currentCase`, `dialogMode`, `actionError`, `submitting`; `handleClaim()`, `openDialog(mode)`, `submitDecision(draft)`; tải lại vụ sau mọi lệnh.
  - `CaseTargetPreview`: với biến thể này hiển thị bình luận, nhãn “AI ẩn, chờ xét” và điểm quét nếu có.
  - `CaseActionLog`: nhật ký các thao tác đã làm trong chính vụ này (ẩn, cảnh cáo, ban, đánh dấu yêu cầu ban…) kèm tên người làm, lý do và thời điểm, để người nhận vụ sau biết việc đã làm (chốt 2026-12-11).
  - `CaseReportsTable`, `CaseHistoryTable`: báo cáo trong vụ kèm ảnh bằng chứng, chỉ số tập trung 90 ngày; các vụ đã xử lý trước về cùng đối tượng.
  - `CaseActionPanel`: các nút theo `allowed: AllowedActions` do máy chủ tính: **Ẩn bình luận**, **Xét bình luận**, **Cảnh cáo**, **Ban** hoặc **Kết luận**.
  - `CaseDecisionDialog` (`SCR-M08-04`): với Xét bình luận có lựa chọn Vi phạm/Không vi phạm, với Cảnh cáo có danh sách tác giả và người báo cáo; lý do bắt buộc; dữ liệu gom trong `DecisionDraft`.
- **Tầng gọi API (`API`):** `AdministrationApi` (`hideCaseContent`, `reviewCaseFlag`, `warnInCase`, `banInCase` hoặc `concludeCase`, cùng `getReportCases`, `getReportCase`, `claimCase`) qua `http: SharedApi`; `SharedApi.apiFetch` gắn token từ `authStore` và chuyển lỗi RFC 9457 thành `ApiError`.
- **Tầng dữ liệu:** `CaseRow`, `CaseView`, `MeasureResult`, `WarningResult`, `BanResult`, `ConclusionResult`.

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Phía server

Phía server (Spring Boot + JPA theo ARCH-001 v0.5) tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):** `ModReportController` (`queue`, `getCase`, `claim`) và `ModerationWorkflowController` (`hideContent`, `reviewFlag`, `warn`, `ban`, `conclude`).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueServiceImpl`: hàng chờ, chi tiết vụ, nhận vụ; dùng `ReportTargetResolver` (người bị báo cáo là tác giả bình luận), `CaseAccessPolicy`, `FalseReportMetric`.
  - `ModerationWorkflowServiceImpl`: không gắn `@Transactional`; mở giao dịch bằng `transactionTemplate`, rồi gọi các module khác (trừ điểm, thông báo, email, chuyển Owner) trong cùng giao dịch.
  - `CaseResolutionServiceImpl`: khóa `ReportCase`, kiểm đang giữ vụ trong hạn 30 phút, kiểm biện pháp hợp với loại đích, áp biện pháp, ghi nhật ký, đánh dấu yêu cầu ban.
  - `SanctionServiceImpl` và `SanctionPolicy`: cảnh cáo, ban với ngưỡng HEAVY 5 cảnh cáo, thử thách 7/10/15 ngày, giảm bậc, thời hạn ban 30 ngày → 90 ngày → vĩnh viễn.
  - Hợp đồng module khác: `CommentService.findComment`, `PostModerationService` (`hideCommentByModeration`, `restoreAiHiddenComment`) của M04; `PostQueryService.getForModeration` của M03; `PointsService.deductForContent` của M12; `UserQueryService`, `AccountService` của M01; `AuditService` (`findByCase` để biết bình luận đã được xét chưa); `NotificationService`, `EmailQueueService` của M07; `OwnerSuccessionService` của M11.
- **Tầng truy xuất dữ liệu (`Repository`):** `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository`.
- **Tầng thực thể (`Entities`):** `ReportCase` (`claim`, `requireHeldBy`, `touch`, `markBanRequest`, `resolve`), `Report`, `ReportEvidence`, `Warning`, `Ban`, cùng `WarningStatusView` của M01.

[![Sơ đồ lớp server biến thể bình luận](diagrams/M08-02-server-classes.svg)](diagrams/M08-02-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** mọi biện pháp làm trong vụ đang giữ (BR-M08-48); chỉ Admin xử lý đối tượng là Mod, không ai chế tài Admin (BR-M08-46); báo cáo của người dùng không đổi trạng thái kiểm duyệt (FR-M08-07.10); mọi biện pháp ghi nhật ký kiểm duyệt bất biến (BR-M08-39, 40); vụ có yêu cầu ban thì chỉ kết luận Có xử lý được sau khi đã ban, Bác bỏ vẫn được (chốt 2026-12-11); đang HEAVY (từ 5 cảnh cáo) thì không cảnh cáo thêm mà thành yêu cầu ban (FR-M08-10.10, 14.11).
- **Đề xuất thiết kế:** khóa theo thứ tự `report_cases` rồi `user_warning_statuses`; `SanctionPolicy.decay`, `isAtCeiling`; đánh dấu yêu cầu ban ngay trong lệnh ẩn hoặc xét nội dung khi tác giả đang HEAVY (giả định A5).
- **Phụ thuộc chờ cập nhật:** xem [phần dùng chung](../M08_common/M08-00-common-detail.md) mục GAP và giả định.

### 5.x.3. Biểu đồ tuần tự

Các biểu đồ trình bày luồng chuẩn từ hàng chờ tới kết luận. Lỗi xác thực, bảo trì và làm mới token do cổng bảo mật dùng chung xử lý. Sơ đồ Cảnh cáo và Ban xem ở [biến thể Tài khoản](../M08_user-report/M08-03-user-report.md); ca kiểm tra ở [đặc tả triển khai](M08-02-comment-report-detail.md).

#### Phía client

[![Từ hàng chờ đến kết luận](../M08_common/diagrams/M08-00-fe-report-journey.svg)](../M08_common/diagrams/M08-00-fe-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**


*Hàng chờ và chi tiết vụ*

1. **Mở hàng chờ:** Mod hoặc Admin vào `/mod/reports` và chọn loại đích **Bình luận**.
2. **Tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter, page)`.
3. **Ủy thác HTTP:** `AdministrationApi` gọi `SharedApi.apiFetch` với đường dẫn và tham số lọc.
4. **Gửi request:** `SharedApi` gắn token và gửi `GET /api/v1/mod/reports`.
5. **Nhận hàng chờ:** máy chủ trả `200 PageResponse` gồm các vụ Mở xếp theo điểm ưu tiên giảm dần, vụ mở trước đứng trước khi bằng điểm (BR-M08-06, 07); vụ nhắm chính người xem và vụ nhắm nội dung, tài khoản của Mod khác (khi người xem là Mod) đã bị loại (BR-M08-46).
6. **Giải mã:** `SharedApi` trả `PageResponse<CaseRow>`.
7. **Hiển thị:** `AdministrationApi` trả `rows`, `total` cho `ModReportsPage` vẽ bảng, kèm nhãn người đang giữ, nhãn `Yêu cầu ban` và nhãn `Đã áp biện pháp, chờ kết luận` cho vụ đã có biện pháp nhưng chưa đóng.
8. **Chọn vụ:** Mod/Admin bấm một vụ về bình luận.
9. **Điều hướng:** `ModReportsPage` chuyển tới `ModReportCasePage` với `caseId`.
10. **Tải chi tiết vụ:** `ModReportCasePage` gọi `getReportCase(caseId)`.
11. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path)`.
12. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/{caseId}`.
13. **Nhận chi tiết:** máy chủ trả `200 CaseView` (bình luận, nhãn “AI ẩn, chờ xét” và điểm quét nếu có, các báo cáo, lịch sử vụ đã xử lý, mức cảnh cáo của tác giả bình luận, `allowedActions`) hoặc `404 NOT_FOUND` nếu vụ ngoài phạm vi người xem.
14. **Giải mã:** `SharedApi` trả `CaseView` hoặc `ApiError`.
15. **Trả về trang:** `AdministrationApi` trả dữ liệu hoặc lỗi cho `ModReportCasePage`.
16. *(Ngoài phạm vi hoặc chỉ đọc)* **Hiển thị theo quyền:** `404` hiện trang không tìm thấy; vụ do người khác giữ vẫn hiện bình luận nhưng khóa các nút biện pháp.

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

27. **Chọn biện pháp:** Mod/Admin chọn **Ẩn bình luận**, **Xét bình luận**, **Cảnh cáo**, **Ban** hoặc **Kết luận** trong các lệnh `allowedActions` cho phép.
28. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(mode)`.
29. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` với `mode`; với Xét bình luận có lựa chọn Vi phạm/Không vi phạm, với Cảnh cáo có danh sách tác giả và người báo cáo.
30. **Xác nhận:** Mod/Admin chọn giá trị cần thiết, nhập lý do bắt buộc và bấm xác nhận.
31. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
32. **Gọi API theo lệnh:** `ModReportCasePage` bật `submitting` và gọi `hideCaseContent`, `reviewCaseFlag`, `warnInCase`, `banInCase` hoặc `concludeCase` với `caseId`.
33. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path, POST, body)`.
34. **Gửi request:** `SharedApi` gửi `POST …/content-hide`, `/flag-review`, `/warnings`, `/bans` hoặc `/conclude`.
35. **Nhận kết quả:** máy chủ trả `200 MeasureResult`, `201 WarningResult`, `201 BanResult` hoặc `200 ConclusionResult`, hoặc lỗi `400` (thiếu lý do), `403` (sai phân cấp vai trò), `404`, `409` (mất quyền giữ, bình luận đã bị ẩn, bình luận không còn chờ xét, đang có ban, `BAN_REQUIRED`).
36. **Giải mã:** `SharedApi` trả kết quả hoặc `ApiError`.
37. **Trả về trang:** `AdministrationApi` trả cho `ModReportCasePage`.
38. *(Thành công, hoặc `BAN_REQUIRED` đã đánh dấu vụ)* **Tải lại vụ:** trang gọi lại `getReportCase(caseId)` để lấy trạng thái mới.
39. **Nhận vụ mới:** `AdministrationApi` trả `CaseView` mới.
40. **Cập nhật giao diện:** trang hiển thị trạng thái kiểm duyệt mới của bình luận, biện pháp đã áp, nhãn `Yêu cầu ban` (khi có) và các nút còn được phép; sau kết luận, vụ chuyển chỉ đọc.
41. *(Lỗi)* **Hiện lỗi:** trang gọi `CaseDecisionDialog.setError(error)` để giữ hộp thoại và nội dung đã nhập, hoặc đóng hộp thoại và tải lại vụ khi lỗi là mất quyền giữ.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Nhận vụ, ẩn bình luận và kết luận

[![Nhận vụ, ẩn bình luận và kết luận](diagrams/M08-02-be-report-journey.svg)](diagrams/M08-02-be-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**


*Hàng chờ và chi tiết vụ*

1. **Tiếp nhận yêu cầu hàng chờ:** `ModReportController` gọi `ReportQueueServiceImpl.queue(actor, filter, page, size)`.
2. **Đọc vụ Mở:** dịch vụ gọi `ReportCaseRepository.findOpenQueueRows(COMMENT)`: một truy vấn đếm báo cáo và lấy trọng số lý do nặng nhất của từng vụ.
3. **Nhận dữ liệu:** repository trả các dòng chiếu `CaseQueueRow`. Dịch vụ xác định người bị báo cáo qua `ReportTargetResolver.resolveAll`, lọc bằng `CaseAccessPolicy.canSee`, tính điểm ưu tiên `max(trọng số) + 2 × số báo cáo`, sắp xếp và cắt trang.
4. **Trả hàng chờ:** dịch vụ trả `PageResponse<CaseRow>` cho controller.
5. **Tiếp nhận yêu cầu chi tiết:** controller gọi `getCase(actor, caseId)`.
6. **Đọc vụ:** dịch vụ gọi `findDetailById(caseId)` (nạp sẵn báo cáo và ảnh bằng chứng).
7. **Nhận vụ:** repository trả `ReportCase`.
8. *(Ngoài phạm vi)* **Ẩn vụ:** vụ về bình luận của chính người xem, hoặc bình luận của Mod khi người xem là Mod, trả `404 NOT_FOUND` để không lộ sự tồn tại (BR-M08-46).
9. **Trả chi tiết:** dịch vụ dựng `CaseView` (bình luận qua `PostQueryService.getForModeration`, tác giả, trạng thái chờ xét suy từ mục AI 0,5 ≤ điểm < 0,9 và nhật ký vụ, `allowedActions`: ẩn khi Bình thường, xét khi đang chờ xét) và trả `200`. Nếu người mở đang giữ vụ thì mốc giữ được làm mới; vụ do người khác giữ trả `200` ở chế độ chỉ đọc.

*Nhận vụ*

10. **Tiếp nhận lệnh nhận vụ:** controller gọi `claim(actor, caseId)`.
11. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)` (`SELECT … FOR UPDATE`).
12. **Nhận vụ đã khóa:** repository trả `ReportCase` managed.
13. **Gán người giữ:** dịch vụ gọi `ReportCase.claim(actor.id, now)`: đặt `holderId` và `lastHolderActionAt`; người khác đang giữ trong hạn 30 phút thì ném `CASE_HELD_BY_OTHER`, vụ đã đóng thì `CASE_ALREADY_CONCLUDED`.
14. **Trả kết quả:** sau commit, dịch vụ trả `ClaimResult`.

*Ẩn bình luận*

15. **Tiếp nhận lệnh ẩn:** `ModerationWorkflowController` nhận `POST …/content-hide` với lý do và gọi `ModerationWorkflowServiceImpl.hideContent(actor, caseId, reason)`.
16. **Mở giao dịch và ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.hideContentInCase(...)`.
17. **Khóa vụ:** `CaseResolutionServiceImpl` gọi `findByIdForUpdate(caseId)`.
18. **Nhận vụ:** repository trả `ReportCase`.
19. **Kiểm giữ vụ:** gọi `ReportCase.requireHeldBy(actor.id, now)`: người gọi phải đang giữ vụ và chưa quá 30 phút không thao tác (BR-M08-08, 09, 48).
20. *(Đã kết luận hoặc mất quyền giữ)* **Từ chối:** `ReportCase` ném `CASE_ALREADY_CONCLUDED`, `CASE_HELD_BY_OTHER` hoặc `CONFLICT`; giao dịch rollback, không ghi gì.
21. **Đọc bình luận:** gọi `CommentService.findComment(commentId)`.
22. **Kiểm trạng thái:** bình luận phải đang Bình thường; đã Bị ẩn thì `409 CONFLICT` (FR-M08-06.05).
23. **Ẩn bình luận:** gọi `PostModerationService.hideCommentByModeration(commentId, actor.id, reason)`; M04 đặt `mod_state = HIDDEN`, không xóa (FR-M08-06.02, BR-M08-16).
24. **Nhận kết quả:** M04 xác nhận bình luận đã ẩn.
25. **Ghi nhật ký:** gọi `AuditService.moderation(HIDE_CONTENT)`, hoặc `both(...)` khi người làm là Admin (BR-M08-39).
26. **Đọc trạng thái cảnh cáo của tác giả:** gọi `UserQueryService.getRestriction(authorId)`.
27. **Nhận trạng thái:** trả `UserRestriction`.
28. *(Tác giả đang HEAVY, từ 5 cảnh cáo)* **Đánh dấu yêu cầu ban:** gọi `ReportCase.markBanRequest()`; lệnh ẩn vẫn thành công với `banRequestMarked = true` (FR-M08-14.11, giả định A5).
29. **Gia hạn giữ vụ:** gọi `ReportCase.touch(now)`.
30. **Trả kết quả:** dịch vụ trả `ContentMeasureOutcome(COMMENT, commentId, authorId, expiresAt)`.
31. **Trừ điểm:** workflow gọi `PointsService.deductForContent(COMMENT, commentId)`: M12 trừ điểm từ upvote đang hiệu lực của bình luận.
32. **Phản hồi:** giao dịch commit nguyên tử; controller trả `200 MeasureResult(HIDE_CONTENT, HIDDEN)`.

*Kết luận*

33. **Tiếp nhận lệnh kết luận:** `ModerationWorkflowController` gọi `conclude(actor, caseId, conclusion, reason)`; lý do trống đã bị chặn `400` (FR-M08-05.09).
34. **Ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.conclude(...)`.
35. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
36. **Nhận vụ:** repository trả `ReportCase`.
37. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)` (FR-M08-05.07, 05.08). Nếu chọn **Có xử lý** mà vụ có yêu cầu ban nhưng chưa có ban (và người bị báo cáo không có ban Đang hiệu lực), dịch vụ trả `409 BAN_REQUEST_PENDING`, không ghi gì; **Bác bỏ** vẫn được (chốt 2026-12-11).
38. **Đóng vụ:** gọi `ReportCase.resolve(actor.id, conclusion, reason, now)`: đặt `RESOLVED`, kết luận, lý do, người và thời điểm kết luận, xóa người giữ; mọi báo cáo Mở trong vụ nhận kết luận của vụ (FR-M08-05.01, 05.02). Nhật ký `CONCLUDE_CASE` ghi trong cùng giao dịch.
39. **Trả kết quả:** dịch vụ trả `ConclusionOutcome` gồm người báo cáo là người dùng, tác giả bình luận và tóm tắt biện pháp (bình luận bị ẩn, cảnh cáo, ban của tác giả).
40. **Thông báo:** workflow không gửi gì cho người báo cáo (họ chỉ nhận lời cảm ơn ngay khi gửi báo cáo; chốt 2026-12-11). Nếu kết luận **Có xử lý**, tác giả bình luận nhận lý do và mức xử lý, chỉ kèm đường khiếu nại khi vụ có cảnh cáo hoặc ban; ẩn bình luận không có đường khiếu nại (FR-M08-05.11); không lộ người báo cáo (BR-M08-13, 14). Kết luận **Bác bỏ** không gửi cho người bị báo cáo (FR-M08-05.10).
41. **Phản hồi:** giao dịch commit; controller trả `200 ConclusionResult`. M07 đẩy SSE sau commit.

<!-- sequence-steps:authored:end -->

##### 2. Xét bình luận do AI ẩn

[![Tuần tự server xét bình luận AI ẩn](diagrams/M08-02-be-review-comment-sequence.svg)](diagrams/M08-02-be-review-comment-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh xét:** `ModerationWorkflowController` nhận `POST …/flag-review` với `violating` và lý do (bắt buộc khi vi phạm), gọi `reviewFlag(...)`.
2. **Mở giao dịch và ủy thác:** workflow gọi `CaseResolutionServiceImpl.reviewFlagInCase(...)` trong `transactionTemplate`.
3. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
4. **Nhận vụ:** repository trả `ReportCase k`.
5. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)`.
6. **Đọc bình luận:** gọi `CommentService.findComment(k.commentId)`.
7. **Nhận bình luận:** trả `CommentRef` kèm trạng thái kiểm duyệt.
8. **Đọc mục AI của vụ:** gọi `ReportRepository.findAiItems(caseId)`.
9. **Nhận mục AI:** trả các báo cáo do AI tạo kèm điểm quét.
10. **Đọc nhật ký vụ:** gọi `AuditService.findByCase(caseId)`.
11. **Nhận nhật ký:** dùng để biết bình luận đã được xét chưa (đã có `HIDE_CONTENT` là đã xét — giả định A1).
12. *(Không còn chờ xét)* **Từ chối:** bình luận không Bị ẩn, không có mục AI 0,5 ≤ điểm < 0,9, hoặc đã xét → `CONFLICT`, rollback (FR-M08-07.07).
13. *(Không còn chờ xét)* **Phản hồi:** controller trả `409`.
14. *(Chờ xét, không vi phạm)* **Hiện lại bình luận:** gọi `PostModerationService.restoreAiHiddenComment(commentId, actor.id)`: Bị ẩn → Bình thường (FR-M08-07.03); không trừ điểm, không ghi nhật ký.
15. *(Không vi phạm)* **Gia hạn giữ vụ:** gọi `touch(now)`.
16. *(Không vi phạm)* **Trả kết quả:** trả `ReviewOutcome(violating = false)`.
17. *(Chờ xét, vi phạm)* **Ghi nhật ký:** gọi `AuditService.moderation(HIDE_CONTENT)` hoặc `both(...)`; bình luận giữ Bị ẩn (FR-M08-07.04), dòng nhật ký là dấu đã xét.
18. *(Vi phạm)* **Đọc trạng thái cảnh cáo:** gọi `UserQueryService.getRestriction(authorId)`.
19. *(Vi phạm, tác giả đang HEAVY từ 5 cảnh cáo)* **Đánh dấu yêu cầu ban:** gọi `markBanRequest()` (FR-M08-14.11, SC-006 E5).
20. *(Vi phạm)* **Gia hạn giữ vụ:** gọi `touch(now)`.
21. *(Vi phạm)* **Trả kết quả:** trả `ReviewOutcome(violating = true, deductPoints, banRequestMarked)`.
22. *(Vi phạm)* **Trừ điểm:** workflow gọi `PointsService.deductForContent(COMMENT, commentId)`.
23. **Phản hồi:** giao dịch commit; controller trả `200 MeasureResult`. Xét không tự tăng cảnh cáo; muốn cảnh cáo thì gửi thêm lệnh `warnings` (FR-M08-07.05).

<!-- sequence-steps:authored:end -->
