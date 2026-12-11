<!-- [Vietnamese Doc] Chi tiết dùng chung của tính năng Xử lý báo cáo vi phạm (M08). Bản nháp thiết kế, chưa duyệt. -->

# M08-00 — Chi tiết dùng chung: Xử lý báo cáo vi phạm

Mod hoặc Admin mở hàng chờ báo cáo, xem một vụ, nhận giữ vụ, áp từng biện pháp phù hợp rồi kết luận **Có xử lý** hoặc **Bác bỏ**. Tài liệu này giữ danh sách luồng đã xác nhận, các giai đoạn dùng chung, hợp đồng HTTP, lỗi, giao dịch và các sơ đồ dùng lại. Mỗi biến thể có thư mục riêng với kết quả phân tích, detail và report.

**Trạng thái.** Bản nháp thiết kế. Danh sách luồng do người dùng xác nhận ngày 2026-12-04. Đầu ra chưa được phê duyệt vì US-M08 đang Chờ duyệt và SC-M08 đang Đang soạn.

| Nguồn | Phiên bản | Trạng thái |
|---|---|---|
| [FR-M08](../../../../../../../docs/specs/fr/FR-M08.md) | 1.7 (2026-10-24) | Đã chốt |
| [US-M08](../../../../../../../docs/specs/us/US-M08.md) | skill 2.3 (2026-11-24) | Chờ duyệt |
| [SC-M08](../../../../../../../docs/specs/scenarios/M08/SC-M08.md), [QA-M08](../../../../../../../docs/specs/scenarios/M08/QA-M08.md) | scenarios 1.5 (2026-11-29) | Đang soạn, 6 GAP mở |
| [ARCH-001](../../../architecture/ARCH-001-kien-truc-va-skeleton.md) | 0.5 (2026-12-05) | Chờ duyệt triển khai |
| [ADR-001](../../../adr/ADR-001-chia-module-he-thong.md), [ADR-002](../../../adr/ADR-002-four-layer-backend-modules.md) | 2026-12-01/02 | Accepted; bốn layer do stakeholder chỉ định |
| [CD-M08](../../../data-model/cd/CD-M08.md), [DB-M08](../../../data-model/db/DB-M08.md), CD-M01/M03/M04/M11 | 1.0 | Đã chốt |
| [routes.md](../../../../../../../docs/specs/design/handoff/routes.md), [screen-inventory](../../../../../../../docs/specs/design/screen-inventory.md), [flows](../../../../../../../docs/specs/design/flows.md), [UI-KIT](../../../../../../../docs/specs/design/handoff/UI-KIT.md) | 1.0 / 1.0 / 1.0 / 1.1 | Đã chốt |
| [Kế hoạch v0.5](../../../architecture/ARCH-001-v0.5-revision-plan.md) và [thay đổi DB/CD](../../../architecture/review-v0.5/downstream-changes.md) | 05/12, H4/H22/H41–44 | Hợp đồng sau thay đổi, chờ cập nhật DB/CD. |
| [UI fix brief, nhóm G3](../../../../../design/output/design-audit/UI-FIX-BRIEF-for-Claude-Desktop.md) | SCR-M08-02/03/04 | Design đang cập nhật. Các trạng thái dưới đây dùng brief đã chốt. |

## Danh sách luồng

Mọi luồng có actor chính Mod (ACT-008) hoặc Admin (ACT-007), bắt đầu khi actor mở `/mod/reports` (SC-M08-004 M1) và kết thúc khi vụ cùng mọi báo cáo Mở chuyển Đã xử lý, nhật ký và thông báo đã lưu (SC-M08-004 M6 hoặc E\*.8). Admin đi cùng đường, chỉ khác quyền.

| Luồng | Actor, điểm vào và kết quả | Điểm khác thiết kế | Phủ SC/US | Detail và report |
|---|---|---|---|---|
| Vụ bài viết | Mod/Admin, vụ `POST` → Có xử lý hoặc Bác bỏ | M03 sở hữu `Post.modState`. Ẩn bài, xét bài Bị gắn cờ. Trừ điểm M12. Bài bị ẩn có đường khiếu nại. Hiện danh tính thật của bài ẩn danh. | SC-004 M1–M6, E1–E6, E8–E10, E13, E15, E17–E26, E28–E33; SC-002, SC-003; SC-005 M, E1–E3; SC-006 M, E1, E6–E16; SC-007 M, E2–E12; SC-008; SC-010. UC-021, 003–009, 011, 014 | [Detail](../M08_post-report/M08-01-post-report-detail.md) · [Report](../M08_post-report/M08-01-post-report.md) |
| Vụ bình luận | Mod/Admin, vụ `COMMENT` → kết luận | M04 sở hữu `Comment.modState`. Ẩn bình luận, xét bình luận AI ẩn 0,5–<0,9. Không có đường khiếu nại khi chỉ ẩn bình luận. | SC-004 E7, E14, E16; SC-005 E4; SC-006 E2–E5; SC-007 E1. UC-007, 008, 009, 011 | [Detail](../M08_comment-report/M08-02-comment-report-detail.md) · [Report](../M08_comment-report/M08-02-comment-report.md) |
| Vụ tài khoản | Mod/Admin, vụ `USER` → kết luận | Chỉ Cảnh cáo, Ban, Ban vĩnh viễn (BR-17). M01 đổi BANNED và thu hồi phiên; M10 thu hồi vai trò Mod. Vụ về Mod chỉ Admin thấy. | SC-005 E6; SC-008 E6–E8, E18, E20; SC-010 M, E1–E7, E16–E18; SC-004 E17, E18. UC-009, 011 | [Detail](../M08_user-report/M08-03-user-report-detail.md) · [Report](../M08_user-report/M08-03-user-report.md) |
| Vụ nhóm | Mod/Admin, vụ `GROUP` → kết luận | M11 sở hữu `Group.modState`. Ẩn nhóm, Khóa nhóm. Người bị báo cáo là Owner. Ban Owner kéo theo chuyển Owner (GAP-SC-M08-006). Không có đường khiếu nại cho biện pháp nhóm. | SC-004 E11, E12, E27; SC-005 E5; SC-013; SC-014; SC-008 E6; SC-010 E12. UC-015, 009, 011, UC-024 | [Detail](../M08_group-report/M08-04-group-report-detail.md) · [Report](../M08_group-report/M08-04-group-report.md) |

**Ngoài phạm vi đã xác nhận.** SC-001 gửi báo cáo, SC-009 bỏ cảnh cáo AI, SC-011 gỡ ban, SC-012 xem mức cảnh cáo, SC-015 mở khóa nhóm, SC-016 nhật ký, các tác vụ nền AUT-002…005 và AUT-008. Các tác vụ này chỉ được nhắc khi tạo dữ liệu đầu vào (mục do AI tạo) cho luồng.

```text
M08-report-handling/
├── M08_common/          M08-00-common-detail.md, diagrams/
├── M08_post-report/     M08-01-post-report-{analysis-design,detail,}.md, diagrams/
├── M08_comment-report/  M08-02-comment-report-…
├── M08_user-report/     M08-03-user-report-…
└── M08_group-report/    M08-04-group-report-…
```

## Từ scenario đến thiết kế chung

### 1. Trình tự giao diện và thao tác của actor

| Bước nguồn | Từ → đến | Dữ liệu vào và kết quả thấy được |
|---|---|---|
| SC-M08-004 M1, SC-M08-002 M1–M2 | ModReportsPage (SCR-M08-02) | Chọn loại và trang. Bảng hiện đích, ưu tiên, dấu yêu cầu ban và người khác đang giữ. |
| SC-M08-002 M3–M4, SC-M08-004 E1 | Chọn dòng → ModReportCasePage (SCR-M08-03) | caseId từ dòng. Thấy nội dung theo ngữ cảnh vụ, báo cáo kèm ảnh mở lớn, lịch sử và mức cảnh cáo. Vụ được xem nhưng người khác đang giữ: đọc được hồ sơ, hiện “Đang giữ: [tên]” và vô hiệu hóa nhận/ghi. Vụ ngoài phạm vi trả 404 và mở SCR-SHARED-04. |
| SC-M08-003 M1–M2/E1, SC-M08-004 E20 | Nhận tại trang chi tiết | Khi giữ thành công, mở các thao tác được phép. Nếu quyền giữ hết hạn khi đang xem, tải lại hồ sơ rồi cho nhận lại nếu còn OPEN và chưa có người giữ. |
| SC-M08-004 M5, E6–E12, E23 | Chọn biện pháp → CaseDecisionDialog (SCR-M08-04) → quay về hồ sơ | Dialog theo lệnh và đích. Mỗi lần xác nhận là một request. Sau commit, vụ vẫn OPEN. BAN_REQUIRED đối với người bị báo cáo mở bước Ban, cần xác nhận riêng. |
| SC-M08-005 M1–M2/E1/E2 | Chọn kết luận, nhập lý do → hồ sơ đã xử lý | Gửi kết luận qua endpoint riêng. Khi đọc lại, hiện người kết luận, thời điểm, kết quả và lý do ở chế độ chỉ đọc. |

### 2. Từ lớp biên đến component và trạng thái FE

| Boundary.control | Vai trò | Page/component, nguồn và vòng đời | Callback, đầu ra |
|---|---|---|---|
| QueueView.inTargetType / inSubPage | in/sub | ModReportsPage giữ filter và page. Đổi bộ lọc đưa page về đầu. | onFilterChange/onPageChange → getReportCases → PageResponse. |
| QueueView.outSubCaseList | out/sub | DataTable nhận CaseRow[] từ response. Dấu giữ dùng heldByOther, dấu yêu cầu ban dùng banRequested. | openCase(row.id) điều hướng. |
| CaseView.outReports | out/sub | CaseReportsTable nhận reports[].evidences[]; click ảnh gán selectedEvidence, đóng xem lớn đặt về null. | openEvidence(evidence), không ghi BE. |
| CaseView.subClaim / outHold | sub/out | CaseActionPanel lấy holder và expiresAt từ CaseView. Page giữ trạng thái loading và lỗi của lệnh. | handleClaim() → refreshCase(). Nếu đang giữ bởi người khác chỉ hiển thị người giữ. |
| DecisionDialog.inChoice / inSubject / inReason | in | CaseDecisionDialog nhận mode, choices, subjects từ page, tạo DecisionDraft khi mở, hủy thì reset. | onConfirm(draft) → submitDecision. Reason thiếu hiển thị lỗi tại ô. |
| CaseView.subConclude / outResult | sub/out | Khi có quyền giữ mới bật nút; vụ đã kết luận lấy conclusion, reason, concludedBy, concludedAt từ CaseView. | concludeCase(caseId, conclusion, reason) → cập nhật hàng chờ và hồ sơ. |

### 3. Từ thao tác phân tích đến hàm BE

| Thao tác phân tích, owner | Dẫn xuất thiết kế và dữ liệu |
|---|---|
| Đọc hàng chờ và hồ sơ — HandleReportCase tổng hợp nhiều nguồn | ModReportController.queue/getCase → ReportQueueService → ReportCaseRepository. CaseAccessPolicy kiểm cả bốn đích. Sau khi kiểm ngữ cảnh, POST/COMMENT đi qua PostQueryService.getForModeration(kind,id), dùng cùng đường cho bản lưu và tác giả ẩn danh. CaseRow và CaseView đóng gói projection, quyền và actions. |
| Giữ vụ — ReportCase sở hữu holderId và thời hạn | claim lấy actor từ phiên, khóa hàng theo caseId, kiểm phạm vi/hiệu lực, gọi ReportCase.claim(actorId,now). Commit rồi trả ClaimResult; hai yêu cầu đồng thời chỉ một người giữ. |
| Áp biện pháp — thực thể đích giữ bất biến, workflow điều phối | Controller → ModerationWorkflowService → CaseResolutionService hoặc SanctionService. Khóa vụ và kiểm quyền trước lệnh. Bài/bình luận ghi qua PostModerationService, nhóm qua GroupService, tình trạng tài khoản qua AccountService. Audit và biện pháp trong cùng giao dịch. |
| Kết luận — ReportCase sở hữu status, conclusion, người/lúc kết luận | CaseResolutionService.conclude kiểm người giữ, gọi ReportCase.resolve; tạo CaseConcluded từ biện pháp đã ghi và người nhận, rồi workflow lưu thông báo theo vai trò người nhận. Nếu rollback, không phát SSE hay đóng vụ trên UI. |

### 4. Điều kiện nền tảng và dữ liệu chờ cập nhật

