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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang hàng chờ hoặc thay đổi bộ lọc:** Mod hoặc Admin truy cập `/mod/reports` (`SCR-M08-02`) hoặc đổi bộ lọc `Đối tượng`, `Nguồn`, hay chuyển trang phân trang để tìm vụ báo cáo cần xử lý.
2. **Đọc trạng thái bộ lọc từ URL:** `ModReportsPage` đồng bộ các tham số `targetType`, `source` và `page` từ query string nhằm bảo đảm giữ đúng ngữ cảnh lọc khi tải lại hoặc quay về từ chi tiết vụ.
3. **Gọi dịch vụ API tải hàng chờ:** `ModReportsPage` truyền đối tượng lọc `filter` vào `AdministrationApi.getReportCases(filter)` (qua React Query) để lấy danh sách các vụ đang `OPEN`.
4. **Ủy thác lớp gọi HTTP dùng chung:** `AdministrationApi` chuyển yêu cầu `GET /mod/reports` kèm bộ tham số truy vấn xuống `SharedApi.apiFetch`.
5. **Gửi request HTTP sang máy chủ:** `SharedApi.apiFetch` gắn `Authorization` token hiện hành và gửi `GET /api/v1/mod/reports?targetType=...&source=...&page=1&size=20` tới `Server`.
6. **Nhánh `401 TOKEN_EXPIRED` — phát hiện access token hết hạn:** Nếu access token (hạn 1 giờ) đã hết hạn, `Server` trả mã `401` kèm `application/problem+json` mang mã lỗi `TOKEN_EXPIRED`.
7. **Làm mới phiên tự động một lần:** `SharedApi.apiFetch` gọi `AuthStore.refreshOnce()` để dùng cookie refresh token đổi cặp token mới mà không làm gián đoạn thao tác của staff.
8. **Nhận xác nhận cấp access token mới:** `AuthStore` lưu access token mới vào bộ nhớ phiên và trả `true` về cho `SharedApi.apiFetch`.
9. **Gửi lại yêu cầu đọc hàng chờ:** `SharedApi.apiFetch` tự động phát lại `GET /api/v1/mod/reports` với access token vừa làm mới.
10. **Nhánh `200 OK` — nhận trang dữ liệu hàng chờ:** `Server` trả `200 OK` cùng JSON `PagedResult<CaseRowView>` chứa danh sách vụ `OPEN` đã xếp theo `priorityScore DESC, openedAt ASC` và tổng số vụ mở.
11. **Giải mã dữ liệu phân trang:** `SharedApi.apiFetch` parse JSON thành đối tượng trang chuẩn hóa và trả về cho `AdministrationApi`.
12. **Trả danh sách vụ cho màn hình:** `AdministrationApi` trả mảng `CaseRowView[]` kèm `totalItems` để cập nhật cache React Query của `ModReportsPage`.
13. **Hiển thị bảng hàng chờ hoặc trạng thái rỗng:** `ModReportsPage` render `DataTable` với mã vụ, đối tượng, nhãn `Yêu cầu ban` (nếu có), điểm ưu tiên và trạng thái giữ vụ; nếu `items` rỗng thì hiển thị `EmptyState`.
14. **Nhánh lỗi `403 FORBIDDEN` hoặc `503 MAINTENANCE`:** Khi staff không còn quyền kiểm duyệt hoặc hệ thống đang bảo trì (chặn Mod, vẫn cho Admin đi qua), `Server` trả `problem+json` tương ứng.
15. **Phản hồi lỗi quyền hoặc bảo trì trên giao diện:** `SharedApi.apiFetch` ném `ApiError(code)` hoặc phát sự kiện toàn cục qua `emitGlobal` để `ModReportsPage` chuyển sang `ErrorState` hoặc `AppGate` mở trang bảo trì (`SCR-SHARED-03`).
16. **Chọn một vụ cụ thể để điều tra:** Mod/Admin bấm vào dòng vụ `K81` trên bảng hàng chờ để xem toàn bộ nội dung bị báo cáo và chứng cứ.
17. **Điều hướng sang trang chi tiết vụ:** `ModReportsPage` gọi `navigate('/mod/reports/81')` chuyển sang `ModReportCasePage` (`SCR-M08-03`).
18. **Gọi API đọc chi tiết vụ:** `ModReportCasePage` gọi `AdministrationApi.getReportCase(81)` để nạp toàn bộ ngữ cảnh điều tra của vụ `#81`.
19. **Ủy thác yêu cầu `GET` chi tiết:** `AdministrationApi` chuyển đường dẫn `/mod/reports/81` cùng phương thức `GET` xuống `SharedApi.apiFetch`.
20. **Gửi request đọc chi tiết vụ tới máy chủ:** `SharedApi.apiFetch` gửi `GET /api/v1/mod/reports/81` kèm xác thực hiện hành tới `Server`.
21. **Nhánh `200 OK` — nhận gói dữ liệu chi tiết vụ:** `Server` trả `200 OK` chứa `CaseDetailView` (gồm `holdState`, nội dung đích, danh sách báo cáo, ảnh bằng chứng, lịch sử vụ, tóm tắt chế tài đối tượng và chỉ số tập trung 90 ngày).
22. **Giải mã đối tượng `CaseDetailView`:** `SharedApi.apiFetch` giải mã JSON phản hồi và trả về cho `AdministrationApi`.
23. **Đưa dữ liệu chi tiết về trang điều tra:** `AdministrationApi` trả `CaseDetailView` cho `ModReportCasePage` để dựng nội dung đối tượng, bảng báo cáo và cột thông tin phụ.
24. **Hiển thị thanh trạng thái giữ vụ (`CaseHoldBar`):** `ModReportCasePage` truyền `holdState` và `holderName` cho `CaseHoldBar`: nếu `HELD_BY_OTHER` thì mở chế độ chỉ đọc (tắt nút **Nhận xử lý**, ẩn `CaseActionPanel`); nếu `RESOLVED` thì hiển thị khối kết luận đã lưu ở chế độ chỉ đọc.
25. **Nhánh `holdState = UNHELD` — bấm Nhận xử lý:** Khi vụ đang mở và chưa có người giữ hợp lệ, nút **Nhận xử lý** được bật; Mod/Admin bấm nút này trên `CaseHoldBar` để nhận quyền xử lý vụ.
26. **Chuyển sự kiện nhận xử lý lên trang cha:** `CaseHoldBar` gọi callback `onClaim()` báo cho `ModReportCasePage` khởi chạy lệnh nhận vụ.
27. **Khóa nút tránh gửi lặp:** `ModReportCasePage` đặt `setClaimBusy(true)` để khóa nút **Nhận xử lý** và hiển thị trạng thái đang gửi trong suốt quá trình gọi API.
28. **Gọi hàm nghiệp vụ nhận vụ:** `ModReportCasePage` gọi `AdministrationApi.claimCase(81)` để đăng ký quyền giữ vụ trên máy chủ.
29. **Chuẩn bị lệnh `POST` nhận vụ:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/81/claim', POST)` gửi lệnh cập nhật quyền giữ vụ.
30. **Gửi request nhận vụ lên máy chủ:** `SharedApi.apiFetch` phát `POST /api/v1/mod/reports/81/claim` tới `Server` để thực thi cập nhật nguyên tử có điều kiện.
31. **Nhánh nhận vụ thành công `200 OK`:** Máy chủ xác nhận vụ khả dụng, gán `holder_id = actorId` cùng mốc `last_holder_action_at` và trả `ClaimResponse`.
32. **Giải mã `ClaimResponse`:** `SharedApi.apiFetch` giải mã JSON kết quả nhận vụ và trả về `AdministrationApi`.
33. **Trả kết quả nhận vụ về trang:** `AdministrationApi` chuyển `ClaimResponse` về cho `ModReportCasePage`.
34. **Làm mới trạng thái giao diện sau khi nhận vụ:** `ModReportCasePage` xóa cờ thông báo tự nhả (`clearReleasedNotice()`), làm mới cache vụ (`invalidateCaseQueries(81)`) để mở khóa khung `CaseActionPanel`, và hiện `Toast` thành công.
35. **Nhánh tranh chấp `409` khi nhận vụ:** Nếu trong lúc chờ bấm có staff khác đã kịp nhận vụ (`CASE_HELD_BY_OTHER`) hoặc vụ vừa được đóng (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
36. **Chuyển lỗi `409` thành `ApiError`:** `SharedApi.apiFetch` đóng gói phản hồi `409` thành `ApiError(code)` trả về `AdministrationApi`.
37. **Truyền lỗi `409` về trang chi tiết:** `AdministrationApi` ném `ApiError(code)` lên `ModReportCasePage` để xử lý đồng bộ trạng thái.
38. **Đồng bộ lại trạng thái thực tế của vụ:** `ModReportCasePage` gọi `invalidateCaseQueries(81)` để tải lại trạng thái mới nhất (`held-by-other` hoặc `concluded`) và hiện `Toast` cảnh báo người dùng.
39. **Giải phóng trạng thái bận của nút nhận vụ:** Dù kết quả `200` hay `409`, `ModReportCasePage` luôn chạy `finally setClaimBusy(false)` để kết thúc trạng thái chờ gửi.
40. **Nhánh `404 NOT_FOUND` khi mở chi tiết:** Nếu vụ không tồn tại, hoặc là vụ nhắm vào chính staff / Mod khác bị ẩn theo `BR-M08-46`, `Server` trả `404 problem+json`.
41. **Hiển thị trang không tìm thấy:** `SharedApi.apiFetch` ném `ApiError(NOT_FOUND)` về `ModReportCasePage` để render `ErrorState` (`SCR-SHARED-04 not-found`), không làm lộ sự tồn tại của vụ bị giới hạn phạm vi.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chọn biện pháp xử lý hoặc lệnh kết luận:** Khi đang giữ vụ (`HELD_BY_ME`), Mod/Admin bấm một nút biện pháp (ẩn nội dung, xét cờ AI, cảnh cáo, ban, ẩn/khóa nhóm) hoặc nút **Kết luận: Có xử lý / Bác bỏ** trên `CaseActionPanel`.
2. **Báo loại lệnh đã chọn lên trang chi tiết:** `CaseActionPanel` gọi `onCommand(kind, preset)` gửi mã thao tác và giá trị chọn sẵn (ví dụ hướng kết luận hoặc hành động nhóm) về `ModReportCasePage`.
3. **Cập nhật trạng thái mở hộp thoại:** `ModReportCasePage` gọi `setDialogState(kind, preset)` để lưu ngữ cảnh lệnh cần xác nhận.
4. **Hiển thị hộp thoại xác nhận (`SCR-M08-04`):** `ModReportCasePage` render `CaseDecisionDialog` với `open = true`, `kind` và `preset` tương ứng để người dùng nhập lý do và tham số bổ sung.
5. **Nhập tham số và bấm xác nhận:** Mod/Admin chọn hình thức/đối tượng (như `BanKind` hoặc người báo cáo ác ý nếu cần), nhập nội dung lý do và bấm nút xác nhận chính.
6. **Kiểm tra dữ liệu cục bộ trên hộp thoại:** `CaseDecisionDialog` chạy `validateInput(kind, selectedOption, reason.trim)` nhằm kiểm tra đủ lựa chọn bắt buộc và lý do không toàn khoảng trắng trước khi gọi mạng.
7. **Nhánh thiếu dữ liệu bắt buộc:** Nếu lý do rỗng hoặc thiếu lựa chọn bắt buộc, `CaseDecisionDialog` gọi `setFieldError("Vui lòng nhập lý do")`, giữ nguyên hộp thoại và chặn gửi HTTP lên máy chủ.
8. **Nhánh dữ liệu hợp lệ — chuyển payload lên trang cha:** `CaseDecisionDialog` gọi `onSubmit(input)` truyền gói dữ liệu đã hợp lệ về `ModReportCasePage`.
9. **Bật trạng thái đang xử lý:** `ModReportCasePage` đặt `setIsMutating(true)` và xóa lỗi cũ (`setCommandError(null)`) để khóa nút xác nhận, tránh gửi trùng lệnh.
10. **Gọi hàm API tương ứng với thao tác:** `ModReportCasePage` ủy quyền sang phương thức tương ứng của `AdministrationApi` (`hideContent`, `reviewFlagged`, `warnInCase`, `banInCase`, `moderateGroup` hoặc `concludeCase`).
11. **Đóng gói yêu cầu `POST` qua lớp HTTP dùng chung:** `AdministrationApi` gọi `SharedApi.apiFetch('/mod/reports/' + caseId + '/' + command, POST, body)` với JSON payload tương ứng.
12. **Gửi lệnh đột biến sang máy chủ:** `SharedApi.apiFetch` gửi `POST /api/v1/mod/reports/{caseId}/{command}` kèm token xác thực tới `Server`.
13. **Nhánh thành công `200 OK` hoặc `201 Created`:** Máy chủ hoàn tất giao dịch commit độc lập và trả về `MeasureResponse` (cho biện pháp) hoặc `CaseConcludedResponse` (cho kết luận vụ).
14. **Giải mã kết quả phản hồi:** `SharedApi.apiFetch` parse JSON kết quả và trả về `AdministrationApi`.
15. **Trả kết quả về trang chi tiết:** `AdministrationApi` trả đối tượng `result` về cho `ModReportCasePage`.
16. **Đóng hộp thoại xác nhận:** `ModReportCasePage` gọi `CaseDecisionDialog.close()` để đóng hộp thoại sau khi lệnh đã commit thành công.
17. **Làm mới dữ liệu vụ và báo thành công:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(success)`; nếu là biện pháp thì vụ vẫn `OPEN` với dòng `Đã áp dụng` mới, còn nếu là kết luận thì trang chuyển sang trạng thái chỉ đọc `concluded`.
18. **Nhánh `409 BAN_REQUIRED` (committed non-2xx):** Khi cảnh cáo người đang ở mức `HEAVY`, máy chủ đã commit `report_cases.is_ban_request = true` (không tạo cảnh cáo thứ 7) rồi trả `409 problem+json` kèm mã `BAN_REQUIRED`.
19. **Đóng gói lỗi `BAN_REQUIRED`:** `SharedApi.apiFetch` chuyển phản hồi thành `ApiError(BAN_REQUIRED)` trả về `AdministrationApi`.
20. **Chuyển lỗi `BAN_REQUIRED` về trang chi tiết:** `AdministrationApi` chuyển `ApiError(BAN_REQUIRED)` lên `ModReportCasePage`.
21. **Đóng hộp thoại Cảnh cáo:** `ModReportCasePage` đóng `CaseDecisionDialog` vì không thể tiếp tục gửi cảnh cáo khi đối tượng đã chạm trần `HEAVY`.
22. **Tải lại vụ để bật banner `Yêu cầu ban`:** `ModReportCasePage` gọi `invalidateCaseQueries(caseId)` và `showToast(warning)`; giao diện nạp trạng thái mới từ DB, hiển thị `InlineAlert` **Vụ có yêu cầu ban** và gợi ý chuyển sang mở hộp **Ban**.
23. **Nhánh `409` mất quyền giữ hoặc vụ đã đóng:** Nếu quyền giữ quá 30 phút không thao tác (`CASE_NOT_HELD`), người khác đã nhận vụ (`CASE_HELD_BY_OTHER`), hoặc vụ đã kết luận (`CASE_ALREADY_CONCLUDED`), `Server` trả `409 problem+json`.
24. **Chuyển phản hồi mất quyền giữ thành `ApiError`:** `SharedApi.apiFetch` giải mã lỗi thành `ApiError(code)` trả về `AdministrationApi`.
25. **Truyền lỗi mất quyền giữ về trang:** `AdministrationApi` đưa `ApiError(code)` lên `ModReportCasePage`.
26. **Đóng hộp thoại đang mở:** `ModReportCasePage` đóng `CaseDecisionDialog` do staff hiện không còn quyền thực thi lệnh trên vụ.
27. **Đồng bộ lại trạng thái vụ (`released` / `held-by-other` / `concluded`):** `ModReportCasePage` đặt `wasReleasedNotice = (code == CASE_NOT_HELD)` (để hiện thông báo tự nhả 30 phút và bật nút **Nhận xử lý**) rồi gọi `invalidateCaseQueries(caseId)`.
28. **Nhánh lỗi kiểm tra hoặc xung đột nghiệp vụ (`400` / `403` / `409 CONFLICT`):** Khi dữ liệu sai định dạng, vi phạm phân cấp vai trò, hoặc đối tượng đã ở trạng thái đích (ví dụ bài đã ẩn, đang có ban `ACTIVE`), `Server` trả `problem+json`.
29. **Giải mã lỗi chi tiết từng trường:** `SharedApi.apiFetch` đóng gói mã lỗi và danh sách `errors` thành `ApiError(code, errors)` trả cho `AdministrationApi`.
30. **Đưa lỗi về trang chi tiết:** `AdministrationApi` chuyển `ApiError(code, errors)` lên `ModReportCasePage`.
31. **Hiển thị lỗi ngay trên hộp thoại và giữ nguyên nháp:** `ModReportCasePage` gọi `CaseDecisionDialog.showFieldOrServerError(code, errors)` để báo lỗi tại trường nhập hoặc đầu hộp thoại mà **không** xóa lý do người dùng đã gõ.
32. **Kết thúc trạng thái đang gửi:** Tại khối `finally`, `ModReportCasePage` gọi `setIsMutating(false)` để mở khóa lại các nút điều khiển sau khi mọi nhánh kết thúc.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu HTTP vào bộ lọc bảo mật:** `Client` gửi `GET /api/v1/mod/reports/{caseId}` (mở chi tiết vụ) hoặc `POST /api/v1/mod/reports/{caseId}/claim` (nhận xử lý) tới `RequestGateFilter`.
2. **Kiểm tra phiên, vai trò DB và trạng thái hệ thống:** `RequestGateFilter` gọi `AccountGate.check(userId, sessionId, path)` để xác minh phiên `sid` chưa bị thu hồi, tài khoản không `BANNED`, vai trò DB hiện hành tối thiểu là `MODERATOR` và hệ thống không bật bảo trì (trừ Admin).
3. **Nhận kết quả đánh giá cổng tài khoản:** `AccountGate` trả về `GateResult(ALLOW, currentRole)` nếu hợp lệ hoặc mã từ chối tương ứng.
4. **Nhánh bị chặn tại cổng bảo mật:** Nếu bảo trì, phiên đã thu hồi, tài khoản bị ban hoặc vai trò DB vừa bị giáng khỏi `MODERATOR`, `RequestGateFilter` dừng sớm và dùng `ProblemWriter` trả `401` / `403` / `503 ProblemDetail` về `Client`.
5. **Chuyển tiếp request hợp lệ vào controller:** `RequestGateFilter` gắn `SecurityContext` mang `CurrentUser(currentRole)` đã xác thực từ DB và chuyển request tới `ModReportController`.
6. **Nhánh `GET /mod/reports/{caseId}` — điều phối mở chi tiết:** `ModReportController` gọi `ReportQueueServiceImpl.getDetail(currentUser, caseId)` trong ngữ cảnh giao dịch điều kiện.
7. **Tải bản ghi vụ báo cáo:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)` để lấy thực thể vụ báo cáo cần điều tra.
8. **Nhận thực thể `ReportCase` managed:** `ReportCaseRepository` trả `Optional<ReportCase>` đã được Hibernate ORM hydrate đầy đủ trạng thái, thông tin giữ vụ và tham chiếu đối tượng đích.
9. **Tra cứu thông tin tóm tắt của đối tượng bị báo cáo:** `ReportQueueServiceImpl` gọi `UserQueryService.findSummary(subjectUserId)` để lấy vai trò hiện tại của tác giả/người dùng/Owner liên quan đến vụ.
10. **Nhận `UserSummary` của đối tượng:** `UserQueryService` trả `UserSummary` dùng làm đầu vào kiểm tra ranh giới phạm vi truy cập.
11. **Kiểm tra phạm vi truy cập (`BR-M08-46`):** `ReportQueueServiceImpl` gọi `CaseAccessGuard.requireCanAccess(currentUser, reportCase, subject)` để bảo đảm staff không xem vụ của chính mình và Mod không xem vụ nhắm vào Mod khác.
12. **Nhánh vi phạm phạm vi — ném `NOT_FOUND`:** Khi phát hiện vụ tự thân hoặc Mod xem vụ của Mod khác, `CaseAccessGuard` ném `BusinessException(NOT_FOUND)` nhằm ẩn hoàn toàn sự tồn tại của vụ.
13. **Trả `404 NOT_FOUND` cho client:** Ngoại lệ thoát khỏi tầng service được `ApiExceptionHandler` ánh xạ thành `404 ProblemDetail` trả về `Client`.
14. **Gia hạn mốc giữ vụ có điều kiện (`BR-M08-09`):** Chỉ khi vụ đang `OPEN` và **chính người đang giữ hợp lệ trong hạn 30 phút** mở xem, `ReportQueueServiceImpl` mới gọi `ReportCase.touchHold(now)` để JPA dirty-checking flush `last_holder_action_at` khi commit; người khác xem ở chế độ chỉ đọc sẽ bỏ qua bước này.
15. **Đọc danh sách báo cáo và ảnh bằng chứng:** `ReportQueueServiceImpl` gọi `ReportRepository.findByReportCaseIdWithEvidences(caseId)` để gom tất cả báo cáo người dùng và AI thuộc vụ.
16. **Nhận danh sách báo cáo kèm ảnh:** `ReportRepository` trả `List<Report>` đã nạp sẵn `ReportEvidence` liên kết.
17. **Đọc lịch sử các vụ đã kết luận của đối tượng:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findConcludedHistory(targetType, targetId)` để phục vụ khối lịch sử kiểm duyệt trên cột phụ.
18. **Nhận danh sách vụ quá khứ:** `ReportCaseRepository` trả `List<ReportCase>` gồm các vụ đã `RESOLVED` trước đó của cùng đối tượng.
19. **Tính chỉ số tập trung 90 ngày của người báo cáo:** `ReportQueueServiceImpl` gọi `FalseReportMetric.targetConcentration(reporterIds, target, now)` trên cửa sổ `(now - 90×24h, now]` (bỏ qua báo cáo AI) để phát hiện dấu hiệu báo cáo ác ý có hệ thống (`BR-M08-19`).
20. **Nhận bản đồ chỉ số tập trung:** `FalseReportMetric` trả `Map<Long, ReporterMetric>` ánh xạ từng người báo cáo với tỷ lệ tập trung tương ứng.
21. **Tổng hợp và trả `CaseDetailView`:** Sau khi nạp nội dung đích theo đúng ngữ cảnh vụ qua `PostQueryService.getForModeration`, `GroupQueryService` hoặc `UserQueryService`, `ReportQueueServiceImpl` đóng gói `CaseDetailView` trả về `ModReportController`.
22. **Phản hồi `200 OK` chi tiết vụ:** `ModReportController` trả `200 OK CaseDetailView` cho `Client` dựng đầy đủ màn hình `SCR-M08-03`.
23. **Nhánh `POST /mod/reports/{caseId}/claim` — điều phối nhận xử lý:** `ModReportController` gọi `ReportQueueServiceImpl.claim(currentUser, caseId)` trong giao dịch `@Transactional`.
24. **Tải vụ cần nhận xử lý:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.findById(caseId)` kiểm tra tồn tại và lấy đối tượng liên quan.
25. **Nhận `Optional<ReportCase>`:** `ReportCaseRepository` trả bản ghi vụ tương ứng (nếu không thấy sẽ ném `404 NOT_FOUND`).
26. **Xác minh phạm vi truy cập trước khi nhận vụ:** `ReportQueueServiceImpl` gọi `CaseAccessGuard.requireCanAccess(currentUser, reportCase, subject)` nhằm chặn nhận vụ tự thân hoặc vụ của Mod khác (`404 NOT_FOUND`).
27. **Cập nhật quyền giữ nguyên tử có điều kiện:** `ReportQueueServiceImpl` gọi `ReportCaseRepository.claimIfAvailable(caseId, actorId, now, now - 30m)` phát sinh câu `UPDATE` có điều kiện `status = 'OPEN'` và chưa ai giữ / quá hạn 30 phút, chống tranh chấp đồng thời giữa hai Mod ở tầng DB.
28. **Nhận số dòng cập nhật:** `ReportCaseRepository` trả `updatedRows` (`1` nếu giành quyền giữ thành công, `0` nếu vụ đã đóng hoặc đang có người khác giữ trong hạn 30 phút).
29. **Nhánh `updatedRows == 1` — trả `ClaimResponse`:** `ReportQueueServiceImpl` tạo `ClaimResponse(caseId, actorId, now, expiresAt)` và trả về `ModReportController` (không ghi `ModerationLog` theo `FR-M08-16.07`).
30. **Phản hồi nhận vụ thành công:** `ModReportController` trả `200 OK ClaimResponse` về cho `Client` mở khóa khung biện pháp.
31. **Nhánh `updatedRows == 0` — đọc lại trạng thái vụ hiện tại:** `ReportQueueServiceImpl` gọi lại `ReportCaseRepository.findById(caseId)` để phân biệt chính xác nguyên nhân thất bại.
32. **Nhận thực thể `ReportCase` mới nhất:** `ReportCaseRepository` trả trạng thái hiện hành (`RESOLVED` hoặc đang có `holderId` khác).
33. **Trả mã xung đột `409 ProblemDetail`:** `ReportQueueServiceImpl` ném `BusinessException` tương ứng (`CASE_ALREADY_CONCLUDED` nếu vụ đã đóng, `CASE_HELD_BY_OTHER` kèm `holderName` nếu người khác đang giữ) để `ApiExceptionHandler` trả `409 ProblemDetail` về `Client`.

<!-- sequence-steps:authored:end -->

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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh kết luận vụ:** `Client` gửi `POST /api/v1/mod/reports/{caseId}/conclude` kèm `{ conclusion, reason }` tới `ModerationWorkflowController` (sau khi đã qua `RequestGateFilter` xác thực phiên và vai trò DB).
2. **Đọc thông tin người thao tác và kiểm đầu vào:** `ModerationWorkflowController` lấy `CurrentUser` từ `SecurityContext`, gắn `caseId` và xác thực `@Valid ConcludeCaseRequest` (yêu cầu `conclusion` hợp lệ và `reason` không rỗng).
3. **Chuyển lệnh sang tầng điều phối workflow:** `ModerationWorkflowController` gọi `ModerationWorkflowServiceImpl.concludeCase(actor, caseId, conclusion, reason)` (phương thức công khai không gắn `@Transactional` để kiểm soát đẩy SSE sau khi commit).
4. **Mở giao dịch viết bằng `TransactionTemplate`:** `ModerationWorkflowServiceImpl` thực thi `tx.execute(...)` để gói toàn bộ việc đóng vụ, ghi nhật ký và lưu bản ghi thông báo vào một giao dịch nguyên tử duy nhất.
5. **Ủy thác nghiệp vụ đóng vụ:** Trong giao dịch, `ModerationWorkflowServiceImpl` gọi `CaseResolutionServiceImpl.conclude(actor, caseId, conclusion, reason)`.
6. **Khóa bi quan bản ghi vụ báo cáo:** `CaseResolutionServiceImpl` gọi `ReportCaseRepository.findByIdForUpdate(caseId)` phát sinh `SELECT ... FOR UPDATE` trên `report_cases` nhằm tuần tự hóa mọi lệnh kết luận hoặc áp biện pháp đồng thời.
7. **Nhận thực thể `ReportCase` đã khóa:** `ReportCaseRepository` trả `Optional<ReportCase>` managed dưới khóa `PESSIMISTIC_WRITE`.
8. **Xác minh quyền giữ vụ và phạm vi:** `CaseResolutionServiceImpl` gọi `CaseAccessGuard.requireHeldByActor(actor, reportCase, subject, now)` để kiểm tra tồn tại, quy tắc ẩn `BR-M08-46`, trạng thái `OPEN` và hạn giữ 30 phút.
9. **Nhánh không hợp lệ về quyền giữ hoặc trạng thái vụ:** Nếu vụ không thấy, đã `RESOLVED`, tự nhả sau 30 phút (`CASE_NOT_HELD`) hoặc bị người khác giữ (`CASE_HELD_BY_OTHER`), `CaseAccessGuard` ném `BusinessException(404/409)`.
10. **Rollback và trả lỗi `404` / `409 ProblemDetail`:** Ngoại lệ thoát khỏi `tx.execute(...)` khiến giao dịch rollback toàn bộ, rồi `ApiExceptionHandler` ánh xạ thành `404` / `409 ProblemDetail` trả về `Client`.
11. **Nhánh còn yêu cầu ban chưa xử lý:** Nếu `conclusion == ACTION_TAKEN` và `reportCase.isBanRequest == true` nhưng trong vụ chưa có lệnh `Ban` nào, `CaseResolutionServiceImpl` ném `BusinessException(BAN_REQUIRED)`.
12. **Rollback và trả `409 BAN_REQUIRED`:** Giao dịch rollback giữ nguyên vụ `OPEN` và `ApiExceptionHandler` trả `409 BAN_REQUIRED` để nhắc staff ban trước khi kết luận `Có xử lý`.
13. **Đóng thực thể `ReportCase` trên tầng miền:** `CaseResolutionServiceImpl` gọi `ReportCase.conclude(conclusion, reason.trim, actorId, now)` đặt `status = RESOLVED`, gán `conclusion`, `conclusionReason`, `concludedById`, `concludedAt` và xóa `holderId` / `lastHolderActionAt`.
14. **Ghi nhật ký khi actor là Admin:** Nhánh `actor là ADMIN` gọi `AuditService.both(ModerationEntry(CONCLUDE_CASE), AdminEntry(CONCLUDE_CASE))` để lưu đồng thời `ModerationLog` và `AdminLog` trong cùng giao dịch.
15. **Ghi nhật ký khi actor là Mod:** Nhánh `actor là MODERATOR` gọi `AuditService.moderation(ModerationEntry(CONCLUDE_CASE))` để lưu `ModerationLog`.
16. **Truy vấn danh sách người báo cáo là người dùng:** `CaseResolutionServiceImpl` gọi `ReportRepository.findHumanReporterIdsByCaseId(caseId)` nhằm lấy các tài khoản đã báo cáo vụ này (loại trừ mục do AI tạo `is_ai_created = true`).
17. **Nhận danh sách `humanReporterIds`:** `ReportRepository` trả `List<Long>` mã người báo cáo hợp lệ để lập thông báo kết quả chung.
18. **Trả gói kết quả đóng vụ về workflow:** `CaseResolutionServiceImpl` trả `CaseConcludedOutcome(caseView, humanReporterIds, subjectUserId, appliedMeasures)` cho `ModerationWorkflowServiceImpl`.
19. **Tạo thông báo chung cho từng người báo cáo:** Với mỗi `reporterId` khác `actor`, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(reporterId, REPORT_RESULT, genericOutcomeRefs)` chỉ báo kết quả chung và không tiết lộ mức xử lý (`BR-M08-12`).
20. **Tạo thông báo chi tiết cho đối tượng bị báo cáo khi `ACTION_TAKEN`:** Nếu kết luận là `ACTION_TAKEN` và có `subjectUserId` hợp lệ, `ModerationWorkflowServiceImpl` gọi `NotificationService.notify(subjectUserId, detailEventType, detailRefs + appealLinkPolicy)` — luôn ẩn danh tính, lý do và ảnh của người báo cáo (`BR-M08-14`), và chỉ đính kèm `appealLink` cho bài bị ẩn, cảnh cáo hoặc ban (`BR-M08-13`).
21. **Commit giao dịch nguyên tử:** `TransactionTemplate` kết thúc và commit một lần duy nhất: Hibernate dirty-checking flush `ReportCase` đã đóng cùng các bản ghi nhật ký và thông báo xuống PostgreSQL.
22. **Đẩy sự kiện SSE thời gian thực sau commit:** Ngoài giao dịch DB, với từng người nhận vừa có thông báo mới, `ModerationWorkflowServiceImpl` gọi `SseService.send(recipientId, notification.created + notification.unread-count)` để cập nhật chuông thông báo tức thời.
23. **Trả DTO kết quả kết luận về controller:** `ModerationWorkflowServiceImpl` chuyển `CaseConcludedResponse` về `ModerationWorkflowController`.
24. **Phản hồi thành công `200 OK`:** `ModerationWorkflowController` trả `200 OK CaseConcludedResponse` cho `Client` chuyển giao diện sang trạng thái chỉ đọc `concluded`.

<!-- sequence-steps:authored:end -->
