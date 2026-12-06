# M04 · Bình luận và trả lời bình luận

[Phân tích và thiết kế](analysis-design.md) · [Detail triển khai](detail.md). Người dùng mở cây bình luận trên bài có quyền xem, viết gốc hoặc trả lời một dòng cụ thể. Hệ thống hiển thị bình luận hợp lệ ngay sau khi lưu. Trả lời một reply vẫn nằm dưới gốc, nhưng trích dẫn từ chính dòng được chọn.

## 5.1.2. Biểu đồ lớp thiết kế

### Phía client

PostDetailPage cung cấp bài và quyền, CommentSection giữ trang dữ liệu và đích đang trả lời, CommentComposer giữ draft và kiểm số từ. PostApi dùng HTTP client chung. Cùng bộ thành phần phục vụ cả hai nhánh.

[![Các lớp client tham gia](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Phía server

CommentService đọc cây và tạo Comment. ContentWorkflowService điều phối mention, ghi thông báo và giao dịch. Job chạy theo trạng thái trong DB sau khi bình luận đã hiển thị.

[![Các lớp server tham gia](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5.1.3. Biểu đồ tuần tự

### Phía client

Đường chính nối SC-M04-001 M2 với SC-M04-002/003 M1–M4. Quote hệ thống chỉ để hiển thị. Body được gửi riêng và được giữ lại khi có lỗi.

```mermaid
sequenceDiagram
    autonumber
actor U as Người dùng
participant S as CommentSection
participant C as CommentComposer
participant A as PostApi
participant F as SharedApi.apiFetch
participant H as Server
U->>S: mở cây bình luận của bài
S->>A: getComments(postId,sort,cursor)
A->>F: apiFetch(path,GET)
F->>H: GET /api/v1/posts/{id}/comments
H-->>F: 200 CommentPage
F-->>A: CommentPage
A-->>S: rows, totalVisible, nextCursor
U->>S: viết gốc hoặc chọn một reply target
S->>C: mở composer với target, quote và blockedReason
U->>C: nhập nội dung và bấm Gửi
C->>S: onSubmit(validDocument,targetId)
S->>A: createComment(postId,input)
A->>F: apiFetch(path,POST,input)
F->>H: POST /api/v1/posts/{id}/comments
alt Đã lưu
 H-->>F: 201 CommentResponse
 F-->>A: CommentResponse
 A-->>S: id, parentId, repliedToId, publishedAt
 S->>C: reset(), đóng mode replying
 S-->>U: cập nhật cây và tổng theo server
else Bài khóa, đích mất hoặc dữ liệu sai
 H-->>F: ProblemDetail có status và code
 F-->>A: ApiError
 A-->>S: POST_LOCKED, NOT_FOUND hoặc VALIDATION_FAILED
 S->>C: giữ draft, hiển thị lỗi và cập nhật trạng thái viết
end
```

![Trình tự FE từ đọc cây đến kết quả gửi](diagrams/client-summary.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người dùng` → `CommentSection` — `mở cây bình luận của bài`
2. `CommentSection` → `PostApi` — `getComments(postId,sort,cursor)`
3. `PostApi` → `SharedApi.apiFetch` — `apiFetch(path,GET)`
4. `SharedApi.apiFetch` → `Server` — `GET /api/v1/posts/{id}/comments`
5. `Server` → `SharedApi.apiFetch` — `200 CommentPage`
6. `SharedApi.apiFetch` → `PostApi` — `CommentPage`
7. `PostApi` → `CommentSection` — `rows, totalVisible, nextCursor`
8. `Người dùng` → `CommentSection` — `viết gốc hoặc chọn một reply target`
9. `CommentSection` → `CommentComposer` — `mở composer với target, quote và blockedReason`
10. `Người dùng` → `CommentComposer` — `nhập nội dung và bấm Gửi`
11. `CommentComposer` → `CommentSection` — `onSubmit(validDocument,targetId)`
12. `CommentSection` → `PostApi` — `createComment(postId,input)`
13. `PostApi` → `SharedApi.apiFetch` — `apiFetch(path,POST,input)`
14. `SharedApi.apiFetch` → `Server` — `POST /api/v1/posts/{id}/comments`
15. `Server` → `SharedApi.apiFetch` — `201 CommentResponse` · Nhánh `Đã lưu`
16. `SharedApi.apiFetch` → `PostApi` — `CommentResponse`
17. `PostApi` → `CommentSection` — `id, parentId, repliedToId, publishedAt`
18. `CommentSection` → `CommentComposer` — `reset(), đóng mode replying`
19. `CommentSection` → `Người dùng` — `cập nhật cây và tổng theo server`
20. `Server` → `SharedApi.apiFetch` — `ProblemDetail có status và code` · Nhánh `Bài khóa, đích mất hoặc dữ liệu sai`
21. `SharedApi.apiFetch` → `PostApi` — `ApiError`
22. `PostApi` → `CommentSection` — `POST_LOCKED, NOT_FOUND hoặc VALIDATION_FAILED`
23. `CommentSection` → `CommentComposer` — `giữ draft, hiển thị lỗi và cập nhật trạng thái viết`

<!-- sequence-steps:end -->

### Phía server

Mỗi request tạo có một transaction. Với đích ở cấp hai, factory lấy gốc của đích và ghi repliedTo là chính đích. Chỉ sau khi lưu entity có ID, workflow mới có đủ dữ liệu cho mention và notification.

```mermaid
sequenceDiagram
    autonumber
participant C as ContentWorkflowController
participant W as ContentWorkflowServiceImpl
participant S as CommentServiceImpl
participant R as CommentRepository
participant E as Comment
participant V as CommentCreated
participant M as MentionService
participant N as NotificationService
C->>W: createComment(principal.id,postId,input)
W->>S: create(authorId,postId,targetId,content)
S->>S: kiểm quyền bài và nhóm, khóa, cảnh cáo và nội dung
break Guard từ chối
 S-->>W: lỗi quyền, khóa hoặc dữ liệu
 W-->>C: ProblemDetail, rollback
end
alt Tạo gốc
 S->>E: createRoot(post,author,doc,now)
 E-->>S: Comment NORMAL với hai FK null
else Trả lời
 S->>R: findTargetForUpdate(postId,targetId)
 R-->>S: Comment đích
 break Đích không còn hiển thị
  S-->>W: NOT_FOUND
  W-->>C: HTTP 404, rollback
 end
 S->>E: createReply(post,author,target,doc,now)
 E-->>S: Comment với parent gốc và repliedTo là đích
end
S->>R: save(comment)
R-->>S: Comment có ID
S->>V: from(saved,target)
V-->>S: CommentCreated
S-->>W: CommentCreated
W->>M: recordMentions(created,content)
M-->>W: người được nhắc hợp lệ
W->>N: onCommentCreated(created,mentions)
N-->>W: notification records
W-->>C: CommentCreated sau commit
C->>C: dựng CommentResponse, trả HTTP 201
```

![Các lời gọi chính để tạo gốc hoặc reply](diagrams/server-summary.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ContentWorkflowController` → `ContentWorkflowServiceImpl` — `createComment(principal.id,postId,input)`
2. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `create(authorId,postId,targetId,content)`
3. `CommentServiceImpl` → `CommentServiceImpl` — `kiểm quyền bài và nhóm, khóa, cảnh cáo và nội dung`
4. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `lỗi quyền, khóa hoặc dữ liệu` · Nhánh `Guard từ chối`
5. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `ProblemDetail, rollback`
6. `CommentServiceImpl` → `Comment` — `createRoot(post,author,doc,now)` · Nhánh `Tạo gốc`
7. `Comment` → `CommentServiceImpl` — `Comment NORMAL với hai FK null`
8. `CommentServiceImpl` → `CommentRepository` — `findTargetForUpdate(postId,targetId)` · Nhánh `Trả lời`
9. `CommentRepository` → `CommentServiceImpl` — `Comment đích`
10. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `NOT_FOUND` · Nhánh `Trả lời` → `Đích không còn hiển thị`
11. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `HTTP 404, rollback`
12. `CommentServiceImpl` → `Comment` — `createReply(post,author,target,doc,now)` · Nhánh `Trả lời`
13. `Comment` → `CommentServiceImpl` — `Comment với parent gốc và repliedTo là đích`
14. `CommentServiceImpl` → `CommentRepository` — `save(comment)`
15. `CommentRepository` → `CommentServiceImpl` — `Comment có ID`
16. `CommentServiceImpl` → `CommentCreated` — `from(saved,target)`
17. `CommentCreated` → `CommentServiceImpl` — `CommentCreated`
18. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `CommentCreated`
19. `ContentWorkflowServiceImpl` → `MentionService` — `recordMentions(created,content)`
20. `MentionService` → `ContentWorkflowServiceImpl` — `người được nhắc hợp lệ`
21. `ContentWorkflowServiceImpl` → `NotificationService` — `onCommentCreated(created,mentions)`
22. `NotificationService` → `ContentWorkflowServiceImpl` — `notification records`
23. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `CommentCreated sau commit`
24. `ContentWorkflowController` → `ContentWorkflowController` — `dựng CommentResponse, trả HTTP 201`

<!-- sequence-steps:end -->

Đường hậu kiểm có trigger riêng. CommentScanJob chạy mỗi 30 giây và chọn luồng đạt ngưỡng tốc độ; request gửi đã hoàn tất. [Chi tiết giao dịch job và các dải điểm](detail.md#server--xử-lý-độc-lập-bằng-job).