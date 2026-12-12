<!-- [Vietnamese Doc] Report rút từ M08-03-user-report-detail.md. Thay x theo vị trí luồng trong báo cáo. -->

# 5. Thiết kế theo module

## 5.x. M08 — Xử lý báo cáo vi phạm (Biến thể Tài khoản)

- **Tác nhân:** `ACT-008` (Mod — xử lý vụ về tài khoản `USER`) và `ACT-007` (Admin — xử lý được cả vụ về tài khoản Mod, ghi thêm nhật ký Admin). Guest và User bị chặn ở guard giao diện và cổng bảo mật API. Vụ về tài khoản Admin không tồn tại vì Admin không bị báo cáo (FR-01.20).
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở **Hàng chờ báo cáo** (`SCR-M08-02`, `/mod/reports`), chọn một vụ có `targetType = USER`, mở **Chi tiết vụ** (`SCR-M08-03`, `/mod/reports/:id`), bấm **Nhận xử lý**, áp biện pháp qua hộp thoại xác nhận (`SCR-M08-04`) rồi **Kết luận vụ**. Với vụ về tài khoản, người giữ chỉ có ba biện pháp: **Cảnh cáo** (đối tượng hoặc người báo cáo ác ý), **Ban** (thời hạn leo thang) và **Ban vĩnh viễn** (BR-M08-17, BR-M08-53). Mọi biện pháp phải làm trong vụ mình đang giữ (BR-M08-48).
- **Kết quả nghiệp vụ:**
  - **Cảnh cáo** lưu `Warning`, tăng số lần cảnh cáo, tính lại mức (1–2 LIGHT, 3–4 MEDIUM, 5–6 HEAVY) và đặt lại thời gian thử thách 7/10/15 ngày, sau khi áp các lần giảm bậc đã đến hạn; người bị cảnh cáo nhận thông báo kèm đường khiếu nại. Người đang ở mức HEAVY (từ 5 cảnh cáo) không nhận cảnh cáo mới: vụ được đánh dấu **yêu cầu ban** và máy chủ trả `409 BAN_REQUIRED` (FR-M08-10.10, BR-M08-36).
  - **Ban** tạo `Ban` Đang hiệu lực với thời hạn 30 ngày, 90 ngày hoặc vĩnh viễn theo số lần đã bị ban, chuyển tài khoản sang `BANNED`, thu hồi mọi phiên, thu hồi vai trò Mod nếu có, chuyển Owner các nhóm người đó sở hữu, gửi thông báo và email kèm đường khiếu nại. Không ban chồng khi đang có ban hiệu lực.
  - **Kết luận** chỉ chọn được **Có xử lý** sau khi đã ban nếu vụ đang có yêu cầu ban; **Bác bỏ** luôn được (chốt 2026-12-11). Kết luận chuyển vụ sang `RESOLVED`; người báo cáo không nhận kết quả (chỉ nhận lời cảm ơn lúc gửi báo cáo); tài khoản bị báo cáo chỉ nhận chi tiết (lý do, mức xử lý, đường khiếu nại) khi kết luận **Có xử lý**.
- **Tài liệu căn cứ và chi tiết:** [FR-M08 v1.7](../../../../../../../docs/specs/fr/FR-M08.md) (FR-M08-02, 03, 05, 10, 14; BR-M08-17, 28–36, 46, 48, 52), [SC-M08](../../../../../../../docs/specs/scenarios/M08/SC-M08.md) (SC-M08-004, 005, 008, 010), quyết định DEC-188, DEC-189 và chốt ngưỡng HEAVY 5 lần ngày 2026-12-11, [phân tích và thiết kế tĩnh](M08-03-user-report-analysis-design.md), [đặc tả triển khai](M08-03-user-report-detail.md) và [phần dùng chung](../M08_common/M08-00-common-detail.md).

### 5.x.2. Biểu đồ lớp

Biểu đồ lớp chỉ thể hiện các thành phần cốt lõi theo từng tầng. Lớp hạ tầng dùng chung (layout, guard định tuyến, `RequestGateFilter`, `AccountGate`, `ApiExceptionHandler`, DTO và enum) được đặc tả trong [phần dùng chung](../M08_common/M08-00-common-detail.md).

