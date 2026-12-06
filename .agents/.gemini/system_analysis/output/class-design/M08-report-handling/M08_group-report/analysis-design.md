<!-- [Vietnamese Doc] Phân tích và thiết kế biến thể M08_group-report — Xử lý báo cáo vi phạm đối với Nhóm. -->

# Phân tích & Thiết kế: M08 — Xử lý báo cáo vi phạm (Biến thể Nhóm)

Tài liệu này phân tích và thiết kế biến thể **xử lý báo cáo đối với Nhóm (`targetType = GROUP`)** trong tính năng **M08 — Xử lý báo cáo vi phạm**. Toàn bộ giai đoạn dùng chung gồm xem hàng chờ (`S1`), mở điều tra (`S2`), nhận xử lý (`S3`), khung hộp thoại biện pháp (`S4`), kết luận vụ (`S5`), hợp đồng lỗi RFC 9457 và danh mục nguồn nằm tại [M08_common/detail.md](../M08_common/detail.md).

## 1. Phân tích

### 1.1 Luồng màn hình, bước tương tác và lớp biên

| Giai đoạn / Bước SC | Màn hình / hộp thoại | Lớp biên logic | Trạng thái trước → sau |
|---|---|---|---|
| **S1 — Mở hàng chờ lọc Nhóm** (`SC-M08-002 M1–M2`, `E4–E10`) | `SCR-M08-02` (`/mod/reports`) | `ReportQueueScreen` | Lọc `Đối tượng = Nhóm` → bảng hiển thị vụ `GROUP` đang `OPEN` (xem ghi nhận `GAP-SC-M08-004` ở §2.4 về phạm vi ẩn vụ nhóm của chính staff / Mod khác). |
| **S2 — Mở điều tra vụ Nhóm** (`SC-M08-002 M3–M4`, `E1`) | `SCR-M08-03` (`target-group`) | `ReportCaseDetailScreen` | Xem tên nhóm, mô tả, chế độ riêng tư, số thành viên, trạng thái hiện tại (`status`: `ACTIVE/DELETED`, `modState`: `NORMAL/LOCKED/HIDDEN`), thông tin **Owner** (là người bị báo cáo đại diện của vụ nhóm), danh sách báo cáo + ảnh bằng chứng, lịch sử vụ nhóm/Owner, lịch sử chế tài của Owner và chỉ số tập trung 90 ngày. Nếu người khác giữ → chỉ đọc (`held-by-other`). |
| **S3 — Nhận xử lý vụ** (`SC-M08-003`) | `SCR-M08-03` (`pending` / `released`) | `ReportCaseDetailScreen` | `UNHELD` → `HELD_BY_ME` (`target-group`). Không ghi `ModerationLog`. |
| **S4a — Khóa nhóm** (`SC-M08-004 E12, E27`; `SC-M08-014 M1–M2, E1–E6`) | `SCR-M08-03` → `SCR-M08-04` (khóa nhóm) | `ReportCaseDetailScreen` → `CaseActionDialog` | Nhóm đang `NORMAL` → `LOCKED` (áp luật `D-LOCK`: vẫn đọc được nội dung cũ nhưng khóa đăng bài, bình luận, xin vào/mời thành viên; có thể mở khóa sau qua `SC-M08-015` / `SCR-M11-03`). Ghi audit `LOCK_GROUP` (vẫn thực thi kể cả khi cờ tính năng `GROUP_ENABLED` đang tắt theo `ARCH-001` §5.5). Vụ vẫn `OPEN`. |
| **S4b — Ẩn nhóm (bất khả nghịch)** (`SC-M08-004 E11, E27`; `SC-M08-013 M1–M2, E1–E7`) | `SCR-M08-03` → `SCR-M08-04` (ẩn nhóm) | `ReportCaseDetailScreen` → `CaseActionDialog` | Nhóm đang `NORMAL` hoặc `LOCKED` → `HIDDEN` (**bất khả nghịch**, hệ thống không có chức năng bỏ ẩn nhóm). Ghi audit `HIDE_GROUP` (vẫn chạy khi `GROUP_ENABLED` đang tắt). Vụ vẫn `OPEN`. |
| **S4c — Chế tài Owner hoặc người báo cáo ác ý trong vụ Nhóm** (`SC-M08-008 E6`, `SC-M08-010 E12`) | `SCR-M08-03` → `SCR-M08-04--warn` / `ban` | `ReportCaseDetailScreen` → `CaseActionDialog` | Mod/Admin có thể áp thêm `Cảnh cáo Owner`, `Ban Owner` hoặc `Cảnh cáo người báo cáo ác ý` trong cùng vụ `OPEN` (ủy quyền cho [M08_user-report](../M08_user-report/detail.md)). Lưu ý: khi **Ban Owner**, `OwnerSuccessionService.handleOwnerUnavailable` chuyển Owner sang thành viên khác hoặc xóa mềm nhóm nếu chỉ còn Owner (`GAP-SC-M08-006`). |
| **S5 — Kết luận vụ Nhóm** (`SC-M08-004 M5–M6`, `SC-M08-005 E5`) | `SCR-M08-03` → `SCR-M08-04--conclude` | `ReportCaseDetailScreen` → `CaseActionDialog` | `OPEN → RESOLVED` (`ACTION_TAKEN` / `DISMISSED`). Gửi `REPORT_RESULT` chung cho người báo cáo là người dùng; nếu `ACTION_TAKEN` gửi thông báo `REPORT_RESULT` chi tiết cho Owner với **`appealLink = null`** (`BR-M08-13` — ẩn/khóa nhóm không có đường khiếu nại). |

