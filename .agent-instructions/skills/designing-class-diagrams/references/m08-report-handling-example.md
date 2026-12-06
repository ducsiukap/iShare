<!-- [Vietnamese Doc] Ví dụ minh họa cách áp dụng skill. -->

# M08 — Ví dụ thiết kế tính năng xử lý báo cáo vi phạm

Ví dụ dùng biến thể báo cáo người dùng để minh họa cách đi từ phân tích đến report. Căn cứ nghiệp vụ gồm FR-M08, UC-M08-021 và SC-M08-004/005/008/010. Tên hàm, endpoint và mã lỗi trong ví dụ là đề xuất thiết kế. Đối chiếu nguồn trên checkout hiện tại trước khi áp dụng chúng.

## Một tính năng, bốn biến thể

Mod hoặc Admin mở hàng chờ, xem hồ sơ, nhận vụ, áp từng biện pháp phù hợp rồi kết luận. Mỗi lệnh biện pháp có thể commit khi vụ còn mở. Lệnh kết luận nhận kết quả và lý do. Nếu tài liệu kiến trúc mô tả gộp biện pháp vào lệnh kết luận, ghi mâu thuẫn và đề xuất sửa kiến trúc theo hành vi của scenario.

| Biến thể | Điểm làm thay đổi thiết kế |
|---|---|
| Bài viết | Ẩn hoặc xét bài bị AI gắn cờ. M03 sở hữu trạng thái bài; kết quả ẩn có đường khiếu nại. |
| Bình luận | Ẩn hoặc xét bình luận do AI ẩn. M04 sở hữu trạng thái; kết quả ẩn bình luận không có đường khiếu nại. |
| Người dùng | Cảnh cáo hoặc ban. M08 lưu chế tài, M01 đổi trạng thái tài khoản khi cần. |
| Nhóm | Ẩn hoặc khóa nhóm. M11 sở hữu trạng thái nhóm; Owner là người bị báo cáo. |

```text
class-design/M08-report-handling/
├── M08_common/
│   ├── detail.md
│   └── diagrams/
├── M08_post-report/
├── M08_comment-report/
├── M08_user-report/
│   ├── analysis-design.md
│   ├── detail.md
│   ├── report.md
│   └── diagrams/
└── M08_group-report/
```

Mỗi biến thể có đủ ba tài liệu và sơ đồ riêng như thư mục `M08_user-report/`. Phần chung giữ một mô hình phân tích, một sơ đồ lớp client và các giai đoạn dùng lại. Sơ đồ lớp server của mỗi biến thể mô tả đủ lớp tham gia vào thiết kế của biến thể đó.

## Phân tích và thiết kế tĩnh

1. Từ SC-M08-004, xác định ba lớp biên logic cho hàng chờ, chi tiết vụ và hộp xác nhận. Hộp xác nhận dùng lại cho biện pháp và kết luận vì vẫn ở cùng trang chi tiết.
2. Duyệt thuộc tính của từng lớp biên. Hàng chờ có bảng vụ vừa `out` vừa `sub`. Chi tiết hiển thị hồ sơ và người giữ (`out`), có nút nhận vụ (`sub`). Hộp thoại nhận lựa chọn và lý do (`in`), xác nhận gửi lệnh (`sub`).
3. Dẫn thao tác và owner từ các thành phần đó. `claimCase(actor, caseId)` trả người giữ và thời hạn nên `ReportCase` sở hữu bất biến giữ vụ. `warnSubject(actor, caseId, userId, reason)` trả cảnh cáo mới hoặc dấu yêu cầu ban. `Warning` sở hữu dữ liệu của cảnh cáo, `ReportCase` sở hữu cờ yêu cầu ban, còn workflow điều phối giao dịch và thông báo.
4. Vẽ quan hệ logic. Một vụ chứa một hoặc nhiều báo cáo và trỏ đúng một đích phù hợp với `targetType`.

![Sơ đồ lớp phân tích dùng chung M08](diagrams/M08-00-analysis-classes.svg)

