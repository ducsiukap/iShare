<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh — biến thể vụ báo cáo nhóm. Bản nháp. -->

# M08-04 — Xử lý vụ báo cáo nhóm: kết quả phân tích và thiết kế tĩnh

**Biến thể đã xác nhận.** Vụ có `targetType = GROUP`. Biến thể tách riêng vì các điểm sau:
- M11 sở hữu `Group.modState` (NORMAL, LOCKED, HIDDEN). Hai lệnh chỉ có ở đây là **Ẩn nhóm** và **Khóa nhóm**. Ẩn nhóm là trạng thái cuối. Nhóm Bị khóa có thể bị Ẩn ở vụ sau (FR-18.08).
- Người bị báo cáo là Owner (FR-04.10). Cảnh cáo, ban Owner là lựa chọn riêng. Ban Owner làm M11 chuyển Owner ngay (GAP-SC-M08-006).
- Thông báo về biện pháp nhóm không kèm đường khiếu nại (FR-18.11).
- Mở khóa nhóm (SC-015) là lệnh trực tiếp, không cần vụ, nên nằm ngoài phạm vi đã xác nhận.

**Nguồn.**
- FR-M08 v1.7: FR-18, FR-04.10, FR-05.11.
- US-M08: UC-M08-015, 009, 011, UC-024.
- SC-M08 v1.5: SC-004 E11, E12, E27; SC-005 E5; SC-013 (M, E1–E7); SC-014 (M, E1–E6); SC-008 E6; SC-010 E12.
- Mô hình: CD-M11 v1.0 (`GroupModState`). Kiến trúc: ARCH-001 v0.5 §5.12 (`GroupService.applyModeration`).

[Chi tiết dùng chung](../M08_common/detail.md) · [Detail triển khai](detail.md) · [Report](report.md)

## Đường đi từ điều khiển tới dữ liệu

| Sự kiện | Trường ẩn, điều khiển và kết quả |
|---|---|
| Chọn vụ nhóm | Hàng chờ trả CaseRow.id và targetType. Trang lấy caseId từ route, chỉ dùng quyền và trạng thái do CaseView hiện tại trả về. |
| Ẩn nhóm, khóa nhóm hoặc xử lý chủ nhóm riêng | CaseActionPanel.onOpen chọn lệnh. CaseDecisionDialog giữ draft (caseId, mode, subjectId, reason) theo selection; Hủy xóa draft mà không gọi backend. |
| Xác nhận – SC-M08-004 E11/E12/E27, SC-M08-013/014 | Server giải đích từ vụ được khóa, kiểm actor và người giữ, gọi GroupService. Dữ liệu Group.modState chỉ đổi trong giao dịch đã kiểm quyền. |
| Sau commit | Đọc lại CaseView để hiện lịch sử lệnh và hành động còn hợp lệ. Nhóm bị khóa chỉ còn có thể bị ẩn. Ban Owner yêu cầu xử lý kế nhiệm của M11 và còn GAP-SC-M08-006 ở bước kết luận. |

