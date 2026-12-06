<!-- [Vietnamese Doc] Thiết kế chi tiết biến thể M08_group-report — Xử lý báo cáo vi phạm đối với Nhóm. -->

# Thiết kế chi tiết: M08 — Xử lý báo cáo vi phạm (Biến thể Nhóm)

Tài liệu này đặc tả hợp đồng API, cấu trúc lớp server, thứ tự thực thi, sơ đồ tuần tự và ma trận kiểm chứng cho biến thể **xử lý báo cáo đối với Nhóm (`targetType = GROUP`)**. Các giai đoạn dùng chung (`S1` hàng chờ, `S2` mở chi tiết, `S3` nhận xử lý, `S5` kết luận vụ) nằm tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phạm vi nhánh và truy vết sang yêu cầu

| Nhánh nghiệp vụ | Yêu cầu FR / BR | Kịch bản SC / US | Thao tác |
|---|---|---|---|
| Hàng chờ lọc Nhóm, mở chi tiết thông tin nhóm + Owner + lịch sử, nhận xử lý vụ | `FR-M08-02.*`, `03.*`, `04.*`; `BR-M08-06..09` | `SC-M08-002`, `SC-M08-003`; `UC-M08-021`, `003`, `004` | `A01`, `A02`, `A03` ([M08_common](../M08_common/detail.md)) |
| Ẩn nhóm bất khả nghịch (`NORMAL/LOCKED → HIDDEN`) — vẫn hoạt động khi `GROUP_ENABLED` tắt | `FR-M08-12.01..06`, `FR-M08-16.01`; `BR-M08-31` | `SC-M08-004` (`E11`, `E27`), `SC-M08-013` (`M1–M2`, `E1–E7`); `UC-M08-015` | `A12` (`HIDE`) |
| Khóa nhóm (`NORMAL → LOCKED`, áp `D-LOCK`, đọc được) — vẫn hoạt động khi `GROUP_ENABLED` tắt | `FR-M08-13.01..06`, `FR-M08-16.01`; `BR-M08-32` | `SC-M08-004` (`E12`, `E27`), `SC-M08-014` (`M1–M2`, `E1–E6`); `UC-M08-015` | `A12` (`LOCK`) |
| Cảnh cáo / Ban Owner nhóm hoặc cảnh cáo người báo cáo ác ý trong cùng vụ Nhóm | `FR-M08-08..11`; `BR-M08-20..27` | `SC-M08-008` (`E6`), `SC-M08-010` (`E12`) | `A13` → ủy quyền [M08_user-report](../M08_user-report/detail.md) |
| Kết luận vụ Nhóm (`ACTION_TAKEN` gửi `REPORT_RESULT` cho Owner với **`appealLink = null`** / `DISMISSED`) | `FR-M08-05.01..12`; `BR-M08-12..14` | `SC-M08-004` (`M5–M6`), `SC-M08-005` (`E5`); `UC-M08-005` | `A04` ([M08_common](../M08_common/detail.md)) |

---

## 2. Biểu đồ lớp thiết kế

### 2.1 Biểu đồ lớp phía client

