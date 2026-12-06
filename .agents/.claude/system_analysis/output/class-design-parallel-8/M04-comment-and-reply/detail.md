# M04 · Thiết kế triển khai bình luận và trả lời

[Phân tích và thiết kế](analysis-design.md) · [Báo cáo](report.md). Tên helper, factory và HTTP DTO dưới đây là chữ ký đề xuất. GET được ánh xạ duy nhất vào CommentController. POST cần phối hợp nhiều owner nên ánh xạ vào ContentWorkflowController.

## 1. Hợp đồng và mapping dữ liệu

| Điểm vào | Kiểm tra và thao tác | Kết quả / nơi sử dụng |
|---|---|---|
| GET /api/v1/posts/{id}/comments?sort=top&cursor=… | Viewer từ phiên hoặc Guest. Lấy gốc đủ điều kiện gồm cả gốc có reply còn hiện, lấy thêm một dòng để tạo cursor. Top dùng upvote, thời điểm theo BR-M04-05 và ID ổn định. Reply luôn theo publishedAt/id tăng. Lấy trạng thái hiện tại của đích để dựng quote. | 200 {items,nextCursor,totalVisible}. Mỗi item có id, content, author, placeholder, publishedAt, editedAt?, upvoteCount, repliedTo?, replies. Placeholder che nội dung, đích quote đã mất trả deleted=true. Bài không thấy trả 404. |
| POST /api/v1/posts/{id}/comments | content là Tiptap document đã serialize, replyToCommentId nullable. Lấy principal.userId, không nhận author, root hoặc quote trong body. Kiểm whitelist node, text ≤1000 từ, điều kiện ghi còn hiệu lực. | 201 {id,postId,parentId?,repliedToId?,publishedAt}. FE làm mới query để trả đúng sort, count và quote. |
| Cổng đầu request | Kiểm phiên sid hiện hành và cổng bảo trì/tài khoản theo ARCH. Không dựa riêng vào role trong JWT. Khi bước ghi yêu cầu đăng nhập, Guest không qua. | 401 UNAUTHENTICATED khi thiếu phiên hoặc sid hết hiệu lực; 503 MAINTENANCE theo cổng. Lỗi riêng đặt tại màn hình, AppGate xử lý mã toàn hệ thống. |
| Guard trong transaction | Đề xuất khóa Post trên luồng ghi cùng quy ước với lệnh khóa/ẩn bài; kiểm trạng thái, quyền xem, lockLevel, UserRestriction.canComment, GroupPostPolicy.canComment, target thuộc cùng bài và còn hiển thị. Admin/Mod vẫn chịu khóa bài. Đích là reply hiện hành vẫn hợp lệ dù gốc chỉ hiện placeholder. | 404 NOT_FOUND với tài nguyên ngoài quyền, 403 FORBIDDEN / COMMENTING_RESTRICTED, đề xuất 409 POST_LOCKED cho khóa bài, 400 VALIDATION_FAILED với errors[]. Khi không thấy Post dừng trước khi đọc các thuộc tính. |
| Factory và mapping | new Comment gán post, author, content, publishedAt=now, modState=NORMAL; editedAt/deletedAt/scannedAt=null, isRemovedFromGroup=false, isPointsDeducted=false. Gốc đặt hai FK null. Reply đặt parent = target.parent ?? target, repliedTo=target. | Sau save nhận ID. CommentCreated.from lấy id/post/author/root/target/time. Mapper HTTP chỉ chiếu các trường response. Không chép văn bản trích dẫn vào body. |
| Workflow | Một giao dịch lưu bình luận, đồng bộ mention từ node @ và ghi thông báo qua M07. Loại chính actor, xử lý mute và trùng người nhận theo M07. Không cộng điểm do viết bình luận. | Lỗi ghi làm rollback toàn bộ; SSE thông báo sau commit. Request không chờ AI, không gửi event hay gọi @Async. |
| Job | CommentScanJob fixedDelay 30 giây, một instance. Dùng DB đếm reply trong cửa sổ trượt (ngưỡng tạm 10/5 phút, TBD-M08-04), chọn task cho nội dung chưa quét hiện hành, chưa xóa/gỡ, NORMAL, tác giả khác ADMIN. Snapshot gồm id, content và editedAt. | AI ngoài giao dịch; khi áp kết quả khóa row, kiểm lại phiên bản, role và trạng thái. M13 retry một lần sau 2 giây, timeout 5 giây/lần. Hết retry không đặt scannedAt, lần sau có thể chọn nếu còn đủ điều kiện. |

