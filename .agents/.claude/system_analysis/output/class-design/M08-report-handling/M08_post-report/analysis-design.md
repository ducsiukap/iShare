<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh — biến thể vụ báo cáo bài viết. Bản nháp. -->

# M08-01 — Xử lý vụ báo cáo bài viết: kết quả phân tích và thiết kế tĩnh

**Biến thể đã xác nhận.** Vụ có `targetType = POST`. Mod hoặc Admin đi từ hàng chờ, xem vụ, nhận giữ, áp các biện pháp cho bài và tác giả, rồi kết luận. Biến thể này tách riêng vì M03 sở hữu trạng thái kiểm duyệt của bài (`Post.modState`: NORMAL, FLAGGED, HIDDEN). Hai lệnh chỉ có ở đây là **Ẩn bài** và **Xét bài Bị gắn cờ**. Khi bài bị ẩn, M12 trừ điểm, và thông báo kết luận có đường khiếu nại. Chi tiết vụ hiện danh tính thật nếu bài ẩn danh.

**Nguồn.** FR-M08 v1.7 (Đã chốt): FR-02 đến FR-07, FR-10, FR-14, FR-16. UC-M08-021, 003 đến 009, 011, 014 (US-M08, Chờ duyệt). SC-M08-004 main M1–M6 và E1–E6, E8–E10, E13, E15, E17–E26, E28–E33. Ngoài ra SC-002, SC-003, SC-005 (M, E1–E3), SC-006 (M, E1, E6–E16), SC-007 (M, E2–E12), SC-008, SC-010 (SC-M08 v1.5, Đang soạn). Kiến trúc ARCH-001 v0.5 (chờ duyệt). Mô hình CD/DB-M08 v1.0, CD-M03 v1.0 (Đã chốt). Handoff SCR-M08-02/03/04 (Đã chốt).

[Chi tiết dùng chung](../M08_common/detail.md) · [Detail triển khai](detail.md) · [Report](report.md)

## Đường đi từ điều khiển tới dữ liệu

| Sự kiện | Trường ẩn, điều khiển và kết quả |
|---|---|
| Chọn vụ bài viết | Hàng chờ trả CaseRow.id và targetType. Trang lấy caseId từ route, chỉ dùng quyền và trạng thái do CaseView hiện tại trả về. |
| Ẩn bài hoặc giữ/ẩn bài đang gắn cờ | CaseActionPanel.onOpen chọn lệnh. CaseDecisionDialog giữ draft (caseId, mode, subjectId, reason) theo selection; Hủy xóa draft mà không gọi backend. |
| Xác nhận – SC-M08-004 E6/E13/E28, SC-M08-006/007 | Server giải đích từ vụ được khóa, kiểm actor và người giữ, gọi PostModerationService. Dữ liệu Post.modState chỉ đổi trong giao dịch đã kiểm quyền. |
| Sau commit | Đọc lại CaseView để hiện lịch sử lệnh và hành động còn hợp lệ. Chỉ bài đã bị gỡ có đường khiếu nại. Mức điểm được trừ một lần cho cùng nội dung. |

