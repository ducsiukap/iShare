<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.1. M05 — Vô hiệu hóa và kích hoạt lại Tag

- **Tác nhân:** `ACT-003` (Mod / Admin — quyền điều phối chung) và `ACT-007` (Admin kế thừa `ACT-003`, ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị từ chối ở cả guard giao diện và cổng chặn API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở màn hình **Quản lý Tag** (`SCR-M05-04`, `/mod/tags`), tìm Tag cần xử lý rồi thực hiện một trong hai lệnh đối xứng trên cùng luồng: **Vô hiệu hóa** Tag đang `ACTIVE` (`SC-M05-007`, `UC-M05-009`, `FR-M05-09`) hoặc **Kích hoạt lại** Tag đang `DISABLED` (`SC-M05-008`, `UC-M05-010`, `FR-M05-10`), kèm lý do tùy chọn.
- **Kết quả nghiệp vụ:** Trạng thái `Tag.status` chuyển đổi nguyên tử cùng bản ghi nhật ký kiểm duyệt (`ModerationLog`) và nhật ký Admin (`AdminLog` nếu actor là Admin); tên Tag không đổi và Tag không bị xóa (`BR-M05-25`); mọi liên kết bài viết–Tag (`post_tags`) được giữ nguyên (`FR-M05-09.03`, `FR-M05-10.02`); văn bản nhập trùng tên Tag lúc vô hiệu hóa không tự chuyển thành Tag khi kích hoạt lại (`FR-M05-10.03`); điểm Trending giữ theo kỳ tính gần nhất và điều kiện điểm dương (`NOTE-M05-02`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M05 v1.7](../../../../../../docs/specs/fr/FR-M05.md), đặc tả use case [US-M05 (Chờ duyệt)](../../../../../../docs/specs/us/US-M05.md), kịch bản [SC-M05 (Đang soạn)](../../../../../../docs/specs/scenarios/M05/SC-M05.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.1.2. Biểu đồ lớp

Bảng kiểm kê đầy đủ thành phần màn hình, thuộc tính hiển thị/ẩn và ánh xạ thao tác nằm trong [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh); hợp đồng payload JSON, mã lỗi và ma trận kiểm chứng nằm trong [`detail.md`](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế).

#### Phía client

Luồng client gồm trang quản trị `ModTagsPage` (bọc bởi `RequireAuth(role="MODERATOR")` và `ConsoleLayout`) cùng hộp thoại dùng chung `TagStateDialog` cho cả hai lệnh vô hiệu hóa và kích hoạt lại. `ModTagsPage` quản lý từ khóa tìm kiếm (có debounce), chỉ số trang, mục tiêu đang mở hộp thoại (`dialogTarget`) và cập nhật cục bộ đúng dòng trong cache React Query sau khi nhận `TagView` (giữ nguyên `postCount`). `TagStateDialog` quản lý `reason` cục bộ, khóa thao tác khi `pending = true` và giữ nguyên lý do cùng `InlineAlert` khi gặp lỗi tại chỗ. Mọi lời gọi HTTP đi qua `TopicApi` và cửa chung `SharedApi.apiFetch` (tự làm mới token một lần qua `SharedAuth.refreshOnce()` khi gặp `401 TOKEN_EXPIRED` và đẩy mã lỗi toàn cục sang `AppGate`).

[![Biểu đồ lớp phía client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-classes.svg)](diagrams/M05-tag-client-classes.svg)

#### Phía server

Phía server hợp nhất đầy đủ các tầng theo `ARCH-001` v0.5:

- **Cổng bảo mật và lỗi (`vn.ishare.common.controller`):** `RequestGateFilter` kiểm bảo trì, kiểm phiên `sid` và nạp vai trò hiện hành từ DB thông qua `AccountGate` (`AccountGateImpl` ở `user`), bảo đảm giáng vai trò hoặc thu hồi phiên có hiệu lực ngay ở request kế tiếp (`SC-M05-007/E3`, `SC-M05-008/E4`); `ApiExceptionHandler` chuẩn hóa mọi lỗi về `application/problem+json`.
- **Tầng API và nghiệp vụ (`vn.ishare.topic`):** `ModTagController` công bố `GET /api/v1/mod/tags`, `POST /api/v1/mod/tags/{tagId}/disable` và `POST /api/v1/mod/tags/{tagId}/enable`. `TagServiceImpl` điều phối đọc danh sách (`@Transactional(readOnly = true)`) và đổi trạng thái (`@Transactional`): khóa bi quan dòng Tag qua `TagRepository.findByIdForUpdate`, gọi hàm miền `Tag.changeStatus(targetStatus)` và gọi `AuditService` khi trạng thái thực sự thay đổi.
- **Tầng truy xuất đếm bài đảo chiều (`topic` → `post`):** Để đáp ứng `DD-UI-48` (cột `Số bài` loại bản nháp `DRAFT`) mà không vi phạm ranh giới tầng 3 `topic` cấm import tầng 4 `post` (`ARCH-001` §5.2), `topic` khai báo interface đọc nhỏ `TagPostCountQuery` và `post` triển khai `TagPostCountQueryImpl` đọc gộp theo lô `PostTag` + `Post`.
- **Tầng nhật ký bất biến (`vn.ishare.common`):** `AuditServiceImpl` ghi `ModerationLog` (`moderation`) cho Mod hoặc ghi đồng thời cả `ModerationLog` và `AdminLog` (`both`) cho Admin trong cùng giao dịch của `TagServiceImpl`; nếu một lệnh ghi log thất bại, toàn bộ giao dịch rollback kể cả thay đổi trên `Tag`.

[![Biểu đồ lớp phía server hợp nhất — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-server-classes.svg)](diagrams/M05-tag-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** `Tag` không hỗ trợ đổi tên, gộp hay xóa (`BR-M05-25`); `changeStatus` chỉ đổi `status` giữa `ACTIVE` và `DISABLED` và giữ nguyên `post_tags`. Lệnh lặp cùng trạng thái (`FR-M05-09.05`, `FR-M05-10.05`) trả `200 OK` giữ nguyên trạng thái và không ghi log trùng lặp (giả định theo `NOTE-M05-05`).
- **Đề xuất thiết kế đã ghi nhận:** bổ sung điểm đảo chiều `TagPostCountQuery` (`topic` / `post`) cho `DD-UI-48`; truyền `CurrentUser actor` vào `TagService.disable/enable` để dùng vai trò DB đã kiểm từ gate; tái sử dụng `TagStateDialog` với 3 trạng thái suy ra (`enable-dialog`, `enable-busy`, `enable-error`) cho lệnh đối xứng `Kích hoạt lại`.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DB-M08` / `CD-M08` cần cập nhật cột `moderation_logs.reason` sang cho phép `NULL` (`downstream-changes.md` §1.4) và `DB-CODE-MODULES` cần đồng bộ bảng nhật ký thuộc `common` (§1.5).

### 5.1.3. Biểu đồ tuần tự

Các sơ đồ dưới đây tái sử dụng trực tiếp nguồn chuẩn từ [`detail.md`](detail.md#biểu-đồ-tuần-tự). Tham số có kiểu, ánh xạ trường và bảng kiểm chứng từng nhánh `SC-M05-007` (`M1–M2`, `E1–E6`) và `SC-M05-008` (`M1–M2`, `E1–E7`) được đặc tả tại [`detail.md`](detail.md#trình-tự-thực-thi-theo-thứ-tự-lời-gọi).

#### Phía client

Bao quát trọn hành trình trên `SCR-M05-04`: nạp và tìm danh sách Tag (`default` / `no-result`), mở `TagStateDialog` cho cả hai lệnh `Vô hiệu hóa` (`SC-M05-007/M1`, `E2`, `E6`) và `Kích hoạt lại` (`SC-M05-008/M1`, `E3`, `E7`), tự động làm mới token khi `401 TOKEN_EXPIRED`, cập nhật cục bộ đúng dòng khi `200 OK`, cũng như các nhánh từ chối quyền (`401`/`403`), thiếu Tag (`404`) và lỗi tại chỗ giữ nguyên lý do (`400`/`500`/`NETWORK_ERROR`).

[![Biểu đồ tuần tự phía client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-sequence.svg)](diagrams/M05-tag-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModTagsPage` — `Mở /mod/tags (hoặc nhập ô Tìm Tag / chuyển trang)`
2. `ModTagsPage` → `TopicApi` — `useModTags(query, page, size) -> getModTags(filter, page, size)`
3. `TopicApi` → `SharedApi.apiFetch` — `apiFetch('/mod/tags', GET, query, page, size)`
4. `SharedApi.apiFetch` → `SharedAuth` — `getToken()`
5. `SharedAuth` → `SharedApi.apiFetch` — `accessToken`
6. `SharedApi.apiFetch` → `Server` — `GET /api/v1/mod/tags?query=&page=&size=`
7. `Server` → `SharedApi.apiFetch` — `200 PageResponse(ModTagItemResponse)` · Nhánh `200 OK (items không rỗng)`
8. `SharedApi.apiFetch` → `TopicApi` — `PagedResult(ModTagItem)`
9. `TopicApi` → `ModTagsPage` — `data(items, totalPages)`
   - Ngữ cảnh: `Render DataTable (#name, postCount, StatusLabel, nút hành động)`
10. `Server` → `SharedApi.apiFetch` — `200 PageResponse(items=[])` · Nhánh `200 OK (items rỗng theo từ khóa)`
11. `SharedApi.apiFetch` → `TopicApi` — `PagedResult(empty)`
12. `TopicApi` → `ModTagsPage` — `empty data`
   - Ngữ cảnh: `Render EmptyState (SCR-M05-04--no-result)`
13. `Server` → `SharedApi.apiFetch` — `401/403 problem+json` · Nhánh `401 UNAUTHENTICATED hoặc 403 FORBIDDEN`
14. `SharedApi.apiFetch` → `AppGate` — `emitGlobal(ApiError)`
   - Ngữ cảnh: `401 về /login?next=/mod/tags, 403 hiện ErrorPage`
15. `Mod/Admin` → `ModTagsPage` — `Bấm Vô hiệu hóa (dòng ACTIVE) hoặc Kích hoạt lại (dòng DISABLED)`
16. `ModTagsPage` → `ModTagsPage` — `handleOpenDialog(row, action) -> setDialogTarget({ tag, action })`
17. `ModTagsPage` → `TagStateDialog` — `render(target, pending=false, error=null)`
18. `Mod/Admin` → `TagStateDialog` — `Nhập Lý do (tùy chọn) hoặc để trống`
   - Ngữ cảnh: `Hiển thị #name, postCount bài, TextArea Lý do rỗng`
19. `Mod/Admin` → `TagStateDialog` — `Click Hủy / Đóng` · Nhánh `Actor bấm Hủy hoặc Đóng trước khi gửi`
20. `TagStateDialog` → `ModTagsPage` — `onClose()`
21. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null)`
22. `Mod/Admin` → `TagStateDialog` — `Click confirmButton` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)`
23. `TagStateDialog` → `ModTagsPage` — `onConfirm(tag.id, action, reason)`
24. `ModTagsPage` → `ModTagsPage` — `clearSubmitError(), mutate({ tagId, reason })`
25. `ModTagsPage` → `TopicApi` — `disableTag(tagId, reason?) hoặc enableTag(tagId, reason?)`
   - Ngữ cảnh: `pending=true, khóa Hủy/Đóng/TextArea, confirm aria-busy`
26. `TopicApi` → `SharedApi.apiFetch` — `apiFetch('/mod/tags/' + tagId + '/disable|enable', POST, { reason })`
27. `SharedApi.apiFetch` → `Server` — `POST /api/v1/mod/tags/{tagId}/disable|enable`
28. `Server` → `SharedApi.apiFetch` — `401 problem+json (TOKEN_EXPIRED)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `401 TOKEN_EXPIRED`
29. `SharedApi.apiFetch` → `SharedAuth` — `refreshOnce()`
30. `SharedAuth` → `SharedApi.apiFetch` — `refreshed = true`
31. `SharedApi.apiFetch` → `Server` — `Retry POST /api/v1/mod/tags/{tagId}/disable|enable`
32. `Server` → `SharedApi.apiFetch` — `200 TagResponse(id, name, status)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `200 OK (đổi trạng thái hoặc giữ nguyên idempotent)`
33. `SharedApi.apiFetch` → `TopicApi` — `TagView`
34. `TopicApi` → `ModTagsPage` — `TagView`
35. `ModTagsPage` → `ModTagsPage` — `mergeTagRowInCache(tagView) giữ nguyên postCount`
36. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), toastManager.show(successMessage)`
   - Ngữ cảnh: `Dòng đổi StatusLabel và nút hành động, hộp thoại đóng`
37. `Server` → `SharedApi.apiFetch` — `401 problem+json (UNAUTHENTICATED)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `401 UNAUTHENTICATED (phiên thu hồi hoặc refresh hết hạn)`
38. `SharedApi.apiFetch` → `AppGate` — `emitGlobal(ApiError)`
39. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(UNAUTHENTICATED)`
40. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
   - Ngữ cảnh: `AppGate mở hộp đăng nhập, giữ nguyên dialog và lý do`
41. `Server` → `SharedApi.apiFetch` — `403 problem+json (FORBIDDEN)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `403 FORBIDDEN (mất vai trò Mod/Admin giữa phiên)`
42. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(FORBIDDEN)`
43. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
44. `ModTagsPage` → `SharedAuth` — `refreshOnce()`
45. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), chuyển ErrorPage`
46. `Server` → `SharedApi.apiFetch` — `404 problem+json (NOT_FOUND)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `404 NOT_FOUND (Tag không tồn tại)`
47. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(NOT_FOUND)`
48. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
49. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), invalidateQueries(['topic', 'mod-tags'])`
50. `Server` → `SharedApi.apiFetch` — `400/500 problem+json hoặc lỗi kết nối` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `400 VALIDATION_FAILED, 500 INTERNAL_ERROR hoặc NETWORK_ERROR`
51. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(code)`
52. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
53. `ModTagsPage` → `TagStateDialog` — `setSubmitError(title, detail)`
   - Ngữ cảnh: `Giữ hộp thoại và lý do đã nhập, hiện InlineAlert danger để thử lại`
