<!-- [Vietnamese Doc] Đặc tả triển khai. Định danh kỹ thuật viết bằng tiếng Anh. -->

# Vô hiệu hóa và kích hoạt lại Tag (M05) — đặc tả triển khai

**Actor:** Mod (ACT-003) hoặc Admin (ACT-007). **Kích hoạt:** mở `/mod/tags`, chọn thao tác trên một dòng Tag. **Phạm vi:** đọc danh sách Tag cho kiểm duyệt; hai lệnh `disable` và `enable`. **Tiền điều kiện:** có phiên; vai trò hiện tại là MODERATOR hoặc ADMIN. **Kết quả:** `tags.status` đổi, nhật ký kiểm duyệt (và nhật ký Admin khi người làm là Admin) được ghi cùng giao dịch; dòng trên bảng cập nhật. Mọi hệ quả khác (ẩn khỏi gợi ý, danh sách Tag, nhãn trên bài, Trending) là **phía đọc** lọc theo `status = ACTIVE`, lệnh không ghi gì thêm.

Nguồn: SC-M05-007, SC-M05-008 · [kết quả phân tích và thiết kế tĩnh](analysis-design.md) · [báo cáo](report.md).

> **Tên lớp và hàm thống nhất với báo cáo đồ án** (sơ đồ `SAD_TagManagement_*`, `SDD_TagManagement_*`) và output Gemini `class-design/M05-tag-enable-disable`. Đọc danh sách đi qua `TopicWorkflowController` → `TopicWorkflowService`, ghép `TagService` (module `topic`) với `PostQueryService` (module `post`) để đếm bài ngoài bản nháp, đúng ARCH-001 §5.2 (không thêm điểm đảo chiều, repository không truy vấn bảng module khác).

## Yêu cầu và hợp đồng thiết kế

| Nhánh | Yêu cầu | Thao tác |
|---|---|---|
| Đọc danh sách Tag kèm số bài ngoài bản nháp | FR-M05-09/10 (tiền điều kiện), DD-UI-48 | A01, A02, A08 |
| Vô hiệu hóa Tag đang hoạt động | FR-M05-09.01–.03, .07; BR-M05-26 | A03, A05 |
| Kích hoạt lại Tag đã vô hiệu hóa | FR-M05-10.01–.03, .06; BR-M05-27 | A04, A05 |
| Admin làm: thêm nhật ký Admin | FR-M10-14.01–.03, .09 | A06 |
| Tag đã ở trạng thái đích | FR-M05-09.05, 10.05 | A03/A04 nhánh không đổi (G1) |
| Không phải Mod/Admin, vai trò cũ, phiên hết | FR-M05-09.04, 10.04; FR-M01-06.04 | A07 |
| Không có thao tác sửa, gộp, xóa Tag | FR-M05-09.06, BR-M05-25 | Không có endpoint; `Tag.name` không có setter |

### HTTP

| Lệnh | Request | Thành công | Lỗi |
|---|---|---|---|
| Đọc danh sách | `GET /api/v1/mod/tags?query=&page=0&size=20` | `200` `PageResponse<ModTagItemResponse>` | `400 VALIDATION_FAILED` (page/size sai), `401 UNAUTHENTICATED`, `403 FORBIDDEN` (cổng chặn) |
| Vô hiệu hóa | `POST /api/v1/mod/tags/{tagId}/disable` body `{"reason": "Ngừng hiển thị trong khủng hoảng"}` hoặc `{"reason": null}` | `200` `TagResponse` (cả khi Tag đã DISABLED) | `401`, `403 FORBIDDEN`, `404 NOT_FOUND` |
| Kích hoạt lại | `POST /api/v1/mod/tags/{tagId}/enable` body như trên | `200` `TagResponse` (cả khi Tag đã ACTIVE) | như trên |

```json
{ "items": [ { "id": 42, "name": "abc", "status": "ACTIVE", "postCount": 2 } ], "page": 0, "size": 20, "totalItems": 1, "totalPages": 1 }
```

```json
{ "id": 42, "name": "abc", "status": "DISABLED" }
```

`TagResponse` không có `postCount`: lệnh không đổi `post_tags`, client giữ `postCount` của dòng. Không thêm mã lỗi riêng (ARCH §6.5). Lệnh lặp trả 200, không phải 409, vì FR yêu cầu "giữ nguyên trạng thái".