## 2. Lớp thiết kế

### Phía client

```mermaid
classDiagram
class PostDetailPage {
  +long postId
  +Viewer viewer
  +showComments()
}
class CommentSection {
  -Sort sort
  -CommentView target
  -CommentPage[] pages
  -String nextCursor
  +load(cursor)
  +selectReply(item)
  +submit(doc,targetId)
  +applyCreated(response)
}
class Comment {
  +CommentView item
  +boolean placeholder
  +reply(item)
}
class CommentComposer {
  +String blockedReason
  +SubmitCallback onSubmit
  -EditorDoc draft
  -int wordCount
  -boolean pending
  +validate(doc)
  +send()
  +cancel()
}
class PostApi {
  +getComments(postId,sort,cursor) CommentPage
  +createComment(postId,input) CommentResponse
}
class SharedApi {
  +apiFetch(path,init)
}
PostDetailPage *-- CommentSection
CommentSection *-- Comment
CommentSection *-- CommentComposer
CommentSection --> PostApi
PostApi --> SharedApi
```

![Lớp client và state của màn hình](diagrams/client-classes.svg)

### Phía server

```mermaid
classDiagram
class CommentController {
  +list(postId,sort,viewer,cursor) CommentPage
}
class ContentWorkflowController {
  +create(postId,input,principal) CommentResponse
}
class ContentWorkflowServiceImpl {
  +createComment(actorId,postId,targetId,content) CommentCreated
}
class CommentServiceImpl {
  +list(postId,sort,viewerId,cursor) CommentPage
  +create(authorId,postId,targetId,content) CommentCreated
}
class CommentRepository {
  +pageRoots(postId,sort,cursor) RootRow[]
  +replies(rootIds) ReplyRow[]
  +countVisible(postId) long
  +findTargetForUpdate(postId,targetId) Comment
  +save(comment) Comment
}
class Comment {
  -long postId
  -long authorId
  -Long parentCommentId
  -Long repliedToId
  -String content
  -Instant publishedAt
  -Instant editedAt
  -Instant scannedAt
  -Instant deletedAt
  -ModState modState
  +createRoot(post,author,doc,now) Comment
  +createReply(post,author,target,doc,now) Comment
  +markScanned(now)
  +hideByAi()
}
class CommentCreated {
  +long id
  +Long rootId
  +Long targetId
  +long authorId
  +Instant publishedAt
  +from(saved,target) CommentCreated
}
class CommentScanJob {
  +run()
}
class CommentScanServiceImpl {
  +pickThreads(batchSize) ThreadScanTask[]
  +callAi(task) ScanResult
  +apply(task,result) CommentScanApplied
}
class MentionService {
  +recordMentions(created,content)
}
class NotificationService {
  +onCommentCreated(created,mentions)
  +onCommentHidden(applied)
}
CommentController --> CommentServiceImpl
ContentWorkflowController --> ContentWorkflowServiceImpl
ContentWorkflowServiceImpl --> CommentServiceImpl
ContentWorkflowServiceImpl --> MentionService
ContentWorkflowServiceImpl --> NotificationService
CommentServiceImpl --> CommentRepository
CommentServiceImpl --> Comment
CommentServiceImpl ..> CommentCreated
CommentServiceImpl --> UserQueryService
CommentServiceImpl --> GroupPostPolicy
CommentRepository --> Comment
CommentScanJob --> CommentScanServiceImpl
CommentScanServiceImpl --> CommentRepository
CommentScanServiceImpl --> AiService
CommentScanJob --> AiFindingsService
CommentScanJob --> PointsService
CommentScanJob --> NotificationService
```

![Các tầng server, entity và job theo trạng thái DB](diagrams/server-classes.svg)