54. `ModTagsPage` → `TagStateDialog` — `onSettled -> pending = false` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)`

<!-- sequence-steps:end -->

#### Phía server

##### 1. Đọc danh mục quản lý Tag (`GET /api/v1/mod/tags`)

Trình bày luồng xác thực vai trò DB qua `RequestGateFilter` → `AccountGateImpl`, truy vấn phân trang `TagRepository.searchForMod` và truy vấn đếm bài không tính nháp theo lô qua `TagPostCountQueryImpl` (`DD-UI-48`).

[![Biểu đồ tuần tự phía server — đọc danh mục quản lý Tag](diagrams/M05-tag-server-list-sequence.svg)](diagrams/M05-tag-server-list-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `GET /api/v1/mod/tags?query=&status=&page=&size=`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, path)`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult(decision, dbRole)`
4. `RequestGateFilter` → `Client` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN` · Nhánh `Bảo trì (Mod), phiên thu hồi/hết hạn hoặc thiếu quyền MODERATOR`
5. `RequestGateFilter` → `ModTagController` — `listTags(query, status, page, size)`
6. `ModTagController` → `ModTagController` — `validate page>=0, 1<=size<=100`
7. `ModTagController` → `Client` — `400 ProblemDetail (VALIDATION_FAILED)` · Nhánh `Tham số phân trang không hợp lệ`
8. `ModTagController` → `TagServiceImpl` — `listForMod(query, status, pageable)`
9. `TagServiceImpl` → `TagServiceImpl` — `normalizeQuery(query)`
   - Ngữ cảnh: `Mở @Transactional(readOnly = true)`
