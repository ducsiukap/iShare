<!-- [Vietnamese Doc] Tài liệu thiết kế chi tiết phần dùng chung cho tính năng M08 — Xử lý báo cáo vi phạm. -->

# M08-00 — Chi tiết phần dùng chung: Xử lý báo cáo vi phạm

Tài liệu này gom toàn bộ phân tích, thiết kế tĩnh, hợp đồng giao vận và sơ đồ dùng chung cho tính năng **M08 — Xử lý báo cáo vi phạm** (`M08-report-handling`). Bốn biến thể theo loại đối tượng bị báo cáo dẫn chiếu trực tiếp các giai đoạn dùng chung tại đây và chỉ mô tả phần khác biệt về biện pháp, module sở hữu trạng thái, thông báo và nhánh lỗi riêng.

## 1. Danh sách luồng đã xác nhận và phạm vi phân tách

Mod hoặc Admin thực hiện trọn hành trình: **mở hàng chờ (`SCR-M08-02`) → mở chi tiết vụ (`SCR-M08-03`) → nhận xử lý (`claim`) → áp dụng một hoặc nhiều biện pháp độc lập (mỗi biện pháp là một lệnh commit riêng trong khi vụ còn `OPEN`) → kết luận vụ (`SCR-M08-04` / `conclude`)**.

| Biến thể | Tác nhân, điểm vào và kết quả nghiệp vụ | Điểm làm thay đổi thiết kế | Phạm vi SC / US | Tài liệu chi tiết & báo cáo |
|---|---|---|---|---|
| **Bài viết** (`M08_post-report`) | Mod / Admin (`ACT-008`, `ACT-007`) mở vụ có `targetType = POST` từ `/mod/reports` đến khi kết luận `ACTION_TAKEN` hoặc `DISMISSED`. | Biện pháp nội dung: **Ẩn bài** (`modState → HIDDEN`, trừ `2` điểm/upvote) hoặc **Xét bài bị AI gắn cờ** (`FLAGGED → NORMAL/HIDDEN`). Module `post` sở hữu trạng thái `Post`; bài bị ẩn có **đường dẫn khiếu nại** (`appealLink`, M09). | `SC-M08-002`, `003`, `004`, `005`, `006`, `007`, `008`, `010`; `UC-M08-021`, `003..009`, `011`, `014` | [analysis-design](../M08_post-report/analysis-design.md) · [detail](../M08_post-report/detail.md) · [report](../M08_post-report/report.md) |
| **Bình luận** (`M08_comment-report`) | Mod / Admin mở vụ có `targetType = COMMENT` từ `/mod/reports` đến khi kết luận. | Biện pháp nội dung: **Ẩn bình luận** (`modState → HIDDEN`, trừ `1` điểm/upvote) hoặc **Xét bình luận bị AI ẩn 0,5–<0,9** (khôi phục `NORMAL` không trừ điểm, hoặc giữ `HIDDEN` + trừ điểm + đánh dấu `isBanRequest` nếu tác giả `HEAVY`). Module `post` sở hữu `Comment`; bình luận bị ẩn **không có đường dẫn khiếu nại** (`appealLink = null`). | `SC-M08-002`, `003`, `004` (`E7`, `E14`, `E16`), `005` (`E4`), `006` (`E2..E5`), `007` (`E1`), `008`, `010`; `UC-M08-021`, `003..009`, `011`, `014` | [analysis-design](../M08_comment-report/analysis-design.md) · [detail](../M08_comment-report/detail.md) · [report](../M08_comment-report/report.md) |
| **Người dùng** (`M08_user-report`) | Mod / Admin mở vụ có `targetType = USER` từ `/mod/reports` đến khi kết luận. | Chỉ có chế tài tài khoản: **Cảnh cáo** (`Warning`) hoặc **Ban** (`Ban` leo thang 30/90/vĩnh viễn hoặc `Ban vĩnh viễn` thủ công); không gỡ avatar/bio (`BR-M08-17`). `administration` lưu `Warning`/`Ban`; `user` cập nhật `UserWarningStatus` (`ban_ends_at`), `User.status = BANNED`, thu hồi phiên (`SessionService.revokeAll`), thu hồi vai trò Mod nếu target là Mod; `group` chạy `OwnerSuccessionService.handleOwnerUnavailable`. Cảnh cáo người đã `HEAVY` **commit** `report_cases.is_ban_request = true` và trả `409 BAN_REQUIRED`. | `SC-M08-002`, `003`, `004` (`E8..E10`, `E23..E25`), `005` (`E6`), `008`, `010`; `UC-M08-021`, `003..006`, `009`, `011`, `014` | [analysis-design](../M08_user-report/analysis-design.md) · [detail](../M08_user-report/detail.md) · [report](../M08_user-report/report.md) |
| **Nhóm** (`M08_group-report`) | Mod / Admin mở vụ có `targetType = GROUP` từ `/mod/reports` đến khi kết luận. | Biện pháp nhóm: **Ẩn nhóm** (`NORMAL/LOCKED → HIDDEN`, bất khả nghịch, không bỏ ẩn) hoặc **Khóa nhóm** (`NORMAL → LOCKED`, áp `D-LOCK`, vẫn đọc). Module `group` sở hữu `Group.modState`; **Owner** là người bị báo cáo (nhận thông báo kết luận khi `ACTION_TAKEN`, không có đường khiếu nại cho biện pháp nhóm), đồng thời Mod/Admin có thể cảnh cáo hoặc ban Owner riêng (ban Owner kích hoạt chuyển Owner theo M11, `GAP-SC-M08-006`). | `SC-M08-002`, `003`, `004` (`E11`, `E12`, `E27`), `005` (`E5`), `008` (`E6`), `010` (`E12`), `013`, `014`; `UC-M08-021`, `003..006`, `009`, `011`, `015` | [analysis-design](../M08_group-report/analysis-design.md) · [detail](../M08_group-report/detail.md) · [report](../M08_group-report/report.md) |

> **Ngoài phạm vi hành trình này:** gửi báo cáo người dùng (`SC-M08-001`), thao tác trực tiếp không cần vụ gồm bỏ cảnh cáo AI (`SC-M08-009`), gỡ ban (`SC-M08-011`, `SCR-M08-07`), mở khóa nhóm (`SC-M08-015`, `SCR-M11-03`), xem mức cảnh cáo cá nhân (`SC-M08-012`), tra cứu nhật ký kiểm duyệt (`SC-M08-016`) và quét AI nền (`AUT-M08-002/003`).

## 2. Cơ sở nguồn, phiên bản và trạng thái phê duyệt

| Tài liệu nguồn | Đường dẫn | Phiên bản | Ngày | Trạng thái phê duyệt |
|---|---|---|---|---|
| FR-M08 | `docs/specs/fr/FR-M08.md` | 1.7 | 2026-10-24 | **Đã chốt** |
| US-M08 | `docs/specs/us/US-M08.md` | skill 2.3 | 2026-11-24 | **Chờ duyệt** |
| SC-M08 | `docs/specs/scenarios/M08/SC-M08.md` | skill 1.5 | 2026-11-29 | **Đang soạn** |
| ARCH-001 | `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 | 2026-12-05 | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| Downstream Changes v0.5 | `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | v0.5 | 2026-12-05 | **Chưa áp vào DB/CD/code** |
| CD-M08 / DB-M08 | `.agents/.claude/system_analysis/output/data-model/cd/CD-M08.md`, `db/DB-M08.md` | 1.0 | 2026-11-20 / 2026-11-22 | **Đã chốt** (chờ bổ sung delta v0.5; bảng đầu CD-M08 còn ghi nhầm "Bản nháp 0.1") |
| CD-M01 / M03 / M04 / M07 / M10 / M11 | `.agents/.claude/system_analysis/output/data-model/cd/CD-M01/03/04/07/10/11.md` | 1.0 | 2026-11-20 | **Đã chốt** |
| Bàn giao UI | `docs/specs/design/screen-inventory.md` (1.1), `handoff/routes.md` (1.1), `handoff/UI-KIT.md` (1.2), `DESIGN.md` (1.3) | 1.1–1.3 | 2026-12-05 | **Đã chốt** |
| Artboard cục bộ | `docs/resources/design/canvas/giao-dien/project/SCR-M08-02..04--*.dc.html` | 2026-12-05 | 2026-12-05 | **Đã chốt** (bản sao canvas) |
| Mã nguồn FE nền | `source/frontend/src/shared/api.ts`, `auth.ts`, `features/administration/routes.tsx`, `api.ts`, `types.ts` | hiện hành | — | Skeleton nền (chưa cài phần báo cáo trong `administration/api.ts`) |

## 3. Các giai đoạn dùng chung: Phân tích & Thiết kế tĩnh

Ba lớp biên logic dùng chung cho cả bốn biến thể:
1. **`ReportQueueScreen`** → `ModReportsPage` (`SCR-M08-02`, route `/mod/reports`, guard `MODERATOR`, khung `ConsoleLayout` / `AdminShell` + `PageLayout --admin`).
2. **`ReportCaseDetailScreen`** → `ModReportCasePage` (`SCR-M08-03`, route `/mod/reports/:id`, guard `MODERATOR`, khung `ConsoleLayout` / `AdminShell` + `PageLayout --admin3`).
3. **`CaseActionDialog`** → `CaseDecisionDialog` (`SCR-M08-04`, hộp thoại trong `/mod/reports/:id`, tái sử dụng cho cảnh cáo, ban, ẩn nội dung, ẩn/khóa nhóm và kết luận vụ vì luôn thao tác trong cùng trang chi tiết).

### 3.1 Giai đoạn S1 — Xem hàng chờ vụ báo cáo (`SC-M08-002 M1–M2, E2, E4–E10`)

