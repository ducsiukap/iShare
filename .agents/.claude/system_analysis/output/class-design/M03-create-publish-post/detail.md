# Chi tiết thiết kế — Tạo và đăng bài viết

[FR-M03](../../../../../../docs/specs/fr/FR-M03.md) · [US-M03](../../../../../../docs/specs/us/US-M03.md) · [SC-M03](../../../../../../docs/specs/scenarios/M03/SC-M03.md) · [ARCH-001](../../architecture/ARCH-001-kien-truc-va-skeleton.md). Xem [phân tích](analysis-design.md). Thiết kế dùng chung editor, T1 lưu nháp, T2 chốt yêu cầu gửi, T3 áp kiểm duyệt. Bài ngoài nhóm, bài của Owner nhóm và bài của thành viên khác Owner khác nhau ở chính sách gửi và nơi nhận duyệt. Bảng quyết định, sơ đồ tuần tự và ca kiểm tra thể hiện cả ba. Class/API frontend theo ARCH §7.5 và server theo ARCH §5.5, §5.11, §8.2. Kiểu DTO/result, tên handler, factory và phương thức kho chưa có chữ ký kiến trúc được mô tả như hợp đồng triển khai đề xuất.

## Lớp phía client

```mermaid
classDiagram
class PostEditorPage {
  +groupId: number?
  +routePostId: number?
  -draftId: number?
  -form: PostDraftForm
  -dirty: boolean
  -pendingSubmit: boolean
  -submitResult: SubmitResult?
  -errors: FieldErrors
  +loadDraft(id)
  +onSaveDraft(form) DraftView
  +onSubmit(form) SubmitResult
  +onSuggestTopics()
}
class PostEditor {
  +draft: PostDraftForm
  +onChange: ChangeCallback
  -tiptap: Editor
  -visibleWordCount: number
  +onBodyChange(doc)
}
class TopicPicker {
  +selectedTopicIds: number[]
  +suggestions: TopicView[]
  +onSelect(ids)
}
class TagField {
  +tags: string[]
  -inputValue: string
  +onChange(tags)
}
class PollEditor {
  +draft: PollDraft?
  +onChange: ChangeCallback
  -localValidation: FieldErrors
  +onOptionChange(index, label)
}
class AttachmentPicker {
  +attachments: AttachmentView[]
  -queuedFiles: File[]
  -uploads: UploadState[]
  +onPick(files)
  +onRemove(item)
}
class PostFeatureApi {
  +createDraft(input) DraftView
  +updatePost(id,input) DraftView
  +uploadAttachment(id,file) AttachmentView
  +removeAttachment(id,attachmentId)
  +suggestTopics(id) TopicView[]
  +getPost(id) PostView
  +submitPost(id) SubmitResult
}
class SharedApi {
  +apiFetch(path, options) Response
}
PostEditorPage *-- PostEditor
PostEditorPage *-- TopicPicker
PostEditorPage *-- TagField
PostEditorPage *-- PollEditor
PostEditorPage *-- AttachmentPicker
PostEditorPage --> PostFeatureApi
PostFeatureApi --> SharedApi
```

![Lớp client của editor và các bước gửi](diagrams/m03-client-classes.svg)

## Lớp phía server