| Mục thiết kế | Áp dụng cho nhánh cảnh cáo |
|---|---|
| Lớp client | `ModReportCasePage` dựng `CaseHoldBar`, `CaseActionPanel` và `CaseDecisionDialog`. ID vụ lấy từ route. Dialog dùng lý do nhập từ `TextArea`; trạng thái gửi và lỗi thuộc mutation hiện hành. `AdministrationApi` gọi `SharedApi.apiFetch`. |
| Controller và workflow | `ModerationWorkflowController.warn` lấy actor từ phiên và ID vụ từ path. `ModerationWorkflowServiceImpl.warnInCase` kiểm quyền giữ vụ và mở giao dịch. |
| Service, repository và entity | `SanctionServiceImpl.warn` kiểm đối tượng, đọc trạng thái cảnh cáo có khóa qua `AccountService` và gọi factory `Warning.issuedByStaff` khi đủ điều kiện. `WarningRepository.save` lưu cảnh cáo được tạo. `ReportCase` giữ trạng thái vụ. |

## Detail triển khai

| Đường đi | Call và hiệu ứng |
|---|---|
| Client → HTTP | Dialog gửi `onSubmit(input)` qua trang, feature API và `apiFetch` tới `POST /api/v1/mod/reports/{caseId}/warnings`. |
| Cảnh cáo thành công | Service tạo `Warning` qua factory rồi lưu. Cổng tài khoản cập nhật mức cảnh cáo; workflow ghi thông báo, làm mới mốc giữ và commit. Controller trả `201`. |
| SC-M08-008 E10 | Khi người bị cảnh cáo đã ở mức HEAVY, service trả `EscalatedToBanRequest`. Workflow gọi `ReportCase.markBanRequest()` và cập nhật mốc giữ, sau đó commit. Controller trả `409 WARNING_LEVEL_HEAVY`. Client tải lại vụ và gợi ý mở hộp Ban. Ca kiểm tra xác nhận cờ đã lưu, vụ vẫn OPEN, số cảnh cáo không tăng và chưa có ban mới. |
| Kết luận | Mod gửi một lệnh riêng theo SC-M08-005. Service kiểm biện pháp đã áp, gọi `ReportCase.resolve(...)`, ghi audit và chuẩn bị dữ kiện thông báo. Người báo cáo nhận kết quả chung. Khi Có xử lý, người bị báo cáo nhận lý do kết luận và mức xử lý theo hợp đồng M07. |

Sơ đồ client dừng tại participant `Server`. Sơ đồ server đi từ controller đến service, factory hoặc hàm Entity, rồi đến lưu hoặc flush và kết quả HTTP. Chữ ký và thứ tự gọi trong sơ đồ phải khớp với detail của lần thiết kế.

## Report 5.x.2 và 5.x.3

### 5.x.2. Biểu đồ lớp

Phía client dùng chung bốn biến thể.

![Sơ đồ lớp client dùng chung M08](diagrams/M08-00-client-classes.svg)

Phía server tập trung vào lớp tham gia xử lý vụ báo cáo người dùng.

![Sơ đồ lớp server cho biến thể báo cáo người dùng](diagrams/M08-03-server-classes.svg)

### 5.x.3. Biểu đồ tuần tự

Đây là trích đoạn bước áp biện pháp. Report của một luồng hoàn chỉnh nhúng cả các bước mở/nhận vụ và kết luận, sử dụng chung SVG ở những bước giống nhau.

#### Phía client

