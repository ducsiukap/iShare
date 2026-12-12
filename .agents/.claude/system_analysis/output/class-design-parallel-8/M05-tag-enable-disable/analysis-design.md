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

> **Tên lớp và hàm thống nhất với báo cáo đồ án** (`SAD_TagManagement_*`, `SDD_TagManagement_*`) và output Gemini `class-design/M05-tag-enable-disable`: `ModTagsPage`, `TagStateDialog`, `TopicApi`, `ModTagItem`, `TagView`, `TopicWorkflowController`, `TopicWorkflowService`, `TagService.listForMod` / `findPostIdsByTagIds` / `disable` / `enable`, `PostTagRepository.findTagPostPairsByTagIdIn`, `PostQueryService.findNonDraftPostIds`, `Tag.changeStatus`.

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Ghi chú |
|---|---|---|---|
| Trước M1 (tiền điều kiện: Mod có phiên) | Trang Quản lý Tag `/mod/tags` | `TagManagementScreen` | Danh sách Tag có tìm kiếm |
| SC-M05-007 M1, E2.1, E6.1 | Hộp thoại "Vô hiệu hóa Tag" | `TagStateDialog` | Nhập lý do không bắt buộc, xác nhận |
| SC-M05-008 M1, E3.1, E7.1 | Hộp thoại "Kích hoạt lại Tag" | `TagStateDialog` (dùng lại) | Cùng cấu trúc, đổi tiêu đề và nút. Bàn giao UI chỉ có artboard cho vô hiệu hóa; dùng lại cho kích hoạt lại là **đề xuất thiết kế** |
| M2, E1.1, E2.2, E3.2, E6.2, E7.2 | Trở lại `TagManagementScreen` | `TagManagementScreen` | Dòng Tag đổi trạng thái và nút |
| SC-M05-007 E3–E5, SC-M05-008 E4–E6 | Không vào được trang, hoặc lệnh bị từ chối | Trang lỗi chung | Guest bị đưa tới đăng nhập; User hoặc vai trò cũ nhận trang không có quyền |

### 1.2 Thành phần nhập, xuất và gửi

| SC/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| Tiền điều kiện; DD-UI-48 | TagManagementScreen | ô "Tìm Tag" | `in` | Chuỗi tìm; đổi thì gọi A01 |
| FR-M05-09.01, 10.01 | TagManagementScreen | bảng: tên `#name`, Số bài, Trạng thái | `out` | Kết quả A01 + A02 |
| FR-M05-09.06, BR-M05-25 | TagManagementScreen | câu "Tên Tag không sửa được; chỉ vô hiệu hóa hoặc kích hoạt lại." | `out` | Tĩnh; không có thao tác sửa, gộp, xóa |
| BR-M05-26; DD-UI-48 | TagManagementScreen | chú thích dưới bảng | `out` | Tĩnh |
| SC-M05-007 M1 / SC-M05-008 M1 | TagManagementScreen | nút "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng | `sub` | Mở TagStateDialog với Tag và chiều thao tác |
| Tìm không khớp | TagManagementScreen | thông báo `Không có Tag nào khớp “#q”` | `out` | Khi A01 trả rỗng |
| M1 | TagStateDialog | tên Tag, số bài, câu hệ quả | `out` | Từ dòng đã chọn |
| M1, E2.1, E3.1; FR-M05-09.07, 10.06 | TagStateDialog | ô "Lý do" | `in` | Không bắt buộc; ghi vào nhật ký |
| M1→M2 | TagStateDialog | nút "Vô hiệu hóa" / "Kích hoạt lại" | `sub` | Gọi A03 hoặc A04 |
| — | TagStateDialog | nút "Hủy" | `sub` | Đóng, không gửi |
| Lỗi tải hoặc mạng | TagStateDialog | khối "Chưa vô hiệu hóa được Tag" | `out` | Khi A03/A04 thất bại không do quyền |

### 1.3 Thao tác suy ra và chủ sở hữu

