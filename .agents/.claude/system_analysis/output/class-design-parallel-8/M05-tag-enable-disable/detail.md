<!-- [Vietnamese Doc] Đặc tả triển khai. Định danh kỹ thuật viết bằng tiếng Anh. -->

# Vô hiệu hóa và kích hoạt lại Tag (M05) — đặc tả triển khai

**Actor:** Mod (ACT-003) hoặc Admin (ACT-007). **Kích hoạt:** mở `/mod/tags`, chọn thao tác trên một dòng Tag. **Phạm vi:** đọc danh sách Tag cho kiểm duyệt; hai lệnh `disable` và `enable`. **Tiền điều kiện:** có phiên; vai trò hiện tại là MODERATOR hoặc ADMIN. **Kết quả:** `tags.status` đổi, nhật ký kiểm duyệt (và nhật ký Admin khi người làm là Admin) được ghi cùng giao dịch; dòng trên bảng cập nhật. Mọi hệ quả khác (ẩn khỏi gợi ý, danh sách Tag, nhãn trên bài, Trending) là **phía đọc** lọc theo `status = ACTIVE`, lệnh không ghi gì thêm.

Nguồn: SC-M05-007, SC-M05-008 · [kết quả phân tích và thiết kế tĩnh](analysis-design.md) · [báo cáo](report.md).

## Yêu cầu và hợp đồng thiết kế

| Nhánh | Yêu cầu | Thao tác |
|---|---|---|
| Vô hiệu hóa Tag đang hoạt động | FR-M05-09.01–.03, .07; BR-M05-26 | A03, A05 |
| Kích hoạt lại Tag đã vô hiệu hóa | FR-M05-10.01–.03, .06; BR-M05-27 | A04, A05 |
| Admin làm: thêm nhật ký Admin | FR-M10-14.01–.03, .09 | A06 |
| Tag đã ở trạng thái đích | FR-M05-09.05, 10.05 | A03/A04 nhánh không đổi (G1) |
| Không phải Mod/Admin, vai trò cũ, phiên hết | FR-M05-09.04, 10.04; FR-M01-06.04 | A07 |
| Không có thao tác sửa, gộp, xóa Tag | FR-M05-09.06, BR-M05-25 | Không có endpoint; `Tag.name` không có setter |

### HTTP

| Lệnh | Request | Thành công | Lỗi |
|---|---|---|---|
| Đọc danh sách | `GET /api/v1/mod/tags?query=&page=0&size=20` | `200` `PageResponse<ModTagResponse>` | `401 UNAUTHENTICATED`, `403 FORBIDDEN` (cổng chặn) |
| Vô hiệu hóa | `POST /api/v1/mod/tags/{tagId}/disable` body `{"reason": "Ngừng hiển thị trong khủng hoảng"}` hoặc `{"reason": null}` | `200` `ModTagResponse` (cả khi Tag đã DISABLED) | `401`, `403 FORBIDDEN`, `404 NOT_FOUND` |
| Kích hoạt lại | `POST /api/v1/mod/tags/{tagId}/enable` body như trên | `200` `ModTagResponse` (cả khi Tag đã ACTIVE) | như trên |

```json
{ "id": 42, "name": "abc", "status": "DISABLED", "postCount": 2 }
```

Không thêm mã lỗi riêng: frontend không cần xử lý khác ngoài các mã chung (ARCH §6.5 quy tắc chọn mã). Lệnh lặp trả 200, không phải 409, vì FR yêu cầu "giữ nguyên trạng thái" chứ không coi là lỗi.

### Sơ đồ lớp