Trước controller, bộ lọc phiên kiểm sid còn hiệu lực, tra vai trò hiện tại từ DB theo §5.7.3. Vai trò JWT lệch DB ở /mod/** trả 403 FORBIDDEN và client refresh, không gửi lại lệnh thay đổi tự động. sid bị thu hồi trả 401 UNAUTHENTICATED. Màn hình xử lý lỗi thao tác trước: query mất phiên chuyển đăng nhập, mutation mất phiên mở hộp đăng nhập giữ draft. Chỉ lỗi toàn hệ thống chuyển AppGate.

**Chờ cập nhật DB/CD** theo downstream §1–2: Warning và Ban chụp targetRole ngay khi ra biện pháp; ban tạm truyền endsAt cho AccountService để ghi user_warning_statuses.ban_ends_at, ban vĩnh viễn truyền null. Lệnh gỡ bài lưu vai trò thật của tác giả tại lúc gỡ cho M09. Khóa duy nhất một phần chặn hai ban ACTIVE cho một người và hai vụ OPEN cùng đích, khóa báo cáo theo vụ/người báo cáo loại bản ghi AI. DB-M08 hiện có report_cases.is_ban_request tương đương cờ yêu cầu ban nên DTO xuất banRequested từ cột này.

## Hợp đồng và giai đoạn dùng chung

### 1. Điểm đặt mã

Dùng Gradle, Spring Boot 4.2.0 và package `vn.ishare` theo ARCH v0.5. Giữ bốn layer và tên lớp của ARCH-001 §5.15, §5.19.

| Module, package, layer | Lớp | Trách nhiệm |
|---|---|---|
| `vn.ishare.administration.controller.report` | `ModReportController` | Endpoint đọc hàng chờ, chi tiết, nhận vụ và lệnh một module `group-moderation`. Lấy `CurrentUser` từ JWT. |
| `vn.ishare.workflow.controller` | `ModerationWorkflowController` | Lệnh liên module của vụ: `content-hide`, `flag-review`, `warnings`, `bans`, `conclude`. |
| `vn.ishare.workflow.service.interfaces` / `.impl` | `ModerationWorkflowService` / `ModerationWorkflowServiceImpl` | Mở giao dịch bằng `TransactionTemplate`, gọi `CaseResolutionService`, điểm M12, thông báo M07, email, chuyển Owner M11. Không `@Transactional` ở phương thức điểm vào (ARCH §5.5). |
| `vn.ishare.administration.service.interfaces.report` / `.impl.report` | `ReportQueueService` / `ReportQueueServiceImpl` | Hàng chờ, chi tiết vụ, nhận giữ. `@Transactional`. |
| cùng package | `CaseResolutionService` / `CaseResolutionServiceImpl` | Khóa vụ, kiểm quyền giữ, áp biện pháp qua module sở hữu, đánh dấu yêu cầu ban, kết luận. `@Transactional` (tham gia giao dịch của workflow). |
| `vn.ishare.administration.service.interfaces.sanction` / `.impl.sanction` | `SanctionService` / `SanctionServiceImpl` | Cảnh cáo, ban theo luật mức và leo thang. |
| `vn.ishare.administration.service.report` | `ReportTargetResolver` *(đề xuất)*, `CaseAccessPolicy` *(đề xuất)*, `FalseReportMetric` | Xác định người bị báo cáo theo loại đích; luật thấy/nhận (UC-006); chỉ số tập trung. |
| `vn.ishare.administration.service.sanction` | `SanctionPolicy` | Hằng số viết cứng (DEC-090): `HEAVY_THRESHOLD = 5`, thử thách 7/10/15 ngày, ban 30/90 ngày. `levelFor(int)`, `probationFor(WarningLevel)`, `nextBanTerm(int)` (ARCH §5.15.2); `decay(int count, Instant probationEndsAt, Instant now)` và `isAtCeiling(int count)` (đề xuất, DEC-187, DEC-188). |
| `vn.ishare.administration.repository.report`, `.sanction` | `ReportCaseRepository`, `ReportRepository`, `WarningRepository`, `BanRepository` | Interface Spring Data JPA, không có lớp impl. |
| `vn.ishare.administration.entity.report`, `.sanction` | `ReportCase`, `Report`, `ReportEvidence`, `Warning`, `Ban` | Entity JPA theo DB-M08. FK xuyên module là `Long`. |
| `vn.ishare.common` | `CurrentUser`, `BusinessException`, `PageResponse`, `ClaimRules`, `AuditService`, `ModerationEntry`, `AdminEntry` | Nền dùng chung (ARCH §5.7). |
| Module khác | `PostQueryService`, `PostModerationService`, `CommentService` (post); `GroupQueryService`, `GroupService`, `OwnerSuccessionService` (group); `UserQueryService`, `AccountService` (user); `PointsService` (statistics); `NotificationService`, `EmailQueueService` (notification) | Module sở hữu đổi dữ liệu của mình. |

Client: `source/frontend/src/features/administration/` với `pages/ModReportsPage.tsx`, `pages/ModReportCasePage.tsx`, `components/CaseTargetPreview.tsx`, `CaseReportsTable.tsx`, `CaseHistoryTable.tsx`, `CaseActionPanel.tsx`, `CaseDecisionDialog.tsx`, cùng `api.ts`, `types.ts`. `api.ts` là nơi duy nhất gọi `shared/api.ts::apiFetch`.

### 2. Hợp đồng HTTP

Mọi endpoint nằm dưới `/api/v1/mod/reports` và cần vai trò MODERATOR trở lên (ARCH §5.7.3). Người không phải staff nhận `403` (FR-M08-02.04, SC-004 E30), khách nhận `401 UNAUTHENTICATED` (E31). `caseId` lấy từ path, actor từ `CurrentUser.require()`. Thành công của lệnh biện pháp làm mới mốc giữ và trả `expiresAt = lastHolderActionAt + 30 phút`.

| Method và path | Handler | Body | Thành công | Lỗi |
|---|---|---|---|---|
| `GET /mod/reports?targetType=&page=0&size=20` | `ModReportController.queue` | — | `200 PageResponse<CaseRow>` | 400 tham số sai |
| `GET /mod/reports/{caseId}` | `ModReportController.getCase` | — | `200 CaseView` | 404 `NOT_FOUND` |
| `POST /mod/reports/{caseId}/claim` | `ModReportController.claim` | — | `200 ClaimResult` | 404; 409 `CASE_ALREADY_CONCLUDED`, `CASE_HELD_BY_OTHER` |
| `POST /mod/reports/{caseId}/content-hide` | `ModerationWorkflowController.hideContent` | `{ "reason": "Quấy rối" }` | `200 MeasureResult` | 400; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT` |
| `POST /mod/reports/{caseId}/flag-review` | `ModerationWorkflowController.reviewFlag` | `{ "violating": true, "reason": "Quấy rối" }` | `200 MeasureResult` | 400; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT` |
| `POST /mod/reports/{caseId}/warnings` | `ModerationWorkflowController.warn` | `{ "userId": 81, "reason": "Quấy rối" }` | `201 WarningResult` | 400; 403 `FORBIDDEN`; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT`, `BAN_REQUIRED` |
| `POST /mod/reports/{caseId}/bans` | `ModerationWorkflowController.ban` | `{ "kind": "ESCALATING", "reason": "Tái phạm" }` | `201 BanResult` | 400; 403 `FORBIDDEN`; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT` |
| `POST /mod/reports/{caseId}/group-moderation` | `ModReportController.moderateGroup` | `{ "action": "LOCK", "reason": "Vi phạm" }` | `200 MeasureResult` | 400; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT` |
| `POST /mod/reports/{caseId}/conclude` | `ModerationWorkflowController.conclude` | `{ "conclusion": "DISMISSED", "reason": "Không đủ căn cứ vi phạm" }` | `200 ConclusionResult` | 400 `VALIDATION_FAILED`; 404; 409 `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `CONFLICT` |

Hàng chờ dùng phân trang số trang vì đây là bảng quản trị dùng `Pagination` (ARCH §6.4, handoff SCR-M08-02). ARCH §5.15.1 quy định PageResponse cho hàng chờ báo cáo.

**DTO (record cạnh controller, kiểu TypeScript tương ứng ở `types.ts`).**

| DTO | Trường |
|---|---|
| `CaseRow` | `id, targetType, targetLabel, priority, reportCount, openedAt, banRequested, hasMeasures, heldByOther, holdState (NONE, ME, OTHER), holderName?` (`hasMeasures = true` khi vụ đã có ít nhất một biện pháp: cảnh cáo, ban, ẩn nội dung, ẩn hoặc khóa nhóm; chốt 2026-12-11) |
| `CaseView` | `id, targetType, status, priority, openedAt, banRequested, hold {holderId?, holderName?, heldByMe, expiresAt?}, target: CaseTargetView, subject: SubjectView, reports: ReportView[], history: ResolvedCaseRow[], allowedActions: AllowedActions, conclusion?` |
| `CaseTargetView` | Hợp nhất theo `kind`: `POST {postId, title, body, modState, publishState, isAnonymous, authorId, archived}`; `COMMENT {commentId, postId, content, modState, pendingReview, scanScore?}`; `USER {userId, username, displayName, status, role}`; `GROUP {groupId, name, privacy, modState, ownerId}` |
| `SubjectView` | `userId, username, displayName, role, warningLevel, warningCount, probationEndsAt?, hasActiveBan` |
| `ReportView` | `id, reporter {userId, displayName}?` (rỗng với mục AI), `isAiCreated, reason, description?, evidenceUrls[], scanScore?, concentrationIndex: number \| null, reportedAt` |
| `ResolvedCaseRow` | `caseId, conclusion, conclusionReason, concludedAt, concludedByName` |
| `CaseActionRow` | `action (HIDE_CONTENT, KEEP_CONTENT, WARN, BAN, HIDE_GROUP, LOCK_GROUP, BAN_REQUEST_MARKED), actorId, actorName, actorRole, targetUserId?, targetUserName?, reason?, createdAt` (chốt 2026-12-11) |
| `AllowedActions` | `canClaim, canHideContent, canReviewFlag, warnSubjects: {userId, displayName, role: SUBJECT \| REPORTER}[], canBan, groupActions: (HIDE \| LOCK)[], canConclude, canConcludeActionTaken` (`false` khi vụ có yêu cầu ban mà chưa ban; chốt 2026-12-11) |
| `ClaimResult` | `caseId, holderId, expiresAt` |
| `MeasureResult` | `caseId, measure (HIDE_CONTENT, KEEP_CONTENT, CONFIRM_VIOLATION, HIDE_GROUP, LOCK_GROUP), targetState, banRequestMarked, expiresAt` |
| `WarningResult` | `warningId, userId, level, warningCount, probationEndsAt, expiresAt` |
| `BanResult` | `banId, userId, kind (TEMPORARY, PERMANENT), endsAt?, expiresAt` |
| `ConclusionResult` | `caseId, conclusion, concludedAt` |

Ví dụ lỗi đã commit một phần trạng thái (SC-008 E10, SC-004 E23):

```json
{
  "type": "about:blank",
  "title": "Người vi phạm đang ở mức HEAVY, cần ban",
  "status": 409,
  "code": "BAN_REQUIRED",
  "instance": "/api/v1/mod/reports/81/warnings",
  "banRequestMarked": true
}
```

**Mã lỗi `AdministrationErrorCode` (đề xuất, cài `ErrorCode` của common).**

| Mã | HTTP | Khi nào | Ghi dữ liệu |
|---|---|---|---|
| `NOT_FOUND` | 404 | Vụ không tồn tại hoặc ngoài phạm vi thấy: tự nhắm, Mod xem vụ về Mod khác (FR-02.06/09, FR-03.07/09). Không lộ sự tồn tại (ARCH §6.2). | Không |
| `CASE_ALREADY_CONCLUDED` | 409 | Vụ đã Đã xử lý (FR-03.05, FR-05.08) | Không |
| `CASE_HELD_BY_OTHER` | 409 | Người khác đang giữ hợp lệ (FR-03.02) | Không |
| `CONFLICT` | 409 | Actor không giữ hoặc đã quá 30 phút (FR-03.03, BR-48) | Không |
| `CONFLICT` | 409 | Biện pháp không hợp với loại đích, hoặc `userId` không phải người bị báo cáo hay người báo cáo của vụ (BR-17, FR-10.04) | Không |
| `CONFLICT` | 409 | FR-06.05 | Không |
| `CONFLICT` | 409 | FR-07.07 | Không |
| `FORBIDDEN` | 403 | Đích là Admin; Mod chế tài Mod; tự chế tài (FR-10.08/09, FR-14.09/10) | Không |
| `BAN_REQUIRED` | 409 | Đích đang ở mức HEAVY, tức từ 5 cảnh cáo (FR-10.10, BR-36). Khi đích là người bị báo cáo, `isBanRequest` và mốc giữ **đã commit** (FR-14.11). Khi đích là người báo cáo thì không ghi. | Có hoặc không, theo đích |
| `CONFLICT` | 409 | FR-14.13, BR-52 | Không |
| `BAN_REQUEST_PENDING` | 409 | Kết luận **Có xử lý** khi vụ có yêu cầu ban (`isBanRequest = true`) mà vụ chưa có ban và người bị báo cáo không có ban Đang hiệu lực (chốt 2026-12-11). Kết luận **Bác bỏ** vẫn được. Client giữ hộp thoại và gợi ý Ban trước. | Không |
| `CONFLICT` | 409 | FR-18.09 | Không |
| `CONFLICT` | 409 | Khóa lại nhóm đang khóa (lựa chọn triển khai) | Không |
| `VALIDATION_FAILED` | 400 | Thiếu lý do hoặc giá trị lựa chọn (FR-05.09) | Không |

### 3. Hợp đồng server dùng chung

`CurrentUser actor` là kiểu gốc của common (`id`, `role`, `isAdmin()`), được phép dùng xuyên module. `Instant now` lấy từ bean `Clock`.

| Lớp và hàm | Input | Return | Ghi chú |
|---|---|---|---|
| `ReportQueueService.queue` | `CurrentUser actor, QueueFilter filter, int page, int size` | `PageResponse<CaseRow>` | Đọc. Lọc phạm vi thấy rồi sắp xếp và cắt trang trong bộ nhớ. |
| `ReportQueueService.getCase` | `CurrentUser actor, long caseId` | `CaseView` | Ghi `touch` nếu actor đang giữ hợp lệ. |
| `ReportQueueService.claim` | `CurrentUser actor, long caseId` | `ClaimResult` | Khóa hàng vụ. |
| `CaseResolutionService.hideContentInCase` | `CurrentUser actor, long caseId, String reason` | `ContentMeasureOutcome(kind, contentId, authorId, expiresAt)` | Biến thể bài, bình luận |
| `CaseResolutionService.reviewFlagInCase` | `CurrentUser actor, long caseId, boolean violating, String reason` | `ReviewOutcome(kind, contentId, violating, deductPoints, expiresAt)` | Biến thể bài, bình luận |
| `CaseResolutionService.warnInCase` | `CurrentUser actor, long caseId, long userId, String reason` | `WarnCaseOutcome` (`issued` hoặc `escalatedToBanRequest` hoặc `rejectedHeavyReporter`) | Mọi biến thể |
| `CaseResolutionService.banInCase` | `CurrentUser actor, long caseId, BanCommandKind kind, String reason` | `BanOutcome(banId, userId, kind, endsAt, wasModerator, expiresAt)` | Mọi biến thể |
| `CaseResolutionService.moderateGroupInCase` | `CurrentUser actor, long caseId, GroupAction action, String reason` | `MeasureResult` | Biến thể nhóm |
| `CaseResolutionService.conclude` | `CurrentUser actor, long caseId, ReportConclusion conclusion, String reason` | `ConclusionOutcome(caseId, conclusion, reason, concludedAt, reporterIds, subjectId?, summary: MeasureSummary)` | Mọi biến thể |
| `SanctionService.warn` | `CurrentUser actor, long userId, String reason, ReportCase reportCase, ContentKind kind, Long contentId` | `WarnOutcome` (`issued(warningId, level, count, probationEndsAt)` hoặc `heavy()`) | Kết quả nội bộ phân biệt đã cấp cảnh cáo và cần ban. |
| `SanctionService.ban` | `CurrentUser actor, long userId, ReportCase reportCase, BanCommandKind kind, String reason` | `BanOutcome` | Xử lý nội bộ theo kind cho cả hai lệnh. |
| `ReportTargetResolver.resolve` | `ReportCase c` | `ReportSubject(targetType, targetId, subjectUserId, subjectRole, contentKind?, contentId?)` | Bài, bình luận: tác giả; tài khoản: chính người đó; nhóm: Owner hiện tại |
| `ReportTargetResolver.resolveAll` | `List<CaseQueueRow> rows` | `Map<Long, ReportSubject>` | Đọc theo lô (`findPosts`, `findSummaries`, `findGroups`) |
| `CaseAccessPolicy.canSee` | `CurrentUser actor, ReportSubject s` | `boolean` | Sai khi `s.subjectUserId == actor.id` với cả bốn loại đích (GROUP dùng Owner); hoặc `s.subjectRole == MODERATOR` và actor không phải Admin. Đích GROUP áp cùng quy tắc tự nhắm qua Owner theo H43 (§5.15.1). |
| `FalseReportMetric.concentration` | `long reporterId, ReportTargetType type, long targetId, Instant now` | `Double` (rỗng khi mẫu số 0) | BR-19, GAP-SC-M08-001 |

| Repository | Truy vấn | Tham số và kết quả | Khóa hoặc lưu |
|---|---|---|---|
| `ReportCaseRepository.findOpenQueueRows` | `@Query` JPQL trên `ReportCase` join `reports`: đếm báo cáo, `max(case reason …)` trọng số 10/5/2, đích, người giữ | `ReportTargetType type` (rỗng là mọi loại) → `List<CaseQueueRow>` | Chỉ đọc |
| `ReportCaseRepository.findDetailById` | `@EntityGraph(reports, reports.evidences)` | `long id` → `Optional<ReportCase>` | Đọc, entity managed |
| `ReportCaseRepository.findByIdForUpdate` | `@Lock(PESSIMISTIC_WRITE)` | `long id` → `Optional<ReportCase>` | Khóa hàng vụ tới hết giao dịch |
| `ReportCaseRepository.findResolvedByTarget` | `status = RESOLVED` và cùng cột đích, theo `concludedAt` giảm | `ReportTargetType type, long targetId` → `List<ReportCase>` | Đọc |
| `ReportRepository.findUserReporterIds` | `distinct reporterId` với `isAiCreated = false` | `long caseId` → `List<Long>` | Đọc |
| `ReportRepository.findAiItems` | `isAiCreated = true` | `long caseId` → `List<Report>` | Đọc |
| `ReportRepository.countDismissedByReporterAndTarget`, `countResolvedByReporter` | Join vụ, `concludedAt > now − 90 × 24 giờ` | `long reporterId, …, Instant since` → `long` | Đọc |
| `WarningRepository.save`, `findByReportCaseId` | Spring Data | `Warning` / `long caseId` → `List<Warning>` | Insert |
| `BanRepository.existsByBannedUserIdAndStatus`, `countByBannedUserIdAndStatusIn`, `save`, `findByReportCaseId` | Spring Data | — | Insert; chỉ mục duy nhất một phần `bans(banned_user_id) where status = 'ACTIVE'` đề xuất cho migration |

**Entity dùng chung (DB-M08 §6.1).**

| Entity | Trường | Hàm |
|---|---|---|
| `ReportCase` | `Long id, ReportTargetType targetType, ReportStatus status, Instant openedAt, boolean isBanRequest, Instant? lastHolderActionAt, ReportConclusion? conclusion, String? conclusionReason, Instant? concludedAt, Long? postId, commentId, reportedUserId, groupId, holderId, concludedById, List<Report> reports` | `isHeldBy(long, Instant)`, `isHeldByOther(long, Instant)`, `claim(long, Instant)`, `requireHeldBy(long, Instant)`, `touch(Instant)`, `markBanRequest()`, `resolve(long, ReportConclusion, String, Instant)`, `targetId()` |
| `Report` | `Long id, ReportReason reason, String? description, boolean isAiCreated, Double? scanScore, Instant reportedAt, ReportCase reportCase, Long? reporterId, List<ReportEvidence> evidences` | Không đổi sau khi gửi (FR-01.18). Trạng thái, kết luận đọc từ vụ (DB-M08 §5.1). |
| `ReportEvidence` | `Long id, String image, Report report` | — |
| `Warning` | `Long id, String reason, Instant issuedAt, boolean isIssuedByAi, WarningStatus status, WarningLevel levelAfter, Role targetRole, ReportCase? reportCase, Long warnedUserId, Long? issuedById, Long? postId, Long? commentId` | `static issuedByStaff(long actorId, long userId, String reason, ReportCase c, ContentKind kind, Long contentId, WarningLevel levelAfter, Role targetRole, Instant now)` |
| `Ban` | `Long id, BanKind kind, Integer? duration, Instant startedAt, String reason, BanStatus status, Role targetRole, ReportCase reportCase, Long bannedUserId, Long bannedById` | `static issue(BanKind kind, Integer durationDays, String reason, ReportCase c, long userId, long actorId, Role targetRole, Instant now)`, `endsAt()` |

`ModerationLog` thuộc `common` (ARCH §5.7.7); `UserWarningStatus` thuộc `user` (ARCH §9 #2) và chỉ đổi qua `AccountService.applyWarningStatus`.

### 4. Giai đoạn theo thứ tự hành trình

#### S1. Hàng chờ — SC-M08-002 M1–M2, FR-M08-02

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModReportController.queue` | `queue(actor, new QueueFilter(targetType), page, size)` | Kiểm `size ≤ 50` | — |
| 2 `ReportQueueServiceImpl.queue` (`@Transactional(readOnly = true)`) | `reportCaseRepository.findOpenQueueRows(filter.targetType())` | `status = OPEN` | `List<CaseQueueRow>` |
| 3 | `reportTargetResolver.resolveAll(rows)` | Đọc người bị báo cáo theo lô | `Map<caseId, ReportSubject>` |
| 3b | `measuredCaseIds = warningRepository.findCaseIdsHavingWarning(caseIds) ∪ banRepository.findCaseIdsHavingBan(caseIds) ∪ auditService.findCaseIdsHavingContentOrGroupMeasure(caseIds)` | Đọc theo lô: cảnh cáo và ban thuộc `administration`; ẩn nội dung, ẩn hoặc khóa nhóm lấy từ nhật ký vụ qua `AuditService` (không truy vấn bảng của module khác). Gán `hasMeasures` cho từng dòng. Không đổi thứ tự hàng chờ (BR-06, BR-07). (Chốt 2026-12-11.) | `Set<Long>` |
| 4 | Lọc `caseAccessPolicy.canSee(actor, subject)`; tính `priority = maxWeight + 2 × reportCount` (BR-06); sắp `priority` giảm, `openedAt` tăng (BR-07); `holdState` theo `ClaimRules.isExpired(lastHolderActionAt, now)` | Vụ quá 30 phút được hiện là chưa ai giữ (AUT-001) | `PageResponse<CaseRow>` → `200` |

Phương án đọc: tải theo lô các projection OPEN, kiểm quyền trên chủ đối tượng, rồi mới tính total và phân trang. Repository chỉ đọc. Việc thay đổi bản ghi thuộc service của module sở hữu (§5.6).

#### S2. Chi tiết vụ — SC-M08-002 M3–M4, SC-004 M4, E1; FR-M08-04, FR-M08-03.08

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModReportController.getCase` | `getCase(actor, caseId)` | — | — |
| 2 `ReportQueueServiceImpl.getCase` (`@Transactional`) | `reportCaseRepository.findDetailById(caseId)` | Không có → `NOT_FOUND` | `ReportCase k` managed |
| 3 | `reportTargetResolver.resolve(k)` rồi `caseAccessPolicy.canSee(actor, s)` | Sai → `NOT_FOUND`, không ghi | `ReportSubject s` |
| 4 | Dựng `CaseTargetView` qua dịch vụ sở hữu đích (xem detail biến thể), gồm bản lưu của nội dung đã xóa hoặc tự ẩn trong ngữ cảnh vụ (BR-15) | Bài ẩn danh hoặc tác giả DEACTIVATED hiện danh tính thật (FR-04.06) | — |
| 5 | `userQueryService.findSummaries(reporterIds)`; với mỗi reporter người dùng `falseReportMetric.concentration(reporterId, k.targetType, k.targetId(), now)` | Mẫu số 0 → `null` (GAP-SC-M08-001); mục AI hiện “Hệ thống (AI)” (FR-04.09) | `List<ReportView>` |
| 6 | `reportCaseRepository.findResolvedByTarget(k.targetType, k.targetId())`; `userQueryService.getRestriction(s.subjectUserId)` | Lịch sử (FR-04.03), mức cảnh cáo (FR-04.05) | — |
| 6b | `auditService.findByCase(caseId)`; `userQueryService.findSummaries(actorIds ∪ targetUserIds)` | Nhật ký các thao tác đã làm trong **chính vụ này** (ẩn, xét, cảnh cáo, ban, ẩn/khóa nhóm, đánh dấu yêu cầu ban) kèm **tên người làm**, người bị tác động, lý do, thời điểm; sắp theo thời gian. Mọi Mod/Admin xem được vụ đều thấy, để người nhận vụ sau biết việc đã làm. Ngoại lệ của BR-M08-41, FR-M08-17.04 (chốt 2026-12-11, AC-M08-ACTIONLOG). | `List<CaseActionRow>` |
| 7 | Nếu `k.isHeldBy(actor.id, now)` thì `k.touch(now)` | `lastHolderActionAt = now` (FR-03.08). Người khác xem không đổi mốc. | Flush khi commit |
| 8 | Tính `AllowedActions` theo loại đích, trạng thái giữ và trạng thái đích | — | `CaseView` → `200` |

#### S3. Nhận giữ và tự nhả — SC-M08-003, SC-004 M3, E2, E3, E20; FR-M08-03, AUT-M08-001

| Thứ tự và owner | Lời gọi và dữ liệu đọc | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModReportController.claim` | `claim(actor, caseId)` | — | — |
| 2 `ReportQueueServiceImpl.claim` (`@Transactional`) | `reportCaseRepository.findByIdForUpdate(caseId)` | Không có → `NOT_FOUND` | Hàng vụ bị khóa |
| 3 | `resolve` và `canSee` | Sai → `NOT_FOUND` | — |
| 4 | `k.claim(actor.id, now)` | `status = RESOLVED` → `CASE_ALREADY_CONCLUDED`; `isHeldByOther` → `CASE_HELD_BY_OTHER`; còn lại `holderId = actor.id`, `lastHolderActionAt = now` | Rollback khi lỗi, không ghi |
| 5 | Commit; không ghi nhật ký nhận (FR-16.07) | Chính actor đang giữ: gọi lại vẫn `200`, chỉ làm mới mốc | `ClaimResult(caseId, holderId, now + 30 phút)` → `200` |

Không có job nhả. `ClaimRules.isExpired(lastHolderActionAt, now)` đúng khi `lastHolderActionAt ≤ now − 30 phút`; khi đó vụ được coi như chưa ai giữ ở hàng chờ, ở chi tiết và khi nhận (ARCH §5.7.8). `holderId` cũ giữ nguyên cho tới lần nhận sau. Hai Mod nhận cùng lúc được tuần tự hóa bằng khóa hàng: người sau nhận `CASE_HELD_BY_OTHER`.

#### S4. Guard chung của mọi lệnh biện pháp và kết luận — UC-M08-006

Trong giao dịch, `CaseResolutionServiceImpl` gọi `reportCaseRepository.findByIdForUpdate(caseId)`, kiểm `canSee`, rồi `k.requireHeldBy(actor.id, now)`:

- `status = RESOLVED` → `CASE_ALREADY_CONCLUDED`.
- Người khác đang giữ hợp lệ → CASE_HELD_BY_OTHER. Chưa nhận hoặc ClaimRules.isExpired(...) → CONFLICT (SC-004 E19, E20). Biện pháp đã áp trước đó giữ nguyên.
- Mọi lỗi phát hiện trước khi đổi dữ liệu làm rollback, không có bản ghi nào.
- Thành công: lệnh gọi `k.touch(now)` ở cuối để làm mới mốc giữ (BR-09).

#### S5. Cảnh cáo trong vụ — SC-M08-008, SC-004 E8, E23, E24; FR-M08-10, FR-M08-14.11

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.warn` | `@Valid WarnRequest(userId, reason)` → `moderationWorkflowService.warn(actor, caseId, userId, reason)` | `reason` trống → `400` | — |
| 2 `ModerationWorkflowServiceImpl.warn` | `transactionTemplate.execute(...)` | Mở giao dịch | — |
| 3 `CaseResolutionServiceImpl.warnInCase` | S4; `s = reportTargetResolver.resolve(k)`; `reporterIds = reportRepository.findUserReporterIds(caseId)` | `userId ∉ {s.subjectUserId} ∪ reporterIds` → `CONFLICT`. Nội dung liên quan: bài hoặc bình luận khi `userId = s.subjectUserId` và đích là nội dung, còn lại rỗng. | — |
| 4 `SanctionServiceImpl.warn` | `userQueryService.findSummary(userId)` | Admin, tự cảnh cáo, hoặc Mod cảnh cáo Mod → `FORBIDDEN` | — |
| 5 | `view = accountService.getWarningStatusForUpdate(userId)` *(đề xuất)*; `snap = sanctionPolicy.decay(view.count, view.probationEndsAt, now)` | Áp các lần giảm bậc đã đến hạn trước khi tính (BR-30, DEC-188), vì `SanctionExpiryJob` có thể chưa chạy: HEAVY → MEDIUM 4 lần → LIGHT 2 lần → 0, mỗi bậc bắt đầu thử thách mới lúc giảm. `sanctionPolicy.isAtCeiling(snap.count)` (`snap.count ≥ 5`, tức đang HEAVY — FR-10.10, BR-36, SC-004 E23; chốt 2026-12-11) → trả `WarnOutcome.heavy()`, không ghi. Vì chặn từ 5 lần nên số lần thực tế tối đa là 5. | — |
| 6 | `levelAfter = sanctionPolicy.levelFor(snap.count + 1)`; `probationEndsAt = now + probationFor(levelAfter)`; `Warning.issuedByStaff(actor.id, userId, reason, k, kind, contentId, levelAfter, target.role, now)`; `warningRepository.save(w)` | `status = ACTIVE`, `isIssuedByAi = false` | Insert `warnings` |
| 7 | `accountService.applyWarningStatus(userId, snap.count + 1, probationEndsAt)` | Đặt lại thử thách cả khi mức không đổi (BR-29) | Update `user_warning_statuses` |
| 8 | `auditService.moderation(entry)` hoặc `both(entry, adminEntry)` khi actor là Admin | `WARN`, actor, `targetUser`, case, lý do | Insert `moderation_logs` |
| 9 `CaseResolutionServiceImpl` | Nhánh HEAVY: nếu `userId = s.subjectUserId` thì `k.markBanRequest()`, `k.touch(now)` → `escalatedToBanRequest`; nếu là người báo cáo → `rejectedHeavyReporter` không ghi. Nhánh thường: `k.touch(now)` → `issued` | FR-14.11 chỉ đánh dấu vụ của nội dung vi phạm | — |
| 10 `ModerationWorkflowServiceImpl` | `issued`: `notificationService.notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))` (app, có đường khiếu nại, FR-10.03) | — | Commit |
| 11 | Sau commit: `escalatedToBanRequest` hoặc `rejectedHeavyReporter` → ném `BusinessException(BAN_REQUIRED).with("banRequestMarked", …)` | Cờ yêu cầu ban đã commit, trả non-2xx | `409`; `issued` → `201 WarningResult` |

#### S6. Ban và Ban vĩnh viễn trong vụ — SC-M08-010, SC-004 E9, E10, E25; FR-M08-14

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.ban` | `@Valid BanRequest(kind, reason)` → `moderationWorkflowService.ban(actor, caseId, kind, reason)` | — | — |
| 2 `CaseResolutionServiceImpl.banInCase` | S4; `s = resolve(k)` | Chủ thể ban luôn là người bị báo cáo của vụ (FR-14.01). Người báo cáo ác ý chỉ bị cảnh cáo (FR-10.04, lựa chọn thiết kế). | — |
| 3 `SanctionServiceImpl.ban` | `userQueryService.findSummary(userId)` | Admin, tự ban, Mod ban Mod → `FORBIDDEN` | — |
| 4 | `banRepository.existsByBannedUserIdAndStatus(userId, ACTIVE)` | Có → `CONFLICT` (BR-52) | — |
| 5 | `previous = banRepository.countByBannedUserIdAndStatusIn(userId, [ACTIVE, EXPIRED, LIFTED])`; `ESCALATING` → `sanctionPolicy.nextBanTerm(previous)` (0 → 30 ngày, 1 → 90 ngày, ≥ 2 → vĩnh viễn); `PERMANENT` → vĩnh viễn (BR-34, BR-35) | Không tính `OVERTURNED` | — |
| 6 | `Ban.issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)`; `banRepository.save(b)` | `status = ACTIVE` | Insert `bans` |
| 7 | `accountService.changeStatus(userId, BANNED, reason, ban.endsAt())` | M01 thu hồi mọi phiên (ARCH §5.8) | Update `users` |
| 8 | Nếu vai trò là MODERATOR: `accountService.changeRole(userId, USER)`; `auditService.admin(AdminEntry REVOKE_MOD_ON_BAN)` | FR-14.05, DEC-189; chỉ Admin ban được Mod nên luôn có nhật ký Admin (ARCH §5.15.2) | Update `users`, insert `admin_logs` |
| 9 | `auditService.moderation` hoặc `both` | `BAN` | Insert `moderation_logs` (và `admin_logs` khi actor là Admin) |
| 10 `CaseResolutionServiceImpl` | `k.touch(now)` | — | `BanOutcome` |
| 11 `ModerationWorkflowServiceImpl` | `notificationService.notify(userId, BANNED, NotificationRefs.ban(banId))`; `emailQueueService.enqueue(userId, BANNED, appealLink)`; `ownerSuccessionService.handleOwnerUnavailable(userId)` | App và email có đường khiếu nại (FR-14.04). Nếu người bị ban là Owner nhóm nào, M11 chuyển Owner (ARCH §8.6). | Commit → `201 BanResult` |
| 12 Sau commit | M01 đẩy SSE `session.revoked`, M07 đẩy SSE thông báo; `EmailQueueJob` gửi email | Best effort | — |

Một chỉ mục duy nhất một phần trên `bans(banned_user_id) where status = 'ACTIVE'` (đề xuất migration) chặn hai lệnh ban cùng lúc. Vi phạm ràng buộc được ánh xạ thành `CONFLICT`.

#### S7. Kết luận vụ — SC-M08-005, SC-004 M5–M6, E4, E5, E15, E26; FR-M08-05, FR-M08-16.01

| Thứ tự và owner | Lời gọi | Điều kiện và gán | Kết quả |
|---|---|---|---|
| 1 `ModerationWorkflowController.conclude` | `@Valid ConcludeRequest(conclusion, reason)` | `reason` trống → `400 VALIDATION_FAILED`, vụ vẫn Mở (E4) | — |
| 2 `ModerationWorkflowServiceImpl.conclude` | `transactionTemplate.execute(...)` | — | — |
| 3 `CaseResolutionServiceImpl.conclude` | S4; `s = resolve(k)`; `reporterIds = reportRepository.findUserReporterIds(caseId)` | Nếu Owner đổi, xem GAP-SC-M08-006. Chưa có hợp đồng xác định người nhận trong nhánh này. | — |
| 3b | `bans = banRepository.findByReportCaseId(caseId)`; `hasActiveBan = banRepository.existsByBannedUserIdAndStatus(s.subjectUserId, ACTIVE)` | Nếu `conclusion = ACTION_TAKEN` và `k.isBanRequest` và `bans` rỗng và `!hasActiveBan` → `BusinessException(BAN_REQUEST_PENDING)`, rollback, vụ vẫn Mở. Đã có ban Đang hiệu lực từ vụ khác thì cho qua, vì không ban chồng được (BR-52). `DISMISSED` luôn được (chốt 2026-12-11). | — |
| 4 | `summary = MeasureSummary.of(warningRepository.findByReportCaseId(caseId), banRepository.findByReportCaseId(caseId), auditService.findByCase(caseId), s.subjectUserId)` | Chỉ tính cảnh cáo, ban của người bị báo cáo; `appealable` khi có cảnh cáo, ban hoặc bài bị ẩn (FR-05.11) | — |
| 5 | `k.resolve(actor.id, conclusion, reason, now)` | `status = RESOLVED`, `conclusion`, `conclusionReason`, `concludedById`, `concludedAt = now`; xóa `holderId`, `lastHolderActionAt`. Báo cáo đọc kết luận qua vụ (FR-05.02, DB-M08 §5.1). | Update `report_cases` |
| 6 | `auditService.moderation` hoặc `both` | `CONCLUDE_CASE`, case, lý do | Insert `moderation_logs` |
| 7 `ModerationWorkflowServiceImpl` | Không gửi gì cho người báo cáo | Người báo cáo chỉ nhận lời cảm ơn ngay khi gửi báo cáo thành công, không nhận kết quả xử lý vì kết quả có thể đổi (khiếu nại lật biện pháp). Thay FR-M08-05.04, BR-M08-12 (chốt 2026-12-11). | — |
| 8 | `ACTION_TAKEN` và có `s.subjectUserId`: `notify(subjectUserId, REPORT_RESULT_SUBJECT, NotificationRefs.caseOutcome(caseId, reason, summary))` | Lý do kết luận, mức xử lý, đường khiếu nại khi `appealable`; không danh tính, lý do, mô tả, ảnh của người báo cáo (BR-13, BR-14). `DISMISSED`: không gửi (FR-05.10). | Insert `notifications` |
| 9 | Commit | Mọi ghi bắt buộc cùng giao dịch, lỗi thì rollback toàn lệnh | `200 ConclusionResult` |

GAP-SC-M08-005 (đã xác nhận): kết luận Bác bỏ sau khi đã áp biện pháp vẫn được nhận, không rollback biện pháp. Thông báo theo kết luận đã chọn, nên người bị báo cáo không nhận chi tiết kết quả của vụ. Thông báo riêng của cảnh cáo, ban đã gửi lúc áp vẫn giữ.

### 5. Giao dịch, đồng thời và sau commit

- Phương thức điểm vào của `ModerationWorkflowServiceImpl` không có `@Transactional`. Chúng dùng `TransactionTemplate.execute` để gói lệnh của `administration`, điểm M12, thông báo đã lưu, hàng email và chuyển Owner trong một giao dịch (ARCH §5.5). `CaseResolutionServiceImpl` có `@Transactional` mặc định và tham gia giao dịch đó.
- Thứ tự khóa cố định: hàng `report_cases` trước, rồi `user_warning_statuses` (cảnh cáo) để tránh deadlock.
- Từ chối trước khi đổi dữ liệu ném `BusinessException` trong giao dịch, nên rollback toàn bộ. Nhánh HEAVY trả kết quả trong giao dịch, commit, rồi workflow mới ném lỗi `409`.
- Sau commit: SSE thông báo do `NotificationService` đẩy, `session.revoked` do `SessionService` đẩy, email do `EmailQueueJob` gửi từ hàng đã lưu. Mất SSE không ảnh hưởng dữ liệu; client tải lại khi kết nối lại.
- Gửi lặp: claim của chính người giữ là idempotent. Lệnh ẩn lặp trả `CONFLICT`, ban lặp trả `CONFLICT`, kết luận lặp trả `CASE_ALREADY_CONCLUDED` (E5). Cảnh cáo lặp tạo cảnh cáo mới theo nghiệp vụ, client khóa nút trong lúc gửi.

### 6. GAP và giả định triển khai

| Mã | Giả định hoặc xử lý | Căn cứ | Ảnh hưởng |
|---|---|---|---|
| GAP-SC-M08-001 | `concentrationIndex = null`, UI hiện “Chưa có dữ liệu” | CD-M08 §2.1 `Report.concentrationIndex` không có khi chưa có báo cáo đã xử lý | S2 |
| GAP-SC-M08-004 | H43 chốt ẩn vụ về nhóm do chính staff sở hữu. Áp cùng luật cho hàng chờ, claim, detail và lệnh ghi. | SC-M08 mục 7 | S1–S4 biến thể nhóm |
| GAP-SC-M08-005 | Không chặn, không rollback; thông báo theo kết luận đã chọn | Người dùng xác nhận 2026-12-04 | S7 |
| GAP-SC-M08-006 | Owner ổn định trong đường chính. Sau khi M11 chuyển Owner hoặc xóa mềm nhóm, danh tính người bị xử lý và người nhận kết luận cần hợp đồng M08–M11 trước khi triển khai nhánh kết luận đó. | SC-M08 mục 7 | Biến thể nhóm |
| Giả định A1 | Bình luận “đang chờ xét” = `modState = HIDDEN`, vụ có mục AI `0,5 ≤ scanScore < 0,9`, và nhật ký vụ chưa có `HIDE_CONTENT` cho bình luận đó. Xét vi phạm thì ghi `HIDE_CONTENT` làm dấu. | Người dùng xác nhận 2026-12-04; CD-M04 không có trạng thái riêng | Biến thể bình luận |
| Giả định A2 | Người báo cáo ác ý chỉ bị cảnh cáo trong vụ, không bị ban qua vụ | FR-10.04 chỉ nêu cảnh cáo | S5, S6 |
| Giả định A3 | Cảnh cáo người báo cáo đang HEAVY bị từ chối mà không đánh dấu yêu cầu ban | FR-14.11 chỉ đánh dấu vụ của nội dung vi phạm | S5 |
| Giả định A4 | “Giữ bài Bị gắn cờ” và “bình luận không vi phạm” không ghi nhật ký | BR-39 không liệt kê | Biến thể bài, bình luận |
| Giả định A6 | Giảm bậc khi hết thử thách: `SanctionExpiryJob.expireProbations()` (ARCH §5.15.2) ghi định kỳ; lúc đọc (`UserQueryService.getRestriction`) và lúc ra cảnh cáo (`SanctionPolicy.decay`) vẫn tính lại theo mốc thời gian nên không phụ thuộc độ trễ job. ARCH ghi chu kỳ job lệch nhau ("mỗi phút" ở §5.15.2, "1 giờ" ở bảng job) | DEC-188, BR-30 | S2, S5 |
| Quyết định 2026-12-11 (thông báo) | (1) Người báo cáo chỉ nhận lời cảm ơn khi gửi báo cáo, không nhận kết quả xử lý. (2) Ẩn bài (kể cả xét bài Bị gắn cờ là vi phạm) báo tác giả ngay `POST_HIDDEN` kèm lý do và đường khiếu nại, để hạn khiếu nại 30 ngày (BR-M09-04) không trôi khi vụ chưa kết luận. Cảnh cáo, ban vẫn báo ngay như cũ | Thay FR-M08-05.04, BR-M08-12; bổ sung BR-M08-13 | S5–S7, biến thể bài |
| Giả định A5 | Khi người giữ xác định nội dung vi phạm (ẩn nội dung, hoặc xét với `violating = true`) mà tác giả đang HEAVY, vụ được đánh dấu yêu cầu ban trong cùng giao dịch và lệnh vẫn thành công (`banRequestMarked = true`) | FR-14.11, BR-36, SC-006 E5.4 nêu cho nội dung trung bình; áp cùng cách cho ẩn trực tiếp | Biến thể bài, bình luận |

## Sơ đồ phân tích dùng chung

Một sơ đồ phân tích cho cả bốn biến thể vì cùng ba lớp biên và một lớp điều khiển. Ghi chú trên lớp điều khiển chỉ thao tác thuộc biến thể nào. Mỗi biến thể liệt kê thao tác riêng trong tài liệu phân tích của mình.

```mermaid
classDiagram
    direction LR
    class QueueView {
        <<boundary>>
        inTargetType
        inSubPage
        outSubCaseList
        outHoldAndBanRequest
    }
    class CaseView {
        <<boundary>>
        outCaseInfo
        outTarget
        outReports
        outHistory
        outSubjectLevel
        outHold
        subClaim
        inOutSubMeasures
        subConclude
        outResult
    }
    class DecisionDialog {
        <<boundary>>
        inChoice
        inSubject
        inReason
        subConfirm
        subCancel
        outError
    }
    class HandleReportCase {
        <<control>>
        listCases(filter: QueueFilter, page: int)
        viewCase(caseId: long)
        claimCase(caseId: long)
        hideContent(caseId: long, reason: String)
        reviewFlaggedContent(caseId: long, violating: boolean, reason: String)
        warnPerson(caseId: long, userId: long, reason: String)
        banPerson(caseId: long, kind: BanKind, reason: String)
        moderateGroup(caseId: long, action: GroupAction, reason: String)
        concludeCase(caseId: long, conclusion: ReportConclusion, reason: String)
    }
    class ReportCase {
        targetType
        status
        holder
        lastHolderActionAt
        isBanRequest
        conclusion
        conclusionReason
        concludedAt
    }
    class Report {
        reporter
        reason
        description
        isAiCreated
        scanScore
    }
    class ReportEvidence {
        image
    }
    class Warning {
        -Role targetRole
        reason
        levelAfter
        status
    }
    class Ban {
        -Role targetRole
        kind
        duration
        status
    }
    class UserWarningStatus {
        warningCount
        probationEndsAt
    }
    class ModerationLog {
        actionType
        reason
        createdAt
    }
    class Post {
        modState
    }
    class Comment {
        modState
    }
    class User {
        role
        status
    }
    class Group {
        modState
        owner
    }
    note for HandleReportCase "hideContent, reviewFlaggedContent: POST, COMMENT<br/>moderateGroup: GROUP<br/>còn lại: mọi biến thể"
    QueueView ..> HandleReportCase
    QueueView ..> CaseView : opensCase
    CaseView ..> HandleReportCase
    CaseView ..> DecisionDialog : opensDialog
    DecisionDialog ..> HandleReportCase
    HandleReportCase ..> ReportCase
    ReportCase "1" o-- "1..*" Report
    Report "1" o-- "0..3" ReportEvidence
    ReportCase "0..*" --> "0..1" Post : target
    ReportCase "0..*" --> "0..1" Comment : target
    ReportCase "0..*" --> "0..1" User : target
    ReportCase "0..*" --> "0..1" Group : target
    Warning "0..*" --> "0..1" ReportCase
    Ban "0..*" --> "1" ReportCase
    ModerationLog "0..*" --> "0..1" ReportCase
    User "1" -- "1" UserWarningStatus
    Warning "0..*" --> "1" User : warnedUser
    Ban "0..*" --> "1" User : bannedUser
```

![Sơ đồ lớp phân tích dùng chung M08](diagrams/M08-00-analysis-classes.svg)

Mỗi vụ trỏ đúng một đích phù hợp `targetType` (R-M08-04 đến R-M08-07). `Ban` luôn có vụ (DB-M08 `bans.report_case_id` không rỗng); `Warning` có thể không có vụ khi do AI ra.

## Sơ đồ phía client

### Lớp client dùng chung

Dùng chung cho bốn biến thể. `in` là phần nhập, `out` là phần hiển thị, `sub` là thao tác gửi. Thuộc tính còn lại là props, cache và state nội bộ. `?` là giá trị có thể vắng.

```mermaid
classDiagram
    direction LR
    class ModReportsPage {
        <<page>>
        -FilterBar inSubFilterBar
        -Select~ReportTargetType~ inTargetType
        -DataTable~CaseRow~ outSubCaseTable
        -StatusLabel outHoldState
        -StatusLabel outBanRequest
        -StatusLabel outAwaitingConclusion
        -Pagination inSubPagination
        -QueueFilter filter
        -number page
        -PageResponse~CaseRow~? queueData
        +onFilterChange(filter: QueueFilter) void
        +onPageChange(page: number) void
        +openCase(caseId: number) void
    }
    class ModReportCasePage {
        <<page>>
        -DescriptionList outCaseSummary
        -StatusLabel outHold
        -InlineAlert outActionResult
        -number caseId
        -CaseView? currentCase
        -DialogMode? dialogMode
        -ApiError? actionError
        -boolean submitting
        +handleClaim() void
        +openDialog(mode: DialogMode) void
        +submitDecision(draft: DecisionDraft) void
    }
    class CaseTargetPreview {
        <<component>>
        -PostCard? outPost
        -Comment? outComment
        -DescriptionList? outUser
        -GroupCard? outGroup
        -CaseTargetView target
    }
    class CaseReportsTable {
        <<component>>
        -DataTable~ReportView~ outReports
        -ReportEvidence? selectedEvidence
        +openEvidence(evidence: ReportEvidence) void
        +closeEvidence() void
        -ReportView[] reports
    }
    class CaseActionLog {
        <<component>>
        -DataTable~CaseActionRow~ outActions
        -CaseActionRow[] actions
    }
    class CaseHistoryTable {
        <<component>>
        -DataTable~ResolvedCaseRow~ outHistory
        -ResolvedCaseRow[] history
    }
    class CaseActionPanel {
        <<component>>
        -Button subClaim
        -Button subHideContent
        -Button subReviewFlag
        -Button subWarn
        -Button subBan
        -Button subGroupAction
        -Button subConclude
        -AllowedActions allowed
        -boolean heldByMe
        -boolean disabled
        +onClaim() void
        +onOpen(mode: DialogMode) void
    }
    class CaseDecisionDialog {
        <<component>>
        -Radio~string~ inChoice
        -Radio~number~ inSubject
        -TextArea inReason
        -Button subConfirm
        -Button subCancel
        -InlineAlert outError
        -DialogMode mode
        -SubjectOption[] subjects
        -DecisionDraft draft
        -FieldError[] errors
        +onConfirm(draft: DecisionDraft) void
        +onCancel() void
    }
    class DecisionDraft {
        +DialogMode mode
        +string? choice
        +number? userId
        +string reason
    }
    class AdministrationApi {
        <<module>>
        -http: SharedApi
        +getReportCases(filter: QueueFilter, page: number) PageResponse~CaseRow~
        +getReportCase(caseId: number) CaseView
        +claimCase(caseId: number) ClaimResult
        +hideCaseContent(caseId: number, reason: string) MeasureResult
        +reviewCaseFlag(caseId: number, violating: boolean, reason: string) MeasureResult
        +warnInCase(caseId: number, userId: number, reason: string) WarningResult
        +banInCase(caseId: number, kind: BanCommandKind, reason: string) BanResult
        +moderateCaseGroup(caseId: number, action: GroupAction, reason: string) MeasureResult
        +concludeCase(caseId: number, conclusion: ReportConclusion, reason: string) ConclusionResult
    }
    class SharedApi {
        <<module>>
        +API_BASE: string
        -authStore: AuthStore
        +apiFetch(path: string, options?: RequestOptions) T
    }
    ModReportsPage ..> ModReportCasePage : navigatesToCase
    ModReportCasePage *-- CaseTargetPreview
    ModReportCasePage *-- CaseReportsTable
    ModReportCasePage *-- CaseHistoryTable
    ModReportCasePage *-- CaseActionLog
    ModReportCasePage *-- CaseActionPanel
    ModReportCasePage *-- CaseDecisionDialog
    CaseDecisionDialog *-- DecisionDraft
    ModReportsPage ..> AdministrationApi
    ModReportCasePage ..> AdministrationApi
    AdministrationApi ..> SharedApi
```

![Sơ đồ lớp client dùng chung M08](diagrams/M08-00-client-classes.svg)

| Owner | Thuộc tính ẩn | Khởi tạo | Cập nhật và nơi dùng |
|---|---|---|---|
| `ModReportsPage` | `filter: QueueFilter`, `page: number` | `{targetType: null}`, `0` | Đổi lọc đặt `page = 0`. Cả hai vào query key `['administration', 'reportCases', filter, page]`. |
| `ModReportCasePage` | `caseId: number` | Parse `:id` của route | Route đổi thì đổi query key `['administration', 'reportCase', caseId]`. |
| `ModReportCasePage` | `currentCase: CaseView?` | Từ `useReportCase(caseId)` | Invalidate sau mọi lệnh và sau lỗi 409. Dựng mọi thành phần con. |
| `ModReportCasePage` | `dialogMode: DialogMode?` | `null` | `CaseActionPanel.onOpen(mode)` đặt; thành công hoặc hủy đặt `null`. Giá trị: `HIDE_CONTENT`, `REVIEW_FLAG`, `WARN`, `BAN`, `GROUP`, `CONCLUDE`. |
| `ModReportCasePage` | `submitting: boolean`, `actionError: ApiError?` | `false`, `null` | Đặt trước request, gỡ trong `finally`. Truyền `disabled` cho `CaseActionPanel` và lỗi cho hộp thoại. |
| `CaseDecisionDialog` | `draft: DecisionDraft` | Mới khi mở: `reason = ''`, `choice` mặc định theo `mode`, `userId` là người bị báo cáo nếu có | Radio và TextArea cập nhật. Xác nhận khả dụng khi `reason` không trống và có `choice` bắt buộc. Gửi bản sao qua `onConfirm`. |
| `CaseDecisionDialog` | `subjects: SubjectOption[]` | Từ `currentCase.allowedActions.warnSubjects` | Chỉ hiện khi `mode = WARN`. |

### Client: hàng chờ, mở vụ và nhận xử lý

```mermaid
sequenceDiagram
    autonumber
    actor A as Mod/Admin
    participant L as ModReportsPage
    participant P as ModReportCasePage
    participant B as CaseActionPanel
    participant F as AdministrationApi
    participant H as SharedApi
    participant S as Server
    A->>L: Mở /mod/reports
    L->>F: getReportCases(filter, page)
    F->>H: apiFetch('/mod/reports', query)
    H->>S: GET /api/v1/mod/reports
    S-->>H: 200 PageResponse(CaseRow)
    H-->>F: PageResponse of CaseRow
    F-->>L: setQueueData(rows, page, total)
    A->>L: Chọn một vụ
    L->>P: Điều hướng /mod/reports/:id
    P->>F: getReportCase(caseId)
    F->>H: apiFetch('/mod/reports/' + caseId)
    H->>S: GET /api/v1/mod/reports/{caseId}
    alt 200
        S-->>H: CaseView
        H-->>F: CaseView
        F-->>P: CaseView
        Note over P: Dựng đích, báo cáo, lịch sử, mức cảnh cáo, nút theo allowedActions
    else 404 NOT_FOUND
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: SCR-SHARED-04 (not-found)
    end
    break Detail ngoài phạm vi, đã kết luận hoặc người khác đang giữ
        P->>P: renderNotFoundOrReadOnly(view), khóa thao tác ghi
    end
    A->>B: Nhấn Nhận xử lý
    B->>P: onClaim()
    P->>F: claimCase(caseId)
    F->>H: apiFetch(path, POST)
    H->>S: POST /api/v1/mod/reports/{caseId}/claim
    alt 200
        S-->>H: ClaimResult
        H-->>F: ClaimResult
        F-->>P: ClaimResult
        Note over P: Invalidate vụ và hàng chờ, hiện người giữ và expiresAt
    else 409 CASE_HELD_BY_OTHER
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: InlineAlert người khác đang giữ, tải lại vụ
    else 409 CASE_ALREADY_CONCLUDED
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: Tải lại vụ ở chế độ chỉ xem
    end
```

![Tuần tự client mở vụ và nhận xử lý](diagrams/M08-00-fe-open-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModReportsPage` — `Mở /mod/reports`
2. `ModReportsPage` → `AdministrationApi` — `getReportCases(filter, page)`
3. `AdministrationApi` → `SharedApi` — `apiFetch('/mod/reports', query)`
4. `SharedApi` → `Server` — `GET /api/v1/mod/reports`
5. `Server` → `SharedApi` — `200 PageResponse(CaseRow)`
6. `SharedApi` → `AdministrationApi` — `PageResponse of CaseRow`
7. `AdministrationApi` → `ModReportsPage` — `setQueueData(rows, page, total)`
8. `Mod/Admin` → `ModReportsPage` — `Chọn một vụ`
9. `ModReportsPage` → `ModReportCasePage` — `Điều hướng /mod/reports/:id`
10. `ModReportCasePage` → `AdministrationApi` — `getReportCase(caseId)`
11. `AdministrationApi` → `SharedApi` — `apiFetch('/mod/reports/' + caseId)`
12. `SharedApi` → `Server` — `GET /api/v1/mod/reports/{caseId}`
13. `Server` → `SharedApi` — `CaseView` · Nhánh `200`
14. `SharedApi` → `AdministrationApi` — `CaseView`
15. `AdministrationApi` → `ModReportCasePage` — `CaseView`
   - Ngữ cảnh: `Dựng đích, báo cáo, lịch sử, mức cảnh cáo, nút theo allowedActions`
16. `Server` → `SharedApi` — `ApiError` · Nhánh `404 NOT_FOUND`
17. `SharedApi` → `AdministrationApi` — `ApiError`
18. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `SCR-SHARED-04 (not-found)`
19. `ModReportCasePage` → `ModReportCasePage` — `renderNotFoundOrReadOnly(view), khóa thao tác ghi` · Nhánh `Detail ngoài phạm vi, đã kết luận hoặc người khác đang giữ`
20. `Mod/Admin` → `CaseActionPanel` — `Nhấn Nhận xử lý`
21. `CaseActionPanel` → `ModReportCasePage` — `onClaim()`
22. `ModReportCasePage` → `AdministrationApi` — `claimCase(caseId)`
23. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST)`
24. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/claim`
25. `Server` → `SharedApi` — `ClaimResult` · Nhánh `200`
26. `SharedApi` → `AdministrationApi` — `ClaimResult`
27. `AdministrationApi` → `ModReportCasePage` — `ClaimResult`
   - Ngữ cảnh: `Invalidate vụ và hàng chờ, hiện người giữ và expiresAt`
28. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_HELD_BY_OTHER`
29. `SharedApi` → `AdministrationApi` — `ApiError`
30. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `InlineAlert người khác đang giữ, tải lại vụ`
31. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_ALREADY_CONCLUDED`
32. `SharedApi` → `AdministrationApi` — `ApiError`
33. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ ở chế độ chỉ xem`

<!-- sequence-steps:end -->

### Client: áp một biện pháp

Dùng cho ẩn nội dung, xét nội dung gắn cờ, cảnh cáo, ban và ẩn/khóa nhóm. Biến thể chỉ đổi `mode`, hàm `api.ts` và đường dẫn.

```mermaid
sequenceDiagram
    autonumber
    actor A as Mod/Admin
    participant B as CaseActionPanel
    participant P as ModReportCasePage
    participant D as CaseDecisionDialog
    participant F as AdministrationApi
    participant H as SharedApi
    participant S as Server
    A->>B: Chọn biện pháp
    B->>P: onOpen(mode)
    P->>D: Mở với mode, subjects
    A->>D: Chọn lựa chọn, người nhận, nhập lý do
    A->>D: Nhấn Xác nhận
    D->>P: onConfirm(draft)
    Note over P: submitting = true, khóa CaseActionPanel
    P->>F: hàm theo mode (caseId, draft)
    F->>H: apiFetch(path, POST, body)
    H->>S: POST /api/v1/mod/reports/{caseId}/(measure)
    alt 200 hoặc 201
        S-->>H: Kết quả biện pháp và expiresAt
        H-->>F: Kết quả biện pháp và expiresAt
        F-->>P: Kết quả biện pháp và expiresAt
        Note over P: Đóng hộp thoại, InlineAlert thành công, invalidate vụ
    else 400 VALIDATION_FAILED
        S-->>H: errors[]
        H-->>F: ApiError
        F-->>P: ApiError
        P-->>D: setError(error)
        Note over D: Giữ draft, hiện lỗi dưới ô
    else 409 CONFLICT
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: Đóng hộp thoại, tải lại vụ, hiện nút Nhận xử lý
    else 409 BAN_REQUIRED
        S-->>H: ApiError banRequestMarked
        H-->>F: ApiError banRequestMarked
        F-->>P: ApiError banRequestMarked
        Note over P: Đóng hộp cảnh cáo, tải lại vụ, mở bước Ban cho subject khi banRequestMarked=true
    else 409 hoặc 403 lỗi khác của biện pháp
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        P-->>D: setError(error)
        Note over D: Giữ hộp thoại, hiện lỗi theo code, tải lại vụ
    end
    Note over P: submitting = false
```

![Tuần tự client áp một biện pháp](diagrams/M08-00-fe-measure-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Chọn biện pháp`
2. `CaseActionPanel` → `ModReportCasePage` — `onOpen(mode)`
3. `ModReportCasePage` → `CaseDecisionDialog` — `Mở với mode, subjects`
4. `Mod/Admin` → `CaseDecisionDialog` — `Chọn lựa chọn, người nhận, nhập lý do`
5. `Mod/Admin` → `CaseDecisionDialog` — `Nhấn Xác nhận`
6. `CaseDecisionDialog` → `ModReportCasePage` — `onConfirm(draft)`
7. `ModReportCasePage` → `AdministrationApi` — `hàm theo mode (caseId, draft)`
   - Ngữ cảnh: `submitting = true, khóa CaseActionPanel`
8. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST, body)`
9. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/(measure)`
10. `Server` → `SharedApi` — `Kết quả biện pháp và expiresAt` · Nhánh `200 hoặc 201`
11. `SharedApi` → `AdministrationApi` — `Kết quả biện pháp và expiresAt`
12. `AdministrationApi` → `ModReportCasePage` — `Kết quả biện pháp và expiresAt`
   - Ngữ cảnh: `Đóng hộp thoại, InlineAlert thành công, invalidate vụ`
13. `Server` → `SharedApi` — `errors[]` · Nhánh `400 VALIDATION_FAILED`
14. `SharedApi` → `AdministrationApi` — `ApiError`
15. `AdministrationApi` → `ModReportCasePage` — `ApiError`
16. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ draft, hiện lỗi dưới ô`
17. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CONFLICT`
18. `SharedApi` → `AdministrationApi` — `ApiError`
19. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Đóng hộp thoại, tải lại vụ, hiện nút Nhận xử lý`
20. `Server` → `SharedApi` — `ApiError banRequestMarked` · Nhánh `409 BAN_REQUIRED`
21. `SharedApi` → `AdministrationApi` — `ApiError banRequestMarked`
22. `AdministrationApi` → `ModReportCasePage` — `ApiError banRequestMarked`
   - Ngữ cảnh: `Đóng hộp cảnh cáo, tải lại vụ, mở bước Ban cho subject khi banRequestMarked=true`
23. `Server` → `SharedApi` — `ApiError` · Nhánh `409 hoặc 403 lỗi khác của biện pháp`
24. `SharedApi` → `AdministrationApi` — `ApiError`
25. `AdministrationApi` → `ModReportCasePage` — `ApiError`
26. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ hộp thoại, hiện lỗi theo code, tải lại vụ`
   - Ngữ cảnh kết thúc: `submitting = false`

<!-- sequence-steps:end -->

### Client: kết luận vụ

```mermaid
sequenceDiagram
    autonumber
    actor A as Mod/Admin
    participant B as CaseActionPanel
    participant P as ModReportCasePage
    participant D as CaseDecisionDialog
    participant F as AdministrationApi
    participant H as SharedApi
    participant S as Server
    A->>B: Nhấn Kết luận
    B->>P: onOpen(CONCLUDE)
    P->>D: Mở hộp thoại kết luận
    Note over D: Có xử lý bị tắt khi allowedActions.canConcludeActionTaken = false
    A->>D: Chọn Có xử lý hoặc Bác bỏ, nhập lý do
    D->>P: onConfirm(draft)
    P->>F: concludeCase(caseId, choice, reason)
    F->>H: apiFetch(path, POST, body)
    H->>S: POST /api/v1/mod/reports/{caseId}/conclude
    alt 200
        S-->>H: ConclusionResult
        H-->>F: ConclusionResult
        F-->>P: ConclusionResult
        Note over P: Invalidate vụ và hàng chờ, toast đã kết luận, về /mod/reports
    else 400 VALIDATION_FAILED
        S-->>H: errors[]
        H-->>F: ApiError
        F-->>P: ApiError
        P-->>D: setError(error)
        Note over D: Hiện lỗi thiếu lý do, vụ vẫn Mở
    else 409 CONFLICT
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: Tải lại vụ, hiện nút Nhận xử lý
    else 409 BAN_REQUEST_PENDING
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        P-->>D: setError(error)
        Note over D: Giữ hộp thoại và lý do, gợi ý Ban trước hoặc chọn Bác bỏ
    else 409 CASE_ALREADY_CONCLUDED
        S-->>H: ApiError
        H-->>F: ApiError
        F-->>P: ApiError
        Note over P: Tải lại vụ ở chế độ chỉ xem
    end
```

![Tuần tự client kết luận vụ](diagrams/M08-00-fe-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Nhấn Kết luận`
2. `CaseActionPanel` → `ModReportCasePage` — `onOpen(CONCLUDE)`
3. `ModReportCasePage` → `CaseDecisionDialog` — `Mở hộp thoại kết luận`
4. `Mod/Admin` → `CaseDecisionDialog` — `Chọn Có xử lý hoặc Bác bỏ, nhập lý do`
   - Ngữ cảnh: `Có xử lý bị tắt khi allowedActions.canConcludeActionTaken = false`
5. `CaseDecisionDialog` → `ModReportCasePage` — `onConfirm(draft)`
6. `ModReportCasePage` → `AdministrationApi` — `concludeCase(caseId, choice, reason)`
7. `AdministrationApi` → `SharedApi` — `apiFetch(path, POST, body)`
8. `SharedApi` → `Server` — `POST /api/v1/mod/reports/{caseId}/conclude`
9. `Server` → `SharedApi` — `ConclusionResult` · Nhánh `200`
10. `SharedApi` → `AdministrationApi` — `ConclusionResult`
11. `AdministrationApi` → `ModReportCasePage` — `ConclusionResult`
   - Ngữ cảnh: `Invalidate vụ và hàng chờ, toast đã kết luận, về /mod/reports`
12. `Server` → `SharedApi` — `errors[]` · Nhánh `400 VALIDATION_FAILED`
13. `SharedApi` → `AdministrationApi` — `ApiError`
14. `AdministrationApi` → `ModReportCasePage` — `ApiError`
15. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Hiện lỗi thiếu lý do, vụ vẫn Mở`
16. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CONFLICT`
17. `SharedApi` → `AdministrationApi` — `ApiError`
18. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ, hiện nút Nhận xử lý`
19. `Server` → `SharedApi` — `ApiError` · Nhánh `409 BAN_REQUEST_PENDING`
20. `SharedApi` → `AdministrationApi` — `ApiError`
21. `AdministrationApi` → `ModReportCasePage` — `ApiError`
22. `ModReportCasePage` → `CaseDecisionDialog` — `setError(error)`
   - Ngữ cảnh: `Giữ hộp thoại và lý do, gợi ý Ban trước hoặc chọn Bác bỏ`
23. `Server` → `SharedApi` — `ApiError` · Nhánh `409 CASE_ALREADY_CONCLUDED`
24. `SharedApi` → `AdministrationApi` — `ApiError`
25. `AdministrationApi` → `ModReportCasePage` — `ApiError`
   - Ngữ cảnh: `Tải lại vụ ở chế độ chỉ xem`

<!-- sequence-steps:end -->

## Sơ đồ phía server

### Server: hàng chờ và chi tiết vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant CR as ReportCaseRepository
    participant T as ReportTargetResolver
    participant RR as ReportRepository
    participant U as UserQueryService
    participant AU as AuditService
    participant K as ReportCase
    Note over C: GET /mod/reports
    C->>Q: queue(actor, filter, page, size)
    Q->>CR: findOpenQueueRows(filter.targetType)
    CR-->>Q: List CaseQueueRow
    Q->>T: resolveAll(rows)
    T-->>Q: Map caseId to ReportSubject
    Note over Q: Lọc canSee, priority = maxWeight + 2 x reportCount<br/>sắp priority giảm rồi openedAt tăng, cắt trang
    Q-->>C: PageResponse CaseRow
    Note over C: 200
    Note over C: GET /mod/reports/{caseId}
    C->>Q: getCase(actor, caseId)
    Q->>CR: findDetailById(caseId)
    CR-->>Q: ReportCase k
    Q->>T: resolve(k)
    T-->>Q: ReportSubject s
    alt Không có vụ hoặc canSee sai
        Q-->>C: BusinessException NOT_FOUND
        Note over C: 404, không ghi
    else Được thấy
        Q->>U: findSummaries(reporterIds)
        Q->>RR: countDismissedByReporterAndTarget, countResolvedByReporter
        Q->>CR: findResolvedByTarget(k.targetType, k.targetId())
        Q->>AU: findByCase(caseId)
        AU-->>Q: List~ModerationEntry~ (thao tác đã làm trong vụ)
        Q->>U: getRestriction(s.subjectUserId)
        opt k.isHeldBy(actor.id, now)
            Q->>K: touch(now)
            Note over Q,K: Flush khi commit giao dịch getCase
        end
        Q-->>C: CaseView
        Note over C: 200
    end
```

![Tuần tự server hàng chờ và chi tiết vụ](diagrams/M08-00-be-queue-detail-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `queue(actor, filter, page, size)`
   - Ngữ cảnh: `GET /mod/reports`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findOpenQueueRows(filter.targetType)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `List CaseQueueRow`
4. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolveAll(rows)`
5. `ReportTargetResolver` → `ReportQueueServiceImpl` — `Map caseId to ReportSubject`
6. `ReportQueueServiceImpl` → `ModReportController` — `PageResponse CaseRow`
   - Ngữ cảnh: `Lọc canSee, priority = maxWeight + 2 x reportCount / sắp priority giảm rồi openedAt tăng, cắt trang`
7. `ModReportController` → `ReportQueueServiceImpl` — `getCase(actor, caseId)`
   - Ngữ cảnh: `200` · `GET /mod/reports/{caseId}`
8. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findDetailById(caseId)`
9. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase k`
10. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolve(k)`
11. `ReportTargetResolver` → `ReportQueueServiceImpl` — `ReportSubject s`
12. `ReportQueueServiceImpl` → `ModReportController` — `BusinessException NOT_FOUND` · Nhánh `Không có vụ hoặc canSee sai`
   - Ngữ cảnh: `404, không ghi`
13. `ReportQueueServiceImpl` → `UserQueryService` — `findSummaries(reporterIds)` · Nhánh `Được thấy`
14. `ReportQueueServiceImpl` → `ReportRepository` — `countDismissedByReporterAndTarget, countResolvedByReporter`
15. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findResolvedByTarget(k.targetType, k.targetId())`
16. `ReportQueueServiceImpl` → `AuditService` — `findByCase(caseId)`
17. `AuditService` → `ReportQueueServiceImpl` — `List~ModerationEntry~ (thao tác đã làm trong vụ)`
18. `ReportQueueServiceImpl` → `UserQueryService` — `getRestriction(s.subjectUserId)`
19. `ReportQueueServiceImpl` → `ReportCase` — `touch(now)` · Nhánh `Được thấy` → `k.isHeldBy(actor.id, now)`
   - Ngữ cảnh: `Flush khi commit giao dịch getCase`
20. `ReportQueueServiceImpl` → `ModReportController` — `CaseView` · Nhánh `Được thấy`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

### Server: nhận xử lý

```mermaid
sequenceDiagram
    autonumber
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant CR as ReportCaseRepository
    participant T as ReportTargetResolver
    participant K as ReportCase
    Note over C: POST /mod/reports/{caseId}/claim
    C->>Q: claim(actor, caseId)
    Q->>CR: findByIdForUpdate(caseId)
    CR-->>Q: ReportCase k, khóa PESSIMISTIC_WRITE
    Q->>T: resolve(k)
    T-->>Q: ReportSubject s
    alt Không có vụ hoặc canSee sai
        Q-->>C: NOT_FOUND
        Note over C: 404, rollback
    else Còn lại
        Q->>K: claim(actor.id, now)
        alt status = RESOLVED
            K-->>Q: BusinessException CASE_ALREADY_CONCLUDED
            Q-->>C: lỗi
            Note over C: 409, rollback
        else isHeldByOther(actor.id, now)
            K-->>Q: BusinessException CASE_HELD_BY_OTHER
            Q-->>C: lỗi
            Note over C: 409, rollback
        else Chưa ai giữ, hết hạn hoặc chính actor
            Note over K: holderId = actor.id, lastHolderActionAt = now
            Note over Q,CR: Flush entity managed khi commit
            Q-->>C: ClaimResult(caseId, holderId, now + 30 phút)
            Note over C: 200
        end
    end
```

![Tuần tự server nhận xử lý vụ](diagrams/M08-00-be-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModReportController` → `ReportQueueServiceImpl` — `claim(actor, caseId)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/claim`
2. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
3. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase k, khóa PESSIMISTIC_WRITE`
4. `ReportQueueServiceImpl` → `ReportTargetResolver` — `resolve(k)`
5. `ReportTargetResolver` → `ReportQueueServiceImpl` — `ReportSubject s`
6. `ReportQueueServiceImpl` → `ModReportController` — `NOT_FOUND` · Nhánh `Không có vụ hoặc canSee sai`
   - Ngữ cảnh: `404, rollback`
7. `ReportQueueServiceImpl` → `ReportCase` — `claim(actor.id, now)` · Nhánh `Còn lại`
8. `ReportCase` → `ReportQueueServiceImpl` — `BusinessException CASE_ALREADY_CONCLUDED` · Nhánh `Còn lại` → `status = RESOLVED`
9. `ReportQueueServiceImpl` → `ModReportController` — `lỗi`
   - Ngữ cảnh: `409, rollback`
10. `ReportCase` → `ReportQueueServiceImpl` — `BusinessException CASE_HELD_BY_OTHER` · Nhánh `Còn lại` → `isHeldByOther(actor.id, now)`
11. `ReportQueueServiceImpl` → `ModReportController` — `lỗi`
   - Ngữ cảnh: `409, rollback`
12. `ReportQueueServiceImpl` → `ModReportController` — `ClaimResult(caseId, holderId, now + 30 phút)` · Nhánh `Còn lại` → `Chưa ai giữ, hết hạn hoặc chính actor`
   - Ngữ cảnh: `holderId = actor.id, lastHolderActionAt = now` · `Flush entity managed khi commit`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

### Server: cảnh cáo trong vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant T as ReportTargetResolver
    participant RR as ReportRepository
    participant S as SanctionServiceImpl
    participant P as SanctionPolicy
    participant U as UserQueryService
    participant AC as AccountService
    participant WE as Warning
    participant WR as WarningRepository
    participant AU as AuditService
    participant N as NotificationService
    Note over C: POST /mod/reports/{caseId}/warnings
    C->>W: warn(actor, caseId, userId, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: warnInCase(actor, caseId, userId, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>T: resolve(k)
    T-->>R: ReportSubject s
    R->>RR: findUserReporterIds(caseId)
    alt userId không phải người bị báo cáo hay người báo cáo
        R-->>W: CONFLICT
        W-->>C: lỗi, rollback
        Note over C: 409
    else Hợp lệ
        R->>S: warn(actor, userId, reason, k, kind, contentId)
        S->>U: findSummary(userId)
        alt Admin, tự cảnh cáo hoặc Mod cảnh cáo Mod
            S-->>R: FORBIDDEN
            R-->>W: lỗi, rollback
            W-->>C: lỗi
            Note over C: 403
        else Được phép
            S->>AC: getWarningStatusForUpdate(userId)
            AC-->>S: WarningStatusView(count, probationEndsAt)
            S->>P: decay(count, probationEndsAt, now)
            P-->>S: snap(count, level, probationEndsAt)
            S->>P: isAtCeiling(snap.count)
            alt Đang HEAVY (từ 5 cảnh cáo)
                S-->>R: WarnOutcome.heavy()
                opt userId = s.subjectUserId
                    R->>K: markBanRequest()
                    R->>K: touch(now)
                end
                R-->>W: escalatedToBanRequest hoặc rejectedHeavyReporter
                Note over W: Commit
                W-->>C: BusinessException BAN_REQUIRED sau commit
                Note over C: 409, banRequestMarked theo nhánh
            else Chưa HEAVY (dưới 5 cảnh cáo)
                S->>P: levelFor(snap.count + 1)
                S->>P: probationFor(levelAfter)
                S->>WE: issuedByStaff(actor.id, userId, reason, k, kind, contentId, levelAfter, target.role, now)
                WE-->>S: Warning warning
                S->>WR: save(warning)
                S->>AC: applyWarningStatus(userId, snap.count + 1, probationEndsAt)
                S->>AU: moderation(WARN entry) hoặc both khi actor là Admin
                S-->>R: WarnOutcome.issued(warningId, levelAfter, snap.count + 1, probationEndsAt)
                R->>K: touch(now)
                R-->>W: issued
                W->>N: notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))
                Note over W: Commit, sau commit M07 đẩy SSE
                W-->>C: WarningResult
                Note over C: 201
            end
        end
    end
```

![Tuần tự server cảnh cáo trong vụ](diagrams/M08-00-be-warn-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warn(actor, caseId, userId, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/warnings`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `warnInCase(actor, caseId, userId, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)`
7. `ReportTargetResolver` → `CaseResolutionServiceImpl` — `ReportSubject s`
8. `CaseResolutionServiceImpl` → `ReportRepository` — `findUserReporterIds(caseId)`
9. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CONFLICT` · Nhánh `userId không phải người bị báo cáo hay người báo cáo`
10. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi, rollback`
   - Ngữ cảnh: `409`
11. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `warn(actor, userId, reason, k, kind, contentId)` · Nhánh `Hợp lệ`
12. `SanctionServiceImpl` → `UserQueryService` — `findSummary(userId)`
13. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `FORBIDDEN` · Nhánh `Hợp lệ` → `Admin, tự cảnh cáo hoặc Mod cảnh cáo Mod`
14. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `403`
16. `SanctionServiceImpl` → `AccountService` — `getWarningStatusForUpdate(userId)` · Nhánh `Hợp lệ` → `Được phép`
17. `AccountService` → `SanctionServiceImpl` — `WarningStatusView(count, probationEndsAt)`
18. `SanctionServiceImpl` → `SanctionPolicy` — `decay(count, probationEndsAt, now)`
19. `SanctionPolicy` → `SanctionServiceImpl` — `snap(count, level, probationEndsAt)`
20. `SanctionServiceImpl` → `SanctionPolicy` — `isAtCeiling(snap.count)`
21. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.heavy()` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)`
22. `CaseResolutionServiceImpl` → `ReportCase` — `markBanRequest()` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)` → `userId = s.subjectUserId`
23. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
24. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `escalatedToBanRequest hoặc rejectedHeavyReporter` · Nhánh `Hợp lệ` → `Được phép` → `Đang HEAVY (từ 5 cảnh cáo)`
25. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BusinessException BAN_REQUIRED sau commit`
   - Ngữ cảnh: `Commit`
   - Ngữ cảnh: `409, banRequestMarked theo nhánh`
26. `SanctionServiceImpl` → `SanctionPolicy` — `levelFor(snap.count + 1)` · Nhánh `Hợp lệ` → `Được phép` → `Chưa HEAVY (dưới 5 cảnh cáo)`
27. `SanctionServiceImpl` → `SanctionPolicy` — `probationFor(levelAfter)`
28. `SanctionServiceImpl` → `Warning` — `issuedByStaff(actor.id, userId, reason, k, kind, contentId, levelAfter, target.role, now)`
29. `Warning` → `SanctionServiceImpl` — `Warning warning`
30. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
31. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, snap.count + 1, probationEndsAt)`
32. `SanctionServiceImpl` → `AuditService` — `moderation(WARN entry) hoặc both khi actor là Admin`
33. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `WarnOutcome.issued(warningId, levelAfter, snap.count + 1, probationEndsAt)`
34. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
35. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `issued`
36. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, NotificationRefs.warning(warningId))`
37. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `WarningResult`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `201`

<!-- sequence-steps:end -->

### Server: ban trong vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant T as ReportTargetResolver
    participant S as SanctionServiceImpl
    participant P as SanctionPolicy
    participant U as UserQueryService
    participant BE as Ban
    participant BR as BanRepository
    participant AC as AccountService
    participant AU as AuditService
    participant N as NotificationService
    participant E as EmailQueueService
    participant O as OwnerSuccessionService
    Note over C: POST /mod/reports/{caseId}/bans
    C->>W: ban(actor, caseId, kind, reason)
    Note over W: transactionTemplate.execute bắt đầu
    W->>R: banInCase(actor, caseId, kind, reason)
    R->>CR: findByIdForUpdate(caseId)
    CR-->>R: ReportCase k
    R->>K: requireHeldBy(actor.id, now)
    R->>T: resolve(k)
    T-->>R: ReportSubject s
    R->>S: ban(actor, s.subjectUserId, k, kind, reason)
    S->>U: findSummary(userId)
    alt Admin, tự ban hoặc Mod ban Mod
        S-->>R: FORBIDDEN
        R-->>W: lỗi, rollback
        W-->>C: lỗi
        Note over C: 403
    else Đã có ban ACTIVE
        S->>BR: existsByBannedUserIdAndStatus(userId, ACTIVE)
        S-->>R: CONFLICT
        R-->>W: lỗi, rollback
        W-->>C: lỗi
        Note over C: 409
    else Được ban
        S->>BR: countByBannedUserIdAndStatusIn(userId, ACTIVE, EXPIRED, LIFTED)
        opt kind = ESCALATING
            S->>P: nextBanTerm(previous)
            P-->>S: BanTerm (30 ngày, 90 ngày hoặc vĩnh viễn)
        end
        Note over S: PERMANENT bỏ leo thang (BR-35)
        S->>BE: issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)
        BE-->>S: Ban ban
        S->>BR: save(ban)
        S->>AC: changeStatus(userId, BANNED, reason, ban.endsAt())
        opt Người bị ban là MODERATOR
            S->>AC: changeRole(userId, USER)
            S->>AU: admin(REVOKE_MOD_ON_BAN entry)
        end
        S->>AU: moderation(BAN entry) hoặc both
        S-->>R: BanOutcome
        R->>K: touch(now)
        R-->>W: BanOutcome
        W->>N: notify(userId, BANNED, NotificationRefs.ban(banId))
        W->>E: enqueue(userId, BANNED, appealLink)
        W->>O: handleOwnerUnavailable(userId)
        Note over W: Commit, sau commit SSE session.revoked và thông báo
        W-->>C: BanResult
        Note over C: 201
    end
```

![Tuần tự server ban trong vụ](diagrams/M08-00-be-ban-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `ban(actor, caseId, kind, reason)`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/bans`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `banInCase(actor, caseId, kind, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)`
7. `ReportTargetResolver` → `CaseResolutionServiceImpl` — `ReportSubject s`
8. `CaseResolutionServiceImpl` → `SanctionServiceImpl` — `ban(actor, s.subjectUserId, k, kind, reason)`
9. `SanctionServiceImpl` → `UserQueryService` — `findSummary(userId)`
10. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `FORBIDDEN` · Nhánh `Admin, tự ban hoặc Mod ban Mod`
11. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
12. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `403`
13. `SanctionServiceImpl` → `BanRepository` — `existsByBannedUserIdAndStatus(userId, ACTIVE)` · Nhánh `Đã có ban ACTIVE`
14. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `CONFLICT`
15. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
16. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
17. `SanctionServiceImpl` → `BanRepository` — `countByBannedUserIdAndStatusIn(userId, ACTIVE, EXPIRED, LIFTED)` · Nhánh `Được ban`
18. `SanctionServiceImpl` → `SanctionPolicy` — `nextBanTerm(previous)` · Nhánh `Được ban` → `kind = ESCALATING`
19. `SanctionPolicy` → `SanctionServiceImpl` — `BanTerm (30 ngày, 90 ngày hoặc vĩnh viễn)`
20. `SanctionServiceImpl` → `Ban` — `issue(kind, durationDays, reason, k, userId, actor.id, target.role, now)` · Nhánh `Được ban`
   - Ngữ cảnh: `PERMANENT bỏ leo thang (BR-35)`
21. `Ban` → `SanctionServiceImpl` — `Ban ban`
22. `SanctionServiceImpl` → `BanRepository` — `save(ban)`
23. `SanctionServiceImpl` → `AccountService` — `changeStatus(userId, BANNED, reason, ban.endsAt())`
24. `SanctionServiceImpl` → `AccountService` — `changeRole(userId, USER)` · Nhánh `Được ban` → `Người bị ban là MODERATOR`
25. `SanctionServiceImpl` → `AuditService` — `admin(REVOKE_MOD_ON_BAN entry)`
26. `SanctionServiceImpl` → `AuditService` — `moderation(BAN entry) hoặc both` · Nhánh `Được ban`
27. `SanctionServiceImpl` → `CaseResolutionServiceImpl` — `BanOutcome`
28. `CaseResolutionServiceImpl` → `ReportCase` — `touch(now)`
29. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BanOutcome`
30. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, BANNED, NotificationRefs.ban(banId))`
31. `ModerationWorkflowServiceImpl` → `EmailQueueService` — `enqueue(userId, BANNED, appealLink)`
32. `ModerationWorkflowServiceImpl` → `OwnerSuccessionService` — `handleOwnerUnavailable(userId)`
33. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `BanResult`
   - Ngữ cảnh: `Commit, sau commit SSE session.revoked và thông báo`
   - Ngữ cảnh: `201`

<!-- sequence-steps:end -->

### Server: kết luận vụ

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant R as CaseResolutionServiceImpl
    participant CR as ReportCaseRepository
    participant K as ReportCase
    participant T as ReportTargetResolver
    participant RR as ReportRepository
    participant WR as WarningRepository
    participant BR as BanRepository
    participant AU as AuditService
    participant N as NotificationService
    Note over C: POST /mod/reports/{caseId}/conclude
    alt reason trống
        Note over C: 400 VALIDATION_FAILED, không gọi service
    else Hợp lệ
        C->>W: conclude(actor, caseId, conclusion, reason)
        Note over W: transactionTemplate.execute bắt đầu
        W->>R: conclude(actor, caseId, conclusion, reason)
        R->>CR: findByIdForUpdate(caseId)
        CR-->>R: ReportCase k
        R->>K: requireHeldBy(actor.id, now)
        alt RESOLVED hoặc không còn giữ
            K-->>R: CASE_ALREADY_CONCLUDED hoặc CONFLICT
            R-->>W: lỗi, rollback
            W-->>C: lỗi
            Note over C: 409
        else Đang giữ
            R->>T: resolve(k)
            R->>RR: findUserReporterIds(caseId)
            R->>WR: findByReportCaseId(caseId)
            R->>BR: findByReportCaseId(caseId)
            R->>BR: existsByBannedUserIdAndStatus(subjectUserId, ACTIVE)
            alt ACTION_TAKEN, vụ có yêu cầu ban, chưa có ban
                R-->>W: BAN_REQUEST_PENDING, rollback
                W-->>C: lỗi
                Note over C: 409, vụ vẫn Mở
            else Được kết luận
                R->>AU: findByCase(caseId)
                Note over R: MeasureSummary của người bị báo cáo, appealable
                R->>K: resolve(actor.id, conclusion, reason, now)
                R->>AU: moderation(CONCLUDE_CASE entry) hoặc both
                R-->>W: ConclusionOutcome
                opt ACTION_TAKEN và có subjectUserId
                    W->>N: notify(subjectUserId, REPORT_RESULT_SUBJECT, caseOutcome(caseId, reason, summary))
                end
                Note over W: Commit, sau commit M07 đẩy SSE
                W-->>C: ConclusionResult
                Note over C: 200
            end
        end
    end
```

![Tuần tự server kết luận vụ](diagrams/M08-00-be-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `conclude(actor, caseId, conclusion, reason)` · Nhánh `Hợp lệ`
   - Ngữ cảnh: `POST /mod/reports/{caseId}/conclude` · `400 VALIDATION_FAILED, không gọi service`
2. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
   - Ngữ cảnh: `transactionTemplate.execute bắt đầu`
3. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
4. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `ReportCase k`
5. `CaseResolutionServiceImpl` → `ReportCase` — `requireHeldBy(actor.id, now)`
6. `ReportCase` → `CaseResolutionServiceImpl` — `CASE_ALREADY_CONCLUDED hoặc CONFLICT` · Nhánh `Hợp lệ` → `RESOLVED hoặc không còn giữ`
7. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `lỗi, rollback`
8. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409`
9. `CaseResolutionServiceImpl` → `ReportTargetResolver` — `resolve(k)` · Nhánh `Hợp lệ` → `Đang giữ`
10. `CaseResolutionServiceImpl` → `ReportRepository` — `findUserReporterIds(caseId)`
11. `CaseResolutionServiceImpl` → `WarningRepository` — `findByReportCaseId(caseId)`
12. `CaseResolutionServiceImpl` → `BanRepository` — `findByReportCaseId(caseId)`
13. `CaseResolutionServiceImpl` → `BanRepository` — `existsByBannedUserIdAndStatus(subjectUserId, ACTIVE)`
14. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `BAN_REQUEST_PENDING, rollback` · Nhánh `Hợp lệ` → `Đang giữ` → `ACTION_TAKEN, vụ có yêu cầu ban, chưa có ban`
15. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `lỗi`
   - Ngữ cảnh: `409, vụ vẫn Mở`
16. `CaseResolutionServiceImpl` → `AuditService` — `findByCase(caseId)` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận`
17. `CaseResolutionServiceImpl` → `ReportCase` — `resolve(actor.id, conclusion, reason, now)`
   - Ngữ cảnh: `MeasureSummary của người bị báo cáo, appealable`
18. `CaseResolutionServiceImpl` → `AuditService` — `moderation(CONCLUDE_CASE entry) hoặc both`
19. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ConclusionOutcome`
20. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(subjectUserId, REPORT_RESULT_SUBJECT, caseOutcome(caseId, reason, summary))` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận` → `ACTION_TAKEN và có subjectUserId`
21. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `ConclusionResult` · Nhánh `Hợp lệ` → `Đang giữ` → `Được kết luận`
   - Ngữ cảnh: `Commit, sau commit M07 đẩy SSE`
   - Ngữ cảnh: `200`

<!-- sequence-steps:end -->

## Ca kiểm tra dùng chung

| SC và sự kiện | Input | HTTP và code | Lưu trữ, hiệu ứng, UI |
|---|---|---|---|
| Chốt 2026-12-11 | Mai ẩn P81 và cảnh cáo Bình trong K81 rồi bỏ đi; vụ tự nhả; Hoa nhận vụ | `200` | `CaseView.actionLog` có 2 dòng: `HIDE_CONTENT` và `WARN`, người làm Mai, lý do, thời điểm; Hoa thấy đủ trước khi quyết |
| SC-002 M1–M2 | K81 (16, 08:00), K82 (16, 08:05, Mod khác giữ), K83 (9, yêu cầu ban) | `200` | Thứ tự K81, K82, K83; K82 nhãn đang giữ; K83 nhãn yêu cầu ban. Không ghi. |
| Chốt 2026-12-11 | K84 đã ban, người giữ bỏ đi, vụ tự nhả sau 30 phút | `200` | K84 vẫn ở vị trí theo điểm ưu tiên, `holdState = NONE`, `hasMeasures = true`, nhãn **Đã áp biện pháp, chờ kết luận**; Mod khác nhận và kết luận Có xử lý được ngay |
| SC-002 E4, SC-004 E17 | Vụ về bài của chính Mai | `GET` hàng chờ không có vụ; `GET /{id}` `404 NOT_FOUND` | Không ghi. UI SCR-SHARED-04 (not-found). |
| SC-002 E5, SC-004 E18 | Mod mở vụ về bài của Mod Hoa | `404 NOT_FOUND` | Admin An thấy vụ (SC-004 E32). |
| SC-002 M4 | Lan 6 bị bác về P81 / 10 đã xử lý | `200` | `concentrationIndex = 0.6`; vụ kết luận đúng `now − 90 × 24 giờ` không tính |
| GAP-SC-M08-001 | Reporter chưa có báo cáo đã xử lý | `200` | `concentrationIndex = null`, UI “Chưa có dữ liệu” |
| SC-003 M2 | K81 Mở, chưa giữ | `200 ClaimResult` | `holder_id = MOD-MAI`, `last_holder_action_at = T`; không có dòng `moderation_logs` |
| SC-003 E1, SC-004 E2 | Hoa giữ lúc T−10 phút | `409 CASE_HELD_BY_OTHER` | Không ghi |
| SC-003 E2, SC-004 E3 | K81 Đã xử lý | `409 CASE_ALREADY_CONCLUDED` | Không ghi |
| AUT-001, SC-004 E20 | Mai giữ, mốc T−30 phút, gửi cảnh cáo | `409 CONFLICT`; claim lại `200`; gửi lại `201` | Biện pháp cũ giữ nguyên; mốc mới = T |
| SC-004 M4, E1 | Mai đang giữ mở chi tiết | `200` | `last_holder_action_at = T`; người khác mở không đổi mốc |
| SC-008 M2 | Bình 2/LIGHT, cảnh cáo trong K81 | `201 WarningResult` | `warnings` mới `level_after = MEDIUM`; `warning_count = 3`, `probation_ends_at = T + 10 × 24 giờ`; log `WARN`; thông báo `WARNING_ISSUED`; vụ vẫn Mở |
| SC-008 E10, SC-004 E23 | Bình 5/HEAVY | `409 BAN_REQUIRED`, `banRequestMarked = true` | `report_cases.is_ban_request = true` đã commit; không có `warnings` mới; số lần không đổi; không có ban |
| SC-008 E5 | Cảnh cáo Lan (reporter) | `201` | Cảnh cáo của Lan; không vào `MeasureSummary` của người bị báo cáo |
| Giả định A3 | Reporter đang HEAVY | `409 BAN_REQUIRED`, `banRequestMarked = false` | Không ghi |
| SC-008 E7, E8 | Mod cảnh cáo Mod Hoa; ai đó cảnh cáo Admin | `403 FORBIDDEN` | Không ghi |
| SC-010 M2 | Bình, 0 ban trước | `201 BanResult` | `bans` TEMPORARY 30, ACTIVE; `users.status = BANNED`; phiên thu hồi; log `BAN`; thông báo và email `BANNED` |
| SC-010 E1, E2, E3 | 1 ban trước; 2 ban trước; chọn Ban vĩnh viễn | `201` | 90 ngày; PERMANENT; PERMANENT |
| SC-010 E4, E5 | Mod ban Mod; ban Admin | `403` | Không ghi |
| SC-010 E7, SC-004 E25 | B80 đang ACTIVE | `409 CONFLICT` | Không ghi |
| SC-010 E16 | Admin ban Mod Hoa | `201` | Hoa BANNED, `role = USER` |
| SC-005 M2, SC-004 M6 | Bác bỏ, “Không đủ căn cứ vi phạm”, chưa có biện pháp | `200` | `status = RESOLVED`, `conclusion = DISMISSED`, người và thời điểm; log `CONCLUDE_CASE`; Lan, Chi không nhận thông báo (chỉ nhận lời cảm ơn lúc gửi báo cáo); Bình không nhận |
| Chốt 2026-12-11 | Vụ có yêu cầu ban, chưa ban; kết luận Có xử lý | `409 BAN_REQUEST_PENDING` | Vụ Mở, không ghi; hộp thoại giữ lý do và gợi ý Ban |
| Chốt 2026-12-11 | Vụ có yêu cầu ban, chưa ban; kết luận Bác bỏ | `200` | `RESOLVED`, `DISMISSED`; người bị báo cáo không nhận thông báo |
| Chốt 2026-12-11 | Vụ có yêu cầu ban, đã ban trong vụ (hoặc đã có ban Đang hiệu lực từ vụ khác); kết luận Có xử lý | `200` | `RESOLVED`, `ACTION_TAKEN`; thông báo có đường khiếu nại |
| SC-005 E1, SC-004 E4, E26 | Lý do trống | `400 VALIDATION_FAILED` | Vụ Mở, biện pháp cũ giữ nguyên |
| SC-005 E2, SC-004 E5 | Kết luận lần hai | `409 CASE_ALREADY_CONCLUDED` | Không phát lại thông báo |
| SC-004 E15 | Có xử lý sau biện pháp | `200` | Người báo cáo không nhận thông báo; người bị báo cáo nhận `REPORT_RESULT_SUBJECT` có lý do, mức xử lý, đường khiếu nại khi `appealable` |
| GAP-SC-M08-005 | Bác bỏ sau khi đã cảnh cáo Bình | `200` | Không rollback cảnh cáo; Bình không nhận kết quả vụ; reporter nhận “không phát hiện vi phạm” |
| SC-004 E30, E31 | User thường; Guest | `403`; `401 UNAUTHENTICATED` | Không trả dữ liệu |
| Kiểm triển khai (ARCH §5.5) | Hai Mod nhận cùng lúc | Một `200`, một `409 CASE_HELD_BY_OTHER` | Khóa hàng vụ tuần tự hóa |
| Kiểm triển khai (đề xuất migration) | Hai lệnh ban cùng người cùng lúc | Một `201`, một `409 CONFLICT` | Chỉ mục duy nhất một phần |

### Hành trình client dùng trong bốn báo cáo

```mermaid
sequenceDiagram
    autonumber
    actor A as Mod/Admin
    participant L as ModReportsPage
    participant P as ModReportCasePage
    participant B as CaseActionPanel
    participant D as CaseDecisionDialog
    participant F as AdministrationApi
    participant H as SharedApi
    participant S as Server
    A->>L: Mở hàng chờ và chọn loại đích
    L->>F: getReportCases(filter, page)
    F->>H: apiFetch(path, query)
    H->>S: GET /api/v1/mod/reports
    S-->>H: 200 PageResponse
    H-->>F: PageResponse of CaseRow
    F-->>L: rows, total
    A->>L: Chọn vụ
    L->>P: navigate(caseId)
    P->>F: getReportCase(caseId)
    F->>H: apiFetch(path)
    H->>S: GET /api/v1/mod/reports/{caseId}
    S-->>H: 200 CaseView hoặc 404 NOT_FOUND
    H-->>F: CaseView hoặc ApiError
    F-->>P: view hoặc error
    break Ngoài phạm vi hoặc chỉ đọc
        P->>P: 404 hiển thị không tìm thấy, 200 do người khác giữ hiện hồ sơ và khóa nút
    end
    A->>B: Nhận xử lý
    B->>P: onClaim()
    P->>F: claimCase(caseId)
    F->>H: apiFetch(path, POST)
    H->>S: POST /api/v1/mod/reports/{caseId}/claim
    S-->>H: 200 ClaimResult hoặc 409 CASE_HELD_BY_OTHER
    H-->>F: result hoặc ApiError
    F-->>P: result hoặc ApiError
    break Tranh chấp khi nhận
        P->>F: getReportCase(caseId)
        F-->>P: CaseView chỉ đọc
    end
    loop Xác nhận từng biện pháp rồi kết luận
        A->>B: chọn lệnh từ allowedActions
        B->>P: onOpen(mode)
        P->>D: open(mode, subjects)
        A->>D: nhập lý do và xác nhận
        D->>P: onConfirm(draft)
        P->>F: gọi hàm theo mode và caseId
        F->>H: apiFetch(path, POST, body)
        H->>S: POST lệnh đã chọn
        S-->>H: 200/201 DTO hoặc 400/403/404/409 ApiError
        H-->>F: result hoặc ApiError
        F-->>P: result hoặc ApiError
        alt Thành công hoặc BAN_REQUIRED đã đánh dấu vụ
            P->>F: getReportCase(caseId)
            F-->>P: CaseView mới
            P->>P: hiển thị lịch sử và quyền mới
        else Lỗi
            P-->>D: setError(error) hoặc đóng thao tác theo code
        end
    end
```

![Hành trình client dùng trong bốn báo cáo](diagrams/M08-00-fe-report-journey.svg)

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
