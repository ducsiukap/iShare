# M05 · Hợp đồng và trình tự thực thi

[Vietnamese Doc] Bản thiết kế chờ duyệt · 06/12/2026. Các chữ ký dưới đây mô tả triển khai đề xuất cho [hành trình và lớp phân tích](analysis-design.md).

## 1. Hợp đồng tại biên

| Request dưới `/api/v1` | Đầu vào | Thành công |
|---|---|---|
| GET `/mod/tags?filter=abc&page=0` | Bộ lọc tùy chọn và số trang từ 0. Đề xuất dùng kích thước mặc định 20 theo ví dụ ARCH §6. | 200 `{items:[{id,name,status,postCount}],page,size,totalItems,totalPages}`. Danh sách rỗng hợp lệ. |
| POST `/mod/tags/{id}/disable` | ID từ path, body `{"reason":"…"}` hoặc `{}`. Đích DISABLED. | 200 `{id,name,status:"DISABLED"}`. |
| POST `/mod/tags/{id}/enable` | Cùng kiểu body. Đích ACTIVE. | 200 `{id,name,status:"ACTIVE"}`. |

ID màn hình lấy từ projection. Tên trong JSON giữ dạng lưu trữ, ví dụ `abc`. Thành phần hiển thị thêm #. POST chỉ cập nhật ba trường trả về trên dòng có cùng ID. Bộ đếm là dữ liệu của GET. Đề xuất tìm chuỗi con theo tên chuẩn hóa, bỏ khoảng trắng ngoài và một dấu # đầu, chuyển về chữ thường, giữ dấu tiếng Việt và xem ký tự tìm là ký tự thường. Bind tham số truy vấn. Thứ tự `name, id` ổn định giữa các trang.

Cả GET và POST đi qua xác thực và RequestGateFilter. Cổng kiểm `sid`, kiểm vai trò hiện tại cho đường dẫn quản trị, cập nhật SecurityContext. Cho phép MODERATOR và ADMIN. `CurrentUser.require()` cung cấp actorId cho controller. Đề xuất service dùng `CurrentUser.require().isAdmin()` từ cùng principal đã qua cổng để chọn loại audit, giữ nguyên hai chữ ký public trong ARCH §5.10. Body chỉ mang reason. Chuỗi trống hoặc toàn khoảng trắng được chuẩn hóa thành null. HTTP sử dụng ProblemDetail và các mã chung của ARCH §6.5.

## 2. Các lớp thiết kế

### Client

```mermaid
classDiagram
direction TB
class ModTagsPage {
  +string filter
  +number page
  +ModTagRow[] rows
  +number totalPages
  -TagSelection selectionOrNull
  +setFilter(text)
  +setPage(page)
  +open(row, action)
  +confirm(reason)
  +mergeRow(view)
  +close()
}
class TagStateDialog {
  +ModTagRow row
  +TagAction action
  +string reason
  +boolean pending
  +string errorOrNull
  +onConfirm(reason)
  +onClose()
}
class ModTagRow {
  +number id
  +string name
  +TagStatus status
  +number postCount
}
class TagSelection {
  +ModTagRow row
  +TagAction action
}
class TopicApi {
  +getModTags(filter, page) Promise~TagPage~
  +disableTag(id, reason) Promise~TagView~
  +enableTag(id, reason) Promise~TagView~
}
class TagView {
  +number id
  +string name
  +TagStatus status
}
class TagPage {
  +ModTagRow[] items
  +number page
  +number size
  +number totalItems
  +number totalPages
}
class ApiClient {
  +apiFetch(path, options) Promise
}
ModTagsPage *-- TagStateDialog
ModTagsPage --> TagSelection
TagSelection --> ModTagRow
ModTagsPage ..> TopicApi : đọc và ghi
TopicApi --> ApiClient
TopicApi ..> TagView
TopicApi ..> TagPage
TagPage --> ModTagRow
```

![Thuộc tính và trách nhiệm của các lớp client](diagrams/client-classes.svg)