```mermaid
classDiagram
    direction LR
    class ModTagsPage {
        <<page>>
        -query: string
        -page: number
        -pendingAction: PendingTagAction | null
        -statusMutation: UseMutationResult
        +openDialog(row: ModTagRow, action: TagAction) void
        +onConfirm(reason: string) void
        +onCancel() void
    }
    class TagStatusDialog {
        <<component>>
        +tag: ModTagRow
        +action: TagAction
        +busy: boolean
        +error: ApiError | null
        -reason: string
        +onConfirm(reason: string) void
        +onCancel() void
    }
    class SearchField {
        <<ui-kit>>
        +value: string
        +placeholder: string
        +onSubmit(q: string) void
    }
    class DataTable {
        <<ui-kit>>
        +columns: Column[]
        +rows: ModTagRow[]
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
    class topicApi {
        <<module api.ts>>
        +getModTags(params: ModTagQuery) Promise~PageResponse~ModTagRow~~
        +disableTag(id: number, body: TagStatusBody) Promise~ModTagRow~
        +enableTag(id: number, body: TagStatusBody) Promise~ModTagRow~
        +useModTags(params: ModTagQuery) UseQueryResult
        +useTagStatusMutation() UseMutationResult
    }
    class apiFetch {
        <<shared/api.ts>>
        +apiFetch~T~(path: string, options: RequestOptions) Promise~T~
    }
    class ModTagRow {
        <<type>>
        +id: number
        +name: string
        +status: ACTIVE | DISABLED
        +postCount: number
    }
    ModTagsPage *-- SearchField
    ModTagsPage *-- DataTable
    DataTable *-- StatusLabel
    ModTagsPage *-- TagStatusDialog
    TagStatusDialog *-- Dialog
    TagStatusDialog *-- TextArea
    TagStatusDialog *-- InlineAlert
    ModTagsPage ..> topicApi
    topicApi ..> apiFetch
    topicApi ..> ModTagRow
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
    class ModTagController {
        <<topic.controller>>
        +list(query: String, page: int, size: int) PageResponse~ModTagResponse~
        +disable(tagId: long, body: TagStatusRequest) ModTagResponse
        +enable(tagId: long, body: TagStatusRequest) ModTagResponse
    }
    class TagStatusRequest {
        <<record>>
        +reason: String
    }
    class ModTagResponse {
        <<record>>
        +id: long
        +name: String
        +status: String
        +postCount: long
        +from(view: TagView) ModTagResponse
    }
    class TagService {
        <<topic.service.interfaces>>
        +listForModeration(query: String, page: int, size: int) PageResponse~TagView~
        +disable(actorId: long, actorRole: UserRole, tagId: long, reason: String) TagView
        +enable(actorId: long, actorRole: UserRole, tagId: long, reason: String) TagView
    }
    class TagServiceImpl {
        <<topic.service.impl>>
        -changeStatus(actorId, actorRole, tagId, reason, target: TagStatus) TagView
        -writeAudit(actorId, actorRole, type, tagId, reason) void
    }
    class TagNames {
        <<topic.service>>
        +normalize(raw: String) String
    }
    class TagView {
        <<topic record>>
        +id: long
        +name: String
        +status: TagStatus
        +postCount: long
    }
    class TagRepository {
        <<topic.repository>>
        +findByIdForUpdate(id: long) Optional~Tag~
        +searchForModeration(q: String, pageable: Pageable) Page~Tag~
    }
    class PostTagRepository {
        <<topic.repository>>
        +countLinkedPosts(tagIds: Collection~Long~) List~TagPostCount~
    }
    class Tag {
        <<topic.entity>>
        -id: Long
        -name: String
        -status: TagStatus
        -createdAt: Instant
        +disable() boolean
        +enable() boolean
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
        -postId: Long
    }
    class AuditService {
        <<common.service.interfaces>>
        +moderation(e: ModerationEntry) void
        +both(m: ModerationEntry, a: AdminEntry) void
    }
    class AuditServiceImpl {
        <<common.service.impl>>
    }
    class ModerationLogRepository {
        <<common.repository>>
    }
    class AdminLogRepository {
        <<common.repository>>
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
    RequestGateFilter ..> ModTagController : cho đi tiếp
    ModTagController ..> TagService
    ModTagController ..> TagStatusRequest
    ModTagController ..> ModTagResponse
    TagService <|.. TagServiceImpl
    TagServiceImpl ..> TagNames
    TagServiceImpl ..> TagRepository
    TagServiceImpl ..> PostTagRepository
    TagServiceImpl ..> AuditService
    TagServiceImpl ..> TagView
    TagRepository ..> Tag
    PostTagRepository ..> PostTag
    PostTag "0..*" --> "1" Tag
    Tag --> TagStatus
    AuditService <|.. AuditServiceImpl
    AuditServiceImpl ..> ModerationLogRepository
    AuditServiceImpl ..> AdminLogRepository
    ModerationLogRepository ..> ModerationLog
    AdminLogRepository ..> AdminLog
```
![Sơ đồ lớp server](diagrams/server-classes.svg)

