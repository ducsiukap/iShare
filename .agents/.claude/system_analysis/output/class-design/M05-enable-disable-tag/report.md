# 5.5. Quản lý trạng thái Tag

[Vietnamese Doc] Bản thiết kế chờ duyệt · 06/12/2026

Mod và Admin thực hiện hai lệnh từ cùng màn hình **Quản lý Tag**. Khi vô hiệu hóa #abc, bài P530 giữ liên kết với Tag nhưng ẩn nhãn. Khi kích hoạt lại, P530 hiện lại nhãn; phần chữ #abc mà người dùng đã nhập trên P531 trong thời gian đó vẫn là chữ. Hai lệnh cùng trả trạng thái của Tag để cập nhật đúng dòng. [Phân tích từ SC-M05-007/008](analysis-design.md) · [Hợp đồng và ca đối chiếu](detail.md).

## 5.5.2. Sơ đồ lớp

### Client

![Trang quản lý, hộp xác nhận và API](diagrams/client-classes.svg)

ModTagsPage đọc các dòng theo từ khóa và số trang. Mỗi dòng cung cấp ID để thao tác, tên và trạng thái để chọn nút, cùng số bài liên kết ngoài nháp. TagStateDialog giữ lý do tùy chọn. Lệnh gửi đi mang đích đã chọn lúc mở hộp thoại. Khi server trả TagView, trang thay tên và trạng thái trên dòng cùng ID và giữ số bài của dòng.

### Server

![Lớp máy chủ của luồng quản lý trạng thái Tag](diagrams/server-classes.svg)

ModTagController tách đọc danh mục khỏi hai lệnh ghi. TagRepository cấp projection cho bảng, còn lệnh ghi cần Tag được khóa. Tag tự so sánh và chuyển trạng thái. TagServiceImpl điều phối AuditService trong cùng giao dịch. Với một lần chuyển thật, Mod tạo nhật ký kiểm duyệt, Admin tạo thêm nhật ký quản trị. Entity PostTag chỉ tham gia phép đọc số bài. Gợi ý, tìm Tag, nhãn bài và Trending xét trạng thái khi đọc. Trending còn cần điểm dương ở kỳ tính gần nhất.

## 5.5.3. Sơ đồ tuần tự

### Client

```mermaid
sequenceDiagram
    autonumber
    actor U as Mod hoặc Admin
    participant P as ModTagsPage
    participant D as TagStateDialog
    participant A as TopicApi
    participant F as apiFetch
    participant S as Server
    U->>P: Mở danh mục hoặc tìm Tag
    P->>A: getModTags(filter, page)
    A->>F: apiFetch(path, GET)
    F->>S: GET /api/v1/mod/tags
    S-->>F: 200 PageResponse
    F-->>A: TagPage
    A-->>P: items và tổng số trang
    P-->>U: Bảng với nút theo trạng thái hoặc kết quả trống
    opt Người dùng chọn lệnh từ một dòng
        U->>P: open(row, action)
        P->>D: Hiện row và action
        alt Hủy
            U->>D: onClose()
            D->>P: close()
        else Xác nhận với lý do tùy chọn
            U->>D: Xác nhận
            D->>P: confirm(reason)
            P->>A: disableTag hoặc enableTag với ID và reason
            A->>F: apiFetch(commandPath, POST)
            F->>S: POST /api/v1/mod/tags/{id}/disable hoặc /enable
            S-->>F: Kết quả HTTP
            F-->>A: TagView hoặc lỗi
            A-->>P: Kết quả cho mutation
            alt 200 sau commit
                P->>P: mergeRow(view), close()
                P-->>U: Nhãn trạng thái và nút mới
            else Lỗi lưu hoặc kết nối
                P->>D: Hiện lỗi và giữ lý do
                D-->>U: Cho thử lại hoặc hủy
            else Phiên hoặc quyền bị từ chối
                P-->>U: Mở đăng nhập hoặc báo thiếu quyền
            end
        end
    end
```