#### Truy vết phân tích (SC → control → thao tác logic)

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, kết quả và lớp sở hữu |
|---|---|---|---|
| `SC-M08-002 M1–M2`, `E2` (AI tắt vẫn xem), `E4/E5/E10` (ẩn vụ tự thân & vụ về Mod khỏi Mod), `E6/E9` (Admin), `E7/E8` (từ chối User/Guest) | `ReportQueueScreen` (`SCR-M08-02`) | `targetTypeFilter` (`in`, `sub`: `Tất cả / Bài viết / Bình luận / Người dùng / Nhóm`)<br>`sourceFilter` (`in`, `sub`: `Tất cả / Người dùng / AI gắn cờ`)<br>`caseTable` (`out`, `sub`: danh sách vụ gồm mã vụ, tiêu đề/đối tượng, nhãn `Yêu cầu ban`, lý do nặng nhất, số báo cáo, điểm ưu tiên, nguồn, trạng thái giữ)<br>`totalOpenCount` (`out`)<br>`pagination` (`in`, `sub`: chọn trang số) | `A01 listOpenReportCases(actor, targetType?, source?, page, size)` → `PageResponse<CaseQueueRow>` xếp `priorityScore DESC, openedAt ASC, id ASC`. Loại vụ tự thân (post/comment/account của actor) và vụ nhắm post/comment/account của Mod khác khi actor là Mod (`BR-M08-46`). Chủ sở hữu logic: **`ReportCase`** (lọc tập vụ `OPEN`, tính `priorityScore` và trạng thái giữ theo quy tắc 30 phút). |

#### Ánh xạ thiết kế tĩnh phía client (FE)

| Control & trạng thái bàn giao | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn (kiểu, chủ sở hữu, nguồn, reset) | Request / hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Bộ lọc `Đối tượng`, `Nguồn`; trạng thái `default`, `flagged`, `empty`, `loading` (`SCR-M08-02`) | `ModReportsPage` → `FilterBar` (`Select` × 2: `onChange`), `DataTable` (`Link` cột Đối tượng), `StatusLabel`, `Pagination` (`onPageChange`), `EmptyState`, `Skeleton` | **Hiển thị:** cột `Vụ`, `Đối tượng` (+ `StatusLabel tone="danger"` `Yêu cầu ban` khi `banRequested`), `Lý do nặng nhất`, `Số báo cáo`, `Ưu tiên`, `Nguồn`, `Trạng thái` (`Mở · chưa ai giữ` / `Người khác đang giữ: <tên>` / `Đang giữ: bạn`), chân bảng `<N> vụ đang mở`.<br>**Ẩn:** `targetType: ReportTargetType \| 'ALL'` (URL `?targetType=`, mặc định `'ALL'`, đổi → reset `page = 1`); `source: 'ALL' \| 'USER' \| 'AI'` (URL `?source=`, mặc định `'ALL'`, đổi → reset `page = 1`); `page: number` (URL `?page=`, mặc định `1`); `size: number = 20` `(đề xuất thiết kế)`. | `useReportCases({ targetType, source, page, size })` → `AdministrationApi.getReportCases(...)` → `apiFetch<PagedResult<CaseRow>>('/mod/reports', { query })`. | `200` → đổ bảng (hoặc `EmptyState` `"Không còn vụ nào đang mở"` khi `items.length === 0`); `401 TOKEN_EXPIRED` → `refreshOnce()` tự gửi lại; `403 FORBIDDEN` → `ErrorPage` hoặc refresh vai trò; `503 MAINTENANCE` → `AppGate` (`SCR-SHARED-03`). |

#### Ánh xạ thiết kế tĩnh phía server (BE)

| Thao tác | Package, lớp và phương thức | Đầu vào & đầu ra có kiểu | Truy vấn repository, thao tác entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `A01` | `vn.ishare.administration.controller.report.ModReportController.listQueue(...)` → `vn.ishare.administration.service.impl.report.ReportQueueServiceImpl.queue(CurrentUser viewer, ReportQueueFilter filter, Pageable pageable)` | **In:** `CurrentUser viewer` (từ `RequestGateFilter` + `AccountGate`), `ReportQueueFilter(targetType, source)`, `Pageable(page, size)`.<br>**Out:** `PageResponse<CaseRowView>`. | `ReportCaseRepository.findOpenQueuePage(...)` (JPQL chỉ đọc trên `ReportCase`, `Report`, `User`, `Post`, `Comment`, `Group`): lọc `status = OPEN`, loại trừ self-target (`BR-M08-46`) và target có `owner.role = MODERATOR` khi `!viewer.isAdmin()`, tính `priorityScore = max(reasonWeight) + count(reports) * 2`, `heldByOther = ClaimRules.isHeldByOther(holderId, lastHolderActionAt, viewer.id(), now)`, `isBanRequest`. Không ghi DB. | `@Transactional(readOnly = true)`. Guard URL `/api/v1/mod/**` + `RequestGateFilter`: chưa đăng nhập → `401 UNAUTHENTICATED`; `USER` → `403 FORBIDDEN`; vai trò vừa bị giáng trong DB → `403 FORBIDDEN` (FE gọi refresh). |

### 3.2 Giai đoạn S2 — Mở điều tra chi tiết vụ (`SC-M08-002 M3–M4, E1, E3–E10`, `SC-M08-004 M1–M4, E1`)

#### Truy vết phân tích

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, kết quả và lớp sở hữu |
|---|---|---|---|
| `SC-M08-002 M3–M4`, `E1` (nội dung đã xóa/tự ẩn/xóa hẳn xem bản lưu), `E3` (cấm duyệt nội dung ngoài ngữ cảnh), `E4/E5/E10` (ẩn vụ self/Mod) | `ReportCaseDetailScreen` (`SCR-M08-03`) | `caseHeader` (`out`: mã vụ, tên đối tượng, lúc mở, số báo cáo, ưu tiên, `StatusLabel` giữ vụ/kết luận)<br>`targetCard` (`out`: nội dung gốc / bản lưu / danh tính thật tác giả ẩn danh hoặc `DEACTIVATED` / thông tin tài khoản / thông tin nhóm + Owner)<br>`reportsTable` (`out`: người báo cáo hoặc `"Hệ thống (AI)"`, lý do, mô tả/điểm AI, ảnh bằng chứng + nút mở xem lớn `sub`, thời điểm)<br>`historyCard` (`out`: lịch sử vụ đã kết luận của đối tượng và tác giả/Owner)<br>`subjectCard` (`out`: tài khoản, mức cảnh cáo + số lần + hạn thử thách, số lần ban, link `Xem trang xử phạt` `/mod/users/:id` `sub`)<br>`concentrationCard` (`out`: chỉ số tập trung 90 ngày của từng người báo cáo không phải AI) | `A02 getReportCaseDetail(actor, caseId)` → `ReportCaseDetail` (đồng thời làm mới `lastHolderActionAt = now` **chỉ khi** `actor` đang là người giữ hợp lệ của vụ `OPEN`, `BR-M08-09`; người khác xem ở chế độ chỉ đọc **không** đổi `lastHolderActionAt`, `SC-M08-002 M4`). Chủ sở hữu logic: **`ReportCase`** (vụ và báo cáo) phối hợp đọc **`Post`/`Comment`/`User`/`Group`** và **`UserWarningStatus`**. |

#### Ánh xạ thiết kế tĩnh phía client (FE)

| Control & trạng thái bàn giao | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn | Request / hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| `SCR-M08-03` các trạng thái chung: `pending`, `held-by-other`, `default` (bạn giữ), `released`, `concluded`, `deleted`, `target-anonymous`, `ban-required`, `ban-active`, `target-mod`, `target-admin` | `ModReportCasePage` → `CaseHoldBar`, `CaseActionPanel`, `CaseTargetView`, `DataTable` (Các báo cáo), `CaseEvidenceLightbox` (mở từ nút thumbnail `aria-label="Xem lớn ảnh bằng chứng N"`), `CaseAsidePanel` (`DescriptionList` × 3 + `Link` `/mod/users/:id`), `InlineAlert`, `StatusLabel` | **Hiển thị:** theo bảng artboard `SCR-M08-03` (`pending`: nút `Nhận xử lý` bật; `held-by-other`: nhãn `Đang giữ: <tên>`, nút `Nhận xử lý` disabled, không hiện khung `Biện pháp`; `default`: khung `Biện pháp` + dòng `Đã áp dụng: ...` + 2 nút `Kết luận: Có xử lý` / `Kết luận: Bác bỏ`; `concluded`: khối chỉ đọc `Kết luận / Lý do / Người kết luận / Lúc / Biện pháp`).<br>**Ẩn:** `caseId: number` (từ `useParams().id`); `lightboxImageUrl: string \| null` (state cục bộ, mở/đóng ảnh bằng chứng); `wasReleasedNotice: boolean` (đặt `true` khi mutation trả `409 CASE_NOT_HELD`, reset khi claim lại thành công). | `useReportCase(caseId)` → `AdministrationApi.getReportCase(caseId)` → `apiFetch<CaseDetailView>('/mod/reports/' + caseId)`. | `200` → hiển thị đúng trạng thái theo `holdState` (`UNHELD \| HELD_BY_ME \| HELD_BY_OTHER \| RESOLVED`) và `targetType`; `404 NOT_FOUND` (vụ không tồn tại, hoặc vụ về chính mình / Mod khác theo `BR-M08-46`) → `ErrorState` (`SCR-SHARED-04 not-found`); `403 FORBIDDEN` → `ErrorPage`. |

#### Ánh xạ thiết kế tĩnh phía server (BE)