### Sơ đồ lớp

```mermaid
classDiagram
    direction LR
    class ModTagsPage {
        <<page>>
        -query: string
        -tags: ModTagItem[]
        -page: number
        -size: number
        -dialogTarget: DialogTarget | null
        -pending: boolean
        +handleSearchChange(value: string) void
        +handleOpenDialog(tag: ModTagItem, action: string) void
        +handleConfirmStateChange(tagId: number, action: string, reason: string) void
    }
    class TagStateDialog {
        <<component>>
        +tag: ModTagItem
        +action: string
        +pending: boolean
        +error: ApiError | null
        -reason: string
        +handleSubmit() void
        +handleCancel() void
    }
    class SearchField {
        <<ui-kit>>
        +value: string
        +placeholder: string
        +onChange(value: string) void
    }
    class DataTable {
        <<ui-kit>>
        +columns: Column[]
        +rows: ModTagItem[]
        +footer: ReactNode
        +emptyState: ReactNode
        +loading: boolean
    }
    class StatusLabel {
        <<ui-kit>>
        +tone: success | neutral
    }
    class Dialog {
        <<ui-kit>>
        +open: boolean
        +title: string
        +footer: ReactNode
        +onClose() void
    }
    class TextArea {
        <<ui-kit>>
        +label: string
        +optional: boolean
        +hint: string
    }
    class InlineAlert {
        <<ui-kit>>
        +tone: danger
        +title: string
    }
    class TopicApi {
        <<features/topic/api.ts>>
        +getModTags(query: string, page: number, size: number) Promise~PagedResult~ModTagItem~~
        +disableTag(tagId: number, reason?: string) Promise~TagView~
        +enableTag(tagId: number, reason?: string) Promise~TagView~
    }
    class SharedApi {
        <<shared/api.ts>>
        +API_BASE: string
        +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
    }
    class ModTagItem {
        <<type>>
        +id: number
        +name: string
        +status: TagStatus
        +postCount: number
    }
    class TagView {
        <<type>>
        +id: number
        +name: string
        +status: TagStatus
    }
    ModTagsPage *-- SearchField
    ModTagsPage *-- DataTable
    DataTable *-- StatusLabel
    ModTagsPage *-- TagStateDialog
    TagStateDialog *-- Dialog
    TagStateDialog *-- TextArea
    TagStateDialog *-- InlineAlert
    ModTagsPage ..> TopicApi
    TopicApi ..> SharedApi
    TopicApi ..> ModTagItem
    TopicApi ..> TagView
```
![Sơ đồ lớp client](diagrams/client-classes.svg)