[Trạng thái do handoff bàn giao và các khác biệt nguồn](../M08_common/detail.md#bàn-giao-đã-đối-chiếu-ngày-06122026).

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Dùng lại |
|---|---|---|---|
| SC-004 M1–M2 | SCR-M08-02 Hàng chờ báo cáo | `QueueView` | Chung cho bốn biến thể |
| SC-004 M3–M4, E1 | SCR-M08-03 Chi tiết vụ, có nút Nhận xử lý trên cùng trang | `CaseView` | Chung. Vùng đích hiện bài viết. |
| SC-004 E6.1, E13.1/E13.3, E28.1, E28.3, E8.1, E9.1, E10.1 | SCR-M08-04 hộp thoại lý do, mở từ khu thao tác | `DecisionDialog` | Một hộp thoại cho mọi biện pháp, vì người dùng vẫn ở trang chi tiết. Mỗi lần mở có chế độ riêng. |
| SC-004 E6.2, E13.4, E28.2/E28.4, E8.2, E9.2 | Quay lại SCR-M08-03 với kết quả | `CaseView` | Vụ vẫn Mở, quay về M5 |
| SC-004 M5–M6, E15 | SCR-M08-04 ở chế độ kết luận, rồi về hàng chờ | `DecisionDialog`, `QueueView` | Chung |

### 1.2 Phần nhập, hiển thị và nút gửi

| SC, US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-002 M1–M2; FR-02.01/02/08 | `QueueView` | Bộ lọc loại đích, phân trang | `in`, `sub` | Loại `POST`, số trang. Gửi A01. |
| SC-002 M2 | `QueueView` | Danh sách vụ, nhãn đang giữ, nhãn yêu cầu ban | `out`, `sub` | Kết quả A01. Chọn dòng mở `CaseView` (A02). |
| SC-004 M4; FR-04.01/02/06/09 | `CaseView` | Bài bị báo cáo: tiêu đề, nội dung hoặc bản lưu, `modState`, tác giả thật | `out` | A02. Bài ẩn danh hoặc tác giả DEACTIVATED vẫn hiện danh tính thật cho staff. |
| SC-004 M4; FR-04.01/04/09 | `CaseView` | Từng báo cáo: người báo cáo hoặc “Hệ thống (AI)”, lý do, mô tả, ảnh, chỉ số tập trung | `out` | A02 |
| SC-004 M4; FR-04.03/05 | `CaseView` | Lịch sử vụ của bài, mức cảnh cáo của tác giả | `out` | A02 |
| SC-004 M3; FR-03.01 | `CaseView` | Người giữ, hạn giữ, nút Nhận xử lý | `out`, `sub` | A03 |
| SC-004 E6.1; FR-06.01 | `CaseView` | Nút Ẩn bài | `sub` | Mở `DecisionDialog` chế độ ẩn nội dung |
| SC-004 E13.1, E28.1; FR-07.01/02/06 | `CaseView` | Nhãn Bị gắn cờ, nhóm và điểm AI; nút Xét bài | `out`, `sub` | Mở `DecisionDialog` chế độ xét |
| SC-004 E8.1, SC-008 E5.1; FR-10.01/04 | `CaseView` | Nút Cảnh cáo | `sub` | Mở `DecisionDialog` chế độ cảnh cáo |
| SC-004 E9.1/E10.1; FR-14.01/02 | `CaseView` | Nút Ban | `sub` | Mở `DecisionDialog` chế độ ban |
| SC-004 M5; FR-05.01 | `CaseView` | Nút Kết luận | `sub` | Mở `DecisionDialog` chế độ kết luận |
| SC-004 E13.3, E28.1 | `DecisionDialog` | Lựa chọn Giữ bài hoặc Ẩn bài vi phạm | `in` | `violating`. Gửi A05. |
| SC-004 E8.1, SC-008 E5.1 | `DecisionDialog` | Người nhận cảnh cáo: tác giả hoặc một người báo cáo | `in` | `userId`. Gửi A06. |
| SC-004 E9.1/E10.1 | `DecisionDialog` | Loại ban: Ban (leo thang) hoặc Ban vĩnh viễn | `in` | `kind`. Gửi A07. |
| SC-004 M5, E15 | `DecisionDialog` | Có xử lý hoặc Bác bỏ | `in` | `conclusion`. Gửi A09. |
| FR-05.09, FR-10.01, FR-14.01 | `DecisionDialog` | Lý do | `in` | `reason`. Bắt buộc. |
| SC-004 E4, E21–E25 | `DecisionDialog` | Xác nhận, Hủy, lỗi | `sub`, `out` | Gửi lệnh theo chế độ, hoặc đóng hộp thoại. Hiện lỗi kiểm tra và lỗi nghiệp vụ. |

### 1.3 Thao tác dẫn xuất và owner

| Mã và tên logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner và lý do |
|---|---|---|---|---|
| A01 `listCases` (chung) | Mở hàng chờ, đổi lọc hoặc trang | actor, loại đích, trang | Trang vụ OPEN được thấy, có ưu tiên | Use case: phạm vi thấy cần đọc tác giả bài và vai trò ở module khác |
| A02 `viewCase` (chung + đích bài) | Mở chi tiết | actor, `caseId` | Dữ liệu vụ và bài (kể cả bản lưu), tác giả thật; làm mới mốc giữ nếu actor đang giữ | Use case tổng hợp. `ReportCase` sở hữu `lastHolderActionAt`. M03 cung cấp nội dung bài. |
| A03 `claimCase` (chung) | Nhấn Nhận xử lý | actor, `caseId` | `holder`, `lastHolderActionAt` | `ReportCase` sở hữu bất biến một người giữ (BR-08) |
| A04 `hideContent` (bài) | Xác nhận Ẩn bài | actor, `caseId`, lý do. Bài lấy từ vụ. | `Post.modState = HIDDEN`; nhật ký `HIDE_CONTENT`; trừ điểm; đánh dấu yêu cầu ban nếu tác giả đang HEAVY (A5); vụ vẫn Mở | `Post` sở hữu trạng thái (M03). Use case kiểm quyền giữ và gọi module sở hữu. M12 sở hữu điểm. |
| A05 `reviewFlaggedContent` (bài) | Xác nhận Xét bài | actor, `caseId`, `violating`, lý do | FLAGGED → NORMAL; hoặc FLAGGED → HIDDEN với nhật ký và trừ điểm | `Post` (M03). Từ chối khi bài không còn FLAGGED (FR-07.07). |
| A06 `warnPerson` (chung) | Xác nhận Cảnh cáo | actor, `caseId`, `userId`, lý do. Nội dung liên quan là bài khi `userId` là tác giả. | `Warning` mới, `UserWarningStatus` đổi; hoặc vụ được đánh dấu yêu cầu ban khi tác giả đang HEAVY | `Warning` sở hữu dữ liệu cảnh cáo. `ReportCase` sở hữu cờ yêu cầu ban. Use case điều phối thông báo. |
| A07 `banPerson` (chung) | Xác nhận Ban | actor, `caseId`, `kind`, lý do. Người bị ban là tác giả. | `Ban` ACTIVE, tài khoản BANNED, thu hồi vai trò Mod | `Ban` sở hữu dữ liệu ban. M01 sở hữu trạng thái tài khoản. |
| A09 `concludeCase` (chung) | Xác nhận Kết luận | actor, `caseId`, kết luận, lý do | Vụ RESOLVED; nhật ký; thông báo kết quả chung và chi tiết (có đường khiếu nại khi bài bị ẩn hoặc có cảnh cáo, ban) | `ReportCase` sở hữu kết luận. Use case điều phối thông báo. |

### 1.4 Sơ đồ lớp phân tích

Biến thể dùng [sơ đồ phân tích dùng chung](../M08_common/detail.md#sơ-đồ-phân-tích-dùng-chung) vì cùng ba lớp biên và một lớp điều khiển. Thao tác `hideContent` và `reviewFlaggedContent` áp cho bài. Liên kết `ReportCase "0..*" --> "0..1" Post` là đích của biến thể. `Warning "0..*" --> "0..1" Post` ghi nội dung liên quan (R-M08-14).

![Sơ đồ lớp phân tích dùng chung M08](../M08_common/diagrams/M08-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

| Màn hình | Vùng | Dữ liệu | Điều kiện hiển thị | Gửi |
|---|---|---|---|---|
| SCR-M08-02 (`ModReportsPage`) | FilterBar, DataTable, Pagination | `CaseRow` | Luôn | Chọn dòng điều hướng `/mod/reports/:id` |
| SCR-M08-03 (`ModReportCasePage`), cột trái | `CaseTargetPreview` với `PostCard`: tiêu đề, nội dung, `StatusLabel` cho `modState`, nhãn “Bản lưu” khi bài đã xóa hoặc tự ẩn, tên thật tác giả | `CaseView.target` (kind `POST`) | Luôn | — |
| SCR-M08-03, cột giữa | `CaseReportsTable`, `CaseHistoryTable` | `reports`, `history` | Luôn | — |
| SCR-M08-03, cột phải | `DescriptionList` tóm tắt vụ, mức cảnh cáo tác giả, người giữ, `expiresAt`; `CaseActionPanel` | `CaseView`, `allowedActions` | Nhận xử lý khi `canClaim`. Ẩn bài khi `canHideContent` (bài NORMAL hoặc FLAGGED). Xét bài khi `canReviewFlag` (FLAGGED). Cảnh cáo, Ban, Kết luận khi actor đang giữ. | Mở `CaseDecisionDialog` |
| SCR-M08-04 (`CaseDecisionDialog`) | Radio lựa chọn, Radio người nhận (chỉ khi cảnh cáo), TextArea lý do, hai nút | `draft` | Xác nhận khả dụng khi đủ lựa chọn và lý do không trống | `onConfirm(draft)` |

### 2.2 Lớp client và thuộc tính

Lớp, props và state chung ghi ở [client dùng chung](../M08_common/detail.md#lớp-client-dùng-chung). Phần riêng của bài:

| Lớp biên và trang | Thành phần tường minh, kiểu | Gắn dữ liệu và điều kiện | Sự kiện và đích |
|---|---|---|---|
| `CaseView` → `CaseTargetPreview` | `outPost: PostCard`, `StatusLabel` cho `modState` | `target.kind === 'POST'`; hiện nhãn ẩn danh và tác giả thật khi `isAnonymous` | — |
| `CaseView` → `CaseActionPanel` | `subHideContent: Button` “Ẩn bài” | `allowed.canHideContent` | `onOpen('HIDE_CONTENT')` |
| `CaseView` → `CaseActionPanel` | `subReviewFlag: Button` “Xét bài bị gắn cờ” | `allowed.canReviewFlag` | `onOpen('REVIEW_FLAG')` |
| `DecisionDialog` → `CaseDecisionDialog` | `inChoice: Radio<'KEEP' \| 'HIDE'>` | `mode === 'REVIEW_FLAG'` | Ánh xạ `violating = choice === 'HIDE'` |
| `DecisionDialog` → `CaseDecisionDialog` | `inSubject: Radio<number>` | `mode === 'WARN'`; mặc định là tác giả | `draft.userId` |
| `DecisionDialog` → `CaseDecisionDialog` | `inChoice: Radio<'ESCALATING' \| 'PERMANENT'>` | `mode === 'BAN'` | `draft.choice` |

| Owner | Thuộc tính ẩn | Khởi tạo và nguồn | Cập nhật | Đi vào request |
|---|---|---|---|---|
| `ModReportCasePage` | `dialogMode: DialogMode?` | `null` | Do `CaseActionPanel.onOpen` | Chọn hàm `hideCaseContent`, `reviewCaseFlag`, `warnInCase`, `banInCase`, `concludeCase` |
| `CaseDecisionDialog` | `draft.choice` | `KEEP` (xét), `ESCALATING` (ban), rỗng (kết luận) | Radio | `violating`, `kind`, `conclusion` |
| `CaseDecisionDialog` | `draft.userId` | `currentCase.subject.userId` | Radio người nhận | `WarnRequest.userId` |

### 2.3 Lớp server, hàm và truy cập dữ liệu

Lớp và chữ ký dùng chung ở [hợp đồng server dùng chung](../M08_common/detail.md#3-hợp-đồng-server-dùng-chung). Phần của biến thể bài:

| Module, package, layer | Lớp | Trách nhiệm trong biến thể |
|---|---|---|
| `vn.ishare.workflow.controller` | `ModerationWorkflowController` | `POST …/content-hide`, `…/flag-review`, `…/warnings`, `…/bans`, `…/conclude` |
| `vn.ishare.administration.service.impl.report` | `CaseResolutionServiceImpl` | `hideContentInCase`, `reviewFlagInCase` với nhánh `POST` |
| `vn.ishare.administration.service.report` | `ReportTargetResolver` | Nhánh `POST`: người bị báo cáo là tác giả bài |
| `vn.ishare.post.service.interfaces` (M03) | `PostQueryService`, `PostModerationService` | Đọc bài; đổi `modState` |
| `vn.ishare.statistics.service.interfaces.reward` (M12) | `PointsService` | Trừ điểm của bài bị ẩn |

| Thao tác | Lớp khai báo và hàm | Input có kiểu và nguồn | Return có kiểu | Mục đích, caller, lỗi hoặc ghi |
|---|---|---|---|---|
| A02 | `ReportTargetResolver.resolve` (nhánh POST) → `PostQueryService.findPost(long postId)` | `k.postId` | `Optional<PostRef>` (`authorId, modState, anonymous, groupId`) | Lấy tác giả, rồi `UserQueryService.findSummary(authorId)` để có vai trò |
| A02 | `PostQueryService.getForModeration(ContentKind.POST, postId)` | `k.postId` | `ReviewView` (`title, body, publishState, modState, isAnonymous, authorId, archived`) | Nội dung hoặc bản lưu trong ngữ cảnh vụ (BR-15) |
| A04 | `ModerationWorkflowService.hideContent` | `CurrentUser actor, long caseId, String reason` | `MeasureResult` | Mở giao dịch, gọi A04 rồi trừ điểm |
| A04 | `CaseResolutionService.hideContentInCase` | như trên | `ContentMeasureOutcome(POST, postId, authorId, expiresAt)` | Guard S4. `CONFLICT` khi đích không phải nội dung. `CONFLICT` khi `modState = HIDDEN`. |
| A04 | `PostModerationService.hideByModeration(long postId, long actorId, String reason)` | `k.postId`, `actor.id`, lý do | `void`, `posts.mod_state = HIDDEN` | M03 ghi |
| A04, A05 | `AuditService.moderation(ModerationEntry.of(actor.id, HIDE_CONTENT, reason).post(postId).reportCase(caseId).targetUser(authorId))` | — | `void` | Insert `moderation_logs`. `both` khi actor là Admin. |
| A04, A05 | `PointsService.deductForContent(ContentKind.POST, long postId)` | Từ outcome | `void` | M12 trừ điểm upvote đang hiệu lực, đặt `is_points_deducted`, `deducted_points`; trừ tối đa một lần |
| A05 | `ModerationWorkflowService.reviewFlag` | `CurrentUser actor, long caseId, boolean violating, String reason` | `MeasureResult` | Trừ điểm khi `violating` |
| A05 | `CaseResolutionService.reviewFlagInCase` | như trên | `ReviewOutcome(POST, postId, violating, deductPoints, expiresAt)` | `CONFLICT` khi `modState ≠ FLAGGED` |
| A05 | `PostModerationService.resolveFlag(long postId, long actorId, boolean violating)` | — | `void`, FLAGGED → NORMAL hoặc HIDDEN | M03 ghi. Không tự tăng cảnh cáo (FR-07.05). |
| A06 | `CaseResolutionService.warnInCase` → `SanctionService.warn(actor, userId, reason, k, ContentKind.POST, postId)` | Nội dung liên quan là bài khi `userId = authorId`; rỗng khi cảnh cáo người báo cáo | `WarnCaseOutcome` | Xem S5 chung |
| A07 | `CaseResolutionService.banInCase` → `SanctionService.ban(actor, authorId, k, kind, reason)` | — | `BanOutcome` | Xem S6 chung |
| A09 | `CaseResolutionService.conclude` | — | `ConclusionOutcome` | `MeasureSummary.postHidden = true` khi nhật ký vụ có `HIDE_CONTENT` cho bài, nên `appealable = true` |

### 2.4 Entity và sơ đồ kết quả

| Entity hoặc trường | Mô hình | Dùng trong biến thể |
|---|---|---|
| `ReportCase.postId` | CD-M08 R-M08-04, DB `report_cases.post_id` | Xác định đích |
| `Post.modState`, `isPointsDeducted`, `deductedPoints` | CD-M03 (NORMAL, FLAGGED, HIDDEN) | M03 và M12 đổi qua service sở hữu |
| `Warning.postId` | CD-M08 R-M08-14 | Ghi khi cảnh cáo tác giả |
| `ModerationLog` (`HIDE_CONTENT`, `post_id`, `report_case_id`) | CD-M08 R-M08-21, R-M08-25 | Ẩn bài; tính `postHidden` lúc kết luận |

Sơ đồ lớp client dùng chung và sơ đồ lớp server hợp nhất của biến thể nằm trong [detail](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế). Giả định áp dụng: GAP-SC-M08-001, GAP-SC-M08-005, A2, A3, A4, A5 (xem [mục 6 chung](../M08_common/detail.md#6-gap-và-giả-định-triển-khai)).