| Thao tác | Package, lớp và phương thức | Đầu vào & đầu ra có kiểu | Truy vấn repository, thao tác entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `A02` | `ModReportController.getDetail(long caseId)` → `ReportQueueServiceImpl.getDetail(CurrentUser viewer, long caseId)` | **In:** `CurrentUser viewer`, `long caseId`.<br>**Out:** `CaseDetailView` (gồm `holdState`, `holderName`, `appliedMeasures[]`, `target`, `reports[]`, `evidences[]`, `history`, `subjectSanctionSummary`, `reporterMetrics[]`, `isBanRequest`, `conclusion?`). | 1) `ReportCaseRepository.findById(caseId)` (không thấy → `404 NOT_FOUND`).<br>2) `CaseAccessGuard.requireCanAccess(viewer, reportCase, subjectUser)` (tự nhắm mình hoặc Mod xem vụ Mod khác → `404 NOT_FOUND`, ẩn hoàn toàn theo `BR-M08-46`).<br>3) Nếu `status == OPEN` và `holderId == viewer.id()` và `!ClaimRules.isExpired(lastHolderActionAt, now)` → cập nhật `reportCase.touchHold(now)` (chỉ người giữ mới làm mới mốc, `BR-M08-09`; người khác xem không ghi).<br>4) Đọc nội dung đích theo ngữ cảnh vụ (`PostQueryService.getForModeration` cho `POST`/`COMMENT` — lấy cả bản xóa/tự ẩn/xóa hẳn và tác giả thật, không mở duyệt ngoài vụ `FR-M08-04.07`; `UserQueryService` cho `USER`; `GroupQueryService.findGroup` cho `GROUP`).<br>5) `ReportRepository.findByReportCaseIdWithEvidences(caseId)`; `ReportCaseRepository.findConcludedHistory(...)`; `FalseReportMetric.targetConcentration(reporterId, target, now)` trên cửa sổ `(now - 90×24h, now]` (loại trừ đúng mốc biên `concludedAt == now - 90×24h` theo `BR-M08-19`).<br>6) Đọc `UserQueryService.getRestriction(subjectUserId)` & `BanRepository.countEffectiveBans(subjectUserId)` + `findActiveByBannedUserId(subjectUserId)`. | `@Transactional` (read-write có điều kiện: chỉ phát sinh `UPDATE report_cases SET last_holder_action_at = ?` khi chính người giữ mở xem; tránh ghi khi người khác xem chỉ đọc). Không ghi `ModerationLog`. |

### 3.3 Giai đoạn S3 — Nhận xử lý vụ và cơ chế tự nhả 30 phút (`SC-M08-003`, `SC-M08-004 M3–M4, E2, E3, E20`, `AUT-M08-001`)

#### Truy vết phân tích

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, kết quả và lớp sở hữu |
|---|---|---|---|
| `SC-M08-003 M1–M2`, `E1` (người khác giữ), `E2` (vụ đã đóng), `E3/E4/E9` (self/Mod khác), `E5/E8` (Admin), `E6/E7` (User/Guest); `SC-M08-005 E10` (nhận lại sau tự nhả 30 phút) | `ReportCaseDetailScreen` (`SCR-M08-03`, trạng thái `pending` / `released`) | `claimButton` (`sub`: nút `"Nhận xử lý"`, bật khi `UNHELD`, tắt khi `HELD_BY_OTHER`, ẩn khi `HELD_BY_ME` hoặc `RESOLVED`) | `A03 claimReportCase(actor, caseId)` → `ClaimResult(caseId, holderId, holderName, lastHolderActionAt)`. Kiểm quyền staff & phạm vi, vụ còn `OPEN`, chưa ai giữ hoặc mốc giữ cũ đã hết hạn `≥ 30 phút`; gán `holder = actor`, `lastHolderActionAt = now`. **Không** ghi `ModerationLog` (`FR-M08-16.07`). Chủ sở hữu logic: **`ReportCase`**. |

#### Ánh xạ thiết kế tĩnh phía client (FE)

| Control & trạng thái bàn giao | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn | Request / hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Nút `Nhận xử lý` (`SCR-M08-03` `pending`, `held-by-other`, `released`) | `CaseHoldBar` → `Button variant="primary"` (`onClick → onClaim()`) → `ModReportCasePage.handleClaim()` | **Hiển thị:** nhãn trạng thái chuyển `Mở · chưa ai giữ` → `Đang giữ: bạn`; mở khóa `CaseActionPanel`.<br>**Ẩn:** `claimMutation.isPending: boolean` (tắt nút + `aria-busy` tránh gửi đúp). | `useClaimCaseMutation(caseId)` → `AdministrationApi.claimCase(caseId)` → `apiFetch<ClaimResponse>('/mod/reports/' + caseId + '/claim', { method: 'POST' })`. | `200` → xóa cờ `wasReleasedNotice`, `invalidateQueries(['administration','reports',caseId])` & `['administration','reports']`, hiện `Toast tone="success"`.<br>`409 CASE_HELD_BY_OTHER` → invalidate tải lại (chuyển sang `held-by-other`), `Toast tone="warning"` báo người khác đang giữ.<br>`409 CASE_ALREADY_CONCLUDED` → tải lại (chuyển sang `concluded`), `Toast`.<br>`404 NOT_FOUND` → chuyển `ErrorState`. |

#### Ánh xạ thiết kế tĩnh phía server (BE)

| Thao tác | Package, lớp và phương thức | Đầu vào & đầu ra có kiểu | Truy vấn repository, thao tác entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `A03` | `ModReportController.claim(long caseId)` → `ReportQueueServiceImpl.claim(CurrentUser actor, long caseId)` | **In:** `CurrentUser actor`, `long caseId`.<br>**Out:** `ClaimResponse(caseId, holderId, holderDisplayName, lastHolderActionAt, expiresAt)`. | 1) `ReportCaseRepository.findById(caseId)` → `404 NOT_FOUND` nếu không tồn tại.<br>2) `CaseAccessGuard.requireCanAccess(actor, reportCase, subjectUser)` → `404 NOT_FOUND` nếu self-target hoặc Mod với vụ của Mod khác.<br>3) Kiểm tra nhanh `status == RESOLVED` → `409 CASE_ALREADY_CONCLUDED`.<br>4) **Cập nhật nguyên tử có điều kiện** (`ARCH-001` §5.7.8): `ReportCaseRepository.claimIfAvailable(caseId, actor.id(), now, now.minus(ClaimRules.TIMEOUT))` với SQL `UPDATE report_cases SET holder_id = :actorId, last_holder_action_at = :now WHERE id = :caseId AND status = 'OPEN' AND (holder_id IS NULL OR holder_id = :actorId OR last_holder_action_at <= :cutoff)`.<br>5) Nếu số dòng cập nhật `== 0`: đọc lại `ReportCase` để phân biệt `RESOLVED` (`409 CASE_ALREADY_CONCLUDED`) hay đang do người khác giữ (`409 CASE_HELD_BY_OTHER` kèm `holderName`). Không ghi `ModerationLog` (`FR-M08-16.07`). | `@Transactional`. Chống tranh chấp đồng thời hai Mod bấm Nhận cùng lúc ở mức DB (không cần job nhả claim; `last_holder_action_at <= now - 30m` coi là đã nhả). Rollback khi ném `BusinessException`. |

### 3.4 Giai đoạn S4 — Khung mở hộp thoại & gửi biện pháp độc lập (`SCR-M08-03` + `SCR-M08-04`)

Mọi biện pháp trong vụ (`Ẩn bài`, `Ẩn bình luận`, `Giữ/Ẩn nội dung AI gắn cờ`, `Cảnh cáo tác giả/người dùng/Owner/người báo cáo ác ý`, `Ban` / `Ban vĩnh viễn`, `Ẩn nhóm`, `Khóa nhóm`) đều dùng chung một mô hình thực thi phía client:
- **Mỗi biện pháp là một lệnh riêng, commit độc lập** khi vụ còn `OPEN` và đang do `actor` giữ (`SC-M08-004`, `ARCH-001` §5.15.1).
- Khi mở `CaseDecisionDialog` (`SCR-M08-04`): nhập `reason` bắt buộc (trừ thao tác `Giữ nội dung` AI gắn cờ nếu không yêu cầu lý do — chi tiết tại biến thể `post`/`comment`), chọn `BanKind` (`TEMPORARY` leo thang / `PERMANENT` thủ công) cho Ban, hoặc chọn `reporterId` cho `Cảnh cáo người báo cáo ác ý`.
- **Chi tiết từng biện pháp** (tên endpoint, payload, service, entity và nhánh lỗi) nằm trong bốn thư mục biến thể.
- **Lệnh mất quyền giữ giữa chừng (`SC-M08-005 E9/E10`, `SC-M08-007 E6/E7`, `SC-M08-008 E13/E14`, `SC-M08-010 E10/E11`, `SC-M08-013 E3/E4`, `SC-M08-014 E2/E3`):**
  - Nếu vụ tự nhả sau 30 phút (hiện chưa ai giữ) → backend trả `409 CASE_NOT_HELD` `(đề xuất chi tiết hóa từ ARCH §5.15.4 CASE_HELD_BY_OTHER để FE phân biệt trạng thái artboard released vs held-by-other)`; FE đóng dialog, đặt `wasReleasedNotice = true`, tải lại vụ về trạng thái `SCR-M08-03--released` (`InlineAlert` `"Vụ đã tự nhả — Bạn không thao tác trong 30 phút..."`) và bật nút `Nhận xử lý`.
  - Nếu người khác đã nhận vụ → backend trả `409 CASE_HELD_BY_OTHER` (kèm `holderName`); FE đóng dialog, tải lại vụ về trạng thái `held-by-other`.

### 3.5 Giai đoạn S5 — Kết luận vụ báo cáo (`SC-M08-004 M5–M6, E4, E5, E15, E19, E20, E26`, `SC-M08-005`)

#### Truy vết phân tích