```mermaid
classDiagram
    direction LR
    class RequestGateFilter {
        <<common.controller>>
        +doFilterInternal(request, response, chain) void
    }
    class AccountGate {
        <<common.service.interfaces>>
        +check(userId: long, sessionId: long, path: String) GateResult
    }
    class TopicWorkflowController {
        <<workflow.controller>>
        -topicWorkflowService: TopicWorkflowService
        +listTags(query: String, page: int, size: int) PageResponse~ModTagItemResponse~
    }
    class ModTagController {
        <<topic.controller>>
        -tagService: TagService
        +disable(tagId: long, request: TagStatusRequest) TagResponse
        +enable(tagId: long, request: TagStatusRequest) TagResponse
    }
    class TagStatusRequest {
        <<record>>
        +reason: String
    }
    class TagResponse {
        <<record>>
        +id: long
        +name: String
        +status: String
        +from(view: TagView) TagResponse
    }
    class ModTagItemResponse {
        <<record>>
        +id: long
        +name: String
        +status: String
        +postCount: long
        +from(view: ModTagItemView) ModTagItemResponse
    }
    class TopicWorkflowService {
        <<workflow.service.interfaces>>
        +listModTags(query: String, pageable: Pageable) Page~ModTagItemView~
    }
    class TopicWorkflowServiceImpl {
        <<workflow.service.impl>>
        -tagService: TagService
        -postQueryService: PostQueryService
        +listModTags(query: String, pageable: Pageable) Page~ModTagItemView~
    }
    class ModTagItemView {
        <<workflow record>>
        +id: long
        +name: String
        +status: TagStatus
        +postCount: long
    }
    class TagService {
        <<topic.service.interfaces>>
        +listForMod(query: String, pageable: Pageable) Page~TagView~
        +findPostIdsByTagIds(tagIds: Collection~Long~) Map~Long, Set~Long~~
        +disable(actor: CurrentUser, tagId: long, reason: String) TagView
        +enable(actor: CurrentUser, tagId: long, reason: String) TagView
    }
    class TagServiceImpl {
        <<topic.service.impl>>
        -tagRepository: TagRepository
        -postTagRepository: PostTagRepository
        -auditService: AuditService
        +listForMod(query: String, pageable: Pageable) Page~TagView~
        +findPostIdsByTagIds(tagIds: Collection~Long~) Map~Long, Set~Long~~
        +disable(actor: CurrentUser, tagId: long, reason: String) TagView
        +enable(actor: CurrentUser, tagId: long, reason: String) TagView
        -changeTagStatus(actor: CurrentUser, tagId: long, target: TagStatus, reason: String) TagView
        -normalizeQuery(raw: String) String
    }
    class TagView {
        <<topic record>>
        +id: long
        +name: String
        +status: TagStatus
    }
    class PostQueryService {
        <<post.service.interfaces>>
        +findNonDraftPostIds(postIds: Collection~Long~) Set~Long~
    }
    class TagRepository {
        <<topic.repository>>
        +searchForMod(query: String, pageable: Pageable) Page~Tag~
        +findByIdForUpdate(tagId: Long) Optional~Tag~
    }
    class PostTagRepository {
        <<topic.repository>>
        +findTagPostPairsByTagIdIn(tagIds: Collection~Long~) List~TagPostPair~
    }
    class Tag {
        <<topic.entity>>
        -id: Long
        -name: String
        -status: TagStatus
        -createdAt: Instant
        +changeStatus(target: TagStatus) boolean
        +isActive() boolean
    }
    class TagStatus {
        <<enumeration>>
        ACTIVE
        DISABLED
    }
    class PostTag {
        <<topic.entity>>
        -id: Long
        -tag: Tag
        -post: Post
    }
    class AuditService {
        <<common.service.interfaces>>
        +moderation(e: ModerationEntry) void
        +both(m: ModerationEntry, a: AdminEntry) void
    }
    class AuditServiceImpl {
        <<common.service.impl>>
        -moderationLogRepository: ModerationLogRepository
        -adminLogRepository: AdminLogRepository
    }
    class ModerationLog {
        <<common.entity>>
        -actionType: ModerationActionType
        -reason: String
        -actorId: Long
        -tagId: Long
        -createdAt: Instant
    }
    class AdminLog {
        <<common.entity>>
        -actionType: AdminActionType
        -reason: String
        -actorId: Long
        -tagId: Long
        -createdAt: Instant
    }
    RequestGateFilter ..> AccountGate
    RequestGateFilter ..> TopicWorkflowController : cho đi tiếp
    RequestGateFilter ..> ModTagController : cho đi tiếp
    TopicWorkflowController ..> TopicWorkflowService
    TopicWorkflowController ..> ModTagItemResponse
    TopicWorkflowService <|.. TopicWorkflowServiceImpl
    TopicWorkflowServiceImpl ..> TagService : danh sách, cặp Tag-bài
    TopicWorkflowServiceImpl ..> PostQueryService : lọc bài ngoài nháp
    TopicWorkflowServiceImpl ..> ModTagItemView
    ModTagController ..> TagService
    ModTagController ..> TagStatusRequest
    ModTagController ..> TagResponse
    TagService <|.. TagServiceImpl
    TagServiceImpl ..> TagRepository
    TagServiceImpl ..> PostTagRepository
    TagServiceImpl ..> AuditService
    TagServiceImpl ..> TagView
    TagRepository ..> Tag
    PostTagRepository ..> PostTag
    PostTag "0..*" --> "1" Tag
    Tag --> TagStatus
    AuditService <|.. AuditServiceImpl
    AuditServiceImpl ..> ModerationLog
    AuditServiceImpl ..> AdminLog
```
![Sơ đồ lớp server](diagrams/server-classes.svg)

`AdminLog.tagId` phụ thuộc D2 (cột chưa có trong DB-M10). `ModerationLog.reason` null phụ thuộc D1. `PostQueryService.findNonDraftPostIds` là phương thức mới cần thêm vào hợp đồng của module `post` (ARCH §4, AC-M05-05).

## Thực thi theo thứ tự gọi

### Đọc danh sách

