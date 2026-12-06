# 5.4. Bình luận và trả lời bình luận

[Vietnamese Doc] Bản thiết kế chờ duyệt. Người xem mở luồng của bài. Người có quyền có thể gửi bình luận gốc hoặc trả lời một dòng còn hiển thị. Cùng một bài chỉ có hai cấp. Trả lời con vẫn nằm dưới gốc và giữ đích thực để dựng trích dẫn. [Phân tích](analysis-design.md) · [Hợp đồng, nhánh lỗi và kiểm chứng](detail.md).

## 5.4.2. Sơ đồ lớp

![Phía client](diagrams/M04-client-classes.svg)

CommentSection giữ sort và đích được chọn; CommentComposer giữ nội dung và kiểm đếm phần chữ. PostApi gửi ID bài và ID đích tùy chọn. Danh sách được đọc lại theo đúng thứ tự sau khi commit.

![Phía server](diagrams/M04-server-classes.svg)

CommentService tạo bình luận NORMAL trong module post. Mỗi trả lời có hai quan hệ độc lập với Comment, một tới gốc và một tới đích thực. Workflow ghi mention và thông báo theo người nhận được phép. Job quét theo tốc độ chạy độc lập sau khi bình luận đã xuất hiện.

## 5.4.3. Sơ đồ tuần tự

### Client

![Đọc luồng và gửi](diagrams/M04-client-sequence.svg)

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

### Server

![Đọc gốc và trả lời](diagrams/m04-read-server-sequence.svg)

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

![Tạo gốc hoặc trả lời theo cổng hiện hành](diagrams/m04-create-server-sequence.svg)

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

Trong giao dịch gửi, đích bị ẩn/xóa dẫn đến từ chối trước khi tạo Comment. Nếu lỗi ghi mention hoặc thông báo thì rollback. Sau khi commit, client nhận bình luận mới ngay. [Trình tự quét và áp kết quả sau đó](detail.md#6-quét-sau-khi-đã-đăng).