| Bước SC và kết quả quan sát | Màn hình / hộp thoại | Control `in` / `out` / `sub` | Thao tác logic, đầu vào, kết quả và lớp sở hữu |
|---|---|---|---|
| `SC-M08-005 M1–M2` (`Bác bỏ`), `E1` (thiếu lý do), `E2` (đã đóng), `E3..E6` (`Có xử lý` cho 4 loại target), `E7..E10` (quyền/mất giữ), `E11..E15` (Admin/User/Guest) | `ReportCaseDetailScreen` (`SCR-M08-03`) → `CaseActionDialog` (`SCR-M08-04--conclude`) | `concludeActionTakenBtn` (`sub`: `"Kết luận: Có xử lý"`, tắt khi `isBanRequest == true` mà chưa ban trong vụ theo `SCR-M08-03--ban-required`)<br>`concludeDismissedBtn` (`sub`: `"Kết luận: Bác bỏ"`)<br>`conclusionRadio` (`in`: `Có xử lý` / `Bác bỏ`)<br>`reasonInput` (`in`: lý do kết luận, bắt buộc, không cần trùng lý do báo cáo `FR-M08-05.03`)<br>`appliedMeasuresSummary` (`out`: danh sách biện pháp đã áp trong vụ)<br>`submitConcludeBtn` (`sub`: `"Kết luận"`) | `A04 concludeReportCase(actor, caseId, conclusion, reason)` → `CaseConcludedResult`. Đóng `ReportCase` (`OPEN → RESOLVED`), lưu `conclusion`, `conclusionReason`, `concludedBy`, `concludedAt`, đóng mọi báo cáo mở cùng kết luận (dẫn xuất qua FK `report_case_id` trong DB-M08), ghi `ModerationLog(CONCLUDE_CASE)` (và `AdminLog(CONCLUDE_CASE)` nếu Admin), tạo thông báo kết quả chung cho mọi người báo cáo là người dùng (`REPORT_RESULT`) và thông báo chi tiết cho người bị báo cáo / Owner **chỉ khi `ACTION_TAKEN`** theo quy tắc `appealLink` từng loại đối tượng (`BR-M08-12/13/14`). Chủ sở hữu logic: **`ReportCase`** (chuyển trạng thái đóng vụ) và **`ModerationWorkflow`** (điều phối thông báo M07 & audit). |

#### Ánh xạ thiết kế tĩnh phía client (FE)

| Control & trạng thái bàn giao | Component & sự kiện | Dữ liệu hiển thị & trạng thái ẩn | Request / hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| Hai nút `Kết luận: Có xử lý` / `Kết luận: Bác bỏ` trên `SCR-M08-03` và hộp thoại `SCR-M08-04--conclude` | `CaseActionPanel` (`onCommand('CONCLUDE', preset)`) → `ModReportCasePage` → `CaseDecisionDialog` (`Dialog`, `Radio`, `TextArea`, `Button`) | **Hiển thị:** tiêu đề `"Kết luận vụ K{id}"`, radio `Có xử lý` / `Bác bỏ` (chọn sẵn theo nút bấm), `TextArea` `Lý do (bắt buộc)`, dòng tóm tắt `Đã áp dụng: ...`, nút `Hủy` / `Kết luận`.<br>**Ẩn:** `dialogState: DecisionDialogState \| null` (`{ kind: 'CONCLUDE', presetConclusion: ReportConclusion }`); `reason: string` (khởi tạo `''`, reset khi đóng); `fieldError: string \| null`; `commandError: string \| null`. | Kiểm `reason.trim().length > 0` tại client (rỗng → hiện `"Vui lòng nhập lý do"`, chặn gửi). Hợp lệ → `useConcludeCaseMutation(caseId)` → `apiFetch<CaseConcludedResponse>('/mod/reports/' + caseId + '/conclude', { method: 'POST', body: { conclusion, reason } })`. | `200` → đóng dialog, `invalidateQueries` vụ & hàng chờ (trang chuyển `concluded` chỉ đọc), `Toast tone="success"`.<br>`400 VALIDATION_FAILED` → giữ dialog & chữ đã nhập, hiện lỗi tại ô `reason`.<br>`409 CASE_NOT_HELD` / `CASE_HELD_BY_OTHER` / `CASE_ALREADY_CONCLUDED` → đóng dialog, tải lại vụ, hiện trạng thái tương ứng (`released` / `held-by-other` / `concluded`).<br>`409 BAN_REQUIRED` → đóng dialog, tải lại vụ, nhắc ban trước khi kết luận `Có xử lý`. |

#### Ánh xạ thiết kế tĩnh phía server (BE)

| Thao tác | Package, lớp và phương thức | Đầu vào & đầu ra có kiểu | Truy vấn repository, thao tác entity & trường tác động | Giao dịch & hành vi lỗi |
|---|---|---|---|---|
| `A04` | `vn.ishare.workflow.controller.ModerationWorkflowController.conclude(long caseId, ConcludeCaseRequest req)` → `ModerationWorkflowServiceImpl.concludeCase(CurrentUser actor, long caseId, ReportConclusion conclusion, String reason)` → `CaseResolutionServiceImpl.conclude(...)` | **In:** `CurrentUser actor`, `long caseId`, `ReportConclusion conclusion`, `String reason`.<br>**Out:** `CaseConcludedResponse(caseId, status, conclusion, conclusionReason, concludedBy, concludedAt)`. | 1) `ReportCaseRepository.findByIdForUpdate(caseId)` (`PESSIMISTIC_WRITE`).<br>2) `CaseAccessGuard.requireHeldByActor(actor, reportCase, subjectUser, now)`: kiểm phạm vi (`404`), kiểm `OPEN` (`409 CASE_ALREADY_CONCLUDED`), kiểm người giữ & chưa hết hạn 30 phút (`409 CASE_NOT_HELD` nếu đã tự nhả, `409 CASE_HELD_BY_OTHER` nếu người khác giữ).<br>3) Kiểm `reason` không rỗng (`400 VALIDATION_FAILED`).<br>4) Nếu `conclusion == ACTION_TAKEN` và `reportCase.isBanRequest()` mà chưa có `Ban` gắn với `caseId` → `409 BAN_REQUIRED` (theo `SCR-M08-03--ban-required`, `(đề xuất bảo vệ hậu điều kiện)`).<br>5) `reportCase.conclude(conclusion, reason.trim(), actor.id(), now)` (đặt `status = RESOLVED`, `conclusion`, `conclusionReason`, `concludedById`, `concludedAt`, `holderId = null`, `lastHolderActionAt = null`). JPA dirty-checking flush tại commit.<br>6) Ghi audit: Mod → `AuditService.moderation(CONCLUDE_CASE)`; Admin → `AuditService.both(CONCLUDE_CASE, CONCLUDE_CASE)`.<br>7) `ReportRepository.findHumanReporterIdsByCaseId(caseId)` → `NotificationService.notify(reporterId, REPORT_RESULT, genericRefs)` (bỏ qua mục AI `is_ai_created = true` và không gửi cho chính `actor`, không lộ mức xử lý `BR-M08-12`).<br>8) Nếu `conclusion == ACTION_TAKEN`: tra biện pháp đã áp trong `caseId` (ẩn bài/ẩn bình luận/ẩn-khóa nhóm/cảnh cáo/ban) → `NotificationService.notify(subjectUserId, eventType, detailRefs)` (ẩn danh tính/lý do/mô tả/ảnh người báo cáo `BR-M08-14`; chỉ kèm `appealLink` cho bài bị ẩn, cảnh cáo, ban; **không** kèm cho bình luận bị ẩn và nhóm bị ẩn/khóa `BR-M08-13`).<br>9) Sau commit (`TransactionTemplate` kết thúc): đẩy SSE `notification.created` + `notification.unread-count` tới các người nhận. | Giao dịch viết quản lý bằng `TransactionTemplate` trong `ModerationWorkflowServiceImpl` (phương thức công khai **không** gắn `@Transactional` để đẩy SSE sau commit đúng `ARCH-001` §5.5). Lỗi trước commit → rollback toàn bộ (vụ vẫn `OPEN`, không ghi log, không lưu thông báo). Mất mạng sau khi server đã commit → dữ liệu đã `RESOLVED`, client không tự suy ra rollback và tải lại vụ để đồng bộ. |

## 4. Quy ước hợp đồng giao vận và lỗi dùng chung

### 4.1 Đường dẫn HTTP chuẩn (`ARCH-001` §5.15.1, §7.5.7)

| Method & Path | Controller | Trách nhiệm |
|---|---|---|
| `GET /api/v1/mod/reports?targetType=&source=&page=&size=` | `ModReportController` | Hàng chờ vụ `OPEN` xếp ưu tiên giảm dần, hòa theo `opened_at ASC`. |
| `GET /api/v1/mod/reports/{caseId}` | `ModReportController` | Chi tiết vụ điều tra; làm mới `last_holder_action_at` chỉ khi caller đang giữ hợp lệ. |
| `POST /api/v1/mod/reports/{caseId}/claim` | `ModReportController` | Nhận xử lý vụ nguyên tử (không ghi `ModerationLog`). |
| `POST /api/v1/mod/reports/{caseId}/content-hide` | `ModerationWorkflowController` | Ẩn bài viết (`M08_post-report`) hoặc bình luận (`M08_comment-report`). |
| `POST /api/v1/mod/reports/{caseId}/flag-review` | `ModerationWorkflowController` | Xét bài `FLAGGED` hoặc bình luận AI ẩn 0,5–<0,9 (`M08_post-report`, `M08_comment-report`). |
| `POST /api/v1/mod/reports/{caseId}/warnings` | `ModerationWorkflowController` | Cảnh cáo đối tượng hoặc người báo cáo ác ý (`M08_user-report` và mọi biến thể). |
| `POST /api/v1/mod/reports/{caseId}/bans` | `ModerationWorkflowController` | Ban leo thang hoặc Ban vĩnh viễn (`M08_user-report` và mọi biến thể). |
| `POST /api/v1/mod/reports/{caseId}/group-moderation` | `ModerationWorkflowController` | Ẩn nhóm hoặc Khóa nhóm (`M08_group-report`). |
| `POST /api/v1/mod/reports/{caseId}/conclude` | `ModerationWorkflowController` | Kết luận vụ (`ACTION_TAKEN` / `DISMISSED`) và gửi thông báo kết quả. |

### 4.2 Chuẩn lỗi RFC 9457 (`application/problem+json`) dùng chung

Mọi ngoại lệ nghiệp vụ (`BusinessException`) hoặc kiểm dữ liệu (`MethodArgumentNotValidException`) thoát khỏi controller được `@RestControllerAdvice` (`ApiExceptionHandler`) ánh xạ thành `ProblemDetail` (`ARCH-001` §5.7.2, §6.5):