![Hành trình client từ bảng đến kết quả](diagrams/report-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod hoặc Admin` → `ModTagsPage` — `Mở danh mục hoặc tìm Tag`
2. `ModTagsPage` → `TopicApi` — `getModTags(filter, page)`
3. `TopicApi` → `apiFetch` — `apiFetch(path, GET)`
4. `apiFetch` → `Server` — `GET /api/v1/mod/tags`
5. `Server` → `apiFetch` — `200 PageResponse`
6. `apiFetch` → `TopicApi` — `TagPage`
7. `TopicApi` → `ModTagsPage` — `items và tổng số trang`
8. `ModTagsPage` → `Mod hoặc Admin` — `Bảng với nút theo trạng thái hoặc kết quả trống`
9. `Mod hoặc Admin` → `ModTagsPage` — `open(row, action)` · Nhánh `Người dùng chọn lệnh từ một dòng`
10. `ModTagsPage` → `TagStateDialog` — `Hiện row và action`
11. `Mod hoặc Admin` → `TagStateDialog` — `onClose()` · Nhánh `Người dùng chọn lệnh từ một dòng` → `Hủy`
12. `TagStateDialog` → `ModTagsPage` — `close()`
13. `Mod hoặc Admin` → `TagStateDialog` — `Xác nhận` · Nhánh `Người dùng chọn lệnh từ một dòng` → `Xác nhận với lý do tùy chọn`
14. `TagStateDialog` → `ModTagsPage` — `confirm(reason)`
15. `ModTagsPage` → `TopicApi` — `disableTag hoặc enableTag với ID và reason`
16. `TopicApi` → `apiFetch` — `apiFetch(commandPath, POST)`
17. `apiFetch` → `Server` — `POST /api/v1/mod/tags/{id}/disable hoặc /enable`
18. `Server` → `apiFetch` — `Kết quả HTTP`
19. `apiFetch` → `TopicApi` — `TagView hoặc lỗi`
20. `TopicApi` → `ModTagsPage` — `Kết quả cho mutation`
21. `ModTagsPage` → `ModTagsPage` — `mergeRow(view), close()` · Nhánh `Người dùng chọn lệnh từ một dòng` → `Xác nhận với lý do tùy chọn` → `200 sau commit`
22. `ModTagsPage` → `Mod hoặc Admin` — `Nhãn trạng thái và nút mới`
23. `ModTagsPage` → `TagStateDialog` — `Hiện lỗi và giữ lý do` · Nhánh `Người dùng chọn lệnh từ một dòng` → `Xác nhận với lý do tùy chọn` → `Lỗi lưu hoặc kết nối`
24. `TagStateDialog` → `Mod hoặc Admin` — `Cho thử lại hoặc hủy`
25. `ModTagsPage` → `Mod hoặc Admin` — `Mở đăng nhập hoặc báo thiếu quyền` · Nhánh `Người dùng chọn lệnh từ một dòng` → `Xác nhận với lý do tùy chọn` → `Phiên hoặc quyền bị từ chối`

<!-- sequence-steps:end -->

### Server

Phép đọc xây dựng từng dòng từ Tag và số bài còn liên kết. Khi nhận POST, server kiểm phiên và vai trò trước controller. Sơ đồ dưới theo hai lệnh từ controller đến commit. Phần [chi tiết](detail.md) tách riêng phép đọc, hai lần ghi nhật ký của Admin và nhánh lỗi.

```mermaid
sequenceDiagram
    autonumber
    participant C as ModTagController
    participant S as TagServiceImpl
    participant R as TagRepository
    participant T as Tag
    participant A as AuditService
    participant M as TagHttpMapper
    C->>S: disable hoặc enable với actorId, tagId, reason
    S->>R: findByIdForUpdate(tagId)
    R-->>S: Tag managed hoặc rỗng
    alt Thiếu Tag
        S-->>C: NOT_FOUND, handler trả 404
    else Có Tag
        S->>T: changeStatus(DISABLED hoặc ACTIVE)
        T-->>S: changed
        opt Có chuyển trạng thái
            S->>S: Dựng entry với actor, action, Tag và reason
            alt Mod
                S->>A: moderation(modEntry)
            else Admin
                S->>A: both(modEntry, adminEntry)
            end
            Note over S,A: Các bản ghi log thuộc cùng transaction
        end
        alt Ghi hoặc commit lỗi
            S-->>C: Rollback Tag và log, handler trả 5xx
        else Thành công
            S->>S: Dựng TagView từ entity
            Note over S,R: Proxy flush và commit trước khi controller nhận view
            S-->>C: TagView
            C->>M: toResponse(view)
            M-->>C: TagResponse để trả HTTP 200
        end
    end
```

![Trình tự giao dịch đổi trạng thái](diagrams/report-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ModTagController` → `TagServiceImpl` — `disable hoặc enable với actorId, tagId, reason`
2. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
3. `TagRepository` → `TagServiceImpl` — `Tag managed hoặc rỗng`
4. `TagServiceImpl` → `ModTagController` — `NOT_FOUND, handler trả 404` · Nhánh `Thiếu Tag`
5. `TagServiceImpl` → `Tag` — `changeStatus(DISABLED hoặc ACTIVE)` · Nhánh `Có Tag`
6. `Tag` → `TagServiceImpl` — `changed`
7. `TagServiceImpl` → `TagServiceImpl` — `Dựng entry với actor, action, Tag và reason` · Nhánh `Có Tag` → `Có chuyển trạng thái`
8. `TagServiceImpl` → `AuditService` — `moderation(modEntry)` · Nhánh `Có Tag` → `Có chuyển trạng thái` → `Mod`
9. `TagServiceImpl` → `AuditService` — `both(modEntry, adminEntry)` · Nhánh `Có Tag` → `Có chuyển trạng thái` → `Admin`
   - Ngữ cảnh: Nhánh `Có Tag` → `Có chuyển trạng thái` · `Các bản ghi log thuộc cùng transaction`
10. `TagServiceImpl` → `ModTagController` — `Rollback Tag và log, handler trả 5xx` · Nhánh `Có Tag` → `Ghi hoặc commit lỗi`
11. `TagServiceImpl` → `TagServiceImpl` — `Dựng TagView từ entity` · Nhánh `Có Tag` → `Thành công`
12. `TagServiceImpl` → `ModTagController` — `TagView`
   - Ngữ cảnh: `Proxy flush và commit trước khi controller nhận view`
13. `ModTagController` → `TagHttpMapper` — `toResponse(view)`
14. `TagHttpMapper` → `ModTagController` — `TagResponse để trả HTTP 200`

<!-- sequence-steps:end -->

**Điểm cần duyệt.** Với lệnh lặp khi Tag đã ở trạng thái đích, SC yêu cầu trả trạng thái hiện tại. Thiết kế đề xuất bỏ qua ghi audit ở nhánh này (NOTE-M05-05). Màn hình kích hoạt lại dùng chung dialog, busy và error với lệnh vô hiệu hóa. Phụ thuộc DB cho lý do trống và phần chữ nhập lúc Tag bị tắt được ghi trong [chi tiết](detail.md).