Biểu đồ lớp giao diện phía client dùng chung được vẽ tại [M08_common §6.2](../M08_common/detail.md#62-biểu-đồ-lớp-phía-client-dùng-chung-canonical-client-class-diagram):

![Biểu đồ lớp thiết kế phía client dùng chung M08](../M08_common/diagrams/m08-common-client-classes.svg)

Điểm gắn kết đặc thù của biến thể **Nhóm**:
- `CaseTargetView` hiển thị hồ sơ nhóm (`target.kind === 'GROUP'`), trạng thái `NORMAL` / `LOCKED` / `HIDDEN` / `DELETED` và thông tin Owner hiện tại.
- `CaseActionPanel` render nhóm nút `Ẩn nhóm`, `Khóa nhóm`, `Cảnh cáo Owner`, `Ban Owner`, `Cảnh cáo người báo cáo ác ý` theo đúng `SCR-M08-03--target-group`.
- `CaseDecisionDialog` hiển thị cảnh báo bất khả nghịch khi `groupAction === 'HIDE'`, ghi chú hiệu lực `D-LOCK` khi `groupAction === 'LOCK'`, và gọi `AdministrationApi.moderateGroup(caseId, { action, reason })`.

### 2.2 Biểu đồ lớp phía server

Sơ đồ dưới đây hợp nhất các lớp server tham gia lệnh `POST /group-moderation`, tuân thủ ranh giới tầng `ARCH-001` §5.2 (`workflow` → `administration` L6 + `group` L5):

```mermaid
classDiagram
    direction TB

    class ModerationWorkflowController {
        <<controller>>
        -ModerationWorkflowService workflowService
        +moderateGroup(long caseId, GroupModerationRequest req) GroupModerationResponse
        +conclude(long caseId, ConcludeCaseRequest req) CaseConcludedResponse
    }

    class GroupModerationRequest {
        <<dto>>
        +GroupModAction action
        +String reason
    }

    class GroupModerationResponse {
        <<dto>>
        +long caseId
        +long groupId
        +GroupModAction action
        +GroupModState modState
        +Instant appliedAt
    }

    class ModerationWorkflowServiceImpl {
        <<service>>
        -TransactionTemplate tx
        -CaseResolutionService caseResolutionService
        -GroupService groupService
        -AuditService auditService
        +moderateGroup(CurrentUser actor, long caseId, GroupModAction action, String reason) GroupModerationResponse
    }

    class CaseResolutionServiceImpl {
        <<service>>
        -ReportCaseRepository reportCaseRepository
        -CaseAccessGuard caseAccessGuard
        +lockAndVerifyHeld(CurrentUser actor, long caseId, ReportTargetType expectedType, Instant now) HeldCaseContext
    }

    class CaseAccessGuard {
        <<policy>>
        +requireHeldByActor(CurrentUser actor, ReportCase reportCase, UserSummary ownerSummary, Instant now) void
    }

    class GroupService {
        <<service>>
        -GroupRepository groupRepository
        +applyModeration(long groupId, GroupModAction action, long actorId) GroupModerationOutcome
    }

    class AuditService {
        <<service>>
        -ModerationLogRepository moderationLogRepository
        -AdminLogRepository adminLogRepository
        +moderation(ModerationEntry entry) void
        +both(ModerationEntry modEntry, AdminEntry adminEntry) void
    }

    class ReportCaseRepository {
        <<repository>>
        +findByIdForUpdate(long caseId) Optional~ReportCase~
    }

    class GroupRepository {
        <<repository>>
        +findByIdForUpdate(long groupId) Optional~Group~
    }

    class ReportCase {
        <<entity>>
        +long id
        +ReportTargetType targetType
        +Long groupId
        +ReportCaseStatus status
        +Long holderId
        +Instant lastHolderActionAt
        +touchHold(Instant now) void
    }

    class Group {
        <<entity>>
        +long id
        +String name
        +long ownerId
        +GroupStatus status
        +GroupModState modState
        +lock() void
        +hide() void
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
    ModerationWorkflowController ..> GroupModerationRequest : validates
    ModerationWorkflowController ..> GroupModerationResponse : returns
    ModerationWorkflowServiceImpl --> CaseResolutionServiceImpl : locks case
    ModerationWorkflowServiceImpl --> GroupService : mutates group state
    ModerationWorkflowServiceImpl --> AuditService : logs action
    CaseResolutionServiceImpl --> ReportCaseRepository : locks case
    CaseResolutionServiceImpl --> CaseAccessGuard : checks scope and hold
    ReportCaseRepository ..> ReportCase : manages
    GroupService --> GroupRepository : locks group
    GroupRepository ..> Group : manages
    AuditService ..> ModerationLog : inserts
    AuditService ..> AdminLog : inserts for Admin
```

![Biểu đồ lớp thiết kế phía server — biến thể Nhóm](diagrams/m08-group-server-classes.svg)

---

## 3. Hợp đồng API, ví dụ payload JSON và lỗi RFC 9457

### 3.1 `POST /api/v1/mod/reports/{caseId}/group-moderation` (Ẩn nhóm / Khóa nhóm)

Request JSON (`LOCK` — Khóa nhóm):
```json
{
  "action": "LOCK",
  "reason": "Nhóm phát sinh nhiều bài spam cần tạm khóa đăng mới để rà soát."
}
```

Request JSON (`HIDE` — Ẩn nhóm bất khả nghịch):
```json
{
  "action": "HIDE",
  "reason": "Nhóm tổ chức chia sẻ nội dung vi phạm pháp luật nghiêm trọng."
}
```

Response `200 OK`:
```json
{
  "caseId": 97,
  "groupId": 24,
  "action": "HIDE",
  "modState": "HIDDEN",
  "appliedAt": "2026-12-06T03:45:00Z"
}
```

### 3.2 Ví dụ lỗi RFC 9457 (`409 CONFLICT` — chuyển trạng thái nhóm không hợp lệ)

```json
{
  "type": "about:blank",
  "title": "Không thể thay đổi trạng thái nhóm",
  "status": 409,
  "detail": "Nhóm #24 đã ở trạng thái HIDDEN nên không thể khóa hoặc ẩn lại.",
  "instance": "/api/v1/mod/reports/97/group-moderation",
  "code": "CONFLICT"
}
```

---

## 4. Bảng thực thi theo thứ tự lời gọi

Bảng dưới mô tả thứ tự gọi thực tế cho thao tác **Ẩn nhóm / Khóa nhóm (`POST /group-moderation`)** kèm hai ca lỗi cụ thể ngay tại và ngay sau kiểm tra đột biến trạng thái:

| Bước | Thành phần gọi → nhận | Hành động thực thi | Trạng thái DB / Giao dịch | Phản hồi HTTP & UI |
|---|---|---|---|---|
| 1 | `Client` → `RequestGateFilter` | Kiểm JWT, `sid`, vai trò DB (`MODERATOR`/`ADMIN`), `MAINTENANCE`. **Không** chặn bởi cờ `GROUP_ENABLED = false` (`ARCH-001` §5.5). | Chỉ đọc. | `401 TOKEN_EXPIRED` → `refreshOnce()`; `503 MAINTENANCE` (Mod). |
| 2 | `ModerationWorkflowController` → `ModerationWorkflowServiceImpl.moderateGroup` | Bind `caseId`, kiểm `@Valid GroupModerationRequest` (`action ∈ {HIDE, LOCK}`, `reason` không rỗng), mở giao dịch viết bằng `TransactionTemplate.execute(...)`. | Bắt đầu giao dịch DB. | Thiếu `reason` → `400 VALIDATION_FAILED`, FE giữ dialog & báo lỗi tại ô `reason`. |
| 3 | `CaseResolutionServiceImpl` → `ReportCaseRepository.findByIdForUpdate` + `CaseAccessGuard` | Khóa bi quan `ReportCase`, kiểm `targetType == GROUP`, quy tắc phạm vi (`GAP-SC-M08-004`), `status == OPEN`, giữ hợp lệ 30 phút và `reportCase.touchHold(now)`. | `SELECT ... FOR UPDATE` trên `report_cases`; cập nhật `lastHolderActionAt` trong bộ nhớ entity. | **Ca lỗi 1 (tự nhả 30 phút):** ném `BusinessException(CASE_NOT_HELD)` → **rollback toàn bộ**, HTTP `409 CASE_NOT_HELD`; FE đóng dialog, chuyển về trạng thái `released` và bật nút `Nhận xử lý`. |
| 4 | `GroupService` → `GroupRepository.findByIdForUpdate` | Khóa bi quan `Group` theo `reportCase.groupId`. Kiểm `group.status == ACTIVE` và chuyển trạng thái hợp lệ: `LOCK` đòi hỏi `modState == NORMAL`; `HIDE` đòi hỏi `modState ∈ {NORMAL, LOCKED}`. | `SELECT ... FOR UPDATE` trên `groups`. | **Ca lỗi 2 (nhóm đã `HIDDEN`, hoặc đã `LOCKED` khi gọi `LOCK`, hoặc đã `DELETED` sau bước `touchHold`):** ném `BusinessException(CONFLICT)` → **rollback toàn bộ** (kể cả `touchHold`, không ghi audit), HTTP `409 CONFLICT`; FE đóng/giữ thông báo lỗi và tải lại vụ để hiển thị trạng thái mới nhất. |
| 5 | `GroupService` → `Group.lock()` / `Group.hide()` | Chuyển `group.modState = LOCKED` (áp `D-LOCK`) hoặc `group.modState = HIDDEN` (bất khả nghịch). | Thay đổi managed entity `Group` (JPA dirty-checking sẽ flush khi commit). | Tiếp tục trong cùng giao dịch. |
| 6 | `ModerationWorkflowServiceImpl` → `AuditService` | `actionType = (action == HIDE ? HIDE_GROUP : LOCK_GROUP)`. Mod → `auditService.moderation(actionType, GROUP, groupId, caseId, reason)`; Admin → `auditService.both(actionType, actionType, ...)`. | `INSERT moderation_logs` (+ `admin_logs` nếu Admin). | Tiếp tục trong cùng giao dịch. |
| 7 | `TransactionTemplate` commit → `Controller` | Commit giao dịch (JPA flush `Group.modState`, `ReportCase.lastHolderActionAt`, logs). **Không** gửi thông báo kết luận ở bước này (sẽ gửi `REPORT_RESULT` với `appealLink = null` khi kết luận vụ `S5`). | DB **đã commit** `Group.modState`; `ReportCase` vẫn `OPEN`. | `200 OK GroupModerationResponse`. FE đóng dialog, invalidate cache vụ (hiện `Đã áp dụng: Ẩn nhóm` / `Khóa nhóm`). Nếu mất mạng sau commit → thay đổi đã lưu trên DB, FE tải lại vụ để đồng bộ thay vì giả định rollback. |

---

## 5. Biểu đồ tuần tự chi tiết

### 5.1 Phía client

Luồng phía client dùng chung cho mở hàng chờ, mở chi tiết, nhận xử lý, mở hộp thoại Ẩn/Khóa nhóm và kết luận vụ tại [M08_common §7](../M08_common/detail.md#7-sơ-đồ-tuần-tự-phía-client-dùng-chung):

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

### 5.2 Phía server

Các giai đoạn hàng chờ, mở chi tiết, nhận xử lý (`S1–S3`) và kết luận vụ (`S5`) dùng chung tại [M08_common §8](../M08_common/detail.md#8-sơ-đồ-tuần-tự-phía-server-dùng-chung):
- [Sơ đồ tuần tự server — S1/S2/S3](../M08_common/diagrams/m08-common-be-queue-open-claim-sequence.svg)
- [Sơ đồ tuần tự server — S5 Kết luận vụ](../M08_common/diagrams/m08-common-be-conclude-sequence.svg) *(lưu ý cho biến thể Nhóm: `NotificationService.notify` gửi `REPORT_RESULT` tới Owner với `appealLink = null`)*

#### 5.2.1 Ẩn nhóm / Khóa nhóm (`POST /api/v1/mod/reports/{caseId}/group-moderation`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant CG as CaseAccessGuard
    participant RCR as ReportCaseRepository
    participant GS as GroupService
    participant GR as GroupRepository
    participant G as Group
    participant AU as AuditService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/group-moderation {action, reason}
    C->>C: lấy CurrentUser, kiểm @Valid GroupModerationRequest
    Note over C: Không chặn theo cờ tính năng GROUP_ENABLED (ARCH-001 §5.5)
    C->>W: moderateGroup(actor, caseId, action, reason)
    W->>W: tx.execute(giao dịch viết)
    W->>CS: lockAndVerifyHeld(actor, caseId, GROUP, now)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: Optional<ReportCase> (PESSIMISTIC_WRITE)
    CS->>CG: requireHeldByActor(actor, reportCase, ownerSummary, now)
    break Không thấy, bị chặn phạm vi, đã đóng, tự nhả 30 phút hoặc người khác giữ
        CG-->>CS: ném BusinessException(404 / 409)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler trả ProblemDetail
        W-->>HTTP: 404 / 409 ProblemDetail
    end
    CS->>CS: reportCase.touchHold(now)
    CS-->>W: HeldCaseContext(caseId, groupId, ownerId)
    W->>GS: applyModeration(groupId, action, actor.id)
    GS->>GR: findByIdForUpdate(groupId)
    GR-->>GS: Optional<Group> (PESSIMISTIC_WRITE)
    break Nhóm đã DELETED, đã HIDDEN, hoặc đã LOCKED khi gọi LOCK
        GS-->>W: ném BusinessException(CONFLICT)
        Note over W,HTTP: Giao dịch rollback cả touchHold, không ghi audit
        W-->>HTTP: 409 CONFLICT ProblemDetail
    end
    alt action == LOCK (Khóa nhóm, áp D-LOCK)
        GS->>G: lock()
        Note over GS,G: Đặt modState=LOCKED (vẫn đọc, khóa tạo mới/tham gia, mở khóa ở M11)
    else action == HIDE (Ẩn nhóm, bất khả nghịch)
        GS->>G: hide()
        Note over GS,G: Đặt modState=HIDDEN từ NORMAL hoặc LOCKED (không có bỏ ẩn)
    end
    GS-->>W: GroupModerationOutcome(groupId, action, modStateAfter)
    alt actor là ADMIN
        W->>AU: both(ModerationEntry(HIDE_GROUP/LOCK_GROUP), AdminEntry(HIDE_GROUP/LOCK_GROUP))
    else actor là MODERATOR
        W->>AU: moderation(ModerationEntry(HIDE_GROUP/LOCK_GROUP))
    end
    W->>W: commit giao dịch (JPA flush Group.modState, ReportCase.lastHolderActionAt, logs)
    W-->>C: GroupModerationResponse(caseId, groupId, action, modStateAfter, now)
    C-->>HTTP: 200 OK GroupModerationResponse
```

![Biểu đồ tuần tự phía server — ẩn nhóm và khóa nhóm trong vụ báo cáo](diagrams/m08-group-be-moderate-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/group-moderation {action, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, kiểm @Valid GroupModerationRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `moderateGroup(actor, caseId, action, reason)`
   - Ngữ cảnh: `Không chặn theo cờ tính năng GROUP_ENABLED (ARCH-001 §5.5)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(giao dịch viết)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `lockAndVerifyHeld(actor, caseId, GROUP, now)`
6. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
7. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `Optional<ReportCase> (PESSIMISTIC_WRITE)`
8. `CaseResolutionServiceImpl` → `CaseAccessGuard` — `requireHeldByActor(actor, reportCase, ownerSummary, now)`
9. `CaseAccessGuard` → `CaseResolutionServiceImpl` — `ném BusinessException(404 / 409)` · Nhánh `Không thấy, bị chặn phạm vi, đã đóng, tự nhả 30 phút hoặc người khác giữ`
10. `ModerationWorkflowServiceImpl` → `Client` — `404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả ProblemDetail`
11. `CaseResolutionServiceImpl` → `CaseResolutionServiceImpl` — `reportCase.touchHold(now)`
12. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `HeldCaseContext(caseId, groupId, ownerId)`
13. `ModerationWorkflowServiceImpl` → `GroupService` — `applyModeration(groupId, action, actor.id)`
14. `GroupService` → `GroupRepository` — `findByIdForUpdate(groupId)`
15. `GroupRepository` → `GroupService` — `Optional<Group> (PESSIMISTIC_WRITE)`
16. `GroupService` → `ModerationWorkflowServiceImpl` — `ném BusinessException(CONFLICT)` · Nhánh `Nhóm đã DELETED, đã HIDDEN, hoặc đã LOCKED khi gọi LOCK`
17. `ModerationWorkflowServiceImpl` → `Client` — `409 CONFLICT ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback cả touchHold, không ghi audit`
18. `GroupService` → `Group` — `lock()` · Nhánh `action == LOCK (Khóa nhóm, áp D-LOCK)`
   - Ngữ cảnh: `Đặt modState=LOCKED (vẫn đọc, khóa tạo mới/tham gia, mở khóa ở M11)`
19. `GroupService` → `Group` — `hide()` · Nhánh `action == HIDE (Ẩn nhóm, bất khả nghịch)`
   - Ngữ cảnh: `Đặt modState=HIDDEN từ NORMAL hoặc LOCKED (không có bỏ ẩn)`
20. `GroupService` → `ModerationWorkflowServiceImpl` — `GroupModerationOutcome(groupId, action, modStateAfter)`
21. `ModerationWorkflowServiceImpl` → `AuditService` — `both(ModerationEntry(HIDE_GROUP/LOCK_GROUP), AdminEntry(HIDE_GROUP/LOCK_GROUP))` · Nhánh `actor là ADMIN`
22. `ModerationWorkflowServiceImpl` → `AuditService` — `moderation(ModerationEntry(HIDE_GROUP/LOCK_GROUP))` · Nhánh `actor là MODERATOR`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch (JPA flush Group.modState, ReportCase.lastHolderActionAt, logs)`
24. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `GroupModerationResponse(caseId, groupId, action, modStateAfter, now)`
25. `ModerationWorkflowController` → `Client` — `200 OK GroupModerationResponse`

<!-- sequence-steps:end -->

---

## 6. Ma trận kiểm chứng kịch bản và trường hợp mức triển khai

### 6.1 Ma trận kiểm chứng kịch bản `SC-M08`

| Kịch bản / Nhánh | Nội dung kiểm chứng | Lớp / Cơ chế đáp ứng | Kết quả mong đợi |
|---|---|---|---|
| `SC-M08-002`, `SC-M08-003` | Hàng chờ lọc Nhóm, mở chi tiết nhóm + Owner + chỉ số tập trung 90 ngày, nhận xử lý vụ | `ReportQueueServiceImpl`, `GroupQueryService.findGroup`, `CaseAccessGuard` | Đầy đủ ngữ cảnh nhóm và Owner; xem chỉ đọc khi người khác giữ; nhận xử lý nguyên tử không ghi log. |
| `SC-M08-013` (`M1–M2`, `E1–E7`) | Ẩn nhóm từ `NORMAL` hoặc `LOCKED` (bất khả nghịch), chặn ẩn lại khi đã `HIDDEN` hoặc đã xóa mềm, tự nhả 30 phút, Admin ghi 2 log | `GroupService.applyModeration(HIDE)`, `Group.hide()`, `AuditService.both` | `modState = HIDDEN` (không có API bỏ ẩn); đã `HIDDEN` / `DELETED` → `409 CONFLICT`; tự nhả 30 phút → `409 CASE_NOT_HELD`. |
| `SC-M08-014` (`M1–M2`, `E1–E6`) | Khóa nhóm từ `NORMAL → LOCKED` (áp `D-LOCK`), chặn khóa nhóm đã `LOCKED` hoặc `HIDDEN`, tự nhả 30 phút, Admin ghi 2 log | `GroupService.applyModeration(LOCK)`, `Group.lock()`, `AuditService.both` | `modState = LOCKED`; đã `LOCKED`/`HIDDEN` → `409 CONFLICT`; Admin ghi đồng thời `ModerationLog` và `AdminLog`. |
| `SC-M08-008` (`E6`), `SC-M08-010` (`E12`) | Cảnh cáo / Ban Owner nhóm trong cùng vụ Nhóm | Ủy quyền `POST /warnings` & `POST /bans` ([M08_user-report](../M08_user-report/detail.md)) | Chế tài áp lên Owner; khi Ban Owner kích hoạt `OwnerSuccessionService.handleOwnerUnavailable` (`GAP-SC-M08-006`). |
| `SC-M08-005` (`E5`) | Kết luận vụ Nhóm `ACTION_TAKEN` / `DISMISSED` | `ModerationWorkflowServiceImpl.concludeCase`, `NotificationService` | Gửi `REPORT_RESULT` chung cho người báo cáo; `ACTION_TAKEN` gửi `REPORT_RESULT` chi tiết cho Owner với **`appealLink = null`** (`BR-M08-13`). |

### 6.2 Các trường hợp mức triển khai (`IMP-xx`)

| Mã | Tình huống kỹ thuật | Cơ chế xử lý | Trạng thái DB & UI |
|---|---|---|---|
| `IMP-GRP-01` | Cờ tính năng `GROUP_ENABLED` đang TẮT nhưng vẫn có vụ nhóm cần xử lý | Endpoint `/api/v1/mod/reports/{caseId}/group-moderation` và `GroupService.applyModeration` bỏ qua cờ `GROUP_ENABLED` (`ARCH-001` §5.5). | Mod/Admin vẫn ẩn hoặc khóa nhóm bình thường; người dùng thường vẫn bị chặn thao tác nhóm. |
| `IMP-GRP-02` | Owner bị ban trước khi Mod bấm `Khóa nhóm` trong cùng vụ và nhóm chỉ có 1 thành viên (đã bị M11 xóa mềm) | `GroupRepository.findByIdForUpdate` đọc thấy `group.status == DELETED` → ném `409 CONFLICT`. | Giao dịch rollback sạch; FE tải lại vụ chuyển sang trạng thái `deleted` (chỉ đọc bản lưu, tắt nút ẩn/khóa). |
| `IMP-GRP-03` | Hai thao tác đồng thời (`LOCK` và `HIDE`) trên cùng nhóm | Khóa bi quan theo thứ tự cố định `ReportCase` → `Group` (tránh deadlock). | Nếu `LOCK` commit trước thì `HIDE` tiếp theo vẫn hợp lệ (`LOCKED → HIDDEN`); nếu `HIDE` commit trước thì `LOCK` nhận `409 CONFLICT`. |
| `IMP-GRP-04` | `401 TOKEN_EXPIRED`, `403 FORBIDDEN` (đổi vai trò DB), `503 MAINTENANCE`, mất mạng sau commit | `RequestGateFilter` + `AccountGate` + `apiFetch.refreshOnce()`. | Xử lý đồng nhất như [M08_common §4.2](../M08_common/detail.md#42-chuẩn-lỗi-rfc-9457-applicationproblemjson-dùng-chung); mất mạng sau commit không giả định rollback. |
