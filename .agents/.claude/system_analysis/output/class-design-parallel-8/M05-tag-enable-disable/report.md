<!-- [Vietnamese Doc] Báo cáo rút từ detail.md. -->

# 5. Thiết kế cho từng module

## 5.x. Luồng vô hiệu hóa và kích hoạt lại Tag (M05)

Mod hoặc Admin mở trang Quản lý Tag (`/mod/tags`), tìm Tag và vô hiệu hóa một Tag đang hoạt động hoặc kích hoạt lại một Tag đã vô hiệu hóa, kèm lý do không bắt buộc. Hệ thống kiểm vai trò hiện tại, đổi trạng thái Tag, ghi nhật ký kiểm duyệt (thêm nhật ký Admin khi người làm là Admin) trong cùng giao dịch, rồi trả trạng thái mới để bảng cập nhật. Liên kết Tag với bài được giữ; việc ẩn hay hiện Tag ở gợi ý, danh sách, nhãn bài và Trending do các chỗ đọc lọc theo trạng thái. Nguồn: FR-M05-09, FR-M05-10, SC-M05-007, SC-M05-008. Chi tiết: [kết quả phân tích và thiết kế tĩnh](analysis-design.md) · [đặc tả triển khai](detail.md).

### 5.x.2. Sơ đồ lớp

**Client.** `ModTagsPage` giữ chuỗi tìm (`query`), danh sách `tags: ModTagItem[]`, trang và `dialogTarget` (dòng và thao tác đang chờ xác nhận); hiển thị bảng Tag bằng `DataTable` và `StatusLabel`, mở `TagStateDialog` qua `handleOpenDialog(tag, action)`. Hộp thoại giữ lý do người dùng nhập; `handleSubmit()` chuyển lên `handleConfirmStateChange(tagId, action, reason)` của trang. Mọi lời gọi HTTP đi qua `TopicApi` (`getModTags`, `disableTag`, `enableTag`) và `SharedApi.apiFetch`. Lệnh trả `TagView(id, name, status)`; trang giữ `postCount` của dòng.