## 3. Chuỗi lời gọi mức triển khai

### Client

```mermaid
sequenceDiagram
    autonumber
actor U as Người xem
participant P as CommentSection
participant I as Comment
participant E as CommentComposer
participant A as PostApi
participant F as SharedApi.apiFetch
participant H as Server
U->>P: Mở bình luận hoặc đổi sort
P->>A: getComments(postId,sort,cursor)
A->>F: apiFetch(path,GET,query)
F->>H: GET /api/v1/posts/{id}/comments?sort&cursor
H-->>F: 200 CommentPage hoặc 404 NOT_FOUND
F-->>A: decoded page hoặc ApiError
A-->>P: dữ liệu đúng query key hoặc trạng thái không xem được
break Không thể xem bài
 P-->>U: hiển thị NOT_FOUND
end
P->>I: render(row,placeholder,repliedTo)
alt Viết bình luận gốc
 U->>P: openComposer()
 P->>E: render(target=null,blockedReason,onSubmit)
else Trả lời một dòng hiện hành
 U->>I: reply(row)
 I->>P: selectReply(row)
 P->>E: render(target=row,quote,blockedReason,onSubmit)
end
break Guest hoặc không còn quyền viết
 E-->>U: nhắc đăng nhập hoặc hiện blockedReason
end
U->>E: nhập nội dung rồi send()
E->>E: validate(draft), countVisibleWords(draft)
break Rỗng hoặc vượt 1000 từ
 E-->>U: hiện fieldError và giữ draft
end
E->>P: onSubmit(draft,targetId)
P->>A: createComment(postId,{content,replyToCommentId})
A->>F: apiFetch(path,POST,json)
F->>H: POST /api/v1/posts/{id}/comments
alt Đã commit
 H-->>F: 201 CommentResponse
 F-->>A: decoded response
 A-->>P: created comment
 P->>P: applyCreated(response), invalidate thread query
 P->>E: reset draft và bỏ target
 P-->>U: hiện bình luận và số đếm từ cây mới
else Từ chối nội dung, quyền hoặc trạng thái
 H-->>F: 400, 401, 403, 404 hoặc 409 ProblemDetail
 F-->>A: ApiError(status,code,errors)
 A-->>P: ApiError
 P->>E: setPending(false), giữ draft, setError(code)
 P-->>U: báo lỗi tại control hoặc cập nhật quyền và cây
end
```