| Thứ tự, chủ | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán | Kết quả |
|---|---|---|---|
| 1 `ModTagsPage` | mở trang hoặc `handleSearchChange(value)` (debounce 300 ms, `page = 0`) → `TopicApi.getModTags(query, page, 20)` → `apiFetch('/mod/tags', {query: {query, page, size}})` | `query`, `page` từ URL | Promise |
| 2 `RequestGateFilter` | `accountGate.check(userId, sid, "/api/v1/mod/tags")` | vai trò hiện tại < MODERATOR → 403; phiên hết → 401 | đi tiếp |
| 3 `TopicWorkflowController.listTags` | kiểm `page >= 0`, `1 <= size <= 100` (sai → 400); `topicWorkflowService.listModTags(query, PageRequest.of(page, size, Sort.by("name")))` | — | `Page<ModTagItemView>` |
| 4 `TopicWorkflowServiceImpl` | `tagService.listForMod(query, pageable)` | — | `Page<TagView>` |
| 5 `TagServiceImpl.listForMod` `@Transactional(readOnly = true)` | `q = normalizeQuery(query)`; `tagRepository.searchForMod(q, pageable)` | `normalizeQuery`: trim, bỏ "#" đầu, chữ thường; rỗng → null. JPQL `where (:q is null or t.name like concat('%', :q, '%'))` | `Page<TagView(id, name, status)>` |
| 6 `TopicWorkflowServiceImpl` | `tagService.findPostIdsByTagIds(tagIds)` | trang rỗng → bỏ qua bước 6–8 | — |
| 7 `TagServiceImpl` | `postTagRepository.findTagPostPairsByTagIdIn(tagIds)` — JPQL chỉ trên `PostTag`: `select new TagPostPair(pt.tag.id, pt.post.id) from PostTag pt where pt.tag.id in :ids` | — | `Map<Long, Set<Long>>` (tagId → postIds) |
| 8 `TopicWorkflowServiceImpl` | `postQueryService.findNonDraftPostIds(allPostIds)` | `post` lọc `publish_state <> DRAFT` trên bảng của mình | `Set<Long>` |
| 9 `TopicWorkflowServiceImpl` | `postCount = postIds.stream().filter(nonDraft::contains).count()`; `new ModTagItemView(id, name, status, postCount)` | Tag không có bài → 0 (DD-UI-48: giữ đếm cả Tag DISABLED) | `Page<ModTagItemView>` |
| 10 `TopicWorkflowController` | `PageResponse.from(page.map(ModTagItemResponse::from))` | — | `200` |
| 11 `ModTagsPage` | `tags = data.items`; `items.length === 0` → `EmptyState` | — | `default` hoặc `no-result` |

### Vô hiệu hóa hoặc kích hoạt lại

| Thứ tự, chủ | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán | Kết quả |
|---|---|---|---|
| 1 `ModTagsPage` | nút dòng → `handleOpenDialog(tag, action)` | `action = tag.status === 'ACTIVE' ? 'disable' : 'enable'`; `dialogTarget = {tag, action}` | dialog mở, `reason = ''` |
| 2 `TagStateDialog` | `handleSubmit()` → `onConfirm(tag.id, action, reason)` | — | — |
| 3 `ModTagsPage` | `handleConfirmStateChange(tagId, action, reason)` → `TopicApi.disableTag(tagId, reason.trim() \|\| undefined)` hoặc `enableTag(...)` | `pending = true`; `meta.handledCodes = ['FORBIDDEN', 'NOT_FOUND']` | — |
| 4 `TopicApi` | `apiFetch('/mod/tags/' + tagId + '/disable', {method: 'POST', body: {reason: reason ?? null}})` | `TOKEN_EXPIRED` → `apiFetch` refresh một lần rồi gửi lại | — |
| 5 `RequestGateFilter` | `accountGate.check(...)` | A07; SC-M05-007 E3–E5, SC-M05-008 E4–E6 | đi tiếp hoặc 401/403, **không ghi** |
| 6 `ModTagController.disable` | `CurrentUser actor = CurrentUser.require()`; `tagService.disable(actor, tagId, request.reason())` | vai trò trong `actor` là vai trò DB từ cổng chặn | — |
| 7 `TagServiceImpl.changeTagStatus` `@Transactional` | `tagRepository.findByIdForUpdate(tagId)` | không có → `BusinessException.notFound("tag")` → 404, rollback (chưa ghi gì) | `Tag` đã khóa |
| 8 `TagServiceImpl` | `boolean changed = tag.changeStatus(DISABLED \| ACTIVE)` | `changeStatus`: nếu `status == target` trả `false`; ngược lại `status = target`, trả `true` | — |
| 9 `TagServiceImpl` | nếu `changed`: `ModerationEntry.of(actor.id(), DISABLE_TAG \| ENABLE_TAG, r).tag(tagId)`; `actor.isAdmin()` → `auditService.both(m, AdminEntry.of(...).tag(tagId))`, ngược lại `auditService.moderation(m)` | `r = reason == null \|\| reason.isBlank() ? null : reason.trim()` (G2) | Insert log trong cùng giao dịch. `!changed` → bỏ qua (G1) |
| 10 `TagServiceImpl` | `return new TagView(tag.id, tag.name, tag.status)` | commit: Hibernate flush `UPDATE tags SET status = ?` cùng các insert log | `TagView` |
| 11 `ModTagController` | `TagResponse.from(view)` | — | `200` |
| 12 `ModTagsPage.onSuccess` | `queryClient.setQueryData(["topic","mod-tags",…])`: thay `status` của dòng `id`, **giữ `postCount`**; `invalidateQueries({queryKey: ["topic"]})` | — | — |
| 13 `ModTagsPage` | `dialogTarget = null`, `pending = false` | — | dialog đóng, dòng đổi trạng thái và nút |