[![Sơ đồ lớp client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

**Server.** Cổng chặn chung (`RequestGateFilter` + `AccountGate`) chỉ cho Mod/Admin theo vai trò hiện tại trong DB. Đọc danh sách: `TopicWorkflowController.listTags` → `TopicWorkflowServiceImpl.listModTags` lấy trang Tag qua `TagService.listForMod`, lấy cặp Tag–bài qua `TagService.findPostIdsByTagIds` (`PostTagRepository.findTagPostPairsByTagIdIn`), rồi lọc bản nháp qua `PostQueryService.findNonDraftPostIds` để ra `postCount` (DD-UI-48). Đổi trạng thái: `ModTagController` gọi `TagService.disable/enable(actor, tagId, reason)`; `TagServiceImpl` khóa dòng Tag, gọi `Tag.changeStatus(target)` (chỉ đổi khi khác trạng thái đích), ghi nhật ký qua `AuditService`. Không có endpoint sửa tên, gộp hay xóa Tag. Hai phụ thuộc DB còn chờ: `moderation_logs.reason` cho phép null và `admin_logs.tag_id`.

[![Sơ đồ lớp server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.x.3. Sơ đồ tuần tự

#### Client

[![Sơ đồ tuần tự client](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod hoặc Admin` → `ModTagsPage` — `mở /mod/tags hoặc nhập từ khóa Tìm Tag`
2. `ModTagsPage` → `ModTagsPage` — `handleSearchChange(value), page = 0`
3. `ModTagsPage` → `TopicApi` — `getModTags(query, page, size)`
4. `TopicApi` → `SharedApi` — `apiFetch("/mod/tags", {query, page, size})`
5. `SharedApi` → `Server` — `GET /api/v1/mod/tags?query=&page=0&size=20`
6. `Server` → `SharedApi` — `200 PageResponse(ModTagItemResponse)`
7. `SharedApi` → `TopicApi` — `PagedResult(ModTagItem)`
8. `TopicApi` → `ModTagsPage` — `tags`
9. `Mod hoặc Admin` → `ModTagsPage` — `bấm "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng`
   - Ngữ cảnh: `DataTable, hoặc EmptyState khi rỗng`
10. `ModTagsPage` → `ModTagsPage` — `handleOpenDialog(tag, action)`
11. `ModTagsPage` → `TagStateDialog` — `mở TagStateDialog(tag, action)`
12. `Mod hoặc Admin` → `TagStateDialog` — `nhập lý do (không bắt buộc), bấm nút chính`
13. `TagStateDialog` → `ModTagsPage` — `handleSubmit() gọi onConfirm(tag.id, action, reason)`
14. `ModTagsPage` → `ModTagsPage` — `handleConfirmStateChange(tagId, action, reason), pending = true`
15. `ModTagsPage` → `TopicApi` — `disableTag(tagId, reason) hoặc enableTag(tagId, reason)`
16. `TopicApi` → `SharedApi` — `apiFetch("/mod/tags/{tagId}/disable" hoặc "/enable", POST {reason})`
   - Ngữ cảnh: `aria-busy, nút "Đang vô hiệu hóa…"`
17. `SharedApi` → `Server` — `POST /api/v1/mod/tags/{tagId}/disable`
18. `Server` → `SharedApi` — `200 TagResponse(id, name, status)` · Nhánh `200`
19. `SharedApi` → `TopicApi` — `TagView`
20. `TopicApi` → `ModTagsPage` — `onSuccess(TagView)`
21. `ModTagsPage` → `ModTagsPage` — `thay status của dòng, giữ postCount, invalidateQueries(["topic"])`
22. `ModTagsPage` → `TagStateDialog` — `dialogTarget = null, đóng`
   - Ngữ cảnh: `dòng đổi StatusLabel và nút`
23. `Server` → `SharedApi` — `401` · Nhánh `401 UNAUTHENTICATED`
24. `SharedApi` → `TopicApi` — `ApiError UNAUTHENTICATED`
25. `TopicApi` → `TagStateDialog` — `mở hộp đăng nhập, giữ lý do`
26. `Server` → `SharedApi` — `403 FORBIDDEN` · Nhánh `403 FORBIDDEN`
27. `SharedApi` → `TopicApi` — `ApiError FORBIDDEN`
28. `TopicApi` → `ModTagsPage` — `onError`
29. `ModTagsPage` → `ModTagsPage` — `đóng dialog, chuyển trang không có quyền`
30. `Server` → `SharedApi` — `lỗi` · Nhánh `404, 5xx hoặc lỗi mạng`
31. `SharedApi` → `TopicApi` — `ApiError`
32. `TopicApi` → `TagStateDialog` — `error`
   - Ngữ cảnh: `InlineAlert "Chưa vô hiệu hóa được Tag", giữ lý do`

<!-- sequence-steps:end -->

#### Server

Đọc danh sách cho bảng Tag:

[![Sơ đồ tuần tự server: đọc danh sách](diagrams/server-list-sequence.svg)](diagrams/server-list-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `RequestGateFilter` — `accountGate.check(userId, sid, path), vai trò hiện tại MODERATOR trở lên`
2. `RequestGateFilter` → `TopicWorkflowController` — `listTags(query, page, size)`
3. `TopicWorkflowController` → `TopicWorkflowServiceImpl` — `listModTags(query, PageRequest.of(page, size, Sort.by("name")))`
4. `TopicWorkflowServiceImpl` → `TagServiceImpl` — `listForMod(query, pageable)`
5. `TagServiceImpl` → `TagServiceImpl` — `q = normalizeQuery(query)`
6. `TagServiceImpl` → `TagRepository` — `searchForMod(q, pageable)`
7. `TagRepository` → `TagServiceImpl` — `Page(Tag)`
8. `TagServiceImpl` → `TopicWorkflowServiceImpl` — `Page(TagView)`
9. `TopicWorkflowServiceImpl` → `TagServiceImpl` — `findPostIdsByTagIds(tagIds)`
10. `TagServiceImpl` → `PostTagRepository` — `findTagPostPairsByTagIdIn(tagIds)`
11. `PostTagRepository` → `TagServiceImpl` — `List(TagPostPair)`
12. `TagServiceImpl` → `TopicWorkflowServiceImpl` — `Map(tagId, Set(postId))`
13. `TopicWorkflowServiceImpl` → `PostQueryService` — `findNonDraftPostIds(allPostIds)`
14. `PostQueryService` → `TopicWorkflowServiceImpl` — `Set(postId)`
15. `TopicWorkflowServiceImpl` → `TopicWorkflowServiceImpl` — `new ModTagItemView(id, name, status, postCount)`
16. `TopicWorkflowServiceImpl` → `TopicWorkflowController` — `Page(ModTagItemView)`
17. `TopicWorkflowController` → `RequestGateFilter` — `200 PageResponse(ModTagItemResponse)`

<!-- sequence-steps:end -->

Đổi trạng thái (vô hiệu hóa; kích hoạt lại đối xứng với `enable` và `ENABLE_TAG`). Tag đã ở trạng thái đích thì trả 200, không ghi nhật ký (SC-M05-007 E1, SC-M05-008 E1):

[![Sơ đồ tuần tự server: đổi trạng thái](diagrams/server-status-sequence.svg)](diagrams/server-status-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `RequestGateFilter` — `accountGate.check(userId, sid, path)`
2. `RequestGateFilter` → `RequestGateFilter` — `401 UNAUTHENTICATED hoặc 403 FORBIDDEN, không ghi` · Nhánh `phiên hết hoặc vai trò hiện tại dưới MODERATOR`
3. `RequestGateFilter` → `ModTagController` — `disable(tagId, TagStatusRequest(reason))` · Nhánh `cho đi tiếp`
4. `ModTagController` → `TagServiceImpl` — `disable(actor, tagId, reason)`
5. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
   - Ngữ cảnh: `@Transactional bắt đầu`
6. `TagRepository` → `TagServiceImpl` — `Optional.empty` · Nhánh `cho đi tiếp` → `không có Tag`
7. `TagServiceImpl` → `ModTagController` — `BusinessException NOT_FOUND, rollback`
8. `ModTagController` → `RequestGateFilter` — `404 NOT_FOUND`
9. `TagRepository` → `TagServiceImpl` — `Tag (SELECT … FOR UPDATE)` · Nhánh `cho đi tiếp` → `có Tag`
10. `TagServiceImpl` → `Tag` — `changeStatus(DISABLED)`
11. `Tag` → `TagServiceImpl` — `changed`
12. `TagServiceImpl` → `AuditServiceImpl` — `both(ModerationEntry DISABLE_TAG, AdminEntry DISABLE_TAG)` · Nhánh `cho đi tiếp` → `có Tag` → `changed` → `người làm là ADMIN`
13. `TagServiceImpl` → `AuditServiceImpl` — `moderation(ModerationEntry DISABLE_TAG)` · Nhánh `cho đi tiếp` → `có Tag` → `changed` → `Mod`
14. `AuditServiceImpl` → `TagServiceImpl` — `insert moderation_logs, admin_logs` · Nhánh `cho đi tiếp` → `có Tag` → `changed`
15. `TagServiceImpl` → `TagServiceImpl` — `new TagView(id, name, status)` · Nhánh `cho đi tiếp` → `có Tag`
16. `TagServiceImpl` → `ModTagController` — `TagView`
   - Ngữ cảnh: `commit, flush UPDATE tags SET status`
17. `ModTagController` → `RequestGateFilter` — `200 TagResponse`

<!-- sequence-steps:end -->