#### Phía client

Ứng dụng client (React + TypeScript) dùng chung cho bốn biến thể M08, tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModReportsPage` (`/mod/reports`, `SCR-M08-02`): giữ bộ lọc `filter: QueueFilter` (loại đích) và trang `page`; hiển thị bảng vụ (`DataTable<CaseRow>`) với nhãn người giữ và nhãn `Yêu cầu ban`; `openCase(caseId)` mở chi tiết vụ.
  - `ModReportCasePage` (`/mod/reports/:id`, `SCR-M08-03`): giữ `caseId`, `currentCase: CaseView`, `dialogMode`, `actionError`, `submitting`; điều phối nhận vụ (`handleClaim()`), mở hộp thoại (`openDialog(mode)`) và gửi lệnh (`submitDecision(draft)`). Sau mỗi lệnh, kể cả lỗi `409`, trang tải lại vụ.
  - `CaseTargetPreview`: với vụ tài khoản hiển thị hồ sơ tóm tắt (`outUser: DescriptionList`) gồm tên, vai trò, trạng thái, số lần và mức cảnh cáo, hạn thử thách, tình trạng ban.
  - `CaseActionLog`: nhật ký các thao tác đã làm trong chính vụ này (ẩn, cảnh cáo, ban, đánh dấu yêu cầu ban…) kèm tên người làm, lý do và thời điểm, để người nhận vụ sau biết việc đã làm (chốt 2026-12-11).
  - `CaseReportsTable`, `CaseHistoryTable`: danh sách báo cáo trong vụ (kèm ảnh bằng chứng) và các vụ đã xử lý trước đó về cùng tài khoản.
  - `CaseActionPanel`: các nút theo `allowed: AllowedActions` do máy chủ tính; với vụ tài khoản chỉ hiện **Nhận xử lý**, **Cảnh cáo**, **Ban** và **Kết luận** (không có ẩn nội dung hay thao tác nhóm).
  - `CaseDecisionDialog` (`SCR-M08-04`): chọn người bị cảnh cáo (`inSubject`: đối tượng hoặc một người báo cáo), chọn hình thức ban (`inChoice`: leo thang hoặc vĩnh viễn) và nhập lý do bắt buộc; dữ liệu gom trong `DecisionDraft(mode, choice, userId, reason)`.
- **Tầng gọi API (`API`):**
  - `AdministrationApi`: `getReportCases`, `getReportCase`, `claimCase`, `warnInCase`, `banInCase`, `concludeCase` (và các lệnh nội dung, nhóm dùng cho biến thể khác), gọi qua `http: SharedApi`.
  - `SharedApi`: `apiFetch` gắn token từ `authStore`, giải mã JSON và chuyển lỗi RFC 9457 thành `ApiError`.
- **Tầng dữ liệu:** `CaseRow`, `CaseView` (đích, báo cáo, lịch sử, `allowedActions`, người giữ), `WarningResult`, `BanResult`, `ConclusionResult`.

[![Sơ đồ lớp client dùng chung M08](../M08_common/diagrams/M08-00-client-classes.svg)](../M08_common/diagrams/M08-00-client-classes.svg)

#### Phía server

Phía server (Spring Boot + JPA theo ARCH-001 v0.5) tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModReportController` (`/api/v1/mod/reports`): `queue`, `getCase`, `claim`; gọi `reportQueueService`.
  - `ModerationWorkflowController` (`/api/v1/mod/reports/{caseId}/…`): `warn`, `ban`, `conclude`; gọi `moderationWorkflowService`.
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `ReportQueueServiceImpl`: đọc hàng chờ, chi tiết vụ và nhận vụ. Dùng `ReportTargetResolver` (người bị báo cáo của vụ tài khoản là chính tài khoản đó), `CaseAccessPolicy` (ẩn vụ về chính người xem và vụ về Mod khác khi người xem là Mod), `FalseReportMetric` (chỉ số tập trung 90 ngày), `UserQueryService` và `BanRepository` để dựng hồ sơ.
  - `ModerationWorkflowServiceImpl`: không gắn `@Transactional`; mở giao dịch bằng `transactionTemplate` cho mỗi lệnh, rồi gửi thông báo (`NotificationService`), xếp email (`EmailQueueService`) và chuyển Owner nhóm (`OwnerSuccessionService`). Với `BAN_REQUIRED`, nó commit cờ yêu cầu ban rồi mới trả `409`.
  - `CaseResolutionServiceImpl`: khóa `ReportCase`, kiểm người gọi đang giữ vụ trong hạn 30 phút, kiểm người bị chế tài thuộc vụ, gọi `SanctionService`, ghi nhật ký kết luận qua `AuditService`.
  - `SanctionServiceImpl`: kiểm phân cấp vai trò, đọc trạng thái cảnh cáo có khóa qua `AccountService`, tính leo thang bằng `SanctionPolicy`, lưu `Warning` / `Ban`, đổi trạng thái tài khoản và ghi nhật ký.
  - `SanctionPolicy` (hằng số viết cứng theo DEC-090): `HEAVY_THRESHOLD = 5`; `levelFor(count)` (1–2 LIGHT, 3–4 MEDIUM, 5–6 HEAVY); `probationFor(level)` (7/10/15 ngày); `nextBanTerm(previousBans)` (30 ngày → 90 ngày → vĩnh viễn); `decay(count, probationEndsAt, now)` áp giảm bậc đến hạn (HEAVY → MEDIUM 4 lần → LIGHT 2 lần → 0); `isAtCeiling(count)` (`count ≥ 5`, tức đang HEAVY).
  - Hợp đồng module khác: `UserQueryService`, `AccountService` (M01: `getWarningStatusForUpdate`, `applyWarningStatus`, `changeStatus`, `changeRole`), `AuditService` (`moderation`, `both`, `admin`), `NotificationService`, `EmailQueueService` (M07), `OwnerSuccessionService` (M11).