`ModTagsPage` sở hữu selection và phối hợp hook `useModTags(filter,page)` cùng mutation. `TagStateDialog` nhận pending/error từ mutation, giữ reason cục bộ và phát sự kiện. `TagAction = 'disable' | 'enable'` được chụp tại lúc mở. Khi nhận HTTP 200, page ghép TagView vào các dòng cùng ID trong cache quản trị, đồng bộ lại query đang hiển thị nếu cần và đóng dialog. Khi tải lại dữ liệu, dùng đúng khóa filter/page. Nút gửi và các lối đóng bị khóa lúc chờ để bảo toàn ý định đã gửi.

### Server

```mermaid
classDiagram
direction TB
class ModTagController {
  +list(filter, page) PageResponse
  +disable(id, request) TagResponse
  +enable(id, request) TagResponse
}
class TagService {
  <<interface>>
  +list(filter, page) Page
  +disable(actorId, tagId, reason) TagView
  +enable(actorId, tagId, reason) TagView
}
class TagServiceImpl {
  -changeStatus(actorId, tagId, target, reason) TagView
}
class TagRepository {
  <<interface>>
  +findRows(filter, pageable) Page
  +findByIdForUpdate(id) Optional~Tag~
}
class Tag {
  +long id
  +String name
  +TagStatus status
  +Instant createdAt
  +changeStatus(target) boolean
}
class TagHttpMapper {
  +toPage(rows) PageResponse
  +toResponse(view) TagResponse
}
class ModTagRow {
  +long id
  +String name
  +TagStatus status
  +long postCount
}
class TagView {
  +long id
  +String name
  +TagStatus status
  +from(tag) TagView
}
class AuditService {
  <<interface>>
  +moderation(entry) void
  +both(modEntry, adminEntry) void
}
class Post {
  +long id
  +PublishState publishState
}
class PostTag {
  +long id
  +Tag tag
}
ModTagController --> TagService
ModTagController --> TagHttpMapper
TagService <|.. TagServiceImpl
TagServiceImpl --> TagRepository
TagServiceImpl --> Tag
TagServiceImpl ..> TagView
TagRepository ..> ModTagRow : projection
TagRepository ..> PostTag : đếm bài
Tag "1" -- "0..*" PostTag
Post "1" o-- "0..5" PostTag
TagServiceImpl --> AuditService
AuditService <|.. AuditServiceImpl
AuditServiceImpl --> ModerationLogRepository
AuditServiceImpl --> AdminLogRepository
ModerationLogRepository --> ModerationLog
AdminLogRepository --> AdminLog
Tag "0..1" -- "0..*" ModerationLog
Tag "0..1" -- "0..*" AdminLog
```

![Lớp controller, service, repository và thực thể tham gia](diagrams/server-classes.svg)

| Package / lớp | Ánh xạ và dữ liệu |
|---|---|
| `topic.controller` | ModTagController bind `id: long`, `ReasonRequest(reason: String?)` hoặc filter/page. TagHttpMapper.toResponse(TagView) tạo TagResponse(id,name,status). toPage(Page<ModTagRow>) dùng PageResponse.from theo ARCH §5.7, lấy nội dung và metadata từ Page. |
| `topic.service.interfaces / impl` | TagServiceImpl triển khai TagService. list chuẩn hóa bộ lọc và lập Pageable. Hai phương thức public disable/enable mở giao dịch ngay tại điểm vào proxy. Helper riêng changeStatus dùng lại giao dịch đã mở. `TagView.from(tag)` sao chép id/name/status trước khi ra khỏi service. |
| `topic.repository` | TagRepository là Spring Data JPA. findRows(filter, pageable) tạo projection ModTagRow(id,name,status,postCount). Với từng Tag phù hợp, đếm DISTINCT post_id qua post_tags nối posts với publish_state khác DRAFT. Dùng truy vấn con tương quan hoặc LEFT JOIN để giữ Tag có số đếm 0; countQuery đếm số Tag khớp filter, độc lập số liên kết. Đọc cả hai trạng thái. |
| `topic.repository / entity` | findByIdForUpdate(long) dùng khóa PESSIMISTIC_WRITE trên hàng tags theo ID, giữ tới hết giao dịch. ORM tự hydrate Tag. changeStatus(TagStatus) trả false nếu đã ở đích, ngược lại gán status và trả true. Dirty checking flush khi commit. |
| `common.service.interfaces / impl` | AuditServiceImpl thực hiện moderation(ModerationEntry) hoặc both(ModerationEntry, AdminEntry) cùng transaction của TagService. Mỗi entry chứa actorId, tagId, actionType theo enum tương ứng và reason. Audit dựng entity với createdAt từ đồng hồ server cho thao tác, ghi bằng ModerationLogRepository.save và khi cần AdminLogRepository.save. Dòng kiểm duyệt do người thực hiện có byAi/bySystem=false khi trường tương ứng được mô hình hóa. |
| `common.controller` | Handler chuyển thiếu Tag thành 404 NOT_FOUND, lỗi lưu/commit thành 5xx. Lỗi cổng quyền xảy ra trước controller. Không trả DTO thành công khi giao dịch chưa commit. |