**Giao dịch và đồng thời.** `TagServiceImpl.changeTagStatus` là ranh giới giao dịch. Lỗi ghi log → rollback cả trạng thái Tag. Khóa bi quan trên dòng `tags`: lệnh đồng thời thứ hai chờ, đọc trạng thái mới và rơi vào nhánh không đổi (G4). Không có hiệu ứng sau commit: không thông báo, không SSE, không tính lại Trending (G5). Lệnh không cần `workflow` vì chỉ ghi `topic` và `common`.

**Hiệu năng danh sách (đề xuất về sau).** Bước 7–8 trả mọi id bài của 20 Tag trên trang. Với Tag rất phổ biến, có thể thay bằng một hàm đếm theo lô ở `post` nhận cặp Tag–bài; chưa cần ở MS1.

**Lỗi ở client.**

| Kết quả | Xử lý | UI |
|---|---|---|
| `200` | bước 12–13 | dialog đóng, dòng cập nhật |
| `401 TOKEN_EXPIRED` | `apiFetch` refresh rồi gửi lại | trong suốt |
| `401 UNAUTHENTICATED` | handler mutation toàn cục mở hộp đăng nhập (ARCH §6.5 Q5) | dialog giữ lý do |
| `403 FORBIDDEN` | màn hình xử lý: đóng dialog, `navigate` tới trang không có quyền | ErrorPage |
| `404 NOT_FOUND`, `5xx`, lỗi mạng | màn hình xử lý | `disable-error` / `enable-error`, giữ lý do |

## Sơ đồ tuần tự

### Client