| HTTP | `code` | Khi nào xảy ra | Thuộc tính bổ sung (`extra`) | Phản ứng FE (`ModReportCasePage`) |
|---|---|---|---|---|
| `400` | `VALIDATION_FAILED` | Thiếu lý do kết luận / cảnh cáo / ban / ẩn, hoặc tham số sai | `errors: [{ field, message }]` | Giữ dialog & nội dung đã nhập, hiện lỗi dưới trường tương ứng |
| `401` | `TOKEN_EXPIRED` | Access token hết hạn 1 giờ | — | `apiFetch` tự gọi `refreshOnce()` một lần rồi gửi lại request |
| `401` | `UNAUTHENTICATED` | Chưa đăng nhập hoặc phiên `sid` đã bị thu hồi | — | Query: `AppGate` về `/login?next=...`; Mutation: mở hộp đăng nhập giữ nháp |
| `403` | `FORBIDDEN` | Không phải Mod/Admin; Mod cảnh cáo/ban Mod khác; chế tài Admin; vai trò vừa đổi | — | Vai trò đổi → refresh một lần; lỗi quyền → hiện lỗi tại chỗ hoặc `ErrorPage` |
| `404` | `NOT_FOUND` | Vụ không tồn tại, hoặc vụ về chính mình / Mod khác (Mod gọi) | — | Hiển thị `ErrorState` (`SCR-SHARED-04 not-found`) |
| `409` | `CASE_HELD_BY_OTHER` | Người khác đang giữ vụ khi bấm Nhận hoặc gửi lệnh | `holderName` | Đóng dialog (nếu mở), tải lại vụ sang trạng thái `held-by-other`, `Toast` |
| `409` | `CASE_NOT_HELD` `(đề xuất chi tiết hóa)` | Quyền giữ đã tự nhả sau 30 phút (hiện chưa ai giữ) khi gửi biện pháp/kết luận | `caseId` | Đóng dialog, bật `wasReleasedNotice`, tải lại vụ sang trạng thái `released` |
| `409` | `CASE_ALREADY_CONCLUDED` | Vụ đã `RESOLVED` khi nhận xử lý, áp biện pháp hoặc kết luận lại | `caseId`, `conclusion` | Đóng dialog, tải lại vụ sang trạng thái `concluded` chỉ đọc |
| `409` | `BAN_REQUIRED` *(tương đương `WARNING_LEVEL_HEAVY` ở ví dụ skill)* | Cảnh cáo người đang ở mức `HEAVY` (**đã commit** `is_ban_request = true`), hoặc kết luận `Có xử lý` khi còn yêu cầu ban chưa ban | `caseId`, `userId`, `isBanRequest: true` | Tải lại vụ (hiển thị banner `Vụ có yêu cầu ban`), gợi ý mở hộp Ban |
| `409` | `CONFLICT` | Nội dung đã `HIDDEN`, bài không còn `FLAGGED`, nhóm đã `HIDDEN`, hoặc người dùng đang có ban `ACTIVE` | — | Giữ hoặc đóng dialog tùy thao tác, tải lại vụ và báo trạng thái hiện hành |
| `503` | `MAINTENANCE` | Hệ thống bảo trì (Mod bị chặn, Admin vẫn đi qua) | — | `AppGate` chuyển sang `SCR-SHARED-03` |

Ví dụ phản hồi lỗi `409 CASE_HELD_BY_OTHER`:

```json
{
  "type": "about:blank",
  "title": "Vụ đang được người khác giữ",
  "status": 409,
  "detail": "Hà đang giữ vụ này. Bạn chỉ có thể xem chi tiết cho tới khi vụ được nhả.",
  "instance": "/api/v1/mod/reports/81/claim",
  "code": "CASE_HELD_BY_OTHER",
  "holderName": "Hà"
}
```

## 5. Điểm chưa chốt (GAP) và phụ thuộc dùng chung

| Mã | Loại | Mô tả & cách xử lý trong thiết kế hiện tại |
|---|---|---|
| `GAP-SC-M08-001` | SC GAP (`open`, `blocking`) | Mẫu số chỉ số tập trung `BR-M08-19` bằng `0` (người báo cáo chưa có báo cáo đã xử lý trong 90 × 24h) chưa chốt cách hiển thị. Thiết kế đề xuất BE trả `{ dismissedCount: 0, totalResolvedCount: 0, ratio: null }` và FE hiển thị `0 / 0` `(đề xuất thiết kế)`, không chặn xem vụ. |
| `GAP-SC-M08-004` | SC GAP / Lệch SC–ARCH (`open`) | `FR-M08-02.06/02.09/03.07/03.09` chỉ nêu ẩn vụ post/comment/account của chính mình hoặc Mod khác; chưa chốt vụ **nhóm** có Owner là chính staff hoặc Mod khác. `ARCH-001` v0.5 §5.15.1 đề xuất mở rộng luật ẩn sang cả nhóm thuộc chính người xem / Mod khác; thiết kế theo hướng tách cấu hình trong `CaseAccessGuard` và ghi nhận xung đột chờ chốt nghiệp vụ. |
| `GAP-SC-M08-005` | SC GAP (`open`, `blocking`) | Chưa chốt ý nghĩa kết luận khi đã áp biện pháp rồi chọn `Bác bỏ`, hoặc chỉ cảnh cáo người báo cáo ác ý mà kết luận vụ. Thiết kế không tự rollback biện pháp đã commit và không tự ép đổi kết luận; chỉ khóa nút `Kết luận: Có xử lý` khi `isBanRequest = true` mà chưa ban theo artboard `SCR-M08-03--ban-required`. |
| `GAP-SC-M08-006` | SC GAP (`open`, `blocking`) | Ban Owner nhóm làm M11 chuyển Owner ngay (hoặc xóa mềm nhóm nếu chỉ còn Owner); chưa chốt mốc ràng buộc Owner để gửi thông báo kết luận vụ nhóm. Ghi nhận tại biến thể `M08_group-report`. |
| `DEP-DB-M08-v0.5` | Phụ thuộc DB/CD (`downstream-changes.md` §1–2) | Chờ cập nhật `DB-M08` & `CD-M08` v1.1: (1) `user_warning_statuses.ban_ends_at` và chuyển sở hữu bảng sang module `user`; (2) `warnings.target_role`, `bans.target_role`; (3) vị trí lưu vai trò tác giả lúc ẩn bài (`H41`); (4) chỉ mục duy nhất một phần `bans(banned_user_id) WHERE status = 'ACTIVE'`, `report_cases` theo từng cột target `WHERE status = 'OPEN'`, `reports(report_case_id, reporter_id) WHERE NOT is_ai_created`; (5) `moderation_logs.reason` cho phép null (phục vụ M05). Lưu ý: `report_cases.is_ban_request` đã tồn tại trong `DB-M08` v1.0. |

## 6. Sơ đồ phân tích và thiết kế phía client dùng chung

### 6.1 Biểu đồ lớp phân tích dùng chung (Canonical Analysis Class Diagram)

Sơ đồ dưới đây chuẩn hóa lớp biên logic, thao tác phân tích chính và toàn bộ thực thể nghiệp vụ tham gia cùng mã quan hệ `R-M08-nn` (không pha lớp kỹ thuật/framework). Mỗi biến thể dẫn chiếu sơ đồ này và liệt kê thao tác đặc thù tại mục `1.3`–`1.4` của mình.

```mermaid
classDiagram
    direction TB

    class ReportQueueScreen {
        <<boundary>>
        +targetTypeFilter
        +sourceFilter
        +caseList
        +totalOpenCount
        +pageNumber
        +openQueue()
        +filterQueue()
        +selectCase()
    }

    class ReportCaseDetailScreen {
        <<boundary>>
        +caseHeader
        +holdStatus
        +targetPreview
        +reportRows
        +targetHistory
        +subjectSanctionInfo
        +reporterMetrics
        +appliedMeasures
        +claimCase()
        +openMeasureDialog()
        +openConcludeDialog()
        +openEvidenceImage()
    }

    class CaseActionDialog {
        <<boundary>>
        +actionKind
        +selectedOption
        +reasonText
        +validationMessage
        +submitAction()
        +cancel()
    }

    class ReportCase {
        <<entity>>
        +id
        +targetType
        +status
        +openedAt
        +reportCount
        +priorityScore
        +isBanRequest
        +lastHolderActionAt
        +conclusion
        +conclusionReason
        +concludedAt
        +claim(actor)
        +touchHold(actor)
        +markBanRequest()
        +conclude(actor, conclusion, reason)
    }

    class Report {
        <<entity>>
        +id
        +reason
        +description
        +isAiCreated
        +scanScore
        +reportedAt
        +concentrationIndex
    }

    class ReportEvidence {
        <<entity>>
        +id
        +image
    }

    class User {
        <<entity>>
        +id
        +username
        +displayName
        +role
        +status
        +totalPoints
    }

    class UserWarningStatus {
        <<entity>>
        +id
        +warningCount
        +level
        +probationEndsAt
        +banEndsAt
        +applyWarning(count, endsAt)
    }

    class Warning {
        <<entity>>
        +id
        +reason
        +issuedAt
        +isIssuedByAi
        +status
        +levelAfter
        +targetRole
        +issue(target, issuer, caseRef, reason)
    }

    class Ban {
        <<entity>>
        +id
        +kind
        +duration
        +startedAt
        +endsAt
        +reason
        +status
        +targetRole
        +create(target, issuer, caseRef, kind, reason)
    }

    class Post {
        <<entity>>
        +id
        +title
        +publishState
        +modState
        +isAnonymous
        +isPointsDeducted
        +deductedPoints
        +hideByModeration()
        +resolveFlag(violation)
    }

    class Comment {
        <<entity>>
        +id
        +content
        +modState
        +deletedAt
        +isPointsDeducted
        +hideByModeration()
        +restoreFromAiHidden()
    }

    class Group {
        <<entity>>
        +id
        +name
        +privacy
        +modState
        +isDeleted
        +hideGroup()
        +lockGroup()
    }

    class ModerationLog {
        <<entity>>
        +id
        +actionType
        +reason
        +createdAt
        +isByAi
    }

    class AdminLog {
        <<entity>>
        +id
        +actionType
        +reason
        +createdAt
        +isBySystem
    }

    ReportQueueScreen ..> ReportCase : reads queue
    ReportCaseDetailScreen ..> ReportCase : views and claims
    ReportCaseDetailScreen ..> CaseActionDialog : opens
    CaseActionDialog ..> ReportCase : concludes
    CaseActionDialog ..> Post : hides or reviews
    CaseActionDialog ..> Comment : hides or reviews
    CaseActionDialog ..> Warning : issues
    CaseActionDialog ..> Ban : creates
    CaseActionDialog ..> Group : hides or locks

    ReportCase "1" o-- "1..*" Report : R-M08-01
    Report "1" o-- "0..3" ReportEvidence : R-M08-02
    Report "0..*" o-- "0..1" User : R-M08-03 reporter
    ReportCase "0..*" o-- "0..1" Post : R-M08-04 target
    ReportCase "0..*" o-- "0..1" Comment : R-M08-05 target
    ReportCase "0..*" o-- "0..1" User : R-M08-06 reportedUser
    ReportCase "0..*" o-- "0..1" Group : R-M08-07 target
    ReportCase "0..*" o-- "0..1" User : R-M08-08 holder
    ReportCase "0..*" o-- "0..1" User : R-M08-09 concludedBy
    Warning "0..*" o-- "0..1" ReportCase : R-M08-10
    Ban "0..*" o-- "1" ReportCase : R-M08-11
    Warning "0..*" o-- "1" User : R-M08-12 warnedUser
    Warning "0..*" o-- "0..1" User : R-M08-13 issuedBy
    UserWarningStatus "1" o-- "1" User : R-M08-16
    Ban "0..*" o-- "1" User : R-M08-17 bannedUser
    Ban "0..*" o-- "1" User : R-M08-18 bannedBy
    ModerationLog "0..*" o-- "0..1" ReportCase : R-M08-25
    AdminLog "0..*" o-- "0..1" ReportCase : R-M10-10
```

