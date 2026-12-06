<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh. Định danh kỹ thuật viết bằng tiếng Anh. -->

# Vô hiệu hóa và kích hoạt lại Tag (M05) — kết quả phân tích và thiết kế tĩnh

**Luồng đã xác nhận:** một hành trình, hai lệnh. Mod hoặc Admin mở trang Quản lý Tag, tìm Tag, rồi vô hiệu hóa một Tag đang hoạt động hoặc kích hoạt lại một Tag đã vô hiệu hóa. Hai lệnh dùng chung màn hình, hộp thoại, controller, service, entity và bảng ghi; chỉ khác chiều chuyển trạng thái, endpoint và loại nhật ký, nên không tách biến thể ([brief chạy lại](../03-rerun-brief.md) mục 3).

| Nguồn | Phiên bản | Trạng thái | Phần dùng |
|---|---|---|---|
| [FR-M05](../../../../../../docs/specs/fr/FR-M05.md) | 1.7 | Đã chốt | FR-M05-09.01–.07, FR-M05-10.01–.06, BR-M05-25/26/27; FR-M08-16.02, FR-M10-14.01–.03/.09 (dẫn từ SC) |
| [SC-M05](../../../../../../docs/specs/scenarios/M05/SC-M05.md) | scenarios v1.5 | Đang soạn | SC-M05-007 (M1–M2, E1–E6), SC-M05-008 (M1–M2, E1–E7) |
| [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md) | v0.5 | Chờ duyệt triển khai | §5.7.3 cổng chặn, §5.7.7 nhật ký, §5.10 `topic`, §6.4–6.5, §7.5 `topic` |
| [Thay đổi DB/CD chưa áp](../../architecture/review-v0.5/downstream-changes.md) | 2026-12-05 | Chờ duyệt | `moderation_logs.reason` cho phép null |
| DB-M05, DB-SYS (`.../data-model/db/`) | 1.0 | Đã chốt | `tags`, `post_tags`, `moderation_logs`, `admin_logs` |
| Bàn giao UI: [screen-inventory](../../../../../../docs/specs/design/screen-inventory.md), [routes](../../../../../../docs/specs/design/handoff/routes.md), [UI-KIT](../../../../../../docs/specs/design/handoff/UI-KIT.md) 1.2, [DESIGN](../../../../../../docs/specs/design/DESIGN.md) DD-UI-48, artboard `SCR-M05-04--{default,no-result,disable-dialog,disable-busy,disable-error}` | 2026-12-05 | Bản bàn giao hiện hành | SCR-M05-04 `/mod/tags` |

Tài liệu liên quan: [đặc tả triển khai](detail.md) · [báo cáo](report.md). Mọi đầu ra là bản nháp vì SC đang soạn và ARCH chờ duyệt.

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Ghi chú |
|---|---|---|---|
| Trước M1 (tiền điều kiện: Mod có phiên) | Trang Quản lý Tag `/mod/tags` | `TagManagementScreen` | Danh sách Tag có tìm kiếm |
| SC-M05-007 M1, E2.1, E6.1 | Hộp thoại "Vô hiệu hóa Tag" | `TagStatusDialog` | Nhập lý do không bắt buộc, xác nhận |
| SC-M05-008 M1, E3.1, E7.1 | Hộp thoại "Kích hoạt lại Tag" | `TagStatusDialog` (dùng lại) | Cùng cấu trúc, đổi tiêu đề và nút. Bàn giao UI chỉ có artboard cho vô hiệu hóa; dùng lại cho kích hoạt lại là **đề xuất thiết kế** |
| M2, E1.1, E2.2, E3.2, E6.2, E7.2 | Trở lại `TagManagementScreen` | `TagManagementScreen` | Dòng Tag đổi trạng thái và nút |
| SC-M05-007 E3–E5, SC-M05-008 E4–E6 | Không vào được trang, hoặc lệnh bị từ chối | Trang lỗi chung | Guest bị đưa tới đăng nhập; User hoặc vai trò cũ nhận trang không có quyền |

### 1.2 Thành phần nhập, xuất và gửi