### 1.2 Bảng thành phần giao diện (`in` / `out` / `sub`)

Các control dùng chung nằm ở [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Bảng dưới liệt kê phần đặc thù của biến thể **Nhóm** (đối chiếu `SCR-M08-03--target-group.dc.html`):

| Màn hình / Hộp thoại | Thành phần / Control | Vai trò | Mô tả dữ liệu và quy tắc hiển thị |
|---|---|---|---|
| `SCR-M08-03` (`targetCard` — `target-group`) | `groupOverviewCard` | `out` | Tên nhóm, mô tả, chế độ công khai/riêng tư, số thành viên, thông tin Owner hiện tại, trạng thái nhóm (`status`: `ACTIVE/DELETED`, `modState`: `NORMAL/LOCKED/HIDDEN`). Nếu nhóm đã xóa mềm → hiện bản lưu kèm `InlineAlert` (`deleted`). |
| `SCR-M08-03` (`CaseActionPanel` — `target-group`) | `hideGroupBtn`, `lockGroupBtn` | `sub` | Hai nút biện pháp nhóm khi `HELD_BY_ME`: `"Ẩn nhóm"` (bật khi `modState !== 'HIDDEN'` và `status === 'ACTIVE'`), `"Khóa nhóm"` (bật khi `modState === 'NORMAL'` và `status === 'ACTIVE'`). Vô hiệu khi nhóm đã `HIDDEN` hoặc đã bị xóa mềm. |
| `SCR-M08-03` (`CaseActionPanel` — chế tài Owner / người báo cáo) | `warnOwnerBtn`, `banOwnerBtn`, `warnMaliciousReporterBtn` | `sub` | Nút `"Cảnh cáo Owner"`, `"Ban Owner"`, `"Cảnh cáo người báo cáo ác ý"` khớp đúng artboard `SCR-M08-03--target-group`. Vô hiệu nút cảnh cáo/ban Owner nếu Owner hiện tại là `MODERATOR` (Mod gọi) hoặc `ADMIN`. |
| `SCR-M08-04` (hộp thoại Ẩn nhóm / Khóa nhóm) | `actionWarningAlert`, `reasonInput`, `confirmBtn`, `cancelBtn` | `out` / `in` / `sub` | Với `Ẩn nhóm`: hiện `InlineAlert tone="warning"` cảnh báo thao tác **bất khả nghịch, không thể bỏ ẩn**; với `Khóa nhóm`: lưu ý áp chế độ chỉ đọc `D-LOCK` (có thể mở khóa tại quản lý nhóm). Ô `TextArea` nhập lý do bắt buộc, nút xác nhận gửi `POST /group-moderation`. |

### 1.3 Bảng thao tác phân tích và lý do sở hữu

Các thao tác `A01..A04` dùng chung tại [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh). Thao tác đặc thù của biến thể **Nhóm**:

| Mã | Tên thao tác logic | Đầu vào | Đầu ra | Thực thể sở hữu chính & lý do sở hữu |
|---|---|---|---|---|
| `A12` | `moderateReportedGroup(actor, caseId, action, reason)` | `actor`, `caseId`, `action (HIDE \| LOCK)`, `reason` | `GroupModerationResult(groupId, action, modStateAfter, appliedAt)` | **`Group`** (sở hữu máy trạng thái `modState`: `NORMAL → LOCKED`, `NORMAL/LOCKED → HIDDEN` bất khả nghịch, và chặn thao tác trên nhóm đã `HIDDEN` hoặc `DELETED`) phối hợp **`ReportCase`** (kiểm giữ 30 phút, gia hạn `lastHolderActionAt`). |
| `A13` | `sanctionGroupOwnerOrReporter(...)` | Tham số cảnh cáo/ban | `WarningResult` / `BanResult` | Ủy quyền cho thao tác `A10` (`warnUserInCase`) / `A11` (`banUserInCase`) thuộc biến thể [M08_user-report](../M08_user-report/analysis-design.md#13-bảng-thao-tác-phân-tích-và-lý-do-sở-hữu) với `targetUserId = group.ownerId` (hoặc `reporterId`). |

### 1.4 Biểu đồ lớp phân tích

Biểu đồ lớp phân tích hợp nhất toàn tính năng được định nghĩa tại [M08_common §6.1](../M08_common/detail.md#61-biểu-đồ-lớp-phân-tích-dùng-chung-canonical-analysis-class-diagram):

![Biểu đồ lớp phân tích dùng chung M08](../M08_common/diagrams/m08-common-analysis-classes.svg)

Phạm vi thực thể và quan hệ tham gia trong biến thể **Nhóm**:
- **Thực thể chính:** `ReportCase`, `Report`, `ReportEvidence`, `Group` (`id`, `name`, `description`, `ownerId`, `status`, `modState`, `memberCount`), `User` (Owner, người báo cáo, Mod/Admin xử lý), `UserWarningStatus`, `ModerationLog`, `AdminLog`, `Notification` (và tùy chọn `Warning`, `Ban` nếu chế tài Owner/người báo cáo).
- **Quan hệ chính:** `R-M08-01`, `R-M08-02`, `R-M08-06` (`ReportCase` nhắm `Group`), `R-M08-07`, `R-M08-08`, `R-M08-13` (`ModerationLog`: `HIDE_GROUP` / `LOCK_GROUP`), `R-M08-14` (`AdminLog`), `R-M08-15` (`Notification`: `REPORT_RESULT` với `appealLink = null`).

---

## 2. Thiết kế

### 2.1 Trạng thái màn hình (Đã bàn giao vs Đề xuất suy ra)

| Màn hình | Trạng thái | Nguồn | Mô tả cụ thể cho biến thể Nhóm |
|---|---|---|---|
| `SCR-M08-02` | `default`, `empty`, `loading` | **Đã bàn giao** (`SCR-M08-02--*.dc.html`) | Hàng chờ lọc `Nhóm`. |
| `SCR-M08-03` | `target-group` | **Đã bàn giao** (`SCR-M08-03--target-group.dc.html`) | Vụ nhóm khi đang giữ: khung `Biện pháp` có đầy đủ `Ẩn nhóm`, `Khóa nhóm`, `Cảnh cáo Owner`, `Ban Owner`, `Cảnh cáo người báo cáo ác ý`, `Kết luận: Có xử lý`, `Kết luận: Bác bỏ`. Khớp hoàn toàn với FR/SC. |
| `SCR-M08-03` | `pending`, `held-by-other`, `released`, `concluded`, `deleted`, `ban-required`, `ban-active`, `target-mod`, `target-admin` | **Đã bàn giao** (`SCR-M08-03--*.dc.html`) | Vòng đời giữ vụ dùng chung; trạng thái `deleted` khi nhóm đã bị xóa mềm (chỉ xem bản lưu, tắt nút ẩn/khóa nhóm). |
| `SCR-M08-04` | `conclude`, `warn`, `ban` | **Đã bàn giao** (`SCR-M08-04--*.dc.html`) | Hộp thoại kết luận, cảnh cáo Owner/người báo cáo và ban Owner. |
| `SCR-M08-04` | `hide-group`, `lock-group` | **Đề xuất suy ra** từ `SCR-M08-04` & `SC-M08-013/014` | Tái sử dụng `CaseDecisionDialog` kèm cảnh báo bất khả nghịch cho `Ẩn nhóm` hoặc mô tả hiệu lực `D-LOCK` cho `Khóa nhóm`, cộng `TextArea` nhập lý do bắt buộc. |

### 2.2 Thuộc tính giao diện hiển thị và trạng thái ẩn

#### 2.2.1 Thuộc tính / Control hiển thị (`Visible Controls`)

| Component FE | Control / Prop hiển thị | Kiểu dữ liệu | Nguồn dữ liệu | Hành vi / Sự kiện |
|---|---|---|---|---|
| `CaseTargetView` | `target.group` (`name`, `description`, `privacy`, `memberCount`, `status`, `modState`, `owner`) | `GroupTargetSnapshot` | `CaseDetailView.target` | Hiển thị hồ sơ nhóm, nhãn trạng thái `Đang hoạt động` / `Đang khóa (D-LOCK)` / `Đã ẩn` / `Đã xóa` và thẻ Owner hiện tại. |
| `CaseActionPanel` | Nút `Ẩn nhóm` (`hideGroupBtn`) | `Button` (`danger`) | `holdState === 'HELD_BY_ME'`, `status === 'ACTIVE'`, `modState !== 'HIDDEN'` | `onClick` → mở `CaseDecisionDialog` (`kind = 'GROUP_MODERATION'`, `groupAction = 'HIDE'`). |
| `CaseActionPanel` | Nút `Khóa nhóm` (`lockGroupBtn`) | `Button` (`secondary`) | `holdState === 'HELD_BY_ME'`, `status === 'ACTIVE'`, `modState === 'NORMAL'` | `onClick` → mở `CaseDecisionDialog` (`kind = 'GROUP_MODERATION'`, `groupAction = 'LOCK'`). |
| `CaseActionPanel` | Nút `Cảnh cáo Owner`, `Ban Owner`, `Cảnh cáo người báo cáo ác ý` | `Button` | `holdState === 'HELD_BY_ME'`, cờ quyền theo vai trò Owner | `onClick` → mở `CaseDecisionDialog` (`WARN` / `BAN` / `WARN_REPORTER`). |
| `CaseDecisionDialog` | `irreversibleWarning` (khi `HIDE`), `reasonTextArea`, `confirmBtn`, `errorAlert` | `InlineAlert`, `TextArea`, `Button` | State cục bộ dialog | Kiểm `reason.trim()` bắt buộc; gọi `POST /group-moderation`. |

#### 2.2.2 Thuộc tính / Trạng thái ẩn (`Hidden State`)

| Tên trạng thái | Kiểu | Chủ sở hữu | Giá trị khởi tạo | Khi nào reset | Nơi sử dụng |
|---|---|---|---|---|---|
| `caseId` | `number` | `ModReportCasePage` | `Number(useParams().id)` | Khi đổi route | Query & mutation vụ nhóm |
| `dialogState` | `DecisionDialogState \| null` | `ModReportCasePage` | `null` | Khi đóng, thành công `200`, hoặc lỗi mất giữ `409` | Mở `CaseDecisionDialog` (`GROUP_MODERATION`, `WARN`, `BAN`, `CONCLUDE`) |
| `groupAction` | `'HIDE' \| 'LOCK' \| null` | `CaseDecisionDialog` | Preset từ nút đã bấm | Khi đóng dialog | Gửi trường `action` tới `POST /group-moderation` |
| `reason` | `string` | `CaseDecisionDialog` | `''` | Khi đóng dialog | Payload `reason` |
| `fieldError` / `commandError` | `string \| null` | `CaseDecisionDialog` | `null` | Khi sửa input hoặc đóng dialog | Lỗi `400 VALIDATION_FAILED`, `409 CONFLICT` |
| `wasReleasedNotice` | `boolean` | `ModReportCasePage` | `false` | Đặt `true` khi `409 CASE_NOT_HELD`; reset khi `claim` thành công | Hiển thị `SCR-M08-03--released` |
| `groupModMutation.isPending` | `boolean` | TanStack Query | `false` | Tự động khi request hoàn tất | Khóa nút gửi chống bấm đúp |

### 2.3 Danh mục lớp thiết kế theo tầng và ánh xạ thao tác

| Tầng / Module | Lớp thiết kế | Trách nhiệm trong biến thể Nhóm |
|---|---|---|
| **FE — Feature `administration`** | `ModReportsPage`, `ModReportCasePage`, `CaseTargetView`, `CaseActionPanel`, `CaseDecisionDialog`, `AdministrationApi`, `useModerateGroupMutation` | Hiển thị thông tin nhóm + Owner, mở hộp thoại Ẩn/Khóa nhóm, gọi API và làm mới cache vụ. |
| **BE — `common`** | `RequestGateFilter`, `ApiExceptionHandler`, `BusinessException`, `ErrorCode`, `ClaimRules` | Cổng bảo mật/vai trò/bảo trì (lưu ý: không áp cờ `GROUP_ENABLED` lên endpoint `/api/v1/mod/reports/**` để kiểm duyệt vẫn vận hành khi tính năng nhóm tắt, đúng `ARCH-001` §5.5). |
| **BE — `workflow`** | `ModerationWorkflowController`, `ModerationWorkflowServiceImpl` | Điểm vào `POST /group-moderation` và `POST /conclude`; quản lý `TransactionTemplate`, gọi `administration` + `group` + `notification`, đẩy SSE sau commit. |
| **BE — `administration` (L6)** | `CaseResolutionServiceImpl`, `CaseAccessGuard`, `AuditService`, `ReportCaseRepository`, `ModerationLogRepository`, `AdminLogRepository` | Khóa & kiểm quyền giữ `ReportCase`, kiểm quy tắc phạm vi (`GAP-SC-M08-004`), ghi `ModerationLog(HIDE_GROUP \| LOCK_GROUP)` (+ `AdminLog` nếu Admin). |
| **BE — `group` (L5)** | `GroupQueryService`, `GroupService`, `GroupRepository`, `Group` | Đọc thông tin nhóm + Owner (`findGroup`), khóa bi quan & thực thi máy trạng thái `applyModeration(groupId, action, actorId)` (vẫn chạy khi `GROUP_ENABLED` tắt). |
| **BE — `notification` (L7)** | `NotificationService`, `SseService` | Gửi `REPORT_RESULT` chung cho người báo cáo và `REPORT_RESULT` chi tiết (`appealLink = null`) cho Owner khi kết luận `ACTION_TAKEN`. |

#### Ánh xạ thao tác phân tích sang lớp thiết kế

| Thao tác | FE Hook / API | BE Controller → Orchestrator / Service | Repository / Entity chịu tác động |
|---|---|---|---|
| `A01..A04` | Xem [M08_common §3](../M08_common/detail.md#3-các-giai-đoạn-dùng-chung-phân-tích--thiết-kế-tĩnh) | `ModReportController` / `ModerationWorkflowController` | `ReportCase`, `Report`, `ModerationLog`, `AdminLog`, `Notification` |
| `A12` (Ẩn / Khóa nhóm) | `useModerateGroupMutation` → `POST /api/v1/mod/reports/{caseId}/group-moderation` | `ModerationWorkflowController.moderateGroup` → `ModerationWorkflowServiceImpl.moderateGroup` → `CaseResolutionServiceImpl` + `GroupService.applyModeration` + `AuditService` | `ReportCase` (`lastHolderActionAt`), `Group` (`modState = HIDDEN \| LOCKED`), `ModerationLog` (`HIDE_GROUP` / `LOCK_GROUP`) (+ `AdminLog`) |
| `A13` (Chế tài Owner) | `useWarnUserMutation` / `useBanUserMutation` | Ủy quyền [M08_user-report](../M08_user-report/detail.md) | `Warning` / `Ban`, `User`, `UserWarningStatus`, `Session`, `Group` (chuyển Owner khi ban) |

### 2.4 Ánh xạ mô hình dữ liệu (CD / DB), giả định và phụ thuộc

| Thực thể / Bảng (`CD` / `DB`) | Trường trọng yếu của biến thể Nhóm | Ghi chú, Xung đột & GAP |
|---|---|---|
| `ReportCase` (`report_cases`, `DB-M08`) | `id`, `target_type='GROUP'`, `group_id`, `status`, `holder_id`, `last_holder_action_at`, `conclusion` | Chờ chỉ mục duy nhất một phần `report_cases(group_id) WHERE status = 'OPEN' AND group_id IS NOT NULL` (`DEP-DB-M08-v0.5`). |
| `Group` (`groups`, `DB-M11`) | `id`, `name`, `owner_id`, `status` (`ACTIVE/DELETED`), `mod_state` (`NORMAL/LOCKED/HIDDEN`) | `Group.applyModeration` chỉ cho phép `NORMAL → LOCKED` và `NORMAL/LOCKED → HIDDEN` (bất khả nghịch). Không có thao tác bỏ ẩn nhóm. |
| `Notification` (`notifications`, `DB-M07`) | `event_type = 'REPORT_RESULT'`, `appealLink = null` | `CD-M07` không định nghĩa enum `GROUP_HIDDEN`/`GROUP_LOCKED` riêng; dùng `REPORT_RESULT` cho Owner khi kết luận `ACTION_TAKEN` và bắt buộc `appealLink = null` (`BR-M08-13`). |
| **Xung đột SC–ARCH #3 (`GAP-SC-M08-004` vs `ARCH-001` §5.15.1)** | Quyền xem/xử lý vụ nhóm có Owner là chính Mod/Admin hoặc Mod khác | `FR-M08-02.06/02.09/03.07/03.09` và `SC-M08` chỉ nêu quy tắc ẩn với bài viết, bình luận, người dùng và để mở vụ **nhóm** (`GAP-SC-M08-004`). Trong khi đó `ARCH-001` v0.5 §5.15.1 đã mở rộng luật ẩn cho cả nhóm thuộc chính staff / Mod khác. Thiết kế cô lập kiểm tra này trong `CaseAccessGuard` và báo cáo xung đột chờ chốt nghiệp vụ. |
| **GAP mở `GAP-SC-M08-006`** | Ban Owner trong cùng vụ nhóm rồi mới kết luận vụ | Khi Ban Owner, `OwnerSuccessionService` lập tức chuyển `Group.ownerId` sang thành viên kế nhiệm (hoặc xóa mềm nhóm nếu chỉ còn 1 thành viên). Hiện chưa chốt thông báo kết luận vụ nhóm gửi cho Owner cũ hay Owner mới; thiết kế tạm tra Owner hiện tại nếu nhóm còn `ACTIVE` và ghi nhận phụ thuộc chờ chốt `GAP-SC-M08-006`. |