![Biểu đồ lớp phân tích dùng chung M08](diagrams/m08-common-analysis-classes.svg)

### 6.2 Biểu đồ lớp phía client dùng chung (Canonical Client Class Diagram)

Tất cả bốn biến thể dùng chung bộ trang, thành phần giao diện UI-KIT, feature API và lớp nền `shared/api.ts`, `shared/auth.ts`. Thuộc tính hiển thị (`[visible]`) và trạng thái ẩn (`[hidden]`) được khai báo tường minh trong từng lớp sở hữu.

```mermaid
classDiagram
    direction TB

    class RequireAuth {
        +requiredRole : SystemRole
        +renderGuard() : ReactNode
    }

    class AppGate {
        +globalError : ApiError
        +handleGlobalError(err : ApiError) : void
    }

    class ConsoleLayout {
        +breadcrumb : String
        +role : SystemRole
        +renderShell() : ReactNode
    }

    class ModReportsPage {
        +targetTypeFilter : ReportTargetType
        +sourceFilter : QueueSourceFilter
        +page : number
        +size : number
        +rows : List~CaseRowView~
        +totalOpen : number
        +isLoading : boolean
        +onFilterChange(patch : QueueFilterPatch) : void
        +onPageChange(nextPage : number) : void
        +onOpenCase(caseId : number) : void
    }

    class ModReportCasePage {
        +caseId : number
        +caseDetail : CaseDetailView
        +dialogState : DecisionDialogState
        +lightboxImageUrl : String
        +wasReleasedNotice : boolean
        +isMutating : boolean
        +commandError : String
        +handleClaim() : void
        +handleOpenDialog(kind : CaseCommandKind, preset : CommandPreset) : void
        +handleSubmitDialog(input : CaseCommandInput) : void
        +handleCloseDialog() : void
        +handleCommandError(err : ApiError) : void
    }

    class CaseHoldBar {
        +holdState : CaseHoldState
        +holderName : String
        +wasReleasedNotice : boolean
        +isClaiming : boolean
        +onClaim() : void
    }

    class CaseActionPanel {
        +targetType : ReportTargetType
        +targetState : TargetModerationState
        +subjectRole : UserRole
        +viewerRole : SystemRole
        +isBanRequest : boolean
        +hasActiveBan : boolean
        +appliedMeasures : List~AppliedMeasureView~
        +onCommand(kind : CaseCommandKind, preset : CommandPreset) : void
    }

    class CaseDecisionDialog {
        +open : boolean
        +kind : CaseCommandKind
        +preset : CommandPreset
        +selectedOption : String
        +selectedUserId : number
        +reason : String
        +fieldError : String
        +serverError : String
        +isBusy : boolean
        +validateInput() : boolean
        +onSubmit(input : CaseCommandInput) : void
        +onClose() : void
    }

    class CaseAsidePanel {
        +targetHistory : CaseHistorySummary
        +subjectSummary : SubjectSanctionView
        +reporterMetrics : List~ReporterMetricView~
    }

    class AdministrationApi {
        +getReportCases(filter : QueueFilter) : Promise~PagedResult~CaseRowView~~
        +getReportCase(id : number) : Promise~CaseDetailView~
        +claimCase(id : number) : Promise~ClaimResponse~
        +hideContent(id : number, body : HideContentBody) : Promise~MeasureResponse~
        +reviewFlagged(id : number, body : FlagReviewBody) : Promise~MeasureResponse~
        +warnInCase(id : number, body : WarnCaseBody) : Promise~WarningIssuedResponse~
        +banInCase(id : number, body : BanCaseBody) : Promise~BanIssuedResponse~
        +moderateGroup(id : number, body : GroupModBody) : Promise~MeasureResponse~
        +concludeCase(id : number, body : ConcludeBody) : Promise~CaseConcludedResponse~
    }

    class SharedApi {
        +API_BASE : String
        +apiFetch~T~(path : String, options : RequestOptions) : Promise~T~
        +onGlobalError(listener : GlobalErrorListener) : void
    }

    class AuthStore {
        +status : SessionStatus
        +user : SessionUser
        +getToken() : String
        +refreshOnce() : Promise~boolean~
        +useSession() : SessionSnapshot
    }

    class UiKitPrimitives {
        <<library>>
        +AdminShell
        +FilterBar
        +DataTable
        +Pagination
        +StatusLabel
        +InlineAlert
        +PostCard
        +DescriptionList
        +Dialog
        +TextArea
        +Radio
        +Button
        +Toast
        +EmptyState
        +Skeleton
        +ErrorState
    }

    RequireAuth --> ConsoleLayout : guards MODERATOR
    AppGate ..> SharedApi : subscribes global errors
    ConsoleLayout --> ModReportsPage : renders route
    ConsoleLayout --> ModReportCasePage : renders route
    ModReportsPage ..> ModReportCasePage : navigates to case
    ModReportCasePage *-- CaseHoldBar : renders hold bar
    ModReportCasePage *-- CaseActionPanel : renders actions
    ModReportCasePage *-- CaseDecisionDialog : opens dialog
    ModReportCasePage *-- CaseAsidePanel : renders sidebar
    ModReportsPage ..> AdministrationApi : queries queue
    ModReportCasePage ..> AdministrationApi : queries and mutates
    AdministrationApi ..> SharedApi : delegates HTTP
    SharedApi ..> AuthStore : reads token and refreshes
    ModReportsPage ..> UiKitPrimitives : uses components
    ModReportCasePage ..> UiKitPrimitives : uses components
    CaseDecisionDialog ..> UiKitPrimitives : uses components
```

![Biểu đồ lớp phía client dùng chung M08](diagrams/m08-common-client-classes.svg)

## 7. Sơ đồ tuần tự phía client dùng chung

### 7.1 Hàng chờ, mở chi tiết vụ và nhận xử lý (`S1–S3`)

```mermaid
sequenceDiagram
    autonumber
    actor M as Mod/Admin
    participant Q as ModReportsPage
    participant P as ModReportCasePage
    participant HB as CaseHoldBar
    participant A as AdministrationApi
    participant H as SharedApi.apiFetch
    participant AU as AuthStore
    participant S as Server

    M->>Q: Mở /mod/reports hoặc đổi bộ lọc
    Q->>Q: Đọc query params (targetType, source, page)
    Q->>A: getReportCases(filter)
    A->>H: apiFetch('/mod/reports', GET, query)
    H->>S: GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20
    alt 401 TOKEN_EXPIRED
        S-->>H: 401 problem+json (TOKEN_EXPIRED)
        H->>AU: refreshOnce()
        AU-->>H: true (accessToken mới)
        H->>S: Gửi lại GET /api/v1/mod/reports
    end
    alt 200 OK
        S-->>H: PagedResult<CaseRowView>
        H-->>A: decoded page
        A-->>Q: CaseRowView[] + totalItems
        Q->>Q: Hiển thị DataTable (hoặc EmptyState nếu rỗng)
    else 403 FORBIDDEN hoặc 503 MAINTENANCE
        S-->>H: problem+json
        H-->>Q: ApiError(code) / emitGlobal
        Note over Q: Chuyển ErrorState hoặc AppGate MaintenancePage
    end

    M->>Q: Bấm dòng vụ K81
    Q->>P: navigate('/mod/reports/81')
    P->>A: getReportCase(81)
    A->>H: apiFetch('/mod/reports/81', GET)
    H->>S: GET /api/v1/mod/reports/81
    alt 200 OK
        S-->>H: CaseDetailView
        H-->>A: decoded detail
        A-->>P: CaseDetailView (holdState, target, reports, history, metrics)
        P->>HB: render(holdState, holderName)
        alt holdState = HELD_BY_OTHER
            Note over P,HB: Chỉ đọc, nút Nhận xử lý tắt, ẩn CaseActionPanel
        else holdState = RESOLVED
            Note over P,HB: Chỉ đọc, hiện khối kết luận đã lưu
        else holdState = UNHELD
            Note over P,HB: Hiện nút Nhận xử lý đang bật
            M->>HB: Bấm Nhận xử lý
            HB->>P: onClaim()
            P->>P: setClaimBusy(true)
            P->>A: claimCase(81)
            A->>H: apiFetch('/mod/reports/81/claim', POST)
            H->>S: POST /api/v1/mod/reports/81/claim
            alt 200 OK
                S-->>H: ClaimResponse
                H-->>A: decoded ClaimResponse
                A-->>P: ClaimResponse
                P->>P: clearReleasedNotice(), invalidateCaseQueries(81), showToast(success)
            else 409 CASE_HELD_BY_OTHER hoặc CASE_ALREADY_CONCLUDED
                S-->>H: 409 problem+json
                H-->>A: ApiError(code)
                A-->>P: ApiError(code)
                P->>P: invalidateCaseQueries(81), showToast(warning)
            end
            P->>P: finally setClaimBusy(false)
        end
    else 404 NOT_FOUND (vụ tự thân, vụ về Mod khác hoặc không tồn tại)
        S-->>H: 404 problem+json
        H-->>P: ApiError(NOT_FOUND)
        Note over P: Hiển thị ErrorState (SCR-SHARED-04 not-found)
    end
```