![Gọi hàm và state phía client](diagrams/client-detail.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem` → `CommentSection` — `Mở bình luận hoặc đổi sort`
2. `CommentSection` → `PostApi` — `getComments(postId,sort,cursor)`
3. `PostApi` → `SharedApi.apiFetch` — `apiFetch(path,GET,query)`
4. `SharedApi.apiFetch` → `Server` — `GET /api/v1/posts/{id}/comments?sort&cursor`
5. `Server` → `SharedApi.apiFetch` — `200 CommentPage hoặc 404 NOT_FOUND`
6. `SharedApi.apiFetch` → `PostApi` — `decoded page hoặc ApiError`
7. `PostApi` → `CommentSection` — `dữ liệu đúng query key hoặc trạng thái không xem được`
8. `CommentSection` → `Người xem` — `hiển thị NOT_FOUND` · Nhánh `Không thể xem bài`
9. `CommentSection` → `Comment` — `render(row,placeholder,repliedTo)`
10. `Người xem` → `CommentSection` — `openComposer()` · Nhánh `Viết bình luận gốc`
11. `CommentSection` → `CommentComposer` — `render(target=null,blockedReason,onSubmit)`
12. `Người xem` → `Comment` — `reply(row)` · Nhánh `Trả lời một dòng hiện hành`
13. `Comment` → `CommentSection` — `selectReply(row)`
14. `CommentSection` → `CommentComposer` — `render(target=row,quote,blockedReason,onSubmit)`
15. `CommentComposer` → `Người xem` — `nhắc đăng nhập hoặc hiện blockedReason` · Nhánh `Guest hoặc không còn quyền viết`
16. `Người xem` → `CommentComposer` — `nhập nội dung rồi send()`
17. `CommentComposer` → `CommentComposer` — `validate(draft), countVisibleWords(draft)`
18. `CommentComposer` → `Người xem` — `hiện fieldError và giữ draft` · Nhánh `Rỗng hoặc vượt 1000 từ`
19. `CommentComposer` → `CommentSection` — `onSubmit(draft,targetId)`
20. `CommentSection` → `PostApi` — `createComment(postId,{content,replyToCommentId})`
21. `PostApi` → `SharedApi.apiFetch` — `apiFetch(path,POST,json)`
22. `SharedApi.apiFetch` → `Server` — `POST /api/v1/posts/{id}/comments`
23. `Server` → `SharedApi.apiFetch` — `201 CommentResponse` · Nhánh `Đã commit`
24. `SharedApi.apiFetch` → `PostApi` — `decoded response`
25. `PostApi` → `CommentSection` — `created comment`
26. `CommentSection` → `CommentSection` — `applyCreated(response), invalidate thread query`
27. `CommentSection` → `CommentComposer` — `reset draft và bỏ target`
28. `CommentSection` → `Người xem` — `hiện bình luận và số đếm từ cây mới`
29. `Server` → `SharedApi.apiFetch` — `400, 401, 403, 404 hoặc 409 ProblemDetail` · Nhánh `Từ chối nội dung, quyền hoặc trạng thái`
30. `SharedApi.apiFetch` → `PostApi` — `ApiError(status,code,errors)`
31. `PostApi` → `CommentSection` — `ApiError`
32. `CommentSection` → `CommentComposer` — `setPending(false), giữ draft, setError(code)`
33. `CommentSection` → `Người xem` — `báo lỗi tại control hoặc cập nhật quyền và cây`

<!-- sequence-steps:end -->

### Server — đọc và ghi

```mermaid
sequenceDiagram
    autonumber
participant C as CommentController / ContentWorkflowController
participant W as ContentWorkflowServiceImpl
participant S as CommentServiceImpl
participant P as PostRepository
participant A as UserQueryService / GroupPostPolicy
participant R as CommentRepository
participant E as Comment
participant V as CommentCreated
participant M as MentionService
participant N as NotificationService
participant D as CommentHttpMapper
C->>S: list(postId,sort,viewerId,cursor)
S->>P: findVisiblePost(postId,viewerId)
P-->>S: PostRef hoặc rỗng
break Bài không khả kiến
 S-->>C: 404 NOT_FOUND
end
S->>R: pageRoots(postId,sort,cursor)
R-->>S: RootRow[] từ projection
S->>R: replies(rootIds), countVisible(postId)
R-->>S: ReplyRow[] và total
S->>S: assembleVisibleTree(rows,replies,currentQuote,total,nextCursor)
S-->>C: CursorPage of CommentView
C->>C: map GET response 200
C->>W: createComment(principal.id,postId,input.replyToCommentId,input.content)
Note over W,N: Giao dịch tạo và notification chung
W->>S: create(actorId,postId,targetId,content)
S->>P: lockForComment(postId)
P-->>S: Post managed hoặc rỗng
S->>A: lấy restriction và kiểm quyền xem, canComment trong nhóm
A-->>S: điều kiện hiện hành
break Bài ngoài phạm vi, đang khóa hoặc actor HEAVY
 S-->>W: NOT_FOUND, FORBIDDEN, POST_LOCKED hoặc COMMENTING_RESTRICTED
 W-->>C: rollback và trả ProblemDetail
end
S->>S: parseAllowedDocument(content), requireWordCount(1..1000)
break Nội dung không hợp lệ
 S-->>W: VALIDATION_FAILED kèm errors
 W-->>C: rollback, 400
end
alt targetId trống
 S->>E: createRoot(post,actor,doc,now)
 E-->>S: Comment(NORMAL,parent=null,repliedTo=null)
else Có targetId
 S->>R: findTargetForUpdate(postId,targetId)
 R-->>S: Optional Comment managed
 break Đích thiếu, xóa, đã gỡ hoặc bị ẩn
  S-->>W: NOT_FOUND
  W-->>C: rollback, 404
 end
 S->>E: createReply(post,actor,target,doc,now)
 E-->>S: Comment(NORMAL,parent=rootId,repliedTo=target.id)
end
S->>R: save(comment)
R-->>S: comment có id
S->>V: from(saved,target)
V-->>S: CommentCreated(id,postId,authorId,rootId,targetId,publishedAt)
S-->>W: CommentCreated
W->>M: recordMentions(created,content)
M-->>W: resolved userIds
W->>N: onCommentCreated(created,mentions)
N-->>W: notification records đã ghi
W-->>C: CommentCreated sau commit
C->>D: toResponse(created)
D-->>C: new CommentResponse(id,postId,parentId,repliedToId,publishedAt)
C->>C: write 201
```

![Controller, giao dịch tạo, factory và phản hồi](diagrams/server-detail.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `CommentController / ContentWorkflowController` → `CommentServiceImpl` — `list(postId,sort,viewerId,cursor)`
2. `CommentServiceImpl` → `PostRepository` — `findVisiblePost(postId,viewerId)`
3. `PostRepository` → `CommentServiceImpl` — `PostRef hoặc rỗng`
4. `CommentServiceImpl` → `CommentController / ContentWorkflowController` — `404 NOT_FOUND` · Nhánh `Bài không khả kiến`
5. `CommentServiceImpl` → `CommentRepository` — `pageRoots(postId,sort,cursor)`
6. `CommentRepository` → `CommentServiceImpl` — `RootRow[] từ projection`
7. `CommentServiceImpl` → `CommentRepository` — `replies(rootIds), countVisible(postId)`
8. `CommentRepository` → `CommentServiceImpl` — `ReplyRow[] và total`
9. `CommentServiceImpl` → `CommentServiceImpl` — `assembleVisibleTree(rows,replies,currentQuote,total,nextCursor)`
10. `CommentServiceImpl` → `CommentController / ContentWorkflowController` — `CursorPage of CommentView`
11. `CommentController / ContentWorkflowController` → `CommentController / ContentWorkflowController` — `map GET response 200`
12. `CommentController / ContentWorkflowController` → `ContentWorkflowServiceImpl` — `createComment(principal.id,postId,input.replyToCommentId,input.content)`
13. `ContentWorkflowServiceImpl` → `CommentServiceImpl` — `create(actorId,postId,targetId,content)`
   - Ngữ cảnh: `Giao dịch tạo và notification chung`
14. `CommentServiceImpl` → `PostRepository` — `lockForComment(postId)`
15. `PostRepository` → `CommentServiceImpl` — `Post managed hoặc rỗng`
16. `CommentServiceImpl` → `UserQueryService / GroupPostPolicy` — `lấy restriction và kiểm quyền xem, canComment trong nhóm`
17. `UserQueryService / GroupPostPolicy` → `CommentServiceImpl` — `điều kiện hiện hành`
18. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `NOT_FOUND, FORBIDDEN, POST_LOCKED hoặc COMMENTING_RESTRICTED` · Nhánh `Bài ngoài phạm vi, đang khóa hoặc actor HEAVY`
19. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `rollback và trả ProblemDetail`
20. `CommentServiceImpl` → `CommentServiceImpl` — `parseAllowedDocument(content), requireWordCount(1..1000)`
21. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `VALIDATION_FAILED kèm errors` · Nhánh `Nội dung không hợp lệ`
22. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `rollback, 400`
23. `CommentServiceImpl` → `Comment` — `createRoot(post,actor,doc,now)` · Nhánh `targetId trống`
24. `Comment` → `CommentServiceImpl` — `Comment(NORMAL,parent=null,repliedTo=null)`
25. `CommentServiceImpl` → `CommentRepository` — `findTargetForUpdate(postId,targetId)` · Nhánh `Có targetId`
26. `CommentRepository` → `CommentServiceImpl` — `Optional Comment managed`
27. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `NOT_FOUND` · Nhánh `Có targetId` → `Đích thiếu, xóa, đã gỡ hoặc bị ẩn`
28. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `rollback, 404`
29. `CommentServiceImpl` → `Comment` — `createReply(post,actor,target,doc,now)` · Nhánh `Có targetId`
30. `Comment` → `CommentServiceImpl` — `Comment(NORMAL,parent=rootId,repliedTo=target.id)`
31. `CommentServiceImpl` → `CommentRepository` — `save(comment)`
32. `CommentRepository` → `CommentServiceImpl` — `comment có id`
33. `CommentServiceImpl` → `CommentCreated` — `from(saved,target)`
34. `CommentCreated` → `CommentServiceImpl` — `CommentCreated(id,postId,authorId,rootId,targetId,publishedAt)`
35. `CommentServiceImpl` → `ContentWorkflowServiceImpl` — `CommentCreated`
36. `ContentWorkflowServiceImpl` → `MentionService` — `recordMentions(created,content)`
37. `MentionService` → `ContentWorkflowServiceImpl` — `resolved userIds`
38. `ContentWorkflowServiceImpl` → `NotificationService` — `onCommentCreated(created,mentions)`
39. `NotificationService` → `ContentWorkflowServiceImpl` — `notification records đã ghi`
40. `ContentWorkflowServiceImpl` → `CommentController / ContentWorkflowController` — `CommentCreated sau commit`
41. `CommentController / ContentWorkflowController` → `CommentHttpMapper` — `toResponse(created)`
42. `CommentHttpMapper` → `CommentController / ContentWorkflowController` — `new CommentResponse(id,postId,parentId,repliedToId,publishedAt)`
43. `CommentController / ContentWorkflowController` → `CommentController / ContentWorkflowController` — `write 201`

<!-- sequence-steps:end -->

### Server — xử lý độc lập bằng job

```mermaid
sequenceDiagram
    autonumber
participant J as CommentScanJob
participant S as CommentScanServiceImpl
participant R as CommentRepository
participant A as AiService
participant E as Comment
participant F as AiFindingsService
participant P as PointsService
participant N as NotificationService
J->>S: pickThreads(batchSize)
S->>R: selectHotThreadCandidates(window,threshold)
R-->>S: id, version, root, role của bình luận đủ điều kiện
S-->>J: ThreadScanTask[]
loop Mỗi tác vụ khi AI moderation bật
 J->>S: callAi(task)
 S->>A: moderate(task.currentContent)
 A-->>S: ScanResult hoặc lỗi sau retry M13
 S-->>J: ScanResult
 opt Có kết quả
  Note over J,N: Một giao dịch áp kết quả và ghi qua service owner
  J->>S: apply(task,result)
  S->>R: lockCurrent(task.id)
  R-->>S: Comment managed
  alt Đã quét, đổi nội dung, đã gỡ, tác giả là Admin hoặc mất khả kiến
   S-->>J: stale, bỏ kết quả
  else Vẫn đúng phiên bản
   S->>E: markScanned(now)
   opt score từ 0.5
    S->>E: hideByAi()
   end
   S-->>J: CommentScanApplied(id,author,scoreBand)
   alt score từ 0.9
    J->>P: deductForContent(applied)
    J->>N: onCommentHidden(applied)
   else score từ 0.5 đến dưới 0.9
    J->>F: apply(applied), mở hoặc gộp mục AI cho vụ
   else score dưới 0.5
    Note over J,E: Giữ NORMAL
   end
   J->>J: commit, phát SSE của notification sau commit nếu có
  end
 end
end
```

![Chọn và áp kết quả quét sau khi bình luận đã hiện](diagrams/server-scan.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `CommentScanJob` → `CommentScanServiceImpl` — `pickThreads(batchSize)`
2. `CommentScanServiceImpl` → `CommentRepository` — `selectHotThreadCandidates(window,threshold)`
3. `CommentRepository` → `CommentScanServiceImpl` — `id, version, root, role của bình luận đủ điều kiện`
4. `CommentScanServiceImpl` → `CommentScanJob` — `ThreadScanTask[]`
5. `CommentScanJob` → `CommentScanServiceImpl` — `callAi(task)` · Nhánh `Mỗi tác vụ khi AI moderation bật`
6. `CommentScanServiceImpl` → `AiService` — `moderate(task.currentContent)`
7. `AiService` → `CommentScanServiceImpl` — `ScanResult hoặc lỗi sau retry M13`
8. `CommentScanServiceImpl` → `CommentScanJob` — `ScanResult`
9. `CommentScanJob` → `CommentScanServiceImpl` — `apply(task,result)` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả`
   - Ngữ cảnh: `Một giao dịch áp kết quả và ghi qua service owner`
10. `CommentScanServiceImpl` → `CommentRepository` — `lockCurrent(task.id)`
11. `CommentRepository` → `CommentScanServiceImpl` — `Comment managed`
12. `CommentScanServiceImpl` → `CommentScanJob` — `stale, bỏ kết quả` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Đã quét, đổi nội dung, đã gỡ, tác giả là Admin hoặc mất khả kiến`
13. `CommentScanServiceImpl` → `Comment` — `markScanned(now)` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản`
14. `CommentScanServiceImpl` → `Comment` — `hideByAi()` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản` → `score từ 0.5`
15. `CommentScanServiceImpl` → `CommentScanJob` — `CommentScanApplied(id,author,scoreBand)` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản`
16. `CommentScanJob` → `PointsService` — `deductForContent(applied)` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản` → `score từ 0.9`
17. `CommentScanJob` → `NotificationService` — `onCommentHidden(applied)`
18. `CommentScanJob` → `AiFindingsService` — `apply(applied), mở hoặc gộp mục AI cho vụ` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản` → `score từ 0.5 đến dưới 0.9`
   - Ngữ cảnh: Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản` → `score dưới 0.5` · `Giữ NORMAL`
19. `CommentScanJob` → `CommentScanJob` — `commit, phát SSE của notification sau commit nếu có` · Nhánh `Mỗi tác vụ khi AI moderation bật` → `Có kết quả` → `Vẫn đúng phiên bản`

<!-- sequence-steps:end -->

Với điểm từ 0.5 đến dưới 0.9, ẩn và ghi mục AI, chỉ trừ điểm khi Mod quyết định giữ ẩn vì vi phạm. Từ 0.9, ẩn, trừ điểm và ghi thông báo COMMENT_HIDDEN cùng giao dịch. Điểm thấp hơn 0.5 chỉ cập nhật scannedAt. DB-M04 đã có scanned_at và is_points_deducted. Nếu phiên bản thay đổi giữa pick và apply, bỏ kết quả cũ; job đọc nội dung hiện hành ở kỳ sau.

## 4. Ca kiểm tra theo SC

| Nguồn | HTTP / ghi | UI và downstream |
|---|---|---|
| SC-M04-001 M2 | 200 cây và tổng 5; R411 trước R412 trong cả ba sort | Đổi sort chỉ sắp gốc. |
| SC-M04-002 M4 | 201 C404 NORMAL, hai FK null, mention/notification đúng người nhận | Tải lại cây, tổng 5→6. |
| SC-M04-003 M4/E1 | 201 reply tới C401 hoặc R411; với R411 lưu parent=C401, repliedTo=R411 | Hiện ở cấp hai và trích chính đích. |
| SC-M04-003 E2/E4 | Gốc xóa, R411 hiện → được trả lời R411; đích bị xóa ngay trước gửi → 404 không insert | Không cho chọn placeholder; giữ draft khi đích mất. |
| SC-M04-002 E5–E8, SC-M04-003 E9–E12 | Khóa bài, HEAVY, mất quyền xem hoặc nhóm khóa → 409/403/404 theo nguyên nhân, không insert/notify | Hiện blockedReason hoặc trạng thái không xem được. |
| SC-M04-003 E13–E17 | 1001 từ, hoặc chỉ khoảng trắng → 400; thân 1000 từ và quote dài vẫn hợp lệ | Bộ đếm chỉ xét thân. Blockquote tự nhập có tính. |
| H35 / FR-M08-08 | .49 / .50 / .90 → ghi mốc / ẩn + mục AI / ẩn + điểm + notice. Task stale không áp, rollback hiệu ứng nếu lỗi ghi. | Lỗi job không gọi lại POST hoặc trả lỗi cho request đã commit. |