| SC/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| Tiền điều kiện; DD-UI-48 | TagManagementScreen | ô "Tìm Tag" | `in` | Chuỗi tìm; đổi thì gọi A01 |
| FR-M05-09.01, 10.01 | TagManagementScreen | bảng: tên `#name`, Số bài, Trạng thái | `out` | Kết quả A01 + A02 |
| FR-M05-09.06, BR-M05-25 | TagManagementScreen | câu "Tên Tag không sửa được; chỉ vô hiệu hóa hoặc kích hoạt lại." | `out` | Tĩnh; không có thao tác sửa, gộp, xóa |
| BR-M05-26; DD-UI-48 | TagManagementScreen | chú thích dưới bảng | `out` | Tĩnh |
| SC-M05-007 M1 / SC-M05-008 M1 | TagManagementScreen | nút "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng | `sub` | Mở TagStatusDialog với Tag và chiều thao tác |
| Tìm không khớp | TagManagementScreen | thông báo `Không có Tag nào khớp “#q”` | `out` | Khi A01 trả rỗng |
| M1 | TagStatusDialog | tên Tag, số bài, câu hệ quả | `out` | Từ dòng đã chọn |
| M1, E2.1, E3.1; FR-M05-09.07, 10.06 | TagStatusDialog | ô "Lý do" | `in` | Không bắt buộc; ghi vào nhật ký |
| M1→M2 | TagStatusDialog | nút "Vô hiệu hóa" / "Kích hoạt lại" | `sub` | Gọi A03 hoặc A04 |
| — | TagStatusDialog | nút "Hủy" | `sub` | Đóng, không gửi |
| Lỗi tải hoặc mạng | TagStatusDialog | khối "Chưa vô hiệu hóa được Tag" | `out` | Khi A03/A04 thất bại không do quyền |

### 1.3 Thao tác suy ra và chủ sở hữu

| Mã và tên | Kích hoạt | Đầu vào | Kết quả | Chủ sở hữu logic |
|---|---|---|---|---|
| A01 `listTagsForModeration` | Mở trang, đổi chuỗi tìm hoặc trang | chuỗi tìm, số trang | Trang Tag (cả hai trạng thái) | Tag (trả về Tag) |
| A02 `countLinkedPosts` | Cùng A01, sau lệnh | danh sách id Tag | Số bài đang liên kết mỗi Tag | PostTag (bảng liên kết bao phủ đầu vào) |
| A03 `disableTag` | Xác nhận vô hiệu hóa | người làm, vai trò, id Tag, lý do | Tag DISABLED hoặc giữ nguyên nếu đã DISABLED | Use case `ManageTagStatus` điều phối; bất biến chuyển trạng thái ở Tag |
| A04 `enableTag` | Xác nhận kích hoạt lại | như A03 | Tag ACTIVE hoặc giữ nguyên | Như A03 |
| A05 `recordModerationLog` | Trong A03/A04 khi trạng thái đổi | người làm, loại, Tag, lý do | Một dòng nhật ký kiểm duyệt | ModerationLog |
| A06 `recordAdminLog` | Trong A03/A04 khi người làm là Admin | như A05 | Một dòng nhật ký Admin | AdminLog |
| A07 `checkModeratorRole` | Mọi lệnh | phiên, vai trò hiện tại | cho đi tiếp hoặc từ chối | Cổng chặn dùng chung (ARCH §5.7.3) |

### 1.4 Sơ đồ lớp logic

```mermaid
classDiagram
    class TagManagementScreen {
        <<boundary>>
        +searchText
        +tagRows
        +openStatusDialog(tag, action)
    }
    class TagStatusDialog {
        <<boundary>>
        +reason
        +confirm()
        +cancel()
    }
    class ManageTagStatus {
        <<control>>
        +listTagsForModeration(query, page)
        +disableTag(actor, tagId, reason)
        +enableTag(actor, tagId, reason)
    }
    class Tag {
        <<entity>>
        +name
        +status
        +disable()
        +enable()
    }
    class PostTag {
        <<entity>>
        +countLinkedPosts(tagIds)
    }
    class ModerationLog {
        <<entity>>
        +actionType
        +reason
    }
    class AdminLog {
        <<entity>>
        +actionType
        +reason
    }
    TagManagementScreen --> TagStatusDialog : mở
    TagManagementScreen --> ManageTagStatus : A01
    TagStatusDialog --> ManageTagStatus : A03, A04
    ManageTagStatus --> Tag : đọc, đổi trạng thái
    ManageTagStatus --> PostTag : A02
    ManageTagStatus --> ModerationLog : A05
    ManageTagStatus --> AdminLog : A06
    Tag "1" -- "0..*" PostTag
    Tag "1" -- "0..*" ModerationLog
    Tag "1" -- "0..*" AdminLog
```
![Sơ đồ lớp logic](diagrams/analysis-classes.svg)

`Tag – AdminLog` là quan hệ cần thêm ở DB (xem mục 2.4, phụ thuộc D2).

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