```mermaid
classDiagram
class PostController {
  -posts: PostService
  +createDraft(principal,request) DraftView
  +updatePost(principal,id,request) DraftView
  +uploadAttachment(principal,id,file) AttachmentView
}
class ContentWorkflowController {
  -workflow: ContentWorkflowService
  +submitPost(principal,id) SubmitResult
}
class ContentWorkflowServiceImpl {
  -postService: PostService
  -postScan: PostScanService
  -notifications: NotificationService
  -aiFindings: AiFindingsService
  -embedding: PostEmbeddingService
  +submitPost(authorId,postId) SubmitResult
}
class PostServiceImpl {
  -repository: PostRepository
  -classification: ClassificationService
  -groupPolicy: GroupPostPolicy
  -users: UserQueryService
  +createDraft(authorId,draft) long
  +update(authorId,postId,draft)
  +submit(authorId,postId) SubmitState
}
class PostScanService {
  -scanner: AiScanService
  -repository: PostRepository
  -decisionPolicy: InitialPostReviewPolicy
  +scanPending(ticket) ScanOutcome
  +applyResult(ticket,outcome,now) AppliedScan
}
class PostRepository {
  +findForUpdate(postId) Post
  +save(post) Post
}
class Post {
  +id: long
  +authorId: long
  +groupId: Long?
  +title: string?
  +content: RichText?
  +gradeLevel: int?
  +status: PostStatus
  +moderationStatus: ModerationStatus
  +commentLock: CommentLock
  +isInReviewQueue: boolean
  +isAwaitingGroupReview: boolean
  +publishedAt: Instant?
  +rejectedAt: Instant?
  +anonymous: boolean
  +createdAt: Instant
  +updatedAt: Instant
  +createDraft(authorId,draft,now) Post
  +replaceDraftContent(draft,now)
  +beginReview(now)
  +publish(now)
  +queueGroupReview(now)
  +queueSystemReview(now)
  +rejectByAi(category,now)
}
class Poll {
  +postId: long
  +options: PollOption[]
  +multipleChoice: boolean
  +resultsHidden: boolean
  +closesAt: Instant
  +replace(draft,now)
}
class PostAttachment {
  +postId: long
  +fileName: string
  +fileUrl: string
  +kind: AttachmentKind
  +fileFormat: AttachmentFormat
  +fileSize: int
  +create(postId,uploadedObject) PostAttachment
}
class GroupPostPolicy {
  +requireCanPost(groupId,authorId) GroupGate
}
class UserQueryService {
  +getRestriction(authorId) UserRestriction
}
class ClassificationService {
  +saveDraftClassification(postId,topicIds,tags)
  +validateForSubmit(postId)
}
class InitialPostReviewPolicy {
  +decide(groupGate,scanOutcome) Decision
}
class AiScanService {
  +scan(payload) ScanOutcome
}
class AiFindingsService {
  +applyInitialPostFinding(scan) FindingResult
}
class NotificationService {
  +recordPostResult(applied,findingResult) List~Long~
}
class PostEmbeddingService {
  +enqueueAfterPublish(postId)
}
PostController --> PostServiceImpl
ContentWorkflowController --> ContentWorkflowServiceImpl
ContentWorkflowServiceImpl --> PostServiceImpl
ContentWorkflowServiceImpl --> PostScanService
ContentWorkflowServiceImpl --> AiFindingsService
ContentWorkflowServiceImpl --> NotificationService
ContentWorkflowServiceImpl --> PostEmbeddingService
PostServiceImpl --> PostRepository
PostServiceImpl --> UserQueryService
PostServiceImpl --> GroupPostPolicy
PostServiceImpl --> ClassificationService
PostScanService --> PostRepository
PostScanService --> AiScanService
PostScanService --> InitialPostReviewPolicy
PostRepository --> Post
Post "1" *-- "0..1" Poll
Post "1" *-- "*" PostAttachment
```

![Lớp server của lưu nháp, gửi và áp kiểm duyệt](diagrams/m03-server-classes.svg)

## Chữ ký, phần dữ liệu và commit

| Owner | Đầu vào → đầu ra | Ý nghĩa thực thi |
|---|---|---|
| PostController.createDraft | POST `/api/v1/posts`, principal + PostDraftRequest → 201 DraftView{id,status,updatedAt} | PostDraftRequest gồm groupId, title, content Tiptap, gradeLevel, anonymous, topicIds, tags, poll và temporaryAttachmentKeys đề xuất cho tệp đầu tiên. Đối với ID nhóm, xác định quyền từ M11. |
| PostController.updatePost | PUT `/api/v1/posts/{id}`, principal + PostDraftRequest → 200 DraftView | Gọi update rồi đọc bản chiếu; xác thực chủ sở hữu trong T1, gán lại nội dung, giữ author/createdAt. Chỉ đường Nháp/Bị từ chối trong phạm vi này. |
| PostController.uploadAttachment | POST `/api/v1/posts/{id}/attachments`, multipart một tệp → 201 AttachmentView | Kiểm kích thước, mime và quyền; lưu storage trước khi gắn metadata trong T1, xóa object mồ côi nếu DB fail. Khi cập nhật/tách tệp vẫn giữ bất biến nháp có ít nhất một thành phần. |
| PostServiceImpl | createDraft(authorId,draft) → postId; update(authorId,postId,draft) → void; submit(authorId,postId) → SubmitState | Kiểm mức MEDIUM/HEAVY khi tạo/gửi. T1 lưu Post, Poll và phân loại. T2 khóa bài, kiểm 1–3 Topic còn hiệu lực và tối đa 5 Tag, quyền nhóm hiện tại, tiêu đề + body hoặc poll. |
| Post | createDraft, replaceDraftContent | Factory gán authorId/groupId, DRAFT/NORMAL/NONE, flags false, createdAt=updatedAt=now; replaceDraftContent gán title/content/grade và cập nhật/persist poll hợp lệ cùng T1. |
| Post | beginReview/publish/queueGroupReview/queueSystemReview/rejectByAi | Bắt đầu PENDING với hai cờ false. Publish gán PUBLISHED và mốc lần đầu; route queue chỉ một cờ true; từ chối gán REJECTED, lưu nhóm điểm và mốc từ chối, không có hàng chờ. |
| ContentWorkflowController.submitPost | POST `/api/v1/posts/{id}/submit`, principal + id → 200 SubmitResult{postId,status,reviewQueue,reasonCategory?,publishedAt?} | Phân biệt REJECTED hợp lệ của kiểm duyệt với lỗi 4xx của lệnh. 401 thiếu phiên, 403 sai owner/quyền/giới hạn, 404 không thấy ID, 409 sai trạng thái, 400 validation theo code. |
| PostScanService | scanPending(ticket) → ScanOutcome; applyResult(ticket,outcome,now) → AppliedScan | M13 timeout 5 giây, chờ 2 giây rồi thử đúng 1 lần; lấy cao nhất trong 4 nhóm, hòa theo thứ tự FR-M13. Không giữ lock trong lúc gọi provider; chỉ ghi kết quả tương ứng lần gửi đang pending. |
| ContentWorkflowServiceImpl | submitPost(authorId,postId) → SubmitResult | T2 quyết định bỏ qua quét hoặc trả ticket; T3 gọi applyResult cùng AiFindingsService và NotificationService theo thiết kế. Kết quả gồm thông báo gộp khi tự từ chối + cảnh cáo. SSE và embedding sau commit. |

