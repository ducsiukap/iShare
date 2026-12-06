# M04 · Hợp đồng và trình tự thực thi

[Vietnamese Doc] Bản thiết kế chờ duyệt. Chữ ký riêng, HTTP 201 và tên DTO là đề xuất triển khai trên ARCH §5.11, §5.19 và §7.5.3.

## 1. Hợp đồng

| Transport | Điều kiện, kết quả và chủ sở hữu |
|---|---|
| GET /api/v1/posts/{id} | PostQueryService.getDetail trả commentPermission và số bình luận hiện được. Người xem, kể cả Guest, phải xem được bài qua M03/M11. |
| GET /api/v1/posts/{id}/comments?sort=top&cursor=… | 200 CursorPage gồm items và nextCursor. CommentService.list dùng quyền nhìn bài, repository lấy một trang gốc có thể hiển thị và replies cùng các đích của chúng theo lô. Trả CommentView từ projection. Trang rỗng là thành công. |
| POST /api/v1/posts/{id}/comments | `{content: serializedEditorDoc, replyToCommentId: number|null}`. Lấy tác giả từ CurrentUser, thời gian từ server. ContentWorkflowController bind, workflow gọi CommentService.create. 201 trả ID, rootId?, targetId? và projection hiển thị. Lỗi validation 400, guest/phiên 401, khóa/HEAVY/quyền 403, bài/đích không xem được 404. Hình thức mã lỗi bên dưới là thiết kế. |

**Cấu trúc dữ liệu đọc.** Root sắp Top theo số upvote giảm rồi published_at tăng; Mới/Cũ theo giờ giảm/tăng. Cursor thêm id khi các khóa còn lại bằng nhau. Mỗi root mang replies theo published_at tăng. CommentView gồm id, rootId, author, content, publishedAt, editedAt?, upvoteCount, placeholder, repliedTo?. Project author qua chính sách tên/avatar công khai. Dòng gốc bị xóa/ẩn còn con trả content=null, placeholder=true; bỏ cả gốc nếu không còn con hiển thị. Số bình luận chỉ đếm NORMAL và deleted_at=null. Đích bị ẩn/xóa trả deleted=true, bỏ tên và trích dẫn. Đích còn hiện thì lấy tên và phần đầu **thân hiện hành**. FE cắt một dòng theo chiều rộng; không lồng quote của đích.

## 2. Lớp client


```mermaid
classDiagram
class PostDetailPage {
 +number postId
 +CommentPermission commentPermission
}
class CommentSection {
 +Sort sort
 +string nextCursor
 +CommentView[] items
 +CommentView targetOrNull
 +load(sort,cursor)
 +selectReply(row)
 +acceptCreated(view)
}
class CommentRow {
 +CommentView item
 +Quote repliedToOrNull
 +boolean placeholder
 +onReply(id)
}
class CommentComposer {
 +EditorDoc content
 +number wordCount
 +boolean pending
 +ApiError errorOrNull
 +number targetIdOrNull
 +cancel()
 +submit()
}
class PostApi {
 +listComments(postId,sort,cursor) CursorPage
 +createComment(postId,input) CommentView
}
class ApiFetch {
 +apiFetch(path,options) Promise
}
PostDetailPage *-- CommentSection
CommentSection *-- CommentRow
CommentSection *-- CommentComposer
CommentSection ..> PostApi
PostApi ..> ApiFetch
```

![Trạng thái và hợp đồng client](diagrams/M04-client-classes.svg)

## 3. Lớp server