10. `TagServiceImpl` → `TagRepository` — `searchForMod(normalizedQuery, status, pageable)`
11. `TagRepository` → `TagServiceImpl` — `Page(Tag) managed (ORM hydrate id, name, status, createdAt)`
12. `TagServiceImpl` → `TagPostCountQueryImpl` — `countNonDraftPostsByTagIds(tagIds)` · Nhánh `!tagPage.isEmpty()`
13. `TagPostCountQueryImpl` → `TagServiceImpl` — `Map(tagId -> postCount)`
   - Ngữ cảnh: `JPQL PostTag join Post where publishState != DRAFT (DD-UI-48)`
14. `TagServiceImpl` → `TagServiceImpl` — `map từng Tag -> ModTagItemView(id, name, status, postCount)`
15. `TagServiceImpl` → `ModTagController` — `Page(ModTagItemView)`
16. `ModTagController` → `ModTagController` — `PageResponse.from(viewPage.map(ModTagItemResponse.from))`
17. `ModTagController` → `Client` — `200 OK PageResponse(ModTagItemResponse)`

<!-- sequence-steps:end -->

##### 2. Lệnh Vô hiệu hóa và Kích hoạt lại Tag (`POST /api/v1/mod/tags/{tagId}/disable|enable`)

Trình bày luồng lệnh có khóa bi quan `findByIdForUpdate`, hàm miền `Tag.changeStatus(targetStatus)`, nhánh giữ nguyên idempotent (`SC-M05-007/E1`, `SC-M05-008/E1`), nhánh Mod ghi `ModerationLog` (`SC-M05-007/M2`, `E2`; `SC-M05-008/M2`, `E2`, `E3`), nhánh Admin ghi đồng thời `ModerationLog` và `AdminLog` (`SC-M05-007/E6`, `SC-M05-008/E7`), cùng nhánh rollback toàn bộ giao dịch khi ghi `AdminLog` gặp lỗi và bước JPA dirty-checking flush + commit trả `200 TagResponse`.