Ràng buộc T1: nháp có ít nhất một trong title/body/poll/tệp; tiêu đề ≤150 ký tự, body ≤6000 từ hiển thị, lớp tùy chọn 10/11/12, Topic 0–3, Tag ≤5. Poll 2–10 lựa chọn, hạn có giá trị và không trước lúc lưu. Ảnh tối đa 10 × 5MB, tài liệu tối đa 3 × 20MB và chỉ loại M03 cho phép. Tệp trong bản nháp mới không có postId được nêu riêng bên dưới. Với nhánh gửi lại, đề xuất ghi contentRevision tăng khi thực sự thay nội dung và rejectedContentRevision lúc bị từ chối. T2 yêu cầu revision mới hơn; dùng cặp revision/ticket giúp bỏ qua kết quả AI cũ. Kiểm tra giữ quyền duyệt nhóm và nếu quyền thay đổi trong lúc quét, không công bố ngoài quyền hiện hành.

### Chính sách công bố ban đầu

| Người gửi | <0.5 hoặc Admin/cờ AI tắt | [0.5,0.9) hoặc hết thử lại | ≥0.9 |
|---|---|---|---|
| Ngoài nhóm | PUBLISHED | PENDING / hệ thống | REJECTED |
| Owner trong nhóm của mình | PUBLISHED | PENDING / hệ thống | REJECTED |
| Người được gửi trong nhóm nhưng khác Owner | PENDING / nhóm nếu bật duyệt trước, ngược lại PUBLISHED | PENDING / nhóm kể cả khi duyệt trước tắt | REJECTED |

Chỉ công bố lần đầu mới tạo thư mục sự kiện xuất bản, thông báo follower đủ quyền (trừ bài ẩn danh), nhắc tên theo M01/M07 và embedding. Luồng rẽ sang SC-M03-006 nếu hàng Mod nhận, hoặc M11 nếu hàng nhóm. Không tự thực hiện phán quyết của actor kiểm duyệt trong hành trình tạo/gửi.

## Tuần tự client

```mermaid
sequenceDiagram
    autonumber
actor U as Tác giả
participant P as PostEditorPage
participant E as PostEditor
participant F as PostFeatureApi
participant A as SharedApi
participant H as Server
U->>E: onBodyChange(doc)
E-->>P: onChange({content,visibleWordCount})
U->>P: onSaveDraft(form)
alt Không có draftId
  P->>F: createDraft(draftInput)
  F->>A: apiFetch(posts, POST json=draftInput)
  A->>H: POST /api/v1/posts
  H-->>A: HTTP 201 DraftView hoặc 400/403
else Đã có draftId
  P->>F: updatePost(draftId,draftInput)
  F->>A: apiFetch(postPath, PUT json=draftInput)
  A->>H: PUT /api/v1/posts/{id}
  H-->>A: HTTP 200 DraftView hoặc 400/403/404/409
end
A-->>F: response
F-->>P: DraftView hoặc ApiError
alt Lỗi lưu
  P-->>U: giữ editor và lỗi theo field/code
else Đã lưu
  Note over P,E: Ghi draftId và updatedAt từ DraftView, xóa dirty khi đúng snapshot
  opt Có file mới khi đã có ID
    P->>F: uploadAttachment(draftId,file)
    F->>A: apiFetch(attachmentPath, POST multipart)
    A->>H: POST /api/v1/posts/{id}/attachments
    H-->>A: HTTP 201 AttachmentView hoặc lỗi theo code
    A-->>F: response
    F-->>P: AttachmentView hoặc ApiError
  end
  U->>P: onSubmit(form)
  P->>F: submitPost(draftId)
  F->>A: apiFetch(submitPath, POST)
  A->>H: POST /api/v1/posts/{id}/submit
  H-->>A: HTTP 200 SubmitResult hoặc 400/401/403/404/409
  A-->>F: response
  F-->>P: SubmitResult hoặc ApiError
  alt 200 PUBLISHED
    P-->>U: hiện bài và mốc công bố
  else 200 PENDING hoặc REJECTED
    P-->>U: hiện hàng duyệt hoặc nhóm vi phạm và đường sửa
  else HTTP lỗi
    P-->>U: giữ dữ liệu theo lỗi, đọc lại ID nếu trạng thái chưa chắc chắn
  end
end
```