**SCR-M05-04 Quản lý Tag** — route `/mod/tags`, guard Mod/Admin, khung `AdminShell` + `PageLayout --admin` ([routes.md](../../../../../../docs/specs/design/handoff/routes.md)). Quyết định DD-UI-48: cột Số bài là số bài viết đang liên kết Tag, không tính bản nháp, giữ cả khi Tag bị vô hiệu hóa.

| Vùng | Nội dung | Điều kiện hiện |
|---|---|---|
| Tiêu đề | "Quản lý Tag" và câu "Tên Tag không sửa được; chỉ vô hiệu hóa hoặc kích hoạt lại." | Luôn |
| Tìm | `SearchField` "Tìm Tag" | Luôn |
| Bảng "Danh sách Tag" | Cột Tag (`#name`), Số bài, Trạng thái (`StatusLabel` "Hoạt động" / "Vô hiệu hóa"), cột thao tác (nút "Vô hiệu hóa" khi ACTIVE, "Kích hoạt lại" khi DISABLED) | Khi có kết quả |
| Phân trang | `Pagination` ở chân bảng | Chỉ khi `totalPages > 1` (đề xuất; artboard 6 dòng không có) |
| Chú thích | Câu giải thích Số bài và hệ quả vô hiệu hóa | Khi có bảng |
| Rỗng | `EmptyState` `Không có Tag nào khớp “#q”` · "Bạn kiểm tra lại chính tả hoặc tìm bằng từ ngắn hơn." | Kết quả rỗng |

| Trạng thái artboard | Sự kiện vào | Thay đổi | Ra |
|---|---|---|---|
| `default` | Mở trang, tải xong | Bảng | Bấm nút dòng → `disable-dialog` |
| `no-result` | Tìm không khớp | EmptyState thay bảng | Sửa chuỗi tìm |
| `disable-dialog` | Bấm "Vô hiệu hóa" | Dialog: `#name (n bài)`, câu hệ quả, TextArea "Lý do" (gợi ý "Không bắt buộc; ghi vào nhật ký kiểm duyệt."), nút "Hủy", "Vô hiệu hóa" | Xác nhận → `disable-busy`; Hủy → `default` |
| `disable-busy` | Đã gửi lệnh | Nút chính "Đang vô hiệu hóa…", `aria-busy`, khóa nút | 200 → đóng, dòng đổi trạng thái; lỗi → `disable-error` |
| `disable-error` | Lệnh thất bại không do quyền | `InlineAlert` danger "Chưa vô hiệu hóa được Tag" · "Kiểm tra kết nối rồi thử lại.", giữ lý do | Bấm lại → `disable-busy`; Hủy → `default` |
| `enable-dialog`, `enable-busy`, `enable-error` (**đề xuất**) | Bấm "Kích hoạt lại" | Cùng cấu trúc: tiêu đề "Kích hoạt lại Tag", câu hệ quả "Tag hiện lại trên bài, trong gợi ý và danh sách Tag; chữ đã nhập lúc Tag bị vô hiệu hóa không tự thành Tag.", nút "Kích hoạt lại" / "Đang kích hoạt lại…", lỗi "Chưa kích hoạt lại được Tag" | Như trên |

**Lệch giữa nguồn hiện hành.** Artboard `disable-dialog` lấy `#abc` làm ví dụ trong khi bảng cùng artboard đang ghi `#abc` là "Vô hiệu hóa". Thiết kế dùng Tag đang hoạt động làm ví dụ (SC-M05-007: abc hoạt động ở M1); ghi vào [arch-conflicts](../arch-conflicts.md) mục UI.

### 2.2 Lớp client cụ thể và thuộc tính

| Lớp biên → trang/thành phần | Thành phần hiển thị, kiểu | Ràng buộc dữ liệu và điều kiện | Sự kiện, callback, đích |
|---|---|---|---|
| TagManagementScreen → `ModTagsPage` (`features/topic/pages/ModTagsPage.tsx`) | `SearchField` `value: string`, placeholder "Tìm Tag" | `query` | `onSubmit(q)` → đặt `?q=`, `page=0` |
| | `DataTable<ModTagRow>` `columns`, `rows`, `footer`, `emptyState`, `loading` | `data.items`; `loading = isPending` | — |
| | `StatusLabel` `tone: 'success' \| 'neutral'` | `row.status` ACTIVE → success "Hoạt động"; DISABLED → neutral "Vô hiệu hóa" | — |
| | `Button` `variant='secondary'`, nhãn theo `row.status` | luôn hiện trên dòng | `onClick` → `setPendingAction({tag: row, action})` |
| | `Pagination` `page`, `totalPages` | `totalPages > 1` | `onChange(p)` → `?page=` |
| | `EmptyState` `title`, `description` | `items.length === 0` | — |
| TagStatusDialog → `TagStatusDialog` (`features/topic/components/TagStatusDialog.tsx`) | `Dialog` `open`, `title`, `onClose`, `footer` | `open = pendingAction !== null`; tiêu đề theo `action` | `onClose` → `onCancel()` |
| | Đoạn mô tả: `#{tag.name} ({tag.postCount} bài)` + câu hệ quả | props `tag`, `action` | — |
| | `TextArea` `label="Lý do"`, `optional`, `hint` | `reason` | `onChange` → `setReason` |
| | `InlineAlert` `tone='danger'` | `error != null` và không phải lỗi quyền | — |
| | `Button` "Hủy", `Button` chính `aria-busy` | `busy = mutation.isPending` | chính → `onConfirm(reason)`; Hủy → `onCancel()` |