```mermaid
sequenceDiagram
    autonumber
    actor Mod as Mod hoặc Admin
    participant Page as ModTagsPage
    participant Dlg as TagStateDialog
    participant Api as TopicApi
    participant Fetch as SharedApi
    participant Server
    Mod->>Page: mở /mod/tags hoặc nhập từ khóa Tìm Tag
    Page->>Page: handleSearchChange(value), page = 0
    Page->>Api: getModTags(query, page, size)
    Api->>Fetch: apiFetch("/mod/tags", {query, page, size})
    Fetch->>Server: GET /api/v1/mod/tags?query=&page=0&size=20
    Server-->>Fetch: 200 PageResponse(ModTagItemResponse)
    Fetch-->>Api: PagedResult(ModTagItem)
    Api-->>Page: tags
    Note over Page: DataTable, hoặc EmptyState khi rỗng
    Mod->>Page: bấm "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng
    Page->>Page: handleOpenDialog(tag, action)
    Page->>Dlg: mở TagStateDialog(tag, action)
    Mod->>Dlg: nhập lý do (không bắt buộc), bấm nút chính
    Dlg->>Page: handleSubmit() gọi onConfirm(tag.id, action, reason)
    Page->>Page: handleConfirmStateChange(tagId, action, reason), pending = true
    Page->>Api: disableTag(tagId, reason) hoặc enableTag(tagId, reason)
    Note over Dlg: aria-busy, nút "Đang vô hiệu hóa…"
    Api->>Fetch: apiFetch("/mod/tags/{tagId}/disable" hoặc "/enable", POST {reason})
    Fetch->>Server: POST /api/v1/mod/tags/{tagId}/disable
    alt 200
        Server-->>Fetch: 200 TagResponse(id, name, status)
        Fetch-->>Api: TagView
        Api-->>Page: onSuccess(TagView)
        Page->>Page: thay status của dòng, giữ postCount, invalidateQueries(["topic"])
        Page->>Dlg: dialogTarget = null, đóng
        Note over Page: dòng đổi StatusLabel và nút
    else 401 UNAUTHENTICATED
        Server-->>Fetch: 401
        Fetch-->>Api: ApiError UNAUTHENTICATED
        Api-->>Dlg: mở hộp đăng nhập, giữ lý do
    else 403 FORBIDDEN
        Server-->>Fetch: 403 FORBIDDEN
        Fetch-->>Api: ApiError FORBIDDEN
        Api-->>Page: onError
        Page->>Page: đóng dialog, chuyển trang không có quyền
    else 404, 5xx hoặc lỗi mạng
        Server-->>Fetch: lỗi
        Fetch-->>Api: ApiError
        Api-->>Dlg: error
        Note over Dlg: InlineAlert "Chưa vô hiệu hóa được Tag", giữ lý do
    end
```
![Sơ đồ tuần tự client](diagrams/client-sequence.svg)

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

`401 TOKEN_EXPIRED` được `apiFetch` xử lý trước mọi nhánh trên (refresh một lần rồi gửi lại).

### Server — đọc danh sách

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant WCtl as TopicWorkflowController
    participant WSvc as TopicWorkflowServiceImpl
    participant Svc as TagServiceImpl
    participant TagRepo as TagRepository
    participant PtRepo as PostTagRepository
    participant PostQ as PostQueryService
    Gate->>Gate: accountGate.check(userId, sid, path), vai trò hiện tại MODERATOR trở lên
    Gate->>WCtl: listTags(query, page, size)
    WCtl->>WSvc: listModTags(query, PageRequest.of(page, size, Sort.by("name")))
    WSvc->>Svc: listForMod(query, pageable)
    Svc->>Svc: q = normalizeQuery(query)
    Svc->>TagRepo: searchForMod(q, pageable)
    TagRepo-->>Svc: Page(Tag)
    Svc-->>WSvc: Page(TagView)
    WSvc->>Svc: findPostIdsByTagIds(tagIds)
    Svc->>PtRepo: findTagPostPairsByTagIdIn(tagIds)
    PtRepo-->>Svc: List(TagPostPair)
    Svc-->>WSvc: Map(tagId, Set(postId))
    WSvc->>PostQ: findNonDraftPostIds(allPostIds)
    PostQ-->>WSvc: Set(postId)
    WSvc->>WSvc: new ModTagItemView(id, name, status, postCount)
    WSvc-->>WCtl: Page(ModTagItemView)
    WCtl-->>Gate: 200 PageResponse(ModTagItemResponse)
```
![Sơ đồ tuần tự server: đọc danh sách](diagrams/server-list-sequence.svg)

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

### Server — đổi trạng thái

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant Ctl as ModTagController
    participant Svc as TagServiceImpl
    participant TagRepo as TagRepository
    participant Tag as Tag
    participant Audit as AuditServiceImpl
    Gate->>Gate: accountGate.check(userId, sid, path)
    alt phiên hết hoặc vai trò hiện tại dưới MODERATOR
        Gate-->>Gate: 401 UNAUTHENTICATED hoặc 403 FORBIDDEN, không ghi
    else cho đi tiếp
        Gate->>Ctl: disable(tagId, TagStatusRequest(reason))
        Ctl->>Svc: disable(actor, tagId, reason)
        Note over Svc: @Transactional bắt đầu
        Svc->>TagRepo: findByIdForUpdate(tagId)
        alt không có Tag
            TagRepo-->>Svc: Optional.empty
            Svc-->>Ctl: BusinessException NOT_FOUND, rollback
            Ctl-->>Gate: 404 NOT_FOUND
        else có Tag
            TagRepo-->>Svc: Tag (SELECT … FOR UPDATE)
            Svc->>Tag: changeStatus(DISABLED)
            Tag-->>Svc: changed
            opt changed
                alt người làm là ADMIN
                    Svc->>Audit: both(ModerationEntry DISABLE_TAG, AdminEntry DISABLE_TAG)
                else Mod
                    Svc->>Audit: moderation(ModerationEntry DISABLE_TAG)
                end
                Audit-->>Svc: insert moderation_logs, admin_logs
            end
            Svc->>Svc: new TagView(id, name, status)
            Note over Svc: commit, flush UPDATE tags SET status
            Svc-->>Ctl: TagView
            Ctl-->>Gate: 200 TagResponse
        end
    end
```
![Sơ đồ tuần tự server: đổi trạng thái](diagrams/server-status-sequence.svg)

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