[Trạng thái do handoff bàn giao và các khác biệt nguồn](../M08_common/detail.md#bàn-giao-đã-đối-chiếu-ngày-06122026).

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình | Lớp biên | Dùng lại |
|---|---|---|---|
| SC-004 E11.1–E11.4, E12.1–E12.4, E27.1–E27.4 | SCR-M08-02 rồi SCR-M08-03 với vụ về G81 ngay từ đầu | `QueueView`, `CaseView` | Chung. Vùng đích hiện thẻ nhóm và Owner. |
| E11.5, E12.5, E27.5; SC-013 M1, SC-014 M1 | SCR-M08-04 chế độ nhóm: Ẩn hoặc Khóa | `DecisionDialog` | Chung |
| E27.7; SC-008 E6; SC-010 E12 | SCR-M08-04 chế độ cảnh cáo hoặc ban Owner | `DecisionDialog` | Chung |
| E11.7, E12.7, E27.9; SC-005 E5 | SCR-M08-04 chế độ kết luận | `DecisionDialog` | Chung |

### 1.2 Phần nhập, hiển thị và nút gửi

| SC, FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-004 E11.4; FR-04.10 | `CaseView` | Tên nhóm, chế độ riêng tư, `modState`, Owner là người bị báo cáo, mức cảnh cáo của Owner | `out` | A02 |
| E11.5, E12.5; FR-18.01/04 | `CaseView` | Nút Ẩn nhóm, Khóa nhóm | `sub` | Mở `DecisionDialog` chế độ nhóm |
| E11.5, E12.5 | `DecisionDialog` | Ẩn nhóm hoặc Khóa nhóm | `in` | `action`. Gửi A08. |
| E27.7, SC-010 E12 | `DecisionDialog` | Người nhận cảnh cáo mặc định là Owner; loại ban | `in` | A06, A07 |

Dòng chung còn lại giống [biến thể bài](../M08_post-report/analysis-design.md#12-phần-nhập-hiển-thị-và-nút-gửi), trừ Ẩn bài và Xét.

### 1.3 Thao tác dẫn xuất và owner

| Mã và tên logic | Kích hoạt | Input | Output hoặc đổi trạng thái | Owner và lý do |
|---|---|---|---|---|
| A01 `listCases` (chung) | Mở hàng chờ | actor, lọc `GROUP` | Ẩn vụ nếu viewer là Owner, trả 404 khi mở trực tiếp (§5.15.1 H43) | Use case |
| A02 `viewCase` (chung + nhóm) | Mở chi tiết | actor, `caseId` | Nhóm, Owner hiện tại, mức cảnh cáo Owner | Use case. M11 cung cấp. |
| A03 `claimCase` (chung) | Nhận xử lý | actor, `caseId` | Người giữ | `ReportCase` |
| A08 `moderateGroup` (nhóm) | Ẩn nhóm hoặc Khóa nhóm | actor, `caseId`, `action`, lý do | `Group.modState` sang HIDDEN hoặc LOCKED; nhật ký `HIDE_GROUP`, `LOCK_GROUP`; không tự phạt Owner | `Group` (M11). Lệnh chỉ chạm một module ngoài, nên `administration` gọi thẳng `GroupService`. |
| A06 `warnPerson` (chung) | Cảnh cáo Owner hoặc người báo cáo | actor, `caseId`, `userId`, lý do | `Warning` | `Warning` |
| A07 `banPerson` (chung + chuyển Owner) | Ban Owner | actor, `caseId`, `kind`, lý do | `Ban`, BANNED; M11 chuyển Owner hoặc xóa mềm nhóm | `Ban`; M11 sở hữu kế nhiệm Owner |
| A09 `concludeCase` (chung) | Kết luận | actor, `caseId`, kết luận, lý do | Vụ RESOLVED; Owner nhận chi tiết, không có đường khiếu nại cho biện pháp nhóm | `ReportCase` |

### 1.4 Sơ đồ lớp phân tích

Dùng [sơ đồ phân tích dùng chung](../M08_common/detail.md#sơ-đồ-phân-tích-dùng-chung). Đích là `ReportCase "0..*" --> "0..1" Group` (R-M08-07). Thao tác `moderateGroup` chỉ có ở biến thể này. Người bị báo cáo là thuộc tính `owner` của `Group`.

![Sơ đồ lớp phân tích dùng chung M08](../M08_common/diagrams/M08-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

| Màn hình | Vùng | Dữ liệu | Điều kiện | Gửi |
|---|---|---|---|---|
| SCR-M08-03, cột trái | `CaseTargetPreview` với `GroupCard`, `StatusLabel` cho `modState`, Owner | `target` (kind `GROUP`), `subject` | Luôn | — |
| SCR-M08-03, cột phải | `CaseActionPanel`: Ẩn nhóm, Khóa nhóm, Cảnh cáo, Ban, Kết luận | `allowedActions.groupActions` | NORMAL: `[HIDE, LOCK]`; LOCKED: `[HIDE]`; HIDDEN: `[]` | Mở `CaseDecisionDialog` |
| SCR-M08-04 | Radio Ẩn nhóm hoặc Khóa nhóm, TextArea | `draft` | `mode = GROUP`. Chỉ hiện lựa chọn có trong `groupActions`. | `onConfirm` |

### 2.2 Lớp client và thuộc tính

| Lớp biên và trang | Thành phần tường minh, kiểu | Gắn dữ liệu và điều kiện | Sự kiện |
|---|---|---|---|
| `CaseView` → `CaseTargetPreview` | `outGroup: GroupCard` | `target.kind === 'GROUP'` | — |
| `CaseView` → `CaseActionPanel` | `subGroupAction: Button` | `allowed.groupActions.length > 0` | `onOpen('GROUP')` |
| `DecisionDialog` → `CaseDecisionDialog` | `inChoice: Radio<'HIDE' \| 'LOCK'>` | `mode === 'GROUP'` | `GroupModerationRequest.action` |

| Owner | Thuộc tính ẩn | Khởi tạo | Cập nhật | Request |
|---|---|---|---|---|
| `CaseDecisionDialog` | `draft.choice` | Phần tử đầu của `groupActions` | Radio | `action` |
| `AdministrationApi` | — | — | — | `moderateCaseGroup(id, action, reason)` → `POST …/group-moderation` |

### 2.3 Lớp server, hàm và truy cập dữ liệu

| Thao tác | Lớp khai báo và hàm | Input và nguồn | Return | Mục đích, lỗi hoặc ghi |
|---|---|---|---|---|
| A01, A02 | `ReportTargetResolver.resolve` (nhánh GROUP) → `GroupQueryService.findGroup(long groupId)` | `k.groupId` | `Optional<GroupRef>` có thêm `ownerId` | Owner hiện tại là người bị báo cáo |
| A08 | `ModReportController.moderateGroup` | `long caseId`, `@Valid GroupModerationRequest(action, reason)`, `CurrentUser` | `200 MeasureResult` | Lệnh một module ngoài, không qua workflow |
| A08 | `CaseResolutionService.moderateGroupInCase` (`@Transactional`) | `CurrentUser actor, long caseId, GroupAction action, String reason` | `MeasureResult` | Guard S4. `CONFLICT` khi không phải vụ GROUP. `CONFLICT` (FR-18.09). `CONFLICT`. |
| A08 | `GroupService.applyModeration(long groupId, GroupModState state, long actorId, String reason)` | `HIDDEN` hoặc `LOCKED` | `void` | M11 ghi `groups.mod_state` và áp hiển thị, chặn thao tác (BR-M11-28) |
| A08 | `AuditService.moderation(ModerationEntry.of(actor.id, HIDE_GROUP \| LOCK_GROUP, reason).group(groupId).targetUser(ownerId).reportCase(caseId))` | — | `void` | Insert `moderation_logs` |
| A07 | `ModerationWorkflowServiceImpl.ban` → `OwnerSuccessionService.handleOwnerUnavailable(long ownerId)` | — | `void` | M11 chuyển Owner cho Group Mod lâu năm nhất, rồi thành viên vào sớm nhất; nếu chỉ còn Owner thì xóa mềm nhóm |

### 2.4 Entity và sơ đồ kết quả

| Entity hoặc trường | Mô hình | Dùng |
|---|---|---|
| `ReportCase.groupId` | R-M08-07, `report_cases.group_id` | Đích |
| `Group.modState` | CD-M11 `GroupModState` | M11 đổi |
| `ModerationLog(HIDE_GROUP \| LOCK_GROUP, group_id)` | R-M08-23 | Nhật ký; `MeasureSummary.groupHidden`, `groupLocked` |

Sơ đồ lớp server hợp nhất ở [detail](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế). Giả định: GAP-SC-M08-004 còn mở ở SC, lựa chọn triển khai theo ARCH H43 cho quyền xem/xử lý, GAP-SC-M08-006 (người nhận kết luận sau khi đổi Owner còn mở), GAP-SC-M08-005.