- **Tầng truy xuất dữ liệu (`Repository`):** `ReportCaseRepository` (hàng chờ, chi tiết, khóa `findByIdForUpdate`), `ReportRepository` (người báo cáo là người dùng, số liệu báo cáo), `WarningRepository`, `BanRepository` (`existsByBannedUserIdAndStatus`, `countByBannedUserIdAndStatusIn`).
- **Tầng thực thể (`Entities`):** `ReportCase` (`claim`, `requireHeldBy`, `touch`, `markBanRequest`, `resolve`), `Report`, `ReportEvidence`, `Warning` (`issuedByStaff`, lưu `levelAfter` và `targetRole`), `Ban` (`issue`, `endsAt`), cùng `WarningStatusView` do M01 trả.

[![Sơ đồ lớp server biến thể tài khoản](diagrams/M08-03-server-classes.svg)](diagrams/M08-03-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** vụ tài khoản chỉ có cảnh cáo, ban, ban vĩnh viễn (BR-M08-17); không chế tài Admin, chỉ Admin chế tài Mod (BR-M08-46); không ban chồng (BR-M08-52); số lần đã bị ban gồm mọi ban từng hiệu lực trừ ban bị lật do khiếu nại (FR-M08-14.12); đang HEAVY (từ 5 cảnh cáo) thì không cảnh cáo thêm mà thành yêu cầu ban (FR-M08-10.10, BR-M08-36); thông báo cảnh cáo, ban luôn kèm đường khiếu nại (FR-M08-05.11); vụ có yêu cầu ban thì chỉ kết luận Có xử lý được sau khi đã ban, Bác bỏ vẫn được (chốt 2026-12-11).
- **Đề xuất thiết kế:** `SanctionPolicy.decay` và `isAtCeiling`; `AccountService.getWarningStatusForUpdate` khóa trạng thái cảnh cáo; khóa theo thứ tự cố định `report_cases` rồi `user_warning_statuses`; chỉ mục duy nhất một phần `bans(banned_user_id) where status = 'ACTIVE'` để chặn hai lệnh ban đồng thời.
- **Phụ thuộc chờ cập nhật:** `SanctionExpiryJob` có chu kỳ ghi lệch nhau trong ARCH (§5.15.2 "mỗi phút", bảng job "1 giờ"); thiết kế không phụ thuộc chu kỳ vì luôn tính lại bằng `decay`. Nhánh kết luận khi Owner nhóm đổi chờ GAP-SC-M08-006.

### 5.x.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trình bày luồng chuẩn từ hàng chờ tới kết luận. Lỗi xác thực, bảo trì và làm mới token do cổng bảo mật dùng chung xử lý, không vẽ ở đây. Các ca kiểm tra theo kịch bản nằm ở [đặc tả triển khai](M08-03-user-report-detail.md#kiểm-tra-và-quyết-định-còn-mở).

#### Phía client

[![Từ hàng chờ đến kết luận](../M08_common/diagrams/M08-00-fe-report-journey.svg)](../M08_common/diagrams/M08-00-fe-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở hàng chờ:** Mod hoặc Admin vào `/mod/reports` và chọn loại đích **Tài khoản**.
2. **Tải hàng chờ:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter, page)`.
3. **Ủy thác HTTP:** `AdministrationApi` gọi `SharedApi.apiFetch` với đường dẫn và tham số lọc.
4. **Gửi request:** `SharedApi` gắn token và gửi `GET /api/v1/mod/reports`.
5. **Nhận hàng chờ:** máy chủ trả `200 PageResponse` gồm các vụ Mở xếp theo điểm ưu tiên giảm dần, vụ mở trước đứng trước khi bằng điểm (BR-M08-06, 07); vụ về chính người xem và vụ về Mod khác (khi người xem là Mod) đã bị loại.
6. **Giải mã:** `SharedApi` trả `PageResponse<CaseRow>`.
7. **Hiển thị:** `AdministrationApi` trả `rows`, `total` cho `ModReportsPage` vẽ bảng, kèm nhãn người đang giữ, nhãn `Yêu cầu ban` và nhãn `Đã áp biện pháp, chờ kết luận` cho vụ đã có biện pháp nhưng chưa đóng.
8. **Chọn vụ:** Mod/Admin bấm một vụ về tài khoản.
9. **Điều hướng:** `ModReportsPage` chuyển tới `ModReportCasePage` với `caseId`.
10. **Tải chi tiết vụ:** `ModReportCasePage` gọi `getReportCase(caseId)`.
11. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path)`.
12. **Gửi request:** `SharedApi` gửi `GET /api/v1/mod/reports/{caseId}`.
13. **Nhận chi tiết:** máy chủ trả `200 CaseView` (hồ sơ tài khoản, số lần và mức cảnh cáo, hạn thử thách, tình trạng ban, các báo cáo, lịch sử, `allowedActions`) hoặc `404 NOT_FOUND` nếu vụ ngoài phạm vi người xem.
14. **Giải mã:** `SharedApi` trả `CaseView` hoặc `ApiError`.
15. **Trả về trang:** `AdministrationApi` trả dữ liệu hoặc lỗi cho `ModReportCasePage`.
16. *(Ngoài phạm vi hoặc chỉ đọc)* **Hiển thị theo quyền:** `404` hiện trang không tìm thấy; vụ do người khác giữ vẫn hiện hồ sơ nhưng khóa các nút biện pháp.
17. **Nhận xử lý:** Mod/Admin bấm **Nhận xử lý** trên `CaseActionPanel`.
18. **Báo lên trang:** `CaseActionPanel` gọi `onClaim()`.
19. **Gọi API nhận vụ:** `ModReportCasePage.handleClaim()` gọi `claimCase(caseId)`.
20. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path, POST)`.
21. **Gửi request:** `SharedApi` gửi `POST /api/v1/mod/reports/{caseId}/claim`.
22. **Nhận kết quả:** máy chủ trả `200 ClaimResult` (người giữ, hạn giữ) hoặc `409 CASE_HELD_BY_OTHER` khi người khác vừa nhận.
23. **Giải mã:** `SharedApi` trả kết quả hoặc `ApiError`.
24. **Trả về trang:** `AdministrationApi` trả cho `ModReportCasePage`.
25. *(Tranh chấp khi nhận)* **Tải lại vụ:** `ModReportCasePage` gọi lại `getReportCase(caseId)`.
26. *(Tranh chấp khi nhận)* **Chuyển chế độ chỉ đọc:** trang nhận `CaseView` mới và hiện vụ ở chế độ chỉ đọc kèm tên người giữ.
27. **Chọn biện pháp:** Mod/Admin chọn **Cảnh cáo**, **Ban** hoặc **Kết luận** trong các lệnh `allowedActions` cho phép.
28. **Báo lên trang:** `CaseActionPanel` gọi `onOpen(mode)`.
29. **Mở hộp thoại:** `ModReportCasePage` mở `CaseDecisionDialog` với `mode` và danh sách người có thể bị cảnh cáo (đối tượng và các người báo cáo là người dùng).
30. **Xác nhận:** Mod/Admin chọn người bị cảnh cáo hoặc hình thức ban, nhập lý do bắt buộc và bấm xác nhận.
31. **Gửi dữ liệu lên trang:** `CaseDecisionDialog` gọi `onConfirm(draft)`.
32. **Gọi API theo lệnh:** `ModReportCasePage` bật `submitting` và gọi `warnInCase`, `banInCase` hoặc `concludeCase` với `caseId`.
33. **Ủy thác HTTP:** `AdministrationApi` gọi `apiFetch(path, POST, body)`.
34. **Gửi request:** `SharedApi` gửi `POST /…/warnings`, `/bans` hoặc `/conclude`.
35. **Nhận kết quả:** máy chủ trả `201 WarningResult` / `201 BanResult` / `200 ConclusionResult`, hoặc lỗi `400` (thiếu lý do), `403` (sai phân cấp vai trò), `404`, `409` (mất quyền giữ, đang có ban, `BAN_REQUIRED`).
36. **Giải mã:** `SharedApi` trả kết quả hoặc `ApiError`.
37. **Trả về trang:** `AdministrationApi` trả cho `ModReportCasePage`.
38. *(Thành công, hoặc `BAN_REQUIRED` đã đánh dấu vụ)* **Tải lại vụ:** trang gọi lại `getReportCase(caseId)` để lấy trạng thái mới; với `BAN_REQUIRED` vụ đã có cờ yêu cầu ban.
39. **Nhận vụ mới:** `AdministrationApi` trả `CaseView` mới.
40. **Cập nhật giao diện:** trang hiển thị biện pháp đã áp, mức cảnh cáo mới, nhãn `Yêu cầu ban` (khi có) và các nút còn được phép; sau kết luận, vụ chuyển chỉ đọc.
41. *(Lỗi)* **Hiện lỗi:** trang gọi `CaseDecisionDialog.setError(error)` để giữ hộp thoại và nội dung đã nhập, hoặc đóng hộp thoại và tải lại vụ khi lỗi là mất quyền giữ.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Hàng chờ, nhận vụ, cảnh cáo tài khoản và kết luận

[![Nhận vụ, cảnh cáo tài khoản và kết luận](diagrams/M08-03-be-report-journey.svg)](diagrams/M08-03-be-report-journey.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

*Hàng chờ và chi tiết vụ*

1. **Tiếp nhận yêu cầu hàng chờ:** `ModReportController` gọi `ReportQueueServiceImpl.queue(actor, filter, page, size)`.
2. **Đọc vụ Mở:** dịch vụ gọi `ReportCaseRepository.findOpenQueueRows(USER)`: một truy vấn đếm báo cáo và lấy trọng số lý do nặng nhất của từng vụ.
3. **Nhận dữ liệu:** repository trả các dòng chiếu (`CaseQueueRow`). Dịch vụ lọc theo `CaseAccessPolicy.canSee`, tính điểm ưu tiên `max(trọng số) + 2 × số báo cáo`, sắp xếp và cắt trang.
4. **Trả hàng chờ:** dịch vụ trả `PageResponse<CaseRow>` cho controller.
5. **Tiếp nhận yêu cầu chi tiết:** controller gọi `getCase(actor, caseId)`.
6. **Đọc vụ:** dịch vụ gọi `findDetailById(caseId)` (nạp sẵn báo cáo và ảnh bằng chứng).
7. **Nhận vụ:** repository trả `ReportCase`.
8. *(Ngoài phạm vi)* **Ẩn vụ:** vụ về chính người xem, hoặc vụ về tài khoản Mod khi người xem là Mod, trả `404 NOT_FOUND` để không lộ sự tồn tại (BR-M08-46).
9. **Trả chi tiết:** dịch vụ dựng `CaseView` (hồ sơ tài khoản từ `UserQueryService`, trạng thái cảnh cáo đã áp giảm bậc, ban đang hiệu lực, `allowedActions`) và trả `200`. Vụ do người khác giữ vẫn trả `200` ở chế độ chỉ đọc.

*Nhận vụ*

10. **Tiếp nhận lệnh nhận vụ:** controller gọi `claim(actor, caseId)`.
11. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)` (`SELECT … FOR UPDATE`).
12. **Nhận vụ đã khóa:** repository trả `ReportCase` managed.
13. **Gán người giữ:** dịch vụ gọi `ReportCase.claim(actor.id, now)`: đặt `holderId` và `lastHolderActionAt`; nếu người khác đang giữ trong hạn 30 phút thì ném `CASE_HELD_BY_OTHER`.
14. **Trả kết quả:** sau commit, dịch vụ trả `ClaimResult`.