```mermaid
sequenceDiagram
    autonumber
    actor M as Mod/Admin
    participant AP as CaseActionPanel
    participant P as ModReportCasePage
    participant D as CaseDecisionDialog
    participant A as AdministrationApi
    participant H as SharedApi.apiFetch
    participant S as Server

    M->>AP: Chọn biện pháp
    AP->>P: onCommand(kind, preset)
    P->>P: setDialog(new DecisionDialogState(kind, preset))
    P->>D: render(kind, preset)
    M->>D: Nhập lý do và lựa chọn
    alt Lý do rỗng hoặc thiếu lựa chọn
        Note over D: Trạng thái validation, chặn gửi
    else Hợp lệ
        D->>D: parseDialogInput(kind, value, reason.trim)
        D->>P: onSubmit(input)
        P->>P: setBusy(true), clearCommandError()
        P->>A: execute selected feature API method(id, input)
        A->>H: apiFetch('/mod/reports/' + id + '/' + command, POST, body)
        H->>S: POST /api/v1/mod/reports/{id}/{command}
        alt 200 hoặc 201
            S-->>H: MeasureResponse
            H-->>A: decoded command response
            A-->>P: MeasureView
            P->>D: close()
            P->>P: invalidateCaseQueries(caseId), showSuccessToast(result)
        else 409 CASE_NOT_HELD hoặc CASE_ALREADY_RESOLVED
            S-->>H: problem+json
            P->>D: close()
            Note over P: Tải lại vụ, nhắc nhận lại
        else 409 WARNING_LEVEL_HEAVY
            S-->>H: problem+json (isBanRequest)
            P->>P: Tải lại vụ, mở sẵn hộp ban
        else 400, 403 hoặc 409 về trạng thái biện pháp
            S-->>H: problem+json
            H-->>A: ApiError(code)
            A-->>P: ApiError(code)
            P->>D: showFieldOrCommandError(code)
            Note over D: Giữ hộp và nội dung đã nhập
        end
        P->>P: finally setBusy(false)
    end
```

