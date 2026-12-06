<!-- [Vietnamese Doc] Chi tiết triển khai của biến thể "bài trong nhóm". Bản nháp thiết kế, chưa phê duyệt. -->

# M03-02 — Tạo và đăng bài trong nhóm: chi tiết triển khai

## Phạm vi

| Mục | Nội dung |
|---|---|
| Biến thể | B — bài thuộc nhóm |
| Actor | ACT-009 Member, ACT-010 Group Mod, ACT-011 Owner, ACT-007 Admin. Guest, người ngoài nhóm và Mod hệ thống không phải thành viên bị từ chối (SC-M11-018 E35–E38). |
| Kích hoạt | Mở `/write?group={id}`; bấm Lưu nháp hoặc Gửi |
| Tiền điều kiện | Có phiên; bài của chính tác giả đã gắn nhóm từ lúc tạo, ở DRAFT hoặc REJECTED khi gửi |
| Kết quả | Đã đăng; hoặc Chờ duyệt trong hàng chờ nhóm; hoặc Chờ duyệt trong hàng chờ Mod hệ thống (bài của Owner); hoặc Bị từ chối; hoặc bị từ chối gửi mà không ghi gì |
| Baseline | SC-M03-004 (nhánh nhóm), SC-M11-018 (Đang soạn, GAP-SC-M11-006). FR-M11 1.3. ARCH-001 v0.4. |

Soạn, tải tệp, lưu nháp và quét dùng chung với biến thể A, xem [M03-00](../M03_common/M03-00-common-detail.md) và [detail ngoài nhóm](../M03_standalone-post/M03-01-standalone-post-detail.md). Tài liệu này chỉ ghi phần khác.

**Liên kết:** [Phân tích và thiết kế tĩnh](M03-02-group-post-analysis-design.md) · [Report](M03-02-group-post.md)

## 1. Yêu cầu và hợp đồng thiết kế

| Nhánh và đổi trạng thái | Yêu cầu | Thao tác và owner thiết kế |
|---|---|---|
| Cờ Group tắt, người gửi không phải ADMIN → từ chối | FR-M11-17.01/.07/.08; SC-M11-018 E20 | A06b · `requireGroupGate` |
| Nhóm Đã xóa hoặc Bị ẩn → từ chối | FR-M11-15.01, FR-M11-16.01; E21 | A06b |
| Nhóm Bị khóa → từ chối, kể cả Owner và ADMIN | FR-M11-16.04/.07, BR-M11-28; E22 | A06b |
| Không phải thành viên → từ chối | FR-M11-12.11; SC-004 E25; SC-M11-018 E36–E38 | A06b |
| Chọn ẩn danh khi nhóm tắt ẩn danh → từ chối | FR-M11-12.08; SC-M11-018 E15 | A05b, A06b |
| Thành viên khác Owner, điểm dưới 0.5, duyệt trước bật → hàng chờ nhóm | FR-M11-12.04; SC-004 E18; SC-M11-018 E6, E14 | A08b · `queueForGroupReview(score)` |
| Thành viên khác Owner, điểm dưới 0.5, duyệt trước tắt → Đã đăng | FR-M11-12.05; SC-004 E19; SC-M11-018 M4, E1, E7, E11–E13, E19, E24 | A08b · `publish(score)` |
| Thành viên khác Owner, điểm từ 0.5 đến dưới 0.9 → hàng chờ nhóm, kể cả duyệt trước tắt | FR-M11-12.03; SC-004 E20; SC-M11-018 E2, E3 | A08b · `queueForGroupReview(score)` |
| Thành viên khác Owner, quét lỗi → hàng chờ nhóm | FR-M11-12.15; SC-004 E28; SC-M11-018 E8, E23 | A08b · `queueForGroupReview(null)` |
| Owner, điểm từ 0.5 đến dưới 0.9 hoặc quét lỗi → hàng chờ Mod hệ thống | FR-M11-12.18, BR-M03-25; SC-004 E21, E29; SC-M11-018 E26, E27, E29 | A08b · `queueForSystemReview` |
| Owner, điểm dưới 0.5 hoặc AI tắt → Đã đăng, bỏ qua duyệt trước | FR-M11-12.16/.19; SC-004 E22, E24; SC-M11-018 E25, E30, E31 | A06c / A08b · `publish` |
| Điểm từ 0.9 → Bị từ chối (AI từ chối, không phải nhóm từ chối) | FR-M11-12.02/.17; SC-004 E23; SC-M11-018 E4, E5, E28 | A08b · `rejectByAi`; A09 · M08 |
| AI tắt, thành viên khác Owner → theo duyệt trước, không quét | FR-M11-12.14; SC-004 E24; SC-M11-018 E9, E10 | A06c |
| ADMIN khác Owner → không quét, theo duyệt trước | FR-M11-12.06, BR-M03-51; SC-004 E32; SC-M11-018 E32, E33 | A06c |
| ADMIN là Owner → Đã đăng ngay | FR-M11-12.20; SC-004 E33; SC-M11-018 E34 | A06c |
| Bài ẩn danh không báo cho người theo dõi; nhóm Private không ra feed và chỉ báo người có quyền xem | FR-M07-02.22, FR-M07-02.11, FR-M11-12.13; SC-M11-018 E11 | A09b · M07 |