`AdminLog.tagId` phụ thuộc D2 (cột chưa có trong DB-M10). `ModerationLog.reason` null phụ thuộc D1.

## Thực thi theo thứ tự gọi

### Đọc danh sách

| Thứ tự, chủ | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán | Kết quả |
|---|---|---|---|
| 1 `ModTagsPage` | `useModTags({query, page})` → `getModTags({query: query \|\| undefined, page, size: 20})` → `apiFetch('/mod/tags', {query})` | `query`, `page` từ URL | Promise |
| 2 `RequestGateFilter` | `accountGate.check(userId, sid, "/api/v1/mod/tags")` | vai trò hiện tại < MODERATOR → 403; phiên hết → 401 | đi tiếp |
| 3 `ModTagController.list` | `tagService.listForModeration(query, page, size)` | — | `PageResponse<TagView>` |
| 4 `TagServiceImpl` | `TagNames.normalize(query)` | bỏ "#" đầu, chữ thường, trim; rỗng → null | `q` |
| 5 `TagServiceImpl` | `tagRepository.searchForModeration(q, PageRequest.of(page, size, Sort.by("name")))` | `@Transactional(readOnly = true)` | `Page<Tag>` |
| 6 `TagServiceImpl` | `postTagRepository.countLinkedPosts(ids)` — JPQL: `select pt.tag.id, count(pt) from PostTag pt, Post p where p.id = pt.postId and p.publishState <> DRAFT and pt.tag.id in :ids group by pt.tag.id` | Tag không có dòng → 0 | `Map<Long, Long>` |
| 7 `TagServiceImpl` | `new TagView(tag.id, tag.name, tag.status, counts.getOrDefault(id, 0))`; `PageResponse.from(page.map(...))` | — | trang |
| 8 `ModTagController` | `page.map(ModTagResponse::from)` | — | `200` |
| 9 `ModTagsPage` | `DataTable.rows = data.items`; `items.length === 0` → `EmptyState` | — | `default` hoặc `no-result` |

### Vô hiệu hóa hoặc kích hoạt lại

| Thứ tự, chủ | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán | Kết quả |
|---|---|---|---|
| 1 `ModTagsPage` | nút dòng → `setPendingAction({tag: row, action})` | `action = row.status === 'ACTIVE' ? 'disable' : 'enable'` | dialog mở, `reason = ''` |
| 2 `TagStatusDialog` | `onConfirm(reason)` → `statusMutation.mutate({id: tag.id, action, reason: reason.trim() \|\| null})` | `meta.handledCodes = ['FORBIDDEN', 'NOT_FOUND']` | `busy = true` |
| 3 `topicApi` | `disableTag(id, {reason})` hoặc `enableTag(...)` → `apiFetch('/mod/tags/' + id + '/disable', {method: 'POST', body})` | `TOKEN_EXPIRED` → `apiFetch` refresh một lần rồi gửi lại | — |
| 4 `RequestGateFilter` | `accountGate.check(...)` | như đọc danh sách (A07; SC-M05-007 E3–E5, SC-M05-008 E4–E6) | đi tiếp hoặc 401/403, **không ghi** |
| 5 `ModTagController.disable` | `CurrentUser me = CurrentUser.require()`; `tagService.disable(me.id(), me.role(), tagId, body.reason())` | `me.role()` là vai trò từ cổng chặn | — |
| 6 `TagServiceImpl.changeStatus` `@Transactional` | `tagRepository.findByIdForUpdate(tagId)` | không có → `BusinessException.notFound("tag")` → 404, rollback (chưa ghi gì) | `Tag` đã khóa |
| 7 `TagServiceImpl` | `boolean changed = target == DISABLED ? tag.disable() : tag.enable()` | `Tag.disable()`: nếu `status == DISABLED` trả `false`; ngược lại `status = DISABLED`, trả `true`. `enable()` đối xứng | — |
| 8 `TagServiceImpl` | nếu `changed`: `writeAudit(actorId, actorRole, DISABLE_TAG \| ENABLE_TAG, tagId, normalizedReason)` | `normalizedReason = reason == null \|\| reason.isBlank() ? null : reason.trim()` (G2). `ModerationEntry.of(actorId, type, r).tag(tagId)`; `actorRole == ADMIN` → `auditService.both(m, AdminEntry.of(actorId, type, r).tag(tagId))`, ngược lại `auditService.moderation(m)` | Insert log trong cùng giao dịch. `!changed` → bỏ qua (G1) |
| 9 `TagServiceImpl` | `postTagRepository.countLinkedPosts(List.of(tagId))` | — | `postCount` |
| 10 `TagServiceImpl` | `return new TagView(...)` | commit: Hibernate flush `UPDATE tags SET status = ?` (entity được quản lý) cùng các insert log | `TagView` |
| 11 `ModTagController` | `ModTagResponse.from(view)` | — | `200` |
| 12 `topicApi.onSuccess` | `queryClient.setQueryData(["topic","modTags",…], thay dòng id)`; `invalidateQueries({queryKey: ["topic"]})` | — | — |
| 13 `ModTagsPage` | `setPendingAction(null)` | — | dialog đóng, dòng đổi trạng thái và nút |

