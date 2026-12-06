# Tạo và đăng bài viết

[Phân tích](analysis-design.md) · [Thiết kế chi tiết](detail.md).

## 5.1.1 Phạm vi
Tác giả lưu nháp, chọn phân loại và gửi. Bài có thể công khai, vào hàng Mod/nhóm hoặc bị AI từ chối. Hệ thống xác định hàng theo ngữ cảnh nhóm và điểm, đưa tác giả đến trạng thái phù hợp.

## 5.1.2 Biểu đồ lớp thiết kế

### Phía client
[![Lớp client của editor bài viết](diagrams/m03-client-classes.svg)](diagrams/m03-client-classes.svg)

### Phía server
[![Lớp server xử lý nháp, gửi và kiểm duyệt](diagrams/m03-server-classes.svg)](diagrams/m03-server-classes.svg)

## 5.1.3 Biểu đồ tuần tự

### Phía client
[![Lưu và gửi từ editor](diagrams/m03-client-sequence.svg)](diagrams/m03-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Tác giả` → `PostEditor` — `onBodyChange(doc)`
2. `PostEditor` → `PostEditorPage` — `onChange({content,visibleWordCount})`
3. `Tác giả` → `PostEditorPage` — `onSaveDraft(form)`
4. `PostEditorPage` → `PostFeatureApi` — `createDraft(draftInput)` · Nhánh `Không có draftId`
5. `PostFeatureApi` → `SharedApi` — `apiFetch(posts, POST json=draftInput)`
6. `SharedApi` → `Server` — `POST /api/v1/posts`
7. `Server` → `SharedApi` — `HTTP 201 DraftView hoặc 400/403`
8. `PostEditorPage` → `PostFeatureApi` — `updatePost(draftId,draftInput)` · Nhánh `Đã có draftId`
9. `PostFeatureApi` → `SharedApi` — `apiFetch(postPath, PUT json=draftInput)`
10. `SharedApi` → `Server` — `PUT /api/v1/posts/{id}`
11. `Server` → `SharedApi` — `HTTP 200 DraftView hoặc 400/403/404/409`
12. `SharedApi` → `PostFeatureApi` — `response`
13. `PostFeatureApi` → `PostEditorPage` — `DraftView hoặc ApiError`
14. `PostEditorPage` → `Tác giả` — `giữ editor và lỗi theo field/code` · Nhánh `Lỗi lưu`
15. `PostEditorPage` → `PostFeatureApi` — `uploadAttachment(draftId,file)` · Nhánh `Đã lưu` → `Có file mới khi đã có ID`
   - Ngữ cảnh: `Ghi draftId và updatedAt từ DraftView, xóa dirty khi đúng snapshot`
16. `PostFeatureApi` → `SharedApi` — `apiFetch(attachmentPath, POST multipart)`
17. `SharedApi` → `Server` — `POST /api/v1/posts/{id}/attachments`
18. `Server` → `SharedApi` — `HTTP 201 AttachmentView hoặc lỗi theo code`
19. `SharedApi` → `PostFeatureApi` — `response`
20. `PostFeatureApi` → `PostEditorPage` — `AttachmentView hoặc ApiError`
21. `Tác giả` → `PostEditorPage` — `onSubmit(form)` · Nhánh `Đã lưu`
22. `PostEditorPage` → `PostFeatureApi` — `submitPost(draftId)`
23. `PostFeatureApi` → `SharedApi` — `apiFetch(submitPath, POST)`
24. `SharedApi` → `Server` — `POST /api/v1/posts/{id}/submit`
25. `Server` → `SharedApi` — `HTTP 200 SubmitResult hoặc 400/401/403/404/409`
26. `SharedApi` → `PostFeatureApi` — `response`
27. `PostFeatureApi` → `PostEditorPage` — `SubmitResult hoặc ApiError`
28. `PostEditorPage` → `Tác giả` — `hiện bài và mốc công bố` · Nhánh `Đã lưu` → `200 PUBLISHED`
29. `PostEditorPage` → `Tác giả` — `hiện hàng duyệt hoặc nhóm vi phạm và đường sửa` · Nhánh `Đã lưu` → `200 PENDING hoặc REJECTED`
30. `PostEditorPage` → `Tác giả` — `giữ dữ liệu theo lỗi, đọc lại ID nếu trạng thái chưa chắc chắn` · Nhánh `Đã lưu` → `HTTP lỗi`

<!-- sequence-steps:end -->

### Phía server
[![Ghi nháp và nội dung](diagrams/m03-save-server-sequence.svg)](diagrams/m03-save-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `PostController` → `PostServiceImpl` — `createDraft(principal.userId,postDraft)` · Nhánh `Tạo`
2. `PostServiceImpl` → `UserQueryService` — `getRestriction(authorId)`
3. `UserQueryService` → `PostServiceImpl` — `restriction`
4. `PostServiceImpl` → `GroupPostPolicy` — `requireCanPost(groupId,authorId)` · Nhánh `Tạo` → `Có groupId`
5. `GroupPostPolicy` → `PostServiceImpl` — `groupGate hoặc DomainError`
6. `PostServiceImpl` → `Post` — `createDraft(authorId,postDraft,now)` · Nhánh `Tạo` → `Qua quyền và dữ liệu`
7. `Post` → `PostServiceImpl` — `Post DRAFT/NORMAL/NONE với createdAt và updatedAt`
8. `PostController` → `PostServiceImpl` — `update(principal.userId,postId,postDraft)` · Nhánh `Sửa`
9. `PostServiceImpl` → `PostRepository` — `findForUpdate(postId)`
10. `PostRepository` → `PostServiceImpl` — `existingPost hoặc empty`
11. `PostServiceImpl` → `Post` — `replaceDraftContent(postDraft,now) trên existingPost` · Nhánh `Sửa` → `Đúng tác giả, trạng thái và dữ liệu`
12. `Post` → `PostServiceImpl` — `Post dùng authorId và createdAt cũ`
13. `PostServiceImpl` → `PostController` — `DomainError 400/403/404/409` · Nhánh `Validation hoặc quyền từ chối`
14. `PostServiceImpl` → `PostRepository` — `save(post)` · Nhánh `Có Post hợp lệ`
   - Ngữ cảnh: `T1 ghi bài, poll, liên kết tệp và phân loại`
15. `PostRepository` → `PostServiceImpl` — `persistedPost với id, status và updatedAt`
16. `PostServiceImpl` → `ClassificationService` — `saveDraftClassification(post.id,topicIds,tags)`
17. `ClassificationService` → `PostServiceImpl` — `saved hoặc DomainError`
18. `PostServiceImpl` → `PostController` — `rollback T1` · Nhánh `Có Post hợp lệ` → `Lỗi lưu`
19. `PostServiceImpl` → `PostController` — `postId khi tạo hoặc void khi sửa` · Nhánh `Có Post hợp lệ` → `Lưu thành công`
20. `PostController` → `PostController` — `mapDraftView(persisted projection by postId)`

<!-- sequence-steps:end -->
[![Gửi, gọi AI và áp kết quả](diagrams/m03-publish-server-sequence.svg)](diagrams/m03-publish-server-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `ContentWorkflowController` → `ContentWorkflowServiceImpl` — `submitPost(principal.userId,postId)`
2. `ContentWorkflowServiceImpl` → `PostServiceImpl` — `submit(authorId,postId)`
3. `PostServiceImpl` → `PostRepository` — `findForUpdate(postId)`
4. `PostRepository` → `PostServiceImpl` — `post hoặc empty`
5. `PostServiceImpl` → `GroupPostPolicy` — `requireCanPost(post.groupId,authorId)` · Nhánh `Có nhóm`
6. `GroupPostPolicy` → `PostServiceImpl` — `groupGate hoặc DomainError`
7. `PostServiceImpl` → `ClassificationService` — `validateForSubmit(postId)`
8. `ClassificationService` → `PostServiceImpl` — `activeTopicIds và validTags hoặc DomainError`
9. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `DomainError, rollback T2` · Nhánh `Sai quyền, trạng thái, nội dung hoặc phân loại`
10. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `400/403/404/409 với code`
11. `PostServiceImpl` → `Post` — `beginReview(now) trên post` · Nhánh `Có thể gửi`
12. `Post` → `PostServiceImpl` — `PENDING, hai cờ false`
13. `PostServiceImpl` → `PostRepository` — `save(post)`
14. `PostRepository` → `PostServiceImpl` — `ticket theo revision của Post đã lưu`
15. `PostServiceImpl` → `ContentWorkflowServiceImpl` — `SubmitState(ticket,groupGate,needsScan) sau T2`
16. `ContentWorkflowServiceImpl` → `PostScanService` — `scanPending(ticket)` · Nhánh `Có thể gửi` → `Cần quét`
17. `PostScanService` → `AiScanService` — `scan(ticket.contentSnapshot)`
18. `AiScanService` → `PostScanService` — `bốn điểm hoặc timeout theo M13`
19. `PostScanService` → `ContentWorkflowServiceImpl` — `MaxScore hoặc RetryExhausted`
20. `ContentWorkflowServiceImpl` → `ContentWorkflowServiceImpl` — `useOutcome(BYPASS)` · Nhánh `Có thể gửi` → `Bỏ qua quét`
21. `ContentWorkflowServiceImpl` → `PostScanService` — `applyResult(ticket,outcome,now)` · Nhánh `Có thể gửi`
22. `PostScanService` → `PostRepository` — `findForUpdate(postId)`
23. `PostRepository` → `PostScanService` — `latestPost`
24. `PostScanService` → `ContentWorkflowServiceImpl` — `stale với current post state` · Nhánh `Có thể gửi` → `Ticket không còn hiệu lực`
25. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `409 POST_SUBMISSION_CHANGED`
26. `PostScanService` → `InitialPostReviewPolicy` — `decide(groupGate,outcome)` · Nhánh `Có thể gửi` → `Ticket hợp lệ`
   - Ngữ cảnh: `T3 áp kết quả, biện pháp liên quan và lưu thông báo`
27. `InitialPostReviewPolicy` → `PostScanService` — `PUBLISH, SYSTEM_QUEUE, GROUP_QUEUE hoặc REJECT`
28. `PostScanService` → `Post` — `publish(now) trên latestPost` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `PUBLISH`
29. `PostScanService` → `Post` — `queueSystemReview(now) trên latestPost` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `SYSTEM_QUEUE`
30. `PostScanService` → `Post` — `queueGroupReview(now) trên latestPost` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `GROUP_QUEUE`
31. `PostScanService` → `Post` — `rejectByAi(outcome.category,now) trên latestPost` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `REJECT`
32. `PostScanService` → `PostRepository` — `save(latestPost)` · Nhánh `Có thể gửi` → `Ticket hợp lệ`
33. `PostRepository` → `PostScanService` — `persistedPost và mốc công bố`
34. `PostScanService` → `ContentWorkflowServiceImpl` — `AppliedScan(persistedPost,score,firstPublish)`
35. `ContentWorkflowServiceImpl` → `AiFindingsService` — `applyInitialPostFinding(appliedScan)` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `Có kết quả AI cần xử lý`
36. `AiFindingsService` → `ContentWorkflowServiceImpl` — `findingResult gồm cảnh cáo nếu có`
37. `ContentWorkflowServiceImpl` → `NotificationService` — `recordPostResult(appliedScan,findingResult)` · Nhánh `Có thể gửi` → `Ticket hợp lệ`
38. `NotificationService` → `ContentWorkflowServiceImpl` — `notificationIds`
39. `ContentWorkflowServiceImpl` → `ContentWorkflowController` — `SubmitResult ánh xạ từ AppliedScan sau commit T3`
40. `ContentWorkflowServiceImpl` → `PostEmbeddingService` — `enqueueAfterPublish(postId)` · Nhánh `Có thể gửi` → `Ticket hợp lệ` → `Vừa công bố lần đầu`

<!-- sequence-steps:end -->

## 5.1.4 Kết quả
Quét ngoài giao dịch và chỉ lần gửi còn hiệu lực được cập nhật. Người khác Owner có thể vào hàng nhóm theo quy tắc duyệt trước. Khi công bố lần đầu, hệ thống ghi thông báo đủ điều kiện và tạo tác vụ embedding. Nháp mới chỉ có tệp cần chốt hợp đồng tải tệp tạm.