[![Biểu đồ tuần tự phía server — lệnh vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-server-command-sequence.svg)](diagrams/M05-tag-server-command-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `POST /api/v1/mod/tags/{tagId}/disable hoặc /enable`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, path)`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult(decision, dbRole)`
4. `RequestGateFilter` → `Client` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN` · Nhánh `Bảo trì (Mod), phiên thu hồi/hết hạn hoặc vai trò DB không phải MOD/ADMIN`
5. `RequestGateFilter` → `ModTagController` — `disable(tagId, request) hoặc enable(tagId, request)`
6. `ModTagController` → `ModTagController` — `CurrentUser.require(), @Valid TagStatusRequest`
7. `ModTagController` → `ApiExceptionHandler` — `MethodArgumentNotValidException` · Nhánh `Lý do vượt 500 ký tự`
8. `ApiExceptionHandler` → `Client` — `400 ProblemDetail (VALIDATION_FAILED)`
9. `ModTagController` → `TagServiceImpl` — `disable(actor, tagId, reason) hoặc enable(actor, tagId, reason)`
10. `TagServiceImpl` → `TagServiceImpl` — `normalizeReason(reason) -> trimmed hoặc null`
   - Ngữ cảnh: `Mở @Transactional và xác định targetStatus (DISABLED hoặc ACTIVE)`
11. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
12. `TagRepository` → `TagServiceImpl` — `Optional(Tag)`
   - Ngữ cảnh: `SELECT ... FROM tags WHERE id = ? FOR UPDATE (ORM hydrate Tag)`
13. `TagServiceImpl` → `ModTagController` — `rollback và BusinessException(NOT_FOUND)` · Nhánh `Tag không tồn tại`
14. `ModTagController` → `ApiExceptionHandler` — `handleBusiness(ex)`
15. `ApiExceptionHandler` → `Client` — `404 ProblemDetail (NOT_FOUND)`
16. `TagServiceImpl` → `Tag` — `changeStatus(targetStatus)`
17. `Tag` → `TagServiceImpl` — `changed (boolean)`
18. `TagServiceImpl` → `TagServiceImpl` — `new TagView(tag.id, tag.name, tag.status)` · Nhánh `changed == false (lặp trạng thái — SC-M05-007/E1, SC-M05-008/E1)`
   - Ngữ cảnh: `Giữ nguyên trạng thái, không ghi audit lặp (NOTE-M05-05)`
19. `TagServiceImpl` → `ModTagController` — `TagView (không UPDATE)`
20. `ModTagController` → `ModTagController` — `TagResponse.from(view)`
21. `ModTagController` → `Client` — `200 OK TagResponse`
22. `TagServiceImpl` → `TagServiceImpl` — `Tạo ModerationEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)`
23. `TagServiceImpl` → `TagServiceImpl` — `Tạo AdminEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)`
24. `TagServiceImpl` → `AuditServiceImpl` — `both(modEntry, adminEntry)`
25. `AuditServiceImpl` → `ModerationLogRepository` — `save(ModerationLog.from(modEntry, clock.instant()))`
26. `ModerationLogRepository` → `AuditServiceImpl` — `ModerationLog đã lưu`
27. `AuditServiceImpl` → `AdminLogRepository` — `save(AdminLog.from(adminEntry, clock.instant()))`
28. `AdminLogRepository` → `AuditServiceImpl` — `DataAccessException` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)` → `Lỗi lưu AdminLog (DataAccessException)`
29. `AuditServiceImpl` → `TagServiceImpl` — `RuntimeException`
30. `TagServiceImpl` → `ModTagController` — `DataAccessException`
   - Ngữ cảnh: `Spring rollback giao dịch, hủy UPDATE tags.status và hủy ModerationLog`