*Cảnh cáo*

15. **Tiếp nhận lệnh cảnh cáo:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.warn(actor, caseId, userId, reason)`.
16. **Mở giao dịch và ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.warnInCase(...)`.
17. **Khóa vụ:** dịch vụ gọi `findByIdForUpdate(caseId)`.
18. **Nhận vụ:** repository trả `ReportCase`.
19. **Kiểm giữ vụ:** gọi `ReportCase.requireHeldBy(actor.id, now)`: người gọi phải đang giữ vụ và chưa quá 30 phút không thao tác (BR-M08-08, 09, 48).
20. *(Đã kết luận hoặc mất quyền giữ)* **Từ chối:** `ReportCase` ném `CASE_ALREADY_CONCLUDED`, `CASE_HELD_BY_OTHER` hoặc `CONFLICT`; giao dịch rollback, không ghi gì.
21. **Ủy thác cảnh cáo:** sau khi xác nhận `userId` là người bị báo cáo hoặc một người báo cáo là người dùng, dịch vụ gọi `SanctionServiceImpl.warn(actor, userId, reason, case, kind, contentId)`.
22. **Khóa trạng thái cảnh cáo:** `SanctionServiceImpl` kiểm phân cấp vai trò rồi gọi `AccountService.getWarningStatusForUpdate(userId)` để hai lệnh cảnh cáo đồng thời không tính sai bậc.
23. **Nhận trạng thái:** M01 trả `WarningStatusView(count, level, probationEndsAt)` như đang lưu.
24. **Áp giảm bậc và kiểm trần:** gọi `sanctionPolicy.decay(count, probationEndsAt, now)` để áp các lần giảm bậc đã đến hạn (ví dụ 5/HEAVY hết thử thách → 4/MEDIUM), rồi `isAtCeiling(snap.count)`.
25. *(Đang HEAVY)* **Không cảnh cáo thêm:** dịch vụ trả `WarnOutcome.heavy()`, không ghi `Warning` (FR-M08-10.10).
26. *(Đang HEAVY)* **Đánh dấu yêu cầu ban:** người bị cảnh cáo là đối tượng của vụ nên dịch vụ gọi `ReportCase.markBanRequest()` (FR-M08-14.11).
27. *(Đang HEAVY)* **Gia hạn giữ vụ:** gọi `ReportCase.touch(now)`.
28. *(Đang HEAVY)* **Báo kết quả:** dịch vụ trả `escalatedToBanRequest` cho workflow.
29. *(Đang HEAVY)* **Commit rồi trả lỗi:** workflow commit cờ yêu cầu ban và mốc giữ, rồi ném `BAN_REQUIRED` để controller trả `409` kèm `banRequestMarked = true`.
30. *(Chưa HEAVY)* **Tạo cảnh cáo:** `SanctionServiceImpl` tính `levelAfter = levelFor(snap.count + 1)` và hạn thử thách `now + probationFor(levelAfter)`, rồi gọi `Warning.issuedByStaff(...)` lưu người ra, lý do, vụ, mức sau cảnh cáo và vai trò người bị cảnh cáo.
31. **Nhận thực thể:** trả `Warning` mới.
32. **Lưu:** gọi `WarningRepository.save(warning)`.
33. **Cập nhật trạng thái cảnh cáo:** gọi `AccountService.applyWarningStatus(userId, snap.count + 1, probationEndsAt)`; thử thách được đặt lại cả khi mức không đổi (BR-M08-29).
34. **Trả kết quả:** dịch vụ trả `WarnOutcome.issued(...)` gồm mã cảnh cáo, mức, số lần, hạn thử thách. Nhật ký `WARN` được ghi qua `AuditService` (thêm nhật ký Admin khi người làm là Admin).
35. **Gia hạn giữ vụ:** `CaseResolutionServiceImpl` gọi `ReportCase.touch(now)`.
36. **Báo kết quả:** trả `issued` cho workflow.
37. **Thông báo:** workflow gọi `NotificationService.notify(userId, WARNING_ISSUED, refs)`: thông báo trong ứng dụng kèm đường khiếu nại (FR-M08-10.03).
38. **Phản hồi:** giao dịch commit; controller trả `201 WarningResult`. M07 đẩy SSE sau commit.

