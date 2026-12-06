<!-- [Vietnamese Doc] Báo cáo rút từ detail.md. -->

# 5. Thiết kế cho từng module

## 5.x. Luồng vô hiệu hóa và kích hoạt lại Tag (M05)

Mod hoặc Admin mở trang Quản lý Tag (`/mod/tags`), tìm Tag và vô hiệu hóa một Tag đang hoạt động hoặc kích hoạt lại một Tag đã vô hiệu hóa, kèm lý do không bắt buộc. Hệ thống kiểm vai trò hiện tại, đổi trạng thái Tag, ghi nhật ký kiểm duyệt (thêm nhật ký Admin khi người làm là Admin) trong cùng giao dịch, rồi trả trạng thái mới để bảng cập nhật. Liên kết Tag với bài được giữ; việc ẩn hay hiện Tag ở gợi ý, danh sách, nhãn bài và Trending do các chỗ đọc lọc theo trạng thái. Nguồn: FR-M05-09, FR-M05-10, SC-M05-007, SC-M05-008. Chi tiết: [kết quả phân tích và thiết kế tĩnh](analysis-design.md) · [đặc tả triển khai](detail.md).

### 5.x.2. Sơ đồ lớp

**Client.** `ModTagsPage` giữ chuỗi tìm, số trang và thao tác đang chờ xác nhận; hiển thị bảng Tag bằng `DataTable` và `StatusLabel`, mở `TagStatusDialog` khi bấm nút trên dòng. Hộp thoại giữ lý do người dùng nhập, hiện trạng thái đang xử lý và lỗi. Mọi lời gọi HTTP đi qua `topic/api.ts` và `apiFetch`.