![Client — editor lưu nháp, gửi và hiển thị trạng thái](diagrams/m03-client-sequence.svg)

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

## Tuần tự server — lưu nháp

```mermaid
sequenceDiagram
    autonumber
participant C as PostController
participant S as PostServiceImpl
participant U as UserQueryService
participant G as GroupPostPolicy
participant R as PostRepository
participant E as Post
participant T as ClassificationService
alt Tạo
  C->>S: createDraft(principal.userId,postDraft)
  S->>U: getRestriction(authorId)
  U-->>S: restriction
  opt Có groupId
    S->>G: requireCanPost(groupId,authorId)
    G-->>S: groupGate hoặc DomainError
  end
  opt Qua quyền và dữ liệu
    S->>E: createDraft(authorId,postDraft,now)
    E-->>S: Post DRAFT/NORMAL/NONE với createdAt và updatedAt
  end
else Sửa
  C->>S: update(principal.userId,postId,postDraft)
  S->>R: findForUpdate(postId)
  R-->>S: existingPost hoặc empty
  opt Đúng tác giả, trạng thái và dữ liệu
    S->>E: replaceDraftContent(postDraft,now) trên existingPost
    E-->>S: Post dùng authorId và createdAt cũ
  end
end
alt Validation hoặc quyền từ chối
  S-->>C: DomainError 400/403/404/409
else Có Post hợp lệ
  Note over S,T: T1 ghi bài, poll, liên kết tệp và phân loại
  S->>R: save(post)
  R-->>S: persistedPost với id, status và updatedAt
  S->>T: saveDraftClassification(post.id,topicIds,tags)
  T-->>S: saved hoặc DomainError
  alt Lỗi lưu
    S-->>C: rollback T1
  else Lưu thành công
    S-->>C: postId khi tạo hoặc void khi sửa
    C->>C: mapDraftView(persisted projection by postId)
  end
end
```

![Server — xác thực và tạo/cập nhật thực thể bản nháp](diagrams/m03-save-server-sequence.svg)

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

## Tuần tự server — gửi và áp kết quả