*Kết luận*

39. **Tiếp nhận lệnh kết luận:** controller gọi `conclude(actor, caseId, conclusion, reason)`; lý do trống đã bị chặn `400` trước đó.
40. **Ủy thác:** workflow mở giao dịch và gọi `CaseResolutionServiceImpl.conclude(...)`.
41. **Khóa vụ:** gọi `findByIdForUpdate(caseId)`.
42. **Nhận vụ:** repository trả `ReportCase`.
43. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)` (FR-M08-05.07, 05.08). Nếu chọn **Có xử lý** mà vụ có yêu cầu ban nhưng chưa có ban (và người bị báo cáo không có ban Đang hiệu lực), dịch vụ trả `409 BAN_REQUEST_PENDING`, không ghi gì; **Bác bỏ** vẫn được (chốt 2026-12-11).
44. **Đóng vụ:** gọi `ReportCase.resolve(actor.id, conclusion, reason, now)`: đặt `RESOLVED`, kết luận, lý do, người và thời điểm kết luận, xóa người giữ. Nhật ký `CONCLUDE_CASE` được ghi trong cùng giao dịch.
45. **Trả kết quả:** dịch vụ trả `ConclusionOutcome` gồm danh sách người báo cáo là người dùng, người bị báo cáo và tóm tắt biện pháp (cảnh cáo, ban của chính tài khoản đó).
46. **Thông báo:** workflow không gửi gì cho người báo cáo (họ chỉ nhận lời cảm ơn ngay khi gửi báo cáo; chốt 2026-12-11). Nếu kết luận **Có xử lý** thì gửi tài khoản bị báo cáo lý do, mức xử lý và đường khiếu nại khi có cảnh cáo hoặc ban, không lộ thông tin người báo cáo (BR-M08-13, 14). Kết luận **Bác bỏ** không gửi cho người bị báo cáo.
47. **Phản hồi:** giao dịch commit; controller trả `200 ConclusionResult`.

<!-- sequence-steps:authored:end -->

##### 2. Ban và Ban vĩnh viễn

[![Tuần tự server ban trong vụ](../M08_common/diagrams/M08-00-be-ban-sequence.svg)](../M08_common/diagrams/M08-00-be-ban-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh ban:** `ModerationWorkflowController` nhận `POST /mod/reports/{caseId}/bans` với `kind` (`ESCALATING` hoặc `PERMANENT`) và lý do, gọi `ModerationWorkflowServiceImpl.ban(...)`.
2. **Mở giao dịch và ủy thác:** workflow mở giao dịch bằng `transactionTemplate` và gọi `CaseResolutionServiceImpl.banInCase(...)`.
3. **Khóa vụ:** gọi `ReportCaseRepository.findByIdForUpdate(caseId)`.
4. **Nhận vụ:** repository trả `ReportCase`.
5. **Kiểm giữ vụ:** gọi `requireHeldBy(actor.id, now)` (FR-M08-14.14).
6. **Xác định người bị ban:** gọi `ReportTargetResolver.resolve(k)`.
7. **Nhận người bị ban:** với vụ tài khoản, người bị ban luôn là chính tài khoản bị báo cáo (`ReportSubject.subjectUserId`).
8. **Ủy thác ban:** gọi `SanctionServiceImpl.ban(actor, userId, k, kind, reason)`.
9. **Đọc hồ sơ:** `SanctionServiceImpl` gọi `UserQueryService.findSummary(userId)` để biết vai trò hiện tại.
10. *(Admin, tự ban hoặc Mod ban Mod)* **Từ chối:** dịch vụ ném `FORBIDDEN` (FR-M08-14.09, 14.10).
11. *(Bị từ chối)* **Rollback:** lỗi đi lên workflow, giao dịch rollback.
12. *(Bị từ chối)* **Phản hồi:** controller trả `403`, không ghi gì.
13. *(Đang có ban hiệu lực)* **Kiểm ban chồng:** gọi `BanRepository.existsByBannedUserIdAndStatus(userId, ACTIVE)` trả `true`.
14. *(Đang có ban hiệu lực)* **Từ chối:** dịch vụ ném `CONFLICT` (BR-M08-52).
15. *(Đang có ban hiệu lực)* **Rollback:** giao dịch rollback.
16. *(Đang có ban hiệu lực)* **Phản hồi:** controller trả `409`; muốn chuyển sang vĩnh viễn thì phải gỡ ban trước.
17. **Đếm số lần đã bị ban:** gọi `countByBannedUserIdAndStatusIn(userId, ACTIVE, EXPIRED, LIFTED)`: tính cả ban gỡ sớm và ban vĩnh viễn, không tính ban bị lật do khiếu nại (FR-M08-14.12).
18. *(Ban leo thang)* **Tính thời hạn:** gọi `SanctionPolicy.nextBanTerm(previous)`.
19. *(Ban leo thang)* **Nhận thời hạn:** chưa từng bị ban → 30 ngày; 1 lần → 90 ngày; từ 2 lần → vĩnh viễn (BR-M08-34). Ban vĩnh viễn thủ công bỏ qua bước 18–19 (BR-M08-35).
20. **Tạo ban:** gọi `Ban.issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)` với trạng thái `ACTIVE`.
21. **Nhận thực thể:** trả `Ban` mới.
22. **Lưu:** gọi `BanRepository.save(ban)`; chỉ mục duy nhất một phần chặn hai lệnh ban cùng lúc.
23. **Khóa tài khoản:** gọi `AccountService.changeStatus(userId, BANNED, reason, ban.endsAt())`; M01 thu hồi mọi phiên (FR-M08-14.03).
24. *(Người bị ban là Mod)* **Thu hồi vai trò:** gọi `AccountService.changeRole(userId, USER)` (FR-M08-14.05).
25. *(Người bị ban là Mod)* **Ghi nhật ký quản trị:** gọi `AuditService.admin(REVOKE_MOD_ON_BAN)`.
26. **Ghi nhật ký ban:** gọi `AuditService.moderation(BAN)`, hoặc `both(...)` khi người làm là Admin.
27. **Trả kết quả:** dịch vụ trả `BanOutcome` (mã ban, hình thức, ngày hết hạn, có từng là Mod).
28. **Gia hạn giữ vụ:** `CaseResolutionServiceImpl` gọi `ReportCase.touch(now)`.
29. **Báo kết quả:** trả `BanOutcome` cho workflow.
30. **Thông báo:** workflow gọi `NotificationService.notify(userId, BANNED, refs)`: thông báo trong ứng dụng có lý do và đường khiếu nại.
31. **Xếp email:** gọi `EmailQueueService.enqueue(userId, BANNED, appealLink)` (FR-M08-14.04).
32. **Chuyển Owner nhóm:** gọi `OwnerSuccessionService.handleOwnerUnavailable(userId)` để M11 chuyển Owner các nhóm người bị ban đang sở hữu.
33. **Phản hồi:** giao dịch commit nguyên tử; controller trả `201 BanResult`. Sau commit, M01 đẩy SSE `session.revoked`, M07 đẩy thông báo và `EmailQueueJob` gửi email.

<!-- sequence-steps:authored:end -->