## 3. Trình tự phía client

```mermaid
sequenceDiagram
    autonumber
    actor U as Mod hoặc Admin
    participant P as ModTagsPage
    participant D as TagStateDialog
    participant A as TopicApi
    participant F as apiFetch
    participant S as Server
    U->>P: Mở Quản lý Tag hoặc đổi bộ lọc/trang
    P->>A: getModTags(filter, page)
    A->>F: apiFetch(path, GET)
    F->>S: GET /api/v1/mod/tags?filter=…&page=…
    S-->>F: 200 PageResponse
    F-->>A: TagPage
    A-->>P: items và metadata
    P-->>U: Bảng và nút theo status hoặc kết quả trống
    opt Chọn được một dòng
        U->>P: open(row, action)
        P->>D: row, action, reason rỗng
        D-->>U: Hiện tên, số bài, hệ quả và lý do tùy chọn
        alt Hủy hoặc đóng
            U->>D: onClose()
            D->>P: close()
        else Xác nhận
            U->>D: Nhập hoặc bỏ trống lý do rồi xác nhận
            D->>P: confirm(reason)
            P->>D: pending=true
            alt action là disable
                P->>A: disableTag(row.id, reason)
            else action là enable
                P->>A: enableTag(row.id, reason)
            end
            A->>F: apiFetch(commandPath, POST với reason)
            F->>S: POST /api/v1/mod/tags/{id}/disable hoặc /enable
            S-->>F: 200 TagResponse hoặc ProblemDetail
            F-->>A: TagView hoặc lỗi HTTP/kết nối
            A-->>P: Kết quả mutation
            alt 200 kể cả đã ở đích
                P->>P: mergeRow(view), close()
                P-->>U: Nhãn mới và lệnh kế tiếp trên đúng dòng
            else 401 UNAUTHENTICATED sau xử lý token
                P-->>U: Hộp đăng nhập, giữ lý do
            else 403 FORBIDDEN
                P-->>U: Báo thiếu quyền, kết thúc thao tác
            else 404 NOT_FOUND
                P-->>U: Báo Tag không còn, đóng và tải lại bảng
            else Lỗi lưu hoặc mất kết nối
                P->>D: pending=false, giữ reason và hiện lỗi
                D-->>U: Hủy hoặc thử lại cùng lệnh
            end
        end
    end
```