### Điểm đặt mã

| Điểm đặt | Lớp / hàm |
|---|---|
| `source/frontend/src/features/post/components/GroupPostOptions.tsx` *(đề xuất)* | Hiện tên nhóm và `Switch` ẩn danh |
| `source/frontend/src/features/group/api.ts` *(đề xuất)* | `getGroup(id: number): Promise<GroupContextView>` → `apiFetch('/groups/' + id)` |
| `vn.ishare.post.service.interfaces.GroupPostPolicy` | Thêm `GroupPostingContext evaluate(long userId, long groupId)` (C5) |
| `vn.ishare.post.GroupPostingContext`, `vn.ishare.post.GroupAvailability` *(đề xuất)* | Record và enum trao đổi qua SPI (ARCH §5.4 mục 6) |
| `vn.ishare.group.service.impl.GroupPostPolicyImpl` | `evaluate`: đọc `groupRepository.findById(groupId)` và `groupMemberRepository.findByGroupIdAndUserId(groupId, userId)` *(tên repository của M11 là đề xuất)* |
| `vn.ishare.post.service.impl.NoGroupPostPolicy` | `evaluate` trả `UNAVAILABLE` |
| `vn.ishare.post.service.impl.PostServiceImpl` | Hàm riêng `requireGroupGate(actorId, admin, groupId, anonymous)` và `decideGroupRoute(ctx, admin, aiOn)` |
| `vn.ishare.post.service.impl.PostScanServiceImpl` | Hàm riêng `routeGroupResult(post, ticket, result)` |

### Hợp đồng HTTP riêng