![Biểu đồ tuần tự phía client — hàng chờ, mở chi tiết và nhận xử lý vụ](diagrams/m08-common-fe-queue-open-claim-sequence.svg)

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

### 7.2 Áp biện pháp độc lập và kết luận vụ (`S4–S5`)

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

    M->>AP: Chọn một biện pháp hoặc nút Kết luận
    AP->>P: onCommand(kind, preset)
    P->>P: setDialogState(kind, preset)
    P->>D: render(open=true, kind, preset)
    M->>D: Chọn hình thức/đối tượng (nếu có) và nhập lý do, bấm xác nhận
    D->>D: validateInput(kind, selectedOption, reason.trim)
    alt Thiếu lý do hoặc lựa chọn bắt buộc
        D->>D: setFieldError("Vui lòng nhập lý do")
        Note over D: Giữ hộp thoại, chặn gửi HTTP
    else Hợp lệ
        D->>P: onSubmit(input)
        P->>P: setIsMutating(true), setCommandError(null)
        P->>A: gọi hàm API tương ứng (measure hoặc concludeCase)
        A->>H: apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)
        H->>S: POST /api/v1/mod/reports/{caseId}/{command}
        alt 200 OK hoặc 201 Created
            S-->>H: MeasureResponse hoặc CaseConcludedResponse
            H-->>A: decoded response
            A-->>P: result
            P->>D: close()
            P->>P: invalidateCaseQueries(caseId), showToast(success)
            Note over P: Biện pháp xong vụ vẫn OPEN, Kết luận xong chuyển trạng thái concluded
        else 409 BAN_REQUIRED (đã commit is_ban_request=true trên server)
            S-->>H: 409 problem+json (BAN_REQUIRED, isBanRequest=true)
            H-->>A: ApiError(BAN_REQUIRED)
            A-->>P: ApiError(BAN_REQUIRED)
            P->>D: close()
            P->>P: invalidateCaseQueries(caseId), showToast(warning)
            Note over P: Tải lại vụ với InlineAlert Yêu cầu ban, gợi ý mở hộp Ban
        else 409 CASE_NOT_HELD (tự nhả 30 phút) hoặc CASE_HELD_BY_OTHER / CASE_ALREADY_CONCLUDED
            S-->>H: 409 problem+json
            H-->>A: ApiError(code)
            A-->>P: ApiError(code)
            P->>D: close()
            P->>P: setWasReleasedNotice(code == CASE_NOT_HELD), invalidateCaseQueries(caseId)
            Note over P: Hiện trạng thái released, held-by-other hoặc concluded
        else 400 VALIDATION_FAILED, 403 FORBIDDEN hoặc 409 CONFLICT
            S-->>H: problem+json
            H-->>A: ApiError(code, errors)
            A-->>P: ApiError(code, errors)
            P->>D: showFieldOrServerError(code, errors)
            Note over D: Giữ hộp thoại và lý do đã nhập để sửa
        end
        P->>P: finally setIsMutating(false)
    end
```

![Biểu đồ tuần tự phía client — áp biện pháp và kết luận vụ](diagrams/m08-common-fe-measure-conclude-sequence.svg)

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

## 8. Sơ đồ tuần tự phía server dùng chung

### 8.1 Hàng chờ, chi tiết vụ và nhận xử lý (`GET /mod/reports`, `GET /mod/reports/{id}`, `POST /mod/reports/{id}/claim`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant FG as RequestGateFilter
    participant AG as AccountGate
    participant C as ModReportController
    participant Q as ReportQueueServiceImpl
    participant CG as CaseAccessGuard
    participant RCR as ReportCaseRepository
    participant RR as ReportRepository
    participant FM as FalseReportMetric
    participant UQ as UserQueryService
    participant RC as ReportCase

    HTTP->>FG: GET /api/v1/mod/reports/{caseId} hoặc POST .../claim
    FG->>AG: check(userId, sessionId, path)
    AG-->>FG: GateResult(ALLOW, currentRole) hoặc quyết định chặn
    break Bảo trì, phiên thu hồi, BANNED hoặc vai trò không đủ MODERATOR
        FG-->>HTTP: 401 / 403 / 503 ProblemDetail (ProblemWriter)
    end
    FG->>C: chuyển tiếp request kèm SecurityContext (currentRole)

    alt Luồng GET /api/v1/mod/reports/{caseId} (mở chi tiết)
        C->>Q: getDetail(currentUser, caseId)
        Q->>RCR: findById(caseId)
        RCR-->>Q: Optional<ReportCase> (entity managed)
        Q->>UQ: findSummary(subjectUserId)
        UQ-->>Q: UserSummary (vai trò hiện tại của subject)
        Q->>CG: requireCanAccess(currentUser, reportCase, subject)
        break Tự nhắm mình hoặc Mod xem vụ của Mod khác (BR-M08-46)
            CG-->>Q: ném BusinessException(NOT_FOUND)
            Note over C,HTTP: ApiExceptionHandler ánh xạ 404 ProblemDetail
            Q-->>HTTP: 404 NOT_FOUND
        end
        opt Vụ OPEN và chính người giữ mở trong hạn 30 phút
            Q->>RC: touchHold(now)
            Note over Q,RC: JPA dirty-checking flush last_holder_action_at tại commit
        end
        Q->>RR: findByReportCaseIdWithEvidences(caseId)
        RR-->>Q: List<Report> + evidences
        Q->>RCR: findConcludedHistory(targetType, targetId)
        RCR-->>Q: List<ReportCase> (lịch sử đã đóng)
        Q->>FM: targetConcentration(reporterIds, target, now)
        FM-->>Q: Map<Long, ReporterMetric>
        Note over Q: Nạp nội dung đích qua PostQueryService.getForModeration / GroupQueryService / UserQueryService
        Q-->>C: CaseDetailView
        C-->>HTTP: 200 OK CaseDetailView
    else Luồng POST /api/v1/mod/reports/{caseId}/claim (nhận xử lý)
        C->>Q: claim(currentUser, caseId)
        Q->>RCR: findById(caseId)
        RCR-->>Q: Optional<ReportCase>
        Q->>CG: requireCanAccess(currentUser, reportCase, subject)
        Q->>RCR: claimIfAvailable(caseId, actorId, now, now - 30m)
        RCR-->>Q: updatedRows (0 hoặc 1)
        alt updatedRows == 1
            Note over Q: Không ghi ModerationLog (FR-M08-16.07)
            Q-->>C: ClaimResponse(caseId, actorId, now, expiresAt)
            C-->>HTTP: 200 OK ClaimResponse
        else updatedRows == 0
            Q->>RCR: findById(caseId)
            RCR-->>Q: ReportCase hiện tại
            Note over Q,HTTP: Đã RESOLVED -> 409 CASE_ALREADY_CONCLUDED, người khác giữ -> 409 CASE_HELD_BY_OTHER
            Q-->>HTTP: 409 ProblemDetail
        end
    end
```