```mermaid
classDiagram
class ContentWorkflowController {
 +createComment(postId,request) CommentResponse
}
class CommentController {
 +list(postId,sort,cursor) CursorPage
}
class ContentWorkflowServiceImpl {
 +createComment(actor,postId,target,content) CommentCreated
}
class CommentService {
 <<interface>>
 +list(postId,sort,viewer,cursor) CursorPage
 +create(actor,postId,target,content) CommentCreated
}
class CommentServiceImpl {
 +requireWrite(actor,post)
 +toView(row,quote) CommentView
}
class CommentRepository {
 +pageRoots(postId,sort,cursor) RootPage
 +loadChildrenAndTargets(ids) RowList
 +findTargetForUpdate(id,postId) Comment
 +save(comment) Comment
}
class Comment {
 +long id
 +String content
 +Instant publishedAt
 +Instant editedAt
 +Instant deletedAt
 +Instant scannedAt
 +CommentModState modState
 +createRoot(post,author,doc,time) Comment
 +createReply(post,author,target,doc,time) Comment
}
ContentWorkflowController --> ContentWorkflowServiceImpl
CommentController --> CommentService
ContentWorkflowServiceImpl --> CommentService
CommentService <|.. CommentServiceImpl
CommentServiceImpl --> CommentRepository
CommentServiceImpl ..> Comment
CommentServiceImpl ..> PostRepository
CommentServiceImpl ..> GroupPostPolicy
ContentWorkflowServiceImpl --> MentionService
ContentWorkflowServiceImpl --> NotificationService
Post "1" -- "0..*" Comment
Comment "0..1" -- "0..*" Comment : parent
Comment "0..1" -- "0..*" Comment : repliedTo
CommentScanJob --> CommentScanService
CommentScanService ..> CommentRepository
```

![Luồng đọc và ghi thuộc post, điều phối thuộc workflow](diagrams/M04-server-classes.svg)

PostRepository đọc Post managed, CommentRepository trả projection cho đường đọc hoặc Comment managed cho đường ghi. JPA hydrate ngầm. GroupPostPolicy là interface của post do group triển khai. Post sở hữu comments về mặt mã nguồn (DB-M04), UserRestriction thuộc user. Workflow gọi các service qua interface, không đưa phụ thuộc notification/administration ngược về post.

## 4. Phía client


```mermaid
sequenceDiagram
autonumber
actor U as Người xem
participant P as CommentSection
participant E as CommentComposer
participant A as PostApi
participant F as apiFetch
participant S as Server
U->>P: Mở bình luận hoặc đổi sort
P->>A: listComments(postId,sort,cursor)
A->>F: apiFetch(path,GET)
F->>S: GET comments
alt Không xem được bài
 S-->>P: 404 qua apiFetch và PostApi, kết thúc
else Đọc được
 S-->>F: 200 CursorPage
 F-->>A: items và nextCursor
 A-->>P: CommentView[] kèm trả lời
 P-->>U: Hiện luồng hoặc trạng thái rỗng
 opt Có quyền viết
  U->>P: Chọn Viết bình luận hoặc Trả lời(row)
  P->>E: Mở EditorDoc với targetId hoặc null
  U->>E: Nhập nội dung, chọn Gửi
  alt Trống hoặc quá 1000 từ
   E-->>U: Giữ body, báo lỗi
  else Nội dung hợp lệ
   E->>A: createComment(postId,content,targetId)
   A->>F: apiFetch(path,POST)
   F->>S: POST comments
   alt Commit thành công
    S-->>F: 201 CommentResponse
    F-->>A: CommentView
    A-->>P: acceptCreated(view)
    P-->>U: Bỏ nháp, hiện đúng root và cập nhật số đếm
   else Từ chối hoặc mất phản hồi
    F-->>E: ApiError qua PostApi
    E-->>U: Giữ nháp, báo theo code
   end
  end
 end
end
```

