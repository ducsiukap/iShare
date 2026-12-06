<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh — biến thể vụ báo cáo tài khoản. Bản nháp. -->

# M08-03 — Xử lý vụ báo cáo tài khoản: kết quả phân tích và thiết kế tĩnh

**Biến thể đã xác nhận.** Vụ có `targetType = USER`. Biến thể tách riêng vì các điểm sau:
- Không có biện pháp nội dung. Chỉ có Cảnh cáo, Ban và Ban vĩnh viễn; Mod, Admin không gỡ hay sửa avatar, bio (BR-17, FR-10.06).
- Ban làm M01 chuyển tài khoản sang BANNED và thu hồi phiên. Người bị ban là Mod thì bị thu hồi vai trò (FR-14.05).
- Vụ về tài khoản của một Mod chỉ Admin thấy và xử lý (BR-46). Tài khoản Admin không báo cáo được (FR-01.20) và không bị chế tài.

**Nguồn.**
- FR-M08 v1.7: FR-02 đến FR-05, FR-10, FR-14.
- US-M08: UC-M08-009, 011, 021.
- SC-M08 v1.5: SC-005 E6; SC-008 E6, E7, E8, E18, E20; SC-010 M, E1–E7, E16–E18; SC-004 E17, E18 (phần tài khoản).
- Mô hình: CD-M01, CD/DB-M08 v1.0.

SC-004 không có nhánh đầu-cuối riêng cho vụ tài khoản. Hành trình này ghép các stage chung với SC-008 E6, SC-010 và SC-005 E6.

[Chi tiết dùng chung](../M08_common/detail.md) · [Detail triển khai](detail.md) · [Report](report.md)

## Đường đi từ điều khiển tới dữ liệu

| Sự kiện | Trường ẩn, điều khiển và kết quả |
|---|---|
| Chọn vụ tài khoản | Hàng chờ trả CaseRow.id và targetType. Trang lấy caseId từ route, chỉ dùng quyền và trạng thái do CaseView hiện tại trả về. |
| Cảnh cáo hoặc ban tài khoản đang bị báo cáo | CaseActionPanel.onOpen chọn lệnh. CaseDecisionDialog giữ draft (caseId, mode, subjectId, reason) theo selection; Hủy xóa draft mà không gọi backend. |
| Xác nhận – SC-M08-004 E8–E10/E23, SC-M08-008/010 | Server giải đích từ vụ được khóa, kiểm actor và người giữ, gọi SanctionService. Dữ liệu Warning và UserWarningStatus chỉ đổi trong giao dịch đã kiểm quyền. |
| Sau commit | Đọc lại CaseView để hiện lịch sử lệnh và hành động còn hợp lệ. Cảnh cáo người đã HEAVY đánh dấu yêu cầu ban và trả 409 BAN_REQUIRED sau commit. Ban cần một lệnh người giữ chọn riêng. |