Kích hoạt lại đi cùng đường với `enable(actor, tagId, reason)`, `changeStatus(ACTIVE)` và loại `ENABLE_TAG`.

## Kiểm thử và quyết định còn mở

| SC và nhánh | Đầu vào | HTTP | Ghi, hiệu ứng, UI |
|---|---|---|---|
| SC-M05-007 M1–M2 | Mod Mai, abc ACTIVE, lý do "Ngừng hiển thị trong khủng hoảng" | 200 `status=DISABLED` | `tags.status=DISABLED`; 1 dòng `moderation_logs` DISABLE_TAG, tag abc, lý do; `post_tags` của P530 giữ nguyên; dòng abc hiện "Vô hiệu hóa" + nút "Kích hoạt lại", `postCount` giữ 2 |
| SC-M05-007 E1 | abc đã DISABLED | 200 `status=DISABLED` | Không ghi log (G1); dialog đóng |
| SC-M05-007 E2 | lý do trống | 200 | log với `reason = null` (D1) |
| SC-M05-007 E3 | Mod đã bị giáng trong phiên | 403 `FORBIDDEN` | Không ghi; trang không có quyền |
| SC-M05-007 E4 | Guest gọi API | 401 `UNAUTHENTICATED` | Không ghi; route `/mod/tags` đưa tới `/login` |
| SC-M05-007 E5 | User | 403 `FORBIDDEN` | Không ghi |
| SC-M05-007 E6 | Admin An | 200 | 1 dòng `moderation_logs` + 1 dòng `admin_logs` DISABLE_TAG (D2) |
| SC-M05-008 M1–M2 | Mod Mai, abc DISABLED, lý do "Khủng hoảng đã qua" | 200 `status=ACTIVE` | `tags.status=ACTIVE`; log ENABLE_TAG; P531 không có liên kết abc mới |
| SC-M05-008 E1 | abc đã ACTIVE | 200 `status=ACTIVE` | Không ghi log (G1) |
| SC-M05-008 E2 | điểm Trending kỳ gần nhất 0 | 200 | Không ghi `tag_trending_stats`; Trending đợi kỳ sau (G5) |
| SC-M05-008 E3 | lý do trống | 200 | log `reason = null` (D1) |
| SC-M05-008 E4 / E5 / E6 | vai trò cũ / Guest / User | 403 / 401 / 403 | Không ghi |
| SC-M05-008 E7 | Admin An | 200 | 2 dòng log ENABLE_TAG |
| DD-UI-48 | abc có 2 bài đăng + 1 bản nháp | 200 danh sách | `postCount = 2` |
| Chỉ triển khai (G4) | Hai Mod cùng vô hiệu hóa abc | 200 cả hai | Đúng 1 dòng log |
| Chỉ triển khai | `tagId` không tồn tại | 404 `NOT_FOUND` | Không ghi; `disable-error` |
| Chỉ triển khai | lỗi mạng | — | `disable-error`, giữ lý do, bấm lại được |
| Chỉ triển khai (G3) | tìm "#ABC" | 200 | khớp `abc` |

**Còn mở.**

- D1, D2: chờ cập nhật DB (mục 2.4 của [analysis-design](analysis-design.md)).
- Trạng thái `enable-dialog/busy/error` là đề xuất, chưa có artboard. Ghi ở [arch-conflicts](../arch-conflicts.md) mục UI.
- Chữ ký `disable(actor: CurrentUser, tagId, reason)` tinh chỉnh ARCH §5.10 (AC-M05-02). `PostQueryService.findNonDraftPostIds` cần bổ sung vào ARCH §4 (AC-M05-05).
