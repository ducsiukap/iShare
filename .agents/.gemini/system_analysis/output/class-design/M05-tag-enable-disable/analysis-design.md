<!-- [Vietnamese Doc] Tài liệu tiếng Việt; định danh kỹ thuật, tên lớp, thuộc tính và phương thức giữ tiếng Anh theo quy ước dự án. -->

# M05 — Vô hiệu hóa và kích hoạt lại Tag — Kết quả phân tích và thiết kế tĩnh

## Thông tin chung và phạm vi luồng

| Mục | Nội dung |
|---|---|
| Tính năng | M05 — Vô hiệu hóa và kích hoạt lại Tag (`M05-tag-enable-disable`) |
| Cấu trúc luồng | **Một luồng thống nhất gồm hai lệnh đối xứng** (`disable` và `enable`) trên cùng màn hình `SCR-M05-04`. Không tách thành hai thư mục biến thể vì cả hai lệnh dùng chung actor (`ACT-003` Mod/Admin, `ACT-007` Admin kế thừa), chung trang `ModTagsPage` (`/mod/tags`), chung hộp thoại `TagStateDialog`, chung controller (`ModTagController`), chung service (`TagServiceImpl`), chung entity (`Tag`) và chung cơ chế audit/idempotency; chỉ khác trạng thái đích (`DISABLED` vs `ACTIVE`), động từ endpoint (`/disable` vs `/enable`), mã thao tác audit (`DISABLE_TAG` vs `ENABLE_TAG`) và nhãn giao diện. Nhánh Admin ghi thêm `AdminLog` (`SC-M05-007/E6`, `SC-M05-008/E7`) là nhánh điều kiện trong cùng lệnh, không làm đổi kiến trúc trang hay hợp đồng endpoint. |
| Hành trình đầu–cuối | Mod hoặc Admin mở `/mod/tags` (`SCR-M05-04`) → tìm/duyệt danh sách Tag kèm số bài và trạng thái → chọn hành động **Vô hiệu hóa** (Tag đang `ACTIVE`) hoặc **Kích hoạt lại** (Tag đang `DISABLED`) → nhập lý do tùy chọn trong hộp thoại xác nhận → gửi lệnh lên server → server khóa bản ghi Tag, chuyển trạng thái nếu có thay đổi, ghi nhật ký kiểm duyệt (`ModerationLog`) và ghi thêm nhật ký quản trị (`AdminLog`) nếu actor là Admin trong cùng giao dịch → trả `TagView` → FE cập nhật ngay trạng thái và nút hành động của đúng dòng Tag (giữ nguyên số bài) và đóng hộp thoại. |
| Yêu cầu và kịch bản bao phủ | `FR-M05-09` (`09.01`–`09.07`), `FR-M05-10` (`10.01`–`10.06`), `FR-M05-03.09`, `FR-M05-04.03`, `FR-M05-04.05`, `FR-M05-05.07`, `FR-M05-05.10`, `FR-M05-05.14`, `BR-M05-25`, `BR-M05-26`, `BR-M05-27`, `BR-M05-30`, `BR-M05-31`; giao tiếp `FR-M01-06.04`, `FR-M06-03.04`, `FR-M08-16.02`, `FR-M10-14.01/02/03/09`; `UC-M05-009`, `UC-M05-010`, `UC-M05-023`, `AUT-M05-003`, `RULE-M05-002`; `SC-M05-007` (`M1`–`M2`, `E1`–`E6`) và `SC-M05-008` (`M1`–`M2`, `E1`–`E7`); `NOTE-M05-02`, `NOTE-M05-05`. |
| Tài liệu cùng bộ | [Chi tiết triển khai (`detail.md`)](detail.md) · [Báo cáo tổng hợp (`report.md`)](report.md) |

### Bảng nguồn đầu vào và trạng thái phê duyệt