**Giao dịch và đồng thời.** `TagServiceImpl.changeStatus` là ranh giới giao dịch. Lỗi ghi log → rollback cả trạng thái Tag. Khóa bi quan trên dòng `tags`: lệnh đồng thời thứ hai chờ, đọc trạng thái mới và rơi vào nhánh không đổi (G4). Không có hiệu ứng sau commit: không thông báo, không SSE, không tính lại Trending (G5).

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
    participant Dlg as TagStatusDialog
    participant Api as topic api.ts
    participant Fetch as apiFetch
    participant Server
    Mod->>Page: mở /mod/tags
    Page->>Api: useModTags({query, page})
    Api->>Fetch: apiFetch("/mod/tags", {query})
    Fetch->>Server: GET /api/v1/mod/tags?query=&page=0&size=20
    Server-->>Fetch: 200 PageResponse<ModTagResponse>
    Fetch-->>Page: data.items
    Note over Page: DataTable, hoặc EmptyState khi rỗng
    Mod->>Page: bấm "Vô hiệu hóa" hoặc "Kích hoạt lại" trên dòng
    Page->>Dlg: setPendingAction({tag, action}), open
    Mod->>Dlg: nhập lý do (không bắt buộc), bấm nút chính
    Dlg->>Page: onConfirm(reason)
    Page->>Api: statusMutation.mutate({id, action, reason})
    Note over Dlg: busy, aria-busy, nút "Đang vô hiệu hóa…"
    Api->>Fetch: apiFetch("/mod/tags/{id}/disable" hoặc "/enable", POST {reason})
    Fetch->>Server: POST /api/v1/mod/tags/{id}/disable
    alt 200
        Server-->>Fetch: 200 ModTagResponse
        Fetch-->>Api: ModTagRow
        Api->>Api: setQueryData dòng id, invalidateQueries(["topic"])
        Api-->>Page: onSuccess
        Page->>Dlg: setPendingAction(null), đóng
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

`401 TOKEN_EXPIRED` được `apiFetch` xử lý trước mọi nhánh trên (refresh một lần rồi gửi lại).

### Server — đọc danh sách