![Đọc, chọn đích và ghi kết quả trên màn hình](diagrams/M04-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem` → `CommentSection` — `Mở bình luận hoặc đổi sort`
2. `CommentSection` → `PostApi` — `listComments(postId,sort,cursor)`
3. `PostApi` → `apiFetch` — `apiFetch(path,GET)`
4. `apiFetch` → `Server` — `GET comments`
5. `Server` → `CommentSection` — `404 qua apiFetch và PostApi, kết thúc` · Nhánh `Không xem được bài`
6. `Server` → `apiFetch` — `200 CursorPage` · Nhánh `Đọc được`
7. `apiFetch` → `PostApi` — `items và nextCursor`
8. `PostApi` → `CommentSection` — `CommentView[] kèm trả lời`
9. `CommentSection` → `Người xem` — `Hiện luồng hoặc trạng thái rỗng`
10. `Người xem` → `CommentSection` — `Chọn Viết bình luận hoặc Trả lời(row)` · Nhánh `Đọc được` → `Có quyền viết`
11. `CommentSection` → `CommentComposer` — `Mở EditorDoc với targetId hoặc null`
12. `Người xem` → `CommentComposer` — `Nhập nội dung, chọn Gửi`
13. `CommentComposer` → `Người xem` — `Giữ body, báo lỗi` · Nhánh `Đọc được` → `Có quyền viết` → `Trống hoặc quá 1000 từ`
14. `CommentComposer` → `PostApi` — `createComment(postId,content,targetId)` · Nhánh `Đọc được` → `Có quyền viết` → `Nội dung hợp lệ`
15. `PostApi` → `apiFetch` — `apiFetch(path,POST)`
16. `apiFetch` → `Server` — `POST comments`
17. `Server` → `apiFetch` — `201 CommentResponse` · Nhánh `Đọc được` → `Có quyền viết` → `Nội dung hợp lệ` → `Commit thành công`
18. `apiFetch` → `PostApi` — `CommentView`
19. `PostApi` → `CommentSection` — `acceptCreated(view)`
20. `CommentSection` → `Người xem` — `Bỏ nháp, hiện đúng root và cập nhật số đếm`
21. `apiFetch` → `CommentComposer` — `ApiError qua PostApi` · Nhánh `Đọc được` → `Có quyền viết` → `Nội dung hợp lệ` → `Từ chối hoặc mất phản hồi`
22. `CommentComposer` → `Người xem` — `Giữ nháp, báo theo code`

<!-- sequence-steps:end -->

401 TOKEN_EXPIRED → thử refresh một lần theo §6.5. UNAUTHENTICATED khi POST → hộp đăng nhập giữ draft. 403 POST_LOCKED / COMMENTING_RESTRICTED / FORBIDDEN → khóa composer và tải lại quyền. 404 → làm mới bài hoặc thread. Nếu mất phản hồi sau khi gửi, tải lại danh sách trước khi thử lại. Chưa có khóa chống trùng được chốt.

## 5. Phía server


```mermaid
sequenceDiagram
autonumber
participant C as CommentController
participant S as CommentServiceImpl
participant P as PostQueryService
participant R as CommentRepository
C->>S: list(postId,sort,viewer,cursor)
S->>P: canView(postId,viewer)
alt Bài không xem được
 P-->>S: false
 S-->>C: NOT_FOUND, HTTP 404
else Cho xem
 S->>R: pageRoots(postId,sort,cursor)
 R-->>S: RootPage
 S->>R: loadChildrenAndTargets(rootIds)
 R-->>S: Replies và đích trên cùng bài
 S->>S: toView(row,quote) và dựng CursorPage
 S-->>C: CursorPage của CommentView
 C-->>C: HTTP 200, trang rỗng khi hết
end
```

![Đọc trang gốc, trả lời và trích dẫn](diagrams/m04-read-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `CommentController` → `CommentServiceImpl` — `list(postId,sort,viewer,cursor)`
2. `CommentServiceImpl` → `PostQueryService` — `canView(postId,viewer)`
3. `PostQueryService` → `CommentServiceImpl` — `false` · Nhánh `Bài không xem được`
4. `CommentServiceImpl` → `CommentController` — `NOT_FOUND, HTTP 404`
5. `CommentServiceImpl` → `CommentRepository` — `pageRoots(postId,sort,cursor)` · Nhánh `Cho xem`
6. `CommentRepository` → `CommentServiceImpl` — `RootPage`
7. `CommentServiceImpl` → `CommentRepository` — `loadChildrenAndTargets(rootIds)`
8. `CommentRepository` → `CommentServiceImpl` — `Replies và đích trên cùng bài`
9. `CommentServiceImpl` → `CommentServiceImpl` — `toView(row,quote) và dựng CursorPage`
10. `CommentServiceImpl` → `CommentController` — `CursorPage của CommentView`
11. `CommentController` → `CommentController` — `HTTP 200, trang rỗng khi hết`

<!-- sequence-steps:end -->


```mermaid
sequenceDiagram
autonumber
participant C as ContentWorkflowController
participant W as ContentWorkflowServiceImpl
participant S as CommentServiceImpl
participant P as PostRepository
participant R as CommentRepository
participant E as Comment
participant M as MentionService
participant N as NotificationService
C->>W: createComment(actor,postId,target,content)
W->>S: create(actor,postId,target,content)
S->>P: findForWrite(postId)
P-->>S: Optional Post managed
S->>S: requireWrite(actor,post), kiểm nội dung
break Bài hoặc nội dung hoặc quyền không hợp lệ
 S-->>C: Qua workflow và handler, 400/401/403/404, kết thúc
end
opt Có replyToCommentId
 S->>R: findTargetForUpdate(target,postId)
 R-->>S: Optional Comment managed
end
alt Đích được yêu cầu thiếu, ẩn hoặc đã xóa
 S-->>C: NOT_FOUND qua workflow, kết thúc
else Gốc hoặc đích hợp lệ
 alt Gốc
  S->>E: createRoot(post,actor,content,time)
 else Trả lời
  S->>E: createReply(post,actor,target,content,time)
 end
 E-->>S: Comment NORMAL
 S->>R: save(comment)
 R-->>S: Comment có id
 S-->>W: CommentCreated và dữ kiện người nhận
 W->>M: sync(COMMENT,id,actor,content)
 W->>N: notify cho người nhận hợp lệ theo sự kiện
 alt Lỗi lưu hoặc commit
  W-->>C: Rollback, 5xx
 else Commit thành công
  W-->>C: CommentCreated đã lưu
  C-->>C: Dựng CommentResponse, HTTP 201
 end
end
```

![Ghi một bình luận và hoàn tất giao dịch](diagrams/m04-create-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ContentWorkflowController` → `ContentWorkflowServiceImpl` — `createComment(actor,postId,target,content)`
2. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `create(actor,postId,target,content)`
3. `CommentServiceImpl` → `PostRepository` — `findForWrite(postId)`
4. `PostRepository` → `CommentServiceImpl` — `Optional Post managed`
5. `CommentServiceImpl` → `CommentServiceImpl` — `requireWrite(actor,post), kiểm nội dung`
6. `CommentServiceImpl` → `ContentWorkflowController` — `Qua workflow và handler, 400/401/403/404, kết thúc` · Nhánh `Bài hoặc nội dung hoặc quyền không hợp lệ`
7. `CommentServiceImpl` → `CommentRepository` — `findTargetForUpdate(target,postId)` · Nhánh `Có replyToCommentId`
8. `CommentRepository` → `CommentServiceImpl` — `Optional Comment managed`
9. `CommentServiceImpl` → `ContentWorkflowController` — `NOT_FOUND qua workflow, kết thúc` · Nhánh `Đích được yêu cầu thiếu, ẩn hoặc đã xóa`
10. `CommentServiceImpl` → `Comment` — `createRoot(post,actor,content,time)` · Nhánh `Gốc hoặc đích hợp lệ` → `Gốc`
11. `CommentServiceImpl` → `Comment` — `createReply(post,actor,target,content,time)` · Nhánh `Gốc hoặc đích hợp lệ` → `Trả lời`
12. `Comment` → `CommentServiceImpl` — `Comment NORMAL` · Nhánh `Gốc hoặc đích hợp lệ`
13. `CommentServiceImpl` → `CommentRepository` — `save(comment)`
14. `CommentRepository` → `CommentServiceImpl` — `Comment có id`
15. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `CommentCreated và dữ kiện người nhận`
16. `ContentWorkflowServiceImpl` → `MentionService` — `sync(COMMENT,id,actor,content)`
17. `ContentWorkflowServiceImpl` → `NotificationService` — `notify cho người nhận hợp lệ theo sự kiện`
18. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `Rollback, 5xx` · Nhánh `Gốc hoặc đích hợp lệ` → `Lỗi lưu hoặc commit`
19. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `CommentCreated đã lưu` · Nhánh `Gốc hoặc đích hợp lệ` → `Commit thành công`
20. `ContentWorkflowController` → `ContentWorkflowController` — `Dựng CommentResponse, HTTP 201`

<!-- sequence-steps:end -->

**Khóa và ghi.** Đề xuất phối hợp cùng khóa Post/target với lệnh khóa bài, xóa/ẩn đích; xét membership và restriction hiện tại ở điểm ghi. Chỉ cho phép node hợp lệ và plainText không trắng, ≤1.000 từ. `createReply` lấy parent=target.parent hoặc chính target; repliedTo luôn là đích thực, kể cả đích là con dưới gốc đã bị ẩn. `post_id`, `author_id`, `published_at`, `content`, `mod_state=NORMAL` gán từ input đã kiểm và đồng hồ server; deleted_at, edited_at, scanned_at ban đầu null. Không render nội dung ẩn từ entity thô.

**Người nhận.** Gốc cung cấp tác giả bài cho thông báo bình luận; trả lời cung cấp tác giả đích thực; mention từ node ID thuộc M01/M07. M07 áp dụng tùy chọn mute, quy tắc tự gây sự kiện/DELETED và kênh. `MentionService.sync` lưu liên kết mention trong transaction của workflow. Tạo notification theo chính sách trong transaction, phát SSE sau commit. Giao dịch rollback không phát thông báo; request không chờ AI.

## 6. Quét sau khi đã đăng


```mermaid
sequenceDiagram
autonumber
participant J as CommentScanJob
participant S as CommentScanService
participant AI as AiService
participant E as Comment
participant F as AiFindingsService
participant P as PointsService
participant N as NotificationService
J->>S: pickThreads(batch)
S-->>J: ThreadScanTask gồm id và phiên bản
opt Hai cờ AI bật và có task hợp lệ
 J->>AI: Chấm ngoài giao dịch
 alt Vẫn lỗi sau một lần thử lại
  AI-->>J: Lỗi, giữ nội dung và ghi lỗi cho Admin
 else Có kết quả
  J->>S: apply(task,score)
  S->>S: Khóa và kiểm lại phiên bản, quyền, trạng thái
  alt Còn hợp lệ và chưa quét phiên bản này
   S->>E: Đánh dấu đã quét và ẩn khi score từ 0.5
   opt 0.5 đến dưới 0.9
    J->>F: Gắn finding AI vào vụ mở hoặc tạo vụ
   end
   opt Từ 0.9
    J->>P: deductForContent một lần
   end
   opt Bình luận vừa bị ẩn
    J->>N: notify tác giả COMMENT_HIDDEN
   end
  else Task cũ hoặc không đủ điều kiện
   S-->>J: Bỏ kết quả, không áp lại
  end
 end
end
```

![Job 30 giây, tái kiểm phiên bản rồi áp kết quả](diagrams/m04-scan-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `CommentScanJob` → `CommentScanService` — `pickThreads(batch)`
2. `CommentScanService` → `CommentScanJob` — `ThreadScanTask gồm id và phiên bản`
3. `CommentScanJob` → `AiService` — `Chấm ngoài giao dịch` · Nhánh `Hai cờ AI bật và có task hợp lệ`
4. `AiService` → `CommentScanJob` — `Lỗi, giữ nội dung và ghi lỗi cho Admin` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Vẫn lỗi sau một lần thử lại`
5. `CommentScanJob` → `CommentScanService` — `apply(task,score)` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả`
6. `CommentScanService` → `CommentScanService` — `Khóa và kiểm lại phiên bản, quyền, trạng thái`
7. `CommentScanService` → `Comment` — `Đánh dấu đã quét và ẩn khi score từ 0.5` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả` → `Còn hợp lệ và chưa quét phiên bản này`
8. `CommentScanJob` → `AiFindingsService` — `Gắn finding AI vào vụ mở hoặc tạo vụ` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả` → `Còn hợp lệ và chưa quét phiên bản này` → `0.5 đến dưới 0.9`
9. `CommentScanJob` → `PointsService` — `deductForContent một lần` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả` → `Còn hợp lệ và chưa quét phiên bản này` → `Từ 0.9`
10. `CommentScanJob` → `NotificationService` — `notify tác giả COMMENT_HIDDEN` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả` → `Còn hợp lệ và chưa quét phiên bản này` → `Bình luận vừa bị ẩn`
11. `CommentScanService` → `CommentScanJob` — `Bỏ kết quả, không áp lại` · Nhánh `Hai cờ AI bật và có task hợp lệ` → `Có kết quả` → `Task cũ hoặc không đủ điều kiện`

<!-- sequence-steps:end -->

`CommentScanJob` mỗi 30 giây tìm luồng đạt BR-M08-20 (ngưỡng tạm 10 trả lời/5 phút), chỉ xét nội dung hiện tại chưa quét, bình thường, chưa xóa, tác giả hiện không là Admin. editedAt mới hơn scannedAt cho phép quét lại ở lần kích hoạt kế tiếp. Dưới 0,5 chỉ lưu mốc quét. Trong giao dịch apply, nhận lại dữ kiện từ service rồi workflow điều phối finding/điểm/thông báo; nếu một lần áp thất bại thì rollback và lần chọn sau tái kiểm. Trừ điểm mức 0,5–<0,9 thuộc quyết định Mod về sau. `is_scanned_current` và `reply_rate` là giá trị dẫn xuất theo DB-M04 §5.1.

## 7. Kiểm chứng kịch bản trên thiết kế

| SC và bước | HTTP / ghi | Kết quả hiển thị và thông báo |
|---|---|---|
| SC-M04-001 M1–2, E2–4, E13–16 | 200 GET, 0 ghi | TOP=C401,C403,C402; replies giữ R411 rồi R412. Guest đọc khi bài công khai. 0 thông báo. |
| SC-M04-001 E1/E17; E5–8/E18; E9–12 | 404 nếu không xem được, còn lại 200, 0 ghi | Root placeholder cần ít nhất một con hiện được. Quote đích đã mất dùng chuỗi riêng, đích sửa dựng lại. Bài khóa còn đọc được, danh tính DEACTIVATED/DELETED theo M01/M02. Danh sách rỗng có empty state. |
| SC-M04-002 M4/E11; SC-M04-003 M4/E1/E2/E15/E16 | 201, thêm đúng một hàng | Bình thường, hiện ngay, count tăng 1. LIGHT/MEDIUM hoặc người ngoài nhóm Public có quyền vẫn gửi được. Nhận thông báo theo tác giả bài/đích và mention. E16 có thể gửi đúng 1000 từ dù quote tự sinh dài. |
| SC-M04-002 E1/E5; SC-M04-003 E5/E9 | Kiểm lúc mở chặn compose; POST 403 POST_LOCKED, 0 ghi | Bài khóa bình luận hoặc khóa toàn bộ; vẫn đọc được, 0 thông báo. |
| SC-M04-002 E2/E6; SC-M04-003 E6/E10 | Kiểm lúc mở hoặc POST 403 COMMENTING_RESTRICTED, 0 ghi | HEAVY, hiện warned, 0 thông báo. |
| SC-M04-002 E3/E7; SC-M04-003 E7/E11 | 404 NOT_FOUND, 0 ghi | Bài thiếu hoặc không còn hiển thị, 0 thông báo. |
| SC-M04-002 E4/E8; SC-M04-003 E8/E12 | 404 bài Private không thấy, 403 nếu thấy nhưng bị khóa nhóm, 0 ghi | Cổng nhóm chặn, 0 thông báo. |
| SC-M04-003 E3/E4 | Khi chọn đã mất đích thì không mở composer; POST đã gửi trả 404, 0 ghi | Bảo toàn nháp khi đích biến mất sau mở. 0 thông báo. |
| SC-M04-002 E9/E10; SC-M04-003 E13/E14/E17 | Chặn tại FE hoặc 400 VALIDATION_FAILED; sau sửa hợp lệ 201 | Trống, toàn khoảng trắng hoặc >1000 từ, gồm quote tự gõ. 0 ghi/báo ở lần lỗi; lần gửi hợp lệ ghi và báo như M4. |
| SC-M04-002 E12 / SC-M04-003 E18 | 401 khi Guest gửi, 0 ghi | Mời đăng nhập. 0 thông báo. |

Ca triển khai: mất response sau commit khác lỗi ghi rollback; đọc lại trước gửi. Hai request chọn cùng đích khi đích mất phải kiểm lại trên server. Chi tiết thông báo và chế độ mute thuộc [FR-M07](../../../../../../docs/specs/fr/FR-M07.md); điều kiện quét và thử lại thuộc [FR-M08-08](../../../../../../docs/specs/fr/FR-M08.md).