| Nguồn (đường dẫn checkout) | Phiên bản / ngày | Trạng thái phê duyệt (giữ nguyên) | Vai trò |
|---|---|---|---|
| [docs/specs/fr/FR-M05.md](../../../../../../docs/specs/fr/FR-M05.md) | v1.7 (2026-10-24) | Đã chốt | Luật nghiệp vụ chủ sở hữu M05 |
| [docs/specs/us/US-M05.md](../../../../../../docs/specs/us/US-M05.md) | skill 2.3 (2026-11-24) | Chờ duyệt | Danh mục và đặc tả `UC-M05-009`, `UC-M05-010`, `UC-M05-023` |
| [docs/specs/scenarios/M05/SC-M05.md](../../../../../../docs/specs/scenarios/M05/SC-M05.md) | skill 1.5 (2026-11-29) | Đang soạn | Hành vi actor, ngoại lệ, hậu điều kiện (`SC-M05-007`, `SC-M05-008`) và `NOTE-M05-02/05` |
| [ARCH-001-kien-truc-va-skeleton.md](../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | v0.5 (2026-12-05) | Bản thiết kế kiến trúc hiện hành | Phân tầng 11 module, 4 layer, `topic`, `common`, hợp đồng HTTP và FE |
| [downstream-changes.md](../../../../../.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md) | 2026-12-05 | Danh mục thay đổi chờ áp dụng | Delta DB/CD chưa áp (`moderation_logs.reason` nullable, quyền sở hữu `common`) |
| [CD-M05.md](../../../../../.claude/system_analysis/output/data-model/cd/CD-M05.md) · [DB-M05.md](../../../../../.claude/system_analysis/output/data-model/db/DB-M05.md) | v1.0 (2026-11-20 / 2026-11-22) | Đã chốt | Lớp thực thể và lược đồ `tags`, `post_tags`, `tag_trending_stats` |
| [CD-M08.md](../../../../../.claude/system_analysis/output/data-model/cd/CD-M08.md) · [DB-M08.md](../../../../../.claude/system_analysis/output/data-model/db/DB-M08.md) | v1.0 | Đã chốt (chờ delta §1.4) | `ModerationLog`, `ModerationActionType`, `moderation_logs` |
| [CD-M10.md](../../../../../.claude/system_analysis/output/data-model/cd/CD-M10.md) · [DB-M10.md](../../../../../.claude/system_analysis/output/data-model/db/DB-M10.md) | v1.0 | Đã chốt | `AdminLog`, `AdminActionType`, `admin_logs` |
| [screen-inventory.md](../../../../../../docs/specs/design/screen-inventory.md) · [routes.md](../../../../../../docs/specs/design/handoff/routes.md) · [UI-KIT.md](../../../../../../docs/specs/design/handoff/UI-KIT.md) · [DESIGN.md](../../../../../../docs/specs/design/DESIGN.md) | v1.1–1.3 (2026-12-05) | Đã duyệt bàn giao UI | Đường dẫn `/mod/tags`, `SCR-M05-04`, `DD-UI-48`, bộ component UI-KIT |
| `docs/resources/design/canvas/giao-dien/project/SCR-M05-04--*--desktop.dc.html` (5 artboard) | 2026-12-05 | Bàn giao UI hiện hành | Nhãn, control, bản sao chữ và 5 trạng thái đã vẽ cho `SCR-M05-04` |

---

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

Duyệt hành trình từ điểm vào của tác nhân `ACT-003` (Mod) / `ACT-007` (Admin kế thừa quyền điều phối) qua các bước chuẩn bị và thực thi `SC-M05-007` (`M1`–`M2`, `E1`–`E6`) và `SC-M05-008` (`M1`–`M2`, `E1`–`E7`):

1. **Bước chuẩn bị (trước `SC-M05-007/M1` và `SC-M05-008/M1`):** Mod hoặc Admin mở mục **Quản lý Tag** từ thanh điều hướng khu kiểm duyệt. Hệ thống nạp màn hình danh mục quản trị Tag (lớp biên logic `ModTagListBoundary`). Tại đây tác nhân có thể gõ từ khóa để lọc Tag theo tên, chuyển trang nếu danh sách dài và quan sát tên chuẩn hóa (`#name`), số bài đang gắn (`postCount`, không tính bài nháp theo `DD-UI-48`), trạng thái hiện tại (`Hoạt động` hoặc `Vô hiệu hóa`) và nút hành động tương ứng từng dòng.
   - *Rẽ quyền đầu vào (`SC-M05-007/E4`, `E5`; `SC-M05-008/E5`, `E6`):* Guest (`ACT-001`) hoặc User (`ACT-002`) không có quyền điều phối bị chặn ở cổng vào và không được nạp dữ liệu hay gửi lệnh.
2. **Bước `SC-M05-007/M1` (hoặc `E2.1`, `E6.1`) — Chọn vô hiệu hóa một Tag đang hoạt động:** Tác nhân bấm nút **Vô hiệu hóa** trên dòng Tag `ACTIVE` (ví dụ `#abc`, 2 bài) trong `ModTagListBoundary`. Hệ thống mở hộp thoại xác nhận (lớp biên logic `TagStateDialogBoundary`) hiển thị tên Tag, số bài liên kết, tóm tắt hệ quả nghiệp vụ, ô nhập lý do tùy chọn và hai nút **Hủy** / **Vô hiệu hóa**.
   - **Tái sử dụng lớp biên `TagStateDialogBoundary` cho `SC-M05-008/M1` (`E3.1`, `E7.1`):** Khi tác nhân bấm **Kích hoạt lại** trên dòng Tag `DISABLED`, hệ thống mở lại chính lớp biên `TagStateDialogBoundary` trên cùng màn hình `ModTagListBoundary` vì cấu trúc tương tác hoàn toàn đồng nhất (tóm tắt đối tượng Tag và hệ quả, ô lý do tùy chọn cho nhật ký kiểm duyệt theo `FR-M05-10.06`, nút Hủy và nút xác nhận hành động, trạng thái đang xử lý và thông báo lỗi tại chỗ).
3. **Bước `SC-M05-007/M2` và `SC-M05-008/M2` (và các nhánh `E1`, `E2`/`E3`, `E3`/`E4`, `E6`/`E7`):** Tác nhân xác nhận trong `TagStateDialogBoundary` (có nhập lý do hoặc để trống). Hệ thống kiểm tra phiên và vai trò hiện hành, khóa Tag, chuyển trạng thái (`ACTIVE → DISABLED` hoặc `DISABLED → ACTIVE`; nếu đã ở trạng thái đích thì giữ nguyên theo `FR-M05-09.05`/`FR-M05-10.05`), ghi nhật ký kiểm duyệt (`ModerationLog`) và ghi thêm nhật ký Admin (`AdminLog`) nếu actor là Admin. Khi thành công, `TagStateDialogBoundary` đóng và `ModTagListBoundary` cập nhật ngay nhãn trạng thái cùng nút hành động của chính dòng Tag đó (giữ nguyên cột `Số bài`). Khi lỗi mạng hoặc lỗi máy chủ, `TagStateDialogBoundary` giữ nguyên mở cùng nội dung lý do đã nhập và hiển thị thông báo lỗi tại chỗ.

### 1.2 Thành phần đầu vào, đầu ra và kích hoạt

| Nguồn SC / US / FR | Lớp biên logic | Thành phần hoặc thuộc tính | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác kích hoạt |
|---|---|---|---|---|
| Chuẩn bị M1 (`FR-M05-09`, `FR-M05-10`, `SCR-M05-04`) | `ModTagListBoundary` | `inSearchQuery` (Ô tìm Tag) | `in` | Nhận chuỗi tìm kiếm Tag do Mod/Admin nhập (có thể kèm `#`); khi thay đổi hoặc gửi form, kích hoạt phép đọc danh mục `A01` và đưa trang về 0. |
| Chuẩn bị M1, `M2` (`DD-UI-48`, `FR-M05-09.03`, `FR-M05-10.02`) | `ModTagListBoundary` | `outTagTable` (Bảng Tag: tên `#name`, số bài `postCount`, trạng thái `status`) | `out` | Hiển thị danh sách Tag từ `A01`, gồm cả Tag `ACTIVE` và `DISABLED`; mỗi dòng giữ `tagId` để gắn vào hành động của dòng. Cột `Số bài` đếm số bài viết không phải nháp đang có liên kết `PostTag` (`DD-UI-48`). |
| Chuẩn bị M1 (`SCR-M05-04--no-result`) | `ModTagListBoundary` | `outEmptyState` (Khối không có kết quả) | `out` | Hiển thị khi `A01` trả danh sách rỗng theo `inSearchQuery` hiện tại. |
| Chuẩn bị M1 (`ARCH-001` §6.4) | `ModTagListBoundary` | `outSubPagination` (Thanh phân trang) | `out`, `sub` | Hiển thị trang hiện tại / tổng số trang từ `A01`; bấm chọn trang gọi lại `A01` với chỉ số trang mới. |
| Chuẩn bị M1 (`BR-M05-25`, `DD-UI-48`) | `ModTagListBoundary` | `outRuleAndTableFootNote` (Dòng phụ tiêu đề và chân bảng) | `out` | Nhắc quy tắc không sửa/gộp/xóa Tag (`BR-M05-25`) và giải thích cột `Số bài` cùng hệ quả Tag bị vô hiệu hóa (`DD-UI-48`). |
| `SC-M05-007/M1`, `E2.1`, `E6.1` (`UC-M05-009`, `FR-M05-09.01`) | `ModTagListBoundary` | `subDisableRowButton` (Nút "Vô hiệu hóa" trên dòng `ACTIVE`) | `sub` | Chỉ hiện khi dòng có `status = ACTIVE`. Kích hoạt `A02` mở `TagStateDialogBoundary` với chế độ `DISABLE` và dữ liệu dòng (`tagId`, `name`, `postCount`). |
| `SC-M05-008/M1`, `E3.1`, `E7.1` (`UC-M05-010`, `FR-M05-10.01`) | `ModTagListBoundary` | `subEnableRowButton` (Nút "Kích hoạt lại" trên dòng `DISABLED`) | `sub` | Chỉ hiện khi dòng có `status = DISABLED`. Kích hoạt `A02` mở `TagStateDialogBoundary` với chế độ `ENABLE` và dữ liệu dòng (`tagId`, `name`, `postCount`). |
| `SC-M05-007/M1`, `SC-M05-008/M1` (`SCR-M05-04--disable-dialog`) | `TagStateDialogBoundary` | `outTargetSummary` (Tiêu đề và tóm tắt đối tượng + hệ quả) | `out` | Hiển thị hành động sắp làm, `#name`, `(postCount bài)` và tóm tắt hệ quả với bài viết/gợi ý/liên kết cũ. |
| `SC-M05-007/M1`, `E2.1`; `SC-M05-008/M1`, `E3.1` (`FR-M05-09.07`, `FR-M05-10.06`) | `TagStateDialogBoundary` | `inReason` (Ô nhập "Lý do") | `in` | Nhận chuỗi lý do tùy chọn (để trống là hợp lệ); truyền vào `A03` hoặc `A04` để ghi nhật ký kiểm duyệt (và nhật ký Admin nếu actor là Admin). Được giữ nguyên khi lỗi kết nối/máy chủ. |
| `SC-M05-007/M1`, `SC-M05-008/M1` (`SCR-M05-04--disable-dialog/busy`) | `TagStateDialogBoundary` | `subCancelButton` / `subCloseButton` (Nút "Hủy" và nút "Đóng") | `sub` | Đóng `TagStateDialogBoundary` và xóa nháp lý do mà không gọi server; bị khóa khi đang gửi lệnh (`pending = true`). |
| `SC-M05-007/M1`→`M2`, `E1`, `E2`, `E6` (`FR-M05-09.01/05/07`) | `TagStateDialogBoundary` | `subConfirmDisableButton` (Nút xác nhận "Vô hiệu hóa") | `sub` | Gửi lệnh `A03` (`disableTag`) với `tagId` và `inReason`; chuyển sang trạng thái bận trong lúc chờ kết quả. |
| `SC-M05-008/M1`→`M2`, `E1`, `E2`, `E3`, `E7` (`FR-M05-10.01/05/06`) | `TagStateDialogBoundary` | `subConfirmEnableButton` (Nút xác nhận "Kích hoạt lại") | `sub` | Gửi lệnh `A04` (`enableTag`) với `tagId` và `inReason`; chuyển sang trạng thái bận trong lúc chờ kết quả. |
| `SC-M05-007/E3`, lỗi mạng/máy chủ (`SCR-M05-04--disable-error`) | `TagStateDialogBoundary` | `outCommandError` (Cảnh báo lỗi tại chỗ trong hộp thoại) | `out` | Hiển thị khi `A03`/`A04` thất bại (mạng, 5xx, validation), không đóng hộp thoại để người dùng thử lại hoặc hủy. |
| `SC-M05-007/M2`, `SC-M05-008/M2` | `ModTagListBoundary` | `outActionFeedback` (Thông báo hoàn tất + cập nhật dòng bảng) | `out` | Sau khi `A03`/`A04` trả kết quả thành công, cập nhật `status` của dòng Tag tương ứng trong `outTagTable`, đổi nút hành động của dòng và hiển thị thông báo kết quả ngắn. |

### 1.3 Thao tác suy ra và lớp sở hữu

Áp dụng nguyên tắc phân bổ sở hữu của pha phân tích (ưu tiên thực thể đầu ra → thực thể đầu vào nhỏ nhất bao phủ tham số → thực thể sở hữu bất biến trạng thái của chính nó; điều phối giao dịch và ghi chéo thực thể giao cho ca sử dụng/dịch vụ nghiệp vụ):

| Mã và tên thao tác logic | Kích hoạt từ thành phần | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Lớp sở hữu logic và lý do |
|---|---|---|---|---|
| `A01` `searchModTags(query, page, size)` | Mở màn hình `ModTagListBoundary`, đổi `inSearchQuery` hoặc chuyển trang `outSubPagination` | `query` (từ `inSearchQuery`, tùy chọn), `page`, `size` (từ trạng thái phân trang), `actor` (từ phiên hiện hành) | Danh sách phân trang các mục `(tagId, name, status, postCount)` gồm cả Tag `ACTIVE` và `DISABLED` (cùng tổng số bản ghi/trang); từ chối nếu không phải Mod/Admin. | **`Tag`** (sở hữu dữ liệu chính trả về là tập Tag; `postCount` đọc đếm liên kết `PostTag` của các bài không phải nháp theo `DD-UI-48`). |
| `A02` `openTagStateDialog(tagRow, action)` | Bấm `subDisableRowButton` hoặc `subEnableRowButton` trên một dòng của `outTagTable` | `tagRow (tagId, name, postCount, status)` từ dòng được chọn, `action (DISABLE \| ENABLE)` từ nút được bấm | Mở `TagStateDialogBoundary` với thông tin dòng và `inReason` rỗng; chưa ghi dữ liệu hay gọi server. | **`ModTagListBoundary` / `TagStateDialogBoundary`** (thao tác trạng thái giao diện cục bộ, không đụng thực thể miền). |
| `A03` `disableTag(actor, tagId, reason?)` | Bấm `subConfirmDisableButton` trong `TagStateDialogBoundary` | `actor` (ID và vai trò hiện hành từ phiên), `tagId` (từ dòng đã chọn), `reason?` (từ `inReason`, có thể trống) | Kiểm quyền Mod/Admin; tìm Tag; nếu `ACTIVE` thì chuyển sang `DISABLED` (giữ nguyên mọi `PostTag`, kích hoạt `A05` ghi `DISABLE_TAG`); nếu đã `DISABLED` thì giữ nguyên trạng thái (`FR-M05-09.05`). Trả thông tin Tag `(tagId, name, status)`. | **`Tag`** sở hữu bất biến chuyển trạng thái (`ACTIVE → DISABLED`, không sửa tên, không xóa); **Use case `ManageTagState`** điều phối kiểm quyền, giao dịch và gọi `A05`. |
| `A04` `enableTag(actor, tagId, reason?)` | Bấm `subConfirmEnableButton` trong `TagStateDialogBoundary` | `actor` (ID và vai trò hiện hành từ phiên), `tagId` (từ dòng đã chọn), `reason?` (từ `inReason`, có thể trống) | Kiểm quyền Mod/Admin; tìm Tag; nếu `DISABLED` thì chuyển sang `ACTIVE` (giữ nguyên `PostTag`, không tự tạo liên kết từ chữ đã nhập trong lúc vô hiệu theo `FR-M05-10.03`, không tự tính lại Trending tức thời theo `NOTE-M05-02`, kích hoạt `A05` ghi `ENABLE_TAG`); nếu đã `ACTIVE` thì giữ nguyên (`FR-M05-10.05`). Trả `(tagId, name, status)`. | **`Tag`** sở hữu bất biến chuyển trạng thái (`DISABLED → ACTIVE`); **Use case `ManageTagState`** điều phối kiểm quyền, giao dịch và gọi `A05`. |
| `A05` `recordTagStateAudit(actor, tagId, action, reason?, occurredAt)` | Được `A03`/`A04` gọi khi `Tag.status` thực sự thay đổi | `actor` (`actorId`, `role`), `tagId`, `action` (`DISABLE_TAG` \| `ENABLE_TAG`), `reason?`, `occurredAt` | Tạo một bản ghi `ModerationLog` (`FR-M05-09.07`, `FR-M05-10.06`, `FR-M08-16.02`); nếu `actor` là Admin thì tạo thêm một bản ghi `AdminLog` độc lập (`FR-M10-14.01/02/03/09`) trong cùng giao dịch. | **`ModerationLog`** (và **`AdminLog`** với nhánh Admin) sở hữu dữ liệu bản ghi nhật ký bất biến; `A03`/`A04` gọi để đảm bảo tính nguyên tử với chuyển trạng thái Tag. |

### 1.4 Biểu đồ lớp pha phân tích

Biểu đồ lớp pha phân tích giữ đúng tập thực thể và bội số đã chốt trong `CD-M05` (`R-M05-03`, `R-M05-04`, `R-M05-14`), `CD-M08` (`R-M08-19`, `R-M08-24`) và `CD-M10` (`R-M10-01`, `R-M10-13`), chưa đưa tên framework hay kiểu dữ liệu tầng triển khai.

```mermaid
classDiagram
    direction LR

    class ModTagListBoundary {
        <<boundary>>
        +inSearchQuery
        +outTagTable
        +outEmptyState
        +outSubPagination
        +outRuleAndTableFootNote
        +subDisableRowButton
        +subEnableRowButton
        +outActionFeedback
        +openTagStateDialog(tagRow, action)
    }

    class TagStateDialogBoundary {
        <<boundary>>
        +outTargetSummary
        +inReason
        +subCancelButton
        +subCloseButton
        +subConfirmDisableButton
        +subConfirmEnableButton
        +outCommandError
    }

    class Tag {
        <<entity>>
        +id
        +name
        +status
        +createdAt
        +searchModTags(query, page, size)
        +disableTag(actor, tagId, reason)
        +enableTag(actor, tagId, reason)
    }

    class PostTag {
        <<entity>>
        +id
    }

    class Post {
        <<entity>>
        +id
        +publishState
    }

    class User {
        <<entity>>
        +id
        +role
        +status
    }

    class ModerationLog {
        <<entity>>
        +id
        +actionType
        +reason
        +createdAt
        +isByAi
        +recordModerationLog(actor, tag, action, reason, occurredAt)
    }

    class AdminLog {
        <<entity>>
        +id
        +actionType
        +reason
        +createdAt
        +isBySystem
        +recordAdminLog(actor, tag, action, reason, occurredAt)
    }

    ModTagListBoundary --> TagStateDialogBoundary : opens / updates row
    ModTagListBoundary ..> Tag : A01 searchModTags
    TagStateDialogBoundary ..> Tag : A03 disableTag / A04 enableTag
    Tag "1" o-- "0..*" PostTag : R-M05-03
    Post "1" o-- "0..5" PostTag : R-M05-04
    Tag "0..1" o-- "0..*" ModerationLog : R-M05-14 / R-M08-24
    User "0..1" o-- "0..*" ModerationLog : R-M08-19 actor
    Tag "0..1" o-- "0..*" AdminLog : R-M10-13
    User "0..1" o-- "0..*" AdminLog : R-M10-01 actor
    Tag ..> ModerationLog : A05 Mod/Admin audit
    Tag ..> AdminLog : A05 Admin extra audit
```

![Biểu đồ lớp pha phân tích — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-analysis-classes.svg)

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Cấu trúc màn hình và trạng thái giao diện

- **Mã màn hình và đường dẫn:** `SCR-M05-04` — `/mod/tags` (`docs/specs/design/handoff/routes.md` v1.1, `source/frontend/src/features/topic/routes.tsx`).
- **Guard và khung bố cục:** `RequireAuth(role="MODERATOR")` (cho phép `MODERATOR` và `ADMIN`; Guest chuyển `/login?next=/mod/tags`, User hiện `ErrorPage` `SCR-SHARED-04`). Hiển thị bên trong `ConsoleLayout` (`AdminShell` với breadcrumb `Kiểm duyệt › Quản lý Tag` và mục nav active `Quản lý Tag`) + `PageLayout --admin`.
- **Quyết định thiết kế áp dụng:** `DD-UI-48` (`docs/specs/design/DESIGN.md` v1.3) — cột **Số bài** là số bài viết đang liên kết với Tag, **không tính bản nháp** (`publishState <> DRAFT`); liên kết được giữ nguyên ngay cả khi Tag chuyển sang `DISABLED` (`BR-M05-26`).
- **Đối chiếu lệch nguồn giữa ARCH v0.5 và bàn giao UI hiện hành:**
  - `ARCH-001` §7.5.2 ghi tổng quát `getModTags(filter, page)` trong khi 5 artboard `SCR-M05-04` bàn giao chỉ đặt một ô tìm kiếm `SearchField` (`Tìm Tag`, `max-width: 360px`), không có bộ lọc dropdown trạng thái trên màn hình. Thiết kế sử dụng `ModTagFilter = { query?: string }` khớp đúng UI hiện hành (`Pagination` hiện khi `totalPages > 1` theo `ARCH-001` §6.4).
  - Trên các artboard `SCR-M05-04--disable-dialog/busy/error`, bảng nền vẽ ví dụ `#abc` đang ở trạng thái `Vô hiệu hóa` trong khi hộp thoại phía trước lại đang xác nhận vô hiệu hóa `#abc`. Thiết kế lấy **trạng thái thực của dòng** (`ACTIVE` mới hiện nút `Vô hiệu hóa`, `DISABLED` mới hiện nút `Kích hoạt lại`) và giữ nguyên bố cục/lời nhắc của hộp thoại.
  - `screen-inventory.md` dòng `SCR-M05-04` ghi mã tác nhân `ACT-008` cho Mod, lệch với `ACT-003` trong `US-M05`/`SC-M05`; thiết kế dùng mã chuẩn `ACT-003` / `ACT-007` theo US/SC và guard `MODERATOR` (Mod hoặc Admin) của `routes.md`/`ARCH-001`.

#### Bảng trạng thái màn hình `SCR-M05-04` (phân biệt trạng thái đã bàn giao và đề xuất suy ra)

| Trạng thái | Nguồn (bàn giao hay đề xuất) | Sự kiện đi vào | Thành phần và bản sao chữ thay đổi | Đường thoát (thành công / thử lại / hủy) |
|---|---|---|---|---|
| `default` | **Đã bàn giao** (`SCR-M05-04--default--desktop.dc.html`) | Vào `/mod/tags` với quyền Mod/Admin và `GET /mod/tags` trả `items.length > 0` | `PageHeader` ("Quản lý Tag" / "Tên Tag không sửa được; chỉ vô hiệu hóa hoặc kích hoạt lại."), `SearchField` (`placeholder="Tìm Tag"`), `DataTable` 4 cột (`Tag`, `Số bài`, `Trạng thái`, hành động), `StatusLabel` (`Hoạt động` tone `success` vs `Vô hiệu hóa` kèm icon `block`), nút dòng `Vô hiệu hóa` (khi `ACTIVE`) hoặc `Kích hoạt lại` (khi `DISABLED`), chân bảng `is-tablefoot` giải thích `Số bài` và hệ quả. | Nhập `SearchField` → truy vấn lại; bấm `Vô hiệu hóa` → `disable-dialog`; bấm `Kích hoạt lại` → `enable-dialog`; chuyển trang `Pagination` → tải trang mới. |
| `no-result` | **Đã bàn giao** (`SCR-M05-04--no-result--desktop.dc.html`) | `GET /mod/tags` trả `items = []` khi đang có từ khóa tìm kiếm (ví dụ `#hoahocc`) | Ẩn `DataTable`, hiện `EmptyState`: tiêu đề `Không có Tag nào khớp “{query}”`, mô tả `Bạn kiểm tra lại chính tả hoặc tìm bằng từ ngắn hơn.` | Xóa hoặc sửa `SearchField` → tải lại danh sách về `default` (hoặc trạng thái danh sách rỗng nếu hệ thống chưa có Tag nào). |
| `disable-dialog` | **Đã bàn giao** (`SCR-M05-04--disable-dialog--desktop.dc.html`) | Bấm nút **Vô hiệu hóa** trên một dòng `ACTIVE` (`SC-M05-007/M1`, `E2.1`, `E6.1`) | Mở `Dialog` (`TagStateDialog`, `action = 'DISABLE'`): tiêu đề `Vô hiệu hóa Tag`, mô tả `Vô hiệu hóa #{name} ({postCount} bài). Tag không hiện trên bài, không có trong gợi ý và danh sách Tag; liên kết với bài được giữ.`, `TextArea` nhãn `Lý do` (gợi ý `Không bắt buộc; ghi vào nhật ký kiểm duyệt.`), hai nút chân `Hủy` và `Vô hiệu hóa` (primary). | Bấm `Hủy` / `Đóng` / `Esc` → đóng dialog về `default`; bấm `Vô hiệu hóa` → `disable-busy`. |
| `disable-busy` | **Đã bàn giao** (`SCR-M05-04--disable-busy--desktop.dc.html`) | Bấm nút xác nhận **Vô hiệu hóa** trong `disable-dialog` | Khóa nút `Hủy` (`disabled`), khóa nút `Đóng` (đề xuất khóa thêm trên nút close để tránh đóng khi request đang chạy), nút chính có `aria-busy="true" disabled`, icon xoay và chữ `Đang vô hiệu hóa…`; khóa `TextArea` lý do. | Nhận `200 OK` → cập nhật đúng dòng sang `DISABLED` (giữ `postCount`), đóng dialog, hiện `Toast` thành công; nhận lỗi tại chỗ → `disable-error`; nhận lỗi toàn cục (`401`/`403`/`503`) → xử lý theo `AppGate` / refresh vai trò. |
| `disable-error` | **Đã bàn giao** (`SCR-M05-04--disable-error--desktop.dc.html`) | `POST /mod/tags/{id}/disable` thất bại do `NETWORK_ERROR`, `5xx`, hoặc `400 VALIDATION_FAILED` | Giữ nguyên `Dialog` mở và giữ nguyên giá trị `reason` đã gõ; mở khóa hai nút `Hủy` và `Vô hiệu hóa`; chèn `InlineAlert` (`tone="danger"`, `role="alert"`): tiêu đề `Chưa vô hiệu hóa được Tag`, nội dung `Kiểm tra kết nối rồi thử lại.` (hoặc thông điệp theo `ApiError.code`). | Sửa/giữ lý do rồi bấm `Vô hiệu hóa` → thử lại (`disable-busy`); bấm `Hủy`/`Đóng` → đóng về `default`. |
| `enable-dialog` | **Đề xuất thiết kế** (suy ra đối xứng từ `disable-dialog` cho `SC-M05-008`, `FR-M05-10.06`) | Bấm nút **Kích hoạt lại** trên một dòng `DISABLED` (`SC-M05-008/M1`, `E3.1`, `E7.1`) | Tái sử dụng `TagStateDialog` (`action = 'ENABLE'`): tiêu đề `Kích hoạt lại Tag`, mô tả `Kích hoạt lại #{name} ({postCount} bài). Tag hiện lại trên các bài còn liên kết, trong gợi ý và danh sách Tag; phần chữ nhập khi Tag bị vô hiệu hóa không tự thành Tag.`, `TextArea` nhãn `Lý do` (`Không bắt buộc; ghi vào nhật ký kiểm duyệt.`), nút `Hủy` và `Kích hoạt lại`. | Bấm `Hủy`/`Đóng`/`Esc` → đóng về `default`; bấm `Kích hoạt lại` → `enable-busy`. |
| `enable-busy` | **Đề xuất thiết kế** (suy ra đối xứng từ `disable-busy`) | Bấm xác nhận **Kích hoạt lại** trong `enable-dialog` | Khóa nút `Hủy`, `Đóng`, `TextArea`; nút chính có `aria-busy="true" disabled` và chữ `Đang kích hoạt lại…`. | Nhận `200 OK` → cập nhật đúng dòng sang `ACTIVE` (giữ `postCount`), đóng dialog, hiện `Toast`; lỗi tại chỗ → `enable-error`; lỗi toàn cục → `AppGate`. |
| `enable-error` | **Đề xuất thiết kế** (suy ra đối xứng từ `disable-error`) | `POST /mod/tags/{id}/enable` thất bại do `NETWORK_ERROR`, `5xx`, hoặc `400 VALIDATION_FAILED` | Giữ dialog mở và giữ nguyên `reason`; mở khóa nút; hiện `InlineAlert` (`tone="danger"`): tiêu đề `Chưa kích hoạt lại được Tag`, nội dung theo `ApiError.code` (mặc định mạng: `Kiểm tra kết nối rồi thử lại.`). | Bấm `Kích hoạt lại` → thử lại (`enable-busy`); bấm `Hủy`/`Đóng` → đóng về `default`. |
| `loading` / `list-error` | **Đề xuất thiết kế** (theo chuẩn `UI-KIT` `Skeleton` / `InlineAlert`) | Đang nạp `GET /mod/tags` lần đầu hoặc query danh sách lỗi mạng/5xx | Hiện `Skeleton` cho bảng khi tải lần đầu; hiện `InlineAlert` kèm nút `Thử lại` khi query danh sách lỗi. | Dữ liệu về → `default` hoặc `no-result`; bấm `Thử lại` → `refetch()`. |

### 2.2 Lớp và thuộc tính cụ thể phía client

Ánh xạ `ModTagListBoundary` → `ModTagsPage` (gồm các thành phần trình bày UI-KIT `PageHeader`, `SearchField`, `DataTable`, `StatusLabel`, `EmptyState`, `Pagination`, `Button`) và `TagStateDialogBoundary` → `TagStateDialog` (bọc `Dialog`, `TextArea`, `InlineAlert`, `Button`). Không chia thêm trang con vì hộp thoại nằm ngay trên `/mod/tags`.

#### Thuộc tính và thành phần hiển thị (Visible controls)

| Lớp biên và lớp/component cụ thể | Thành phần hiển thị và kiểu | Ràng buộc dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích gọi |
|---|---|---|---|
| `ModTagListBoundary` → `ModTagsPage` | `searchField: SearchField` (`value: string`) | Bind với `queryInput`; `placeholder="Tìm Tag"`, luôn hiển thị trên trang. | `onChange(v)` → `handleSearchChange(v)` cập nhật `queryInput` (debounce 300 ms cập nhật `debouncedQuery`, đặt `page = 0`); `onSubmit` → áp ngay `debouncedQuery`. |
| `ModTagListBoundary` → `ModTagsPage` | `tagTable: DataTable<ModTagItem>` | Hiển thị khi `!isLoading && items.length > 0`; cột: `#${row.name}`, `row.postCount` (`is-num`), `StatusLabel` (`ACTIVE` → `Hoạt động` / `success`, `DISABLED` → `Vô hiệu hóa` / `plain` + icon `block`), nút hành động; chân bảng `tableFootnote`. | Render mỗi dòng theo `row.id`; mỗi dòng gắn nút `rowActionButton`. |
| `ModTagListBoundary` → `ModTagsPage` | `rowActionButton: Button` (`ghost`, `sm`) | Khi `row.status === 'ACTIVE'` nhãn `"Vô hiệu hóa"`; khi `row.status === 'DISABLED'` nhãn `"Kích hoạt lại"`. | `onClick` → `handleOpenDialog(row, row.status === 'ACTIVE' ? 'DISABLE' : 'ENABLE')` gán `dialogTarget`. |
| `ModTagListBoundary` → `ModTagsPage` | `emptyState: EmptyState` | Hiển thị khi `!isLoading && !isError && items.length === 0`. | Không phát lệnh ghi; người dùng sửa `searchField`. |
| `ModTagListBoundary` → `ModTagsPage` | `pagination: Pagination` | Hiển thị khi `totalPages > 1`; nhận `page` (chuyển 1-based cho UI nếu component yêu cầu) và `totalPages`. | `onPageChange(nextPage)` → `setPage(nextPage)` kích hoạt `useModTags` tải trang mới. |
| `TagStateDialogBoundary` → `TagStateDialog` | `dialog: Dialog` (`open: boolean`, `title: string`, `summary: ReactNode`) | Hiển thị khi `target !== null`; tiêu đề & tóm tắt chọn theo `target.action` (`DISABLE` \| `ENABLE`), hiển thị `#${target.tag.name}` và `(${target.tag.postCount} bài)`. | `onClose` → bị bỏ qua khi `pending === true`; khi rảnh gọi `onClose()` của `ModTagsPage`. |
| `TagStateDialogBoundary` → `TagStateDialog` | `reasonField: TextArea` (`value: string`, `rows: 3`, `disabled: boolean`) | Bind với `reason`; luôn hiển thị trong dialog, không bắt buộc; khóa khi `pending === true`. | `onChange(v)` → `setReason(v)` (và xóa lỗi validation trường `reason` nếu có). |
| `TagStateDialogBoundary` → `TagStateDialog` | `errorAlert: InlineAlert` (`tone="danger"`) | Hiển thị khi `submitError !== null` bên dưới `reasonField`. | Chỉ hiển thị; nội dung thay đổi theo `submitError.title` và `submitError.detail`. |
| `TagStateDialogBoundary` → `TagStateDialog` | `cancelButton: Button` (`ghost`) & `confirmButton: Button` (`primary`) | Khi `pending === true`: cả hai nút `disabled`, `confirmButton` có `aria-busy="true"` và nhãn `Đang vô hiệu hóa…` / `Đang kích hoạt lại…`. | `cancelButton.onClick` → `onClose()`; `confirmButton.onClick` → `onConfirm(target.tag.id, target.action, reason)`. |
| `ModTagsPage` → `Toast` | `toastManager.show(message)` | Hiển thị ngắn sau khi mutation trả `200 OK` (`Đã vô hiệu hóa #name` / `Đã kích hoạt lại #name`). | Tự đóng theo `ToastHost`. |

#### Thuộc tính và trạng thái ẩn (Hidden props & UI state)

| Chủ sở hữu (`Owner`) | Thuộc tính ẩn, kiểu và tùy chọn | Giá trị khởi tạo và nguồn | Cập nhật và đặt lại (`reset`) | Nơi tiêu thụ hoặc ánh xạ request |
|---|---|---|---|---|
| `ModTagsPage` | `queryInput: string` (bắt buộc) | `""` (cục bộ `useState`) | Cập nhật mỗi lần gõ `SearchField`; xóa về `""` khi bấm nút xóa trong `SearchField`. | Hiển thị trên `SearchField` và cấp cho bộ debounce tạo `debouncedQuery`. |
| `ModTagsPage` | `debouncedQuery: string` (bắt buộc) | `""` (suy từ `queryInput`) | Cập nhật sau 300 ms ngừng gõ hoặc ngay khi submit form; mỗi lần đổi đặt `page = 0`. | Chuẩn hóa bỏ `#` đầu, truyền vào `useModTags({ query, page, size })` → `GET /api/v1/mod/tags?query=&page=&size=`. |
| `ModTagsPage` | `page: number` (bắt buộc), `size: number` (bắt buộc, hằng `20`) | `page = 0`, `size = 20` (`ARCH-001` §6.4) | `page` đổi khi chọn trang trên `Pagination`; reset về `0` khi `debouncedQuery` đổi. | Khóa React Query `['topic', 'mod-tags', { query: debouncedQuery, page, size }]` và query string `GET /mod/tags`. |
| `ModTagsPage` | `dialogTarget: { tag: ModTagItem; action: TagStateAction } \| null` (tùy chọn) | `null` | Gán từ dòng `ModTagItem` khi bấm nút dòng; đặt lại `null` khi đóng dialog hoặc sau khi mutation trả `200 OK` / `404 NOT_FOUND`. | Truyền prop `target` cho `TagStateDialog`; `target.tag.id` ánh xạ vào path `{tagId}` của `POST /mod/tags/{tagId}/disable\|enable`. |
| `ModTagsPage` | `tagsQuery: UseQueryResult<PagedResult<ModTagItem>>` | Khởi tạo bởi `useModTags(...)` | Cập nhật tự động khi fetch xong; khi mutation trả `200 OK` với `TagView`, cập nhật trực tiếp đúng dòng theo `tagView.id` trong cache (`setQueriesData`) giữ nguyên `row.postCount`, đồng thời giữ đồng bộ bảng. | Cấp `items`, `totalPages`, `isLoading`, `isError` cho `DataTable`, `EmptyState`, `Pagination`. |
| `TagStateDialog` | `reason: string` (bắt buộc) | `""` mỗi khi `target` đổi từ `null` sang một dòng mới | Cập nhật theo `reasonField.onChange`; giữ nguyên khi `submitError !== null` (`SCR-M05-04--disable-error`); reset về `""` khi đóng dialog. | `reason.trim() \|\| undefined` truyền vào body `{ reason }` của `disableTag` / `enableTag`. |
| `TagStateDialog` | `pending: boolean` (bắt buộc, suy từ `mutation.isPending`) | `false` | `true` ngay lúc gọi `onConfirm`; `false` trong `onSettled` dù thành công hay thất bại. | Khóa `cancelButton`, `closeButton`, `reasonField`, đặt `aria-busy` trên `confirmButton`. |
| `TagStateDialog` | `submitError: { title: string; detail: string } \| null` (tùy chọn) | `null` | Xóa về `null` trước mỗi lần gửi và khi đóng dialog; gán khi nhận lỗi xử lý tại chỗ (`NETWORK_ERROR`, `VALIDATION_FAILED`, `HTTP_5xx`). | Hiển thị trong `InlineAlert` (`tone="danger"`). |
| `SharedAuth` (`shared/auth.ts`) | `accessToken: string \| null`, `session: { user, role, status }` | Nạp bởi `bootstrapSession()` (`/auth/refresh`) | Làm mới một lần qua `refreshOnce()` (khóa `navigator.locks("ishare-refresh")`) khi gặp `401 TOKEN_EXPIRED` hoặc `403 FORBIDDEN` lệch vai trò; xóa khi `UNAUTHENTICATED`. | `RequireAuth` kiểm `role ∈ {MODERATOR, ADMIN}`; `SharedApi.apiFetch` gắn header `Authorization: Bearer {accessToken}`. |

### 2.3 Lớp, phương thức và truy xuất dữ liệu phía server

#### Danh mục lớp theo module, package và layer (ARCH-001 v0.5)

| Module, package và layer | Lớp khai báo / lớp triển khai | Trách nhiệm |
|---|---|---|
| `common` · `vn.ishare.common.controller` | `SecurityConfig`, `RequestGateFilter`, `ProblemAuthenticationEntryPoint`, `ProblemWriter`, `ApiExceptionHandler` | Chuỗi bảo mật JWT stateless, chặn `/api/v1/mod/**` với `ROLE_MODERATOR` (qua `RoleHierarchy`: `ADMIN ⊃ MODERATOR ⊃ USER`); `RequestGateFilter` kiểm bảo trì, `sid` phiên và nạp lại vai trò hiện hành từ DB qua `AccountGate`; chuyển mọi lỗi sang RFC 9457 `application/problem+json`. |
| `common` · `vn.ishare.common.service.interfaces` / `user` · `vn.ishare.user.service.impl` | `AccountGate` (interface) / `AccountGateImpl` (class) | Kiểm trạng thái phiên `sid`, tài khoản (`BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`, `INVALID_ACCOUNT`) và trả vai trò hiện tại trong DB (`GateResult(decision, role)`). |
| `common` · `vn.ishare.common` | `CurrentUser`, `PageResponse<T>`, `CommonErrorCode`, `BusinessException`, `ModerationActionType`, `AdminActionType`, `ModerationEntry`, `AdminEntry` | Kiểu dữ liệu nền dùng chung: thông tin actor đã qua gate (`id`, `sessionId`, `role`, `isAdmin()`), phân trang quản trị, ngoại lệ nghiệp vụ và builder mục audit. |
| `common` · `vn.ishare.common.service.interfaces` / `impl` | `AuditService` (interface) / `AuditServiceImpl` (class) | Ghi append-only `ModerationLog` (`moderation`), `AdminLog` (`admin`), hoặc cả hai trong cùng giao dịch (`both` cho Admin); lấy `createdAt = clock.instant()`. |
| `common` · `vn.ishare.common.repository` | `ModerationLogRepository`, `AdminLogRepository` (interface — Spring Data JPA) | Lưu bản ghi `ModerationLog` (`moderation_logs`) và `AdminLog` (`admin_logs`). |
| `common` · `vn.ishare.common.entity` | `ModerationLog`, `AdminLog` | JPA entity cho bảng `moderation_logs` và `admin_logs` (thuộc `common` theo `ARCH-001` §5.7.7). |
| `topic` · `vn.ishare.topic.controller` | `ModTagController`, `TagStatusRequest`, `ModTagItemResponse`, `TagResponse` | Khai báo các HTTP endpoint `/api/v1/mod/tags`, `/disable`, `/enable`; lấy `CurrentUser.require()`, bind tham số/body, kiểm `@Valid`, gọi `TagService` và ánh xạ DTO response. |
| `topic` · `vn.ishare.topic.service.interfaces` / `impl` | `TagService` (interface) / `TagServiceImpl` (class, `@Service`) | Triển khai use case đọc danh sách quản trị Tag (`listForMod`) và lệnh đổi trạng thái có giao dịch (`disable`, `enable`); chuẩn hóa `query` và `reason`; gọi khóa ghi trên `TagRepository`, gọi domain method `Tag.changeStatus(...)`, và điều phối `AuditService`. |
| `topic` · `vn.ishare.topic.service.interfaces` / `post` · `vn.ishare.post.service.impl` | `TagPostCountQuery` (interface đề xuất) / `TagPostCountQueryImpl` (class đề xuất ở tầng 4 `post`) | Điểm đảo chiều phụ thuộc (cùng mẫu `GroupPostPolicy` và `AccountGate` của `ARCH-001` §5.1): cho phép `topic` (tầng 3) lấy `postCount` không tính bài `DRAFT` (`DD-UI-48`) mà không import `post.entity.Post` (tầng 4), giữ nguyên luật ArchUnit. |
| `topic` · `vn.ishare.topic.repository` | `TagRepository` (interface — Spring Data JPA) | Truy vấn danh sách phân trang Tag (có lọc tên chuẩn hóa) và tìm Tag có khóa ghi bi quan (`findByIdForUpdate`). |
| `topic` · `vn.ishare.topic.entity` | `Tag`, `TagStatus`, `PostTag` | JPA entity cho bảng `tags`, `post_tags` và enum `TagStatus (ACTIVE, DISABLED)`. `Tag` sở hữu hàm chuyển trạng thái `changeStatus(TagStatus)`. |

#### Bảng ánh xạ thao tác phân tích sang hợp đồng phương thức và truy xuất dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu và nguồn | Đầu ra có kiểu và ý nghĩa | Mục đích, nơi gọi, truy vấn/khóa và đường lỗi |
|---|---|---|---|---|
| Cổng bảo mật (`SC-M05-007/E3–E5`, `SC-M05-008/E4–E6`) | `RequestGateFilter.doFilterInternal(HttpServletRequest, HttpServletResponse, FilterChain)` → `AccountGate.check(long userId, long sessionId, String path)` | JWT đã giải mã (`sub`→`userId`, `sid`→`sessionId`), `request.getRequestURI()` | Tiếp tục filter chain với `CurrentUser(id, sessionId, dbRole)` hoặc ghi `ProblemDetail` và dừng | Kiểm bảo trì (`503 MAINTENANCE`, trừ `ADMIN`), kiểm `sid` (`401 UNAUTHENTICATED`), thay authorities bằng `dbRole` (`403 FORBIDDEN` nếu mất vai trò `MODERATOR`/`ADMIN` trên `/mod/**`), kiểm trạng thái tài khoản (`ACCOUNT_BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`). |
| `A01` | `ModTagController.listTags(String query, TagStatus status, int page, int size)` → `TagService.listForMod(String query, TagStatus status, Pageable pageable)` | `query` (`@RequestParam`, tùy chọn), `status` (`@RequestParam`, tùy chọn), `page` (mặc định `0`), `size` (mặc định `20`, giới hạn `1..100`) | `ResponseEntity<PageResponse<ModTagItemResponse>>` (từ `Page<ModTagItemView>`) | Đọc danh sách Tag quản trị (cả `ACTIVE` và `DISABLED`). `@Transactional(readOnly = true)`. Gọi `TagRepository.searchForMod(normalizedQuery, status, pageable)` rồi gọi theo lô `TagPostCountQuery.countNonDraftPostsByTagIds(tagIds)` tránh N+1. Lỗi: `400 VALIDATION_FAILED` nếu `page < 0` hoặc `size` ngoài ngưỡng; `401`/`403` từ cổng chặn. |
| `A01` (DAO) | `TagRepository.searchForMod(String normalizedQuery, TagStatus status, Pageable pageable)` | `normalizedQuery` (`String`, nullable; đã trim, bỏ `#` đầu, lower), `status` (`TagStatus`, nullable), `pageable` (`Sort.by("name").ascending()`) | `Page<Tag>` | JPQL: `select t from Tag t where (:q is null or t.name like concat('%', :q, '%')) and (:status is null or t.status = :status) order by t.name asc`. Không khóa ghi. |
| `A01` (DAO đếm bài — `DD-UI-48`) | `TagPostCountQueryImpl.countNonDraftPostsByTagIds(Collection<Long> tagIds)` (tại `post`, dùng `EntityManager` hoặc `PostTagCountRepository`) | `tagIds` (`Collection<Long>`) từ trang `Page<Tag>` vừa truy vấn | `Map<Long, Long>` (`tagId → postCount`, mặc định `0L` nếu không có bài) | JPQL đọc xuyên xuống `topic.entity.PostTag`: `select pt.tag.id, count(pt.id) from PostTag pt join Post p on p.id = pt.postId where pt.tag.id in :tagIds and p.publishState <> vn.ishare.post.entity.PublishState.DRAFT group by pt.tag.id`. Đếm cả liên kết của Tag `DISABLED` (`BR-M05-26`). |
| `A03` | `ModTagController.disable(long tagId, TagStatusRequest request)` → `TagService.disable(CurrentUser actor, long tagId, String reason)` *(tinh chỉnh chữ ký đề xuất từ `ARCH-001` §5.10)* | `actor` từ `CurrentUser.require()`, `tagId` từ `@PathVariable`, `reason` (`String`, tùy chọn, không đặt trần ký tự để khớp cột `text` ở `DB-M08`/`DB-M10`) | `ResponseEntity<TagResponse>` `200 OK` (từ `TagView(long id, String name, TagStatus status)`) | Mở `@Transactional`. Gọi `changeTagStatus(actor, tagId, TagStatus.DISABLED, reason)`. Chuẩn hóa `reason` (trim rỗng → `null`). Khóa hàng Tag bằng `findByIdForUpdate`. Thiếu Tag → `404 NOT_FOUND`. Đã `DISABLED` → giữ nguyên, không ghi audit lặp, trả `200`. Nếu đổi từ `ACTIVE` → gọi `A05` trong cùng giao dịch. |
| `A04` | `ModTagController.enable(long tagId, TagStatusRequest request)` → `TagService.enable(CurrentUser actor, long tagId, String reason)` *(tinh chỉnh chữ ký đề xuất từ `ARCH-001` §5.10)* | `actor` từ `CurrentUser.require()`, `tagId` từ `@PathVariable`, `reason` (`String`, tùy chọn, kiểu `text`) | `ResponseEntity<TagResponse>` `200 OK` (từ `TagView(long id, String name, TagStatus status)`) | Mở `@Transactional`. Gọi `changeTagStatus(actor, tagId, TagStatus.ACTIVE, reason)`. Thiếu Tag → `404 NOT_FOUND`. Đã `ACTIVE` → giữ nguyên, không ghi audit lặp, trả `200`. Nếu đổi từ `DISABLED` → gọi `A05` trong cùng giao dịch. Không động tới `post_tags`, `posts.inactive_tag_text` hay `tag_trending_stats`. |
| `A03`, `A04` (DAO khóa ghi) | `TagRepository.findByIdForUpdate(Long tagId)` | `tagId` (`Long`) | `Optional<Tag>` (managed entity) | `@Lock(LockModeType.PESSIMISTIC_WRITE)` `@Query("select t from Tag t where t.id = :tagId")` → phát sinh `SELECT id, name, status, created_at FROM tags WHERE id = ? FOR UPDATE`. Nối tuần tự các lệnh đồng thời trên cùng Tag; ORM tự hydrate thực thể và flush `UPDATE tags SET status = ? WHERE id = ?` khi commit nếu có thay đổi. |
| `A03`, `A04` (Domain) | `Tag.changeStatus(TagStatus targetStatus)` | `targetStatus` (`TagStatus`, non-null) | `boolean` (`true` nếu trạng thái thực sự đổi, `false` nếu đã bằng `targetStatus`) | Kiểm tra `if (this.status == targetStatus) return false; this.status = targetStatus; return true;`. Không sửa `name` hay `createdAt` (`BR-M05-25`). |
| `A05` | `AuditService.moderation(ModerationEntry)` / `AuditService.both(ModerationEntry, AdminEntry)` | `ModerationEntry(actorId, DISABLE_TAG\|ENABLE_TAG, reason).tag(tagId)` và (nếu `actor.isAdmin()`) `AdminEntry(actorId, DISABLE_TAG\|ENABLE_TAG, reason).tag(tagId)` | `void` (insert vào `moderation_logs`, và `admin_logs` nếu Admin) | Chạy **trong cùng giao dịch** của `TagServiceImpl` (`Propagation.MANDATORY` hoặc tham gia `REQUIRED`). Lấy `now = clock.instant()`, dựng `ModerationLog` (`isByAi = false`) gọi `ModerationLogRepository.save(...)`; với `both(...)`, dựng thêm `AdminLog` (`isBySystem = false`) gọi `AdminLogRepository.save(...)`. Nếu bất kỳ lệnh `save` nào ném ngoại lệ (`DataAccessException`), giao dịch rollback hoàn toàn (không đổi `tags.status` và không để sót một nửa log). |

### 2.4 Thực thể, quan hệ CD/DB, giả định và phụ thuộc chờ cập nhật

#### Ánh xạ thực thể sang CD/DB

| Lớp thực thể | Bảng DB | Trường tham gia luồng (kiểu Java ↔ cột SQL) | Phương thức miền và hành vi lưu trữ | Nguồn CD/DB |
|---|---|---|---|---|
| `Tag` (`vn.ishare.topic.entity`) | `tags` | `id: Long` (`bigint PK`), `name: String` (`varchar(30) NOT NULL UNIQUE`, lưu không kèm `#`), `status: TagStatus` (`varchar(30) NOT NULL`, `ACTIVE \| DISABLED`), `createdAt: Instant` (`timestamptz NOT NULL`) | `changeStatus(TagStatus): boolean`, `getId()`, `getName()`, `getStatus()`, `getCreatedAt()`. Chỉ cập nhật cột `status` qua JPA dirty-checking; không bao giờ đổi `name` hay xóa dòng (`BR-M05-25`). | `CD-M05` v1.0, `DB-M05` v1.0 |
| `PostTag` (`vn.ishare.topic.entity`) | `post_tags` | `id: Long` (`bigint PK`), `tag: Tag` (`tag_id bigint NOT NULL FK tags(id)`), `postId: Long` (`post_id bigint NOT NULL FK posts(id)`) | **Chỉ đọc** để tính `postCount` (qua `TagPostCountQueryImpl` ghép với `posts.publish_state <> 'DRAFT'`). Không xóa hay thêm dòng nào khi vô hiệu hóa hoặc kích hoạt lại Tag (`FR-M05-09.03`, `FR-M05-10.02/03`). | `CD-M05` v1.0 (`R-M05-03/04`), `DB-M05` v1.0, `DD-UI-48` |
| `ModerationLog` (`vn.ishare.common.entity`) | `moderation_logs` | `id: Long` (`bigint PK`), `actionType: ModerationActionType` (`DISABLE_TAG \| ENABLE_TAG`), `reason: String` (**nullable — chờ cập nhật DB-M08**), `createdAt: Instant`, `isByAi: boolean` (`false`), `actorId: Long` (`actor_id FK users(id)`), `tagId: Long` (`tag_id FK tags(id)`), các cột đích khác `null` | Factory tĩnh `ModerationLog.from(ModerationEntry, Instant)`; append-only qua `ModerationLogRepository.save(...)`, không sửa/xóa (`BR-M08-40`). | `CD-M08` v1.0, `DB-M08` v1.0, `downstream-changes.md` §1.4–1.5 |
| `AdminLog` (`vn.ishare.common.entity`) | `admin_logs` | `id: Long` (`bigint PK`), `actionType: AdminActionType` (`DISABLE_TAG \| ENABLE_TAG`), `reason: String` (nullable), `createdAt: Instant`, `isBySystem: boolean` (`false`), `actorId: Long` (`actor_id FK users(id)`), `tagId: Long` (`tag_id FK tags(id)`), các cột đích khác `null` | Factory tĩnh `AdminLog.from(AdminEntry, Instant)`; chỉ tạo khi `actor.isAdmin() == true`, append-only qua `AdminLogRepository.save(...)` (`BR-M10-22`, `FR-M10-14.01/02/03/09`). | `CD-M10` v1.0, `DB-M10` v1.0 |

#### Sơ đồ lớp thiết kế chuẩn

Sơ đồ lớp client chuẩn và sơ đồ lớp server hợp nhất (đầy đủ kiểu thuộc tính, phân tách control hiển thị và trạng thái ẩn, hàm và quan hệ) được định nghĩa nguồn Mermaid tại [Chi tiết triển khai (`detail.md`)](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế) và nhúng trực tiếp trong [Báo cáo tổng hợp (`report.md`)](report.md#512-biểu-đồ-lớp):

- Client: ![Biểu đồ lớp client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-classes.svg)
- Server: ![Biểu đồ lớp server hợp nhất — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-server-classes.svg)

#### Giả định triển khai, phụ thuộc chờ cập nhật DB/CD và đề xuất tinh chỉnh ARCH

| Mã / loại | Nội dung và căn cứ | Ảnh hưởng đến thiết kế |
|---|---|---|
| `NOTE-M05-05` (giả định idempotency và audit) | `SC-M05-007/E1.1`, `SC-M05-008/E1.1` và `NOTE-M05-05` giữ nguyên trạng thái khi lệnh lặp nhưng chưa chốt có ghi thêm log hay không và cơ chế rollback khi lỗi lưu trữ. | **Giả định:** khi `tag.changeStatus(target) == false` (không đổi trạng thái), service **không** ghi thêm `ModerationLog`/`AdminLog` trùng lặp và trả `200 OK` kèm trạng thái hiện tại. Khi có đổi trạng thái, cập nhật `Tag` và ghi log nằm trong cùng `@Transactional`; lỗi ghi log (kể cả `AdminLog` thứ hai trong `AuditService.both`) rollback toàn bộ giao dịch. |
| `NOTE-M05-02` (Trending sau kích hoạt lại) | `SC-M05-008/E2.1` xác nhận kích hoạt lại Tag không tự tính Trending tức thời và không tạo hạng điểm `0`. | `TagServiceImpl.enable` không gọi `discovery` hay sửa `tag_trending_stats`. Danh sách Trending công khai lọc `tags.status = 'ACTIVE'` khi đọc (`DB-M05` §5.1) và kỳ tính định kỳ 15–30 phút kế tiếp sẽ đưa Tag vào nếu điểm 7 ngày > 0. |
| Phụ thuộc chờ cập nhật **DB-M08 / CD-M08** (`downstream-changes.md` §1.4) | `DB-M08` v1.0 đang đặt `moderation_logs.reason` là `NOT NULL`, trái với `FR-M05-09.07`, `FR-M05-10.06` (lý do tùy chọn). | Thiết kế dùng `reason` nullable (chuỗi rỗng/chỉ khoảng trắng chuẩn hóa thành `null`); **chờ áp migration sửa `moderation_logs.reason` cho phép `NULL`**. |
| Phụ thuộc chờ cập nhật **DB-M03 / CD-M03** (`downstream-changes.md` §1.1) | `DB-M03` v1.0 chưa có cột `posts.inactive_tag_text` (`text[]`, nullable) để lưu tên Tag bị vô hiệu hóa mà tác giả nhập trong thời gian Tag tắt (`P531` ở `SC-M05-007/M2` và `SC-M05-008/M2`). | Hai lệnh `disable`/`enable` không ghi cột này, nhưng hiệu ứng hiển thị chữ thường của `P531` khi kích hoạt lại phụ thuộc cột này ở luồng soạn bài M03. |
| Phụ thuộc chờ đồng bộ **DB-CODE-MODULES** (`downstream-changes.md` §1.5) | `CD-M08`/`DB-M08` xếp `moderation_logs` ở M08, `CD-M10`/`DB-M10` xếp `admin_logs` ở M10; `ARCH-001` v0.5 §5.7.7 đặt cả hai thực thể và `AuditService` trong `common` (tầng 1). | Thiết kế theo `ARCH-001` v0.5 (`vn.ishare.common`), tránh phụ thuộc ngược từ tầng 3 `topic` sang tầng 6 `administration`. |
| Đề xuất bổ sung **ARCH-001 v0.5 §5.1 & §5.10** (điểm đảo chiều `TagPostCountQuery`) | `DD-UI-48` yêu cầu cột `Số bài` trên `SCR-M05-04` loại bài nháp (`posts.publish_state <> 'DRAFT'`), nhưng `ARCH-001` §5.2 cấm `topic` (tầng 3) import `post` (tầng 4). | Bổ sung interface đọc nhỏ `vn.ishare.topic.service.interfaces.TagPostCountQuery` với triển khai `vn.ishare.post.service.impl.TagPostCountQueryImpl` (theo đúng mẫu đảo chiều `GroupPostPolicy` và `AccountGate` của §5.1). |
| Đề xuất tinh chỉnh chữ ký **ARCH-001 v0.5 §5.10** (`TagService`) | `ARCH-001` §5.10 viết gọn `disable(actorId, tagId, reason)` nhưng yêu cầu phân biệt Mod (`moderation`) với Admin (`both`). | Truyền `CurrentUser actor` (`actor.id()`, `actor.isAdmin()`) từ `ModTagController` vào `TagService.disable/enable` để dùng ngay vai trò hiện hành đã được `RequestGateFilter` kiểm từ DB, tránh truy vấn `users` dư thừa. |
| Đề xuất giao diện đối xứng **UI `SCR-M05-04`** | Canvas bàn giao 5 artboard gồm 3 trạng thái hộp thoại cho `Vô hiệu hóa` (`disable-dialog`, `disable-busy`, `disable-error`), chưa vẽ riêng 3 artboard cho `Kích hoạt lại`. | Tái sử dụng `TagStateDialog` với `action: 'DISABLE' \| 'ENABLE'` và 3 trạng thái suy ra (`enable-dialog`, `enable-busy`, `enable-error`) cùng cơ chế khóa nút `Đóng` khi `pending = true`. |