[![Sơ đồ lớp client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

**Server.** Cổng chặn chung (`RequestGateFilter` + `AccountGate`) chỉ cho Mod/Admin theo vai trò hiện tại trong DB. `ModTagController` gọi `TagService`; `TagServiceImpl` khóa dòng Tag, gọi `Tag.disable()` hoặc `Tag.enable()` (bất biến: chỉ đổi khi khác trạng thái đích), ghi nhật ký qua `AuditService` và đếm số bài liên kết. Không có endpoint sửa tên, gộp hay xóa Tag. Hai phụ thuộc DB còn chờ: `moderation_logs.reason` cho phép null và `admin_logs.tag_id`.

[![Sơ đồ lớp server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.x.3. Sơ đồ tuần tự

#### Client

[![Sơ đồ tuần tự client](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod hoặc Admin` → `ModTagsPage` — `mở /mod/tags`
2. `ModTagsPage` → `topic api.ts` — `useModTags({query, page})`
3. `topic api.ts` → `apiFetch` — `apiFetch("/mod/tags", {query})`
4. `apiFetch` → `Server` — `GET /api/v1/mod/tags?query=&page=0&size=20`
5. `Server` → `apiFetch` — `200 PageResponse<ModTagResponse>`
6. `apiFetch` → `ModTagsPage` — `data.items`
7. `Mod hoặc Admin` → `ModTagsPage` — `bấm "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng`
   - Ngữ cảnh: `DataTable, hoặc EmptyState khi rỗng`
8. `ModTagsPage` → `TagStatusDialog` — `setPendingAction({tag, action}), open`
9. `Mod hoặc Admin` → `TagStatusDialog` — `nhập lý do (không bắt buộc), bấm nút chính`
10. `TagStatusDialog` → `ModTagsPage` — `onConfirm(reason)`
11. `ModTagsPage` → `topic api.ts` — `statusMutation.mutate({id, action, reason})`
12. `topic api.ts` → `apiFetch` — `apiFetch("/mod/tags/{id}/disable" hoặc "/enable", POST {reason})`
   - Ngữ cảnh: `busy, aria-busy, nút "Đang vô hiệu hóa…"`
13. `apiFetch` → `Server` — `POST /api/v1/mod/tags/{id}/disable`
14. `Server` → `apiFetch` — `200 ModTagResponse` · Nhánh `200`
15. `apiFetch` → `topic api.ts` — `ModTagRow`
16. `topic api.ts` → `topic api.ts` — `setQueryData dòng id, invalidateQueries(["topic"])`
17. `topic api.ts` → `ModTagsPage` — `onSuccess`
18. `ModTagsPage` → `TagStatusDialog` — `setPendingAction(null), đóng`
   - Ngữ cảnh: `dòng đổi StatusLabel và nút`
19. `Server` → `apiFetch` — `401` · Nhánh `401 UNAUTHENTICATED`
20. `apiFetch` → `topic api.ts` — `ApiError UNAUTHENTICATED`
21. `topic api.ts` → `TagStatusDialog` — `mở hộp đăng nhập, giữ lý do`
22. `Server` → `apiFetch` — `403 FORBIDDEN` · Nhánh `403 FORBIDDEN`
23. `apiFetch` → `topic api.ts` — `ApiError FORBIDDEN`
24. `topic api.ts` → `ModTagsPage` — `onError`
25. `ModTagsPage` → `ModTagsPage` — `đóng dialog, chuyển trang không có quyền`
26. `Server` → `apiFetch` — `lỗi` · Nhánh `404, 5xx hoặc lỗi mạng`
27. `apiFetch` → `topic api.ts` — `ApiError`
28. `topic api.ts` → `TagStatusDialog` — `error`
   - Ngữ cảnh: `InlineAlert "Chưa vô hiệu hóa được Tag", giữ lý do`

<!-- sequence-steps:end -->

#### Server

Đọc danh sách cho bảng Tag:

[![Sơ đồ tuần tự server: đọc danh sách](diagrams/server-list-sequence.svg)](diagrams/server-list-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `RequestGateFilter` — `accountGate.check(userId, sid, path), vai trò hiện tại MODERATOR trở lên`
2. `RequestGateFilter` → `ModTagController` — `list(query, page, size)`
3. `ModTagController` → `TagServiceImpl` — `listForModeration(query, page, size)`
4. `TagServiceImpl` → `TagServiceImpl` — `q = TagNames.normalize(query)`
5. `TagServiceImpl` → `TagRepository` — `searchForModeration(q, PageRequest.of(page, size, Sort.by("name")))`
6. `TagRepository` → `TagServiceImpl` — `Page<Tag>`
7. `TagServiceImpl` → `PostTagRepository` — `countLinkedPosts(tagIds)`
8. `PostTagRepository` → `TagServiceImpl` — `List<TagPostCount>`
9. `TagServiceImpl` → `TagServiceImpl` — `new TagView(id, name, status, postCount)`
10. `TagServiceImpl` → `ModTagController` — `PageResponse<TagView>`
11. `ModTagController` → `RequestGateFilter` — `200 PageResponse<ModTagResponse>`

<!-- sequence-steps:end -->

Đổi trạng thái (vô hiệu hóa; kích hoạt lại đối xứng với `enable` và `ENABLE_TAG`). Tag đã ở trạng thái đích thì trả 200, không ghi nhật ký (SC-M05-007 E1, SC-M05-008 E1):

[![Sơ đồ tuần tự server: đổi trạng thái](diagrams/server-status-sequence.svg)](diagrams/server-status-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `RequestGateFilter` — `accountGate.check(userId, sid, path)`
2. `RequestGateFilter` → `RequestGateFilter` — `401 UNAUTHENTICATED hoặc 403 FORBIDDEN, không ghi` · Nhánh `phiên hết hoặc vai trò hiện tại dưới MODERATOR`
3. `RequestGateFilter` → `ModTagController` — `disable(tagId, TagStatusRequest(reason))` · Nhánh `cho đi tiếp`
4. `ModTagController` → `TagServiceImpl` — `disable(me.id, me.role, tagId, reason)`
5. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
   - Ngữ cảnh: `@Transactional bắt đầu`
6. `TagRepository` → `TagServiceImpl` — `Optional.empty` · Nhánh `cho đi tiếp` → `không có Tag`
7. `TagServiceImpl` → `ModTagController` — `BusinessException NOT_FOUND, rollback`
8. `ModTagController` → `RequestGateFilter` — `404 NOT_FOUND`
9. `TagRepository` → `TagServiceImpl` — `Tag (SELECT … FOR UPDATE)` · Nhánh `cho đi tiếp` → `có Tag`
10. `TagServiceImpl` → `Tag` — `disable()`
11. `Tag` → `TagServiceImpl` — `changed`
12. `TagServiceImpl` → `AuditServiceImpl` — `both(ModerationEntry DISABLE_TAG, AdminEntry DISABLE_TAG)` · Nhánh `cho đi tiếp` → `có Tag` → `changed` → `người làm là ADMIN`
13. `TagServiceImpl` → `AuditServiceImpl` — `moderation(ModerationEntry DISABLE_TAG)` · Nhánh `cho đi tiếp` → `có Tag` → `changed` → `Mod`
14. `AuditServiceImpl` → `TagServiceImpl` — `insert moderation_logs, admin_logs` · Nhánh `cho đi tiếp` → `có Tag` → `changed`
15. `TagServiceImpl` → `PostTagRepository` — `countLinkedPosts([tagId])` · Nhánh `cho đi tiếp` → `có Tag`
16. `PostTagRepository` → `TagServiceImpl` — `postCount`
17. `TagServiceImpl` → `TagServiceImpl` — `new TagView(id, name, status, postCount)`
18. `TagServiceImpl` → `ModTagController` — `TagView`
   - Ngữ cảnh: `commit, flush UPDATE tags SET status`
19. `ModTagController` → `RequestGateFilter` — `200 ModTagResponse`

<!-- sequence-steps:end -->