| Chủ sở hữu | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật | Tiêu thụ |
|---|---|---|---|---|
| ModTagsPage | `query: string` | `?q=` hoặc `''` | `onSubmit` của SearchField | `useModTags({query, page})` |
| ModTagsPage | `page: number` | `?page=` hoặc `0` | Pagination; về 0 khi đổi `query` | `useModTags` |
| ModTagsPage | `pendingAction: { tag: ModTagRow; action: 'disable' \| 'enable' } \| null` | `null` | nút dòng; `null` khi thành công hoặc Hủy | props của TagStatusDialog |
| ModTagsPage | `statusMutation: UseMutationResult<ModTagRow, ApiError, TagStatusVariables>` | `useTagStatusMutation()` | — | `busy`, `error` của dialog |
| TagStatusDialog | `reason: string` | `''` mỗi lần mở | `onChange` | `{reason: reason.trim() \|\| null}` |
| `features/topic/api.ts` | query key `["topic","modTags",{query,page}]` | — | `setQueryData` dòng vừa đổi; `invalidateQueries(["topic"])` | DataTable, danh sách Tag công khai |

### 2.3 Lớp server, phương thức và truy cập dữ liệu

| Module, package, layer | Lớp hoặc hợp đồng | Trách nhiệm |
|---|---|---|
| `common.controller` | `SecurityConfig`, `RequestGateFilter` | `/mod/**` cần MODERATOR theo **vai trò hiện tại từ DB** (A07) |
| `common.service` | `AccountGate` (cài ở `user.service.impl.AccountGateImpl`) | Phiên còn hiệu lực, trạng thái, vai trò hiện tại |
| `topic.controller` | `ModTagController`, `TagStatusRequest`, `ModTagResponse` | HTTP `/api/v1/mod/tags` |
| `topic.service.interfaces` / `impl` | `TagService` / `TagServiceImpl` | Liệt kê, đổi trạng thái, ghi nhật ký trong một giao dịch |
| `topic.service` | `TagNames` | Chuẩn hóa chuỗi tìm (bỏ "#", chữ thường) |
| `topic.repository` | `TagRepository`, `PostTagRepository` | Truy vấn Tag có khóa; đếm bài liên kết |
| `topic.entity` | `Tag`, `TagStatus`, `PostTag` | Bất biến chuyển trạng thái |
| `topic` (gốc) | `TagView` | Record kết quả trả cho controller |
| `common.service.interfaces` / `impl` | `AuditService` / `AuditServiceImpl`, `ModerationEntry`, `AdminEntry` | Ghi `moderation_logs`, `admin_logs` cùng giao dịch |
| `common.repository`, `common.entity` | `ModerationLogRepository`, `AdminLogRepository`, `ModerationLog`, `AdminLog` | Lưu nhật ký |
| `post.entity` (chỉ đọc, X1) | `Post`, `PublishState` | Lọc bản nháp khi đếm bài |