![Biểu đồ tuần tự phía client — áp một biện pháp](diagrams/M08-00-fe-measure-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `CaseActionPanel` — `Chọn biện pháp`
2. `CaseActionPanel` → `ModReportCasePage` — `onCommand(kind, preset)`
3. `ModReportCasePage` → `ModReportCasePage` — `setDialog(new DecisionDialogState(kind, preset))`
4. `ModReportCasePage` → `CaseDecisionDialog` — `render(kind, preset)`
5. `Mod/Admin` → `CaseDecisionDialog` — `Nhập lý do và lựa chọn`
   - Ngữ cảnh: Nhánh `Lý do rỗng hoặc thiếu lựa chọn` · `Trạng thái validation, chặn gửi`
6. `CaseDecisionDialog` → `CaseDecisionDialog` — `parseDialogInput(kind, value, reason.trim)` · Nhánh `Hợp lệ`
7. `CaseDecisionDialog` → `ModReportCasePage` — `onSubmit(input)`
8. `ModReportCasePage` → `ModReportCasePage` — `setBusy(true), clearCommandError()`
9. `ModReportCasePage` → `AdministrationApi` — `execute selected feature API method(id, input)`
10. `AdministrationApi` → `SharedApi.apiFetch` — `apiFetch('/mod/reports/' + id + '/' + command, POST, body)`
11. `SharedApi.apiFetch` → `Server` — `POST /api/v1/mod/reports/{id}/{command}`
12. `Server` → `SharedApi.apiFetch` — `MeasureResponse` · Nhánh `Hợp lệ` → `200 hoặc 201`
13. `SharedApi.apiFetch` → `AdministrationApi` — `decoded command response`
14. `AdministrationApi` → `ModReportCasePage` — `MeasureView`
15. `ModReportCasePage` → `CaseDecisionDialog` — `close()`
16. `ModReportCasePage` → `ModReportCasePage` — `invalidateCaseQueries(caseId), showSuccessToast(result)`
17. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `Hợp lệ` → `409 CASE_NOT_HELD hoặc CASE_ALREADY_RESOLVED`
18. `ModReportCasePage` → `CaseDecisionDialog` — `close()`
   - Ngữ cảnh: `Tải lại vụ, nhắc nhận lại`
19. `Server` → `SharedApi.apiFetch` — `problem+json (isBanRequest)` · Nhánh `Hợp lệ` → `409 WARNING_LEVEL_HEAVY`
20. `ModReportCasePage` → `ModReportCasePage` — `Tải lại vụ, mở sẵn hộp ban`
21. `Server` → `SharedApi.apiFetch` — `problem+json` · Nhánh `Hợp lệ` → `400, 403 hoặc 409 về trạng thái biện pháp`
22. `SharedApi.apiFetch` → `AdministrationApi` — `ApiError(code)`
23. `AdministrationApi` → `ModReportCasePage` — `ApiError(code)`
24. `ModReportCasePage` → `CaseDecisionDialog` — `showFieldOrCommandError(code)`
   - Ngữ cảnh: `Giữ hộp và nội dung đã nhập`
25. `ModReportCasePage` → `ModReportCasePage` — `finally setBusy(false)` · Nhánh `Hợp lệ`

<!-- sequence-steps:end -->

#### Phía server

```mermaid
sequenceDiagram
    autonumber
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant G as CaseGuard
    participant S as SanctionServiceImpl
    participant P as SanctionPolicy
    participant A as AccountService
    participant R as WarningRepository
    participant L as CaseAudit
    participant N as NotificationService
    participant E as ReportCase
    participant F as Warning
    participant UQ as UserQueryService
    participant HTTP as Client
    HTTP->>C: POST /api/v1/mod/reports/{caseId}/warnings
    C->>C: currentUser(principal), bind caseId, validate WarnRequest
    C->>W: warnInCase(actor, caseId, userId, reason)
    W->>W: tx.execute(writeCommand)
    W->>G: lockHeld(actor, caseId)
    G-->>W: HeldCase(entity, target, now) hoặc BusinessException
    break Không thấy, đã kết luận hoặc mất quyền giữ
        W-->>C: rollback và BusinessException(code)
        C-->>HTTP: ProblemDetail 404 hoặc 409
    end
    W->>W: requireWarnTarget(h, userId)
    break Người nhận chế tài hoặc lý do không hợp lệ
        W-->>C: rollback và BusinessException(code)
        C-->>HTTP: 400 ProblemDetail
    end
    W->>S: warn(actor, userId, reason, caseId, kind, contentId)
    S->>UQ: findSummary(userId)
    UQ-->>S: UserSummary
    S->>P: requireSanctionable(actor, target)
    break Actor không đủ quyền cảnh cáo target
        S-->>W: BusinessException(SANCTION_FORBIDDEN)
        W-->>C: rollback và BusinessException
        C-->>HTTP: 403 ProblemDetail
    end
    S->>A: lockWarningStatus(userId)
    A-->>S: count, probationEndsAt
    alt levelFor(count) = HEAVY
        S-->>W: EscalatedToBanRequest
        W->>E: markBanRequest()
        W->>G: touch(h)
        G->>E: setLastHolderActionAt(h.now())
        Note over W,E: JPA flush entity managed
        W->>W: commit và flush ReportCase
        W-->>C: EscalatedToBanRequest
        C->>C: mapWarningLevelHeavy(caseId, userId, isBanRequest = true)
        C-->>HTTP: 409 ProblemDetail WARNING_LEVEL_HEAVY
    else
        S->>P: levelFor(count+1), probationFor(level)
        S->>F: issuedByStaff(userId, actorId, caseId, reason, now, level, postId, commentId)
        F-->>S: Warning với ACTIVE, caseId, actorId, subjectId, reason, level, issuedAt
        S->>R: save(warning)
        R-->>S: Warning managed với warningId
        S->>A: applyWarningStatus(userId, count+1, end)
        S->>L: log(WARN)
        S-->>W: Warned(warningId, userId, count + 1, level, end)
        W->>N: notify(userId, WARNING_ISSUED, refs)
        W->>G: touch(h)
        G->>E: setLastHolderActionAt(h.now())
        Note over W,E: JPA flush entity managed
        W->>W: commit và flush entity managed
        W-->>C: Warned(warningId, userId, count, level, probationEndsAt)
        C->>C: toWarningIssuedResponse(result)
        C-->>HTTP: 201 WarningIssuedResponse
    end
```

![Biểu đồ tuần tự phía server — lệnh cảnh cáo](diagrams/M08-03-warn-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/warnings`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `currentUser(principal), bind caseId, validate WarnRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `warnInCase(actor, caseId, userId, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(writeCommand)`
5. `ModerationWorkflowServiceImpl` → `CaseGuard` — `lockHeld(actor, caseId)`
6. `CaseGuard` → `ModerationWorkflowServiceImpl` — `HeldCase(entity, target, now) hoặc BusinessException`
7. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `rollback và BusinessException(code)` · Nhánh `Không thấy, đã kết luận hoặc mất quyền giữ`
8. `ModerationWorkflowController` → `Client` — `ProblemDetail 404 hoặc 409`
9. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `requireWarnTarget(h, userId)`
10. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `rollback và BusinessException(code)` · Nhánh `Người nhận chế tài hoặc lý do không hợp lệ`
11. `ModerationWorkflowController` → `Client` — `400 ProblemDetail`
12. `ModerationWorkflowServiceImpl` → `SanctionServiceImpl` — `warn(actor, userId, reason, caseId, kind, contentId)`
13. `SanctionServiceImpl` → `UserQueryService` — `findSummary(userId)`
14. `UserQueryService` → `SanctionServiceImpl` — `UserSummary`
15. `SanctionServiceImpl` → `SanctionPolicy` — `requireSanctionable(actor, target)`
16. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `BusinessException(SANCTION_FORBIDDEN)` · Nhánh `Actor không đủ quyền cảnh cáo target`
17. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `rollback và BusinessException`
18. `ModerationWorkflowController` → `Client` — `403 ProblemDetail`
19. `SanctionServiceImpl` → `AccountService` — `lockWarningStatus(userId)`
20. `AccountService` → `SanctionServiceImpl` — `count, probationEndsAt`
21. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `EscalatedToBanRequest` · Nhánh `levelFor(count) = HEAVY`
22. `ModerationWorkflowServiceImpl` → `ReportCase` — `markBanRequest()`
23. `ModerationWorkflowServiceImpl` → `CaseGuard` — `touch(h)`
24. `CaseGuard` → `ReportCase` — `setLastHolderActionAt(h.now())`
25. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit và flush ReportCase`
   - Ngữ cảnh: `JPA flush entity managed`
26. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `EscalatedToBanRequest`
27. `ModerationWorkflowController` → `ModerationWorkflowController` — `mapWarningLevelHeavy(caseId, userId, isBanRequest = true)`
28. `ModerationWorkflowController` → `Client` — `409 ProblemDetail WARNING_LEVEL_HEAVY`
29. `SanctionServiceImpl` → `SanctionPolicy` — `levelFor(count+1), probationFor(level)` · Nhánh `Nhánh còn lại`
30. `SanctionServiceImpl` → `Warning` — `issuedByStaff(userId, actorId, caseId, reason, now, level, postId, commentId)`
31. `Warning` → `SanctionServiceImpl` — `Warning với ACTIVE, caseId, actorId, subjectId, reason, level, issuedAt`
32. `SanctionServiceImpl` → `WarningRepository` — `save(warning)`
33. `WarningRepository` → `SanctionServiceImpl` — `Warning managed với warningId`
34. `SanctionServiceImpl` → `AccountService` — `applyWarningStatus(userId, count+1, end)`
35. `SanctionServiceImpl` → `CaseAudit` — `log(WARN)`
36. `SanctionServiceImpl` → `ModerationWorkflowServiceImpl` — `Warned(warningId, userId, count + 1, level, end)`
37. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(userId, WARNING_ISSUED, refs)`
38. `ModerationWorkflowServiceImpl` → `CaseGuard` — `touch(h)`
39. `CaseGuard` → `ReportCase` — `setLastHolderActionAt(h.now())`
40. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit và flush entity managed`
   - Ngữ cảnh: `JPA flush entity managed`
41. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `Warned(warningId, userId, count, level, probationEndsAt)`
42. `ModerationWorkflowController` → `ModerationWorkflowController` — `toWarningIssuedResponse(result)`
43. `ModerationWorkflowController` → `Client` — `201 WarningIssuedResponse`

<!-- sequence-steps:end -->