![Trình tự chọn Tag và gửi một trong hai lệnh](diagrams/client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod hoặc Admin` → `ModTagsPage` — `Mở Quản lý Tag hoặc đổi bộ lọc/trang`
2. `ModTagsPage` → `TopicApi` — `getModTags(filter, page)`
3. `TopicApi` → `apiFetch` — `apiFetch(path, GET)`
4. `apiFetch` → `Server` — `GET /api/v1/mod/tags?filter=…&page=…`
5. `Server` → `apiFetch` — `200 PageResponse`
6. `apiFetch` → `TopicApi` — `TagPage`
7. `TopicApi` → `ModTagsPage` — `items và metadata`
8. `ModTagsPage` → `Mod hoặc Admin` — `Bảng và nút theo status hoặc kết quả trống`
9. `Mod hoặc Admin` → `ModTagsPage` — `open(row, action)` · Nhánh `Chọn được một dòng`
10. `ModTagsPage` → `TagStateDialog` — `row, action, reason rỗng`
11. `TagStateDialog` → `Mod hoặc Admin` — `Hiện tên, số bài, hệ quả và lý do tùy chọn`
12. `Mod hoặc Admin` → `TagStateDialog` — `onClose()` · Nhánh `Chọn được một dòng` → `Hủy hoặc đóng`
13. `TagStateDialog` → `ModTagsPage` — `close()`
14. `Mod hoặc Admin` → `TagStateDialog` — `Nhập hoặc bỏ trống lý do rồi xác nhận` · Nhánh `Chọn được một dòng` → `Xác nhận`
15. `TagStateDialog` → `ModTagsPage` — `confirm(reason)`
16. `ModTagsPage` → `TagStateDialog` — `pending=true`
17. `ModTagsPage` → `TopicApi` — `disableTag(row.id, reason)` · Nhánh `Chọn được một dòng` → `Xác nhận` → `action là disable`
18. `ModTagsPage` → `TopicApi` — `enableTag(row.id, reason)` · Nhánh `Chọn được một dòng` → `Xác nhận` → `action là enable`
19. `TopicApi` → `apiFetch` — `apiFetch(commandPath, POST với reason)` · Nhánh `Chọn được một dòng` → `Xác nhận`
20. `apiFetch` → `Server` — `POST /api/v1/mod/tags/{id}/disable hoặc /enable`
21. `Server` → `apiFetch` — `200 TagResponse hoặc ProblemDetail`
22. `apiFetch` → `TopicApi` — `TagView hoặc lỗi HTTP/kết nối`
23. `TopicApi` → `ModTagsPage` — `Kết quả mutation`
24. `ModTagsPage` → `ModTagsPage` — `mergeRow(view), close()` · Nhánh `Chọn được một dòng` → `Xác nhận` → `200 kể cả đã ở đích`
25. `ModTagsPage` → `Mod hoặc Admin` — `Nhãn mới và lệnh kế tiếp trên đúng dòng`
26. `ModTagsPage` → `Mod hoặc Admin` — `Hộp đăng nhập, giữ lý do` · Nhánh `Chọn được một dòng` → `Xác nhận` → `401 UNAUTHENTICATED sau xử lý token`
27. `ModTagsPage` → `Mod hoặc Admin` — `Báo thiếu quyền, kết thúc thao tác` · Nhánh `Chọn được một dòng` → `Xác nhận` → `403 FORBIDDEN`
28. `ModTagsPage` → `Mod hoặc Admin` — `Báo Tag không còn, đóng và tải lại bảng` · Nhánh `Chọn được một dòng` → `Xác nhận` → `404 NOT_FOUND`
29. `ModTagsPage` → `TagStateDialog` — `pending=false, giữ reason và hiện lỗi` · Nhánh `Chọn được một dòng` → `Xác nhận` → `Lỗi lưu hoặc mất kết nối`
30. `TagStateDialog` → `Mod hoặc Admin` — `Hủy hoặc thử lại cùng lệnh`

<!-- sequence-steps:end -->

**Lỗi phiên và quyền.** apiFetch xử lý 401 TOKEN_EXPIRED bằng một lần refresh và gửi lại nếu thành công. Với UNAUTHENTICATED, query đọc chuyển tới `/login?next=…`; mutation mở hộp đăng nhập và giữ bản nhập qua handler chung. Với FORBIDDEN do quyền thay đổi, đồng bộ token một lần theo §6.5, kiểm quyền hiện tại trước khi cho thao tác tiếp. Mã toàn hệ thống như MAINTENANCE chuyển AppGate. Lỗi mạng có thể đến sau commit; đọc lại dòng hoặc gửi lại cùng đích để biết trạng thái thực. Không suy ra rollback từ việc client mất phản hồi.

## 4. Trình tự phía server

### Đọc danh mục

```mermaid
sequenceDiagram
    autonumber
    participant C as ModTagController
    participant S as TagServiceImpl
    participant R as TagRepository
    participant M as TagHttpMapper
    C->>S: list(filter, page)
    S->>S: Chuẩn hóa filter và tạo Pageable
    S->>R: findRows(filter, pageable)
    R->>R: Project ModTagRow và đếm tổng Tag
    R-->>S: Page gồm items và tổng
    S-->>C: Page của ModTagRow
    C->>M: toPage(rows)
    M-->>C: PageResponse.from(rows)
    C-->>C: Trả HTTP 200 kể cả trang rỗng
```

![Truy vấn bảng quản lý](diagrams/server-list-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModTagController` → `TagServiceImpl` — `list(filter, page)`
2. `TagServiceImpl` → `TagServiceImpl` — `Chuẩn hóa filter và tạo Pageable`
3. `TagServiceImpl` → `TagRepository` — `findRows(filter, pageable)`
4. `TagRepository` → `TagRepository` — `Project ModTagRow và đếm tổng Tag`
5. `TagRepository` → `TagServiceImpl` — `Page gồm items và tổng`
6. `TagServiceImpl` → `ModTagController` — `Page của ModTagRow`
7. `ModTagController` → `TagHttpMapper` — `toPage(rows)`
8. `TagHttpMapper` → `ModTagController` — `PageResponse.from(rows)`
9. `ModTagController` → `ModTagController` — `Trả HTTP 200 kể cả trang rỗng`

<!-- sequence-steps:end -->

### Đổi trạng thái

```mermaid
sequenceDiagram
    autonumber
    participant C as ModTagController
    participant S as TagServiceImpl
    participant R as TagRepository
    participant T as Tag
    participant A as AuditService
    participant V as TagView
    participant M as TagHttpMapper
    Note over C: Cổng đã kiểm sid và vai trò
    alt POST disable
        C->>S: disable(actorId, tagId, reason)
        S->>S: changeStatus(actorId, tagId, DISABLED, reason)
    else POST enable
        C->>S: enable(actorId, tagId, reason)
        S->>S: changeStatus(actorId, tagId, ACTIVE, reason)
    end
    S->>R: findByIdForUpdate(tagId)
    R-->>S: Optional chứa Tag managed hoặc rỗng
    alt Thiếu Tag
        S-->>C: NOT_FOUND trước khi ghi, HTTP 404 qua handler
    else Có Tag
        S->>T: changeStatus(target)
        T-->>S: changed
        opt changed
            S->>S: Tạo ModerationEntry từ actorId, tagId, action, reason
            alt CurrentUser hiện tại là Admin
                S->>S: Tạo AdminEntry cho cùng Tag và lệnh
                S->>A: both(modEntry, adminEntry)
            else Mod
                S->>A: moderation(modEntry)
            end
        end
        alt Ghi audit hoặc flush thất bại
            S-->>C: Transaction rollback, HTTP 5xx qua handler
        else Giao dịch thành công
            S->>V: from(tag)
            V-->>S: TagView(id, name, status)
            Note over S,R: Proxy commit và ORM flush thay đổi trước khi trả controller
            S-->>C: TagView của trạng thái đã commit
            C->>M: toResponse(view)
            M-->>C: TagResponse(id, name, status)
            C-->>C: Trả HTTP 200
        end
    end
```

![Hai lệnh, khóa Tag, kiểm tra đích và trả kết quả](diagrams/server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModTagController` → `TagServiceImpl` — `disable(actorId, tagId, reason)` · Nhánh `POST disable`
   - Ngữ cảnh: `Cổng đã kiểm sid và vai trò`
2. `TagServiceImpl` → `TagServiceImpl` — `changeStatus(actorId, tagId, DISABLED, reason)`
3. `ModTagController` → `TagServiceImpl` — `enable(actorId, tagId, reason)` · Nhánh `POST enable`
4. `TagServiceImpl` → `TagServiceImpl` — `changeStatus(actorId, tagId, ACTIVE, reason)`
5. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
6. `TagRepository` → `TagServiceImpl` — `Optional chứa Tag managed hoặc rỗng`
7. `TagServiceImpl` → `ModTagController` — `NOT_FOUND trước khi ghi, HTTP 404 qua handler` · Nhánh `Thiếu Tag`
8. `TagServiceImpl` → `Tag` — `changeStatus(target)` · Nhánh `Có Tag`
9. `Tag` → `TagServiceImpl` — `changed`
10. `TagServiceImpl` → `TagServiceImpl` — `Tạo ModerationEntry từ actorId, tagId, action, reason` · Nhánh `Có Tag` → `changed`
11. `TagServiceImpl` → `TagServiceImpl` — `Tạo AdminEntry cho cùng Tag và lệnh` · Nhánh `Có Tag` → `changed` → `CurrentUser hiện tại là Admin`
12. `TagServiceImpl` → `AuditService` — `both(modEntry, adminEntry)`
13. `TagServiceImpl` → `AuditService` — `moderation(modEntry)` · Nhánh `Có Tag` → `changed` → `Mod`
14. `TagServiceImpl` → `ModTagController` — `Transaction rollback, HTTP 5xx qua handler` · Nhánh `Có Tag` → `Ghi audit hoặc flush thất bại`
15. `TagServiceImpl` → `TagView` — `from(tag)` · Nhánh `Có Tag` → `Giao dịch thành công`
16. `TagView` → `TagServiceImpl` — `TagView(id, name, status)`
17. `TagServiceImpl` → `ModTagController` — `TagView của trạng thái đã commit`
   - Ngữ cảnh: `Proxy commit và ORM flush thay đổi trước khi trả controller`
18. `ModTagController` → `TagHttpMapper` — `toResponse(view)`
19. `TagHttpMapper` → `ModTagController` — `TagResponse(id, name, status)`
20. `ModTagController` → `ModTagController` — `Trả HTTP 200`

<!-- sequence-steps:end -->

### Ghi nhật ký trong giao dịch của lệnh

```mermaid
sequenceDiagram
    autonumber
    participant S as TagServiceImpl
    participant A as AuditServiceImpl
    participant M as ModerationLogRepository
    participant R as AdminLogRepository
    S->>A: moderation(modEntry) hoặc both(modEntry, adminEntry)
    A->>A: Lấy thời điểm và dựng ModerationLog từ modEntry
    A->>M: save(moderationLog)
    M-->>A: ModerationLog managed
    opt both
        A->>A: Dựng AdminLog từ adminEntry và cùng thời điểm
        A->>R: save(adminLog)
        R-->>A: AdminLog managed hoặc lỗi ghi
    end
    alt Lỗi từ repository
        A-->>S: Ngoại lệ truyền ra transaction của lệnh
    else Đã đăng ký đủ bản ghi
        A-->>S: void, chờ commit của TagService
    end
```

![Ghi một hoặc hai dòng audit và lan truyền lỗi](diagrams/server-audit-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `TagServiceImpl` → `AuditServiceImpl` — `moderation(modEntry) hoặc both(modEntry, adminEntry)`
2. `AuditServiceImpl` → `AuditServiceImpl` — `Lấy thời điểm và dựng ModerationLog từ modEntry`
3. `AuditServiceImpl` → `ModerationLogRepository` — `save(moderationLog)`
4. `ModerationLogRepository` → `AuditServiceImpl` — `ModerationLog managed`
5. `AuditServiceImpl` → `AuditServiceImpl` — `Dựng AdminLog từ adminEntry và cùng thời điểm` · Nhánh `both`
6. `AuditServiceImpl` → `AdminLogRepository` — `save(adminLog)`
7. `AdminLogRepository` → `AuditServiceImpl` — `AdminLog managed hoặc lỗi ghi`
8. `AuditServiceImpl` → `TagServiceImpl` — `Ngoại lệ truyền ra transaction của lệnh` · Nhánh `Lỗi từ repository`
9. `AuditServiceImpl` → `TagServiceImpl` — `void, chờ commit của TagService` · Nhánh `Đã đăng ký đủ bản ghi`

<!-- sequence-steps:end -->

Nếu INSERT thất bại lúc flush, proxy nhận lỗi sau khi thân service đã dựng view. Handler nhận ngoại lệ thay cho view, rollback cả trạng thái Tag lẫn mọi dòng log. Hai lệnh cùng đích đến đồng thời được tuần tự hóa bởi khóa Tag. Lệnh thứ hai thấy trạng thái mới sau commit và trả 200. Hai lệnh ngược đích được áp theo thứ tự lấy khóa. Không có job, thông báo hoặc SSE do hai lệnh này tạo.

## 5. Đối chiếu theo nhánh

Đây là các ca kiểm tra trên thiết kế. Các số log dưới đây là số bản ghi mới khi giao dịch hoàn tất. Mọi ca đều có 0 thông báo. P530 giữ liên kết có sẵn với #abc; P531 chỉ chứa chữ #abc được nhập lúc Tag bị vô hiệu hóa.

| Bước SC | HTTP | Ghi dữ liệu, kết quả hiển thị |
|---|---|---|
| SC-M05-007 M1–M2, Mod | 200 DISABLED | 1 đổi trạng thái + 1 moderation log DISABLE_TAG. Bảng đổi nút thành Kích hoạt lại. P530 giữ liên kết nhưng ẩn nhãn. Danh mục công khai, gợi ý, kết quả tìm Tag và Trending loại abc; lần nhập mới chỉ là chữ. |
| SC-M05-008 M1–M2, Mod | 200 ACTIVE | 1 đổi trạng thái + 1 moderation log ENABLE_TAG. Gợi ý, tìm và danh mục đọc lại Tag hoạt động; P530 hiện nhãn, P531 vẫn là chữ. Bảng hiện Vô hiệu hóa. |
| SC-M05-007 E1.1 / SC-M05-008 E1.1 | 200 trạng thái hiện tại | Cùng ID, không ghi status. Thiết kế chọn 0 log cho lệnh lặp theo NOTE-M05-05; đóng dialog như thành công. |
| SC-M05-007 E2.1–2 / SC-M05-008 E3.1–2 | 200 trạng thái đích | Mod đổi thật, 1 log có reason=null, dòng đổi nhãn. |
| SC-M05-008 E2.1 | 200 ACTIVE | 1 đổi trạng thái + 1 moderation log. Dòng quản trị và nhãn P530 hoạt động. Kỳ gần nhất thiếu điểm dương thì chưa xuất hiện ở Trending. Không tạo hạng điểm 0 hoặc buộc tính lại (NOTE-M05-02). |
| SC-M05-007 E3.1 / SC-M05-008 E4.1 | 401 UNAUTHENTICATED hoặc 403 FORBIDDEN | Phiên hết hiệu lực hoặc mất vai trò lúc gửi. 0 ghi; hộp đăng nhập giữ lý do hoặc màn hình báo thiếu quyền. |
| SC-M05-007 E4.1–2 / SC-M05-008 E5.1–2 | 401 UNAUTHENTICATED | Guest, 0 ghi. Khi mở danh mục, về đăng nhập; gửi lệnh cần xác thực. |
| SC-M05-007 E5.1–2 / SC-M05-008 E6.1–2 | 403 FORBIDDEN | User thường, 0 ghi, hiển thị từ chối quyền. |
| SC-M05-007 E6.1–2 / SC-M05-008 E7.1–2 | 200 DISABLED / ACTIVE | Admin đổi thật, 1 đổi trạng thái + 1 moderation log + 1 admin log. Mỗi dòng trỏ đúng Tag, actor và action tương ứng. Bảng cập nhật giống Mod. |

| Ca kỹ thuật và căn cứ | Kết quả đối chiếu |
|---|---|
| GET có Tag 0 bài, Tag bị tắt, bài nháp (DD-UI-48) | 200, cả hai trạng thái có thể xuất hiện, giữ dòng 0; số bài loại nháp. GET không ghi. |
| Hủy hoặc đóng trước gửi (artboard dialog) | Không có HTTP POST, 0 ghi, trở về đúng bộ lọc/trang. |
| Tag không tồn tại (ARCH §6.5) | 404 NOT_FOUND, 0 ghi, báo và làm mới danh sách. |
| Ghi admin log thứ hai thất bại (ARCH §5.7.7) | 5xx. Tag và cả hai nhật ký trở về trước lệnh. Dialog hiển thị lỗi, giữ lý do, nút thử lại khả dụng. |
| Mất phản hồi hoặc hai yêu cầu cùng đích (NOTE-M05-05, thiết kế khóa hàng) | Cùng trạng thái đích cuối, tối đa một lần ghi nhận chuyển thật nếu không có lệnh ngược xen giữa. |
| Kết quả lọc rỗng (artboard no-result) | 200, items=[], hiển thị từ khóa đang tìm, vẫn sửa được ô tìm. |

**Phụ thuộc triển khai.** DB-M08/DB-SYS còn mô tả moderation_logs.reason bắt buộc. Delta v0.5 cho phép NULL để hai lệnh nhận lý do trống. DB-M03/CD-M03 còn chờ posts.inactive_tag_text / Post.inactiveTagText ở luồng soạn bài để giữ phần chữ của P531. Hai lệnh ở đây chỉ ghi tags.status và audit. DB-M10/DB-SYS hiện đã có admin_logs.tag_id. NOTE-M05-05 vẫn để mở chính sách log cho yêu cầu lặp; lựa chọn 0 log là giả định thiết kế có thể đổi độc lập với kết quả HTTP.