| Thao tác | Lớp khai báo và phương thức | Đầu vào có kiểu | Trả về | Mục đích, lỗi, ghi |
|---|---|---|---|---|
| A01 + A02 | `TagService.listForModeration` | `String query` (null được), `int page`, `int size` | `PageResponse<TagView>` | Đọc. Không ghi |
| A01 | `TagRepository.searchForModeration` | `String normalizedQuery`, `Pageable` | `Page<Tag>` | JPQL `where (:q is null or t.name like concat('%', :q, '%')) order by t.name` |
| A02 | `PostTagRepository.countLinkedPosts` | `Collection<Long> tagIds` | `List<TagPostCount>` (projection `tagId`, `count`) | JPQL join `Post` với `publishState <> DRAFT`, `group by` |
| A03 | `TagService.disable` | `long actorId`, `UserRole actorRole`, `long tagId`, `String reason` | `TagView` | 404 `NOT_FOUND` khi không có Tag. Ghi `tags.status`, log |
| A04 | `TagService.enable` | như A03 | `TagView` | như A03 |
| A03/A04 | `TagRepository.findByIdForUpdate` | `long id` | `Optional<Tag>` | `@Lock(PESSIMISTIC_WRITE)` — `SELECT … FOR UPDATE` |
| A03/A04 | `Tag.disable()` / `Tag.enable()` | — | `boolean changed` | Chỉ đổi khi trạng thái khác đích |
| A05 | `AuditService.moderation` | `ModerationEntry` | `void` | Insert `moderation_logs` |
| A05 + A06 | `AuditService.both` | `ModerationEntry`, `AdminEntry` | `void` | Insert cả hai bảng khi người làm là ADMIN |
| A07 | `AccountGate.check` | `userId`, `sessionId`, `path` | `GateResult` | 401 `UNAUTHENTICATED` khi phiên hết hiệu lực; 403 `FORBIDDEN` khi vai trò hiện tại không đủ |

Không cần `workflow`: lệnh chỉ ghi `topic` và `common` (gọi xuống), không có hiệu ứng sau commit. Chữ ký có `actorRole` là **đề xuất**, tinh chỉnh từ `disable(actorId, tagId, reason)` của ARCH §5.10 để service biết khi nào ghi cả nhật ký Admin mà không đọc lại vai trò (vai trò đã lấy từ cổng chặn).

### 2.4 Entity và sơ đồ lớp

| Entity | Trường và phương thức dùng | Nguồn DB/CD |
|---|---|---|
| `Tag` | `id: Long`, `name: String` (không có setter, FR-M05-09.06), `status: TagStatus`, `createdAt: Instant`; `disable(): boolean`, `enable(): boolean`, `isActive(): boolean` | DB-M05 `tags` |
| `TagStatus` | `ACTIVE`, `DISABLED` | DB-M05 |
| `PostTag` | `id`, `tag: Tag` (`@ManyToOne`), `postId: Long` | DB-M05 `post_tags` |
| `ModerationLog` | `actionType = DISABLE_TAG \| ENABLE_TAG`, `reason: String` (null được — **phụ thuộc D1**), `tagId`, `actorId`, `isByAi = false`, `createdAt` | DB-M08 `moderation_logs` |
| `AdminLog` | `actionType = DISABLE_TAG \| ENABLE_TAG`, `reason`, `actorId`, `tagId` (**phụ thuộc D2**), `isBySystem = false`, `createdAt` | DB-M10 `admin_logs` |

**Phụ thuộc chờ cập nhật DB.**

| Mã | Nội dung | Ảnh hưởng | Trạng thái |
|---|---|---|---|
| D1 | `moderation_logs.reason` cho phép null (lý do tùy chọn, FR-M05-09.07, 10.06) | Ghi log khi lý do trống (SC-M05-007 E2, SC-M05-008 E3) | Đã có trong `downstream-changes.md` |
| D2 | `admin_logs` chưa có `tag_id` nên dòng nhật ký Admin không trỏ được tới Tag (FR-M10-14.02) | Admin vô hiệu hóa/kích hoạt (SC-M05-007 E6, SC-M05-008 E7) | **Mới**, ghi ở [arch-conflicts](../arch-conflicts.md) AC-M05-01 |

**Giả định (SC không có mã GAP; dùng mã cục bộ).**

| Mã | Giả định | Căn cứ |
|---|---|---|
| G1 | Lệnh lặp (Tag đã ở trạng thái đích) trả 200 với trạng thái hiện tại, **không ghi nhật ký** vì không có thao tác nào xảy ra | FR-M05-09.05, 10.05; SC-M05-007 E1.1, SC-M05-008 E1.1 ghi "nguồn chưa quy định" |
| G2 | Lý do: cắt khoảng trắng, chuỗi rỗng thành null, không giới hạn độ dài | FR-M05-09.07, 10.06; quyết định không đặt giới hạn mà FR không có |
| G3 | Danh sách xếp theo tên A–Z, 20 dòng mỗi trang, gồm cả hai trạng thái; tìm khớp một phần trên tên đã chuẩn hóa | FR không quy định; ARCH §6.4 |
| G4 | Hai Mod thao tác cùng lúc: khóa dòng Tag, lệnh sau rơi vào G1 | Implementation |
| G5 | Kích hoạt lại không tính lại Trending; kỳ tính kế tiếp của `TrendingJob` chỉ xếp hạng Tag có điểm > 0 | SC-M05-008 E2.1 |

Sơ đồ lớp client và server nằm trong [đặc tả triển khai](detail.md#sơ-đồ-lớp).