[Trạng thái do handoff bàn giao và các khác biệt nguồn](../M08_common/detail.md#bàn-giao-đã-đối-chiếu-ngày-06122026).

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình | Lớp biên | Dùng lại |
|---|---|---|---|
| SC-004 M1–M4 (vụ tài khoản) | SCR-M08-02 rồi SCR-M08-03 | `QueueView`, `CaseView` | Chung. Vùng đích hiện hồ sơ tóm tắt của tài khoản. |
| SC-008 E6.1 | SCR-M08-04 chế độ cảnh cáo | `DecisionDialog` | Chung |
| SC-010 M1, E3 | SCR-M08-04 chế độ ban | `DecisionDialog` | Chung |
| SC-005 E6 | SCR-M08-04 chế độ kết luận | `DecisionDialog` | Chung |

### 1.2 Phần nhập, hiển thị và nút gửi

Dòng chung giống [biến thể bài](../M08_post-report/analysis-design.md#12-phần-nhập-hiển-thị-và-nút-gửi), trừ các nút Ẩn và Xét không xuất hiện. Dòng riêng:

| SC, FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-004 M4; FR-04.02/05 | `CaseView` | Tài khoản bị báo cáo: username, tên hiển thị, trạng thái, vai trò, mức cảnh cáo, ban đang hiệu lực | `out` | A02 |
| SC-008 E6.1 | `DecisionDialog` | Người nhận cảnh cáo: tài khoản bị báo cáo hoặc một người báo cáo | `in` | `userId`. Gửi A06. |
| SC-010 M1, E3 | `DecisionDialog` | Ban hoặc Ban vĩnh viễn | `in` | `kind`. Gửi A07. |

### 1.3 Thao tác dẫn xuất và owner

| Mã và tên logic | Kích hoạt | Input | Output hoặc đổi trạng thái | Owner và lý do |
|---|---|---|---|---|
| A01 `listCases` (chung) | Mở hàng chờ | actor, lọc `USER` | Mod không thấy vụ về tài khoản Mod và tài khoản của mình | Use case |
| A02 `viewCase` (chung + tài khoản) | Mở chi tiết | actor, `caseId` | Hồ sơ tóm tắt, mức cảnh cáo, ban hiện có | Use case. M01 cung cấp dữ liệu. |
| A03 `claimCase` (chung) | Nhận xử lý | actor, `caseId` | Người giữ | `ReportCase` |
| A06 `warnPerson` (chung) | Cảnh cáo | actor, `caseId`, `userId`, lý do | `Warning`, `UserWarningStatus`; hoặc yêu cầu ban khi HEAVY | `Warning`; `ReportCase` sở hữu cờ |
| A07 `banPerson` (chung) | Ban | actor, `caseId`, `kind`, lý do; người bị ban là `reportedUserId` | `Ban` ACTIVE, `User.status = BANNED`, `User.role = USER` nếu từng là Mod | `Ban`; M01 sở hữu tài khoản |
| A09 `concludeCase` (chung) | Kết luận | actor, `caseId`, kết luận, lý do | Vụ RESOLVED; tài khoản bị báo cáo nhận chi tiết, có đường khiếu nại khi có cảnh cáo hoặc ban | `ReportCase` |

### 1.4 Sơ đồ lớp phân tích

Dùng [sơ đồ phân tích dùng chung](../M08_common/detail.md#sơ-đồ-phân-tích-dùng-chung). Đích là `ReportCase "0..*" --> "0..1" User` (R-M08-06). Biến thể không dùng `hideContent`, `reviewFlaggedContent` hay `moderateGroup`.

![Sơ đồ lớp phân tích dùng chung M08](../M08_common/diagrams/M08-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

| Màn hình | Vùng | Dữ liệu | Điều kiện | Gửi |
|---|---|---|---|---|
| SCR-M08-03, cột trái | `CaseTargetPreview` với `DescriptionList`: avatar, username, tên hiển thị, trạng thái, vai trò | `target` (kind `USER`) | Luôn | — |
| SCR-M08-03, cột phải | `CaseActionPanel`: Cảnh cáo, Ban, Kết luận | `allowedActions` | `canHideContent = false`, `canReviewFlag = false`, `groupActions = []` | Mở `CaseDecisionDialog` |

### 2.2 Lớp client và thuộc tính

| Lớp biên và trang | Thành phần tường minh, kiểu | Gắn dữ liệu và điều kiện | Sự kiện |
|---|---|---|---|
| `CaseView` → `CaseTargetPreview` | `outUser: DescriptionList` | `target.kind === 'USER'` | — |
| `CaseView` → `CaseActionPanel` | `subWarn`, `subBan`, `subConclude` | `allowed.warnSubjects.length > 0`, `allowed.canBan`; ban bị ẩn khi `subject.hasActiveBan` | `onOpen('WARN' \| 'BAN' \| 'CONCLUDE')` |

Thuộc tính ẩn theo [client dùng chung](../M08_common/detail.md#lớp-client-dùng-chung).

### 2.3 Lớp server, hàm và truy cập dữ liệu

| Thao tác | Lớp khai báo và hàm | Input và nguồn | Return | Ghi chú |
|---|---|---|---|---|
| A01, A02 | `ReportTargetResolver.resolve` (nhánh USER) → `UserQueryService.findSummary(long userId)` | `k.reportedUserId` | `ReportSubject(USER, userId, userId, role, null, null)` | Dùng `role` để áp BR-46 |
| A02 | `UserQueryService.getRestriction(long userId)`; `BanRepository.existsByBannedUserIdAndStatus(userId, ACTIVE)` | — | `UserRestriction`, `boolean` | `SubjectView.warningLevel`, `hasActiveBan` |
| — | `CaseResolutionService.hideContentInCase`, `reviewFlagInCase`, `moderateGroupInCase` | Vụ USER | — | `409 CONFLICT` (BR-17) |
| A06 | `SanctionService.warn(actor, userId, reason, k, null, null)` | — | `WarnOutcome` | Không có nội dung liên quan |
| A07 | `SanctionService.ban(actor, reportedUserId, k, kind, reason)` → `AccountService.changeStatus(userId, BANNED, reason, ban.endsAt())`, `changeRole(userId, USER)` khi là Mod | — | `BanOutcome(wasModerator)` | Workflow gọi `OwnerSuccessionService.handleOwnerUnavailable(userId)` |

### 2.4 Entity và sơ đồ kết quả

| Entity hoặc trường | Mô hình | Dùng |
|---|---|---|
| `ReportCase.reportedUserId` | R-M08-06, `report_cases.reported_user_id` | Đích và người bị báo cáo |
| `Warning.warnedUserId` (không `postId`, `commentId`) | R-M08-12 | Cảnh cáo |
| `Ban.bannedUserId`, `reportCase` | R-M08-17, R-M08-11 | Ban |
| `User.status`, `role` | CD-M01 | M01 đổi |

Sơ đồ lớp server hợp nhất ở [detail](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế). Giả định: A2, A3, GAP-SC-M08-005.