![Biểu đồ tuần tự phía server — hàng chờ, mở chi tiết và nhận xử lý vụ](diagrams/m08-common-be-queue-open-claim-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `GET /api/v1/mod/reports/{caseId} hoặc POST .../claim`
2. `RequestGateFilter` → `AccountGate` — `check(userId, sessionId, path)`
3. `AccountGate` → `RequestGateFilter` — `GateResult(ALLOW, currentRole) hoặc quyết định chặn`
4. `RequestGateFilter` → `Client` — `401 / 403 / 503 ProblemDetail (ProblemWriter)` · Nhánh `Bảo trì, phiên thu hồi, BANNED hoặc vai trò không đủ MODERATOR`
5. `RequestGateFilter` → `ModReportController` — `chuyển tiếp request kèm SecurityContext (currentRole)`
6. `ModReportController` → `ReportQueueServiceImpl` — `getDetail(currentUser, caseId)` · Nhánh `Luồng GET /api/v1/mod/reports/{caseId} (mở chi tiết)`
7. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findById(caseId)`
8. `ReportCaseRepository` → `ReportQueueServiceImpl` — `Optional<ReportCase> (entity managed)`
9. `ReportQueueServiceImpl` → `UserQueryService` — `findSummary(subjectUserId)`
10. `UserQueryService` → `ReportQueueServiceImpl` — `UserSummary (vai trò hiện tại của subject)`
11. `ReportQueueServiceImpl` → `CaseAccessGuard` — `requireCanAccess(currentUser, reportCase, subject)`
12. `CaseAccessGuard` → `ReportQueueServiceImpl` — `ném BusinessException(NOT_FOUND)` · Nhánh `Luồng GET /api/v1/mod/reports/{caseId} (mở chi tiết)` → `Tự nhắm mình hoặc Mod xem vụ của Mod khác (BR-M08-46)`
13. `ReportQueueServiceImpl` → `Client` — `404 NOT_FOUND`
   - Ngữ cảnh: `ApiExceptionHandler ánh xạ 404 ProblemDetail`
14. `ReportQueueServiceImpl` → `ReportCase` — `touchHold(now)` · Nhánh `Luồng GET /api/v1/mod/reports/{caseId} (mở chi tiết)` → `Vụ OPEN và chính người giữ mở trong hạn 30 phút`
   - Ngữ cảnh: `JPA dirty-checking flush last_holder_action_at tại commit`
15. `ReportQueueServiceImpl` → `ReportRepository` — `findByReportCaseIdWithEvidences(caseId)` · Nhánh `Luồng GET /api/v1/mod/reports/{caseId} (mở chi tiết)`
16. `ReportRepository` → `ReportQueueServiceImpl` — `List<Report> + evidences`
17. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findConcludedHistory(targetType, targetId)`
18. `ReportCaseRepository` → `ReportQueueServiceImpl` — `List<ReportCase> (lịch sử đã đóng)`
19. `ReportQueueServiceImpl` → `FalseReportMetric` — `targetConcentration(reporterIds, target, now)`
20. `FalseReportMetric` → `ReportQueueServiceImpl` — `Map<Long, ReporterMetric>`
21. `ReportQueueServiceImpl` → `ModReportController` — `CaseDetailView`
   - Ngữ cảnh: `Nạp nội dung đích qua PostQueryService.getForModeration / GroupQueryService / UserQueryService`
22. `ModReportController` → `Client` — `200 OK CaseDetailView`
23. `ModReportController` → `ReportQueueServiceImpl` — `claim(currentUser, caseId)` · Nhánh `Luồng POST /api/v1/mod/reports/{caseId}/claim (nhận xử lý)`
24. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findById(caseId)`
25. `ReportCaseRepository` → `ReportQueueServiceImpl` — `Optional<ReportCase>`
26. `ReportQueueServiceImpl` → `CaseAccessGuard` — `requireCanAccess(currentUser, reportCase, subject)`
27. `ReportQueueServiceImpl` → `ReportCaseRepository` — `claimIfAvailable(caseId, actorId, now, now - 30m)`
28. `ReportCaseRepository` → `ReportQueueServiceImpl` — `updatedRows (0 hoặc 1)`
29. `ReportQueueServiceImpl` → `ModReportController` — `ClaimResponse(caseId, actorId, now, expiresAt)` · Nhánh `Luồng POST /api/v1/mod/reports/{caseId}/claim (nhận xử lý)` → `updatedRows == 1`
   - Ngữ cảnh: `Không ghi ModerationLog (FR-M08-16.07)`
30. `ModReportController` → `Client` — `200 OK ClaimResponse`
31. `ReportQueueServiceImpl` → `ReportCaseRepository` — `findById(caseId)` · Nhánh `Luồng POST /api/v1/mod/reports/{caseId}/claim (nhận xử lý)` → `updatedRows == 0`
32. `ReportCaseRepository` → `ReportQueueServiceImpl` — `ReportCase hiện tại`
33. `ReportQueueServiceImpl` → `Client` — `409 ProblemDetail`
   - Ngữ cảnh: `Đã RESOLVED -> 409 CASE_ALREADY_CONCLUDED, người khác giữ -> 409 CASE_HELD_BY_OTHER`

<!-- sequence-steps:end -->

### 8.2 Kết luận vụ báo cáo (`POST /api/v1/mod/reports/{caseId}/conclude`)

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModerationWorkflowController
    participant W as ModerationWorkflowServiceImpl
    participant CS as CaseResolutionServiceImpl
    participant CG as CaseAccessGuard
    participant RCR as ReportCaseRepository
    participant RR as ReportRepository
    participant RC as ReportCase
    participant AU as AuditService
    participant NS as NotificationService
    participant SSE as SseService

    HTTP->>C: POST /api/v1/mod/reports/{caseId}/conclude {conclusion, reason}
    C->>C: lấy CurrentUser, bind caseId, kiểm @Valid ConcludeCaseRequest
    C->>W: concludeCase(actor, caseId, conclusion, reason)
    W->>W: tx.execute(transaction)
    W->>CS: conclude(actor, caseId, conclusion, reason)
    CS->>RCR: findByIdForUpdate(caseId)
    RCR-->>CS: Optional<ReportCase> (khóa PESSIMISTIC_WRITE)
    CS->>CG: requireHeldByActor(actor, reportCase, subject, now)
    break Không thấy, đã đóng, tự nhả 30 phút hoặc người khác giữ
        CG-->>CS: ném BusinessException(404/409)
        Note over W,HTTP: Giao dịch rollback, ApiExceptionHandler trả 404/409 ProblemDetail
        W-->>HTTP: 404 / 409 ProblemDetail
    end
    opt conclusion == ACTION_TAKEN và isBanRequest == true nhưng chưa ban trong vụ
        CS-->>W: ném BusinessException(BAN_REQUIRED)
        Note over W,HTTP: Giao dịch rollback, giữ vụ OPEN
        W-->>HTTP: 409 BAN_REQUIRED
    end
    CS->>RC: conclude(conclusion, reason.trim, actorId, now)
    Note over CS,RC: Đặt status=RESOLVED, conclusion, conclusionReason, concludedById, concludedAt, xóa holderId
    alt actor là ADMIN
        CS->>AU: both(ModerationEntry(CONCLUDE_CASE), AdminEntry(CONCLUDE_CASE))
    else actor là MODERATOR
        CS->>AU: moderation(ModerationEntry(CONCLUDE_CASE))
    end
    CS->>RR: findHumanReporterIdsByCaseId(caseId)
    RR-->>CS: List<Long> humanReporterIds (loại mục AI)
    CS-->>W: CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId, appliedMeasures)
    loop Từng người báo cáo là người dùng (khác actor)
        W->>NS: notify(reporterId, REPORT_RESULT, genericOutcomeRefs)
        Note over W,NS: Chỉ kết quả chung, không lộ mức xử lý (BR-M08-12)
    end
    opt conclusion == ACTION_TAKEN và có subjectUserId hợp lệ
        W->>NS: notify(subjectUserId, detailEventType, detailRefs + appealLinkPolicy)
        Note over W,NS: Ẩn danh tính/lý do/ảnh reporter (BR-M08-14), appealLink chỉ cho bài ẩn/cảnh cáo/ban
    end
    W->>W: commit giao dịch (JPA dirty-checking flush ReportCase + insert log và notifications)
    loop Từng người nhận vừa tạo thông báo
        W->>SSE: send(recipientId, notification.created + notification.unread-count)
    end
    W-->>C: CaseConcludedResponse
    C-->>HTTP: 200 OK CaseConcludedResponse
```

![Biểu đồ tuần tự phía server — kết luận vụ báo cáo](diagrams/m08-common-be-conclude-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `ModerationWorkflowController` — `POST /api/v1/mod/reports/{caseId}/conclude {conclusion, reason}`
2. `ModerationWorkflowController` → `ModerationWorkflowController` — `lấy CurrentUser, bind caseId, kiểm @Valid ConcludeCaseRequest`
3. `ModerationWorkflowController` → `ModerationWorkflowServiceImpl` — `concludeCase(actor, caseId, conclusion, reason)`
4. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `tx.execute(transaction)`
5. `ModerationWorkflowServiceImpl` → `CaseResolutionServiceImpl` — `conclude(actor, caseId, conclusion, reason)`
6. `CaseResolutionServiceImpl` → `ReportCaseRepository` — `findByIdForUpdate(caseId)`
7. `ReportCaseRepository` → `CaseResolutionServiceImpl` — `Optional<ReportCase> (khóa PESSIMISTIC_WRITE)`
8. `CaseResolutionServiceImpl` → `CaseAccessGuard` — `requireHeldByActor(actor, reportCase, subject, now)`
9. `CaseAccessGuard` → `CaseResolutionServiceImpl` — `ném BusinessException(404/409)` · Nhánh `Không thấy, đã đóng, tự nhả 30 phút hoặc người khác giữ`
10. `ModerationWorkflowServiceImpl` → `Client` — `404 / 409 ProblemDetail`
   - Ngữ cảnh: `Giao dịch rollback, ApiExceptionHandler trả 404/409 ProblemDetail`
11. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `ném BusinessException(BAN_REQUIRED)` · Nhánh `conclusion == ACTION_TAKEN và isBanRequest == true nhưng chưa ban trong vụ`
12. `ModerationWorkflowServiceImpl` → `Client` — `409 BAN_REQUIRED`
   - Ngữ cảnh: `Giao dịch rollback, giữ vụ OPEN`
13. `CaseResolutionServiceImpl` → `ReportCase` — `conclude(conclusion, reason.trim, actorId, now)`
14. `CaseResolutionServiceImpl` → `AuditService` — `both(ModerationEntry(CONCLUDE_CASE), AdminEntry(CONCLUDE_CASE))` · Nhánh `actor là ADMIN`
   - Ngữ cảnh: `Đặt status=RESOLVED, conclusion, conclusionReason, concludedById, concludedAt, xóa holderId`
15. `CaseResolutionServiceImpl` → `AuditService` — `moderation(ModerationEntry(CONCLUDE_CASE))` · Nhánh `actor là MODERATOR`
16. `CaseResolutionServiceImpl` → `ReportRepository` — `findHumanReporterIdsByCaseId(caseId)`
17. `ReportRepository` → `CaseResolutionServiceImpl` — `List<Long> humanReporterIds (loại mục AI)`
18. `CaseResolutionServiceImpl` → `ModerationWorkflowServiceImpl` — `CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId, appliedMeasures)`
19. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(reporterId, REPORT_RESULT, genericOutcomeRefs)` · Nhánh `Từng người báo cáo là người dùng (khác actor)`
   - Ngữ cảnh: `Chỉ kết quả chung, không lộ mức xử lý (BR-M08-12)`
20. `ModerationWorkflowServiceImpl` → `NotificationService` — `notify(subjectUserId, detailEventType, detailRefs + appealLinkPolicy)` · Nhánh `conclusion == ACTION_TAKEN và có subjectUserId hợp lệ`
   - Ngữ cảnh: `Ẩn danh tính/lý do/ảnh reporter (BR-M08-14), appealLink chỉ cho bài ẩn/cảnh cáo/ban`
21. `ModerationWorkflowServiceImpl` → `ModerationWorkflowServiceImpl` — `commit giao dịch (JPA dirty-checking flush ReportCase + insert log và notifications)`
22. `ModerationWorkflowServiceImpl` → `SseService` — `send(recipientId, notification.created + notification.unread-count)` · Nhánh `Từng người nhận vừa tạo thông báo`
23. `ModerationWorkflowServiceImpl` → `ModerationWorkflowController` — `CaseConcludedResponse`
24. `ModerationWorkflowController` → `Client` — `200 OK CaseConcludedResponse`

<!-- sequence-steps:end -->