31. `ModTagController` → `ApiExceptionHandler` — `handleUnexpected(ex)`
32. `ApiExceptionHandler` → `Client` — `500 ProblemDetail (INTERNAL_ERROR)`
33. `AdminLogRepository` → `AuditServiceImpl` — `AdminLog đã lưu` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)` → `Lưu AdminLog thành công`
34. `AuditServiceImpl` → `TagServiceImpl` — `void`
35. `TagServiceImpl` → `AuditServiceImpl` — `moderation(modEntry)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor là Mod (SC-M05-007/M2, SC-M05-008/M2)`
36. `AuditServiceImpl` → `ModerationLogRepository` — `save(ModerationLog.from(modEntry, clock.instant()))`
37. `ModerationLogRepository` → `AuditServiceImpl` — `ModerationLog đã lưu`
38. `AuditServiceImpl` → `TagServiceImpl` — `void`
39. `TagServiceImpl` → `TagServiceImpl` — `new TagView(tag.id, tag.name, tag.status)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)`
40. `TagServiceImpl` → `ModTagController` — `TagView`
   - Ngữ cảnh: `Hibernate dirty-checking flush UPDATE tags SET status=? và commit giao dịch`
41. `ModTagController` → `ModTagController` — `TagResponse.from(view)`
42. `ModTagController` → `Client` — `200 OK TagResponse`

<!-- sequence-steps:end -->
