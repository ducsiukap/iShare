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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang hàng chờ hoặc lọc vụ Nhóm:** Mod hoặc Admin truy cập `/mod/reports` (`SCR-M08-02`) hoặc đổi bộ lọc `Đối tượng = Nhóm`, `Nguồn` hay chuyển trang để tìm vụ nhóm cần xử lý.
2. **Đọc tham số lọc từ URL:** `ModReportsPage` đọc `targetType`, `source` và `page` từ query params nhằm bảo toàn ngữ cảnh lọc khi điều hướng qua lại.
3. **Gọi API tải danh sách vụ mở:** `ModReportsPage` gọi `AdministrationApi.getReportCases(filter)` để nạp các vụ đang `OPEN` xếp ưu tiên giảm dần.
4. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ tham số truy vấn xuống `SharedApi.apiFetch`.
5. **Gửi request HTTP sang máy chủ:** `SharedApi.apiFetch` gắn `Authorization` token hiện hành và gửi `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20` tới `Server`.
6. **Nhánh `401 TOKEN_EXPIRED` — access token hết hạn:** Khi access token hết hạn 1 giờ, `Server` trả `401 problem+json` kèm mã `TOKEN_EXPIRED`.
7. **Tự động làm mới phiên một lần:** `SharedApi.apiFetch` gọi `AuthStore.refreshOnce()` để đổi cặp token mới bằng cookie refresh token.
8. **Nhận xác nhận có access token mới:** `AuthStore` lưu access token mới và trả `true` về cho `SharedApi.apiFetch`.
9. **Gửi lại yêu cầu đọc hàng chờ:** `SharedApi.apiFetch` tự động phát lại `GET /api/v1/mod/reports` với token mới.
10. **Nhánh `200 OK` — nhận trang dữ liệu hàng chờ:** `Server` trả `PagedResult<CaseRowView>` gồm danh sách vụ mở, điểm ưu tiên và trạng thái giữ vụ.
11. **Giải mã dữ liệu phân trang:** `SharedApi.apiFetch` parse JSON thành đối tượng trang chuẩn hóa trả về `AdministrationApi`.
12. **Trả danh sách vụ cho màn hình:** `AdministrationApi` chuyển `CaseRowView[]` và `totalItems` về `ModReportsPage`.
13. **Hiển thị bảng hàng chờ hoặc trạng thái rỗng:** `ModReportsPage` render `DataTable` danh sách vụ hoặc `EmptyState` nếu không có vụ khớp bộ lọc.
14. **Nhánh lỗi `403 FORBIDDEN` hoặc `503 MAINTENANCE`:** Khi bị thu hồi quyền kiểm duyệt hoặc hệ thống bảo trì (chặn Mod), `Server` trả `problem+json`.
15. **Xử lý lỗi quyền hoặc bảo trì trên giao diện:** `SharedApi.apiFetch` ném `ApiError(code)` hoặc phát `emitGlobal` để chuyển sang `ErrorState` hoặc `AppGate MaintenancePage`.
16. **Chọn vụ Nhóm cần điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ.
17. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` gọi `navigate('/mod/reports/81')` mở `ModReportCasePage` (`SCR-M08-03`).
18. **Gọi API đọc chi tiết vụ Nhóm:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để nạp hồ sơ nhóm, thông tin Owner hiện tại, danh sách báo cáo và chỉ số tập trung 90 ngày.
19. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` chuyển đường dẫn `/mod/reports/81` xuống `SharedApi.apiFetch`.
20. **Gửi request đọc chi tiết vụ tới máy chủ:** `SharedApi.apiFetch` gửi `GET /api/v1/mod/reports/81` tới `Server`.
21. **Nhánh `200 OK` — nhận `CaseDetailView`:** `Server` trả `200 OK` chứa hồ sơ nhóm (`NORMAL` / `LOCKED` / `HIDDEN` / `DELETED`), thẻ Owner, lịch sử và `holdState`.
22. **Giải mã chi tiết vụ:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
23. **Đưa dữ liệu chi tiết về trang điều tra:** `AdministrationApi` trả `CaseDetailView` cho `ModReportCasePage`.
24. **Render thanh trạng thái giữ vụ (`CaseHoldBar`):** `ModReportCasePage` truyền `holdState` và `holderName` cho `CaseHoldBar` (`HELD_BY_OTHER` chỉ đọc và ẩn `CaseActionPanel`, `RESOLVED` hiển thị khối kết luận đã lưu).
25. **Nhánh `holdState = UNHELD` — bấm Nhận xử lý:** Khi vụ chưa có người giữ hợp lệ, Mod/Admin bấm nút **Nhận xử lý** trên `CaseHoldBar`.
26. **Chuyển sự kiện nhận xử lý về trang cha:** `CaseHoldBar` gọi `onClaim()` báo cho `ModReportCasePage`.
27. **Khóa nút trong lúc gửi lệnh:** `ModReportCasePage` gọi `setClaimBusy(true)` tránh gửi lặp.
28. **Gọi hàm nghiệp vụ nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)`.
29. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)`.
30. **Gửi request nhận vụ lên máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/81/claim` tới `Server`.
31. **Nhánh thành công `200 OK`:** `Server` gán quyền giữ vụ nguyên tử (không ghi `ModerationLog`) và trả `ClaimResponse`.
32. **Giải mã `ClaimResponse`:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
33. **Trả kết quả nhận vụ về trang:** `AdministrationApi` chuyển `ClaimResponse` về `ModReportCasePage`.
34. **Mở khóa khung biện pháp cho nhóm:** `ModReportCasePage` gọi `clearReleasedNotice()`, `invalidateCaseQueries(81)` (mở `Ẩn nhóm`, `Khóa nhóm`, `Cảnh cáo Owner`, `Ban Owner`) và `showToast(success)`.
35. **Nhánh tranh chấp `409` khi nhận vụ:** Nếu người khác vừa nhận vụ (`CASE_HELD_BY_OTHER`) hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
36. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
37. **Truyền lỗi `409` về trang chi tiết:** `AdministrationApi` ném `ApiError(code)` lên `ModReportCasePage`.
38. **Đồng bộ lại trạng thái thực tế của vụ:** `ModReportCasePage` gọi `invalidateCaseQueries(81)` và hiện `Toast` cảnh báo.
39. **Giải phóng trạng thái bận:** `ModReportCasePage` luôn chạy `finally setClaimBusy(false)`.
40. **Nhánh `404 NOT_FOUND` khi mở chi tiết:** Nếu vụ không tồn tại hoặc bị chặn theo phạm vi truy cập (`GAP-SC-M08-004`), `Server` trả `404 problem+json`.
41. **Hiển thị trang không tìm thấy:** `SharedApi.apiFetch` ném `ApiError(NOT_FOUND)` về `ModReportCasePage` để hiển thị `ErrorState` (`SCR-SHARED-04 not-found`).

<!-- sequence-steps:authored:end -->

![Biểu đồ tuần tự phía client — mở hộp thoại biện pháp và kết luận vụ](../M08_common/diagrams/m08-common-fe-measure-conclude-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn biện pháp xử lý nhóm hoặc kết luận vụ:** Khi đang giữ vụ, Mod/Admin bấm `Ẩn nhóm`, `Khóa nhóm`, `Cảnh cáo Owner`, `Ban Owner`, `Cảnh cáo người báo cáo ác ý` hoặc nút **Kết luận** trên `CaseActionPanel`.
2. **Gửi mã lệnh lên trang chi tiết:** `CaseActionPanel` gọi `onCommand(kind, preset)` gửi thao tác và giá trị chọn sẵn (`HIDE` / `LOCK` hoặc hướng kết luận) lên `ModReportCasePage`.
3. **Lưu ngữ cảnh hộp thoại:** `ModReportCasePage` gọi `setDialogState(kind, preset)` để chuẩn bị mở hộp thoại xác nhận.
4. **Mở hộp thoại `CaseDecisionDialog` (`SCR-M08-04`):** `ModReportCasePage` render `CaseDecisionDialog` với `open = true`, `kind` và `preset` (hiển thị cảnh báo bất khả nghịch cho `Ẩn nhóm` hoặc hiệu lực `D-LOCK` cho `Khóa nhóm`).
5. **Nhập lý do và xác nhận:** Mod/Admin chọn hình thức/đối tượng (nếu có), nhập lý do và bấm nút xác nhận.
6. **Kiểm tra dữ liệu cục bộ:** `CaseDecisionDialog` chạy `validateInput(kind, selectedOption, reason.trim)` kiểm tra các trường bắt buộc trước khi gửi HTTP.
7. **Nhánh thiếu dữ liệu bắt buộc:** Nếu thiếu lý do hoặc lựa chọn bắt buộc, `CaseDecisionDialog` đặt `setFieldError("Vui lòng nhập lý do")`, giữ hộp thoại và chặn gửi yêu cầu.
8. **Nhánh hợp lệ — gửi payload lên trang cha:** `CaseDecisionDialog` gọi `onSubmit(input)` đưa dữ liệu hợp lệ về `ModReportCasePage`.
9. **Khóa thao tác trong lúc gửi:** `ModReportCasePage` đặt `setIsMutating(true)` và xóa lỗi cũ (`setCommandError(null)`).
10. **Gọi hàm API tương ứng:** `ModReportCasePage` gọi `AdministrationApi.moderateGroup`, `warnInCase`, `banInCase` hoặc `concludeCase`.
11. **Đóng gói yêu cầu `POST`:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)`.
12. **Gửi lệnh sang máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/{caseId}/{command}` tới `Server`.
13. **Nhánh thành công `200 OK` hoặc `201 Created`:** Máy chủ commit độc lập lệnh nhóm (hoặc kết luận vụ) và trả `GroupModerationResponse` / `CaseConcludedResponse`.
14. **Giải mã kết quả phản hồi:** `SharedApi.apiFetch` parse JSON trả về `AdministrationApi`.
15. **Trả kết quả về trang chi tiết:** `AdministrationApi` chuyển `result` về `ModReportCasePage`.
16. **Đóng hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
17. **Làm mới dữ liệu vụ và báo thành công:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(success)` (ẩn/khóa nhóm xong vụ vẫn `OPEN` với nhãn `Đã áp dụng`, kết luận xong chuyển `concluded`).
18. **Nhánh `409 BAN_REQUIRED` (committed non-2xx):** Khi cảnh cáo Owner đang ở mức `HEAVY`, máy chủ đã commit `is_ban_request = true` rồi trả `409 problem+json (BAN_REQUIRED)`.
19. **Đóng gói `ApiError(BAN_REQUIRED)`:** `SharedApi.apiFetch` trả lỗi cho `AdministrationApi`.
20. **Chuyển lỗi lên trang chi tiết:** `AdministrationApi` truyền `ApiError(BAN_REQUIRED)` lên `ModReportCasePage`.
21. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
22. **Tải lại vụ bật banner `Yêu cầu ban`:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(warning)`, gợi ý mở hộp Ban Owner.
23. **Nhánh `409` mất quyền giữ hoặc vụ đã đóng:** Khi vụ tự nhả sau 30 phút (`CASE_NOT_HELD`), người khác đã nhận (`CASE_HELD_BY_OTHER`), hoặc vụ đã đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
24. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` trả `ApiError(code)` về `AdministrationApi`.
25. **Truyền lỗi lên trang:** `AdministrationApi` báo `ApiError(code)` lên `ModReportCasePage`.
26. **Đóng hộp thoại hiện tại:** `ModReportCasePage` gọi `CaseDecisionDialog.close()`.
27. **Chuyển giao diện về đúng trạng thái vụ:** `ModReportCasePage` đặt `setWasReleasedNotice(code == CASE_NOT_HELD)` và gọi `invalidateCaseQueries(caseId)` để hiện `released`, `held-by-other` hoặc `concluded`.
28. **Nhánh lỗi kiểm tra hoặc xung đột trạng thái (`400`/`403`/`409 CONFLICT`):** Khi thiếu lý do, sai quyền hoặc nhóm đã `HIDDEN` / đã `LOCKED` / đã `DELETED`, `Server` trả `problem+json`.
29. **Giải mã mã lỗi và danh sách lỗi trường:** `SharedApi.apiFetch` trả `ApiError(code, errors)` cho `AdministrationApi`.
30. **Chuyển lỗi về trang chi tiết:** `AdministrationApi` đưa `ApiError(code, errors)` lên `ModReportCasePage`.
31. **Hiển thị lỗi ngay trên hộp thoại:** `ModReportCasePage` gọi `CaseDecisionDialog.showFieldOrServerError(code, errors)` giữ nguyên hộp thoại và lý do đã nhập.
32. **Giải phóng trạng thái đang gửi:** `ModReportCasePage` chạy `finally setIsMutating(false)` ở mọi nhánh.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kiểm duyệt nhóm:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/group-moderation` kèm `{ action, reason }` (`LOCK` hoặc `HIDE`) tới `ModerationWorkflowController`.
2. **Đọc người thao tác và kiểm hợp lệ đầu vào:** `ModerationWorkflowController` lấy `CurrentUser` và kiểm `@Valid GroupModerationRequest` (`action ∈ {HIDE, LOCK}`, `reason` không rỗng); endpoint này bỏ qua cờ tính năng `GROUP_ENABLED` để kiểm duyệt luôn vận hành (`ARCH-001` §5.5).
3. **Chuyển lệnh vào tầng workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.moderateGroup(actor, caseId, action, reason)`.
4. **Mở giao dịch viết nguyên tử:** `ModerationWorkflowServiceImpl` thực thi `tx.execute(...)` gói toàn bộ việc khóa vụ, khóa nhóm, đổi `modState` và ghi nhật ký vào một giao dịch PostgreSQL.
5. **Khóa và xác minh quyền giữ vụ Nhóm:** `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.lockAndVerifyHeld(actor, caseId, GROUP, now)`.
6. **Khóa bi quan bản ghi `ReportCase`:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)` theo thứ tự khóa cố định `ReportCase` trước `Group` để tránh deadlock.
7. **Nhận thực thể `ReportCase` đã khóa:** `ReportCaseRepository` trả `Optional<ReportCase>` managed dưới khóa `PESSIMISTIC_WRITE`.
8. **Kiểm tra phạm vi và hạn giữ 30 phút:** `CaseResolutionServiceImpl` gọi `CaseAccessGuard.requireHeldByActor(actor, reportCase, ownerSummary, now)` kiểm tra tồn tại, phạm vi vụ nhóm (`GAP-SC-M08-004`), trạng thái `OPEN`, đúng người giữ và chưa quá 30 phút.
9. **Nhánh không hợp lệ về vụ hoặc quyền giữ:** Nếu vụ không thấy, bị chặn phạm vi, đã đóng, tự nhả sau 30 phút (`CASE_NOT_HELD`) hoặc bị người khác giữ (`CASE_HELD_BY_OTHER`), `CaseAccessGuard` ném `BusinessException(404 / 409)`.
10. **Rollback và trả `404` / `409 ProblemDetail`:** Ngoại lệ làm rollback toàn bộ giao dịch và `ApiExceptionHandler` trả `ProblemDetail` về `Client`.
11. **Gia hạn mốc giữ vụ:** Khi hợp lệ, `CaseResolutionServiceImpl` gọi `reportCase.touchHold(now)` làm mới `lastHolderActionAt`.
12. **Trả ngữ cảnh vụ đã khóa:** `CaseResolutionServiceImpl` trả `HeldCaseContext(caseId, groupId, ownerId)` cho `ModerationWorkflowServiceImpl`.
13. **Ủy thác đổi trạng thái nhóm sang module `group`:** `ModerationWorkflowServiceImpl` gọi `GroupService.applyModeration(groupId, action, actor.id)` tuân thủ ranh giới tầng `ARCH-001` §5.2.
14. **Khóa bi quan bản ghi `Group`:** `GroupService` gọi `GroupRepository.findByIdForUpdate(groupId)` để tuần tự hóa các thao tác đồng thời (`LOCK` và `HIDE`) trên cùng nhóm.
15. **Nhận thực thể `Group` đã khóa:** `GroupRepository` trả `Optional<Group>` managed dưới khóa `PESSIMISTIC_WRITE`.
16. **Nhánh trạng thái nhóm không cho phép chuyển:** Nếu nhóm đã `DELETED`, đã `HIDDEN`, hoặc đã `LOCKED` khi gọi `LOCK`, `GroupService` ném `BusinessException(CONFLICT)`.
17. **Rollback toàn bộ kể cả `touchHold`:** Giao dịch rollback sạch (không giữ `touchHold`, không ghi nhật ký) và `ApiExceptionHandler` trả `409 CONFLICT ProblemDetail` về `Client`.
18. **Nhánh `action == LOCK` — khóa nhóm áp `D-LOCK`:** `GroupService` gọi `Group.lock()` chuyển `modState` từ `NORMAL` sang `LOCKED` (vẫn đọc được, khóa tạo mới/tham gia, có thể mở khóa tại quản lý nhóm M11).
19. **Nhánh `action == HIDE` — ẩn nhóm bất khả nghịch:** `GroupService` gọi `Group.hide()` chuyển `modState` từ `NORMAL` hoặc `LOCKED` sang `HIDDEN` (bất khả nghịch, không có thao tác bỏ ẩn).
20. **Trả kết quả kiểm duyệt nhóm về workflow:** `GroupService` trả `GroupModerationOutcome(groupId, action, modStateAfter)` cho `ModerationWorkflowServiceImpl`.
21. **Ghi nhật ký khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(HIDE_GROUP/LOCK_GROUP), AdminEntry(HIDE_GROUP/LOCK_GROUP))` lưu đồng thời `ModerationLog` và `AdminLog`.
22. **Ghi nhật ký khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(HIDE_GROUP/LOCK_GROUP))` lưu `ModerationLog`.
23. **Commit giao dịch nguyên tử:** `TransactionTemplate` commit; Hibernate dirty-checking flush `Group.modState`, `ReportCase.lastHolderActionAt` và các bản ghi log xuống DB (vụ vẫn `OPEN`).
24. **Trả DTO kết quả về controller:** `ModerationWorkflowServiceImpl` trả `GroupModerationResponse(caseId, groupId, action, modStateAfter, now)` về `ModerationWorkflowController`.
25. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK GroupModerationResponse` cho `Client` để đóng hộp thoại và cập nhật mục `Đã áp dụng`.

<!-- sequence-steps:authored:end -->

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