```mermaid
sequenceDiagram
    autonumber
participant C as ContentWorkflowController
participant W as ContentWorkflowServiceImpl
participant S as PostServiceImpl
participant R as PostRepository
participant K as ClassificationService
participant G as GroupPostPolicy
participant U as UserQueryService
participant E as Post
participant Q as PostScanService
participant A as AiScanService
participant P as InitialPostReviewPolicy
participant F as AiFindingsService
participant N as NotificationService
participant B as PostEmbeddingService
C->>W: submitPost(principal.userId,postId)
W->>S: submit(authorId,postId)
S->>R: findForUpdate(postId)
R-->>S: post hoặc empty
opt Có nhóm
  S->>G: requireCanPost(post.groupId,authorId)
  G-->>S: groupGate hoặc DomainError
end
S->>K: validateForSubmit(postId)
K-->>S: activeTopicIds và validTags hoặc DomainError
alt Sai quyền, trạng thái, nội dung hoặc phân loại
  S-->>W: DomainError, rollback T2
  W-->>C: 400/403/404/409 với code
else Có thể gửi
  S->>E: beginReview(now) trên post
  E-->>S: PENDING, hai cờ false
  S->>R: save(post)
  R-->>S: ticket theo revision của Post đã lưu
  S-->>W: SubmitState(ticket,groupGate,needsScan) sau T2
  alt Cần quét
    W->>Q: scanPending(ticket)
    Q->>A: scan(ticket.contentSnapshot)
    A-->>Q: bốn điểm hoặc timeout theo M13
    Q-->>W: MaxScore hoặc RetryExhausted
  else Bỏ qua quét
    W->>W: useOutcome(BYPASS)
  end
  W->>Q: applyResult(ticket,outcome,now)
  Q->>R: findForUpdate(postId)
  R-->>Q: latestPost
  alt Ticket không còn hiệu lực
    Q-->>W: stale với current post state
    W-->>C: 409 POST_SUBMISSION_CHANGED
  else Ticket hợp lệ
    Note over W,N: T3 áp kết quả, biện pháp liên quan và lưu thông báo
    Q->>P: decide(groupGate,outcome)
    P-->>Q: PUBLISH, SYSTEM_QUEUE, GROUP_QUEUE hoặc REJECT
    alt PUBLISH
      Q->>E: publish(now) trên latestPost
    else SYSTEM_QUEUE
      Q->>E: queueSystemReview(now) trên latestPost
    else GROUP_QUEUE
      Q->>E: queueGroupReview(now) trên latestPost
    else REJECT
      Q->>E: rejectByAi(outcome.category,now) trên latestPost
    end
    Q->>R: save(latestPost)
    R-->>Q: persistedPost và mốc công bố
    Q-->>W: AppliedScan(persistedPost,score,firstPublish)
    opt Có kết quả AI cần xử lý
      W->>F: applyInitialPostFinding(appliedScan)
      F-->>W: findingResult gồm cảnh cáo nếu có
    end
    W->>N: recordPostResult(appliedScan,findingResult)
    N-->>W: notificationIds
    W-->>C: SubmitResult ánh xạ từ AppliedScan sau commit T3
    opt Vừa công bố lần đầu
      W->>B: enqueueAfterPublish(postId)
    end
  end
end
```

![Server — T2 gửi, AI ngoài giao dịch, T3 công bố hoặc chuyển duyệt](diagrams/m03-publish-server-sequence.svg)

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

## Ca kiểm tra

| Kịch bản | Dữ liệu và kết quả |
|---|---|
| SC-M03-001 E1–E7, E14–E23 | Nháp trống/grade 9 bị từ chối; chỉ tiêu đề, body, poll hoặc tệp hợp lệ được lưu. Kiểm giới hạn, owner, poll sai và Guest, author/createdAt ổn định khi sửa. |
| SC-M03-001 E7–E14 | Ảnh/tài liệu sai định dạng, quá số lượng/dung lượng hoặc người khác thao tác. Hàng post_attachment không mồ côi; tệp cuối không bị bỏ nếu làm nháp trống. |
| SC-M03-004 E1–E10, E13 | Chặn sai chủ/sai trạng thái/giới hạn, thiếu title, chỉ có PDF, Topic mất hiệu lực; title+poll được gửi; sửa bản từ chối rồi gửi lại, nguyên revision bị từ chối. |
| SC-M03-004 M1–M4, E11–E17 | 0.49 đăng, 0.50/0.89 hệ thống, 0.90 từ chối; lỗi đầu/lần hai, hai lỗi chỉ đúng một lần retry; tie lấy nhóm theo M13. |
| SC-M03-004 E18–E25, E28–E33 | Bài nhóm thành viên khác Owner tùy duyệt trước khi sạch/tắt AI; trung bình hoặc hết retry chuyển hàng nhóm; Owner chuyển hàng hệ thống khi trung bình; Admin miễn AI vẫn qua cổng nhóm. Guest và không thành viên bị từ chối. |
| SC-M03-004 E27, SC-M03-006 | Khiếu nại M09, hoặc hàng Mod/group nhận trạng thái đủ dữ liệu, giữ đúng phạm vi hành động. Xác minh không có sự kiện follower/embedding khi chưa công bố. |
| SC-M03-004 M4, E15/E28/E29 | Giả lập kết quả AI cũ giao muộn; T3 không ghi đè lần gửi mới, không phát lặp sự kiện. |

**Điểm cần chốt hợp đồng upload.** SC-M03-001 E4 cho phép tạo nháp chỉ có một tệp, còn tuyến multipart riêng của ARCH cần postId có sẵn. Đề xuất cấp và upload tệp tạm có TTL theo actor rồi gửi object token trong createDraft. Kiểm owner/TTL, kích thước và loại tệp ở T1 trước khi gắn PostAttachment. Phương án này yêu cầu endpoint cấp upload tạm và chưa được mô tả trong ARCH. Đường lưu có title/body/poll và upload sau khi có ID giữ nguyên. Đây là blocker triển khai riêng của ca E4 nếu không chấp nhận bổ sung giao thức.