Biến thể dùng cùng endpoint với phần chung ([M03-00 §6](../M03_common/M03-00-common-detail.md#6-hợp-đồng-http-và-dto-dùng-chung)). Hai điểm khác: `POST /posts` có `groupId` và `anonymous`; response có thể có `reviewQueue = GROUP`.

```json
{ "groupId": 11, "anonymous": true, "title": "Cùng giải phương trình bậc hai", "content": "{…}", "gradeLevel": "GRADE_11", "topicIds": [3], "tags": [], "poll": null, "attachments": { "keep": [], "add": [] } }
```

| Ca | HTTP và body |
|---|---|
| SC-M11-018 M4 (Member, duyệt trước tắt, 0.3) | `200 { "postId": 18, "publishState": "PUBLISHED", "reviewQueue": "NONE", "scan": "CLEAN", "scanScore": 0.3, … }` |
| SC-004 E18 / SC-M11-018 E6 (duyệt trước bật, điểm sạch) | `200 { "publishState": "PENDING", "reviewQueue": "GROUP", "scan": "CLEAN", … }` |
| SC-004 E21 (Owner, 0.60) | `200 { "publishState": "PENDING", "reviewQueue": "SYSTEM", "scan": "SUSPICIOUS", … }` |
| SC-004 E32 (Admin Member, duyệt trước bật) | `200 { "publishState": "PENDING", "reviewQueue": "GROUP", "scan": "NOT_REQUIRED", … }` |

| HTTP | Mã | SC | Ghi |
|---|---|---|---|
| 403 | `FEATURE_DISABLED` | SC-M11-018 E20 | Không ghi. UI hiện «Hệ thống đang bận, vui lòng thử lại sau». |
| 404 | `GROUP_NOT_FOUND` | E21 | Không ghi, không trả dữ liệu nhóm |
| 403 | `GROUP_LOCKED` | E22 | Không ghi |
| 403 | `GROUP_POST_FORBIDDEN` | SC-004 E25; SC-M11-018 E36–E38 | Không ghi |
| 400 | `ANONYMOUS_NOT_ALLOWED` | SC-M11-018 E15 | Không ghi. UI bỏ chọn ẩn danh, người dùng gửi lại. |
| 401 | `UNAUTHENTICATED` | SC-M11-018 E35 | Không ghi |

Các lỗi trên áp cho cả lệnh lưu nháp trong nhóm (`POST`/`PUT /posts`, GA-05) và lệnh gửi.

## 2. Thứ tự thực thi

### 2.1 Client

Như phần chung. Khác ở chỗ:
- `PostEditorPage` gọi thêm `getGroup(groupId)` khi mở trang.
- `GroupPostOptions` đặt `draft.anonymous`.
- `toDraftInput` mang theo `groupId` ở `createDraft`.
- `handleError` xử lý thêm các mã nhóm: tải lại `getGroup`; `GROUP_NOT_FOUND` thì chuyển `ErrorPage`; `ANONYMOUS_NOT_ALLOWED` thì đặt `anonymous = false` và hiện `pageError`.
- `handleSubmitResult` coi `reviewQueue = GROUP` như PENDING và chuyển sang `/p/{id}`.

### 2.2 Server — lưu nháp trong nhóm (A05b)

`PostServiceImpl.createDraft` chèn bước D2 ([M03-00 §7.3](../M03_common/M03-00-common-detail.md#73-server-tạo-và-cập-nhật-nháp)):
1. `admin = userQueryService.findSummary(authorId).role() == ADMIN`.
2. `requireGroupGate(authorId, admin, cmd.groupId, cmd.anonymous)`.

`update` kiểm lại cổng với `post.groupId` và `cmd.anonymous`. `Post.newDraft(authorId, groupId, anonymous, now)` ghi `groupId` và `isAnonymous`.

### 2.3 Server — giao dịch 1: gửi trong nhóm

| Thứ tự và owner | Lời gọi, đối số, dữ liệu đọc | Điều kiện, gán trường | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 `PostServiceImpl.submit` | `postRepository.findByIdForUpdate(postId)` | Không có hoặc không phải tác giả | `POST_NOT_FOUND` 404 |
| 2 | `summary = userQueryService.findSummary(actorId)`; `admin = summary.role() == ADMIN` | — | — |
| 3 `requireGroupGate` | `featureSwitchService.isOn(GROUP_ENABLED)` | Tắt và `!admin` | `FEATURE_DISABLED` 403 |
| 4 | `ctx = groupPostPolicy.evaluate(actorId, post.groupId)` → `GroupPostPolicyImpl`: `group.isDeleted \|\| group.modState == HIDDEN` thì `GONE`; `modState == LOCKED` thì `LOCKED`; `member = role != null`; `owner = role == OWNER`; `preApproval = group.isPreApprovalOn`; `anonymousAllowed = group.isAnonymousOn` | `GONE` / `LOCKED` / `!member` / `post.isAnonymous && !anonymousAllowed` | `GROUP_NOT_FOUND` 404 / `GROUP_LOCKED` 403 / `GROUP_POST_FORBIDDEN` 403 / `ANONYMOUS_NOT_ALLOWED` 400 |
| 5–7 | Kiểm chung: trạng thái, `canCreatePost`, nội dung và độ dài, 1–3 Topic ([M03-00 §7.4](../M03_common/M03-00-common-detail.md#74-server-phần-chung-của-lệnh-gửi-và-quét)) | Như biến thể A | `POST_NOT_SUBMITTABLE`, `POSTING_RESTRICTED`, `VALIDATION_FAILED` |
| 8 `decideGroupRoute(ctx, admin, aiOn)` | `aiOn = featureSwitchService.isAiOn(AI_MODERATION)` | Owner và (`admin` hoặc `!aiOn`) → `PUBLISH_NOW`. Khác Owner và (`admin` hoặc `!aiOn`) → `ctx.preApproval ? GROUP_QUEUE : PUBLISH_NOW`. Còn lại → `SCAN`. | — |
| 9a `PUBLISH_NOW` | `first = post.publish(null, now)` | `PUBLISHED`, `publishedAt ??= now`, `needsEmbedding = true` | SC-004 E24 (Owner), E33; SC-M11-018 E9, E30, E32, E34 |
| 9b `GROUP_QUEUE` | `post.queueForGroupReview(null, now)` | `PENDING`, `isAwaitingGroupReview = true`, `isInReviewQueue = false`, `scanScore = null`, `updatedAt = now` | SC-004 E24 (Member, duyệt trước bật), E32; SC-M11-018 E10, E33 |
| 9c `SCAN` | `post.startScan(now)` | `PENDING`, cả hai cờ hàng chờ `false`, `updatedAt = now` | — |
| 10 | `postRepository.save(post)`; trả `SubmitDecision(…, preApprovalAtSubmit = ctx.preApproval)` | — | — |
| 11 Workflow | `PUBLISH_NOW` → `recordPublished(d)` (thông báo như biến thể A, `NewPostFacts` có `groupId` và `anonymous`). `GROUP_QUEUE` → không có hiệu ứng thêm. | Cùng giao dịch 1 | Commit |

Thứ tự kiểm theo SC-M11-018 M2: cổng nhóm (cờ, trạng thái nhóm, thành viên) chạy trước kiểm tra của M03. Riêng kiểm tác giả chạy đầu tiên để người khác tác giả không biết bài nháp có tồn tại.

### 2.4 Server — quét và giao dịch 2 trong nhóm

Workflow giống biến thể A ([detail A §2.3](../M03_standalone-post/M03-01-standalone-post-detail.md#23-server--quét-và-giao-dịch-2)). Khác ở hai chỗ:
- Ở bước 13, vé quét mang snapshot: `ticket = postScanService.prepare(postId).map(t -> t.withPreApproval(decision.preApprovalAtSubmit()))`. Ở đường job, `preApprovalAtSubmit = null`.
- Bước 17 thay bằng `routeGroupResult` sau khi đã qua chặn GA-01.

| Bước | Lời gọi | Điều kiện | Gán | `effect` |
|---|---|---|---|---|
| G1 | `ctx = groupPostPolicy.evaluate(post.authorId, post.groupId)` (Owner hiện tại, GA-04); `preApproval = ticket.preApprovalAtSubmit() != null ? ticket.preApprovalAtSubmit() : ctx.preApproval()` | — | — | — |
| G2 | `band = HIGH` | Mọi vai trò | `post.rejectByAi(score, category, now)` | `AUTO_REJECTED` |
| G3 | `band = SUSPICIOUS` | `ctx.owner` | `post.queueForSystemReview(score)` | `SYSTEM_QUEUE` |
| G4 | `band = SUSPICIOUS` | Khác Owner | `post.queueForGroupReview(score, now)` | `GROUP_QUEUE` |
| G5 | `band = CLEAN` | `ctx.owner \|\| !preApproval` | `post.publish(score, now)` | `PUBLISHED` |
| G6 | `band = CLEAN` | Khác Owner và `preApproval` | `post.queueForGroupReview(score, now)` | `GROUP_QUEUE` |
| G7 | `FAILED` / `AI_OFF` (GA-02) | `ctx.owner` | `post.queueForSystemReview(null)` | `SYSTEM_QUEUE` |
| G8 | `FAILED` / `AI_OFF` | Khác Owner | `post.queueForGroupReview(null, now)` | `GROUP_QUEUE` |

Hiệu ứng trong giao dịch 2 như biến thể A:
- `AUTO_REJECTED`: gọi M08, rồi M07 `POST_REJECTED`.
- `PUBLISHED`: M07 `POST_PUBLISHED`; khi lần đầu công khai thì thêm `notifyFollowersOfNewPost(NewPostFacts(postId, authorId, groupId, anonymous))` và `MENTION` lọc bằng `postQueryService.canView`.
- `GROUP_QUEUE` và `SYSTEM_QUEUE`: không có hiệu ứng thêm.

Sau commit, bài đã đăng được tạo embedding. M11 đọc hàng chờ nhóm qua `PostQueryService.findAwaitingGroupReview` (ARCH §5.11).

## 3. Biểu đồ lớp server

Client dùng chung: [M03-00 §5.3](../M03_common/M03-00-common-detail.md#53-biểu-đồ-lớp-client-chuẩn-dùng-cho-hai-biến-thể), có `GroupPostOptions` và `GroupApi`.

[![Biểu đồ lớp client dùng chung M03](../M03_common/diagrams/M03-00-client-classes.svg)](../M03_common/diagrams/M03-00-client-classes.svg)

Biểu đồ server hợp nhất của biến thể nhóm. So với biến thể A có thêm `GroupPostPolicy` và hai cài đặt, `GroupPostingContext` và các entity M11 chỉ đọc. Các lớp lưu nháp, tải tệp và job không đổi nên được rút gọn thành hợp đồng (chi tiết ở [biểu đồ biến thể A](../M03_standalone-post/M03-01-standalone-post-detail.md#3-biểu-đồ-lớp-server)).

```mermaid
classDiagram
    class PostController {
        -PostService postService
        +createDraft(principal, request) DraftResponse
        +update(principal, id, request) DraftResponse
    }
    class ContentWorkflowController {
        -ContentWorkflowService contentWorkflowService
        +submit(principal, id) SubmitPostResponse
    }
    class ContentWorkflowService {
        <<interface>>
        +submitPost(actorId, postId) SubmitOutcome
        +resumePendingScan(postId)
    }
    class ContentWorkflowServiceImpl {
        -TransactionTemplate transactionTemplate
        -PostService postService
        -PostScanService postScanService
        -AiFindingsService aiFindingsService
        -NotificationService notificationService
        -PostEmbeddingService postEmbeddingService
        -scanAndApply(postId, preApprovalAtSubmit) ScanApplication
        -recordPublished(facts)
    }
    class PendingScanJob {
        +run()
    }
    class PostService {
        <<interface>>
        +createDraft(authorId, cmd) DraftView
        +update(authorId, postId, cmd) DraftView
        +submit(actorId, postId) SubmitDecision
    }
    class PostServiceImpl {
        -PostRepository postRepository
        -GroupPostPolicy groupPostPolicy
        -UserQueryService userQueryService
        -FeatureSwitchService featureSwitchService
        -ClassificationService classificationService
        -PollService pollService
        -AttachmentService attachmentService
        -Clock clock
        -requireGroupGate(actorId, admin, groupId, anonymous) GroupPostingContext
        -decideGroupRoute(ctx, admin, aiOn) SubmitRoute
    }
    class PostScanService {
        <<interface>>
        +prepare(postId) Optional~ScanTicket~
        +scan(ticket) ModerationResult
        +applyNewSubmissionResult(ticket, result) ScanApplication
    }
    class PostScanServiceImpl {
        -PostRepository postRepository
        -GroupPostPolicy groupPostPolicy
        -AiService aiService
        -Clock clock
        -routeGroupResult(post, ticket, result) ScanEffect
    }
    class GroupPostPolicy {
        <<interface SPI>>
        +evaluate(userId, groupId) GroupPostingContext
    }
    class GroupPostPolicyImpl {
        <<M11>>
        -GroupRepository groupRepository
        -GroupMemberRepository groupMemberRepository
    }
    class NoGroupPostPolicy {
        +evaluate(userId, groupId) GroupPostingContext
    }
    class GroupPostingContext {
        <<record>>
        +GroupAvailability availability
        +boolean member
        +boolean owner
        +boolean preApproval
        +boolean anonymousAllowed
    }
    class ScanTicket {
        <<record>>
        +long postId
        +long authorId
        +Long groupId
        +Instant submittedAt
        +ModerationInput input
        +Boolean? preApprovalAtSubmit
        +withPreApproval(value) ScanTicket
    }
    class Group {
        <<M11 entity>>
        -long id
        -boolean isDeleted
        -GroupModState modState
        -boolean isPreApprovalOn
        -boolean isAnonymousOn
    }
    class GroupMember {
        <<M11 entity>>
        -long userId
        -long groupId
        -GroupRole role
    }
    class PostRepository {
        <<interface>>
        +findByIdForUpdate(id) Optional~Post~
        +save(post) Post
    }
    class Post {
        -long id
        -long authorId
        -Long? groupId
        -boolean isAnonymous
        -PublishState publishState
        -Instant updatedAt
        -Instant? publishedAt
        -Double? scanScore
        -ViolationCategory? violationCategory
        -boolean isInReviewQueue
        -boolean isAwaitingGroupReview
        -boolean needsEmbedding
        +newDraft(authorId, groupId, anonymous, now) Post
        +isAuthoredBy(userId) boolean
        +isSubmittable() boolean
        +startScan(now)
        +publish(score, now) boolean
        +queueForSystemReview(score)
        +queueForGroupReview(score, now)
        +rejectByAi(score, category, now)
        +isAwaitingScan() boolean
    }
    class UserQueryService {
        <<interface M01>>
        +getRestriction(userId) UserRestriction
        +findSummary(userId) Optional~UserSummary~
    }
    class FeatureSwitchService {
        <<interface common>>
        +isOn(name) boolean
        +isAiOn(moduleSwitch) boolean
    }
    class ClassificationService {
        <<interface M05>>
        +assignToPost(postId, topicIds, tagNames, submitting)
    }
    class AiService {
        <<interface M13>>
        +scan(input, subject) ModerationResult
    }
    class AiFindingsService {
        <<interface M08>>
        +applyPostScan(finding) AiFindingResult
    }
    class NotificationService {
        <<interface M07>>
        +notify(recipientId, type, refs)
        +notifyFollowersOfNewPost(facts)
    }
    class PostEmbeddingService {
        <<interface>>
        +generateFor(postId)
    }
    class PollService {
        <<interface>>
    }
    class AttachmentService {
        <<interface>>
    }
    PostController ..> PostService
    ContentWorkflowController ..> ContentWorkflowService
    ContentWorkflowService <|.. ContentWorkflowServiceImpl
    PendingScanJob ..> ContentWorkflowService
    PendingScanJob ..> PostScanService
    ContentWorkflowServiceImpl ..> PostService
    ContentWorkflowServiceImpl ..> PostScanService
    ContentWorkflowServiceImpl ..> AiFindingsService
    ContentWorkflowServiceImpl ..> NotificationService
    ContentWorkflowServiceImpl ..> PostEmbeddingService
    PostService <|.. PostServiceImpl
    PostServiceImpl ..> PostRepository
    PostServiceImpl ..> GroupPostPolicy
    PostServiceImpl ..> UserQueryService
    PostServiceImpl ..> FeatureSwitchService
    PostServiceImpl ..> ClassificationService
    PostServiceImpl ..> PollService
    PostServiceImpl ..> AttachmentService
    PostScanService <|.. PostScanServiceImpl
    PostScanServiceImpl ..> PostRepository
    PostScanServiceImpl ..> GroupPostPolicy
    PostScanServiceImpl ..> AiService
    PostScanServiceImpl ..> ScanTicket
    GroupPostPolicy <|.. GroupPostPolicyImpl
    GroupPostPolicy <|.. NoGroupPostPolicy
    GroupPostPolicy ..> GroupPostingContext
    GroupPostPolicyImpl ..> Group
    GroupPostPolicyImpl ..> GroupMember
    PostRepository ..> Post
    Group "1" -- "1..*" GroupMember
    Group "0..1" -- "0..*" Post : nhóm đích
```

[![Biểu đồ lớp server biến thể trong nhóm](diagrams/M03-02-server-classes.svg)](diagrams/M03-02-server-classes.svg)

## 4. Biểu đồ tuần tự

### 4.1 Client

Dùng chung: [soạn và lưu nháp](../M03_common/M03-00-common-detail.md#81-client--soạn-tải-tệp-và-lưu-nháp), [gửi bài](../M03_common/M03-00-common-detail.md#82-client--gửi-bài-và-xử-lý-kết-quả). Nhánh lỗi nhóm đã có trong biểu đồ gửi.

[![Tuần tự client gửi bài](../M03_common/diagrams/M03-00-client-submit-sequence.svg)](../M03_common/diagrams/M03-00-client-submit-sequence.svg)

### 4.2 Server — gửi bài

```mermaid
sequenceDiagram
    participant C as ContentWorkflowController
    participant W as ContentWorkflowService
    participant S as PostService
    participant R as PostRepository
    participant Q as UserQueryService
    participant F as FeatureSwitchService
    participant G as GroupPostPolicy
    participant T as ClassificationService
    participant P as Post
    participant N as NotificationService
    C->>W: submitPost(actorId, postId)
    Note over W,N: Giao dịch 1 qua TransactionTemplate
    W->>S: submit(actorId, postId)
    S->>R: findByIdForUpdate(postId)
    break Không có hoặc không phải tác giả
        S-->>C: POST_NOT_FOUND, 404
    end
    S->>Q: findSummary(actorId)
    S->>F: isOn(GROUP_ENABLED)
    break Cờ Group tắt và không phải ADMIN
        S-->>C: FEATURE_DISABLED, 403
    end
    S->>G: evaluate(actorId, groupId)
    G-->>S: GroupPostingContext
    break Nhóm đã xóa hoặc bị ẩn
        S-->>C: GROUP_NOT_FOUND, 404
    end
    break Nhóm bị khóa
        S-->>C: GROUP_LOCKED, 403
    end
    break Không phải thành viên
        S-->>C: GROUP_POST_FORBIDDEN, 403
    end
    break Ẩn danh khi nhóm tắt ẩn danh
        S-->>C: ANONYMOUS_NOT_ALLOWED, 400
    end
    Note over S,T: Kiểm chung: trạng thái, cảnh cáo, nội dung, độ dài, 1 đến 3 Topic
    S->>Q: getRestriction(actorId)
    S->>T: assignToPost(postId, topicIds, tagNames, true)
    break Lỗi kiểm chung
        S-->>C: 409, 403 hoặc 400, không ghi
    end
    S->>F: isAiOn(AI_MODERATION)
    alt Owner và (ADMIN hoặc AI tắt)
        S->>P: publish(null, now)
        S->>R: save(post)
        S-->>W: SubmitDecision PUBLISH_NOW
        W->>N: notify(authorId, POST_PUBLISHED, refs)
        opt Lần đầu công khai
            W->>N: notifyFollowersOfNewPost(facts có groupId, anonymous)
        end
    else Khác Owner và (ADMIN hoặc AI tắt), duyệt trước bật
        S->>P: queueForGroupReview(null, now)
        S->>R: save(post)
        S-->>W: SubmitDecision GROUP_QUEUE
    else Khác Owner và (ADMIN hoặc AI tắt), duyệt trước tắt
        S->>P: publish(null, now)
        S->>R: save(post)
        S-->>W: SubmitDecision PUBLISH_NOW
        W->>N: notify(authorId, POST_PUBLISHED, refs)
    else Không phải ADMIN và AI bật
        S->>P: startScan(now)
        S->>R: save(post)
        S-->>W: SubmitDecision SCAN, preApprovalAtSubmit
    end
    Note over W: Commit giao dịch 1
    opt Tuyến SCAN
        W->>W: scanAndApply(postId, preApprovalAtSubmit), xem biểu đồ quét
    end
    W-->>C: SubmitOutcome
    Note over C: 200 SubmitPostResponse, reviewQueue NONE, GROUP hoặc SYSTEM
```

[![Tuần tự server gửi bài trong nhóm](diagrams/M03-02-submit-sequence.svg)](diagrams/M03-02-submit-sequence.svg)

### 4.3 Server — quét và áp kết quả

Điểm vào là `submitPost` sau commit giao dịch 1, hoặc `PendingScanJob` với `preApprovalAtSubmit` rỗng.

```mermaid
sequenceDiagram
    participant W as ContentWorkflowService
    participant PS as PostScanService
    participant R as PostRepository
    participant AI as AiService
    participant G as GroupPostPolicy
    participant P as Post
    participant AF as AiFindingsService
    participant N as NotificationService
    participant E as PostEmbeddingService
    W->>PS: prepare(postId)
    PS-->>W: ScanTicket, gắn preApprovalAtSubmit
    W->>PS: scan(ticket)
    PS->>AI: scan(input, subject)
    AI-->>PS: ModerationResult
    Note over W,N: Giao dịch 2 qua TransactionTemplate
    W->>PS: applyNewSubmissionResult(ticket, result)
    PS->>R: findByIdForUpdate(postId)
    break Đã đổi trạng thái hoặc updatedAt khác submittedAt
        PS-->>W: ScanApplication SUPERSEDED, không ghi
    end
    PS->>G: evaluate(authorId, groupId)
    G-->>PS: owner hiện tại
    Note over PS: preApproval = snapshot lúc gửi, rỗng thì dùng giá trị hiện tại
    alt Băng HIGH
        PS->>P: rejectByAi(score, category, now)
    else Băng SUSPICIOUS, Owner
        PS->>P: queueForSystemReview(score)
    else Băng SUSPICIOUS, khác Owner
        PS->>P: queueForGroupReview(score, now)
    else Băng CLEAN, Owner hoặc duyệt trước tắt
        PS->>P: publish(score, now)
    else Băng CLEAN, khác Owner và duyệt trước bật
        PS->>P: queueForGroupReview(score, now)
    else FAILED hoặc AI_OFF, Owner
        PS->>P: queueForSystemReview(null)
    else FAILED hoặc AI_OFF, khác Owner
        PS->>P: queueForGroupReview(null, now)
    end
    PS->>R: save(post)
    PS-->>W: ScanApplication
    opt AUTO_REJECTED
        W->>AF: applyPostScan(finding)
        AF-->>W: AiFindingResult
        W->>N: notify(authorId, POST_REJECTED, refs kèm category và warningId)
    end
    opt PUBLISHED
        W->>N: notify(authorId, POST_PUBLISHED, refs)
        opt Lần đầu công khai
            W->>N: notifyFollowersOfNewPost(facts có groupId, anonymous)
        end
    end
    Note over W: Commit giao dịch 2
    opt PUBLISHED
        W->>E: generateFor(postId) sau commit
    end
```

[![Tuần tự server quét và áp kết quả trong nhóm](diagrams/M03-02-scan-apply-sequence.svg)](diagrams/M03-02-scan-apply-sequence.svg)

Biểu đồ dùng chung khác: [tải tệp tạm](../M03_common/M03-00-common-detail.md#83-server--tải-tệp-tạm), [tạo nháp](../M03_common/M03-00-common-detail.md#84-server--tạo-nháp-mới) (có nhánh `evaluate` cho nhóm), [job khôi phục](../M03_common/M03-00-common-detail.md#85-server--job-khôi-phục-quét).

## 5. Kiểm tra và quyết định còn mở

Dữ liệu: G31/N11 Public, N12 Private, AI tổng và Moderation bật trừ khi ghi khác.

| SC ID và sự kiện | Input | HTTP và mã | Kho dữ liệu, hiệu ứng và UI kỳ vọng |
|---|---|---|---|
| SC-M11-018 M4 | Chi (Member) gửi P18 vào N11, ẩn danh bật, duyệt trước tắt, AI 0.3 | 200 `PUBLISHED` | `group_id = 11`, `is_anonymous = true`, `author_id = Chi`, `published_at` được ghi. M07 không báo cho người theo dõi vì bài ẩn danh. UI chuyển `/p/18`. |
| SC-M03-004 E18 / SC-M11-018 E6 | Member, duyệt trước bật, 0.2 | 200 `PENDING`, `GROUP` | `is_awaiting_group_review = true`, `is_in_review_queue = false`, `scan_score = 0.2` |
| SC-M03-004 E19 / SC-M11-018 E1, E7, E12 | Member, duyệt trước tắt; 0.2, 0.49, lần 1 lỗi rồi lần 2 trả 0.3, hoặc không chọn ẩn danh | 200 `PUBLISHED` | E7 gọi `AiService` hai lần cách 2 giây. E12 ghi `is_anonymous = false`, M07 có báo cho người theo dõi. |
| SC-M03-004 E20 / SC-M11-018 E2, E3 | Member, 0.5, 0.6 hoặc 0.89, duyệt trước tắt | 200 `PENDING`, `GROUP` | Không vào hàng chờ hệ thống |
| SC-M03-004 E21 / SC-M11-018 E26, E27 | Owner, 0.6 (duyệt trước bật hoặc tắt) | 200 `PENDING`, `SYSTEM` | `is_in_review_queue = true`, `is_awaiting_group_review = false` |
| SC-M03-004 E22 / SC-M11-018 E25, E31 | Owner, 0.2, duyệt trước bật hoặc tắt; E31 lần 1 lỗi rồi lần 2 sạch | 200 `PUBLISHED` | Bỏ qua hàng chờ nhóm (FR-M11-12.16) |
| SC-M03-004 E23 / SC-M11-018 E4, E5, E28 | Member hoặc Owner, 0.9 hoặc 0.95 | 200 `REJECTED`, `HARASSMENT` | `rejected_at` được ghi. M08 ra cảnh cáo AI. `POST_REJECTED` gộp. Đây là AI từ chối, không phải nhóm từ chối. |
| SC-M03-004 E24 / SC-M11-018 E9, E10, E30 | AI tắt: Member với duyệt trước tắt; Member với duyệt trước bật; Owner | 200 `PUBLISHED` / `PENDING GROUP` / `PUBLISHED`, `scan = NOT_REQUIRED` | Không gọi `AiService` |
| SC-M03-004 E25 / SC-M11-018 E36–E38 | Người ngoài nhóm, Mod hệ thống hoặc ADMIN không là thành viên | 403 `GROUP_POST_FORBIDDEN` | Không ghi |
| SC-M03-004 E28 / SC-M11-018 E8, E23 | Member, quét lỗi hai lần, duyệt trước tắt | 200 `PENDING`, `GROUP`, `FAILED` | Không tự đăng |
| SC-M03-004 E29 / SC-M11-018 E29 | Owner, quét lỗi hai lần | 200 `PENDING`, `SYSTEM`, `FAILED` | — |
| SC-M03-004 E32 / SC-M11-018 E32, E33 | ADMIN là Member, duyệt trước bật / tắt (cờ Group có thể tắt) | 200 `PENDING GROUP` / `PUBLISHED`, `NOT_REQUIRED` | Không quét. Vượt rào cờ nhưng vẫn kiểm thành viên. |
| SC-M03-004 E33 / SC-M11-018 E34 | ADMIN là Owner | 200 `PUBLISHED`, `NOT_REQUIRED` | — |
| SC-M11-018 E11 | Member gửi vào N12 Private | 200 `PUBLISHED` | M07 chỉ báo người có quyền xem (FR-M07-02.11). Không đưa ra feed chính (thuộc M14). |
| SC-M11-018 E13, E14 | Gửi lại bài REJECTED đã sửa, duyệt trước tắt / bật | 200 `PUBLISHED` / `PENDING GROUP` | Cổng chạy lại mỗi lần gửi |
| SC-M11-018 E15 | Ẩn danh khi N11 tắt ẩn danh | 400 `ANONYMOUS_NOT_ALLOWED`, rồi gửi lại với `anonymous = false` thì 200 | Lần đầu không ghi |
| SC-M11-018 E16–E19 | Không còn DRAFT/REJECTED / MEDIUM / không phải tác giả / thiếu tiêu đề hoặc nội dung | 409 / 403 / 404 / 400 | Không ghi |
| SC-M11-018 E20 | Cờ Group tắt, người gửi không phải ADMIN | 403 `FEATURE_DISABLED` | Không ghi |
| SC-M11-018 E21 / E22 | Nhóm đã xóa hoặc bị ẩn / bị khóa (kể cả Owner, ADMIN) | 404 `GROUP_NOT_FOUND` / 403 `GROUP_LOCKED` | Không ghi |
| SC-M11-018 E24 | Group Mod, duyệt trước tắt, 0.3 | 200 `PUBLISHED` | Group Mod là thành viên khác Owner (FR-M11-12.01) |
| SC-M11-018 E35 | Guest | 401 | Không ghi |
| Chỉ kiểm triển khai (GA-04) | Owner bật duyệt trước sau khi Member đã gửi, trong lúc đang quét (đường request) | 200 theo snapshot lúc gửi | Theo BR-M11-18 |
| Chỉ kiểm triển khai (GA-04, rủi ro còn lại) | Như trên nhưng request bị ngắt và job áp kết quả | Job dùng giá trị duyệt trước hiện tại | Lệch BR-M11-18 trong cửa sổ hiếm này |

**Quyết định còn mở**
- **GA-04, rủi ro còn lại ở đường job.** Muốn đúng tuyệt đối BR-M11-18 thì thêm cột `posts.pre_approval_at_submit boolean NULL` (đề xuất sửa DB-M03 tùy chọn), ghi ở giao dịch 1 và đọc ở `prepare`. Cần stakeholder chọn: chấp nhận rủi ro hay thêm cột.
- **GAP-SC-M11-006 vẫn mở.** Nếu nhóm bị khóa hoặc ẩn, hoặc người gửi mất tư cách thành viên giữa giao dịch 1 và 2, thiết kế vẫn áp kết quả (không kiểm lại thành viên) theo GA-04.
- **C5** (`GroupPostPolicy.evaluate`) và tên repository của M11 cần M11 xác nhận.
- **`FEATURE_DISABLED`** dùng thông điệp chung «Hệ thống đang bận» theo SC-M11-018 E20.