```mermaid
sequenceDiagram
    autonumber
    participant Gate as RequestGateFilter
    participant Ctl as ModTagController
    participant Svc as TagServiceImpl
    participant TagRepo as TagRepository
    participant PtRepo as PostTagRepository
    Gate->>Gate: accountGate.check(userId, sid, path), vai trò hiện tại MODERATOR trở lên
    Gate->>Ctl: list(query, page, size)
    Ctl->>Svc: listForModeration(query, page, size)
    Svc->>Svc: q = TagNames.normalize(query)
    Svc->>TagRepo: searchForModeration(q, PageRequest.of(page, size, Sort.by("name")))
    TagRepo-->>Svc: Page<Tag>
    Svc->>PtRepo: countLinkedPosts(tagIds)
    PtRepo-->>Svc: List<TagPostCount>
    Svc->>Svc: new TagView(id, name, status, postCount)
    Svc-->>Ctl: PageResponse<TagView>
    Ctl-->>Gate: 200 PageResponse<ModTagResponse>
```
![Sơ đồ tuần tự server: đọc danh sách](diagrams/server-list-sequence.svg)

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
    participant PtRepo as PostTagRepository
    Gate->>Gate: accountGate.check(userId, sid, path)
    alt phiên hết hoặc vai trò hiện tại dưới MODERATOR
        Gate-->>Gate: 401 UNAUTHENTICATED hoặc 403 FORBIDDEN, không ghi
    else cho đi tiếp
        Gate->>Ctl: disable(tagId, TagStatusRequest(reason))
        Ctl->>Svc: disable(me.id, me.role, tagId, reason)
        Note over Svc: @Transactional bắt đầu
        Svc->>TagRepo: findByIdForUpdate(tagId)
        alt không có Tag
            TagRepo-->>Svc: Optional.empty
            Svc-->>Ctl: BusinessException NOT_FOUND, rollback
            Ctl-->>Gate: 404 NOT_FOUND
        else có Tag
            TagRepo-->>Svc: Tag (SELECT … FOR UPDATE)
            Svc->>Tag: disable()
            Tag-->>Svc: changed
            opt changed
                alt người làm là ADMIN
                    Svc->>Audit: both(ModerationEntry DISABLE_TAG, AdminEntry DISABLE_TAG)
                else Mod
                    Svc->>Audit: moderation(ModerationEntry DISABLE_TAG)
                end
                Audit-->>Svc: insert moderation_logs, admin_logs
            end
            Svc->>PtRepo: countLinkedPosts([tagId])
            PtRepo-->>Svc: postCount
            Svc->>Svc: new TagView(id, name, status, postCount)
            Note over Svc: commit, flush UPDATE tags SET status
            Svc-->>Ctl: TagView
            Ctl-->>Gate: 200 ModTagResponse
        end
    end
```
![Sơ đồ tuần tự server: đổi trạng thái](diagrams/server-status-sequence.svg)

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

Kích hoạt lại đi cùng đường với `enable(...)`, `Tag.enable()` và loại `ENABLE_TAG`.

## Kiểm thử và quyết định còn mở

| SC và nhánh | Đầu vào | HTTP | Ghi, hiệu ứng, UI |
|---|---|---|---|
| SC-M05-007 M1–M2 | Mod Mai, abc ACTIVE, lý do "Ngừng hiển thị trong khủng hoảng" | 200 `status=DISABLED, postCount=2` | `tags.status=DISABLED`; 1 dòng `moderation_logs` DISABLE_TAG, tag abc, lý do; `post_tags` của P530 giữ nguyên; dòng abc hiện "Vô hiệu hóa" + nút "Kích hoạt lại" |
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
| Chỉ triển khai (G4) | Hai Mod cùng vô hiệu hóa abc | 200 cả hai | Đúng 1 dòng log |
| Chỉ triển khai | `tagId` không tồn tại | 404 `NOT_FOUND` | Không ghi; `disable-error` |
| Chỉ triển khai | lỗi mạng | — | `disable-error`, giữ lý do, bấm lại được |
| Chỉ triển khai (G3) | tìm "#ABC" | 200 | khớp `abc` |

**Còn mở.**

- D1, D2: chờ cập nhật DB (mục 2.4 của [analysis-design](analysis-design.md)).
- Trạng thái `enable-dialog/busy/error` là đề xuất, chưa có artboard. Ghi ở [arch-conflicts](../arch-conflicts.md) mục UI.
- Chữ ký `disable(actorId, actorRole, tagId, reason)` tinh chỉnh ARCH §5.10 (AC-M05-02).