| Mã và tên | Kích hoạt | Đầu vào | Kết quả | Chủ sở hữu logic |
|---|---|---|---|---|
| A01 `listTagsForModeration` | Mở trang, đổi chuỗi tìm hoặc trang | chuỗi tìm, số trang | Trang Tag (cả hai trạng thái) | Tag (trả về Tag) |
| A02 `findPostIdsByTagIds` | Cùng A01 | danh sách id Tag | Tập id bài liên kết mỗi Tag | PostTag (bảng liên kết bao phủ đầu vào) |
| A08 `findNonDraftPostIds` | Sau A02 | tập id bài | Các id bài không phải bản nháp (DD-UI-48) | Post (trạng thái đăng thuộc bài) |
| A03 `disableTag` | Xác nhận vô hiệu hóa | người làm (kèm vai trò), id Tag, lý do | Tag DISABLED hoặc giữ nguyên nếu đã DISABLED | Use case `ManageTagStatus` điều phối; bất biến chuyển trạng thái ở Tag |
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
    class TagStateDialog {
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
        +changeStatus(target)
    }
    class PostTag {
        <<entity>>
        +findPostIdsByTagIds(tagIds)
    }
    class Post {
        <<entity>>
        +publishState
        +findNonDraftPostIds(postIds)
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
    TagManagementScreen --> TagStateDialog : mở
    TagManagementScreen --> ManageTagStatus : A01
    TagStateDialog --> ManageTagStatus : A03, A04
    ManageTagStatus --> Tag : đọc, đổi trạng thái
    ManageTagStatus --> PostTag : A02
    ManageTagStatus --> Post : A08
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
| TagManagementScreen → `ModTagsPage` (`features/topic/pages/ModTagsPage.tsx`) | `SearchField` `value: string`, placeholder "Tìm Tag" | `query` | `onChange(value)` → `handleSearchChange(value)`: debounce 300 ms, đặt `?q=`, `page = 0` |
| | `DataTable<ModTagItem>` `columns`, `rows`, `footer`, `emptyState`, `loading` | `rows = tags`; `loading = isPending` | — |
| | `StatusLabel` `tone: 'success' \| 'neutral'` | `tag.status` ACTIVE → success "Hoạt động"; DISABLED → neutral "Vô hiệu hóa" | — |
| | `Button` `variant='secondary'`, nhãn theo `tag.status` | luôn hiện trên dòng | `onClick` → `handleOpenDialog(tag, action)` |
| | `Pagination` `page`, `totalPages` | `totalPages > 1` | `onChange(p)` → `?page=` |
| | `EmptyState` `title`, `description` | `tags.length === 0` | — |
| TagStateDialog → `TagStateDialog` (`features/topic/components/TagStateDialog.tsx`) | `Dialog` `open`, `title`, `onClose`, `footer` | `open = dialogTarget !== null`; tiêu đề theo `action` | `onClose` → `handleCancel()` |
| | Đoạn mô tả: `#{tag.name} ({tag.postCount} bài)` + câu hệ quả | props `tag`, `action` | — |
| | `TextArea` `label="Lý do"`, `optional`, `hint` | `reason` | `onChange` → `setReason` |
| | `InlineAlert` `tone='danger'` | `error != null` và không phải lỗi quyền | — |
| | `Button` "Hủy", `Button` chính `aria-busy` | `pending` | chính → `handleSubmit()` → `onConfirm(tag.id, action, reason)`; Hủy → `handleCancel()` |

| Chủ sở hữu | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật | Tiêu thụ |
|---|---|---|---|---|
| ModTagsPage | `query: string` | `?q=` hoặc `''` | `handleSearchChange` | `TopicApi.getModTags(query, page, size)` |
| ModTagsPage | `tags: ModTagItem[]` | kết quả `getModTags` | refetch; `onSuccess` thay `status` một dòng | `DataTable.rows` |
| ModTagsPage | `page: number`, `size: number` | `?page=` hoặc `0`; `20` | Pagination; `page` về 0 khi đổi `query` | `getModTags` |
| ModTagsPage | `dialogTarget: { tag: ModTagItem; action: 'disable' \| 'enable' } \| null` | `null` | `handleOpenDialog`; `null` khi thành công hoặc Hủy | props của TagStateDialog |
| ModTagsPage | `pending: boolean` | `false` | `true` khi `handleConfirmStateChange` gửi lệnh; `false` khi xong | `TagStateDialog.pending` |
| TagStateDialog | `reason: string` | `''` mỗi lần mở | `onChange` | `onConfirm(tag.id, action, reason)`; `TopicApi` gửi `{reason: reason.trim() \|\| null}` |
| `features/topic/api.ts` (`TopicApi`) | query key `["topic","mod-tags",{query,page,size}]` | — | `setQueryData` thay `status` dòng vừa đổi, giữ `postCount`; `invalidateQueries(["topic"])` | DataTable, danh sách Tag công khai |

### 2.3 Lớp server, phương thức và truy cập dữ liệu

| Module, package, layer | Lớp hoặc hợp đồng | Trách nhiệm |
|---|---|---|
| `common.controller` | `SecurityConfig`, `RequestGateFilter` | `/mod/**` cần MODERATOR theo **vai trò hiện tại từ DB** (A07) |
| `common.service` | `AccountGate` (cài ở `user.service.impl.AccountGateImpl`) | Phiên còn hiệu lực, trạng thái, vai trò hiện tại |
| `workflow.controller` | `TopicWorkflowController`, `ModTagItemResponse` | `GET /api/v1/mod/tags`: danh sách cần dữ liệu của `topic` và `post` |
| `workflow.service.interfaces` / `impl` | `TopicWorkflowService` / `TopicWorkflowServiceImpl`, `ModTagItemView` | Ghép trang Tag với số bài ngoài bản nháp |
| `topic.controller` | `ModTagController`, `TagStatusRequest`, `TagResponse` | `POST /api/v1/mod/tags/{tagId}/disable\|enable` |
| `topic.service.interfaces` / `impl` | `TagService` / `TagServiceImpl`, `TagView` | Liệt kê Tag, trả cặp Tag–bài, đổi trạng thái và ghi nhật ký trong một giao dịch |
| `topic.repository` | `TagRepository`, `PostTagRepository` | Truy vấn Tag có khóa; đọc cặp Tag–bài **chỉ trên bảng `post_tags`** |
| `topic.entity` | `Tag`, `TagStatus`, `PostTag` | Bất biến chuyển trạng thái |
| `post.service.interfaces` | `PostQueryService` | `findNonDraftPostIds`: lọc bản nháp trên bảng `posts` của chính `post` |
| `common.service.interfaces` / `impl` | `AuditService` / `AuditServiceImpl`, `ModerationEntry`, `AdminEntry` | Ghi `moderation_logs`, `admin_logs` cùng giao dịch |
| `common.repository`, `common.entity` | `ModerationLogRepository`, `AdminLogRepository`, `ModerationLog`, `AdminLog` | Lưu nhật ký |

| Thao tác | Lớp khai báo và phương thức | Đầu vào có kiểu | Trả về | Mục đích, lỗi, ghi |
|---|---|---|---|---|
| A01 + A02 + A08 | `TopicWorkflowController.listTags` → `TopicWorkflowService.listModTags` | `String query` (null được), `int page`, `int size` → `Pageable` | `PageResponse<ModTagItemResponse>` / `Page<ModTagItemView>` | Đọc. `400 VALIDATION_FAILED` khi `page < 0` hoặc `size` ngoài 1..100 |
| A01 | `TagService.listForMod` → `TagRepository.searchForMod` | `String query`, `Pageable` | `Page<TagView>` / `Page<Tag>` | `@Transactional(readOnly = true)`; JPQL `where (:q is null or t.name like concat('%', :q, '%')) order by t.name` |
| A02 | `TagService.findPostIdsByTagIds` → `PostTagRepository.findTagPostPairsByTagIdIn` | `Collection<Long> tagIds` | `Map<Long, Set<Long>>` / `List<TagPostPair>` | JPQL chỉ trên `PostTag` |
| A08 | `PostQueryService.findNonDraftPostIds` | `Collection<Long> postIds` | `Set<Long>` | `publish_state <> DRAFT`; phương thức mới (AC-M05-05) |
| A03 | `TagService.disable` | `CurrentUser actor`, `long tagId`, `String reason` | `TagView` | 404 `NOT_FOUND` khi không có Tag. Ghi `tags.status`, log |
| A04 | `TagService.enable` | như A03 | `TagView` | như A03 |
| A03/A04 | `TagRepository.findByIdForUpdate` | `Long tagId` | `Optional<Tag>` | `@Lock(PESSIMISTIC_WRITE)` — `SELECT … FOR UPDATE` |
| A03/A04 | `Tag.changeStatus` | `TagStatus target` | `boolean changed` | Chỉ đổi khi trạng thái khác đích |
| A05 | `AuditService.moderation` | `ModerationEntry` | `void` | Insert `moderation_logs` |
| A05 + A06 | `AuditService.both` | `ModerationEntry`, `AdminEntry` | `void` | Insert cả hai bảng khi `actor.isAdmin()` |
| A07 | `AccountGate.check` | `userId`, `sessionId`, `path` | `GateResult` | 401 `UNAUTHENTICATED` khi phiên hết hiệu lực; 403 `FORBIDDEN` khi vai trò hiện tại không đủ |

Danh sách đi qua `workflow` vì cần cả `topic` (Tag, cặp Tag–bài) và `post` (trạng thái bài); theo ARCH §5.2, `topic` không gọi ngược `post` và repository chỉ truy vấn bảng của module mình. Hai lệnh đổi trạng thái không cần `workflow`: chỉ ghi `topic` và `common` (gọi xuống), không có hiệu ứng sau commit. Chữ ký nhận `CurrentUser actor` là **đề xuất**, tinh chỉnh từ `disable(actorId, tagId, reason)` của ARCH §5.10 để service biết khi nào ghi cả nhật ký Admin mà không đọc lại vai trò.

### 2.4 Entity và sơ đồ lớp

| Entity | Trường và phương thức dùng | Nguồn DB/CD |
|---|---|---|
| `Tag` | `id: Long`, `name: String` (không có setter, FR-M05-09.06), `status: TagStatus`, `createdAt: Instant`; `changeStatus(target: TagStatus): boolean`, `isActive(): boolean` | DB-M05 `tags` |
| `TagStatus` | `ACTIVE`, `DISABLED` | DB-M05 |
| `PostTag` | `id`, `tag: Tag` (`@ManyToOne`), `post: Post` (`@ManyToOne`, association xuyên module chỉ để map FK — ARCH §5.4) | DB-M05 `post_tags` |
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
